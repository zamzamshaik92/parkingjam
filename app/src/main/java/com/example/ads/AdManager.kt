package com.example.ads

import android.app.Activity
import android.content.Context
import android.content.SharedPreferences
import android.os.Handler
import android.os.Looper
import android.util.Log
import com.example.ui.RewardedAdOutcome
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.atomic.AtomicBoolean

private class SharedPrefsAdPolicyStore(
    private val prefs: SharedPreferences
) : AdPolicyStore {
    override var hasCompletedLevel3: Boolean
        get() = prefs.getBoolean(KEY_HAS_COMPLETED_LEVEL_3, false)
        set(value) {
            prefs.edit().putBoolean(KEY_HAS_COMPLETED_LEVEL_3, value).apply()
        }

    companion object {
        private const val KEY_HAS_COMPLETED_LEVEL_3 = "has_completed_level_3"
    }
}

/**
 * Centralized Google AdMob manager handling:
 * - Single-shot MobileAds SDK initialization
 * - Interstitial preloading, every-level-completion gating from Level 3 onward, and Home/Restart
 *   gameplay triggers (no time-based cooldown)
 * - Rewarded ad preloading, on-demand loading with timeout, strict verified reward delivery,
 *   and duplicate-click / duplicate-reward protection
 * - Main-thread callback dispatch and leak-free Activity handling
 */
class AdManager private constructor(appContext: Context) {

    private val context: Context = appContext.applicationContext
    private val consentManager: GoogleMobileAdsConsentManager =
        GoogleMobileAdsConsentManager.getInstance(context)
    private val mainHandler = Handler(Looper.getMainLooper())
    private val sdkInitialized = AtomicBoolean(false)

    private val policyStore: AdPolicyStore = SharedPrefsAdPolicyStore(
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    )
    private val policyEngine = InterstitialPolicyEngine(policyStore)

    private var interstitialAd: InterstitialAd? = null
    private var isInterstitialLoading = false

    private var rewardedAd: RewardedAd? = null
    private var isRewardedLoading = false

    private var isFullscreenAdShowing = false
    private var isRewardedFlowInFlight = false

    private val _isAdShowing = MutableStateFlow(false)
    val isAdShowing: StateFlow<Boolean> = _isAdShowing.asStateFlow()

    private val _isLoadingRewardedAd = MutableStateFlow(false)
    val isLoadingRewardedAd: StateFlow<Boolean> = _isLoadingRewardedAd.asStateFlow()

    private var retryInterstitialRunnable: Runnable? = null
    private var retryRewardedRunnable: Runnable? = null

    /**
     * Initializes the Google Mobile Ads SDK strictly once per app process ONLY when UMP
     * confirms [GoogleMobileAdsConsentManager.canRequestAds] is true, and then preloads
     * interstitial and rewarded advertisements.
     */
    fun initialize() {
        if (!consentManager.canRequestAds) {
            return
        }
        if (!sdkInitialized.compareAndSet(false, true)) {
            runOnMain {
                preloadInterstitial()
                preloadRewarded()
            }
            return
        }
        try {
            MobileAds.initialize(context) {
                runOnMain {
                    if (consentManager.canRequestAds) {
                        preloadInterstitial()
                        preloadRewarded()
                    }
                }
            }
        } catch (t: Throwable) {
            Log.w(TAG, "MobileAds initialization failed gracefully: ${t.message}")
            sdkInitialized.set(false)
        }
    }

    fun syncLevel3Completed(completed: Boolean) {
        policyEngine.syncLevel3Completed(completed)
    }

    fun preloadInterstitial() {
        runOnMain {
            if (!consentManager.canRequestAds) return@runOnMain
            if (interstitialAd != null || isInterstitialLoading) return@runOnMain
            isInterstitialLoading = true
            retryInterstitialRunnable?.let { mainHandler.removeCallbacks(it) }
            retryInterstitialRunnable = null

            val request = AdRequest.Builder().build()
            try {
                InterstitialAd.load(
                    context,
                    AdMobConfig.INTERSTITIAL_AD_UNIT_ID,
                    request,
                    object : InterstitialAdLoadCallback() {
                        override fun onAdLoaded(ad: InterstitialAd) {
                            runOnMain {
                                isInterstitialLoading = false
                                interstitialAd = ad
                            }
                        }

                        override fun onAdFailedToLoad(loadAdError: LoadAdError) {
                            runOnMain {
                                isInterstitialLoading = false
                                interstitialAd = null
                                Log.w(TAG, "Interstitial failed to load (${loadAdError.code}): ${loadAdError.message}")
                                scheduleInterstitialRetry()
                            }
                        }
                    }
                )
            } catch (t: Throwable) {
                isInterstitialLoading = false
                interstitialAd = null
                Log.w(TAG, "Interstitial load threw gracefully: ${t.message}")
            }
        }
    }

