package com.example.ui

import java.text.NumberFormat
import java.util.Locale

/**
 * Pure, deterministic state machine governing extra parking slot unlocks (Slots 5 & 6)
 * for the current level session ONLY.
 *
 * Rules:
 * - Default unlocked slots per level: 4 (Slots 1..4).
 * - Maximum unlocked slots per level: 6 (Slots 5 & 6 can be unlocked via 1,000 coins or rewarded ad).
 * - Unlocking an additional slot (1,000 coins or rewarded ad) applies ONLY to the current level session.
 * - Restarting the level, completing the level and advancing to the next level, switching levels,
 *   or returning to the homepage resets all temporary extra parking slots back to locked (4 slots),
 *   without affecting the player's coin balance or permanent progress.
 * - Guards against double-charging, unlocking beyond MAX_UNLOCKED_BAYS, and stale session callbacks.
 */
object ParkingSlotSessionPolicy {

    data class SlotUnlockDecision(
        val updatedState: ParkGridUiState,
        val unlockedSlot: Int? = null,
        val coinsToPersistSpend: Int = 0,
        val bannerMessage: String? = null,
        val isBannerError: Boolean = false
    )

    fun resetSessionSlots(state: ParkGridUiState): ParkGridUiState {
        return state.copy(
            currentLevelSessionId = state.currentLevelSessionId + 1,
            unlockedExtraParkingSlots = 0,
            sessionUnlockSource = SessionUnlockSource.NONE,
            sessionUnlockedSlotSources = emptyMap(),
            pendingUnlockTargetSlot = null,
            sessionUnlockedBays = ParkGridViewModel.DEFAULT_UNLOCKED_BAYS
        )
    }

    fun unlockWithCoins(
        state: ParkGridUiState,
        expectedSessionId: Int = state.currentLevelSessionId,
        targetSlotNumber: Int? = state.pendingUnlockTargetSlot
    ): SlotUnlockDecision {
        // Ignore stale callback from an old level session
        if (expectedSessionId != state.currentLevelSessionId) {
            return SlotUnlockDecision(updatedState = state.copy(showExtraSlotDialog = false))
        }

        val currentUnlocked = state.sessionUnlockedBays.coerceIn(
            ParkGridViewModel.DEFAULT_UNLOCKED_BAYS,
            ParkGridViewModel.MAX_UNLOCKED_BAYS
        )

        // Already at maximum 6 slots or target slot was already unlocked (prevents double-charge)
        if (currentUnlocked >= ParkGridViewModel.MAX_UNLOCKED_BAYS ||
            (targetSlotNumber != null && targetSlotNumber <= currentUnlocked)
        ) {
            return SlotUnlockDecision(
                updatedState = state.copy(
                    showExtraSlotDialog = false,
                    pendingUnlockTargetSlot = null
                )
            )
        }

        val cost = ParkGridViewModel.UNLOCK_BAY_COST
        if (state.progress.coins < cost) {
            val formattedCost = NumberFormat.getNumberInstance(Locale.US).format(cost)
            return SlotUnlockDecision(
                updatedState = state.copy(showExtraSlotDialog = false, pendingUnlockTargetSlot = null),
                bannerMessage = "Need $formattedCost coins to unlock an extra parking slot!",
                isBannerError = true
            )
        }

        val nextSlot = (currentUnlocked + 1).coerceAtMost(ParkGridViewModel.MAX_UNLOCKED_BAYS)
        val extraCount = (nextSlot - ParkGridViewModel.DEFAULT_UNLOCKED_BAYS).coerceAtLeast(0)
        val updatedCoins = (state.progress.coins - cost).coerceAtLeast(0)
        val updatedSources = state.sessionUnlockedSlotSources + (nextSlot to SessionUnlockSource.COINS)

        return SlotUnlockDecision(
            updatedState = state.copy(
                unlockedExtraParkingSlots = extraCount,
                sessionUnlockedBays = nextSlot,
                sessionUnlockSource = SessionUnlockSource.COINS,
                sessionUnlockedSlotSources = updatedSources,
                pendingUnlockTargetSlot = null,
                showExtraSlotDialog = false,
                showOutOfSpaceDialog = false,
                progress = state.progress.copy(coins = updatedCoins)
            ),
            unlockedSlot = nextSlot,
            coinsToPersistSpend = cost,
            bannerMessage = null,
            isBannerError = false
        )
    }

    fun applyRewardedAdOutcome(
        state: ParkGridUiState,
        outcome: RewardedAdOutcome,
        expectedSessionId: Int = state.currentLevelSessionId,
        targetSlotNumber: Int? = state.pendingUnlockTargetSlot
    ): SlotUnlockDecision {
        // Ignore stale callback from an old level session
        if (expectedSessionId != state.currentLevelSessionId) {
            return SlotUnlockDecision(updatedState = state.copy(showExtraSlotDialog = false))
        }

        return when (outcome) {
            RewardedAdOutcome.DismissedEarly -> SlotUnlockDecision(
                updatedState = state.copy(pendingUnlockTargetSlot = null),
                bannerMessage = "Watch the full ad to unlock the extra slot.",
                isBannerError = true
            )

            is RewardedAdOutcome.FailedToLoad -> SlotUnlockDecision(
                updatedState = state.copy(pendingUnlockTargetSlot = null),
                bannerMessage = outcome.reason,
                isBannerError = true
            )

            RewardedAdOutcome.RewardEarned -> {
                val currentUnlocked = state.sessionUnlockedBays.coerceIn(
                    ParkGridViewModel.DEFAULT_UNLOCKED_BAYS,
                    ParkGridViewModel.MAX_UNLOCKED_BAYS
                )
                if (currentUnlocked >= ParkGridViewModel.MAX_UNLOCKED_BAYS ||
                    (targetSlotNumber != null && targetSlotNumber <= currentUnlocked)
                ) {
                    return SlotUnlockDecision(
                        updatedState = state.copy(
                            showExtraSlotDialog = false,
                            pendingUnlockTargetSlot = null
                        )
                    )
                }

                val nextSlot = (currentUnlocked + 1).coerceAtMost(ParkGridViewModel.MAX_UNLOCKED_BAYS)
                val extraCount = (nextSlot - ParkGridViewModel.DEFAULT_UNLOCKED_BAYS).coerceAtLeast(0)
                val updatedSources = state.sessionUnlockedSlotSources + (nextSlot to SessionUnlockSource.REWARDED_AD)

                SlotUnlockDecision(
                    updatedState = state.copy(
                        unlockedExtraParkingSlots = extraCount,
                        sessionUnlockedBays = nextSlot,
                        sessionUnlockSource = SessionUnlockSource.REWARDED_AD,
                        sessionUnlockedSlotSources = updatedSources,
                        pendingUnlockTargetSlot = null,
                        showExtraSlotDialog = false,
                        showOutOfSpaceDialog = false
                    ),
                    unlockedSlot = nextSlot,
                    coinsToPersistSpend = 0,
                    bannerMessage = null,
                    isBannerError = false
                )
            }
        }
    }
}
