package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Constraints
import com.example.ui.RewardedAdOutcome
import com.example.ui.ShopItem
import com.example.ui.ShopPolicy
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.sin

// Premium glossy 3D mobile game UI palette sampled from the target 3D reference
private val CartoonSkyTop = Color(0xFF56D8FF)
private val CartoonSkyMid = Color(0xFF1594F6)
private val CartoonSkyDeep = Color(0xFF0757C7)
private val CartoonSkyLip = Color(0xFF043A8F)
private val CartoonNavyTop = Color(0xFF215DB8)
private val CartoonNavyMid = Color(0xFF133E87)
private val CartoonNavyDeep = Color(0xFF0A2454)
private val CartoonNavyLip = Color(0xFF061638)
private val CartoonCyanRimTop = Color(0xFF8BE5FF)
private val CartoonCyanRim = Color(0xFF33BAFF)
private val CartoonGoldTop = Color(0xFFFFEE63)
private val CartoonGoldMid = Color(0xFFFFBC14)
private val CartoonGoldDeep = Color(0xFFE07D00)
private val CartoonGreenTop = Color(0xFF5FFA65)
private val CartoonGreenMid = Color(0xFF1FD436)
private val CartoonGreenDeep = Color(0xFF0C961E)
private val CartoonGreenLip = Color(0xFF075E12)

/**
 * Single unified glossy 3D golden '$' coin icon used consistently across every screen,
 * header, popup, and reward display in ParkGrid 3D — matching the exact embossed golden
 * coin artwork in the booster and Level Complete popups.
 */
@Composable
fun UnifiedGameCoinIcon(
    modifier: Modifier = Modifier,
    showShadow: Boolean = true
) {
    BoxWithConstraints(
        modifier = modifier
            .then(if (showShadow) Modifier.shadow(5.dp, CircleShape) else Modifier)
            .clip(CircleShape)
            .background(Color(0xFFB25A00)),
        contentAlignment = Alignment.Center
    ) {
        val coinDiameter = minOf(maxWidth, maxHeight)
        val lipDp = (coinDiameter * 0.055f).coerceAtLeast(1.2.dp)
        val rimDp = (coinDiameter * 0.06f).coerceIn(1.4.dp, 3.dp)
        val innerRingInset = (coinDiameter * 0.13f).coerceAtLeast(3.dp)
        val dollarFontSp = with(LocalDensity.current) {
            (coinDiameter * 0.52f).toSp()
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = lipDp)
                .clip(CircleShape)
                .background(
                    Brush.linearGradient(
                        colors = listOf(CartoonGoldTop, CartoonGoldMid, CartoonGoldDeep),
                        start = Offset(0f, 0f),
                        end = Offset(110f, 125f)
                    )
                )
                .border(rimDp, Color(0xFFFFF8B8), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            // Subtle engraved inner coin ring matching the embossed gold coin artwork
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerRingInset)
                    .border(
                        width = (coinDiameter * 0.035f).coerceIn(1.dp, 2.dp),
                        brush = Brush.verticalGradient(
                            listOf(Color(0xBBFFF9C4), Color(0x99C46200))
                        ),
                        shape = CircleShape
                    )
            )
            // Top candy-glass crescent reflection
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth(0.72f)
                    .fillMaxHeight(0.38f)
                    .padding(top = 1.5.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.White.copy(alpha = 0.62f), Color.Transparent)
                        )
                    )
            )
            Text(
                text = "$",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = dollarFontSp,
                    fontWeight = FontWeight.Black,
                    shadow = Shadow(
                        color = Color(0x88FFE999),
                        offset = Offset(0f, 1.2f),
                        blurRadius = 1.2f
                    )
                ),
                color = Color(0xFF8C4600),
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

/**
 * Premium glossy 3D top HUD bar:
 * Left: Glossy sky-blue 3D circular Settings orb with top glass highlight & press bounce
 * Center: Glossy dark-blue 3D "Level X" capsule with luminous cyan bevel & sheen
 * Right: Glossy cream-white Coin capsule with embossed 3D gold '$' coin & emerald '+'
 */
