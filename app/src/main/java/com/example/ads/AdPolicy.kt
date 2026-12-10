package com.example.ads

import com.example.ui.RewardedAdOutcome

/**
 * Live production Google AdMob configuration constants.
 */
object AdMobConfig {
    const val APP_ID = "ca-app-pub-1854999077508423~7333637368"
    const val INTERSTITIAL_AD_UNIT_ID = "ca-app-pub-1854999077508423/1268077417"
    const val REWARDED_AD_UNIT_ID = "ca-app-pub-1854999077508423/8483067500"

    /** No interstitial ads may appear before the player completes Level 3. */
    const val FIRST_INTERSTITIAL_LEVEL = 3

    const val AD_UNAVAILABLE_MESSAGE = "Ad unavailable right now. Please try again."
    const val AD_DISMISSED_EARLY_MESSAGE = "Ad closed before completion — finish the video to earn your reward."
}

/**
 * Explicit user/progression actions eligible to trigger an interstitial advertisement.
 */
enum class InterstitialTrigger {
    /** Fires after every genuine level completion from Level 3 onward, strictly BEFORE the completion popup. */
    LEVEL_COMPLETION,

    /** Fires when returning to Homepage while actively playing a level (never when already on Homepage). */
    RETURN_TO_HOME_FROM_GAMEPLAY,

    /** Fires when restarting a level while actively playing a level. */
    RESTART_LEVEL_FROM_GAMEPLAY
}

/**
 * Minimal persistent storage interface for interstitial milestone state so [InterstitialPolicyEngine]
 * is 100% deterministic and unit-testable on the JVM without Android dependencies.
 */
interface AdPolicyStore {
    var hasCompletedLevel3: Boolean
}

/**
 * Pure, deterministic interstitial eligibility controller (no time-based cooldown).
 *
 * Rules enforced:
 * 1. Zero interstitials before Level 3 is completed (Level 1 and Level 2 never trigger interstitials).
 * 2. Starting from Level 3, EVERY successfully completed level (Level 3, 4, 5, 6, ... 250) triggers
 *    an interstitial after completion succeeds and strictly BEFORE the completion popup.
 * 3. Returning to Homepage or Restarting a level during active gameplay triggers an interstitial
 *    whenever Level 3 (or higher) has been completed (never when already on Homepage).
 * 4. Never displays an interstitial while another fullscreen ad is already showing.
 */
class InterstitialPolicyEngine(
    private val store: AdPolicyStore
) {

    fun syncLevel3Completed(completed: Boolean) {
        if (completed && !store.hasCompletedLevel3) {
            store.hasCompletedLevel3 = true
        }
    }

    fun shouldShowInterstitial(
        trigger: InterstitialTrigger,
        isActivelyInGameplay: Boolean,
        hasCompletedLevel3Progress: Boolean,
        isAdCurrentlyShowing: Boolean = false,
        completedLevelNumber: Int = 0
    ): Boolean {
        if (isAdCurrentlyShowing) return false

        val reachedInterstitialMilestone =
            hasCompletedLevel3Progress || completedLevelNumber >= AdMobConfig.FIRST_INTERSTITIAL_LEVEL
        val level3Done = store.hasCompletedLevel3 || reachedInterstitialMilestone
        if (reachedInterstitialMilestone && !store.hasCompletedLevel3) {
            store.hasCompletedLevel3 = true
        }

        return when (trigger) {
            InterstitialTrigger.LEVEL_COMPLETION -> {
                isActivelyInGameplay && completedLevelNumber >= AdMobConfig.FIRST_INTERSTITIAL_LEVEL
            }

            InterstitialTrigger.RETURN_TO_HOME_FROM_GAMEPLAY -> {
                isActivelyInGameplay && level3Done
            }

            InterstitialTrigger.RESTART_LEVEL_FROM_GAMEPLAY -> {
                isActivelyInGameplay && level3Done
            }
        }
    }

    /**
     * Records interstitial presentation state when Google AdMob confirms the interstitial
     * opened on screen.
     */
    fun recordInterstitialDisplayed(
        trigger: InterstitialTrigger,
        completedLevelNumber: Int = 0
    ) {
        if (trigger == InterstitialTrigger.LEVEL_COMPLETION &&
            completedLevelNumber >= AdMobConfig.FIRST_INTERSTITIAL_LEVEL
        ) {
            store.hasCompletedLevel3 = true
        }
    }
}

/**
 * Pure per-presentation rewarded-ad state tracker guaranteeing:
 * - Reward is delivered strictly ONCE and ONLY after AdMob confirms `onUserEarnedReward`.
 * - Closing the ad before earning the reward delivers [RewardedAdOutcome.DismissedEarly].
 * - Failing to show delivers [RewardedAdOutcome.FailedToLoad].
 * - Duplicate callbacks from the SDK can never credit a reward twice.
 */
class RewardedAdOutcomeGuard(
    private val onOutcome: (RewardedAdOutcome) -> Unit
) {
    private var rewardEarned = false
    private var outcomeDelivered = false

    fun onUserEarnedReward() {
        if (rewardEarned || outcomeDelivered) return
        rewardEarned = true
        outcomeDelivered = true
        onOutcome(RewardedAdOutcome.RewardEarned)
    }

    fun onAdDismissed() {
        if (outcomeDelivered) return
        outcomeDelivered = true
        if (rewardEarned) {
            onOutcome(RewardedAdOutcome.RewardEarned)
        } else {
            onOutcome(RewardedAdOutcome.DismissedEarly)
        }
    }

    fun onAdFailedToShow(reason: String = AdMobConfig.AD_UNAVAILABLE_MESSAGE) {
        if (outcomeDelivered) return
        outcomeDelivered = true
        onOutcome(RewardedAdOutcome.FailedToLoad(reason.ifBlank { AdMobConfig.AD_UNAVAILABLE_MESSAGE }))
    }
}
