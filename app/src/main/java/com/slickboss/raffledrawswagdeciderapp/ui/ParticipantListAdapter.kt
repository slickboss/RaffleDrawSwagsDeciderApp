package com.slickboss.raffledrawswagdeciderapp.ui

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.slickboss.raffledrawswagdeciderapp.R
import com.slickboss.raffledrawswagdeciderapp.model.Participant

class ParticipantListAdapter(
    private var participants: List<Participant>,
    private val onDeleteClicked: (Participant) -> Unit
) : RecyclerView.Adapter<ParticipantListAdapter.ViewHolder>() {

    class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val tvName: TextView = view.findViewById(R.id.tvParticipantName)
        val tvWinnerBadge: TextView = view.findViewById(R.id.tvWinnerBadge)
        val btnDelete: ImageButton = view.findViewById(R.id.btnDeleteParticipant)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_participant_manage, parent, false)
        return ViewHolder(view)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val participant = participants[position]
        holder.tvName.text = participant.name
        holder.tvWinnerBadge.visibility = if (participant.isSelected) View.VISIBLE else View.GONE
        holder.btnDelete.setOnClickListener {
            onDeleteClicked(participant)
        }
    }

    override fun getItemCount(): Int = participants.size

    fun updateList(newList: List<Participant>) {
        participants = newList
        notifyDataSetChanged()
    }
}
