package com.widgetzy.engine.layouts

import com.widgetzy.catalog.Contact
import com.widgetzy.data.Action
import com.widgetzy.data.Action.Kind
import com.widgetzy.engine.Align
import com.widgetzy.engine.Frame
import kotlin.math.min

private val Contact.initials: String
    get() = name.split(' ').filter { it.isNotBlank() }.let { parts -> (parts.take(1) + parts.drop(1).takeLast(1)).joinToString("") { it.take(1).uppercase() } }

private fun Frame.face(contact: Contact, x: Float, y: Float, radius: Float, strong: Boolean) {
    dot(x, y, radius, if (strong) look.accent else look.panel)
    middle(contact.initials, x, y, radius * 0.8f, if (strong) look.onAccent else look.text)
}

private fun host(address: String) = android.net.Uri.parse(address).host.orEmpty().removePrefix("www.")

private class Setting(val icon: String, val page: String, val label: String)

private val SETTINGS = listOf(
    Setting("wifi", "wifi", "Wi-Fi"), Setting("bluetooth", "bluetooth", "Bluetooth"), Setting("signal", "mobile", "Mobile"), Setting("plane", "airplane", "Airplane"),
    Setting("map-pin", "location", "Location"), Setting("sun-medium", "display", "Display"), Setting("volume-2", "sound", "Sound"), Setting("battery", "battery", "Battery"),
    Setting("hard-drive", "storage", "Storage"), Setting("layout-grid", "apps", "Apps"), Setting("cast", "cast", "Cast"), Setting("settings", "", "All"),
)

