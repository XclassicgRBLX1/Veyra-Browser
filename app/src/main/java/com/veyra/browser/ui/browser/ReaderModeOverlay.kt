package com.veyra.browser.ui.browser

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.TextDecrease
import androidx.compose.material.icons.rounded.TextIncrease
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.veyra.browser.rust.ReaderArticle
import com.veyra.browser.ui.theme.LiquidGlassBox
import com.veyra.browser.ui.theme.LiquidGlassRole
import com.veyra.browser.ui.theme.LocalVeyraPalette

private enum class ReaderPaperTheme(val bg: Color, val fg: Color, val label: String) {
    OBSIDIAN(Color(0xFF0A0C12), Color(0xFFE9EDF7), "Dark"),
    SEPIA(Color(0xFFF6EFE2), Color(0xFF2D2418), "Sepia"),
    PAPER(Color(0xFFFAFBFD), Color(0xFF141824), "Light")
}

@Composable
fun ReaderModeOverlay(
    article: ReaderArticle,
    onClose: () -> Unit
) {
    val palette = LocalVeyraPalette.current
    var fontSizeSp by remember { mutableStateOf(17) }
    var useSerif by remember { mutableStateOf(true) }
    var paper by remember { mutableStateOf(if (palette.isDark) ReaderPaperTheme.OBSIDIAN else ReaderPaperTheme.PAPER) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(paper.bg)
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 22.dp, end = 22.dp, top = 76.dp, bottom = 110.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Column {
                    Text(
                        text = "${article.siteName} · ${article.readingTimeMinutes} min read",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.accentPrimary
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = article.title,
                        fontSize = (fontSizeSp + 9).sp,
                        lineHeight = (fontSizeSp + 16).sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = if (useSerif) FontFamily.Serif else FontFamily.SansSerif,
                        color = paper.fg
                    )
                    if (article.byline.isNotBlank()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "By ${article.byline}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = paper.fg.copy(alpha = 0.7f)
                        )
                    }
                }
            }

            items(article.blocks) { block ->
                val family = if (block.type == "code") FontFamily.Monospace
                else if (useSerif) FontFamily.Serif else FontFamily.SansSerif

                when (block.type) {
                    "h1", "h2", "h3" -> Text(
                        text = block.text,
                        fontSize = (fontSizeSp + 4).sp,
                        lineHeight = (fontSizeSp + 10).sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = family,
                        color = paper.fg,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                    "blockquote" -> Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(palette.accentPrimary.copy(alpha = 0.12f))
                            .padding(14.dp)
                    ) {
                        Text(
                            text = block.text,
                            fontSize = fontSizeSp.sp,
                            lineHeight = (fontSizeSp + 8).sp,
                            fontStyle = FontStyle.Italic,
                            fontFamily = family,
                            color = paper.fg.copy(alpha = 0.9f)
                        )
                    }
                    "code" -> Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color.Black.copy(alpha = 0.25f))
                            .padding(12.dp)
                    ) {
                        Text(
                            text = block.text,
                            fontSize = (fontSizeSp - 2).sp,
                            fontFamily = FontFamily.Monospace,
                            color = paper.fg
                        )
                    }
                    "li" -> Text(
                        text = "• ${block.text}",
                        fontSize = fontSizeSp.sp,
                        lineHeight = (fontSizeSp + 8).sp,
                        fontFamily = family,
                        color = paper.fg.copy(alpha = 0.92f)
                    )
                    else -> Text(
                        text = block.text,
                        fontSize = fontSizeSp.sp,
                        lineHeight = (fontSizeSp + 9).sp,
                        fontFamily = family,
                        color = paper.fg.copy(alpha = 0.92f)
                    )
                }
            }
        }

        // Top Liquid Glass Reader Toolbar
        LiquidGlassBox(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            cornerRadius = 22.dp,
            elevated = true
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { fontSizeSp = (fontSizeSp - 1).coerceAtLeast(13) }) {
                        Icon(Icons.Rounded.TextDecrease, contentDescription = "Smaller text", tint = palette.textPrimary)
                    }
                    Text("${fontSizeSp}sp", style = MaterialTheme.typography.labelMedium, color = palette.textSecondary)
                    IconButton(onClick = { fontSizeSp = (fontSizeSp + 1).coerceAtMost(26) }) {
                        Icon(Icons.Rounded.TextIncrease, contentDescription = "Larger text", tint = palette.textPrimary)
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    LiquidGlassBox(cornerRadius = 14.dp, onClick = { useSerif = !useSerif }) {
                        Text(
                            text = if (useSerif) "Serif" else "Sans",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.textPrimary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                    LiquidGlassBox(
                        cornerRadius = 14.dp,
                        onClick = {
                            paper = when (paper) {
                                ReaderPaperTheme.OBSIDIAN -> ReaderPaperTheme.SEPIA
                                ReaderPaperTheme.SEPIA -> ReaderPaperTheme.PAPER
                                ReaderPaperTheme.PAPER -> ReaderPaperTheme.OBSIDIAN
                            }
                        }
                    ) {
                        Text(
                            text = paper.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.textPrimary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(2.dp))
                    IconButton(onClick = onClose) {
                        Icon(Icons.Rounded.Close, contentDescription = "Exit Reader Mode", tint = palette.textPrimary)
                    }
                }
            }
        }
    }
}
