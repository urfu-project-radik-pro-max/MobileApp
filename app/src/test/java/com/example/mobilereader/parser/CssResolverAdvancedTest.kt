package com.example.mobilereader.parser

import com.example.mobilereader.data.parser.CssResolver
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test


class CssResolverAdvancedTest {

    private fun resolver(css: String) = CssResolver(listOf(CssResolver.Sheet(css)))

    private fun doc(html: String): Document = Jsoup.parse(html)


    @Test
    fun `rule after @charset is not swallowed`() {
        val r = resolver("""@charset "utf-8"; p { font-weight: bold; }""")
        val d = doc("<p id='x'>a</p>")
        assertEquals(true, r.computed(d.selectFirst("#x")!!).bold)
    }

    @Test
    fun `rule after @import and @namespace is not swallowed`() {
        val r = resolver(
            """
            @import url("other.css");
            @namespace epub "http://www.idpf.org/2007/ops";
            h1 { text-align: center; }
            p { font-style: italic; }
            """.trimIndent(),
        )
        val d = doc("<h1 id='h'>t</h1><p id='p'>a</p>")
        assertEquals("center", r.computed(d.selectFirst("#h")!!).textAlign)
        assertEquals(true, r.computed(d.selectFirst("#p")!!).italic)
    }


    @Test
    fun `var substitutes custom properties with inheritance`() {
        val r = resolver(
            """
            body { --accent-size: 2em; }
            p { font-size: var(--accent-size); }
            """.trimIndent(),
        )
        val d = doc("<body><p id='x'>a</p></body>")
        assertEquals(2f, r.computed(d.selectFirst("#x")!!).fontSizeEm, 0.001f)
    }

    @Test
    fun `var fallback is used when the property is missing`() {
        val r = resolver("p { font-size: var(--missing, 1.5em); }")
        val d = doc("<p id='x'>a</p>")
        assertEquals(1.5f, r.computed(d.selectFirst("#x")!!).fontSizeEm, 0.001f)
    }

    @Test
    fun `unresolvable var drops only that declaration`() {
        val r = resolver("p { font-size: var(--nope); font-weight: bold; }")
        val d = doc("<p id='x'>a</p>")
        val computed = r.computed(d.selectFirst("#x")!!)
        assertEquals(1f, computed.fontSizeEm, 0.001f)
        assertEquals(true, computed.bold)
    }

    @Test
    fun `chained vars resolve and cycles stop`() {
        val r = resolver(
            """
            body { --a: var(--b); --b: 2em; --x: var(--y); --y: var(--x); }
            p { font-size: var(--a); }
            em { font-size: var(--x, 3em); }
            """.trimIndent(),
        )
        val d = doc("<body><p id='p'>a<em id='e'>b</em></p></body>")
        assertEquals(2f, r.computed(d.selectFirst("#p")!!).fontSizeEm, 0.001f)


        assertEquals(2f, r.computed(d.selectFirst("#e")!!).fontSizeEm, 0.001f)
    }

    @Test
    fun `child custom property shadows the parent`() {
        val r = resolver(
            """
            body { --size: 2em; }
            div { --size: 3em; }
            p { font-size: var(--size); }
            """.trimIndent(),
        )
        val d = doc("<body><p id='outer'>a</p><div><p id='inner'>b</p></div></body>")
        assertEquals(2f, r.computed(d.selectFirst("#outer")!!).fontSizeEm, 0.001f)
        assertEquals(3f, r.computed(d.selectFirst("#inner")!!).fontSizeEm, 0.001f)
    }


    @Test
    fun `min max clamp evaluate`() {
        val r = resolver(
            """
            p { font-size: min(2em, 150%) }
            h1 { font-size: max(1em, 8px) }
            blockquote { text-indent: clamp(1em, 5em, 2em) }
            """.trimIndent(),
        )
        val d = doc("<h1 id='h'>t</h1><p id='p'>a</p><blockquote id='b'><p>q</p></blockquote>")
        assertEquals(1.5f, r.computed(d.selectFirst("#p")!!).fontSizeEm, 0.001f)


        assertEquals(1f, r.computed(d.selectFirst("#h")!!).fontSizeEm, 0.001f)
    }

