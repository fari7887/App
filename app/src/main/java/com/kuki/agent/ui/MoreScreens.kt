package com.kuki.agent.ui

import android.Manifest
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.kuki.agent.control.AikoAccessibilityService
import com.kuki.agent.control.OverlayPill
import com.kuki.agent.core.AikoDatabase
import com.kuki.agent.core.AikoSettings
import com.kuki.agent.core.Engine
import com.kuki.agent.core.HistoryEntry
import com.kuki.agent.core.JournalEntry
import com.kuki.agent.core.SettingsStore
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ScreenTitle(title: String, subtitle: String? = null, onBack: (() -> Unit)? = null) {
    val c = LocalAikoColors.current
    Column {
        Spacer(Modifier.height(18.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (onBack != null) {
                Box(Modifier.size(44.dp).clip(CircleShape).background(c.card)
                    .border(1.dp, c.hairline.copy(alpha = 0.6f), CircleShape)
                    .clickable { onBack() }, contentAlignment = Alignment.Center) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back",
                        tint = c.textPrimary, modifier = Modifier.size(22.dp))
                }
                Spacer(Modifier.width(14.dp))
            }
            Text(title, color = c.textPrimary, fontFamily = Inter, fontSize = 36.sp,
                fontWeight = FontWeight.Bold, letterSpacing = (-0.4).sp)
        }
        if (subtitle != null) {
            Spacer(Modifier.height(6.dp))
            Text(subtitle, color = c.textSecondary, fontFamily = Inter, fontSize = 16.sp,
                lineHeight = 23.sp)
        }
    }
}

@Composable
private fun rememberResumeTick(): Int {
    var tick by remember { mutableStateOf(0) }
    val owner = LocalLifecycleOwner.current
    androidx.compose.runtime.DisposableEffect(owner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) tick++
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }
    return tick
}

