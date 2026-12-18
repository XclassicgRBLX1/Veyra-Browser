use qrcode::{EcLevel, QrCode};

/// Generates a QR code matrix in Rust:
/// returns (dimension, flat Vec<u8> of 0/1 modules)
pub fn generate_qr_matrix(content: &str) -> Option<(usize, Vec<u8>)> {
    let trimmed = content.trim();
    if trimmed.is_empty() {
        return None;
    }
    let code = QrCode::with_error_correction_level(trimmed.as_bytes(), EcLevel::M).ok()?;
    let width = code.width();
    let colors = code.to_colors();
    let modules = colors
        .into_iter()
        .map(|c| match c {
            qrcode::Color::Dark => 1u8,
            qrcode::Color::Light => 0u8,
        })
        .collect();
    Some((width, modules))
}
