package com.seniorlauncher

import com.seniorlauncher.data.model.ContactValidator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class ContactValidatorTest {

    @Test
    fun `normalizePhone conserva prefijo internacional y elimina espacios`() {
        assertEquals("+34600123456", ContactValidator.normalizePhone(" +34 600-123 456 "))
        assertEquals("600123456", ContactValidator.normalizePhone("(600) 123 456"))
        assertEquals("", ContactValidator.normalizePhone("   "))
    }

    @Test
    fun `validate rechaza nombres vacios o telefonos cortos`() {
        assertNotNull(ContactValidator.validate("   ", "600123456"))
        assertNotNull(ContactValidator.validate("Ana", "12"))
        assertNull(ContactValidator.validate("Ana", "+34 600 123 456"))
        assertNull(ContactValidator.validate("Emergencias", "112"))
    }

    @Test
    fun `constantes de limites de contactos son correctas`() {
        assertEquals(8, ContactValidator.MAX_FAVORITE_CONTACTS)
        assertEquals(50, ContactValidator.MAX_SECONDARY_CONTACTS)
    }
}
