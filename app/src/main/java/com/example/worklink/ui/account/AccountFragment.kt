package com.example.worklink.ui.account

import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewModelScope
import com.example.worklink.R
import com.example.worklink.appContainer
import com.example.worklink.core.base.BaseFragment
import com.example.worklink.core.ext.simpleViewModelFactory
import com.example.worklink.data.db.entity.CvWithDetails
import com.example.worklink.data.db.entity.UserEntity
import com.example.worklink.data.model.CompanyProfile
import com.example.worklink.data.model.UserRole
import com.example.worklink.data.repository.AuthRepository
import com.example.worklink.data.repository.AuthResult
import com.example.worklink.data.repository.CompanyRepository
import com.example.worklink.data.repository.CvRepository
import com.example.worklink.ui.admin.labelRes
import com.example.worklink.ui.candidate.auth.AuthFormValidator
import com.example.worklink.ui.candidate.auth.LoginActivity
import com.example.worklink.ui.candidate.auth.openMain
import com.example.worklink.ui.candidate.cv.CreateCvActivity
import com.example.worklink.ui.employer.company.CompanyProfileActivity
import com.google.android.material.button.MaterialButton
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.imageview.ShapeableImageView
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import java.io.File
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class AccountState(
    val user: UserEntity? = null,
    val cv: CvWithDetails? = null,
    val company: CompanyProfile? = null
)

