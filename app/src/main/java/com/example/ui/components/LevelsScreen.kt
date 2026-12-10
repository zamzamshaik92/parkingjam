package com.example.ui.components

import android.os.SystemClock
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.LevelProgress
import com.example.model.PuzzleLevels
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Exact 10 stage icons extracted from the reference Levels screen,
 * distributed evenly (25x each) across all 250 levels with zero back-to-back repeats.
 */
@DrawableRes
private val REFERENCE_STAGE_ICONS: List<Int> = listOf(
    R.drawable.ic_lvl_parking,
    R.drawable.ic_lvl_red_car,
    R.drawable.ic_lvl_cone,
    R.drawable.ic_lvl_steering,
    R.drawable.ic_lvl_flag,
    R.drawable.ic_lvl_blue_car,
    R.drawable.ic_lvl_barrier,
    R.drawable.ic_lvl_yellow_taxi,
    R.drawable.ic_lvl_fuel,
    R.drawable.ic_lvl_trophy
)

@DrawableRes
internal fun referenceIconResForStage(stageNumber: Int): Int {
    val zeroBased = (stageNumber - 1).coerceAtLeast(0)
    val band = zeroBased / REFERENCE_STAGE_ICONS.size
    val posInBand = zeroBased % REFERENCE_STAGE_ICONS.size
    val shiftedIndex = (posInBand + band * 3) % REFERENCE_STAGE_ICONS.size
    return REFERENCE_STAGE_ICONS[shiftedIndex]
}

/**
 * Reference geometry constants for the Levels screen (842 x 1867 portrait reference).
 */
object LevelsStaticLayout {
    const val IMAGE_WIDTH_PX = 842f
    const val IMAGE_HEIGHT_PX = 1867f
    const val COLUMNS_PER_ROW = 4
    const val TAP_DEBOUNCE_MS = 280L

    val HOME_BUTTON_HOTSPOT = NormalizedRect(0.022f, 0.028f, 0.212f, 0.114f)
    val COINS_SHOP_HOTSPOT = NormalizedRect(0.718f, 0.050f, 0.988f, 0.098f)
    val PLAY_BUTTON_HOTSPOT = NormalizedRect(0.128f, 0.822f, 0.870f, 0.901f)

    val STAGE_SLOT_RECTS: List<NormalizedRect> = listOf(
        NormalizedRect(0.056f, 0.160f, 0.236f, 0.256f),
        NormalizedRect(0.282f, 0.160f, 0.476f, 0.256f),
        NormalizedRect(0.522f, 0.160f, 0.716f, 0.256f),
        NormalizedRect(0.762f, 0.160f, 0.950f, 0.256f),
        NormalizedRect(0.762f, 0.299f, 0.950f, 0.394f),
        NormalizedRect(0.522f, 0.299f, 0.716f, 0.394f),
        NormalizedRect(0.282f, 0.299f, 0.476f, 0.394f),
        NormalizedRect(0.056f, 0.299f, 0.236f, 0.394f),
        NormalizedRect(0.056f, 0.440f, 0.236f, 0.536f),
        NormalizedRect(0.282f, 0.440f, 0.476f, 0.536f),
        NormalizedRect(0.522f, 0.440f, 0.716f, 0.536f),
        NormalizedRect(0.762f, 0.440f, 0.950f, 0.536f),
        NormalizedRect(0.762f, 0.580f, 0.950f, 0.676f),
        NormalizedRect(0.522f, 0.580f, 0.716f, 0.676f),
        NormalizedRect(0.282f, 0.580f, 0.476f, 0.676f),
        NormalizedRect(0.056f, 0.580f, 0.236f, 0.676f),
        NormalizedRect(0.056f, 0.718f, 0.236f, 0.814f),
        NormalizedRect(0.282f, 0.718f, 0.476f, 0.814f),
        NormalizedRect(0.522f, 0.718f, 0.716f, 0.814f),
        NormalizedRect(0.762f, 0.718f, 0.950f, 0.814f)
    )

    val PRIMARY_HOTSPOTS: List<Pair<String, NormalizedRect>> = buildList {
        add("levels_home_button" to HOME_BUTTON_HOTSPOT)
        add("levels_coins_button" to COINS_SHOP_HOTSPOT)
        add("levels_bottom_play_button" to PLAY_BUTTON_HOTSPOT)
        STAGE_SLOT_RECTS.forEachIndexed { idx, rect ->
            add("level_card_${idx + 1}" to rect)
        }
    }
}

private data class SerpentineStageRow(
    val rowIndex: Int,
    val stages: List<Int>,
    val isReversed: Boolean
)

/**
 * Levels screen matching the reference design with smooth vertical scrolling through all 250
 * unlocked levels, distinct completed (gold ring + crown + green checkmark + gold label) vs
 * uncompleted (glossy blue ring + blue label) medallions, white dotted serpentine progression path,
 * preserved top-left Home button, and redesigned glossy top-right Coins container.
 */
