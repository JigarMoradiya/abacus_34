package com.jigar.me.ui.view.home.screens.reports.components

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Abc
import androidx.compose.material.icons.rounded.AccessTimeFilled
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.FindInPage
import androidx.compose.material.icons.rounded.FormatSize
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Tag
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Watch
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.jigar.me.R
import com.jigar.me.data.model.data.AllExamData
import com.jigar.me.ui.view.ab.AB_SF_TO_VECTOR
import com.jigar.me.ui.view.ab.AbButton
import com.jigar.me.ui.view.ab.AbColors
import com.jigar.me.ui.view.ab.AbHeroBadge
import com.jigar.me.ui.view.ab.AbShapes
import com.jigar.me.ui.view.ab.AbShrinkText
import com.jigar.me.ui.view.ab.AbSize
import com.jigar.me.ui.view.ab.AbTone
import com.jigar.me.ui.view.ab.AbTypography
import com.jigar.me.ui.view.ab.LocalAbColors
import com.jigar.me.ui.view.ab.LocalAbScale
import com.jigar.me.ui.view.ab.abChunkyFace
import com.jigar.me.ui.view.ab.abDarkened
import com.jigar.me.utils.AppConstants

/** One report of the history: what it was, when, the button to open it and its figures. */
@Composable
fun ReportCard(
    item: AllExamData,
    onCheckResultTapped: (AllExamData) -> Unit
) {
    val colors = LocalAbColors.current
    val s = LocalAbScale.current.factor
    val shape = RoundedCornerShape(AbShapes.lg * s)
    // Each kind of report has its own colour and icon, so a long list is easy to scan.
    val tone = reportTone(item.type)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .abChunkyFace(
                face = colors.bgSecondary.copy(alpha = if (colors.isDark) 0.97f else 0.95f),
                edge = tone.abDarkened(0.25f).copy(alpha = 0.55f), stroke = null,
                cornerRadius = AbShapes.lg * s, edgeHeight = 4.dp * s,
            )
            .border(2.5.dp, tone.copy(alpha = if (colors.isDark) 0.7f else 0.45f), shape)
            .padding(14.dp * s),
        verticalArrangement = Arrangement.spacedBy(10.dp * s)
    ) {
        ReportHeaderRow(item, tone, onCheckResultTapped)

        when (item.type) {
            AppConstants.EXAM.type_CCM -> ReportCCMSection(item)

            AppConstants.EXAM.type_Exercise,
            AppConstants.EXAM.type_Exam,
            AppConstants.apiParams.answerFormalExam,
            TYPE_LEVEL3, TYPE_LEVEL4, TYPE_GRADE -> ReportExerciseExamSection(item)

            // a kind of report this list cannot draw: say so instead of leaving the card empty
            else -> ReportDataNotAvailable()
        }
    }
}

// Level 3 (Speed & Anzan) and Level 4 (Times Tables) rounds, from app versions that save them (2026-12)
private const val TYPE_LEVEL3 = "level3"
private const val TYPE_LEVEL4 = "level4"
// Grade Test attempts (type "grade", level "1".."10", label "pass" / "fail"), shown when the app asks with_grades=1 (2026-12-09)
private const val TYPE_GRADE = "grade"
private fun isLevelRound(type: String?) = type == TYPE_LEVEL3 || type == TYPE_LEVEL4 || type == TYPE_GRADE

private fun reportTone(type: String?): Color = when (type) {
    // dark teal, the same as the report (red means "wrong")
    AppConstants.EXAM.type_Exam -> Color(0xFF00796B)
    AppConstants.EXAM.type_Exercise -> AbColors.Light.accentGreen
    AppConstants.EXAM.type_CCM -> AbColors.Light.brandSecondary
    TYPE_LEVEL3 -> AbColors.Light.accentPink
    TYPE_LEVEL4 -> AbColors.Light.accentOrange
    TYPE_GRADE -> Color(0xFFE0A800)
    else -> AbColors.Light.accentPurple
}

