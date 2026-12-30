// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.util.TypedValue
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.InputConnection
import android.widget.Button
import android.widget.LinearLayout
import android.widget.LinearLayout.LayoutParams
import com.osfans.trime.core.RimeKeyEvent
import com.osfans.trime.ime.broadcast.EnterKeyDisplayDelegate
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
    backspace: Boolean = false,
    insert: (InputConnection) -> Unit,
) {
    val connection = currentInputConnection ?: return
    val editor = currentInputEditorInfo
    postRimeJob {
        if (withContext(Dispatchers.Main) {
                currentInputConnection === connection && currentInputEditorInfo === editor
            }
        ) {
            if (backspace && statusCached.isComposing) {
                processKey(RimeKeyEvent.getKeycodeByName("BackSpace"))
                return@postRimeJob
            }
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

    // One exit to letters in the lower left. The upper bar only changes the symbol palette.
    override val showTitle = false
    private val enterKey: EnterKeyDisplayDelegate by instance()
    private var math = false
    private var palette = emptyList<Button>()

    // At large system font sizes the five tabs still share a single row.
    // Keep the requested size whenever it fits and leave the full accessibility label intact.
    private fun Button.fitCaption(preferredSp: Int) {
        setTextSize(preferredSp.toFloat())
        val metrics = resources.displayMetrics
        val minSp = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 10f, metrics)
        val minPx = minOf(minSp, 11f * metrics.density).toInt().coerceAtLeast(1)
        val maxPx = (textSize + .5f).toInt().coerceAtLeast(minPx + 1)
        setHorizontallyScrolling(false)
        setAutoSizeTextTypeUniformWithConfiguration(minPx, maxPx, 1, TypedValue.COMPLEX_UNIT_PX)
    }

    override fun onCreateBarView(): View = LinearLayout(context).apply {
        val style = UiStyle(context)
        gravity = Gravity.CENTER
        setPadding(style.dp(4), 0, style.dp(4), 0)
        scriptButtons.clear()
        fun tab(label: String, description: String = label, action: () -> Unit): Button {
            val button = style.button(label, false) { action() }.apply {
                setPadding(0, 0, 0, 0)
                minWidth = 0
                minimumWidth = 0
                minHeight = 0
                minimumHeight = 0
                maxLines = 1
                fitCaption(14)
                contentDescription = description
                isSoundEffectsEnabled = false
            }
            addView(button, LayoutParams(0, LayoutParams.MATCH_PARENT, 1f).apply {
                marginStart = style.dp(2)
                marginEnd = style.dp(2)
                topMargin = style.dp(3)
                bottomMargin = style.dp(3)
            })
            return button
        }
        palette = listOf(
            tab(t("符号", "Symbols")) { if (math) { math = false; refreshColors() } },
            tab(t("数学", "Math")) { if (!math) { math = true; refreshColors() } },
        )
        for (form in listOf(NumberForm.Superscript, NumberForm.Subscript)) {
            val sup = form == NumberForm.Superscript
            scriptButtons[form] = tab(
                if (sup) t("上标", "x²") else t("下标", "x₂"),
                if (sup) t("上标", "Superscript") else t("下标", "Subscript"),
            ) {
                numberForm = if (numberForm == form) NumberForm.Normal else form
                updateNumberKeys(UiStyle(context))
            }
        }
        tab(t("更多", "More"), t("更多符号", "More symbols")) { moreSymbols() }
        updateNumberKeys(style)
    }

    override fun onCreateView(): View = UiStyle(context).column().also { body = it }

    private class PadKey(context: Context) : Button(context) {
        private val actionIcon by lazy(LazyThreadSafetyMode.NONE) {
            ToolArtwork.icon(text.toString()).takeIf { it != 0 }?.let { context.getDrawable(it)?.mutate() }
        }
        private val glyph by lazy(LazyThreadSafetyMode.NONE) { KeyGlyph() }
        private val ink by lazy(LazyThreadSafetyMode.NONE) { Paint(Paint.ANTI_ALIAS_FLAG) }
        override fun onDraw(canvas: Canvas) {
            val label = text.toString()
            if (label == "⌫" || label == "↵") {
                actionIcon?.let { ToolArtwork.draw(this, canvas, it); return }
            }
            if (label == "↵" || KeyboardSurface.optical(label)) {
                // Button text may be horizontally scrolled by the platform. Draw in viewport coordinates.
                val brush = ink.apply {
                    color = currentTextColor
                    typeface = this@PadKey.typeface
                    textSize = this@PadKey.textSize
                }
                val size = minOf(25f * resources.displayMetrics.density, height * .60f, width * .80f)
                if (glyph.draw(canvas, label, brush, scrollX + width / 2f, scrollY + height / 2f, size)) return
            }
            super.onDraw(canvas)
        }
    }

    override fun refreshColors() {
        val style = UiStyle(context)
        body.removeAllViews()
        numberKeys.clear()
        body.setBackgroundColor(style.page)
        body.setPadding(style.dp(3), style.dp(3), style.dp(3), style.dp(6))
        val enter = KeyboardSurface.enter(enterKey.keyLabel, service.chineseInterface)
        val backToDigits = when ((service.currentInputEditorInfo?.inputType ?: 0) and android.text.InputType.TYPE_MASK_CLASS) {
            android.text.InputType.TYPE_CLASS_NUMBER, android.text.InputType.TYPE_CLASS_PHONE,
            android.text.InputType.TYPE_CLASS_DATETIME -> true
            else -> false
        }
        fun row(labels: List<String>, weight: Float) {
            val line = LinearLayout(context).apply { layoutDirection = View.LAYOUT_DIRECTION_LTR }
            labels.forEachIndexed { index, label ->
                val digit = label.length == 1 && label[0] in '0'..'9'
                val action = label == "ABC" || label == "␣" || label == "⌫" || label == "↵"
                val surface = when {
                    label == "↵" -> style.accent
                    action -> style.control
                    else -> style.surface
                }
                val button = PadKey(context).apply {
                    background = style.ripple(surface, 10)
                    stateListAnimator = null
                    isAllCaps = false
                    isSoundEffectsEnabled = false
                    gravity = Gravity.CENTER
                    includeFontPadding = false
                    minWidth = 0
                    minimumWidth = 0
                    minHeight = 0
                    minimumHeight = 0
                    maxLines = 1
                    if (label == "↵") ellipsize = android.text.TextUtils.TruncateAt.END
                    setHorizontallyScrolling(false)
                    setPadding(0, 0, 0, 0)
                    text = when (label) {
                        "↵" -> enter
                        "ABC" -> if (backToDigits) "123" else label
                        "␣" -> t("空格", "Space")
                        else -> label
                    }
                    setTextColor(when {
                        label == "↵" -> style.onAccent
                        action -> style.accent
                        else -> style.ink
                    })
                    val size = when {
                        digit -> 24
                        label == "⌫" -> 21
                        action -> 16
                        else -> 19
                    }
                    if (action && text.length > 1) {
                        fitCaption(size)
                    } else {
                        setTextSize(size.toFloat())
                        setAutoSizeTextTypeUniformWithConfiguration(10, size, 1, TypedValue.COMPLEX_UNIT_SP)
                    }
                    contentDescription = when (label) {
                        "ABC" -> if (backToDigits) t("返回数字", "Back to numbers") else t("返回字母", "Back to letters")
                        "␣" -> t("空格", "Space")
                        "⌫" -> t("退格", "Backspace")
                        "↵" -> if (enter == "↵") t("回车", "Enter") else enter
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
                        else -> null
                    }
                    setOnClickListener { press(label) }
                }
                if (label.length == 1 && label[0] in NORMAL_MATH_KEYS) numberKeys[label] = button
                line.addView(button, LayoutParams(0, LayoutParams.MATCH_PARENT, 1f).apply {
                    if (index > 0) marginStart = style.dp(4)
                })
            }
            body.addView(line, LayoutParams(LayoutParams.MATCH_PARENT, 0, weight).apply {
                if (body.childCount > 0) topMargin = style.dp(4)
            })
        }

        if (math) {
            KeyboardSurface.math.forEach { row(it, .93f) }
        } else {
            row(KeyboardSurface.symbols(service.englishSpaceLabel || InputOptions.englishPunctuation(context)), .90f)
        }
        KeyboardSurface.pad.forEach { row(it, 1f) }
        updateNumberKeys(style)
    }

    private fun press(key: String) {
        when (key) {
            "ABC" -> windows.attachWindow(KeyboardWindow)
            "␣" -> insert(" ")
            "⌫" -> service.afterComposition(backspace = true) { service.sendDownUpKeyEvents(KeyEvent.KEYCODE_DEL) }
            "↵" -> service.afterComposition { service.handleReturnKey() }
            else -> insert(key)
        }
    }

    private fun updateNumberKeys(style: UiStyle) {
        palette.forEachIndexed { index, button ->
            val active = (index == 1) == math
            button.isSelected = active
            button.background = style.ripple(if (active) style.accent else style.control, 10)
            button.setTextColor(if (active) style.onAccent else style.ink)
        }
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
    override fun onDetached() {
        numberForm = NumberForm.Normal
        math = false
        scriptButtons.clear()
        palette = emptyList()
    }
}
