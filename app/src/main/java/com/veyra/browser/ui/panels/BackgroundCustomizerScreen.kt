package com.veyra.browser.ui.panels

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.veyra.browser.R
import com.veyra.browser.data.model.AnimatedBgPreset
import com.veyra.browser.data.model.BackgroundConfig
import com.veyra.browser.data.model.BackgroundType
import com.veyra.browser.data.model.GalleryWallpaper
import com.veyra.browser.data.model.GradientPreset
import com.veyra.browser.ui.startpage.StartPageBackground
import com.veyra.browser.ui.theme.LiquidGlassBox
import com.veyra.browser.ui.theme.LocalVeyraPalette

@Composable
fun BackgroundCustomizerScreen(
    config: BackgroundConfig,
    onUpdateConfig: ((BackgroundConfig) -> BackgroundConfig) -> Unit,
    onUploadMedia: (Uri, isVideo: Boolean) -> Unit,
    onResetDefault: () -> Unit,
    onClose: () -> Unit
) {
    val palette = LocalVeyraPalette.current

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) onUploadMedia(uri, false)
    }

    val videoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) onUploadMedia(uri, true)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.backgroundBase)
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 22.dp, bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onClose) {
                            Icon(Icons.Rounded.ArrowBack, contentDescription = "Back", tint = palette.textPrimary)
                        }
                        Text("Background Studio", style = MaterialTheme.typography.titleLarge, color = palette.textPrimary)
                    }
                    LiquidGlassBox(cornerRadius = 16.dp, onClick = onResetDefault) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.RestartAlt, contentDescription = null, tint = palette.accentPrimary, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Reset", style = MaterialTheme.typography.labelMedium, color = palette.textPrimary)
                        }
                    }
                }
            }

            // Live Background Preview
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Live Preview", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(190.dp)
                            .clip(RoundedCornerShape(26.dp))
                            .border(1.5.dp, palette.glassSpecularTop, RoundedCornerShape(26.dp))
                    ) {
                        StartPageBackground(config = config)
                        LiquidGlassBox(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .padding(horizontal = 24.dp),
                            cornerRadius = 22.dp
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 24.dp, vertical = 14.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text("VEYRA", style = MaterialTheme.typography.titleLarge, color = palette.textPrimary)
                                Text("Beyond Browsing.", style = MaterialTheme.typography.labelMedium, color = palette.textSecondary)
                            }
                        }
                    }
                }
            }

            // Custom Uploads (Image & Video)
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    LiquidGlassBox(
                        modifier = Modifier.weight(1f),
                        cornerRadius = 20.dp,
                        elevated = config.type == BackgroundType.CUSTOM_IMAGE,
                        accentGlow = config.type == BackgroundType.CUSTOM_IMAGE,
                        onClick = {
                            imagePicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(Icons.Rounded.Image, contentDescription = null, tint = palette.accentPrimary)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Upload Image", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                        }
                    }

                    LiquidGlassBox(
                        modifier = Modifier.weight(1f),
                        cornerRadius = 20.dp,
                        elevated = config.type == BackgroundType.VIDEO,
                        accentGlow = config.type == BackgroundType.VIDEO,
                        onClick = { videoPicker.launch("video/*") }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(Icons.Rounded.VideoLibrary, contentDescription = null, tint = palette.accentSecondary)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Video Loop", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                        }
                    }
                }
            }

            // Animated Shaders
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Animated Liquid Backgrounds", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(AnimatedBgPreset.entries) { preset ->
                            val selected = config.type == BackgroundType.ANIMATED && config.animatedPreset == preset
                            LiquidGlassBox(
                                modifier = Modifier.width(156.dp),
                                cornerRadius = 18.dp,
                                elevated = selected,
                                accentGlow = selected,
                                onClick = {
                                    onUpdateConfig {
                                        it.copy(type = BackgroundType.ANIMATED, animatedPreset = preset)
                                    }
                                }
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Text(preset.displayName, style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(preset.subtitle, style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                                }
                            }
                        }
                    }
                }
            }

            // Built-in Wallpaper Gallery
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Built-in Wallpaper Gallery", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(GalleryWallpaper.entries) { wp ->
                            val selected = config.type == BackgroundType.GALLERY && config.galleryWallpaper == wp
                            val resId = when (wp) {
                                GalleryWallpaper.CRYSTAL_VORTEX -> R.drawable.wallpaper_crystal_vortex
                                GalleryWallpaper.ABYSSAL_SILK -> R.drawable.wallpaper_abyssal_silk
                                GalleryWallpaper.NEON_HORIZON -> R.drawable.wallpaper_neon_horizon
                                GalleryWallpaper.FROSTED_QUARTZ -> R.drawable.wallpaper_frosted_quartz
                            }
                            Box(
                                modifier = Modifier
                                    .width(120.dp)
                                    .height(160.dp)
                                    .clip(RoundedCornerShape(20.dp))
                                    .border(
                                        width = if (selected) 2.5.dp else 1.dp,
                                        color = if (selected) palette.accentPrimary else palette.glassSpecularBottom,
                                        shape = RoundedCornerShape(20.dp)
                                    )
                                    .clickable {
                                        onUpdateConfig {
                                            it.copy(type = BackgroundType.GALLERY, galleryWallpaper = wp)
                                        }
                                    }
                            ) {
                                Image(
                                    painter = painterResource(id = resId),
                                    contentDescription = wp.displayName,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .fillMaxWidth()
                                        .background(Color.Black.copy(alpha = 0.55f))
                                        .padding(8.dp)
                                ) {
                                    Text(
                                        text = wp.displayName,
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = Color.White
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Gradient Presets
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Gradient Backgrounds", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(GradientPreset.entries) { grad ->
                            val selected = config.type == BackgroundType.GRADIENT && config.gradientPreset == grad
                            Box(
                                modifier = Modifier
                                    .width(130.dp)
                                    .height(82.dp)
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(Brush.linearGradient(grad.colors.map { Color(it) }))
                                    .border(
                                        width = if (selected) 2.5.dp else 1.dp,
                                        color = if (selected) palette.accentPrimary else palette.glassSpecularBottom,
                                        shape = RoundedCornerShape(18.dp)
                                    )
                                    .clickable {
                                        onUpdateConfig {
                                            it.copy(type = BackgroundType.GRADIENT, gradientPreset = grad)
                                        }
                                    }
                                    .padding(12.dp),
                                contentAlignment = Alignment.BottomStart
                            ) {
                                Text(
                                    text = grad.displayName,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.White
                                )
                            }
                        }
                    }
                }
            }

            // Blur, Opacity & Dimming Controls
            item {
                LiquidGlassBox(modifier = Modifier.fillMaxWidth(), cornerRadius = 22.dp) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Atmosphere Controls", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)

                        SliderControl(
                            label = "Background Blur",
                            valueText = "${config.blurDp.toInt()} dp",
                            value = config.blurDp,
                            range = 0f..28f,
                            onValueChange = { v -> onUpdateConfig { it.copy(blurDp = v) } }
                        )

                        SliderControl(
                            label = "Background Opacity",
                            valueText = "${(config.opacity * 100).toInt()}%",
                            value = config.opacity,
                            range = 0.2f..1f,
                            onValueChange = { v -> onUpdateConfig { it.copy(opacity = v) } }
                        )

                        SliderControl(
                            label = "Background Dimming",
                            valueText = "${(config.dimming * 100).toInt()}%",
                            value = config.dimming,
                            range = 0f..0.75f,
                            onValueChange = { v -> onUpdateConfig { it.copy(dimming = v) } }
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun SliderControl(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit
) {
    val palette = LocalVeyraPalette.current
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, style = MaterialTheme.typography.bodyMedium, color = palette.textPrimary)
            Text(valueText, style = MaterialTheme.typography.labelMedium, color = palette.accentPrimary)
        }
        Slider(value = value, onValueChange = onValueChange, valueRange = range)
    }
}
