// SPDX-License-Identifier: MIT
package com.osfans.trime.unified

import android.content.Intent
import com.osfans.trime.R
import android.text.SpannableString
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.text.style.RelativeSizeSpan
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.FrameLayout
import android.widget.ListView
import android.widget.TextView
import android.view.inputmethod.EditorInfo
import androidx.lifecycle.lifecycleScope
import com.osfans.trime.ime.broadcast.InputBroadcastReceiver
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import android.os.Build
import android.view.View
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.LinearLayout.LayoutParams
import android.widget.ScrollView
import android.widget.Toast
import com.osfans.trime.data.theme.ThemeScope
import com.osfans.trime.ime.core.TrimeInputMethodService
import com.osfans.trime.ime.keyboard.CommonKeyboardActionListener
import com.osfans.trime.ime.keyboard.KeyboardWindow
import com.osfans.trime.ime.window.BoardWindow
import com.osfans.trime.ime.window.BoardWindowManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import local.rime.ui.UiStyle
import org.kodein.di.DI
import org.kodein.di.instance

class KeyboardToolsWindow(di: DI, private val openPhrases: Boolean = false) : BoardWindow.BarBoardWindow(di), InputBroadcastReceiver {
    private val service: TrimeInputMethodService by instance()
    private fun t(zh: String, en: String) = UiLanguage.text(service, zh, en)
    private val windows: BoardWindowManager by instance()
    private val scope: ThemeScope by instance()
    private val actions: CommonKeyboardActionListener by instance()
    override val title = t("键盘工具", "Keyboard tools")

    private var host: FrameLayout? = null
    private var body: LinearLayout? = null
    private var page = Page.COMMON
    private enum class Page { COMMON, MORE, GIFS, PHRASES }
    private var loadPhrases: Job? = null
    private var generation = 0

    override fun onCreateView(): View = FrameLayout(context).also { host = it }

    private fun toolsPage() = ScrollView(context).apply {
        isFillViewport = true
        clipToPadding = false
        body = UiStyle(context).column().apply {
            val style = UiStyle(context)
            setPadding(style.dp(12), style.dp(8), style.dp(12), style.dp(12))
        }.also { addView(it) }
    }

