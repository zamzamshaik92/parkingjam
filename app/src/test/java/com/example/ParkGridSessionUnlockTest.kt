package com.example

import com.example.data.LevelProgress
import com.example.ui.ParkGridUiState
import com.example.ui.ParkGridViewModel
import com.example.ui.ParkingSlotSessionPolicy
import com.example.ui.RewardedAdOutcome
import com.example.ui.SessionUnlockSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Verifies TEMPORARY per-level parking slot unlock rules (500 coins or rewarded ad):
 * - Unlocking slot 5 or 6 applies ONLY for the current level session.
 * - Restarting the level or advancing to the next level resets unlocked slots back to 4
 *   without altering the player's coin balance or permanent progress.
 */
class ParkGridSessionUnlockTest {

    @Test
    fun coinUnlock_costs1000_preventsDoubleCharge_andLocksAgainOnLevelRestartOrNextLevel() {
        assertEquals(1000, ParkGridViewModel.UNLOCK_BAY_COST)
        var state = ParkGridUiState(
            currentLevelSessionId = 1,
            progress = LevelProgress(coins = 2200, unlockedBays = 4)
        )
        assertEquals(4, state.sessionUnlockedBays)

        // Unlock slot #5 with 1,000 coins (2200 -> 1200) for current level ONLY
        val first = ParkingSlotSessionPolicy.unlockWithCoins(
            state = state,
            expectedSessionId = 1,
            targetSlotNumber = 5
        )
        assertEquals(5, first.unlockedSlot)
        assertEquals(1000, first.coinsToPersistSpend)
        assertEquals(1200, first.updatedState.progress.coins)
        assertEquals(5, first.updatedState.sessionUnlockedBays)
        assertEquals(4, first.updatedState.progress.unlockedBays) // permanent baseline untouched
        assertEquals(1, first.updatedState.unlockedExtraParkingSlots)
        assertEquals(SessionUnlockSource.COINS, first.updatedState.sessionUnlockedSlotSources[5])
        state = first.updatedState

        // Rapid duplicate tap for slot #5 must NOT double-charge or unlock slot #6
        val duplicate = ParkingSlotSessionPolicy.unlockWithCoins(
            state = state,
            expectedSessionId = 1,
            targetSlotNumber = 5
        )
        assertNull(duplicate.unlockedSlot)
        assertEquals(0, duplicate.coinsToPersistSpend)
        assertEquals(1200, duplicate.updatedState.progress.coins)
        assertEquals(5, duplicate.updatedState.sessionUnlockedBays)
        state = duplicate.updatedState

        // Restarting level / moving to next level MUST lock temporary slot #5 again without altering coins
        val afterRestart = ParkingSlotSessionPolicy.resetSessionSlots(state)
        assertEquals(2, afterRestart.currentLevelSessionId)
        assertEquals(4, afterRestart.sessionUnlockedBays)
        assertEquals(4, afterRestart.progress.unlockedBays)
        assertEquals(0, afterRestart.unlockedExtraParkingSlots)
        assertEquals(SessionUnlockSource.NONE, afterRestart.sessionUnlockSource)
        assertTrue(afterRestart.sessionUnlockedSlotSources.isEmpty())
        assertEquals(1200, afterRestart.progress.coins)

        // Stale callback from previous session ID (1) is ignored
        val stale = ParkingSlotSessionPolicy.unlockWithCoins(
            state = afterRestart,
            expectedSessionId = 1,
            targetSlotNumber = 5
        )
        assertNull(stale.unlockedSlot)
        assertEquals(0, stale.coinsToPersistSpend)
        assertEquals(4, stale.updatedState.sessionUnlockedBays)

        // Unlocking slot #5 again on the new session costs 1,000 coins (1200 -> 200)
        val second = ParkingSlotSessionPolicy.unlockWithCoins(
            state = afterRestart,
            expectedSessionId = 2,
            targetSlotNumber = 5
        )
        assertEquals(5, second.unlockedSlot)
        assertEquals(1000, second.coinsToPersistSpend)
        assertEquals(200, second.updatedState.progress.coins)
        assertEquals(5, second.updatedState.sessionUnlockedBays)
        assertEquals(4, second.updatedState.progress.unlockedBays)
    }

