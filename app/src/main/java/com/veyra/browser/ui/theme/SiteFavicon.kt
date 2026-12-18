package com.veyra.browser.ui.theme

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Mail
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.ShoppingBag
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.veyra.browser.rust.VeyraNative
import kotlin.math.absoluteValue

private val FALLBACK_BADGE_COLORS = listOf(
    Color(0xFFD95BFF),
    Color(0xFF6B8CFF),
    Color(0xFF22D3EE),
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
    isPrivate: Boolean = false,
    isStartPage: Boolean = false,
    size: Dp = 24.dp,
    cornerRadius: Dp = 7.dp,
    accentOverride: Color? = null,
    modifier: Modifier = Modifier
) {
    val palette = LocalVeyraPalette.current
    val shape = RoundedCornerShape(cornerRadius)
    val host = remember(url) { VeyraNative.extractHost(url) }

    if (isStartPage) {
        Box(
            modifier = modifier
                .size(size)
                .clip(shape)
                .background(
                    Brush.linearGradient(
                        listOf(
                            palette.accentPrimary.copy(alpha = 0.28f),
                            palette.accentSecondary.copy(alpha = 0.22f)
                        )
                    )
                )
                .border(1.dp, palette.accentPrimary.copy(alpha = 0.55f), shape),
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
                .clip(shape)
                .background(palette.privateAccent.copy(alpha = 0.22f))
                .border(1.dp, palette.privateAccent.copy(alpha = 0.55f), shape),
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

    val liveBitmap = remember(cachedBitmap) {
        cachedBitmap?.takeIf { !it.isRecycled }
    }

    if (liveBitmap != null) {
        Box(
            modifier = modifier
                .size(size)
                .clip(shape)
                .background(Color.White.copy(alpha = 0.08f))
                .border(0.75.dp, Color.White.copy(alpha = 0.18f), shape),
            contentAlignment = Alignment.Center
        ) {
            Image(
                bitmap = liveBitmap.asImageBitmap(),
                contentDescription = title.ifBlank { host },
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().padding(1.5.dp).clip(RoundedCornerShape((cornerRadius - 1.dp).coerceAtLeast(2.dp)))
            )
        }
        return
    }

    val candidateUrl = remember(url, faviconUrl, host) {
        when {
            !faviconUrl.isNullOrBlank() && (faviconUrl.startsWith("http://") || faviconUrl.startsWith("https://")) -> faviconUrl
            host.isNotBlank() && url.startsWith("http") -> {
                val scheme = if (url.startsWith("http://")) "http" else "https"
                "$scheme://$host/favicon.ico"
            }
            else -> null
        }
    }

    var remoteLoaded by remember(candidateUrl) { mutableStateOf(false) }

    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        if (!remoteLoaded) {
            FallbackSiteBadge(
                host = host,
                title = title,
                size = size,
                cornerRadius = cornerRadius,
                accentOverride = accentOverride
            )
        }

        if (candidateUrl != null) {
            AsyncImage(
                model = candidateUrl,
                contentDescription = title.ifBlank { host },
                contentScale = ContentScale.Crop,
                onSuccess = { remoteLoaded = true },
                onError = { remoteLoaded = false },
                modifier = Modifier
                    .fillMaxSize()
                    .clip(shape)
                    .then(
                        if (remoteLoaded) {
                            Modifier
                                .background(Color.White.copy(alpha = 0.08f))
                                .border(0.75.dp, Color.White.copy(alpha = 0.18f), shape)
                        } else {
                            Modifier
                        }
                    )
            )
        }
    }
}

@Composable
fun FallbackSiteBadge(
    host: String,
    title: String,
    size: Dp,
    cornerRadius: Dp,
    accentOverride: Color? = null
) {
    val palette = LocalVeyraPalette.current
    val shape = RoundedCornerShape(cornerRadius)
    val labelSource = host.removePrefix("www.").ifBlank { title }
    val tint = accentOverride ?: remember(labelSource) {
        if (labelSource.isBlank()) palette.accentPrimary
        else FALLBACK_BADGE_COLORS[labelSource.hashCode().absoluteValue % FALLBACK_BADGE_COLORS.size]
    }
    val categoryIcon = remember(host) { semanticIconForHost(host) }
    val monogram = labelSource.firstOrNull { it.isLetterOrDigit() }?.uppercaseChar()?.toString()

    Box(
        modifier = Modifier
            .size(size)
            .clip(shape)
            .background(
                Brush.linearGradient(
                    listOf(
                        tint.copy(alpha = 0.28f),
                        Color.Black.copy(alpha = 0.45f)
                    )
                )
            )
            .border(0.9.dp, tint.copy(alpha = 0.52f), shape),
        contentAlignment = Alignment.Center
    ) {
        if (categoryIcon != null) {
            Icon(
                imageVector = categoryIcon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(size * 0.58f)
            )
        } else if (monogram != null) {
            Text(
                text = monogram,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = (size.value * 0.44f).sp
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

private fun semanticIconForHost(host: String): ImageVector? {
    val h = host.lowercase()
    return when {
        h.isBlank() -> Icons.Rounded.Language
        "github" in h || "gitlab" in h || "stackoverflow" in h || "codepen" in h || "rust-lang" in h -> Icons.Rounded.Code
        "youtube" in h || "twitch" in h || "vimeo" in h || "netflix" in h -> Icons.Rounded.PlayArrow
        "wikipedia" in h || "mozilla" in h || "docs." in h || "medium" in h || "arxiv" in h -> Icons.Rounded.AutoStories
        "mail" in h || "gmail" in h || "proton" in h || "outlook" in h -> Icons.Rounded.Mail
        "amazon" in h || "ebay" in h || "shopify" in h -> Icons.Rounded.ShoppingBag
        "spotify" in h || "soundcloud" in h -> Icons.Rounded.MusicNote
        "reddit" in h || "ycombinator" in h || "news" in h -> Icons.Rounded.Public
        else -> null
    }
}
