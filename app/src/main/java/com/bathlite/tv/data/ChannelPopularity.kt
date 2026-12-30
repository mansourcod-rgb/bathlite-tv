package com.bathlite.tv.data

import com.bathlite.tv.model.Channel
import com.bathlite.tv.model.ChannelStats
import java.util.Locale

enum class ChannelOrigin {
    ALL,
    ARABIC,
    FOREIGN
}

enum class SortMode {
    GLOBAL_POPULAR,
    PERSONAL_HISTORY,
    DEFAULT_ORDER
}

/**
 * A channel paired with its computed worldwide popularity metadata.
 */
data class RankedChannel(
    val channel: Channel,
    val globalRank: Int,
    val globalScore: Int,
    val isArabic: Boolean,
    val matchedBrand: GlobalRankEntry?
) {
    val tierLabelAr: String
        get() = matchedBrand?.tierLabelAr ?: when {
            globalScore >= 30 -> "بث مباشر متاح"
            else -> "قناة مفتوحة"
        }
}

/**
 * Classifies channels as Arabic or Foreign and ranks them strictly by worldwide
 * global viewership/popularity via [GlobalChannelRankings].
 *
 * Personal user watch history is only used when explicitly requested via [SortMode.PERSONAL_HISTORY].
 */
object ChannelPopularity {

    val arabCountryCodes: Set<String> = setOf(
        "DZ", "MA", "TN", "LY", "MR", "EG", "SD",
        "SA", "AE", "QA", "KW", "BH", "OM", "YE",
        "IQ", "SY", "LB", "JO", "PS", "SO", "DJ", "KM"
    )

    val categoryDisplayOrder: List<String> = listOf(
        "أخبار",
        "رياضة",
        "أفلام ومسلسلات",
        "أطفال",
        "دينية",
        "وثائقيات",
        "موسيقى",
        "منوعات",
        "الجزائر",
        "مخصصة"
    )

    private val arabicBrandKeywords = listOf(
        "al jazeera", "aljazeera", "al arabiya", "alarabiya", "al hadath", "alhadath",
        "asharq", "sky news arabia", "bbc arabic", "france 24 ar", "f24 ar", "dw ar",
        "rt ar", "trt arabi", "cgtn arabic", "al24", "ennahar", "echorouk", "el bilad",
        "elbilad", "el heddaf", "elheddaf", "samira tv", "mbc", "rotana", "spacetoon",
        "cnbc arabia", "cnbc arabiya", "iqraa", "almajd", "alresalah", "almanar",
        "almayadeen", "alghad", "alhurra", "alsharqiya", "dubai tv", "dubai sports",
        "abu dhabi", "qatar tv", "jordan tv", "palestine tv", "nile ", "dmc ",
        "cbc egypt", "alhayat", "sada el balad", "medi1", "al aoula", "nessma",
        "hannibal", "wataniya", "watania", "carthage", "hiwar", "almagharibia",
        "sahara 24", "sahara24", "quran", "makkah", "sunnah", "alkass", "al kass",
        "toyor al janah", "karameesh", "mazzika", "roya tv", "majid", "arryadia",
        "al iraqiya", "al sumaria", "lbci", "mtv lebanon", "ontime sports", "ssc "
    )

    private val explicitArabicEditionMarkers = listOf(
        "arabic", "arabiya", "arabia", "عربية", "عربي", "العربية", "بالعربية"
    )

    private val explicitForeignLanguageMarkers = listOf(
        "english", "français", "francais", "french", "español", "espanol",
        "spanish", "deutsch", "german", "russian", "italiano", "italian",
        "português", "portugues", "turkish", "farsi", "persian", "hindi", "urdu",
        "chinese", "japanese", "korean", "ukrainian", "polish", "dutch"
    )

