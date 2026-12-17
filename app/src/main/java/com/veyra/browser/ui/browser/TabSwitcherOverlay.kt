package com.veyra.browser.ui.browser

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.veyra.browser.data.model.BrowserTab
import com.veyra.browser.data.model.ClosedTabRecord
import com.veyra.browser.data.model.TabLayoutStyle
import com.veyra.browser.engine.UrlAndSearchUtils
import com.veyra.browser.ui.theme.LiquidGlassBox
import com.veyra.browser.ui.theme.LocalVeyraPalette

@Composable
fun TabSwitcherOverlay(
    tabs: List<BrowserTab>,
    activeTabId: String,
    thumbnails: Map<String, Bitmap>,
    closedTabs: List<ClosedTabRecord>,
    layoutStyle: TabLayoutStyle,
    confirmCloseAll: Boolean,
    onSelectTab: (String) -> Unit,
    onDuplicateTab: (String) -> Unit,
    onCloseTab: (String) -> Unit,
    onNewTab: (Boolean) -> Unit,
    onCloseAll: (privateOnly: Boolean) -> Unit,
    onRestoreClosedTab: (ClosedTabRecord) -> Unit,
    onClearClosedTabs: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalVeyraPalette.current
    var showPrivateOnly by remember { mutableStateOf(false) }
    var showConfirmCloseAll by remember { mutableStateOf(false) }

    val visibleTabs = remember(tabs, showPrivateOnly) {
        if (showPrivateOnly) tabs.filter { it.isPrivate } else tabs
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.backgroundBase.copy(alpha = 0.88f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 24.dp, bottom = 16.dp)
        ) {
            // Top bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterPill(
                        label = "All (${tabs.size})",
                        selected = !showPrivateOnly,
                        onClick = { showPrivateOnly = false }
                    )
                    FilterPill(
                        label = "Private (${tabs.count { it.isPrivate }})",
                        selected = showPrivateOnly,
                        onClick = { showPrivateOnly = true }
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = {
                        if (confirmCloseAll && visibleTabs.size > 1) {
                            showConfirmCloseAll = true
                        } else {
                            onCloseAll(showPrivateOnly)
                        }
                    }) {
                        Icon(
                            Icons.Rounded.DeleteSweep,
                            contentDescription = "Close all tabs",
                            tint = palette.textSecondary
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(
                            Icons.Rounded.Close,
                            contentDescription = "Back to browser",
                            tint = palette.textPrimary
                        )
                    }
                }
            }

            // Recently closed tabs tray
            if (!showPrivateOnly && closedTabs.isNotEmpty()) {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Recently Closed",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.textSecondary
                        )
                        Text(
                            text = "Clear",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.accentPrimary,
                            modifier = Modifier.clickable { onClearClosedTabs() }
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(closedTabs.take(10), key = { it.id }) { closed ->
                            LiquidGlassBox(
                                cornerRadius = 16.dp,
                                onClick = { onRestoreClosedTab(closed) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        Icons.Rounded.Restore,
                                        contentDescription = "Restore",
                                        tint = palette.accentSecondary,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = closed.title.ifBlank { UrlAndSearchUtils.formatDisplayHost(closed.url) },
                                        style = MaterialTheme.typography.labelMedium,
                                        color = palette.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.width(120.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Tabs Grid or Stack
            Box(modifier = Modifier.weight(1f)) {
                if (visibleTabs.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            text = if (showPrivateOnly) "No private tabs open" else "No tabs open",
                            style = MaterialTheme.typography.bodyLarge,
                            color = palette.textMuted
                        )
                    }
                } else if (layoutStyle == TabLayoutStyle.GRID) {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        contentPadding = PaddingValues(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(visibleTabs, key = { it.id }) { tab ->
                            TabPreviewCard(
                                tab = tab,
                                isActive = tab.id == activeTabId,
                                thumbnail = thumbnails[tab.id],
                                compact = false,
                                onSelect = { onSelectTab(tab.id) },
                                onDuplicate = { onDuplicateTab(tab.id) },
                                onClose = { onCloseTab(tab.id) }
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(visibleTabs, key = { it.id }) { tab ->
                            TabPreviewCard(
                                tab = tab,
                                isActive = tab.id == activeTabId,
                                thumbnail = thumbnails[tab.id],
                                compact = true,
                                onSelect = { onSelectTab(tab.id) },
                                onDuplicate = { onDuplicateTab(tab.id) },
                                onClose = { onCloseTab(tab.id) }
                            )
                        }
                    }
                }
            }

            // Bottom Liquid Action Dock
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                LiquidGlassBox(
                    modifier = Modifier.weight(1f),
                    cornerRadius = 22.dp,
                    elevated = true,
                    accentGlow = true,
                    onClick = { onNewTab(false) }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 14.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, tint = palette.textPrimary)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("New Tab", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                    }
                }

                LiquidGlassBox(
                    modifier = Modifier.weight(1f),
                    cornerRadius = 22.dp,
                    elevated = true,
                    onClick = { onNewTab(true) }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 14.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.VisibilityOff, contentDescription = null, tint = palette.privateAccent)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Private Tab", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                    }
                }
            }
        }
    }

    if (showConfirmCloseAll) {
        AlertDialog(
            onDismissRequest = { showConfirmCloseAll = false },
            title = { Text("Close All Tabs?") },
            text = { Text("Close ${visibleTabs.size} open tabs?") },
            confirmButton = {
                TextButton(onClick = {
                    showConfirmCloseAll = false
                    onCloseAll(showPrivateOnly)
                }) { Text("Close All") }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmCloseAll = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun FilterPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val palette = LocalVeyraPalette.current
    LiquidGlassBox(
        cornerRadius = 20.dp,
        elevated = selected,
        accentGlow = selected,
        onClick = onClick
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            ),
            color = if (selected) palette.textPrimary else palette.textSecondary,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
        )
    }
}

