package com.example.ui

/**
 * Consumable gameplay tools available in the Shop.
 */
enum class ShopItem(
    val id: String,
    val title: String,
    val description: String,
    val cost: Int
) {
    UNDO(
        id = "undo",
        title = "Undo",
        description = "Reverse your last move and restore the previous board state.",
        cost = 100
    ),
    CLEAR(
        id = "clear",
        title = "Clear",
        description = "Select any blocked vehicle and move it straight out of the lot.",
        cost = 300
    ),
    SORT(
        id = "sort",
        title = "Sort",
        description = "Group waiting passengers to match your active pickup vehicles.",
        cost = 500
    )
}

/**
 * Pure, deterministic state-transition rules for:
 * - Shop consumable purchases (Undo 100, Clear 300, Sort 500)
 * - Level Completion 10-coin base reward + 5x rewarded-ad multiplier (50 coins)
 * - Shop / Header +100 Free Coins rewarded-ad grants
 *
 * Guarantees zero duplicate coin claims, zero reward grants on skipped/failed ads,
 * and strict coin-balance verification before every purchase.
 */
object ShopPolicy {
    const val LEVEL_COMPLETE_BASE_COINS = 10
    const val MAX_LEVEL_MULTIPLIER = 5
    const val FREE_COINS_AD_REWARD = 100

    data class ShopPurchaseDecision(
        val updatedState: ParkGridUiState,
        val success: Boolean,
        val insufficientCoins: Boolean = false,
        val purchasedItem: ShopItem? = null,
        val coinsToDeduct: Int = 0,
        val message: String? = null
    )

    data class MultiplierAdDecision(
        val updatedState: ParkGridUiState,
        val multiplierIncreased: Boolean = false,
        val newMultiplier: Int,
        val totalRewardCoins: Int,
        val errorMessage: String? = null
    )

    data class LevelRewardClaimDecision(
        val updatedState: ParkGridUiState,
        val coinsToAward: Int = 0,
        val alreadyClaimed: Boolean = false
    )

    data class FreeCoinsAdDecision(
        val updatedState: ParkGridUiState,
        val coinsAwarded: Int = 0,
        val errorMessage: String? = null
    )

    fun totalLevelRewardCoins(multiplier: Int): Int =
        LEVEL_COMPLETE_BASE_COINS * multiplier.coerceIn(1, MAX_LEVEL_MULTIPLIER)

    fun purchaseItem(state: ParkGridUiState, item: ShopItem): ShopPurchaseDecision {
        val currentCoins = state.progress.coins
        if (currentCoins < item.cost) {
            return ShopPurchaseDecision(
                updatedState = state,
                success = false,
                insufficientCoins = true,
                message = "Not enough coins! Need ${item.cost} coins."
            )
        }

        val updatedProgress = when (item) {
            ShopItem.UNDO -> state.progress.copy(
                coins = currentCoins - item.cost,
                undoBoosters = state.progress.undoBoosters + 1
            )
            ShopItem.CLEAR -> state.progress.copy(
                coins = currentCoins - item.cost,
                clearBoosters = state.progress.clearBoosters + 1
            )
            ShopItem.SORT -> state.progress.copy(
                coins = currentCoins - item.cost,
                sortBoosters = state.progress.sortBoosters + 1
            )
        }

        return ShopPurchaseDecision(
            updatedState = state.copy(
                progress = updatedProgress,
                lastShopPurchasedItem = item,
                shopPurchaseTick = state.shopPurchaseTick + 1
            ),
            success = true,
            insufficientCoins = false,
            purchasedItem = item,
            coinsToDeduct = item.cost,
            message = "+1 ${item.title} added to inventory!"
        )
    }

    fun applyLevelMultiplierAd(
        state: ParkGridUiState,
        outcome: RewardedAdOutcome,
        adToken: String
    ): MultiplierAdDecision {
        val currentMul = state.levelRewardMultiplier.coerceIn(1, MAX_LEVEL_MULTIPLIER)
        if (!state.isLevelComplete || state.levelRewardClaimed || adToken.isBlank()) {
            return MultiplierAdDecision(
                updatedState = state,
                multiplierIncreased = false,
                newMultiplier = currentMul,
                totalRewardCoins = totalLevelRewardCoins(currentMul)
            )
        }
        if (adToken in state.consumedRewardAdTokens) {
            return MultiplierAdDecision(
                updatedState = state,
                multiplierIncreased = false,
                newMultiplier = currentMul,
                totalRewardCoins = totalLevelRewardCoins(currentMul)
            )
        }
        if (currentMul >= MAX_LEVEL_MULTIPLIER) {
            return MultiplierAdDecision(
                updatedState = state,
                multiplierIncreased = false,
                newMultiplier = MAX_LEVEL_MULTIPLIER,
                totalRewardCoins = totalLevelRewardCoins(MAX_LEVEL_MULTIPLIER)
            )
        }

        return when (outcome) {
            is RewardedAdOutcome.DismissedEarly -> MultiplierAdDecision(
                updatedState = state,
                multiplierIncreased = false,
                newMultiplier = currentMul,
                totalRewardCoins = totalLevelRewardCoins(currentMul),
                errorMessage = "Ad skipped — watch the full video to boost your reward."
            )
            is RewardedAdOutcome.FailedToLoad -> MultiplierAdDecision(
                updatedState = state,
                multiplierIncreased = false,
                newMultiplier = currentMul,
                totalRewardCoins = totalLevelRewardCoins(currentMul),
                errorMessage = outcome.reason
            )
            is RewardedAdOutcome.RewardEarned -> {
                val nextMul = MAX_LEVEL_MULTIPLIER
                val nextState = state.copy(
                    levelRewardMultiplier = nextMul,
                    consumedRewardAdTokens = state.consumedRewardAdTokens + adToken
                )
                MultiplierAdDecision(
                    updatedState = nextState,
                    multiplierIncreased = true,
                    newMultiplier = nextMul,
                    totalRewardCoins = totalLevelRewardCoins(nextMul)
                )
            }
        }
    }

