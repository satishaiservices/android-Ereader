package `in`.satishyadav.epustak

import `in`.satishyadav.epustak.core.security.SafUriValidator
import `in`.satishyadav.epustak.core.security.UriValidationResult
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SafUriValidatorTest {

    @Test
    fun `valid SAF content URI passes validation`() {
        val result = SafUriValidator.validateUriComponents(
            scheme = "content",
            authority = "com.android.externalstorage.documents",
            path = "/document/primary:Books/sample.epub",
            rawUriString = "content://com.android.externalstorage.documents/document/primary%3ABooks%2Fsample.epub",
            displayName = "sample.epub"
        )
        assertTrue(result is UriValidationResult.Valid)
    }

    @Test
    fun `non-content schemes are rejected`() {
        val fileResult = SafUriValidator.validateUriComponents(
            scheme = "file",
            authority = "",
            path = "/sdcard/book.epub",
            rawUriString = "file:///sdcard/book.epub"
        )
        assertTrue(fileResult is UriValidationResult.Invalid)

        val httpResult = SafUriValidator.validateUriComponents(
            scheme = "https",
            authority = "example.com",
            path = "/book.epub",
            rawUriString = "https://example.com/book.epub"
        )
        assertTrue(httpResult is UriValidationResult.Invalid)
    }

    @Test
    fun `encoded and raw path traversal attempts are blocked`() {
        val traversal = SafUriValidator.validateUriComponents(
            scheme = "content",
            authority = "com.android.externalstorage.documents",
            path = "/document/../../etc/passwd",
            rawUriString = "content://com.android.externalstorage.documents/document/%2e%2e%2f%2e%2e%2fetc%2fpasswd"
        )
        assertTrue(traversal is UriValidationResult.Invalid)

        val doubleEncoded = SafUriValidator.validateUriComponents(
            scheme = "content",
            authority = "com.android.externalstorage.documents",
            path = "/document/safe",
            rawUriString = "content://com.android.externalstorage.documents/document/%252e%252e%252fdata"
        )
        assertTrue(doubleEncoded is UriValidationResult.Invalid)
    }

    @Test
    fun `zip slip archive entry names are rejected`() {
        assertFalse(SafUriValidator.isSafeArchiveEntryName("../../etc/passwd"))
        assertFalse(SafUriValidator.isSafeArchiveEntryName("/META-INF/container.xml"))
        assertFalse(SafUriValidator.isSafeArchiveEntryName("OEBPS\\chapter1.xhtml"))
        assertTrue(SafUriValidator.isSafeArchiveEntryName("OEBPS/Text/chapter1.xhtml"))
        assertTrue(SafUriValidator.isSafeArchiveEntryName("META-INF/container.xml"))
    }
}
