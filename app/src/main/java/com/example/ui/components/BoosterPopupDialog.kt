package com.example.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.ui.RewardedAdOutcome
import com.example.ui.ShopItem
import com.example.ui.theme.FeaturePriceTextColor
import com.example.ui.theme.featurePriceTextStyle
import kotlinx.coroutines.delay
import java.text.NumberFormat
import java.util.Locale

/**
 * Pixel-measured normalized interactive hit areas on the three exact user-uploaded
 * booster popup drawables (`popup_booster_undo.png`, `popup_booster_clear.png`,
 * `popup_booster_sort.png`).
 */
object BoosterPopupStaticLayout {
    data class Spec(
        @DrawableRes val drawableRes: Int,
        val imageWidthPx: Float,
        val imageHeightPx: Float,
        val closeXHotspot: NormalizedRect,
        val buyCoinsHotspot: NormalizedRect,
        val watchAdHotspot: NormalizedRect,
        val pricePatchRect: NormalizedRect? = null,
        val priceGradientColors: List<Color> = emptyList(),
        val priceTextColor: Color = Color(0xFF03308B)
    ) {
        val allHotspots: List<Pair<String, NormalizedRect>>
            get() = listOf(
                "booster_popup_close_button" to closeXHotspot,
                "booster_popup_buy_coins_button" to buyCoinsHotspot,
                "booster_popup_watch_ad_button" to watchAdHotspot
            )
    }

    val UNDO = Spec(
        drawableRes = R.drawable.popup_booster_undo,
        imageWidthPx = 1011f,
        imageHeightPx = 1295f,
        closeXHotspot = NormalizedRect(0.8140f, 0.0162f, 0.9960f, 0.1583f),
        buyCoinsHotspot = NormalizedRect(0.0356f, 0.7745f, 0.4906f, 0.9382f),
        watchAdHotspot = NormalizedRect(0.4975f, 0.7737f, 0.9520f, 0.9382f)
    )

    val CLEAR = Spec(
        drawableRes = R.drawable.popup_booster_clear,
        imageWidthPx = 1010f,
        imageHeightPx = 1289f,
        closeXHotspot = NormalizedRect(0.8139f, 0.0120f, 0.9960f, 0.1548f),
        buyCoinsHotspot = NormalizedRect(0.0356f, 0.7704f, 0.4851f, 0.9317f),
        watchAdHotspot = NormalizedRect(0.4941f, 0.7680f, 0.9520f, 0.9317f),
        pricePatchRect = NormalizedRect(0.242f, 0.816f, 0.434f, 0.888f),
        priceGradientColors = listOf(Color(0xFFFDEB19), Color(0xFFFED903), Color(0xFFFBC404)),
        priceTextColor = Color(0xFF03308B)
    )

    val SORT = Spec(
        drawableRes = R.drawable.popup_booster_sort,
        imageWidthPx = 1002f,
        imageHeightPx = 1376f,
        closeXHotspot = NormalizedRect(0.8164f, 0.0069f, 0.9910f, 0.1341f),
        buyCoinsHotspot = NormalizedRect(0.1727f, 0.6381f, 0.8134f, 0.7747f),
        watchAdHotspot = NormalizedRect(0.1377f, 0.7900f, 0.8483f, 0.9440f),
        pricePatchRect = NormalizedRect(0.472f, 0.668f, 0.715f, 0.748f),
        priceGradientColors = listOf(Color(0xFFFBED25), Color(0xFFFED005), Color(0xFFFDB302)),
        priceTextColor = Color(0xFF0337B6)
    )

    fun specFor(item: ShopItem): Spec = when (item) {
        ShopItem.UNDO -> UNDO
        ShopItem.CLEAR -> CLEAR
        ShopItem.SORT -> SORT
    }
}

private val BoosterGoldAccent = Color(0xFFFFE44D)

/**
 * Displays the exact uploaded static booster popup for Undo (100 coins), Clear (300 coins),
 * or Sort (500 coins), with pixel-aligned transparent interactive buttons for:
 * - Close (top-right red X)
 * - Purchase with Coins (live ShopItem.cost: 100 / 300 / 500)
 * - Watch Ad Free (+1 booster strictly upon full verified completion; 0 on skip/dismiss)
 */
