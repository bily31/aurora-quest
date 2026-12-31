package com.bily31.auroraquest.engine

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

internal fun GameState.at(id: Int): GameState = copy(currentSystemId = id)

internal fun GameState.sys(id: Int): StarSystem = systems.first { it.id == id }

internal fun GameState.terra(): StarSystem = systems.first { it.type == SystemType.TERRA }

/** First non-Terra system satisfying [pred], searched deterministically by id. */
internal fun GameState.find(pred: (StarSystem) -> Boolean): StarSystem =
    systems.filter { it.type != SystemType.TERRA }.first(pred)

class CoreEngineTest {

    private val seed = 12345L

    @Test
    fun generationProduces18UniqueSystemsOnGrid() {
        val s = GameEngine.newGame(seed)
        assertEquals(18, s.systems.size)
        assertEquals(18, s.systems.map { it.name }.toSet().size)
        assertEquals(18, s.systems.map { it.x to it.y }.toSet().size)
        assertTrue(s.systems.all { it.x in 0..8 && it.y in 0..8 })
        assertTrue(s.systems.all { it.danger in 0..3 })
        val terra = s.terra()
        assertEquals(4, terra.x)
        assertEquals(4, terra.y)
        assertEquals("Terra", terra.name)
        assertEquals(terra.id, s.currentSystemId)
        assertEquals(1, s.systems.count { it.type == SystemType.TERRA })
    }

    @Test
    fun generationPlacesFiveRelicsAwayFromTerra() {
        for (sd in listOf(1L, 2L, 99L, 12345L, 777777L)) {
            val s = GameEngine.newGame(sd)
            assertEquals(5, s.systems.count { it.hasRelic })
            assertFalse(s.terra().hasRelic)
        }
    }

    @Test
    fun generationGraphIsConnectedAtBaseRange() {
        for (sd in 1L..40L) {
            val s = GameEngine.newGame(sd)
            val seen = mutableSetOf(s.terra().id)
            val queue = ArrayDeque(listOf(s.terra()))
            while (queue.isNotEmpty()) {
                val cur = queue.removeFirst()
                for (o in s.systems) {
                    if (o.id !in seen && WorldGenerator.distance(cur, o) <= Balance.BASE_JUMP_RANGE) {
                        seen.add(o.id)
                        queue.add(o)
                    }
                }
            }
            assertEquals("seed $sd", 18, seen.size)
        }
    }

    @Test
    fun newGameStartsWithDocumentedStats() {
        val s = GameEngine.newGame(seed)
        assertEquals(Balance.MAX_HULL, s.hull)
        assertEquals(Balance.START_FUEL, s.fuel)
        assertEquals(Balance.START_ENERGY, s.energy)
        assertEquals(0, s.relics)
        assertEquals(GameStatus.PLAYING, s.status)
        assertTrue(s.upgrades.isEmpty())
    }

    @Test
    fun sameSeedGivesIdenticalWorld() {
        assertEquals(GameEngine.newGame(seed), GameEngine.newGame(seed))
        assertNotEquals(GameEngine.newGame(seed).systems, GameEngine.newGame(seed + 1).systems)
    }

    @Test
    fun sameSeedAndActionsGiveSameState() {
        val start = GameEngine.newGame(seed)
        val actions = scriptedActions(start)
        val a = GameEngine.replay(start, actions)
        val b = GameEngine.replay(GameEngine.newGame(seed), actions)
        assertEquals(a, b)
    }

    private fun scriptedActions(start: GameState): List<GameAction> {
        val out = mutableListOf<GameAction>(GameAction.Scan)
        var s = start
        repeat(12) {
            val next = GameEngine.reachable(s).firstOrNull() ?: return@repeat
            out.add(GameAction.Jump(next.id))
            s = GameEngine.reduce(s, GameAction.Jump(next.id))
            if (s.pendingEvent != null) {
                out.add(GameAction.ResolveEvent(0))
                s = GameEngine.reduce(s, GameAction.ResolveEvent(0))
            }
            out.add(GameAction.Harvest)
            s = GameEngine.reduce(s, GameAction.Harvest)
        }
        return out
    }