private fun reportIcon(type: String?): ImageVector = when (type) {
    AppConstants.EXAM.type_Exam -> Icons.Rounded.AccessTimeFilled
    AppConstants.EXAM.type_Exercise -> Icons.Rounded.Bolt
    AppConstants.EXAM.type_CCM -> Icons.Rounded.Tune
    TYPE_LEVEL3 -> Icons.Rounded.Psychology
    TYPE_LEVEL4 -> Icons.Rounded.Close
    TYPE_GRADE -> Icons.Rounded.EmojiEvents
    else -> Icons.Rounded.School
}

/** "Full Anzan", "Fill the Blanks · 7 Times Table": the mode (and the table) in the app language; the settings text is for the admin only. */
@Composable
internal fun levelRoundText(label: String?, level: String?): String {
    val mode = when (label?.lowercase()) {
        "guided" -> R.string.l3_mode_guided_title
        "semi_anzan" -> R.string.l3_mode_semi_title
        "full_anzan" -> R.string.l3_mode_full_title
        "speed_drill" -> R.string.l3_mode_speed_title
        "flash" -> R.string.l3_mode_flash_title
        "drill" -> R.string.l4_learn_drill
        "fill_blank" -> R.string.l4_fill_blanks
        "flashcard" -> R.string.l4_flashcard_quiz
        else -> null
    }
    val parts = mutableListOf<String>()
    if (mode != null) parts += stringResource(mode)
    val table = level?.takeIf { it.startsWith("Table ") }?.removePrefix("Table ")?.toIntOrNull()
    if (table != null) parts += stringResource(R.string.l4_times_table, table)
    return parts.joinToString(" · ")
}

@Composable
private fun ReportHeaderRow(
    item: AllExamData,
    tone: Color,
    onCheckResultTapped: (AllExamData) -> Unit
) {
    val colors = LocalAbColors.current
    val s = LocalAbScale.current.factor
    val titleRes = when (item.type) {
        AppConstants.apiParams.answerFormalExam -> R.string.practice_set
        AppConstants.EXAM.type_CCM -> R.string.custom_challenge_mode
        AppConstants.EXAM.type_Exercise -> R.string.exercise
        AppConstants.EXAM.type_Exam -> R.string.exam
        TYPE_LEVEL3 -> R.string.level_name_speed_anzan
        TYPE_LEVEL4 -> R.string.level_name_times_tables
        TYPE_GRADE -> R.string.grade_test_title
        else -> null
    }
    val title = titleRes?.let { stringResource(it) } ?: ""
    val hasResult = item.type == AppConstants.apiParams.answerFormalExam ||
        item.type == AppConstants.EXAM.type_Exercise ||
        item.type == AppConstants.EXAM.type_Exam ||
        isLevelRound(item.type)

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp * s),
        modifier = Modifier.fillMaxWidth()
    ) {
        AbHeroBadge(reportIcon(item.type), accent = tone, size = 38.dp * s)

        Text(
            text = title,
            style = AbTypography.headline(s),
            color = colors.textPrimary
        )

        Spacer(Modifier.weight(1f))

        AbShrinkText(
            text = item.dateTimeFormat() ?: "",
            style = AbTypography.fixed(12f * s, FontWeight.ExtraBold),
            color = colors.textSecondary,
            minScale = 0.7f,
            maxLines = 1
        )

        // a report saved without its questions has no result to open
        if (hasResult && remember(item.questions) { item.hasQuestions() }) {
            AbButton(
                text = stringResource(R.string.checkResult),
                tone = AbTone.Success,
                size = AbSize.Compact,
                icon = Icons.Rounded.FindInPage,
                onClick = { onCheckResultTapped(item) }
            )
        }
    }
}

/** "Level of Exam : 3" -- a small grey label and its value on the same line. */
@Composable
private fun ReportLine(label: String, value: String) {
    val colors = LocalAbColors.current
    val s = LocalAbScale.current.factor
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp * s)) {
        Text(
            text = label,
            style = AbTypography.fixed(14f * s, FontWeight.ExtraBold),
            color = colors.textSecondary,
            modifier = Modifier.alignByBaseline()
        )
        Text(
            text = value,
            style = AbTypography.fixed(15f * s, FontWeight.ExtraBold),
            color = colors.textPrimary,
            modifier = Modifier.weight(1f, fill = false).alignByBaseline()
        )
    }
}

