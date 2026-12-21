package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.model.AssistantMessage
import com.example.model.AssistantMode
import com.example.model.ItemType
import com.example.model.TonnyState
import com.example.model.VoiceParseDraftData
import com.example.ui.components.TonnyForestCallScene
import com.example.ui.components.TonnyMiniAvatar
import com.example.ui.theme.TonnyAmberBright
import com.example.ui.theme.TonnyBg
import com.example.ui.theme.TonnyBorder
import com.example.ui.theme.TonnyCoral
import com.example.ui.theme.TonnyCoralSoft
import com.example.ui.theme.TonnyCyan
import com.example.ui.theme.TonnyCyanBright
import com.example.ui.theme.TonnyCyanSoft
import com.example.ui.theme.TonnyEmerald
import com.example.ui.theme.TonnyEmeraldBright
import com.example.ui.theme.TonnyEmeraldSoft
import com.example.ui.theme.TonnySurface
import com.example.ui.theme.TonnySurfaceElevated
import com.example.ui.theme.TonnySurfaceHighlight
import com.example.ui.theme.TonnyTextMuted
import com.example.ui.theme.TonnyTextPrimary
import com.example.ui.theme.TonnyTextSecondary
import com.example.ui.viewmodel.TonnyPlannerUiState
import com.example.utils.DateTimeUtils
import com.example.utils.SpeechCaptureHelper
import com.example.utils.TonnyTtsManager

