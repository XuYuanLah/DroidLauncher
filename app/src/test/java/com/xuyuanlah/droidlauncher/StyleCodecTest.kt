package com.xuyuanlah.droidlauncher

import com.xuyuanlah.droidlauncher.data.Align
import com.xuyuanlah.droidlauncher.data.HomeElement
import com.xuyuanlah.droidlauncher.data.ORDERABLE_ELEMENTS
import com.xuyuanlah.droidlauncher.data.Style
import com.xuyuanlah.droidlauncher.data.StyleCodec
import com.xuyuanlah.droidlauncher.data.TextSpec
import com.xuyuanlah.droidlauncher.data.ThemeMode
import com.xuyuanlah.droidlauncher.data.moveElement
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class StyleCodecTest {

    @Test
    fun roundTrip_keepsEveryField() {
        val style = Style(
            clockText = TextSpec("bundled:lora", 96, 200),
            lyricsText = TextSpec("file:handwriting.ttf", 20, 500),
            themeMode = ThemeMode.Light,
            textColor = 0xFF112233,
            accentColor = null,
            align = Align.Center,
            order = listOf(HomeElement.NextEvent, HomeElement.Widgets, HomeElement.Clock, HomeElement.Music, HomeElement.Notification, HomeElement.Date),
            iconPack = "org.example.pack",
            favoriteSlots = 5,
            glossyDim = false,
        )
        assertEquals(style, StyleCodec.decode(StyleCodec.encode(style)))
        assertEquals(Style(), StyleCodec.decode(StyleCodec.encode(Style())))
    }

    @Test
    fun decode_fallsBackOnBadValues() {
        val style = StyleCodec.decode("clock.size=abc\nalign=Diagonal\nspacing=999\nunknown=1\ntextColor=#12")
        assertEquals(Style().clockText.size, style.clockText.size)
        assertEquals(Align.Start, style.align)
        assertEquals(32, style.spacing)
        assertNull(style.textColor)
        assertEquals(Style(), StyleCodec.decode(null))
    }

    @Test
    fun decodeOrder_appendsMissing() {
        assertEquals(
            listOf(HomeElement.Notification, HomeElement.Clock, HomeElement.Date, HomeElement.NextEvent, HomeElement.Music, HomeElement.Widgets),
            StyleCodec.decodeOrder("Notification,Bogus,Clock,Clock"),
        )
        assertEquals(ORDERABLE_ELEMENTS, StyleCodec.decodeOrder(""))
    }

    @Test
    fun parseHex_acceptsSixOrEightDigits() {
        assertEquals(0xFFFF8800, StyleCodec.parseHex("#FF8800"))
        assertEquals(0x80FF8800, StyleCodec.parseHex("80ff8800"))
        assertNull(StyleCodec.parseHex("#GG0000"))
        assertEquals("#FF0A0B0C", StyleCodec.hex(0xFF0A0B0C))
    }

    @Test
    fun moveElement_movesOnePlace() {
        val moved = moveElement(ORDERABLE_ELEMENTS, HomeElement.NextEvent, -1)
        assertEquals(
            listOf(HomeElement.Clock, HomeElement.NextEvent, HomeElement.Date, HomeElement.Notification, HomeElement.Music, HomeElement.Widgets),
            moved,
        )
    }

    @Test
    fun iconPackComponent_parsesAndExpands() {
        assertEquals("com.app/com.app.Main", com.xuyuanlah.droidlauncher.data.IconPackLogic.component("ComponentInfo{com.app/com.app.Main}"))
        assertEquals("com.app/com.app.Main", com.xuyuanlah.droidlauncher.data.IconPackLogic.component("ComponentInfo{com.app/.Main}"))
        assertNull(com.xuyuanlah.droidlauncher.data.IconPackLogic.component("ComponentInfo{broken}"))
        assertNull(com.xuyuanlah.droidlauncher.data.IconPackLogic.component(":CALENDAR"))
    }

    @Test
    fun gestures_roundTripAndRejectUnknown() {
        val gestures = Style.DEFAULT_GESTURES + (com.xuyuanlah.droidlauncher.data.Gesture.SwipeLeft to "app:com.a/com.a.Main#0")
        val style = Style(gestures = gestures)
        assertEquals(style, StyleCodec.decode(StyleCodec.encode(style)))
        val bad = StyleCodec.decode("gesture.DoubleTap=explode")
        assertEquals("lock", bad.gestures[com.xuyuanlah.droidlauncher.data.Gesture.DoubleTap])
    }
}
