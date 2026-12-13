package com.sectorzero.citydefense.data.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

enum class SfxCue(val minIntervalMs: Long) {
    TURRET_SHOT(85L),
    MORTAR_BOOM(180L),
    BUILD_PLACE(120L),
    UNIT_ORDER(150L),
    ZOMBIE_POP(90L),
    ALERT_WARN(500L)
}

/**
 * Lightweight zero-asset procedural Android SoundPool SFX engine.
 * Synthesizes compact 16-bit PCM WAV cues once into cacheDir and mixes them natively.
 */
class TacticalSoundEngine(private val context: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val soundPool: SoundPool = SoundPool.Builder()
        .setMaxStreams(6)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
        )
        .build()

    private val loadedIds = mutableMapOf<SfxCue, Int>()
    private val lastPlayedAt = mutableMapOf<SfxCue, Long>()
    @Volatile
    var isMuted: Boolean = false

    init {
        scope.launch {
            runCatching { prepareProceduralCues() }
        }
    }

    fun play(cue: SfxCue, volume: Float = 0.55f) {
        if (isMuted) return
        val soundId = loadedIds[cue] ?: return
        val now = System.currentTimeMillis()
        val prev = lastPlayedAt[cue] ?: 0L
        if (now - prev < cue.minIntervalMs) return
        lastPlayedAt[cue] = now
        val v = volume.coerceIn(0f, 1f)
        soundPool.play(soundId, v, v, 1, 0, 1f)
    }

    fun release() {
        soundPool.release()
    }

    private fun prepareProceduralCues() {
        val dir = File(context.cacheDir, "sfx_v1").apply { mkdirs() }
        SfxCue.entries.forEach { cue ->
            val wavFile = File(dir, "${cue.name.lowercase()}.wav")
            if (!wavFile.exists() || wavFile.length() < 64L) {
                val samples = synthesizeCue(cue)
                writeWavFile(wavFile, samples, sampleRate = 22050)
            }
            val id = soundPool.load(wavFile.absolutePath, 1)
            loadedIds[cue] = id
        }
    }

    private fun synthesizeCue(cue: SfxCue): ShortArray {
        val sr = 22050
        return when (cue) {
            SfxCue.TURRET_SHOT -> {
                val n = (sr * 0.045).toInt()
                ShortArray(n) { i ->
                    val t = i.toDouble() / sr
                    val env = exp(-t * 58.0)
                    val freq = 720.0 - t * 9500.0
                    val sample = (sin(2.0 * PI * freq.coerceAtLeast(120.0) * t) * 0.65 +
                        (Random.nextDouble() * 2.0 - 1.0) * 0.35) * env
                    (sample * 24000.0).toInt().coerceIn(-32767, 32767).toShort()
                }
            }
            SfxCue.MORTAR_BOOM -> {
                val n = (sr * 0.19).toInt()
                var lp = 0.0
                ShortArray(n) { i ->
                    val t = i.toDouble() / sr
                    val env = exp(-t * 14.0)
                    val noise = Random.nextDouble() * 2.0 - 1.0
                    lp = lp * 0.82 + noise * 0.18
                    val sub = sin(2.0 * PI * (115.0 - t * 340.0).coerceAtLeast(38.0) * t)
                    val sample = (lp * 0.7 + sub * 0.65) * env
                    (sample * 30000.0).toInt().coerceIn(-32767, 32767).toShort()
                }
            }
            SfxCue.BUILD_PLACE -> {
                val n = (sr * 0.11).toInt()
                ShortArray(n) { i ->
                    val t = i.toDouble() / sr
                    val env = exp(-t * 22.0)
                    val freq = if (t < 0.045) 440.0 else 660.0
                    val sample = sin(2.0 * PI * freq * t) * env
                    (sample * 24000.0).toInt().coerceIn(-32767, 32767).toShort()
                }
            }
            SfxCue.UNIT_ORDER -> {
                val n = (sr * 0.095).toInt()
                ShortArray(n) { i ->
                    val t = i.toDouble() / sr
                    val gate = if (t < 0.038 || (t > 0.052 && t < 0.09)) 1.0 else 0.0
                    val freq = if (t < 0.045) 880.0 else 1120.0
                    val sample = sin(2.0 * PI * freq * t) * gate * 0.65
                    (sample * 22000.0).toInt().coerceIn(-32767, 32767).toShort()
                }
            }
            SfxCue.ZOMBIE_POP -> {
                val n = (sr * 0.055).toInt()
                ShortArray(n) { i ->
                    val t = i.toDouble() / sr
                    val env = exp(-t * 42.0)
                    val sample = sin(2.0 * PI * (240.0 + t * 1800.0) * t) * env
                    (sample * 20000.0).toInt().coerceIn(-32767, 32767).toShort()
                }
            }
            SfxCue.ALERT_WARN -> {
                val n = (sr * 0.14).toInt()
                ShortArray(n) { i ->
                    val t = i.toDouble() / sr
                    val env = exp(-t * 10.0)
                    val freq = if ((i / 1100) % 2 == 0) 310.0 else 255.0
                    val sample = sin(2.0 * PI * freq * t) * env
                    (sample * 24000.0).toInt().coerceIn(-32767, 32767).toShort()
                }
            }
        }
    }

    private fun writeWavFile(file: File, pcm: ShortArray, sampleRate: Int) {
        val dataBytes = pcm.size * 2
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray(Charsets.US_ASCII))
            putInt(36 + dataBytes)
            put("WAVE".toByteArray(Charsets.US_ASCII))
            put("fmt ".toByteArray(Charsets.US_ASCII))
            putInt(16) // PCM chunk size
            putShort(1) // PCM format
            putShort(1) // Mono
            putInt(sampleRate)
            putInt(sampleRate * 2) // Byte rate
            putShort(2) // Block align
            putShort(16) // Bits per sample
            put("data".toByteArray(Charsets.US_ASCII))
            putInt(dataBytes)
        }
        val body = ByteBuffer.allocate(dataBytes).order(ByteOrder.LITTLE_ENDIAN)
        pcm.forEach { body.putShort(it) }

        FileOutputStream(file).use { out ->
            out.write(header.array())
            out.write(body.array())
        }
    }
}