@Composable
fun LevelsMapScreen(
    currentLevelNumber: Int,
    coins: Int,
    progress: LevelProgress,
    onPlayLevel: (Int) -> Unit,
    onOpenShop: () -> Unit,
    onReturnHome: () -> Unit,
    modifier: Modifier = Modifier
) {
    val currentPlayableLevel = progress.currentPlayableLevel()

    val serpentineRows = remember {
        val total = PuzzleLevels.TOTAL_LEVELS
        val cols = LevelsStaticLayout.COLUMNS_PER_ROW
        val rowCount = (total + cols - 1) / cols
        List(rowCount) { rowIdx ->
            val start = rowIdx * cols + 1
            val end = (start + cols - 1).coerceAtMost(total)
            SerpentineStageRow(
                rowIndex = rowIdx,
                stages = (start..end).toList(),
                isReversed = rowIdx % 2 == 1
            )
        }
    }

    val initialRowIndex = remember(currentPlayableLevel) {
        val targetRow = ((currentPlayableLevel - 1) / LevelsStaticLayout.COLUMNS_PER_ROW)
            .coerceIn(0, (serpentineRows.size - 1).coerceAtLeast(0))
        (targetRow - 1).coerceAtLeast(0)
    }
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = initialRowIndex)

    var lastTapMs by remember { mutableLongStateOf(0L) }
    fun runDebounced(action: () -> Unit) {
        val now = SystemClock.elapsedRealtime()
        if (now - lastTapMs >= LevelsStaticLayout.TAP_DEBOUNCE_MS) {
            lastTapMs = now
            action()
        }
    }

    val formattedCoins = remember(coins) {
        NumberFormat.getNumberInstance(Locale.US).format(coins)
    }

    val playLevelLabel = stringResource(R.string.levels_play_button_label, currentPlayableLevel)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .clipToBounds()
            .testTag("levels_map_screen")
    ) {
        val screenWidth = maxWidth
        val contentMaxWidth = screenWidth.coerceAtMost(540.dp)
        // Responsive medallion sizing so 4 columns + dotted gaps fit cleanly on 360dp..540dp+ screens
        val horizontalGridPadding = (contentMaxWidth * 0.042f).coerceIn(12.dp, 22.dp)
        val innerRowWidth = (contentMaxWidth - horizontalGridPadding * 2).coerceAtLeast(280.dp)
        val slotWidth = innerRowWidth / LevelsStaticLayout.COLUMNS_PER_ROW
        val medallionDiameter = (slotWidth * 0.78f).coerceIn(58.dp, 82.dp)
        val crownOverflow = (medallionDiameter * 0.30f).coerceIn(18.dp, 26.dp)
        val labelHeight = (medallionDiameter * 0.27f).coerceIn(18.dp, 24.dp)
        val rowVerticalGap = (medallionDiameter * 0.34f).coerceIn(22.dp, 32.dp)
        val rowTotalHeight = crownOverflow + medallionDiameter + (labelHeight * 0.55f) + rowVerticalGap

        // 1. Static Sky, Clouds & City Skyline Silhouette Backdrop
        LevelsReferenceBackdrop(modifier = Modifier.fillMaxSize())

        // 2. Smoothly Scrollable 250-Level Serpentine Path & Medallions
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 540.dp)
                .align(Alignment.TopCenter)
                .testTag("levels_scroll_list"),
            contentPadding = PaddingValues(
                top = 108.dp,
                bottom = 172.dp
            )
        ) {
            itemsIndexed(
                items = serpentineRows,
                key = { _, row -> row.rowIndex }
            ) { index, row ->
                val hasNextRow = index < serpentineRows.lastIndex
                SerpentineStageRowItem(
                    row = row,
                    hasNextRow = hasNextRow,
                    horizontalPadding = horizontalGridPadding,
                    medallionDiameter = medallionDiameter,
                    crownOverflow = crownOverflow,
                    labelHeight = labelHeight,
                    rowTotalHeight = rowTotalHeight,
                    progress = progress,
                    onStageClick = { stage ->
                        if (progress.isLevelUnlocked(stage)) {
                            runDebounced { onPlayLevel(stage) }
                        }
                    }
                )
            }
        }

        // 3. Soft Top Sky Backing + Pinned Reference Header (Home | Levels + Flags | Improved Coins Container)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .background(
                    Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.00f to Color(0xFF0069FB),
                            0.62f to Color(0xF00083FD),
                            0.84f to Color(0x990098FE),
                            1.00f to Color.Transparent
                        )
                    )
                )
                .statusBarsPadding()
                .displayCutoutPadding()
                .padding(top = 6.dp, bottom = 14.dp),
            contentAlignment = Alignment.Center
        ) {
            LevelsHeaderBar(
                formattedCoins = formattedCoins,
                onReturnHome = { runDebounced(onReturnHome) },
                onOpenShop = { runDebounced(onOpenShop) },
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 560.dp)
                    .padding(horizontal = 8.dp)
            )
        }

        // 4. Pinned Bottom Scenery (Road, Trees, P Sign & Blue Sports Car) + Floating Green PLAY Button
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
        ) {
            // Subtle bottom azure fade so scrolling rows tuck neatly behind the bottom road & bushes
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(176.dp)
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            colorStops = arrayOf(
                                0.00f to Color.Transparent,
                                0.36f to Color(0xB800A4FF),
                                0.72f to Color(0xEE00A2FF),
                                1.00f to Color(0xFF009BFF)
                            )
                        )
                    )
            )

            // Exact bottom reference artwork (P sign, green trees, yellow-black curb, road, blue sports car)
            Image(
                painter = painterResource(id = R.drawable.levels_ref_bottom_scenery),
                contentDescription = null,
                contentScale = ContentScale.FillWidth,
                alignment = Alignment.BottomCenter,
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
            )

            // Large Glossy Green Current-Level PLAY Button floating neatly above the road
            LevelsBottomPlayButton(
                label = playLevelLabel,
                onClick = { runDebounced { onPlayLevel(currentPlayableLevel) } },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 54.dp, start = 36.dp, end = 36.dp)
                    .widthIn(min = 232.dp, max = 320.dp)
                    .fillMaxWidth(0.76f)
            )
        }
    }
}

/**
 * Static sky, soft clouds, and city skyline silhouette matching the reference Levels artwork.
 */
