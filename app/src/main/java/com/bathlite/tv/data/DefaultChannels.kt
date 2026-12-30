package com.bathlite.tv.data

import com.bathlite.tv.model.Channel

/**
 * Curated list of verified, free-to-air public HLS broadcasts.
 * All streams were checked for HTTP 200 availability and adaptive low-bitrate tiers.
 */
object DefaultChannels {

    const val PRESET_WORLD_URL = "https://iptv-org.github.io/iptv/index.m3u"
    const val PRESET_DZ_URL = "https://iptv-org.github.io/iptv/countries/dz.m3u"
    const val PRESET_AR_URL = "https://iptv-org.github.io/iptv/languages/ara.m3u"
    const val PRESET_NEWS_URL = "https://raw.githubusercontent.com/Free-TV/IPTV/master/playlists/playlist_zz_news_ar.m3u8"

    val list: List<Channel> = listOf(
        Channel(
            id = "al24_news",
            name = "AL24 News - الجزائر الدولية",
            url = "https://cdn.live.easybroadcast.io/abr_corp/66_al24_u4yga6h/playlist.m3u8",
            category = "الجزائر",
            shortCode = "AL24",
            badgeColorHex = "#0D9488",
            qualityHint = "240p+",
            countryCode = "DZ"
        ),
        Channel(
            id = "al_arabiya",
            name = "العربية",
            url = "https://live.alarabiya.net/alarabiapublish/alarabiya.smil/playlist.m3u8",
            category = "أخبار",
            shortCode = "عربية",
            badgeColorHex = "#7C3AED",
            qualityHint = "240p•328k",
            countryCode = "SA"
        ),
        Channel(
            id = "asharq_news",
            name = "الشرق للأخبار",
            url = "https://live-news.asharq.com/asharq.m3u8",
            category = "أخبار",
            shortCode = "الشرق",
            badgeColorHex = "#0284C7",
            qualityHint = "صوت•240p+",
            countryCode = "SA"
        ),
        Channel(
            id = "al_jazeera",
            name = "الجزيرة",
            url = "https://live-hls-web-aja.getaj.net/AJA/index.m3u8",
            category = "أخبار",
            shortCode = "AJ",
            badgeColorHex = "#D97706",
            qualityHint = "360p+",
            countryCode = "QA"
        ),
        Channel(
            id = "al_hadath",
            name = "الحدث",
            url = "https://live.alarabiya.net/alarabiapublish/alhadath.smil/playlist.m3u8",
            category = "أخبار",
            shortCode = "الحدث",
            badgeColorHex = "#DC2626",
            qualityHint = "240p+",
            countryCode = "SA"
        ),
        Channel(
            id = "sky_news_ar",
            name = "سكاي نيوز عربية",
            url = "https://stream.skynewsarabia.com/hls/sna.m3u8",
            category = "أخبار",
            shortCode = "SNA",
            badgeColorHex = "#E11D48",
            qualityHint = "234p+",
            countryCode = "AE"
        ),
        Channel(
            id = "dw_arabic",
            name = "DW عربية",
            url = "https://dwamdstream103.akamaized.net/hls/live/2015526/dwstream103/index.m3u8",
            category = "أخبار",
            shortCode = "DW",
            badgeColorHex = "#2563EB",
            qualityHint = "270p+",
            countryCode = "DE"
        ),
        Channel(
            id = "al_araby_1",
            name = "التلفزيون العربي 1",
            url = "https://live.kwikmotion.com/alaraby1live/alaraby_abr/playlist.m3u8",
            category = "أخبار",
            shortCode = "عربي1",
            badgeColorHex = "#059669",
            qualityHint = "240p+",
            countryCode = "QA"
        ),
        Channel(
            id = "rt_arabic",
            name = "RT عربية",
            url = "https://rt-arb.rttv.com/dvr/rtarab/playlist.m3u8",
            category = "أخبار",
            shortCode = "RT",
            badgeColorHex = "#4F46E5",
            qualityHint = "360p+",
            countryCode = "RU"
        ),
        Channel(
            id = "france24_ar",
            name = "فرانس 24 عربية",
            url = "https://live.france24.com/hls/live/2037222-b/F24_AR_HI_HLS/master_5000.m3u8",
            category = "أخبار",
            shortCode = "F24",
            badgeColorHex = "#0EA5E9",
            qualityHint = "HLS",
            countryCode = "FR"
        ),
        Channel(
            id = "sahara_24",
            name = "صحراء 24",
            url = "https://live.saharamedias.net:3317/live/shara24live.m3u8",
            category = "أخبار",
            shortCode = "S24",
            badgeColorHex = "#B45309",
            qualityHint = "HLS",
            countryCode = "MR"
        ),
        Channel(
            id = "al_araby_2",
            name = "العربي 2",
            url = "https://live.kwikmotion.com/alaraby2live/alaraby2.smil/playlist.m3u8",
            category = "منوعات",
            shortCode = "عربي2",
            badgeColorHex = "#10B981",
            qualityHint = "480p+",
            countryCode = "QA"
        ),
        Channel(
            id = "qatar_quran",
            name = "القرآن الكريم - قطر",
            url = "https://qatartv.akamaized.net/hls/live/20000612/qtvquran/master.m3u8",
            category = "دينية",
            shortCode = "قرآن",
            badgeColorHex = "#15803D",
            qualityHint = "360p+",
            countryCode = "QA"
        ),
        Channel(
            id = "makkah_tv",
            name = "قناة مكة المكرمة",
            url = "https://media2.streambrothers.com:1936/8122/8122/playlist.m3u8",
            category = "دينية",
            shortCode = "مكة",
            badgeColorHex = "#166534",
            qualityHint = "مباشر",
            countryCode = "SA"
        ),
        Channel(
            id = "sharjah_quran",
            name = "إذاعة القرآن - الشارقة",
            url = "https://live.kwikmotion.com/smcquranlive/quranradiolive/playlist.m3u8",
            category = "دينية",
            shortCode = "إذاعة",
            badgeColorHex = "#0F766E",
            qualityHint = "صوت خفيف",
            countryCode = "AE"
        )
    )
}