    private fun showTools(target: Page = Page.COMMON) {
        val deck = host ?: return
        deck.removeAllViews()
        if (target != Page.PHRASES) deck.addView(toolsPage(), FrameLayout.LayoutParams(-1, -1))
        generation++
        loadPhrases?.cancel()
        loadPhrases = null
        page = target
        if (target == Page.PHRASES) {
            body = null
            showPhrases()
            return
        }
        val content = body ?: return
        val style = UiStyle(context)
        content.removeAllViews()
        content.setBackgroundColor(style.page)
        val ticket = generation
        if (target == Page.GIFS) {
            showGifs()
            return
        }
        // Labels and actions travel with their icons. Narrow keyboards reflow in reading order.
        data class Tile(val label: String, val icon: Int, val action: () -> Unit)
        fun grid(vararg items: Tile) {
            val group = ToolGrid(context, 3, style.dp(68), style.dp(8))
            for ((label, icon, action) in items) {
                val button = style.button(label, false) {
                    if (ticket == generation && group.isShown) action()
                }.apply {
                    setPadding(style.dp(5), style.dp(6), style.dp(5), style.dp(6))
                    background = style.ripple(style.surface, 16)
                    setSingleLine(false)
                    maxLines = Int.MAX_VALUE
                    ellipsize = null
                    ToolArtwork.tile(this, style, icon, resources.configuration.screenHeightDp < 450)
                }
                group.addView(button)
            }
            style.add(content, group, 2)
        }
        if (target == Page.COMMON) {
            grid(
                Tile(t("常用语", "Phrases"), R.drawable.su_message_square_text) { showTools(Page.PHRASES) },
                Tile(t("剪贴板", "Clipboard"), R.drawable.su_clipboard) { runTool("clipboard_window") },
                Tile(t("编辑", "Edit"), R.drawable.su_text_cursor_input) { runTool("unified_edit") },
                Tile(t("表情", "Emoji"), R.drawable.su_smile) { runTool("liquid_keyboard_emoji") },
                Tile(t("设置", "Settings"), R.drawable.su_settings) {
                    service.requestHideSelf(0)
                    runTool("Settings")
                },
                Tile(t("更多工具", "More tools"), R.drawable.su_layout_grid) { showTools(Page.MORE) },
            )
            return
        }
        val extras = mutableListOf(
            Tile(t("常用工具", "Back to tools"), R.drawable.su_arrow_left) { showTools(Page.COMMON) },
            Tile(t("数字符号", "123 / #"), R.drawable.su_calculator) { runTool("unified_symbols") },
            Tile(t("中文拼音", "Pinyin"), R.drawable.su_keyboard) { selectMode(false) },
            Tile(t("英文联想", "English"), R.drawable.su_case_sensitive) { selectMode(true) },
            Tile(t("本地 GIF", "Saved GIFs"), R.drawable.su_image) { showTools(Page.GIFS) },
        )
        if (Build.VERSION.SDK_INT >= 28) extras.add(
            Tile(t("离线翻译", "Translate"), R.drawable.su_languages) {
                windows.attachWindow(KeyboardWindow)
                service.requestHideSelf(0)
                context.startActivity(WindowAppearance.launch(context, TranslationActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            },
        )
        grid(*extras.toTypedArray())
    }

    private fun showPhrases() {
        val style = UiStyle(context)
        val editor = service.currentInputEditorInfo
        val connection = service.currentInputConnection
        val ticket = ++generation
        fun allowed() = editor != null && connection != null && PhraseTools.canShow(
            editor.inputType, editor.imeOptions, PrivacyControls.blocksHistory, PrivacyControls.password(editor),
            editor === service.currentInputEditorInfo && connection === service.currentInputConnection &&
                ticket == generation && page == Page.PHRASES
        )
        // One scroll surface, including controls, also works in landscape with large fonts.
        val deck = host ?: return
        val list = ListView(context).apply {
            divider = null
            isSaveEnabled = false
            setBackgroundColor(style.page)
            setPadding(style.dp(12), style.dp(6), style.dp(12), style.dp(8))
            clipToPadding = false
        }
        list.setItemsCanFocus(true)
        val top = style.column()
        list.addHeaderView(top, null, false)
        deck.removeAllViews()
        deck.addView(list, FrameLayout.LayoutParams(-1, -1))
        fun control(row: LinearLayout, label: String, action: () -> Unit) {
            val button = style.button(label, false) {
                if (ticket == generation && page == Page.PHRASES) action()
            }.apply {
                setPadding(style.dp(3), style.dp(6), style.dp(3), style.dp(6))
                minimumWidth = 0
                minWidth = 0
                isAllCaps = false
            }
            row.addView(button, LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f).apply {
                if (row.childCount > 0) marginStart = style.dp(5)
            })
        }
        val header = LinearLayout(context)
        if (openPhrases) {
            control(header, t("回到键盘", "Keyboard")) { windows.attachWindow(KeyboardWindow) }
        } else {
            control(header, t("返回工具", "Back to tools")) { showTools() }
        }
        style.add(top, header, 0)
        val hint = style.label("", 13, style.muted, true)
        val tabs = LinearLayout(context)
        val full = InputOptions.fullToolbar(context)
        var items: List<PhraseShelf.Item> = emptyList()
        var pending = false
        var revision = 0
        val replies = object : BaseAdapter() {
            override fun getCount() = items.size
            override fun getItem(position: Int) = items[position]
            override fun getItemId(position: Int) = position.toLong()
            override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
                val entry = getItem(position)
                val stamp = revision
                val view = (convertView as? TextView) ?: style.label("", 16, style.ink, false).apply {
                    gravity = android.view.Gravity.START or android.view.Gravity.CENTER_VERTICAL
                    minimumHeight = style.dp(48)
                    setPadding(style.dp(14), style.dp(10), style.dp(14), style.dp(10))
                    background = style.ripple(style.surface, 12)
                    isSaveEnabled = false
                    maxLines = Int.MAX_VALUE
                    ellipsize = null
                    setSingleLine(false)
                }
                val value = entry.label(full)
                view.text = if (value.length == entry.text.length) value else SpannableString(value).apply {
                    setSpan(ForegroundColorSpan(style.muted), entry.text.length, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                    setSpan(RelativeSizeSpan(0.85f), entry.text.length, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                }
                view.setOnClickListener {
                    if (allowed() && !pending && stamp == revision) {
                        pending = true
                        service.afterComposition { current ->
                            if (allowed() && current === connection) {
                                service.commitText(entry.text)
                                windows.attachWindow(KeyboardWindow)
                            }
                        }
                    }
                }
                return view
            }
        }
        style.add(top, tabs, 0)
        style.add(top, hint, 4)
        list.adapter = replies
        list.divider = android.graphics.drawable.ColorDrawable(style.page)
        list.dividerHeight = style.dp(5)
        if (!allowed()) {
            hint.text = t("这个输入框已隐藏常用语。请在普通聊天框里打开。", "Phrases are hidden here. Open a regular chat field to use them.")
            return
        }
        control(header, t("添加和管理", "Add or edit")) {
            if (allowed()) {
                windows.attachWindow(KeyboardWindow)
                service.requestHideSelf(0)
                service.startActivity(Intent(service, UnifiedSettingsActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                    .putExtra(UnifiedSettingsActivity.PHRASE_SETTINGS, true))
            }
        }
        hint.text = t("正在读取常用语…", "Loading phrases…")
        loadPhrases?.cancel()
        loadPhrases = service.lifecycleScope.launch {
            val shelf = withContext(Dispatchers.IO) {
                try { PhraseShelf(PersonalPhrases.read(service)) }
                catch (_: java.io.IOException) { null }
                catch (_: IllegalArgumentException) { null }
            }
            if (!allowed()) return@launch
            if (shelf == null || shelf.items(PhraseShelf.Tab.ALL).isEmpty()) {
                hint.text = if (shelf == null) t("暂时读不到常用语。请重新打开。", "Could not load phrases. Try reopening this panel.")
                    else t("点「添加和管理」，存一句常说的话。下次在这里点一下就能输入。", "Choose Add or edit to save a reply. Next time, tap it here to insert it.")
                return@launch
            }
            val options = shelf.tabs(full)
            fun display(tab: PhraseShelf.Tab) {
                if (!allowed() || pending) return
                revision++
                items = shelf.items(tab)
                val cue = if (tab == PhraseShelf.Tab.SHORTCUT) t("按简写排列，点一下只插入正文", "Sorted by shortcut. Tap to insert just the phrase.")
                    else t("点一下插入", "Tap to insert")
                hint.text = cue + "  ·  " + items.size
                for (i in 0 until tabs.childCount) {
                    val chosen = options[i] == tab
                    val button = tabs.getChildAt(i) as TextView
                    button.isSelected = chosen
                    button.setTextColor(if (chosen) style.onAccent else style.ink)
                    button.background = style.ripple(if (chosen) style.accent else style.control, 12)
                }
                replies.notifyDataSetChanged()
                list.setSelection(0)
            }
            if (options.size > 1) for (tab in options) {
                val title = when (tab) {
                    PhraseShelf.Tab.ALL -> t("全部", "All")
                    PhraseShelf.Tab.SHORTCUT -> t("按简写", "A–Z")
                    PhraseShelf.Tab.TAP -> t("无简写", "Tap only")
                }
                control(tabs, title) { display(tab) }
            }
            display(PhraseShelf.Tab.ALL)
        }
    }

    private fun showGifs() {
        val content = body ?: return
        page = Page.GIFS
        val style = UiStyle(context)
        val files = GifShelf.entries(context)
        content.removeAllViews()
        style.add(content, style.button(t("返回工具", "Back to tools"), false) { showTools(Page.MORE) }, 0)
        val editor = service.currentInputEditorInfo
        if (!GifShelf.accepts(editor) || files.isEmpty()) {
            val message = if (files.isEmpty()) t("到「高级」添加本地 GIF。", "Add local GIFs in Advanced settings.")
                else t("当前输入框无法接收 GIF。", "This field cannot receive GIFs.")
            style.add(content, style.label(message, 14, style.muted, false), 8)
            return
        }
        val ticket = generation
        val originalConnection = service.currentInputConnection
        val gallery = ToolGrid(context, 4, style.dp(60), style.dp(6))
        files.forEachIndexed { index, file ->
            val preview = ImageButton(context).apply {
                contentDescription = t("插入动图 ${index + 1}", "Insert GIF ${index + 1}")
                scaleType = android.widget.ImageView.ScaleType.FIT_CENTER
                setImageBitmap(GifShelf.thumbnail(file))
                background = style.ripple(style.surface, 10)
                minimumHeight = style.dp(52)
                adjustViewBounds = true
                maxHeight = style.dp(62)
                setOnClickListener {
                    val info = service.currentInputEditorInfo
                    val connection = service.currentInputConnection
                    if (ticket != generation || page != Page.GIFS || !isShown ||
                        info == null || info !== editor || connection == null || connection !== originalConnection
                    ) return@setOnClickListener
                    val inserted = runCatching { GifShelf.insert(context, info, connection, file) }.getOrDefault(false)
                    if (inserted) windows.attachWindow(KeyboardWindow)
                    else Toast.makeText(context, t("当前输入框未接收 GIF。", "The current field rejected this GIF."), Toast.LENGTH_SHORT).show()
                }
            }
            gallery.addView(preview)
        }
        style.add(content, gallery, 6)
    }

    private fun runTool(name: String) {
        windows.attachWindow(KeyboardWindow)
        actions.listener.onAction(scope.theme.resolveAction(name))
    }

    private fun selectMode(english: Boolean) {
        windows.attachWindow(KeyboardWindow)
        service.postRimeJob {
            val available = selectedSchemata()
            val schema = if (english) available.firstOrNull { it.id in ENGLISH_SCHEMATA }
                else available.firstOrNull { it.id == InputOptions.chineseSchema(context) }
                    ?: available.firstOrNull { it.id == "rime_ice" }
            if (schema != null && (selectedSchemaId() == schema.id || selectSchema(schema.id))) {
                setRuntimeOption("ascii_mode", false)
            } else {
                withContext(Dispatchers.Main) {
                    Toast.makeText(context, t("还没打开这种打字方式，请到「键盘」里选择。", "Choose this typing method in Keyboard settings first."), Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    override fun onAttached() = showTools(if (openPhrases) Page.PHRASES else Page.COMMON)
    override fun onStartInput(info: EditorInfo) {
        if (page != Page.COMMON) showTools()
    }

    override fun onDetached() {
        generation++
        loadPhrases?.cancel()
        loadPhrases = null
        body?.removeAllViews()
        body = null
        host?.removeAllViews()
        page = Page.COMMON
    }
    override fun refreshColors() = showTools(page)

    private companion object {
        val ENGLISH_SCHEMATA = setOf("wanxiang_english", "melt_eng")
    }
}

// Buttons stay in reading order as the window resizes. Never detach a focused
// button to reflow the rows. Android measures the full translated label.
internal class ToolGrid(
    context: android.content.Context,
    private val limit: Int,
    private val target: Int,
    private val gap: Int,
    private val editing: Boolean = false,
) : ViewGroup(context) {
    private var grid = ToolLayout.grid(0, 0, limit, target, gap)
    private var lineHeight = 0

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val available = MeasureSpec.getSize(widthMeasureSpec)
        var desired = target
        for (i in 0 until childCount) {
            // Edit buttons auto-size their own captions. Measuring the current
            // auto-sized text here would make grids oscillate between widths.
            if (editing) break
            val button = getChildAt(i) as? TextView ?: continue
            val label = android.text.Layout.getDesiredWidth(button.text, button.paint)
            desired = maxOf(desired, kotlin.math.ceil(label).toInt() + button.paddingLeft + button.paddingRight)
        }
        grid = if (editing) ToolLayout.editing(available, childCount, target, gap)
               else ToolLayout.grid(available, childCount, limit, desired, gap)
        lineHeight = 0
        for (i in 0 until childCount) {
            val cell = getChildAt(i)
            cell.measure(MeasureSpec.makeMeasureSpec(grid.width, MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED))
            lineHeight = maxOf(lineHeight, cell.measuredHeight)
        }
        val rows = grid.lines(childCount)
        setMeasuredDimension(available, resolveSize(rows * lineHeight + maxOf(0, rows - 1) * gap, heightMeasureSpec))
    }

    override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
        for (i in 0 until childCount) {
            val cursor = editing && childCount == 6
            val position = if (cursor) ToolLayout.cursorSlot(i, grid.columns) else i
            val x = grid.start(position, !cursor && layoutDirection == View.LAYOUT_DIRECTION_RTL)
            val y = (position / grid.columns) * (lineHeight + gap)
            getChildAt(i).layout(x, y, x + grid.width, y + lineHeight)
        }
    }
}
