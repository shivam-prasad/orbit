use serde::Serialize;
use std::{
    ffi::OsString,
    fs,
    io::{Read, Write},
    net::{TcpStream, ToSocketAddrs},
    path::{Path, PathBuf},
    process::{Child, Command, Stdio},
    sync::Mutex,
    thread,
    time::{Duration, Instant, SystemTime, UNIX_EPOCH},
};

const BACKEND_JAR_RESOURCE: &str = "backend/orbit-backend.jar";
const STARTUP_TIMEOUT: Duration = Duration::from_secs(35);
const HEALTH_INTERVAL: Duration = Duration::from_millis(250);

#[derive(Clone, Serialize)]
#[serde(rename_all = "camelCase")]
pub struct BackendStatus {
    pub state: BackendStateName,
    pub base_url: Option<String>,
    pub message: Option<String>,
}

#[derive(Clone, Serialize)]
#[serde(rename_all = "camelCase")]
pub enum BackendStateName {
    Starting,
    Running,
    Failed,
}

enum BackendRuntimeState {
    Starting,
    Running { base_url: String },
    Failed { message: String },
}

pub struct BackendManager {
    state: Mutex<BackendRuntimeState>,
    child: Mutex<Option<Child>>,
    jar_path: PathBuf,
    port_file: PathBuf,
}

impl BackendManager {
    pub fn new(resource_dir: PathBuf) -> Self {
        let port_file = std::env::temp_dir().join(format!(
            "orbit-backend-{}-{}.port",
            std::process::id(),
            timestamp_millis()
        ));

        Self {
            state: Mutex::new(BackendRuntimeState::Starting),
            child: Mutex::new(None),
            jar_path: resource_dir.join(BACKEND_JAR_RESOURCE),
            port_file,
        }
    }

    pub fn start(self: &std::sync::Arc<Self>) {
        let manager = std::sync::Arc::clone(self);
        thread::spawn(move || manager.start_and_wait());
    }

    pub fn wait_for_status(&self) -> BackendStatus {
        let deadline = Instant::now() + STARTUP_TIMEOUT;
        loop {
            let status = self.status();
            if !matches!(status.state, BackendStateName::Starting) || Instant::now() >= deadline {
                return status;
            }
            thread::sleep(HEALTH_INTERVAL);
        }
    }

    pub fn stop(&self) {
        if let Ok(mut child_guard) = self.child.lock() {
            if let Some(mut child) = child_guard.take() {
                let _ = child.kill();
                let _ = child.wait();
            }
        }
        let _ = fs::remove_file(&self.port_file);
    }

    fn status(&self) -> BackendStatus {
        match &*self.state.lock().expect("backend state lock poisoned") {
            BackendRuntimeState::Starting => BackendStatus {
                state: BackendStateName::Starting,
                base_url: None,
                message: Some("Starting local Orbit backend.".to_string()),
            },
            BackendRuntimeState::Running { base_url } => BackendStatus {
                state: BackendStateName::Running,
                base_url: Some(base_url.clone()),
                message: None,
            },
            BackendRuntimeState::Failed { message } => BackendStatus {
                state: BackendStateName::Failed,
                base_url: None,
                message: Some(message.clone()),
            },
        }
    }

    fn start_and_wait(&self) {
        if let Err(error) = self.start_backend_process() {
            self.fail(error);
            return;
        }

        match self.wait_for_backend() {
            Ok(base_url) => self.running(base_url),
            Err(error) => {
                self.stop();
                self.fail(error);
            }
        }
    }

    fn start_backend_process(&self) -> Result<(), String> {
        if !self.jar_path.exists() {
            return Err(format!(
                "Orbit backend JAR is missing from app resources: {}",
                self.jar_path.display()
            ));
        }

        let _ = fs::remove_file(&self.port_file);
        let java = resolve_java_command()?;
        let child = Command::new(java)
            .arg("-jar")
            .arg(&self.jar_path)
            .arg("--server.address=127.0.0.1")
            .arg("--server.port=0")
            .arg("--spring.main.banner-mode=off")
            .arg(format!(
                "--orbit.runtime-port-file={}",
                self.port_file.display()
            ))
            .stdin(Stdio::null())
            .stdout(Stdio::null())
            .stderr(Stdio::null())
            .spawn()
            .map_err(|error| format!("Unable to start Orbit backend with local Java: {error}"))?;

        *self.child.lock().expect("backend child lock poisoned") = Some(child);
        Ok(())
    }