class AccountViewModel(
    private val authRepository: AuthRepository,
    private val cvRepository: CvRepository,
    companyRepository: CompanyRepository
) : ViewModel() {

    // Hồ sơ công ty chỉ có với Nhà tuyển dụng; CV chỉ có với Ứng viên (vai trò khác nhận null).
    val state: StateFlow<AccountState> = combine(
        flow { emit(authRepository.currentUser()) },
        cvRepository.observeMyLatest(),
        companyRepository.observeMine()
    ) { user, cv, company ->
        AccountState(
            user = user,
            cv = cv.takeIf { user?.role == UserRole.CANDIDATE },
            company = company.takeIf { user?.role == UserRole.EMPLOYER }
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AccountState())

    fun deleteCv(cvId: Long) {
        viewModelScope.launch { cvRepository.deleteMyCv(cvId) }
    }

    fun changePassword(current: String, new: String, onDone: (AuthResult) -> Unit) {
        viewModelScope.launch { onDone(authRepository.changePassword(current, new)) }
    }
}

/**
 * Tài khoản dùng chung cho cả ba vai trò (Figma "Ứng viên - Hồ sơ cá nhân"):
 * thông tin người dùng, CV của tôi (Ứng viên), Chỉnh sửa hồ sơ, Đổi mật khẩu, Đăng xuất.
 */
class AccountFragment : BaseFragment(R.layout.fragment_account) {

    private val viewModel by lazy {
        val c = requireContext().appContainer
        ViewModelProvider(
            this,
            simpleViewModelFactory { AccountViewModel(c.authRepository, c.cvRepository, c.companyRepository) }
        )[AccountViewModel::class.java]
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        view.findViewById<View>(R.id.btn_account_back).apply {
            isVisible = arguments?.getBoolean(ARG_SHOW_BACK) == true
            setOnClickListener { requireActivity().finish() }
        }
        view.findViewById<View>(R.id.btn_account_logout).setOnClickListener { confirmLogout() }
        view.findViewById<View>(R.id.btn_account_change_password).setOnClickListener { showChangePassword() }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.state.collect { render(view, it) }
            }
        }
    }

    private fun render(root: View, state: AccountState) {
        val user = state.user ?: return
        val cv = state.cv?.cv
        val company = state.company
        val displayName = cv?.fullName?.takeIf { it.isNotBlank() } ?: company?.name?.takeIf { it.isNotBlank() } ?: user.name

        root.findViewById<TextView>(R.id.tv_account_avatar).text = displayName.firstOrNull()?.uppercase() ?: "?"
        root.findViewById<TextView>(R.id.tv_account_name).text = displayName
        root.findViewById<TextView>(R.id.tv_account_email).text = user.email
        root.findViewById<TextView>(R.id.tv_account_role).setText(user.role.labelRes())
        bindAvatar(root, cv?.avatarPath)

        // Ba dòng chi tiết theo vai trò.
        val notUpdated = getString(R.string.common_not_updated)
        val rows: List<Pair<Int, String>> = when (user.role) {
            UserRole.CANDIDATE -> listOf(
                R.string.account_detail_phone to (cv?.phone ?: ""),
                R.string.account_detail_address to (cv?.address ?: ""),
                R.string.account_detail_position to (cv?.targetPosition ?: "")
            )
            UserRole.EMPLOYER -> listOf(
                R.string.account_detail_company to (company?.name ?: user.name),
                R.string.account_detail_phone to (company?.phone ?: ""),
                R.string.account_detail_address to (company?.address ?: "")
            )
            UserRole.ADMIN -> emptyList()
        }
        val details = root.findViewById<LinearLayout>(R.id.ll_account_details)
        details.removeAllViews()
        rows.forEach { (label, value) ->
            val row = LayoutInflater.from(requireContext()).inflate(R.layout.item_detail_row, details, false)
            row.findViewById<TextView>(R.id.tv_detail_label).setText(label)
            row.findViewById<TextView>(R.id.tv_detail_value).text = value.ifBlank { notUpdated }
            details.addView(row)
        }
        details.isVisible = rows.isNotEmpty()

        bindCvSection(root, user, state.cv)

        root.findViewById<View>(R.id.btn_account_edit_profile).apply {
            isVisible = user.role != UserRole.ADMIN
            setOnClickListener {
                when (user.role) {
                    UserRole.CANDIDATE -> startActivity(CreateCvActivity.newIntent(requireContext()))
                    UserRole.EMPLOYER -> startActivity(CompanyProfileActivity.newIntent(requireContext()))
                    UserRole.ADMIN -> Unit
                }
            }
        }
    }

    private fun bindAvatar(root: View, path: String?) {
        val image = root.findViewById<ShapeableImageView>(R.id.iv_account_avatar)
        val file = path?.takeIf { it.startsWith("/") }?.let(::File)?.takeIf { it.exists() }
        image.isVisible = file != null
        if (file != null) image.setImageURI(Uri.fromFile(file))
    }

    private fun bindCvSection(root: View, user: UserEntity, cv: CvWithDetails?) {
        val section = root.findViewById<View>(R.id.ll_account_cv_section)
        section.isVisible = user.role == UserRole.CANDIDATE
        if (user.role != UserRole.CANDIDATE) return

        root.findViewById<View>(R.id.ll_account_cv_item).isVisible = cv != null
        root.findViewById<View>(R.id.tv_account_cv_empty).isVisible = cv == null
        val button = root.findViewById<MaterialButton>(R.id.btn_account_cv)
        button.setText(if (cv == null) R.string.account_cv_create else R.string.account_cv_edit)
        button.setOnClickListener { startActivity(CreateCvActivity.newIntent(requireContext())) }
        if (cv == null) return

        val title = cv.cv.title.ifBlank { cv.cv.fullName }
        root.findViewById<TextView>(R.id.tv_account_cv_title).text = title
        root.findViewById<TextView>(R.id.tv_account_cv_meta).text = getString(
            R.string.account_cv_meta,
            cv.cv.targetPosition.ifBlank { getString(R.string.common_not_updated) },
            getString(if (cv.cv.allowEmployerView) R.string.account_cv_public else R.string.account_cv_draft)
        )
        root.findViewById<View>(R.id.tv_account_cv_delete).setOnClickListener {
            MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.account_cv_delete_title)
                .setMessage(getString(R.string.account_cv_delete_message, title))
                .setNegativeButton(R.string.common_cancel, null)
                .setPositiveButton(R.string.common_delete) { _, _ ->
                    viewModel.deleteCv(cv.cv.id)
                    toast(R.string.account_cv_deleted)
                }
                .show()
        }
    }

    private fun showChangePassword() {
        val content = layoutInflater.inflate(R.layout.dialog_change_password, null)
        val currentLayout = content.findViewById<TextInputLayout>(R.id.til_password_current)
        val newLayout = content.findViewById<TextInputLayout>(R.id.til_password_new)
        val confirmLayout = content.findViewById<TextInputLayout>(R.id.til_password_confirm)
        val current = content.findViewById<TextInputEditText>(R.id.et_password_current)
        val newPassword = content.findViewById<TextInputEditText>(R.id.et_password_new)
        val confirm = content.findViewById<TextInputEditText>(R.id.et_password_confirm)
        listOf(current to currentLayout, newPassword to newLayout, confirm to confirmLayout).forEach { (edit, layout) ->
            edit.doAfterTextChanged { layout.error = null }
        }

        val dialog = MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.account_change_password)
            .setView(content)
            .setNegativeButton(R.string.common_cancel, null)
            .setPositiveButton(R.string.common_save, null)
            .create()
        dialog.setOnShowListener {
            dialog.getButton(android.content.DialogInterface.BUTTON_POSITIVE).setOnClickListener {
                val currentText = current.text?.toString().orEmpty()
                val newText = newPassword.text?.toString().orEmpty()
                val confirmText = confirm.text?.toString().orEmpty()
                val newError = AuthFormValidator.passwordError(newText)
                currentLayout.error = if (currentText.isEmpty()) getString(R.string.auth_error_password_empty) else null
                newLayout.error = newError?.let { getString(it) }
                confirmLayout.error = if (confirmText != newText) getString(R.string.account_password_mismatch) else null
                if (currentText.isEmpty() || newError != null || confirmText != newText) return@setOnClickListener

                viewModel.changePassword(currentText, newText) { result ->
                    when (result) {
                        is AuthResult.Success -> {
                            dialog.dismiss()
                            if (isAdded) toast(R.string.account_password_changed)
                        }
                        is AuthResult.Failure -> currentLayout.error = getString(result.messageRes)
                    }
                }
            }
        }
        dialog.show()
    }

    private fun confirmLogout() {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.account_logout_title)
            .setMessage(R.string.account_logout_message)
            .setNegativeButton(R.string.account_cancel, null)
            .setPositiveButton(R.string.account_logout) { _, _ ->
                requireContext().appContainer.authRepository.logout()
                requireActivity().openMain(LoginActivity::class.java)
            }
            .show()
    }

    companion object {
        private const val ARG_SHOW_BACK = "show_back"

        fun newInstance(showBack: Boolean = false) = AccountFragment().apply {
            arguments = Bundle().apply { putBoolean(ARG_SHOW_BACK, showBack) }
        }
    }
}
