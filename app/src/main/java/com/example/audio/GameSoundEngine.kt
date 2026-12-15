package com.example.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

enum class GameSoundEffect(val fileName: String) {
    CARD_DEAL("sfx_card_deal.wav"),
    CARD_PLAY("sfx_card_play.wav"),
    BID_PLACED("sfx_bid_placed.wav"),
    BID_PASS("sfx_bid_pass.wav"),
    BID_DOUBLE("sfx_bid_double.wav"),
    TRUMP_REVEAL("sfx_trump_reveal.wav"),
    TRICK_WON_TEAM("sfx_trick_won_team.wav"),
    TRICK_WON_OPPONENT("sfx_trick_won_opp.wav"),
    ROUND_WON("sfx_round_won.wav"),
    ROUND_END("sfx_round_end.wav")
}

class GameSoundEngine(context: Context) {

    @Volatile
    var isEnabled: Boolean = true

    private val appContext = context.applicationContext
    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val soundIds = ConcurrentHashMap<GameSoundEffect, Int>()
    private val loadedIds = ConcurrentHashMap.newKeySet<Int>()

    private val soundPool: SoundPool? = runCatching {
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        SoundPool.Builder()
            .setMaxStreams(6)
            .setAudioAttributes(attrs)
            .build()
            .apply {
                setOnLoadCompleteListener { _, sampleId, status ->
                    if (status == 0) {
                        loadedIds.add(sampleId)
                    }
                }
            }
    }.getOrNull()

    init {
        if (soundPool != null) {
            ioScope.launch {
                prepareAndLoadAll()
            }
        }
    }

    private fun prepareAndLoadAll() {
        val pool = soundPool ?: return
        val dir = File(appContext.cacheDir, "wanderlust29_sfx")
        if (!dir.exists()) {
            dir.mkdirs()
        }
        GameSoundEffect.entries.forEach { effect ->
            runCatching {
                val file = File(dir, effect.fileName)
                if (!file.exists() || file.length() < 44L) {
                    val wavBytes = SoundSynthesizer.synthesizeWav(effect)
                    file.writeBytes(wavBytes)
                }
                val id = pool.load(file.absolutePath, 1)
                if (id > 0) {
                    soundIds[effect] = id
                }
            }
        }
    }

    fun play(
        effect: GameSoundEffect,
        rate: Float = 1.0f,
        volumeScale: Float = 1.0f
    ) {
        if (!isEnabled) return
        val pool = soundPool ?: return
        val id = soundIds[effect] ?: return
        if (!loadedIds.contains(id)) return
        val vol = (0.82f * volumeScale).coerceIn(0.05f, 1.0f)
        val clampedRate = rate.coerceIn(0.5f, 2.0f)
        runCatching {
            pool.play(id, vol, vol, 1, 0, clampedRate)
        }
    }

    fun release() {
        ioScope.cancel()
        loadedIds.clear()
        soundIds.clear()
        runCatching {
            soundPool?.release()
        }
    }
}

@Composable
fun rememberGameSoundEngine(enabled: Boolean): GameSoundEngine? {
    if (LocalInspectionMode.current) return null
    val context = LocalContext.current
    val engine = remember(context.applicationContext) {
        GameSoundEngine(context)
    }
    LaunchedEffect(engine, enabled) {
        engine.isEnabled = enabled
    }
    DisposableEffect(engine) {
        onDispose {
            engine.release()
        }
    }
    return engine
}

internal object SoundSynthesizer {
    const val SAMPLE_RATE = 22050