internal val MORE_TOOLS: Map<String, Layout> = mapOf(
    "app-single" to { data ->
        val entry = data.apps.first()
        box(18f, 14f, w - 36, h - 28, look.panel, 34f)
        app(entry, cx, cy - 11, 78f, false)
        text(entry.label, cx, h - 27, 15f, align = Align.CENTER, max = w - 50)
        tapAll(Action(Kind.APP, entry.packageName), "Open ${entry.label}")
    },
    "app-quad" to { data ->
        val apps = data.apps.take(4)
        apps.forEachIndexed { i, entry -> app(entry, w * (0.27f + 0.46f * (i % 2)), h * (0.27f + 0.46f * (i / 2)), 56f, false) }
        for (i in apps.size until 4) {
            val x = w * (0.27f + 0.46f * (i % 2))
            val y = h * (0.27f + 0.46f * (i / 2))
            circle(x, y, 26f, look.track, 2f)
            icon("plus", x, y, 22f, look.muted)
            tap(x - 30, y - 30, 60f, 60f, Action(Kind.CONFIGURE), "Add an app")
        }
    },
    "app-grid" to { data ->
        val apps = data.apps.take(12)
        apps.forEachIndexed { i, entry -> app(entry, 14 + (w - 28) / 4 * (i % 4 + 0.5f), 44f + i / 4 * (h - 20) / 3, 52f, true) }
    },
    "app-folder" to { data ->
        val apps = data.apps.take(9)
        // The first app is large and the rest sit beside it, like an open folder.
        val left = h - 8
        app(apps.first(), h / 2 - 2, cy - 9, 88f, false)
        text(apps.first().label, h / 2 - 2, h - 15, 14f, align = Align.CENTER, max = h - 30)
        box(left, 12f, w - left - 12, h - 24, look.panel, 24f)
        val step = (w - left - 24) / 4
        apps.drop(1).forEachIndexed { i, entry -> app(entry, left + 6 + step * (i % 4 + 0.5f), h * (if (apps.size > 5) 0.31f + 0.38f * (i / 4) else 0.5f), min(36f, step - 4), false) }
    },
    "contact-one" to { data ->
        val contact = data.config.contacts.first()
        face(contact, cx, 57f, 38f, true)
        text(contact.name, cx, h - 44, fit(contact.name, w - 24, 17f, 600).coerceAtLeast(13f), align = Align.CENTER, max = w - 20)
        icon("phone", cx - 24, h - 21, 18f, look.muted)
        text("Call", cx - 9, h - 16, 15f, look.muted)
        tapAll(Action(Kind.DIAL, contact.number), "Call ${contact.name}")
    },
    "contact-row" to { data ->
        val contacts = data.config.contacts.take(4)
        val step = w / contacts.size
        contacts.forEachIndexed { i, contact ->
            val x = step * (i + 0.5f)
            face(contact, x, 28f, 20f, i == 0)
            text(contact.name.substringBefore(' '), x, h - 9, 12f, look.muted, align = Align.CENTER, max = step - 8)
            tap(step * i, 0f, step, h, Action(Kind.DIAL, contact.number), "Call ${contact.name}")
        }
    },
    "contact-card" to { data ->
        val contact = data.config.contacts.first()
        face(contact, 52f, 50f, 34f, true)
        text(contact.name, 100f, 48f, fit(contact.name, w - 116, 25f).coerceAtLeast(17f), weight = 700, max = w - 114)
        text(contact.number, 100f, 70f, 15f, look.muted, 500, max = w - 114)
        val width = (w - 30) / 2
        listOf(Triple("phone", Kind.DIAL, "Call"), Triple("message-circle", Kind.MESSAGE, "Message")).forEachIndexed { i, (icon, kind, label) ->
            val x = 12 + i * (width + 6)
            box(x, h - 60, width, 48f, if (i == 0) look.accent else look.panel, 24f)
            val color = if (i == 0) look.onAccent else look.text
            val start = x + width / 2 - (26 + width(label, 17f, 700)) / 2
            icon(icon, start + 9, h - 36, 20f, color)
            middle(label, start + 27, h - 36, 17f, color, align = Align.LEFT)
            tap(x - 3, h - 66, width + 6, 66f, Action(kind, contact.number), "$label ${contact.name}")
        }
    },
    "bookmarks" to { data ->
        val links = data.config.links.take(6)
        val columns = if (links.size <= 2) 1 else 2
        val rows = (links.size + columns - 1) / columns
        val width = (w - 18) / columns
        val height = (h - 18) / rows
        links.forEachIndexed { i, link ->
            val x = 9 + width * (i % columns)
            val y = 9 + height * (i / columns)
            box(x + 3, y + 3, width - 6, height - 6, look.panel, 16f)
            val r = min(15f, height * 0.3f)
            dot(x + 15 + r, y + height / 2, r, look.accent)
            middle(link.title.take(1).uppercase(), x + 15 + r, y + height / 2, r * 1.1f, look.onAccent)
            val left = x + 24 + r * 2
            val room = x + width - left - 10
            if (height > 52) {
                text(link.title, left, y + height / 2 - 1, 15f, max = room)
                text(host(link.target), left, y + height / 2 + 15, 12f, look.muted, 500, max = room)
            } else {
                middle(link.title, left, y + height / 2, 15f, look.text, 600, Align.LEFT, room)
            }
            tap(x, y, width, height, Action(Kind.URL, link.target), "Open ${link.title}")
        }
    },
    "bookmark-strip" to { data ->
        val link = data.config.links.first()
        // A ribbon marker hanging from the top edge.
        path(look.accent) {
            moveTo(18f, 0f)
            lineTo(50f, 0f)
            lineTo(50f, 50f)
            lineTo(34f, 39f)
            lineTo(18f, 50f)
            close()
        }
        text(link.title, 66f, cy, 20f, max = w - 124)
        text(host(link.target), 66f, cy + 19, 14f, look.muted, 500, max = w - 124)
        icon("arrow-right", w - 32, cy, 24f, look.muted, stroke = 2.4f)
        tapAll(Action(Kind.URL, link.target), "Open ${link.title}")
    },
    "route-one" to { data ->
        val place = data.config.links.first()
        // A road running up the card to the pin.
        outline(look.track, 13f) {
            moveTo(20f, h + 8)
            cubicTo(28f, h * 0.62f, w * 0.92f, h * 0.78f, w - 42, 50f)
        }
        outline(look.muted, 2f) {
            moveTo(20f, h + 8)
            cubicTo(28f, h * 0.62f, w * 0.92f, h * 0.78f, w - 42, 50f)
        }
        dot(w - 42, 38f, 23f, look.accent)
        icon("navigation", w - 43, 39f, 23f, look.onAccent, true)
        text("Go to", 14f, 32f, 15f, look.muted)
        wrap(place.title, 14f, 56f, w - 82, 21f, 2, weight = 700)
        tapAll(Action(Kind.ROUTE, place.target), "Directions to ${place.title}")
    },
    "route-list" to { data ->
        val places = data.config.links.take(3)
        val row = (h - 20) / places.size
        for (i in 0 until places.size - 1) stroke(35f, 10 + row * (i + 0.5f), 35f, 10 + row * (i + 1.5f), look.track, 3f)
        places.forEachIndexed { i, place ->
            val y = 10 + row * (i + 0.5f)
            dot(35f, y, 11f, look.accent)
            dot(35f, y, 4.5f, look.onAccent)
            text(place.title, 60f, y - 1, 18f, max = w - 124)
            text(place.target, 60f, y + 17, 13f, look.muted, 500, max = w - 124)
            icon("navigation", w - 32, y, 21f, look.text, true)
            tap(0f, 10 + row * i, w, row, Action(Kind.ROUTE, place.target), "Directions to ${place.title}")
        }
    },
    "nearby" to {
        val items = listOf(
            Triple("coffee", "coffee", "Coffee"), Triple("utensils", "restaurants", "Food"), Triple("fuel", "fuel station", "Fuel"),
            Triple("square-parking", "parking", "Parking"), Triple("banknote", "cash machine", "Cash"), Triple("pill", "pharmacy", "Pharmacy"),
        )
        // Around a pin in the middle.
        val step = (w - 20) / 3
        items.forEachIndexed { i, (icon, query, label) ->
            val x = 10 + step * (i % 3 + 0.5f)
            val y = 14 + (h - 20) / 2 * (i / 3)
            box(x - step / 2 + 3, y - 4, step - 6, (h - 26) / 2 - 3, if (i == 0) look.accent else look.panel, 20f)
            val color = if (i == 0) look.onAccent else look.text
            icon(icon, x, y + 20, 24f, color)
            text(label, x, y + 50, 13f, color, align = Align.CENTER)
            tap(x - step / 2, y - 6, step, (h - 20) / 2, Action(Kind.NEARBY, query), "$label nearby")
        }
    },
    "settings-board" to {
        val step = (w - 20) / 4
        val row = (h - 20) / 3
        SETTINGS.forEachIndexed { i, item ->
            val x = 10 + step * (i % 4 + 0.5f)
            val y = 10 + row * (i / 4 + 0.5f)
            dot(x, y - 10, 27f, look.panel)
            icon(item.icon, x, y - 10, 25f, look.accent)
            text(item.label, x, y + 35, 13f, look.muted, align = Align.CENTER, max = step - 4)
            tap(x - step / 2, y - row / 2, step, row, Action(Kind.SETTINGS, item.page), "${item.label} settings")
        }
    },
    "email-strip" to {
        // An envelope as wide as its flap.
        outline(look.accent, 4f) {
            addRoundRect(20f, 18f, 82f, h - 18, 7f, 7f, android.graphics.Path.Direction.CW)
            moveTo(22f, 22f)
            lineTo(51f, 42f)
            lineTo(80f, 22f)
        }
        middle("New email", 98f, cy, 20f, align = Align.LEFT)
        button(w - 38, cy, 21f, "plus", Action(Kind.EMAIL), "Write an email", look.accent, look.onAccent)
        tapAll(Action(Kind.EMAIL), "Write an email")
    },
    "selfie" to {
        // A phone seen from the front, with its camera lit.
        boxOutline(cx - 36, 14f, 72f, h - 48, look.text, 15f, 4.5f)
        dot(cx, 27f, 5f, look.accent)
        dot(cx, 58f, 14f, look.accent)
        path(look.accent) { addArc(cx - 25, 78f, cx + 25, 128f, 180f, 180f) }
        text("Selfie", cx, h - 11, 16f, align = Align.CENTER)
        tapAll(Action(Kind.SELFIE), "Take a selfie")
    },
    "assistant" to {
        // Four bars of different height, like a voice.
        listOf(34f, 62f, 46f, 24f).forEachIndexed { i, height -> stroke(cx - 39 + i * 26, cy - 14 - height / 2, cx - 39 + i * 26, cy - 14 + height / 2, if (i == 1) look.accent else look.text, 15f) }
        text("Ask", cx, h - 21, 21f, weight = 700, align = Align.CENTER)
        tapAll(Action(Kind.ASSIST), "Talk to your assistant")
    },
    "youtube-strip" to {
        val items = listOf(
            Triple("search", "https://www.youtube.com/results", "Search"), Triple("play-square", "https://www.youtube.com/feed/subscriptions", "Following"),
            Triple("clock", "https://www.youtube.com/playlist?list=WL", "Later"),
        )
        box(10f, 13f, 72f, h - 26, look.accent, 15f)
        icon("play", 47f, cy, 25f, look.onAccent, true)
        tap(0f, 0f, 88f, h, Action(Kind.APP, "com.google.android.youtube"), "Open YouTube")
        val step = (w - 94) / 3
        items.forEachIndexed { i, (icon, url, label) ->
            val x = 90 + step * (i + 0.5f)
            icon(icon, x, cy - 9, 23f)
            text(label, x, h - 14, 12f, look.muted, align = Align.CENTER)
            tap(x - step / 2, 0f, step, h, Action(Kind.URL, url), "YouTube, $label")
        }
    },
    "web-ask" to {
        text("Look it up", M, 36f, 22f, weight = 700)
        box(12f, 52f, w - 24, 44f, look.panel, 22f)
        icon("search", 36f, 74f, 20f, look.accent, stroke = 2.4f)
        middle("Search the web", 56f, 74f, 16f, look.muted, 500, Align.LEFT)
        tap(0f, 0f, w, 102f, Action(Kind.SEARCH), "Search the web")
        val sites = listOf(Triple("Wikipedia", "https://www.wikipedia.org", "book-open"), Triple("Images", "https://www.google.com/imghp", "image"), Triple("News", "https://news.google.com", "newspaper"))
        val step = (w - 18) / 3
        sites.forEachIndexed { i, (name, url, icon) ->
            val x = 9 + step * i
            box(x + 3, h - 48, step - 6, 36f, look.track, 18f)
            val start = x + step / 2 - (20 + width(name, 13f)) / 2
            icon(icon, start + 7, h - 30, 15f, look.accent)
            middle(name, start + 20, h - 30, 13f, look.text, 600, Align.LEFT)
            tap(x, h - 54, step, 54f, Action(Kind.URL, url), "Open $name")
        }
    },
)
