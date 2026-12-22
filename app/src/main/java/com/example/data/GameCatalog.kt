package com.example.data

import com.example.R

enum class WeaponCategory(val label: String) {
    AR("ASSAULT"),
    SMG("SMG"),
    SNIPER("SNIPER"),
    SHOTGUN("SHOTGUN"),
    PISTOL("SIDEARM")
}

data class WeaponSpec(
    val id: String,
    val name: String,
    val category: WeaponCategory,
    val damage: Int,         // 0-100 displayed stat (actual damage scales with this)
    val fireRate: Int,       // 0-100 displayed stat
    val accuracy: Int,       // 0-100
    val mobility: Int,       // 0-100
    val range: Int,          // 0-100
    val control: Int,        // 0-100
    val baseDamage: Float,
    val rpm: Float,
    val magSize: Int,
    val reserveAmmo: Int,
    val reloadSeconds: Float,
    val recoilPitch: Float,
    val recoilYaw: Float,
    val spreadHip: Float,
    val spreadAds: Float,
    val adsZoomFov: Float,
    val adsTime: Float,
    val pellets: Int = 1,
    val moveSpeedMult: Float = 1.0f,
    val automatic: Boolean = true,
    val muzzleLength: Float = 0.55f,
    val soundKey: String = "ar"
)

enum class AttachmentSlot(val label: String) {
    OPTIC("OPTIC"),
    MUZZLE("MUZZLE"),
    BARREL("BARREL"),
    UNDERBARREL("UNDERBARREL"),
    MAGAZINE("MAGAZINE"),
    STOCK("STOCK"),
    CAMO("CAMO")
}

data class AttachmentDef(
    val id: String,
    val name: String,
    val slot: AttachmentSlot,
    val description: String,
    val damageDelta: Int = 0,
    val fireRateDelta: Int = 0,
    val accuracyDelta: Int = 0,
    val mobilityDelta: Int = 0,
    val rangeDelta: Int = 0,
    val controlDelta: Int = 0,
    val adsFovBonus: Float = 0f,
    val recoilMult: Float = 1f,
    val spreadMult: Float = 1f,
    val magBonus: Int = 0,
    val reloadMult: Float = 1f,
    val suppressed: Boolean = false,
    val hasLaser: Boolean = false,
    val camoColorHex: Long = 0xFF282E38
)

data class ComputedWeaponStats(
    val base: WeaponSpec,
    val damage: Int,
    val fireRate: Int,
    val accuracy: Int,
    val mobility: Int,
    val range: Int,
    val control: Int,
    val actualDamage: Float,
    val magSize: Int,
    val reloadSeconds: Float,
    val recoilPitch: Float,
    val recoilYaw: Float,
    val spreadHip: Float,
    val spreadAds: Float,
    val adsZoomFov: Float,
    val moveSpeedMult: Float,
    val suppressed: Boolean,
    val hasLaser: Boolean,
    val opticId: String,
    val muzzleId: String,
    val barrelId: String,
    val underbarrelId: String,
    val magazineId: String,
    val stockId: String,
    val camoId: String,
    val camoColorRgb: FloatArray
)

data class OperatorDef(
    val id: String,
    val name: String,
    val role: String,
    val bio: String,
    val portraitRes: Int,
    val primaryColor: FloatArray,   // uniform / torso
    val vestColor: FloatArray,      // plate carrier
    val skinColor: FloatArray,      // face / neck
    val accentColor: FloatArray,    // visor / shoulder patch
    val hasMask: Boolean,
    val hasNvg: Boolean,
    val hasCap: Boolean
)

data class MapDef(
    val id: String,
    val name: String,
    val tagline: String,
    val modeHint: String,
    val bannerRes: Int
)

