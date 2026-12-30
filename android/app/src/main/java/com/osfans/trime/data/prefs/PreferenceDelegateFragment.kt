/*
 * SPDX-FileCopyrightText: 2015 - 2024 Rime community
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package com.osfans.trime.data.prefs

import android.os.Build
import android.os.Bundle
import android.view.View
import com.osfans.trime.data.theme.ThemeManager
import com.osfans.trime.ui.main.MainActivity
import androidx.annotation.CallSuper
import androidx.annotation.Keep
import androidx.lifecycle.lifecycleScope
import androidx.preference.Preference
import androidx.preference.PreferenceScreen
import com.osfans.trime.ui.common.PaddingPreferenceFragment
import kotlinx.coroutines.launch

abstract class PreferenceDelegateFragment(
    private val preferenceProvider: PreferenceDelegateProvider,
) : PaddingPreferenceFragment() {
    private val visibility = mutableMapOf<String, Boolean>()

    // it would be better to declare the dependency relationship, rather than reevaluating on each value changed
    @Keep
    private val onValueChangeListener = PreferenceDelegateProvider.OnChangeListener {
        evaluateVisibility()
    }

    init {
        preferenceProvider.registerOnChangeListener(onValueChangeListener)
    }

    open fun onPreferenceUiCreated(screen: PreferenceScreen) {}

    @CallSuper
    override fun onCreatePreferences(
        savedInstanceState: Bundle?,
        rootKey: String?,
    ) {
        evaluateVisibility()
        preferenceScreen =
            preferenceManager.createPreferenceScreen(preferenceManager.context).also { screen ->
                val prefs = AppPrefs.defaultInstance()
                val effect = when (preferenceProvider) {
                    prefs.keyboard -> "调整键位、高度、候选字号及按键反馈。"
                    prefs.candidates -> "调整选词列表和预编辑窗口的显示方式。"
                    prefs.clipboard -> "调整本机剪贴板历史及粘贴行为。"
                    prefs.general -> "调整应用行为、界面语言及默认操作。"
                    prefs.advanced -> "调整 Rime 路径、部署和输入引擎选项。"
                    ThemeManager.prefs -> "调整键盘主题和浅色、深色配色。"
                    else -> null
                }
                if (effect != null) screen.addPreference(Preference(requireContext()).apply {
                    order = Int.MIN_VALUE
                    summary = effect
                    isSelectable = false
                })
                preferenceProvider.createUi(screen)
                onPreferenceUiCreated(screen)
            }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val field = requireActivity().intent.getStringExtra(MainActivity.EXTRA_SETTINGS_FIELD)
        if (field != null && findPreference<Preference>(field) != null) {
            requireActivity().intent.removeExtra(MainActivity.EXTRA_SETTINGS_FIELD)
            listView.post { if (this.view != null) scrollToPreference(field) }
        }
    }

    fun evaluateVisibility() {
        val changed = mutableMapOf<String, Boolean>()
        preferenceProvider.preferenceDelegatesUi.forEach { ui ->
            val old = visibility[ui.key]
            val new = ui.isEnabled()
            if (old != null && old != new) {
                changed[ui.key] = new
            }
            visibility[ui.key] = new
        }
        if (changed.isNotEmpty()) {
            lifecycleScope.launch {
                changed.forEach { (key, enable) ->
                    findPreference<Preference>(key)?.isEnabled = enable
                }
            }
        }
    }

    override fun onStop() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            AppPrefs.defaultInstance().syncToDeviceEncryptedStorage()
        }
        super.onStop()
    }

    override fun onDestroy() {
        preferenceProvider.unregisterOnChangeListener(onValueChangeListener)
        super.onDestroy()
    }
}
