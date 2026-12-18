/// Adaptive Background Color Extractor (inspired by dynamic HUD theming)
/// Given sampled ARGB pixels from a wallpaper, gradient, or shader palette,
/// computes a harmonious button & surface palette:
/// [0] primaryAccentArgb   — saturated button fill matching the background hue
/// [1] secondaryAccentArgb — complementary accent for progress bars / highlights
/// [2] onAccentInkArgb     — WCAG-checked high-contrast text/icon color inside primary buttons
/// [3] panelTintArgb       — dark translucent glass panel tint harmonized with the background
/// [4] rimBorderArgb       — crisp 1dp border tint matching the background hue

#[derive(Clone, Copy, Debug, serde::Serialize, serde::Deserialize)]
pub struct AdaptivePalette {
    pub primary_accent_argb: u32,
    pub secondary_accent_argb: u32,
    pub on_accent_ink_argb: u32,
    pub panel_tint_argb: u32,
    pub rim_border_argb: u32,
}

impl AdaptivePalette {
    pub fn from_array(arr: [i32; 5]) -> Self {
        Self {
            primary_accent_argb: arr[0] as u32,
            secondary_accent_argb: arr[1] as u32,
            on_accent_ink_argb: arr[2] as u32,
            panel_tint_argb: arr[3] as u32,
            rim_border_argb: arr[4] as u32,
        }
    }

    pub fn from_manual(primary: u32, secondary: u32, is_dark: bool) -> Self {
        let lum = relative_luminance(primary as i32);
        let on_accent = if lum > 0.34 { 0xFF0B_110B } else { 0xFFF7_F9FC };
        let panel = if is_dark { 0xB80E_1216 } else { 0xCCF4_F7FB };
        let rim = (0x55 << 24) | (primary & 0x00FF_FFFF);
        Self {
            primary_accent_argb: primary,
            secondary_accent_argb: secondary,
            on_accent_ink_argb: on_accent,
            panel_tint_argb: panel,
            rim_border_argb: rim,
        }
    }
}

#[derive(Clone, Copy, Debug)]
struct Hsl {
    h: f32, // 0..360
    s: f32, // 0..1
    l: f32, // 0..1
}

fn rgb_to_hsl(r: u8, g: u8, b: u8) -> Hsl {
    let rf = r as f32 / 255.0;
    let gf = g as f32 / 255.0;
    let bf = b as f32 / 255.0;
    let max = rf.max(gf).max(bf);
    let min = rf.min(gf).min(bf);
    let l = (max + min) * 0.5;
    let d = max - min;

    if d < 1e-5 {
        return Hsl { h: 0.0, s: 0.0, l };
    }
    let s = if l > 0.5 {
        d / (2.0 - max - min)
    } else {
        d / (max + min)
    };
    let mut h = if (max - rf).abs() < 1e-5 {
        (gf - bf) / d + if gf < bf { 6.0 } else { 0.0 }
    } else if (max - gf).abs() < 1e-5 {
        (bf - rf) / d + 2.0
    } else {
        (rf - gf) / d + 4.0
    };
    h *= 60.0;
    Hsl { h, s, l }
}

fn hue_to_rgb(p: f32, q: f32, mut t: f32) -> f32 {
    if t < 0.0 {
        t += 1.0;
    }
    if t > 1.0 {
        t -= 1.0;
    }
    if t < 1.0 / 6.0 {
        return p + (q - p) * 6.0 * t;
    }
    if t < 0.5 {
        return q;
    }
    if t < 2.0 / 3.0 {
        return p + (q - p) * (2.0 / 3.0 - t) * 6.0;
    }
    p
}

fn hsl_to_argb(alpha: u8, h: f32, s: f32, l: f32) -> i32 {
    let h_norm = ((h % 360.0) + 360.0) % 360.0 / 360.0;
    let s_c = s.clamp(0.0, 1.0);
    let l_c = l.clamp(0.0, 1.0);
    let (r, g, b) = if s_c < 1e-5 {
        (l_c, l_c, l_c)
    } else {
        let q = if l_c < 0.5 {
            l_c * (1.0 + s_c)
        } else {
            l_c + s_c - l_c * s_c
        };
        let p = 2.0 * l_c - q;
        (
            hue_to_rgb(p, q, h_norm + 1.0 / 3.0),
            hue_to_rgb(p, q, h_norm),
            hue_to_rgb(p, q, h_norm - 1.0 / 3.0),
        )
    };
    pack_argb(
        alpha,
        (r * 255.0).round() as u8,
        (g * 255.0).round() as u8,
        (b * 255.0).round() as u8,
    )
}

#[inline]
fn pack_argb(a: u8, r: u8, g: u8, b: u8) -> i32 {
    (((a as u32) << 24) | ((r as u32) << 16) | ((g as u32) << 8) | (b as u32)) as i32
}

