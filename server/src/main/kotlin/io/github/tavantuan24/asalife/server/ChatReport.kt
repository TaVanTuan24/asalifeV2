package io.github.tavantuan24.asalife.server

import kotlinx.serialization.Serializable

/** A user flags one of Asa's replies (Google Play AI-generated content policy). */
@Serializable
data class ReportRequest(
    val installId: String,
    val content: String,
    val reason: String? = null,
)

@Serializable
data class ReportResponse(val reported: Boolean)

sealed interface ReportOutcome {
    data object Saved : ReportOutcome

    data class Rejected(val status: Int, val error: ErrorResponse) : ReportOutcome
}

internal const val REPORT_CONTENT_MAX = 8_000
internal const val REPORT_REASON_MAX = 200

class ReportHandler(
    private val database: ChatDatabase,
    private val limiter: RateLimiter,
    private val clock: () -> Long = { System.currentTimeMillis() },
) {
    fun report(request: ReportRequest?, ip: String): ReportOutcome {
        val parsed = request ?: return bad("body")
        if (!validInstallId(parsed.installId)) return bad("installId")
        val content = parsed.content.replace("\u0000", "").trim().take(REPORT_CONTENT_MAX)
        if (content.isEmpty()) return bad("content")
        when (val decision = limiter.acquire(parsed.installId, ip)) {
            is RateDecision.Blocked -> return ReportOutcome.Rejected(429, ErrorResponse(error = "rate_limited", scope = decision.scope))
            RateDecision.Allowed -> Unit
        }
        val reason = parsed.reason?.replace("\u0000", "")?.trim()?.take(REPORT_REASON_MAX)?.ifEmpty { null }
        database.insertReport(parsed.installId, content, reason, clock())
        return ReportOutcome.Saved
    }

    private fun bad(detail: String) = ReportOutcome.Rejected(400, ErrorResponse(error = "invalid_request", detail = detail))
}
