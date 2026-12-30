package com.bathlite.tv.data

import com.bathlite.tv.model.Channel
import com.bathlite.tv.model.ChannelStats
import java.util.Locale

enum class ChannelOrigin {
    ALL,
    ARABIC,
    FOREIGN
}

/**
 * Classifies channels as Arabic or Foreign and ranks them using local watch history
 * first, falling back to a curated popularity index so top lists are immediately useful.
 */
object ChannelPopularity {

    val arabCountryCodes: Set<String> = setOf(
        "DZ", "MA", "TN", "LY", "MR", "EG", "SD",
        "SA", "AE", "QA", "KW", "BH", "OM", "YE",
        "IQ", "SY", "LB", "JO", "PS", "SO", "DJ", "KM"
    )

    val categoryDisplayOrder: List<String> = listOf(
        "الجزائر",
        "أخبار",
        "رياضة",
        "أفلام ومسلسلات",
        "أطفال",
        "دينية",
        "وثائقيات",
        "موسيقى",
        "منوعات",
        "مخصصة"
    )

    private val arabicBrandKeywords = listOf(
        "arabic", "arabia", "arabiy", "arabi", "alaraby", "al araby",
        "al jazeera", "aljazeera", "al arabiya", "alarabiya", "al hadath", "alhadath",
        "asharq", "sky news arabia", "bbc arabic", "france 24 ar", "f24 ar", "dw ar",
        "rt ar", "trt arabi", "al24", "ennahar", "echorouk", "el bilad", "elbilad",
        "el heddaf", "elheddaf", "samira tv", "mbc", "rotana", "spacetoon", "bein",
        "cnbc arabia", "iqraa", "almajd", "alresalah", "almanar", "almayadeen",
        "alghad", "alhurra", "alsharqiya", "dubai tv", "abu dhabi", "qatar tv",
        "jordan tv", "palestine tv", "nile ", "dmc ", "cbc egypt", "alhayat",
        "sada el balad", "medi1", "al aoula", "nessma", "hannibal", "wataniya",
        "carthage", "hiwar", "almagharibia", "sahara 24", "sahara24", "quran"
    )

    private val explicitForeignLanguageMarkers = listOf(
        "english", "français", "francais", "french", "español", "espanol",
        "spanish", "deutsch", "german", "russian", "italiano", "italian",
        "português", "portugues", "turkish", "farsi", "persian", "hindi", "urdu",
        "chinese", "japanese", "korean", "ukrainian", "polish"
    )

    private val curatedArabicScores: List<Pair<String, Int>> = listOf(
        "al_jazeera" to 100,
        "الجزيرة" to 98,
        "al jazeera" to 96,
        "aljazeera" to 96,
        "al_arabiya" to 95,
        "العربية" to 94,
        "al arabiya" to 92,
        "alarabiya" to 92,
        "al_hadath" to 90,
        "الحدث" to 89,
        "al hadath" to 88,
        "sky_news_ar" to 87,
        "سكاي نيوز" to 86,
        "sky news arabia" to 85,
        "asharq_news" to 84,
        "الشرق" to 83,
        "asharq" to 82,
        "al24_news" to 81,
        "al24" to 80,
        "bbc arabic" to 79,
        "mbc 1" to 78,
        "mbc1" to 78,
        "mbc 2" to 77,
        "mbc action" to 76,
        "mbc" to 74,
        "bein" to 73,
        "france24_ar" to 72,
        "فرانس 24" to 72,
        "dw_arabic" to 70,
        "dw عربية" to 70,
        "al_araby_1" to 69,
        "التلفزيون العربي" to 68,
        "rt_arabic" to 67,
        "rt عربية" to 67,
        "echorouk" to 66,
        "ennahar" to 65,
        "entv" to 64,
        "el bilad" to 63,
        "elheddaf" to 62,
        "samira" to 61,
        "rotana" to 60,
        "spacetoon" to 59,
        "القرآن" to 58,
        "quran" to 57,
        "مكة" to 56,
        "makkah" to 56,
        "al_araby_2" to 55,
        "العربي 2" to 55,
        "sahara_24" to 52,
        "sharjah_quran" to 50,
        "dubai tv" to 49,
        "abu dhabi" to 48,
        "qatar tv" to 47,
        "2m" to 46,
        "al aoula" to 45,
        "medi1" to 44,
        "nessma" to 43,
        "wataniya" to 42,
        "hannibal" to 41,
        "dmc" to 40,
        "on e" to 39,
        "cbc" to 38,
        "alhayat" to 37,
        "alghad" to 36,
        "cnbc arabia" to 35,
        "trt arabi" to 34
    )