@Composable
fun ReferenceTopHud(
    levelNumber: Int,
    coins: Int,
    onOpenSettings: () -> Unit,
    onAddCoins: () -> Unit,
    modifier: Modifier = Modifier
) {
    val settingsInteraction = remember { MutableInteractionSource() }
    val settingsPress = rememberGlobalButtonPressState(settingsInteraction)

    val coinInteraction = remember { MutableInteractionSource() }
    val coinPress = rememberGlobalButtonPressState(coinInteraction)

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 2.dp)
        ) {
            // Left: Glossy 3D circular Settings button matching reference appearance, size, and position
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .size(48.dp)
                    .applyButtonPressTransform(settingsPress)
                    .shadow(if (settingsPress.isPressed) 3.dp else 7.dp, CircleShape)
                    .clip(CircleShape)
                    .background(CartoonSkyLip)
                    .border(1.5.dp, Color.White.copy(alpha = 0.78f), CircleShape)
                    .clickable(
                        interactionSource = settingsInteraction,
                        indication = null,
                        onClick = onOpenSettings
                    )
                    .testTag("settings_button")
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(bottom = if (settingsPress.isPressed) 1.5.dp else 3.dp)
                        .clip(CircleShape)
                        .background(Brush.verticalGradient(listOf(CartoonSkyTop, CartoonSkyMid, CartoonSkyDeep)))
                        .border(2.dp, Brush.verticalGradient(listOf(Color(0xFFD9F6FF), Color(0xFF3EBAFF))), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    // Top candy-glass crescent highlight
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .fillMaxWidth(0.76f)
                            .fillMaxHeight(0.42f)
                            .padding(top = 2.5.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color.White.copy(alpha = 0.62f), Color.White.copy(alpha = 0.0f))
                                )
                            )
                    )
                    Icon(
                        imageVector = Icons.Filled.Settings,
                        contentDescription = stringResource(R.string.cd_settings),
                        tint = Color.White,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }

            // Center: Horizontally dead-center glossy 3D royal-blue "Level X" capsule (informational only during gameplay)
            val levelOuterShape = RoundedCornerShape(22.dp)
            val levelInnerShape = RoundedCornerShape(20.dp)
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .heightIn(min = 48.dp)
                    .testTag("level_pill_header"),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .height(41.dp)
                        .widthIn(min = 94.dp, max = 126.dp)
                        .shadow(8.dp, levelOuterShape)
                        .clip(levelOuterShape)
                        .background(CartoonNavyLip)
                        .border(1.5.dp, CartoonCyanRimTop.copy(alpha = 0.80f), levelOuterShape)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .padding(bottom = 3.dp)
                            .clip(levelInnerShape)
                            .background(Brush.verticalGradient(listOf(CartoonNavyTop, CartoonNavyMid, CartoonNavyDeep)))
                            .border(
                                width = 2.dp,
                                brush = Brush.verticalGradient(listOf(CartoonCyanRimTop, CartoonCyanRim)),
                                shape = levelInnerShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        // Top glass reflection band sized strictly to pill width (does not stretch pill wider)
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .padding(horizontal = 6.dp, vertical = 1.5.dp),
                            contentAlignment = Alignment.TopCenter
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(14.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(
                                        Brush.verticalGradient(
                                            listOf(Color.White.copy(alpha = 0.36f), Color.White.copy(alpha = 0.0f))
                                        )
                                    )
                            )
                        }
                        Text(
                            text = stringResource(R.string.hud_level_title, levelNumber),
                            style = MaterialTheme.typography.headlineSmall.copy(
                                fontSize = 18.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 0.3.sp,
                                shadow = Shadow(
                                    color = Color(0xAA020D28),
                                    offset = Offset(0f, 2f),
                                    blurRadius = 3.5f
                                )
                            ),
                            color = Color.White,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                    }
                }
            }

            // Right: Reference Coin bar — large overlapping gold '$' coin left, live balance center, glossy green '+' right
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .heightIn(min = 48.dp)
                    .applyButtonPressTransform(coinPress)
                    .clickable(
                        interactionSource = coinInteraction,
                        indication = null,
                        onClick = onAddCoins
                    )
                    .testTag("coins_pill_button"),
                contentAlignment = Alignment.Center
            ) {
                val pillShape = RoundedCornerShape(20.dp)
                val formattedCoins = remember(coins) {
                    NumberFormat.getNumberInstance(Locale.US).format(coins)
                }

                Box(contentAlignment = Alignment.CenterStart) {
                    // Glossy cream-white coin balance pill
                    Row(
                        modifier = Modifier
                            .padding(start = 12.dp, end = 4.dp)
                            .height(34.dp)
                            .shadow(if (coinPress.isPressed) 2.5.dp else 5.dp, pillShape)
                            .clip(pillShape)
                            .background(Color(0xFFBBD3EB))
                            .padding(bottom = if (coinPress.isPressed) 1.dp else 2.dp)
                            .clip(pillShape)
                            .background(Brush.verticalGradient(listOf(Color(0xFFFFFFFF), Color(0xFFEEF5FF))))
                            .border(1.6.dp, Color.White, pillShape)
                            .padding(start = 28.dp, end = 30.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = formattedCoins,
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontSize = 15.5.sp,
                                fontWeight = FontWeight.ExtraBold
                            ),
                            color = Color(0xFF162442),
                            maxLines = 1,
                            softWrap = false
                        )
                    }

                    // Left: Unified glossy 3D golden '$' coin slightly taller than pill
                    UnifiedGameCoinIcon(
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .size(38.dp)
                    )

                    // Right: Glossy emerald-green '+' circular button docked cleanly on right edge
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .size(30.dp)
                            .shadow(4.dp, CircleShape)
                            .clip(CircleShape)
                            .background(CartoonGreenLip)
                            .padding(bottom = 1.5.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.verticalGradient(
                                    listOf(CartoonGreenTop, CartoonGreenMid, CartoonGreenDeep)
                                )
                            )
                            .border(1.6.dp, Color(0xFFD9FFE0), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .fillMaxWidth(0.70f)
                                .fillMaxHeight(0.38f)
                                .padding(top = 1.5.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.verticalGradient(
                                        listOf(Color.White.copy(alpha = 0.55f), Color.Transparent)
                                    )
                                )
                        )
                        Icon(
                            imageVector = Icons.Filled.Add,
                            contentDescription = stringResource(R.string.cd_add_coins),
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Interactive glossy 3D "+ Unlock" overlays aligned strictly inside Pickup Bays #5 and #6
 * (Slots 1..4 = Normal parking; Slots 5 & 6 = Unlockable slots).
 * Transparent touch hit-areas aligned directly to the solid 3D locked parking slot panels
 * (Slots 5 & 6) rendered on the parking-slot platform inside Three.js (`buildLockedSlotPanels`).
 *
 * All visuals, depth occlusion, and solid blocking collisions live strictly in the 3D scene so
 * vehicles driving along the road NEVER pass underneath a floating 2D UI overlay.
 */
@Composable
fun PickupBayUnlockOverlays(
    unlockedBays: Int,
    onUnlockSlot: (Int) -> Unit,
    onSlotPressChanged: (Int, Boolean) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier
) {
    if (unlockedBays >= 6) return

    val unlockContentDesc = stringResource(R.string.cd_unlock_bay)

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val screenW = maxWidth
        val screenH = maxHeight

        // Exact PICKUP_SLOTS_NORM bounds matching the solid 3D locked panels in engine.js
        data class LockedSlotHitRect(
            val slotIdx: Int,
            val leftFrac: Float,
            val rightFrac: Float,
            val topFrac: Float,
            val bottomFrac: Float
        )

        val hitRects = listOf(
            LockedSlotHitRect(
                slotIdx = 4,
                leftFrac = 0.6235f,
                rightFrac = 0.7307f,
                topFrac = 0.2867f,
                bottomFrac = 0.3548f
            ),
            LockedSlotHitRect(
                slotIdx = 5,
                leftFrac = 0.7416f,
                rightFrac = 0.8488f,
                topFrac = 0.2867f,
                bottomFrac = 0.3548f
            )
        )

        for (rect in hitRects) {
            if (rect.slotIdx >= unlockedBays) {
                val slotNumber = rect.slotIdx + 1
                val slotInteraction = remember(rect.slotIdx) { MutableInteractionSource() }
                val slotPress = rememberGlobalButtonPressState(slotInteraction)

                LaunchedEffect(rect.slotIdx, slotPress.isPressed) {
                    onSlotPressChanged(rect.slotIdx, slotPress.isPressed)
                }
                DisposableEffect(rect.slotIdx) {
                    onDispose {
                        onSlotPressChanged(rect.slotIdx, false)
                    }
                }

                Box(
                    modifier = Modifier
                        .offset(
                            x = screenW * rect.leftFrac,
                            y = screenH * rect.topFrac
                        )
                        .width(screenW * (rect.rightFrac - rect.leftFrac))
                        .height(screenH * (rect.bottomFrac - rect.topFrac))
                        .background(Color.Transparent)
                        .semantics { contentDescription = unlockContentDesc }
                        .clickable(
                            interactionSource = slotInteraction,
                            indication = null,
                            onClick = { onUnlockSlot(slotNumber) }
                        )
                        .testTag("unlock_bay_${slotNumber}_button")
                )
            }
        }
    }
}

/**
 * Glossy 3D mobile-game bottom booster bar with equal-sized Undo, Clear, and Sort buttons,
 * premium colourful 3D icons, zero VIP/price labels, and top-right quantity / green (+) badges:
 * - When count > 0: displays remaining count at top-right corner
 * - When count == 0: replaces count with a glossy green (+) orb that opens the booster popup
 */
@Composable
fun ReferenceBottomActionBar(
    canUndo: Boolean,
    undoCount: Int,
    clearCount: Int,
    sortCount: Int,
    coins: Int = 0,
    clearModeActive: Boolean = false,
    onUndo: () -> Unit,
    onClearVip: () -> Unit,
    onSort: () -> Unit,
    onOpenBoosterPopup: (ShopItem) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val undoCd = stringResource(R.string.cd_undo)
    val clearCd = stringResource(R.string.cd_clear_booster)
    val sortCd = stringResource(R.string.cd_sort)
    val undoAddCd = stringResource(R.string.cd_booster_add, ShopItem.UNDO.title)
    val clearAddCd = stringResource(R.string.cd_booster_add, ShopItem.CLEAR.title)
    val sortAddCd = stringResource(R.string.cd_booster_add, ShopItem.SORT.title)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 316.dp)
            .padding(start = 24.dp, end = 24.dp, top = 8.dp, bottom = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        // 1. UNDO — Equal-size Glossy 3D Blue Button (#00C8FF -> #0755E8)
        Box(modifier = Modifier.weight(1f)) {
            Premium3DActionButton(
                label = stringResource(R.string.action_undo),
                enabled = true,
                dimmed = undoCount > 0 && !canUndo,
                testTag = "undo_button",
                topColor = Color(0xFF00C8FF),
                midColor = Color(0xFF0390F4),
                bottomColor = Color(0xFF0755E8),
                baseLipColor = Color(0xFF043496),
                rimTopColor = Color(0xFFD6F7FF),
                rimBottomColor = Color(0xFF3CC2FF),
                onClick = {
                    if (undoCount <= 0) onOpenBoosterPopup(ShopItem.UNDO) else onUndo()
                },
                modifier = Modifier.fillMaxWidth(),
                iconContent = {
                    Undo3DArrowGlyph(
                        contentDesc = undoCd,
                        modifier = Modifier.size(width = 28.dp, height = 22.dp)
                    )
                }
            )
            BoosterCornerBadge(
                count = undoCount,
                accentTop = Color(0xFF2ED5FF),
                accentMid = Color(0xFF0C86F2),
                accentBottom = Color(0xFF064DC4),
                shadowColor = Color(0x99021C58),
                addContentDesc = undoAddCd,
                countTestTag = "undo_count_badge",
                addTestTag = "undo_add_badge",
                onAddClick = { onOpenBoosterPopup(ShopItem.UNDO) },
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 5.dp, y = (-8).dp)
            )
        }

        // 2. CLEAR — Equal-size Glossy 3D Purple/Magenta Button (#E52BFF -> #8500D8), zero VIP label
        Box(modifier = Modifier.weight(1f)) {
            Premium3DActionButton(
                label = if (clearModeActive) stringResource(R.string.action_tap_car) else stringResource(R.string.action_clear),
                enabled = true,
                dimmed = false,
                testTag = "clear_vip_button",
                topColor = if (clearModeActive) Color(0xFFFFF06B) else Color(0xFFE52BFF),
                midColor = if (clearModeActive) Color(0xFFF59E0B) else Color(0xFFB512EC),
                bottomColor = if (clearModeActive) Color(0xFFC2410C) else Color(0xFF8500D8),
                baseLipColor = if (clearModeActive) Color(0xFF7C2D12) else Color(0xFF4F008A),
                rimTopColor = if (clearModeActive) Color(0xFFFFFBE0) else Color(0xFFFCD9FF),
                rimBottomColor = if (clearModeActive) Color(0xFFFDE047) else Color(0xFFD06BFF),
                onClick = {
                    if (!clearModeActive && clearCount <= 0) {
                        onOpenBoosterPopup(ShopItem.CLEAR)
                    } else {
                        onClearVip()
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                iconContent = {
                    Clear3DCarRemoveGlyph(
                        contentDesc = clearCd,
                        modifier = Modifier.size(width = 30.dp, height = 22.dp)
                    )
                }
            )
            BoosterCornerBadge(
                count = clearCount,
                accentTop = Color(0xFFE95EFF),
                accentMid = Color(0xFFB31EE8),
                accentBottom = Color(0xFF6B0CA8),
                shadowColor = Color(0x9935005C),
                addContentDesc = clearAddCd,
                countTestTag = "clear_count_badge",
                addTestTag = "clear_add_badge",
                onAddClick = { onOpenBoosterPopup(ShopItem.CLEAR) },
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 5.dp, y = (-8).dp)
            )
        }

        // 3. SORT — Equal-size Glossy 3D Vibrant Green Button (#37F500 -> #00A82A)
        Box(modifier = Modifier.weight(1f)) {
            Premium3DActionButton(
                label = stringResource(R.string.action_sort),
                enabled = true,
                dimmed = false,
                testTag = "sort_button",
                topColor = Color(0xFF37F500),
                midColor = Color(0xFF19D016),
                bottomColor = Color(0xFF00A82A),
                baseLipColor = Color(0xFF006418),
                rimTopColor = Color(0xFFD8FFCB),
                rimBottomColor = Color(0xFF4BE857),
                onClick = {
                    if (sortCount <= 0) onOpenBoosterPopup(ShopItem.SORT) else onSort()
                },
                modifier = Modifier.fillMaxWidth(),
                iconContent = {
                    Sort3DPassengersGlyph(
                        contentDesc = sortCd,
                        modifier = Modifier.size(width = 32.dp, height = 22.dp)
                    )
                }
            )
            BoosterCornerBadge(
                count = sortCount,
                accentTop = Color(0xFF49FA3C),
                accentMid = Color(0xFF14BD22),
                accentBottom = Color(0xFF008A22),
                shadowColor = Color(0x99003B0B),
                addContentDesc = sortAddCd,
                countTestTag = "sort_count_badge",
                addTestTag = "sort_add_badge",
                onAddClick = { onOpenBoosterPopup(ShopItem.SORT) },
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 5.dp, y = (-8).dp)
            )
        }
    }
}

