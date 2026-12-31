package com.bily31.auroraquest.engine

import kotlin.math.ceil
import kotlin.math.roundToInt

/** Human-readable description of an event and its two choices (shown by the UI, verified by tests). */
data class EventInfo(
    val title: String,
    val description: String,
    val choices: List<String>,
    val effects: List<String>
)

/**
 * Event catalog. Effects (D = base hull damage of the system's danger level, reduced 40% by Deflector Grid):
 *
 * - DISTRESS_SIGNAL: 0 Rescue: fuel -8, data +6, alloys +4. 1 Ignore: energy +5.
 * - ION_STORM: 0 Ride it out: hull -D, energy +15. 1 Detour: fuel -6.
 * - SHIP_WRECK: 0 Salvage: alloys +8, 50% chance hull -D. 1 Scan only: data +4.
 * - ROGUE_AI: 0 Fight: 50% (data +8, alloys +4) else hull -2D. 1 Hack: energy -10, data +5.
 * - FUEL_CACHE: 0 Take all: fuel +20. 1 Take some and analyse: fuel +10, data +3.
 * - SPATIAL_RIFT: 0 Enter: 50% (fuel +15, energy +10) else hull -D. 1 Stabilize: energy -8, hull +10.
 */
object EventCatalog {
    fun info(id: EventId): EventInfo = when (id) {
        EventId.DISTRESS_SIGNAL -> EventInfo(
            "Distress Signal", "A faint call for help echoes from a crippled freighter.",
            listOf("Rescue the crew", "Ignore the call"),
            listOf("Fuel -8, Data +6, Alloys +4", "Energy +5")
        )
        EventId.ION_STORM -> EventInfo(
            "Ion Storm", "A wall of charged plasma rolls toward the ship.",
            listOf("Ride it out", "Take a detour"),
            listOf("Hull damage, Energy +15", "Fuel -6")
        )
        EventId.SHIP_WRECK -> EventInfo(
            "Ship Wreck", "The broken hull of an ancient vessel tumbles in silence.",
            listOf("Salvage the wreck", "Scan from a distance"),
            listOf("Alloys +8, 50% chance of hull damage", "Data +4")
        )
        EventId.ROGUE_AI -> EventInfo(
            "Rogue AI", "An abandoned defense network wakes up and locks onto you.",
            listOf("Fight it", "Hack it"),
            listOf("50%: Data +8, Alloys +4, otherwise heavy hull damage", "Energy -10, Data +5")
        )
        EventId.FUEL_CACHE -> EventInfo(
            "Fuel Cache", "A hidden depot of sealed fuel cells floats nearby.",
            listOf("Take everything", "Take some and analyse"),
            listOf("Fuel +20", "Fuel +10, Data +3")
        )
        EventId.SPATIAL_RIFT -> EventInfo(
            "Spatial Rift", "Space tears open, glowing with impossible colours.",
            listOf("Enter the rift", "Stabilize the edges"),
            listOf("50%: Fuel +15, Energy +10, otherwise hull damage", "Energy -8, Hull +10")
        )
    }
}

/**
 * Pure game engine. [reduce] never mutates its input; an invalid action returns the very same state instance.
 * Randomness comes only from [DeterministicRng] using (state.seed, state.rngCounter), and the counter is
 * advanced inside the returned state, so save/restore preserves the random stream.
 *
 * Balance notes:
 * - Jump fuel cost = ceil(distance * 4.0 * (0.75 with Efficient Injectors)), at least 1.
 * - Arriving at Terra resupplies fuel and energy to full and repairs 25 hull.
 * - Stranded: no reachable system is affordable and no fuel can be harvested at the current system.
 */
object GameEngine {

    private const val TERRA_REPAIR = 25
    private const val NANO_REPAIR_AMOUNT = 5

    fun newGame(seed: Long): GameState = WorldGenerator.generate(seed)

    // ---- Derived stats (every upgrade changes one of these) ----

    fun has(state: GameState, upgrade: UpgradeId): Boolean = upgrade in state.upgrades

    fun maxHull(state: GameState): Int =
        Balance.MAX_HULL + if (has(state, UpgradeId.REINFORCED_HULL)) 30 else 0

    fun maxFuel(state: GameState): Int =
        Balance.MAX_FUEL + if (has(state, UpgradeId.EXTENDED_TANKS)) 40 else 0

    fun maxEnergy(@Suppress("UNUSED_PARAMETER") state: GameState): Int = Balance.MAX_ENERGY