object GameCatalog {
    val weapons: List<WeaponSpec> = listOf(
        WeaponSpec(
            id = "m4_tac", name = "M4 TACTICAL", category = WeaponCategory.AR,
            damage = 44, fireRate = 68, accuracy = 72, mobility = 66, range = 60, control = 68,
            baseDamage = 26f, rpm = 680f, magSize = 30, reserveAmmo = 150, reloadSeconds = 1.75f,
            recoilPitch = 1.25f, recoilYaw = 0.45f, spreadHip = 2.8f, spreadAds = 0.55f,
            adsZoomFov = 54f, adsTime = 0.16f, moveSpeedMult = 0.98f, muzzleLength = 0.58f, soundKey = "ar"
        ),
        WeaponSpec(
            id = "ak47_van", name = "AK-47 VANGUARD", category = WeaponCategory.AR,
            damage = 62, fireRate = 55, accuracy = 58, mobility = 60, range = 68, control = 52,
            baseDamage = 35f, rpm = 545f, magSize = 30, reserveAmmo = 150, reloadSeconds = 2.0f,
            recoilPitch = 2.15f, recoilYaw = 0.85f, spreadHip = 3.5f, spreadAds = 0.85f,
            adsZoomFov = 53f, adsTime = 0.19f, moveSpeedMult = 0.95f, muzzleLength = 0.62f, soundKey = "ak"
        ),
        WeaponSpec(
            id = "mp5k", name = "MP5K SHADOW", category = WeaponCategory.SMG,
            damage = 38, fireRate = 84, accuracy = 62, mobility = 86, range = 40, control = 70,
            baseDamage = 22f, rpm = 830f, magSize = 32, reserveAmmo = 160, reloadSeconds = 1.45f,
            recoilPitch = 1.05f, recoilYaw = 0.62f, spreadHip = 2.3f, spreadAds = 0.8f,
            adsZoomFov = 58f, adsTime = 0.12f, moveSpeedMult = 1.08f, muzzleLength = 0.42f, soundKey = "smg"
        ),
        WeaponSpec(
            id = "dlq33", name = "DLQ-33 APEX", category = WeaponCategory.SNIPER,
            damage = 96, fireRate = 24, accuracy = 92, mobility = 48, range = 95, control = 46,
            baseDamage = 98f, rpm = 58f, magSize = 6, reserveAmmo = 36, reloadSeconds = 2.35f,
            recoilPitch = 5.4f, recoilYaw = 0.9f, spreadHip = 6.5f, spreadAds = 0.08f,
            adsZoomFov = 20f, adsTime = 0.28f, moveSpeedMult = 0.88f, automatic = false,
            muzzleLength = 0.84f, soundKey = "sniper"
        ),
        WeaponSpec(
            id = "r870", name = "R870 BREACHER", category = WeaponCategory.SHOTGUN,
            damage = 88, fireRate = 36, accuracy = 44, mobility = 74, range = 28, control = 48,
            baseDamage = 19f, rpm = 95f, magSize = 8, reserveAmmo = 48, reloadSeconds = 1.95f,
            recoilPitch = 4.6f, recoilYaw = 1.15f, spreadHip = 5.2f, spreadAds = 3.4f,
            adsZoomFov = 62f, adsTime = 0.16f, pellets = 8, moveSpeedMult = 1.0f, automatic = false,
            muzzleLength = 0.54f, soundKey = "shotgun"
        ),
        WeaponSpec(
            id = "pistol_9mm", name = "M9 TACTICAL", category = WeaponCategory.PISTOL,
            damage = 34, fireRate = 58, accuracy = 66, mobility = 94, range = 36, control = 72,
            baseDamage = 24f, rpm = 420f, magSize = 15, reserveAmmo = 75, reloadSeconds = 1.15f,
            recoilPitch = 1.4f, recoilYaw = 0.4f, spreadHip = 2.2f, spreadAds = 0.65f,
            adsZoomFov = 62f, adsTime = 0.10f, moveSpeedMult = 1.12f, automatic = false,
            muzzleLength = 0.28f, soundKey = "smg"
        )
    )

