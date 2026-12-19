package com.kuki.agent.core

import android.content.Context
import android.os.VibrationEffect
import android.os.Vibrator
import com.kuki.agent.control.ActionExecutor
import com.kuki.agent.control.AikoAccessibilityService
import com.kuki.agent.control.CapsuleState
import com.kuki.agent.control.OverlayPill
import com.kuki.agent.system.ActingService
import com.kuki.agent.voice.Speaker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.UUID

enum class Phase { IDLE, LISTENING, THINKING, CONFIRMING, ACTING }

data class PendingConfirmation(
    val commandId: String,
    val command: String,
    val source: String,
    val plan: BrainPlan,
    val risk: Risk,
    val expectedPackage: String?,
    val screenAppLabel: String,
    val conversationTitle: String?,
    val expiresAtMs: Long,
    val startedAt: Long
)

data class EngineState(
    val phase: Phase = Phase.IDLE,
    val transcript: String = "",
    val level: Float = 0f,
    val onlineRecognition: Boolean = false,
    val lastCommand: String = "",
    val lastReply: String = "",
    val error: String? = null,
    val errorAction: String? = null, // settings|setup|retry
    val checklist: List<Pair<String, Boolean?>> = emptyList(), // label, null=pending
    val pending: PendingConfirmation? = null,
    val brainReachable: Boolean? = null,
    val speaking: Boolean = false
)

object Engine {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val _state = MutableStateFlow(EngineState())
    val state: StateFlow<EngineState> = _state.asStateFlow()

    private lateinit var appContext: Context
    lateinit var settingsStore: SettingsStore
        private set
    private val brain = BrainClient()
    private var speaker: Speaker? = null
    private var executor: ActionExecutor? = null
    private var job: Job? = null
    private var expiryJob: Job? = null

    fun init(context: Context) {
        if (::appContext.isInitialized) return
        appContext = context.applicationContext
        settingsStore = SettingsStore(appContext)
        speaker = Speaker(appContext).apply {
            onSpeakingChanged = { speaking ->
                _state.update { it.copy(speaking = speaking) }
                scope.launch { syncCapsule() }
            }
        }
        executor = ActionExecutor(appContext)
        scope.launch {
            val s = settingsStore.current()
            _state.update { it.copy(brainReachable = brain.health(s.endpoint)) }
        }
        // Capsule + indicator always mirror real phase/speaking state.
        scope.launch {
            var last: Pair<Phase, Boolean>? = null
            _state.collect { st ->
                val key = st.phase to st.speaking
                if (key != last) { last = key; syncCapsule() }
            }
        }
    }


    /** Capsule mirrors real state only; idle/stopped removes it. */
    private suspend fun syncCapsule() {
        if (!::appContext.isInitialized) return
        val st = _state.value
        val name = try { settingsStore.current().assistantName } catch (e: Exception) { "Aiko" }
        val capsule = when {
            st.phase == Phase.LISTENING -> CapsuleState.LISTENING
            st.phase == Phase.THINKING -> CapsuleState.THINKING
            st.phase == Phase.ACTING -> CapsuleState.ACTING
            st.phase == Phase.CONFIRMING -> CapsuleState.CONFIRMING
            st.speaking -> CapsuleState.SPEAKING
            else -> null
        }
        if (capsule == null) OverlayPill.hide()
        else OverlayPill.showState(appContext, name, capsule) { requestStop() }
    }
    private fun syncCapsuleAsync() { scope.launch { syncCapsule() } }

    fun setListening(transcript: String = "", online: Boolean = false) {
        _state.update { it.copy(phase = Phase.LISTENING, transcript = transcript,
            onlineRecognition = online, error = null) }
        syncCapsuleAsync()
    }
    fun updateTranscript(t: String) { _state.update { it.copy(transcript = t) } }
    fun updateLevel(l: Float) { OverlayPill.level = l; _state.update { it.copy(level = l) } }
    fun setIdle() {
        if (_state.value.phase == Phase.LISTENING) {
            _state.update { it.copy(phase = Phase.IDLE, transcript = "", level = 0f) }
            syncCapsuleAsync()
        }
    }
    fun showError(message: String, action: String? = null) {
        _state.update { it.copy(phase = Phase.IDLE, error = message, errorAction = action) }
        syncCapsuleAsync()
    }
    fun clearError() { _state.update { it.copy(error = null, errorAction = null) } }

