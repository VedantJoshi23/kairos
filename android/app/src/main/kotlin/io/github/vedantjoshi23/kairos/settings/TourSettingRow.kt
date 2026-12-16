package io.github.vedantjoshi23.kairos.settings

import androidx.compose.foundation.clickable
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import io.github.vedantjoshi23.kairos.core.designsystem.KairosIcons

/** Settings › About: opens the guided tour on the map (FEAT-GUIDED-TOUR §3). Off while a trip is running. */
@Composable
internal fun TourSettingRow(tripActive: Boolean, onShowTour: () -> Unit) {
    SettingRow(
        headline = "Show the tour",
        supporting = if (tripActive) "Available when no trip is running" else "A quick look at the map controls",
        leading = KairosIcons.Explore,
        enabled = !tripActive,
        modifier = Modifier.clickable(enabled = !tripActive, onClickLabel = "Show the tour", onClick = onShowTour),
    )
}
