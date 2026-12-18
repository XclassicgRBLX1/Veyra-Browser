package com.veyra.browser.ui.theme

import android.graphics.Bitmap
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size as GeoSize
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.veyra.browser.rust.SearchEngine
import com.veyra.browser.rust.VeyraNative
import java.io.File
import kotlin.math.absoluteValue

private val FALLBACK_BADGE_COLORS = listOf(
    Color(0xFF00E5FF),
    Color(0xFF3B82F6),
    Color(0xFFD95BFF),
    Color(0xFF34E89E),
    Color(0xFFFF7849),
    Color(0xFFEC4899),
    Color(0xFFA855F7)
)

@Composable
fun SiteFavicon(
    url: String,
    title: String = "",
    faviconUrl: String? = null,
    cachedBitmap: Bitmap? = null,
    localFilePath: String? = null,
    isPrivate: Boolean = false,
    isStartPage: Boolean = false,
    size: Dp = 24.dp,
    cornerRadius: Dp = 7.dp,
    accentOverride: Color? = null,
    modifier: Modifier = Modifier
) {
    val palette = LocalVeyraPalette.current
    val fallbackShape: Shape = when (palette.fallbackIconStyle) {
        "circle" -> CircleShape
        else -> RoundedCornerShape(cornerRadius)
    }
    val host = remember(url) { if (VeyraNative.isNativeLoaded) VeyraNative.extractHost(url) else extractHostFallback(url) }

    if (isStartPage) {
        Box(
            modifier = modifier
                .size(size)
                .clip(fallbackShape)
                .background(
                    Brush.linearGradient(
                        listOf(
                            palette.accentPrimary.copy(alpha = 0.28f),
                            palette.accentSecondary.copy(alpha = 0.22f)
                        )
                    )
                )
                .border(1.dp, palette.accentPrimary.copy(alpha = 0.55f), fallbackShape),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "V",
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = (size.value * 0.48f).sp
                ),
                color = palette.accentPrimary
            )
        }
        return
    }

    if (isPrivate) {
        Box(
            modifier = modifier
                .size(size)
                .clip(fallbackShape)
                .background(palette.privateAccent.copy(alpha = 0.22f))
                .border(1.dp, palette.privateAccent.copy(alpha = 0.55f), fallbackShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.VisibilityOff,
                contentDescription = "Private site",
                tint = palette.privateAccent,
                modifier = Modifier.size(size * 0.62f)
            )
        }
        return
    }

    if (!palette.autoFaviconsEnabled) {
        FallbackSiteBadge(
            host = host,
            url = url,
            title = title,
            size = size,
            cornerRadius = cornerRadius,
            accentOverride = accentOverride,
            modifier = modifier
        )
        return
    }

    val liveBitmap = remember(cachedBitmap) {
        cachedBitmap?.takeIf { !it.isRecycled }
    }

    if (liveBitmap != null) {
        // Preserves transparent favicons cleanly without forcing an opaque colored backdrop
        Image(
            bitmap = liveBitmap.asImageBitmap(),
            contentDescription = title.ifBlank { host },
            contentScale = ContentScale.Fit,
            modifier = modifier
                .size(size)
                .clip(RoundedCornerShape(cornerRadius))
        )
        return
    }

    val localModel = remember(localFilePath) {
        localFilePath?.let { File(it) }?.takeIf { it.exists() }
    }
    val candidateUrl = remember(url, faviconUrl, host) {
        when {
            !faviconUrl.isNullOrBlank() && (faviconUrl.startsWith("http://") || faviconUrl.startsWith("https://") || faviconUrl.startsWith("data:image/")) -> faviconUrl
            host.isNotBlank() && url.startsWith("http") -> {
                val scheme = if (url.startsWith("http://")) "http" else "https"
                "$scheme://$host/favicon.ico"
            }
            else -> null
        }
    }
    val model: Any? = localModel ?: candidateUrl

    var remoteLoaded by remember(model) { mutableStateOf(false) }

    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        Crossfade(targetState = remoteLoaded, label = "favicon_crossfade") { loaded ->
            if (!loaded) {
                FallbackSiteBadge(
                    host = host,
                    url = url,
                    title = title,
                    size = size,
                    cornerRadius = cornerRadius,
                    accentOverride = accentOverride
                )
            } else {
                SpacerPlaceholder(size)
            }
        }

        if (model != null) {
            val ctx = LocalContext.current
            AsyncImage(
                model = remember(model) {
                    ImageRequest.Builder(ctx)
                        .data(model)
                        .crossfade(true)
                        .build()
                },
                contentDescription = title.ifBlank { host },
                contentScale = ContentScale.Fit,
                onSuccess = { remoteLoaded = true },
                onError = { remoteLoaded = false },
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(cornerRadius))
            )
        }
    }
}

