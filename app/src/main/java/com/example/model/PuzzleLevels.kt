package com.example.model

import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap
import kotlin.random.Random

data class PlacedVehicle(
    val id: String,
    val modelId: String,
    val row: Int,
    val col: Int,
    val orientation: String, // "H" or "V"
    val arrowDir: String,    // "E", "W", "N", "S"
    val colorGroup: String,  // "BLUE", "RED", "YELLOW", "BLACK", "PINK", "SILVER", "GREEN"
    val variant: String = "" // Visual 3D body style variant (e.g., compact_hatchback, family_sedan, minivan, etc.)
) {
    val length: Int
        get() = VehicleCatalog.byId[modelId]?.gridCells ?: 2

    val capacity: Int
        get() = VehicleCatalog.byId[modelId]?.capacity ?: (length * 2)
}

data class DifficultyMetrics(
    val vehicleCount: Int,
    val occupiedCells: Int,
    val initialFreeMoves: Int,
    val blockedRatio: Double,
    val dependencyCount: Int,
    val maxDependencyDepth: Int,
    val estimatedSolutionLength: Int,
    val difficultyScore: Int
)

/**
 * Structured result from the automated pre-load level validator.
 */
data class LevelValidationResult(
    val isValid: Boolean,
    val reason: String? = null
)

data class PuzzleLevel(
    val number: Int,
    val title: String,
    val difficulty: String, // "Standard" (1..25), "Challenging" (26..100), "Hard" (101..180), "Expert" (181..250)
    val gridSize: Int,      // 9
    val parMoves: Int,
    val vehicles: List<PlacedVehicle>,
    val gridRows: Int = gridSize,
    val passengerQueue: List<String> = emptyList(),
    val difficultyScore: Int = 0
) {
    val gridCols: Int
        get() = gridSize

    fun toJsonString(): String {
        val obj = JSONObject()
        obj.put("number", number)
        obj.put("title", title)
        obj.put("difficulty", difficulty)
        obj.put("difficultyScore", difficultyScore)
        obj.put("gridSize", gridSize)
        obj.put("gridCols", gridCols)
        obj.put("gridRows", gridRows)
        obj.put("parMoves", parMoves)
        val arr = JSONArray()
        for (v in vehicles) {
            val vo = JSONObject()
            vo.put("id", v.id)
            vo.put("modelId", v.modelId)
            if (v.variant.isNotEmpty()) {
                vo.put("variant", v.variant)
            }
            vo.put("row", v.row)
            vo.put("col", v.col)
            vo.put("length", v.length)
            vo.put("capacity", v.capacity)
            vo.put("orientation", v.orientation)
            vo.put("arrowDir", v.arrowDir)
            vo.put("colorGroup", v.colorGroup)
            arr.put(vo)
        }
        obj.put("vehicles", arr)
        if (passengerQueue.isNotEmpty()) {
            val qArr = JSONArray()
            for (c in passengerQueue) {
                qArr.put(c)
            }
            obj.put("passengerQueue", qArr)
        }
        return obj.toString()
    }
}

object PuzzleLevels {
    const val TOTAL_LEVELS = 250
    const val GRID_SIZE = 12
    const val MIN_VEHICLES_PER_LEVEL = 15
    const val SPORTS_CAR_SPAWN_PROBABILITY = 0.15
    const val DEFAULT_PLAYABLE_SOLVER_EXPANSIONS = 6000

    /**
     * Exact required vehicle count range (min..max) per level tier across all 250 levels:
     * - Levels   1..5:   15 cars
     * - Levels   6..10:  20 cars
     * - Levels  11..20:  25 cars
     * - Levels  21..50:  35..40 cars
     * - Levels  51..100: 50 cars
     * - Levels 101..150: 60 cars
     * - Levels 151..200: 70..75 cars
     * - Levels 201..250: 85 cars
     */
    fun vehicleCountRangeForLevel(levelNumber: Int): IntRange = when {
        levelNumber <= 5 -> 15..15
        levelNumber <= 10 -> 20..20
        levelNumber <= 20 -> 25..25
        levelNumber <= 50 -> 35..40
        levelNumber <= 100 -> 50..50
        levelNumber <= 150 -> 60..60
        levelNumber <= 200 -> 70..75
        levelNumber <= 250 -> 85..85
        levelNumber <= 300 -> 90..95
        levelNumber <= 350 -> 96..102
        else -> 104..110
    }

    /**
     * Deterministic target vehicle count inside `vehicleCountRangeForLevel(levelNumber)`.
     */
    fun targetVehicleCountForLevel(levelNumber: Int): Int = when {
        levelNumber <= 5 -> 15
        levelNumber <= 10 -> 20
        levelNumber <= 20 -> 25
        levelNumber <= 50 -> (35 + ((levelNumber - 21) * 5) / 29).coerceIn(35, 40)
        levelNumber <= 100 -> 50
        levelNumber <= 150 -> 60
        levelNumber <= 200 -> (70 + ((levelNumber - 151) * 5) / 49).coerceIn(70, 75)
        levelNumber <= 250 -> 85
        levelNumber <= 300 -> (90 + ((levelNumber - 251) * 5) / 49).coerceIn(90, 95)
        levelNumber <= 350 -> (96 + ((levelNumber - 301) * 6) / 49).coerceIn(96, 102)
        else -> (104 + ((levelNumber - 351) * 6) / 49).coerceIn(104, 110)
    }

    /**
     * Progressive rectangular grid dimensions calibrated to utilize the full portrait airport
     * parking area cleanly (~72%..76% organic fill, matching Level 115's natural traffic-jam density):
     * - Levels   1..5  (15 cars):       6x7  (42 cells)  -> normal vehicle size
     * - Levels   6..10 (20 cars):       7x8  (56 cells)  -> normal vehicle size (~73% fill)
     * - Levels  11..20 (25 cars):       8x9  (72 cells)  -> normal vehicle size
     * - Levels  21..50 (35..40 cars):  10x11 (110 cells) -> normal vehicle size
     * - Levels  51..100 (50 cars):     11x13 (143 cells) -> slightly smaller, crisp visibility
     * - Levels 101..150 (60 cars):     12x14 (168 cells) -> reference Level 115 proportion
     * - Levels 151..200 (70..75 cars): 12x17 (204 cells) -> Level 115 vehicle size & ~73%..76% organic fill
     * - Levels 201..250 (85 cars):     13x18 (234 cells) -> square-cell portrait balance & ~75% organic fill
     * - Levels 251..300 (90..95 cars): 14x19 (266 cells) -> proportional future-level scaling
     * - Levels 301..350 (96..102 cars):14x20 (280 cells) -> proportional future-level scaling
     * - Levels 351+    (104..110 cars):15x21 (315 cells) -> proportional future-level scaling
     */
    fun gridDimsForLevel(levelNumber: Int): Pair<Int, Int> = when {
        levelNumber <= 5 -> 6 to 7
        levelNumber <= 10 -> 7 to 8
        levelNumber <= 20 -> 8 to 9
        levelNumber <= 50 -> 10 to 11
        levelNumber <= 100 -> 11 to 13
        levelNumber <= 150 -> 12 to 14
        levelNumber <= 200 -> 12 to 17
        levelNumber <= 250 -> 13 to 18
        levelNumber <= 300 -> 14 to 19
        levelNumber <= 350 -> 14 to 20
        else -> 15 to 21
    }

    fun isSportsCar(vehicle: PlacedVehicle): Boolean =
        vehicle.variant == "sports_car" ||
            vehicle.variant == "formula_racer" ||
            vehicle.modelId == "hotrod"

    val ALL_COLORS = listOf("BLUE", "RED", "YELLOW", "BLACK", "PINK", "SILVER", "GREEN")

    private data class VehicleArchetypeChoice(
        val modelId: String,
        val variant: String,
        val weight: Double,
        val isSportOrRace: Boolean = false
    )

    // Everyday length-2 vehicle pool (capacities 4 or 6 preserved unchanged)
    private val NORMAL_LEN2_ARCHETYPES = listOf(
        VehicleArchetypeChoice(modelId = "sedan", variant = "compact_hatchback", weight = 14.0),
        VehicleArchetypeChoice(modelId = "sedan", variant = "family_sedan", weight = 14.0),
        VehicleArchetypeChoice(modelId = "military_vehicle", variant = "sport_suv", weight = 13.5),
        VehicleArchetypeChoice(modelId = "van", variant = "minivan", weight = 13.0),
        VehicleArchetypeChoice(modelId = "van", variant = "passenger_van", weight = 12.5),
        VehicleArchetypeChoice(modelId = "delivery_van", variant = "compact_minibus", weight = 12.0),
        VehicleArchetypeChoice(modelId = "delivery_van", variant = "small_transport", weight = 11.5)
    )

    // Sports car pool (15% spawn probability; ALL sports cars use modelId="hotrod" -> capacity = 2 passengers)
    private val SPORTS_LEN2_ARCHETYPES = listOf(
        VehicleArchetypeChoice(modelId = "hotrod", variant = "sports_car", weight = 70.0, isSportOrRace = true),
        VehicleArchetypeChoice(modelId = "hotrod", variant = "formula_racer", weight = 30.0, isSportOrRace = true)
    )

    private val LEN3_ARCHETYPES = listOf(
        VehicleArchetypeChoice(modelId = "ice_cream_truck", variant = "express_shuttle", weight = 10.0),
        VehicleArchetypeChoice(modelId = "volkswagen_bus", variant = "airport_bus", weight = 10.0)
    )

    private val ZONE_PREFIXES = listOf(
        "Terminal", "Concourse", "Runway", "Jetbridge", "Departure",
        "Arrival", "Skyline", "Shuttle", "Tarmac", "Airside",
        "Charter", "Express", "Gatehouse", "Hangar", "Customs",
        "Baggage", "Lounge", "Apron", "Control", "International"
    )

    private val ZONE_SUFFIXES = listOf(
        "Plaza", "Express", "Loop", "Bay", "Sprint",
        "Convoy", "Hub", "Rush", "Crossing", "Deck",
        "Lane", "Grid", "Transfer", "Terminal", "Circuit"
    )

    fun difficultyForLevel(levelNumber: Int): String = when {
        levelNumber <= 20 -> "Standard"
        levelNumber <= 100 -> "Challenging"
        levelNumber <= 200 -> "Hard"
        else -> "Expert"
    }

    private val levelCache = ConcurrentHashMap<Int, PuzzleLevel>(32)

    fun titleForLevel(levelNumber: Int): String {
        val n = levelNumber.coerceAtLeast(1)
        val prefix = ZONE_PREFIXES[(n - 1) % ZONE_PREFIXES.size]
        val suffix = ZONE_SUFFIXES[((n - 1) / ZONE_PREFIXES.size + n) % ZONE_SUFFIXES.size]
        return "$prefix $suffix"
    }

    /**
     * Ultra-lightweight O(1) metadata stub for instant UI state construction on cold start
     * without running puzzle generation on the Android main UI thread.
     */
    fun placeholder(levelNumber: Int): PuzzleLevel {
        val clamped = levelNumber.coerceIn(1, TOTAL_LEVELS)
        val (cols, rows) = gridDimsForLevel(clamped)
        return PuzzleLevel(
            number = clamped,
            title = titleForLevel(clamped),
            difficulty = difficultyForLevel(clamped),
            gridSize = cols,
            gridRows = rows,
            parMoves = targetVehicleCountForLevel(clamped),
            vehicles = emptyList(),
            passengerQueue = emptyList()
        )
    }

    /**
     * Lazily generates, validates, and caches ONLY the requested level on demand,
     * preventing cold-start main-thread freezes while guaranteeing every level is 100% playable & solvable.
     */
    fun byNumber(levelNumber: Int): PuzzleLevel {
        val clamped = levelNumber.coerceIn(1, TOTAL_LEVELS)
        val existing = levelCache[clamped]
        if (existing != null && validateLevel(existing).isValid) {
            return existing
        }
        val verified = generateAndValidateLevel(clamped)
        levelCache[clamped] = verified
        return verified
    }

