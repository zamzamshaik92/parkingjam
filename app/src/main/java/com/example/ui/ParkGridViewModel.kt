package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.LevelProgress
import com.example.data.ProgressRepository
import com.example.model.PuzzleLevel
import com.example.model.PuzzleLevels
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

enum class SessionUnlockSource {
    NONE,
    COINS,
    REWARDED_AD
}

sealed class RewardedAdOutcome {
    data object RewardEarned : RewardedAdOutcome()
    data object DismissedEarly : RewardedAdOutcome()
    data class FailedToLoad(val reason: String = "Ad unavailable right now. Please try again.") : RewardedAdOutcome()
}

data class ParkGridUiState(
    val engineReady: Boolean = false,
    val isStartupReady: Boolean = false,
    val isLevelPrepared: Boolean = false,
    val showHomepage: Boolean = true,
    val isLevelLoading: Boolean = false,
    val levelLoadProgress: Float = 0f,
    val levelLoadError: String? = null,
    val levelLoadRequestId: Int = 0,
    val currentLevel: PuzzleLevel = PuzzleLevels.placeholder(1),
    val moves: Int = 0,
    val occupiedSlots: Int = 0,
    // Strictly temporary per-level-session unlock state (NEVER persisted across restarts or levels)
    val currentLevelSessionId: Int = 0,
    val unlockedExtraParkingSlots: Int = 0,
    val sessionUnlockSource: SessionUnlockSource = SessionUnlockSource.NONE,
    val sessionUnlockedSlotSources: Map<Int, SessionUnlockSource> = emptyMap(),
    val pendingUnlockTargetSlot: Int? = null,
    val sessionUnlockedBays: Int = 4, // Always DEFAULT_UNLOCKED_BAYS (4) + unlockedExtraParkingSlots
    val clearModeActive: Boolean = false,
    val remainingVehicles: Int = 0,
    val remainingPassengers: Int = 0,
    val totalVehicles: Int = 0,
    val canUndo: Boolean = false,
    val isLevelComplete: Boolean = false,
    val pendingLevelCompleteInterstitialSessionId: Int? = null,
    val levelWasAlreadyCompleted: Boolean = false,
    val levelRewardMultiplier: Int = 1,
    val levelRewardClaimed: Boolean = false,
    val consumedRewardAdTokens: Set<String> = emptySet(),
    val freeCoinsEarnedTick: Int = 0,
    val lastShopPurchasedItem: ShopItem? = null,
    val shopPurchaseTick: Int = 0,
    val soundEnabled: Boolean = true,
    val musicEnabled: Boolean = true,
    val vibrationEnabled: Boolean = true,
    val bannerMessage: String? = null,
    val isBannerError: Boolean = false,
    val showShopScreen: Boolean = false,
    val returnToLevelsFromShop: Boolean = false,
    val showSettingsDialog: Boolean = false,
    val showLevelsDialog: Boolean = false,
    val showDailyBonusDialog: Boolean = false,
    val showCoinRewardsDialog: Boolean = false,
    val showOutOfSpaceDialog: Boolean = false,
    val showExtraSlotDialog: Boolean = false,
    val activeBoosterPopup: ShopItem? = null,
    val progress: LevelProgress = LevelProgress()
)

class ParkGridViewModel(application: Application) : AndroidViewModel(application) {

    companion object {
        const val DEFAULT_UNLOCKED_BAYS = 4
        const val MAX_UNLOCKED_BAYS = 6
        const val UNLOCK_BAY_COST = 1000
        val CLEAR_VIP_COIN_COST: Int get() = ShopItem.CLEAR.cost
    }

    private val repository = ProgressRepository(application.applicationContext)

    private val _uiState = MutableStateFlow(ParkGridUiState())
    val uiState: StateFlow<ParkGridUiState> = _uiState.asStateFlow()

    private var initialLevelRestored = false
    private var levelPrepareJob: Job? = null
    private var dailyBonusClaimInFlight = false

