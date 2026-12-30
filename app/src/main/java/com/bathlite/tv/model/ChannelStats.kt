package com.bathlite.tv.model

data class ChannelStats(
    val channelId: String,
    val watchCount: Int = 0,
    val totalWatchMs: Long = 0L,
    val lastWatchedAt: Long = 0L
) {
    val hasHistory: Boolean
        get() = watchCount > 0 || totalWatchMs > 0L

    /**
     * Weighted score combining session frequency and watch duration so both
     * regularly revisited channels and long-watched channels rise naturally.
     */
    val watchScore: Long
        get() = (watchCount * 30_000L) + totalWatchMs

    fun formatCompactBadge(): String {
        val countLabel = when (watchCount) {
            0 -> "جديد"
            1 -> "مشاهدة"
            2 -> "مشاهدتان"
            in 3..10 -> "$watchCount مشاهدات"
            else -> "$watchCount مشاهدة"
        }
        val totalMinutes = totalWatchMs / 60_000L
        return if (totalMinutes >= 60L) {
            val hours = totalMinutes / 60L
            "$countLabel • ${hours}س"
        } else if (totalMinutes >= 1L) {
            "$countLabel • ${totalMinutes}د"
        } else {
            countLabel
        }
    }
}
