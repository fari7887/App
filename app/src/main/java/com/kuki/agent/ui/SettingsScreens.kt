package com.kuki.agent.ui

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kuki.agent.core.AikoDatabase
import com.kuki.agent.core.AikoSettings
import com.kuki.agent.core.Engine
import com.kuki.agent.core.SettingsStore
import com.kuki.agent.voice.VoiceInput
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(settings: AikoSettings, onAbout: () -> Unit) {
    val c = LocalAikoColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val auth by com.kuki.agent.auth.AuthManager.state.collectAsState()

    var endpoint by remember(settings.endpoint) { mutableStateOf(settings.endpoint) }
    var name by remember(settings.assistantName) { mutableStateOf(settings.assistantName) }
    var keyInput by remember { mutableStateOf("") }
    var showKey by remember { mutableStateOf(false) }
    var hasKey by remember { mutableStateOf(false) }
    var keyLast4 by remember { mutableStateOf("") }
    var testResult by remember { mutableStateOf<String?>(null) }
    var savedNote by remember { mutableStateOf<String?>(null) }
    var confirmReset by remember { mutableStateOf(false) }
    var confirmClearHistory by remember { mutableStateOf(false) }
    var perAppWarning by remember { mutableStateOf<String?>(null) }
    var newWhitelistApp by remember { mutableStateOf("") }
    var newWhitelistContact by remember { mutableStateOf("") }

    val historyCount by remember {
        AikoDatabase.get(context).historyDao().observeAll()
    }.collectAsState(initial = emptyList())

    LaunchedEffect(Unit) {
        hasKey = Engine.settingsStore.hasApiKey()
        keyLast4 = Engine.settingsStore.apiKey()?.takeLast(4) ?: ""
    }

    val endpointValid = SettingsStore.validEndpoint(endpoint)
    val dirty = endpoint.trimEnd('/') != settings.endpoint ||
        name != settings.assistantName || keyInput.isNotBlank()

    Column(Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState())
        .padding(horizontal = 22.dp)) {
        ScreenTitle("Settings")
        Spacer(Modifier.height(10.dp))

        SectionTitle("Account")
        AikoCard(Modifier.fillMaxWidth()) {
            Column {
                val signedInUser = auth as? com.kuki.agent.auth.AuthState.SignedIn
                Text(signedInUser?.email ?: signedInUser?.name ?: "Not signed in",
                    color = c.textPrimary, fontFamily = Inter, fontSize = 17.sp)
                if (signedInUser != null) {
                    Spacer(Modifier.height(8.dp))
                    TextLink("Sign out") {
                        scope.launch { com.kuki.agent.auth.AuthManager.signOut(context) }
                    }
                }
            }
        }

        SectionTitle("Brain")
        AikoCard(Modifier.fillMaxWidth()) {
            Column {
                FieldLabel("Endpoint")
                AikoTextField(endpoint, { endpoint = it }, "https://your-api.example.com")
                if (!endpointValid) {
                    Spacer(Modifier.height(6.dp))
                    Text("Use an https:// endpoint (localhost is allowed for testing).",
                        color = c.destructive, fontFamily = Inter, fontSize = 13.sp)
                }
                Spacer(Modifier.height(16.dp))
                FieldLabel("API key")
                if (hasKey && keyInput.isBlank()) {
                    Text("Saved key ending in $keyLast4. Paste a new key to replace it.",
                        color = c.textSecondary, fontFamily = Inter, fontSize = 14.sp)
                    Spacer(Modifier.height(8.dp))
                }
                OutlinedTextField(
                    value = keyInput, onValueChange = { keyInput = it },
                    placeholder = { Text(if (hasKey) "New API key" else "Paste your API key",
                        fontFamily = Inter) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    visualTransformation = if (showKey) VisualTransformation.None
                        else PasswordVisualTransformation(),
                    colors = fieldColors(),
                    singleLine = true
                )
                Spacer(Modifier.height(8.dp))
                Text(if (showKey) "Hide key" else "Show key", color = c.link,
                    fontFamily = Inter, fontSize = 15.sp,
                    modifier = Modifier.clickable { showKey = !showKey }.padding(vertical = 4.dp))
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    PrimaryPill("Save", enabled = dirty && endpointValid) {
                        scope.launch {
                            Engine.settingsStore.update {
                                it.copy(endpoint = endpoint.trim().trimEnd('/'),
                                    assistantName = name.ifBlank { "Aiko" })
                            }
                            if (keyInput.isNotBlank()) {
                                Engine.settingsStore.saveApiKey(keyInput.trim())
                                keyInput = ""
                                hasKey = true
                                keyLast4 = Engine.settingsStore.apiKey()?.takeLast(4) ?: ""
                            }
                            savedNote = "Saved ✓"
                        }
                    }
                    SecondaryPill("Test connection") {
                        testResult = "Testing…"
                        Engine.testConnection { _, msg -> testResult = msg }
                    }
                }
                testResult?.let {
                    Spacer(Modifier.height(10.dp))
                    Text(it, color = c.textSecondary, fontFamily = Inter, fontSize = 14.sp)
                }
                savedNote?.let {
                    Spacer(Modifier.height(8.dp))
                    Text(it, color = c.success, fontFamily = Inter, fontSize = 14.sp)
                }
            }
        }

        SectionTitle("Assistant")
        AikoCard(Modifier.fillMaxWidth()) {
            Column {
                FieldLabel("Assistant name")
                AikoTextField(name, { name = it }, "Aiko")
                Spacer(Modifier.height(8.dp))
                ToggleRow("Speak replies", settings.speakReplies) { v ->
                    scope.launch { Engine.settingsStore.update { it.copy(speakReplies = v) } }
                }
                Spacer(Modifier.height(10.dp))
                FieldLabel("Voice speed")
                Slider(
                    value = settings.voiceSpeed,
                    onValueChange = { v ->
                        scope.launch { Engine.settingsStore.update { it.copy(voiceSpeed = v) } }
                    },
                    valueRange = 0.6f..1.6f
                )
                ToggleRow("On-device speech only", settings.onDeviceSpeechOnly) { v ->
                    scope.launch {
                        Engine.settingsStore.update { it.copy(onDeviceSpeechOnly = v) }
                    }
                }
                Spacer(Modifier.height(12.dp))
                FieldLabel("Recognition language")
                Segmented(
                    options = listOf("en-US" to "English", "ur-PK" to "Roman Urdu"),
                    selected = settings.recognitionLanguage
                ) { v ->
                    scope.launch {
                        Engine.settingsStore.update { it.copy(recognitionLanguage = v) }
                    }
                }
            }
        }

        SectionTitle("Appearance")
        AikoCard(Modifier.fillMaxWidth()) {
            Column {
                FieldLabel("Theme")
                Segmented(
                    options = listOf("system" to "System", "light" to "Light", "dark" to "Dark"),
                    selected = settings.theme
                ) { v -> scope.launch { Engine.settingsStore.update { it.copy(theme = v) } } }
                Spacer(Modifier.height(16.dp))
                FieldLabel("Reduce visual effects")
                Segmented(
                    options = listOf("auto" to "Auto", "on" to "On", "off" to "Off"),
                    selected = settings.reduceEffects
                ) { v ->
                    scope.launch { Engine.settingsStore.update { it.copy(reduceEffects = v) } }
                }
            }
        }

        SectionTitle("Send confirmations")
        AikoCard(Modifier.fillMaxWidth()) {
            Column {
                Text(if (settings.sendWhitelist.isEmpty())
                    "Every send asks first. Nothing is whitelisted."
                    else "These chats may send without asking. Everything else still asks.",
                    color = c.textSecondary, fontFamily = Inter, fontSize = 15.sp,
                    lineHeight = 22.sp)
                settings.sendWhitelist.sorted().forEach { entry ->
                    Spacer(Modifier.height(12.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            val parts = entry.split("|", limit = 2)
                            Text(if (parts.size == 2 && parts[1] == "*")
                                "Any chat in ${parts[0]}"
                                else "${parts.getOrElse(1) { "" }} · ${parts[0]}",
                                color = c.textPrimary, fontFamily = Inter, fontSize = 15.sp)
                        }
                        Text("Remove", color = c.destructive, fontFamily = Inter,
                            fontSize = 15.sp,
                            modifier = Modifier.clickable {
                                scope.launch {
                                    Engine.settingsStore.update {
                                        it.copy(sendWhitelist = it.sendWhitelist - entry)
                                    }
                                }
                            }.padding(8.dp))
                    }
                }
                if (settings.sendWhitelist.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    TextLink("Remove all") {
                        scope.launch {
                            Engine.settingsStore.update { it.copy(sendWhitelist = emptySet()) }
                        }
                    }
                }
                Spacer(Modifier.height(18.dp))
                FieldLabel("Add by app package + contact")
                AikoTextField(newWhitelistApp, { newWhitelistApp = it },
                    "App package, e.g. com.whatsapp")
                Spacer(Modifier.height(10.dp))
                AikoTextField(newWhitelistContact, { newWhitelistContact = it },
                    "Contact name exactly as shown")
                Spacer(Modifier.height(12.dp))
                SecondaryPill("Add to whitelist") {
                    val app = newWhitelistApp.trim()
                    val contact = newWhitelistContact.trim()
                    if (app.isNotEmpty() && contact.isNotEmpty()) {
                        scope.launch {
                            Engine.settingsStore.update {
                                it.copy(sendWhitelist = it.sendWhitelist + "$app|$contact")
                            }
                            newWhitelistApp = ""; newWhitelistContact = ""
                        }
                    } else if (app.isNotEmpty() && contact.isEmpty()) {
                        perAppWarning = app
                    }
                }
            }
        }

        SectionTitle("Data")
        AikoCard(Modifier.fillMaxWidth()) {
            Column {
                Text("${historyCount.size} commands in history. History never leaves this phone.",
                    color = c.textSecondary, fontFamily = Inter, fontSize = 15.sp)
                Spacer(Modifier.height(12.dp))
                TextLink("Clear history") { confirmClearHistory = true }
                Spacer(Modifier.height(6.dp))
                Text("Reset app", color = c.destructive, fontFamily = Inter,
                    fontSize = 17.sp,
                    modifier = Modifier.clickable { confirmReset = true }
                        .padding(vertical = 6.dp))
            }
        }

        SectionTitle("About")
        AikoCard(Modifier.fillMaxWidth().clickable { onAbout() }) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("About ${settings.assistantName}", color = c.textPrimary,
                        fontFamily = Inter, fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold)
                    Text("Version 2.1 · Your brain, your data.",
                        color = c.textSecondary, fontFamily = Inter, fontSize = 14.sp)
                }
                Text("›", color = c.link, fontSize = 24.sp)
            }
        }
        Spacer(Modifier.height(30.dp))
    }

    perAppWarning?.let { app ->
        AlertDialog(
            onDismissRequest = { perAppWarning = null },
            title = { Text("Allow every chat in this app?", fontFamily = Inter) },
            text = { Text("Aiko will send messages in $app without asking first, " +
                "to any contact. You can remove this any time.", fontFamily = Inter) },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        Engine.settingsStore.update {
                            it.copy(sendWhitelist = it.sendWhitelist + "$app|*")
                        }
                    }
                    perAppWarning = null
                    newWhitelistApp = ""
                }) { Text("Allow all", color = c.destructive, fontFamily = Inter) }
            },
            dismissButton = {
                TextButton(onClick = { perAppWarning = null }) {
                    Text("Cancel", fontFamily = Inter)
                }
            }
        )
    }
    if (confirmClearHistory) {
        AlertDialog(
            onDismissRequest = { confirmClearHistory = false },
            title = { Text("Clear history?", fontFamily = Inter) },
            confirmButton = {
                TextButton(onClick = {
                    confirmClearHistory = false
                    scope.launch { AikoDatabase.get(context).historyDao().clearAll() }
                }) { Text("Clear", color = c.destructive, fontFamily = Inter) }
            },
            dismissButton = {
                TextButton(onClick = { confirmClearHistory = false }) {
                    Text("Cancel", fontFamily = Inter)
                }
            }
        )
    }
    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            title = { Text("Reset app?", fontFamily = Inter) },
            text = { Text("Settings, API key, whitelist and history will be erased. " +
                "Nothing is kept.", fontFamily = Inter) },
            confirmButton = {
                TextButton(onClick = {
                    confirmReset = false
                    scope.launch {
                        AikoDatabase.get(context).historyDao().clearAll()
                        Engine.settingsStore.resetAll()
                        hasKey = false; keyLast4 = ""
                    }
                }) { Text("Reset", color = c.destructive, fontFamily = Inter) }
            },
            dismissButton = {
                TextButton(onClick = { confirmReset = false }) {
                    Text("Cancel", fontFamily = Inter)
                }
            }
        )
    }
}