/**
 * Top-right booster inventory corner indicator:
 * - count > 0: compact glossy numbered pill displaying remaining stock
 * - count == 0: glossy emerald green (+) orb that directly opens the matching booster popup
 */
@Composable
private fun BoosterCornerBadge(
    count: Int,
    accentTop: Color,
    accentMid: Color,
    accentBottom: Color,
    shadowColor: Color,
    addContentDesc: String,
    countTestTag: String,
    addTestTag: String,
    onAddClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (count > 0) {
        Box(
            modifier = modifier
                .shadow(4.dp, RoundedCornerShape(10.dp))
                .clip(RoundedCornerShape(10.dp))
                .background(Brush.verticalGradient(listOf(accentTop, accentMid, accentBottom)))
                .border(1.5.dp, Color.White, RoundedCornerShape(10.dp))
                .padding(horizontal = 6.5.dp, vertical = 1.5.dp)
                .testTag(countTestTag),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "$count",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Black,
                    shadow = Shadow(shadowColor, Offset(0f, 1f), 1.5f)
                ),
                color = Color.White,
                maxLines = 1,
                softWrap = false
            )
        }
    } else {
        val addInteraction = remember { MutableInteractionSource() }
        val addPress = rememberGlobalButtonPressState(addInteraction)
        Box(
            modifier = modifier
                .size(24.dp)
                .applyButtonPressTransform(addPress)
                .shadow(if (addPress.isPressed) 2.dp else 5.dp, CircleShape)
                .clip(CircleShape)
                .background(CartoonGreenLip)
                .padding(bottom = if (addPress.isPressed) 0.8.dp else 1.6.dp)
                .clip(CircleShape)
                .background(
                    Brush.verticalGradient(
                        listOf(CartoonGreenTop, CartoonGreenMid, CartoonGreenDeep)
                    )
                )
                .border(1.6.dp, Color.White, CircleShape)
                .semantics { contentDescription = addContentDesc }
                .clickable(
                    interactionSource = addInteraction,
                    indication = null,
                    role = Role.Button,
                    onClick = onAddClick
                )
                .testTag(addTestTag),
            contentAlignment = Alignment.Center
        ) {
            // Top candy-glass gloss crescent
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth(0.72f)
                    .fillMaxHeight(0.40f)
                    .padding(top = 1.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.White.copy(alpha = 0.62f), Color.Transparent)
                        )
                    )
            )
            Icon(
                imageVector = Icons.Filled.Add,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(15.dp)
            )
        }
    }
}

/**
 * Glossy 3D curved backward Undo arrow with bevel depth, cyan-white candy gradient,
 * bright specular edge highlight, and crisp golden motion glint.
 */
