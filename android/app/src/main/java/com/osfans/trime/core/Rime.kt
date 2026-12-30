/*
 * SPDX-FileCopyrightText: 2015 - 2025 Rime community
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.osfans.trime.core

import com.osfans.trime.unified.ImeDiagnostics

import com.osfans.trime.BuildConfig
import com.osfans.trime.core.data.DataManager
import com.osfans.trime.core.data.UserDataManager
import com.osfans.trime.data.opencc.OpenCCDictManager
import com.osfans.trime.data.prefs.AppPrefs
import com.osfans.trime.ime.core.InlinePreeditMode
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import timber.log.Timber
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.time.Duration.Companion.minutes

/**
 * Rime JNI and instance methods
 *
 * @see [librime](https://github.com/rime/librime)
 */
class Rime :
    RimeApi,
    RimeLifecycleOwner {
    private val lifecycleRegistry = RimeLifecycleRegistry()
    override val lifecycle get() = lifecycleRegistry

    override val messageFlow = messageFlow_.asSharedFlow()

    override val isReady: Boolean
        get() = lifecycle.currentState == RimeLifecycle.State.READY

    override var schemaCached = RimeSchema(".default")
        private set

    override var statusCached = StatusProto()
        private set

    override var compositionCached = CompositionProto()
        private set

    @Volatile
    override var candidateRevision = CandidateRevision()
        private set

    override var hasMenu: Boolean = false
        private set

    override var paging: Boolean = false
        private set

    private val dispatcher =
        RimeDispatcher(
            object : RimeDispatcher.RimeController {
                override fun nativeStartup() {
                    startRime(false)
                    lifecycleRegistry.emitEvent(RimeLifecycle.Event.ON_READY)
                }

                override fun nativeFinalize() {
                    exitRime()
                }
            },
        )

    private val lock = Mutex()

    private val inlinePreeditMode by AppPrefs.defaultInstance().general.inlinePreeditMode
    private val showAsciiSwitchTips by AppPrefs.defaultInstance().general.asciiSwitchTips

    private var asciiSwitchTipsJob: Job? = null
    private var isNullInputType = true
    private var lastAsciiTipsText = ""
    private var pagingMode = false

    init {
        if (lifecycle.currentState != RimeLifecycle.State.STOPPED) {
            throw IllegalStateException("Rime has already been created!")
        }
    }

    private suspend inline fun <T> withRimeContext(crossinline block: suspend () -> T): T = withContext(dispatcher) {
        block()
    }

    override suspend fun isEmpty(): Boolean = withRimeContext {
        // The native call returns an empty ID if a session is unavailable during deployment.
        val schema = getCurrentRimeSchema()
        schema.isEmpty() || schema == ".default"
    }

    override suspend fun deploy() = lock.withLock {
        val diagnostic = ImeDiagnostics.beginDeployment()
        var success = false
        try {
            UserDataManager.sync()
            val deployFinished = CompletableDeferred<Boolean>()
            val deployHandler: (RimeMessage<*>) -> Unit = { message ->
                if (message is RimeMessage.DeployMessage) {
                    when (message.data) {
                        RimeMessage.DeployMessage.State.Start -> Unit

                        RimeMessage.DeployMessage.State.Success -> {
                            deployFinished.complete(true)
                        }

                        RimeMessage.DeployMessage.State.Failure -> {
                            deployFinished.complete(false)
                        }
                    }
                }
            }
            registerRimeMessageHandler(deployHandler)
            try {
                withRimeContext {
                    exitRime()
                    startRime(true, diagnostic)
                }
                val success =
                    withContext(Dispatchers.IO) {
                        withTimeout(5.minutes) {
                            deployFinished.await()
                        }
                    }
                check(success) { "Rime deploy failed" }
            } finally {
                unregisterRimeMessageHandler(deployHandler)
            }
            success = true
        } finally {
            ImeDiagnostics.endDeployment(diagnostic, success)
        }
    }

    override suspend fun <T> withIdleUserDictionaries(block: () -> T): T = lock.withLock {
        withRimeContext {
            check(!com.osfans.trime.unified.PrivacyControls.keyboardActive) { "请先收起键盘，再操作词频。" }
            // The native session holds LevelDB open after the window is hidden.
            // Rime creates its next session lazily, after the dictionary operation.
            exitRime()
            startRime(false)
            block()
        }
    }

    override suspend fun updateConfig() = withRimeContext {
        exitRime()
        startRime(false)
    }

    override suspend fun syncUserData(): Boolean = lock.withLock {
        UserDataManager.sync()
        // RimeSyncUserData schedules maintenance asynchronously and returns once the
        // worker is started. Wait for DeployMessage so callers (e.g. export) only
        // proceed after sync/<installation_id>/ has been written.
        val syncFinished = CompletableDeferred<Boolean>()
        val syncHandler: (RimeMessage<*>) -> Unit = { message ->
            if (message is RimeMessage.DeployMessage) {
                when (message.data) {
                    RimeMessage.DeployMessage.State.Success -> syncFinished.complete(true)
                    RimeMessage.DeployMessage.State.Failure -> syncFinished.complete(false)
                    else -> {}
                }
            }
        }
        registerRimeMessageHandler(syncHandler)
        val syncOk =
            try {
                val started = withRimeContext { syncRimeUserData() }
                if (!started) {
                    false
                } else {
                    withContext(Dispatchers.IO) {
                        withTimeout(5.minutes) {
                            syncFinished.await()
                        }
                    }
                }
            } finally {
                unregisterRimeMessageHandler(syncHandler)
            }
        // Mirror the local user data dir back to the external tree, so the
        // userdb dumps written by the maintenance above are pushed out.
        return syncOk && UserDataManager.sync()
    }

    override suspend fun processKey(
        value: Int,
        modifiers: UInt,
        isVirtual: Boolean,
        trace: ImeDiagnostics.Action?,
    ): Boolean = withRimeContext {
        processKeyInner(value, modifiers.toInt(), isVirtual, trace)
    }

    override suspend fun processKey(
        value: KeyValue,
        modifiers: KeyModifiers,
        isVirtual: Boolean,
        trace: ImeDiagnostics.Action?,
    ): Boolean = withRimeContext {
        processKeyInner(value.value, modifiers.toInt(), isVirtual, trace)
    }

    override suspend fun appendMixedDigit(digit: Char): Boolean = withRimeContext {
        val status = getRimeStatus()
        if (digit !in '0'..'9' || !status.isComposing || status.isAsciiMode ||
            (status.schemaId != "rime_ice" && status.schemaId != "double_pinyin_flypy")
        ) return@withRimeContext false
        // This event is internal to the two Chinese schemas. A rejected digit is inserted by the panel.
        val modifiers = (KeyModifier.Control or KeyModifier.Mod3).toInt()
        processRimeKey(digit.code, modifiers).also { if (it) emitResponse() }
    }

    override suspend fun simulateKeySequence(sequence: String): Boolean = withRimeContext {
        if (simulateRimeKeySequence(sequence)) {
            val commit = getRimeCommit()
            val input = getRimeRawInput()
            if (!commit.text.isNullOrEmpty() || input.isNotEmpty()) {
                emitResponse(commit)
                true
            } else {
                emitResponse(CommitProto(sequence))
                false
            }
        } else {
            false
        }.also { Timber.d("simulateKeySequence ${if (it) "success" else "failed"}") }
    }

    override suspend fun selectCandidate(idx: Int, global: Boolean, trace: ImeDiagnostics.Action?): Boolean = withRimeContext {
        selectOnDispatcher(idx, global, trace)
    }

    // Both taps and the long-press panel preserve English abbreviation and spacing semantics.
    private fun selectOnDispatcher(idx: Int, global: Boolean, trace: ImeDiagnostics.Action?): Boolean {
        val letters = if (statusCached.schemaId == "melt_eng" && !statusCached.isAsciiMode &&
            !com.osfans.trime.unified.PrivacyControls.blocksHistory) getRimeRawInput() else ""
        return selectRimeCandidate(idx, global).also { selected ->
            if (selected && trace != null) {
                trace.via = "candidate"
                trace.index = idx.takeIf { global || trace.editor.page == 0 }
            }
            emitResponse(trace = trace, picked = selected, englishKeys = letters)
        }
    }

    override suspend fun deleteCandidate(idx: Int, global: Boolean): Boolean = withRimeContext {
        deleteRimeCandidate(idx, global).also { emitResponse() }
    }

    override suspend fun applyCandidateAction(
        idx: Int,
        global: Boolean,
        ticket: CandidateTicket,
        delete: Boolean,
    ): Boolean = withRimeContext {
        // Validate on the dispatcher that owns the menu. No suspension between
        // validation and selection. The editor still receives the native response.
        if (idx < 0 || !hasMenu || !ticket.matches(candidateRevision) ||
            com.osfans.trime.unified.PrivacyControls.blocksHistory
        ) return@withRimeContext false
        if (delete) {
            deleteRimeCandidate(idx, global).also { emitResponse() }
        } else {
            selectOnDispatcher(idx, global, null)
        }
    }

    override suspend fun changeCandidatePage(backward: Boolean, trace: ImeDiagnostics.Action?): Boolean = withRimeContext {
        changeRimeCandidatePage(backward).also { changed ->
            val delta = if (!changed || trace == null) 0 else if (backward) -1 else 1
            emitResponse(trace = trace, pageDelta = delta)
        }
    }

    override suspend fun moveCursorPos(position: Int) = withRimeContext {
        setRimeCaretPos(position)
        emitResponse()
    }

    override suspend fun availableSchemata(): Array<SchemaItem> = withRimeContext { getAvailableRimeSchemaList() }

    override suspend fun enabledSchemata(): Array<SchemaItem> = withRimeContext { getSelectedRimeSchemaList() }

    override suspend fun setEnabledSchemata(schemaIds: Array<String>) = withRimeContext { selectRimeSchemas(schemaIds) }

    override suspend fun selectedSchemata(): Array<SchemaItem> = withRimeContext { getRimeSchemaList() }

    override suspend fun selectVerifiedSchema(schemaId: String): Boolean = lock.withLock {
        withRimeContext {
            if (getCurrentRimeSchema() != schemaId) selectRimeSchema(schemaId)
            getCurrentRimeSchema() == schemaId
        }
    }

    override suspend fun selectedSchemaId(): String = withRimeContext { getCurrentRimeSchema() }

    override suspend fun selectSchema(schemaId: String) = withRimeContext { selectRimeSchema(schemaId) }

    override suspend fun currentSchema(): RimeSchema = withRimeContext {
        RimeSchema(getCurrentRimeSchema())
    }

    override suspend fun commitComposition(): Boolean = withRimeContext { commitRimeComposition().also { if (it) emitResponse() } }

    override suspend fun clearComposition() = withRimeContext {
        clearRimeComposition()
        emitResponse()
    }

    override suspend fun getRawInput(): String = withRimeContext {
        getRimeRawInput()
    }

    override suspend fun setRuntimeOption(
        option: String,
        value: Boolean,
    ): Unit = withRimeContext {
        setRimeOption(option, value)
    }

    override suspend fun getRuntimeOption(option: String): Boolean = withRimeContext {
        getRimeOption(option)
    }

    override suspend fun setNullInputType(value: Boolean) = withRimeContext {
        isNullInputType = value
    }

    override suspend fun getCandidates(
        startIndex: Int,
        limit: Int,
    ): Array<CandidateProto> = withRimeContext {
        getRimeCandidates(startIndex, limit)
    }

    override suspend fun setCandidatePagingMode(enabled: Boolean) = withRimeContext {
        pagingMode = enabled
        emitResponse()
    }

    private fun startRime(fullCheck: Boolean, diagnostic: ImeDiagnostics.Deployment? = null) {
        asciiSwitchTipsJob?.cancel()
        asciiSwitchTipsJob = null
        diagnostic?.advance(ImeDiagnostics.DeployStage.CONFIG)
        DataManager.sync()
        UserDataManager.ensureDefaultCustomConfig()
        val sharedDataDir = DataManager.sharedDataDir.absolutePath
        val userDataDir = UserDataManager.userDataDir.absolutePath
        Timber.d(
            """
            Starting rime with:
            sharedDataDir: $sharedDataDir
            userDataDir: $userDataDir
            fullCheck: $fullCheck
            """.trimIndent(),
        )
        diagnostic?.advance(ImeDiagnostics.DeployStage.COMPILE)
        startupRime(
            sharedDataDir,
            userDataDir,
            BuildConfig.BUILD_VERSION_NAME,
            fullCheck,
        )
    }

    private fun processKeyInner(value: Int, modifiers: Int, isVirtual: Boolean, trace: ImeDiagnostics.Action?): Boolean {
        val before = getRimeStatus()
        lastAsciiTipsText = asciiTipsText(before)
        val englishSpace = value == 0x20 && modifiers == 0 && before.isComposing &&
            before.schemaId == "melt_eng" && !before.isAsciiMode
        if (trace != null && value == 0x20) {
            trace.via = "space"
            trace.index = trace.editor.highlighted.takeIf { trace.editor.page == 0 }
        }
        val letters = if (englishSpace && !com.osfans.trime.unified.PrivacyControls.blocksHistory)
            getRimeRawInput() else ""
        val handled = processRimeKey(value, modifiers)
        if (handled && !before.isAsciiMode && !com.osfans.trime.unified.PrivacyControls.blocksHistory) {
            com.osfans.trime.unified.choice.LocalChoice.afterKey(before.schemaId, value, modifiers)
        }
        if (trace != null) ImeDiagnostics.key(trace, value, modifiers)
        val pageDelta = if (trace == null || !handled) 0 else when (value) {
            0xff55 -> -1
            0xff56 -> 1
            else -> 0
        }
        emitResponse(trace = trace, pageDelta = pageDelta, englishSpace = handled && englishSpace, englishKeys = letters)
        if (!handled) {
            handleRimeMessage(
                10, // RimeMessage.MessageType.Key,
                arrayOf(value, modifiers, isVirtual),
            )
        }
        return handled
    }

    private fun asciiTipsText(status: StatusProto): String = when {
        status.isAsciiMode -> "En"

        status.schemaName.isNotEmpty() && !status.schemaName.startsWith('.') ->
            status.schemaName.take(2)

        else -> ""
    }

    private fun emitResponse(commit: CommitProto? = null, trace: ImeDiagnostics.Action? = null,
        pageDelta: Int = 0, englishSpace: Boolean = false, picked: Boolean = false, englishKeys: String = "") {
        val response = getRimeResponse(pagingMode)
        if (trace != null) ImeDiagnostics.compose(trace, response, pageDelta)
        val selected = commit ?: response.commit
        val text = selected.text
        val result = if (englishSpace && !response.status.isComposing &&
            text != null && text.lastOrNull()?.isLetterOrDigit() == true) CommitProto(text + " ") else selected
        val englishPick = (picked || englishSpace) && !response.status.isComposing &&
            response.status.schemaId == "melt_eng" && !response.status.isAsciiMode && !result.text.isNullOrEmpty()
        handleRimeMessage(4, when {
            englishPick -> arrayOf(result, trace ?: Unit, true,
                com.osfans.trime.unified.EnglishTapSpacing.generatedAbbreviation(englishKeys, result.text.orEmpty()),
                if (englishSpace && englishKeys.isNotEmpty() && !getRimeOption("_suishen_private") &&
                    !getRimeOption("_suishen_disable_english_correction") && !getRimeOption("_suishen_keep_english_literal"))
                    com.osfans.trime.unified.EnglishCorrection.fromSpace(englishKeys, result.text.orEmpty()) ?: Unit
                else Unit)
            trace == null || result.text.isNullOrEmpty() -> arrayOf(result)
            else -> arrayOf(result, trace)
        })
        handlePreedit(response.composition)
        if (response.composition.length <= 0 && lastAsciiTipsText != asciiTipsText(response.status)) {
            showAsciiSwitchTips(response.status)
        }
        when (val candidates = response.candidates) {
            is Candidates.Paged -> handleRimeMessage(7, arrayOf(candidates))
            is Candidates.Bulk -> handleRimeMessage(9, arrayOf(candidates))
        }
        handleRimeMessage(8, arrayOf(response.status))
    }

    private fun handlePreedit(composition: CompositionProto) {
        val mode = if (isNullInputType) {
            InlinePreeditMode.DISABLE
        } else {
            inlinePreeditMode
        }
        val inlinePreedit = when (mode) {
            InlinePreeditMode.DISABLE -> ""
            InlinePreeditMode.COMPOSING_TEXT -> composition.preedit ?: ""
            InlinePreeditMode.COMMIT_TEXT_PREVIEW -> composition.commitTextPreview ?: ""
        }
        val composition = if (mode == InlinePreeditMode.COMPOSING_TEXT) {
            CompositionProto()
        } else {
            composition
        }
        handleRimeMessage(5, arrayOf(inlinePreedit))
        handleRimeMessage(6, arrayOf(composition))
    }

    private fun handleRimeMessage(it: RimeMessage<*>) {
        when (it) {
            is RimeMessage.SchemaMessage -> {
                candidateRevision = CandidateRevision()
                statusCached = getRimeStatus()
                schemaCached = RimeSchema(it.data.id)
            }

            is RimeMessage.OptionMessage -> {
                candidateRevision = CandidateRevision()
                // Option change won't trigger response update
                val status = getRimeStatus()
                statusCached = status
                updateSchemaCached(status)
                if (it.data.option == "ascii_mode") {
                    showAsciiSwitchTips(status)
                }
            }

            is RimeMessage.DeployMessage -> {
                if (it.data == RimeMessage.DeployMessage.State.Start) {
                    OpenCCDictManager.buildOpenCCDict()
                }
            }

            is RimeMessage.CompositionMessage -> {
                val composition = it.data
                compositionCached = composition
            }

            is RimeMessage.PagedCandidatesMessage -> {
                candidateRevision = CandidateRevision(it.data)
                val paged = it.data
                paging = paged.hasPrevPage
                hasMenu = paged.candidates.isNotEmpty()
            }

            is RimeMessage.BulkCandidatesMessage -> {
                candidateRevision = CandidateRevision()
                hasMenu = it.data.candidates.isNotEmpty()
            }

            is RimeMessage.StatusMessage -> {
                statusCached = it.data
                updateSchemaCached(it.data)
            }

            else -> {}
        }
    }

    private fun updateSchemaCached(status: StatusProto) {
        val (schemaId, schemaName) = status
        // Engine response update won't send SchemaMessage, but usually update RimeStatus
        if (schemaId != schemaCached.schemaId) {
            schemaCached = RimeSchema(schemaId)
            // notify downstream consumers that schema has changed
            messageFlow_.tryEmit(
                RimeMessage.SchemaMessage(
                    SchemaItem(schemaId, schemaName),
                ),
            )
        }
    }

    private fun showAsciiSwitchTips(status: StatusProto) {
        if (!showAsciiSwitchTips) return
        val tipsText = asciiTipsText(status)
        if (tipsText.isEmpty()) return

        lastAsciiTipsText = tipsText

        val tips = CompositionProto(tipsText)
        messageFlow_.tryEmit(RimeMessage.CompositionMessage(tips))
        compositionCached = tips
        asciiSwitchTipsJob?.cancel()
        asciiSwitchTipsJob = lifecycleScope.launch {
            delay(1000L)
            val tipJob = coroutineContext[Job]
            // Even a read can create the native session. Keep it on rime-main.
            dispatcher.enqueueIfRunning {
                if (isReady && asciiSwitchTipsJob === tipJob && compositionCached === tips) {
                    val context = getRimeContext()
                    handleRimeMessage(6, arrayOf(context.composition))
                }
            }
        }
    }

    /**
     * Start the native Rime dispatcher when storage is ready and the lifecycle is stopped.
     *
     * @return true when startup was accepted; false when storage is unavailable or the
     * lifecycle was not stopped.
     */
    fun startup(): Boolean {
        if (!UserDataManager.isStorageAvailable()) {
            Timber.w("Skip starting rime: storage not available!")
            return false
        }
        if (lifecycle.currentState != RimeLifecycle.State.STOPPED) {
            Timber.w("Skip starting rime: not at stopped state!")
            return false
        }
        registerRimeMessageHandler(::handleRimeMessage)
        lifecycleRegistry.emitEvent(RimeLifecycle.Event.ON_START)
        dispatcher.start()
        return true
    }

    fun finalize() {
        if (lifecycle.currentState != RimeLifecycle.State.READY) {
            Timber.w("Skip stopping rime: not at ready state!")
            return
        }
        lifecycleRegistry.emitEvent(RimeLifecycle.Event.ON_STOP)
        Timber.i("Rime finalize()")
        dispatcher.stop().let {
            if (it.isNotEmpty()) {
                Timber.w("${it.size} job(s) didn't get a chance to run!")
            }
        }
        lifecycleRegistry.emitEvent(RimeLifecycle.Event.ON_STOPPED)
        candidateRevision = CandidateRevision()
        unregisterRimeMessageHandler(::handleRimeMessage)
    }

    companion object {
        private val messageFlow_ =
            MutableSharedFlow<RimeMessage<*>>(
                extraBufferCapacity = 15,
                onBufferOverflow = BufferOverflow.DROP_OLDEST,
            )

        private val rimeMessageHandlers = CopyOnWriteArrayList<(RimeMessage<*>) -> Unit>()

        init {
            System.loadLibrary("rime_jni")
        }

        // init
        @JvmStatic
        external fun startupRime(
            sharedDir: String,
            userDir: String,
            versionName: String,
            fullCheck: Boolean,
        )

        @JvmStatic
        external fun exitRime()

        @JvmStatic
        external fun deployRimeSchemaFile(schemaFile: String): Boolean

        @JvmStatic
        external fun deployRimeConfigFile(
            fileName: String,
            versionKey: String,
        ): Boolean

        @JvmStatic
        external fun syncRimeUserData(): Boolean

        // input
        @JvmStatic
        external fun processRimeKey(
            keycode: Int,
            mask: Int,
        ): Boolean

        @JvmStatic
        external fun commitRimeComposition(): Boolean

        @JvmStatic
        external fun clearRimeComposition()

        // output
        @JvmStatic
        external fun getRimeCommit(): CommitProto

        @JvmStatic
        external fun getRimeContext(): ContextProto

        @JvmStatic
        external fun getRimeStatus(): StatusProto

        // runtime options
        @JvmStatic
        external fun setRimeOption(
            option: String,
            value: Boolean,
        )

        @JvmStatic
        external fun getRimeOption(option: String): Boolean

        @JvmStatic
        external fun getRimeSchemaList(): Array<SchemaItem>

        @JvmStatic
        external fun getCurrentRimeSchema(): String

        @JvmStatic
        external fun selectRimeSchema(schemaId: String): Boolean

        // testing
        @JvmStatic
        external fun simulateRimeKeySequence(keySequence: String): Boolean

        @JvmStatic
        external fun getRimeRawInput(): String

        @JvmStatic
        external fun getRimeCaretPos(): Int

        @JvmStatic
        external fun setRimeCaretPos(caretPos: Int)

        @JvmStatic
        external fun selectRimeCandidate(index: Int, global: Boolean): Boolean

        @JvmStatic
        external fun deleteRimeCandidate(index: Int, global: Boolean): Boolean

        @JvmStatic
        external fun changeRimeCandidatePage(backward: Boolean): Boolean

        @JvmStatic
        external fun getAvailableRimeSchemaList(): Array<SchemaItem>

        @JvmStatic
        external fun getSelectedRimeSchemaList(): Array<SchemaItem>

        @JvmStatic
        external fun selectRimeSchemas(schemaIds: Array<String>): Boolean

        @JvmStatic
        external fun getRimeCandidates(
            startIndex: Int,
            limit: Int,
        ): Array<CandidateProto>

        @JvmStatic
        external fun getRimeResponse(pagingMode: Boolean): RimeResponse

        @JvmStatic
        fun handleRimeMessage(
            type: Int,
            params: Array<Any>,
        ) {
            val message = RimeMessage.nativeCreate(type, params)
            Timber.d("Handling ${message.messageType}")
            rimeMessageHandlers.forEach { it.invoke(message) }
            messageFlow_.tryEmit(message)
        }

        internal fun registerRimeMessageHandler(handler: (RimeMessage<*>) -> Unit) {
            if (rimeMessageHandlers.contains(handler)) return
            rimeMessageHandlers.add(handler)
        }

        internal fun unregisterRimeMessageHandler(handler: (RimeMessage<*>) -> Unit) {
            rimeMessageHandlers.remove(handler)
        }
    }
}