    private val curatedForeignScores: List<Pair<String, Int>> = listOf(
        "bbc news" to 100,
        "bbc world" to 99,
        "bbc one" to 95,
        "cnn" to 97,
        "euronews" to 94,
        "sky news" to 93,
        "france 24" to 92,
        "al jazeera english" to 91,
        "dw " to 90,
        "deutsche welle" to 90,
        "nhk world" to 89,
        "bloomberg" to 88,
        "cnbc" to 87,
        "trt world" to 86,
        "fox news" to 85,
        "abc news" to 84,
        "cbs news" to 83,
        "nbc news" to 82,
        "msnbc" to 81,
        "cgtn" to 80,
        "nasa" to 79,
        "tf1" to 78,
        "france 2" to 77,
        "arte" to 76,
        "rai 1" to 75,
        "rai news" to 74,
        "rtve" to 73,
        "tv5monde" to 72,
        "tv5 monde" to 72,
        "eurosport" to 71,
        "espn" to 70,
        "fox sports" to 69,
        "national geographic" to 68,
        "nat geo" to 68,
        "discovery" to 67,
        "history" to 66,
        "mtv" to 65,
        "cartoon network" to 64,
        "nickelodeon" to 63,
        "disney" to 62,
        "hbo" to 61,
        "canal+" to 60,
        "zdf" to 59,
        "ard" to 58,
        "wdr" to 57,
        "bfm" to 56,
        "lci" to 55,
        "cnews" to 54,
        "itv" to 53,
        "channel 4" to 52,
        "rt " to 51,
        "red bull" to 50,
        "fashion tv" to 49
    )

    fun isArabic(channel: Channel): Boolean {
        val code = channel.countryCode.trim().uppercase(Locale.ROOT)
        val nameLower = channel.name.lowercase(Locale.ROOT)
        val groupLower = channel.rawGroup.lowercase(Locale.ROOT)

        // Channels explicitly labeled with Arabic script are Arabic.
        if (containsArabicScript(channel.name) || containsArabicScript(channel.rawGroup)) {
            return true
        }

        // Explicitly labeled Arabic-language international broadcasts.
        if (nameLower.contains("arabic") || nameLower.contains("arabia") ||
            nameLower.contains("arabi") || groupLower.contains("arab")
        ) {
            return true
        }

        // Explicitly foreign-language editions (e.g. "Al Jazeera English") belong to foreign.
        if (explicitForeignLanguageMarkers.any { nameLower.contains(it) }) {
            return false
        }

        if (code in arabCountryCodes) {
            return true
        }

        if (channel.sourceUrl == DefaultChannels.PRESET_AR_URL ||
            channel.sourceUrl == DefaultChannels.PRESET_DZ_URL ||
            channel.sourceUrl == DefaultChannels.PRESET_NEWS_URL
        ) {
            return true
        }

        return arabicBrandKeywords.any { nameLower.contains(it) || groupLower.contains(it) }
    }

    fun matchesOrigin(channel: Channel, origin: ChannelOrigin): Boolean {
        return when (origin) {
            ChannelOrigin.ALL -> true
            ChannelOrigin.ARABIC -> isArabic(channel)
            ChannelOrigin.FOREIGN -> !isArabic(channel)
        }
    }

    fun curatedPopularityScore(channel: Channel, arabic: Boolean = isArabic(channel)): Int {
        val idLower = channel.id.lowercase(Locale.ROOT)
        val nameLower = channel.name.lowercase(Locale.ROOT)
        val table = if (arabic) curatedArabicScores else curatedForeignScores
        for ((key, score) in table) {
            if (idLower == key || nameLower.contains(key)) {
                return score
            }
        }
        // Small tie-breaker for Maghreb/Arab defaults or clean HLS feeds
        val qualityBonus = when {
            channel.qualityHint.contains("240") || channel.qualityHint.contains("360") -> 6
            channel.qualityHint.equals("HLS", ignoreCase = true) -> 4
            channel.qualityHint.equals("DASH", ignoreCase = true) -> 3
            else -> 1
        }
        val regionBonus = if (channel.countryCode.equals("DZ", ignoreCase = true)) 12 else 0
        return qualityBonus + regionBonus
    }

    fun sortByPopularity(
        channels: List<Channel>,
        statsMap: Map<String, ChannelStats>,
        favoriteIds: Set<String>
    ): List<Channel> {
        if (channels.size <= 1) return channels
        return channels.sortedWith(
            compareByDescending<Channel> { statsMap[it.id]?.hasHistory == true }
                .thenByDescending { statsMap[it.id]?.watchScore ?: 0L }
                .thenByDescending { statsMap[it.id]?.lastWatchedAt ?: 0L }
                .thenByDescending { curatedPopularityScore(it) }
                .thenByDescending { if (favoriteIds.contains(it.id)) 1 else 0 }
                .thenBy { it.name.lowercase(Locale.ROOT) }
        )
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