@Composable
fun TonnySpaceScreen(
    uiState: TonnyPlannerUiState,
    onBackClick: () -> Unit,
    onComposerTextChanged: (String) -> Unit,
    onListeningChanged: (Boolean) -> Unit,
    onVoiceError: (String?) -> Unit,
    onFallbackToText: () -> Unit,
    onTtsSupportedChanged: (Boolean) -> Unit,
    onToggleTtsMuted: () -> Unit,
    onSendMessage: (text: String, speakFn: (String) -> Boolean) -> Unit,
    onTtsSpeakingStarted: () -> Unit,
    onTtsSpeakingFinished: () -> Unit,
    onAudioLevelChanged: (Float) -> Unit,
    onUpdateMessageDraft: (messageId: String, draft: VoiceParseDraftData) -> Unit,
    onConfirmMessageDraft: (messageId: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val assistant = uiState.assistant
    val use24h = uiState.userProfile.preferences.use24HourFormat
    val listState = rememberLazyListState()
    val inputFocusRequester = remember { FocusRequester() }
    var showInfoDialog by remember { mutableStateOf(false) }

    // Modular Spanish TTS manager with silent fallback + mouth-sync & Analyser volume hook
    val ttsManager = remember(context) {
        TonnyTtsManager(
            context = context,
            onSpeakingStarted = onTtsSpeakingStarted,
            onSpeakingFinished = onTtsSpeakingFinished,
            onAvailabilityChanged = onTtsSupportedChanged,
            onAudioLevelChanged = onAudioLevelChanged
        )
    }

    LaunchedEffect(assistant.isTtsMuted) {
        ttsManager.setMuted(assistant.isTtsMuted)
    }

    val speechHelper = remember(context) {
        SpeechCaptureHelper(
            context = context,
            onPartialResult = { partial -> onComposerTextChanged(partial) },
            onFinalResult = { finalText ->
                onComposerTextChanged(finalText)
                onSendMessage(finalText) { reply -> ttsManager.speak(reply) }
            },
            onErrorMessage = { error -> onVoiceError(error) },
            onListeningChanged = { listening -> onListeningChanged(listening) },
            onFallbackToText = {
                onFallbackToText()
                runCatching { inputFocusRequester.requestFocus() }
            }
        )
    }

    DisposableEffect(ttsManager, speechHelper) {
        onDispose {
            speechHelper.destroy()
            ttsManager.shutdown()
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            speechHelper.startListening()
        } else {
            // Silent fallback to text composer when mic permission is denied
            onFallbackToText()
            runCatching { inputFocusRequester.requestFocus() }
        }
    }

    LaunchedEffect(assistant.messages.size) {
        if (assistant.messages.isNotEmpty()) {
            listState.animateScrollToItem(assistant.messages.lastIndex)
        }
    }

    val statusDotColor = when (assistant.mode) {
        AssistantMode.IDLE -> TonnyEmeraldBright
        AssistantMode.LISTENING -> TonnyCyanBright
        AssistantMode.THINKING -> TonnyAmberBright
        AssistantMode.SPEAKING -> TonnyEmeraldBright
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(TonnyBg)
            .imePadding()
            .testTag("tonny_space_screen")
    ) {
        // Upper Scenic Call Stage (Tonny capybara with glasses + forest + animated mouth)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(0.42f)
        ) {
            TonnyForestCallScene(
                mode = assistant.mode,
                isMouthOpen = assistant.isMouthOpen,
                audioLevel = assistant.audioLevel,
                modifier = Modifier.fillMaxSize()
            )

            // Overlaid Top Bar matching reference screenshot
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onBackClick,
                        modifier = Modifier
                            .testTag("tonny_back_button")
                            .minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Volver a Bandeja",
                            tint = Color.White
                        )
                    }

                    Column {
                        Text(
                            text = "Tonny — Asistente",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(statusDotColor)
                            )
                            Text(
                                text = assistant.mode.statusLabel,
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.92f)
                            )
                        }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onToggleTtsMuted,
                        modifier = Modifier
                            .testTag("tonny_tts_toggle")
                            .minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = if (assistant.isTtsMuted) Icons.Rounded.VolumeOff else Icons.Rounded.VolumeUp,
                            contentDescription = if (assistant.isTtsMuted) "Activar voz de Tonny" else "Silenciar voz de Tonny",
                            tint = Color.White
                        )
                    }
                    IconButton(
                        onClick = { showInfoDialog = true },
                        modifier = Modifier
                            .testTag("tonny_info_button")
                            .minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Info,
                            contentDescription = "Información del asistente",
                            tint = Color.White
                        )
                    }
                }
            }

            // Active state badge at bottom-center of forest scene
            if (assistant.mode != AssistantMode.IDLE) {
                Surface(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 10.dp),
                    shape = RoundedCornerShape(999.dp),
                    color = TonnyBg.copy(alpha = 0.78f),
                    border = BorderStroke(1.dp, statusDotColor.copy(alpha = 0.6f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.GraphicEq,
                            contentDescription = null,
                            tint = statusDotColor,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = assistant.mode.statusLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White
                        )
                    }
                }
            }
        }

        // Conversation Stream matching reference chat bubbles
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxWidth()
                .weight(0.58f),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (!assistant.voiceError.isNullOrBlank()) {
                item(key = "voice-error-banner") {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = TonnyCoralSoft,
                        border = BorderStroke(1.dp, TonnyCoral.copy(alpha = 0.4f))
                    ) {
                        Text(
                            text = assistant.voiceError,
                            style = MaterialTheme.typography.bodySmall,
                            color = TonnyCoral,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }
            }

            items(assistant.messages, key = { it.id }) { message ->
                AssistantChatRow(
                    message = message,
                    use24HourFormat = use24h,
                    onUpdateDraft = { updated -> onUpdateMessageDraft(message.id, updated) },
                    onConfirmDraft = { onConfirmMessageDraft(message.id) }
                )
            }
        }

        // Bottom Call/Chat Composer Pill matching reference screenshot
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(TonnyBg)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(999.dp),
                color = TonnySurface,
                border = BorderStroke(
                    1.dp,
                    if (assistant.mode == AssistantMode.LISTENING) TonnyCyan else TonnyBorder
                )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = {
                            if (assistant.mode == AssistantMode.LISTENING) {
                                speechHelper.stopListening()
                            } else {
                                ttsManager.stop()
                                if (!speechHelper.isAvailable()) {
                                    // Silent fallback to text input when device speech recognition isn't available
                                    onFallbackToText()
                                    runCatching { inputFocusRequester.requestFocus() }
                                } else {
                                    val hasPerm = ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.RECORD_AUDIO
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (hasPerm) {
                                        speechHelper.startListening()
                                    } else {
                                        permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    }
                                }
                            }
                        },
                        modifier = Modifier
                            .testTag("voice_mic_button")
                            .minimumInteractiveComponentSize()
                            .clip(CircleShape)
                            .background(
                                if (assistant.mode == AssistantMode.LISTENING) TonnyCoralSoft
                                else Color.Transparent
                            )
                    ) {
                        Icon(
                            imageVector = if (assistant.mode == AssistantMode.LISTENING) Icons.Rounded.Stop else Icons.Rounded.Mic,
                            contentDescription = if (assistant.mode == AssistantMode.LISTENING) "Detener dictado" else "Hablar por micrófono",
                            tint = if (assistant.mode == AssistantMode.LISTENING) TonnyCoral else TonnyTextSecondary,
                            modifier = Modifier.size(21.dp)
                        )
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 4.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        if (assistant.composerText.isEmpty()) {
                            Text(
                                text = "Habla con Tonny...",
                                style = MaterialTheme.typography.bodyLarge,
                                color = TonnyTextMuted
                            )
                        }
                        BasicTextField(
                            value = assistant.composerText,
                            onValueChange = onComposerTextChanged,
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyLarge.copy(color = TonnyTextPrimary),
                            cursorBrush = SolidColor(TonnyCyanBright),
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(inputFocusRequester)
                                .testTag("voice_transcript_input")
                        )
                    }
                }
            }

            Surface(
                onClick = {
                    if (assistant.composerText.isNotBlank()) {
                        onSendMessage(assistant.composerText) { reply -> ttsManager.speak(reply) }
                    }
                },
                modifier = Modifier
                    .size(48.dp)
                    .testTag("assistant_send_button"),
                shape = CircleShape,
                color = if (assistant.composerText.isNotBlank()) TonnyCyan else TonnySurfaceHighlight
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Send,
                        contentDescription = "Enviar mensaje a Tonny",
                        tint = if (assistant.composerText.isNotBlank()) Color.White else TonnyTextMuted,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }

    if (showInfoDialog) {
        AlertDialog(
            onDismissRequest = { showInfoDialog = false },
            containerColor = TonnySurface,
            titleContentColor = TonnyTextPrimary,
            textContentColor = TonnyTextSecondary,
            title = { Text("Tonny — Asistente de Voz") },
            text = {
                Text(
                    "Puedes escribir o dictar en español cosas como:\n" +
                        "• \"Meditar cada mañana a las 7\"\n" +
                        "• \"Reunión mañana de 18:00 a 19:00\"\n\n" +
                        "Voz TTS: ${if (assistant.ttsSupported) "Disponible" else "Modo texto silencioso (sin TTS)"}\n" +
                        "Nivel actual: ${uiState.gamification.currentLevel} (${uiState.gamification.totalXp} XP)"
                )
            },
            confirmButton = {
                TextButton(onClick = { showInfoDialog = false }) {
                    Text("Entendido", color = TonnyCyanBright)
                }
            }
        )
    }
}