    fun preloadRewarded() {
        runOnMain {
            if (!consentManager.canRequestAds) return@runOnMain
            if (rewardedAd != null || isRewardedLoading) return@runOnMain
            isRewardedLoading = true
            retryRewardedRunnable?.let { mainHandler.removeCallbacks(it) }
            retryRewardedRunnable = null

            val request = AdRequest.Builder().build()
            try {
                RewardedAd.load(
                    context,
                    AdMobConfig.REWARDED_AD_UNIT_ID,
                    request,
                    object : RewardedAdLoadCallback() {
                        override fun onAdLoaded(ad: RewardedAd) {
                            runOnMain {
                                isRewardedLoading = false
                                rewardedAd = ad
                            }
                        }

                        override fun onAdFailedToLoad(loadAdError: LoadAdError) {
                            runOnMain {
                                isRewardedLoading = false
                                rewardedAd = null
                                Log.w(TAG, "Rewarded ad failed to load (${loadAdError.code}): ${loadAdError.message}")
                                scheduleRewardedRetry()
                            }
                        }
                    }
                )
            } catch (t: Throwable) {
                isRewardedLoading = false
                rewardedAd = null
                Log.w(TAG, "Rewarded ad load threw gracefully: ${t.message}")
            }
        }
    }

    /**
     * Evaluates interstitial display rules (Level 3 gate, active gameplay guard, simultaneous-ad
     * guard, and loaded inventory) with no time-based cooldown, and displays an interstitial if eligible.
     *
     * Guaranteed contract: [onFinished] is invoked strictly ONCE on the main thread whether the
     * ad is displayed and dismissed, fails to show, is unavailable, or is ineligible.
     */
    fun showInterstitialIfEligible(
        activity: Activity?,
        trigger: InterstitialTrigger,
        isActivelyInGameplay: Boolean,
        hasCompletedLevel3: Boolean,
        completedLevelNumber: Int = 0,
        onFinished: () -> Unit
    ) {
        runOnMain {
            val finishedOnce = AtomicBoolean(false)
            fun complete() {
                if (finishedOnce.compareAndSet(false, true)) {
                    onFinished()
                }
            }

            if (activity == null || activity.isFinishing || activity.isDestroyed) {
                complete()
                return@runOnMain
            }

            if (!consentManager.canRequestAds) {
                complete()
                return@runOnMain
            }
            if (!sdkInitialized.get()) {
                initialize()
                complete()
                return@runOnMain
            }

            val eligible = policyEngine.shouldShowInterstitial(
                trigger = trigger,
                isActivelyInGameplay = isActivelyInGameplay,
                hasCompletedLevel3Progress = hasCompletedLevel3,
                isAdCurrentlyShowing = isFullscreenAdShowing || isRewardedFlowInFlight,
                completedLevelNumber = completedLevelNumber
            )
            if (!eligible) {
                complete()
                return@runOnMain
            }

            val loadedAd = interstitialAd
            if (loadedAd == null) {
                preloadInterstitial()
                complete()
                return@runOnMain
            }

            // Consume loaded reference immediately so it cannot be displayed twice
            interstitialAd = null
            isFullscreenAdShowing = true
            _isAdShowing.value = true

            loadedAd.fullScreenContentCallback = object : FullScreenContentCallback() {
                override fun onAdShowedFullScreenContent() {
                    runOnMain {
                        policyEngine.recordInterstitialDisplayed(trigger, completedLevelNumber)
                    }
                }

                override fun onAdDismissedFullScreenContent() {
                    runOnMain {
                        loadedAd.fullScreenContentCallback = null
                        isFullscreenAdShowing = false
                        _isAdShowing.value = false
                        preloadInterstitial()
                        complete()
                    }
                }

                override fun onAdFailedToShowFullScreenContent(adError: AdError) {
                    runOnMain {
                        loadedAd.fullScreenContentCallback = null
                        isFullscreenAdShowing = false
                        _isAdShowing.value = false
                        Log.w(TAG, "Interstitial failed to show (${adError.code}): ${adError.message}")
                        preloadInterstitial()
                        complete()
                    }
                }
            }

            try {
                loadedAd.show(activity)
            } catch (t: Throwable) {
                loadedAd.fullScreenContentCallback = null
                isFullscreenAdShowing = false
                _isAdShowing.value = false
                Log.w(TAG, "Interstitial show() threw gracefully: ${t.message}")
                preloadInterstitial()
                complete()
            }
        }
    }

