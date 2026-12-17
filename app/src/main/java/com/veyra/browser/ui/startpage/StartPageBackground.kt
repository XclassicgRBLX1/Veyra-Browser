package com.veyra.browser.ui.startpage

import android.media.MediaPlayer
import android.net.Uri
import android.view.SurfaceHolder
import android.view.SurfaceView
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.viewinterop.AndroidView
import coil.compose.AsyncImage
import com.veyra.browser.R
import com.veyra.browser.data.model.BackgroundConfig
import com.veyra.browser.data.model.BackgroundType
import com.veyra.browser.data.model.GalleryWallpaper
import com.veyra.browser.ui.theme.LiquidAuroraCanvas
import com.veyra.browser.ui.theme.LocalVeyraPalette
import com.veyra.browser.ui.theme.backdropBlur
import java.io.File

@Composable
fun StartPageBackground(
    config: BackgroundConfig,
    isPrivate: Boolean = false,
    modifier: Modifier = Modifier
) {
    val palette = LocalVeyraPalette.current

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(palette.backgroundBase)
    ) {
        if (config.type == BackgroundType.VIDEO) {
            val videoPath = config.customVideoPath
            if (!videoPath.isNullOrBlank() && File(videoPath).exists()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .alpha(config.opacity.coerceIn(0.2f, 1f))
                ) {
                    LoopingVideoBackground(videoPath = videoPath)
                }
            } else {
                LiquidAuroraCanvas(
                    preset = config.animatedPreset,
                    accentPrimary = palette.accentPrimary,
                    accentSecondary = palette.accentSecondary,
                    isDark = palette.isDark,
                    reducedMotion = palette.reducedMotion,
                    modifier = Modifier.alpha(config.opacity.coerceIn(0.2f, 1f))
                )
            }
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .alpha(config.opacity.coerceIn(0.2f, 1f))
                    .backdropBlur(config.blurDp)
            ) {
                when (config.type) {
                    BackgroundType.ANIMATED -> {
                        LiquidAuroraCanvas(
                            preset = config.animatedPreset,
                            accentPrimary = palette.accentPrimary,
                            accentSecondary = palette.accentSecondary,
                            isDark = palette.isDark,
                            reducedMotion = palette.reducedMotion
                        )
                    }

                    BackgroundType.GRADIENT -> {
                        val colors = config.gradientPreset.colors.map { Color(it) }
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Brush.linearGradient(colors = colors))
                        )
                    }

                    BackgroundType.GALLERY -> {
                        val resId = when (config.galleryWallpaper) {
                            GalleryWallpaper.CRYSTAL_VORTEX -> R.drawable.wallpaper_crystal_vortex
                            GalleryWallpaper.ABYSSAL_SILK -> R.drawable.wallpaper_abyssal_silk
                            GalleryWallpaper.NEON_HORIZON -> R.drawable.wallpaper_neon_horizon
                            GalleryWallpaper.FROSTED_QUARTZ -> R.drawable.wallpaper_frosted_quartz
                        }
                        Image(
                            painter = painterResource(id = resId),
                            contentDescription = config.galleryWallpaper.displayName,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }

                    BackgroundType.CUSTOM_IMAGE -> {
                        val file = config.customImagePath?.let { File(it) }
                        if (file != null && file.exists()) {
                            AsyncImage(
                                model = file,
                                contentDescription = "Custom Wallpaper",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            LiquidAuroraCanvas(
                                preset = config.animatedPreset,
                                accentPrimary = palette.accentPrimary,
                                accentSecondary = palette.accentSecondary,
                                isDark = palette.isDark,
                                reducedMotion = palette.reducedMotion
                            )
                        }
                    }

                    BackgroundType.VIDEO -> Unit
                }
            }
        }

        val dimAlpha = if (isPrivate) (config.dimming + 0.25f).coerceAtMost(0.85f) else config.dimming
        if (dimAlpha > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = dimAlpha.coerceIn(0f, 0.85f)))
            )
        }
    }
}

@Composable
private fun LoopingVideoBackground(videoPath: String) {
    val context = LocalContext.current
    val mediaPlayer = remember(videoPath) { MediaPlayer() }

    DisposableEffect(videoPath) {
        onDispose {
            runCatching {
                if (mediaPlayer.isPlaying) mediaPlayer.stop()
                mediaPlayer.release()
            }
        }
    }

    AndroidView(
        factory = { ctx ->
            SurfaceView(ctx).apply {
                holder.addCallback(object : SurfaceHolder.Callback {
                    override fun surfaceCreated(holder: SurfaceHolder) {
                        runCatching {
                            mediaPlayer.reset()
                            mediaPlayer.setDataSource(context, Uri.fromFile(File(videoPath)))
                            mediaPlayer.setDisplay(holder)
                            mediaPlayer.isLooping = true
                            mediaPlayer.setVolume(0f, 0f)
                            mediaPlayer.setVideoScalingMode(MediaPlayer.VIDEO_SCALING_MODE_SCALE_TO_FIT_WITH_CROPPING)
                            mediaPlayer.setOnPreparedListener { runCatching { it.start() } }
                            mediaPlayer.prepareAsync()
                        }
                    }

                    override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {}
                    override fun surfaceDestroyed(holder: SurfaceHolder) {
                        runCatching { if (mediaPlayer.isPlaying) mediaPlayer.pause() }
                    }
                })
            }
        },
        modifier = Modifier.fillMaxSize()
    )
}
