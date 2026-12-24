package com.example.c001apk.ui.search

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.c001apk.R
import com.example.c001apk.logic.model.StringEntity
import com.example.c001apk.ui.blacklist.IOnItemClickListener

class HistoryAdapter :
    ListAdapter<StringEntity, HistoryAdapter.ViewHolder>(HistoryDiffCallback()) {

    private lateinit var iOnItemClickListener: IOnItemClickListener
    var onSelectionChanged: ((Int) -> Unit)? = null
    private val selected = linkedSetOf<String>()
    val selectedItems: List<String> get() = selected.toList()
    val selectionMode: Boolean get() = selected.isNotEmpty()

    fun setOnItemClickListener(iOnItemClickListener: IOnItemClickListener) {
        this.iOnItemClickListener = iOnItemClickListener
    }

    fun clearSelection() {
        selected.clear()
        onSelectionChanged?.invoke(0)
        notifyDataSetChanged()
    }

    private fun toggle(data: String) {
        if (!selected.remove(data)) selected.add(data)
        onSelectionChanged?.invoke(selected.size)
        notifyDataSetChanged()
    }

    class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        var keyWord: TextView = view.findViewById(R.id.keyWord)
        val delete: ImageView = view.findViewById(R.id.delete)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view =
            LayoutInflater.from(parent.context).inflate(R.layout.item_search_history, parent, false)
        val viewHolder = ViewHolder(view)
        viewHolder.keyWord.setOnLongClickListener {
            toggle(viewHolder.keyWord.text.toString())
            true
        }
        viewHolder.delete.setOnClickListener {
            if (selectionMode) {
                toggle(viewHolder.keyWord.text.toString())
            } else {
                iOnItemClickListener.onItemDeleteClick(viewHolder.keyWord.text.toString())
                viewHolder.delete.isVisible = false
            }
        }
        viewHolder.keyWord.setOnClickListener {
            if (selectionMode) toggle(viewHolder.keyWord.text.toString())
            else iOnItemClickListener.onItemClick(viewHolder.keyWord.text.toString())
        }
        return viewHolder
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val data = currentList[position].data
        holder.keyWord.text = data
        val isSelected = data in selected
        holder.delete.isVisible = isSelected
        holder.keyWord.alpha = if (isSelected) 0.45f else 1f
    }
}

class HistoryDiffCallback : DiffUtil.ItemCallback<StringEntity>() {
    override fun areItemsTheSame(
        oldItem: StringEntity,
        newItem: StringEntity
    ): Boolean {
        return oldItem.data == newItem.data
    }

    override fun areContentsTheSame(
        oldItem: StringEntity,
        newItem: StringEntity
    ): Boolean {
        return oldItem.data == newItem.data
    }
}
