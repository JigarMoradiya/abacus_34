package com.jigar.me.utils

object FreemiumManager {

    enum class GateResult {
        ALLOW,
        REQUIRE_LOGIN,
        REQUIRE_LOGIN_THEN_PAYWALL,
        REQUIRE_PAYWALL
    }

    // Level 1: all free. Level 2: first 20 pages free. Level 3+: fully locked.
    // Abacus practice is local — no login required, purely subscription-based.
    fun levelPageGate(isSubscribed: Boolean, levelName: String, pageIndex: Int): GateResult {
        if (isSubscribed) return GateResult.ALLOW
        // Freemium time limit: once a new install's free week is over, Level 2's free pages lock; Level 1 locks only in
        // "nothing free" mode (Remote Config free_core_after_window = 0)
        return when (levelName) {
            "level1" -> if (FreemiumWindow.coreLocked(isSubscribed)) GateResult.REQUIRE_PAYWALL else GateResult.ALLOW
            "level2" -> if (pageIndex < 20 && !FreemiumWindow.hasEnded) GateResult.ALLOW else GateResult.REQUIRE_PAYWALL
            else -> GateResult.REQUIRE_PAYWALL
        }
    }

    // Exam: addition-only + beginner = free (but saves to server, so needs login).
    fun examGate(
        isLoggedIn: Boolean,
        isSubscribed: Boolean,
        isAddition: Boolean,
        isSubtraction: Boolean,
        isMultiplication: Boolean,
        isDivision: Boolean,
        difficulty: String
    ): GateResult {
        if (isSubscribed) return GateResult.ALLOW
        if (FreemiumWindow.hasEnded) return GateResult.REQUIRE_PAYWALL   // the free week is over
        val onlyAddition = isAddition && !isSubtraction && !isMultiplication && !isDivision
        val isBeginner = difficulty == AppConstants.EXAM.examDifficultyBeginner
        val isFreeConfig = onlyAddition && isBeginner
        return when {
            isFreeConfig && isLoggedIn -> GateResult.ALLOW
            isFreeConfig && !isLoggedIn -> GateResult.REQUIRE_LOGIN
            else -> GateResult.REQUIRE_PAYWALL
        }
    }

    // Exercise: page 0, items 0 and 1 are free (accessible without subscription).
    // Login is required to save results; guest can proceed without saving.
    fun exerciseGate(
        isLoggedIn: Boolean,
        isSubscribed: Boolean,
        page: Int,
        itemIndex: Int
    ): GateResult {
        if (isSubscribed) return GateResult.ALLOW
        if (FreemiumWindow.hasEnded) return GateResult.REQUIRE_PAYWALL   // the free week is over
        val isFreeItem = page == 0 && itemIndex < 2
        return when {
            isFreeItem && isLoggedIn -> GateResult.ALLOW
            isFreeItem && !isLoggedIn -> GateResult.REQUIRE_LOGIN
            else -> GateResult.REQUIRE_PAYWALL
        }
    }

    // Math games: the easiest variant of EVERY game is free (same rule as the
    // newer zone games, where Easy is free and higher difficulties are premium).

    // Number Sequence: 3x3 free (local). 4x4 and 5x5 locked.
    fun numberSequenceGate(isSubscribed: Boolean, gridSize: Int): GateResult {
        if (isSubscribed) return GateResult.ALLOW
        if (FreemiumWindow.hasEnded) return GateResult.REQUIRE_PAYWALL   // the free week is over
        return if (gridSize == 3) GateResult.ALLOW else GateResult.REQUIRE_PAYWALL
    }

    // Sudoku: 4x4 + easiest difficulty free.
    fun sudokuGate(isSubscribed: Boolean, grid: Int, isEasiestDifficulty: Boolean): GateResult {
        if (isSubscribed) return GateResult.ALLOW
        if (FreemiumWindow.hasEnded) return GateResult.REQUIRE_PAYWALL   // the free week is over
        return if (grid == 4 && isEasiestDifficulty) GateResult.ALLOW else GateResult.REQUIRE_PAYWALL
    }

    // Math Pyramid: 2 levels + easy free.
    fun mathPyramidGate(isSubscribed: Boolean, levels: Int, isEasiestDifficulty: Boolean): GateResult {
        if (isSubscribed) return GateResult.ALLOW
        if (FreemiumWindow.hasEnded) return GateResult.REQUIRE_PAYWALL   // the free week is over
        return if (levels <= 2 && isEasiestDifficulty) GateResult.ALLOW else GateResult.REQUIRE_PAYWALL
    }

    // Target Number: level 1 + easy free.
    fun targetNumberGate(isSubscribed: Boolean, level: Int, isEasiestDifficulty: Boolean): GateResult {
        if (isSubscribed) return GateResult.ALLOW
        if (FreemiumWindow.hasEnded) return GateResult.REQUIRE_PAYWALL   // the free week is over
        return if (level == 1 && isEasiestDifficulty) GateResult.ALLOW else GateResult.REQUIRE_PAYWALL
    }

    // Worksheets: every card, filter and preview is open to all. Premium and the free window print and share without a
    // limit; after the free window a free user prints or shares 1 sheet a day (owner 2026-12-04, `WorksheetAllowance`),
    // none in "nothing free" mode (`FreemiumWindow.coreLocked`, owner 2026-12-05).
    // More than 1 page in a PDF needs a real paid plan ([isSubscribed]), the free window does not count.
    fun worksheetsUnlimited(isSubscribed: Boolean): Boolean = isSubscribed || !FreemiumWindow.freeTierExpired(isSubscribed)

    // CCM: fully locked.
    fun gameGate(isSubscribed: Boolean): GateResult {
        return if (isSubscribed) GateResult.ALLOW else GateResult.REQUIRE_PAYWALL
    }

    // Grade Test: Grades 1 and 2 free forever (also after the free week); Grade 3 and up Premium. A guest logs in first
    // (owner 2026-12-16, no grown-up question before it), then sees the paywall if the account has no Premium. Same as iOS.
    fun gradeTestGate(grade: Int, isSubscribed: Boolean, isLoggedIn: Boolean): GateResult = when {
        grade <= 2 || isSubscribed -> GateResult.ALLOW
        !isLoggedIn -> GateResult.REQUIRE_LOGIN_THEN_PAYWALL
        else -> GateResult.REQUIRE_PAYWALL
    }
}
