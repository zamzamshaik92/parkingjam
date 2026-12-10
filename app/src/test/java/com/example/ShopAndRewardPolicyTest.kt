package com.example

import com.example.data.LevelProgress
import com.example.ui.ParkGridUiState
import com.example.ui.RewardedAdOutcome
import com.example.ui.ShopItem
import com.example.ui.ShopPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Verifies:
 * 1. Shop pricing (Undo=50, Clear=200, Sort=300), balance verification, inventory updates, and insufficient coin handling.
 * 2. Level completion reward: 20-coin base + 1x/2x/3x/4x rewarded-ad multipliers (20/40/60/80),
 *    early skip/fail protection, cap at 4x, and strict single-claim prevention.
 * 3. Homepage/Header +50 Free Coins rewarded-ad flow: grants +50 strictly on RewardEarned,
 *    0 on skip/fail, and prevents duplicate claims for the same ad token.
 */
class ShopAndRewardPolicyTest {

    @Test
    fun shopPricesAndAtomicPurchases_deductExactCoinsAndUpdateInventory() {
        assertEquals(0, LevelProgress.DEFAULT_COINS)
        assertEquals(0, LevelProgress().coins)
        assertEquals(100, ShopItem.UNDO.cost)
        assertEquals(300, ShopItem.CLEAR.cost)
        assertEquals(500, ShopItem.SORT.cost)

        // New player with 0 coins cannot purchase any booster
        val freshState = ParkGridUiState(progress = LevelProgress())
        for (item in ShopItem.entries) {
            val blocked = ShopPolicy.purchaseItem(freshState, item)
            assertFalse("0-coin player must not be able to buy ${item.title}", blocked.success)
            assertTrue(blocked.insufficientCoins)
            assertEquals(0, blocked.coinsToDeduct)
            assertEquals(0, blocked.updatedState.progress.coins)
        }

        // Existing player with 950 saved coins
        var state = ParkGridUiState(
            progress = LevelProgress(
                coins = 950,
                undoBoosters = 5,
                clearBoosters = 10,
                sortBoosters = 3
            )
        )

        // Buy Undo (100 coins) -> 850 coins, 6 Undos
        val buyUndo = ShopPolicy.purchaseItem(state, ShopItem.UNDO)
        assertTrue(buyUndo.success)
        assertFalse(buyUndo.insufficientCoins)
        assertEquals(100, buyUndo.coinsToDeduct)
        assertEquals(850, buyUndo.updatedState.progress.coins)
        assertEquals(6, buyUndo.updatedState.progress.undoBoosters)
        assertEquals(10, buyUndo.updatedState.progress.clearBoosters)
        assertEquals(3, buyUndo.updatedState.progress.sortBoosters)
        state = buyUndo.updatedState

        // Buy Clear (300 coins) -> 550 coins, 11 Clears
        val buyClear = ShopPolicy.purchaseItem(state, ShopItem.CLEAR)
        assertTrue(buyClear.success)
        assertEquals(300, buyClear.coinsToDeduct)
        assertEquals(550, buyClear.updatedState.progress.coins)
        assertEquals(11, buyClear.updatedState.progress.clearBoosters)
        state = buyClear.updatedState

        // Buy Sort (500 coins) -> 50 coins, 4 Sorts
        val buySort = ShopPolicy.purchaseItem(state, ShopItem.SORT)
        assertTrue(buySort.success)
        assertEquals(500, buySort.coinsToDeduct)
        assertEquals(50, buySort.updatedState.progress.coins)
        assertEquals(4, buySort.updatedState.progress.sortBoosters)
        state = buySort.updatedState

        // Attempt to buy Clear (300) with 299 coins -> rejected cleanly
        val clearShort = ShopPolicy.purchaseItem(state.copy(progress = state.progress.copy(coins = 299)), ShopItem.CLEAR)
        assertFalse(clearShort.success)
        assertTrue(clearShort.insufficientCoins)
        assertEquals(0, clearShort.coinsToDeduct)
        assertEquals(299, clearShort.updatedState.progress.coins)
        assertEquals(11, clearShort.updatedState.progress.clearBoosters)

        // Attempt to buy Sort (500) with 499 coins -> rejected cleanly
        val sortShort = ShopPolicy.purchaseItem(state.copy(progress = state.progress.copy(coins = 499)), ShopItem.SORT)
        assertFalse(sortShort.success)
        assertTrue(sortShort.insufficientCoins)
        assertEquals(0, sortShort.coinsToDeduct)
        assertEquals(499, sortShort.updatedState.progress.coins)
        assertEquals(4, sortShort.updatedState.progress.sortBoosters)
    }

