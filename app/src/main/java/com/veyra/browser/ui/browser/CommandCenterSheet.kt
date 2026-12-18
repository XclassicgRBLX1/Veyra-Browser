package com.veyra.browser.ui.browser

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddToHomeScreen
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DesktopWindows
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Splitscreen
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.ViewSidebar
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material.icons.rounded.ZoomOut
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.veyra.browser.rust.BrowserTab
import com.veyra.browser.rust.CommandActionConfig
import com.veyra.browser.rust.CustomCommandShortcut
import com.veyra.browser.rust.VeyraNative
import com.veyra.browser.ui.theme.LiquidGlassRole
import com.veyra.browser.ui.theme.LocalVeyraPalette
import com.veyra.browser.ui.theme.SiteFavicon
import com.veyra.browser.ui.theme.backdropBlur
import com.veyra.browser.ui.theme.liquidGlass
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

data class CommandCategorySpec(
    val id: String,
    val label: String,
    val icon: ImageVector
)

val COMMAND_CATEGORIES = listOf(
    CommandCategorySpec("all", "All", Icons.Rounded.GridView),
    CommandCategorySpec("page_actions", "Page Actions", Icons.Rounded.AutoStories),
    CommandCategorySpec("browser_tools", "Browser Tools", Icons.Rounded.Extension),
    CommandCategorySpec("library", "Library", Icons.Rounded.Bookmarks),
    CommandCategorySpec("privacy_security", "Privacy & Security", Icons.Rounded.Shield),
    CommandCategorySpec("appearance", "Appearance", Icons.Rounded.Palette),
    CommandCategorySpec("tab_management", "Tab Management", Icons.Rounded.ViewSidebar)
)

