use url::Url;

const DANGEROUS_EXTENSIONS: &[&str] = &[
    "apk", "exe", "msi", "bat", "cmd", "sh", "dex", "jar", "scr", "vbs", "ps1", "dmg",
];

const SUSPICIOUS_DOMAINS: &[&str] = &[
    "testsafebrowsing.appspot.com",
    "malware.testing.google.test",
    "phishing.testing.google.test",
];

pub fn assess_url(raw_url: &str) -> Option<&'static str> {
    let trimmed = raw_url.trim();
    if trimmed.is_empty() {
        return None;
    }
    let lower = trimmed.to_ascii_lowercase();
    if lower.starts_with("javascript:") || lower.starts_with("vbscript:") {
        return Some("Blocked potentially unsafe script navigation scheme.");
    }

    if let Ok(parsed) = Url::parse(trimmed) {
        let host = parsed.host_str().unwrap_or("").to_ascii_lowercase();
        if SUSPICIOUS_DOMAINS
            .iter()
            .any(|d| host == *d || host.ends_with(&format!(".{d}")))
        {
            return Some("Flagged by VEYRA Safe Browsing threat intelligence.");
        }

        if host.contains("xn--")
            && (host.contains("login")
                || host.contains("bank")
                || host.contains("paypal")
                || host.contains("google"))
        {
            return Some("Suspicious internationalized domain (possible homograph spoofing).");
        }

        if !parsed.username().is_empty() && parsed.username().contains('.') {
            return Some("Deceptive URL containing embedded '@' host spoofing.");
        }
    }

    None
}

pub fn is_dangerous_filename(file_name: &str) -> bool {
    let ext = file_name
        .rsplit('.')
        .next()
        .unwrap_or("")
        .to_ascii_lowercase();
    DANGEROUS_EXTENSIONS.contains(&ext.as_str())
}
