package com.example.ui.screens

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.display.DisplayManager
import android.opengl.GLSurfaceView
import android.view.Display
import android.view.Surface
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import com.example.audio.SoundEngine
import com.example.data.LoadoutConfig
import com.example.data.MatchEvent
import com.example.data.MatchPlayerState
import com.example.data.UserProfile
import com.example.data.UserSettings
import com.example.game.FpsGLRenderer
import com.example.game.GameEngine
import com.example.game.HudSnapshot
import kotlinx.coroutines.delay

@Composable
fun MatchScreen(
    matchId: String?,
    mapId: String,
    mode: String,
    scoreLimit: Int,
    profile: UserProfile,
    loadout: LoadoutConfig,
    settings: UserSettings,
    remotePlayers: List<MatchPlayerState>,
    incomingEvents: List<MatchEvent>,
    memberUids: List<String>,
    soundEngine: SoundEngine,
    onSyncPlayerState: (String, MatchPlayerState) -> Unit,
    onUpdateScore: (String, Int, Int, Boolean) -> Unit,
    onEmitCombatEvent: (String, MatchEvent) -> Unit,
    onRecordOutcome: (kills: Int, deaths: Int, won: Boolean) -> Unit,
    onExitToLobby: () -> Unit,
    onPlayAgain: () -> Unit
) {
    val context = LocalContext.current
    var hud by remember { mutableStateOf(HudSnapshot()) }
    var outcomeRecorded by remember { mutableStateOf(false) }

    val engine = remember(matchId, mapId, mode, loadout.primaryWeaponId) {
        GameEngine(
            mapId = mapId,
            mode = mode,
            scoreLimit = scoreLimit,
            localUid = profile.userId.ifBlank { "local_op" },
            localCallsign = profile.callsign,
            localOperatorId = profile.selectedOperatorId,
            loadout = loadout,
            settings = settings,
            soundEngine = soundEngine,
            isMultiplayerMatch = matchId != null,
            onScoreChanged = { blue, red, finished ->
                if (matchId != null) {
                    onUpdateScore(matchId, blue, red, finished)
                }
            },
            onCombatEvent = { ev ->
                if (matchId != null) {
                    onEmitCombatEvent(matchId, ev)
                }
            }
        )
    }

    // Keep live settings & sound engine synced
    LaunchedEffect(settings) {
        engine.settings = settings
        soundEngine.masterVolume = settings.masterVolume.toFloat()
        soundEngine.sfxVolume = settings.sfxVolume.toFloat()
        soundEngine.hitmarkerEnabled = settings.hitmarkerSound
        soundEngine.hapticsEnabled = settings.hapticsEnabled
    }

    // Merge remote real human players into 3D world
    LaunchedEffect(remotePlayers) {
        if (matchId != null) {
            engine.mergeRemotePlayers(remotePlayers)
        }
    }

    // Process incoming remote hit/explosion events once
    val seenEventIds = remember { mutableSetOf<String>() }
    LaunchedEffect(incomingEvents) {
        for (ev in incomingEvents) {
            if (ev.id.isNotBlank() && seenEventIds.add(ev.id) && ev.senderUid != profile.userId) {
                engine.applyRemoteHitEvent(ev)
            }
        }
    }

    // Record career stats to Firestore once when match finishes
    LaunchedEffect(hud.matchFinished) {
        if (hud.matchFinished && !outcomeRecorded) {
            outcomeRecorded = true
            onRecordOutcome(hud.playerKills, hud.playerDeaths, hud.matchWon)
        }
    }

    // Broadcast local player 3D transform to Firestore at ~8 Hz in multiplayer matches
    LaunchedEffect(matchId) {
        if (matchId != null) {
            while (!engine.matchFinished) {
                if (!engine.paused) {
                    val members = if (profile.userId in memberUids) memberUids else listOf(profile.userId)
                    onSyncPlayerState(matchId, engine.buildLocalPlayerState(members))
                }
                delay(125L)
            }
        }
    }

    // Gyroscope real hardware aiming using DisplayManager rotation
    DisposableEffect(settings.gyroEnabled) {
        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val gyro = sensorManager?.getDefaultSensor(Sensor.TYPE_GYROSCOPE)
        val displayManager = context.getSystemService(DisplayManager::class.java)

        val listener = object : SensorEventListener {
            private var lastTs = 0L
            override fun onSensorChanged(event: SensorEvent) {
                if (!settings.gyroEnabled || engine.paused) return
                if (lastTs == 0L) {
                    lastTs = event.timestamp
                    return
                }
                val dt = ((event.timestamp - lastTs) / 1_000_000_000.0).toFloat().coerceIn(0f, 0.05f)
                lastTs = event.timestamp
                val rot = displayManager?.getDisplay(Display.DEFAULT_DISPLAY)?.rotation ?: Surface.ROTATION_90
                val degScale = (180.0 / kotlin.math.PI).toFloat() * dt
                val yawDelta = event.values[0] * degScale * (if (rot == Surface.ROTATION_270) -1f else 1f)
                val pitchDelta = event.values[1] * degScale * (if (rot == Surface.ROTATION_270) 1f else -1f)
                engine.addGyroDelta(yawDelta, pitchDelta)
            }
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        if (settings.gyroEnabled && gyro != null) {
            sensorManager.registerListener(listener, gyro, SensorManager.SENSOR_DELAY_GAME)
        }
        onDispose {
            sensorManager?.unregisterListener(listener)
        }
    }

    BackHandler {
        if (hud.matchFinished) onExitToLobby() else engine.paused = !engine.paused
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                GLSurfaceView(ctx).apply {
                    setEGLContextClientVersion(2)
                    preserveEGLContextOnPause = true
                    setRenderer(
                        FpsGLRenderer(engine) { snap ->
                            hud = snap
                        }
                    )
                    renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
                }
            }
        )

        MatchHudOverlay(
            hud = hud,
            settings = settings,
            engine = engine,
            onPauseToggle = { engine.paused = !engine.paused },
            onExitToLobby = onExitToLobby,
            onPlayAgain = onPlayAgain
        )
    }
}
