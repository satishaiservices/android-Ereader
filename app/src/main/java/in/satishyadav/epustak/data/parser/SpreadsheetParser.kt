package `in`.satishyadav.epustak.data.parser

import `in`.satishyadav.epustak.domain.model.ParsedBookContent
import `in`.satishyadav.epustak.domain.model.SpreadsheetSheet
import org.apache.poi.hssf.usermodel.HSSFWorkbook
import org.apache.poi.ss.usermodel.DataFormatter
import org.apache.poi.ss.usermodel.Workbook
import org.apache.poi.xssf.usermodel.XSSFWorkbook
import java.io.BufferedReader
import java.io.InputStream
import java.io.InputStreamReader
import java.nio.charset.StandardCharsets

/**
 * Parses Excel workbooks (.xlsx via XSSFWorkbook, .xls via HSSFWorkbook)
 * and streaming CSV files into multi-sheet tabular models.
 */
object SpreadsheetParser {

    private const val MAX_SHEETS = 25
    private const val MAX_ROWS_PER_SHEET = 3000
    private const val MAX_COLS_PER_ROW = 50

    fun parseXlsx(inputStream: InputStream, fallbackTitle: String): ParsedBookContent.Spreadsheet {
        XSSFWorkbook(inputStream).use { workbook ->
            return extractWorkbook(workbook, fallbackTitle)
        }
    }

    fun parseXls(inputStream: InputStream, fallbackTitle: String): ParsedBookContent.Spreadsheet {
        HSSFWorkbook(inputStream).use { workbook ->
            return extractWorkbook(workbook, fallbackTitle)
        }
    }

    private fun extractWorkbook(workbook: Workbook, fallbackTitle: String): ParsedBookContent.Spreadsheet {
        val formatter = DataFormatter()
        val sheets = mutableListOf<SpreadsheetSheet>()
        val sheetCount = workbook.numberOfSheets.coerceAtMost(MAX_SHEETS)

        for (i in 0 until sheetCount) {
            val sheet = workbook.getSheetAt(i)
            val parsedRows = mutableListOf<List<String>>()
            var maxColWidth = 0

            for (row in sheet) {
                if (parsedRows.size >= MAX_ROWS_PER_SHEET) break
                val lastCell = row.lastCellNum.toInt().coerceIn(0, MAX_COLS_PER_ROW)
                val rowValues = (0 until lastCell).map { colIdx ->
                    val cell = row.getCell(colIdx)
                    if (cell == null) "" else runCatching { formatter.formatCellValue(cell) }.getOrDefault("")
                }
                if (rowValues.any { it.isNotBlank() }) {
                    maxColWidth = maxOf(maxColWidth, rowValues.size)
                    parsedRows += rowValues
                }
            }

            val normalizedRows = parsedRows.map { row ->
                if (row.size < maxColWidth) row + List(maxColWidth - row.size) { "" } else row
            }

            val headers = normalizedRows.firstOrNull() ?: listOf("Column 1")
            val dataRows = normalizedRows.drop(1)
            sheets += SpreadsheetSheet(
                name = sheet.sheetName.ifBlank { "Sheet ${i + 1}" },
                headers = headers,
                rows = dataRows
            )
        }

        val safeSheets = sheets.ifEmpty {
            listOf(SpreadsheetSheet("Sheet 1", listOf("Empty"), emptyList()))
        }
        return ParsedBookContent.Spreadsheet(
            title = fallbackTitle.ifBlank { "Workbook" },
            sheets = safeSheets
        )
    }

    fun parseCsv(inputStream: InputStream, fallbackTitle: String): ParsedBookContent.Spreadsheet {
        val allRows = mutableListOf<List<String>>()
        var maxCols = 0

        BufferedReader(InputStreamReader(inputStream, StandardCharsets.UTF_8)).use { reader ->
            val currentRow = mutableListOf<String>()
            val currentField = StringBuilder()
            var inQuotes = false

            while (allRows.size < MAX_ROWS_PER_SHEET) {
                val chInt = reader.read()
                if (chInt == -1) {
                    if (currentField.isNotEmpty() || currentRow.isNotEmpty()) {
                        currentRow += currentField.toString().trim()
                        if (currentRow.any { it.isNotBlank() }) {
                            maxCols = maxOf(maxCols, currentRow.size)
                            allRows += currentRow.take(MAX_COLS_PER_ROW)
                        }
                    }
                    break
                }

                val ch = chInt.toChar()
                when {
                    ch == '"' -> {
                        if (inQuotes) {
                            reader.mark(1)
                            val next = reader.read()
                            if (next == '"'.code) {
                                currentField.append('"')
                            } else {
                                if (next != -1) reader.reset()
                                inQuotes = false
                            }
                        } else if (currentField.isEmpty()) {
                            inQuotes = true
                        } else {
                            currentField.append('"')
                        }
                    }
                    ch == ',' && !inQuotes -> {
                        if (currentRow.size < MAX_COLS_PER_ROW) {
                            currentRow += currentField.toString().trim()
                        }
                        currentField.setLength(0)
                    }
                    (ch == '\n' || ch == '\r') && !inQuotes -> {
                        if (ch == '\r') {
                            reader.mark(1)
                            val next = reader.read()
                            if (next != '\n'.code && next != -1) reader.reset()
                        }
                        if (currentField.isNotEmpty() || currentRow.isNotEmpty()) {
                            if (currentRow.size < MAX_COLS_PER_ROW) {
                                currentRow += currentField.toString().trim()
                            }
                            currentField.setLength(0)
                            if (currentRow.any { it.isNotBlank() }) {
                                maxCols = maxOf(maxCols, currentRow.size)
                                allRows += currentRow.toList()
                            }
                            currentRow.clear()
                        }
                    }
                    else -> currentField.append(ch)
                }
            }
        }

        val normalized = allRows.map { row ->
            if (row.size < maxCols) row + List(maxCols - row.size) { "" } else row
        }
        val headers = normalized.firstOrNull() ?: listOf("Column 1")
        val dataRows = normalized.drop(1)

        return ParsedBookContent.Spreadsheet(
            title = fallbackTitle.ifBlank { "CSV Sheet" },
            sheets = listOf(SpreadsheetSheet(name = "CSV", headers = headers, rows = dataRows))
        )
    }
}
