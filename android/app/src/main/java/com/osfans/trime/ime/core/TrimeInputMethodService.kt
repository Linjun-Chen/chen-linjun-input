/*
 * SPDX-FileCopyrightText: 2015 - 2025 Rime community
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.osfans.trime.ime.core

import android.annotation.SuppressLint
import com.osfans.trime.unified.EnglishCorrection
import com.osfans.trime.unified.EnglishTapSpacing
import com.osfans.trime.unified.EnglishContinuation
import com.osfans.trime.unified.InputOptions
import com.osfans.trime.unified.ImeDiagnostics
import com.osfans.trime.unified.UiLanguage
import android.app.Dialog
import android.content.IntentFilter
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.graphics.RectF
import android.inputmethodservice.InputMethodService
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.text.InputType
import android.view.InputDevice
import android.view.KeyCharacterMap
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.view.WindowManager
import android.view.inputmethod.CursorAnchorInfo
import android.view.inputmethod.EditorInfo
import com.osfans.trime.unified.TranslationSource
import android.view.inputmethod.ExtractedTextRequest
import android.view.inputmethod.InlineSuggestionsRequest
import android.view.inputmethod.InlineSuggestionsResponse
import android.widget.FrameLayout
import android.widget.Toast
import androidx.annotation.Keep
import androidx.annotation.RequiresApi
import androidx.core.content.ContextCompat
import androidx.core.view.updateLayoutParams
import androidx.lifecycle.lifecycleScope
import com.osfans.trime.core.KeyModifiers
import com.osfans.trime.core.KeyValue
import com.osfans.trime.core.RimeApi
import com.osfans.trime.core.RimeKeyMapping
import com.osfans.trime.core.RimeMessage
import com.osfans.trime.daemon.RimeDaemon
import com.osfans.trime.daemon.RimeSession
import com.osfans.trime.data.prefs.AppPrefs
import com.osfans.trime.data.prefs.PreferenceDelegate
import com.osfans.trime.data.prefs.PreferenceDelegateProvider
import com.osfans.trime.data.theme.ColorManager
import com.osfans.trime.data.theme.ThemeManager
import com.osfans.trime.data.theme.ThemeScope
import com.osfans.trime.ime.composition.CandidatesView
import com.osfans.trime.ime.keyboard.InputFeedbackManager
import com.osfans.trime.receiver.RimeIntentReceiver
import com.osfans.trime.unified.FieldClearUndo
import com.osfans.trime.unified.InlineDraftPad
import com.osfans.trime.unified.PracticeDraft
import com.osfans.trime.unified.PrivacyControls
import com.osfans.trime.unified.afterComposition
import com.osfans.trime.util.any
import com.osfans.trime.util.findSectionFrom
import com.osfans.trime.util.forceShowSelf
import com.osfans.trime.util.monitorCursorAnchor
import com.osfans.trime.util.styledFloat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.consumeEach
import kotlinx.coroutines.launch
import splitties.systemservices.clipboardManager
import splitties.systemservices.inputMethodManager
import timber.log.Timber

/** [輸入法][InputMethodService]主程序  */

open class TrimeInputMethodService : LifecycleInputMethodService() {
    private lateinit var rime: RimeSession
    private val jobs = Channel<Job>(capacity = Channel.UNLIMITED)

    private val prefs = AppPrefs.defaultInstance()
    private lateinit var decorView: View
    private lateinit var contentView: FrameLayout
    private lateinit var lastKnownConfig: Configuration
    private var inputView: InputView? = null
    private var candidatesView: CandidatesView? = null
    private val navBarManager = NavigationBarManager()
    private val inputDeviceManager = InputDeviceManager { useVirtualKeyboard, useCandidatesView ->
        postRimeJob {
            setCandidatePagingMode(useCandidatesView)
        }
        currentInputConnection?.monitorCursorAnchor(useCandidatesView)
        val scope = themeScope ?: return@InputDeviceManager
        window.window?.let {
            navBarManager.evaluate(it, useVirtualKeyboard, scope.colors)
        }
    }
    private val rimeIntentReceiver = RimeIntentReceiver()

    private var englishAnchor = EnglishTapSpacing.NONE
    private var englishAnchorGenerated = false
    private var englishConnection: java.lang.ref.WeakReference<android.view.inputmethod.InputConnection>? = null

    private fun clearEnglishAnchor() {
        englishAnchor = EnglishTapSpacing.NONE
        englishAnchorGenerated = false
        englishConnection = null
    }

    private var lastCommittedText: String = ""

    private var composingText: String = ""
    private val fieldClear = FieldClearUndo()

    private var cursorUpdateIndex = 0

    private val recreateInputViewPrefs: Array<PreferenceDelegate<*>> = arrayOf(
        prefs.keyboard.expandKeypressArea,
        prefs.keyboard.heightScale,
        prefs.keyboard.candidateFontScale,
        prefs.keyboard.hideKeySymbol,
        prefs.keyboard.hideKeyHint,
        prefs.keyboard.hideInputBar,
        prefs.advanced.ignoreSystemGestureInsets,
    )

    private val themeScope: ThemeScope?
        get() = ColorManager.currentScope()

    @Keep
    private val recreateInputViewListener =
        PreferenceDelegate.OnChangeListener<Any> { _, _ ->
            themeScope?.let { replaceInputView(it) }
        }

    @Keep
    private val recreateCandidatesViewListener =
        PreferenceDelegateProvider.OnChangeListener {
            themeScope?.let { replaceCandidateView(it) }
        }

    @Keep
    private val onThemeChangeListener =
        ThemeManager.OnThemeChangeListener {
            themeScope?.let { replaceInputViews(it) }
        }

    @Keep
    private val onColorChangeListener =
        ColorManager.OnColorChangeListener {
            ContextCompat.getMainExecutor(this).execute {
                // A scheme-only change restyles the tree in place; theme
                // switches rebuild it through onThemeChangeListener.
                val scope = themeScope ?: return@execute
                inputView?.refreshColors()
                candidatesView?.refreshColors()
                window.window?.let {
                    navBarManager.evaluate(it, inputDeviceManager.useVirtualKeyboard, scope.colors)
                }
            }
        }

    private fun postJob(
        scope: CoroutineScope,
        block: suspend () -> Unit,
    ): Job {
        val job = scope.launch(start = CoroutineStart.LAZY) { block() }
        jobs.trySend(job)
        return job
    }

    /**
     * Post a rime operation to [jobs] to be executed
     *
     * Unlike `rime.runOnReady` or `rime.launchOnReady` where
     * subsequent operations can start if the prior operation is not finished (suspended),
     * [postRimeJob] ensures that operations are executed sequentially.
     */
    fun postRimeJob(block: suspend RimeApi.() -> Unit) = postJob(rime.lifecycleScope) { rime.runOnReady(block) }

    private suspend fun updateRimeOption(api: RimeApi) {
        try {
            api.setRuntimeOption("soft_cursor", prefs.keyboard.useSoftCursor.getValue()) // 軟光標
        } catch (e: Exception) {
            Timber.e(e)
        }
    }

