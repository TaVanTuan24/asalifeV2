package io.github.tavantuan24.asalife.data.remote

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.network.sockets.ConnectTimeoutException
import io.ktor.http.HttpStatusCode
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlinx.coroutines.test.runTest
import io.github.tavantuan24.asalife.domain.schedule.InterpretOutcome

class ScheduleHttpTest {
    @Test
    fun connectionTimeout_isNotReportedAsGenericOffline() = runTest {
        val client = HttpClient(MockEngine { throw ConnectTimeoutException("test timeout") }) {
            installChatDefaults()
        }
        try {
            val outcome = HttpScheduleInterpreter({ client }, "http://example.test", { "install-0001" })
                .interpret("làm việc thứ 2 từ 8h đến 17h")
            assertEquals("timeout", assertIs<InterpretOutcome.Failed>(outcome).reason)
        } finally { client.close() }
    }

    @Test
    fun missingRoute_retainsHttpStatus() = runTest {
        val client = HttpClient(MockEngine { respond("not found", HttpStatusCode.NotFound) }) {
            installChatDefaults()
        }
        try {
            val outcome = HttpScheduleInterpreter({ client }, "http://example.test/", { "install-0001" })
                .interpret("làm việc thứ 2 từ 8h đến 17h")
            assertEquals("http_404", assertIs<InterpretOutcome.Failed>(outcome).reason)
        } finally { client.close() }
    }
}
