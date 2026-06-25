mod backend;

use backend::{BackendManager, BackendStatus};
use std::sync::Arc;
use tauri::{Manager, RunEvent, State};

#[tauri::command]
fn backend_status(manager: State<'_, Arc<BackendManager>>) -> BackendStatus {
    manager.wait_for_status()
}

pub fn run() {
    let app = tauri::Builder::default()
        .plugin(tauri_plugin_opener::init())
        .invoke_handler(tauri::generate_handler![backend_status])
        .setup(|app| {
            let backend_manager = Arc::new(BackendManager::new(
                app.path().resource_dir()?,
                app.path().app_log_dir()?,
            ));
            backend_manager.start();
            app.manage(backend_manager);
            Ok(())
        })
        .build(tauri::generate_context!())
        .expect("error while building Orbit desktop app");

    app.run(|app_handle, event| {
        if let RunEvent::Exit = event {
            if let Some(manager) = app_handle.try_state::<Arc<BackendManager>>() {
                manager.stop();
            }
        }
    });
}
