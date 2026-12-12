package com.example.worklink.ui.admin

import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.worklink.R
import com.example.worklink.appContainer
import com.example.worklink.core.base.BaseFragment
import com.example.worklink.core.ext.simpleViewModelFactory
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.util.Locale

/** Tab Tổng quan của Quản trị: bốn số liệu đếm từ Room, tự cập nhật khi dữ liệu đổi. */
class AdminDashboardFragment : BaseFragment(R.layout.fragment_admin_dashboard) {

    private val numberFormat = NumberFormat.getInstance(Locale("vi", "VN"))

    private val viewModel by lazy {
        val repo = requireContext().appContainer.adminRepository
        ViewModelProvider(this, simpleViewModelFactory { AdminDashboardViewModel(repo) })[AdminDashboardViewModel::class.java]
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.stats.collect { s ->
                    setStat(view, R.id.tv_admin_stat_total_users, s.totalUsers)
                    setStat(view, R.id.tv_admin_stat_total_jobs, s.totalJobs)
                    setStat(view, R.id.tv_admin_stat_recruiters, s.recruiters)
                    setStat(view, R.id.tv_admin_stat_active_jobs, s.activeJobs)
                }
            }
        }
    }

    private fun setStat(root: View, viewId: Int, value: Int) {
        root.findViewById<TextView>(viewId).text = numberFormat.format(value)
    }
}
