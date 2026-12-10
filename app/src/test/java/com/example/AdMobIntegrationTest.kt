package com.example

import com.example.ads.AdMobConfig
import com.example.ads.AdPolicyStore
import com.example.ads.InterstitialPolicyEngine
import com.example.ads.InterstitialTrigger
import com.example.ads.RewardedAdOutcomeGuard
import com.example.data.LevelProgress
import com.example.model.PuzzleLevels
import com.example.ui.LevelLifecycleGuard
import com.example.ui.ParkGridUiState
import com.example.ui.ParkingSlotSessionPolicy
import com.example.ui.RewardedAdOutcome
import com.example.ui.ShopItem
import com.example.ui.ShopPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Comprehensive verification suite for Google AdMob Interstitial & Rewarded Ads integration.
 * Covers all 12 functional, frequency, cooldown, reward verification, and SDK config requirements.
 */
class AdMobIntegrationTest {

    private class InMemoryAdPolicyStore(
        override var hasCompletedLevel3: Boolean = false
    ) : AdPolicyStore

    private fun resolveProjectFile(relativePath: String): File {
        val candidates = listOf(
            File(relativePath),
            File("app/$relativePath"),
            File("../$relativePath")
        )
        return candidates.firstOrNull { it.exists() }
            ?: error("Could not resolve project file: $relativePath (cwd=${File(".").absolutePath})")
    }

    private fun activeLevelState(
        levelNumber: Int,
        sessionId: Int,
        completedLevels: Set<Int> = emptySet()
    ): ParkGridUiState {
        val level = PuzzleLevels.byNumber(levelNumber)
        return ParkGridUiState(
            engineReady = true,
            isStartupReady = true,
            isLevelPrepared = true,
            showHomepage = false,
            isLevelLoading = false,
            currentLevel = level,
            currentLevelSessionId = sessionId,
            levelWasAlreadyCompleted = levelNumber in completedLevels,
            remainingVehicles = level.vehicles.size,
            totalVehicles = level.vehicles.size,
            remainingPassengers = level.vehicles.sumOf { it.capacity },
            progress = LevelProgress(
                currentLevel = levelNumber,
                completedLevels = completedLevels
            )
        )
    }

    private fun winningSnapshot(state: ParkGridUiState): LevelLifecycleGuard.GameStateSnapshot =
        LevelLifecycleGuard.GameStateSnapshot(
            levelNumber = state.currentLevel.number,
            sessionId = state.currentLevelSessionId,
            moves = 8,
            occupiedSlots = 0,
            remainingVehicles = 0,
            departedVehicles = state.totalVehicles,
            remainingPassengers = 0,
            totalVehicles = state.totalVehicles,
            canUndo = true,
            isComplete = true
        )

    @Test
    fun liveProductionAdMobIdsAndManifestConfigAreVerified() {
        assertEquals(
            "ca-app-pub-1854999077508423~7333637368",
            AdMobConfig.APP_ID
        )
        assertEquals(
            "ca-app-pub-1854999077508423/1268077417",
            AdMobConfig.INTERSTITIAL_AD_UNIT_ID
        )
        assertEquals(
            "ca-app-pub-1854999077508423/8483067500",
            AdMobConfig.REWARDED_AD_UNIT_ID
        )
        assertEquals(3, AdMobConfig.FIRST_INTERSTITIAL_LEVEL)

        val manifest = resolveProjectFile("src/main/AndroidManifest.xml").readText()
        assertTrue(
            "AndroidManifest must declare live production Google Mobile Ads APPLICATION_ID meta-data",
            manifest.contains("com.google.android.gms.ads.APPLICATION_ID") &&
                manifest.contains("ca-app-pub-1854999077508423~7333637368")
        )
        assertFalse(
            "AndroidManifest must NOT contain Google AdMob test App ID",
            manifest.contains("ca-app-pub-3940256099942544")
        )
        assertTrue(
            "AndroidManifest must declare INTERNET and ACCESS_NETWORK_STATE permissions",
            manifest.contains("android.permission.INTERNET") &&
                manifest.contains("android.permission.ACCESS_NETWORK_STATE")
        )

        val appGradle = resolveProjectFile("build.gradle.kts").readText()
        assertTrue(
            "app/build.gradle.kts must include Google Mobile Ads SDK dependency",
            appGradle.contains("libs.play.services.ads")
        )
    }

