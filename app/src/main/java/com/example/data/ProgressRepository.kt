package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.PuzzleLevels
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.Calendar

private val Context.parkGridDataStore by preferencesDataStore(name = "parkgrid_prefs")

data class DailyRewardTier(
    val day: Int,
    val coins: Int,
    val undoBoosters: Int = 0,
    val clearBoosters: Int = 0,
    val sortBoosters: Int = 0
) {
    val bonusLabel: String?
        get() = when {
            undoBoosters > 0 -> "+ $undoBoosters Undo"
            clearBoosters > 0 -> "+ $clearBoosters Clear"
            sortBoosters > 0 -> "+ $sortBoosters Sort"
            else -> null
        }

    val label: String
        get() = buildString {
            append("+$coins Coins")
            if (undoBoosters > 0) append(" + $undoBoosters Undo")
            if (clearBoosters > 0) append(" + $clearBoosters Clear")
            if (sortBoosters > 0) append(" + $sortBoosters Sort")
        }
}

data class LevelProgress(
    val currentLevel: Int = 1,
    val highestUnlockedLevel: Int = 1,
    val coins: Int = DEFAULT_COINS,
    val unlockedBays: Int = 4,
    val undoBoosters: Int = DEFAULT_UNDO_BOOSTERS,
    val clearBoosters: Int = DEFAULT_CLEAR_BOOSTERS,
    val sortBoosters: Int = DEFAULT_SORT_BOOSTERS,
    val completedLevels: Set<Int> = emptySet(),
    val starsByLevel: Map<Int, Int> = emptyMap(),
    val bestMovesByLevel: Map<Int, Int> = emptyMap(),
    val lastDailyClaimDay: Long = -1L,
    val dailyStreak: Int = 0,
    val soundEnabled: Boolean = true,
    val musicEnabled: Boolean = true,
    val vibrationEnabled: Boolean = true
) {
    fun isDailyBonusAvailable(todayDayIndex: Long = currentLocalDayIndex()): Boolean =
        lastDailyClaimDay < todayDayIndex

    fun nextDailyRewardDay(todayDayIndex: Long = currentLocalDayIndex()): Int {
        if (!isDailyBonusAvailable(todayDayIndex)) {
            return dailyStreak.coerceIn(1, 7)
        }
        return if (lastDailyClaimDay == todayDayIndex - 1L) {
            (dailyStreak % 7) + 1
        } else {
            1
        }
    }

    /**
     * Pure domain transition for claiming today's Daily Bonus strictly once per local day.
     * Credits coins plus any Undo, Clear, or Sort boosters into the player's existing inventory,
     * advances consecutive daily streak, and wraps/resets the 7-day cycle cleanly.
     * Returns null if today's reward has already been claimed.
     */
    fun applyDailyBonusClaim(
        todayDayIndex: Long = currentLocalDayIndex()
    ): Pair<LevelProgress, DailyRewardTier>? {
        if (!isDailyBonusAvailable(todayDayIndex)) return null
        val nextDay = nextDailyRewardDay(todayDayIndex)
        val tier = DAILY_REWARDS[(nextDay - 1).coerceIn(0, 6)]
        val updated = copy(
            coins = coins + tier.coins,
            undoBoosters = undoBoosters + tier.undoBoosters,
            clearBoosters = clearBoosters + tier.clearBoosters,
            sortBoosters = sortBoosters + tier.sortBoosters,
            lastDailyClaimDay = todayDayIndex,
            dailyStreak = nextDay
        )
        return updated to tier
    }

    /**
     * Effective unlocked frontier derived from both persisted highestUnlockedLevel and completed levels.
     * Fresh players start at Level 1; completing level N automatically unlocks level N + 1 (capped at TOTAL_LEVELS).
     */
    fun effectiveHighestUnlockedLevel(): Int {
        val allCompleted = completedLevels + starsByLevel.filterValues { it > 0 }.keys
        val nextAfterHighestCompleted = ((allCompleted.maxOrNull() ?: 0) + 1)
            .coerceIn(1, PuzzleLevels.TOTAL_LEVELS)
        return maxOf(
            highestUnlockedLevel.coerceIn(1, PuzzleLevels.TOTAL_LEVELS),
            nextAfterHighestCompleted
        )
    }

    fun isLevelUnlocked(levelNumber: Int): Boolean {
        if (levelNumber !in 1..PuzzleLevels.TOTAL_LEVELS) return false
        return levelNumber <= effectiveHighestUnlockedLevel() || isLevelCompleted(levelNumber)
    }

    fun isLevelCompleted(levelNumber: Int): Boolean =
        levelNumber in completedLevels || (starsByLevel[levelNumber] ?: 0) > 0

    fun currentPlayableLevel(): Int {
        val frontier = effectiveHighestUnlockedLevel()
        for (level in 1..frontier) {
            if (!isLevelCompleted(level)) return level
        }
        return frontier
    }

    /**
     * Pure domain transition applied when a level is genuinely completed:
     * marks the level completed, unlocks the next sequential level (without regressing on replay),
     * and sets the active playable level to the newly unlocked frontier.
     */
    fun withLevelCompleted(levelNumber: Int): LevelProgress {
        val clamped = levelNumber.coerceIn(1, PuzzleLevels.TOTAL_LEVELS)
        val updatedCompleted = completedLevels + clamped
        val unlockedAfterThis = (clamped + 1).coerceAtMost(PuzzleLevels.TOTAL_LEVELS)
        val newHighestUnlocked = maxOf(
            effectiveHighestUnlockedLevel(),
            unlockedAfterThis
        ).coerceIn(1, PuzzleLevels.TOTAL_LEVELS)
        val activeLevel = (1..newHighestUnlocked)
            .firstOrNull { it !in updatedCompleted && (starsByLevel[it] ?: 0) <= 0 }
            ?: newHighestUnlocked
        return copy(
            currentLevel = activeLevel,
            highestUnlockedLevel = newHighestUnlocked,
            completedLevels = updatedCompleted
        )
    }

    companion object {
        const val DEFAULT_COINS = 0
        const val DEFAULT_UNDO_BOOSTERS = 1
        const val DEFAULT_CLEAR_BOOSTERS = 1
        const val DEFAULT_SORT_BOOSTERS = 1

        val DAILY_REWARDS: List<DailyRewardTier> = listOf(
            DailyRewardTier(day = 1, coins = 10),
            DailyRewardTier(day = 2, coins = 20),
            DailyRewardTier(day = 3, coins = 30, undoBoosters = 2),
            DailyRewardTier(day = 4, coins = 40),
            DailyRewardTier(day = 5, coins = 50, clearBoosters = 1),
            DailyRewardTier(day = 6, coins = 60),
            DailyRewardTier(day = 7, coins = 100, sortBoosters = 1)
        )

        fun currentLocalDayIndex(): Long {
            val cal = Calendar.getInstance()
            val year = cal.get(Calendar.YEAR).toLong()
            val dayOfYear = cal.get(Calendar.DAY_OF_YEAR).toLong()
            return year * 400L + dayOfYear
        }
    }
}

