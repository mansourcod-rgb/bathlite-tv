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
import com.bathlite.tv.data.ChannelPopularity
import com.bathlite.tv.data.CountryNames
import com.bathlite.tv.data.SortMode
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

    var sortMode: SortMode = SortMode.GLOBAL_POPULAR
        set(value) {
            if (field != value) {
                field = value
                safeNotifyDataSetChanged()
            }
        }

    private var favoriteIds: Set<String> = emptySet()
    private var statsMap: Map<String, ChannelStats> = emptyMap()
    private var globalScores: Map<String, Int> = emptyMap()
    private var originMap: Map<String, Boolean> = emptyMap()

    private var attachedRecyclerView: RecyclerView? = null

    override fun onAttachedToRecyclerView(recyclerView: RecyclerView) {
        super.onAttachedToRecyclerView(recyclerView)
        attachedRecyclerView = recyclerView
    }

    override fun onDetachedFromRecyclerView(recyclerView: RecyclerView) {
        attachedRecyclerView = null
        super.onDetachedFromRecyclerView(recyclerView)
    }

    private fun safeNotifyDataSetChanged() {
        val rv = attachedRecyclerView
        if (rv != null && rv.isComputingLayout) {
            rv.post { notifyDataSetChanged() }
        } else {
            notifyDataSetChanged()
        }
    }

    fun setFavorites(newFavorites: Set<String>) {
        if (favoriteIds != newFavorites) {
            favoriteIds = newFavorites
            safeNotifyDataSetChanged()
        }
    }

    fun setStats(newStats: Map<String, ChannelStats>) {
        statsMap = newStats
        if (sortMode == SortMode.PERSONAL_HISTORY) {
            safeNotifyDataSetChanged()
        }
    }

    fun updateStat(channelId: String, newStats: Map<String, ChannelStats>) {
        statsMap = newStats
        if (sortMode == SortMode.PERSONAL_HISTORY) {
            notifyById(channelId)
        }
    }

    fun setGlobalMetadata(scores: Map<String, Int>, origins: Map<String, Boolean>) {
        globalScores = scores
        originMap = origins
    }

    /**
     * Updates a single channel's favorite icon without invalidating all 10,000+ rows.
     */
    fun updateFavorite(channelId: String, newFavorites: Set<String>) {
        favoriteIds = newFavorites
        notifyById(channelId)
    }

    private fun notifyById(id: String?) {
        if (id == null) return
        val idx = currentList.indexOfFirst { it.id == id }
        if (idx >= 0) {
            val rv = attachedRecyclerView
            if (rv != null && rv.isComputingLayout) {
                rv.post {
                    val currentIdx = currentList.indexOfFirst { it.id == id }
                    if (currentIdx >= 0) notifyItemChanged(currentIdx)
                }
            } else {
                notifyItemChanged(idx)
            }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ChannelViewHolder {
        val binding = ItemChannelBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return ChannelViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ChannelViewHolder, position: Int) {
        holder.bind(getItem(position), position + 1)
    }

    inner class ChannelViewHolder(
        private val binding: ItemChannelBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        private val density = binding.root.resources.displayMetrics.density
        private val avatarBg = GradientDrawable(
            GradientDrawable.Orientation.TL_BR,
            intArrayOf(0xFF0D9488.toInt(), 0xFF0F766E.toInt())
        ).apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = 13f * density
        }

        init {
            binding.txtAvatar.background = avatarBg
        }

        fun bind(channel: Channel, rankPos: Int) {
            val ctx = binding.root.context
            val isActive = channel.id == activeChannelId
            val isFav = favoriteIds.contains(channel.id)
            val isArabic = originMap[channel.id] ?: ChannelPopularity.isArabic(channel)
            val globalScore = globalScores[channel.id] ?: ChannelPopularity.globalPopularityScore(channel, isArabic)
            val stats = statsMap[channel.id]

            // Rank column shown when sorted by worldwide popularity
            if (sortMode == SortMode.GLOBAL_POPULAR) {
                binding.txtListRank.visibility = View.VISIBLE
                binding.txtListRank.text = "#$rankPos"
                binding.txtListRank.setTextColor(
                    ContextCompat.getColor(
                        ctx,
                        when (rankPos) {
                            1 -> R.color.rank_gold
                            2 -> R.color.rank_silver
                            3 -> R.color.rank_bronze
                            else -> R.color.text_muted
                        }
                    )
                )
            } else {
                binding.txtListRank.visibility = View.GONE
            }

            // Origin badge (Arabic / Foreign)
            if (isArabic) {
                binding.txtOriginBadge.text = ctx.getString(R.string.badge_origin_arabic)
                binding.txtOriginBadge.setBackgroundResource(R.drawable.bg_origin_pill_ar)
                binding.txtOriginBadge.setTextColor(ContextCompat.getColor(ctx, R.color.accent_teal_light))
            } else {
                binding.txtOriginBadge.text = ctx.getString(R.string.badge_origin_foreign)
                binding.txtOriginBadge.setBackgroundResource(R.drawable.bg_origin_pill_foreign)
                binding.txtOriginBadge.setTextColor(ContextCompat.getColor(ctx, R.color.accent_blue))
            }

            binding.txtChannelName.text = channel.name
            val metaParts = buildList {
                add(channel.category)
                if (channel.countryCode.isNotEmpty()) {
                    val flag = CountryNames.flagEmoji(channel.countryCode)
                    val name = CountryNames.displayName(channel.countryCode)
                    add(if (flag.isNotEmpty()) "$flag $name" else name)
                }
                if (channel.isCustom && channel.sourceUrl.isBlank()) add("مضافة")
            }
            binding.txtCategory.text = metaParts.joinToString(" • ")
            binding.txtQualityBadge.text = channel.qualityHint

            // Show Global Score ONLY in Global mode (for recognized global networks >= 45)
            if (sortMode == SortMode.GLOBAL_POPULAR && globalScore >= 45) {
                binding.txtGlobalScoreBadge.text = ctx.getString(R.string.badge_global_score, globalScore)
                binding.txtGlobalScoreBadge.visibility = View.VISIBLE
            } else {
                binding.txtGlobalScoreBadge.visibility = View.GONE
            }

            // Show personal watch history badge ONLY when user selects "سجلي"
            if (sortMode == SortMode.PERSONAL_HISTORY && stats != null && stats.hasHistory) {
                binding.txtWatchBadge.text = stats.formatCompactBadge()
                binding.txtWatchBadge.visibility = View.VISIBLE
            } else {
                binding.txtWatchBadge.visibility = View.GONE
            }

            binding.txtAvatar.text = channel.shortCode
            binding.txtAvatar.textSize = if (channel.shortCode.length >= 4) 10.5f else 12.5f

            val baseColor = runCatching { Color.parseColor(channel.badgeColorHex) }
                .getOrDefault(ContextCompat.getColor(ctx, R.color.accent_teal_dark))
            avatarBg.colors = intArrayOf(baseColor, darkenColor(baseColor, 0.68f))

            binding.activeDot.visibility = if (isActive) View.VISIBLE else View.GONE
            binding.txtNowLiveBadge.visibility = if (isActive) View.VISIBLE else View.GONE
            binding.cardChannel.setCardBackgroundColor(
                ContextCompat.getColor(ctx, if (isActive) R.color.bg_card_active else R.color.bg_surface)
            )
            binding.cardChannel.strokeColor = ContextCompat.getColor(
                ctx, if (isActive) R.color.stroke_active else R.color.stroke_subtle
            )
            binding.cardChannel.strokeWidth = ((if (isActive) 1.5f else 1f) * density).toInt().coerceAtLeast(1)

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

        private fun darkenColor(color: Int, factor: Float): Int {
            val a = Color.alpha(color)
            val r = (Color.red(color) * factor).toInt().coerceIn(0, 255)
            val g = (Color.green(color) * factor).toInt().coerceIn(0, 255)
            val b = (Color.blue(color) * factor).toInt().coerceIn(0, 255)
            return Color.argb(a, r, g, b)
        }
    }

    private object DiffCallback : DiffUtil.ItemCallback<Channel>() {
        override fun areItemsTheSame(oldItem: Channel, newItem: Channel): Boolean = oldItem.id == newItem.id
        override fun areContentsTheSame(oldItem: Channel, newItem: Channel): Boolean = oldItem == newItem
    }
}