    fn wait_for_backend(&self) -> Result<String, String> {
        let deadline = Instant::now() + STARTUP_TIMEOUT;
        while Instant::now() < deadline {
            if let Some(exit_message) = self.child_exit_message() {
                return Err(exit_message);
            }

            if let Ok(port) = read_port_file(&self.port_file) {
                let base_url = format!("http://127.0.0.1:{port}");
                if health_check(port) {
                    return Ok(base_url);
                }
            }

            thread::sleep(HEALTH_INTERVAL);
        }

        Err("Orbit backend did not become healthy before the startup timeout.".to_string())
    }

    fn child_exit_message(&self) -> Option<String> {
        let mut child_guard = self.child.lock().expect("backend child lock poisoned");
        let child = child_guard.as_mut()?;
        match child.try_wait() {
            Ok(Some(status)) => {
                child_guard.take();
                Some(format!(
                    "Orbit backend exited before startup completed: {status}"
                ))
            }
            Ok(None) => None,
            Err(error) => Some(format!("Unable to inspect Orbit backend process: {error}")),
        }
    }

    fn running(&self, base_url: String) {
        *self.state.lock().expect("backend state lock poisoned") =
            BackendRuntimeState::Running { base_url };
    }

    fn fail(&self, message: String) {
        *self.state.lock().expect("backend state lock poisoned") =
            BackendRuntimeState::Failed { message };
    }
}

fn timestamp_millis() -> u128 {
    SystemTime::now()
        .duration_since(UNIX_EPOCH)
        .unwrap_or_default()
        .as_millis()
}

fn read_port_file(path: &Path) -> Result<u16, String> {
    let contents = fs::read_to_string(path).map_err(|error| error.to_string())?;
    contents
        .trim()
        .parse::<u16>()
        .map_err(|error| format!("Orbit backend published an invalid port: {error}"))
}

fn health_check(port: u16) -> bool {
    let address = match ("127.0.0.1", port).to_socket_addrs() {
        Ok(mut addresses) => match addresses.next() {
            Some(address) => address,
            None => return false,
        },
        Err(_) => return false,
    };

    let mut stream = match TcpStream::connect_timeout(&address, Duration::from_millis(500)) {
        Ok(stream) => stream,
        Err(_) => return false,
    };

    let _ = stream.set_read_timeout(Some(Duration::from_millis(500)));
    let _ = stream.set_write_timeout(Some(Duration::from_millis(500)));

    let request = b"GET /actuator/health HTTP/1.1\r\nHost: 127.0.0.1\r\nConnection: close\r\n\r\n";
    if stream.write_all(request).is_err() {
        return false;
    }

    let mut response = String::new();
    if stream.read_to_string(&mut response).is_err() {
        return false;
    }

    response.starts_with("HTTP/1.1 200") || response.starts_with("HTTP/1.0 200")
}

fn resolve_java_command() -> Result<OsString, String> {
    let mut candidates = Vec::new();

    if let Some(java_home) = std::env::var_os("JAVA_HOME") {
        candidates.push(
            PathBuf::from(java_home)
                .join("bin")
                .join(java_executable_name())
                .into_os_string(),
        );
    }

    #[cfg(target_os = "macos")]
    if let Some(java_home) = macos_java_home() {
        candidates.push(java_home.join("bin").join("java").into_os_string());
    }

    candidates.push(OsString::from("java"));

    for candidate in candidates {
        if java_is_compatible(&candidate) {
            return Ok(candidate);
        }
    }

    Err("Java 17 or newer is required to start the local Orbit backend.".to_string())
}

fn java_executable_name() -> &'static str {
    if cfg!(windows) {
        "java.exe"
    } else {
        "java"
    }
}

#[cfg(target_os = "macos")]
fn macos_java_home() -> Option<PathBuf> {
    let output = Command::new("/usr/libexec/java_home")
        .arg("-v")
        .arg("17+")
        .output()
        .ok()?;
    if !output.status.success() {
        return None;
    }
    let path = String::from_utf8_lossy(&output.stdout).trim().to_string();
    if path.is_empty() {
        None
    } else {
        Some(PathBuf::from(path))
    }
}

fn java_is_compatible(command: &OsString) -> bool {
    let output = match Command::new(command).arg("-version").output() {
        Ok(output) => output,
        Err(_) => return false,
    };

    let version_output = format!(
        "{}{}",
        String::from_utf8_lossy(&output.stdout),
        String::from_utf8_lossy(&output.stderr)
    );

    java_major_version(&version_output).is_some_and(|major| major >= 17)
}

fn java_major_version(output: &str) -> Option<u32> {
    let quoted = output.split('"').nth(1)?;
    let first = quoted.split('.').next()?;
    if first == "1" {
        quoted.split('.').nth(1)?.parse().ok()
    } else {
        first.parse().ok()
    }
}
