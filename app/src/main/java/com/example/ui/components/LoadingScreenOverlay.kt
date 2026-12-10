package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import kotlin.math.max

/**
 * Full-screen custom loading screen displaying the exact user-attached loading artwork
 * (bg_loading_screen.png, 842 x 1867) without distortion (ContentScale.Crop), a live
 * real-progress golden bar with animated sliding white car icon, complete touch blocking,
 * and a clean Retry error prompt if essential assets fail to load.
 */
@Composable
fun GameLoadingScreenOverlay(
    visible: Boolean,
    progress: Float,
    errorMessage: String? = null,
    onRetry: (() -> Unit)? = null,
    onReturnHome: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val clampedProgress = progress.coerceIn(0f, 1f)
    val animatedProgress by animateFloatAsState(
        targetValue = clampedProgress,
        animationSpec = tween(durationMillis = 160, easing = FastOutSlowInEasing),
        label = "loading_bar_progress"
    )

    val stripeTransition = rememberInfiniteTransition(label = "loading_stripes")
    val stripeShift by stripeTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 580, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "loading_stripe_shift"
    )

    AnimatedVisibility(
        visible = visible,
        enter = androidx.compose.animation.EnterTransition.None,
        exit = fadeOut(animationSpec = tween(durationMillis = 200)),
        modifier = modifier.fillMaxSize()
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF0A4FD6))
                // Strictly block ALL user touches while loading so gameplay cannot be triggered prematurely
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
                .testTag("game_loading_screen")
        ) {
            val density = LocalDensity.current
            val screenWpx = with(density) { maxWidth.toPx() }
            val screenHpx = with(density) { maxHeight.toPx() }

            // Exact native pixel dimensions of the newly attached bg_loading_screen.png (842 x 1867)
            val imgW = 842f
            val imgH = 1867f
            val cropScale = max(screenWpx / imgW, screenHpx / imgH)
            val drawnW = imgW * cropScale
            val drawnH = imgH * cropScale
            val offsetXpx = (screenWpx - drawnW) * 0.5f
            val offsetYpx = (screenHpx - drawnH) * 0.5f

            // Exact measured progress bar capsule track inside newly attached bg_loading_screen.png (842 x 1867)
            val barLeftPx = offsetXpx + (0.129f * drawnW)
            val barTopPx = offsetYpx + (0.838f * drawnH)
            val barWidthPx = (0.742f * drawnW)
            val barHeightPx = (0.038f * drawnH)

            val barLeftDp = with(density) { barLeftPx.toDp() }
            val barTopDp = with(density) { barTopPx.toDp() }
            val barWidthDp = with(density) { barWidthPx.toDp() }
            val barHeightDp = with(density) { barHeightPx.toDp() }

            // 1. Full-screen untouched custom loading screen artwork preserving portrait proportions
            Image(
                painter = painterResource(id = R.drawable.bg_loading_screen),
                contentDescription = stringResource(R.string.cd_loading_screen),
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )

            // 2. Live real-progress capsule bar with sliding white car icon aligned over artwork track
            Box(
                modifier = Modifier
                    .offset(x = barLeftDp, y = barTopDp)
                    .width(barWidthDp)
                    .height(barHeightDp)
                    .clip(RoundedCornerShape(50))
                    .testTag("loading_progress_bar")
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height
                    val radius = h * 0.5f
                    val borderStroke = h * 0.105f

                    // Deep royal navy inner track cleanly covering the static bar in the image
                    drawRoundRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(Color(0xFF06256B), Color(0xFF0A3994), Color(0xFF082D7A))
                        ),
                        cornerRadius = CornerRadius(radius, radius)
                    )

                    val inset = borderStroke * 1.05f
                    val innerW = (w - inset * 2f).coerceAtLeast(0f)
                    val innerH = (h - inset * 2f).coerceAtLeast(0f)
                    val innerR = innerH * 0.5f
                    val carWidth = innerH * 1.48f
                    val minFill = (innerH * 1.1f).coerceAtMost(innerW)
                    val fillW = if (animatedProgress <= 0.01f) {
                        minFill * 0.55f
                    } else {
                        (minFill + (innerW - minFill) * animatedProgress).coerceIn(minFill, innerW)
                    }

                    // Golden glossy progress fill
                    val fillPath = Path().apply {
                        addRoundRect(
                            RoundRect(
                                left = inset,
                                top = inset,
                                right = inset + fillW,
                                bottom = inset + innerH,
                                cornerRadius = CornerRadius(innerR, innerR)
                            )
                        )
                    }

                    clipPath(fillPath) {
                        drawRect(
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    Color(0xFFFFF04A),
                                    Color(0xFFFFC908),
                                    Color(0xFFF39800)
                                )
                            ),
                            topLeft = Offset(inset, inset),
                            size = Size(fillW, innerH)
                        )

                        // Animated diagonal shimmer stripes showing active loading
                        val stripeW = innerH * 0.62f
                        val step = stripeW * 2f
                        val shiftPx = stripeShift * step
                        var sx = inset - innerH * 2f + shiftPx
                        while (sx < inset + fillW + innerH) {
                            val stripePath = Path().apply {
                                moveTo(sx, inset + innerH)
                                lineTo(sx + stripeW, inset + innerH)
                                lineTo(sx + stripeW + innerH * 0.52f, inset)
                                lineTo(sx + innerH * 0.52f, inset)
                                close()
                            }
                            drawPath(path = stripePath, color = Color(0x36FFFBE0))
                            sx += step
                        }

                        // Top specular gloss highlight along fill
                        drawRoundRect(
                            brush = Brush.verticalGradient(
                                colors = listOf(Color(0x88FFFFFF), Color(0x00FFFFFF))
                            ),
                            topLeft = Offset(inset + innerH * 0.14f, inset + innerH * 0.08f),
                            size = Size((fillW - innerH * 0.28f).coerceAtLeast(0f), innerH * 0.36f),
                            cornerRadius = CornerRadius(innerR * 0.5f, innerR * 0.5f)
                        )
                    }

                    // Cute white cartoon car with speed lines sliding at the tip of the golden bar
                    val carRight = (inset + fillW + carWidth * 0.28f).coerceAtMost(w - inset - 2f)
                    val carLeft = (carRight - carWidth).coerceAtLeast(inset + 2f)
                    val carH = innerH * 0.78f
                    val carBottom = inset + innerH * 0.90f
                    val carTop = carBottom - carH

                    // Speed lines trailing left of the car
                    val speedStroke = (innerH * 0.085f).coerceAtLeast(1.5f)
                    for (lineIdx in 0..2) {
                        val ly = carTop + carH * (0.30f + lineIdx * 0.24f)
                        val lLen = innerH * (0.55f - lineIdx * 0.11f)
                        val lxEnd = carLeft - innerH * 0.08f
                        val lxStart = (lxEnd - lLen).coerceAtLeast(inset + 3f)
                        if (lxEnd > lxStart + 2f) {
                            drawLine(
                                color = Color.White.copy(alpha = 0.92f),
                                start = Offset(lxStart, ly),
                                end = Offset(lxEnd, ly),
                                strokeWidth = speedStroke,
                                cap = StrokeCap.Round
                            )
                        }
                    }

                    // Car silhouette body (white fill with crisp navy outline matching artwork)
                    val cw = carRight - carLeft
                    val carBodyPath = Path().apply {
                        moveTo(carLeft + cw * 0.06f, carBottom - carH * 0.18f)
                        lineTo(carLeft + cw * 0.06f, carTop + carH * 0.45f)
                        lineTo(carLeft + cw * 0.22f, carTop + carH * 0.42f)
                        lineTo(carLeft + cw * 0.34f, carTop + carH * 0.08f)
                        lineTo(carLeft + cw * 0.68f, carTop + carH * 0.08f)
                        lineTo(carLeft + cw * 0.80f, carTop + carH * 0.42f)
                        lineTo(carLeft + cw * 0.94f, carTop + carH * 0.46f)
                        lineTo(carLeft + cw * 0.96f, carBottom - carH * 0.18f)
                        close()
                    }
                    drawPath(path = carBodyPath, color = Color.White)
                    drawPath(
                        path = carBodyPath,
                        color = Color(0xFF0A245E),
                        style = Stroke(width = (h * 0.045f).coerceAtLeast(1.5f))
                    )

                    // Tiny car windows
                    drawRoundRect(
                        color = Color(0xFF0B3C99),
                        topLeft = Offset(carLeft + cw * 0.35f, carTop + carH * 0.18f),
                        size = Size(cw * 0.15f, carH * 0.24f),
                        cornerRadius = CornerRadius(2f, 2f)
                    )
                    drawRoundRect(
                        color = Color(0xFF0B3C99),
                        topLeft = Offset(carLeft + cw * 0.54f, carTop + carH * 0.18f),
                        size = Size(cw * 0.16f, carH * 0.24f),
                        cornerRadius = CornerRadius(2f, 2f)
                    )

                    // Two wheels
                    val wheelR = carH * 0.20f
                    val wheelY = carBottom - wheelR * 0.82f
                    for (wxFrac in listOf(0.27f, 0.74f)) {
                        val cx = carLeft + cw * wxFrac
                        drawCircle(color = Color(0xFF0A245E), radius = wheelR, center = Offset(cx, wheelY))
                        drawCircle(color = Color.White, radius = wheelR * 0.48f, center = Offset(cx, wheelY))
                    }

                    // Crisp white outer capsule border matching the attached loading screen
                    drawRoundRect(
                        color = Color.White,
                        topLeft = Offset(borderStroke * 0.5f, borderStroke * 0.5f),
                        size = Size(w - borderStroke, h - borderStroke),
                        cornerRadius = CornerRadius(radius, radius),
                        style = Stroke(width = borderStroke)
                    )
                }
            }

            // 3. Clean Error & Retry Card if essential 3D assets fail after retries
            if (errorMessage != null && onRetry != null) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(horizontal = 24.dp, vertical = 32.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = Color(0xF00B2560),
                        border = BorderStroke(2.dp, Color(0xFF7CF8FF)),
                        shadowElevation = 12.dp,
                        modifier = Modifier.widthIn(max = 380.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = errorMessage,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp
                                ),
                                color = Color.White,
                                textAlign = TextAlign.Center
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                if (onReturnHome != null) {
                                    val homeInteraction = remember { MutableInteractionSource() }
                                    OutlinedButton(
                                        onClick = onReturnHome,
                                        interactionSource = homeInteraction,
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .globalButtonPressAnimation(homeInteraction)
                                            .testTag("loading_home_button"),
                                        shape = RoundedCornerShape(14.dp),
                                        border = BorderStroke(1.5.dp, Color(0xFF7CF8FF))
                                    ) {
                                        Text(
                                            text = "Home",
                                            color = Color.White,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                                val retryInteraction = remember { MutableInteractionSource() }
                                Button(
                                    onClick = onRetry,
                                    interactionSource = retryInteraction,
                                    modifier = Modifier
                                        .weight(1.3f)
                                        .heightIn(min = 48.dp)
                                        .globalButtonPressAnimation(retryInteraction)
                                        .testTag("loading_retry_button"),
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = Color(0xFF19C92E),
                                        contentColor = Color.White
                                    ),
                                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp)
                                ) {
                                    Text(
                                        text = "Retry",
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 15.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
