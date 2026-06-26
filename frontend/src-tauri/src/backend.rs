use serde::Serialize;
use std::{
    ffi::OsString,
    fs::{self, OpenOptions},
    io::{Read, Write},
    net::{TcpStream, ToSocketAddrs},
    path::{Path, PathBuf},
    process::{Child, Command, Stdio},
    sync::Mutex,
    thread,
    time::{Duration, Instant, SystemTime, UNIX_EPOCH},
};

const BACKEND_JAR_RESOURCE: &str = "backend/orbit-backend.jar";
const BACKEND_LOG_FILE: &str = "orbit-backend.log";
const SIDECAR_AUTH_ENV: &str = "ORBIT_SIDECAR_AUTH_TOKEN";
const SIDECAR_AUTH_TOKEN_BYTES: usize = 32;
const STARTUP_TIMEOUT: Duration = Duration::from_secs(35);
const HEALTH_INTERVAL: Duration = Duration::from_millis(250);

#[derive(Clone, Serialize)]
#[serde(rename_all = "camelCase")]
pub struct BackendStatus {
    pub state: BackendStateName,
    pub base_url: Option<String>,
    pub message: Option<String>,
    pub log_path: Option<String>,
    pub auth_token: Option<String>,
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
    auth_token: String,
    jar_path: PathBuf,
    log_path: PathBuf,
    port_file: PathBuf,
}

