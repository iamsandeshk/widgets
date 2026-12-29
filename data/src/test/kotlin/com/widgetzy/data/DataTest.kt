package com.widgetzy.data

import com.widgetzy.catalog.Place
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DataTest {
    private val utc = ZoneId.of("UTC")

    /** Known almanac values: Greenwich sunrise and sunset, 21 June 2024 (03:43 and 20:21 UTC). */
    @Test fun sunAtGreenwich() {
        val sun = Sky.sun(LocalDate.of(2024, 6, 21), utc, Place("Greenwich", 51.48, 0.0))
        assertEquals(3 * 60 + 43f, sun.rise!!.toLocalTime().toSecondOfDay() / 60f, 2f)
        assertEquals(20 * 60 + 21f, sun.set!!.toLocalTime().toSecondOfDay() / 60f, 2f)
        assertEquals(16 * 60 + 38f, sun.daylight.toMinutes().toFloat(), 3f)
    }

    @Test fun midnightSunAndPolarNight() {
        val tromso = Place("Tromsø", 69.65, 18.96)
        val june = Sky.sun(LocalDate.of(2024, 6, 21), ZoneId.of("Europe/Oslo"), tromso)
        assertNull(june.rise)
        assertEquals(24, june.daylight.toHours())
        assertEquals(0, Sky.sun(LocalDate.of(2024, 12, 21), ZoneId.of("Europe/Oslo"), tromso).daylight.toMinutes())
    }

    /** Full moon 25 March 2024 07:00 UTC; new moon 8 April 2024 18:21 UTC. */
    @Test fun moonPhases() {
        assertEquals(0.5, Sky(ZonedDateTime.of(2024, 3, 25, 7, 0, 0, 0, utc), null).moonPhase, 0.01)
        val new = Sky(ZonedDateTime.of(2024, 4, 8, 18, 21, 0, 0, utc), null).moonPhase
        assertTrue("$new", new < 0.01 || new > 0.99)
    }

    /** Written by hand in the shape MET Norway documents. */
    private val sample = """{"type":"Feature","properties":{"meta":{},"timeseries":[
        {"time":"2026-01-10T10:00:00Z","data":{"instant":{"details":{"air_temperature":4.5,"relative_humidity":80.0,"wind_speed":3.0,"wind_from_direction":200.0,"air_pressure_at_sea_level":1010.0,"cloud_area_fraction":50.0,"ultraviolet_index_clear_sky":0.4}},
         "next_1_hours":{"summary":{"symbol_code":"lightrain"},"details":{"precipitation_amount":0.6}},
         "next_6_hours":{"summary":{"symbol_code":"rain"},"details":{"precipitation_amount":3.0,"air_temperature_max":6.0,"air_temperature_min":2.0}}}},
        {"time":"2026-01-10T11:00:00Z","data":{"instant":{"details":{"air_temperature":5.0}},
         "next_6_hours":{"summary":{"symbol_code":"rain"},"details":{"precipitation_amount":3.0,"air_temperature_max":6.0,"air_temperature_min":2.0}}}},
        {"time":"2026-01-10T17:00:00Z","data":{"instant":{"details":{"air_temperature":3.0}}}}]}}"""

    @Test fun parsesForecast() {
        val steps = WeatherRepository.parse(sample)
        assertEquals(listOf(1, 6), steps.map { it.hours })
        assertEquals(0.6f, steps[0].rain, 0f)
        assertEquals(0.5f, steps[1].rain, 0.001f)
        assertEquals(2f, steps[1].low, 0f)
        assertNull(steps[1].uv)
    }

    @Test fun oldForecastIsNotShownAsCurrent() {
        val forecast = Forecast(WeatherRepository.parse(sample))
        val place = Place("Test", 1.0, 1.0)
        val weather = Weather.from(forecast, place, ZonedDateTime.of(2026, 1, 10, 10, 30, 0, 0, utc), true)
        assertNotNull(weather)
        assertEquals(40, weather!!.degrees(weather.now.temp))
        assertEquals(2f, weather.days.single().low, 0f)
        assertNull(Weather.from(forecast, place, ZonedDateTime.of(2026, 1, 10, 18, 0, 0, 0, utc), false))
        assertNull(Weather.from(forecast, place, ZonedDateTime.of(2026, 1, 10, 9, 0, 0, 0, utc), false))
    }

    @Test fun respectsServerLimits() {
        assertEquals(30 * 60_000L, WeatherRepository.minimumAge(Place("Oslo", 59.9, 10.7)))
        assertEquals(3 * 3600_000L, WeatherRepository.minimumAge(Place("Delhi", 28.6, 77.2)))
        assertEquals("lat=28.61&lon=77.21", WeatherRepository.key(Place("Delhi", 28.6139, 77.2090)))
    }
}
