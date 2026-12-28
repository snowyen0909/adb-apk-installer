package io.github.snowyen0909.adbinstaller

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** 檢查各種狀態的畫面，並把截圖輸出到 app/build/screens。 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w390dp-h780dp-xhdpi")
class InstallerScreenTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private val samples = listOf(
        Item(1, "地圖筆記", "com.example.mapnotes", "2.4.0", "2.3.1", size = 48_200_000, splitCount = 4),
        Item(2, "離線字典", "org.example.dictionary", "1.8", "2.0", isDowngrade = true, size = 12_400_000),
        Item(3, "隨身錄音機", "com.example.recorder", "5.1.2", size = 8_900_000),
    )

    private fun show(name: String, dark: Boolean = false, content: @Composable () -> Unit) {
        rule.setContent { AppTheme(dark) { Surface { content() } } }
        rule.waitForIdle()
        val view = rule.activity.window.decorView
        val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        rule.runOnUiThread { view.draw(Canvas(bitmap)) }
        val file = File("build/screens/$name.png").apply { parentFile?.mkdirs() }
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun setup() {
        var clicks = 0
        show("1-setup") { InstallerScreen(UiState(Connection.NotRunning), object : Actions { override fun connect() { clicks++ } }) }
        rule.onNodeWithText("開啟 Shizuku").performClick()
        assertEquals(1, clicks)
    }

    @Test fun empty() {
        show("2-empty") { InstallerScreen(UiState(Connection.Ready), object : Actions {}) }
        rule.onNodeWithText("選擇安裝檔").assertExists()
    }

    @Test fun ready() {
        var clicks = 0
        show("3-ready") { InstallerScreen(UiState(Connection.Ready, items = samples), object : Actions { override fun install() { clicks++ } }) }
        rule.onNodeWithText("安裝 3 個 App").performClick()
        assertEquals(1, clicks)
    }

    @Test fun installingDark() = show("4-installing-dark", dark = true) { InstallerScreen(UiState(Connection.Ready, installing = true, items = listOf(
        samples[0].copy(status = Status.Done), samples[2].copy(status = Status.Installing(.62f)), samples[1].copy(isDowngrade = false))), object : Actions {}) }

    @Test fun failed() {
        show("5-failed") { InstallerScreen(UiState(Connection.Ready, items = listOf(
            samples[0].copy(status = Status.Done),
            samples[2].copy(status = Status.Failed(Installer.explain("INSTALL_FAILED_UPDATE_INCOMPATIBLE")!!, "Failure [INSTALL_FAILED_UPDATE_INCOMPATIBLE]")))), object : Actions {}) }
        rule.onNodeWithText("沒有等待安裝的檔案").assertIsNotEnabled()
    }

    @Test fun cannotInstallBeforeConnecting() {
        show("6-waiting-connection") { InstallerScreen(UiState(Connection.NeedsPermission, items = samples.take(1)), object : Actions {}) }
        rule.onNodeWithText("先完成上方的連線步驟").assertIsNotEnabled()
    }

    @Test fun options() = show("7-options") { OptionsContent(UiState(allowTest = true), object : Actions {}) }

    @Test fun launcherIcon() {
        val icon = rule.activity.getDrawable(R.mipmap.ic_launcher)!!
        val bitmap = Bitmap.createBitmap(432, 432, Bitmap.Config.ARGB_8888)
        icon.setBounds(0, 0, 432, 432)
        icon.draw(Canvas(bitmap))
        val file = File("build/screens/8-icon.png").apply { parentFile?.mkdirs() }
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
