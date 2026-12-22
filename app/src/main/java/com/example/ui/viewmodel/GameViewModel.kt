package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.GameCatalog
import com.example.data.GameRepository
import com.example.data.LoadoutConfig
import com.example.data.MatchEvent
import com.example.data.MatchPlayerState
import com.example.data.MatchRoom
import com.example.data.OfflineStorage
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.data.UserSettings
import com.example.network.DiscoveredLanRoom
import com.example.network.LanMultiplayerEngine
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface AppScreen {
    data object Lobby : AppScreen
    data object Loadout : AppScreen
    data object Operators : AppScreen
    data object Multiplayer : AppScreen
    data object Settings : AppScreen
    data class Match(
        val matchId: String?, // null = instant local bot match
        val mapId: String,
        val mode: String,
        val scoreLimit: Int,
        val isLanMatch: Boolean = false
    ) : AppScreen
}

/**
 * Unified ViewModel supporting BOTH:
 * - Online Mode (Firebase Firestore + Cloud Rooms, gated behind Google Sign-In)
 * - Offline Mode (SharedPreferences local saves + zero-internet Wi-Fi/Hotspot LAN multiplayer)
 */
class GameViewModel(
    private val repository: GameRepository?, // null in Offline Mode — guarantees 0 Firestore calls unauthenticated
    private val offlineStorage: OfflineStorage,
    val lanEngine: LanMultiplayerEngine
) : ViewModel() {

    val isOnlineMode: Boolean = repository != null

    private val _screen = MutableStateFlow<AppScreen>(AppScreen.Lobby)
    val screen: StateFlow<AppScreen> = _screen.asStateFlow()

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    private val _activeMatchRoom = MutableStateFlow<MatchRoom?>(null)
    val activeMatchRoom: StateFlow<MatchRoom?> = _activeMatchRoom.asStateFlow()

    private val _matchPlayers = MutableStateFlow<List<MatchPlayerState>>(emptyList())
    val matchPlayers: StateFlow<List<MatchPlayerState>> = _matchPlayers.asStateFlow()

    private val _incomingEvents = MutableStateFlow<List<MatchEvent>>(emptyList())
    val incomingEvents: StateFlow<List<MatchEvent>> = _incomingEvents.asStateFlow()

    // LAN discovery & mode flag
    private val _preferLanLobby = MutableStateFlow(!isOnlineMode)
    val preferLanLobby: StateFlow<Boolean> = _preferLanLobby.asStateFlow()
    val discoveredLanRooms: StateFlow<List<DiscoveredLanRoom>> = lanEngine.discoveredRooms

    private var activeRoomIsLan = false
    private var matchRoomJob: Job? = null
    private var matchPlayersJob: Job? = null
    private var matchEventsJob: Job? = null
    private var lanWatchJob: Job? = null

    // Local offline state flows
    private val _offlineProfile = MutableStateFlow(offlineStorage.loadProfile())
    private val _offlineLoadouts = MutableStateFlow(offlineStorage.loadLoadouts())
    private val _offlineSettings = MutableStateFlow(offlineStorage.loadSettings())

    val profileState: StateFlow<UiState<UserProfile?>> = if (repository != null) {
        repository.observeProfile()
            .map<UserProfile?, UiState<UserProfile?>> { UiState.Success(it) }
            .catch { error ->
                val fs = unwrapFirestore(error)
                if (fs == null && error is CancellationException) throw error
                emit(UiState.Error((fs ?: error).message ?: "Failed to load profile"))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)
    } else {
        _offlineProfile
            .map<UserProfile, UiState<UserProfile?>> { UiState.Success(it) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Success(_offlineProfile.value))
    }

    val loadoutsState: StateFlow<UiState<List<LoadoutConfig>>> = if (repository != null) {
        repository.observeLoadouts()
            .map<List<LoadoutConfig>, UiState<List<LoadoutConfig>>> { UiState.Success(it) }
            .catch { error ->
                val fs = unwrapFirestore(error)
                if (fs == null && error is CancellationException) throw error
                emit(UiState.Error((fs ?: error).message ?: "Failed to load loadouts"))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)
    } else {
        _offlineLoadouts
            .map<List<LoadoutConfig>, UiState<List<LoadoutConfig>>> { UiState.Success(it) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Success(_offlineLoadouts.value))
    }

    val settingsState: StateFlow<UiState<UserSettings?>> = if (repository != null) {
        repository.observeSettings()
            .map<UserSettings?, UiState<UserSettings?>> { UiState.Success(it) }
            .catch { error ->
                val fs = unwrapFirestore(error)
                if (fs == null && error is CancellationException) throw error
                emit(UiState.Error((fs ?: error).message ?: "Failed to load settings"))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)
    } else {
        _offlineSettings
            .map<UserSettings, UiState<UserSettings?>> { UiState.Success(it) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Success(_offlineSettings.value))
    }

    val waitingMatchesState: StateFlow<UiState<List<MatchRoom>>> = if (repository != null) {
        repository.observeWaitingMatches()
            .map<List<MatchRoom>, UiState<List<MatchRoom>>> { UiState.Success(it) }
            .catch { error ->
                val fs = unwrapFirestore(error)
                if (fs == null && error is CancellationException) throw error
                emit(UiState.Error((fs ?: error).message ?: "Failed to load lobbies"))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)
    } else {
        MutableStateFlow<UiState<List<MatchRoom>>>(UiState.Success(emptyList())).asStateFlow()
    }

    init {
        if (repository != null) {
            viewModelScope.launch {
                val name = Firebase.auth.currentUser?.displayName
                repository.ensureUserBootstrapped(name)
            }
        }
        observeLanState()
    }

    private fun observeLanState() {
        lanWatchJob?.cancel()
        lanWatchJob = viewModelScope.launch {
            launch {
                lanEngine.activeLanRoom.collect { room ->
                    if (activeRoomIsLan && room != null) {
                        _activeMatchRoom.value = room
                        if (room.status == "active" && _screen.value is AppScreen.Multiplayer) {
                            _screen.value = AppScreen.Match(
                                matchId = room.id,
                                mapId = room.mapId,
                                mode = room.mode,
                                scoreLimit = room.scoreLimit.toInt(),
                                isLanMatch = true
                            )
                        }
                    }
                }
            }
            launch {
                lanEngine.lanPlayers.collect { list ->
                    if (activeRoomIsLan) _matchPlayers.value = list
                }
            }
            launch {
                lanEngine.lanEvents.collect { list ->
                    if (activeRoomIsLan) _incomingEvents.value = list
                }
            }
        }
    }

    fun setPreferLanLobby(preferLan: Boolean) {
        if (!isOnlineMode) {
            _preferLanLobby.value = true
            return
        }
        _preferLanLobby.value = preferLan
        if (preferLan) lanEngine.startDiscovery() else lanEngine.stopDiscovery()
    }

    fun navigate(to: AppScreen) {
        _screen.value = to
        if (to is AppScreen.Multiplayer && _preferLanLobby.value) {
            lanEngine.refreshLocalIp()
            lanEngine.startDiscovery()
        } else if (to !is AppScreen.Multiplayer && !activeRoomIsLan) {
            lanEngine.stopDiscovery()
        }
    }

    fun clearToast() {
        _toastMessage.value = null
    }

    fun currentProfile(): UserProfile {
        return (profileState.value as? UiState.Success)?.data ?: _offlineProfile.value
    }

    fun currentLoadouts(): List<LoadoutConfig> {
        val list = (loadoutsState.value as? UiState.Success)?.data.orEmpty()
        return if (list.isNotEmpty()) list else _offlineLoadouts.value
    }

    fun currentActiveLoadout(): LoadoutConfig {
        val slot = currentProfile().activeLoadoutSlot.toInt().coerceIn(0, 4)
        return currentLoadouts().firstOrNull { it.slotIndex.toInt() == slot } ?: currentLoadouts().first()
    }

    fun selectOperator(opId: String) {
        val updated = _offlineProfile.value.copy(selectedOperatorId = opId)
        _offlineProfile.value = updated
        offlineStorage.saveProfile(updated)
        if (repository != null) {
            viewModelScope.launch {
                repository.updateSelectedOperator(opId)
                    .onSuccess { _toastMessage.value = "Operator equipped: ${GameCatalog.operatorById(opId).name}" }
                    .onFailure { _toastMessage.value = it.message ?: "Saved locally" }
            }
        } else {
            _toastMessage.value = "Equipped ${GameCatalog.operatorById(opId).name} (Offline)"
        }
    }

    fun selectLoadoutSlot(slot: Int) {
        val safe = slot.coerceIn(0, 4).toLong()
        val updated = _offlineProfile.value.copy(activeLoadoutSlot = safe)
        _offlineProfile.value = updated
        offlineStorage.saveProfile(updated)
        if (repository != null) {
            viewModelScope.launch { repository.updateActiveLoadoutSlot(slot) }
        }
    }

    fun saveLoadout(loadout: LoadoutConfig) {
        val list = _offlineLoadouts.value.toMutableList()
        val idx = list.indexOfFirst { it.slotIndex == loadout.slotIndex }
        if (idx >= 0) list[idx] = loadout else list.add(loadout)
        val sorted = list.sortedBy { it.slotIndex }
        _offlineLoadouts.value = sorted
        offlineStorage.saveLoadouts(sorted)

        if (repository != null) {
            viewModelScope.launch {
                repository.saveLoadout(loadout)
                    .onSuccess { _toastMessage.value = "Saved ${loadout.name} to cloud" }
                    .onFailure { _toastMessage.value = "Saved ${loadout.name} locally" }
            }
        } else {
            _toastMessage.value = "Saved ${loadout.name} (Offline)"
        }
    }

    fun saveSettings(settings: UserSettings) {
        _offlineSettings.value = settings
        offlineStorage.saveSettings(settings)
        if (repository != null) {
            viewModelScope.launch {
                repository.saveSettings(settings)
                    .onSuccess { _toastMessage.value = "Settings synced to cloud" }
                    .onFailure { _toastMessage.value = "Settings saved locally" }
            }
        } else {
            _toastMessage.value = "Settings saved locally (Offline)"
        }
    }

    fun updateCallsign(name: String) {
        val clean = name.trim().take(24)
        if (clean.length < 2) {
            _toastMessage.value = "Callsign must be at least 2 characters"
            return
        }
        val updated = _offlineProfile.value.copy(callsign = clean)
        _offlineProfile.value = updated
        offlineStorage.saveProfile(updated)
        if (repository != null) {
            viewModelScope.launch {
                repository.updateCallsign(clean)
                    .onSuccess { _toastMessage.value = "Callsign updated" }
                    .onFailure { _toastMessage.value = "Callsign saved locally" }
            }
        } else {
            _toastMessage.value = "Callsign updated (Offline)"
        }
    }

    fun deployInstantMatch(mapId: String = "killhouse", mode: String = "TDM") {
        _screen.value = AppScreen.Match(matchId = null, mapId = mapId, mode = mode, scoreLimit = 25, isLanMatch = false)
    }

    // ---- ONLINE CLOUD MULTIPLAYER ----
    fun createOnlineRoom(mode: String, mapId: String, scoreLimit: Int) {
        val repo = repository ?: run {
            _toastMessage.value = "Sign in with Google for Online rooms, or use LAN mode."
            return
        }
        val prof = currentProfile()
        val load = currentActiveLoadout()
        viewModelScope.launch {
            repo.createMatchRoom(mode, mapId, scoreLimit, prof.callsign, prof.selectedOperatorId, load.primaryWeaponId, load.camoId)
                .onSuccess { room ->
                    activeRoomIsLan = false
                    subscribeToOnlineRoom(room)
                    _toastMessage.value = "Cloud room ${room.roomCode} created"
                }
                .onFailure { _toastMessage.value = it.message ?: "Failed to create room" }
        }
    }

    fun joinOnlineRoomById(matchId: String) {
        val repo = repository ?: return
        val prof = currentProfile()
        val load = currentActiveLoadout()
        viewModelScope.launch {
            repo.joinMatchRoom(matchId, prof.callsign, prof.selectedOperatorId, load.primaryWeaponId, load.camoId)
                .onSuccess { room ->
                    activeRoomIsLan = false
                    subscribeToOnlineRoom(room)
                }
                .onFailure { _toastMessage.value = it.message ?: "Unable to join room" }
        }
    }

    fun joinOnlineRoomByCode(code: String) {
        val repo = repository ?: return
        if (code.trim().length < 4) {
            _toastMessage.value = "Enter a valid 6-character room code"
            return
        }
        val prof = currentProfile()
        val load = currentActiveLoadout()
        viewModelScope.launch {
            repo.joinByRoomCode(code, prof.callsign, prof.selectedOperatorId, load.primaryWeaponId, load.camoId)
                .onSuccess { room ->
                    activeRoomIsLan = false
                    subscribeToOnlineRoom(room)
                }
                .onFailure { _toastMessage.value = it.message ?: "Room not found" }
        }
    }

    // ---- OFFLINE LOCAL WI-FI / HOTSPOT LAN MULTIPLAYER ----
    fun createLanRoom(mode: String, mapId: String, scoreLimit: Int) {
        leaveActiveRoom()
        val prof = currentProfile()
        val load = currentActiveLoadout()
        activeRoomIsLan = true
        val room = lanEngine.hostRoom(
            hostUid = prof.userId,
            hostName = prof.callsign,
            operatorId = prof.selectedOperatorId,
            weaponId = load.primaryWeaponId,
            camoId = load.camoId,
            mode = mode,
            mapId = mapId,
            scoreLimit = scoreLimit
        )
        _activeMatchRoom.value = room
        _toastMessage.value = "LAN room hosted on ${lanEngine.localIpAddress}"
    }

    fun joinLanRoom(hostIp: String, port: Int = LanMultiplayerEngine.TCP_PORT) {
        if (hostIp.isBlank()) {
            _toastMessage.value = "Enter host IP address (e.g. 192.168.43.1)"
            return
        }
        leaveActiveRoom()
        val prof = currentProfile()
        val load = currentActiveLoadout()
        activeRoomIsLan = true
        lanEngine.joinRoom(
            hostIp = hostIp,
            port = port,
            playerUid = prof.userId,
            displayName = prof.callsign,
            operatorId = prof.selectedOperatorId,
            weaponId = load.primaryWeaponId,
            camoId = load.camoId,
            onError = { err ->
                activeRoomIsLan = false
                _toastMessage.value = err
            }
        )
    }

    fun startActiveRoom() {
        val room = _activeMatchRoom.value ?: return
        if (activeRoomIsLan) {
            lanEngine.startLanMatch()
            _screen.value = AppScreen.Match(room.id, room.mapId, room.mode, room.scoreLimit.toInt(), isLanMatch = true)
            return
        }
        val repo = repository ?: return
        viewModelScope.launch {
            repo.startMatch(room.id)
                .onSuccess {
                    _screen.value = AppScreen.Match(room.id, room.mapId, room.mode, room.scoreLimit.toInt(), isLanMatch = false)
                }
                .onFailure { _toastMessage.value = it.message ?: "Failed to start match" }
        }
    }

    fun leaveActiveRoom() {
        matchRoomJob?.cancel()
        matchPlayersJob?.cancel()
        matchEventsJob?.cancel()
        if (activeRoomIsLan) {
            lanEngine.leaveRoom()
        }
        activeRoomIsLan = false
        _activeMatchRoom.value = null
        _matchPlayers.value = emptyList()
        _incomingEvents.value = emptyList()
    }

    private fun subscribeToOnlineRoom(initial: MatchRoom) {
        val repo = repository ?: return
        matchRoomJob?.cancel()
        matchPlayersJob?.cancel()
        matchEventsJob?.cancel()
        _activeMatchRoom.value = initial

        matchRoomJob = viewModelScope.launch {
            repo.observeMatch(initial.id)
                .catch { error ->
                    val fs = unwrapFirestore(error)
                    if (fs == null && error is CancellationException) throw error
                }
                .collect { updated ->
                    if (updated != null && !activeRoomIsLan) {
                        _activeMatchRoom.value = updated
                        if (updated.status == "active" && _screen.value is AppScreen.Multiplayer) {
                            _screen.value = AppScreen.Match(updated.id, updated.mapId, updated.mode, updated.scoreLimit.toInt(), isLanMatch = false)
                        }
                    }
                }
        }
        matchPlayersJob = viewModelScope.launch {
            repo.observeMatchPlayers(initial.id)
                .catch { error ->
                    val fs = unwrapFirestore(error)
                    if (fs == null && error is CancellationException) throw error
                }
                .collect { list -> if (!activeRoomIsLan) _matchPlayers.value = list }
        }
        matchEventsJob = viewModelScope.launch {
            repo.observeMatchEvents(initial.id)
                .catch { error ->
                    val fs = unwrapFirestore(error)
                    if (fs == null && error is CancellationException) throw error
                }
                .collect { list -> if (!activeRoomIsLan) _incomingEvents.value = list }
        }
    }

    fun syncPlayerState(matchId: String, state: MatchPlayerState, isLan: Boolean) {
        if (isLan) {
            lanEngine.sendPlayerState(state)
        } else {
            val repo = repository ?: return
            viewModelScope.launch { repo.syncPlayerState(matchId, state) }
        }
    }

    fun updateMatchScore(matchId: String, blue: Int, red: Int, finish: Boolean, isLan: Boolean) {
        if (isLan) {
            lanEngine.sendScore(blue, red, finish)
        } else {
            val repo = repository ?: return
            viewModelScope.launch { repo.updateMatchScore(matchId, blue, red, finish) }
        }
    }

    fun emitCombatEvent(matchId: String, event: MatchEvent, isLan: Boolean) {
        if (isLan) {
            lanEngine.sendCombatEvent(event)
        } else {
            val repo = repository ?: return
            val members = _activeMatchRoom.value?.memberUids ?: listOfNotNull(Firebase.auth.currentUser?.uid)
            viewModelScope.launch { repo.emitCombatEvent(matchId, members, event) }
        }
    }

    fun recordMatchOutcome(kills: Int, deaths: Int, won: Boolean) {
        val cur = _offlineProfile.value
        val xpGain = kills * 120L + if (won) 500L else 180L
        val newXp = cur.xp + xpGain
        val updated = cur.copy(
            kills = cur.kills + kills.coerceAtLeast(0),
            deaths = cur.deaths + deaths.coerceAtLeast(0),
            wins = cur.wins + if (won) 1L else 0L,
            matchesPlayed = cur.matchesPlayed + 1L,
            xp = newXp,
            level = (1L + newXp / 1000L).coerceIn(1L, 200L)
        )
        _offlineProfile.value = updated
        offlineStorage.saveProfile(updated)

        val repo = repository ?: return
        viewModelScope.launch { repo.recordMatchResult(kills, deaths, won) }
    }

    override fun onCleared() {
        lanEngine.release()
        super.onCleared()
    }

    private fun unwrapFirestore(error: Throwable): FirebaseFirestoreException? =
        generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
}
