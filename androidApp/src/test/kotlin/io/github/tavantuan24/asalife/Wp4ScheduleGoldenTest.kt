package io.github.tavantuan24.asalife

import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import io.github.tavantuan24.asalife.feature.schedule.ScheduleScreen
import io.github.tavantuan24.asalife.feature.schedule.ScheduleUiState
import io.github.tavantuan24.asalife.fixtures.RenderHostApplication
import io.github.tavantuan24.asalife.fixtures.Wp3Compact
import io.github.tavantuan24.asalife.fixtures.Wp3Viewport
import io.github.tavantuan24.asalife.fixtures.Wp3Wide
import io.github.tavantuan24.asalife.fixtures.captureWp4
import io.github.tavantuan24.asalife.fixtures.wp4AddUnavailable
import io.github.tavantuan24.asalife.fixtures.wp4EditorError
import io.github.tavantuan24.asalife.fixtures.wp4EmptySchedule
import io.github.tavantuan24.asalife.fixtures.wp4LegacySchedule
import io.github.tavantuan24.asalife.fixtures.wp4Phrase
import io.github.tavantuan24.asalife.fixtures.wp4PhraseConsent
import io.github.tavantuan24.asalife.fixtures.wp4PopulatedSchedule
import io.github.tavantuan24.asalife.fixtures.wp4PreviewAmbiguous
import io.github.tavantuan24.asalife.fixtures.wp4PreviewConflict
import io.github.tavantuan24.asalife.fixtures.wp4ReplaceConfirm
import io.github.tavantuan24.asalife.fixtures.wp4WeekSchedule
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], application = RenderHostApplication::class, qualifiers = "w360dp-h640dp-mdpi")
class Wp4ScheduleGoldenTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun dayEmptyAndPopulated_360And411_lightDark_100And200() {
        matrix(full = true) { viewport, dark, scale ->
            shot(viewport, dark, scale, "day_empty", "top", wp4EmptySchedule(), if (scale >= 2f) "schedule_add" else null)
            shot(viewport, dark, scale, "day_populated", "top", wp4PopulatedSchedule(), if (scale >= 2f) "schedule_add" else null)
        }
    }

    @Test
    fun weekAndLegacy_360And411_lightDark_100And200() {
        matrix(full = true) { viewport, dark, scale ->
            shot(viewport, dark, scale, "week", "top", wp4WeekSchedule(), if (scale >= 2f) "schedule_day_SUNDAY" else null)
        }
        matrix(full = false, font200 = true) { viewport, dark, scale ->
            shot(viewport, dark, scale, "legacy", "top", wp4LegacySchedule(), "schedule_legacy_dated")
        }
    }

    @Test
    fun manualEditorAndErrors_360And411_lightDark_100And200() {
        matrix(full = true) { viewport, dark, scale ->
            shot(viewport, dark, scale, "schedule_editor", "top", wp4EditorError().copy(editor = wp4EditorError().editor?.copy(error = null)), "schedule_save")
        }
        matrix(full = false, font200 = true) { viewport, dark, scale ->
            shot(viewport, dark, scale, "schedule_time_error", "top", wp4EditorError(), "schedule_editor_error")
        }
        listOf(Wp3Compact to false, Wp3Wide to true).forEach { (viewport, dark) ->
            shot(viewport, dark, 2f, "schedule_save_error", "top", wp4EditorError().copy(editor = wp4EditorError().editor?.copy(error = "save_failed")), "schedule_editor_error")
        }
    }

    @Test
    fun phraseUnavailableConsentPreviewAndConflict_360And411_200() {
        matrix(full = false, font200 = true) { viewport, dark, scale ->
            shot(viewport, dark, scale, "add_unavailable", "top", wp4AddUnavailable(), "schedule_manual")
            shot(viewport, dark, scale, "phrase_consent", "top", wp4PhraseConsent(), "schedule_phrase_allow")
        }
        listOf(Wp3Compact to false, Wp3Wide to true).forEach { (viewport, dark) ->
            shot(viewport, dark, 2f, "phrase", "top", wp4Phrase(), "schedule_interpret")
            shot(viewport, dark, 2f, "preview_ambiguous", "top", wp4PreviewAmbiguous(), "schedule_ambiguity_0")
            shot(viewport, dark, 2f, "preview_conflict", "top", wp4PreviewConflict(), "schedule_replace_review")
            shot(viewport, dark, 2f, "replace_confirm", "top", wp4ReplaceConfirm(), "schedule_replace_confirm")
            shot(viewport, dark, 2f, "phrase_ime", "top", wp4Phrase(), "schedule_ai_cancel", ime = true)
        }
    }

    private fun shot(
        viewport: Wp3Viewport,
        dark: Boolean,
        scale: Float,
        specimen: String,
        anchor: String,
        state: ScheduleUiState,
        scrollTo: String?,
        ime: Boolean = false,
    ) {
        composeRule.captureWp4(viewport, dark, scale, specimen, anchor, scrollTo, ime = ime) {
            ScheduleScreen(
                state = state,
                onBack = {},
                onBeginAdd = { _, _, _ -> },
                onBeginEdit = {},
                onEdit = {},
                onDismissEditor = {},
                onSaveEditor = {},
                onDelete = {},
                onOpenAi = {},
                onCloseAi = {},
                onPhrase = {},
                onInterpret = {},
                onEditPreview = { _, _ -> },
                onCancelPreview = {},
                onConfirmPreview = {},
                modifier = Modifier.fillMaxSize(),
            )
        }
    }

    private fun matrix(full: Boolean, font200: Boolean = false, block: (Wp3Viewport, Boolean, Float) -> Unit) {
        val scales = when {
            full -> listOf(1f, 2f)
            font200 -> listOf(2f)
            else -> listOf(1f)
        }
        listOf(Wp3Compact, Wp3Wide).forEach { viewport ->
            listOf(false, true).forEach { dark ->
                scales.forEach { scale -> block(viewport, dark, scale) }
            }
        }
    }
}
