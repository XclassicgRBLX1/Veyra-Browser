use url::Url;

pub fn percent_encode_query(input: &str) -> String {
    let mut out = String::with_capacity(input.len() * 2);
    for byte in input.as_bytes() {
        match *byte {
            b'A'..=b'Z' | b'a'..=b'z' | b'0'..=b'9' | b'-' | b'_' | b'.' | b'~' => {
                out.push(*byte as char);
            }
            b' ' => out.push('+'),
            b => {
                out.push('%');
                let hi = (b >> 4) & 0x0F;
                let lo = b & 0x0F;
                out.push(hex_char(hi));
                out.push(hex_char(lo));
            }
        }
    }
    out
}

#[inline]
fn hex_char(nibble: u8) -> char {
    match nibble {
        0..=9 => (b'0' + nibble) as char,
        _ => (b'A' + (nibble - 10)) as char,
    }
}

pub fn is_ipv4_host(input: &str) -> bool {
    let host_part = input.split('/').next().unwrap_or("");
    let ip_part = host_part.split(':').next().unwrap_or("");
    let parts: Vec<&str> = ip_part.split('.').collect();
    if parts.len() != 4 {
        return false;
    }
    parts.iter().all(|p| !p.is_empty() && p.parse::<u8>().is_ok())
}

pub fn looks_like_domain(input: &str) -> bool {
    if input.contains(' ') || input.starts_with('.') || input.ends_with('.') {
        return false;
    }
    let host_and_port = input.split('/').next().unwrap_or("");
    let host = host_and_port.split(':').next().unwrap_or("");
    if host.is_empty() || !host.contains('.') {
        return false;
    }
    let labels: Vec<&str> = host.split('.').collect();
    if labels.len() < 2 {
        return false;
    }
    let tld = labels.last().copied().unwrap_or("");
    if tld.len() < 2 || !tld.chars().all(|c| c.is_ascii_alphanumeric()) {
        return false;
    }
    labels.iter().all(|lbl| {
        !lbl.is_empty()
            && !lbl.starts_with('-')
            && !lbl.ends_with('-')
            && lbl.chars().all(|c| c.is_ascii_alphanumeric() || c == '-')
    })
}

pub fn is_local_address(raw_url: &str) -> bool {
    let host = extract_host(raw_url);
    host == "localhost"
        || host.starts_with("127.")
        || host.starts_with("192.168.")
        || host.starts_with("10.")
        || host == "::1"
}

pub fn extract_host(raw_url: &str) -> String {
    let trimmed = raw_url.trim();
    if trimmed.is_empty() {
        return String::new();
    }
    let candidate = if trimmed.contains("://") {
        trimmed.to_string()
    } else {
        format!("https://{trimmed}")
    };
    Url::parse(&candidate)
        .ok()
        .and_then(|u| u.host_str().map(|h| h.to_ascii_lowercase()))
        .unwrap_or_default()
}

pub fn extract_origin(raw_url: &str) -> String {
    let trimmed = raw_url.trim();
    if trimmed.is_empty() {
        return String::new();
    }
    if let Ok(parsed) = Url::parse(trimmed) {
        if let Some(host) = parsed.host_str() {
            let scheme = parsed.scheme();
            return match parsed.port() {
                Some(port) => format!("{scheme}://{host}:{port}"),
                None => format!("{scheme}://{host}"),
            };
        }
    }
    String::new()
}

pub fn format_display_host(raw_url: &str) -> String {
    let host = extract_host(raw_url);
    let stripped = host.strip_prefix("www.").unwrap_or(&host);
    if stripped.is_empty() {
        raw_url.to_string()
    } else {
        stripped.to_string()
    }
}

pub fn resolve_input_to_url(input: &str, search_template: &str, https_first: bool) -> String {
    let trimmed = input.trim();
    if trimmed.is_empty() {
        return String::new();
    }
    if trimmed.eq_ignore_ascii_case("about:blank") {
        return "about:blank".to_string();
    }

    let lower = trimmed.to_ascii_lowercase();
    if lower.starts_with("https://")
        || lower.starts_with("http://")
        || lower.starts_with("file://")
        || lower.starts_with("data:")
    {
        if https_first && lower.starts_with("http://") && !is_local_address(trimmed) {
            return format!("https://{}", &trimmed[7..]);
        }
        return trimmed.to_string();
    }

    if lower.starts_with("localhost") || is_ipv4_host(trimmed) {
        return format!("http://{trimmed}");
    }

    if looks_like_domain(trimmed) {
        let scheme = if https_first { "https" } else { "http" };
        // Normalize host portion to lowercase while preserving path/query case
        if let Some(slash_idx) = trimmed.find('/') {
            let (host_part, rest) = trimmed.split_at(slash_idx);
            return format!("{scheme}://{}{rest}", host_part.to_ascii_lowercase());
        }
        return format!("{scheme}://{}", trimmed.to_ascii_lowercase());
    }

    let encoded = percent_encode_query(trimmed);
    if search_template.contains("%s") {
        search_template.replace("%s", &encoded)
    } else {
        format!("{search_template}{encoded}")
    }
}