@Composable
private fun SpacerPlaceholder(size: Dp) {
    Box(modifier = Modifier.size(size))
}

@Composable
fun FallbackSiteBadge(
    host: String,
    url: String = "",
    title: String,
    size: Dp,
    cornerRadius: Dp,
    accentOverride: Color? = null,
    modifier: Modifier = Modifier
) {
    val palette = LocalVeyraPalette.current
    val shape: Shape = when (palette.fallbackIconStyle) {
        "circle" -> CircleShape
        else -> RoundedCornerShape(cornerRadius)
    }
    val (monogram, rustColor) = remember(host, url, title) {
        if (VeyraNative.isNativeLoaded) {
            val raw = VeyraNative.computeFallbackIdentity(url.ifBlank { host }, title)
            val parts = raw.split("|")
            val letter = parts.getOrNull(0)?.take(1).orEmpty().ifBlank { "V" }
            val hexStr = parts.getOrNull(1)?.removePrefix("0x")
            val col = hexStr?.toLongOrNull(16)?.let { Color(it) } ?: palette.accentPrimary
            letter to col
        } else {
            val labelSource = host.removePrefix("www.").ifBlank { title }
            val letter = labelSource.firstOrNull { it.isLetterOrDigit() }?.uppercaseChar()?.toString() ?: "V"
            val col = if (labelSource.isBlank()) palette.accentPrimary
            else FALLBACK_BADGE_COLORS[labelSource.hashCode().absoluteValue % FALLBACK_BADGE_COLORS.size]
            letter to col
        }
    }
    val tint = accentOverride ?: rustColor

    val isCrystal = palette.fallbackIconStyle == "crystal"
    val bgBrush = if (isCrystal) {
        Brush.linearGradient(listOf(tint.copy(alpha = 0.34f), Color(0xFF0A101D)))
    } else {
        Brush.linearGradient(listOf(tint.copy(alpha = 0.28f), tint.copy(alpha = 0.14f)))
    }

    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(bgBrush)
            .border(1.dp, tint.copy(alpha = 0.56f), shape),
        contentAlignment = Alignment.Center
    ) {
        if (monogram.isNotBlank()) {
            Text(
                text = monogram,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = (size.value * 0.45f).sp
                ),
                color = tint
            )
        } else {
            Icon(
                imageVector = Icons.Rounded.Language,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(size * 0.56f)
            )
        }
    }
}

/**
 * Recognizable Search Engine Icon supporting bundled vector glyphs for all 8 built-in engines
 * (Google, DuckDuckGo, Brave, Bing, Ecosia, Yahoo, Startpage, Qwant) plus custom imported/fetched icons.
 */
