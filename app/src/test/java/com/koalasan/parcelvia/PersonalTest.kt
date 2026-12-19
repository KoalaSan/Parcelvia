package com.koalasan.parcelvia

import com.koalasan.parcelvia.core.datastore.Greeting
import com.koalasan.parcelvia.core.datastore.HomeSection
import com.koalasan.parcelvia.core.datastore.Personal
import com.koalasan.parcelvia.core.db.ParcelEntity
import com.koalasan.parcelvia.data.CsvCodec
import com.koalasan.parcelvia.update.UpdateChecker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PersonalTest {
    @Test fun greetingByHour() {
        assertEquals(Greeting.MORNING, Personal.greeting(9))
        assertEquals(Greeting.AFTERNOON, Personal.greeting(15))
        assertEquals(Greeting.EVENING, Personal.greeting(22))
        assertEquals(Greeting.NIGHT, Personal.greeting(3))
    }

    @Test fun sectionOrderRoundTripAndMove() {
        val order = Personal.parseOrder("STATS,OUT")
        assertEquals(HomeSection.STATS, order.first())
        assertEquals(HomeSection.entries.size, order.size)
        val moved = Personal.move(order, 0, 1)
        assertEquals(HomeSection.OUT, moved.first())
        assertEquals(order, Personal.move(order, 0, -1))
    }

    @Test fun hiddenToggle() {
        val hidden = Personal.toggleHidden(emptySet(), HomeSection.RECENT)
        assertTrue(HomeSection.RECENT in hidden)
        assertTrue(Personal.toggleHidden(hidden, HomeSection.RECENT).isEmpty())
    }

    @Test fun carrierColorsAndReminders() {
        val colors = mapOf("correos" to 0xFF0E6B5C.toInt(), "seur" to 123)
        assertEquals(colors, Personal.parseCarrierColors(Personal.encodeCarrierColors(colors)))
        val reminders = mapOf(7L to 20000L)
        assertEquals(reminders, Personal.parseReminders(Personal.encodeReminders(reminders)))
    }

    @Test fun statsHelpers() {
        val now = System.currentTimeMillis()
        assertEquals(2, Personal.deliveredThisMonth(listOf(now, now, now - 40L * 86_400_000L), now))
        assertEquals(3.0, Personal.averageDeliveryDays(listOf(0L to 2 * 86_400_000L, 0L to 4 * 86_400_000L))!!, 0.01)
        assertNull(Personal.averageDeliveryDays(emptyList()))
        assertEquals("correos", Personal.mostUsedCarrier(listOf("seur", "correos", "correos")))
        assertEquals(1, Personal.deliveriesLast7Days(listOf(now, now - 30L * 86_400_000L), now))
        assertEquals(5L, Personal.daysInTransit(now - 5 * 86_400_000L, now))
    }

    @Test fun updateVersionCodeScheme() {
        assertEquals(200, UpdateChecker.versionCodeOf("v0.2.0-alpha"))
        assertEquals(100, UpdateChecker.versionCodeOf("v0.1.0-alpha"))
        assertEquals(10203, UpdateChecker.versionCodeOf("v1.2.3"))
        assertNull(UpdateChecker.versionCodeOf("nightly"))
        assertTrue(Personal.isQuietHour(23, 23, 8))
        assertTrue(Personal.isQuietHour(3, 23, 8))
        assertTrue(!Personal.isQuietHour(12, 23, 8))
    }

    @Test fun csvRoundTrip() {
        val parcel = ParcelEntity(name = "Caja, grande", trackingNumber = "ABC123",
            carrierId = "correos", status = "IN_TRANSIT", notes = "nota \"x\"", labels = "casa")
        val decoded = CsvCodec.decode(CsvCodec.encode(listOf(parcel)))
        assertEquals(1, decoded.size)
        assertEquals("Caja, grande", decoded[0].name)
        assertEquals("ABC123", decoded[0].trackingNumber)
        assertEquals("nota \"x\"", decoded[0].notes)
    }
}