@Composable
fun CommandCenterOverlay(
    visible: Boolean,
    activeTab: BrowserTab,
    favicons: Map<String, Bitmap>,
    selectedCategory: String,
    commandActions: List<CommandActionConfig>,
    customShortcuts: List<CustomCommandShortcut>,
    splitEnabled: Boolean,
    isBookmarked: Boolean,
    isDarkReaderActive: Boolean,
    onSelectCategory: (String) -> Unit,
    onExecuteBuiltIn: (actionId: String) -> Unit,
    onExecuteCustomShortcut: (CustomCommandShortcut) -> Unit,
    onZoomIn: () -> Unit,
    onZoomOut: () -> Unit,
    onZoomReset: () -> Unit,
    onTogglePinAction: (String) -> Unit,
    onToggleVisibleAction: (String) -> Unit,
    onReorderAction: (fromId: String, toId: String) -> Unit,
    onAddCustomShortcut: (label: String, category: String, actionType: String, payload: String, iconKey: String, pinned: Boolean) -> Unit,
    onDeleteCustomShortcut: (String) -> Unit,
    onResetCustomization: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalVeyraPalette.current
    val scope = rememberCoroutineScope()
    var searchQuery by remember { mutableStateOf("") }
    var isExpanded by remember { mutableStateOf(false) }
    var isCustomizeMode by remember { mutableStateOf(false) }
    var showCreateShortcutDialog by remember { mutableStateOf(false) }
    var highlightedActionId by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(visible) {
        if (!visible) {
            searchQuery = ""
            isCustomizeMode = false
            highlightedActionId = null
        }
    }

    fun triggerBuiltInWithFeedback(id: String) {
        highlightedActionId = id
        scope.launch {
            delay(110)
            highlightedActionId = null
            onExecuteBuiltIn(id)
        }
    }

    fun triggerCustomWithFeedback(sc: CustomCommandShortcut) {
        highlightedActionId = sc.id
        scope.launch {
            delay(110)
            highlightedActionId = null
            onExecuteCustomShortcut(sc)
        }
    }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(animationSpec = spring(stiffness = Spring.StiffnessMedium)) +
            slideInVertically(
                initialOffsetY = { it / 2 },
                animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow)
            ),
        exit = fadeOut(animationSpec = spring(stiffness = Spring.StiffnessMedium)) +
            slideOutVertically(
                targetOffsetY = { it / 2 },
                animationSpec = spring(dampingRatio = 0.9f, stiffness = Spring.StiffnessMedium)
            ),
        modifier = Modifier.fillMaxSize()
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val containerMaxHeight = maxHeight
            val wideLayout = maxWidth >= 520.dp
            val columnCount = if (wideLayout) 3 else 2

            val collapsedTarget = (containerMaxHeight * 0.56f).coerceIn(310.dp, 460.dp)
            val expandedTarget = (containerMaxHeight * 0.93f).coerceAtLeast(collapsedTarget)
            var dragDeltaDp by remember { mutableFloatStateOf(0f) }
            val density = LocalDensity.current

            val animatedHeight by animateDpAsState(
                targetValue = ((if (isExpanded) expandedTarget else collapsedTarget) - dragDeltaDp.dp)
                    .coerceIn(220.dp, expandedTarget),
                animationSpec = spring(dampingRatio = 0.84f, stiffness = Spring.StiffnessMediumLow),
                label = "command_sheet_height"
            )

            // Scrim above the sheet — leaves bottom/top toolbar completely uncovered!
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.52f))
                    .backdropBlur(if (palette.glassBlurEnabled) 10f else 0f)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onDismiss
                    )
            )

            val sheetShape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp, bottomStart = 18.dp, bottomEnd = 18.dp)
            val electricPurple = palette.accentPrimary

            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 4.dp)
                    .height(animatedHeight)
                    .shadow(
                        elevation = 24.dp,
                        shape = sheetShape,
                        ambientColor = electricPurple.copy(alpha = 0.35f),
                        spotColor = electricPurple.copy(alpha = 0.45f)
                    )
                    .clip(sheetShape)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color(0xEE0D0A18),
                                Color(0xF607070D),
                                Color(0xFA05050A)
                            )
                        )
                    )
                    .liquidGlass(
                        role = LiquidGlassRole.DOCK,
                        cornerRadius = 26.dp,
                        elevated = true,
                        accentGlow = true
                    )
                    .clickable(enabled = false) {}
            ) {
                // Crystal top reflection sheen + drag handle
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    Color.White.copy(alpha = 0.06f),
                                    electricPurple.copy(alpha = 0.14f),
                                    Color.White.copy(alpha = 0.04f)
                                )
                            )
                        )
                        .pointerInput(Unit) {
                            detectVerticalDragGestures(
                                onDragEnd = {
                                    when {
                                        dragDeltaDp > 95f && !isExpanded -> onDismiss()
                                        dragDeltaDp > 80f && isExpanded -> isExpanded = false
                                        dragDeltaDp < -55f -> isExpanded = true
                                    }
                                    dragDeltaDp = 0f
                                },
                                onDragCancel = { dragDeltaDp = 0f },
                                onVerticalDrag = { _, dragAmountPx ->
                                    dragDeltaDp += with(density) { dragAmountPx.toDp().value }
                                }
                            )
                        }
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterHorizontally)
                            .clickable { isExpanded = !isExpanded }
                            .padding(vertical = 3.dp, horizontal = 24.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .width(42.dp)
                                .height(4.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(
                                            Color.White.copy(alpha = 0.35f),
                                            electricPurple.copy(alpha = 0.85f),
                                            Color.White.copy(alpha = 0.35f)
                                        )
                                    )
                                )
                        )
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    // Title + Active Site Icon + Customize / Add / Expand controls
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            SiteFavicon(
                                url = activeTab.url,
                                title = activeTab.title,
                                faviconUrl = activeTab.faviconUrl,
                                cachedBitmap = favicons[VeyraNative.extractHost(activeTab.url)],
                                isPrivate = activeTab.isPrivate,
                                isStartPage = activeTab.isStartPage,
                                size = 28.dp,
                                cornerRadius = 8.dp
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isCustomizeMode) "Customize Command Center" else "Command Center",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = palette.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = when {
                                        isCustomizeMode -> "Hold & drag to reorder · Toggle visibility or pin"
                                        activeTab.isStartPage -> "VEYRA Start Page · Crystal Glass"
                                        else -> VeyraNative.formatDisplayHost(activeTab.url)
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isCustomizeMode) electricPurple else palette.textMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            HeaderPillButton(
                                icon = Icons.Rounded.Add,
                                label = "Shortcut",
                                highlighted = false,
                                onClick = { showCreateShortcutDialog = true }
                            )
                            HeaderPillButton(
                                icon = Icons.Rounded.Tune,
                                label = if (isCustomizeMode) "Done" else "Edit",
                                highlighted = isCustomizeMode,
                                onClick = { isCustomizeMode = !isCustomizeMode }
                            )
                            IconButton(
                                onClick = { isExpanded = !isExpanded },
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(
                                    imageVector = if (isExpanded) Icons.Rounded.ExpandMore else Icons.Rounded.ExpandLess,
                                    contentDescription = if (isExpanded) "Collapse sheet" else "Expand sheet",
                                    tint = palette.textSecondary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // Search Bar inside Command Center
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color.Black.copy(alpha = 0.44f))
                            .border(1.dp, electricPurple.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Rounded.Search,
                            contentDescription = null,
                            tint = electricPurple,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Box(modifier = Modifier.weight(1f)) {
                            if (searchQuery.isEmpty()) {
                                Text(
                                    text = "Search actions, tools, or custom shortcuts…",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.textMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            BasicTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyMedium.copy(color = palette.textPrimary),
                                cursorBrush = SolidColor(electricPurple),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        if (searchQuery.isNotEmpty()) {
                            Icon(
                                Icons.Rounded.Close,
                                contentDescription = "Clear search",
                                tint = palette.textMuted,
                                modifier = Modifier.size(18.dp).clickable { searchQuery = "" }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // Horizontally Scrollable Category Chips (remembers last selection in Rust)
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        contentPadding = PaddingValues(end = 8.dp)
                    ) {
                        items(COMMAND_CATEGORIES, key = { it.id }) { cat ->
                            val selected = selectedCategory == cat.id
                            val chipBg by animateColorAsState(
                                targetValue = if (selected) electricPurple else Color.Black.copy(alpha = 0.36f),
                                label = "cat_chip_bg"
                            )
                            val chipFg = if (selected) palette.onAccent else palette.textSecondary
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(chipBg)
                                    .border(
                                        width = 1.dp,
                                        color = if (selected) Color.White.copy(alpha = 0.4f) else palette.hairline,
                                        shape = RoundedCornerShape(14.dp)
                                    )
                                    .clickable { onSelectCategory(cat.id) }
                                    .padding(horizontal = 11.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = cat.icon,
                                    contentDescription = null,
                                    tint = chipFg,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = cat.label,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    color = chipFg
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(color = palette.hairline, thickness = 0.5.dp)

                // Scrollable Categorized Body
                val queryLower = searchQuery.trim().lowercase()
                val visibleActions = remember(commandActions, isCustomizeMode, queryLower) {
                    commandActions.filter { act ->
                        (isCustomizeMode || act.visible) &&
                            (queryLower.isEmpty() ||
                                act.title.lowercase().contains(queryLower) ||
                                act.subtitle.lowercase().contains(queryLower) ||
                                act.category.lowercase().contains(queryLower))
                    }
                }
                val visibleCustom = remember(customShortcuts, isCustomizeMode, queryLower) {
                    customShortcuts.filter { sc ->
                        (isCustomizeMode || sc.visible) &&
                            (queryLower.isEmpty() ||
                                sc.label.lowercase().contains(queryLower) ||
                                sc.payload.lowercase().contains(queryLower))
                    }
                }

                val pinnedBuiltIns = remember(visibleActions) { visibleActions.filter { it.pinned } }
                val pinnedCustoms = remember(visibleCustom) { visibleCustom.filter { it.pinned } }

                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Customize Banner
                    if (isCustomizeMode) {
                        item(key = "customize_bar") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(electricPurple.copy(alpha = 0.14f))
                                    .border(1.dp, electricPurple.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Long-press & drag tiles to reorder or tap icons to pin/hide",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textPrimary,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(Color.Black.copy(alpha = 0.4f))
                                        .clickable { onResetCustomization() }
                                        .padding(horizontal = 8.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Rounded.RestartAlt, contentDescription = null, tint = electricPurple, modifier = Modifier.size(14.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Reset", style = MaterialTheme.typography.labelSmall, color = electricPurple)
                                }
                            }
                        }
                    }

                    // 1. Pinned Quick Strip (Drag-and-Drop Reorderable!)
                    if ((pinnedBuiltIns.isNotEmpty() || pinnedCustoms.isNotEmpty()) && selectedCategory == "all" && queryLower.isEmpty()) {
                        item(key = "pinned_section") {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                SectionHeader(title = "Pinned Actions", badge = "${pinnedBuiltIns.size + pinnedCustoms.size} pinned")
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(pinnedBuiltIns, key = { "pin_b_${it.id}" }) { act ->
                                        val isHighlighted = isActionActive(act.id, activeTab, splitEnabled, isBookmarked, isDarkReaderActive)
                                        PinnedQuickTile(
                                            label = resolveDynamicTitle(act, splitEnabled, isBookmarked),
                                            icon = resolveDynamicIcon(act, isBookmarked),
                                            highlighted = isHighlighted,
                                            flashing = highlightedActionId == act.id,
                                            customizeMode = isCustomizeMode,
                                            allIds = visibleActions.map { it.id },
                                            itemId = act.id,
                                            onReorder = onReorderAction,
                                            onClick = {
                                                if (isCustomizeMode) onTogglePinAction(act.id)
                                                else triggerBuiltInWithFeedback(act.id)
                                            }
                                        )
                                    }
                                    items(pinnedCustoms, key = { "pin_c_${it.id}" }) { sc ->
                                        PinnedCustomTile(
                                            shortcut = sc,
                                            flashing = highlightedActionId == sc.id,
                                            customizeMode = isCustomizeMode,
                                            onClick = {
                                                if (isCustomizeMode) onTogglePinAction(sc.id)
                                                else triggerCustomWithFeedback(sc)
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // 2. Inline Page Zoom Bar when relevant
                    val showZoom = (selectedCategory == "all" || selectedCategory == "page_actions") &&
                        (queryLower.isEmpty() || "zoom".contains(queryLower) || "scale".contains(queryLower))
                    if (showZoom) {
                        item(key = "zoom_control") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(Color.Black.copy(alpha = 0.36f))
                                    .border(1.dp, palette.hairline, RoundedCornerShape(16.dp))
                                    .padding(horizontal = 14.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column {
                                    Text("Page Zoom", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), color = palette.textPrimary)
                                    Text("Tap % to reset to 100%", style = MaterialTheme.typography.labelSmall, color = palette.textMuted)
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(onClick = onZoomOut, modifier = Modifier.size(40.dp)) {
                                        Icon(Icons.Rounded.ZoomOut, contentDescription = "Zoom out", tint = palette.textPrimary)
                                    }
                                    Text(
                                        text = "${activeTab.zoomPercent}%",
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                        color = electricPurple,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(electricPurple.copy(alpha = 0.14f))
                                            .clickable { onZoomReset() }
                                            .padding(horizontal = 10.dp, vertical = 5.dp)
                                    )
                                    IconButton(onClick = onZoomIn, modifier = Modifier.size(40.dp)) {
                                        Icon(Icons.Rounded.ZoomIn, contentDescription = "Zoom in", tint = palette.textPrimary)
                                    }
                                }
                            }
                        }
                    }

                    // 3. Custom Shortcuts Section (when matching)
                    val matchingCustom = if (selectedCategory == "all") {
                        visibleCustom
                    } else {
                        visibleCustom.filter { it.category == selectedCategory }
                    }
                    if (matchingCustom.isNotEmpty()) {
                        item(key = "custom_shortcuts_section") {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                SectionHeader(title = "Custom Shortcuts", badge = "${matchingCustom.size}")
                                matchingCustom.chunked(columnCount).forEach { rowItems ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        rowItems.forEach { sc ->
                                            CustomShortcutCommandTile(
                                                modifier = Modifier.weight(1f),
                                                shortcut = sc,
                                                flashing = highlightedActionId == sc.id,
                                                customizeMode = isCustomizeMode,
                                                allCustomIds = customShortcuts.map { it.id },
                                                onClick = { triggerCustomWithFeedback(sc) },
                                                onTogglePin = { onTogglePinAction(sc.id) },
                                                onDelete = { onDeleteCustomShortcut(sc.id) },
                                                onReorder = onReorderAction
                                            )
                                        }
                                        repeat(columnCount - rowItems.size) {
                                            Spacer(modifier = Modifier.weight(1f))
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // 4. Categorized Built-In Sections
                    val sectionsToRender = if (selectedCategory == "all") {
                        COMMAND_CATEGORIES.drop(1)
                    } else {
                        COMMAND_CATEGORIES.filter { it.id == selectedCategory }
                    }

                    var renderedAnySection = false
                    sectionsToRender.forEach { catSpec ->
                        val catActions = visibleActions.filter { it.category == catSpec.id }
                        if (catActions.isNotEmpty()) {
                            renderedAnySection = true
                            item(key = "sec_${catSpec.id}") {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    SectionHeader(title = catSpec.label, badge = "${catActions.size}")
                                    catActions.chunked(columnCount).forEach { rowItems ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            rowItems.forEach { act ->
                                                    val active = isActionActive(act.id, activeTab, splitEnabled, isBookmarked, isDarkReaderActive) || (act.id == "liquid_glass_toggle" && palette.liquidGlassEnabled)
                                                CommandActionTile(
                                                    modifier = Modifier.weight(1f),
                                                    action = act,
                                                    dynamicTitle = resolveDynamicTitle(act, splitEnabled, isBookmarked),
                                                    dynamicIcon = resolveDynamicIcon(act, isBookmarked),
                                                    stateBadge = resolveStateBadge(act.id, activeTab, splitEnabled, isBookmarked, isDarkReaderActive, palette.liquidGlassEnabled),
                                                    active = active,
                                                    flashing = highlightedActionId == act.id,
                                                    customizeMode = isCustomizeMode,
                                                    allActions = visibleActions,
                                                    onClick = {
                                                        if (!isCustomizeMode) triggerBuiltInWithFeedback(act.id)
                                                    },
                                                    onTogglePin = { onTogglePinAction(act.id) },
                                                    onToggleVisible = { onToggleVisibleAction(act.id) },
                                                    onReorder = onReorderAction
                                                )
                                            }
                                            repeat(columnCount - rowItems.size) {
                                                Spacer(modifier = Modifier.weight(1f))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (!renderedAnySection && matchingCustom.isEmpty()) {
                        item(key = "empty_search") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(Color.Black.copy(alpha = 0.28f))
                                    .padding(20.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "No matching commands found. Try another search or tap + Shortcut.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.textMuted
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateShortcutDialog) {
        CreateCustomShortcutDialog(
            onDismiss = { showCreateShortcutDialog = false },
            onSave = { label, cat, type, payload, iconKey, pinned ->
                onAddCustomShortcut(label, cat, type, payload, iconKey, pinned)
                showCreateShortcutDialog = false
            }
        )
    }
}

@Composable
private fun HeaderPillButton(
    icon: ImageVector,
    label: String,
    highlighted: Boolean,
    onClick: () -> Unit
) {
    val palette = LocalVeyraPalette.current
    val bg = if (highlighted) palette.accentPrimary else Color.Black.copy(alpha = 0.38f)
    val fg = if (highlighted) palette.onAccent else palette.textPrimary
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(bg)
            .border(1.dp, if (highlighted) Color.White.copy(alpha = 0.4f) else palette.hairline, RoundedCornerShape(12.dp))
            .clickable { onClick() }
            .padding(horizontal = 9.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = label, tint = fg, modifier = Modifier.size(14.dp))
        Spacer(modifier = Modifier.width(4.dp))
        Text(label, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold), color = fg)
    }
}

@Composable
private fun SectionHeader(title: String, badge: String) {
    val palette = LocalVeyraPalette.current
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            color = palette.textPrimary
        )
        Text(
            text = badge,
            style = MaterialTheme.typography.labelSmall,
            color = palette.accentPrimary
        )
    }
}

@Composable
private fun PinnedQuickTile(
    label: String,
    icon: ImageVector,
    highlighted: Boolean,
    flashing: Boolean,
    customizeMode: Boolean,
    allIds: List<String>,
    itemId: String,
    onReorder: (String, String) -> Unit,
    onClick: () -> Unit
) {
    val palette = LocalVeyraPalette.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed || flashing) 0.94f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "pin_scale"
    )
    var dragOffsetX by remember { mutableFloatStateOf(0f) }

    val activeTint = highlighted || flashing
    val bg = if (activeTint) palette.accentPrimary else Color.Black.copy(alpha = 0.42f)
    val fg = if (activeTint) palette.onAccent else palette.textPrimary

    Row(
        modifier = Modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                translationX = dragOffsetX
            }
            .pointerInput(itemId, allIds.size) {
                detectDragGesturesAfterLongPress(
                    onDragStart = { dragOffsetX = 0f },
                    onDragEnd = { dragOffsetX = 0f },
                    onDragCancel = { dragOffsetX = 0f },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        dragOffsetX += dragAmount.x
                        val idx = allIds.indexOf(itemId)
                        if (dragOffsetX > 64f && idx in 0 until allIds.lastIndex) {
                            onReorder(itemId, allIds[idx + 1])
                            dragOffsetX = 0f
                        } else if (dragOffsetX < -64f && idx > 0) {
                            onReorder(itemId, allIds[idx - 1])
                            dragOffsetX = 0f
                        }
                    }
                )
            }
            .clip(RoundedCornerShape(14.dp))
            .background(bg)
            .border(
                1.dp,
                if (activeTint) Color.White.copy(alpha = 0.45f) else palette.accentPrimary.copy(alpha = 0.35f),
                RoundedCornerShape(14.dp)
            )
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = label, tint = if (activeTint) fg else palette.accentPrimary, modifier = Modifier.size(17.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = fg,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (customizeMode) {
            Spacer(modifier = Modifier.width(5.dp))
            Icon(Icons.Rounded.Close, contentDescription = "Unpin", tint = palette.warning, modifier = Modifier.size(13.dp))
        }
    }
}

@Composable
private fun PinnedCustomTile(
    shortcut: CustomCommandShortcut,
    flashing: Boolean,
    customizeMode: Boolean,
    onClick: () -> Unit
) {
    val palette = LocalVeyraPalette.current
    val scale by animateFloatAsState(if (flashing) 0.94f else 1f, label = "pin_custom_scale")
    Row(
        modifier = Modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(RoundedCornerShape(14.dp))
            .background(if (flashing) palette.accentPrimary else Color.Black.copy(alpha = 0.42f))
            .border(1.dp, palette.accentSecondary.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
            .clickable { onClick() }
            .padding(horizontal = 11.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (shortcut.actionType == "open_url") {
            SiteFavicon(url = shortcut.payload, title = shortcut.label, size = 18.dp, cornerRadius = 5.dp)
        } else {
            Icon(mapCommandIcon(shortcut.iconKey), contentDescription = null, tint = palette.accentSecondary, modifier = Modifier.size(17.dp))
        }
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = shortcut.label,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = palette.textPrimary,
            maxLines = 1
        )
        if (customizeMode) {
            Spacer(modifier = Modifier.width(5.dp))
            Icon(Icons.Rounded.Close, contentDescription = "Unpin", tint = palette.warning, modifier = Modifier.size(13.dp))
        }
    }
}

@Composable
private fun CommandActionTile(
    modifier: Modifier,
    action: CommandActionConfig,
    dynamicTitle: String,
    dynamicIcon: ImageVector,
    stateBadge: String?,
    active: Boolean,
    flashing: Boolean,
    customizeMode: Boolean,
    allActions: List<CommandActionConfig>,
    onClick: () -> Unit,
    onTogglePin: () -> Unit,
    onToggleVisible: () -> Unit,
    onReorder: (String, String) -> Unit
) {
    val palette = LocalVeyraPalette.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed || flashing) 0.96f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "cmd_tile_scale"
    )
    var dragOffsetY by remember { mutableFloatStateOf(0f) }

    val highlighted = (active || flashing) && action.visible
    val bgColor by animateColorAsState(
        targetValue = when {
            !action.visible -> Color.Black.copy(alpha = 0.18f)
            highlighted -> palette.accentPrimary.copy(alpha = 0.24f)
            else -> Color.Black.copy(alpha = 0.36f)
        },
        label = "cmd_tile_bg"
    )
    val borderColor = when {
        !action.visible -> palette.hairline.copy(alpha = 0.5f)
        highlighted -> palette.accentPrimary
        else -> palette.hairline
    }

    Column(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                translationY = dragOffsetY
                alpha = if (action.visible) 1f else 0.55f
            }
            .pointerInput(action.id, allActions.size) {
                detectDragGesturesAfterLongPress(
                    onDragStart = { dragOffsetY = 0f },
                    onDragEnd = { dragOffsetY = 0f },
                    onDragCancel = { dragOffsetY = 0f },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        dragOffsetY += dragAmount.y
                        val sameCat = allActions.filter { it.category == action.category }
                        val idx = sameCat.indexOfFirst { it.id == action.id }
                        if (dragOffsetY > 56f && idx in 0 until sameCat.lastIndex) {
                            onReorder(action.id, sameCat[idx + 1].id)
                            dragOffsetY = 0f
                        } else if (dragOffsetY < -56f && idx > 0) {
                            onReorder(action.id, sameCat[idx - 1].id)
                            dragOffsetY = 0f
                        }
                    }
                )
            }
            .clip(RoundedCornerShape(16.dp))
            .background(bgColor)
            .border(1.dp, borderColor, RoundedCornerShape(16.dp))
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (highlighted) palette.accentPrimary else palette.accentPrimary.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = dynamicIcon,
                    contentDescription = dynamicTitle,
                    tint = if (highlighted) palette.onAccent else palette.accentPrimary,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(modifier = Modifier.width(9.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = dynamicTitle,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = stateBadge ?: action.subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (stateBadge != null) palette.accentPrimary else palette.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        if (customizeMode) {
            val sameCat = allActions.filter { it.category == action.category }
            val idx = sameCat.indexOfFirst { it.id == action.id }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(
                        Icons.Rounded.DragHandle,
                        contentDescription = "Drag",
                        tint = palette.textMuted,
                        modifier = Modifier.size(15.dp)
                    )
                    if (idx > 0) {
                        Icon(
                            Icons.Rounded.KeyboardArrowUp,
                            contentDescription = "Move up",
                            tint = palette.textSecondary,
                            modifier = Modifier.size(18.dp).clickable { onReorder(action.id, sameCat[idx - 1].id) }
                        )
                    }
                    if (idx in 0 until sameCat.lastIndex) {
                        Icon(
                            Icons.Rounded.KeyboardArrowDown,
                            contentDescription = "Move down",
                            tint = palette.textSecondary,
                            modifier = Modifier.size(18.dp).clickable { onReorder(action.id, sameCat[idx + 1].id) }
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.PushPin,
                        contentDescription = if (action.pinned) "Unpin" else "Pin",
                        tint = if (action.pinned) palette.accentPrimary else palette.textMuted,
                        modifier = Modifier.size(17.dp).clickable { onTogglePin() }
                    )
                    Icon(
                        imageVector = if (action.visible) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                        contentDescription = if (action.visible) "Hide action" else "Show action",
                        tint = if (action.visible) palette.success else palette.textMuted,
                        modifier = Modifier.size(17.dp).clickable { onToggleVisible() }
                    )
                }
            }
        }
    }
}

@Composable
private fun CustomShortcutCommandTile(
    modifier: Modifier,
    shortcut: CustomCommandShortcut,
    flashing: Boolean,
    customizeMode: Boolean,
    allCustomIds: List<String>,
    onClick: () -> Unit,
    onTogglePin: () -> Unit,
    onDelete: () -> Unit,
    onReorder: (String, String) -> Unit
) {
    val palette = LocalVeyraPalette.current
    val scale by animateFloatAsState(if (flashing) 0.96f else 1f, label = "custom_scale")
    var dragY by remember { mutableFloatStateOf(0f) }

    Column(
        modifier = modifier
            .graphicsLayer { scaleX = scale; scaleY = scale; translationY = dragY }
            .pointerInput(shortcut.id, allCustomIds.size) {
                detectDragGesturesAfterLongPress(
                    onDragStart = { dragY = 0f },
                    onDragEnd = { dragY = 0f },
                    onDragCancel = { dragY = 0f },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        dragY += dragAmount.y
                        val idx = allCustomIds.indexOf(shortcut.id)
                        if (dragY > 56f && idx in 0 until allCustomIds.lastIndex) {
                            onReorder(shortcut.id, allCustomIds[idx + 1])
                            dragY = 0f
                        } else if (dragY < -56f && idx > 0) {
                            onReorder(shortcut.id, allCustomIds[idx - 1])
                            dragY = 0f
                        }
                    }
                )
            }
            .clip(RoundedCornerShape(16.dp))
            .background(if (flashing) palette.accentSecondary.copy(alpha = 0.25f) else Color.Black.copy(alpha = 0.36f))
            .border(1.dp, palette.accentSecondary.copy(alpha = 0.38f), RoundedCornerShape(16.dp))
            .clickable { if (!customizeMode) onClick() }
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            if (shortcut.actionType == "open_url") {
                SiteFavicon(
                    url = shortcut.payload,
                    title = shortcut.label,
                    size = 34.dp,
                    cornerRadius = 10.dp
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(palette.accentSecondary.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(mapCommandIcon(shortcut.iconKey), contentDescription = null, tint = palette.accentSecondary, modifier = Modifier.size(18.dp))
                }
            }
            Spacer(modifier = Modifier.width(9.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(shortcut.label, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold), color = palette.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    text = when (shortcut.actionType) {
                        "open_url" -> VeyraNative.formatDisplayHost(shortcut.payload)
                        "run_js" -> "Page Script"
                        else -> "Quick Search"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (customizeMode) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Rounded.PushPin,
                    contentDescription = "Pin",
                    tint = if (shortcut.pinned) palette.accentPrimary else palette.textMuted,
                    modifier = Modifier.size(17.dp).clickable { onTogglePin() }
                )
                Spacer(modifier = Modifier.width(10.dp))
                Icon(
                    Icons.Rounded.Delete,
                    contentDescription = "Delete",
                    tint = palette.danger,
                    modifier = Modifier.size(17.dp).clickable { onDelete() }
                )
            }
        }
    }
}

@Composable
private fun CreateCustomShortcutDialog(
    onDismiss: () -> Unit,
    onSave: (label: String, category: String, actionType: String, payload: String, iconKey: String, pinned: Boolean) -> Unit
) {
    val palette = LocalVeyraPalette.current
    var label by remember { mutableStateOf("") }
    var payload by remember { mutableStateOf("") }
    var actionType by remember { mutableStateOf("open_url") }
    var category by remember { mutableStateOf("browser_tools") }
    var pinned by remember { mutableStateOf(true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Create Command Shortcut") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text("Shortcut Name (e.g. GitHub)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("open_url" to "Website", "run_js" to "Page JS", "search_query" to "Search").forEach { (type, title) ->
                        val sel = actionType == type
                        Text(
                            text = title,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = if (sel) palette.onAccent else palette.textPrimary,
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (sel) palette.accentPrimary else Color.Black.copy(alpha = 0.28f))
                                .clickable { actionType = type }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
                OutlinedTextField(
                    value = payload,
                    onValueChange = { payload = it },
                    label = {
                        Text(
                            when (actionType) {
                                "open_url" -> "Website URL (e.g. github.com)"
                                "run_js" -> "JavaScript snippet"
                                else -> "Search query"
                            }
                        )
                    },
                    singleLine = actionType != "run_js",
                    minLines = if (actionType == "run_js") 2 else 1,
                    modifier = Modifier.fillMaxWidth()
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(COMMAND_CATEGORIES.drop(1)) { cat ->
                        val sel = category == cat.id
                        Text(
                            text = cat.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (sel) palette.onAccent else palette.textSecondary,
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (sel) palette.accentPrimary else Color.Black.copy(alpha = 0.26f))
                                .clickable { category = cat.id }
                                .padding(horizontal = 9.dp, vertical = 5.dp)
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Pin to Quick Strip", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = pinned, onCheckedChange = { pinned = it })
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = label.isNotBlank() && payload.isNotBlank(),
                onClick = {
                    val iconKey = when (actionType) {
                        "open_url" -> "Link"
                        "run_js" -> "Code"
                        else -> "Search"
                    }
                    onSave(label, category, actionType, payload, iconKey, pinned)
                }
            ) { Text("Create") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

private fun isActionActive(
    id: String,
    tab: BrowserTab,
    splitEnabled: Boolean,
    isBookmarked: Boolean,
    isDarkReader: Boolean
): Boolean = when (id) {
    "new_private_tab" -> tab.isPrivate
    "split_screen" -> splitEnabled
    "desktop_site" -> tab.isDesktopMode
    "toggle_bookmark" -> isBookmarked
    "reader_mode" -> tab.isReaderModeActive
    "translate" -> tab.isTranslated
    "app_mode" -> tab.isAppMode
    "dark_reader_toggle" -> isDarkReader
    else -> false
}

private fun resolveStateBadge(
    id: String,
    tab: BrowserTab,
    splitEnabled: Boolean,
    isBookmarked: Boolean,
    isDarkReader: Boolean,
    liquidGlassEnabled: Boolean
): String? = when (id) {
    "split_screen" -> if (splitEnabled) "Active" else null
    "desktop_site" -> if (tab.isDesktopMode) "1280px On" else null
    "toggle_bookmark" -> if (isBookmarked) "Saved" else null
    "reader_mode" -> if (tab.isReaderModeActive) "Reading" else null
    "translate" -> if (tab.isTranslated) (tab.translatedLanguage ?: "Translated") else null
    "app_mode" -> if (tab.isAppMode) "Active" else null
    "liquid_glass_toggle" -> if (liquidGlassEnabled) "Glass On" else "Solid UI"
    "dark_reader_toggle" -> if (isDarkReader) "On" else null
    else -> null
}

private fun resolveDynamicTitle(
    action: CommandActionConfig,
    splitEnabled: Boolean,
    isBookmarked: Boolean
): String = when (action.id) {
    "split_screen" -> if (splitEnabled) "Exit Split" else action.title
    "toggle_bookmark" -> if (isBookmarked) "Bookmarked" else action.title
    else -> action.title
}

private fun resolveDynamicIcon(
    action: CommandActionConfig,
    isBookmarked: Boolean
): ImageVector = when {
    action.id == "toggle_bookmark" && isBookmarked -> Icons.Rounded.Bookmark
    else -> mapCommandIcon(action.iconKey)
}

private fun mapCommandIcon(key: String): ImageVector = when (key) {
    "Search" -> Icons.Rounded.Search
    "AutoStories" -> Icons.Rounded.AutoStories
    "Translate" -> Icons.Rounded.Translate
    "DesktopWindows" -> Icons.Rounded.DesktopWindows
    "Fullscreen" -> Icons.Rounded.Fullscreen
    "PictureInPictureAlt" -> Icons.Rounded.PictureInPictureAlt
    "Share" -> Icons.Rounded.Share
    "Extension" -> Icons.Rounded.Extension
    "EditNote" -> Icons.Rounded.EditNote
    "QrCode2" -> Icons.Rounded.QrCode2
    "Apps" -> Icons.Rounded.Apps
    "AddToHomeScreen" -> Icons.Rounded.AddToHomeScreen
    "Code" -> Icons.Rounded.Code
    "BookmarkBorder" -> Icons.Rounded.BookmarkBorder
    "Bookmark" -> Icons.Rounded.Bookmark
    "Bookmarks" -> Icons.Rounded.Bookmarks
    "MenuBook" -> Icons.Rounded.MenuBook
    "History" -> Icons.Rounded.History
    "Download" -> Icons.Rounded.Download
    "VisibilityOff" -> Icons.Rounded.VisibilityOff
    "Shield" -> Icons.Rounded.Shield
    "Key" -> Icons.Rounded.Key
    "Settings" -> Icons.Rounded.Settings
    "Palette" -> Icons.Rounded.Palette
    "Wallpaper" -> Icons.Rounded.Wallpaper
    "BlurOn" -> Icons.Rounded.BlurOn
    "DarkMode" -> Icons.Rounded.DarkMode
    "Add" -> Icons.Rounded.Add
    "ContentCopy" -> Icons.Rounded.ContentCopy
    "Splitscreen" -> Icons.Rounded.Splitscreen
    "ViewSidebar" -> Icons.Rounded.ViewSidebar
    "GridView" -> Icons.Rounded.GridView
    "Bedtime" -> Icons.Rounded.Bedtime
    "Link" -> Icons.Rounded.Link
    else -> Icons.Rounded.Bolt
}
