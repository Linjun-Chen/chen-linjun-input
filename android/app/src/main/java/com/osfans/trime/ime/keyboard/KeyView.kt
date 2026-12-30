/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.osfans.trime.ime.keyboard

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.Rect
import android.graphics.drawable.GradientDrawable
import android.view.KeyEvent
import android.view.View
import android.view.accessibility.AccessibilityNodeInfo
import android.os.Bundle
import com.osfans.trime.R
import com.osfans.trime.unified.InputOptions
import com.osfans.trime.unified.KeyGlyph
import com.osfans.trime.unified.KeyboardSurface
import com.osfans.trime.unified.afterComposition
import com.osfans.trime.unified.UiLanguage
import com.osfans.trime.unified.VoiceOptions
import com.osfans.trime.unified.VoiceOptions.SpaceAction
import com.mikepenz.iconics.IconicsDrawable
import com.mikepenz.iconics.utils.sizeDp
import com.osfans.trime.data.theme.Theme
import com.osfans.trime.ime.core.TrimeInputMethodService
import com.osfans.trime.ime.popup.PopupAction
import com.osfans.trime.ime.popup.PopupDelegate
import com.osfans.trime.util.sp
import splitties.dimensions.dp

@SuppressLint("ClickableViewAccessibility", "ViewConstructor")
class KeyView(
    context: Context,
    private val theme: Theme,
    private val key: Key,
    private val keyboard: Keyboard,
    private val keyboardView: KeyboardView,
    private val keyboardActionListener: KeyboardActionListener,
) : GestureFrame(context) {

    private val service: TrimeInputMethodService
        get() = keyboardView.service

    private val popup: PopupDelegate
        get() = keyboardView.popup

    private val isSpace get() = key.getCode(KeyBehavior.CLICK) == KeyEvent.KEYCODE_SPACE
    private val isBackspace get() = key.getCode(KeyBehavior.CLICK) == KeyEvent.KEYCODE_DEL
    private var holdingSpaceVoice = false
    private var showClearOnHold = false
    private var clearActionOpen = false

    override fun longPressDelayMs(default: Int): Int =
        if (isSpace && VoiceOptions.spaceAction(context) != SpaceAction.OFF) VoiceOptions.holdDelay(context) else default

    private val deletedTextBuffer = ArrayDeque<String>()
    private var slideEditor: android.view.inputmethod.EditorInfo? = null
    private var slideConnection: android.view.inputmethod.InputConnection? = null

    private var keyPressed = false
    override fun isPressed(): Boolean = keyPressed

    private val glyph by lazy(LazyThreadSafetyMode.NONE) { KeyGlyph() }
    private val textPaint = android.text.TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
    }
    private val symbolPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
    }

    private var cachedIcon: IconicsDrawable? = null
    private var cachedIconName: String? = null

    private val cachedLocation = intArrayOf(0, 0)
    private val cachedBounds = Rect()
    private var boundsValid = false

    val bounds: Rect
        get() = cachedBounds.also {
            if (!boundsValid) updateBounds()
        }

    fun updateBounds() {
        val (x, y) = cachedLocation.also { getLocationInWindow(it) }
        cachedBounds.set(x + key.extraWidthLeft, y, x + width - key.extraWidthRight, y + height)
        boundsValid = true
    }

    init {
        setWillNotDraw(false)
        isRepeatable = key.click?.isRepeatable ?: false
        isSlideCursor = key.click?.isSlideCursor ?: false
        isSlideDelete = key.click?.isSlideDelete ?: false
        hasLongPress = key.hasAction(KeyBehavior.LONG_CLICK)
        hasDouble = key.hasAction(KeyBehavior.DOUBLE_CLICK)
        hasLazyDouble = key.hasAction(KeyBehavior.LAZY_DOUBLE_CLICK)
        hasPopup = key.popup.isNotEmpty()
        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_YES

        onPress = {
            if (isSlideDelete) {
                deletedTextBuffer.clear()
                slideEditor = service.currentInputEditorInfo
                slideConnection = service.currentInputConnection
            }
            if (isSpace) hasLongPress = VoiceOptions.spaceAction(context) != SpaceAction.OFF ||
                key.hasAction(KeyBehavior.LONG_CLICK)
            if (isBackspace) {
                showClearOnHold = InputOptions.backspaceClear(context) && service.allowsFieldClear()
                isRepeatable = !showClearOnHold && key.click?.isRepeatable == true
                hasLongPress = showClearOnHold || key.hasAction(KeyBehavior.LONG_CLICK)
            }
            if (keyboard.firstPressedKeyIndex == -1) keyboard.firstPressedKeyIndex = id
            setPressedState(true)
            key.getCode(KeyBehavior.CLICK).let { keyboardActionListener.onPress(it) }
            showPopupPreview()
        }

        onRelease = release@{ behavior, isFromLongPress ->
            if (clearActionOpen) {
                clearActionOpen = false
                val clear = popup.finishClearField()
                if (keyboard.firstPressedKeyIndex == id) keyboard.firstPressedKeyIndex = -1
                setPressedState(false)
                if (clear) service.clearCurrentField()
                return@release
            }
            if (holdingSpaceVoice) {
                holdingSpaceVoice = false
                if (keyboard.firstPressedKeyIndex == id) keyboard.firstPressedKeyIndex = -1
                service.releaseSpaceVoice(canceled = false)
                return@release
            }
            if (isFromLongPress) {
                if (hasPopup) {
                    val triggerAction = PopupAction.TriggerAction(id)
                    popup.listener.onPopupAction(triggerAction)
                    triggerAction.outAction?.let { action ->
                        keyboardActionListener.onAction(theme.resolveAction(action))
                        dismissPopupPreview()
                    }
                    setPressedState(false)
                } else if (isRepeatable) {
                    key.getAction(KeyBehavior.CLICK)?.let { processKeyAction(it, KeyBehavior.CLICK) }
                }
            } else {
                when (behavior) {
                    KeyBehavior.CLICK -> {
                        val pressedIdx = keyboard.firstPressedKeyIndex
                        val actionBehavior = if (pressedIdx != -1 && pressedIdx != id) KeyBehavior.COMBO else behavior
                        key.getAction(actionBehavior)?.let { processKeyAction(it, actionBehavior) }
                    }

                    KeyBehavior.DOUBLE_CLICK, KeyBehavior.LAZY_DOUBLE_CLICK,
                    KeyBehavior.SWIPE_UP, KeyBehavior.SWIPE_DOWN, KeyBehavior.SWIPE_LEFT, KeyBehavior.SWIPE_RIGHT,
                    ->
                        key.getAction(behavior)?.let { processKeyAction(it, behavior) }

                    else -> {}
                }

                setPressedState(false)
                dismissPopupPreview()
            }
            if (keyboard.firstPressedKeyIndex == id) keyboard.firstPressedKeyIndex = -1
        }

        onSwipe = { direction ->
            setPressedState(true)
            showPopupPreview(direction)
        }

        onSlide = slide@{ delta, _, _ ->
            if (isSlideCursor) {
                when {
                    delta > 0 -> keyboardActionListener.onAction(theme.resolveAction("Right"))
                    delta < 0 -> keyboardActionListener.onAction(theme.resolveAction("Left"))
                }
            } else if (isSlideDelete) {
                val ic = service.currentInputConnection
                if (ic == null || ic !== slideConnection || slideEditor == null || service.currentInputEditorInfo !== slideEditor) {
                    slideConnection = null
                    slideEditor = null
                    deletedTextBuffer.clear()
                    return@slide
                }
                when {
                    delta < 0 -> {
                        val beforeText = ic.getTextBeforeCursor(1, 0) ?: ""
                        if (beforeText.isNotEmpty()) {
                            deletedTextBuffer.addFirst(beforeText.toString())
                            ic.deleteSurroundingText(1, 0)
                        }
                    }

                    delta > 0 -> {
                        if (deletedTextBuffer.isNotEmpty()) {
                            ic.commitText(deletedTextBuffer.removeFirst(), 1)
                        }
                    }
                }
            }
        }

        onLongClick = longPress@{
            if (showClearOnHold) {
                dismissPopupPreview()
                clearActionOpen = popup.showClearField(bounds)
                if (!clearActionOpen) setPressedState(false)
                return@longPress
            }
            val spaceAction = if (isSpace) VoiceOptions.spaceAction(context) else SpaceAction.OFF
            if (spaceAction != SpaceAction.OFF) {
                setPressedState(false)
                dismissPopupPreview()
                if (keyboard.firstPressedKeyIndex == id) keyboard.firstPressedKeyIndex = -1
                val hold = spaceAction == SpaceAction.HOLD
                val opened = service.openSpaceVoice(hold)
                holdingSpaceVoice = hold && opened
                return@longPress
            }
            if (key.popup.isNotEmpty()) {
                dismissPopupPreview()
                showPopupKeyboard()
            } else if (hasLongPress) {
                key.getAction(KeyBehavior.LONG_CLICK)?.let {
                    processKeyAction(it, KeyBehavior.LONG_CLICK)
                    setPressedState(false)
                    dismissPopupPreview()
                }
            }
        }

        onMove = { x, y, isLongPress ->
            if (clearActionOpen) {
                getLocationInWindow(cachedLocation)
                popup.focusClearField(cachedLocation[0] + x, cachedLocation[1] + y)
            } else if (isLongPress && hasPopup) {
                popup.listener.onPopupAction(PopupAction.ChangeFocusAction(id, x, y))
            }
        }

        onCancel = {
            if (clearActionOpen) {
                clearActionOpen = false
                popup.dismissClearField()
                if (keyboard.firstPressedKeyIndex == id) keyboard.firstPressedKeyIndex = -1
            }
            if (holdingSpaceVoice) {
                holdingSpaceVoice = false
                if (keyboard.firstPressedKeyIndex == id) keyboard.firstPressedKeyIndex = -1
                service.releaseSpaceVoice(canceled = true)
            }
            deletedTextBuffer.clear()
            slideConnection = null
            slideEditor = null
            setPressedState(false)
            dismissPopupPreview()
        }
    }

    private fun accessibleLabel(): String {
        val action = key.getAction(KeyBehavior.CLICK)
        val localized = UiLanguage.contextFor(context)
        return when {
            action?.command == "unified_voice" -> localized.getString(R.string.unified_voice_button)
            action?.command == "unified_language" -> localized.getString(R.string.unified_key_switch)
            action?.code == KeyEvent.KEYCODE_DEL -> localized.getString(R.string.unified_key_backspace)
            action?.code == KeyEvent.KEYCODE_SPACE -> localized.getString(R.string.unified_key_space)
            action?.code == KeyEvent.KEYCODE_ENTER -> key.enterCaption(keyboardView.labelEnter, service.chineseInterface)
                .let { if (it == "↵") UiLanguage.text(context, "回车", "Enter") else it }
            action?.isModifierKey == true -> localized.getString(R.string.unified_key_caps)
            else -> key.getLabel()
        }
    }

    override fun onInitializeAccessibilityNodeInfo(info: AccessibilityNodeInfo) {
        super.onInitializeAccessibilityNodeInfo(info)
        info.className = "android.widget.Button"
        info.text = accessibleLabel()
        info.isClickable = key.getAction(KeyBehavior.CLICK) != null
        val voiceSpace = isSpace && VoiceOptions.spaceAction(context) != SpaceAction.OFF
        info.isLongClickable = voiceSpace || key.hasAction(KeyBehavior.LONG_CLICK) || hasPopup
        if (info.isClickable) info.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_CLICK)
        if (voiceSpace) {
            info.addAction(AccessibilityNodeInfo.AccessibilityAction(
                AccessibilityNodeInfo.ACTION_LONG_CLICK,
                UiLanguage.contextFor(context).getString(R.string.unified_short_dictation),
            ))
        } else if (info.isLongClickable) info.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_LONG_CLICK)
    }

    override fun performAccessibilityAction(action: Int, arguments: Bundle?): Boolean {
        if (isEnabled && action == AccessibilityNodeInfo.ACTION_CLICK) {
            val keyAction = key.getAction(KeyBehavior.CLICK) ?: return false
            keyboardActionListener.onPress(keyAction.code)
            processKeyAction(keyAction, KeyBehavior.CLICK)
            sendAccessibilityEvent(android.view.accessibility.AccessibilityEvent.TYPE_VIEW_CLICKED)
            return true
        }
        if (isEnabled && action == AccessibilityNodeInfo.ACTION_LONG_CLICK) {
            if (isSpace && VoiceOptions.spaceAction(context) != SpaceAction.OFF) {
                return service.openSpaceVoice(hold = false)
            }
            if (key.hasAction(KeyBehavior.LONG_CLICK) || hasPopup) return performLongClick()
        }
        return super.performAccessibilityAction(action, arguments)
    }

    fun setPressedState(pressed: Boolean) {
        if (keyPressed != pressed) {
            keyPressed = pressed
            if (pressed) {
                key.onPressed()
            } else {
                key.onReleased()
            }
            invalidate()
        }
    }

    private fun processKeyAction(action: KeyAction, behavior: KeyBehavior) {

        if (action.isModifierKey) {
            keyboard.clickModifierKey(
                action.isShiftLock xor (behavior == KeyBehavior.LONG_CLICK),
                action.modifierKeyOnMask,
            )
            keyboardView.invalidateAllKeys()
            return
        }

        val mark = if (behavior == KeyBehavior.CLICK && action === key.click &&
            action.command.isEmpty() && action.commit.isEmpty() &&
            (action.code == KeyEvent.KEYCODE_COMMA || action.code == KeyEvent.KEYCODE_PERIOD || action.code == KeyEvent.KEYCODE_SLASH)
        ) {
            KeyboardSurface.literalMark(key.getLabel(), keyboard.modifier != 0 || action.modifier != 0)
        } else null
        if (mark != null) {
            // Finish the pending Chinese word first. A standalone full-width mark must not open a menu.
            service.afterComposition { service.commitText(mark) }
        } else {
            keyboardActionListener.onAction(action)
        }

        val hookArrow = if (keyboardView.hookShiftArrow) {
            when (action.code) {
                in KeyEvent.KEYCODE_DPAD_UP..KeyEvent.KEYCODE_DPAD_RIGHT -> true
                KeyEvent.KEYCODE_MOVE_HOME, KeyEvent.KEYCODE_MOVE_END -> true
                else -> false
            }
        } else {
            false
        }

        if (!hookArrow) {
            if (keyboard.refreshModifier()) {
                keyboardView.invalidateAllKeys()
            }
        }
    }

    private fun showPopupKeyboard() {
        val popupKeys = key.popup
        if (popupKeys.isEmpty()) return

        popup.listener.onPopupAction(
            PopupAction.ShowKeyboardAction(id, popupKeys, bounds),
        )
    }

    private fun showPopupPreview(behavior: KeyBehavior = KeyBehavior.CLICK) {
        // The preview window can only show a single glyph, never half an action label.
        if (!keyboardView.popupOnKeyPress || key.code == KeyEvent.KEYCODE_ENTER) return
        val mark = if (behavior == KeyBehavior.CLICK) KeyboardSurface.literalMark(key.getLabel(), keyboard.modifier != 0) else null
        (mark ?: key.getPreviewText(behavior)).takeIf { it.isNotEmpty() }?.let { previewText ->
            val context = if (previewText.isIconFont) {
                previewText
            } else {
                String(Character.toChars(previewText.codePointAt(0)))
            }
            popup.listener.onPopupAction(PopupAction.PreviewAction(id, context, bounds))
        }
    }

    private fun dismissPopupPreview() {
        popup.listener.onPopupAction(
            PopupAction.DismissAction(id),
        )
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val totalWidth = key.width + key.extraWidthLeft + key.extraWidthRight
        val desiredWidth = totalWidth + paddingLeft + paddingRight
        val desiredHeight = key.height + paddingTop + paddingBottom

        setMeasuredDimension(
            resolveSize(desiredWidth, widthMeasureSpec),
            resolveSize(desiredHeight, heightMeasureSpec),
        )
    }

    override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
        super.onLayout(changed, left, top, right, bottom)
        boundsValid = false
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        drawBackground(canvas, key)

        val label = key.getLabel().let {
            when {
                isSpace && it == "空格" -> if (service.chineseInterface) "空格" else "Space"
                isSpace && service.englishSpaceLabel -> "English"
                isSpace -> if (service.chineseInterface) "中文" else "Chinese"
                it == "enter_labels" || key.code == KeyEvent.KEYCODE_ENTER &&
                    (it == "Enter" || it == "回车" || it == "↵" || it == "↩") ->
                    key.enterCaption(keyboardView.labelEnter, service.chineseInterface)
                else -> when (it) {
                    "中/英" -> if (service.chineseInterface) it else "ZH/EN"
                    "退格" -> if (service.chineseInterface && keyboardView.showShortcutLabels) it else "⌫"
                    "Shift" -> if (keyboardView.showShortcutLabels) it else "⇧"
                    "返回" -> if (key.getAction(KeyBehavior.CLICK)?.select == ".default") "ABC" else it
                    else -> it
                }
            }
        }

        if (label.isNotEmpty()) {
            drawLabel(canvas, label)
        }

        val symbol = if (service.chineseInterface) key.symbolLabel else when (val caption = key.symbolLabel) {
            "中文" -> "ZH"
            "英文" -> "EN"
            "符号" -> "Sym"
            "剪切" -> "Cut"
            "复制" -> "Copy"
            "粘贴" -> "Paste"
            "剪贴" -> "Clips"
            "全选" -> "All"
            "菜单" -> "Menu"
            else -> caption
        }
        // Only filter secondary labels. Never hide the sole visible legend
        // on a custom key or alter its action or accessibility description.
        val showLegends = !isSpace && (keyboardView.showKeyLegends || label.isEmpty())
        val verbose = keyboardView.showShortcutLabels || label.isEmpty()
        if (symbol.isNotEmpty() && showLegends && (verbose || !symbol.any(Char::isLetter))) {
            drawSymbol(canvas, symbol)
        }

        val hint = key.hint
        if (hint.isNotEmpty() && showLegends && (verbose || !hint.any(Char::isLetter))) {
            drawSymbol(canvas, hint, isTop = false)
        }
    }

    private fun drawBackground(canvas: Canvas, k: Key) {
        val bg = k.getBackgroundDrawable() ?: return

        if (bg is GradientDrawable) {
            k.roundCorner.takeIf { it > 0f }?.let { bg.cornerRadius = dp(it) }
            k.keyBorder.takeIf { it > 0 }?.let { bg.setStroke(dp(it), k.getBorderColor()) }
        }

        bg.setBounds(
            paddingLeft,
            paddingTop,
            width - paddingRight,
            height - paddingBottom,
        )
        bg.draw(canvas)
    }

    private var shortcutRes = 0
    private var shortcutIcon: android.graphics.drawable.Drawable? = null
    private var shortcutColor: Int? = null

    private fun drawShortcut(canvas: Canvas, label: String, color: Int): Boolean {
        val res = when (label) {
            "⌫" -> if (isBackspace) R.drawable.su_delete else return false
            "⇧" -> if (key.code == KeyEvent.KEYCODE_SHIFT_LEFT || key.code == KeyEvent.KEYCODE_SHIFT_RIGHT)
                R.drawable.su_arrow_big_up else return false
            "↵" -> if (key.code == KeyEvent.KEYCODE_ENTER) R.drawable.su_corner_down_left else return false
            else -> return false
        }
        if (res != shortcutRes) {
            shortcutIcon = context.getDrawable(res)?.mutate() ?: return false
            shortcutRes = res
            shortcutColor = null
        }
        val icon = shortcutIcon ?: return false
        val w = width - paddingLeft - paddingRight
        val h = height - paddingTop - paddingBottom
        val side = minOf(dp(25f), h * .62f, w * .76f).toInt()
        if (side <= 0) return false
        val x = paddingLeft + (w - side) / 2 + sp(key.keyTextOffsetX).toInt()
        val y = paddingTop + (h - side) / 2 + sp(key.keyTextOffsetY).toInt()
        if (shortcutColor != color) {
            shortcutColor = color
            icon.setTint(color)
        }
        icon.setBounds(x, y, x + side, y + side)
        icon.draw(canvas)
        return true
    }

    private fun drawLabel(canvas: Canvas, label: String) {
        val textColor = key.getTextColor()
        if (drawShortcut(canvas, label, textColor)) return
        val textSize = sp(key.keyTextSize.takeIf { it > 0 } ?: if (label.length > 1 && !label.isIconFont) keyboardView.keyLongTextSize else keyboardView.keyTextSize)

        if (label.isIconFont) {
            drawIcon(canvas, label, textSize.toInt(), textColor, key.keyTextOffsetX, key.keyTextOffsetY)
        } else {
            textPaint.apply {
                color = textColor
                this.textSize = textSize
                typeface = theme.fonts.key
                clearShadowLayer()
            }

            val centerX = (width - paddingLeft - paddingRight) / 2f + paddingLeft
            val centerY = (height - paddingTop - paddingBottom) / 2f + paddingTop
            val available = (width - paddingLeft - paddingRight) * .88f
            val shown = if (label.length > 1 && key.code == KeyEvent.KEYCODE_ENTER) {
                glyph.fitAction(label, textPaint, available, sp(10f))
            } else {
                if (label.length > 1 && available > 0f) {
                    val measured = textPaint.measureText(label)
                    if (measured > available) textPaint.textSize *= available / measured
                }
                label
            }
            if ((label == "↵" || KeyboardSurface.optical(label)) && glyph.draw(
                    canvas, label, textPaint, centerX, centerY,
                    minOf(dp(25f), (height - paddingTop - paddingBottom) * .60f, available),
                )
            ) return
            val fontMetrics = textPaint.fontMetrics
            val adjustmentY = -(fontMetrics.ascent + fontMetrics.descent) / 2f

            canvas.drawText(shown, centerX + sp(key.keyTextOffsetX), centerY + adjustmentY + sp(key.keyTextOffsetY), textPaint)
        }
    }

    private fun drawIcon(
        canvas: Canvas,
        iconName: String,
        size: Int,
        color: Int,
        offsetX: Float = 0f,
        offsetY: Float = 0f,
        isTop: Boolean? = null,
    ) {
        val halfSize = size / 2

        val cmdName = iconName.toIconName()
        val icon = if (cachedIconName == cmdName) {
            cachedIcon!!
        } else {
            IconicsDrawable(context, cmdName).apply {
                sizeDp = size
            }.also {
                cachedIcon = it
                cachedIconName = cmdName
            }
        }

        icon.colorFilter = PorterDuffColorFilter(color, PorterDuff.Mode.SRC_IN)

        val centerX = (width - paddingLeft - paddingRight) / 2f + paddingLeft + sp(offsetX)

        val centerY = when (isTop) {
            true -> paddingTop + halfSize + sp(offsetY)
            false -> height - paddingBottom - size + sp(offsetY)
            null -> (height - paddingTop - paddingBottom) / 2f + paddingTop + sp(offsetY)
        }

        icon.setBounds(
            (centerX - halfSize).toInt(),
            (centerY - halfSize).toInt(),
            (centerX + halfSize).toInt(),
            (centerY + halfSize).toInt(),
        )
        icon.draw(canvas)
    }

    private fun drawSymbol(canvas: Canvas, text: String, isTop: Boolean = true) {
        if (isTop && keyboardView.hideKeySymbol) return
        if (!isTop && keyboardView.hideKeyHint) return

        val textColor = key.getSymbolColor()
        val textSize = sp(key.symbolTextSize.takeIf { it > 0f } ?: keyboardView.symbolTextSize)
        val offsetX = if (isTop) key.keySymbolOffsetX else key.keyHintOffsetX
        val offsetY = if (isTop) key.keySymbolOffsetY else key.keyHintOffsetY

        if (text.isIconFont) {
            drawIcon(canvas, text, textSize.toInt(), textColor, offsetX, offsetY, isTop)
        } else {
            symbolPaint.apply {
                color = textColor
                this.textSize = textSize
                typeface = theme.fonts.symbol
            }

            val lines = text.split("\n")
            val fontMetrics = symbolPaint.fontMetrics
            val lineHeight = fontMetrics.descent - fontMetrics.ascent
            val totalHeight = lineHeight * lines.size

            val centerX = (width - paddingLeft - paddingRight) / 2f + paddingLeft + sp(offsetX)
            val startY = if (isTop) {
                paddingTop - fontMetrics.top + sp(offsetY) - (totalHeight - lineHeight) / 2
            } else {
                height - paddingBottom - fontMetrics.bottom + sp(offsetY) - (totalHeight - lineHeight) / 2
            }

            for (i in lines.indices) {
                val lineY = startY + lineHeight * i
                canvas.drawText(lines[i], centerX, lineY, symbolPaint)
            }
        }
    }
}
