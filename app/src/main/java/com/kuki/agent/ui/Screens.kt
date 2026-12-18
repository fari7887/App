package com.kuki.agent.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kuki.agent.control.AikoAccessibilityService
import com.kuki.agent.core.AikoSettings
import com.kuki.agent.core.Engine
import com.kuki.agent.core.Phase
import com.kuki.agent.core.Risk
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

enum class Tab { CONTROL, HISTORY, SETUP, SETTINGS }
enum class Pushed { NONE, DETAIL, ABOUT, CAPABILITY }

@Composable
fun AikoAppRoot(settings: AikoSettings, startListeningSignal: Int,
                onMicTap: (String) -> Unit, onStopListening: () -> Unit) {
    val c = LocalAikoColors.current
    val engine by Engine.state.collectAsState()
    var tab by remember { mutableStateOf(Tab.CONTROL) }
    var pushed by remember { mutableStateOf(Pushed.NONE) }
    var detailId by remember { mutableStateOf<Long?>(null) }
    var splashDone by remember { mutableStateOf(false) }
    var replayOnboarding by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) { delay(650); splashDone = true }
    LaunchedEffect(startListeningSignal) {
        if (startListeningSignal > 0) {
            tab = Tab.CONTROL; pushed = Pushed.NONE
            delay(350)
            onMicTap("tile")
        }
    }

    Box(Modifier.fillMaxSize().background(c.background)) {
        when {
            !splashDone -> SplashScreen(settings.assistantName)
            !settings.onboardingDone || replayOnboarding -> OnboardingScreen(
                assistantName = settings.assistantName,
                onDone = {
                    replayOnboarding = false
                    scope.launch {
                        Engine.settingsStore.update { it.copy(onboardingDone = true) }
                    }
                    tab = Tab.SETUP
                }
            )
            else -> {
                Box(Modifier.fillMaxSize()) {
                    Box(Modifier.fillMaxSize().padding(bottom = 104.dp)) {
                        when {
                            pushed == Pushed.DETAIL && detailId != null ->
                                ActionDetailScreen(detailId!!,
                                    onBack = { pushed = Pushed.NONE },
                                    onRunAgain = { cmd ->
                                        pushed = Pushed.NONE; tab = Tab.CONTROL
                                        Engine.runCommand(cmd, "type")
                                    })
                            pushed == Pushed.ABOUT -> AboutScreen(settings,
                                onBack = { pushed = Pushed.NONE },
                                onReplay = { replayOnboarding = true; pushed = Pushed.NONE },
                                onCapability = { pushed = Pushed.CAPABILITY })
                            pushed == Pushed.CAPABILITY -> CapabilityScreen(
                                onBack = { pushed = Pushed.NONE },
                                onRun = { cmd ->
                                    pushed = Pushed.NONE; tab = Tab.CONTROL
                                    Engine.runCommand(cmd, "chip")
                                })
                            tab == Tab.CONTROL -> ControlScreen(settings,
                                onMicTap = { onMicTap("voice") },
                                onStopListening = onStopListening,
                                onGoSetup = { tab = Tab.SETUP },
                                onGoSettings = { tab = Tab.SETTINGS })
                            tab == Tab.HISTORY -> HistoryScreen(
                                onOpenDetail = { id -> detailId = id; pushed = Pushed.DETAIL },
                                onGoControl = { tab = Tab.CONTROL })
                            tab == Tab.SETUP -> SetupScreen(settings,
                                onGoSettings = { tab = Tab.SETTINGS },
                                onTryCommand = { tab = Tab.CONTROL; onMicTap("voice") })
                            tab == Tab.SETTINGS -> SettingsScreen(settings,
                                onAbout = { pushed = Pushed.ABOUT })
                        }
                    }
                    Box(Modifier.align(Alignment.BottomCenter)) {
                        BottomBar(tab, onMic = { tab = Tab.CONTROL; pushed = Pushed.NONE; onMicTap("voice") }) { selected ->
                            tab = selected; pushed = Pushed.NONE
                        }
                    }
                }
            }
        }

        // Confirmation sheet
        engine.pending?.let { pending ->
            ConfirmationSheet(pending = pending)
        }
    }
}

@Composable
fun SplashScreen(name: String) {
    val c = LocalAikoColors.current
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center) {
        Orb(150)
        Spacer(Modifier.height(30.dp))
        Text(name, color = c.textPrimary, fontFamily = Inter, fontSize = 48.sp,
            fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp)
        Spacer(Modifier.height(8.dp))
        Text("Your brain. Your phone. Your voice.", color = c.textSecondary,
            fontFamily = Inter, fontSize = 16.sp)
    }
}