@Composable
internal fun Undo3DArrowGlyph(
    contentDesc: String,
    modifier: Modifier = Modifier
) {
    Canvas(
        modifier = modifier.semantics { contentDescription = contentDesc }
    ) {
        val w = size.width
        val h = size.height

        fun buildArrowPath(dy: Float): Path = Path().apply {
            moveTo(w * 0.44f, h * 0.06f + dy)
            lineTo(w * 0.10f, h * 0.40f + dy)
            lineTo(w * 0.44f, h * 0.72f + dy)
            lineTo(w * 0.44f, h * 0.53f + dy)
            cubicTo(
                w * 0.65f, h * 0.52f + dy,
                w * 0.78f, h * 0.63f + dy,
                w * 0.74f, h * 0.91f + dy
            )
            cubicTo(
                w * 0.92f, h * 0.76f + dy,
                w * 0.93f, h * 0.24f + dy,
                w * 0.44f, h * 0.24f + dy
            )
            close()
        }

        // Deep 3D extrusion shadow
        drawPath(
            path = buildArrowPath(h * 0.11f),
            color = Color(0x88001A52)
        )
        // Mid royal-blue bevel lip
        drawPath(
            path = buildArrowPath(h * 0.055f),
            color = Color(0xFF0A48B8)
        )
        // Glossy white-to-ice-cyan 3D face
        drawPath(
            path = buildArrowPath(0f),
            brush = Brush.verticalGradient(
                listOf(Color(0xFFFFFFFF), Color(0xFFE7FBFF), Color(0xFFBAE8FF))
            )
        )
        // Crisp luminous outline for 3D pop
        drawPath(
            path = buildArrowPath(0f),
            color = Color(0xFF08398C),
            style = Stroke(width = h * 0.055f, join = StrokeJoin.Round)
        )
        // Specular top-edge glint along curved arc
        val glossPath = Path().apply {
            moveTo(w * 0.42f, h * 0.20f)
            lineTo(w * 0.22f, h * 0.38f)
            moveTo(w * 0.49f, h * 0.31f)
            cubicTo(w * 0.69f, h * 0.31f, w * 0.80f, h * 0.41f, w * 0.81f, h * 0.58f)
        }
        drawPath(
            path = glossPath,
            color = Color.White.copy(alpha = 0.88f),
            style = Stroke(width = h * 0.065f, cap = StrokeCap.Round)
        )
        // Warm golden sparkle glint
        val sx = w * 0.86f
        val sy = h * 0.18f
        val sr = h * 0.13f
        val sparkle = Path().apply {
            moveTo(sx, sy - sr)
            quadraticTo(sx, sy, sx + sr, sy)
            quadraticTo(sx, sy, sx, sy + sr)
            quadraticTo(sx, sy, sx - sr, sy)
            quadraticTo(sx, sy, sx, sy - sr)
            close()
        }
        drawPath(sparkle, color = Color(0xFFFFF480))
    }
}

/**
 * Glossy 3D front-facing car icon with sculpted colour accents, luminous cyan windshield,
 * glowing golden headlights, deep 3D shadow lip, and crisp golden sparkles.
 */
@Composable
internal fun Clear3DCarRemoveGlyph(
    contentDesc: String,
    modifier: Modifier = Modifier
) {
    Canvas(
        modifier = modifier.semantics { contentDescription = contentDesc }
    ) {
        val w = size.width
        val h = size.height
        val carW = w * 0.74f
        val leftX = w * 0.09f

        fun drawFourPointSparkle(cx: Float, cy: Float, r: Float, color: Color) {
            val p = Path().apply {
                moveTo(cx, cy - r)
                quadraticTo(cx, cy, cx + r, cy)
                quadraticTo(cx, cy, cx, cy + r)
                quadraticTo(cx, cy, cx - r, cy)
                quadraticTo(cx, cy, cx, cy - r)
                close()
            }
            drawPath(path = p, color = color)
        }

        // Deep 3D drop shadow
        val shadowDy = h * 0.09f
        drawRoundRect(
            color = Color(0x77290057),
            topLeft = Offset(leftX, h * 0.44f + shadowDy),
            size = Size(carW, h * 0.36f),
            cornerRadius = CornerRadius(h * 0.13f, h * 0.13f)
        )

        // Wheels (3D glossy charcoal tyres with subtle highlight)
        val wheelW = carW * 0.18f
        val wheelH = h * 0.20f
        drawRoundRect(
            color = Color(0xFF2C094B),
            topLeft = Offset(leftX + carW * 0.08f, h * 0.70f),
            size = Size(wheelW, wheelH),
            cornerRadius = CornerRadius(wheelW * 0.36f, wheelW * 0.36f)
        )
        drawRoundRect(
            color = Color(0xFF2C094B),
            topLeft = Offset(leftX + carW * 0.74f, h * 0.70f),
            size = Size(wheelW, wheelH),
            cornerRadius = CornerRadius(wheelW * 0.36f, wheelW * 0.36f)
        )

        // Side mirrors
        drawRoundRect(
            color = Color(0xFFFFE5FF),
            topLeft = Offset(leftX - carW * 0.06f, h * 0.38f),
            size = Size(carW * 0.12f, h * 0.11f),
            cornerRadius = CornerRadius(h * 0.05f, h * 0.05f)
        )
        drawRoundRect(
            color = Color(0xFFFFE5FF),
            topLeft = Offset(leftX + carW * 0.94f, h * 0.38f),
            size = Size(carW * 0.12f, h * 0.11f),
            cornerRadius = CornerRadius(h * 0.05f, h * 0.05f)
        )

        // Glossy white-to-lavender 3D car cabin roof
        val cabinPath = Path().apply {
            moveTo(leftX + carW * 0.09f, h * 0.48f)
            lineTo(leftX + carW * 0.20f, h * 0.17f)
            quadraticTo(leftX + carW * 0.50f, h * 0.10f, leftX + carW * 0.80f, h * 0.17f)
            lineTo(leftX + carW * 0.91f, h * 0.48f)
            close()
        }
        drawPath(
            path = cabinPath,
            brush = Brush.verticalGradient(listOf(Color.White, Color(0xFFF6DCFF)))
        )

        // Sky-blue glossy tinted windshield with diagonal shine
        val windshieldPath = Path().apply {
            moveTo(leftX + carW * 0.19f, h * 0.44f)
            lineTo(leftX + carW * 0.26f, h * 0.23f)
            lineTo(leftX + carW * 0.74f, h * 0.23f)
            lineTo(leftX + carW * 0.81f, h * 0.44f)
            close()
        }
        drawPath(
            path = windshieldPath,
            brush = Brush.verticalGradient(listOf(Color(0xFF47D7FF), Color(0xFF1476E8)))
        )

        // Lower sculpted 3D car body with white-to-lavender bevel gradient
        drawRoundRect(
            brush = Brush.verticalGradient(listOf(Color.White, Color(0xFFF5D8FF), Color(0xFFE3B4FF))),
            topLeft = Offset(leftX, h * 0.44f),
            size = Size(carW, h * 0.34f),
            cornerRadius = CornerRadius(h * 0.12f, h * 0.12f)
        )
        // Subtle front grille bar
        drawRoundRect(
            color = Color(0xFF7B19B8),
            topLeft = Offset(leftX + carW * 0.34f, h * 0.55f),
            size = Size(carW * 0.32f, h * 0.12f),
            cornerRadius = CornerRadius(h * 0.05f, h * 0.05f)
        )

        // Glowing golden-yellow headlights for colourful 3D appeal
        drawCircle(
            color = Color(0xFFFFE548),
            radius = h * 0.088f,
            center = Offset(leftX + carW * 0.18f, h * 0.60f)
        )
        drawCircle(
            color = Color(0xFFFFE548),
            radius = h * 0.088f,
            center = Offset(leftX + carW * 0.82f, h * 0.60f)
        )
        drawCircle(
            color = Color.White.copy(alpha = 0.75f),
            radius = h * 0.036f,
            center = Offset(leftX + carW * 0.16f, h * 0.57f)
        )
        drawCircle(
            color = Color.White.copy(alpha = 0.75f),
            radius = h * 0.036f,
            center = Offset(leftX + carW * 0.80f, h * 0.57f)
        )

        // Crisp bright golden & white sparkles
        drawFourPointSparkle(w * 0.89f, h * 0.18f, h * 0.15f, Color(0xFFFFF480))
        drawFourPointSparkle(w * 0.94f, h * 0.42f, h * 0.085f, Color(0xFFFFFFFF))
    }
}

/**
 * Glossy 3D Sort icon with vibrant opposing swap arrows and colourful 3D glossy toy passenger
 * silhouettes (matching the Sort popup's blue/gold/white glossy aesthetic).
 */
