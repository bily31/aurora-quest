package com.bily31.auroraquest.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.bily31.auroraquest.engine.EventCatalog
import com.bily31.auroraquest.engine.GameAction
import com.bily31.auroraquest.engine.GameState
import com.bily31.auroraquest.engine.GameStatus
import com.bily31.auroraquest.engine.LossReason
import com.bily31.auroraquest.ui.theme.AqColors

/** Bottom sheet shown while an event is pending; the only way forward is to pick one of the two choices. */
@Composable
fun EventSheet(state: GameState, onAction: (GameAction) -> Unit, modifier: Modifier = Modifier) {
    val pending = state.pendingEvent
    AnimatedVisibility(
        visible = pending != null && state.status == GameStatus.PLAYING,
        enter = fadeIn() + slideInVertically { it / 2 },
        exit = fadeOut() + slideOutVertically { it / 2 },
        modifier = modifier
    ) {
        val info = remember(pending) { pending?.let { EventCatalog.info(it.id) } }
        if (info != null) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.55f))
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {},
                contentAlignment = Alignment.BottomCenter
            ) {
                GlassCard(
                    Modifier
                        .navigationBarsPadding()
                        .padding(12.dp)
                        .semantics { contentDescription = "Event: ${info.title}" }
                ) {
                    Column(
                        Modifier.verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(info.title, style = MaterialTheme.typography.headlineSmall, color = AqColors.Amber)
                        Text(info.description, style = MaterialTheme.typography.bodyMedium, color = AqColors.Ink)
                        info.choices.forEachIndexed { index, choice ->
                            AqButton(
                                text = choice,
                                onClick = { onAction(GameAction.ResolveEvent(index)) },
                                modifier = Modifier.fillMaxWidth(),
                                description = "Choice ${index + 1}: $choice. ${info.effects[index]}"
                            )
                            Text(
                                info.effects[index],
                                style = MaterialTheme.typography.labelMedium,
                                color = AqColors.Muted
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Full-screen win/loss result with a button that starts a new run. */
@Composable
fun ResultOverlay(state: GameState, onNewRun: () -> Unit, modifier: Modifier = Modifier) {
    AnimatedVisibility(
        visible = state.status != GameStatus.PLAYING,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = modifier
    ) {
        val won = state.status == GameStatus.WON
        val title = if (won) "Aurora Reclaimed" else "Mission Lost"
        val body = when {
            won -> "All five relics are home on Terra after ${state.turn} turns."
            state.lossReason == LossReason.HULL_DESTROYED -> "The hull was torn apart after ${state.turn} turns."
            else -> "The ship is stranded without fuel after ${state.turn} turns."
        }
        Box(
            Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.75f))
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {},
            contentAlignment = Alignment.Center
        ) {
            GlassCard(Modifier.padding(24.dp).semantics { contentDescription = "Result: $title" }) {
                Text(
                    title,
                    style = MaterialTheme.typography.headlineMedium,
                    color = if (won) AqColors.Teal else AqColors.Amber,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    body,
                    style = MaterialTheme.typography.bodyLarge,
                    color = AqColors.Ink,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    "Relics ${state.relics}/5  |  Data ${state.data}  |  Alloys ${state.alloys}",
                    style = MaterialTheme.typography.labelLarge,
                    color = AqColors.Muted,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
                AqButton(
                    text = "Start new run",
                    onClick = onNewRun,
                    modifier = Modifier.fillMaxWidth(),
                    description = "Start a new run"
                )
            }
        }
    }
}
