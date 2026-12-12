package com.fortv.player.data

import java.text.Normalizer
import kotlin.math.min

object CatalogUtils {

    private val BRACKET_TAG_REGEX = Regex("[\\[\\(]([^\\]\\)]*)[\\]\\)]")
    private val PREFIX_REGEX = Regex("^([A-Za-z0-9]{1,6}\\s*[|:\\-]\\s*)+")
    private val QUALITY_LANG_WORDS = setOf(
        "lat", "latino", "sub", "subtitulada", "subtitulado", "cast", "castellano",
        "esp", "espanol", "es", "ing", "eng", "en", "dual", "trial",
        "4k", "uhd", "fhd", "hd", "sd", "cam", "ts", "hdr", "1080p", "720p", "2160p",
        "bluray", "webdl", "web-dl", "x264", "x265", "hevc", "h264", "h265"
    )
    private val TRAILING_TAG_REGEX = Regex(
        "\\b(lat|latino|sub|subtitulada|subtitulado|cast|castellano|esp|dual|4k|uhd|fhd|hd|sd|1080p|720p|2160p|cam|hdr|hevc|x264|x265)\\b",
        RegexOption.IGNORE_CASE
    )
    private val NON_ALNUM_REGEX = Regex("[^a-z0-9\\s]")
    private val MULTI_SPACE_REGEX = Regex("\\s+")

    private val BILINGUAL_ALIASES: List<Set<String>> = listOf(
        setOf("spider man", "spiderman", "hombre arana"),
        setOf("star wars", "guerra de las galaxias"),
        setOf("lord of the rings", "senor de los anillos"),
        setOf("fast and furious", "fast furious", "rapidos y furiosos", "a todo gas"),
        setOf("avengers", "vengadores"),
        setOf("dark knight", "caballero de la noche", "batman"),
        setOf("die hard", "duro de matar", "jungla de cristal"),
        setOf("back to the future", "volver al futuro", "regreso al futuro"),
        setOf("home alone", "mi pobre angelito", "solo en casa"),
        setOf("lion king", "rey leon"),
        setOf("finding nemo", "buscando a nemo"),
        setOf("inside out", "intensamente", "del reves"),
        setOf("ice age", "era de hielo"),
        setOf("toy story", "historia de juguetes"),
        setOf("pirates of the caribbean", "piratas del caribe"),
        setOf("jurassic park", "parque jurasico"),
        setOf("jurassic world", "mundo jurasico"),
        setOf("planet of the apes", "planeta de los simios"),
        setOf("mission impossible", "mision imposible"),
        setOf("guardians of the galaxy", "guardianes de la galaxia"),
        setOf("iron man", "hombre de hierro"),
        setOf("captain america", "capitan america"),
        setOf("wonder woman", "mujer maravilla"),
        setOf("joker", "guason"),
        setOf("addams family", "locos addams", "familia addams"),
        setOf("ghostbusters", "cazafantasmas"),
        setOf("the matrix", "matrix"),
        setOf("terminator", "terminador"),
        setOf("predator", "depredador"),
        setOf("frozen", "una aventura congelada"),
        setOf("despicable me", "mi villano favorito"),
        setOf("the godfather", "el padrino", "padrino"),
        setOf("pulp fiction", "tiempos violentos"),
        setOf("shawshank redemption", "suenos de libertad", "cadena perpetua"),
        setOf("the hangover", "que paso ayer", "resacon en las vegas"),
        setOf("superbad", "supercool"),
        setOf("mean girls", "chicas pesadas"),
        setOf("the notebook", "diario de una pasion"),
        setOf("eternal sunshine", "eterno resplandor")
    )

    fun normalizeText(input: String): String {
        val decomposed = Normalizer.normalize(input.lowercase(), Normalizer.Form.NFD)
        val noAccents = decomposed.replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
        return noAccents
            .replace(NON_ALNUM_REGEX, " ")
            .replace(MULTI_SPACE_REGEX, " ")
            .trim()
    }

    fun cleanMovieTitle(rawName: String): String {
        var name = rawName.trim()
        name = name.replace(PREFIX_REGEX, "")
        name = BRACKET_TAG_REGEX.replace(name) { match ->
            val inner = match.groupValues[1].trim()
            val innerNorm = normalizeText(inner)
            val isYear = innerNorm.matches(Regex("^(19|20)\\d{2}$"))
            val words = innerNorm.split(" ").filter { it.isNotBlank() }
            val isTag = words.isNotEmpty() && words.all { it in QUALITY_LANG_WORDS }
            if (isTag && !isYear) "" else match.value
        }
        name = TRAILING_TAG_REGEX.replace(name, "")
        return name.replace(MULTI_SPACE_REGEX, " ").trim().trim('-', '|', ':', '/')
            .ifBlank { rawName.trim() }
    }

