package com.seniorlauncher.midia.domain

import com.seniorlauncher.midia.data.model.MiDiaConfig
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TelegramNoteServiceTest {

    @Test
    fun buildSendMessagePostBodyEncodesChatIdAndTextWithoutToken() {
        val body = TelegramNoteService.buildSendMessagePostBody(
            chatId = "123456",
            text = "Mamá tomó su medicina"
        )
        assertTrue(body.contains("chat_id=123456"))
        assertTrue(body.contains("text="))
        assertFalse(body.contains("bot"))
    }

    @Test
    fun sendCaregiverMessageReturnsFalseWhenNotConfigured() = runBlocking {
        val result = TelegramNoteService.sendCaregiverMessage(
            config = MiDiaConfig(telegramBotToken = "", telegramChatId = ""),
            text = "Hola"
        )
        assertFalse(result)
    }
}
