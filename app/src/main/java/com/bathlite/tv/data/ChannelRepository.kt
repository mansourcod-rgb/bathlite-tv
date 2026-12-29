package com.bathlite.tv.data

import android.content.Context
import com.bathlite.tv.model.Channel
import com.bathlite.tv.player.BufferProfile
import com.bathlite.tv.player.StreamMode
import org.json.JSONArray
import org.json.JSONObject

class ChannelRepository(context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadAllChannels(): List<Channel> {
        val custom = loadCustomChannels()
        return DefaultChannels.list + custom
    }

    fun loadCustomChannels(): List<Channel> {
        val raw = prefs.getString(KEY_CUSTOM_CHANNELS, null) ?: return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.getJSONObject(i)
                    add(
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
            }
        }.getOrDefault(emptyList())
    }

    fun addCustomChannels(newChannels: List<Channel>): Int {
        val existing = loadCustomChannels().toMutableList()
        val existingUrls = (DefaultChannels.list.map { it.url } + existing.map { it.url }).toMutableSet()
        var added = 0
        for (ch in newChannels) {
            if (existingUrls.add(ch.url)) {
                existing.add(ch.copy(isCustom = true))
                added++
            }
        }
        saveCustomChannels(existing)
        return added
    }

    fun removeCustomChannel(channelId: String) {
        val updated = loadCustomChannels().filterNot { it.id == channelId }
        saveCustomChannels(updated)
    }

    fun clearCustomChannels() {
        prefs.edit().remove(KEY_CUSTOM_CHANNELS).apply()
    }

    private fun saveCustomChannels(list: List<Channel>) {
        val array = JSONArray()
        for (ch in list) {
            array.put(
                JSONObject().apply {
                    put("id", ch.id)
                    put("name", ch.name)
                    put("url", ch.url)
                    put("category", ch.category)
                    put("shortCode", ch.shortCode)
                    put("badgeColorHex", ch.badgeColorHex)
                    put("qualityHint", ch.qualityHint)
                }
            )
        }
        prefs.edit().putString(KEY_CUSTOM_CHANNELS, array.toString()).apply()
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

    companion object {
        private const val PREFS_NAME = "bathlite_prefs"
        private const val KEY_CUSTOM_CHANNELS = "custom_channels_json"
        private const val KEY_FAVORITES = "favorites"
        private const val KEY_STREAM_MODE = "stream_mode"
        private const val KEY_BUFFER_PROFILE = "buffer_profile"
        private const val KEY_LAST_CHANNEL = "last_channel_id"
    }
}
