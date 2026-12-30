package com.bathlite.tv.ui

import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.bathlite.tv.R
import com.bathlite.tv.data.ChannelOrigin
import com.bathlite.tv.data.CountryNames
import com.bathlite.tv.data.GlobalRankEntry
import com.bathlite.tv.databinding.ItemGlobalGuideRowBinding
import com.bathlite.tv.model.Channel

data class GlobalGuideRow(
    val rank: Int,
    val entry: GlobalRankEntry,
    val playableChannel: Channel?
)

class GlobalGuideAdapter(
    private val onRowClick: (GlobalGuideRow) -> Unit
) : RecyclerView.Adapter<GlobalGuideAdapter.GuideViewHolder>() {

    private var items: List<GlobalGuideRow> = emptyList()

    fun submitList(newItems: List<GlobalGuideRow>) {
        items = newItems
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): GuideViewHolder {
        val binding = ItemGlobalGuideRowBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return GuideViewHolder(binding)
    }

    override fun getItemCount(): Int = items.size

    override fun onBindViewHolder(holder: GuideViewHolder, position: Int) {
        holder.bind(items[position])
    }

    inner class GuideViewHolder(
        private val binding: ItemGlobalGuideRowBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        private val rankBg = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = 7f * binding.root.resources.displayMetrics.density
        }
        private val avatarBg = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = 9f * binding.root.resources.displayMetrics.density
        }

        init {
            binding.txtGuideRank.background = rankBg
            binding.txtGuideAvatar.background = avatarBg
        }

        fun bind(row: GlobalGuideRow) {
            val ctx = binding.root.context
            val entry = row.entry
            val isAvailable = row.playableChannel != null

            binding.txtGuideRank.text = "#${row.rank}"
            rankBg.setColor(
                ContextCompat.getColor(
                    ctx,
                    when (row.rank) {
                        1 -> R.color.rank_gold
                        2 -> R.color.rank_silver
                        3 -> R.color.rank_bronze
                        else -> R.color.rank_default
                    }
                )
            )
            binding.txtGuideRank.setTextColor(
                ContextCompat.getColor(ctx, if (row.rank <= 3) R.color.bg_obsidian else R.color.text_primary)
            )

            binding.txtGuideAvatar.text = entry.shortCode
            binding.txtGuideAvatar.textSize = if (entry.shortCode.length >= 4) 9f else 10.5f
            avatarBg.setColor(
                runCatching { Color.parseColor(entry.badgeColorHex) }
                    .getOrDefault(ContextCompat.getColor(ctx, R.color.accent_teal_dark))
            )

            binding.txtGuideName.text = entry.displayNameAr
            val originLabel = if (entry.origin == ChannelOrigin.ARABIC) {
                ctx.getString(R.string.badge_origin_arabic)
            } else {
                ctx.getString(R.string.badge_origin_foreign)
            }
            binding.txtGuideMeta.text =
                "$originLabel • ${entry.primaryCategory} • ${CountryNames.displayName(entry.countryCode)}"
            binding.txtGuideScore.text = ctx.getString(R.string.badge_global_score, entry.displayScore)

            if (isAvailable) {
                binding.txtGuideStatus.text = ctx.getString(R.string.badge_rank_available)
                binding.txtGuideStatus.setTextColor(ContextCompat.getColor(ctx, R.color.accent_emerald))
            } else {
                binding.txtGuideStatus.text = ctx.getString(R.string.badge_rank_not_imported)
                binding.txtGuideStatus.setTextColor(ContextCompat.getColor(ctx, R.color.text_muted))
            }

            binding.root.setOnClickListener { onRowClick(row) }
        }
    }
}