class ProgressRepository(private val context: Context) {
    private val keyCurrentLevel = intPreferencesKey("current_level")
    private val keyHighestUnlocked = intPreferencesKey("highest_unlocked_level")
    private val keyHighestUnlockedV2 = intPreferencesKey("highest_unlocked_level_v2")
    private val keyCoins = intPreferencesKey("coins")
    private val keyUnlockedBays = intPreferencesKey("unlocked_bays_permanent_v1")
    private val keyUndoBoosters = intPreferencesKey("undo_boosters")
    private val keyClearBoosters = intPreferencesKey("clear_boosters")
    private val keySortBoosters = intPreferencesKey("sort_boosters")
    private val keyBoosterSchema = intPreferencesKey("booster_default_schema_v2")
    private val keyStarsSerialized = stringPreferencesKey("stars_by_level_v2")
    private val keyBestMovesSerialized = stringPreferencesKey("best_moves_by_level_v2")
    private val keyLastDailyClaimDay = longPreferencesKey("last_daily_claim_day")
    private val keyDailyStreak = intPreferencesKey("daily_streak")
    private val keySoundEnabled = booleanPreferencesKey("sound_enabled")
    private val keyMusicEnabled = booleanPreferencesKey("music_enabled")
    private val keyVibrationEnabled = booleanPreferencesKey("vibration_enabled")

    // Legacy keys from earlier 8-level schema for seamless upgrade preservation
    private fun legacyStarsKey(level: Int) = intPreferencesKey("stars_level_$level")
    private fun legacyBestMovesKey(level: Int) = intPreferencesKey("best_moves_level_$level")

