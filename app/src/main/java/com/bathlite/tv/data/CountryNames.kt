package com.bathlite.tv.data

import java.util.Locale

/**
 * Provides concise Arabic display names for ISO country codes extracted from iptv-org playlists.
 */
object CountryNames {

    private val arabicLocale = Locale("ar")

    private val overrides = mapOf(
        "DZ" to "الجزائر",
        "MA" to "المغرب",
        "TN" to "تونس",
        "LY" to "ليبيا",
        "MR" to "موريتانيا",
        "EG" to "مصر",
        "SD" to "السودان",
        "SA" to "السعودية",
        "AE" to "الإمارات",
        "QA" to "قطر",
        "KW" to "الكويت",
        "BH" to "البحرين",
        "OM" to "عُمان",
        "YE" to "اليمن",
        "IQ" to "العراق",
        "SY" to "سوريا",
        "LB" to "لبنان",
        "JO" to "الأردن",
        "PS" to "فلسطين",
        "SO" to "الصومال",
        "DJ" to "جيبوتي",
        "KM" to "جزر القمر",
        "UK" to "بريطانيا",
        "GB" to "بريطانيا",
        "US" to "أمريكا",
        "FR" to "فرنسا",
        "ES" to "إسبانيا",
        "IT" to "إيطاليا",
        "DE" to "ألمانيا",
        "TR" to "تركيا",
        "RU" to "روسيا",
        "CN" to "الصين",
        "IN" to "الهند",
        "JP" to "اليابان",
        "KR" to "كوريا الجنوبية",
        "BR" to "البرازيل",
        "CA" to "كندا",
        "AU" to "أستراليا",
        "NL" to "هولندا",
        "BE" to "بلجيكا",
        "CH" to "سويسرا",
        "SE" to "السويد",
        "NO" to "النرويج",
        "PT" to "البرتغال",
        "PL" to "بولندا",
        "UA" to "أوكرانيا",
        "RO" to "رومانيا",
        "GR" to "اليونان",
        "MX" to "المكسيك",
        "AR" to "الأرجنتين",
        "CO" to "كولومبيا",
        "CL" to "تشيلي",
        "PE" to "بيرو",
        "ID" to "إندونيسيا",
        "MY" to "ماليزيا",
        "PK" to "باكستان",
        "IR" to "إيران"
    )

    fun displayName(code: String): String {
        val upper = code.trim().uppercase(Locale.ROOT)
        if (upper.isEmpty()) return "غير محدد"
        overrides[upper]?.let { return it }
        val localized = Locale("", upper).getDisplayCountry(arabicLocale)
        return if (localized.isNotBlank() && !localized.equals(upper, ignoreCase = true)) {
            localized
        } else {
            upper
        }
    }

    fun flagEmoji(code: String): String {
        val normalized = when (val upper = code.trim().uppercase(Locale.ROOT)) {
            "UK" -> "GB"
            else -> upper
        }
        if (normalized.length != 2 || normalized[0] !in 'A'..'Z' || normalized[1] !in 'A'..'Z') {
            return ""
        }
        val first = Character.codePointAt(normalized, 0) - 'A'.code + 0x1F1E6
        val second = Character.codePointAt(normalized, 1) - 'A'.code + 0x1F1E6
        return String(Character.toChars(first)) + String(Character.toChars(second))
    }

    val priorityOrder = listOf(
        "DZ", "MA", "TN", "LY", "EG", "SA", "AE", "QA", "KW", "IQ", "JO", "LB", "PS", "SY",
        "YE", "OM", "BH", "SD", "MR", "FR", "UK", "GB", "US", "ES", "IT", "DE", "TR"
    )
}
