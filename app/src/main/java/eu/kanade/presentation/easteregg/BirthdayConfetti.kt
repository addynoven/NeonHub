package eu.kanade.presentation.easteregg

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import eu.kanade.tachiyomi.R
import kotlinx.coroutines.delay
import mihon.app.di.appGraph
import tachiyomi.domain.easteregg.birthdayToCelebrate
import tachiyomi.i18n.tail.TLMR
import tachiyomi.presentation.core.i18n.stringResource
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.random.Random

private val CONFETTI_COLORS = listOf(Color(0xFFB6F500), Color(0xFFFF6AF0), Color(0xFFFFC233), Color(0xFF5AD1FF))

/** A short thank you, once for each year since the app was installed. */
@Composable
fun BirthdayConfetti() {
    val context = LocalContext.current
    var show by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        val preferences = context.appGraph.uiPreferences
        val firstInstall = context.packageManager.getPackageInfo(context.packageName, 0).firstInstallTime
        val installedAt = preferences.installedAt.get().takeIf { it in 1..firstInstall } ?: firstInstall
        preferences.installedAt.set(installedAt)

        val installed = Instant.ofEpochMilli(installedAt).atZone(ZoneId.systemDefault()).toLocalDate()
        val year = birthdayToCelebrate(installed, LocalDate.now(), preferences.birthdaysCelebrated.get())
        if (year != null) {
            preferences.birthdaysCelebrated.set(year)
            show = true
        }
    }
    if (!show) return

    val fall = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        fall.animateTo(1f, tween(durationMillis = 4_000, easing = LinearEasing))
    }
    // Timed apart from the animation, which ends at once when the system has animations off.
    LaunchedEffect(Unit) {
        delay(5_000)
        show = false
    }
    // x, delay, speed, spin
    val pieces = remember { List(120) { FloatArray(4) { Random.nextFloat() } } }

    Dialog(
        onDismissRequest = { show = false },
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(modifier = Modifier.fillMaxSize().background(Color(0xCC140A2E)).clickable { show = false }) {
            Column(
                modifier = Modifier.fillMaxSize().padding(32.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Image(
                    painter = painterResource(R.drawable.ic_launcher_neonhub_foreground),
                    contentDescription = null,
                    modifier = Modifier.size(240.dp),
                )
                Text(
                    text = stringResource(TLMR.strings.birthday_thanks),
                    style = MaterialTheme.typography.headlineSmall,
                    color = Color.White,
                    textAlign = TextAlign.Center,
                )
            }
            Canvas(modifier = Modifier.fillMaxSize()) {
                val piece = Size(8.dp.toPx(), 14.dp.toPx())
                pieces.forEachIndexed { i, (x, delay, speed, spin) ->
                    val progress = (fall.value * (1.5f + speed) - delay * 0.8f)
                    if (progress > 0f) {
                        val topLeft = Offset(x * size.width, progress * size.height - piece.height)
                        rotate(degrees = (spin + progress) * 540f, pivot = topLeft) {
                            drawRect(CONFETTI_COLORS[i % CONFETTI_COLORS.size], topLeft, piece)
                        }
                    }
                }
            }
        }
    }
}