impl BackendManager {
    pub fn new(resource_dir: PathBuf, log_dir: PathBuf) -> Self {
        let port_file = std::env::temp_dir().join(format!(
            "orbit-backend-{}-{}.port",
            std::process::id(),
            timestamp_millis()
        ));

        Self {
            state: Mutex::new(BackendRuntimeState::Starting),
            child: Mutex::new(None),
            auth_token: generate_sidecar_auth_token()
                .expect("secure random token generation failed"),
            jar_path: resource_dir.join(BACKEND_JAR_RESOURCE),
            log_path: log_dir.join(BACKEND_LOG_FILE),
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
                message: Some(format!(
                    "Starting local Orbit backend. Log: {}",
                    self.log_path.display()
                )),
                log_path: Some(self.log_path.display().to_string()),
                auth_token: None,
            },
            BackendRuntimeState::Running { base_url } => BackendStatus {
                state: BackendStateName::Running,
                base_url: Some(base_url.clone()),
                message: None,
                log_path: Some(self.log_path.display().to_string()),
                auth_token: Some(self.auth_token.clone()),
            },
            BackendRuntimeState::Failed { message } => BackendStatus {
                state: BackendStateName::Failed,
                base_url: None,
                message: Some(message.clone()),
                log_path: Some(self.log_path.display().to_string()),
                auth_token: None,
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
        self.reset_log_file()?;
        self.append_log_line("Preparing Orbit backend sidecar.");
        self.append_log_line(&format!("Backend JAR: {}", self.jar_path.display()));
        self.append_log_line(&format!("Runtime port file: {}", self.port_file.display()));
        self.append_log_line("Sidecar API authentication is enabled for /api routes.");

        if !self.jar_path.exists() {
            let message = format!(
                "Orbit backend JAR is missing from app resources at {}. Rebuild the Tauri app so the backend JAR is staged. Log: {}",
                self.jar_path.display(),
                self.log_path.display()
            );
            self.append_log_line(&message);
            return Err(message);
        }

        let _ = fs::remove_file(&self.port_file);
        let java = resolve_java_command().map_err(|message| {
            let message = format!("{message} Log: {}", self.log_path.display());
            self.append_log_line(&message);
            message
        })?;
        self.append_log_line(&format!(
            "Starting backend with Java command: {}",
            java.to_string_lossy()
        ));

        let stdout = self.process_log_stdio()?;
        let stderr = self.process_log_stdio()?;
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
            .env(SIDECAR_AUTH_ENV, &self.auth_token)
            .stdin(Stdio::null())
            .stdout(stdout)
            .stderr(stderr)
            .spawn()
            .map_err(|error| {
                let message = format!(
                    "Unable to start Orbit backend with local Java: {error}. Log: {}",
                    self.log_path.display()
                );
                self.append_log_line(&message);
                message
            })?;

        *self.child.lock().expect("backend child lock poisoned") = Some(child);
        Ok(())
    }

    fn wait_for_backend(&self) -> Result<String, String> {
        let deadline = Instant::now() + STARTUP_TIMEOUT;
        let mut last_port = None;
        while Instant::now() < deadline {
            if let Some(exit_message) = self.child_exit_message() {
                return Err(exit_message);
            }

            if let Ok(port) = read_port_file(&self.port_file) {
                last_port = Some(port);
                let base_url = format!("http://127.0.0.1:{port}");
                if health_check(port) {
                    self.append_log_line(&format!("Backend health check passed at {base_url}."));
                    return Ok(base_url);
                }
            }

            thread::sleep(HEALTH_INTERVAL);
        }

        let message = match last_port {
            Some(port) => format!(
                "Orbit backend did not become healthy within {} seconds after publishing port {port}. Log: {}",
                STARTUP_TIMEOUT.as_secs(),
                self.log_path.display()
            ),
            None => format!(
                "Orbit backend did not publish a port or become healthy within {} seconds. Log: {}",
                STARTUP_TIMEOUT.as_secs(),
                self.log_path.display()
            ),
        };
        self.append_log_line(&message);
        Err(message)
    }

    fn child_exit_message(&self) -> Option<String> {
        let mut child_guard = self.child.lock().expect("backend child lock poisoned");
        let child = child_guard.as_mut()?;
        match child.try_wait() {
            Ok(Some(status)) => {
                child_guard.take();
                let message = format!(
                    "Orbit backend exited before health was ready with status {status}. Log: {}{}",
                    self.log_path.display(),
                    self.recent_log_excerpt()
                );
                self.append_log_line(&message);
                Some(message)
            }
            Ok(None) => None,
            Err(error) => {
                let message = format!(
                    "Unable to inspect Orbit backend process: {error}. Log: {}",
                    self.log_path.display()
                );
                self.append_log_line(&message);
                Some(message)
            }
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

    fn reset_log_file(&self) -> Result<(), String> {
        if let Some(parent) = self.log_path.parent() {
            fs::create_dir_all(parent).map_err(|error| {
                format!(
                    "Unable to create Orbit backend log directory at {}: {error}",
                    parent.display()
                )
            })?;
        }

        let mut file = OpenOptions::new()
            .create(true)
            .write(true)
            .truncate(true)
            .open(&self.log_path)
            .map_err(|error| {
                format!(
                    "Unable to create Orbit backend log file at {}: {error}",
                    self.log_path.display()
                )
            })?;
        writeln!(file, "Orbit backend sidecar log").map_err(|error| {
            format!(
                "Unable to write Orbit backend log file at {}: {error}",
                self.log_path.display()
            )
        })?;
        Ok(())
    }

    fn process_log_stdio(&self) -> Result<Stdio, String> {
        OpenOptions::new()
            .create(true)
            .append(true)
            .open(&self.log_path)
            .map(Stdio::from)
            .map_err(|error| {
                format!(
                    "Unable to open Orbit backend log file at {}: {error}",
                    self.log_path.display()
                )
            })
    }

    fn append_log_line(&self, message: &str) {
        if let Ok(mut file) = OpenOptions::new()
            .create(true)
            .append(true)
            .open(&self.log_path)
        {
            let _ = writeln!(file, "{message}");
        }
    }

    fn recent_log_excerpt(&self) -> String {
        let Ok(contents) = fs::read_to_string(&self.log_path) else {
            return String::new();
        };

        let lines: Vec<&str> = contents.lines().rev().take(5).collect();
        if lines.is_empty() {
            return String::new();
        }

        format!(
            " Recent log: {}",
            lines.into_iter().rev().collect::<Vec<_>>().join(" | ")
        )
    }
}

fn timestamp_millis() -> u128 {
    SystemTime::now()
        .duration_since(UNIX_EPOCH)
        .unwrap_or_default()
        .as_millis()
}

fn generate_sidecar_auth_token() -> Result<String, String> {
    let mut bytes = [0_u8; SIDECAR_AUTH_TOKEN_BYTES];
    getrandom::fill(&mut bytes).map_err(|error| {
        format!("Unable to generate Orbit sidecar authentication token: {error}")
    })?;
    Ok(hex_encode(&bytes))
}

fn hex_encode(bytes: &[u8]) -> String {
    const HEX: &[u8; 16] = b"0123456789abcdef";
    let mut encoded = String::with_capacity(bytes.len() * 2);
    for byte in bytes {
        encoded.push(HEX[(byte >> 4) as usize] as char);
        encoded.push(HEX[(byte & 0x0f) as usize] as char);
    }
    encoded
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

#[derive(Debug, PartialEq)]
enum JavaProbeResult {
    Compatible,
    NotFound,
    VersionTooOld { major: u32, detail: String },
    VersionUnclear { detail: String },
}

fn resolve_java_command() -> Result<OsString, String> {
    let candidates = java_candidates();
    let mut diagnostics = Vec::new();

    for (label, command) in candidates {
        match probe_java(&command) {
            JavaProbeResult::Compatible => return Ok(command),
            JavaProbeResult::NotFound => diagnostics.push(format!("{label} was not found")),
            JavaProbeResult::VersionTooOld { major, detail } => diagnostics.push(format!(
                "{label} is Java {major}, but Orbit requires Java 17 or newer ({detail})"
            )),
            JavaProbeResult::VersionUnclear { detail } => diagnostics.push(format!(
                "{label} did not report a usable Java version ({detail})"
            )),
        }
    }

    let summary = java_resolution_error(&diagnostics);
    Err(summary)
}

fn java_candidates() -> Vec<(String, OsString)> {
    let mut candidates = Vec::new();

    if let Some(java_home) = std::env::var_os("JAVA_HOME") {
        let command = PathBuf::from(java_home)
            .join("bin")
            .join(java_executable_name())
            .into_os_string();
        candidates.push(("JAVA_HOME".to_string(), command));
    }

    #[cfg(target_os = "macos")]
    if let Some(java_home) = macos_java_home() {
        candidates.push((
            "/usr/libexec/java_home -v 17+".to_string(),
            java_home.join("bin").join("java").into_os_string(),
        ));
    }

    candidates.push(("PATH java".to_string(), OsString::from("java")));
    candidates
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

fn probe_java(command: &OsString) -> JavaProbeResult {
    let output = match Command::new(command).arg("-version").output() {
        Ok(output) => output,
        Err(_) => return JavaProbeResult::NotFound,
    };

    let version_output = format!(
        "{}{}",
        String::from_utf8_lossy(&output.stdout),
        String::from_utf8_lossy(&output.stderr)
    );

    match java_major_version(&version_output) {
        Some(major) if major >= 17 => JavaProbeResult::Compatible,
        Some(major) => JavaProbeResult::VersionTooOld {
            major,
            detail: first_java_version_line(&version_output),
        },
        None => JavaProbeResult::VersionUnclear {
            detail: first_java_version_line(&version_output),
        },
    }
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

fn first_java_version_line(output: &str) -> String {
    output
        .lines()
        .next()
        .map(str::trim)
        .filter(|line| !line.is_empty())
        .unwrap_or("no version output")
        .to_string()
}

fn java_resolution_error(diagnostics: &[String]) -> String {
    if diagnostics
        .iter()
        .all(|item| item.contains("was not found"))
    {
        return "Java was not found. Orbit requires Java 17 or newer to start the local backend. Install Java 17+ and make sure `java` is available on PATH or JAVA_HOME points to a JDK.".to_string();
    }

    format!(
        "Java 17 or newer is required to start the local Orbit backend. Checked candidates: {}",
        diagnostics.join("; ")
    )
}

#[cfg(test)]
mod tests {
    use super::{generate_sidecar_auth_token, java_major_version, java_resolution_error};

    #[test]
    fn parses_modern_java_major_versions() {
        assert_eq!(
            java_major_version(r#"openjdk version "17.0.9" 2023-10-17"#),
            Some(17)
        );
        assert_eq!(
            java_major_version(r#"openjdk version "21.0.1" 2023-10-17"#),
            Some(21)
        );
    }

    #[test]
    fn parses_legacy_java_major_versions() {
        assert_eq!(java_major_version(r#"java version "1.8.0_402""#), Some(8));
    }

    #[test]
    fn explains_missing_java_separately() {
        let message = java_resolution_error(&[
            "JAVA_HOME was not found".to_string(),
            "PATH java was not found".to_string(),
        ]);

        assert!(message.contains("Java was not found"));
        assert!(message.contains("Java 17 or newer"));
    }

    #[test]
    fn includes_candidate_diagnostics_for_old_java() {
        let message = java_resolution_error(&[
            "PATH java is Java 11, but Orbit requires Java 17 or newer".to_string(),
        ]);

        assert!(message.contains("Checked candidates"));
        assert!(message.contains("Java 11"));
    }

    #[test]
    fn generates_hex_sidecar_auth_token() {
        let token = generate_sidecar_auth_token().expect("token should be generated");

        assert_eq!(token.len(), 64);
        assert!(token.chars().all(|character| character.is_ascii_hexdigit()));
    }
}
