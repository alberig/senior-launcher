package com.seniorlauncher.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class DeviceOwnerPolicyTest {

    @Test
    fun computeMaintenanceWindowClampsHoursAndAvoidsEmptyWindow() {
        assertEquals(120 to 300, DeviceOwnerPolicyManager.computeMaintenanceWindowMinutes(2, 5))
        assertEquals(0 to 1380, DeviceOwnerPolicyManager.computeMaintenanceWindowMinutes(-4, 99))
        assertEquals(120 to 300, DeviceOwnerPolicyManager.computeMaintenanceWindowMinutes(3, 3))
    }
}
