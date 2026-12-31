package com.bily31.auroraquest

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import com.bily31.auroraquest.data.AppSettings
import com.bily31.auroraquest.data.SaveRepository
import com.bily31.auroraquest.engine.GameAction
import com.bily31.auroraquest.engine.GameEngine
import com.bily31.auroraquest.engine.GameState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** Everything the UI renders: the immutable engine state plus settings. */
data class UiState(
    val game: GameState,
    val settings: AppSettings
)

class GameViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = SaveRepository(app)

    private val _ui = MutableStateFlow(
        UiState(
            game = repo.loadState() ?: GameEngine.newGame(freshSeed()).also(repo::saveState),
            settings = repo.loadSettings()
        )
    )
    val ui: StateFlow<UiState> = _ui.asStateFlow()

    /** Applies an action through the pure engine and auto-saves when the state changed. */
    fun dispatch(action: GameAction) {
        val before = _ui.value.game
        val after = GameEngine.reduce(before, action)
        if (after != before) {
            _ui.update { it.copy(game = after) }
            repo.saveState(after)
        }
    }

    /** Starts a new run (used by the result overlay) with a new seed. */
    fun newRun() {
        val fresh = GameEngine.newGame(freshSeed())
        _ui.update { it.copy(game = fresh) }
        repo.saveState(fresh)
    }

    /** Reset save: wipes the stored game and starts over (UI asks for confirmation first). */
    fun resetSave() {
        repo.clearState()
        newRun()
    }

    fun setAccent(index: Int) = updateSettings { it.copy(accentIndex = index) }

    fun setReducedMotion(enabled: Boolean) = updateSettings { it.copy(reducedMotion = enabled) }

    fun setTextScale(scale: Float) = updateSettings { it.copy(textScale = scale.coerceIn(0.85f, 1.4f)) }

    private fun updateSettings(f: (AppSettings) -> AppSettings) {
        val next = f(_ui.value.settings)
        _ui.update { it.copy(settings = next) }
        repo.saveSettings(next)
    }

    /** The UI layer may use wall-clock time for a new seed; the engine itself stays deterministic. */
    private fun freshSeed(): Long = System.nanoTime() xor 0x5DEECE66DL
}