@Composable
private fun LevelsReferenceBackdrop(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        // Vibrant azure sky gradient matching reference top-to-bottom palette
        drawRect(
            brush = Brush.verticalGradient(
                colorStops = arrayOf(
                    0.00f to Color(0xFF006AFB),
                    0.16f to Color(0xFF0096FE),
                    0.46f to Color(0xFF00AEFF),
                    0.78f to Color(0xFF00BAFF),
                    1.00f to Color(0xFF019EFF)
                )
            )
        )

        // Subtle radial sunlit brightness behind upper center
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0x389CF1FF), Color.Transparent),
                center = Offset(w * 0.50f, h * 0.28f),
                radius = w * 0.72f
            ),
            radius = w * 0.72f,
            center = Offset(w * 0.50f, h * 0.28f)
        )

        // Soft fluffy clouds under header (left & right clusters matching reference)
        fun drawCloudCluster(cx: Float, cy: Float, scale: Float, alpha: Float) {
            val cloudColor = Color.White.copy(alpha = alpha)
            val shadowColor = Color(0xFFB5ECFF).copy(alpha = alpha * 0.75f)
            drawOval(
                color = shadowColor,
                topLeft = Offset(cx - 72f * scale, cy + 4f * scale),
                size = Size(144f * scale, 34f * scale)
            )
            drawCircle(color = cloudColor, radius = 26f * scale, center = Offset(cx - 38f * scale, cy + 6f * scale))
            drawCircle(color = cloudColor, radius = 34f * scale, center = Offset(cx - 6f * scale, cy - 4f * scale))
            drawCircle(color = cloudColor, radius = 28f * scale, center = Offset(cx + 28f * scale, cy + 2f * scale))
            drawCircle(color = cloudColor, radius = 20f * scale, center = Offset(cx + 52f * scale, cy + 10f * scale))
        }
        val cloudScale = w / 380f
        drawCloudCluster(w * 0.17f, h * 0.135f, cloudScale * 0.92f, 0.88f)
        drawCloudCluster(w * 0.86f, h * 0.132f, cloudScale * 0.84f, 0.86f)
        drawCloudCluster(w * 0.52f, h * 0.155f, cloudScale * 0.55f, 0.35f)

        // Translucent azure city skyline silhouette in mid-to-lower sky (exact reference vibe)
        val skylineBaseY = h * 0.86f
        val backSkylineColor = Color(0xFF0088F2).copy(alpha = 0.24f)
        val midSkylineColor = Color(0xFF007CEB).copy(alpha = 0.30f)

        // Back distant towers
        val backTowers = listOf(
            Triple(0.02f, 0.11f, 0.34f),
            Triple(0.14f, 0.09f, 0.42f),
            Triple(0.25f, 0.13f, 0.38f),
            Triple(0.41f, 0.11f, 0.48f),
            Triple(0.55f, 0.12f, 0.52f),
            Triple(0.70f, 0.10f, 0.45f),
            Triple(0.82f, 0.14f, 0.39f)
        )
        for ((xFrac, wFrac, hFrac) in backTowers) {
            val topY = skylineBaseY - h * hFrac
            drawRect(
                color = backSkylineColor,
                topLeft = Offset(w * xFrac, topY),
                size = Size(w * wFrac, skylineBaseY - topY)
            )
        }

        // Mid-ground iconic skyscrapers with stepped roofs & spires
        val midTowers = listOf(
            Triple(0.08f, 0.10f, 0.27f),
            Triple(0.20f, 0.11f, 0.33f),
            Triple(0.35f, 0.09f, 0.36f),
            Triple(0.48f, 0.11f, 0.43f),
            Triple(0.62f, 0.10f, 0.35f),
            Triple(0.75f, 0.11f, 0.41f),
            Triple(0.89f, 0.11f, 0.29f)
        )
        for ((xFrac, wFrac, hFrac) in midTowers) {
            val left = w * xFrac
            val bw = w * wFrac
            val topY = skylineBaseY - h * hFrac
            drawRect(
                color = midSkylineColor,
                topLeft = Offset(left, topY),
                size = Size(bw, skylineBaseY - topY)
            )
            // Stepped crown cap
            drawRect(
                color = midSkylineColor,
                topLeft = Offset(left + bw * 0.18f, topY - h * 0.018f),
                size = Size(bw * 0.64f, h * 0.018f)
            )
        }
        // Iconic tall spire tower right of center (matching reference skyline)
        val spireX = w * 0.535f
        val spireTop = skylineBaseY - h * 0.52f
        drawLine(
            color = midSkylineColor,
            start = Offset(spireX, spireTop),
            end = Offset(spireX, spireTop - h * 0.055f),
            strokeWidth = (w * 0.008f).coerceAtLeast(2.5f),
            cap = StrokeCap.Round
        )
    }
}

/**
 * Pinned top header:
 * - Left: Exact glowing Home button from reference image (returns directly to Homepage)
 * - Center: Exact glossy Levels banner with crossed racing flags from reference image
 * - Right: Redesigned glossy dark-blue Coins container with properly proportioned gold coin,
 *   centered dynamic coin balance, and crisp glossy green '+' button (opens Shop).
 */
@Composable
private fun LevelsHeaderBar(
    formattedCoins: String,
    onReturnHome: () -> Unit,
    onOpenShop: () -> Unit,
    modifier: Modifier = Modifier
) {
    val homeCd = stringResource(R.string.cd_homepage_home)
    val levelsTitleCd = stringResource(R.string.levels_banner_title)
    val shopCoinsCd = stringResource(R.string.cd_shop)

    val homeInteraction = remember { MutableInteractionSource() }

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        // Left: Top-left Home icon (navigates directly to Homepage)
        Box(
            modifier = Modifier
                .size(56.dp)
                .globalButtonPressAnimation(homeInteraction)
                .semantics {
                    role = Role.Button
                    contentDescription = homeCd
                }
                .clickable(
                    interactionSource = homeInteraction,
                    indication = null,
                    onClick = onReturnHome
                )
                .testTag("levels_home_button"),
            contentAlignment = Alignment.Center
        ) {
            Image(
                painter = painterResource(id = R.drawable.ic_levels_home_btn),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize()
            )
        }

        // Center: Exact "Levels" glossy blue banner with crossed checkered racing flags
        Box(
            modifier = Modifier
                .weight(1f)
                .height(52.dp),
            contentAlignment = Alignment.Center
        ) {
            Image(
                painter = painterResource(id = R.drawable.ic_levels_title_banner),
                contentDescription = levelsTitleCd,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
            )
        }

        // Right: Redesigned glossy dark-blue Coins Container aligned neatly with the header
        LevelsCoinsContainer(
            formattedCoins = formattedCoins,
            contentDesc = shopCoinsCd,
            onClick = onOpenShop
        )
    }
}

