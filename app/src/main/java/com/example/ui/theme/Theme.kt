package com.example.ui.theme

import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DrawModifierNode

private val ColorContainerAmber = androidx.compose.ui.graphics.Color(0xFF3A2909)

/**
 * Global no-op indication that preserves all touch/click/focus/long-press interaction tracking
 * while keeping overlay visuals completely invisible (no ripple, dark tint, border, or focus layer).
 */
private object InvisibleOverlayIndication : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode {
        return object : Modifier.Node(), DrawModifierNode {
            override fun ContentDrawScope.draw() {
                drawContent()
            }
        }
    }

    override fun equals(other: Any?): Boolean = other === this
    override fun hashCode(): Int = 0
}

private val ParkGridDarkColorScheme = darkColorScheme(
    primary = AmberSignal,
    onPrimary = AmberOnPrimary,
    primaryContainer = ColorContainerAmber,
    onPrimaryContainer = AmberSignalSoft,
    secondary = SkyTelemetry,
    onSecondary = ObsidianBase,
    secondaryContainer = SkyContainer,
    onSecondaryContainer = SkyTelemetry,
    tertiary = EmeraldExit,
    onTertiary = ObsidianBase,
    tertiaryContainer = EmeraldContainer,
    onTertiaryContainer = EmeraldExit,
    error = CrimsonAlert,
    onError = ObsidianBase,
    errorContainer = CrimsonContainer,
    onErrorContainer = CrimsonAlert,
    background = ObsidianBase,
    onBackground = InkPrimary,
    surface = SlateSurface,
    onSurface = InkPrimary,
    surfaceVariant = SlateSurfaceElevated,
    onSurfaceVariant = InkSecondary,
    outline = SlateBorder
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MyApplicationTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = ParkGridDarkColorScheme,
        typography = Typography
    ) {
        CompositionLocalProvider(
            LocalIndication provides InvisibleOverlayIndication,
            LocalRippleConfiguration provides null,
            content = content
        )
    }
}
