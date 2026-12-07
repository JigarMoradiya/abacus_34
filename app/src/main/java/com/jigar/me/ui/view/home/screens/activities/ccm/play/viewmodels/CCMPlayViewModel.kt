package com.jigar.me.ui.view.home.screens.activities.ccm.play.viewmodels

import android.content.Context
import android.os.SystemClock
import androidx.lifecycle.viewModelScope
import com.jigar.me.R
import com.jigar.me.data.local.data.DataProvider
import com.jigar.me.data.model.data.*
import com.jigar.me.data.pref.AppPreferencesHelper
import com.jigar.me.ui.jetpack.api.SubmitAllExamUseCase
import com.jigar.me.ui.jetpack.core.StatefulViewModelAbacus
import com.jigar.me.ui.jetpack.utils.AudioPlayerManager
import com.jigar.me.ui.jetpack.utils.TextToSpeechManager
import com.jigar.me.utils.*
import com.jigar.me.utils.extensions.convertNumberToWords
import com.jigar.me.utils.inAppLanguage
import com.jigar.me.utils.progress.ChallengeTime
import com.jigar.me.utils.extensions.isNetworkAvailable
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import java.util.ArrayList
import javax.inject.Inject

@HiltViewModel
class CCMPlayViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val prefs: AppPreferencesHelper,
    private val ttsManager: TextToSpeechManager,
    private val submitAllExamUseCase: SubmitAllExamUseCase,
) : StatefulViewModelAbacus<CCMPlayUiState>(prefs = prefs,numberOfColumns = 7) {

    override val TAG = "CCMPlayViewModel"
    private var questionJob: Job? = null
    // true once this challenge's answer is sent: a second tap on Submit must not send it again (results were saved 2-4 times)
    private var answerSent = false
    // the challenge's time (sent with the result): starts with the first number, stops at the first Submit tap
    private var startedAtMs = 0L
    private var secondsTaken: Int? = null

    override fun getInitialState() = CCMPlayUiState(
        isAbacusOnLeftHand = isAbacusOnLeftHand,
        totalQuestion = prefs.getCustomParamInt(AppConstants.CCM.totalQuestion, 10),
        questionGap = prefs.getCustomParamInt(AppConstants.CCM.questionGap, 3),
        questionMinLength = prefs.getCustomParamInt(AppConstants.CCM.questionMinLength, 1),
        questionMaxLength = prefs.getCustomParamInt(AppConstants.CCM.questionMaxLength, 3),
        isQuestionSpeak = prefs.getCustomParamBoolean(AppConstants.CCM.isQuestionSpeak, false),
        isQuestionShowNumber = prefs.getCustomParamBoolean(AppConstants.CCM.isQuestionShowNumber, true),
        isQuestionShowWord = prefs.getCustomParamBoolean(AppConstants.CCM.isQuestionShowWord, false),)

    init {
        generateChallenge()
    }

    fun generateChallenge() {
        val challengeData = DataProvider.generateChallengeModeQuestion(state().totalQuestion,state().questionMinLength,state().questionMaxLength)
        val challengeQuestionList = challengeData.questions
        updateState_ {
            copy(customChallengeData = challengeData, questionList = challengeQuestionList, currentIndex = 0, isQuestionPhase = true)
        }
        // Clears the previous challenge's typed answer AND resets the visual
        // abacus beads (same logic the "Reset" button uses) -- otherwise a new
        // challenge starts with the last challenge's answer still showing.
        answerSent = false
        startedAtMs = SystemClock.elapsedRealtime()
        secondsTaken = null
        clearKeyboard()
        setChallengeNumber()
    }

    fun setChallengeNumber() {
        val state = state()
        val index = state.currentIndex
        val list = state.questionList

        if (index < list.size) {
            val item = list[index]
            val number = item.question
            val sign = item.sign

            // 🔹 Number text
            val numberPrefix = when (sign) {
                "-" -> "-"
                "+" -> "+"
                else -> ""
            }

            val numberText =
                if (state.isQuestionShowNumber)
                    numberPrefix + number
                else
                    ""

            // 🔹 Word text: shown in the app language, spoken in the language of the voice (the same unless the user chose another voice)
            val signRes = when (sign) {
                "-" -> R.string.minus
                "+" -> R.string.plus
                else -> null
            }
            val appContext = context.inAppLanguage()
            val shownWords = (signRes?.let { appContext.getString(it) + " " } ?: "") + appContext.convertNumberToWords(number)
            val spokenText = (signRes?.let { ttsManager.phrase(it) + " " } ?: "") + ttsManager.words(number)
            // what is said: always the number in words, whatever is shown on the screen (Speak can be on alone)
            val wordText = if (state.isQuestionShowWord) shownWords else ""
            updateState_ {
                copy(
                    currentNumberText = numberText,
                    currentWordText = wordText,
                    isQuestionPhase = true
                )
            }

            // 🔊 Speak or auto-move
            if (state.isQuestionSpeak) {
                speakText(spokenText, AppConstants.AbacusScreen.screenTypeCCM)
            } else {
                scheduleNext()
            }

        } else {
            onQuestionsCompleted()
        }
    }

    private fun scheduleNext() {
        questionJob?.cancel()

        questionJob = viewModelScope.launch {
            delay(state().questionGap * 1000L)
            updateState_ { copy(currentIndex = currentIndex + 1) }
            setChallengeNumber()
        }
    }

    private fun onQuestionsCompleted() {
        speakText(ttsManager.phrase(R.string.set_your_answer), "complete")
        updateState_ {
            copy(isQuestionPhase = false, currentNumberText = "", currentWordText = "")
        }
    }

    private fun speakText(text : String,utteranceId : String) {
        ttsManager.speak(text = text, utteranceId = utteranceId) { utteranceId ->
            if (utteranceId == AppConstants.AbacusScreen.screenTypeCCM) {
                scheduleNext()
            }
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

    fun submitAnswer(isFirstAttempt : Boolean = true) {
        if (answerSent) return
        // a "try again" after no internet keeps the first tap's time
        if (secondsTaken == null) secondsTaken = ChallengeTime.seconds(startedAtMs, SystemClock.elapsedRealtime())
        if (context.isNetworkAvailable){
            generateRequest()
        }else{
            updateState_ {
                copy(isShowNoInternet = true, noInternetMessage = if (isFirstAttempt) context.getString(R.string.no_internet) else context.getString(R.string.still_no_internet))
            }
        }
    }

    fun generateRequest() = with(state()){
        answerSent = true
        val userAnswer = abacusCalc.totalValuePair.first
        val isAnswerTrue = userAnswer == (customChallengeData?.answer?:"").toString()
        updateState_ {
            copy(isAnswerTrue = isAnswerTrue)
        }
        val submitExamRequest = SubmitAllExamDataRequest()
        submitExamRequest.apply {
            type = AppConstants.EXAM.type_CCM
            total_set_of_question = 1
            total_numbers_in_set = questionList.size
            gap_between_two_question = questionGap
            question_min_length = questionMinLength
            question_max_length = questionMaxLength
            is_question_speak = isQuestionSpeak
            is_question_show_in_number = isQuestionShowNumber
            is_question_show_in_word = isQuestionShowWord
            no_of_right_answers = if (isAnswerTrue){1}else{0}
            total_time_taken = secondsTaken

            val questionsList : ArrayList<QuestionDataRequest> = arrayListOf()
            questionsList.add(QuestionDataRequest(customChallengeData?.fullQuestion,userAnswer,isAnswerTrue))
            questions = questionsList
            submitExamApi(submitExamRequest)
        }
    }

    fun submitExamApi(submitExamRequest : SubmitAllExamDataRequest) = viewModelScope.launch {
        submitAllExamUseCase(
            params = submitExamRequest,
            onStart = {
                updateState_ {
                    copy(isLoading = true, isShowNoInternet = false)
                }
            },
            onEachEmit = {},
            onCompletion = {
                updateState_ {
                    copy(isLoading = false, isShowCompletePopup = true)
                }
            },
            onError = {
                // not saved: the retry popup ("try again" sends it again; closing loses it, as its note says)
                answerSent = false   // let "try again" send it
                updateState_ {
                    copy(isLoading = false, isShowNoInternet = true, noInternetMessage = context.getString(R.string.result_not_saved))
                }
            }
        ).catch {}.collect()
    }

    fun dismissCompletePopup() {
        updateState_ { copy(isShowCompletePopup = false) }
    }


    override fun onFailure(throwable: Throwable) {
        updateState_ {
            copy(error = localizeCommonFailure(throwable))
        }
    }

}