    @Test
    fun invalidActionsReturnSameInstance() {
        val s = GameEngine.newGame(seed)
        assertSame(s, GameEngine.reduce(s, GameAction.Jump(9999)))
        assertSame(s, GameEngine.reduce(s, GameAction.Jump(s.currentSystemId)))
        assertSame(s, GameEngine.reduce(s, GameAction.Harvest))
        assertSame(s, GameEngine.reduce(s, GameAction.CollectRelic))
        assertSame(s, GameEngine.reduce(s, GameAction.ResolveEvent(0)))
        assertSame(s, GameEngine.reduce(s, GameAction.BuyUpgrade(UpgradeId.LONG_RANGE_DRIVE)))
        val far = s.systems.first { WorldGenerator.distance(s.terra(), it) > Balance.BASE_JUMP_RANGE }
        assertSame(s, GameEngine.reduce(s, GameAction.Jump(far.id)))
    }

    @Test
    fun jumpWithinRangeSpendsFuelAndAdvancesTurn() {
        val s = GameEngine.newGame(seed)
        val target = GameEngine.reachable(s).first()
        val cost = GameEngine.fuelCost(s, s.terra(), target)
        val r = GameEngine.reduce(s, GameAction.Jump(target.id))
        assertEquals(target.id, r.currentSystemId)
        assertEquals(s.fuel - cost, r.fuel)
        assertEquals(s.turn + 1, r.turn)
        assertTrue(r.sys(target.id).visited)
    }

    @Test
    fun jumpBeyondRangeIsRejected() {
        val s = GameEngine.newGame(seed)
        val far = s.systems.first { WorldGenerator.distance(s.terra(), it) > GameEngine.jumpRange(s) }
        assertSame(s, GameEngine.reduce(s, GameAction.Jump(far.id)))
    }

    @Test
    fun jumpWithoutEnoughFuelIsRejected() {
        val s = GameEngine.newGame(seed)
        val target = GameEngine.inJumpRange(s).first()
        val poor = s.copy(fuel = 0)
        assertSame(poor, GameEngine.reduce(poor, GameAction.Jump(target.id)))
    }

    @Test
    fun scanSpendsEnergyAndRevealsNearbySystems() {
        val s = GameEngine.newGame(seed)
        assertTrue(GameEngine.canScan(s))
        val r = GameEngine.reduce(s, GameAction.Scan)
        assertEquals(s.energy - Balance.BASE_SCAN_COST, r.energy)
        val nearby = s.systems.filter { WorldGenerator.distance(s.terra(), it) <= Balance.BASE_SCAN_RANGE + 1e-9 }
        assertTrue(nearby.isNotEmpty())
        assertTrue(nearby.all { r.sys(it.id).scanned })
        val farOne = s.systems.first { WorldGenerator.distance(s.terra(), it) > Balance.BASE_SCAN_RANGE + 1e-9 }
        assertFalse(r.sys(farOne.id).scanned)
    }

    @Test
    fun scanWithoutEnergyIsRejected() {
        val s = GameEngine.newGame(seed).copy(energy = Balance.BASE_SCAN_COST - 1)
        assertSame(s, GameEngine.reduce(s, GameAction.Scan))
    }

    @Test
    fun harvestOnlyOncePerSystemAndRespectsCaps() {
        val s0 = GameEngine.newGame(seed)
        val target = s0.find { it.resources.alloys > 0 }
        val s = s0.at(target.id).copy(fuel = 95, energy = 78)
        val r = GameEngine.reduce(s, GameAction.Harvest)
        assertTrue(r.sys(target.id).harvested)
        assertEquals(s.alloys + target.resources.alloys, r.alloys)
        assertTrue(r.fuel <= Balance.MAX_FUEL)
        assertTrue(r.energy <= Balance.MAX_ENERGY)
        assertSame(r, GameEngine.reduce(r, GameAction.Harvest))
    }

    @Test
    fun harvestingTerraIsRejected() {
        val s = GameEngine.newGame(seed)
        assertFalse(GameEngine.canHarvest(s))
        assertSame(s, GameEngine.reduce(s, GameAction.Harvest))
    }

