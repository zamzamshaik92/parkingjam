package com.example.ui.components

import android.graphics.Bitmap
import android.os.Build
import android.os.SystemClock
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.core.view.WindowInsetsCompat
import com.example.R
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Normalized bounding box (0f..1f) measured directly from the untouched homepage reference image
 * (`bg_homepage_reference.png`, native 841 x 1870 portrait pixels).
 */
data class NormalizedRect(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float
) {
    val width: Float get() = (right - left).coerceAtLeast(0f)
    val height: Float get() = (bottom - top).coerceAtLeast(0f)

    fun overlaps(other: NormalizedRect): Boolean =
        left < other.right && right > other.left && top < other.bottom && bottom > other.top
}

/**
 * Pixel placement of the homepage artwork inside any device viewport while preserving the exact
 * native aspect ratio (841 x 1870) with zero distortion:
 * - On portrait smartphones (9:21 through 9:19), [isFullBleedCover] is true and the single
 *   artwork fills 100% of screen width and height edge-to-edge (all 4 corners & edges) with
 *   smart vertical alignment so no top HUD or bottom navigation button is cropped.
 * - On wider/shorter displays (9:18, 9:16, 3:4 tablets, landscape) or ultra-narrow displays,
 *   [isFullBleedCover] is false so a full-bleed scenic airport cover layer fills 100% of all
 *   edges and corners while the crisp uncropped reference artwork keeps every UI element visible.
 */
data class FittedImageBounds(
    val offsetX: Float,
    val offsetY: Float,
    val width: Float,
    val height: Float,
    val scale: Float,
    val isFullBleedCover: Boolean = true
)

object HomepageReferenceLayout {
    const val IMAGE_WIDTH_PX = 841f
    const val IMAGE_HEIGHT_PX = 1870f
    const val TAP_DEBOUNCE_MS = 180L

    // Portrait aspect range where single-image cover fills 100% of screen without clipping any UI icon/text
    const val MIN_FULL_BLEED_ASPECT = 0.425f // ~9:21.2 tall phones (e.g. 1080x2520)
    const val MAX_FULL_BLEED_ASPECT = 0.476f // ~9:18.9 phones (e.g. 1080x2280, 1080x2340, 1080x2400)

    // Top HUD band in bg_homepage_reference.png (Coins + Level 1 + Settings sit in 0.010..0.076; pure sky at 0.080)
    const val HEADER_TOP_NORM = 0.010f
    const val HEADER_STRIP_BOTTOM_NORM = 0.080f
    private const val MAX_HEADER_SHIFT_FRACTION = 0.068f

    // Top HUD margin is ~1.0% while bottom nav margin is ~2.8%; 0.26 bias keeps both margins balanced
    private const val COVER_VERTICAL_BIAS = 0.26f

    // Full-icon interactive hotspot regions measured directly on bg_homepage_reference.png (841 x 1870)
    // Guaranteed non-overlapping with full coverage over every visible button and icon area
    val COIN_BALANCE_HOTSPOT = NormalizedRect(0.012f, 0.008f, 0.224f, 0.072f)
    val ADD_COINS_PLUS_HOTSPOT = NormalizedRect(0.226f, 0.008f, 0.316f, 0.072f)
    val LEVEL_BADGE_HOTSPOT = NormalizedRect(0.320f, 0.008f, 0.680f, 0.078f)
    val SETTINGS_HOTSPOT = NormalizedRect(0.848f, 0.008f, 0.992f, 0.078f)
    val PLAY_HOTSPOT = NormalizedRect(0.220f, 0.728f, 0.780f, 0.844f)
    val NAV_HOME_HOTSPOT = NormalizedRect(0.004f, 0.850f, 0.254f, 0.986f)
    val NAV_SHOP_HOTSPOT = NormalizedRect(0.258f, 0.850f, 0.498f, 0.986f)
    val NAV_LEVELS_HOTSPOT = NormalizedRect(0.502f, 0.850f, 0.742f, 0.986f)
    val NAV_DAILY_BONUS_HOTSPOT = NormalizedRect(0.746f, 0.850f, 0.996f, 0.986f)

    // Seamless dynamic value windows strictly inside the blue Coin capsule and the winged Level shield interior.
    // LEVEL_TITLE_WINDOW sits cleanly inside the silver bevel border (top 0.0150, bottom 0.0727) and
    // is horizontally symmetrical around 0.500 so "Level 1", "Level 10", "Level 100", "Level 250" stay centered.
    val COIN_VALUE_WINDOW = NormalizedRect(0.114f, 0.0295f, 0.225f, 0.0560f)
    val LEVEL_TITLE_WINDOW = NormalizedRect(0.378f, 0.0172f, 0.622f, 0.0702f)

