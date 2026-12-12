package com.example.worklink.ui.admin

import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.worklink.R
import com.example.worklink.data.model.AdminJob
import com.example.worklink.data.model.JobStatus
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Danh sách tin chờ duyệt. Một adapter duy nhất cho cả vòng đời màn hình; lọc xong chỉ cần submitList. */
class AdminJobAdapter(
    private val onDetail: (AdminJob) -> Unit,
    private val onApprove: (AdminJob) -> Unit,
    private val onReject: (AdminJob) -> Unit
) : ListAdapter<AdminJob, AdminJobAdapter.JobViewHolder>(DIFF) {

    class JobViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val title: TextView = itemView.findViewById(R.id.tv_admin_job_title)
        val company: TextView = itemView.findViewById(R.id.tv_admin_job_company)
        val date: TextView = itemView.findViewById(R.id.tv_admin_job_date)
        val location: TextView = itemView.findViewById(R.id.tv_admin_job_location)
        val salary: TextView = itemView.findViewById(R.id.tv_admin_job_salary)
        val jobType: TextView = itemView.findViewById(R.id.tv_admin_job_type)
        val status: TextView = itemView.findViewById(R.id.tv_admin_job_status)
        val btnDetail: Button = itemView.findViewById(R.id.btn_admin_job_detail)
        val btnApprove: Button = itemView.findViewById(R.id.btn_admin_job_approve)
        val btnReject: Button = itemView.findViewById(R.id.btn_admin_job_reject)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): JobViewHolder =
        JobViewHolder(LayoutInflater.from(parent.context).inflate(R.layout.item_admin_job, parent, false))

    override fun onBindViewHolder(holder: JobViewHolder, position: Int) {
        val job = getItem(position)
        val context = holder.itemView.context

        holder.title.text = job.title
        holder.company.text = context.getString(
            R.string.admin_labeled_value, context.getString(R.string.admin_job_company), job.company
        )
        holder.date.text = context.getString(R.string.admin_job_posted_date, DATE_FORMAT.format(Date(job.postedAt)))
        holder.location.text = context.getString(
            R.string.admin_labeled_value, context.getString(R.string.admin_job_location), job.location
        )
        holder.salary.text = context.getString(
            R.string.admin_labeled_value, context.getString(R.string.admin_job_salary), salaryText(context, job)
        )
        holder.jobType.text = context.getString(R.string.admin_job_type_value, job.jobType)

        holder.status.setText(job.status.labelRes())
        holder.status.setBackgroundResource(job.status.badgeBackground())
        holder.status.setTextColor(ContextCompat.getColor(context, job.status.badgeTextColor()))

        // Chỉ tin đang chờ duyệt mới có nút Duyệt / Từ chối.
        val isPending = job.status == JobStatus.PENDING
        holder.btnApprove.visibility = if (isPending) View.VISIBLE else View.GONE
        holder.btnReject.visibility = if (isPending) View.VISIBLE else View.GONE

        holder.btnDetail.setOnClickListener { onDetail(job) }
        holder.btnApprove.setOnClickListener { onApprove(job) }
        holder.btnReject.setOnClickListener { onReject(job) }
    }

    private fun salaryText(context: Context, job: AdminJob): String {
        if (job.salaryMin <= 0 && job.salaryMax <= 0) return context.getString(R.string.admin_job_salary_negotiable)
        return context.getString(
            R.string.admin_job_salary_range, job.salaryMin / MILLION, job.salaryMax / MILLION
        )
    }

    private companion object {
        const val MILLION = 1_000_000L
        val DATE_FORMAT = SimpleDateFormat("dd/MM/yyyy", Locale.US)
        val DIFF = object : DiffUtil.ItemCallback<AdminJob>() {
            override fun areItemsTheSame(oldItem: AdminJob, newItem: AdminJob) = oldItem.id == newItem.id
            override fun areContentsTheSame(oldItem: AdminJob, newItem: AdminJob) = oldItem == newItem
        }
    }
}