/** The exam level as the Exam screen names it: an exam taken on iOS is saved with the key ("exam_beginner"), one taken on Android with the name. */
@Composable
internal fun examLevelName(level: String?): String = when (level?.lowercase()?.removePrefix("exam_")) {
    "beginner" -> stringResource(R.string.beginner)
    "intermediate" -> stringResource(R.string.intermediate)
    "expert" -> stringResource(R.string.expert)
    else -> level ?: ""
}

@Composable
private fun ReportExerciseExamSection(item: AllExamData) {
    val s = LocalAbScale.current.factor

    Column(verticalArrangement = Arrangement.spacedBy(2.dp * s)) {
        when (item.type) {
            AppConstants.EXAM.type_Exercise -> {
                ReportLine(stringResource(R.string.type_of_exercise), exerciseCategoryText(item.category))
                ReportLine(stringResource(R.string.exercise_in), exerciseLabelText(item.label))
            }
            AppConstants.EXAM.type_Exam -> {
                ReportLine(stringResource(R.string.level_of_exam), examLevelName(item.level))
                ReportLine(stringResource(R.string.type_of_questions), questionTypesText(item.sub_type))
            }
            AppConstants.apiParams.answerFormalExam -> {
                ReportLine(stringResource(R.string.level_of_set), item.level ?: "")
            }
            TYPE_LEVEL3, TYPE_LEVEL4, TYPE_GRADE -> {
                Text(
                    text = if (item.type == TYPE_GRADE) com.jigar.me.ui.view.home.screens.grade_test.gradeRoundText(item.level, item.label)
                    else levelRoundText(item.label, item.level),
                    style = AbTypography.fixed(15f * s, FontWeight.ExtraBold),
                    color = LocalAbColors.current.textPrimary
                )
            }
        }
    }

    // no figures were saved: nothing to show, not a row of zeros
    if (item.no_of_questions == null) {
        ReportDataNotAvailable()
        return
    }
    // saved without its questions: the figures below are still right, the questions themselves are not available
    // (a Speed Drill or Flashcard round never has a list: its score is all there is)
    if (!isLevelRound(item.type) && !remember(item.questions) { item.hasQuestions() }) ReportDataNotAvailable()

    val right = item.no_of_right_answers ?: 0
    val total = item.no_of_questions ?: 0
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp * s), modifier = Modifier.fillMaxWidth()) {
        ReportStat(Icons.Rounded.Description, total.toString(), stringResource(R.string.TotalQue), AbColors.Light.accentPurple)
        if (item.type == AppConstants.EXAM.type_Exercise) {
            ReportStat(Icons.Rounded.Watch, item.maxTimeFormat(), stringResource(R.string.maximum_time), AbColors.Light.brandSecondary)
        }
        ReportStat(Icons.Rounded.Alarm, item.totalTimeFormat(), stringResource(R.string.TotalTakeTime), AbColors.Light.accentOrange)
        ReportStat(Icons.Rounded.CheckCircle, right.toString(), stringResource(R.string.RightQue), AbColors.Light.accentGreen)
        ReportStat(Icons.Rounded.Cancel, (total - right).toString(), stringResource(R.string.WrongQue), AbColors.Light.danger)
    }
}

/** What a report card says when there is nothing to show for it (its questions were not saved, or it is a kind this list cannot draw). */
@Composable
private fun ReportDataNotAvailable() {
    val colors = LocalAbColors.current
    val s = LocalAbScale.current.factor
    Text(
        text = stringResource(R.string.data_not_available),
        style = AbTypography.fixed(14f * s, FontWeight.SemiBold),
        color = colors.textSecondary,
    )
}

