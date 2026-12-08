package `in`.satishyadav.epustak

import `in`.satishyadav.epustak.data.local.dictionary.EnglishStemmer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class EnglishStemmerTest {

    @Test
    fun `cleanToken strips surrounding punctuation`() {
        assertEquals("epustak", EnglishStemmer.cleanToken("“epustak,”"))
        assertEquals("well-read", EnglishStemmer.cleanToken("well-read!"))
    }

    @Test
    fun `candidateLemmas handles regular plurals and verb inflections`() {
        assertTrue("book" in EnglishStemmer.candidateLemmas("books"))
        assertTrue("story" in EnglishStemmer.candidateLemmas("stories"))
        assertTrue("box" in EnglishStemmer.candidateLemmas("boxes"))
        assertTrue("run" in EnglishStemmer.candidateLemmas("running"))
        assertTrue("study" in EnglishStemmer.candidateLemmas("studied"))
        assertTrue("leaf" in EnglishStemmer.candidateLemmas("leaves"))
        assertTrue("happy" in EnglishStemmer.candidateLemmas("happily"))
    }
}