    @Test
    fun noInterstitialAdsAppearBeforeLevel3IsCompleted() {
        val store = InMemoryAdPolicyStore()
        val policy = InterstitialPolicyEngine(store)

        // Levels 1 & 2: Home, Restart, and even accidental Level 3 trigger before completion MUST be blocked
        assertFalse(
            "Home from Level 1 must NOT trigger interstitial",
            policy.shouldShowInterstitial(
                trigger = InterstitialTrigger.RETURN_TO_HOME_FROM_GAMEPLAY,
                isActivelyInGameplay = true,
                hasCompletedLevel3Progress = false
            )
        )
        assertFalse(
            "Restart on Level 2 must NOT trigger interstitial",
            policy.shouldShowInterstitial(
                trigger = InterstitialTrigger.RESTART_LEVEL_FROM_GAMEPLAY,
                isActivelyInGameplay = true,
                hasCompletedLevel3Progress = false
            )
        )
        assertFalse(
            "Level 1 completion trigger must NOT fire interstitial",
            policy.shouldShowInterstitial(
                trigger = InterstitialTrigger.LEVEL_COMPLETION,
                isActivelyInGameplay = true,
                hasCompletedLevel3Progress = false,
                completedLevelNumber = 1
            )
        )
        assertFalse(
            "Level 2 completion trigger must NOT fire interstitial",
            policy.shouldShowInterstitial(
                trigger = InterstitialTrigger.LEVEL_COMPLETION,
                isActivelyInGameplay = true,
                hasCompletedLevel3Progress = false,
                completedLevelNumber = 2
            )
        )

        // Completing Level 1 and Level 2 in LevelLifecycleGuard must NEVER set pendingLevelCompleteInterstitialSessionId
        val lvl1Transition = LevelLifecycleGuard.applyGameState(
            activeLevelState(levelNumber = 1, sessionId = 10),
            winningSnapshot(activeLevelState(levelNumber = 1, sessionId = 10))
        )
        assertTrue(lvl1Transition.justCompleted)
        assertNull("Level 1 completion must NOT trigger interstitial", lvl1Transition.updatedState.pendingLevelCompleteInterstitialSessionId)

        val lvl2State = activeLevelState(levelNumber = 2, sessionId = 11, completedLevels = setOf(1))
        val lvl2Transition = LevelLifecycleGuard.applyGameState(lvl2State, winningSnapshot(lvl2State))
        assertTrue(lvl2Transition.justCompleted)
        assertNull("Level 2 completion must NOT trigger interstitial", lvl2Transition.updatedState.pendingLevelCompleteInterstitialSessionId)
    }

    @Test
    fun interstitialTriggersAfterEveryLevelCompletionFromLevel3OnwardBeforePopup() {
        val store = InMemoryAdPolicyStore()
        val policy = InterstitialPolicyEngine(store)

        val levelsToVerify = listOf(3, 4, 5, 6, 7, 8, 9, 10, 11, 25, 100, 250)
        val completedSoFar = mutableSetOf(1, 2)

        for ((idx, levelNum) in levelsToVerify.withIndex()) {
            val sessionId = 30 + idx
            val state = activeLevelState(
                levelNumber = levelNum,
                sessionId = sessionId,
                completedLevels = completedSoFar.toSet()
            )
            val transition = LevelLifecycleGuard.applyGameState(state, winningSnapshot(state))

            assertTrue("Level $levelNum completion logic must succeed", transition.justCompleted)
            assertTrue("Level $levelNum completion must persist immediately", transition.shouldPersistCompletion)
            assertTrue("isLevelComplete must be true for Level $levelNum", transition.updatedState.isLevelComplete)
            assertTrue("Level $levelNum must be recorded in completedLevels", levelNum in transition.updatedState.progress.completedLevels)
            assertEquals(
                "Level $levelNum must hold LevelCompleteDialog until interstitial ad finishes",
                sessionId,
                transition.updatedState.pendingLevelCompleteInterstitialSessionId
            )

            // Duplicate completion callback for the exact same session must NOT re-trigger
            val duplicateTransition = LevelLifecycleGuard.applyGameState(
                transition.updatedState,
                winningSnapshot(state)
            )
            assertFalse(
                "Duplicate completion event in same session must not trigger a duplicate ad",
                duplicateTransition.justCompleted
            )

            assertTrue(
                "Policy must allow interstitial after completing Level $levelNum",
                policy.shouldShowInterstitial(
                    trigger = InterstitialTrigger.LEVEL_COMPLETION,
                    isActivelyInGameplay = true,
                    hasCompletedLevel3Progress = true,
                    completedLevelNumber = levelNum
                )
            )
            policy.recordInterstitialDisplayed(InterstitialTrigger.LEVEL_COMPLETION, levelNum)
            completedSoFar.add(levelNum)
        }

        // Replaying Level 3 or Level 4 in a new session must also trigger interstitial on completion
        val lvl3ReplayState = activeLevelState(levelNumber = 3, sessionId = 99, completedLevels = completedSoFar)
        val lvl3ReplayTransition = LevelLifecycleGuard.applyGameState(lvl3ReplayState, winningSnapshot(lvl3ReplayState))
        assertTrue(lvl3ReplayTransition.justCompleted)
        assertEquals(
            "Completing Level 3 again in a new session must trigger interstitial before popup",
            99,
            lvl3ReplayTransition.updatedState.pendingLevelCompleteInterstitialSessionId
        )
        assertTrue(
            policy.shouldShowInterstitial(
                trigger = InterstitialTrigger.LEVEL_COMPLETION,
                isActivelyInGameplay = true,
                hasCompletedLevel3Progress = true,
                completedLevelNumber = 3
            )
        )
    }

