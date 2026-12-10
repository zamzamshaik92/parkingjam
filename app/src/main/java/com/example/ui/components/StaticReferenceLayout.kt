package com.example.ui.components

import android.os.Build
import androidx.annotation.DrawableRes
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Shared aspect-safe layout solver for full-screen portrait static UI assets (approx 842 x 1868).
 * - Preserves the exact native aspect ratio with zero stretching or distortion.
 * - On standard portrait smartphones (9:21 through ~9:18.8), renders edge-to-edge full-bleed cover
 *   so all 4 corners fill cleanly with zero blank bars and zero clipped buttons.
 * - On wider/shorter phones (9:16, 9:18), tablets, or landscape, renders a soft full-bleed backdrop
 *   behind the crisp, uncropped foreground image so every interactive button stays 100% visible.
 */
object StaticScreenLayout {
    const val MIN_FULL_BLEED_ASPECT = 0.422f
    const val MAX_FULL_BLEED_ASPECT = 0.480f
    private const val DEFAULT_COVER_VERTICAL_BIAS = 0.42f

    fun computeBounds(
        containerWidthPx: Float,
        containerHeightPx: Float,
        imageWidthPx: Float,
        imageHeightPx: Float,
        coverVerticalBias: Float = DEFAULT_COVER_VERTICAL_BIAS
    ): FittedImageBounds {
        val safeW = containerWidthPx.coerceAtLeast(1f)
        val safeH = containerHeightPx.coerceAtLeast(1f)
        val imgW = imageWidthPx.coerceAtLeast(1f)
        val imgH = imageHeightPx.coerceAtLeast(1f)
        val containerAspect = safeW / safeH

        if (containerAspect in MIN_FULL_BLEED_ASPECT..MAX_FULL_BLEED_ASPECT) {
            val scale = max(safeW / imgW, safeH / imgH)
            val drawnW = imgW * scale
            val drawnH = imgH * scale
            return FittedImageBounds(
                offsetX = (safeW - drawnW) * 0.5f,
                offsetY = (safeH - drawnH) * coverVerticalBias,
                width = drawnW,
                height = drawnH,
                scale = scale,
                isFullBleedCover = true
            )
        }

        val scale = min(safeW / imgW, safeH / imgH)
        val drawnW = imgW * scale
        val drawnH = imgH * scale
        return FittedImageBounds(
            offsetX = (safeW - drawnW) * 0.5f,
            offsetY = (safeH - drawnH) * 0.5f,
            width = drawnW,
            height = drawnH,
            scale = scale,
            isFullBleedCover = false
        )
    }
}

/**
 * Draws an untouched static drawable asset at exact aspect ratio via [FittedImageBounds],
 * automatically extending a soft edge-to-edge backdrop only on non-portrait/tablet viewports.
 */
@Composable
fun StaticFullScreenArtwork(
    @DrawableRes drawableRes: Int,
    bounds: FittedImageBounds,
    contentDesc: String,
    modifier: Modifier = Modifier
) {
    val bitmap = ImageBitmap.imageResource(id = drawableRes)

    if (!bounds.isFullBleedCover) {
        val blurMod = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Modifier.blur(18.dp)
        } else {
            Modifier
        }
        Canvas(
            modifier = modifier
                .fillMaxSize()
                .then(blurMod)
        ) {
            val srcW = bitmap.width
            val srcH = bitmap.height
            val coverScale = max(size.width / srcW.toFloat(), size.height / srcH.toFloat())
            val dstW = (srcW * coverScale).roundToInt().coerceAtLeast(1)
            val dstH = (srcH * coverScale).roundToInt().coerceAtLeast(1)
            val dstX = ((size.width - dstW) * 0.5f).roundToInt()
            val dstY = ((size.height - dstH) * 0.5f).roundToInt()

            drawImage(
                image = bitmap,
                dstOffset = IntOffset(dstX, dstY),
                dstSize = IntSize(dstW, dstH),
                filterQuality = FilterQuality.Medium
            )
            drawRect(color = Color(0x3604173D))
        }
    }

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .semantics { contentDescription = contentDesc }
    ) {
        if (!bounds.isFullBleedCover && bounds.offsetX > 1f) {
            val shadowW = 24f.coerceAtMost(bounds.offsetX)
            drawRect(
                brush = Brush.horizontalGradient(
                    colors = listOf(Color.Transparent, Color(0x55001030)),
                    startX = bounds.offsetX - shadowW,
                    endX = bounds.offsetX
                ),
                topLeft = Offset(bounds.offsetX - shadowW, bounds.offsetY),
                size = Size(shadowW, bounds.height)
            )
            drawRect(
                brush = Brush.horizontalGradient(
                    colors = listOf(Color(0x55001030), Color.Transparent),
                    startX = bounds.offsetX + bounds.width,
                    endX = bounds.offsetX + bounds.width + shadowW
                ),
                topLeft = Offset(bounds.offsetX + bounds.width, bounds.offsetY),
                size = Size(shadowW, bounds.height)
            )
        }

        drawImage(
            image = bitmap,
            dstOffset = IntOffset(bounds.offsetX.roundToInt(), bounds.offsetY.roundToInt()),
            dstSize = IntSize(
                bounds.width.roundToInt().coerceAtLeast(1),
                bounds.height.roundToInt().coerceAtLeast(1)
            ),
            filterQuality = FilterQuality.High
        )
    }
}