    val attachments: List<AttachmentDef> = listOf(
        // OPTIC
        AttachmentDef("iron", "Iron Sights", AttachmentSlot.OPTIC, "Crisp low-profile factory sights.", mobilityDelta = 3),
        AttachmentDef("red_dot", "Red Dot Classic", AttachmentSlot.OPTIC, "Clear 1.2x glowing dot optic.", accuracyDelta = 8, controlDelta = 4, adsFovBonus = -4f, spreadMult = 0.9f),
        AttachmentDef("holo", "Holo Sight", AttachmentSlot.OPTIC, "Wide tactical ring reticle.", accuracyDelta = 11, rangeDelta = 4, mobilityDelta = -2, adsFovBonus = -7f, spreadMult = 0.86f),
        AttachmentDef("tac_4x", "4x Tactical Scope", AttachmentSlot.OPTIC, "Mid-to-long range precision zoom.", accuracyDelta = 16, rangeDelta = 12, mobilityDelta = -6, adsFovBonus = -18f, spreadMult = 0.78f),

        // MUZZLE
        AttachmentDef("none", "Standard Muzzle", AttachmentSlot.MUZZLE, "Balanced factory barrel tip."),
        AttachmentDef("mono_suppressor", "Monolithic Suppressor", AttachmentSlot.MUZZLE, "Silent shots, hidden radar ping & +range.", rangeDelta = 10, controlDelta = 6, mobilityDelta = -3, suppressed = true),
        AttachmentDef("compensator", "OWC Compensator", AttachmentSlot.MUZZLE, "Tames vertical & horizontal kick.", controlDelta = 14, accuracyDelta = 6, mobilityDelta = -2, recoilMult = 0.76f),
        AttachmentDef("flash_guard", "MIP Flash Guard", AttachmentSlot.MUZZLE, "Reduces muzzle flash & tightens hip-fire.", accuracyDelta = 8, controlDelta = 4, spreadMult = 0.88f),

        // BARREL
        AttachmentDef("std_barrel", "Standard Barrel", AttachmentSlot.BARREL, "Balanced weight and velocity."),
        AttachmentDef("owc_marksman", "OWC Marksman", AttachmentSlot.BARREL, "Extended fluted barrel for beam accuracy.", damageDelta = 4, rangeDelta = 14, accuracyDelta = 10, controlDelta = 6, mobilityDelta = -7, recoilMult = 0.86f),
        AttachmentDef("cqb_short", "MIP Light Short", AttachmentSlot.BARREL, "Fast ADS & aggressive strafe speed.", mobilityDelta = 12, fireRateDelta = 3, rangeDelta = -6, controlDelta = -4),

        // UNDERBARREL
        AttachmentDef("none", "No Underbarrel", AttachmentSlot.UNDERBARREL, "Clean rail without extra weight."),
        AttachmentDef("merc_grip", "Merc Foregrip", AttachmentSlot.UNDERBARREL, "Vertical stability & tighter recoil.", controlDelta = 12, accuracyDelta = 8, mobilityDelta = -3, recoilMult = 0.82f, spreadMult = 0.85f),
        AttachmentDef("angled_grip", "Strike Angled Grip", AttachmentSlot.UNDERBARREL, "Quick target transitions.", controlDelta = 7, mobilityDelta = 5, recoilMult = 0.90f),
        AttachmentDef("tac_laser", "OWC Tactical Laser", AttachmentSlot.UNDERBARREL, "Visible green laser beam & laser-tight aim.", accuracyDelta = 12, mobilityDelta = 6, spreadMult = 0.76f, hasLaser = true),

        // MAGAZINE
        AttachmentDef("std_mag", "Standard Mag", AttachmentSlot.MAGAZINE, "Default ammo capacity."),
        AttachmentDef("ext_mag", "Extended Mag A", AttachmentSlot.MAGAZINE, "+40% rounds for multi-kills.", mobilityDelta = -3, magBonus = 12, reloadMult = 1.1f),
        AttachmentDef("fast_mag", "Fast Reload Mag", AttachmentSlot.MAGAZINE, "Sleight-of-hand speed reloads.", mobilityDelta = 4, reloadMult = 0.68f),

        // STOCK
        AttachmentDef("std_stock", "Standard Stock", AttachmentSlot.STOCK, "Factory ergonomic buttstock."),
        AttachmentDef("no_stock", "No Stock", AttachmentSlot.STOCK, "Maximum rush mobility & agility.", mobilityDelta = 16, controlDelta = -8, recoilMult = 1.16f),
        AttachmentDef("tac_stock", "YKM Combat Stock", AttachmentSlot.STOCK, "Crisp strafing and recoil steadiness.", mobilityDelta = 6, controlDelta = 8, accuracyDelta = 5, recoilMult = 0.90f),
        AttachmentDef("heavy_stock", "RTC Steady Stock", AttachmentSlot.STOCK, "Maximum flinch resistance & control.", controlDelta = 15, accuracyDelta = 8, mobilityDelta = -8, recoilMult = 0.78f),

        // CAMO
        AttachmentDef("black", "Spec-Ops Matte", AttachmentSlot.CAMO, "Stealth obsidian gunmetal.", camoColorHex = 0xFF282E38),
        AttachmentDef("desert", "Desert Coyote", AttachmentSlot.CAMO, "Matte arid sandstone camo.", camoColorHex = 0xFFA68B64),
        AttachmentDef("arctic", "Arctic Digital", AttachmentSlot.CAMO, "High-contrast winter slate.", camoColorHex = 0xFFBAC6D4),
        AttachmentDef("crimson", "Crimson Carbon", AttachmentSlot.CAMO, "Tactical anodized blood-red weave.", camoColorHex = 0xFFA62626),
        AttachmentDef("gold_damascus", "Gold Sovereign", AttachmentSlot.CAMO, "Prestige brushed gold finish.", camoColorHex = 0xFFD99E1E),
        AttachmentDef("cyber_cyan", "Neon Tactical", AttachmentSlot.CAMO, "Cobalt steel with cyan trim.", camoColorHex = 0xFF1D7CA8)
    )

