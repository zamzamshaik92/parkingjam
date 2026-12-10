package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.audio.VibrationResult
import com.example.data.DailyRewardTier
import com.example.data.LevelProgress
import com.example.ui.RewardedAdOutcome
import com.example.ui.ShopPolicy
import com.example.ui.theme.FeaturePriceTextColor
import com.example.ui.theme.featurePriceTextStyle
import kotlinx.coroutines.delay
import java.text.NumberFormat
import java.util.Locale

private val ModalBg = Color(0xFF10326D)
private val ModalCardBg = Color(0xFF19448E)
private val ModalRim = Color(0xFF42C7FF)
private val GoldStar = Color(0xFFFFE44D)
private val EmeraldGreen = Color(0xFF16B832)

/**
 * Pixel-measured normalized hit areas & animated toggle slots on `popup_game_settings.png` (625 x 607),
 * extracted verbatim from the user's attached Game Settings popup design.
 */
object GameSettingsStaticLayout {
    const val IMAGE_WIDTH_PX = 625f
    const val IMAGE_HEIGHT_PX = 607f

    val CLOSE_X_HOTSPOT = NormalizedRect(0.8784f, 0.0033f, 0.9984f, 0.1203f)

    val SOUND_ROW_HOTSPOT = NormalizedRect(0.0512f, 0.1735f, 0.9488f, 0.2895f)
    val MUSIC_ROW_HOTSPOT = NormalizedRect(0.0512f, 0.3025f, 0.9488f, 0.4185f)
    val VIBRATION_ROW_HOTSPOT = NormalizedRect(0.0512f, 0.4335f, 0.9488f, 0.5495f)
    val SELECT_LEVEL_HOTSPOT = NormalizedRect(0.0512f, 0.5645f, 0.9488f, 0.6805f)
    val RESTART_LEVEL_HOTSPOT = NormalizedRect(0.0512f, 0.6955f, 0.9488f, 0.8115f)
    val BACK_HOME_HOTSPOT = NormalizedRect(0.0512f, 0.8265f, 0.9488f, 0.9425f)

    val SOUND_TOGGLE_TRACK = NormalizedRect(0.7648f, 0.1862f, 0.9136f, 0.2768f)
    val MUSIC_TOGGLE_TRACK = NormalizedRect(0.7648f, 0.3147f, 0.9136f, 0.4053f)
    val VIBRATION_TOGGLE_TRACK = NormalizedRect(0.7664f, 0.4465f, 0.9136f, 0.5371f)

    val ALL_HOTSPOTS: List<Pair<String, NormalizedRect>> = listOf(
        "settings_close_button" to CLOSE_X_HOTSPOT,
        "settings_sound_row" to SOUND_ROW_HOTSPOT,
        "settings_music_row" to MUSIC_ROW_HOTSPOT,
        "settings_vibration_row" to VIBRATION_ROW_HOTSPOT,
        "settings_levels_button" to SELECT_LEVEL_HOTSPOT,
        "settings_reset_button" to RESTART_LEVEL_HOTSPOT,
        "settings_home_button" to BACK_HOME_HOTSPOT
    )
}

@Composable
private fun SettingsGraphicToggleSwitch(
    checked: Boolean,
    contentDesc: String,
    testTag: String,
    modifier: Modifier = Modifier
) {
    val thumbProgress by animateFloatAsState(
        targetValue = if (checked) 1f else 0f,
        animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
        label = "settings_toggle_thumb"
    )

    BoxWithConstraints(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(
                if (checked) {
                    Brush.verticalGradient(listOf(Color(0xFFFFF24A), Color(0xFFFFCA08), Color(0xFFFFA500)))
                } else {
                    Brush.verticalGradient(listOf(Color(0xFF3E639B), Color(0xFF28467A), Color(0xFF1D3562)))
                }
            )
            .border(
                width = 1.6.dp,
                color = if (checked) Color(0xFFFFF9A8) else Color(0xFF7FA6DC),
                shape = RoundedCornerShape(50)
            )
            .semantics { contentDescription = contentDesc }
            .testTag(testTag)
    ) {
        val pad = maxHeight * 0.11f
        val knobDiameter = (maxHeight - pad * 2f).coerceAtLeast(10.dp)
        val travel = (maxWidth - knobDiameter - pad * 2f).coerceAtLeast(0.dp)
        Box(
            modifier = Modifier
                .offset(x = pad + travel * thumbProgress, y = pad)
                .size(knobDiameter)
                .clip(CircleShape)
                .background(
                    Brush.verticalGradient(
                        if (checked) {
                            listOf(Color(0xFF2A2E38), Color(0xFF0A0D12))
                        } else {
                            listOf(Color(0xFFD5E4F7), Color(0xFF8AA4C8))
                        }
                    )
                )
                .border(
                    width = 1.dp,
                    color = if (checked) Color(0x66FFFFFF) else Color(0x99FFFFFF),
                    shape = CircleShape
                )
        )
    }
}

/**
 * Exact attached Game Settings popup (`popup_game_settings.png`) with:
 * - Engine & Horn Sounds live animated toggle (persisted)
 * - Music live animated toggle controlling looping background music (persisted)
 * - Vibration live animated toggle controlling Android haptics (persisted)
 * - Select Level -> opens Levels Map
 * - Restart Level -> opens confirmation dialog before restarting
 * - Back to Home -> returns to Homepage (or closes if already on Homepage)
 * - Close (X) -> closes Settings and resumes gameplay
 */
