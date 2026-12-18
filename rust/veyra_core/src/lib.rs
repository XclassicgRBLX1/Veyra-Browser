pub mod blocker;
pub mod extensions;
pub mod favicon;
pub mod liquid_glass;
pub mod model;
pub mod palette;
pub mod qr;
pub mod security;
pub mod state;
pub mod storage;
pub mod url_engine;

use jni::objects::{JClass, JIntArray, JString};
use jni::sys::{jboolean, jbyteArray, jint, jintArray, jlong, jstring, JNI_FALSE, JNI_TRUE};
use jni::JNIEnv;
use state::{BrowserAction, BrowserCore};
use std::path::Path;
use std::sync::{Mutex, OnceLock};

static CORE: OnceLock<Mutex<BrowserCore>> = OnceLock::new();

fn get_rust_str(env: &mut JNIEnv, s: JString) -> String {
    env.get_string(&s)
        .map(|js| js.to_string_lossy().into_owned())
        .unwrap_or_default()
}

fn to_jstring(env: &mut JNIEnv, val: &str) -> jstring {
    env.new_string(val)
        .map(|s| s.into_raw())
        .unwrap_or(std::ptr::null_mut())
}

#[no_mangle]
pub extern "system" fn Java_com_veyra_browser_rust_VeyraNative_initCore<'local>(
    mut env: JNIEnv<'local>,
    _class: JClass<'local>,
    data_dir: JString<'local>,
    system_is_dark: jboolean,
) -> jstring {
    let dir = get_rust_str(&mut env, data_dir);
    let core = CORE.get_or_init(|| {
        Mutex::new(BrowserCore::init(
            Path::new(&dir),
            system_is_dark == JNI_TRUE,
        ))
    });
    let mut guard = core.lock().unwrap();
    let snap = guard.snapshot();
    let json = serde_json::to_string(&snap).unwrap_or_else(|_| "{}".to_string());
    to_jstring(&mut env, &json)
}

#[no_mangle]
pub extern "system" fn Java_com_veyra_browser_rust_VeyraNative_dispatchAction<'local>(
    mut env: JNIEnv<'local>,
    _class: JClass<'local>,
    action_json: JString<'local>,
) -> jstring {
    let raw = get_rust_str(&mut env, action_json);
    let Some(core) = CORE.get() else {
        return to_jstring(&mut env, "{}");
    };
    let mut guard = core.lock().unwrap();
    if let Ok(action) = serde_json::from_str::<BrowserAction>(&raw) {
        guard.dispatch(action);
    }
    let snap = guard.snapshot();
    let json = serde_json::to_string(&snap).unwrap_or_else(|_| "{}".to_string());
    to_jstring(&mut env, &json)
}

#[no_mangle]
pub extern "system" fn Java_com_veyra_browser_rust_VeyraNative_getSnapshot<'local>(
    mut env: JNIEnv<'local>,
    _class: JClass<'local>,
) -> jstring {
    let Some(core) = CORE.get() else {
        return to_jstring(&mut env, "{}");
    };
    let mut guard = core.lock().unwrap();
    let snap = guard.snapshot();
    let json = serde_json::to_string(&snap).unwrap_or_else(|_| "{}".to_string());
    to_jstring(&mut env, &json)
}

#[no_mangle]
pub extern "system" fn Java_com_veyra_browser_rust_VeyraNative_searchHistoryJson<'local>(
    mut env: JNIEnv<'local>,
    _class: JClass<'local>,
    query: JString<'local>,
) -> jstring {
    let q = get_rust_str(&mut env, query);
    let Some(core) = CORE.get() else {
        return to_jstring(&mut env, "[]");
    };
    let guard = core.lock().unwrap();
    let items = guard.search_history(&q, 6);
    let json = serde_json::to_string(&items).unwrap_or_else(|_| "[]".to_string());
    to_jstring(&mut env, &json)
}

#[no_mangle]
pub extern "system" fn Java_com_veyra_browser_rust_VeyraNative_findCredentialsJson<'local>(
    mut env: JNIEnv<'local>,
    _class: JClass<'local>,
    origin: JString<'local>,
) -> jstring {
    let orig = get_rust_str(&mut env, origin);
    let Some(core) = CORE.get() else {
        return to_jstring(&mut env, "[]");
    };
    let guard = core.lock().unwrap();
    let creds = guard.find_credentials_for_origin(&orig);
    let json = serde_json::to_string(&creds).unwrap_or_else(|_| "[]".to_string());
    to_jstring(&mut env, &json)
}