    val operators: List<OperatorDef> = listOf(
        OperatorDef(
            id = "ghost",
            name = "PHANTOM",
            role = "RECON ASSAULT",
            bio = "Special forces stealth operative equipped with quad-tube NVG mount and ballistic skull mask.",
            portraitRes = R.drawable.img_operator_ghost,
            primaryColor = floatArrayOf(0.18f, 0.21f, 0.25f),
            vestColor = floatArrayOf(0.13f, 0.14f, 0.16f),
            skinColor = floatArrayOf(0.76f, 0.60f, 0.49f),
            accentColor = floatArrayOf(0.95f, 0.72f, 0.18f),
            hasMask = true, hasNvg = true, hasCap = false
        ),
        OperatorDef(
            id = "vanguard",
            name = "VANGUARD",
            role = "STRIKE CAPTAIN",
            bio = "Frontline tactical commander clad in desert multicam plate carrier with amber ballistic optics.",
            portraitRes = R.drawable.img_operator_vanguard,
            primaryColor = floatArrayOf(0.49f, 0.44f, 0.31f),
            vestColor = floatArrayOf(0.36f, 0.32f, 0.23f),
            skinColor = floatArrayOf(0.80f, 0.62f, 0.50f),
            accentColor = floatArrayOf(0.95f, 0.60f, 0.16f),
            hasMask = false, hasNvg = false, hasCap = true
        ),
        OperatorDef(
            id = "nomad",
            name = "NOMAD",
            role = "HEAVY BREACHER",
            bio = "Urban demolition specialist wearing reinforced olive-drab armor and full-face comms helmet.",
            portraitRes = R.drawable.img_operator_ghost,
            primaryColor = floatArrayOf(0.24f, 0.31f, 0.23f),
            vestColor = floatArrayOf(0.16f, 0.19f, 0.15f),
            skinColor = floatArrayOf(0.62f, 0.45f, 0.35f),
            accentColor = floatArrayOf(0.35f, 0.85f, 0.45f),
            hasMask = true, hasNvg = false, hasCap = false
        ),
        OperatorDef(
            id = "spectre",
            name = "SPECTRE",
            role = "BLACK OPS SNIPER",
            bio = "High-altitude marksman running midnight titanium plating and holographic rangefinder visor.",
            portraitRes = R.drawable.img_operator_vanguard,
            primaryColor = floatArrayOf(0.14f, 0.19f, 0.29f),
            vestColor = floatArrayOf(0.10f, 0.12f, 0.18f),
            skinColor = floatArrayOf(0.75f, 0.61f, 0.52f),
            accentColor = floatArrayOf(0.22f, 0.78f, 0.98f),
            hasMask = true, hasNvg = true, hasCap = false
        )
    )

