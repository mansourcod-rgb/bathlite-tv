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
import com.bathlite.tv.databinding.ItemTopChannelCardBinding
import com.bathlite.tv.model.Channel
import com.bathlite.tv.model.ChannelStats

class TopChannelCardAdapter(
    private val onChannelClick: (Channel) -> Unit,
    private val onFavoriteClick: (Channel) -> Unit,
    private val onCustomLongClick: (Channel) -> Unit
) : ListAdapter<Channel, TopChannelCardAdapter.CardViewHolder>(DiffCallback) {

    var activeChannelId: String? = null
    var favoriteIds: Set<String> = emptySet()
    var statsMap: Map<String, ChannelStats> = emptyMap()

    fun updateState(
        activeId: String?,
        favorites: Set<String>,
        stats: Map<String, ChannelStats>
    ) {
        activeChannelId = activeId
        favoriteIds = favorites
        statsMap = stats
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): CardViewHolder {
        val binding = ItemTopChannelCardBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return CardViewHolder(binding)
    }

    override fun onBindViewHolder(holder: CardViewHolder, position: Int) {
        holder.bind(getItem(position), position + 1)
    }

    inner class CardViewHolder(
        private val binding: ItemTopChannelCardBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        private val avatarBg = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = 10f * binding.root.resources.displayMetrics.density
        }

        private val rankBg = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = 8f * binding.root.resources.displayMetrics.density
        }

        init {
            binding.txtTopAvatar.background = avatarBg
            binding.txtRankBadge.background = rankBg
        }

        fun bind(channel: Channel, rank: Int) {
            val ctx = binding.root.context
            val isActive = channel.id == activeChannelId
            val isFav = favoriteIds.contains(channel.id)
            val stats = statsMap[channel.id]

            binding.txtRankBadge.text = "#$rank"
            val rankColor = ContextCompat.getColor(
                ctx,
                when (rank) {
                    1 -> R.color.rank_gold
                    2 -> R.color.rank_silver
                    3 -> R.color.rank_bronze
                    else -> R.color.rank_default
                }
            )
            rankBg.setColor(rankColor)
            binding.txtRankBadge.setTextColor(
                ContextCompat.getColor(ctx, if (rank <= 3) R.color.bg_obsidian else R.color.text_primary)
            )

            binding.txtTopChannelName.text = channel.name
            binding.txtTopAvatar.text = channel.shortCode
            binding.txtTopAvatar.textSize = if (channel.shortCode.length >= 4) 10f else 12f
            val badgeColor = runCatching { Color.parseColor(channel.badgeColorHex) }
                .getOrDefault(ContextCompat.getColor(ctx, R.color.accent_teal_dark))
            avatarBg.setColor(badgeColor)

            val metaParts = buildList {
                add(channel.category)
                if (channel.countryCode.isNotEmpty()) add(channel.countryCode)
            }
            binding.txtTopMeta.text = metaParts.joinToString(" • ")

            if (stats != null && stats.hasHistory) {
                binding.txtTopMetricBadge.text = stats.formatCompactBadge()
                binding.txtTopMetricBadge.setTextColor(ContextCompat.getColor(ctx, R.color.accent_amber))
            } else {
                val hint = channel.qualityHint.ifBlank { "HLS" }
                binding.txtTopMetricBadge.text = "${ctx.getString(R.string.badge_popular)} • $hint"
                binding.txtTopMetricBadge.setTextColor(ContextCompat.getColor(ctx, R.color.accent_teal))
            }

            binding.activeDotTop.visibility = if (isActive) View.VISIBLE else View.GONE
            binding.cardTopChannel.setCardBackgroundColor(
                ContextCompat.getColor(ctx, if (isActive) R.color.bg_card_active else R.color.bg_surface)
            )
            binding.cardTopChannel.strokeColor = ContextCompat.getColor(
                ctx, if (isActive) R.color.stroke_active else R.color.stroke_subtle
            )

            binding.btnTopFavorite.setImageResource(
                if (isFav) R.drawable.ic_star_filled else R.drawable.ic_star_outline
            )

            binding.root.setOnClickListener { onChannelClick(channel) }
            binding.btnTopFavorite.setOnClickListener { onFavoriteClick(channel) }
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