@Composable
fun SettingsMenuDialog(
    soundEnabled: Boolean,
    musicEnabled: Boolean,
    vibrationEnabled: Boolean,
    isInGame: Boolean,
    isPrivacyOptionsRequired: Boolean = false,
    onToggleSound: () -> Unit,
    onToggleMusic: () -> Unit,
    onToggleVibration: () -> Unit,
    onOpenLevels: () -> Unit,
    onResetLevel: () -> Unit,
    onReturnHome: () -> Unit,
    onOpenPrivacyOptions: () -> Unit = {},
    onDismiss: () -> Unit
) {
    var showRestartConfirmation by remember { mutableStateOf(false) }
    var activeLegalDocument by remember { mutableStateOf<LegalDocument?>(null) }

    val closeCd = stringResource(R.string.cd_close)
    val soundCd = stringResource(R.string.cd_sound_toggle)
    val musicCd = stringResource(R.string.cd_music_toggle)
    val vibrationCd = stringResource(R.string.cd_vibration_toggle)
    val levelsCd = stringResource(R.string.levels_title)
    val restartCd = stringResource(R.string.action_restart_level)
    val homeCd = stringResource(R.string.action_home)
    val privacyPolicyLabel = stringResource(R.string.settings_privacy_policy)
    val termsLabel = stringResource(R.string.settings_terms_of_service)
    val privacyOptionsLabel = stringResource(R.string.settings_privacy_options)
    val privacyPolicyCd = stringResource(R.string.cd_privacy_policy)
    val termsCd = stringResource(R.string.cd_terms_of_service)
    val privacyOptionsCd = stringResource(R.string.cd_privacy_options)

    val haptics = LocalGameHaptics.current
    val hostView = LocalView.current

    Dialog(
        onDismissRequest = {
            if (showRestartConfirmation) {
                showRestartConfirmation = false
            } else {
                onDismiss()
            }
        },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth(0.90f)
                .widthIn(max = 382.dp)
                .aspectRatio(
                    GameSettingsStaticLayout.IMAGE_WIDTH_PX / GameSettingsStaticLayout.IMAGE_HEIGHT_PX
                )
                .testTag("settings_dialog")
        ) {
            val cardW = maxWidth
            val cardH = maxHeight

            val closeInteraction = remember { MutableInteractionSource() }
            val soundInteraction = remember { MutableInteractionSource() }
            val musicInteraction = remember { MutableInteractionSource() }
            val vibrationInteraction = remember { MutableInteractionSource() }
            val levelsInteraction = remember { MutableInteractionSource() }
            val resetInteraction = remember { MutableInteractionSource() }
            val homeInteraction = remember { MutableInteractionSource() }

            // Exact untouched Game Settings popup design
            Image(
                painter = painterResource(id = R.drawable.popup_game_settings),
                contentDescription = stringResource(R.string.settings_title),
                contentScale = ContentScale.FillBounds,
                modifier = Modifier.fillMaxSize()
            )

            // Animated Switch 1: Engine & Horn Sounds
            val soundToggle = GameSettingsStaticLayout.SOUND_TOGGLE_TRACK
            SettingsGraphicToggleSwitch(
                checked = soundEnabled,
                contentDesc = soundCd,
                testTag = "settings_sound_switch",
                modifier = Modifier
                    .offset(x = cardW * soundToggle.left, y = cardH * soundToggle.top)
                    .width(cardW * soundToggle.width)
                    .height(cardH * soundToggle.height)
            )

            // Animated Switch 2: Music
            val musicToggle = GameSettingsStaticLayout.MUSIC_TOGGLE_TRACK
            SettingsGraphicToggleSwitch(
                checked = musicEnabled,
                contentDesc = musicCd,
                testTag = "settings_music_switch",
                modifier = Modifier
                    .offset(x = cardW * musicToggle.left, y = cardH * musicToggle.top)
                    .width(cardW * musicToggle.width)
                    .height(cardH * musicToggle.height)
            )

            // Animated Switch 3: Vibration
            val vibrationToggle = GameSettingsStaticLayout.VIBRATION_TOGGLE_TRACK
            SettingsGraphicToggleSwitch(
                checked = vibrationEnabled,
                contentDesc = vibrationCd,
                testTag = "settings_vibration_switch",
                modifier = Modifier
                    .offset(x = cardW * vibrationToggle.left, y = cardH * vibrationToggle.top)
                    .width(cardW * vibrationToggle.width)
                    .height(cardH * vibrationToggle.height)
            )

            // Transparent Hit Area: Close X (Top-Right)
            val closeRect = GameSettingsStaticLayout.CLOSE_X_HOTSPOT
            Box(
                modifier = Modifier
                    .offset(x = cardW * closeRect.left, y = cardH * closeRect.top)
                    .width((cardW * closeRect.width).coerceAtLeast(48.dp))
                    .height((cardH * closeRect.height).coerceAtLeast(48.dp))
                    .clip(CircleShape)
                    .background(Color.Transparent)
                    .semantics { contentDescription = closeCd }
                    .clickable(
                        enabled = !showRestartConfirmation,
                        interactionSource = closeInteraction,
                        indication = null,
                        role = Role.Button,
                        onClick = onDismiss
                    )
                    .testTag("settings_close_button")
            )

            // Transparent Hit Area: Row 1 — Engine & Horn Sounds
            val soundRect = GameSettingsStaticLayout.SOUND_ROW_HOTSPOT
            Box(
                modifier = Modifier
                    .offset(x = cardW * soundRect.left, y = cardH * soundRect.top)
                    .width(cardW * soundRect.width)
                    .height((cardH * soundRect.height).coerceAtLeast(44.dp))
                    .clip(RoundedCornerShape(50))
                    .background(Color.Transparent)
                    .semantics { contentDescription = soundCd }
                    .clickable(
                        enabled = !showRestartConfirmation,
                        interactionSource = soundInteraction,
                        indication = null,
                        role = Role.Switch,
                        onClick = onToggleSound
                    )
                    .testTag("settings_sound_row")
            )

            // Transparent Hit Area: Row 2 — Music
            val musicRect = GameSettingsStaticLayout.MUSIC_ROW_HOTSPOT
            Box(
                modifier = Modifier
                    .offset(x = cardW * musicRect.left, y = cardH * musicRect.top)
                    .width(cardW * musicRect.width)
                    .height((cardH * musicRect.height).coerceAtLeast(44.dp))
                    .clip(RoundedCornerShape(50))
                    .background(Color.Transparent)
                    .semantics { contentDescription = musicCd }
                    .clickable(
                        enabled = !showRestartConfirmation,
                        interactionSource = musicInteraction,
                        indication = null,
                        role = Role.Switch,
                        onClick = onToggleMusic
                    )
                    .testTag("settings_music_row")
            )

            // Transparent Hit Area: Row 3 — Vibration
            val vibrationRect = GameSettingsStaticLayout.VIBRATION_ROW_HOTSPOT
            Box(
                modifier = Modifier
                    .offset(x = cardW * vibrationRect.left, y = cardH * vibrationRect.top)
                    .width(cardW * vibrationRect.width)
                    .height((cardH * vibrationRect.height).coerceAtLeast(44.dp))
                    .clip(RoundedCornerShape(50))
                    .background(Color.Transparent)
                    .semantics { contentDescription = vibrationCd }
                    .clickable(
                        enabled = !showRestartConfirmation,
                        interactionSource = vibrationInteraction,
                        indication = null,
                        role = Role.Switch,
                        onClick = onToggleVibration
                    )
                    .testTag("settings_vibration_row")
            )

            if (isInGame) {
                // Gameplay Settings (UNMODIFIED): Keep exact Select Level, Restart Level, and Back to Home tiles
                val levelsRect = GameSettingsStaticLayout.SELECT_LEVEL_HOTSPOT
                Box(
                    modifier = Modifier
                        .offset(x = cardW * levelsRect.left, y = cardH * levelsRect.top)
                        .width(cardW * levelsRect.width)
                        .height((cardH * levelsRect.height).coerceAtLeast(44.dp))
                        .clip(RoundedCornerShape(50))
                        .background(Color.Transparent)
                        .semantics { contentDescription = levelsCd }
                        .clickable(
                            enabled = !showRestartConfirmation,
                            interactionSource = levelsInteraction,
                            indication = null,
                            role = Role.Button,
                            onClick = onOpenLevels
                        )
                        .testTag("settings_levels_button")
                )

                val restartRect = GameSettingsStaticLayout.RESTART_LEVEL_HOTSPOT
                Box(
                    modifier = Modifier
                        .offset(x = cardW * restartRect.left, y = cardH * restartRect.top)
                        .width(cardW * restartRect.width)
                        .height((cardH * restartRect.height).coerceAtLeast(44.dp))
                        .clip(RoundedCornerShape(50))
                        .background(Color.Transparent)
                        .semantics { contentDescription = restartCd }
                        .clickable(
                            enabled = !showRestartConfirmation,
                            interactionSource = resetInteraction,
                            indication = null,
                            role = Role.Button,
                            onClick = {
                                haptics?.performLightTap(hostView)
                                showRestartConfirmation = true
                            }
                        )
                        .testTag("settings_reset_button")
                )

                val homeRect = GameSettingsStaticLayout.BACK_HOME_HOTSPOT
                Box(
                    modifier = Modifier
                        .offset(x = cardW * homeRect.left, y = cardH * homeRect.top)
                        .width(cardW * homeRect.width)
                        .height((cardH * homeRect.height).coerceAtLeast(44.dp))
                        .clip(RoundedCornerShape(50))
                        .background(Color.Transparent)
                        .semantics { contentDescription = homeCd }
                        .clickable(
                            enabled = !showRestartConfirmation,
                            interactionSource = homeInteraction,
                            indication = null,
                            role = Role.Button,
                            onClick = onReturnHome
                        )
                        .testTag("settings_home_button")
                )
            } else {
                // Homepage Settings: seamlessly cover baked lower rows (Select Level / Restart / Back to Home)
                // and render Privacy Policy, Terms of Service, and conditional Privacy Options at the
                // EXACT same normalized row coordinates, width, height, and vertical spacing as Rows 1–3.
                Box(
                    modifier = Modifier
                        .offset(x = cardW * 0.036f, y = cardH * 0.556f)
                        .width(cardW * 0.928f)
                        .height(cardH * 0.402f)
                        .clip(RoundedCornerShape(bottomStart = 20.dp, bottomEnd = 20.dp))
                        .background(
                            Brush.verticalGradient(
                                listOf(Color(0xFF006AF8), Color(0xFF005AE8), Color(0xFF004DD8))
                            )
                        )
                )

                val row4 = GameSettingsStaticLayout.SELECT_LEVEL_HOTSPOT
                HomepageSettingsActionRow(
                    label = privacyPolicyLabel,
                    icon = Icons.Filled.PrivacyTip,
                    contentDesc = privacyPolicyCd,
                    testTag = "settings_privacy_policy_button",
                    cardW = cardW,
                    pillHeight = cardH * row4.height,
                    modifier = Modifier
                        .offset(x = cardW * row4.left, y = cardH * row4.top)
                        .width(cardW * row4.width),
                    onClick = {
                        haptics?.performLightTap(hostView)
                        activeLegalDocument = LegalDocument.PRIVACY_POLICY
                    }
                )

                val row5 = GameSettingsStaticLayout.RESTART_LEVEL_HOTSPOT
                HomepageSettingsActionRow(
                    label = termsLabel,
                    icon = Icons.Filled.Description,
                    contentDesc = termsCd,
                    testTag = "settings_terms_of_service_button",
                    cardW = cardW,
                    pillHeight = cardH * row5.height,
                    modifier = Modifier
                        .offset(x = cardW * row5.left, y = cardH * row5.top)
                        .width(cardW * row5.width),
                    onClick = {
                        haptics?.performLightTap(hostView)
                        activeLegalDocument = LegalDocument.TERMS_OF_SERVICE
                    }
                )

                if (isPrivacyOptionsRequired) {
                    val row6 = GameSettingsStaticLayout.BACK_HOME_HOTSPOT
                    HomepageSettingsActionRow(
                        label = privacyOptionsLabel,
                        icon = Icons.Filled.Tune,
                        contentDesc = privacyOptionsCd,
                        testTag = "settings_privacy_options_button",
                        cardW = cardW,
                        pillHeight = cardH * row6.height,
                        modifier = Modifier
                            .offset(x = cardW * row6.left, y = cardH * row6.top)
                            .width(cardW * row6.width),
                        onClick = {
                            haptics?.performLightTap(hostView)
                            onOpenPrivacyOptions()
                        }
                    )
                }
            }

            // Restart Level Confirmation Overlay (Gameplay Settings only)
            if (isInGame && showRestartConfirmation) {
                val cancelInteraction = remember { MutableInteractionSource() }
                val confirmInteraction = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(28.dp))
                        .background(Color(0xCC041438))
                        .padding(horizontal = 18.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = ModalBg,
                        border = BorderStroke(2.5.dp, GoldStar),
                        shadowElevation = 12.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_restart_confirm_dialog")
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.settings_restart_confirm_title),
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Black),
                                color = GoldStar,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = stringResource(R.string.settings_restart_confirm_message),
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = Color.White,
                                textAlign = TextAlign.Center
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                FilledTonalButton(
                                    onClick = {
                                        haptics?.performLightTap(hostView)
                                        showRestartConfirmation = false
                                    },
                                    interactionSource = cancelInteraction,
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.filledTonalButtonColors(
                                        containerColor = Color(0xFF244985),
                                        contentColor = Color.White
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .globalButtonPressAnimation(cancelInteraction)
                                        .testTag("settings_restart_cancel_button")
                                ) {
                                    Text(
                                        text = stringResource(R.string.action_cancel),
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Button(
                                    onClick = {
                                        showRestartConfirmation = false
                                        onResetLevel()
                                    },
                                    interactionSource = confirmInteraction,
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = Color(0xFF1594F6),
                                        contentColor = Color.White
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .globalButtonPressAnimation(confirmInteraction)
                                        .testTag("settings_restart_confirm_button")
                                ) {
                                    Text(
                                        text = stringResource(R.string.action_restart_level),
                                        fontWeight = FontWeight.ExtraBold,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    activeLegalDocument?.let { doc ->
        LegalDocumentDialog(
            document = doc,
            onDismiss = { activeLegalDocument = null }
        )
    }
}

@Composable
private fun HomepageSettingsActionRow(
    label: String,
    icon: ImageVector,
    contentDesc: String,
    testTag: String,
    cardW: androidx.compose.ui.unit.Dp,
    pillHeight: androidx.compose.ui.unit.Dp,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val circleSize = (pillHeight * 0.90f).coerceIn(32.dp, 44.dp)
    val chevronPillW = (cardW * 0.150f).coerceIn(48.dp, 62.dp)
    val chevronPillH = (pillHeight * 0.78f).coerceIn(28.dp, 38.dp)
    val titleFontSizeSp = (cardW.value * 0.0465f).coerceIn(14.5f, 18.0f).sp
    // Match exact left start of "Engine & Horn Sounds", "Music", and "Vibration" labels
    val textStartPadding = (cardW * 0.056f).coerceIn(14.dp, 22.dp)

    Box(
        modifier = modifier
            .height(pillHeight)
            .globalButtonPressAnimation(interactionSource)
            .semantics { contentDescription = contentDesc }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        // 1. Dark recessed bottom drop-shadow matching the 3D bevel under Rows 1–3
        Box(
            modifier = Modifier
                .fillMaxSize()
                .offset(y = 2.4.dp)
                .clip(RoundedCornerShape(50))
                .background(Color(0xB8002175))
        )

        // 2. Main glossy cartoon royal-blue pill container
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(50))
                .background(
                    Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.0f to Color(0xFF1EA8FF),
                            0.46f to Color(0xFF0A74F6),
                            0.54f to Color(0xFF0561E8),
                            1.0f to Color(0xFF024BD0)
                        )
                    )
                )
                .border(
                    width = 1.8.dp,
                    brush = Brush.verticalGradient(
                        listOf(Color(0xFF8BF0FF), Color(0xFF39B5FF), Color(0xFF1477F2))
                    ),
                    shape = RoundedCornerShape(50)
                )
        ) {
            // Subtle glossy top specular sheen matching the top 3 rows
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(pillHeight * 0.44f)
                    .padding(horizontal = 8.dp, vertical = 2.dp)
                    .clip(RoundedCornerShape(50))
                    .background(
                        Brush.verticalGradient(
                            listOf(Color(0x48FFFFFF), Color(0x00FFFFFF))
                        )
                    )
            )

            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = 4.dp, end = 9.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Left glossy circular icon container matching Speaker / Music / Phone circles
                Box(
                    modifier = Modifier
                        .size(circleSize)
                        .shadow(elevation = 3.dp, shape = CircleShape, clip = false)
                        .clip(CircleShape)
                        .background(
                            Brush.verticalGradient(
                                listOf(Color(0xFF2DC4FF), Color(0xFF0C7EF8), Color(0xFF0352DC))
                            )
                        )
                        .border(
                            width = 2.4.dp,
                            brush = Brush.verticalGradient(
                                listOf(Color(0xFFA8F7FF), Color(0xFF42CAFF), Color(0xFF198DFF))
                            ),
                            shape = CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    // Inner glossy top highlight inside the circle
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 2.dp)
                            .width(circleSize * 0.62f)
                            .height(circleSize * 0.28f)
                            .clip(CircleShape)
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color(0x55FFFFFF), Color(0x00FFFFFF))
                                )
                            )
                    )
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size((circleSize * 0.56f).coerceIn(18.dp, 25.dp))
                    )
                }

                // Bold white rounded sans-serif label with crisp dark-blue drop shadow matching Rows 1–3
                Text(
                    text = label,
                    style = androidx.compose.ui.text.TextStyle(
                        fontFamily = FontFamily.SansSerif,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = titleFontSizeSp,
                        color = Color.White,
                        letterSpacing = (-0.2).sp,
                        shadow = Shadow(
                            color = Color(0xE0001F6B),
                            offset = Offset(0f, 2.5f),
                            blurRadius = 2.5f
                        )
                    ),
                    maxLines = 1,
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = textStartPadding, end = 6.dp)
                )

                // Right glossy chevron pill container matching popup_game_settings.png arrow buttons
                Box(
                    modifier = Modifier
                        .width(chevronPillW)
                        .height(chevronPillH)
                        .shadow(elevation = 3.dp, shape = RoundedCornerShape(50), clip = false)
                        .clip(RoundedCornerShape(50))
                        .background(
                            Brush.verticalGradient(
                                listOf(Color(0xFF28B8FF), Color(0xFF086CF2), Color(0xFF024BD4))
                            )
                        )
                        .border(
                            width = 2.2.dp,
                            brush = Brush.verticalGradient(
                                listOf(Color(0xFF9CF3FF), Color(0xFF39BFFF), Color(0xFF1482F5))
                            ),
                            shape = RoundedCornerShape(50)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 2.dp, start = 6.dp, end = 6.dp)
                            .fillMaxWidth()
                            .height(chevronPillH * 0.36f)
                            .clip(RoundedCornerShape(50))
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color(0x52FFFFFF), Color(0x00FFFFFF))
                                )
                            )
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size((chevronPillH * 0.82f).coerceIn(22.dp, 30.dp))
                    )
                }
            }
        }
    }
}


