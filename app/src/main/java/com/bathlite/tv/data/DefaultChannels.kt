package com.bathlite.tv.data

import com.bathlite.tv.model.Channel

/**
 * Curated list of verified, free-to-air public HLS broadcasts covering both Arabic
 * and international/foreign networks so global rankings are populated immediately
 * from first launch (even before importing the 10,000+ channel iptv-org index).
 */
object DefaultChannels {
    const val TV96_MATCHES_URL = "https://my.tv96.org/?m=1"
    const val PRESET_WORLD_URL = "https://iptv-org.github.io/iptv/index.m3u"
    const val PRESET_DZ_URL = "https://iptv-org.github.io/iptv/countries/dz.m3u"
    const val PRESET_AR_URL = "https://iptv-org.github.io/iptv/languages/ara.m3u"
    const val PRESET_NEWS_URL = "https://raw.githubusercontent.com/Free-TV/IPTV/master/playlists/playlist_zz_news_ar.m3u8"

    val list: List<Channel> = listOf(
        // === Arabic Free-to-Air ===
        Channel(
            id = "al_jazeera",
            name = "الجزيرة",
            url = "https://live-hls-web-aja.getaj.net/AJA/index.m3u8",
            category = "أخبار",
            shortCode = "AJ",
            badgeColorHex = "#D97706",
            qualityHint = "360p+",
            countryCode = "QA",
            tvgId = "AlJazeera.qa@Arabic"
        ),
        Channel(
            id = "al_arabiya",
            name = "العربية",
            url = "https://live.alarabiya.net/alarabiapublish/alarabiya.smil/playlist.m3u8",
            category = "أخبار",
            shortCode = "عربية",
            badgeColorHex = "#7C3AED",
            qualityHint = "240p•328k",
            countryCode = "SA",
            tvgId = "AlArabiya.sa@SD"
        ),
        Channel(
            id = "al_hadath",
            name = "الحدث",
            url = "https://live.alarabiya.net/alarabiapublish/alhadath.smil/playlist.m3u8",
            category = "أخبار",
            shortCode = "الحدث",
            badgeColorHex = "#DC2626",
            qualityHint = "240p+",
            countryCode = "SA",
            tvgId = "AlHadath.sa@SD"
        ),
        Channel(
            id = "sky_news_ar",
            name = "سكاي نيوز عربية",
            url = "https://stream.skynewsarabia.com/hls/sna.m3u8",
            category = "أخبار",
            shortCode = "SNA",
            badgeColorHex = "#E11D48",
            qualityHint = "234p+",
            countryCode = "AE",
            tvgId = "SkyNewsArabia.ae@HD"
        ),
        Channel(
            id = "asharq_news",
            name = "الشرق للأخبار",
            url = "https://live-news.asharq.com/asharq.m3u8",
            category = "أخبار",
            shortCode = "الشرق",
            badgeColorHex = "#0284C7",
            qualityHint = "صوت•240p+",
            countryCode = "SA",
            tvgId = "AsharqNews.sa@SD"
        ),
        Channel(
            id = "al_arabiya_business",
            name = "العربية Business",
            url = "https://live.alarabiya.net/alarabiapublish/aswaaq.smil/playlist.m3u8",
            category = "أخبار",
            shortCode = "BIZ",
            badgeColorHex = "#6D28D9",
            qualityHint = "HLS",
            countryCode = "AE",
            tvgId = "AlArabiyaBusiness.ae@SD"
        ),
        Channel(
            id = "cnbc_arabia",
            name = "CNBC عربية",
            url = "https://cnbc-live.akamaized.net/cnbc/master.m3u8",
            category = "أخبار",
            shortCode = "CNBC",
            badgeColorHex = "#0369A1",
            qualityHint = "HLS",
            countryCode = "AE",
            tvgId = "CNBCArabiya.ae@SD"
        ),
        Channel(
            id = "al_araby_1",
            name = "التلفزيون العربي 1",
            url = "https://live.kwikmotion.com/alaraby1live/alaraby_abr/playlist.m3u8",
            category = "أخبار",
            shortCode = "عربي1",
            badgeColorHex = "#059669",
            qualityHint = "240p+",
            countryCode = "QA",
            tvgId = "AlAraby1.qa@SD"
        ),
        Channel(
            id = "france24_ar",
            name = "فرانس 24 عربية",
            url = "https://live.france24.com/hls/live/2037222-b/F24_AR_HI_HLS/master_5000.m3u8",
            category = "أخبار",
            shortCode = "F24",
            badgeColorHex = "#0EA5E9",
            qualityHint = "HLS",
            countryCode = "FR",
            tvgId = "France24.fr@Arabic"
        ),
        Channel(
            id = "dw_arabic",
            name = "DW عربية",
            url = "https://dwamdstream103.akamaized.net/hls/live/2015526/dwstream103/index.m3u8",
            category = "أخبار",
            shortCode = "DW",
            badgeColorHex = "#2563EB",
            qualityHint = "270p+",
            countryCode = "DE",
            tvgId = "DW.de@Arabic"
        ),
        Channel(
            id = "rt_arabic",
            name = "RT عربية",
            url = "https://rt-arb.rttv.com/dvr/rtarab/playlist.m3u8",
            category = "أخبار",
            shortCode = "RT",
            badgeColorHex = "#4F46E5",
            qualityHint = "360p+",
            countryCode = "RU",
            tvgId = "RTArabic.ru@SD"
        ),
        Channel(
            id = "al24_news",
            name = "AL24 News - الجزائر الدولية",
            url = "https://cdn.live.easybroadcast.io/abr_corp/66_al24_u4yga6h/playlist.m3u8",
            category = "الجزائر",
            shortCode = "AL24",
            badgeColorHex = "#0D9488",
            qualityHint = "240p+",
            countryCode = "DZ",
            tvgId = "AL24News.dz@SD"
        ),
        Channel(
            id = "sahara_24",
            name = "صحراء 24",
            url = "https://live.saharamedias.net:3317/live/shara24live.m3u8",
            category = "أخبار",
            shortCode = "S24",
            badgeColorHex = "#B45309",
            qualityHint = "HLS",
            countryCode = "MR",
            tvgId = "Sahara24.mr@SD"
        ),
        Channel(
            id = "rotana_cinema",
            name = "روتانا سينما",
            url = "https://r.eu.cdn-redge.media/livehls/oeu/mt/live/rotana_cinema/live.livx/playlist.m3u8",
            category = "أفلام ومسلسلات",
            shortCode = "RCIN",
            badgeColorHex = "#15803D",
            qualityHint = "HLS",
            countryCode = "SA",
            tvgId = "RotanaCinemaKSA.sa@SD"
        ),
        Channel(
            id = "rotana_classic",
            name = "روتانا كلاسيك",
            url = "https://r.eu.cdn-redge.media/livehls/oeu/mt/live/rotana_classic/live.livx/playlist.m3u8",
            category = "أفلام ومسلسلات",
            shortCode = "RCLS",
            badgeColorHex = "#0F766E",
            qualityHint = "HLS",
            countryCode = "SA",
            tvgId = "RotanaClassic.sa@SD"
        ),
        Channel(
            id = "al_araby_2",
            name = "العربي 2",
            url = "https://live.kwikmotion.com/alaraby2live/alaraby2.smil/playlist.m3u8",
            category = "منوعات",
            shortCode = "عربي2",
            badgeColorHex = "#10B981",
            qualityHint = "480p+",
            countryCode = "QA",
            tvgId = "AlAraby2.qa@SD"
        ),
        Channel(
            id = "makkah_tv",
            name = "قناة مكة المكرمة",
            url = "https://media2.streambrothers.com:1936/8122/8122/playlist.m3u8",
            category = "دينية",
            shortCode = "مكة",
            badgeColorHex = "#166534",
            qualityHint = "مباشر",
            countryCode = "SA",
            tvgId = "MakkahTV.sa@SD"
        ),
        Channel(
            id = "qatar_quran",
            name = "القرآن الكريم - قطر",
            url = "https://qatartv.akamaized.net/hls/live/20000612/qtvquran/master.m3u8",
            category = "دينية",
            shortCode = "قرآن",
            badgeColorHex = "#15803D",
            qualityHint = "360p+",
            countryCode = "QA",
            tvgId = "QatarQuran.qa@SD"
        ),
        Channel(
            id = "sharjah_quran",
            name = "إذاعة القرآن - الشارقة",
            url = "https://live.kwikmotion.com/smcquranlive/quranradiolive/playlist.m3u8",
            category = "دينية",
            shortCode = "إذاعة",
            badgeColorHex = "#0F766E",
            qualityHint = "صوت خفيف",
            countryCode = "AE",
            tvgId = "SharjahQuran.ae@SD"
        ),

        // === Foreign / International Verified Free-to-Air ===
        Channel(
            id = "al_jazeera_en",
            name = "Al Jazeera English",
            url = "https://live-hls-apps-aje-fa.getaj.net/AJE/index.m3u8",
            category = "أخبار",
            shortCode = "AJE",
            badgeColorHex = "#D97706",
            qualityHint = "HLS",
            countryCode = "QA",
            tvgId = "AlJazeera.qa@English"
        ),
        Channel(
            id = "euronews_en",
            name = "Euronews English",
            url = "https://jmp2.uk/plu-61de96114757070008d33cae.m3u8",
            category = "أخبار",
            shortCode = "EURO",
            badgeColorHex = "#0284C7",
            qualityHint = "HLS",
            countryCode = "FR",
            tvgId = "EuronewsEnglish.fr@SD"
        ),
        Channel(
            id = "france24_en",
            name = "France 24 English",
            url = "https://france24.lls.pbs.org/index.m3u8",
            category = "أخبار",
            shortCode = "F24E",
            badgeColorHex = "#0284C7",
            qualityHint = "HLS",
            countryCode = "FR",
            tvgId = "France24.fr@English"
        ),
        Channel(
            id = "dw_en",
            name = "DW English",
            url = "https://amg01644-amg01644c1-amgplt0343.playout.now3.amagi.tv/ts-eu-w1-n2/playlist/amg01644-amg01644c1-amgplt0343/playlist.m3u8",
            category = "أخبار",
            shortCode = "DWEN",
            badgeColorHex = "#1D4ED8",
            qualityHint = "HLS",
            countryCode = "DE",
            tvgId = "DW.de@English"
        ),
        Channel(
            id = "abc_news_live",
            name = "ABC News Live",
            url = "https://abcnews-livestreams.akamaized.net/out/v1/42a9b78d0a1f4b6599bbdfb1ae512bc4/abcn-live-01-cmaf-manifest/abcn-live-01-index.m3u8",
            category = "أخبار",
            shortCode = "ABC",
            badgeColorHex = "#334155",
            qualityHint = "HLS",
            countryCode = "US",
            tvgId = "ABCNewsLive1.us@SD"
        ),
        Channel(
            id = "cbs_news_247",
            name = "CBS News 24/7",
            url = "https://jmp2.uk/plu-6350fdd266e9ea0007bedec5.m3u8",
            category = "أخبار",
            shortCode = "CBS",
            badgeColorHex = "#1E40AF",
            qualityHint = "HLS",
            countryCode = "US",
            tvgId = "CBSNews247.us@SD"
        ),
        Channel(
            id = "bloomberg_orig",
            name = "Bloomberg TV Originals",
            url = "https://bloomberg.com/media-manifest/streams/qt.m3u8",
            category = "أخبار",
            shortCode = "BLM",
            badgeColorHex = "#475569",
            qualityHint = "HLS",
            countryCode = "US",
            tvgId = "BloombergOriginals.us@US"
        ),
        Channel(
            id = "cgtn_en",
            name = "CGTN",
            url = "https://amg00405-rakutentv-cgtn-rakuten-i9tar.amagi.tv/master.m3u8",
            category = "أخبار",
            shortCode = "CGTN",
            badgeColorHex = "#DC2626",
            qualityHint = "HLS",
            countryCode = "CN",
            tvgId = "CGTN.cn@SD"
        ),
        Channel(
            id = "cgtn_doc",
            name = "CGTN Documentary",
            url = "https://amg00405-rakutentv-cgtndocumentary-rakuten-0ql8j.amagi.tv/master.m3u8",
            category = "وثائقيات",
            shortCode = "CGTD",
            badgeColorHex = "#B45309",
            qualityHint = "HLS",
            countryCode = "CN",
            tvgId = "CGTNDocumentary.cn@SD"
        ),
        Channel(
            id = "red_bull_tv",
            name = "Red Bull TV",
            url = "https://3ea22335.wurl.com/master/f36d25e7e52f1ba8d7e56eb859c636563214f541/UmFrdXRlblRWLWdiX1JlZEJ1bGxUVl9ITFM/playlist.m3u8",
            category = "رياضة",
            shortCode = "RBTV",
            badgeColorHex = "#DC2626",
            qualityHint = "HLS",
            countryCode = "AT",
            tvgId = "RedBullTV.at@EUMENA"
        )
    )
}
