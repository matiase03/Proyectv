package com.fortv.player.data

import java.text.Normalizer

object SearchUtils {
    private val NON_ALNUM_REGEX = Regex("[^a-z0-9\\s]")
    private val MULTI_SPACE_REGEX = Regex("\\s+")
    private val COMBINING_MARKS_REGEX = Regex("\\p{InCombiningDiacriticalMarks}+")

    fun normalize(input: String): String {
        val decomposed = Normalizer.normalize(input.lowercase(), Normalizer.Form.NFD)
        val noAccents = decomposed.replace(COMBINING_MARKS_REGEX, "")
        return noAccents
            .replace(NON_ALNUM_REGEX, " ")
            .replace(MULTI_SPACE_REGEX, " ")
            .trim()
    }

    fun matches(
        searchNorm: String,
        searchCompact: String,
        normQuery: String,
        compactQuery: String
    ): Boolean {
        if (normQuery.isEmpty()) return true
        if (searchNorm.contains(normQuery)) return true
        if (compactQuery.length >= 3 && searchCompact.contains(compactQuery)) return true
        return false
    }
}