@Composable
private fun TabPreviewCard(
    tab: BrowserTab,
    isActive: Boolean,
    thumbnail: Bitmap?,
    compact: Boolean,
    onSelect: () -> Unit,
    onDuplicate: () -> Unit,
    onClose: () -> Unit
) {
    val palette = LocalVeyraPalette.current
    LiquidGlassBox(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = 22.dp,
        elevated = isActive,
        accentGlow = isActive,
        onClick = onSelect
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (tab.isPrivate) {
                    Icon(
                        Icons.Rounded.VisibilityOff,
                        contentDescription = "Private",
                        tint = palette.privateAccent,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                }
                Text(
                    text = tab.title.ifBlank { "New Tab" },
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    imageVector = Icons.Rounded.ContentCopy,
                    contentDescription = "Duplicate tab",
                    tint = palette.textSecondary,
                    modifier = Modifier
                        .size(18.dp)
                        .clip(CircleShape)
                        .clickable { onDuplicate() }
                        .padding(2.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Close tab",
                    tint = palette.textSecondary,
                    modifier = Modifier
                        .size(18.dp)
                        .clip(CircleShape)
                        .clickable { onClose() }
                        .padding(2.dp)
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (compact) 88.dp else 132.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(
                                palette.backgroundBase,
                                (if (tab.isPrivate) palette.privateAccent else palette.accentPrimary).copy(alpha = 0.22f)
                            )
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (!tab.isStartPage && thumbnail != null) {
                    Image(
                        bitmap = thumbnail.asImageBitmap(),
                        contentDescription = tab.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = if (tab.isStartPage) "VEYRA" else UrlAndSearchUtils.formatDisplayHost(tab.url),
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 8.dp)
                        )
                        if (tab.isHibernated) {
                            Text(
                                text = "Hibernated (Memory Saved)",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.accentSecondary
                            )
                        }
                    }
                }
            }
        }
    }
}
