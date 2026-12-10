package io.github.vedantjoshi23.kairos.core.config

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class DataStoreLastKnownGoodTest {
    private val dir: File = Files.createTempDirectory("lkg").toFile()
    private val file = File(dir, "bootstrap_last_known_good.preferences_pb")
    private val scopes = mutableListOf<CoroutineScope>()

    private val config = BootstrapConfig(
        apiBaseUrl = "https://kairos-api.duckdns.org/",
        tileUrl = "https://tiles.example.org/planet",
        glyphUrl = null,
        demUrl = "https://elevation-tiles-prod.s3.amazonaws.com/terrarium/{z}/{x}/{y}.png",
    )

    /** A DataStore on [file]; each one is closed (its scope cancelled) before the next opens. */
    private fun open() = CoroutineScope(Dispatchers.IO + SupervisorJob()).also { scope ->
        scopes.forEach { it.cancel() }
        scopes += scope
    }.let { scope -> PreferenceDataStoreFactory.create(scope = scope, produceFile = { file }) }

    @AfterTest fun cleanUp() {
        scopes.forEach { it.cancel() }
        dir.deleteRecursively()
    }

    @Test fun emptyReadsAsNone() = runBlocking {
        assertNull(DataStoreLastKnownGood(open()).read())
    }

    @Test fun aWrittenValueSurvivesReopening() = runBlocking {
        DataStoreLastKnownGood(open()).write(config)
        assertEquals(config, DataStoreLastKnownGood(open()).read())
    }

    @Test fun aValueThatDoesNotDecodeReadsAsNone() = runBlocking {
        val store = open()
        store.edit { it[DataStoreLastKnownGood.KEY] = "{not json" }
        assertNull(DataStoreLastKnownGood(store).read())
    }
}
