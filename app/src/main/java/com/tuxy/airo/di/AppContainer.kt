package com.tuxy.airo.di

import android.content.Context
import com.tuxy.airo.background.FlightNotifications
import com.tuxy.airo.background.RefreshScheduler
import com.tuxy.airo.background.ReminderScheduler
import com.tuxy.airo.data.backup.BackupManager
import com.tuxy.airo.data.ics.IcsExporter
import com.tuxy.airo.data.local.AiroDatabase
import com.tuxy.airo.data.local.LegacyImporter
import com.tuxy.airo.data.prefs.SettingsRepository
import com.tuxy.airo.data.remote.FlightApi
import com.tuxy.airo.data.wallet.WalletRepository
import com.tuxy.airo.data.weather.WeatherRepository
import com.tuxy.airo.domain.FlightRepository
import kotlinx.coroutines.flow.first

/**
 * Small hand-written container. One graph, explicit lifetimes, no annotation
 * processing and no global service locator beyond the Application instance.
 */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val database: AiroDatabase = AiroDatabase.get(appContext)
    val flightDao = database.flightDao()
    val weatherDao = database.weatherDao()
    val walletDao = database.walletDao()

    val settings = SettingsRepository(appContext)
    val airportDirectory = com.tuxy.airo.data.airport.AirportDirectory(appContext.assets)
    val flightApi = FlightApi(appContext.cacheDir)
    val reminders = ReminderScheduler(appContext, settings)
    val legacyImporter = LegacyImporter(appContext, flightDao, airportDirectory)
    val weather = WeatherRepository(appContext, weatherDao)
    val ics = IcsExporter(appContext)
    val wallet = WalletRepository(walletDao)
    val demoSeeder = DemoSeeder(flightDao, walletDao)

    val backup = BackupManager(appContext, database, flightDao, reminders)

    val repository = FlightRepository(
        database = database,
        dao = flightDao,
        api = flightApi,
        settings = settings,
        directory = airportDirectory,
        reminders = reminders,
    )

    val refreshScheduler = RefreshScheduler(
        context = appContext,
        repository = repository,
        settings = settings,
    )

    init {
        repository.onFlightsChanged = {
            refreshScheduler.reschedule()
            FlightNotifications.syncLiveFlights(
                appContext,
                repository.observeFlights().first(),
            )
        }
    }
}