    @Test
    fun levels6To10ContainExactly20ValidSolvableCarsWhileNeighborTiersRemainUnchanged() {
        // Levels 1-5 remain unchanged at 15 cars each
        for (levelNum in 1..5) {
            val level = PuzzleLevels.byNumber(levelNum)
            assertEquals("Level $levelNum must stay at 15 cars", 15, level.vehicles.size)
        }

        // Levels 6-10 MUST each contain exactly 20 cars with valid placement, zero overlaps, and solvability
        for (levelNum in 6..10) {
            val level = PuzzleLevels.byNumber(levelNum)
            assertEquals("Level $levelNum must have exactly 20 cars", 20, level.vehicles.size)
            assertEquals("Level $levelNum must have 20 unique vehicle IDs", 20, level.vehicles.map { it.id }.toSet().size)
            val validation = PuzzleLevels.validateLevel(level)
            assertTrue(
                "Level $levelNum (20 cars) must pass full solvability & layout validation: ${validation.reason}",
                validation.isValid
            )

            // Verify level only completes once all 20 cars depart
            val activeState = activeLevelState(levelNumber = levelNum, sessionId = 600 + levelNum)
            val partialSnapshot = LevelLifecycleGuard.GameStateSnapshot(
                levelNumber = levelNum,
                sessionId = 600 + levelNum,
                moves = 19,
                occupiedSlots = 0,
                remainingVehicles = 1,
                departedVehicles = 19,
                remainingPassengers = 4,
                totalVehicles = 20,
                canUndo = true,
                isComplete = true
            )
            assertFalse(
                "Level $levelNum must NOT complete while 1 of 20 cars remains",
                LevelLifecycleGuard.applyGameState(activeState, partialSnapshot).justCompleted
            )
            val completeTransition = LevelLifecycleGuard.applyGameState(activeState, winningSnapshot(activeState))
            assertTrue("Level $levelNum must complete once all 20 cars depart", completeTransition.justCompleted)
            assertEquals(
                "Level $levelNum completion must trigger interstitial before popup",
                600 + levelNum,
                completeTransition.updatedState.pendingLevelCompleteInterstitialSessionId
            )
        }

        // Level 11 remains unchanged at 25 cars
        assertEquals("Level 11 must stay at 25 cars", 25, PuzzleLevels.byNumber(11).vehicles.size)
    }

