package com.fortv.player.data

object SearchUtils {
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

object CategoryNormalizer {
    private val prefixTags = Regex("^(\\|[^|]+\\||\\[[^\\]]+\\]|\\([^)]+\\))\\s*")
    private val allowedChars = Regex("[^\\p{L}\\p{N}\\s&+.:-]")
    private val multiSpace = Regex("\\s+")
    private val yearRegex = Regex("\\b(20\\d{2})\\b")

    fun cleanDisplayName(raw: String): String {
        var s = raw.trim()
        // Strip leading [TAG] or |TAG| prefixes
        for (i in 0..2) {
            s = prefixTags.replace(s, "").trim()
        }
        // Strip emojis/symbols (stars, crosses, Xs, bullets)
        s = allowedChars.replace(s, " ")
        s = multiSpace.replace(s, " ").trim()
        // Fix common typo
        s = s.replace("Comedía", "Comedia").replace("comedía", "comedia")
        return s.ifBlank { raw.trim() }
    }

    private val qualityTags = Regex("\\b(4k|uhd|fhd|hd|sd|cam|hdcam|ts|hdts|lat|latino|sub|subtitulada|cast|castellano|esp|dual|multi|1080p|720p)\\b")
    private val anyYearRegex = Regex("\\b(19\\d{2}|20\\d{2})\\b")

    fun tmdbMatchKey(rawTitle: String): String {
        val base = titleGroupKey(rawTitle)
        val noYear = anyYearRegex.replace(base, " ").replace(multiSpace, " ").trim()
        return noYear.ifBlank { base }
    }

    fun titleGroupKey(rawTitle: String): String {
        val norm = SearchUtils.normalize(rawTitle)
        val stripped = qualityTags.replace(norm, " ").replace(multiSpace, " ").trim()
        return stripped.ifBlank { norm }
    }

    fun isLowQuality(rawTitle: String): Boolean {
        val norm = SearchUtils.normalize(rawTitle)
        return norm.contains(" cam") || norm.contains("hdcam") || norm.contains("hdts")
    }

    fun mergedKey(cleanName: String): String {
        return "merged_" + SearchUtils.normalize(cleanName)
    }

    fun sortPriority(cleanName: String): Pair<Int, String> {
        val norm = SearchUtils.normalize(cleanName)
        val year = yearRegex.find(norm)?.groupValues?.get(1)?.toIntOrNull()
        return when {
            norm.contains("adulto") || norm.contains("hentai") || norm.contains("xxx") ->
                Pair(6000, norm)
            norm.startsWith("estreno") ->
                Pair(100 + (3000 - (year ?: 2026)), norm)
            (norm.startsWith("pelicula") || norm.startsWith("cine") || norm.startsWith("series")) && year != null ->
                Pair(200 + (3000 - year), norm)
            listOf("netflix", "disney", "hbo", "amazon", "prime", "apple", "paramount", "star plus", "starz", "hulu", "fox", "marvel", "dc").any { norm.contains(it) } ->
                Pair(1000, norm)
            listOf("accion", "aventura", "ciencia ficcion", "crimen", "suspenso", "terror", "comedia", "drama", "romance", "infantiles", "anime", "documentales", "conciertos", "western", "clasicos", "retro", "policiales").any { norm.contains(it) } ->
                Pair(2000, norm)
            norm.startsWith("saga ") ->
                Pair(4000, norm)
            else ->
                Pair(3000, norm)
        }
    }
}