@Composable
fun fieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = LocalAikoColors.current.accent,
    unfocusedBorderColor = Color.Transparent,
    focusedContainerColor = LocalAikoColors.current.inputFill,
    unfocusedContainerColor = LocalAikoColors.current.inputFill,
    focusedTextColor = LocalAikoColors.current.textPrimary,
    unfocusedTextColor = LocalAikoColors.current.textPrimary
)

@Composable
fun AikoTextField(value: String, onChange: (String) -> Unit, placeholder: String) {
    OutlinedTextField(
        value = value, onValueChange = onChange,
        placeholder = { Text(placeholder, fontFamily = Inter) },
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = fieldColors(),
        singleLine = true
    )
}

@Composable
fun FieldLabel(text: String) {
    val c = LocalAikoColors.current
    Text(text, color = c.textPrimary, fontFamily = Inter, fontSize = 15.sp,
        fontWeight = FontWeight.SemiBold)
    Spacer(Modifier.height(8.dp))
}

@Composable
fun ToggleRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    val c = LocalAikoColors.current
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = c.textPrimary, fontFamily = Inter, fontSize = 16.sp,
            modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange,
            colors = SwitchDefaults.colors(
                checkedTrackColor = c.buttonFill,
                checkedThumbColor = Color.White
            ))
    }
}