    @Test
    fun `all heading UA sizes are distinct and author size overrides them`() {
        val r = resolver(
            """
            body { font-size: 125%; }
            h4 { font-size: 1em; }
            h5 { font-size: 16px; }
            """.trimIndent(),
        )
        val d = doc(
            "<body><h1 id='h1'>1</h1><h2 id='h2'>2</h2><h3 id='h3'>3</h3>" +
                "<h4 id='h4'>4</h4><h5 id='h5'>5</h5><h6 id='h6'>6</h6></body>",
        )

        assertEquals(1.25f * 1.50f, r.computed(d.selectFirst("#h1")!!).fontSizeEm, 0.001f)
        assertEquals(1.25f * 1.32f, r.computed(d.selectFirst("#h2")!!).fontSizeEm, 0.001f)
        assertEquals(1.25f * 1.18f, r.computed(d.selectFirst("#h3")!!).fontSizeEm, 0.001f)

        assertEquals(1.25f, r.computed(d.selectFirst("#h4")!!).fontSizeEm, 0.001f)

        assertEquals(1f, r.computed(d.selectFirst("#h5")!!).fontSizeEm, 0.001f)
        assertEquals(1.25f, r.computed(d.selectFirst("#h6")!!).fontSizeEm, 0.001f)
    }

    @Test
    fun `unitless line height inherits as a multiplier of each child font size`() {
        val r = resolver(
            """
            #parent { font-size: 20px; line-height: 1.5; }
            #child { font-size: 2em; }
            #grandchild { font-size: 50%; }
            #math { font-size: 2em; line-height: min(1.2, 1.5); }
            #math-child { font-size: 50%; }
            """.trimIndent(),
        )
        val d = doc(
            "<div id='parent'><p id='child'><span id='grandchild'>text</span></p></div>" +
                "<div id='math'><span id='math-child'>math</span></div>",
        )

        val parent = r.computed(d.selectFirst("#parent")!!)
        val child = r.computed(d.selectFirst("#child")!!)
        val grandchild = r.computed(d.selectFirst("#grandchild")!!)
        assertEquals(1.25f, parent.fontSizeEm, 0.001f)
        assertEquals(2.5f, child.fontSizeEm, 0.001f)
        assertEquals(1.25f, grandchild.fontSizeEm, 0.001f)
        assertEquals(1.5f, parent.lineHeightMult!!, 0.001f)
        assertEquals(1.5f, child.lineHeightMult!!, 0.001f)
        assertEquals(1.5f, grandchild.lineHeightMult!!, 0.001f)
        assertEquals(1.2f, r.computed(d.selectFirst("#math")!!).lineHeightMult!!, 0.001f)
        assertEquals(1.2f, r.computed(d.selectFirst("#math-child")!!).lineHeightMult!!, 0.001f)
    }

    @Test
    fun `percentage em and absolute line heights inherit as computed lengths`() {
        val r = resolver(
            """
            #percent { font-size: 2em; line-height: 150%; }
            #percent-child { font-size: 50%; }
            #em { font-size: 1.5em; line-height: 2em; }
            #em-child { font-size: 2em; }
            #px { font-size: 2em; line-height: 24px; }
            #px-child { font-size: 50%; }
            """.trimIndent(),
        )
        val d = doc(
            """
            <div id='percent'><span id='percent-child'>p</span></div>
            <div id='em'><span id='em-child'>e</span></div>
            <div id='px'><span id='px-child'>x</span></div>
            """.trimIndent(),
        )


        assertEquals(1.5f, r.computed(d.selectFirst("#percent")!!).lineHeightMult!!, 0.001f)
        assertEquals(3f, r.computed(d.selectFirst("#percent-child")!!).lineHeightMult!!, 0.001f)

        assertEquals(2f, r.computed(d.selectFirst("#em")!!).lineHeightMult!!, 0.001f)
        assertEquals(1f, r.computed(d.selectFirst("#em-child")!!).lineHeightMult!!, 0.001f)

        assertEquals(0.75f, r.computed(d.selectFirst("#px")!!).lineHeightMult!!, 0.001f)
        assertEquals(1.5f, r.computed(d.selectFirst("#px-child")!!).lineHeightMult!!, 0.001f)
    }

