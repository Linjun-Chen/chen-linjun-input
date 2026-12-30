// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe

class ExchangeAccessTest : StringSpec({
    "Only the daily application can connect or run exchanges" {
        ExchangeAccess.enabled("local.rime.unified") shouldBe true
        for (id in listOf("local.rime.unified.qa", "local.rime.unified.preview", "", "local.rime.unified.qa.backup")) {
            ExchangeAccess.enabled(id) shouldBe false
        }
    }
    "Direct links and search cannot reach sync controls in isolated builds" {
        ExchangeAccess.localOnly(null) shouldBe false
        SyncPanels.Area.entries.filter(ExchangeAccess::localOnly).toSet() shouldBe
            setOf(SyncPanels.Area.DICTIONARY, SyncPanels.Area.HISTORY, SyncPanels.Area.BACKUP)
    }
})
