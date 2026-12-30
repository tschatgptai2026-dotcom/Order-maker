package com.tokyosat.ordermaker.util

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.tokyosat.ordermaker.data.CompanyEntity
import com.tokyosat.ordermaker.data.ItemEntity
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.BufferedReader
import java.io.File
import java.io.InputStream
import java.io.InputStreamReader
import java.util.zip.ZipInputStream

data class ImportResult(
    val items: List<ItemEntity>,
    val skippedRows: Int,
    val formatLabel: String
)

object CsvXlsxImporter {

    fun parseFromUri(context: Context, uri: Uri, companyId: Long): ImportResult {
        val fileName = queryFileName(context, uri).lowercase()
        val mime = context.contentResolver.getType(uri)?.lowercase().orEmpty()
        val isXlsx = fileName.endsWith(".xlsx") || mime.contains("spreadsheetml")

        return context.contentResolver.openInputStream(uri)?.use { stream ->
            if (isXlsx) {
                parseXlsx(stream, companyId)
            } else {
                parseCsv(stream, companyId)
            }
        } ?: throw IllegalStateException("Could not open selected file")
    }

    fun parseCsv(stream: InputStream, companyId: Long): ImportResult {
        val rows = mutableListOf<List<String>>()
        BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).use { reader ->
            var lineNo = 0
            var delimiter = ','
            reader.forEachLine { rawLine ->
                var line = rawLine
                if (lineNo == 0) {
                    line = line.removePrefix("\uFEFF")
                    val commaCount = line.count { it == ',' }
                    val semiCount = line.count { it == ';' }
                    val tabCount = line.count { it == '\t' }
                    delimiter = when {
                        tabCount > commaCount && tabCount >= semiCount -> '\t'
                        semiCount > commaCount -> ';'
                        else -> ','
                    }
                }
                lineNo++
                if (line.isNotBlank()) {
                    rows.add(splitCsvLine(line, delimiter))
                }
            }
        }
        return rowsToItems(rows, companyId, "CSV")
    }

    private fun splitCsvLine(line: String, delimiter: Char): List<String> {
        val result = mutableListOf<String>()
        val current = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < line.length) {
            val ch = line[i]
            when {
                ch == '"' -> {
                    if (inQuotes && i + 1 < line.length && line[i + 1] == '"') {
                        current.append('"')
                        i++
                    } else {
                        inQuotes = !inQuotes
                    }
                }
                ch == delimiter && !inQuotes -> {
                    result.add(current.toString().trim())
                    current.clear()
                }
                else -> current.append(ch)
            }
            i++
        }
        result.add(current.toString().trim())
        return result
    }

    fun parseXlsx(stream: InputStream, companyId: Long): ImportResult {
        var sharedStringsXml: ByteArray? = null
        var sheetXml: ByteArray? = null
        var firstSheetName: String? = null

        ZipInputStream(stream).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                val name = entry.name.replace('\\', '/')
                when {
                    name.equals("xl/sharedStrings.xml", ignoreCase = true) -> {
                        sharedStringsXml = zis.readBytes()
                    }
                    name.equals("xl/worksheets/sheet1.xml", ignoreCase = true) -> {
                        sheetXml = zis.readBytes()
                    }
                    sheetXml == null && name.startsWith("xl/worksheets/sheet", ignoreCase = true) && name.endsWith(".xml", ignoreCase = true) -> {
                        if (firstSheetName == null || name < firstSheetName!!) {
                            firstSheetName = name
                            sheetXml = zis.readBytes()
                        }
                    }
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }

        val sheetBytes = sheetXml ?: throw IllegalStateException("No worksheet found inside .xlsx file")
        val sharedStrings = sharedStringsXml?.let { parseSharedStrings(it) } ?: emptyList()
        val rows = parseWorksheetRows(sheetBytes, sharedStrings)
        return rowsToItems(rows, companyId, "Excel (.xlsx)")
    }

    private fun parseSharedStrings(xmlBytes: ByteArray): List<String> {
        val list = mutableListOf<String>()
        val factory = XmlPullParserFactory.newInstance()
        val parser = factory.newPullParser()
        parser.setInput(xmlBytes.inputStream(), "UTF-8")

        var inSi = false
        var inT = false
        val sb = StringBuilder()

        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    when (parser.name) {
                        "si" -> { inSi = true; sb.clear() }
                        "t" -> if (inSi) inT = true
                    }
                }
                XmlPullParser.TEXT -> {
                    if (inSi && inT) sb.append(parser.text)
                }
                XmlPullParser.END_TAG -> {
                    when (parser.name) {
                        "t" -> inT = false
                        "si" -> {
                            list.add(sb.toString())
                            inSi = false
                        }
                    }
                }
            }
            event = parser.next()
        }
        return list
    }

    private fun parseWorksheetRows(xmlBytes: ByteArray, sharedStrings: List<String>): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        val factory = XmlPullParserFactory.newInstance()
        val parser = factory.newPullParser()
        parser.setInput(xmlBytes.inputStream(), "UTF-8")

        var currentRow: MutableMap<Int, String>? = null
        var cellColIndex = 0
        var cellType = ""
        var inValue = false
        var inInlineText = false
        val valBuilder = StringBuilder()

        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    when (parser.name) {
                        "row" -> currentRow = mutableMapOf()
                        "c" -> {
                            val ref = parser.getAttributeValue(null, "r") ?: ""
                            cellColIndex = colLettersToIndex(ref)
                            cellType = parser.getAttributeValue(null, "t") ?: ""
                            valBuilder.clear()
                        }
                        "v" -> inValue = true
                        "t" -> if (cellType == "inlineStr") inInlineText = true
                    }
                }
                XmlPullParser.TEXT -> {
                    if (inValue || inInlineText) valBuilder.append(parser.text)
                }
                XmlPullParser.END_TAG -> {
                    when (parser.name) {
                        "v" -> inValue = false
                        "t" -> inInlineText = false
                        "c" -> {
                            val raw = valBuilder.toString().trim()
                            val value = when (cellType) {
                                "s" -> {
                                    val idx = raw.toIntOrNull()
                                    if (idx != null && idx in sharedStrings.indices) sharedStrings[idx] else raw
                                }
                                else -> raw
                            }
                            currentRow?.put(cellColIndex, value.trim())
                        }
                        "row" -> {
                            val rowMap = currentRow
                            if (!rowMap.isNullOrEmpty()) {
                                val maxCol = rowMap.keys.maxOrNull() ?: 0
                                val list = (0..maxCol).map { rowMap[it] ?: "" }
                                if (list.any { it.isNotBlank() }) rows.add(list)
                            }
                            currentRow = null
                        }
                    }
                }
            }
            event = parser.next()
        }
        return rows
    }

    private fun colLettersToIndex(cellRef: String): Int {
        var result = 0
        for (ch in cellRef) {
            if (ch.isLetter()) {
                result = result * 26 + (ch.uppercaseChar() - 'A' + 1)
            } else {
                break
            }
        }
        return (result - 1).coerceAtLeast(0)
    }

    private fun rowsToItems(
        rows: List<List<String>>,
        companyId: Long,
        formatLabel: String
    ): ImportResult {
        if (rows.isEmpty()) return ImportResult(emptyList(), 0, formatLabel)

        val first = rows.first().map { it.lowercase().trim() }
        val hasHeader = first.any {
            it.contains("code") || it.contains("item") || it.contains("name") ||
                it.contains("price") || it.contains("rate") || it.contains("description")
        }

        var codeIdx = 0
        var nameIdx = 1
        var priceIdx = 2
        var unitIdx = 3

        val dataRows = if (hasHeader) {
            first.forEachIndexed { idx, col ->
                when {
                    col.contains("code") || col == "sku" || col == "id" -> codeIdx = idx
                    col.contains("name") || col.contains("desc") || col == "item" -> nameIdx = idx
                    col.contains("price") || col.contains("rate") || col.contains("amount") -> priceIdx = idx
                    col.contains("unit") || col == "uom" -> unitIdx = idx
                }
            }
            // Prevent header collision if e.g. "item" matched both
            if (nameIdx == codeIdx) nameIdx = codeIdx + 1
            rows.drop(1)
        } else {
            rows
        }

        val items = mutableListOf<ItemEntity>()
        var skipped = 0

        for (row in dataRows) {
            val code = row.getOrNull(codeIdx)?.trim().orEmpty()
            val name = row.getOrNull(nameIdx)?.trim().orEmpty()
            if (code.isEmpty() || name.isEmpty()) {
                skipped++
                continue
            }
            val priceRaw = row.getOrNull(priceIdx)?.trim().orEmpty()
            val rawUnit = row.getOrNull(unitIdx)?.trim().orEmpty().uppercase().ifEmpty { "PCS" }
            val unitRaw = if (rawUnit == "GM") "GRM" else rawUnit

            items.add(
                ItemEntity(
                    companyId = companyId,
                    itemCode = code.uppercase(),
                    itemName = name,
                    unit = unitRaw,
                    price = CalcUtils.formatMoneyPlain(CalcUtils.parseDecimal(priceRaw))
                )
            )
        }

        return ImportResult(items, skipped, formatLabel)
    }

    fun writeSampleCsvTemplate(context: Context): File {
        val dir = File(context.filesDir, "exports").apply { mkdirs() }
        val file = File(dir, "item_list_template.csv")
        val content = buildString {
            append('\uFEFF')
            appendLine("item_code,item_name,price,unit")
            appendLine("ITEM001,Sample Product A,25.50,PCS")
            appendLine("ITEM002,Sample Product B,120.00,PCS")
        }
        file.writeText(content, Charsets.UTF_8)
        return file
    }

    fun exportItemsCsv(context: Context, company: CompanyEntity, items: List<ItemEntity>): File {
        val dir = File(context.filesDir, "exports").apply { mkdirs() }
        val file = File(dir, "${company.key}_items_${CalcUtils.formatDateFile(System.currentTimeMillis())}.csv")
        val content = buildString {
            append('\uFEFF')
            appendLine("item_code,item_name,price,unit")
            for (item in items) {
                appendLine(
                    listOf(
                        csvEscape(item.itemCode),
                        csvEscape(item.itemName),
                        CalcUtils.formatMoneyPlain(item.price),
                        csvEscape(item.unit.ifBlank { "PCS" })
                    ).joinToString(",")
                )
            }
        }
        file.writeText(content, Charsets.UTF_8)
        return file
    }

    fun csvEscape(value: String): String {
        val needsQuote = value.contains(',') || value.contains('"') || value.contains('\n') || value.contains('\r')
        return if (needsQuote) "\"${value.replace("\"", "\"\"")}\"" else value
    }

    private fun queryFileName(context: Context, uri: Uri): String {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) {
                val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) return c.getString(idx) ?: ""
            }
        }
        return uri.lastPathSegment ?: ""
    }
}
