package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.R
import com.example.model.ItemType
import com.example.model.OnboardingAnswers
import com.example.ui.components.TonnyOnboardingCharacter
import com.example.ui.theme.TonnyAmberBright
import com.example.ui.theme.TonnyBorder
import com.example.ui.theme.TonnyBorderStrong
import com.example.ui.theme.TonnyCoral
import com.example.ui.theme.TonnyCyan
import com.example.ui.theme.TonnyCyanBright
import com.example.ui.theme.TonnyEmerald
import com.example.ui.theme.TonnyEmeraldBright
import com.example.ui.theme.TonnyEmeraldSoft
import com.example.ui.theme.TonnyCyanSoft
import com.example.ui.theme.TonnyPurpleBright
import com.example.ui.theme.TonnyPurpleSoft
import com.example.ui.theme.TonnySurfaceElevated
import com.example.ui.theme.TonnySurfaceHighlight
import com.example.ui.theme.TonnyTextMuted
import com.example.ui.theme.TonnyTextPrimary
import com.example.ui.theme.TonnyTextSecondary
import com.example.utils.TonnyTtsManager
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private data class OnboardingOption(
    val id: String,
    val label: String,
    val tag: String? = null,
    val icon: ImageVector,
    val iconTint: Color
)

/**
 * Reordered 4-step Onboarding + editable micro-action + optional cloud auth step:
 * 1) Objetivo principal
 * 2) Tiempo diario disponible (sin presiones ni rachas agresivas)
 * 3) Preferencia de captura o momento base
 * 4) ¿Cómo conociste Tonny? (final & opcional)
 * 5) Micro-acción útil: ejemplo editable para crear el primer elemento
 * 6) Guarda tu progreso: Google Sign-In, Email/Password o continuar sin cuenta (offline-first)
 */
