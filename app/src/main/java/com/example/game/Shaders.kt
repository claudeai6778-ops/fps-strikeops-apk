package com.example.game

import android.opengl.GLES20

object Shaders {
    private const val LIT_VERT = """
        uniform mat4 uMVPMatrix;
        uniform mat4 uModelMatrix;
        attribute vec3 aPosition;
        attribute vec3 aNormal;
        attribute vec2 aTexCoord;
        varying vec3 vWorldPos;
        varying vec3 vNormal;
        varying vec2 vTexCoord;
        void main() {
            vec4 worldPos = uModelMatrix * vec4(aPosition, 1.0);
            vWorldPos = worldPos.xyz;
            vNormal = normalize(mat3(uModelMatrix) * aNormal);
            vTexCoord = aTexCoord;
            gl_Position = uMVPMatrix * vec4(aPosition, 1.0);
        }
    """

    private const val LIT_FRAG = """
        precision mediump float;
        uniform sampler2D uTexture;
        uniform vec3 uColor;
        uniform float uAlpha;
        uniform float uUseTexture;
        uniform vec3 uSunDir;
        uniform vec3 uSunColor;
        uniform vec3 uAmbientColor;
        uniform vec3 uFogColor;
        uniform float uFogDensity;
        uniform vec3 uCameraPos;
        uniform vec3 uPointLightPos;
        uniform vec3 uPointLightColor;
        uniform float uPointLightStrength;
        uniform float uSpecStrength;
        uniform float uEmissive;
        varying vec3 vWorldPos;
        varying vec3 vNormal;
        varying vec2 vTexCoord;
        void main() {
            vec3 n = normalize(vNormal);
            vec3 baseColor = uColor;
            if (uUseTexture > 0.5) {
                baseColor *= texture2D(uTexture, vTexCoord).rgb;
            }
            float ndl = max(dot(n, normalize(uSunDir)), 0.0);
            // Hemisphere sky/ground fill for realistic outdoor/indoor bounce
            float hemi = n.y * 0.5 + 0.5;
            vec3 hemiCol = mix(uAmbientColor * 0.55, uAmbientColor * 1.15, hemi);
            vec3 light = hemiCol + uSunColor * ndl;

            // Specular highlight (metallic gun finishes, helmets, goggles)
            vec3 viewDir = normalize(uCameraPos - vWorldPos);
            vec3 halfVec = normalize(normalize(uSunDir) + viewDir);
            float spec = pow(max(dot(n, halfVec), 0.0), 24.0) * uSpecStrength;

            // Subtle Fresnel rim light so human operators pop cleanly against dark cover
            float rim = pow(1.0 - max(dot(n, viewDir), 0.0), 3.0) * uSpecStrength * 0.35;

            // Dynamic point light (muzzle flash / explosion glow)
            if (uPointLightStrength > 0.001) {
                vec3 toLight = uPointLightPos - vWorldPos;
                float dist = length(toLight);
                float att = uPointLightStrength / (1.0 + dist * dist * 0.08);
                float pl = max(dot(n, normalize(toLight)), 0.15);
                light += uPointLightColor * (att * pl);
            }

            vec3 lit = baseColor * light + vec3(spec) + uColor * (rim + uEmissive);

            if (uFogDensity > 0.0001) {
                float d = length(vWorldPos - uCameraPos);
                float fogFactor = clamp(1.0 - exp(-uFogDensity * d), 0.0, 0.88);
                lit = mix(lit, uFogColor, fogFactor);
            }

            gl_FragColor = vec4(lit, uAlpha);
        }
    """

    private const val UNLIT_VERT = """
        uniform mat4 uMVPMatrix;
        attribute vec3 aPosition;
        attribute vec2 aTexCoord;
        varying vec2 vTexCoord;
        void main() {
            vTexCoord = aTexCoord;
            gl_Position = uMVPMatrix * vec4(aPosition, 1.0);
        }
    """

    private const val UNLIT_FRAG = """
        precision mediump float;
        uniform vec4 uColor;
        uniform float uUseRadial;
        varying vec2 vTexCoord;
        void main() {
            float a = uColor.a;
            if (uUseRadial > 0.5) {
                vec2 p = vTexCoord * 2.0 - 1.0;
                float r = length(p);
                float falloff = clamp(1.0 - r, 0.0, 1.0);
                a *= falloff * falloff;
            }
            gl_FragColor = vec4(uColor.rgb, a);
        }
    """

    class LitProgram {
        val id: Int = link(LIT_VERT, LIT_FRAG)
        val uMVP = GLES20.glGetUniformLocation(id, "uMVPMatrix")
        val uModel = GLES20.glGetUniformLocation(id, "uModelMatrix")
        val uTex = GLES20.glGetUniformLocation(id, "uTexture")
        val uColor = GLES20.glGetUniformLocation(id, "uColor")
        val uAlpha = GLES20.glGetUniformLocation(id, "uAlpha")
        val uUseTex = GLES20.glGetUniformLocation(id, "uUseTexture")
        val uSunDir = GLES20.glGetUniformLocation(id, "uSunDir")
        val uSunColor = GLES20.glGetUniformLocation(id, "uSunColor")
        val uAmbient = GLES20.glGetUniformLocation(id, "uAmbientColor")
        val uFogColor = GLES20.glGetUniformLocation(id, "uFogColor")
        val uFogDensity = GLES20.glGetUniformLocation(id, "uFogDensity")
        val uCamPos = GLES20.glGetUniformLocation(id, "uCameraPos")
        val uPointPos = GLES20.glGetUniformLocation(id, "uPointLightPos")
        val uPointCol = GLES20.glGetUniformLocation(id, "uPointLightColor")
        val uPointStr = GLES20.glGetUniformLocation(id, "uPointLightStrength")
        val uSpec = GLES20.glGetUniformLocation(id, "uSpecStrength")
        val uEmissive = GLES20.glGetUniformLocation(id, "uEmissive")

        val aPos = GLES20.glGetAttribLocation(id, "aPosition")
        val aNormal = GLES20.glGetAttribLocation(id, "aNormal")
        val aUv = GLES20.glGetAttribLocation(id, "aTexCoord")
    }

    class UnlitProgram {
        val id: Int = link(UNLIT_VERT, UNLIT_FRAG)
        val uMVP = GLES20.glGetUniformLocation(id, "uMVPMatrix")
        val uColor = GLES20.glGetUniformLocation(id, "uColor")
        val uUseRadial = GLES20.glGetUniformLocation(id, "uUseRadial")
        val aPos = GLES20.glGetAttribLocation(id, "aPosition")
        val aUv = GLES20.glGetAttribLocation(id, "aTexCoord")
    }

    private fun compile(type: Int, src: String): Int {
        val s = GLES20.glCreateShader(type)
        GLES20.glShaderSource(s, src)
        GLES20.glCompileShader(s)
        return s
    }

    private fun link(vs: String, fs: String): Int {
        val v = compile(GLES20.GL_VERTEX_SHADER, vs)
        val f = compile(GLES20.GL_FRAGMENT_SHADER, fs)
        val p = GLES20.glCreateProgram()
        GLES20.glAttachShader(p, v)
        GLES20.glAttachShader(p, f)
        GLES20.glLinkProgram(p)
        return p
    }
}
