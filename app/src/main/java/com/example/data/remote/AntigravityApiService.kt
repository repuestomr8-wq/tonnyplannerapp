package com.example.data.remote

import com.example.model.GamificationState
import com.example.model.ItemType
import com.example.model.OnboardingAnswers
import com.example.model.TaskOrHabit
import com.example.model.TonnyState
import com.example.model.UserProfileState
import com.example.model.VoiceParseDraftData
import com.example.model.VoiceParsePayload
import com.example.model.VoiceParseResult
import com.example.utils.DateTimeUtils
import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import kotlinx.coroutines.delay
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path

// --- Antigravity REST API DTOs ---

@JsonClass(generateAdapter = true)
data class TaskOrHabitDto(
    @Json(name = "id") val id: String,
    @Json(name = "title") val title: String,
    @Json(name = "type") val type: String,
    @Json(name = "scheduledDate") val scheduledDate: String,
    @Json(name = "startTime") val startTime: String?,
    @Json(name = "endTime") val endTime: String?,
    @Json(name = "completed") val completed: Boolean,
    @Json(name = "completedAt") val completedAt: String?,
    @Json(name = "xpAwarded") val xpAwarded: Int
)

@JsonClass(generateAdapter = true)
data class VoiceParsePayloadDto(
    @Json(name = "rawTranscript") val rawTranscript: String,
    @Json(name = "referenceDate") val referenceDate: String,
    @Json(name = "userLocalTime") val userLocalTime: String
)

@JsonClass(generateAdapter = true)
data class VoiceParseResultDto(
    @Json(name = "suggestedTitle") val suggestedTitle: String,
    @Json(name = "suggestedDate") val suggestedDate: String,
    @Json(name = "suggestedStartTime") val suggestedStartTime: String?,
    @Json(name = "suggestedEndTime") val suggestedEndTime: String?,
    @Json(name = "suggestedType") val suggestedType: String
)

@JsonClass(generateAdapter = true)
data class OnboardingAnswersDto(
    @Json(name = "mainGoal") val mainGoal: String,
    @Json(name = "dailyMinutes") val dailyMinutes: Int,
    @Json(name = "capturePreference") val capturePreference: String,
    @Json(name = "discoverySource") val discoverySource: String
)

@JsonClass(generateAdapter = true)
data class UserProfileStateDto(
    @Json(name = "isAuthenticated") val isAuthenticated: Boolean,
    @Json(name = "displayName") val displayName: String,
    @Json(name = "email") val email: String,
    @Json(name = "use24HourFormat") val use24HourFormat: Boolean,
    @Json(name = "voiceAutoListenEnabled") val voiceAutoListenEnabled: Boolean,
    @Json(name = "morningBonusTipsEnabled") val morningBonusTipsEnabled: Boolean
)

@JsonClass(generateAdapter = true)
data class GamificationStateDto(
    @Json(name = "currentLevel") val currentLevel: Int,
    @Json(name = "currentLevelXp") val currentLevelXp: Int,
    @Json(name = "nextLevelXpRequired") val nextLevelXpRequired: Int,
    @Json(name = "totalXp") val totalXp: Int,
    @Json(name = "lastMultiplierApplied") val lastMultiplierApplied: Double,
    @Json(name = "tonnyState") val tonnyState: String,
    @Json(name = "tonnyMessage") val tonnyMessage: String
)

data class AssistantReplyResult(
    val replyText: String,
    val suggestedDraft: VoiceParseDraftData? = null
)

interface AntigravityRetrofitApi {
    @GET("api/v1/items")
    suspend fun getItems(): List<TaskOrHabitDto>

    @POST("api/v1/items")
    suspend fun createItem(@Body item: TaskOrHabitDto): TaskOrHabitDto

    @PATCH("api/v1/items/{id}")
    suspend fun updateItem(@Path("id") id: String, @Body item: TaskOrHabitDto): TaskOrHabitDto

    @DELETE("api/v1/items/{id}")
    suspend fun deleteItem(@Path("id") id: String)

    @POST("api/v1/voice/parse")
    suspend fun parseVoice(@Body payload: VoiceParsePayloadDto): VoiceParseResultDto

    @GET("api/v1/gamification")
    suspend fun getGamificationState(): GamificationStateDto

    @PUT("api/v1/onboarding")
    suspend fun saveOnboarding(@Body answers: OnboardingAnswersDto): OnboardingAnswersDto

    @PUT("api/v1/profile")
    suspend fun syncUserProfile(@Body profile: UserProfileStateDto): UserProfileStateDto
}

interface AntigravityPlannerService {
    suspend fun parseVoiceTranscript(payload: VoiceParsePayload): VoiceParseResult
    suspend fun generateAssistantReply(
        userText: String,
        referenceDate: String,
        use24HourFormat: Boolean
    ): AssistantReplyResult
    suspend fun syncCreatedItem(item: TaskOrHabit): TaskOrHabit
    suspend fun syncUpdatedItem(item: TaskOrHabit): TaskOrHabit
    suspend fun syncDeletedItem(itemId: String)
    suspend fun syncOnboarding(answers: OnboardingAnswers): OnboardingAnswers
    suspend fun syncUserProfile(profile: UserProfileState): UserProfileState
}

/**
 * Local smart mock service ready to swap for Retrofit/Antigravity endpoints.
 */
class MockAntigravityPlannerService : AntigravityPlannerService {
    override suspend fun parseVoiceTranscript(payload: VoiceParsePayload): VoiceParseResult {
        delay(140)
        return VoiceScheduleParser.parse(payload)
    }