    private fun parseIntMap(raw: String?): MutableMap<Int, Int> {
        val out = mutableMapOf<Int, Int>()
        if (raw.isNullOrBlank()) return out
        raw.split(',').forEach { entry ->
            val parts = entry.split(':')
            if (parts.size == 2) {
                val k = parts[0].toIntOrNull()
                val v = parts[1].toIntOrNull()
                if (k != null && v != null && k in 1..PuzzleLevels.TOTAL_LEVELS) {
                    out[k] = v
                }
            }
        }
        return out
    }

    private fun serializeIntMap(map: Map<Int, Int>): String =
        map.entries.sortedBy { it.key }.joinToString(",") { "${it.key}:${it.value}" }

    val progressFlow: Flow<LevelProgress> = context.parkGridDataStore.data.map { prefs ->
        val maxLevels = PuzzleLevels.TOTAL_LEVELS
        val stars = parseIntMap(prefs[keyStarsSerialized])
        val bestMoves = parseIntMap(prefs[keyBestMovesSerialized])

        // Merge any legacy 1..8 progress transparently
        for (lvl in 1..8) {
            prefs[legacyStarsKey(lvl)]?.let { s ->
                if (s > (stars[lvl] ?: 0)) stars[lvl] = s
            }
            prefs[legacyBestMovesKey(lvl)]?.let { m ->
                val cur = bestMoves[lvl]
                if (cur == null || m < cur) bestMoves[lvl] = m
            }
        }

        val completed = stars.filterValues { it > 0 }.keys
        val derivedHighestUnlocked = ((completed.maxOrNull() ?: 0) + 1).coerceIn(1, maxLevels)
        val storedHighestUnlocked = prefs[keyHighestUnlockedV2]?.coerceIn(1, maxLevels) ?: 1
        val highestUnlocked = maxOf(storedHighestUnlocked, derivedHighestUnlocked).coerceIn(1, maxLevels)
        val firstUncompleted = (1..highestUnlocked).firstOrNull { it !in completed } ?: highestUnlocked
        val current = (prefs[keyCurrentLevel] ?: firstUncompleted).coerceIn(1, highestUnlocked)

        val hasV2Boosters = (prefs[keyBoosterSchema] ?: 0) >= 2
        val undoVal = if (hasV2Boosters) {
            (prefs[keyUndoBoosters] ?: LevelProgress.DEFAULT_UNDO_BOOSTERS).coerceAtLeast(0)
        } else {
            LevelProgress.DEFAULT_UNDO_BOOSTERS
        }
        val clearVal = if (hasV2Boosters) {
            (prefs[keyClearBoosters] ?: LevelProgress.DEFAULT_CLEAR_BOOSTERS).coerceAtLeast(0)
        } else {
            LevelProgress.DEFAULT_CLEAR_BOOSTERS
        }
        val sortVal = if (hasV2Boosters) {
            (prefs[keySortBoosters] ?: LevelProgress.DEFAULT_SORT_BOOSTERS).coerceAtLeast(0)
        } else {
            LevelProgress.DEFAULT_SORT_BOOSTERS
        }

        // Extra parking slots are strictly temporary per level session (always starts at 4).
        // Default coins (0) applies ONLY when keyCoins has never been initialized;
        // returning players preserve their exact stored coin balance, levels, stars, and boosters untouched.
        LevelProgress(
            currentLevel = current,
            highestUnlockedLevel = highestUnlocked,
            coins = prefs[keyCoins] ?: LevelProgress.DEFAULT_COINS,
            unlockedBays = 4,
            undoBoosters = undoVal,
            clearBoosters = clearVal,
            sortBoosters = sortVal,
            completedLevels = completed,
            starsByLevel = stars,
            bestMovesByLevel = bestMoves,
            lastDailyClaimDay = prefs[keyLastDailyClaimDay] ?: -1L,
            dailyStreak = (prefs[keyDailyStreak] ?: 0).coerceIn(0, 7),
            soundEnabled = prefs[keySoundEnabled] ?: true,
            musicEnabled = prefs[keyMusicEnabled] ?: true,
            vibrationEnabled = prefs[keyVibrationEnabled] ?: true
        )
    }

    suspend fun setSoundEnabled(enabled: Boolean) {
        context.parkGridDataStore.edit { prefs ->
            prefs[keySoundEnabled] = enabled
        }
    }

    suspend fun setMusicEnabled(enabled: Boolean) {
        context.parkGridDataStore.edit { prefs ->
            prefs[keyMusicEnabled] = enabled
        }
    }

    suspend fun setVibrationEnabled(enabled: Boolean) {
        context.parkGridDataStore.edit { prefs ->
            prefs[keyVibrationEnabled] = enabled
        }
    }

