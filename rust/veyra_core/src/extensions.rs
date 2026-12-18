use crate::model::{BrowserExtension, ExtensionProfile};

pub fn built_in_extensions() -> Vec<BrowserExtension> {
    vec![
        BrowserExtension {
            id: "ext_dark_reader".into(),
            name: "Dark Reader".into(),
            author: "Veyra Labs".into(),
            description: "Applies an adaptive dark theme to bright websites while preserving natural image and video contrast.".into(),
            version: "2.4.0".into(),
            latest_version: Some("2.5.0".into()),
            update_notes: "v2.5.0: Preserves canvas charts, SVG icons, and code block contrast in dark mode.".into(),
            verified: true,
            category: "Customization".into(),
            featured: true,
            popular: true,
            recently_added: false,
            installed: true,
            enabled: false,
            host_pattern: "*".into(),
            allowed_hosts: Vec::new(),
            permissions: vec!["Modify page styling (CSS)".into(), "Run across visited websites".into()],
            privacy_note: "Runs 100% locally in WebView. Never reads passwords or transmits browsing data.".into(),
            icon_key: "DarkMode".into(),
            content_css: "html { filter: invert(0.90) hue-rotate(180deg) !important; background: #111 !important; } img, video, picture, canvas, svg { filter: invert(1) hue-rotate(180deg) !important; }".into(),
            content_js: String::new(),
        },
        BrowserExtension {
            id: "ext_ublock_lite".into(),
            name: "uBlock Origin Lite".into(),
            author: "Veyra Shield Lab".into(),
            description: "Cosmetic cleanup for cookie banners, sticky modals, paywall overlays, and locked page scroll.".into(),
            version: "1.8.2".into(),
            latest_version: Some("1.9.0".into()),
            update_notes: "v1.9.0: Improved sticky GDPR banner suppression and scroll-lock recovery.".into(),
            verified: true,
            category: "Privacy & Security".into(),
            featured: true,
            popular: true,
            recently_added: false,
            installed: true,
            enabled: true,
            host_pattern: "*".into(),
            allowed_hosts: Vec::new(),
            permissions: vec!["Hide page overlays (CSS)".into(), "Restore page scrolling (JS)".into()],
            privacy_note: "Zero network requests. Purely cosmetic DOM filtering on loaded pages.".into(),
            icon_key: "Shield".into(),
            content_css: "[class*='cookie-banner'], [id*='cookie-banner'], [class*='consent-banner'], [id*='onetrust'], .paywall-overlay { display: none !important; }".into(),
            content_js: "document.documentElement.style.overflow='auto';if(document.body){document.body.style.overflow='auto';}".into(),
        },
        BrowserExtension {
            id: "ext_focus_font".into(),
            name: "Typography & Dyslexia Focus".into(),
            author: "Veyra Studio".into(),
            description: "Improves article readability with balanced line spacing, letter tracking, and comfortable reading measure.".into(),
            version: "1.3.0".into(),
            latest_version: None,
            update_notes: String::new(),
            verified: true,
            category: "Accessibility".into(),
            featured: false,
            popular: true,
            recently_added: false,
            installed: false,
            enabled: false,
            host_pattern: "*".into(),
            allowed_hosts: Vec::new(),
            permissions: vec!["Adjust text layout & spacing (CSS)".into()],
            privacy_note: "CSS-only stylesheet enhancement. No script execution.".into(),
            icon_key: "Accessibility".into(),
            content_css: "article p, main p, article li { line-height: 1.75 !important; letter-spacing: 0.015em !important; max-width: 72ch !important; }".into(),
            content_js: String::new(),
        },
        BrowserExtension {
            id: "ext_video_boost".into(),
            name: "Media Speed & PiP Helper".into(),
            author: "Veyra Media".into(),
            description: "Enables inline playsinline video playback and unlocks native HTML5 transport controls.".into(),
            version: "1.5.0".into(),
            latest_version: None,
            update_notes: String::new(),
            verified: true,
            category: "Media & Video".into(),
            featured: true,
            popular: true,
            recently_added: false,
            installed: false,
            enabled: false,
            host_pattern: "*".into(),
            allowed_hosts: Vec::new(),
            permissions: vec!["Control HTML5 <video> elements (JS)".into()],
            privacy_note: "Only touches local DOM <video> tags. Does not inspect media accounts.".into(),
            icon_key: "PlayCircle".into(),
            content_css: "video { border-radius: 8px; }".into(),
            content_js: "document.querySelectorAll('video').forEach(function(v){v.setAttribute('playsinline','true');v.controls=true;});".into(),
        },
        BrowserExtension {
            id: "ext_adguard_social".into(),
            name: "AdGuard Social Clean".into(),
            author: "Veyra Privacy Rules".into(),
            description: "Hides intrusive social share toolbars, floating chat launchers, and newsletter intercept popups.".into(),
            version: "3.1.0".into(),
            latest_version: None,
            update_notes: String::new(),
            verified: true,
            category: "Privacy & Security".into(),
            featured: false,
            popular: false,
            recently_added: false,
            installed: false,
            enabled: false,
            host_pattern: "*".into(),
            allowed_hosts: Vec::new(),
            permissions: vec!["Hide floating widgets (CSS)".into()],
            privacy_note: "CSS cosmetic filter only. No scripts or external calls.".into(),
            icon_key: "CleaningServices".into(),
            content_css: "[class*='newsletter-popup'], [id*='intercom-container'], .addthis_toolbox, .share-buttons-floating { display: none !important; }".into(),
            content_js: String::new(),
        },
        BrowserExtension {
            id: "ext_code_copy".into(),
            name: "Right-Click & Copy Unlock".into(),
            author: "Veyra Productivity".into(),
            description: "Restores text selection, clipboard copy, and context menus on sites that disable copying.".into(),
            version: "1.1.4".into(),
            latest_version: None,
            update_notes: String::new(),
            verified: true,
            category: "Productivity".into(),
            featured: false,
            popular: true,
            recently_added: false,
            installed: false,
            enabled: false,
            host_pattern: "*".into(),
            allowed_hosts: Vec::new(),
            permissions: vec!["Override user-select CSS".into(), "Intercept copy/contextmenu listeners".into()],
            privacy_note: "Never reads clipboard contents; only unblocks native selection events.".into(),
            icon_key: "ContentCopy".into(),
            content_css: "* { user-select: text !important; -webkit-user-select: text !important; }".into(),
            content_js: "['contextmenu','copy','selectstart'].forEach(function(ev){window.addEventListener(ev,function(e){e.stopPropagation();},true);});".into(),
        },
        BrowserExtension {
            id: "ext_dom_grid".into(),
            name: "DOM Layout Inspector".into(),
            author: "Veyra DevKit".into(),
            description: "Overlays subtle CSS layout outlines on grid, flex, and section containers for frontend debugging.".into(),
            version: "1.0.2".into(),
            latest_version: None,
            update_notes: String::new(),
            verified: true,
            category: "Developer Tools".into(),
            featured: false,
            popular: false,
            recently_added: true,
            installed: false,
            enabled: false,
            host_pattern: "*".into(),
            allowed_hosts: Vec::new(),
            permissions: vec!["Inject debug CSS outlines".into()],
            privacy_note: "Visual layout debugging stylesheet only.".into(),
            icon_key: "Code".into(),
            content_css: "header, nav, main, section, article, aside, footer { outline: 1px dashed rgba(0,229,255,0.45) !important; }".into(),
            content_js: String::new(),
        },
        BrowserExtension {
            id: "ext_price_clarity".into(),
            name: "Shopping Spec & Total Clarity".into(),
            author: "Veyra Commerce Tools".into(),
            description: "Highlights pricing blocks, discount badges, and promo/coupon input fields on shopping websites.".into(),
            version: "1.0.0".into(),
            latest_version: None,
            update_notes: String::new(),
            verified: true,
            category: "Shopping".into(),
            featured: false,
            popular: false,
            recently_added: true,
            installed: false,
            enabled: false,
            host_pattern: "*".into(),
            allowed_hosts: Vec::new(),
            permissions: vec!["Highlight price & promo elements (CSS)".into()],
            privacy_note: "Strictly local styling helper. Never tracks purchases or injects affiliate links.".into(),
            icon_key: "ShoppingBag".into(),
            content_css: "[class*='price'], [data-testid*='price'], [id*='coupon'], [name*='promo'] { outline: 1.5px solid #00E5FF !important; border-radius: 4px; }".into(),
            content_js: String::new(),
        },
    ]
}