    init {
        // Non-blocking startup fallback: never stall the loading screen if DataStore I/O is slow
        viewModelScope.launch {
            delay(500L)
            _uiState.update { state ->
                if (state.isStartupReady) state else state.copy(isStartupReady = true)
            }
        }

        viewModelScope.launch {
            repository.progressFlow.collect { progress ->
                val needsInitialPrewarm = !initialLevelRestored
                _uiState.update { state ->
                    // Extra parking slots are strictly temporary per level session (NEVER loaded from DataStore)
                    if (!initialLevelRestored) {
                        initialLevelRestored = true
                        val stub = PuzzleLevels.placeholder(progress.currentLevel)
                        state.copy(
                            isStartupReady = true,
                            progress = progress.copy(unlockedBays = DEFAULT_UNLOCKED_BAYS),
                            currentLevel = stub,
                            unlockedExtraParkingSlots = 0,
                            sessionUnlockedBays = DEFAULT_UNLOCKED_BAYS,
                            soundEnabled = progress.soundEnabled,
                            musicEnabled = progress.musicEnabled,
                            vibrationEnabled = progress.vibrationEnabled
                        )
                    } else {
                        state.copy(
                            isStartupReady = true,
                            progress = progress.copy(unlockedBays = DEFAULT_UNLOCKED_BAYS),
                            soundEnabled = progress.soundEnabled,
                            musicEnabled = progress.musicEnabled,
                            vibrationEnabled = progress.vibrationEnabled
                        )
                    }
                }

                // Asynchronously pre-warm ONLY the player's current level off the main thread
                if (needsInitialPrewarm) {
                    val targetLvl = progress.currentLevel.coerceIn(1, PuzzleLevels.TOTAL_LEVELS)
                    viewModelScope.launch(Dispatchers.Default) {
                        val prepared = PuzzleLevels.validateOrRegenerate(PuzzleLevels.byNumber(targetLvl))
                        _uiState.update { cur ->
                            if (cur.showHomepage && cur.currentLevel.number == prepared.number && !cur.isLevelPrepared) {
                                cur.copy(
                                    currentLevel = prepared,
                                    isLevelPrepared = true,
                                    remainingVehicles = prepared.vehicles.size,
                                    totalVehicles = prepared.vehicles.size
                                )
                            } else {
                                cur
                            }
                        }
                    }
                }
            }
        }
    }

    fun onEngineReady() {
        _uiState.update { it.copy(engineReady = true) }
    }

    fun onRendererCrashed() {
        _uiState.update { state ->
            state.copy(
                engineReady = false,
                clearModeActive = false,
                isLevelLoading = !state.showHomepage,
                levelLoadProgress = if (!state.showHomepage) 0.12f else 0f,
                levelLoadError = null,
                levelLoadRequestId = if (!state.showHomepage) state.levelLoadRequestId + 1 else state.levelLoadRequestId
            )
        }
    }

    fun onEngineError(message: String) {
        showTemporaryBanner(message, isError = true)
    }

    fun startOrResumeFromHomepage() {
        val state = _uiState.value
        val maxUnlocked = state.progress.effectiveHighestUnlockedLevel()
        val targetLevelNum = state.progress.currentPlayableLevel().coerceIn(1, maxUnlocked)
        selectLevel(targetLevelNum, enterGameplay = true)
    }

    fun returnToHomepage() {
        claimLevelCompleteReward()
        levelPrepareJob?.cancel()
        _uiState.update { state ->
            ParkingSlotSessionPolicy.resetSessionSlots(state).copy(
                showHomepage = true,
                showShopScreen = false,
                returnToLevelsFromShop = false,
                isLevelLoading = false,
                isLevelPrepared = false,
                levelLoadProgress = 0f,
                levelLoadError = null,
                showSettingsDialog = false,
                showLevelsDialog = false,
                showDailyBonusDialog = false,
                showOutOfSpaceDialog = false,
                showExtraSlotDialog = false,
                activeBoosterPopup = null,
                moves = 0,
                occupiedSlots = 0,
                canUndo = false,
                clearModeActive = false,
                isLevelComplete = false,
                pendingLevelCompleteInterstitialSessionId = null,
                levelWasAlreadyCompleted = false,
                levelRewardMultiplier = 1,
                levelRewardClaimed = false,
                bannerMessage = null
            )
        }
    }