    fun extractVariantLabel(movie: VodMovie, categoryName: String?, showServer: Boolean): String {
        val tags = mutableListOf<String>()
        val prefixMatch = PREFIX_REGEX.find(movie.name.trim())
        if (prefixMatch != null) {
            val p = prefixMatch.value.trim(' ', '|', ':', '-')
            if (p.isNotBlank()) tags.add(p.uppercase())
        }
        BRACKET_TAG_REGEX.findAll(movie.name).forEach { match ->
            val inner = match.groupValues[1].trim()
            val innerNorm = normalizeText(inner)
            val isYear = innerNorm.matches(Regex("^(19|20)\\d{2}$"))
            if (!isYear && inner.isNotBlank()) {
                tags.add(inner.uppercase())
            }
        }
        TRAILING_TAG_REGEX.findAll(movie.name).forEach { match ->
            val t = match.value.uppercase()
            if (t !in tags) tags.add(t)
        }
        val catClean = categoryName?.trim()?.takeIf { it.isNotBlank() }
        val base = when {
            tags.isNotEmpty() && catClean != null -> "${tags.joinToString(" · ")} ($catClean)"
            tags.isNotEmpty() -> tags.joinToString(" · ")
            catClean != null -> "$catClean · ${movie.extension.uppercase()}"
            else -> movie.name
        }
        return if (showServer) "$base [${movie.creds.hostLabel}]" else base
    }

    fun groupMovies(movies: List<VodMovie>): List<VodGroup> {
        val grouped = LinkedHashMap<String, MutableList<VodMovie>>()
        for (movie in movies) {
            val clean = cleanMovieTitle(movie.name)
            val normKey = normalizeText(clean).ifBlank { normalizeText(movie.name) }
            val key = if (movie.tmdbId.isNotBlank() && movie.tmdbId != "0") {
                "tmdb:${movie.tmdbId}"
            } else {
                "title:$normKey"
            }
            grouped.getOrPut(key) { mutableListOf() }.add(movie)
        }

        return grouped.entries.map { (key, variants) ->
            val best = variants.firstOrNull { it.iconUrl.isNotBlank() } ?: variants.first()
            val bestRating = variants
                .map { it.rating }
                .firstOrNull { it.isNotBlank() && it != "0" }
                ?: ""
            VodGroup(
                key = key,
                displayName = cleanMovieTitle(best.name),
                iconUrl = best.iconUrl,
                rating = bestRating,
                variants = variants,
                categoryKeys = variants.map { it.categoryKey }.toSet()
            )
        }
    }

    fun matchesSearch(title: String, query: String): Boolean {
        if (query.isBlank()) return true
        val normTitle = normalizeText(title)
        val normQuery = normalizeText(query)
        if (normQuery.isBlank()) return true

        if (normTitle.contains(normQuery)) return true
        val compactTitle = normTitle.replace(" ", "")
        val compactQuery = normQuery.replace(" ", "")
        if (compactTitle.contains(compactQuery)) return true

        for (aliasSet in BILINGUAL_ALIASES) {
            val queryHitsAlias = aliasSet.any { alias ->
                normQuery.contains(alias) || (alias.contains(normQuery) && normQuery.length >= 4)
            }
            if (queryHitsAlias && aliasSet.any { alias -> normTitle.contains(alias) }) {
                return true
            }
        }

        val queryTokens = normQuery.split(" ").filter { it.length >= 3 }
        val titleTokens = normTitle.split(" ").filter { it.isNotBlank() }
        if (queryTokens.isEmpty() || titleTokens.isEmpty()) return false

        return queryTokens.all { qTok ->
            val maxDist = when {
                qTok.length >= 7 -> 2
                qTok.length >= 4 -> 1
                else -> 0
            }
            titleTokens.any { tTok ->
                tTok.contains(qTok) || (maxDist > 0 && levenshtein(qTok, tTok) <= maxDist)
            }
        }
    }

    private fun levenshtein(a: String, b: String): Int {
        if (a == b) return 0
        if (kotlin.math.abs(a.length - b.length) > 2) return 3
        val dp = IntArray(b.length + 1) { it }
        for (i in 1..a.length) {
            var prev = dp[0]
            dp[0] = i
            for (j in 1..b.length) {
                val temp = dp[j]
                dp[j] = if (a[i - 1] == b[j - 1]) {
                    prev
                } else {
                    1 + min(prev, min(dp[j], dp[j - 1]))
                }
                prev = temp
            }
        }
        return dp[b.length]
    }
}
