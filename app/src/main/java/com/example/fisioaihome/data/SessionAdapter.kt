package com.example.fisioaihome.data

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.fisioaihome.R
import java.text.SimpleDateFormat
import java.util.*

class SessionAdapter :
    ListAdapter<SessionEntity, SessionAdapter.SessionViewHolder>(DIFF) {

    companion object {
        val DIFF = object : DiffUtil.ItemCallback<SessionEntity>() {
            override fun areItemsTheSame(
                oldItem: SessionEntity,
                newItem: SessionEntity
            ) = oldItem.id == newItem.id

            override fun areContentsTheSame(
                oldItem: SessionEntity,
                newItem: SessionEntity
            ) = oldItem == newItem
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): SessionViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_session, parent, false)
        return SessionViewHolder(view)
    }

    override fun onBindViewHolder(holder: SessionViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    class SessionViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val tvDate: TextView = itemView.findViewById(R.id.tvDate)
        private val tvCount: TextView = itemView.findViewById(R.id.tvCount)

        fun bind(session: SessionEntity) {
            val sdf = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())
            tvDate.text = sdf.format(Date(session.timestamp))
            tvCount.text = "Agachamentos: ${session.reps}"
        }
    }
}