    fun selectLevel(levelNumber: Int, enterGameplay: Boolean = true) {
        if (_uiState.value.isLevelComplete && !_uiState.value.levelRewardClaimed) {
            claimLevelCompleteReward()
        }
        val clamped = levelNumber.coerceIn(1, PuzzleLevels.TOTAL_LEVELS)
        // Strictly block entering locked upcoming levels beyond the player's unlocked progression
        if (!_uiState.value.progress.isLevelUnlocked(clamped)) {
            return
        }
        val stub = PuzzleLevels.placeholder(clamped)
        levelPrepareJob?.cancel()

        _uiState.update { state ->
            val alreadyCompleted = state.progress.isLevelCompleted(clamped)
            ParkingSlotSessionPolicy.resetSessionSlots(state).copy(
                showHomepage = if (enterGameplay) false else state.showHomepage,
                showShopScreen = false,
                isLevelLoading = enterGameplay,
                isLevelPrepared = false,
                levelLoadProgress = if (enterGameplay) 0.12f else 0f,
                levelLoadError = null,
                showLevelsDialog = false,
                showSettingsDialog = false,
                showDailyBonusDialog = false,
                showCoinRewardsDialog = false,
                showOutOfSpaceDialog = false,
                showExtraSlotDialog = false,
                activeBoosterPopup = null,
                currentLevel = stub,
                moves = 0,
                occupiedSlots = 0,
                clearModeActive = false,
                remainingVehicles = 0,
                remainingPassengers = 0,
                totalVehicles = 0,
                canUndo = false,
                isLevelComplete = false,
                pendingLevelCompleteInterstitialSessionId = null,
                levelWasAlreadyCompleted = alreadyCompleted,
                levelRewardMultiplier = 1,
                levelRewardClaimed = false,
                bannerMessage = null
            )
        }

        levelPrepareJob = viewModelScope.launch {
            val generated = withContext(Dispatchers.Default) {
                PuzzleLevels.validateOrRegenerate(PuzzleLevels.byNumber(clamped))
            }
            _uiState.update { state ->
                if (state.currentLevel.number != clamped) {
                    state
                } else {
                    state.copy(
                        currentLevel = generated,
                        isLevelPrepared = true,
                        levelLoadProgress = if (enterGameplay) maxOf(state.levelLoadProgress, 0.24f) else state.levelLoadProgress,
                        levelLoadRequestId = if (enterGameplay) state.levelLoadRequestId + 1 else state.levelLoadRequestId,
                        remainingVehicles = generated.vehicles.size,
                        totalVehicles = generated.vehicles.size
                    )
                }
            }
        }

        viewModelScope.launch {
            repository.saveCurrentLevel(clamped)
        }
    }

    fun nextLevel() {
        claimLevelCompleteReward()
        val cur = _uiState.value.currentLevel.number
        val nextNum = (cur + 1).coerceAtMost(PuzzleLevels.TOTAL_LEVELS)
        if (_uiState.value.progress.isLevelUnlocked(nextNum)) {
            selectLevel(nextNum, enterGameplay = true)
        }
    }

    fun replayCurrentLevel() {
        claimLevelCompleteReward()
        selectLevel(_uiState.value.currentLevel.number, enterGameplay = true)
    }

    fun onLevelCompleteInterstitialFinished(sessionId: Int) {
        _uiState.update { state ->
            if (state.pendingLevelCompleteInterstitialSessionId == sessionId) {
                state.copy(pendingLevelCompleteInterstitialSessionId = null)
            } else {
                state
            }
        }
    }

