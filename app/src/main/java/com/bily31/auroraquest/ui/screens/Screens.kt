package com.bily31.auroraquest.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.bily31.auroraquest.data.AppSettings
import com.bily31.auroraquest.engine.Balance
import com.bily31.auroraquest.engine.GameAction
import com.bily31.auroraquest.engine.GameEngine
import com.bily31.auroraquest.engine.GameState
import com.bily31.auroraquest.engine.StarSystem
import com.bily31.auroraquest.engine.UpgradeCategory
import com.bily31.auroraquest.engine.UpgradeId
import com.bily31.auroraquest.engine.WorldGenerator
import com.bily31.auroraquest.ui.components.AqButton
import com.bily31.auroraquest.ui.components.GlassCard
import com.bily31.auroraquest.ui.components.RadialGauge
import com.bily31.auroraquest.ui.components.StarMapCanvas
import com.bily31.auroraquest.ui.components.StaggeredIn
import com.bily31.auroraquest.ui.components.TelemetrySparkline
import com.bily31.auroraquest.ui.theme.Accent
import com.bily31.auroraquest.ui.theme.AqColors
import com.bily31.auroraquest.ui.theme.MonoNumber

private val ScreenPadding = 16.dp

@Composable
private fun ScreenColumn(modifier: Modifier, content: @Composable () -> Unit) {
    Column(
        modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = ScreenPadding, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) { content() }
}

@Composable
private fun Title(text: String) {
    Text(text, style = MaterialTheme.typography.headlineMedium, color = AqColors.Ink)
}

// ---------------------------------------------------------------- Bridge

@Composable
fun BridgeScreen(state: GameState, onAction: (GameAction) -> Unit, modifier: Modifier = Modifier) {
    val current = GameEngine.currentSystem(state)
    val samples = remember { mutableStateListOf<Int>() }
    LaunchedEffect(state.seed, state.turn, state.fuel) {
        samples.add(state.fuel)
        while (samples.size > 24) samples.removeAt(0)
    }
    ScreenColumn(modifier) {
        StaggeredIn(0) { Title("Bridge") }
        StaggeredIn(1) {
            GlassCard {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    RadialGauge("Hull", state.hull, GameEngine.maxHull(state), AqColors.Danger, Modifier.weight(1f))
                    RadialGauge("Fuel", state.fuel, GameEngine.maxFuel(state), AqColors.Teal, Modifier.weight(1f))
                    RadialGauge("Energy", state.energy, GameEngine.maxEnergy(state), AqColors.Amber, Modifier.weight(1f))
                }
            }
        }
        StaggeredIn(2) {
            GlassCard {
                Text("Mission", style = MaterialTheme.typography.titleMedium, color = AqColors.Cyan)
                Text(
                    "Collect ${Balance.RELIC_COUNT} relics, then return to Terra.",
                    style = MaterialTheme.typography.bodyMedium, color = AqColors.Ink
                )
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    repeat(Balance.RELIC_COUNT) { i ->
                        Text(
                            if (i < state.relics) "◆" else "◇",
                            style = MaterialTheme.typography.titleLarge,
                            color = if (i < state.relics) AqColors.Amber else AqColors.Muted
                        )
                    }
                    Text("  ${state.relics}/${Balance.RELIC_COUNT}", style = MonoNumber, color = AqColors.Ink)
                }
                Text(
                    "Turn ${state.turn} · ${current.name} (${current.x},${current.y}) · Alloys ${state.alloys} · Data ${state.data}",
                    style = MaterialTheme.typography.bodySmall, color = AqColors.Muted
                )
            }
        }
        StaggeredIn(3) {
            GlassCard {
                Text("Fuel telemetry", style = MaterialTheme.typography.titleMedium, color = AqColors.Cyan)
                TelemetrySparkline(
                    values = samples.toList(),
                    max = GameEngine.maxFuel(state),
                    color = AqColors.Teal,
                    description = "Fuel level over recent turns, now ${state.fuel}"
                )
            }
        }
        StaggeredIn(4) {
            GlassCard {
                Text("Quick actions", style = MaterialTheme.typography.titleMedium, color = AqColors.Cyan)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AqButton(
                        "Scan (${GameEngine.scanCost(state)})",
                        { onAction(GameAction.Scan) },
                        Modifier.weight(1f),
                        enabled = GameEngine.canScan(state),
                        description = "Scan nearby systems"
                    )
                    AqButton(
                        "Harvest",
                        { onAction(GameAction.Harvest) },
                        Modifier.weight(1f),
                        enabled = GameEngine.canHarvest(state),
                        description = "Harvest the current system"
                    )
                }
                AqButton(
                    "Collect Relic",
                    { onAction(GameAction.CollectRelic) },
                    Modifier.fillMaxWidth(),
                    enabled = GameEngine.canCollectRelic(state),
                    description = "Collect the relic in this system"
                )
            }
        }
        StaggeredIn(5) {
            GlassCard {
                Text("Ship log", style = MaterialTheme.typography.titleMedium, color = AqColors.Cyan)
                val recent = state.log.takeLast(5).reversed()
                if (recent.isEmpty()) {
                    Text("No entries yet.", style = MaterialTheme.typography.bodyMedium, color = AqColors.Muted)
                }
                recent.forEach {
                    Text("T${it.turn}  ${it.text}", style = MaterialTheme.typography.bodySmall, color = AqColors.Ink)
                }
            }
        }
    }
}

