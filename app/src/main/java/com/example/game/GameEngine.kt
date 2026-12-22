package com.example.game

import com.example.audio.SoundEngine
import com.example.data.ComputedWeaponStats
import com.example.data.GameCatalog
import com.example.data.LoadoutConfig
import com.example.data.MatchEvent
import com.example.data.MatchPlayerState
import com.example.data.UserSettings
import com.example.data.WeaponCategory
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

data class ActorEntity(
    val id: String,
    var name: String,
    var isEnemy: Boolean,
    var isBot: Boolean,
    var team: String, // "blue" / "red"
    var operatorId: String,
    var weaponId: String,
    var camoId: String,
    var x: Float,
    var y: Float,
    var z: Float,
    var targetX: Float = x,
    var targetY: Float = y,
    var targetZ: Float = z,
    var yaw: Float = 0f,
    var targetYaw: Float = 0f,
    var pitch: Float = 0f,
    var hp: Int = 100,
    var alive: Boolean = true,
    var crouching: Boolean = false,
    var firing: Boolean = false,
    var firingTimer: Float = 0f,
    var movePhase: Float = 0f,
    var moveSpeedNorm: Float = 0f,
    var hitFlash: Float = 0f,
    var deathProgress: Float = 0f,
    var respawnTimer: Float = 0f,
    var kills: Int = 0,
    var deaths: Int = 0,
    // Bot AI state
    var waypointIdx: Int = 0,
    var aiFireCooldown: Float = 0.5f,
    var aiStrafeDir: Float = 1f,
    var aiDecisionTimer: Float = 1.0f,
    var pingRadarTimer: Float = 0f
)

data class TracerVfx(
    val x1: Float, val y1: Float, val z1: Float,
    val x2: Float, val y2: Float, val z2: Float,
    val r: Float, val g: Float, val b: Float,
    var life: Float, val maxLife: Float
)

data class ParticleVfx(
    var x: Float, var y: Float, var z: Float,
    var vx: Float, var vy: Float, var vz: Float,
    val r: Float, val g: Float, val b: Float,
    var size: Float,
    var life: Float, val maxLife: Float,
    val gravity: Float = 9.8f,
    val additive: Boolean = false
)

data class GrenadeEntity(
    var x: Float, var y: Float, var z: Float,
    var vx: Float, var vy: Float, var vz: Float,
    var fuse: Float = 2.0f,
    val fromPlayer: Boolean
)

data class KillFeedEntry(
    val id: Long,
    val killer: String,
    val victim: String,
    val weapon: String,
    val headshot: Boolean,
    val killerIsAlly: Boolean,
    val age: Float = 0f
)

data class MinimapBlip(
    val x: Float, val z: Float, val isEnemy: Boolean, val yaw: Float
)

data class HudSnapshot(
    val hp: Int = 100,
    val maxHp: Int = 100,
    val ammo: Int = 30,
    val maxAmmo: Int = 30,
    val reserve: Int = 150,
    val reloading: Boolean = false,
    val reloadProgress: Float = 0f,
    val usingSecondary: Boolean = false,
    val weaponName: String = "M4 TACTICAL",
    val attachmentCount: Int = 0,
    val isAds: Boolean = false,
    val isSniperScoped: Boolean = false,
    val isSprinting: Boolean = false,
    val isCrouching: Boolean = false,
    val grenadesLeft: Int = 2,
    val uavReady: Boolean = false,
    val uavActiveSeconds: Float = 0f,
    val blueScore: Int = 0,
    val redScore: Int = 0,
    val scoreLimit: Int = 25,
    val timeRemainingSec: Int = 240,
    val playerKills: Int = 0,
    val playerDeaths: Int = 0,
    val streakBanner: String = "",
    val hitmarkerAlpha: Float = 0f,
    val hitmarkerKill: Boolean = false,
    val hitmarkerHeadshot: Boolean = false,
    val damageFlashAlpha: Float = 0f,
    val damageAngleDeg: Float = 0f,
    val enemyUnderCrosshair: Boolean = false,
    val crosshairSpreadPx: Float = 14f,
    val fps: Int = 60,
    val playerX: Float = 0f,
    val playerZ: Float = 0f,
    val playerYaw: Float = 0f,
    val mapHalfSize: Float = 28f,
    val blips: List<MinimapBlip> = emptyList(),
    val killFeed: List<KillFeedEntry> = emptyList(),
    val matchFinished: Boolean = false,
    val matchWon: Boolean = false,
    val paused: Boolean = false,
    val scoreboard: List<ScoreRow> = emptyList(),
    val modeLabel: String = "TDM",
    val mapName: String = "KILLHOUSE"
)

data class ScoreRow(
    val name: String,
    val team: String,
    val kills: Int,
    val deaths: Int,
    val isLocal: Boolean
)

