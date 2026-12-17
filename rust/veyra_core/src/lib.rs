pub mod blocker;
pub mod palette;
pub mod security;
pub mod url_engine;

use jni::objects::{JClass, JIntArray, JString};
use jni::sys::{jboolean, jint, jintArray, jstring, JNI_FALSE, JNI_TRUE};
use jni::JNIEnv;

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

    #[test]
    fn resolves_urls_and_queries() {
        assert_eq!(
            url_engine::resolve_input_to_url("Roblox.com", "https://duckduckgo.com/?q=%s", true),
            "https://roblox.com"
        );
        assert_eq!(
            url_engine::resolve_input_to_url("http://wikipedia.org", "https://duckduckgo.com/?q=%s", true),
            "https://wikipedia.org"
        );
        assert_eq!(
            url_engine::resolve_input_to_url("localhost:3000", "https://duckduckgo.com/?q=%s", true),
            "http://localhost:3000"
        );
        assert_eq!(
            url_engine::resolve_input_to_url("192.168.1.10:8080", "https://duckduckgo.com/?q=%s", true),
            "http://192.168.1.10:8080"
        );
        assert_eq!(
            url_engine::resolve_input_to_url("rust browser engine", "https://duckduckgo.com/?q=%s", true),
            "https://duckduckgo.com/?q=rust+browser+engine"
        );
    }

    #[test]
    fn blocks_ads_and_trackers_only_third_party() {
        assert_eq!(
            blocker::classify_request(
                "https://pagead2.googlesyndication.com/pagead/js/adsbygoogle.js",
                "example.com",
                true,
                true
            ),
            blocker::BLOCK_AD
        );
        assert_eq!(
            blocker::classify_request(
                "https://www.google-analytics.com/analytics.js",
                "example.com",
                true,
                true
            ),
            blocker::BLOCK_TRACKER
        );
        assert_eq!(
            blocker::classify_request(
                "https://github.com/assets/main.js",
                "github.com",
                true,
                true
            ),
            blocker::BLOCK_NONE
        );
    }

    #[test]
    fn detects_threats_and_dangerous_extensions() {
        assert!(security::assess_url("javascript:alert(1)").is_some());
        assert!(security::assess_url("https://bank.com@evil.example/auth").is_some());
        assert!(security::assess_url("https://developer.android.com").is_none());
        assert!(security::is_dangerous_filename("app-release.apk"));
        assert!(!security::is_dangerous_filename("photo.webp"));
    }

    #[test]
    fn extracts_green_accent_from_green_wallpaper() {
        // Sample vibrant forest green pixels
        let pixels = vec![0xFF7BE838_u32 as i32; 64];
        let pal = palette::extract_adaptive_palette(&pixels);
        let primary = pal[0] as u32;
        let g = (primary >> 8) & 0xFF;
        let r = (primary >> 16) & 0xFF;
        let b = primary & 0xFF;
        assert!(g > r && g > b, "Expected green-dominant accent, got #{primary:08X}");
        // Bright green should pick dark obsidian ink
        assert_eq!(pal[2] as u32, 0xFF0B110B);
    }
}