@Composable
fun SetupScreen(settings: AikoSettings, onGoSettings: () -> Unit, onTryCommand: () -> Unit) {
    val c = LocalAikoColors.current
    val context = LocalContext.current
    val tick = rememberResumeTick()
    var brainTest by remember { mutableStateOf<String?>(null) }
    var hasKey by remember { mutableStateOf(false) }
    var showRestricted by remember { mutableStateOf(true) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(tick) { hasKey = Engine.settingsStore.hasApiKey() }

    val micLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()) {}
    val notifLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()) {}

    val controlsOn = remember(tick) { AikoAccessibilityService.isRunning() }
    val micOn = remember(tick) {
        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
    }
    val overlayOn = remember(tick) { OverlayPill.canShow(context) }
    val notifOn = remember(tick) {
        if (Build.VERSION.SDK_INT >= 33) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            val nm = context.getSystemService(NotificationManager::class.java)
            nm.areNotificationsEnabled()
        }
    }
    val readyCount = listOf(controlsOn, micOn, overlayOn, notifOn, hasKey).count { it }

    Column(Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState())
        .padding(horizontal = 22.dp)) {
        ScreenTitle("Setup", if (readyCount == 5) "You're all set."
            else "$readyCount of 5 ready. Each step takes a few seconds.")
        Spacer(Modifier.height(22.dp))
        PremiumBanner(
            title = if (readyCount == 5) "All set" else "Almost there",
            subtitle = "$readyCount of 5 ready · Aiko only acts on your command",
            ok = readyCount == 5,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(16.dp))

        SetupRow(Icons.Filled.Settings, "Aiko Controls",
            "Lets Aiko tap and type for you.", controlsOn, "Open Accessibility") {
            context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
        if (!controlsOn) {
            Spacer(Modifier.height(10.dp))
            AikoCard(Modifier.fillMaxWidth()) {
                Column {
                    Row(Modifier.fillMaxWidth().clickable { showRestricted = !showRestricted },
                        verticalAlignment = Alignment.CenterVertically) {
                        Text("Toggle greyed out?", color = c.textPrimary, fontFamily = Inter,
                            fontSize = 16.sp, fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f))
                        Text(if (showRestricted) "Hide" else "Show", color = c.link,
                            fontFamily = Inter, fontSize = 15.sp)
                    }
                    if (showRestricted) {
                        Spacer(Modifier.height(10.dp))
                        Text("Android blocks accessibility for sideloaded apps until you allow " +
                            "it once:\n\n1. Settings → Apps → Manage apps → Aiko → ⋮ (top right) " +
                            "→ Allow restricted settings\n2. Settings → Additional settings → " +
                            "Accessibility → Installed apps → Aiko Controls → On\n\n" +
                            "If a label differs on your HyperOS version, search Settings for \"Aiko\". " +
                            "Once allowed, it stays allowed across updates.",
                            color = c.textSecondary, fontFamily = Inter, fontSize = 15.sp,
                            lineHeight = 22.sp)
                        Spacer(Modifier.height(12.dp))
                        TextLink("Open Aiko app info") {
                            context.startActivity(Intent(
                                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                Uri.parse("package:${context.packageName}")
                            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        SetupRow(MicIcon, "Microphone",
            "So Aiko can hear your commands.", micOn, "Allow microphone") {
            micLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
        Spacer(Modifier.height(12.dp))
        SetupRow(Icons.Filled.Info, "Display over other apps",
            "Shows the Stop pill while Aiko works.", overlayOn, "Allow overlay") {
            context.startActivity(Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:${context.packageName}")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
        Spacer(Modifier.height(12.dp))
        SetupRow(Icons.Filled.Notifications, "Notifications",
            "Your guaranteed Stop button while Aiko is acting.", notifOn,
            "Allow notifications") {
            if (Build.VERSION.SDK_INT >= 33) {
                notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                context.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
        }
        Spacer(Modifier.height(12.dp))
        SetupRow(Icons.Filled.Lock, "Brain connection",
            if (hasKey) "API key saved. Endpoint: ${settings.endpoint}"
            else "Paste your API key in Settings.", hasKey,
            if (hasKey) "Test connection" else "Open Settings") {
            if (hasKey) {
                brainTest = "Testing…"
                Engine.testConnection { _, msg -> brainTest = msg }
            } else onGoSettings()
        }
        brainTest?.let {
            Spacer(Modifier.height(8.dp))
            Text(it, color = c.textSecondary, fontFamily = Inter, fontSize = 14.sp)
        }

        SectionTitle("Keep Aiko alive (HyperOS)")
        AikoCard(Modifier.fillMaxWidth()) {
            Column {
                Text("HyperOS may stop Aiko Controls to save battery. In Aiko's app info, " +
                    "turn on Autostart and set Battery saver to \"No restrictions\". " +
                    "If Controls ever turn off, this screen will tell you.",
                    color = c.textSecondary, fontFamily = Inter, fontSize = 15.sp,
                    lineHeight = 22.sp)
                Spacer(Modifier.height(12.dp))
                TextLink("Open Aiko app info") {
                    context.startActivity(Intent(
                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.parse("package:${context.packageName}")
                    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                }
            }
        }
        Spacer(Modifier.height(26.dp))
        if (readyCount == 5) {
            PrimaryPill("Try your first command", modifier = Modifier.fillMaxWidth()) {
                onTryCommand()
            }
            Spacer(Modifier.height(16.dp))
        }
        Spacer(Modifier.height(20.dp))
    }
}

@Composable
fun SetupRow(icon: ImageVector, title: String, why: String, ok: Boolean,
             action: String, onAction: () -> Unit) {
    val c = LocalAikoColors.current
    AikoCard(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconCircle(icon, if (ok) c.success else c.warning,
                (if (ok) c.success else c.warning).copy(alpha = 0.14f))
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(title, color = c.textPrimary, fontFamily = Inter, fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.width(8.dp))
                    Text(if (ok) "✓" else "!", color = if (ok) c.success else c.warning,
                        fontFamily = Inter, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }
                Text(why, color = c.textSecondary, fontFamily = Inter, fontSize = 14.sp,
                    lineHeight = 20.sp)
                if (!ok || title == "Brain connection") {
                    Spacer(Modifier.height(6.dp))
                    TextLink(action) { onAction() }
                }
            }
        }
    }
}

@Composable
fun HistoryScreen(onOpenDetail: (Long) -> Unit, onGoControl: () -> Unit) {
    val c = LocalAikoColors.current
    val context = LocalContext.current
    val entries by remember {
        AikoDatabase.get(context).historyDao().observeAll()
    }.collectAsState(initial = emptyList())
    var confirmClear by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    Column(Modifier.fillMaxSize().statusBarsPadding().padding(horizontal = 22.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) { ScreenTitle("History") }
            if (entries.isNotEmpty()) {
                Text("Clear", color = c.destructive, fontFamily = Inter, fontSize = 16.sp,
                    modifier = Modifier.clickable { confirmClear = true }.padding(10.dp))
            }
        }
        Spacer(Modifier.height(16.dp))
        if (entries.isEmpty()) {
            Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center) {
                Orb(110)
                Spacer(Modifier.height(24.dp))
                Text("No commands yet", color = c.textPrimary, fontFamily = Inter,
                    fontSize = 21.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                Text("Your commands and what Aiko did will appear here.",
                    color = c.textSecondary, fontFamily = Inter, fontSize = 15.sp)
                Spacer(Modifier.height(22.dp))
                PrimaryPill("Give a command") { onGoControl() }
            }
        } else {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                var lastDay = ""
                entries.forEach { entry ->
                    val day = dayLabel(entry.startedAt)
                    if (day != lastDay) {
                        lastDay = day
                        SectionTitle(day)
                    }
                    HistoryRow(entry,
                        onClick = { onOpenDetail(entry.id) },
                        onRetry = { Engine.runCommand(entry.command, "retry") })
                    Spacer(Modifier.height(10.dp))
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("Clear history?", fontFamily = Inter) },
            text = { Text("All command history on this phone will be deleted.",
                fontFamily = Inter) },
            confirmButton = {
                TextButton(onClick = {
                    confirmClear = false
                    scope.launch { AikoDatabase.get(context).historyDao().clearAll() }
                }) { Text("Clear", color = c.destructive, fontFamily = Inter) }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }) {
                    Text("Cancel", fontFamily = Inter)
                }
            }
        )
    }
}

fun dayLabel(ms: Long): String {
    val fmt = SimpleDateFormat("yyyyMMdd", Locale.US)
    val today = fmt.format(Date())
    val yesterday = fmt.format(Date(System.currentTimeMillis() - 86_400_000))
    return when (fmt.format(Date(ms))) {
        today -> "Today"
        yesterday -> "Yesterday"
        else -> SimpleDateFormat("d MMMM yyyy", Locale.US).format(Date(ms))
    }
}

@Composable
fun HistoryRow(entry: HistoryEntry, onClick: () -> Unit, onRetry: () -> Unit) {
    val c = LocalAikoColors.current
    val time = SimpleDateFormat("h:mm a", Locale.US).format(Date(entry.startedAt))
    val badgeColor = when (entry.result) {
        "Done", "Chat" -> c.success
        "Failed" -> c.destructive
        "Stopped", "Cancelled", "Expired" -> c.warning
        else -> c.textSecondary
    }
    AikoCard(Modifier.fillMaxWidth().clickable { onClick() }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(entry.command, color = c.textPrimary, fontFamily = Inter,
                    fontSize = 16.sp, fontWeight = FontWeight.Medium)
                Spacer(Modifier.height(4.dp))
                Text("$time · ${entry.source}", color = c.textSecondary,
                    fontFamily = Inter, fontSize = 13.sp)
            }
            Box(Modifier.clip(RoundedCornerShape(980.dp))
                .background(badgeColor.copy(alpha = 0.14f))
                .padding(horizontal = 12.dp, vertical = 6.dp)) {
                Text(entry.result, color = badgeColor, fontFamily = Inter, fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold)
            }
            if (entry.result == "Failed") {
                Spacer(Modifier.width(8.dp))
                Icon(Icons.Filled.Refresh, contentDescription = "Retry command",
                    tint = c.link, modifier = Modifier.size(22.dp)
                        .clickable { onRetry() }.padding(2.dp))
            }
        }
    }
}

@Composable
fun ActionDetailScreen(id: Long, onBack: () -> Unit, onRunAgain: (String) -> Unit) {
    val c = LocalAikoColors.current
    val context = LocalContext.current
    val entries by remember {
        AikoDatabase.get(context).historyDao().observeAll()
    }.collectAsState(initial = emptyList())
    val entry = entries.firstOrNull { it.id == id }
    var confirmDelete by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    Column(Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState())
        .padding(horizontal = 22.dp)) {
        ScreenTitle("Command detail", onBack = onBack)
        Spacer(Modifier.height(20.dp))
        if (entry == null) {
            Text("This entry no longer exists.", color = c.textSecondary,
                fontFamily = Inter, fontSize = 16.sp)
            return@Column
        }
        Text("\"${entry.command}\"", color = c.textPrimary, fontFamily = Inter,
            fontSize = 24.sp, fontWeight = FontWeight.SemiBold, lineHeight = 31.sp)
        Spacer(Modifier.height(10.dp))
        val whenText = SimpleDateFormat("d MMM yyyy, h:mm a", Locale.US)
            .format(Date(entry.startedAt))
        Text("$whenText · ${entry.source} · ${entry.result} · risk: ${entry.risk}",
            color = c.textSecondary, fontFamily = Inter, fontSize = 14.sp)
        Text("Brain: your brain · ID ${entry.commandId.take(8)} · ${entry.durationMs} ms",
            color = c.textSecondary, fontFamily = Inter, fontSize = 14.sp)
        Spacer(Modifier.height(18.dp))
        if (entry.reply.isNotEmpty()) {
            AikoCard(Modifier.fillMaxWidth()) {
                Text(entry.reply, color = c.textPrimary, fontFamily = Inter,
                    fontSize = 16.sp, lineHeight = 23.sp)
            }
            Spacer(Modifier.height(16.dp))
        }
        val journal = JournalEntry.listFromJson(entry.journalJson)
        if (journal.isNotEmpty()) {
            SectionTitle("Steps")
            AikoCard(Modifier.fillMaxWidth()) {
                Column {
                    journal.forEach { step ->
                        Row(Modifier.padding(vertical = 5.dp)) {
                            Text(if (step.ok) "✓" else "✗",
                                color = if (step.ok) c.success else c.destructive,
                                fontFamily = Inter, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text(step.action, color = c.textPrimary, fontFamily = Inter,
                                    fontSize = 16.sp)
                                if (step.detail.isNotEmpty()) {
                                    Text(step.detail, color = c.textSecondary,
                                        fontFamily = Inter, fontSize = 14.sp)
                                }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
        }
        PrimaryPill("Run again", modifier = Modifier.fillMaxWidth()) {
            onRunAgain(entry.command)
        }
        Spacer(Modifier.height(12.dp))
        SecondaryPill("Copy command", modifier = Modifier.fillMaxWidth()) {
            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE)
                as android.content.ClipboardManager
            cm.setPrimaryClip(android.content.ClipData.newPlainText("command", entry.command))
        }
        Spacer(Modifier.height(12.dp))
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Row(Modifier.clickable { confirmDelete = true }.padding(10.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Delete, contentDescription = null, tint = c.destructive,
                    modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text("Delete entry", color = c.destructive, fontFamily = Inter,
                    fontSize = 16.sp)
            }
        }
        Spacer(Modifier.height(26.dp))
    }
    if (confirmDelete && entry != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete this entry?", fontFamily = Inter) },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    scope.launch {
                        AikoDatabase.get(context).historyDao().deleteById(entry.id)
                    }
                    onBack()
                }) { Text("Delete", color = c.destructive, fontFamily = Inter) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) {
                    Text("Cancel", fontFamily = Inter)
                }
            }
        )
    }
}
