package com.jigar.me.data.model.data

import com.google.gson.annotations.SerializedName

data class FetchAbacusDataRequest(
    var get_levels: Boolean = false,
    var get_categories: Boolean = false,
    var get_pages: Boolean = false,
    var get_sets: Boolean = false,
    var get_abacus: Boolean = false,
    var last_sync_time: String? = null,
    var get_set_progress_report: Boolean = false,
    var get_all_data: Boolean = false,
    var public_key: String? = null,
)
data class SignupV2Request(
    var name: String? = null,
    var email: String? = null,
    var password: String? = null,
    var phone: String? = null,
    var country_code: String? = null,
)
data class VerifyEmailRequest(
    var email: String? = null,
    var type: String? = null,
    var otp: String? = null
)
data class LoginRequest(
    var email: String? = null,
    var password: String? = null
)
data class SocialLoginRequest(
    var email: String? = null,
    var token: String? = null,
    var apple_user_id: String? = null,
)

data class PurchasedPlanCheckRequest(
    var purchased_plan: ArrayList<GooglePurchasedPlanRequest>? = null
)

data class ContactUsRequest(
    var type: String? = null,
    var name: String? = null,
    var email: String? = null,
    var phone: String? = null,
    var desription: String? = null,
    var country: String? = null,
    var city: String? = null,
)

data class SubmitAllExamDataRequest(
    // Exam submit
    var type: String? = null,
    var level: String? = null,
    var sub_type: String? = null,
    var total_time_taken: Int? = null,
    var no_of_questions: Int? = null,
    var no_of_right_answers: Int? = null,
    var theme: String? = null,
    var questions: ArrayList<QuestionDataRequest>? = null,

    // Exercise
    var category: String? = null,
    var label: String? = null,
    var allowed_max_time: Int? = null,

    // Practise
    var answer_type: String? = null,
    var is_left_end: Boolean? = null,
    var is_display_abacus_number: Boolean? = null,
    var is_abacus_hint_sount_enable: Boolean? = null,

    // CCM
    var total_set_of_question: Int? = null,
    var total_numbers_in_set: Int? = null,
    var gap_between_two_question: Int? = null,
    var question_min_length: Int? = null,
    var question_max_length: Int? = null,
    var is_question_speak: Boolean? = null,
    var is_question_show_in_number: Boolean? = null,
    var is_question_show_in_word: Boolean? = null,

    // set
    var set_id: String? = null,
    var abacus_id: String? = null,
    var is_set_completed : Boolean? = null,
    var retry_count : Int? = null,
)

data class QuestionDataRequest(
    var que: String? = null,
    var user_answer: String? = null,
    var is_correct: Boolean? = null,
    var que_type: String? = null,
    var image: String? = null,
    var index: Int? = null
)

data class GooglePurchasedPlanRequest(
    var google_plan_id: String,
    var google_order_id: String,
    var is_lifetime_plan: Boolean = false,
    var is_all_feature: Boolean = false,
    var start_date: Long = 0L,
    var end_date: Long = 0L,
    var purchase_price: Double = 0.0,
    var purchase_currency: String? = null,
    var no_of_renewals: Int = 0
)

data class FcmTokenRequest(
    @SerializedName("fcm_token") var fcm_token: String = "",
    @SerializedName("platform") var platform: String = "android",
    // for the admin's push filters; null fields are left out of the body (logout sends only the empty token)
    @SerializedName("country") var country: String? = null,
    @SerializedName("language") var language: String? = null,
    @SerializedName("is_premium") var is_premium: Boolean? = null,
    // the app's version name ("16.0.8"), for the admin student list
    @SerializedName("app_version") var app_version: String? = null,
)

// Where this install came from (POST install as a guest, PUT student/install after a login): a random id made on the first open,
// the Play Store link's tag (raw), the parent's answer to "How did you find us?" and the RevenueCat id, so the admin's Ads table
// can count installs and purchases per ad. Null fields are left out of the body.
data class InstallRequest(
    @SerializedName("install_id") var install_id: String,
    @SerializedName("platform") var platform: String = "android",
    @SerializedName("referrer") var referrer: String? = null,
    @SerializedName("found_via") var found_via: String? = null,
    @SerializedName("rc_user_id") var rc_user_id: String? = null,
    @SerializedName("app_version") var app_version: String? = null,
    @SerializedName("country") var country: String? = null,
    @SerializedName("language") var language: String? = null,
    // when the app was first installed on this phone (UTC, "2026-12-15T04:30:00Z"): an update is not a new install
    @SerializedName("installed_at") var installed_at: String? = null,
    // this phone's push token and paid status (2026-12-22): guests can get notifications too (older servers ignore them)
    @SerializedName("fcm_token") var fcm_token: String? = null,
    @SerializedName("is_premium") var is_premium: Boolean? = null,
)

// PUT student/progress: the parts of the progress summary that changed since the last send (null parts are left out
// of the body). Shown on the admin's student report. See ProgressSummary for the shapes. Every part is optional: an older
// server skips the ones it does not know (free_mode, worksheets, rounds, ack) and answers as before.
data class ProgressRequest(
    @SerializedName("learning_path") var learning_path: Map<String, Any>? = null,
    @SerializedName("streak") var streak: Map<String, Any>? = null,
    @SerializedName("games") var games: Map<String, Any>? = null,
    @SerializedName("usage") var usage: Map<String, Int>? = null,
    // minutes per day on the Free Mode screen: { "yyyy-MM-dd": minutes }
    @SerializedName("free_mode") var free_mode: Map<String, Int>? = null,
    // worksheets printed or shared: { "<card>": { n, d } }
    @SerializedName("worksheets") var worksheets: Map<String, Any>? = null,
    // finished Level 3 / Level 4 rounds still waiting on the phone (at most 100), see LevelRound.body
    @SerializedName("rounds") var rounds: List<Map<String, Any>>? = null,
    @SerializedName("app_version") var app_version: String? = null,
    // true: the server answers which parts (accepted) and rounds (rounds_done) it saved
    @SerializedName("ack") var ack: Boolean? = null,
)