class GameEngine(
    private val mapId: String,
    private val mode: String,
    private val scoreLimit: Int,
    private val localUid: String,
    private val localCallsign: String,
    private val localOperatorId: String,
    private val loadout: LoadoutConfig,
    @Volatile var settings: UserSettings,
    private val soundEngine: SoundEngine,
    private val isMultiplayerMatch: Boolean,
    private val onScoreChanged: ((blue: Int, red: Int, finished: Boolean) -> Unit)? = null,
    private val onCombatEvent: ((MatchEvent) -> Unit)? = null
) {
    val map: ArenaMap = ArenaMaps.get(mapId)
    val primaryStats: ComputedWeaponStats = GameCatalog.computeStats(loadout, useSecondary = false)
    val secondaryStats: ComputedWeaponStats = GameCatalog.computeStats(loadout, useSecondary = true)

    @Volatile var paused: Boolean = false
    @Volatile var matchFinished: Boolean = false
    private var matchWon: Boolean = false

    // Player state
    var playerX = 0f
    var playerY = 0f
    var playerZ = 20f
    var playerVy = 0f
    var playerYaw = 0f   // degrees, 0 looks toward -Z
    var playerPitch = 0f // degrees, positive looks up
    var playerHp = 100
    var playerAlive = true
    var playerRespawnTimer = 0f
    var playerTeam = "blue"
    var playerKills = 0
    var playerDeaths = 0
    var killStreak = 0
    var regenDelay = 0f

    // Weapon state
    var usingSecondary = false
    val currentStats: ComputedWeaponStats get() = if (usingSecondary) secondaryStats else primaryStats
    private var primaryAmmo = primaryStats.magSize
    private var primaryReserve = primaryStats.base.reserveAmmo
    private var secondaryAmmo = secondaryStats.magSize
    private var secondaryReserve = secondaryStats.base.reserveAmmo
    private var fireCooldown = 0f
    private var reloadTimer = 0f
    private var reloadHalfSoundPlayed = false
    private var switchDrop = 0f
    var muzzleFlash = 0f
    var recoilKick = 0f
    var currentSpread = 0f
    var adsAmount = 0f
    var sprintAmount = 0f
    var bobPhase = 0f
    var bobAmp = 0f
    private var footstepAccum = 0f
    private var crouchLerp = 0f
    private var slideTimer = 0f
    private var slideDirX = 0f
    private var slideDirZ = 0f
    private var screenShakeAmt = 0f
    var dynamicLightX = 0f
    var dynamicLightY = 0f
    var dynamicLightZ = 0f
    var dynamicLightStr = 0f
    var dynamicLightR = 1f
    var dynamicLightG = 0.78f
    var dynamicLightB = 0.35f

    // Gadgets & streaks
    private var grenadesLeft = 2
    private var uavKillsProgress = 0
    private var uavActiveTimer = 0f

    // Input state (updated from UI thread via volatile fields)
    @Volatile var moveInputX = 0f
    @Volatile var moveInputY = 0f
    @Volatile var fireHeld = false
    @Volatile var adsHeld = false
    @Volatile var isCrouching = false
    private var pendingJump = false
    private var pendingReload = false
    private var pendingSwap = false
    private var pendingGrenade = false
    private var pendingUav = false
    private var pendingLookYaw = 0f
    private var pendingLookPitch = 0f
    private val inputLock = Any()

    // Match scores & time
    var blueScore = 0
    var redScore = 0
    private var matchTimeSec = 240f

    // VFX & Entities
    val actors = mutableListOf<ActorEntity>()
    val tracers = mutableListOf<TracerVfx>()
    val particles = mutableListOf<ParticleVfx>()
    val grenades = mutableListOf<GrenadeEntity>()
    private val killFeed = mutableListOf<KillFeedEntry>()
    private var killFeedId = 1L

    // Feedback indicators
    private var hitmarkerAlpha = 0f
    private var hitmarkerKill = false
    private var hitmarkerHeadshot = false
    private var damageFlashAlpha = 0f
    private var damageAngleDeg = 0f
    private var streakBanner = ""
    private var streakTimer = 0f
    private var enemyUnderCrosshair = false
    private var fpsCounter = 60
    private var fpsFrames = 0
    private var fpsTimer = 0f
    private var scoreReportedFinished = false

    init {
        val sp = map.blueSpawns.first()
        playerX = sp.x; playerZ = sp.z; playerYaw = 0f
        spawnInitialBots()
    }

    private fun spawnInitialBots() {
        val botProfiles = listOf(
            Triple("VIPER_01", "vanguard", "m4_tac"),
            Triple("REAPER_X", "ghost", "ak47_van"),
            Triple("JACKAL_9", "nomad", "mp5k"),
            Triple("FROST_77", "spectre", "dlq33"),
            Triple("TITAN_22", "nomad", "r870"),
            Triple("KESTREL", "vanguard", "m4_tac"),
            Triple("WRAITH", "ghost", "mp5k")
        )
        // 3 allied bots + 4 enemy bots for intense 4v4 TDM (or 7 enemies in FFA)
        val totalBots = 7
        for (i in 0 until totalBots) {
            val isEnemy = if (mode == "FFA") true else i >= 3
            val team = if (isEnemy) "red" else "blue"
            val spawns = if (isEnemy) map.redSpawns else map.blueSpawns
            val sp = spawns[i % spawns.size]
            val (bName, bOp, bWep) = botProfiles[i % botProfiles.size]
            actors += ActorEntity(
                id = "bot_$i",
                name = bName,
                isEnemy = isEnemy,
                isBot = true,
                team = team,
                operatorId = bOp,
                weaponId = bWep,
                camoId = if (isEnemy) "crimson" else "black",
                x = sp.x + Random.nextFloat() * 1.4f - 0.7f,
                y = 0f,
                z = sp.z + Random.nextFloat() * 1.4f - 0.7f,
                yaw = if (isEnemy) 180f else 0f,
                waypointIdx = Random.nextInt(map.waypoints.size)
            )
        }
    }

    fun mergeRemotePlayers(remoteList: List<MatchPlayerState>) {
        synchronized(actors) {
            for (r in remoteList) {
                if (r.playerUid == localUid || r.playerUid.isBlank()) continue
                val existing = actors.firstOrNull { it.id == r.playerUid }
                val isEnemy = if (mode == "FFA") true else r.team != playerTeam
                if (existing != null) {
                    existing.name = r.displayName
                    existing.team = r.team
                    existing.isEnemy = isEnemy
                    existing.operatorId = r.operatorId
                    existing.weaponId = r.weaponId
                    existing.camoId = r.camoId
                    existing.targetX = r.x.toFloat()
                    existing.targetY = r.y.toFloat()
                    existing.targetZ = r.z.toFloat()
                    existing.targetYaw = r.yaw.toFloat()
                    existing.pitch = r.pitch.toFloat()
                    existing.hp = r.hp.toInt()
                    existing.alive = r.alive
                    existing.crouching = r.crouching
                    existing.firing = r.firing
                    if (r.firing) existing.pingRadarTimer = 2.0f
                    existing.kills = r.kills.toInt()
                    existing.deaths = r.deaths.toInt()
                } else {
                    // Replace one bot of matching team so lobby stays balanced at 8
                    val botIdx = actors.indexOfFirst { it.isBot && it.team == r.team }
                    if (botIdx >= 0) actors.removeAt(botIdx)
                    actors += ActorEntity(
                        id = r.playerUid,
                        name = r.displayName,
                        isEnemy = isEnemy,
                        isBot = false,
                        team = r.team,
                        operatorId = r.operatorId,
                        weaponId = r.weaponId,
                        camoId = r.camoId,
                        x = r.x.toFloat(),
                        y = r.y.toFloat(),
                        z = r.z.toFloat(),
                        targetX = r.x.toFloat(),
                        targetY = r.y.toFloat(),
                        targetZ = r.z.toFloat(),
                        yaw = r.yaw.toFloat(),
                        targetYaw = r.yaw.toFloat(),
                        pitch = r.pitch.toFloat(),
                        hp = r.hp.toInt(),
                        alive = r.alive,
                        crouching = r.crouching,
                        firing = r.firing,
                        kills = r.kills.toInt(),
                        deaths = r.deaths.toInt()
                    )
                }
            }
        }
    }

    fun applyRemoteHitEvent(ev: MatchEvent) {
        if (ev.targetUid == localUid && playerAlive && !matchFinished) {
            damagePlayer(ev.damage.toInt(), ev.x.toFloat(), ev.z.toFloat(), ev.weaponName, ev.senderUid)
        }
        if (ev.eventType == "grenade") {
            spawnExplosion(ev.x.toFloat(), ev.y.toFloat(), ev.z.toFloat(), fromPlayer = false)
        }
    }

    fun addLookDelta(dxPx: Float, dyPx: Float) {
        val sensBase = settings.sensitivity.toFloat() * 0.16f
        val adsMult = if (adsAmount > 0.4f) {
            if (currentStats.base.category == WeaponCategory.SNIPER) settings.sniperSensitivity.toFloat()
            else settings.adsSensitivity.toFloat()
        } else 1.0f
        val ySign = if (settings.invertY) 1f else -1f
        synchronized(inputLock) {
            pendingLookYaw -= dxPx * sensBase * adsMult
            pendingLookPitch += dyPx * sensBase * adsMult * ySign
        }
    }

    fun addGyroDelta(dYawDeg: Float, dPitchDeg: Float) {
        if (!settings.gyroEnabled) return
        val g = settings.gyroSensitivity.toFloat()
        val adsMult = if (adsAmount > 0.4f) 0.72f else 1.0f
        synchronized(inputLock) {
            pendingLookYaw += dYawDeg * g * adsMult
            pendingLookPitch += dPitchDeg * g * adsMult
        }
    }

    fun triggerJump() { pendingJump = true }
    fun triggerReload() { pendingReload = true }
    fun triggerSwap() { pendingSwap = true }
    fun triggerGrenade() { pendingGrenade = true }
    fun triggerUav() { pendingUav = true }

    fun toggleCrouchOrSlide() {
        val speed = sqrt(moveInputX * moveInputX + moveInputY * moveInputY)
        if (!isCrouching && speed > 0.75f && playerY <= 0.01f && slideTimer <= 0f) {
            // CODM-style tactical slide burst!
            slideTimer = 0.55f
            val fwd = forwardXZ()
            val right = rightXZ()
            slideDirX = fwd.x * (-moveInputY) + right.x * moveInputX
            slideDirZ = fwd.z * (-moveInputY) + right.z * moveInputX
            val len = sqrt(slideDirX * slideDirX + slideDirZ * slideDirZ).coerceAtLeast(0.01f)
            slideDirX /= len; slideDirZ /= len
            isCrouching = true
            soundEngine.playFootstep(true)
        } else {
            isCrouching = !isCrouching
        }
    }

    fun getEyeY(): Float = playerY + 1.64f - crouchLerp * 0.54f

    fun getCameraYawWithShake(): Float = playerYaw + (if (screenShakeAmt > 0f) (Random.nextFloat() - 0.5f) * screenShakeAmt * 3f else 0f)
    fun getCameraPitchWithShake(): Float = (playerPitch + recoilKick * 1.4f + (if (screenShakeAmt > 0f) (Random.nextFloat() - 0.5f) * screenShakeAmt * 3f else 0f)).coerceIn(-82f, 82f)

    fun getCurrentFov(): Float {
        val baseFov = settings.fov.toFloat()
        val adsFov = currentStats.adsZoomFov
        return baseFov + (adsFov - baseFov) * adsAmount + sprintAmount * 4.5f
    }

    fun getReloadProgress(): Float {
        return if (reloadTimer > 0f) (1f - reloadTimer / currentStats.reloadSeconds).coerceIn(0f, 1f) else 0f
    }

    fun getSwitchDrop(): Float = switchDrop
    fun getCrouchTilt(): Float = if (slideTimer > 0f) 0.85f else 0f

    fun tick(rawDt: Float) {
        val dt = rawDt.coerceIn(0.001f, 0.05f)
        fpsFrames++
        fpsTimer += dt
        if (fpsTimer >= 0.5f) {
            fpsCounter = (fpsFrames / fpsTimer).toInt().coerceIn(1, 120)
            fpsFrames = 0
            fpsTimer = 0f
        }

        if (paused || matchFinished) return

        matchTimeSec = (matchTimeSec - dt).coerceAtLeast(0f)
        if (matchTimeSec <= 0f) {
            finishMatch(blueScore >= redScore)
            return
        }

        // Decay feedback & timers
        fireCooldown = (fireCooldown - dt).coerceAtLeast(0f)
        muzzleFlash = (muzzleFlash - dt * 16f).coerceAtLeast(0f)
        recoilKick = (recoilKick - dt * 9.5f).coerceAtLeast(0f)
        switchDrop = (switchDrop - dt * 4.8f).coerceAtLeast(0f)
        screenShakeAmt = (screenShakeAmt - dt * 3.5f).coerceAtLeast(0f)
        hitmarkerAlpha = (hitmarkerAlpha - dt * 3.8f).coerceAtLeast(0f)
        damageFlashAlpha = (damageFlashAlpha - dt * 2.2f).coerceAtLeast(0f)
        dynamicLightStr = (dynamicLightStr - dt * 18f).coerceAtLeast(0f)
        if (streakTimer > 0f) {
            streakTimer -= dt
            if (streakTimer <= 0f) streakBanner = ""
        }
        if (uavActiveTimer > 0f) uavActiveTimer = (uavActiveTimer - dt).coerceAtLeast(0f)

        // Apply look deltas
        synchronized(inputLock) {
            playerYaw = (playerYaw + pendingLookYaw) % 360f
            playerPitch = (playerPitch + pendingLookPitch).coerceIn(-80f, 80f)
            pendingLookYaw = 0f
            pendingLookPitch = 0f
        }

        // Player respawn or movement
        if (!playerAlive) {
            playerRespawnTimer -= dt
            if (playerRespawnTimer <= 0f) respawnPlayer()
        } else {
            updatePlayerMovement(dt)
            updateAimAssistAndAutoFire(dt)
            updateWeaponLogic(dt)
            if (regenDelay > 0f) {
                regenDelay -= dt
            } else if (playerHp < 100) {
                playerHp = (playerHp + (dt * 22f).toInt().coerceAtLeast(1)).coerceAtMost(100)
            }
        }

        // Update bots & remote players
        updateActors(dt)
        updateGrenades(dt)
        updateVfx(dt)

        // Fade kill feed
        killFeed.removeAll { it.age > 6.5f }
        for (i in killFeed.indices) {
            val e = killFeed[i]
            killFeed[i] = e.copy(age = e.age + dt)
        }
    }

    private fun updatePlayerMovement(dt: Float) {
        val mx = moveInputX
        val my = moveInputY
        val mag = sqrt(mx * mx + my * my).coerceAtMost(1f)
        val wantSprint = settings.sprintLock && my < -0.78f && !adsHeld && !isCrouching && reloadTimer <= 0f

        val baseSpeed = when {
            slideTimer > 0f -> 10.6f
            isCrouching -> 3.6f
            adsAmount > 0.3f -> 4.3f
            wantSprint -> 8.2f
            else -> 6.3f
        } * currentStats.moveSpeedMult

        var dx = 0f
        var dz = 0f
        if (slideTimer > 0f) {
            slideTimer -= dt
            dx = slideDirX * baseSpeed * dt
            dz = slideDirZ * baseSpeed * dt
            if (slideTimer <= 0f) isCrouching = false
        } else {
            val fwd = forwardXZ()
            val right = rightXZ()
            dx = (fwd.x * (-my) + right.x * mx) * baseSpeed * dt
            dz = (fwd.z * (-my) + right.z * mx) * baseSpeed * dt
        }

        moveWithCollision(dx, dz)

        // Jump & gravity
        if (pendingJump) {
            pendingJump = false
            if (playerY <= 0.01f) {
                playerVy = 6.2f
                isCrouching = false
                slideTimer = 0f
            }
        }
        playerVy -= 17.5f * dt
        playerY += playerVy * dt
        if (playerY < 0f) {
            playerY = 0f
            playerVy = 0f
        }

        val targetCrouch = if (isCrouching) 1f else 0f
        crouchLerp += (targetCrouch - crouchLerp) * (dt * 12f).coerceAtMost(1f)

        val targetSprint = if (wantSprint && mag > 0.5f && !fireHeld) 1f else 0f
        sprintAmount += (targetSprint - sprintAmount) * (dt * 10f).coerceAtMost(1f)

        // Viewmodel bob & footstep audio
        val bobTarget = if (playerY <= 0.01f && mag > 0.1f && slideTimer <= 0f) mag * (if (wantSprint) 1.3f else 0.9f) else 0f
        bobAmp += (bobTarget - bobAmp) * (dt * 9f).coerceAtMost(1f)
        bobPhase += dt * (if (wantSprint) 11.5f else 8.2f) * mag + dt * 1.4f
        if (playerY <= 0.01f && mag > 0.25f && slideTimer <= 0f) {
            footstepAccum += dt * (if (wantSprint) 3.1f else 2.2f)
            if (footstepAccum >= 1f) {
                footstepAccum = 0f
                soundEngine.playFootstep(wantSprint)
            }
        }
    }

    private fun moveWithCollision(dx: Float, dz: Float) {
        val radius = 0.42f
        val limit = map.halfSize - radius - 0.1f

        val nx = (playerX + dx).coerceIn(-limit, limit)
        if (!collidesWithMap(nx, playerZ, radius)) playerX = nx

        val nz = (playerZ + dz).coerceIn(-limit, limit)
        if (!collidesWithMap(playerX, nz, radius)) playerZ = nz
    }

    private fun collidesWithMap(cx: Float, cz: Float, rad: Float): Boolean {
        for (b in map.boxes) {
            if (!b.collidable || b.minY > 1.3f) continue
            if (cx + rad > b.minX && cx - rad < b.maxX && cz + rad > b.minZ && cz - rad < b.maxZ) {
                return true
            }
        }
        return false
    }

    private fun updateAimAssistAndAutoFire(dt: Float) {
        val dir = lookDirection()
        val eyeY = getEyeY()
        var bestTarget: ActorEntity? = null
        var bestDot = 0.985f // ~10 degree cone
        var lockedExact = false

        synchronized(actors) {
            for (a in actors) {
                if (!a.alive || !a.isEnemy) continue
                val tx = a.x - playerX
                val ty = (a.y + 1.25f) - eyeY
                val tz = a.z - playerZ
                val dist = sqrt(tx * tx + ty * ty + tz * tz)
                if (dist > 48f || dist < 0.5f) continue
                val dot = (tx * dir.x + ty * dir.y + tz * dir.z) / dist
                if (dot > bestDot) {
                    if (!hasWallBetween(playerX, eyeY, playerZ, a.x, a.y + 1.25f, a.z)) {
                        bestDot = dot
                        bestTarget = a
                        if (dot > 0.9965f) lockedExact = true
                    }
                }
            }
        }
        enemyUnderCrosshair = lockedExact

        // Subtle magnetic Aim Assist
        if (settings.aimAssist && bestTarget != null && (adsAmount > 0.2f || fireHeld)) {
            val t = bestTarget!!
            val dx = t.x - playerX
            val dz = t.z - playerZ
            val dy = (t.y + (if (t.crouching) 0.95f else 1.28f)) - eyeY
            val horiz = sqrt(dx * dx + dz * dz).coerceAtLeast(0.01f)
            val targetYaw = (-atan2(dx, -dz) * 180.0 / PI).toFloat()
            val targetPitch = (atan2(dy, horiz) * 180.0 / PI).toFloat()
            val yawDiff = wrapAngle(targetYaw - playerYaw)
            val pitchDiff = targetPitch - playerPitch
            val pull = dt * (if (adsAmount > 0.5f) 4.2f else 2.2f)
            playerYaw += yawDiff * pull.coerceAtMost(0.25f)
            playerPitch = (playerPitch + pitchDiff * pull.coerceAtMost(0.25f)).coerceIn(-80f, 80f)
        }
    }

    private fun updateWeaponLogic(dt: Float) {
        val stats = currentStats
        val adsTarget = if (adsHeld && reloadTimer <= 0f) 1f else 0f
        adsAmount += (adsTarget - adsAmount) * (dt / stats.base.adsTime).coerceAtMost(1f)

        val baseSpread = stats.spreadHip + (stats.spreadAds - stats.spreadHip) * adsAmount
        currentSpread += (baseSpread - currentSpread) * (dt * 12f).coerceAtMost(1f)

        if (pendingSwap) {
            pendingSwap = false
            usingSecondary = !usingSecondary
            reloadTimer = 0f
            switchDrop = 1.0f
            soundEngine.playReloadStage(true)
        }

        if (pendingGrenade && grenadesLeft > 0) {
            pendingGrenade = false
            grenadesLeft--
            throwGrenade()
        }

        if (pendingUav && uavKillsProgress >= 3) {
            pendingUav = false
            uavKillsProgress = 0
            uavActiveTimer = 15f
            streakBanner = "UAV ONLINE — ENEMIES REVEALED"
            streakTimer = 2.6f
            soundEngine.playUav()
        }

        // Reload logic
        if (pendingReload) {
            pendingReload = false
            startReloadIfPossible()
        }
        if (reloadTimer > 0f) {
            reloadTimer -= dt
            if (!reloadHalfSoundPlayed && reloadTimer < stats.reloadSeconds * 0.45f) {
                reloadHalfSoundPlayed = true
                soundEngine.playReloadStage(true)
            }
            if (reloadTimer <= 0f) {
                finishReload()
            }
            return
        }

        val wantFire = fireHeld || (settings.autoFire && enemyUnderCrosshair)
        if (wantFire && fireCooldown <= 0f) {
            val ammo = if (usingSecondary) secondaryAmmo else primaryAmmo
            if (ammo <= 0) {
                soundEngine.playEmpty()
                fireCooldown = 0.25f
                if (settings.autoReload) startReloadIfPossible()
            } else {
                fireWeapon()
            }
        }
    }

    private fun startReloadIfPossible() {
        val stats = currentStats
        val curAmmo = if (usingSecondary) secondaryAmmo else primaryAmmo
        val curRes = if (usingSecondary) secondaryReserve else primaryReserve
        if (curAmmo >= stats.magSize || curRes <= 0 || reloadTimer > 0f) return
        reloadTimer = stats.reloadSeconds
        reloadHalfSoundPlayed = false
        soundEngine.playReloadStage(false)
    }

    private fun finishReload() {
        val stats = currentStats
        if (usingSecondary) {
            val need = stats.magSize - secondaryAmmo
            val take = need.coerceAtMost(secondaryReserve)
            secondaryAmmo += take
            secondaryReserve -= take
        } else {
            val need = stats.magSize - primaryAmmo
            val take = need.coerceAtMost(primaryReserve)
            primaryAmmo += take
            primaryReserve -= take
        }
        reloadTimer = 0f
    }

    private fun fireWeapon() {
        val stats = currentStats
        if (usingSecondary) secondaryAmmo-- else primaryAmmo--
        fireCooldown = 60f / stats.base.rpm
        muzzleFlash = 1.0f
        recoilKick = (recoilKick + 0.85f).coerceAtMost(1.8f)
        playerPitch = (playerPitch + stats.recoilPitch * (if (adsAmount > 0.5f) 0.65f else 1f)).coerceAtMost(80f)
        playerYaw += (Random.nextFloat() - 0.5f) * 2f * stats.recoilYaw * (if (adsAmount > 0.5f) 0.65f else 1f)
        screenShakeAmt = (screenShakeAmt + (if (stats.base.category == WeaponCategory.SNIPER || stats.base.category == WeaponCategory.SHOTGUN) 0.55f else 0.14f) * settings.screenShake.toFloat()).coerceAtMost(1.2f)
        currentSpread = (currentSpread + 0.9f).coerceAtMost(8f)

        soundEngine.playGunshot(stats.base.soundKey, stats.suppressed, 1.0f)

        val eyeY = getEyeY()
        val dir = lookDirection()
        val right = rightXZ()
        val muzzleX = playerX + dir.x * 0.65f + right.x * 0.16f
        val muzzleY = eyeY - 0.11f + dir.y * 0.65f
        val muzzleZ = playerZ + dir.z * 0.65f + right.z * 0.16f

        // Dynamic warm muzzle-flash point light!
        if (!stats.suppressed) {
            dynamicLightX = muzzleX; dynamicLightY = muzzleY; dynamicLightZ = muzzleZ
            dynamicLightStr = 3.2f
            dynamicLightR = 1.0f; dynamicLightG = 0.78f; dynamicLightB = 0.30f
        }

        // Eject spinning brass shell casing!
        if (settings.particlesEnabled) {
            particles += ParticleVfx(
                x = muzzleX - dir.x * 0.2f + right.x * 0.08f,
                y = muzzleY + 0.02f,
                z = muzzleZ - dir.z * 0.2f + right.z * 0.08f,
                vx = right.x * (2.1f + Random.nextFloat() * 0.9f) + (Random.nextFloat() - 0.5f) * 0.4f,
                vy = 1.8f + Random.nextFloat() * 0.7f,
                vz = right.z * (2.1f + Random.nextFloat() * 0.9f),
                r = 0.95f, g = 0.78f, b = 0.25f,
                size = 0.04f,
                life = 0.55f, maxLife = 0.55f,
                gravity = 12f
            )
        }

        repeat(stats.base.pellets) {
            val spreadRad = (currentSpread * PI / 180.0).toFloat()
            val sx = (Random.nextFloat() - 0.5f) * 2f * spreadRad
            val sy = (Random.nextFloat() - 0.5f) * 2f * spreadRad
            val sDir = Vec3(dir.x + right.x * sx, dir.y + sy, dir.z + right.z * sx).normalized()
            resolveBulletRay(playerX, eyeY, playerZ, sDir, muzzleX, muzzleY, muzzleZ, stats)
        }
    }

    private fun resolveBulletRay(
        ox: Float, oy: Float, oz: Float,
        dir: Vec3,
        mx: Float, my: Float, mz: Float,
        stats: ComputedWeaponStats
    ) {
        val maxRange = 68f
        var closestWall = maxRange
        for (b in map.boxes) {
            if (!b.collidable) continue
            val t = b.intersectsRay(ox, oy, oz, dir.x, dir.y, dir.z, closestWall)
            if (t != null && t < closestWall) closestWall = t
        }

        var hitActor: ActorEntity? = null
        var hitDist = closestWall
        var hitHead = false

        synchronized(actors) {
            for (a in actors) {
                if (!a.alive || !a.isEnemy) continue
                val hHeight = if (a.crouching) 1.28f else 1.82f
                val headCenterY = a.y + hHeight - 0.16f
                // Sphere check for head (generous crisp headshot feel!)
                val tHead = raySphere(ox, oy, oz, dir.x, dir.y, dir.z, a.x, headCenterY, a.z, 0.26f)
                if (tHead != null && tHead < hitDist) {
                    hitDist = tHead
                    hitActor = a
                    hitHead = true
                    continue
                }
                // Capsule/box check for torso & legs
                val bodyBox = Box3D(a.x - 0.36f, a.y, a.z - 0.36f, a.x + 0.36f, a.y + hHeight - 0.20f, a.z + 0.36f, MapTexture.CONCRETE)
                val tBody = bodyBox.intersectsRay(ox, oy, oz, dir.x, dir.y, dir.z, hitDist)
                if (tBody != null && tBody < hitDist) {
                    hitDist = tBody
                    hitActor = a
                    hitHead = false
                }
            }
        }

        val endX = ox + dir.x * hitDist
        val endY = oy + dir.y * hitDist
        val endZ = oz + dir.z * hitDist

        // Glowing bullet tracer streak
        if (settings.particlesEnabled) {
            tracers += TracerVfx(mx, my, mz, endX, endY, endZ, 1.0f, 0.85f, 0.42f, 0.085f, 0.085f)
        }

        val actor = hitActor
        if (actor != null) {
            val falloff = (1f - (hitDist / 65f) * 0.32f).coerceIn(0.6f, 1f)
            val dmg = (stats.actualDamage * falloff * (if (hitHead) 2.15f else 1f)).toInt().coerceAtLeast(1)
            actor.hp = (actor.hp - dmg).coerceAtLeast(0)
            actor.hitFlash = 1.0f
            actor.pingRadarTimer = 2.0f

            hitmarkerAlpha = 1.0f
            hitmarkerHeadshot = hitHead
            hitmarkerKill = actor.hp <= 0
            soundEngine.playHit(hitHead)

            // Impact blood/spark burst VFX
            if (settings.particlesEnabled) {
                repeat(if (hitHead) 10 else 6) {
                    particles += ParticleVfx(
                        endX, endY, endZ,
                        (Random.nextFloat() - 0.5f) * 5.2f,
                        Random.nextFloat() * 3.8f,
                        (Random.nextFloat() - 0.5f) * 5.2f,
                        if (hitHead) 1.0f else 0.9f,
                        if (hitHead) 0.78f else 0.14f,
                        0.12f,
                        size = 0.09f,
                        life = 0.28f, maxLife = 0.28f,
                        gravity = 8f, additive = hitHead
                    )
                }
            }

            if (isMultiplayerMatch && !actor.isBot) {
                onCombatEvent?.invoke(
                    MatchEvent(
                        senderUid = localUid,
                        targetUid = actor.id,
                        eventType = if (actor.hp <= 0) "kill" else "hit",
                        damage = dmg.toLong(),
                        headshot = hitHead,
                        weaponName = stats.base.name,
                        x = playerX.toDouble(), y = oy.toDouble(), z = playerZ.toDouble()
                    )
                )
            }

            if (actor.hp <= 0) {
                handleKill(actor, stats.base.name, hitHead)
            }
        } else if (hitDist < maxRange - 0.1f && settings.particlesEnabled) {
            // Wall concrete spark & dust puff
            repeat(5) {
                particles += ParticleVfx(
                    endX, endY, endZ,
                    (Random.nextFloat() - 0.5f) * 3.5f - dir.x * 1.5f,
                    Random.nextFloat() * 2.5f + 0.5f,
                    (Random.nextFloat() - 0.5f) * 3.5f - dir.z * 1.5f,
                    1.0f, 0.85f, 0.55f,
                    size = 0.075f, life = 0.22f, maxLife = 0.22f, gravity = 10f, additive = true
                )
            }
        }
    }

    private fun handleKill(victim: ActorEntity, weaponName: String, headshot: Boolean) {
        victim.alive = false
        victim.deathProgress = 0.01f
        victim.respawnTimer = 3.2f
        victim.deaths++
        playerKills++
        killStreak++
        uavKillsProgress = (uavKillsProgress + 1).coerceAtMost(3)
        blueScore++

        soundEngine.playKill()
        addKillFeed(localCallsign, victim.name, weaponName, headshot, true)

        val banner = when (killStreak) {
            2 -> "DOUBLE KILL"
            3 -> "TRIPLE KILL • UAV READY"
            4 -> "FURY KILL"
            5 -> "RUTHLESS!"
            else -> if (headshot) "HEADSHOT" else ""
        }
        if (banner.isNotEmpty()) {
            streakBanner = banner
            streakTimer = 2.2f
        }

        if (blueScore >= scoreLimit) {
            finishMatch(true)
        } else if (isMultiplayerMatch) {
            onScoreChanged?.invoke(blueScore, redScore, false)
        }
    }

    private fun throwGrenade() {
        val dir = lookDirection()
        val eyeY = getEyeY()
        grenades += GrenadeEntity(
            x = playerX + dir.x * 0.6f,
            y = eyeY - 0.15f,
            z = playerZ + dir.z * 0.6f,
            vx = dir.x * 15.5f,
            vy = dir.y * 12f + 4.8f,
            vz = dir.z * 15.5f,
            fuse = 1.9f,
            fromPlayer = true
        )
        soundEngine.playGrenadePin()
    }

    private fun updateGrenades(dt: Float) {
        val it = grenades.iterator()
        while (it.hasNext()) {
            val g = it.next()
            g.vy -= 18f * dt
            val nx = g.x + g.vx * dt
            val ny = g.y + g.vy * dt
            val nz = g.z + g.vz * dt
            if (collidesWithMap(nx, g.z, 0.22f)) g.vx *= -0.45f else g.x = nx
            if (collidesWithMap(g.x, nz, 0.22f)) g.vz *= -0.45f else g.z = nz
            if (ny < 0.14f) {
                g.y = 0.14f
                g.vy *= -0.42f
                g.vx *= 0.72f
                g.vz *= 0.72f
            } else {
                g.y = ny
            }
            g.fuse -= dt
            if (g.fuse <= 0f) {
                spawnExplosion(g.x, g.y, g.z, g.fromPlayer)
                it.remove()
            }
        }
    }

    private fun spawnExplosion(ex: Float, ey: Float, ez: Float, fromPlayer: Boolean) {
        val distToPlayer = sqrt((ex - playerX) * (ex - playerX) + (ez - playerZ) * (ez - playerZ))
        val volScale = (1f - distToPlayer / 35f).coerceIn(0.25f, 1.0f)
        soundEngine.playExplosion(volScale)
        screenShakeAmt = (screenShakeAmt + volScale * 1.15f * settings.screenShake.toFloat()).coerceAtMost(1.4f)

        dynamicLightX = ex; dynamicLightY = ey + 0.8f; dynamicLightZ = ez
        dynamicLightStr = 12f
        dynamicLightR = 1.0f; dynamicLightG = 0.55f; dynamicLightB = 0.15f

        if (settings.particlesEnabled) {
            repeat(34) {
                val isFire = it < 20
                particles += ParticleVfx(
                    ex, ey + 0.35f, ez,
                    (Random.nextFloat() - 0.5f) * (if (isFire) 11f else 15f),
                    Random.nextFloat() * 10f + 1.5f,
                    (Random.nextFloat() - 0.5f) * (if (isFire) 11f else 15f),
                    if (isFire) 1.0f else 0.25f,
                    if (isFire) Random.nextFloat() * 0.6f + 0.25f else 0.25f,
                    if (isFire) 0.10f else 0.25f,
                    size = if (isFire) 0.55f + Random.nextFloat() * 0.45f else 0.22f,
                    life = if (isFire) 0.55f else 0.85f,
                    maxLife = if (isFire) 0.55f else 0.85f,
                    gravity = if (isFire) -2.5f else 12f,
                    additive = isFire
                )
            }
        }

        if (fromPlayer) {
            if (isMultiplayerMatch) {
                onCombatEvent?.invoke(
                    MatchEvent(
                        senderUid = localUid, targetUid = "area", eventType = "grenade",
                        damage = 0, headshot = false, weaponName = "FRAG",
                        x = ex.toDouble(), y = ey.toDouble(), z = ez.toDouble()
                    )
                )
            }
            synchronized(actors) {
                for (a in actors) {
                    if (!a.alive || !a.isEnemy) continue
                    val d = sqrt((a.x - ex) * (a.x - ex) + (a.z - ez) * (a.z - ez))
                    if (d < 6.8f) {
                        val dmg = ((1f - d / 6.8f) * 145f).toInt().coerceAtLeast(18)
                        a.hp = (a.hp - dmg).coerceAtLeast(0)
                        a.hitFlash = 1f
                        hitmarkerAlpha = 1f
                        hitmarkerKill = a.hp <= 0
                        if (a.hp <= 0) handleKill(a, "FRAG", false)
                    }
                }
            }
        }
        // Self splash damage if standing right on grenade
        if (playerAlive && distToPlayer < 4.5f) {
            val selfDmg = ((1f - distToPlayer / 4.5f) * 65f).toInt()
            if (selfDmg > 5) damagePlayer(selfDmg, ex, ez, "FRAG", "self")
        }
    }

    private fun updateActors(dt: Float) {
        synchronized(actors) {
            for (a in actors) {
                a.hitFlash = (a.hitFlash - dt * 6f).coerceAtLeast(0f)
                a.pingRadarTimer = (a.pingRadarTimer - dt).coerceAtLeast(0f)
                if (a.firingTimer > 0f) {
                    a.firingTimer -= dt
                    if (a.firingTimer <= 0f) a.firing = false
                }

                if (!a.alive) {
                    a.deathProgress = (a.deathProgress + dt * 2.8f).coerceAtMost(1f)
                    if (a.isBot) {
                        a.respawnTimer -= dt
                        if (a.respawnTimer <= 0f) {
                            val spawns = if (a.team == "red") map.redSpawns else map.blueSpawns
                            val sp = spawns[Random.nextInt(spawns.size)]
                            a.x = sp.x + Random.nextFloat() * 1.5f - 0.75f
                            a.z = sp.z + Random.nextFloat() * 1.5f - 0.75f
                            a.hp = 100
                            a.alive = true
                            a.deathProgress = 0f
                            a.waypointIdx = Random.nextInt(map.waypoints.size)
                        }
                    }
                    continue
                }

                if (!a.isBot) {
                    // Smooth interpolation for remote real human players!
                    val lerp = (dt * 12f).coerceAtMost(1f)
                    val prevX = a.x; val prevZ = a.z
                    a.x += (a.targetX - a.x) * lerp
                    a.y += (a.targetY - a.y) * lerp
                    a.z += (a.targetZ - a.z) * lerp
                    a.yaw += wrapAngle(a.targetYaw - a.yaw) * lerp
                    val spd = sqrt((a.x - prevX) * (a.x - prevX) + (a.z - prevZ) * (a.z - prevZ)) / dt
                    a.moveSpeedNorm = (spd / 6f).coerceIn(0f, 1.1f)
                    a.movePhase += dt * (2f + a.moveSpeedNorm * 7f)
                    continue
                }

                // ---- Smart Tactical AI Bot ----
                updateBotAI(a, dt)
            }
        }
    }

    private fun updateBotAI(bot: ActorEntity, dt: Float) {
        bot.aiDecisionTimer -= dt
        if (bot.aiDecisionTimer <= 0f) {
            bot.aiDecisionTimer = 0.8f + Random.nextFloat() * 1.2f
            bot.aiStrafeDir = if (Random.nextBoolean()) 1f else -1f
        }

        // Find closest visible enemy target (player or opposing bot)
        var targetX = 0f; var targetZ = 0f; var targetDist = 999f
        var targetingPlayer = false
        var targetBot: ActorEntity? = null

        if (bot.isEnemy && playerAlive) {
            val d = sqrt((playerX - bot.x) * (playerX - bot.x) + (playerZ - bot.z) * (playerZ - bot.z))
            if (d < 34f && !hasWallBetween(bot.x, 1.35f, bot.z, playerX, getEyeY(), playerZ)) {
                targetDist = d; targetX = playerX; targetZ = playerZ; targetingPlayer = true
            }
        }
        for (other in actors) {
            if (other === bot || !other.alive || other.team == bot.team) continue
            val d = sqrt((other.x - bot.x) * (other.x - bot.x) + (other.z - bot.z) * (other.z - bot.z))
            if (d < targetDist && d < 32f && !hasWallBetween(bot.x, 1.35f, bot.z, other.x, 1.35f, other.z)) {
                targetDist = d; targetX = other.x; targetZ = other.z; targetingPlayer = false; targetBot = other
            }
        }

        val hasTarget = targetDist < 900f
        if (hasTarget) {
            // Face enemy & strafe tactically
            val desiredYaw = (-atan2(targetX - bot.x, -(targetZ - bot.z)) * 180.0 / PI).toFloat()
            bot.yaw += wrapAngle(desiredYaw - bot.yaw) * (dt * 7.5f).coerceAtMost(1f)
            val strafeX = cos(bot.yaw * PI / 180.0).toFloat() * bot.aiStrafeDir
            val strafeZ = sin(bot.yaw * PI / 180.0).toFloat() * bot.aiStrafeDir
            val step = 3.2f * dt
            if (!collidesWithMap(bot.x + strafeX * step, bot.z, 0.45f)) bot.x += strafeX * step
            if (!collidesWithMap(bot.x, bot.z + strafeZ * step, 0.45f)) bot.z += strafeZ * step
            bot.moveSpeedNorm = 0.72f
            bot.movePhase += dt * 7.5f

            bot.aiFireCooldown -= dt
            if (bot.aiFireCooldown <= 0f) {
                bot.aiFireCooldown = 0.42f + Random.nextFloat() * 0.45f
                bot.firing = true
                bot.firingTimer = 0.11f
                bot.pingRadarTimer = 2.2f

                val w = GameCatalog.weaponById(bot.weaponId)
                val distScale = (1f - targetDist / 40f).coerceIn(0.22f, 0.8f)
                if (settings.particlesEnabled) {
                    tracers += TracerVfx(bot.x, 1.35f, bot.z, targetX + (Random.nextFloat() - 0.5f) * 0.7f, 1.25f, targetZ + (Random.nextFloat() - 0.5f) * 0.7f, 1.0f, 0.38f, 0.25f, 0.08f, 0.08f)
                }
                if (distScale > 0.35f) soundEngine.playGunshot(w.soundKey, false, distScale * 0.4f)

                val hitChance = (0.48f - targetDist * 0.008f).coerceIn(0.14f, 0.48f)
                if (Random.nextFloat() < hitChance) {
                    val botDmg = (w.baseDamage * 0.42f).toInt().coerceIn(6, 18)
                    if (targetingPlayer) {
                        damagePlayer(botDmg, bot.x, bot.z, w.name, bot.name)
                    } else if (targetBot != null) {
                        targetBot.hp -= botDmg
                        targetBot.hitFlash = 0.9f
                        if (targetBot.hp <= 0) {
                            targetBot.alive = false
                            targetBot.deathProgress = 0.01f
                            targetBot.respawnTimer = 3.2f
                            targetBot.deaths++
                            bot.kills++
                            if (bot.team == "blue") blueScore++ else redScore++
                            addKillFeed(bot.name, targetBot.name, w.name, false, bot.team == "blue")
                            if (blueScore >= scoreLimit) finishMatch(true)
                            else if (redScore >= scoreLimit) finishMatch(false)
                        }
                    }
                }
            }
        } else {
            // Patrol arena waypoints
            val wp = map.waypoints[bot.waypointIdx % map.waypoints.size]
            val dx = wp.x - bot.x
            val dz = wp.z - bot.z
            val d = sqrt(dx * dx + dz * dz)
            if (d < 1.8f) {
                bot.waypointIdx = Random.nextInt(map.waypoints.size)
            } else {
                val nx = dx / d; val nz = dz / d
                val spd = 4.5f * dt
                val desiredYaw = (-atan2(nx, -nz) * 180.0 / PI).toFloat()
                bot.yaw += wrapAngle(desiredYaw - bot.yaw) * (dt * 6f).coerceAtMost(1f)
                if (!collidesWithMap(bot.x + nx * spd, bot.z, 0.48f)) bot.x += nx * spd else bot.waypointIdx = Random.nextInt(map.waypoints.size)
                if (!collidesWithMap(bot.x, bot.z + nz * spd, 0.48f)) bot.z += nz * spd else bot.waypointIdx = Random.nextInt(map.waypoints.size)
                bot.moveSpeedNorm = 0.92f
                bot.movePhase += dt * 8.4f
            }
        }
    }

    private fun damagePlayer(amount: Int, srcX: Float, srcZ: Float, weaponName: String, attackerName: String) {
        if (!playerAlive || matchFinished) return
        playerHp = (playerHp - amount).coerceAtLeast(0)
        regenDelay = 4.2f
        damageFlashAlpha = (damageFlashAlpha + 0.55f).coerceAtMost(1.0f)
        screenShakeAmt = (screenShakeAmt + 0.25f * settings.screenShake.toFloat()).coerceAtMost(1.0f)

        // Compute directional damage indicator relative to player facing
        val toSrcYaw = (-atan2(srcX - playerX, -(srcZ - playerZ)) * 180.0 / PI).toFloat()
        damageAngleDeg = wrapAngle(toSrcYaw - playerYaw)

        if (playerHp <= 0) {
            playerAlive = false
            playerDeaths++
            killStreak = 0
            playerRespawnTimer = 2.6f
            redScore++
            addKillFeed(attackerName, localCallsign, weaponName, false, false)
            if (redScore >= scoreLimit) finishMatch(false)
            else if (isMultiplayerMatch) onScoreChanged?.invoke(blueScore, redScore, false)
        }
    }

    private fun respawnPlayer() {
        val sp = map.blueSpawns[Random.nextInt(map.blueSpawns.size)]
        playerX = sp.x; playerY = 0f; playerZ = sp.z; playerYaw = 0f; playerPitch = 0f
        playerHp = 100
        playerAlive = true
        primaryAmmo = primaryStats.magSize
        primaryReserve = primaryStats.base.reserveAmmo
        secondaryAmmo = secondaryStats.magSize
        grenadesLeft = 2
        reloadTimer = 0f
        damageFlashAlpha = 0f
    }

    private fun finishMatch(won: Boolean) {
        if (matchFinished) return
        matchFinished = true
        matchWon = won
        if (!scoreReportedFinished) {
            scoreReportedFinished = true
            onScoreChanged?.invoke(blueScore, redScore, true)
        }
    }

    private fun addKillFeed(killer: String, victim: String, weapon: String, hs: Boolean, ally: Boolean) {
        killFeed.add(0, KillFeedEntry(killFeedId++, killer, victim, weapon, hs, ally))
        if (killFeed.size > 4) killFeed.removeAt(killFeed.lastIndex)
    }

    private fun updateVfx(dt: Float) {
        val ti = tracers.iterator()
        while (ti.hasNext()) {
            val t = ti.next()
            t.life -= dt
            if (t.life <= 0f) ti.remove()
        }
        val pi = particles.iterator()
        while (pi.hasNext()) {
            val p = pi.next()
            p.life -= dt
            if (p.life <= 0f) {
                pi.remove()
            } else {
                p.vy -= p.gravity * dt
                p.x += p.vx * dt
                p.y += p.vy * dt
                p.z += p.vz * dt
                if (p.y < 0.03f) {
                    p.y = 0.03f
                    p.vy *= -0.3f
                    p.vx *= 0.65f
                    p.vz *= 0.65f
                }
            }
        }
    }

    private fun hasWallBetween(x1: Float, y1: Float, z1: Float, x2: Float, y2: Float, z2: Float): Boolean {
        val dx = x2 - x1; val dy = y2 - y1; val dz = z2 - z1
        val dist = sqrt(dx * dx + dy * dy + dz * dz)
        if (dist < 0.2f) return false
        val nx = dx / dist; val ny = dy / dist; val nz = dz / dist
        for (b in map.boxes) {
            if (!b.collidable) continue
            if (b.intersectsRay(x1, y1, z1, nx, ny, nz, dist - 0.2f) != null) return true
        }
        return false
    }

    private fun raySphere(ox: Float, oy: Float, oz: Float, dx: Float, dy: Float, dz: Float, cx: Float, cy: Float, cz: Float, r: Float): Float? {
        val lx = ox - cx; val ly = oy - cy; val lz = oz - cz
        val b = 2f * (lx * dx + ly * dy + lz * dz)
        val c = lx * lx + ly * ly + lz * lz - r * r
        val disc = b * b - 4f * c
        if (disc < 0f) return null
        val t = (-b - sqrt(disc)) * 0.5f
        return if (t >= 0f) t else null
    }

    private fun forwardXZ(): Vec3 {
        val rad = (playerYaw * PI / 180.0).toFloat()
        return Vec3(-sin(rad), 0f, -cos(rad))
    }

    private fun rightXZ(): Vec3 {
        val rad = (playerYaw * PI / 180.0).toFloat()
        return Vec3(cos(rad), 0f, -sin(rad))
    }

    private fun lookDirection(): Vec3 {
        val yawR = (playerYaw * PI / 180.0).toFloat()
        val pitchR = (playerPitch * PI / 180.0).toFloat()
        val cp = cos(pitchR)
        return Vec3(-sin(yawR) * cp, sin(pitchR), -cos(yawR) * cp).normalized()
    }

    private fun wrapAngle(a: Float): Float {
        var r = a % 360f
        if (r > 180f) r -= 360f
        if (r < -180f) r += 360f
        return r
    }

    fun buildLocalPlayerState(memberUids: List<String>): MatchPlayerState = MatchPlayerState(
        playerUid = localUid,
        displayName = localCallsign,
        team = playerTeam,
        operatorId = localOperatorId,
        weaponId = currentStats.base.id,
        camoId = currentStats.camoId,
        x = playerX.toDouble(),
        y = playerY.toDouble(),
        z = playerZ.toDouble(),
        yaw = playerYaw.toDouble(),
        pitch = playerPitch.toDouble(),
        hp = playerHp.toLong(),
        alive = playerAlive,
        crouching = isCrouching,
        firing = muzzleFlash > 0.25f,
        kills = playerKills.toLong(),
        deaths = playerDeaths.toLong(),
        memberUids = memberUids
    )

    fun snapshot(): HudSnapshot {
        val blips = mutableListOf<MinimapBlip>()
        val scores = mutableListOf<ScoreRow>()
        scores += ScoreRow(localCallsign, playerTeam, playerKills, playerDeaths, true)
        synchronized(actors) {
            for (a in actors) {
                scores += ScoreRow(a.name, a.team, a.kills, a.deaths, false)
                if (!a.alive) continue
                if (!a.isEnemy || uavActiveTimer > 0f || a.pingRadarTimer > 0f) {
                    blips += MinimapBlip(a.x, a.z, a.isEnemy, a.yaw)
                }
            }
        }
        val stats = currentStats
        val attCount = listOf(stats.opticId, stats.muzzleId, stats.barrelId, stats.underbarrelId, stats.magazineId, stats.stockId)
            .count { it != "iron" && it != "none" && !it.startsWith("std_") }

        return HudSnapshot(
            hp = playerHp,
            ammo = if (usingSecondary) secondaryAmmo else primaryAmmo,
            maxAmmo = stats.magSize,
            reserve = if (usingSecondary) secondaryReserve else primaryReserve,
            reloading = reloadTimer > 0f,
            reloadProgress = getReloadProgress(),
            usingSecondary = usingSecondary,
            weaponName = stats.base.name,
            attachmentCount = attCount,
            isAds = adsAmount > 0.45f,
            isSniperScoped = stats.base.category == WeaponCategory.SNIPER && adsAmount > 0.72f,
            isSprinting = sprintAmount > 0.4f,
            isCrouching = isCrouching,
            grenadesLeft = grenadesLeft,
            uavReady = uavKillsProgress >= 3,
            uavActiveSeconds = uavActiveTimer,
            blueScore = blueScore,
            redScore = redScore,
            scoreLimit = scoreLimit,
            timeRemainingSec = matchTimeSec.toInt(),
            playerKills = playerKills,
            playerDeaths = playerDeaths,
            streakBanner = streakBanner,
            hitmarkerAlpha = hitmarkerAlpha,
            hitmarkerKill = hitmarkerKill,
            hitmarkerHeadshot = hitmarkerHeadshot,
            damageFlashAlpha = damageFlashAlpha,
            damageAngleDeg = damageAngleDeg,
            enemyUnderCrosshair = enemyUnderCrosshair,
            crosshairSpreadPx = (8f + currentSpread * 6.5f).coerceIn(6f, 44f),
            fps = fpsCounter,
            playerX = playerX,
            playerZ = playerZ,
            playerYaw = playerYaw,
            mapHalfSize = map.halfSize,
            blips = blips,
            killFeed = killFeed.toList(),
            matchFinished = matchFinished,
            matchWon = matchWon,
            paused = paused,
            scoreboard = scores.sortedByDescending { it.kills },
            modeLabel = mode,
            mapName = GameCatalog.mapById(mapId).name
        )
    }
}