    fun requestStop() {
        executor?.requestStop()
        speaker?.stop()
        if (_state.value.phase == Phase.THINKING) {
            job?.cancel()
            _state.update { it.copy(phase = Phase.IDLE, lastReply = "Stopped.") }
        }
    }

    fun runCommand(command: String, source: String) {
        val cmd = command.trim()
        if (cmd.isEmpty()) return
        if (_state.value.phase == Phase.ACTING || _state.value.phase == Phase.CONFIRMING) return
        job?.cancel()
        job = scope.launch { runCommandInternal(cmd, source) }
    }

    private suspend fun runCommandInternal(command: String, source: String) {
        val settings = settingsStore.current()
        val apiKey = settingsStore.apiKey()
        val commandId = UUID.randomUUID().toString()
        val startedAt = System.currentTimeMillis()
        _state.update { it.copy(phase = Phase.THINKING, lastCommand = command,
            error = null, checklist = emptyList(), transcript = "") }
        syncCapsule()

        val service = AikoAccessibilityService.instance
        val snapshot = service?.snapshot()
        val expectedPackage = snapshot?.packageName?.takeIf { it != appContext.packageName }

        // Brain first (if key present); local fallback on unreachable/empty.
        var plan: BrainPlan? = null
        var brainError: String? = null
        var brainErrorAction: String? = null
        if (apiKey.isNullOrBlank()) {
            brainError = "Add your API key in Settings so Aiko can reach your brain."
            brainErrorAction = "settings"
        } else {
            when (val result = brain.agent(settings.endpoint, apiKey, commandId, command, snapshot, apiKey)) {
                is BrainResult.Plan -> {
                    plan = result.plan
                    _state.update { it.copy(brainReachable = true) }
                }
                is BrainResult.HttpError -> {
                    brainError = result.message
                    brainErrorAction = if (result.code == 401) "settings" else "retry"
                    _state.update { it.copy(brainReachable = false) }
                }
                is BrainResult.Unreachable -> {
                    brainError = result.message
                    brainErrorAction = "retry"
                    _state.update { it.copy(brainReachable = false) }
                }
            }
        }

        val local = LocalIntentParser.parse(command)
        var usedLocal = false
        if (plan == null || (plan.actions.isEmpty() && local != null &&
                !LocalIntentParser.isChatQuestion(command))) {
            if (local != null) {
                plan = if (plan != null && plan.actions.isEmpty() && brainError == null) local
                       else local.copy(reply = local.reply)
                usedLocal = true
            }
        }

        if (plan == null) {
            val msg = brainError ?: "I didn't understand that. Try \"Open WhatsApp\" or \"Scroll down\"."
            finishWithHistory(commandId, command, source, startedAt, "Failed",
                msg, Risk.SAFE, emptyList(), emptyList(), "")
            _state.update { it.copy(phase = Phase.IDLE, error = msg,
                errorAction = brainErrorAction, lastReply = "") }
            speakIfEnabled(msg, settings)
            return
        }

        val finalPlan = plan
        // Chat-only reply
        if (finalPlan.actions.isEmpty()) {
            val reply = Scrub.scrubText(finalPlan.reply, apiKey)
            finishWithHistory(commandId, command, source, startedAt, "Chat",
                reply, Risk.SAFE, emptyList(), emptyList(), finalPlan.provider ?: "")
            _state.update { it.copy(phase = Phase.IDLE, lastReply = reply) }
            speakIfEnabled(reply, settings)
            return
        }

        // App-side risk re-classification (upgrade only)
        val appRisk = Safety.classify(finalPlan.actions, expectedPackage, command)
        val risk = finalPlan.risk.max(appRisk)
        val actions = Safety.validatePlan(finalPlan.actions, risk)
        val effectivePlan = finalPlan.copy(actions = actions, risk = risk)

        // Send whitelist check
        val whitelisted = risk == Risk.EXTERNAL && Safety.isSendPlan(actions) &&
            isWhitelisted(settings, snapshot)

        if (risk != Risk.SAFE && !whitelisted) {
            val expires = effectivePlan.confirmationExpiresAtMs
                ?: (System.currentTimeMillis() + 60_000)
            val pending = PendingConfirmation(
                commandId = commandId, command = command, source = source,
                plan = effectivePlan, risk = risk,
                expectedPackage = expectedPackage,
                screenAppLabel = snapshot?.appLabel ?: "this app",
                conversationTitle = snapshot?.conversationTitle,
                expiresAtMs = expires, startedAt = startedAt
            )
            _state.update { it.copy(phase = Phase.CONFIRMING, pending = pending,
                lastReply = effectivePlan.reply) }
            expiryJob?.cancel()
            expiryJob = scope.launch {
                val wait = (expires - System.currentTimeMillis()).coerceAtLeast(0)
                delay(wait)
                if (_state.value.pending?.commandId == commandId) {
                    expirePending()
                }
            }
            return
        }

        executePlan(commandId, command, source, startedAt, effectivePlan, risk,
            expectedPackage, usedLocal, whitelisted)
    }