    fun jumpRange(state: GameState): Double =
        Balance.BASE_JUMP_RANGE + if (has(state, UpgradeId.LONG_RANGE_DRIVE)) 1.0 else 0.0

    fun scanRange(state: GameState): Double =
        Balance.BASE_SCAN_RANGE + if (has(state, UpgradeId.WIDE_ARRAY)) 1.5 else 0.0

    fun scanCost(state: GameState): Int =
        if (has(state, UpgradeId.LOW_POWER_SCANNER)) Balance.BASE_SCAN_COST / 2 else Balance.BASE_SCAN_COST

    fun damageMultiplier(state: GameState): Double =
        if (has(state, UpgradeId.DEFLECTOR_GRID)) 0.6 else 1.0

    fun harvestMultiplier(state: GameState): Double =
        if (has(state, UpgradeId.RELIC_SENSOR)) 1.5 else 1.0

    fun repairPerJump(state: GameState): Int =
        if (has(state, UpgradeId.NANO_REPAIR)) NANO_REPAIR_AMOUNT else 0

    fun currentSystem(state: GameState): StarSystem =
        state.systems.first { it.id == state.currentSystemId }

    fun fuelCost(state: GameState, from: StarSystem, to: StarSystem): Int {
        val factor = if (has(state, UpgradeId.EFFICIENT_INJECTORS)) 0.75 else 1.0
        val raw = WorldGenerator.distance(from, to) * Balance.BASE_FUEL_PER_DISTANCE * factor
        return ceil(raw - 1e-9).toInt().coerceAtLeast(1)
    }

    /** Systems within jump range of the current one (excluding itself). */
    fun inJumpRange(state: GameState): List<StarSystem> {
        val cur = currentSystem(state)
        return state.systems.filter { it.id != cur.id && WorldGenerator.distance(cur, it) <= jumpRange(state) + 1e-9 }
    }

    /** Systems that can be jumped to right now (in range and affordable). */
    fun reachable(state: GameState): List<StarSystem> {
        val cur = currentSystem(state)
        return inJumpRange(state).filter { fuelCost(state, cur, it) <= state.fuel }
    }

    /** Fuel obtainable by harvesting the current system right now (0 when not possible). */
    fun harvestableFuel(state: GameState): Int {
        val cur = currentSystem(state)
        if (cur.harvested || cur.type == SystemType.TERRA) return 0
        return scaled(cur.resources.fuel, state)
    }

    fun canHarvest(state: GameState): Boolean {
        val cur = currentSystem(state)
        return state.status == GameStatus.PLAYING && state.pendingEvent == null &&
            !cur.harvested && cur.type != SystemType.TERRA
    }

    fun canCollectRelic(state: GameState): Boolean {
        val cur = currentSystem(state)
        return state.status == GameStatus.PLAYING && state.pendingEvent == null &&
            cur.hasRelic && cur.scanned && !cur.relicCollected
    }

    fun canScan(state: GameState): Boolean {
        if (state.status != GameStatus.PLAYING || state.pendingEvent != null) return false
        if (state.energy < scanCost(state)) return false
        return scanTargets(state).isNotEmpty()
    }

    private fun scanTargets(state: GameState): List<StarSystem> {
        val cur = currentSystem(state)
        val range = scanRange(state)
        return state.systems.filter { !it.scanned && WorldGenerator.distance(cur, it) <= range + 1e-9 }
    }

    /** Why an upgrade cannot be bought now, or null when it can. */
    fun upgradeBlocker(state: GameState, upgrade: UpgradeId): String? {
        if (upgrade in state.upgrades) return "Already installed"
        if (upgrade.tier > 1) {
            val prerequisite = UpgradeId.entries.first { it.category == upgrade.category && it.tier == upgrade.tier - 1 }
            if (prerequisite !in state.upgrades) return "Requires ${prerequisite.title}"
        }
        if (state.alloys < upgrade.alloyCost || state.data < upgrade.dataCost) return "Not enough resources"
        return null
    }

    // ---- Reducer ----

    fun reduce(state: GameState, action: GameAction): GameState {
        if (state.status != GameStatus.PLAYING) return state
        val pending = state.pendingEvent
        if (pending != null) {
            return if (action is GameAction.ResolveEvent) resolveEvent(state, pending, action.choice) else state
        }
        return when (action) {
            is GameAction.Jump -> jump(state, action.targetId)
            GameAction.Scan -> scan(state)
            GameAction.Harvest -> harvest(state)
            GameAction.CollectRelic -> collectRelic(state)
            is GameAction.BuyUpgrade -> buyUpgrade(state, action.upgrade)
            is GameAction.ResolveEvent -> state
        }
    }

