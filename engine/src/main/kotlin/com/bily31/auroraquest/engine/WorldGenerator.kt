package com.bily31.auroraquest.engine

import kotlin.math.hypot

/**
 * Deterministic world generation. The same seed always produces the same sector.
 * Guarantees: 18 unique systems on a 9x9 grid, Terra at (4,4), 5 relics on non-Terra systems,
 * and every system reachable from Terra via jumps of at most [Balance.BASE_JUMP_RANGE].
 */
object WorldGenerator {

    private val NAMES = listOf(
        "Aldebrix", "Borealis Gate", "Cygnara", "Dravenholm", "Elysar", "Fenrath",
        "Galdoria", "Hyperion Reach", "Ixion", "Jorund", "Kestrel Drift", "Lumaria",
        "Meridian", "Nyxara", "Orpheon", "Pallas Veil", "Quillon", "Rhodan",
        "Solvane", "Tessaly", "Umbriel", "Vantor", "Wyndrel", "Xanthe"
    )

    private val LORE = mapOf(
        SystemType.TERRA to "The cradle of humanity. Beacons here guide every pilot home.",
        SystemType.ICE to "Frozen worlds glitter under a pale sun; ancient ice hides old signals.",
        SystemType.DESERT to "Scorched dunes and mineral veins stretch beneath twin suns.",
        SystemType.GAS to "Colossal storms churn fuel-rich clouds around a silent core.",
        SystemType.DERELICT to "Drifting hulks of a lost fleet, still humming with fading power.",
        SystemType.NEBULA to "A shimmering curtain of aurora gas that bends sensors and starlight."
    )

    fun distance(a: StarSystem, b: StarSystem): Double =
        hypot((a.x - b.x).toDouble(), (a.y - b.y).toDouble())

    fun generate(seed: Long): GameState {
        var attempt = 0L
        while (true) {
            val systems = tryGenerate(seed, attempt)
            if (systems != null) {
                val terra = systems.first { it.type == SystemType.TERRA }
                return GameState(
                    seed = seed,
                    rngCounter = 100_000L,
                    turn = 0,
                    systems = systems.map { if (it.id == terra.id) it.copy(visited = true, scanned = true) else it },
                    currentSystemId = terra.id,
                    hull = Balance.MAX_HULL,
                    fuel = Balance.START_FUEL,
                    energy = Balance.START_ENERGY,
                    alloys = Balance.START_ALLOYS,
                    data = Balance.START_DATA,
                    relics = 0,
                    upgrades = emptySet(),
                    log = listOf(LogEntry(0, "Aurora Quest begins. Collect ${Balance.RELIC_COUNT} relics and return to Terra."))
                )
            }
            attempt++
        }
    }

    private fun tryGenerate(seed: Long, attempt: Long): List<StarSystem>? {
        val stream = SeededStream(seed xor (attempt * 0x9E3779B97F4A7C15uL.toLong()))
        val cells = ArrayList<Pair<Int, Int>>()
        for (x in 0 until Balance.GRID) for (y in 0 until Balance.GRID) {
            if (x == Balance.TERRA_X && y == Balance.TERRA_Y) continue
            cells.add(x to y)
        }
        val picked = stream.shuffled(cells).take(Balance.SYSTEM_COUNT - 1)
        val coords = listOf(Balance.TERRA_X to Balance.TERRA_Y) + picked
        if (!connected(coords)) return null

        val names = stream.shuffled(NAMES).take(Balance.SYSTEM_COUNT - 1)
        val types = listOf(SystemType.ICE, SystemType.DESERT, SystemType.GAS, SystemType.DERELICT, SystemType.NEBULA)
        val relicIds = stream.shuffled((1 until Balance.SYSTEM_COUNT).toList()).take(Balance.RELIC_COUNT).toSet()

        return coords.mapIndexed { index, (x, y) ->
            if (index == 0) {
                StarSystem(
                    id = 0, name = "Terra", x = x, y = y, type = SystemType.TERRA, danger = 0,
                    resources = Resources(0, 0, 0, 0), lore = LORE.getValue(SystemType.TERRA)
                )
            } else {
                // Cycling through types first guarantees every type appears at least 3 times.
                val type = types[(index - 1) % types.size]
                val danger = stream.nextInt(0, 3)
                StarSystem(
                    id = index, name = names[index - 1], x = x, y = y, type = type, danger = danger,
                    resources = Resources(
                        fuel = stream.nextInt(4, 18) + if (type == SystemType.GAS) 10 else 0,
                        energy = stream.nextInt(3, 14) + if (type == SystemType.NEBULA) 8 else 0,
                        alloys = stream.nextInt(2, 10) + if (type == SystemType.DERELICT) 6 else 0,
                        data = stream.nextInt(1, 6) + if (type == SystemType.ICE) 3 else 0
                    ),
                    lore = LORE.getValue(type),
                    hasRelic = index in relicIds
                )
            }
        }
    }

    /** True when every coordinate is reachable from index 0 within the base jump range. */
    private fun connected(coords: List<Pair<Int, Int>>): Boolean {
        val seen = BooleanArray(coords.size)
        val queue = ArrayDeque<Int>()
        seen[0] = true
        queue.add(0)
        while (queue.isNotEmpty()) {
            val cur = queue.removeFirst()
            for (i in coords.indices) {
                if (seen[i]) continue
                val d = hypot((coords[cur].first - coords[i].first).toDouble(), (coords[cur].second - coords[i].second).toDouble())
                if (d <= Balance.BASE_JUMP_RANGE) {
                    seen[i] = true
                    queue.add(i)
                }
            }
        }
        return seen.all { it }
    }

    /** Pure graph check usable from tests: all systems reachable from Terra with [range]. */
    fun isConnected(systems: List<StarSystem>, range: Double = Balance.BASE_JUMP_RANGE): Boolean {
        if (systems.isEmpty()) return false
        val seen = HashSet<Int>()
        val queue = ArrayDeque<StarSystem>()
        val start = systems.first { it.type == SystemType.TERRA }
        seen.add(start.id)
        queue.add(start)
        while (queue.isNotEmpty()) {
            val cur = queue.removeFirst()
            for (s in systems) {
                if (s.id !in seen && distance(cur, s) <= range) {
                    seen.add(s.id)
                    queue.add(s)
                }
            }
        }
        return seen.size == systems.size
    }
}