    fun retryLevelLoad() {
        val current = _uiState.value.currentLevel
        val targetNum = current.number.coerceIn(1, PuzzleLevels.TOTAL_LEVELS)
        levelPrepareJob?.cancel()
        _uiState.update {
            it.copy(
                isLevelLoading = true,
                levelLoadProgress = 0.08f,
                levelLoadError = null
            )
        }
        levelPrepareJob = viewModelScope.launch {
            val verified = withContext(Dispatchers.Default) {
                PuzzleLevels.validateOrRegenerate(current)
            }
            _uiState.update { state ->
                if (state.currentLevel.number != targetNum) {
                    state
                } else {
                    state.copy(
                        currentLevel = verified,
                        isLevelPrepared = true,
                        isLevelLoading = true,
                        levelLoadProgress = maxOf(state.levelLoadProgress, 0.22f),
                        levelLoadError = null,
                        levelLoadRequestId = state.levelLoadRequestId + 1,
                        remainingVehicles = verified.vehicles.size,
                        totalVehicles = verified.vehicles.size
                    )
                }
            }
        }
    }

    fun onLevelLoadProgress(progress: Float) {
        _uiState.update { state ->
            if (!state.isLevelLoading) state
            else state.copy(
                levelLoadProgress = maxOf(state.levelLoadProgress, progress.coerceIn(0.05f, 0.98f)),
                levelLoadError = null
            )
        }
    }

    fun onLevelReady(levelNumber: Int, sessionId: Int, vehicleCount: Int, passengerCount: Int) {
        _uiState.update { state ->
            LevelLifecycleGuard.applyLevelReady(
                state = state,
                levelNumber = levelNumber,
                sessionId = sessionId,
                vehicleCount = vehicleCount,
                passengerCount = passengerCount
            )
        }
    }

    fun onLevelLoadError(message: String) {
        _uiState.update { state ->
            if (state.showHomepage) state
            else state.copy(
                isLevelLoading = true,
                levelLoadError = message.ifBlank { "Unable to load 3D level assets. Tap Retry." }
            )
        }
    }

    fun tryUnlockNextBay(): Int? = unlockNextBayWithCoins()

    /**
     * Deducts [UNLOCK_BAY_COST] (1,000 coins) and temporarily unlocks the next extra parking slot for the CURRENT level only.
     * Guarded by session ID & target slot checks so rapid double-taps cannot charge coins twice for the same slot.
     */
    fun unlockNextBayWithCoins(
        expectedSessionId: Int = _uiState.value.currentLevelSessionId,
        targetSlotNumber: Int? = _uiState.value.pendingUnlockTargetSlot
    ): Int? {
        var decision: ParkingSlotSessionPolicy.SlotUnlockDecision? = null
        _uiState.update { cur ->
            val result = ParkingSlotSessionPolicy.unlockWithCoins(
                state = cur,
                expectedSessionId = expectedSessionId,
                targetSlotNumber = targetSlotNumber
            )
            decision = result
            result.updatedState
        }
        val finalDecision = decision ?: return null
        val unlockedBayCount = finalDecision.unlockedSlot
        if (finalDecision.coinsToPersistSpend > 0 && unlockedBayCount != null) {
            viewModelScope.launch {
                repository.spendCoins(finalDecision.coinsToPersistSpend)
            }
        }
        finalDecision.bannerMessage?.let { msg ->
            showTemporaryBanner(msg, isError = finalDecision.isBannerError)
        }
        return unlockedBayCount
    }

