// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe

class SyncHomeTest : StringSpec({
    val states = listOf(false, true)
    for (drive in states) for (usb in states) for (app in states) for (full in states) {
        "effective source and settings routes: drive=$drive usb=$usb installed=$app full=$full" {
            val home = SyncHome.primary(drive, usb, app)
            (home == SyncHome.DRIVE) shouldBe drive
            (home == SyncHome.USB) shouldBe (!drive && usb)
            (home == SyncHome.CONNECT_DRIVE) shouldBe (!drive && !usb && app)
            (home == SyncHome.CONNECT_USB) shouldBe (!drive && !usb && !app)
            val pages = SyncPanels().order(full, drive, usb)
            pages.toSet() shouldBe SyncPanels.Area.entries.toSet()
            val main = pages.filter { home.showRow(it, full) }
            val extra = if (full) emptyList() else pages.filter { !home.showRow(it, full) && !home.isSetupLink(it) }
            val routes = main + extra + pages.filter(home::isSetupLink)
            routes.size shouldBe SyncPanels.Area.entries.size
            routes.toSet() shouldBe SyncPanels.Area.entries.toSet()
            main.containsAll(listOf(SyncPanels.Area.BACKUP, SyncPanels.Area.HISTORY, SyncPanels.Area.DICTIONARY)) shouldBe true
        }
    }
})