@Composable
fun Segmented(options: List<Pair<String, String>>, selected: String,
              onSelect: (String) -> Unit) {
    val c = LocalAikoColors.current
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(c.inputFill)
        .padding(5.dp), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        options.forEach { (value, label) ->
            val isSelected = value == selected
            Box(Modifier.weight(1f).clip(RoundedCornerShape(16.dp))
                .background(if (isSelected) c.card else Color.Transparent)
                .clickable { onSelect(value) }
                .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center) {
                Text(label, color = if (isSelected) c.accent else c.textSecondary,
                    fontFamily = Inter, fontSize = 15.sp,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal)
            }
        }
    }
}

@Composable
fun AboutScreen(settings: AikoSettings, onBack: () -> Unit,
                onReplay: () -> Unit, onCapability: () -> Unit) {
    val c = LocalAikoColors.current
    val context = LocalContext.current
    val onDevice = remember { VoiceInput(context).onDeviceAvailable() }
    Column(Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState())
        .padding(horizontal = 22.dp)) {
        ScreenTitle("About", onBack = onBack)
        Spacer(Modifier.height(26.dp))
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Orb(120)
            Spacer(Modifier.height(20.dp))
            Text(settings.assistantName, color = c.textPrimary, fontFamily = Inter,
                fontSize = 32.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(6.dp))
            Text("Version 2.1", color = c.textSecondary, fontFamily = Inter, fontSize = 15.sp)
        }
        Spacer(Modifier.height(26.dp))
        AikoCard(Modifier.fillMaxWidth()) {
            Text("${settings.assistantName} is your own voice phone-control assistant. " +
                "She thinks with your own API — your brain — and operates this phone " +
                "only when you give a command. Sending, posting, deleting and paying " +
                "always ask you first.",
                color = c.textPrimary, fontFamily = Inter, fontSize = 16.sp,
                lineHeight = 24.sp)
        }
        Spacer(Modifier.height(14.dp))
        AikoCard(Modifier.fillMaxWidth()) {
            Column {
                Text("What can you do?", color = c.textPrimary, fontFamily = Inter,
                    fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                TextLink("See example commands") { onCapability() }
                Spacer(Modifier.height(6.dp))
                TextLink("Replay introduction") { onReplay() }
            }
        }
        SectionTitle("Privacy & data flow")
        AikoCard(Modifier.fillMaxWidth()) {
            Text(
                "• Your command and the labels on your screen go to your own API " +
                "(${settings.endpoint}) over HTTPS, only when you give a command. " +
                "Password fields are never read, and anything that looks like an API " +
                "key is removed before sending. No screenshots.\n\n" +
                "• Your API may forward the command to an AI provider to think, " +
                "depending on which keys you set on your server. Removing those keys " +
                "makes your brain fully local.\n\n" +
                "• Speech recognition on this phone: " +
                (if (onDevice) "on-device recognition is available and preferred."
                 else "on-device recognition was not detected, so Android's recognition " +
                      "service may process your voice. Aiko shows \"Online recognition\" " +
                      "while listening, and Settings can require on-device only.") +
                "\n\n• Your API key is encrypted on this phone and sent only to your " +
                "API. History and settings never leave this phone and are excluded " +
                "from backups. No ads and no analytics. Your account is only used to sign you in.",
                color = c.textSecondary, fontFamily = Inter, fontSize = 15.sp,
                lineHeight = 23.sp)
        }
        SectionTitle("Credits")
        AikoCard(Modifier.fillMaxWidth()) {
            Text("Accessibility-control approach inspired by Joyride (MIT) and the state " +
                "capsule behavior inspired by Capsular (Apache-2.0) — original code, " +
                "no code copied. Design language inspired by apple.com — not affiliated with " +
                "Apple. Font: Inter. Brain: your own API.",
                color = c.textSecondary, fontFamily = Inter, fontSize = 15.sp,
                lineHeight = 23.sp)
        }
        Spacer(Modifier.height(30.dp))
    }
}

