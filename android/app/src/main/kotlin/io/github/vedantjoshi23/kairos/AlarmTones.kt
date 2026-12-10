package io.github.vedantjoshi23.kairos

import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import io.github.vedantjoshi23.kairos.feature.trip.domain.ToneRef
import io.github.vedantjoshi23.kairos.feature.trip.domain.VibrationPatternId
import io.github.vedantjoshi23.kairos.feature.trip.platform.ToneCatalog
import io.github.vedantjoshi23.kairos.feature.trip.platform.TonePreview
import io.github.vedantjoshi23.kairos.feature.trip.platform.alert.ToneCheck
import io.github.vedantjoshi23.kairos.feature.trip.ui.AlarmToneServices

/**
 * Wires the trip UI's [AlarmToneServices] to the platform (composition root): labels, the
 * pre-flight tone check, the system alarm-tone picker (no silent option) and previews, which
 * stop when the caller leaves composition (FEAT-ALARM-CUSTOMISATION §3).
 */
@Composable
fun rememberAlarmToneServices(): AlarmToneServices {
    val context = LocalContext.current
    val preview = remember { TonePreview(context) }
    val pending = remember { arrayOfNulls<(ToneRef) -> Unit>(1) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val onPicked = pending[0]
        pending[0] = null
        if (result.resultCode == Activity.RESULT_OK) ToneCatalog.fromPickerResult(result.data)?.let { onPicked?.invoke(it) }
    }
    DisposableEffect(Unit) { onDispose { preview.stop() } }
    return remember(launcher) {
        object : AlarmToneServices {
            private val labels = HashMap<ToneRef?, String>()

            override fun label(tone: ToneRef?): String = labels.getOrPut(tone) { ToneCatalog.label(context, tone) }

            override fun canPlay(tone: ToneRef): Boolean = ToneCheck.canOpen(context, tone)

            override fun pickSystemTone(current: ToneRef?, onPicked: (ToneRef) -> Unit) {
                preview.stop()
                pending[0] = onPicked
                runCatching { launcher.launch(ToneCatalog.pickerIntent(current, "Alarm sound")) }
                    .onFailure { pending[0] = null }
            }

            override fun previewTone(tone: ToneRef?) = preview.play(tone)

            override fun previewVibration(pattern: VibrationPatternId) = preview.vibrate(pattern)

            override fun stopPreview() = preview.stop()
        }
    }
}
