package com.example.game.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import java.util.concurrent.ConcurrentLinkedQueue
import kotlin.concurrent.thread
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * Procedural real-time horror synthesizer using AudioTrack (zero external audio files needed).
 * Generates ominous dark ambient drone, proximity heartbeat, heavy Gorilla knuckle thuds,
 * footsteps, fuse chimes, roars, and the brutal jumpscare mauling shriek.
 */
class HorrorAudioEngine {

    private class ActiveSound(
        val type: SoundType,
        val volume: Float,
        var age: Float = 0f,
        val duration: Float
    )

    private enum class SoundType {
        FLASHLIGHT_CLICK,
        PLAYER_STEP,
        MONSTER_THUD,
        FUSE_ON,
        BATTERY_PICKUP,
        GATE_UNLOCK,
        MONSTER_ROAR,
        BRUTAL_KILL,
        ESCAPE_CHIME
    }

    @Volatile private var running = false
    @Volatile private var muted = false
    @Volatile private var inGame = false
    @Volatile private var dangerLevel = 0f

    private val pendingQueue = ConcurrentLinkedQueue<ActiveSound>()
    private var audioThread: Thread? = null

    fun setMuted(isMuted: Boolean) {
        muted = isMuted
    }

    fun setGameActive(active: Boolean) {
        inGame = active
    }

    fun setDangerLevel(danger: Float) {
        dangerLevel = danger.coerceIn(0f, 1f)
    }

    fun start() {
        if (running) return
        running = true
        audioThread = thread(start = true, isDaemon = true, name = "HollowApeAudio") {
            runAudioLoop()
        }
    }

    fun stop() {
        running = false
        audioThread?.join(300)
        audioThread = null
    }

    fun playFlashlightClick() = enqueue(SoundType.FLASHLIGHT_CLICK, 0.55f, 0.08f)
    fun playPlayerStep(sprinting: Boolean) = enqueue(SoundType.PLAYER_STEP, if (sprinting) 0.34f else 0.20f, 0.10f)
    fun playMonsterStep(distance: Float) {
        val vol = ((26f - distance) / 24f).coerceIn(0.04f, 0.92f)
        enqueue(SoundType.MONSTER_THUD, vol, 0.24f)
    }
    fun playFuseActivated() = enqueue(SoundType.FUSE_ON, 0.72f, 0.45f)
    fun playBatteryPickup() = enqueue(SoundType.BATTERY_PICKUP, 0.60f, 0.28f)
    fun playGateUnlocked() = enqueue(SoundType.GATE_UNLOCK, 0.85f, 0.90f)
    fun playMonsterRoar() = enqueue(SoundType.MONSTER_ROAR, 0.90f, 0.85f)
    fun playBrutalKill() = enqueue(SoundType.BRUTAL_KILL, 1.0f, 1.55f)
    fun playEscapeChime() = enqueue(SoundType.ESCAPE_CHIME, 0.80f, 0.85f)

    private fun enqueue(type: SoundType, volume: Float, duration: Float) {
        if (muted) return
        pendingQueue.add(ActiveSound(type, volume, 0f, duration))
    }

    private fun runAudioLoop() {
        val sampleRate = 22050
        val minBuf = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(2048)

        val track = try {
            AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(minBuf)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()
        } catch (_: Throwable) {
            return
        }

        try {
            track.play()
        } catch (_: Throwable) {
            track.release()
            return
        }

        val chunkSamples = 512
        val pcm = ShortArray(chunkSamples)
        val activeSounds = ArrayList<ActiveSound>(16)

        var timeSec = 0.0
        var heartbeatClock = 0.0
        var noiseLP = 0f
        val dt = 1.0f / sampleRate

        while (running) {
            while (true) {
                val next = pendingQueue.poll() ?: break
                if (activeSounds.size < 16) activeSounds.add(next)
            }

            if (muted) {
                pcm.fill(0)
                track.write(pcm, 0, pcm.size)
                continue
            }

            val curDanger = dangerLevel
            val heartInterval = 1.0 - curDanger * 0.62 // 60 BPM -> ~160 BPM

            for (i in 0 until chunkSamples) {
                var sample = 0f
                timeSec += dt
                heartbeatClock += dt
                if (heartbeatClock >= heartInterval) {
                    heartbeatClock -= heartInterval
                }

                // 1. Dark atmospheric drone + eerie wind when in-game
                if (inGame) {
                    val drone = (sin(timeSec * 2.0 * PI * 46.0) * 0.08 +
                        sin(timeSec * 2.0 * PI * 49.5) * 0.06).toFloat()
                    val rawNoise = (Random.nextFloat() * 2f - 1f)
                    noiseLP = noiseLP * 0.96f + rawNoise * 0.04f
                    val terrorStatic = curDanger * curDanger * noiseLP * 0.25f

                    // Dynamic heartbeat ("lub-dub")
                    var hb = 0f
                    if (curDanger > 0.12f) {
                        val t1 = heartbeatClock.toFloat()
                        if (t1 < 0.11f) {
                            hb += sin(t1 * 2f * PI.toFloat() * 54f) * exp(-t1 * 28f) * (0.20f + curDanger * 0.45f)
                        }
                        val t2 = t1 - 0.18f
                        if (t2 in 0f..0.10f) {
                            hb += sin(t2 * 2f * PI.toFloat() * 48f) * exp(-t2 * 32f) * (0.14f + curDanger * 0.35f)
                        }
                    }
                    sample += drone + terrorStatic + hb
                }

                // 2. Mix active one-shot SFX
                var idx = activeSounds.size - 1
                while (idx >= 0) {
                    val s = activeSounds[idx]
                    val t = s.age
                    val sig = synthesizeSfx(s.type, t) * s.volume
                    sample += sig
                    s.age += dt
                    if (s.age >= s.duration) {
                        activeSounds.removeAt(idx)
                    }
                    idx--
                }

                // Soft clip limiter to prevent harsh digital wrap
                val clamped = (sample / (1f + kotlin.math.abs(sample) * 0.45f)).coerceIn(-0.98f, 0.98f)
                pcm[i] = (clamped * 32767f).toInt().toShort()
            }

            track.write(pcm, 0, pcm.size)
        }

        try {
            track.stop()
        } catch (_: Throwable) {
        }
        track.release()
    }

