package com.example.ui.lab

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Cancel
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.PowerSettingsNew
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material.icons.outlined.ViewStream
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.bridge.SystemGestureAction
import com.example.core.bridge.SystemHookSettings
import com.example.core.bridge.VectorServiceStatus
import com.example.core.events.CUM_EVENT_CONTRACT_VERSION
import com.example.core.events.CumEventBus
import com.example.core.events.CumEventRecord
import com.example.core.events.CumEventType
import com.example.core.events.GestureLabConfig
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

@Composable
fun GestureLabScreen(
    config: GestureLabConfig,
    systemHookSettings: SystemHookSettings,
    vectorStatus: VectorServiceStatus,
    hasOverlayPermission: Boolean,
    isFloatingOverlayRunning: Boolean,
    lastActionTestOutcome: Pair<Boolean, String>?,
    eventHistory: List<CumEventRecord>,
    isDefaultHome: Boolean,
    eventBus: CumEventBus,
    onUpdateConfig: ((GestureLabConfig) -> GestureLabConfig) -> Unit,
    onUpdateSystemHookSettings: ((SystemHookSettings) -> SystemHookSettings) -> Unit,
    onSetFloatingOverlayEnabled: (Boolean) -> Unit,
    onOpenOverlayPermissionSettings: () -> Unit,
    onToggleHookSafety: () -> Unit,
    onVerifyVector: () -> Unit,
    onRequestScopes: () -> Unit,
    onTestPrivilegedAction: (SystemGestureAction) -> Unit,
    onOpenHomeSettings: () -> Unit,
    onTriggerHome: () -> Unit,
    onTriggerRecents: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    val animatedProgress = remember { Animatable(0f) }
    var rawDrag by remember { mutableFloatStateOf(0f) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().widthIn(max = 640.dp)
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("gesture_lab_back_button")
            ) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
            }
            Spacer(modifier = Modifier.width(6.dp))
            Column {
                Text(
                    text = stringResource(R.string.gesture_lab_title),
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "LibXposed API 102 • Event Contract v$CUM_EVENT_CONTRACT_VERSION",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // 0. Floating Rescue Button & Emergency Kill-Switch
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier.fillMaxWidth().widthIn(max = 640.dp)
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(16.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Floating Rescue & App Swapper",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Icon(
                        imageVector = Icons.Outlined.Layers,
                        contentDescription = null,
                        tint = if (isFloatingOverlayRunning) Color(0xFF4ADE80) else MaterialTheme.colorScheme.primary
                    )
                }

                Text(
                    text = "Keeps a draggable rescue pill on screen so you can swap apps, navigate Back/Home, or instantly disable gesture interception if needed.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                VerificationRow(
                    label = "Display Over Other Apps",
                    detail = if (hasOverlayPermission) "Permission granted" else "Required for floating button outside CuM",
                    ok = hasOverlayPermission
                )
                VerificationRow(
                    label = "System Floating Overlay",
                    detail = if (isFloatingOverlayRunning) "Running on top of all apps" else "Stopped (in-app fallback pill active if enabled)",
                    ok = isFloatingOverlayRunning
                )

                HookSwitchRow(
                    title = "Floating Button Over All Apps",
                    subtitle = "Draggable rescue & app-swapper overlay across system apps",
                    checked = config.floatingOverlayEnabled && isFloatingOverlayRunning,
                    onCheckedChange = onSetFloatingOverlayEnabled,
                    testTag = "floating_overlay_switch"
                )
                HookSwitchRow(
                    title = "In-App Rescue Pill Fallback",
                    subtitle = "Show draggable rescue pill inside CuM when system overlay is off",
                    checked = config.inAppRescuePillEnabled,
                    onCheckedChange = { enabled ->
                        onUpdateConfig { it.copy(inAppRescuePillEnabled = enabled) }
                    },
                    testTag = "in_app_rescue_switch"
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedButton(
                        onClick = {
                            if (hasOverlayPermission) {
                                onSetFloatingOverlayEnabled(!isFloatingOverlayRunning)
                            } else {
                                onOpenOverlayPermissionSettings()
                            }
                        },
                        modifier = Modifier.weight(1f).testTag("overlay_permission_or_toggle_button")
                    ) {
                        Text(
                            if (!hasOverlayPermission) "Allow Overlay"
                            else if (isFloatingOverlayRunning) "Hide Float"
                            else "Show Float"
                        )
                    }
                    Button(
                        onClick = onToggleHookSafety,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (systemHookSettings.hookEnabled) Color(0xFFBE123C) else Color(0xFF0E7490)
                        ),
                        modifier = Modifier.weight(1f).testTag("emergency_hook_toggle_button")
                    ) {
                        Icon(Icons.Outlined.PowerSettingsNew, null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (systemHookSettings.hookEnabled) "Disable Hook" else "Enable Hook")
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // 1. Vector / LSPosed Activation & Real Privileged Hook Probe
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier.fillMaxWidth().widthIn(max = 640.dp)
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(16.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Vector + libxposed API Check",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Icon(
                        imageVector = if (vectorStatus.systemServerHookActive) Icons.Outlined.VerifiedUser else Icons.Outlined.Security,
                        contentDescription = null,
                        tint = if (vectorStatus.systemServerHookActive) Color(0xFF4ADE80) else MaterialTheme.colorScheme.secondary
                    )
                }

                VerificationRow(
                    label = "XposedService Binder",
                    detail = if (vectorStatus.isServiceBound) {
                        "${vectorStatus.frameworkName} ${vectorStatus.frameworkVersion} (API ${vectorStatus.apiVersion})"
                    } else {
                        "Not bound"
                    },
                    ok = vectorStatus.isServiceBound
                )
                VerificationRow(
                    label = "ART Self-Hook Probe",
                    detail = if (vectorStatus.selfHookInjected) "Active in app process" else "Not injected",
                    ok = vectorStatus.selfHookInjected
                )
                VerificationRow(
                    label = "system_server Bridge",
                    detail = if (vectorStatus.systemServerHookActive) "Permission probe responded GRANTED" else "No response from system_server",
                    ok = vectorStatus.systemServerHookActive
                )
                VerificationRow(
                    label = "system_server RemotePreferences",
                    detail = if (vectorStatus.remotePreferencesReady) "Settings loaded; change listener active" else "Not synchronized yet",
                    ok = vectorStatus.remotePreferencesReady
                )
                VerificationRow(
                    label = "PointerEventDispatcher Hook",
                    detail = if (vectorStatus.inputHookActive) "Input stream hooked" else "Inactive",
                    ok = vectorStatus.inputHookActive
                )
                VerificationRow(
                    label = "SystemUI Edge Suppression",
                    detail = vectorStatus.systemUiDetail,
                    ok = vectorStatus.systemUiHookActive
                )

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color.Black.copy(alpha = 0.35f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = vectorStatus.diagnosticSummary,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(10.dp)
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Button(
                        onClick = onVerifyVector,
                        modifier = Modifier.weight(1f).testTag("verify_vector_button")
                    ) {
                        Text("Verify Vector")
                    }
                    OutlinedButton(
                        onClick = onRequestScopes,
                        modifier = Modifier.weight(1f).testTag("request_vector_scopes_button")
                    ) {
                        Text("Request Scopes")
                    }
                }

                Text(
                    text = "Test Privileged System Action (Success / Failure Check)",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedButton(
                        onClick = { onTestPrivilegedAction(SystemGestureAction.SYSTEM_BACK) },
                        modifier = Modifier.weight(1f).testTag("test_privileged_back_button")
                    ) {
                        Text("Test Back")
                    }
                    OutlinedButton(
                        onClick = { onTestPrivilegedAction(SystemGestureAction.SYSTEM_HOME) },
                        modifier = Modifier.weight(1f).testTag("test_privileged_home_button")
                    ) {
                        Text("Test Home")
                    }
                    OutlinedButton(
                        onClick = { onTestPrivilegedAction(SystemGestureAction.SYSTEM_RECENTS) },
                        modifier = Modifier.weight(1f).testTag("test_privileged_recents_button")
                    ) {
                        Text("Test Recents")
                    }
                }

                if (lastActionTestOutcome != null) {
                    val (passed, msg) = lastActionTestOutcome
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (passed) Color(0xFF143623) else Color(0xFF3E1821),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (passed) Color(0xFF4ADE80) else Color(0xFFFF8FA3),
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // 2. System Gesture Interception & Native Gesture Suppression (EdgeX + SystemUI)
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier.fillMaxWidth().widthIn(max = 640.dp)
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(16.dp)
            ) {
                Text(
                    text = "System Gesture Hook & Suppression",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = if (systemHookSettings.hookEnabled) {
                        "ARMED FOR THIS BOOT — synced live via RemotePreferences. Automatically resets to OFF after any reboot or power cycle."
                    } else {
                        "DISARMED ON STARTUP (Stock Navigation Safe) — requires manual activation each boot."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (systemHookSettings.hookEnabled) MaterialTheme.colorScheme.primary else Color(0xFFFBBF24)
                )

                HookSwitchRow(
                    title = "Enable CuM System Gesture Hook (This Boot Only)",
                    subtitle = "Intercept edge & bottom swipes globally; automatically disarms on reboot",
                    checked = systemHookSettings.hookEnabled,
                    onCheckedChange = { enabled ->
                        onUpdateSystemHookSettings { it.copy(hookEnabled = enabled) }
                    },
                    testTag = "hook_enabled_switch"
                )
                HookSwitchRow(
                    title = "Disable Native Edge Back Gesture",
                    subtitle = "Suppress SystemUI EdgeBackGestureHandler so only CuM edges fire",
                    checked = systemHookSettings.disableNativeEdgeBack,
                    onCheckedChange = { enabled ->
                        onUpdateSystemHookSettings { it.copy(disableNativeEdgeBack = enabled) }
                    },
                    testTag = "disable_native_edge_back_switch"
                )
                HookSwitchRow(
                    title = "Disable Native Bottom Nav Theft",
                    subtitle = "Prevent stock pilferPointers() from stealing CuM bottom swipes",
                    checked = systemHookSettings.disableNativeBottomNav,
                    onCheckedChange = { enabled ->
                        onUpdateSystemHookSettings { it.copy(disableNativeBottomNav = enabled) }
                    },
                    testTag = "disable_native_bottom_switch"
                )

                ActionSelectorRow(
                    title = "Left Edge Swipe",
                    selected = systemHookSettings.leftEdgeAction,
                    onSelect = { act -> onUpdateSystemHookSettings { it.copy(leftEdgeAction = act) } }
                )
                ActionSelectorRow(
                    title = "Right Edge Swipe",
                    selected = systemHookSettings.rightEdgeAction,
                    onSelect = { act -> onUpdateSystemHookSettings { it.copy(rightEdgeAction = act) } }
                )
                ActionSelectorRow(
                    title = "Bottom Edge Swipe",
                    selected = systemHookSettings.bottomEdgeAction,
                    onSelect = { act -> onUpdateSystemHookSettings { it.copy(bottomEdgeAction = act) } }
                )

                LabSlider(
                    label = "Edge Trigger Width",
                    valueText = "${systemHookSettings.edgeZoneDp.toInt()} dp",
                    value = systemHookSettings.edgeZoneDp,
                    range = 12f..64f,
                    onChange = { v -> onUpdateSystemHookSettings { it.copy(edgeZoneDp = v) } }
                )
                LabSlider(
                    label = "Bottom Trigger Height",
                    valueText = "${systemHookSettings.bottomZoneDp.toInt()} dp",
                    value = systemHookSettings.bottomZoneDp,
                    range = 12f..64f,
                    onChange = { v -> onUpdateSystemHookSettings { it.copy(bottomZoneDp = v) } }
                )
                LabSlider(
                    label = "Swipe Commit Distance",
                    valueText = "${systemHookSettings.swipeThresholdDp.toInt()} dp",
                    value = systemHookSettings.swipeThresholdDp,
                    range = 20f..110f,
                    onChange = { v -> onUpdateSystemHookSettings { it.copy(swipeThresholdDp = v) } }
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // 3. Interactive In-App Gesture Sandbox Pad
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier.fillMaxWidth().widthIn(max = 640.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "In-App Gesture Sandbox",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Test in-process gesture curves and spring thresholds even without root.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(12.dp))

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(
                            Brush.radialGradient(
                                colors = listOf(
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f),
                                    Color(0xFF0A0F1A)
                                )
                            )
                        )
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(20.dp))
                        .pointerInput(config.commitThreshold, config.transitionSpringStiffness) {
                            detectDragGestures(
                                onDragStart = {
                                    rawDrag = 0f
                                    eventBus.emit(
                                        type = CumEventType.GESTURE_STARTED,
                                        source = "GestureLabPad",
                                        progress = 0f
                                    )
                                },
                                onDragCancel = {
                                    rawDrag = 0f
                                    scope.launch { animatedProgress.animateTo(0f) }
                                    eventBus.emit(
                                        type = CumEventType.GESTURE_CANCELLED,
                                        source = "GestureLabPad",
                                        progress = 0f
                                    )
                                },
                                onDragEnd = {
                                    val p = (abs(rawDrag) / 280f).coerceIn(0f, 1f)
                                    val committed = p >= config.commitThreshold
                                    eventBus.emit(
                                        type = if (committed) CumEventType.GESTURE_FINISHED else CumEventType.GESTURE_CANCELLED,
                                        source = "GestureLabPad",
                                        progress = p,
                                        detail = if (committed) "Threshold met" else "Below threshold"
                                    )
                                    rawDrag = 0f
                                    scope.launch {
                                        animatedProgress.animateTo(
                                            0f,
                                            spring(
                                                stiffness = config.transitionSpringStiffness,
                                                dampingRatio = config.transitionDampingRatio
                                            )
                                        )
                                    }
                                },
                                onDrag = { _, dragAmount ->
                                    rawDrag += dragAmount.getDistance()
                                    val p = (rawDrag / 280f).coerceIn(0f, 1f)
                                    scope.launch { animatedProgress.snapTo(p) }
                                    eventBus.emit(
                                        type = CumEventType.GESTURE_PROGRESS,
                                        source = "GestureLabPad",
                                        progress = p
                                    )
                                }
                            )
                        }
                        .testTag("gesture_sandbox_pad")
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Outlined.TouchApp,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(30.dp)
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Progress: ${(animatedProgress.value * 100).toInt()}%  (Commit >= ${(config.commitThreshold * 100).toInt()}%)",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        LinearProgressIndicator(
                            progress = { animatedProgress.value },
                            modifier = Modifier.width(200.dp).height(6.dp).clip(CircleShape)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedButton(
                        onClick = {
                            eventBus.emit(CumEventType.HOME_REQUESTED, source = "LabTrigger")
                            onTriggerHome()
                        },
                        modifier = Modifier.weight(1f).testTag("trigger_home_event")
                    ) {
                        Icon(Icons.Outlined.Home, null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Emit Home")
                    }
                    Button(
                        onClick = {
                            eventBus.emit(CumEventType.RECENTS_REQUESTED, source = "LabTrigger")
                            onTriggerRecents()
                        },
                        modifier = Modifier.weight(1f).testTag("trigger_recents_event")
                    ) {
                        Icon(Icons.Outlined.ViewStream, null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Open Recents")
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                HookSwitchRow(
                    title = "Workspace Telemetry HUD",
                    subtitle = "Overlay live page scroll & event state on Home",
                    checked = config.showTelemetryHud,
                    onCheckedChange = { enabled ->
                        onUpdateConfig { it.copy(showTelemetryHud = enabled) }
                    },
                    testTag = "telemetry_hud_switch"
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // 4. Default Home Launcher Role
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier.fillMaxWidth().widthIn(max = 640.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = if (isDefaultHome) "Default Home Launcher: Active (CuM)"
                    else "Default Home Launcher: Not set as system default",
                    style = MaterialTheme.typography.titleMedium
                )
                Spacer(modifier = Modifier.height(8.dp))
                Button(
                    onClick = onOpenHomeSettings,
                    modifier = Modifier.testTag("open_default_home_settings_button")
                ) {
                    Text("Open System Home App Settings")
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // 5. Live Event Stream Log
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier.fillMaxWidth().widthIn(max = 640.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Live Event Stream (${eventHistory.size})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    TextButton(
                        onClick = { eventBus.clearHistory() },
                        modifier = Modifier.testTag("clear_event_log_button")
                    ) {
                        Icon(Icons.Outlined.DeleteSweep, null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Clear")
                    }
                }

                if (eventHistory.isEmpty()) {
                    Text(
                        text = "No events emitted yet. Tap Verify Vector or swipe in the sandbox.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        eventHistory.take(15).forEach { record ->
                            val timeStr = SimpleDateFormat("HH:mm:ss.SSS", Locale.US)
                                .format(Date(record.timestampMillis))
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = Color.Black.copy(alpha = 0.35f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                val progText = record.progress?.let {
                                    " p=${String.format(Locale.US, "%.2f", it)}"
                                }.orEmpty()
                                val pkgText = record.packageName?.let { " pkg=$it" }.orEmpty()
                                val detailText = if (record.detail.isNotBlank()) " — ${record.detail}" else ""
                                Text(
                                    text = "[$timeStr] #${record.id} ${record.type.name} (${record.source})$progText$pkgText$detailText",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(8.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))
    }
}

@Composable
private fun VerificationRow(
    label: String,
    detail: String,
    ok: Boolean
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text(text = label, style = MaterialTheme.typography.bodyLarge)
            Text(
                text = detail,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Icon(
            imageVector = if (ok) Icons.Outlined.CheckCircle else Icons.Outlined.Cancel,
            contentDescription = if (ok) "Active" else "Inactive",
            tint = if (ok) Color(0xFF4ADE80) else Color(0xFFFF6B7A),
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun HookSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag)
        )
    }
}

@Composable
private fun ActionSelectorRow(
    title: String,
    selected: SystemGestureAction,
    onSelect: (SystemGestureAction) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
        Text(text = title, style = MaterialTheme.typography.bodyMedium)
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(top = 4.dp)
        ) {
            SystemGestureAction.entries.forEach { action ->
                FilterChip(
                    selected = selected == action,
                    onClick = { onSelect(action) },
                    label = { Text(action.label) }
                )
            }
        }
    }
}

@Composable
private fun LabSlider(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit
) {
    Column(modifier = Modifier.padding(vertical = 4.dp)) {
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(text = label, style = MaterialTheme.typography.bodyMedium)
            Text(
                text = valueText,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary
            )
        }
        Slider(value = value, onValueChange = onChange, valueRange = range)
    }
}
