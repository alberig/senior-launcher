package com.seniorlauncher

import com.seniorlauncher.data.model.AppItem
import com.seniorlauncher.domain.AppPackageManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AppFilterTest {

    @Test
    fun `filterAllowedApps devuelve solo las apps permitidas por el cuidador`() {
        val installed = listOf(
            AppItem(packageName = "com.whatsapp", label = "WhatsApp", isAllowed = false),
            AppItem(packageName = "com.instagram.android", label = "Instagram", isAllowed = false),
            AppItem(packageName = "com.android.settings", label = "Ajustes", isAllowed = false),
            AppItem(packageName = "com.google.android.youtube", label = "YouTube", isAllowed = false)
        )

        val allowed = setOf("com.whatsapp", "com.google.android.youtube")
        val filtered = AppPackageManager.filterAllowedApps(installed, allowed)

        assertEquals(2, filtered.size)
        assertEquals(listOf("com.whatsapp", "com.google.android.youtube"), filtered.map { it.packageName })
        assertTrue(filtered.all { it.isAllowed })
    }

    @Test
    fun `filterAllowedApps con conjunto vacio oculta todas las apps`() {
        val installed = listOf(
            AppItem(packageName = "com.whatsapp", label = "WhatsApp", isAllowed = true)
        )
        val filtered = AppPackageManager.filterAllowedApps(installed, emptySet())
        assertTrue(filtered.isEmpty())
    }
}
