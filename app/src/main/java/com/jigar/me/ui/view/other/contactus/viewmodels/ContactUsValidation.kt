package com.jigar.me.ui.view.other.contactus.viewmodels

import androidx.annotation.StringRes
import com.jigar.me.R

/**
 * The Contact Us form's rules. A "Delete Account" request asks only what iOS asks (name, email, a reason): no phone, no 50-letter
 * minimum. The email / phone checks are passed in so the rules can be tested without Android (`Patterns` is Android-only).
 */
object ContactUsValidation {
    data class Result(
        @StringRes val nameError: Int? = null,
        @StringRes val mobileError: Int? = null,
        @StringRes val emailError: Int? = null,
        @StringRes val descriptionError: Int? = null,
    ) {
        val ok get() = nameError == null && mobileError == null && emailError == null && descriptionError == null
    }

    fun check(
        deleteRequest: Boolean, name: String, mobile: String, email: String, description: String,
        isEmail: (String) -> Boolean, isPhone: (String) -> Boolean,
    ): Result {
        val n = name.trim(); val m = mobile.trim(); val e = email.trim(); val d = description.trim()
        return Result(
            nameError = if (n.isEmpty()) (if (deleteRequest) R.string.delete_account_name_required else R.string.please_enter_kid_name) else null,
            mobileError = when {
                deleteRequest -> null
                m.isEmpty() -> R.string.please_enter_mobile_number
                !isPhone(m) -> R.string.please_enter_valid_mobile_number
                else -> null
            },
            emailError = when {
                e.isEmpty() -> R.string.please_enter_email_id
                !isEmail(e) -> R.string.please_enter_valid_email_id
                else -> null
            },
            descriptionError = when {
                d.isEmpty() -> R.string.please_enter_descritpion
                !deleteRequest && d.length < 50 -> R.string.please_enter_descritpion_minimum_50
                else -> null
            },
        )
    }
}