    val maps: List<MapDef> = listOf(
        MapDef(
            id = "killhouse",
            name = "KILLHOUSE",
            tagline = "Fast-paced CQB warehouse & shipping containers",
            modeHint = "4v4 TDM • FFA",
            bannerRes = R.drawable.img_map_killhouse
        ),
        MapDef(
            id = "crossfire",
            name = "CROSSFIRE YARD",
            tagline = "Sunlit desert courtyard with sniper lanes & cover",
            modeHint = "4v4 TDM • FFA",
            bannerRes = R.drawable.img_lobby_backdrop
        )
    )

    fun weaponById(id: String): WeaponSpec = weapons.firstOrNull { it.id == id } ?: weapons.first()
    fun attachmentById(id: String, slot: AttachmentSlot? = null): AttachmentDef =
        attachments.firstOrNull { it.id == id && (slot == null || it.slot == slot) }
            ?: attachments.firstOrNull { slot == null || it.slot == slot }
            ?: attachments.first()
    fun attachmentsForSlot(slot: AttachmentSlot): List<AttachmentDef> = attachments.filter { it.slot == slot }
    fun operatorById(id: String): OperatorDef = operators.firstOrNull { it.id == id } ?: operators.first()
    fun mapById(id: String): MapDef = maps.firstOrNull { it.id == id } ?: maps.first()