    @Test
    fun `line height uses final font size regardless of declaration order`() {
        val r = resolver(
            """
            #before { line-height: calc(100% + 8px); font-size: 32px; }
            #after { font-size: 32px; line-height: calc(100% + 8px); }
            #before > span, #after > span { font-size: 16px; }
            #reset { line-height: normal; font-size: 16px; }
            """.trimIndent(),
        )
        val d = doc(
            """
            <div id='before'><span id='before-child'>a</span><i id='reset'>r</i></div>
            <div id='after'><span id='after-child'>b</span></div>
            """.trimIndent(),
        )


        assertEquals(1.25f, r.computed(d.selectFirst("#before")!!).lineHeightMult!!, 0.001f)
        assertEquals(1.25f, r.computed(d.selectFirst("#after")!!).lineHeightMult!!, 0.001f)
        assertEquals(2.5f, r.computed(d.selectFirst("#before-child")!!).lineHeightMult!!, 0.001f)
        assertEquals(2.5f, r.computed(d.selectFirst("#after-child")!!).lineHeightMult!!, 0.001f)
        assertNull(r.computed(d.selectFirst("#reset")!!).lineHeightMult)
    }

    @Test
    fun `hostile line heights remain finite and inside the paginator envelope`() {
        val r = resolver(
            """
            #number { line-height: 999999; }
            #math { line-height: calc(999999 * 999999); }
            #overflow { line-height: calc(99999999999999999999999999999999999999 * 100); }
            #small { line-height: 0.01; }
            """.trimIndent(),
        )
        val d = doc(
            """
            <div id='number'><span id='number-child'>n</span></div>
            <div id='math'>m</div>
            <div id='overflow'>o</div>
            <div id='small'>s</div>
            """.trimIndent(),
        )

        val number = r.computed(d.selectFirst("#number")!!).lineHeightMult
        val child = r.computed(d.selectFirst("#number-child")!!).lineHeightMult
        val math = r.computed(d.selectFirst("#math")!!).lineHeightMult
        val small = r.computed(d.selectFirst("#small")!!).lineHeightMult
        assertEquals(4f, number!!, 0.001f)
        assertEquals(4f, child!!, 0.001f)
        assertEquals(4f, math!!, 0.001f)
        assertEquals(0.5f, small!!, 0.001f)
        assertTrue(listOf(number, child, math, small).all(Float::isFinite))

        assertNull(r.computed(d.selectFirst("#overflow")!!).lineHeightMult)
    }

    @Test
    fun `calc division by zero and dangling operator are ignored`() {
        val r = resolver(
            """
            p { font-size: calc(2em / 0); }
            h2 { font-size: calc(2em +); }
            """.trimIndent(),
        )
        val d = doc("<p id='p'>a</p><h2 id='h'>t</h2>")
        assertEquals(1f, r.computed(d.selectFirst("#p")!!).fontSizeEm, 0.001f)
        assertEquals(1.32f, r.computed(d.selectFirst("#h")!!).fontSizeEm, 0.001f)
    }

    @Test
    fun `font shorthand resets inherited font components and supports a whole value var`() {
        val r = resolver(
            """
            #parent { font-style: italic; font-weight: bold; font-size: 24px;
                      line-height: 2; font-family: Old; }
            #child { font: normal 12px/1.2 "New Face", serif; }
            #var-parent { --child-font: normal 10px/1.1 Variable; font-weight: bold; }
            #var-child { font: var(--child-font); }
            """.trimIndent(),
        )
        val d = doc(
            """
            <div id='parent'><span id='child'>c</span></div>
            <div id='var-parent'><span id='var-child'>v</span></div>
            """.trimIndent(),
        )

        val child = r.computed(d.selectFirst("#child")!!)
        assertEquals(false, child.italic)
        assertEquals(false, child.bold)
        assertEquals(0.75f, child.fontSizeEm, 0.001f)
        assertEquals(1.2f, child.lineHeightMult!!, 0.001f)
        assertEquals("new face", child.fontFamilyName)

        val variable = r.computed(d.selectFirst("#var-child")!!)
        assertEquals(false, variable.bold)
        assertEquals(0.625f, variable.fontSizeEm, 0.001f)
        assertEquals(1.1f, variable.lineHeightMult!!, 0.001f)
        assertEquals("variable", variable.fontFamilyName)
    }

