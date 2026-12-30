// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

/** Keep one full-size target per action. A compact strip or larger text uses the full height for the label. */
internal enum class ToolbarFace {
    PAIRED, TEXT, ICON;

    companion object {
        /** Preserve third-party layout choices, including compact and custom toolbar themes. */
        fun height(themed: Int, action: String?) =
            if (action == "unified_tools") maxOf(48, themed) else themed

        fun choose(heightDp: Float, fontScale: Float, hasCaption: Boolean): ToolbarFace = when {
            !hasCaption -> ICON
            heightDp >= 41.5f && fontScale in .5f..1.24f -> PAIRED
            else -> TEXT
        }
    }
}
