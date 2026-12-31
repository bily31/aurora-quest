package com.bily31.auroraquest

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bily31.auroraquest.engine.GameAction
import com.bily31.auroraquest.engine.GameStatus
import com.bily31.auroraquest.ui.components.AuroraBackground
import com.bily31.auroraquest.ui.components.EventSheet
import com.bily31.auroraquest.ui.components.ResultOverlay
import com.bily31.auroraquest.ui.screens.BridgeScreen
import com.bily31.auroraquest.ui.screens.CodexScreen
import com.bily31.auroraquest.ui.screens.RefitScreen
import com.bily31.auroraquest.ui.screens.SettingsScreen
import com.bily31.auroraquest.ui.screens.StarMapScreen
import com.bily31.auroraquest.ui.theme.Accent
import com.bily31.auroraquest.ui.theme.AqColors
import com.bily31.auroraquest.ui.theme.AuroraTheme

private enum class Tab(val label: String) {
    BRIDGE("Bridge"), MAP("Star Map"), REFIT("Refit"), CODEX("Codex"), SETTINGS("Settings")
}

class MainActivity : ComponentActivity() {
    private val vm: GameViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val ui by vm.ui.collectAsStateWithLifecycle()
            val accent = Accent.entries[ui.settings.accentIndex.coerceIn(0, Accent.entries.lastIndex)]
            AuroraTheme(
                accent = accent,
                reducedMotion = ui.settings.reducedMotion,
                textScale = ui.settings.textScale
            ) {
                AuroraBackground(Modifier.fillMaxSize()) {
                    AppRoot(vm)
                }
            }
        }
    }
}

@Composable
private fun AppRoot(vm: GameViewModel) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    var tabIndex by rememberSaveable { mutableIntStateOf(0) }
    val tabs = Tab.entries
    val tab = tabs[tabIndex.coerceIn(0, tabs.lastIndex)]
    val state = ui.game

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            AnimatedContent(
                targetState = tab,
                modifier = Modifier.fillMaxWidth().weight(1f),
                transitionSpec = {
                    val dir = if (targetState.ordinal > initialState.ordinal) 1 else -1
                    (fadeIn() + slideInHorizontally { it / 8 * dir }) togetherWith
                        (fadeOut() + slideOutHorizontally { -it / 8 * dir })
                },
                label = "tabs"
            ) { current ->
                when (current) {
                    Tab.BRIDGE -> BridgeScreen(state, vm::dispatch, Modifier.fillMaxSize())
                    Tab.MAP -> StarMapScreen(state, vm::dispatch, Modifier.fillMaxSize())
                    Tab.REFIT -> RefitScreen(state, vm::dispatch, Modifier.fillMaxSize())
                    Tab.CODEX -> CodexScreen(state, Modifier.fillMaxSize())
                    Tab.SETTINGS -> SettingsScreen(
                        settings = ui.settings,
                        onAccent = vm::setAccent,
                        onReducedMotion = vm::setReducedMotion,
                        onTextScale = vm::setTextScale,
                        onResetSave = vm::resetSave,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
            NavBar(tabs, tab) { tabIndex = it.ordinal }
        }

        if (state.pendingEvent != null && state.status == GameStatus.PLAYING) {
            EventSheet(state, vm::dispatch, Modifier.fillMaxSize())
        }
        if (state.status != GameStatus.PLAYING) {
            ResultOverlay(state, vm::newRun, Modifier.fillMaxSize())
        }
    }
}

@Composable
private fun NavBar(tabs: List<Tab>, selected: Tab, onSelect: (Tab) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(AqColors.Deep.copy(alpha = 0.92f))
    ) {
        tabs.forEach { t ->
            val isSel = t == selected
            Box(
                Modifier
                    .weight(1f)
                    .heightIn(min = 56.dp)
                    .clickable { onSelect(t) }
                    .semantics {
                        contentDescription = "Open ${t.label}"
                        this.selected = isSel
                    },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    t.label,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (isSel) AqColors.Teal else AqColors.Muted,
                    maxLines = 1
                )
            }
        }
    }
}
