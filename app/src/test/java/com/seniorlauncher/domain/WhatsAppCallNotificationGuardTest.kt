package com.seniorlauncher.domain

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WhatsAppCallNotificationGuardTest {

    @Test
    fun replyActionInSpanishIsNotTreatedAsIncomingCall() {
        assertFalse(WhatsAppNotificationHelper.isCallActionTitle("Responder", hasRemoteInput = true))
        assertFalse(WhatsAppNotificationHelper.isCallActionTitle("Responder", hasRemoteInput = false))
        assertFalse(WhatsAppNotificationHelper.isCallActionTitle("Marcar como leído", hasRemoteInput = false))
    }

    @Test
    fun answerAndDeclineWithoutRemoteInputAreDetectedAsCallActions() {
        assertTrue(WhatsAppNotificationHelper.isCallActionTitle("Contestar", hasRemoteInput = false))
        assertTrue(WhatsAppNotificationHelper.isCallActionTitle("Rechazar", hasRemoteInput = false))
        assertTrue(WhatsAppNotificationHelper.isCallActionTitle("Answer", hasRemoteInput = false))
        assertTrue(WhatsAppNotificationHelper.isCallActionTitle("Decline", hasRemoteInput = false))
        assertFalse(WhatsAppNotificationHelper.isCallActionTitle("Contestar", hasRemoteInput = true))
    }
}
