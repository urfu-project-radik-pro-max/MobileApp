package com.example.mobilereader.reader

import androidx.compose.ui.text.AnnotatedString
import com.example.mobilereader.data.model.ContentElement
import com.example.mobilereader.data.model.TableCell
import com.example.mobilereader.data.model.TableRow
import com.example.mobilereader.ui.reader.BookPage
import com.example.mobilereader.ui.reader.PagePart
import com.example.mobilereader.ui.reader.PaginationCache
import com.example.mobilereader.ui.reader.ReaderItem
import com.example.mobilereader.ui.reader.ReaderNavigationPolicy
import com.example.mobilereader.ui.reader.ReaderReturnLocation
import com.example.mobilereader.ui.reader.TableGrid
import com.example.mobilereader.ui.reader.TableLayout
import com.example.mobilereader.ui.reader.firstUnbreakableTableGroupEnd
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class PaginationTableFlowTest {
    @get:Rule
    val temporaryFolder = TemporaryFolder()

    @Test
    fun `table row group remains intact when it spans rows`() {
        assertEquals(
            3,
            firstUnbreakableTableGroupEnd(
                startRow = 0,
                rowCount = 5,
                noBreakAfterRow = booleanArrayOf(true, true, false, false, false),
            ),
        )
    }

    @Test
    fun `table rowCharStart matches flatText offsets and cache round trip`() {
        val table = ContentElement.Table(
            rows = listOf(
                TableRow(listOf(TableCell(AnnotatedString("r0a")), TableCell(AnnotatedString("r0b"))), isHeader = true),
                TableRow(listOf(TableCell(AnnotatedString("row1"))), isHeader = false),
                TableRow(listOf(TableCell(AnnotatedString("row2"))), isHeader = false),
            ),
        )
        val flat = table.flatText()
        assertEquals(0, table.rowCharStart(0))
        assertEquals(flat.indexOf("row1"), table.rowCharStart(1))
        assertEquals(flat.indexOf("row2"), table.rowCharStart(2))
        assertEquals(flat.length, table.rowCharStart(3))

        val layout = TableLayout(
            grid = TableGrid.build(table.rows),
            colWidthsPx = intArrayOf(100, 100),
            rowHeightsPx = intArrayOf(30, 30, 30),
            fontScale = 1f,
        )
        val pages = listOf(
            BookPage(
                parts = listOf(PagePart(0, table, rowStart = 0, rowEnd = 1, tableLayout = layout, charStart = table.rowCharStart(0), charEnd = table.rowCharStart(1))),
                firstItemIndex = 0,
                firstCharOffset = table.rowCharStart(0),
            ),
            BookPage(
                parts = listOf(PagePart(0, table, rowStart = 1, rowEnd = 2, tableLayout = layout, charStart = table.rowCharStart(1), charEnd = table.rowCharStart(2))),
                firstItemIndex = 0,
                firstCharOffset = table.rowCharStart(1),
            ),
            BookPage(
                parts = listOf(PagePart(0, table, rowStart = 2, rowEnd = 3, tableLayout = layout, charStart = table.rowCharStart(2), charEnd = table.rowCharStart(3))),
                firstItemIndex = 0,
                firstCharOffset = table.rowCharStart(2),
            ),
        )
        val cacheFile = temporaryFolder.newFile("table-pages.json")
        PaginationCache.save(cacheFile, "layout", listOf(ReaderItem(0, table)), pages)
        val restored = PaginationCache.load(cacheFile, "layout", listOf(ReaderItem(0, table)))!!

        assertEquals(table.rowCharStart(1), restored[1].parts.single().charStart)
        assertEquals(table.rowCharStart(2), restored[1].parts.single().charEnd)
        assertEquals(
            1,
            ReaderNavigationPolicy.pageIndexForLocation(
                restored,
                ReaderReturnLocation.Main(flatItemIndex = 0, charOffset = flat.indexOf("row1")),
            ),
        )
        assertEquals(
            2,
            ReaderNavigationPolicy.pageIndexForLocation(
                restored,
                ReaderReturnLocation.Main(flatItemIndex = 0, charOffset = flat.indexOf("row2")),
            ),
        )
    }
}