    private fun registerReceiver() {
        val intentFilter =
            IntentFilter().apply {
                addAction(RimeIntentReceiver.ACTION_DEPLOY)
                addAction(RimeIntentReceiver.ACTION_SYNC_USER_DATA)
            }
        ContextCompat.registerReceiver(
            this,
            rimeIntentReceiver,
            intentFilter,
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
    }

    override fun onCreate() {
        rime = RimeDaemon.createSession(javaClass.name)
        lifecycleScope.launch {
            jobs.consumeEach { it.join() }
        }
        lifecycleScope.launch {
            rime.run { messageFlow }.collect {
                handleRimeMessage(it)
            }
        }
        recreateInputViewPrefs.forEach {
            it.registerOnChangeListener(recreateInputViewListener)
        }
        prefs.candidates.registerOnChangeListener(recreateCandidatesViewListener)
        InputFeedbackManager.init(this)
        registerReceiver()
        super.onCreate()
        Timber.d("onCreate")
        decorView = window.window!!.decorView
        contentView = decorView.findViewById(android.R.id.content)
        lastKnownConfig = Configuration(resources.configuration)
        lifecycleScope.launch {
            rime.runOnReady {
                ThemeManager.init(resources.configuration)
                ThemeManager.addOnChangedListener(onThemeChangeListener)
                ColorManager.addOnChangedListener(onColorChangeListener)
                // Reuse the service's Rime session and install the actual input views once.
                val scope = themeScope
                if (scope != null && inputView == null &&
                    contentView.findViewById<FrameLayout>(android.R.id.inputArea) != null
                ) {
                    replaceInputViews(scope)
                    if (isInputViewShown && inputDeviceManager.useVirtualKeyboard) {
                        currentInputEditorInfo?.let { inputView?.startInput(it) }
                    }
                }
            }
        }
    }

    private fun handleRimeMessage(it: RimeMessage<*>) {
        if (drainingDraft != null && (it is RimeMessage.CommitTextMessage ||
                it is RimeMessage.KeyMessage || it is RimeMessage.InlinePreeditMessage)) return
        when (it) {
            is RimeMessage.CommitTextMessage -> {
                if (!it.data.text.isNullOrEmpty()) {
                    writeCommit(it.data.text, it.trace, it.englishPick, it.englishGenerated, fromKeyboard = true, correction = it.correction)
                }
            }

            is RimeMessage.InlinePreeditMessage -> {
                updateComposingText(it.data)
            }

            is RimeMessage.SchemaMessage -> clearEnglishAnchor()
            is RimeMessage.OptionMessage -> if (it.data.option == "ascii_mode") clearEnglishAnchor()
            is RimeMessage.StatusMessage -> if (it.data.schemaId != "melt_eng" || it.data.isAsciiMode) clearEnglishAnchor()

            is RimeMessage.KeyMessage ->
                it.data.let msg@{
                    if (!it.modifiers.release) clearEnglishAnchor()
                    if (it.isVirtual) {
                        when (it.value.value) {
                            RimeKeyMapping.RimeKey_Return ->
                                if (it.modifiers.isReturnChord()) {
                                    sendDownUpKeyEvent(
                                        it.value.keyCode,
                                        it.modifiers.metaState or meta(
                                            alt = it.modifiers.alt,
                                            shift = it.modifiers.shift,
                                            ctrl = it.modifiers.ctrl,
                                            meta = it.modifiers.meta,
                                        ),
                                    )
                                } else {
                                    handleReturnKey()
                                }

                            else -> {
                                val keyCode = it.value.keyCode
                                if (keyCode != KeyEvent.KEYCODE_UNKNOWN) {
                                    // recognized keyCode
                                    sendDownUpKeyEvent(
                                        keyCode,
                                        it.modifiers.metaState or meta(
                                            alt = it.modifiers.alt,
                                            shift = it.modifiers.shift,
                                            ctrl = it.modifiers.ctrl,
                                            meta = it.modifiers.meta,
                                        ),
                                    )
                                    if (it.modifiers.ctrl && keyCode == KeyEvent.KEYCODE_C) clearTextSelection()
                                } else {
                                    if (it.value.value > 0) {
                                        runCatching {
                                            commitText(Character.toString(it.value.value))
                                        }.getOrElse { t -> Timber.w(t, "Unhandled Virtual KeyEvent") }
                                    } else {
                                        Timber.w("Unhandled Virtual KeyEvent")
                                    }
                                }
                            }
                        }
                    } else {
                        val keyCode = it.value.keyCode
                        if (keyCode != KeyEvent.KEYCODE_UNKNOWN) {
                            // recognized keyCode
                            val eventTime = SystemClock.uptimeMillis()
                            if (it.modifiers.release) {
                                sendUpKeyEvent(eventTime, keyCode, it.modifiers.metaState)
                            } else {
                                sendDownKeyEvent(eventTime, keyCode, it.modifiers.metaState)
                            }
                        } else {
                            if (!it.modifiers.release && it.value.value > 0) {
                                runCatching {
                                    commitText(Character.toString(it.value.value))
                                }.getOrElse { t -> Timber.w(t, "Unhandled Rime KeyEvent") }
                            } else {
                                Timber.w("Unhandled Rime KeyEvent")
                            }
                        }
                    }
                }

            is RimeMessage.DeployMessage -> {
                if (it.data == RimeMessage.DeployMessage.State.Success) {
                    lifecycleScope.launch { ThemeManager.refreshAfterDeployment() }
                }
            }

            else -> {}
        }
    }

    val dictationTaps = com.osfans.trime.unified.DictationTaps()
    private val inlineVoice by lazy {
        com.osfans.trime.unified.InlineVoice(this, { inputView?.setDictationActions(it) },
            { composingText.isNotEmpty() || rime.run { statusCached.isComposing } })
    }
    private var consumedVoiceBack = false

    internal var chineseInterface = false
        private set

    // Only the keyboard talks to this local connection. InlineVoice keeps
    // the original binding and revalidates it after removing the draft.
    private var draftPad: InlineDraftPad? = null
    private var finishingDraft = false
    private var drainingDraft: InlineDraftPad? = null

    override fun getCurrentInputConnection(): android.view.inputmethod.InputConnection? =
        draftPad?.connection ?: super.getCurrentInputConnection()

    fun showDictationEditor(pad: InlineDraftPad): Boolean {
        val keyboard = inputView ?: return false
        if (draftPad != null || composingText.isNotEmpty() || rime.run { statusCached.isComposing }) return false
        forgetFieldClear()
        clearEnglishAnchor()
        lastCommittedText = ""
        keyboard.chineseCommitted("")
        PrivacyControls.editingDraft = true
        draftPad = pad
        postRimeJob {
            setRuntimeOption("_suishen_reading_practice", false)
            setRuntimeOption("_suishen_private", true)
        }
        keyboard.setDraftEditor(pad.view)
        keyboard.setDictationActions(pad.actions)
        keyboard.updateEnterKeyLabel(EditorInfo().apply {
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
            imeOptions = EditorInfo.IME_ACTION_NONE
        })
        pad.focus()
        return true
    }

    // Let preceding keystrokes reach the draft before reading it. A pending
    // composition needs a choice, never send unfinished pinyin to the host.
    fun finishDictationEditor(pad: InlineDraftPad, ready: Runnable) {
        if (pad !== draftPad || finishingDraft) return
        finishingDraft = true
        postRimeJob {
            pad.view.post {
                if (draftPad !== pad) return@post
                finishingDraft = false
                if (composingText.isNotEmpty() || rime.run { statusCached.isComposing }) {
                    pad.waitForCandidate()
                } else ready.run()
            }
        }
    }

    fun hideDictationEditor(pad: InlineDraftPad) {
        if (draftPad !== pad) return
        // Discard late key events from this pad when its host is hidden/replaced.
        drainingDraft = pad
        pad.connection.finishComposingText()
        inputView?.setDraftEditor(null)
        inputView?.setDictationActions(null)
        draftPad = null
        finishingDraft = false
        composingText = ""
        lastCommittedText = ""
        clearEnglishAnchor()
        inputView?.chineseCommitted("")
        PrivacyControls.editingDraft = false
        val editor = currentInputEditorInfo
        editor?.let { inputView?.updateEnterKeyLabel(it) }
        val block = editor == null || PrivacyControls.literalOnly(
            editor.inputType, editor.imeOptions, PrivacyControls.blocksHistory,
        )
        val allowReadings = editor != null && PrivacyControls.practiceReadings(
            editor.packageName == packageName, editor.privateImeOptions,
            editor.inputType, editor.imeOptions, PrivacyControls.blocksHistory,
        )
        postRimeJob {
            clearComposition()
            setRuntimeOption("_suishen_private", block)
            setRuntimeOption("_suishen_reading_practice", allowReadings)
            android.os.Handler(mainLooper).post { if (drainingDraft === pad) drainingDraft = null }
        }
    }

    internal fun openPracticeDraft(wanted: Int): Boolean {
        val keyboard = inputView ?: return false
        val editor = currentInputEditorInfo ?: return false
        if (!isInputViewShown || !keyboard.isShown || draftPad != null ||
            composingText.isNotEmpty() || rime.run { statusCached.isComposing }) return false
        if (!PracticeDraft.accepts(
                editor.packageName == packageName, android.os.Process.myUid(),
                currentInputBinding?.uid ?: return false, editor.privateImeOptions,
                editor.inputType, editor.imeOptions, editor.fieldId, wanted, PrivacyControls.enabled,
            )) return false
        return inlineVoice.openPracticeDraft(keyboard, keyboard.keyboardView.height)
    }

    fun openUnifiedVoice() {
        if (draftPad != null) return
        val keyboard = inputView ?: return
        inlineVoice.open(keyboard, keyboard.keyboardView.height)
    }

    fun openSpaceVoice(hold: Boolean): Boolean {
        if (draftPad != null) return false
        val keyboard = inputView ?: return false
        return inlineVoice.openShort(keyboard, keyboard.keyboardView.height, hold)
    }

    fun releaseSpaceVoice(canceled: Boolean) = inlineVoice.releaseSpace(canceled)

    internal fun allowsFieldClear(): Boolean {
        if (draftPad != null) return false
        val editor = currentInputEditorInfo ?: return false
        return currentInputConnection != null && editor.inputType != InputType.TYPE_NULL &&
            editor.imeOptions and EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING == 0 &&
            !PrivacyControls.blocksHistory && !PrivacyControls.password(editor)
    }

    internal fun canUndoFieldClear() = allowsFieldClear() && fieldClear.available(currentInputConnection)

    internal fun clearCurrentField(done: () -> Unit = {}) {
        if (!allowsFieldClear()) return
        afterComposition { connection ->
            if (!allowsFieldClear()) return@afterComposition
            if (fieldClear.clear(connection)) {
                inputView?.setFieldUndo(true)
            } else {
                fieldEditMessage("此输入框为空或不支持清空。", "This field is empty or does not support clearing.")
            }
            done()
        }
    }

    internal fun undoFieldClear() {
        if (!canUndoFieldClear()) return
        val connection = currentInputConnection ?: return
        if (!fieldClear.restore(connection)) {
            fieldEditMessage("输入框已变化，无法撤销清空。", "The field has changed. Undo clear is unavailable.")
        }
        forgetFieldClear()
    }

    private fun fieldEditMessage(chinese: String, english: String) {
        Toast.makeText(this, UiLanguage.text(this, chinese, english), Toast.LENGTH_SHORT).show()
    }

    private fun forgetFieldClear() {
        fieldClear.forget()
        inputView?.setFieldUndo(false)
    }

    private fun replaceInputView(scope: ThemeScope): InputView {
        inlineVoice.editorHidden()
        chineseInterface = UiLanguage.usesChinese(this)
        val newInputView = InputView(this, rime, scope)
        setInputView(newInputView)
        inputDeviceManager.setInputView(newInputView)
        inputView = newInputView
        if (isInputViewShown) {
            inlineVoice.editorVisible(newInputView, newInputView.keyboardView.height)
            watchDiagnosticFrame()
        }
        return newInputView
    }

    private fun replaceCandidateView(scope: ThemeScope): CandidatesView {
        val newCandidatesView = CandidatesView(this, rime, scope)
        contentView.removeView(candidatesView)
        contentView.addView(newCandidatesView)
        inputDeviceManager.setCandidatesView(newCandidatesView)
        candidatesView = newCandidatesView
        if (decorLocationUpdated) {
            candidatesView?.updateCursorAnchor(anchorPosition, contentSize)
        } else {
            candidatesView?.updateCursorAnchor(contentSize)
        }
        return newCandidatesView
    }

    private fun replaceInputViews(scope: ThemeScope) {
        navBarManager.evaluate(window.window!!, inputDeviceManager.useVirtualKeyboard, scope.colors)
        replaceInputView(scope)
        replaceCandidateView(scope)
        currentInputEditorInfo?.let { inputView?.updateEnterKeyLabel(it) }
    }

    override fun onDestroy() {
        PracticeDraft.unbind(this)
        com.osfans.trime.unified.choice.LocalChoice.leaveEditor()
        ImeDiagnostics.hide()
        inlineVoice.dispose()
        InputFeedbackManager.destroy()
        inputView = null
        recreateInputViewPrefs.forEach {
            it.unregisterOnChangeListener(recreateInputViewListener)
        }
        prefs.candidates.unregisterOnChangeListener(recreateCandidatesViewListener)
        ThemeManager.removeOnChangedListener(onThemeChangeListener)
        ColorManager.removeOnChangedListener(onColorChangeListener)
        super.onDestroy()
        unregisterReceiver(rimeIntentReceiver)
        RimeDaemon.destroySession(javaClass.name)
    }

    internal fun handleReturnKey() {
        draftPad?.let { it.connection.commitText("\n", 1); return }
        val info = currentInputEditorInfo
        val action = EditorEnterAction.resolve(info.inputType, info.imeOptions, info.actionId, info.actionLabel)
        if (action == null) {
            sendDownUpKeyEvents(KeyEvent.KEYCODE_ENTER)
        } else {
            currentInputConnection?.performEditorAction(action)
        }
    }

    /**
     * https://github.com/fcitx5-android/fcitx5-android/blob/fe3a618c8fd18842305d2f8ec2880fcc67ec1679/app/src/main/java/org/fcitx/fcitx5/android/input/FcitxInputMethodService.kt#L523-#L547
     */
    override fun onConfigurationChanged(newConfig: Configuration) {
        inlineVoice.editorHidden()
        postRimeJob { clearComposition() }
        val keyboardUiModeMask = ActivityInfo.CONFIG_KEYBOARD or
            ActivityInfo.CONFIG_KEYBOARD_HIDDEN or
            ActivityInfo.CONFIG_UI_MODE
        val diff = lastKnownConfig.diff(newConfig)
        Timber.d("onConfigurationChanged diff=$diff")
        if (diff and keyboardUiModeMask != diff) {
            super.onConfigurationChanged(newConfig)
        }
        lastKnownConfig.setTo(newConfig)
    }

    private val contentSize = floatArrayOf(0f, 0f)
    private val decorLocation = floatArrayOf(0f, 0f)
    private val decorLocationInt = intArrayOf(0, 0)
    private var decorLocationUpdated = false

    private fun updateDecorLocation() {
        contentSize[0] = contentView.width.toFloat()
        contentSize[1] =
            if (inputDeviceManager.useVirtualKeyboard) {
                inputViewLocation[1].toFloat()
            } else {
                contentView.height.toFloat()
            }
        decorView.getLocationOnScreen(decorLocationInt)
        decorLocation[0] = decorLocationInt[0].toFloat()
        decorLocation[1] = decorLocationInt[1].toFloat()
        // contentSize and decorLocation can be completely wrong,
        // when measuring right after the very first onStartInputView() of an IMS' lifecycle
        if (contentSize[0] > 0 && contentSize[1] > 0) {
            decorLocationUpdated = true
        }
    }

    private val anchorPosition = RectF()

    override fun onUpdateCursorAnchorInfo(info: CursorAnchorInfo) {
        val bounds = info.getCharacterBounds(0)
        // update anchorPosition
        if (bounds == null) {
            // composing is disabled in target app or trime settings
            // use the position of the insertion marker instead
            anchorPosition.top = info.insertionMarkerTop
            anchorPosition.left = info.insertionMarkerHorizontal
            anchorPosition.bottom = info.insertionMarkerBottom
            anchorPosition.right = info.insertionMarkerHorizontal
        } else {
            // for different writing system (e.g. right to left languages),
            // we have to calculate the correct RectF
            val horizontal = if (candidatesView?.layoutDirection == View.LAYOUT_DIRECTION_RTL) bounds.right else bounds.left
            anchorPosition.top = bounds.top
            anchorPosition.left = horizontal
            anchorPosition.bottom = bounds.bottom
            anchorPosition.right = horizontal
        }
        if (!decorLocationUpdated) {
            updateDecorLocation()
        }
        if (anchorPosition.any(Float::isNaN)) {
            candidatesView?.updateCursorAnchor(contentSize)
            return
        }
        info.matrix.mapRect(anchorPosition)
        val (dX, dY) = decorLocation
        anchorPosition.offset(-dX, -dY)
        candidatesView?.updateCursorAnchor(anchorPosition, contentSize)
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= android.content.ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN) inlineVoice.trimIdleModel()
    }

