package cz.radimixx.mahjong.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

enum class Sfx { TAP, MATCH, ERROR, SHUFFLE, WIN, NO_MOVES }

/**
 * Zvuky se syntetizují při prvním spuštění do malých WAV souborů v cache
 * (projekt tak nepotřebuje žádné binární assety) a přehrávají se přes SoundPool.
 */
class SoundManager(context: Context) {

    private class Seg(val f1: Double, val f2: Double, val dur: Double, val decay: Boolean)

    private val pool: SoundPool = SoundPool.Builder()
        .setMaxStreams(4)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
        )
        .build()

    private val ids = HashMap<Sfx, Int>()

    var enabled: Boolean = true

    init {
        val dir = File(context.cacheDir, "sfx").apply { mkdirs() }
        val defs: Map<Sfx, Pair<List<Seg>, Double>> = mapOf(
            Sfx.TAP to (listOf(Seg(1400.0, 1300.0, 0.05, true)) to 0.35),
            Sfx.MATCH to (listOf(Seg(880.0, 880.0, 0.07, false), Seg(1320.0, 1320.0, 0.12, true)) to 0.45),
            Sfx.ERROR to (listOf(Seg(220.0, 160.0, 0.16, false)) to 0.4),
            Sfx.SHUFFLE to (listOf(Seg(400.0, 1200.0, 0.18, false), Seg(1200.0, 600.0, 0.12, true)) to 0.3),
            Sfx.WIN to (listOf(
                Seg(523.0, 523.0, 0.12, false), Seg(659.0, 659.0, 0.12, false),
                Seg(784.0, 784.0, 0.12, false), Seg(1047.0, 1047.0, 0.35, true)
            ) to 0.45),
            Sfx.NO_MOVES to (listOf(Seg(440.0, 400.0, 0.15, false), Seg(330.0, 300.0, 0.3, true)) to 0.4),
        )
        for ((sfx, def) in defs) {
            try {
                val file = File(dir, "${sfx.name.lowercase()}_v1.wav")
                if (!file.exists() || file.length() < 64) writeWav(file, synth(def.first, def.second))
                ids[sfx] = pool.load(file.absolutePath, 1)
            } catch (e: Exception) {
                // Bez zvuku hra funguje dál.
            }
        }
    }

    fun play(sfx: Sfx) {
        if (!enabled) return
        val id = ids[sfx] ?: return
        pool.play(id, 1f, 1f, 1, 0, 1f)
    }

    fun release() {
        pool.release()
    }

    private fun synth(segs: List<Seg>, volume: Double): ShortArray {
        val out = ArrayList<Short>()
        for (s in segs) {
            val n = (SAMPLE_RATE * s.dur).toInt()
            var phase = 0.0
            for (i in 0 until n) {
                val t = i.toDouble() / n
                val f = s.f1 + (s.f2 - s.f1) * t
                phase += 2 * PI * f / SAMPLE_RATE
                val attack = min(1.0, i / (SAMPLE_RATE * 0.004))
                val env = attack * (1 - t).pow(if (s.decay) 2.0 else 0.7)
                val v = (sin(phase) + 0.3 * sin(2 * phase)) * env * volume
                out.add((v.coerceIn(-1.0, 1.0) * 32767).toInt().toShort())
            }
        }
        return out.toShortArray()
    }

    private fun writeWav(file: File, pcm: ShortArray) {
        val dataLen = pcm.size * 2
        val buf = ByteBuffer.allocate(44 + dataLen).order(ByteOrder.LITTLE_ENDIAN)
        buf.put("RIFF".toByteArray(Charsets.US_ASCII))
        buf.putInt(36 + dataLen)
        buf.put("WAVE".toByteArray(Charsets.US_ASCII))
        buf.put("fmt ".toByteArray(Charsets.US_ASCII))
        buf.putInt(16)
        buf.putShort(1)
        buf.putShort(1)
        buf.putInt(SAMPLE_RATE)
        buf.putInt(SAMPLE_RATE * 2)
        buf.putShort(2)
        buf.putShort(16)
        buf.put("data".toByteArray(Charsets.US_ASCII))
        buf.putInt(dataLen)
        for (s in pcm) buf.putShort(s)
        FileOutputStream(file).use { it.write(buf.array()) }
    }

    companion object {
        private const val SAMPLE_RATE = 22050
    }
}
