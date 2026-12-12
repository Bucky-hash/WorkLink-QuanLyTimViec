package com.example.worklink.ui.admin

import android.os.Bundle
import android.view.View
import android.widget.EditText
import android.widget.TextView
import androidx.core.widget.doAfterTextChanged
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.worklink.R
import com.example.worklink.appContainer
import com.example.worklink.core.base.BaseFragment
import com.example.worklink.core.ext.simpleViewModelFactory
import com.example.worklink.data.model.AdminUser
import com.example.worklink.data.model.UserRole
import com.example.worklink.data.model.UserStatus
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.launch

/** Tab Người dùng của Quản trị: tìm theo tên / email, lọc theo vai trò, bấm một dòng để Khóa / Mở khóa. */
class UserManagementFragment : BaseFragment(R.layout.fragment_admin_user_management) {

    private val viewModel by lazy {
        val repo = requireContext().appContainer.adminRepository
        ViewModelProvider(this, simpleViewModelFactory { AdminUsersViewModel(repo) })[AdminUsersViewModel::class.java]
    }

    /** Chip lọc: khóa null = "Tất cả". */
    private val chips = LinkedHashMap<UserRole?, TextView>()

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        chips.clear()
        chips[null] = view.findViewById(R.id.tv_admin_filter_all)
        chips[UserRole.CANDIDATE] = view.findViewById(R.id.tv_admin_filter_candidate)
        chips[UserRole.EMPLOYER] = view.findViewById(R.id.tv_admin_filter_recruiter)
        chips.forEach { (role, chip) -> chip.setOnClickListener { viewModel.setRole(role) } }

        val adapter = AdminUserAdapter(onClick = ::confirmToggleLock)
        view.findViewById<RecyclerView>(R.id.rv_admin_users).apply {
            layoutManager = LinearLayoutManager(requireContext())
            this.adapter = adapter
        }

        view.findViewById<EditText>(R.id.edt_admin_users_search)
            .doAfterTextChanged { viewModel.setQuery(it?.toString().orEmpty()) }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch { viewModel.users.collect { adapter.submitList(it) } }
                launch {
                    viewModel.role.collect { selected ->
                        chips.forEach { (role, chip) -> chip.isSelected = role == selected }
                    }
                }
            }
        }
    }

    private fun confirmToggleLock(user: AdminUser) {
        val locking = user.status == UserStatus.ACTIVE
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(if (locking) R.string.admin_user_lock_title else R.string.admin_user_unlock_title)
            .setMessage(
                getString(
                    if (locking) R.string.admin_user_lock_message else R.string.admin_user_unlock_message,
                    user.name
                )
            )
            .setNegativeButton(R.string.admin_action_cancel, null)
            .setPositiveButton(if (locking) R.string.admin_user_lock else R.string.admin_user_unlock) { _, _ ->
                viewModel.toggleLock(user)
                toast(if (locking) R.string.admin_user_locked_toast else R.string.admin_user_unlocked_toast)
            }
            .show()
    }
}
