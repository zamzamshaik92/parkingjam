package com.example.ui.components

import android.os.SystemClock
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.RewardedAdOutcome
import com.example.ui.ShopItem
import com.example.ui.ShopPolicy
import com.example.ui.theme.FeaturePriceTextColor
import com.example.ui.theme.featurePriceTextStyle
import kotlinx.coroutines.delay
import java.text.NumberFormat
import java.util.Locale

/**
 * Exact pixel-measured normalized coordinates for Image 3 (`bg_shop_static.png`, 842 x 1868).
 */
object ShopStaticLayout {
    const val IMAGE_WIDTH_PX = 842f
    const val IMAGE_HEIGHT_PX = 1868f
    const val TAP_DEBOUNCE_MS = 360L

    // Top bar interactive areas & live balance window
    val BACK_BUTTON_HOTSPOT = NormalizedRect(0.032f, 0.014f, 0.162f, 0.074f)
    val COINS_PILL_HOTSPOT = NormalizedRect(0.610f, 0.016f, 0.962f, 0.072f)
    val COINS_VALUE_WINDOW = NormalizedRect(0.718f, 0.029f, 0.865f, 0.059f)

    // 4 Card Action Buttons (Undo 100, Clear 300, Sort 500, Watch Ad +100)
    val BUY_UNDO_HOTSPOT = NormalizedRect(0.574f, 0.298f, 0.930f, 0.354f)
    val BUY_CLEAR_HOTSPOT = NormalizedRect(0.574f, 0.478f, 0.930f, 0.532f)
    val BUY_SORT_HOTSPOT = NormalizedRect(0.574f, 0.656f, 0.930f, 0.711f)
    val WATCH_AD_HOTSPOT = NormalizedRect(0.534f, 0.836f, 0.926f, 0.892f)

    // Seamless golden price windows covering baked digits on Clear ("200" -> live cost) & Sort ("300" -> live cost)
    val CLEAR_PRICE_WINDOW = NormalizedRect(0.184f, 0.494f, 0.318f, 0.522f)
    val SORT_PRICE_WINDOW = NormalizedRect(0.184f, 0.673f, 0.318f, 0.701f)

    // Clean top-right open blue space inside each booster card for live inventory counts
    val OWNED_UNDO_BADGE = NormalizedRect(0.720f, 0.207f, 0.942f, 0.238f)
    val OWNED_CLEAR_BADGE = NormalizedRect(0.720f, 0.388f, 0.942f, 0.419f)
    val OWNED_SORT_BADGE = NormalizedRect(0.720f, 0.568f, 0.942f, 0.599f)

    val ALL_HOTSPOTS: List<Pair<String, NormalizedRect>> = listOf(
        "shop_back_button" to BACK_BUTTON_HOTSPOT,
        "shop_coins_button" to COINS_PILL_HOTSPOT,
        "shop_buy_undo_button" to BUY_UNDO_HOTSPOT,
        "shop_buy_clear_button" to BUY_CLEAR_HOTSPOT,
        "shop_buy_sort_button" to BUY_SORT_HOTSPOT,
        "shop_watch_ad_coins_button" to WATCH_AD_HOTSPOT
    )
}

/**
 * Shop screen backed directly by the untouched static UI image (`bg_shop_static.png`).
 * - Undo (100 coins), Clear (300 coins), Sort (500 coins), Watch Ad (+100 coins).
 * - Displays live coin balance & actual Undo/Clear/Sort inventory counts.
 * - Disables/dims unaffordable items, shows insufficient-coins feedback, prevents accidental
 *   multi-taps, integrates the rewarded-ad flow cleanly, and returns to the previous screen on Back.
 */
