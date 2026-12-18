pub mod blocker;
pub mod liquid_glass;
pub mod model;
pub mod palette;
pub mod security;
pub mod state;
pub mod storage;
pub mod url_engine;

use jni::objects::{JClass, JIntArray, JString};
use jni::sys::{jboolean, jint, jintArray, jstring, JNI_FALSE, JNI_TRUE};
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
    use crate::liquid_glass::{
        GlassMaterialVariant, GlassOptions, GlassScrimState, GlassSubduedState, GlassViewManager,
    };

    fn temp_dir(name: &str) -> std::path::PathBuf {
        let p = std::env::temp_dir().join(format!("veyra_test_{name}_{}", std::process::id()));
        let _ = std::fs::remove_dir_all(&p);
        let _ = std::fs::create_dir_all(&p);
        p
    }

    #[test]
    fn browser_core_manages_tabs_bookmarks_history_and_vault() {
        let dir = temp_dir("core_state");
        {
            let mut core = BrowserCore::init(&dir, true);
            core.dispatch(BrowserAction::Navigate {
                tab_id: None,
                input: "Roblox.com".into(),
            });
            let snap = core.snapshot();
            assert_eq!(snap.tabs[0].url, "https://roblox.com");
            assert!(!snap.tabs[0].is_start_page);

            core.dispatch(BrowserAction::RecordVisit {
                title: "Roblox".into(),
                url: "https://roblox.com".into(),
            });
            core.dispatch(BrowserAction::ToggleBookmarkActive);
            core.dispatch(BrowserAction::SaveCredential {
                origin: "https://roblox.com/login".into(),
                username: "russo".into(),
                password: "secret_password_123".into(),
            });
            let snap2 = core.snapshot();
            assert_eq!(snap2.bookmarks.len(), 1);
            assert_eq!(snap2.history.len(), 1);
            assert_eq!(snap2.credentials.len(), 1);
            assert_eq!(core.find_credentials_for_origin("roblox.com").len(), 1);
        }

        // Re-initialize from disk to verify AES-256-GCM encrypted vault + JSON persistence
        let core_reloaded = BrowserCore::init(&dir, true);
        assert_eq!(core_reloaded.find_credentials_for_origin("roblox.com")[0].username, "russo");
        let _ = std::fs::remove_dir_all(&dir);
    }

    #[test]
    fn liquid_glass_manager_computes_variant_specs() {
        let mut mgr = GlassViewManager::new();
        let id = mgr.add_glass_view(GlassOptions {
            corner_radius: 24.0,
            tint_color: Some("#88CC44".into()),
            opaque: false,
            variant: GlassMaterialVariant::Dock,
            scrim_state: GlassScrimState::Dark,
            subdued_state: GlassSubduedState::Active,
        });
        assert!(mgr.set_variant(id, GlassMaterialVariant::FocusPlatter));
        assert!(mgr.set_subdued_state(id, GlassSubduedState::Subdued));
        let pal = palette::AdaptivePalette::from_manual(0xFF7BE838, 0xFF38E4FF, true);
        let spec = GlassViewManager::resolve_spec(
            &GlassOptions::default(),
            &pal,
            true,
            0.85,
            0.75,
            false,
        );
        assert!(spec.blur_radius_dp > 10.0);
        assert!(spec.refraction_strength > 0.5);
        assert!(mgr.remove_view(id));
    }

    #[test]
    fn resolves_urls_and_blocks_ads() {
        assert_eq!(
            url_engine::resolve_input_to_url("Roblox.com", "https://duckduckgo.com/?q=%s", true),
            "https://roblox.com"
        );
        assert_eq!(
            url_engine::resolve_input_to_url("rust android browser", "https://duckduckgo.com/?q=%s", true),
            "https://duckduckgo.com/?q=rust+android+browser"
        );
        assert_eq!(
            blocker::classify_request(
                "https://pagead2.googlesyndication.com/pagead/js/adsbygoogle.js",
                "example.com",
                true,
                true
            ),
            blocker::BLOCK_AD
        );
    }
}
