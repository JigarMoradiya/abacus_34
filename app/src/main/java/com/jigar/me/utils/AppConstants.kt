package com.jigar.me.utils

import com.jigar.me.R

object AppConstants {
    internal const val DB_NAME = "kotlin_basic.db"
    internal const val DB_NAME_NEW = "VedaaviAbacus.db"
    internal const val PREF_NAME = "kotlin_basic_pref"
    internal const val YOUTUBE_URL = "https://www.youtube.com/channel/UC9MSzIbLkuzffqepgOqBLhw"

    const val screenWidthDp = "screenWidthDp"
    const val NOTCH_HEIGHT = "notch_height"
    const val STATISTICS_DATA = "statisticsData"
    const val IS_CREDENTIAL_LOGIN = "is_credential_login"

    const val PAGINATION_RECORDS = 20

    const val PREF_KEY_APP_VERSION_CODE = "pref_previous_version_code"

    annotation class EXAM {
        companion object Companion {
            var isNumberSelected = "Number"
            var isAdditionSelected = "Addition"
            var isSubtractionSelected = "Subtraction"
            var isMultiplicationSelected = "Multiplication"
            var isDivisionSelected = "Division"

            val examDifficulty = "examDifficulty"
            val examDifficultyBeginner = "Beginner"
            val examDifficultyIntermediate = "Intermediate"
            val examDifficultyExpert = "Expert"

            val exam_Que_type_question = "question"
            val exam_Que_type_object = "object"
            val exam_Que_type_abacus = "abacus"

            val type_Exam = "Exam"
            val type_Exercise = "Exercise"
            val type_CCM = "CCM"
            val type_CustomChallengeMode = "Custom Challenge Mode"
            val type_Practice_Set = "Practice Set of Formal Exam" // user only display name // formal_answer
        }
    }
    annotation class APP_PLAN_DATA {
        companion object {
            var Symbol_INR = "₹"
            var Symbol_USD = "$"
        }
    }
    annotation class CCM {
        companion object {
            var totalQuestion = "totalQuestion"
            var questionGap = "questionGap"
            var questionMinLength = "questionMinLength"
            var questionMaxLength = "questionMaxLength"
            var isQuestionSpeak = "isQuestionSpeak"
            var isQuestionShowNumber = "isQuestionShowNumber"
            var isQuestionShowWord = "isQuestionShowWord"
        }
    }

    annotation class RemoteConfig {
        companion object {
            var videoList = "video"
            var displayPlanList = "display_plan"
            var displayMenuList = "display_menu"
            var manualFreeTrialDays = "manualFreeTrialDays"
            var supportEmail = "supportEmail"
            var newVersionNotes = "newVersionNotes"
            var bulkLogin = "bulkLogin"
            var privacyPolicyUrl = "privacyPolicyUrl"
            var versionCode = "versionCode"
            var paywallSocialProof = "paywall_social_proof"
            // JSON object keyed by language tag, {"en":"...","fr":"..."}; the plain text above stays for the apps already live (RemoteText)
            var paywallSocialProofLanguages = "paywall_social_proof_languages"
            // JSON: {"enabled": bool, "duration_min": number, "name": string} -- see HomeOfferManager
            var homeOffer = "home_offer"
            /** Freemium time limit: days of free-tier access for a NEW install (<= 0 or missing = no limit, the default). */
            var freemiumDays = "freemium_days"
            /** What stays free once the window is over: 2 = Free Mode + Level 1 (default), 0 = nothing free. */
            var freeCoreAfterWindow = "free_core_after_window"
            /** Returning-user paywall: comma-separated days of use that get a parent prompt ("3,10,21,45" by default; "off" = none). */
            var returningPaywallDays = "returning_paywall_days"
            /** Lifetime plan stays off the first N paywall sheets a device opens (0 or missing = shown from the first one, as before). */
            var lifetimeMinPaywalls = "lifetime_min_paywalls"
            /** Languages shown in the language picker besides English, comma-separated language tags ("fr,es,pt,tr,ru"). Missing = English only. */
            var enabledLanguages = "enabled_languages"
            /** Show and sell the Google Play discount offer of the lifetime product (set in the Play Console): on unless this says off / false. */
            var storeOneTimeOffers = "store_one_time_offers"
        }
    }

