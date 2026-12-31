package com.bily31.auroraquest.engine

import kotlinx.serialization.Serializable

/** Balance constants. All balance numbers of the game live here and are documented. */
object Balance {
    const val GRID = 9
    const val SYSTEM_COUNT = 18
    const val RELIC_COUNT = 5
    const val MAX_HULL = 100
    const val MAX_FUEL = 100
    const val MAX_ENERGY = 80
    const val START_FUEL = 100
    const val START_ENERGY = 80
    const val START_ALLOYS = 10
    const val START_DATA = 5
    const val BASE_JUMP_RANGE = 3.0
    const val BASE_SCAN_RANGE = 2.5
    const val BASE_SCAN_COST = 10
    /** Fuel per unit of distance (rounded up, min 1). */
    const val BASE_FUEL_PER_DISTANCE = 4.0
    const val RELIC_SENSOR_RANGE = 2.0
    const val MAX_LOG = 60
    const val TERRA_X = 4
    const val TERRA_Y = 4
    /** Event chance in percent per danger level (index = danger 0..3). */
    val EVENT_CHANCE_PERCENT = intArrayOf(0, 25, 50, 75)
    /** Base hull damage per danger level when an event hurts the hull. */
    val BASE_DAMAGE_BY_DANGER = intArrayOf(0, 6, 10, 16)
}

@Serializable
enum class SystemType(val label: String) {
    TERRA("Terra"),
    ICE("Ice"),
    DESERT("Desert"),
    GAS("Gas Giant"),
    DERELICT("Derelict"),
    NEBULA("Nebula")
}

@Serializable
data class Resources(
    val fuel: Int = 0,
    val energy: Int = 0,
    val alloys: Int = 0,
    val data: Int = 0
)

@Serializable
data class StarSystem(
    val id: Int,
    val name: String,
    val x: Int,
    val y: Int,
    val type: SystemType,
    val danger: Int,
    val resources: Resources,
    val lore: String,
    val hasRelic: Boolean = false,
    val scanned: Boolean = false,
    val harvested: Boolean = false,
    val visited: Boolean = false,
    val relicCollected: Boolean = false
)

@Serializable
enum class UpgradeCategory(val label: String) {
    PROPULSION("Propulsion"),
    DEFENSE("Defense"),
    SCIENCE("Science")
}

@Serializable
enum class UpgradeId(
    val category: UpgradeCategory,
    val tier: Int,
    val title: String,
    val alloyCost: Int,
    val dataCost: Int,
    val effect: String
) {
    LONG_RANGE_DRIVE(UpgradeCategory.PROPULSION, 1, "Long-Range Drive", 12, 2, "Jump range +1.0"),
    EFFICIENT_INJECTORS(UpgradeCategory.PROPULSION, 2, "Efficient Injectors", 18, 4, "Fuel cost -25%"),
    EXTENDED_TANKS(UpgradeCategory.PROPULSION, 3, "Extended Tanks", 24, 6, "Fuel capacity +40"),
    REINFORCED_HULL(UpgradeCategory.DEFENSE, 1, "Reinforced Hull", 12, 2, "Hull capacity +30"),
    NANO_REPAIR(UpgradeCategory.DEFENSE, 2, "Nano Repair", 18, 4, "Repair 5 hull per jump"),
    DEFLECTOR_GRID(UpgradeCategory.DEFENSE, 3, "Deflector Grid", 24, 6, "Damage taken -40%"),
    WIDE_ARRAY(UpgradeCategory.SCIENCE, 1, "Wide Array", 10, 3, "Scan range +1.5"),
    LOW_POWER_SCANNER(UpgradeCategory.SCIENCE, 2, "Low-Power Scanner", 16, 5, "Scan cost -50%"),
    RELIC_SENSOR(UpgradeCategory.SCIENCE, 3, "Relic Sensor", 22, 8, "Detects relics within 2.0 and harvest +50%")
}

@Serializable
enum class EventId(val title: String) {
    DISTRESS_SIGNAL("Distress Signal"),
    ION_STORM("Ion Storm"),
    SHIP_WRECK("Ship Wreck"),
    ROGUE_AI("Rogue AI"),
    FUEL_CACHE("Fuel Cache"),
    SPATIAL_RIFT("Spatial Rift")
}

@Serializable
data class PendingEvent(val id: EventId, val systemId: Int)

@Serializable
enum class GameStatus { PLAYING, WON, LOST }

@Serializable
enum class LossReason { HULL_DESTROYED, STRANDED }

@Serializable
data class LogEntry(val turn: Int, val text: String)

@Serializable
data class GameState(
    val seed: Long,
    val rngCounter: Long,
    val turn: Int,
    val systems: List<StarSystem>,
    val currentSystemId: Int,
    val hull: Int,
    val fuel: Int,
    val energy: Int,
    val alloys: Int,
    val data: Int,
    val relics: Int,
    val upgrades: Set<UpgradeId>,
    val pendingEvent: PendingEvent? = null,
    val status: GameStatus = GameStatus.PLAYING,
    val lossReason: LossReason? = null,
    val log: List<LogEntry> = emptyList()
)

@Serializable
sealed class GameAction {
    @Serializable data class Jump(val targetId: Int) : GameAction()
    @Serializable data object Scan : GameAction()
    @Serializable data object Harvest : GameAction()
    @Serializable data object CollectRelic : GameAction()
    @Serializable data class BuyUpgrade(val upgrade: UpgradeId) : GameAction()
    @Serializable data class ResolveEvent(val choice: Int) : GameAction()
}
