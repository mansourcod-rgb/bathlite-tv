package com.bathlite.tv.data

import com.bathlite.tv.model.Channel
import java.util.Locale

/**
 * Curated entry representing a TV channel/network's global audience popularity
 * (worldwide TV reach, international syndication, and global digital/streaming footprint).
 *
 * Completely independent of the individual app user's watch history.
 */
data class GlobalRankEntry(
    val canonicalId: String,
    val displayNameAr: String,
    val origin: ChannelOrigin,
    val primaryCategory: String,
    val countryCode: String,
    val globalScore: Int,
    val shortCode: String,
    val badgeColorHex: String,
    val tvgIdPrefixes: List<String> = emptyList(),
    val matchPatterns: List<String> = emptyList()
) {
    val tierLabelAr: String
        get() = when {
            globalScore >= 95 -> "قمة المشاهدة عالمياً"
            globalScore >= 88 -> "انتشار عالمي واسع"
            globalScore >= 78 -> "جمهور دولي كبير"
            globalScore >= 65 -> "رائدة إقليمياً"
            else -> "متابعة واسعة"
        }

    /** Normalized 0..100 integer used for score bars and badges. */
    val displayScore: Int
        get() = globalScore.coerceIn(1, 100)
}

/**
 * Result of matching a playable [Channel] against the global popularity index.
 */
data class GlobalMatch(
    val entry: GlobalRankEntry,
    val score: Int
)

/**
 * Comprehensive global TV popularity index covering Arabic and foreign/international
 * networks across all major categories worldwide.
 *
 * Rankings reflect worldwide reach and viewership reputation — NOT the local user's
 * watch history, favorites, or country.
 */
object GlobalChannelRankings {