@Composable
fun BottomBar(tab: Tab, onMic: () -> Unit, onSelect: (Tab) -> Unit) {
    val c = LocalAikoColors.current
    val haptics = LocalHapticFeedback.current
    Box(
        Modifier.fillMaxWidth().navigationBarsPadding()
            .padding(horizontal = 18.dp, vertical = 12.dp),
        contentAlignment = Alignment.BottomCenter
    ) {
        Row(
            Modifier.fillMaxWidth()
                .shadow(24.dp, RoundedCornerShape(34.dp),
                    ambientColor = c.shadow.copy(alpha = 0.22f),
                    spotColor = c.shadow.copy(alpha = 0.22f))
                .clip(RoundedCornerShape(34.dp))
                .background(
                    if (c.dark) Color(0xFF17171F).copy(alpha = 0.94f)
                    else Color.White.copy(alpha = 0.94f)
                )
                .padding(horizontal = 10.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TabItem("Control", Icons.Filled.Home, tab == Tab.CONTROL) {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onSelect(Tab.CONTROL)
            }
            TabItem("History", Icons.Filled.Check, tab == Tab.HISTORY) {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onSelect(Tab.HISTORY)
            }
            Spacer(Modifier.width(72.dp))
            TabItem("Setup", MicIcon, tab == Tab.SETUP) {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onSelect(Tab.SETUP)
            }
            TabItem("Settings", Icons.Filled.Settings, tab == Tab.SETTINGS) {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onSelect(Tab.SETTINGS)
            }
        }
        // Raised gradient mic — the one action that matters most.
        Box(
            Modifier.offset(y = (-26).dp).size(68.dp)
                .shadow(18.dp, CircleShape,
                    ambientColor = Color(0xFF7C5CFF).copy(alpha = 0.45f),
                    spotColor = Color(0xFF7C5CFF).copy(alpha = 0.45f))
                .clip(CircleShape).background(OrbGradient)
                .clickable {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress); onMic()
                },
            contentAlignment = Alignment.Center
        ) {
            Icon(MicIcon, contentDescription = "Tap and speak", tint = Color.White,
                modifier = Modifier.size(30.dp))
        }
    }
}

@Composable
fun TabItem(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector,
            selected: Boolean, onClick: () -> Unit) {
    val c = LocalAikoColors.current
    Column(horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.clip(RoundedCornerShape(22.dp))
            .background(if (selected) c.pastelLavender else Color.Transparent)
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 8.dp)) {
        Icon(icon, contentDescription = label,
            tint = if (selected) c.accent else c.textSecondary,
            modifier = Modifier.size(24.dp))
        Spacer(Modifier.height(2.dp))
        Text(label, color = if (selected) c.accent else c.textSecondary,
            fontFamily = Inter, fontSize = 11.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal)
    }
}