    @Test
    fun homeAndRestartInterstitialsTriggerImmediatelyWithoutCooldownAndRespectGuards() {
        val store = InMemoryAdPolicyStore(hasCompletedLevel3 = true)
        val policy = InterstitialPolicyEngine(store)

        // Already on Homepage -> NEVER show interstitial
        assertFalse(
            "Home button when already on Homepage must NEVER show interstitial",
            policy.shouldShowInterstitial(
                trigger = InterstitialTrigger.RETURN_TO_HOME_FROM_GAMEPLAY,
                isActivelyInGameplay = false,
                hasCompletedLevel3Progress = true
            )
        )

        // Actively playing -> Home triggers interstitial immediately
        assertTrue(
            "Returning to Homepage while actively playing a level must trigger interstitial",
            policy.shouldShowInterstitial(
                trigger = InterstitialTrigger.RETURN_TO_HOME_FROM_GAMEPLAY,
                isActivelyInGameplay = true,
                hasCompletedLevel3Progress = true
            )
        )
        policy.recordInterstitialDisplayed(InterstitialTrigger.RETURN_TO_HOME_FROM_GAMEPLAY)

        // Immediately after with ZERO elapsed time -> Restart and Home MUST still be eligible (no 120s timer)
        assertTrue(
            "Restart immediately after a prior interstitial must be eligible with no cooldown",
            policy.shouldShowInterstitial(
                trigger = InterstitialTrigger.RESTART_LEVEL_FROM_GAMEPLAY,
                isActivelyInGameplay = true,
                hasCompletedLevel3Progress = true
            )
        )
        policy.recordInterstitialDisplayed(InterstitialTrigger.RESTART_LEVEL_FROM_GAMEPLAY)

        assertTrue(
            "Consecutive Restart immediately after prior Restart must be eligible with no cooldown",
            policy.shouldShowInterstitial(
                trigger = InterstitialTrigger.RESTART_LEVEL_FROM_GAMEPLAY,
                isActivelyInGameplay = true,
                hasCompletedLevel3Progress = true
            )
        )

        assertTrue(
            "Consecutive Home immediately after Restart must be eligible with no cooldown",
            policy.shouldShowInterstitial(
                trigger = InterstitialTrigger.RETURN_TO_HOME_FROM_GAMEPLAY,
                isActivelyInGameplay = true,
                hasCompletedLevel3Progress = true
            )
        )

        // Simultaneous ad guard must still prevent two fullscreen ads opening together
        assertFalse(
            "Never display an interstitial while another fullscreen ad is already showing",
            policy.shouldShowInterstitial(
                trigger = InterstitialTrigger.RETURN_TO_HOME_FROM_GAMEPLAY,
                isActivelyInGameplay = true,
                hasCompletedLevel3Progress = true,
                isAdCurrentlyShowing = true
            )
        )

        // Verify no 120-second cooldown constant or timer remains in AdPolicy.kt or AdManager.kt
        val adPolicyKt = resolveProjectFile("src/main/java/com/example/ads/AdPolicy.kt").readText()
        val adManagerKt = resolveProjectFile("src/main/java/com/example/ads/AdManager.kt").readText()
        assertFalse("AdPolicy must not contain 120s cooldown", adPolicyKt.contains("INTERSTITIAL_COOLDOWN_MS") || adPolicyKt.contains("lastInterstitialShownAtMs"))
        assertFalse("AdManager must not persist interstitial cooldown timestamp", adManagerKt.contains("KEY_LAST_INTERSTITIAL_MS") || adManagerKt.contains("lastInterstitialShownAtMs"))
    }

    @Test
    fun rewardedAdOutcomeGuardGrantsRewardStrictlyOnceAndOnlyOnCompletion() {
        // Case 1: Full completion + duplicate SDK callbacks -> strictly ONE RewardEarned
        val earnedOutcomes = mutableListOf<RewardedAdOutcome>()
        val earnedGuard = RewardedAdOutcomeGuard { earnedOutcomes.add(it) }
        earnedGuard.onUserEarnedReward()
        earnedGuard.onUserEarnedReward() // duplicate callback must be ignored
        earnedGuard.onAdDismissed()      // dismiss after earning must NOT double-fire
        assertEquals(1, earnedOutcomes.size)
        assertEquals(RewardedAdOutcome.RewardEarned, earnedOutcomes.first())

        // Case 2: Closed early before earning reward -> strictly DismissedEarly, 0 rewards
        val earlyOutcomes = mutableListOf<RewardedAdOutcome>()
        val earlyGuard = RewardedAdOutcomeGuard { earlyOutcomes.add(it) }
        earlyGuard.onAdDismissed()
        earlyGuard.onUserEarnedReward() // late callback after dismiss must be ignored
        assertEquals(1, earlyOutcomes.size)
        assertEquals(RewardedAdOutcome.DismissedEarly, earlyOutcomes.first())

        // Case 3: Ad failed to show -> strictly FailedToLoad with friendly retry message
        val failedOutcomes = mutableListOf<RewardedAdOutcome>()
        val failGuard = RewardedAdOutcomeGuard { failedOutcomes.add(it) }
        failGuard.onAdFailedToShow()
        failGuard.onAdDismissed()
        assertEquals(1, failedOutcomes.size)
        assertTrue(failedOutcomes.first() is RewardedAdOutcome.FailedToLoad)
        assertEquals(
            AdMobConfig.AD_UNAVAILABLE_MESSAGE,
            (failedOutcomes.first() as RewardedAdOutcome.FailedToLoad).reason
        )
    }