/**
 * Redesigned top-right Coins container:
 * - Properly proportioned glossy 3D gold coin icon on the left
 * - Clearly centered, vertically aligned dynamic coin balance in the middle
 * - Consistent glossy green '+' button on the right
 * - Glossy dark-blue capsule container with subtle metallic border, gradient, glass sheen, and shadow
 */
@Composable
private fun LevelsCoinsContainer(
    formattedCoins: String,
    contentDesc: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressState = rememberGlobalButtonPressState(interactionSource)

    val balanceFontSize = when {
        formattedCoins.length >= 7 -> 11.5.sp
        formattedCoins.length >= 6 -> 12.5.sp
        else -> 14.sp
    }

    // 48.dp touch target height wrapper centered with the Levels banner
    Box(
        modifier = modifier
            .height(48.dp)
            .applyButtonPressTransform(pressState)
            .semantics {
                role = Role.Button
                contentDescription = contentDesc
            }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .testTag("levels_coins_button"),
        contentAlignment = Alignment.Center
    ) {
        val pillShape = RoundedCornerShape(50)
        Box(
            modifier = Modifier
                .height(36.dp)
                .widthIn(min = 112.dp, max = 140.dp)
                .shadow(
                    elevation = (6f * pressState.shadowFactor).dp,
                    shape = pillShape,
                    ambientColor = Color(0xAA00184D),
                    spotColor = Color(0xCC00133D)
                )
                .clip(pillShape)
                .background(
                    Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.00f to Color(0xFF1452B8),
                            0.42f to Color(0xFF072B7A),
                            0.78f to Color(0xFF031A54),
                            1.00f to Color(0xFF05246B)
                        )
                    )
                )
                .border(
                    width = 1.6.dp,
                    brush = Brush.verticalGradient(
                        listOf(
                            Color(0xFFB3F0FF),
                            Color(0xFF56B4FF),
                            Color(0xFF1B57B8),
                            Color(0xFF7FD9FF)
                        )
                    ),
                    shape = pillShape
                )
        ) {
            // Subtle glossy top glass reflection strip inside the dark-blue capsule
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(14.dp)
                    .padding(horizontal = 8.dp, vertical = 2.dp)
                    .clip(RoundedCornerShape(50))
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color.White.copy(alpha = 0.24f),
                                Color.White.copy(alpha = 0.03f)
                            )
                        )
                    )
            )

            Row(
                modifier = Modifier
                    .height(36.dp)
                    .padding(horizontal = 3.5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // Glossy Gold Coin Icon (consistent 28.dp diameter)
                GlossyGoldCoinIcon(modifier = Modifier.size(28.dp))

                // Centered, vertically aligned dynamic Coin Balance
                Box(
                    modifier = Modifier
                        .widthIn(min = 42.dp)
                        .padding(horizontal = 2.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = formattedCoins,
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontSize = balanceFontSize,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 0.1.sp,
                            shadow = Shadow(
                                color = Color(0xCC000926),
                                offset = Offset(0f, 1.6f),
                                blurRadius = 2.5f
                            )
                        ),
                        color = Color.White,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Clip,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.testTag("levels_coin_balance_text")
                    )
                }

                // Glossy Green Plus (+) Button (matching 28.dp diameter for visual symmetry)
                GlossyGreenPlusOrb(modifier = Modifier.size(28.dp))
            }
        }
    }
}

@Composable
private fun GlossyGoldCoinIcon(modifier: Modifier = Modifier) {
    UnifiedGameCoinIcon(modifier = modifier, showShadow = true)
}

@Composable
private fun GlossyGreenPlusOrb(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val r = size.minDimension / 2f
        val center = Offset(size.width / 2f, size.height / 2f)

        // Outer crisp white-lime border
        drawCircle(
            brush = Brush.verticalGradient(
                listOf(Color(0xFFE9FFE6), Color(0xFF8CFF78), Color(0xFF0A6B14))
            ),
            radius = r * 0.98f,
            center = center
        )
        // Rich glossy emerald orb fill
        drawCircle(
            brush = Brush.verticalGradient(
                colorStops = arrayOf(
                    0.00f to Color(0xFF69FC57),
                    0.46f to Color(0xFF1ED12B),
                    0.85f to Color(0xFF0A9817),
                    1.00f to Color(0xFF28D633)
                )
            ),
            radius = r * 0.86f,
            center = center
        )
        // Glossy top specular dome
        drawOval(
            brush = Brush.verticalGradient(
                listOf(Color.White.copy(alpha = 0.58f), Color.Transparent)
            ),
            topLeft = Offset(center.x - r * 0.56f, center.y - r * 0.72f),
            size = Size(r * 1.12f, r * 0.50f)
        )
        // Crisp centered white '+' glyph
        val arm = r * 0.42f
        val strokeW = (r * 0.24f).coerceAtLeast(2.4f)
        drawLine(
            color = Color(0x66044E0A),
            start = Offset(center.x - arm, center.y + 1.2f),
            end = Offset(center.x + arm, center.y + 1.2f),
            strokeWidth = strokeW,
            cap = StrokeCap.Round
        )
        drawLine(
            color = Color(0x66044E0A),
            start = Offset(center.x, center.y - arm + 1.2f),
            end = Offset(center.x, center.y + arm + 1.2f),
            strokeWidth = strokeW,
            cap = StrokeCap.Round
        )
        drawLine(
            color = Color.White,
            start = Offset(center.x - arm, center.y),
            end = Offset(center.x + arm, center.y),
            strokeWidth = strokeW,
            cap = StrokeCap.Round
        )
        drawLine(
            color = Color.White,
            start = Offset(center.x, center.y - arm),
            end = Offset(center.x, center.y + arm),
            strokeWidth = strokeW,
            cap = StrokeCap.Round
        )
    }
}

