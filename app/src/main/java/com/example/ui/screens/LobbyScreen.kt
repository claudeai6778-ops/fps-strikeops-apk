package com.example.ui.screens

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import com.example.R
import com.example.data.GameCatalog
import com.example.data.LoadoutConfig
import com.example.data.UserProfile
import com.example.ui.components.TacticalButton
import com.example.ui.components.TacticalCard
import com.example.ui.components.WeaponStatBar
import com.example.ui.theme.BarlowCondensedFamily
import com.example.ui.theme.ChakraPetchFamily
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SteelOutline
import com.example.ui.theme.TacticalCyan
import com.example.ui.theme.TacticalEmerald
import com.example.ui.theme.TacticalGold
import com.example.ui.theme.TacticalGoldBright
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun LobbyScreen(
    profile: UserProfile,
    loadout: LoadoutConfig,
    isOnline: Boolean,
    onMultiplayer: () -> Unit,
    onDeployNow: () -> Unit,
    onLoadout: () -> Unit,
    onOperators: () -> Unit,
    onSettings: () -> Unit,
    onSignOut: () -> Unit
) {
    val operator = GameCatalog.operatorById(profile.selectedOperatorId)
    val weaponStats = GameCatalog.computeStats(loadout, useSecondary = false)
    val kd = if (profile.deaths == 0L) profile.kills.toFloat() else profile.kills.toFloat() / profile.deaths.toFloat()

    Box(modifier = Modifier.fillMaxSize().background(ObsidianBg)) {
        Image(
            painter = painterResource(id = R.drawable.img_lobby_backdrop),
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xBB080B10), Color(0x44080B10), Color(0xDD080B10))
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(horizontal = 18.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // ---- TOP COMMAND BAR ----
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color(0xBB10161F))
                        .border(1.dp, SteelOutline, RoundedCornerShape(6.dp))
                        .clickable { onOperators() }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Image(
                        painter = painterResource(id = operator.portraitRes),
                        contentDescription = operator.name,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .border(1.5.dp, TacticalGold, CircleShape),
                        contentScale = ContentScale.Crop
                    )
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = profile.callsign,
                                color = TextPrimary,
                                fontFamily = ChakraPetchFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                letterSpacing = 1.sp
                            )
                            Spacer(Modifier.width(8.dp))
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(TacticalGold)
                                    .padding(horizontal = 5.dp, vertical = 1.dp)
                            ) {
                                Text(
                                    text = "LV ${profile.level}",
                                    color = ObsidianBg,
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 9.sp
                                )
                            }
                        }
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "K/D ${"%.2f".format(kd)}  •  ${profile.kills} KILLS  •  ${profile.wins} WINS",
                            color = TacticalCyan,
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 10.sp
                        )
                    }
                }

                // Right top icons + Online/Offline status pill
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val statusColor = if (isOnline) TacticalEmerald else TacticalCyan
                    Row(
                        modifier = Modifier
                            .padding(end = 10.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(statusColor.copy(alpha = 0.16f))
                            .border(1.dp, statusColor.copy(alpha = 0.7f), RoundedCornerShape(4.dp))
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (isOnline) Icons.Default.Wifi else Icons.Default.WifiOff,
                            contentDescription = null,
                            tint = statusColor,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = if (isOnline) "ONLINE" else "OFFLINE",
                            color = statusColor,
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 9.sp,
                            letterSpacing = 0.8.sp
                        )
                    }
                    Text(
                        text = "STRIKE OPS",
                        color = TacticalGold,
                        fontFamily = ChakraPetchFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        letterSpacing = 2.sp,
                        modifier = Modifier.padding(end = 6.dp)
                    )
                    IconButton(
                        onClick = onSettings,
                        modifier = Modifier.testTag("lobby_settings_button")
                    ) {
                        Icon(Icons.Default.Settings, contentDescription = "Settings", tint = TextPrimary)
                    }
                    IconButton(
                        onClick = onSignOut,
                        modifier = Modifier.testTag("lobby_sign_out_button")
                    ) {
                        Icon(
                            imageVector = if (isOnline) Icons.AutoMirrored.Filled.Logout else Icons.AutoMirrored.Filled.Login,
                            contentDescription = if (isOnline) "Sign Out" else "Sign In for Online Mode",
                            tint = if (isOnline) TextSecondary else TacticalGold
                        )
                    }
                }
            }

            // ---- MAIN HERO ROW ----
            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // LEFT: Active Operator Card
                Box(
                    modifier = Modifier
                        .weight(1.1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(10.dp))
                        .border(1.5.dp, Color(0x66FFB800), RoundedCornerShape(10.dp))
                        .clickable { onOperators() }
                ) {
                    Image(
                        painter = painterResource(id = operator.portraitRes),
                        contentDescription = operator.name,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color.Transparent, Color(0x22000000), Color(0xEE080B10))
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(12.dp)
                    ) {
                        Text(
                            text = operator.role,
                            color = TacticalGold,
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            letterSpacing = 1.sp
                        )
                        Text(
                            text = operator.name,
                            color = TextPrimary,
                            fontFamily = ChakraPetchFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 24.sp,
                            letterSpacing = 1.5.sp
                        )
                    }
                }

                // CENTER: Equipped Weapon Loadout Snapshot
                TacticalCard(
                    modifier = Modifier
                        .weight(1.2f)
                        .fillMaxHeight()
                        .clickable { onLoadout() }
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "EQUIPPED LOADOUT",
                                    color = TacticalGold,
                                    fontFamily = JetBrainsMonoFamily,
                                    fontSize = 9.sp,
                                    letterSpacing = 1.2.sp
                                )
                                Text(
                                    text = weaponStats.base.name,
                                    color = TextPrimary,
                                    fontFamily = ChakraPetchFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 20.sp
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(Color(0x33FFB800))
                                    .border(1.dp, TacticalGold, RoundedCornerShape(4.dp))
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Tune, contentDescription = null, tint = TacticalGold, modifier = Modifier.size(13.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = "GUNSMITH",
                                        color = TacticalGold,
                                        fontFamily = BarlowCondensedFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp
                                    )
                                }
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            WeaponStatBar("DAMAGE", weaponStats.damage)
                            WeaponStatBar("FIRE RATE", weaponStats.fireRate)
                            WeaponStatBar("ACCURACY", weaponStats.accuracy)
                            WeaponStatBar("MOBILITY", weaponStats.mobility)
                        }

                        // Map quick preview strip
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .border(1.dp, SteelOutline, RoundedCornerShape(6.dp)),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.img_map_killhouse),
                                contentDescription = "Killhouse Map",
                                modifier = Modifier.width(86.dp).fillMaxHeight(),
                                contentScale = ContentScale.Crop
                            )
                            Column(modifier = Modifier.padding(horizontal = 10.dp)) {
                                Text(
                                    text = "FEATURED: KILLHOUSE",
                                    color = TextPrimary,
                                    fontFamily = BarlowCondensedFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    letterSpacing = 0.8.sp
                                )
                                Text(
                                    text = "4v4 TDM • CROSSFIRE AVAILABLE",
                                    color = TextSecondary,
                                    fontFamily = JetBrainsMonoFamily,
                                    fontSize = 9.sp
                                )
                            }
                        }
                    }
                }

                // RIGHT: Classic CODM Action Dock
                Column(
                    modifier = Modifier
                        .weight(1.0f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically)
                ) {
                    // Giant Primary MULTIPLAYER CTA
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(74.dp)
                            .clip(CutCornerShape(topStart = 14.dp, bottomEnd = 14.dp, topEnd = 3.dp, bottomStart = 3.dp))
                            .background(Brush.horizontalGradient(listOf(TacticalGold, TacticalGoldBright)))
                            .border(
                                1.5.dp,
                                Color(0xFFFFE57F),
                                CutCornerShape(topStart = 14.dp, bottomEnd = 14.dp, topEnd = 3.dp, bottomStart = 3.dp)
                            )
                            .clickable { onMultiplayer() }
                            .testTag("lobby_multiplayer_button")
                            .padding(horizontal = 16.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text(
                                    text = "MULTIPLAYER",
                                    color = ObsidianBg,
                                    fontFamily = ChakraPetchFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 22.sp,
                                    letterSpacing = 1.5.sp
                                )
                                Text(
                                    text = if (isOnline) "CLOUD + LAN MULTIPLAYER" else "OFFLINE WI-FI LAN MULTIPLAYER",
                                    color = Color(0xCC0A0D12),
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 9.sp
                                )
                            }
                            Icon(Icons.Default.Groups, contentDescription = null, tint = ObsidianBg, modifier = Modifier.size(30.dp))
                        }
                    }

                    TacticalButton(
                        text = "DEPLOY NOW (BOTS)",
                        icon = Icons.Default.PlayArrow,
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "lobby_deploy_button",
                        onClick = onDeployNow
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TacticalButton(
                            text = "LOADOUT",
                            icon = Icons.Default.Build,
                            modifier = Modifier.weight(1f),
                            testTag = "lobby_loadout_button",
                            onClick = onLoadout
                        )
                        TacticalButton(
                            text = "OPS",
                            icon = Icons.Default.Person,
                            modifier = Modifier.weight(0.85f),
                            testTag = "lobby_operators_button",
                            onClick = onOperators
                        )
                    }
                }
            }
        }
    }
}
