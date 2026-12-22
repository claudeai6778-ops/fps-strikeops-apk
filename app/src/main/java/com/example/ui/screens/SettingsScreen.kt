package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.UserProfile
import com.example.data.UserSettings
import com.example.ui.components.TacticalButton
import com.example.ui.components.TacticalCard
import com.example.ui.components.TacticalTopBar
import com.example.ui.theme.BarlowCondensedFamily
import com.example.ui.theme.ChakraPetchFamily
import com.example.ui.theme.InterFamily
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SteelOutline
import com.example.ui.theme.SteelSurfaceHigh
import com.example.ui.theme.TacticalCyan
import com.example.ui.theme.TacticalGold
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlin.math.roundToInt

private enum class SettingsTab(val label: String) {
    CONTROLS("CONTROLS"),
    GRAPHICS("GRAPHICS"),
    AUDIO("AUDIO & VFX"),
    HUD_LAYOUT("HUD LAYOUT"),
    PROFILE("ACCOUNT")
}

@Composable
fun SettingsScreen(
    settings: UserSettings,
    profile: UserProfile,
    onSaveSettings: (UserSettings) -> Unit,
    onUpdateCallsign: (String) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    var draft by remember(settings.updatedAt) { mutableStateOf(settings) }
    var tab by remember { mutableStateOf(SettingsTab.CONTROLS) }
    var callsignDraft by remember(profile.callsign) { mutableStateOf(profile.callsign) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF0E131B), ObsidianBg)))
            .safeDrawingPadding()
    ) {
        TacticalTopBar(
            title = "SETTINGS",
            subtitle = "CONTROLS • GRAPHICS • AUDIO • HUD CUSTOMIZER",
            onBack = onBack,
            trailing = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TacticalButton(
                        text = "RESET",
                        icon = Icons.Default.RestartAlt,
                        onClick = { draft = UserSettings(userId = draft.userId) }
                    )
                    TacticalButton(
                        text = "SAVE",
                        icon = Icons.Default.Save,
                        accent = true,
                        testTag = "save_settings_button",
                        onClick = { onSaveSettings(draft) }
                    )
                }
            }
        )

        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Left Tab Rail
            Column(
                modifier = Modifier.width(142.dp).fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                for (t in SettingsTab.entries) {
                    val active = tab == t
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(if (active) Color(0x33FFB800) else SteelSurfaceHigh)
                            .border(1.dp, if (active) TacticalGold else SteelOutline, RoundedCornerShape(4.dp))
                            .clickable { tab = t }
                            .padding(horizontal = 12.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Text(
                            text = t.label,
                            color = if (active) TacticalGold else TextPrimary,
                            fontFamily = BarlowCondensedFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            letterSpacing = 1.sp
                        )
                    }
                }
            }

            // Right Content Panel
            TacticalCard(modifier = Modifier.weight(1f).fillMaxHeight()) {
                if (tab == SettingsTab.HUD_LAYOUT) {
                    HudLayoutCustomizer(
                        settings = draft,
                        onChange = { draft = it }
                    )
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        when (tab) {
                            SettingsTab.CONTROLS -> {
                                SettingSlider("Look Sensitivity", draft.sensitivity.toFloat(), 0.2f..3.5f) {
                                    draft = draft.copy(sensitivity = it.toDouble())
                                }
                                SettingSlider("ADS Sensitivity", draft.adsSensitivity.toFloat(), 0.2f..2.5f) {
                                    draft = draft.copy(adsSensitivity = it.toDouble())
                                }
                                SettingSlider("Sniper Scope Sensitivity", draft.sniperSensitivity.toFloat(), 0.2f..2.0f) {
                                    draft = draft.copy(sniperSensitivity = it.toDouble())
                                }
                                SettingSlider("Button Scale", draft.buttonScale.toFloat(), 0.7f..1.4f) {
                                    draft = draft.copy(buttonScale = it.toDouble())
                                }
                                SettingSlider("Button Opacity", draft.buttonOpacity.toFloat(), 0.3f..1.0f) {
                                    draft = draft.copy(buttonOpacity = it.toDouble())
                                }
                                SettingToggle("Auto-Fire (Simple Mode)", "Automatically fire when enemy is inside crosshair", draft.autoFire) {
                                    draft = draft.copy(autoFire = it)
                                }
                                SettingToggle("Aim Assist", "Subtle magnetic lock pull onto visible enemies", draft.aimAssist) {
                                    draft = draft.copy(aimAssist = it)
                                }
                                SettingToggle("Hold to ADS", "Hold scope button to aim instead of tap toggle", draft.adsHold) {
                                    draft = draft.copy(adsHold = it)
                                }
                                SettingToggle("Gyroscope Aim", "Use device motion sensor for fine micro-aiming", draft.gyroEnabled) {
                                    draft = draft.copy(gyroEnabled = it)
                                }
                                if (draft.gyroEnabled) {
                                    SettingSlider("Gyroscope Sensitivity", draft.gyroSensitivity.toFloat(), 0.2f..3.0f) {
                                        draft = draft.copy(gyroSensitivity = it.toDouble())
                                    }
                                }
                                SettingToggle("Auto-Sprint Lock", "Sprint automatically when joystick is pushed full forward", draft.sprintLock) {
                                    draft = draft.copy(sprintLock = it)
                                }
                                SettingToggle("Invert Y-Axis", "Reverse vertical look controls", draft.invertY) {
                                    draft = draft.copy(invertY = it)
                                }
                                SettingToggle("Auto Reload", "Reload automatically on empty magazine", draft.autoReload) {
                                    draft = draft.copy(autoReload = it)
                                }
                            }
                            SettingsTab.GRAPHICS -> {
                                SegmentedChoice("Graphics Quality", listOf("LOW", "MEDIUM", "HIGH", "ULTRA"), draft.graphicsQuality) { q ->
                                    val fog = q != "LOW"
                                    val shad = q != "LOW"
                                    val part = q != "LOW"
                                    draft = draft.copy(graphicsQuality = q, fogEnabled = fog, shadowsEnabled = shad, particlesEnabled = part)
                                }
                                SegmentedChoice("Target Frame Rate", listOf("30", "45", "60"), draft.targetFps.toString()) { f ->
                                    draft = draft.copy(targetFps = f.toLongOrNull() ?: 60L)
                                }
                                SettingSlider("Field of View (FOV)", draft.fov.toFloat(), 65f..95f, suffix = "°") {
                                    draft = draft.copy(fov = it.toDouble())
                                }
                                SegmentedChoice("Crosshair Style", listOf("CROSS", "DOT", "TACTICAL", "CIRCLE"), draft.crosshairStyle) {
                                    draft = draft.copy(crosshairStyle = it)
                                }
                                SegmentedChoice("Crosshair Color", listOf("#38BDF8", "#22C55E", "#FFB800", "#FF3B30", "#FFFFFF"), draft.crosshairColor) {
                                    draft = draft.copy(crosshairColor = it)
                                }
                                SettingToggle("Atmospheric Fog", "Depth haze lighting for realism", draft.fogEnabled) {
                                    draft = draft.copy(fogEnabled = it)
                                }
                                SettingToggle("Dynamic Shadows", "Grounded contact shadows under human operators", draft.shadowsEnabled) {
                                    draft = draft.copy(shadowsEnabled = it)
                                }
                                SettingToggle("VFX Particles & Tracers", "Sparks, bullet tracers, brass shells & fireballs", draft.particlesEnabled) {
                                    draft = draft.copy(particlesEnabled = it)
                                }
                                SettingToggle("Show FPS Counter", "Display live FPS telemetry badge", draft.showFps) {
                                    draft = draft.copy(showFps = it)
                                }
                            }
                            SettingsTab.AUDIO -> {
                                SettingSlider("Master Volume", draft.masterVolume.toFloat(), 0f..1f) {
                                    draft = draft.copy(masterVolume = it.toDouble())
                                }
                                SettingSlider("Weapon & Combat SFX", draft.sfxVolume.toFloat(), 0f..1f) {
                                    draft = draft.copy(sfxVolume = it.toDouble())
                                }
                                SettingSlider("Screen Shake Intensity", draft.screenShake.toFloat(), 0f..1.5f) {
                                    draft = draft.copy(screenShake = it.toDouble())
                                }
                                SettingToggle("Hitmarker Audio", "Crisp metallic tick & headshot crunch chimes", draft.hitmarkerSound) {
                                    draft = draft.copy(hitmarkerSound = it)
                                }
                                SettingToggle("Haptic Vibration", "Tactile recoil pulse on gunfire & explosions", draft.hapticsEnabled) {
                                    draft = draft.copy(hapticsEnabled = it)
                                }
                            }
                            SettingsTab.PROFILE -> {
                                Text("OPERATOR CALLSIGN", color = TacticalGold, fontFamily = BarlowCondensedFamily, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    OutlinedTextField(
                                        value = callsignDraft,
                                        onValueChange = { callsignDraft = it.take(20) },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f),
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedBorderColor = TacticalGold,
                                            unfocusedBorderColor = SteelOutline,
                                            focusedTextColor = TextPrimary,
                                            unfocusedTextColor = TextPrimary
                                        )
                                    )
                                    TacticalButton(
                                        text = "UPDATE",
                                        accent = true,
                                        onClick = { onUpdateCallsign(callsignDraft) }
                                    )
                                }
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = "Career Record: ${profile.kills} Kills • ${profile.deaths} Deaths • ${profile.wins} Wins • ${profile.matchesPlayed} Matches",
                                    color = TacticalCyan,
                                    fontFamily = JetBrainsMonoFamily,
                                    fontSize = 11.sp
                                )
                            }
                            SettingsTab.HUD_LAYOUT -> Unit
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HudLayoutCustomizer(
    settings: UserSettings,
    onChange: (UserSettings) -> Unit
) {
    val buttons = listOf("FIRE", "ADS", "RELOAD", "JUMP", "CROUCH", "GRENADE")
    Column(modifier = Modifier.fillMaxSize().padding(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "DRAG BUTTONS TO CUSTOMIZE HUD LAYOUT",
                color = TacticalGold,
                fontFamily = BarlowCondensedFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp
            )
            Text(
                text = "RESET LAYOUT",
                color = TacticalCyan,
                fontFamily = JetBrainsMonoFamily,
                fontSize = 11.sp,
                modifier = Modifier.clickable { onChange(settings.copy(hudPositions = "")) }.padding(4.dp)
            )
        }
        Spacer(Modifier.height(8.dp))
        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(Color(0xFF0A0F16))
                .border(1.dp, SteelOutline, RoundedCornerShape(8.dp))
        ) {
            val density = LocalDensity.current
            val wPx = with(density) { maxWidth.toPx() }
            val hPx = with(density) { maxHeight.toPx() }

            // Center crosshair reference
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(16.dp)
                    .border(1.dp, Color(0x6638BDF8), CircleShape)
            )

            for (key in buttons) {
                val defaultPair = when (key) {
                    "FIRE" -> 0.32f to 0.20f
                    "ADS" -> 0.38f to -0.02f
                    "RELOAD" -> 0.22f to 0.30f
                    "JUMP" -> 0.38f to 0.34f
                    "CROUCH" -> 0.14f to 0.34f
                    else -> -0.34f to 0.08f
                }
                val (nx, ny) = settings.parseHudOffset(key, defaultPair.first, defaultPair.second)
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .offset { IntOffset((nx * wPx).roundToInt(), (ny * hPx).roundToInt()) }
                        .size(if (key == "FIRE") 56.dp else 44.dp)
                        .clip(CircleShape)
                        .background(if (key == "FIRE") Color(0x66FFB800) else Color(0x6638BDF8))
                        .border(1.5.dp, if (key == "FIRE") TacticalGold else TacticalCyan, CircleShape)
                        .pointerInput(key, settings.hudPositions) {
                            detectDragGestures { change, drag ->
                                change.consume()
                                val nextX = nx + drag.x / wPx
                                val nextY = ny + drag.y / hPx
                                onChange(settings.withHudOffset(key, nextX, nextY))
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = key.take(4),
                        color = TextPrimary,
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 8.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingSlider(
    title: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    suffix: String = "",
    onChange: (Float) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(title, color = TextPrimary, fontFamily = ChakraPetchFamily, fontSize = 13.sp)
            Text(
                "${"%.2f".format(value)}$suffix",
                color = TacticalGold,
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp
            )
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = TacticalGold,
                activeTrackColor = TacticalGold,
                inactiveTrackColor = SteelOutline
            )
        )
    }
}

@Composable
private fun SettingToggle(
    title: String,
    subtitle: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onChange(!checked) }
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = TextPrimary, fontFamily = ChakraPetchFamily, fontSize = 13.sp)
            Text(subtitle, color = TextSecondary, fontFamily = InterFamily, fontSize = 11.sp)
        }
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = ObsidianBg,
                checkedTrackColor = TacticalGold,
                uncheckedTrackColor = SteelSurfaceHigh
            )
        )
    }
}

@Composable
private fun SegmentedChoice(
    title: String,
    options: List<String>,
    selected: String,
    onSelect: (String) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(title, color = TextPrimary, fontFamily = ChakraPetchFamily, fontSize = 13.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            for (opt in options) {
                val active = opt == selected
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(34.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(if (active) TacticalGold else SteelSurfaceHigh)
                        .border(1.dp, if (active) TacticalGold else SteelOutline, RoundedCornerShape(4.dp))
                        .clickable { onSelect(opt) },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = opt,
                        color = if (active) ObsidianBg else TextPrimary,
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp
                    )
                }
            }
        }
    }
}