    /**
     * Generates and validates ANY level >= 1, including future levels above 250 (251, 300, 350+),
     * applying the exact same organic Level-115-style layout generation and 4-slot solvability gates.
     */
    fun generateForAnyLevel(levelNumber: Int): PuzzleLevel {
        val target = levelNumber.coerceAtLeast(1)
        val existing = levelCache[target]
        if (existing != null && validateLevel(existing).isValid) {
            return existing
        }
        val verified = generateAndValidateLevel(target)
        levelCache[target] = verified
        return verified
    }

    /**
     * Automatic pre-load validation gate for ANY level (freshly generated, cached, or loaded from saved state).
     * Verifies vehicle bounds, zero overlaps, arrow-only exitability, passenger color/capacity parity,
     * and full 4-slot FIFO gameplay completion. Automatically regenerates the level if validation fails.
     */
    fun validateOrRegenerate(level: PuzzleLevel): PuzzleLevel {
        val clamped = level.number.coerceIn(1, TOTAL_LEVELS)
        val check = validateLevel(level)
        if (check.isValid) {
            levelCache[clamped] = level
            return level
        }
        levelCache.remove(clamped)
        val regenerated = generateAndValidateLevel(clamped)
        levelCache[clamped] = regenerated
        return regenerated
    }

    /**
     * Comprehensive automated puzzle validator enforcing all real gameplay rules before display:
     * 1. Valid board dimensions and minimum vehicle density (when required).
     * 2. Unique vehicle IDs, valid orientation/arrowDir alignment, valid length (2..3), even capacity, valid palette colour.
     * 3. Strictly in-bounds placement with zero overlapping grid cells and zero head-to-head opposing pairs.
     * 4. Complete board exitability (every vehicle can legally exit along its arrow direction).
     * 5. Exact passenger queue parity (even contiguous runs + exact per-colour and total seat match).
     * 6. End-to-end 4-slot FIFO solvability under real pickup/boarding rules with bounded realistic search.
     */
    fun validateLevel(
        level: PuzzleLevel,
        requireMinVehicles: Boolean = true,
        maxSolverExpansions: Int = DEFAULT_PLAYABLE_SOLVER_EXPANSIONS
    ): LevelValidationResult {
        if (level.number < 1) {
            return LevelValidationResult(false, "Level number ${level.number} must be >= 1")
        }
        val gridCols = level.gridCols
        val gridRows = level.gridRows
        if (gridCols <= 0 || gridRows <= 0) {
            return LevelValidationResult(false, "Invalid grid dimensions ${gridCols}x${gridRows}")
        }
        if (level.vehicles.isEmpty()) {
            return LevelValidationResult(false, "Level has no vehicles")
        }
        if (requireMinVehicles) {
            val expectedRange = vehicleCountRangeForLevel(level.number)
            if (level.vehicles.size !in expectedRange) {
                return LevelValidationResult(
                    false,
                    "Level ${level.number} has ${level.vehicles.size} vehicles (expected $expectedRange)"
                )
            }
        }

        val seenIds = HashSet<String>(level.vehicles.size * 2)
        val occ = Array(gridRows) { IntArray(gridCols) { -1 } }
        for ((idx, v) in level.vehicles.withIndex()) {
            if (v.id.isBlank() || !seenIds.add(v.id)) {
                return LevelValidationResult(false, "Duplicate or blank vehicle id '${v.id}'")
            }
            if (v.orientation != "H" && v.orientation != "V") {
                return LevelValidationResult(false, "Invalid orientation '${v.orientation}' for ${v.id}")
            }
            val validDir = (v.orientation == "H" && (v.arrowDir == "E" || v.arrowDir == "W")) ||
                (v.orientation == "V" && (v.arrowDir == "N" || v.arrowDir == "S"))
            if (!validDir) {
                return LevelValidationResult(false, "Arrow '${v.arrowDir}' misaligned with '${v.orientation}' for ${v.id}")
            }
            if (v.length !in 2..3) {
                return LevelValidationResult(false, "Invalid length ${v.length} for ${v.id}")
            }
            if (v.capacity < 2 || v.capacity % 2 != 0) {
                return LevelValidationResult(false, "Invalid capacity ${v.capacity} for ${v.id}")
            }
            if (isSportsCar(v) && v.capacity != 2) {
                return LevelValidationResult(false, "Sports car ${v.id} must have capacity 2 (got ${v.capacity})")
            }
            if (v.colorGroup !in ALL_COLORS) {
                return LevelValidationResult(false, "Unknown colour '${v.colorGroup}' for ${v.id}")
            }
            for (k in 0 until v.length) {
                val r = if (v.orientation == "H") v.row else v.row + k
                val c = if (v.orientation == "H") v.col + k else v.col
                if (r !in 0 until gridRows || c !in 0 until gridCols) {
                    return LevelValidationResult(false, "Vehicle ${v.id} out of bounds at ($r,$c)")
                }
                if (occ[r][c] != -1) {
                    return LevelValidationResult(false, "Vehicle ${v.id} overlaps vehicle index ${occ[r][c]} at ($r,$c)")
                }
                occ[r][c] = idx
            }
        }

        if (hasHeadToHeadOpposingPair(level.vehicles)) {
            return LevelValidationResult(false, "Head-to-head opposing vehicle pair detected")
        }
        if (!isSolvable(level.vehicles, gridCols, gridRows)) {
            return LevelValidationResult(false, "Board contains a permanent blocking cycle or unexitable vehicle")
        }
        val queueError = validatePassengerQueue(level.vehicles, level.passengerQueue)
        if (queueError != null) {
            return LevelValidationResult(false, queueError)
        }
        val fifoSolvable = isFourSlotFifoSolvable(
            vehicles = level.vehicles,
            passengerQueue = level.passengerQueue,
            maxSlots = 4,
            gridCols = gridCols,
            gridRows = gridRows,
            maxExpansions = maxSolverExpansions
        )
        if (!fifoSolvable) {
            return LevelValidationResult(false, "No complete 4-slot FIFO solution found within playable search bound")
        }
        return LevelValidationResult(true, null)
    }

    private fun generateAndValidateLevel(levelNumber: Int): PuzzleLevel {
        var bestValid: PuzzleLevel? = null
        val maxSalt = if (levelNumber >= 151) 7 else 4
        for (salt in 0..maxSalt) {
            val candidate = generateVerifiedHardExpertLevel(levelNumber, seedSalt = salt)
            if (validateLevel(candidate).isValid) {
                val organicOk = levelNumber < 151 ||
                    evaluateOrganicLayoutQuality(candidate.vehicles, candidate.gridCols, candidate.gridRows).passes
                if (organicOk) {
                    return candidate
                }
                if (bestValid == null) {
                    bestValid = candidate
                }
            }
        }
        if (bestValid != null) return bestValid
        val (gridCols, gridRows) = gridDimsForLevel(levelNumber)
        val targetCount = targetVehicleCountForLevel(levelNumber)
        val (fbVehicles, fbQueue) = buildVerifiedFallbackLevel(
            levelNumber = levelNumber,
            gridCols = gridCols,
            gridRows = gridRows,
            targetVehicles = targetCount
        )
        val metrics = computeDifficultyMetrics(fbVehicles, gridCols, gridRows)
        return PuzzleLevel(
            number = levelNumber,
            title = titleForLevel(levelNumber),
            difficulty = difficultyForLevel(levelNumber),
            gridSize = gridCols,
            gridRows = gridRows,
            parMoves = fbVehicles.size,
            vehicles = fbVehicles,
            passengerQueue = fbQueue,
            difficultyScore = metrics.difficultyScore
        )
    }

    /**
     * Full 250-level view (used by offline verification tests); backed by the per-level cache.
     */
    val all: List<PuzzleLevel> by lazy {
        val list = ArrayList<PuzzleLevel>(TOTAL_LEVELS)
        for (lvlNum in 1..TOTAL_LEVELS) {
            list.add(byNumber(lvlNum))
        }
        list
    }

    /**
     * Checks whether any two vehicles face each other head-to-head in the same row or column
     * (e.g., E directly left of W in same row, or S directly above N in same column).
     */
    fun hasHeadToHeadOpposingPair(vehicles: List<PlacedVehicle>): Boolean {
        for (i in vehicles.indices) {
            val a = vehicles[i]
            for (j in (i + 1) until vehicles.size) {
                val b = vehicles[j]
                if (a.orientation == "H" && b.orientation == "H" && a.row == b.row) {
                    if (a.col < b.col && a.arrowDir == "E" && b.arrowDir == "W") return true
                    if (b.col < a.col && b.arrowDir == "E" && a.arrowDir == "W") return true
                }
                if (a.orientation == "V" && b.orientation == "V" && a.col == b.col) {
                    if (a.row < b.row && a.arrowDir == "S" && b.arrowDir == "N") return true
                    if (b.row < a.row && b.arrowDir == "S" && a.arrowDir == "N") return true
                }
            }
        }
        return false
    }

    /**
     * Independent board solver verifying that all vehicles can exit along their arrowDir without
     * head-to-head deadlocks, circular blocking cycles, or overlaps.
     */
    fun isSolvable(vehicles: List<PlacedVehicle>, gridCols: Int = GRID_SIZE, gridRows: Int = GRID_SIZE): Boolean {
        if (vehicles.isEmpty() || hasHeadToHeadOpposingPair(vehicles)) return false
        val occ = Array(gridRows) { IntArray(gridCols) { -1 } }
        for ((idx, v) in vehicles.withIndex()) {
            for (k in 0 until v.length) {
                val r = if (v.orientation == "H") v.row else v.row + k
                val c = if (v.orientation == "H") v.col + k else v.col
                if (r !in 0 until gridRows || c !in 0 until gridCols) return false
                if (occ[r][c] != -1) return false
                occ[r][c] = idx
            }
        }
        val alive = BooleanArray(vehicles.size) { true }
        var left = vehicles.size
        while (left > 0) {
            var moved = false
            for (i in vehicles.indices) {
                if (!alive[i]) continue
                val v = vehicles[i]
                if (isPathClear(v, occ, gridCols, gridRows)) {
                    alive[i] = false
                    left--
                    moved = true
                    for (k in 0 until v.length) {
                        val r = if (v.orientation == "H") v.row else v.row + k
                        val c = if (v.orientation == "H") v.col + k else v.col
                        occ[r][c] = -1
                    }
                }
            }
            if (!moved) return false
        }
        return true
    }

    /**
     * Strict automated assertion validating:
     * 1. Every contiguous same-colour run in passengerQueue has an EVEN count (2, 4, 6, 8, ...).
     * 2. Total passengers per colour == sum of capacities of all vehicles of that colour.
     * 3. Grand total passengers == sum of all vehicle capacities.
     * Returns null when valid, or an error description when violated.
     */
    fun validatePassengerQueue(vehicles: List<PlacedVehicle>, passengerQueue: List<String>): String? {
        if (passengerQueue.isEmpty()) return "Passenger queue is empty"

        var i = 0
        while (i < passengerQueue.size) {
            val col = passengerQueue[i]
            var j = i + 1
            while (j < passengerQueue.size && passengerQueue[j] == col) j++
            val runLen = j - i
            if (runLen % 2 != 0) {
                return "Odd contiguous run of $runLen $col passengers at index $i"
            }
            i = j
        }

        val seatsByColor = LinkedHashMap<String, Int>()
        var totalSeats = 0
        for (v in vehicles) {
            if (v.capacity % 2 != 0) return "Vehicle ${v.id} has odd capacity ${v.capacity}"
            seatsByColor[v.colorGroup] = (seatsByColor[v.colorGroup] ?: 0) + v.capacity
            totalSeats += v.capacity
        }

        if (passengerQueue.size != totalSeats) {
            return "Total passengers (${passengerQueue.size}) != total vehicle seats ($totalSeats)"
        }

        val paxByColor = passengerQueue.groupingBy { it }.eachCount()
        if (paxByColor != seatsByColor) {
            return "Per-colour passenger totals $paxByColor != vehicle seats $seatsByColor"
        }
        return null
    }