    /**
     * Handles rewarded-ad completion callbacks for temporary per-level extra parking slot unlocks.
     * - Unlocks ONLY for the current level when outcome is RewardedAdOutcome.RewardEarned and session matches.
     * - Early dismiss / skip or ad load failure keeps the slot locked.
     */
    fun onRewardedAdResult(
        outcome: RewardedAdOutcome,
        expectedSessionId: Int = _uiState.value.currentLevelSessionId,
        targetSlotNumber: Int? = _uiState.value.pendingUnlockTargetSlot
    ): Int? {
        var decision: ParkingSlotSessionPolicy.SlotUnlockDecision? = null
        _uiState.update { cur ->
            val result = ParkingSlotSessionPolicy.applyRewardedAdOutcome(
                state = cur,
                outcome = outcome,
                expectedSessionId = expectedSessionId,
                targetSlotNumber = targetSlotNumber
            )
            decision = result
            result.updatedState
        }
        val finalDecision = decision ?: return null
        val unlockedBayCount = finalDecision.unlockedSlot
        finalDecision.bannerMessage?.let { msg ->
            showTemporaryBanner(msg, isError = finalDecision.isBannerError)
        }
        return unlockedBayCount
    }

    fun unlockNextBayFree(): Int? = onRewardedAdResult(RewardedAdOutcome.RewardEarned)

    fun claimDailyBonus(): Boolean {
        if (dailyBonusClaimInFlight) return false
        val today = LevelProgress.currentLocalDayIndex()
        var claimedTier: com.example.data.DailyRewardTier? = null
        _uiState.update { cur ->
            val transition = cur.progress.applyDailyBonusClaim(today)
            if (transition != null) {
                claimedTier = transition.second
                cur.copy(progress = transition.first)
            } else {
                cur
            }
        }
        val tier = claimedTier
        if (tier == null) {
            showTemporaryBanner("Daily Bonus already claimed today!", isError = false)
            return false
        }
        dailyBonusClaimInFlight = true
        showTemporaryBanner("Daily Bonus: ${tier.label}!", isError = false)
        viewModelScope.launch {
            try {
                repository.claimDailyBonus(today)
            } finally {
                dailyBonusClaimInFlight = false
            }
        }
        return true
    }

    /**
     * Grants 50 free coins strictly upon verified RewardedAdOutcome.RewardEarned completion.
     * Guarded by unique per-watch adToken to prevent duplicate coin grants.
     */
    fun onFreeCoinsAdResult(
        outcome: RewardedAdOutcome,
        adToken: String
    ): ShopPolicy.FreeCoinsAdDecision {
        var decision: ShopPolicy.FreeCoinsAdDecision? = null
        _uiState.update { cur ->
            val result = ShopPolicy.applyFreeCoinsAd(cur, outcome, adToken)
            decision = result
            result.updatedState
        }
        val finalDecision = decision ?: ShopPolicy.FreeCoinsAdDecision(_uiState.value)
        if (finalDecision.coinsAwarded > 0) {
            viewModelScope.launch {
                repository.addCoins(finalDecision.coinsAwarded)
            }
        }
        finalDecision.errorMessage?.let { msg ->
            showTemporaryBanner(msg, isError = true)
        }
        return finalDecision
    }

    /**
     * Increases the Level Completion reward multiplier (1x -> 2x -> 3x -> 4x)
     * ONLY on verified RewardedAdOutcome.RewardEarned.
     */
    fun onLevelRewardAdResult(
        outcome: RewardedAdOutcome,
        adToken: String
    ): ShopPolicy.MultiplierAdDecision {
        var decision: ShopPolicy.MultiplierAdDecision? = null
        _uiState.update { cur ->
            val result = ShopPolicy.applyLevelMultiplierAd(cur, outcome, adToken)
            decision = result
            result.updatedState
        }
        val finalDecision = decision ?: ShopPolicy.MultiplierAdDecision(
            updatedState = _uiState.value,
            newMultiplier = _uiState.value.levelRewardMultiplier,
            totalRewardCoins = ShopPolicy.totalLevelRewardCoins(_uiState.value.levelRewardMultiplier)
        )
        finalDecision.errorMessage?.let { msg ->
            showTemporaryBanner(msg, isError = true)
        }
        return finalDecision
    }