    private fun isWhitelisted(settings: AikoSettings, snapshot: ScreenSnapshot?): Boolean {
        if (snapshot == null || settings.sendWhitelist.isEmpty()) return false
        val pkg = snapshot.packageName
        val title = snapshot.conversationTitle ?: return false
        return settings.sendWhitelist.any { entry ->
            val parts = entry.split("|", limit = 2)
            parts.size == 2 && parts[0] == pkg &&
                (parts[1] == "*" || parts[1].equals(title, ignoreCase = true))
        }
    }

    fun confirmPending(alwaysAllowChat: Boolean = false) {
        val pending = _state.value.pending ?: return
        expiryJob?.cancel()
        _state.update { it.copy(pending = null) }
        job = scope.launch {
            if (alwaysAllowChat && pending.expectedPackage != null &&
                !pending.conversationTitle.isNullOrBlank()) {
                val s = settingsStore.current()
                settingsStore.update {
                    it.copy(sendWhitelist = s.sendWhitelist +
                        "${pending.expectedPackage}|${pending.conversationTitle}")
                }
            }
            executePlan(pending.commandId, pending.command, pending.source,
                pending.startedAt, pending.plan, pending.risk,
                pending.expectedPackage, usedLocal = false, whitelisted = false,
                confirmed = true)
        }
    }

    fun cancelPending() {
        val pending = _state.value.pending ?: return
        expiryJob?.cancel()
        _state.update { it.copy(pending = null, phase = Phase.IDLE,
            lastReply = "Cancelled. Nothing was sent.") }
        scope.launch {
            finishWithHistory(pending.commandId, pending.command, pending.source,
                pending.startedAt, "Cancelled", "Cancelled by you.", pending.risk,
                pending.plan.actions, emptyList(), pending.plan.provider ?: "")
            logConfirm(pending, "cancelled")
        }
    }

    private fun expirePending() {
        val pending = _state.value.pending ?: return
        _state.update { it.copy(pending = null, phase = Phase.IDLE,
            lastReply = "That plan expired — ask again.") }
        scope.launch {
            finishWithHistory(pending.commandId, pending.command, pending.source,
                pending.startedAt, "Expired", "Plan expired before confirmation.",
                pending.risk, pending.plan.actions, emptyList(), pending.plan.provider ?: "")
            logConfirm(pending, "expired")
        }
    }

    private suspend fun logConfirm(pending: PendingConfirmation, outcome: String) {
        val s = settingsStore.current()
        brain.confirmLog(s.endpoint, settingsStore.apiKey(), pending.commandId,
            pending.plan.confirmationToken, outcome, pending.plan.actions,
            pending.plan.confirmationExpiresAtMs)
    }

