package com.widgetzy.widgets

import android.app.Application
import android.appwidget.AppWidgetManager
import android.content.Intent
import com.widgetzy.catalog.Focus
import com.widgetzy.catalog.Games
import com.widgetzy.catalog.WidgetConfig
import com.widgetzy.catalog.WidgetDef
import com.widgetzy.data.Action
import com.widgetzy.data.Action.Kind
import com.widgetzy.engine.ActionReceiver
import com.widgetzy.engine.Assets
import com.widgetzy.engine.Engine
import com.widgetzy.engine.LaunchActivity
import com.widgetzy.engine.Part
import com.widgetzy.engine.R
import com.widgetzy.engine.SmallWidget
import com.widgetzy.engine.WidgetRenderer
import com.widgetzy.engine.WidgetUpdater
import com.widgetzy.widgets.gallery.Samples
import com.widgetzy.widgets.gallery.preview
import java.time.LocalDate
import java.time.ZonedDateTime
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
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

/** Presses every tap area of every widget, so that none of them is only a picture of a button. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], application = Application::class, qualifiers = "w411dp-h891dp-xhdpi")
class ActionsTest {
    @get:Rule
    val fresh = Fresh()

    private val context: Application = RuntimeEnvironment.getApplication()
    private val engine by lazy { Engine.of(context) }
    private val renderer by lazy { WidgetRenderer(context) }
    private val now = ZonedDateTime.now()

    @Before
    fun workManager() {
        if (!androidx.work.WorkManager.isInitialized()) androidx.work.WorkManager.initialize(context, androidx.work.Configuration.Builder().build())
    }

    private fun taps(def: WidgetDef, config: WidgetConfig = WidgetConfig(def.id)): List<Part.Tap> =
        renderer.render(def, config, Samples.data(context, def, config, now, true), def.size.preview).parts.filterIsInstance<Part.Tap>()

    private val pressed by lazy { Assets.of(context).catalog.widgets.associateWith { def -> taps(def) } }

    @Test
    fun `every widget does something when tapped and says what`() {
        for ((def, taps) in pressed) {
            assertTrue("${def.id} has no tap area", taps.isNotEmpty())
            for (tap in taps) {
                assertTrue("${def.id}: a tap area without a name", tap.label.isNotBlank())
                assertTrue("${def.id}: ${tap.label} is empty", tap.box.width() > 0 && tap.box.height() > 0)
            }
        }
    }

    @Test
    fun `every opening tap opens something`() {
        val actions = pressed.values.flatten().map { it.action }.filter { !it.kind.inBackground && it.kind != Kind.TORCH }.distinct()
        assertTrue(actions.size > 60)
        for (action in actions) {
            val intent = Intent(context, LaunchActivity::class.java).putExtra(WidgetUpdater.EXTRA_KIND, action.kind.name).putExtra(WidgetUpdater.EXTRA_ARG, action.arg)
            val activity = Robolectric.buildActivity(LaunchActivity::class.java, intent).create().get()
            assertNotNull("$action opens nothing", shadowOf(activity).nextStartedActivity)
        }
    }

    @Test
    fun `every background tap changes its widget`() = runBlocking {
        val outside = setOf(Kind.MUSIC, Kind.SEEK, Kind.VOLUME, Kind.RINGER, Kind.REFRESH)
        val id = shadowOf(AppWidgetManager.getInstance(context)).createWidget(SmallWidget::class.java, R.layout.widget_loading)
        for ((def, taps) in pressed) {
            val filled = Samples.fill(def, WidgetConfig(def.id), now)
            for ((kind, group) in taps.map { it.action }.filter { it.kind.inBackground }.distinct().groupBy { it.kind }) {
                if (kind == Kind.MUSIC || kind == Kind.SEEK) continue
                val changed = group.count { action ->
                    if (kind == Kind.PLAY) {
                        // The rules alone; the animation has its own test.
                        Games.press(def.id, filled.game, action.arg, filled.names.size) != filled.game
                    } else {
                        engine.stores.setWidget(id, filled)
                        ActionReceiver().perform(context, engine, id, action)
                        engine.stores.widget(id) != filled
                    }
                }
                if (kind !in outside) assertTrue("${def.id}: no $kind tap changes anything", changed > 0)
            }
        }
    }

    @Test
    fun `the focus timer runs, rings through the clock app and stops`() = runBlocking {
        val id = shadowOf(AppWidgetManager.getInstance(context)).createWidget(SmallWidget::class.java, R.layout.widget_loading)
        engine.stores.setWidget(id, WidgetConfig("focus"))
        suspend fun press(arg: String, reached: (Map<String, Long>) -> Boolean): Intent? {
            val intent = Intent(context, LaunchActivity::class.java).putExtra(WidgetUpdater.EXTRA_KIND, Kind.FOCUS.name)
                .putExtra(WidgetUpdater.EXTRA_ARG, arg).putExtra(WidgetUpdater.EXTRA_ID, id)
            val started = shadowOf(Robolectric.buildActivity(LaunchActivity::class.java, intent).create().get()).nextStartedActivity
            repeat(100) { if (!reached(engine.stores.widget(id)!!.numbers)) delay(20) }
            return started
        }

        val timer = press("25") { (it["until"] ?: 0) > 0 }
        assertEquals("android.intent.action.SET_TIMER", timer?.action)
        assertEquals(Focus.Phase.WORK, Focus.phase(engine.stores.widget(id)!!.numbers, System.currentTimeMillis()))
        press("stop") { it["until"] == 0L }
        assertEquals(Focus.Phase.READY, Focus.phase(engine.stores.widget(id)!!.numbers, System.currentTimeMillis()))
    }

    @Test
    fun `a daily goal starts again the next day`() = runBlocking {
        val id = shadowOf(AppWidgetManager.getInstance(context)).createWidget(SmallWidget::class.java, R.layout.widget_loading)
        engine.stores.setWidget(id, WidgetConfig("goal-ring", count = 7, counted = LocalDate.now().toEpochDay() - 1, goal = 8))
        ActionReceiver().perform(context, engine, id, Action(Kind.COUNT, "1"))
        assertEquals(1, engine.stores.widget(id)?.count)
        assertNotEquals(0L, engine.stores.widget(id)?.counted)
    }
}