    override suspend fun generateAssistantReply(
        userText: String,
        referenceDate: String,
        use24HourFormat: Boolean
    ): AssistantReplyResult {
        delay(240)
        val trimmed = userText.trim()
        val lower = trimmed.lowercase()

        // First check if user actually intends to create/schedule a task or habit
        val parsed = VoiceScheduleParser.parseIfScheduleIntent(
            VoiceParsePayload(
                rawTranscript = trimmed,
                referenceDate = referenceDate,
                userLocalTime = DateTimeUtils.nowLocalTimeHm()
            )
        )

        if (parsed == null) {
            val chatReply = when {
                lower in listOf("hola", "buenas", "hey", "holi", "buenos dias", "buenos días", "buenas tardes", "buenas noches") ||
                    lower.startsWith("hola ") || lower.startsWith("buenos ") || lower.startsWith("buenas ") ->
                    "¡Hola! Qué gusto saludarte. Cuéntame cómo va tu día o dime qué tarea o hábito quieres agendar."
                lower.contains("como estas") || lower.contains("cómo estás") || lower.contains("qué tal") || lower.contains("que tal") ->
                    "¡Muy bien y listo para ayudarte! Estoy por aquí tranquilo en el bosque. ¿Quieres charlar un rato o planificamos un bloque?"
                lower.contains("cansad") || lower.contains("abrumad") || lower.contains("estres") || lower.contains("estrés") ->
                    "Respira hondo, sin presiones ni rachas que te agobien. Si quieres podemos elegir una sola cosa pequeña de 5 o 10 minutos para hoy."
                lower.contains("gracias") || lower.contains("genial") || lower.contains("perfecto") || lower.contains("listo") ->
                    "¡Con mucho gusto! Aquí estoy cuando necesites organizar tu día a tu ritmo."
                lower.contains("xp") || lower.contains("nivel") || lower.contains("puntos") ->
                    "Cada tarea o hábito suma +10 XP base. Si lo completas antes de las 12:00 con el bonus matutino activo ganas +15 XP (x1.5)."
                lower.contains("que tengo") || lower.contains("qué tengo") || lower.contains("pendiente") || lower.contains("mi agenda") ->
                    "Puedes ver todos tus pendientes en Bandeja o Calendario. Si quieres agregar algo nuevo, solo dime qué y a qué hora."
                lower.contains("chiste") ->
                    "¿Qué hace un capibara con gafas? ¡Organiza su día con mucha claridad! Cuando quieras agendamos algo."
                lower.contains("quien eres") || lower.contains("quién eres") || lower.contains("que puedes hacer") || lower.contains("qué puedes hacer") || lower.contains("ayuda") ->
                    "Soy Tonny, tu compañero de planificación tranquila. Podemos conversar normal, o puedes dictarme cosas como \"Meditar cada mañana a las 7\" y te preparo la tarjeta para tu calendario."
                else ->
                    "¡Te escucho! Si quieres conversar aquí estoy, y si deseas agregar algo a tu agenda dime la actividad (por ejemplo: \"Leer mañana a las 18:00\")."
            }
            return AssistantReplyResult(replyText = chatReply)
        }

        val dateLabel = DateTimeUtils.formatReadableDate(parsed.suggestedDate)
        val timeRange = DateTimeUtils.formatTimeRange(
            parsed.suggestedStartTime,
            parsed.suggestedEndTime,
            use24HourFormat
        )
        val typeWord = if (parsed.suggestedType == ItemType.HABIT) "hábito" else "tarea"

        val reply = if (timeRange != null) {
            "¡Claro! Preparé este $typeWord: \"${parsed.suggestedTitle}\" para $dateLabel ($timeRange). Revisa la tarjeta y confírmalo cuando quieras."
        } else {
            "¡Entendido! Preparé este $typeWord: \"${parsed.suggestedTitle}\" para $dateLabel. Si quieres puedes añadirle hora de inicio y fin antes de guardar."
        }

        return AssistantReplyResult(
            replyText = reply,
            suggestedDraft = VoiceParseDraftData(
                title = parsed.suggestedTitle,
                type = parsed.suggestedType,
                scheduledDate = parsed.suggestedDate,
                startTime = parsed.suggestedStartTime.orEmpty(),
                endTime = parsed.suggestedEndTime.orEmpty()
            )
        )
    }

    override suspend fun syncCreatedItem(item: TaskOrHabit): TaskOrHabit = item

    override suspend fun syncUpdatedItem(item: TaskOrHabit): TaskOrHabit = item

    override suspend fun syncDeletedItem(itemId: String) = Unit

    override suspend fun syncOnboarding(answers: OnboardingAnswers): OnboardingAnswers = answers

    override suspend fun syncUserProfile(profile: UserProfileState): UserProfileState = profile
}

fun TaskOrHabit.toDto(): TaskOrHabitDto = TaskOrHabitDto(
    id = id,
    title = title,
    type = type.apiValue,
    scheduledDate = scheduledDate,
    startTime = startTime,
    endTime = endTime,
    completed = completed,
    completedAt = completedAt,
    xpAwarded = xpAwarded
)

fun TaskOrHabitDto.toDomain(): TaskOrHabit = TaskOrHabit(
    id = id,
    title = title,
    type = ItemType.fromApi(type),
    scheduledDate = scheduledDate,
    startTime = startTime,
    endTime = endTime,
    completed = completed,
    completedAt = completedAt,
    xpAwarded = xpAwarded
)

fun GamificationStateDto.toDomain(): GamificationState = GamificationState(
    currentLevel = currentLevel,
    currentLevelXp = currentLevelXp,
    nextLevelXpRequired = nextLevelXpRequired,
    totalXp = totalXp,
    lastMultiplierApplied = lastMultiplierApplied,
    tonnyState = TonnyState.fromApi(tonnyState),
    tonnyMessage = tonnyMessage
)
