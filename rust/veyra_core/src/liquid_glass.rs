//! VEYRA Liquid Glass Material System in Rust
//! Modeled on Stapxs/liquid-glass-rs (`GlassMaterialVariant`, `GlassOptions`,
//! `scrim_state`, `subdued_state`, and `GlassViewManager`), adapted for Android
//! AGSL refraction shaders, RenderEffect backdrop blur, and adaptive background palettes.

use crate::palette::AdaptivePalette;
use serde::{Deserialize, Serialize};
use std::collections::HashMap;
use std::sync::atomic::{AtomicI32, Ordering};

#[derive(Debug, Clone, Copy, PartialEq, Eq, Hash, Serialize, Deserialize)]
#[serde(rename_all = "SCREAMING_SNAKE_CASE")]
#[repr(i32)]
pub enum GlassMaterialVariant {
    Regular = 0,
    Clear = 1,
    Dock = 2,
    AppIcons = 3,
    Widgets = 4,
    ControlCenter = 8,
    FocusBorder = 13,
    FocusPlatter = 14,
    Sidebar = 16,
    Control = 19,
    Slider = 21,
    CartouchePopover = 23,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
#[repr(i32)]
pub enum GlassScrimState {
    None = 0,
    Light = 1,
    Dark = 2,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
#[repr(i32)]
pub enum GlassSubduedState {
    Active = 0,
    Subdued = 1,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct GlassOptions {
    pub corner_radius: f32,
    pub tint_color: Option<String>,
    pub opaque: bool,
    pub variant: GlassMaterialVariant,
    pub scrim_state: GlassScrimState,
    pub subdued_state: GlassSubduedState,
}

impl Default for GlassOptions {
    fn default() -> Self {
        Self {
            corner_radius: 18.0,
            tint_color: None,
            opaque: false,
            variant: GlassMaterialVariant::Regular,
            scrim_state: GlassScrimState::None,
            subdued_state: GlassSubduedState::Active,
        }
    }
}

/// Resolved physical glass parameters consumed by Android's AGSL shader & Compose renderer.
#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct GlassRenderSpec {
    pub corner_radius_dp: f32,
    pub blur_radius_dp: f32,
    pub refraction_strength: f32,
    pub chromatic_dispersion: f32,
    pub fill_argb: u32,
    pub top_rim_argb: u32,
    pub bottom_rim_argb: u32,
    pub inner_sheen_argb: u32,
    pub scrim_argb: u32,
}

pub struct GlassViewManager {
    next_id: AtomicI32,
    views: HashMap<i32, GlassOptions>,
}

impl Default for GlassViewManager {
    fn default() -> Self {
        Self::new()
    }
}

impl GlassViewManager {
    pub fn new() -> Self {
        Self {
            next_id: AtomicI32::new(1),
            views: HashMap::new(),
        }
    }

    pub fn add_glass_view(&mut self, options: GlassOptions) -> i32 {
        let id = self.next_id.fetch_add(1, Ordering::Relaxed);
        self.views.insert(id, options);
        id
    }

    pub fn set_variant(&mut self, view_id: i32, variant: GlassMaterialVariant) -> bool {
        if let Some(opts) = self.views.get_mut(&view_id) {
            opts.variant = variant;
            true
        } else {
            false
        }
    }

    pub fn set_scrim_state(&mut self, view_id: i32, state: GlassScrimState) -> bool {
        if let Some(opts) = self.views.get_mut(&view_id) {
            opts.scrim_state = state;
            true
        } else {
            false
        }
    }

    pub fn set_subdued_state(&mut self, view_id: i32, state: GlassSubduedState) -> bool {
        if let Some(opts) = self.views.get_mut(&view_id) {
            opts.subdued_state = state;
            true
        } else {
            false
        }
    }

    pub fn remove_view(&mut self, view_id: i32) -> bool {
        self.views.remove(&view_id).is_some()
    }