    suspend fun setPermanentUnlockedBays(bays: Int) {
        context.parkGridDataStore.edit { prefs ->
            val current = (prefs[keyUnlockedBays] ?: 4).coerceIn(4, 6)
            prefs[keyUnlockedBays] = maxOf(current, bays.coerceIn(4, 6))
        }
    }

    suspend fun unlockBayWithCoinsAtomic(cost: Int, targetBays: Int): Boolean {
        if (cost <= 0) return false
        var unlocked = false
        context.parkGridDataStore.edit { prefs ->
            val curCoins = prefs[keyCoins] ?: LevelProgress.DEFAULT_COINS
            val curBays = (prefs[keyUnlockedBays] ?: 4).coerceIn(4, 6)
            val clampedTarget = targetBays.coerceIn(4, 6)
            if (curCoins >= cost && clampedTarget > curBays) {
                prefs[keyCoins] = curCoins - cost
                prefs[keyUnlockedBays] = clampedTarget
                unlocked = true
            }
        }
        return unlocked
    }

    suspend fun saveCurrentLevel(level: Int) {
        context.parkGridDataStore.edit { prefs ->
            val maxLevels = PuzzleLevels.TOTAL_LEVELS
            val stars = parseIntMap(prefs[keyStarsSerialized])
            for (lvl in 1..8) {
                prefs[legacyStarsKey(lvl)]?.let { s ->
                    if (s > (stars[lvl] ?: 0)) stars[lvl] = s
                }
            }
            val completed = stars.filterValues { it > 0 }.keys
            val derivedHighestUnlocked = ((completed.maxOrNull() ?: 0) + 1).coerceIn(1, maxLevels)
            val storedHighestUnlocked = prefs[keyHighestUnlockedV2]?.coerceIn(1, maxLevels) ?: 1
            val highestUnlocked = maxOf(storedHighestUnlocked, derivedHighestUnlocked).coerceIn(1, maxLevels)
            prefs[keyCurrentLevel] = level.coerceIn(1, highestUnlocked)
        }
    }

    suspend fun updateCoins(newCoins: Int) {
        context.parkGridDataStore.edit { prefs ->
            prefs[keyCoins] = newCoins.coerceAtLeast(0)
        }
    }

    suspend fun addCoins(delta: Int) {
        context.parkGridDataStore.edit { prefs ->
            val cur = prefs[keyCoins] ?: LevelProgress.DEFAULT_COINS
            prefs[keyCoins] = (cur + delta).coerceAtLeast(0)
        }
    }

    suspend fun spendCoins(amount: Int): Boolean {
        var spent = false
        context.parkGridDataStore.edit { prefs ->
            val cur = prefs[keyCoins] ?: LevelProgress.DEFAULT_COINS
            if (cur >= amount) {
                prefs[keyCoins] = cur - amount
                spent = true
            }
        }
        return spent
    }

    /**
     * Claims today's daily reward strictly once per local calendar day.
     * Returns the claimed DailyRewardTier, or null if already claimed today.
     */
    suspend fun claimDailyBonus(todayDayIndex: Long = LevelProgress.currentLocalDayIndex()): DailyRewardTier? {
        var claimedTier: DailyRewardTier? = null
        context.parkGridDataStore.edit { prefs ->
            val lastClaim = prefs[keyLastDailyClaimDay] ?: -1L
            if (lastClaim >= todayDayIndex) {
                return@edit
            }
            val prevStreak = (prefs[keyDailyStreak] ?: 0).coerceIn(0, 7)
            val nextDay = if (lastClaim == todayDayIndex - 1L) (prevStreak % 7) + 1 else 1
            val tier = LevelProgress.DAILY_REWARDS[(nextDay - 1).coerceIn(0, 6)]

            val hasV2 = (prefs[keyBoosterSchema] ?: 0) >= 2
            val curUndo = if (hasV2) (prefs[keyUndoBoosters] ?: LevelProgress.DEFAULT_UNDO_BOOSTERS) else LevelProgress.DEFAULT_UNDO_BOOSTERS
            val curClear = if (hasV2) (prefs[keyClearBoosters] ?: LevelProgress.DEFAULT_CLEAR_BOOSTERS) else LevelProgress.DEFAULT_CLEAR_BOOSTERS
            val curSort = if (hasV2) (prefs[keySortBoosters] ?: LevelProgress.DEFAULT_SORT_BOOSTERS) else LevelProgress.DEFAULT_SORT_BOOSTERS

            prefs[keyBoosterSchema] = 2
            prefs[keyLastDailyClaimDay] = todayDayIndex
            prefs[keyDailyStreak] = nextDay
            prefs[keyCoins] = (prefs[keyCoins] ?: LevelProgress.DEFAULT_COINS) + tier.coins
            prefs[keyUndoBoosters] = curUndo + tier.undoBoosters
            prefs[keyClearBoosters] = curClear + tier.clearBoosters
            prefs[keySortBoosters] = curSort + tier.sortBoosters
            claimedTier = tier
        }
        return claimedTier
    }

