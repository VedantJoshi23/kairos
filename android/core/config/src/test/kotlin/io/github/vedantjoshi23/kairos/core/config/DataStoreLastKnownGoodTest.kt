package io.github.vedantjoshi23.kairos.core.config

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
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

    /**
     * A DataStore on [file]. DataStore allows one active instance per file in a process, so the
     * previous one is closed first: its scope is cancelled and joined, which releases the file.
     */
    private suspend fun open(): DataStore<Preferences> {
        scopes.forEach { it.coroutineContext[Job]?.cancelAndJoin() }
        scopes.clear()
        val scope = CoroutineScope(Dispatchers.IO + SupervisorJob()).also { scopes += it }
        return PreferenceDataStoreFactory.create(scope = scope, produceFile = { file })
    }

    @AfterTest fun cleanUp() {
        runBlocking { scopes.forEach { it.coroutineContext[Job]?.cancelAndJoin() } }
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
