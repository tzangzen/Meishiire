package com.tzangzen.meishiire

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView

class MeetingMemoAdapter(
    private var memos: List<MeetingMemo>,
    private val onItemClick: (MeetingMemo) -> Unit,
    private val onItemLongClick: (MeetingMemo) -> Unit
) : RecyclerView.Adapter<MeetingMemoAdapter.MemoViewHolder>() {

    class MemoViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val tvMemoDate: TextView = view.findViewById(R.id.tvMemoDate)
        val tvMemoLocation: TextView = view.findViewById(R.id.tvMemoLocation)
        val tvMemoNotes: TextView = view.findViewById(R.id.tvMemoNotes)
        val tvMemoFollowUp: TextView = view.findViewById(R.id.tvMemoFollowUp)
        val layoutFollowUp: View = view.findViewById(R.id.layoutFollowUp)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): MemoViewHolder {
        val v = LayoutInflater.from(parent.context).inflate(R.layout.item_meeting_memo, parent, false)
        return MemoViewHolder(v)
    }

    override fun onBindViewHolder(holder: MemoViewHolder, position: Int) {
        val memo = memos[position]
        holder.tvMemoDate.text = memo.meetingDate.ifEmpty { memo.createdAt }
        holder.tvMemoLocation.text = memo.location
        holder.tvMemoLocation.visibility = if (memo.location.isBlank()) View.GONE else View.VISIBLE
        holder.tvMemoNotes.text = memo.notes

        if (memo.followUp.isNotBlank()) {
            holder.layoutFollowUp.visibility = View.VISIBLE
            holder.tvMemoFollowUp.text = memo.followUp
        } else {
            holder.layoutFollowUp.visibility = View.GONE
        }

        holder.itemView.setOnClickListener { onItemClick(memo) }
        holder.itemView.setOnLongClickListener {
            onItemLongClick(memo)
            true
        }
    }

    override fun getItemCount(): Int = memos.size

    fun updateData(newMemos: List<MeetingMemo>) {
        memos = newMemos
        notifyDataSetChanged()
    }
}
