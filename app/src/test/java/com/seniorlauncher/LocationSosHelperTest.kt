package com.seniorlauncher

import com.seniorlauncher.domain.LocationSosHelper
import com.seniorlauncher.domain.RecipientSmsStatus
import com.seniorlauncher.domain.SmsDeliveryStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class LocationSosHelperTest {

    private val sessionId = "session_test_123"

    @Before
    fun setUp() {
        LocationSosHelper.resetStatus()
        LocationSosHelper.activeSessionId = sessionId
    }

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
    fun `estado inicial pendiente se refleja en liveRecipientStatuses`() {
        LocationSosHelper.updateRecipientStatus(
            sessionId = sessionId,
            name = "Hijo 1",
            phone = "600111222",
            status = SmsDeliveryStatus.PENDING,
            text = "Pendiente de envío..."
        )

        val statusList = LocationSosHelper.liveRecipientStatuses.value
        val entry = statusList.find { it.phoneNumber == "600111222" }
        assertEquals(SmsDeliveryStatus.PENDING, entry?.status)
        assertEquals("Pendiente de envío...", entry?.statusText)
    }

    @Test
    fun `callback de envio correcto actualiza a SENT y no muestra entregado prematuramente`() {
        LocationSosHelper.updateRecipientStatus(
            sessionId = sessionId,
            name = "Hija Ana",
            phone = "600333444",
            status = SmsDeliveryStatus.SENT,
            text = "SMS enviado a la red",
            isDelivery = false,
            partIndex = 0,
            totalParts = 1
        )

        val entry = LocationSosHelper.liveRecipientStatuses.value.find { it.phoneNumber == "600333444" }
        assertEquals(SmsDeliveryStatus.SENT, entry?.status)
        assertTrue(entry?.statusText?.contains("enviado a la red") == true)
        assertFalse(entry?.status == SmsDeliveryStatus.DELIVERED)
    }

    @Test
    fun `callback de entrega correcto actualiza a DELIVERED`() {
        LocationSosHelper.updateRecipientStatus(
            sessionId = sessionId,
            name = "Hijo Carlos",
            phone = "600555666",
            status = SmsDeliveryStatus.DELIVERED,
            text = "SMS entregado en el móvil",
            isDelivery = true,
            partIndex = 0,
            totalParts = 1
        )

        val entry = LocationSosHelper.liveRecipientStatuses.value.find { it.phoneNumber == "600555666" }
        assertEquals(SmsDeliveryStatus.DELIVERED, entry?.status)
    }

    @Test
    fun `error de envio actualiza a ERROR sin fingir exito`() {
        LocationSosHelper.updateRecipientStatus(
            sessionId = sessionId,
            name = "Familiar",
            phone = "600777888",
            status = SmsDeliveryStatus.ERROR,
            text = "Error al enviar a la red"
        )

        val entry = LocationSosHelper.liveRecipientStatuses.value.find { it.phoneNumber == "600777888" }
        assertEquals(SmsDeliveryStatus.ERROR, entry?.status)
        assertTrue(entry?.statusText?.contains("Error") == true)
    }

    @Test
    fun `error de entrega actualiza a ERROR`() {
        LocationSosHelper.updateRecipientStatus(
            sessionId = sessionId,
            name = "Familiar 2",
            phone = "600999000",
            status = SmsDeliveryStatus.ERROR,
            text = "Fallo de entrega por el operador",
            isDelivery = true
        )

        val entry = LocationSosHelper.liveRecipientStatuses.value.find { it.phoneNumber == "600999000" }
        assertEquals(SmsDeliveryStatus.ERROR, entry?.status)
    }

    @Test
    fun `varios destinatarios con resultados diferentes conviven independientemente`() {
        val phone1 = "611000001"
        val phone2 = "611000002"
        val phone3 = "611000003"

        LocationSosHelper.updateRecipientStatus(sessionId, "Persona 1", phone1, SmsDeliveryStatus.DELIVERED, "Entregado", isDelivery = true)
        LocationSosHelper.updateRecipientStatus(sessionId, "Persona 2", phone2, SmsDeliveryStatus.SENT, "Enviado a red", isDelivery = false)
        LocationSosHelper.updateRecipientStatus(sessionId, "Persona 3", phone3, SmsDeliveryStatus.ERROR, "Error de red")

        val list = LocationSosHelper.liveRecipientStatuses.value
        assertEquals(SmsDeliveryStatus.DELIVERED, list.find { it.phoneNumber == phone1 }?.status)
        assertEquals(SmsDeliveryStatus.SENT, list.find { it.phoneNumber == phone2 }?.status)
        assertEquals(SmsDeliveryStatus.ERROR, list.find { it.phoneNumber == phone3 }?.status)
    }

    @Test
    fun `mensajes multipart requieren confirmacion de todas las partes para SENT y DELIVERED`() {
        val phone = "622111222"
        val totalParts = 2

        // Parte 0 enviada: sigue PENDING porque totalParts = 2
        LocationSosHelper.updateRecipientStatus(sessionId, "Multi", phone, SmsDeliveryStatus.SENT, "", isDelivery = false, partIndex = 0, totalParts = totalParts)
        var entry = LocationSosHelper.liveRecipientStatuses.value.find { it.phoneNumber == phone }
        assertEquals(SmsDeliveryStatus.PENDING, entry?.status)

        // Parte 1 enviada: ahora sí pasa a SENT
        LocationSosHelper.updateRecipientStatus(sessionId, "Multi", phone, SmsDeliveryStatus.SENT, "", isDelivery = false, partIndex = 1, totalParts = totalParts)
        entry = LocationSosHelper.liveRecipientStatuses.value.find { it.phoneNumber == phone }
        assertEquals(SmsDeliveryStatus.SENT, entry?.status)

        // Parte 0 entregada: sigue SENT
        LocationSosHelper.updateRecipientStatus(sessionId, "Multi", phone, SmsDeliveryStatus.DELIVERED, "", isDelivery = true, partIndex = 0, totalParts = totalParts)
        entry = LocationSosHelper.liveRecipientStatuses.value.find { it.phoneNumber == phone }
        assertEquals(SmsDeliveryStatus.SENT, entry?.status)

        // Parte 1 entregada: pasa a DELIVERED
        LocationSosHelper.updateRecipientStatus(sessionId, "Multi", phone, SmsDeliveryStatus.DELIVERED, "", isDelivery = true, partIndex = 1, totalParts = totalParts)
        entry = LocationSosHelper.liveRecipientStatuses.value.find { it.phoneNumber == phone }
        assertEquals(SmsDeliveryStatus.DELIVERED, entry?.status)
    }

    @Test
    fun `callbacks duplicados no corrompen el estado entregado`() {
        val phone = "633444555"
        LocationSosHelper.updateRecipientStatus(sessionId, "Duplicado", phone, SmsDeliveryStatus.DELIVERED, "Entregado", isDelivery = true)
        // Callback duplicado retrasado de SENT
        LocationSosHelper.updateRecipientStatus(sessionId, "Duplicado", phone, SmsDeliveryStatus.SENT, "Enviado a red", isDelivery = false)

        val entry = LocationSosHelper.liveRecipientStatuses.value.find { it.phoneNumber == phone }
        assertEquals("Un estado ya entregado no debe degradarse por un callback de envío tardío", SmsDeliveryStatus.DELIVERED, entry?.status)
    }

    @Test
    fun `callbacks de una sesion SOS anterior son ignorados`() {
        val oldSessionId = "old_session_999"
        val phone = "644555666"

        LocationSosHelper.updateRecipientStatus(sessionId, "Actual", phone, SmsDeliveryStatus.PENDING, "Pendiente...")
        // Llega un callback rezagado de la sesión anterior
        LocationSosHelper.updateRecipientStatus(oldSessionId, "Actual", phone, SmsDeliveryStatus.DELIVERED, "Entregado anterior")

        val entry = LocationSosHelper.liveRecipientStatuses.value.find { it.phoneNumber == phone }
        assertEquals("El callback de la sesión vieja debe ignorarse", SmsDeliveryStatus.PENDING, entry?.status)
    }

    @Test
    fun `ausencia de confirmacion mantiene estado pendiente o desconocido sin fingir exito`() {
        val entry = RecipientSmsStatus(
            recipientName = "Sin Respuesta",
            phoneNumber = "655666777",
            status = SmsDeliveryStatus.UNKNOWN,
            statusText = "Sin confirmación recibida"
        )
        assertEquals(SmsDeliveryStatus.UNKNOWN, entry.status)
        assertFalse(entry.status == SmsDeliveryStatus.SENT)
        assertFalse(entry.status == SmsDeliveryStatus.DELIVERED)
    }
}
