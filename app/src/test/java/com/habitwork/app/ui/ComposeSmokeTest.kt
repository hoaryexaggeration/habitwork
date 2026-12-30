package com.habitwork.app.ui

import androidx.compose.material3.Text
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.habitwork.app.TestApplication
import com.habitwork.app.ui.theme.HabitWorkTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ComposeSmokeTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun composeRuleRendersText() {
        composeRule.setContent {
            HabitWorkTheme {
                Text("Compose smoke test")
            }
        }

        composeRule.onNodeWithText("Compose smoke test").assertIsDisplayed()
    }
}