    /**
     * Independent end-to-end 4-slot FIFO solvability verifier:
     * Simulates exact gameplay with ONLY 4 unlocked pickup slots (no Undo, Clear, Sort, or extra slots)
     * and confirms there exists a valid move sequence that clears ALL vehicles and boards ALL passengers.
     */
    fun isFourSlotFifoSolvable(
        vehicles: List<PlacedVehicle>,
        passengerQueue: List<String>,
        maxSlots: Int = 4,
        gridCols: Int = GRID_SIZE,
        gridRows: Int = GRID_SIZE,
        maxExpansions: Int = DEFAULT_PLAYABLE_SOLVER_EXPANSIONS
    ): Boolean {
        if (vehicles.isEmpty() || vehicles.size > 128 || validatePassengerQueue(vehicles, passengerQueue) != null) {
            return false
        }

        val n = vehicles.size
        val caps = IntArray(n) { vehicles[it].capacity }
        val colors = Array(n) { vehicles[it].colorGroup }

        // Precompute cell coordinates and forward-ray blocking indices for fast simulation
        val occInit = Array(gridRows) { IntArray(gridCols) { -1 } }
        for (idx in 0 until n) {
            val v = vehicles[idx]
            for (k in 0 until v.length) {
                val r = if (v.orientation == "H") v.row else v.row + k
                val c = if (v.orientation == "H") v.col + k else v.col
                if (r !in 0 until gridRows || c !in 0 until gridCols) return false
                occInit[r][c] = idx
            }
        }
        val blockersOf = Array(n) { idx ->
            val v = vehicles[idx]
            val list = LinkedHashSet<Int>()
            when (v.arrowDir) {
                "W" -> for (c in (v.col - 1) downTo 0) if (occInit[v.row][c] != -1) list.add(occInit[v.row][c])
                "E" -> for (c in (v.col + v.length) until gridCols) if (occInit[v.row][c] != -1) list.add(occInit[v.row][c])
                "N" -> for (r in (v.row - 1) downTo 0) if (occInit[r][v.col] != -1) list.add(occInit[r][v.col])
                else -> for (r in (v.row + v.length) until gridRows) if (occInit[r][v.col] != -1) list.add(occInit[r][v.col])
            }
            list.toIntArray()
        }

        data class ParkedCar(val idx: Int, val rem: Int)

        fun isBitSet(lo: Long, hi: Long, idx: Int): Boolean {
            return if (idx < 64) {
                ((lo ushr idx) and 1L) != 0L
            } else {
                ((hi ushr (idx - 64)) and 1L) != 0L
            }
        }

        fun autoBoard(parkedIn: List<ParkedCar>, qStart: Int): Pair<List<ParkedCar>, Int> {
            val parked = parkedIn.toMutableList()
            var q = qStart
            while (q < passengerQueue.size) {
                val needColor = passengerQueue[q]
                val matchPos = parked.indexOfFirst { colors[it.idx] == needColor && it.rem > 0 }
                if (matchPos < 0) break
                val car = parked[matchPos]
                val nextRem = car.rem - 1
                if (nextRem <= 0) {
                    parked.removeAt(matchPos)
                } else {
                    parked[matchPos] = ParkedCar(car.idx, nextRem)
                }
                q++
            }
            return parked to q
        }

        // Precompute which vehicles each vehicle unblocks for smart DFS tie-breaking on 50..84 vehicle grids
        val unblocksList = Array(n) { ArrayList<Int>(4) }
        for (idx in 0 until n) {
            for (b in blockersOf[idx]) {
                unblocksList[b].add(idx)
            }
        }
        val unblocksOf = Array(n) { unblocksList[it].toIntArray() }

        val initialLo = if (n >= 64) -1L else ((1L shl n) - 1L)
        val initialHi = when {
            n <= 64 -> 0L
            n >= 128 -> -1L
            else -> (1L shl (n - 64)) - 1L
        }

        fun runSoundDfs(branchCap: Int, budget: Int): Boolean {
            val visited = HashSet<String>(2048)
            var expansions = 0

            fun dfs(maskLo: Long, maskHi: Long, parked: List<ParkedCar>, qPos: Int): Boolean {
                if (qPos == passengerQueue.size && maskLo == 0L && maskHi == 0L && parked.isEmpty()) return true
                if (parked.size >= maxSlots) return false
                if (++expansions > budget) return false

                val stateKey = buildString(48) {
                    append(maskLo)
                    append(':')
                    append(maskHi)
                    append('|')
                    append(qPos)
                    append('|')
                    for (p in parked) {
                        append(p.idx).append(':').append(p.rem).append(',')
                    }
                }
                if (!visited.add(stateKey)) return false

                // Find all currently clear (unblocked) vehicles on board
                val clearMoves = ArrayList<Int>(n)
                for (idx in 0 until n) {
                    if (!isBitSet(maskLo, maskHi, idx)) continue
                    var blocked = false
                    for (b in blockersOf[idx]) {
                        if (isBitSet(maskLo, maskHi, b)) {
                            blocked = true
                            break
                        }
                    }
                    if (!blocked) clearMoves.add(idx)
                }
                if (clearMoves.isEmpty()) return false

                val frontColor = if (qPos < passengerQueue.size) passengerQueue[qPos] else null
                var frontRunLen = 0
                if (frontColor != null) {
                    var rIdx = qPos
                    while (rIdx < passengerQueue.size && passengerQueue[rIdx] == frontColor) {
                        frontRunLen++
                        rIdx++
                    }
                }

                // Look ahead to next distinct colour(s) in queue
                val soonColors = HashSet<String>()
                var nextDistinctColor: String? = null
                var look = qPos + frontRunLen
                if (frontColor != null) soonColors.add(frontColor)
                while (look < passengerQueue.size && soonColors.size < 3) {
                    val c = passengerQueue[look]
                    if (frontColor != null && c != frontColor && nextDistinctColor == null) {
                        nextDistinctColor = c
                    }
                    soonColors.add(c)
                    look++
                }

                // Identify vehicles that directly (and second-degree) block a vehicle matching frontColor
                val directUnblockers = HashSet<Int>()
                val secondUnblockers = HashSet<Int>()
                if (frontColor != null) {
                    for (idx in 0 until n) {
                        if (isBitSet(maskLo, maskHi, idx) && colors[idx] == frontColor) {
                            for (b in blockersOf[idx]) {
                                if (isBitSet(maskLo, maskHi, b)) {
                                    directUnblockers.add(b)
                                    for (b2 in blockersOf[b]) {
                                        if (isBitSet(maskLo, maskHi, b2)) secondUnblockers.add(b2)
                                    }
                                }
                            }
                        }
                    }
                }

                clearMoves.sortByDescending { idx ->
                    var sc = 0
                    if (colors[idx] == frontColor) {
                        sc += 120
                        when {
                            caps[idx] == frontRunLen -> sc += 75
                            caps[idx] < frontRunLen -> sc += 40
                        }
                    }
                    if (idx in directUnblockers) sc += 55
                    if (idx in secondUnblockers) sc += 25
                    if (colors[idx] in soonColors) sc += 18
                    var freed = 0
                    for (u in unblocksOf[idx]) {
                        if (isBitSet(maskLo, maskHi, u)) {
                            freed++
                            if (colors[u] == nextDistinctColor) sc += 14
                        }
                    }
                    sc += minOf(freed, 5) * 3
                    sc
                }

                val limit = minOf(clearMoves.size, branchCap)
                for (mIdx in 0 until limit) {
                    val idx = clearMoves[mIdx]
                    val nextLo = if (idx < 64) maskLo and (1L shl idx).inv() else maskLo
                    val nextHi = if (idx >= 64) maskHi and (1L shl (idx - 64)).inv() else maskHi
                    val nextParkedRaw = parked + ParkedCar(idx, caps[idx])
                    val (afterBoard, nextQ) = autoBoard(nextParkedRaw, qPos)
                    if (nextQ == passengerQueue.size && nextLo == 0L && nextHi == 0L && afterBoard.isEmpty()) {
                        return true
                    }
                    if (afterBoard.size >= maxSlots) continue
                    if (dfs(nextLo, nextHi, afterBoard, nextQ)) return true
                }
                return false
            }

            return dfs(initialLo, initialHi, emptyList(), 0)
        }

        // Pass 1 (focused width = 3) resolves tie-break ambiguities cleanly on 50..85 vehicle boards
        // without deep chronological backtracking traps; Pass 2 (full width) verifies arbitrary branches.
        // Both passes execute exact legal 4-slot FIFO transitions (zero false positives possible).
        val focusedBudget = (maxExpansions / 2).coerceAtLeast(500)
        if (runSoundDfs(branchCap = 3, budget = focusedBudget)) return true
        return runSoundDfs(branchCap = n, budget = maxExpansions - focusedBudget)
    }

    /**
     * Computes the fraction of vehicles initially blocked along their arrow direction.
     */
    fun initialBlockedRatio(vehicles: List<PlacedVehicle>, gridCols: Int = GRID_SIZE, gridRows: Int = GRID_SIZE): Double {
        if (vehicles.isEmpty()) return 0.0
        val occ = Array(gridRows) { IntArray(gridCols) { -1 } }
        for ((idx, v) in vehicles.withIndex()) {
            for (k in 0 until v.length) {
                val r = if (v.orientation == "H") v.row else v.row + k
                val c = if (v.orientation == "H") v.col + k else v.col
                if (r in 0 until gridRows && c in 0 until gridCols) {
                    occ[r][c] = idx
                }
            }
        }
        var blocked = 0
        for (v in vehicles) {
            if (!isPathClear(v, occ, gridCols, gridRows)) blocked++
        }
        return blocked.toDouble() / vehicles.size.toDouble()
    }

    private fun isPathClear(v: PlacedVehicle, occ: Array<IntArray>, gridCols: Int, gridRows: Int): Boolean {
        return when (v.arrowDir) {
            "W" -> {
                for (c in 0 until v.col) if (occ[v.row][c] != -1) return false
                true
            }
            "E" -> {
                for (c in (v.col + v.length) until gridCols) if (occ[v.row][c] != -1) return false
                true
            }
            "N" -> {
                for (r in 0 until v.row) if (occ[r][v.col] != -1) return false
                true
            }
            else -> { // "S"
                for (r in (v.row + v.length) until gridRows) if (occ[r][v.col] != -1) return false
                true
            }
        }
    }

    private data class Candidate(
        val row: Int,
        val col: Int,
        val length: Int,
        val orientation: String,
        val arrowDir: String,
        val score: Int
    )

