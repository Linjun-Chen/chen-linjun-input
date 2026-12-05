// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.InputConnection
import android.widget.Button
import android.widget.LinearLayout
import android.widget.LinearLayout.LayoutParams
import android.widget.ScrollView
import com.osfans.trime.ime.broadcast.InputBroadcastReceiver
import com.osfans.trime.ime.core.TrimeInputMethodService
import com.osfans.trime.ime.keyboard.KeyboardWindow
import com.osfans.trime.ime.window.BoardWindow
import com.osfans.trime.ime.window.BoardWindowManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import local.rime.ui.UiStyle
import org.kodein.di.DI
import org.kodein.di.instance

private const val NORMAL_MATH_KEYS = "0123456789+-"

internal fun TrimeInputMethodService.afterComposition(
    mixedDigit: Char? = null,
    insert: (InputConnection) -> Unit,
) {
    val connection = currentInputConnection ?: return
    val editor = currentInputEditorInfo
    postRimeJob {
        if (withContext(Dispatchers.Main) {
                currentInputConnection === connection && currentInputEditorInfo === editor
            }
        ) {
            if (mixedDigit != null && appendMixedDigit(mixedDigit)) return@postRimeJob
            commitComposition()
            withContext(Dispatchers.Main) {
                if (currentInputConnection === connection && currentInputEditorInfo === editor) insert(connection)
            }
        }
    }
}

