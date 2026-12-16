package com.fortv.player.data

import android.content.Context
import android.util.JsonReader
import android.util.JsonWriter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStreamReader
import java.io.OutputStreamWriter

data class CachedCatalog(
    val timestampMs: Long,
    val vodCategories: List<CategoryItem>,
    val vodMovies: List<VodMovie>,
    val seriesCategories: List<CategoryItem>,
    val seriesList: List<SeriesItem>,
    val liveCategories: List<CategoryItem>,
    val liveChannels: List<LiveChannel>
)

object CatalogCache {
    private const val FILE_NAME = "sabri_catalog_cache_v1.json"

    fun clear(context: Context) {
        runCatching { File(context.filesDir, FILE_NAME).delete() }
    }

    suspend fun save(
        context: Context,
        vodCats: List<CategoryItem>,
        vodMovies: List<VodMovie>,
        seriesCats: List<CategoryItem>,
        seriesList: List<SeriesItem>,
        liveCats: List<CategoryItem>,
        liveChannels: List<LiveChannel>
    ) = withContext(Dispatchers.IO) {
        if (vodMovies.isEmpty() && seriesList.isEmpty() && liveChannels.isEmpty()) return@withContext
        val tmp = File(context.filesDir, "$FILE_NAME.tmp")
        val target = File(context.filesDir, FILE_NAME)
        runCatching {
            JsonWriter(BufferedWriter(OutputStreamWriter(FileOutputStream(tmp), "UTF-8"))).use { w ->
                w.beginObject()
                w.name("ts").value(System.currentTimeMillis())
                w.name("vc"); writeCats(w, vodCats)
                w.name("sc"); writeCats(w, seriesCats)
                w.name("lc"); writeCats(w, liveCats)
                w.name("vm"); writeMovies(w, vodMovies)
                w.name("sl"); writeSeries(w, seriesList)
                w.name("ch"); writeChannels(w, liveChannels)
                w.endObject()
            }
            if (target.exists()) target.delete()
            tmp.renameTo(target)
        }.onFailure {
            runCatching { tmp.delete() }
        }
    }

    suspend fun load(context: Context, servers: List<XtreamCredentials>): CachedCatalog? = withContext(Dispatchers.IO) {
        val file = File(context.filesDir, FILE_NAME)
        if (!file.exists()) return@withContext null
        val credsById = servers.associateBy { it.id }
        if (credsById.isEmpty()) return@withContext null

        return@withContext runCatching {
            var ts = 0L
            var vc = emptyList<CategoryItem>()
            var sc = emptyList<CategoryItem>()
            var lc = emptyList<CategoryItem>()
            var vm = emptyList<VodMovie>()
            var sl = emptyList<SeriesItem>()
            var ch = emptyList<LiveChannel>()

            JsonReader(BufferedReader(InputStreamReader(FileInputStream(file), "UTF-8"))).use { r ->
                r.beginObject()
                while (r.hasNext()) {
                    when (r.nextName()) {
                        "ts" -> ts = r.nextLong()
                        "vc" -> vc = readCats(r)
                        "sc" -> sc = readCats(r)
                        "lc" -> lc = readCats(r)
                        "vm" -> vm = readMovies(r, credsById)
                        "sl" -> sl = readSeries(r, credsById)
                        "ch" -> ch = readChannels(r, credsById)
                        else -> r.skipValue()
                    }
                }
                r.endObject()
            }
            if (vm.isEmpty() && sl.isEmpty() && ch.isEmpty()) null
            else CachedCatalog(ts, vc, vm, sc, sl, lc, ch)
        }.getOrNull()
    }

    private fun writeCats(w: JsonWriter, list: List<CategoryItem>) {
        w.beginArray()
        for (c in list) {
            w.beginObject()
            w.name("i").value(c.id)
            w.name("n").value(c.name)
            w.name("s").value(c.serverId)
            w.endObject()
        }
        w.endArray()
    }

    private fun readCats(r: JsonReader): List<CategoryItem> {
        val list = ArrayList<CategoryItem>()
        r.beginArray()
        while (r.hasNext()) {
            var id = ""; var name = ""; var sid = ""
            r.beginObject()
            while (r.hasNext()) {
                when (r.nextName()) {
                    "i" -> id = r.nextString()
                    "n" -> name = r.nextString()
                    "s" -> sid = r.nextString()
                    else -> r.skipValue()
                }
            }
            r.endObject()
            if (id.isNotBlank()) list.add(CategoryItem(id, name, sid))
        }
        r.endArray()
        return list
    }

