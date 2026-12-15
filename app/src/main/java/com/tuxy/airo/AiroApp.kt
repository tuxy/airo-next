package com.tuxy.airo

import android.app.Application
import android.util.Log
import androidx.work.Configuration
import com.tuxy.airo.background.FlightNotifications
import com.tuxy.airo.di.AppContainer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class AiroApp : Application(), Configuration.Provider {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        FlightNotifications.ensureChannels(this)
        com.tuxy.airo.widget.AiroWidgets.updateAll(this)
        CoroutineScope(Dispatchers.IO).launch {
            runCatching { container.repository.cleanupExpiredFriendFlights() }
        }

        // WorkManager persists the refresh chain across process death, so the
        // app does not re-arm it on every launch (which would keep postponing
        // the next refresh). Settings and data changes call the scheduler.
    }

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setMinimumLoggingLevel(if (BuildConfig.DEBUG) Log.DEBUG else Log.INFO)
            .build()

}