class QuickSymbolsWindow(di: DI, private val moreSymbols: () -> Unit) :
    BoardWindow.BarBoardWindow(di), InputBroadcastReceiver {
    private enum class NumberForm(private val keys: String) {
        Normal(NORMAL_MATH_KEYS),
        Superscript("⁰¹²³⁴⁵⁶⁷⁸⁹⁺⁻"),
        Subscript("₀₁₂₃₄₅₆₇₈₉₊₋");

        fun label(key: String): String {
            val plain = key.singleOrNull() ?: return key
            val index = NORMAL_MATH_KEYS.indexOf(plain)
            return if (index >= 0) keys[index].toString() else key
        }
    }

    private val service: TrimeInputMethodService by instance()
    private val windows: BoardWindowManager by instance()
    private fun t(zh: String, en: String) = UiLanguage.text(service, zh, en)
    override val title get() = t("数字与符号", "Symbols")
    private lateinit var body: LinearLayout
    private var numberForm = NumberForm.Normal
    private val scriptButtons = mutableMapOf<NumberForm, Button>()
    private val numberKeys = mutableMapOf<String, Button>()

    override fun onCreateBarView(): View = LinearLayout(context).apply {
        val style = UiStyle(context)
        gravity = Gravity.CENTER_VERTICAL or Gravity.END
        setPadding(0, 0, style.dp(6), 0)
        scriptButtons.clear()
        for ((form, label) in listOf(
            NumberForm.Superscript to t("上标", "Superscript"),
            NumberForm.Subscript to t("下标", "Subscript"),
        )) {
            val button = style.button(label, false) {
                numberForm = if (numberForm == form) NumberForm.Normal else form
                updateNumberKeys(UiStyle(context))
            }.apply {
                setPadding(style.dp(8), 0, style.dp(8), 0)
                minWidth = 0
                minimumWidth = 0
                maxLines = 1
                textSize = 13f
            }
            scriptButtons[form] = button
            addView(button, LayoutParams(0, LayoutParams.MATCH_PARENT, 1f).apply {
                marginStart = style.dp(4)
                topMargin = style.dp(3)
                bottomMargin = style.dp(3)
            })
        }
        updateNumberKeys(style)
    }

    override fun onCreateView(): View = ScrollView(context).apply {
        isFillViewport = true
        body = UiStyle(context).column()
        addView(body)
    }

    override fun refreshColors() {
        val style = UiStyle(context)
        body.removeAllViews()
        numberKeys.clear()
        body.setBackgroundColor(style.page)
        body.setPadding(style.dp(6), style.dp(6), style.dp(6), style.dp(6))
        val more = t("更多", "More")
        val actions = setOf("ABC", "␣", "⌫", "↵", more)
        fun row(labels: List<String>, run: (String) -> Unit = ::insert) {
            val line = LinearLayout(context)
            labels.forEachIndexed { index, label ->
                val action = label in actions
                val button = style.button(label, false) { run(label) }.apply {
                    background = style.ripple(if (action) style.control else style.surface, 10)
                    setTextSize(if (action) 15f else 19f)
                    setPadding(0, 0, 0, 0)
                    minHeight = style.dp(36)
                    minimumHeight = minHeight
                    contentDescription = when (label) {
                        "ABC" -> t("返回字母", "Back to letters")
                        "␣" -> t("空格", "Space")
                        "⌫" -> t("退格", "Backspace")
                        "↵" -> t("回车", "Enter")
                        "²" -> t("平方（²）", "Squared (²)")
                        "³" -> t("立方（³）", "Cubed (³)")
                        "√" -> t("根号（√）", "Square root (√)")
                        "×" -> t("乘号（×）", "Multiply (×)")
                        "÷" -> t("除号（÷）", "Divide (÷)")
                        "±" -> t("正负号（±）", "Plus or minus (±)")
                        "π" -> t("圆周率（π）", "Pi (π)")
                        "(" -> t("左括号", "Left parenthesis")
                        ")" -> t("右括号", "Right parenthesis")
                        "<" -> t("小于（<）", "Less than (<)")
                        ">" -> t("大于（>）", "Greater than (>)")
                        "≤" -> t("小于等于（≤）", "Less than or equal to (≤)")
                        "≥" -> t("大于等于（≥）", "Greater than or equal to (≥)")
                        "≠" -> t("不等于（≠）", "Not equal to (≠)")
                        more -> t("更多符号", "More symbols")
                        else -> null
                    }
                }
                if (label.length == 1 && label[0] in NORMAL_MATH_KEYS) numberKeys[label] = button
                line.addView(button, LayoutParams(0, LayoutParams.MATCH_PARENT, 1f).apply {
                    if (index > 0) marginStart = style.dp(4)
                })
            }
            body.addView(line, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT, 1f).apply {
                if (body.childCount > 0) topMargin = style.dp(2)
            })
        }
        row(listOf("²", "³", "√", "×", "÷", "±", "π", "≠"))
        row(if (InputOptions.englishPunctuation(context)) listOf(",", "?", "!", "'", "\"", "@", "#", "%")
            else listOf("，", "。", "？", "！", "、", "@", "#", "%"))
        row(listOf("(", "+", "1", "2", "3", "-", ")"))
        row(listOf("<", "/", "4", "5", "6", ":", ">"))
        row(listOf("≤", ".", "7", "8", "9", "=", "≥"))
        row(listOf("ABC", "␣", "0", "⌫", "↵", more)) { key ->
            when (key) {
                "ABC" -> windows.attachWindow(KeyboardWindow)
                "␣" -> insert(" ")
                "⌫" -> service.afterComposition { service.sendDownUpKeyEvents(KeyEvent.KEYCODE_DEL) }
                "↵" -> service.afterComposition {
                    if (!service.sendDefaultEditorAction(true)) service.sendDownUpKeyEvents(KeyEvent.KEYCODE_ENTER)
                }
                more -> moreSymbols()
                else -> insert(key)
            }
        }
        updateNumberKeys(style)
    }

    private fun updateNumberKeys(style: UiStyle) {
        for ((form, button) in scriptButtons) {
            val active = numberForm == form
            button.isSelected = active
            button.background = style.ripple(if (active) style.accent else style.control, 10)
            button.setTextColor(if (active) style.onAccent else style.ink)
        }
        for ((plain, button) in numberKeys) {
            button.text = numberForm.label(plain)
            button.contentDescription = when (numberForm) {
                NumberForm.Normal -> null
                NumberForm.Superscript -> t("上标 $plain", "Superscript $plain")
                NumberForm.Subscript -> t("下标 $plain", "Subscript $plain")
            }
        }
    }

    private fun insert(text: String) {
        val output = numberForm.label(text)
        if (output == text && numberForm != NumberForm.Normal) {
            numberForm = NumberForm.Normal
            updateNumberKeys(UiStyle(context))
        }
        val digit = output.singleOrNull()?.takeIf { it in '0'..'9' }
        service.afterComposition(digit) { service.commitText(output) }
    }

    override fun onStartInput(info: android.view.inputmethod.EditorInfo) {
        windows.attachWindow(KeyboardWindow)
    }

    override fun onAttached() = refreshColors()
    override fun onDetached() { numberForm = NumberForm.Normal }
}