    fun synthesizeWav(effect: GameSoundEffect): ByteArray {
        val samples = when (effect) {
            GameSoundEffect.CARD_DEAL -> buildCardSnap(durationMs = 58, baseFreq = 190.0, brightness = 0.42)
            GameSoundEffect.CARD_PLAY -> buildCardSnap(durationMs = 74, baseFreq = 145.0, brightness = 0.34)
            GameSoundEffect.BID_PLACED -> buildToneBurst(
                notes = listOf(NoteSpec(523.25, 0, 120, 0.55)),
                harmonicWeight = 0.25
            )
            GameSoundEffect.BID_PASS -> buildSoftTap(durationMs = 85, startFreq = 310.0, endFreq = 215.0)
            GameSoundEffect.BID_DOUBLE -> buildToneBurst(
                notes = listOf(
                    NoteSpec(587.33, 0, 95, 0.48),
                    NoteSpec(880.00, 75, 130, 0.58)
                ),
                harmonicWeight = 0.22
            )
            GameSoundEffect.TRUMP_REVEAL -> buildToneBurst(
                notes = listOf(
                    NoteSpec(659.25, 0, 120, 0.44),
                    NoteSpec(830.61, 65, 140, 0.48),
                    NoteSpec(987.77, 130, 190, 0.54)
                ),
                harmonicWeight = 0.28
            )
            GameSoundEffect.TRICK_WON_TEAM -> buildToneBurst(
                notes = listOf(
                    NoteSpec(523.25, 0, 120, 0.45),
                    NoteSpec(659.25, 70, 140, 0.50),
                    NoteSpec(783.99, 140, 210, 0.58)
                ),
                harmonicWeight = 0.24
            )
            GameSoundEffect.TRICK_WON_OPPONENT -> buildToneBurst(
                notes = listOf(
                    NoteSpec(392.00, 0, 100, 0.36),
                    NoteSpec(493.88, 70, 140, 0.32)
                ),
                harmonicWeight = 0.16
            )
            GameSoundEffect.ROUND_WON -> buildToneBurst(
                notes = listOf(
                    NoteSpec(523.25, 0, 130, 0.46),
                    NoteSpec(659.25, 85, 140, 0.50),
                    NoteSpec(783.99, 170, 160, 0.54),
                    NoteSpec(1046.50, 255, 250, 0.62)
                ),
                harmonicWeight = 0.26
            )
            GameSoundEffect.ROUND_END -> buildToneBurst(
                notes = listOf(
                    NoteSpec(440.00, 0, 130, 0.38),
                    NoteSpec(392.00, 105, 150, 0.34),
                    NoteSpec(329.63, 210, 210, 0.30)
                ),
                harmonicWeight = 0.18
            )
        }
        return encodePcm16MonoWav(samples, SAMPLE_RATE)
    }

    private data class NoteSpec(
        val freqHz: Double,
        val startMs: Int,
        val durationMs: Int,
        val gain: Double
    )

    private fun buildCardSnap(durationMs: Int, baseFreq: Double, brightness: Double): ShortArray {
        val totalSamples = (SAMPLE_RATE * durationMs) / 1000
        val out = ShortArray(totalSamples)
        val rng = Random(durationMs * 31 + baseFreq.toInt())
        var phase = 0.0
        var prevNoise = 0.0
        for (i in 0 until totalSamples) {
            val t = i.toDouble() / SAMPLE_RATE
            val progress = i.toDouble() / totalSamples
            val freq = baseFreq * (1.0 - 0.52 * progress)
            phase += 2.0 * PI * freq / SAMPLE_RATE
            val body = sin(phase) * exp(-t * 48.0)

            // Crisp filtered papery transient in the first ~22ms
            val rawNoise = rng.nextDouble(-1.0, 1.0)
            val hpNoise = rawNoise - 0.72 * prevNoise
            prevNoise = rawNoise
            val noiseEnv = exp(-t * 135.0)
            val mixed = (body * 0.62 + hpNoise * brightness * noiseEnv) * attackEnvelope(i, 35)
            out[i] = floatToPcm16(mixed * 0.72)
        }
        return out
    }

    private fun buildSoftTap(durationMs: Int, startFreq: Double, endFreq: Double): ShortArray {
        val totalSamples = (SAMPLE_RATE * durationMs) / 1000
        val out = ShortArray(totalSamples)
        var phase = 0.0
        for (i in 0 until totalSamples) {
            val t = i.toDouble() / SAMPLE_RATE
            val progress = i.toDouble() / totalSamples
            val freq = startFreq + (endFreq - startFreq) * progress
            phase += 2.0 * PI * freq / SAMPLE_RATE
            val env = attackEnvelope(i, 60) * exp(-t * 36.0)
            out[i] = floatToPcm16(sin(phase) * env * 0.42)
        }
        return out
    }

