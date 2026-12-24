package com.user.ledgerly.domain.usecase

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class EmailValidationTest {

    @Test
    fun `validateEmail rejects blank and malformed emails`() {
        assertNotNull(EmailValidation.validateEmail(""))
        assertNotNull(EmailValidation.validateEmail("   "))
        assertNotNull(EmailValidation.validateEmail("not-an-email"))
        assertNotNull(EmailValidation.validateEmail("user@domain"))
    }

    @Test
    fun `validateEmail accepts valid emails`() {
        assertNull(EmailValidation.validateEmail("arjun.mehta@gmail.com"))
        assertNull(EmailValidation.validateEmail("  user+tag@outlook.com  "))
    }

    @Test
    fun `normalizeAppPassword strips whitespace`() {
        assertEquals("abcdefghijklmnop", EmailValidation.normalizeAppPassword("abcd efgh ijkl mnop"))
    }

    @Test
    fun `validateAppPassword checks length per provider`() {
        assertNotNull(EmailValidation.validateAppPassword("", "gmail"))
        assertNotNull(EmailValidation.validateAppPassword("short", "gmail"))
        assertNull(EmailValidation.validateAppPassword("abcd efgh ijkl mnop", "gmail"))
        assertNull(EmailValidation.validateAppPassword("1234", "other"))
        assertNotNull(EmailValidation.validateAppPassword("12", "other"))
    }
}