    private suspend fun executePlan(
        commandId: String, command: String, source: String, startedAt: Long,
        plan: BrainPlan, risk: Risk, expectedPackage: String?,
        usedLocal: Boolean, whitelisted: Boolean, confirmed: Boolean = false
    ) {
        val settings = settingsStore.current()
        val apiKey = settingsStore.apiKey()
        val exec = executor ?: return
        exec.reset()
        val journal = mutableListOf<JournalEntry>()
        _state.update { it.copy(phase = Phase.ACTING,
            checklist = plan.actions.map { a -> a.describe() to null },
            lastReply = plan.reply) }
        ActingService.start(appContext, settings.assistantName)
        OverlayPill.show(appContext, settings.assistantName) { requestStop() }
        vibrate(30)

        val result = try {
            exec.execute(plan.actions, risk, expectedPackage) { entry ->
                journal.add(entry)
                _state.update { st ->
                    val list = st.checklist.toMutableList()
                    if (entry.index in list.indices) {
                        list[entry.index] = list[entry.index].first to entry.ok
                    }
                    st.copy(checklist = list)
                }
                // Journal persisted as each action completes
                scope.launch {
                    upsertHistory(commandId, command, source, startedAt,
                        if (entry.ok) "Acting" else "Failed", plan.reply, risk,
                        plan.actions, journal.toList(), plan.provider ?: "")
                }
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            "Failed"
        }

        syncCapsule()
        ActingService.stop(appContext)

        val failedStep = journal.firstOrNull { !it.ok }
        val reply = when {
            result == "Stopped" -> "Stopped."
            result == "Failed" && failedStep != null ->
                failedStep.detail.ifBlank { "That didn't work." }
            whitelisted -> plan.reply + " (whitelisted send)"
            usedLocal -> plan.reply
            else -> plan.reply
        }
        val cleanReply = Scrub.scrubText(reply, apiKey)
        finishWithHistory(commandId, command, source, startedAt, result,
            cleanReply, risk, plan.actions, journal, plan.provider ?: "")
        _state.update { it.copy(phase = Phase.IDLE, lastReply = cleanReply,
            error = if (result == "Failed") cleanReply else null,
            errorAction = if (result == "Failed") "retry" else null) }
        speakIfEnabled(cleanReply, settings)
        if (confirmed) {
            brain.confirmLog(settings.endpoint, apiKey, commandId,
                plan.confirmationToken, if (result == "Done") "executed" else result.lowercase(),
                plan.actions, plan.confirmationExpiresAtMs)
        }
        vibrate(if (result == "Done") 40 else 80)
    }

    private val historyMutex = Mutex()
    private var historyRowId: Long = -1
    private var historyCommandId: String = ""

    private suspend fun upsertHistory(
        commandId: String, command: String, source: String, startedAt: Long,
        result: String, reply: String, risk: Risk,
        actions: List<AikoAction>, journal: List<JournalEntry>, provider: String
    ) {
        historyMutex.withLock {
            val apiKey = settingsStore.apiKey()
            val dao = AikoDatabase.get(appContext).historyDao()
            val entry = HistoryEntry(
                id = if (historyCommandId == commandId) historyRowId.coerceAtLeast(0) else 0,
                commandId = commandId,
                command = Scrub.scrubText(command, apiKey),
                source = source, startedAt = startedAt,
                durationMs = System.currentTimeMillis() - startedAt,
                result = result, reply = Scrub.scrubText(reply, apiKey),
                risk = risk.name.lowercase(),
                actionsJson = JournalEntry.actionsToJson(actions),
                journalJson = JournalEntry.listToJson(journal),
                provider = provider
            )
            if (historyCommandId == commandId && historyRowId > 0) {
                dao.update(entry)
            } else {
                historyRowId = dao.insert(entry)
                historyCommandId = commandId
                dao.trim()
            }
    
        }
    }

    private suspend fun finishWithHistory(
        commandId: String, command: String, source: String, startedAt: Long,
        result: String, reply: String, risk: Risk,
        actions: List<AikoAction>, journal: List<JournalEntry>, provider: String
    ) {
        upsertHistory(commandId, command, source, startedAt, result, reply, risk,
            actions, journal, provider)
    }

    fun speak(text: String) {
        scope.launch {
            val s = settingsStore.current()
            speaker?.speak(text, s.voiceSpeed)
        }
    }

    private fun speakIfEnabled(text: String, settings: AikoSettings) {
        if (settings.speakReplies) speaker?.speak(text, settings.voiceSpeed)
    }

    fun testConnection(onResult: (Boolean, String) -> Unit) {
        scope.launch {
            val s = settingsStore.current()
            val ok = brain.health(s.endpoint)
            _state.update { it.copy(brainReachable = ok) }
            onResult(ok, if (ok) "Brain reachable." else "Couldn't reach your brain at that endpoint.")
        }
    }

    private fun vibrate(ms: Long) {
        try {
            val v = appContext.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
            v.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE))
        } catch (e: Exception) {}
    }
}
