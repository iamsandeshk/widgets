package com.widgetzy.widgets

import com.widgetzy.engine.Engine
import org.junit.rules.ExternalResource

/** Each test runs as a newly installed app, so what the last one kept in memory has to go. */
class Fresh : ExternalResource() {
    override fun before() {
        Engine::class.java.getDeclaredField("instance").apply { isAccessible = true }.set(null, null)
    }
}