#[no_mangle]
pub extern "system" fn Java_com_veyra_browser_rust_VeyraNative_getExtensionScriptForUrl<'local>(
    mut env: JNIEnv<'local>,
    _class: JClass<'local>,
    page_url: JString<'local>,
) -> jstring {
    let url = get_rust_str(&mut env, page_url);
    let Some(core) = CORE.get() else {
        return to_jstring(&mut env, "");
    };
    let guard = core.lock().unwrap();
    let script = guard.build_extension_script_for_url(&url);
    to_jstring(&mut env, &script)
}

#[no_mangle]
pub extern "system" fn Java_com_veyra_browser_rust_VeyraNative_exportExtensionsJson<'local>(
    mut env: JNIEnv<'local>,
    _class: JClass<'local>,
) -> jstring {
    let Some(core) = CORE.get() else {
        return to_jstring(&mut env, "[]");
    };
    let guard = core.lock().unwrap();
    let json = guard.export_extensions_json();
    to_jstring(&mut env, &json)
}

#[no_mangle]
pub extern "system" fn Java_com_veyra_browser_rust_VeyraNative_computeFallbackIdentity<'local>(
    mut env: JNIEnv<'local>,
    _class: JClass<'local>,
    url_or_host: JString<'local>,
    title: JString<'local>,
) -> jstring {
    let u = get_rust_str(&mut env, url_or_host);
    let t = get_rust_str(&mut env, title);
    let (monogram, argb) = favicon::compute_fallback_identity(&u, &t);
    let out = format!("{monogram}|0x{argb:08X}");
    to_jstring(&mut env, &out)
}

#[no_mangle]
pub extern "system" fn Java_com_veyra_browser_rust_VeyraNative_exportBookmarksHtml<'local>(
    mut env: JNIEnv<'local>,
    _class: JClass<'local>,
) -> jstring {
    let Some(core) = CORE.get() else {
        return to_jstring(&mut env, "");
    };
    let guard = core.lock().unwrap();
    let html = guard.export_bookmarks_html();
    to_jstring(&mut env, &html)
}

#[no_mangle]
pub extern "system" fn Java_com_veyra_browser_rust_VeyraNative_exportFullBackupJson<'local>(
    mut env: JNIEnv<'local>,
    _class: JClass<'local>,
) -> jstring {
    let Some(core) = CORE.get() else {
        return to_jstring(&mut env, "{}");
    };
    let guard = core.lock().unwrap();
    let json = guard.export_full_backup_json();
    to_jstring(&mut env, &json)
}

#[no_mangle]
pub extern "system" fn Java_com_veyra_browser_rust_VeyraNative_allocateDownloadId<'local>(
    _env: JNIEnv<'local>,
    _class: JClass<'local>,
) -> jlong {
    let Some(core) = CORE.get() else {
        return 1000;
    };
    let mut guard = core.lock().unwrap();
    guard.allocate_download_id() as jlong
}

#[no_mangle]
pub extern "system" fn Java_com_veyra_browser_rust_VeyraNative_generateQrBytes<'local>(
    mut env: JNIEnv<'local>,
    _class: JClass<'local>,
    content: JString<'local>,
) -> jbyteArray {
    let text = get_rust_str(&mut env, content);
    let Some((size, modules)) = qr::generate_qr_matrix(&text) else {
        return std::ptr::null_mut();
    };
    let mut out = Vec::with_capacity(2 + modules.len());
    out.push((size & 0xFF) as u8);
    out.push(((size >> 8) & 0xFF) as u8);
    out.extend_from_slice(&modules);
    match env.byte_array_from_slice(&out) {
        Ok(arr) => arr.into_raw(),
        Err(_) => std::ptr::null_mut(),
    }
}

#[no_mangle]
pub extern "system" fn Java_com_veyra_browser_rust_VeyraNative_resolveInputToUrl<'local>(
    mut env: JNIEnv<'local>,
    _class: JClass<'local>,
    input: JString<'local>,
    search_template: JString<'local>,
    https_first: jboolean,
) -> jstring {
    let inp = get_rust_str(&mut env, input);
    let tpl = get_rust_str(&mut env, search_template);
    let resolved = url_engine::resolve_input_to_url(&inp, &tpl, https_first == JNI_TRUE);
    to_jstring(&mut env, &resolved)
}

#[no_mangle]
pub extern "system" fn Java_com_veyra_browser_rust_VeyraNative_extractHost<'local>(
    mut env: JNIEnv<'local>,
    _class: JClass<'local>,
    url: JString<'local>,
) -> jstring {
    let raw = get_rust_str(&mut env, url);
    let host = url_engine::extract_host(&raw);
    to_jstring(&mut env, &host)
}

