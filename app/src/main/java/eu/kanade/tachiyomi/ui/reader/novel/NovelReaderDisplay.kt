package eu.kanade.tachiyomi.ui.reader.novel

import android.view.Window
import android.view.WindowManager
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.core.graphics.alpha
import androidx.core.graphics.blue
import androidx.core.graphics.green
import androidx.core.graphics.red
import eu.kanade.presentation.reader.ReaderContentOverlay
import eu.kanade.tachiyomi.ui.reader.setting.ReaderPreferences
import tachiyomi.core.common.preference.getAndSet
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.CheckboxItem
import tachiyomi.presentation.core.components.SettingsChipRow
import tachiyomi.presentation.core.components.SliderItem
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState

/*
 * Brightness and colour filter of the novel reader. They are the manga reader's settings, so one choice
 * holds in both readers.
 */

/** Sets the window brightness and draws the dimming and colour overlays over the text. */
@Composable
fun NovelBrightnessAndColor(preferences: ReaderPreferences, window: Window) {
    val customBrightness by preferences.customBrightness.collectAsState()
    val customBrightnessValue by preferences.customBrightnessValue.collectAsState()
    val colorFilter by preferences.colorFilter.collectAsState()
    val colorFilterValue by preferences.colorFilterValue.collectAsState()
    val colorFilterMode by preferences.colorFilterMode.collectAsState()

    val brightness = if (customBrightness) customBrightnessValue else 0
    LaunchedEffect(brightness) {
        // As in the manga reader: below 0 is the minimum brightness darkened further by the overlay
        val screenBrightness = when {
            brightness > 0 -> brightness / 100f
            brightness < 0 -> 0.01f
            else -> WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
        }
        window.attributes = window.attributes.apply { this.screenBrightness = screenBrightness }
    }

    ReaderContentOverlay(
        brightness = brightness,
        color = colorFilterValue.takeIf { colorFilter },
        colorBlendMode = ReaderPreferences.ColorFilterMode.getOrNull(colorFilterMode)?.second,
    )
}

/** Grayscale and inverted colours for everything drawn below this modifier. */
@Composable
fun Modifier.novelPageColors(preferences: ReaderPreferences): Modifier {
    val grayscale by preferences.grayscale.collectAsState()
    val inverted by preferences.invertedColors.collectAsState()
    if (!grayscale && !inverted) return this
    val paint = remember(grayscale, inverted) {
        Paint().apply { colorFilter = pageColorFilter(grayscale, inverted) }
    }
    return drawWithContent {
        drawIntoCanvas { canvas ->
            canvas.saveLayer(size.toRect(), paint)
            drawContent()
            canvas.restore()
        }
    }
}

private fun pageColorFilter(grayscale: Boolean, inverted: Boolean): ColorFilter {
    val matrix = ColorMatrix()
    if (inverted) {
        matrix *= ColorMatrix(
            floatArrayOf(
                -1f, 0f, 0f, 0f, 255f,
                0f, -1f, 0f, 0f, 255f,
                0f, 0f, -1f, 0f, 255f,
                0f, 0f, 0f, 1f, 0f,
            ),
        )
    }
    if (grayscale) {
        matrix *= ColorMatrix().apply { setToSaturation(0f) }
    }
    return ColorFilter.colorMatrix(matrix)
}

/** The manga reader's colour filter tab. */
@Composable
fun ColumnScope.NovelColorFilterSettings(preferences: ReaderPreferences) {
    val customBrightness by preferences.customBrightness.collectAsState()
    CheckboxItem(
        label = stringResource(MR.strings.pref_custom_brightness),
        pref = preferences.customBrightness,
    )
    if (customBrightness) {
        val value by preferences.customBrightnessValue.collectAsState()
        SliderItem(
            value = value,
            valueRange = -75..100,
            steps = 0,
            label = stringResource(MR.strings.pref_custom_brightness),
            onChange = { preferences.customBrightnessValue.set(it) },
            pillColor = MaterialTheme.colorScheme.surfaceContainerHighest,
        )
    }

    val colorFilter by preferences.colorFilter.collectAsState()
    CheckboxItem(
        label = stringResource(MR.strings.pref_custom_color_filter),
        pref = preferences.colorFilter,
    )
    if (colorFilter) {
        val color by preferences.colorFilterValue.collectAsState()
        listOf(
            Triple(MR.strings.color_filter_r_value, color.red, 16),
            Triple(MR.strings.color_filter_g_value, color.green, 8),
            Triple(MR.strings.color_filter_b_value, color.blue, 0),
            Triple(MR.strings.color_filter_a_value, color.alpha, 24),
        ).forEach { (label, channel, shift) ->
            SliderItem(
                value = channel,
                valueRange = 0..255,
                steps = 0,
                label = stringResource(label),
                onChange = { new ->
                    preferences.colorFilterValue.getAndSet { (it and (0xFF shl shift).inv()) or (new shl shift) }
                },
                pillColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            )
        }

        val mode by preferences.colorFilterMode.collectAsState()
        SettingsChipRow(MR.strings.pref_color_filter_mode) {
            ReaderPreferences.ColorFilterMode.mapIndexed { index, entry ->
                FilterChip(
                    selected = mode == index,
                    onClick = { preferences.colorFilterMode.set(index) },
                    label = { Text(stringResource(entry.first)) },
                )
            }
        }
    }

    CheckboxItem(
        label = stringResource(MR.strings.pref_grayscale),
        pref = preferences.grayscale,
    )
    CheckboxItem(
        label = stringResource(MR.strings.pref_inverted_colors),
        pref = preferences.invertedColors,
    )
}
