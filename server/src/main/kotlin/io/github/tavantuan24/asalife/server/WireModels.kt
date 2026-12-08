package io.github.tavantuan24.asalife.server

import kotlinx.serialization.Serializable

@Serializable
data class HealthResponse(
    val status: String,
    val providerConfigured: Boolean,
)

@Serializable
data class ChatContextWire(
    val displayName: String = "",
    val coinBalance: Long = 0,
    val equippedAssetKey: String? = null,
    val todaySummary: String = "",
    val gender: String? = null,
    val ageYears: Int? = null,
    val occupation: String? = null,
    val workSchedule: String? = null,
    val localTimeIso: String? = null,
)

@Serializable
data class ChatRequest(
    val installId: String,
    val message: String,
    val context: ChatContextWire = ChatContextWire(),
    /** Sent only by an app that can show an action card; null keeps the plain chat. */
    val alarms: List<ChatAlarmWire>? = null,
    /** Weekly schedule blocks, same rule as [alarms]. */
    val schedule: List<ChatScheduleWire>? = null,
    val personality: String? = null,
    val personalityCustom: String? = null,
    /** What Asa remembers, kept on the phone; null for an app that cannot save memories. */
    val memory: List<ChatMemoryWire>? = null,
    /** The phone's summary of everything older than [history]. */
    val summary: String? = null,
    /** The latest turns from the phone's transcript; the server stores none. */
    val history: List<ChatTurnWire>? = null,
)

/** A remembered fact by its short ref; the id never leaves the phone. */
@Serializable
data class ChatMemoryWire(
    val ref: String,
    val kind: String,
    val text: String,
)

@Serializable
data class ChatTurnWire(
    val role: String,
    val content: String,
)

/** A memory change Asa made; the phone saves it at once and shows a note with Bỏ. */
@Serializable
data class ChatMemoryOpWire(
    val op: String,
    val ref: String? = null,
    val kind: String? = null,
    val text: String? = null,
)

/** A weekly schedule block as Asa sees it: a short ref instead of its id. */
@Serializable
data class ChatScheduleWire(
    val ref: String,
    val title: String = "",
    val category: String = "WORK",
    val days: List<String> = emptyList(),
    val start: String,
    val end: String,
)

/** An alarm as Asa sees it: a short ref instead of its id. */
@Serializable
data class ChatAlarmWire(
    val ref: String,
    val label: String = "",
    val time: String,
    val days: List<String> = emptyList(),
    val enabled: Boolean = true,
)

/** A change Asa offers; the app saves it only after the user taps Lưu. */
@Serializable
data class ChatActionWire(
    val type: String,
    val ref: String? = null,
    val time: String? = null,
    val days: List<String>? = null,
    val label: String? = null,
    val enabled: Boolean? = null,
    val title: String? = null,
    val category: String? = null,
    val start: String? = null,
    val end: String? = null,
    val date: String? = null,
)

@Serializable
data class ChatReply(
    val id: String,
    val role: String,
    val content: String,
    val createdAtEpochMillis: Long,
    val action: ChatActionWire? = null,
    val memory: List<ChatMemoryOpWire>? = null,
    /** One of [CHAT_EMOTIONS]; null when the model gave no known tag. */
    val emotion: String? = null,
)

@Serializable
data class DeleteHistoryRequest(
    val installId: String,
)

@Serializable
data class DeleteHistoryResponse(
    val deleted: Boolean,
)

@Serializable
data class ErrorResponse(
    val error: String,
    val detail: String? = null,
    val scope: String? = null,
)

internal val INSTALL_ID = Regex("^[A-Za-z0-9_-]{8,64}$")

internal fun validInstallId(value: String): Boolean = INSTALL_ID.matches(value)