    /**
     * Explicitly triggered ONLY when the player clicks a rewarded-ad button.
     * - Prevents concurrent / duplicate ad requests from rapid clicks.
     * - Shows preloaded rewarded ad immediately when available, or performs a bounded on-demand
     *   load with graceful error messaging if unavailable.
     * - Grants [RewardedAdOutcome.RewardEarned] strictly once ONLY after AdMob confirms
     *   `OnUserEarnedRewardListener`.
     */
    fun showRewardedAd(
        activity: Activity?,
        onResult: (RewardedAdOutcome) -> Unit
    ) {
        runOnMain {
            if (isFullscreenAdShowing || isRewardedFlowInFlight) {
                return@runOnMain
            }
            if (activity == null || activity.isFinishing || activity.isDestroyed) {
                onResult(RewardedAdOutcome.FailedToLoad(AdMobConfig.AD_UNAVAILABLE_MESSAGE))
                return@runOnMain
            }

            if (!consentManager.canRequestAds) {
                onResult(RewardedAdOutcome.FailedToLoad(AdMobConfig.AD_UNAVAILABLE_MESSAGE))
                return@runOnMain
            }
            if (!sdkInitialized.get()) {
                initialize()
            }

            isRewardedFlowInFlight = true
            val readyAd = rewardedAd
            if (readyAd != null) {
                rewardedAd = null
                presentRewardedAd(activity, readyAd, onResult)
                return@runOnMain
            }

            // On-demand load if preloaded inventory wasn't ready yet, with a strict timeout guard
            _isLoadingRewardedAd.value = true
            val handled = AtomicBoolean(false)
            val timeoutRunnable = Runnable {
                if (handled.compareAndSet(false, true)) {
                    _isLoadingRewardedAd.value = false
                    isRewardedFlowInFlight = false
                    preloadRewarded()
                    onResult(RewardedAdOutcome.FailedToLoad(AdMobConfig.AD_UNAVAILABLE_MESSAGE))
                }
            }
            mainHandler.postDelayed(timeoutRunnable, REWARDED_ON_DEMAND_TIMEOUT_MS)

            val request = AdRequest.Builder().build()
            try {
                RewardedAd.load(
                    context,
                    AdMobConfig.REWARDED_AD_UNIT_ID,
                    request,
                    object : RewardedAdLoadCallback() {
                        override fun onAdLoaded(ad: RewardedAd) {
                            runOnMain {
                                mainHandler.removeCallbacks(timeoutRunnable)
                                if (!handled.compareAndSet(false, true)) {
                                    // Timed out already: retain for next tap
                                    if (rewardedAd == null) {
                                        rewardedAd = ad
                                    }
                                    return@runOnMain
                                }
                                _isLoadingRewardedAd.value = false
                                if (activity.isFinishing || activity.isDestroyed) {
                                    isRewardedFlowInFlight = false
                                    if (rewardedAd == null) {
                                        rewardedAd = ad
                                    }
                                    onResult(RewardedAdOutcome.FailedToLoad(AdMobConfig.AD_UNAVAILABLE_MESSAGE))
                                    return@runOnMain
                                }
                                presentRewardedAd(activity, ad, onResult)
                            }
                        }

                        override fun onAdFailedToLoad(loadAdError: LoadAdError) {
                            runOnMain {
                                mainHandler.removeCallbacks(timeoutRunnable)
                                if (!handled.compareAndSet(false, true)) return@runOnMain
                                _isLoadingRewardedAd.value = false
                                isRewardedFlowInFlight = false
                                Log.w(TAG, "On-demand rewarded ad failed (${loadAdError.code}): ${loadAdError.message}")
                                scheduleRewardedRetry()
                                onResult(RewardedAdOutcome.FailedToLoad(AdMobConfig.AD_UNAVAILABLE_MESSAGE))
                            }
                        }
                    }
                )
            } catch (t: Throwable) {
                mainHandler.removeCallbacks(timeoutRunnable)
                if (handled.compareAndSet(false, true)) {
                    _isLoadingRewardedAd.value = false
                    isRewardedFlowInFlight = false
                    Log.w(TAG, "On-demand rewarded load threw gracefully: ${t.message}")
                    onResult(RewardedAdOutcome.FailedToLoad(AdMobConfig.AD_UNAVAILABLE_MESSAGE))
                }
            }
        }
    }

