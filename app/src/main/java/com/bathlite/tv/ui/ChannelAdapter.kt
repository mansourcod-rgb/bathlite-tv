package com.bathlite.tv.ui

import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.bathlite.tv.R
import com.bathlite.tv.databinding.ItemChannelBinding
import com.bathlite.tv.model.Channel
import com.bathlite.tv.model.ChannelStats

class ChannelAdapter(
    private val onChannelClick: (Channel) -> Unit,
    private val onFavoriteClick: (Channel) -> Unit,
    private val onCustomLongClick: (Channel) -> Unit
) : ListAdapter<Channel, ChannelAdapter.ChannelViewHolder>(DiffCallback) {

    var activeChannelId: String? = null
        set(value) {
            if (field != value) {
                val prev = field
                field = value
                notifyById(prev)
                notifyById(value)
            }
        }

    private var favoriteIds: Set<String> = emptySet()
    private var statsMap: Map<String, ChannelStats> = emptyMap()

    fun setFavorites(newFavorites: Set<String>) {
        if (favoriteIds != newFavorites) {
            favoriteIds = newFavorites
            notifyDataSetChanged()
        }
    }

    fun setStats(newStats: Map<String, ChannelStats>) {
        statsMap = newStats
        notifyDataSetChanged()
    }

    fun updateStat(channelId: String, newStats: Map<String, ChannelStats>) {
        statsMap = newStats
        notifyById(channelId)
    }

    /**
     * Updates a single channel's favorite icon without invalidating all 11,000+ rows.
     */
    fun updateFavorite(channelId: String, newFavorites: Set<String>) {
        favoriteIds = newFavorites
        notifyById(channelId)
    }

    private fun notifyById(id: String?) {
        if (id == null) return
        val idx = currentList.indexOfFirst { it.id == id }
        if (idx >= 0) notifyItemChanged(idx)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ChannelViewHolder {
        val binding = ItemChannelBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return ChannelViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ChannelViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    inner class ChannelViewHolder(
        private val binding: ItemChannelBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        private val avatarBg = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = 12f * binding.root.resources.displayMetrics.density
        }

        init {
            binding.txtAvatar.background = avatarBg
        }

        fun bind(channel: Channel) {
            val ctx = binding.root.context
            val isActive = channel.id == activeChannelId
            val isFav = favoriteIds.contains(channel.id)
            val stats = statsMap[channel.id]

            binding.txtChannelName.text = channel.name
            val metaParts = buildList {
                add(channel.category)
                if (channel.countryCode.isNotEmpty()) add(channel.countryCode)
                if (channel.isCustom) add("مضافة")
            }
            binding.txtCategory.text = metaParts.joinToString(" • ")
            binding.txtQualityBadge.text = channel.qualityHint
            if (stats != null && stats.hasHistory) {
                binding.txtWatchBadge.text = stats.formatCompactBadge()
                binding.txtWatchBadge.visibility = View.VISIBLE
            } else {
                binding.txtWatchBadge.visibility = View.GONE
            }
            binding.txtAvatar.text = channel.shortCode
            binding.txtAvatar.textSize = if (channel.shortCode.length >= 4) 11f else 13f

            val badgeColor = runCatching { Color.parseColor(channel.badgeColorHex) }
                .getOrDefault(ContextCompat.getColor(ctx, R.color.accent_teal_dark))
            avatarBg.setColor(badgeColor)

            binding.activeDot.visibility = if (isActive) View.VISIBLE else View.GONE
            binding.cardChannel.setCardBackgroundColor(
                ContextCompat.getColor(ctx, if (isActive) R.color.bg_card_active else R.color.bg_surface)
            )
            binding.cardChannel.strokeColor = ContextCompat.getColor(
                ctx, if (isActive) R.color.stroke_active else R.color.stroke_subtle
            )

            binding.btnFavorite.setImageResource(
                if (isFav) R.drawable.ic_star_filled else R.drawable.ic_star_outline
            )

            binding.root.setOnClickListener { onChannelClick(channel) }
            binding.btnFavorite.setOnClickListener { onFavoriteClick(channel) }
            binding.root.setOnLongClickListener {
                if (channel.isCustom) {
                    onCustomLongClick(channel)
                    true
                } else {
                    false
                }
            }
        }
    }

    private object DiffCallback : DiffUtil.ItemCallback<Channel>() {
        override fun areItemsTheSame(oldItem: Channel, newItem: Channel): Boolean = oldItem.id == newItem.id
        override fun areContentsTheSame(oldItem: Channel, newItem: Channel): Boolean = oldItem == newItem
    }
}