    override fun onUpdateSelection(
        oldSelStart: Int,
        oldSelEnd: Int,
        newSelStart: Int,
        newSelEnd: Int,
        candidatesStart: Int,
        candidatesEnd: Int,
    ) {
        super.onUpdateSelection(
            oldSelStart,
            oldSelEnd,
            newSelStart,
            newSelEnd,
            candidatesStart,
            candidatesEnd,
        )
        if (draftPad != null) return
        if (newSelStart != newSelEnd) clearEnglishAnchor()
        else inlineVoice.cursorPlaced(newSelStart)
        cursorUpdateIndex += 1
        if (fieldClear.available(currentInputConnection) && (newSelStart != 0 || newSelEnd != 0)) forgetFieldClear()
        handleCursorUpdate(newSelStart, newSelEnd, candidatesStart, candidatesEnd, cursorUpdateIndex)
        inputView?.updateSelection(newSelStart, newSelEnd)
    }

    private fun handleCursorUpdate(
        newSelStart: Int,
        newSelEnd: Int,
        candidatesStart: Int,
        candidatesEnd: Int,
        updateIndex: Int,
    ) {
        if (newSelStart != newSelEnd) return
        if (candidatesStart == candidatesEnd) return
        if (newSelStart in candidatesStart..candidatesEnd) {
            val position = newSelStart - candidatesStart
            if (position != composingText.length) {
                postRimeJob {
                    if (updateIndex != cursorUpdateIndex) return@postRimeJob
                    Timber.d("handleCursorUpdate: move rime cursor to $position")
                    moveCursorPos(position)
                }
            }
        } else {
            Timber.d("handleCursorUpdate: clear composition")
            postRimeJob {
                clearComposition()
            }
        }
    }

