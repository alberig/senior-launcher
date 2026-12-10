package com.seniorlauncher.midia.domain

import com.seniorlauncher.midia.data.model.MiDiaConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class MiDiaRemoteConfigClientTest {

    @Test
    fun parsesAndAppliesRemoteConfigOnlyWhenRevisionIsNewer() {
        val local = MiDiaConfig(
            seniorName = "Isabel",
            portalBaseUrl = "https://cuidador.patunet.eu",
            portalApiKey = "secret-key",
            portalConfigRevision = 2L
        )
        val sameRevJson = """{"revision": 2, "config": {"seniorName": "Otro"}}"""
        assertNull(MiDiaRemoteConfigClient.parseRemoteConfigIfNewer(sameRevJson, local))

        val newerRevJson = """{"revision": 3, "config": {"seniorName": "Mamá Isabel", "cityName": "Valencia"}}"""
        val updated = MiDiaRemoteConfigClient.parseRemoteConfigIfNewer(newerRevJson, local)
        assertNotNull(updated)
        assertEquals("Mamá Isabel", updated!!.seniorName)
        assertEquals("Valencia", updated.cityName)
        assertEquals(3L, updated.portalConfigRevision)
        assertEquals("https://cuidador.patunet.eu", updated.portalBaseUrl)
        assertEquals("secret-key", updated.portalApiKey)
    }
}
