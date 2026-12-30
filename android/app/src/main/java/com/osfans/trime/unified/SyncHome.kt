// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

/** Pick the primary action from configured sources. Rendering never initiates a transfer. */
internal enum class SyncHome {
    DRIVE, USB, CONNECT_DRIVE, CONNECT_USB;

    fun isSetupLink(area: SyncPanels.Area) =
        (this == CONNECT_DRIVE && area == SyncPanels.Area.DRIVE) ||
            (this == CONNECT_USB && area == SyncPanels.Area.USB)

    fun showRow(area: SyncPanels.Area, full: Boolean): Boolean {
        if (isSetupLink(area)) return false
        if (full) return true
        return when (area) {
            SyncPanels.Area.MERGE -> false
            SyncPanels.Area.USB -> this != DRIVE
            SyncPanels.Area.DRIVE -> this != USB
            else -> true
        }
    }

    companion object {
        fun primary(bound: Boolean, folder: Boolean, driveApp: Boolean): SyncHome = when {
            bound -> DRIVE
            folder -> USB
            driveApp -> CONNECT_DRIVE
            else -> CONNECT_USB
        }
    }
}