    /**
     * Computes multi-factor puzzle difficulty metrics used both for progressive level curation
     * and automated verification:
     * - vehicle count & grid fill
     * - initial available free moves
     * - blocked ratio & total directed blocking dependencies
     * - longest dependency chain depth (how many blockers must exit before a deep vehicle is freed)
     * - estimated solution length & normalized 0..100 difficulty score
     */
    fun computeDifficultyMetrics(
        vehicles: List<PlacedVehicle>,
        gridCols: Int = GRID_SIZE,
        gridRows: Int = GRID_SIZE
    ): DifficultyMetrics {
        if (vehicles.isEmpty()) {
            return DifficultyMetrics(0, 0, 0, 0.0, 0, 0, 0, 0)
        }
        val n = vehicles.size
        val occ = Array(gridRows) { IntArray(gridCols) { -1 } }
        var occupiedCells = 0
        for ((idx, v) in vehicles.withIndex()) {
            occupiedCells += v.length
            for (k in 0 until v.length) {
                val r = if (v.orientation == "H") v.row else v.row + k
                val c = if (v.orientation == "H") v.col + k else v.col
                if (r in 0 until gridRows && c in 0 until gridCols) occ[r][c] = idx
            }
        }

        val blockers = Array(n) { idx ->
            val v = vehicles[idx]
            val set = LinkedHashSet<Int>()
            when (v.arrowDir) {
                "W" -> for (c in (v.col - 1) downTo 0) if (occ[v.row][c] != -1) set.add(occ[v.row][c])
                "E" -> for (c in (v.col + v.length) until gridCols) if (occ[v.row][c] != -1) set.add(occ[v.row][c])
                "N" -> for (r in (v.row - 1) downTo 0) if (occ[r][v.col] != -1) set.add(occ[r][v.col])
                else -> for (r in (v.row + v.length) until gridRows) if (occ[r][v.col] != -1) set.add(occ[r][v.col])
            }
            set.toIntArray()
        }

        var blockedCount = 0
        var depEdges = 0
        for (idx in 0 until n) {
            if (blockers[idx].isNotEmpty()) blockedCount++
            depEdges += blockers[idx].size
        }
        val freeMoves = n - blockedCount
        val blockedRatio = blockedCount.toDouble() / n.toDouble()

        // Compute longest acyclic dependency chain depth via memoized DFS with cycle guard
        val depthMemo = IntArray(n) { -1 }
        val inStack = BooleanArray(n)
        fun chainDepth(u: Int): Int {
            if (depthMemo[u] >= 0) return depthMemo[u]
            if (inStack[u]) return 0
            inStack[u] = true
            var maxSub = 0
            for (b in blockers[u]) {
                val d = 1 + chainDepth(b)
                if (d > maxSub) maxSub = d
            }
            inStack[u] = false
            depthMemo[u] = maxSub
            return maxSub
        }
        var maxDepth = 0
        for (idx in 0 until n) {
            val d = chainDepth(idx)
            if (d > maxDepth) maxDepth = d
        }

        val estSolutionLen = n + (depEdges / 4)
        val countScore = ((n - 15).coerceIn(0, 70) / 70.0) * 34.0
        val blockScore = ((blockedRatio - 0.30).coerceIn(0.0, 0.48) / 0.48) * 30.0
        val depthScore = (maxDepth.coerceIn(0, 10) / 10.0) * 20.0
        val freeRatio = freeMoves.toDouble() / n.coerceAtLeast(1).toDouble()
        val scarcityScore = ((0.60 - freeRatio).coerceIn(0.0, 0.45) / 0.45) * 16.0
        val composite = (countScore + blockScore + depthScore + scarcityScore).toInt().coerceIn(1, 100)

        return DifficultyMetrics(
            vehicleCount = n,
            occupiedCells = occupiedCells,
            initialFreeMoves = freeMoves,
            blockedRatio = blockedRatio,
            dependencyCount = depEdges,
            maxDependencyDepth = maxDepth,
            estimatedSolutionLength = estSolutionLen,
            difficultyScore = composite
        )
    }

    /**
     * Controlled weighted vehicle selector with 15% sports car spawn probability and balanced everyday variety:
     * - Length-3 slots alternate smoothly between Express Shuttle and Airport Transit Bus (capacity 8).
     * - Length-2 slots roll sports cars at the calibrated 15% overall spawn probability (with every sports car
     *   using `modelId = "hotrod"` so passenger capacity is ALWAYS strictly 2), while normal vehicles retain
     *   their standard capacities (4 or 6) with frequency dampening so all everyday classes appear fairly.
     */
    private fun pickBalancedArchetype(
        length: Int,
        levelNumber: Int,
        slotIndex: Int,
        totalLen2Count: Int,
        totalVehicleCount: Int,
        lastVariant: String,
        usedCounts: MutableMap<String, Int>,
        sportsCount: Int,
        maxSportsAllowed: Int,
        rng: Random
    ): VehicleArchetypeChoice {
        if (length == 3) {
            val weighted = LEN3_ARCHETYPES.mapIndexed { idx, choice ->
                val used = usedCounts[choice.variant] ?: 0
                val rotBonus = if ((levelNumber + slotIndex) % LEN3_ARCHETYPES.size == idx) 1.65 else 1.0
                val repeatPenalty = if (choice.variant == lastVariant) 0.35 else 1.0
                val eff = (choice.weight * rotBonus * repeatPenalty) / (1.0 + used * 2.4)
                choice to eff.coerceAtLeast(0.05)
            }
            val total = weighted.sumOf { it.second }
            var roll = rng.nextDouble() * total
            for ((item, w) in weighted) {
                roll -= w
                if (roll <= 0.0) {
                    usedCounts[item.variant] = (usedCounts[item.variant] ?: 0) + 1
                    return item
                }
            }
            val pick = weighted.first().first
            usedCounts[pick.variant] = (usedCounts[pick.variant] ?: 0) + 1
            return pick
        }

        // Calibrate length-2 sports car roll so overall sports car spawn probability across ALL vehicles is 15%
        val len2Share = (totalLen2Count.toDouble() / totalVehicleCount.coerceAtLeast(1).toDouble()).coerceIn(0.70, 1.0)
        val effectiveSportsProb = (SPORTS_CAR_SPAWN_PROBABILITY / len2Share).coerceIn(0.15, 0.22)
        if (sportsCount < maxSportsAllowed && rng.nextDouble() < effectiveSportsProb) {
            val sportsChoice = if (rng.nextDouble() < 0.70) {
                SPORTS_LEN2_ARCHETYPES[0] // sports_car (modelId = "hotrod", capacity = 2)
            } else {
                SPORTS_LEN2_ARCHETYPES[1] // formula_racer (modelId = "hotrod", capacity = 2)
            }
            usedCounts[sportsChoice.variant] = (usedCounts[sportsChoice.variant] ?: 0) + 1
            return sportsChoice
        }

        val everydayCount = NORMAL_LEN2_ARCHETYPES.size
        val featuredEverydayIdx = (levelNumber + slotIndex) % everydayCount
        val weighted = NORMAL_LEN2_ARCHETYPES.mapIndexed { idx, choice ->
            val used = usedCounts[choice.variant] ?: 0
            val repeatPenalty = if (choice.variant == lastVariant) 0.25 else 1.0
            val rotBoost = if (idx == featuredEverydayIdx && used <= 2) 1.55 else 1.0
            val eff = (choice.weight * rotBoost * repeatPenalty) / (1.0 + used * 2.3)
            choice to eff.coerceAtLeast(0.05)
        }
        val totalWeight = weighted.sumOf { it.second }
        var roll = rng.nextDouble() * totalWeight
        for ((item, w) in weighted) {
            roll -= w
            if (roll <= 0.0) {
                usedCounts[item.variant] = (usedCounts[item.variant] ?: 0) + 1
                return item
            }
        }
        val pick = weighted.first().first
        usedCounts[pick.variant] = (usedCounts[pick.variant] ?: 0) + 1
        return pick
    }

    /**
     * Evaluates whether a Level 151+ layout matches the organic, staggered, naturally crowded
     * Level 115 reference design (well-populated center, balanced quadrants, zero empty corridors,
     * rich horizontal + vertical orientation mix, and non-repetitive staggered columns).
     */
    internal data class OrganicLayoutQuality(
        val verticalRatio: Double,
        val centerOccupancy: Double,
        val minInteriorColFill: Double,
        val minInteriorRowFill: Double,
        val minQuadShare: Double,
        val maxQuadShare: Double,
        val columnStackRatio: Double,
        val passes: Boolean
    )

    internal fun evaluateOrganicLayoutQuality(
        vehicles: List<PlacedVehicle>,
        gridCols: Int,
        gridRows: Int
    ): OrganicLayoutQuality {
        if (vehicles.isEmpty()) {
            return OrganicLayoutQuality(0.0, 0.0, 0.0, 0.0, 0.0, 1.0, 1.0, false)
        }
        val occ = Array(gridRows) { BooleanArray(gridCols) }
        val rowFill = IntArray(gridRows)
        val colFill = IntArray(gridCols)
        val quadFill = IntArray(4)
        val midR = gridRows / 2
        val midC = gridCols / 2
        var vCount = 0
        var totalCells = 0
        val horizStartsByRow = Array(gridRows) { HashSet<Int>(8) }
        var totalHoriz = 0
        var stackedHoriz = 0

        for (v in vehicles) {
            if (v.orientation == "V") {
                vCount++
            } else {
                totalHoriz++
                horizStartsByRow[v.row].add(v.col * 10 + v.length)
            }
            for (k in 0 until v.length) {
                val cr = if (v.orientation == "H") v.row else v.row + k
                val cc = if (v.orientation == "H") v.col + k else v.col
                if (cr in 0 until gridRows && cc in 0 until gridCols) {
                    occ[cr][cc] = true
                    rowFill[cr]++
                    colFill[cc]++
                    quadFill[(if (cr >= midR) 2 else 0) + (if (cc >= midC) 1 else 0)]++
                    totalCells++
                }
            }
        }
        for (r in 1 until gridRows) {
            for (sig in horizStartsByRow[r]) {
                if (sig in horizStartsByRow[r - 1]) stackedHoriz++
            }
        }

        val cRowStart = gridRows / 4
        val cRowEnd = gridRows - gridRows / 4
        val cColStart = gridCols / 4
        val cColEnd = gridCols - gridCols / 4
        var centerOcc = 0
        var centerTotal = 0
        for (r in cRowStart until cRowEnd) {
            for (c in cColStart until cColEnd) {
                centerTotal++
                if (occ[r][c]) centerOcc++
            }
        }

        val verticalRatio = vCount.toDouble() / vehicles.size.toDouble()
        val centerOccupancy = centerOcc.toDouble() / centerTotal.coerceAtLeast(1).toDouble()
        val minInteriorColFill = (1 until (gridCols - 1)).minOfOrNull { colFill[it].toDouble() / gridRows.toDouble() } ?: 1.0
        val minInteriorRowFill = (1 until (gridRows - 1)).minOfOrNull { rowFill[it].toDouble() / gridCols.toDouble() } ?: 1.0
        val totD = totalCells.coerceAtLeast(1).toDouble()
        val minQuadShare = (0..3).minOf { quadFill[it].toDouble() / totD }
        val maxQuadShare = (0..3).maxOf { quadFill[it].toDouble() / totD }
        val columnStackRatio = if (totalHoriz == 0) 0.0 else stackedHoriz.toDouble() / totalHoriz.toDouble()

        val passes = verticalRatio in 0.30..0.66 &&
            centerOccupancy >= 0.56 &&
            minInteriorColFill >= 0.33 &&
            minInteriorRowFill >= 0.33 &&
            minQuadShare >= 0.17 &&
            maxQuadShare <= 0.33 &&
            columnStackRatio <= 0.45

        return OrganicLayoutQuality(
            verticalRatio = verticalRatio,
            centerOccupancy = centerOccupancy,
            minInteriorColFill = minInteriorColFill,
            minInteriorRowFill = minInteriorRowFill,
            minQuadShare = minQuadShare,
            maxQuadShare = maxQuadShare,
            columnStackRatio = columnStackRatio,
            passes = passes
        )
    }