/**
 * Places dynamic content (live coin count, inventory count, checkmark, etc.) at exact normalized
 * coordinates inside a rendered static UI image.
 */
@Composable
fun StaticOverlaySlot(
    bounds: FittedImageBounds,
    rect: NormalizedRect,
    modifier: Modifier = Modifier,
    contentAlignment: Alignment = Alignment.Center,
    content: @Composable (widthPx: Float, heightPx: Float) -> Unit
) {
    val density = LocalDensity.current
    val xPx = bounds.offsetX + rect.left * bounds.width
    val yPx = bounds.offsetY + rect.top * bounds.height
    val wPx = (rect.width * bounds.width).coerceAtLeast(1f)
    val hPx = (rect.height * bounds.height).coerceAtLeast(1f)

    Box(
        modifier = modifier
            .offset(
                x = with(density) { xPx.toDp() },
                y = with(density) { yPx.toDp() }
            )
            .width(with(density) { wPx.toDp() })
            .height(with(density) { hPx.toDp() }),
        contentAlignment = contentAlignment
    ) {
        content(wPx, hPx)
    }
}

/**
 * Transparent clickable hit area aligned directly over a button in a static UI image.
 * Preserves exact untouched artwork with zero visible overlay tint/border, zero surrounding-element
 * scaling, and full accessibility semantics.
 */
@Composable
fun StaticHitAreaButton(
    bounds: FittedImageBounds,
    viewportWidthPx: Float,
    viewportHeightPx: Float,
    rect: NormalizedRect,
    shape: Shape,
    contentDesc: String,
    testTag: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    dimWhenDisabled: Boolean = false,
    pressHighlightAlpha: Float = 0.24f,
    interactionSource: MutableInteractionSource? = null
) {
    val density = LocalDensity.current
    val rawLeft = bounds.offsetX + rect.left * bounds.width
    val rawTop = bounds.offsetY + rect.top * bounds.height
    val rawRight = bounds.offsetX + rect.right * bounds.width
    val rawBottom = bounds.offsetY + rect.bottom * bounds.height

    val clampedLeft = rawLeft.coerceIn(0f, viewportWidthPx)
    val clampedTop = rawTop.coerceIn(0f, viewportHeightPx)
    val clampedRight = rawRight.coerceIn(clampedLeft, viewportWidthPx)
    val clampedBottom = rawBottom.coerceIn(clampedTop, viewportHeightPx)
    val wPx = (clampedRight - clampedLeft).coerceAtLeast(1f)
    val hPx = (clampedBottom - clampedTop).coerceAtLeast(1f)

    val resolvedInteraction = interactionSource ?: remember { MutableInteractionSource() }
    val clickableEnabled = enabled || dimWhenDisabled

    Box(
        modifier = Modifier
            .offset(
                x = with(density) { clampedLeft.toDp() },
                y = with(density) { clampedTop.toDp() }
            )
            .width(with(density) { wPx.toDp() })
            .height(with(density) { hPx.toDp() })
            .clip(shape)
            .background(Color.Transparent)
            .semantics {
                contentDescription = contentDesc
                role = Role.Button
            }
            .clickable(
                enabled = clickableEnabled,
                interactionSource = resolvedInteraction,
                indication = null,
                onClick = onClick
            )
            .testTag(testTag)
    )
}
