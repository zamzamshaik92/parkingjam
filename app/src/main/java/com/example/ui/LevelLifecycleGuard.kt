package com.example.ui

import com.example.ads.AdMobConfig
import com.example.model.PuzzleLevels

/**
 * Pure, deterministic lifecycle & progression guard enforcing strict per-level session isolation:
 * 1. Out of Space popup can ONLY trigger during active, initialized gameplay of the current level
 *    session when real moves have been made and all unlocked slots are genuinely occupied.
 *    Stale callbacks from previous levels or while loading/switching/on Homepage are strictly ignored.
 * 2. Level completion can ONLY trigger when genuine win conditions are satisfied in active gameplay
 *    (matching levelNumber + sessionId, moves > 0, totalVehicles > 0, remainingVehicles == 0,
 *    remainingPassengers == 0, departedVehicles == totalVehicles, occupiedSlots == 0).
 *    Opening/closing a level, returning to Homepage, or receiving stale WebView callbacks can NEVER
 *    falsely mark a level as completed.
 * 3. Replaying an already-completed level prevents duplicate completion coin rewards while keeping
 *    existing progress, stars, and coin balance intact.
 */
object LevelLifecycleGuard {

    data class GameStateSnapshot(
        val levelNumber: Int,
        val sessionId: Int,
        val moves: Int,
        val occupiedSlots: Int,
        val remainingVehicles: Int,
        val departedVehicles: Int,
        val remainingPassengers: Int,
        val totalVehicles: Int,
        val canUndo: Boolean,
        val isComplete: Boolean
    )

    data class GameStateTransition(
        val updatedState: ParkGridUiState,
        val ignored: Boolean = false,
        val justCompleted: Boolean = false,
        val shouldPersistCompletion: Boolean = false
    )

    fun shouldShowOutOfSpace(
        state: ParkGridUiState,
        levelNumber: Int,
        sessionId: Int,
        occupiedSlots: Int,
        unlockedBays: Int,
        hasValidBoardingMatch: Boolean = false,
        anyVehicleMoving: Boolean = false
    ): Boolean {
        if (state.showHomepage || state.isLevelLoading || !state.isLevelPrepared) return false
        if (state.isLevelComplete || state.showOutOfSpaceDialog) return false
        if (levelNumber != state.currentLevel.number) return false
        if (sessionId <= 0 || sessionId != state.currentLevelSessionId) return false
        if (state.moves <= 0) return false
        if (occupiedSlots < state.sessionUnlockedBays) return false
        if (unlockedBays != state.sessionUnlockedBays) return false
        // Never show Out of Space if any waiting passenger can still board or a vehicle is still moving/departing
        if (hasValidBoardingMatch || anyVehicleMoving) return false
        return true
    }

    fun applyLevelReady(
        state: ParkGridUiState,
        levelNumber: Int,
        sessionId: Int,
        vehicleCount: Int,
        passengerCount: Int
    ): ParkGridUiState {
        if (state.showHomepage || state.currentLevel.number != levelNumber) {
            return state
        }
        if (sessionId > 0 && sessionId != state.currentLevelSessionId) {
            return state
        }
        if (vehicleCount <= 0 || passengerCount <= 0) {
            return state.copy(
                isLevelLoading = true,
                showOutOfSpaceDialog = false,
                levelLoadError = "Some game objects failed to initialize. Tap Retry to reload."
            )
        }
        return state.copy(
            isLevelLoading = false,
            levelLoadProgress = 1.0f,
            levelLoadError = null,
            showOutOfSpaceDialog = false,
            isLevelComplete = false,
            pendingLevelCompleteInterstitialSessionId = null,
            moves = 0,
            occupiedSlots = 0,
            remainingVehicles = vehicleCount,
            totalVehicles = vehicleCount,
            remainingPassengers = passengerCount
        )
    }

    fun applyGameState(
        state: ParkGridUiState,
        snapshot: GameStateSnapshot
    ): GameStateTransition {
        // Strictly ignore callbacks when not actively playing this exact initialized level session
        if (state.showHomepage || state.isLevelLoading || !state.isLevelPrepared) {
            return GameStateTransition(updatedState = state, ignored = true)
        }
        if (snapshot.levelNumber != state.currentLevel.number) {
            return GameStateTransition(updatedState = state, ignored = true)
        }
        if (snapshot.sessionId <= 0 || snapshot.sessionId != state.currentLevelSessionId) {
            return GameStateTransition(updatedState = state, ignored = true)
        }

        // Strict genuine win-condition verification (opening/closing or empty/stale state NEVER completes a level)
        val isGenuineCompletion =
            snapshot.isComplete &&
                snapshot.moves > 0 &&
                snapshot.totalVehicles > 0 &&
                snapshot.remainingVehicles == 0 &&
                snapshot.remainingPassengers == 0 &&
                snapshot.departedVehicles >= snapshot.totalVehicles &&
                snapshot.occupiedSlots == 0

        val wasComplete = state.isLevelComplete
        val justCompleted = isGenuineCompletion && !wasComplete
        val finalComplete = wasComplete || isGenuineCompletion

        val baseState = if (justCompleted) {
            ParkingSlotSessionPolicy.resetSessionSlots(state)
        } else {
            state
        }

        val alreadyCompletedBeforeRun =
            state.levelWasAlreadyCompleted || state.progress.isLevelCompleted(state.currentLevel.number)

        val updatedProgress = if (justCompleted) {
            baseState.progress.withLevelCompleted(state.currentLevel.number)
        } else {
            baseState.progress
        }

        val slotFreedUp = snapshot.occupiedSlots < baseState.sessionUnlockedBays
        val shouldAwaitCompletionInterstitial =
            justCompleted && state.currentLevel.number >= AdMobConfig.FIRST_INTERSTITIAL_LEVEL

        val nextState = baseState.copy(
            moves = snapshot.moves.coerceAtLeast(0),
            occupiedSlots = snapshot.occupiedSlots.coerceAtLeast(0),
            remainingVehicles = snapshot.remainingVehicles.coerceAtLeast(0),
            remainingPassengers = snapshot.remainingPassengers.coerceAtLeast(0),
            totalVehicles = snapshot.totalVehicles.coerceAtLeast(0),
            canUndo = snapshot.canUndo,
            isLevelComplete = finalComplete,
            pendingLevelCompleteInterstitialSessionId = when {
                shouldAwaitCompletionInterstitial -> state.currentLevelSessionId
                justCompleted -> null
                else -> baseState.pendingLevelCompleteInterstitialSessionId
            },
            showOutOfSpaceDialog = if (finalComplete || slotFreedUp) false else baseState.showOutOfSpaceDialog,
            levelRewardMultiplier = if (justCompleted) 1 else baseState.levelRewardMultiplier,
            // Prevent duplicate completion coin rewards if an already-completed level is replayed
            levelRewardClaimed = if (justCompleted) alreadyCompletedBeforeRun else baseState.levelRewardClaimed,
            clearModeActive = if (finalComplete) false else baseState.clearModeActive,
            progress = updatedProgress
        )

        return GameStateTransition(
            updatedState = nextState,
            ignored = false,
            justCompleted = justCompleted,
            shouldPersistCompletion = justCompleted
        )
    }
}
