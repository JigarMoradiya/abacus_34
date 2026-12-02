package com.jigar.me.ui.view.ab

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.jigar.me.data.pref.PreferencesHelper
import com.jigar.me.utils.LanguageManager

/**
 * The division sign the child sees: "÷" or ":" (German schools write 84 : 7). Parents pick it in Settings; until they do,
 * it follows the app language. Display only: question strings keep "÷" or "/" inside, so answers, history and the server
 * never change. Same as iOS `AbDivisionSign`.
 */
object AbDivisionSign {
    private const val KEY = "ab_division_sign"
    val signs = listOf("÷", ":")

    /** null = not chosen yet, follow the app language. */
    var choice by mutableStateOf<String?>(null)
        private set

    private var prefs: PreferencesHelper? = null

    /** Call once early (HomeActivity) with the app preferences. */
    fun init(preferences: PreferencesHelper) {
        prefs = preferences
        choice = preferences.getCustomParam(KEY, "").takeIf { it in signs }
    }

    /** German uses ":", every other app language "÷". */
    fun defaultSign(languageTag: String): String = if (languageTag == "de") ":" else "÷"

    val sign: String get() = choice ?: defaultSign(LanguageManager.currentTag())

    fun set(newSign: String) {
        if (newSign !in signs) return
        prefs?.setCustomParam(KEY, newSign)
        choice = newSign
    }

    /** Text about to be shown with the chosen sign in place of "÷". */
    fun show(text: String): String {
        val s = sign
        return if (s == "÷") text else text.replace("÷", s)
    }
}

/** Two small sign buttons ("÷" and ":") for [AbSettingRow]: the chosen one is filled green like a switched-on [AbSwitch]. */
@Composable
fun AbSignChoice(options: List<String>, selection: String, onSelect: (String) -> Unit) {
    val colors = LocalAbColors.current
    val s = LocalAbScale.current.factor
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp * s), verticalAlignment = Alignment.CenterVertically) {
        options.forEach { option ->
            val on = option == selection
            Box(
                Modifier
                    .size(width = 40.dp * s, height = 30.dp * s)
                    .background(if (on) colors.accentGreen else colors.surfaceTint, CircleShape)
                    .semantics { selected = on }
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                        AbSound.Button.play(); onSelect(option)
                    },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    option,
                    style = AbTypography.fixed(20f * s, FontWeight.Black),
                    color = if (on) Color.White else colors.textSecondary,
                )
            }
        }
    }
}
