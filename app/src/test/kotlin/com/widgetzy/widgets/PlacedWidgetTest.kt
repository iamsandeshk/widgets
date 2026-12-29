package com.widgetzy.widgets

import android.app.Application
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import com.widgetzy.catalog.Reading
import com.widgetzy.catalog.Task
import com.widgetzy.catalog.WidgetConfig
import com.widgetzy.data.Action
import com.widgetzy.data.Action.Kind
import com.widgetzy.data.PendingPin
import com.widgetzy.engine.ActionReceiver
import com.widgetzy.engine.Engine
import com.widgetzy.engine.LargeWidget
import com.widgetzy.engine.LaunchActivity
import com.widgetzy.engine.R
import com.widgetzy.engine.SmallWidget
import com.widgetzy.engine.WidgetUpdater
import com.widgetzy.widgets.setup.SetupActivity
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Follows widgets from being placed, through taps, to what the launcher then shows. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], application = Application::class, qualifiers = "w411dp-h891dp-xhdpi")
class PlacedWidgetTest {
    @get:Rule
    val fresh = Fresh()

    private val context: Application = RuntimeEnvironment.getApplication()
    private val engine by lazy { Engine.of(context) }
    private val launcher = shadowOf(AppWidgetManager.getInstance(context))

    @Before
    fun workManager() {
        if (!androidx.work.WorkManager.isInitialized()) androidx.work.WorkManager.initialize(context, androidx.work.Configuration.Builder().build())
    }

    private fun place(size: Class<out com.widgetzy.engine.WidgetProvider>) = launcher.createWidget(size, R.layout.widget_loading)

    /** Everything a screen reader would say for the widget. */
    private fun spoken(id: Int): List<String> {
        fun all(view: View): List<View> = listOf(view) + if (view is ViewGroup) (0 until view.childCount).flatMap { all(view.getChildAt(it)) } else emptyList()
        return all(launcher.getViewFor(id)).mapNotNull { it.contentDescription?.toString() }
    }

    private fun tap(id: Int, kind: Kind, arg: String = "") = runBlocking { ActionReceiver().perform(context, engine, id, Action(kind, arg)) }

    @Test
    fun `an unconfigured widget asks to be set up`() = runBlocking {
        val id = place(SmallWidget::class.java)
        engine.updater.update(id)
        assertTrue(spoken(id).toString(), spoken(id).any { "Tap to choose a widget" in it })
    }

    @Test
    fun `a widget without access or a place never shows made-up data`() = runBlocking {
        val expected = mapOf(
            "weather-now" to "Choose a place", "music-ring" to "Allow access", "photo-frame" to "Choose photos",
            "countdown-days" to "Choose a date", "note" to "Write your note", "calendar-agenda" to "Allow calendar access", "task-list" to "Add your first task",
        )
        for ((widget, message) in expected) {
            val id = place(if (widget == "calendar-agenda" || widget == "task-list") LargeWidget::class.java else SmallWidget::class.java)
            engine.stores.setWidget(id, WidgetConfig(widget))
            engine.updater.update(id)
            assertTrue("$widget says ${spoken(id)}", spoken(id).any { message in it })
        }
    }

    @Test
    fun `taps change the widget`() = runBlocking {
        val id = place(SmallWidget::class.java)
        engine.stores.setWidget(id, WidgetConfig("counter"))
        repeat(3) { tap(id, Kind.COUNT, "1") }
        tap(id, Kind.COUNT, "-1")
        assertEquals(2, engine.stores.widget(id)?.count)
        assertNotNull(launcher.getViewFor(id).findViewById<ImageView>(R.id.art).drawable)

        engine.stores.setWidget(id, WidgetConfig("task-list", tasks = listOf(Task(1, "A"), Task(2, "B"))))
        tap(id, Kind.TASK, "2")
        assertEquals(listOf(false, true), engine.stores.widget(id)?.tasks?.map { it.done })

        engine.stores.setWidget(id, WidgetConfig("calculator"))
        "12×3=".forEach { tap(id, Kind.CALC, "$it") }
        assertEquals("36", engine.stores.widget(id)?.calc?.input)

        engine.stores.setWidget(id, WidgetConfig("stopwatch"))
        tap(id, Kind.STOPWATCH)
        assertNotNull(engine.stores.widget(id)?.startedAt)
        tap(id, Kind.STOPWATCH)
        assertNull(engine.stores.widget(id)?.startedAt)
    }

    @Test
    fun `a tap plays, saves the result and ends on it`() = runBlocking {
        val id = place(SmallWidget::class.java)
        engine.stores.setWidget(id, WidgetConfig("coin-toss"))
        engine.updater.update(id)
        assertTrue(spoken(id).any { "Toss the coin" in it })
        tap(id, Kind.PLAY)
        val side = engine.stores.widget(id)?.game?.values?.single()
        assertTrue(spoken(id).toString(), spoken(id).any { (if (side == 0) "Heads" else "Tails") in it })

        engine.stores.setWidget(id, WidgetConfig("eight-ball"))
        tap(id, Kind.PLAY)
        assertEquals(1, engine.stores.widget(id)?.game?.values?.size)
    }

    @Test
    fun `a widget added from the app gets the settings chosen there`() = runBlocking {
        val chosen = WidgetConfig("counter", title = "Pages")
        engine.stores.state.updateData { it.copy(pending = PendingPin(chosen, System.currentTimeMillis())) }
        val large = place(LargeWidget::class.java)
        engine.updater.update(large)
        assertNull("a widget of another size must not take it", engine.stores.widget(large))
        val id = place(SmallWidget::class.java)
        engine.updater.update(id)
        assertEquals(chosen, engine.stores.widget(id))
        assertNull(engine.stores.widget(place(SmallWidget::class.java).also { engine.updater.update(it) }))
    }

    @Test
    fun `a widget keeps its settings after a sensor reading`() = runBlocking {
        val id = place(SmallWidget::class.java)
        engine.stores.setWidget(id, WidgetConfig("compass", reading = Reading(System.currentTimeMillis(), 90f, null, null)))
        engine.updater.update(id)
        assertTrue(spoken(id).any { "compass" in it.lowercase() })
    }

    @Test
    fun `each opening tap leads somewhere that exists on Android`() {
        val opens = mapOf(
            Kind.ALARMS to "android.intent.action.SHOW_ALARMS", Kind.TIMER to "android.intent.action.SET_TIMER",
            Kind.CAMERA to "android.media.action.STILL_IMAGE_CAMERA", Kind.NEW_EVENT to "android.intent.action.INSERT",
        )
        for ((kind, action) in opens) {
            val intent = Intent(context, LaunchActivity::class.java).putExtra(WidgetUpdater.EXTRA_KIND, kind.name).putExtra(WidgetUpdater.EXTRA_ARG, "5")
            val activity = Robolectric.buildActivity(LaunchActivity::class.java, intent).create().get()
            assertEquals(action, shadowOf(activity).nextStartedActivity.action)
            assertTrue(activity.isFinishing)
        }
        val setup = Intent(context, LaunchActivity::class.java).putExtra(WidgetUpdater.EXTRA_KIND, Kind.CONFIGURE.name).putExtra(WidgetUpdater.EXTRA_ID, 7)
        val opened = shadowOf(Robolectric.buildActivity(LaunchActivity::class.java, setup).create().get()).nextStartedActivity
        assertEquals(SetupActivity::class.java.name, opened.component?.className)
        assertEquals(7, opened.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, 0))
    }
}
