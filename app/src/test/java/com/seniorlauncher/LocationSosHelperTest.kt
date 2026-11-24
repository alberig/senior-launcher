package com.seniorlauncher

import com.seniorlauncher.domain.LocationSosHelper
import com.seniorlauncher.domain.SmsDeliveryStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LocationSosHelperTest {

    @Test
    fun `isLocationValid returns false for null location`() {
        assertFalse(LocationSosHelper.isLocationValid(null))
    }

    @Test
    fun `isCoordinateValid returns false for timestamp older than 15 minutes`() {
        val now = 1000000000000L
        val oldTime = now - (16 * 60 * 1000L) // 16 min
        assertFalse(LocationSosHelper.isCoordinateValid(oldTime, 20f, true, now))
    }

    @Test
    fun `isCoordinateValid returns false for accuracy over 150 meters`() {
        val now = 1000000000000L
        val recentTime = now - (60 * 1000L) // 1 min
        assertFalse(LocationSosHelper.isCoordinateValid(recentTime, 200f, true, now))
    }

    @Test
    fun `isCoordinateValid returns true for recent accurate coordinates`() {
        val now = 1000000000000L
        val recentTime = now - (30 * 1000L) // 30 sec
        assertTrue(LocationSosHelper.isCoordinateValid(recentTime, 25f, true, now))
    }

    @Test
    fun `formatSosMessage contains google maps url with coordinates`() {
        val message = LocationSosHelper.formatSosMessage(40.4168, -3.7038, "12:30")
        assertTrue(message.contains("https://maps.google.com/?q=40.4168,-3.7038"))
        assertTrue(message.contains("12:30"))
    }

    @Test
    fun `buildSosMessage indicates GPS not available when location is null`() {
        val msgNull = LocationSosHelper.buildSosMessage(null)
        assertTrue(msgNull.contains("Ubicación GPS no disponible"))
    }

    @Test
    fun `updateRecipientStatus updates statusMap and liveRecipientStatuses correctly`() {
        LocationSosHelper.updateRecipientStatus(
            name = "Familiar",
            phone = "123456789",
            status = SmsDeliveryStatus.PENDING,
            text = "Pendiente de envío"
        )

        var statusList = LocationSosHelper.liveRecipientStatuses.value
        val pendingEntry = statusList.find { it.phoneNumber == "123456789" }
        assertEquals(SmsDeliveryStatus.PENDING, pendingEntry?.status)

        LocationSosHelper.updateRecipientStatus(
            name = "Familiar",
            phone = "123456789",
            status = SmsDeliveryStatus.DELIVERED,
            text = "Entregado con éxito"
        )

        statusList = LocationSosHelper.liveRecipientStatuses.value
        val deliveredEntry = statusList.find { it.phoneNumber == "123456789" }
        assertEquals(SmsDeliveryStatus.DELIVERED, deliveredEntry?.status)
    }
}
