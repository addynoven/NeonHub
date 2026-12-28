package eu.kanade.presentation.theme.colorscheme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

/** Neon magenta and lime on deep indigo. */
internal object MidnightMonsterColorScheme : BaseColorScheme() {

    override val darkScheme = darkColorScheme(
        primary = Color(0xFFFF6AF0),
        onPrimary = Color(0xFF3A0036),
        primaryContainer = Color(0xFF7A0A70),
        onPrimaryContainer = Color(0xFFFFD7F5),
        inversePrimary = Color(0xFFA3008F),
        secondary = Color(0xFFFF6AF0),
        onSecondary = Color(0xFF3A0036),
        secondaryContainer = Color(0xFF7A0A70),
        onSecondaryContainer = Color(0xFFFFD7F5),
        tertiary = Color(0xFFB6F500),
        onTertiary = Color(0xFF1C2B00),
        tertiaryContainer = Color(0xFF33480A),
        onTertiaryContainer = Color(0xFFD6FF7A),
        background = Color(0xFF0E0720),
        onBackground = Color(0xFFEDE3FA),
        surface = Color(0xFF0E0720),
        onSurface = Color(0xFFEDE3FA),
        surfaceVariant = Color(0xFF1C1236),
        onSurfaceVariant = Color(0xFFC9BCE0),
        surfaceTint = Color(0xFFFF6AF0),
        inverseSurface = Color(0xFFEDE3FA),
        inverseOnSurface = Color(0xFF0E0720),
        outline = Color(0xFF8F82A8),
        outlineVariant = Color(0xFF3B2F57),
        surfaceContainerLowest = Color(0xFF0A0418),
        surfaceContainerLow = Color(0xFF140B29),
        surfaceContainer = Color(0xFF1C1236),
        surfaceContainerHigh = Color(0xFF261A45),
        surfaceContainerHighest = Color(0xFF312354),
    )

    override val lightScheme = lightColorScheme(
        primary = Color(0xFFA3008F),
        onPrimary = Color(0xFFFFFFFF),
        primaryContainer = Color(0xFFFFD7F5),
        onPrimaryContainer = Color(0xFF3A0036),
        inversePrimary = Color(0xFFFF6AF0),
        secondary = Color(0xFFA3008F),
        onSecondary = Color(0xFFFFFFFF),
        secondaryContainer = Color(0xFFFFD7F5),
        onSecondaryContainer = Color(0xFF3A0036),
        tertiary = Color(0xFF456500),
        onTertiary = Color(0xFFFFFFFF),
        tertiaryContainer = Color(0xFFCCF57A),
        onTertiaryContainer = Color(0xFF121F00),
        background = Color(0xFFFFF7FD),
        onBackground = Color(0xFF1F1726),
        surface = Color(0xFFFFF7FD),
        onSurface = Color(0xFF1F1726),
        surfaceVariant = Color(0xFFF4E6F8),
        onSurfaceVariant = Color(0xFF4D4357),
        surfaceTint = Color(0xFFA3008F),
        inverseSurface = Color(0xFF1F1726),
        inverseOnSurface = Color(0xFFFFF7FD),
        outline = Color(0xFF7F7389),
        outlineVariant = Color(0xFFD0C2D8),
        surfaceContainerLowest = Color(0xFFFFFFFF),
        surfaceContainerLow = Color(0xFFFCF0FB),
        surfaceContainer = Color(0xFFF4E6F8),
        surfaceContainerHigh = Color(0xFFF0E0F5),
        surfaceContainerHighest = Color(0xFFEBDAF2),
    )
}
