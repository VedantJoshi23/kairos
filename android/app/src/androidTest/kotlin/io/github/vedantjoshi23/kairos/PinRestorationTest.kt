package io.github.vedantjoshi23.kairos

import androidx.compose.material3.Text
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.vedantjoshi23.kairos.core.kernel.LatLng
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Bug 15 (QA, foldable): resizing the screen (a fold or unfold recreates the activity) dropped the
 * selected pin and its sheet. The pin, its name and the open arm form are saved state now; this is
 * the same state the map screen declares, restored the way a recreation restores it.
 */
@RunWith(AndroidJUnit4::class)
class PinRestorationTest {
    @get:Rule val rule = createComposeRule()

    @Test fun aPinItsNameAndTheOpenFormComeBackAfterARecreation() {
        val tester = StateRestorationTester(rule)
        lateinit var destination: MutableState<LatLng?>
        lateinit var label: MutableState<String>
        lateinit var arming: MutableState<Boolean>
        tester.setContent {
            destination = rememberSavedPin()
            label = rememberSaveable { mutableStateOf("Dropped pin") }
            arming = rememberSaveable { mutableStateOf(false) }
            Text("pin ${destination.value != null} ${label.value} ${arming.value}")
        }
        rule.runOnIdle {
            destination.value = LatLng(19.02, 72.84)
            label.value = "Chhatrapati Shivaji Terminus"
            arming.value = true
        }
        rule.waitForIdle()
        tester.emulateSavedInstanceStateRestore()
        rule.waitForIdle()
        rule.runOnIdle {
            assertEquals("the pin survives", LatLng(19.02, 72.84), destination.value)
            assertEquals("its name survives", "Chhatrapati Shivaji Terminus", label.value)
            assertEquals("the open arm form survives", true, arming.value)
        }
        rule.onNodeWithText("pin true Chhatrapati Shivaji Terminus true").assertIsDisplayed()
    }

    @Test fun noPinStaysNoPin() {
        val tester = StateRestorationTester(rule)
        lateinit var destination: MutableState<LatLng?>
        tester.setContent { destination = rememberSavedPin() }
        tester.emulateSavedInstanceStateRestore()
        rule.runOnIdle { assertNull(destination.value) }
    }
}
