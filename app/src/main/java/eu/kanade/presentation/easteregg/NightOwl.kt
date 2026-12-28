package eu.kanade.presentation.easteregg

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import neonmanga.feature.mascot.Mascot
import neonmanga.feature.mascot.MascotPose
import tachiyomi.domain.easteregg.isNightOwlTime
import tachiyomi.i18n.tail.TLMR
import tachiyomi.presentation.core.i18n.stringResource
import java.time.LocalTime

/** The More header: [day] normally, the sleeping mascot in the same space in the small hours. */
@Composable
fun NightOwlHeader(day: @Composable () -> Unit) {
    if (!isNightOwlTime(LocalTime.now())) {
        day()
        return
    }

    Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        // As tall as LogoHeader on the More tab, so nothing below moves.
        Column(
            modifier = Modifier.height(160.dp),
            verticalArrangement = Arrangement.Bottom,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Mascot(pose = MascotPose.Sleeping, modifier = Modifier.size(108.dp))
            Text(
                text = stringResource(TLMR.strings.night_owl_line),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 8.dp),
            )
        }
        HorizontalDivider()
    }
}