/**
 * One serpentine row of up to 4 levels with crisp white dotted horizontal connectors and
 * an outward-curving white dotted C-turn connector leading smoothly to the next row.
 */
@Composable
private fun SerpentineStageRowItem(
    row: SerpentineStageRow,
    hasNextRow: Boolean,
    horizontalPadding: Dp,
    medallionDiameter: Dp,
    crownOverflow: Dp,
    labelHeight: Dp,
    rowTotalHeight: Dp,
    progress: LevelProgress,
    onStageClick: (Int) -> Unit
) {
    // Map each stage into its visual column slot (0..3) in serpentine order
    val columns = LevelsStaticLayout.COLUMNS_PER_ROW
    val slots: List<Int?> = remember(row) {
        val list = MutableList<Int?>(columns) { null }
        row.stages.forEachIndexed { idx, stageNum ->
            val col = if (row.isReversed) (columns - 1 - idx) else idx
            list[col] = stageNum
        }
        list
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(rowTotalHeight)
            .padding(horizontal = horizontalPadding)
    ) {
        // Dotted progression path layer drawn cleanly behind the stage medallions
        Canvas(modifier = Modifier.fillMaxSize()) {
            val colW = size.width / columns
            val circleCenterY = crownOverflow.toPx() + (medallionDiameter.toPx() / 2f)
            val dotRadius = (medallionDiameter.toPx() * 0.044f).coerceIn(2.6f, 4.2f)
            val edgeMargin = medallionDiameter.toPx() * 0.52f

            fun drawPathDot(pt: Offset) {
                drawCircle(
                    color = Color(0x55004DB3),
                    radius = dotRadius * 1.25f,
                    center = pt + Offset(0f, 1.5f)
                )
                drawCircle(
                    color = Color.White,
                    radius = dotRadius,
                    center = pt
                )
            }

            // 1. Horizontal white dots between adjacent stages in this row
            for (c in 0 until (columns - 1)) {
                if (slots[c] != null && slots[c + 1] != null) {
                    val startX = c * colW + colW / 2f + edgeMargin
                    val endX = (c + 1) * colW + colW / 2f - edgeMargin
                    if (endX > startX) {
                        val dotCount = 4
                        for (i in 0 until dotCount) {
                            val t = (i + 0.5f) / dotCount
                            drawPathDot(Offset(startX + (endX - startX) * t, circleCenterY))
                        }
                    }
                }
            }

            // 2. Curved outward C-turn white dots split cleanly across row boundary so LazyColumn never clips dots
            val bowOut = (colW * 0.36f).coerceAtMost(size.width * 0.085f)

            // 2a. Outgoing bottom half (from end of this row down to y = size.height)
            if (hasNextRow) {
                val turnOnRight = !row.isReversed
                val anchorCol = if (turnOnRight) columns - 1 else 0
                val anchorX = anchorCol * colW + colW / 2f
                val startY = circleCenterY + medallionDiameter.toPx() * 0.42f
                val edgeX = if (turnOnRight) {
                    (anchorX + medallionDiameter.toPx() * 0.44f + bowOut).coerceAtMost(size.width - dotRadius * 1.6f)
                } else {
                    (anchorX - medallionDiameter.toPx() * 0.44f - bowOut).coerceAtLeast(dotRadius * 1.6f)
                }
                val p0 = Offset(
                    x = anchorX + (if (turnOnRight) medallionDiameter.toPx() * 0.36f else -medallionDiameter.toPx() * 0.36f),
                    y = startY
                )
                val p2 = Offset(edgeX, size.height - dotRadius * 0.6f)
                val p1 = Offset(edgeX, startY + (p2.y - startY) * 0.32f)

                val outDots = 3
                for (i in 1..outDots) {
                    val t = i.toFloat() / (outDots + 0.4f)
                    val inv = 1f - t
                    val bx = inv * inv * p0.x + 2f * inv * t * p1.x + t * t * p2.x
                    val by = inv * inv * p0.y + 2f * inv * t * p1.y + t * t * p2.y
                    drawPathDot(Offset(bx, by))
                }
            }

            // 2b. Incoming top half (from y = 0 smoothly into the first stage of this row)
            if (row.rowIndex > 0) {
                val incomingFromRight = row.isReversed
                val anchorCol = if (incomingFromRight) columns - 1 else 0
                val anchorX = anchorCol * colW + colW / 2f
                val endY = circleCenterY - medallionDiameter.toPx() * 0.34f
                val edgeX = if (incomingFromRight) {
                    (anchorX + medallionDiameter.toPx() * 0.44f + bowOut).coerceAtMost(size.width - dotRadius * 1.6f)
                } else {
                    (anchorX - medallionDiameter.toPx() * 0.44f - bowOut).coerceAtLeast(dotRadius * 1.6f)
                }
                val p0 = Offset(edgeX, dotRadius * 1.4f)
                val p2 = Offset(
                    x = anchorX + (if (incomingFromRight) medallionDiameter.toPx() * 0.38f else -medallionDiameter.toPx() * 0.38f),
                    y = endY
                )
                val p1 = Offset(edgeX, p0.y + (endY - p0.y) * 0.68f)

                val inDots = 3
                for (i in 0 until inDots) {
                    val t = (i + 0.35f) / (inDots + 0.45f)
                    val inv = 1f - t
                    val bx = inv * inv * p0.x + 2f * inv * t * p1.x + t * t * p2.x
                    val by = inv * inv * p0.y + 2f * inv * t * p1.y + t * t * p2.y
                    drawPathDot(Offset(bx, by))
                }
            }
        }

        // Foreground 4-column stage medallions
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top
        ) {
            slots.forEach { stageNumber ->
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.TopCenter
                ) {
                    if (stageNumber != null) {
                        val isCompleted = progress.isLevelCompleted(stageNumber)
                        val isUnlocked = progress.isLevelUnlocked(stageNumber)
                        ReferenceStageMedallion(
                            stageNumber = stageNumber,
                            isCompleted = isCompleted,
                            isUnlocked = isUnlocked,
                            medallionDiameter = medallionDiameter,
                            crownOverflow = crownOverflow,
                            labelHeight = labelHeight,
                            onClick = {
                                if (isUnlocked) {
                                    onStageClick(stageNumber)
                                }
                            }
                        )
                    } else {
                        Spacer(modifier = Modifier.size(medallionDiameter))
                    }
                }
            }
        }
    }
}