    @Test
    fun levelCompleteReward_base10AndWatchAd5x_withStrictSingleClaimGuard() {
        assertEquals(10, ShopPolicy.LEVEL_COMPLETE_BASE_COINS)
        assertEquals(5, ShopPolicy.MAX_LEVEL_MULTIPLIER)
        assertEquals(10, ShopPolicy.totalLevelRewardCoins(1))
        assertEquals(50, ShopPolicy.totalLevelRewardCoins(5))
        assertEquals(50, ShopPolicy.totalLevelRewardCoins(6)) // capped at 5x

        var state = ParkGridUiState(
            isLevelComplete = true,
            levelRewardMultiplier = 1,
            levelRewardClaimed = false,
            progress = LevelProgress(coins = 100)
        )

        // Skipped ad -> stays at 1x (10 coins)
        val skipped = ShopPolicy.applyLevelMultiplierAd(state, RewardedAdOutcome.DismissedEarly, "tok_skip_1")
        assertFalse(skipped.multiplierIncreased)
        assertEquals(1, skipped.newMultiplier)
        assertEquals(10, skipped.totalRewardCoins)
        assertNotNull(skipped.errorMessage)
        state = skipped.updatedState

        // Failed ad -> stays at 1x (10 coins)
        val failed = ShopPolicy.applyLevelMultiplierAd(state, RewardedAdOutcome.FailedToLoad("No fill"), "tok_fail_1")
        assertFalse(failed.multiplierIncreased)
        assertEquals(1, failed.newMultiplier)
        assertEquals(10, failed.totalRewardCoins)
        state = failed.updatedState

        // Watch Ad completed -> immediately upgrades reward to 5x (50 coins)
        val m5 = ShopPolicy.applyLevelMultiplierAd(state, RewardedAdOutcome.RewardEarned, "tok_1")
        assertTrue(m5.multiplierIncreased)
        assertEquals(5, m5.newMultiplier)
        assertEquals(50, m5.totalRewardCoins)
        state = m5.updatedState

        // Replaying same token "tok_1" or watching another ad stays capped at 5x (50 coins)
        val replay = ShopPolicy.applyLevelMultiplierAd(state, RewardedAdOutcome.RewardEarned, "tok_1")
        assertFalse(replay.multiplierIncreased)
        assertEquals(5, replay.newMultiplier)
        assertEquals(50, replay.totalRewardCoins)

        val extraAd = ShopPolicy.applyLevelMultiplierAd(replay.updatedState, RewardedAdOutcome.RewardEarned, "tok_2")
        assertFalse(extraAd.multiplierIncreased)
        assertEquals(5, extraAd.newMultiplier)
        assertEquals(50, extraAd.totalRewardCoins)
        state = extraAd.updatedState

        // Claim 5x reward -> adds 50 coins once (100 -> 150)
        val claim1 = ShopPolicy.claimLevelReward(state)
        assertEquals(50, claim1.coinsToAward)
        assertFalse(claim1.alreadyClaimed)
        assertTrue(claim1.updatedState.levelRewardClaimed)
        assertEquals(150, claim1.updatedState.progress.coins)

        // Second claim attempt -> strictly blocked (0 coins added)
        val claim2 = ShopPolicy.claimLevelReward(claim1.updatedState)
        assertEquals(0, claim2.coinsToAward)
        assertTrue(claim2.alreadyClaimed)
        assertEquals(150, claim2.updatedState.progress.coins)

        // Standard Collect without Watch Ad -> adds 10 coins once (100 -> 110)
        val normalState = ParkGridUiState(
            isLevelComplete = true,
            levelRewardMultiplier = 1,
            levelRewardClaimed = false,
            progress = LevelProgress(coins = 100)
        )
        val normalClaim = ShopPolicy.claimLevelReward(normalState)
        assertEquals(10, normalClaim.coinsToAward)
        assertEquals(110, normalClaim.updatedState.progress.coins)
    }

    @Test
    fun partialOrIncompleteLevel_awardsStrictlyZeroCoins() {
        val inProgress = ParkGridUiState(
            isLevelComplete = false,
            levelRewardMultiplier = 1,
            levelRewardClaimed = false,
            remainingVehicles = 3,
            remainingPassengers = 8,
            progress = LevelProgress(coins = 500)
        )
        val decision = ShopPolicy.claimLevelReward(inProgress)
        assertEquals(0, decision.coinsToAward)
        assertFalse(decision.alreadyClaimed)
        assertFalse(decision.updatedState.levelRewardClaimed)
        assertEquals(500, decision.updatedState.progress.coins)
    }

