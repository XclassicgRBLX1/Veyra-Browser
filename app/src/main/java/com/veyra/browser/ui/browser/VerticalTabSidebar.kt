package com.veyra.browser.ui.browser

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Splitscreen
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.veyra.browser.rust.BrowserTab
import com.veyra.browser.rust.TabGroup
import com.veyra.browser.rust.VeyraNative
import com.veyra.browser.rust.Workspace
import com.veyra.browser.ui.theme.AdaptivePrimaryButton
import com.veyra.browser.ui.theme.LiquidGlassBox
import com.veyra.browser.ui.theme.LiquidGlassRole
import com.veyra.browser.ui.theme.LocalVeyraPalette
import com.veyra.browser.ui.theme.SiteFavicon

private val GROUP_PALETTE_COLORS = listOf(
    0xFF4F46E5L, 0xFFEF4444L, 0xFFF59E0BL, 0xFFEAB308L, 0xFF22C55EL,
    0xFF06B6D4L, 0xFF3B82F6L, 0xFFA855F7L, 0xFFEC4899L
)

private val GROUP_CATEGORIES = listOf("School", "Gaming", "Work", "Entertainment", "Custom")

@Composable
fun VerticalTabSidebar(
    workspaces: List<Workspace>,
    activeWorkspaceId: String,
    tabGroups: List<TabGroup>,
    tabs: List<BrowserTab>,
    activeTabId: String,
    favicons: Map<String, android.graphics.Bitmap> = emptyMap(),
    onSwitchWorkspace: (String) -> Unit,
    onCreateWorkspace: (name: String, icon: String, color: Long) -> Unit,
    onSelectTab: (String) -> Unit,
    onCloseTab: (String) -> Unit,
    onNewTab: (groupId: String?) -> Unit,
    onReorderTab: (fromId: String, toId: String) -> Unit,
    onTogglePinTab: (String) -> Unit,
    onSleepTab: (String) -> Unit,
    onOpenInSplit: (String) -> Unit,
    onAssignTabToGroup: (tabId: String, groupId: String?) -> Unit,
    onCreateGroup: (name: String, category: String, color: Long) -> Unit,
    onToggleGroupCollapsed: (String) -> Unit,
    onSetGroupColor: (String, Long) -> Unit,
    onDeleteGroup: (String) -> Unit,
    onOpenTabGrid: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalVeyraPalette.current
    var showNewGroupDialog by remember { mutableStateOf(false) }
    var showNewWorkspaceDialog by remember { mutableStateOf(false) }
    var colorPickerGroup by remember { mutableStateOf<TabGroup?>(null) }

    val wsTabs = remember(tabs, activeWorkspaceId) {
        tabs.filter { it.workspaceId == activeWorkspaceId }.ifEmpty { tabs }
    }
    val pinnedTabs = remember(wsTabs) { wsTabs.filter { it.isPinned } }
    val unpinnedTabs = remember(wsTabs) { wsTabs.filterNot { it.isPinned } }
    val wsGroups = remember(tabGroups, activeWorkspaceId) {
        tabGroups.filter { it.workspaceId == activeWorkspaceId }
    }
    val ungroupedTabs = remember(unpinnedTabs, wsGroups) {
        val groupIds = wsGroups.map { it.id }.toSet()
        unpinnedTabs.filter { it.groupId == null || it.groupId !in groupIds }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.45f))
            .clickable { onDismiss() }
    ) {
        LiquidGlassBox(
            modifier = Modifier
                .fillMaxHeight()
                .width(305.dp)
                .clickable(enabled = false) {},
            role = LiquidGlassRole.DOCK,
            cornerRadius = 0.dp,
            elevated = true
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = 14.dp, bottom = 14.dp)
            ) {
                // Header: Collapse + Grid Switcher
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "VEYRA Tabs",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = palette.textPrimary
                    )
                    Row {
                        IconButton(onClick = { showNewGroupDialog = true }, modifier = Modifier.size(34.dp)) {
                            Icon(Icons.Rounded.CreateNewFolder, contentDescription = "New Group", tint = palette.textSecondary, modifier = Modifier.size(19.dp))
                        }
                        IconButton(onClick = onOpenTabGrid, modifier = Modifier.size(34.dp)) {
                            Icon(Icons.Rounded.GridView, contentDescription = "Tab Switcher", tint = palette.textSecondary, modifier = Modifier.size(19.dp))
                        }
                        IconButton(onClick = onDismiss, modifier = Modifier.size(34.dp)) {
                            Icon(Icons.Rounded.Close, contentDescription = "Close Sidebar", tint = palette.textPrimary, modifier = Modifier.size(19.dp))
                        }
                    }
                }

                // Workspace Switcher Row
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(workspaces, key = { it.id }) { ws ->
                        val active = ws.id == activeWorkspaceId
                        val wsColor = Color(ws.colorArgb)
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (active) wsColor.copy(alpha = 0.25f) else Color.Black.copy(alpha = 0.28f))
                                .border(
                                    1.dp,
                                    if (active) wsColor else palette.hairline,
                                    RoundedCornerShape(14.dp)
                                )
                                .clickable { onSwitchWorkspace(ws.id) }
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(wsColor))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = ws.name,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = palette.textPrimary
                            )
                        }
                    }
                    item {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color.Black.copy(alpha = 0.25f))
                                .border(1.dp, palette.hairline, RoundedCornerShape(14.dp))
                                .clickable { showNewWorkspaceDialog = true }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = "Add workspace", tint = palette.accentPrimary, modifier = Modifier.size(15.dp))
                        }
                    }
                }

                // Pinned Tabs Row (like Image 1 top favorite icon strip)
                if (pinnedTabs.isNotEmpty()) {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(pinnedTabs, key = { "pin_${it.id}" }) { pTab ->
                            val isActive = pTab.id == activeTabId
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (isActive) palette.accentPrimary else Color.Black.copy(alpha = 0.34f))
                                    .border(1.dp, if (isActive) Color.White.copy(alpha = 0.4f) else palette.hairline, RoundedCornerShape(12.dp))
                                    .clickable { onSelectTab(pTab.id) },
                                contentAlignment = Alignment.Center
                            ) {
                                SiteFavicon(
                                    url = pTab.url,
                                    title = pTab.title,
                                    faviconUrl = pTab.faviconUrl,
                                    cachedBitmap = favicons[VeyraNative.extractHost(pTab.url)],
                                    isPrivate = pTab.isPrivate,
                                    isStartPage = pTab.isStartPage,
                                    size = 24.dp,
                                    cornerRadius = 7.dp
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(color = palette.hairline, thickness = 0.5.dp, modifier = Modifier.padding(vertical = 4.dp))

                // Scrollable Vertical Tab Groups + Ungrouped Draggable Tabs
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    wsGroups.forEach { group ->
                        val groupTabs = unpinnedTabs.filter { it.groupId == group.id }
                        item(key = "grp_hdr_${group.id}") {
                            val grpColor = Color(group.colorArgb)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(grpColor.copy(alpha = 0.14f))
                                    .border(1.dp, grpColor.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                                    .clickable { onToggleGroupCollapsed(group.id) }
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(4.dp)
                                        .height(18.dp)
                                        .clip(CircleShape)
                                        .background(grpColor)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Icon(
                                    imageVector = if (group.collapsed) Icons.Rounded.ChevronRight else Icons.Rounded.ExpandMore,
                                    contentDescription = null,
                                    tint = palette.textPrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "${group.name} (${groupTabs.size})",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = palette.textPrimary,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Box(
                                    modifier = Modifier
                                        .size(16.dp)
                                        .clip(RoundedCornerShape(5.dp))
                                        .background(grpColor)
                                        .clickable { colorPickerGroup = group }
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Icon(
                                    Icons.Rounded.Add,
                                    contentDescription = "New tab in group",
                                    tint = palette.textSecondary,
                                    modifier = Modifier.size(18.dp).clickable { onNewTab(group.id) }
                                )
                            }
                        }

                        if (!group.collapsed) {
                            items(groupTabs, key = { "gt_${it.id}" }) { tab ->
                                SidebarTabRow(
                                    tab = tab,
                                    isActive = tab.id == activeTabId,
                                    cachedBitmap = favicons[VeyraNative.extractHost(tab.url)],
                                    allTabs = unpinnedTabs,
                                    groups = wsGroups,
                                    indent = true,
                                    onSelect = { onSelectTab(tab.id) },
                                    onClose = { onCloseTab(tab.id) },
                                    onReorder = onReorderTab,
                                    onPin = { onTogglePinTab(tab.id) },
                                    onSleep = { onSleepTab(tab.id) },
                                    onSplit = { onOpenInSplit(tab.id) },
                                    onAssignGroup = { gid -> onAssignTabToGroup(tab.id, gid) }
                                )
                            }
                        }
                    }

                    if (ungroupedTabs.isNotEmpty()) {
                        item(key = "ungrouped_hdr") {
                            Text(
                                text = "Open Tabs (${ungroupedTabs.size})",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textMuted,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
                            )
                        }
                    }

                    items(ungroupedTabs, key = { "ut_${it.id}" }) { tab ->
                        SidebarTabRow(
                            tab = tab,
                            isActive = tab.id == activeTabId,
                            cachedBitmap = favicons[VeyraNative.extractHost(tab.url)],
                            allTabs = unpinnedTabs,
                            groups = wsGroups,
                            indent = false,
                            onSelect = { onSelectTab(tab.id) },
                            onClose = { onCloseTab(tab.id) },
                            onReorder = onReorderTab,
                            onPin = { onTogglePinTab(tab.id) },
                            onSleep = { onSleepTab(tab.id) },
                            onSplit = { onOpenInSplit(tab.id) },
                            onAssignGroup = { gid -> onAssignTabToGroup(tab.id, gid) }
                        )
                    }
                }

                // Bottom "+ New Tab" CTA (like Image 1)
                AdaptivePrimaryButton(
                    label = "New Tab",
                    icon = Icons.Rounded.Add,
                    onClick = { onNewTab(null) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    cornerRadius = 16.dp
                )
            }
        }
    }

    // Color picker bar for Tab Group (inspired by Image 2)
    colorPickerGroup?.let { grp ->
        AlertDialog(
            onDismissRequest = { colorPickerGroup = null },
            title = { Text("Customize \"${grp.name}\"") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(GROUP_PALETTE_COLORS) { col ->
                            val selected = col == grp.colorArgb
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(Color(col))
                                    .border(
                                        width = if (selected) 2.5.dp else 0.dp,
                                        color = Color.White,
                                        shape = RoundedCornerShape(9.dp)
                                    )
                                    .clickable {
                                        onSetGroupColor(grp.id, col)
                                        colorPickerGroup = null
                                    }
                            )
                        }
                    }
                    TextButton(onClick = {
                        onDeleteGroup(grp.id)
                        colorPickerGroup = null
                    }) {
                        Text("Delete Group", color = palette.danger)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { colorPickerGroup = null }) { Text("Done") }
            }
        )
    }

    if (showNewGroupDialog) {
        var name by remember { mutableStateOf("") }
        var category by remember { mutableStateOf("School") }
        var pickedColor by remember { mutableStateOf(GROUP_PALETTE_COLORS[0]) }
        AlertDialog(
            onDismissRequest = { showNewGroupDialog = false },
            title = { Text("New Tab Group") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Group name") },
                        singleLine = true
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(GROUP_CATEGORIES) { cat ->
                            val sel = cat == category
                            Text(
                                text = cat,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (sel) palette.onAccent else palette.textPrimary,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (sel) palette.accentPrimary else Color.Black.copy(alpha = 0.28f))
                                    .clickable {
                                        category = cat
                                        if (name.isBlank()) name = cat
                                    }
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(GROUP_PALETTE_COLORS) { col ->
                            Box(
                                modifier = Modifier
                                    .size(26.dp)
                                    .clip(RoundedCornerShape(7.dp))
                                    .background(Color(col))
                                    .border(if (col == pickedColor) 2.dp else 0.dp, Color.White, RoundedCornerShape(7.dp))
                                    .clickable { pickedColor = col }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val finalName = name.ifBlank { category }
                    onCreateGroup(finalName, category, pickedColor)
                    showNewGroupDialog = false
                }) { Text("Create") }
            },
            dismissButton = {
                TextButton(onClick = { showNewGroupDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showNewWorkspaceDialog) {
        var wsName by remember { mutableStateOf("") }
        var pickedColor by remember { mutableStateOf(GROUP_PALETTE_COLORS[4]) }
        AlertDialog(
            onDismissRequest = { showNewWorkspaceDialog = false },
            title = { Text("New Workspace") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value = wsName, onValueChange = { wsName = it }, label = { Text("Workspace name") }, singleLine = true)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(GROUP_PALETTE_COLORS) { col ->
                            Box(
                                modifier = Modifier
                                    .size(26.dp)
                                    .clip(RoundedCornerShape(7.dp))
                                    .background(Color(col))
                                    .border(if (col == pickedColor) 2.dp else 0.dp, Color.White, RoundedCornerShape(7.dp))
                                    .clickable { pickedColor = col }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (wsName.isNotBlank()) {
                        onCreateWorkspace(wsName.trim(), "Folder", pickedColor)
                        showNewWorkspaceDialog = false
                    }
                }) { Text("Create") }
            },
            dismissButton = {
                TextButton(onClick = { showNewWorkspaceDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun SidebarTabRow(
    tab: BrowserTab,
    isActive: Boolean,
    cachedBitmap: android.graphics.Bitmap?,
    allTabs: List<BrowserTab>,
    groups: List<TabGroup>,
    indent: Boolean,
    onSelect: () -> Unit,
    onClose: () -> Unit,
    onReorder: (String, String) -> Unit,
    onPin: () -> Unit,
    onSleep: () -> Unit,
    onSplit: () -> Unit,
    onAssignGroup: (String?) -> Unit
) {
    val palette = LocalVeyraPalette.current
    var menuOpen by remember { mutableStateOf(false) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }

    val rowBg = if (isActive) palette.accentPrimary else Color.Black.copy(alpha = 0.22f)
    val rowFg = if (isActive) palette.onAccent else palette.textPrimary

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = if (indent) 12.dp else 0.dp)
            .graphicsLayer { translationY = dragOffsetY }
            .pointerInput(tab.id, allTabs.size) {
                detectDragGesturesAfterLongPress(
                    onDragStart = { dragOffsetY = 0f },
                    onDragEnd = { dragOffsetY = 0f },
                    onDragCancel = { dragOffsetY = 0f },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        dragOffsetY += dragAmount.y
                        val idx = allTabs.indexOfFirst { it.id == tab.id }
                        if (dragOffsetY > 56f && idx in 0 until allTabs.lastIndex) {
                            onReorder(tab.id, allTabs[idx + 1].id)
                            dragOffsetY = 0f
                        } else if (dragOffsetY < -56f && idx > 0) {
                            onReorder(tab.id, allTabs[idx - 1].id)
                            dragOffsetY = 0f
                        }
                    }
                )
            }
            .clip(RoundedCornerShape(12.dp))
            .background(rowBg)
            .border(1.dp, if (isActive) Color.White.copy(alpha = 0.35f) else palette.hairline, RoundedCornerShape(12.dp))
            .clickable { onSelect() }
            .padding(horizontal = 8.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            Icons.Rounded.DragHandle,
            contentDescription = "Drag to reorder",
            tint = rowFg.copy(alpha = 0.45f),
            modifier = Modifier.size(15.dp)
        )
        Spacer(modifier = Modifier.width(5.dp))
        if (tab.isPrivate) {
            Icon(Icons.Rounded.VisibilityOff, contentDescription = null, tint = rowFg, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
        } else {
            SiteFavicon(
                url = tab.url,
                title = tab.title,
                faviconUrl = tab.faviconUrl,
                cachedBitmap = cachedBitmap,
                isPrivate = tab.isPrivate,
                isStartPage = tab.isStartPage,
                size = 22.dp,
                cornerRadius = 6.dp
            )
            Spacer(modifier = Modifier.width(7.dp))
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = tab.title.ifBlank { "New Tab" },
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium
                ),
                color = rowFg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (tab.isHibernated) {
                Text(
                    text = "Sleeping",
                    style = MaterialTheme.typography.labelSmall,
                    color = rowFg.copy(alpha = 0.7f)
                )
            }
        }

        Box {
            Icon(
                Icons.Rounded.MoreVert,
                contentDescription = "Tab options",
                tint = rowFg.copy(alpha = 0.75f),
                modifier = Modifier.size(17.dp).clickable { menuOpen = true }
            )
            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                DropdownMenuItem(
                    text = { Text(if (tab.isPinned) "Unpin Tab" else "Pin Tab") },
                    leadingIcon = { Icon(Icons.Rounded.PushPin, contentDescription = null) },
                    onClick = { menuOpen = false; onPin() }
                )
                DropdownMenuItem(
                    text = { Text("Open in Split Screen") },
                    leadingIcon = { Icon(Icons.Rounded.Splitscreen, contentDescription = null) },
                    onClick = { menuOpen = false; onSplit() }
                )
                DropdownMenuItem(
                    text = { Text("Sleep Tab (Save RAM)") },
                    leadingIcon = { Icon(Icons.Rounded.Bedtime, contentDescription = null) },
                    onClick = { menuOpen = false; onSleep() }
                )
                groups.forEach { g ->
                    DropdownMenuItem(
                        text = { Text("Move to ${g.name}") },
                        onClick = { menuOpen = false; onAssignGroup(g.id) }
                    )
                }
                if (tab.groupId != null) {
                    DropdownMenuItem(
                        text = { Text("Remove from Group") },
                        onClick = { menuOpen = false; onAssignGroup(null) }
                    )
                }
            }
        }
        Spacer(modifier = Modifier.width(6.dp))
        Icon(
            Icons.Rounded.Close,
            contentDescription = "Close tab",
            tint = rowFg.copy(alpha = 0.85f),
            modifier = Modifier.size(16.dp).clickable { onClose() }
        )
    }
}
