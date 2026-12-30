package com.bathlite.tv.ui

import android.graphics.drawable.GradientDrawable
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.bathlite.tv.R
import com.bathlite.tv.data.ChannelOrigin
import com.bathlite.tv.databinding.ItemTopEmptyCtaBinding
import com.bathlite.tv.databinding.ItemTopGroupDividerBinding
import com.bathlite.tv.databinding.ItemTopSectionBinding
import com.bathlite.tv.databinding.ItemTopStatsBannerBinding
import com.bathlite.tv.model.Channel
import com.bathlite.tv.model.ChannelStats

sealed class TopSectionItem {
    data class StatsBanner(
        val arabicCount: Int,
        val foreignCount: Int,
        val totalWatches: Int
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
        val channels: List<Channel>,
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
    private val onImportWorldClick: () -> Unit
) : RecyclerView.Adapter<RecyclerView.ViewHolder>() {

    private val sharedPool = RecyclerView.RecycledViewPool()
    private var items: List<TopSectionItem> = emptyList()
    private var activeChannelId: String? = null
    private var favoriteIds: Set<String> = emptySet()
    private var statsMap: Map<String, ChannelStats> = emptyMap()

    fun submitData(
        newItems: List<TopSectionItem>,
        activeId: String?,
        favorites: Set<String>,
        stats: Map<String, ChannelStats>
    ) {
        items = newItems
        activeChannelId = activeId
        favoriteIds = favorites
        statsMap = stats
        notifyDataSetChanged()
    }

    fun updateSelectionState(
        activeId: String?,
        favorites: Set<String>,
        stats: Map<String, ChannelStats>
    ) {
        activeChannelId = activeId
        favoriteIds = favorites
        statsMap = stats
        notifyDataSetChanged()
    }

    override fun getItemViewType(position: Int): Int = when (items[position]) {
        is TopSectionItem.StatsBanner -> TYPE_STATS
        is TopSectionItem.GroupDivider -> TYPE_DIVIDER
        is TopSectionItem.CarouselSection -> TYPE_SECTION
        is TopSectionItem.EmptyForeignCta -> TYPE_EMPTY_FOREIGN
    }

    override fun getItemCount(): Int = items.size

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        return when (viewType) {
            TYPE_STATS -> StatsViewHolder(ItemTopStatsBannerBinding.inflate(inflater, parent, false))
            TYPE_DIVIDER -> DividerViewHolder(ItemTopGroupDividerBinding.inflate(inflater, parent, false))
            TYPE_EMPTY_FOREIGN -> EmptyForeignViewHolder(ItemTopEmptyCtaBinding.inflate(inflater, parent, false))
            else -> SectionViewHolder(ItemTopSectionBinding.inflate(inflater, parent, false))
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        when (val item = items[position]) {
            is TopSectionItem.StatsBanner -> (holder as StatsViewHolder).bind(item)
            is TopSectionItem.GroupDivider -> (holder as DividerViewHolder).bind(item)
            is TopSectionItem.CarouselSection -> (holder as SectionViewHolder).bind(item)
            is TopSectionItem.EmptyForeignCta -> (holder as EmptyForeignViewHolder).bind()
        }
    }

    private class StatsViewHolder(
        private val binding: ItemTopStatsBannerBinding
    ) : RecyclerView.ViewHolder(binding.root) {
        fun bind(item: TopSectionItem.StatsBanner) {
            binding.txtStatsArabicCount.text = item.arabicCount.toString()
            binding.txtStatsForeignCount.text = item.foreignCount.toString()
            binding.txtStatsTotalViews.text = item.totalWatches.toString()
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

            cardAdapter.updateState(activeChannelId, favoriteIds, statsMap)
            cardAdapter.submitList(section.channels)
        }
    }

    companion object {
        private const val TYPE_STATS = 0
        private const val TYPE_DIVIDER = 1
        private const val TYPE_SECTION = 2
        private const val TYPE_EMPTY_FOREIGN = 3
    }
}