// ---------------------------------------------------------------- Star Map

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StarMapScreen(state: GameState, onAction: (GameAction) -> Unit, modifier: Modifier = Modifier) {
    var selectedId by rememberSaveable { mutableStateOf<Int?>(null) }
    val selected = state.systems.firstOrNull { it.id == selectedId }
    Column(modifier.fillMaxSize().padding(horizontal = ScreenPadding, vertical = 12.dp)) {
        Title("Star Map")
        Text(
            "Drag to pan, pinch to zoom, tap a system for details. Jump range ${"%.1f".format(GameEngine.jumpRange(state))}.",
            style = MaterialTheme.typography.bodySmall, color = AqColors.Muted
        )
        Spacer(Modifier.height(8.dp))
        StarMapCanvas(
            state = state,
            selectedId = selectedId,
            onSelect = { selectedId = it },
            modifier = Modifier.fillMaxWidth().weight(1f)
        )
    }
    if (selected != null) {
        ModalBottomSheet(
            onDismissRequest = { selectedId = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = AqColors.Deep,
            contentColor = AqColors.Ink
        ) {
            SystemDetails(state, selected, onJump = {
                onAction(GameAction.Jump(selected.id))
                selectedId = null
            })
        }
    }
}

@Composable
private fun SystemDetails(state: GameState, system: StarSystem, onJump: () -> Unit) {
    val current = GameEngine.currentSystem(state)
    val here = system.id == current.id
    val distance = WorldGenerator.distance(current, system)
    val inRange = GameEngine.inJumpRange(state).any { it.id == system.id }
    val cost = if (here) 0 else GameEngine.fuelCost(state, current, system)
    val affordable = cost <= state.fuel
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(system.name, style = MaterialTheme.typography.headlineSmall, color = AqColors.Ink)
        Text(
            "${system.type.label} · Sector (${system.x},${system.y}) · Danger ${system.danger}",
            style = MaterialTheme.typography.labelLarge, color = AqColors.Cyan
        )
        Text(
            if (system.scanned || system.visited) system.lore else "Unscanned. Scan from a nearby system to reveal details.",
            style = MaterialTheme.typography.bodyMedium, color = AqColors.Ink
        )
        if (system.scanned || system.visited) {
            Text(
                "Resources: fuel ${system.resources.fuel} · energy ${system.resources.energy} · alloys ${system.resources.alloys} · data ${system.resources.data}" +
                    if (system.harvested) " (harvested)" else "",
                style = MaterialTheme.typography.bodySmall, color = AqColors.Muted
            )
            if (system.hasRelic) {
                Text(
                    if (system.relicCollected) "Relic collected." else "A relic signature is present.",
                    style = MaterialTheme.typography.bodySmall, color = AqColors.Amber
                )
            }
        }
        Text(
            if (here) "You are here." else "Distance ${"%.2f".format(distance)} · fuel cost $cost" +
                if (!inRange) " · out of jump range" else if (!affordable) " · not enough fuel" else "",
            style = MaterialTheme.typography.bodySmall, color = AqColors.Muted
        )
        AqButton(
            if (here) "Current location" else "Jump to ${system.name}",
            onJump,
            Modifier.fillMaxWidth(),
            enabled = !here && inRange && affordable && state.pendingEvent == null,
            description = "Jump to ${system.name}"
        )
    }
}

// ---------------------------------------------------------------- Refit

