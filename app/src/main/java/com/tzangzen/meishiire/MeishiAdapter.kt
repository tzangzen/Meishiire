package com.tzangzen.meishiire

import android.content.res.Configuration
import android.util.TypedValue
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import com.tzangzen.meishiire.util.CardLanguageHelper
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class MeishiAdapter(
    private var meishiList: List<Meishi>,
    private val onItemClick: (Meishi) -> Unit,
    private val onItemLongClick: ((Meishi) -> Unit)? = null,
    private val onSelectionChanged: ((count: Int) -> Unit)? = null
) : RecyclerView.Adapter<MeishiAdapter.MeishiViewHolder>() {

    private val adapterScope = CoroutineScope(Dispatchers.Main + Job())

    var isSelectionMode: Boolean = false
        private set
    val selectedIds = mutableSetOf<Long>()

    class MeishiViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val ivThumb: ImageView = itemView.findViewById(R.id.ivItemThumb)
        val tvName: TextView = itemView.findViewById(R.id.tvItemName)
        val tvKana: TextView = itemView.findViewById(R.id.tvItemKana)
        val tvCompany: TextView = itemView.findViewById(R.id.tvItemCompany)
        val tvRole: TextView = itemView.findViewById(R.id.tvItemRole)
        val ivCheck: ImageView? = itemView.findViewById(R.id.ivSelectionCheck)
        var loadJob: Job? = null
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): MeishiViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_meishi, parent, false)
        return MeishiViewHolder(view)
    }

    override fun onBindViewHolder(holder: MeishiViewHolder, position: Int) {
        val item = meishiList[position]
        val context = holder.itemView.context

        val cardLocale = CardLanguageHelper.resolveCardLocale(context, item.cardLang)
        holder.tvName.textLocale = cardLocale
        holder.tvKana.textLocale = cardLocale
        holder.tvCompany.textLocale = cardLocale
        holder.tvRole.textLocale = cardLocale

        val fullName = "${item.lastName} ${item.firstName}".trim()
        holder.tvName.text = fullName

        val fullKana = "${item.lastNameKana} ${item.firstNameKana}".trim()
        if (fullKana.isNotEmpty()) {
            holder.tvKana.text = fullKana
            holder.tvKana.visibility = View.VISIBLE
        } else {
            holder.tvKana.visibility = View.GONE
        }

        holder.tvCompany.text = item.company.ifEmpty { context.getString(R.string.placeholder_no_company) }

        val role = "${item.department} ${item.title}".trim()
        holder.tvRole.text = role.ifEmpty { context.getString(R.string.placeholder_no_role) }

        // Multi-select indicator and background feedback
        val isSelected = selectedIds.contains(item.id)
        if (isSelectionMode) {
            holder.ivCheck?.visibility = View.VISIBLE
            if (isSelected) {
                holder.ivCheck?.setImageResource(R.drawable.ic_check_circle_filled)
                holder.ivCheck?.contentDescription = context.getString(R.string.item_selected)
                val typedValue = TypedValue()
                context.theme.resolveAttribute(com.google.android.material.R.attr.colorSurfaceVariant, typedValue, true)
                holder.itemView.setBackgroundColor(typedValue.data)
            } else {
                holder.ivCheck?.setImageResource(R.drawable.ic_check_circle_outline)
                holder.ivCheck?.contentDescription = context.getString(R.string.item_not_selected)
                holder.itemView.setBackgroundColor(ContextCompat.getColor(context, R.color.card_bg))
            }
        } else {
            holder.ivCheck?.visibility = View.GONE
            holder.itemView.setBackgroundColor(ContextCompat.getColor(context, R.color.card_bg))
        }

        // Cancel any load still running from a previous bind
        holder.loadJob?.cancel()

        val imgPath = item.imagePath
        if (imgPath.isNotBlank() && File(imgPath).exists()) {
            val cacheKey = "thumb_${imgPath}_180x180_${File(imgPath).lastModified()}"
            val cached = ImageUtils.getFromCache(cacheKey)
            if (cached != null) {
                holder.ivThumb.setImageBitmap(cached)
            } else {
                holder.ivThumb.setImageDrawable(null)
                holder.ivThumb.tag = cacheKey
                holder.loadJob = adapterScope.launch {
                    val bitmap = withContext(Dispatchers.IO) {
                        ImageUtils.loadThumbnailBitmap(imgPath, 180, 180)
                    }
                    if (holder.ivThumb.tag == cacheKey && bitmap != null) {
                        holder.ivThumb.setImageBitmap(bitmap)
                    }
                }
            }
        } else {
            val isDark = (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
            val cacheKey = DigitalCardThumbGenerator.buildCacheKey(item, isDark)
            val cached = ImageUtils.getFromCache(cacheKey)

            if (cached != null) {
                holder.ivThumb.setImageBitmap(cached)
            } else {
                holder.ivThumb.setImageDrawable(null)
                holder.ivThumb.tag = cacheKey
                holder.loadJob = adapterScope.launch {
                    val bitmap = withContext(Dispatchers.Default) {
                        val gen = DigitalCardThumbGenerator.generate(context, item)
                        ImageUtils.putToCache(cacheKey, gen)
                        gen
                    }
                    if (holder.ivThumb.tag == cacheKey) {
                        holder.ivThumb.setImageBitmap(bitmap)
                    }
                }
            }
        }

        // Click: toggle selection in multi-select mode, otherwise open detail
        holder.itemView.setOnClickListener {
            if (isSelectionMode) {
                toggleItemSelection(item.id, position)
            } else {
                onItemClick(item)
            }
        }

        // Long click: enter multi-select mode
        holder.itemView.setOnLongClickListener {
            if (!isSelectionMode) {
                onItemLongClick?.invoke(item)
                true
            } else {
                false
            }
        }
    }

    override fun getItemCount(): Int = meishiList.size

    fun updateData(newList: List<Meishi>) {
        meishiList = newList
        notifyDataSetChanged()
    }

    fun getCurrentList(): List<Meishi> = meishiList

    fun enterSelectionMode(initialSelectedId: Long? = null) {
        isSelectionMode = true
        selectedIds.clear()
        if (initialSelectedId != null) {
            selectedIds.add(initialSelectedId)
        }
        notifyDataSetChanged()
        onSelectionChanged?.invoke(selectedIds.size)
    }

    fun exitSelectionMode() {
        isSelectionMode = false
        selectedIds.clear()
        notifyDataSetChanged()
        onSelectionChanged?.invoke(0)
    }

    private fun toggleItemSelection(id: Long, position: Int) {
        if (selectedIds.contains(id)) {
            selectedIds.remove(id)
        } else {
            selectedIds.add(id)
        }
        notifyItemChanged(position)
        onSelectionChanged?.invoke(selectedIds.size)
    }

    fun selectAll(ids: Collection<Long>) {
        selectedIds.addAll(ids)
        notifyDataSetChanged()
        onSelectionChanged?.invoke(selectedIds.size)
    }

    fun deselectAll() {
        selectedIds.clear()
        notifyDataSetChanged()
        onSelectionChanged?.invoke(0)
    }
}
