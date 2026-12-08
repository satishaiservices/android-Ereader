package `in`.satishyadav.epustak.domain.repository

import `in`.satishyadav.epustak.domain.model.DictionaryEntry

interface DictionaryRepository {
    suspend fun ensureReady(): Result<Unit>
    suspend fun lookup(query: String): Result<List<DictionaryEntry>>
    suspend fun suggest(prefix: String, limit: Int = 12): Result<List<String>>
}
