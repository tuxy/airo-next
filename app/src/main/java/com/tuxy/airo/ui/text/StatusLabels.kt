package com.tuxy.airo.ui.text

import android.content.Context
import com.tuxy.airo.R
import com.tuxy.airo.core.model.FlightPhase
import com.tuxy.airo.core.model.FlightStatus
import com.tuxy.airo.domain.ChangeField

fun statusLabel(context: Context, status: FlightStatus): String = context.getString(
    when (status) {
        FlightStatus.Unknown -> R.string.unknown
        FlightStatus.Expected -> R.string.expected
        FlightStatus.EnRoute -> R.string.en_route
        FlightStatus.CheckIn -> R.string.check_in
        FlightStatus.Boarding -> R.string.boarding
        FlightStatus.GateClosed -> R.string.gate_closed
        FlightStatus.Departed -> R.string.departed
        FlightStatus.Delayed -> R.string.delayed
        FlightStatus.Approaching -> R.string.approaching
        FlightStatus.Arrived -> R.string.arrived
        FlightStatus.Cancelled -> R.string.cancelled
        FlightStatus.Diverted -> R.string.diverted
        FlightStatus.CanceledUncertain -> R.string.unknown
    },
)

fun phaseLabel(context: Context, phase: FlightPhase): String = context.getString(
    when (phase) {
        FlightPhase.Planned -> R.string.status_planned
        FlightPhase.CheckIn -> R.string.check_in
        FlightPhase.Boarding -> R.string.boarding
        FlightPhase.GateClosed -> R.string.gate_closed
        FlightPhase.Departed -> R.string.departed
        FlightPhase.EnRoute -> R.string.en_route
        FlightPhase.Landing -> R.string.approaching
        FlightPhase.Landed -> R.string.landed
        FlightPhase.Cancelled -> R.string.cancelled
        FlightPhase.Diverted -> R.string.diverted
    },
)

fun changeFieldLabel(context: Context, field: ChangeField): String = context.getString(
    when (field) {
        ChangeField.Gate -> R.string.field_gate
        ChangeField.Terminal -> R.string.field_terminal
        ChangeField.Baggage -> R.string.field_baggage
        ChangeField.CheckInDesk -> R.string.field_check_in
    },
)