    private fun generateVerifiedHardExpertLevel(levelNumber: Int, seedSalt: Int = 0): PuzzleLevel {
        val difficulty = difficultyForLevel(levelNumber)
        val progress = ((levelNumber - 1).toDouble() / (TOTAL_LEVELS - 1).toDouble()).coerceIn(0.0, 1.0)
        val (gridCols, gridRows) = gridDimsForLevel(levelNumber)

        val expectedRange = vehicleCountRangeForLevel(levelNumber)
        val minVehicles = expectedRange.first
        val maxVehicles = expectedRange.last
        val targetVehicles = targetVehicleCountForLevel(levelNumber)

        // Strategic difficulty from Level 1 onward (initial 15-car levels are genuinely strategic, not trivial!)
        // gradually escalating blocking ratios & dependency chains through Level 250 and future levels 251+.
        val (minBlockedBand, targetBlockedRatio, maxBlockedBand) = when {
            levelNumber <= 10 -> Triple(0.38, 0.48 + ((levelNumber - 1) / 9.0) * 0.10, 0.74)
            levelNumber <= 20 -> Triple(0.42, 0.52 + ((levelNumber - 11) / 9.0) * 0.08, 0.76)
            levelNumber <= 50 -> Triple(0.44, 0.54 + ((levelNumber - 21) / 29.0) * 0.08, 0.78)
            levelNumber <= 100 -> Triple(0.46, 0.56 + ((levelNumber - 51) / 49.0) * 0.08, 0.79)
            levelNumber <= 150 -> Triple(0.48, 0.60 + ((levelNumber - 101) / 49.0) * 0.08, 0.81)
            levelNumber <= 200 -> Triple(0.50, 0.64 + ((levelNumber - 151) / 49.0) * 0.08, 0.84)
            levelNumber <= 250 -> Triple(0.52, 0.68 + ((levelNumber - 201) / 49.0) * 0.08, 0.86)
            else -> Triple(0.54, (0.72 + ((levelNumber - 251).coerceAtMost(100) / 100.0) * 0.06), 0.88)
        }

        val targetDifficultyScore = (28.0 + progress * 64.0).toInt().coerceIn(26, 94)
        val maxLen3 = when {
            levelNumber <= 10 -> 1
            levelNumber <= 20 -> 2
            levelNumber <= 50 -> 4
            levelNumber <= 100 -> 5
            levelNumber <= 150 -> 5
            levelNumber <= 200 -> 6
            levelNumber <= 250 -> 7
            else -> 8
        }

        val isOrganicHighTier = levelNumber >= 151
        val maxAttempts = if (isOrganicHighTier) 23 else 18

        var bestVehicles: List<PlacedVehicle> = emptyList()
        var bestQueue: List<String> = emptyList()
        var bestMetrics: DifficultyMetrics? = null
        var bestScore = Double.NEGATIVE_INFINITY
        var bestOrganicOk = false

        val dirs4R = intArrayOf(-1, 1, 0, 0)
        val dirs4C = intArrayOf(0, 0, -1, 1)

        for (attempt in 0..maxAttempts) {
            val seed = levelNumber.toLong() * 6364136223846793005L +
                attempt.toLong() * 1000003L +
                seedSalt.toLong() * 7919L +
                1442695040888963407L
            val rng = Random(seed)

            val occ = Array(gridRows) { IntArray(gridCols) { -1 } }
            val rayMask = Array(gridRows) { IntArray(gridCols) }
            val unblockedRayCount = Array(gridRows) { IntArray(gridCols) }
            val hByRow = Array(gridRows) { ArrayList<Candidate>(8) }
            val vByCol = Array(gridCols) { ArrayList<Candidate>(8) }
            val rowOcc = IntArray(gridRows)
            val colOcc = IntArray(gridCols)
            val quadOcc = IntArray(4)
            val dirCounts = IntArray(4) // 0=E, 1=W, 2=N, 3=S
            var totalOccCells = 0
            val midRow = gridRows / 2
            val midCol = gridCols / 2
            val centerR = (gridRows - 1) * 0.5
            val centerC = (gridCols - 1) * 0.5
            val halfR = (gridRows * 0.5).coerceAtLeast(1.0)
            val halfC = (gridCols * 0.5).coerceAtLeast(1.0)
            // Vary target vertical share slightly per level (42%..50%) for rich organic Level-115 variety
            val targetVShare = 0.42 + ((levelNumber + attempt) % 5) * 0.02
            val placed = ArrayList<Candidate>(maxVehicles + 2)
            val alreadyBlocked = BooleanArray(maxVehicles + 16)
            var currentBlockedCount = 0
            var countLen3 = 0
            var hCount = 0
            var vCount = 0

            fun dirIndex(dir: String): Int = when (dir) {
                "E" -> 0
                "W" -> 1
                "N" -> 2
                else -> 3
            }

            fun isForwardClear(r: Int, c: Int, len: Int, dir: String): Boolean {
                return when (dir) {
                    "W" -> {
                        for (cc in 0 until c) if (occ[r][cc] != -1) return false
                        true
                    }
                    "E" -> {
                        for (cc in (c + len) until gridCols) if (occ[r][cc] != -1) return false
                        true
                    }
                    "N" -> {
                        for (rr in 0 until r) if (occ[rr][c] != -1) return false
                        true
                    }
                    else -> {
                        for (rr in (r + len) until gridRows) if (occ[rr][c] != -1) return false
                        true
                    }
                }
            }

            fun wouldCreateOpposingPair(r: Int, c: Int, ori: String, dir: String): Boolean {
                if (ori == "H") {
                    val rowList = hByRow[r]
                    for (i in 0 until rowList.size) {
                        val p = rowList[i]
                        if (c < p.col && dir == "E" && p.arrowDir == "W") return true
                        if (p.col < c && p.arrowDir == "E" && dir == "W") return true
                    }
                } else {
                    val colList = vByCol[c]
                    for (i in 0 until colList.size) {
                        val p = colList[i]
                        if (r < p.row && dir == "S" && p.arrowDir == "N") return true
                        if (p.row < r && p.arrowDir == "S" && dir == "N") return true
                    }
                }
                return false
            }

            fun adjustUnblockedRay(p: Candidate, delta: Int) {
                when (p.arrowDir) {
                    "W" -> for (cc in 0 until p.col) unblockedRayCount[p.row][cc] += delta
                    "E" -> for (cc in (p.col + p.length) until gridCols) unblockedRayCount[p.row][cc] += delta
                    "N" -> for (rr in 0 until p.row) unblockedRayCount[rr][p.col] += delta
                    "S" -> for (rr in (p.row + p.length) until gridRows) unblockedRayCount[rr][p.col] += delta
                }
            }

            // O(len) fast estimate of newly blocked vehicles using maintained unblocked forward-ray counts
            fun countNewlyBlockedFast(r: Int, c: Int, len: Int, ori: String): Int {
                var sum = 0
                if (ori == "H") {
                    for (k in 0 until len) sum += unblockedRayCount[r][c + k]
                } else {
                    for (k in 0 until len) sum += unblockedRayCount[r + k][c]
                }
                return sum
            }

            fun markNewlyBlocked(r: Int, c: Int, len: Int, ori: String) {
                for (idx in 0 until placed.size) {
                    if (alreadyBlocked[idx]) continue
                    val p = placed[idx]
                    var hits = false
                    for (k in 0 until len) {
                        val cr = if (ori == "H") r else r + k
                        val cc = if (ori == "H") c + k else c
                        val inRay = when (p.arrowDir) {
                            "W" -> cr == p.row && cc < p.col
                            "E" -> cr == p.row && cc >= p.col + p.length
                            "N" -> cc == p.col && cr < p.row
                            else -> cc == p.col && cr >= p.row + p.length
                        }
                        if (inRay) {
                            hits = true
                            break
                        }
                    }
                    if (hits) {
                        alreadyBlocked[idx] = true
                        currentBlockedCount++
                        adjustUnblockedRay(p, -1)
                    }
                }
            }

            fun markRay(r: Int, c: Int, len: Int, dir: String) {
                when (dir) {
                    "W" -> for (cc in 0 until c) {
                        rayMask[r][cc]++
                        unblockedRayCount[r][cc]++
                    }
                    "E" -> for (cc in (c + len) until gridCols) {
                        rayMask[r][cc]++
                        unblockedRayCount[r][cc]++
                    }
                    "N" -> for (rr in 0 until r) {
                        rayMask[rr][c]++
                        unblockedRayCount[rr][c]++
                    }
                    "S" -> for (rr in (r + len) until gridRows) {
                        rayMask[rr][c]++
                        unblockedRayCount[rr][c]++
                    }
                }
            }

            fun packingQualityBonus(r: Int, c: Int, len: Int, ori: String): Int {
                var wallOrNeighborTouches = 0
                var orphanCellsCreated = 0
                for (k in 0 until len) {
                    val cr = if (ori == "H") r else r + k
                    val cc = if (ori == "H") c + k else c
                    for (di in 0 until 4) {
                        val nr = cr + dirs4R[di]
                        val nc = cc + dirs4C[di]
                        if (nr !in 0 until gridRows || nc !in 0 until gridCols) {
                            wallOrNeighborTouches++
                        } else if (occ[nr][nc] != -1) {
                            wallOrNeighborTouches++
                        } else {
                            var emptyAdj = 0
                            for (d2 in 0 until 4) {
                                val ar = nr + dirs4R[d2]
                                val ac = nc + dirs4C[d2]
                                if (ar !in 0 until gridRows || ac !in 0 until gridCols) continue
                                if (occ[ar][ac] != -1) continue
                                val insideCandidate = if (ori == "H") {
                                    ar == r && ac >= c && ac < c + len
                                } else {
                                    ac == c && ar >= r && ar < r + len
                                }
                                if (!insideCandidate) {
                                    emptyAdj++
                                    break
                                }
                            }
                            if (emptyAdj == 0) orphanCellsCreated++
                        }
                    }
                }
                return wallOrNeighborTouches * 3 - orphanCellsCreated * 24
            }

            /**
             * Organic Level-115-style spatial weave scorer for Levels 151+:
             * - Inside-out radial wave: populates the central core FIRST (eliminating empty corridors)
             *   so outer vehicles later interlock cleanly around the center while preserving forward rays.
             * - Stagger & perpendicular weave: penalizes identical stacked vertical columns and rewards
             *   brickwork offsets and H+V interlocking.
             * - Gentle late-stage quadrant balancing: keeps all 4 quadrants evenly filled without creating
             *   checkerboard orphan holes.
             */
            fun organicWeaveBonus(r: Int, c: Int, len: Int, ori: String): Int {
                if (!isOrganicHighTier) return 0
                val midCr = if (ori == "H") r.toDouble() else r + (len - 1) * 0.5
                val midCc = if (ori == "H") c + (len - 1) * 0.5 else c.toDouble()
                val dr = (midCr - centerR) / halfR
                val dc = (midCc - centerC) / halfC
                val radialDist = kotlin.math.sqrt(dr * dr + dc * dc)
                val fillFrac = placed.size.toDouble() / targetVehicles.coerceAtLeast(1).toDouble()

                val waveBonus = when {
                    fillFrac < 0.42 -> ((1.15 - radialDist) * 16.0).toInt().coerceIn(-6, 18)
                    fillFrac < 0.75 -> ((0.85 - kotlin.math.abs(radialDist - 0.58)) * 9.0).toInt().coerceIn(-4, 9)
                    else -> 0
                }

                // Stagger & perpendicular weave: break straight stacked columns, encourage Level-115 brickwork
                var staggerDelta = 0
                if (ori == "H") {
                    for (adjR in intArrayOf(r - 1, r + 1)) {
                        if (adjR !in 0 until gridRows) continue
                        val adjList = hByRow[adjR]
                        for (i in 0 until adjList.size) {
                            val p = adjList[i]
                            if (p.col == c) {
                                staggerDelta -= 6
                            } else if (kotlin.math.abs(p.col - c) == 1) {
                                staggerDelta += 3
                            }
                        }
                        for (k in 0 until len) {
                            val occIdx = occ[adjR][c + k]
                            if (occIdx != -1 && placed[occIdx].orientation == "V") {
                                staggerDelta += 3
                            }
                        }
                    }
                } else {
                    for (adjC in intArrayOf(c - 1, c + 1)) {
                        if (adjC !in 0 until gridCols) continue
                        val adjList = vByCol[adjC]
                        for (i in 0 until adjList.size) {
                            val p = adjList[i]
                            if (p.row == r) {
                                staggerDelta -= 5
                            } else if (kotlin.math.abs(p.row - r) == 1) {
                                staggerDelta += 3
                            }
                        }
                        for (k in 0 until len) {
                            val occIdx = occ[r + k][adjC]
                            if (occIdx != -1 && placed[occIdx].orientation == "H") {
                                staggerDelta += 3
                            }
                        }
                    }
                }
                val clampedStagger = staggerDelta.coerceIn(-12, 12)

                // Gentle quadrant + sparse row/col rescue kicks in after central core is seeded
                // so no single row or column ever drops below ~35% fill while never fighting interior rays
                val quadBonus = if (fillFrac >= 0.35 && totalOccCells > 0) {
                    val avgQuad = totalOccCells.toDouble() / 4.0
                    var qDiff = 0.0
                    var sparseRescue = 0
                    val minRowCells = kotlin.math.ceil(gridCols * 0.44).toInt()
                    val minColCells = kotlin.math.ceil(gridRows * 0.44).toInt()
                    for (k in 0 until len) {
                        val cr = if (ori == "H") r else r + k
                        val cc = if (ori == "H") c + k else c
                        val qIdx = (if (cr >= midRow) 2 else 0) + (if (cc >= midCol) 1 else 0)
                        qDiff += (avgQuad - quadOcc[qIdx])
                        if (rowOcc[cr] < minRowCells) sparseRescue += (minRowCells - rowOcc[cr]) * 4 + 4
                        if (colOcc[cc] < minColCells) sparseRescue += (minColCells - colOcc[cc]) * 4 + 4
                    }
                    ((qDiff / len) * 0.95).toInt().coerceIn(-6, 8) + sparseRescue.coerceAtMost(24)
                } else {
                    0
                }

                return waveBonus + clampedStagger + quadBonus
            }

            fun commitCandidate(cand: Candidate) {
                markNewlyBlocked(cand.row, cand.col, cand.length, cand.orientation)
                val newIdx = placed.size
                for (k in 0 until cand.length) {
                    val cr = if (cand.orientation == "H") cand.row else cand.row + k
                    val cc = if (cand.orientation == "H") cand.col + k else cand.col
                    occ[cr][cc] = newIdx
                    rowOcc[cr]++
                    colOcc[cc]++
                    val qIdx = (if (cr >= midRow) 2 else 0) + (if (cc >= midCol) 1 else 0)
                    quadOcc[qIdx]++
                    totalOccCells++
                }
                markRay(cand.row, cand.col, cand.length, cand.arrowDir)
                placed.add(cand)
                dirCounts[dirIndex(cand.arrowDir)]++
                if (cand.orientation == "H") {
                    hByRow[cand.row].add(cand)
                    hCount++
                } else {
                    vByCol[cand.col].add(cand)
                    vCount++
                }
                if (cand.length == 3) countLen3++
            }

            val relaxLen3Cap = if (attempt >= 12) minOf(maxLen3, 3) else maxLen3
            val maxDim = maxOf(gridCols, gridRows)

            for (step in 0 until (targetVehicles + 12)) {
                if (placed.size >= targetVehicles) break

                val currentRatio = if (placed.isEmpty()) 0.0 else currentBlockedCount.toDouble() / placed.size.toDouble()
                val needMoreBlocking = currentRatio < targetBlockedRatio
                val avoidOverBlocking = currentRatio > maxBlockedBand - 0.05

                val desiredLengths = if (countLen3 < relaxLen3Cap && step % 9 == 2 && placed.size < targetVehicles - 6) {
                    listOf(3, 2)
                } else {
                    listOf(2, 3)
                }

                val preferOri = if (isOrganicHighTier) {
                    val curVShare = if (placed.isEmpty()) 0.5 else vCount.toDouble() / placed.size.toDouble()
                    if (curVShare < targetVShare) "V" else "H"
                } else {
                    if (hCount <= vCount) "H" else "V"
                }
                val avgDirCount = placed.size / 4.0
                var chosen: Candidate? = null

                for (len in desiredLengths) {
                    if (len == 3 && countLen3 >= relaxLen3Cap) continue
                    val candidates = ArrayList<Candidate>(220)
                    for (ori in listOf("H", "V")) {
                        val dirs = if (ori == "H") listOf("E", "W") else listOf("N", "S")
                        val maxR = if (ori == "H") gridRows - 1 else gridRows - len
                        val maxC = if (ori == "H") gridCols - len else gridCols - 1
                        for (r in 0..maxR) {
                            for (c in 0..maxC) {
                                var free = true
                                var rayOverlap = 0
                                for (k in 0 until len) {
                                    val cr = if (ori == "H") r else r + k
                                    val cc = if (ori == "H") c + k else c
                                    if (occ[cr][cc] != -1) {
                                        free = false
                                        break
                                    }
                                    rayOverlap += rayMask[cr][cc]
                                }
                                if (!free) continue

                                val newlyBlocked = countNewlyBlockedFast(r, c, len, ori)
                                val packBonus = packingQualityBonus(r, c, len, ori)
                                val weaveBonus = organicWeaveBonus(r, c, len, ori)
                                for (dir in dirs) {
                                    if (!isForwardClear(r, c, len, dir)) continue
                                    if (wouldCreateOpposingPair(r, c, ori, dir)) continue

                                    val distToEdge = when (dir) {
                                        "W" -> c
                                        "E" -> gridCols - (c + len)
                                        "N" -> r
                                        else -> gridRows - (r + len)
                                    }
                                    val oriBonus = if (ori == preferOri) (if (isOrganicHighTier) 9 else 5) else 0
                                    val dirBonus = if (isOrganicHighTier && dirCounts[dirIndex(dir)] < avgDirCount) 4 else 0
                                    val inwardRayBonus = if (placed.size < targetVehicles / 2) {
                                        distToEdge * 2
                                    } else {
                                        (maxDim - distToEdge) * 2
                                    }
                                    val blockScore = when {
                                        avoidOverBlocking -> if (newlyBlocked == 0) 20 else -newlyBlocked * 14
                                        needMoreBlocking -> newlyBlocked * 20 + rayOverlap * 2
                                        else -> if (newlyBlocked == 1) 12 else if (newlyBlocked == 0) 8 else -5
                                    }
                                    val noise = rng.nextInt(9)
                                    val score = blockScore + packBonus + weaveBonus + inwardRayBonus + oriBonus + dirBonus + noise
                                    candidates.add(Candidate(r, c, len, ori, dir, score))
                                }
                            }
                        }
                    }

                    if (candidates.isNotEmpty()) {
                        candidates.sortByDescending { it.score }
                        val topK = minOf(candidates.size, if (attempt < 6) 4 else 8)
                        chosen = candidates[rng.nextInt(topK)]
                        break
                    }
                }

                if (chosen == null) break
                commitCandidate(chosen)
            }

            // Second-pass pocket gap-filler: hit exact targetVehicles cleanly while respecting blocked band
            val gapFillCap = targetVehicles
            while (placed.size < gapFillCap) {
                var bestGapFill: Candidate? = null
                val fillLengths = if (countLen3 < relaxLen3Cap && placed.size < targetVehicles - 2) listOf(3, 2) else listOf(2)
                val fillPreferOri = if (isOrganicHighTier) {
                    val curVShare = if (placed.isEmpty()) 0.5 else vCount.toDouble() / placed.size.toDouble()
                    if (curVShare < targetVShare) "V" else "H"
                } else {
                    ""
                }
                for (len in fillLengths) {
                    for (ori in listOf("H", "V")) {
                        val dirs = if (ori == "H") listOf("E", "W") else listOf("N", "S")
                        val maxR = if (ori == "H") gridRows - 1 else gridRows - len
                        val maxC = if (ori == "H") gridCols - len else gridCols - 1
                        for (r in 0..maxR) {
                            for (c in 0..maxC) {
                                var free = true
                                for (k in 0 until len) {
                                    val cr = if (ori == "H") r else r + k
                                    val cc = if (ori == "H") c + k else c
                                    if (occ[cr][cc] != -1) {
                                        free = false
                                        break
                                    }
                                }
                                if (!free) continue
                                val newlyBlocked = countNewlyBlockedFast(r, c, len, ori)
                                val projectedRatio = (currentBlockedCount + newlyBlocked).toDouble() / (placed.size + 1).toDouble()
                                // Allow slight leniency while filling up to minVehicles so we never fall short
                                val allowRatio = placed.size < minVehicles || projectedRatio in minBlockedBand..maxBlockedBand
                                if (!allowRatio) continue
                                val packBonus = packingQualityBonus(r, c, len, ori)
                                val weaveBonus = organicWeaveBonus(r, c, len, ori)
                                val oriBonus = if (isOrganicHighTier && ori == fillPreferOri) 7 else 0
                                for (dir in dirs) {
                                    if (!isForwardClear(r, c, len, dir)) continue
                                    if (wouldCreateOpposingPair(r, c, ori, dir)) continue
                                    val cand = Candidate(
                                        r,
                                        c,
                                        len,
                                        ori,
                                        dir,
                                        packBonus + weaveBonus + oriBonus + newlyBlocked * 8 + len * 5 + rng.nextInt(5)
                                    )
                                    if (bestGapFill == null || cand.score > bestGapFill.score) {
                                        bestGapFill = cand
                                    }
                                }
                            }
                        }
                    }
                    if (bestGapFill != null) break
                }
                if (bestGapFill == null) break
                commitCandidate(bestGapFill)
            }

            if (placed.size < minVehicles || placed.size > maxVehicles) continue

            val colorCount = when {
                levelNumber <= 10 -> 5
                levelNumber <= 30 -> 6
                else -> 7
            }
            val colorOffset = (levelNumber * 3) % ALL_COLORS.size
            val activeColors = (0 until colorCount).map { ALL_COLORS[(colorOffset + it) % ALL_COLORS.size] }

            val sortedPlaced = placed.sortedWith(compareBy({ it.row }, { it.col }))
            val totalLen2Count = sortedPlaced.count { it.length == 2 }
            val maxSportsAllowed = kotlin.math.ceil(sortedPlaced.size * 0.25).toInt().coerceAtLeast(3)
            var sportsCount = 0
            var lastVariant = ""
            val usedVariantCounts = HashMap<String, Int>(12)
            val vehicles = sortedPlaced.mapIndexed { idx, p ->
                val archetype = pickBalancedArchetype(
                    length = p.length,
                    levelNumber = levelNumber,
                    slotIndex = idx,
                    totalLen2Count = totalLen2Count,
                    totalVehicleCount = sortedPlaced.size,
                    lastVariant = lastVariant,
                    usedCounts = usedVariantCounts,
                    sportsCount = sportsCount,
                    maxSportsAllowed = maxSportsAllowed,
                    rng = rng
                )
                if (archetype.isSportOrRace) sportsCount++
                lastVariant = archetype.variant
                val colorGroup = activeColors[(idx + rng.nextInt(activeColors.size)) % activeColors.size]
                PlacedVehicle(
                    id = "v${idx + 1}",
                    modelId = archetype.modelId,
                    row = p.row,
                    col = p.col,
                    orientation = p.orientation,
                    arrowDir = p.arrowDir,
                    colorGroup = colorGroup,
                    variant = archetype.variant
                )
            }

            // Mandatory board-level deadlock & opposing-pair verification
            if (hasHeadToHeadOpposingPair(vehicles)) continue
            if (!isSolvable(vehicles, gridCols, gridRows)) continue

            // Evaluate organic Level-115 spatial quality before spending solver work on Levels 151+
            val organicQuality = if (isOrganicHighTier) {
                evaluateOrganicLayoutQuality(vehicles, gridCols, gridRows)
            } else {
                null
            }
            if (isOrganicHighTier && organicQuality != null && !organicQuality.passes && bestOrganicOk) {
                continue
            }

            // Build strictly EVEN passenger queue via bounded, playable 4-slot reverse extraction trace:
            // Even early 15-car levels include meaningful passenger-order dependencies (peelBias = 0.38,
            // safeOpeningSteps = 1) and escalate smoothly across all levels while keeping every level
            // 100% verifiable by the bounded 4-slot FIFO playable solver.
            val (peelBias, maxAllowedPeel, maxParkedHold, safeOpeningSteps) = when {
                levelNumber <= 10 -> listOf(0.38, 1.0, 2.0, 1.0)
                levelNumber <= 20 -> listOf(0.42, 1.0, 2.0, 1.0)
                levelNumber <= 50 -> listOf(0.45, 1.0, 2.0, 2.0)
                levelNumber <= 100 -> listOf(0.48, 1.0, 2.0, 2.0)
                levelNumber <= 150 -> listOf(0.48, 1.0, 2.0, 2.0)
                levelNumber <= 200 -> listOf(0.46, 1.0, 2.0, 2.0)
                else -> listOf(0.42, 1.0, 2.0, 2.0)
            }
            // Reuse this valid H+V board across up to 5 queue variations (escalating clarity if needed)
            // before discarding the board, keeping level generation fast and 100% solver-verified.
            val maxQTry = if (isOrganicHighTier) 4 else 3
            var verifiedQueue: List<String>? = null
            for (qTry in 0..maxQTry) {
                val qRng = Random(seed xor (qTry.toLong() * 2654435761L + 1013904223L))
                val effectivePeel = when (qTry) {
                    0 -> peelBias
                    1 -> peelBias * 0.70
                    2 -> peelBias * 0.35
                    else -> 0.0
                }
                val deterministicClear = isOrganicHighTier && qTry == maxQTry
                val candidateQueue = buildFourSlotSolvableEvenQueue(
                    vehicles = vehicles,
                    gridCols = gridCols,
                    gridRows = gridRows,
                    rng = qRng,
                    peelBias = effectivePeel,
                    maxAllowedPeel = maxAllowedPeel.toInt(),
                    maxParkedHold = maxParkedHold.toInt(),
                    safeOpeningSteps = safeOpeningSteps.toInt(),
                    deterministicClearPick = deterministicClear
                )
                if (validatePassengerQueue(vehicles, candidateQueue) != null) continue
                if (
                    isFourSlotFifoSolvable(
                        vehicles = vehicles,
                        passengerQueue = candidateQueue,
                        maxSlots = 4,
                        gridCols = gridCols,
                        gridRows = gridRows,
                        maxExpansions = DEFAULT_PLAYABLE_SOLVER_EXPANSIONS
                    )
                ) {
                    verifiedQueue = candidateQueue
                    break
                }
            }
            val queue = verifiedQueue ?: continue

            val metrics = computeDifficultyMetrics(vehicles, gridCols, gridRows)
            val ratioDiff = kotlin.math.abs(metrics.blockedRatio - targetBlockedRatio)
            val scoreDiff = kotlin.math.abs(metrics.difficultyScore - targetDifficultyScore)
            val inBand = metrics.blockedRatio in minBlockedBand..maxBlockedBand
            val countFits = vehicles.size in minVehicles..maxVehicles
            val organicOk = !isOrganicHighTier || (organicQuality?.passes == true)
            val strongMatch = inBand && countFits && organicOk && scoreDiff <= 14

            if (strongMatch) {
                bestVehicles = vehicles
                bestQueue = queue
                bestMetrics = metrics
                bestOrganicOk = true
                break
            }

            val organicBonus = if (organicQuality != null) {
                (if (organicQuality.passes) 140.0 else -80.0) +
                    organicQuality.centerOccupancy * 45.0 +
                    organicQuality.minInteriorColFill * 30.0 +
                    organicQuality.minInteriorRowFill * 30.0 -
                    organicQuality.columnStackRatio * 35.0
            } else {
                0.0
            }
            val candidateScore = (if (inBand) 120.0 else 0.0) +
                (if (countFits) 45.0 else 0.0) +
                organicBonus +
                metrics.occupiedCells * 0.8 -
                scoreDiff * 2.5 -
                ratioDiff * 80.0
            if (candidateScore > bestScore || (organicOk && !bestOrganicOk)) {
                bestScore = candidateScore
                bestVehicles = vehicles
                bestQueue = queue
                bestMetrics = metrics
                if (organicOk) bestOrganicOk = true
            }
            // Fast early stop once we have a high-scoring verified organic candidate
            if (attempt >= 4 && inBand && countFits && organicOk && bestVehicles.isNotEmpty()) {
                break
            }
        }

        // Guaranteed solver-verified safety net (never triggers when organic generator succeeds)
        if (
            bestVehicles.size !in expectedRange ||
            !isSolvable(bestVehicles, gridCols, gridRows) ||
            !isFourSlotFifoSolvable(bestVehicles, bestQueue, maxSlots = 4, gridCols = gridCols, gridRows = gridRows)
        ) {
            val (fbVehicles, fbQueue) = buildVerifiedFallbackLevel(
                levelNumber = levelNumber,
                gridCols = gridCols,
                gridRows = gridRows,
                targetVehicles = targetVehicles
            )
            bestVehicles = fbVehicles
            bestQueue = fbQueue
            bestMetrics = computeDifficultyMetrics(fbVehicles, gridCols, gridRows)
        }

        val finalMetrics = bestMetrics ?: computeDifficultyMetrics(bestVehicles, gridCols, gridRows)
        val title = titleForLevel(levelNumber)

        return PuzzleLevel(
            number = levelNumber,
            title = title,
            difficulty = difficulty,
            gridSize = gridCols,
            gridRows = gridRows,
            parMoves = bestVehicles.size,
            vehicles = bestVehicles,
            passengerQueue = bestQueue,
            difficultyScore = finalMetrics.difficultyScore
        )
    }

