// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import android.content.Intent
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.LinearLayout
import android.widget.LinearLayout.LayoutParams
import android.widget.ScrollView
import android.widget.Toast
import androidx.lifecycle.lifecycleScope
import com.osfans.trime.data.db.ClipboardHelper
import com.osfans.trime.data.db.DatabaseBean
import com.osfans.trime.data.prefs.AppPrefs
import com.osfans.trime.ime.broadcast.InputBroadcastReceiver
import com.osfans.trime.ime.core.TrimeInputMethodService
import com.osfans.trime.ime.keyboard.KeyboardWindow
import com.osfans.trime.ime.window.BoardWindow
import com.osfans.trime.ime.window.BoardWindowManager
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import local.rime.ui.UiStyle
import org.kodein.di.DI
import org.kodein.di.instance

class QuickClipboardWindow(di: DI, private val manage: () -> Unit) :
    BoardWindow.BarBoardWindow(di), InputBroadcastReceiver {
    private val service: TrimeInputMethodService by instance()
    private val windows: BoardWindowManager by instance()
    private val prefs = AppPrefs.defaultInstance().clipboard
    private var subscription: Job? = null
    private var expandedId: Int? = null
    private var entries: List<DatabaseBean>? = null
    private lateinit var body: LinearLayout

    override val title get() = t("剪贴板", "Clipboard")
    private fun t(zh: String, en: String) = UiLanguage.text(service, zh, en)

    override fun onCreateView(): View = ScrollView(context).apply {
        isFillViewport = true
        body = UiStyle(context).column()
        addView(body)
    }

    override fun onAttached() {
        refreshColors()
        if (PrivacyControls.blocksHistory) return
        subscription = service.lifecycleScope.launch {
            ClipboardHelper.quickEntries().collect {
                entries = it
                refreshColors()
            }
        }
    }

    override fun onStartInput(info: EditorInfo) {
        windows.attachWindow(KeyboardWindow)
    }

    override fun onDetached() {
        subscription?.cancel()
        subscription = null
        expandedId = null
        entries = null
        body.removeAllViews()
    }

    override fun refreshColors() {
        val style = UiStyle(context)
        body.removeAllViews()
        body.setBackgroundColor(style.page)
        body.setPadding(style.dp(10), style.dp(6), style.dp(10), style.dp(8))
        val privateEditor = PrivacyControls.blocksHistory
        val header = LinearLayout(context).apply { isBaselineAligned = false }
        header.addView(style.button(t("粘贴当前内容", "Paste current clip"), true) {
            service.afterComposition { connection ->
                if (connection.performContextMenuAction(android.R.id.paste)) {
                    afterPaste()
                } else {
                    Toast.makeText(context, t("当前输入框不支持粘贴", "This field does not support paste"), Toast.LENGTH_SHORT).show()
                }
            }
        }.compact(style), LayoutParams(0, LayoutParams.WRAP_CONTENT, 2f))
        if (!privateEditor) {
            header.addView(style.button(t("管理", "Manage"), false) {
                if (!PrivacyControls.blocksHistory) manage()
            }.compact(style), headerCell(style))
            header.addView(style.button(t("设置", "Settings"), false) {
                windows.attachWindow(KeyboardWindow)
                service.requestHideSelf(0)
                service.startActivity(
                    Intent(service, UnifiedSettingsActivity::class.java)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        .putExtra(UnifiedSettingsActivity.CLIPBOARD_SETTINGS, true),
                )
            }.compact(style), headerCell(style))
        }
        body.addView(header)
        if (privateEditor) {
            style.add(body, style.label(t("当前输入框已隐藏历史", "History is hidden in this field"), 14, style.muted, false), 10)
            return
        }
        val items = entries ?: return
        if (items.isEmpty()) {
            val hint = if (prefs.clipboardListening.getValue()) t("复制的文字会显示在这里", "Copied text will appear here")
                else t("剪贴板历史已关闭", "Clipboard history is off")
            style.add(body, style.label(hint, 14, style.muted, false), 10)
            return
        }
        val (pinned, recent) = items.partition { it.pinned }
        section(style, t("置顶", "Pinned"), pinned)
        section(style, t("最近复制", "Recent"), recent)
    }

    private fun headerCell(style: UiStyle) = LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f).apply {
        marginStart = style.dp(5)
    }

    private fun android.widget.Button.compact(style: UiStyle) = apply {
        minWidth = 0
        minimumWidth = 0
        isSoundEffectsEnabled = false
        textSize = 14f
        setPadding(style.dp(4), style.dp(2), style.dp(4), style.dp(2))
    }

    private fun section(style: UiStyle, title: String, items: List<DatabaseBean>) {
        if (items.isEmpty()) return
        style.add(body, style.label(title, 13, style.muted, true), 8)
        for (bean in items) {
            val text = bean.text ?: continue
            val row = LinearLayout(context).apply {
                gravity = Gravity.CENTER_VERTICAL
                background = style.fill(style.surface, 10)
            }
            val paste = style.button(text.take(256), false) {
                service.afterComposition {
                    if (!PrivacyControls.blocksHistory) {
                        service.commitText(text)
                        afterPaste()
                    }
                }
            }.apply {
                gravity = Gravity.CENTER_VERTICAL or Gravity.START
                maxLines = 2
                ellipsize = TextUtils.TruncateAt.END
                setTextSize(14f)
                setPadding(style.dp(10), style.dp(4), style.dp(6), style.dp(4))
                background = style.ripple(style.surface, 10)
                setOnLongClickListener { toggleActions(bean.id); true }
            }
            val more = style.button("⋯", false) {}.apply {
                background = style.ripple(style.surface, 10)
                setPadding(0, 0, 0, 0)
                isSelected = expandedId == bean.id
                if (isSelected) {
                    this.text = "−"
                    setTextColor(style.accent)
                    background = style.ripple(style.control, 12)
                }
                contentDescription = if (isSelected) t("收起条目选项", "Hide item options")
                    else t("剪贴条目选项", "Clipboard item options")
                setOnClickListener { toggleActions(bean.id) }
            }
            row.addView(paste, LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))
            row.addView(more, LayoutParams(style.dp(48), LayoutParams.WRAP_CONTENT))
            style.add(body, row, 4)
            if (expandedId == bean.id) addActions(style, bean)
        }
    }

    private fun afterPaste() {
        if (prefs.clipboardReturnAfterPaste.getValue() && windows.isAttached(this)) windows.attachWindow(KeyboardWindow)
    }

    private fun toggleActions(id: Int) {
        if (PrivacyControls.blocksHistory) return
        expandedId = id.takeUnless { it == expandedId }
        refreshColors()
    }

    private fun addActions(style: UiStyle, bean: DatabaseBean) {
        val row = LinearLayout(context)
        val pin = if (bean.pinned) t("取消置顶", "Unpin") else t("置顶", "Pin")
        row.addView(style.button(pin, false) {
            runAction {
                if (bean.pinned) ClipboardHelper.unpin(bean.id) else ClipboardHelper.pin(bean.id)
            }
        }.compact(style), headerCell(style))
        row.addView(style.button(t("删除", "Delete"), false) {
            runAction { ClipboardHelper.delete(bean.id) }
        }.compact(style).apply { setTextColor(style.record) }, headerCell(style))
        style.add(body, row, 4)
    }

    private fun runAction(action: suspend () -> Unit) {
        if (PrivacyControls.blocksHistory) return
        expandedId = null
        refreshColors()
        service.lifecycleScope.launch { action() }
    }
}