fn relative_luminance(argb: i32) -> f32 {
    let u = argb as u32;
    let r = ((u >> 16) & 0xFF) as f32 / 255.0;
    let g = ((u >> 8) & 0xFF) as f32 / 255.0;
    let b = (u & 0xFF) as f32 / 255.0;
    let lin = |c: f32| {
        if c <= 0.03928 {
            c / 12.92
        } else {
            ((c + 0.055) / 1.055).powf(2.4)
        }
    };
    0.2126 * lin(r) + 0.7152 * lin(g) + 0.0722 * lin(b)
}

pub fn extract_adaptive_palette(pixels_argb: &[i32]) -> [i32; 5] {
    if pixels_argb.is_empty() {
        // Default crisp Veyra Obsidian-Violet palette
        return [
            0xFFD45EFF_u32 as i32,
            0xFF6B8CFF_u32 as i32,
            0xFF0C0E12_u32 as i32,
            0xB20E1216_u32 as i32,
            0x4CD45EFF_u32 as i32,
        ];
    }

    // 24 hue buckets (15 degrees each) weighted by saturation & mid-tone presence
    let mut bucket_weight = [0.0f32; 24];
    let mut bucket_sat_sum = [0.0f32; 24];
    let mut bucket_hue_sum = [0.0f32; 24];

    for &px in pixels_argb {
        let u = px as u32;
        let a = (u >> 24) & 0xFF;
        if a < 32 {
            continue;
        }
        let r = ((u >> 16) & 0xFF) as u8;
        let g = ((u >> 8) & 0xFF) as u8;
        let b = (u & 0xFF) as u8;
        let hsl = rgb_to_hsl(r, g, b);

        // Ignore pure blacks, pure whites, and near-gray noise when picking vibrant accent
        if hsl.s < 0.14 || hsl.l < 0.08 || hsl.l > 0.92 {
            continue;
        }
        let idx = (((hsl.h / 15.0).floor() as usize) % 24).min(23);
        let mid_bonus = 1.0 - (hsl.l - 0.52).abs() * 1.2;
        let w = (hsl.s * hsl.s) * mid_bonus.max(0.25);
        bucket_weight[idx] += w;
        bucket_sat_sum[idx] += hsl.s * w;
        bucket_hue_sum[idx] += hsl.h * w;
    }

    let mut best_idx = 0usize;
    let mut best_w = 0.0f32;
    let mut second_idx = 0usize;
    let mut second_w = 0.0f32;

    for i in 0..24 {
        if bucket_weight[i] > best_w {
            second_w = best_w;
            second_idx = best_idx;
            best_w = bucket_weight[i];
            best_idx = i;
        } else if bucket_weight[i] > second_w {
            // Ensure secondary hue is meaningfully separated from primary (>= 30 deg)
            let dist = ((i as isize - best_idx as isize).abs()).min(24 - (i as isize - best_idx as isize).abs());
            if dist >= 2 {
                second_w = bucket_weight[i];
                second_idx = i;
            }
        }
    }

    if best_w <= 0.001 {
        // Monochrome wallpaper fallback: crisp Ice Platinum accent
        return [
            0xFFE2E8F0_u32 as i32,
            0xFF94A3B8_u32 as i32,
            0xFF0E1318_u32 as i32,
            0xB80E1216_u32 as i32,
            0x48FFFFFF_u32 as i32,
        ];
    }

    let primary_hue = bucket_hue_sum[best_idx] / bucket_weight[best_idx];
    let avg_sat = (bucket_sat_sum[best_idx] / bucket_weight[best_idx]).clamp(0.58, 0.90);

    // Tune lightness for vibrant, readable CTA pills (Cryogenic-style luminous button)
    let primary_argb = hsl_to_argb(0xFF, primary_hue, avg_sat, 0.58);

    let secondary_hue = if second_w > best_w * 0.25 {
        bucket_hue_sum[second_idx] / bucket_weight[second_idx]
    } else {
        (primary_hue + 34.0) % 360.0
    };
    let secondary_argb = hsl_to_argb(0xFF, secondary_hue, (avg_sat * 0.92).clamp(0.48, 0.86), 0.64);

    // Choose high-contrast ink for inside the primary CTA button
    let lum = relative_luminance(primary_argb);
    let on_accent_ink = if lum > 0.34 {
        0xFF0B110B_u32 as i32 // Crisp obsidian ink on bright lime/cyan/amber buttons
    } else {
        0xFFF7F9FC_u32 as i32 // Crisp white ink on deep violet/indigo/rose buttons
    };

    // Harmonized dark frosted panel tint & crisp border rim
    let panel_tint = hsl_to_argb(0xB8, primary_hue, 0.22, 0.08);
    let rim_border = hsl_to_argb(0x66, primary_hue, (avg_sat * 0.85).clamp(0.4, 0.85), 0.68);

    [
        primary_argb,
        secondary_argb,
        on_accent_ink,
        panel_tint,
        rim_border,
    ]
}
