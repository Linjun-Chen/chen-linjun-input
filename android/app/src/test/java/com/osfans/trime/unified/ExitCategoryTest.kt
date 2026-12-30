// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe

class ExitCategoryTest : StringSpec({
    "only the stable category crosses the error boundary" {
        val errors = listOf(
            OutOfMemoryError("reserved") to ExitCategory.MEMORY,
            java.io.IOException("reserved") to ExitCategory.STORAGE,
            SecurityException("reserved") to ExitCategory.PERMISSION,
            IllegalArgumentException("reserved") to ExitCategory.STATE,
            UnsatisfiedLinkError("reserved") to ExitCategory.RESOURCE,
            Exception("reserved", java.io.IOException("reserved")) to ExitCategory.OTHER,
        )
        for ((failure, expected) in errors) {
            val category = ExitCategory.of(failure)
            category shouldBe expected
            val converted = ExitCategory.systemFailure(category)
            converted.message shouldBe "Keyboard stopped (E" + expected.code + ")"
            converted.cause shouldBe null
            converted.stackTrace.size shouldBe 0
            converted.suppressed.size shouldBe 0
            ExitCategory.from(category.code) shouldBe expected
        }
        ExitCategory.from(0) shouldBe null
        ExitCategory.from(42) shouldBe null
    }

    "a third party exception message is never inspected" {
        val unsafe = object : RuntimeException() {
            override val message: String get() = error("Do not render this")
        }
        ExitCategory.of(unsafe) shouldBe ExitCategory.OTHER
    }
})