    @Test
    fun coinUnlock_insufficientCoinsUnder1000_keepsSlotLocked() {
        val state = ParkGridUiState(
            currentLevelSessionId = 3,
            progress = LevelProgress(coins = 999, unlockedBays = 4)
        )
        val decision = ParkingSlotSessionPolicy.unlockWithCoins(
            state = state,
            expectedSessionId = 3,
            targetSlotNumber = 5
        )
        assertNull(decision.unlockedSlot)
        assertEquals(0, decision.coinsToPersistSpend)
        assertEquals(4, decision.updatedState.sessionUnlockedBays)
        assertEquals(4, decision.updatedState.progress.unlockedBays)
        assertEquals(999, decision.updatedState.progress.coins)
        assertTrue(decision.isBannerError)
    }

    @Test
    fun rewardedAdUnlock_onlyUnlocksOnRewardEarned_andResetsTo4OnNextLevelWithoutAffectingProgress() {
        var state = ParkGridUiState(
            currentLevelSessionId = 10,
            progress = LevelProgress(currentLevel = 7, coins = 320, unlockedBays = 4, starsByLevel = mapOf(1 to 3))
        )

        // Dismissed early -> stays locked
        val dismissed = ParkingSlotSessionPolicy.applyRewardedAdOutcome(
            state = state,
            outcome = RewardedAdOutcome.DismissedEarly,
            expectedSessionId = 10,
            targetSlotNumber = 5
        )
        assertNull(dismissed.unlockedSlot)
        assertEquals(4, dismissed.updatedState.sessionUnlockedBays)
        assertTrue(dismissed.isBannerError)

        // Failed to load -> stays locked
        val failed = ParkingSlotSessionPolicy.applyRewardedAdOutcome(
            state = dismissed.updatedState,
            outcome = RewardedAdOutcome.FailedToLoad("No fill"),
            expectedSessionId = 10,
            targetSlotNumber = 5
        )
        assertNull(failed.unlockedSlot)
        assertEquals(4, failed.updatedState.sessionUnlockedBays)
        assertTrue(failed.isBannerError)

        // RewardEarned -> temporarily unlocks slot 5 for current level without deducting coins
        val earned5 = ParkingSlotSessionPolicy.applyRewardedAdOutcome(
            state = failed.updatedState,
            outcome = RewardedAdOutcome.RewardEarned,
            expectedSessionId = 10,
            targetSlotNumber = 5
        )
        assertEquals(5, earned5.unlockedSlot)
        assertEquals(5, earned5.updatedState.sessionUnlockedBays)
        assertEquals(4, earned5.updatedState.progress.unlockedBays)
        assertEquals(SessionUnlockSource.REWARDED_AD, earned5.updatedState.sessionUnlockedSlotSources[5])
        assertEquals(320, earned5.updatedState.progress.coins)
        assertFalse(earned5.isBannerError)
        state = earned5.updatedState

        // Unlock slot 6 via RewardEarned as well
        val earned6 = ParkingSlotSessionPolicy.applyRewardedAdOutcome(
            state = state,
            outcome = RewardedAdOutcome.RewardEarned,
            expectedSessionId = 10,
            targetSlotNumber = 6
        )
        assertEquals(6, earned6.unlockedSlot)
        assertEquals(6, earned6.updatedState.sessionUnlockedBays)
        assertEquals(4, earned6.updatedState.progress.unlockedBays)
        state = earned6.updatedState

        // Cannot unlock beyond max 6 slots
        val overMax = ParkingSlotSessionPolicy.applyRewardedAdOutcome(
            state = state,
            outcome = RewardedAdOutcome.RewardEarned,
            expectedSessionId = 10,
            targetSlotNumber = 6
        )
        assertNull(overMax.unlockedSlot)
        assertEquals(6, overMax.updatedState.sessionUnlockedBays)

        // Completing level & moving to next level locks all temporary slots again,
        // while preserving coins, level, and stars!
        val nextLevelState = ParkingSlotSessionPolicy.resetSessionSlots(state)
        assertEquals(4, nextLevelState.sessionUnlockedBays)
        assertEquals(4, nextLevelState.progress.unlockedBays)
        assertEquals(0, nextLevelState.unlockedExtraParkingSlots)
        assertEquals(11, nextLevelState.currentLevelSessionId)
        assertEquals(320, nextLevelState.progress.coins)
        assertEquals(7, nextLevelState.progress.currentLevel)
        assertEquals(3, nextLevelState.progress.starsByLevel[1])
    }
}
