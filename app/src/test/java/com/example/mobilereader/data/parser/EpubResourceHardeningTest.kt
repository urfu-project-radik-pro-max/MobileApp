package com.example.mobilereader.data.parser

import com.example.mobilereader.data.model.BlockAlign
import com.example.mobilereader.data.model.ContentElement
import com.example.mobilereader.ui.reader.BookPage
import com.example.mobilereader.ui.reader.PagePart
import com.example.mobilereader.ui.reader.PaginationCache
import com.example.mobilereader.ui.reader.ReaderItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class EpubResourceHardeningTest {

    @get:Rule
    val temp = TemporaryFolder()

    @Test
    fun `publisher sheets keep DOM order repeated links and screen media`() {
        val external = ".target { text-align: right; }"
        val chapter = html(
            head = """
                <style>.target { text-align: left; }</style>
                <link rel="stylesheet" href="shared.css"/>
                <style>.target { text-align: center; }</style>
                <link rel="stylesheet" href="shared.css"/>
                <style media="print">.target { text-align: center; }</style>
                <style media="screen">.screen { text-align: center; }</style>
            """.trimIndent(),
            body = "<p class=\"target\">Ordered.</p><p class=\"screen\">Screen.</p>",
        )
        val file = epub(
            "dom-order.epub",
            listOf(Doc("chapter.xhtml", chapter)),
            mapOf("shared.css" to external.toByteArray()),
        )

        val paragraphs = EpubParser.parseContent(file, temp.newFolder("dom-order-images"))
            .chapters.single().elements.filterIsInstance<ContentElement.Paragraph>()
        assertEquals(BlockAlign.RIGHT, paragraphs.single { it.text.text == "Ordered." }.block?.align)
        assertEquals(
            BlockAlign.CENTER,
            paragraphs.single { it.text.text == "Screen." }.block?.align,
        )
    }

    @Test
    fun `only valid leading top level imports load archive sheets`() {
        val root = """
            ${'/'}* @import "comment.css"; *${'/'}
            @import "real.css";
            .fake::before { content: "@import 'string.css';"; }
            @import "late.css";
        """.trimIndent()
        val chapter = html(
            "<link rel=\"stylesheet\" href=\"root.css\"/>",
            "<p class=\"imported\">Imported.</p>",
        )
        val file = epub(
            "imports.epub",
            listOf(Doc("chapter.xhtml", chapter)),
            mapOf(
                "root.css" to root.toByteArray(),
                "real.css" to ".imported { text-align: center; }".toByteArray(),
                "comment.css" to ".imported { text-align: right; }".toByteArray(),
                "string.css" to ".imported { text-align: right; }".toByteArray(),
                "late.css" to ".imported { text-align: right; }".toByteArray(),
            ),
        )

        val paragraph = EpubParser.parseContent(file, temp.newFolder("imports-images"))
            .chapters.single().elements.filterIsInstance<ContentElement.Paragraph>().single()
        assertEquals(BlockAlign.CENTER, paragraph.block?.align)
    }

    @Test
    fun `deep import chain is iterative and repeated cyclic DAG is operation bounded`() {
        val deepCount = 1_500
        val deepResources = linkedMapOf<String, ByteArray>()
        repeat(deepCount) { index ->
            deepResources["s$index.css"] = if (index + 1 < deepCount) {
                "@import \"s${index + 1}.css\";".toByteArray()
            } else {
                ".deep { text-align: center; }".toByteArray()
            }
        }
        val deep = epub(
            "deep-css.epub",
            listOf(
                Doc(
                    "chapter.xhtml",
                    html(
                        "<link rel=\"stylesheet\" href=\"s0.css\"/>",
                        "<p class=\"deep\">Deep.</p>",
                    ),
                ),
            ),
            deepResources,
        )
        val deepParagraph = EpubParser.parseContent(deep, temp.newFolder("deep-css-images"))
            .chapters.single().elements.filterIsInstance<ContentElement.Paragraph>().single()
        assertEquals(BlockAlign.CENTER, deepParagraph.block?.align)

        val dagResources = linkedMapOf<String, ByteArray>()
        repeat(14) { index ->
            val next = (index + 1) % 14
            dagResources["d$index.css"] = buildString {
                append("@import \"d$next.css\"; @import \"d$next.css\";")
                if (index == 0) append(" .dag { text-align: center; }")
            }.toByteArray()
        }
        val dag = epub(
            "dag-css.epub",
            listOf(
                Doc(
                    "chapter.xhtml",
                    html(
                        "<link rel=\"stylesheet\" href=\"d0.css\"/>",
                        "<p class=\"dag\">DAG.</p>",
                    ),
                ),
            ),
            dagResources,
        )
        val dagContent = EpubParser.parseContent(
            dag,
            temp.newFolder("dag-css-images"),
            ReaderResourceLimits.DEFAULT.copy(
                maxEpubCssExpandedSheets = 64,
                maxEpubCssExpansionOperations = 128,
            ),
        )
        val dagParagraph = dagContent.chapters.single().elements
            .filterIsInstance<ContentElement.Paragraph>().single()
        assertEquals(BlockAlign.CENTER, dagParagraph.block?.align)
    }

    @Test
    fun `shared resolver is charged once across many chapters`() {
        val css = ".shared { text-align: center; } /* ${"x".repeat(2_000)} */"
        val docs = (0 until 12).map { index ->
            Doc(
                "c$index.xhtml",
                html(
                    "<link rel=\"stylesheet\" href=\"shared.css\"/>",
                    "<p class=\"shared\">Chapter $index.</p>",
                ),
            )
        }
        val file = epub(
            "shared-resolver.epub",
            docs,
            mapOf("shared.css" to css.toByteArray()),
        )
        val content = EpubParser.parseContent(
            file,
            temp.newFolder("shared-resolver-images"),
            ReaderResourceLimits.DEFAULT.copy(
                maxEpubCssExpandedBytes = css.length.toLong() * 2L,
                maxEpubCssExpandedSheets = 1,
                maxEpubCssExpansionOperations = 1,
            ),
        )
        val paragraphs = content.chapters.flatMap { it.elements }
            .filterIsInstance<ContentElement.Paragraph>()
        assertEquals(12, paragraphs.size)
        assertTrue(paragraphs.all { it.block?.align == BlockAlign.CENTER })
    }

    @Test
    fun `generated content budget is shared across EPUB chapters`() {
        val css = "p::before { content: \"abc\"; }"
        val file = epub(
            "shared-generated-content.epub",
            listOf(
                Doc(
                    "first.xhtml",
                    html("<link rel=\"stylesheet\" href=\"shared.css\"/>", "<p>First.</p>"),
                ),
                Doc(
                    "second.xhtml",
                    html("<link rel=\"stylesheet\" href=\"shared.css\"/>", "<p>Second.</p>"),
                ),
            ),
            mapOf("shared.css" to css.toByteArray()),
        )

        val texts = EpubParser.parseContent(
            file,
            temp.newFolder("shared-generated-content-images"),
            ReaderResourceLimits.DEFAULT.copy(
                maxHtmlGeneratedRunChars = 3,
                maxHtmlGeneratedTotalChars = 3,
            ),
        ).chapters.flatMap { it.elements }
            .filterIsInstance<ContentElement.Paragraph>()
            .map { it.text.text }

        assertEquals(listOf("abcFirst.", "Second."), texts)
    }

    @Test
    fun `same EPUB font resource keeps every family alias`() {
        val css = """
            @font-face { font-family: AliasOne; src: url(book.ttf); }
            @font-face { font-family: AliasTwo; src: url(book.ttf); }
        """.trimIndent()
        val file = epub(
            "font-alias.epub",
            listOf(
                Doc(
                    "chapter.xhtml",
                    html(
                        "<link rel=\"stylesheet\" href=\"font.css\"/>",
                        "<p>Font aliases.</p>",
                    ),
                ),
            ),
            mapOf(
                "font.css" to css.toByteArray(),
                "book.ttf" to (byteArrayOf(0, 1, 0, 0) + ByteArray(128)),
            ),
        )

        val fonts = EpubParser.parseContent(file, temp.newFolder("font-alias-images")).fonts
        assertEquals(setOf("aliasone", "aliastwo"), fonts.map { it.family }.toSet())
        assertEquals(1, fonts.map { it.path }.toSet().size)
    }

    @Test
    fun `unobfuscated opentype font is extracted`() {
        val file = epub(
            "ordinary-otf.epub",
            listOf(
                Doc(
                    "chapter.xhtml",
                    html(
                        "<link rel=\"stylesheet\" href=\"font.css\"/>",
                        "<p>Readable chapter.</p>",
                    ),
                ),
            ),
            mapOf(
                "font.css" to "@font-face { font-family: Ordinary; src: url(book.otf); }".toByteArray(),
                "book.otf" to ("OTTO".toByteArray() + ByteArray(128)),
            ),
        )

        val content = EpubParser.parseContent(file, temp.newFolder("ordinary-otf-images"))
        val font = content.fonts.single()
        assertEquals("ordinary", font.family)
        assertTrue(File(font.path).readBytes().copyOfRange(0, 4).contentEquals("OTTO".toByteArray()))
        assertTrue(content.chapters.single().elements.filterIsInstance<ContentElement.Paragraph>()
            .any { it.text.text.contains("Readable chapter.") })
    }

    @Test
    fun `lossy path and Java hash aliases never return another EPUB resource`() {
        val svgAa = "<svg xmlns=\"http://www.w3.org/2000/svg\"><title>Aa</title></svg>"
        val svgBb = "<svg xmlns=\"http://www.w3.org/2000/svg\"><title>BB</title></svg>"
        assertEquals(svgAa.hashCode(), svgBb.hashCode())
        val chapter = html(
            body = """
                <img src="a/b.png"/><img src="a_b.png"/>
                $svgAa$svgBb
            """.trimIndent(),
        )
        val firstPng = byteArrayOf(0x89.toByte(), 'P'.code.toByte(), 1)
        val secondPng = byteArrayOf(0x89.toByte(), 'P'.code.toByte(), 2)
        val file = epub(
            "identity.epub",
            listOf(Doc("chapter.xhtml", chapter)),
            mapOf("a/b.png" to firstPng, "a_b.png" to secondPng),
        )

        val images = EpubParser.parseContent(file, temp.newFolder("identity-images"))
            .chapters.single().elements.filterIsInstance<ContentElement.Image>()
        assertEquals(4, images.size)
        assertEquals(4, images.map { it.path }.toSet().size)
        val payloads = images.map { File(it.path).readBytes().decodeToString() }
        assertTrue(payloads.any { "Aa" in it })
        assertTrue(payloads.any { "BB" in it })
        assertTrue(images.any { File(it.path).readBytes().contentEquals(firstPng) })
        assertTrue(images.any { File(it.path).readBytes().contentEquals(secondPng) })
    }

    @Test
    fun `inline stylesheet hash collision cannot reuse another chapter resolver`() {
        val left = ".x{text-align:left}/*Kp5mVtQk*/"
        val right = ".x{text-align:right}/*HzSGjKoJ*/"
        assertEquals(left.hashCode(), right.hashCode())
        val file = epub(
            "css-hash.epub",
            listOf(
                Doc("c1.xhtml", html("<style>$left</style>", "<p class=\"x\">Left.</p>")),
                Doc("c2.xhtml", html("<style>$right</style>", "<p class=\"x\">Right.</p>")),
            ),
        )

        val paragraphs = EpubParser.parseContent(file, temp.newFolder("css-hash-images"))
            .chapters.flatMap { it.elements }.filterIsInstance<ContentElement.Paragraph>()
        assertEquals(BlockAlign.LEFT, paragraphs.single { it.text.text == "Left." }.block?.align)
        assertEquals(BlockAlign.RIGHT, paragraphs.single { it.text.text == "Right." }.block?.align)
    }

    @Test
    fun `oversized non-linear XHTML and SVG skip while linear spine resources fail`() {
        val main = Doc("main.xhtml", html(body = "<p>Main.</p>"))
        val hugeXhtml = html(body = "<p>${"x".repeat(2_000)}</p>")
        val optionalXhtml = epub(
            "optional-xhtml.epub",
            listOf(main, Doc("aux.xhtml", hugeXhtml, linear = false)),
        )
        val limits = ReaderResourceLimits.DEFAULT.copy(maxChapterBytes = 512, maxImageBytes = 512)
        val xhtmlContent = EpubParser.parseContent(
            optionalXhtml,
            temp.newFolder("optional-xhtml-images"),
            limits,
        )
        assertEquals(1, xhtmlContent.chapters.size)
        assertTrue("aux.xhtml" !in xhtmlContent.linkedDocuments)

        val requiredXhtml = epub(
            "required-xhtml.epub",
            listOf(main, Doc("aux.xhtml", hugeXhtml)),
        )
        assertEquals(
            ResourceLimitKind.ENTRY_SIZE,
            assertThrows(ResourceLimitException::class.java) {
                EpubParser.parseContent(
                    requiredXhtml,
                    temp.newFolder("required-xhtml-images"),
                    limits,
                )
            }.kind,
        )

        val hugeSvg = "<svg xmlns=\"http://www.w3.org/2000/svg\"><!--${"s".repeat(2_000)}--></svg>"
        val optionalSvg = epub(
            "optional-svg.epub",
            listOf(main, Doc("aux.svg", hugeSvg, linear = false, mediaType = "image/svg+xml")),
        )
        val svgContent = EpubParser.parseContent(
            optionalSvg,
            temp.newFolder("optional-svg-images"),
            limits,
        )
        assertEquals(1, svgContent.chapters.size)
        assertTrue("aux.svg" !in svgContent.linkedDocuments)

        val requiredSvg = epub(
            "required-svg.epub",
            listOf(main, Doc("aux.svg", hugeSvg, mediaType = "image/svg+xml")),
        )
        assertEquals(
            ResourceLimitKind.ENTRY_SIZE,
            assertThrows(ResourceLimitException::class.java) {
                EpubParser.parseContent(
                    requiredSvg,
                    temp.newFolder("required-svg-images"),
                    limits,
                )
            }.kind,
        )
    }

    @Test
    fun `byte-identical inline svg keeps mtime and pagination cache hit while changed svg invalidates`() {
        val dir = temp.newFolder("svg-stability")
        val svgA = "<svg xmlns='http://www.w3.org/2000/svg' viewBox='0 0 10 10'><rect width='10' height='10'/></svg>"
        val pathA = requireNotNull(EpubParser.writeInlineSvg(svgA, dir, mutableMapOf()))
        val fileA = File(pathA)
        assertTrue(fileA.setLastModified(1_000_000L))
        val mtimeBefore = fileA.lastModified()

        val items = listOf(ReaderItem(0, ContentElement.Image(pathA)))
        val pages = listOf(
            BookPage(
                parts = listOf(PagePart(0, items.single().element, imageHeightPx = 100, imageWidthPx = 100)),
                firstItemIndex = 0,
            ),
        )
        val cacheFile = temp.newFile("svg-pages.json")
        PaginationCache.save(cacheFile, "layout", items, pages)

        val reopenedPath = requireNotNull(EpubParser.writeInlineSvg(svgA, dir, mutableMapOf()))
        assertEquals(pathA, reopenedPath)
        assertEquals(mtimeBefore, File(reopenedPath).lastModified())
        assertNotNull(PaginationCache.load(cacheFile, "layout", items))

        val svgB = "<svg xmlns='http://www.w3.org/2000/svg' viewBox='0 0 20 10'><rect width='20' height='10'/></svg>"
        val pathB = requireNotNull(EpubParser.writeInlineSvg(svgB, dir, mutableMapOf()))
        assertNotEquals(pathA, pathB)
        assertNull(
            PaginationCache.load(
                cacheFile,
                "layout",
                listOf(ReaderItem(0, ContentElement.Image(pathB))),
            ),
        )
    }

    @Test
    fun `zero-byte cached image is deleted and re-extracted for optional and required resources`() {
        val png = byteArrayOf(0x89.toByte(), 'P'.code.toByte(), 'N'.code.toByte(), 'G'.code.toByte(), 1, 2, 3)
        val epubFile = epub(
            "zero-byte-recovery.epub",
            listOf(
                Doc("chapter.xhtml", html(body = "<p>Text</p><img src='pic.png'/>")),
                Doc("page.svg", "<svg xmlns='http://www.w3.org/2000/svg' viewBox='0 0 10 10'/>", mediaType = "image/svg+xml"),
            ),
            mapOf("pic.png" to png),
        )
        val imagesDir = temp.newFolder("zero-byte-images")
        val initial = EpubParser.parseContent(epubFile, imagesDir)
        val extractedImg = initial.chapters.first().elements.filterIsInstance<ContentElement.Image>().single()
        val extractedSvg = initial.chapters.last().elements.filterIsInstance<ContentElement.Image>().single()

        File(extractedImg.path).writeBytes(ByteArray(0))
        File(extractedSvg.path).writeBytes(ByteArray(0))
        assertEquals(0L, File(extractedImg.path).length())
        assertEquals(0L, File(extractedSvg.path).length())

        val recovered = EpubParser.parseContent(epubFile, imagesDir)
        val recoveredImg = recovered.chapters.first().elements.filterIsInstance<ContentElement.Image>().single()
        val recoveredSvg = recovered.chapters.last().elements.filterIsInstance<ContentElement.Image>().single()
        assertTrue(File(recoveredImg.path).length() == png.size.toLong())
        assertTrue(File(recoveredSvg.path).length() > 0L)
    }

    @Test
    fun `oversized raster inside inline svg is skipped by svg embedding limits`() {
        val smallPng = byteArrayOf(0x89.toByte(), 'P'.code.toByte(), 'N'.code.toByte(), 'G'.code.toByte(), 1, 2)
        val bigPng = ByteArray(1024) { 0x55 }
        val body = """
            <p>Text</p>
            <svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 10 10">
              <image href="small.png"/>
              <image href="big.png"/>
            </svg>
        """.trimIndent()
        val file = epub(
            "svg-embed-limit.epub",
            listOf(Doc("chapter.xhtml", html(body = body))),
            mapOf("small.png" to smallPng, "big.png" to bigPng),
        )
        val limits = ReaderResourceLimits.DEFAULT.copy(
            maxSvgEmbeddedImageBytes = 64L,
            maxSvgEmbeddedTotalBytes = 128L,
        )
        val content = EpubParser.parseContent(file, temp.newFolder("svg-embed-limit-images"), limits)
        val svgImage = content.chapters.single().elements.filterIsInstance<ContentElement.Image>().single()
        val svgText = File(svgImage.path).readText()
        assertTrue(svgText.contains("data:image/png;base64,"))
        assertTrue(svgText.contains("href=\"big.png\""))
    }

    private class Doc(
        val path: String,
        val text: String,
        val linear: Boolean = true,
        val mediaType: String = "application/xhtml+xml",
    )

    private fun html(head: String = "", body: String): String =
        "<html xmlns=\"http://www.w3.org/1999/xhtml\"><head>$head</head><body>$body</body></html>"

    private fun epub(
        name: String,
        docs: List<Doc>,
        resources: Map<String, ByteArray> = emptyMap(),
    ): File {
        val manifest = docs.mapIndexed { index, doc ->
            "<item id=\"d$index\" href=\"${doc.path}\" media-type=\"${doc.mediaType}\"/>"
        }.joinToString("\n")
        val spine = docs.mapIndexed { index, doc ->
            "<itemref idref=\"d$index\"${if (doc.linear) "" else " linear=\"no\""}/>"
        }.joinToString("\n")
        val opf = """
            <package xmlns:dc="http://purl.org/dc/elements/1.1/" version="3.0">
              <metadata><dc:title>Hardening</dc:title><dc:language>en</dc:language></metadata>
              <manifest>$manifest</manifest><spine>$spine</spine>
            </package>
        """.trimIndent()
        val entries = linkedMapOf(
            "META-INF/container.xml" to
                "<container><rootfiles><rootfile full-path=\"book.opf\"/></rootfiles></container>"
                    .toByteArray(),
            "book.opf" to opf.toByteArray(),
        )
        docs.forEach { entries[it.path] = it.text.toByteArray() }
        entries.putAll(resources)
        val file = temp.newFile(name)
        ZipOutputStream(file.outputStream().buffered()).use { output ->
            for ((path, bytes) in entries) {
                output.putNextEntry(ZipEntry(path))
                output.write(bytes)
                output.closeEntry()
            }
        }
        return file
    }
}