    @Test
    fun `font shorthand competes with longhands by cascade rank in both directions`() {
        val r = resolver(
            """
            #short.target { font: italic bold 20px/1.5 High; }
            #short { font-style: normal; font-weight: normal; font-size: 12px;
                     line-height: 1.1; font-family: Low; }

            #long { font: normal 12px/1.1 Low; }
            #long.target { font-style: italic; font-weight: bold; font-size: 20px;
                           line-height: 1.5; font-family: High; }

            #order-a { font-style: italic; font: normal 12px/1.2 Ordered; }
            #order-b { font: normal 12px/1.2 Ordered; font-style: italic; }
            #important-a { font: italic bold 20px/1.5 Important !important;
                           font-style: normal; font-weight: normal; }
            #important-b { font: normal 12px/1.2 Plain;
                           font-style: italic !important; }
            """.trimIndent(),
        )
        val d = doc(
            """
            <div id='short' class='target'>s</div><div id='long' class='target'>l</div>
            <div id='order-a'>a</div><div id='order-b'>b</div>
            <div id='important-a'>a</div><div id='important-b'>b</div>
            """.trimIndent(),
        )

        for (id in listOf("short", "long")) {
            val computed = r.computed(d.selectFirst("#$id")!!)
            assertEquals(true, computed.italic)
            assertEquals(true, computed.bold)
            assertEquals(1.25f, computed.fontSizeEm, 0.001f)
            assertEquals(1.5f, computed.lineHeightMult!!, 0.001f)
            assertEquals("high", computed.fontFamilyName)
        }
        assertEquals(false, r.computed(d.selectFirst("#order-a")!!).italic)
        assertEquals(true, r.computed(d.selectFirst("#order-b")!!).italic)
        val importantA = r.computed(d.selectFirst("#important-a")!!)
        assertEquals(true, importantA.italic)
        assertEquals(true, importantA.bold)
        assertEquals(true, r.computed(d.selectFirst("#important-b")!!).italic)
    }

    @Test
    fun `computed fills a very deep ancestor chain iteratively`() {
        val r = resolver(
            """
            body { font-weight: bold; line-height: 1.5; }
            div { font-size: 100%; }
            """.trimIndent(),
        )
        val d = Document("")
        var deepest = d.appendElement("html").appendElement("body")
        repeat(2_000) { deepest = deepest.appendElement("div") }

        val computed = r.computed(deepest)
        assertEquals(true, computed.bold)
        assertEquals(1f, computed.fontSizeEm, 0.001f)
        assertEquals(1.5f, computed.lineHeightMult!!, 0.001f)

        assertEquals(1.5f, r.computed(deepest.parent()!!).lineHeightMult!!, 0.001f)
    }

    @Test
    fun `deep media groups stop safely and parsing resumes after the group`() {
        val css = buildString {
            repeat(2_000) { append("@media screen {") }
            append("p { font-weight: bold; }")
            repeat(2_000) { append('}') }
            append("p.safe { font-style: italic; }")
        }
        val r = resolver(css)
        val d = doc("<p id='x' class='safe'>a</p>")
        val computed = r.computed(d.selectFirst("#x")!!)


        assertNull(computed.bold)
        assertEquals(true, computed.italic)
    }

    @Test
    fun `declaration and selector complexity caps drop only hostile input`() {
        val declarations = buildString {
            append("p.safe {")
            repeat(512) { append("--v$it: $it;") }
            append("font-weight: bold; }")
            append("p.safe { font-style: italic; }")
        }
        val overlongSelector = buildString {
            repeat(65) { append("div ") }
            append("p.safe { text-decoration: underline; }")
        }
        val oversizedGroup = buildString {
            repeat(256) { append(".unused$it,") }
            append("p.safe { text-align: center; }")
        }
        val r = resolver(declarations + overlongSelector + oversizedGroup)
        val d = doc("<p id='x' class='safe'>a</p>")
        val computed = r.computed(d.selectFirst("#x")!!)

        assertNull(computed.bold)
        assertEquals(true, computed.italic)
        assertTrue(!computed.underline)
        assertNull(computed.textAlign)
    }

