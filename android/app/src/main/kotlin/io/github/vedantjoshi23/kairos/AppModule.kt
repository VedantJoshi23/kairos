package io.github.vedantjoshi23.kairos

import android.content.Context
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import io.github.vedantjoshi23.kairos.core.config.BootstrapClient
import io.github.vedantjoshi23.kairos.core.config.ConfigResolver
import io.github.vedantjoshi23.kairos.core.eventbus.EventBus
import io.github.vedantjoshi23.kairos.feature.routing.api.RoutingApi
import io.github.vedantjoshi23.kairos.feature.routing.domain.OfflineRouting
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {
    @Provides @Singleton
    fun eventBus(): EventBus = EventBus()

    @Provides @Singleton
    fun configResolver(): ConfigResolver = Bootstrap.resolver()

    /** BC7 with no gateway yet: every answer is the straight line, on the device (slice E5; Law 9). */
    @Provides @Singleton
    fun routing(): RoutingApi = OfflineRouting()

    /** Injected only as dagger.Lazy: its last-known-good store is in CE storage (STD-CODE rule 3). */
    @Provides @Singleton
    fun bootstrapClient(@ApplicationContext context: Context, resolver: ConfigResolver): BootstrapClient = Bootstrap.client(context, resolver)
}
