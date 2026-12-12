package com.example.worklink.ui.admin

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.worklink.R
import com.example.worklink.data.model.AdminUser

/** Danh sách người dùng. Một adapter duy nhất; lọc xong chỉ cần submitList. */
class AdminUserAdapter(
    private val onClick: (AdminUser) -> Unit
) : ListAdapter<AdminUser, AdminUserAdapter.UserViewHolder>(DIFF) {

    class UserViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val avatar: TextView = itemView.findViewById(R.id.tv_admin_user_avatar)
        val name: TextView = itemView.findViewById(R.id.tv_admin_user_name)
        val email: TextView = itemView.findViewById(R.id.tv_admin_user_email)
        val role: TextView = itemView.findViewById(R.id.tv_admin_user_role)
        val status: TextView = itemView.findViewById(R.id.tv_admin_user_status)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): UserViewHolder =
        UserViewHolder(LayoutInflater.from(parent.context).inflate(R.layout.item_admin_user, parent, false))

    override fun onBindViewHolder(holder: UserViewHolder, position: Int) {
        val user = getItem(position)
        val context = holder.itemView.context

        holder.avatar.text = user.name.firstOrNull()?.uppercase() ?: "?"
        holder.name.text = user.name
        holder.email.text = user.email
        holder.role.setText(user.role.labelRes())

        holder.status.setText(user.status.labelRes())
        holder.status.setBackgroundResource(user.status.badgeBackground())
        holder.status.setTextColor(ContextCompat.getColor(context, user.status.badgeTextColor()))
        holder.itemView.setOnClickListener { onClick(user) }
    }

    private companion object {
        val DIFF = object : DiffUtil.ItemCallback<AdminUser>() {
            override fun areItemsTheSame(oldItem: AdminUser, newItem: AdminUser) = oldItem.id == newItem.id
            override fun areContentsTheSame(oldItem: AdminUser, newItem: AdminUser) = oldItem == newItem
        }
    }
}
