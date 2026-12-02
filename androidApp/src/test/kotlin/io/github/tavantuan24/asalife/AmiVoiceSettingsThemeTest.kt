package io.github.tavantuan24.asalife

import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import io.github.tavantuan24.asalife.feature.settings.SettingsPage
import io.github.tavantuan24.asalife.app.App
import io.github.tavantuan24.asalife.app.AppNavGraph
import io.github.tavantuan24.asalife.app.Settings
import io.github.tavantuan24.asalife.app.theme.AsaTheme
import io.github.tavantuan24.asalife.app.theme.AsaV2Theme
import io.github.tavantuan24.asalife.feature.settings.AmiDownloadPhase
import io.github.tavantuan24.asalife.feature.settings.AmiFastPackUi
import io.github.tavantuan24.asalife.feature.settings.AmiPackProblem
import io.github.tavantuan24.asalife.feature.settings.AmiVoiceChoice
import io.github.tavantuan24.asalife.feature.settings.AmiVoiceQuality
import io.github.tavantuan24.asalife.feature.settings.AmiVoiceUiState
import io.github.tavantuan24.asalife.feature.settings.AmiVoiceSettings
import io.github.tavantuan24.asalife.feature.settings.SettingsScreen
import io.github.tavantuan24.asalife.fixtures.RenderHostApplication
import io.github.tavantuan24.asalife.fixtures.presentationContainer
import androidx.navigation.compose.rememberNavController
import androidx.compose.runtime.key
import io.github.tavantuan24.asalife.domain.model.Gender
import io.github.tavantuan24.asalife.domain.model.HomeSnapshot
import io.github.tavantuan24.asalife.domain.model.UserProfile
import io.github.tavantuan24.asalife.domain.repository.ProfileRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLooper
import org.robolectric.RuntimeEnvironment
import kotlin.test.assertTrue
import org.junit.Assert.assertEquals
import java.util.concurrent.TimeUnit

