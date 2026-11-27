package com.tzangzen.meishiire

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView

class RelatedMeishiAdapter(
    private var items: List<RelatedMeishiItem>,
    private val onItemClick: (RelatedMeishiItem) -> Unit,
    private val onItemLongClick: (RelatedMeishiItem) -> Unit
) : RecyclerView.Adapter<RelatedMeishiAdapter.ViewHolder>() {

    class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val tvRelatedName: TextView = view.findViewById(R.id.tvRelatedName)
        val tvRelationType: TextView = view.findViewById(R.id.tvRelationType)
        val tvRelatedCompany: TextView = view.findViewById(R.id.tvRelatedCompany)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val v = LayoutInflater.from(parent.context).inflate(R.layout.item_related_meishi, parent, false)
        return ViewHolder(v)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val item = items[position]
        val target = item.targetMeishi
        val fullName = "${target.lastName} ${target.firstName}".trim().ifEmpty { target.company }
        holder.tvRelatedName.text = fullName
        holder.tvRelationType.text = item.relationType.ifEmpty { "关联" }

        val detailParts = mutableListOf<String>()
        if (target.company.isNotBlank()) detailParts.add(target.company)
        if (target.title.isNotBlank()) detailParts.add(target.title)
        holder.tvRelatedCompany.text = detailParts.joinToString(" / ").ifEmpty { "" }
        holder.tvRelatedCompany.visibility = if (detailParts.isEmpty()) View.GONE else View.VISIBLE

        holder.itemView.setOnClickListener { onItemClick(item) }
        holder.itemView.setOnLongClickListener {
            onItemLongClick(item)
            true
        }
    }

    override fun getItemCount(): Int = items.size

    fun updateData(newItems: List<RelatedMeishiItem>) {
        items = newItems
        notifyDataSetChanged()
    }
}