    val arabicEntries: List<GlobalRankEntry> = listOf(
        // --- Pan-Arab News & Global Arabic Broadcasters ---
        GlobalRankEntry(
            canonicalId = "al_jazeera_ar",
            displayNameAr = "الجزيرة",
            origin = ChannelOrigin.ARABIC,
            primaryCategory = "أخبار",
            countryCode = "QA",
            globalScore = 99,
            shortCode = "AJ",
            badgeColorHex = "#D97706",
            tvgIdPrefixes = listOf("aljazeera.qa@arabic", "aljazeeraarabic", "aljazeera.qa"),
            matchPatterns = listOf("al jazeera", "aljazeera", "الجزيرة")
        ),
        GlobalRankEntry(
            canonicalId = "al_arabiya",
            displayNameAr = "العربية",
            origin = ChannelOrigin.ARABIC,
            primaryCategory = "أخبار",
            countryCode = "SA",
            globalScore = 98,
            shortCode = "عربية",
            badgeColorHex = "#7C3AED",
            tvgIdPrefixes = listOf("alarabiya.sa", "alarabiya.ae", "alarabiya"),
            matchPatterns = listOf("al arabiya", "alarabiya", "العربية")
        ),
        GlobalRankEntry(
            canonicalId = "mbc_1",
            displayNameAr = "MBC 1",
            origin = ChannelOrigin.ARABIC,
            primaryCategory = "منوعات",
            countryCode = "SA",
            globalScore = 97,
            shortCode = "MBC1",
            badgeColorHex = "#0EA5E9",
            tvgIdPrefixes = listOf("mbc1."),
            matchPatterns = listOf("mbc 1", "mbc1")
        ),
        GlobalRankEntry(
            canonicalId = "al_hadath",
            displayNameAr = "الحدث",
            origin = ChannelOrigin.ARABIC,
            primaryCategory = "أخبار",
            countryCode = "SA",
            globalScore = 95,
            shortCode = "الحدث",
            badgeColorHex = "#DC2626",
            tvgIdPrefixes = listOf("alhadath.sa", "alhadath.ae"),
            matchPatterns = listOf("al hadath", "alhadath", "الحدث")
        ),
        GlobalRankEntry(
            canonicalId = "mbc_2",
            displayNameAr = "MBC 2",
            origin = ChannelOrigin.ARABIC,
            primaryCategory = "أفلام ومسلسلات",
            countryCode = "SA",
            globalScore = 94,
            shortCode = "MBC2",
            badgeColorHex = "#0284C7",
            tvgIdPrefixes = listOf("mbc2."),
            matchPatterns = listOf("mbc 2", "mbc2")
        ),
        GlobalRankEntry(
            canonicalId = "bein_sports_ar",
            displayNameAr = "beIN Sports العربية",
            origin = ChannelOrigin.ARABIC,
            primaryCategory = "رياضة",
            countryCode = "QA",
            globalScore = 94,
            shortCode = "beIN",
            badgeColorHex = "#6D28D9",
            tvgIdPrefixes = listOf("beinsportsnews", "beinsports.qa@arabic"),
            matchPatterns = listOf("bein sports news", "bein sports arabic", "بي إن سبورت", "بين سبورت")
        ),
        GlobalRankEntry(
            canonicalId = "mbc_action",
            displayNameAr = "MBC Action",
            origin = ChannelOrigin.ARABIC,
            primaryCategory = "أفلام ومسلسلات",
            countryCode = "SA",
            globalScore = 93,
            shortCode = "ACT",
            badgeColorHex = "#B91C1C",
            tvgIdPrefixes = listOf("mbcaction."),
            matchPatterns = listOf("mbc action", "mbcaction")
        ),
        GlobalRankEntry(
            canonicalId = "sky_news_ar",
            displayNameAr = "سكاي نيوز عربية",
            origin = ChannelOrigin.ARABIC,
            primaryCategory = "أخبار",
            countryCode = "AE",
            globalScore = 92,
            shortCode = "SNA",
            badgeColorHex = "#E11D48",
            tvgIdPrefixes = listOf("skynewsarabia.ae"),
            matchPatterns = listOf("sky news arabia", "سكاي نيوز عربية", "سكاي نيوز")
        ),
        GlobalRankEntry(
            canonicalId = "mbc_drama",
            displayNameAr = "MBC Drama",
            origin = ChannelOrigin.ARABIC,
            primaryCategory = "أفلام ومسلسلات",
            countryCode = "SA",
            globalScore = 91,
            shortCode = "DRM",
            badgeColorHex = "#BE123C",
            tvgIdPrefixes = listOf("mbcdrama."),
            matchPatterns = listOf("mbc drama", "mbcdrama")
        ),
        GlobalRankEntry(
            canonicalId = "mbc_masr",
            displayNameAr = "MBC مصر",
            origin = ChannelOrigin.ARABIC,
            primaryCategory = "منوعات",
            countryCode = "EG",
            globalScore = 91,
            shortCode = "مصر",
            badgeColorHex = "#0D9488",
            tvgIdPrefixes = listOf("mbcmasr."),
            matchPatterns = listOf("mbc masr", "mbc مصر")
        ),
        GlobalRankEntry(
            canonicalId = "quran_makkah",
            displayNameAr = "القرآن الكريم - مكة المكرمة",
            origin = ChannelOrigin.ARABIC,
            primaryCategory = "دينية",
            countryCode = "SA",
            globalScore = 91,
            shortCode = "قرآن",
            badgeColorHex = "#15803D",
            tvgIdPrefixes = listOf("alquranalkareemtv.sa", "saudiquran", "makkahtv.sa"),
            matchPatterns = listOf("al quran al kareem", "saudi quran", "makkah tv", "القرآن الكريم", "قناة مكة")
        ),
        GlobalRankEntry(
            canonicalId = "asharq_news",
            displayNameAr = "الشرق للأخبار",
            origin = ChannelOrigin.ARABIC,
            primaryCategory = "أخبار",
            countryCode = "SA",
            globalScore = 90,
            shortCode = "الشرق",
            badgeColorHex = "#0284C7",
            tvgIdPrefixes = listOf("asharqnews.sa", "asharqnews."),
            matchPatterns = listOf("asharq news", "الشرق للأخبار", "الشرق")
        ),
        GlobalRankEntry(
            canonicalId = "bbc_arabic",
            displayNameAr = "BBC عربي",
            origin = ChannelOrigin.ARABIC,
            primaryCategory = "أخبار",
            countryCode = "GB",
            globalScore = 90,
            shortCode = "BBCA",
            badgeColorHex = "#991B1B",
            tvgIdPrefixes = listOf("bbcarabic"),
            matchPatterns = listOf("bbc arabic", "بي بي سي عربي", "bbc عربي")
        ),
        GlobalRankEntry(
            canonicalId = "rt_arabic",
            displayNameAr = "RT عربية",
            origin = ChannelOrigin.ARABIC,
            primaryCategory = "أخبار",
            countryCode = "RU",
            globalScore = 89,
            shortCode = "RT",
            badgeColorHex = "#4F46E5",
            tvgIdPrefixes = listOf("rtarabic.ru"),
            matchPatterns = listOf("rt arabic", "rt عربية", "rusiya al yaum", "روسيا اليوم")
        ),
        GlobalRankEntry(
            canonicalId = "spacetoon",
            displayNameAr = "سبيستون",
            origin = ChannelOrigin.ARABIC,
            primaryCategory = "أطفال",
            countryCode = "AE",
            globalScore = 89,
            shortCode = "SPT",
            badgeColorHex = "#EA580C",
            tvgIdPrefixes = listOf("spacetoon."),
            matchPatterns = listOf("spacetoon", "سبيستون")
        ),
        GlobalRankEntry(
            canonicalId = "mbc_3",
            displayNameAr = "MBC 3",
            origin = ChannelOrigin.ARABIC,
            primaryCategory = "أطفال",
            countryCode = "SA",
            globalScore = 88,
            shortCode = "MBC3",
            badgeColorHex = "#16A34A",
            tvgIdPrefixes = listOf("mbc3."),
            matchPatterns = listOf("mbc 3", "mbc3")
        ),
        GlobalRankEntry(
            canonicalId = "mbc_bollywood",
            displayNameAr = "MBC Bollywood",
            origin = ChannelOrigin.ARABIC,
            primaryCategory = "أفلام ومسلسلات",
            countryCode = "SA",
            globalScore = 88,
            shortCode = "BLW",
            badgeColorHex = "#D97706",
            tvgIdPrefixes = listOf("mbcbollywood."),
            matchPatterns = listOf("mbc bollywood")
        ),
        GlobalRankEntry(
            canonicalId = "natgeo_abudhabi",
            displayNameAr = "ناشيونال جيوغرافيك أبوظبي",
            origin = ChannelOrigin.ARABIC,
            primaryCategory = "وثائقيات",
            countryCode = "AE",
            globalScore = 88,
            shortCode = "NGAD",
            badgeColorHex = "#CA8A04",
            tvgIdPrefixes = listOf("nationalgeographicabudhabi", "natgeoabudhabi"),
            matchPatterns = listOf("national geographic abu dhabi", "nat geo abu dhabi", "ناشيونال جيوغرافيك أبوظبي")
        ),
        GlobalRankEntry(
            canonicalId = "al_araby_1",
            displayNameAr = "التلفزيون العربي",
            origin = ChannelOrigin.ARABIC,
            primaryCategory = "أخبار",
            countryCode = "QA",
            globalScore = 87,
            shortCode = "عربي1",
            badgeColorHex = "#059669",
            tvgIdPrefixes = listOf("alaraby1.", "alaraby.qa"),
            matchPatterns = listOf("al araby 1", "alaraby 1", "التلفزيون العربي")
        ),
        GlobalRankEntry(
            canonicalId = "mbc_4",
            displayNameAr = "MBC 4",
            origin = ChannelOrigin.ARABIC,
            primaryCategory = "أفلام ومسلسلات",
            countryCode = "SA",
            globalScore = 87,
            shortCode = "MBC4",
            badgeColorHex = "#0891B2",
            tvgIdPrefixes = listOf("mbc4."),
            matchPatterns = listOf("mbc 4", "mbc4")
        ),
        GlobalRankEntry(
            canonicalId = "france24_ar",
            displayNameAr = "فرانس 24 عربية",
            origin = ChannelOrigin.ARABIC,
            primaryCategory = "أخبار",
            countryCode = "FR",
            globalScore = 86,
            shortCode = "F24",
            badgeColorHex = "#0EA5E9",
            tvgIdPrefixes = listOf("france24.fr@arabic"),
            matchPatterns = listOf("france 24 arabic", "فرانس 24 عربية", "france24 arabic")
        ),
        GlobalRankEntry(
            canonicalId = "rotana_cinema",
            displayNameAr = "روتانا سينما",
            origin = ChannelOrigin.ARABIC,
            primaryCategory = "أفلام ومسلسلات",
            countryCode = "SA",
            globalScore = 86,
            shortCode = "RCIN",
            badgeColorHex = "#15803D",
            tvgIdPrefixes = listOf("rotanacinemaksa.sa", "rotanacinemaegypt", "rotanacinema"),
            matchPatterns = listOf("rotana cinema", "روتانا سينما")
        ),
        GlobalRankEntry(
            canonicalId = "al_jazeera_doc",
            displayNameAr = "الجزيرة الوثائقية",
            origin = ChannelOrigin.ARABIC,
            primaryCategory = "وثائقيات",
            countryCode = "QA",
            globalScore = 85,
            shortCode = "AJD",
            badgeColorHex = "#B45309",
            tvgIdPrefixes = listOf("aljazeeradocumentary"),
            matchPatterns = listOf("al jazeera documentary", "الجزيرة الوثائقية")
        ),
        GlobalRankEntry(
            canonicalId = "dw_arabic",
            displayNameAr = "DW عربية",
            origin = ChannelOrigin.ARABIC,
            primaryCategory = "أخبار",
            countryCode = "DE",
            globalScore = 84,
            shortCode = "DW",
            badgeColorHex = "#2563EB",
            tvgIdPrefixes = listOf("dw.de@arabic", "dwarabic"),
            matchPatterns = listOf("dw arabic", "dw عربية", "deutsche welle arabic")
        ),
        GlobalRankEntry(
            canonicalId = "al_arabiya_business",
            displayNameAr = "العربية Business",
            origin = ChannelOrigin.ARABIC,
            primaryCategory = "أخبار",
            countryCode = "AE",
            globalScore = 84,
            shortCode = "BIZ",
            badgeColorHex = "#6D28D9",
            tvgIdPrefixes = listOf("alarabiyabusiness.ae", "alarabiyabusiness"),
            matchPatterns = listOf("al arabiya business", "العربية business", "أسواق")
        ),
        GlobalRankEntry(
            canonicalId = "asharq_doc",
            displayNameAr = "الشرق الوثائقية",
            origin = ChannelOrigin.ARABIC,
            primaryCategory = "وثائقيات",
            countryCode = "SA",
            globalScore = 83,
            shortCode = "وثائق",
            badgeColorHex = "#0369A1",
            tvgIdPrefixes = listOf("asharqdocumentary.sa"),
            matchPatterns = listOf("asharq documentary", "الشرق الوثائقية")
        ),
        GlobalRankEntry(
            canonicalId = "sunnah_tv",
            displayNameAr = "السنة النبوية - المدينة المنورة",
            origin = ChannelOrigin.ARABIC,
            primaryCategory = "دينية",
            countryCode = "SA",
            globalScore = 83,
            shortCode = "سنة",
            badgeColorHex = "#166534",
            tvgIdPrefixes = listOf("alsunnahalnabawiyahtv.sa", "saudisunnah"),
            matchPatterns = listOf("al sunnah", "saudi sunnah", "السنة النبوية")
        ),
        GlobalRankEntry(
            canonicalId = "toyor_al_janah",
            displayNameAr = "طيور الجنة",
            origin = ChannelOrigin.ARABIC,
            primaryCategory = "أطفال",
            countryCode = "JO",
            globalScore = 82,
            shortCode = "طيور",
            badgeColorHex = "#EC4899",
            tvgIdPrefixes = listOf("toyoraljanah"),
            matchPatterns = listOf("toyor al janah", "toyoraljanah", "طيور الجنة")
        ),
        GlobalRankEntry(
            canonicalId = "rotana_music",
            displayNameAr = "روتانا موسيقى",
            origin = ChannelOrigin.ARABIC,
            primaryCategory = "موسيقى",
            countryCode = "SA",
            globalScore = 82,
            shortCode = "RMUS",
            badgeColorHex = "#10B981",
            tvgIdPrefixes = listOf("rotanamusic."),
            matchPatterns = listOf("rotana music", "روتانا موسيقى")
        ),
        GlobalRankEntry(
            canonicalId = "rotana_classic",
            displayNameAr = "روتانا كلاسيك",
            origin = ChannelOrigin.ARABIC,
            primaryCategory = "أفلام ومسلسلات",
            countryCode = "SA",
            globalScore = 81,
            shortCode = "RCLS",
            badgeColorHex = "#0F766E",
            tvgIdPrefixes = listOf("rotanaclassic.sa"),
            matchPatterns = listOf("rotana classic", "روتانا كلاسيك")
        ),
        GlobalRankEntry(
            canonicalId = "al_kass_sports",
            displayNameAr = "قنوات الكأس الرياضية",
            origin = ChannelOrigin.ARABIC,
            primaryCategory = "رياضة",
            countryCode = "QA",
            globalScore = 81,
            shortCode = "كأس",
            badgeColorHex = "#991B1B",
            tvgIdPrefixes = listOf("alkass", "alkassone"),
            matchPatterns = listOf("al kass", "alkass", "الكأس")
        ),
        GlobalRankEntry(
            canonicalId = "ssc_sports",
            displayNameAr = "SSC الرياضية",
            origin = ChannelOrigin.ARABIC,
            primaryCategory = "رياضة",
            countryCode = "SA",
            globalScore = 81,
            shortCode = "SSC",
            badgeColorHex = "#047857",
            tvgIdPrefixes = listOf("ssc1.", "sscsports"),
            matchPatterns = listOf("ssc 1", "ssc news", "ssc sport")
        ),
        GlobalRankEntry(
            canonicalId = "abudhabi_sports",
            displayNameAr = "أبوظبي الرياضية",
            origin = ChannelOrigin.ARABIC,
            primaryCategory = "رياضة",
            countryCode = "AE",
            globalScore = 80,
            shortCode = "ADS",
            badgeColorHex = "#1D4ED8",
            tvgIdPrefixes = listOf("abudhabisports"),
            matchPatterns = listOf("abu dhabi sports", "ad sports", "أبوظبي الرياضية")
        ),
        GlobalRankEntry(
            canonicalId = "dubai_sports",
            displayNameAr = "دبي الرياضية",
            origin = ChannelOrigin.ARABIC,
            primaryCategory = "رياضة",
            countryCode = "AE",
            globalScore = 79,
            shortCode = "DUBS",
            badgeColorHex = "#DC2626",
            tvgIdPrefixes = listOf("dubaisports"),
            matchPatterns = listOf("dubai sports", "دبي الرياضية")
        ),
        GlobalRankEntry(
            canonicalId = "ontime_sports",
            displayNameAr = "ON Time Sports",
            origin = ChannelOrigin.ARABIC,
            primaryCategory = "رياضة",
            countryCode = "EG",
            globalScore = 79,
            shortCode = "ONT",
            badgeColorHex = "#0284C7",
            tvgIdPrefixes = listOf("ontimesports"),
            matchPatterns = listOf("on time sports", "ontime sports", "أون تايم سبورت")
        ),
        GlobalRankEntry(
            canonicalId = "cnbc_arabia",
            displayNameAr = "CNBC عربية",
            origin = ChannelOrigin.ARABIC,
            primaryCategory = "أخبار",
            countryCode = "AE",
            globalScore = 79,
            shortCode = "CNBC",
            badgeColorHex = "#0369A1",
            tvgIdPrefixes = listOf("cnbcarabiya.ae", "cnbcarabia"),
            matchPatterns = listOf("cnbc arabiya", "cnbc arabia", "cnbc عربية")
        ),
        GlobalRankEntry(
            canonicalId = "trt_arabi",
            displayNameAr = "TRT عربي",
            origin = ChannelOrigin.ARABIC,
            primaryCategory = "أخبار",
            countryCode = "TR",
            globalScore = 78,
            shortCode = "TRTA",
            badgeColorHex = "#E11D48",
            tvgIdPrefixes = listOf("trtarabi.tr"),
            matchPatterns = listOf("trt arabi", "trt عربي")
        ),
        GlobalRankEntry(
            canonicalId = "cn_arabic",
            displayNameAr = "Cartoon Network بالعربية",
            origin = ChannelOrigin.ARABIC,
            primaryCategory = "أطفال",
            countryCode = "AE",
            globalScore = 78,
            shortCode = "CNA",
            badgeColorHex = "#0EA5E9",
            tvgIdPrefixes = listOf("cartoonnetworkarabic", "cartoonnetwork.ae"),
            matchPatterns = listOf("cartoon network arabic", "cn arabic", "كرتون نتورك بالعربية")
        ),
        GlobalRankEntry(
            canonicalId = "asharq_discovery",
            displayNameAr = "الشرق Discovery",
            origin = ChannelOrigin.ARABIC,
            primaryCategory = "وثائقيات",
            countryCode = "SA",
            globalScore = 77,
            shortCode = "DISC",
            badgeColorHex = "#0D9488",
            tvgIdPrefixes = listOf("asharqdiscovery.sa"),
            matchPatterns = listOf("asharq discovery", "الشرق discovery")
        ),
        GlobalRankEntry(
            canonicalId = "rotana_drama",
            displayNameAr = "روتانا دراما",
            origin = ChannelOrigin.ARABIC,
            primaryCategory = "أفلام ومسلسلات",
            countryCode = "SA",
            globalScore = 77,
            shortCode = "RDRM",
            badgeColorHex = "#059669",
            tvgIdPrefixes = listOf("rotanadrama"),
            matchPatterns = listOf("rotana drama", "روتانا دراما")
        ),
        GlobalRankEntry(
            canonicalId = "rotana_comedy",
            displayNameAr = "روتانا كوميدي",
            origin = ChannelOrigin.ARABIC,
            primaryCategory = "أفلام ومسلسلات",
            countryCode = "SA",
            globalScore = 76,
            shortCode = "RCOM",
            badgeColorHex = "#10B981",
            tvgIdPrefixes = listOf("rotanacomedy"),
            matchPatterns = listOf("rotana comedy", "روتانا كوميدي")
        ),
        GlobalRankEntry(
            canonicalId = "rotana_khalijiah",
            displayNameAr = "روتانا خليجية",
            origin = ChannelOrigin.ARABIC,
            primaryCategory = "منوعات",
            countryCode = "SA",
            globalScore = 76,
            shortCode = "KHLJ",
            badgeColorHex = "#15803D",
            tvgIdPrefixes = listOf("rotanakhalijiah", "rotanakhalijiya"),
            matchPatterns = listOf("rotana khalijiah", "روتانا خليجية")
        ),
        GlobalRankEntry(
            canonicalId = "echorouk_tv",
            displayNameAr = "الشروق TV",
            origin = ChannelOrigin.ARABIC,
            primaryCategory = "منوعات",
            countryCode = "DZ",
            globalScore = 75,
            shortCode = "شروق",
            badgeColorHex = "#0D9488",
            tvgIdPrefixes = listOf("echorouktv.dz", "echorouknews.dz"),
            matchPatterns = listOf("echorouk tv", "echorouk news", "echorouk", "الشروق")
        ),
        GlobalRankEntry(
            canonicalId = "ennahar_tv",
            displayNameAr = "النهار TV",
            origin = ChannelOrigin.ARABIC,
            primaryCategory = "أخبار",
            countryCode = "DZ",
            globalScore = 74,
            shortCode = "نهار",
            badgeColorHex = "#0284C7",
            tvgIdPrefixes = listOf("ennahartv.dz"),
            matchPatterns = listOf("ennahar tv", "ennahar", "النهار")
        ),
        GlobalRankEntry(
            canonicalId = "al24_news",
            displayNameAr = "AL24 News",
            origin = ChannelOrigin.ARABIC,
            primaryCategory = "أخبار",
            countryCode = "DZ",
            globalScore = 73,
            shortCode = "AL24",
            badgeColorHex = "#0D9488",
            tvgIdPrefixes = listOf("al24news.dz"),
            matchPatterns = listOf("al24 news", "al24", "الجزائر الدولية")
        ),
        GlobalRankEntry(
            canonicalId = "dubai_tv",
            displayNameAr = "تلفزيون دبي",
            origin = ChannelOrigin.ARABIC,
            primaryCategory = "منوعات",
            countryCode = "AE",
            globalScore = 73,
            shortCode = "دبي",
            badgeColorHex = "#DC2626",
            tvgIdPrefixes = listOf("dubaitv.ae"),
            matchPatterns = listOf("dubai tv", "تلفزيون دبي")
        ),
        GlobalRankEntry(
            canonicalId = "abudhabi_tv",
            displayNameAr = "قناة أبوظبي",
            origin = ChannelOrigin.ARABIC,
            primaryCategory = "منوعات",
            countryCode = "AE",
            globalScore = 72,
            shortCode = "ADTV",
            badgeColorHex = "#1E40AF",
            tvgIdPrefixes = listOf("abudhabitv.ae"),
            matchPatterns = listOf("abu dhabi tv", "قناة أبوظبي")
        ),
        GlobalRankEntry(
            canonicalId = "al_araby_2",
            displayNameAr = "العربي 2",
            origin = ChannelOrigin.ARABIC,
            primaryCategory = "منوعات",
            countryCode = "QA",
            globalScore = 72,
            shortCode = "عربي2",
            badgeColorHex = "#10B981",
            tvgIdPrefixes = listOf("alaraby2."),
            matchPatterns = listOf("al araby 2", "alaraby 2", "العربي 2")
        ),
        GlobalRankEntry(
            canonicalId = "cgtn_arabic",
            displayNameAr = "CGTN العربية",
            origin = ChannelOrigin.ARABIC,
            primaryCategory = "أخبار",
            countryCode = "CN",
            globalScore = 72,
            shortCode = "CGTA",
            badgeColorHex = "#DC2626",
            tvgIdPrefixes = listOf("cgtnarabic.cn"),
            matchPatterns = listOf("cgtn arabic", "cgtn عربية")
        ),
        GlobalRankEntry(
            canonicalId = "qatar_quran",
            displayNameAr = "القرآن الكريم - قطر",
            origin = ChannelOrigin.ARABIC,
            primaryCategory = "دينية",
            countryCode = "QA",
            globalScore = 72,
            shortCode = "قطر",
            badgeColorHex = "#15803D",
            tvgIdPrefixes = listOf("qatarquran"),
            matchPatterns = listOf("qatar quran", "القرآن الكريم - قطر")
        ),
        GlobalRankEntry(
            canonicalId = "iqraa_tv",
            displayNameAr = "قناة اقرأ",
            origin = ChannelOrigin.ARABIC,
            primaryCategory = "دينية",
            countryCode = "SA",
            globalScore = 71,
            shortCode = "اقرأ",
            badgeColorHex = "#0F766E",
            tvgIdPrefixes = listOf("iqraa."),
            matchPatterns = listOf("iqraa", "اقرأ")
        ),
        GlobalRankEntry(
            canonicalId = "majid_kids",
            displayNameAr = "قناة ماجد للأطفال",
            origin = ChannelOrigin.ARABIC,
            primaryCategory = "أطفال",
            countryCode = "AE",
            globalScore = 71,
            shortCode = "ماجد",
            badgeColorHex = "#F59E0B",
            tvgIdPrefixes = listOf("majidkidstv.ae", "majid."),
            matchPatterns = listOf("majid kids", "majid tv", "ماجد")
        ),
        GlobalRankEntry(
            canonicalId = "dmc_eg",
            displayNameAr = "DMC",
            origin = ChannelOrigin.ARABIC,
            primaryCategory = "منوعات",
            countryCode = "EG",
            globalScore = 71,
            shortCode = "DMC",
            badgeColorHex = "#1D4ED8",
            tvgIdPrefixes = listOf("dmc.eg", "dmcdrama.eg"),
            matchPatterns = listOf("dmc egypt", "dmc drama", "dmc")
        ),
        GlobalRankEntry(
            canonicalId = "cbc_eg",
            displayNameAr = "CBC مصر",
            origin = ChannelOrigin.ARABIC,
            primaryCategory = "منوعات",
            countryCode = "EG",
            globalScore = 70,
            shortCode = "CBCE",
            badgeColorHex = "#E11D48",
            tvgIdPrefixes = listOf("cbc.eg", "cbcdrama.eg"),
            matchPatterns = listOf("cbc egypt", "cbc drama", "cbc sofra")
        ),
        GlobalRankEntry(
            canonicalId = "2m_ma",
            displayNameAr = "2M المغرب",
            origin = ChannelOrigin.ARABIC,
            primaryCategory = "منوعات",
            countryCode = "MA",
            globalScore = 70,
            shortCode = "2M",
            badgeColorHex = "#DC2626",
            tvgIdPrefixes = listOf("2m.ma", "2mmonde.ma"),
            matchPatterns = listOf("2m monde", "2m maroc", "2m")
        ),
        GlobalRankEntry(
            canonicalId = "roya_tv",
            displayNameAr = "رؤيا TV",
            origin = ChannelOrigin.ARABIC,
            primaryCategory = "منوعات",
            countryCode = "JO",
            globalScore = 70,
            shortCode = "رؤيا",
            badgeColorHex = "#0284C7",
            tvgIdPrefixes = listOf("roya.jo", "royatv.jo"),
            matchPatterns = listOf("roya tv", "رؤيا")
        ),
        GlobalRankEntry(
            canonicalId = "lbc_sat",
            displayNameAr = "LBCI / LBC",
            origin = ChannelOrigin.ARABIC,
            primaryCategory = "منوعات",
            countryCode = "LB",
            globalScore = 70,
            shortCode = "LBC",
            badgeColorHex = "#DC2626",
            tvgIdPrefixes = listOf("lbc.sa", "lbci.lb"),
            matchPatterns = listOf("lbci", "lbc sat", "lbc")
        ),
        GlobalRankEntry(
            canonicalId = "mtv_lebanon",
            displayNameAr = "MTV لبنان",
            origin = ChannelOrigin.ARABIC,
            primaryCategory = "منوعات",
            countryCode = "LB",
            globalScore = 69,
            shortCode = "MTVL",
            badgeColorHex = "#E11D48",
            tvgIdPrefixes = listOf("mtvlebanon.lb", "mtv.lb"),
            matchPatterns = listOf("mtv lebanon", "mtv لبنان")
        ),
        GlobalRankEntry(
            canonicalId = "al_mayadeen",
            displayNameAr = "الميادين",
            origin = ChannelOrigin.ARABIC,
            primaryCategory = "أخبار",
            countryCode = "LB",
            globalScore = 69,
            shortCode = "ميد",
            badgeColorHex = "#B45309",
            tvgIdPrefixes = listOf("almayadeen.lb"),
            matchPatterns = listOf("al mayadeen", "almayadeen", "الميادين")
        ),
        GlobalRankEntry(
            canonicalId = "al_ghad",
            displayNameAr = "الغد الإخبارية",
            origin = ChannelOrigin.ARABIC,
            primaryCategory = "أخبار",
            countryCode = "EG",
            globalScore = 68,
            shortCode = "الغد",
            badgeColorHex = "#0369A1",
            tvgIdPrefixes = listOf("alghad.eg", "alghadtv"),
            matchPatterns = listOf("al ghad", "alghad", "قناة الغد")
        ),
        GlobalRankEntry(
            canonicalId = "al_resalah",
            displayNameAr = "قناة الرسالة",
            origin = ChannelOrigin.ARABIC,
            primaryCategory = "دينية",
            countryCode = "SA",
            globalScore = 68,
            shortCode = "رسالة",
            badgeColorHex = "#059669",
            tvgIdPrefixes = listOf("alresalah.sa"),
            matchPatterns = listOf("al resalah", "alresalah", "الرسالة")
        ),
        GlobalRankEntry(
            canonicalId = "karameesh",
            displayNameAr = "كراميش",
            origin = ChannelOrigin.ARABIC,
            primaryCategory = "أطفال",
            countryCode = "JO",
            globalScore = 67,
            shortCode = "كرمش",
            badgeColorHex = "#F97316",
            tvgIdPrefixes = listOf("karameesh."),
            matchPatterns = listOf("karameesh", "كراميش")
        ),
        GlobalRankEntry(
            canonicalId = "mazzika",
            displayNameAr = "مزيكا",
            origin = ChannelOrigin.ARABIC,
            primaryCategory = "موسيقى",
            countryCode = "EG",
            globalScore = 67,
            shortCode = "مزيك",
            badgeColorHex = "#E11D48",
            tvgIdPrefixes = listOf("mazzika."),
            matchPatterns = listOf("mazzika", "مزيكا")
        ),
        GlobalRankEntry(
            canonicalId = "aghanina",
            displayNameAr = "أغانينا / روتانا طرب",
            origin = ChannelOrigin.ARABIC,
            primaryCategory = "موسيقى",
            countryCode = "AE",
            globalScore = 66,
            shortCode = "طرب",
            badgeColorHex = "#D97706",
            tvgIdPrefixes = listOf("aghanina", "arabica"),
            matchPatterns = listOf("aghanina", "arabica tv", "روتانا طرب", "أغاني")
        ),
        GlobalRankEntry(
            canonicalId = "entv_dz",
            displayNameAr = "الجزائرية الأرضية / TV1",
            origin = ChannelOrigin.ARABIC,
            primaryCategory = "منوعات",
            countryCode = "DZ",
            globalScore = 66,
            shortCode = "TV1",
            badgeColorHex = "#047857",
            tvgIdPrefixes = listOf("entv.dz", "programme_national.dz", "canalalgerie.dz"),
            matchPatterns = listOf("entv", "programme national", "canal algerie")
        ),
        GlobalRankEntry(
            canonicalId = "al_aoula_ma",
            displayNameAr = "الأولى المغرب",
            origin = ChannelOrigin.ARABIC,
            primaryCategory = "منوعات",
            countryCode = "MA",
            globalScore = 65,
            shortCode = "SNRT",
            badgeColorHex = "#B91C1C",
            tvgIdPrefixes = listOf("alaoula.ma"),
            matchPatterns = listOf("al aoula", "الأولى")
        ),
        GlobalRankEntry(
            canonicalId = "medi1_tv",
            displayNameAr = "Medi 1 TV",
            origin = ChannelOrigin.ARABIC,
            primaryCategory = "أخبار",
            countryCode = "MA",
            globalScore = 65,
            shortCode = "MED1",
            badgeColorHex = "#0D9488",
            tvgIdPrefixes = listOf("medi1tv.ma", "medi1."),
            matchPatterns = listOf("medi 1", "medi1")
        ),
        GlobalRankEntry(
            canonicalId = "arryadia_ma",
            displayNameAr = "الرياضية المغرب",
            origin = ChannelOrigin.ARABIC,
            primaryCategory = "رياضة",
            countryCode = "MA",
            globalScore = 65,
            shortCode = "RMA",
            badgeColorHex = "#16A34A",
            tvgIdPrefixes = listOf("arryadia.ma"),
            matchPatterns = listOf("arryadia", "الرياضية")
        ),
        GlobalRankEntry(
            canonicalId = "sharjah_quran",
            displayNameAr = "إذاعة القرآن - الشارقة",
            origin = ChannelOrigin.ARABIC,
            primaryCategory = "دينية",
            countryCode = "AE",
            globalScore = 64,
            shortCode = "شارق",
            badgeColorHex = "#0F766E",
            tvgIdPrefixes = listOf("sharjahquran"),
            matchPatterns = listOf("sharjah quran", "القرآن - الشارقة")
        ),
        GlobalRankEntry(
            canonicalId = "samira_tv",
            displayNameAr = "سميرة TV",
            origin = ChannelOrigin.ARABIC,
            primaryCategory = "منوعات",
            countryCode = "DZ",
            globalScore = 63,
            shortCode = "سمير",
            badgeColorHex = "#EC4899",
            tvgIdPrefixes = listOf("samiratv.dz"),
            matchPatterns = listOf("samira tv", "samira")
        ),
        GlobalRankEntry(
            canonicalId = "el_bilad_dz",
            displayNameAr = "البلاد TV",
            origin = ChannelOrigin.ARABIC,
            primaryCategory = "أخبار",
            countryCode = "DZ",
            globalScore = 62,
            shortCode = "بلاد",
            badgeColorHex = "#0284C7",
            tvgIdPrefixes = listOf("elbilad.dz", "elbiladtv.dz"),
            matchPatterns = listOf("el bilad", "elbilad", "البلاد")
        ),
        GlobalRankEntry(
            canonicalId = "el_heddaf_dz",
            displayNameAr = "الهداف TV",
            origin = ChannelOrigin.ARABIC,
            primaryCategory = "رياضة",
            countryCode = "DZ",
            globalScore = 62,
            shortCode = "هداف",
            badgeColorHex = "#15803D",
            tvgIdPrefixes = listOf("elheddaf.dz"),
            matchPatterns = listOf("el heddaf", "elheddaf", "الهداف")
        ),
        GlobalRankEntry(
            canonicalId = "wataniya_tn",
            displayNameAr = "الوطنية التونسية 1",
            origin = ChannelOrigin.ARABIC,
            primaryCategory = "منوعات",
            countryCode = "TN",
            globalScore = 61,
            shortCode = "وطن1",
            badgeColorHex = "#DC2626",
            tvgIdPrefixes = listOf("watania1.tn", "elwatania1.tn"),
            matchPatterns = listOf("wataniya 1", "watania 1", "el watania")
        ),
        GlobalRankEntry(
            canonicalId = "nessma_tn",
            displayNameAr = "نسمة TV",
            origin = ChannelOrigin.ARABIC,
            primaryCategory = "منوعات",
            countryCode = "TN",
            globalScore = 60,
            shortCode = "نسمة",
            badgeColorHex = "#D97706",
            tvgIdPrefixes = listOf("nessma.tn"),
            matchPatterns = listOf("nessma tv", "nessma")
        ),
        GlobalRankEntry(
            canonicalId = "sahara_24",
            displayNameAr = "صحراء 24",
            origin = ChannelOrigin.ARABIC,
            primaryCategory = "أخبار",
            countryCode = "MR",
            globalScore = 58,
            shortCode = "S24",
            badgeColorHex = "#B45309",
            tvgIdPrefixes = listOf("sahara24.mr"),
            matchPatterns = listOf("sahara 24", "صحراء 24")
        ),
        GlobalRankEntry(
            canonicalId = "qatar_tv",
            displayNameAr = "تلفزيون قطر",
            origin = ChannelOrigin.ARABIC,
            primaryCategory = "منوعات",
            countryCode = "QA",
            globalScore = 60,
            shortCode = "QTV",
            badgeColorHex = "#881337",
            tvgIdPrefixes = listOf("qatartv.qa"),
            matchPatterns = listOf("qatar tv", "تلفزيون قطر")
        ),
        GlobalRankEntry(
            canonicalId = "al_iraqiya",
            displayNameAr = "العراقية",
            origin = ChannelOrigin.ARABIC,
            primaryCategory = "أخبار",
            countryCode = "IQ",
            globalScore = 61,
            shortCode = "عراق",
            badgeColorHex = "#15803D",
            tvgIdPrefixes = listOf("aliraqiya.iq"),
            matchPatterns = listOf("al iraqiya", "aliraqiya", "العراقية")
        )
    )

