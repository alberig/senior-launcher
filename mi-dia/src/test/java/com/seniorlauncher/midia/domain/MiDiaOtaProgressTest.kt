package com.seniorlauncher.midia.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class MiDiaOtaProgressTest {

    @Test
    fun computeDownloadProgressHandlesValidAndUnknownLengths() {
        assertEquals(0, MiDiaUpdateManager.computeDownloadProgress(0L, 2000L))
        assertEquals(25, MiDiaUpdateManager.computeDownloadProgress(500L, 2000L))
        assertEquals(100, MiDiaUpdateManager.computeDownloadProgress(2000L, 2000L))
        assertEquals(0, MiDiaUpdateManager.computeDownloadProgress(500L, -1L))
    }
}
