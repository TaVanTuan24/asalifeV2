package io.github.tavantuan24.asalife.data.remote

import io.github.tavantuan24.asalife.domain.schedule.formatMinute
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import io.github.tavantuan24.asalife.domain.schedule.InterpretOutcome

class ScheduleDraftDecodeTest {
    private val interpreter = HttpScheduleInterpreter({ error("unused") }, "http://127.0.0.1", { "install-0001" })

    @Test
    fun spanningWork_isSplitBeforePreview_andBadJsonIsNotADraft() {
        val body = """
            {"events":[
              {"title":"Công việc","category":"WORK","weekdays":["MONDAY","TUESDAY","WEDNESDAY","THURSDAY","FRIDAY"],"start":"08:30","end":"18:00"},
              {"title":"Ăn trưa","category":"MEAL","weekdays":["MONDAY","TUESDAY","WEDNESDAY","THURSDAY","FRIDAY"],"start":"12:45","end":"14:00"}
            ]}
        """.trimIndent()
        val draft = assertIs<InterpretOutcome.Draft>(interpreter.decodeDraft(body))
        assertEquals(listOf("08:30", "12:45", "14:00"), draft.events.map { formatMinute(it.startMinute) })
        assertEquals(listOf("12:45", "14:00", "18:00"), draft.events.map { formatMinute(it.endMinute) })
        assertEquals("json", assertIs<InterpretOutcome.Failed>(interpreter.decodeDraft("{nope")).reason)
        assertEquals("size", assertIs<InterpretOutcome.Failed>(interpreter.decodeDraft("x".repeat(20_000))).reason)
        val ambiguous = """
            {"events":[{"title":"Họp","category":"MEETING","weekdays":["MONDAY"],"start":"18:00","end":"19:00","ambiguous":true}],"note":"Giờ đề xuất"}
        """.trimIndent()
        val asked = assertIs<InterpretOutcome.Draft>(interpreter.decodeDraft(ambiguous))
        assertEquals(true, asked.events.single().ambiguous)
        assertEquals("Giờ đề xuất", asked.note)
    }
}