    private fun buildToneBurst(notes: List<NoteSpec>, harmonicWeight: Double): ShortArray {
        val maxEndMs = notes.maxOfOrNull { it.startMs + it.durationMs } ?: 120
        val totalSamples = (SAMPLE_RATE * maxEndMs) / 1000
        val mix = DoubleArray(totalSamples)

        for (note in notes) {
            val startSample = (SAMPLE_RATE * note.startMs) / 1000
            val noteSamples = (SAMPLE_RATE * note.durationMs) / 1000
            for (localIdx in 0 until noteSamples) {
                val idx = startSample + localIdx
                if (idx >= totalSamples) break
                val t = localIdx.toDouble() / SAMPLE_RATE
                val decayRate = 18.0 / (note.durationMs / 1000.0).coerceAtLeast(0.08) * 0.28
                val env = attackEnvelope(localIdx, 90) * exp(-t * decayRate) *
                    tailFadeEnvelope(localIdx, noteSamples, 140)
                val fundamental = sin(2.0 * PI * note.freqHz * t)
                val octave = sin(2.0 * PI * (note.freqHz * 2.0) * t) * exp(-t * 14.0)
                mix[idx] += (fundamental + harmonicWeight * octave) * env * note.gain
            }
        }

        val out = ShortArray(totalSamples)
        for (i in 0 until totalSamples) {
            out[i] = floatToPcm16(mix[i])
        }
        return out
    }

    private fun attackEnvelope(sampleIndex: Int, attackSamples: Int): Double {
        return if (sampleIndex < attackSamples) {
            sampleIndex.toDouble() / attackSamples.coerceAtLeast(1)
        } else {
            1.0
        }
    }

    private fun tailFadeEnvelope(sampleIndex: Int, totalSamples: Int, fadeSamples: Int): Double {
        val remaining = totalSamples - sampleIndex
        return if (remaining < fadeSamples) {
            (remaining.toDouble() / fadeSamples.coerceAtLeast(1)).coerceIn(0.0, 1.0)
        } else {
            1.0
        }
    }

    private fun floatToPcm16(value: Double): Short {
        val clamped = value.coerceIn(-0.98, 0.98)
        return (clamped * Short.MAX_VALUE).toInt().toShort()
    }

    internal fun encodePcm16MonoWav(samples: ShortArray, sampleRate: Int = SAMPLE_RATE): ByteArray {
        val dataByteCount = samples.size * 2
        val totalRiffChunkSize = 36 + dataByteCount
        val out = ByteArrayOutputStream(44 + dataByteCount)

        // RIFF header
        out.write("RIFF".toByteArray(Charsets.US_ASCII))
        writeIntLE(out, totalRiffChunkSize)
        out.write("WAVE".toByteArray(Charsets.US_ASCII))

        // fmt subchunk
        out.write("fmt ".toByteArray(Charsets.US_ASCII))
        writeIntLE(out, 16) // PCM fmt chunk size
        writeShortLE(out, 1) // AudioFormat = 1 (PCM)
        writeShortLE(out, 1) // NumChannels = 1 (Mono)
        writeIntLE(out, sampleRate)
        writeIntLE(out, sampleRate * 2) // ByteRate = SampleRate * NumChannels * BitsPerSample/8
        writeShortLE(out, 2) // BlockAlign = NumChannels * BitsPerSample/8
        writeShortLE(out, 16) // BitsPerSample

        // data subchunk
        out.write("data".toByteArray(Charsets.US_ASCII))
        writeIntLE(out, dataByteCount)
        for (sample in samples) {
            writeShortLE(out, sample.toInt())
        }
        return out.toByteArray()
    }

    private fun writeIntLE(out: ByteArrayOutputStream, value: Int) {
        out.write(value and 0xFF)
        out.write((value ushr 8) and 0xFF)
        out.write((value ushr 16) and 0xFF)
        out.write((value ushr 24) and 0xFF)
    }

    private fun writeShortLE(out: ByteArrayOutputStream, value: Int) {
        out.write(value and 0xFF)
        out.write((value ushr 8) and 0xFF)
    }
}