// DailyBonusDialog moved to dedicated DailyBonusDialog.kt with redesigned 3D reward UI.

/**
 * "GET FREE COINS" rewarded-ad popup opened from the top header '+' coin button (Homepage & Gameplay)
 * and from Shop insufficient-coins prompts.
 * - Grants 50 free coins strictly upon verified full ad completion (RewardedAdOutcome.RewardEarned).
 * - Skipping or dismissing early grants 0 coins.
 * - Features golden coin graphic, +50 badge, coin collection bounce animation, and Close button.
 */
@Composable
fun CoinRewardsDialog(
    coins: Int,
    freeCoinsEarnedTick: Int,
    isDailyBonusAvailable: Boolean,
    isLoadingRewardedAd: Boolean = false,
    onWatchRewardedAd: (adToken: String, onOutcome: (RewardedAdOutcome) -> Unit) -> Unit,
    onOpenDailyBonus: () -> Unit,
    onDismiss: () -> Unit
) {
    var adAttemptIndex by remember { mutableIntStateOf(0) }
    var adFeedbackMessage by remember { mutableStateOf<String?>(null) }
    var showCollectedBadge by remember { mutableStateOf(false) }
    var initialTick by remember { mutableIntStateOf(freeCoinsEarnedTick) }
    val coinScale = remember { Animatable(1f) }
    val haptics = LocalGameHaptics.current
    val hostView = LocalView.current
    val closeInteraction = remember { MutableInteractionSource() }
    val watchAdInteraction = remember { MutableInteractionSource() }
    val dailyBonusInteraction = remember { MutableInteractionSource() }
    val dismissInteraction = remember { MutableInteractionSource() }

    LaunchedEffect(freeCoinsEarnedTick) {
        if (freeCoinsEarnedTick > initialTick) {
            initialTick = freeCoinsEarnedTick
            showCollectedBadge = true
            coinScale.snapTo(1.28f)
            coinScale.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMedium
                )
            )
            delay(1700L)
            showCollectedBadge = false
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
        }
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = ModalBg,
            border = BorderStroke(3.dp, GoldStar),
            shadowElevation = 14.dp,
            modifier = Modifier.testTag("coin_rewards_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Spacer(modifier = Modifier.size(48.dp))
                    Text(
                        text = stringResource(R.string.free_coins_title),
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontWeight = FontWeight.Black,
                            letterSpacing = 0.5.sp,
                            shadow = Shadow(Color(0xAA020D28), Offset(0f, 2f), 4f)
                        ),
                        color = GoldStar,
                        textAlign = TextAlign.Center
                    )
                    IconButton(
                        onClick = {
                            if (!isLoadingRewardedAd) {
                                onDismiss()
                            }
                        },
                        enabled = !isLoadingRewardedAd,
                        interactionSource = closeInteraction,
                        modifier = Modifier
                            .size(48.dp)
                            .globalButtonPressAnimation(closeInteraction)
                            .testTag("coin_rewards_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = stringResource(R.string.cd_close),
                            tint = Color.White
                        )
                    }
                }

                // Golden 3D Coin Illustration + "+50" Badge
                Box(
                    modifier = Modifier
                        .size(96.dp)
                        .scale(coinScale.value),
                    contentAlignment = Alignment.Center
                ) {
                    UnifiedGameCoinIcon(
                        modifier = Modifier.size(82.dp),
                        showShadow = true
                    )

                    // Prominent "+50" Emerald Reward Badge
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .shadow(5.dp, RoundedCornerShape(14.dp))
                            .clip(RoundedCornerShape(14.dp))
                            .background(Brush.verticalGradient(listOf(Color(0xFF5FFA65), Color(0xFF16A34A))))
                            .border(2.dp, Color.White, RoundedCornerShape(14.dp))
                            .padding(horizontal = 10.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = "+${ShopPolicy.FREE_COINS_AD_REWARD}",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Black),
                            color = Color.White
                        )
                    }
                }

                if (showCollectedBadge) {
                    Surface(
                        color = EmeraldGreen,
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.5.dp, Color(0xFFDCFCE7))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CheckCircle,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "+${ShopPolicy.FREE_COINS_AD_REWARD} Coins Collected!",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
                                color = Color.White
                            )
                        }
                    }
                }

                Text(
                    text = stringResource(R.string.free_coins_message),
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = Color.White,
                    textAlign = TextAlign.Center
                )

                // Current Balance Pill
                Surface(
                    color = ModalCardBg,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.5.dp, ModalRim.copy(alpha = 0.55f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Your Balance",
                            style = MaterialTheme.typography.labelLarge,
                            color = Color(0xFFB5E3FF)
                        )
                        val formattedCoins = remember(coins) {
                            NumberFormat.getNumberInstance(Locale.US).format(coins)
                        }
                        Text(
                            text = "$formattedCoins Coins",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Black),
                            color = GoldStar
                        )
                    }
                }

                adFeedbackMessage?.let { feedback ->
                    Surface(
                        color = Color(0xCC7A1C1C),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.5.dp, GoldStar),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = feedback,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = Color.White,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }

                if (isLoadingRewardedAd) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color(0xAA071A42))
                            .border(1.5.dp, GoldStar.copy(alpha = 0.75f), RoundedCornerShape(16.dp))
                            .padding(horizontal = 16.dp, vertical = 14.dp)
                            .testTag("coin_rewards_ad_loading"),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(
                            color = GoldStar,
                            strokeWidth = 3.dp,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = stringResource(R.string.ad_loading_label),
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                            color = GoldStar
                        )
                    }
                } else {
                    Button(
                        onClick = {
                            haptics?.performActionClick(hostView)
                            adFeedbackMessage = null
                            adAttemptIndex += 1
                            val token = "free100_${System.nanoTime()}_$adAttemptIndex"
                            onWatchRewardedAd(token) { outcome ->
                                when (outcome) {
                                    is RewardedAdOutcome.FailedToLoad -> adFeedbackMessage = outcome.reason
                                    is RewardedAdOutcome.DismissedEarly ->
                                        adFeedbackMessage = "Ad closed early — finish the video to earn +${ShopPolicy.FREE_COINS_AD_REWARD} coins."
                                    is RewardedAdOutcome.RewardEarned -> adFeedbackMessage = null
                                }
                            }
                        },
                        interactionSource = watchAdInteraction,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .globalButtonPressAnimation(watchAdInteraction)
                            .testTag("coin_rewards_watch_ad_button"),
                        shape = RoundedCornerShape(18.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = EmeraldGreen,
                            contentColor = Color.White
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "${stringResource(R.string.action_watch_ad)} (+${ShopPolicy.FREE_COINS_AD_REWARD} Coins)",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontSize = 16.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        )
                    }

                    if (isDailyBonusAvailable) {
                        FilledTonalButton(
                            onClick = onOpenDailyBonus,
                            interactionSource = dailyBonusInteraction,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .globalButtonPressAnimation(dailyBonusInteraction)
                                .testTag("coin_rewards_daily_button"),
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = Color(0xFFF59E0B),
                                contentColor = Color(0xFF1A1200)
                            )
                        ) {
                            Icon(imageVector = Icons.Filled.CardGiftcard, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(text = "Collect Daily Bonus", fontWeight = FontWeight.ExtraBold)
                        }
                    }

                    TextButton(
                        onClick = onDismiss,
                        interactionSource = dismissInteraction,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .globalButtonPressAnimation(dismissInteraction)
                            .testTag("coin_rewards_dismiss_button")
                    ) {
                        Text(
                            text = stringResource(R.string.action_close),
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = Color(0xFFB5E3FF)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Pixel-measured normalized interactive hit areas on `popup_out_of_space.png` (796 x 1086),
 * extracted verbatim from the user's attached Out of Space popup image.
 */
object OutOfSpaceStaticLayout {
    const val IMAGE_WIDTH_PX = 796f
    const val IMAGE_HEIGHT_PX = 1086f

    val CLOSE_X_HOTSPOT = NormalizedRect(0.854f, 0.142f, 0.996f, 0.246f)
    val UNLOCK_SLOT_HOTSPOT = NormalizedRect(0.069f, 0.486f, 0.931f, 0.624f)
    val RESTART_LEVEL_HOTSPOT = NormalizedRect(0.078f, 0.639f, 0.920f, 0.768f)
    val WATCH_AD_UNLOCK_HOTSPOT = NormalizedRect(0.058f, 0.785f, 0.942f, 0.936f)

    val ALL_HOTSPOTS: List<Pair<String, NormalizedRect>> = listOf(
        "out_of_space_close_button" to CLOSE_X_HOTSPOT,
        "out_of_space_unlock_button" to UNLOCK_SLOT_HOTSPOT,
        "out_of_space_restart_button" to RESTART_LEVEL_HOTSPOT,
        "out_of_space_watch_ad_button" to WATCH_AD_UNLOCK_HOTSPOT
    )
}

/**
 * Exact static-asset Out of Space popup rendering `R.drawable.popup_out_of_space` (796 x 1086)
 * verbatim with original proportions, sharpness, colours, and dimmed gameplay background.
 * Interactive transparent hotspots align directly over every button in the static artwork:
 * - Close (X): dismisses popup
 * - Unlock Extra Slot: opens Extra Slot popup
 * - Restart Level: restarts the current level cleanly
 * - Watch Ad to Unlock Extra Slot: plays rewarded ad countdown & unlocks extra slot ONLY upon completion
 */
@Composable
fun OutOfSpaceDialog(
    canUnlockExtraSlot: Boolean,
    isLoadingRewardedAd: Boolean = false,
    onUnlockExtraSlot: () -> Unit,
    onRestartLevel: () -> Unit,
    onWatchAdUnlock: (onOutcome: (RewardedAdOutcome) -> Unit) -> Unit,
    onDismiss: () -> Unit
) {
    var maxSlotsNotice by remember { mutableStateOf(false) }
    var adFeedbackMessage by remember { mutableStateOf<String?>(null) }

    val closeCd = stringResource(R.string.cd_close)
    val unlockCd = stringResource(R.string.action_unlock_extra_slot)
    val restartCd = stringResource(R.string.action_restart_level)
    val watchAdCd = "Watch Ad to Unlock Extra Slot"
    val haptics = LocalGameHaptics.current
    val hostView = LocalView.current

    val scrimInteraction = remember { MutableInteractionSource() }
    val closeInteraction = remember { MutableInteractionSource() }
    val unlockInteraction = remember { MutableInteractionSource() }
    val restartInteraction = remember { MutableInteractionSource() }
    val watchAdInteraction = remember { MutableInteractionSource() }

    LaunchedEffect(maxSlotsNotice) {
        if (maxSlotsNotice) {
            delay(2400L)
            maxSlotsNotice = false
        }
    }

    LaunchedEffect(adFeedbackMessage) {
        if (adFeedbackMessage != null) {
            delay(2800L)
            adFeedbackMessage = null
        }
    }

    val handleDismiss = {
        if (!isLoadingRewardedAd) {
            onDismiss()
        }
    }

    Dialog(
        onDismissRequest = handleDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0x55040C1E))
                .clickable(
                    interactionSource = scrimInteraction,
                    indication = null,
                    onClick = handleDismiss
                )
                .padding(horizontal = 16.dp, vertical = 20.dp),
            contentAlignment = Alignment.Center
        ) {
            val aspect = OutOfSpaceStaticLayout.IMAGE_WIDTH_PX / OutOfSpaceStaticLayout.IMAGE_HEIGHT_PX
            val availableHeightForCard = (maxHeight - 48.dp).coerceAtLeast(220.dp)
            val cardW = minOf(maxWidth, 396.dp, availableHeightForCard * aspect)
            val cardH = cardW / aspect

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .width(cardW)
                        .height(cardH)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {}
                        )
                        .testTag("out_of_space_dialog")
                ) {
                    // Exact untouched static Out of Space popup artwork
                    Image(
                        painter = painterResource(id = R.drawable.popup_out_of_space),
                        contentDescription = stringResource(R.string.out_of_space_title),
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize()
                    )

                    // Transparent Hit Area: Top-Right Red 'X' Close Button
                    val closeRect = OutOfSpaceStaticLayout.CLOSE_X_HOTSPOT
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
                            .testTag("out_of_space_close_button")
                    )

                    // Transparent Hit Area: Green 'Unlock Extra Slot' Button
                    val unlockRect = OutOfSpaceStaticLayout.UNLOCK_SLOT_HOTSPOT
                    Box(
                        modifier = Modifier
                            .offset(x = cardW * unlockRect.left, y = cardH * unlockRect.top)
                            .width(cardW * unlockRect.width)
                            .height((cardH * unlockRect.height).coerceAtLeast(48.dp))
                            .clip(RoundedCornerShape(50))
                            .background(Color.Transparent)
                            .semantics { contentDescription = unlockCd }
                            .clickable(
                                enabled = !isLoadingRewardedAd,
                                interactionSource = unlockInteraction,
                                indication = null,
                                role = Role.Button,
                                onClick = {
                                    if (canUnlockExtraSlot) {
                                        onUnlockExtraSlot()
                                    } else {
                                        haptics?.performLightTap(hostView)
                                        maxSlotsNotice = true
                                    }
                                }
                            )
                            .testTag("out_of_space_unlock_button")
                    )

                    // Transparent Hit Area: Blue 'Restart Level' Button
                    val restartRect = OutOfSpaceStaticLayout.RESTART_LEVEL_HOTSPOT
                    Box(
                        modifier = Modifier
                            .offset(x = cardW * restartRect.left, y = cardH * restartRect.top)
                            .width(cardW * restartRect.width)
                            .height((cardH * restartRect.height).coerceAtLeast(48.dp))
                            .clip(RoundedCornerShape(50))
                            .background(Color.Transparent)
                            .semantics { contentDescription = restartCd }
                            .clickable(
                                enabled = !isLoadingRewardedAd,
                                interactionSource = restartInteraction,
                                indication = null,
                                role = Role.Button,
                                onClick = onRestartLevel
                            )
                            .testTag("out_of_space_restart_button")
                    )

                    // Transparent Hit Area: Purple 'Watch Ad to Unlock Extra Slot' Button
                    val watchAdRect = OutOfSpaceStaticLayout.WATCH_AD_UNLOCK_HOTSPOT
                    Box(
                        modifier = Modifier
                            .offset(x = cardW * watchAdRect.left, y = cardH * watchAdRect.top)
                            .width(cardW * watchAdRect.width)
                            .height((cardH * watchAdRect.height).coerceAtLeast(48.dp))
                            .clip(RoundedCornerShape(50))
                            .background(Color.Transparent)
                            .semantics { contentDescription = watchAdCd }
                            .clickable(
                                enabled = !isLoadingRewardedAd,
                                interactionSource = watchAdInteraction,
                                indication = null,
                                role = Role.Button,
                                onClick = {
                                    if (canUnlockExtraSlot) {
                                        haptics?.performActionClick(hostView)
                                        adFeedbackMessage = null
                                        onWatchAdUnlock { outcome ->
                                            when (outcome) {
                                                is RewardedAdOutcome.FailedToLoad -> adFeedbackMessage = outcome.reason
                                                is RewardedAdOutcome.DismissedEarly ->
                                                    adFeedbackMessage = "Ad closed early — watch the full video to unlock an extra slot."
                                                is RewardedAdOutcome.RewardEarned -> adFeedbackMessage = null
                                            }
                                        }
                                    } else {
                                        haptics?.performLightTap(hostView)
                                        maxSlotsNotice = true
                                    }
                                }
                            )
                            .testTag("out_of_space_watch_ad_button")
                    )

                    // Compact loading indicator shown ONLY while fetching an AdMob rewarded ad on-demand
                    if (isLoadingRewardedAd) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .clip(RoundedCornerShape(20.dp))
                                .background(Color(0xF00A2152))
                                .border(2.dp, GoldStar, RoundedCornerShape(20.dp))
                                .padding(horizontal = 20.dp, vertical = 14.dp)
                                .testTag("out_of_space_ad_loading"),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                CircularProgressIndicator(
                                    color = GoldStar,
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
                    maxSlotsNotice -> "All extra slots are already unlocked — tap Restart Level!"
                    else -> null
                }
                if (noticeText != null) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = Color(0xEB102E66),
                        border = BorderStroke(2.dp, GoldStar)
                    ) {
                        Text(
                            text = noticeText,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
                            color = GoldStar,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Extra Slot unlock popup matching the exact user-provided popup artwork (popup_extra_slot.png, 946 x 1181)
 * with pixel-aligned working controls:
 * - Top-right red 'X' button: dismisses popup
 * - Bottom-left gold '100' coin button: deducts 100 coins & unlocks the slot for THIS LEVEL SESSION ONLY
 * - Bottom-right green 'Free' video button: launches a skippable rewarded-ad countdown; ONLY confirmed full completion
 *   triggers RewardedAdOutcome.RewardEarned (skipping early fires DismissedEarly and keeps the slot locked).
 */
@Composable
fun ExtraSlotUnlockDialog(
    coins: Int,
    coinCost: Int,
    isLoadingRewardedAd: Boolean = false,
    onUnlockWithCoins: () -> Unit,
    onWatchRewardedAd: (onOutcome: (RewardedAdOutcome) -> Unit) -> Unit,
    onDismiss: () -> Unit
) {
    var coinTapLocked by remember { mutableStateOf(false) }
    var insufficientCoinsHint by remember { mutableStateOf(false) }
    var adFeedbackMessage by remember { mutableStateOf<String?>(null) }

    val formattedCost = remember(coinCost) {
        NumberFormat.getNumberInstance(Locale.US).format(coinCost)
    }
    val formattedCoins = remember(coins) {
        NumberFormat.getNumberInstance(Locale.US).format(coins)
    }
    val closeCd = stringResource(R.string.cd_close)
    val coinsCd = stringResource(R.string.cd_unlock_slot_coins, formattedCost)
    val freeCd = stringResource(R.string.cd_unlock_slot_free)

    LaunchedEffect(insufficientCoinsHint) {
        if (insufficientCoinsHint) {
            delay(2200L)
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
        Column(
            modifier = Modifier
                .fillMaxWidth(0.90f)
                .widthIn(max = 380.dp)
                .testTag("extra_slot_dialog"),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(946f / 1181f)
            ) {
                val cardW = maxWidth
                val cardH = maxHeight
                val haptics = LocalGameHaptics.current
                val hostView = LocalView.current

                val closeRect = NormalizedRect(0.855f, 0.042f, 1.000f, 0.154f)
                val coinsRect = NormalizedRect(0.058f, 0.806f, 0.478f, 0.941f)
                val freeRect = NormalizedRect(0.504f, 0.805f, 0.930f, 0.943f)

                val closeInteraction = remember { MutableInteractionSource() }
                val coinsInteraction = remember { MutableInteractionSource() }
                val freeInteraction = remember { MutableInteractionSource() }

                // Crisp alpha-cutout Extra Slot popup artwork
                Image(
                    painter = painterResource(id = R.drawable.popup_extra_slot),
                    contentDescription = stringResource(R.string.cd_extra_slot_popup),
                    contentScale = ContentScale.FillBounds,
                    modifier = Modifier.fillMaxSize()
                )

                // Top-right Red 'X' Close Button (measured norm: 0.8848, 0.0576, 0.1142, 0.0864)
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
                        .testTag("extra_slot_close_button")
                )

                // Seamless golden price patch updating baked "100" digits to live formatted coinCost ("1,000")
                // using the exact unified FeaturePriceTextStyle matching Shop Undo/Watch Ad prices
                Box(
                    modifier = Modifier
                        .offset(x = cardW * 0.234f, y = cardH * 0.818f)
                        .width(cardW * 0.232f)
                        .height(cardH * 0.098f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            Brush.verticalGradient(
                                listOf(Color(0xFFFFD83B), Color(0xFFFFB703), Color(0xFFF69900))
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = formattedCost,
                        style = featurePriceTextStyle(
                            fontSize = if (formattedCost.length >= 4) 21.sp else 25.sp,
                            letterSpacing = (-0.5).sp
                        ),
                        color = FeaturePriceTextColor,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Clip,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.testTag("extra_slot_price_label")
                    )
                }

                // Bottom-left Gold Coin Unlock Button (live coinCost)
                Box(
                    modifier = Modifier
                        .offset(x = cardW * coinsRect.left, y = cardH * coinsRect.top)
                        .width((cardW * coinsRect.width).coerceAtLeast(48.dp))
                        .height((cardH * coinsRect.height).coerceAtLeast(48.dp))
                        .clip(RoundedCornerShape(24.dp))
                        .background(Color.Transparent)
                        .semantics { contentDescription = coinsCd }
                        .clickable(
                            enabled = !isLoadingRewardedAd && !coinTapLocked,
                            interactionSource = coinsInteraction,
                            indication = null,
                            role = Role.Button,
                            onClick = {
                                if (coins >= coinCost) {
                                    coinTapLocked = true
                                    onUnlockWithCoins()
                                } else {
                                    insufficientCoinsHint = true
                                    onUnlockWithCoins()
                                }
                            }
                        )
                        .testTag("extra_slot_coins_button")
                )

                // Bottom-right Green 'Free' Video Unlock Button -> launches real Google AdMob Rewarded Ad
                Box(
                    modifier = Modifier
                        .offset(x = cardW * freeRect.left, y = cardH * freeRect.top)
                        .width((cardW * freeRect.width).coerceAtLeast(48.dp))
                        .height((cardH * freeRect.height).coerceAtLeast(48.dp))
                        .clip(RoundedCornerShape(24.dp))
                        .background(Color.Transparent)
                        .semantics { contentDescription = freeCd }
                        .clickable(
                            enabled = !isLoadingRewardedAd && !coinTapLocked,
                            interactionSource = freeInteraction,
                            indication = null,
                            role = Role.Button,
                            onClick = {
                                haptics?.performActionClick(hostView)
                                adFeedbackMessage = null
                                onWatchRewardedAd { outcome ->
                                    when (outcome) {
                                        is RewardedAdOutcome.FailedToLoad -> adFeedbackMessage = outcome.reason
                                        is RewardedAdOutcome.DismissedEarly ->
                                            adFeedbackMessage = "Ad closed early — watch the full video to unlock this slot."
                                        is RewardedAdOutcome.RewardEarned -> adFeedbackMessage = null
                                    }
                                }
                            }
                        )
                        .testTag("extra_slot_free_button")
                )

                // Compact loading indicator shown ONLY while fetching an AdMob rewarded ad on-demand
                if (isLoadingRewardedAd) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .clip(RoundedCornerShape(20.dp))
                            .background(Color(0xF00A2152))
                            .border(2.dp, GoldStar, RoundedCornerShape(20.dp))
                            .padding(horizontal = 20.dp, vertical = 14.dp)
                            .testTag("extra_slot_ad_loading"),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CircularProgressIndicator(
                                color = GoldStar,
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
                insufficientCoinsHint -> "Need $formattedCost coins (you have $formattedCoins) — tap Free!"
                else -> null
            }
            if (noticeText != null) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = Color(0xEB102E66),
                    border = BorderStroke(2.dp, GoldStar)
                ) {
                    Text(
                        text = noticeText,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
                        color = GoldStar,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                    )
                }
            }
        }
    }
}