    /** Applies a whole action sequence in order. */
    fun replay(initial: GameState, actions: List<GameAction>): GameState =
        actions.fold(initial) { s, a -> reduce(s, a) }

    // ---- Actions ----

    private fun jump(state: GameState, targetId: Int): GameState {
        val target = state.systems.firstOrNull { it.id == targetId } ?: return state
        val cur = currentSystem(state)
        if (target.id == cur.id) return state
        if (WorldGenerator.distance(cur, target) > jumpRange(state) + 1e-9) return state
        val cost = fuelCost(state, cur, target)
        if (state.fuel < cost) return state

        var s = state.copy(
            fuel = state.fuel - cost,
            turn = state.turn + 1,
            currentSystemId = target.id
        ).updateSystem(target.id) { it.copy(visited = true) }
        s = s.copy(hull = (s.hull + repairPerJump(s)).coerceAtMost(maxHull(s)))
        s = s.withLog("Jumped to ${target.name} (fuel -$cost).")
        s = applyRelicSensor(s)

        if (target.type == SystemType.TERRA) {
            if (s.relics >= Balance.RELIC_COUNT) {
                s = s.copy(status = GameStatus.WON).withLog("All relics delivered to Terra. Victory!")
                return s
            }
            s = s.copy(
                fuel = maxFuel(s),
                energy = maxEnergy(s),
                hull = (s.hull + TERRA_REPAIR).coerceAtMost(maxHull(s))
            ).withLog("Terra resupply: fuel and energy restored, hull repaired.")
        } else {
            val chance = Balance.EVENT_CHANCE_PERCENT[target.danger]
            if (chance > 0) {
                val (s1, r) = roll(s, 100)
                s = s1
                if (r < chance) {
                    val (s2, e) = roll(s, EventId.entries.size)
                    val id = EventId.entries[e]
                    s = s2.copy(pendingEvent = PendingEvent(id, target.id)).withLog("Event: ${id.title}.")
                }
            }
        }
        return checkEnd(s)
    }

    private fun scan(state: GameState): GameState {
        if (!canScan(state)) return state
        val targets = scanTargets(state).map { it.id }.toSet()
        val cost = scanCost(state)
        val s = state.copy(
            energy = state.energy - cost,
            systems = state.systems.map { if (it.id in targets) it.copy(scanned = true) else it }
        )
        return checkEnd(s.withLog("Scan complete: ${targets.size} system(s) revealed (energy -$cost)."))
    }

    private fun harvest(state: GameState): GameState {
        if (!canHarvest(state)) return state
        val cur = currentSystem(state)
        val r = cur.resources
        var s = state.updateSystem(cur.id) { it.copy(harvested = true) }
        s = s.gain(
            fuel = scaled(r.fuel, state), energy = scaled(r.energy, state),
            alloys = scaled(r.alloys, state), data = scaled(r.data, state)
        )
        return checkEnd(s.withLog("Harvested ${cur.name}."))
    }

    private fun collectRelic(state: GameState): GameState {
        if (!canCollectRelic(state)) return state
        val cur = currentSystem(state)
        val s = state.updateSystem(cur.id) { it.copy(relicCollected = true) }
            .copy(relics = (state.relics + 1).coerceAtMost(Balance.RELIC_COUNT))
        return checkEnd(s.withLog("Relic recovered at ${cur.name} (${s.relics}/${Balance.RELIC_COUNT})."))
    }

    private fun buyUpgrade(state: GameState, upgrade: UpgradeId): GameState {
        if (upgradeBlocker(state, upgrade) != null) return state
        var s = state.copy(
            alloys = state.alloys - upgrade.alloyCost,
            data = state.data - upgrade.dataCost,
            upgrades = state.upgrades + upgrade
        )
        s = applyRelicSensor(s)
        return checkEnd(s.withLog("Installed ${upgrade.title}: ${upgrade.effect}."))
    }

    // ---- Events ----

