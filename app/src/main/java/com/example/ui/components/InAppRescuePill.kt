package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.PowerSettingsNew
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.core.apps.InstalledAppInfo
import com.example.core.bridge.SystemGestureAction
import com.example.core.bridge.SystemHookSettings
import com.example.core.bridge.VectorServiceStatus
import kotlin.math.roundToInt

@Composable
fun InAppRescuePillOverlay(
    hookSettings: SystemHookSettings,
    vectorStatus: VectorServiceStatus,
    installedApps: List<InstalledAppInfo>,
    hasOverlayPermission: Boolean,
    loadAppIcon: suspend (String, String) -> ImageBitmap?,
    onToggleHook: () -> Unit,
    onSwapToApp: (InstalledAppInfo) -> Unit,
    onOpenRecents: () -> Unit,
    onGoHome: () -> Unit,
    onOpenGestureLab: () -> Unit,
    onEnableSystemOverlay: () -> Unit,
    onTestAction: (SystemGestureAction) -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }
    var containerWidthPx by remember { mutableFloatStateOf(0f) }
    var containerHeightPx by remember { mutableFloatStateOf(0f) }
    var offsetX by remember { mutableFloatStateOf(-1f) }
    var offsetY by remember { mutableFloatStateOf(-1f) }
    val density = LocalDensity.current

    Box(
        modifier = modifier
            .fillMaxSize()
            .onSizeChanged { size ->
                containerWidthPx = size.width.toFloat()
                containerHeightPx = size.height.toFloat()
                if (offsetX < 0f && size.width > 0) {
                    val pillW = with(density) { 108.dp.toPx() }
                    offsetX = (size.width - pillW - with(density) { 14.dp.toPx() }).coerceAtLeast(0f)
                    offsetY = (size.height * 0.62f).coerceAtLeast(with(density) { 64.dp.toPx() })
                }
            }
    ) {
        if (containerWidthPx > 0f) {
            val safeX = if (expanded) {
                val panelW = with(density) { 296.dp.toPx() }
                offsetX.coerceIn(
                    with(density) { 12.dp.toPx() },
                    (containerWidthPx - panelW - with(density) { 12.dp.toPx() }).coerceAtLeast(12f)
                )
            } else {
                val pillW = with(density) { 108.dp.toPx() }
                offsetX.coerceIn(
                    with(density) { 8.dp.toPx() },
                    (containerWidthPx - pillW - with(density) { 8.dp.toPx() }).coerceAtLeast(8f)
                )
            }
            val safeY = if (expanded) {
                val panelH = with(density) { 320.dp.toPx() }
                offsetY.coerceIn(
                    with(density) { 48.dp.toPx() },
                    (containerHeightPx - panelH - with(density) { 24.dp.toPx() }).coerceAtLeast(48f)
                )
            } else {
                val pillH = with(density) { 44.dp.toPx() }
                offsetY.coerceIn(
                    with(density) { 48.dp.toPx() },
                    (containerHeightPx - pillH - with(density) { 24.dp.toPx() }).coerceAtLeast(48f)
                )
            }

            Box(
                modifier = Modifier
                    .offset { IntOffset(safeX.roundToInt(), safeY.roundToInt()) }
                    .pointerInput(Unit) {
                        detectDragGestures { change, dragAmount ->
                            change.consume()
                            offsetX += dragAmount.x
                            offsetY += dragAmount.y
                        }
                    }
            ) {
                AnimatedVisibility(
                    visible = !expanded,
                    enter = fadeIn() + scaleIn(),
                    exit = fadeOut() + scaleOut()
                ) {
                    Surface(
                        shape = CircleShape,
                        color = Color(0xEB0E1525),
                        shadowElevation = 10.dp,
                        modifier = Modifier
                            .border(
                                width = 1.dp,
                                color = if (hookSettings.hookEnabled) Color(0xFF00E5FF) else Color(0xFFF59E0B),
                                shape = CircleShape
                            )
                            .clip(CircleShape)
                            .clickable { expanded = true }
                            .testTag("in_app_rescue_pill")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(9.dp)
                                    .clip(CircleShape)
                                    .background(
                                        when {
                                            hookSettings.hookEnabled && vectorStatus.systemServerHookActive -> Color(0xFF4ADE80)
                                            hookSettings.hookEnabled -> Color(0xFF00E5FF)
                                            else -> Color(0xFFF59E0B)
                                        }
                                    )
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (hookSettings.hookEnabled) "Rescue ON" else "Hook OFF",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    }
                }

                AnimatedVisibility(
                    visible = expanded,
                    enter = fadeIn() + scaleIn(),
                    exit = fadeOut() + scaleOut()
                ) {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = Color(0xF50E1525),
                        shadowElevation = 16.dp,
                        modifier = Modifier
                            .widthIn(min = 276.dp, max = 300.dp)
                            .border(1.dp, Color(0xFF334155), RoundedCornerShape(22.dp))
                            .testTag("in_app_rescue_menu")
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(14.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Outlined.Shield,
                                        contentDescription = null,
                                        tint = if (hookSettings.hookEnabled) Color(0xFF00E5FF) else Color(0xFFF59E0B),
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Column {
                                        Text(
                                            text = "CuM Rescue Dock",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White
                                        )
                                        Text(
                                            text = if (vectorStatus.systemServerHookActive) "Vector Active" else "App Fallback Pill",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color(0xFF94A3B8)
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = { expanded = false },
                                    modifier = Modifier.size(32.dp).testTag("in_app_rescue_close")
                                ) {
                                    Icon(Icons.Outlined.Close, contentDescription = "Close", tint = Color.White)
                                }
                            }

                            Button(
                                onClick = onToggleHook,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (hookSettings.hookEnabled) Color(0xFFBE123C) else Color(0xFF0E7490)
                                ),
                                modifier = Modifier.fillMaxWidth().testTag("rescue_toggle_hook_button")
                            ) {
                                Icon(Icons.Outlined.PowerSettingsNew, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (hookSettings.hookEnabled) "Disable System Hook" else "Enable System Hook",
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                OutlinedButton(
                                    onClick = { onTestAction(SystemGestureAction.SYSTEM_BACK) },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Back", style = MaterialTheme.typography.labelSmall)
                                }
                                OutlinedButton(
                                    onClick = {
                                        expanded = false
                                        onGoHome()
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Outlined.Home, contentDescription = null, modifier = Modifier.size(14.dp))
                                    Spacer(modifier = Modifier.width(3.dp))
                                    Text("Home", style = MaterialTheme.typography.labelSmall)
                                }
                                OutlinedButton(
                                    onClick = {
                                        expanded = false
                                        onOpenRecents()
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Outlined.SwapHoriz, contentDescription = null, modifier = Modifier.size(14.dp))
                                    Spacer(modifier = Modifier.width(3.dp))
                                    Text("Swap", style = MaterialTheme.typography.labelSmall)
                                }
                            }

                            if (installedApps.isNotEmpty()) {
                                Text(
                                    text = "Quick Swap App",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFF94A3B8)
                                )
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState())
                                ) {
                                    installedApps.take(6).forEach { app ->
                                        AppShortcutTile(
                                            label = app.label,
                                            packageName = app.packageName,
                                            activityName = app.activityName,
                                            iconSize = 32.dp,
                                            loadIcon = loadAppIcon,
                                            onClick = {
                                                expanded = false
                                                onSwapToApp(app)
                                            },
                                            modifier = Modifier
                                                .width(56.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(Color(0xFF162033))
                                        )
                                    }
                                }
                            }

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        expanded = false
                                        onEnableSystemOverlay()
                                    },
                                    modifier = Modifier.weight(1f).testTag("rescue_enable_overlay_button")
                                ) {
                                    Icon(Icons.Outlined.Layers, contentDescription = null, modifier = Modifier.size(14.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = if (hasOverlayPermission) "Float All Apps" else "Allow Float",
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                                OutlinedButton(
                                    onClick = {
                                        expanded = false
                                        onOpenGestureLab()
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Outlined.Tune, contentDescription = null, modifier = Modifier.size(14.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Lab", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
