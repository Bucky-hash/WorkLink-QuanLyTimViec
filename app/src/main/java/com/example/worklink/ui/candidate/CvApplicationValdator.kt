package com.example.worklink.ui.candidate

import android.util.Patterns
import androidx.annotation.StringRes
import com.example.worklink.R
import com.example.worklink.data.db.entity.CvEntity

/**
 * Chiến - Kiểm tra hồ sơ ứng tuyển.
 * Kiểm tra vị trí ứng tuyển và thông tin liên hệ trước khi gửi CV.
 */
object CvApplicationValidator {

    @StringRes
    fun validate(cv: CvEntity): Int? {

        // Kiểm tra tên CV
        if (cv.title.isBlank()) {
            return R.string.cv_error_required
        }

        // Kiểm tra họ tên
        if (cv.fullName.isBlank()) {
            return R.string.cv_error_required
        }

        // Kiểm tra vị trí ứng tuyển
        if (cv.targetPosition.isBlank()) {
            return R.string.cv_error_required
        }

        // Kiểm tra email
        if (cv.email.isBlank()) {
            return R.string.cv_error_required
        }

        if (!Patterns.EMAIL_ADDRESS.matcher(cv.email.trim()).matches()) {
            return R.string.auth_error_email_invalid
        }

        // Kiểm tra số điện thoại
        if (cv.phone.isBlank()) {
            return R.string.cv_error_required
        }

        val phoneDigits = cv.phone.filter { it.isDigit() }

        if (phoneDigits.length !in 9..15) {
            return R.string.cv_error_phone_invalid
        }

        return null
    }
}