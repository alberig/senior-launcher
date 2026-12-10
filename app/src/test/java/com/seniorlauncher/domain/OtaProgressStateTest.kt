package com.seniorlauncher.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OtaProgressStateTest {

    @Test
    fun computeDownloadProgressClampsBetweenZeroAndHundred() {
        assertEquals(0, SeniorUpdateManager.computeDownloadProgress(0L, 1000L))
        assertEquals(50, SeniorUpdateManager.computeDownloadProgress(500L, 1000L))
        assertEquals(100, SeniorUpdateManager.computeDownloadProgress(1200L, 1000L))
        assertEquals(0, SeniorUpdateManager.computeDownloadProgress(500L, 0L))
    }

    @Test
    fun otaUiStateTracksVersionsProgressAndOutcome() {
        val downloading = SeniorUpdateManager.OtaUiState(
            currentVersion = "1.2",
            latestVersion = "v1.3",
            stepLabel = "Descargando actualización (45%)...",
            progress = 0.45f,
            isBusy = true
        )
        assertTrue(downloading.isBusy)
        assertEquals("1.2", downloading.currentVersion)
        assertEquals("v1.3", downloading.latestVersion)
        assertFalse(downloading.isError)
        assertFalse(downloading.isSuccess)
    }

    @Test
    fun updateGuardBlocksActiveCallsAndDaytimeAutomaticInstalls() {
        // Nunca durante una llamada
        assertFalse(SeniorUpdateManager.canInstallUpdateNow(isInActiveCall = true, currentHourOfDay = 3, isManualByCaregiver = true))
        assertFalse(SeniorUpdateManager.canInstallUpdateNow(isInActiveCall = true, currentHourOfDay = 3, isManualByCaregiver = false))
        // Automática bloqueada de 08:00 a 21:59, permitida de 22:00 a 07:59
        assertFalse(SeniorUpdateManager.canInstallUpdateNow(isInActiveCall = false, currentHourOfDay = 12, isManualByCaregiver = false))
        assertTrue(SeniorUpdateManager.canInstallUpdateNow(isInActiveCall = false, currentHourOfDay = 23, isManualByCaregiver = false))
        assertTrue(SeniorUpdateManager.canInstallUpdateNow(isInActiveCall = false, currentHourOfDay = 3, isManualByCaregiver = false))
        // Manual del cuidador permitida de día si no hay llamada
        assertTrue(SeniorUpdateManager.canInstallUpdateNow(isInActiveCall = false, currentHourOfDay = 12, isManualByCaregiver = true))
    }

    @Test
    fun verifySha256MatchesFileDigestAndRejectsMismatch() {
        val tmp = java.io.File.createTempFile("ota_hash_test", ".bin")
        try {
            tmp.writeText("senior-launcher-test-payload")
            val digest = SeniorUpdateManager.computeSha256(tmp)!!
            assertTrue(SeniorUpdateManager.verifySha256IfProvided(tmp, digest))
            assertTrue(SeniorUpdateManager.verifySha256IfProvided(tmp, null))
            assertFalse(SeniorUpdateManager.verifySha256IfProvided(tmp, "0000deadbeef"))
        } finally {
            tmp.delete()
        }
    }
}