    fun claimLevelReward(state: ParkGridUiState): LevelRewardClaimDecision {
        if (!state.isLevelComplete || state.levelRewardClaimed) {
            return LevelRewardClaimDecision(
                updatedState = state,
                coinsToAward = 0,
                alreadyClaimed = state.levelRewardClaimed
            )
        }
        val award = totalLevelRewardCoins(state.levelRewardMultiplier)
        val nextState = state.copy(
            levelRewardClaimed = true,
            progress = state.progress.copy(coins = state.progress.coins + award)
        )
        return LevelRewardClaimDecision(
            updatedState = nextState,
            coinsToAward = award,
            alreadyClaimed = false
        )
    }

    fun applyFreeCoinsAd(
        state: ParkGridUiState,
        outcome: RewardedAdOutcome,
        adToken: String
    ): FreeCoinsAdDecision {
        if (adToken.isBlank() || adToken in state.consumedRewardAdTokens) {
            return FreeCoinsAdDecision(
                updatedState = state,
                coinsAwarded = 0
            )
        }
        return when (outcome) {
            is RewardedAdOutcome.DismissedEarly -> FreeCoinsAdDecision(
                updatedState = state,
                coinsAwarded = 0,
                errorMessage = "Ad skipped — finish the video to earn $FREE_COINS_AD_REWARD free coins."
            )
            is RewardedAdOutcome.FailedToLoad -> FreeCoinsAdDecision(
                updatedState = state,
                coinsAwarded = 0,
                errorMessage = outcome.reason
            )
            is RewardedAdOutcome.RewardEarned -> {
                val nextState = state.copy(
                    progress = state.progress.copy(coins = state.progress.coins + FREE_COINS_AD_REWARD),
                    consumedRewardAdTokens = state.consumedRewardAdTokens + adToken,
                    freeCoinsEarnedTick = state.freeCoinsEarnedTick + 1
                )
                FreeCoinsAdDecision(
                    updatedState = nextState,
                    coinsAwarded = FREE_COINS_AD_REWARD
                )
            }
        }
    }

    data class BoosterAdDecision(
        val updatedState: ParkGridUiState,
        val grantedItem: ShopItem? = null,
        val errorMessage: String? = null
    )

    /**
     * Grants +1 Undo, Clear, or Sort booster strictly upon verified [RewardedAdOutcome.RewardEarned].
     * Guards against duplicate [adToken] callbacks and awards 0 boosters on skip or load failure.
     */
    fun applyBoosterAd(
        state: ParkGridUiState,
        item: ShopItem,
        outcome: RewardedAdOutcome,
        adToken: String
    ): BoosterAdDecision {
        if (adToken.isBlank() || adToken in state.consumedRewardAdTokens) {
            return BoosterAdDecision(updatedState = state, grantedItem = null)
        }
        return when (outcome) {
            is RewardedAdOutcome.DismissedEarly -> BoosterAdDecision(
                updatedState = state,
                grantedItem = null,
                errorMessage = "Ad skipped — watch the full video to get 1 free ${item.title}!"
            )
            is RewardedAdOutcome.FailedToLoad -> BoosterAdDecision(
                updatedState = state,
                grantedItem = null,
                errorMessage = outcome.reason
            )
            is RewardedAdOutcome.RewardEarned -> {
                val updatedProgress = when (item) {
                    ShopItem.UNDO -> state.progress.copy(undoBoosters = state.progress.undoBoosters + 1)
                    ShopItem.CLEAR -> state.progress.copy(clearBoosters = state.progress.clearBoosters + 1)
                    ShopItem.SORT -> state.progress.copy(sortBoosters = state.progress.sortBoosters + 1)
                }
                BoosterAdDecision(
                    updatedState = state.copy(
                        progress = updatedProgress,
                        consumedRewardAdTokens = state.consumedRewardAdTokens + adToken,
                        lastShopPurchasedItem = item,
                        shopPurchaseTick = state.shopPurchaseTick + 1
                    ),
                    grantedItem = item,
                    errorMessage = null
                )
            }
        }
    }
}
