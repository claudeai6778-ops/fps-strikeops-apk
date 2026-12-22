package com.example

import android.content.pm.ActivityInfo
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.audio.SoundEngine
import com.example.data.GameCatalog
import com.example.data.GameRepository
import com.example.data.OfflineStorage
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.data.UserSettings
import com.example.data.signOutUser
import com.example.network.LanMultiplayerEngine
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.LoadoutScreen
import com.example.ui.screens.LobbyScreen
import com.example.ui.screens.MatchScreen
import com.example.ui.screens.MultiplayerLobbyScreen
import com.example.ui.screens.OperatorsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.StrikeOpsTheme
import com.example.ui.viewmodel.AppScreen
import com.example.ui.viewmodel.GameViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Automatically force immersive sensor-landscape orientation like CODM
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        enableEdgeToEdge()
        WindowCompat.getInsetsController(window, window.decorView).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }
        setContent {
            StrikeOpsTheme {
                StrikeOpsApp()
            }
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            WindowCompat.getInsetsController(window, window.decorView).apply {
                systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                hide(WindowInsetsCompat.Type.systemBars())
            }
        }
    }
}

@Composable
private fun StrikeOpsApp() {
    val context = LocalContext.current
    val credentialManager = remember { CredentialManager.create(context) }
    val scope = rememberCoroutineScope()

    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    var offlineModeActive by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
            if (auth.currentUser != null) offlineModeActive = false
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val soundEngine = remember { SoundEngine(context.applicationContext) }
    DisposableEffect(Unit) {
        onDispose { soundEngine.release() }
    }

    if (currentUser == null && !offlineModeActive) {
        AuthScreen(
            onAuthSuccess = {
                offlineModeActive = false
                currentUser = Firebase.auth.currentUser
            },
            onPlayOffline = {
                offlineModeActive = true
            }
        )
    } else {
        val isOnline = currentUser != null
        val scopeKey = if (isOnline) "online_${currentUser!!.uid}" else "offline_local"
        key(scopeKey) {
            val vm: GameViewModel = viewModel(
                key = scopeKey,
                factory = viewModelFactory {
                    initializer {
                        val repo = if (isOnline) GameRepository(context.applicationContext) else null
                        GameViewModel(
                            repository = repo,
                            offlineStorage = OfflineStorage(context.applicationContext),
                            lanEngine = LanMultiplayerEngine(context.applicationContext)
                        )
                    }
                }
            )

            AuthenticatedAppContent(
                uid = if (isOnline) currentUser!!.uid else vm.currentProfile().userId,
                isOnline = isOnline,
                vm = vm,
                soundEngine = soundEngine,
                onSwitchOrSignOut = {
                    vm.leaveActiveRoom()
                    if (isOnline) {
                        signOutUser(credentialManager, scope) {
                            currentUser = null
                            offlineModeActive = false
                        }
                    } else {
                        offlineModeActive = false
                    }
                }
            )
        }
    }
}