    private val inputViewLocation = intArrayOf(0, 0)

    override fun onComputeInsets(outInsets: Insets) {
        val panel = inlineVoice.currentPanel()
        if (panel != null && panel.height > 0) {
            panel.getLocationInWindow(inputViewLocation)
            outInsets.contentTopInsets = inputViewLocation[1]
            outInsets.visibleTopInsets = inputViewLocation[1]
            outInsets.touchableInsets = Insets.TOUCHABLE_INSETS_VISIBLE
            return
        }
        if (inputDeviceManager.useVirtualKeyboard) {
            val floating = inputView?.floatingTouches()
            if (floating != null) {
                val navigation = decorView.findViewById<View>(android.R.id.navigationBarBackground)?.height ?: 0
                outInsets.contentTopInsets = decorView.height - navigation
                outInsets.visibleTopInsets = outInsets.contentTopInsets
                outInsets.touchableInsets = Insets.TOUCHABLE_INSETS_REGION
                outInsets.touchableRegion.set(floating)
                return
            }
            inputView?.keyboardView?.getLocationInWindow(inputViewLocation)
            outInsets.apply {
                contentTopInsets = inputViewLocation[1]
                visibleTopInsets = inputViewLocation[1]
                touchableInsets = Insets.TOUCHABLE_INSETS_VISIBLE
            }
        } else {
            val n = decorView.findViewById<View>(android.R.id.navigationBarBackground)?.height ?: 0
            val h = decorView.height - n
            outInsets.apply {
                contentTopInsets = h
                visibleTopInsets = h
                touchableInsets = Insets.TOUCHABLE_INSETS_VISIBLE
            }
        }
    }

    // always show InputView since we delegate CandidatesView's visibility to it
    @SuppressLint("MissingSuperCall")
    override fun onEvaluateInputViewShown() = true

    fun superEvaluateInputViewShown() = super.onEvaluateInputViewShown()

    override fun onCreateInputView(): View? {
        Timber.d("onCreateInputView")
        val inputArea = contentView.findViewById<FrameLayout>(android.R.id.inputArea)
        if (inputView != null && inputView?.parent === inputArea) return null
        val scope = themeScope
        if (scope == null) {
            Timber.w("ThemeScope is not ready yet; deferring input view creation")
            return null
        }
        replaceInputViews(scope)
        // We will call `setInputView` by ourselves. This is fine.
        return null
    }

    override fun setInputView(view: View) {
        super.setInputView(view)
        val inputArea = contentView.findViewById<FrameLayout>(android.R.id.inputArea)
        inputArea.updateLayoutParams<ViewGroup.LayoutParams> {
            height = ViewGroup.LayoutParams.MATCH_PARENT
        }
        view.updateLayoutParams<ViewGroup.LayoutParams> {
            height = ViewGroup.LayoutParams.MATCH_PARENT
        }
    }

    override fun onConfigureWindow(
        win: Window,
        isFullscreen: Boolean,
        isCandidatesOnly: Boolean,
    ) {
        win.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
    }

    internal fun applyTranslationMode(editor: EditorInfo, ascii: Boolean) {
        postRimeJob {
            if (currentInputEditorInfo !== editor || statusCached.isAsciiMode == ascii) return@postRimeJob
            val pending = getRawInput().isNotEmpty()
            if (TranslationSource.canApply(currentInputEditorInfo === editor, statusCached.isComposing, pending)) {
                setRuntimeOption("ascii_mode", ascii)
            }
        }
    }

    override fun onAppPrivateCommand(action: String?, data: Bundle?) {
        val editor = currentInputEditorInfo ?: return
        val desired = TranslationSource.requestedAscii(
            packageName, editor.packageName, editor.inputType, editor.imeOptions, editor.privateImeOptions, action,
        ) ?: return super.onAppPrivateCommand(action, data)
        applyTranslationMode(editor, desired)
    }