    annotation class AbacusScreen {
        companion object {
            const val screenTypeFreeMode = "FreeMode"
            const val screenTypeAbacusPractice = "AbacusPractice"
            const val screenTypeSettingPreview = "SettingPreview"
            const val screenTypeExam = "exam"
            const val screenTypeExamResult = "examResult"
            const val screenTypeCCM = "CCM"
            const val screenTypeExercise = "Exercise"
            const val screenTypeLevel1Learn = "Level1Learn"
            const val screenTypeLevel1Practice = "Level1Practice"
            const val screenTypeLevel2Learn           = "Level2Learn"
            const val screenTypeLevel2LearnMeetFormula = "Level2LearnMeetFormula"
            const val screenTypeLevel2Practice         = "Level2Practice"
            const val screenTypeLevel3                 = "Level3"



            const val isFreeMode = "isFreeMode"
            const val isResetEveryTime = "isResetEveryTime"
            const val isRandomNumber = "isRandomNumber"
            const val fromNumber = "fromNumber"
            const val toNumber = "toNumber"
            const val currentReachNumber = "currentReachNumber"
        }
    }
    annotation class Settings {
        companion object {
            const val Setting_direction = "Setting_direction"
            const val Setting_sound = "Setting_sound"
            const val Setting_NumberPuzzleVolume = "Setting_NumberPuzzleVolume"
            const val Setting__hint_sound = "Setting_hint_sound"
            const val Setting_display_abacus_number = "Setting_display_abacus_number"
            const val Setting_display_help_message = "Setting_display_help_message"
            const val Setting_left_hand = "Setting_left_hand"
            const val Setting_7_rods_mode = "Setting_7_rods_mode"
            const val Setting_bg_music_volume = "Setting_bg_music_volume"
            const val Setting_bg_music_volume_default = 5

            var Theam = "Theam"
            var TheamTempView = "TheamTempView"
            const val theam_Poligon_default = "Poligon" // black
            const val theam_Poligon_Rainbow = "poligon_rainbow"
            const val theam_Poligon_Blue = "poligon_blue"
            const val theam_Poligon_Blue_Sky = "poligon_blue_sky"
            const val theam_Poligon_Orange = "poligon_orange"
            const val theam_Poligon_Purple = "poligon_purple"
            const val theam_Poligon_Pink = "poligon_pink"
            const val theam_Poligon_Yellow = "poligon_yellow"
            const val theam_Poligon_Red = "poligon_red"
            const val theam_Poligon_Green = "poligon_green"
            const val theam_Poligon_Tint = "poligon_tint"
            const val theam_Poligon_Silver = "poligon_silver"
            const val theam_Poligon_Brown = "poligon_brown"
            const val theam_Default = theam_Poligon_Rainbow
        }

    }

    annotation class HomeClicks {
        companion object {
            const val Menu_Math_Game = "math_game"
            const val Menu_Abacus_Free_Mode = "abacus_free_mode"
            const val Menu_Practice_Abacus = "practice_abacus"
            const val Menu_My_Account = "my_account"
            const val Menu_Abacus_Exercise = "abacus_exercise"
            const val Menu_Exam = "exam"
            const val Menu_CCM = "ccm"
            /** The app's own Home tile (no server row), right after Custom Challenge. */
            const val Menu_Worksheets = "worksheets"
            /** Grade Test: the app's own Home tile; shows only when Firebase "display_menu" lists it (not in any fallback list). */
            const val Menu_Grade_Test = "grade_test"
            const val Menu_Video_Tutorial = "video_tutorial"
            const val Menu_Purchase_Store = "purchase_store"
            const val Menu_Settings = "setting"
        }
    }

