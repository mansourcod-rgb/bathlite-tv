package com.bathlite.tv.ui

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.bathlite.tv.R
import com.bathlite.tv.databinding.ItemCategoryCardBinding

data class CategorySummary(
    val category: String,
    val totalCount: Int,
    val arabicCount: Int,
    val foreignCount: Int,
    val leaderName: String,
    val leaderScore: Int,
    val accentColorRes: Int
)

class CategoryGridAdapter(
    private val onCategoryClick: (CategorySummary) -> Unit
) : RecyclerView.Adapter<CategoryGridAdapter.CategoryViewHolder>() {

    private var items: List<CategorySummary> = emptyList()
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

    fun submitList(newItems: List<CategorySummary>) {
        items = newItems
        safeNotifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): CategoryViewHolder {
        val binding = ItemCategoryCardBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return CategoryViewHolder(binding)
    }

    override fun getItemCount(): Int = items.size

    override fun onBindViewHolder(holder: CategoryViewHolder, position: Int) {
        holder.bind(items[position])
    }

    inner class CategoryViewHolder(
        private val binding: ItemCategoryCardBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(item: CategorySummary) {
            val ctx = binding.root.context
            binding.viewCategoryAccent.setBackgroundColor(ContextCompat.getColor(ctx, item.accentColorRes))
            binding.txtCategoryTitle.text = item.category
            binding.txtCategoryTotal.text = ctx.getString(R.string.channels_count, item.totalCount)
            binding.txtCategoryBreakdown.text = "${item.arabicCount} عربية  •  ${item.foreignCount} أجنبية"
            binding.txtCategoryLeader.text = if (item.leaderName.isNotBlank()) "#1 ${item.leaderName}" else "—"
            binding.txtCategoryLeaderScore.text = if (item.leaderScore > 0) {
                ctx.getString(R.string.badge_global_score, item.leaderScore)
            } else {
                ""
            }
            binding.root.setOnClickListener { onCategoryClick(item) }
        }
    }
}