    override fun onStartInput(
        attribute: EditorInfo,
        restarting: Boolean,
    ) {
        inlineVoice.editorHidden()
        forgetFieldClear()
        clearEnglishAnchor()
        com.osfans.trime.unified.PrivacyControls.enter(attribute)
        ImeDiagnostics.focus(attribute)
        val englishSuggestions = com.osfans.trime.unified.EnglishContinuation.allowedEditor(attribute)
        val keepRepeat = com.osfans.trime.unified.InputOptions.protectRepeatedLetter(this)
        val correction = englishSuggestions && com.osfans.trime.unified.InputOptions.englishCorrection(this)
        val allowPriority = correction && Build.VERSION.SDK_INT >= 34 &&
            EnglishContinuation.allowedContext(attribute) && !com.osfans.trime.unified.PrivacyControls.editingDraft
        val spaceCompletion = englishSuggestions && com.osfans.trime.unified.InputOptions.englishSpaceCompletion(this)
        val completion = englishSuggestions && com.osfans.trime.unified.InputOptions.englishCompletion(this)
        val moreSentences = com.osfans.trime.unified.InputOptions.sentenceAlternatives(this)
        val prioritizeLatin = com.osfans.trime.unified.InputOptions.allowLatinPriority(
            com.osfans.trime.unified.InputOptions.latinPriority(this),
            englishSuggestions,
            com.osfans.trime.unified.PrivacyControls.blocksHistory,
            attribute.imeOptions and EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING != 0,
        )
        // The finder may consult the public Chinese word index while
        // no-learning mode and all private shortcut restrictions stay on.
        val trialWords = com.osfans.trime.unified.FinderPractice.allowPublicWords(
            attribute.packageName == packageName,
            attribute.privateImeOptions,
            attribute.imeOptions and EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING != 0,
            englishSuggestions,
            com.osfans.trime.unified.PrivacyControls.blocksHistory,
        )
        val brandSlot = prioritizeLatin && completion && com.osfans.trime.unified.InputOptions.brandSlot(this)
        val addressChoice = com.osfans.trime.unified.InputOptions.streetChoice(this)
        val addressMode = addressChoice.takeIf { it in 1..2 } ?: 0
        val streetTail = com.osfans.trime.unified.InputOptions.allowStreetTail(
            addressChoice, englishSuggestions, com.osfans.trime.unified.PrivacyControls.blocksHistory,
            attribute.imeOptions and EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING != 0,
        )
        val prioritizeStreets = com.osfans.trime.unified.InputOptions.allowAddressPriority(
            addressMode > 0,
            attribute.inputType and android.text.InputType.TYPE_MASK_CLASS == android.text.InputType.TYPE_CLASS_TEXT,
            com.osfans.trime.unified.PrivacyControls.blocksHistory,
            attribute.imeOptions and EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING != 0,
        )
        val initialOrder = com.osfans.trime.unified.ChatInitials.orderForEditor(
            com.osfans.trime.unified.InputOptions.chatMode(this),
            attribute.inputType, attribute.imeOptions, englishSuggestions,
            com.osfans.trime.unified.PrivacyControls.blocksHistory,
        )
        val prefixHint = com.osfans.trime.unified.InputOptions.allowLatinPriority(
            com.osfans.trime.unified.InputOptions.prefixHint(this),
            englishSuggestions,
            com.osfans.trime.unified.PrivacyControls.blocksHistory,
            attribute.imeOptions and EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING != 0,
        )
        val calendarFirst = com.osfans.trime.unified.InputOptions.calendarFirst(this)
        val subjectInitials = englishSuggestions && com.osfans.trime.unified.InputOptions.subjectInitials(this)
        val mixedExact = englishSuggestions && com.osfans.trime.unified.InputOptions.mixedExact(this)
        val everydayReplies = com.osfans.trime.unified.InputOptions.everydayMode(this)
        val replyNearFront = com.osfans.trime.unified.InputOptions.replyNearFront(this)
        val preferExact = com.osfans.trime.unified.InputOptions.preferExact(this)
        val wholeTerms = com.osfans.trime.unified.InputOptions.showWholeTerms(this)
        val deferInitials = wholeTerms && com.osfans.trime.unified.InputOptions.deferInitials(this)
        val showSpaced = com.osfans.trime.unified.InputOptions.showSpaced(this)
        val englishWord = com.osfans.trime.unified.TypingPanels.allowEnglish(
            com.osfans.trime.unified.InputOptions.showEnglishWord(this), prioritizeLatin, mixedExact,
        )
        val mixedFirst = com.osfans.trime.unified.InputOptions.allowMixedFirst(
            com.osfans.trime.unified.InputOptions.mixedFirst(this), prioritizeLatin, mixedExact,
        )
        com.osfans.trime.unified.choice.LocalChoice.startEditor(this,
            moreSentences && com.osfans.trime.unified.InputOptions.localChoice(this) &&
                !com.osfans.trime.unified.PrivacyControls.blocksHistory &&
                attribute.inputType and android.text.InputType.TYPE_MASK_CLASS == android.text.InputType.TYPE_CLASS_TEXT &&
                attribute.imeOptions and EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING == 0)
        composingText = ""
        inlineVoice.editorStarted(attribute)
        Timber.d("onStartInput: restarting=$restarting")
        val isNullType = attribute.inputType and InputType.TYPE_MASK_CLASS == InputType.TYPE_NULL
        val shortcuts = com.osfans.trime.unified.ShortcutVisibility.forEditor(
            text = attribute.inputType and InputType.TYPE_MASK_CLASS == InputType.TYPE_CLASS_TEXT,
            password = com.osfans.trime.unified.PrivacyControls.password(attribute),
            privateMode = com.osfans.trime.unified.PrivacyControls.enabled,
            noLearning = attribute.imeOptions and EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING != 0,
            full = com.osfans.trime.unified.InputOptions.fullShortcuts(this),
            fly = com.osfans.trime.unified.InputOptions.flyShortcuts(this),
        )
        val flyFirst = shortcuts.preferFly(com.osfans.trime.unified.InputOptions.flySavedFirst(this))
        // Snapshot the originating editor before dispatching. A password field
        // may omit IME_FLAG_NO_PERSONALIZED_LEARNING entirely.
        val privateKeys = PrivacyControls.literalOnly(attribute.inputType, attribute.imeOptions, PrivacyControls.blocksHistory)
        val readingPractice = PrivacyControls.practiceReadings(
            attribute.packageName == packageName, attribute.privateImeOptions,
            attribute.inputType, attribute.imeOptions, PrivacyControls.blocksHistory,
        )
        postRimeJob {
            if (restarting) {
                // when input restarts in the same editor, clear previous composition
                clearComposition()
            }
            setNullInputType(isNullType)
            setRuntimeOption("_suishen_full_shortcuts", shortcuts.full)
            setRuntimeOption("_suishen_fly_shortcuts", shortcuts.fly)
            setRuntimeOption("_suishen_fly_saved_first", flyFirst)
            setRuntimeOption("_suishen_word_practice", trialWords)
            setRuntimeOption("_suishen_private", privateKeys)
            setRuntimeOption("_suishen_reading_practice", readingPractice)
            setRuntimeOption("_suishen_disable_english_correction", !correction)
            setRuntimeOption("_suishen_keep_english_literal", !allowPriority)
            setRuntimeOption("_suishen_allow_repeat_completion", !keepRepeat)
            setRuntimeOption("_suishen_space_completion", spaceCompletion)
            setRuntimeOption("_suishen_disable_english_completion", !completion)
            setRuntimeOption("_suishen_disable_sentence_alternatives", !moreSentences)
            setRuntimeOption("_suishen_disable_mixed_exact", !mixedExact)
            setRuntimeOption("_suishen_disable_english_word", !englishWord)
            setRuntimeOption("_suishen_hide_spaced", !showSpaced)
            setRuntimeOption("_suishen_hide_replies", !everydayReplies.replies)
            setRuntimeOption("_suishen_no_chat_guess", !everydayReplies.guess)
            setRuntimeOption("_suishen_reply_at_end", !replyNearFront)
            setRuntimeOption("_suishen_keep_fuzzy_order", !preferExact)
            setRuntimeOption("_suishen_hide_whole_terms", !wholeTerms)
            setRuntimeOption("_suishen_defer_initials", deferInitials)
            setRuntimeOption("_suishen_mixed_first", mixedFirst)
            setRuntimeOption("_suishen_prefix_hint", prefixHint)
            setRuntimeOption("_suishen_chat_initials", initialOrder == com.osfans.trime.unified.ChatInitials.CONVERSATION)
            setRuntimeOption("_suishen_writing_initials", initialOrder == com.osfans.trime.unified.ChatInitials.WRITING)
            setRuntimeOption("_suishen_clock_first", calendarFirst)
            setRuntimeOption("_suishen_disable_subject_initials", !subjectInitials)
            setRuntimeOption("_suishen_disable_latin_rank", !prioritizeLatin)
            setRuntimeOption("suishen_brand_slot", brandSlot)
            setRuntimeOption("_suishen_street_first", prioritizeStreets && addressMode == 2)
            setRuntimeOption("suishen_addresses", prioritizeStreets)
            setRuntimeOption("_suishen_street_hint", streetTail)
            setRuntimeOption("_suishen_hide_origin", !com.osfans.trime.unified.InputOptions.explain(this@TrimeInputMethodService))
        }
    }