    fun isArabic(channel: Channel): Boolean {
        val code = channel.countryCode.trim().uppercase(Locale.ROOT)
        val nameLower = channel.name.lowercase(Locale.ROOT)
        val groupLower = channel.rawGroup.lowercase(Locale.ROOT)
        val tvgLower = channel.tvgId.lowercase(Locale.ROOT)

        // 1. Explicit foreign-language editions (e.g. "Al Jazeera English", "Al Arabiya English",
        //    "France 24 French") MUST be classified as Foreign even if from an Arab country or brand.
        if (explicitForeignLanguageMarkers.any {
                nameLower.contains(it) || tvgLower.contains("@$it")
            }
        ) {
            return false
        }

        // 2. Channels explicitly written in Arabic script are Arabic.
        if (containsArabicScript(channel.name) || containsArabicScript(channel.rawGroup)) {
            return true
        }

        // 3. Explicitly labeled Arabic-language international broadcasts (e.g. "BBC Arabic", "DW Arabic").
        if (explicitArabicEditionMarkers.any {
                nameLower.contains(it) || tvgLower.contains("@arabic")
            } || groupLower.contains("arab")
        ) {
            return true
        }

        // 4. Arab League country code.
        if (code in arabCountryCodes) {
            return true
        }

        // 5. Known Arabic preset playlists.
        if (channel.sourceUrl == DefaultChannels.PRESET_AR_URL ||
            channel.sourceUrl == DefaultChannels.PRESET_DZ_URL ||
            channel.sourceUrl == DefaultChannels.PRESET_NEWS_URL
        ) {
            return true
        }

        // 6. Known pan-Arab brand keywords.
        return arabicBrandKeywords.any { nameLower.contains(it) || groupLower.contains(it) }
    }

    fun matchesOrigin(channel: Channel, origin: ChannelOrigin): Boolean {
        return when (origin) {
            ChannelOrigin.ALL -> true
            ChannelOrigin.ARABIC -> isArabic(channel)
            ChannelOrigin.FOREIGN -> !isArabic(channel)
        }
    }

    fun globalPopularityScore(channel: Channel, arabic: Boolean = isArabic(channel)): Int {
        return GlobalChannelRankings.scoreFor(channel, arabic)
    }

    /**
     * Ranks channels strictly by worldwide popularity/viewership (GlobalChannelRankings).
     * Never considers the app user's local watch history, favorites, or country.
     *
     * When [deduplicateBrands] is true, multiple streams of the same network (e.g. SD/HD/regional
     * mirrors) collapse to the single best playable stream so Top-N charts stay diverse.
     */
    fun rankByGlobalPopularity(
        channels: List<Channel>,
        deduplicateBrands: Boolean = false,
        limit: Int = Int.MAX_VALUE
    ): List<RankedChannel> {
        if (channels.isEmpty()) return emptyList()

        // Precompute match & score once per channel for fast sorting across 10,000+ rows.
        data class Candidate(
            val channel: Channel,
            val arabic: Boolean,
            val matched: GlobalRankEntry?,
            val score: Int,
            val streamQualityRank: Int
        )

        val candidates = ArrayList<Candidate>(channels.size)
        for (ch in channels) {
            val arabic = isArabic(ch)
            val matched = GlobalChannelRankings.match(ch, arabic)
            val score = matched?.score ?: GlobalChannelRankings.scoreFor(ch, arabic)
            val streamRank = computeStreamPreferenceRank(ch)
            candidates.add(Candidate(ch, arabic, matched?.entry, score, streamRank))
        }

        candidates.sortWith(
            compareByDescending<Candidate> { it.score }
                .thenByDescending { it.matched != null }
                .thenByDescending { it.streamQualityRank }
                .thenBy { it.channel.name.lowercase(Locale.ROOT) }
        )

        val results = ArrayList<RankedChannel>(minOf(candidates.size, limit))
        val seenBrands = if (deduplicateBrands) HashSet<String>(64) else null
        var rank = 1
        for (c in candidates) {
            if (seenBrands != null) {
                val brandKey = c.matched?.canonicalId
                    ?: GlobalChannelRankings.normalizeNameForMatching(c.channel.name)
                if (brandKey.isNotEmpty() && !seenBrands.add(brandKey)) {
                    continue
                }
            }
            results.add(
                RankedChannel(
                    channel = c.channel,
                    globalRank = rank++,
                    globalScore = c.score,
                    isArabic = c.arabic,
                    matchedBrand = c.matched
                )
            )
            if (results.size >= limit) break
        }
        return results
    }

