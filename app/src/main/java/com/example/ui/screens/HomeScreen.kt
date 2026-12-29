package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material.icons.outlined.VolumeUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.memory.ChatMessageEntity
import com.example.data.memory.MemoryCategory
import com.example.data.prefs.AssistantLanguage
import com.example.data.prefs.PerformanceProfile
import com.example.data.prefs.RoutingMode
import com.example.ui.ArthurViewModel
import com.example.ui.StreamingMessage
import com.example.ui.components.GlassCard
import com.example.ui.components.LiveOrb
import com.example.ui.components.OrbState
import com.example.ui.components.StructuredAssistantText
import com.example.ui.components.refractiveRimBrush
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
fun HomeScreen(
    viewModel: ArthurViewModel,
    onOpenVault: () -> Unit,
    onOpenControls: () -> Unit,
    onOpenLive: () -> Unit,
    bottomBarInsetDp: Int = 88,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val messages by viewModel.messages.collectAsStateWithLifecycle()
    val streaming by viewModel.streamingMessage.collectAsStateWithLifecycle()
    val isGenerating by viewModel.isGenerating.collectAsStateWithLifecycle()
    val telemetry by viewModel.telemetry.collectAsStateWithLifecycle()
    val isListening by viewModel.voiceEngine.isListening.collectAsStateWithLifecycle()

    var inputText by rememberSaveable { mutableStateOf("") }
    val listState = rememberLazyListState()

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.voiceEngine.startListening(
                language = settings.language,
                onFinalResult = { spoken -> viewModel.sendMessage(spoken, speakReply = false) },
                onErrorMessage = { msg -> viewModel.notifyMessage(msg) }
            )
        } else {
            viewModel.notifyMessage("Microphone permission denied.")
        }
    }

    LaunchedEffect(messages.size, streaming?.text) {
        val total = messages.size + if (streaming != null) 1 else 0
        if (total > 0) {
            listState.animateScrollToItem(total - 1)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(bottom = bottomBarInsetDp.dp)
    ) {
        // Sleek minimal glass header
        ArthurTopHeader(
            isOnline = telemetry.isOnline && settings.routingMode != RoutingMode.OFFLINE_ONLY,
            language = settings.language,
            profile = settings.profile,
            hasMessages = messages.isNotEmpty(),
            onCycleLanguage = { viewModel.cycleLanguage() },
            onToggleMode = {
                val next = when (settings.routingMode) {
                    RoutingMode.AUTO_HYBRID -> RoutingMode.OFFLINE_ONLY
                    RoutingMode.OFFLINE_ONLY -> RoutingMode.CLOUD_ONLY
                    RoutingMode.CLOUD_ONLY -> RoutingMode.AUTO_HYBRID
                }
                viewModel.setRoutingMode(next)
                viewModel.notifyMessage("Routing switched to ${next.displayName}")
            },
            onOpenVault = onOpenVault,
            onOpenControls = onOpenControls,
            onClearChat = { viewModel.clearChat() }
        )

        // Conversation feed or calm welcome state
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            if (messages.isEmpty() && streaming == null) {
                ArthurWelcomeContent(
                    language = settings.language,
                    isOnline = telemetry.isOnline && settings.routingMode != RoutingMode.OFFLINE_ONLY,
                    onQuickPrompt = { prompt -> viewModel.sendMessage(prompt) },
                    onOpenLive = onOpenLive
                )
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(messages, key = { it.id }) { msg ->
                        ChatBubbleItem(
                            message = msg,
                            onSpeak = { viewModel.speakMessage(msg.content) },
                            onSaveToMemory = {
                                viewModel.addMemory(
                                    title = msg.content.take(48).replace("\n", " "),
                                    content = msg.content,
                                    category = MemoryCategory.NOTE,
                                    tags = "chat",
                                    isPinned = false
                                )
                            }
                        )
                    }
                    streaming?.let { live ->
                        item(key = "streaming_active") {
                            StreamingBubbleItem(live)
                        }
                    }
                }
            }
        }

        // Translucent composer dock
        GlassComposerBar(
            value = inputText,
            onValueChange = { inputText = it },
            isGenerating = isGenerating,
            isListening = isListening,
            onSend = {
                val msg = inputText
                inputText = ""
                viewModel.sendMessage(msg)
            },
            onStop = { viewModel.stopCurrentGeneration() },
            onVoiceClick = {
                if (isListening) {
                    viewModel.voiceEngine.stopListening()
                } else {
                    val hasMic = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.RECORD_AUDIO
                    ) == PackageManager.PERMISSION_GRANTED
                    if (hasMic) {
                        viewModel.voiceEngine.startListening(
                            language = settings.language,
                            onFinalResult = { spoken -> viewModel.sendMessage(spoken) },
                            onErrorMessage = { msg -> viewModel.notifyMessage(msg) }
                        )
                    } else {
                        micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    }
                }
            }
        )
    }
}

