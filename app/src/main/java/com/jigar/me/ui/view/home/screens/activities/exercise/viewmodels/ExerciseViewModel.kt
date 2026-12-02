package com.jigar.me.ui.view.home.screens.activities.exercise.viewmodels

import android.content.Context
import androidx.lifecycle.viewModelScope
import com.jigar.me.BuildConfig
import com.jigar.me.R
import com.jigar.me.data.model.data.QuestionDataRequest
import com.jigar.me.data.model.data.SubmitAllExamDataRequest
import com.jigar.me.data.pref.AppPreferencesHelper
import com.jigar.me.ui.jetpack.api.SubmitAllExamUseCase
import com.jigar.me.ui.jetpack.core.StatefulViewModelAbacus
import com.jigar.me.ui.jetpack.core.domain.ConsumableCommand
import com.jigar.me.ui.view.base.abacus_base.AbacusTheme
import com.jigar.me.ui.view.home.screens.activities.exercise.exercise_generator.ExerciseGenerator
import com.jigar.me.ui.view.home.screens.activities.exercise.exercise_generator.GridItemModel
import com.jigar.me.utils.AppConstants
import com.jigar.me.ui.jetpack.utils.AudioPlayerManager
import com.jigar.me.utils.extensions.isNetworkAvailable
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class ExerciseViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    prefs: AppPreferencesHelper,
    private val submitAllExamUseCase: SubmitAllExamUseCase,
) : StatefulViewModelAbacus<ExerciseUiState>(prefs = prefs,numberOfColumns = 7) {

    override val TAG = "ExerciseViewModel"

    override fun getInitialState() = ExerciseUiState(isAbacusOnLeftHand = isAbacusOnLeftHand,currentColorPresetModel = AbacusTheme.colorPreset(selectedTheme))
    private var timerJob: Job? = null
    // true once this exercise is finished: more taps on the last answer (or the timer at the same moment) must not send it again (it was saved 2-4 times)
    private var exerciseFinished = false
    // the result whose upload failed: "try again" sends this same one (also after "login to save", where a new request
    // would not be sent at all)
    private var failedRequest: SubmitAllExamDataRequest? = null

    fun setIsPurchased(isPurchase : Boolean){
        updateState_ { copy(isPurchased = isPurchase) }
    }
    fun generateExerciseWithoutSaving() {
        updateState_ { copy(saveResults = false) }
        generateExercise()
    }

    fun generateExercise() {
        val page = state().currentPage
        val selectedItem = state().selectedItems[page]
        val itemIdx = state().exercises.getOrNull(page)?.gridItems
            ?.indexOfFirst { it.id == selectedItem?.id } ?: 0
        val isFreeItem = page == 0 && itemIdx < 2 && !com.jigar.me.utils.FreemiumWindow.hasEnded

        if (!state().isPurchased && !isFreeItem) {
            updateState_ { copy(navigateToPurchase = ConsumableCommand(Unit)) }
            return
        }
        val item = state().selectedItems[state().currentPage]
        item?.let{
            val exerciseList = when (state().currentPage) {
                1 -> {
                    ExerciseGenerator.generateMultiplicationExercise(item)
                }
                2 -> {
                    ExerciseGenerator.generateDivisionExercise(item)
                }
                else -> {
                    ExerciseGenerator.generateAddSubQuestions(item)
                }
            }
            updateState_ {
                copy(exerciseQuestionList = exerciseList, isExerciseStarted = true, currentQueIndex = 0, elapsedSeconds = item.maxTime,
                    isShowCompletePopup = false, totalCorrect = 0)
            }
            exerciseFinished = false
            failedRequest = null
            // Clears the previous exercise's typed answer AND resets the visual
            // abacus beads -- otherwise a new exercise starts with the last
            // exercise's answer still showing (same fix as the CCM reset bug).
            clearKeyboard()
            timerJob?.cancel()
            startTimer()
        }
    }

    fun closeExercise() {
        abacusCalc.resetAbacusData()
        updateState_ {
            copy(isExerciseStarted = false, isShowCompletePopup = false, isLeavePage = false, saveResults = true)
        }
    }

    private fun startTimer() {
        timerJob = viewModelScope.launch {
            while (isActive && state().elapsedSeconds > 0) {
                delay(1000)
                updateState_ {
                    copy(elapsedSeconds = elapsedSeconds - 1)
                }
            }

            // ⏰ Timer finished
            onTimerFinished()
        }
    }

    private fun onTimerFinished() {
        if (exerciseFinished) return
        exerciseFinished = true
        timerJob?.cancel()
        completeExercise()
    }


    /** Called when pager page changes */
    fun onPageChanged(page: Int) {
        updateState_ {
            // if already selected → do nothing
            if (selectedItems.containsKey(page)) {
                copy(currentPage = page)
            } else {
                // 🔥 select first grid item by default
                val firstItem = exercises.getOrNull(page)?.gridItems?.firstOrNull()
                if (firstItem != null) {
                    copy(
                        currentPage = page,
                        selectedItems = selectedItems + (page to firstItem)
                    )
                } else {
                    copy(currentPage = page)
                }
            }
        }
    }

    /** User taps a grid item */
    fun onGridItemSelected(page: Int, item: GridItemModel) {
        updateState_ {
            copy(
                selectedItems = selectedItems + (page to item)
            )
        }
    }


    fun addKeyboardValue(value: String) {
        updateState_ {
            if (answerDigits.size >= 7) return@updateState_ this
            val newList = answerDigits.toMutableList()
            if (value == "0") {
                if (newList.isNotEmpty()) newList.add(value)
            } else {
                newList.add(value)
            }
            AudioPlayerManager.playSoundBtnClick()
            copy(answerDigits = newList)
        }
        updateAbacusFromKeyboard()
    }

    fun eraseKeyboardValue() {
        updateState_ {
            if (answerDigits.isEmpty()) return@updateState_ this
            AudioPlayerManager.playSoundBtnBack()
            copy(answerDigits = answerDigits.dropLast(1))
        }
        updateAbacusFromKeyboard()
    }

    fun clearKeyboard() {
        updateState_ {
            AudioPlayerManager.playAbacusReset()
            copy(answerDigits = emptyList())
        }
        updateAbacusFromKeyboard()
    }

    private fun updateAbacusFromKeyboard() {
        if (!state().answerDigits.isEmpty()){
            val text = state().answerDigits.joinToString("")
            abacusCalc.setAbacusValueFromString(text, false)
        }else{
            abacusCalc.resetAbacusData()
        }
    }

    fun handleMatch() {
        val leftString = abacusCalc.totalValuePair.first
        val answerDigits = leftString
            .filter { it.isDigit() }
            .map { it.toString() }
        updateState_ {
            copy(answerDigits = answerDigits,answerText = leftString)
        }
    }

    fun nextQuestion() {
        if (exerciseFinished) return
        val questionList = state().exerciseQuestionList.toMutableList()
        val isCorrectAnswer = state().answerText.toInt() == questionList[state().currentQueIndex].answer
        val updatedQuestionList = questionList.apply {
            val current = this[state().currentQueIndex]
            this[state().currentQueIndex] = current.copy(userAnswer = state().answerText.toInt(),isCorrect = isCorrectAnswer)
        }

        if (state().currentQueIndex >= state().exerciseQuestionList.lastIndex) {
            updateState_ {
                copy(exerciseQuestionList = updatedQuestionList,totalCorrect = if (isCorrectAnswer) totalCorrect + 1 else totalCorrect)
            }
            exerciseFinished = true
            timerJob?.cancel()
            completeExercise()
        }else{
            abacusCalc.resetAbacusData()
            updateState_ {
                copy(currentQueIndex = currentQueIndex + 1, exerciseQuestionList = updatedQuestionList,totalCorrect = if (isCorrectAnswer) totalCorrect + 1 else totalCorrect)
            }
        }
    }
    fun completeExercise(isFirstAttempt : Boolean = true) {
        if (context.isNetworkAvailable){
            val failed = failedRequest
            if (failed != null) { failedRequest = null; submitExamApi(failed) } else generateRequest()
        }else{
            updateState_ {
                copy(isShowNoInternet = true, noInternetMessage = if (isFirstAttempt) context.getString(R.string.no_internet) else context.getString(R.string.still_no_internet))
            }
        }
    }

    private fun generateRequest() {
        val submitExamRequest = SubmitAllExamDataRequest()
        with(submitExamRequest){
            val currentPage = state().currentPage
            val selectedPage = state().exercises[currentPage]
            val selectedItem = state().selectedItems[currentPage]
            val questionList = state().exerciseQuestionList

            type = AppConstants.EXAM.type_Exercise
            category = selectedPage.title
            label = (selectedItem?.selectedItemDescriptionApi(currentPage) ?: "")
            val maxTime = (selectedItem?.maxTime?:0)
            allowed_max_time = maxTime
            total_time_taken = maxTime - state().elapsedSeconds
            no_of_questions = questionList.size
            no_of_right_answers = state().totalCorrect
            val questionsList : ArrayList<QuestionDataRequest> = arrayListOf()
            questionList.map {
                questionsList.add(QuestionDataRequest(it.que,if (it.userAnswer == null){null}else{it.userAnswer.toString()},it.isCorrect))
            }
            questions = questionsList
        }
        if (BuildConfig.DEBUG || !state().saveResults) {
            updateState_ {
                copy(submitExerciseRequest = submitExamRequest, isShowCompletePopup = true)
            }
        } else {
            submitExamApi(submitExamRequest)
        }
    }

    fun submitExamApi(submitExamRequest : SubmitAllExamDataRequest) = viewModelScope.launch {
        submitAllExamUseCase(
            params = submitExamRequest,
            onStart = {
                updateState_ {
                    copy(isLoading = true,isShowNoInternet = false,submitExerciseRequest = submitExamRequest)
                }
            },
            onEachEmit = {},
            onCompletion = {
                updateState_ {
                    copy(isLoading = false, isShowCompletePopup = true, resultSaved = true)
                }
            },
            onError = {
                failedRequest = submitExamRequest
                // not saved: the retry popup ("try again" sends it again; closing loses it, as its note says)
                updateState_ {
                    copy(isLoading = false, isShowNoInternet = true, noInternetMessage = context.getString(R.string.result_not_saved))
                }
            }
        ).catch {}.collect()
    }
    fun onLeaveExercise() {
        // finished (sending, result or retry popup on screen): Back must not cancel the upload or restart the timer
        if (exerciseFinished) return
        if (!state().isShowCompletePopup){
            timerJob?.cancel()
            updateState_ { copy(isLeavePage = true) }
        }
    }
    fun resumeExercise() {
        updateState_ { copy(isLeavePage = false) }
        startTimer()
    }

    override fun onFailure(throwable: Throwable) {
        updateState_ {
            copy(error = localizeCommonFailure(throwable))
        }
    }
}