    @Test
    fun `font faces are deduplicated and capped`() {
        val css = buildString {
            append("@font-face{font-family:'f0';src:url('f0.ttf')}")
            append("@font-face{font-family:'f0';src:url('f0.ttf')}")
            for (index in 1..600) {
                append("@font-face{font-family:'f$index';src:url('f$index.ttf')}")
            }
        }
        val faces = resolver(css).fontFaces

        assertEquals(512, faces.size)
        assertEquals(1, faces.count { it.family == "f0" && it.src == "f0.ttf" })
    }


    @Test
    fun `viewport units map to the content-width convention`() {
        val r = resolver(
            """
            p { text-indent: 10vw; }
            h1 { margin-top: 2vh; }
            h2 { font-size: 10vw; }
            """.trimIndent(),
        )
        val d = doc("<p id='p'>a</p><h1 id='h1'>t</h1><h2 id='h2'>t</h2>")

        assertEquals(3f, r.computed(d.selectFirst("#h2")!!).fontSizeEm, 0.001f)
    }


    @Test
    fun `nth-child matches an+b even odd and integers`() {
        val r = resolver(
            """
            li:nth-child(2n+1) { font-weight: bold; }
            li:nth-child(even) { font-style: italic; }
            li:nth-child(3) { text-decoration: underline; }
            """.trimIndent(),
        )
        val d = doc("<ul><li id='a'>1</li><li id='b'>2</li><li id='c'>3</li><li id='d'>4</li></ul>")
        assertEquals(true, r.computed(d.selectFirst("#a")!!).bold)
        assertNull(r.computed(d.selectFirst("#b")!!).bold)
        assertEquals(true, r.computed(d.selectFirst("#c")!!).bold)
        assertEquals(true, r.computed(d.selectFirst("#b")!!).italic)
        assertNull(r.computed(d.selectFirst("#a")!!).italic)
        assertTrue(r.computed(d.selectFirst("#c")!!).underline)
        assertTrue(!r.computed(d.selectFirst("#d")!!).underline)
    }

    @Test
    fun `nth-of-type counts only same-tag siblings`() {
        val r = resolver("p:nth-of-type(2) { font-weight: bold; }")
        val d = doc("<div><h1>t</h1><p id='a'>1</p><span>x</span><p id='b'>2</p></div>")
        assertNull(r.computed(d.selectFirst("#a")!!).bold)
        assertEquals(true, r.computed(d.selectFirst("#b")!!).bold)
    }

    @Test
    fun `attribute nth selector stays linear across a large sibling list`() {
        val r = resolver("[data-row]:nth-child(2000) { font-weight: bold; }")
        val d = Document("")
        val parent = d.appendElement("html").appendElement("body").appendElement("div")
        repeat(2_000) { index ->
            parent.appendElement("span").attr("data-row", index.toString())
        }
        val children = parent.children()

        children.forEach { r.computed(it) }
        assertNull(r.computed(children.first()!!).bold)
        assertEquals(true, r.computed(children.last()!!).bold)
    }

    @Test
    fun `negative-a nth-child selects the first n`() {
        val r = resolver("li:nth-child(-n+2) { font-weight: bold; }")
        val d = doc("<ul><li id='a'>1</li><li id='b'>2</li><li id='c'>3</li></ul>")
        assertEquals(true, r.computed(d.selectFirst("#a")!!).bold)
        assertEquals(true, r.computed(d.selectFirst("#b")!!).bold)
        assertNull(r.computed(d.selectFirst("#c")!!).bold)
    }

    @Test
    fun `not excludes by class tag and attribute`() {
        val r = resolver(
            """
            p:not(.intro) { font-style: italic; }
            div:not([data-keep]) { display: none; }
            """.trimIndent(),
        )
        val d = doc(
            "<p id='a' class='intro'>1</p><p id='b'>2</p>" +
                "<div id='c' data-keep='1'><p>x</p></div><div id='d'><p>y</p></div>",
        )
        assertNull(r.computed(d.selectFirst("#a")!!).italic)
        assertEquals(true, r.computed(d.selectFirst("#b")!!).italic)
        assertTrue(!r.computed(d.selectFirst("#c")!!).hidden)
        assertTrue(r.computed(d.selectFirst("#d")!!).hidden)
    }

