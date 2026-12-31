package com.example

import com.example.domain.parser.PersianNumberParser
import com.example.domain.parser.PersianTextNormalizer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PersianNumberParserTest {

    @Test
    fun `mandatory example 520 hezar with persian digits`() {
        assertEquals(520_000.0, PersianNumberParser.parseSingle("۵۲۰ هزار")!!, 0.001)
    }

    @Test
    fun `mandatory example pansad o bist hezar in words`() {
        assertEquals(520_000.0, PersianNumberParser.parseSingle("پانصد و بیست هزار")!!, 0.001)
    }

    @Test
    fun `mandatory example do milyon o sisad hezar`() {
        assertEquals(2_300_000.0, PersianNumberParser.parseSingle("دو میلیون و سیصد هزار")!!, 0.001)
    }

    @Test
    fun `mandatory example sad o panjah`() {
        assertEquals(150.0, PersianNumberParser.parseSingle("صد و پنجاه")!!, 0.001)
    }

    @Test
    fun `arabic chars and zero width non joiner normalize properly`() {
        val raw = "بيست\u200Cو\u200Cپنج هزار"
        assertEquals(25_000.0, PersianNumberParser.parseSingle(raw)!!, 0.001)

        val normKeyword = PersianTextNormalizer.normalizeKeyword("جمع\u200Cكردن")
        assertEquals("جمع کردن", normKeyword)
    }

    @Test
    fun `ignores non number filler words around number phrase`() {
        val extracted = PersianNumberParser.extractNumbers("قیمت این محصول دو میلیون و سیصد هزار تومان است")
        assertEquals(listOf(2_300_000.0), extracted)
    }

    @Test
    fun `parses decimal and attached scale formats`() {
        assertEquals(520_000.0, PersianNumberParser.parseSingle("۵۲۰هزار")!!, 0.001)
        assertEquals(1_500_000.0, PersianNumberParser.parseSingle("۱.۵ میلیون")!!, 0.001)
        assertEquals(2_500_000.0, PersianNumberParser.parseSingle("دو و نیم میلیون")!!, 0.001)
        assertEquals(12.5, PersianNumberParser.parseSingle("دوازده ممیز پنج")!!, 0.001)
    }

    @Test
    fun `separates scale number followed by unconnected digit literal`() {
        val extracted = PersianNumberParser.extractNumbers("۵۲۰ هزار ۹۲۴")
        assertEquals(listOf(520_000.0, 924.0), extracted)
    }

    @Test
    fun `returns null when sentence contains no numbers`() {
        assertNull(PersianNumberParser.parseSingle("سلام حالت چطوره"))
    }
}
