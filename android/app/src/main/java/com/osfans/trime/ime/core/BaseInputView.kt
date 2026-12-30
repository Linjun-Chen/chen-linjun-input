/*
 * SPDX-FileCopyrightText: 2015 - 2025 Rime community
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.osfans.trime.ime.core

import android.annotation.SuppressLint
import android.content.res.Resources
import android.view.View
import android.view.WindowInsets
import androidx.constraintlayout.widget.ConstraintLayout
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.lifecycleScope
import com.osfans.trime.core.CandidateActions
import com.osfans.trime.core.CandidateTicket
import com.osfans.trime.core.Candidates
import com.osfans.trime.unified.PrivacyControls
import com.osfans.trime.unified.UiLanguage
import com.osfans.trime.core.RimeMessage
import com.osfans.trime.daemon.RimeSession
import com.osfans.trime.data.prefs.AppPrefs
import com.osfans.trime.data.theme.Theme
import com.osfans.trime.data.theme.ThemeManager
import com.osfans.trime.data.theme.ThemePrefs
import com.osfans.trime.data.theme.ThemeScope
import com.osfans.trime.ime.keyboard.InputFeedbackManager
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import splitties.dimensions.dp
import splitties.views.dsl.core.withTheme
import kotlin.math.max

abstract class BaseInputView(
    val service: TrimeInputMethodService,
    val rime: RimeSession,
    val scope: ThemeScope,
) : ConstraintLayout(service) {
    /** The theme config; geometry is theme-scoped, colors go through [scope.colors]. */
    val theme: Theme
        get() = scope.theme

    protected abstract fun handleRimeMessage(it: RimeMessage<*>)

    private var messageHandlerJob: Job? = null

    private fun setupRimeMessageHandler() {
        messageHandlerJob =
            service.lifecycleScope.launch {
                rime.run { messageFlow }.collect {
                    handleRimeMessage(it)
                }
            }
    }

    var handleMessages = false
        set(value) {
            field = value
            if (field) {
                if (messageHandlerJob == null) {
                    setupRimeMessageHandler()
                }
            } else {
                messageHandlerJob?.cancel()
                messageHandlerJob = null
            }
        }

    val themedContext = context.withTheme(android.R.style.Theme_DeviceDefault_Settings)

    private var candidateActionMenu: CandidatePanel? = null
    private var openingMenu: Job? = null
    private var activeTicket: CandidateTicket? = null

    protected open fun actionPage(): Candidates.Paged? = null

    fun showCandidateActionMenu(idx: Int, text: String, view: View, global: Boolean) {
        dismissCandidateActionMenu()
        if (idx < 0 || text.isEmpty() || PrivacyControls.blocksHistory) return
        val editor = service.currentInputEditorInfo ?: return
        val noLearning = PrivacyControls.literalOnly(editor.inputType, editor.imeOptions, false)
        val page = if (global) null else actionPage() ?: return
        openingMenu = service.lifecycleScope.launch {
            InputFeedbackManager.keyPressVibrate(view, longPress = true)
            val chinese = UiLanguage.usesChinese(context)
            val count = if (idx == 0 && text.any { it in "他她它" }) {
                com.osfans.trime.unified.InputOptions.count(context)
            } else 1
            val (ticket, items) = kotlinx.coroutines.withTimeoutOrNull(750) {
                rime.runOnReady {
                    val revision = candidateRevision
                    val entries = when {
                        page == null -> getCandidates(idx, count).asList()
                        !revision.displays(page) -> return@runOnReady null
                        else -> page.candidates.asList().drop(idx).take(count)
                    }
                    if (revision !== candidateRevision || entries.firstOrNull()?.text != text) return@runOnReady null
                    CandidateTicket(revision) to entries
                }
            } ?: return@launch
            if (!view.isAttachedToWindow || !view.isShown || PrivacyControls.blocksHistory ||
                service.currentInputEditorInfo !== editor
            ) return@launch
            activeTicket = ticket
            val panel = CandidateActions.Panel(
                idx, items, chinese, com.osfans.trime.unified.InputOptions.explain(context), noLearning, pageSize = count,
            )
            val popup = CandidatePanel(
                view, panel,
                onDismiss = {
                    if (ticket === activeTicket) candidateActionMenu = null
                },
                onAction = { index, delete ->
                    if (ticket === activeTicket && view.isShown && !PrivacyControls.blocksHistory &&
                        service.currentInputEditorInfo === editor && (!delete || panel.canForget)
                    ) {
                        rime.runIfReady { applyCandidateAction(index, global, ticket, delete) }
                    }
                },
            )
            candidateActionMenu = popup
            if (!popup.show()) {
                ticket.cancel()
                if (ticket === activeTicket) candidateActionMenu = null
            }
        }
    }

    private val navBarBackground by ThemeManager.prefs.navbarBackground

    private val navBarFrameHeight: Int
        get() {
            @SuppressLint("DiscouragedApi")
            val resId = resources.getIdentifier("navigation_bar_frame_height", "dimen", "android")
            return try {
                resources.getDimensionPixelSize(resId)
            } catch (_: Resources.NotFoundException) {
                dp(FALLBACK_NAVBAR_HEIGHT)
            }
        }

    private val ignoreSystemGestureInsets by AppPrefs.defaultInstance().advanced.ignoreSystemGestureInsets

    protected fun getNavBarBottomInset(windowInsets: WindowInsets): Int {
        if (navBarBackground != ThemePrefs.NavbarBackground.FULL) {
            return 0
        }
        val insets = WindowInsetsCompat.toWindowInsetsCompat(windowInsets)
        val navBars = WindowInsetsCompat.Type.navigationBars()
        val gestures = WindowInsetsCompat.Type.systemGestures() or
            WindowInsetsCompat.Type.mandatorySystemGestures()
        return if (ignoreSystemGestureInsets) {
            // check gestures insets and ignore them when it greater than zero
            val gesturesBottom = insets.getInsets(gestures).bottom
            val navBarsBottom = insets.getInsets(navBars).bottom
            if (gesturesBottom > 0) 0 else navBarsBottom
        } else {
            val insetsBottom = insets.getInsets(navBars or gestures).bottom
            if (insetsBottom > 0) max(insetsBottom, navBarFrameHeight) else insetsBottom
        }
    }

    fun dismissCandidateActionMenu() {
        openingMenu?.cancel()
        openingMenu = null
        activeTicket?.cancel()
        activeTicket = null
        candidateActionMenu?.dismiss()
        candidateActionMenu = null
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        // on API 35+, we must call requestApplyInsets() manually after replacing views,
        // otherwise View#onApplyWindowInsets won't be called. ¯\_(ツ)_/¯
        requestApplyInsets()
    }

    override fun onDetachedFromWindow() {
        handleMessages = false
        dismissCandidateActionMenu()
        super.onDetachedFromWindow()
    }

    companion object {
        private const val FALLBACK_NAVBAR_HEIGHT = 16
    }
}
