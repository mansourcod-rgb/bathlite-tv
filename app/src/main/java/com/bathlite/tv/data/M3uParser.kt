package com.bathlite.tv.data

import com.bathlite.tv.model.Channel
import java.io.BufferedReader
import java.io.StringReader
import java.security.MessageDigest
import java.util.Locale

object M3uParser {

    private val palette = listOf(
        "#0D9488", "#0284C7", "#7C3AED", "#D97706",
        "#059669", "#2563EB", "#DC2626", "#4F46E5",
        "#0F766E", "#B45309", "#15803D", "#E11D48"
    )

    private val groupTitleRegex = Regex("""group-title="([^"]*)"""")
    private val tvgNameRegex = Regex("""tvg-name="([^"]*)"""")
    private val tvgIdRegex = Regex("""tvg-id="([^"]*)"""")
    private val httpReferrerAttrRegex = Regex("""http-referrer="([^"]*)"""", RegexOption.IGNORE_CASE)
    private val httpUserAgentAttrRegex = Regex("""http-user-agent="([^"]*)"""", RegexOption.IGNORE_CASE)
    private val countryFromIdRegex = Regex("""\.([a-zA-Z]{2})(?:@|$)""")
    private val xtreamNumericUrlRegex = Regex("""^https?://[^/]+/[^/]+/[^/]+/\d+/?$""", RegexOption.IGNORE_CASE)
    private val cleanShortCodeRegex = Regex("""[^\p{L}\p{N}\s]""")
    private val whitespaceRegex = Regex("""\s+""")

    fun parse(
        content: String,
        fallbackCategory: String = "مخصصة",
        sourceUrl: String = ""
    ): List<Channel> {
        return BufferedReader(StringReader(content)).use { reader ->
            parseReader(reader, fallbackCategory, sourceUrl)
        }
    }

    /**
     * Streams M3U entries line-by-line so huge playlists (e.g. iptv-org index.m3u with 11,000+ channels)
     * can be parsed directly from network or file streams without holding the raw text in RAM.
     */
    fun parseReader(
        reader: BufferedReader,
        fallbackCategory: String = "مخصصة",
        sourceUrl: String = "",
        onProgress: ((parsedCount: Int) -> Unit)? = null
    ): List<Channel> {
        val result = ArrayList<Channel>(256)
        val seenUrls = HashSet<String>(512)
        val sha256 = MessageDigest.getInstance("SHA-256")

        var pendingName: String? = null
        var pendingCategory: String = fallbackCategory
        var pendingRawGroup: String = ""
        var pendingCountry: String = ""
        var pendingTvgId: String = ""
        var pendingReferrer: String? = null
        var pendingUserAgent: String? = null

        var lineCount = 0

        fun resetPending() {
            pendingName = null
            pendingCategory = fallbackCategory
            pendingRawGroup = ""
            pendingCountry = ""
            pendingTvgId = ""
            pendingReferrer = null
            pendingUserAgent = null
        }

        while (true) {
            val rawLine = reader.readLine() ?: break
            val line = rawLine.trim().let {
                if (it.startsWith("\uFEFF")) it.substring(1).trim() else it
            }
            if (line.isEmpty()) continue
            lineCount++

            when {
                line.startsWith("#EXTINF:", ignoreCase = true) -> {
                    resetPending()
                    val commaIndex = findCommaOutsideQuotes(line)
                    val titleAfterComma = if (commaIndex != -1 && commaIndex < line.length - 1) {
                        line.substring(commaIndex + 1).trim()
                    } else ""
                    val headerPart = if (commaIndex != -1) line.substring(0, commaIndex) else line

                    val tvgName = tvgNameRegex.find(headerPart)?.groupValues?.getOrNull(1)?.trim().orEmpty()
                    pendingName = titleAfterComma.ifEmpty { tvgName }.ifEmpty { null }

                    val rawGroup = groupTitleRegex.find(headerPart)?.groupValues?.getOrNull(1)?.trim().orEmpty()
                    pendingRawGroup = rawGroup

                    val tvgId = tvgIdRegex.find(headerPart)?.groupValues?.getOrNull(1)?.trim().orEmpty()
                    pendingTvgId = tvgId
                    pendingCountry = extractCountryCode(tvgId).ifEmpty {
                        inferCountryFromMetadata(rawGroup, pendingName.orEmpty())
                    }

                    pendingReferrer = httpReferrerAttrRegex.find(headerPart)
                        ?.groupValues?.getOrNull(1)?.trim()?.takeIf { it.isNotEmpty() }
                    pendingUserAgent = httpUserAgentAttrRegex.find(headerPart)
                        ?.groupValues?.getOrNull(1)?.trim()?.takeIf { it.isNotEmpty() }

                    pendingCategory = mapCategory(rawGroup, pendingCountry, fallbackCategory)
                }

                line.startsWith("#EXTVLCOPT:", ignoreCase = true) -> {
                    val opt = line.substring("#EXTVLCOPT:".length).trim()
                    when {
                        opt.startsWith("http-referrer=", ignoreCase = true) -> {
                            val value = opt.substring("http-referrer=".length).trim()
                            if (value.isNotEmpty()) pendingReferrer = value
                        }
                        opt.startsWith("http-user-agent=", ignoreCase = true) -> {
                            val value = opt.substring("http-user-agent=".length).trim()
                            if (value.isNotEmpty()) pendingUserAgent = value
                        }
                    }
                }

                line.startsWith("#") -> continue

                line.startsWith("http://", ignoreCase = true) ||
                    line.startsWith("https://", ignoreCase = true) -> {
                    // Skip YouTube/non-direct web page links that ExoPlayer can't directly stream
                    if (line.contains("youtube.com", ignoreCase = true) ||
                        line.contains("youtu.be", ignoreCase = true)
                    ) {
                        resetPending()
                        continue
                    }

                    if (seenUrls.add(line)) {
                        val name = pendingName ?: extractNameFromUrl(line)
                        val idHex = stableIdHex(sha256, line)
                        val color = palette[(line.hashCode() and 0x7FFFFFFF) % palette.size]
                        val qualityHint = when {
                            line.contains(".m3u8", ignoreCase = true) ||
                                line.contains("output=m3u8", ignoreCase = true) ||
                                line.contains("type=m3u8", ignoreCase = true) -> "HLS"
                            line.contains(".mpd", ignoreCase = true) ||
                                line.contains("output=mpd", ignoreCase = true) -> "DASH"
                            line.contains(".ts", ignoreCase = true) ||
                                line.contains("output=ts", ignoreCase = true) ||
                                xtreamNumericUrlRegex.matches(line) -> "TS"
                            else -> "بث"
                        }
                        result.add(
                            Channel(
                                id = "m3u_$idHex",
                                name = name,
                                url = line,
                                category = pendingCategory,
                                shortCode = makeShortCode(name),
                                badgeColorHex = color,
                                qualityHint = qualityHint,
                                isCustom = true,
                                countryCode = pendingCountry,
                                rawGroup = pendingRawGroup,
                                httpReferrer = pendingReferrer,
                                httpUserAgent = pendingUserAgent,
                                sourceUrl = sourceUrl,
                                tvgId = pendingTvgId
                            )
                        )
                        if (onProgress != null && result.size % 500 == 0) {
                            onProgress(result.size)
                        }
                    }
                    resetPending()
                }

                else -> {
                    // Unsupported protocol (e.g. rtmp://, srt://) — discard pending metadata safely
                    resetPending()
                }
            }
        }
        onProgress?.invoke(result.size)
        return result
    }

    private fun stableIdHex(digest: MessageDigest, url: String): String {
        digest.reset()
        val bytes = digest.digest(url.toByteArray(Charsets.UTF_8))
        val chars = CharArray(16)
        val hex = "0123456789abcdef"
        for (i in 0 until 8) {
            val b = bytes[i].toInt() and 0xFF
            chars[i * 2] = hex[b ushr 4]
            chars[i * 2 + 1] = hex[b and 0x0F]
        }
        return String(chars)
    }

    private fun findCommaOutsideQuotes(line: String): Int {
        var inQuotes = false
        for (i in line.indices) {
            when (line[i]) {
                '"' -> inQuotes = !inQuotes
                ',' -> if (!inQuotes) return i
            }
        }
        return line.lastIndexOf(',')
    }

    private fun extractCountryCode(tvgId: String): String {
        if (tvgId.isEmpty()) return ""
        return countryFromIdRegex.find(tvgId)?.groupValues?.getOrNull(1)?.uppercase(Locale.ROOT).orEmpty()
    }

    private fun inferCountryFromMetadata(rawGroup: String, name: String): String {
        val g = rawGroup.lowercase(Locale.ROOT)
        val n = name.lowercase(Locale.ROOT)
        return when {
            g.contains("alger") || g.contains("الجزائر") || n.startsWith("alg:") || n.startsWith("dz:") -> "DZ"
            g.contains("morocc") || g.contains("maroc") || g.contains("المغرب") || n.startsWith("ma:") -> "MA"
            g.contains("tunis") || g.contains("تونس") || n.startsWith("tn:") -> "TN"
            g.contains("egypt") || g.contains("مصر") || n.startsWith("eg:") -> "EG"
            g.contains("saudi") || g.contains("السعودية") || n.startsWith("sa:") || n.startsWith("ksa:") -> "SA"
            g.contains("libya") || g.contains("ليبيا") || n.startsWith("ly:") -> "LY"
            g.contains("qatar") || g.contains("قطر") || n.startsWith("qa:") -> "QA"
            g.contains("uae") || g.contains("emirat") || g.contains("الإمارات") || n.startsWith("ae:") -> "AE"
            g.contains("france") || g.contains("فرنسا") || n.startsWith("fr:") -> "FR"
            else -> ""
        }
    }

    private fun mapCategory(rawGroup: String, countryCode: String, fallback: String): String {
        val g = rawGroup.lowercase(Locale.ROOT)
        return when {
            g.contains("news") || g.contains("business") || g.contains("أخبار") -> "أخبار"
            g.contains("sport") || g.contains("رياض") -> "رياضة"
            g.contains("relig") || g.contains("quran") || g.contains("islam") || g.contains("دين") || g.contains("قرآن") -> "دينية"
            g.contains("movie") || g.contains("series") || g.contains("cinema") || g.contains("film") || g.contains("أفلام") || g.contains("مسلسل") -> "أفلام ومسلسلات"
            g.contains("kid") || g.contains("anim") || g.contains("cartoon") || g.contains("أطفال") -> "أطفال"
            g.contains("document") || g.contains("educat") || g.contains("scien") || g.contains("history") || g.contains("وثائق") -> "وثائقيات"
            g.contains("music") || g.contains("موسيق") -> "موسيقى"
            g.contains("alger") || g.contains("الجزائر") -> "الجزائر"
            g.contains("cultur") || g.contains("entertain") || g.contains("comedy") ||
                g.contains("lifestyle") || g.contains("family") || g.contains("cooking") ||
                g.contains("travel") || g.contains("general") || g.contains("منوع") || g.contains("عام") -> "منوعات"
            countryCode == "DZ" -> "الجزائر"
            else -> fallback
        }
    }

    private fun extractNameFromUrl(url: String): String {
        return url.substringAfterLast('/')
            .substringBefore('?')
            .substringBefore('.')
            .ifBlank { "قناة مضافة" }
            .take(24)
    }

    fun makeShortCode(name: String): String {
        val clean = name.replace(cleanShortCodeRegex, "").trim()
        if (clean.isEmpty()) return "TV"
        val words = clean.split(whitespaceRegex)
        return if (clean.any { it in '\u0600'..'\u06FF' }) {
            words.first().take(4)
        } else if (words.size >= 2) {
            (words[0].take(2) + words[1].take(1)).uppercase(Locale.ROOT)
        } else {
            clean.take(4).uppercase(Locale.ROOT)
        }
    }
}
