package com.minor.app.ai

import android.content.Context
import android.util.Log
import com.minor.app.domain.model.WordHit
import org.json.JSONObject
import java.util.Locale

/**
 * Crawl-trained multilingual sexual, NSFW hashtag, search-query & profanity detector
 * covering YouTube, Instagram, browsers, and chat apps (English, Hindi, Telugu, Tamil, Kannada, Malayalam,
 * Bengali, Marathi, Gujarati, Punjabi, Urdu, Odia, Assamese, Nepali — native script + romanized).
 */
class ProfanityDetector(context: Context) {
    private val matcher: TextMatcher?
    val entryCount: Int
    val isAvailable: Boolean get() = matcher != null

    init {
        var count = 0
        matcher = try {
            val json = context.assets.open("wordlists/profanity_db.json").bufferedReader(Charsets.UTF_8).use { it.readText() }
            val langs = JSONObject(json).getJSONObject("languages")
            val entries = mutableListOf<TextMatcher.Entry>()
            val names = langs.keys()
            while (names.hasNext()) {
                val lang = names.next()
                val arr = langs.getJSONArray(lang)
                for (i in 0 until arr.length()) {
                    val entry = arr.getJSONObject(i)
                    val w = entry.optString("w", "").trim()
                    if (w.isEmpty() || w.length > 100) continue
                    runCatching {
                        entries.add(TextMatcher.Entry(w, lang, entry.optInt("s", 2)))
                    }
                }
            }
            count = entries.size
            TextMatcher(entries)
        } catch (e: Exception) {
            Log.e("MinorText", "Dictionary unavailable", e); null
        }
        entryCount = count
    }

    fun scan(text: String): List<WordHit> = matcher?.scan(text)?.map {
        WordHit(it.matched, it.language, it.severity, it.position)
    } ?: emptyList()

    fun isUnsafe(text: String): Boolean = evaluateSocialText(text, 60)

    /**
     * Context-aware evaluation for YouTube, Instagram, and browser text:
     * - Blocks explicit sexual/profane terms immediately (severity >= 3/4)
     * - Blocks co-occurring suggestive NSFW reel/short markers (2+ severity-2 markers => cumulative >= 4)
     * - Protects legitimate school/science/medical reading (NCERT, biology, breast cancer, etc.) from false positives
     */
    fun evaluateSocialText(text: String, sensitivity: Int): Boolean {
        val hits = scan(text)
        if (hits.isEmpty()) return false
        val maxSev = hits.maxOf { it.severity }
        if (maxSev >= 5) return true

        val lower = text.lowercase(Locale.ROOT)
        val educationalContext = EDUCATIONAL_MARKERS.any { lower.contains(it) }
        if (educationalContext) {
            return maxSev >= 5
        }

        val directThreshold = if (sensitivity >= 45) 3 else 4
        if (maxSev >= directThreshold) return true

        // Co-occurrence check for suggestive YouTube Shorts / Instagram Reels captions & hashtags
        val distinctSuggestive = hits.filter { it.severity >= 2 }.distinctBy { it.word.lowercase(Locale.ROOT) }
        val cumulative = distinctSuggestive.sumOf { it.severity }
        val cooccurCutoff = if (sensitivity >= 70) 3 else 4
        return distinctSuggestive.size >= 2 && cumulative >= cooccurCutoff
    }

    private companion object {
        val EDUCATIONAL_MARKERS = listOf(
            "ncert", "cbse", "biology", "textbook", "breast cancer", "cervical cancer",
            "medical", "wikipedia", "khan academy", "science class", "reproductive system",
            // v4: protect legitimate school / health-education content from false blocks
            "sex education", "sex ed", "sexual education", "sexual health", "reproductive health",
            "puberty", "menstrual", "menstruation", "anatomy", "health class", "health education",
            "safe sex", "contraception", "std awareness", "hiv awareness"
        )
    }
}