@Composable
fun OnboardingScreen(assistantName: String, onDone: () -> Unit) {
    val c = LocalAikoColors.current
    var page by remember { mutableIntStateOf(0) }
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()
        .padding(horizontal = 22.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            if (page < 2) TextLink("Skip") { onDone() }
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center) {
            Orb(170)
            Spacer(Modifier.height(36.dp))
            when (page) {
                0 -> {
                    Text("Meet $assistantName.", color = c.textPrimary, fontFamily = Inter,
                        fontSize = 44.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp,
                        textAlign = TextAlign.Center)
                    Spacer(Modifier.height(14.dp))
                    Text("Your own voice assistant, powered by your own brain.",
                        color = c.textSecondary, fontFamily = Inter, fontSize = 17.sp,
                        textAlign = TextAlign.Center)
                }
                1 -> {
                    Text("Your phone, by voice.", color = c.textPrimary, fontFamily = Inter,
                        fontSize = 44.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp,
                        textAlign = TextAlign.Center)
                    Spacer(Modifier.height(14.dp))
                    Text("Say it, and $assistantName opens apps, taps, types and scrolls for you.",
                        color = c.textSecondary, fontFamily = Inter, fontSize = 17.sp,
                        textAlign = TextAlign.Center)
                    Spacer(Modifier.height(24.dp))
                    listOf("\"Open WhatsApp\"", "\"Scroll down\"", "\"Type Assalamualaikum\"")
                        .forEach { example ->
                            Box(Modifier.padding(vertical = 5.dp)
                                .clip(RoundedCornerShape(980.dp)).background(c.surface)
                                .padding(horizontal = 18.dp, vertical = 11.dp)) {
                                Text(example, color = c.textPrimary, fontFamily = Inter,
                                    fontSize = 16.sp)
                            }
                        }
                }
                else -> {
                    Text("Your brain. Your data.", color = c.textPrimary, fontFamily = Inter,
                        fontSize = 44.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp,
                        textAlign = TextAlign.Center)
                    Spacer(Modifier.height(14.dp))
                    Text("Your commands and the labels on your screen go to your own API. " +
                        "Your API may pass them to an AI provider to think — that's your " +
                        "server, your choice. Speech recognition runs on this phone when " +
                        "possible; if not, Android may send your voice to its recognition " +
                        "service, and $assistantName will tell you. Your API key never " +
                        "leaves this phone except to your API. Nothing runs without a " +
                        "command from you.",
                        color = c.textSecondary, fontFamily = Inter, fontSize = 17.sp,
                        lineHeight = 25.sp, textAlign = TextAlign.Center)
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
            repeat(3) { i ->
                Box(Modifier.padding(4.dp).size(if (i == page) 10.dp else 8.dp)
                    .clip(CircleShape)
                    .background(if (i == page) c.accent else c.hairline))
            }
        }
        Spacer(Modifier.height(22.dp))
        PrimaryPill(if (page < 2) "Continue" else "Get started",
            modifier = Modifier.fillMaxWidth()) {
            if (page < 2) page++ else onDone()
        }
        Spacer(Modifier.height(18.dp))
    }
}

@Composable
fun ControlScreen(settings: AikoSettings, onMicTap: () -> Unit,
                  onStopListening: () -> Unit, onGoSetup: () -> Unit,
                  onGoSettings: () -> Unit) {
    val c = LocalAikoColors.current
    val engine by Engine.state.collectAsState()
    var typed by remember { mutableStateOf("") }
    val controlsOn = AikoAccessibilityService.isRunning()

    if (engine.phase == Phase.LISTENING) {
        ListeningView(settings.assistantName, engine.transcript, engine.level,
            engine.onlineRecognition, onStopListening)
        return
    }

    Column(Modifier.fillMaxSize().statusBarsPadding()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 22.dp)) {
        Spacer(Modifier.height(18.dp))
        Text("Hey, I'm ${settings.assistantName}", color = c.textPrimary,
            fontFamily = Inter, fontSize = 34.sp, fontWeight = FontWeight.Bold,
            letterSpacing = (-0.4).sp)
        Spacer(Modifier.height(6.dp))
        Text(when (engine.phase) {
            Phase.THINKING -> "Thinking…"
            Phase.ACTING -> "Working on it…"
            Phase.CONFIRMING -> "Waiting for your confirmation"
            else -> "Ready when you are."
        }, color = c.textSecondary, fontFamily = Inter, fontSize = 17.sp)
        Spacer(Modifier.height(20.dp))
        PremiumBanner(
            title = when (engine.brainReachable) {
                true -> "Brain connected"; false -> "Brain unreachable"
                null -> "Connecting to your brain…"
            },
            subtitle = if (controlsOn) "Controls on · tap the mic and speak"
                else "Controls are off · tap to finish setup",
            ok = engine.brainReachable == true && controlsOn,
            modifier = Modifier.fillMaxWidth(),
            onClick = if (!controlsOn) onGoSetup else null
        )

        Spacer(Modifier.height(28.dp))
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Orb(180, level = engine.level, state = when (engine.phase) {
                Phase.THINKING -> OrbState.THINKING
                Phase.ACTING -> OrbState.ACTING
                else -> if (engine.speaking) OrbState.SPEAKING else OrbState.IDLE
            })
        }
        if (engine.speaking || engine.phase == Phase.THINKING ||
            engine.phase == Phase.ACTING) {
            Spacer(Modifier.height(18.dp))
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                VoiceWaveform(
                    state = when {
                        engine.speaking -> OrbState.SPEAKING
                        engine.phase == Phase.THINKING -> OrbState.THINKING
                        else -> OrbState.ACTING
                    },
                    level = engine.level
                )
            }
            if (engine.speaking) {
                Spacer(Modifier.height(6.dp))
                Text("Speaking… tap Stop in the capsule to interrupt.",
                    color = c.textSecondary, fontFamily = Inter, fontSize = 13.sp,
                    textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            }
        }
        Spacer(Modifier.height(28.dp))

        if (engine.lastCommand.isNotEmpty()) {
            Text("\"${engine.lastCommand}\"", color = c.textSecondary, fontFamily = Inter,
                fontSize = 15.sp, textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
        }
        if (engine.lastReply.isNotEmpty() && engine.phase != Phase.ACTING) {
            AikoCard(Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(engine.lastReply, color = c.textPrimary, fontFamily = Inter,
                        fontSize = 17.sp, lineHeight = 24.sp, modifier = Modifier.weight(1f))
                    Spacer(Modifier.width(10.dp))
                    Text("Listen", color = c.link, fontFamily = Inter, fontSize = 15.sp,
                        modifier = Modifier.clickable { Engine.speak(engine.lastReply) }
                            .padding(8.dp))
                }
            }
            Spacer(Modifier.height(16.dp))
        }

        AnimatedVisibility(engine.checklist.isNotEmpty() &&
            (engine.phase == Phase.ACTING || engine.phase == Phase.IDLE)) {
            AikoCard(Modifier.fillMaxWidth()) {
                Column {
                    engine.checklist.forEach { (label, ok) ->
                        Row(Modifier.padding(vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            Text(when (ok) { true -> "✓"; false -> "✗"; null -> "○" },
                                color = when (ok) {
                                    true -> c.success; false -> c.destructive
                                    null -> c.textTertiary
                                },
                                fontFamily = Inter, fontSize = 17.sp,
                                fontWeight = FontWeight.SemiBold)
                            Spacer(Modifier.width(12.dp))
                            Text(label, color = c.textPrimary, fontFamily = Inter,
                                fontSize = 16.sp)
                        }
                    }
                    if (engine.phase == Phase.ACTING) {
                        Spacer(Modifier.height(14.dp))
                        PrimaryPill("Stop", destructive = true,
                            modifier = Modifier.fillMaxWidth()) { Engine.requestStop() }
                    }
                }
            }
        }
        if (engine.checklist.isNotEmpty()) Spacer(Modifier.height(16.dp))

        engine.error?.let { error ->
            AikoCard(Modifier.fillMaxWidth()) {
                Column {
                    Text(error, color = c.textPrimary, fontFamily = Inter,
                        fontSize = 16.sp, lineHeight = 23.sp)
                    Spacer(Modifier.height(10.dp))
                    Row {
                        when (engine.errorAction) {
                            "settings" -> TextLink("Open Settings") { onGoSettings() }
                            "setup" -> TextLink("Open Setup") { onGoSetup() }
                            "retry" -> TextLink("Retry") {
                                Engine.clearError()
                                if (engine.lastCommand.isNotEmpty())
                                    Engine.runCommand(engine.lastCommand, "type")
                            }
                        }
                        Spacer(Modifier.width(18.dp))
                        TextLink("Dismiss") { Engine.clearError() }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            val tints = listOf(c.pastelMint, c.pastelSky, c.pastelPeach)
            listOf("Open WhatsApp", "Scroll down", "Go back").forEachIndexed { i, example ->
                Chip(example, tint = tints[i]) { Engine.runCommand(example, "chip") }
            }
        }
        Spacer(Modifier.height(22.dp))

        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = typed, onValueChange = { typed = it },
                placeholder = { Text("Type a command", fontFamily = Inter) },
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(24.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = c.accent, unfocusedBorderColor = Color.Transparent,
                    focusedContainerColor = c.card, unfocusedContainerColor = c.card,
                    focusedTextColor = c.textPrimary, unfocusedTextColor = c.textPrimary
                ),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = {
                    if (typed.isNotBlank()) { Engine.runCommand(typed, "type"); typed = "" }
                }),
                singleLine = true
            )
            Spacer(Modifier.width(10.dp))
            Box(Modifier.size(56.dp).shadow(12.dp, CircleShape,
                    ambientColor = Color(0xFF7C5CFF).copy(alpha = 0.4f),
                    spotColor = Color(0xFF7C5CFF).copy(alpha = 0.4f))
                .clip(CircleShape).background(OrbGradient)
                .clickable {
                    if (typed.isNotBlank()) { Engine.runCommand(typed, "type"); typed = "" }
                }, contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.Send, contentDescription = "Send command",
                    tint = Color.White, modifier = Modifier.size(24.dp))
            }
        }
        Spacer(Modifier.height(26.dp))
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.size(88.dp).shadow(20.dp, CircleShape,
                        ambientColor = Color(0xFF7C5CFF).copy(alpha = 0.45f),
                        spotColor = Color(0xFF7C5CFF).copy(alpha = 0.45f))
                    .clip(CircleShape).background(OrbGradient)
                    .clickable { onMicTap() }, contentAlignment = Alignment.Center) {
                    Icon(MicIcon, contentDescription = "Tap and speak",
                        tint = Color.White, modifier = Modifier.size(38.dp))
                }
                Spacer(Modifier.height(10.dp))
                Text("Tap and speak", color = c.textSecondary, fontFamily = Inter,
                    fontSize = 15.sp)
            }
        }
        Spacer(Modifier.height(30.dp))
    }
}

