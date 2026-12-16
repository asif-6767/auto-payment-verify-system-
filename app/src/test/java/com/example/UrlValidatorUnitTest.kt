package com.example

import com.example.data.security.UrlValidationResult
import com.example.data.security.UrlValidator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class UrlValidatorUnitTest {

    @Test
    fun `rejects blank, http, and malformed urls`() {
        assertTrue(UrlValidator.validateHttpsBaseUrl("") is UrlValidationResult.Invalid)
        assertTrue(UrlValidator.validateHttpsBaseUrl("http://asifsmethod.com") is UrlValidationResult.Invalid)
        assertTrue(UrlValidator.validateHttpsBaseUrl("https://localhost") is UrlValidationResult.Invalid)
        assertTrue(UrlValidator.validateHttpsBaseUrl("not-a-url") is UrlValidationResult.Invalid)
    }

    @Test
    fun `normalizes valid https base url with trailing slash`() {
        val valid = UrlValidator.validateHttpsBaseUrl("  https://asifsmethod.com/api  ")
        assertTrue(valid is UrlValidationResult.Valid)
        assertEquals(
            "https://asifsmethod.com/api/",
            (valid as UrlValidationResult.Valid).normalizedBaseUrl
        )
    }
}
