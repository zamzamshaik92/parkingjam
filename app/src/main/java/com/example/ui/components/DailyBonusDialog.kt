package com.example.ui.components

import android.os.SystemClock
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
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
import com.example.R
import com.example.data.LevelProgress

/**
 * Exact pixel-measured normalized coordinates for the extracted centered Daily Bonus popup card
 * (`popup_daily_bonus_card.png`, 806 x 895).
 */
object DailyBonusStaticLayout {
    const val IMAGE_WIDTH_PX = 806f
    const val IMAGE_HEIGHT_PX = 895f
    const val TAP_DEBOUNCE_MS = 320L

    // Popup controls mapped precisely onto popup_daily_bonus_card.png
    val CLOSE_X_HOTSPOT = NormalizedRect(0.8713f, 0.0617f, 0.9801f, 0.1660f)
    val SUBTITLE_TEXT_WINDOW = NormalizedRect(0.1120f, 0.1493f, 0.8818f, 0.2056f)
    val CLAIM_BUTTON_HOTSPOT = NormalizedRect(0.1978f, 0.8623f, 0.8002f, 0.9791f)
    val CLAIM_BUTTON_FACE_WINDOW = NormalizedRect(0.2208f, 0.8769f, 0.7772f, 0.9645f)

    // Exact 7 Daily Reward Card bounding boxes measured on popup_daily_bonus_card.png
    val DAY_CARD_RECTS: List<NormalizedRect> = listOf(
        NormalizedRect(0.0660f, 0.2160f, 0.3557f, 0.4370f), // Day 1
        NormalizedRect(0.3651f, 0.2160f, 0.6548f, 0.4370f), // Day 2
        NormalizedRect(0.6475f, 0.2160f, 0.9320f, 0.4370f), // Day 3
        NormalizedRect(0.0660f, 0.4495f, 0.3557f, 0.6643f), // Day 4
        NormalizedRect(0.3651f, 0.4495f, 0.6454f, 0.6643f), // Day 5
        NormalizedRect(0.6496f, 0.4495f, 0.9341f, 0.6643f), // Day 6
        NormalizedRect(0.0660f, 0.6747f, 0.9341f, 0.8582f)  // Day 7
    )

    val PRIMARY_HOTSPOTS: List<Pair<String, NormalizedRect>> = listOf(
        "daily_bonus_close_button" to CLOSE_X_HOTSPOT,
        "daily_bonus_claim_button" to CLAIM_BUTTON_HOTSPOT
    )
}

/**
 * Centered Daily Bonus popup overlay rendered directly on top of the unchanged Homepage
 * with a subtle translucent dark backdrop scrim.
 * - Never resizes, scales, compresses, or replaces the underlying Homepage or bottom nav icons.
 * - Preserves the full 7-day reward schedule (coins + Undo/Clear/Sort boosters), claim status,
 *   active day golden glow, emerald claimed checkmarks, and red Close 'X' button.
 */
