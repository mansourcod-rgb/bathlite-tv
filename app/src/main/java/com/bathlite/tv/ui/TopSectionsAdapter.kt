package com.bathlite.tv.ui

import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.bathlite.tv.R
import com.bathlite.tv.data.ChannelOrigin
import com.bathlite.tv.data.RankedChannel
import com.bathlite.tv.databinding.ItemTopEmptyCtaBinding
import com.bathlite.tv.databinding.ItemTopGroupDividerBinding
import com.bathlite.tv.databinding.ItemTopPodiumBinding
import com.bathlite.tv.databinding.ItemTopSectionBinding
import com.bathlite.tv.databinding.ItemTopStatsBannerBinding
import com.bathlite.tv.model.Channel

sealed class TopSectionItem {
    data class StatsBanner(
        val arabicCount: Int,
        val foreignCount: Int,
        val globallyRankedCount: Int
    ) : TopSectionItem()

    data class PodiumSection(
        val title: String,
        val subtitle: String,
        val topThree: List<RankedChannel>
    ) : TopSectionItem()

    data class GroupDivider(
        val title: String,
        val subtitle: String
    ) : TopSectionItem()

    data class CarouselSection(
        val id: String,
        val title: String,
        val totalCount: Int,
        val accentColorRes: Int,
        val channels: List<RankedChannel>,
        val targetOrigin: ChannelOrigin,
        val targetCategory: String?
    ) : TopSectionItem()

    object EmptyForeignCta : TopSectionItem()
}

