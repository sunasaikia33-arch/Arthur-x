package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.prefs.AssistantLanguage
import com.example.data.prefs.VoiceTuning
import com.example.ui.ArthurViewModel
import com.example.ui.components.GlassCard
import com.example.ui.components.LiveOrb
import com.example.ui.components.OrbState
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldSafe
import com.example.ui.theme.IcePearl
import com.example.ui.theme.MistText
import com.example.ui.theme.MutedSlateText
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.PrismViolet
import com.example.ui.theme.RoseAlert

@Composable
fun LiveScreen(
    viewModel: ArthurViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler {
        viewModel.voiceEngine.stopListening()
        viewModel.voiceEngine.stopSpeaking()
        onBack()
    }

    val context = LocalContext.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val isListening by viewModel.voiceEngine.isListening.collectAsStateWithLifecycle()
    val isSpeaking by viewModel.voiceEngine.isSpeaking.collectAsStateWithLifecycle()
    val isGenerating by viewModel.isGenerating.collectAsStateWithLifecycle()
    val amplitude by viewModel.voiceEngine.amplitude.collectAsStateWithLifecycle()
    val partialTranscript by viewModel.voiceEngine.partialTranscript.collectAsStateWithLifecycle()
    val statusNotice by viewModel.voiceEngine.statusNotice.collectAsStateWithLifecycle()
    val lastReply by viewModel.lastLiveReply.collectAsStateWithLifecycle()
    val liveError by viewModel.liveError.collectAsStateWithLifecycle()

    var showTuning by remember { mutableStateOf(false) }

    val startVoice = {
        viewModel.voiceEngine.startListening(
            language = settings.language,
            onFinalResult = { spoken ->
                viewModel.sendMessage(spoken, speakReply = true)
            },
            onErrorMessage = { msg -> viewModel.notifyMessage(msg) }
        )
    }

    val micLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) startVoice() else viewModel.notifyMessage("Microphone access is required for Live Mode.")
    }

    val orbState = when {
        isListening -> OrbState.LISTENING
        isGenerating -> OrbState.THINKING
        isSpeaking -> OrbState.SPEAKING
        else -> OrbState.IDLE
    }

    val activeLang = if (settings.language == AssistantLanguage.AUTO) {
        AssistantLanguage.ENGLISH
    } else settings.language
    val tuning = settings.voiceTuningByLang[activeLang] ?: VoiceTuning()

    Column(
        modifier = modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Header bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(
                onClick = {
                    viewModel.voiceEngine.stopListening()
                    viewModel.voiceEngine.stopSpeaking()
                    onBack()
                },
                modifier = Modifier.testTag("live_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = stringResource(R.string.cd_back),
                    tint = IcePearl
                )
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "Arthur Live",
                    style = MaterialTheme.typography.titleLarge,
                    color = IcePearl
                )
                Text(
                    text = "${activeLang.nativeLabel} · Barge-in ready",
                    style = MaterialTheme.typography.labelSmall,
                    color = CyanGlow
                )
            }
            IconButton(
                onClick = { showTuning = !showTuning },
                modifier = Modifier.testTag("live_tuning_button")
            ) {
                Icon(
                    imageVector = Icons.Outlined.Tune,
                    contentDescription = "Voice tuning",
                    tint = if (showTuning) CyanGlow else MistText
                )
            }
        }

        // One-tap language selector (English / Hindi / Assamese)
        Row(
            modifier = Modifier.padding(top = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(
                AssistantLanguage.ENGLISH,
                AssistantLanguage.HINDI,
                AssistantLanguage.ASSAMESE
            ).forEach { lang ->
                val selected = settings.language == lang ||
                    (settings.language == AssistantLanguage.AUTO && lang == AssistantLanguage.ENGLISH)
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(
                            if (selected) ElectricCyan.copy(alpha = 0.22f)
                            else Color.White.copy(alpha = 0.06f)
                        )
                        .border(
                            1.dp,
                            if (selected) CyanGlow.copy(alpha = 0.6f) else Color.White.copy(alpha = 0.14f),
                            CircleShape
                        )
                        .clickable { viewModel.setLanguage(lang) }
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                        .testTag("live_lang_${lang.shortCode.lowercase()}")
                ) {
                    Text(
                        text = lang.nativeLabel,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (selected) CyanGlow else MistText
                    )
                }
            }
        }

        Spacer(modifier = Modifier.weight(0.6f))

        // Interactive refractive orb (tap to barge-in or start listening)
        LiveOrb(
            state = orbState,
            amplitude = amplitude,
            size = 240.dp,
            modifier = Modifier
                .clip(CircleShape)
                .clickable {
                    if (isSpeaking || isGenerating) {
                        viewModel.stopCurrentGeneration()
                    } else if (isListening) {
                        viewModel.voiceEngine.stopListening()
                    } else {
                        val hasMic = ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.RECORD_AUDIO
                        ) == PackageManager.PERMISSION_GRANTED
                        if (hasMic) startVoice() else micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    }
                }
                .testTag("live_orb_tap_target")
        )

        Spacer(modifier = Modifier.height(16.dp))

        val statusLabel = when {
            isListening -> "Listening… tap orb to finish"
            isGenerating -> "Thinking…"
            isSpeaking -> "Speaking… tap to interrupt"
            else -> "Tap mic to talk with Arthur"
        }
        Text(
            text = statusLabel,
            style = MaterialTheme.typography.titleMedium,
            color = when {
                isListening -> EmeraldSafe
                isSpeaking -> CyanGlow
                else -> IcePearl
            }
        )

        if (partialTranscript.isNotBlank()) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "\"$partialTranscript\"",
                style = MaterialTheme.typography.bodyMedium,
                color = MistText,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }

        statusNotice?.let { notice ->
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = notice,
                style = MaterialTheme.typography.labelSmall,
                color = MutedSlateText,
                textAlign = TextAlign.Center
            )
        }

        liveError?.let { err ->
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = err,
                style = MaterialTheme.typography.bodyMedium,
                color = RoseAlert,
                textAlign = TextAlign.Center
            )
        }

        if (lastReply.isNotBlank()) {
            Spacer(modifier = Modifier.height(14.dp))
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(120.dp),
                contentPadding = 14.dp
            ) {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    Text(
                        text = lastReply,
                        style = MaterialTheme.typography.bodyMedium,
                        color = IcePearl
                    )
                }
            }
        }

        AnimatedVisibility(visible = showTuning) {
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp),
                contentPadding = 14.dp
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Voice Profile · ${activeLang.displayName}",
                        style = MaterialTheme.typography.titleMedium,
                        color = CyanGlow
                    )
                    Text(
                        text = "Pitch: ${"%.2f".format(tuning.pitch)}x",
                        style = MaterialTheme.typography.labelSmall,
                        color = MistText
                    )
                    Slider(
                        value = tuning.pitch,
                        onValueChange = { viewModel.setVoiceTuning(activeLang, it, tuning.speed) },
                        valueRange = 0.7f..1.4f,
                        colors = SliderDefaults.colors(
                            thumbColor = CyanGlow,
                            activeTrackColor = ElectricCyan
                        )
                    )
                    Text(
                        text = "Speed: ${"%.2f".format(tuning.speed)}x",
                        style = MaterialTheme.typography.labelSmall,
                        color = MistText
                    )
                    Slider(
                        value = tuning.speed,
                        onValueChange = { viewModel.setVoiceTuning(activeLang, tuning.pitch, it) },
                        valueRange = 0.7f..1.5f,
                        colors = SliderDefaults.colors(
                            thumbColor = PrismViolet,
                            activeTrackColor = PrismViolet
                        )
                    )
                }
            }
        }

        Spacer(modifier = Modifier.weight(0.5f))

        // Bottom control row (Mic / Stop)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 22.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(
                        when {
                            isListening -> Brush.linearGradient(listOf(EmeraldSafe, ElectricCyan))
                            isSpeaking || isGenerating -> Brush.linearGradient(listOf(RoseAlert, PrismViolet))
                            else -> Brush.linearGradient(listOf(ElectricCyan, PrismViolet))
                        }
                    )
                    .border(1.5.dp, Color.White.copy(alpha = 0.48f), CircleShape)
                    .clickable {
                        when {
                            isSpeaking || isGenerating -> viewModel.stopCurrentGeneration()
                            isListening -> viewModel.voiceEngine.stopListening()
                            else -> {
                                val hasMic = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.RECORD_AUDIO
                                ) == PackageManager.PERMISSION_GRANTED
                                if (hasMic) startVoice() else micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            }
                        }
                    }
                    .testTag("live_primary_action_button")
            ) {
                Icon(
                    imageVector = if (isListening || isSpeaking || isGenerating) {
                        Icons.Outlined.Stop
                    } else {
                        Icons.Outlined.Mic
                    },
                    contentDescription = if (isSpeaking || isGenerating) {
                        stringResource(R.string.cd_stop_speaking)
                    } else {
                        stringResource(R.string.cd_voice_input)
                    },
                    tint = ObsidianVoid,
                    modifier = Modifier.size(30.dp)
                )
            }
        }
    }
}