    private val inlineSuggestions by prefs.general.inlineSuggestions

    @RequiresApi(Build.VERSION_CODES.R)
    override fun onCreateInlineSuggestionsRequest(uiExtras: Bundle): InlineSuggestionsRequest? {
        if (!inlineSuggestions || !inputDeviceManager.useVirtualKeyboard) return null
        val colors = themeScope?.colors ?: return null
        return InlineSuggestions.createRequest(this, colors)
    }

    @SuppressLint("NewApi")
    override fun onInlineSuggestionsResponse(response: InlineSuggestionsResponse): Boolean {
        if (!inputDeviceManager.useVirtualKeyboard) return false
        return inputView?.handleInlineSuggestions(response) == true
    }

    override fun onStartInputView(
        attribute: EditorInfo,
        restarting: Boolean,
    ) {
        com.osfans.trime.unified.PrivacyControls.keyboardActive = true
        ImeDiagnostics.startView(attribute)
        PracticeDraft.bind(this, attribute.packageName == packageName &&
            attribute.privateImeOptions == ImeDiagnostics.MAIN_PRACTICE)
        Timber.d("onStartInputView: restarting=$restarting")
        InputFeedbackManager.startInput()
        postRimeJob {
            updateRimeOption(this)
        }
        val (useVirtualKeyboard, useCandidatesView) =
            inputDeviceManager.evaluateOnStartInputView(attribute, this)
        if (useVirtualKeyboard) {
            if (inputView != null && chineseInterface != UiLanguage.usesChinese(this)) {
                themeScope?.let { replaceInputViews(it) }
            }
            inputView?.startInput(attribute, restarting)
            inputView?.let { inlineVoice.editorVisible(it, it.keyboardView.height) }
            watchDiagnosticFrame()
            inlineVoice.scheduleWarmup()
        }
        if (useCandidatesView) {
            if (currentInputConnection?.monitorCursorAnchor() != true) {
                if (!decorLocationUpdated) {
                    updateDecorLocation()
                }
                // anchor CandidatesView to bottom-left corner in case InputConnection does not
                // support monitoring CursorAnchorInfo
                candidatesView?.updateCursorAnchor(contentSize)
            }
        }
    }

    internal val englishSpaceLabel: Boolean
        get() = rime.run { statusCached.isAsciiMode || statusCached.schemaId == "melt_eng" }

    private fun watchDiagnosticFrame() {
        if (ImeDiagnostics.enabled) {
            ImeDiagnostics.watchFrame(inputView?.keyboardView)
        }
    }

    override fun onFinishInput() {
        inputView?.showCorrection(null)
        clearEnglishAnchor()
        com.osfans.trime.unified.choice.LocalChoice.leaveEditor()
        forgetFieldClear()
        ImeDiagnostics.hide()
        inlineVoice.editorHidden()
        com.osfans.trime.unified.PrivacyControls.enter(null)
        super.onFinishInput()
    }

    override fun onFinishInputView(finishingInput: Boolean) {
        PracticeDraft.unbind(this)
        inputView?.showCorrection(null)
        clearEnglishAnchor()
        forgetFieldClear()
        com.osfans.trime.unified.PrivacyControls.keyboardActive = false
        ImeDiagnostics.hide()
        inlineVoice.editorHidden()
        Timber.d("onFinishInputView: finishingInput=$finishingInput")
        decorLocationUpdated = false
        inputView?.chineseCommitted("")
        inputView?.dismissCandidateActionMenu()
        candidatesView?.dismissCandidateActionMenu()
        inputDeviceManager.onFinishInputView()
        currentInputConnection?.apply {
            finishComposingText()
            monitorCursorAnchor(false)
        }
        composingText = ""
        postRimeJob {
            clearComposition()
        }
        InputFeedbackManager.finishInput()
    }

    fun commitText(text: String, trace: ImeDiagnostics.Action? = null) = writeCommit(text, trace, false)

    internal fun restoreCorrection(pending: EnglishCorrection.Pending, connection: android.view.inputmethod.InputConnection) {
        if (Build.VERSION.SDK_INT < 34 || currentInputConnection !== connection ||
            composingText.isNotEmpty() || !EnglishContinuation.allowedContext(currentInputEditorInfo) ||
            draftPad != null || !isInputViewShown) return
        val replaced = runCatching {
            connection.replaceText(pending.from, pending.cursor, pending.replacement, 1, null)
        }.getOrDefault(false)
        if (replaced) {
            clearEnglishAnchor()
            lastCommittedText = pending.replacement
        } else fieldEditMessage("当前输入框无法还原原词。", "This field can’t restore the original spelling.")
    }

    internal fun commitEnglishSuggestion(text: String) {
        val independent = rime.run { statusCached.schemaId == "melt_eng" && !statusCached.isAsciiMode }
        writeCommit(text, null, independent)
    }

    private fun writeCommit(
        raw: String, trace: ImeDiagnostics.Action?, englishPick: Boolean, generated: Boolean = false,
        fromKeyboard: Boolean = false, correction: EnglishCorrection? = null,
    ) {
        val ic = currentInputConnection
        val anchor = if (englishConnection?.get() === ic) englishAnchor else EnglishTapSpacing.NONE
        val previousGenerated = anchor >= 0 && englishAnchorGenerated
        clearEnglishAnchor()
        if (ic == null) return
        var pending: EnglishCorrection.Pending? = null
        val spacing = englishPick && InputOptions.englishSpacing(this)
        val canRestore = correction != null && draftPad == null && Build.VERSION.SDK_INT >= 34
        val action = if (englishPick && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            EnglishContinuation.allowedContext(currentInputEditorInfo) && (spacing || canRestore) &&
            EnglishTapSpacing.possible(raw, composingText, generated)
        ) runCatching {
            val left = composingText.length + if (anchor >= 0) EnglishTapSpacing.LIMIT + 1 else 1
            ic.getSurroundingText(left, 1, 0)?.let {
                val plan = if (spacing) EnglishTapSpacing.plan(anchor, lastCommittedText, composingText, raw, it.text,
                    it.selectionStart, it.selectionEnd, it.offset, generated, previousGenerated) else null
                if (canRestore) pending = correction?.locate(composingText, plan?.text ?: raw,
                    it.text, it.selectionStart, it.selectionEnd, it.offset)
                plan
            }
        }.getOrNull() else null
        val text = action?.text ?: raw

        // when composing text equals commit content, finish composing text as-is
        val committed = if (composingText.isNotEmpty() && composingText == text) {
            ic.finishComposingText()
        } else {
            ic.commitText(text, 1)
        }
        if (committed && action != null && action.next >= 0) {
            englishConnection = java.lang.ref.WeakReference(ic)
            englishAnchor = action.next
            englishAnchorGenerated = generated
        }
        inputView?.showCorrection(if (committed) pending else null)
        inputView?.chineseCommitted(if (committed && fromKeyboard) text else "")
        if (draftPad == null && committed && trace != null) ImeDiagnostics.commit(trace, text.codePointCount(0, text.length))
        lastCommittedText = text
        composingText = ""
        if (!com.osfans.trime.unified.PrivacyControls.blocksHistory) InputFeedbackManager.textCommitSpeak(text)
    }

