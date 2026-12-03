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
}