    /**
     * Computes an auto-scaled font size (in sp) for the Homepage Level shield header ("Level X")
     * considering both container width and height so 1-, 2-, and 3-digit level labels never clip.
     */
    fun computeLevelHeaderFontSizeSp(
        levelText: String,
        boxWidthDp: Float,
        boxHeightDp: Float
    ): Float {
        val safeW = (boxWidthDp - 12f).coerceAtLeast(36f)
        val safeH = (boxHeightDp - 4f).coerceAtLeast(16f)
        val heightBound = safeH * 0.48f
        // Bold condensed uppercase/title glyph average width ~0.62 * fontSize
        val charCount = levelText.length.coerceAtLeast(1)
        val widthBound = safeW / (charCount * 0.64f)
        return min(heightBound, widthBound).coerceIn(10.5f, 22f)
    }

    val ALL_INTERACTIVE_HOTSPOTS: List<Pair<String, NormalizedRect>> = listOf(
        "homepage_coins_button" to COIN_BALANCE_HOTSPOT,
        "homepage_add_coins_button" to ADD_COINS_PLUS_HOTSPOT,
        "homepage_level_badge_button" to LEVEL_BADGE_HOTSPOT,
        "homepage_settings_button" to SETTINGS_HOTSPOT,
        "homepage_play_button" to PLAY_HOTSPOT,
        "homepage_home_button" to NAV_HOME_HOTSPOT,
        "homepage_shop_button" to NAV_SHOP_HOTSPOT,
        "homepage_levels_button" to NAV_LEVELS_HOTSPOT,
        "homepage_daily_bonus_button" to NAV_DAILY_BONUS_HOTSPOT
    )

    fun computeLayoutBounds(containerWidthPx: Float, containerHeightPx: Float): FittedImageBounds {
        val safeW = containerWidthPx.coerceAtLeast(1f)
        val safeH = containerHeightPx.coerceAtLeast(1f)
        val containerAspect = safeW / safeH

        if (containerAspect in MIN_FULL_BLEED_ASPECT..MAX_FULL_BLEED_ASPECT) {
            // Edge-to-edge full-screen cover scaling preserving exact 841:1870 aspect ratio
            val scale = max(safeW / IMAGE_WIDTH_PX, safeH / IMAGE_HEIGHT_PX)
            val drawnW = IMAGE_WIDTH_PX * scale
            val drawnH = IMAGE_HEIGHT_PX * scale
            return FittedImageBounds(
                offsetX = (safeW - drawnW) * 0.5f,
                offsetY = (safeH - drawnH) * COVER_VERTICAL_BIAS,
                width = drawnW,
                height = drawnH,
                scale = scale,
                isFullBleedCover = true
            )
        }

        // Aspect-safe fit inside full-bleed scenic airport cover so wide/tablet/landscape displays
        // keep 100% of top HUD, PLAY button, and bottom navigation uncropped with zero blank blue gaps.
        val scale = min(safeW / IMAGE_WIDTH_PX, safeH / IMAGE_HEIGHT_PX)
        val drawnW = IMAGE_WIDTH_PX * scale
        val drawnH = IMAGE_HEIGHT_PX * scale
        return FittedImageBounds(
            offsetX = (safeW - drawnW) * 0.5f,
            offsetY = (safeH - drawnH) * 0.5f,
            width = drawnW,
            height = drawnH,
            scale = scale,
            isFullBleedCover = false
        )
    }

    fun computeFittedBounds(containerWidthPx: Float, containerHeightPx: Float): FittedImageBounds =
        computeLayoutBounds(containerWidthPx, containerHeightPx)

    /**
     * Computes the exact downward pixel shift needed to place the Homepage header (Coins, Level badge,
     * and Settings icon) cleanly below the Android status bar and camera cutout safe area while keeping
     * the full-bleed airport sky extending behind the status bar and leaving the airplane/tower unobstructed.
     */
    fun computeHeaderShiftPx(
        bounds: FittedImageBounds,
        safeTopInsetPx: Float,
        extraTopMarginPx: Float = 0f
    ): Float {
        if (safeTopInsetPx <= 0f) return 0f
        val targetHeaderTopPx = safeTopInsetPx + extraTopMarginPx.coerceAtLeast(0f)
        val currentHeaderTopPx = bounds.offsetY + HEADER_TOP_NORM * bounds.height
        val neededShift = (targetHeaderTopPx - currentHeaderTopPx).coerceAtLeast(0f)
        return neededShift.coerceAtMost(bounds.height * MAX_HEADER_SHIFT_FRACTION)
    }
}

