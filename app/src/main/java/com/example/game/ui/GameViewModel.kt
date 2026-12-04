package com.example.game.ui

import android.app.Application
import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.lifecycle.AndroidViewModel
import com.example.game.audio.HorrorAudioEngine
import com.example.game.engine.GameEventsListener
import com.example.game.engine.GameSimulation
import com.example.game.model.Difficulty
import com.example.game.model.GameHudState
import com.example.game.model.GamePhase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class GameViewModel(application: Application) : AndroidViewModel(application), GameEventsListener {

    private val prefs = application.getSharedPreferences("hollow_ape_prefs", Context.MODE_PRIVATE)
    val audioEngine = HorrorAudioEngine()
    val simulation = GameSimulation(this)

    private val _hudState = MutableStateFlow(loadInitialState())
    val hudState: StateFlow<GameHudState> = _hudState.asStateFlow()

    private var lastSavedPhase = GamePhase.TITLE

    init {
        val state = _hudState.value
        audioEngine.setMuted(state.audioMuted)
        simulation.syncMetaStats(
            best = state.bestEscapeSeconds,
            deaths = state.totalDeaths,
            escapes = state.totalEscapes,
            muted = state.audioMuted
        )
        audioEngine.start()
    }

    private fun loadInitialState(): GameHudState {
        val bestRaw = prefs.getFloat("best_escape_sec", -1f)
        val best = if (bestRaw > 0f) bestRaw else null
        val deaths = prefs.getInt("total_deaths", 0)
        val escapes = prefs.getInt("total_escapes", 0)
        val muted = prefs.getBoolean("audio_muted", false)
        return GameHudState(
            bestEscapeSeconds = best,
            totalDeaths = deaths,
            totalEscapes = escapes,
            audioMuted = muted
        )
    }

    fun selectDifficulty(difficulty: Difficulty) {
        _hudState.value = _hudState.value.copy(difficulty = difficulty)
    }

    fun startNewRun(difficulty: Difficulty = _hudState.value.difficulty) {
        audioEngine.setGameActive(true)
        audioEngine.setDangerLevel(0f)
        simulation.startNewRun(difficulty)
    }

    fun pauseGame() {
        audioEngine.setGameActive(false)
        simulation.pauseGame()
    }

    fun resumeGame() {
        audioEngine.setGameActive(true)
        simulation.resumeGame()
    }

    fun returnToTitle() {
        audioEngine.setGameActive(false)
        audioEngine.setDangerLevel(0f)
        simulation.returnToTitle()
    }

    fun toggleMute() {
        val next = !_hudState.value.audioMuted
        prefs.edit().putBoolean("audio_muted", next).apply()
        audioEngine.setMuted(next)
        _hudState.value = _hudState.value.copy(audioMuted = next)
        val s = _hudState.value
        simulation.syncMetaStats(s.bestEscapeSeconds, s.totalDeaths, s.totalEscapes, next)
    }

    fun setMoveInput(x: Float, y: Float) = simulation.setMoveInput(x, y)
    fun addLookDelta(yawDeg: Float, pitchDeg: Float) = simulation.addLookDelta(yawDeg, pitchDeg)
    fun setSprinting(sprinting: Boolean) = simulation.setSprinting(sprinting)
    fun toggleFlashlight() = simulation.toggleFlashlight()
    fun triggerJumpDash() = simulation.triggerJumpDash()
    fun interact() = simulation.interact()

    fun onAppPaused() {
        if (_hudState.value.phase == GamePhase.PLAYING) {
            pauseGame()
        } else {
            audioEngine.setGameActive(false)
        }
    }

    override fun onHudUpdated(hud: GameHudState) {
        _hudState.value = hud
        audioEngine.setDangerLevel(hud.dangerLevel)
        audioEngine.setGameActive(hud.phase == GamePhase.PLAYING || hud.phase == GamePhase.JUMPSCARE)

        if (hud.phase != lastSavedPhase) {
            lastSavedPhase = hud.phase
            if (hud.phase == GamePhase.DEAD || hud.phase == GamePhase.ESCAPED) {
                val editor = prefs.edit()
                    .putInt("total_deaths", hud.totalDeaths)
                    .putInt("total_escapes", hud.totalEscapes)
                hud.bestEscapeSeconds?.let { editor.putFloat("best_escape_sec", it) }
                editor.apply()
            }
        }
    }

    override fun onFlashlightToggled(on: Boolean) {
        audioEngine.playFlashlightClick()
    }

    override fun onFuseCollected(count: Int, total: Int) {
        audioEngine.playFuseActivated()
        vibratePulse(45L)
    }

    override fun onBatteryPickedUp() {
        audioEngine.playBatteryPickup()
        vibratePulse(30L)
    }

    override fun onExitUnlocked() {
        audioEngine.playGateUnlocked()
        vibratePulse(140L)
    }

    override fun onPlayerEscaped(survivalSeconds: Float) {
        audioEngine.playEscapeChime()
        vibratePulse(120L)
    }

    override fun onMonsterRoar() {
        audioEngine.playMonsterRoar()
        vibratePulse(90L)
    }

    override fun onMonsterStep(distance: Float) {
        audioEngine.playMonsterStep(distance)
    }

    override fun onPlayerStep(sprinting: Boolean) {
        audioEngine.playPlayerStep(sprinting)
    }

    override fun onBrutalKill() {
        audioEngine.playBrutalKill()
        vibrateBrutalKill()
    }

    private fun vibratePulse(ms: Long) {
        try {
            val vib = getVibrator() ?: return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vib.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                vib.vibrate(ms)
            }
        } catch (_: Throwable) {
        }
    }

    private fun vibrateBrutalKill() {
        try {
            val vib = getVibrator() ?: return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val timings = longArrayOf(0, 180, 50, 260, 60, 420)
                val amps = intArrayOf(0, 255, 0, 255, 0, 255)
                vib.vibrate(VibrationEffect.createWaveform(timings, amps, -1))
            } else {
                @Suppress("DEPRECATION")
                vib.vibrate(750L)
            }
        } catch (_: Throwable) {
        }
    }

    @Suppress("DEPRECATION")
    private fun getVibrator(): Vibrator? {
        val app = getApplication<Application>()
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val mgr = app.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            mgr?.defaultVibrator
        } else {
            app.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }

    override fun onCleared() {
        super.onCleared()
        audioEngine.stop()
    }
}
