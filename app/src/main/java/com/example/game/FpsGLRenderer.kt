package com.example.game

import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

class FpsGLRenderer(
    private val engine: GameEngine,
    private val onHudUpdate: (HudSnapshot) -> Unit
) : GLSurfaceView.Renderer {

    private lateinit var litProg: Shaders.LitProgram
    private lateinit var unlitProg: Shaders.UnlitProgram
    private lateinit var textures: TextureAtlas
    private lateinit var cube: Mesh
    private lateinit var cylinder: Mesh
    private lateinit var sphere: Mesh
    private lateinit var quad: Mesh
    private lateinit var floor: Mesh
    private lateinit var humanoid: HumanoidRenderer
    private lateinit var weaponRenderer: WeaponRenderer

    private val proj = FloatArray(16)
    private val view = FloatArray(16)
    private val vp = FloatArray(16)
    private val model = FloatArray(16)
    private val mvp = FloatArray(16)

    private var aspect = 16f / 9f
    private var lastTimeNs = 0L
    private var hudAccum = 0f

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        val horizon = engine.map.skyHorizon
        GLES20.glClearColor(horizon[0], horizon[1], horizon[2], 1f)
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glEnable(GLES20.GL_CULL_FACE)
        GLES20.glCullFace(GLES20.GL_BACK)

        litProg = Shaders.LitProgram()
        unlitProg = Shaders.UnlitProgram()
        textures = TextureAtlas().apply { init() }

        cube = MeshBuilder.createUnitCube()
        cylinder = MeshBuilder.createCylinder(0.5f, 1f, 12)
        sphere = MeshBuilder.createSphere(0.5f, 8, 12)
        quad = MeshBuilder.createQuad()
        floor = MeshBuilder.createFloorQuad(engine.map.halfSize + 1f, 14f)

        humanoid = HumanoidRenderer(cube, cylinder, sphere, quad)
        weaponRenderer = WeaponRenderer(cube, cylinder, sphere)
        lastTimeNs = System.nanoTime()
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES20.glViewport(0, 0, width, height)
        aspect = width.toFloat() / height.coerceAtLeast(1).toFloat()
    }

    override fun onDrawFrame(gl: GL10?) {
        val now = System.nanoTime()
        val dt = ((now - lastTimeNs) / 1_000_000_000.0).toFloat().coerceIn(0.001f, 0.05f)
        lastTimeNs = now

        engine.tick(dt)
        hudAccum += dt
        if (hudAccum >= 0.045f) {
            hudAccum = 0f
            onHudUpdate(engine.snapshot())
        }

        val map = engine.map
        val s = engine.settings
        val sky = map.skyHorizon
        GLES20.glClearColor(sky[0], sky[1], sky[2], 1f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)

        // Setup camera projection & view
        val fov = engine.getCurrentFov()
        Matrix.perspectiveM(proj, 0, fov, aspect, 0.12f, 120f)

        val yawRad = (engine.getCameraYawWithShake() * PI / 180.0).toFloat()
        val pitchRad = (engine.getCameraPitchWithShake() * PI / 180.0).toFloat()
        val cp = cos(pitchRad)
        val lookX = -sin(yawRad) * cp
        val lookY = sin(pitchRad)
        val lookZ = -cos(yawRad) * cp

        val camX = engine.playerX
        val camY = engine.getEyeY()
        val camZ = engine.playerZ
        Matrix.setLookAtM(view, 0, camX, camY, camZ, camX + lookX, camY + lookY, camZ + lookZ, 0f, 1f, 0f)
        Matrix.multiplyMM(vp, 0, proj, 0, view, 0)

        // Bind global lit shader uniforms
        GLES20.glUseProgram(litProg.id)
        GLES20.glUniform3fv(litProg.uSunDir, 1, map.sunDir, 0)
        GLES20.glUniform3fv(litProg.uSunColor, 1, map.sunColor, 0)
        GLES20.glUniform3fv(litProg.uAmbient, 1, map.ambientColor, 0)
        GLES20.glUniform3fv(litProg.uFogColor, 1, map.fogColor, 0)
        val fogDens = if (s.fogEnabled) map.fogDensity else 0f
        GLES20.glUniform1f(litProg.uFogDensity, fogDens)
        GLES20.glUniform3f(litProg.uCamPos, camX, camY, camZ)
        GLES20.glUniform3f(litProg.uPointPos, engine.dynamicLightX, engine.dynamicLightY, engine.dynamicLightZ)
        GLES20.glUniform3f(litProg.uPointCol, engine.dynamicLightR, engine.dynamicLightG, engine.dynamicLightB)
        GLES20.glUniform1f(litProg.uPointStr, engine.dynamicLightStr)
        GLES20.glUniform1f(litProg.uAlpha, 1f)
        GLES20.glUniform1f(litProg.uEmissive, 0f)

        // Sky dome overhead tint
        GLES20.glDisable(GLES20.GL_CULL_FACE)
        GLES20.glDepthMask(false)
        Matrix.setIdentityM(model, 0)
        Matrix.translateM(model, 0, camX, camY + 18f, camZ)
        Matrix.scaleM(model, 0, 120f, 2f, 120f)
        Matrix.multiplyMM(mvp, 0, vp, 0, model, 0)
        GLES20.glUniform1f(litProg.uUseTex, 0f)
        GLES20.glUniform1f(litProg.uSpec, 0f)
        GLES20.glUniform3fv(litProg.uColor, 1, map.skyTop, 0)
        GLES20.glUniform1f(litProg.uEmissive, 0.85f)
        GLES20.glUniformMatrix4fv(litProg.uMVP, 1, false, mvp, 0)
        GLES20.glUniformMatrix4fv(litProg.uModel, 1, false, model, 0)
        cube.bindAndDraw(litProg.aPos, litProg.aNormal, litProg.aUv)
        GLES20.glDepthMask(true)
        GLES20.glEnable(GLES20.GL_CULL_FACE)
        GLES20.glUniform1f(litProg.uEmissive, 0f)

        // Floor plane
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textures.get(map.groundTex))
        GLES20.glUniform1i(litProg.uTex, 0)
        GLES20.glUniform1f(litProg.uUseTex, 1f)
        GLES20.glUniform1f(litProg.uSpec, 0.08f)
        GLES20.glUniform3f(litProg.uColor, 1f, 1f, 1f)
        Matrix.setIdentityM(model, 0)
        Matrix.multiplyMM(mvp, 0, vp, 0, model, 0)
        GLES20.glUniformMatrix4fv(litProg.uMVP, 1, false, mvp, 0)
        GLES20.glUniformMatrix4fv(litProg.uModel, 1, false, model, 0)
        floor.bindAndDraw(litProg.aPos, litProg.aNormal, litProg.aUv)

        // Arena Map Geometry Boxes
        var lastTex: MapTexture? = null
        for (b in map.boxes) {
            if (b.texture != lastTex) {
                GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textures.get(b.texture))
                lastTex = b.texture
            }
            Matrix.setIdentityM(model, 0)
            Matrix.translateM(model, 0, b.cx, b.cy, b.cz)
            Matrix.scaleM(model, 0, b.sx, b.sy, b.sz)
            Matrix.multiplyMM(mvp, 0, vp, 0, model, 0)
            GLES20.glUniformMatrix4fv(litProg.uMVP, 1, false, mvp, 0)
            GLES20.glUniformMatrix4fv(litProg.uModel, 1, false, model, 0)
            GLES20.glUniform3f(litProg.uColor, b.tintR, b.tintG, b.tintB)
            GLES20.glUniform1f(litProg.uSpec, if (b.texture == MapTexture.METAL_DARK || b.texture == MapTexture.BARREL_ORANGE) 0.35f else 0.08f)
            GLES20.glUniform1f(litProg.uEmissive, if (b.tintR > 1.2f) 0.9f else 0f)
            cube.bindAndDraw(litProg.aPos, litProg.aNormal, litProg.aUv)
        }
        GLES20.glUniform1f(litProg.uEmissive, 0f)

        // Articulated Realistic Human 3D Operators!
        synchronized(engine.actors) {
            for (a in engine.actors) {
                if (!a.alive && a.deathProgress >= 0.99f) continue
                humanoid.drawOperator(
                    prog = litProg,
                    unlitProg = unlitProg,
                    vpMatrix = vp,
                    x = a.x, y = a.y, z = a.z,
                    yawDeg = a.yaw,
                    pitchDeg = a.pitch,
                    operatorId = a.operatorId,
                    isEnemy = a.isEnemy,
                    movePhase = a.movePhase,
                    moveSpeedNorm = a.moveSpeedNorm,
                    crouching = a.crouching,
                    firing = a.firing,
                    hitFlash = a.hitFlash,
                    deathProgress = a.deathProgress,
                    weaponId = a.weaponId,
                    shadowsEnabled = s.shadowsEnabled
                )
            }
        }

        // Thrown Frag Grenades
        GLES20.glUseProgram(litProg.id)
        GLES20.glUniform1f(litProg.uUseTex, 0f)
        for (g in engine.grenades) {
            Matrix.setIdentityM(model, 0)
            Matrix.translateM(model, 0, g.x, g.y, g.z)
            Matrix.scaleM(model, 0, 0.22f, 0.28f, 0.22f)
            Matrix.multiplyMM(mvp, 0, vp, 0, model, 0)
            GLES20.glUniformMatrix4fv(litProg.uMVP, 1, false, mvp, 0)
            GLES20.glUniformMatrix4fv(litProg.uModel, 1, false, model, 0)
            val blink = if ((g.fuse * 10f).toInt() % 2 == 0) 1.0f else 0.1f
            GLES20.glUniform3f(litProg.uColor, 0.22f + blink * 0.7f, 0.30f, 0.18f)
            GLES20.glUniform1f(litProg.uEmissive, blink * 0.9f)
            sphere.bindAndDraw(litProg.aPos, litProg.aNormal, litProg.aUv)
        }
        GLES20.glUniform1f(litProg.uEmissive, 0f)

        // Tracers & VFX Particles
        if (s.particlesEnabled) {
            drawVfx()
        }

        // First-Person Weapon Viewmodel Pass (depth cleared so gun never clips into walls!)
        if (engine.playerAlive) {
            GLES20.glClear(GLES20.GL_DEPTH_BUFFER_BIT)
            GLES20.glUseProgram(litProg.id)
            GLES20.glUniform1f(litProg.uFogDensity, 0f)
            GLES20.glUniform3f(litProg.uCamPos, 0f, 0f, 0f)
            GLES20.glUniform3f(litProg.uSunDir, 0.35f, 0.85f, 0.5f)
            GLES20.glUniform3f(litProg.uSunColor, 1.1f, 1.05f, 0.95f)
            GLES20.glUniform3f(litProg.uAmbient, 0.42f, 0.45f, 0.52f)
            GLES20.glUniform1f(litProg.uPointStr, if (engine.muzzleFlash > 0.05f) 2.2f * engine.muzzleFlash else 0f)
            GLES20.glUniform3f(litProg.uPointPos, 0f, 0.05f, -0.95f)
            GLES20.glUniform3f(litProg.uPointCol, 1f, 0.8f, 0.35f)

            weaponRenderer.drawFirstPersonViewmodel(
                prog = litProg,
                aspect = aspect,
                stats = engine.currentStats,
                adsAmount = engine.adsAmount,
                sprintAmount = engine.sprintAmount,
                bobPhase = engine.bobPhase,
                bobAmp = engine.bobAmp,
                recoilAmt = engine.recoilKick,
                reloadProgress = engine.getReloadProgress(),
                switchDrop = engine.getSwitchDrop(),
                muzzleFlash = engine.muzzleFlash,
                crouchTilt = engine.getCrouchTilt()
            )
        }
    }

    private fun drawVfx() {
        GLES20.glUseProgram(unlitProg.id)
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE)
        GLES20.glDepthMask(false)

        // Glowing bullet tracer beams
        for (tr in engine.tracers) {
            val alpha = (tr.life / tr.maxLife).coerceIn(0f, 1f)
            val dx = tr.x2 - tr.x1
            val dy = tr.y2 - tr.y1
            val dz = tr.z2 - tr.z1
            val len = kotlin.math.sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(0.05f)
            val mx = (tr.x1 + tr.x2) * 0.5f
            val my = (tr.y1 + tr.y2) * 0.5f
            val mz = (tr.z1 + tr.z2) * 0.5f
            val yaw = (kotlin.math.atan2(dx.toDouble(), dz.toDouble()) * 180.0 / PI).toFloat()
            val horiz = kotlin.math.sqrt(dx * dx + dz * dz)
            val pitch = (-kotlin.math.atan2(dy.toDouble(), horiz.toDouble()) * 180.0 / PI).toFloat()

            Matrix.setIdentityM(model, 0)
            Matrix.translateM(model, 0, mx, my, mz)
            Matrix.rotateM(model, 0, yaw, 0f, 1f, 0f)
            Matrix.rotateM(model, 0, pitch, 1f, 0f, 0f)
            Matrix.scaleM(model, 0, 0.032f, 0.032f, len)
            Matrix.multiplyMM(mvp, 0, vp, 0, model, 0)
            GLES20.glUniformMatrix4fv(unlitProg.uMVP, 1, false, mvp, 0)
            GLES20.glUniform4f(unlitProg.uColor, tr.r, tr.g, tr.b, alpha * 0.9f)
            GLES20.glUniform1f(unlitProg.uUseRadial, 0f)
            cube.bindAndDraw(unlitProg.aPos, -1, unlitProg.aUv)
        }

        // Explosion fireballs, sparks, blood bursts, brass casings
        for (p in engine.particles) {
            val alpha = (p.life / p.maxLife).coerceIn(0f, 1f)
            if (p.additive) {
                GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE)
            } else {
                GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
            }
            Matrix.setIdentityM(model, 0)
            Matrix.translateM(model, 0, p.x, p.y, p.z)
            Matrix.scaleM(model, 0, p.size, p.size, p.size)
            Matrix.multiplyMM(mvp, 0, vp, 0, model, 0)
            GLES20.glUniformMatrix4fv(unlitProg.uMVP, 1, false, mvp, 0)
            GLES20.glUniform4f(unlitProg.uColor, p.r, p.g, p.b, alpha)
            GLES20.glUniform1f(unlitProg.uUseRadial, 0f)
            sphere.bindAndDraw(unlitProg.aPos, -1, unlitProg.aUv)
        }

        GLES20.glDepthMask(true)
        GLES20.glDisable(GLES20.GL_BLEND)
    }
}
