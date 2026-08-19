package com.ramazanflow.terminal

import android.app.Application
import androidx.room.Room
import com.ramazanflow.core.database.TradingDatabase
import com.ramazanflow.core.database.toEntity
import com.ramazanflow.core.network.NetworkFactory
import com.ramazanflow.core.preferences.UserPreferencesRepository
import com.ramazanflow.data.market.BinanceSpotAdapter
import com.ramazanflow.data.market.BybitSpotAdapter
import com.ramazanflow.data.market.MarketRepository
import com.ramazanflow.domain.analytics.AnalyticsActor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

class CoinPonziApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}

class AppContainer(application: Application) {
    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val httpClient = NetworkFactory.createOkHttpClient()
    private val database = Room.databaseBuilder(application, TradingDatabase::class.java, "ramazan-flow.db")
        .fallbackToDestructiveMigration()
        .build()

    val preferences = UserPreferencesRepository(application)
    val marketRepository = MarketRepository(
        adapters = listOf(BinanceSpotAdapter(httpClient), BybitSpotAdapter(httpClient)),
        analytics = AnalyticsActor(),
        aggregateSink = { aggregate -> database.flowAggregateDao().insert(aggregate.toEntity()) },
        appScope = applicationScope,
    )
}