@Composable
fun ListeningView(name: String, transcript: String, level: Float,
                  online: Boolean, onStop: () -> Unit) {
    val c = LocalAikoColors.current
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()
        .padding(horizontal = 22.dp),
        horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.height(40.dp))
        Text("Listening…", color = c.textPrimary, fontFamily = Inter, fontSize = 30.sp,
            fontWeight = FontWeight.Bold, letterSpacing = (-0.3).sp)
        if (online) {
            Spacer(Modifier.height(6.dp))
            Text("Online recognition", color = c.warning, fontFamily = Inter, fontSize = 13.sp)
        }
        Spacer(Modifier.weight(1f))
        Orb(210, level = level, state = OrbState.LISTENING)
        Spacer(Modifier.height(26.dp))
        VoiceWaveform(OrbState.LISTENING, level)
        Spacer(Modifier.height(26.dp))
        Text(transcript.ifBlank { "Say something like \"Open WhatsApp\"" },
            color = if (transcript.isBlank()) c.textTertiary else c.textPrimary,
            fontFamily = Inter, fontSize = 28.sp, fontWeight = FontWeight.Medium,
            lineHeight = 35.sp, textAlign = TextAlign.Center)
        Spacer(Modifier.weight(1f))
        PrimaryPill("Stop", modifier = Modifier.fillMaxWidth()) { onStop() }
        Spacer(Modifier.height(18.dp))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConfirmationSheet(pending: com.kuki.agent.core.PendingConfirmation) {
    val c = LocalAikoColors.current
    var secondsLeft by remember(pending.commandId) {
        mutableIntStateOf(((pending.expiresAtMs - System.currentTimeMillis()) / 1000)
            .toInt().coerceAtLeast(0))
    }
    LaunchedEffect(pending.commandId) {
        while (secondsLeft > 0) { delay(1000); secondsLeft-- }
    }
    ModalBottomSheet(
        onDismissRequest = { Engine.cancelPending() },
        containerColor = c.surfaceElevated,
        shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp)
    ) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding()
            .padding(horizontal = 22.dp, vertical = 8.dp)) {
            val destructive = pending.risk == Risk.DESTRUCTIVE
            Box(Modifier.clip(RoundedCornerShape(980.dp))
                .background(if (destructive) c.destructive else c.warning)
                .padding(horizontal = 14.dp, vertical = 6.dp)) {
                Text(if (destructive) "Destructive" else "Sends something",
                    color = Color.White, fontFamily = Inter, fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.height(16.dp))
            Text("Confirm this plan?", color = c.textPrimary, fontFamily = Inter,
                fontSize = 26.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            Text("\"${pending.command}\" in ${pending.screenAppLabel}",
                color = c.textSecondary, fontFamily = Inter, fontSize = 16.sp)
            pending.plan.confirmationSummary?.let {
                Spacer(Modifier.height(6.dp))
                Text(it, color = c.textSecondary, fontFamily = Inter, fontSize = 15.sp)
            }
            Spacer(Modifier.height(18.dp))
            AikoCard(Modifier.fillMaxWidth()) {
                Column {
                    pending.plan.actions.forEachIndexed { i, action ->
                        Text("${i + 1}. ${action.describe()}",
                            color = c.textPrimary, fontFamily = Inter, fontSize = 17.sp,
                            modifier = Modifier.padding(vertical = 5.dp))
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            Text("Exactly this will run. Expires in ${secondsLeft}s.",
                color = c.textTertiary, fontFamily = Inter, fontSize = 13.sp)
            Spacer(Modifier.height(20.dp))
            PrimaryPill("Confirm", destructive = destructive,
                modifier = Modifier.fillMaxWidth()) { Engine.confirmPending() }
            Spacer(Modifier.height(12.dp))
            SecondaryPill("Cancel", modifier = Modifier.fillMaxWidth()) {
                Engine.cancelPending()
            }
            val isSend = com.kuki.agent.core.Safety.isSendPlan(pending.plan.actions)
            if (isSend && !destructive && !pending.conversationTitle.isNullOrBlank()) {
                Spacer(Modifier.height(10.dp))
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    TextLink("Always allow sending in this chat") {
                        Engine.confirmPending(alwaysAllowChat = true)
                    }
                }
            }
            Spacer(Modifier.height(22.dp))
        }
    }
}
