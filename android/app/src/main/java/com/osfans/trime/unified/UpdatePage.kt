// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

/** The browser compares versions on the device. No keyboard content or identifiers. */
internal object UpdatePage {
    // Early, read-only manifests had no package field. A supplied channel must match.
    fun matches(installed: String, declared: String?): Boolean =
        PackCenter.latest(installed) != null && (declared == null || declared == installed)

    fun link(applicationId: String, code: Int, english: Boolean): String {
        val path = when (applicationId) {
            "local.rime.unified" -> "input/"
            "local.rime.unified.qa" -> "input/test/"
            else -> return "https://chenlinjun.com/input/help/"
        }
        require(code > 0)
        val language = if (english) "en" else "zh"
        return "https://chenlinjun.com/" + path + "#v=" + code + "&lang=" + language + "&update=1"
    }
}