    /**
     * Constructs a meta state integer flag which can be used for setting the `metaState` field when sending a KeyEvent
     * to the input connection. If this method is called without a meta modifier set to true, the default value `0` is
     * returned.
     *
     * @param ctrl Set to true to enable the CTRL meta modifier. Defaults to false.
     * @param alt Set to true to enable the ALT meta modifier. Defaults to false.
     * @param shift Set to true to enable the SHIFT meta modifier. Defaults to false.
     *
     * @return An integer containing all meta flags passed and formatted for use in a [KeyEvent].
     */
    fun meta(
        alt: Boolean = false,
        ctrl: Boolean = false,
        shift: Boolean = false,
        meta: Boolean = false,
        sym: Boolean = false,
    ): Int {
        var metaState = 0
        if (alt) metaState = KeyEvent.META_ALT_ON or KeyEvent.META_ALT_LEFT_ON
        if (ctrl) metaState = metaState or KeyEvent.META_CTRL_ON or KeyEvent.META_CTRL_LEFT_ON
        if (shift) metaState = metaState or KeyEvent.META_SHIFT_ON or KeyEvent.META_SHIFT_LEFT_ON
        if (meta) metaState = metaState or KeyEvent.META_META_ON or KeyEvent.META_META_LEFT_ON
        if (sym) metaState = metaState or KeyEvent.META_SYM_ON
        return metaState
    }

    private fun sendDownKeyEvent(
        eventTime: Long,
        keyEventCode: Int,
        metaState: Int = 0,
    ): Boolean {
        val ic = currentInputConnection ?: return false
        return ic.sendKeyEvent(
            KeyEvent(
                eventTime,
                eventTime,
                KeyEvent.ACTION_DOWN,
                keyEventCode,
                0,
                metaState,
                KeyCharacterMap.VIRTUAL_KEYBOARD,
                0,
                KeyEvent.FLAG_SOFT_KEYBOARD or KeyEvent.FLAG_KEEP_TOUCH_MODE,
                InputDevice.SOURCE_KEYBOARD,
            ),
        )
    }

    private fun sendUpKeyEvent(
        eventTime: Long,
        keyEventCode: Int,
        metaState: Int = 0,
    ): Boolean {
        val ic = currentInputConnection ?: return false
        return ic.sendKeyEvent(
            KeyEvent(
                eventTime,
                SystemClock.uptimeMillis(),
                KeyEvent.ACTION_UP,
                keyEventCode,
                0,
                metaState,
                KeyCharacterMap.VIRTUAL_KEYBOARD,
                0,
                KeyEvent.FLAG_SOFT_KEYBOARD or KeyEvent.FLAG_KEEP_TOUCH_MODE,
                InputDevice.SOURCE_KEYBOARD,
            ),
        )
    }

    /**
     * Same as [InputMethodService.sendDownUpKeyEvents] but also allows to set meta state.
     *
     * @param keyEventCode The key code to send, use a key code defined in Android's [KeyEvent].
     * @param metaState Flags indicating which meta keys are currently pressed.
     *
     * @return True on success, false if an error occurred or the input connection is invalid.
     */
    fun sendDownUpKeyEvent(
        keyEventCode: Int,
        metaState: Int = meta(),
    ): Boolean {
        val eventTime = SystemClock.uptimeMillis()
        if (metaState and KeyEvent.META_ALT_ON != 0) {
            sendDownKeyEvent(eventTime, KeyEvent.KEYCODE_ALT_LEFT)
        }
        if (metaState and KeyEvent.META_CTRL_ON != 0) {
            sendDownKeyEvent(eventTime, KeyEvent.KEYCODE_CTRL_LEFT)
        }
        if (metaState and KeyEvent.META_SHIFT_ON != 0) {
            sendDownKeyEvent(eventTime, KeyEvent.KEYCODE_SHIFT_LEFT)
        }
        if (metaState and KeyEvent.META_META_ON != 0) {
            sendDownKeyEvent(eventTime, KeyEvent.KEYCODE_META_LEFT)
        }
        if (metaState and KeyEvent.META_SYM_ON != 0) {
            sendDownKeyEvent(eventTime, KeyEvent.KEYCODE_SYM)
        }
        sendDownKeyEvent(eventTime, keyEventCode, metaState)
        sendUpKeyEvent(eventTime, keyEventCode, metaState)
        if (metaState and KeyEvent.META_SYM_ON != 0) {
            sendUpKeyEvent(eventTime, KeyEvent.KEYCODE_SYM)
        }
        if (metaState and KeyEvent.META_META_ON != 0) {
            sendUpKeyEvent(eventTime, KeyEvent.KEYCODE_META_LEFT)
        }
        if (metaState and KeyEvent.META_SHIFT_ON != 0) {
            sendUpKeyEvent(eventTime, KeyEvent.KEYCODE_SHIFT_LEFT)
        }
        if (metaState and KeyEvent.META_CTRL_ON != 0) {
            sendUpKeyEvent(eventTime, KeyEvent.KEYCODE_CTRL_LEFT)
        }
        if (metaState and KeyEvent.META_ALT_ON != 0) {
            sendUpKeyEvent(eventTime, KeyEvent.KEYCODE_ALT_LEFT)
        }
        return true
    }

    private fun forwardKeyEvent(event: KeyEvent): Boolean {
        val keyVal = KeyValue.fromKeyEvent(event)
        if (keyVal.value != RimeKeyMapping.RimeKey_VoidSymbol) {
            val modifiers = KeyModifiers.fromKeyEvent(event)
            val trace = if (modifiers.release) null else ImeDiagnostics.action()
            postRimeJob {
                processKey(keyVal, modifiers, isVirtual = false, trace = trace)
            }
            return true
        }
        return false
    }

    override fun onKeyDown(
        keyCode: Int,
        event: KeyEvent,
    ): Boolean {
        if (keyCode == KeyEvent.KEYCODE_BACK && draftPad != null) {
            consumedVoiceBack = true
            inlineVoice.returnToPreview()
            return true
        }
        if (keyCode == KeyEvent.KEYCODE_BACK && inlineVoice.currentPanel() != null) {
            consumedVoiceBack = true
            inlineVoice.dismissPanel()
            return true
        }
        if (inputDeviceManager.evaluateOnKeyDown(event, this)) {
            decorLocationUpdated = false
            forceShowSelf()
        }
        return forwardKeyEvent(event) || super.onKeyDown(keyCode, event)
    }

    override fun onKeyUp(
        keyCode: Int,
        event: KeyEvent,
    ): Boolean {
        if (keyCode == KeyEvent.KEYCODE_BACK && consumedVoiceBack) {
            consumedVoiceBack = false
            return true
        }
        return forwardKeyEvent(event) || super.onKeyUp(keyCode, event)
    }

    // Added in API level 14, deprecated in 29
    // it's needed because editors still use it even on API 36
    @Suppress("DEPRECATION", "OVERRIDE_DEPRECATION")
    override fun onViewClicked(focusChanged: Boolean) {
        super.onViewClicked(focusChanged)
        inputDeviceManager.evaluateOnViewClicked(this)
    }

    @RequiresApi(34)
    override fun onUpdateEditorToolType(toolType: Int) {
        super.onUpdateEditorToolType(toolType)
        inputDeviceManager.evaluateOnUpdateEditorToolType(toolType, this)
    }