    pub fn resolve_spec(
        options: &GlassOptions,
        palette: &AdaptivePalette,
        is_dark: bool,
        intensity: f32,
        refraction: f32,
        high_contrast: bool,
    ) -> GlassRenderSpec {
        let (base_alpha, base_blur, base_refract, chromatic) = match options.variant {
            GlassMaterialVariant::Dock => (0.76f32, 22.0f32, 0.92f32, 0.36f32),
            GlassMaterialVariant::Widgets => (0.62, 18.0, 0.78, 0.25),
            GlassMaterialVariant::ControlCenter => (0.86, 24.0, 0.85, 0.30),
            GlassMaterialVariant::FocusBorder | GlassMaterialVariant::FocusPlatter => {
                (0.80, 20.0, 0.95, 0.42)
            }
            GlassMaterialVariant::Clear => (0.42, 14.0, 0.65, 0.22),
            GlassMaterialVariant::CartouchePopover => (0.94, 20.0, 0.55, 0.15),
            GlassMaterialVariant::Control | GlassMaterialVariant::Slider => (0.68, 12.0, 0.60, 0.18),
            GlassMaterialVariant::Sidebar => (0.78, 20.0, 0.75, 0.24),
            GlassMaterialVariant::AppIcons => (0.58, 14.0, 0.70, 0.28),
            GlassMaterialVariant::Regular => (0.66, 18.0, 0.80, 0.28),
        };

        let effective_alpha = if options.opaque {
            0.96
        } else if high_contrast {
            (base_alpha + 0.22).min(0.96)
        } else {
            (base_alpha * (0.68 + 0.36 * intensity)).clamp(0.36, 0.95)
        };

        let subdued_mul = if options.subdued_state == GlassSubduedState::Subdued {
            0.78
        } else {
            1.0
        };

        let base_rgb = if let Some(ref hex) = options.tint_color {
            parse_hex_rgb(hex).unwrap_or(palette.panel_tint_argb & 0x00FF_FFFF)
        } else if is_dark {
            palette.panel_tint_argb & 0x00FF_FFFF
        } else {
            0x00F4_F7FB
        };

        let fill_alpha = ((effective_alpha * subdued_mul) * 255.0).round() as u32;
        let fill_argb = (fill_alpha << 24) | base_rgb;

        let top_rim_argb = if options.variant == GlassMaterialVariant::FocusBorder
            || options.variant == GlassMaterialVariant::FocusPlatter
        {
            (0xCC << 24) | (palette.primary_accent_argb & 0x00FF_FFFF)
        } else if is_dark {
            (0x66 << 24) | (palette.rim_border_argb & 0x00FF_FFFF)
        } else {
            0xEAFF_FFFF
        };

        let bottom_rim_argb = if is_dark { 0x1EFF_FFFF } else { 0x3800_0000 };
        let inner_sheen_argb = if is_dark {
            ((0.16 * intensity * 255.0).round() as u32) << 24 | 0x00FF_FFFF
        } else {
            0x66FF_FFFF
        };

        let scrim_argb = match options.scrim_state {
            GlassScrimState::None => 0x0000_0000,
            GlassScrimState::Light => 0x24FF_FFFF,
            GlassScrimState::Dark => 0x4D00_0000,
        };

        GlassRenderSpec {
            corner_radius_dp: options.corner_radius,
            blur_radius_dp: base_blur * intensity.clamp(0.4, 1.15),
            refraction_strength: (base_refract * refraction).clamp(0.0, 1.0),
            chromatic_dispersion: chromatic * refraction,
            fill_argb,
            top_rim_argb,
            bottom_rim_argb,
            inner_sheen_argb,
            scrim_argb,
        }
    }
}

pub fn parse_hex_rgb(raw: &str) -> Option<u32> {
    let hex = raw.trim().trim_start_matches('#');
    match hex.len() {
        6 => u32::from_str_radix(hex, 16).ok().map(|v| v & 0x00FF_FFFF),
        8 => u32::from_str_radix(hex, 16)
            .ok()
            .map(|v| (v >> 8) & 0x00FF_FFFF),
        _ => None,
    }
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct ThemeGlassBundle {
    pub dock: GlassRenderSpec,
    pub widget: GlassRenderSpec,
    pub focus_platter: GlassRenderSpec,
    pub control: GlassRenderSpec,
    pub popover: GlassRenderSpec,
}

impl ThemeGlassBundle {
    pub fn build(
        palette: &AdaptivePalette,
        is_dark: bool,
        intensity: f32,
        refraction: f32,
        high_contrast: bool,
    ) -> Self {
        let mk = |variant, radius, scrim| {
            GlassViewManager::resolve_spec(
                &GlassOptions {
                    corner_radius: radius,
                    variant,
                    scrim_state: scrim,
                    ..GlassOptions::default()
                },
                palette,
                is_dark,
                intensity,
                refraction,
                high_contrast,
            )
        };
        Self {
            dock: mk(GlassMaterialVariant::Dock, 24.0, GlassScrimState::Dark),
            widget: mk(GlassMaterialVariant::Widgets, 18.0, GlassScrimState::None),
            focus_platter: mk(GlassMaterialVariant::FocusPlatter, 24.0, GlassScrimState::Dark),
            control: mk(GlassMaterialVariant::Control, 14.0, GlassScrimState::None),
            popover: mk(GlassMaterialVariant::CartouchePopover, 16.0, GlassScrimState::Dark),
        }
    }
}
