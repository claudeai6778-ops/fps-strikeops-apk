package com.example.game

import android.opengl.GLES20
import android.opengl.Matrix
import com.example.data.GameCatalog
import com.example.data.OperatorDef
import kotlin.math.cos
import kotlin.math.sin

/**
 * Renders articulated, realistic human tactical soldiers (CODM-style operators)
 * with ballistic helmets, NVG mounts, masks/goggles, plate carriers, mag pouches,
 * shoulder pads, knee pads, combat boots, held 3D weapons, and full skeletal animations.
 */
class HumanoidRenderer(
    private val cube: Mesh,
    private val cylinder: Mesh,
    private val sphere: Mesh,
    private val quad: Mesh
) {
    private val model = FloatArray(16)
    private val part = FloatArray(16)
    private val mvp = FloatArray(16)

    fun drawOperator(
        prog: Shaders.LitProgram,
        unlitProg: Shaders.UnlitProgram,
        vpMatrix: FloatArray,
        x: Float, y: Float, z: Float,
        yawDeg: Float,
        pitchDeg: Float,
        operatorId: String,
        isEnemy: Boolean,
        movePhase: Float,
        moveSpeedNorm: Float,
        crouching: Boolean,
        firing: Boolean,
        hitFlash: Float,
        deathProgress: Float, // 0 = alive, 0..1 collapsing
        weaponId: String,
        shadowsEnabled: Boolean
    ) {
        val op = GameCatalog.operatorById(operatorId)
        val prim = op.primaryColor
        val vest = op.vestColor
        val skin = op.skinColor
        val accent = op.accentColor

        val flashBoost = hitFlash.coerceIn(0f, 1f) * 0.55f

        // Ground shadow blob (subtle dark quad slightly above floor)
        if (shadowsEnabled) {
            GLES20.glUseProgram(unlitProg.id)
            GLES20.glEnable(GLES20.GL_BLEND)
            GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
            GLES20.glDepthMask(false)
            Matrix.setIdentityM(model, 0)
            Matrix.translateM(model, 0, x, y + 0.025f, z)
            Matrix.rotateM(model, 0, -90f, 1f, 0f, 0f)
            val s = if (deathProgress > 0f) 1.35f else 0.92f
            Matrix.scaleM(model, 0, s, s * 1.15f, 1f)
            Matrix.multiplyMM(mvp, 0, vpMatrix, 0, model, 0)
            GLES20.glUniformMatrix4fv(unlitProg.uMVP, 1, false, mvp, 0)
            GLES20.glUniform4f(unlitProg.uColor, 0f, 0f, 0f, 0.52f)
            GLES20.glUniform1f(unlitProg.uUseRadial, 1f)
            quad.bindAndDraw(unlitProg.aPos, -1, unlitProg.aUv)
            GLES20.glDepthMask(true)
            GLES20.glDisable(GLES20.GL_BLEND)
        }

        GLES20.glUseProgram(prog.id)
        GLES20.glUniform1f(prog.uUseTex, 0f)
        GLES20.glUniform1f(prog.uAlpha, 1f)

        // Build base root matrix
        Matrix.setIdentityM(model, 0)
        Matrix.translateM(model, 0, x, y, z)
        // Yaw convention: model faces +Z locally; player yaw=0 looks along -Z
        Matrix.rotateM(model, 0, yawDeg + 180f, 0f, 1f, 0f)

        // Death fall collapse animation
        if (deathProgress > 0f) {
            val fallAngle = deathProgress.coerceIn(0f, 1f) * 86f
            Matrix.translateM(model, 0, 0f, 0.14f * deathProgress, -0.35f * deathProgress)
            Matrix.rotateM(model, 0, -fallAngle, 1f, 0f, 0f)
        }

        val crouchDrop = if (crouching && deathProgress == 0f) -0.32f else 0f
        val breath = if (deathProgress == 0f) sin(movePhase * 0.35f) * 0.015f else 0f
        val strideBob = kotlin.math.abs(sin(movePhase)) * 0.055f * moveSpeedNorm
        val hipY = 0.90f + crouchDrop + strideBob

        val legSwing = sin(movePhase) * 34f * moveSpeedNorm * (1f - deathProgress)
        val armSwing = sin(movePhase) * 18f * moveSpeedNorm * (1f - deathProgress)
        val recoilKick = if (firing) -0.05f else 0f

        fun drawPart(
            mesh: Mesh,
            tx: Float, ty: Float, tz: Float,
            sx: Float, sy: Float, sz: Float,
            r: Float, g: Float, b: Float,
            rx: Float = 0f, ry: Float = 0f, rz: Float = 0f,
            spec: Float = 0.18f, emissive: Float = 0f
        ) {
            System.arraycopy(model, 0, part, 0, 16)
            Matrix.translateM(part, 0, tx, ty, tz)
            if (rx != 0f) Matrix.rotateM(part, 0, rx, 1f, 0f, 0f)
            if (ry != 0f) Matrix.rotateM(part, 0, ry, 0f, 1f, 0f)
            if (rz != 0f) Matrix.rotateM(part, 0, rz, 0f, 0f, 1f)
            Matrix.scaleM(part, 0, sx, sy, sz)
            Matrix.multiplyMM(mvp, 0, vpMatrix, 0, part, 0)
            GLES20.glUniformMatrix4fv(prog.uMVP, 1, false, mvp, 0)
            GLES20.glUniformMatrix4fv(prog.uModel, 1, false, part, 0)
            GLES20.glUniform3f(
                prog.uColor,
                (r + flashBoost).coerceAtMost(1.3f),
                (g + flashBoost * 0.35f).coerceAtMost(1.1f),
                (b + flashBoost * 0.35f).coerceAtMost(1.1f)
            )
            GLES20.glUniform1f(prog.uSpec, spec)
            GLES20.glUniform1f(prog.uEmissive, emissive + flashBoost * 0.45f)
            mesh.bindAndDraw(prog.aPos, prog.aNormal, prog.aUv)
        }

        // Helper for articulated limb anchored at pivot
        fun drawLimb(
            pivotX: Float, pivotY: Float, pivotZ: Float,
            rotX: Float, rotZ: Float,
            upperLen: Float, lowerLen: Float,
            upperRad: Float, lowerRad: Float,
            kneeBendDeg: Float,
            cUpper: FloatArray, cLower: FloatArray,
            cAccent: FloatArray, boot: Boolean
        ) {
            val base = FloatArray(16)
            System.arraycopy(model, 0, base, 0, 16)
            Matrix.translateM(model, 0, pivotX, pivotY, pivotZ)
            Matrix.rotateM(model, 0, rotX, 1f, 0f, 0f)
            if (rotZ != 0f) Matrix.rotateM(model, 0, rotZ, 0f, 0f, 1f)

            // Upper limb
            drawPart(cylinder, 0f, -upperLen * 0.5f, 0f, upperRad * 2f, upperLen, upperRad * 2f, cUpper[0], cUpper[1], cUpper[2], spec = 0.14f)
            // Joint / Knee or Elbow pad
            drawPart(sphere, 0f, -upperLen, 0.03f, upperRad * 1.9f, upperRad * 1.5f, upperRad * 1.9f, cAccent[0], cAccent[1], cAccent[2], spec = 0.35f)

            // Lower limb pivot
            Matrix.translateM(model, 0, 0f, -upperLen, 0f)
            Matrix.rotateM(model, 0, kneeBendDeg, 1f, 0f, 0f)
            drawPart(cylinder, 0f, -lowerLen * 0.5f, 0f, lowerRad * 2f, lowerLen, lowerRad * 2f, cLower[0], cLower[1], cLower[2], spec = 0.15f)

            if (boot) {
                // Tactical combat boot
                drawPart(cube, 0f, -lowerLen - 0.03f, 0.055f, 0.145f, 0.11f, 0.27f, 0.10f, 0.10f, 0.11f, spec = 0.30f)
                drawPart(cube, 0f, -lowerLen - 0.07f, 0.06f, 0.15f, 0.04f, 0.28f, 0.06f, 0.06f, 0.07f, spec = 0.2f)
            } else {
                // Tactical gloved hand
                drawPart(sphere, 0f, -lowerLen - 0.02f, 0.01f, 0.095f, 0.11f, 0.095f, 0.12f, 0.12f, 0.13f, spec = 0.22f)
            }

            System.arraycopy(base, 0, model, 0, 16)
        }

        // ---- LEGS ----
        val lKnee = (if (crouching) 48f else 8f + kotlin.math.max(0f, -sin(movePhase)) * 34f * moveSpeedNorm)
        val rKnee = (if (crouching) 48f else 8f + kotlin.math.max(0f, sin(movePhase)) * 34f * moveSpeedNorm)
        val crouchLegLift = if (crouching) -28f else 0f
        drawLimb(-0.125f, hipY, 0f, legSwing + crouchLegLift, 0f, 0.42f, 0.42f, 0.095f, 0.078f, lKnee, prim, prim, vest, true)
        drawLimb(0.125f, hipY, 0f, -legSwing + crouchLegLift, 0f, 0.42f, 0.42f, 0.095f, 0.078f, rKnee, prim, prim, vest, true)

        // Tactical utility belt & thigh holster
        drawPart(cube, 0f, hipY + 0.04f, 0f, 0.37f, 0.10f, 0.24f, vest[0], vest[1], vest[2], spec = 0.25f)
        drawPart(cube, 0.21f, hipY - 0.10f, 0.02f, 0.07f, 0.16f, 0.11f, 0.11f, 0.11f, 0.12f, spec = 0.25f)
        drawPart(cube, -0.20f, hipY + 0.03f, 0.02f, 0.07f, 0.11f, 0.12f, 0.13f, 0.14f, 0.15f, spec = 0.2f)

        // ---- TORSO & PLATE CARRIER ----
        val torsoY = hipY + 0.34f + breath
        drawPart(cube, 0f, torsoY, 0f, 0.41f, 0.50f, 0.24f, prim[0], prim[1], prim[2], spec = 0.14f)
        // Armored Plate Carrier Vest (front + back raised chest armor)
        drawPart(cube, 0f, torsoY + 0.03f, 0.03f, 0.36f, 0.38f, 0.25f, vest[0], vest[1], vest[2], spec = 0.26f)
        // 3 Front Magazine Pouches
        for (mx in listOf(-0.10f, 0f, 0.10f)) {
            drawPart(cube, mx, torsoY - 0.08f, 0.165f, 0.075f, 0.13f, 0.055f, vest[0] * 0.85f, vest[1] * 0.85f, vest[2] * 0.85f, spec = 0.2f)
        }
        // Radio pouch + antenna on back/shoulder
        drawPart(cube, -0.14f, torsoY + 0.10f, -0.14f, 0.08f, 0.16f, 0.07f, 0.12f, 0.13f, 0.14f)
        drawPart(cylinder, -0.15f, torsoY + 0.29f, -0.14f, 0.018f, 0.26f, 0.018f, 0.09f, 0.09f, 0.10f)
        // Backpack rig
        drawPart(cube, 0f, torsoY + 0.02f, -0.16f, 0.27f, 0.33f, 0.11f, vest[0] * 0.9f, vest[1] * 0.9f, vest[2] * 0.9f, spec = 0.2f)

        // Shoulder Armor Pauldrons + Team Identification Beacon (bright enough for crisp friend/foe read!)
        val teamR = if (isEnemy) 1.0f else 0.18f
        val teamG = if (isEnemy) 0.22f else 0.72f
        val teamB = if (isEnemy) 0.18f else 1.0f
        drawPart(sphere, -0.25f, torsoY + 0.19f, 0f, 0.16f, 0.14f, 0.18f, vest[0], vest[1], vest[2], spec = 0.35f)
        drawPart(sphere, 0.25f, torsoY + 0.19f, 0f, 0.16f, 0.14f, 0.18f, vest[0], vest[1], vest[2], spec = 0.35f)
        // Glowing shoulder tactical chevron patches
        drawPart(cube, -0.32f, torsoY + 0.17f, 0.01f, 0.03f, 0.07f, 0.09f, teamR, teamG, teamB, spec = 0.4f, emissive = 0.85f)
        drawPart(cube, 0.32f, torsoY + 0.17f, 0.01f, 0.03f, 0.07f, 0.09f, teamR, teamG, teamB, spec = 0.4f, emissive = 0.85f)

        // ---- NECK & REALISTIC HEAD ----
        val neckY = torsoY + 0.29f
        drawPart(cylinder, 0f, neckY, 0f, 0.13f, 0.10f, 0.13f, if (op.hasMask) 0.12f else skin[0], if (op.hasMask) 0.13f else skin[1], if (op.hasMask) 0.14f else skin[2])

        val headBase = FloatArray(16)
        System.arraycopy(model, 0, headBase, 0, 16)
        Matrix.translateM(model, 0, 0f, neckY + 0.15f, 0.01f)
        Matrix.rotateM(model, 0, pitchDeg.coerceIn(-35f, 35f) * 0.65f, 1f, 0f, 0f)

        // Sculpted human cranium/face
        drawPart(sphere, 0f, 0f, 0f, 0.23f, 0.27f, 0.25f, skin[0], skin[1], skin[2], spec = 0.18f)
        if (op.hasMask) {
            // Lower skull balaclava mask
            drawPart(sphere, 0f, -0.04f, 0.02f, 0.235f, 0.18f, 0.24f, 0.11f, 0.12f, 0.13f, spec = 0.12f)
            // White skull jaw accent stripe
            drawPart(cube, 0f, -0.055f, 0.115f, 0.12f, 0.055f, 0.035f, 0.82f, 0.82f, 0.84f, spec = 0.15f)
        } else {
            // Natural eyes & jaw brow shadow
            drawPart(cube, 0f, -0.01f, 0.11f, 0.14f, 0.025f, 0.02f, skin[0] * 0.72f, skin[1] * 0.72f, skin[2] * 0.72f)
        }

        // Tactical Goggles / Visor
        drawPart(cube, 0f, 0.03f, 0.112f, 0.19f, 0.068f, 0.05f, accent[0] * 0.8f, accent[1] * 0.8f, accent[2] * 0.8f, spec = 0.85f, emissive = if (op.id == "spectre") 0.35f else 0.05f)
        // Headset ear cups
        drawPart(cube, -0.125f, 0.01f, -0.01f, 0.055f, 0.095f, 0.085f, 0.13f, 0.14f, 0.15f, spec = 0.3f)
        drawPart(cube, 0.125f, 0.01f, -0.01f, 0.055f, 0.095f, 0.085f, 0.13f, 0.14f, 0.15f, spec = 0.3f)

        // Helmet vs Tactical Cap
        if (op.hasCap) {
            drawPart(sphere, 0f, 0.055f, -0.01f, 0.25f, 0.18f, 0.27f, prim[0] * 0.8f, prim[1] * 0.8f, prim[2] * 0.8f, spec = 0.15f)
            // Cap brim
            drawPart(cube, 0f, 0.065f, 0.155f, 0.19f, 0.022f, 0.14f, prim[0] * 0.7f, prim[1] * 0.7f, prim[2] * 0.7f, rx = 8f)
        } else {
            // Ballistic FAST helmet shell
            drawPart(sphere, 0f, 0.06f, -0.01f, 0.265f, 0.22f, 0.29f, vest[0] * 1.15f, vest[1] * 1.15f, vest[2] * 1.15f, spec = 0.38f)
            if (op.hasNvg) {
                // NVG mount & flipped-up dual/quad night vision tubes
                drawPart(cube, 0f, 0.095f, 0.14f, 0.07f, 0.06f, 0.05f, 0.10f, 0.11f, 0.12f, spec = 0.45f)
                drawPart(cylinder, -0.045f, 0.16f, 0.145f, 0.045f, 0.095f, 0.045f, 0.10f, 0.11f, 0.12f, rx = 68f, spec = 0.55f)
                drawPart(cylinder, 0.045f, 0.16f, 0.145f, 0.045f, 0.095f, 0.045f, 0.10f, 0.11f, 0.12f, rx = 68f, spec = 0.55f)
                // Subtle glowing NVG lens glint
                drawPart(sphere, -0.045f, 0.175f, 0.185f, 0.028f, 0.028f, 0.018f, accent[0], accent[1], accent[2], emissive = 0.7f)
                drawPart(sphere, 0.045f, 0.175f, 0.185f, 0.028f, 0.028f, 0.018f, accent[0], accent[1], accent[2], emissive = 0.7f)
            }
        }
        System.arraycopy(headBase, 0, model, 0, 16)

        // ---- ARMS & HELD 3D WEAPON ----
        // Right arm (trigger arm, raised forward toward weapon grip)
        val aimPitch = -58f + pitchDeg.coerceIn(-40f, 40f) * 0.8f
        drawLimb(0.24f, torsoY + 0.16f, 0.02f, aimPitch + armSwing * 0.25f, -6f, 0.29f, 0.27f, 0.068f, 0.056f, -32f, prim, prim, vest, false)
        // Left arm (support arm gripping handguard)
        drawLimb(-0.23f, torsoY + 0.16f, 0.05f, aimPitch - 8f - armSwing * 0.2f, 28f, 0.29f, 0.27f, 0.068f, 0.056f, -26f, prim, prim, vest, false)

        // 3D Weapon in operator's hands
        val wSpec = GameCatalog.weaponById(weaponId)
        val gunLen = (0.48f + wSpec.muzzleLength * 0.55f).coerceIn(0.42f, 1.05f)
        drawPart(cube, 0.10f, torsoY + 0.11f, 0.34f + recoilKick, 0.065f, 0.11f, gunLen * 0.58f, 0.14f, 0.15f, 0.17f, spec = 0.55f)
        drawPart(cylinder, 0.10f, torsoY + 0.135f, 0.34f + gunLen * 0.42f + recoilKick, 0.032f, gunLen * 0.55f, 0.032f, 0.10f, 0.10f, 0.12f, rx = 90f, spec = 0.65f)
        drawPart(cube, 0.10f, torsoY + 0.01f, 0.30f + recoilKick, 0.045f, 0.16f, 0.08f, 0.11f, 0.11f, 0.12f, rx = 14f)

        // Muzzle flash on third-person enemy/ally shooting!
        if (firing) {
            val mzX = 0.10f
            val mzY = torsoY + 0.135f
            val mzZ = 0.34f + gunLen * 0.78f
            drawPart(sphere, mzX, mzY, mzZ, 0.22f, 0.22f, 0.38f, 1.0f, 0.85f, 0.32f, spec = 0f, emissive = 1.8f)
        }
    }
}