    private fun writeMovies(w: JsonWriter, list: List<VodMovie>) {
        w.beginArray()
        for (m in list) {
            w.beginObject()
            w.name("id").value(m.streamId)
            w.name("n").value(m.name)
            w.name("ic").value(m.iconUrl)
            w.name("ci").value(m.categoryId)
            w.name("rt").value(m.rating)
            w.name("ex").value(m.extension)
            w.name("cr").value(m.creds.id)
            w.name("ad").value(m.added)
            w.name("rv").value(m.ratingValue)
            w.name("sn").value(m.searchNorm)
            w.name("sc").value(m.searchCompact)
            w.name("mk").value(m.mergedCategoryKey)
            w.name("tr").value(m.tmdbRank)
            w.name("tR").value(m.tmdbRating)
            w.name("tv").value(m.tmdbRatingValue)
            w.name("ak")
            w.beginArray()
            m.allCategoryKeys.forEach { w.value(it) }
            w.endArray()
            if (m.altSources.size > 1) {
                w.name("al")
                w.beginArray()
                for (a in m.altSources) {
                    w.beginObject()
                    w.name("id").value(a.streamId)
                    w.name("n").value(a.name)
                    w.name("ex").value(a.extension)
                    w.name("cr").value(a.creds.id)
                    w.endObject()
                }
                w.endArray()
            }
            w.endObject()
        }
        w.endArray()
    }

    private fun readMovies(r: JsonReader, credsById: Map<String, XtreamCredentials>): List<VodMovie> {
        val list = ArrayList<VodMovie>()
        r.beginArray()
        while (r.hasNext()) {
            var id = 0; var name = ""; var icon = ""; var catId = ""; var rating = ""; var ext = "mp4"
            var cid = ""; var added = 0L; var rVal = 0.0; var sn = ""; var sc = ""; var mk = ""
            var tr = Int.MAX_VALUE; var tR = ""; var tv = 0.0
            val ak = HashSet<String>()
            val alts = ArrayList<VodMovie>()
            r.beginObject()
            while (r.hasNext()) {
                when (r.nextName()) {
                    "id" -> id = r.nextInt()
                    "n" -> name = r.nextString()
                    "ic" -> icon = r.nextString()
                    "ci" -> catId = r.nextString()
                    "rt" -> rating = r.nextString()
                    "ex" -> ext = r.nextString()
                    "cr" -> cid = r.nextString()
                    "ad" -> added = r.nextLong()
                    "rv" -> rVal = r.nextDouble()
                    "sn" -> sn = r.nextString()
                    "sc" -> sc = r.nextString()
                    "mk" -> mk = r.nextString()
                    "tr" -> tr = r.nextInt()
                    "tR" -> tR = r.nextString()
                    "tv" -> tv = r.nextDouble()
                    "ak" -> {
                        r.beginArray()
                        while (r.hasNext()) ak.add(r.nextString())
                        r.endArray()
                    }
                    "al" -> {
                        r.beginArray()
                        while (r.hasNext()) {
                            var aid = 0; var aname = ""; var aext = "mp4"; var acid = ""
                            r.beginObject()
                            while (r.hasNext()) {
                                when (r.nextName()) {
                                    "id" -> aid = r.nextInt()
                                    "n" -> aname = r.nextString()
                                    "ex" -> aext = r.nextString()
                                    "cr" -> acid = r.nextString()
                                    else -> r.skipValue()
                                }
                            }
                            r.endObject()
                            credsById[acid]?.let { ac ->
                                alts.add(VodMovie(aid, aname, icon, catId, rating, aext, ac))
                            }
                        }
                        r.endArray()
                    }
                    else -> r.skipValue()
                }
            }
            r.endObject()
            val c = credsById[cid] ?: continue
            list.add(
                VodMovie(
                    streamId = id, name = name, iconUrl = icon, categoryId = catId,
                    rating = rating, extension = ext, creds = c, added = added,
                    ratingValue = rVal, searchNorm = sn, searchCompact = sc,
                    mergedCategoryKey = mk, allCategoryKeys = ak, altSources = alts,
                    tmdbRank = tr, tmdbRating = tR, tmdbRatingValue = tv
                )
            )
        }
        r.endArray()
        return list
    }

