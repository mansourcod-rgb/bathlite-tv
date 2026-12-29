package com.bathlite.tv.player

enum class StreamMode(
    val labelAr: String,
    val maxWidth: Int,
    val maxHeight: Int,
    val maxBitrateBps: Int,
    val audioOnly: Boolean
) {
    AUTO(
        labelAr = "تلقائي متكيّف",
        maxWidth = Int.MAX_VALUE,
        maxHeight = Int.MAX_VALUE,
        maxBitrateBps = Int.MAX_VALUE,
        audioOnly = false
    ),
    ULTRA_LOW(
        labelAr = "توفير قوي (240p/360p)",
        maxWidth = 640,
        maxHeight = 360,
        maxBitrateBps = 550_000,
        audioOnly = false
    ),
    LOW(
        labelAr = "اقتصادي (360p/480p)",
        maxWidth = 854,
        maxHeight = 480,
        maxBitrateBps = 1_100_000,
        audioOnly = false
    ),
    AUDIO_ONLY(
        labelAr = "صوت فقط (راديو)",
        maxWidth = 0,
        maxHeight = 0,
        maxBitrateBps = 128_000,
        audioOnly = true
    )
}

enum class BufferProfile(
    val labelAr: String,
    val descriptionAr: String,
    val minBufferMs: Int,
    val maxBufferMs: Int,
    val bufferForPlaybackMs: Int,
    val bufferForPlaybackAfterRebufferMs: Int
) {
    FAST(
        labelAr = "بدء سريع",
        descriptionAr = "يبدأ البث بسرعة (1.5 ثانية) — مناسب للإنترنت المتوسط",
        minBufferMs = 15_000,
        maxBufferMs = 45_000,
        bufferForPlaybackMs = 1_500,
        bufferForPlaybackAfterRebufferMs = 3_000
    ),
    STABLE(
        labelAr = "ثابت للإنترنت الضعيف (مُوصى به)",
        descriptionAr = "يخزن مقدماً حتى 90 ثانية لتقليل التقطيع عند ضعف الشبكة",
        minBufferMs = 25_000,
        maxBufferMs = 90_000,
        bufferForPlaybackMs = 3_000,
        bufferForPlaybackAfterRebufferMs = 6_000
    ),
    MAX_CUSHION(
        labelAr = "تخزين أقصى (مضاد للتقطيع)",
        descriptionAr = "يخزن حتى 120 ثانية — مثالي لشبكات 2G/3G المتقطعة",
        minBufferMs = 40_000,
        maxBufferMs = 120_000,
        bufferForPlaybackMs = 5_000,
        bufferForPlaybackAfterRebufferMs = 10_000
    )
}

data class VideoQualityOption(
    val label: String,
    val groupIndex: Int,
    val trackIndex: Int,
    val width: Int,
    val height: Int,
    val bitrate: Int
)