@Composable
private fun AuthenticatedAppContent(
    uid: String,
    isOnline: Boolean,
    vm: GameViewModel,
    soundEngine: SoundEngine,
    onSwitchOrSignOut: () -> Unit
) {
    val screen by vm.screen.collectAsStateWithLifecycle()
    val profileState by vm.profileState.collectAsStateWithLifecycle()
    val loadoutsState by vm.loadoutsState.collectAsStateWithLifecycle()
    val settingsState by vm.settingsState.collectAsStateWithLifecycle()
    val waitingMatchesState by vm.waitingMatchesState.collectAsStateWithLifecycle()
    val activeRoom by vm.activeMatchRoom.collectAsStateWithLifecycle()
    val matchPlayers by vm.matchPlayers.collectAsStateWithLifecycle()
    val incomingEvents by vm.incomingEvents.collectAsStateWithLifecycle()
    val preferLanLobby by vm.preferLanLobby.collectAsStateWithLifecycle()
    val discoveredLanRooms by vm.discoveredLanRooms.collectAsStateWithLifecycle()
    val toast by vm.toastMessage.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(toast) {
        val msg = toast ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        vm.clearToast()
    }

    val profile = (profileState as? UiState.Success)?.data
        ?: UserProfile(userId = uid, callsign = Firebase.auth.currentUser?.displayName?.take(16)?.uppercase() ?: "OPERATOR")
    val loadouts = (loadoutsState as? UiState.Success)?.data?.takeIf { it.isNotEmpty() }
        ?: GameCatalog.defaultLoadouts()
    val activeLoadout = loadouts.firstOrNull { it.slotIndex == profile.activeLoadoutSlot } ?: loadouts.first()
    val settings = (settingsState as? UiState.Success)?.data ?: UserSettings(userId = uid)

    LaunchedEffect(settings) {
        soundEngine.masterVolume = settings.masterVolume.toFloat()
        soundEngine.sfxVolume = settings.sfxVolume.toFloat()
        soundEngine.hitmarkerEnabled = settings.hitmarkerSound
        soundEngine.hapticsEnabled = settings.hapticsEnabled
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { _ ->
        Box(modifier = Modifier.fillMaxSize()) {
            when (val cur = screen) {
                AppScreen.Lobby -> LobbyScreen(
                    profile = profile,
                    loadout = activeLoadout,
                    isOnline = isOnline,
                    onMultiplayer = {
                        soundEngine.playUiClick()
                        vm.navigate(AppScreen.Multiplayer)
                    },
                    onDeployNow = {
                        soundEngine.playUiClick()
                        vm.deployInstantMatch("killhouse", "TDM")
                    },
                    onLoadout = {
                        soundEngine.playUiClick()
                        vm.navigate(AppScreen.Loadout)
                    },
                    onOperators = {
                        soundEngine.playUiClick()
                        vm.navigate(AppScreen.Operators)
                    },
                    onSettings = {
                        soundEngine.playUiClick()
                        vm.navigate(AppScreen.Settings)
                    },
                    onSignOut = onSwitchOrSignOut
                )
                AppScreen.Loadout -> LoadoutScreen(
                    loadouts = loadouts,
                    activeSlot = profile.activeLoadoutSlot.toInt(),
                    onSelectSlot = { vm.selectLoadoutSlot(it) },
                    onSaveLoadout = {
                        soundEngine.playUiClick()
                        vm.saveLoadout(it)
                    },
                    onBack = { vm.navigate(AppScreen.Lobby) }
                )
                AppScreen.Operators -> OperatorsScreen(
                    selectedOperatorId = profile.selectedOperatorId,
                    onSelectOperator = {
                        soundEngine.playUiClick()
                        vm.selectOperator(it)
                    },
                    onBack = { vm.navigate(AppScreen.Lobby) }
                )
                AppScreen.Multiplayer -> MultiplayerLobbyScreen(
                    localUid = uid,
                    isOnlineMode = isOnline,
                    preferLan = preferLanLobby,
                    hostIp = vm.lanEngine.localIpAddress,
                    waitingMatchesState = waitingMatchesState,
                    discoveredLanRooms = discoveredLanRooms,
                    activeRoom = activeRoom,
                    roomPlayers = matchPlayers,
                    onToggleLanMode = { vm.setPreferLanLobby(it) },
                    onCreateOnlineRoom = { mode, map, limit ->
                        soundEngine.playUiClick()
                        vm.createOnlineRoom(mode, map, limit)
                    },
                    onJoinOnlineRoom = { vm.joinOnlineRoomById(it) },
                    onJoinOnlineByCode = { vm.joinOnlineRoomByCode(it) },
                    onCreateLanRoom = { mode, map, limit ->
                        soundEngine.playUiClick()
                        vm.createLanRoom(mode, map, limit)
                    },
                    onJoinLanRoom = { ip, port ->
                        soundEngine.playUiClick()
                        vm.joinLanRoom(ip, port)
                    },
                    onStartRoom = { vm.startActiveRoom() },
                    onLeaveRoom = { vm.leaveActiveRoom() },
                    onInstantDeploy = { map, mode -> vm.deployInstantMatch(map, mode) },
                    onBack = { vm.navigate(AppScreen.Lobby) }
                )
                AppScreen.Settings -> SettingsScreen(
                    settings = settings,
                    profile = profile,
                    onSaveSettings = {
                        soundEngine.playUiClick()
                        vm.saveSettings(it)
                    },
                    onUpdateCallsign = { vm.updateCallsign(it) },
                    onBack = { vm.navigate(AppScreen.Lobby) }
                )
                is AppScreen.Match -> MatchScreen(
                    matchId = cur.matchId,
                    mapId = cur.mapId,
                    mode = cur.mode,
                    scoreLimit = cur.scoreLimit,
                    profile = profile,
                    loadout = activeLoadout,
                    settings = settings,
                    remotePlayers = matchPlayers,
                    incomingEvents = incomingEvents,
                    memberUids = activeRoom?.memberUids ?: listOf(uid),
                    soundEngine = soundEngine,
                    onSyncPlayerState = { id, st -> vm.syncPlayerState(id, st, cur.isLanMatch) },
                    onUpdateScore = { id, b, r, fin -> vm.updateMatchScore(id, b, r, fin, cur.isLanMatch) },
                    onEmitCombatEvent = { id, ev -> vm.emitCombatEvent(id, ev, cur.isLanMatch) },
                    onRecordOutcome = { k, d, w -> vm.recordMatchOutcome(k, d, w) },
                    onExitToLobby = {
                        vm.leaveActiveRoom()
                        vm.navigate(AppScreen.Lobby)
                    },
                    onPlayAgain = {
                        vm.deployInstantMatch(cur.mapId, cur.mode)
                    }
                )
            }
        }
    }
}
