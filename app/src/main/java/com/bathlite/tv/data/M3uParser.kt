package com.bathlite.tv.data

import com.bathlite.tv.model.Channel
import java.util.Locale

object M3uParser {

    private val palette = listOf(
        "#0D9488", "#0284C7", "#7C3AED", "#D97706",
        "#059669", "#2563EB", "#DC2626", "#4F46E5",
        "#0F766E", "#B45309", "#15803D", "#E11D48"
    )

    private val groupTitleRegex = Regex("""group-title="([^"]*)"""")
    private val tvgNameRegex = Regex("""tvg-name="([^"]*)"""")

    fun parse(content: String, fallbackCategory: String = "مخصصة"): List<Channel> {
        val result = mutableListOf<Channel>()
        val seenUrls = mutableSetOf<String>()

        var pendingName: String? = null
        var pendingCategory: String = fallbackCategory

        val lines = content.lineSequence()
        for (rawLine in lines) {
            val line = rawLine.trim().removePrefix("\uFEFF")
            if (line.isEmpty()) continue

            when {
                line.startsWith("#EXTINF:", ignoreCase = true) -> {
                    val commaIndex = line.lastIndexOf(',')
                    val titleAfterComma = if (commaIndex != -1 && commaIndex < line.length - 1) {
                        line.substring(commaIndex + 1).trim()
                    } else ""
                    val tvgName = tvgNameRegex.find(line)?.groupValues?.getOrNull(1)?.trim().orEmpty()
                    pendingName = titleAfterComma.ifEmpty { tvgName }.ifEmpty { null }

                    val rawGroup = groupTitleRegex.find(line)?.groupValues?.getOrNull(1)?.trim().orEmpty()
                    pendingCategory = mapCategory(rawGroup, fallbackCategory)
                }

                line.startsWith("#") -> continue

                line.startsWith("http://", ignoreCase = true) ||
                    line.startsWith("https://", ignoreCase = true) -> {
                    // Skip YouTube/non-direct web page links that ExoPlayer can't directly stream
                    if (line.contains("youtube.com", ignoreCase = true) ||
                        line.contains("youtu.be", ignoreCase = true)
                    ) {
                        pendingName = null
                        continue
                    }

                    if (seenUrls.add(line)) {
                        val name = pendingName ?: extractNameFromUrl(line)
                        val color = palette[kotlin.math.abs(line.hashCode()) % palette.size]
                        result.add(
                            Channel(
                                id = "m3u_${line.hashCode().toUInt().toString(16)}",
                                name = name,
                                url = line,
                                category = pendingCategory,
                                shortCode = makeShortCode(name),
                                badgeColorHex = color,
                                qualityHint = if (line.contains(".m3u8", true)) "HLS" else "بث",
                                isCustom = true
                            )
                        )
                    }
                    pendingName = null
                    pendingCategory = fallbackCategory
                }
            }
        }
        return result
    }

    private fun mapCategory(rawGroup: String, fallback: String): String {
        val g = rawGroup.lowercase(Locale.ROOT)
        return when {
            g.contains("alger") || g.contains("الجزائر") || g.contains("dz") -> "الجزائر"
            g.contains("news") || g.contains("أخبار") -> "أخبار"
            g.contains("relig") || g.contains("quran") || g.contains("دين") || g.contains("قرآن") -> "دينية"
            g.contains("cultur") || g.contains("entertain") || g.contains("منوع") || g.contains("general") -> "منوعات"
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
        val clean = name.replace(Regex("""[^\p{L}\p{N}\s]"""), "").trim()
        if (clean.isEmpty()) return "TV"
        val words = clean.split(Regex("""\s+"""))
        return if (clean.any { it in '\u0600'..'\u06FF' }) {
            words.first().take(4)
        } else if (words.size >= 2) {
            (words[0].take(2) + words[1].take(1)).uppercase(Locale.ROOT)
        } else {
            clean.take(4).uppercase(Locale.ROOT)
        }
    }
}
