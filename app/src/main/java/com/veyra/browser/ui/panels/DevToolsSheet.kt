package com.veyra.browser.ui.panels

import android.webkit.CookieManager
import android.webkit.WebView
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.veyra.browser.data.model.DevToolsConsoleEntry
import com.veyra.browser.data.model.DevToolsDomSummary
import com.veyra.browser.data.model.DevToolsNetworkEntry
import com.veyra.browser.engine.DevToolsBridge
import com.veyra.browser.ui.theme.LiquidGlassBox
import com.veyra.browser.ui.theme.LocalVeyraPalette

private enum class DevToolsTab(val label: String) {
    CONSOLE("Console"),
    ELEMENTS("DOM"),
    NETWORK("Network"),
    STORAGE("Storage")
}

@Composable
fun DevToolsSheet(
    activeUrl: String,
    webView: WebView?,
    consoleLogs: List<DevToolsConsoleEntry>,
    networkLogs: List<DevToolsNetworkEntry>,
    onEvaluateJs: (String, (String) -> Unit) -> Unit,
    onClearConsole: () -> Unit,
    onClearNetwork: () -> Unit,
    onClose: () -> Unit
) {
    val palette = LocalVeyraPalette.current
    var selectedTab by remember { mutableStateOf(DevToolsTab.CONSOLE) }
    var replInput by remember { mutableStateOf("document.title") }
    var domSummary by remember { mutableStateOf<DevToolsDomSummary?>(null) }
    var storageDump by remember { mutableStateOf("") }

    fun refreshDomAndStorage() {
        webView?.evaluateJavascript(DevToolsBridge.INSPECT_DOM_JS) { raw ->
            domSummary = DevToolsBridge.parseDomSummary(raw)
        }
        webView?.evaluateJavascript(DevToolsBridge.INSPECT_STORAGE_JS) { raw ->
            storageDump = DevToolsBridge.unquoteJsString(raw)
        }
    }

    LaunchedEffect(selectedTab, activeUrl) {
        if (selectedTab == DevToolsTab.ELEMENTS || selectedTab == DevToolsTab.STORAGE) {
            refreshDomAndStorage()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.backgroundBase.copy(alpha = 0.96f))
    ) {
        Column(modifier = Modifier.fillMaxSize().padding(top = 18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onClose) {
                        Icon(Icons.Rounded.ArrowBack, contentDescription = "Back", tint = palette.textPrimary)
                    }
                    Column {
                        Text("VEYRA DevTools", style = MaterialTheme.typography.titleLarge, color = palette.textPrimary)
                        Text(
                            text = activeUrl.ifBlank { "Start Page" },
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                IconButton(onClick = {
                    when (selectedTab) {
                        DevToolsTab.CONSOLE -> onClearConsole()
                        DevToolsTab.NETWORK -> onClearNetwork()
                        else -> refreshDomAndStorage()
                    }
                }) {
                    Icon(
                        imageVector = if (selectedTab == DevToolsTab.CONSOLE || selectedTab == DevToolsTab.NETWORK)
                            Icons.Rounded.Delete else Icons.Rounded.Refresh,
                        contentDescription = "Action",
                        tint = palette.textSecondary
                    )
                }
            }

            // Tab Strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DevToolsTab.entries.forEach { tab ->
                    val active = tab == selectedTab
                    LiquidGlassBox(
                        modifier = Modifier.weight(1f),
                        cornerRadius = 16.dp,
                        elevated = active,
                        accentGlow = active,
                        onClick = { selectedTab = tab }
                    ) {
                        Box(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = tab.label,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = if (active) palette.textPrimary else palette.textSecondary
                            )
                        }
                    }
                }
            }

            when (selectedTab) {
                DevToolsTab.CONSOLE -> {
                    Column(modifier = Modifier.weight(1f).padding(horizontal = 14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = replInput,
                                onValueChange = { replInput = it },
                                label = { Text("Run JavaScript on page") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            LiquidGlassBox(
                                cornerRadius = 16.dp,
                                accentGlow = true,
                                onClick = {
                                    if (replInput.isNotBlank()) {
                                        onEvaluateJs(replInput) {}
                                    }
                                }
                            ) {
                                Icon(
                                    Icons.Rounded.PlayArrow,
                                    contentDescription = "Execute",
                                    tint = palette.textPrimary,
                                    modifier = Modifier.padding(14.dp)
                                )
                            }
                        }

                        LazyColumn(
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            items(consoleLogs, key = { it.id }) { entry ->
                                val tint = when (entry.level) {
                                    "ERROR" -> palette.danger
                                    "WARNING" -> palette.warning
                                    else -> palette.accentSecondary
                                }
                                LiquidGlassBox(modifier = Modifier.fillMaxWidth(), cornerRadius = 12.dp) {
                                    Column(modifier = Modifier.padding(10.dp)) {
                                        Text(
                                            text = "[${entry.level}] ${entry.source}:${entry.line}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = tint
                                        )
                                        Text(
                                            text = entry.message,
                                            fontFamily = FontFamily.Monospace,
                                            fontSize = 12.sp,
                                            color = palette.textPrimary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                DevToolsTab.ELEMENTS -> {
                    val dom = domSummary
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(16.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (dom == null) {
                            Text("Open a webpage to inspect its live DOM.", color = palette.textMuted)
                        } else {
                            LiquidGlassBox(modifier = Modifier.fillMaxWidth(), cornerRadius = 18.dp) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text("Title: ${dom.title}", color = palette.textPrimary, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        text = "Nodes: ${dom.nodeCount} · Scripts: ${dom.scriptCount} · Styles: ${dom.styleCount} · Images: ${dom.imageCount} · Links: ${dom.linkCount}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = palette.accentSecondary
                                    )
                                }
                            }
                            LiquidGlassBox(modifier = Modifier.fillMaxWidth(), cornerRadius = 18.dp) {
                                Text(
                                    text = dom.htmlPreview,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 11.sp,
                                    color = palette.textSecondary,
                                    modifier = Modifier
                                        .padding(12.dp)
                                        .horizontalScroll(rememberScrollState())
                                )
                            }
                        }
                    }
                }

                DevToolsTab.NETWORK -> {
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(networkLogs, key = { it.id }) { req ->
                            LiquidGlassBox(modifier = Modifier.fillMaxWidth(), cornerRadius = 14.dp) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(
                                                (if (req.blocked) palette.danger else palette.success).copy(alpha = 0.2f)
                                            )
                                            .padding(horizontal = 8.dp, vertical = 3.dp)
                                    ) {
                                        Text(
                                            text = if (req.blocked) "BLOCKED" else req.method,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (req.blocked) palette.danger else palette.success
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = req.url,
                                            fontFamily = FontFamily.Monospace,
                                            fontSize = 11.5.sp,
                                            color = palette.textPrimary,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = req.resourceType,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = palette.textMuted
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                DevToolsTab.STORAGE -> {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(16.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        val nativeCookies = remember(activeUrl) {
                            if (activeUrl.startsWith("http")) CookieManager.getInstance().getCookie(activeUrl) ?: "None"
                            else "None"
                        }
                        LiquidGlassBox(modifier = Modifier.fillMaxWidth(), cornerRadius = 18.dp) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Text("HTTP Cookies (CookieManager)", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(nativeCookies, fontFamily = FontFamily.Monospace, fontSize = 11.5.sp, color = palette.textSecondary)
                            }
                        }
                        LiquidGlassBox(modifier = Modifier.fillMaxWidth(), cornerRadius = 18.dp) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Text("DOM Storage & Script Cookies", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(storageDump.ifBlank { "No storage data available." }, fontFamily = FontFamily.Monospace, fontSize = 11.5.sp, color = palette.textSecondary)
                            }
                        }
                    }
                }
            }
        }
    }
}
