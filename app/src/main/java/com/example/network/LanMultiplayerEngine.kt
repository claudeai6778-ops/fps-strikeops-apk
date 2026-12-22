package com.example.network

import android.content.Context
import android.net.wifi.WifiManager
import com.example.data.MatchEvent
import com.example.data.MatchPlayerState
import com.example.data.MatchRoom
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.PrintWriter
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.Inet4Address
import java.net.InetAddress
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList

data class DiscoveredLanRoom(
    val id: String,
    val roomCode: String,
    val hostName: String,
    val hostIp: String,
    val port: Int,
    val mapId: String,
    val mode: String,
    val scoreLimit: Int,
    val playerCount: Int,
    val lastSeenMs: Long
)

/**
 * Real zero-internet Offline Local Wi-Fi / Hotspot Multiplayer Engine!
 * - Uses UDP broadcast (port 7778) for automatic room discovery on the same Wi-Fi/hotspot
 * - Uses TCP sockets (port 7777) for low-latency player state, gunfire, hit, kill & score sync
 * - Works completely offline with no Firebase / internet required.
 */
class LanMultiplayerEngine(private val context: Context) {
    companion object {
        const val TCP_PORT = 7777
        const val UDP_DISCOVERY_PORT = 7778
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var serverSocket: ServerSocket? = null
    private var clientSocket: Socket? = null
    private var clientWriter: PrintWriter? = null
    private val hostClients = CopyOnWriteArrayList<PrintWriter>()
    private var hostAcceptJob: Job? = null
    private var broadcastJob: Job? = null
    private var discoverJob: Job? = null
    private var clientReadJob: Job? = null

    private var multicastLock: WifiManager.MulticastLock? = null

    private val _discoveredRooms = MutableStateFlow<List<DiscoveredLanRoom>>(emptyList())
    val discoveredRooms: StateFlow<List<DiscoveredLanRoom>> = _discoveredRooms.asStateFlow()

    private val _activeLanRoom = MutableStateFlow<MatchRoom?>(null)
    val activeLanRoom: StateFlow<MatchRoom?> = _activeLanRoom.asStateFlow()

    private val _lanPlayers = MutableStateFlow<List<MatchPlayerState>>(emptyList())
    val lanPlayers: StateFlow<List<MatchPlayerState>> = _lanPlayers.asStateFlow()

    private val _lanEvents = MutableStateFlow<List<MatchEvent>>(emptyList())
    val lanEvents: StateFlow<List<MatchEvent>> = _lanEvents.asStateFlow()

    private val playerMap = ConcurrentHashMap<String, MatchPlayerState>()
    private val eventList = CopyOnWriteArrayList<MatchEvent>()
    private var eventCounter = 1L

    @Volatile var localIpAddress: String = findLocalIpv4()
        private set
    @Volatile var isHost: Boolean = false
        private set
    @Volatile var lanConnected: Boolean = false
        private set

    fun refreshLocalIp(): String {
        localIpAddress = findLocalIpv4()
        return localIpAddress
    }

    fun startDiscovery() {
        if (discoverJob?.isActive == true) return
        acquireMulticastLock()
        discoverJob = scope.launch {
            val found = mutableMapOf<String, DiscoveredLanRoom>()
            var socket: DatagramSocket? = null
            try {
                socket = DatagramSocket(UDP_DISCOVERY_PORT).apply {
                    reuseAddress = true
                    soTimeout = 1500
                    broadcast = true
                }
                val buf = ByteArray(1024)
                while (isActive) {
                    try {
                        val packet = DatagramPacket(buf, buf.size)
                        socket.receive(packet)
                        val msg = String(packet.data, 0, packet.length, Charsets.UTF_8)
                        val o = JSONObject(msg)
                        if (o.optString("type") == "STRIKEOPS_LAN_ROOM") {
                            val id = o.getString("id")
                            val ip = packet.address.hostAddress ?: o.optString("ip")
                            found[id] = DiscoveredLanRoom(
                                id = id,
                                roomCode = o.optString("code", "LAN"),
                                hostName = o.optString("host", "HOST"),
                                hostIp = ip,
                                port = o.optInt("port", TCP_PORT),
                                mapId = o.optString("mapId", "killhouse"),
                                mode = o.optString("mode", "TDM"),
                                scoreLimit = o.optInt("scoreLimit", 25),
                                playerCount = o.optInt("players", 1),
                                lastSeenMs = System.currentTimeMillis()
                            )
                        }
                    } catch (_: Exception) {
                        // Timeout expected for periodic prune
                    }
                    val now = System.currentTimeMillis()
                    found.entries.removeAll { now - it.value.lastSeenMs > 5000L }
                    _discoveredRooms.value = found.values.toList()
                }
            } catch (_: Exception) {
            } finally {
                socket?.close()
            }
        }
    }

    fun stopDiscovery() {
        discoverJob?.cancel()
        discoverJob = null
        releaseMulticastLock()
    }

    fun hostRoom(
        hostUid: String,
        hostName: String,
        operatorId: String,
        weaponId: String,
        camoId: String,
        mode: String,
        mapId: String,
        scoreLimit: Int
    ): MatchRoom {
        leaveRoom()
        refreshLocalIp()
        isHost = true
        val roomId = "lan_${System.currentTimeMillis()}"
        val code = localIpAddress.substringAfterLast('.').padStart(3, '0') + (10..99).random()
        val room = MatchRoom(
            id = roomId,
            hostUid = hostUid,
            roomCode = code,
            mode = if (mode == "FFA") "FFA" else "TDM",
            mapId = if (mapId == "crossfire") "crossfire" else "killhouse",
            status = "waiting",
            maxPlayers = 8L,
            memberUids = listOf(hostUid),
            scoreLimit = scoreLimit.toLong()
        )
        playerMap.clear()
        eventList.clear()
        playerMap[hostUid] = MatchPlayerState(
            playerUid = hostUid,
            displayName = hostName,
            team = "blue",
            operatorId = operatorId,
            weaponId = weaponId,
            camoId = camoId,
            z = 16.0,
            memberUids = listOf(hostUid)
        )
        _activeLanRoom.value = room
        _lanPlayers.value = playerMap.values.toList()
        lanConnected = true

        hostAcceptJob = scope.launch {
            try {
                serverSocket = ServerSocket(TCP_PORT).apply { reuseAddress = true }
                while (isActive) {
                    val sock = serverSocket?.accept() ?: break
                    handleIncomingClient(sock)
                }
            } catch (_: Exception) {
            }
        }

        broadcastJob = scope.launch {
            var udp: DatagramSocket? = null
            try {
                udp = DatagramSocket().apply { broadcast = true }
                val bcastAddr = InetAddress.getByName("255.255.255.255")
                while (isActive && _activeLanRoom.value?.status == "waiting") {
                    val r = _activeLanRoom.value ?: break
                    val json = JSONObject().apply {
                        put("type", "STRIKEOPS_LAN_ROOM")
                        put("id", r.id)
                        put("code", r.roomCode)
                        put("host", hostName)
                        put("ip", localIpAddress)
                        put("port", TCP_PORT)
                        put("mapId", r.mapId)
                        put("mode", r.mode)
                        put("scoreLimit", r.scoreLimit)
                        put("players", playerMap.size)
                    }.toString().toByteArray(Charsets.UTF_8)
                    try {
                        udp.send(DatagramPacket(json, json.size, bcastAddr, UDP_DISCOVERY_PORT))
                    } catch (_: Exception) {
                    }
                    delay(1100L)
                }
            } catch (_: Exception) {
            } finally {
                udp?.close()
            }
        }

        return room
    }

    private fun handleIncomingClient(sock: Socket) {
        scope.launch {
            try {
                val writer = PrintWriter(sock.getOutputStream(), true)
                val reader = BufferedReader(InputStreamReader(sock.getInputStream()))
                hostClients.add(writer)
                // Send current room snapshot
                _activeLanRoom.value?.let { r ->
                    writer.println(roomToJson(r))
                }
                while (isActive && !sock.isClosed) {
                    val line = reader.readLine() ?: break
                    processMessage(line, senderWriter = writer, relayToOthers = true)
                }
                hostClients.remove(writer)
                sock.close()
            } catch (_: Exception) {
            }
        }
    }

    fun joinRoom(
        hostIp: String,
        port: Int = TCP_PORT,
        playerUid: String,
        displayName: String,
        operatorId: String,
        weaponId: String,
        camoId: String,
        onError: (String) -> Unit
    ) {
        leaveRoom()
        isHost = false
        scope.launch {
            try {
                val sock = Socket(hostIp.trim(), port)
                clientSocket = sock
                val writer = PrintWriter(sock.getOutputStream(), true)
                clientWriter = writer
                val reader = BufferedReader(InputStreamReader(sock.getInputStream()))
                lanConnected = true

                // Send HELLO state immediately
                val hello = MatchPlayerState(
                    playerUid = playerUid,
                    displayName = displayName,
                    team = "red",
                    operatorId = operatorId,
                    weaponId = weaponId,
                    camoId = camoId,
                    z = -16.0,
                    yaw = 180.0
                )
                writer.println(stateToJson(hello))

                clientReadJob = scope.launch {
                    try {
                        while (isActive && !sock.isClosed) {
                            val line = reader.readLine() ?: break
                            processMessage(line, senderWriter = null, relayToOthers = false)
                        }
                    } catch (_: Exception) {
                    } finally {
                        lanConnected = false
                    }
                }
            } catch (e: Exception) {
                onError("Unable to connect to $hostIp:$port — verify both devices share Wi-Fi/Hotspot.")
            }
        }
    }

    fun startLanMatch() {
        val room = _activeLanRoom.value ?: return
        val active = room.copy(status = "active")
        _activeLanRoom.value = active
        val msg = JSONObject().apply {
            put("type", "START")
            put("roomId", room.id)
            put("mapId", room.mapId)
            put("mode", room.mode)
            put("scoreLimit", room.scoreLimit)
        }.toString()
        broadcastTcp(msg, exclude = null)
    }

    fun sendPlayerState(state: MatchPlayerState) {
        playerMap[state.playerUid] = state
        _lanPlayers.value = playerMap.values.toList()
        val msg = stateToJson(state)
        if (isHost) {
            broadcastTcp(msg, exclude = null)
        } else {
            scope.launch { try { clientWriter?.println(msg) } catch (_: Exception) {} }
        }
    }

    fun sendCombatEvent(event: MatchEvent) {
        val msg = eventToJson(event)
        if (isHost) {
            broadcastTcp(msg, exclude = null)
        } else {
            scope.launch { try { clientWriter?.println(msg) } catch (_: Exception) {} }
        }
    }

    fun sendScore(blue: Int, red: Int, finished: Boolean) {
        val cur = _activeLanRoom.value
        if (cur != null) {
            _activeLanRoom.value = cur.copy(
                blueScore = blue.toLong(),
                redScore = red.toLong(),
                status = if (finished) "finished" else "active"
            )
        }
        val msg = JSONObject().apply {
            put("type", "SCORE")
            put("blue", blue)
            put("red", red)
            put("finished", finished)
        }.toString()
        if (isHost) {
            broadcastTcp(msg, exclude = null)
        } else {
            scope.launch { try { clientWriter?.println(msg) } catch (_: Exception) {} }
        }
    }

    private fun processMessage(line: String, senderWriter: PrintWriter?, relayToOthers: Boolean) {
        try {
            val o = JSONObject(line)
            when (o.optString("type")) {
                "ROOM" -> {
                    _activeLanRoom.value = MatchRoom(
                        id = o.getString("id"),
                        hostUid = o.optString("hostUid"),
                        roomCode = o.optString("code"),
                        mode = o.optString("mode", "TDM"),
                        mapId = o.optString("mapId", "killhouse"),
                        status = o.optString("status", "waiting"),
                        maxPlayers = 8L,
                        scoreLimit = o.optLong("scoreLimit", 25L)
                    )
                }
                "START" -> {
                    val cur = _activeLanRoom.value
                    _activeLanRoom.value = (cur ?: MatchRoom(id = o.optString("roomId", "lan"))).copy(
                        mapId = o.optString("mapId", cur?.mapId ?: "killhouse"),
                        mode = o.optString("mode", cur?.mode ?: "TDM"),
                        scoreLimit = o.optLong("scoreLimit", cur?.scoreLimit ?: 25L),
                        status = "active"
                    )
                }
                "STATE" -> {
                    val uid = o.getString("uid")
                    val st = MatchPlayerState(
                        playerUid = uid,
                        displayName = o.optString("name", "SOLDIER"),
                        team = o.optString("team", "red"),
                        operatorId = o.optString("op", "ghost"),
                        weaponId = o.optString("wep", "m4_tac"),
                        camoId = o.optString("camo", "black"),
                        x = o.optDouble("x", 0.0),
                        y = o.optDouble("y", 0.0),
                        z = o.optDouble("z", 0.0),
                        yaw = o.optDouble("yaw", 0.0),
                        pitch = o.optDouble("pitch", 0.0),
                        hp = o.optLong("hp", 100L),
                        alive = o.optBoolean("alive", true),
                        crouching = o.optBoolean("crouch", false),
                        firing = o.optBoolean("fire", false),
                        kills = o.optLong("kills", 0L),
                        deaths = o.optLong("deaths", 0L)
                    )
                    playerMap[uid] = st
                    _lanPlayers.value = playerMap.values.toList()
                    if (isHost) {
                        val cur = _activeLanRoom.value
                        if (cur != null && uid !in cur.memberUids) {
                            _activeLanRoom.value = cur.copy(memberUids = cur.memberUids + uid)
                        }
                    }
                    if (relayToOthers) broadcastTcp(line, exclude = senderWriter)
                }
                "EVENT" -> {
                    val ev = MatchEvent(
                        id = "lan_evt_${eventCounter++}",
                        senderUid = o.optString("sender"),
                        targetUid = o.optString("target"),
                        eventType = o.optString("eventType", "hit"),
                        damage = o.optLong("damage", 0L),
                        headshot = o.optBoolean("hs", false),
                        weaponName = o.optString("weapon", "RIFLE"),
                        x = o.optDouble("x", 0.0),
                        y = o.optDouble("y", 0.0),
                        z = o.optDouble("z", 0.0)
                    )
                    eventList.add(0, ev)
                    if (eventList.size > 20) eventList.removeAt(eventList.lastIndex)
                    _lanEvents.value = eventList.toList()
                    if (relayToOthers) broadcastTcp(line, exclude = senderWriter)
                }
                "SCORE" -> {
                    val cur = _activeLanRoom.value
                    if (cur != null) {
                        _activeLanRoom.value = cur.copy(
                            blueScore = o.optLong("blue", cur.blueScore),
                            redScore = o.optLong("red", cur.redScore),
                            status = if (o.optBoolean("finished", false)) "finished" else "active"
                        )
                    }
                    if (relayToOthers) broadcastTcp(line, exclude = senderWriter)
                }
            }
        } catch (_: Exception) {
        }
    }

    private fun broadcastTcp(msg: String, exclude: PrintWriter?) {
        scope.launch {
            for (w in hostClients) {
                if (w === exclude) continue
                try { w.println(msg) } catch (_: Exception) { hostClients.remove(w) }
            }
        }
    }

    fun leaveRoom() {
        hostAcceptJob?.cancel()
        broadcastJob?.cancel()
        clientReadJob?.cancel()
        try { serverSocket?.close() } catch (_: Exception) {}
        try { clientSocket?.close() } catch (_: Exception) {}
        serverSocket = null
        clientSocket = null
        clientWriter = null
        hostClients.clear()
        playerMap.clear()
        eventList.clear()
        _activeLanRoom.value = null
        _lanPlayers.value = emptyList()
        _lanEvents.value = emptyList()
        lanConnected = false
    }

    fun release() {
        stopDiscovery()
        leaveRoom()
    }

    private fun roomToJson(r: MatchRoom) = JSONObject().apply {
        put("type", "ROOM")
        put("id", r.id)
        put("hostUid", r.hostUid)
        put("code", r.roomCode)
        put("mode", r.mode)
        put("mapId", r.mapId)
        put("status", r.status)
        put("scoreLimit", r.scoreLimit)
    }.toString()

    private fun stateToJson(s: MatchPlayerState) = JSONObject().apply {
        put("type", "STATE")
        put("uid", s.playerUid)
        put("name", s.displayName)
        put("team", s.team)
        put("op", s.operatorId)
        put("wep", s.weaponId)
        put("camo", s.camoId)
        put("x", s.x)
        put("y", s.y)
        put("z", s.z)
        put("yaw", s.yaw)
        put("pitch", s.pitch)
        put("hp", s.hp)
        put("alive", s.alive)
        put("crouch", s.crouching)
        put("fire", s.firing)
        put("kills", s.kills)
        put("deaths", s.deaths)
    }.toString()

    private fun eventToJson(e: MatchEvent) = JSONObject().apply {
        put("type", "EVENT")
        put("sender", e.senderUid)
        put("target", e.targetUid)
        put("eventType", e.eventType)
        put("damage", e.damage)
        put("hs", e.headshot)
        put("weapon", e.weaponName)
        put("x", e.x)
        put("y", e.y)
        put("z", e.z)
    }.toString()

    private fun findLocalIpv4(): String {
        try {
            val ifaces = NetworkInterface.getNetworkInterfaces()
            while (ifaces.hasMoreElements()) {
                val iface = ifaces.nextElement()
                if (!iface.isUp || iface.isLoopback) continue
                val addrs = iface.inetAddresses
                while (addrs.hasMoreElements()) {
                    val a = addrs.nextElement()
                    if (a is Inet4Address && !a.isLoopbackAddress) {
                        return a.hostAddress ?: continue
                    }
                }
            }
        } catch (_: Exception) {}
        return "127.0.0.1"
    }

    private fun acquireMulticastLock() {
        try {
            val wm = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
            multicastLock = wm?.createMulticastLock("strikeops_lan")?.apply {
                setReferenceCounted(false)
                acquire()
            }
        } catch (_: Exception) {}
    }

    private fun releaseMulticastLock() {
        try { multicastLock?.release() } catch (_: Exception) {}
        multicastLock = null
    }
}