    /**
     * Convenience helper returning just the sorted [Channel] list by global popularity.
     */
    fun sortByGlobalPopularity(
        channels: List<Channel>,
        deduplicateBrands: Boolean = false
    ): List<Channel> {
        return rankByGlobalPopularity(channels, deduplicateBrands).map { it.channel }
    }

    /**
     * Sorts channels explicitly by the individual app user's local watch history.
     * Only called when the user deliberately selects "سجلي الشخصي" in the All Channels tab.
     */
    fun sortByPersonalHistory(
        channels: List<Channel>,
        statsMap: Map<String, ChannelStats>,
        favoriteIds: Set<String>
    ): List<Channel> {
        if (channels.size <= 1) return channels
        return channels.sortedWith(
            compareByDescending<Channel> { statsMap[it.id]?.hasHistory == true }
                .thenByDescending { statsMap[it.id]?.watchScore ?: 0L }
                .thenByDescending { statsMap[it.id]?.lastWatchedAt ?: 0L }
                .thenByDescending { if (favoriteIds.contains(it.id)) 1 else 0 }
                .thenByDescending { globalPopularityScore(it) }
                .thenBy { it.name.lowercase(Locale.ROOT) }
        )
    }

    /**
     * Prefers non-geo-blocked, 24/7, adaptive HLS streams (especially default curated streams)
     * when picking the representative stream for a deduplicated global network.
     */
    private fun computeStreamPreferenceRank(channel: Channel): Int {
        var score = 0
        if (!channel.isCustom) score += 20
        val nameLower = channel.name.lowercase(Locale.ROOT)
        if (!nameLower.contains("geo-blocked")) score += 10
        if (!nameLower.contains("not 24/7")) score += 8
        score += when {
            channel.qualityHint.contains("240") || channel.qualityHint.contains("360") -> 6
            channel.qualityHint.equals("HLS", ignoreCase = true) -> 5
            channel.qualityHint.equals("DASH", ignoreCase = true) -> 4
            channel.qualityHint.equals("TS", ignoreCase = true) -> 2
            else -> 1
        }
        return score
    }

    fun sortCategories(categories: Collection<String>): List<String> {
        return categories.sortedWith { a, b ->
            val ia = categoryDisplayOrder.indexOf(a)
            val ib = categoryDisplayOrder.indexOf(b)
            when {
                ia >= 0 && ib >= 0 -> ia.compareTo(ib)
                ia >= 0 -> -1
                ib >= 0 -> 1
                else -> a.compareTo(b)
            }
        }
    }

    /**
     * Maps any channel into its effective browse category for global category rankings.
     * Note: Algerian default channels keep their "الجزائر" tab in search, while in global
     * category rankings we also recognize e.g. AL24 News under "أخبار" so categories are accurate.
     */
    fun effectiveGlobalCategory(channel: Channel): String {
        val arabic = isArabic(channel)
        val matched = GlobalChannelRankings.match(channel, arabic)
        if (channel.category.isNotBlank() && channel.category != "الجزائر" && channel.category != "مخصصة") {
            return channel.category
        }
        if (matched != null) {
            return matched.entry.primaryCategory
        }
        return channel.category.ifBlank { "منوعات" }
    }

    private fun containsArabicScript(text: String): Boolean {
        for (i in 0 until text.length) {
            val ch = text[i]
            if (ch in '\u0600'..'\u06FF' || ch in '\u0750'..'\u077F' || ch in '\u08A0'..'\u08FF') {
                return true
            }
        }
        return false
    }
}