@Composable
fun DailyBonusDialog(
    progress: LevelProgress,
    onClaimDailyBonus: () -> Unit,
    onDismiss: () -> Unit,
    onOpenShop: () -> Unit = {},
    onOpenLevels: () -> Unit = {}
) {
    val isAvailable = progress.isDailyBonusAvailable()
    val activeDay = progress.nextDailyRewardDay()
    var claimDispatched by remember(progress.lastDailyClaimDay, progress.dailyStreak) {
        mutableStateOf(false)
    }
    val canClaimNow = isAvailable && !claimDispatched

    var lastTapMs by remember { mutableLongStateOf(0L) }
    fun runDebounced(action: () -> Unit) {
        val now = SystemClock.elapsedRealtime()
        if (now - lastTapMs >= DailyBonusStaticLayout.TAP_DEBOUNCE_MS) {
            lastTapMs = now
            action()
        }
    }

    val pulseAlpha by rememberInfiniteTransition(label = "daily_popup_pulse").animateFloat(
        initialValue = 0.60f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 860, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "daily_active_glow"
    )

    val haptics = LocalGameHaptics.current
    val hostView = LocalView.current
    val titleCd = stringResource(R.string.daily_bonus_title)
    val closeCd = stringResource(R.string.cd_close)
    val claimLabel = if (canClaimNow) {
        "${stringResource(R.string.action_claim_reward)} (Day $activeDay)"
    } else {
        stringResource(R.string.action_claimed_today)
    }

    // Subtle dark overlay scrim floating purely above the existing Homepage without altering its layout
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0x9E030D24))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {
                    haptics?.performLightTap(hostView)
                    runDebounced(onDismiss)
                }
            )
            .padding(horizontal = 16.dp, vertical = 20.dp)
            .testTag("daily_bonus_dialog"),
        contentAlignment = Alignment.Center
    ) {
        val density = LocalDensity.current
        val cardAspect = DailyBonusStaticLayout.IMAGE_WIDTH_PX / DailyBonusStaticLayout.IMAGE_HEIGHT_PX
        val maxCardW = (maxWidth * 0.94f).coerceAtMost(396.dp)
        // Keep comfortable top & bottom margin so the unchanged Homepage header and bottom nav remain visible
        val maxCardH = (maxHeight * 0.68f).coerceAtLeast(260.dp)
        val cardW = minOf(maxCardW, maxCardH * cardAspect)
        val cardH = cardW / cardAspect
        val cardWpx = with(density) { cardW.toPx() }
        val cardHpx = with(density) { cardH.toPx() }

        Box(
            modifier = Modifier
                .width(cardW)
                .height(cardH)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {} // Consume taps inside popup card so they do not dismiss
                )
                .testTag("daily_bonus_popup_card")
        ) {
            // 1. Crisp extracted Daily Bonus popup card artwork (transparent outside the card frame)
            Image(
                painter = painterResource(id = R.drawable.popup_daily_bonus_card),
                contentDescription = titleCd,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize()
            )

            // 2. Dynamic Subtitle Banner text (updates cleanly when activeDay != 1 or already claimed)
            if (!canClaimNow || activeDay != 1) {
                val rect = DailyBonusStaticLayout.SUBTITLE_TEXT_WINDOW
                val slotHpx = rect.height * cardHpx
                val subSp = with(density) { (slotHpx * 0.48f).toSp().value.coerceIn(10.5f, 15.5f).sp }
                Box(
                    modifier = Modifier
                        .offset(x = cardW * rect.left, y = cardH * rect.top)
                        .size(width = cardW * rect.width, height = cardH * rect.height)
                        .clip(RoundedCornerShape(50))
                        .background(
                            Brush.verticalGradient(
                                listOf(Color(0xFFFFF8DF), Color(0xFFFDF0C2), Color(0xFFF9E4A0))
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (canClaimNow) {
                            "Day $activeDay reward is ready to collect!"
                        } else {
                            "Day $activeDay collected! Return tomorrow!"
                        },
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontSize = subSp,
                            fontWeight = FontWeight.ExtraBold
                        ),
                        color = Color(0xFF0A2156),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 8.dp)
                    )
                }
            }

            // 3. Dynamic Day 1..7 State Overlays (active golden glow + emerald completion checkmarks)
            DailyBonusStaticLayout.DAY_CARD_RECTS.forEachIndexed { idx, cardRect ->
                val dayNumber = idx + 1
                val isClaimed = (!isAvailable && dayNumber <= activeDay) || (isAvailable && dayNumber < activeDay)
                val isToday = canClaimNow && dayNumber == activeDay

                Box(
                    modifier = Modifier
                        .offset(x = cardW * cardRect.left, y = cardH * cardRect.top)
                        .size(width = cardW * cardRect.width, height = cardH * cardRect.height)
                        .testTag("daily_bonus_day_${dayNumber}_card")
                ) {
                    if (dayNumber == 1 && !isToday) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(RoundedCornerShape(14.dp))
                                .border(
                                    width = 3.dp,
                                    color = if (isClaimed) Color(0xFF28D64E) else Color(0xFF399BFF),
                                    shape = RoundedCornerShape(14.dp)
                                )
                        )
                    }

                    if (isToday) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(RoundedCornerShape(14.dp))
                                .border(
                                    width = 3.dp,
                                    brush = Brush.verticalGradient(
                                        listOf(
                                            Color(0xFFFFFF99).copy(alpha = pulseAlpha),
                                            Color(0xFFFFCA00).copy(alpha = pulseAlpha),
                                            Color(0xFFFF9800).copy(alpha = pulseAlpha)
                                        )
                                    ),
                                    shape = RoundedCornerShape(14.dp)
                                )
                                .testTag("daily_bonus_active_day_$dayNumber")
                        )
                    }

                    if (isClaimed) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color(0x3616A34A))
                                .border(2.2.dp, Color(0xFF4ADE80), RoundedCornerShape(14.dp))
                        )
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(4.dp)
                                .size(20.dp)
                                .shadow(3.dp, CircleShape)
                                .clip(CircleShape)
                                .background(Brush.verticalGradient(listOf(Color(0xFF56F24E), Color(0xFF0E9F29))))
                                .border(1.6.dp, Color.White, CircleShape)
                                .testTag("daily_bonus_claimed_day_$dayNumber"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Check,
                                contentDescription = "Day $dayNumber claimed",
                                tint = Color.White,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                    }
                }
            }

            // 4. Dynamic Claim Reward button face when activeDay != 1 or already claimed
            if (!canClaimNow || activeDay != 1) {
                val rect = DailyBonusStaticLayout.CLAIM_BUTTON_FACE_WINDOW
                val btnHpx = rect.height * cardHpx
                val btnSp = with(density) { (btnHpx * 0.44f).toSp().value.coerceIn(12f, 18f).sp }
                Box(
                    modifier = Modifier
                        .offset(x = cardW * rect.left, y = cardH * rect.top)
                        .size(width = cardW * rect.width, height = cardH * rect.height)
                        .clip(RoundedCornerShape(50))
                        .background(
                            if (canClaimNow) {
                                Brush.verticalGradient(
                                    listOf(Color(0xFF48EC35), Color(0xFF15C01F), Color(0xFF0A8F14))
                                )
                            } else {
                                Brush.verticalGradient(
                                    listOf(Color(0xFF4C6FA4), Color(0xFF2D4C7F))
                                )
                            }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (canClaimNow) "▶ $claimLabel" else "✓ $claimLabel",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = btnSp,
                            fontWeight = FontWeight.Black,
                            shadow = Shadow(Color(0x99053E09), Offset(0f, 2f), 3f)
                        ),
                        color = if (canClaimNow) Color.White else Color(0xFFDCEBFF),
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            // 5. Pixel-aligned transparent interactive buttons on the popup card (Close X + Claim Reward)
            DailyBonusPopupHitButton(
                cardW = cardW,
                cardH = cardH,
                rect = DailyBonusStaticLayout.CLOSE_X_HOTSPOT,
                shape = CircleShape,
                contentDesc = closeCd,
                testTag = "daily_bonus_close_button",
                onClick = {
                    haptics?.performLightTap(hostView)
                    runDebounced(onDismiss)
                }
            )

            DailyBonusPopupHitButton(
                cardW = cardW,
                cardH = cardH,
                rect = DailyBonusStaticLayout.CLAIM_BUTTON_HOTSPOT,
                shape = RoundedCornerShape(50),
                contentDesc = claimLabel,
                testTag = "daily_bonus_claim_button",
                enabled = canClaimNow,
                onClick = {
                    if (canClaimNow) {
                        haptics?.performActionClick(hostView)
                        runDebounced {
                            claimDispatched = true
                            onClaimDailyBonus()
                        }
                    }
                }
            )
        }
    }
}

@Composable
private fun DailyBonusPopupHitButton(
    cardW: androidx.compose.ui.unit.Dp,
    cardH: androidx.compose.ui.unit.Dp,
    rect: NormalizedRect,
    shape: androidx.compose.ui.graphics.Shape,
    contentDesc: String,
    testTag: String,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val rawW = cardW * rect.width
    val rawH = cardH * rect.height
    val finalW = rawW.coerceAtLeast(48.dp)
    val finalH = rawH.coerceAtLeast(48.dp)
    val offsetX = (cardW * rect.left - (finalW - rawW) * 0.5f).coerceIn(0.dp, (cardW - finalW).coerceAtLeast(0.dp))
    val offsetY = (cardH * rect.top - (finalH - rawH) * 0.5f).coerceIn(0.dp, (cardH - finalH).coerceAtLeast(0.dp))
    val interactionSource = remember { MutableInteractionSource() }

    Box(
        modifier = Modifier
            .offset(x = offsetX, y = offsetY)
            .size(width = finalW, height = finalH)
            .clip(shape)
            .background(Color.Transparent)
            .semantics { this.contentDescription = contentDesc }
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
            .testTag(testTag)
    )
}