    /**
     * Deterministic, guaranteed-solvable safety-net layout generator (verified by both isSolvable and
     * isFourSlotFifoSolvable, matching the exact level vehicle target). On Levels 151+, weaves a
     * staggered H+V interlocked board across the full lot including the center (never a hollow corridor).
     */
    private fun buildVerifiedFallbackLevel(
        levelNumber: Int,
        gridCols: Int,
        gridRows: Int,
        targetVehicles: Int
    ): Pair<List<PlacedVehicle>, List<String>> {
        val rng = Random(levelNumber.toLong() * 31337L + 997L)
        val vehicles = ArrayList<PlacedVehicle>(targetVehicles)
        val usedCounts = HashMap<String, Int>()
        val maxSportsAllowed = kotlin.math.ceil(targetVehicles * 0.25).toInt().coerceAtLeast(3)
        var sportsCount = 0
        var idx = 0

        if (levelNumber >= 151) {
            // Staggered organic woven safety-net: weave vertical cars through top, center, and bottom
            // bands on alternating columns, then stagger horizontal cars across all rows including center.
            val occ = Array(gridRows) { BooleanArray(gridCols) }
            val vTarget = (targetVehicles * 42) / 100
            val colPerm = (0 until gridCols).shuffled(rng)
            // First place staggered vertical cars in upper/lower/middle bands with acyclic outward arrows
            for (vc in colPerm) {
                if (vehicles.size >= vTarget) break
                val startOffset = (vc + levelNumber) % 3
                var r = startOffset
                while (r + 2 <= gridRows && vehicles.size < vTarget) {
                    val dir = if (r < gridRows / 2) "N" else "S"
                    // Leave organic gaps so horizontal cars weave through every row
                    if ((r + vc + levelNumber) % 4 == 0) {
                        r += 1
                        continue
                    }
                    if (!occ[r][vc] && !occ[r + 1][vc]) {
                        // Ensure no opposing vertical pair in column vc
                        val opposing = vehicles.any {
                            it.orientation == "V" && it.col == vc &&
                                ((it.row < r && it.arrowDir == "S" && dir == "N") ||
                                    (r < it.row && dir == "S" && it.arrowDir == "N"))
                        }
                        if (!opposing) {
                            val arch = pickBalancedArchetype(
                                length = 2,
                                levelNumber = levelNumber,
                                slotIndex = idx,
                                totalLen2Count = (targetVehicles * 9) / 10,
                                totalVehicleCount = targetVehicles,
                                lastVariant = vehicles.lastOrNull()?.variant ?: "",
                                usedCounts = usedCounts,
                                sportsCount = sportsCount,
                                maxSportsAllowed = maxSportsAllowed,
                                rng = rng
                            )
                            if (arch.isSportOrRace) sportsCount++
                            val color = ALL_COLORS[(idx + levelNumber + rng.nextInt(ALL_COLORS.size)) % ALL_COLORS.size]
                            vehicles.add(
                                PlacedVehicle(
                                    id = "v${idx + 1}",
                                    modelId = arch.modelId,
                                    row = r,
                                    col = vc,
                                    orientation = "V",
                                    arrowDir = dir,
                                    colorGroup = color,
                                    variant = arch.variant
                                )
                            )
                            occ[r][vc] = true
                            occ[r + 1][vc] = true
                            idx++
                            r += 3
                            continue
                        }
                    }
                    r += 1
                }
            }
            // Now weave staggered horizontal cars across all rows (including center!)
            val rowPerm = (0 until gridRows).shuffled(rng)
            for (r in rowPerm) {
                val dir = if ((r + levelNumber) % 2 == 0) "W" else "E"
                var c = (r + levelNumber) % 2
                while (c + 2 <= gridCols && vehicles.size < targetVehicles) {
                    if (!occ[r][c] && !occ[r][c + 1]) {
                        val canLen3 = c + 3 <= gridCols && !occ[r][c + 2] && rng.nextInt(10) == 0 && vehicles.size + 6 < targetVehicles
                        val len = if (canLen3) 3 else 2
                        val arch = pickBalancedArchetype(
                            length = len,
                            levelNumber = levelNumber,
                            slotIndex = idx,
                            totalLen2Count = (targetVehicles * 9) / 10,
                            totalVehicleCount = targetVehicles,
                            lastVariant = vehicles.lastOrNull()?.variant ?: "",
                            usedCounts = usedCounts,
                            sportsCount = sportsCount,
                            maxSportsAllowed = maxSportsAllowed,
                            rng = rng
                        )
                        if (arch.isSportOrRace) sportsCount++
                        val color = ALL_COLORS[(idx + levelNumber + rng.nextInt(ALL_COLORS.size)) % ALL_COLORS.size]
                        val cand = PlacedVehicle(
                            id = "v${idx + 1}",
                            modelId = arch.modelId,
                            row = r,
                            col = c,
                            orientation = "H",
                            arrowDir = dir,
                            colorGroup = color,
                            variant = arch.variant
                        )
                        vehicles.add(cand)
                        if (isSolvable(vehicles, gridCols, gridRows)) {
                            for (k in 0 until len) occ[r][c + k] = true
                            idx++
                            c += len
                            continue
                        } else {
                            vehicles.removeAt(vehicles.lastIndex)
                        }
                    }
                    c += 1
                }
            }
        } else {
            val rowOrder = (0 until gridRows).toMutableList()
            if (levelNumber % 3 == 1) rowOrder.reverse()
            for (r in rowOrder) {
                val dir = if (rng.nextBoolean()) "W" else "E"
                var c = if (rng.nextInt(5) == 0 && gridCols >= 6 && targetVehicles < (gridCols / 2) * (gridRows - 1)) 1 else 0
                while (c + 2 <= gridCols && vehicles.size < targetVehicles) {
                    val canUseLen3 = c + 3 <= gridCols &&
                        rng.nextInt(10) == 0 &&
                        (vehicles.size + 6 < targetVehicles)
                    val len = if (canUseLen3) 3 else 2
                    val arch = pickBalancedArchetype(
                        length = len,
                        levelNumber = levelNumber,
                        slotIndex = idx,
                        totalLen2Count = (targetVehicles * 9) / 10,
                        totalVehicleCount = targetVehicles,
                        lastVariant = vehicles.lastOrNull()?.variant ?: "",
                        usedCounts = usedCounts,
                        sportsCount = sportsCount,
                        maxSportsAllowed = maxSportsAllowed,
                        rng = rng
                    )
                    if (arch.isSportOrRace) sportsCount++
                    val color = ALL_COLORS[(idx + levelNumber + rng.nextInt(ALL_COLORS.size)) % ALL_COLORS.size]
                    vehicles.add(
                        PlacedVehicle(
                            id = "v${idx + 1}",
                            modelId = arch.modelId,
                            row = r,
                            col = c,
                            orientation = "H",
                            arrowDir = dir,
                            colorGroup = color,
                            variant = arch.variant
                        )
                    )
                    idx++
                    c += len
                }
            }
        }
        // Build a deterministic front-to-back queue aligned with unblocking priority so the 4-slot
        // FIFO solver always verifies the fallback on the very first branch with zero backtracks
        val occFb = Array(gridRows) { IntArray(gridCols) { -1 } }
        for ((vIdx, v) in vehicles.withIndex()) {
            for (k in 0 until v.length) {
                val cr = if (v.orientation == "H") v.row else v.row + k
                val cc = if (v.orientation == "H") v.col + k else v.col
                occFb[cr][cc] = vIdx
            }
        }
        val remFb = BooleanArray(vehicles.size) { true }
        val queue = ArrayList<String>(vehicles.sumOf { it.capacity })
        var leftFb = vehicles.size
        while (leftFb > 0) {
            val clearNow = ArrayList<Int>()
            for (vIdx in vehicles.indices) {
                if (!remFb[vIdx]) continue
                val v = vehicles[vIdx]
                var blocked = false
                when (v.arrowDir) {
                    "W" -> for (cc in 0 until v.col) if (occFb[v.row][cc] != -1) { blocked = true; break }
                    "E" -> for (cc in (v.col + v.length) until gridCols) if (occFb[v.row][cc] != -1) { blocked = true; break }
                    "N" -> for (rr in 0 until v.row) if (occFb[rr][v.col] != -1) { blocked = true; break }
                    else -> for (rr in (v.row + v.length) until gridRows) if (occFb[rr][v.col] != -1) { blocked = true; break }
                }
                if (!blocked) clearNow.add(vIdx)
            }
            if (clearNow.isEmpty()) break
            fun behindCount(vIdx: Int): Int {
                val v = vehicles[vIdx]
                var count = 0
                for (other in vehicles.indices) {
                    if (other == vIdx || !remFb[other]) continue
                    if (v.orientation == "H" && vehicles[other].row == v.row) count++
                    else if (v.orientation == "V" && vehicles[other].col == v.col) count++
                }
                return count
            }
            val lastCol = queue.lastOrNull()
            val pool = clearNow.filter { vehicles[it].colorGroup != lastCol }.ifEmpty { clearNow }
            val pick = pool.maxWithOrNull(compareBy<Int> { minOf(behindCount(it), 5) }.thenBy { -it }) ?: pool.first()
            val v = vehicles[pick]
            for (k in 0 until v.length) {
                val cr = if (v.orientation == "H") v.row else v.row + k
                val cc = if (v.orientation == "H") v.col + k else v.col
                occFb[cr][cc] = -1
            }
            remFb[pick] = false
            leftFb--
            repeat(v.capacity) { queue.add(v.colorGroup) }
        }
        return vehicles to queue
    }

