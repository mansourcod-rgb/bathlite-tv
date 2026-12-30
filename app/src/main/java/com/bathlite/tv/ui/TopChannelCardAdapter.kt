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
import com.bathlite.tv.data.CountryNames
import com.bathlite.tv.data.RankedChannel
import com.bathlite.tv.databinding.ItemTopChannelCardBinding
import com.bathlite.tv.model.Channel

data class TopCardItem(
    val ranked: RankedChannel,
    val isActive: Boolean,
    val isFavorite: Boolean
)

class TopChannelCardAdapter(
    private val onChannelClick: (Channel) -> Unit,
    private val onFavoriteClick: (Channel) -> Unit,
    private val onCustomLongClick: (Channel) -> Unit
) : ListAdapter<TopCardItem, TopChannelCardAdapter.CardViewHolder>(DiffCallback) {

    fun submitData(
        channels: List<RankedChannel>,
        activeId: String?,
        favorites: Set<String>
    ) {
        val uiItems = channels.map { ranked ->
            TopCardItem(
                ranked = ranked,
                isActive = ranked.channel.id == activeId,
                isFavorite = favorites.contains(ranked.channel.id)
            )
        }
        submitList(uiItems)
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
        holder.bind(getItem(position))
    }

    inner class CardViewHolder(
        private val binding: ItemTopChannelCardBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        private val density = binding.root.resources.displayMetrics.density
        private val avatarBg = GradientDrawable(
            GradientDrawable.Orientation.TL_BR,
            intArrayOf(0xFF0D9488.toInt(), 0xFF0F766E.toInt())
        ).apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = 11f * density
        }

        private val rankBg = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = 8f * density
        }

        init {
            binding.txtTopAvatar.background = avatarBg
            binding.txtRankBadge.background = rankBg
        }

        fun bind(item: TopCardItem) {
            val ctx = binding.root.context
            val ranked = item.ranked
            val channel = ranked.channel
            val rank = ranked.globalRank
            val isActive = item.isActive
            val isFav = item.isFavorite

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

            // Origin pill (Arabic vs Foreign)
            if (ranked.isArabic) {
                binding.txtTopOriginPill.text = ctx.getString(R.string.badge_origin_arabic)
                binding.txtTopOriginPill.setBackgroundResource(R.drawable.bg_origin_pill_ar)
                binding.txtTopOriginPill.setTextColor(ContextCompat.getColor(ctx, R.color.accent_teal_light))
            } else {
                binding.txtTopOriginPill.text = ctx.getString(R.string.badge_origin_foreign)
                binding.txtTopOriginPill.setBackgroundResource(R.drawable.bg_origin_pill_foreign)
                binding.txtTopOriginPill.setTextColor(ContextCompat.getColor(ctx, R.color.accent_blue))
            }

            binding.txtTopChannelName.text = channel.name
            binding.txtTopAvatar.text = channel.shortCode
            binding.txtTopAvatar.textSize = if (channel.shortCode.length >= 4) 10f else 11.5f
            val baseColor = runCatching { Color.parseColor(channel.badgeColorHex) }
                .getOrDefault(ContextCompat.getColor(ctx, R.color.accent_teal_dark))
            avatarBg.colors = intArrayOf(baseColor, darkenColor(baseColor, 0.68f))

            val metaParts = buildList {
                add(channel.category)
                if (channel.countryCode.isNotEmpty()) {
                    val flag = CountryNames.flagEmoji(channel.countryCode)
                    val name = CountryNames.displayName(channel.countryCode)
                    add(if (flag.isNotEmpty()) "$flag $name" else name)
                }
            }
            binding.txtTopMeta.text = metaParts.joinToString(" • ")

            // Global popularity progress bar & tier (completely independent of user history)
            binding.progressGlobalScore.progress = ranked.globalScore.coerceIn(5, 100)
            binding.txtTopMetricBadge.text = ranked.tierLabelAr
            binding.txtTopScoreValue.text = ctx.getString(R.string.badge_global_score, ranked.globalScore)
            binding.txtTopScoreValue.setTextColor(
                ContextCompat.getColor(
                    ctx,
                    if (ranked.globalScore >= 90) R.color.accent_gold
                    else if (ranked.globalScore >= 70) R.color.accent_teal_light
                    else R.color.text_secondary
                )
            )

            binding.activeDotTop.visibility = if (isActive) View.VISIBLE else View.GONE
            binding.cardTopChannel.setCardBackgroundColor(
                ContextCompat.getColor(ctx, if (isActive) R.color.bg_card_active else R.color.bg_surface)
            )
            binding.cardTopChannel.strokeColor = ContextCompat.getColor(
                ctx, if (isActive) R.color.stroke_active else R.color.stroke_subtle
            )
            binding.cardTopChannel.strokeWidth = ((if (isActive) 1.5f else 1f) * density).toInt().coerceAtLeast(1)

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

        private fun darkenColor(color: Int, factor: Float): Int {
            val a = Color.alpha(color)
            val r = (Color.red(color) * factor).toInt().coerceIn(0, 255)
            val g = (Color.green(color) * factor).toInt().coerceIn(0, 255)
            val b = (Color.blue(color) * factor).toInt().coerceIn(0, 255)
            return Color.argb(a, r, g, b)
        }
    }

    private object DiffCallback : DiffUtil.ItemCallback<TopCardItem>() {
        override fun areItemsTheSame(oldItem: TopCardItem, newItem: TopCardItem): Boolean =
            oldItem.ranked.channel.id == newItem.ranked.channel.id

        override fun areContentsTheSame(oldItem: TopCardItem, newItem: TopCardItem): Boolean =
            oldItem == newItem
    }
}
