package com.example

import android.annotation.SuppressLint
import android.app.Activity
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.webkit.ConsoleMessage
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ads.AdManager
import com.example.ads.AdMobConfig
import com.example.ads.GoogleMobileAdsConsentManager
import com.example.ads.InterstitialTrigger
import com.example.audio.GameHapticManager
import com.example.audio.GameSoundManager
import com.example.engine.ParkGridWebViewClient
import com.example.ui.ParkGridViewModel
import com.example.ui.RewardedAdOutcome
import com.example.ui.components.BoosterPurchasePopupDialog
import com.example.ui.components.CoinRewardsDialog
import com.example.ui.components.DailyBonusDialog
import com.example.ui.components.ExtraSlotUnlockDialog
import com.example.ui.components.FloatingStatusBanner
import com.example.ui.components.GameHomepageScreen
import com.example.ui.components.GameLoadingScreenOverlay
import com.example.ui.components.LevelCompleteDialog
import com.example.ui.components.LevelsMapScreen
import com.example.ui.components.LocalGameHaptics
import com.example.ui.components.OutOfSpaceDialog
import com.example.ui.components.PickupBayUnlockOverlays
import com.example.ui.components.ReferenceBottomActionBar
import com.example.ui.components.ReferenceTopHud
import com.example.ui.components.SettingsMenuDialog
import com.example.ui.components.ShopScreen
import com.example.ui.theme.MyApplicationTheme
import kotlinx.coroutines.delay
import org.json.JSONObject

class MainActivity : ComponentActivity() {

    private val viewModel: ParkGridViewModel by viewModels()
    private lateinit var soundManager: GameSoundManager
    private lateinit var hapticManager: GameHapticManager
    private lateinit var consentManager: GoogleMobileAdsConsentManager
    private lateinit var adManager: AdManager
    private var launchSessionTick by mutableIntStateOf(0)

    // Silently re-hides system bars 2.5s after any manual user edge swipe without triggering OS sticky-immersive popups
    private val immersiveHandler = Handler(Looper.getMainLooper())
    private val rehideSystemBarsRunnable = Runnable { applyFullScreenSystemBars() }

    companion object {
        private const val AUTO_HIDE_BARS_DELAY_MS = 2500L
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            // Immediately remove the OS splash view on Frame 1 so no solid-blue splash lingers before our loading screen
            runCatching {
                splashScreen.setOnExitAnimationListener { splashScreenView ->
                    runCatching { splashScreenView.remove() }
                }
            }
        }
        soundManager = GameSoundManager(applicationContext)
        hapticManager = GameHapticManager(applicationContext)
        consentManager = GoogleMobileAdsConsentManager.getInstance(applicationContext)
        adManager = AdManager.getInstance(applicationContext)

        // Request updated UMP consent information on every app launch and display consent form only if required.
        // MobileAds.initialize() runs strictly once and ONLY when consentManager.canRequestAds is true.
        runCatching {
            consentManager.gatherConsent(this) {
                if (consentManager.canRequestAds) {
                    adManager.initialize()
                }
            }
            // Also initialize immediately if consent was already granted in a previous session (non-blocking offline safe).
            if (consentManager.canRequestAds) {
                adManager.initialize()
            }
        }.onFailure { err ->
            Log.w("MainActivity", "UMP/AdMob startup check degraded gracefully: ${err.message}")
        }

        runCatching {
            enableEdgeToEdge(
                statusBarStyle = SystemBarStyle.dark(Color.Transparent.toArgb()),
                navigationBarStyle = SystemBarStyle.dark(Color.Transparent.toArgb())
            )
            WindowCompat.setDecorFitsSystemWindows(window, false)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                window.attributes = window.attributes.apply {
                    layoutInDisplayCutoutMode =
                        WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                }
            }

            // Hide status & navigation bars cleanly using BEHAVIOR_DEFAULT so Android never displays
            // the intrusive "Viewing full screen / Swipe down to exit" confirmation popup!
            applyFullScreenSystemBars()
            ViewCompat.setOnApplyWindowInsetsListener(window.decorView) { view, insets ->
                val barsVisible = insets.isVisible(WindowInsetsCompat.Type.statusBars()) ||
                    insets.isVisible(WindowInsetsCompat.Type.navigationBars())
                if (barsVisible) {
                    scheduleImmersiveRehide()
                }
                ViewCompat.onApplyWindowInsets(view, insets)
            }
        }.onFailure { err ->
            Log.w("MainActivity", "System bar configuration skipped gracefully: ${err.message}")
        }

        setContent {
            MyApplicationTheme {
                ParkGridRootScreen(
                    activity = this,
                    viewModel = viewModel,
                    soundManager = soundManager,
                    hapticManager = hapticManager,
                    consentManager = consentManager,
                    adManager = adManager,
                    launchSessionTick = launchSessionTick,
                    onKeepScreenOnChanged = { keepOn -> setKeepScreenOn(keepOn) }
                )
            }
        }
    }

    override fun onRestart() {
        super.onRestart()
        val cur = viewModel.uiState.value
        val hasOpenOverlay = cur.showSettingsDialog ||
            cur.showLevelsDialog ||
            cur.showShopScreen ||
            cur.showDailyBonusDialog ||
            cur.showCoinRewardsDialog ||
            cur.showOutOfSpaceDialog ||
            cur.showExtraSlotDialog ||
            cur.isLevelComplete ||
            adManager.isAdShowing.value
        // Show the loading screen consistently on subsequent launches when returning from background to Homepage
        // without disrupting active puzzle gameplay, fullscreen ads, or open dialogs.
        if (cur.showHomepage && !hasOpenOverlay) {
            launchSessionTick += 1
        }
    }

    private fun applyFullScreenSystemBars() {
        runCatching {
            val controller = WindowCompat.getInsetsController(window, window.decorView)
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_DEFAULT
            controller.hide(WindowInsetsCompat.Type.systemBars())
        }
    }

    private fun scheduleImmersiveRehide() {
        immersiveHandler.removeCallbacks(rehideSystemBarsRunnable)
        immersiveHandler.postDelayed(rehideSystemBarsRunnable, AUTO_HIDE_BARS_DELAY_MS)
    }

    fun setKeepScreenOn(keepOn: Boolean) {
        if (keepOn) {
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            applyFullScreenSystemBars()
        }
    }

    override fun onResume() {
        super.onResume()
        applyFullScreenSystemBars()
    }

    override fun onPause() {
        immersiveHandler.removeCallbacks(rehideSystemBarsRunnable)
        setKeepScreenOn(false)
        super.onPause()
    }

    override fun onDestroy() {
        immersiveHandler.removeCallbacks(rehideSystemBarsRunnable)
        setKeepScreenOn(false)
        soundManager.release()
        super.onDestroy()
    }
}