@Composable
internal fun Sort3DPassengersGlyph(
    contentDesc: String,
    modifier: Modifier = Modifier
) {
    Canvas(
        modifier = modifier.semantics { contentDescription = contentDesc }
    ) {
        val w = size.width
        val h = size.height
        val shadowDy = h * 0.08f
        val stroke = Stroke(width = h * 0.13f, cap = StrokeCap.Round, join = StrokeJoin.Round)

        fun drawArrows(topColor: Color, botColor: Color, dy: Float) {
            val topArrow = Path().apply {
                moveTo(w * 0.48f, h * 0.31f + dy)
                lineTo(w * 0.16f, h * 0.31f + dy)
                moveTo(w * 0.27f, h * 0.16f + dy)
                lineTo(w * 0.14f, h * 0.31f + dy)
                lineTo(w * 0.27f, h * 0.46f + dy)
            }
            drawPath(topArrow, color = topColor, style = stroke)

            val botArrow = Path().apply {
                moveTo(w * 0.08f, h * 0.66f + dy)
                lineTo(w * 0.40f, h * 0.66f + dy)
                moveTo(w * 0.29f, h * 0.51f + dy)
                lineTo(w * 0.42f, h * 0.66f + dy)
                lineTo(w * 0.29f, h * 0.81f + dy)
            }
            drawPath(botArrow, color = botColor, style = stroke)
        }

        // Arrow 3D drop shadows
        drawArrows(Color(0x77003D0A), Color(0x77003D0A), shadowDy)
        // Bright white top arrow & warm golden-yellow bottom arrow for high-contrast colourful 3D pop
        drawArrows(Color.White, Color(0xFFFFF266), 0f)

        // Passenger 3D figure on right with glossy gradient & specular dot
        val personCx = w * 0.75f
        val bodyPathShadow = Path().apply {
            moveTo(w * 0.54f, h * 0.90f + shadowDy * 0.7f)
            cubicTo(
                w * 0.54f, h * 0.56f + shadowDy * 0.7f,
                w * 0.96f, h * 0.56f + shadowDy * 0.7f,
                w * 0.96f, h * 0.90f + shadowDy * 0.7f
            )
            close()
        }
        drawCircle(
            color = Color(0x77003D0A),
            radius = h * 0.22f,
            center = Offset(personCx, h * 0.30f + shadowDy)
        )
        drawPath(bodyPathShadow, color = Color(0x77003D0A))

        val bodyPath = Path().apply {
            moveTo(w * 0.54f, h * 0.88f)
            cubicTo(
                w * 0.54f, h * 0.54f,
                w * 0.96f, h * 0.54f,
                w * 0.96f, h * 0.88f
            )
            close()
        }
        drawPath(
            path = bodyPath,
            brush = Brush.verticalGradient(listOf(Color.White, Color(0xFFE0FFE6), Color(0xFFB5F5C2)))
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color.White, Color(0xFFE6FFEA), Color(0xFFB8F5C4)),
                center = Offset(personCx - h * 0.06f, h * 0.24f),
                radius = h * 0.28f
            ),
            radius = h * 0.215f,
            center = Offset(personCx, h * 0.30f)
        )
        // Gloss highlight on head
        drawCircle(
            color = Color.White.copy(alpha = 0.85f),
            radius = h * 0.065f,
            center = Offset(personCx - h * 0.07f, h * 0.23f)
        )
    }
}

@Composable
private fun Premium3DActionButton(
    label: String,
    enabled: Boolean,
    dimmed: Boolean,
    testTag: String,
    topColor: Color,
    midColor: Color,
    bottomColor: Color,
    baseLipColor: Color,
    rimTopColor: Color,
    rimBottomColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    iconContent: @Composable () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressState = rememberGlobalButtonPressState(
        interactionSource = interactionSource,
        enabled = enabled
    )
    val lipDepth by animateDpAsState(
        targetValue = if (pressState.isPressed) 1.5.dp else 3.8.dp,
        animationSpec = tween(durationMillis = GlobalButtonPressDefaults.DURATION_MS, easing = FastOutSlowInEasing),
        label = "booster_lip"
    )

    val outerShape = RoundedCornerShape(20.dp)
    val innerShape = RoundedCornerShape(18.dp)
    val contentAlpha = if (dimmed) 0.84f else 1f

    Box(
        modifier = modifier
            .height(49.dp)
            .applyButtonPressTransform(pressState)
            .alpha(contentAlpha)
            .shadow(elevation = if (pressState.isPressed) 3.dp else 10.dp, shape = outerShape, clip = false)
            .clip(outerShape)
            .background(baseLipColor)
            .border(1.5.dp, Color.White.copy(alpha = 0.72f), outerShape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                onClick = onClick
            )
            .testTag(testTag)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = lipDepth)
                .clip(innerShape)
                .background(Brush.verticalGradient(listOf(topColor, midColor, bottomColor)))
                .border(
                    width = 1.8.dp,
                    brush = Brush.verticalGradient(listOf(rimTopColor, rimBottomColor)),
                    shape = innerShape
                )
        ) {
            // Crisp upper candy-glass specular highlight dome matching Image 2
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.47f)
                    .padding(horizontal = 4.dp, vertical = 1.5.dp)
                    .clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp, bottomStart = 20.dp, bottomEnd = 20.dp))
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color.White.copy(alpha = 0.60f),
                                Color.White.copy(alpha = 0.18f),
                                Color.White.copy(alpha = 0.0f)
                            )
                        )
                    )
            )

            // Subtle lower inner rim bounce light for 3D bevel depth
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(6.dp)
                    .padding(horizontal = 8.dp, vertical = 1.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, Color.White.copy(alpha = 0.24f))
                        )
                    )
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 4.dp, vertical = 2.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    iconContent()
                }
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.25.sp,
                        shadow = Shadow(
                            color = Color(0xBB001233),
                            offset = Offset(0f, 1.3f),
                            blurRadius = 2.5f
                        )
                    ),
                    color = Color.White,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

@Composable
fun FloatingStatusBanner(
    message: String?,
    isError: Boolean,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = message != null,
        enter = fadeIn() + slideInVertically { -it / 2 },
        exit = fadeOut() + slideOutVertically { -it / 2 },
        modifier = modifier
    ) {
        if (message != null) {
            Surface(
                color = if (isError) Color(0xE6D92626) else Color(0xE61169E6),
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(2.dp, Color.White),
                shadowElevation = 6.dp
            ) {
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }
        }
    }
}

private data class ConfettiSpec(
    val xFrac: Float,
    val yOffset: Float,
    val speed: Float,
    val swayAmp: Float,
    val swayFreq: Float,
    val widthDp: Float,
    val heightDp: Float,
    val spinSpeed: Float,
    val color: Color
)

/**
 * Pixel-measured normalized hit areas & dynamic label slots on `popup_level_complete.png` (840 x 899),
 * extracted verbatim from the user's attached Level Completed popup design.
 */
object LevelCompleteStaticLayout {
    const val IMAGE_WIDTH_PX = 840f
    const val IMAGE_HEIGHT_PX = 899f

    // Exact interior cavity of the top glossy blue pill (x=204..636, y=44..97 on 840x899)
    val LEVEL_PILL_OVERLAY = NormalizedRect(0.2429f, 0.0489f, 0.7571f, 0.1079f)
    val SUBTITLE_OVERLAY = NormalizedRect(0.1417f, 0.3281f, 0.8583f, 0.3838f)
    val COIN_TEXT_OVERLAY = NormalizedRect(0.4150f, 0.4220f, 0.7280f, 0.5060f)

