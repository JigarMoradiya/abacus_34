package com.jigar.me

import com.jigar.me.ui.view.home.screens.activities.exam.play.exam_generator.ExamGenerator
import com.jigar.me.ui.view.home.screens.activities.exam.play.exam_generator.MainQuestionType
import com.jigar.me.utils.AppConstants
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A "Number" exam question holds one number only. It used to become a "missing number" half the time, which showed just
 * "? = N" (nothing to work it out from) and, when the blank fell on a second number that does not exist, had 0 as its answer.
 * It is now always "read this number on the abacus".
 */
class ExamNumberQuestionTest {

    @Test
    fun numberQuestionsAreAlwaysReadOnTheAbacus() {
        val levels = listOf(
            AppConstants.EXAM.examDifficultyBeginner,
            AppConstants.EXAM.examDifficultyIntermediate,
            AppConstants.EXAM.examDifficultyExpert,
        )
        repeat(20) {
            for (level in levels) {
                // an empty type list gives a paper of Number questions only
                for (q in ExamGenerator.generateExamPaperNew(level, arrayListOf())) {
                    assertEquals("type of '${q.que}'", MainQuestionType.abacus.name, q.queType)
                    assertEquals("index of '${q.que}'", 0, q.index)
                    assertEquals("answer of '${q.que}'", q.que.toInt(), q.answer)
                    assertTrue("options of '${q.que}' hold the answer",
                        q.answer in listOf(q.option1, q.option2, q.option3, q.option4))
                }
            }
        }
    }
}