    private fun synthesizeSfx(type: SoundType, t: Float): Float {
        return when (type) {
            SoundType.FLASHLIGHT_CLICK -> {
                val env = exp(-t * 85f)
                (sin(t * 2f * PI.toFloat() * 1900f) + (Random.nextFloat() - 0.5f)) * env * 0.45f
            }
            SoundType.PLAYER_STEP -> {
                val env = exp(-t * 42f)
                val thump = sin(t * 2f * PI.toFloat() * 115f)
                val grit = (Random.nextFloat() * 2f - 1f) * 0.45f
                (thump * 0.6f + grit) * env * 0.4f
            }
            SoundType.MONSTER_THUD -> {
                // Heavy ape knuckle slam into ground
                val env = exp(-t * 16f)
                val freq = 72f - t * 140f
                val sub = sin(t * 2f * PI.toFloat() * freq.coerceAtLeast(32f))
                val crunch = (Random.nextFloat() * 2f - 1f) * exp(-t * 34f) * 0.45f
                (sub * 0.85f + crunch) * env * 0.72f
            }
            SoundType.FUSE_ON -> {
                val env = exp(-t * 5.5f)
                val f1 = sin(t * 2f * PI.toFloat() * 440f)
                val f2 = sin(t * 2f * PI.toFloat() * 660f)
                val hum = sin(t * 2f * PI.toFloat() * 120f)
                (f1 * 0.4f + f2 * 0.35f + hum * 0.25f) * env * 0.55f
            }
            SoundType.BATTERY_PICKUP -> {
                val env = exp(-t * 10f)
                val sweep = 520f + t * 1200f
                sin(t * 2f * PI.toFloat() * sweep) * env * 0.45f
            }
            SoundType.GATE_UNLOCK -> {
                val env = exp(-t * 2.6f)
                val chord = sin(t * 2f * PI.toFloat() * 220f) +
                    sin(t * 2f * PI.toFloat() * 330f) +
                    sin(t * 2f * PI.toFloat() * 440f)
                chord * 0.25f * env
            }
            SoundType.MONSTER_ROAR -> {
                // Deep monstrous gorilla roar
                val env = (t * 8f).coerceAtMost(1f) * exp(-t * 2.4f)
                val f = 140f - t * 65f
                val growl = sin(t * 2f * PI.toFloat() * f) +
                    0.6f * sin(t * 2f * PI.toFloat() * (f * 2.1f))
                val grit = (Random.nextFloat() * 2f - 1f) * 0.45f
                val raw = growl * 0.65f + grit
                // Hard distortion
                (raw * 2.2f).coerceIn(-0.9f, 0.9f) * env * 0.75f
            }
            SoundType.BRUTAL_KILL -> {
                // Ear-shattering dissonant horror shriek + bone-crunch sub impact
                val attack = (t * 24f).coerceAtMost(1f)
                val decay = exp(-t * 1.45f)
                val shriek = sin(t * 2f * PI.toFloat() * (680f + sin(t * 48f) * 190f)) +
                    sin(t * 2f * PI.toFloat() * (930f + sin(t * 37f) * 240f)) * 0.8f
                val roar = sin(t * 2f * PI.toFloat() * 92f) * exp(-t * 3.5f) * 1.1f
                val crunch = (Random.nextFloat() * 2f - 1f) * (if (t < 0.45f) 0.9f else 0.35f)
                val mix = (shriek * 0.45f + roar + crunch * 0.65f) * 1.8f
                mix.coerceIn(-1f, 1f) * attack * decay
            }
            SoundType.ESCAPE_CHIME -> {
                val env = exp(-t * 2.4f)
                val notes = sin(t * 2f * PI.toFloat() * 392f) +
                    sin(t * 2f * PI.toFloat() * 493.88f) +
                    sin(t * 2f * PI.toFloat() * 587.33f)
                notes * 0.25f * env
            }
        }
    }
}
