package com.udyneos.pixelsaga.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.MediaPlayer
import android.media.SoundPool
import kotlin.math.PI
import kotlin.math.max
import kotlin.math.sin
import kotlin.random.Random

enum class Sfx { SWING, HIT, HURT, GOLD, LEVELUP, SKILL }

/**
 * Efek suara dan musik.
 * - Kalau ada assets/audio/<nama>.ogg (swing, hit, hurt, gold, levelup, skill), berkas itu dipakai.
 * - Kalau tidak, efek dibuat lewat kode dan diputar dengan AudioTrack.
 * - Musik hanya ada kalau assets/audio/music.ogg disediakan.
 */
class Audio(private val context: Context) {
    var sfxOn = true
    var musicOn = true
        set(value) {
            field = value
            if (value) startMusic() else pauseMusic()
        }

    companion object {
        private const val RATE = 22050
    }

    private val attrs = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_GAME)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
        .build()

    private val pool: SoundPool = SoundPool.Builder().setMaxStreams(6).setAudioAttributes(attrs).build()
    private val poolIds = HashMap<Sfx, Int>()
    private val tracks = HashMap<Sfx, AudioTrack>()
    private var music: MediaPlayer? = null
    private var musicTried = false

    init {
        for (s in Sfx.values()) {
            try {
                val fd = context.assets.openFd("audio/${s.name.lowercase()}.ogg")
                poolIds[s] = pool.load(fd, 1)
                fd.close()
            } catch (e: Exception) {
                // Tidak ada berkas, pakai suara buatan kode.
            }
        }
    }

    fun play(s: Sfx) {
        if (!sfxOn) return
        val id = poolIds[s]
        if (id != null) {
            pool.play(id, 1f, 1f, 1, 0, 1f)
            return
        }
        try {
            val t = tracks.getOrPut(s) { buildTrack(s) }
            t.stop()
            t.reloadStaticData()
            t.play()
        } catch (e: Exception) {
            // Perangkat tanpa keluaran audio: abaikan.
        }
    }

    fun startMusic() {
        if (!musicOn) return
        if (music == null && !musicTried) {
            musicTried = true
            try {
                val fd = context.assets.openFd("audio/music.ogg")
                music = MediaPlayer().apply {
                    setDataSource(fd.fileDescriptor, fd.startOffset, fd.length)
                    isLooping = true
                    setVolume(0.5f, 0.5f)
                    prepare()
                }
                fd.close()
            } catch (e: Exception) {
                music = null
            }
        }
        try { music?.start() } catch (e: Exception) { }
    }

    fun pauseMusic() {
        try { if (music?.isPlaying == true) music?.pause() } catch (e: Exception) { }
    }

    fun release() {
        pauseMusic()
        music?.release()
        music = null
        pool.release()
        for (t in tracks.values) t.release()
        tracks.clear()
    }

    // ---- sintesis ----

    private fun buildTrack(s: Sfx): AudioTrack {
        val data = synth(s)
        val bytes = data.size * 2
        val track = AudioTrack.Builder()
            .setAudioAttributes(attrs)
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(RATE)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build(),
            )
            .setBufferSizeInBytes(bytes)
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()
        track.write(data, 0, data.size)
        return track
    }

    /** wave: 0 sinus, 1 kotak, 2 gigi gergaji, 3 derau. */
    private fun segment(f0: Float, f1: Float, ms: Int, wave: Int, vol: Float): ShortArray {
        val n = RATE * ms / 1000
        val out = ShortArray(n)
        var phase = 0.0
        val rnd = Random(7)
        for (i in 0 until n) {
            val p = i.toFloat() / n
            val f = f0 + (f1 - f0) * p
            phase += 2.0 * PI * f / RATE
            val raw = when (wave) {
                0 -> sin(phase).toFloat()
                1 -> if (sin(phase) >= 0) 1f else -1f
                2 -> ((phase / (2.0 * PI)) % 1.0).toFloat() * 2f - 1f
                else -> rnd.nextFloat() * 2f - 1f
            }
            // Bungkus amplitudo: naik cepat, turun halus.
            val env = max(0f, 1f - p) * minOf(1f, i / 80f)
            out[i] = (raw * env * vol * Short.MAX_VALUE).toInt().toShort()
        }
        return out
    }

    private fun synth(s: Sfx): ShortArray = when (s) {
        Sfx.SWING -> segment(900f, 300f, 90, 3, 0.25f)
        Sfx.HIT -> segment(220f, 110f, 80, 1, 0.30f)
        Sfx.HURT -> segment(180f, 80f, 170, 2, 0.35f)
        Sfx.GOLD -> segment(880f, 880f, 60, 0, 0.25f) + segment(1320f, 1320f, 90, 0, 0.25f)
        Sfx.LEVELUP -> segment(523f, 523f, 90, 0, 0.3f) + segment(659f, 659f, 90, 0, 0.3f) +
            segment(784f, 784f, 90, 0, 0.3f) + segment(1047f, 1047f, 180, 0, 0.3f)
        Sfx.SKILL -> segment(300f, 900f, 220, 0, 0.3f)
    }
}
