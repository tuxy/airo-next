package com.tuxy.airo.ui.text

import android.content.Context
import com.tuxy.airo.R
import com.tuxy.airo.core.model.FlightStatus
import com.tuxy.airo.core.time.AiroTime
import com.tuxy.airo.domain.ChangeItem
import com.tuxy.airo.domain.FlightChange
import java.time.ZoneId

/** Turns structured changes into short, localised notification text. */
object ChangeNarrator {
    fun narrate(context: Context, change: FlightChange, use24Hour: Boolean): String {
        val originZone = zone(change.originZone)
        val destinationZone = zone(change.destinationZone)
        return change.items.joinToString(" · ") { item ->
            when (item) {
                is ChangeItem.Status -> if (item.from == FlightStatus.Unknown) {
                    context.getString(
                        R.string.notification_change_status_new,
                        statusLabel(context, item.to),
                    )
                } else {
                    context.getString(
                        R.string.notification_change_status,
                        statusLabel(context, item.from),
                        statusLabel(context, item.to),
                    )
                }

                is ChangeItem.Value -> {
                    val label = changeFieldLabel(context, item.field)
                    if (item.from.isBlank()) {
                        context.getString(R.string.notification_change_value_new, label, item.to)
                    } else {
                        context.getString(
                            R.string.notification_change_value,
                            label,
                            item.from,
                            item.to,
                        )
                    }
                }

                is ChangeItem.Time -> {
                    val zone = if (item.departure) originZone else destinationZone
                    val from = AiroTime.formatTime(item.from, zone, use24Hour, context.locale())
                    val to = AiroTime.formatTime(item.to, zone, use24Hour, context.locale())
                    context.getString(
                        if (item.departure) {
                            R.string.notification_change_departure
                        } else {
                            R.string.notification_change_arrival
                        },
                        from,
                        to,
                    )
                }
            }
        }
    }

    private fun zone(id: String): ZoneId =
        runCatching { ZoneId.of(id.ifBlank { "UTC" }) }.getOrDefault(ZoneId.of("UTC"))
}

private fun Context.locale(): java.util.Locale =
    resources.configuration.locales.takeIf { !it.isEmpty }?.get(0) ?: java.util.Locale.getDefault()