@Composable
fun ShopScreen(
    coins: Int,
    undoCount: Int,
    clearCount: Int,
    sortCount: Int,
    lastPurchasedItem: ShopItem?,
    purchaseTick: Int,
    isLoadingRewardedAd: Boolean = false,
    onPurchaseItem: (ShopItem) -> ShopPolicy.ShopPurchaseDecision,
    onWatchFreeCoinsRewardedAd: (adToken: String, onOutcome: (RewardedAdOutcome) -> Unit) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var isStatusError by remember { mutableStateOf(false) }
    var adAttemptIndex by remember { mutableIntStateOf(0) }
    var lastTapMs by remember { mutableLongStateOf(0L) }

    fun runDebounced(action: () -> Unit) {
        val now = SystemClock.elapsedRealtime()
        if (now - lastTapMs >= ShopStaticLayout.TAP_DEBOUNCE_MS) {
            lastTapMs = now
            action()
        }
    }

    val haptics = LocalGameHaptics.current
    val hostView = LocalView.current

    fun startWatchAd() {
        if (isLoadingRewardedAd) return
        haptics?.performActionClick(hostView)
        adAttemptIndex += 1
        val token = "shop100_${System.nanoTime()}_$adAttemptIndex"
        onWatchFreeCoinsRewardedAd(token) { outcome ->
            when (outcome) {
                is RewardedAdOutcome.RewardEarned -> {
                    statusMessage = "+${ShopPolicy.FREE_COINS_AD_REWARD} Coins added to your balance!"
                    isStatusError = false
                }
                is RewardedAdOutcome.DismissedEarly -> {
                    statusMessage = "Ad closed early — finish the video to earn ${ShopPolicy.FREE_COINS_AD_REWARD} coins."
                    isStatusError = true
                }
                is RewardedAdOutcome.FailedToLoad -> {
                    statusMessage = outcome.reason
                    isStatusError = true
                }
            }
        }
    }

    LaunchedEffect(statusMessage) {
        if (statusMessage != null) {
            delay(2600L)
            statusMessage = null
        }
    }

    val formattedCoins = remember(coins) {
        NumberFormat.getNumberInstance(Locale.US).format(coins)
    }
    val shopTitleCd = stringResource(R.string.shop_title)
    val backCd = stringResource(R.string.cd_close)
    val addCoinsCd = stringResource(R.string.cd_add_coins)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .clipToBounds()
            .testTag("shop_screen")
    ) {
        val density = LocalDensity.current
        val availWpx = with(density) { maxWidth.toPx() }
        val availHpx = with(density) { maxHeight.toPx() }
        val bounds = StaticScreenLayout.computeBounds(
            containerWidthPx = availWpx,
            containerHeightPx = availHpx,
            imageWidthPx = ShopStaticLayout.IMAGE_WIDTH_PX,
            imageHeightPx = ShopStaticLayout.IMAGE_HEIGHT_PX,
            coverVerticalBias = 0.36f
        )

        // 1. Exact untouched static Shop artwork (bg_shop_static.png)
        StaticFullScreenArtwork(
            drawableRes = R.drawable.bg_shop_static,
            bounds = bounds,
            contentDesc = shopTitleCd
        )

        // 2. Seamless live Coin balance inside the top-right white pill
        StaticOverlaySlot(
            bounds = bounds,
            rect = ShopStaticLayout.COINS_VALUE_WINDOW
        ) { _, heightPx ->
            val coinFontSp = with(density) {
                val base = (heightPx * 0.56f).toSp().value
                val shrink = when {
                    formattedCoins.length >= 7 -> 0.74f
                    formattedCoins.length >= 6 -> 0.85f
                    else -> 1.0f
                }
                (base * shrink).coerceIn(11f, 20f).sp
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(8.dp))
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color(0xFFF6FCFE),
                                Color(0xFFE7F6FD),
                                Color(0xFFD4F1FC)
                            )
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = formattedCoins,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = coinFontSp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = (-0.3).sp
                    ),
                    color = Color(0xFF063D99),
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Clip,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.testTag("shop_coin_balance_text")
                )
            }
        }

        // 2b. Seamless live price patches reading directly from ShopItem single source of truth
        ShopPricePatch(
            bounds = bounds,
            rect = ShopStaticLayout.CLEAR_PRICE_WINDOW,
            cost = ShopItem.CLEAR.cost,
            testTag = "shop_price_clear_text"
        )
        ShopPricePatch(
            bounds = bounds,
            rect = ShopStaticLayout.SORT_PRICE_WINDOW,
            cost = ShopItem.SORT.cost,
            testTag = "shop_price_sort_text"
        )

        // 3. Live Owned Inventory Counts tucked into the clean open royal-blue top-right of each card
        ShopOwnedBadge(
            bounds = bounds,
            rect = ShopStaticLayout.OWNED_UNDO_BADGE,
            count = undoCount,
            accentBorder = Color(0xFF8BE5FF),
            testTag = "shop_owned_undo"
        )
        ShopOwnedBadge(
            bounds = bounds,
            rect = ShopStaticLayout.OWNED_CLEAR_BADGE,
            count = clearCount,
            accentBorder = Color(0xFFE9A8FF),
            testTag = "shop_owned_clear"
        )
        ShopOwnedBadge(
            bounds = bounds,
            rect = ShopStaticLayout.OWNED_SORT_BADGE,
            count = sortCount,
            accentBorder = Color(0xFF9DFCA3),
            testTag = "shop_owned_sort"
        )

        // 4. Transparent Clickable Hit Areas aligned pixel-for-pixel over Image 3's 6 controls
        StaticHitAreaButton(
            bounds = bounds,
            viewportWidthPx = availWpx,
            viewportHeightPx = availHpx,
            rect = ShopStaticLayout.BACK_BUTTON_HOTSPOT,
            shape = CircleShape,
            contentDesc = backCd,
            testTag = "shop_back_button",
            enabled = !isLoadingRewardedAd,
            onClick = { runDebounced(onBack) }
        )

        StaticHitAreaButton(
            bounds = bounds,
            viewportWidthPx = availWpx,
            viewportHeightPx = availHpx,
            rect = ShopStaticLayout.COINS_PILL_HOTSPOT,
            shape = RoundedCornerShape(50),
            contentDesc = addCoinsCd,
            testTag = "shop_coins_button",
            enabled = !isLoadingRewardedAd,
            onClick = { runDebounced(::startWatchAd) }
        )

        fun handleBuy(item: ShopItem) {
            runDebounced {
                val decision = onPurchaseItem(item)
                if (decision.success) {
                    statusMessage = "+1 ${item.title} added to inventory!"
                    isStatusError = false
                } else {
                    statusMessage = decision.message ?: "Not enough coins! Need ${item.cost} coins."
                    isStatusError = true
                }
            }
        }

        StaticHitAreaButton(
            bounds = bounds,
            viewportWidthPx = availWpx,
            viewportHeightPx = availHpx,
            rect = ShopStaticLayout.BUY_UNDO_HOTSPOT,
            shape = RoundedCornerShape(50),
            contentDesc = "Buy 1 Undo for ${ShopItem.UNDO.cost} coins",
            testTag = "shop_buy_${ShopItem.UNDO.id}_button",
            enabled = !isLoadingRewardedAd && coins >= ShopItem.UNDO.cost,
            dimWhenDisabled = !isLoadingRewardedAd && coins < ShopItem.UNDO.cost,
            onClick = { handleBuy(ShopItem.UNDO) }
        )

        StaticHitAreaButton(
            bounds = bounds,
            viewportWidthPx = availWpx,
            viewportHeightPx = availHpx,
            rect = ShopStaticLayout.BUY_CLEAR_HOTSPOT,
            shape = RoundedCornerShape(50),
            contentDesc = "Buy 1 Clear for ${ShopItem.CLEAR.cost} coins",
            testTag = "shop_buy_${ShopItem.CLEAR.id}_button",
            enabled = !isLoadingRewardedAd && coins >= ShopItem.CLEAR.cost,
            dimWhenDisabled = !isLoadingRewardedAd && coins < ShopItem.CLEAR.cost,
            onClick = { handleBuy(ShopItem.CLEAR) }
        )

        StaticHitAreaButton(
            bounds = bounds,
            viewportWidthPx = availWpx,
            viewportHeightPx = availHpx,
            rect = ShopStaticLayout.BUY_SORT_HOTSPOT,
            shape = RoundedCornerShape(50),
            contentDesc = "Buy 1 Sort for ${ShopItem.SORT.cost} coins",
            testTag = "shop_buy_${ShopItem.SORT.id}_button",
            enabled = !isLoadingRewardedAd && coins >= ShopItem.SORT.cost,
            dimWhenDisabled = !isLoadingRewardedAd && coins < ShopItem.SORT.cost,
            onClick = { handleBuy(ShopItem.SORT) }
        )

        StaticHitAreaButton(
            bounds = bounds,
            viewportWidthPx = availWpx,
            viewportHeightPx = availHpx,
            rect = ShopStaticLayout.WATCH_AD_HOTSPOT,
            shape = RoundedCornerShape(50),
            contentDesc = "Watch Ad for ${ShopPolicy.FREE_COINS_AD_REWARD} coins",
            testTag = "shop_watch_ad_coins_button",
            enabled = !isLoadingRewardedAd,
            onClick = { runDebounced(::startWatchAd) }
        )

        // 5. Floating Feedback Pill (Purchase Success / Insufficient Coins / Ad Feedback)
        AnimatedVisibility(
            visible = statusMessage != null && !isLoadingRewardedAd,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = with(density) { (bounds.offsetY + bounds.height * 0.088f).coerceAtLeast(52f).toDp() })
                .padding(horizontal = 20.dp)
        ) {
            statusMessage?.let { msg ->
                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (isStatusError) Color(0xF08B1A1A) else Color(0xF0117A2F),
                    border = BorderStroke(2.dp, if (isStatusError) Color(0xFFFFD84D) else Color(0xFFBBF7D0)),
                    shadowElevation = 8.dp,
                    modifier = Modifier.testTag(if (isStatusError) "shop_insufficient_banner" else "shop_success_banner")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (!isStatusError) {
                            Icon(
                                imageVector = Icons.Filled.CheckCircle,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
                            color = Color.White,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }

        // 6. Compact Loading Overlay shown ONLY while fetching an AdMob rewarded ad on-demand
        if (isLoadingRewardedAd) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0x8804112E))
                    .testTag("shop_ad_loading"),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = Color(0xF50A2256),
                    border = BorderStroke(2.5.dp, Color(0xFFFFE44D)),
                    shadowElevation = 14.dp
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator(
                            color = Color(0xFFFFE44D),
                            strokeWidth = 3.dp,
                            modifier = Modifier.size(22.dp)
                        )
                        Text(
                            text = stringResource(R.string.ad_loading_label),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                            color = Color.White
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ShopOwnedBadge(
    bounds: FittedImageBounds,
    rect: NormalizedRect,
    count: Int,
    accentBorder: Color,
    testTag: String
) {
    val density = LocalDensity.current
    StaticOverlaySlot(
        bounds = bounds,
        rect = rect,
        contentAlignment = Alignment.CenterEnd
    ) { _, heightPx ->
        val fontSizeSp = with(density) { (heightPx * 0.44f).toSp().value.coerceIn(10f, 13.5f).sp }
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(Color(0xCC062870))
                .border(1.2.dp, accentBorder.copy(alpha = 0.85f), RoundedCornerShape(50))
                .padding(horizontal = 9.dp, vertical = 2.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "Owned: $count",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = fontSizeSp,
                    fontWeight = FontWeight.Black
                ),
                color = Color.White,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.testTag(testTag)
            )
        }
    }
}

@Composable
private fun ShopPricePatch(
    bounds: FittedImageBounds,
    rect: NormalizedRect,
    cost: Int,
    testTag: String
) {
    val density = LocalDensity.current
    val formattedCost = remember(cost) {
        NumberFormat.getNumberInstance(Locale.US).format(cost)
    }
    StaticOverlaySlot(
        bounds = bounds,
        rect = rect,
        contentAlignment = Alignment.Center
    ) { _, heightPx ->
        val fontSizeSp = with(density) { (heightPx * 0.84f).toSp().value.coerceIn(15f, 25f).sp }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(8.dp))
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color(0xFFFAEF03),
                            Color(0xFFFEE801),
                            Color(0xFFF8C203)
                        )
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = formattedCost,
                style = featurePriceTextStyle(
                    fontSize = fontSizeSp,
                    letterSpacing = (-0.3).sp
                ),
                color = FeaturePriceTextColor,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Clip,
                textAlign = TextAlign.Center,
                modifier = Modifier.testTag(testTag)
            )
        }
    }
}