/**
 * Individual stage medallion matching the stage progression design:
 * - Completed levels: glossy gold outer circle, golden crown above, green checkmark badge, gold stage label.
 * - Active / unlocked uncompleted level: bright glossy blue outer circle, vivid icon, bright blue stage label.
 * - Locked upcoming levels: slightly darkened/desaturated icon & muted slate-blue pill, centered white padlock, non-clickable.
 */
@Composable
private fun ReferenceStageMedallion(
    stageNumber: Int,
    isCompleted: Boolean,
    isUnlocked: Boolean,
    medallionDiameter: Dp,
    crownOverflow: Dp,
    labelHeight: Dp,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressState = rememberGlobalButtonPressState(interactionSource)

    val stageLabel = stringResource(R.string.levels_stage_label, stageNumber)
    val lockedContentDesc = stringResource(R.string.levels_stage_locked_cd, stageNumber)
    val iconRes = remember(stageNumber) { referenceIconResForStage(stageNumber) }
    val nodeHeight = crownOverflow + medallionDiameter + (labelHeight * 0.45f)
    val labelWidth = (medallionDiameter * 1.12f).coerceAtLeast(66.dp)
    val isLocked = !isUnlocked && !isCompleted

    val lockedColorFilter = remember {
        ColorFilter.colorMatrix(
            ColorMatrix().apply {
                setToSaturation(0.68f)
            }
        )
    }

    val labelFontSp = when {
        stageNumber >= 100 -> 10.sp
        stageNumber >= 10 -> 10.8.sp
        else -> 11.4.sp
    }

    val interactiveModifier = if (isLocked) {
        Modifier
            .semantics {
                contentDescription = lockedContentDesc
                disabled()
            }
            .clickable(
                enabled = false,
                interactionSource = interactionSource,
                indication = null,
                onClick = {}
            )
    } else {
        Modifier
            .applyButtonPressTransform(pressState)
            .semantics {
                role = Role.Button
                contentDescription = stageLabel
            }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
    }

    Box(
        modifier = Modifier
            .width(labelWidth)
            .height(nodeHeight)
            .then(interactiveModifier)
            .testTag("level_card_$stageNumber"),
        contentAlignment = Alignment.TopCenter
    ) {
        // 1. Golden Crown strictly above completed stages
        if (isCompleted) {
            Image(
                painter = painterResource(id = R.drawable.ic_lvl_crown),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .offset(y = (crownOverflow * 0.08f))
                    .width(medallionDiameter * 0.68f)
                    .height(crownOverflow * 1.18f)
                    .testTag("level_crown_$stageNumber")
            )
        }

        // 2. Glossy Outer Circle (Gold when completed, Bright Blue when active/unlocked, Muted Slate-Blue when locked)
        val outerRingBrush = when {
            isCompleted -> Brush.verticalGradient(
                colorStops = arrayOf(
                    0.00f to Color(0xFFFFFAA6),
                    0.28f to Color(0xFFFFDA1A),
                    0.68f to Color(0xFFFFA500),
                    0.90f to Color(0xFFE07D00),
                    1.00f to Color(0xFFFFE45C)
                )
            )
            isLocked -> Brush.verticalGradient(
                colorStops = arrayOf(
                    0.00f to Color(0xFFC8E8F4),
                    0.26f to Color(0xFF69B5D6),
                    0.64f to Color(0xFF3776A3),
                    0.88f to Color(0xFF23527A),
                    1.00f to Color(0xFF8ACBE3)
                )
            )
            else -> Brush.verticalGradient(
                colorStops = arrayOf(
                    0.00f to Color(0xFFD6FAFF),
                    0.24f to Color(0xFF56D4FF),
                    0.64f to Color(0xFF0A84EC),
                    0.88f to Color(0xFF065BC2),
                    1.00f to Color(0xFF7CEBFF)
                )
            )
        }

        val outerRimBorder = when {
            isCompleted -> Color(0xFFFFF8B8)
            isLocked -> Color(0xFFD5EFFA).copy(alpha = 0.85f)
            else -> Color(0xFFE0FAFF)
        }

        val ringTestTag = when {
            isCompleted -> "level_ring_gold_$stageNumber"
            isLocked -> "level_ring_locked_$stageNumber"
            else -> "level_ring_blue_$stageNumber"
        }

        val ringShadowFactor = if (isLocked) 0.72f else pressState.shadowFactor

        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .offset(y = crownOverflow)
                .size(medallionDiameter)
                .shadow(
                    elevation = ((if (isCompleted) 6f else 5f) * ringShadowFactor).dp,
                    shape = CircleShape,
                    ambientColor = when {
                        isCompleted -> Color(0xCC995800)
                        isLocked -> Color(0x77092240)
                        else -> Color(0x99003B99)
                    },
                    spotColor = when {
                        isCompleted -> Color(0xCC8A4B00)
                        isLocked -> Color(0x88081C36)
                        else -> Color(0xAA00358C)
                    }
                )
                .clip(CircleShape)
                .background(outerRingBrush)
                .border(1.4.dp, outerRimBorder, CircleShape)
                .padding(4.2.dp)
                .testTag(ringTestTag),
            contentAlignment = Alignment.Center
        ) {
            // Crisp inner white rim + exact reference circular icon
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
                    .border(
                        width = 1.6.dp,
                        color = when {
                            isCompleted -> Color(0xFFFFF7D1)
                            isLocked -> Color.White.copy(alpha = 0.68f)
                            else -> Color.White.copy(alpha = 0.90f)
                        },
                        shape = CircleShape
                    )
                    .background(if (isLocked) Color(0xFF285C8A) else Color(0xFF0779E4)),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(id = iconRes),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    colorFilter = if (isLocked) lockedColorFilter else null,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(CircleShape)
                )

                // Subtle cool darkened overlay on locked stages to convey disabled state while preserving icon clarity
                if (isLocked) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color(0x3B081B36))
                    )
                }

                // Subtle top curved glass gloss matching the reference bubble highlight
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawOval(
                        brush = Brush.verticalGradient(
                            listOf(
                                Color.White.copy(alpha = if (isLocked) 0.22f else 0.34f),
                                Color.Transparent
                            )
                        ),
                        topLeft = Offset(size.width * 0.14f, size.height * 0.04f),
                        size = Size(size.width * 0.72f, size.height * 0.34f)
                    )
                }
            }
        }

        // 3. Stage Number Pill (Gold for completed, Bright Blue for active/unlocked, Muted Dark Slate for locked)
        val pillShape = RoundedCornerShape(50)
        val pillBackground = when {
            isCompleted -> Brush.verticalGradient(
                colorStops = arrayOf(
                    0.00f to Color(0xFFFFF68F),
                    0.46f to Color(0xFFFFC900),
                    1.00f to Color(0xFFF09100)
                )
            )
            isLocked -> Brush.verticalGradient(
                colorStops = arrayOf(
                    0.00f to Color(0xFF4B627B),
                    0.50f to Color(0xFF2C4057),
                    1.00f to Color(0xFF1A283A)
                )
            )
            else -> Brush.verticalGradient(
                colorStops = arrayOf(
                    0.00f to Color(0xFF1A6FD9),
                    0.50f to Color(0xFF07328A),
                    1.00f to Color(0xFF031954)
                )
            )
        }
        val pillBorder = when {
            isCompleted -> Color(0xFFFFF9C2)
            isLocked -> Color(0xFFB8CCE0)
            else -> Color(0xFF9BEBFF)
        }
        val labelTestTag = when {
            isCompleted -> "level_label_gold_$stageNumber"
            isLocked -> "level_label_locked_$stageNumber"
            else -> "level_label_blue_$stageNumber"
        }

        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .width(labelWidth)
                .height(labelHeight)
                .shadow(if (isLocked) 2.5.dp else 3.dp, pillShape)
                .clip(pillShape)
                .background(pillBackground)
                .border(1.3.dp, pillBorder, pillShape)
                .testTag(labelTestTag),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = stageLabel,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = labelFontSp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = (-0.15).sp,
                    shadow = if (isCompleted) {
                        Shadow(Color(0x55FFF7B2), Offset(0f, 1f), 1f)
                    } else {
                        Shadow(Color(0xAA000B29), Offset(0f, 1.5f), 2f)
                    }
                ),
                color = when {
                    isCompleted -> Color(0xFF211000)
                    isLocked -> Color(0xFFF2F7FC)
                    else -> Color.White
                },
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Clip,
                textAlign = TextAlign.Center
            )
        }

        // 4. Glossy Green Checkmark Badge strictly on completed levels (bottom-right of circle)
        if (isCompleted) {
            val badgeSize = (medallionDiameter * 0.32f).coerceIn(20.dp, 25.dp)
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(
                        x = (-2.dp),
                        y = crownOverflow + medallionDiameter - badgeSize - (labelHeight * 0.14f)
                    )
                    .size(badgeSize)
                    .shadow(4.dp, CircleShape)
                    .clip(CircleShape)
                    .background(
                        Brush.verticalGradient(
                            listOf(Color(0xFF63F954), Color(0xFF18C728), Color(0xFF098E17))
                        )
                    )
                    .border(1.8.dp, Color.White, CircleShape)
                    .testTag("level_check_$stageNumber"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(badgeSize * 0.62f)
                )
            }
        }

        // 5. Crisp White Padlock Symbol strictly on locked upcoming levels (bottom-center above Stage pill)
        if (isLocked) {
            val lockSize = (medallionDiameter * 0.37f).coerceIn(24.dp, 30.dp)
            StagePadlockBadge(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .offset(y = -(labelHeight * 0.94f))
                    .size(lockSize)
                    .testTag("level_lock_$stageNumber")
            )
        }
    }
}

