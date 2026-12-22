package com.example.game

import android.opengl.GLES20
import android.opengl.Matrix
import com.example.data.ComputedWeaponStats
import com.example.data.WeaponCategory
import kotlin.math.cos
import kotlin.math.sin

/**
 * Renders ultra-detailed 3D weapons for both:
 * 1) First-person viewmodel (with ADS zoom centering, sprint tilt, sway, recoil kick, reload dip/rack)
 * 2) Gunsmith 3D interactive rotating turntable preview
 * Dynamically swaps Optic, Muzzle, Barrel, Underbarrel, Laser, Magazine, Stock, and Camo!
 */
class WeaponRenderer(
    private val cube: Mesh,
    private val cylinder: Mesh,
    private val sphere: Mesh
) {
    private val model = FloatArray(16)
    private val part = FloatArray(16)
    private val mvp = FloatArray(16)

    fun drawWeaponGeometry(
        prog: Shaders.LitProgram,
        vpMatrix: FloatArray,
        rootMatrix: FloatArray,
        stats: ComputedWeaponStats,
        muzzleFlash: Float,
        reloadProgress: Float,
        showArms: Boolean
    ) {
        GLES20.glUseProgram(prog.id)
        GLES20.glUniform1f(prog.uUseTex, 0f)
        GLES20.glUniform1f(prog.uAlpha, 1f)

        val camo = stats.camoColorRgb
        val cr = camo[0]; val cg = camo[1]; val cb = camo[2]
        val darkR = 0.11f; val darkG = 0.12f; val darkB = 0.14f
        val gunmetalR = 0.22f; val gunmetalG = 0.24f; val gunmetalB = 0.27f

        val isSniper = stats.base.category == WeaponCategory.SNIPER
        val isShotgun = stats.base.category == WeaponCategory.SHOTGUN
        val isSmg = stats.base.category == WeaponCategory.SMG
        val isAk = stats.base.id == "ak47_van"
        val isPistol = stats.base.category == WeaponCategory.PISTOL

        val recW = if (isSmg) 0.056f else if (isPistol) 0.044f else 0.068f
        val recH = if (isPistol) 0.065f else if (isSniper) 0.088f else 0.095f
        val recL = if (isPistol) 0.26f else if (isSmg) 0.34f else if (isSniper) 0.56f else 0.44f

        val barrelExtra = when (stats.barrelId) {
            "owc_marksman" -> 0.20f
            "cqb_short" -> -0.11f
            else -> 0f
        }
        val baseBarrelLen = (stats.base.muzzleLength + barrelExtra).coerceIn(0.18f, 0.98f)

        fun drawBox(
            tx: Float, ty: Float, tz: Float,
            sx: Float, sy: Float, sz: Float,
            r: Float, g: Float, b: Float,
            rx: Float = 0f, ry: Float = 0f, rz: Float = 0f,
            spec: Float = 0.48f, emissive: Float = 0f
        ) {
            System.arraycopy(rootMatrix, 0, part, 0, 16)
            Matrix.translateM(part, 0, tx, ty, tz)
            if (rx != 0f) Matrix.rotateM(part, 0, rx, 1f, 0f, 0f)
            if (ry != 0f) Matrix.rotateM(part, 0, ry, 0f, 1f, 0f)
            if (rz != 0f) Matrix.rotateM(part, 0, rz, 0f, 0f, 1f)
            Matrix.scaleM(part, 0, sx, sy, sz)
            Matrix.multiplyMM(mvp, 0, vpMatrix, 0, part, 0)
            GLES20.glUniformMatrix4fv(prog.uMVP, 1, false, mvp, 0)
            GLES20.glUniformMatrix4fv(prog.uModel, 1, false, part, 0)
            GLES20.glUniform3f(prog.uColor, r, g, b)
            GLES20.glUniform1f(prog.uSpec, spec)
            GLES20.glUniform1f(prog.uEmissive, emissive)
            cube.bindAndDraw(prog.aPos, prog.aNormal, prog.aUv)
        }

        fun drawCyl(
            tx: Float, ty: Float, tz: Float,
            rad: Float, len: Float,
            r: Float, g: Float, b: Float,
            rx: Float = 90f, spec: Float = 0.62f, emissive: Float = 0f
        ) {
            System.arraycopy(rootMatrix, 0, part, 0, 16)
            Matrix.translateM(part, 0, tx, ty, tz)
            Matrix.rotateM(part, 0, rx, 1f, 0f, 0f)
            Matrix.scaleM(part, 0, rad * 2f, len, rad * 2f)
            Matrix.multiplyMM(mvp, 0, vpMatrix, 0, part, 0)
            GLES20.glUniformMatrix4fv(prog.uMVP, 1, false, mvp, 0)
            GLES20.glUniformMatrix4fv(prog.uModel, 1, false, part, 0)
            GLES20.glUniform3f(prog.uColor, r, g, b)
            GLES20.glUniform1f(prog.uSpec, spec)
            GLES20.glUniform1f(prog.uEmissive, emissive)
            cylinder.bindAndDraw(prog.aPos, prog.aNormal, prog.aUv)
        }

        // ---- MAIN RECEIVER (forward is -Z in gun space!) ----
        drawBox(0f, 0f, 0f, recW, recH, recL, cr, cg, cb, spec = 0.52f)
        // Upper Picatinny rail
        if (!isPistol) {
            drawBox(0f, recH * 0.5f + 0.011f, -0.02f, recW * 0.62f, 0.022f, recL * 0.92f, darkR, darkG, darkB, spec = 0.55f)
            // Rail notches
            var nz = recL * 0.36f
            while (nz > -recL * 0.42f) {
                drawBox(0f, recH * 0.5f + 0.024f, nz, recW * 0.64f, 0.008f, 0.018f, gunmetalR, gunmetalG, gunmetalB)
                nz -= 0.055f
            }
        }
        // Charging handle / bolt carrier accent
        drawBox(recW * 0.52f, 0.012f, -0.04f, 0.018f, 0.026f, 0.11f, 0.55f, 0.57f, 0.60f, spec = 0.8f)

        // Pistol Grip
        drawBox(0f, -0.105f, recL * 0.32f, recW * 0.68f, 0.15f, 0.068f, darkR, darkG, darkB, rx = -18f, spec = 0.25f)
        // Trigger guard
        drawBox(0f, -0.07f, recL * 0.16f, 0.025f, 0.012f, 0.08f, darkR, darkG, darkB)

        // ---- HANDGUARD & BARREL ----
        val hgLen = if (isPistol) 0.10f else (recL * 0.68f + barrelExtra * 0.45f).coerceIn(0.18f, 0.52f)
        val hgZ = -recL * 0.5f - hgLen * 0.45f
        if (!isPistol) {
            if (isAk) {
                // Warm laminated wood AK handguard!
                drawBox(0f, -0.006f, hgZ, recW * 0.94f, recH * 0.78f, hgLen, 0.52f, 0.29f, 0.14f, spec = 0.32f)
            } else if (isShotgun) {
                // Ribbed pump-action forend
                drawBox(0f, -0.032f, hgZ + 0.02f, recW * 1.05f, 0.065f, hgLen * 0.76f, darkR, darkG, darkB, spec = 0.3f)
            } else {
                drawBox(0f, 0.005f, hgZ, recW * 0.88f, recH * 0.76f, hgLen, cr * 0.92f, cg * 0.92f, cb * 0.92f, spec = 0.52f)
            }
        }

        // Main steel barrel
        val barrelZ = -recL * 0.5f - baseBarrelLen * 0.5f
        drawCyl(0f, 0.016f, barrelZ, if (isShotgun) 0.024f else 0.016f, baseBarrelLen, gunmetalR, gunmetalG, gunmetalB, spec = 0.75f)
        if (isShotgun) {
            // Lower tubular magazine
            drawCyl(0f, -0.024f, barrelZ + 0.03f, 0.020f, baseBarrelLen * 0.88f, darkR, darkG, darkB, spec = 0.6f)
        }

        // ---- MUZZLE ATTACHMENT ----
        var muzzleTipZ = -recL * 0.5f - baseBarrelLen
        when (stats.muzzleId) {
            "mono_suppressor" -> {
                val supLen = 0.24f
                drawCyl(0f, 0.016f, muzzleTipZ - supLen * 0.45f, 0.032f, supLen, 0.09f, 0.10f, 0.11f, spec = 0.42f)
                drawCyl(0f, 0.016f, muzzleTipZ - supLen * 0.88f, 0.034f, 0.025f, 0.22f, 0.24f, 0.28f, spec = 0.7f)
                muzzleTipZ -= supLen
            }
            "compensator" -> {
                drawBox(0f, 0.016f, muzzleTipZ - 0.04f, 0.044f, 0.048f, 0.09f, 0.15f, 0.16f, 0.18f, spec = 0.65f)
                muzzleTipZ -= 0.08f
            }
            "flash_guard" -> {
                drawCyl(0f, 0.016f, muzzleTipZ - 0.04f, 0.024f, 0.08f, 0.18f, 0.19f, 0.22f, spec = 0.7f)
                muzzleTipZ -= 0.08f
            }
        }

        // ---- OPTIC ATTACHMENT ----
        if (!isPistol) {
            val optY = recH * 0.5f + 0.052f
            when (stats.opticId) {
                "iron" -> {
                    // Front & rear tactical iron sight posts
                    drawBox(0f, recH * 0.5f + 0.038f, recL * 0.30f, 0.036f, 0.038f, 0.024f, darkR, darkG, darkB)
                    drawBox(0f, recH * 0.5f + 0.048f, -recL * 0.5f - baseBarrelLen * 0.45f, 0.012f, 0.052f, 0.016f, darkR, darkG, darkB)
                }
                "red_dot" -> {
                    drawBox(0f, optY - 0.02f, 0.04f, 0.052f, 0.02f, 0.08f, darkR, darkG, darkB)
                    drawBox(-0.024f, optY + 0.012f, 0.04f, 0.008f, 0.052f, 0.055f, darkR, darkG, darkB)
                    drawBox(0.024f, optY + 0.012f, 0.04f, 0.008f, 0.052f, 0.055f, darkR, darkG, darkB)
                    drawBox(0f, optY + 0.036f, 0.04f, 0.056f, 0.008f, 0.055f, darkR, darkG, darkB)
                    // Glowing red dot emitter!
                    drawBox(0f, optY + 0.012f, 0.04f, 0.011f, 0.011f, 0.006f, 1.0f, 0.16f, 0.12f, emissive = 1.6f)
                }
                "holo" -> {
                    drawBox(0f, optY - 0.018f, 0.03f, 0.068f, 0.026f, 0.11f, darkR, darkG, darkB)
                    drawBox(-0.030f, optY + 0.022f, 0.03f, 0.010f, 0.066f, 0.09f, gunmetalR, gunmetalG, gunmetalB)
                    drawBox(0.030f, optY + 0.022f, 0.03f, 0.010f, 0.066f, 0.09f, gunmetalR, gunmetalG, gunmetalB)
                    drawBox(0f, optY + 0.052f, 0.03f, 0.068f, 0.010f, 0.09f, gunmetalR, gunmetalG, gunmetalB)
                    drawBox(0f, optY + 0.018f, 0.03f, 0.016f, 0.016f, 0.006f, 1.0f, 0.25f, 0.12f, emissive = 1.6f)
                }
                "tac_4x" -> {
                    drawBox(0f, optY - 0.02f, 0.03f, 0.042f, 0.026f, 0.10f, darkR, darkG, darkB)
                    drawCyl(0f, optY + 0.018f, 0.02f, 0.030f, 0.24f, 0.11f, 0.12f, 0.14f, spec = 0.65f)
                    drawCyl(0f, optY + 0.018f, -0.09f, 0.038f, 0.08f, 0.11f, 0.12f, 0.14f, spec = 0.65f)
                    // Tinted scope glass lens
                    drawCyl(0f, optY + 0.018f, -0.128f, 0.031f, 0.01f, 0.16f, 0.55f, 0.85f, spec = 0.9f, emissive = 0.3f)
                }
            }
            if (isSniper && stats.opticId != "tac_4x") {
                // Sniper always shows iconic high-power scope barrel
                drawCyl(0f, optY + 0.02f, 0.01f, 0.034f, 0.34f, 0.10f, 0.11f, 0.13f, spec = 0.7f)
                drawCyl(0f, optY + 0.02f, -0.15f, 0.042f, 0.09f, 0.10f, 0.11f, 0.13f, spec = 0.7f)
            }
        }

        // ---- UNDERBARREL ATTACHMENT ----
        if (!isPistol) {
            when (stats.underbarrelId) {
                "merc_grip" -> {
                    drawBox(0f, -0.095f, hgZ - 0.02f, 0.038f, 0.13f, 0.044f, 0.13f, 0.14f, 0.16f, spec = 0.25f)
                }
                "angled_grip" -> {
                    drawBox(0f, -0.07f, hgZ, 0.040f, 0.075f, 0.10f, 0.13f, 0.14f, 0.16f, rx = 38f, spec = 0.25f)
                }
                "tac_laser" -> {
                    // Side rail laser box + glowing green laser beam!
                    drawBox(recW * 0.58f, 0.004f, hgZ - 0.02f, 0.036f, 0.034f, 0.095f, 0.16f, 0.17f, 0.19f, spec = 0.5f)
                    drawBox(recW * 0.58f, 0.004f, hgZ - 0.07f, 0.014f, 0.014f, 0.014f, 0.2f, 1.0f, 0.35f, emissive = 2.0f)
                    // Long faint tactical laser beam
                    drawCyl(recW * 0.58f, 0.004f, hgZ - 1.9f, 0.0032f, 3.6f, 0.15f, 1.0f, 0.32f, emissive = 1.6f)
                }
            }
        }

        // ---- MAGAZINE (animates down & up during reload!) ----
        if (!isShotgun) {
            val magDrop = if (reloadProgress in 0.12f..0.72f) {
                val p = (reloadProgress - 0.12f) / 0.60f
                sin(p * kotlin.math.PI).toFloat() * -0.30f
            } else 0f
            val magH = when (stats.magazineId) {
                "ext_mag" -> 0.25f
                "fast_mag" -> 0.19f
                else -> 0.17f
            }
            val magColor = if (stats.magazineId == "fast_mag") floatArrayOf(0.88f, 0.68f, 0.14f) else floatArrayOf(darkR, darkG, darkB)
            drawBox(
                0f, -0.10f - (magH - 0.17f) * 0.5f + magDrop, -recL * 0.12f,
                recW * 0.66f, magH, 0.088f,
                magColor[0], magColor[1], magColor[2],
                rx = if (isAk) 18f else 8f, spec = 0.38f
            )
        }

        // ---- STOCK ----
        if (!isPistol) {
            val stockZ = recL * 0.5f
            when (stats.stockId) {
                "no_stock" -> {
                    drawBox(0f, 0.01f, stockZ + 0.025f, recW * 0.72f, recH * 0.6f, 0.045f, darkR, darkG, darkB)
                }
                "tac_stock" -> {
                    drawBox(0f, 0.012f, stockZ + 0.14f, 0.036f, 0.042f, 0.28f, cr, cg, cb, spec = 0.45f)
                    drawBox(0f, -0.02f, stockZ + 0.28f, 0.046f, 0.135f, 0.036f, darkR, darkG, darkB)
                }
                "heavy_stock" -> {
                    drawBox(0f, -0.005f, stockZ + 0.17f, 0.056f, 0.115f, 0.32f, cr, cg, cb, spec = 0.4f)
                    drawBox(0f, -0.015f, stockZ + 0.33f, 0.060f, 0.155f, 0.04f, darkR, darkG, darkB)
                }
                else -> {
                    if (isAk) {
                        drawBox(0f, -0.015f, stockZ + 0.16f, 0.048f, 0.10f, 0.30f, 0.52f, 0.29f, 0.14f, rx = -6f, spec = 0.3f)
                    } else {
                        drawBox(0f, 0.01f, stockZ + 0.14f, 0.044f, 0.068f, 0.28f, cr * 0.9f, cg * 0.9f, cb * 0.9f, spec = 0.45f)
                        drawBox(0f, -0.018f, stockZ + 0.28f, 0.05f, 0.13f, 0.036f, darkR, darkG, darkB)
                    }
                }
            }
        }

        // ---- FIRST-PERSON TACTICAL GLOVED HANDS ----
        if (showArms) {
            // Right firing hand & sleeve
            drawBox(0.055f, -0.14f, recL * 0.38f, 0.085f, 0.085f, 0.22f, 0.14f, 0.15f, 0.17f, rx = -10f, spec = 0.18f)
            drawBox(0.11f, -0.17f, recL * 0.62f, 0.10f, 0.10f, 0.30f, 0.22f, 0.25f, 0.28f, rx = -8f, ry = 18f, spec = 0.12f)
            // Left support hand gripping handguard/foregrip
            val leftZ = if (isPistol) recL * 0.22f else hgZ + 0.04f
            drawBox(-0.045f, -0.095f, leftZ, 0.082f, 0.075f, 0.15f, 0.14f, 0.15f, 0.17f, ry = -22f, spec = 0.18f)
            drawBox(-0.18f, -0.16f, leftZ + 0.26f, 0.098f, 0.098f, 0.38f, 0.22f, 0.25f, 0.28f, ry = -32f, spec = 0.12f)
        }

        // ---- MUZZLE FLASH STARBURST ----
        if (muzzleFlash > 0.02f) {
            val scale = (if (stats.suppressed) 0.45f else 1.0f) * (0.75f + muzzleFlash * 0.65f)
            System.arraycopy(rootMatrix, 0, part, 0, 16)
            Matrix.translateM(part, 0, 0f, 0.016f, muzzleTipZ - 0.08f * scale)
            Matrix.rotateM(part, 0, muzzleFlash * 360f, 0f, 0f, 1f)
            Matrix.scaleM(part, 0, 0.19f * scale, 0.19f * scale, 0.36f * scale)
            Matrix.multiplyMM(mvp, 0, vpMatrix, 0, part, 0)
            GLES20.glUniformMatrix4fv(prog.uMVP, 1, false, mvp, 0)
            GLES20.glUniformMatrix4fv(prog.uModel, 1, false, part, 0)
            GLES20.glUniform3f(prog.uColor, 1.0f, 0.88f, 0.35f)
            GLES20.glUniform1f(prog.uSpec, 0f)
            GLES20.glUniform1f(prog.uEmissive, 2.2f)
            sphere.bindAndDraw(prog.aPos, prog.aNormal, prog.aUv)
        }
    }

    /**
     * Draw the player's equipped weapon in first-person camera space with full animations.
     */
    fun drawFirstPersonViewmodel(
        prog: Shaders.LitProgram,
        aspect: Float,
        stats: ComputedWeaponStats,
        adsAmount: Float,
        sprintAmount: Float,
        bobPhase: Float,
        bobAmp: Float,
        recoilAmt: Float,
        reloadProgress: Float,
        switchDrop: Float,
        muzzleFlash: Float,
        crouchTilt: Float
    ) {
        // Sniper scope mode hides 3D model when fully zoomed (2D crisp scope reticle overlay takes over)
        if (stats.base.category == WeaponCategory.SNIPER && adsAmount > 0.72f) return

        val proj = FloatArray(16)
        Matrix.perspectiveM(proj, 0, 62f - adsAmount * 8f, aspect, 0.05f, 20f)
        val view = FloatArray(16)
        Matrix.setIdentityM(view, 0)
        val vp = FloatArray(16)
        Matrix.multiplyMM(vp, 0, proj, 0, view, 0)

        val hipX = 0.23f
        val hipY = -0.22f
        val hipZ = -0.46f

        val adsX = 0f
        val adsY = when (stats.opticId) {
            "red_dot", "holo" -> -0.105f
            "tac_4x" -> -0.115f
            else -> -0.088f
        }
        val adsZ = -0.31f

        val t = adsAmount.coerceIn(0f, 1f)
        var x = hipX + (adsX - hipX) * t
        var y = hipY + (adsY - hipY) * t
        var z = hipZ + (adsZ - hipZ) * t

        // Idle breathing + walk bob
        val bobScale = 1f - t * 0.85f
        x += cos(bobPhase) * 0.012f * bobAmp * bobScale
        y += kotlin.math.abs(sin(bobPhase)) * -0.016f * bobAmp * bobScale + sin(bobPhase * 0.3f) * 0.004f

        // Recoil kickback
        z += recoilAmt * 0.09f
        y += recoilAmt * 0.014f

        // Reload & weapon switch dip
        val reloadDip = if (reloadProgress > 0f) sin(reloadProgress * kotlin.math.PI).toFloat() else 0f
        y -= reloadDip * 0.14f + switchDrop * 0.35f

        Matrix.setIdentityM(model, 0)
        Matrix.translateM(model, 0, x, y, z)
        // Sprint diagonal weapon tuck
        Matrix.rotateM(model, 0, -sprintAmount * 22f, 0f, 1f, 0f)
        Matrix.rotateM(model, 0, -sprintAmount * 14f, 1f, 0f, 0f)
        Matrix.rotateM(model, 0, reloadDip * -26f, 0f, 0f, 1f)
        Matrix.rotateM(model, 0, recoilAmt * 6.5f, 1f, 0f, 0f)
        Matrix.rotateM(model, 0, crouchTilt * 10f, 0f, 0f, 1f)

        drawWeaponGeometry(
            prog = prog,
            vpMatrix = vp,
            rootMatrix = model,
            stats = stats,
            muzzleFlash = muzzleFlash,
            reloadProgress = reloadProgress,
            showArms = true
        )
    }
}