    private fun resolveEvent(state: GameState, pending: PendingEvent, choice: Int): GameState {
        if (choice !in 0..1) return state
        val base = Balance.BASE_DAMAGE_BY_DANGER[currentSystem(state).danger].coerceAtLeast(1)
        var s = state.copy(pendingEvent = null)
        when (pending.id) {
            EventId.DISTRESS_SIGNAL ->
                s = if (choice == 0) s.gain(fuel = -8, data = 6, alloys = 4) else s.gain(energy = 5)
            EventId.ION_STORM ->
                s = if (choice == 0) s.damage(base).gain(energy = 15) else s.gain(fuel = -6)
            EventId.SHIP_WRECK ->
                if (choice == 0) {
                    s = s.gain(alloys = 8)
                    val (s1, r) = roll(s, 2)
                    s = if (r == 0) s1.damage(base) else s1
                } else {
                    s = s.gain(data = 4)
                }
            EventId.ROGUE_AI ->
                if (choice == 0) {
                    val (s1, r) = roll(s, 2)
                    s = if (r == 0) s1.gain(data = 8, alloys = 4) else s1.damage(base * 2)
                } else {
                    s = s.gain(energy = -10, data = 5)
                }
            EventId.FUEL_CACHE ->
                s = if (choice == 0) s.gain(fuel = 20) else s.gain(fuel = 10, data = 3)
            EventId.SPATIAL_RIFT ->
                if (choice == 0) {
                    val (s1, r) = roll(s, 2)
                    s = if (r == 0) s1.gain(fuel = 15, energy = 10) else s1.damage(base)
                } else {
                    s = s.gain(energy = -8).heal(10)
                }
        }
        val label = EventCatalog.info(pending.id).choices[choice]
        return checkEnd(s.withLog("${pending.id.title}: $label."))
    }

    // ---- Helpers ----

    private fun scaled(value: Int, state: GameState): Int = (value * harvestMultiplier(state)).toInt()

    private fun roll(state: GameState, bound: Int): Pair<GameState, Int> {
        val v = DeterministicRng.nextInt(state.seed, state.rngCounter, bound)
        return state.copy(rngCounter = state.rngCounter + 1) to v
    }

    /** Relic Sensor: relic systems within 2.0 of the ship are automatically scanned. */
    private fun applyRelicSensor(state: GameState): GameState {
        if (!has(state, UpgradeId.RELIC_SENSOR)) return state
        val cur = currentSystem(state)
        val detected = state.systems.filter {
            it.hasRelic && !it.scanned && WorldGenerator.distance(cur, it) <= Balance.RELIC_SENSOR_RANGE + 1e-9
        }.map { it.id }.toSet()
        if (detected.isEmpty()) return state
        return state.copy(systems = state.systems.map { if (it.id in detected) it.copy(scanned = true) else it })
            .withLog("Relic Sensor detected ${detected.size} relic signal(s).")
    }

    private fun checkEnd(state: GameState): GameState {
        if (state.status != GameStatus.PLAYING) return state
        if (state.hull <= 0) {
            return state.copy(hull = 0, status = GameStatus.LOST, lossReason = LossReason.HULL_DESTROYED, pendingEvent = null)
                .withLog("The hull is destroyed. Mission lost.")
        }
        if (state.pendingEvent == null && reachable(state).isEmpty() && harvestableFuel(state) <= 0) {
            return state.copy(status = GameStatus.LOST, lossReason = LossReason.STRANDED)
                .withLog("Out of fuel and stranded. Mission lost.")
        }
        return state
    }

    private fun GameState.withLog(text: String): GameState =
        copy(log = (log + LogEntry(turn, text)).takeLast(Balance.MAX_LOG))

    private fun GameState.updateSystem(id: Int, f: (StarSystem) -> StarSystem): GameState =
        copy(systems = systems.map { if (it.id == id) f(it) else it })

    /** Adds (or subtracts) resources, clamped to [0, capacity]; alloys and data only to >= 0. */
    private fun GameState.gain(fuel: Int = 0, energy: Int = 0, alloys: Int = 0, data: Int = 0): GameState =
        copy(
            fuel = (this.fuel + fuel).coerceIn(0, maxFuel(this)),
            energy = (this.energy + energy).coerceIn(0, maxEnergy(this)),
            alloys = (this.alloys + alloys).coerceAtLeast(0),
            data = (this.data + data).coerceAtLeast(0)
        )

    private fun GameState.damage(base: Int): GameState {
        val amount = (base * damageMultiplier(this)).roundToInt().coerceAtLeast(1)
        return copy(hull = (hull - amount).coerceAtLeast(0))
    }

    private fun GameState.heal(amount: Int): GameState =
        copy(hull = (hull + amount).coerceAtMost(maxHull(this)))
}