@Composable
fun BoosterPurchasePopupDialog(
    item: ShopItem,
    coins: Int,
    isLoadingRewardedAd: Boolean = false,
    onBuyWithCoins: () -> Boolean,
    onWatchRewardedAd: (adToken: String, onOutcome: (RewardedAdOutcome) -> Unit) -> Unit,
    onDismiss: () -> Unit
) {
    val spec = remember(item) { BoosterPopupStaticLayout.specFor(item) }
    var adAttemptCounter by remember(item) { mutableIntStateOf(0) }
    var adFeedbackMessage by remember(item) { mutableStateOf<String?>(null) }
    var insufficientCoinsHint by remember(item) { mutableStateOf(false) }

    val haptics = LocalGameHaptics.current
    val hostView = LocalView.current

    val popupCd = when (item) {
        ShopItem.UNDO -> stringResource(R.string.cd_booster_popup_undo)
        ShopItem.CLEAR -> stringResource(R.string.cd_booster_popup_clear)
        ShopItem.SORT -> stringResource(R.string.cd_booster_popup_sort)
    }
    val closeCd = stringResource(R.string.cd_close)
    val buyCd = stringResource(R.string.cd_booster_buy_coins, item.title, item.cost)
    val watchAdCd = stringResource(R.string.cd_booster_watch_ad, item.title)

    LaunchedEffect(insufficientCoinsHint) {
        if (insufficientCoinsHint) {
            delay(2400L)
            insufficientCoinsHint = false
        }
    }

    LaunchedEffect(adFeedbackMessage) {
        if (adFeedbackMessage != null) {
            delay(2800L)
            adFeedbackMessage = null
        }
    }

    Dialog(
        onDismissRequest = {
            if (!isLoadingRewardedAd) {
                onDismiss()
            }
        },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 20.dp),
            contentAlignment = Alignment.Center
        ) {
            val imageAspect = spec.imageWidthPx / spec.imageHeightPx
            val maxCardW = (maxWidth * 0.94f).coerceAtMost(386.dp)
            val maxCardH = (maxHeight - 52.dp).coerceAtLeast(240.dp)
            val cardW = minOf(maxCardW, maxCardH * imageAspect)
            val cardH = cardW / imageAspect

            Column(
                modifier = Modifier
                    .width(cardW)
                    .testTag("booster_popup_dialog_${item.id}"),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(width = cardW, height = cardH)
                ) {
                    val closeInteraction = remember(item) { MutableInteractionSource() }
                    val buyInteraction = remember(item) { MutableInteractionSource() }
                    val watchAdInteraction = remember(item) { MutableInteractionSource() }

                    // Exact untouched uploaded booster popup artwork with preserved aspect ratio (zero crop/stretch)
                    Image(
                        painter = painterResource(id = spec.drawableRes),
                        contentDescription = popupCd,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize()
                    )

                    // Top-right Red 'X' Close Button
                    val closeRect = spec.closeXHotspot
                    Box(
                        modifier = Modifier
                            .offset(x = cardW * closeRect.left, y = cardH * closeRect.top)
                            .width((cardW * closeRect.width).coerceAtLeast(48.dp))
                            .height((cardH * closeRect.height).coerceAtLeast(48.dp))
                            .clip(CircleShape)
                            .background(Color.Transparent)
                            .semantics { contentDescription = closeCd }
                            .clickable(
                                enabled = !isLoadingRewardedAd,
                                interactionSource = closeInteraction,
                                indication = null,
                                role = Role.Button,
                                onClick = onDismiss
                            )
                            .testTag("booster_popup_close_button")
                    )

                    // Seamless live price patch updating baked digits to ShopItem.cost (Clear 300, Sort 500)
                    val pricePatch = spec.pricePatchRect
                    if (pricePatch != null && spec.priceGradientColors.size >= 2) {
                        val density = LocalDensity.current
                        val patchH = cardH * pricePatch.height
                        val priceFontSp = with(density) {
                            (patchH.toPx() * 0.88f).toSp().value.coerceIn(22f, 36f).sp
                        }
                        val formattedPrice = remember(item.cost) {
                            NumberFormat.getNumberInstance(Locale.US).format(item.cost)
                        }
                        Box(
                            modifier = Modifier
                                .offset(x = cardW * pricePatch.left, y = cardH * pricePatch.top)
                                .width(cardW * pricePatch.width)
                                .height(patchH)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Brush.verticalGradient(spec.priceGradientColors)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = formattedPrice,
                                style = featurePriceTextStyle(
                                    fontSize = priceFontSp,
                                    letterSpacing = (-0.4).sp
                                ),
                                color = FeaturePriceTextColor,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Clip,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.testTag("booster_popup_price_${item.id}")
                            )
                        }
                    }

                    // Yellow Coin Purchase Button (live ShopItem.cost: 100 / 300 / 500)
                    val buyRect = spec.buyCoinsHotspot
                    Box(
                        modifier = Modifier
                            .offset(x = cardW * buyRect.left, y = cardH * buyRect.top)
                            .width((cardW * buyRect.width).coerceAtLeast(48.dp))
                            .height((cardH * buyRect.height).coerceAtLeast(48.dp))
                            .clip(RoundedCornerShape(24.dp))
                            .background(Color.Transparent)
                            .semantics { contentDescription = buyCd }
                            .clickable(
                                enabled = !isLoadingRewardedAd,
                                interactionSource = buyInteraction,
                                indication = null,
                                role = Role.Button,
                                onClick = {
                                    val purchased = onBuyWithCoins()
                                    if (!purchased) {
                                        insufficientCoinsHint = true
                                    }
                                }
                            )
                            .testTag("booster_popup_buy_coins_button")
                    )

                    // Green "Watch Ad Free" Button -> launches real Google AdMob Rewarded Ad
                    val adRect = spec.watchAdHotspot
                    Box(
                        modifier = Modifier
                            .offset(x = cardW * adRect.left, y = cardH * adRect.top)
                            .width((cardW * adRect.width).coerceAtLeast(48.dp))
                            .height((cardH * adRect.height).coerceAtLeast(48.dp))
                            .clip(RoundedCornerShape(24.dp))
                            .background(Color.Transparent)
                            .semantics { contentDescription = watchAdCd }
                            .clickable(
                                enabled = !isLoadingRewardedAd,
                                interactionSource = watchAdInteraction,
                                indication = null,
                                role = Role.Button,
                                onClick = {
                                    haptics?.performActionClick(hostView)
                                    adFeedbackMessage = null
                                    adAttemptCounter += 1
                                    val token = "booster_${item.id}_${System.nanoTime()}_$adAttemptCounter"
                                    onWatchRewardedAd(token) { outcome ->
                                        when (outcome) {
                                            is RewardedAdOutcome.FailedToLoad -> adFeedbackMessage = outcome.reason
                                            is RewardedAdOutcome.DismissedEarly ->
                                                adFeedbackMessage = "Ad closed early — finish the video to earn +1 ${item.title}."
                                            is RewardedAdOutcome.RewardEarned -> adFeedbackMessage = null
                                        }
                                    }
                                }
                            )
                            .testTag("booster_popup_watch_ad_button")
                    )

                    // Compact loading indicator shown ONLY while an on-demand AdMob rewarded ad is fetching
                    if (isLoadingRewardedAd) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .clip(RoundedCornerShape(20.dp))
                                .background(Color(0xF00A2152))
                                .border(2.dp, BoosterGoldAccent, RoundedCornerShape(20.dp))
                                .padding(horizontal = 20.dp, vertical = 14.dp)
                                .testTag("booster_popup_ad_loading"),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                CircularProgressIndicator(
                                    color = BoosterGoldAccent,
                                    strokeWidth = 3.dp,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = stringResource(R.string.ad_loading_label),
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                                    color = Color.White
                                )
                            }
                        }
                    }
                }

                val noticeText = when {
                    adFeedbackMessage != null -> adFeedbackMessage
                    insufficientCoinsHint -> stringResource(R.string.booster_insufficient_coins, item.cost, coins)
                    else -> null
                }
                if (noticeText != null) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = Color(0xEB102E66),
                        border = BorderStroke(2.dp, BoosterGoldAccent)
                    ) {
                        Text(
                            text = noticeText,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
                            color = BoosterGoldAccent,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                        )
                    }
                }
            }
        }
    }
}