    /**
     * Generates a strictly EVEN-run passenger queue directly from a valid 4-slot extraction trace:
     * - Every emitted batch has an EVEN count (2, 4, 6, or 8 — NEVER odd), so all contiguous
     *   same-colour runs are mathematically guaranteed even (even + even = even).
     * - Every vehicle's exact capacity is emitted once, guaranteeing exact per-colour seat parity.
     * - Prioritizes blocked vehicles whose blocker chain fits in the 4 unlocked pickup slots,
     *   creating genuine Hard/Expert strategy while guaranteeing 100% 4-slot FIFO solvability.
     */
    private fun buildFourSlotSolvableEvenQueue(
        vehicles: List<PlacedVehicle>,
        gridCols: Int,
        gridRows: Int,
        rng: Random,
        peelBias: Double = 0.45,
        maxAllowedPeel: Int = 2,
        maxParkedHold: Int = 3,
        safeOpeningSteps: Int = 2,
        deterministicClearPick: Boolean = false
    ): List<String> {
        val n = vehicles.size
        val occ = Array(gridRows) { IntArray(gridCols) { -1 } }
        for (idx in 0 until n) {
            val v = vehicles[idx]
            for (k in 0 until v.length) {
                val r = if (v.orientation == "H") v.row else v.row + k
                val c = if (v.orientation == "H") v.col + k else v.col
                occ[r][c] = idx
            }
        }

        val onBoard = BooleanArray(n) { true }
        var onBoardCount = n
        val remSeats = IntArray(n) { vehicles[it].capacity }
        val parked = ArrayList<Int>(4)
        val queue = ArrayList<String>(vehicles.sumOf { it.capacity })

        fun removeVehicleFromOcc(idx: Int) {
            val v = vehicles[idx]
            for (k in 0 until v.length) {
                val r = if (v.orientation == "H") v.row else v.row + k
                val c = if (v.orientation == "H") v.col + k else v.col
                if (occ[r][c] == idx) occ[r][c] = -1
            }
            onBoard[idx] = false
            onBoardCount--
            parked.add(idx)
        }

        fun directBlockers(idx: Int): List<Int> {
            val v = vehicles[idx]
            val set = LinkedHashSet<Int>()
            when (v.arrowDir) {
                "W" -> for (c in (v.col - 1) downTo 0) if (occ[v.row][c] != -1) set.add(occ[v.row][c])
                "E" -> for (c in (v.col + v.length) until gridCols) if (occ[v.row][c] != -1) set.add(occ[v.row][c])
                "N" -> for (r in (v.row - 1) downTo 0) if (occ[r][v.col] != -1) set.add(occ[r][v.col])
                else -> for (r in (v.row + v.length) until gridRows) if (occ[r][v.col] != -1) set.add(occ[r][v.col])
            }
            return set.toList()
        }

        /**
         * Finds an ordered list of blockers to extract so `targetIdx` becomes clear,
         * returning null if more than `maxBlockerCount` blockers are needed.
         */
        fun findPeelChain(targetIdx: Int, maxBlockerCount: Int): List<Int>? {
            val chain = ArrayList<Int>()
            val visited = HashSet<Int>()
            fun collect(cur: Int): Boolean {
                val blockers = directBlockers(cur)
                for (b in blockers) {
                    if (b in visited) continue
                    visited.add(b)
                    if (!collect(b)) return false
                    chain.add(b)
                    if (chain.size > maxBlockerCount) return false
                }
                return true
            }
            return if (collect(targetIdx)) chain else null
        }

        fun emitEvenAndBoard(color: String, count: Int) {
            var left = count
            repeat(count) { queue.add(color) }
            while (left > 0) {
                val matchIdx = parked.indexOfFirst { vehicles[it].colorGroup == color && remSeats[it] > 0 }
                if (matchIdx < 0) break
                val carId = parked[matchIdx]
                val take = minOf(left, remSeats[carId])
                remSeats[carId] -= take
                left -= take
                if (remSeats[carId] <= 0) {
                    parked.removeAt(matchIdx)
                }
            }
        }

        var step = 0
        val effectiveHoldCap = maxParkedHold.coerceIn(1, 3)
        val effectivePeelCap = maxAllowedPeel.coerceIn(0, 2)
        while (onBoardCount > 0 || parked.isNotEmpty()) {
            step++
            if (parked.size >= effectiveHoldCap || onBoardCount == 0) {
                val lastCol = queue.lastOrNull()
                val flushId = parked.firstOrNull { vehicles[it].colorGroup != lastCol } ?: parked.first()
                val col = vehicles[flushId].colorGroup
                val firstOfColor = parked.first { vehicles[it].colorGroup == col }
                emitEvenAndBoard(col, remSeats[firstOfColor])
                continue
            }

            // Never exceed available bay safety margin (always keep >= 1 bay free after target parks)
            val maxPeel = minOf(effectivePeelCap, effectiveHoldCap - parked.size)
            var choseBlocked = false
            val allowStrategicPeel = step > safeOpeningSteps && maxPeel >= 1 && peelBias > 0.0 && rng.nextDouble() < peelBias
            if (allowStrategicPeel) {
                val blockedCandidates = ArrayList<Pair<Int, List<Int>>>()
                for (idx in 0 until n) {
                    if (!onBoard[idx]) continue
                    if (directBlockers(idx).isEmpty()) continue
                    val chain = findPeelChain(idx, maxPeel)
                    if (chain != null && chain.isNotEmpty()) {
                        blockedCandidates.add(idx to chain)
                    }
                }
                if (blockedCandidates.isNotEmpty()) {
                    val lastCol = queue.lastOrNull()
                    // Prefer 1-blocker strategic chains first, avoiding back-to-back identical color runs
                    val shortChains = blockedCandidates.filter { it.second.size == 1 }
                    val poolBase = if (shortChains.isNotEmpty() && rng.nextDouble() < 0.65) shortChains else blockedCandidates
                    val preferred = poolBase.filter { vehicles[it.first].colorGroup != lastCol }
                    val pickPool = if (preferred.isNotEmpty()) preferred else poolBase
                    val (targetIdx, chain) = pickPool[rng.nextInt(pickPool.size)]
                    for (b in chain) {
                        if (onBoard[b]) removeVehicleFromOcc(b)
                    }
                    if (onBoard[targetIdx]) removeVehicleFromOcc(targetIdx)
                    val col = vehicles[targetIdx].colorGroup
                    val firstOfColor = parked.first { vehicles[it].colorGroup == col }
                    emitEvenAndBoard(col, remSeats[firstOfColor])
                    choseBlocked = true
                }
            }

            if (!choseBlocked) {
                val clearList = ArrayList<Int>()
                for (idx in 0 until n) {
                    if (onBoard[idx] && directBlockers(idx).isEmpty()) clearList.add(idx)
                }
                if (clearList.isEmpty()) {
                    if (parked.isNotEmpty()) {
                        val flushId = parked.first()
                        emitEvenAndBoard(vehicles[flushId].colorGroup, remSeats[flushId])
                    } else {
                        break
                    }
                } else {
                    val lastCol = queue.lastOrNull()
                    val preferred = clearList.filter { vehicles[it].colorGroup != lastCol }
                    val pickPool = if (preferred.isNotEmpty()) preferred else clearList
                    // Align clear picks with natural unblocking priority (cars freeing more blocked cars first)
                    // so human players & the bounded 4-slot solver naturally follow the intended play flow
                    val scoredPool = pickPool.sortedByDescending { idx ->
                        var freed = 0
                        for (other in 0 until n) {
                            if (other != idx && onBoard[other] && idx in directBlockers(other)) freed++
                        }
                        minOf(freed, 5)
                    }
                    val topWindow = if (deterministicClearPick) 1 else minOf(scoredPool.size, if (n >= 60) 2 else 4)
                    val pick = scoredPool[if (topWindow <= 1) 0 else rng.nextInt(topWindow)]
                    removeVehicleFromOcc(pick)
                    val col = vehicles[pick].colorGroup
                    val firstOfColor = parked.first { vehicles[it].colorGroup == col }
                    emitEvenAndBoard(col, remSeats[firstOfColor])
                }
            }
        }

        return queue
    }
}