/**
 * The Giọng Asa block lives in the Âm thanh group of Cài đặt. It must render in
 * every pack state, including when composed under the legacy [AsaTheme].
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], application = RenderHostApplication::class, qualifiers = "w411dp-h1400dp-xxhdpi")
class AmiVoiceSettingsThemeTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun settingsAmiSection_rendersEveryPackStateUnderTheAppTheme() {
        val cases = listOf(
            amiState(AmiDownloadPhase.IDLE) to "Tải xuống",
            amiState(AmiDownloadPhase.DOWNLOADING, bytesDone = 20_000_000L) to "Tạm dừng",
            amiState(AmiDownloadPhase.PAUSED, bytesDone = 40_000_000L) to "Tiếp tục",
            amiState(AmiDownloadPhase.VERIFYING, bytesDone = 520_663_442L) to "Đang kiểm tra gói…",
            amiState(AmiDownloadPhase.READY, ready = true) to "Đã tải và xác minh",
            amiState(AmiDownloadPhase.FAILED, problem = AmiPackProblem.HTML_INTERSTITIAL) to
                "Google Drive trả về trang xác nhận thay vì file. Hãy kiểm tra quyền chia sẻ rồi thử lại.",
            amiState(AmiDownloadPhase.FAILED, problem = AmiPackProblem.CORRUPT) to
                "Gói trên máy không đủ file. Asa dùng giọng hệ thống. Hãy xóa và tải lại.",
        )
        for (dark in listOf(false, true)) {
            for ((state, visible) in cases) {
                composeRule.activity.setContent {
                    AsaTheme(darkTheme = dark) {
                        Surface(Modifier.fillMaxSize()) {
                            SettingsScreen(
                                soundEnabled = true,
                                onSoundChange = {},
                                onBack = {},
                                startPage = SettingsPage.VOICE,
                                ami = state,
                            )
                        }
                    }
                }
                composeRule.waitForIdle()
                composeRule.onNodeWithText("Giọng Asa trên máy").performScrollTo().assertIsDisplayed()
                composeRule.onNodeWithText(visible).performScrollTo().assertIsDisplayed()
            }
        }
    }

    @Test
    fun qualityChooser_offersNaturalAndFastWithDeltaDownloadAndDelete() {
        val ready = amiState(AmiDownloadPhase.READY, ready = true)
        val delta = AmiFastPackUi(bytesTotal = 117_179_199L, approxMegabytes = 112)
        val cases = listOf(
            ready.copy(showQuality = true, fast = delta) to "Giàu cảm xúc hơn, đọc chậm hơn một chút. Dùng gói đã tải.",
            ready.copy(showQuality = true, quality = AmiVoiceQuality.FAST, fast = delta) to "Tải bản nhanh",
            ready.copy(
                showQuality = true,
                quality = AmiVoiceQuality.FAST,
                fast = delta.copy(phase = AmiDownloadPhase.DOWNLOADING, bytesDone = 30_000_000L),
            ) to "Trong lúc chưa tải xong, Asa vẫn đọc bằng bản tự nhiên.",
            ready.copy(
                showQuality = true,
                quality = AmiVoiceQuality.FAST,
                fast = delta.copy(ready = true, phase = AmiDownloadPhase.READY),
            ) to "Xóa bản nhanh",
        )
        for (dark in listOf(false, true)) {
            for ((state, visible) in cases) {
                val picked = ArrayList<AmiVoiceQuality>()
                composeRule.activity.setContent {
                    AsaTheme(darkTheme = dark) {
                        Surface(Modifier.fillMaxSize()) {
                            SettingsScreen(
                                soundEnabled = true,
                                onSoundChange = {},
                                onBack = {},
                                startPage = SettingsPage.VOICE,
                                ami = state,
                                onAmiQuality = { picked += it },
                            )
                        }
                    }
                }
                composeRule.waitForIdle()
                composeRule.onNodeWithText("Chất lượng giọng Asa").performScrollTo().assertIsDisplayed()
                if (visible.startsWith("Giàu cảm xúc")) {
                    // The quality explanation sits behind the (!) next to the heading; the bubble is a popup.
                    composeRule.onNodeWithContentDescription(visible).performScrollTo().performClick()
                    composeRule.waitForIdle()
                    composeRule.onNodeWithText(visible).assertIsDisplayed()
                } else {
                    composeRule.onNodeWithText(visible).performScrollTo().assertIsDisplayed()
                }
                composeRule.onNodeWithTag("settings_ami_quality_fast").performScrollTo().performClick()
                check(picked == listOf(AmiVoiceQuality.FAST)) { "picked=$picked" }
            }
        }
        // Without the fast manifest (or before the base pack is ready) the chooser stays hidden.
        composeRule.activity.setContent {
            AsaTheme {
                Surface(Modifier.fillMaxSize()) {
                    SettingsScreen(soundEnabled = true, onSoundChange = {}, onBack = {}, startPage = SettingsPage.VOICE, ami = amiState(AmiDownloadPhase.IDLE).copy(showQuality = true))
                }
            }
        }
        composeRule.waitForIdle()
        check(composeRule.onAllNodesWithTag("settings_ami_quality").fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun appRoot_opensDownloadedAmiSettingsWithoutCrashing() {
        val ready = "Đã tải và xác minh"
        val driveError = "Google Drive trả về trang xác nhận thay vì file. Hãy kiểm tra quyền chia sẻ rồi thử lại."
        val cases = listOf(
            amiState(AmiDownloadPhase.READY, ready = true) to ready,
            amiState(AmiDownloadPhase.FAILED, problem = AmiPackProblem.HTML_INTERSTITIAL) to driveError,
        )
        for (dark in listOf(false, true)) {
            for ((state, visible) in cases) {
                lateinit var navController: androidx.navigation.NavHostController
                composeRule.activity.setContent {
                    // A fresh key so a previous case's saved Settings back stack is not restored.
                    key(dark, state.phase, state.problem) {
                        navController = rememberNavController()
                        AsaTheme(darkTheme = dark) {
                            AppNavGraph(
                                container = presentationContainer(completeProfile(), FixedAmiVoice(state)),
                                navController = navController,
                            )
                        }
                    }
                }
                // activity.setContent posts the composition; the looper has to run before the controller exists.
                ShadowLooper.idleMainLooper()
                composeRule.waitForIdle()
                openDownloadedSettings(navController)
                awaitTag("settings_open_voice")
                composeRule.onNodeWithTag("settings_open_voice").performScrollTo().performClick()
                composeRule.onNodeWithText("Giọng Asa trên máy").performScrollTo().assertIsDisplayed()
                composeRule.onNodeWithText(visible).performScrollTo().assertIsDisplayed()
            }
        }
        composeRule.activity.setContent {
            App(container = presentationContainer(completeProfile(), FixedAmiVoice(cases.first().first)))
        }
        awaitTag("open_settings")
        // Home V2 opens Cài đặt straight from its header.
        composeRule.onNodeWithTag("open_settings").performClick()
        awaitTag("settings_open_voice")
        composeRule.onNodeWithTag("settings_open_voice").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText(ready).performScrollTo().assertIsDisplayed()
    }

    /**
     * Startup work is posted on the main looper, while [composeRule.waitForIdle]
     * only advances the compose test clock. A wall-clock poll inside a
     * LaunchedEffect keeps that clock busy and, under America/Los_Angeles,
     * burns the deadline before navigation runs.
     */
    private fun openDownloadedSettings(navController: androidx.navigation.NavHostController) {
        val deadline = System.nanoTime() + 15_000_000_000L
        var route = ""
        while (System.nanoTime() < deadline) {
            ShadowLooper.idleMainLooper(50, TimeUnit.MILLISECONDS)
            composeRule.waitForIdle()
            route = navController.currentBackStackEntry?.destination?.route.orEmpty()
            if (route.contains("Settings")) return
            if (route.contains("Home") || route.contains("Onboarding")) {
                composeRule.runOnIdle {
                    navController.navigate(Settings) { launchSingleTop = true }
                }
                return
            }
        }
        error("startup never finished, route=$route")
    }

    private fun awaitTag(tag: String) {
        val deadline = System.nanoTime() + 15_000_000_000L
        while (System.nanoTime() < deadline) {
            ShadowLooper.idleMainLooper(50, TimeUnit.MILLISECONDS)
            composeRule.waitForIdle()
            if (composeRule.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()) return
        }
        error("Missing tag $tag")
    }

    @Test
    fun storageFailure_showsRetryableExplanation() {
        val copy = "Chưa lưu được gói giọng. Kiểm tra dung lượng rồi thử lại."
        val network = "Không tải được gói giọng. Kiểm tra mạng rồi thử lại."
        val state = amiState(AmiDownloadPhase.FAILED, ready = true, problem = AmiPackProblem.STORAGE)
        for (dark in listOf(false, true)) {
            composeRule.activity.setContent {
                AsaV2Theme(darkTheme = dark) {
                    Surface(Modifier.fillMaxSize()) {
                        SettingsScreen(
                            soundEnabled = true,
                            onSoundChange = {},
                            onBack = {},
                            startPage = SettingsPage.VOICE,
                            ami = state,
                        )
                    }
                }
            }
            composeRule.waitForIdle()
            composeRule.onNodeWithText(copy).performScrollTo().assertIsDisplayed()
            composeRule.onNodeWithText("Tải xuống").performScrollTo().assertIsDisplayed()
            check(composeRule.onAllNodesWithText(network).fetchSemanticsNodes().isEmpty())
        }
    }

    @Test
    fun retainedFastRetry_showsProgressAndCancel() {
        val copy = "Chưa lưu được gói giọng. Kiểm tra dung lượng rồi thử lại."
        val retained = AmiFastPackUi(
            ready = true,
            phase = AmiDownloadPhase.FAILED,
            bytesTotal = 117_179_199L,
            approxMegabytes = 112,
            problem = AmiPackProblem.STORAGE,
        )
        val base = amiState(AmiDownloadPhase.READY, ready = true).copy(
            showQuality = true,
            quality = AmiVoiceQuality.FAST,
            fast = retained,
        )
        var downloads = 0
        var cancels = 0
        fun show(fast: AmiFastPackUi) {
            composeRule.activity.setContent {
                AsaV2Theme {
                    Surface(Modifier.fillMaxSize()) {
                        SettingsScreen(
                            soundEnabled = true,
                            onSoundChange = {},
                            onBack = {},
                            startPage = SettingsPage.VOICE,
                            ami = base.copy(fast = fast),
                            onAmiFastDownload = { downloads += 1 },
                            onAmiFastCancel = { cancels += 1 },
                        )
                    }
                }
            }
            composeRule.waitForIdle()
        }
        show(retained)
        composeRule.onNodeWithText("Đang dùng Asa nhanh").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText(copy).performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("settings_ami_fast_download").performScrollTo().performClick()
        check(downloads == 1)
        check(composeRule.onAllNodesWithTag("settings_ami_fast_cancel").fetchSemanticsNodes().isEmpty())

        show(retained.copy(phase = AmiDownloadPhase.DOWNLOADING, problem = null, bytesDone = 30_000_000L))
        composeRule.onNodeWithText("Đang dùng Asa nhanh").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("settings_ami_fast_progress").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("settings_ami_fast_progress_label").performScrollTo().assertIsDisplayed()
        check(composeRule.onAllNodesWithTag("settings_ami_fast_download").fetchSemanticsNodes().isEmpty())
        composeRule.onNodeWithTag("settings_ami_fast_cancel").performScrollTo().performClick()
        check(cancels == 1)

        show(retained.copy(phase = AmiDownloadPhase.VERIFYING, problem = null, bytesDone = 117_179_199L))
        composeRule.onNodeWithText("Đang kiểm tra gói…").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("settings_ami_fast_cancel").performScrollTo().assertIsDisplayed()
        check(composeRule.onAllNodesWithTag("settings_ami_fast_download").fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun retainedFastPause_showsResumeBeforeAndAfterWifiReturns() {
        val wifi = "Đang bật chỉ tải bằng Wi-Fi. Hãy kết nối Wi-Fi hoặc tắt tùy chọn này."
        val paused = AmiFastPackUi(
            ready = true,
            phase = AmiDownloadPhase.PAUSED,
            bytesDone = 30_000_000L,
            bytesTotal = 117_179_199L,
            approxMegabytes = 112,
            problem = AmiPackProblem.WIFI,
        )
        val base = amiState(AmiDownloadPhase.READY, ready = true).copy(
            showQuality = true,
            quality = AmiVoiceQuality.FAST,
            fast = paused,
        )
        var downloads = 0
        fun show(fast: AmiFastPackUi) {
            composeRule.activity.setContent {
                AsaV2Theme {
                    Surface(Modifier.fillMaxSize()) {
                        SettingsScreen(
                            soundEnabled = true,
                            onSoundChange = {},
                            onBack = {},
                            startPage = SettingsPage.VOICE,
                            ami = base.copy(fast = fast),
                            onAmiFastDownload = { downloads += 1 },
                        )
                    }
                }
            }
            composeRule.waitForIdle()
        }
        show(paused)
        composeRule.onNodeWithText("Đang dùng Asa nhanh").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText(wifi).performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Tiếp tục").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("settings_ami_fast_download").performScrollTo().performClick()
        check(downloads == 1)
        composeRule.onNodeWithTag("settings_ami_fast_delete").performScrollTo().assertIsDisplayed()

        show(paused.copy(problem = null))
        composeRule.onNodeWithText("Đang dùng Asa nhanh").performScrollTo().assertIsDisplayed()
        check(composeRule.onAllNodesWithText(wifi).fetchSemanticsNodes().isEmpty())
        composeRule.onNodeWithText("Tiếp tục").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("settings_ami_fast_download").performScrollTo().performClick()
        check(downloads == 2)
        check(composeRule.onAllNodesWithTag("settings_ami_fast_cancel").fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun pausedFastPack_atWidthsThemesAnd200Percent_isReachable() {
        val wifi = "Đang bật chỉ tải bằng Wi-Fi. Hãy kết nối Wi-Fi hoặc tắt tùy chọn này."
        val paused = AmiFastPackUi(
            ready = true,
            phase = AmiDownloadPhase.PAUSED,
            bytesDone = 30_000_000L,
            bytesTotal = 117_179_199L,
            approxMegabytes = 112,
            problem = AmiPackProblem.WIFI,
        )
        val base = amiState(AmiDownloadPhase.READY, ready = true).copy(
            showQuality = true,
            quality = AmiVoiceQuality.FAST,
            fast = paused,
        )
        try {
            PHONES.forEach { (width, height) ->
                listOf(false, true).forEach { dark ->
                    listOf(1f, 2f).forEach { scale ->
                        val night = if (dark) "-night" else ""
                        RuntimeEnvironment.setQualifiers("w" + width + "dp-h" + height + "dp" + night + "-xxhdpi")
                        RuntimeEnvironment.setFontScale(scale)
                        composeRule.activityRule.scenario.recreate()
                        assertEquals(scale, composeRule.activity.resources.configuration.fontScale, 0.001f)
                        var downloads = 0
                        composeRule.activity.setContent {
                            AsaV2Theme(darkTheme = dark) {
                                Surface(Modifier.fillMaxSize()) {
                                    SettingsScreen(
                                        soundEnabled = true,
                                        onSoundChange = {},
                                        onBack = {},
                                        startPage = SettingsPage.VOICE,
                                        ami = base,
                                        onAmiFastDownload = { downloads += 1 },
                                    )
                                }
                            }
                        }
                        composeRule.waitForIdle()
                        listOf("Đang dùng Asa nhanh", wifi, "Tiếp tục", "Xóa bản nhanh").forEach { label ->
                            composeRule.onNodeWithText(label).performScrollTo().assertIsDisplayed()
                            assertTextIntact(label)
                        }
                        listOf("settings_ami_fast_download", "settings_ami_fast_delete").forEach { tag ->
                            assertFullyReachable(tag)
                        }
                        composeRule.onNodeWithTag("settings_ami_fast_download").performScrollTo()
                        val resume = composeRule.onNodeWithTag("settings_ami_fast_download").getUnclippedBoundsInRoot()
                        val delete = composeRule.onNodeWithTag("settings_ami_fast_delete").getUnclippedBoundsInRoot()
                        val separated = resume.bottom <= delete.top || delete.bottom <= resume.top ||
                            resume.right <= delete.left || delete.right <= resume.left
                        assertTrue(separated, "resume overlaps delete at " + width + " " + scale)
                        composeRule.onNodeWithTag("settings_ami_fast_download").performScrollTo().performClick()
                        check(downloads == 1)
                    }
                }
            }
        } finally {
            RuntimeEnvironment.setFontScale(1f)
            RuntimeEnvironment.setQualifiers("w411dp-h1400dp-xxhdpi")
        }
    }

    @Test
    fun zeroByteNormalPause_resumeAndCancelAreReachableAtPhoneHeights() {
        val wifi = "Đang bật chỉ tải bằng Wi-Fi. Hãy kết nối Wi-Fi hoặc tắt tùy chọn này."
        val paused = amiState(AmiDownloadPhase.PAUSED, problem = AmiPackProblem.WIFI, bytesDone = 0L)
        try {
            PHONES.forEach { (width, height) ->
                listOf(false, true).forEach { dark ->
                    listOf(1f, 2f).forEach { scale ->
                        val night = if (dark) "-night" else ""
                        RuntimeEnvironment.setQualifiers("w" + width + "dp-h" + height + "dp" + night + "-xxhdpi")
                        RuntimeEnvironment.setFontScale(scale)
                        composeRule.activityRule.scenario.recreate()
                        assertEquals(scale, composeRule.activity.resources.configuration.fontScale, 0.001f)
                        var resumes = 0
                        var cancels = 0
                        var deletes = 0
                        composeRule.activity.setContent {
                            AsaV2Theme(darkTheme = dark) {
                                Surface(Modifier.fillMaxSize()) {
                                    SettingsScreen(
                                        soundEnabled = true,
                                        onSoundChange = {},
                                        onBack = {},
                                        startPage = SettingsPage.VOICE,
                                        ami = paused,
                                        onAmiResume = { resumes += 1 },
                                        onAmiCancel = { cancels += 1 },
                                        onAmiDelete = { deletes += 1 },
                                    )
                                }
                            }
                        }
                        composeRule.waitForIdle()
                        listOf("Đã tạm dừng. Bạn có thể tiếp tục.", wifi, "Tiếp tục", "Hủy", "Xóa gói").forEach { label ->
                            composeRule.onNodeWithText(label).performScrollTo().assertIsDisplayed()
                            assertTextIntact(label)
                        }
                        check(composeRule.onAllNodesWithTag("settings_ami_download").fetchSemanticsNodes().isEmpty())
                        val tags = listOf("settings_ami_resume", "settings_ami_cancel", "settings_ami_delete")
                        val rects = tags.map { tag -> assertFullyReachable(tag) }
                        for (a in rects.indices) {
                            for (b in a + 1 until rects.size) {
                                val one = rects[a]
                                val two = rects[b]
                                val apart = one.bottom <= two.top || two.bottom <= one.top ||
                                    one.right <= two.left || two.right <= one.left
                                assertTrue(apart, tags[a] + " overlaps " + tags[b] + " at " + width + "x" + height + " " + scale)
                            }
                        }
                        composeRule.onNodeWithTag("settings_ami_resume").performScrollTo().performClick()
                        composeRule.onNodeWithTag("settings_ami_cancel").performScrollTo().performClick()
                        check(resumes == 1 && cancels == 1 && deletes == 0)
                    }
                }
            }
        } finally {
            RuntimeEnvironment.setFontScale(1f)
            RuntimeEnvironment.setQualifiers("w411dp-h1400dp-xxhdpi")
        }
    }

    /** The house check (Wp4HostSupport): scrolled fully on screen, not cut by a parent, >=48dp each way. */
    private fun assertFullyReachable(tag: String): DpRect {
        composeRule.onNodeWithTag(tag).performScrollTo()
        composeRule.waitForIdle()
        composeRule.wp4Complete(tag, scroll = false)
        return composeRule.onNodeWithTag(tag).getUnclippedBoundsInRoot()
    }

    private fun completeProfile(): ProfileRepository = object : ProfileRepository {
        private val profile = UserProfile(
            id = "render",
            displayName = "Bạn",
            preferredMode = "UNSET",
            createdAt = 0L,
            gender = Gender.FEMALE,
            ageYears = 21,
            occupation = "sinh viên",
            nameProvided = true,
        )

        override suspend fun initialize(): UserProfile = profile

        override fun observeHome() = flowOf(HomeSnapshot(profile, 50L))
    }

    private fun assertTextIntact(label: String) {
        val nodes = composeRule.onAllNodesWithText(label, useUnmergedTree = true)
        val count = nodes.fetchSemanticsNodes().size
        assertTrue(count > 0, label)
        for (index in 0 until count) {
            val results = mutableListOf<TextLayoutResult>()
            nodes[index].performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(results) }
            val layout = results.single()
            assertTrue(!layout.didOverflowHeight, label)
            val limit = layout.layoutInput.constraints.maxWidth.toFloat()
            for (line in 0 until layout.lineCount) {
                assertTrue(!layout.isLineEllipsized(line), label)
                assertTrue(layout.getLineRight(line) <= limit + 1f, label)
            }
        }
    }

    private fun amiState(
        phase: AmiDownloadPhase,
        ready: Boolean = false,
        problem: AmiPackProblem? = null,
        bytesDone: Long = 0L,
    ) = AmiVoiceUiState(
        packBytes = 520_663_442L,
        approxMegabytes = 497,
        packReady = ready,
        voice = if (ready) AmiVoiceChoice.AMI else AmiVoiceChoice.SYSTEM,
        effectiveVoice = if (ready) AmiVoiceChoice.AMI else AmiVoiceChoice.SYSTEM,
        wifiOnly = true,
        phase = phase,
        bytesDone = bytesDone,
        bytesTotal = 520_663_442L,
        freeBytes = 2_000_000_000L,
        problem = problem,
        showSourceField = false,
        sourceTemplate = "",
    )
}

/** Real phone sizes the plan names: 360x640 and 411x891 dp. */
private val PHONES = listOf(360 to 640, 411 to 891)

private class FixedAmiVoice(initial: AmiVoiceUiState) : AmiVoiceSettings {
    override val state = MutableStateFlow(initial)
    override fun setWifiOnly(enabled: Boolean) = Unit
    override fun pauseDownload() = Unit
    override fun resumeDownload() = Unit
    override fun startDownload() = Unit
    override fun cancelDownload() = Unit
    override fun deletePack() = Unit
    override fun selectVoice(choice: AmiVoiceChoice) = Unit
    override fun setSourceTemplate(template: String) = Unit
}
