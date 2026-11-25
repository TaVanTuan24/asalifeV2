package io.github.tavantuan24.asalife.live2d

import android.graphics.Bitmap
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.unit.dp
import io.github.tavantuan24.asalife.MainActivity
import io.github.tavantuan24.asalife.fixtures.RenderHostApplication
import io.github.tavantuan24.asalife.platform.Live2DModelInfo
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], application = RenderHostApplication::class, qualifiers = "w411dp-h891dp-xxhdpi")
class Live2DStillTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    private val model = Live2DModelInfo("asa", "Asa", "live2d/still-test/Asa.model3.json")

    @Test
    fun coldStage_showsTheSavedFrameUntilItsFirstGlFrame() {
        val activity = composeRule.activity
        // 100 x 200 dp at xxhdpi, the stage size below.
        val saved = Live2DStill.file(activity, model.modelJsonAssetPath)
        saved.outputStream().use { Bitmap.createBitmap(300, 600, Bitmap.Config.ARGB_8888).compress(Bitmap.CompressFormat.PNG, 100, it) }
        var stage: Live2DTextureView? = null
        try {
            activity.setContent {
                Box(Modifier.size(100.dp, 200.dp)) {
                    Live2DStageHost(
                        model = model,
                        motionAllowed = false,
                        onTap = {},
                        onFailed = {},
                        stageFactory = { context -> Live2DTextureView(context).also { stage = it } },
                    )
                }
            }
            composeRule.waitUntil(5_000) { composeRule.onAllNodesWithTag("live2d_still").fetchSemanticsNodes().size == 1 }
            composeRule.runOnIdle { requireNotNull(stage).onFrameShown!!.invoke() }
            composeRule.waitForIdle()
            composeRule.onAllNodesWithTag("live2d_still").assertCountEquals(0)
        } finally {
            composeRule.runOnIdle { activity.setContent {} }
            stage?.shutdownAndWait()
            saved.delete()
        }
    }

    @Test
    fun withoutASavedFrame_theStageShowsNothingExtra() {
        val activity = composeRule.activity
        Live2DStill.file(activity, model.modelJsonAssetPath).delete()
        var stage: Live2DTextureView? = null
        try {
            activity.setContent {
                Box(Modifier.size(100.dp, 200.dp)) {
                    Live2DStageHost(
                        model = model,
                        motionAllowed = false,
                        onTap = {},
                        onFailed = {},
                        stageFactory = { context -> Live2DTextureView(context).also { stage = it } },
                    )
                }
            }
            composeRule.waitForIdle()
            composeRule.onAllNodesWithTag("live2d_still").assertCountEquals(0)
        } finally {
            composeRule.runOnIdle { activity.setContent {} }
            stage?.shutdownAndWait()
        }
    }
}