    val foreignEntries: List<GlobalRankEntry> = listOf(
        // --- Global News Leaders ---
        GlobalRankEntry(
            canonicalId = "bbc_news",
            displayNameAr = "BBC News",
            origin = ChannelOrigin.FOREIGN,
            primaryCategory = "أخبار",
            countryCode = "GB",
            globalScore = 100,
            shortCode = "BBC",
            badgeColorHex = "#B91C1C",
            tvgIdPrefixes = listOf("bbcnews.uk", "bbcworldnews"),
            matchPatterns = listOf("bbc news", "bbc world news", "bbc world")
        ),
        GlobalRankEntry(
            canonicalId = "cnn_intl",
            displayNameAr = "CNN International",
            origin = ChannelOrigin.FOREIGN,
            primaryCategory = "أخبار",
            countryCode = "US",
            globalScore = 99,
            shortCode = "CNN",
            badgeColorHex = "#DC2626",
            tvgIdPrefixes = listOf("cnninternational.us", "cnn.us", "cnn."),
            matchPatterns = listOf("cnn international", "cnn us", "cnn news", "cnn")
        ),
        GlobalRankEntry(
            canonicalId = "espn",
            displayNameAr = "ESPN",
            origin = ChannelOrigin.FOREIGN,
            primaryCategory = "رياضة",
            countryCode = "US",
            globalScore = 97,
            shortCode = "ESPN",
            badgeColorHex = "#DC2626",
            tvgIdPrefixes = listOf("espn.us", "espn2.us", "espndeportes"),
            matchPatterns = listOf("espn", "espn 2", "espn2")
        ),
        GlobalRankEntry(
            canonicalId = "nat_geo",
            displayNameAr = "National Geographic",
            origin = ChannelOrigin.FOREIGN,
            primaryCategory = "وثائقيات",
            countryCode = "US",
            globalScore = 96,
            shortCode = "NAT",
            badgeColorHex = "#CA8A04",
            tvgIdPrefixes = listOf("nationalgeographic.", "natgeo."),
            matchPatterns = listOf("national geographic", "nat geo")
        ),
        GlobalRankEntry(
            canonicalId = "hbo",
            displayNameAr = "HBO",
            origin = ChannelOrigin.FOREIGN,
            primaryCategory = "أفلام ومسلسلات",
            countryCode = "US",
            globalScore = 96,
            shortCode = "HBO",
            badgeColorHex = "#1E293B",
            tvgIdPrefixes = listOf("hbo.us", "hbo."),
            matchPatterns = listOf("hbo")
        ),
        GlobalRankEntry(
            canonicalId = "al_jazeera_en",
            displayNameAr = "Al Jazeera English",
            origin = ChannelOrigin.FOREIGN,
            primaryCategory = "أخبار",
            countryCode = "QA",
            globalScore = 95,
            shortCode = "AJE",
            badgeColorHex = "#D97706",
            tvgIdPrefixes = listOf("aljazeera.qa@english", "aljazeeraenglish"),
            matchPatterns = listOf("al jazeera english", "aljazeera english")
        ),
        GlobalRankEntry(
            canonicalId = "euronews",
            displayNameAr = "Euronews",
            origin = ChannelOrigin.FOREIGN,
            primaryCategory = "أخبار",
            countryCode = "FR",
            globalScore = 95,
            shortCode = "EURO",
            badgeColorHex = "#0284C7",
            tvgIdPrefixes = listOf("euronewsenglish.fr", "euronews."),
            matchPatterns = listOf("euronews english", "euronews")
        ),
        GlobalRankEntry(
            canonicalId = "discovery",
            displayNameAr = "Discovery Channel",
            origin = ChannelOrigin.FOREIGN,
            primaryCategory = "وثائقيات",
            countryCode = "US",
            globalScore = 94,
            shortCode = "DISC",
            badgeColorHex = "#0369A1",
            tvgIdPrefixes = listOf("discoverychannel.", "discovery."),
            matchPatterns = listOf("discovery channel", "discovery")
        ),
        GlobalRankEntry(
            canonicalId = "cartoon_network",
            displayNameAr = "Cartoon Network",
            origin = ChannelOrigin.FOREIGN,
            primaryCategory = "أطفال",
            countryCode = "US",
            globalScore = 94,
            shortCode = "CN",
            badgeColorHex = "#0EA5E9",
            tvgIdPrefixes = listOf("cartoonnetwork."),
            matchPatterns = listOf("cartoon network")
        ),
        GlobalRankEntry(
            canonicalId = "fox_news",
            displayNameAr = "Fox News",
            origin = ChannelOrigin.FOREIGN,
            primaryCategory = "أخبار",
            countryCode = "US",
            globalScore = 93,
            shortCode = "FOX",
            badgeColorHex = "#1E3A8A",
            tvgIdPrefixes = listOf("foxnewsinternational.us", "foxnews."),
            matchPatterns = listOf("fox news international", "fox news")
        ),
        GlobalRankEntry(
            canonicalId = "sky_news",
            displayNameAr = "Sky News",
            origin = ChannelOrigin.FOREIGN,
            primaryCategory = "أخبار",
            countryCode = "GB",
            globalScore = 93,
            shortCode = "SKY",
            badgeColorHex = "#DC2626",
            tvgIdPrefixes = listOf("skynews.uk", "skynews.ie"),
            matchPatterns = listOf("sky news")
        ),
        GlobalRankEntry(
            canonicalId = "france_24_en",
            displayNameAr = "France 24",
            origin = ChannelOrigin.FOREIGN,
            primaryCategory = "أخبار",
            countryCode = "FR",
            globalScore = 92,
            shortCode = "F24",
            badgeColorHex = "#0284C7",
            tvgIdPrefixes = listOf("france24.fr@english", "france24.fr@french"),
            matchPatterns = listOf("france 24 english", "france 24")
        ),
        GlobalRankEntry(
            canonicalId = "mtv",
            displayNameAr = "MTV",
            origin = ChannelOrigin.FOREIGN,
            primaryCategory = "موسيقى",
            countryCode = "US",
            globalScore = 92,
            shortCode = "MTV",
            badgeColorHex = "#E11D48",
            tvgIdPrefixes = listOf("mtv.us", "mtvclassic", "mtvhits", "mtvlive"),
            matchPatterns = listOf("mtv live", "mtv hits", "mtv classic", "mtv")
        ),
        GlobalRankEntry(
            canonicalId = "nickelodeon",
            displayNameAr = "Nickelodeon",
            origin = ChannelOrigin.FOREIGN,
            primaryCategory = "أطفال",
            countryCode = "US",
            globalScore = 91,
            shortCode = "NICK",
            badgeColorHex = "#F97316",
            tvgIdPrefixes = listOf("nickelodeon."),
            matchPatterns = listOf("nickelodeon", "nick jr")
        ),
        GlobalRankEntry(
            canonicalId = "dw_en",
            displayNameAr = "DW (Deutsche Welle)",
            origin = ChannelOrigin.FOREIGN,
            primaryCategory = "أخبار",
            countryCode = "DE",
            globalScore = 91,
            shortCode = "DW",
            badgeColorHex = "#1D4ED8",
            tvgIdPrefixes = listOf("dw.de@english", "dw.de"),
            matchPatterns = listOf("dw english", "deutsche welle", "dw news")
        ),
        GlobalRankEntry(
            canonicalId = "nhk_world",
            displayNameAr = "NHK World-Japan",
            origin = ChannelOrigin.FOREIGN,
            primaryCategory = "أخبار",
            countryCode = "JP",
            globalScore = 90,
            shortCode = "NHK",
            badgeColorHex = "#0369A1",
            tvgIdPrefixes = listOf("nhkworldjapan.jp", "nhkworldpremium.jp"),
            matchPatterns = listOf("nhk world", "nhk world-japan")
        ),
        GlobalRankEntry(
            canonicalId = "eurosport",
            displayNameAr = "Eurosport",
            origin = ChannelOrigin.FOREIGN,
            primaryCategory = "رياضة",
            countryCode = "FR",
            globalScore = 90,
            shortCode = "ESP",
            badgeColorHex = "#1D4ED8",
            tvgIdPrefixes = listOf("eurosport1.", "eurosport2.", "eurosport."),
            matchPatterns = listOf("eurosport 1", "eurosport 2", "eurosport")
        ),
        GlobalRankEntry(
            canonicalId = "sky_sports",
            displayNameAr = "Sky Sports",
            origin = ChannelOrigin.FOREIGN,
            primaryCategory = "رياضة",
            countryCode = "GB",
            globalScore = 90,
            shortCode = "SKYS",
            badgeColorHex = "#0284C7",
            tvgIdPrefixes = listOf("skysports"),
            matchPatterns = listOf("sky sports")
        ),
        GlobalRankEntry(
            canonicalId = "disney_channel",
            displayNameAr = "Disney Channel",
            origin = ChannelOrigin.FOREIGN,
            primaryCategory = "أطفال",
            countryCode = "US",
            globalScore = 90,
            shortCode = "DSNY",
            badgeColorHex = "#2563EB",
            tvgIdPrefixes = listOf("disneychannel.", "disneyjunior."),
            matchPatterns = listOf("disney channel", "disney junior")
        ),
        GlobalRankEntry(
            canonicalId = "cbs_tv",
            displayNameAr = "CBS News & Network",
            origin = ChannelOrigin.FOREIGN,
            primaryCategory = "أخبار",
            countryCode = "US",
            globalScore = 89,
            shortCode = "CBS",
            badgeColorHex = "#1E40AF",
            tvgIdPrefixes = listOf("cbsnews247.us", "cbsnews.", "cbs.us"),
            matchPatterns = listOf("cbs news 24/7", "cbs news", "cbs")
        ),
        GlobalRankEntry(
            canonicalId = "abc_news",
            displayNameAr = "ABC News Live",
            origin = ChannelOrigin.FOREIGN,
            primaryCategory = "أخبار",
            countryCode = "US",
            globalScore = 89,
            shortCode = "ABC",
            badgeColorHex = "#0F172A",
            tvgIdPrefixes = listOf("abcnewslive1.us", "abcnews."),
            matchPatterns = listOf("abc news live", "abc news")
        ),
        GlobalRankEntry(
            canonicalId = "nbc_news",
            displayNameAr = "NBC News NOW",
            origin = ChannelOrigin.FOREIGN,
            primaryCategory = "أخبار",
            countryCode = "US",
            globalScore = 89,
            shortCode = "NBC",
            badgeColorHex = "#0D9488",
            tvgIdPrefixes = listOf("nbcnewsnow.us", "nbcnews."),
            matchPatterns = listOf("nbc news now", "nbc news")
        ),
        GlobalRankEntry(
            canonicalId = "bloomberg",
            displayNameAr = "Bloomberg TV",
            origin = ChannelOrigin.FOREIGN,
            primaryCategory = "أخبار",
            countryCode = "US",
            globalScore = 88,
            shortCode = "BLM",
            badgeColorHex = "#475569",
            tvgIdPrefixes = listOf("bloombergoriginals.us", "bloombergtv.", "bloomberg."),
            matchPatterns = listOf("bloomberg television", "bloomberg originals", "bloomberg tv", "bloomberg")
        ),
        GlobalRankEntry(
            canonicalId = "bbc_one",
            displayNameAr = "BBC One",
            origin = ChannelOrigin.FOREIGN,
            primaryCategory = "منوعات",
            countryCode = "GB",
            globalScore = 88,
            shortCode = "BBC1",
            badgeColorHex = "#991B1B",
            tvgIdPrefixes = listOf("bbcone.uk"),
            matchPatterns = listOf("bbc one")
        ),
        GlobalRankEntry(
            canonicalId = "history_channel",
            displayNameAr = "History Channel",
            origin = ChannelOrigin.FOREIGN,
            primaryCategory = "وثائقيات",
            countryCode = "US",
            globalScore = 88,
            shortCode = "HIST",
            badgeColorHex = "#B45309",
            tvgIdPrefixes = listOf("history.", "historychannel."),
            matchPatterns = listOf("history channel")
        ),
        GlobalRankEntry(
            canonicalId = "cnbc",
            displayNameAr = "CNBC",
            origin = ChannelOrigin.FOREIGN,
            primaryCategory = "أخبار",
            countryCode = "US",
            globalScore = 87,
            shortCode = "CNBC",
            badgeColorHex = "#0369A1",
            tvgIdPrefixes = listOf("cnbc.us", "cnbceurope", "cnbcasia.sg"),
            matchPatterns = listOf("cnbc asia", "cnbc europe", "cnbc world", "cnbc")
        ),
        GlobalRankEntry(
            canonicalId = "fox_sports",
            displayNameAr = "Fox Sports",
            origin = ChannelOrigin.FOREIGN,
            primaryCategory = "رياضة",
            countryCode = "US",
            globalScore = 87,
            shortCode = "FS",
            badgeColorHex = "#1E3A8A",
            tvgIdPrefixes = listOf("foxsports"),
            matchPatterns = listOf("fox sports")
        ),
        GlobalRankEntry(
            canonicalId = "cgtn",
            displayNameAr = "CGTN",
            origin = ChannelOrigin.FOREIGN,
            primaryCategory = "أخبار",
            countryCode = "CN",
            globalScore = 86,
            shortCode = "CGTN",
            badgeColorHex = "#DC2626",
            tvgIdPrefixes = listOf("cgtn.cn"),
            matchPatterns = listOf("cgtn")
        ),
        GlobalRankEntry(
            canonicalId = "trt_world",
            displayNameAr = "TRT World",
            origin = ChannelOrigin.FOREIGN,
            primaryCategory = "أخبار",
            countryCode = "TR",
            globalScore = 86,
            shortCode = "TRTW",
            badgeColorHex = "#0284C7",
            tvgIdPrefixes = listOf("trtworld.tr"),
            matchPatterns = listOf("trt world")
        ),
        GlobalRankEntry(
            canonicalId = "bein_sports_intl",
            displayNameAr = "beIN Sports International",
            origin = ChannelOrigin.FOREIGN,
            primaryCategory = "رياضة",
            countryCode = "QA",
            globalScore = 86,
            shortCode = "beIN",
            badgeColorHex = "#5B21B6",
            tvgIdPrefixes = listOf("beinsportsxtra.us", "beinsportsenglish", "beinsports2.qa@france"),
            matchPatterns = listOf("bein sports xtra", "bein sports english", "bein sports")
        ),
        GlobalRankEntry(
            canonicalId = "red_bull_tv",
            displayNameAr = "Red Bull TV",
            origin = ChannelOrigin.FOREIGN,
            primaryCategory = "رياضة",
            countryCode = "AT",
            globalScore = 85,
            shortCode = "RBTV",
            badgeColorHex = "#DC2626",
            tvgIdPrefixes = listOf("redbulltv.at"),
            matchPatterns = listOf("red bull tv", "red bull")
        ),
        GlobalRankEntry(
            canonicalId = "animal_planet",
            displayNameAr = "Animal Planet",
            origin = ChannelOrigin.FOREIGN,
            primaryCategory = "وثائقيات",
            countryCode = "US",
            globalScore = 85,
            shortCode = "ANPL",
            badgeColorHex = "#15803D",
            tvgIdPrefixes = listOf("animalplanet."),
            matchPatterns = listOf("animal planet")
        ),
        GlobalRankEntry(
            canonicalId = "canal_plus",
            displayNameAr = "Canal+",
            origin = ChannelOrigin.FOREIGN,
            primaryCategory = "أفلام ومسلسلات",
            countryCode = "FR",
            globalScore = 85,
            shortCode = "C+",
            badgeColorHex = "#0F172A",
            tvgIdPrefixes = listOf("canalplus.fr", "canal+"),
            matchPatterns = listOf("canal+", "canal plus")
        ),
        GlobalRankEntry(
            canonicalId = "tf1",
            displayNameAr = "TF1",
            origin = ChannelOrigin.FOREIGN,
            primaryCategory = "منوعات",
            countryCode = "FR",
            globalScore = 84,
            shortCode = "TF1",
            badgeColorHex = "#1D4ED8",
            tvgIdPrefixes = listOf("tf1.fr"),
            matchPatterns = listOf("tf1")
        ),
        GlobalRankEntry(
            canonicalId = "univision",
            displayNameAr = "Univision",
            origin = ChannelOrigin.FOREIGN,
            primaryCategory = "منوعات",
            countryCode = "US",
            globalScore = 84,
            shortCode = "UNIV",
            badgeColorHex = "#0D9488",
            tvgIdPrefixes = listOf("univision."),
            matchPatterns = listOf("univision")
        ),
        GlobalRankEntry(
            canonicalId = "telemundo",
            displayNameAr = "Telemundo",
            origin = ChannelOrigin.FOREIGN,
            primaryCategory = "منوعات",
            countryCode = "US",
            globalScore = 83,
            shortCode = "TMD",
            badgeColorHex = "#E11D48",
            tvgIdPrefixes = listOf("telemundo."),
            matchPatterns = listOf("telemundo")
        ),
        GlobalRankEntry(
            canonicalId = "arte",
            displayNameAr = "ARTE",
            origin = ChannelOrigin.FOREIGN,
            primaryCategory = "وثائقيات",
            countryCode = "FR",
            globalScore = 83,
            shortCode = "ARTE",
            badgeColorHex = "#EA580C",
            tvgIdPrefixes = listOf("arte.fr", "arte.de"),
            matchPatterns = listOf("arte france", "arte deutsch", "arte")
        ),
        GlobalRankEntry(
            canonicalId = "aaj_tak",
            displayNameAr = "Aaj Tak",
            origin = ChannelOrigin.FOREIGN,
            primaryCategory = "أخبار",
            countryCode = "IN",
            globalScore = 83,
            shortCode = "AAJ",
            badgeColorHex = "#DC2626",
            tvgIdPrefixes = listOf("aajtak.in"),
            matchPatterns = listOf("aaj tak", "aajtak")
        ),
        GlobalRankEntry(
            canonicalId = "cgtn_doc",
            displayNameAr = "CGTN Documentary",
            origin = ChannelOrigin.FOREIGN,
            primaryCategory = "وثائقيات",
            countryCode = "CN",
            globalScore = 82,
            shortCode = "CGTD",
            badgeColorHex = "#B45309",
            tvgIdPrefixes = listOf("cgtndocumentary.cn"),
            matchPatterns = listOf("cgtn documentary")
        ),
        GlobalRankEntry(
            canonicalId = "amc",
            displayNameAr = "AMC",
            origin = ChannelOrigin.FOREIGN,
            primaryCategory = "أفلام ومسلسلات",
            countryCode = "US",
            globalScore = 82,
            shortCode = "AMC",
            badgeColorHex = "#334155",
            tvgIdPrefixes = listOf("amc.us", "amc."),
            matchPatterns = listOf("amc")
        ),
        GlobalRankEntry(
            canonicalId = "showtime",
            displayNameAr = "Showtime",
            origin = ChannelOrigin.FOREIGN,
            primaryCategory = "أفلام ومسلسلات",
            countryCode = "US",
            globalScore = 81,
            shortCode = "SHO",
            badgeColorHex = "#B91C1C",
            tvgIdPrefixes = listOf("showtime."),
            matchPatterns = listOf("showtime")
        ),
        GlobalRankEntry(
            canonicalId = "pbs_kids",
            displayNameAr = "PBS Kids",
            origin = ChannelOrigin.FOREIGN,
            primaryCategory = "أطفال",
            countryCode = "US",
            globalScore = 81,
            shortCode = "PBSK",
            badgeColorHex = "#16A34A",
            tvgIdPrefixes = listOf("pbskids."),
            matchPatterns = listOf("pbs kids")
        ),
        GlobalRankEntry(
            canonicalId = "vh1",
            displayNameAr = "VH1",
            origin = ChannelOrigin.FOREIGN,
            primaryCategory = "موسيقى",
            countryCode = "US",
            globalScore = 81,
            shortCode = "VH1",
            badgeColorHex = "#0284C7",
            tvgIdPrefixes = listOf("vh1."),
            matchPatterns = listOf("vh1")
        ),
        GlobalRankEntry(
            canonicalId = "trace_urban",
            displayNameAr = "Trace Urban",
            origin = ChannelOrigin.FOREIGN,
            primaryCategory = "موسيقى",
            countryCode = "FR",
            globalScore = 80,
            shortCode = "TRCE",
            badgeColorHex = "#E11D48",
            tvgIdPrefixes = listOf("traceurban."),
            matchPatterns = listOf("trace urban", "trace africa")
        ),
        GlobalRankEntry(
            canonicalId = "france_2",
            displayNameAr = "France 2",
            origin = ChannelOrigin.FOREIGN,
            primaryCategory = "منوعات",
            countryCode = "FR",
            globalScore = 80,
            shortCode = "FR2",
            badgeColorHex = "#DC2626",
            tvgIdPrefixes = listOf("france2.fr"),
            matchPatterns = listOf("france 2")
        ),
        GlobalRankEntry(
            canonicalId = "rai_1",
            displayNameAr = "Rai 1",
            origin = ChannelOrigin.FOREIGN,
            primaryCategory = "منوعات",
            countryCode = "IT",
            globalScore = 79,
            shortCode = "RAI1",
            badgeColorHex = "#0284C7",
            tvgIdPrefixes = listOf("rai1.it"),
            matchPatterns = listOf("rai 1")
        ),
        GlobalRankEntry(
            canonicalId = "rai_news",
            displayNameAr = "Rai News 24",
            origin = ChannelOrigin.FOREIGN,
            primaryCategory = "أخبار",
            countryCode = "IT",
            globalScore = 79,
            shortCode = "RAIN",
            badgeColorHex = "#0369A1",
            tvgIdPrefixes = listOf("rainews24.it"),
            matchPatterns = listOf("rai news 24", "rai news")
        ),
        GlobalRankEntry(
            canonicalId = "zdf",
            displayNameAr = "ZDF",
            origin = ChannelOrigin.FOREIGN,
            primaryCategory = "منوعات",
            countryCode = "DE",
            globalScore = 78,
            shortCode = "ZDF",
            badgeColorHex = "#EA580C",
            tvgIdPrefixes = listOf("zdf.de"),
            matchPatterns = listOf("zdf")
        ),
        GlobalRankEntry(
            canonicalId = "itv_1",
            displayNameAr = "ITV1",
            origin = ChannelOrigin.FOREIGN,
            primaryCategory = "منوعات",
            countryCode = "GB",
            globalScore = 78,
            shortCode = "ITV",
            badgeColorHex = "#0D9488",
            tvgIdPrefixes = listOf("itv1.uk", "itv.uk"),
            matchPatterns = listOf("itv1", "itv 1", "itv")
        ),
        GlobalRankEntry(
            canonicalId = "channel_4",
            displayNameAr = "Channel 4",
            origin = ChannelOrigin.FOREIGN,
            primaryCategory = "منوعات",
            countryCode = "GB",
            globalScore = 78,
            shortCode = "CH4",
            badgeColorHex = "#334155",
            tvgIdPrefixes = listOf("channel4.uk"),
            matchPatterns = listOf("channel 4")
        ),
        GlobalRankEntry(
            canonicalId = "tv5monde",
            displayNameAr = "TV5MONDE",
            origin = ChannelOrigin.FOREIGN,
            primaryCategory = "منوعات",
            countryCode = "FR",
            globalScore = 77,
            shortCode = "TV5",
            badgeColorHex = "#0284C7",
            tvgIdPrefixes = listOf("tv5monde"),
            matchPatterns = listOf("tv5monde", "tv5 monde")
        ),
        GlobalRankEntry(
            canonicalId = "boomerang",
            displayNameAr = "Boomerang",
            origin = ChannelOrigin.FOREIGN,
            primaryCategory = "أطفال",
            countryCode = "US",
            globalScore = 77,
            shortCode = "BOOM",
            badgeColorHex = "#0EA5E9",
            tvgIdPrefixes = listOf("boomerang."),
            matchPatterns = listOf("boomerang")
        ),
        GlobalRankEntry(
            canonicalId = "nasa_tv",
            displayNameAr = "NASA TV",
            origin = ChannelOrigin.FOREIGN,
            primaryCategory = "وثائقيات",
            countryCode = "US",
            globalScore = 77,
            shortCode = "NASA",
            badgeColorHex = "#1E3A8A",
            tvgIdPrefixes = listOf("nasatv.us", "nasa."),
            matchPatterns = listOf("nasa tv", "nasa+")
        ),
        GlobalRankEntry(
            canonicalId = "bbc_earth",
            displayNameAr = "BBC Earth",
            origin = ChannelOrigin.FOREIGN,
            primaryCategory = "وثائقيات",
            countryCode = "GB",
            globalScore = 76,
            shortCode = "ERTH",
            badgeColorHex = "#047857",
            tvgIdPrefixes = listOf("bbcearth."),
            matchPatterns = listOf("bbc earth")
        ),
        GlobalRankEntry(
            canonicalId = "vevo_music",
            displayNameAr = "VEVO",
            origin = ChannelOrigin.FOREIGN,
            primaryCategory = "موسيقى",
            countryCode = "US",
            globalScore = 76,
            shortCode = "VEVO",
            badgeColorHex = "#E11D48",
            tvgIdPrefixes = listOf("vevo"),
            matchPatterns = listOf("vevo")
        ),
        GlobalRankEntry(
            canonicalId = "nrj_hits",
            displayNameAr = "NRJ Hits",
            origin = ChannelOrigin.FOREIGN,
            primaryCategory = "موسيقى",
            countryCode = "FR",
            globalScore = 75,
            shortCode = "NRJ",
            badgeColorHex = "#DC2626",
            tvgIdPrefixes = listOf("nrjhits.fr"),
            matchPatterns = listOf("nrj hits")
        ),
        GlobalRankEntry(
            canonicalId = "ewtn",
            displayNameAr = "EWTN",
            origin = ChannelOrigin.FOREIGN,
            primaryCategory = "دينية",
            countryCode = "US",
            globalScore = 75,
            shortCode = "EWTN",
            badgeColorHex = "#0284C7",
            tvgIdPrefixes = listOf("ewtn."),
            matchPatterns = listOf("ewtn")
        ),
        GlobalRankEntry(
            canonicalId = "tbn",
            displayNameAr = "TBN",
            origin = ChannelOrigin.FOREIGN,
            primaryCategory = "دينية",
            countryCode = "US",
            globalScore = 74,
            shortCode = "TBN",
            badgeColorHex = "#0D9488",
            tvgIdPrefixes = listOf("tbn.us", "tbn."),
            matchPatterns = listOf("tbn")
        ),
        GlobalRankEntry(
            canonicalId = "peace_tv",
            displayNameAr = "Peace TV",
            origin = ChannelOrigin.FOREIGN,
            primaryCategory = "دينية",
            countryCode = "GB",
            globalScore = 73,
            shortCode = "PEAC",
            badgeColorHex = "#15803D",
            tvgIdPrefixes = listOf("peacetv."),
            matchPatterns = listOf("peace tv")
        ),
        GlobalRankEntry(
            canonicalId = "daystar",
            displayNameAr = "Daystar",
            origin = ChannelOrigin.FOREIGN,
            primaryCategory = "دينية",
            countryCode = "US",
            globalScore = 72,
            shortCode = "DYST",
            badgeColorHex = "#0369A1",
            tvgIdPrefixes = listOf("daystar."),
            matchPatterns = listOf("daystar")
        ),
        GlobalRankEntry(
            canonicalId = "olympic_channel",
            displayNameAr = "Olympic Channel",
            origin = ChannelOrigin.FOREIGN,
            primaryCategory = "رياضة",
            countryCode = "CH",
            globalScore = 76,
            shortCode = "OLYM",
            badgeColorHex = "#0284C7",
            tvgIdPrefixes = listOf("olympicchannel"),
            matchPatterns = listOf("olympic channel")
        ),
        GlobalRankEntry(
            canonicalId = "cna_news",
            displayNameAr = "CNA (Channel NewsAsia)",
            origin = ChannelOrigin.FOREIGN,
            primaryCategory = "أخبار",
            countryCode = "SG",
            globalScore = 75,
            shortCode = "CNA",
            badgeColorHex = "#DC2626",
            tvgIdPrefixes = listOf("cna.sg"),
            matchPatterns = listOf("channel newsasia", "cna")
        ),
        GlobalRankEntry(
            canonicalId = "sony_movies",
            displayNameAr = "Sony Movies",
            origin = ChannelOrigin.FOREIGN,
            primaryCategory = "أفلام ومسلسلات",
            countryCode = "US",
            globalScore = 75,
            shortCode = "SONY",
            badgeColorHex = "#475569",
            tvgIdPrefixes = listOf("sonymovies", "sonypix"),
            matchPatterns = listOf("sony movies", "sony pix")
        ),
        GlobalRankEntry(
            canonicalId = "film4",
            displayNameAr = "Film4",
            origin = ChannelOrigin.FOREIGN,
            primaryCategory = "أفلام ومسلسلات",
            countryCode = "GB",
            globalScore = 74,
            shortCode = "FLM4",
            badgeColorHex = "#B91C1C",
            tvgIdPrefixes = listOf("film4.uk"),
            matchPatterns = listOf("film4", "film 4")
        ),
        GlobalRankEntry(
            canonicalId = "globo",
            displayNameAr = "TV Globo",
            origin = ChannelOrigin.FOREIGN,
            primaryCategory = "منوعات",
            countryCode = "BR",
            globalScore = 77,
            shortCode = "GLBO",
            badgeColorHex = "#0284C7",
            tvgIdPrefixes = listOf("globo.br", "tvglobo.br"),
            matchPatterns = listOf("tv globo", "globo")
        )
    )

