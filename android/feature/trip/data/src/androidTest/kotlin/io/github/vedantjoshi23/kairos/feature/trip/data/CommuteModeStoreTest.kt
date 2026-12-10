package io.github.vedantjoshi23.kairos.feature.trip.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.vedantjoshi23.kairos.feature.trip.domain.TravelMode
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith

/** Settings `commuteMode` (DISC-DATA-MODEL v1.5.0): null until first chosen, then remembered (R22). */
@RunWith(AndroidJUnit4::class)
class CommuteModeStoreTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    @After
    fun tearDown() = runBlocking { CommuteModeStore.clear(context) }

    @Test
    fun emptyUntilFirstChosenThenRemembered() = runBlocking {
        CommuteModeStore.clear(context)
        assertNull(CommuteModeStore.flow(context).first())
        CommuteModeStore.set(context, TravelMode.CYCLE)
        assertEquals(TravelMode.CYCLE, CommuteModeStore.flow(context).first())
        CommuteModeStore.set(context, TravelMode.RAIL)
        assertEquals(TravelMode.RAIL, CommuteModeStore.flow(context).first())
    }
}