    annotation class extras_Comman {
        companion object {
            var FROM = "from"
            var Title = "Title"
            val data = "data"
            var AbacusTypeNumber = "Number"
            var AbacusTypeAdditionSubtraction = "AdditionSubtraction"
            var AbacusTypeMultiplication = "Multiplication"
            var AbacusTypeDivision = "Division"

            var From = "From"

            var examGivenCount = "examGivenCount"

            var examResult = "ExamResult"
            var examAbacusType = "ExamAbacusType"

            var type = "type"
            var order = "order"

            var tour = "tour"

            var Level = "LevelNews" // level page store
            var examLevel = "examLevels" // exam store

            var typeBulkLogin = "Need Login"
            var typeNeedHelp = " "
        }
    }

    annotation class APIStatus {
        companion object {
            var SUCCESS = "SUCCESS"
            var ERROR = "ERROR"
            var ERROR_CODE_USER_NOT_VERIFIED = "USER_NOT_VERIFIED"
            var ERROR_CODE_OTHER_STUDENT_IS_ASSOCIATED_WITH_THIS_ORDER = "OTHER_STUDENT_IS_ASSOCIATED_WITH_THIS_ORDER"
            var ERROR_CODE_THIS_STUDENT_IS_ASSOCIATED_WITH_OTHER_ORDER = "THIS_STUDENT_IS_ASSOCIATED_WITH_OTHER_ORDER"
        }
    }


    // TODO api param


    interface apiParams {
        companion object {
            const val hint = "hint"
            const val file = "file"
            const val level = "level"
            const val type = "type"
            const val answerStepByStep = "step_by_step_answer"
            const val answerFinalAnswer = "final_answer"
            const val answerFormalExam = "formal_answer"


        }
    }
    interface DBParam {
        companion object {
            const val table_level = "level"
            const val table_category = "category"
            const val table_pages = "pages"
            const val table_sets = "sets"
            const val table_set_progress = "setProgress"
            const val table_abacus = "abacus"
        }
    }

    annotation class Notifications {
        companion object {
            const val permissionAsked    = "notification_permission_asked"
            const val sheetLastShownDate = "notification_sheet_last_shown"
            // "studentId|token" last registered on the server; wiped on logout with the rest of prefs
            const val fcmLastSent        = "fcm_token_last_sent"
        }
    }

    annotation class Streak {
        companion object {
            const val currentStreak    = "streak_current"
            const val longestStreak    = "streak_longest"
            const val lastActivityDate = "streak_last_date"
            const val totalActiveDays  = "streak_total_days"
            const val streakShields    = "streak_shields"
            const val claimedRewards   = "streak_claimed_rewards"
            /** the last day the app was opened (the "active days" counter above counts these) */
            const val openDate         = "streak_open_date"
            /** problems solved today (and the day they belong to): a day counts for the streak at [dailyGoalProblems] */
            const val todayDate        = "streak_today_date"
            const val todayProblems    = "streak_today_problems"
            /** a milestone reached during practice, shown on Home the next time it is open (0 = none) */
            const val pendingMilestone = "streak_pending_milestone"
            /** problems a child solves in a day for the day to count toward the streak */
            const val dailyGoalProblems = 5
            val milestones       = intArrayOf(3, 7, 14, 21, 30, 50, 100)
            val shieldMilestones = intArrayOf(7, 21)
            /** badge name of each streak milestone (text in strings.xml, so it follows the app language) */
            val milestoneNameRes = mapOf(
                3   to R.string.streak_badge_explorer,
                7   to R.string.streak_badge_weekly_warrior,
                14  to R.string.streak_badge_dedicated_learner,
                21  to R.string.streak_badge_math_champion,
                30  to R.string.streak_badge_monthly_master,
                50  to R.string.streak_badge_super_star,
                100 to R.string.streak_badge_legend
            )
        }
    }

