package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val callsign: String = "OPERATOR",
    val level: Long = 1L,
    val xp: Long = 0L,
    val kills: Long = 0L,
    val deaths: Long = 0L,
    val wins: Long = 0L,
    val matchesPlayed: Long = 0L,
    val selectedOperatorId: String = "ghost",
    val activeLoadoutSlot: Long = 0L,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun toCreateMap(uid: String): Map<String, Any> = mapOf(
        "userId" to uid,
        "callsign" to callsign.take(24).ifBlank { "OPERATOR" },
        "level" to level.coerceIn(1L, 200L),
        "xp" to xp.coerceAtLeast(0L),
        "kills" to kills.coerceAtLeast(0L),
        "deaths" to deaths.coerceAtLeast(0L),
        "wins" to wins.coerceAtLeast(0L),
        "matchesPlayed" to matchesPlayed.coerceAtLeast(0L),
        "selectedOperatorId" to selectedOperatorId.ifBlank { "ghost" },
        "activeLoadoutSlot" to activeLoadoutSlot.coerceIn(0L, 4L),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class LoadoutConfig(
    @DocumentId val id: String = "",
    val userId: String = "",
    val slotIndex: Long = 0L,
    val name: String = "Loadout 1",
    val primaryWeaponId: String = "m4_tac",
    val secondaryWeaponId: String = "pistol_9mm",
    val opticId: String = "iron",
    val muzzleId: String = "none",
    val barrelId: String = "std_barrel",
    val underbarrelId: String = "none",
    val magazineId: String = "std_mag",
    val stockId: String = "std_stock",
    val camoId: String = "black",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun toCreateMap(uid: String): Map<String, Any> = mapOf(
        "userId" to uid,
        "slotIndex" to slotIndex.coerceIn(0L, 4L),
        "name" to name.take(32).ifBlank { "Loadout ${slotIndex + 1}" },
        "primaryWeaponId" to primaryWeaponId,
        "secondaryWeaponId" to secondaryWeaponId,
        "opticId" to opticId,
        "muzzleId" to muzzleId,
        "barrelId" to barrelId,
        "underbarrelId" to underbarrelId,
        "magazineId" to magazineId,
        "stockId" to stockId,
        "camoId" to camoId,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    fun toUpdateMap(): Map<String, Any> = mapOf(
        "slotIndex" to slotIndex.coerceIn(0L, 4L),
        "name" to name.take(32).ifBlank { "Loadout ${slotIndex + 1}" },
        "primaryWeaponId" to primaryWeaponId,
        "secondaryWeaponId" to secondaryWeaponId,
        "opticId" to opticId,
        "muzzleId" to muzzleId,
        "barrelId" to barrelId,
        "underbarrelId" to underbarrelId,
        "magazineId" to magazineId,
        "stockId" to stockId,
        "camoId" to camoId,
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class UserSettings(
    @DocumentId val id: String = "",
    val userId: String = "",
    val sensitivity: Double = 1.2,
    val adsSensitivity: Double = 0.8,
    val sniperSensitivity: Double = 0.55,
    val gyroSensitivity: Double = 1.0,
    val gyroEnabled: Boolean = false,
    val autoFire: Boolean = false,
    val adsHold: Boolean = false,
    val aimAssist: Boolean = true,
    val invertY: Boolean = false,
    val sprintLock: Boolean = true,
    val graphicsQuality: String = "HIGH",
    val targetFps: Long = 60L,
    val fov: Double = 78.0,
    val fogEnabled: Boolean = true,
    val shadowsEnabled: Boolean = true,
    val particlesEnabled: Boolean = true,
    val showFps: Boolean = true,
    val screenShake: Double = 0.8,
    val masterVolume: Double = 0.85,
    val sfxVolume: Double = 0.9,
    val hitmarkerSound: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val crosshairStyle: String = "CROSS",
    val crosshairColor: String = "#38BDF8",
    val autoReload: Boolean = true,
    val buttonScale: Double = 1.0,
    val buttonOpacity: Double = 0.85,
    val hudPositions: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun toCreateMap(uid: String): Map<String, Any> = toMutableMap().toMutableMap().apply {
        put("userId", uid)
        put("createdAt", FieldValue.serverTimestamp())
    }

    fun toMutableMap(): Map<String, Any> = mapOf(
        "sensitivity" to sensitivity.coerceIn(0.1, 5.0),
        "adsSensitivity" to adsSensitivity.coerceIn(0.1, 5.0),
        "sniperSensitivity" to sniperSensitivity.coerceIn(0.1, 5.0),
        "gyroSensitivity" to gyroSensitivity.coerceIn(0.0, 5.0),
        "gyroEnabled" to gyroEnabled,
        "autoFire" to autoFire,
        "adsHold" to adsHold,
        "aimAssist" to aimAssist,
        "invertY" to invertY,
        "sprintLock" to sprintLock,
        "graphicsQuality" to if (graphicsQuality in listOf("LOW", "MEDIUM", "HIGH", "ULTRA")) graphicsQuality else "HIGH",
        "targetFps" to when (targetFps) { 30L, 45L, 60L -> targetFps else -> 60L },
        "fov" to fov.coerceIn(60.0, 100.0),
        "fogEnabled" to fogEnabled,
        "shadowsEnabled" to shadowsEnabled,
        "particlesEnabled" to particlesEnabled,
        "showFps" to showFps,
        "screenShake" to screenShake.coerceIn(0.0, 1.5),
        "masterVolume" to masterVolume.coerceIn(0.0, 1.0),
        "sfxVolume" to sfxVolume.coerceIn(0.0, 1.0),
        "hitmarkerSound" to hitmarkerSound,
        "hapticsEnabled" to hapticsEnabled,
        "crosshairStyle" to if (crosshairStyle in listOf("CROSS", "DOT", "TACTICAL", "CIRCLE")) crosshairStyle else "CROSS",
        "crosshairColor" to crosshairColor.ifBlank { "#38BDF8" }.take(16),
        "autoReload" to autoReload,
        "buttonScale" to buttonScale.coerceIn(0.6, 1.5),
        "buttonOpacity" to buttonOpacity.coerceIn(0.25, 1.0),
        "hudPositions" to hudPositions.take(512),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    fun parseHudOffset(key: String, defaultX: Float, defaultY: Float): Pair<Float, Float> {
        if (hudPositions.isBlank()) return defaultX to defaultY
        val parts = hudPositions.split(";")
        for (part in parts) {
            val kv = part.split("=")
            if (kv.size == 2 && kv[0] == key) {
                val xy = kv[1].split(",")
                if (xy.size == 2) {
                    val x = xy[0].toFloatOrNull()
                    val y = xy[1].toFloatOrNull()
                    if (x != null && y != null) return x.coerceIn(-0.4f, 0.4f) to y.coerceIn(-0.4f, 0.4f)
                }
            }
        }
        return defaultX to defaultY
    }

    fun withHudOffset(key: String, dx: Float, dy: Float): UserSettings {
        val map = mutableMapOf<String, Pair<Float, Float>>()
        if (hudPositions.isNotBlank()) {
            for (part in hudPositions.split(";")) {
                val kv = part.split("=")
                if (kv.size == 2) {
                    val xy = kv[1].split(",")
                    if (xy.size == 2) {
                        val x = xy[0].toFloatOrNull()
                        val y = xy[1].toFloatOrNull()
                        if (x != null && y != null) map[kv[0]] = x to y
                    }
                }
            }
        }
        map[key] = dx.coerceIn(-0.4f, 0.4f) to dy.coerceIn(-0.4f, 0.4f)
        val encoded = map.entries.joinToString(";") { (k, v) ->
            "$k=${"%.3f".format(java.util.Locale.US, v.first)},${"%.3f".format(java.util.Locale.US, v.second)}"
        }
        return copy(hudPositions = encoded.take(512))
    }
}

@Keep
@IgnoreExtraProperties
data class MatchRoom(
    @DocumentId val id: String = "",
    val hostUid: String = "",
    val roomCode: String = "",
    val mode: String = "TDM",
    val mapId: String = "killhouse",
    val status: String = "waiting",
    val maxPlayers: Long = 8L,
    val memberUids: List<String> = emptyList(),
    val redScore: Long = 0L,
    val blueScore: Long = 0L,
    val scoreLimit: Long = 25L,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MatchPlayerState(
    @DocumentId val id: String = "",
    val playerUid: String = "",
    val displayName: String = "OPERATOR",
    val team: String = "blue",
    val operatorId: String = "ghost",
    val weaponId: String = "m4_tac",
    val camoId: String = "black",
    val x: Double = 0.0,
    val y: Double = 0.0,
    val z: Double = 0.0,
    val yaw: Double = 0.0,
    val pitch: Double = 0.0,
    val hp: Long = 100L,
    val alive: Boolean = true,
    val crouching: Boolean = false,
    val firing: Boolean = false,
    val kills: Long = 0L,
    val deaths: Long = 0L,
    val memberUids: List<String> = emptyList(),
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MatchEvent(
    @DocumentId val id: String = "",
    val senderUid: String = "",
    val targetUid: String = "",
    val eventType: String = "hit",
    val damage: Long = 0L,
    val headshot: Boolean = false,
    val weaponName: String = "",
    val x: Double = 0.0,
    val y: Double = 0.0,
    val z: Double = 0.0,
    val memberUids: List<String> = emptyList(),
    val createdAt: Timestamp? = null
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
