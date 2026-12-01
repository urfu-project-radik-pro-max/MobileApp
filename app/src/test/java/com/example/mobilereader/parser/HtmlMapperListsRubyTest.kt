package com.example.mobilereader.parser

import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.TextUnitType
import com.example.mobilereader.data.model.ContentElement
import com.example.mobilereader.data.model.INLINE_IMAGE_TAG
import com.example.mobilereader.data.parser.CssResolver
import com.example.mobilereader.data.parser.HtmlMapper
import org.jsoup.Jsoup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HtmlMapperListsRubyTest {

    private fun mapped(html: String, css: String? = null): List<ContentElement> {
        val mapper = HtmlMapper(
            resolveImage = { null },
            css = css?.let { CssResolver(listOf(CssResolver.Sheet(it))) },
        )
        return mapper.map(Jsoup.parse(html).body())
    }

    private fun paragraphTexts(elements: List<ContentElement>): List<String> =
        elements.filterIsInstance<ContentElement.Paragraph>().map { it.text.text }

    @Test
    fun `ordered list honors type and start attributes`() {
        val texts = paragraphTexts(
            mapped("<ol type='i' start='3'><li>alpha</li><li>beta</li></ol>"),
        )
        assertEquals(listOf("iii. alpha", "iv. beta"), texts)
    }

    @Test
    fun `li value attribute resets the counter`() {
        val texts = paragraphTexts(
            mapped("<ol><li>one</li><li value='10'>ten</li><li>eleven</li></ol>"),
        )
        assertEquals(listOf("1. one", "10. ten", "11. eleven"), texts)
    }

    @Test
    fun `css list-style-type drives markers`() {
        val texts = paragraphTexts(
            mapped(
                "<ol class='roman'><li>uno</li></ol><ul class='naked'><li>plain</li></ul>",
                css = "ol.roman { list-style-type: upper-roman; } ul.naked { list-style-type: none; }",
            ),
        )
        assertEquals(listOf("I. uno", "plain"), texts)
    }

    @Test
    fun `nested lists cycle bullets by depth`() {
        val elements = mapped(
            "<ul><li>outer</li><li>x<ul><li>inner</li></ul></li></ul>",
        )
        val paragraphs = elements.filterIsInstance<ContentElement.Paragraph>()
        assertEquals("• outer", paragraphs[0].text.text)
        assertTrue(paragraphs.any { it.text.text == "◦ inner" })
    }

    @Test
    fun `nested ordered lists restart numbering`() {
        val texts = paragraphTexts(
            mapped("<ol><li>a</li><li>b<ol><li>b1</li><li>b2</li></ol></li><li>c</li></ol>"),
        )
        assertEquals(listOf("1. a", "2. b", "1. b1", "2. b2", "3. c"), texts)
    }

    @Test
    fun `styled image remains inline with its paragraph`() {
        val mapper = HtmlMapper(
            resolveImage = { src -> "/resolved/$src" },
            css = CssResolver(
                listOf(CssResolver.Sheet("img.small { float: left; width: 30%; }")),
            ),
        )
        val elements = mapper.map(
            Jsoup.parse(
                "<p><img class='small' src='pic.png' alt='Small portrait'/>" +
                    "Текст, который обтекает картинку слева.</p>" +
                    "<p><img src='big.png'/>Обычная картинка.</p>",
            ).body(),
        )

        val paragraphs = elements.filterIsInstance<ContentElement.Paragraph>()
        assertEquals(2, paragraphs.size)
        assertEquals("Текст, который обтекает картинку слева.",
            paragraphs[0].text.text.replace("\uFFFC", ""))
        val imagePaths = paragraphs.flatMap { paragraph ->
            paragraph.text.getStringAnnotations(
                INLINE_IMAGE_TAG, 0, paragraph.text.length,
            ).map { it.item }
        }
        assertEquals(listOf("/resolved/pic.png", "/resolved/big.png"), imagePaths)
        assertTrue(elements.none { it is ContentElement.Image })

    }

    @Test
    fun `ruby reading becomes a small superscript and rp is dropped`() {
        val elements = mapped(
            "<p><ruby>漢字<rp>(</rp><rt>かんじ</rt><rp>)</rp></ruby> дальше.</p>",
        )
        val paragraph = elements.filterIsInstance<ContentElement.Paragraph>().single()
        assertEquals("漢字かんじ дальше.", paragraph.text.text)
        assertTrue("no ( ) fallback", !paragraph.text.text.contains("("))

        val small = paragraph.text.spanStyles.single {
            it.item.fontSize == TextUnit(0.6f, TextUnitType.Em)
        }
        assertEquals("かんじ", paragraph.text.text.substring(small.start, small.end))
    }

    @Test
    fun `block elements inside li and dd preserve paragraphs tables and quotes`() {
        val elements = mapped(
            """
            <ol>
                <li><p>First para.</p><p>Second para.</p></li>
                <li><blockquote><p>Quoted item.</p></blockquote></li>
                <li><table><tr><th>A</th><th>B</th></tr><tr><td>1</td><td>2</td></tr></table></li>
            </ol>
            <dl>
                <dt>Term</dt>
                <dd><p>Def one.</p><p>Def two.</p></dd>
            </dl>
            """.trimIndent(),
        )
        val texts = paragraphTexts(elements)
        assertEquals(
            listOf("1. First para.", "Second para.", "2. Quoted item.", "3.", "Term", "Def one.", "Def two."),
            texts,
        )
        assertTrue(elements.any { it is ContentElement.Table })
    }

    @Test
    fun `hidden and nested list media plus loose svg links and table block images and styled links`() {
        val css = CssResolver(
            listOf(
                CssResolver.Sheet(
                    ".hide { display: none; } " +
                        "img.blk { display: block; } " +
                        "a.note-link { vertical-align: super; font-weight: bold; } " +
                        "a.note-link::before { content: \"[\"; } " +
                        "a.note-link::after { content: \"]\"; }",
                ),
            ),
        )
        val mapper = HtmlMapper(
            resolveImage = { src -> "/resolved/$src" },
            resolveLink = { href -> if (href == "#n1") "ch.xhtml#n1" else null },
            resolveInlineSvg = { markup -> "/resolved/svg-${markup.length}.svg" },
            css = css,
        )
        val elements = mapper.map(
            Jsoup.parse(
                """
                <p>Text <span class="hide"><img src="secret.png"/></span> here.</p>
                <ul><li>Outer<img src="outer.png"/><ul><li><img src="inner.png"/></li></ul></li></ul>
                <div><a href="#n1"><svg viewBox="0 0 10 10"><rect width="10" height="10"/></svg></a></div>
                <table><tr><th>H1</th><th>H2</th></tr><tr><td><img class="blk" src="cell.png"/></td><td>ok</td></tr></table>
                <p>See <a class="note-link" href="#n1">1</a>.</p>
                """.trimIndent(),
            ).body(),
        )

        val blockImages = elements.filterIsInstance<ContentElement.Image>()
        assertTrue(blockImages.none { it.path == "/resolved/secret.png" })
        assertEquals(0, blockImages.count { it.path == "/resolved/inner.png" })
        val inlineParagraphImages = elements.filterIsInstance<ContentElement.Paragraph>()
            .flatMap { paragraph ->
                paragraph.text.getStringAnnotations(
                    INLINE_IMAGE_TAG,
                    0,
                    paragraph.text.length,
                ).map { it.item }
            }
        assertEquals(1, inlineParagraphImages.count { it == "/resolved/inner.png" })
        assertTrue(blockImages.any { it.path.startsWith("/resolved/svg-") })

        val table = elements.filterIsInstance<ContentElement.Table>().single()
        val cellAnnotations = table.rows[1].cells[0].text.getStringAnnotations(
            INLINE_IMAGE_TAG,
            0,
            table.rows[1].cells[0].text.length,
        )
        assertEquals(listOf("/resolved/cell.png"), cellAnnotations.map { it.item })

        val styledPara = elements.filterIsInstance<ContentElement.Paragraph>()
            .first { it.text.text.startsWith("See ") }
        assertEquals("See [1].", styledPara.text.text)
        assertTrue(styledPara.text.spanStyles.any { it.item.fontWeight == FontWeight.Bold })
    }
}