@Composable
fun RefitScreen(state: GameState, onAction: (GameAction) -> Unit, modifier: Modifier = Modifier) {
    ScreenColumn(modifier) {
        StaggeredIn(0) { Title("Refit") }
        StaggeredIn(1) {
            GlassCard {
                Text("Resources", style = MaterialTheme.typography.titleMedium, color = AqColors.Cyan)
                Text("Alloys ${state.alloys}   Data ${state.data}", style = MonoNumber, color = AqColors.Ink)
                Text(
                    "Jump range ${"%.1f".format(GameEngine.jumpRange(state))} · Scan range ${"%.1f".format(GameEngine.scanRange(state))} · Hull cap ${GameEngine.maxHull(state)} · Fuel cap ${GameEngine.maxFuel(state)}",
                    style = MaterialTheme.typography.bodySmall, color = AqColors.Muted
                )
            }
        }
        UpgradeCategory.entries.forEachIndexed { ci, category ->
            StaggeredIn(2 + ci) {
                GlassCard {
                    Text(category.label, style = MaterialTheme.typography.titleLarge, color = AqColors.Violet)
                    UpgradeId.entries.filter { it.category == category }.sortedBy { it.tier }.forEach { upgrade ->
                        UpgradeRow(state, upgrade, onAction)
                    }
                }
            }
        }
    }
}

@Composable
private fun UpgradeRow(state: GameState, upgrade: UpgradeId, onAction: (GameAction) -> Unit) {
    val owned = GameEngine.has(state, upgrade)
    val blocker = GameEngine.upgradeBlocker(state, upgrade)
    Column(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            "Tier ${upgrade.tier} · ${upgrade.title}" + if (owned) "  ✓" else "",
            style = MaterialTheme.typography.titleMedium,
            color = if (owned) AqColors.Teal else AqColors.Ink
        )
        Text(upgrade.effect, style = MaterialTheme.typography.bodySmall, color = AqColors.Muted)
        Text("Cost: ${upgrade.alloyCost} alloys, ${upgrade.dataCost} data", style = MaterialTheme.typography.labelMedium, color = AqColors.Amber)
        if (!owned) {
            if (blocker != null) {
                Text(blocker, style = MaterialTheme.typography.labelMedium, color = AqColors.Danger)
            }
            AqButton(
                "Install",
                { onAction(GameAction.BuyUpgrade(upgrade)) },
                Modifier.fillMaxWidth(),
                enabled = blocker == null,
                description = "Buy upgrade ${upgrade.title}"
            )
        }
    }
}

// ---------------------------------------------------------------- Codex

private enum class CodexFilter(val label: String) {
    ALL("All"), VISITED("Visited"), SCANNED("Scanned"), RELICS("Relics")
}

@Composable
fun CodexScreen(state: GameState, modifier: Modifier = Modifier) {
    var query by rememberSaveable { mutableStateOf("") }
    var filterName by rememberSaveable { mutableStateOf(CodexFilter.ALL.name) }
    val filter = CodexFilter.valueOf(filterName)
    val known = state.systems.filter { it.scanned || it.visited }
    val shown = state.systems.filter { s ->
        val matchesQuery = query.isBlank() ||
            ((s.scanned || s.visited) && (s.name.contains(query, true) || s.type.label.contains(query, true) || s.lore.contains(query, true)))
        val matchesFilter = when (filter) {
            CodexFilter.ALL -> true
            CodexFilter.VISITED -> s.visited
            CodexFilter.SCANNED -> s.scanned
            CodexFilter.RELICS -> s.hasRelic && s.scanned
        }
        matchesQuery && matchesFilter
    }
    ScreenColumn(modifier) {
        Title("Codex")
        Text("${known.size} of ${state.systems.size} systems catalogued", style = MaterialTheme.typography.bodySmall, color = AqColors.Muted)
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Search the codex" },
            label = { Text("Search systems") },
            singleLine = true,
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = AqColors.Ink, unfocusedTextColor = AqColors.Ink,
                focusedBorderColor = AqColors.Teal, unfocusedBorderColor = AqColors.Muted,
                focusedLabelColor = AqColors.Teal, unfocusedLabelColor = AqColors.Muted,
                cursorColor = AqColors.Teal
            )
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            CodexFilter.entries.forEach { f ->
                FilterChip(
                    selected = f == filter,
                    onClick = { filterName = f.name },
                    label = { Text(f.label) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = AqColors.Teal.copy(alpha = 0.3f),
                        selectedLabelColor = AqColors.Ink,
                        labelColor = AqColors.Muted
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true, selected = f == filter,
                        borderColor = AqColors.Muted, selectedBorderColor = AqColors.Teal
                    )
                )
            }
        }
        if (shown.isEmpty()) {
            GlassCard { Text("No entries match.", style = MaterialTheme.typography.bodyMedium, color = AqColors.Muted) }
        }
        shown.forEachIndexed { i, s ->
            StaggeredIn(minOf(i, 8)) {
                GlassCard {
                    val revealed = s.scanned || s.visited
                    Text(if (revealed) s.name else "Unknown signal #${s.id}", style = MaterialTheme.typography.titleMedium, color = AqColors.Ink)
                    if (revealed) {
                        Text(
                            "${s.type.label} · (${s.x},${s.y}) · Danger ${s.danger}" +
                                (if (s.visited) " · visited" else "") + (if (s.harvested) " · harvested" else ""),
                            style = MaterialTheme.typography.labelMedium, color = AqColors.Cyan
                        )
                        Text(s.lore, style = MaterialTheme.typography.bodySmall, color = AqColors.Muted)
                    } else {
                        Text("Scan this sector to catalogue the system.", style = MaterialTheme.typography.bodySmall, color = AqColors.Muted)
                    }
                }
            }
        }
        GlassCard {
            Text("Journal", style = MaterialTheme.typography.titleMedium, color = AqColors.Violet)
            val entries = state.log.filter { query.isBlank() || it.text.contains(query, true) }.takeLast(30).reversed()
            if (entries.isEmpty()) Text("No journal entries.", style = MaterialTheme.typography.bodySmall, color = AqColors.Muted)
            entries.forEach { Text("T${it.turn}  ${it.text}", style = MaterialTheme.typography.bodySmall, color = AqColors.Ink) }
        }
    }
}

