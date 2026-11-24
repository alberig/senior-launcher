package com.seniorlauncher

import android.app.NotificationManager
import android.media.AudioManager
import com.seniorlauncher.data.model.SeniorContact
import com.seniorlauncher.domain.CallRingerManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CallRingerManagerTest {

    private val favorites = listOf(
        SeniorContact(id = "1", name = "Hijo Alberto", phone = "+34 600 123 456"),
        SeniorContact(id = "2", name = "Hija Maria", phone = "611222333")
    )

    @Test
    fun `isFavoriteNumber reconoce numeros con y sin prefijo internacional y espacios`() {
        assertTrue(CallRingerManager.isFavoriteNumber("600123456", favorites))
        assertTrue(CallRingerManager.isFavoriteNumber("+34600123456", favorites))
        assertTrue(CallRingerManager.isFavoriteNumber("+34 611 222 333", favorites))
        assertFalse(CallRingerManager.isFavoriteNumber("911000222", favorites))
        assertFalse(CallRingerManager.isFavoriteNumber("", favorites))
    }

    @Test
    fun `contacto favorito SIEMPRE hace sonar el timbre incluso en modo silencioso o descanso`() {
        // En modo silencio (RINGER_MODE_SILENT = 0)
        val decisionSilent = CallRingerManager.shouldRing("600123456", favorites, AudioManager.RINGER_MODE_SILENT)
        assertTrue("Debe sonar aunque esté en silencio", decisionSilent.ring)
        assertTrue("Debe vibrar", decisionSilent.vibrate)
        assertTrue("Debe hacer bypass de silencio", decisionSilent.bypassSilent)

        // En modo vibración (RINGER_MODE_VIBRATE = 1)
        val decisionVibrate = CallRingerManager.shouldRing("+34611222333", favorites, AudioManager.RINGER_MODE_VIBRATE)
        assertTrue("Debe sonar", decisionVibrate.ring)
        assertTrue("Debe vibrar", decisionVibrate.vibrate)
        assertTrue("Debe hacer bypass de silencio", decisionVibrate.bypassSilent)
    }

    @Test
    fun `contacto no favorito no suena si el movil esta en silencio o vibracion`() {
        val unknownNumber = "699888777"

        // En modo silencio
        val decisionSilent = CallRingerManager.shouldRing(unknownNumber, favorites, AudioManager.RINGER_MODE_SILENT)
        assertFalse("No debe sonar en silencio", decisionSilent.ring)
        assertFalse("No debe vibrar en silencio", decisionSilent.vibrate)

        // En modo vibración
        val decisionVibrate = CallRingerManager.shouldRing(unknownNumber, favorites, AudioManager.RINGER_MODE_VIBRATE)
        assertFalse("No debe sonar en modo vibración", decisionVibrate.ring)
        assertTrue("Debe vibrar en modo vibración", decisionVibrate.vibrate)
    }

    @Test
    fun `contacto no favorito SI suena si el movil esta en sonido normal`() {
        val unknownNumber = "699888777"
        val decisionNormal = CallRingerManager.shouldRing(unknownNumber, favorites, AudioManager.RINGER_MODE_NORMAL)

        assertTrue("Debe sonar en modo normal", decisionNormal.ring)
        assertTrue("Debe vibrar en modo normal", decisionNormal.vibrate)
        assertFalse("No necesita bypass de silencio", decisionNormal.bypassSilent)
    }

    @Test
    fun `soporte DND respeta silencio para desconocidos pero permite sonar a favoritos`() {
        val unknownNumber = "699888777"
        val favoriteNumber = "600123456"

        // Desconocido con DND activo (INTERRUPTION_FILTER_PRIORITY o NONE) no debe sonar
        val decisionUnknownDnd = CallRingerManager.shouldRing(
            unknownNumber,
            favorites,
            AudioManager.RINGER_MODE_NORMAL,
            NotificationManager.INTERRUPTION_FILTER_PRIORITY
        )
        assertFalse("Desconocido en DND no debe sonar", decisionUnknownDnd.ring)
        assertFalse("Desconocido en DND no debe vibrar", decisionUnknownDnd.vibrate)

        // Favorito con DND activo SI debe sonar con bypass
        val decisionFavDnd = CallRingerManager.shouldRing(
            favoriteNumber,
            favorites,
            AudioManager.RINGER_MODE_NORMAL,
            NotificationManager.INTERRUPTION_FILTER_PRIORITY
        )
        assertTrue("Favorito en DND debe sonar", decisionFavDnd.ring)
        assertTrue("Favorito en DND debe vibrar", decisionFavDnd.vibrate)
        assertTrue("Favorito en DND debe tener bypassSilent", decisionFavDnd.bypassSilent)
    }
}
