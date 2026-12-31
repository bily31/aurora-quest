package com.bily31.auroraquest.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class EventsAndUpgradesTest {

    private val seed = 4242L

    private fun base(): GameState {
        val s0 = GameEngine.newGame(seed)
        val spot = s0.find { it.danger == 2 }
        return s0.at(spot.id).copy(fuel = 50, energy = 40, alloys = 20, data = 20, hull = 80)
    }

    private fun withEvent(id: EventId): GameState {
        val s = base()
        return s.copy(pendingEvent = PendingEvent(id, s.currentSystemId))
    }

    private fun damage(s: GameState) = Balance.BASE_DAMAGE_BY_DANGER[GameEngine.currentSystem(s).danger]

    @Test
    fun pendingEventBlocksEveryActionExceptResolve() {
        val s = withEvent(EventId.FUEL_CACHE)
        val target = GameEngine.inJumpRange(s).first()
        assertSame(s, GameEngine.reduce(s, GameAction.Jump(target.id)))
        assertSame(s, GameEngine.reduce(s, GameAction.Scan))
        assertSame(s, GameEngine.reduce(s, GameAction.Harvest))
        assertSame(s, GameEngine.reduce(s, GameAction.CollectRelic))
        assertSame(s, GameEngine.reduce(s, GameAction.BuyUpgrade(UpgradeId.LONG_RANGE_DRIVE)))
        assertSame(s, GameEngine.reduce(s, GameAction.ResolveEvent(2)))
        assertNull(GameEngine.reduce(s, GameAction.ResolveEvent(0)).pendingEvent)
    }

    @Test
    fun catalogHasSixEventsWithTwoChoicesEach() {
        assertEquals(6, EventId.entries.size)
        for (id in EventId.entries) {
            val info = EventCatalog.info(id)
            assertEquals(2, info.choices.size)
            assertEquals(2, info.effects.size)
            assertTrue(info.effects[0] != info.effects[1])
        }
    }

    @Test
    fun distressSignalChoices() {
        val s = withEvent(EventId.DISTRESS_SIGNAL)
        val a = GameEngine.reduce(s, GameAction.ResolveEvent(0))
        assertEquals(s.fuel - 8, a.fuel)
        assertEquals(s.data + 6, a.data)
        assertEquals(s.alloys + 4, a.alloys)
        val b = GameEngine.reduce(s, GameAction.ResolveEvent(1))
        assertEquals(s.energy + 5, b.energy)
        assertEquals(s.fuel, b.fuel)
    }

    @Test
    fun ionStormChoices() {
        val s = withEvent(EventId.ION_STORM)
        val a = GameEngine.reduce(s, GameAction.ResolveEvent(0))
        assertEquals(s.hull - damage(s), a.hull)
        assertEquals(s.energy + 15, a.energy)
        val b = GameEngine.reduce(s, GameAction.ResolveEvent(1))
        assertEquals(s.fuel - 6, b.fuel)
        assertEquals(s.hull, b.hull)
    }

    @Test
    fun shipWreckChoices() {
        val s = withEvent(EventId.SHIP_WRECK)
        val a = GameEngine.reduce(s, GameAction.ResolveEvent(0))
        assertEquals(s.alloys + 8, a.alloys)
        assertTrue(a.hull == s.hull || a.hull == s.hull - damage(s))
        val b = GameEngine.reduce(s, GameAction.ResolveEvent(1))
        assertEquals(s.data + 4, b.data)
        assertEquals(s.hull, b.hull)
    }

    @Test
    fun rogueAiChoices() {
        val s = withEvent(EventId.ROGUE_AI)
        val a = GameEngine.reduce(s, GameAction.ResolveEvent(0))
        val won = a.data == s.data + 8 && a.alloys == s.alloys + 4 && a.hull == s.hull
        val lost = a.hull == s.hull - 2 * damage(s) && a.data == s.data
        assertTrue(won || lost)
        val b = GameEngine.reduce(s, GameAction.ResolveEvent(1))
        assertEquals(s.energy - 10, b.energy)
        assertEquals(s.data + 5, b.data)
    }

    @Test
    fun fuelCacheChoices() {
        val s = withEvent(EventId.FUEL_CACHE)
        val a = GameEngine.reduce(s, GameAction.ResolveEvent(0))
        assertEquals(s.fuel + 20, a.fuel)
        val b = GameEngine.reduce(s, GameAction.ResolveEvent(1))
        assertEquals(s.fuel + 10, b.fuel)
        assertEquals(s.data + 3, b.data)
    }

    @Test
    fun fuelCacheRespectsFuelCapacity() {
        val s = withEvent(EventId.FUEL_CACHE).copy(fuel = 95)
        assertEquals(Balance.MAX_FUEL, GameEngine.reduce(s, GameAction.ResolveEvent(0)).fuel)
    }

    @Test
    fun spatialRiftChoices() {
        val s = withEvent(EventId.SPATIAL_RIFT)
        val a = GameEngine.reduce(s, GameAction.ResolveEvent(0))
        val good = a.fuel == s.fuel + 15 && a.energy == s.energy + 10
        val bad = a.hull == s.hull - damage(s)
        assertTrue(good || bad)
        val b = GameEngine.reduce(s, GameAction.ResolveEvent(1))
        assertEquals(s.energy - 8, b.energy)
        assertEquals(s.hull + 10, b.hull)
    }

    @Test
    fun eventResolutionAdvancesRngDeterministically() {
        val s = withEvent(EventId.SPATIAL_RIFT)
        val a = GameEngine.reduce(s, GameAction.ResolveEvent(0))
        val b = GameEngine.reduce(s, GameAction.ResolveEvent(0))
        assertEquals(a, b)
        assertEquals(s.rngCounter + 1, a.rngCounter)
    }

    @Test
    fun jumpsToDangerousSystemsEventuallyTriggerEvents() {
        var triggered = false
        for (sd in 1L..60L) {
            val s = GameEngine.newGame(sd)
            val d = s.systems.firstOrNull { it.danger == 3 && WorldGenerator.distance(s.terra(), it) <= 3.0 } ?: continue
            val r = GameEngine.reduce(s, GameAction.Jump(d.id))
            if (r.pendingEvent != null) {
                triggered = true
                assertEquals(d.id, r.pendingEvent!!.systemId)
                break
            }
        }
        assertTrue(triggered)
    }

    // ---- Upgrades ----

    private fun buyable(): GameState =
        GameEngine.newGame(seed).copy(alloys = 500, data = 500)

    private fun buy(s: GameState, vararg ups: UpgradeId): GameState =
        ups.fold(s) { acc, u -> GameEngine.reduce(acc, GameAction.BuyUpgrade(u)) }

    @Test
    fun catalogHasNineUpgradesInThreeCategoriesWithTiers() {
        assertEquals(9, UpgradeId.entries.size)
        for (c in UpgradeCategory.entries) {
            assertEquals(listOf(1, 2, 3), UpgradeId.entries.filter { it.category == c }.map { it.tier }.sorted())
        }
    }

    @Test
    fun upgradeRequiresPreviousTierAndResources() {
        val s = buyable()
        assertSame(s, GameEngine.reduce(s, GameAction.BuyUpgrade(UpgradeId.EXTENDED_TANKS)))
        val poor = GameEngine.newGame(seed).copy(alloys = 0, data = 0)
        assertSame(poor, GameEngine.reduce(poor, GameAction.BuyUpgrade(UpgradeId.LONG_RANGE_DRIVE)))
        val r = buy(s, UpgradeId.LONG_RANGE_DRIVE)
        assertEquals(s.alloys - UpgradeId.LONG_RANGE_DRIVE.alloyCost, r.alloys)
        assertEquals(s.data - UpgradeId.LONG_RANGE_DRIVE.dataCost, r.data)
        assertSame(r, GameEngine.reduce(r, GameAction.BuyUpgrade(UpgradeId.LONG_RANGE_DRIVE)))
    }

    @Test
    fun longRangeDriveExtendsJumpRange() {
        val s = buyable()
        val r = buy(s, UpgradeId.LONG_RANGE_DRIVE)
        assertEquals(GameEngine.jumpRange(s) + 1.0, GameEngine.jumpRange(r), 1e-9)
        assertTrue(GameEngine.inJumpRange(r).size > GameEngine.inJumpRange(s).size)
    }

    @Test
    fun efficientInjectorsReduceFuelCost() {
        val s = buyable()
        val r = buy(s, UpgradeId.LONG_RANGE_DRIVE, UpgradeId.EFFICIENT_INJECTORS)
        val t = GameEngine.inJumpRange(s).maxByOrNull { WorldGenerator.distance(s.terra(), it) }!!
        assertTrue(GameEngine.fuelCost(r, r.terra(), t) < GameEngine.fuelCost(s, s.terra(), t))
    }

    @Test
    fun extendedTanksRaiseFuelCapacity() {
        val s = buyable()
        val r = buy(s, UpgradeId.LONG_RANGE_DRIVE, UpgradeId.EFFICIENT_INJECTORS, UpgradeId.EXTENDED_TANKS)
        assertEquals(Balance.MAX_FUEL + 40, GameEngine.maxFuel(r))
        val cache = r.copy(fuel = 100, pendingEvent = PendingEvent(EventId.FUEL_CACHE, r.currentSystemId))
        val after = GameEngine.reduce(cache, GameAction.ResolveEvent(0))
        assertEquals(120, after.fuel)
    }

    @Test
    fun reinforcedHullRaisesHullCap() {
        val r = buy(buyable(), UpgradeId.REINFORCED_HULL)
        assertEquals(Balance.MAX_HULL + 30, GameEngine.maxHull(r))
        val healed = r.copy(pendingEvent = PendingEvent(EventId.SPATIAL_RIFT, r.currentSystemId), hull = 100)
        assertEquals(110, GameEngine.reduce(healed, GameAction.ResolveEvent(1)).hull)
    }

    @Test
    fun nanoRepairHealsOnEveryJump() {
        val s0 = buyable()
        val r = buy(s0, UpgradeId.REINFORCED_HULL, UpgradeId.NANO_REPAIR).copy(hull = 60)
        val target = GameEngine.reachable(r).first()
        val j = GameEngine.reduce(r, GameAction.Jump(target.id))
        assertEquals(65, j.hull)
        assertEquals(5, GameEngine.repairPerJump(r))
        assertEquals(0, GameEngine.repairPerJump(s0))
    }

    @Test
    fun deflectorGridCutsDamage() {
        val s0 = buyable()
        val r = buy(s0, UpgradeId.REINFORCED_HULL, UpgradeId.NANO_REPAIR, UpgradeId.DEFLECTOR_GRID)
        val storm = { st: GameState ->
            val p = st.find { it.danger == 3 }
            st.at(p.id).copy(hull = 100, pendingEvent = PendingEvent(EventId.ION_STORM, p.id))
        }
        val plain = GameEngine.reduce(storm(s0), GameAction.ResolveEvent(0))
        val shielded = GameEngine.reduce(storm(r), GameAction.ResolveEvent(0))
        val lostPlain = 100 - plain.hull
        val lostShielded = 100 - shielded.hull
        assertEquals(16, lostPlain)
        assertEquals(10, lostShielded)
    }

    @Test
    fun wideArrayExtendsScanRange() {
        val s = buyable()
        val r = buy(s, UpgradeId.WIDE_ARRAY)
        assertEquals(Balance.BASE_SCAN_RANGE + 1.5, GameEngine.scanRange(r), 1e-9)
        val before = GameEngine.reduce(s, GameAction.Scan).systems.count { it.scanned }
        val after = GameEngine.reduce(r, GameAction.Scan).systems.count { it.scanned }
        assertTrue(after > before)
    }

    @Test
    fun lowPowerScannerHalvesScanCost() {
        val s = buyable()
        val r = buy(s, UpgradeId.WIDE_ARRAY, UpgradeId.LOW_POWER_SCANNER)
        assertEquals(Balance.BASE_SCAN_COST / 2, GameEngine.scanCost(r))
        val scanned = GameEngine.reduce(r, GameAction.Scan)
        assertEquals(r.energy - Balance.BASE_SCAN_COST / 2, scanned.energy)
    }

    @Test
    fun relicSensorBoostsHarvestAndDetectsRelics() {
        val s = buyable()
        val r = buy(s, UpgradeId.WIDE_ARRAY, UpgradeId.LOW_POWER_SCANNER, UpgradeId.RELIC_SENSOR)
        assertEquals(1.5, GameEngine.harvestMultiplier(r), 1e-9)
        val rich = s.find { it.resources.alloys >= 2 }
        val plainHarvest = GameEngine.reduce(s.at(rich.id), GameAction.Harvest)
        val boosted = GameEngine.reduce(r.at(rich.id), GameAction.Harvest)
        assertTrue(boosted.alloys - r.alloys > plainHarvest.alloys - s.alloys)
        val relicSys = s.find { it.hasRelic }
        val withSensor = s.at(relicSys.id).copy(
            upgrades = setOf(UpgradeId.WIDE_ARRAY, UpgradeId.LOW_POWER_SCANNER)
        )
        assertFalse(withSensor.sys(relicSys.id).scanned)
        val bought = GameEngine.reduce(withSensor, GameAction.BuyUpgrade(UpgradeId.RELIC_SENSOR))
        assertTrue(bought.sys(relicSys.id).scanned)
    }
}
