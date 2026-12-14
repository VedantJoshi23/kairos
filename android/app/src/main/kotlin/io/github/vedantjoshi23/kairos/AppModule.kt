package io.github.vedantjoshi23.kairos

import android.content.Context
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import io.github.vedantjoshi23.kairos.core.config.BootstrapClient
import io.github.vedantjoshi23.kairos.core.config.ConfigResolver
import io.github.vedantjoshi23.kairos.core.config.GatewayTransport
import io.github.vedantjoshi23.kairos.core.config.HttpsGatewayTransport
import io.github.vedantjoshi23.kairos.core.eventbus.EventBus
import io.github.vedantjoshi23.kairos.feature.places.api.PlacesApi
import io.github.vedantjoshi23.kairos.feature.places.domain.PlaceSearch
import io.github.vedantjoshi23.kairos.feature.places.platform.GatewayPlaces
import io.github.vedantjoshi23.kairos.feature.routing.api.RoutingApi
import io.github.vedantjoshi23.kairos.feature.routing.domain.GatewayRouting
import io.github.vedantjoshi23.kairos.feature.routing.platform.GatewayRoutePort
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {
    @Provides @Singleton
    fun eventBus(): EventBus = EventBus()

    @Provides @Singleton
    fun configResolver(): ConfigResolver = Bootstrap.resolver()

    /**
     * The gateway transport (slice 3). The API base URL is read from the bootstrap client per
     * request, so the CE-storage store opens only on the first online search or route, never
     * at injection (STD-CODE rule 3). The alarm path never uses it (Law 9).
     */
    @Provides @Singleton
    fun gatewayTransport(bootstrap: dagger.Lazy<BootstrapClient>): GatewayTransport =
        HttpsGatewayTransport(baseUrl = { bootstrap.get().current().config.apiBaseUrl })

    /** BC7: the road preview through the gateway; the order of visit and the errand line stay on the device until R1 (Law 9). */
    @Provides @Singleton
    fun routing(transport: GatewayTransport): RoutingApi = GatewayRouting(GatewayRoutePort(transport))

    /** BC6: search through the gateway, falling back to the device (FEAT-PLACE-SEARCH §3; DIV-011). */
    @Provides @Singleton
    fun places(transport: GatewayTransport): PlacesApi = PlaceSearch(GatewayPlaces(transport))

    /** Injected only as dagger.Lazy: its last-known-good store is in CE storage (STD-CODE rule 3). */
    @Provides @Singleton
    fun bootstrapClient(@ApplicationContext context: Context, resolver: ConfigResolver): BootstrapClient = Bootstrap.client(context, resolver)
}
