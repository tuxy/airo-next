package com.tuxy.airo.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews
import com.tuxy.airo.AiroApp
import com.tuxy.airo.MainActivity
import com.tuxy.airo.R
import com.tuxy.airo.core.model.Flight
import com.tuxy.airo.core.model.TravelStatsCalculator
import com.tuxy.airo.core.time.AiroTime
import com.tuxy.airo.data.wallet.WalletRepository
import com.tuxy.airo.domain.FlightRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import kotlin.math.roundToInt

object AiroWidgets {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun updateAll(context: Context) {
        val app = context.applicationContext as? AiroApp ?: return
        scope.launch {
            runCatching { updateFlight(context, app.container.repository) }
            runCatching { updateJourney(context, app.container.repository) }
            runCatching { updateWallet(context, app.container.wallet) }
        }
    }

    internal suspend fun updateFlight(context: Context, repository: FlightRepository) {
        val views = RemoteViews(context.packageName, R.layout.widget_flight)
        val now = Instant.now()
        val flight = repository.observeFlights().first()
            .filter { it.isUpcoming() }
            .minByOrNull { it.effectiveDeparture }
            ?: repository.observeFlights().first().maxByOrNull { it.effectiveDeparture }
        if (flight == null) {
            views.setTextViewText(R.id.widget_title, context.getString(R.string.widget_flight_empty))
            views.setTextViewText(R.id.widget_route, "—")
            views.setTextViewText(R.id.widget_detail, context.getString(R.string.widget_flight_empty_desc))
            views.setViewVisibility(R.id.widget_progress, View.GONE)
            push(context, FlightWidgetProvider::class.java, views, tab = 0)
            return
        }
        val zone = flight.origin.timeZone
        val departure = AiroTime.formatTime(flight.effectiveDeparture, zone, false)
        views.setTextViewText(R.id.widget_title, "NEXT FLIGHT")
        views.setTextViewText(
            R.id.widget_route,
            "${flight.origin.iata} → ${flight.destination.iata}",
        )
        views.setTextViewText(
            R.id.widget_detail,
            "${flight.callSign} · $departure · ${com.tuxy.airo.ui.text.statusLabel(context, flight.status)}",
        )
        views.setProgressBar(R.id.widget_progress, 100, (flight.progress(now) * 100).roundToInt(), false)
        views.setViewVisibility(R.id.widget_progress, View.VISIBLE)
        push(context, FlightWidgetProvider::class.java, views, tab = 0, flightId = flight.id)
    }

    internal suspend fun updateJourney(context: Context, repository: FlightRepository) {
        val stats = TravelStatsCalculator.calculate(repository.observeFlights().first())
        val views = RemoteViews(context.packageName, R.layout.widget_journey)
        views.setTextViewText(R.id.widget_title, "JOURNEYS")
        views.setTextViewText(R.id.widget_value, stats.flights.toString())
        views.setTextViewText(
            R.id.widget_detail,
            "${stats.distanceKm.roundToInt()} km · ${stats.countries} countries · ${stats.airports} airports",
        )
        push(context, JourneyWidgetProvider::class.java, views, tab = 1)
    }

    internal suspend fun updateWallet(context: Context, repository: WalletRepository) {
        val cards = repository.cards.first()
        val views = RemoteViews(context.packageName, R.layout.widget_wallet)
        views.setTextViewText(R.id.widget_title, "WALLET")
        if (cards.isEmpty()) {
            views.setTextViewText(R.id.widget_value, context.getString(R.string.widget_wallet_empty))
            views.setTextViewText(R.id.widget_detail, context.getString(R.string.widget_wallet_empty_desc))
        } else {
            val first = cards.first()
            views.setTextViewText(R.id.widget_value, first.title)
            views.setTextViewText(
                R.id.widget_detail,
                "${cards.size} ${if (cards.size == 1) "card" else "cards"} · ${masked(first.code)}",
            )
        }
        push(context, WalletWidgetProvider::class.java, views, tab = 2)
    }

    private fun masked(code: String): String {
        val compact = code.replace("\n", "").trim()
        return if (compact.length > 4) "•••• ${compact.takeLast(4)}" else "••••"
    }

    private fun push(
        context: Context,
        provider: Class<out AppWidgetProvider>,
        views: RemoteViews,
        tab: Int,
        flightId: Long = 0L,
    ) {
        val intent = Intent(context, MainActivity::class.java).apply {
            putExtra(MainActivity.EXTRA_ROOT_TAB, tab)
            if (flightId > 0) putExtra(MainActivity.EXTRA_FLIGHT_ID, flightId)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pending = PendingIntent.getActivity(
            context,
            tab,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        views.setOnClickPendingIntent(R.id.widget_root, pending)
        AppWidgetManager.getInstance(context).updateAppWidget(
            ComponentName(context, provider),
            views,
        )
    }
}

class FlightWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        AiroWidgets.updateAll(context)
    }
}

class JourneyWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        AiroWidgets.updateAll(context)
    }
}

class WalletWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        AiroWidgets.updateAll(context)
    }
}
