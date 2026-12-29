package eu.kanade.presentation.more

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import neonmanga.feature.mascot.Mascot
import neonmanga.feature.mascot.MascotState
import neonmanga.feature.mascot.rememberMascotState

@Composable
fun LogoHeader(
    iconPadding: PaddingValues = PaddingValues(),
    onClickIcon: (() -> Unit)? = null,
    mascot: MascotState = rememberMascotState(),
    iconModifier: Modifier = Modifier,
    belowIcon: @Composable () -> Unit = {},
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Mascot(
            state = mascot,
            modifier = Modifier
                .padding(iconPadding)
                .size(96.dp)
                .then(iconModifier)
                // No ripple: the logo must not look clickable.
                .then(
                    if (onClickIcon == null) {
                        Modifier
                    } else {
                        Modifier.clickable(interactionSource = null, indication = null, onClick = onClickIcon)
                    },
                ),
        )

        belowIcon()

        HorizontalDivider()
    }
}
