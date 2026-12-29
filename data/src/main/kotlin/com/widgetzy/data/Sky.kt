package com.widgetzy.data

import com.widgetzy.catalog.Place
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

/** Sun and moon, worked out on the phone. Good to about a minute for sunrise and a degree for the moon. */
class Sky(val now: ZonedDateTime, val place: Place?) {
    class Sun(val rise: ZonedDateTime?, val set: ZonedDateTime?, val daylight: Duration)

    val today: Sun? = place?.let { sun(now.toLocalDate(), now.zone, it) }
    val yesterday: Sun? = place?.let { sun(now.toLocalDate().minusDays(1), now.zone, it) }

    /** 0 new, 0.25 first quarter, 0.5 full, 0.75 last quarter. */
    val moonPhase: Double = phase(julian(now))
    val moonLit: Double = (1 - cos(2 * Math.PI * moonPhase)) / 2

    val moonName: String
        get() = when {
            moonPhase < 0.02 || moonPhase > 0.98 -> "New moon"
            moonPhase < 0.23 -> "Waxing crescent"
            moonPhase < 0.27 -> "First quarter"
            moonPhase < 0.48 -> "Waxing gibbous"
            moonPhase < 0.52 -> "Full moon"
            moonPhase < 0.73 -> "Waning gibbous"
            moonPhase < 0.77 -> "Last quarter"
            else -> "Waning crescent"
        }

    val southern: Boolean get() = (place?.lat ?: 0.0) < 0

    /** Days until the next full moon. */
    val daysToFull: Int get() = (((0.5 - moonPhase + 1) % 1.0) * SYNODIC).toInt()

    /** Sun's height in degrees at [time]. */
    fun height(time: ZonedDateTime): Double = place?.let { height(julian(time), it) } ?: 0.0

    companion object {
        private const val SYNODIC = 29.530588

        /** Height of the sun's centre when its top edge touches the horizon. */
        private const val HORIZON = -0.833

        private fun rad(degrees: Double) = Math.toRadians(degrees)

        private fun julian(time: ZonedDateTime) = time.toInstant().toEpochMilli() / 86_400_000.0 + 2_440_587.5

        private fun sunLongitude(days: Double): Double {
            val anomaly = rad(357.529 + 0.98560028 * days)
            return 280.459 + 0.98564736 * days + 1.915 * sin(anomaly) + 0.020 * sin(2 * anomaly)
        }

        internal fun height(julian: Double, place: Place): Double {
            val days = julian - 2_451_545.0
            val longitude = rad(sunLongitude(days))
            val tilt = rad(23.439 - 0.00000036 * days)
            val ascension = atan2(cos(tilt) * sin(longitude), cos(longitude))
            val declination = asin(sin(tilt) * sin(longitude))
            val sidereal = rad((280.46061837 + 360.98564736629 * days + place.lon) % 360)
            val latitude = rad(place.lat)
            val angle = sidereal - ascension
            return Math.toDegrees(asin(sin(latitude) * sin(declination) + cos(latitude) * cos(declination) * cos(angle)))
        }

        fun sun(date: LocalDate, zone: ZoneId, place: Place): Sun {
            val start = date.atStartOfDay(zone)
            val minutes = Duration.between(start, date.plusDays(1).atStartOfDay(zone)).toMinutes().toInt()
            var rise: ZonedDateTime? = null
            var set: ZonedDateTime? = null
            var light = 0.0
            var before = height(julian(start), place) - HORIZON
            for (minute in STEP..minutes step STEP) {
                val after = height(julian(start.plusMinutes(minute.toLong())), place) - HORIZON
                val crossing = if (before * after < 0) abs(before) / (abs(before) + abs(after)) else null
                if (crossing != null) {
                    val at = start.plusSeconds(((minute - STEP + STEP * crossing) * 60).toLong())
                    if (after > 0) rise = at else set = at
                    light += if (after > 0) STEP * (1 - crossing) else STEP * crossing
                } else if (after > 0) {
                    light += STEP
                }
                before = after
            }
            return Sun(rise, set, Duration.ofSeconds((light * 60).toLong()))
        }

        private const val STEP = 5

        internal fun phase(julian: Double): Double {
            val days = julian - 2_451_545.0
            val moonAnomaly = rad(134.963 + 13.064993 * days)
            val sunAnomaly = rad(357.529 + 0.98560028 * days)
            val elongation = 297.850 + 12.190749 * days
            val latitudeArgument = rad(93.272 + 13.229350 * days)
            val moon = 218.316 + 13.176396 * days + 6.289 * sin(moonAnomaly) +
                1.274 * sin(rad(2 * elongation) - moonAnomaly) + 0.658 * sin(rad(2 * elongation)) +
                0.214 * sin(2 * moonAnomaly) - 0.186 * sin(sunAnomaly) - 0.114 * sin(2 * latitudeArgument)
            return (((moon - sunLongitude(days)) % 360 + 360) % 360) / 360
        }
    }
}

/** How far through the day [this] is, from 0 to 1. */
val LocalTime.dayFraction: Float get() = toSecondOfDay() / 86_400f
