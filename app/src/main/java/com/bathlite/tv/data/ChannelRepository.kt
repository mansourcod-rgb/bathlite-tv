package com.bathlite.tv.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.bathlite.tv.model.Channel
import com.bathlite.tv.model.ChannelStats
import com.bathlite.tv.player.BufferProfile
import com.bathlite.tv.player.StreamMode
import org.json.JSONArray

data class PlaylistSource(
    val sourceUrl: String,
    val count: Int
)

class ChannelRepository(context: Context) {

    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val dbHelper = ChannelDatabase(appContext)

    init {
        migrateLegacyJsonIfNeeded()
    }

    private fun migrateLegacyJsonIfNeeded() {
        val raw = prefs.getString(KEY_CUSTOM_CHANNELS, null) ?: return
        runCatching {
            val array = JSONArray(raw)
            val legacy = ArrayList<Channel>(array.length())
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                legacy.add(
                    Channel(
                        id = obj.getString("id"),
                        name = obj.getString("name"),
                        url = obj.getString("url"),
                        category = obj.optString("category", "مخصصة"),
                        shortCode = obj.optString("shortCode", "TV"),
                        badgeColorHex = obj.optString("badgeColorHex", "#0D9488"),
                        qualityHint = obj.optString("qualityHint", "HLS"),
                        isCustom = true
                    )
                )
            }
            if (legacy.isNotEmpty()) {
                insertChannelsBatch(legacy)
            }
            prefs.edit().remove(KEY_CUSTOM_CHANNELS).apply()
        }
    }

    fun loadAllChannels(): List<Channel> {
        val custom = loadCustomChannels()
        return DefaultChannels.list + custom
    }

    fun loadCustomChannels(): List<Channel> {
        val db = dbHelper.readableDatabase
        val result = ArrayList<Channel>(256)
        db.rawQuery(
            """
            SELECT id, name, url, category, short_code, badge_color, quality_hint,
                   country_code, raw_group, http_referrer, http_user_agent, source_url, tvg_id
            FROM $TABLE_CHANNELS
            ORDER BY rowid ASC
            """.trimIndent(),
            null
        ).use { c ->
            while (c.moveToNext()) {
                result.add(
                    Channel(
                        id = c.getString(0),
                        name = c.getString(1),
                        url = c.getString(2),
                        category = c.getString(3),
                        shortCode = c.getString(4),
                        badgeColorHex = c.getString(5),
                        qualityHint = c.getString(6),
                        isCustom = true,
                        countryCode = c.getString(7) ?: "",
                        rawGroup = c.getString(8) ?: "",
                        httpReferrer = c.getString(9),
                        httpUserAgent = c.getString(10),
                        sourceUrl = c.getString(11) ?: "",
                        tvgId = c.getString(12) ?: ""
                    )
                )
            }
        }
        return result
    }

    fun addCustomChannels(newChannels: List<Channel>): Int {
        return insertChannelsBatch(newChannels)
    }

    /**
     * Replaces all channels previously imported from [sourceUrl] in a single atomic SQLite
     * transaction, keeping manually added channels and other playlists untouched.
     */
    fun replaceChannelsForSource(sourceUrl: String, newChannels: List<Channel>): Int {
        val db = dbHelper.writableDatabase
        db.beginTransaction()
        return try {
            db.delete(TABLE_CHANNELS, "source_url = ?", arrayOf(sourceUrl))
            val added = insertWithStatement(db, newChannels, sourceUrl)
            db.setTransactionSuccessful()
            added
        } finally {
            db.endTransaction()
        }
    }

    private fun insertChannelsBatch(newChannels: List<Channel>): Int {
        if (newChannels.isEmpty()) return 0
        val db = dbHelper.writableDatabase
        db.beginTransaction()
        return try {
            val added = insertWithStatement(db, newChannels, null)
            db.setTransactionSuccessful()
            added
        } finally {
            db.endTransaction()
        }
    }

    private fun insertWithStatement(
        db: SQLiteDatabase,
        channels: List<Channel>,
        overrideSourceUrl: String?
    ): Int {
        val defaultUrls = DefaultChannels.list.mapTo(HashSet()) { it.url }
        val sql = """
            INSERT OR IGNORE INTO $TABLE_CHANNELS
            (id, name, url, category, short_code, badge_color, quality_hint,
             country_code, raw_group, http_referrer, http_user_agent, source_url, tvg_id)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
        """.trimIndent()
        val stmt = db.compileStatement(sql)
        var added = 0
        try {
            for (ch in channels) {
                if (defaultUrls.contains(ch.url)) continue
                stmt.clearBindings()
                stmt.bindString(1, ch.id)
                stmt.bindString(2, ch.name)
                stmt.bindString(3, ch.url)
                stmt.bindString(4, ch.category)
                stmt.bindString(5, ch.shortCode)
                stmt.bindString(6, ch.badgeColorHex)
                stmt.bindString(7, ch.qualityHint)
                stmt.bindString(8, ch.countryCode)
                stmt.bindString(9, ch.rawGroup)
                if (ch.httpReferrer != null) stmt.bindString(10, ch.httpReferrer) else stmt.bindNull(10)
                if (ch.httpUserAgent != null) stmt.bindString(11, ch.httpUserAgent) else stmt.bindNull(11)
                stmt.bindString(12, overrideSourceUrl ?: ch.sourceUrl)
                stmt.bindString(13, ch.tvgId)
                if (stmt.executeInsert() != -1L) {
                    added++
                }
            }
        } finally {
            stmt.close()
        }
        return added
    }

    fun getImportedSources(): List<PlaylistSource> {
        val db = dbHelper.readableDatabase
        val list = mutableListOf<PlaylistSource>()
        db.rawQuery(
            """
            SELECT source_url, COUNT(*)
            FROM $TABLE_CHANNELS
            WHERE source_url != ''
            GROUP BY source_url
            ORDER BY COUNT(*) DESC
            """.trimIndent(),
            null
        ).use { c ->
            while (c.moveToNext()) {
                list.add(PlaylistSource(c.getString(0), c.getInt(1)))
            }
        }
        return list
    }

    fun removeChannelsBySource(sourceUrl: String): Int {
        return dbHelper.writableDatabase.delete(
            TABLE_CHANNELS,
            "source_url = ?",
            arrayOf(sourceUrl)
        )
    }

    fun removeCustomChannel(channelId: String) {
        dbHelper.writableDatabase.delete(TABLE_CHANNELS, "id = ?", arrayOf(channelId))
    }

    fun clearCustomChannels() {
        dbHelper.writableDatabase.delete(TABLE_CHANNELS, null, null)
        prefs.edit().remove(KEY_CUSTOM_CHANNELS).apply()
    }

    fun getFavorites(): Set<String> {
        return prefs.getStringSet(KEY_FAVORITES, emptySet())?.toSet() ?: emptySet()
    }

    fun toggleFavorite(channelId: String): Boolean {
        val favs = getFavorites().toMutableSet()
        val added = if (favs.contains(channelId)) {
            favs.remove(channelId)
            false
        } else {
            favs.add(channelId)
            true
        }
        prefs.edit().putStringSet(KEY_FAVORITES, favs).apply()
        return added
    }

    fun getStreamMode(): StreamMode {
        val name = prefs.getString(KEY_STREAM_MODE, StreamMode.ULTRA_LOW.name)
        return StreamMode.entries.firstOrNull { it.name == name } ?: StreamMode.ULTRA_LOW
    }

    fun saveStreamMode(mode: StreamMode) {
        prefs.edit().putString(KEY_STREAM_MODE, mode.name).apply()
    }

    fun getBufferProfile(): BufferProfile {
        val name = prefs.getString(KEY_BUFFER_PROFILE, BufferProfile.STABLE.name)
        return BufferProfile.entries.firstOrNull { it.name == name } ?: BufferProfile.STABLE
    }

    fun saveBufferProfile(profile: BufferProfile) {
        prefs.edit().putString(KEY_BUFFER_PROFILE, profile.name).apply()
    }

    fun getLastChannelId(): String? = prefs.getString(KEY_LAST_CHANNEL, null)

    fun saveLastChannelId(channelId: String) {
        prefs.edit().putString(KEY_LAST_CHANNEL, channelId).apply()
    }

    fun loadChannelStats(): Map<String, ChannelStats> {
        val db = dbHelper.readableDatabase
        val map = HashMap<String, ChannelStats>()
        db.rawQuery(
            """
            SELECT channel_id, watch_count, total_watch_ms, last_watched_at
            FROM $TABLE_STATS
            """.trimIndent(),
            null
        ).use { c ->
            while (c.moveToNext()) {
                val id = c.getString(0)
                map[id] = ChannelStats(
                    channelId = id,
                    watchCount = c.getInt(1),
                    totalWatchMs = c.getLong(2),
                    lastWatchedAt = c.getLong(3)
                )
            }
        }
        return map
    }

    fun recordChannelWatch(channelId: String, timestampMs: Long = System.currentTimeMillis()): ChannelStats {
        val db = dbHelper.writableDatabase
        db.beginTransaction()
        return try {
            val current = readChannelStatsRow(db, channelId)
            val updated = current.copy(
                watchCount = current.watchCount + 1,
                lastWatchedAt = timestampMs
            )
            writeChannelStatsRow(db, updated)
            db.setTransactionSuccessful()
            updated
        } finally {
            db.endTransaction()
        }
    }

    fun addChannelWatchDuration(
        channelId: String,
        durationMs: Long,
        timestampMs: Long = System.currentTimeMillis()
    ): ChannelStats? {
        if (durationMs < 1_000L) return null
        val db = dbHelper.writableDatabase
        db.beginTransaction()
        return try {
            val current = readChannelStatsRow(db, channelId)
            val updated = current.copy(
                totalWatchMs = current.totalWatchMs + durationMs,
                lastWatchedAt = timestampMs
            )
            writeChannelStatsRow(db, updated)
            db.setTransactionSuccessful()
            updated
        } finally {
            db.endTransaction()
        }
    }

    private fun writeChannelStatsRow(db: SQLiteDatabase, stats: ChannelStats) {
        val values = android.content.ContentValues().apply {
            put("channel_id", stats.channelId)
            put("watch_count", stats.watchCount)
            put("total_watch_ms", stats.totalWatchMs)
            put("last_watched_at", stats.lastWatchedAt)
        }
        db.insertWithOnConflict(TABLE_STATS, null, values, SQLiteDatabase.CONFLICT_REPLACE)
    }

    private fun readChannelStatsRow(db: SQLiteDatabase, channelId: String): ChannelStats {
        db.rawQuery(
            """
            SELECT watch_count, total_watch_ms, last_watched_at
            FROM $TABLE_STATS
            WHERE channel_id = ?
            """.trimIndent(),
            arrayOf(channelId)
        ).use { c ->
            return if (c.moveToFirst()) {
                ChannelStats(
                    channelId = channelId,
                    watchCount = c.getInt(0),
                    totalWatchMs = c.getLong(1),
                    lastWatchedAt = c.getLong(2)
                )
            } else {
                ChannelStats(channelId = channelId)
            }
        }
    }

    fun clearChannelStats() {
        dbHelper.writableDatabase.delete(TABLE_STATS, null, null)
    }

    private class ChannelDatabase(context: Context) :
        SQLiteOpenHelper(context, DB_NAME, null, DB_VERSION) {

        override fun onCreate(db: SQLiteDatabase) {
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS $TABLE_CHANNELS (
                    id TEXT PRIMARY KEY,
                    name TEXT NOT NULL,
                    url TEXT NOT NULL UNIQUE,
                    category TEXT NOT NULL,
                    short_code TEXT NOT NULL,
                    badge_color TEXT NOT NULL,
                    quality_hint TEXT NOT NULL,
                    country_code TEXT NOT NULL DEFAULT '',
                    raw_group TEXT NOT NULL DEFAULT '',
                    http_referrer TEXT,
                    http_user_agent TEXT,
                    source_url TEXT NOT NULL DEFAULT '',
                    tvg_id TEXT NOT NULL DEFAULT ''
                )
                """.trimIndent()
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS idx_channels_source ON $TABLE_CHANNELS(source_url)")
            db.execSQL("CREATE INDEX IF NOT EXISTS idx_channels_country ON $TABLE_CHANNELS(country_code)")
            db.execSQL("CREATE INDEX IF NOT EXISTS idx_channels_category ON $TABLE_CHANNELS(category)")
            createStatsTable(db)
        }

        override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
            onCreate(db)
            if (oldVersion < 2) {
                createStatsTable(db)
            }
            if (oldVersion < 3) {
                runCatching {
                    db.execSQL("ALTER TABLE $TABLE_CHANNELS ADD COLUMN tvg_id TEXT NOT NULL DEFAULT ''")
                }
            }
        }

        private fun createStatsTable(db: SQLiteDatabase) {
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS $TABLE_STATS (
                    channel_id TEXT PRIMARY KEY,
                    watch_count INTEGER NOT NULL DEFAULT 0,
                    total_watch_ms INTEGER NOT NULL DEFAULT 0,
                    last_watched_at INTEGER NOT NULL DEFAULT 0
                )
                """.trimIndent()
            )
        }
    }

    companion object {
        private const val PREFS_NAME = "bathlite_prefs"
        private const val KEY_CUSTOM_CHANNELS = "custom_channels_json"
        private const val KEY_FAVORITES = "favorites"
        private const val KEY_STREAM_MODE = "stream_mode"
        private const val KEY_BUFFER_PROFILE = "buffer_profile"
        private const val KEY_LAST_CHANNEL = "last_channel_id"

        private const val DB_NAME = "bathlite_channels.db"
        private const val DB_VERSION = 3
        private const val TABLE_CHANNELS = "custom_channels"
        private const val TABLE_STATS = "channel_stats"
    }
}