    @Test
    fun `unsupported functional pseudo drops only its comma member`() {
        val r = resolver("p:has(em), p.plain { font-weight: bold; }")
        val d = doc("<p id='a' class='plain'>1</p><p id='b'><em>2</em></p>")
        assertEquals(true, r.computed(d.selectFirst("#a")!!).bold)
        assertNull(r.computed(d.selectFirst("#b")!!).bold)
    }

    @Test
    fun `not specificity counts its argument`() {

        val r = resolver(
            """
            p:not(.x) { font-style: italic; }
            p { font-style: normal; }
            """.trimIndent(),
        )
        val d = doc("<p id='a'>1</p>")
        assertEquals(true, r.computed(d.selectFirst("#a")!!).italic)
    }

    @Test
    fun `clearCache clears sibling position cache and resets selector budget`() {
        val r = CssResolver(
            listOf(CssResolver.Sheet("p:nth-of-type(2) { font-weight: bold; }")),
            maxSelectorMatchOperations = 6,
        )
        val chapter1 = doc("<div><p id='a'>1</p><p id='b'>2</p><p id='c'>3</p></div>")
        assertEquals(true, r.computed(chapter1.selectFirst("#b")!!).bold)
        assertTrue(r.cachedSiblingParentCount > 0)

        val extra = doc("<div><p id='x'>1</p><p id='y'>2</p><p id='z'>3</p></div>")
        assertNull(r.computed(extra.selectFirst("#y")!!).bold)

        r.clearCache()
        assertEquals(0, r.cachedSiblingParentCount)

        val chapter2 = doc("<div><p id='d'>1</p><p id='e'>2</p></div>")
        assertEquals(true, r.computed(chapter2.selectFirst("#e")!!).bold)
    }

    @Test
    fun `root pseudo class provides custom properties to descendants`() {
        val r = resolver(
            """
            :root { --accent-size: 1.75em; }
            p { font-size: var(--accent-size); }
            """.trimIndent(),
        )
        val d = doc("<html><body><p id='p'>Hello</p></body></html>")
        assertEquals(1.75f, r.computed(d.selectFirst("#p")!!).fontSizeEm, 0.001f)
    }

    @Test
    fun `media queries reject dark scheme and wide min-width while keeping not monochrome`() {
        val r = resolver(
            """
            @media (prefers-color-scheme: dark) { p { font-weight: bold; } }
            @media (min-width: 1200px) { p { display: none; } }
            @media not all and (monochrome) { p { font-style: italic; } }
            """.trimIndent(),
        )
        val d = doc("<p id='p'>Hello</p>")
        val computed = r.computed(d.selectFirst("#p")!!)
        assertNull(computed.bold)
        assertTrue(!computed.hidden)
        assertEquals(true, computed.italic)
    }

    @Test
    fun `utf8 bom does not corrupt leading rule or at-rule`() {
        val r = resolver("\uFEFF@charset \"utf-8\"; p { font-weight: bold; }")
        val d = doc("<p id='p'>Hello</p>")
        assertEquals(true, r.computed(d.selectFirst("#p")!!).bold)

        val r2 = resolver("\uFEFFbody { font-style: italic; }")
        val d2 = doc("<body><p id='p'>Hello</p></body>")
        assertEquals(true, r2.computed(d2.selectFirst("#p")!!).italic)
    }

    @Test
    fun `font-face selects supported fallback url when woff2 appears first`() {
        val r = resolver(
            """
            @font-face {
                font-family: "ReaderFont";
                src: url("fonts/book.woff2") format("woff2"), url("fonts/book.ttf") format("truetype");
            }
            """.trimIndent(),
        )
        val face = r.fontFaces.single()
        assertEquals("fonts/book.ttf", face.src)
    }

    @Test
    fun `braces and comment markers inside strings do not corrupt stylesheet parsing`() {
        val r = resolver(
            """
            p.first::before { content: "} /* open"; }
            p.second::after { content: "*/ still literal"; font-weight: bold; }
            p.after { font-style: italic; }
            """.trimIndent(),
        )
        val d = doc("<p id='f' class='first'>1</p><p id='s' class='second'>2</p><p id='a' class='after'>3</p>")
        assertEquals("} /* open", r.generated(d.selectFirst("#f")!!, after = false)?.text)
        val afterSecond = r.generated(d.selectFirst("#s")!!, after = true)
        assertEquals("*/ still literal", afterSecond?.text)
        assertEquals(true, afterSecond?.bold)
        assertEquals(true, r.computed(d.selectFirst("#a")!!).italic)
    }