private data class HeaderCutoutAssets(
    val cutoutBitmap: ImageBitmap,
    val headerSrcHeight: Int,
    val topSkyColor: Color,
    val seamSkyColor: Color
)

/**
 * Extracts a pixel-exact transparent cutout of the original top header (Coins pill, Level 1 winged
 * shield + 3 stars, and Settings gear orb) from `bg_homepage_reference.png` by flood-filling only
 * the exterior sky pixels around the three header elements, while sampling the exact sky gradient
 * colors so the sky extends seamlessly behind the Android status bar and camera cutout.
 */
private fun extractHeaderCutoutAssets(source: ImageBitmap): HeaderCutoutAssets {
    val rawBmp = source.asAndroidBitmap()
    val needsSoftwareCopy = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
        rawBmp.config == Bitmap.Config.HARDWARE
    val androidBmp = if (needsSoftwareCopy) {
        rawBmp.copy(Bitmap.Config.ARGB_8888, false) ?: rawBmp
    } else {
        rawBmp
    }
    val w = androidBmp.width
    val fullH = androidBmp.height
    val stripH = (fullH * HomepageReferenceLayout.HEADER_STRIP_BOTTOM_NORM)
        .roundToInt()
        .coerceIn(1, fullH)

    val pixels = IntArray(w * stripH)
    androidBmp.getPixels(pixels, 0, w, 0, 0, w, stripH)
    if (needsSoftwareCopy && androidBmp !== rawBmp) {
        androidBmp.recycle()
    }

    // Sample exact airport sky colors at top edge and bottom seam (between Level badge & Settings)
    val sampleX = (w * 0.74f).roundToInt().coerceIn(0, w - 1)
    val topSkyColor = Color(pixels[2.coerceAtMost(stripH - 1) * w + sampleX])
    val seamSkyColor = Color(pixels[(stripH - 1) * w + sampleX])

    // Mark protected interior bounding boxes so flood-fill can never enter button interiors
    val protectedMask = BooleanArray(w * stripH)
    fun protectRect(norm: NormalizedRect) {
        val x0 = (norm.left * w).roundToInt().coerceIn(0, w - 1)
        val x1 = (norm.right * w).roundToInt().coerceIn(0, w - 1)
        val y0 = (norm.top * fullH).roundToInt().coerceIn(0, stripH - 1)
        val y1 = (norm.bottom * fullH).roundToInt().coerceIn(0, stripH - 1)
        for (y in y0..y1) {
            val rowOff = y * w
            for (x in x0..x1) {
                protectedMask[rowOff + x] = true
            }
        }
    }
    protectRect(HomepageReferenceLayout.COIN_VALUE_WINDOW)
    protectRect(HomepageReferenceLayout.LEVEL_TITLE_WINDOW)
    // Protect Settings circular interior
    val settings = HomepageReferenceLayout.SETTINGS_HOTSPOT
    val scx = ((settings.left + settings.right) * 0.5f) * w
    val scy = ((settings.top + settings.bottom) * 0.5f) * fullH
    val sr = min(settings.width * w, settings.height * fullH) * 0.36f
    val sr2 = sr * sr
    for (y in max(0, (scy - sr).roundToInt())..min(stripH - 1, (scy + sr).roundToInt())) {
        val dy = y - scy
        val rowOff = y * w
        for (x in max(0, (scx - sr).roundToInt())..min(w - 1, (scx + sr).roundToInt())) {
            val dx = x - scx
            if (dx * dx + dy * dy <= sr2) {
                protectedMask[rowOff + x] = true
            }
        }
    }

    fun isExteriorSkyPixel(argb: Int): Boolean {
        val r = (argb ushr 16) and 0xFF
        val g = (argb ushr 8) and 0xFF
        val b = argb and 0xFF
        return r <= 40 && g in 78..166 && b >= 200 && (b - r) >= 165
    }

    val visited = BooleanArray(w * stripH)
    val queue = IntArray(w * stripH)
    var qHead = 0
    var qTail = 0

    fun trySeed(idx: Int) {
        if (!visited[idx] && !protectedMask[idx] && isExteriorSkyPixel(pixels[idx])) {
            visited[idx] = true
            queue[qTail++] = idx
        }
    }

    // Seed flood-fill from all 4 outer borders of the top header strip
    for (x in 0 until w) {
        trySeed(x)
        trySeed((stripH - 1) * w + x)
    }
    for (y in 0 until stripH) {
        trySeed(y * w)
        trySeed(y * w + (w - 1))
    }

    while (qHead < qTail) {
        val cur = queue[qHead++]
        pixels[cur] = 0x00000000
        val x = cur % w
        val y = cur / w
        if (x > 0) trySeed(cur - 1)
        if (x < w - 1) trySeed(cur + 1)
        if (y > 0) trySeed(cur - w)
        if (y < stripH - 1) trySeed(cur + w)
    }

    // Gentle 1px anti-alias edge softening on blue sky fringe pixels touching transparent exterior
    for (y in 1 until stripH - 1) {
        val rowOff = y * w
        for (x in 1 until w - 1) {
            val idx = rowOff + x
            if (visited[idx] || protectedMask[idx]) continue
            if (visited[idx - 1] || visited[idx + 1] || visited[idx - w] || visited[idx + w]) {
                val argb = pixels[idx]
                val r = (argb ushr 16) and 0xFF
                val g = (argb ushr 8) and 0xFF
                val b = argb and 0xFF
                if (r <= 62 && g in 90..185 && b >= 195 && (b - r) >= 138) {
                    pixels[idx] = (0x58 shl 24) or (argb and 0x00FFFFFF)
                }
            }
        }
    }

    val cutoutBmp = Bitmap.createBitmap(pixels, w, stripH, Bitmap.Config.ARGB_8888)
    return HeaderCutoutAssets(
        cutoutBitmap = cutoutBmp.asImageBitmap(),
        headerSrcHeight = stripH,
        topSkyColor = topSkyColor,
        seamSkyColor = seamSkyColor
    )
}