    val allEntries: List<GlobalRankEntry> = (arabicEntries + foreignEntries)
        .sortedByDescending { it.globalScore }

    private val entriesById: Map<String, GlobalRankEntry> = allEntries.associateBy { it.canonicalId }

    private val stripTagsRegex = Regex("""(\([^)]*\)|\[[^\]]*])""")
    private val stripQualitySuffixRegex = Regex("""\b(hd|sd|fhd|uhd|4k|1080p|720p|576p|480p|360p|hevc|backup|alt|live)\b""", RegexOption.IGNORE_CASE)
    private val multiSpaceRegex = Regex("""\s+""")

    // Flattened (entry, patternLength, regex) sorted by specificity (longest pattern first),
    // then score descending so "Al Jazeera Documentary" matches before "Al Jazeera".
    private data class TokenRule(
        val entry: GlobalRankEntry,
        val length: Int,
        val regex: Regex
    )

    private data class TvgPrefixRule(
        val entry: GlobalRankEntry,
        val prefix: String
    )

    private val arabicTvgRules: List<TvgPrefixRule> =
        arabicEntries.flatMap { e -> e.tvgIdPrefixes.map { TvgPrefixRule(e, it) } }
            .sortedWith(compareByDescending<TvgPrefixRule> { it.prefix.length }.thenByDescending { it.entry.globalScore })