    suspend fun decrementUndoBooster() {
        context.parkGridDataStore.edit { prefs ->
            val hasV2 = (prefs[keyBoosterSchema] ?: 0) >= 2
            val curUndo = if (hasV2) (prefs[keyUndoBoosters] ?: LevelProgress.DEFAULT_UNDO_BOOSTERS) else LevelProgress.DEFAULT_UNDO_BOOSTERS
            val curClear = if (hasV2) (prefs[keyClearBoosters] ?: LevelProgress.DEFAULT_CLEAR_BOOSTERS) else LevelProgress.DEFAULT_CLEAR_BOOSTERS
            val curSort = if (hasV2) (prefs[keySortBoosters] ?: LevelProgress.DEFAULT_SORT_BOOSTERS) else LevelProgress.DEFAULT_SORT_BOOSTERS
            prefs[keyBoosterSchema] = 2
            prefs[keyUndoBoosters] = (curUndo - 1).coerceAtLeast(0)
            prefs[keyClearBoosters] = curClear
            prefs[keySortBoosters] = curSort
        }
    }

    suspend fun decrementClearBooster() {
        context.parkGridDataStore.edit { prefs ->
            val hasV2 = (prefs[keyBoosterSchema] ?: 0) >= 2
            val curUndo = if (hasV2) (prefs[keyUndoBoosters] ?: LevelProgress.DEFAULT_UNDO_BOOSTERS) else LevelProgress.DEFAULT_UNDO_BOOSTERS
            val curClear = if (hasV2) (prefs[keyClearBoosters] ?: LevelProgress.DEFAULT_CLEAR_BOOSTERS) else LevelProgress.DEFAULT_CLEAR_BOOSTERS
            val curSort = if (hasV2) (prefs[keySortBoosters] ?: LevelProgress.DEFAULT_SORT_BOOSTERS) else LevelProgress.DEFAULT_SORT_BOOSTERS
            prefs[keyBoosterSchema] = 2
            prefs[keyUndoBoosters] = curUndo
            prefs[keyClearBoosters] = (curClear - 1).coerceAtLeast(0)
            prefs[keySortBoosters] = curSort
        }
    }

    suspend fun decrementSortBooster() {
        context.parkGridDataStore.edit { prefs ->
            val hasV2 = (prefs[keyBoosterSchema] ?: 0) >= 2
            val curUndo = if (hasV2) (prefs[keyUndoBoosters] ?: LevelProgress.DEFAULT_UNDO_BOOSTERS) else LevelProgress.DEFAULT_UNDO_BOOSTERS
            val curClear = if (hasV2) (prefs[keyClearBoosters] ?: LevelProgress.DEFAULT_CLEAR_BOOSTERS) else LevelProgress.DEFAULT_CLEAR_BOOSTERS
            val curSort = if (hasV2) (prefs[keySortBoosters] ?: LevelProgress.DEFAULT_SORT_BOOSTERS) else LevelProgress.DEFAULT_SORT_BOOSTERS
            prefs[keyBoosterSchema] = 2
            prefs[keyUndoBoosters] = curUndo
            prefs[keyClearBoosters] = curClear
            prefs[keySortBoosters] = (curSort - 1).coerceAtLeast(0)
        }
    }

    suspend fun addBooster(itemId: String, amount: Int = 1) {
        if (amount <= 0) return
        context.parkGridDataStore.edit { prefs ->
            val hasV2 = (prefs[keyBoosterSchema] ?: 0) >= 2
            val curUndo = if (hasV2) (prefs[keyUndoBoosters] ?: LevelProgress.DEFAULT_UNDO_BOOSTERS) else LevelProgress.DEFAULT_UNDO_BOOSTERS
            val curClear = if (hasV2) (prefs[keyClearBoosters] ?: LevelProgress.DEFAULT_CLEAR_BOOSTERS) else LevelProgress.DEFAULT_CLEAR_BOOSTERS
            val curSort = if (hasV2) (prefs[keySortBoosters] ?: LevelProgress.DEFAULT_SORT_BOOSTERS) else LevelProgress.DEFAULT_SORT_BOOSTERS
            prefs[keyBoosterSchema] = 2
            prefs[keyUndoBoosters] = if (itemId == "undo") curUndo + amount else curUndo
            prefs[keyClearBoosters] = if (itemId == "clear") curClear + amount else curClear
            prefs[keySortBoosters] = if (itemId == "sort") curSort + amount else curSort
        }
    }

