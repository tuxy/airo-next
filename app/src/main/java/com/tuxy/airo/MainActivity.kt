package com.tuxy.airo

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.lifecycle.lifecycleScope
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.enableEdgeToEdge
import com.tuxy.airo.background.FlightNotifications
import com.tuxy.airo.feature.shell.AiroRoot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val deepLinkChannel = Channel<Intent>(Channel.CONFLATED)
    private val deepLinkIntents = deepLinkChannel.receiveAsFlow()
    private val notificationPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            val container = (application as AiroApp).container
            lifecycleScope.launch(Dispatchers.IO) {
                runCatching {
                    FlightNotifications.syncLiveFlights(
                        this@MainActivity,
                        container.repository.observeFlights().first(),
                    )
                }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as AiroApp).container
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        if (BuildConfig.DEBUG && intent.getBooleanExtra("demo", false)) {
            lifecycleScope.launch(Dispatchers.IO) {
                container.demoSeeder.seed()
                container.settings.markRefreshed()
                container.refreshScheduler.reschedule()
            }
        }
        lifecycleScope.launch(Dispatchers.IO) {
            runCatching {
                FlightNotifications.syncLiveFlights(
                    this@MainActivity,
                    container.repository.observeFlights().first(),
                )
            }
        }
        setContent {
            AiroRoot(
                container,
                initialFlightId = intent.getLongExtra(EXTRA_FLIGHT_ID, 0L).takeIf { it > 0 },
                initialTab = intent.getIntExtra(EXTRA_ROOT_TAB, 0),
                deepLinkIntents = deepLinkIntents,
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        deepLinkChannel.trySend(intent)
    }

    companion object {
        const val EXTRA_FLIGHT_ID = "flight_id"
        const val EXTRA_ROOT_TAB = "root_tab"
    }
}