    private val foreignTvgRules: List<TvgPrefixRule> =
        foreignEntries.flatMap { e -> e.tvgIdPrefixes.map { TvgPrefixRule(e, it) } }
            .sortedWith(compareByDescending<TvgPrefixRule> { it.prefix.length }.thenByDescending { it.entry.globalScore })

    private val arabicTokenRules: List<TokenRule> =
        arabicEntries.flatMap { e ->
            e.matchPatterns.map { p -> TokenRule(e, p.length, buildBoundaryRegex(p)) }
        }.sortedWith(compareByDescending<TokenRule> { it.length }.thenByDescending { it.entry.globalScore })

    private val foreignTokenRules: List<TokenRule> =
        foreignEntries.flatMap { e ->
            e.matchPatterns.map { p -> TokenRule(e, p.length, buildBoundaryRegex(p)) }
        }.sortedWith(compareByDescending<TokenRule> { it.length }.thenByDescending { it.entry.globalScore })

    private fun buildBoundaryRegex(pattern: String): Regex {
        val escaped = Regex.escape(pattern.lowercase(Locale.ROOT).trim())
        val hasArabic = pattern.any { it in '\u0600'..'\u06FF' }
        return if (hasArabic) {
            Regex(escaped)
        } else {
            Regex("""(?<![a-z0-9])$escaped(?![a-z0-9])""")
        }
    }

