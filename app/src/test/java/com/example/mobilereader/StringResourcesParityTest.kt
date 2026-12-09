package com.example.mobilereader

import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element

class StringResourcesParityTest {
    private val formatSpecPattern = Regex("""%(\d+\$)?[-#+ 0,(]*\d*(\.\d+)?[a-zA-Z]""")

    private fun resFile(relativePath: String): File {
        val candidates = listOf(
            File("src/main/res/$relativePath"),
            File("app/src/main/res/$relativePath"),
        )
        return candidates.firstOrNull(File::isFile)
            ?: error("Resource file not found: $relativePath (cwd=${File(".").absolutePath})")
    }

    private fun parseStrings(file: File): Map<String, String> {
        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file)
        val nodes = doc.getElementsByTagName("string")
        return buildMap {
            for (i in 0 until nodes.length) {
                val element = nodes.item(i) as Element
                put(element.getAttribute("name"), element.textContent)
            }
        }
    }

    private fun parsePlurals(file: File): Map<String, Map<String, String>> {
        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file)
        val nodes = doc.getElementsByTagName("plurals")
        return buildMap {
            for (i in 0 until nodes.length) {
                val element = nodes.item(i) as Element
                val items = element.getElementsByTagName("item")
                val quantities = buildMap {
                    for (j in 0 until items.length) {
                        val item = items.item(j) as Element
                        put(item.getAttribute("quantity"), item.textContent)
                    }
                }
                put(element.getAttribute("name"), quantities)
            }
        }
    }

    private fun formatSpecs(text: String): List<String> =
        formatSpecPattern.findAll(text).map { it.value }.sorted().toList()

    @Test
    fun englishAndRussianStringsHaveExactKeyParityAndMatchingFormatArgs() {
        val en = parseStrings(resFile("values/strings.xml"))
        val ru = parseStrings(resFile("values-ru/strings.xml"))

        assertEquals("String keys differ between EN and RU", en.keys, ru.keys)
        for ((key, enValue) in en) {
            val ruValue = ru.getValue(key)
            assertEquals(
                "Format specifiers mismatch for string '$key'",
                formatSpecs(enValue),
                formatSpecs(ruValue),
            )
        }
    }

    @Test
    fun englishAndRussianPluralsHaveExactKeyParityAndMatchingFormatArgs() {
        val en = parsePlurals(resFile("values/strings.xml"))
        val ru = parsePlurals(resFile("values-ru/strings.xml"))

        assertEquals("Plural keys differ between EN and RU", en.keys, ru.keys)
        for ((key, enItems) in en) {
            val ruItems = ru.getValue(key)
            assertTrue("RU plural '$key' should include one/few/many/other", ruItems.keys.containsAll(setOf("one", "few", "many", "other")))
            val expectedSpecs = formatSpecs(enItems.getValue("other"))
            for ((quantity, value) in enItems) {
                assertEquals("EN plural '$key[$quantity]' format mismatch", expectedSpecs, formatSpecs(value))
            }
            for ((quantity, value) in ruItems) {
                assertEquals("RU plural '$key[$quantity]' format mismatch", expectedSpecs, formatSpecs(value))
            }
        }
    }
}
