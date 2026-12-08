package `in`.satishyadav.epustak.data.local.dictionary

/**
 * Lightweight, zero-dependency English inflection normalizer used as a fallback
 * when an inflected surface word isn't directly listed in irregular *.exc entries.
 */
object EnglishStemmer {

    fun cleanToken(raw: String): String =
        raw.trim().trim { !it.isLetterOrDigit() && it != '-' && it != '\'' }

    fun candidateLemmas(word: String): List<String> {
        val w = cleanToken(word).lowercase()
        if (w.length < 3) return listOf(w)
        val candidates = linkedSetOf<String>()

        if (w.endsWith("'s") || w.endsWith("’s")) {
            candidates += w.dropLast(2)
        }
        if (w.endsWith("ies") && w.length > 4) {
            candidates += w.dropLast(3) + "y"
        }
        if (w.endsWith("ves") && w.length > 4) {
            candidates += w.dropLast(3) + "f"
            candidates += w.dropLast(3) + "fe"
        }
        if ((w.endsWith("ches") || w.endsWith("shes") || w.endsWith("xes") || w.endsWith("zes") || w.endsWith("sses")) && w.length > 4) {
            candidates += w.dropLast(2)
        }
        if (w.endsWith("s") && !w.endsWith("ss") && w.length > 3) {
            candidates += w.dropLast(1)
        }
        if (w.endsWith("ied") && w.length > 4) {
            candidates += w.dropLast(3) + "y"
        }
        if (w.endsWith("ed") && w.length > 4) {
            val stem = w.dropLast(2)
            candidates += stem
            candidates += "${stem}e"
            if (stem.length >= 2 && stem.last() == stem[stem.length - 2]) {
                candidates += stem.dropLast(1)
            }
        }
        if (w.endsWith("ing") && w.length > 5) {
            val stem = w.dropLast(3)
            candidates += stem
            candidates += "${stem}e"
            if (stem.length >= 2 && stem.last() == stem[stem.length - 2]) {
                candidates += stem.dropLast(1)
            }
        }
        if (w.endsWith("ily") && w.length > 4) {
            candidates += w.dropLast(3) + "y"
        }
        if (w.endsWith("ly") && w.length > 4) {
            candidates += w.dropLast(2)
        }
        if (w.endsWith("ier") && w.length > 4) {
            candidates += w.dropLast(3) + "y"
        }
        if (w.endsWith("er") && w.length > 4) {
            val stem = w.dropLast(2)
            candidates += stem
            candidates += "${stem}e"
        }
        if (w.endsWith("iest") && w.length > 5) {
            candidates += w.dropLast(4) + "y"
        }
        if (w.endsWith("est") && w.length > 5) {
            val stem = w.dropLast(3)
            candidates += stem
            candidates += "${stem}e"
        }

        return candidates.filter { it.isNotBlank() && it != w }
    }
}