// ---------------------------------------------------------------- Settings

@Composable
fun SettingsScreen(
    settings: AppSettings,
    onAccent: (Int) -> Unit,
    onReducedMotion: (Boolean) -> Unit,
    onTextScale: (Float) -> Unit,
    onResetSave: () -> Unit,
    modifier: Modifier = Modifier
) {
    var confirmReset by rememberSaveable { mutableStateOf(false) }
    ScreenColumn(modifier) {
        Title("Settings")
        GlassCard {
            Text("Accent color", style = MaterialTheme.typography.titleMedium, color = AqColors.Cyan)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Accent.entries.forEachIndexed { i, a ->
                    FilterChip(
                        selected = i == settings.accentIndex,
                        onClick = { onAccent(i) },
                        label = { Text(a.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = a.color.copy(alpha = 0.35f),
                            selectedLabelColor = AqColors.Ink,
                            labelColor = AqColors.Muted
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true, selected = i == settings.accentIndex,
                            borderColor = AqColors.Muted, selectedBorderColor = a.color
                        )
                    )
                }
            }
        }
        GlassCard {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Reduce motion", style = MaterialTheme.typography.titleMedium, color = AqColors.Ink)
                    Text("Stops looping and large animations.", style = MaterialTheme.typography.bodySmall, color = AqColors.Muted)
                }
                Switch(
                    checked = settings.reducedMotion,
                    onCheckedChange = onReducedMotion,
                    modifier = Modifier.semantics { contentDescription = "Reduce motion" },
                    colors = SwitchDefaults.colors(checkedTrackColor = AqColors.Teal, checkedThumbColor = AqColors.Night)
                )
            }
        }
        GlassCard {
            Text("Text size ${(settings.textScale * 100).toInt()}%", style = MaterialTheme.typography.titleMedium, color = AqColors.Ink)
            Slider(
                value = settings.textScale,
                onValueChange = onTextScale,
                valueRange = 0.85f..1.4f,
                modifier = Modifier.semantics { contentDescription = "Text size" },
                colors = SliderDefaults.colors(thumbColor = AqColors.Teal, activeTrackColor = AqColors.Teal)
            )
        }
        GlassCard {
            Text("Save data", style = MaterialTheme.typography.titleMedium, color = AqColors.Danger)
            Text("Progress is saved automatically after every action.", style = MaterialTheme.typography.bodySmall, color = AqColors.Muted)
            AqButton("Reset save", { confirmReset = true }, Modifier.fillMaxWidth(), description = "Reset saved game")
        }
        Text("Aurora Quest 1.0.0 · fully offline", style = MaterialTheme.typography.labelMedium, color = AqColors.Muted)
    }
    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            containerColor = AqColors.Deep,
            title = { Text("Reset save?", color = AqColors.Ink) },
            text = { Text("This erases your current run and starts a new one.", color = AqColors.Muted) },
            confirmButton = {
                TextButton(onClick = { confirmReset = false; onResetSave() }) { Text("Reset", color = AqColors.Danger) }
            },
            dismissButton = {
                TextButton(onClick = { confirmReset = false }) { Text("Cancel", color = AqColors.Cyan) }
            }
        )
    }
}