    fun switchToPrevIme() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                switchToPreviousInputMethod()
            } else {
                @Suppress("DEPRECATION")
                inputMethodManager.switchToLastInputMethod(window.window!!.attributes.token)
            }
        } catch (e: Exception) {
            Timber.e(e, "Unable to switch to the previous IME.")
            inputMethodManager.showInputMethodPicker()
        }
    }

    fun switchToNextIme() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                switchToNextInputMethod(false)
            } else {
                @Suppress("DEPRECATION")
                inputMethodManager.switchToNextInputMethod(window.window!!.attributes.token, false)
            }
        } catch (e: Exception) {
            Timber.e(e, "Unable to switch to the next IME.")
            inputMethodManager.showInputMethodPicker()
        }
    }

    fun shareText(): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            val ic = currentInputConnection ?: return false
            val cs = ic.getSelectedText(0)
            if (cs == null) ic.performContextMenuAction(android.R.id.selectAll)
            return ic.performContextMenuAction(android.R.id.shareText)
        }
        return false
    }

    /** 編輯操作 */
    fun hookKeyboard(
        code: Int,
        mask: Int,
    ): Boolean {
        val ic = currentInputConnection ?: return false
        // 没按下 Ctrl 键
        if (mask != KeyEvent.META_CTRL_ON) {
            return false
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            if (prefs.keyboard.hookCtrlZY.getValue()) {
                when (code) {
                    KeyEvent.KEYCODE_Y -> return ic.performContextMenuAction(android.R.id.redo)
                    KeyEvent.KEYCODE_Z -> return ic.performContextMenuAction(android.R.id.undo)
                }
            }
        }

        when (code) {
            KeyEvent.KEYCODE_A -> {
                // 全选
                return if (prefs.keyboard.hookCtrlA.getValue()) {
                    ic.performContextMenuAction(android.R.id.selectAll)
                } else {
                    false
                }
            }

            KeyEvent.KEYCODE_X -> {
                // 剪切
                if (prefs.keyboard.hookCtrlCV.getValue()) {
                    val etr = ExtractedTextRequest()
                    etr.token = 0
                    val et = ic.getExtractedText(etr, 0)
                    if (et != null) {
                        if (et.selectionStart != et.selectionEnd) return ic.performContextMenuAction(android.R.id.cut)
                    }
                }
                Timber.w("hookKeyboard cut fail")
                return false
            }

            KeyEvent.KEYCODE_C -> {
                // 复制
                if (prefs.keyboard.hookCtrlCV.getValue()) {
                    val etr = ExtractedTextRequest()
                    etr.token = 0
                    val et = ic.getExtractedText(etr, 0)
                    if (et != null) {
                        if (et.selectionStart != et.selectionEnd) {
                            ic.performContextMenuAction(android.R.id.copy).also { result ->
                                if (result) {
                                    clearTextSelection()
                                }
                                return result
                            }
                        }
                    }
                }
                Timber.w("hookKeyboard copy fail")
                return false
            }

            KeyEvent.KEYCODE_V -> {
                // 粘贴
                if (prefs.keyboard.hookCtrlCV.getValue()) {
                    val etr = ExtractedTextRequest()
                    etr.token = 0
                    val et = ic.getExtractedText(etr, 0)
                    if (et == null) {
                        Timber.d("hookKeyboard paste, et == null, try commitText")
                        val clipboardText = clipboardManager.primaryClip?.getItemAt(0)?.coerceToText(this)
                        if (ic.commitText(clipboardText, 1)) {
                            return true
                        }
                    } else if (ic.performContextMenuAction(android.R.id.paste)) {
                        return true
                    }
                    Timber.w("hookKeyboard paste fail")
                }
                return false
            }

            KeyEvent.KEYCODE_DPAD_RIGHT -> {
                if (prefs.keyboard.hookCtrlLR.getValue()) {
                    val etr = ExtractedTextRequest()
                    etr.token = 0
                    val et = ic.getExtractedText(etr, 0)
                    if (et != null) {
                        val moveTo = et.text.findSectionFrom(et.startOffset + et.selectionEnd)
                        ic.setSelection(moveTo, moveTo)
                        return true
                    }
                }
            }

            KeyEvent.KEYCODE_DPAD_LEFT ->
                if (prefs.keyboard.hookCtrlLR.getValue()) {
                    val etr = ExtractedTextRequest()
                    etr.token = 0
                    val et = ic.getExtractedText(etr, 0)
                    if (et != null) {
                        val moveTo = et.text.findSectionFrom(et.startOffset + et.selectionStart, true)
                        ic.setSelection(moveTo, moveTo)
                        return true
                    }
                }
        }
        return false
    }

    fun clearTextSelection() {
        val ic = currentInputConnection ?: return
        val etr = ExtractedTextRequest().apply { token = 0 }
        val et = ic.getExtractedText(etr, 0)
        et?.let {
            if (it.selectionStart != it.selectionEnd) {
                ic.setSelection(it.selectionEnd, it.selectionEnd)
            }
        }
    }

    internal fun updateComposingText(text: String) {
        val ic = currentInputConnection ?: return
        ic.beginBatchEdit()
        if (composingText.isNotEmpty() || text.isNotEmpty()) {
            if (draftPad == null && !ic.getSelectedText(0).isNullOrEmpty()) {
                ic.deleteSurroundingText(1, 0)
            }
            ic.setComposingText(text, 1)
            if (text.isEmpty()) {
                ic.finishComposingText()
            }
        }
        composingText = text
        ic.endBatchEdit()
    }

    fun getActiveText(type: Int): String {
        val rimeComposition = rime.run { compositionCached }
        val selected = currentInputConnection?.getSelectedText(0)?.toString()
        val commitPreview = rimeComposition.commitTextPreview
        val preedit = rimeComposition.preedit ?: ""
        val beforeCursor = getTextAroundCursor(1024, before = true) ?: ""
        val afterCursor = getTextAroundCursor(before = false) ?: ""
        val lastCommitted = lastCommittedText

        return sequenceOf(
            when (type) {
                2 -> preedit
                3 -> selected
                4 -> beforeCursor
                1 -> lastCommitted
                else -> null
            },
            commitPreview,
            selected,
            lastCommitted,
            beforeCursor,
            afterCursor,
        )
            .firstOrNull { it?.isNotEmpty() == true } ?: ""
    }

    private fun getTextAroundCursor(
        initialStep: Int = 1024,
        before: Boolean,
    ): String? {
        val ic = currentInputConnection ?: return null
        var step = initialStep
        while (true) {
            val text = (if (before) ic.getTextBeforeCursor(step, 0) else ic.getTextAfterCursor(step, 0)) ?: return ""
            if (text.length < step) return text.toString()
            step *= 2
        }
    }

    override fun onEvaluateFullscreenMode(): Boolean = false

    private var showingDialog: Dialog? = null

    fun showDialog(dialog: Dialog) {
        showingDialog?.dismiss()
        dialog.window?.also {
            it.attributes.apply {
                token = decorView.windowToken
                type = WindowManager.LayoutParams.TYPE_APPLICATION_ATTACHED_DIALOG
            }
            it.addFlags(
                WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM or WindowManager.LayoutParams.FLAG_DIM_BEHIND,
            )
            it.setDimAmount(styledFloat(android.R.attr.backgroundDimAmount))
        }
        dialog.setOnDismissListener {
            showingDialog = null
        }
        dialog.show()
        showingDialog = dialog
    }
}

/**
 * A virtual Return carrying shift, control, alt, or meta is a key chord and is
 * forwarded with the modifier keys. Caps Lock or Num Lock alone is not.
 */
internal fun KeyModifiers.isReturnChord(): Boolean = shift || ctrl || alt || meta
