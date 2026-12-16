package com.vuxur.khayyam.domain.model

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotSame
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test

class TimeOfDayTest {
    @Test
    fun midnightRetainsValues() {
        val time = TimeOfDay(hour = 0, minute = 0)
        assertEquals(0, time.hour)
        assertEquals(0, time.minute)
    }

    @Test
    fun lastMinuteRetainsValues() {
        val time = TimeOfDay(hour = 23, minute = 59)
        assertEquals(23, time.hour)
        assertEquals(59, time.minute)
    }

    @Test
    fun interiorValuesAndDataClassComponentsArePreserved() {
        val time = TimeOfDay(hour = 12, minute = 34)
        val (hour, minute) = time
        assertEquals(12, hour)
        assertEquals(34, minute)
        assertEquals(TimeOfDay(12, 34), time)
        assertEquals(TimeOfDay(12, 34).hashCode(), time.hashCode())
    }

    @Test
    fun hoursOutsideRangeAreRejected() {
        for (hour in listOf(-1, 24, Int.MIN_VALUE, Int.MAX_VALUE)) {
            assertInvalid("construction(hour=$hour)") { TimeOfDay(hour = hour, minute = 30) }
        }
    }

    @Test
    fun minutesOutsideRangeAreRejected() {
        for (minute in listOf(-1, 60, Int.MIN_VALUE, Int.MAX_VALUE)) {
            assertInvalid("construction(minute=$minute)") { TimeOfDay(hour = 12, minute = minute) }
        }
    }

    @Test
    fun validCopyChangesValuesWithoutChangingOriginal() {
        val original = TimeOfDay(hour = 8, minute = 15)
        val copy = original.copy(hour = 23, minute = 59)
        assertEquals(TimeOfDay(23, 59), copy)
        assertEquals(TimeOfDay(8, 15), original)
        assertNotSame(original, copy)
        assertEquals(TimeOfDay(8, 0), original.copy(minute = 0))
    }

    @Test
    fun copyRejectsInvalidHours() {
        val original = TimeOfDay(8, 15)
        for (hour in listOf(-1, 24, Int.MIN_VALUE, Int.MAX_VALUE)) {
            assertInvalid("copy(hour=$hour)") { original.copy(hour = hour) }
        }
        assertEquals(TimeOfDay(8, 15), original)
    }

    @Test
    fun copyRejectsInvalidMinutes() {
        val original = TimeOfDay(8, 15)
        for (minute in listOf(-1, 60, Int.MIN_VALUE, Int.MAX_VALUE)) {
            assertInvalid("copy(minute=$minute)") { original.copy(minute = minute) }
        }
        assertEquals(TimeOfDay(8, 15), original)
    }

    private fun assertInvalid(input: String, block: () -> Unit) {
        assertThrows(IllegalArgumentException::class.java, { block() }, "$input should throw IllegalArgumentException")
    }
}
