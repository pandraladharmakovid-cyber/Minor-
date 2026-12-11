package com.minor.app.filter

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.zip.GZIPInputStream

/**
 * Local adult-domain blocklist + crawl-trained domain ML classifier.
 * Ships 950k+ suffix-pruned crawled adult domains in a fast packed index and merges guardian custom rules.
 */
object RuleStore {
    private const val ASSET = "blocklists/adult_domains.bin"
    const val DEFAULT_BUNDLED_ESTIMATE = 950_618
    const val DEFAULT_RULES = """# Optional extra custom domains (950,000+ crawled adult domains are already active)
example-adult-site.invalid"""

    private const val FILE = "minor_dns_rules"
    private const val KEY = "domains"
    @Volatile private var baseRules: DomainRules? = null
    @Volatile private var mergedRules: DomainRules? = null
    @Volatile private var mergedCustomSnapshot: String? = null
    @Volatile private var cachedBundleCount: Int = DEFAULT_BUNDLED_ESTIMATE

    fun warmup(context: Context) {
        val app = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            runCatching {
                current(app)
                CrawlDomainClassifier.get(app)
            }
        }
    }

    fun bundledCount(@Suppress("UNUSED_PARAMETER") context: Context): Int = cachedBundleCount

    fun load(context: Context): String = loadCustom(context)

    private fun loadCustom(context: Context): String =
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).getString(KEY, "") ?: ""

    @Synchronized fun current(context: Context): DomainRules {
        val custom = loadCustom(context)
        val existing = mergedRules
        if (existing != null && custom == mergedCustomSnapshot) return existing

        return try {
            var base = baseRules
            if (base == null) {
                context.assets.open(ASSET).use { ais ->
                    GZIPInputStream(ais, 65536).use { gz ->
                        base = DomainRules.loadPreSorted(gz, "")
                        baseRules = base
                        cachedBundleCount = base!!.size()
                    }
                }
            }
            val combined = base!!.withCustom(custom)
            mergedCustomSnapshot = custom
            mergedRules = combined
            combined
        } catch (_: Exception) {
            val fallback = DomainRules.parse(if (custom.isBlank()) "pornhub.com\nxvideos.com\nxnxx.com" else custom)
            mergedCustomSnapshot = custom
            mergedRules = fallback
            fallback
        }
    }

    /** True if blocked by the 950k+ crawled domain rules, custom rules, OR the crawl-trained ML classifier. */
    fun isBlocked(context: Context, domain: String?): Boolean {
        if (domain.isNullOrBlank()) return false
        val d = domain.trim()
        if (CrawlDomainClassifier.get(context).isAllowlisted(d)) {
            // Still allow explicit guardian custom block if guardian manually added a domain
            val custom = loadCustom(context)
            return custom.isNotBlank() && runCatching { DomainRules.parse(custom).blocks(d) }.getOrDefault(false)
        }
        if (current(context).blocks(d)) return true
        return CrawlDomainClassifier.get(context).isAdultDomain(d)
    }

    @Synchronized fun save(context: Context, text: String) {
        DomainRules.parse(text) // validates the custom list before replacing it
        val saved = context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putString(KEY, text).commit()
        check(saved) { "Could not save rules" }
        mergedRules = baseRules?.withCustom(text)
        mergedCustomSnapshot = text
    }
}
