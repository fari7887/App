package com.kuki.agent

import android.Manifest
import android.app.Application
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import com.kuki.agent.auth.AuthManager
import com.kuki.agent.core.Engine
import com.kuki.agent.system.EXTRA_SOURCE
import com.kuki.agent.system.EXTRA_START_LISTENING
import com.kuki.agent.ui.AikoAppRoot
import com.kuki.agent.ui.AikoTheme
import com.kuki.agent.voice.VoiceInput
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class AikoApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Engine.init(this)
        AuthManager.init(this)
    }
}

class MainActivity : ComponentActivity() {
    private lateinit var voice: VoiceInput
    private var pendingSource: String = "voice"
    private var startListeningRequest by mutableStateOf(0)

    private val micPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) beginListening()
        else Engine.showError("Microphone permission is off. Allow it in Setup to use voice.", "setup")
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        Engine.init(this)
        AuthManager.init(this)
        voice = VoiceInput(this)
        handleIntent(intent)
        setContent {
            // null until DataStore has loaded, so returning users never flash onboarding.
            val loaded by Engine.settingsStore.settings
                .collectAsState(initial = null)
            val settings = loaded
            AikoTheme(settings?.theme ?: "system") {
                if (settings != null) {
                    AikoAppRoot(
                        settings = settings,
                        startListeningSignal = startListeningRequest,
                        onMicTap = { source -> requestListening(source) },
                        onStopListening = { voice.stop(); Engine.setIdle() }
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        if (intent?.getBooleanExtra(EXTRA_START_LISTENING, false) == true) {
            pendingSource = intent.getStringExtra(EXTRA_SOURCE) ?: "tile"
            startListeningRequest++
        }
    }

    fun requestListening(source: String) {
        pendingSource = source
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
            == PackageManager.PERMISSION_GRANTED) {
            beginListening()
        } else {
            micPermission.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    private fun beginListening() {
        CoroutineScope(Dispatchers.Main).launch {
            val settings = Engine.settingsStore.current()
            Engine.setListening(online = !voice.onDeviceAvailable())
            voice.start(
                language = settings.recognitionLanguage,
                onDeviceOnly = settings.onDeviceSpeechOnly,
                onPartial = { Engine.updateTranscript(it) },
                onLevel = { Engine.updateLevel(it) },
                onFinal = { text ->
                    Engine.setIdle()
                    Engine.runCommand(text, pendingSource)
                },
                onError = { message ->
                    Engine.setIdle()
                    Engine.showError(message)
                }
            )
        }
    }

    override fun onDestroy() {
        voice.stop()
        super.onDestroy()
    }
}