    /**
     * Claims the earned level completion reward (20 * multiplier) strictly ONCE per completion.
     */
    fun claimLevelCompleteReward(): Int {
        var decision: ShopPolicy.LevelRewardClaimDecision? = null
        _uiState.update { cur ->
            val result = ShopPolicy.claimLevelReward(cur)
            decision = result
            result.updatedState
        }
        val awarded = decision?.coinsToAward ?: 0
        if (awarded > 0) {
            viewModelScope.launch {
                repository.addCoins(awarded)
            }
        }
        return awarded
    }

    /**
     * Purchases a consumable item (Undo 100, Clear 300, Sort 500) and persists atomically.
     */
    fun purchaseShopItem(item: ShopItem): ShopPolicy.ShopPurchaseDecision {
        var decision: ShopPolicy.ShopPurchaseDecision? = null
        _uiState.update { cur ->
            val result = ShopPolicy.purchaseItem(cur, item)
            decision = result
            result.updatedState
        }
        val finalDecision = decision ?: ShopPolicy.ShopPurchaseDecision(
            updatedState = _uiState.value,
            success = false
        )
        if (finalDecision.success && finalDecision.coinsToDeduct > 0) {
            viewModelScope.launch {
                repository.purchaseShopItem(item.id, finalDecision.coinsToDeduct)
            }
        }
        return finalDecision
    }

    fun onVehicleDepartedCoins(@Suppress("UNUSED_PARAMETER") coinsEarned: Int) {
        // Coins are awarded exclusively upon completing an entire level (0 coins during gameplay)
    }

    fun onUndoCoinsDelta(@Suppress("UNUSED_PARAMETER") delta: Int) {
        // No intermediate gameplay coins are awarded, so Undo never alters coin balance
    }

    fun hasOpenPickupSlot(): Boolean {
        val s = _uiState.value
        return s.occupiedSlots < s.sessionUnlockedBays
    }

    fun openBoosterPopup(item: ShopItem) {
        _uiState.update { it.copy(activeBoosterPopup = item, clearModeActive = false) }
    }

    fun dismissBoosterPopup() {
        _uiState.update { it.copy(activeBoosterPopup = null) }
    }

    fun purchaseBoosterFromPopup(item: ShopItem): ShopPolicy.ShopPurchaseDecision {
        val decision = purchaseShopItem(item)
        if (decision.success) {
            _uiState.update { it.copy(activeBoosterPopup = null) }
            decision.message?.let { showTemporaryBanner(it, isError = false) }
        } else {
            decision.message?.let { showTemporaryBanner(it, isError = true) }
        }
        return decision
    }

    fun onBoosterAdResult(
        item: ShopItem,
        outcome: RewardedAdOutcome,
        adToken: String
    ): ShopPolicy.BoosterAdDecision {
        var decision: ShopPolicy.BoosterAdDecision? = null
        _uiState.update { cur ->
            val result = ShopPolicy.applyBoosterAd(cur, item, outcome, adToken)
            decision = result
            if (result.grantedItem != null) {
                result.updatedState.copy(activeBoosterPopup = null)
            } else {
                result.updatedState
            }
        }
        val finalDecision = decision ?: ShopPolicy.BoosterAdDecision(_uiState.value)
        if (finalDecision.grantedItem != null) {
            viewModelScope.launch {
                repository.addBooster(item.id, 1)
            }
            showTemporaryBanner("+1 ${item.title} added to inventory!", isError = false)
        } else {
            finalDecision.errorMessage?.let { showTemporaryBanner(it, isError = true) }
        }
        return finalDecision
    }

    fun tryConsumeUndoBooster(): Boolean {
        val s = _uiState.value
        if (s.progress.undoBoosters <= 0) {
            openBoosterPopup(ShopItem.UNDO)
            return false
        }
        if (!s.canUndo) {
            showTemporaryBanner("Make a move first to undo!", isError = false)
            return false
        }
        _uiState.update { cur ->
            cur.copy(progress = cur.progress.copy(undoBoosters = (cur.progress.undoBoosters - 1).coerceAtLeast(0)))
        }
        viewModelScope.launch {
            repository.decrementUndoBooster()
        }
        return true
    }

