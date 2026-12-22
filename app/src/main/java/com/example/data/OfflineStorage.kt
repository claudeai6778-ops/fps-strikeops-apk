package com.example.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/**
 * Local SharedPreferences storage powering seamless Offline Mode
 * (saves operator profile, career stats, all 5 Gunsmith loadouts, and Settings/HUD layout).
 */
class OfflineStorage(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("strike_ops_offline", Context.MODE_PRIVATE)

    fun getOrCreateOfflineUid(): String {
        val existing = prefs.getString("offline_uid", null)
        if (!existing.isNullOrBlank()) return existing
        val fresh = "lan_${UUID.randomUUID().toString().take(8)}"
        prefs.edit().putString("offline_uid", fresh).apply()
        return fresh
    }

    fun loadProfile(): UserProfile {
        val uid = getOrCreateOfflineUid()
        return UserProfile(
            userId = uid,
            callsign = prefs.getString("callsign", "SOLDIER_${uid.takeLast(4).uppercase()}") ?: "OPERATOR",
            level = prefs.getLong("level", 1L),
            xp = prefs.getLong("xp", 0L),
            kills = prefs.getLong("kills", 0L),
            deaths = prefs.getLong("deaths", 0L),
            wins = prefs.getLong("wins", 0L),
            matchesPlayed = prefs.getLong("matchesPlayed", 0L),
            selectedOperatorId = prefs.getString("selectedOperatorId", "ghost") ?: "ghost",
            activeLoadoutSlot = prefs.getLong("activeLoadoutSlot", 0L)
        )
    }

    fun saveProfile(profile: UserProfile) {
        prefs.edit()
            .putString("callsign", profile.callsign.take(24).ifBlank { "OPERATOR" })
            .putLong("level", profile.level.coerceIn(1L, 200L))
            .putLong("xp", profile.xp.coerceAtLeast(0L))
            .putLong("kills", profile.kills.coerceAtLeast(0L))
            .putLong("deaths", profile.deaths.coerceAtLeast(0L))
            .putLong("wins", profile.wins.coerceAtLeast(0L))
            .putLong("matchesPlayed", profile.matchesPlayed.coerceAtLeast(0L))
            .putString("selectedOperatorId", profile.selectedOperatorId)
            .putLong("activeLoadoutSlot", profile.activeLoadoutSlot.coerceIn(0L, 4L))
            .apply()
    }

    fun loadLoadouts(): List<LoadoutConfig> {
        val uid = getOrCreateOfflineUid()
        val raw = prefs.getString("loadouts_json", null)
        if (raw.isNullOrBlank()) return GameCatalog.defaultLoadouts().map { it.copy(userId = uid) }
        return try {
            val arr = JSONArray(raw)
            val list = mutableListOf<LoadoutConfig>()
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                list += LoadoutConfig(
                    userId = uid,
                    slotIndex = o.optLong("slotIndex", i.toLong()),
                    name = o.optString("name", "Loadout ${i + 1}"),
                    primaryWeaponId = o.optString("primaryWeaponId", "m4_tac"),
                    secondaryWeaponId = o.optString("secondaryWeaponId", "pistol_9mm"),
                    opticId = o.optString("opticId", "iron"),
                    muzzleId = o.optString("muzzleId", "none"),
                    barrelId = o.optString("barrelId", "std_barrel"),
                    underbarrelId = o.optString("underbarrelId", "none"),
                    magazineId = o.optString("magazineId", "std_mag"),
                    stockId = o.optString("stockId", "std_stock"),
                    camoId = o.optString("camoId", "black")
                )
            }
            if (list.isEmpty()) GameCatalog.defaultLoadouts().map { it.copy(userId = uid) }
            else list.sortedBy { it.slotIndex }
        } catch (_: Exception) {
            GameCatalog.defaultLoadouts().map { it.copy(userId = uid) }
        }
    }

    fun saveLoadouts(loadouts: List<LoadoutConfig>) {
        val arr = JSONArray()
        for (l in loadouts) {
            arr.put(JSONObject().apply {
                put("slotIndex", l.slotIndex)
                put("name", l.name)
                put("primaryWeaponId", l.primaryWeaponId)
                put("secondaryWeaponId", l.secondaryWeaponId)
                put("opticId", l.opticId)
                put("muzzleId", l.muzzleId)
                put("barrelId", l.barrelId)
                put("underbarrelId", l.underbarrelId)
                put("magazineId", l.magazineId)
                put("stockId", l.stockId)
                put("camoId", l.camoId)
            })
        }
        prefs.edit().putString("loadouts_json", arr.toString()).apply()
    }

    fun loadSettings(): UserSettings {
        val uid = getOrCreateOfflineUid()
        val raw = prefs.getString("settings_json", null)
        if (raw.isNullOrBlank()) return UserSettings(userId = uid)
        return try {
            val o = JSONObject(raw)
            UserSettings(
                userId = uid,
                sensitivity = o.optDouble("sensitivity", 1.2),
                adsSensitivity = o.optDouble("adsSensitivity", 0.8),
                sniperSensitivity = o.optDouble("sniperSensitivity", 0.55),
                gyroSensitivity = o.optDouble("gyroSensitivity", 1.0),
                gyroEnabled = o.optBoolean("gyroEnabled", false),
                autoFire = o.optBoolean("autoFire", false),
                adsHold = o.optBoolean("adsHold", false),
                aimAssist = o.optBoolean("aimAssist", true),
                invertY = o.optBoolean("invertY", false),
                sprintLock = o.optBoolean("sprintLock", true),
                graphicsQuality = o.optString("graphicsQuality", "HIGH"),
                targetFps = o.optLong("targetFps", 60L),
                fov = o.optDouble("fov", 78.0),
                fogEnabled = o.optBoolean("fogEnabled", true),
                shadowsEnabled = o.optBoolean("shadowsEnabled", true),
                particlesEnabled = o.optBoolean("particlesEnabled", true),
                showFps = o.optBoolean("showFps", true),
                screenShake = o.optDouble("screenShake", 0.8),
                masterVolume = o.optDouble("masterVolume", 0.85),
                sfxVolume = o.optDouble("sfxVolume", 0.9),
                hitmarkerSound = o.optBoolean("hitmarkerSound", true),
                hapticsEnabled = o.optBoolean("hapticsEnabled", true),
                crosshairStyle = o.optString("crosshairStyle", "CROSS"),
                crosshairColor = o.optString("crosshairColor", "#38BDF8"),
                autoReload = o.optBoolean("autoReload", true),
                buttonScale = o.optDouble("buttonScale", 1.0),
                buttonOpacity = o.optDouble("buttonOpacity", 0.85),
                hudPositions = o.optString("hudPositions", "")
            )
        } catch (_: Exception) {
            UserSettings(userId = uid)
        }
    }

    fun saveSettings(s: UserSettings) {
        val o = JSONObject().apply {
            put("sensitivity", s.sensitivity)
            put("adsSensitivity", s.adsSensitivity)
            put("sniperSensitivity", s.sniperSensitivity)
            put("gyroSensitivity", s.gyroSensitivity)
            put("gyroEnabled", s.gyroEnabled)
            put("autoFire", s.autoFire)
            put("adsHold", s.adsHold)
            put("aimAssist", s.aimAssist)
            put("invertY", s.invertY)
            put("sprintLock", s.sprintLock)
            put("graphicsQuality", s.graphicsQuality)
            put("targetFps", s.targetFps)
            put("fov", s.fov)
            put("fogEnabled", s.fogEnabled)
            put("shadowsEnabled", s.shadowsEnabled)
            put("particlesEnabled", s.particlesEnabled)
            put("showFps", s.showFps)
            put("screenShake", s.screenShake)
            put("masterVolume", s.masterVolume)
            put("sfxVolume", s.sfxVolume)
            put("hitmarkerSound", s.hitmarkerSound)
            put("hapticsEnabled", s.hapticsEnabled)
            put("crosshairStyle", s.crosshairStyle)
            put("crosshairColor", s.crosshairColor)
            put("autoReload", s.autoReload)
            put("buttonScale", s.buttonScale)
            put("buttonOpacity", s.buttonOpacity)
            put("hudPositions", s.hudPositions)
        }
        prefs.edit().putString("settings_json", o.toString()).apply()
    }
}
