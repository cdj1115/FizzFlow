package com.fizzflow.music

import com.fizzflow.music.model.LrcParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LrcParserTest {

    @Test
    fun parsesStandardAndMultiTimestampLrc() {
        val raw = """
            [ti:早高峰的微光]
            [ar:微泡声场]
            [offset:500]
            [00:01.00][00:10.50]副歌重复句
            [00:05.25]第二行歌词
        """.trimIndent()

        val lines = LrcParser.parse(raw)
        assertEquals(3, lines.size)
        assertEquals(1_500L, lines[0].timeMs)
        assertEquals("副歌重复句", lines[0].text)
        assertEquals(5_750L, lines[1].timeMs)
        assertEquals("第二行歌词", lines[1].text)
        assertEquals(11_000L, lines[2].timeMs)
        assertEquals("副歌重复句", lines[2].text)
        assertTrue(lines.all { it.isTimed })
    }

    @Test
    fun findsActiveIndexAccurately() {
        val lines = LrcParser.parse(
            """
            [00:02.00]第一句
            [00:06.00]第二句
            [00:12.00]第三句
            """.trimIndent()
        )
        assertEquals(-1, LrcParser.findActiveIndex(lines, 500L))
        assertEquals(0, LrcParser.findActiveIndex(lines, 2_100L))
        assertEquals(1, LrcParser.findActiveIndex(lines, 9_500L))
        assertEquals(2, LrcParser.findActiveIndex(lines, 15_000L))
    }

    @Test
    fun fallsBackGracefullyForPlainTextLyrics() {
        val lines = LrcParser.parse("纯文本第一行\n纯文本第二行")
        assertEquals(2, lines.size)
        assertFalse(lines.first().isTimed)
        assertEquals(-1, LrcParser.findActiveIndex(lines, 3_000L))
    }
}