@Composable
fun SearchEngineIcon(
    engine: SearchEngine,
    size: Dp = 26.dp,
    modifier: Modifier = Modifier
) {
    val customModel = remember(engine.customIconUri, engine.iconUrl) {
        engine.customIconUri?.takeIf { it.isNotBlank() }?.let {
            if (it.startsWith("/")) File(it) else it
        } ?: if (engine.isCustom) engine.iconUrl else null
    }
    var customLoaded by remember(customModel) { mutableStateOf(false) }

    if (customModel != null) {
        Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
            if (!customLoaded) {
                FallbackSiteBadge(
                    host = engine.name,
                    url = engine.searchUrlTemplate,
                    title = engine.name,
                    size = size,
                    cornerRadius = (size * 0.3f)
                )
            }
            AsyncImage(
                model = customModel,
                contentDescription = engine.name,
                contentScale = ContentScale.Fit,
                onSuccess = { customLoaded = true },
                onError = { customLoaded = false },
                modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(size * 0.28f))
            )
        }
        return
    }

    when (engine.id) {
        "google" -> {
            // Iconic 4-color Google G badge rendered locally with zero network leak
            Box(
                modifier = modifier
                    .size(size)
                    .clip(CircleShape)
                    .background(Color.White)
                    .padding(size * 0.14f),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val stroke = Stroke(width = this.size.minDimension * 0.22f, cap = StrokeCap.Butt)
                    drawArc(Color(0xFFEA4335), startAngle = -145f, sweepAngle = 95f, useCenter = false, style = stroke)
                    drawArc(Color(0xFFFBBC05), startAngle = 140f, sweepAngle = 75f, useCenter = false, style = stroke)
                    drawArc(Color(0xFF34A853), startAngle = 45f, sweepAngle = 95f, useCenter = false, style = stroke)
                    drawArc(Color(0xFF4285F4), startAngle = -45f, sweepAngle = 90f, useCenter = false, style = stroke)
                    drawLine(
                        color = Color(0xFF4285F4),
                        start = Offset(this.size.width * 0.52f, this.size.height * 0.5f),
                        end = Offset(this.size.width * 0.94f, this.size.height * 0.5f),
                        strokeWidth = this.size.minDimension * 0.2f
                    )
                }
            }
        }
        "duckduckgo" -> {
            Box(
                modifier = modifier
                    .size(size)
                    .clip(CircleShape)
                    .background(Color(0xFFDE5833)),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize().padding(size * 0.22f)) {
                    drawCircle(Color.White, radius = this.size.minDimension * 0.42f, center = Offset(this.size.width * 0.46f, this.size.height * 0.45f))
                    drawRoundRect(
                        color = Color(0xFFF6C244),
                        topLeft = Offset(this.size.width * 0.56f, this.size.height * 0.48f),
                        size = GeoSize(this.size.width * 0.42f, this.size.height * 0.24f)
                    )
                    drawCircle(Color(0xFF1A1A1A), radius = this.size.minDimension * 0.09f, center = Offset(this.size.width * 0.48f, this.size.height * 0.36f))
                }
            }
        }
        "brave" -> {
            Box(
                modifier = modifier
                    .size(size)
                    .clip(RoundedCornerShape(size * 0.28f))
                    .background(Brush.verticalGradient(listOf(Color(0xFFFB542B), Color(0xFFFF2000)))),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize().padding(size * 0.22f)) {
                    val path = Path().apply {
                        moveTo(this@Canvas.size.width * 0.2f, this@Canvas.size.height * 0.15f)
                        lineTo(this@Canvas.size.width * 0.8f, this@Canvas.size.height * 0.15f)
                        lineTo(this@Canvas.size.width * 0.9f, this@Canvas.size.height * 0.55f)
                        lineTo(this@Canvas.size.width * 0.5f, this@Canvas.size.height * 0.92f)
                        lineTo(this@Canvas.size.width * 0.1f, this@Canvas.size.height * 0.55f)
                        close()
                    }
                    drawPath(path, Color.White)
                }
            }
        }
        "bing" -> {
            Box(
                modifier = modifier
                    .size(size)
                    .clip(RoundedCornerShape(size * 0.28f))
                    .background(Brush.linearGradient(listOf(Color(0xFF008373), Color(0xFF00B4FF)))),
                contentAlignment = Alignment.Center
            ) {
                Text("b", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold, fontSize = (size.value * 0.58f).sp), color = Color.White)
            }
        }
        "ecosia" -> {
            Box(
                modifier = modifier
                    .size(size)
                    .clip(CircleShape)
                    .background(Brush.linearGradient(listOf(Color(0xFF2FA84F), Color(0xFF56C271)))),
                contentAlignment = Alignment.Center
            ) {
                Text("E", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold, fontSize = (size.value * 0.48f).sp), color = Color.White)
            }
        }
        "yahoo" -> {
            Box(
                modifier = modifier
                    .size(size)
                    .clip(RoundedCornerShape(size * 0.28f))
                    .background(Color(0xFF6001D2)),
                contentAlignment = Alignment.Center
            ) {
                Text("Y!", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold, fontSize = (size.value * 0.46f).sp), color = Color.White)
            }
        }
        "startpage" -> {
            Box(
                modifier = modifier
                    .size(size)
                    .clip(CircleShape)
                    .background(Color(0xFF202945))
                    .border(1.5.dp, Color(0xFF6573FF), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text("S", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold, fontSize = (size.value * 0.48f).sp), color = Color(0xFF7B8BFF))
            }
        }
        "qwant" -> {
            Box(
                modifier = modifier
                    .size(size)
                    .clip(CircleShape)
                    .background(Brush.linearGradient(listOf(Color(0xFF3E7BFA), Color(0xFF5B9EFF), Color(0xFFF34A6C)))),
                contentAlignment = Alignment.Center
            ) {
                Text("Q", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold, fontSize = (size.value * 0.48f).sp), color = Color.White)
            }
        }
        else -> {
            FallbackSiteBadge(
                host = engine.name,
                url = engine.searchUrlTemplate,
                title = engine.name,
                size = size,
                cornerRadius = size * 0.28f
            )
        }
    }
}

private fun extractHostFallback(raw: String): String {
    val noScheme = raw.substringAfter("://", raw)
    return noScheme.substringBefore("/").substringBefore("?").substringBefore("#").lowercase()
}