/**
 * High-contrast glossy white padlock drawn cleanly on Canvas to match the reference locked-stage style.
 */
@Composable
private fun StagePadlockBadge(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        val outlineColor = Color(0xFF1A2E47)
        val shadowColor = Color(0x66061529)

        val bodyW = w * 0.70f
        val bodyH = h * 0.50f
        val bodyLeft = (w - bodyW) / 2f
        val bodyTop = h * 0.44f
        val bodyCorner = CornerRadius(w * 0.12f, w * 0.12f)

        val shackleW = w * 0.44f
        val shackleH = h * 0.40f
        val shackleLeft = (w - shackleW) / 2f
        val shackleTop = h * 0.10f
        val shackleStroke = (w * 0.145f).coerceAtLeast(3.0f)

        // Subtle soft drop shadow beneath padlock
        drawRoundRect(
            color = shadowColor,
            topLeft = Offset(bodyLeft, bodyTop + h * 0.06f),
            size = Size(bodyW, bodyH),
            cornerRadius = bodyCorner
        )

        // Curved U-shaped shackle (dark outline first, then crisp white inner arc)
        val shacklePath = Path().apply {
            val leftX = shackleLeft
            val rightX = shackleLeft + shackleW
            val archCenterY = shackleTop + shackleW / 2f
            moveTo(leftX, bodyTop + h * 0.04f)
            lineTo(leftX, archCenterY)
            cubicTo(
                leftX, shackleTop - h * 0.02f,
                rightX, shackleTop - h * 0.02f,
                rightX, archCenterY
            )
            lineTo(rightX, bodyTop + h * 0.04f)
        }
        drawPath(
            path = shacklePath,
            color = outlineColor,
            style = Stroke(width = shackleStroke + 2.6f, cap = StrokeCap.Round)
        )
        drawPath(
            path = shacklePath,
            color = Color(0xFFF6FAFF),
            style = Stroke(width = shackleStroke * 0.78f, cap = StrokeCap.Round)
        )

        // Padlock body dark outline + bright white/ice-white fill
        drawRoundRect(
            color = outlineColor,
            topLeft = Offset(bodyLeft - 1.4f, bodyTop - 1.4f),
            size = Size(bodyW + 2.8f, bodyH + 2.8f),
            cornerRadius = CornerRadius(w * 0.14f, w * 0.14f)
        )
        drawRoundRect(
            brush = Brush.verticalGradient(
                colors = listOf(Color.White, Color(0xFFE6EFF8), Color(0xFFD5E3F0)),
                startY = bodyTop,
                endY = bodyTop + bodyH
            ),
            topLeft = Offset(bodyLeft, bodyTop),
            size = Size(bodyW, bodyH),
            cornerRadius = bodyCorner
        )

        // Crisp dark keyhole dot + vertical slot centered in body
        val cx = w / 2f
        val keyDotY = bodyTop + bodyH * 0.40f
        val keyDotR = (w * 0.072f).coerceAtLeast(1.8f)
        drawCircle(
            color = outlineColor,
            radius = keyDotR,
            center = Offset(cx, keyDotY)
        )
        drawLine(
            color = outlineColor,
            start = Offset(cx, keyDotY + keyDotR * 0.4f),
            end = Offset(cx, bodyTop + bodyH * 0.76f),
            strokeWidth = (w * 0.078f).coerceAtLeast(2.0f),
            cap = StrokeCap.Round
        )
    }
}

