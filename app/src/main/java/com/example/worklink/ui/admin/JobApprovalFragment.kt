package com.example.worklink.ui.admin

import android.content.DialogInterface
import android.os.Bundle
import android.view.View
import android.widget.EditText
import android.widget.TextView
import androidx.core.widget.doAfterTextChanged
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.worklink.R
import com.example.worklink.ui.common.showJobDetailDialog
import com.example.worklink.core.base.BaseFragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.worklink.appContainer
import com.example.worklink.core.ext.simpleViewModelFactory
import kotlinx.coroutines.launch
import com.example.worklink.data.model.AdminJob
import com.example.worklink.data.model.JobStatus
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout

/**
 * Tab Duyệt tin của Quản trị. Duyệt và Từ chối đều có hộp thoại xác nhận;
 * Từ chối bắt buộc nhập lý do trong hộp thoại (không còn ô nhập trong từng dòng).
 */
class JobApprovalFragment : BaseFragment(R.layout.fragment_admin_job_approval) {

    private lateinit var edtSearch: EditText
    private lateinit var adapter: AdminJobAdapter

    /** Chip lọc: khóa null = "Tất cả". */
    private val chips = LinkedHashMap<JobStatus?, TextView>()

    private val viewModel by lazy {
        val repo = requireContext().appContainer.adminRepository
        ViewModelProvider(this, simpleViewModelFactory { AdminJobsViewModel(repo) })[AdminJobsViewModel::class.java]
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        edtSearch = view.findViewById(R.id.edt_admin_jobs_search)

        chips.clear()
        chips[null] = view.findViewById(R.id.tv_admin_job_filter_all)
        chips[JobStatus.PENDING] = view.findViewById(R.id.tv_admin_job_filter_pending)
        chips[JobStatus.APPROVED] = view.findViewById(R.id.tv_admin_job_filter_approved)
        chips[JobStatus.REJECTED] = view.findViewById(R.id.tv_admin_job_filter_rejected)
        chips.forEach { (status, chip) ->
            chip.setOnClickListener { viewModel.setStatus(status) }
        }

        adapter = AdminJobAdapter(
            onDetail = { job ->
                viewLifecycleOwner.lifecycleScope.launch {
                    requireContext().appContainer.jobRepository.findJob(job.id)?.let { requireContext().showJobDetailDialog(it) }
                }
            },
            onApprove = ::confirmApprove,
            onReject = ::askRejectReason
        )
        view.findViewById<RecyclerView>(R.id.rv_admin_jobs).apply {
            layoutManager = LinearLayoutManager(requireContext())
            adapter = this@JobApprovalFragment.adapter
        }

        edtSearch.doAfterTextChanged { viewModel.setQuery(it?.toString().orEmpty()) }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch { viewModel.jobs.collect { adapter.submitList(it) } }
                launch {
                    viewModel.status.collect { selected ->
                        chips.forEach { (status, chip) -> chip.isSelected = status == selected }
                    }
                }
            }
        }
    }

    private fun confirmApprove(job: AdminJob) {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.admin_job_approve_dialog_title)
            .setMessage(getString(R.string.admin_job_approve_dialog_message, job.title))
            .setNegativeButton(R.string.admin_action_cancel, null)
            .setPositiveButton(R.string.admin_job_approve) { _, _ ->
                viewModel.approve(job.id)
                toast(R.string.admin_job_approved_toast)
            }
            .show()
    }

    /** Hộp thoại từ chối: bắt buộc có lý do, thiếu thì báo lỗi và giữ hộp thoại mở. */
    private fun askRejectReason(job: AdminJob) {
        val content = layoutInflater.inflate(R.layout.dialog_admin_reject_reason, null)
        val reasonLayout = content.findViewById<TextInputLayout>(R.id.til_admin_reject_reason)
        val reasonInput = content.findViewById<TextInputEditText>(R.id.et_admin_reject_reason)
        reasonInput.doAfterTextChanged { reasonLayout.error = null }

        val dialog = MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.admin_job_reject_dialog_title)
            .setMessage(getString(R.string.admin_job_reject_dialog_message, job.title))
            .setView(content)
            .setNegativeButton(R.string.admin_action_cancel, null)
            // Gán null rồi tự bắt sự kiện ở onShow để không tự đóng khi thiếu lý do.
            .setPositiveButton(R.string.admin_job_reject, null)
            .create()

        dialog.setOnShowListener {
            dialog.getButton(DialogInterface.BUTTON_POSITIVE).setOnClickListener {
                val reason = reasonInput.text?.toString().orEmpty().trim()
                if (reason.isEmpty()) {
                    reasonLayout.error = getString(R.string.admin_job_reject_reason_required)
                    return@setOnClickListener
                }
                viewModel.reject(job.id, reason)
                dialog.dismiss()
                toast(R.string.admin_job_rejected_toast)
            }
        }
        dialog.show()
    }
}