#[no_mangle]
pub extern "system" fn Java_com_veyra_browser_rust_VeyraNative_extractOrigin<'local>(
    mut env: JNIEnv<'local>,
    _class: JClass<'local>,
    url: JString<'local>,
) -> jstring {
    let raw = get_rust_str(&mut env, url);
    let origin = url_engine::extract_origin(&raw);
    to_jstring(&mut env, &origin)
}

#[no_mangle]
pub extern "system" fn Java_com_veyra_browser_rust_VeyraNative_classifyRequest<'local>(
    mut env: JNIEnv<'local>,
    _class: JClass<'local>,
    request_url: JString<'local>,
    page_host: JString<'local>,
    block_ads: jboolean,
    block_trackers: jboolean,
) -> jint {
    let req = get_rust_str(&mut env, request_url);
    let host = get_rust_str(&mut env, page_host);
    blocker::classify_request(&req, &host, block_ads == JNI_TRUE, block_trackers == JNI_TRUE)
}

#[no_mangle]
pub extern "system" fn Java_com_veyra_browser_rust_VeyraNative_assessUrlThreat<'local>(
    mut env: JNIEnv<'local>,
    _class: JClass<'local>,
    url: JString<'local>,
) -> jstring {
    let raw = get_rust_str(&mut env, url);
    let reason = security::assess_url(&raw).unwrap_or("");
    to_jstring(&mut env, reason)
}

#[no_mangle]
pub extern "system" fn Java_com_veyra_browser_rust_VeyraNative_isDangerousFileName<'local>(
    mut env: JNIEnv<'local>,
    _class: JClass<'local>,
    file_name: JString<'local>,
) -> jboolean {
    let name = get_rust_str(&mut env, file_name);
    if security::is_dangerous_filename(&name) {
        JNI_TRUE
    } else {
        JNI_FALSE
    }
}