    private fun writeSeries(w: JsonWriter, list: List<SeriesItem>) {
        w.beginArray()
        for (s in list) {
            w.beginObject()
            w.name("id").value(s.seriesId)
            w.name("n").value(s.name)
            w.name("cv").value(s.coverUrl)
            w.name("ci").value(s.categoryId)
            w.name("rt").value(s.rating)
            w.name("pl").value(s.plot)
            w.name("gn").value(s.genre)
            w.name("rd").value(s.releaseDate)
            w.name("cr").value(s.creds.id)
            w.name("lm").value(s.lastModified)
            w.name("rv").value(s.ratingValue)
            w.name("sn").value(s.searchNorm)
            w.name("sc").value(s.searchCompact)
            w.name("mk").value(s.mergedCategoryKey)
            w.name("tr").value(s.tmdbRank)
            w.name("tR").value(s.tmdbRating)
            w.name("tv").value(s.tmdbRatingValue)
            w.name("ak")
            w.beginArray()
            s.allCategoryKeys.forEach { w.value(it) }
            w.endArray()
            w.endObject()
        }
        w.endArray()
    }

    private fun readSeries(r: JsonReader, credsById: Map<String, XtreamCredentials>): List<SeriesItem> {
        val list = ArrayList<SeriesItem>()
        r.beginArray()
        while (r.hasNext()) {
            var id = 0; var name = ""; var cover = ""; var catId = ""; var rating = ""
            var plot = ""; var genre = ""; var rel = ""; var cid = ""; var lm = 0L; var rVal = 0.0
            var sn = ""; var sc = ""; var mk = ""; var tr = Int.MAX_VALUE; var tR = ""; var tv = 0.0
            val ak = HashSet<String>()
            r.beginObject()
            while (r.hasNext()) {
                when (r.nextName()) {
                    "id" -> id = r.nextInt()
                    "n" -> name = r.nextString()
                    "cv" -> cover = r.nextString()
                    "ci" -> catId = r.nextString()
                    "rt" -> rating = r.nextString()
                    "pl" -> plot = r.nextString()
                    "gn" -> genre = r.nextString()
                    "rd" -> rel = r.nextString()
                    "cr" -> cid = r.nextString()
                    "lm" -> lm = r.nextLong()
                    "rv" -> rVal = r.nextDouble()
                    "sn" -> sn = r.nextString()
                    "sc" -> sc = r.nextString()
                    "mk" -> mk = r.nextString()
                    "tr" -> tr = r.nextInt()
                    "tR" -> tR = r.nextString()
                    "tv" -> tv = r.nextDouble()
                    "ak" -> {
                        r.beginArray()
                        while (r.hasNext()) ak.add(r.nextString())
                        r.endArray()
                    }
                    else -> r.skipValue()
                }
            }
            r.endObject()
            val c = credsById[cid] ?: continue
            list.add(
                SeriesItem(
                    seriesId = id, name = name, coverUrl = cover, categoryId = catId,
                    rating = rating, plot = plot, genre = genre, releaseDate = rel,
                    creds = c, lastModified = lm, ratingValue = rVal,
                    searchNorm = sn, searchCompact = sc, mergedCategoryKey = mk,
                    allCategoryKeys = ak, tmdbRank = tr, tmdbRating = tR, tmdbRatingValue = tv
                )
            )
        }
        r.endArray()
        return list
    }

    private fun writeChannels(w: JsonWriter, list: List<LiveChannel>) {
        w.beginArray()
        for (c in list) {
            w.beginObject()
            w.name("id").value(c.streamId)
            w.name("n").value(c.name)
            w.name("ic").value(c.iconUrl)
            w.name("ci").value(c.categoryId)
            w.name("cr").value(c.creds.id)
            w.name("sn").value(c.searchNorm)
            w.name("sc").value(c.searchCompact)
            w.name("mk").value(c.mergedCategoryKey)
            w.endObject()
        }
        w.endArray()
    }

    private fun readChannels(r: JsonReader, credsById: Map<String, XtreamCredentials>): List<LiveChannel> {
        val list = ArrayList<LiveChannel>()
        r.beginArray()
        while (r.hasNext()) {
            var id = 0; var name = ""; var icon = ""; var catId = ""; var cid = ""
            var sn = ""; var sc = ""; var mk = ""
            r.beginObject()
            while (r.hasNext()) {
                when (r.nextName()) {
                    "id" -> id = r.nextInt()
                    "n" -> name = r.nextString()
                    "ic" -> icon = r.nextString()
                    "ci" -> catId = r.nextString()
                    "cr" -> cid = r.nextString()
                    "sn" -> sn = r.nextString()
                    "sc" -> sc = r.nextString()
                    "mk" -> mk = r.nextString()
                    else -> r.skipValue()
                }
            }
            r.endObject()
            val c = credsById[cid] ?: continue
            list.add(LiveChannel(id, name, icon, catId, c, sn, sc, mk))
        }
        r.endArray()
        return list
    }
}