    fun computeStats(loadout: LoadoutConfig, useSecondary: Boolean = false): ComputedWeaponStats {
        val base = weaponById(if (useSecondary) loadout.secondaryWeaponId else loadout.primaryWeaponId)
        val optic = if (useSecondary) attachmentById("iron", AttachmentSlot.OPTIC) else attachmentById(loadout.opticId, AttachmentSlot.OPTIC)
        val muzzle = if (useSecondary) attachmentById("none", AttachmentSlot.MUZZLE) else attachmentById(loadout.muzzleId, AttachmentSlot.MUZZLE)
        val barrel = if (useSecondary) attachmentById("std_barrel", AttachmentSlot.BARREL) else attachmentById(loadout.barrelId, AttachmentSlot.BARREL)
        val under = if (useSecondary) attachmentById("none", AttachmentSlot.UNDERBARREL) else attachmentById(loadout.underbarrelId, AttachmentSlot.UNDERBARREL)
        val mag = if (useSecondary) attachmentById("std_mag", AttachmentSlot.MAGAZINE) else attachmentById(loadout.magazineId, AttachmentSlot.MAGAZINE)
        val stock = if (useSecondary) attachmentById("std_stock", AttachmentSlot.STOCK) else attachmentById(loadout.stockId, AttachmentSlot.STOCK)
        val camo = attachmentById(loadout.camoId, AttachmentSlot.CAMO)

        val parts = listOf(optic, muzzle, barrel, under, mag, stock)
        val dmg = (base.damage + parts.sumOf { it.damageDelta }).coerceIn(10, 100)
        val fr = (base.fireRate + parts.sumOf { it.fireRateDelta }).coerceIn(10, 100)
        val acc = (base.accuracy + parts.sumOf { it.accuracyDelta }).coerceIn(10, 100)
        val mob = (base.mobility + parts.sumOf { it.mobilityDelta }).coerceIn(10, 100)
        val rng = (base.range + parts.sumOf { it.rangeDelta }).coerceIn(10, 100)
        val ctl = (base.control + parts.sumOf { it.controlDelta }).coerceIn(10, 100)

        var recoilMult = 1f
        var spreadMult = 1f
        var reloadMult = 1f
        var adsFovBonus = 0f
        var magBonus = 0
        var suppressed = false
        var hasLaser = false
        for (p in parts) {
            recoilMult *= p.recoilMult
            spreadMult *= p.spreadMult
            reloadMult *= p.reloadMult
            adsFovBonus += p.adsFovBonus
            magBonus += p.magBonus
            if (p.suppressed) suppressed = true
            if (p.hasLaser) hasLaser = true
        }

        val cHex = camo.camoColorHex
        val r = ((cHex shr 16) and 0xFF) / 255f
        val g = ((cHex shr 8) and 0xFF) / 255f
        val b = (cHex and 0xFF) / 255f

        val scaledMag = if (base.category == WeaponCategory.SNIPER && magBonus > 0) base.magSize + 4
        else if (base.category == WeaponCategory.SHOTGUN && magBonus > 0) base.magSize + 4
        else base.magSize + magBonus

        val zoomFov = if (base.category == WeaponCategory.SNIPER) 18f else (base.adsZoomFov + adsFovBonus).coerceIn(28f, 68f)

        return ComputedWeaponStats(
            base = base,
            damage = dmg,
            fireRate = fr,
            accuracy = acc,
            mobility = mob,
            range = rng,
            control = ctl,
            actualDamage = base.baseDamage * (if (barrel.id == "owc_marksman") 1.08f else 1.0f),
            magSize = scaledMag,
            reloadSeconds = (base.reloadSeconds * reloadMult).coerceAtLeast(0.75f),
            recoilPitch = base.recoilPitch * recoilMult,
            recoilYaw = base.recoilYaw * recoilMult,
            spreadHip = base.spreadHip * spreadMult,
            spreadAds = base.spreadAds * spreadMult,
            adsZoomFov = zoomFov,
            moveSpeedMult = base.moveSpeedMult * (0.94f + (mob / 100f) * 0.14f),
            suppressed = suppressed,
            hasLaser = hasLaser,
            opticId = optic.id,
            muzzleId = muzzle.id,
            barrelId = barrel.id,
            underbarrelId = under.id,
            magazineId = mag.id,
            stockId = stock.id,
            camoId = camo.id,
            camoColorRgb = floatArrayOf(r, g, b)
        )
    }

    fun defaultLoadouts(): List<LoadoutConfig> = listOf(
        LoadoutConfig(slotIndex = 0, name = "ASSAULT PRIME", primaryWeaponId = "m4_tac", opticId = "red_dot", muzzleId = "compensator", underbarrelId = "merc_grip", magazineId = "ext_mag", stockId = "tac_stock", camoId = "black"),
        LoadoutConfig(slotIndex = 1, name = "HEAVY VANGUARD", primaryWeaponId = "ak47_van", opticId = "holo", muzzleId = "mono_suppressor", barrelId = "owc_marksman", underbarrelId = "angled_grip", stockId = "heavy_stock", camoId = "desert"),
        LoadoutConfig(slotIndex = 2, name = "SHADOW RUSH", primaryWeaponId = "mp5k", opticId = "red_dot", muzzleId = "mono_suppressor", barrelId = "cqb_short", underbarrelId = "tac_laser", magazineId = "fast_mag", stockId = "no_stock", camoId = "cyber_cyan"),
        LoadoutConfig(slotIndex = 3, name = "APEX SNIPER", primaryWeaponId = "dlq33", opticId = "tac_4x", muzzleId = "mono_suppressor", barrelId = "owc_marksman", underbarrelId = "tac_laser", stockId = "heavy_stock", camoId = "gold_damascus"),
        LoadoutConfig(slotIndex = 4, name = "CQB BREACHER", primaryWeaponId = "r870", opticId = "iron", muzzleId = "flash_guard", underbarrelId = "merc_grip", magazineId = "ext_mag", stockId = "no_stock", camoId = "crimson")
    )
}