    fun canActivateClearVip(): Boolean {
        val s = _uiState.value
        if (s.clearModeActive) return true
        if (s.progress.clearBoosters <= 0) {
            openBoosterPopup(ShopItem.CLEAR)
            return false
        }
        // Let engine.js toggleClearVipMode verify whether slots are genuinely deadlocked (no valid boarding match)
        // vs. temporarily occupied while passengers are boarding or a vehicle is departing.
        return true
    }

    fun onClearModeChanged(active: Boolean) {
        _uiState.update { it.copy(clearModeActive = active) }
        if (active) {
            showTemporaryBanner("Clear Active: Tap any highlighted blocked vehicle!", isError = false)
        }
    }

    fun onClearVipConsumed() {
        _uiState.update { cur ->
            cur.copy(
                clearModeActive = false,
                progress = cur.progress.copy(clearBoosters = (cur.progress.clearBoosters - 1).coerceAtLeast(0))
            )
        }
        viewModelScope.launch {
            repository.decrementClearBooster()
        }
    }

    fun hasSortBooster(): Boolean {
        if (_uiState.value.progress.sortBoosters <= 0) {
            openBoosterPopup(ShopItem.SORT)
            return false
        }
        return true
    }

    fun onSortAppliedByEngine() {
        _uiState.update { cur ->
            cur.copy(progress = cur.progress.copy(sortBoosters = (cur.progress.sortBoosters - 1).coerceAtLeast(0)))
        }
        viewModelScope.launch {
            repository.decrementSortBooster()
        }
    }

    fun onSortUnavailable() {
        showTemporaryBanner("Park a matching vehicle in a pickup bay first to sort!", isError = false)
    }

    fun toggleSound(): Boolean {
        val next = !_uiState.value.soundEnabled
        _uiState.update { state ->
            state.copy(
                soundEnabled = next,
                progress = state.progress.copy(soundEnabled = next)
            )
        }
        viewModelScope.launch {
            repository.setSoundEnabled(next)
        }
        return next
    }

    fun toggleMusic(): Boolean {
        val next = !_uiState.value.musicEnabled
        _uiState.update { state ->
            state.copy(
                musicEnabled = next,
                progress = state.progress.copy(musicEnabled = next)
            )
        }
        viewModelScope.launch {
            repository.setMusicEnabled(next)
        }
        return next
    }

    fun toggleVibration(): Boolean {
        val next = !_uiState.value.vibrationEnabled
        _uiState.update { state ->
            state.copy(
                vibrationEnabled = next,
                progress = state.progress.copy(vibrationEnabled = next)
            )
        }
        viewModelScope.launch {
            repository.setVibrationEnabled(next)
        }
        return next
    }

    fun setShowShopScreen(show: Boolean) {
        _uiState.update { state ->
            if (show) {
                state.copy(
                    showShopScreen = true,
                    returnToLevelsFromShop = state.showLevelsDialog,
                    showSettingsDialog = false,
                    showLevelsDialog = false,
                    showDailyBonusDialog = false
                )
            } else {
                state.copy(
                    showShopScreen = false,
                    returnToLevelsFromShop = false,
                    showLevelsDialog = state.returnToLevelsFromShop
                )
            }
        }
    }

    fun setShowSettingsDialog(show: Boolean) {
        _uiState.update { it.copy(showSettingsDialog = show) }
    }

    fun setShowLevelsDialog(show: Boolean) {
        _uiState.update {
            it.copy(
                showLevelsDialog = show,
                showSettingsDialog = false,
                showShopScreen = false,
                returnToLevelsFromShop = false,
                showDailyBonusDialog = false
            )
        }
    }

    fun setShowDailyBonusDialog(show: Boolean) {
        _uiState.update { it.copy(showDailyBonusDialog = show, showCoinRewardsDialog = false) }
    }

    fun setShowCoinRewardsDialog(show: Boolean) {
        _uiState.update { it.copy(showCoinRewardsDialog = show) }
    }