@Composable
fun CapabilityScreen(onBack: () -> Unit, onRun: (String) -> Unit) {
    val c = LocalAikoColors.current
    val examples = listOf(
        "Open WhatsApp" to "Opens the app by name.",
        "Open YouTube" to "Works for any installed app.",
        "Scroll down" to "Scrolls the current screen.",
        "Go back" to "Android back, by voice.",
        "Go home" to "Returns to the home screen.",
        "Show notifications" to "Opens the notification shade.",
        "Show recent apps" to "Opens the recents screen.",
        "Tap Search" to "Taps a labeled button on screen.",
        "Type Assalamualaikum" to "Types into the focused field. Does not send.",
        "Type Assalamualaikum and send" to "Asks you to confirm before sending.",
        "What can you do?" to "Aiko answers out loud, no actions."
    )
    Column(Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState())
        .padding(horizontal = 22.dp)) {
        ScreenTitle("What can you do?", "Tap any example to run it.", onBack = onBack)
        Spacer(Modifier.height(20.dp))
        val tints = listOf(c.pastelLavender, c.pastelSky, c.pastelMint,
            c.pastelPeach, c.pastelPink)
        examples.forEachIndexed { i, (command, desc) ->
            AikoCard(Modifier.fillMaxWidth().clickable { onRun(command) },
                tint = tints[i % tints.size]) {
                Column {
                    Text("\"$command\"", color = c.onPastel, fontFamily = Inter,
                        fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(4.dp))
                    Text(desc, color = c.onPastel.copy(alpha = 0.65f), fontFamily = Inter, fontSize = 14.sp)
                }
            }
            Spacer(Modifier.height(10.dp))
        }
        Spacer(Modifier.height(20.dp))
    }
}