#[no_mangle]
pub extern "system" fn Java_com_veyra_browser_rust_VeyraNative_extractAdaptivePalette<'local>(
    env: JNIEnv<'local>,
    _class: JClass<'local>,
    pixels: JIntArray<'local>,
) -> jintArray {
    let len = env.get_array_length(&pixels).unwrap_or(0) as usize;
    let mut buf = vec![0i32; len.min(4096)];
    if !buf.is_empty() {
        let _ = env.get_int_array_region(&pixels, 0, &mut buf);
    }
    let result = palette::extract_adaptive_palette(&buf);
    match env.new_int_array(5) {
        Ok(arr) => {
            let _ = env.set_int_array_region(&arr, 0, &result);
            arr.into_raw()
        }
        Err(_) => std::ptr::null_mut(),
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    fn temp_dir(name: &str) -> std::path::PathBuf {
        let p = std::env::temp_dir().join(format!("veyra_v21_{name}_{}", std::process::id()));
        let _ = std::fs::remove_dir_all(&p);
        let _ = std::fs::create_dir_all(&p);
        p
    }

    #[test]
    fn workspaces_groups_split_notes_reading_list_and_qr_work() {
        let dir = temp_dir("pro_features");
        let mut core = BrowserCore::init(&dir, true);

        // Workspaces & Tab Groups
        core.dispatch(BrowserAction::CreateWorkspace {
            name: "Research".into(),
            icon_name: "School".into(),
            color_argb: 0xFF38E4FF,
        });
        core.dispatch(BrowserAction::CreateTabGroup {
            name: "Rust Docs".into(),
            category: "School".into(),
            color_argb: 0xFF3B82F6,
        });
        let snap1 = core.snapshot();
        assert!(snap1.workspaces.iter().any(|w| w.name == "Research"));
        assert!(snap1.tab_groups.iter().any(|g| g.name == "Rust Docs"));

        // Split Screen
        core.dispatch(BrowserAction::EnableSplitScreen {
            secondary_tab_id: None,
            secondary_url: Some("https://doc.rust-lang.org".into()),
        });
        let snap2 = core.snapshot();
        assert!(snap2.split_screen.enabled);
        assert!(snap2.split_screen.secondary_tab_id.is_some());

        // Extensions injection (`InstallExtension` installs & enables, `ToggleExtension` toggles off/on)
        core.dispatch(BrowserAction::InstallExtension {
            id: "ext_dark_reader".into(),
        });
        let script = core.build_extension_script_for_url("https://example.com");
        assert!(script.contains("invert(0.90)"));
        core.dispatch(BrowserAction::ToggleExtension {
            id: "ext_dark_reader".into(),
        });
        let script_after_disable = core.build_extension_script_for_url("https://example.com");
        assert!(!script_after_disable.contains("invert(0.90)"));

        // Reading List & Quick Notes (with favicon support)
        core.dispatch(BrowserAction::AddToReadingList {
            title: "The Rust Book".into(),
            url: "https://doc.rust-lang.org/book/".into(),
            favicon_url: Some("https://www.rust-lang.org/static/images/favicon-32x32.png".into()),
            excerpt: "Systems programming".into(),
        });
        core.dispatch(BrowserAction::UpsertQuickNote {
            id: None,
            title: "Study Note".into(),
            content: "Ownership & borrowing".into(),
            attached_url: Some("https://doc.rust-lang.org/book/".into()),
            pinned: true,
        });
        let snap3 = core.snapshot();
        assert_eq!(snap3.reading_list.len(), 1);
        assert_eq!(
            snap3.reading_list[0].favicon_url.as_deref(),
            Some("https://www.rust-lang.org/static/images/favicon-32x32.png")
        );
        assert_eq!(snap3.quick_notes.len(), 1);

        // Command Center customization & custom shortcuts
        assert!(!snap3.command_actions.is_empty());
        core.dispatch(BrowserAction::SetCommandCategory {
            category: "privacy_security".into(),
        });
        core.dispatch(BrowserAction::ToggleCommandPinned {
            id: "site_shield".into(),
        });
        core.dispatch(BrowserAction::ToggleCommandVisible {
            id: "share".into(),
        });
        core.dispatch(BrowserAction::AddCustomCommandShortcut {
            label: "GitHub".into(),
            category: "browser_tools".into(),
            action_type: "open_url".into(),
            payload: "github.com".into(),
            icon_key: "Link".into(),
            pinned: true,
        });
        let snap4 = core.snapshot();
        assert_eq!(snap4.last_command_category, "privacy_security");
        assert!(snap4.command_actions.iter().any(|a| a.id == "site_shield" && a.pinned));
        assert!(snap4.command_actions.iter().any(|a| a.id == "share" && !a.visible));
        assert_eq!(snap4.custom_command_shortcuts.len(), 1);
        assert_eq!(snap4.custom_command_shortcuts[0].payload, "https://github.com");

        // Extension updates, scoped host permissions, profiles, logs & validation
        core.dispatch(BrowserAction::ToggleExtension {
            id: "ext_dark_reader".into(),
        });
        core.dispatch(BrowserAction::UpdateExtension {
            id: "ext_dark_reader".into(),
        });
        core.dispatch(BrowserAction::SetExtensionHosts {
            id: "ext_dark_reader".into(),
            host_pattern: "docs.rs".into(),
            allowed_hosts: vec!["docs.rs".into()],
        });
        let scoped_hit = core.build_extension_script_for_url("https://docs.rs/veyra");
        let scoped_miss = core.build_extension_script_for_url("https://example.org");
        assert!(scoped_hit.contains("ext_dark_reader"));
        assert!(!scoped_miss.contains("ext_dark_reader"));

        core.dispatch(BrowserAction::ApplyExtensionProfile {
            id: "prof_privacy_max".into(),
        });
        core.dispatch(BrowserAction::LogExtensionExecution {
            extension_id: "ext_ublock_lite".into(),
            extension_name: "uBlock Origin Lite".into(),
            host: "example.com".into(),
            status: "Applied".into(),
            message: "OK".into(),
        });
        assert!(favicon::validate_favicon_url("https://github.com/favicon.ico"));
        assert!(!favicon::validate_favicon_url("javascript:alert(1)"));
        let (monogram, color) = favicon::compute_fallback_identity("https://sub.rust-lang.org/learn", "");
        assert_eq!(monogram, "S");
        assert_ne!(color, 0);

        core.dispatch(BrowserAction::UpsertFaviconEntry {
            host: "rust-lang.org".into(),
            icon_url: "https://www.rust-lang.org/static/images/favicon-32x32.png".into(),
            local_path: Some("/tmp/rust.png".into()),
            is_custom: false,
        });

        let snap5 = core.snapshot();
        assert_eq!(snap5.settings.active_extension_profile_id, "prof_privacy_max");
        assert_eq!(snap5.extension_logs.len(), 1);
        assert_eq!(snap5.favicon_cache.len(), 1);
        assert!(snap5.settings.liquid_glass_enabled);
        assert!(snap5.settings.all_search_engines().iter().any(|e| e.id == "qwant"));
        assert!(snap5.settings.all_search_engines().iter().any(|e| e.id == "yahoo"));

        // QR Code generation
        let qr = qr::generate_qr_matrix("https://github.com/XclassicgRBLX1/Veyra-Browser").unwrap();
        assert!(qr.0 >= 21);
        assert_eq!(qr.1.len(), qr.0 * qr.0);

        let _ = std::fs::remove_dir_all(&dir);
    }
}