    @Test
    fun `same-element custom property references resolve and generated supports var and shorthands`() {
        val r = resolver(
            """
            p {
                --a: 1.5em;
                --b: var(--a);
                --c: var(--d);
                --d: var(--c);
                --tag: "[";
                font-size: var(--b);
            }
            p::before {
                content: var(--tag);
                font: italic bold 18px/1.2 Serif;
                background: #ff0000;
            }
            """.trimIndent(),
        )
        val d = doc("<p id='p'>Hello</p>")
        val p = d.selectFirst("#p")!!
        assertEquals(1.5f, r.computed(p).fontSizeEm, 0.001f)
        val gen = r.generated(p, after = false)!!
        assertEquals("[", gen.text)
        assertEquals(true, gen.italic)
        assertEquals(true, gen.bold)
        assertEquals(0xFFFF0000.toInt(), gen.backgroundColorArgb)
    }

    @Test
    fun `negative font size is ignored and wide keywords reset tag defaults`() {
        val r = resolver(
            """
            #parent { font-family: monospace; }
            #neg { font-size: 20px; }
            #neg-child { font-size: -12px; }
            em.reset { font-style: initial; }
            strong.reset { font-weight: initial; }
            code.reset { font-family: inherit; }
            sup.reset { vertical-align: baseline; }
            """.trimIndent(),
        )
        val d = doc(
            "<div id='parent'><code id='code' class='reset'>c</code></div>" +
                "<div id='neg'><span id='neg-child'>n</span></div>" +
                "<em id='em' class='reset'>e</em>" +
                "<strong id='strong' class='reset'>s</strong>" +
                "<sup id='sup' class='reset'>2</sup>",
        )
        assertEquals(1.25f, r.computed(d.selectFirst("#neg-child")!!).fontSizeEm, 0.001f)
        assertNull(r.computed(d.selectFirst("#em")!!).italic)
        assertNull(r.computed(d.selectFirst("#strong")!!).bold)
        assertEquals(true, r.computed(d.selectFirst("#code")!!).monospace)
        assertTrue(!r.computed(d.selectFirst("#sup")!!).superScript)
    }

    @Test
    fun `not supports pseudo-classes such as first-child and nth-child`() {
        val r = resolver(
            """
            p:not(:first-child) { font-style: italic; }
            li:not(:nth-child(2n + 1)) { font-weight: bold; }
            """.trimIndent(),
        )
        val d = doc(
            "<div><p id='p1'>1</p><p id='p2'>2</p></div>" +
                "<ul><li id='l1'>1</li><li id='l2'>2</li><li id='l3'>3</li></ul>",
        )
        assertNull(r.computed(d.selectFirst("#p1")!!).italic)
        assertEquals(true, r.computed(d.selectFirst("#p2")!!).italic)
        assertNull(r.computed(d.selectFirst("#l1")!!).bold)
        assertEquals(true, r.computed(d.selectFirst("#l2")!!).bold)
        assertNull(r.computed(d.selectFirst("#l3")!!).bold)
    }

    @Test
    fun `attribute selectors handle quoted closing brackets and escaped quotes`() {
        val r = resolver(
            """
            p[title="a]b"] { font-weight: bold; }
            p[data-k='x]y'] { font-style: italic; }
            p:not([title="a]b"]) { text-align: right; }
            p[data-q="say \"hi]\""] { font-weight: bold; }
            """.trimIndent(),
        )
        val d = doc(
            "<p id='p1' title='a]b'>1</p>" +
                "<p id='p2' data-k='x]y'>2</p>" +
                "<p id='p3' data-q='say \"hi]\"'>3</p>",
        )
        assertEquals(true, r.computed(d.selectFirst("#p1")!!).bold)
        assertNull(r.computed(d.selectFirst("#p1")!!).textAlign)
        assertEquals(true, r.computed(d.selectFirst("#p2")!!).italic)
        assertEquals("right", r.computed(d.selectFirst("#p2")!!).textAlign)
        assertEquals(true, r.computed(d.selectFirst("#p3")!!).bold)
    }
}
