package io.github.snowyen0909.adbinstaller

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** 真正啟動 MainActivity，確認沒有 Shizuku 時不會閃退。 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w390dp-h780dp-xhdpi")
class LaunchTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()

    @Test fun startsWithoutShizuku() {
        rule.onNodeWithText("取得 Shizuku").assertIsDisplayed()
        rule.onNodeWithContentDescription("安裝選項").performClick()
        rule.onNodeWithText("允許降版").assertIsDisplayed()
        rule.activityRule.scenario.recreate()
    }
}