    annotation class WeeklySummary {
        companion object {
            const val weekStartDate     = "weekly_start_date"
            const val weeklyProblems    = "weekly_problems"
            const val weeklyActiveDates = "weekly_active_dates"
        }
    }

    annotation class Review {
        companion object {
            const val nextMilestoneDay = "review_next_milestone_day"
            const val lastAskDate      = "review_last_ask_date"
            const val exhausted        = -1
            // "Enjoying the app?" on these active days (owner 2026-12-30: day 3 removed, nothing after day 30)
            val milestones = intArrayOf(4, 7, 15, 30)
            // One-time emotional review ask on day 2 -- separate from the milestone gate above.
            const val day2ReviewShown  = "day2_review_shown"
        }
    }

    // Freemium time limit -- per-install window; device-level, preserved across logout (see FreemiumWindow)
    annotation class Freemium {
        companion object {
            const val startAt        = "freemium_start_at"        // epoch millis as String (prefs have no Long)
            const val grandfathered  = "freemium_grandfathered"   // an install the limit never applies to
            const val registered     = "freemium_registered"      // this install was looked at once
            const val remindersShown = "freemium_reminders_shown" // bit 1 = day 3, bit 2 = day 7
            const val endedLogged    = "freemium_ended_logged"
            const val firstSeenAt    = "freemium_first_seen_at"   // epoch millis as String: day 1 of the returning-user prompts
            const val returningShown = "returning_shown"          // scheduled days that already got a prompt ("3,10")
            const val lastPromptDay  = "last_prompt_day"          // yyyy-MM-dd of the last parent prompt
            const val lastPaywallDay = "last_paywall_day"         // yyyy-MM-dd of the last paywall sheet of any kind
            const val paywallOpenCount = "paywall_open_count"     // paywall sheets this device has opened
            const val billingIssueDay = "billing_issue_day"       // yyyy-MM-dd the "payment problem" prompt was last shown
        }
    }

    // Timed Home offer -- per-device window; device-level, preserved across logout
    annotation class HomeOffer {
        companion object {
            const val startedAt   = "home_offer_started_at"   // epoch millis as String (prefs have no Long)
            const val startedName = "home_offer_started_name" // campaign `name` the window belongs to
        }
    }

    // Store product ids (mirrors iOS SubscriptionProduct.SubscriptionProductID)
    annotation class Products {
        companion object {
            const val year          = "com.abacus.puzzle.1year"
            const val lifetime      = "com.abacus.all"
            // Legacy ".offer" products: never shown or selected any more -- the store (Google Play offers on the
            // regular base plan, read through RevenueCat) provides the discount. Kept only so old code and tests compile.
            const val yearOffer     = "com.abacus.puzzle.1year.offer"
            const val lifetimeOffer = "com.abacus.all.offer"

            /** True for a legacy ".offer" product id (with or without the ":<basePlanId>" suffix). */
            fun isOffer(productId: String): Boolean = productId.contains("offer", ignoreCase = true)

            /** The regular product id behind a legacy ".offer" id ("com.abacus.all.offer" -> "com.abacus.all"). */
            // Anything after ".offer" (a ":<basePlanId>" suffix) goes too, so "com.abacus.puzzle.1year.offer:1year-offer"
            // still lands on the regular "com.abacus.puzzle.1year" and matches "com.abacus.puzzle.1year:<basePlan>".
            fun withoutOffer(productId: String): String = productId.substringBefore(".offer")

            // Google Play subscriptions (year/yearOffer) require a base plan, so
            // RevenueCat reports their Package.product.id as "<productId>:<basePlanId>"
            // (e.g. "com.abacus.puzzle.1year:1year") -- lifetime (INAPP) ids stay bare.
            // Every lookup against a bare id above must go through this, or it silently
            // never matches for the yearly plans.
            fun matches(packageProductId: String, targetId: String): Boolean =
                packageProductId == targetId || packageProductId.startsWith("$targetId:")
        }
    }

}