    /**
     * Cleans resolution/status suffixes such as "(1080p)", "[Geo-blocked]", "HD" for clean matching.
     */
    fun normalizeNameForMatching(name: String): String {
        return name
            .replace(stripTagsRegex, " ")
            .replace(stripQualitySuffixRegex, " ")
            .replace(multiSpaceRegex, " ")
            .trim()
            .lowercase(Locale.ROOT)
    }

    fun getEntryById(canonicalId: String): GlobalRankEntry? = entriesById[canonicalId]

    /**
     * Matches a [Channel] to its canonical global ranking entry if known.
     * Prefers exact `tvg-id` prefix matching before falling back to word-boundary name matching.
     */
    fun match(channel: Channel, isArabic: Boolean): GlobalMatch? {
        // Direct match if the channel's own ID equals a canonical ID
        entriesById[channel.id]?.let { entry ->
            if ((entry.origin == ChannelOrigin.ARABIC) == isArabic) {
                return GlobalMatch(entry, entry.globalScore)
            }
        }

        val tvgLower = channel.tvgId.trim().lowercase(Locale.ROOT)
        if (tvgLower.isNotEmpty()) {
            val tvgRules = if (isArabic) arabicTvgRules else foreignTvgRules
            for (rule in tvgRules) {
                if (tvgLower.startsWith(rule.prefix)) {
                    return GlobalMatch(rule.entry, rule.entry.globalScore)
                }
            }
        }

        val cleanName = normalizeNameForMatching(channel.name)
        if (cleanName.isNotEmpty()) {
            val tokenRules = if (isArabic) arabicTokenRules else foreignTokenRules
            for (rule in tokenRules) {
                if (rule.regex.containsMatchIn(cleanName)) {
                    return GlobalMatch(rule.entry, rule.entry.globalScore)
                }
            }
        }

        return null
    }

