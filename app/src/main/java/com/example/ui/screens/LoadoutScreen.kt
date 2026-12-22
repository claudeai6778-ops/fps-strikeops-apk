package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AttachmentDef
import com.example.data.AttachmentSlot
import com.example.data.GameCatalog
import com.example.data.LoadoutConfig
import com.example.data.WeaponCategory
import com.example.game.WeaponPreview3D
import com.example.ui.components.TacticalButton
import com.example.ui.components.TacticalCard
import com.example.ui.components.TacticalTopBar
import com.example.ui.components.WeaponStatBar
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

@Composable
fun LoadoutScreen(
    loadouts: List<LoadoutConfig>,
    activeSlot: Int,
    onSelectSlot: (Int) -> Unit,
    onSaveLoadout: (LoadoutConfig) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    var selectedSlot by remember(activeSlot) { mutableIntStateOf(activeSlot.coerceIn(0, 4)) }
    val slotLoadout = loadouts.firstOrNull { it.slotIndex.toInt() == selectedSlot }
        ?: GameCatalog.defaultLoadouts().getOrElse(selectedSlot) { LoadoutConfig(slotIndex = selectedSlot.toLong()) }
    var draft by remember(selectedSlot, slotLoadout.primaryWeaponId, slotLoadout.updatedAt) {
        mutableStateOf(slotLoadout)
    }

    var selectedTab by remember { mutableStateOf(AttachmentSlot.OPTIC) }
    var showingWeapons by remember { mutableStateOf(false) }

    val baseSpec = GameCatalog.weaponById(draft.primaryWeaponId)
    val computed = remember(draft) { GameCatalog.computeStats(draft, useSecondary = false) }
    val primaryWeapons = remember { GameCatalog.weapons.filter { it.category != WeaponCategory.PISTOL } }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(listOf(Color(0xFF0D1219), ObsidianBg))
            )
            .safeDrawingPadding()
    ) {
        TacticalTopBar(
            title = "GUNSMITH LOADOUT",
            subtitle = "${baseSpec.name} • DRAG 3D PREVIEW TO INSPECT",
            onBack = onBack,
            trailing = {
                TacticalButton(
                    text = "EQUIP & SAVE",
                    icon = Icons.Default.Save,
                    accent = true,
                    testTag = "save_loadout_button",
                    onClick = {
                        onSelectSlot(selectedSlot)
                        onSaveLoadout(draft)
                    }
                )
            }
        )

        // Loadout Slots Row (1 - 5)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp)
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            for (i in 0 until 5) {
                val active = selectedSlot == i
                val item = loadouts.firstOrNull { it.slotIndex.toInt() == i }
                Box(
                    modifier = Modifier
                        .height(34.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(if (active) Color(0x33FFB800) else SteelSurfaceHigh)
                        .border(1.dp, if (active) TacticalGold else SteelOutline, RoundedCornerShape(4.dp))
                        .clickable {
                            selectedSlot = i
                            onSelectSlot(i)
                        }
                        .padding(horizontal = 14.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = item?.name ?: "LOADOUT ${i + 1}",
                        color = if (active) TacticalGold else TextSecondary,
                        fontFamily = BarlowCondensedFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        letterSpacing = 1.sp
                    )
                }
            }
        }

        // Main Split: Left 3D Turntable + Stats | Right Attachments/Weapon Selector
        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // LEFT: Live 3D Weapon Preview + Stat Bars
            Column(
                modifier = Modifier
                    .weight(1.25f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .border(1.dp, Color(0x55FFB800), RoundedCornerShape(8.dp))
                ) {
                    WeaponPreview3D(
                        stats = computed,
                        modifier = Modifier.fillMaxSize()
                    )
                    // Weapon Name Overlay
                    Column(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(10.dp)
                    ) {
                        Text(
                            text = baseSpec.category.label,
                            color = TacticalCyan,
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 10.sp
                        )
                        Text(
                            text = baseSpec.name,
                            color = TextPrimary,
                            fontFamily = ChakraPetchFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp
                        )
                    }
                    // Toggle Weapons vs Attachments
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(10.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(if (showingWeapons) TacticalGold else Color(0xCC1B2330))
                            .border(1.dp, TacticalGold, RoundedCornerShape(4.dp))
                            .clickable { showingWeapons = !showingWeapons }
                            .testTag("toggle_weapon_picker_button")
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = if (showingWeapons) "ATTACHMENTS" else "CHANGE GUN",
                            color = if (showingWeapons) ObsidianBg else TacticalGold,
                            fontFamily = BarlowCondensedFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        )
                    }
                    // Bottom hint
                    Text(
                        text = "MAG ${computed.magSize}  •  RLD ${"%.1f".format(computed.reloadSeconds)}s  •  ${if (computed.suppressed) "SUPPRESSED" else "LOUD"}",
                        color = TextSecondary,
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 10.sp,
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(10.dp)
                    )
                }

                // Live Stats Card with deltas vs base gun
                TacticalCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            WeaponStatBar("DAMAGE", computed.damage, computed.damage - baseSpec.damage)
                            WeaponStatBar("FIRE RATE", computed.fireRate, computed.fireRate - baseSpec.fireRate)
                            WeaponStatBar("ACCURACY", computed.accuracy, computed.accuracy - baseSpec.accuracy)
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            WeaponStatBar("MOBILITY", computed.mobility, computed.mobility - baseSpec.mobility)
                            WeaponStatBar("RANGE", computed.range, computed.range - baseSpec.range)
                            WeaponStatBar("CONTROL", computed.control, computed.control - baseSpec.control)
                        }
                    }
                }
            }

            // RIGHT: Weapon Selector OR Attachment Slot Picker
            Column(
                modifier = Modifier
                    .weight(1.0f)
                    .fillMaxHeight()
            ) {
                if (showingWeapons) {
                    Text(
                        text = "SELECT PRIMARY WEAPON",
                        color = TacticalGold,
                        fontFamily = BarlowCondensedFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        letterSpacing = 1.sp,
                        modifier = Modifier.padding(bottom = 6.dp)
                    )
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(primaryWeapons, key = { it.id }) { wep ->
                            val selected = draft.primaryWeaponId == wep.id
                            TacticalCard(
                                selected = selected,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        draft = draft.copy(
                                            primaryWeaponId = wep.id,
                                            name = wep.name.take(20)
                                        )
                                        showingWeapons = false
                                    }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text(
                                            text = wep.category.label,
                                            color = TacticalCyan,
                                            fontFamily = JetBrainsMonoFamily,
                                            fontSize = 9.sp
                                        )
                                        Text(
                                            text = wep.name,
                                            color = TextPrimary,
                                            fontFamily = ChakraPetchFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 15.sp
                                        )
                                        Text(
                                            text = "DMG ${wep.damage}  •  FR ${wep.fireRate}  •  MAG ${wep.magSize}",
                                            color = TextSecondary,
                                            fontFamily = JetBrainsMonoFamily,
                                            fontSize = 10.sp
                                        )
                                    }
                                    if (selected) {
                                        Icon(Icons.Default.Check, contentDescription = "Selected", tint = TacticalGold)
                                    }
                                }
                            }
                        }
                    }
                } else {
                    // Attachment Slot Tabs
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(bottom = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        for (slot in AttachmentSlot.entries) {
                            val active = selectedTab == slot
                            Box(
                                modifier = Modifier
                                    .height(34.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(if (active) TacticalGold else SteelSurfaceHigh)
                                    .border(1.dp, if (active) TacticalGold else SteelOutline, RoundedCornerShape(4.dp))
                                    .clickable { selectedTab = slot }
                                    .padding(horizontal = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = slot.label,
                                    color = if (active) ObsidianBg else TextPrimary,
                                    fontFamily = BarlowCondensedFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    letterSpacing = 0.8.sp
                                )
                            }
                        }
                    }

                    val options = remember(selectedTab) { GameCatalog.attachmentsForSlot(selectedTab) }
                    val equippedId = when (selectedTab) {
                        AttachmentSlot.OPTIC -> draft.opticId
                        AttachmentSlot.MUZZLE -> draft.muzzleId
                        AttachmentSlot.BARREL -> draft.barrelId
                        AttachmentSlot.UNDERBARREL -> draft.underbarrelId
                        AttachmentSlot.MAGAZINE -> draft.magazineId
                        AttachmentSlot.STOCK -> draft.stockId
                        AttachmentSlot.CAMO -> draft.camoId
                    }

                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(options, key = { "${it.slot}_${it.id}" }) { att: AttachmentDef ->
                            val isSelected = att.id == equippedId
                            TacticalCard(
                                selected = isSelected,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        draft = when (selectedTab) {
                                            AttachmentSlot.OPTIC -> draft.copy(opticId = att.id)
                                            AttachmentSlot.MUZZLE -> draft.copy(muzzleId = att.id)
                                            AttachmentSlot.BARREL -> draft.copy(barrelId = att.id)
                                            AttachmentSlot.UNDERBARREL -> draft.copy(underbarrelId = att.id)
                                            AttachmentSlot.MAGAZINE -> draft.copy(magazineId = att.id)
                                            AttachmentSlot.STOCK -> draft.copy(stockId = att.id)
                                            AttachmentSlot.CAMO -> draft.copy(camoId = att.id)
                                        }
                                    }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        if (att.slot == AttachmentSlot.CAMO) {
                                            Box(
                                                modifier = Modifier
                                                    .size(28.dp)
                                                    .clip(CircleShape)
                                                    .background(Color(att.camoColorHex))
                                                    .border(1.5.dp, Color.White.copy(alpha = 0.4f), CircleShape)
                                            )
                                            Spacer(Modifier.width(10.dp))
                                        }
                                        Column {
                                            Text(
                                                text = att.name,
                                                color = if (isSelected) TacticalGold else TextPrimary,
                                                fontFamily = ChakraPetchFamily,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 14.sp
                                            )
                                            Text(
                                                text = att.description,
                                                color = TextSecondary,
                                                fontFamily = InterFamily,
                                                fontSize = 11.sp
                                            )
                                        }
                                    }
                                    if (isSelected) {
                                        Icon(Icons.Default.Check, contentDescription = "Equipped", tint = TacticalGold, modifier = Modifier.size(20.dp))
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