class TopSectionsAdapter(
    private val onChannelClick: (Channel) -> Unit,
    private val onFavoriteClick: (Channel) -> Unit,
    private val onCustomLongClick: (Channel) -> Unit,
    private val onSeeAllClick: (TopSectionItem.CarouselSection) -> Unit,
    private val onImportWorldClick: () -> Unit,
    private val onOpenGlobalGuideClick: () -> Unit
) : RecyclerView.Adapter<RecyclerView.ViewHolder>() {

    private val sharedPool = RecyclerView.RecycledViewPool()
    private var attachedRecyclerView: RecyclerView? = null
    private var items: List<TopSectionItem> = emptyList()
    private var activeChannelId: String? = null
    private var favoriteIds: Set<String> = emptySet()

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

    fun submitData(
        newItems: List<TopSectionItem>,
        activeId: String?,
        favorites: Set<String>
    ) {
        items = newItems
        activeChannelId = activeId
        favoriteIds = favorites
        safeNotifyDataSetChanged()
    }

    fun updateSelectionState(
        activeId: String?,
        favorites: Set<String>
    ) {
        activeChannelId = activeId
        favoriteIds = favorites
        safeNotifyDataSetChanged()
    }

    override fun getItemViewType(position: Int): Int = when (items[position]) {
        is TopSectionItem.StatsBanner -> TYPE_STATS
        is TopSectionItem.PodiumSection -> TYPE_PODIUM
        is TopSectionItem.GroupDivider -> TYPE_DIVIDER
        is TopSectionItem.CarouselSection -> TYPE_SECTION
        is TopSectionItem.EmptyForeignCta -> TYPE_EMPTY_FOREIGN
    }

    override fun getItemCount(): Int = items.size

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        return when (viewType) {
            TYPE_STATS -> StatsViewHolder(ItemTopStatsBannerBinding.inflate(inflater, parent, false))
            TYPE_PODIUM -> PodiumViewHolder(ItemTopPodiumBinding.inflate(inflater, parent, false))
            TYPE_DIVIDER -> DividerViewHolder(ItemTopGroupDividerBinding.inflate(inflater, parent, false))
            TYPE_EMPTY_FOREIGN -> EmptyForeignViewHolder(ItemTopEmptyCtaBinding.inflate(inflater, parent, false))
            else -> SectionViewHolder(ItemTopSectionBinding.inflate(inflater, parent, false))
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        when (val item = items[position]) {
            is TopSectionItem.StatsBanner -> (holder as StatsViewHolder).bind(item)
            is TopSectionItem.PodiumSection -> (holder as PodiumViewHolder).bind(item)
            is TopSectionItem.GroupDivider -> (holder as DividerViewHolder).bind(item)
            is TopSectionItem.CarouselSection -> (holder as SectionViewHolder).bind(item)
            is TopSectionItem.EmptyForeignCta -> (holder as EmptyForeignViewHolder).bind()
        }
    }

    private inner class StatsViewHolder(
        private val binding: ItemTopStatsBannerBinding
    ) : RecyclerView.ViewHolder(binding.root) {
        fun bind(item: TopSectionItem.StatsBanner) {
            binding.txtStatsArabicCount.text = item.arabicCount.toString()
            binding.txtStatsForeignCount.text = item.foreignCount.toString()
            binding.txtStatsRankedCount.text = item.globallyRankedCount.toString()
            binding.btnOpenGlobalGuide.setOnClickListener { onOpenGlobalGuideClick() }
        }
    }

    private inner class PodiumViewHolder(
        private val binding: ItemTopPodiumBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        private val density = binding.root.resources.displayMetrics.density
        private val bg1 = GradientDrawable(
            GradientDrawable.Orientation.TL_BR,
            intArrayOf(0xFF0D9488.toInt(), 0xFF0F766E.toInt())
        ).apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = 13f * density
        }
        private val bg2 = GradientDrawable(
            GradientDrawable.Orientation.TL_BR,
            intArrayOf(0xFF0284C7.toInt(), 0xFF0369A1.toInt())
        ).apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = 11f * density
        }
        private val bg3 = GradientDrawable(
            GradientDrawable.Orientation.TL_BR,
            intArrayOf(0xFFD97706.toInt(), 0xFFB45309.toInt())
        ).apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = 11f * density
        }

        init {
            binding.txtPodium1Avatar.background = bg1
            binding.txtPodium2Avatar.background = bg2
            binding.txtPodium3Avatar.background = bg3
        }

        fun bind(section: TopSectionItem.PodiumSection) {
            val ctx = binding.root.context
            binding.txtPodiumTitle.text = section.title
            binding.txtPodiumSubtitle.text = section.subtitle

            val first = section.topThree.getOrNull(0)
            val second = section.topThree.getOrNull(1)
            val third = section.topThree.getOrNull(2)

            if (first != null) {
                binding.cardPodium1.visibility = View.VISIBLE
                binding.txtPodium1Name.text = first.channel.name
                binding.txtPodium1Avatar.text = first.channel.shortCode
                binding.txtPodium1Avatar.textSize = if (first.channel.shortCode.length >= 4) 10.5f else 12.5f
                val c1 = runCatching { Color.parseColor(first.channel.badgeColorHex) }
                    .getOrDefault(ContextCompat.getColor(ctx, R.color.accent_teal_dark))
                bg1.colors = intArrayOf(c1, darkenColor(c1, 0.68f))
                binding.txtPodium1Origin.text = if (first.isArabic) {
                    ctx.getString(R.string.badge_origin_arabic)
                } else {
                    ctx.getString(R.string.badge_origin_foreign)
                }
                binding.txtPodium1Score.text = ctx.getString(R.string.badge_global_score, first.globalScore)
                binding.cardPodium1.setOnClickListener { onChannelClick(first.channel) }
            } else {
                binding.cardPodium1.visibility = View.INVISIBLE
            }

            if (second != null) {
                binding.cardPodium2.visibility = View.VISIBLE
                binding.txtPodium2Name.text = second.channel.name
                binding.txtPodium2Avatar.text = second.channel.shortCode
                binding.txtPodium2Avatar.textSize = if (second.channel.shortCode.length >= 4) 9.5f else 11f
                val c2 = runCatching { Color.parseColor(second.channel.badgeColorHex) }
                    .getOrDefault(ContextCompat.getColor(ctx, R.color.accent_blue))
                bg2.colors = intArrayOf(c2, darkenColor(c2, 0.68f))
                binding.txtPodium2Score.text = ctx.getString(R.string.badge_global_score, second.globalScore)
                binding.cardPodium2.setOnClickListener { onChannelClick(second.channel) }
            } else {
                binding.cardPodium2.visibility = View.INVISIBLE
            }

            if (third != null) {
                binding.cardPodium3.visibility = View.VISIBLE
                binding.txtPodium3Name.text = third.channel.name
                binding.txtPodium3Avatar.text = third.channel.shortCode
                binding.txtPodium3Avatar.textSize = if (third.channel.shortCode.length >= 4) 9.5f else 11f
                val c3 = runCatching { Color.parseColor(third.channel.badgeColorHex) }
                    .getOrDefault(ContextCompat.getColor(ctx, R.color.accent_amber))
                bg3.colors = intArrayOf(c3, darkenColor(c3, 0.68f))
                binding.txtPodium3Score.text = ctx.getString(R.string.badge_global_score, third.globalScore)
                binding.cardPodium3.setOnClickListener { onChannelClick(third.channel) }
            } else {
                binding.cardPodium3.visibility = View.INVISIBLE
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

    private class DividerViewHolder(
        private val binding: ItemTopGroupDividerBinding
    ) : RecyclerView.ViewHolder(binding.root) {
        fun bind(item: TopSectionItem.GroupDivider) {
            binding.txtGroupTitle.text = item.title
            binding.txtGroupSubtitle.text = item.subtitle
        }
    }

    private inner class EmptyForeignViewHolder(
        private val binding: ItemTopEmptyCtaBinding
    ) : RecyclerView.ViewHolder(binding.root) {
        fun bind() {
            binding.btnImportWorldCta.setOnClickListener { onImportWorldClick() }
        }
    }

    private inner class SectionViewHolder(
        private val binding: ItemTopSectionBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        private val accentBarBg = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = 3f * binding.root.resources.displayMetrics.density
        }

        private val cardAdapter = TopChannelCardAdapter(
            onChannelClick = onChannelClick,
            onFavoriteClick = onFavoriteClick,
            onCustomLongClick = onCustomLongClick
        )

        init {
            binding.sectionAccentBar.background = accentBarBg
            binding.rvSectionChannels.apply {
                layoutManager = LinearLayoutManager(context, LinearLayoutManager.HORIZONTAL, false)
                adapter = cardAdapter
                setRecycledViewPool(sharedPool)
                itemAnimator = null
            }
        }

        fun bind(section: TopSectionItem.CarouselSection) {
            val ctx = binding.root.context
            accentBarBg.setColor(ContextCompat.getColor(ctx, section.accentColorRes))
            binding.txtSectionTitle.text = section.title
            binding.txtSectionCount.text = ctx.getString(R.string.channels_count, section.totalCount)
            binding.btnSectionSeeAll.visibility = if (section.totalCount > 0) View.VISIBLE else View.GONE
            binding.btnSectionSeeAll.setOnClickListener { onSeeAllClick(section) }

            cardAdapter.submitData(section.channels, activeChannelId, favoriteIds)
        }
    }

    companion object {
        private const val TYPE_STATS = 0
        private const val TYPE_PODIUM = 1
        private const val TYPE_DIVIDER = 2
        private const val TYPE_SECTION = 3
        private const val TYPE_EMPTY_FOREIGN = 4
    }
}