    @Test
    fun collectRelicRequiresScannedRelicSystem() {
        val s0 = GameEngine.newGame(seed)
        val relicSys = s0.find { it.hasRelic }
        val unscanned = s0.at(relicSys.id)
        assertSame(unscanned, GameEngine.reduce(unscanned, GameAction.CollectRelic))
        val scanned = unscanned.copy(systems = unscanned.systems.map { if (it.id == relicSys.id) it.copy(scanned = true) else it })
        val r = GameEngine.reduce(scanned, GameAction.CollectRelic)
        assertEquals(1, r.relics)
        assertTrue(r.sys(relicSys.id).relicCollected)
        assertSame(r, GameEngine.reduce(r, GameAction.CollectRelic))
    }

    @Test
    fun relicCountNeverExceedsFive() {
        val s0 = GameEngine.newGame(seed)
        var s = s0
        for (sys in s0.systems.filter { it.hasRelic }) {
            s = s.copy(systems = s.systems.map { if (it.id == sys.id) it.copy(scanned = true) else it }).at(sys.id)
            s = GameEngine.reduce(s, GameAction.CollectRelic)
        }
        assertEquals(5, s.relics)
        assertTrue(s.relics <= Balance.RELIC_COUNT)
    }

    @Test
    fun returningToTerraWithFiveRelicsWins() {
        val s0 = GameEngine.newGame(seed)
        val neighbor = GameEngine.inJumpRange(s0).first()
        val s = s0.at(neighbor.id).copy(relics = 5, fuel = 80)
        val r = GameEngine.reduce(s, GameAction.Jump(s0.terra().id))
        assertEquals(GameStatus.WON, r.status)
    }

    @Test
    fun returningToTerraWithoutAllRelicsResupplies() {
        val s0 = GameEngine.newGame(seed)
        val neighbor = GameEngine.inJumpRange(s0).first()
        val s = s0.at(neighbor.id).copy(relics = 4, fuel = 50, energy = 10, hull = 50)
        val r = GameEngine.reduce(s, GameAction.Jump(s0.terra().id))
        assertEquals(GameStatus.PLAYING, r.status)
        assertEquals(Balance.MAX_FUEL, r.fuel)
        assertEquals(Balance.MAX_ENERGY, r.energy)
        assertTrue(r.hull > 50)
    }

    @Test
    fun hullDestroyedLosesTheGame() {
        val s0 = GameEngine.newGame(seed)
        val dangerous = s0.find { it.danger >= 1 }
        val s = s0.at(dangerous.id).copy(
            hull = 1,
            pendingEvent = PendingEvent(EventId.ION_STORM, dangerous.id)
        )
        val r = GameEngine.reduce(s, GameAction.ResolveEvent(0))
        assertEquals(GameStatus.LOST, r.status)
        assertEquals(LossReason.HULL_DESTROYED, r.lossReason)
        assertEquals(0, r.hull)
    }

    @Test
    fun strandedWithoutFuelLosesTheGame() {
        val s0 = GameEngine.newGame(seed)
        val spot = s0.find { true }
        val prepared = s0.at(spot.id).copy(
            fuel = 0, alloys = 99, data = 99,
            systems = s0.systems.map { if (it.id == spot.id) it.copy(harvested = true) else it }
        )
        val r = GameEngine.reduce(prepared, GameAction.BuyUpgrade(UpgradeId.REINFORCED_HULL))
        assertEquals(GameStatus.LOST, r.status)
        assertEquals(LossReason.STRANDED, r.lossReason)
    }

    @Test
    fun finishedGameRejectsEveryAction() {
        val s = GameEngine.newGame(seed).copy(status = GameStatus.LOST)
        val t = GameEngine.inJumpRange(s).first()
        assertSame(s, GameEngine.reduce(s, GameAction.Jump(t.id)))
        assertSame(s, GameEngine.reduce(s, GameAction.Scan))
    }

    @Test
    fun saveRestoreRoundTripPreservesStateAndRngStream() {
        val json = Json { encodeDefaults = true }
        val start = GameEngine.newGame(seed)
        val mid = GameEngine.replay(start, scriptedActions(start))
        val restored = json.decodeFromString<GameState>(json.encodeToString(mid))
        assertEquals(mid, restored)
        assertNotNull(restored.log)
        val next = GameEngine.reachable(mid).firstOrNull()
        if (next != null) {
            assertEquals(
                GameEngine.reduce(mid, GameAction.Jump(next.id)),
                GameEngine.reduce(restored, GameAction.Jump(next.id))
            )
        }
    }
}