@Composable
fun OnboardingScreen(
    initialAnswers: OnboardingAnswers,
    isAlreadyAuthenticated: Boolean = false,
    isAuthLoading: Boolean = false,
    authErrorMessage: String? = null,
    onClearAuthError: () -> Unit = {},
    onComplete: (
        mainGoal: String,
        dailyMinutes: Int,
        capturePreference: String,
        discoverySource: String,
        firstItemTitle: String?,
        firstItemType: ItemType,
        firstItemStartTime: String?,
        firstItemEndTime: String?
    ) -> Unit,
    onCompleteWithEmailAuth: (
        mainGoal: String,
        dailyMinutes: Int,
        capturePreference: String,
        discoverySource: String,
        firstItemTitle: String?,
        firstItemType: ItemType,
        firstItemStartTime: String?,
        firstItemEndTime: String?,
        displayName: String,
        email: String,
        password: String,
        isRegister: Boolean
    ) -> Unit = { _, _, _, _, _, _, _, _, _, _, _, _ -> },
    onContinueWithGoogle: (
        mainGoal: String,
        dailyMinutes: Int,
        capturePreference: String,
        discoverySource: String,
        firstItemTitle: String?,
        firstItemType: ItemType,
        firstItemStartTime: String?,
        firstItemEndTime: String?
    ) -> Unit = { _, _, _, _, _, _, _, _ -> },
    onSkip: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    var stepIndex by remember { mutableIntStateOf(0) }
    var selectedGoal by remember(initialAnswers.mainGoal) { mutableStateOf(initialAnswers.mainGoal) }
    var selectedMinutes by remember(initialAnswers.dailyMinutes) {
        mutableStateOf(if (initialAnswers.dailyMinutes > 0) initialAnswers.dailyMinutes.toString() else "15")
    }
    var selectedCapture by remember(initialAnswers.capturePreference) { mutableStateOf(initialAnswers.capturePreference) }
    var selectedSource by remember(initialAnswers.discoverySource) { mutableStateOf(initialAnswers.discoverySource) }

    // Editable first-item micro-action fields (initialized when reaching step 4)
    var firstTitle by remember { mutableStateOf("") }
    var firstType by remember { mutableStateOf(ItemType.TASK) }
    var firstStart by remember { mutableStateOf("09:00") }
    var firstEnd by remember { mutableStateOf("09:30") }

    // Final optional auth step state (step 5)
    var isRegisterMode by remember { mutableStateOf(true) }
    var authDisplayName by remember { mutableStateOf("") }
    var authEmail by remember { mutableStateOf("") }
    var authPassword by remember { mutableStateOf("") }
    var localValidationError by remember { mutableStateOf<String?>(null) }

    // Layered Tonny TTS + silent visual talking fallback
    var isTtsReady by remember { mutableStateOf(false) }
    var isTtsSpeaking by remember { mutableStateOf(false) }
    var isFallbackTalking by remember { mutableStateOf(false) }
    var lastTtsSpokenStep by remember { mutableIntStateOf(-1) }

    val ttsManager = remember(context) {
        TonnyTtsManager(
            context = context,
            onSpeakingStarted = {
                isFallbackTalking = false
                isTtsSpeaking = true
            },
            onSpeakingFinished = {
                isTtsSpeaking = false
            },
            onAvailabilityChanged = { available ->
                isTtsReady = available
            }
        )
    }

    DisposableEffect(ttsManager) {
        onDispose {
            ttsManager.shutdown()
        }
    }

    val seedMicroActionDefaults: () -> Unit = {
        if (firstTitle.isBlank()) {
            when (selectedGoal) {
                "Crear hábitos" -> {
                    firstTitle = "Respiración consciente 5 min"
                    firstType = ItemType.HABIT
                }
                "Modo Foco" -> {
                    firstTitle = "Bloque de foco sin distracciones"
                    firstType = ItemType.TASK
                }
                "Planificar por voz" -> {
                    firstTitle = "Dictar mis 2 prioridades de hoy"
                    firstType = ItemType.TASK
                }
                else -> {
                    firstTitle = "Revisar mi prioridad principal de hoy"
                    firstType = ItemType.TASK
                }
            }
            if (selectedCapture == "Mañana x1.5") {
                firstStart = "08:30"
                firstEnd = "09:00"
            }
        }
    }

    val totalSteps = 6
    val progress = (stepIndex + 1).toFloat() / totalSteps.toFloat()

    val questionText = when (stepIndex) {
        0 -> "¿Qué te gustaría lograr primero con Tonny?"
        1 -> "¿Cuánto tiempo diario se siente cómodo para ti? Sin presiones ni rachas."
        2 -> "¿Cómo prefieres capturar y organizar tu día?"
        3 -> "¿Cómo conociste Tonny? (Opcional)"
        4 -> "¡Listo! Empecemos con tu primer elemento editable:"
        else -> "Guarda tu progreso"
    }

    // Read each question aloud with TTS, falling back to a brief visual talking cycle if TTS is unavailable
    LaunchedEffect(stepIndex, isTtsReady) {
        if (isTtsReady && lastTtsSpokenStep != stepIndex) {
            val started = ttsManager.speak(questionText)
            if (started) {
                lastTtsSpokenStep = stepIndex
                isFallbackTalking = false
                return@LaunchedEffect
            }
        }
        if (lastTtsSpokenStep != stepIndex) {
            isFallbackTalking = true
            delay(1650L)
            isFallbackTalking = false
        }
    }

    val isTalking = isTtsSpeaking || isFallbackTalking

    BackHandler {
        if (stepIndex > 0) {
            stepIndex -= 1
        } else {
            ttsManager.stop()
            onSkip()
        }
    }

    val options = remember(stepIndex) {
        when (stepIndex) {
            0 -> listOf(
                OnboardingOption("Organizar tareas", "Organizar mis tareas con calma", null, Icons.Rounded.TaskAlt, TonnyCyanBright),
                OnboardingOption("Crear hábitos", "Construir hábitos diarios realistas", null, Icons.Rounded.Repeat, TonnyEmeraldBright),
                OnboardingOption("Modo Foco", "Avanzar en bloques de foco", null, Icons.Rounded.CenterFocusStrong, TonnyPurpleBright),
                OnboardingOption("Planificar por voz", "Dictar pendientes rápido a Tonny", null, Icons.Rounded.Mic, TonnyAmberBright)
            )
            1 -> listOf(
                OnboardingOption("5", "5 min / día", "Suave", Icons.Rounded.Schedule, TonnyEmeraldBright),
                OnboardingOption("10", "10 min / día", "Equilibrado", Icons.Rounded.Schedule, TonnyCyanBright),
                OnboardingOption("15", "15 min / día", "Enfocado", Icons.Rounded.Bolt, TonnyAmberBright),
                OnboardingOption("25", "25 min / día", "Profundo", Icons.Rounded.AutoAwesome, TonnyPurpleBright)
            )
            2 -> listOf(
                OnboardingOption("Mañana x1.5", "Aprovechar la mañana (bonus x1.5)", null, Icons.Rounded.WbSunny, TonnyAmberBright),
                OnboardingOption("Voz con Tonny", "Hablar con Tonny en modo llamada", null, Icons.Rounded.Mic, TonnyCyanBright),
                OnboardingOption("Calendario visual", "Ver mi día en línea de tiempo", null, Icons.Rounded.CalendarMonth, TonnyEmeraldBright),
                OnboardingOption("Mixto tranquilo", "Combinar voz y bandeja a mi ritmo", null, Icons.Rounded.AutoAwesome, TonnyPurpleBright)
            )
            else -> listOf(
                OnboardingOption("TikTok", "TikTok", null, Icons.Rounded.PlayCircle, TonnyCyanBright),
                OnboardingOption("YouTube", "YouTube", null, Icons.Rounded.PlayCircle, TonnyAmberBright),
                OnboardingOption("Google", "Búsqueda en Google", null, Icons.Rounded.Search, TonnyEmeraldBright),
                OnboardingOption("Redes sociales", "Instagram / Facebook", null, Icons.Rounded.Share, TonnyPurpleBright),
                OnboardingOption("Amigos/Familia", "Amigos o familia", null, Icons.Rounded.Groups, TonnyAmberBright),
                OnboardingOption("Blog/Comunidad", "Artículo o comunidad", null, Icons.Rounded.Public, TonnyTextSecondary)
            )
        }
    }

    val currentSelection = when (stepIndex) {
        0 -> selectedGoal
        1 -> selectedMinutes
        2 -> selectedCapture
        3 -> selectedSource
        else -> firstTitle
    }

    val isContinueEnabled = when (stepIndex) {
        3 -> true // Optional discovery source!
        4 -> true // Can save edited item or move to final auth step
        5 -> if (isAlreadyAuthenticated) true else !isAuthLoading && authEmail.isNotBlank() && authPassword.isNotBlank()
        else -> currentSelection.isNotBlank()
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .testTag("onboarding_screen")
    ) {
        val tonnySize = when {
            stepIndex == 5 -> if (maxHeight < 680.dp) 82.dp else 112.dp
            maxHeight < 680.dp -> 150.dp
            else -> 195.dp
        }

        // Back layer: Scenic forest image with blur applied ONLY to the background
        Image(
            painter = painterResource(id = R.drawable.bg_forest),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .blur(radius = 10.dp, edgeTreatment = BlurredEdgeTreatment.Rectangle)
        )

        // Contrast scrim: darker at the top for crisp question/card readability and at the bottom CTA
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.0f to Color(0xDE061118),
                            0.38f to Color(0xBD08151F),
                            0.72f to Color(0x7008151F),
                            1.0f to Color(0xE6061118)
                        )
                    )
                )
        )

        // Foreground layout
        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .padding(horizontal = 18.dp, vertical = 12.dp)
        ) {
            // Top Progress Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(
                    onClick = {
                        if (stepIndex > 0) {
                            stepIndex -= 1
                        } else {
                            ttsManager.stop()
                            onSkip()
                        }
                    },
                    modifier = Modifier
                        .testTag("onboarding_back_button")
                        .minimumInteractiveComponentSize()
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Atrás",
                        tint = TonnyTextSecondary
                    )
                }

                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .weight(1f)
                        .height(10.dp)
                        .clip(RoundedCornerShape(999.dp)),
                    color = TonnyCyan,
                    trackColor = TonnySurfaceHighlight.copy(alpha = 0.85f),
                    strokeCap = StrokeCap.Round
                )

                TextButton(
                    onClick = {
                        if (stepIndex == 3) {
                            seedMicroActionDefaults()
                            stepIndex = 4
                        } else {
                            ttsManager.stop()
                            onSkip()
                        }
                    },
                    modifier = Modifier.testTag("onboarding_skip_button")
                ) {
                    Text(
                        text = if (stepIndex == 3) "Saltar" else "Omitir",
                        color = TonnyTextSecondary
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Centered question across full width, without avatar or box/border
            AnimatedContent(
                targetState = stepIndex,
                transitionSpec = {
                    (slideInHorizontally(animationSpec = tween(280)) + fadeIn(animationSpec = tween(280))) togetherWith
                        (slideOutHorizontally(animationSpec = tween(280)) + fadeOut(animationSpec = tween(160)))
                },
                label = "onboarding_question_transition",
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp)
            ) { targetStep ->
                val animatedQuestion = when (targetStep) {
                    0 -> "¿Qué te gustaría lograr primero con Tonny?"
                    1 -> "¿Cuánto tiempo diario se siente cómodo para ti? Sin presiones ni rachas."
                    2 -> "¿Cómo prefieres capturar y organizar tu día?"
                    3 -> "¿Cómo conociste Tonny? (Opcional)"
                    4 -> "¡Listo! Empecemos con tu primer elemento editable:"
                    else -> "Guarda tu progreso"
                }
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = animatedQuestion,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = TonnyTextPrimary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (targetStep == 5) {
                        Text(
                            text = if (isAlreadyAuthenticated) {
                                "Tu cuenta ya está conectada. Todo se sincronizará al entrar."
                            } else {
                                "Sincroniza tu cuenta en la nube o usa Tonny offline por ahora."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = TonnyTextSecondary,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Middle content (staggered answer cards or final editable micro-action)
            if (stepIndex < 4) {
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    itemsIndexed(
                        items = options,
                        key = { _, opt -> "$stepIndex-${opt.id}" }
                    ) { index, option ->
                        val isSelected = currentSelection == option.id
                        StaggeredOptionCard(
                            index = index,
                            stepKey = stepIndex,
                            option = option,
                            isSelected = isSelected,
                            onClick = {
                                when (stepIndex) {
                                    0 -> selectedGoal = option.id
                                    1 -> selectedMinutes = option.id
                                    2 -> selectedCapture = option.id
                                    3 -> selectedSource = if (selectedSource == option.id) "" else option.id
                                }
                            }
                        )
                    }
                }
            } else if (stepIndex == 4) {
                // Step 5: Useful editable micro-action card
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        color = Color(0xD910212D),
                        border = BorderStroke(1.dp, TonnyEmerald.copy(alpha = 0.55f))
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.Rounded.AutoAwesome, null, tint = TonnyAmberBright, modifier = Modifier.size(18.dp))
                                Text(
                                    text = "Tu primer elemento de hoy (editable)",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = TonnyTextPrimary
                                )
                            }

                            OutlinedTextField(
                                value = firstTitle,
                                onValueChange = { firstTitle = it },
                                label = { Text("Título") },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("onboarding_first_item_title"),
                                shape = RoundedCornerShape(12.dp),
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
                                        selected = firstType == type,
                                        onClick = { firstType = type },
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
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedTextField(
                                    value = firstStart,
                                    onValueChange = { firstStart = it },
                                    label = { Text("Inicio (24h)") },
                                    placeholder = { Text("09:00") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = TonnyCyan,
                                        unfocusedBorderColor = TonnyBorder,
                                        focusedTextColor = TonnyTextPrimary,
                                        unfocusedTextColor = TonnyTextPrimary
                                    )
                                )
                                OutlinedTextField(
                                    value = firstEnd,
                                    onValueChange = { firstEnd = it },
                                    label = { Text("Fin (24h)") },
                                    placeholder = { Text("09:30") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = TonnyCyan,
                                        unfocusedBorderColor = TonnyBorder,
                                        focusedTextColor = TonnyTextPrimary,
                                        unfocusedTextColor = TonnyTextPrimary
                                    )
                                )
                            }
                        }
                    }

                    Text(
                        text = "Tip: si completas antes de las 12:00 sumas bonus matutino x1.5 XP.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TonnyTextSecondary,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                }
            } else {
                // Final Step (stepIndex == 5): Optional Account Sign-In / Sign-Up or continue offline
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (isAlreadyAuthenticated) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(20.dp),
                            color = Color(0xD910212D),
                            border = BorderStroke(1.dp, TonnyEmerald.copy(alpha = 0.55f))
                        ) {
                            Row(
                                modifier = Modifier.padding(18.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.VerifiedUser,
                                    contentDescription = null,
                                    tint = TonnyEmeraldBright,
                                    modifier = Modifier.size(28.dp)
                                )
                                Column {
                                    Text(
                                        text = "Sesión conectada",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = TonnyTextPrimary
                                    )
                                    Text(
                                        text = "Tus respuestas se guardarán en local y se respaldarán en Supabase.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TonnyTextSecondary
                                    )
                                }
                            }
                        }
                    } else {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(20.dp),
                            color = Color(0xD910212D),
                            border = BorderStroke(1.dp, TonnyBorderStrong)
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        localValidationError = null
                                        onClearAuthError()
                                        onContinueWithGoogle(
                                            selectedGoal.ifBlank { "Organizar tareas" },
                                            selectedMinutes.toIntOrNull() ?: 15,
                                            selectedCapture.ifBlank { "Mixto tranquilo" },
                                            selectedSource,
                                            firstTitle.takeIf { it.isNotBlank() },
                                            firstType,
                                            firstStart.takeIf { it.isNotBlank() },
                                            firstEnd.takeIf { it.isNotBlank() }
                                        )
                                    },
                                    enabled = !isAuthLoading,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("onboarding_google_auth_button"),
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(1.dp, TonnyCyan.copy(alpha = 0.65f))
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Public,
                                        contentDescription = null,
                                        tint = TonnyCyanBright,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Continuar con Google",
                                        color = TonnyTextPrimary,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    FilterChip(
                                        selected = isRegisterMode,
                                        onClick = {
                                            isRegisterMode = true
                                            localValidationError = null
                                            onClearAuthError()
                                        },
                                        label = { Text("Registrarse") },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = TonnyCyanSoft,
                                            selectedLabelColor = TonnyCyanBright
                                        )
                                    )
                                    FilterChip(
                                        selected = !isRegisterMode,
                                        onClick = {
                                            isRegisterMode = false
                                            localValidationError = null
                                            onClearAuthError()
                                        },
                                        label = { Text("Iniciar sesión") },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = TonnyPurpleSoft,
                                            selectedLabelColor = TonnyPurpleBright
                                        )
                                    )
                                }

                                if (isRegisterMode) {
                                    OutlinedTextField(
                                        value = authDisplayName,
                                        onValueChange = {
                                            authDisplayName = it
                                            localValidationError = null
                                        },
                                        label = { Text("Nombre o apodo (opcional)") },
                                        singleLine = true,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("onboarding_auth_name_input"),
                                        shape = RoundedCornerShape(12.dp),
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedBorderColor = TonnyCyan,
                                            unfocusedBorderColor = TonnyBorder,
                                            focusedTextColor = TonnyTextPrimary,
                                            unfocusedTextColor = TonnyTextPrimary
                                        )
                                    )
                                }

                                OutlinedTextField(
                                    value = authEmail,
                                    onValueChange = {
                                        authEmail = it
                                        localValidationError = null
                                        onClearAuthError()
                                    },
                                    label = { Text("Correo electrónico") },
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("onboarding_auth_email_input"),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = TonnyCyan,
                                        unfocusedBorderColor = TonnyBorder,
                                        focusedTextColor = TonnyTextPrimary,
                                        unfocusedTextColor = TonnyTextPrimary
                                    )
                                )

                                OutlinedTextField(
                                    value = authPassword,
                                    onValueChange = {
                                        authPassword = it
                                        localValidationError = null
                                        onClearAuthError()
                                    },
                                    label = { Text("Contraseña") },
                                    singleLine = true,
                                    visualTransformation = PasswordVisualTransformation(),
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Rounded.Lock,
                                            contentDescription = null,
                                            tint = TonnyTextMuted,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("onboarding_auth_password_input"),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = TonnyCyan,
                                        unfocusedBorderColor = TonnyBorder,
                                        focusedTextColor = TonnyTextPrimary,
                                        unfocusedTextColor = TonnyTextPrimary
                                    )
                                )

                                val areBothSupabaseVarsMissing =
                                    BuildConfig.SUPABASE_URL.isBlank() &&
                                        BuildConfig.SUPABASE_ANON_KEY.isBlank()
                                if (areBothSupabaseVarsMissing) {
                                    Text(
                                        text = "Modo local activo: define SUPABASE_URL y SUPABASE_ANON_KEY en .env para habilitar el respaldo en nube.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TonnyTextMuted
                                    )
                                }

                                val displayError = localValidationError ?: authErrorMessage
                                if (!displayError.isNullOrBlank()) {
                                    Text(
                                        text = displayError,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TonnyCoral,
                                        modifier = Modifier.testTag("onboarding_auth_error_text")
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Bottom anchored Tonny character with clean margin above the CONTINUAR button
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp, bottom = 12.dp),
                contentAlignment = Alignment.BottomCenter
            ) {
                TonnyOnboardingCharacter(
                    isTalking = isTalking,
                    modifier = Modifier.size(tonnySize)
                )
            }

            // Bottom CTA
            Button(
                onClick = {
                    when {
                        stepIndex == 2 -> {
                            stepIndex = 3
                        }
                        stepIndex == 3 -> {
                            seedMicroActionDefaults()
                            stepIndex = 4
                        }
                        stepIndex == 4 -> {
                            stepIndex = 5
                        }
                        stepIndex == 5 -> {
                            if (isAlreadyAuthenticated) {
                                ttsManager.stop()
                                onComplete(
                                    selectedGoal.ifBlank { "Organizar tareas" },
                                    selectedMinutes.toIntOrNull() ?: 15,
                                    selectedCapture.ifBlank { "Mixto tranquilo" },
                                    selectedSource,
                                    firstTitle.takeIf { it.isNotBlank() },
                                    firstType,
                                    firstStart.takeIf { it.isNotBlank() },
                                    firstEnd.takeIf { it.isNotBlank() }
                                )
                            } else {
                                val trimmedEmail = authEmail.trim()
                                when {
                                    !trimmedEmail.contains("@") || !trimmedEmail.contains(".") -> {
                                        localValidationError = "Ingresa un correo electrónico válido."
                                    }
                                    isRegisterMode && authPassword.length < 6 -> {
                                        localValidationError = "La contraseña debe tener al menos 6 caracteres."
                                    }
                                    else -> {
                                        localValidationError = null
                                        ttsManager.stop()
                                        onCompleteWithEmailAuth(
                                            selectedGoal.ifBlank { "Organizar tareas" },
                                            selectedMinutes.toIntOrNull() ?: 15,
                                            selectedCapture.ifBlank { "Mixto tranquilo" },
                                            selectedSource,
                                            firstTitle.takeIf { it.isNotBlank() },
                                            firstType,
                                            firstStart.takeIf { it.isNotBlank() },
                                            firstEnd.takeIf { it.isNotBlank() },
                                            authDisplayName,
                                            trimmedEmail,
                                            authPassword,
                                            isRegisterMode
                                        )
                                    }
                                }
                            }
                        }
                        else -> stepIndex += 1
                    }
                },
                enabled = isContinueEnabled,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("onboarding_continue_button"),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (stepIndex == 5) TonnyEmerald else TonnyCyan,
                    contentColor = if (stepIndex == 5) Color(0xFF062112) else Color.White,
                    disabledContainerColor = TonnySurfaceHighlight,
                    disabledContentColor = TonnyTextMuted
                )
            ) {
                if (stepIndex == 5 && isAuthLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = Color(0xFF062112)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                } else if (stepIndex == 5) {
                    Icon(Icons.Rounded.CheckCircle, null, modifier = Modifier.size(19.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                }
                Text(
                    text = when (stepIndex) {
                        3 -> if (selectedSource.isBlank()) "SALTAR Y CONTINUAR" else "CONTINUAR"
                        4 -> "CONTINUAR"
                        5 -> when {
                            isAlreadyAuthenticated -> "GUARDAR Y EMPEZAR"
                            isAuthLoading -> "CONECTANDO..."
                            isRegisterMode -> "REGISTRARME Y EMPEZAR"
                            else -> "INICIAR SESIÓN Y EMPEZAR"
                        }
                        else -> "CONTINUAR"
                    },
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
            }

            if (stepIndex == 5 && !isAlreadyAuthenticated) {
                TextButton(
                    onClick = {
                        localValidationError = null
                        onClearAuthError()
                        ttsManager.stop()
                        onComplete(
                            selectedGoal.ifBlank { "Organizar tareas" },
                            selectedMinutes.toIntOrNull() ?: 15,
                            selectedCapture.ifBlank { "Mixto tranquilo" },
                            selectedSource,
                            firstTitle.takeIf { it.isNotBlank() },
                            firstType,
                            firstStart.takeIf { it.isNotBlank() },
                            firstEnd.takeIf { it.isNotBlank() }
                        )
                    },
                    enabled = !isAuthLoading,
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .padding(top = 2.dp)
                        .testTag("onboarding_continue_without_account_button")
                ) {
                    Text(
                        text = "Continuar sin cuenta",
                        color = TonnyTextSecondary,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        }
    }
}

@Composable
private fun StaggeredOptionCard(
    index: Int,
    stepKey: Int,
    option: OnboardingOption,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val alpha = remember(stepKey, index) { Animatable(0f) }
    val offsetYDp = remember(stepKey, index) { Animatable(18f) }
    val density = LocalDensity.current

    LaunchedEffect(stepKey, index) {
        delay(index * 55L)
        launch {
            alpha.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 250, easing = FastOutSlowInEasing)
            )
        }
        launch {
            offsetYDp.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = 250, easing = FastOutSlowInEasing)
            )
        }
    }

    Surface(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                this.alpha = alpha.value
                this.translationY = with(density) { offsetYDp.value.dp.toPx() }
            }
            .testTag("onboarding_option_${option.id}"),
        shape = RoundedCornerShape(16.dp),
        color = if (isSelected) Color(0xDB11354F) else Color(0xCC10222E),
        border = BorderStroke(
            width = if (isSelected) 1.5.dp else 1.dp,
            color = if (isSelected) TonnyCyan else TonnyBorder.copy(alpha = 0.85f)
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(TonnySurfaceElevated.copy(alpha = 0.9f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = option.icon,
                    contentDescription = null,
                    tint = if (isSelected) TonnyCyanBright else option.iconTint,
                    modifier = Modifier.size(19.dp)
                )
            }

            Text(
                text = option.label,
                style = MaterialTheme.typography.titleSmall,
                color = if (isSelected) TonnyCyanBright else TonnyTextPrimary,
                modifier = Modifier.weight(1f)
            )

            if (option.tag != null) {
                Text(
                    text = option.tag,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (isSelected) TonnyCyanBright else TonnyTextMuted
                )
            }
        }
    }
}
