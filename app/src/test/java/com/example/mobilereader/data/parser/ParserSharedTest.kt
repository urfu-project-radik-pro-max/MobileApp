package com.example.mobilereader.data.parser

import com.example.mobilereader.data.model.ContentElement
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ParserSharedTest {

    @Test
    fun `unclosed br preserves rest of paragraph`() {
        val html = """
            <html><body>
                <p>First line<br>Second line</p>
            </body></html>
        """.trimIndent()
        val doc = parseChapterDocument(html.toByteArray())
        assertNotNull(doc)
        val elements = HtmlMapper(resolveImage = { null }).map(doc!!.body())
        val paragraphs = elements.filterIsInstance<ContentElement.Paragraph>()
        assertEquals(1, paragraphs.size)
        assertEquals("First line\nSecond line", paragraphs.single().text.text)
    }

    @Test
    fun `unclosed hr and img preserve subsequent chapter content`() {
        val html = """
            <html><body>
                <p>Before rule</p>
                <hr>
                <p>After rule</p>
                <img src="pic.jpg">
                <p>After image</p>
            </body></html>
        """.trimIndent()
        val doc = parseChapterDocument(html.toByteArray())
        assertNotNull(doc)
        val elements = HtmlMapper(resolveImage = { null }).map(doc!!.body())
        val texts = elements.filterIsInstance<ContentElement.Paragraph>().map { it.text.text }
        assertEquals(listOf("Before rule", "After rule", "After image"), texts)
        assertTrue(elements.any { it is ContentElement.Divider })
    }

    @Test
    fun `unclosed meta in head preserves stylesheet link and body`() {
        val html = """
            <html>
                <head>
                    <meta charset="utf-8">
                    <link rel="stylesheet" href="style.css">
                </head>
                <body><p>Body text</p></body>
            </html>
        """.trimIndent()
        val doc = parseChapterDocument(html.toByteArray())
        assertNotNull(doc)
        assertEquals("style.css", doc!!.selectFirst("link[rel=stylesheet]")?.attr("href"))
        val paragraphs = HtmlMapper(resolveImage = { null }).map(doc.body()).filterIsInstance<ContentElement.Paragraph>()
        assertEquals(listOf("Body text"), paragraphs.map { it.text.text })
    }

    @Test
    fun `valid xhtml self-closing tags still parse as xml`() {
        val xhtml = """
            <?xml version="1.0" encoding="utf-8"?>
            <html xmlns="http://www.w3.org/1999/xhtml">
                <body>
                    <p><a id="anchor1"/>Paragraph after self-closing anchor<br/>Second line</p>
                </body>
            </html>
        """.trimIndent()
        val doc = parseChapterDocument(xhtml.toByteArray())
        assertNotNull(doc)
        val mapper = HtmlMapper(resolveImage = { null })
        val elements = mapper.map(doc!!.body())
        val paragraphs = elements.filterIsInstance<ContentElement.Paragraph>()
        assertEquals(1, paragraphs.size)
        assertEquals("Paragraph after self-closing anchor\nSecond line", paragraphs.single().text.text)
        assertEquals(0, mapper.anchors["anchor1"])
    }
}