/**
 * Large glossy green current-level PLAY button matching the reference image's bottom button.
 */
@Composable
private fun LevelsBottomPlayButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressState = rememberGlobalButtonPressState(interactionSource)
    val pillShape = RoundedCornerShape(50)

    Box(
        modifier = modifier
            .height(58.dp)
            .applyButtonPressTransform(pressState)
            .shadow(
                elevation = (10f * pressState.shadowFactor).dp,
                shape = pillShape,
                ambientColor = Color(0xCC043B08),
                spotColor = Color(0xDD033306)
            )
            .clip(pillShape)
            .background(
                Brush.verticalGradient(
                    colorStops = arrayOf(
                        0.00f to Color(0xFF53F23E),
                        0.45f to Color(0xFF1BC920),
                        0.85f to Color(0xFF0C9B14),
                        1.00f to Color(0xFF21B824)
                    )
                )
            )
            .border(
                width = 3.2.dp,
                brush = Brush.verticalGradient(
                    listOf(Color(0xFFFFF57A), Color(0xFFFFD000), Color(0xFFE09100), Color(0xFFFFE44D))
                ),
                shape = pillShape
            )
            .semantics {
                role = Role.Button
                contentDescription = label
            }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .testTag("levels_bottom_play_button"),
        contentAlignment = Alignment.Center
    ) {
        // Glossy top dome highlight matching reference PLAY button
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawRoundRect(
                brush = Brush.verticalGradient(
                    listOf(Color.White.copy(alpha = 0.42f), Color.White.copy(alpha = 0.04f))
                ),
                topLeft = Offset(size.width * 0.05f, size.height * 0.08f),
                size = Size(size.width * 0.90f, size.height * 0.40f),
                cornerRadius = CornerRadius(size.height * 0.40f, size.height * 0.40f)
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Crisp white Play triangle icon
            Canvas(modifier = Modifier.size(22.dp)) {
                val tri = Path().apply {
                    moveTo(size.width * 0.16f, size.height * 0.08f)
                    lineTo(size.width * 0.92f, size.height * 0.50f)
                    lineTo(size.width * 0.16f, size.height * 0.92f)
                    close()
                }
                drawPath(tri, color = Color(0x77044B0A))
                drawPath(tri, color = Color.White)
            }

            Text(
                text = label,
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontSize = 23.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 0.9.sp,
                    shadow = Shadow(
                        color = Color(0x99044B0A),
                        offset = Offset(0f, 2.5f),
                        blurRadius = 4f
                    )
                ),
                color = Color.White,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}