internal class ThreeJsBridge(
    private val soundManager: GameSoundManager,
    private val onReadyCb: () -> Unit,
    private val onErrorCb: (String) -> Unit,
    private val onGameStateCb: (String) -> Unit,
    private val onCollisionCb: (String) -> Unit,
    private val onOutOfSpaceCb: (Int, Int, Int, Int, Boolean, Boolean) -> Unit,
    private val onPreloadProgressCb: (Int, Int) -> Unit,
    private val onLevelLoadProgressCb: (Float) -> Unit,
    private val onLevelReadyCb: (Int, Int, Int, Int) -> Unit,
    private val onLevelLoadErrorCb: (String) -> Unit,
    private val onVehicleDepartedCoinsCb: (Int) -> Unit,
    private val onUndoCoinsDeltaCb: (Int) -> Unit,
    private val onClearModeChangedCb: (Boolean) -> Unit,
    private val onClearVipConsumedCb: () -> Unit,
    private val onVehicleSelectedCb: () -> Unit,
    private val onTriggerHapticCb: (String) -> Unit
) {
    @JavascriptInterface
    fun onEngineReady(payload: String) {
        onReadyCb()
    }

    @JavascriptInterface
    fun onEngineError(payload: String) {
        onErrorCb(payload)
    }

    @JavascriptInterface
    fun onPreloadProgress(payload: String) {
        try {
            val obj = JSONObject(payload)
            val loaded = obj.optInt("loaded", 0)
            val total = obj.optInt("total", 7).coerceAtLeast(1)
            onPreloadProgressCb(loaded, total)
        } catch (_: Exception) {
        }
    }

    @JavascriptInterface
    fun onLevelLoading(payload: String) {
        // Legacy no-op; validated progress flows through onLevelLoadProgress/onLevelReady
    }

    @JavascriptInterface
    fun onLevelLoadProgress(payload: String) {
        try {
            val obj = JSONObject(payload)
            val progress = obj.optDouble("progress", 0.1).toFloat()
            onLevelLoadProgressCb(progress)
        } catch (_: Exception) {
        }
    }

    @JavascriptInterface
    fun onLevelReady(payload: String) {
        try {
            val obj = JSONObject(payload)
            val levelNumber = obj.optInt("levelNumber", 0)
            val sessionId = obj.optInt("sessionId", 0)
            val vehicleCount = obj.optInt("vehicleCount", 0)
            val passengerCount = obj.optInt("passengerCount", 0)
            onLevelReadyCb(levelNumber, sessionId, vehicleCount, passengerCount)
        } catch (_: Exception) {
            onLevelLoadErrorCb("Invalid level initialization payload.")
        }
    }

    @JavascriptInterface
    fun onLevelLoadError(payload: String) {
        try {
            val obj = JSONObject(payload)
            val msg = obj.optString("message", "Unable to load 3D level assets.")
            onLevelLoadErrorCb(msg)
        } catch (_: Exception) {
            onLevelLoadErrorCb("Unable to load 3D level assets.")
        }
    }

    @JavascriptInterface
    fun onGameStateChanged(payload: String) {
        onGameStateCb(payload)
    }

    @JavascriptInterface
    fun onCollisionBlocked(payload: String) {
        onCollisionCb(payload)
    }

    @JavascriptInterface
    fun onOutOfSpace(payload: String) {
        try {
            val obj = JSONObject(payload)
            val levelNumber = obj.optInt("levelNumber", -1)
            val sessionId = obj.optInt("sessionId", -1)
            val occupiedSlots = obj.optInt("occupiedSlots", 0)
            val unlockedBays = obj.optInt("unlockedBays", 4)
            val hasValidBoardingMatch = obj.optBoolean("hasValidBoardingMatch", false)
            val anyVehicleMoving = obj.optBoolean("anyVehicleMoving", false)
            onOutOfSpaceCb(
                levelNumber,
                sessionId,
                occupiedSlots,
                unlockedBays,
                hasValidBoardingMatch,
                anyVehicleMoving
            )
        } catch (_: Exception) {
        }
    }

    @JavascriptInterface
    fun onVehicleDepartedCoins(payload: String) {
        try {
            val obj = JSONObject(payload)
            val coins = obj.optInt("coins", 0)
            if (coins > 0) onVehicleDepartedCoinsCb(coins)
        } catch (_: Exception) {
        }
    }

    @JavascriptInterface
    fun onUndoCoinsDelta(payload: String) {
        try {
            val obj = JSONObject(payload)
            val delta = obj.optInt("delta", 0)
            if (delta != 0) onUndoCoinsDeltaCb(delta)
        } catch (_: Exception) {
        }
    }

    @JavascriptInterface
    fun onClearModeChanged(payload: String) {
        try {
            val obj = JSONObject(payload)
            onClearModeChangedCb(obj.optBoolean("active", false))
        } catch (_: Exception) {
        }
    }

    @JavascriptInterface
    fun onClearVipConsumed(payload: String) {
        onClearVipConsumedCb()
    }

    @JavascriptInterface
    fun onVehicleSelected(payload: String) {
        onVehicleSelectedCb()
    }

    @JavascriptInterface
    fun triggerHaptic(type: String) {
        onTriggerHapticCb(type)
    }

    @JavascriptInterface
    fun onAssetStatusChanged(payload: String) {
        // Silent background asset hydration; never surfaces GLB diagnostics to players
    }

    @JavascriptInterface
    fun onPlayEngine(payload: String) {
        try {
            val obj = JSONObject(payload)
            soundManager.startEngine(
                vehicleId = obj.optString("vehicleId", ""),
                modelId = obj.optString("modelId", "sedan"),
                isDeparture = obj.optBoolean("isDeparture", false)
            )
        } catch (_: Exception) {
        }
    }

    @JavascriptInterface
    fun onStopEngine(payload: String) {
        try {
            val obj = JSONObject(payload)
            val vehicleId = obj.optString("vehicleId", "")
            val withBrake = obj.optBoolean("withBrake", false)
            if (vehicleId.isEmpty()) {
                soundManager.stopEngineImmediate()
            } else {
                soundManager.stopEngine(vehicleId, withBrake)
            }
        } catch (_: Exception) {
            soundManager.stopEngineImmediate()
        }
    }

    @JavascriptInterface
    fun onPlayHorn(payload: String) {
        try {
            val obj = JSONObject(payload)
            soundManager.playBlockedHorn(obj.optString("modelId", "sedan"))
        } catch (_: Exception) {
            soundManager.playBlockedHorn("sedan")
        }
    }

    @JavascriptInterface
    fun onPlayExitSuccess(payload: String) {
        soundManager.playExitSuccess()
    }

    @JavascriptInterface
    fun onPlayPassengerPop(payload: String) {
        try {
            val obj = JSONObject(payload)
            soundManager.playPassengerPop(obj.optInt("step", 1))
        } catch (_: Exception) {
            soundManager.playPassengerPop(1)
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun ParkGridRootScreen(
    activity: Activity,
    viewModel: ParkGridViewModel,
    soundManager: GameSoundManager,
    hapticManager: GameHapticManager,
    consentManager: GoogleMobileAdsConsentManager,
    adManager: AdManager,
    launchSessionTick: Int = 0,
    onKeepScreenOnChanged: (Boolean) -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val isFullscreenAdShowing by adManager.isAdShowing.collectAsStateWithLifecycle()
    val isLoadingRewardedAd by adManager.isLoadingRewardedAd.collectAsStateWithLifecycle()
    val isPrivacyOptionsRequired by consentManager.isPrivacyOptionsRequired.collectAsStateWithLifecycle()
    val hostView = LocalView.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var webViewRecoveryKey by remember { mutableIntStateOf(0) }

    // Defer WebView inflation past Frame 1 so the custom loading screen paints instantaneously with ZERO blank/blue screen!
    var webViewMounted by remember { mutableStateOf(false) }

    // Startup loading screen appears synchronously on Frame 1 of every fresh and subsequent launch
    var showInitialLoadingScreen by remember(launchSessionTick) { mutableStateOf(true) }
    var loadingProgress by remember(launchSessionTick) { mutableFloatStateOf(0.16f) }
    var modelsPreloadFraction by remember { mutableFloatStateOf(0f) }
    var modelsPreloaded by remember { mutableStateOf(false) }

    fun evalJs(script: String, onResult: ((String?) -> Unit)? = null) {
        val wv = webViewRef ?: return
        wv.post {
            runCatching {
                wv.evaluateJavascript(script) { res -> onResult?.invoke(res) }
            }
        }
    }

    fun navigateHomeWithInterstitialIfEligible() {
        if (adManager.isAdShowing.value) return
        val snapshot = viewModel.uiState.value
        val activelyPlayingLevel = !snapshot.showHomepage
        val level3Done = snapshot.progress.completedLevels.any { it >= AdMobConfig.FIRST_INTERSTITIAL_LEVEL }
        soundManager.stopEngineImmediate()
        if (!activelyPlayingLevel) {
            viewModel.returnToHomepage()
            return
        }
        adManager.showInterstitialIfEligible(
            activity = activity,
            trigger = InterstitialTrigger.RETURN_TO_HOME_FROM_GAMEPLAY,
            isActivelyInGameplay = true,
            hasCompletedLevel3 = level3Done
        ) {
            viewModel.returnToHomepage()
        }
    }

    fun restartLevelWithInterstitialIfEligible(onBeforeAd: () -> Unit = {}) {
        if (adManager.isAdShowing.value) return
        val snapshot = viewModel.uiState.value
        val activelyPlayingLevel = !snapshot.showHomepage
        val level3Done = snapshot.progress.completedLevels.any { it >= AdMobConfig.FIRST_INTERSTITIAL_LEVEL }
        soundManager.stopEngineImmediate()
        onBeforeAd()
        if (!activelyPlayingLevel) {
            viewModel.replayCurrentLevel()
            return
        }
        adManager.showInterstitialIfEligible(
            activity = activity,
            trigger = InterstitialTrigger.RESTART_LEVEL_FROM_GAMEPLAY,
            isActivelyInGameplay = true,
            hasCompletedLevel3 = level3Done
        ) {
            viewModel.replayCurrentLevel()
        }
    }

    val hasAnyModalOpen = state.showSettingsDialog ||
        state.showLevelsDialog ||
        state.showShopScreen ||
        state.showDailyBonusDialog ||
        state.showCoinRewardsDialog ||
        state.showOutOfSpaceDialog ||
        state.showExtraSlotDialog ||
        state.activeBoosterPopup != null ||
        state.isLevelComplete

    // Keep screen awake ONLY during active gameplay (and active level loading);
    // release on Homepage, Shop, Levels, Level Complete, fullscreen ads, modals, pause, or activity destruction.
    val isActivelyPlaying = !showInitialLoadingScreen &&
        !state.showHomepage &&
        !state.showShopScreen &&
        !state.showLevelsDialog &&
        !state.isLevelComplete &&
        !hasAnyModalOpen &&
        !isFullscreenAdShowing

    val latestKeepScreenOn by rememberUpdatedState(isActivelyPlaying)

    DisposableEffect(isActivelyPlaying) {
        onKeepScreenOnChanged(isActivelyPlaying)
        onDispose {
            onKeepScreenOnChanged(false)
        }
    }

    // Mount WebView asynchronously after first frame is painted so Chromium init never causes a black cold-start screen
    LaunchedEffect(Unit) {
        delay(40L)
        webViewMounted = true
    }

    // Fast non-blocking startup progression: reveal Homepage as soon as persisted progress & level metadata are ready
    // (never wait on optional remote/background 3D assets before displaying the Homepage!)
    LaunchedEffect(launchSessionTick) {
        val startMs = android.os.SystemClock.elapsedRealtime()
        while (showInitialLoadingScreen) {
            val elapsed = android.os.SystemClock.elapsedRealtime() - startMs
            val curState = viewModel.uiState.value
            val essentialsReady = curState.isStartupReady && (curState.isLevelPrepared || elapsed >= 650L)
            val stepProgress = when {
                essentialsReady && elapsed >= 420L -> 1.0f
                curState.isStartupReady && curState.isLevelPrepared -> (0.72f + (elapsed / 420f).coerceIn(0f, 0.28f))
                curState.isStartupReady -> (0.48f + (elapsed / 800f).coerceIn(0f, 0.36f))
                else -> (0.16f + (elapsed / 950f).coerceIn(0f, 0.48f))
            }.coerceIn(0.16f, 1.0f)

            if (stepProgress > loadingProgress) {
                loadingProgress = stepProgress
            }

            val readyToReveal = (essentialsReady && elapsed >= 420L) || elapsed >= 1050L
            if (readyToReveal) {
                loadingProgress = 1.0f
                delay(100L)
                showInitialLoadingScreen = false
                break
            }
            delay(40L)
        }
    }

    // Block WebView input during loading/Homepage/Shop/modals/ads; pause WebGL on Homepage, Shop, fullscreen ads, OR while
    // preparing a new level off the main thread so the previous level's loop can NEVER tick or emit stale events!
    val overlayBlockingInput =
        showInitialLoadingScreen || state.isLevelLoading || state.showHomepage || hasAnyModalOpen || isFullscreenAdShowing
    val shouldPauseWebGl =
        showInitialLoadingScreen ||
            state.showHomepage ||
            state.showShopScreen ||
            isFullscreenAdShowing ||
            (state.isLevelLoading && !state.isLevelPrepared)
    val latestShouldPauseWebGl by rememberUpdatedState(shouldPauseWebGl)

    LaunchedEffect(state.engineReady, overlayBlockingInput, shouldPauseWebGl) {
        if (state.engineReady) {
            evalJs("window.ParkGridAPI && window.ParkGridAPI.setInputBlocked($overlayBlockingInput);")
            evalJs("window.ParkGridAPI && window.ParkGridAPI.setPaused($shouldPauseWebGl);")
        }
    }

    // Keep AdManager's Level 3 milestone in sync with persisted progression
    LaunchedEffect(state.progress.completedLevels) {
        adManager.syncLevel3Completed(
            state.progress.completedLevels.any { it >= AdMobConfig.FIRST_INTERSTITIAL_LEVEL }
        )
    }

    // Level Completion Interstitial rule: starting from Level 3, display an interstitial AFTER every
    // genuine level completion succeeds and strictly BEFORE showing the Level Completion popup.
    LaunchedEffect(state.pendingLevelCompleteInterstitialSessionId) {
        val pendingSessionId = state.pendingLevelCompleteInterstitialSessionId ?: return@LaunchedEffect
        val completedLevelNum = state.currentLevel.number
        adManager.showInterstitialIfEligible(
            activity = activity,
            trigger = InterstitialTrigger.LEVEL_COMPLETION,
            isActivelyInGameplay = !state.showHomepage,
            hasCompletedLevel3 = completedLevelNum >= AdMobConfig.FIRST_INTERSTITIAL_LEVEL ||
                state.progress.completedLevels.any { it >= AdMobConfig.FIRST_INTERSTITIAL_LEVEL },
            completedLevelNumber = completedLevelNum
        ) {
            viewModel.onLevelCompleteInterstitialFinished(pendingSessionId)
        }
    }

    // Immediately wipe active 3D level state when returning to Homepage or starting a level switch
    LaunchedEffect(state.engineReady, state.showHomepage, state.isLevelLoading, state.isLevelPrepared) {
        if (state.engineReady && (state.showHomepage || (state.isLevelLoading && !state.isLevelPrepared))) {
            evalJs("window.ParkGridAPI && window.ParkGridAPI.clearActiveLevel();")
        }
    }

    LaunchedEffect(state.isStartupReady, state.soundEnabled) {
        if (state.isStartupReady) {
            soundManager.setEnabled(state.soundEnabled)
        }
    }

    LaunchedEffect(state.isStartupReady, state.musicEnabled) {
        if (state.isStartupReady) {
            soundManager.setMusicEnabled(state.musicEnabled)
        }
    }

    LaunchedEffect(state.isStartupReady, state.vibrationEnabled) {
        if (state.isStartupReady) {
            hapticManager.setEnabled(state.vibrationEnabled)
        }
    }

    LaunchedEffect(state.isLevelComplete, state.currentLevelSessionId, state.pendingLevelCompleteInterstitialSessionId) {
        if (state.isLevelComplete && state.pendingLevelCompleteInterstitialSessionId == null) {
            soundManager.playLevelComplete()
            hapticManager.performActionClick(hostView)
        }
    }

    // Single canonical level loader triggered once WebView engine & async level data are BOTH ready
    LaunchedEffect(state.engineReady, state.isLevelPrepared, state.showHomepage, state.levelLoadRequestId) {
        if (state.engineReady && state.isLevelPrepared && !state.showHomepage && state.levelLoadRequestId > 0) {
            soundManager.stopEngineImmediate()
            val quoted = JSONObject.quote(state.currentLevel.toJsonString())
            val sessionId = state.currentLevelSessionId
            evalJs(
                "window.ParkGridAPI && (window.ParkGridAPI.setUnlockedBays(${state.sessionUnlockedBays}), window.ParkGridAPI.loadLevel($quoted, $sessionId));"
            )
        }
    }

    // Reasonable timeout guard: surface Retry card if level/renderer loading stalls after 12s
    LaunchedEffect(state.isLevelLoading, state.levelLoadRequestId, state.levelLoadError) {
        if (state.isLevelLoading && state.levelLoadError == null) {
            delay(12_000L)
            viewModel.onLevelLoadError("Loading took too long. Please tap Retry.")
        }
    }

    // Synchronize temporary extra slot unlocks ONLY during active gameplay (loadLevel already sets initial 4 slots)
    LaunchedEffect(state.engineReady, state.sessionUnlockedBays, state.currentLevelSessionId, state.isLevelLoading, state.showHomepage) {
        if (state.engineReady && !state.isLevelLoading && !state.showHomepage) {
            evalJs("window.ParkGridAPI && window.ParkGridAPI.setUnlockedBays(${state.sessionUnlockedBays});")
        }
    }

    // Pause WebGL, native audio & screen-on flag cleanly on lifecycle background; restore on foreground
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> {
                    onKeepScreenOnChanged(false)
                    soundManager.onPause()
                    webViewRef?.let { wv ->
                        runCatching {
                            wv.evaluateJavascript("window.ParkGridAPI && window.ParkGridAPI.setPaused(true);", null)
                            wv.onPause()
                        }
                    }
                }
                Lifecycle.Event.ON_RESUME -> {
                    onKeepScreenOnChanged(latestKeepScreenOn)
                    webViewRef?.let { wv ->
                        runCatching {
                            wv.onResume()
                            wv.evaluateJavascript(
                                "window.ParkGridAPI && window.ParkGridAPI.setPaused($latestShouldPauseWebGl);",
                                null
                            )
                        }
                    }
                    soundManager.onResume()
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            onKeepScreenOnChanged(false)
            soundManager.stopEngineImmediate()
            webViewRef?.let { wv ->
                runCatching {
                    wv.stopLoading()
                    wv.removeJavascriptInterface("AndroidBridge")
                    wv.destroy()
                }
            }
            webViewRef = null
        }
    }

    // Proper back navigation: block back press while actively loading/fetching an ad, close open dialog/Shop first, else return to Homepage
    BackHandler(enabled = hasAnyModalOpen || !state.showHomepage || state.isLevelLoading || isLoadingRewardedAd) {
        if (isFullscreenAdShowing || isLoadingRewardedAd) {
            return@BackHandler
        }
        if (state.isLevelLoading) {
            if (state.levelLoadError != null) {
                hapticManager.performLightTap(hostView)
                soundManager.playButtonClick()
                soundManager.stopEngineImmediate()
                viewModel.returnToHomepage()
            }
            return@BackHandler
        }
        hapticManager.performLightTap(hostView)
        soundManager.playButtonClick()
        when {
            state.activeBoosterPopup != null -> viewModel.dismissBoosterPopup()
            state.showExtraSlotDialog -> viewModel.setShowExtraSlotDialog(false)
            state.showOutOfSpaceDialog -> viewModel.dismissOutOfSpaceDialog()
            state.showDailyBonusDialog -> viewModel.setShowDailyBonusDialog(false)
            state.showCoinRewardsDialog -> viewModel.setShowCoinRewardsDialog(false)
            state.showSettingsDialog -> viewModel.setShowSettingsDialog(false)
            state.showLevelsDialog -> viewModel.setShowLevelsDialog(false)
            state.showShopScreen -> viewModel.setShowShopScreen(false)
            !state.showHomepage -> {
                navigateHomeWithInterstitialIfEligible()
            }
        }
    }

    CompositionLocalProvider(LocalGameHaptics provides hapticManager) {
    Box(modifier = Modifier.fillMaxSize()) {
        // 1. Pre-warmed Three.js WebGL gameplay viewport mounted after Frame 1 with automatic crash recovery
        if (webViewMounted) {
            key(webViewRecoveryKey) {
                AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    try {
                        WebView(ctx).apply {
                            layoutParams = ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                            setBackgroundColor(android.graphics.Color.TRANSPARENT)
                            setLayerType(View.LAYER_TYPE_HARDWARE, null)
                            isVerticalScrollBarEnabled = false
                            isHorizontalScrollBarEnabled = false
                            overScrollMode = View.OVER_SCROLL_NEVER

                            settings.apply {
                                javaScriptEnabled = true
                                domStorageEnabled = true
                                cacheMode = WebSettings.LOAD_DEFAULT
                                mediaPlaybackRequiresUserGesture = false
                                allowFileAccess = false
                                allowContentAccess = false
                                useWideViewPort = true
                                loadWithOverviewMode = true
                            }
                            webChromeClient = object : WebChromeClient() {
                                override fun onConsoleMessage(consoleMessage: ConsoleMessage?): Boolean {
                                    if (consoleMessage != null &&
                                        consoleMessage.messageLevel() == ConsoleMessage.MessageLevel.ERROR
                                    ) {
                                        Log.e(
                                            "ParkGridJS",
                                            "${consoleMessage.message()} (${consoleMessage.sourceId()}:${consoleMessage.lineNumber()})"
                                        )
                                    }
                                    return super.onConsoleMessage(consoleMessage)
                                }
                            }
                            webViewClient = ParkGridWebViewClient(
                                context = ctx.applicationContext,
                                onRendererCrashed = {
                                    post {
                                        soundManager.stopEngineImmediate()
                                        webViewRef = null
                                        viewModel.onRendererCrashed()
                                        webViewRecoveryKey += 1
                                    }
                                },
                                onPageError = { errorMsg ->
                                    post {
                                        viewModel.onLevelLoadError(errorMsg)
                                    }
                                }
                            )

                            addJavascriptInterface(
                                ThreeJsBridge(
                                    soundManager = soundManager,
                                    onReadyCb = { post { viewModel.onEngineReady() } },
                                    onErrorCb = { msg -> post { viewModel.onEngineError(msg) } },
                                    onGameStateCb = { json -> post { viewModel.onGameStateChanged(json) } },
                                    onCollisionCb = { json ->
                                        post {
                                            hapticManager.performLightTap(hostView)
                                            viewModel.onCollisionBlocked(json)
                                        }
                                    },
                                    onOutOfSpaceCb = { levelNum, sessionId, occupiedSlots, unlockedBays, hasValidBoardingMatch, anyVehicleMoving ->
                                        post {
                                            val before = viewModel.uiState.value.showOutOfSpaceDialog
                                            viewModel.onOutOfSpace(
                                                levelNumber = levelNum,
                                                sessionId = sessionId,
                                                occupiedSlots = occupiedSlots,
                                                unlockedBays = unlockedBays,
                                                hasValidBoardingMatch = hasValidBoardingMatch,
                                                anyVehicleMoving = anyVehicleMoving
                                            )
                                            if (!before && viewModel.uiState.value.showOutOfSpaceDialog) {
                                                hapticManager.performActionClick(hostView)
                                            }
                                        }
                                    },
                                    onPreloadProgressCb = { loaded, total ->
                                        post {
                                            modelsPreloadFraction = (loaded.toFloat() / total.toFloat()).coerceIn(0f, 1f)
                                            if (loaded >= total) {
                                                modelsPreloaded = true
                                            }
                                        }
                                    },
                                    onLevelLoadProgressCb = { prog ->
                                        post { viewModel.onLevelLoadProgress(prog) }
                                    },
                                    onLevelReadyCb = { levelNum, sessionId, vehicleCount, passengerCount ->
                                        post { viewModel.onLevelReady(levelNum, sessionId, vehicleCount, passengerCount) }
                                    },
                                    onLevelLoadErrorCb = { msg ->
                                        post { viewModel.onLevelLoadError(msg) }
                                    },
                                    onVehicleDepartedCoinsCb = { coins ->
                                        post { viewModel.onVehicleDepartedCoins(coins) }
                                    },
                                    onUndoCoinsDeltaCb = { delta ->
                                        post { viewModel.onUndoCoinsDelta(delta) }
                                    },
                                    onClearModeChangedCb = { active ->
                                        post { viewModel.onClearModeChanged(active) }
                                    },
                                    onClearVipConsumedCb = {
                                        post {
                                            hapticManager.performActionClick(hostView)
                                            soundManager.playClearVip()
                                            viewModel.onClearVipConsumed()
                                        }
                                    },
                                    onVehicleSelectedCb = {
                                        post {
                                            hapticManager.performLightTap(hostView)
                                        }
                                    },
                                    onTriggerHapticCb = { hapticType ->
                                        post {
                                            if (hapticType.equals("action", ignoreCase = true)) {
                                                hapticManager.performActionClick(hostView)
                                            } else {
                                                hapticManager.performLightTap(hostView)
                                            }
                                        }
                                    }
                                ),
                                "AndroidBridge"
                            )
                            loadUrl(ParkGridWebViewClient.GAME_ENTRY_URL)
                            webViewRef = this
                        }
                    } catch (t: Throwable) {
                        Log.e("MainActivity", "WebView initialization failed gracefully", t)
                        viewModel.onLevelLoadError("Android WebView is temporarily unavailable. Please tap Retry.")
                        View(ctx)
                    }
                }
            )
            }
        }

        // 2. Active Gameplay HUD & Unlock Overlays (visible only when playing)
        if (!state.showHomepage) {
            PickupBayUnlockOverlays(
                unlockedBays = state.sessionUnlockedBays,
                onUnlockSlot = { slotNumber ->
                    hapticManager.performActionClick(hostView)
                    soundManager.playButtonClick()
                    viewModel.setShowExtraSlotDialog(true, targetSlot = slotNumber)
                },
                onSlotPressChanged = { slotIdx, pressed ->
                    evalJs("window.ParkGridAPI && window.ParkGridAPI.setLockedSlotPressed($slotIdx, $pressed);")
                }
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .displayCutoutPadding()
                    .padding(top = 2.dp, bottom = 3.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    ReferenceTopHud(
                        levelNumber = state.currentLevel.number,
                        coins = state.progress.coins,
                        onOpenSettings = {
                            hapticManager.performLightTap(hostView)
                            soundManager.playButtonClick()
                            viewModel.setShowSettingsDialog(true)
                        },
                        onAddCoins = {
                            hapticManager.performLightTap(hostView)
                            soundManager.playButtonClick()
                            viewModel.setShowShopScreen(true)
                        }
                    )

                    FloatingStatusBanner(
                        message = state.bannerMessage,
                        isError = state.isBannerError
                    )
                }

                ReferenceBottomActionBar(
                    canUndo = state.canUndo,
                    undoCount = state.progress.undoBoosters,
                    clearCount = state.progress.clearBoosters,
                    sortCount = state.progress.sortBoosters,
                    coins = state.progress.coins,
                    clearModeActive = state.clearModeActive,
                    onUndo = {
                        hapticManager.performActionClick(hostView)
                        if (viewModel.tryConsumeUndoBooster()) {
                            soundManager.playUndo()
                            evalJs("window.ParkGridAPI && window.ParkGridAPI.undo();")
                        } else {
                            soundManager.playButtonClick()
                        }
                    },
                    onClearVip = {
                        hapticManager.performActionClick(hostView)
                        if (viewModel.canActivateClearVip()) {
                            soundManager.playButtonClick()
                            evalJs("window.ParkGridAPI && window.ParkGridAPI.toggleClearVipMode();")
                        } else {
                            soundManager.playButtonClick()
                        }
                    },
                    onSort = {
                        hapticManager.performActionClick(hostView)
                        if (viewModel.hasSortBooster()) {
                            evalJs("window.ParkGridAPI && window.ParkGridAPI.useSort();") { rawResult ->
                                if (rawResult?.trim() == "true") {
                                    soundManager.playSort()
                                    viewModel.onSortAppliedByEngine()
                                } else {
                                    soundManager.playButtonClick()
                                    viewModel.onSortUnavailable()
                                }
                            }
                        } else {
                            soundManager.playButtonClick()
                        }
                    },
                    onOpenBoosterPopup = { item ->
                        hapticManager.performLightTap(hostView)
                        soundManager.playButtonClick()
                        viewModel.openBoosterPopup(item)
                    },
                    modifier = Modifier
                        .navigationBarsPadding()
                        .padding(bottom = 2.dp)
                )
            }
        }

        // 3. Full-Screen Game Homepage (pre-warmed silently behind loading screen just before reveal
        // so Frame 1 exclusively paints the loading screen and the transition to Homepage is instant)
        val homepageReadyToMount = !showInitialLoadingScreen || loadingProgress >= 0.65f
        AnimatedVisibility(
            visible = state.showHomepage && homepageReadyToMount,
            enter = if (showInitialLoadingScreen) {
                androidx.compose.animation.EnterTransition.None
            } else {
                fadeIn(animationSpec = tween(220))
            },
            exit = fadeOut(animationSpec = tween(220))
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                val activePlayableLevel = state.progress.currentPlayableLevel()
                GameHomepageScreen(
                    currentLevelNumber = activePlayableLevel,
                    currentLevelStars = state.progress.starsByLevel[activePlayableLevel] ?: 0,
                    coins = state.progress.coins,
                    onPlayClick = {
                        hapticManager.performActionClick(hostView)
                        soundManager.playButtonClick()
                        viewModel.startOrResumeFromHomepage()
                    },
                    onHomeClick = {
                        hapticManager.performLightTap(hostView)
                        soundManager.playButtonClick()
                        viewModel.returnToHomepage()
                    },
                    onShopClick = {
                        hapticManager.performLightTap(hostView)
                        soundManager.playButtonClick()
                        viewModel.setShowShopScreen(true)
                    },
                    onLevelsClick = {
                        hapticManager.performLightTap(hostView)
                        soundManager.playButtonClick()
                        viewModel.setShowLevelsDialog(true)
                    },
                    onDailyBonusClick = {
                        hapticManager.performLightTap(hostView)
                        soundManager.playButtonClick()
                        viewModel.setShowDailyBonusDialog(true)
                    },
                    onSettingsClick = {
                        hapticManager.performLightTap(hostView)
                        soundManager.playButtonClick()
                        viewModel.setShowSettingsDialog(true)
                    },
                    onAddCoinsClick = {
                        hapticManager.performLightTap(hostView)
                        soundManager.playButtonClick()
                        viewModel.setShowShopScreen(true)
                    }
                )

                // Toast feedback banner on homepage cleanly below safe-area shifted header
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .displayCutoutPadding()
                        .padding(top = 114.dp),
                    contentAlignment = Alignment.TopCenter
                ) {
                    FloatingStatusBanner(
                        message = state.bannerMessage,
                        isError = state.isBannerError
                    )
                }
            }
        }

        // 3b. Full-Screen Static Levels Map Screen (Image 1: Home button, Shop coins, 250 levels, dynamic PLAY)
        AnimatedVisibility(
            visible = state.showLevelsDialog,
            enter = fadeIn(animationSpec = tween(200)),
            exit = fadeOut(animationSpec = tween(180))
        ) {
            LevelsMapScreen(
                currentLevelNumber = state.currentLevel.number,
                coins = state.progress.coins,
                progress = state.progress,
                onPlayLevel = { num ->
                    hapticManager.performActionClick(hostView)
                    soundManager.playButtonClick()
                    viewModel.selectLevel(num, enterGameplay = true)
                },
                onOpenShop = {
                    hapticManager.performLightTap(hostView)
                    soundManager.playButtonClick()
                    viewModel.setShowShopScreen(true)
                },
                onReturnHome = {
                    hapticManager.performLightTap(hostView)
                    soundManager.playButtonClick()
                    navigateHomeWithInterstitialIfEligible()
                }
            )
        }

        // 3c. Full-Screen Static Shop Screen (Image 3: Undo 100, Clear 200, Sort 300, Watch Ad +100)
        AnimatedVisibility(
            visible = state.showShopScreen,
            enter = fadeIn(animationSpec = tween(200)),
            exit = fadeOut(animationSpec = tween(180))
        ) {
            ShopScreen(
                coins = state.progress.coins,
                undoCount = state.progress.undoBoosters,
                clearCount = state.progress.clearBoosters,
                sortCount = state.progress.sortBoosters,
                lastPurchasedItem = state.lastShopPurchasedItem,
                purchaseTick = state.shopPurchaseTick,
                isLoadingRewardedAd = isLoadingRewardedAd,
                onPurchaseItem = { item ->
                    hapticManager.performActionClick(hostView)
                    val decision = viewModel.purchaseShopItem(item)
                    if (decision.success) {
                        soundManager.playUnlock()
                    } else {
                        soundManager.playButtonClick()
                    }
                    decision
                },
                onWatchFreeCoinsRewardedAd = { token, onOutcome ->
                    adManager.showRewardedAd(activity) { outcome ->
                        hapticManager.performLightTap(hostView)
                        val decision = viewModel.onFreeCoinsAdResult(outcome, token)
                        if (decision.coinsAwarded > 0) {
                            soundManager.playUnlock()
                        } else {
                            soundManager.playButtonClick()
                        }
                        onOutcome(outcome)
                    }
                },
                onBack = {
                    hapticManager.performLightTap(hostView)
                    soundManager.playButtonClick()
                    viewModel.setShowShopScreen(false)
                }
            )
        }

        // 3d. Full-Screen Static Daily Bonus Screen (Image 4: 7-day cycle, Claim Reward, Close X)
        AnimatedVisibility(
            visible = state.showDailyBonusDialog,
            enter = fadeIn(animationSpec = tween(200)),
            exit = fadeOut(animationSpec = tween(180))
        ) {
            DailyBonusDialog(
                progress = state.progress,
                onClaimDailyBonus = {
                    hapticManager.performActionClick(hostView)
                    if (viewModel.claimDailyBonus()) {
                        soundManager.playUnlock()
                    } else {
                        soundManager.playButtonClick()
                    }
                },
                onDismiss = {
                    hapticManager.performLightTap(hostView)
                    soundManager.playButtonClick()
                    viewModel.setShowDailyBonusDialog(false)
                },
                onOpenShop = {
                    hapticManager.performLightTap(hostView)
                    soundManager.playButtonClick()
                    viewModel.setShowShopScreen(true)
                },
                onOpenLevels = {
                    hapticManager.performLightTap(hostView)
                    soundManager.playButtonClick()
                    viewModel.setShowLevelsDialog(true)
                }
            )
        }

        // 4. Modals & Popups
        if (state.showExtraSlotDialog) {
            val activeSessionId = state.currentLevelSessionId
            val targetSlot = state.pendingUnlockTargetSlot
            ExtraSlotUnlockDialog(
                coins = state.progress.coins,
                coinCost = ParkGridViewModel.UNLOCK_BAY_COST,
                isLoadingRewardedAd = isLoadingRewardedAd,
                onUnlockWithCoins = {
                    hapticManager.performActionClick(hostView)
                    val nextCount = viewModel.unlockNextBayWithCoins(
                        expectedSessionId = activeSessionId,
                        targetSlotNumber = targetSlot
                    )
                    if (nextCount != null) {
                        soundManager.playUnlock()
                        evalJs("window.ParkGridAPI && window.ParkGridAPI.setUnlockedBays($nextCount);")
                    } else {
                        soundManager.playButtonClick()
                    }
                },
                onWatchRewardedAd = { onOutcome ->
                    adManager.showRewardedAd(activity) { outcome ->
                        hapticManager.performActionClick(hostView)
                        val nextCount = viewModel.onRewardedAdResult(
                            outcome = outcome,
                            expectedSessionId = activeSessionId,
                            targetSlotNumber = targetSlot
                        )
                        if (nextCount != null) {
                            soundManager.playUnlock()
                            evalJs("window.ParkGridAPI && window.ParkGridAPI.setUnlockedBays($nextCount);")
                        } else {
                            soundManager.playButtonClick()
                        }
                        onOutcome(outcome)
                    }
                },
                onDismiss = {
                    hapticManager.performLightTap(hostView)
                    soundManager.playButtonClick()
                    viewModel.setShowExtraSlotDialog(false)
                }
            )
        }

        state.activeBoosterPopup?.let { boosterItem ->
            BoosterPurchasePopupDialog(
                item = boosterItem,
                coins = state.progress.coins,
                isLoadingRewardedAd = isLoadingRewardedAd,
                onBuyWithCoins = {
                    hapticManager.performActionClick(hostView)
                    val decision = viewModel.purchaseBoosterFromPopup(boosterItem)
                    if (decision.success) {
                        soundManager.playUnlock()
                    } else {
                        soundManager.playButtonClick()
                    }
                    decision.success
                },
                onWatchRewardedAd = { token, onOutcome ->
                    adManager.showRewardedAd(activity) { outcome ->
                        hapticManager.performActionClick(hostView)
                        val decision = viewModel.onBoosterAdResult(boosterItem, outcome, token)
                        if (decision.grantedItem != null) {
                            soundManager.playUnlock()
                        } else {
                            soundManager.playButtonClick()
                        }
                        onOutcome(outcome)
                    }
                },
                onDismiss = {
                    hapticManager.performLightTap(hostView)
                    soundManager.playButtonClick()
                    viewModel.dismissBoosterPopup()
                }
            )
        }

        if (state.showOutOfSpaceDialog) {
            val activeSessionId = state.currentLevelSessionId
            val nextTargetSlot = state.sessionUnlockedBays + 1
            OutOfSpaceDialog(
                canUnlockExtraSlot = state.sessionUnlockedBays < ParkGridViewModel.MAX_UNLOCKED_BAYS,
                isLoadingRewardedAd = isLoadingRewardedAd,
                onUnlockExtraSlot = {
                    hapticManager.performActionClick(hostView)
                    soundManager.playButtonClick()
                    viewModel.dismissOutOfSpaceDialog()
                    viewModel.setShowExtraSlotDialog(true)
                },
                onRestartLevel = {
                    hapticManager.performActionClick(hostView)
                    soundManager.playButtonClick()
                    restartLevelWithInterstitialIfEligible {
                        viewModel.dismissOutOfSpaceDialog()
                    }
                },
                onWatchAdUnlock = { onOutcome ->
                    adManager.showRewardedAd(activity) { outcome ->
                        hapticManager.performActionClick(hostView)
                        val nextCount = viewModel.onRewardedAdResult(
                            outcome = outcome,
                            expectedSessionId = activeSessionId,
                            targetSlotNumber = nextTargetSlot
                        )
                        if (nextCount != null) {
                            soundManager.playUnlock()
                            viewModel.dismissOutOfSpaceDialog()
                            evalJs("window.ParkGridAPI && window.ParkGridAPI.setUnlockedBays($nextCount);")
                        } else {
                            soundManager.playButtonClick()
                        }
                        onOutcome(outcome)
                    }
                },
                onDismiss = {
                    hapticManager.performLightTap(hostView)
                    soundManager.playButtonClick()
                    viewModel.dismissOutOfSpaceDialog()
                }
            )
        }

        if (state.isLevelComplete && !state.showHomepage && state.pendingLevelCompleteInterstitialSessionId == null) {
            LevelCompleteDialog(
                levelNumber = state.currentLevel.number,
                levelTitle = state.currentLevel.title,
                moves = state.moves,
                parMoves = state.currentLevel.parMoves,
                rewardMultiplier = state.levelRewardMultiplier,
                rewardClaimed = state.levelRewardClaimed,
                isLoadingRewardedAd = isLoadingRewardedAd,
                onWatchMultiplierRewardedAd = { token, onOutcome ->
                    adManager.showRewardedAd(activity) { outcome ->
                        hapticManager.performActionClick(hostView)
                        val decision = viewModel.onLevelRewardAdResult(outcome, token)
                        if (decision.multiplierIncreased) {
                            soundManager.playUnlock()
                        } else {
                            soundManager.playButtonClick()
                        }
                        onOutcome(outcome)
                    }
                },
                onReplay = {
                    hapticManager.performLightTap(hostView)
                    soundManager.playButtonClick()
                    restartLevelWithInterstitialIfEligible()
                },
                onCollect = {
                    hapticManager.performActionClick(hostView)
                    soundManager.playUnlock()
                    soundManager.stopEngineImmediate()
                    viewModel.nextLevel()
                },
                onNextLevel = {
                    hapticManager.performActionClick(hostView)
                    soundManager.playUnlock()
                    soundManager.stopEngineImmediate()
                    viewModel.nextLevel()
                },
                onGoHome = {
                    hapticManager.performLightTap(hostView)
                    soundManager.playButtonClick()
                    navigateHomeWithInterstitialIfEligible()
                }
            )
        }

        if (state.showSettingsDialog) {
            SettingsMenuDialog(
                soundEnabled = state.soundEnabled,
                musicEnabled = state.musicEnabled,
                vibrationEnabled = state.vibrationEnabled,
                isInGame = !state.showHomepage,
                isPrivacyOptionsRequired = isPrivacyOptionsRequired,
                onToggleSound = {
                    hapticManager.performLightTap(hostView)
                    val enabled = viewModel.toggleSound()
                    soundManager.setEnabled(enabled)
                    if (enabled) soundManager.playButtonClick()
                },
                onToggleMusic = {
                    hapticManager.performLightTap(hostView)
                    val enabled = viewModel.toggleMusic()
                    soundManager.setMusicEnabled(enabled)
                    soundManager.playButtonClick()
                },
                onToggleVibration = {
                    val enabled = viewModel.toggleVibration()
                    hapticManager.setEnabled(enabled)
                    if (enabled) hapticManager.performActionClick(hostView)
                    soundManager.playButtonClick()
                },
                onOpenLevels = {
                    hapticManager.performLightTap(hostView)
                    soundManager.playButtonClick()
                    viewModel.setShowLevelsDialog(true)
                },
                onResetLevel = {
                    hapticManager.performActionClick(hostView)
                    soundManager.playButtonClick()
                    restartLevelWithInterstitialIfEligible {
                        viewModel.setShowSettingsDialog(false)
                    }
                },
                onReturnHome = {
                    hapticManager.performLightTap(hostView)
                    soundManager.playButtonClick()
                    viewModel.setShowSettingsDialog(false)
                    navigateHomeWithInterstitialIfEligible()
                },
                onOpenPrivacyOptions = {
                    hapticManager.performLightTap(hostView)
                    soundManager.playButtonClick()
                    consentManager.showPrivacyOptionsForm(activity) {
                        if (consentManager.canRequestAds) {
                            adManager.initialize()
                        }
                    }
                },
                onDismiss = {
                    hapticManager.performLightTap(hostView)
                    soundManager.playButtonClick()
                    viewModel.setShowSettingsDialog(false)
                }
            )
        }

        if (state.showCoinRewardsDialog) {
            CoinRewardsDialog(
                coins = state.progress.coins,
                freeCoinsEarnedTick = state.freeCoinsEarnedTick,
                isDailyBonusAvailable = state.progress.isDailyBonusAvailable(),
                isLoadingRewardedAd = isLoadingRewardedAd,
                onWatchRewardedAd = { token, onOutcome ->
                    adManager.showRewardedAd(activity) { outcome ->
                        hapticManager.performActionClick(hostView)
                        val decision = viewModel.onFreeCoinsAdResult(outcome, token)
                        if (decision.coinsAwarded > 0) {
                            soundManager.playUnlock()
                        } else if (outcome is RewardedAdOutcome.DismissedEarly || outcome is RewardedAdOutcome.FailedToLoad) {
                            soundManager.playButtonClick()
                        }
                        onOutcome(outcome)
                    }
                },
                onOpenDailyBonus = {
                    hapticManager.performLightTap(hostView)
                    soundManager.playButtonClick()
                    viewModel.setShowDailyBonusDialog(true)
                },
                onDismiss = {
                    hapticManager.performLightTap(hostView)
                    soundManager.playButtonClick()
                    viewModel.setShowCoinRewardsDialog(false)
                }
            )
        }

        // 5. Full-screen attached Loading Screen (Startup, Play from Homepage, Next Level, Levels Map & Replay)
        GameLoadingScreenOverlay(
            visible = showInitialLoadingScreen || state.isLevelLoading,
            progress = if (showInitialLoadingScreen) loadingProgress else state.levelLoadProgress,
            errorMessage = if (showInitialLoadingScreen) null else state.levelLoadError,
            onRetry = {
                hapticManager.performLightTap(hostView)
                soundManager.playButtonClick()
                viewModel.retryLevelLoad()
            },
            onReturnHome = {
                hapticManager.performLightTap(hostView)
                soundManager.playButtonClick()
                soundManager.stopEngineImmediate()
                viewModel.returnToHomepage()
            }
        )
    }
    }
}