    @Test
    fun allRewardedAdEconomyFlowsEnforceVerifiedCompletionAndSingleGrant() {
        val baseState = activeLevelState(levelNumber = 5, sessionId = 50, completedLevels = setOf(1, 2, 3, 4))

        // 1. Extra Slot Rewarded Ad (early close & failure grant 0 slots; earned grants +1 slot for session only)
        val earlySlot = ParkingSlotSessionPolicy.applyRewardedAdOutcome(
            state = baseState,
            outcome = RewardedAdOutcome.DismissedEarly,
            expectedSessionId = 50,
            targetSlotNumber = 5
        )
        assertNull(earlySlot.unlockedSlot)
        assertEquals(4, earlySlot.updatedState.sessionUnlockedBays)

        val failSlot = ParkingSlotSessionPolicy.applyRewardedAdOutcome(
            state = baseState,
            outcome = RewardedAdOutcome.FailedToLoad(AdMobConfig.AD_UNAVAILABLE_MESSAGE),
            expectedSessionId = 50,
            targetSlotNumber = 5
        )
        assertNull(failSlot.unlockedSlot)
        assertEquals(4, failSlot.updatedState.sessionUnlockedBays)

        val earnedSlot = ParkingSlotSessionPolicy.applyRewardedAdOutcome(
            state = baseState,
            outcome = RewardedAdOutcome.RewardEarned,
            expectedSessionId = 50,
            targetSlotNumber = 5
        )
        assertEquals(5, earnedSlot.unlockedSlot)
        assertEquals(5, earnedSlot.updatedState.sessionUnlockedBays)

        // 2. Booster Rewarded Ad (+1 Undo strictly on earned, token-deduplicated)
        val boosterEarly = ShopPolicy.applyBoosterAd(baseState, ShopItem.UNDO, RewardedAdOutcome.DismissedEarly, "tok_b1")
        assertNull(boosterEarly.grantedItem)
        assertEquals(baseState.progress.undoBoosters, boosterEarly.updatedState.progress.undoBoosters)

        val boosterEarned = ShopPolicy.applyBoosterAd(baseState, ShopItem.UNDO, RewardedAdOutcome.RewardEarned, "tok_b2")
        assertEquals(ShopItem.UNDO, boosterEarned.grantedItem)
        assertEquals(baseState.progress.undoBoosters + 1, boosterEarned.updatedState.progress.undoBoosters)

        val boosterDuplicate = ShopPolicy.applyBoosterAd(boosterEarned.updatedState, ShopItem.UNDO, RewardedAdOutcome.RewardEarned, "tok_b2")
        assertNull("Duplicate booster ad token must NOT grant twice", boosterDuplicate.grantedItem)
        assertEquals(boosterEarned.updatedState.progress.undoBoosters, boosterDuplicate.updatedState.progress.undoBoosters)

        // 3. Shop Free Coins (+100 strictly on earned, token-deduplicated)
        val coinsFailed = ShopPolicy.applyFreeCoinsAd(baseState, RewardedAdOutcome.FailedToLoad(AdMobConfig.AD_UNAVAILABLE_MESSAGE), "tok_c1")
        assertEquals(0, coinsFailed.coinsAwarded)
        assertEquals(AdMobConfig.AD_UNAVAILABLE_MESSAGE, coinsFailed.errorMessage)

        val coinsEarned = ShopPolicy.applyFreeCoinsAd(baseState, RewardedAdOutcome.RewardEarned, "tok_c2")
        assertEquals(100, coinsEarned.coinsAwarded)
        assertEquals(baseState.progress.coins + 100, coinsEarned.updatedState.progress.coins)

        val coinsDup = ShopPolicy.applyFreeCoinsAd(coinsEarned.updatedState, RewardedAdOutcome.RewardEarned, "tok_c2")
        assertEquals(0, coinsDup.coinsAwarded)

        // 4. Level Complete 5x Multiplier strictly on earned
        val completedState = LevelLifecycleGuard.applyGameState(baseState, winningSnapshot(baseState)).updatedState
        val mulEarly = ShopPolicy.applyLevelMultiplierAd(completedState, RewardedAdOutcome.DismissedEarly, "tok_m1")
        assertFalse(mulEarly.multiplierIncreased)
        assertEquals(1, mulEarly.newMultiplier)

        val mulEarned = ShopPolicy.applyLevelMultiplierAd(completedState, RewardedAdOutcome.RewardEarned, "tok_m2")
        assertTrue(mulEarned.multiplierIncreased)
        assertEquals(5, mulEarned.newMultiplier)
        assertEquals(50, mulEarned.totalRewardCoins)
    }