@Composable
private fun ReportCCMSection(item: AllExamData) {
    val colors = LocalAbColors.current
    val s = LocalAbScale.current.factor
    val question = remember(item.questions) { item.fullQuestion() }
    val correctAnswer = remember(item.questions) { item.correctAns() }
    val isCorrect = remember(item.questions) { item.isAnswerCorrect() }
    val userAnswer = remember(item.questions) { item.userAns() }

    // the questions of this report were not saved: nothing to show for the question itself
    if (question.isEmpty()) {
        ReportDataNotAvailable()
    } else Column(verticalArrangement = Arrangement.spacedBy(2.dp * s)) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp * s)) {
            Text(
                text = stringResource(R.string.question),
                style = AbTypography.fixed(14f * s, FontWeight.ExtraBold),
                color = colors.textSecondary,
                modifier = Modifier.alignByBaseline()
            )
            Text(
                text = "$question = $correctAnswer",
                style = AbTypography.fixed(16f * s, FontWeight.ExtraBold),
                color = colors.textPrimary,
                modifier = Modifier.weight(1f, fill = false).alignByBaseline()
            )
        }
        if (!isCorrect) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp * s),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.Cancel, null, Modifier.size((12f * AB_SF_TO_VECTOR).dp * s), tint = colors.danger)
                Text(
                    text = stringResource(R.string.sorry_your_answer_is_incorrect),
                    style = AbTypography.fixed(12f * s, FontWeight.ExtraBold),
                    color = colors.danger,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = stringResource(R.string.report_your_answer, userAnswer),
                    style = AbTypography.fixed(12f * s, FontWeight.ExtraBold),
                    color = colors.danger
                )
            }
        }
    }

    Row(horizontalArrangement = Arrangement.spacedBy(8.dp * s), modifier = Modifier.fillMaxWidth()) {
        ReportStat(
            Icons.Rounded.VolumeUp, if (item.is_question_speak == true) stringResource(R.string.yes) else stringResource(R.string.no),
            stringResource(R.string.is_question_speak), AbColors.Light.brandSecondary
        )
        ReportStat(
            Icons.Rounded.Tag, if (item.is_question_show_in_number == true) stringResource(R.string.yes) else stringResource(R.string.no),
            stringResource(R.string.is_question_show_in_number), AbColors.Light.accentGreen
        )
        ReportStat(
            Icons.Rounded.Abc, if (item.is_question_show_in_word == true) stringResource(R.string.yes) else stringResource(R.string.no),
            stringResource(R.string.is_question_show_in_word), AbColors.Light.accentPurple
        )
        ReportStat(
            Icons.Rounded.Timer, stringResource(R.string.report_seconds_value, item.gap_between_two_question ?: 0),
            stringResource(R.string.gap_between_each_question_number), AbColors.Light.accentOrange
        )
        ReportStat(
            Icons.Rounded.FormatSize, (item.question_min_length ?: 0).toString() + "-" + (item.question_max_length ?: 0),
            stringResource(R.string.question_min_max_length), AbColors.Light.accentPink
        )
    }
}

/** One figure of a report: a coloured icon, the value and a small label, on a soft plate of the same colour. */
@Composable
private fun RowScope.ReportStat(
    icon: ImageVector,
    value: String,
    label: String,
    tone: Color
) {
    val colors = LocalAbColors.current
    val s = LocalAbScale.current.factor
    Column(
        modifier = Modifier
            .weight(1f)
            .background(
                tone.copy(alpha = if (colors.isDark) 0.20f else 0.12f),
                RoundedCornerShape(AbShapes.sm * s)
            )
            .padding(horizontal = 6.dp * s, vertical = 8.dp * s),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp * s)
    ) {
        Box(Modifier.height(22.dp * s), contentAlignment = Alignment.Center) {
            Icon(icon, null, Modifier.size((18f * AB_SF_TO_VECTOR).dp * s), tint = tone)
        }
        Box(Modifier.height(27.dp * s), contentAlignment = Alignment.Center) {
            AbShrinkText(
                text = value,
                style = AbTypography.fixed(22f * s, FontWeight.ExtraBold),
                color = colors.textPrimary,
                minScale = 0.6f,
                maxLines = 1,
                textAlign = TextAlign.Center
            )
        }
        AbShrinkText(
            text = label,
            style = AbTypography.fixed(12f * s, FontWeight.Bold),
            color = colors.textSecondary,
            minScale = 0.7f,
            maxLines = 2,
            textAlign = TextAlign.Center
        )
    }
}
