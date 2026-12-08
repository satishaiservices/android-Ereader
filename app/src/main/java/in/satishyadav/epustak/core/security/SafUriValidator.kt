package `in`.satishyadav.epustak.core.security

import android.net.Uri
import java.net.URLDecoder
import java.nio.charset.StandardCharsets

sealed interface UriValidationResult {
    data class Valid(val sanitizedName: String) : UriValidationResult
    data class Invalid(val reason: String) : UriValidationResult
}

/**
 * Validates Storage Access Framework (SAF) URIs and archive entry names
 * against path traversal, Zip Slip, and non-content URI injection.
 */
object SafUriValidator {

    private val forbiddenSystemPrefixes = listOf(
        "/data/",
        "/proc/",
        "/system/",
        "/vendor/",
        "/dev/",
        "/etc/",
        "/root/"
    )

    fun validateSafUri(uri: Uri?, displayName: String? = null): UriValidationResult {
        if (uri == null) {
            return UriValidationResult.Invalid("Empty document URI.")
        }
        return validateUriComponents(
            scheme = uri.scheme,
            authority = uri.authority,
            path = uri.path,
            rawUriString = uri.toString(),
            displayName = displayName ?: uri.lastPathSegment
        )
    }

    fun validateUriComponents(
        scheme: String?,
        authority: String?,
        path: String?,
        rawUriString: String,
        displayName: String? = null
    ): UriValidationResult {
        if (!scheme.equals("content", ignoreCase = true)) {
            return UriValidationResult.Invalid("Only content:// SAF URIs are permitted.")
        }
        if (authority.isNullOrBlank()) {
            return UriValidationResult.Invalid("Missing SAF document provider authority.")
        }
        if (authority.contains('/') || authority.contains('\\') || authority.contains('@') || authority.contains("..")) {
            return UriValidationResult.Invalid("Suspicious authority in SAF URI.")
        }

        val candidates = listOfNotNull(rawUriString, path, displayName)
        for (candidate in candidates) {
            if (containsTraversalOrControlChars(candidate)) {
                return UriValidationResult.Invalid("Blocked potential path traversal in URI.")
            }
        }

        val decodedPath = decodeIteratively(path.orEmpty()).lowercase()
        if (forbiddenSystemPrefixes.any { prefix -> decodedPath.startsWith(prefix) || decodedPath.contains(prefix) }) {
            return UriValidationResult.Invalid("Blocked restricted system path reference.")
        }

        return UriValidationResult.Valid(sanitizeDisplayName(displayName))
    }

    /**
     * Prevents Zip Slip when inspecting entries inside EPUB archives.
     */
    fun isSafeArchiveEntryName(entryName: String?): Boolean {
        if (entryName.isNullOrBlank()) return false
        val decoded = decodeIteratively(entryName)
        if (decoded.any { it.code < 32 }) return false
        if (decoded.startsWith("/") || decoded.startsWith("\\")) return false
        if (decoded.contains("\\")) return false
        if (decoded.length >= 2 && decoded[1] == ':') return false

        val segments = decoded.split('/')
        return segments.none { segment -> segment == ".." || segment == "." }
    }

    fun sanitizeDisplayName(rawName: String?): String {
        if (rawName.isNullOrBlank()) return "Untitled Book"
        val leaf = decodeIteratively(rawName)
            .substringAfterLast('/')
            .substringAfterLast('\\')
            .substringAfterLast(':')
            .replace(Regex("[\\x00-\\x1F\\x7F]"), "")
            .replace("..", "")
            .trim()
        return leaf.ifBlank { "Untitled Book" }
    }

    private fun containsTraversalOrControlChars(value: String): Boolean {
        if (value.any { it.code < 32 }) return true
        val decoded = decodeIteratively(value)
        if (decoded.any { it.code < 32 }) return true

        val normalized = decoded.replace('\\', '/')
        if (normalized == ".." ||
            normalized.startsWith("../") ||
            normalized.endsWith("/..") ||
            normalized.contains("/../") ||
            normalized.contains(":../") ||
            normalized.contains("..")
        ) {
            return true
        }
        return false
    }

    private fun decodeIteratively(input: String): String {
        var current = input
        repeat(3) {
            val next = try {
                // Preserve literal '+' signs in SAF document IDs
                URLDecoder.decode(current.replace("+", "%2B"), StandardCharsets.UTF_8.name())
            } catch (_: IllegalArgumentException) {
                return current
            }
            if (next == current) return current
            current = next
        }
        return current
    }
}
