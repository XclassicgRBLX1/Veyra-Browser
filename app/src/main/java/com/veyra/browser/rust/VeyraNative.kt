package com.veyra.browser.rust

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import com.veyra.browser.R
import com.veyra.browser.data.model.AnimatedBgPreset
import com.veyra.browser.data.model.BackgroundConfig
import com.veyra.browser.data.model.BackgroundType
import com.veyra.browser.data.model.GalleryWallpaper
import java.io.File

data class AdaptivePaletteColors(
    val primaryAccentArgb: Long,
    val secondaryAccentArgb: Long,
    val onAccentInkArgb: Long,
    val panelTintArgb: Long,
    val rimBorderArgb: Long
)

object VeyraNative {

    @Volatile
    var isNativeLoaded: Boolean = false
        private set

    init {
        isNativeLoaded = runCatching {
            System.loadLibrary("veyra_core")
            true
        }.getOrDefault(false)
    }

    @JvmStatic
    external fun resolveInputToUrl(input: String, searchTemplate: String, httpsFirst: Boolean): String

    @JvmStatic
    external fun extractHost(url: String): String

    @JvmStatic
    external fun extractOrigin(url: String): String

    @JvmStatic
    external fun classifyRequest(
        requestUrl: String,
        pageHost: String,
        blockAds: Boolean,
        blockTrackers: Boolean
    ): Int

    @JvmStatic
    external fun assessUrlThreat(url: String): String

    @JvmStatic
    external fun isDangerousFileName(fileName: String): Boolean

    @JvmStatic
    external fun extractAdaptivePalette(pixels: IntArray): IntArray

    fun computeAdaptivePaletteFromPixels(pixels: IntArray): AdaptivePaletteColors {
        val out = if (isNativeLoaded) {
            runCatching { extractAdaptivePalette(pixels) }.getOrNull()
        } else {
            null
        }
        if (out != null && out.size == 5) {
            return AdaptivePaletteColors(
                primaryAccentArgb = out[0].toLong() and 0xFFFFFFFFL,
                secondaryAccentArgb = out[1].toLong() and 0xFFFFFFFFL,
                onAccentInkArgb = out[2].toLong() and 0xFFFFFFFFL,
                panelTintArgb = out[3].toLong() and 0xFFFFFFFFL,
                rimBorderArgb = out[4].toLong() and 0xFFFFFFFFL
            )
        }
        return kotlinFallbackPalette(pixels)
    }

    fun extractPaletteForBackground(context: Context, config: BackgroundConfig): AdaptivePaletteColors {
        return when (config.type) {
            BackgroundType.GRADIENT -> {
                val ints = config.gradientPreset.colors.map { it.toInt() }.toIntArray()
                computeAdaptivePaletteFromPixels(ints)
            }
            BackgroundType.GALLERY -> {
                val resId = when (config.galleryWallpaper) {
                    GalleryWallpaper.CRYSTAL_VORTEX -> R.drawable.wallpaper_crystal_vortex
                    GalleryWallpaper.ABYSSAL_SILK -> R.drawable.wallpaper_abyssal_silk
                    GalleryWallpaper.NEON_HORIZON -> R.drawable.wallpaper_neon_horizon
                    GalleryWallpaper.FROSTED_QUARTZ -> R.drawable.wallpaper_frosted_quartz
                }
                val bmp = runCatching {
                    val opts = BitmapFactory.Options().apply { inSampleSize = 8 }
                    BitmapFactory.decodeResource(context.resources, resId, opts)
                }.getOrNull()
                val res = sampleBitmapPixels(bmp)
                bmp?.recycle()
                computeAdaptivePaletteFromPixels(res)
            }
            BackgroundType.CUSTOM_IMAGE -> {
                val path = config.customImagePath
                val bmp = if (!path.isNullOrBlank() && File(path).exists()) {
                    runCatching {
                        val opts = BitmapFactory.Options().apply { inSampleSize = 8 }
                        BitmapFactory.decodeFile(path, opts)
                    }.getOrNull()
                } else null
                val res = sampleBitmapPixels(bmp)
                bmp?.recycle()
                computeAdaptivePaletteFromPixels(res)
            }
            BackgroundType.VIDEO -> {
                val path = config.customVideoPath
                val bmp = if (!path.isNullOrBlank() && File(path).exists()) {
                    runCatching {
                        val retriever = MediaMetadataRetriever()
                        retriever.setDataSource(path)
                        val frame = retriever.getFrameAtTime(500_000L)
                        retriever.release()
                        frame
                    }.getOrNull()
                } else null
                val res = sampleBitmapPixels(bmp)
                bmp?.recycle()
                computeAdaptivePaletteFromPixels(res)
            }
            BackgroundType.ANIMATED -> {
                val seed = when (config.animatedPreset) {
                    AnimatedBgPreset.LIQUID_AURORA -> intArrayOf(0xFFD95BFF.toInt(), 0xFF6B8CFF.toInt())
                    AnimatedBgPreset.NEBULA_MESH -> intArrayOf(0xFF8B5CF6.toInt(), 0xFFEC4899.toInt())
                    AnimatedBgPreset.PRISM_WAVES -> intArrayOf(0xFF22D3EE.toInt(), 0xFFA855F7.toInt())
                    AnimatedBgPreset.OBSIDIAN_FLOW -> intArrayOf(0xFF6366F1.toInt(), 0xFF38BDF8.toInt())
                    AnimatedBgPreset.CYBER_RIPPLE -> intArrayOf(0xFFFF4D9E.toInt(), 0xFF38E4FF.toInt())
                }
                computeAdaptivePaletteFromPixels(seed)
            }
        }
    }

    private fun sampleBitmapPixels(bitmap: Bitmap?): IntArray {
        if (bitmap == null || bitmap.width <= 0 || bitmap.height <= 0) return IntArray(0)
        val scaled = runCatching { Bitmap.createScaledBitmap(bitmap, 24, 24, true) }.getOrNull()
            ?: return IntArray(0)
        val pixels = IntArray(24 * 24)
        scaled.getPixels(pixels, 0, 24, 0, 0, 24, 24)
        if (scaled !== bitmap) scaled.recycle()
        return pixels
    }

    private fun kotlinFallbackPalette(pixels: IntArray): AdaptivePaletteColors {
        val first = pixels.firstOrNull { ((it ushr 24) and 0xFF) > 32 } ?: 0xFFD95BFF.toInt()
        val second = pixels.lastOrNull { ((it ushr 24) and 0xFF) > 32 } ?: 0xFF6B8CFF.toInt()
        val r = (first ushr 16) and 0xFF
        val g = (first ushr 8) and 0xFF
        val b = first and 0xFF
        val lum = (0.2126 * r + 0.7152 * g + 0.0722 * b) / 255.0
        val onAccent = if (lum > 0.45) 0xFF0B110BL else 0xFFF7F9FCL
        return AdaptivePaletteColors(
            primaryAccentArgb = (first.toLong() and 0x00FFFFFFL) or 0xFF000000L,
            secondaryAccentArgb = (second.toLong() and 0x00FFFFFFL) or 0xFF000000L,
            onAccentInkArgb = onAccent,
            panelTintArgb = 0xB80E1216L,
            rimBorderArgb = 0x55FFFFFFL
        )
    }
}
