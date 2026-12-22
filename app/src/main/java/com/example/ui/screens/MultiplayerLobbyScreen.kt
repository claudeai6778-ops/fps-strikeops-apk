package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.WifiFind
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.GameCatalog
import com.example.data.MatchPlayerState
import com.example.data.MatchRoom
import com.example.data.UiState
import com.example.network.DiscoveredLanRoom
import com.example.network.LanMultiplayerEngine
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
import com.example.ui.theme.TacticalEmerald
import com.example.ui.theme.TacticalGold
import com.example.ui.theme.TeamBlue
import com.example.ui.theme.TeamRed
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun MultiplayerLobbyScreen(
    localUid: String,
    isOnlineMode: Boolean,
    preferLan: Boolean,
    hostIp: String,
    waitingMatchesState: UiState<List<MatchRoom>>,
    discoveredLanRooms: List<DiscoveredLanRoom>,
    activeRoom: MatchRoom?,
    roomPlayers: List<MatchPlayerState>,
    onToggleLanMode: (Boolean) -> Unit,
    onCreateOnlineRoom: (mode: String, mapId: String, scoreLimit: Int) -> Unit,
    onJoinOnlineRoom: (matchId: String) -> Unit,
    onJoinOnlineByCode: (code: String) -> Unit,
    onCreateLanRoom: (mode: String, mapId: String, scoreLimit: Int) -> Unit,
    onJoinLanRoom: (hostIp: String, port: Int) -> Unit,
    onStartRoom: () -> Unit,
    onLeaveRoom: () -> Unit,
    onInstantDeploy: (mapId: String, mode: String) -> Unit,
    onBack: () -> Unit
) {
    val usingLan = preferLan || !isOnlineMode

    BackHandler {
        if (activeRoom != null) onLeaveRoom() else onBack()
    }

    var selectedMap by remember { mutableStateOf("killhouse") }
    var selectedMode by remember { mutableStateOf("TDM") }
    var scoreLimit by remember { mutableIntStateOf(25) }
    var roomCodeInput by remember { mutableStateOf("") }
    var hostIpInput by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF0E131B), ObsidianBg)))
            .safeDrawingPadding()
    ) {
        TacticalTopBar(
            title = if (activeRoom != null) {
                if (usingLan) "LAN LOBBY • ${activeRoom.roomCode}" else "CLOUD LOBBY • ${activeRoom.roomCode}"
            } else {
                if (usingLan) "OFFLINE WI-FI LAN" else "ONLINE MULTIPLAYER"
            },
            subtitle = if (activeRoom != null) {
                if (usingLan) "SHARE IP $hostIp WITH FRIENDS ON SAME WI-FI / HOTSPOT" else "SHARE ROOM CODE WITH FRIENDS OR START WITH BOTS"
            } else {
                if (usingLan) "ZERO-INTERNET LOCAL MULTIPLAYER • SAME WI-FI OR HOTSPOT" else "LIVE CLOUD ROOMS & REAL-TIME 4v4 COMBAT"
            },
            onBack = { if (activeRoom != null) onLeaveRoom() else onBack() },
            trailing = {
                if (activeRoom == null) {
                    // Online Cloud vs Offline LAN mode switch
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(SteelSurfaceHigh)
                            .border(1.dp, SteelOutline, RoundedCornerShape(6.dp))
                            .padding(3.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        val cloudSelected = !usingLan && isOnlineMode
                        Row(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(4.dp))
                                .background(if (cloudSelected) TacticalGold else Color.Transparent)
                                .clickable(enabled = isOnlineMode) { onToggleLanMode(false) }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                                .testTag("mp_mode_cloud_tab"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Default.Cloud,
                                contentDescription = "Online Cloud",
                                tint = when {
                                    cloudSelected -> ObsidianBg
                                    isOnlineMode -> TextPrimary
                                    else -> TextSecondary.copy(alpha = 0.4f)
                                },
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "CLOUD",
                                color = when {
                                    cloudSelected -> ObsidianBg
                                    isOnlineMode -> TextPrimary
                                    else -> TextSecondary.copy(alpha = 0.4f)
                                },
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp
                            )
                        }
                        Row(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(4.dp))
                                .background(if (usingLan) TacticalCyan else Color.Transparent)
                                .clickable { onToggleLanMode(true) }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                                .testTag("mp_mode_lan_tab"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Default.Wifi,
                                contentDescription = "Offline LAN",
                                tint = if (usingLan) ObsidianBg else TextPrimary,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "WI-FI LAN",
                                color = if (usingLan) ObsidianBg else TextPrimary,
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp
                            )
                        }
                    }
                }
            }
        )

        if (activeRoom != null) {
            // ---- WAITING ROOM ROSTER VIEW ----
            val map = GameCatalog.mapById(activeRoom.mapId)
            val isHost = activeRoom.hostUid == localUid
            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Left: Map Card + Launch
                Column(
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .border(1.5.dp, if (usingLan) TacticalCyan else TacticalGold, RoundedCornerShape(10.dp))
                    ) {
                        Image(
                            painter = painterResource(id = map.bannerRes),
                            contentDescription = map.name,
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                        Box(
                            modifier = Modifier.fillMaxSize()
                                .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xEE080B10))))
                        )
                        Column(modifier = Modifier.align(Alignment.BottomStart).padding(14.dp)) {
                            if (usingLan && isHost) {
                                Box(
                                    modifier = Modifier
                                        .padding(bottom = 6.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(TacticalCyan.copy(alpha = 0.2f))
                                        .border(1.dp, TacticalCyan, RoundedCornerShape(4.dp))
                                        .padding(horizontal = 8.dp, vertical = 3.dp)
                                ) {
                                    Text(
                                        text = "HOST IP: $hostIp",
                                        color = TacticalCyan,
                                        fontFamily = JetBrainsMonoFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp
                                    )
                                }
                            }
                            Text(
                                text = "ROOM CODE: ${activeRoom.roomCode}",
                                color = TacticalGold,
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp
                            )
                            Text(
                                text = "${map.name}  •  ${activeRoom.mode}  •  FIRST TO ${activeRoom.scoreLimit}",
                                color = TextPrimary,
                                fontFamily = ChakraPetchFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        TacticalButton(
                            text = "LEAVE",
                            modifier = Modifier.weight(0.55f),
                            testTag = "leave_room_button",
                            onClick = onLeaveRoom
                        )
                        if (isHost) {
                            TacticalButton(
                                text = "START MATCH",
                                icon = Icons.Default.PlayArrow,
                                accent = true,
                                testTag = "start_multiplayer_match_button",
                                modifier = Modifier.weight(1f),
                                onClick = onStartRoom
                            )
                        } else {
                            TacticalButton(
                                text = "WAITING FOR HOST...",
                                enabled = false,
                                modifier = Modifier.weight(1f),
                                onClick = {}
                            )
                        }
                    }
                }

                // Right: Live Player Roster
                TacticalCard(modifier = Modifier.weight(1.1f).fillMaxHeight()) {
                    Column(modifier = Modifier.fillMaxSize().padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "SQUAD ROSTER (${roomPlayers.size}/${activeRoom.maxPlayers})",
                                color = if (usingLan) TacticalCyan else TacticalGold,
                                fontFamily = BarlowCondensedFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                letterSpacing = 1.sp
                            )
                            Text(
                                text = "BOTS FILL EMPTY SLOTS",
                                color = TacticalGold,
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 9.sp
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(roomPlayers, key = { it.playerUid.ifBlank { it.id } }) { p ->
                                val op = GameCatalog.operatorById(p.operatorId)
                                val teamColor = if (p.team == "red") TeamRed else TeamBlue
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(SteelSurfaceHigh)
                                        .border(1.dp, teamColor.copy(alpha = 0.55f), RoundedCornerShape(6.dp))
                                        .padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Box(
                                            modifier = Modifier
                                                .size(10.dp)
                                                .clip(RoundedCornerShape(2.dp))
                                                .background(teamColor)
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Column {
                                            Text(
                                                text = p.displayName + if (p.playerUid == activeRoom.hostUid) "  [HOST]" else "",
                                                color = TextPrimary,
                                                fontFamily = ChakraPetchFamily,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 14.sp
                                            )
                                            Text(
                                                text = "${op.name} • ${GameCatalog.weaponById(p.weaponId).name}",
                                                color = TextSecondary,
                                                fontFamily = JetBrainsMonoFamily,
                                                fontSize = 10.sp
                                            )
                                        }
                                    }
                                    Text(
                                        text = "READY",
                                        color = TacticalEmerald,
                                        fontFamily = JetBrainsMonoFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 10.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }
        } else {
            // ---- LOBBY BROWSER & CREATE ROOM VIEW ----
            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // LEFT: Host / Quick Match Setup
                Column(
                    modifier = Modifier.weight(1.05f).fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "SELECT MAP",
                        color = TacticalGold,
                        fontFamily = BarlowCondensedFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        letterSpacing = 1.sp
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        for (m in GameCatalog.maps) {
                            val active = selectedMap == m.id
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(72.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .border(if (active) 2.dp else 1.dp, if (active) TacticalGold else SteelOutline, RoundedCornerShape(6.dp))
                                    .clickable { selectedMap = m.id }
                            ) {
                                Image(
                                    painter = painterResource(id = m.bannerRes),
                                    contentDescription = m.name,
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Crop
                                )
                                Box(
                                    modifier = Modifier.fillMaxSize()
                                        .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xCC000000))))
                                )
                                Text(
                                    text = m.name,
                                    color = if (active) TacticalGold else TextPrimary,
                                    fontFamily = ChakraPetchFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    modifier = Modifier.align(Alignment.BottomStart).padding(8.dp)
                                )
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        for (mode in listOf("TDM", "FFA")) {
                            val active = selectedMode == mode
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .height(40.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(if (active) TacticalGold else SteelSurfaceHigh)
                                    .clickable { selectedMode = mode },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (mode == "TDM") "TEAM DEATHMATCH" else "FREE FOR ALL",
                                    color = if (active) ObsidianBg else TextPrimary,
                                    fontFamily = BarlowCondensedFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                )
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("SCORE LIMIT:", color = TextSecondary, fontFamily = JetBrainsMonoFamily, fontSize = 10.sp)
                        for (lim in listOf(15, 25, 40)) {
                            val active = scoreLimit == lim
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(if (active) Color(0x44FFB800) else SteelSurfaceHigh)
                                    .border(1.dp, if (active) TacticalGold else SteelOutline, RoundedCornerShape(4.dp))
                                    .clickable { scoreLimit = lim }
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("$lim", color = if (active) TacticalGold else TextPrimary, fontFamily = JetBrainsMonoFamily, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    Spacer(Modifier.weight(1f))

                    TacticalButton(
                        text = if (usingLan) "HOST LAN ROOM" else "CREATE CLOUD ROOM",
                        icon = if (usingLan) Icons.Default.Wifi else Icons.Default.Add,
                        accent = true,
                        testTag = "create_room_button",
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            if (usingLan) {
                                onCreateLanRoom(selectedMode, selectedMap, scoreLimit)
                            } else {
                                onCreateOnlineRoom(selectedMode, selectedMap, scoreLimit)
                            }
                        }
                    )
                    TacticalButton(
                        text = "QUICK PLAY WITH BOTS",
                        icon = Icons.Default.PlayArrow,
                        testTag = "quick_play_bots_button",
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { onInstantDeploy(selectedMap, selectedMode) }
                    )
                }

                // RIGHT: Open Lobbies (Cloud OR Local Wi-Fi LAN)
                TacticalCard(modifier = Modifier.weight(1.1f).fillMaxHeight()) {
                    Column(modifier = Modifier.fillMaxSize().padding(12.dp)) {
                        if (usingLan) {
                            // Local IP Banner
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(5.dp))
                                    .background(TacticalCyan.copy(alpha = 0.14f))
                                    .border(1.dp, TacticalCyan.copy(alpha = 0.6f), RoundedCornerShape(5.dp))
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "YOUR IP: $hostIp",
                                    color = TacticalCyan,
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp
                                )
                                Text(
                                    text = if (isOnlineMode) "LOCAL WI-FI MODE" else "OFFLINE • SIGN IN FOR CLOUD",
                                    color = TextSecondary,
                                    fontFamily = JetBrainsMonoFamily,
                                    fontSize = 9.sp
                                )
                            }
                            Spacer(Modifier.height(8.dp))

                            // Manual Host IP Join Row
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = hostIpInput,
                                    onValueChange = { hostIpInput = it.trim().take(21) },
                                    placeholder = { Text("HOST IP (e.g. 192.168.43.1)", fontFamily = JetBrainsMonoFamily, fontSize = 11.sp) },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f).testTag("lan_host_ip_input"),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = TacticalCyan,
                                        unfocusedBorderColor = SteelOutline,
                                        focusedTextColor = TextPrimary,
                                        unfocusedTextColor = TextPrimary
                                    )
                                )
                                TacticalButton(
                                    text = "JOIN",
                                    testTag = "lan_join_ip_button",
                                    onClick = { onJoinLanRoom(hostIpInput, LanMultiplayerEngine.TCP_PORT) }
                                )
                            }

                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = "DISCOVERED WI-FI / HOTSPOT ROOMS",
                                color = TacticalCyan,
                                fontFamily = BarlowCondensedFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                letterSpacing = 1.sp
                            )
                            Spacer(Modifier.height(6.dp))

                            if (discoveredLanRooms.isEmpty()) {
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Icon(Icons.Default.WifiFind, contentDescription = null, tint = TacticalCyan, modifier = Modifier.size(34.dp))
                                        Spacer(Modifier.height(6.dp))
                                        Text("Scanning local Wi-Fi / hotspot...", color = TextPrimary, fontFamily = ChakraPetchFamily, fontSize = 14.sp)
                                        Text("Host a room or enter your friend's IP above.", color = TextSecondary, fontFamily = InterFamily, fontSize = 11.sp)
                                    }
                                }
                            } else {
                                LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    items(discoveredLanRooms, key = { it.id }) { room ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(SteelSurfaceHigh)
                                                .border(1.dp, TacticalCyan.copy(alpha = 0.55f), RoundedCornerShape(6.dp))
                                                .clickable { onJoinLanRoom(room.hostIp, room.port) }
                                                .padding(10.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column {
                                                Text(
                                                    text = "${room.hostName} • ${GameCatalog.mapById(room.mapId).name} (${room.mode})",
                                                    color = TextPrimary,
                                                    fontFamily = ChakraPetchFamily,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 13.sp
                                                )
                                                Text(
                                                    text = "${room.hostIp} • ${room.playerCount} PLAYER(S) • CODE ${room.roomCode}",
                                                    color = TacticalCyan,
                                                    fontFamily = JetBrainsMonoFamily,
                                                    fontSize = 10.sp
                                                )
                                            }
                                            Text(
                                                text = "JOIN",
                                                color = TacticalGold,
                                                fontFamily = BarlowCondensedFamily,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 15.sp
                                            )
                                        }
                                    }
                                }
                            }
                        } else {
                            // Cloud Online Room Code Join
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = roomCodeInput,
                                    onValueChange = { roomCodeInput = it.uppercase().take(6) },
                                    placeholder = { Text("ROOM CODE", fontFamily = JetBrainsMonoFamily, fontSize = 12.sp) },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f).testTag("cloud_room_code_input"),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = TacticalGold,
                                        unfocusedBorderColor = SteelOutline,
                                        focusedTextColor = TextPrimary,
                                        unfocusedTextColor = TextPrimary
                                    )
                                )
                                TacticalButton(
                                    text = "JOIN",
                                    testTag = "cloud_join_code_button",
                                    onClick = { onJoinOnlineByCode(roomCodeInput) }
                                )
                            }

                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = "OPEN CLOUD MULTIPLAYER LOBBIES",
                                color = TacticalGold,
                                fontFamily = BarlowCondensedFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                letterSpacing = 1.sp
                            )
                            Spacer(Modifier.height(6.dp))

                            when (waitingMatchesState) {
                                is UiState.Loading -> {
                                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                        CircularProgressIndicator(color = TacticalGold, modifier = Modifier.size(26.dp))
                                    }
                                }
                                is UiState.Error -> {
                                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                        Text(waitingMatchesState.message, color = TeamRed, fontFamily = InterFamily, fontSize = 12.sp)
                                    }
                                }
                                is UiState.Success -> {
                                    if (waitingMatchesState.data.isEmpty()) {
                                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                                Icon(Icons.Default.Groups, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(34.dp))
                                                Spacer(Modifier.height(6.dp))
                                                Text("No open cloud rooms yet", color = TextPrimary, fontFamily = ChakraPetchFamily, fontSize = 14.sp)
                                                Text("Create a room, switch to Wi-Fi LAN, or play Bots.", color = TextSecondary, fontFamily = InterFamily, fontSize = 11.sp)
                                            }
                                        }
                                    } else {
                                        LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            items(waitingMatchesState.data, key = { it.id }) { room ->
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .clip(RoundedCornerShape(6.dp))
                                                        .background(SteelSurfaceHigh)
                                                        .border(1.dp, SteelOutline, RoundedCornerShape(6.dp))
                                                        .clickable { onJoinOnlineRoom(room.id) }
                                                        .padding(10.dp),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Column {
                                                        Text(
                                                            text = "${GameCatalog.mapById(room.mapId).name}  •  ${room.mode}",
                                                            color = TextPrimary,
                                                            fontFamily = ChakraPetchFamily,
                                                            fontWeight = FontWeight.Bold,
                                                            fontSize = 14.sp
                                                        )
                                                        Text(
                                                            text = "CODE ${room.roomCode}  •  ${room.memberUids.size}/${room.maxPlayers} PLAYERS",
                                                            color = TacticalCyan,
                                                            fontFamily = JetBrainsMonoFamily,
                                                            fontSize = 10.sp
                                                        )
                                                    }
                                                    Text(
                                                        text = "JOIN",
                                                        color = TacticalGold,
                                                        fontFamily = BarlowCondensedFamily,
                                                        fontWeight = FontWeight.Bold,
                                                        fontSize = 15.sp
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