    fun dismissOutOfSpaceDialog() {
        _uiState.update { it.copy(showOutOfSpaceDialog = false) }
    }

    fun setShowExtraSlotDialog(show: Boolean, targetSlot: Int? = null) {
        val state = _uiState.value
        if (show && state.sessionUnlockedBays >= MAX_UNLOCKED_BAYS) return
        val resolvedTarget = if (show) {
            val candidate = targetSlot ?: (state.sessionUnlockedBays + 1)
            candidate.coerceIn(state.sessionUnlockedBays + 1, MAX_UNLOCKED_BAYS)
        } else {
            null
        }
        _uiState.update {
            it.copy(
                showExtraSlotDialog = show,
                pendingUnlockTargetSlot = resolvedTarget
            )
        }
    }

    // --- BRIDGE CALLBACKS FROM THREE.JS ---

    fun onOutOfSpace(
        levelNumber: Int,
        sessionId: Int,
        occupiedSlots: Int,
        unlockedBays: Int,
        hasValidBoardingMatch: Boolean = false,
        anyVehicleMoving: Boolean = false
    ) {
        _uiState.update { state ->
            if (LevelLifecycleGuard.shouldShowOutOfSpace(
                    state = state,
                    levelNumber = levelNumber,
                    sessionId = sessionId,
                    occupiedSlots = occupiedSlots,
                    unlockedBays = unlockedBays,
                    hasValidBoardingMatch = hasValidBoardingMatch,
                    anyVehicleMoving = anyVehicleMoving
                )
            ) {
                state.copy(showOutOfSpaceDialog = true, clearModeActive = false)
            } else {
                state
            }
        }
    }

    fun onGameStateChanged(jsonStr: String) {
        try {
            val obj = JSONObject(jsonStr)
            val snapshot = LevelLifecycleGuard.GameStateSnapshot(
                levelNumber = obj.optInt("levelNumber", -1),
                sessionId = obj.optInt("sessionId", -1),
                moves = obj.optInt("moves", 0),
                occupiedSlots = obj.optInt("occupiedSlots", 0),
                remainingVehicles = obj.optInt("remainingVehicles", 0),
                departedVehicles = obj.optInt("departedVehicles", 0),
                remainingPassengers = obj.optInt("remainingPassengers", 0),
                totalVehicles = obj.optInt("totalVehicles", 0),
                canUndo = obj.optBoolean("canUndo", false),
                isComplete = obj.optBoolean("isComplete", false)
            )

            var shouldPersist = false
            var completedLevelNum = 0
            var completedParMoves = 10
            var completedMoves = 0

            _uiState.update { state ->
                val transition = LevelLifecycleGuard.applyGameState(state, snapshot)
                if (transition.shouldPersistCompletion) {
                    shouldPersist = true
                    completedLevelNum = state.currentLevel.number
                    completedParMoves = state.currentLevel.parMoves
                    completedMoves = snapshot.moves
                }
                transition.updatedState
            }

            if (shouldPersist && completedLevelNum > 0) {
                viewModelScope.launch {
                    // Save stars, best moves, and level progression strictly on genuine level completion;
                    // coins (10 * multiplier) are credited strictly once when claimed for first-time completions.
                    repository.recordCompletion(
                        level = completedLevelNum,
                        moves = completedMoves,
                        parMoves = completedParMoves,
                        rewardCoins = 0
                    )
                }
            }
        } catch (_: Exception) {
        }
    }

    fun onCollisionBlocked(jsonStr: String) {
        // Blocked vehicle collision is handled physically & audibly in-game without any popup, toast, or banner
    }

    private fun showTemporaryBanner(message: String, isError: Boolean) {
        _uiState.update { it.copy(bannerMessage = message, isBannerError = isError) }
        viewModelScope.launch {
            delay(2400)
            _uiState.update { state ->
                if (state.bannerMessage == message) {
                    state.copy(bannerMessage = null, isBannerError = false)
                } else {
                    state
                }
            }
        }
    }
}
