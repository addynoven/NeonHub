package eu.kanade.presentation.more.settings.widget

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.github.skydoves.colorpicker.compose.ColorPickerController
import tachiyomi.i18n.tail.TLMR
import tachiyomi.presentation.core.components.material.padding
import tachiyomi.presentation.core.i18n.stringResource

// KMK: Komikku's named palettes. A tap moves the picker to the color; "Confirm Color" applies it.
private val palettes = listOf(
    TLMR.strings.custom_theme_palette_sunset to listOf(
        Color(0xFF3e9cbf),
        Color(0xFFa7ecf2),
        Color(0xFFf2c43d),
        Color(0xFFf17c37),
        Color(0xFFf26d50),
    ),
    TLMR.strings.custom_theme_palette_outrun to listOf(
        Color(0xFFfffc40),
        Color(0xFFfaba61),
        Color(0xFFff8172),
        Color(0xFFff2fa9),
        Color(0xFF3a579a),
    ),
    TLMR.strings.custom_theme_palette_raspberry to listOf(
        Color(0xFF730517),
        Color(0xFFf44560),
        Color(0xFF44d1df),
        Color(0xFF32a4a7),
        Color(0xFF1e7069),
    ),
    TLMR.strings.custom_theme_palette_cathode to listOf(
        Color(0xFFa8216b),
        Color(0xFFf1184c),
        Color(0xFFf36943),
        Color(0xFFf7dc66),
        Color(0xFF2e9599),
    ),
    TLMR.strings.custom_theme_palette_bubblegum to listOf(
        Color(0xFFf8cd82),
        Color(0xFFf65b74),
        Color(0xFFf72078),
        Color(0xFF23b0bd),
        Color(0xFF0df7db),
    ),
    TLMR.strings.custom_theme_palette_springfield to listOf(
        Color(0xFF89d1dc),
        Color(0xFFf89cfa),
        Color(0xFFc386f1),
        Color(0xFFf0d689),
        Color(0xFFaff28b),
    ),
    TLMR.strings.custom_theme_palette_spectral to listOf(
        Color(0xFF471337),
        Color(0xFFb13254),
        Color(0xFFff5349),
        Color(0xFFff7249),
        Color(0xFFff9248),
    ),
    TLMR.strings.custom_theme_palette_night_at_the_beach to listOf(
        Color(0xFF262335),
        Color(0xFF503c52),
        Color(0xFF9f6c66),
        Color(0xFFd4896a),
        Color(0xFFffbb6c),
    ),
    TLMR.strings.custom_theme_palette_casual to listOf(
        Color(0xFF4f6a8f),
        Color(0xFF88a2bc),
        Color(0xFFf0dbb0),
        Color(0xFFefb680),
        Color(0xFFd99477),
    ),
    TLMR.strings.custom_theme_palette_patagonia to listOf(
        Color(0xFF202e32),
        Color(0xFF85937a),
        Color(0xFF586c5c),
        Color(0xFFa9af90),
        Color(0xFFdfdcb9),
    ),
    TLMR.strings.custom_theme_palette_lcd to listOf(
        Color(0xFF0f370e),
        Color(0xFF30622f),
        Color(0xFF8bad0d),
        Color(0xFF9bbc0e),
    ),
    TLMR.strings.custom_theme_palette_pop to listOf(
        Color(0xFF00ff3f),
        Color(0xFF35b5ff),
        Color(0xFFff479c),
        Color(0xFFfffb38),
    ),
    TLMR.strings.custom_theme_palette_pico to listOf(
        Color(0xFF1d2b53),
        Color(0xFF7e2453),
        Color(0xFF008751),
        Color(0xFFab5236),
        Color(0xFF5f574e),
        Color(0xFFc2c3c7),
        Color(0xFFff004d),
        Color(0xFFffa300),
        Color(0xFFffec27),
        Color(0xFF00e536),
        Color(0xFF29aeff),
        Color(0xFF83769c),
        Color(0xFFff77a8),
        Color(0xFFffcdaa),
    ),
)

@Composable
internal fun ThemeColorPalettes(controller: ColorPickerController) {
    palettes.forEach { (title, colors) ->
        Text(
            text = stringResource(title),
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.padding(top = MaterialTheme.padding.medium),
        )
        FlowRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = MaterialTheme.padding.small),
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            colors.forEach { color ->
                Box(
                    modifier = Modifier
                        .background(color = color, shape = MaterialTheme.shapes.small)
                        .height(48.dp)
                        .aspectRatio(1f)
                        .clickable(role = Role.Button) { controller.selectByColor(color, true) },
                )
            }
        }
    }
}