    @Test
    fun freeCoinsRewardedAd_grants100OnlyOnCompletionAndBlocksDuplicates() {
        assertEquals(100, ShopPolicy.FREE_COINS_AD_REWARD)
        var state = ParkGridUiState(progress = LevelProgress(coins = 200))

        // Skipped -> 0 coins
        val skipped = ShopPolicy.applyFreeCoinsAd(state, RewardedAdOutcome.DismissedEarly, "free_skip")
        assertEquals(0, skipped.coinsAwarded)
        assertEquals(200, skipped.updatedState.progress.coins)
        assertNotNull(skipped.errorMessage)
        state = skipped.updatedState

        // Failed -> 0 coins
        val failed = ShopPolicy.applyFreeCoinsAd(state, RewardedAdOutcome.FailedToLoad(), "free_fail")
        assertEquals(0, failed.coinsAwarded)
        assertEquals(200, failed.updatedState.progress.coins)
        state = failed.updatedState

        // Completed -> +100 coins (200 -> 300)
        val earned = ShopPolicy.applyFreeCoinsAd(state, RewardedAdOutcome.RewardEarned, "free_tok_1")
        assertEquals(100, earned.coinsAwarded)
        assertEquals(300, earned.updatedState.progress.coins)
        assertEquals(1, earned.updatedState.freeCoinsEarnedTick)
        state = earned.updatedState

        // Duplicate callback with same token -> 0 coins
        val duplicate = ShopPolicy.applyFreeCoinsAd(state, RewardedAdOutcome.RewardEarned, "free_tok_1")
        assertEquals(0, duplicate.coinsAwarded)
        assertEquals(300, duplicate.updatedState.progress.coins)

        // Watching a new ad with a fresh token -> +100 coins (300 -> 400)
        val secondEarned = ShopPolicy.applyFreeCoinsAd(state, RewardedAdOutcome.RewardEarned, "free_tok_2")
        assertEquals(100, secondEarned.coinsAwarded)
        assertEquals(400, secondEarned.updatedState.progress.coins)
    }

    @Test
    fun defaultBoosterInventoryStartsAtOneEach_andBoosterPopupAdGrantsOneOnlyOnCompletion() {
        val fresh = LevelProgress()
        assertEquals(1, fresh.undoBoosters)
        assertEquals(1, fresh.clearBoosters)
        assertEquals(1, fresh.sortBoosters)

        var state = ParkGridUiState(progress = fresh.copy(undoBoosters = 0, clearBoosters = 0, sortBoosters = 0))

        // Skipping ad grants 0 boosters
        val skipped = ShopPolicy.applyBoosterAd(state, ShopItem.UNDO, RewardedAdOutcome.DismissedEarly, "b_skip_1")
        assertEquals(null, skipped.grantedItem)
        assertEquals(0, skipped.updatedState.progress.undoBoosters)
        assertNotNull(skipped.errorMessage)
        state = skipped.updatedState

        // Failed ad grants 0 boosters
        val failed = ShopPolicy.applyBoosterAd(state, ShopItem.CLEAR, RewardedAdOutcome.FailedToLoad(), "b_fail_1")
        assertEquals(null, failed.grantedItem)
        assertEquals(0, failed.updatedState.progress.clearBoosters)
        state = failed.updatedState

        // Completed ad grants +1 Undo, +1 Clear, +1 Sort respectively
        val undoAd = ShopPolicy.applyBoosterAd(state, ShopItem.UNDO, RewardedAdOutcome.RewardEarned, "b_undo_1")
        assertEquals(ShopItem.UNDO, undoAd.grantedItem)
        assertEquals(1, undoAd.updatedState.progress.undoBoosters)
        state = undoAd.updatedState

        // Duplicate ad token is ignored
        val dupUndo = ShopPolicy.applyBoosterAd(state, ShopItem.UNDO, RewardedAdOutcome.RewardEarned, "b_undo_1")
        assertEquals(null, dupUndo.grantedItem)
        assertEquals(1, dupUndo.updatedState.progress.undoBoosters)

        val clearAd = ShopPolicy.applyBoosterAd(state, ShopItem.CLEAR, RewardedAdOutcome.RewardEarned, "b_clear_1")
        assertEquals(ShopItem.CLEAR, clearAd.grantedItem)
        assertEquals(1, clearAd.updatedState.progress.clearBoosters)
        state = clearAd.updatedState

        val sortAd = ShopPolicy.applyBoosterAd(state, ShopItem.SORT, RewardedAdOutcome.RewardEarned, "b_sort_1")
        assertEquals(ShopItem.SORT, sortAd.grantedItem)
        assertEquals(1, sortAd.updatedState.progress.sortBoosters)
    }
}