    private fun presentRewardedAd(
        activity: Activity,
        ad: RewardedAd,
        onResult: (RewardedAdOutcome) -> Unit
    ) {
        val guard = RewardedAdOutcomeGuard { outcome ->
            runOnMain { onResult(outcome) }
        }

        isFullscreenAdShowing = true
        _isAdShowing.value = true

        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdShowedFullScreenContent() {
                runOnMain {
                    isFullscreenAdShowing = true
                    _isAdShowing.value = true
                }
            }

            override fun onAdDismissedFullScreenContent() {
                runOnMain {
                    ad.fullScreenContentCallback = null
                    isFullscreenAdShowing = false
                    isRewardedFlowInFlight = false
                    _isAdShowing.value = false
                    preloadRewarded()
                    guard.onAdDismissed()
                }
            }

            override fun onAdFailedToShowFullScreenContent(adError: AdError) {
                runOnMain {
                    ad.fullScreenContentCallback = null
                    isFullscreenAdShowing = false
                    isRewardedFlowInFlight = false
                    _isAdShowing.value = false
                    Log.w(TAG, "Rewarded ad failed to show (${adError.code}): ${adError.message}")
                    preloadRewarded()
                    guard.onAdFailedToShow(AdMobConfig.AD_UNAVAILABLE_MESSAGE)
                }
            }
        }

        try {
            ad.show(activity) {
                // Strictly verified by Google AdMob SDK before crediting any in-game reward
                guard.onUserEarnedReward()
            }
        } catch (t: Throwable) {
            ad.fullScreenContentCallback = null
            isFullscreenAdShowing = false
            isRewardedFlowInFlight = false
            _isAdShowing.value = false
            Log.w(TAG, "Rewarded ad show() threw gracefully: ${t.message}")
            preloadRewarded()
            guard.onAdFailedToShow(AdMobConfig.AD_UNAVAILABLE_MESSAGE)
        }
    }

    private fun scheduleInterstitialRetry() {
        if (retryInterstitialRunnable != null) return
        val runnable = Runnable {
            retryInterstitialRunnable = null
            preloadInterstitial()
        }
        retryInterstitialRunnable = runnable
        mainHandler.postDelayed(runnable, RETRY_DELAY_MS)
    }

    private fun scheduleRewardedRetry() {
        if (retryRewardedRunnable != null) return
        val runnable = Runnable {
            retryRewardedRunnable = null
            preloadRewarded()
        }
        retryRewardedRunnable = runnable
        mainHandler.postDelayed(runnable, RETRY_DELAY_MS)
    }

    private fun runOnMain(block: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            block()
        } else {
            mainHandler.post(block)
        }
    }

    companion object {
        private const val TAG = "ParkGridAdManager"
        private const val PREFS_NAME = "parking_jam_admob_prefs"
        private const val RETRY_DELAY_MS = 15_000L
        private const val REWARDED_ON_DEMAND_TIMEOUT_MS = 10_000L

        @Volatile
        private var instance: AdManager? = null

        fun getInstance(context: Context): AdManager {
            return instance ?: synchronized(this) {
                instance ?: AdManager(context.applicationContext).also { instance = it }
            }
        }
    }
}