    val WATCH_AD_HOTSPOT = NormalizedRect(0.1107f, 0.5506f, 0.8988f, 0.6852f)
    val REPLAY_HOTSPOT = NormalizedRect(0.1036f, 0.6974f, 0.4940f, 0.8231f)
    val COLLECT_HOTSPOT = NormalizedRect(0.5143f, 0.6974f, 0.8964f, 0.8231f)
    val NEXT_LEVEL_HOTSPOT = NormalizedRect(0.1036f, 0.8365f, 0.4940f, 0.9544f)
    val HOMEPAGE_HOTSPOT = NormalizedRect(0.5143f, 0.8376f, 0.8964f, 0.9544f)

    val ALL_HOTSPOTS: List<Pair<String, NormalizedRect>> = listOf(
        "level_complete_watch_ad_button" to WATCH_AD_HOTSPOT,
        "level_complete_replay_button" to REPLAY_HOTSPOT,
        "level_complete_collect_button" to COLLECT_HOTSPOT,
        "level_complete_next_button" to NEXT_LEVEL_HOTSPOT,
        "level_complete_home_button" to HOMEPAGE_HOTSPOT
    )

    const val TITLE_MAX_FONT_SP = 14.5f
    const val TITLE_MIN_FONT_SP = 8.0f
    const val TITLE_STEP_SP = 0.25f

    fun formatHeaderTitle(levelNumber: Int, levelTitle: String): String {
        val cleanTitle = levelTitle.trim()
        return if (cleanTitle.isEmpty()) "Level $levelNumber" else "Level $levelNumber - $cleanTitle"
    }

    /**
     * Pure deterministic baseline font-size estimator (in sp) based on title length and container width,
     * used as a starting point and verifiable directly in JVM unit tests.
     */
    fun estimateTitleFontSp(fullTitle: String, availableWidthDp: Float): Float {
        if (fullTitle.isBlank() || availableWidthDp <= 0f) return TITLE_MIN_FONT_SP
        // Bold proportional glyphs average ~0.58 * fontSize dp per character; keep generous safety margin
        val estimatedPerCharRatio = 0.60f
        val maxFitSp = availableWidthDp / (fullTitle.length * estimatedPerCharRatio)
        return maxFitSp.coerceIn(TITLE_MIN_FONT_SP, TITLE_MAX_FONT_SP)
    }
}

/**
 * Single centered dynamic header title inside the Level Completed blue pill.
 * Uses Jetpack Compose TextMeasurer to measure the exact styled string at each candidate size
 * so short names look crisp and bold while long names (e.g. "Level 250 - International Terminal")
 * automatically shrink to fit cleanly with horizontal padding, zero clipping, zero wrapping, and zero overlap.
 */
@Composable
private fun AutoFitLevelCompleteTitle(
    levelNumber: Int,
    levelTitle: String,
    modifier: Modifier = Modifier
) {
    val cleanTitle = levelTitle.trim()
    val styledTitle = remember(levelNumber, cleanTitle) {
        buildAnnotatedString {
            withStyle(SpanStyle(color = Color.White, fontWeight = FontWeight.ExtraBold)) {
                append(if (cleanTitle.isEmpty()) "Level $levelNumber" else "Level $levelNumber - ")
            }
            if (cleanTitle.isNotEmpty()) {
                withStyle(SpanStyle(color = Color(0xFFFFE53B), fontWeight = FontWeight.ExtraBold)) {
                    append(cleanTitle)
                }
            }
        }
    }

    val baseStyle = MaterialTheme.typography.titleSmall.copy(
        fontWeight = FontWeight.ExtraBold,
        shadow = Shadow(Color(0xCC021038), Offset(0f, 1.5f), 2.5f)
    )
    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current

    BoxWithConstraints(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 2.dp),
        contentAlignment = Alignment.Center
    ) {
        val availWidthPx = with(density) { maxWidth.toPx() }.toInt().coerceAtLeast(1)
        val availHeightPx = with(density) { maxHeight.toPx() }.toInt().coerceAtLeast(1)

        val fittedFontSp = remember(styledTitle, availWidthPx, availHeightPx, density.fontScale, baseStyle) {
            var candidateSp = LevelCompleteStaticLayout.TITLE_MAX_FONT_SP
            var chosenSp = LevelCompleteStaticLayout.TITLE_MIN_FONT_SP
            while (candidateSp >= LevelCompleteStaticLayout.TITLE_MIN_FONT_SP) {
                val measured = textMeasurer.measure(
                    text = styledTitle,
                    style = baseStyle.copy(
                        fontSize = candidateSp.sp,
                        lineHeight = (candidateSp * 1.15f).sp
                    ),
                    maxLines = 1,
                    softWrap = false,
                    constraints = Constraints(maxWidth = Int.MAX_VALUE, maxHeight = Int.MAX_VALUE)
                )
                if (measured.size.width <= availWidthPx && measured.size.height <= availHeightPx) {
                    chosenSp = candidateSp
                    break
                }
                candidateSp -= LevelCompleteStaticLayout.TITLE_STEP_SP
            }
            chosenSp
        }

        Text(
            text = styledTitle,
            style = baseStyle.copy(
                fontSize = fittedFontSp.sp,
                lineHeight = (fittedFontSp * 1.15f).sp
            ),
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Clip,
            textAlign = TextAlign.Center,
            modifier = Modifier.testTag("level_complete_header_title")
        )
    }
}

/**
 * Exact attached Level Completion popup (`popup_level_complete.png`) with:
 * - Dynamic Level number & title header seamlessly matching the top blue-gold pill
 * - Base 10-coin completion reward & Watch Ad -> 5x Coins (50 coins) strictly on verified full ad completion
 * - 5 fully functional transparent hit areas: Watch Ad, Replay, Collect, Next Level, Homepage
 * - Single-claim guard preventing duplicate coin payouts on rapid taps
 * - Lightweight celebratory animation: falling colorful confetti around the popup,
 *   subtle pulsing golden glow behind popup & banner, and smooth pop-in entrance
 */
