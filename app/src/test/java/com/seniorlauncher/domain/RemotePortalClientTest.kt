package com.seniorlauncher.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class RemotePortalClientTest {

    @Test
    fun parseConfigEnvelopeRespectsRevisionMonotonicity() {
        val body = """{"revision": 4, "config": {"emergencyNumber": "112"}}"""
        assertNull(RemotePortalClient.parseConfigEnvelopeIfNewer(body, localRevision = 4L))
        val newer = RemotePortalClient.parseConfigEnvelopeIfNewer(body, localRevision = 3L)
        assertNotNull(newer)
        assertEquals(4L, newer!!.revision)
    }

    @Test
    fun parseWhatsAppMessagesHandlesMultimediaTypesAndUrls() {
        val body = """
            {
              "messages": [
                {"id": "1", "fromMe": false, "senderName": "Alberto", "type": "image", "text": "Mira a Bruno", "mediaUrl": "/api/v1/whatsapp/media/img1", "timestamp": 1000},
                {"id": "2", "fromMe": false, "senderName": "Alberto", "type": "audio", "text": "", "mediaUrl": "/api/v1/whatsapp/media/aud1", "timestamp": 2000},
                {"id": "3", "fromMe": false, "senderName": "Alberto", "type": "video", "text": "", "mediaUrl": "/api/v1/whatsapp/media/vid1", "timestamp": 3000}
              ]
            }
        """.trimIndent()
        val msgs = RemotePortalClient.parseWhatsAppMessages(body, "https://portal.patunet.eu")
        assertEquals(3, msgs.size)
        assertEquals(HomelabMediaType.IMAGE, msgs[0].type)
        assertEquals("https://portal.patunet.eu/api/v1/whatsapp/media/img1", msgs[0].mediaUrl)
        assertEquals(HomelabMediaType.AUDIO, msgs[1].type)
        assertEquals(HomelabMediaType.VIDEO, msgs[2].type)
    }

    @Test
    fun buildHeartbeatPayloadIncludesBatteryNetworkAndModel() {
        val payload = RemotePortalClient.buildHeartbeatPayload(
            appVersion = "1.3",
            appVersionCode = 4,
            batteryPercent = 76,
            isCharging = true,
            networkType = "Wi-Fi",
            deviceModel = "SM-A125F",
            androidVersion = "Android 12",
            isDeviceOwner = false
        )
        assertEquals(true, payload.contains("\"batteryPercent\":76"))
        assertEquals(true, payload.contains("\"isCharging\":true"))
        assertEquals(true, payload.contains("\"networkType\":\"Wi-Fi\""))
        assertEquals(true, payload.contains("\"deviceModel\":\"SM-A125F\""))
    }
}
