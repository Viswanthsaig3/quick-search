package com.tk.quicksearch.search.data

import android.content.Context
import android.provider.MediaStore
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.tk.quicksearch.search.files.FileSearchPolicy
import com.tk.quicksearch.search.models.FileType
import com.tk.quicksearch.search.models.SecondaryRankingSignal
import com.tk.quicksearch.search.utils.FileSearchTextNormalizer
import com.tk.quicksearch.search.utils.SearchQueryContext
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.random.Random

/** Timing only: loads the real MediaStore index and times searches. Writes speed.txt to app storage. */
@RunWith(AndroidJUnit4::class)
class FileSearchSpeedTest {
    private val words =
        ("invoice report resume aadhaar budget pan card passport salary recipe screenshot img holiday video " +
            "రాము లక్ష్మి శ్రీనివాస్ పాటలు తెలుగు హైదరాబాద్ मीरा शादी हिंदी दिल्ली दीवाली").split(" ")

    private fun queries(): List<String> {
        val r = Random(9)
        return List(300) {
            val a = words.random(r)
            when (r.nextInt(6)) {
                0 -> a.take(r.nextInt(2, 5))
                1 -> a + " " + words.random(r)
                2 -> a.dropLast(1) + "x"
                3 -> r.nextInt(100, 99999).toString()
                4 -> a.drop(1)
                else -> a
            }
        }
    }

    private fun usedKb(): Long {
        val rt = Runtime.getRuntime()
        repeat(3) { rt.gc(); System.runFinalization(); Thread.sleep(150) }
        return (rt.totalMemory() - rt.freeMemory()) / 1024
    }

    private fun median(v: List<Double>) = v.sorted()[v.size / 2]

    @Test
    fun timeSearch() {
        val context: Context = ApplicationProvider.getApplicationContext()
        val repository = FileSearchRepository(context)
        assertTrue("files permission", repository.hasPermission())
        val uri = MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL)
        val out = StringBuilder()

        val loads =
            List(6) {
                FileNameIndex.invalidate()
                val start = System.nanoTime()
                assertNotNull(FileNameIndex.get(context.contentResolver, uri, null))
                (System.nanoTime() - start) / 1e6
            }.drop(1)
        out.append("T load_ms %.1f\n".format(median(loads)))

        FileNameIndex.invalidate()
        val before = usedKb()
        val index = FileNameIndex.get(context.contentResolver, uri, null)!!
        out.append("T index_kb ${usedKb() - before}\nT files ${index.ids.size}\n")

        val filter =
            FileNameIndex.VisibilityFilter(FileType.values().toSet(), true, false, emptySet(), emptySet(), null)
        fun find(query: String): List<Long> {
            val queryContext = SearchQueryContext.fromRawQuery(query)
            return index.searchExactRankedIds(
                queryTokens = FileSearchTextNormalizer.queryTokens(queryContext.normalizedQuery),
                preparedFileQuery = FileSearchPolicy.prepareQuery(queryContext),
                filter = filter,
                nicknamesById = emptyMap(),
                recentFileScoresById = emptyMap(),
                fileOpenCountsById = emptyMap(),
                secondaryRankingSignal = SecondaryRankingSignal.NONE,
                prefetchLimit = 100,
            )
        }
        val queries = queries().filter { it.length >= 2 }
        repeat(3) { queries.forEach(::find) }
        val fullScans = ArrayList<Double>()
        val all = ArrayList<Double>()
        for (query in queries) {
            val time = median(List(5) { val s = System.nanoTime(); find(query); (System.nanoTime() - s) / 1e3 })
            val ids = find(query)
            all += time
            if (ids.size < 100) fullScans += time
            out.append("R $query|${ids.size}|${ids.joinToString(",").hashCode()}\n")
        }
        out.append("T search_us_median %.0f\nT search_us_mean %.0f\nT search_us_max %.0f\n".format(median(all), all.average(), all.max()))
        out.append("T fullscan_us_median %.0f\nT fullscans ${fullScans.size}\n".format(median(fullScans)))

        // Search plus reading the matched rows from MediaStore, as the results list needs them.
        val whole =
            queries.take(60).map { query ->
                FileSearchRepository.releaseMemoryCaches()
                val s = System.nanoTime()
                repository.hydrateFilesByIds(find(query).take(33))
                (System.nanoTime() - s) / 1e3
            }
        out.append("T search_and_read_rows_us_median %.0f\n".format(median(whole)))
        context.getExternalFilesDir(null)!!.resolve("speed.txt").writeText(out.toString())
    }
}
