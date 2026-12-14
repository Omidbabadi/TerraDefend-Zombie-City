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
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

enum class SfxCue(val minIntervalMs: Long) {
    TURRET_SHOT(80L),
    SNIPER_CRACK(130L),
    MORTAR_BOOM(165L),
    BUILD_PLACE(110L),
    UNIT_ORDER(140L),
    ZOMBIE_POP(85L),
    ALERT_WARN(480L),
    RADAR_PING(300L),
    EMP_BLAST(350L),
    TECH_COMPLETE(300L),
    DISTRICT_LIBERATED(400L),
    OBJECTIVE_DONE(300L),
    BOSS_HORN(600L),
    VICTORY_FANFARE(500L),
    DEFEAT_TONE(500L)
}

/**
 * Lightweight zero-asset procedural Android SoundPool SFX engine (v2).
 * Synthesizes 15 distinct 16-bit PCM WAV cues once into cacheDir and mixes up to 10 concurrent streams natively.
 */
class TacticalSoundEngine(private val context: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val soundPool: SoundPool = SoundPool.Builder()
        .setMaxStreams(10)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
        )
        .build()

    private val loadedIds = ConcurrentHashMap<SfxCue, Int>()
    private val lastPlayedAt = ConcurrentHashMap<SfxCue, Long>()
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
        val dir = File(context.cacheDir, "sfx_v2").apply { mkdirs() }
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
                val n = (sr * 0.048).toInt()
                ShortArray(n) { i ->
                    val t = i.toDouble() / sr
                    val env = exp(-t * 56.0)
                    val freq = (760.0 - t * 9800.0).coerceAtLeast(130.0)
                    val sample = (sin(2.0 * PI * freq * t) * 0.65 + (Random.nextDouble() * 2.0 - 1.0) * 0.35) * env
                    (sample * 24000.0).toInt().coerceIn(-32767, 32767).toShort()
                }
            }
            SfxCue.SNIPER_CRACK -> {
                val n = (sr * 0.13).toInt()
                ShortArray(n) { i ->
                    val t = i.toDouble() / sr
                    val crack = (Random.nextDouble() * 2.0 - 1.0) * exp(-t * 85.0)
                    val rail = sin(2.0 * PI * (1850.0 - t * 7200.0).coerceAtLeast(240.0) * t) * exp(-t * 24.0)
                    val sub = sin(2.0 * PI * 140.0 * t) * exp(-t * 32.0)
                    val sample = crack * 0.55 + rail * 0.48 + sub * 0.35
                    (sample * 27000.0).toInt().coerceIn(-32767, 32767).toShort()
                }
            }
            SfxCue.MORTAR_BOOM -> {
                val n = (sr * 0.22).toInt()
                var lp = 0.0
                ShortArray(n) { i ->
                    val t = i.toDouble() / sr
                    val env = exp(-t * 12.5)
                    val noise = Random.nextDouble() * 2.0 - 1.0
                    lp = lp * 0.84 + noise * 0.16
                    val sub = sin(2.0 * PI * (118.0 - t * 320.0).coerceAtLeast(36.0) * t)
                    val sample = (lp * 0.72 + sub * 0.68) * env
                    (sample * 30000.0).toInt().coerceIn(-32767, 32767).toShort()
                }
            }
            SfxCue.BUILD_PLACE -> {
                val n = (sr * 0.12).toInt()
                ShortArray(n) { i ->
                    val t = i.toDouble() / sr
                    val env = exp(-t * 20.0)
                    val freq = if (t < 0.048) 440.0 else 660.0
                    val sample = (sin(2.0 * PI * freq * t) * 0.78 + sin(2.0 * PI * freq * 1.5 * t) * 0.22) * env
                    (sample * 24000.0).toInt().coerceIn(-32767, 32767).toShort()
                }
            }
            SfxCue.UNIT_ORDER -> {
                val n = (sr * 0.10).toInt()
                ShortArray(n) { i ->
                    val t = i.toDouble() / sr
                    val gate = if (t < 0.038 || (t > 0.052 && t < 0.095)) 1.0 else 0.0
                    val freq = if (t < 0.045) 880.0 else 1175.0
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
                val n = (sr * 0.16).toInt()
                ShortArray(n) { i ->
                    val t = i.toDouble() / sr
                    val env = exp(-t * 9.0)
                    val freq = if ((i / 1100) % 2 == 0) 340.0 else 265.0
                    val sample = sin(2.0 * PI * freq * t) * env
                    (sample * 24000.0).toInt().coerceIn(-32767, 32767).toShort()
                }
            }
            SfxCue.RADAR_PING -> {
                // Crisp military sonar ping + subtle harmonic echo
                val n = (sr * 0.42).toInt()
                ShortArray(n) { i ->
                    val t = i.toDouble() / sr
                    val mainPing = sin(2.0 * PI * 1320.0 * t) * exp(-t * 7.5)
                    val echoT = (t - 0.16).coerceAtLeast(0.0)
                    val echo = if (t >= 0.16) sin(2.0 * PI * 1320.0 * echoT) * exp(-echoT * 9.5) * 0.42 else 0.0
                    val sample = (mainPing * 0.8 + echo) * 0.85
                    (sample * 24000.0).toInt().coerceIn(-32767, 32767).toShort()
                }
            }
            SfxCue.EMP_BLAST -> {
                // Sub-bass frequency drop + high-voltage electric arc buzz
                val n = (sr * 0.38).toInt()
                ShortArray(n) { i ->
                    val t = i.toDouble() / sr
                    val sweepFreq = (520.0 * exp(-t * 6.5)).coerceAtLeast(42.0)
                    val bassDrop = sin(2.0 * PI * sweepFreq * t) * exp(-t * 5.2)
                    val arc = (Random.nextDouble() * 2.0 - 1.0) * sin(2.0 * PI * 90.0 * t) * exp(-t * 9.5)
                    val sample = bassDrop * 0.72 + arc * 0.35
                    (sample * 28000.0).toInt().coerceIn(-32767, 32767).toShort()
                }
            }
            SfxCue.TECH_COMPLETE -> {
                // 3-note ascending futuristic triad (C5 -> E5 -> G5)
                val n = (sr * 0.36).toInt()
                ShortArray(n) { i ->
                    val t = i.toDouble() / sr
                    val (f, lt) = when {
                        t < 0.11 -> 523.25 to t
                        t < 0.22 -> 659.25 to (t - 0.11)
                        else -> 783.99 to (t - 0.22)
                    }
                    val env = exp(-lt * 10.5)
                    val sample = (sin(2.0 * PI * f * lt) * 0.75 + sin(2.0 * PI * f * 2.0 * lt) * 0.25) * env
                    (sample * 24000.0).toInt().coerceIn(-32767, 32767).toShort()
                }
            }
            SfxCue.DISTRICT_LIBERATED -> {
                // Heroic 4-note military brass arpeggio (D4 -> F#4 -> A4 -> D5)
                val n = (sr * 0.56).toInt()
                ShortArray(n) { i ->
                    val t = i.toDouble() / sr
                    val (f, lt) = when {
                        t < 0.11 -> 293.66 to t
                        t < 0.22 -> 369.99 to (t - 0.11)
                        t < 0.33 -> 440.00 to (t - 0.22)
                        else -> 587.33 to (t - 0.33)
                    }
                    val env = exp(-lt * 6.5)
                    val brass = sin(2.0 * PI * f * lt) * 0.65 +
                        sin(2.0 * PI * f * 2.0 * lt) * 0.25 +
                        sin(2.0 * PI * f * 3.0 * lt) * 0.10
                    (brass * env * 27000.0).toInt().coerceIn(-32767, 32767).toShort()
                }
            }
            SfxCue.OBJECTIVE_DONE -> {
                // Crisp 2-note tactical confirmation (A5 -> E6)
                val n = (sr * 0.26).toInt()
                ShortArray(n) { i ->
                    val t = i.toDouble() / sr
                    val (f, lt) = if (t < 0.10) 880.0 to t else 1318.5 to (t - 0.10)
                    val env = exp(-lt * 11.0)
                    val sample = sin(2.0 * PI * f * lt) * env
                    (sample * 23000.0).toInt().coerceIn(-32767, 32767).toShort()
                }
            }
            SfxCue.BOSS_HORN -> {
                // Deep ominous war-horn brass drone (Siege Titan / Blood Moon)
                val n = (sr * 0.52).toInt()
                ShortArray(n) { i ->
                    val t = i.toDouble() / sr
                    val attack = (t / 0.06).coerceAtMost(1.0)
                    val env = attack * exp(-t * 2.8)
                    val baseF = 92.5 - t * 14.0
                    val sample = (sin(2.0 * PI * baseF * t) * 0.60 +
                        sin(2.0 * PI * baseF * 2.0 * t) * 0.28 +
                        sin(2.0 * PI * baseF * 3.0 * t) * 0.14) * env
                    (sample * 29000.0).toInt().coerceIn(-32767, 32767).toShort()
                }
            }
            SfxCue.VICTORY_FANFARE -> {
                // Triumphant major chord fanfare (C4-E4-G4-C5)
                val n = (sr * 0.72).toInt()
                ShortArray(n) { i ->
                    val t = i.toDouble() / sr
                    val notes = when {
                        t < 0.14 -> doubleArrayOf(392.0)
                        t < 0.28 -> doubleArrayOf(523.25)
                        t < 0.42 -> doubleArrayOf(659.25)
                        else -> doubleArrayOf(523.25, 659.25, 783.99, 1046.50)
                    }
                    val lt = when {
                        t < 0.14 -> t
                        t < 0.28 -> t - 0.14
                        t < 0.42 -> t - 0.28
                        else -> t - 0.42
                    }
                    val env = exp(-lt * 4.2)
                    var mix = 0.0
                    for (freq in notes) {
                        mix += sin(2.0 * PI * freq * lt)
                    }
                    mix /= notes.size
                    (mix * env * 27000.0).toInt().coerceIn(-32767, 32767).toShort()
                }
            }
            SfxCue.DEFEAT_TONE -> {
                // Descending somber minor cadence
                val n = (sr * 0.58).toInt()
                ShortArray(n) { i ->
                    val t = i.toDouble() / sr
                    val (f, lt) = when {
                        t < 0.18 -> 293.66 to t
                        t < 0.36 -> 261.63 to (t - 0.18)
                        else -> 220.00 to (t - 0.36)
                    }
                    val env = exp(-lt * 5.0)
                    val sample = (sin(2.0 * PI * f * lt) * 0.7 + sin(2.0 * PI * f * 0.5 * lt) * 0.3) * env
                    (sample * 25000.0).toInt().coerceIn(-32767, 32767).toShort()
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