    /**
     * Atomically verifies balance, deducts coins, and adds +1 consumable booster in DataStore.
     */
    suspend fun purchaseShopItem(itemId: String, cost: Int): Boolean {
        if (cost <= 0) return false
        var purchased = false
        context.parkGridDataStore.edit { prefs ->
            val curCoins = prefs[keyCoins] ?: LevelProgress.DEFAULT_COINS
            if (curCoins < cost) return@edit
            val hasV2 = (prefs[keyBoosterSchema] ?: 0) >= 2
            val curUndo = if (hasV2) (prefs[keyUndoBoosters] ?: LevelProgress.DEFAULT_UNDO_BOOSTERS) else LevelProgress.DEFAULT_UNDO_BOOSTERS
            val curClear = if (hasV2) (prefs[keyClearBoosters] ?: LevelProgress.DEFAULT_CLEAR_BOOSTERS) else LevelProgress.DEFAULT_CLEAR_BOOSTERS
            val curSort = if (hasV2) (prefs[keySortBoosters] ?: LevelProgress.DEFAULT_SORT_BOOSTERS) else LevelProgress.DEFAULT_SORT_BOOSTERS

            prefs[keyBoosterSchema] = 2
            when (itemId) {
                "undo" -> {
                    prefs[keyCoins] = curCoins - cost
                    prefs[keyUndoBoosters] = curUndo + 1
                    prefs[keyClearBoosters] = curClear
                    prefs[keySortBoosters] = curSort
                    purchased = true
                }
                "clear" -> {
                    prefs[keyCoins] = curCoins - cost
                    prefs[keyUndoBoosters] = curUndo
                    prefs[keyClearBoosters] = curClear + 1
                    prefs[keySortBoosters] = curSort
                    purchased = true
                }
                "sort" -> {
                    prefs[keyCoins] = curCoins - cost
                    prefs[keyUndoBoosters] = curUndo
                    prefs[keyClearBoosters] = curClear
                    prefs[keySortBoosters] = curSort + 1
                    purchased = true
                }
            }
        }
        return purchased
    }

    suspend fun recordCompletion(level: Int, moves: Int, parMoves: Int, rewardCoins: Int = 0) {
        val maxLevels = PuzzleLevels.TOTAL_LEVELS
        val earnedStars = when {
            moves <= parMoves -> 3
            moves <= parMoves + 3 -> 2
            else -> 1
        }
        context.parkGridDataStore.edit { prefs ->
            val stars = parseIntMap(prefs[keyStarsSerialized])
            val prevStars = stars[level] ?: 0
            if (earnedStars > prevStars) {
                stars[level] = earnedStars
            }
            prefs[keyStarsSerialized] = serializeIntMap(stars)

            val bestMoves = parseIntMap(prefs[keyBestMovesSerialized])
            val prevBest = bestMoves[level]
            if (prevBest == null || moves < prevBest) {
                bestMoves[level] = moves
            }
            prefs[keyBestMovesSerialized] = serializeIntMap(bestMoves)

            val completedAfter = stars.filterValues { it > 0 }.keys
            val derivedHighest = ((completedAfter.maxOrNull() ?: 0) + 1).coerceIn(1, maxLevels)
            val prevHighest = prefs[keyHighestUnlockedV2]?.coerceIn(1, maxLevels) ?: 1
            val nextLevel = (level + 1).coerceAtMost(maxLevels)
            val newHighestUnlocked = maxOf(prevHighest, derivedHighest, nextLevel).coerceIn(1, maxLevels)
            val activeLevel = (1..newHighestUnlocked).firstOrNull { it !in completedAfter } ?: newHighestUnlocked

            prefs[keyHighestUnlockedV2] = newHighestUnlocked
            prefs[keyHighestUnlocked] = newHighestUnlocked
            prefs[keyCurrentLevel] = activeLevel

            if (rewardCoins > 0) {
                val curCoins = prefs[keyCoins] ?: LevelProgress.DEFAULT_COINS
                prefs[keyCoins] = curCoins + rewardCoins
            }
        }
    }
}
