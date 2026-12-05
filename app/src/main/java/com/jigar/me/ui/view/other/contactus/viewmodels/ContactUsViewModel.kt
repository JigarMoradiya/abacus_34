package com.jigar.me.ui.view.other.contactus.viewmodels

import android.util.Patterns
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.google.gson.Gson
import com.jigar.me.R
import com.jigar.me.data.model.data.ContactUsRequest
import com.jigar.me.data.model.data.LoginData
import com.jigar.me.data.pref.AppPreferencesHelper
import com.jigar.me.data.repositories.UserApiRepository
import com.jigar.me.ui.jetpack.core.StatefulViewModel
import com.jigar.me.ui.jetpack.core.domain.ConsumableCommand
import com.jigar.me.utils.AppConstants
import com.jigar.me.utils.ApiErrors
import com.jigar.me.utils.Resource
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class ContactUsViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val prefs: AppPreferencesHelper,
    private val apiRepository: UserApiRepository,
) : StatefulViewModel<ContactUsUiState>() {

    override val TAG = "ContactUsViewModel"

    private val type: String? = savedStateHandle[AppConstants.extras_Comman.type]
    private val deleteRequest = type == DELETE_ACCOUNT

    companion object {
        /** the contact-us type of an account delete request (the same text iOS sends) */
        const val DELETE_ACCOUNT = "Delete Account"
    }

    override fun getInitialState() = ContactUsUiState(deleteRequest = deleteRequest)

    init {
        prefillFromLoginData()
    }

    private fun prefillFromLoginData() {
        val loginJson = prefs.getLoginData()
        if (loginJson.isNullOrEmpty()) return
        val loginData = runCatching { Gson().fromJson(loginJson, LoginData::class.java) }.getOrNull()
            ?: return
        val email = loginData.email.orEmpty()
        val name = if (deleteRequest) loginData.name.orEmpty().trim() else ""
        updateState_ {
            copy(
                email = email,
                countryNameCode = loginData.country.orEmpty(),
                name = name,
                // a delete request is about this account: its name and email cannot be changed (an Apple relay address can)
                nameLocked = deleteRequest && name.isNotEmpty(),
                emailLocked = deleteRequest && email.isNotBlank() && !email.contains(".appleid.com"),
            )
        }
    }

    fun onNameChange(value: String) = updateState_ { copy(name = value, nameError = null) }
    fun onMobileChange(value: String) = updateState_ { copy(mobile = value, mobileError = null) }
    fun onEmailChange(value: String) = updateState_ { copy(email = value, emailError = null) }
    fun onDescriptionChange(value: String) = updateState_ { copy(description = value, descriptionError = null) }

    fun onCountrySelected(nameCode: String, name: String) {
        updateState_ { copy(countryNameCode = nameCode, countryName = name) }
    }

    fun onSubmit() {
        val current = state()
        if (current.isLoading) return    // already sending: a second tap must not send the request again
        val name = current.name.trim()
        val mobile = current.mobile.trim()
        val email = current.email.trim()
        val description = current.description.trim()

        val check = ContactUsValidation.check(
            deleteRequest, name, mobile, email, description,
            isEmail = { Patterns.EMAIL_ADDRESS.matcher(it).matches() },
            isPhone = { Patterns.PHONE.matcher(it).matches() },
        )
        if (!check.ok) {
            updateState_ {
                copy(
                    nameError = check.nameError,
                    mobileError = check.mobileError,
                    emailError = check.emailError,
                    descriptionError = check.descriptionError,
                )
            }
            return
        }

        viewModelScope.launch {
            updateState_ { copy(isLoading = true) }
            val request = ContactUsRequest(
                type = type,
                name = name,
                email = email,
                phone = if (deleteRequest) null else mobile,                 // iOS sends name, email and the reason only
                desription = description,
                country = if (deleteRequest) null else current.countryName.ifEmpty { current.countryNameCode },
                city = null,
            )
            when (val response = apiRepository.contactUs(request)) {
                is Resource.Success -> {
                    if (response.value.status == AppConstants.APIStatus.SUCCESS) {
                        updateState_ { copy(isLoading = false, showSuccessDialog = true, requestSent = deleteRequest) }
                    } else {
                        updateState_ {
                            copy(isLoading = false, errorMessage = ApiErrors.text(response.value))
                        }
                    }
                }
                is Resource.Failure -> {
                    updateState_ { copy(isLoading = false, errorMessage = response.errorBody) }
                }
                else -> Unit
            }
        }
    }

    fun onSuccessDialogDismissed() {
        updateState_ { copy(showSuccessDialog = false, finishActivity = ConsumableCommand(Unit)) }
    }

    fun consumeError() = updateState_ { copy(errorMessage = null) }

    fun onBack() = updateState_ { copy(finishActivity = ConsumableCommand(Unit)) }

    override fun onFailure(throwable: Throwable) {
        updateState_ { copy(isLoading = false, errorMessage = ApiErrors.text(throwable)) }
    }
}
