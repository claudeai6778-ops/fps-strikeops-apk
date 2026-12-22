package com.example.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * Low-latency procedural combat audio engine using SoundPool + synthesized WAV buffers.
 * Generates punchy CODM-style gunfire, suppressed shots, sniper cracks, shotgun booms,
 * metallic hitmarkers, headshots, reloads, footsteps, explosions, and tactical UI sounds.
 */
class SoundEngine(private val context: Context) {
    private val sampleRate = 22050
    private var soundPool: SoundPool? = null
    private val sounds = mutableMapOf<String, Int>()
    private var ready = false

    @Volatile var masterVolume: Float = 0.85f
    @Volatile var sfxVolume: Float = 0.9f
    @Volatile var hitmarkerEnabled: Boolean = true
    @Volatile var hapticsEnabled: Boolean = true

    private val vibrator: Vibrator? = try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vm = context.getSystemService(VibratorManager::class.java)
            vm?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    } catch (_: Exception) {
        null
    }

    init {
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        soundPool = SoundPool.Builder()
            .setMaxStreams(12)
            .setAudioAttributes(attrs)
            .build()

        CoroutineScope(Dispatchers.IO).launch {
            synthesizeAndLoadAll()
        }
    }

    private fun synthesizeAndLoadAll() {
        val sp = soundPool ?: return
        val dir = File(context.cacheDir, "sfx_v1").apply { mkdirs() }
        val defs = mapOf(
            "ar" to synthGunshot(duration = 0.16f, pitchHz = 185f, crackAmt = 0.85f, tailAmt = 0.45f),
            "ak" to synthGunshot(duration = 0.21f, pitchHz = 128f, crackAmt = 0.92f, tailAmt = 0.62f),
            "smg" to synthGunshot(duration = 0.10f, pitchHz = 260f, crackAmt = 0.68f, tailAmt = 0.28f),
            "sniper" to synthGunshot(duration = 0.48f, pitchHz = 82f, crackAmt = 1.0f, tailAmt = 0.95f),
            "shotgun" to synthGunshot(duration = 0.36f, pitchHz = 68f, crackAmt = 1.0f, tailAmt = 0.82f),
            "suppressed" to synthSuppressed(),
            "hit" to synthHitmarker(headshot = false),
            "headshot" to synthHitmarker(headshot = true),
            "kill" to synthKillConfirm(),
            "reload_out" to synthClick(freq = 640f, dur = 0.055f, noise = 0.35f),
            "reload_in" to synthClick(freq = 420f, dur = 0.08f, noise = 0.45f),
            "footstep" to synthFootstep(),
            "explosion" to synthExplosion(),
            "grenade_pin" to synthClick(freq = 1650f, dur = 0.07f, noise = 0.25f),
            "uav" to synthUavOnline(),
            "ui_click" to synthClick(freq = 920f, dur = 0.032f, noise = 0.08f),
            "empty" to synthClick(freq = 1200f, dur = 0.028f, noise = 0.22f)
        )
        for ((key, samples) in defs) {
            try {
                val f = File(dir, "$key.wav")
                if (!f.exists()) {
                    FileOutputStream(f).use { it.write(encodeWav(samples)) }
                }
                val id = sp.load(f.absolutePath, 1)
                sounds[key] = id
            } catch (_: Exception) {
            }
        }
        ready = true
    }

    fun playGunshot(soundKey: String, suppressed: Boolean, volumeScale: Float = 1.0f) {
        val key = if (suppressed) "suppressed" else soundKey
        val rate = 0.95f + Random.nextFloat() * 0.11f
        play(key, volumeScale, rate)
        if (volumeScale > 0.7f) vibrate(if (soundKey == "sniper" || soundKey == "shotgun") 28L else 12L, 110)
    }

    fun playHit(headshot: Boolean) {
        if (!hitmarkerEnabled) return
        play(if (headshot) "headshot" else "hit", if (headshot) 1.0f else 0.78f, if (headshot) 1.0f else 1.04f)
        if (headshot) vibrate(18L, 150)
    }

    fun playKill() {
        play("kill", 0.9f, 1.0f)
        vibrate(32L, 180)
    }

    fun playReloadStage(magIn: Boolean) {
        play(if (magIn) "reload_in" else "reload_out", 0.7f, if (magIn) 1.0f else 1.08f)
    }

    fun playFootstep(sprinting: Boolean) {
        play("footstep", if (sprinting) 0.42f else 0.25f, 0.92f + Random.nextFloat() * 0.18f)
    }

    fun playExplosion(distanceScale: Float = 1.0f) {
        play("explosion", distanceScale.coerceIn(0.25f, 1.0f), 0.94f + Random.nextFloat() * 0.1f)
        if (distanceScale > 0.4f) vibrate(85L, 255)
    }

    fun playGrenadePin() = play("grenade_pin", 0.75f, 1.0f)
    fun playUav() = play("uav", 0.85f, 1.0f)
    fun playUiClick() = play("ui_click", 0.55f, 1.0f)
    fun playEmpty() = play("empty", 0.55f, 1.0f)

    private fun play(key: String, volScale: Float, rate: Float) {
        if (!ready) return
        val id = sounds[key] ?: return
        val v = (masterVolume * sfxVolume * volScale).coerceIn(0f, 1f)
        if (v <= 0.01f) return
        soundPool?.play(id, v, v, 1, 0, rate.coerceIn(0.5f, 2.0f))
    }

    private fun vibrate(ms: Long, amplitude: Int) {
        if (!hapticsEnabled) return
        val vib = vibrator ?: return
        if (!vib.hasVibrator()) return
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vib.vibrate(VibrationEffect.createOneShot(ms, amplitude.coerceIn(1, 255)))
            } else {
                @Suppress("DEPRECATION")
                vib.vibrate(ms)
            }
        } catch (_: Exception) {
        }
    }

    fun release() {
        ready = false
        soundPool?.release()
        soundPool = null
        sounds.clear()
    }

    // ---- PROCEDURAL PCM SYNTHESIZERS ----
    private fun synthGunshot(duration: Float, pitchHz: Float, crackAmt: Float, tailAmt: Float): ShortArray {
        val count = (sampleRate * duration).toInt()
        val out = ShortArray(count)
        var lp = 0f
        for (i in 0 until count) {
            val t = i.toFloat() / sampleRate
            val noise = Random.nextFloat() * 2f - 1f
            // Sharp supersonic crack at t=0..0.03s
            val crack = noise * exp(-t * 36f) * crackAmt
            // Low punch body
            val bodyFreq = pitchHz * exp(-t * 14f) + 38f
            val body = sin(2.0 * PI * bodyFreq * t).toFloat() * exp(-t * 22f) * 0.9f
            // Echo/room tail
            lp += (noise - lp) * 0.14f
            val tail = lp * exp(-t * (1f / tailAmt.coerceAtLeast(0.15f)) * 4.5f) * 0.55f
            val sample = (crack + body + tail).coerceIn(-1f, 1f)
            out[i] = (sample * Short.MAX_VALUE * 0.92f).toInt().toShort()
        }
        return out
    }

    private fun synthSuppressed(): ShortArray {
        val count = (sampleRate * 0.095f).toInt()
        val out = ShortArray(count)
        var lp = 0f
        for (i in 0 until count) {
            val t = i.toFloat() / sampleRate
            val noise = Random.nextFloat() * 2f - 1f
            lp += (noise - lp) * 0.25f
            val puff = lp * exp(-t * 48f) * 0.72f
            val bolt = sin(2.0 * PI * 320.0 * t).toFloat() * exp(-t * 70f) * 0.35f
            val sample = (puff + bolt).coerceIn(-1f, 1f)
            out[i] = (sample * Short.MAX_VALUE * 0.78f).toInt().toShort()
        }
        return out
    }

    private fun synthHitmarker(headshot: Boolean): ShortArray {
        val dur = if (headshot) 0.12f else 0.055f
        val count = (sampleRate * dur).toInt()
        val out = ShortArray(count)
        for (i in 0 until count) {
            val t = i.toFloat() / sampleRate
            val f1 = if (headshot) 2480.0 else 1450.0
            val f2 = if (headshot) 3720.0 else 2100.0
            val env = exp(-t * (if (headshot) 34f else 68f))
            val tone = (sin(2.0 * PI * f1 * t) * 0.6 + sin(2.0 * PI * f2 * t) * 0.4).toFloat() * env
            val crunch = if (headshot) (Random.nextFloat() * 2f - 1f) * exp(-t * 50f) * 0.45f else 0f
            out[i] = ((tone + crunch).coerceIn(-1f, 1f) * Short.MAX_VALUE * 0.85f).toInt().toShort()
        }
        return out
    }

    private fun synthKillConfirm(): ShortArray {
        val count = (sampleRate * 0.22f).toInt()
        val out = ShortArray(count)
        for (i in 0 until count) {
            val t = i.toFloat() / sampleRate
            val tone1 = sin(2.0 * PI * 880.0 * t).toFloat() * exp(-t * 16f) * 0.45f
            val tone2 = if (t > 0.06f) sin(2.0 * PI * 1320.0 * (t - 0.06f)).toFloat() * exp(-(t - 0.06f) * 14f) * 0.55f else 0f
            out[i] = ((tone1 + tone2).coerceIn(-1f, 1f) * Short.MAX_VALUE * 0.85f).toInt().toShort()
        }
        return out
    }

    private fun synthClick(freq: Float, dur: Float, noise: Float): ShortArray {
        val count = (sampleRate * dur).toInt()
        val out = ShortArray(count)
        for (i in 0 until count) {
            val t = i.toFloat() / sampleRate
            val env = exp(-t * (5.5f / dur))
            val s = (sin(2.0 * PI * freq * t).toFloat() * (1f - noise) + (Random.nextFloat() * 2f - 1f) * noise) * env
            out[i] = (s.coerceIn(-1f, 1f) * Short.MAX_VALUE * 0.72f).toInt().toShort()
        }
        return out
    }

    private fun synthFootstep(): ShortArray {
        val count = (sampleRate * 0.08f).toInt()
        val out = ShortArray(count)
        var lp = 0f
        for (i in 0 until count) {
            val t = i.toFloat() / sampleRate
            val n = Random.nextFloat() * 2f - 1f
            lp += (n - lp) * 0.12f
            val thud = sin(2.0 * PI * 75.0 * t).toFloat() * exp(-t * 45f) * 0.6f
            val grit = lp * exp(-t * 32f) * 0.5f
            out[i] = ((thud + grit).coerceIn(-1f, 1f) * Short.MAX_VALUE * 0.58f).toInt().toShort()
        }
        return out
    }

    private fun synthExplosion(): ShortArray {
        val count = (sampleRate * 0.95f).toInt()
        val out = ShortArray(count)
        var lp = 0f
        for (i in 0 until count) {
            val t = i.toFloat() / sampleRate
            val n = Random.nextFloat() * 2f - 1f
            lp += (n - lp) * 0.07f
            val boom = sin(2.0 * PI * (56.0 * exp(-t * 3.5)) * t).toFloat() * exp(-t * 3.2f) * 0.95f
            val roar = lp * exp(-t * 2.8f) * 1.15f
            val crackle = n * exp(-t * 14f) * 0.55f
            out[i] = ((boom + roar + crackle).coerceIn(-1f, 1f) * Short.MAX_VALUE * 0.95f).toInt().toShort()
        }
        return out
    }

    private fun synthUavOnline(): ShortArray {
        val count = (sampleRate * 0.35f).toInt()
        val out = ShortArray(count)
        for (i in 0 until count) {
            val t = i.toFloat() / sampleRate
            val sweep = 620.0 + t * 920.0
            val pulse = if ((t * 12f).toInt() % 2 == 0) 1f else 0.45f
            val s = sin(2.0 * PI * sweep * t).toFloat() * pulse * exp(-t * 3.8f) * 0.6f
            out[i] = (s.coerceIn(-1f, 1f) * Short.MAX_VALUE * 0.7f).toInt().toShort()
        }
        return out
    }

    private fun encodeWav(samples: ShortArray): ByteArray {
        val byteData = samples.size * 2
        val baos = ByteArrayOutputStream(44 + byteData)
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
        header.put("RIFF".toByteArray())
        header.putInt(36 + byteData)
        header.put("WAVE".toByteArray())
        header.put("fmt ".toByteArray())
        header.putInt(16)
        header.putShort(1.toShort()) // PCM
        header.putShort(1.toShort()) // Mono
        header.putInt(sampleRate)
        header.putInt(sampleRate * 2)
        header.putShort(2.toShort())
        header.putShort(16.toShort())
        header.put("data".toByteArray())
        header.putInt(byteData)
        baos.write(header.array())
        val pcm = ByteBuffer.allocate(byteData).order(ByteOrder.LITTLE_ENDIAN)
        for (s in samples) pcm.putShort(s)
        baos.write(pcm.array())
        return baos.toByteArray()
    }
}
