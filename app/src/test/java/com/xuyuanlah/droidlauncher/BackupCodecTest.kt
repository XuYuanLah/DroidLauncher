package com.xuyuanlah.droidlauncher

import com.xuyuanlah.droidlauncher.data.BackupCodec
import com.xuyuanlah.droidlauncher.data.BackupCodec.Entry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BackupCodecTest {

    @Test
    fun roundTrip_keepsMultiLineValues() {
        val entries = listOf(
            Entry('s', "favorites", "a/b#0\nc/d#0"),
            Entry('s', "style", "clock.size=72\ntheme=Dark\\path"),
            Entry('b', "use_24_hour", "true"),
            Entry('d', "weather_city_lat", "1.35"),
        )
        val decoded = BackupCodec.decode(BackupCodec.encode(entries))
        assertEquals(entries.sortedBy { it.key }, decoded)
    }

    @Test
    fun decode_rejectsOtherFilesAndBadLines() {
        assertNull(BackupCodec.decode("hello"))
        val text = BackupCodec.HEADER + "\nb:flag=maybe\nx:key=1\ni:count=3\nnot a line"
        assertEquals(listOf(Entry('i', "count", "3")), BackupCodec.decode(text))
    }
}
