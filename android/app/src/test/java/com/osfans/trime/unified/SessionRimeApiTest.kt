// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import com.osfans.trime.core.CandidateRevision
import com.osfans.trime.core.CandidateTicket
import com.osfans.trime.core.Rime
import com.osfans.trime.core.RimeApi
import com.osfans.trime.daemon.SessionRimeApi
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import java.lang.reflect.Modifier
import java.lang.reflect.Proxy

class SessionRimeApiTest : StringSpec({
    "Every engine operation survives compilation of the session delegate" {
        val operations = RimeApi::class.java.declaredMethods.filter { Modifier.isAbstract(it.modifiers) }
        for (type in listOf(SessionRimeApi::class.java, Rime::class.java)) {
            val missing = operations.filterNot { api ->
                type.methods.any { target ->
                    !Modifier.isAbstract(target.modifiers) && target.name == api.name &&
                        target.returnType == api.returnType && target.parameterTypes.contentEquals(api.parameterTypes)
                }
            }
            missing.map { it.name } shouldBe emptyList<String>()
        }
    }

    "The keyboard forwards the current ticket and native index without caching the revision" {
        var revision = CandidateRevision()
        val ticket = CandidateTicket(revision)
        val seen = mutableListOf<List<Any?>>()
        val engine = Proxy.newProxyInstance(
            RimeApi::class.java.classLoader,
            arrayOf(RimeApi::class.java),
        ) { _, method, args ->
            when (method.name) {
                "getCandidateRevision" -> revision
                "applyCandidateAction" -> {
                    seen.add(args.take(4))
                    (args[2] as CandidateTicket).matches(revision)
                }
                else -> error(method.name)
            }
        } as RimeApi
        val session = SessionRimeApi(engine)
        session.candidateRevision shouldBe revision
        session.applyCandidateAction(4, true, ticket, false) shouldBe true
        revision = CandidateRevision()
        session.candidateRevision shouldBe revision
        session.applyCandidateAction(0, false, ticket, true) shouldBe false
        seen shouldBe listOf(listOf(4, true, ticket, false), listOf(0, false, ticket, true))
    }
})
