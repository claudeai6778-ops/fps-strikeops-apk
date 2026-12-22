package com.example.game

import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import android.view.MotionEvent
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.ComputedWeaponStats
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10

class WeaponTurntableRenderer : GLSurfaceView.Renderer {
    @Volatile var stats: ComputedWeaponStats? = null
    @Volatile var userYaw = 35f
    @Volatile var userPitch = -8f

    private lateinit var litProg: Shaders.LitProgram
    private lateinit var cube: Mesh
    private lateinit var cylinder: Mesh
    private lateinit var sphere: Mesh
    private lateinit var weaponRenderer: WeaponRenderer

    private val proj = FloatArray(16)
    private val view = FloatArray(16)
    private val vp = FloatArray(16)
    private val model = FloatArray(16)

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glClearColor(0.055f, 0.072f, 0.098f, 1f)
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glEnable(GLES20.GL_CULL_FACE)
        litProg = Shaders.LitProgram()
        cube = MeshBuilder.createUnitCube()
        cylinder = MeshBuilder.createCylinder(0.5f, 1f, 14)
        sphere = MeshBuilder.createSphere(0.5f, 10, 14)
        weaponRenderer = WeaponRenderer(cube, cylinder, sphere)
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES20.glViewport(0, 0, width, height)
        val aspect = width.toFloat() / height.coerceAtLeast(1).toFloat()
        Matrix.perspectiveM(proj, 0, 36f, aspect, 0.1f, 20f)
    }

    override fun onDrawFrame(gl: GL10?) {
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
        val st = stats ?: return

        userYaw = (userYaw + 0.25f) % 360f

        Matrix.setLookAtM(view, 0, 0f, 0.08f, 1.85f, 0f, 0f, 0f, 0f, 1f, 0f)
        Matrix.multiplyMM(vp, 0, proj, 0, view, 0)

        GLES20.glUseProgram(litProg.id)
        GLES20.glUniform3f(litProg.uSunDir, 0.55f, 0.8f, 0.65f)
        GLES20.glUniform3f(litProg.uSunColor, 1.28f, 1.12f, 0.88f)
        GLES20.glUniform3f(litProg.uAmbient, 0.34f, 0.40f, 0.50f)
        GLES20.glUniform1f(litProg.uFogDensity, 0f)
        GLES20.glUniform3f(litProg.uCamPos, 0f, 0.08f, 1.85f)
        GLES20.glUniform3f(litProg.uPointPos, -0.8f, 0.2f, 0.9f)
        GLES20.glUniform3f(litProg.uPointCol, 0.22f, 0.72f, 1.0f)
        GLES20.glUniform1f(litProg.uPointStr, 1.2f)

        Matrix.setIdentityM(model, 0)
        Matrix.translateM(model, 0, 0f, 0.0f, 0f)
        Matrix.rotateM(model, 0, userPitch.coerceIn(-35f, 35f), 1f, 0f, 0f)
        Matrix.rotateM(model, 0, userYaw, 0f, 1f, 0f)
        Matrix.translateM(model, 0, 0f, 0.02f, 0.14f)

        weaponRenderer.drawWeaponGeometry(
            prog = litProg,
            vpMatrix = vp,
            rootMatrix = model,
            stats = st,
            muzzleFlash = 0f,
            reloadProgress = 0f,
            showArms = false
        )
    }
}

@Composable
fun WeaponPreview3D(
    stats: ComputedWeaponStats,
    modifier: Modifier = Modifier
) {
    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            val renderer = WeaponTurntableRenderer()
            renderer.stats = stats
            object : GLSurfaceView(ctx) {
                private var lastX = 0f
                private var lastY = 0f
                init {
                    setEGLContextClientVersion(2)
                    setRenderer(renderer)
                    renderMode = RENDERMODE_CONTINUOUSLY
                    tag = renderer
                }
                override fun onTouchEvent(event: MotionEvent): Boolean {
                    when (event.actionMasked) {
                        MotionEvent.ACTION_DOWN -> {
                            lastX = event.x; lastY = event.y
                        }
                        MotionEvent.ACTION_MOVE -> {
                            val dx = event.x - lastX
                            val dy = event.y - lastY
                            renderer.userYaw += dx * 0.45f
                            renderer.userPitch = (renderer.userPitch + dy * 0.28f).coerceIn(-32f, 32f)
                            lastX = event.x; lastY = event.y
                        }
                    }
                    return true
                }
            }
        },
        update = { glView ->
            (glView.tag as? WeaponTurntableRenderer)?.stats = stats
        }
    )
}
