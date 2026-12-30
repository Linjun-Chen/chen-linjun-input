// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import android.app.Activity
import android.content.Context
import android.content.Intent
import com.osfans.trime.data.prefs.AppPrefs
import com.osfans.trime.data.prefs.AppPrefs.Advanced.UiMode

/**
 * The self-test and translation processes never start the main keyboard.
 * Pass just the user's theme choice to these private screens. AUTO remains
 * dynamic across a configuration change. No shared preferences are opened
 * or written by the other processes to obtain this setting.
 */
internal object WindowAppearance {
    private const val MODE = "keyboard.window.theme"

    fun launch(context: Context, target: Class<out LocalizedActivity>): Intent {
        require(target == TranslationActivity::class.java || target == ImeSelfTestActivity::class.java)
        return Intent(context, target).putExtra(MODE, (AppPrefs.activeUiMode() ?: UiMode.AUTO).name)
    }

    @JvmStatic
    fun isDark(context: Context, systemDark: Boolean): Boolean {
        val active = AppPrefs.activeUiMode()
        if (active != null) return active.isDark(systemDark)
        val request = (context as? Activity)?.intent?.getStringExtra(MODE)
        return resolve(request, systemDark)
    }

    internal fun resolve(mode: String?, systemDark: Boolean): Boolean =
        (UiMode.entries.firstOrNull { it.name == mode } ?: UiMode.AUTO).isDark(systemDark)
}
