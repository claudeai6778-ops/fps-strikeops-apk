package com.example.ui.screens

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.pointerInteropFilter
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.UserSettings
import com.example.game.GameEngine
import com.example.game.HudSnapshot
import com.example.ui.components.TacticalButton
import com.example.ui.components.TacticalCard
import com.example.ui.theme.BarlowCondensedFamily
import com.example.ui.theme.ChakraPetchFamily
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SteelOutline
import com.example.ui.theme.TacticalCrimson
import com.example.ui.theme.TacticalCyan
import com.example.ui.theme.TacticalEmerald
import com.example.ui.theme.TacticalGold
import com.example.ui.theme.TeamBlue
import com.example.ui.theme.TeamRed
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun MatchHudOverlay(
    hud: HudSnapshot,
    settings: UserSettings,
    engine: GameEngine,
    onPauseToggle: () -> Unit,
    onExitToLobby: () -> Unit,
    onPlayAgain: () -> Unit
) {
    val crossColor = remember(settings.crosshairColor) {
        try {
            Color(android.graphics.Color.parseColor(settings.crosshairColor))
        } catch (_: Exception) {
            TacticalCyan
        }
    }
    val btnScale = settings.buttonScale.toFloat().coerceIn(0.65f, 1.45f)
    val btnAlpha = settings.buttonOpacity.toFloat().coerceIn(0.3f, 1.0f)

    var joyKnobX by remember { mutableStateOf(0f) }
    var joyKnobY by remember { mutableStateOf(0f) }
    var joyActive by remember { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxSize()) {
        // ---- SNIPER SCOPE OVERLAY (DLQ-33 ADS) ----
        if (hud.isSniperScoped) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val cx = size.width * 0.5f
                val cy = size.height * 0.5f
                val radius = size.minDimension * 0.44f
                // Dark mask outside lens
                drawRect(Color(0xF2000000), Offset.Zero, Size(cx - radius, size.height))
                drawRect(Color(0xF2000000), Offset(cx + radius, 0f), Size(size.width - (cx + radius), size.height))
                drawRect(Color(0xF2000000), Offset(cx - radius, 0f), Size(radius * 2, cy - radius))
                drawRect(Color(0xF2000000), Offset(cx - radius, cy + radius), Size(radius * 2, size.height - (cy + radius)))
                drawCircle(Color(0xFF0A0D12), radius = radius + 6f, center = Offset(cx, cy), style = Stroke(width = 18f))
                drawCircle(TacticalGold.copy(alpha = 0.5f), radius = radius, center = Offset(cx, cy), style = Stroke(width = 2.5f))
                // Precision mil-dot crosshair
                drawLine(Color.Black, Offset(cx - radius, cy), Offset(cx + radius, cy), strokeWidth = 2.5f)
                drawLine(Color.Black, Offset(cx, cy - radius), Offset(cx, cy + radius), strokeWidth = 2.5f)
                for (i in -4..4) {
                    if (i == 0) continue
                    val off = i * radius * 0.14f
                    drawCircle(Color.Black, 3f, Offset(cx + off, cy))
                    drawCircle(Color.Black, 3f, Offset(cx, cy + off))
                }
                drawCircle(TacticalCrimson, 4f, Offset(cx, cy))
            }
        }

        // ---- DAMAGE VIGNETTE & DIRECTIONAL ARC ----
        if (hud.damageFlashAlpha > 0.02f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.radialGradient(
                            colors = listOf(Color.Transparent, TacticalCrimson.copy(alpha = hud.damageFlashAlpha * 0.45f))
                        )
                    )
            )
            Canvas(modifier = Modifier.fillMaxSize()) {
                val cx = size.width * 0.5f
                val cy = size.height * 0.5f
                rotate(degrees = hud.damageAngleDeg, pivot = Offset(cx, cy)) {
                    drawArc(
                        color = TacticalCrimson.copy(alpha = hud.damageFlashAlpha.coerceIn(0f, 1f)),
                        startAngle = -115f,
                        sweepAngle = 50f,
                        useCenter = false,
                        topLeft = Offset(cx - 110f, cy - 110f),
                        size = Size(220f, 220f),
                        style = Stroke(width = 10f)
                    )
                }
            }
        }

        // ---- DYNAMIC CROSSHAIR & HITMARKER X ----
        if (!hud.isSniperScoped) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val cx = size.width * 0.5f
                val cy = size.height * 0.5f
                val gap = hud.crosshairSpreadPx
                val activeColor = if (hud.enemyUnderCrosshair) TacticalCrimson else crossColor
                val stroke = 3.2f

                when (settings.crosshairStyle) {
                    "DOT" -> {
                        drawCircle(activeColor, radius = 4.5f, center = Offset(cx, cy))
                    }
                    "CIRCLE" -> {
                        drawCircle(activeColor, radius = gap, center = Offset(cx, cy), style = Stroke(2.5f))
                        drawCircle(activeColor, radius = 2.8f, center = Offset(cx, cy))
                    }
                    "TACTICAL" -> {
                        drawCircle(activeColor, radius = 2.5f, center = Offset(cx, cy))
                        drawLine(activeColor, Offset(cx - gap - 14f, cy), Offset(cx - gap, cy), stroke)
                        drawLine(activeColor, Offset(cx + gap, cy), Offset(cx + gap + 14f, cy), stroke)
                        drawLine(activeColor, Offset(cx, cy + gap), Offset(cx, cy + gap + 14f), stroke)
                    }
                    else -> {
                        drawLine(activeColor, Offset(cx - gap - 12f, cy), Offset(cx - gap, cy), stroke)
                        drawLine(activeColor, Offset(cx + gap, cy), Offset(cx + gap + 12f, cy), stroke)
                        drawLine(activeColor, Offset(cx, cy - gap - 12f), Offset(cx, cy - gap), stroke)
                        drawLine(activeColor, Offset(cx, cy + gap), Offset(cx, cy + gap + 12f), stroke)
                        drawCircle(activeColor, radius = 2.2f, center = Offset(cx, cy))
                    }
                }

                // CODM-style Hitmarker X
                if (hud.hitmarkerAlpha > 0.04f) {
                    val hmCol = when {
                        hud.hitmarkerKill || hud.hitmarkerHeadshot -> TacticalCrimson
                        else -> Color.White
                    }.copy(alpha = hud.hitmarkerAlpha.coerceIn(0f, 1f))
                    val hmW = if (hud.hitmarkerKill) 5.5f else 3.8f
                    val d1 = 7f
                    val d2 = if (hud.hitmarkerKill) 20f else 15f
                    drawLine(hmCol, Offset(cx - d2, cy - d2), Offset(cx - d1, cy - d1), hmW)
                    drawLine(hmCol, Offset(cx + d1, cy - d1), Offset(cx + d2, cy - d2), hmW)
                    drawLine(hmCol, Offset(cx - d2, cy + d2), Offset(cx - d1, cy + d1), hmW)
                    drawLine(hmCol, Offset(cx + d1, cy + d1), Offset(cx + d2, cy + d2), hmW)
                }
            }
        }

        // ---- STREAK BANNER ----
        if (hud.streakBanner.isNotEmpty()) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 66.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(Brush.horizontalGradient(listOf(Color.Transparent, Color(0xCCFFB800), Color.Transparent)))
                    .padding(horizontal = 34.dp, vertical = 6.dp)
            ) {
                Text(
                    text = hud.streakBanner,
                    color = ObsidianBg,
                    fontFamily = ChakraPetchFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    letterSpacing = 2.sp
                )
            }
        }

        // ---- TOP SCOREBOARD, MINIMAP & KILLFEED ----
        Box(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(horizontal = 10.dp, vertical = 6.dp)
        ) {
            // Left Top: Radar Minimap
            Column(modifier = Modifier.align(Alignment.TopStart)) {
                Box(
                    modifier = Modifier
                        .size(86.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color(0xAA0A0E14))
                        .border(1.2.dp, SteelOutline, RoundedCornerShape(6.dp))
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val cx = size.width * 0.5f
                        val cy = size.height * 0.5f
                        val scale = (size.width * 0.45f) / hud.mapHalfSize.coerceAtLeast(10f)

                        // Radar grid rings
                        drawCircle(Color(0x33FFFFFF), radius = size.width * 0.24f, center = Offset(cx, cy), style = Stroke(1f))
                        drawCircle(Color(0x33FFFFFF), radius = size.width * 0.44f, center = Offset(cx, cy), style = Stroke(1f))

                        // Blips relative to player
                        val yawRad = (hud.playerYaw * PI / 180.0).toFloat()
                        val cosY = cos(-yawRad)
                        val sinY = sin(-yawRad)
                        for (b in hud.blips) {
                            val dx = (b.x - hud.playerX) * scale
                            val dz = (b.z - hud.playerZ) * scale
                            val rx = dx * cosY - dz * sinY
                            val ry = dx * sinY + dz * cosY
                            val clampedX = rx.coerceIn(-size.width * 0.45f, size.width * 0.45f)
                            val clampedY = ry.coerceIn(-size.height * 0.45f, size.height * 0.45f)
                            drawCircle(
                                color = if (b.isEnemy) TeamRed else TacticalEmerald,
                                radius = if (b.isEnemy) 4.2f else 3.5f,
                                center = Offset(cx + clampedX, cy + clampedY)
                            )
                        }
                        // Local player arrow cone
                        val cone = Path().apply {
                            moveTo(cx, cy - 6f)
                            lineTo(cx - 4.5f, cy + 5f)
                            lineTo(cx + 4.5f, cy + 5f)
                            close()
                        }
                        drawPath(cone, TacticalCyan)
                    }
                    if (hud.uavActiveSeconds > 0f) {
                        Text(
                            text = "UAV ${hud.uavActiveSeconds.toInt()}s",
                            color = TacticalGold,
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 8.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.align(Alignment.BottomCenter).padding(2.dp)
                        )
                    }
                }
                if (settings.showFps) {
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = "${hud.fps} FPS  •  ${hud.modeLabel}",
                        color = TacticalGold,
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 9.sp,
                        modifier = Modifier
                            .background(Color(0x88000000), RoundedCornerShape(3.dp))
                            .padding(horizontal = 5.dp, vertical = 1.dp)
                    )
                }
            }

            // Center Top: Match Score & Timer
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .clip(RoundedCornerShape(4.dp))
                    .background(Color(0xBB0A0F16))
                    .border(1.dp, SteelOutline, RoundedCornerShape(4.dp))
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("${hud.blueScore}", color = TeamBlue, fontFamily = BarlowCondensedFamily, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    val m = hud.timeRemainingSec / 60
                    val s = hud.timeRemainingSec % 60
                    Text("$m:${"%02d".format(s)}", color = TextPrimary, fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                    Text("TO ${hud.scoreLimit}", color = TacticalGold, fontFamily = JetBrainsMonoFamily, fontSize = 8.sp)
                }
                Text("${hud.redScore}", color = TeamRed, fontFamily = BarlowCondensedFamily, fontWeight = FontWeight.Bold, fontSize = 20.sp)
            }

            // Top Right: Kill Feed & Pause
            Column(
                modifier = Modifier.align(Alignment.TopEnd),
                horizontalAlignment = Alignment.End
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "${hud.playerKills}K / ${hud.playerDeaths}D",
                        color = TextPrimary,
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 10.sp,
                        modifier = Modifier
                            .background(Color(0x88000000), RoundedCornerShape(3.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                    IconButton(onClick = onPauseToggle) {
                        Icon(Icons.Default.Pause, contentDescription = "Pause", tint = TacticalGold)
                    }
                }
                hud.killFeed.forEach { entry ->
                    Row(
                        modifier = Modifier
                            .padding(top = 2.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(Color(0xAA0C1118))
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(entry.killer, color = if (entry.killerIsAlly) TeamBlue else TeamRed, fontFamily = JetBrainsMonoFamily, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                        Text(if (entry.headshot) "⌖ ${entry.weapon}" else "• ${entry.weapon}", color = if (entry.headshot) TacticalGold else TextSecondary, fontFamily = JetBrainsMonoFamily, fontSize = 9.sp)
                        Text(entry.victim, color = if (entry.killerIsAlly) TeamRed else TeamBlue, fontFamily = JetBrainsMonoFamily, fontSize = 9.sp)
                    }
                }
            }

            // ---- BOTTOM CENTER: HEALTH, AMMO & WEAPON CARD ----
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (hud.reloading) {
                    Text("RELOADING...", color = TacticalGold, fontFamily = BarlowCondensedFamily, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    LinearProgressIndicator(
                        progress = { hud.reloadProgress },
                        color = TacticalGold,
                        trackColor = Color(0x66000000),
                        modifier = Modifier.width(120.dp).height(4.dp)
                    )
                    Spacer(Modifier.height(4.dp))
                }
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color(0xBB0A0F16))
                        .border(1.dp, SteelOutline, RoundedCornerShape(6.dp))
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // HP
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("HP", color = TextSecondary, fontFamily = JetBrainsMonoFamily, fontSize = 8.sp)
                        Text(
                            "${hud.hp}",
                            color = if (hud.hp < 35) TacticalCrimson else TacticalEmerald,
                            fontFamily = BarlowCondensedFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp
                        )
                    }
                    // Weapon Swap & Name
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.clickable { engine.triggerSwap() }
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(hud.weaponName, color = TacticalGold, fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            Spacer(Modifier.width(4.dp))
                            Icon(Icons.Default.SwapHoriz, contentDescription = "Swap Weapon", tint = TextSecondary, modifier = Modifier.size(14.dp))
                        }
                        Text("${hud.attachmentCount} ATTACH", color = TacticalCyan, fontFamily = JetBrainsMonoFamily, fontSize = 8.sp)
                    }
                    // Ammo
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            "${hud.ammo}",
                            color = if (hud.ammo <= 5) TacticalCrimson else TextPrimary,
                            fontFamily = BarlowCondensedFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 22.sp
                        )
                        Text(
                            "/${hud.reserve}",
                            color = TextSecondary,
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(bottom = 2.dp)
                        )
                    }
                }
            }
        }

        // ---- INTERACTIVE TOUCH CONTROLS (Multi-touch safe!) ----
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val density = LocalDensity.current
            val wPx = with(density) { maxWidth.toPx() }
            val hPx = with(density) { maxHeight.toPx() }

            // Right half drag-to-aim area (behind buttons so buttons take priority)
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .fillMaxWidth(0.58f)
                    .fillMaxSize()
                    .pointerInput(settings.sensitivity) {
                        detectDragGestures { change, dragAmount ->
                            change.consume()
                            engine.addLookDelta(dragAmount.x, dragAmount.y)
                        }
                    }
            )

            // Left Virtual Movement Joystick
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 26.dp, bottom = 26.dp)
                    .size(124.dp)
                    .alpha(btnAlpha)
                    .clip(CircleShape)
                    .background(Color(0x440D131D))
                    .border(2.dp, if (joyActive) TacticalGold else Color(0x66FFFFFF), CircleShape)
                    .pointerInput(Unit) {
                        val maxR = size.width * 0.42f
                        detectDragGestures(
                            onDragStart = { joyActive = true },
                            onDragEnd = {
                                joyActive = false
                                joyKnobX = 0f; joyKnobY = 0f
                                engine.moveInputX = 0f; engine.moveInputY = 0f
                            },
                            onDragCancel = {
                                joyActive = false
                                joyKnobX = 0f; joyKnobY = 0f
                                engine.moveInputX = 0f; engine.moveInputY = 0f
                            }
                        ) { change, drag ->
                            change.consume()
                            var nx = joyKnobX + drag.x
                            var ny = joyKnobY + drag.y
                            val d = sqrt(nx * nx + ny * ny)
                            if (d > maxR) {
                                nx = nx / d * maxR
                                ny = ny / d * maxR
                            }
                            joyKnobX = nx; joyKnobY = ny
                            engine.moveInputX = (nx / maxR).coerceIn(-1f, 1f)
                            engine.moveInputY = (ny / maxR).coerceIn(-1f, 1f)
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .offset { IntOffset(joyKnobX.roundToInt(), joyKnobY.roundToInt()) }
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(if (joyActive) TacticalGold.copy(alpha = 0.8f) else Color(0x88FFFFFF))
                        .border(2.dp, ObsidianBg, CircleShape)
                )
            }

            // Customizable Action Buttons using user's HUD Layout Offsets!
            fun hudMod(key: String, defX: Float, defY: Float, sizeDp: Float) =
                settings.parseHudOffset(key, defX, defY).let { (ox, oy) ->
                    Modifier
                        .align(Alignment.Center)
                        .offset { IntOffset((ox * wPx).roundToInt(), (oy * hPx).roundToInt()) }
                        .size((sizeDp * btnScale).dp)
                        .alpha(btnAlpha)
                }

            // FIRE button (supports press-and-hold!)
            Box(
                modifier = hudMod("FIRE", 0.31f, 0.16f, 76f)
                    .clip(CircleShape)
                    .background(Brush.radialGradient(listOf(TacticalGold.copy(alpha = 0.85f), Color(0xAA9C7200))))
                    .border(2.dp, Color.White, CircleShape)
                    .pointerInteropFilter { ev ->
                        when (ev.actionMasked) {
                            android.view.MotionEvent.ACTION_DOWN, android.view.MotionEvent.ACTION_POINTER_DOWN -> {
                                engine.fireHeld = true; true
                            }
                            android.view.MotionEvent.ACTION_UP, android.view.MotionEvent.ACTION_CANCEL -> {
                                engine.fireHeld = false; true
                            }
                            else -> true
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Text("FIRE", color = ObsidianBg, fontFamily = BarlowCondensedFamily, fontWeight = FontWeight.Bold, fontSize = 18.sp)
            }

            // ADS / SCOPE button
            Box(
                modifier = hudMod("ADS", 0.39f, -0.05f, 54f)
                    .clip(CircleShape)
                    .background(if (hud.isAds) TacticalCyan.copy(alpha = 0.85f) else Color(0x88131A24))
                    .border(1.5.dp, if (hud.isAds) Color.White else TacticalCyan, CircleShape)
                    .pointerInteropFilter { ev ->
                        if (settings.adsHold) {
                            when (ev.actionMasked) {
                                android.view.MotionEvent.ACTION_DOWN -> engine.adsHeld = true
                                android.view.MotionEvent.ACTION_UP, android.view.MotionEvent.ACTION_CANCEL -> engine.adsHeld = false
                            }
                        } else if (ev.actionMasked == android.view.MotionEvent.ACTION_DOWN) {
                            engine.adsHeld = !engine.adsHeld
                        }
                        true
                    },
                contentAlignment = Alignment.Center
            ) {
                Text("ADS", color = if (hud.isAds) ObsidianBg else TextPrimary, fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold, fontSize = 10.sp)
            }

            // RELOAD
            HudCircleAction("RLD", hudMod("RELOAD", 0.21f, 0.29f, 48f)) { engine.triggerReload() }
            // JUMP
            HudCircleAction("JMP", hudMod("JUMP", 0.39f, 0.33f, 50f)) { engine.triggerJump() }
            // CROUCH / SLIDE
            HudCircleAction(if (hud.isCrouching) "STD" else "SLD", hudMod("CROUCH", 0.13f, 0.33f, 48f)) { engine.toggleCrouchOrSlide() }
            // GRENADE
            HudCircleAction("FRG ${hud.grenadesLeft}", hudMod("GRENADE", -0.34f, 0.02f, 48f)) { engine.triggerGrenade() }

            // UAV Scorestreak Button (appears bright gold when ready!)
            if (hud.uavReady) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .padding(start = 18.dp, top = 40.dp)
                        .size(54.dp)
                        .clip(CircleShape)
                        .background(TacticalGold)
                        .border(2.dp, Color.White, CircleShape)
                        .clickable { engine.triggerUav() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.Radar, contentDescription = "Activate UAV", tint = ObsidianBg, modifier = Modifier.size(28.dp))
                }
            }
        }

        // ---- PAUSE OVERLAY ----
        if (hud.paused && !hud.matchFinished) {
            Box(
                modifier = Modifier.fillMaxSize().background(Color(0xBB05080C)),
                contentAlignment = Alignment.Center
            ) {
                TacticalCard(modifier = Modifier.width(340.dp)) {
                    Column(
                        modifier = Modifier.padding(22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("PAUSED", color = TacticalGold, fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold, fontSize = 26.sp, letterSpacing = 2.sp)
                        Text("${hud.mapName}  •  ${hud.modeLabel}", color = TextSecondary, fontFamily = JetBrainsMonoFamily, fontSize = 11.sp)
                        TacticalButton("RESUME", icon = Icons.Default.PlayArrow, accent = true, modifier = Modifier.fillMaxWidth(), onClick = onPauseToggle)
                        TacticalButton("RETURN TO LOBBY", modifier = Modifier.fillMaxWidth(), onClick = onExitToLobby)
                    }
                }
            }
        }

        // ---- MATCH RESULTS & SCOREBOARD OVERLAY ----
        if (hud.matchFinished) {
            Box(
                modifier = Modifier.fillMaxSize().background(Color(0xDD05080C)),
                contentAlignment = Alignment.Center
            ) {
                TacticalCard(modifier = Modifier.width(520.dp).padding(16.dp)) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = if (hud.matchWon) "VICTORY" else "DEFEAT",
                            color = if (hud.matchWon) TacticalGold else TacticalCrimson,
                            fontFamily = ChakraPetchFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 36.sp,
                            letterSpacing = 3.sp
                        )
                        Text(
                            text = "FINAL SCORE  ${hud.blueScore} — ${hud.redScore}  •  ${hud.mapName}",
                            color = TextSecondary,
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 11.sp
                        )
                        Spacer(Modifier.height(10.dp))
                        LazyColumn(modifier = Modifier.height(150.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            items(hud.scoreboard) { row ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(if (row.isLocal) Color(0x44FFB800) else Color(0x551B2330))
                                        .padding(horizontal = 12.dp, vertical = 6.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = row.name + if (row.isLocal) " (YOU)" else "",
                                        color = if (row.team == "blue") TeamBlue else TeamRed,
                                        fontFamily = ChakraPetchFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp
                                    )
                                    Text(
                                        text = "${row.kills} K  /  ${row.deaths} D",
                                        color = TextPrimary,
                                        fontFamily = JetBrainsMonoFamily,
                                        fontSize = 12.sp
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(14.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                            TacticalButton("LOBBY", modifier = Modifier.weight(1f), onClick = onExitToLobby)
                            TacticalButton("PLAY AGAIN", accent = true, modifier = Modifier.weight(1f), onClick = onPlayAgain)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HudCircleAction(
    label: String,
    modifier: Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(Color(0x88131A24))
            .border(1.5.dp, Color(0xAAFFFFFF), CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = TextPrimary, fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold, fontSize = 10.sp)
    }
}