    @Test
    fun noSimulatedRewardedAdCountdownsRemainAndAdManagerIsWired() {
        val mainKt = resolveProjectFile("src/main/java/com/example/MainActivity.kt").readText()
        val overlaysKt = resolveProjectFile("src/main/java/com/example/ui/components/OverlaySheets.kt").readText()
        val boosterKt = resolveProjectFile("src/main/java/com/example/ui/components/BoosterPopupDialog.kt").readText()
        val hudKt = resolveProjectFile("src/main/java/com/example/ui/components/HudComponents.kt").readText()
        val shopKt = resolveProjectFile("src/main/java/com/example/ui/components/ShopScreen.kt").readText()
        val adManagerKt = resolveProjectFile("src/main/java/com/example/ads/AdManager.kt").readText()

        // Verify AdManager uses official MobileAds SDK APIs and live production Ad Unit IDs (zero test IDs)
        assertTrue(adManagerKt.contains("MobileAds.initialize("))
        assertTrue(adManagerKt.contains("InterstitialAd.load("))
        assertTrue(adManagerKt.contains("RewardedAd.load("))
        assertTrue(adManagerKt.contains("onAdShowedFullScreenContent()"))
        assertTrue(adManagerKt.contains("AdMobConfig.INTERSTITIAL_AD_UNIT_ID"))
        assertTrue(adManagerKt.contains("AdMobConfig.REWARDED_AD_UNIT_ID"))
        assertFalse(adManagerKt.contains("ca-app-pub-3940256099942544"))
        val adPolicyKt = resolveProjectFile("src/main/java/com/example/ads/AdPolicy.kt").readText()
        assertFalse(adPolicyKt.contains("ca-app-pub-3940256099942544"))

        // Verify MainActivity wires AdManager into init, Level 3+ completion, Home, Restart, and all 5 Rewarded flows
        assertTrue(mainKt.contains("adManager = AdManager.getInstance(applicationContext)"))
        assertTrue(mainKt.contains("adManager.initialize()"))
        assertTrue(mainKt.contains("InterstitialTrigger.LEVEL_COMPLETION"))
        assertTrue(mainKt.contains("InterstitialTrigger.RETURN_TO_HOME_FROM_GAMEPLAY"))
        assertTrue(mainKt.contains("InterstitialTrigger.RESTART_LEVEL_FROM_GAMEPLAY"))
        assertTrue(mainKt.contains("state.pendingLevelCompleteInterstitialSessionId == null"))
        assertTrue(mainKt.contains("adManager.showRewardedAd(activity)"))

        // Verify NO fake 3-second countdown loops remain in any UI component
        for ((name, src) in listOf(
            "OverlaySheets.kt" to overlaysKt,
            "BoosterPopupDialog.kt" to boosterKt,
            "HudComponents.kt" to hudKt,
            "ShopScreen.kt" to shopKt
        )) {
            assertFalse(
                "$name must NOT contain simulated 3-second rewarded ad countdown",
                src.contains("adSecondsRemaining") || src.contains("isWatchingRewardedAd") || src.contains("isWatchingAd")
            )
        }
    }
}
