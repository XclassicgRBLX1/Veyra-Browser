use crate::model::BrowserExtension;

pub fn built_in_extensions() -> Vec<BrowserExtension> {
    vec![
        BrowserExtension {
            id: "ext_dark_reader".into(),
            name: "Dark Reader".into(),
            author: "Veyra Community".into(),
            description: "Applies an adaptive dark theme to bright websites for comfortable night reading.".into(),
            version: "2.4.0".into(),
            rating: 4.9,
            category: "Appearance".into(),
            installed: true,
            enabled: false,
            host_pattern: "*".into(),
            content_css: "html { filter: invert(0.90) hue-rotate(180deg) !important; background: #111 !important; } img, video, picture, canvas, svg { filter: invert(1) hue-rotate(180deg) !important; }".into(),
            content_js: String::new(),
        },
        BrowserExtension {
            id: "ext_ublock_lite".into(),
            name: "uBlock Origin Lite".into(),
            author: "Veyra Shield Lab".into(),
            description: "Extra aggressive cosmetic ad-banner, cookie banner, and overlay cleanup.".into(),
            version: "1.8.2".into(),
            rating: 4.9,
            category: "Privacy".into(),
            installed: true,
            enabled: true,
            host_pattern: "*".into(),
            content_css: "[class*='cookie-banner'], [id*='cookie-banner'], [class*='consent-banner'], [id*='onetrust'], .paywall-overlay { display: none !important; }".into(),
            content_js: "document.documentElement.style.overflow='auto';if(document.body){document.body.style.overflow='auto';}".into(),
        },
        BrowserExtension {
            id: "ext_focus_font".into(),
            name: "Typography Enhancer".into(),
            author: "Veyra Studio".into(),
            description: "Improves body copy line height and font smoothing on text-heavy articles.".into(),
            version: "1.2.0".into(),
            rating: 4.6,
            category: "Reading".into(),
            installed: false,
            enabled: false,
            host_pattern: "*".into(),
            content_css: "article p, main p { line-height: 1.72 !important; letter-spacing: 0.01em !important; }".into(),
            content_js: String::new(),
        },
        BrowserExtension {
            id: "ext_video_boost".into(),
            name: "Media Speed & Pip Helper".into(),
            author: "Veyra Labs".into(),
            description: "Enables inline playsinline playback and exposes clean HTML5 media controls.".into(),
            version: "1.5.0".into(),
            rating: 4.7,
            category: "Media".into(),
            installed: false,
            enabled: false,
            host_pattern: "*".into(),
            content_css: String::new(),
            content_js: "document.querySelectorAll('video').forEach(function(v){v.setAttribute('playsinline','true');v.controls=true;});".into(),
        },
        BrowserExtension {
            id: "ext_adguard_social".into(),
            name: "AdGuard Social Clean".into(),
            author: "AdGuard Rules".into(),
            description: "Hides intrusive social share widgets, floating chat bubbles, and newsletter popups.".into(),
            version: "3.1.0".into(),
            rating: 4.7,
            category: "Privacy".into(),
            installed: false,
            enabled: false,
            host_pattern: "*".into(),
            content_css: "[class*='newsletter-popup'], [id*='intercom-container'], .addthis_toolbox, .share-buttons-floating { display: none !important; }".into(),
            content_js: String::new(),
        },
        BrowserExtension {
            id: "ext_code_copy".into(),
            name: "Right-Click & Copy Unlock".into(),
            author: "Veyra Open Source".into(),
            description: "Restores text selection and context menus on sites that block copying.".into(),
            version: "1.1.4".into(),
            rating: 4.8,
            category: "Productivity".into(),
            installed: false,
            enabled: false,
            host_pattern: "*".into(),
            content_css: "* { user-select: text !important; -webkit-user-select: text !important; }".into(),
            content_js: "['contextmenu','copy','selectstart'].forEach(function(ev){window.addEventListener(ev,function(e){e.stopPropagation();},true);});".into(),
        },
    ]
}

pub fn matches_host(pattern: &str, url: &str) -> bool {
    let p = pattern.trim();
    if p.is_empty() || p == "*" || p == "<all_urls>" {
        return true;
    }
    let host = crate::url_engine::extract_host(url);
    if host.is_empty() {
        return false;
    }
    let clean = p
        .trim_start_matches("*.")
        .trim_start_matches("https://")
        .trim_start_matches("http://")
        .trim_end_matches("/*")
        .to_ascii_lowercase();
    host == clean || host.ends_with(&format!(".{clean}"))
}

pub fn build_injection_script(extensions: &[BrowserExtension], page_url: &str) -> String {
    let active: Vec<&BrowserExtension> = extensions
        .iter()
        .filter(|e| e.installed && e.enabled && matches_host(&e.host_pattern, page_url))
        .collect();
    if active.is_empty() {
        return String::new();
    }

    let mut js = String::from("(function(){try{\n");
    for ext in active {
        if !ext.content_css.trim().is_empty() {
            let escaped_css = serde_json::to_string(&ext.content_css).unwrap_or_else(|_| "\"\"".into());
            let id_lit = serde_json::to_string(&format!("veyra-ext-{}", ext.id)).unwrap_or_else(|_| "\"veyra-ext\"".into());
            js.push_str(&format!(
                "if(!document.getElementById({id_lit})){{var s=document.createElement('style');s.id={id_lit};s.textContent={escaped_css};(document.head||document.documentElement).appendChild(s);}}\n"
            ));
        }
        if !ext.content_js.trim().is_empty() {
            js.push_str("try{");
            js.push_str(&ext.content_js);
            js.push_str("}catch(_e){}\n");
        }
    }
    js.push_str("}catch(_err){}})();");
    js
}
