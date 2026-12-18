use crate::model::{FaviconEntry, SearchEngine};
use crate::url_engine::extract_host;

/// Validates a remote or inline image favicon URL for safe loading without script execution.
pub fn validate_favicon_url(raw: &str) -> bool {
    let trimmed = raw.trim();
    if trimmed.is_empty() || trimmed.len() > 16_384 {
        return false;
    }
    let lower = trimmed.to_ascii_lowercase();
    if lower.starts_with("https://") || lower.starts_with("http://") {
        // Reject embedded credentials or dangerous extensions/query tricks
        return !lower.contains("@") && !lower.starts_with("http://javascript:");
    }
    if lower.starts_with("data:image/png;base64,")
        || lower.starts_with("data:image/jpeg;base64,")
        || lower.starts_with("data:image/webp;base64,")
        || lower.starts_with("data:image/x-icon;base64,")
        || lower.starts_with("data:image/gif;base64,")
    {
        return true;
    }
    false
}

/// Computes deterministic fallback icon identity (monogram + ARGB tint) entirely in Rust.
pub fn compute_fallback_identity(url_or_host: &str, title: &str) -> (String, u32) {
    const PALETTE: [u32; 7] = [
        0xFF00E5FF, // Electric Cyan
        0xFF3B82F6, // Electric Blue
        0xFFD95BFF, // Electric Purple
        0xFF34E89E, // Mint
        0xFFFF7849, // Coral
        0xFFEC4899, // Magenta
        0xFFA855F7, // Violet
    ];
    let host = extract_host(url_or_host);
    let clean = host.strip_prefix("www.").unwrap_or(&host);
    let seed = if clean.is_empty() { title.trim() } else { clean };
    let monogram = seed
        .chars()
        .find(|c| c.is_alphanumeric())
        .map(|c| c.to_ascii_uppercase().to_string())
        .unwrap_or_else(|| "V".to_string());

    let mut hash: u32 = 2166136261;
    for b in seed.as_bytes() {
        hash ^= *b as u32;
        hash = hash.wrapping_mul(16777619);
    }
    let color = PALETTE[(hash as usize) % PALETTE.len()];
    (monogram, color)
}

/// Resolves the best known favicon URL for a search engine without third-party tracking.
pub fn default_engine_icon_url(engine: &SearchEngine) -> Option<String> {
    if let Some(ref custom) = engine.custom_icon_uri {
        if !custom.trim().is_empty() {
            return Some(custom.clone());
        }
    }
    if let Some(ref icon) = engine.icon_url {
        if validate_favicon_url(icon) {
            return Some(icon.clone());
        }
    }
    let host = extract_host(&engine.search_url_template);
    if host.is_empty() {
        None
    } else {
        Some(format!("https://{host}/favicon.ico"))
    }
}

pub fn is_favicon_stale(entry: &FaviconEntry, now_ms: u64, ttl_hours: u32) -> bool {
    let ttl_ms = (ttl_hours.max(1) as u64) * 3_600_000;
    now_ms.saturating_sub(entry.updated_at_ms) > ttl_ms
}