/**
 * Full-screen 100% edge-to-edge Homepage rendering the exact user-attached airport homescreen artwork
 * (`bg_homepage_reference.png`) extending to all four edges and corners with zero blue blank gaps:
 * - Android safe-area aware top header (Coins, Level + 3 Stars, Settings) cleanly positioned below
 *   the device status bar and camera punch-hole/notch while the airport sky extends seamlessly behind it
 * - Cover-style full-screen scaling across portrait mobile phones preserving exact aspect ratio
 * - Full-bleed scenic airport cover behind uncropped reference artwork on 9:16/tablet/landscape screens
 * - Dynamic live Coin balance and current Level + Star progress seamlessly integrated
 * - Accurately positioned independent interactive overlays with press feedback and tap debounce
 *   wired to every existing game screen and reward system.
 */
@Composable
fun GameHomepageScreen(
    currentLevelNumber: Int,
    currentLevelStars: Int,
    coins: Int,
    onPlayClick: () -> Unit,
    onHomeClick: () -> Unit,
    onShopClick: () -> Unit,
    onLevelsClick: () -> Unit,
    onDailyBonusClick: () -> Unit,
    onSettingsClick: () -> Unit,
    onAddCoinsClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    // Shared debounce guard preventing accidental double-taps or duplicate screen launches
    var lastTapElapsedMs by remember { mutableLongStateOf(0L) }
    fun runDebounced(action: () -> Unit) {
        val now = SystemClock.elapsedRealtime()
        if (now - lastTapElapsedMs >= HomepageReferenceLayout.TAP_DEBOUNCE_MS) {
            lastTapElapsedMs = now
            action()
        }
    }

    val clampedStars = currentLevelStars.coerceIn(0, 3)
    val formattedCoins = remember(coins) {
        NumberFormat.getNumberInstance(Locale.US).format(coins)
    }
    val homepageBitmap = ImageBitmap.imageResource(id = R.drawable.bg_homepage_reference)
    val headerCutout = remember(homepageBitmap) { extractHeaderCutoutAssets(homepageBitmap) }
    val homepageContentDesc = stringResource(R.string.cd_homepage_background)
    val hostView = LocalView.current

    // Occupy 100% of available screen width and height edge-to-edge with zero inset margins or blue gaps
    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .clipToBounds()
            .testTag("game_homepage_screen")
    ) {
        val density = LocalDensity.current
        val availWpx = with(density) { maxWidth.toPx() }
        val availHpx = with(density) { maxHeight.toPx() }
        val bounds = HomepageReferenceLayout.computeLayoutBounds(availWpx, availHpx)

        // Read actual Android status bar + camera cutout safe area (including ignoringVisibility so
        // physical punch-hole/status bar height is always respected across all Android OEMs)
        val liveStatusTopPx = WindowInsets.statusBars.getTop(density).toFloat()
        val liveCutoutTopPx = WindowInsets.displayCutout.getTop(density).toFloat()
        val physicalTopInsetPx = remember(hostView, availWpx, availHpx, liveStatusTopPx, liveCutoutTopPx) {
            val rootInsets = hostView.rootWindowInsets
            if (rootInsets != null) {
                WindowInsetsCompat.toWindowInsetsCompat(rootInsets)
                    .getInsetsIgnoringVisibility(
                        WindowInsetsCompat.Type.statusBars() or WindowInsetsCompat.Type.displayCutout()
                    ).top.toFloat()
            } else {
                0f
            }
        }
        val safeTopInsetPx = max(max(liveStatusTopPx, liveCutoutTopPx), physicalTopInsetPx)
        val extraTopBufferPx = with(density) { 8.dp.toPx() }
        val headerShiftPx = HomepageReferenceLayout.computeHeaderShiftPx(
            bounds = bounds,
            safeTopInsetPx = safeTopInsetPx,
            extraTopMarginPx = extraTopBufferPx
        )
        val headerBounds = bounds.copy(offsetY = bounds.offsetY + headerShiftPx)

        // 0. For wider/shorter displays (9:18, 9:16, tablets, landscape), extend the middle scenic
        // airport & road band edge-to-edge across 100% of all four corners with zero duplicated buttons
        if (!bounds.isFullBleedCover) {
            val scenicBlurModifier = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                Modifier.blur(16.dp)
            } else {
                Modifier
            }
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .then(scenicBlurModifier)
            ) {
                val srcW = homepageBitmap.width
                val srcTop = (homepageBitmap.height * 0.10f).roundToInt()
                val srcH = (homepageBitmap.height * 0.62f).roundToInt().coerceAtLeast(1)
                val coverScale = max(size.width / srcW.toFloat(), size.height / srcH.toFloat())
                val dstW = (srcW * coverScale).roundToInt().coerceAtLeast(1)
                val dstH = (srcH * coverScale).roundToInt().coerceAtLeast(1)
                val dstX = ((size.width - dstW) * 0.5f).roundToInt()
                val dstY = ((size.height - dstH) * 0.5f).roundToInt()

                drawImage(
                    image = homepageBitmap,
                    srcOffset = IntOffset(0, srcTop),
                    srcSize = IntSize(srcW, srcH),
                    dstOffset = IntOffset(dstX, dstY),
                    dstSize = IntSize(dstW, dstH),
                    filterQuality = FilterQuality.Medium
                )
                // Gentle atmospheric scrim so the crisp uncropped foreground stands out cleanly
                drawRect(color = Color(0x28061F52))
            }
        }

        // 1. Exact untouched reference artwork drawn pixel-aligned at exact native aspect ratio,
        // with the top header cleanly shifted below the Android status bar and camera cutout.
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .semantics { contentDescription = homepageContentDesc }
        ) {
            if (!bounds.isFullBleedCover && bounds.offsetX > 1f) {
                val edgeShadowW = 24f.coerceAtMost(bounds.offsetX)
                drawRect(
                    brush = Brush.horizontalGradient(
                        colors = listOf(Color.Transparent, Color(0x55001030)),
                        startX = bounds.offsetX - edgeShadowW,
                        endX = bounds.offsetX
                    ),
                    topLeft = Offset(bounds.offsetX - edgeShadowW, bounds.offsetY),
                    size = Size(edgeShadowW, bounds.height)
                )
                drawRect(
                    brush = Brush.horizontalGradient(
                        colors = listOf(Color(0x55001030), Color.Transparent),
                        startX = bounds.offsetX + bounds.width,
                        endX = bounds.offsetX + bounds.width + edgeShadowW
                    ),
                    topLeft = Offset(bounds.offsetX + bounds.width, bounds.offsetY),
                    size = Size(edgeShadowW, bounds.height)
                )
            }

            if (headerShiftPx > 0.5f) {
                val stripSrcH = headerCutout.headerSrcHeight
                val stripFrac = stripSrcH.toFloat() / homepageBitmap.height.toFloat()
                val seamDstY = bounds.offsetY + stripFrac * bounds.height
                val drawnStripH = (stripFrac * bounds.height).roundToInt().coerceAtLeast(1)
                val bodySrcH = (homepageBitmap.height - stripSrcH).coerceAtLeast(1)
                val bodyDstY = seamDstY.roundToInt()
                val bodyDstH = ((bounds.offsetY + bounds.height).roundToInt() - bodyDstY).coerceAtLeast(1)

                // A. Seamless sunlit sky extending behind the Android status bar and camera cutout
                val skyTopY = min(0f, bounds.offsetY)
                val skyFillH = (seamDstY - skyTopY + 3f).coerceAtLeast(1f)
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(headerCutout.topSkyColor, headerCutout.seamSkyColor),
                        startY = skyTopY,
                        endY = seamDstY + 3f
                    ),
                    topLeft = Offset(bounds.offsetX, skyTopY),
                    size = Size(bounds.width, skyFillH)
                )

                // B. Main untouched airport, airplane, tower, taxi, PLAY & bottom nav scene
                drawImage(
                    image = homepageBitmap,
                    srcOffset = IntOffset(0, stripSrcH),
                    srcSize = IntSize(homepageBitmap.width, bodySrcH),
                    dstOffset = IntOffset(bounds.offsetX.roundToInt(), bodyDstY),
                    dstSize = IntSize(bounds.width.roundToInt().coerceAtLeast(1), bodyDstH),
                    filterQuality = FilterQuality.High
                )

                // C. Original Coins, Level 1 + 3 Stars, and Settings header shifted cleanly below safe area
                drawImage(
                    image = headerCutout.cutoutBitmap,
                    dstOffset = IntOffset(
                        headerBounds.offsetX.roundToInt(),
                        headerBounds.offsetY.roundToInt()
                    ),
                    dstSize = IntSize(
                        headerBounds.width.roundToInt().coerceAtLeast(1),
                        drawnStripH
                    ),
                    filterQuality = FilterQuality.High
                )
            } else {
                drawImage(
                    image = homepageBitmap,
                    dstOffset = IntOffset(bounds.offsetX.roundToInt(), bounds.offsetY.roundToInt()),
                    dstSize = IntSize(
                        bounds.width.roundToInt().coerceAtLeast(1),
                        bounds.height.roundToInt().coerceAtLeast(1)
                    ),
                    filterQuality = FilterQuality.High
                )
            }
        }

        // 2. Dynamic Coin Balance value seamlessly covering only the static "1,250" text inside the blue capsule
        DynamicOverlayBox(
            bounds = headerBounds,
            rect = HomepageReferenceLayout.COIN_VALUE_WINDOW,
            modifier = Modifier.zIndex(2f)
        ) { boxHeightPx ->
            val coinFontSizeSp = with(density) {
                val base = (boxHeightPx * 0.56f).toSp().value
                val shrink = when {
                    formattedCoins.length >= 7 -> 0.78f
                    formattedCoins.length >= 6 -> 0.88f
                    else -> 1.0f
                }
                (base * shrink).coerceIn(10f, 22f).sp
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(4.dp))
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color(0xFF033CB4),
                                Color(0xFF042992),
                                Color(0xFF00289C)
                            )
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = formattedCoins,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = coinFontSizeSp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = (-0.2).sp,
                        shadow = Shadow(
                            color = Color(0xCC000E38),
                            offset = Offset(0f, 1.5f),
                            blurRadius = 2.5f
                        )
                    ),
                    color = Color.White,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Clip,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.testTag("homepage_coins_value")
                )
            }
        }

        // 3. Clean star-free blue Level header ("Level X") perfectly centered inside the winged blue shield.
        // Uses exact TextMeasurer fitting against both box width and height so 1-, 2-, and 3-digit levels
        // ("Level 1", "Level 10", "Level 100", "Level 250") stay crisp, balanced, and never clip.
        DynamicOverlayBox(
            bounds = headerBounds,
            rect = HomepageReferenceLayout.LEVEL_TITLE_WINDOW,
            modifier = Modifier.zIndex(2f)
        ) { _ ->
            val levelText = stringResource(R.string.hud_level_title, currentLevelNumber)
            val textMeasurer = rememberTextMeasurer()
            val baseStyle = MaterialTheme.typography.titleLarge.copy(
                fontWeight = FontWeight.Black,
                letterSpacing = 0.2.sp,
                platformStyle = PlatformTextStyle(includeFontPadding = false),
                shadow = Shadow(
                    color = Color(0xD800134A),
                    offset = Offset(0f, 1.8f),
                    blurRadius = 3.2f
                )
            )
            val shieldShape = RoundedCornerShape(10.dp)
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(shieldShape)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color(0xFF0A84FF),
                                Color(0xFF005EDE),
                                Color(0xFF003EB5),
                                Color(0xFF002B96)
                            )
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                val boxWdp = maxWidth.value
                val boxHdp = maxHeight.value
                val horizontalPadDp = (boxWdp * 0.065f).coerceIn(5f, 10f).dp
                val availTextWPx = with(density) { (maxWidth - horizontalPadDp * 2).toPx().coerceAtLeast(24f) }
                val availTextHPx = with(density) { (maxHeight - 4.dp).toPx().coerceAtLeast(14f) }

                val fittedFontSizeSp = remember(levelText, availTextWPx, availTextHPx, baseStyle) {
                    val startSp = HomepageReferenceLayout
                        .computeLevelHeaderFontSizeSp(levelText, boxWdp, boxHdp)
                        .coerceAtMost(22f)
                    var candidateSp = max(startSp, 18f).coerceAtMost(22f)
                    val minSp = 9.5f
                    while (candidateSp > minSp) {
                        val measured = textMeasurer.measure(
                            text = levelText,
                            style = baseStyle.copy(
                                fontSize = candidateSp.sp,
                                lineHeight = (candidateSp * 1.04f).sp
                            ),
                            maxLines = 1,
                            softWrap = false,
                            constraints = Constraints()
                        )
                        if (measured.size.width <= availTextWPx && measured.size.height <= availTextHPx) {
                            break
                        }
                        candidateSp -= 0.5f
                    }
                    candidateSp.coerceAtLeast(minSp)
                }

                // Subtle glossy upper sky sheen matching the original blue shield finish
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colorStops = arrayOf(
                                    0.0f to Color.White.copy(alpha = 0.24f),
                                    0.38f to Color.White.copy(alpha = 0.04f),
                                    0.42f to Color.Transparent
                                )
                            )
                        )
                )

                Text(
                    text = levelText,
                    style = baseStyle.copy(
                        fontSize = fittedFontSizeSp.sp,
                        lineHeight = (fittedFontSizeSp * 1.04f).sp
                    ),
                    color = Color.White,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Clip,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .padding(horizontal = horizontalPadDp)
                        .testTag("homepage_level_value")
                )
            }
        }

        // 5. Independent Interactive Hotspots — Top HUD Row (aligned below status bar & camera cutout)
        ReferenceHotspotButton(
            bounds = headerBounds,
            viewportWidthPx = availWpx,
            viewportHeightPx = availHpx,
            rect = HomepageReferenceLayout.COIN_BALANCE_HOTSPOT,
            shape = RoundedCornerShape(50),
            contentDesc = stringResource(R.string.cd_homepage_coins),
            testTag = "homepage_coins_button",
            onClick = { runDebounced(onAddCoinsClick) }
        )

        ReferenceHotspotButton(
            bounds = headerBounds,
            viewportWidthPx = availWpx,
            viewportHeightPx = availHpx,
            rect = HomepageReferenceLayout.ADD_COINS_PLUS_HOTSPOT,
            shape = CircleShape,
            contentDesc = stringResource(R.string.cd_add_coins),
            testTag = "homepage_add_coins_button",
            onClick = { runDebounced(onAddCoinsClick) }
        )

        ReferenceHotspotButton(
            bounds = headerBounds,
            viewportWidthPx = availWpx,
            viewportHeightPx = availHpx,
            rect = HomepageReferenceLayout.LEVEL_BADGE_HOTSPOT,
            shape = RoundedCornerShape(22.dp),
            contentDesc = stringResource(R.string.cd_homepage_level_badge, currentLevelNumber, clampedStars),
            testTag = "homepage_level_badge_button",
            onClick = { runDebounced(onLevelsClick) }
        )

        ReferenceHotspotButton(
            bounds = headerBounds,
            viewportWidthPx = availWpx,
            viewportHeightPx = availHpx,
            rect = HomepageReferenceLayout.SETTINGS_HOTSPOT,
            shape = CircleShape,
            contentDesc = stringResource(R.string.cd_settings),
            testTag = "homepage_settings_button",
            onClick = { runDebounced(onSettingsClick) }
        )

        // 6. Main Section — Green PLAY Button
        ReferenceHotspotButton(
            bounds = bounds,
            viewportWidthPx = availWpx,
            viewportHeightPx = availHpx,
            rect = HomepageReferenceLayout.PLAY_HOTSPOT,
            shape = RoundedCornerShape(50),
            contentDesc = stringResource(R.string.cd_homepage_play),
            testTag = "homepage_play_button",
            pressHighlightAlpha = 0.28f,
            onClick = { runDebounced(onPlayClick) }
        )

        // 7. Bottom Navigation Bar — Home | Shop | Levels | Daily Bonus
        ReferenceHotspotButton(
            bounds = bounds,
            viewportWidthPx = availWpx,
            viewportHeightPx = availHpx,
            rect = HomepageReferenceLayout.NAV_HOME_HOTSPOT,
            shape = RoundedCornerShape(18.dp),
            contentDesc = stringResource(R.string.cd_homepage_home),
            testTag = "homepage_home_button",
            onClick = { runDebounced(onHomeClick) }
        )

        ReferenceHotspotButton(
            bounds = bounds,
            viewportWidthPx = availWpx,
            viewportHeightPx = availHpx,
            rect = HomepageReferenceLayout.NAV_SHOP_HOTSPOT,
            shape = RoundedCornerShape(18.dp),
            contentDesc = stringResource(R.string.cd_shop),
            testTag = "homepage_shop_button",
            onClick = { runDebounced(onShopClick) }
        )

        ReferenceHotspotButton(
            bounds = bounds,
            viewportWidthPx = availWpx,
            viewportHeightPx = availHpx,
            rect = HomepageReferenceLayout.NAV_LEVELS_HOTSPOT,
            shape = RoundedCornerShape(18.dp),
            contentDesc = stringResource(R.string.cd_homepage_levels),
            testTag = "homepage_levels_button",
            onClick = { runDebounced(onLevelsClick) }
        )

        ReferenceHotspotButton(
            bounds = bounds,
            viewportWidthPx = availWpx,
            viewportHeightPx = availHpx,
            rect = HomepageReferenceLayout.NAV_DAILY_BONUS_HOTSPOT,
            shape = RoundedCornerShape(18.dp),
            contentDesc = stringResource(R.string.cd_daily_bonus),
            testTag = "homepage_daily_bonus_button",
            onClick = { runDebounced(onDailyBonusClick) }
        )
    }
}