pub fn update_payload_for_extension(id: &str) -> Option<(&'static str, &'static str, &'static str)> {
    match id {
        "ext_dark_reader" => Some((
            "2.5.0",
            "html { filter: invert(0.91) hue-rotate(180deg) !important; background: #0B0E14 !important; } img, video, picture, canvas, svg, pre, code { filter: invert(1) hue-rotate(180deg) !important; }",
            "",
        )),
        "ext_ublock_lite" => Some((
            "1.9.0",
            "[class*='cookie-banner'], [id*='cookie-banner'], [class*='consent-banner'], [id*='onetrust'], [id*='sp_message_container'], .paywall-overlay, .fc-ab-root { display: none !important; }",
            "document.documentElement.style.overflow='auto';if(document.body){document.body.style.overflow='auto';document.body.classList.remove('modal-open');}",
        )),
        _ => None,
    }
}

pub fn default_extension_profiles() -> Vec<ExtensionProfile> {
    vec![
        ExtensionProfile {
            id: "prof_default".into(),
            name: "Balanced".into(),
            description: "Ad & cookie banner cleanup without altering page colors.".into(),
            enabled_extension_ids: vec!["ext_ublock_lite".into()],
        },
        ExtensionProfile {
            id: "prof_privacy_max".into(),
            name: "Privacy Max".into(),
            description: "Cosmetic ad blocking plus social/newsletter tracker cleanup.".into(),
            enabled_extension_ids: vec!["ext_ublock_lite".into(), "ext_adguard_social".into()],
        },
        ExtensionProfile {
            id: "prof_night_reading".into(),
            name: "Night Reading".into(),
            description: "Dark Reader + Typography Focus + Cookie cleanup.".into(),
            enabled_extension_ids: vec!["ext_dark_reader".into(), "ext_focus_font".into(), "ext_ublock_lite".into()],
        },
        ExtensionProfile {
            id: "prof_developer".into(),
            name: "Developer".into(),
            description: "Copy unlock + DOM Layout Inspector.".into(),
            enabled_extension_ids: vec!["ext_code_copy".into(), "ext_dom_grid".into()],
        },
    ]
}

