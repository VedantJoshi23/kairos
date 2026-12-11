package io.github.vedantjoshi23.kairos.feature.trip.data

import android.content.Context
import androidx.datastore.core.CorruptionException
import androidx.datastore.core.DataStore
import androidx.datastore.core.DataStoreFactory
import androidx.datastore.core.Serializer
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.dataStoreFile
import io.github.vedantjoshi23.kairos.feature.trip.domain.StopState
import io.github.vedantjoshi23.kairos.feature.trip.domain.SummaryStop
import io.github.vedantjoshi23.kairos.feature.trip.domain.TripSummary
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.protobuf.ProtoBuf
import kotlinx.serialization.protobuf.ProtoNumber
import java.io.InputStream
import java.io.OutputStream

/** The end-of-trip summary as stored: stop names, states and unticked items. Never logged. */
@OptIn(ExperimentalSerializationApi::class)
@Serializable
data class TripSummaryProto(
    @ProtoNumber(1) val tripId: String = "",
    @ProtoNumber(2) val stops: List<SummaryStopProto> = emptyList(),
) {
    override fun toString(): String = "TripSummaryProto(stops=${stops.size})"
}

@OptIn(ExperimentalSerializationApi::class)
@Serializable
data class SummaryStopProto(
    @ProtoNumber(1) val name: String = "",
    @ProtoNumber(2) val state: String = "",
    @ProtoNumber(3) val unticked: List<String> = emptyList(),
) {
    override fun toString(): String = "SummaryStopProto(state=$state, unticked=${unticked.size})"
}

@OptIn(ExperimentalSerializationApi::class)
internal object TripSummarySerializer : Serializer<TripSummaryProto> {
    override val defaultValue = TripSummaryProto()
    override suspend fun readFrom(input: InputStream): TripSummaryProto = try {
        ProtoBuf.decodeFromByteArray(TripSummaryProto.serializer(), input.readBytes())
    } catch (e: SerializationException) {
        throw CorruptionException("unreadable trip summary", e)
    }

    override suspend fun writeTo(t: TripSummaryProto, output: OutputStream) {
        output.write(ProtoBuf.encodeToByteArray(TripSummaryProto.serializer(), t))
    }
}

/**
 * The end-of-trip summary card's content (FEAT-ERRAND-TRIP §3, "After the end"), kept until
 * the user closes it. Credential-encrypted storage, like trip.db, which holds the same items:
 * it is never read before unlock and never enters device-protected storage (Invariant 17).
 * It is a record of an ended trip and starts nothing (Law 3). Device-only (Law 5).
 */
object TripSummaryStore {
    @Volatile private var store: DataStore<TripSummaryProto>? = null

    private fun get(context: Context): DataStore<TripSummaryProto> = store ?: synchronized(this) {
        store ?: DataStoreFactory.create(
            serializer = TripSummarySerializer,
            corruptionHandler = ReplaceFileCorruptionHandler { TripSummaryProto() },
            produceFile = { context.applicationContext.dataStoreFile("trip_summary.pb") },
        ).also { store = it }
    }

    /** The summary to show, or null when there is none or it was closed. Unreadable reads as none. */
    fun flow(context: Context): Flow<TripSummary?> = get(context).data
        .map { it.toDomain() }
        .catch { emit(null) }

    suspend fun set(context: Context, summary: TripSummary?) {
        get(context).updateData { summary?.toProto() ?: TripSummaryProto() }
    }

    suspend fun clear(context: Context) = set(context, null)
}

private fun TripSummary.toProto() = TripSummaryProto(tripId, stops.map { SummaryStopProto(it.name, it.state.name, it.unticked) })

private fun TripSummaryProto.toDomain(): TripSummary? {
    if (tripId.isEmpty()) return null
    return TripSummary(
        tripId,
        stops.map { s -> SummaryStop(s.name, StopState.entries.firstOrNull { it.name == s.state } ?: StopState.PENDING, s.unticked) },
    )
}