@Composable
private fun DynamicOverlayBox(
    bounds: FittedImageBounds,
    rect: NormalizedRect,
    modifier: Modifier = Modifier,
    content: @Composable (heightPx: Float) -> Unit
) {
    val density = LocalDensity.current
    val xPx = bounds.offsetX + rect.left * bounds.width
    val yPx = bounds.offsetY + rect.top * bounds.height
    val wPx = rect.width * bounds.width
    val hPx = rect.height * bounds.height

    Box(
        modifier = modifier
            .offset(
                x = with(density) { xPx.toDp() },
                y = with(density) { yPx.toDp() }
            )
            .width(with(density) { wPx.toDp() })
            .height(with(density) { hPx.toDp() }),
        contentAlignment = Alignment.Center
    ) {
        content(hPx)
    }
}

@Composable
private fun ReferenceHotspotButton(
    bounds: FittedImageBounds,
    viewportWidthPx: Float,
    viewportHeightPx: Float,
    rect: NormalizedRect,
    shape: Shape,
    contentDesc: String,
    testTag: String,
    onClick: () -> Unit,
    pressHighlightAlpha: Float = 0.24f,
    interactionSource: MutableInteractionSource? = null
) {
    val density = LocalDensity.current
    val rawLeft = bounds.offsetX + rect.left * bounds.width
    val rawTop = bounds.offsetY + rect.top * bounds.height
    val rawRight = bounds.offsetX + rect.right * bounds.width
    val rawBottom = bounds.offsetY + rect.bottom * bounds.height

    // Clamp interactive hit area to visible screen edges so edge buttons remain cleanly tappable
    val clampedLeft = rawLeft.coerceIn(0f, viewportWidthPx)
    val clampedTop = rawTop.coerceIn(0f, viewportHeightPx)
    val clampedRight = rawRight.coerceIn(clampedLeft, viewportWidthPx)
    val clampedBottom = rawBottom.coerceIn(clampedTop, viewportHeightPx)
    val wPx = (clampedRight - clampedLeft).coerceAtLeast(1f)
    val hPx = (clampedBottom - clampedTop).coerceAtLeast(1f)

    val resolvedInteraction = interactionSource ?: remember { MutableInteractionSource() }

    // zIndex(10f) guarantees every Homepage icon hit-area sits strictly above the artwork
    // and dynamic text layers with zero invisible blockers or clipped corner taps.
    Box(
        modifier = Modifier
            .zIndex(10f)
            .offset(
                x = with(density) { clampedLeft.toDp() },
                y = with(density) { clampedTop.toDp() }
            )
            .width(with(density) { wPx.toDp() })
            .height(with(density) { hPx.toDp() })
            .background(Color.Transparent)
            .semantics {
                contentDescription = contentDesc
                role = Role.Button
            }
            .clickable(
                interactionSource = resolvedInteraction,
                indication = null,
                onClick = onClick
            )
            .testTag(testTag)
    )
}