@Composable
fun LevelCompleteDialog(
    levelNumber: Int,
    levelTitle: String,
    moves: Int,
    parMoves: Int,
    rewardMultiplier: Int,
    rewardClaimed: Boolean,
    isLoadingRewardedAd: Boolean = false,
    onWatchMultiplierRewardedAd: (adToken: String, onOutcome: (RewardedAdOutcome) -> Unit) -> Unit,
    onReplay: () -> Unit,
    onCollect: () -> Unit,
    onNextLevel: () -> Unit,
    onGoHome: () -> Unit
) {
    val safeMultiplier = rewardMultiplier.coerceIn(1, ShopPolicy.MAX_LEVEL_MULTIPLIER)
    val totalCoins = ShopPolicy.totalLevelRewardCoins(safeMultiplier)
    val canWatch5xAd = safeMultiplier < ShopPolicy.MAX_LEVEL_MULTIPLIER && !rewardClaimed

    var adAttemptIndex by remember(levelNumber) { mutableIntStateOf(0) }
    var adFeedbackMessage by remember(levelNumber) { mutableStateOf<String?>(null) }
    var actionLocked by remember(levelNumber) { mutableStateOf(false) }

    val popupEntryScale = remember(levelNumber) { Animatable(0.80f) }
    val popupEntryAlpha = remember(levelNumber) { Animatable(0f) }
    val rewardBounceScale = remember(levelNumber) { Animatable(1f) }

    // One-shot celebratory entrance animation per level completion
    LaunchedEffect(levelNumber) {
        launch {
            popupEntryAlpha.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing)
            )
        }
        popupEntryScale.animateTo(
            targetValue = 1f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMediumLow
            )
        )
    }

    LaunchedEffect(totalCoins) {
        if (safeMultiplier > 1) {
            rewardBounceScale.snapTo(1.22f)
            rewardBounceScale.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMedium
                )
            )
        }
    }

    LaunchedEffect(adFeedbackMessage) {
        if (adFeedbackMessage != null) {
            delay(2800L)
            adFeedbackMessage = null
        }
    }

    val confettiSpecs = remember {
        val palette = listOf(
            Color(0xFFFFE44D),
            Color(0xFFFF3B6B),
            Color(0xFF38BDF8),
            Color(0xFF4ADE80),
            Color(0xFFC084FC),
            Color(0xFFFF9F1C)
        )
        List(32) { idx ->
            ConfettiSpec(
                xFrac = ((idx * 31 + 7) % 96) / 100f + 0.02f,
                yOffset = ((idx * 47) % 100) / 100f,
                speed = 0.50f + ((idx * 17) % 10) * 0.052f,
                swayAmp = 14f + ((idx * 13) % 16),
                swayFreq = 1.4f + ((idx * 7) % 4) * 0.45f,
                widthDp = 6.5f + (idx % 3) * 2.5f,
                heightDp = 12f + (idx % 4) * 2.5f,
                spinSpeed = if (idx % 2 == 0) 280f else -260f,
                color = palette[idx % palette.size]
            )
        }
    }

    val celebrationTransition = rememberInfiniteTransition(label = "level_complete_celebration")
    val confettiPhase by celebrationTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "celebration_confetti_phase"
    )
    val glowPulse by celebrationTransition.animateFloat(
        initialValue = 0.32f,
        targetValue = 0.68f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "celebration_glow_pulse"
    )

    val haptics = LocalGameHaptics.current
    val hostView = LocalView.current

    val watchAdCd = stringResource(R.string.cd_level_complete_watch_ad)
    val replayCd = stringResource(R.string.action_replay)
    val collectCd = stringResource(R.string.action_collect_coins, totalCoins)
    val nextLevelCd = stringResource(R.string.action_next_level)
    val homepageCd = stringResource(R.string.action_homepage)

    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(
            dismissOnBackPress = false,
            dismissOnClickOutside = false,
            usePlatformDefaultWidth = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .testTag("level_complete_dialog"),
            contentAlignment = Alignment.Center
        ) {
            // 1. Lightweight colorful falling confetti + subtle pulsing golden aura behind/around popup
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("level_complete_celebration_layer")
            ) {
                val w = size.width
                val h = size.height
                val center = Offset(w * 0.5f, h * 0.46f)
                val glowRadius = minOf(w, h) * 0.62f

                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFFFFE45E).copy(alpha = glowPulse * 0.55f),
                            Color(0xFF38BDF8).copy(alpha = glowPulse * 0.28f),
                            Color.Transparent
                        ),
                        center = center,
                        radius = glowRadius
                    ),
                    radius = glowRadius,
                    center = center
                )

                for (c in confettiSpecs) {
                    val progress = (c.yOffset + confettiPhase * c.speed) % 1.0f
                    val px = c.xFrac * w + sin(progress * Math.PI * 2.0 * c.swayFreq).toFloat() * c.swayAmp
                    val py = progress * (h + 60f) - 30f
                    val rw = c.widthDp.dp.toPx()
                    val rh = c.heightDp.dp.toPx()
                    withTransform({
                        rotate(degrees = progress * c.spinSpeed, pivot = Offset(px, py))
                    }) {
                        drawRoundRect(
                            color = c.color.copy(alpha = 0.88f),
                            topLeft = Offset(px - rw * 0.5f, py - rh * 0.5f),
                            size = Size(rw, rh),
                            cornerRadius = CornerRadius(3.5f, 3.5f)
                        )
                    }
                }
            }

            // 2. Exact user-supplied Level Completed popup artwork, sized to fit cleanly on all screens
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth(0.92f)
                    .widthIn(max = 398.dp)
                    .aspectRatio(
                        LevelCompleteStaticLayout.IMAGE_WIDTH_PX / LevelCompleteStaticLayout.IMAGE_HEIGHT_PX
                    )
                    .scale(popupEntryScale.value)
                    .alpha(popupEntryAlpha.value)
            ) {
                val cardW = maxWidth
                val cardH = maxHeight

                val watchAdInteraction = remember { MutableInteractionSource() }
                val replayInteraction = remember { MutableInteractionSource() }
                val collectInteraction = remember { MutableInteractionSource() }
                val nextInteraction = remember { MutableInteractionSource() }
                val homeInteraction = remember { MutableInteractionSource() }

                // Exact untouched Level Completed popup design
                Image(
                    painter = painterResource(id = R.drawable.popup_level_complete),
                    contentDescription = stringResource(R.string.status_level_complete_title),
                    contentScale = ContentScale.FillBounds,
                    modifier = Modifier.fillMaxSize()
                )

                // Single dynamic centered level title inside the artwork's clean glossy blue pill
                // Automatically scales font size down for long names so text never clips, wraps, or overflows.
                val pillRect = LevelCompleteStaticLayout.LEVEL_PILL_OVERLAY
                AutoFitLevelCompleteTitle(
                    levelNumber = levelNumber,
                    levelTitle = levelTitle,
                    modifier = Modifier
                        .offset(x = cardW * pillRect.left, y = cardH * pillRect.top)
                        .width(cardW * pillRect.width)
                        .height(cardH * pillRect.height)
                )

                // Dynamic 5x boosted reward labels ONLY after player completes the rewarded ad
                if (safeMultiplier > 1) {
                    val subRect = LevelCompleteStaticLayout.SUBTITLE_OVERLAY
                    Box(
                        modifier = Modifier
                            .offset(x = cardW * subRect.left, y = cardH * subRect.top)
                            .width(cardW * subRect.width)
                            .height(cardH * subRect.height)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFF046BF0)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = buildAnnotatedString {
                                withStyle(SpanStyle(color = Color.White, fontWeight = FontWeight.Bold)) {
                                    append("Awesome! You earned ")
                                }
                                withStyle(SpanStyle(color = Color(0xFFFFE53B), fontWeight = FontWeight.Black)) {
                                    append("$totalCoins")
                                }
                                withStyle(SpanStyle(color = Color.White, fontWeight = FontWeight.Bold)) {
                                    append(" coins (5x)!")
                                }
                            },
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontSize = 13.5.sp,
                                shadow = Shadow(Color(0xAA021C58), Offset(0f, 1.5f), 2f)
                            ),
                            maxLines = 1,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.testTag("level_complete_reward_subtitle")
                        )
                    }

                    val coinRect = LevelCompleteStaticLayout.COIN_TEXT_OVERLAY
                    Box(
                        modifier = Modifier
                            .offset(x = cardW * coinRect.left, y = cardH * coinRect.top)
                            .width(cardW * coinRect.width)
                            .height(cardH * coinRect.height)
                            .scale(rewardBounceScale.value)
                            .clip(RoundedCornerShape(18.dp))
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color(0xFFFFEC4A), Color(0xFFFFCA14), Color(0xFFFFAD05))
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "+$totalCoins Coins",
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontSize = 21.sp,
                                fontWeight = FontWeight.Black,
                                shadow = Shadow(Color(0x44FFF8B0), Offset(0f, 1.2f), 1f)
                            ),
                            color = Color(0xFF6E3200),
                            maxLines = 1,
                            modifier = Modifier.testTag("level_complete_coin_amount")
                        )
                    }

                    // Crisp 5x unlocked badge over the right side of the Watch Ad bar
                    val adRect = LevelCompleteStaticLayout.WATCH_AD_HOTSPOT
                    Box(
                        modifier = Modifier
                            .offset(
                                x = cardW * (adRect.right - 0.30f),
                                y = cardH * (adRect.top + 0.022f)
                            )
                            .clip(RoundedCornerShape(50))
                            .background(Color(0xFF16A34A))
                            .border(1.5.dp, Color(0xFFDCFCE7), RoundedCornerShape(50))
                            .padding(horizontal = 10.dp, vertical = 3.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CheckCircle,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "5x Active",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Black),
                                color = Color.White
                            )
                        }
                    }
                }

                // Transparent Hit Area 1: Watch Ad -> 5x Coins (launches real Google AdMob Rewarded Ad)
                val adRect = LevelCompleteStaticLayout.WATCH_AD_HOTSPOT
                Box(
                    modifier = Modifier
                        .offset(x = cardW * adRect.left, y = cardH * adRect.top)
                        .width((cardW * adRect.width).coerceAtLeast(48.dp))
                        .height((cardH * adRect.height).coerceAtLeast(48.dp))
                        .clip(RoundedCornerShape(50))
                        .background(Color.Transparent)
                        .semantics { contentDescription = watchAdCd }
                        .clickable(
                            enabled = !isLoadingRewardedAd && canWatch5xAd && !actionLocked,
                            interactionSource = watchAdInteraction,
                            indication = null,
                            role = Role.Button,
                            onClick = {
                                haptics?.performActionClick(hostView)
                                adFeedbackMessage = null
                                adAttemptIndex += 1
                                val token = "lvl_${levelNumber}_5x_try_${adAttemptIndex}_${System.nanoTime()}"
                                onWatchMultiplierRewardedAd(token) { outcome ->
                                    when (outcome) {
                                        is RewardedAdOutcome.FailedToLoad -> adFeedbackMessage = outcome.reason
                                        is RewardedAdOutcome.DismissedEarly ->
                                            adFeedbackMessage = "Ad closed early — watch the full video for 5x coins."
                                        is RewardedAdOutcome.RewardEarned -> adFeedbackMessage = null
                                    }
                                }
                            }
                        )
                        .testTag("level_complete_watch_ad_button")
                )

                // Transparent Hit Area 2: Replay (Blue)
                val replayRect = LevelCompleteStaticLayout.REPLAY_HOTSPOT
                Box(
                    modifier = Modifier
                        .offset(x = cardW * replayRect.left, y = cardH * replayRect.top)
                        .width((cardW * replayRect.width).coerceAtLeast(48.dp))
                        .height((cardH * replayRect.height).coerceAtLeast(48.dp))
                        .clip(RoundedCornerShape(50))
                        .background(Color.Transparent)
                        .semantics { contentDescription = replayCd }
                        .clickable(
                            enabled = !isLoadingRewardedAd && !actionLocked,
                            interactionSource = replayInteraction,
                            indication = null,
                            role = Role.Button,
                            onClick = {
                                actionLocked = true
                                onReplay()
                            }
                        )
                        .testTag("level_complete_replay_button")
                )

                // Transparent Hit Area 3: Collect (Green)
                val collectRect = LevelCompleteStaticLayout.COLLECT_HOTSPOT
                Box(
                    modifier = Modifier
                        .offset(x = cardW * collectRect.left, y = cardH * collectRect.top)
                        .width((cardW * collectRect.width).coerceAtLeast(48.dp))
                        .height((cardH * collectRect.height).coerceAtLeast(48.dp))
                        .clip(RoundedCornerShape(50))
                        .background(Color.Transparent)
                        .semantics { contentDescription = collectCd }
                        .clickable(
                            enabled = !isLoadingRewardedAd && !actionLocked,
                            interactionSource = collectInteraction,
                            indication = null,
                            role = Role.Button,
                            onClick = {
                                actionLocked = true
                                onCollect()
                            }
                        )
                        .testTag("level_complete_collect_button")
                )

                // Transparent Hit Area 4: Next Level (Purple)
                val nextRect = LevelCompleteStaticLayout.NEXT_LEVEL_HOTSPOT
                Box(
                    modifier = Modifier
                        .offset(x = cardW * nextRect.left, y = cardH * nextRect.top)
                        .width((cardW * nextRect.width).coerceAtLeast(48.dp))
                        .height((cardH * nextRect.height).coerceAtLeast(48.dp))
                        .clip(RoundedCornerShape(50))
                        .background(Color.Transparent)
                        .semantics { contentDescription = nextLevelCd }
                        .clickable(
                            enabled = !isLoadingRewardedAd && !actionLocked,
                            interactionSource = nextInteraction,
                            indication = null,
                            role = Role.Button,
                            onClick = {
                                actionLocked = true
                                onNextLevel()
                            }
                        )
                        .testTag("level_complete_next_button")
                )

                // Transparent Hit Area 5: Homepage (Orange)
                val homeRect = LevelCompleteStaticLayout.HOMEPAGE_HOTSPOT
                Box(
                    modifier = Modifier
                        .offset(x = cardW * homeRect.left, y = cardH * homeRect.top)
                        .width((cardW * homeRect.width).coerceAtLeast(48.dp))
                        .height((cardH * homeRect.height).coerceAtLeast(48.dp))
                        .clip(RoundedCornerShape(50))
                        .background(Color.Transparent)
                        .semantics { contentDescription = homepageCd }
                        .clickable(
                            enabled = !isLoadingRewardedAd && !actionLocked,
                            interactionSource = homeInteraction,
                            indication = null,
                            role = Role.Button,
                            onClick = {
                                actionLocked = true
                                onGoHome()
                            }
                        )
                        .testTag("level_complete_home_button")
                )

                // Compact loading indicator shown ONLY while fetching an AdMob rewarded ad on-demand
                if (isLoadingRewardedAd) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .clip(RoundedCornerShape(20.dp))
                            .background(Color(0xF50A2152))
                            .border(2.dp, CartoonGoldTop, RoundedCornerShape(20.dp))
                            .padding(horizontal = 20.dp, vertical = 14.dp)
                            .testTag("level_complete_ad_loading"),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CircularProgressIndicator(
                                color = CartoonGoldTop,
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

            // Inline feedback pill if rewarded ad fails to load or is dismissed early
            adFeedbackMessage?.let { feedback ->
                Surface(
                    shape = RoundedCornerShape(50),
                    color = Color(0xEB102E66),
                    border = BorderStroke(2.dp, CartoonGoldTop),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(horizontal = 20.dp, vertical = 28.dp)
                ) {
                    Text(
                        text = feedback,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
                        color = CartoonGoldTop,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun DialogGlossy3DButton(
    text: String,
    topColor: Color,
    midColor: Color,
    bottomColor: Color,
    lipColor: Color,
    rimColor: Color,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    textColor: Color = Color.White,
    leadingIcon: androidx.compose.ui.graphics.vector.ImageVector? = null
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressState = rememberGlobalButtonPressState(
        interactionSource = interactionSource,
        enabled = enabled
    )
    val shape = RoundedCornerShape(18.dp)

    Box(
        modifier = modifier
            .height(52.dp)
            .applyButtonPressTransform(pressState)
            .alpha(if (enabled) 1f else 0.55f)
            .shadow(if (pressState.isPressed) 3.dp else 8.dp, shape)
            .clip(shape)
            .background(lipColor)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                onClick = onClick
            )
            .testTag(testTag)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = if (pressState.isPressed) 1.5.dp else 4.dp)
                .clip(shape)
                .background(Brush.verticalGradient(listOf(topColor, midColor, bottomColor)))
                .border(2.dp, rimColor, shape),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .fillMaxHeight(0.45f)
                    .padding(horizontal = 4.dp, vertical = 2.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.White.copy(alpha = 0.50f), Color.Transparent)
                        )
                    )
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier.padding(horizontal = 10.dp)
            ) {
                if (leadingIcon != null) {
                    Icon(
                        imageVector = leadingIcon,
                        contentDescription = null,
                        tint = textColor,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Text(
                    text = text,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontSize = 15.sp,
                        fontWeight = FontWeight.ExtraBold,
                        shadow = if (textColor == Color.White) {
                            Shadow(Color(0xAA00183D), Offset(0f, 2f), 3f)
                        } else {
                            Shadow(Color(0x44FFFFFF), Offset(0f, 1f), 1f)
                        }
                    ),
                    color = textColor,
                    maxLines = 1
                )
            }
        }
    }
}
