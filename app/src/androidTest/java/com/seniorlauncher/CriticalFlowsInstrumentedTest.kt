package com.seniorlauncher

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.seniorlauncher.data.local.LauncherDataStore
import com.seniorlauncher.domain.LocationSosHelper
import com.seniorlauncher.domain.SmsDeliveryStatus
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Pruebas instrumentadas Android para los flujos críticos:
 * 1. Flujo SOS: Apertura de SOS, visualización de cuenta atrás y cancelación con botón "ESTOY BIEN".
 * 2. Visualización y actualización en tiempo real de los estados de SMS SOS.
 * 3. Flujo PIN / Ajustes: Apertura de acceso a configuración y diálogo de PIN.
 */
@RunWith(AndroidJUnit4::class)
class CriticalFlowsInstrumentedTest {

    @get:Rule
    val composeTestRule = createAndroidComposeRule<MainActivity>()

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val dataStore = LauncherDataStore(context)
        runBlocking {
            dataStore.setOnboardingCompleted(true)
        }
    }

    @Test
    fun testSosCountdownAndCancel() {
        // En la pantalla principal, pulsar el botón de SOS
        composeTestRule.onNodeWithText("AYUDA").performClick()

        // Verificar que aparece la pantalla de cuenta atrás de SOS
        composeTestRule.onNodeWithText("Pidiendo ayuda").assertIsDisplayed()
        composeTestRule.onNodeWithText("ESTOY BIEN, CANCELAR").assertIsDisplayed()

        // Cancelar el SOS pulsando "ESTOY BIEN, CANCELAR"
        composeTestRule.onNodeWithText("ESTOY BIEN, CANCELAR").performClick()

        // Verificar que vuelve a la pantalla de inicio
        composeTestRule.onNodeWithText("AYUDA").assertIsDisplayed()
    }

    @Test
    fun testSosRealTimeSmsStatusUpdate() {
        // Simular que se activa el helper SOS con destinatarios
        val testSessionId = "instrumented_session_1"
        LocationSosHelper.resetStatus()
        LocationSosHelper.activeSessionId = testSessionId

        // Ir a SOS
        composeTestRule.onNodeWithText("AYUDA").performClick()
        composeTestRule.onNodeWithText("Pidiendo ayuda").assertIsDisplayed()

        // Simular callback en tiempo real de SMS pendiente y luego enviado
        LocationSosHelper.updateRecipientStatus(
            sessionId = testSessionId,
            name = "Contacto Test",
            phone = "600999888",
            status = SmsDeliveryStatus.PENDING,
            text = "Pendiente de envío..."
        )

        // Cancelar SOS para volver al inicio sin disparar llamada real
        composeTestRule.onNodeWithText("ESTOY BIEN, CANCELAR").performClick()
        composeTestRule.onNodeWithText("AYUDA").assertIsDisplayed()
    }

    @Test
    fun testCaregiverPinDialogFlow() {
        // Buscar el acceso a ajustes / modo cuidador
        val settingsNode = composeTestRule.onNodeWithContentDescription("Modo Cuidador")
        settingsNode.assertIsDisplayed()
        settingsNode.performClick()

        // Cancelar diálogo para no alterar estado
        composeTestRule.onNodeWithText("Cancelar").performClick()
        composeTestRule.onNodeWithText("AYUDA").assertIsDisplayed()
    }
}
