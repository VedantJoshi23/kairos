package io.github.vedantjoshi23.kairos

import android.content.Context
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import io.github.vedantjoshi23.kairos.feature.location.api.ConsentApi
import io.github.vedantjoshi23.kairos.feature.location.api.ConsentKind
import io.github.vedantjoshi23.kairos.feature.location.api.LocationFixDto
import io.github.vedantjoshi23.kairos.feature.location.api.LocationSource
import io.github.vedantjoshi23.kairos.feature.map.ui.SheetCover
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/*
 * Pieces of the map screen kept out of MainActivity (detekt LargeClass): the location disclosure's
 * recording, one location fix, and the compact form sheet.
 */

/**
 * The prominent disclosure (STD-COMPLIANCE rule 2). The choice is recorded in [scope], which outlives this
 * dialog, so the record is written even though the dialog is gone at once. Back or outside = "Not now".
 */
@Composable
internal fun DisclosureHost(
    consent: ConsentApi,
    routeConsent: RouteConsent,
    scope: CoroutineScope,
    onDeclined: () -> Unit,
    onAccepted: () -> Unit,
    requestPermissions: () -> Unit,
) {
    DisclosureDialog(
        onAccept = {
            scope.launch {
                consent.record(ConsentKind.LOCATION_DISCLOSURE, granted = true)
                onAccepted()
                routeConsent.granted() // the record carries the current (v1.1.0) wording
                requestPermissions()
            }
        },
        onDecline = {
            scope.launch { consent.record(ConsentKind.LOCATION_DISCLOSURE, granted = false) }
            onDeclined()
        },
    )
}

/** One fix for "locate me", or null after 15 s or a failure (recorded without data). Cancellation passes through. */
@Suppress("TooGenericExceptionCaught")
internal suspend fun findFix(location: LocationSource, ctx: Context): LocationFixDto? = try {
    withTimeoutOrNull(FIX_TIMEOUT_MS) { location.fixes(tripActive = false).firstOrNull() }
} catch (e: CancellationException) {
    throw e
} catch (e: Exception) {
    CrashGuard.record(ctx, "locateOnce", e)
    null
}

private const val FIX_TIMEOUT_MS = 15_000L

/**
 * A form sheet over a clear map: no scrim, half height with an expand button (UX-19; see [FormSheetBody]). The sheet
 * stops 24 dp below the status bar (UX-BRIEF §3.5; proxy review A).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun FormModalSheet(onDismiss: () -> Unit, cover: SheetCover, mapLight: Boolean, content: @Composable () -> Unit) {
    val expansion = rememberFormSheetExpansion()
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        scrimColor = Color.Transparent,
        modifier = Modifier.windowInsetsPadding(WindowInsets.statusBars).padding(top = 24.dp),
        sheetMaxWidth = sheetMaxWidth(),
        dragHandle = { SheetHandle(cover, expansion) },
    ) {
        // Over the clear map the status-bar icons follow the map under them, not the app theme.
        SheetBarsOverMap(mapLight)
        FormSheetBody(expansion, content)
    }
}