@Composable
private fun AssistantChatRow(
    message: AssistantMessage,
    use24HourFormat: Boolean,
    onUpdateDraft: (VoiceParseDraftData) -> Unit,
    onConfirmDraft: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (message.fromTonny) Alignment.Start else Alignment.End,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            horizontalArrangement = if (message.fromTonny) Arrangement.Start else Arrangement.End,
            verticalAlignment = Alignment.Top
        ) {
            if (message.fromTonny) {
                TonnyMiniAvatar(state = TonnyState.IDLE, size = 32.dp)
                Spacer(modifier = Modifier.width(8.dp))
            }

            Surface(
                modifier = Modifier.widthIn(max = 278.dp),
                shape = RoundedCornerShape(
                    topStart = if (message.fromTonny) 6.dp else 18.dp,
                    topEnd = if (message.fromTonny) 18.dp else 6.dp,
                    bottomStart = 18.dp,
                    bottomEnd = 18.dp
                ),
                color = if (message.fromTonny) TonnySurfaceElevated else TonnyCyan
            ) {
                Text(
                    text = message.text,
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (message.fromTonny) TonnyTextPrimary else Color.White,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                )
            }
        }

        // Inline editable task/habit confirmation card right inside the chat stream
        val draft = message.suggestedDraft
        if (draft != null) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 40.dp)
                    .testTag("assistant_draft_card_${message.id}"),
                shape = RoundedCornerShape(16.dp),
                color = TonnySurface,
                border = BorderStroke(
                    1.dp,
                    if (message.draftSaved) TonnyEmerald else TonnyBorder
                )
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = draft.title,
                        onValueChange = { if (!message.draftSaved) onUpdateDraft(draft.copy(title = it)) },
                        enabled = !message.draftSaved,
                        label = { Text("Título") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = TonnyCyan,
                            unfocusedBorderColor = TonnyBorder,
                            focusedTextColor = TonnyTextPrimary,
                            unfocusedTextColor = TonnyTextPrimary
                        )
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ItemType.entries.forEach { type ->
                            FilterChip(
                                selected = draft.type == type,
                                onClick = { if (!message.draftSaved) onUpdateDraft(draft.copy(type = type)) },
                                label = { Text(type.displayLabel) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = if (type == ItemType.HABIT) TonnyEmeraldSoft else TonnyCyanSoft,
                                    selectedLabelColor = if (type == ItemType.HABIT) TonnyEmeraldBright else TonnyCyanBright
                                )
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = draft.startTime,
                            onValueChange = { if (!message.draftSaved) onUpdateDraft(draft.copy(startTime = it)) },
                            enabled = !message.draftSaved,
                            label = { Text("Inicio") },
                            placeholder = { Text("09:00") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = TonnyCyan,
                                unfocusedBorderColor = TonnyBorder,
                                focusedTextColor = TonnyTextPrimary,
                                unfocusedTextColor = TonnyTextPrimary
                            )
                        )
                        OutlinedTextField(
                            value = draft.endTime,
                            onValueChange = { if (!message.draftSaved) onUpdateDraft(draft.copy(endTime = it)) },
                            enabled = !message.draftSaved,
                            label = { Text("Fin") },
                            placeholder = { Text("10:00") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = TonnyCyan,
                                unfocusedBorderColor = TonnyBorder,
                                focusedTextColor = TonnyTextPrimary,
                                unfocusedTextColor = TonnyTextPrimary
                            )
                        )
                    }

                    val formattedTime = DateTimeUtils.formatTimeRange(
                        draft.startTime,
                        draft.endTime,
                        use24HourFormat
                    )
                    Text(
                        text = DateTimeUtils.formatReadableDate(draft.scheduledDate) +
                            if (!formattedTime.isNullOrBlank()) " · $formattedTime"
                            else " · Sin hora fija",
                        style = MaterialTheme.typography.bodySmall,
                        color = TonnyTextSecondary
                    )

                    if (message.draftSaved) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Rounded.CheckCircle, null, tint = TonnyEmeraldBright, modifier = Modifier.size(16.dp))
                            Text(
                                text = "Guardado en tu agenda",
                                style = MaterialTheme.typography.labelMedium,
                                color = TonnyEmeraldBright
                            )
                        }
                    } else {
                        Button(
                            onClick = onConfirmDraft,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("voice_confirm_save_button"),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = TonnyEmerald,
                                contentColor = Color(0xFF062112)
                            )
                        ) {
                            Icon(Icons.Rounded.CheckCircle, null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Agregar a mi calendario", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}
