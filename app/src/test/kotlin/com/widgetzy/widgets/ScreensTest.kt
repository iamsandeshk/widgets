package com.widgetzy.widgets

import android.app.Application
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.captureRoboImage
import com.widgetzy.engine.Engine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Walks through the app and saves each screen to app/build/screens. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], application = Application::class, qualifiers = "w411dp-h891dp-xhdpi")
class ScreensTest {
    @get:Rule(order = 0)
    val fresh = Fresh()

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<MainActivity>()

    /** Previews are drawn on background threads that Compose's idle check can't see. */
    private fun settle() = repeat(15) {
        Thread.sleep(60)
        compose.waitForIdle()
    }

    private fun shot(name: String) {
        settle()
        compose.onRoot().captureRoboImage("build/screens/$name.png", RoborazziOptions())
    }

    @Test
    fun `browse, search and favourite`() {
        shot("gallery")
        compose.onNode(hasSetTextAction()).performTextInput("compass")
        shot("search")
        compose.onNodeWithContentDescription("Add Compass to favourites").performClick()
        settle()
        assertTrue("compass" in runBlocking { Engine.of(RuntimeEnvironment.getApplication()).stores.state.data.first() }.favourites)
        compose.onNodeWithText("Favourites").performClick()
        shot("favourites")
        compose.onNodeWithText("Settings").performClick()
        shot("settings")
        compose.onRoot().performTouchInput { swipeUp() }
        settle()
        compose.onNodeWithText("Licences").performClick()
        shot("licences")
    }

    @Test
    fun `set up a task list`() {
        settle()
        compose.onNode(hasSetTextAction()).performTextInput("task")
        settle()
        compose.onAllNodesWithContentDescription("Tasks, ", substring = true).onFirst().performClick()
        shot("widget")
        compose.onNodeWithContentDescription("Add a task").performScrollTo().performTextInput("Water the plants")
        compose.onNodeWithContentDescription("Add task").performClick()
        settle()
        compose.onNodeWithContentDescription("Delete Water the plants").performScrollTo()
        shot("widget-edited")
    }

    @Test
    fun `ask for access where it is needed`() {
        settle()
        compose.onNode(hasSetTextAction()).performTextInput("agenda")
        settle()
        compose.onRoot().performTouchInput { swipeUp() }
        settle()
        compose.onAllNodesWithContentDescription("Agenda, ", substring = true).onFirst().performClick()
        shot("agenda")
        compose.onNodeWithText("Allow calendar").performScrollTo()
        shot("access")
    }
}