pub fn validate_custom_extension(
    name: &str,
    host_pattern: &str,
    content_js: &str,
    content_css: &str,
) -> Result<(), String> {
    if name.trim().len() < 2 {
        return Err("Extension name must be at least 2 characters.".into());
    }
    if content_js.trim().is_empty() && content_css.trim().is_empty() {
        return Err("Provide CSS or JavaScript content for the extension.".into());
    }
    if content_js.len() > 65_536 || content_css.len() > 65_536 {
        return Err("Extension script size exceeds 64 KB limit.".into());
    }
    let hp = host_pattern.trim();
    if hp.is_empty() {
        return Err("Host permissions cannot be empty (use * for all sites).".into());
    }
    let js_lower = content_js.to_ascii_lowercase();
    if js_lower.contains("javascript:") && js_lower.contains("document.cookie") && js_lower.contains("fetch(") {
        return Err("Blocked potential credential-exfiltration pattern (cookie + network fetch).".into());
    }
    Ok(())
}

pub fn matches_extension_hosts(ext: &BrowserExtension, url: &str) -> bool {
    if !ext.allowed_hosts.is_empty() {
        return ext.allowed_hosts.iter().any(|h| matches_host(h, url));
    }
    ext.host_pattern
        .split(',')
        .map(str::trim)
        .filter(|p| !p.is_empty())
        .any(|p| matches_host(p, url))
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
        .filter(|e| e.installed && e.enabled && matches_extension_hosts(e, page_url))
        .collect();
    if active.is_empty() {
        return String::new();
    }

    let mut js = String::from("(function(){'use strict';var results=[];\n");
    for ext in active {
        let id_json = serde_json::to_string(&ext.id).unwrap_or_else(|_| "\"\"".into());
        let name_json = serde_json::to_string(&ext.name).unwrap_or_else(|_| "\"\"".into());
        js.push_str(&format!(
            "try{{\n"
        ));
        if !ext.content_css.trim().is_empty() {
            let escaped_css = serde_json::to_string(&ext.content_css).unwrap_or_else(|_| "\"\"".into());
            let style_id = serde_json::to_string(&format!("veyra-ext-{}", ext.id)).unwrap_or_else(|_| "\"veyra-ext\"".into());
            js.push_str(&format!(
                "if(!document.getElementById({style_id})){{var s=document.createElement('style');s.id={style_id};s.textContent={escaped_css};(document.head||document.documentElement).appendChild(s);}}\n"
            ));
        }
        if !ext.content_js.trim().is_empty() {
            js.push_str("(function(){");
            js.push_str(&ext.content_js);
            js.push_str("})();\n");
        }
        js.push_str(&format!(
            "results.push({{id:{id_json},name:{name_json},status:'Applied',message:'OK'}});\n}}catch(_e){{\nresults.push({{id:{id_json},name:{name_json},status:'Error',message:String(_e)}});\n}}\n"
        ));
    }
    js.push_str("return JSON.stringify(results);})();");
    js
}
