package com.fortv.player.data

object SearchUtils {
    // Normalización ultra-rápida en una sola pasada (sin Regex ni Normalizer para no trabar Android TV)
    fun normalize(input: String): String {
        val sb = StringBuilder(input.length)
        var lastWasSpace = true
        for (i in input.indices) {
            val ch = when (val c = input[i].lowercaseChar()) {
                'á', 'à', 'ä', 'â', 'ã' -> 'a'
                'é', 'è', 'ë', 'ê' -> 'e'
                'í', 'ì', 'ï', 'î' -> 'i'
                'ó', 'ò', 'ö', 'ô', 'õ' -> 'o'
                'ú', 'ù', 'ü', 'û' -> 'u'
                'ñ' -> 'n'
                'ç' -> 'c'
                else -> c
            }
            if ((ch in 'a'..'z') || (ch in '0'..'9')) {
                sb.append(ch)
                lastWasSpace = false
            } else if (!lastWasSpace) {
                sb.append(' ')
                lastWasSpace = true
            }
        }
        if (sb.isNotEmpty() && sb[sb.length - 1] == ' ') {
            sb.setLength(sb.length - 1)
        }
        return sb.toString()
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