    /**
     * Computes a deterministic global popularity score (0..100) for any channel.
     * Known global brands get their curated score (58..100). Unknown channels receive
     * a modest baseline (15..38) derived from broadcast metadata (non-geo-blocked, 24/7,
     * adaptive HLS/DASH), never from user watch history or country bias.
     */
    fun scoreFor(channel: Channel, isArabic: Boolean): Int {
        val matched = match(channel, isArabic)
        if (matched != null) {
            return matched.score
        }
        val rawLower = channel.name.lowercase(Locale.ROOT)
        var baseline = when {
            channel.qualityHint.equals("HLS", ignoreCase = true) ||
                channel.qualityHint.contains("p", ignoreCase = true) -> 30
            channel.qualityHint.equals("DASH", ignoreCase = true) -> 26
            channel.qualityHint.equals("TS", ignoreCase = true) -> 22
            else -> 20
        }
        if (rawLower.contains("geo-blocked")) baseline -= 8
        if (rawLower.contains("not 24/7")) baseline -= 6
        if (channel.countryCode.isNotEmpty()) baseline += 3
        return baseline.coerceIn(10, 40)
    }

    /**
     * Returns curated reference entries for a given origin and optional category,
     * ordered strictly by global popularity score descending.
     */
    fun referenceList(origin: ChannelOrigin, category: String? = null): List<GlobalRankEntry> {
        val base = when (origin) {
            ChannelOrigin.ARABIC -> arabicEntries
            ChannelOrigin.FOREIGN -> foreignEntries
            ChannelOrigin.ALL -> allEntries
        }
        val filtered = if (category.isNullOrBlank()) {
            base
        } else {
            base.filter { it.primaryCategory == category }
        }
        return filtered.sortedWith(
            compareByDescending<GlobalRankEntry> { it.globalScore }
                .thenBy { it.displayNameAr }
        )
    }
}