@Composable
private fun ArthurTopHeader(
    isOnline: Boolean,
    language: AssistantLanguage,
    profile: PerformanceProfile,
    hasMessages: Boolean,
    onCycleLanguage: () -> Unit,
    onToggleMode: () -> Unit,
    onOpenVault: () -> Unit,
    onOpenControls: () -> Unit,
    onClearChat: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Arthur",
                    style = MaterialTheme.typography.headlineMedium,
                    color = IcePearl
                )
                // Compact Online / Offline pill
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(
                            if (isOnline) EmeraldSafe.copy(alpha = 0.14f)
                            else Color(0xFF475569).copy(alpha = 0.28f)
                        )
                        .border(
                            0.8.dp,
                            if (isOnline) EmeraldSafe.copy(alpha = 0.45f) else MistText.copy(alpha = 0.3f),
                            CircleShape
                        )
                        .clickable { onToggleMode() }
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                        .testTag("routing_mode_pill"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = if (isOnline) Icons.Outlined.CloudDone else Icons.Outlined.CloudOff,
                        contentDescription = stringResource(R.string.cd_toggle_mode),
                        tint = if (isOnline) EmeraldSafe else MistText,
                        modifier = Modifier.size(12.dp)
                    )
                    Text(
                        text = if (isOnline) "Cloud" else "Offline",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isOnline) EmeraldSafe else MistText
                    )
                }
            }
            Text(
                text = "${profile.displayName} · Oppo F31 Pro+",
                style = MaterialTheme.typography.labelSmall,
                color = MutedSlateText
            )
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            // One-tap language switcher (EN / HI / AS / AUTO)
            Surface(
                onClick = onCycleLanguage,
                color = Color.White.copy(alpha = 0.08f),
                shape = CircleShape,
                modifier = Modifier
                    .border(0.8.dp, Color.White.copy(alpha = 0.22f), CircleShape)
                    .testTag("language_switcher_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Translate,
                        contentDescription = "Switch language",
                        tint = CyanGlow,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = language.shortCode,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = IcePearl
                    )
                }
            }

            IconButton(
                onClick = onOpenVault,
                modifier = Modifier.testTag("header_vault_button")
            ) {
                Icon(
                    imageVector = Icons.Outlined.Lock,
                    contentDescription = stringResource(R.string.cd_open_vault),
                    tint = MistText,
                    modifier = Modifier.size(20.dp)
                )
            }

            IconButton(
                onClick = onOpenControls,
                modifier = Modifier.testTag("header_controls_button")
            ) {
                Icon(
                    imageVector = Icons.Outlined.Speed,
                    contentDescription = stringResource(R.string.cd_open_controls),
                    tint = MistText,
                    modifier = Modifier.size(20.dp)
                )
            }

            AnimatedVisibility(visible = hasMessages, enter = fadeIn(), exit = fadeOut()) {
                IconButton(
                    onClick = onClearChat,
                    modifier = Modifier.testTag("clear_chat_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteSweep,
                        contentDescription = stringResource(R.string.cd_clear_chat),
                        tint = MutedSlateText,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ArthurWelcomeContent(
    language: AssistantLanguage,
    isOnline: Boolean,
    onQuickPrompt: (String) -> Unit,
    onOpenLive: () -> Unit
) {
    val greeting = when (language) {
        AssistantLanguage.HINDI -> "नमस्ते, मैं आर्थर हूँ"
        AssistantLanguage.ASSAMESE -> "নমস্কাৰ, মই আৰ্থাৰ"
        else -> "Hey, I'm Arthur"
    }
    val subGreeting = when (language) {
        AssistantLanguage.HINDI -> "आज क्या सीखना या करना है?"
        AssistantLanguage.ASSAMESE -> "আজি কি শিকিব বা কৰিব বিচাৰে?"
        else -> "Your calm daily companion across English, Hindi & Assamese."
    }
    val suggestions = listOf(
        "Summarize Atomic Habits in 5 clear points",
        "অসমৰ ইতিহাসৰ ৩ টা গুৰুত্বপূৰ্ণ ঘটনা কোৱা",
        "हिंदी में आज का 2 मिनट का विज्ञान तथ्य बताओ",
        "Set alarm for 7:00 am"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        LiveOrb(
            state = if (isOnline) OrbState.IDLE else OrbState.OFFLINE,
            size = 148.dp,
            modifier = Modifier
                .clip(CircleShape)
                .clickable { onOpenLive() }
                .testTag("welcome_orb_button")
        )
        Spacer(modifier = Modifier.height(14.dp))
        Text(
            text = greeting,
            style = MaterialTheme.typography.headlineLarge,
            color = IcePearl
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = subGreeting,
            style = MaterialTheme.typography.bodyMedium,
            color = MistText
        )
        Spacer(modifier = Modifier.height(22.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            suggestions.forEachIndexed { idx, prompt ->
                GlassCard(
                    shape = RoundedCornerShape(18.dp),
                    contentPadding = 14.dp,
                    onClick = { onQuickPrompt(prompt) },
                    modifier = Modifier
                        .width(210.dp)
                        .testTag("suggestion_card_$idx")
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = CyanGlow,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = prompt,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                            color = IcePearl,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ChatBubbleItem(
    message: ChatMessageEntity,
    onSpeak: () -> Unit,
    onSaveToMemory: () -> Unit
) {
    val isUser = message.role == "user"
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
    ) {
        if (isUser) {
            Box(
                modifier = Modifier
                    .widthIn(max = 300.dp)
                    .clip(RoundedCornerShape(22.dp, 22.dp, 6.dp, 22.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(
                                ElectricCyan.copy(alpha = 0.30f),
                                PrismViolet.copy(alpha = 0.32f)
                            )
                        )
                    )
                    .border(
                        width = 1.dp,
                        brush = refractiveRimBrush(topAlpha = 0.45f, cyanAlpha = 0.35f, violetAlpha = 0.30f),
                        shape = RoundedCornerShape(22.dp, 22.dp, 6.dp, 22.dp)
                    )
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                Text(
                    text = message.content,
                    style = MaterialTheme.typography.bodyLarge,
                    color = IcePearl
                )
            }
        } else {
            GlassCard(
                modifier = Modifier.fillMaxWidth(0.95f),
                shape = RoundedCornerShape(22.dp, 22.dp, 22.dp, 6.dp),
                accentTint = if (message.isError) RoseAlert else ElectricCyan,
                contentPadding = 14.dp
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = message.sourceBadge,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (message.isError) RoseAlert else CyanGlow
                        )
                        if (!message.isError) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(onClick = onSpeak) {
                                    Icon(
                                        imageVector = Icons.Outlined.VolumeUp,
                                        contentDescription = "Read aloud",
                                        tint = MistText,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                IconButton(onClick = onSaveToMemory) {
                                    Icon(
                                        imageVector = Icons.Outlined.BookmarkAdd,
                                        contentDescription = "Save to memory",
                                        tint = MistText,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                    StructuredAssistantText(
                        markdown = message.content,
                        textColor = if (message.isError) RoseAlert else IcePearl
                    )
                }
            }
        }
    }
}

@Composable
private fun StreamingBubbleItem(streaming: StreamingMessage) {
    GlassCard(
        modifier = Modifier.fillMaxWidth(0.95f),
        shape = RoundedCornerShape(22.dp, 22.dp, 22.dp, 6.dp),
        accentTint = ElectricCyan,
        elevated = true,
        contentPadding = 14.dp
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(14.dp),
                    strokeWidth = 2.dp,
                    color = CyanGlow
                )
                Text(
                    text = streaming.badge,
                    style = MaterialTheme.typography.labelSmall,
                    color = CyanGlow
                )
            }
            if (streaming.citedTitles.isNotEmpty()) {
                Text(
                    text = "Using memory: ${streaming.citedTitles.take(2).joinToString(", ")}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MutedSlateText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (streaming.text.isNotEmpty()) {
                StructuredAssistantText(markdown = streaming.text)
            }
        }
    }
}

@Composable
private fun GlassComposerBar(
    value: String,
    onValueChange: (String) -> Unit,
    isGenerating: Boolean,
    isListening: Boolean,
    onSend: () -> Unit,
    onStop: () -> Unit,
    onVoiceClick: () -> Unit
) {
    GlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        shape = RoundedCornerShape(30.dp),
        elevated = true,
        contentPadding = 6.dp
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onVoiceClick,
                modifier = Modifier.testTag("composer_mic_button")
            ) {
                Icon(
                    imageVector = Icons.Outlined.Mic,
                    contentDescription = stringResource(R.string.cd_voice_input),
                    tint = if (isListening) EmeraldSafe else MistText,
                    modifier = Modifier.size(22.dp)
                )
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 4.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                if (value.isEmpty()) {
                    Text(
                        text = if (isListening) "Listening…" else stringResource(R.string.msg_placeholder),
                        style = MaterialTheme.typography.bodyLarge,
                        color = if (isListening) EmeraldSafe else MutedSlateText
                    )
                }
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = IcePearl),
                    cursorBrush = SolidColor(CyanGlow),
                    maxLines = 4,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = { if (value.isNotBlank()) onSend() }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("composer_input")
                )
            }

            Spacer(modifier = Modifier.width(6.dp))

            val canSend = value.isNotBlank()
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(
                        when {
                            isGenerating -> RoseAlert.copy(alpha = 0.9f)
                            canSend -> Brush.linearGradient(listOf(ElectricCyan, PrismViolet)).let { Color.Transparent }
                            else -> Color.White.copy(alpha = 0.10f)
                        }
                    )
                    .let { base ->
                        if (!isGenerating && canSend) {
                            base.background(Brush.linearGradient(listOf(ElectricCyan, PrismViolet)))
                        } else base
                    }
                    .clickable(enabled = isGenerating || canSend) {
                        if (isGenerating) onStop() else onSend()
                    }
                    .testTag("composer_send_button")
            ) {
                Icon(
                    imageVector = if (isGenerating) Icons.Outlined.Stop else Icons.AutoMirrored.Rounded.Send,
                    contentDescription = if (isGenerating) stringResource(R.string.cd_stop_speaking) else stringResource(R.string.cd_send_message),
                    tint = if (isGenerating || canSend) ObsidianVoid else MutedSlateText,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}
