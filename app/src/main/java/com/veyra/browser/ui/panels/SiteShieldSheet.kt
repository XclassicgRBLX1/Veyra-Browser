package com.veyra.browser.ui.panels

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.veyra.browser.data.local.SitePermissionEntity
import com.veyra.browser.data.model.PermissionPolicy
import com.veyra.browser.engine.UrlAndSearchUtils
import com.veyra.browser.ui.theme.LiquidGlassBox
import com.veyra.browser.ui.theme.LocalVeyraPalette

@Composable
fun SiteShieldSheet(
    url: String,
    blockedCountOnTab: Int,
    permission: SitePermissionEntity,
    onUpdatePermission: (SitePermissionEntity) -> Unit,
    onResetSite: () -> Unit,
    onClose: () -> Unit
) {
    val palette = LocalVeyraPalette.current
    val host = UrlAndSearchUtils.extractHost(url).ifBlank { permission.origin }
    val isHttps = UrlAndSearchUtils.isSecureUrl(url)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.backgroundBase.copy(alpha = 0.94f))
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onClose) {
                        Icon(Icons.Rounded.ArrowBack, contentDescription = "Back", tint = palette.textPrimary)
                    }
                    Text(
                        text = "Site Controls & Shield",
                        style = MaterialTheme.typography.titleLarge,
                        color = palette.textPrimary
                    )
                }
            }

            item {
                LiquidGlassBox(modifier = Modifier.fillMaxWidth(), cornerRadius = 22.dp, elevated = true) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background((if (isHttps) palette.success else palette.warning).copy(alpha = 0.18f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isHttps) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                                contentDescription = null,
                                tint = if (isHttps) palette.success else palette.warning
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(host, style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                            Text(
                                text = if (isHttps) "Encrypted HTTPS Connection" else "Unencrypted Connection",
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (isHttps) palette.success else palette.warning
                            )
                            Text(
                                text = "$blockedCountOnTab ads & trackers blocked on this tab",
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.textSecondary
                            )
                        }
                    }
                }
            }

            item {
                LiquidGlassBox(modifier = Modifier.fillMaxWidth(), cornerRadius = 22.dp) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Shield, contentDescription = null, tint = palette.accentPrimary)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Site Protections", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                        }
                        ToggleRow("VEYRA Ad & Tracker Shield", permission.adShieldEnabled) {
                            onUpdatePermission(permission.copy(adShieldEnabled = it))
                        }
                        ToggleRow("Allow JavaScript", permission.javascriptEnabled) {
                            onUpdatePermission(permission.copy(javascriptEnabled = it))
                        }
                        ToggleRow("Allow Cookies", permission.cookiesEnabled) {
                            onUpdatePermission(permission.copy(cookiesEnabled = it))
                        }
                        ToggleRow("Allow Pop-ups", permission.popupsAllowed) {
                            onUpdatePermission(permission.copy(popupsAllowed = it))
                        }
                    }
                }
            }

            item {
                LiquidGlassBox(modifier = Modifier.fillMaxWidth(), cornerRadius = 22.dp) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("Hardware & API Permissions", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                        PolicySelector("Location", permission.locationPolicy) {
                            onUpdatePermission(permission.copy(locationPolicy = it))
                        }
                        PolicySelector("Camera", permission.cameraPolicy) {
                            onUpdatePermission(permission.copy(cameraPolicy = it))
                        }
                        PolicySelector("Microphone", permission.micPolicy) {
                            onUpdatePermission(permission.copy(micPolicy = it))
                        }
                        PolicySelector("Notifications", permission.notificationsPolicy) {
                            onUpdatePermission(permission.copy(notificationsPolicy = it))
                        }
                    }
                }
            }

            item {
                LiquidGlassBox(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 18.dp,
                    onClick = onResetSite
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 14.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Reset Permissions for This Site",
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.danger
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    val palette = LocalVeyraPalette.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge, color = palette.textPrimary)
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun PolicySelector(
    label: String,
    current: PermissionPolicy,
    onSelect: (PermissionPolicy) -> Unit
) {
    val palette = LocalVeyraPalette.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge, color = palette.textPrimary)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            PermissionPolicy.entries.forEach { policy ->
                val selected = policy == current
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(
                            if (selected) palette.accentPrimary.copy(alpha = 0.28f)
                            else palette.glassSurface
                        )
                        .clickable { onSelect(policy) }
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = policy.name.lowercase().replaceFirstChar { it.uppercase() },
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                        ),
                        color = if (selected) palette.textPrimary else palette.textMuted
                    )
                }
            }
        }
    }
}
