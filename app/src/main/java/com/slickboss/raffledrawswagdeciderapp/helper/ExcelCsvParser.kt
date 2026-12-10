package com.slickboss.raffledrawswagdeciderapp.helper

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Xml
import com.slickboss.raffledrawswagdeciderapp.model.ParsedTable
import org.xmlpull.v1.XmlPullParser
import java.io.BufferedReader
import java.io.InputStream
import java.io.InputStreamReader
import java.util.zip.ZipInputStream

object ExcelCsvParser {

    fun parseUri(context: Context, uri: Uri): ParsedTable {
        val fileName = getFileName(context, uri) ?: "imported_file"
        val lowercaseName = fileName.lowercase()

        return when {
            lowercaseName.endsWith(".xlsx") -> parseXlsx(context, uri, fileName)
            lowercaseName.endsWith(".csv") || lowercaseName.endsWith(".txt") -> parseCsv(context, uri, fileName)
            else -> {
                // Try XLSX first, if fails try CSV
                try {
                    parseXlsx(context, uri, fileName)
                } catch (e: Exception) {
                    try {
                        parseCsv(context, uri, fileName)
                    } catch (e2: Exception) {
                        throw IllegalArgumentException("Unsupported or corrupted file format. Please upload a valid .xlsx or .csv file.")
                    }
                }
            }
        }
    }

    private fun getFileName(context: Context, uri: Uri): String? {
        var name: String? = null
        try {
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (nameIndex != -1) {
                        name = cursor.getString(nameIndex)
                    }
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return name
    }

    private fun parseCsv(context: Context, uri: Uri, fileName: String): ParsedTable {
        val inputStream = context.contentResolver.openInputStream(uri)
            ?: throw IllegalArgumentException("Cannot open file stream.")

        val reader = BufferedReader(InputStreamReader(inputStream, Charsets.UTF_8))
        val rawLines = reader.readLines()
        reader.close()

        val parsedRows = mutableListOf<List<String>>()
        for (line in rawLines) {
            val trimmed = line.trim()
            if (trimmed.isEmpty()) continue
            val row = parseCsvLine(trimmed)
            if (row.any { it.isNotBlank() }) {
                parsedRows.add(row)
            }
        }

        if (parsedRows.isEmpty()) {
            throw IllegalArgumentException("The CSV file is empty.")
        }

        val firstRow = parsedRows[0]
        val headers = firstRow.mapIndexed { index, name ->
            name.ifBlank { "Column ${index + 1}" }
        }

        return ParsedTable(
            fileName = fileName,
            headers = headers,
            rows = parsedRows
        )
    }

    private fun parseCsvLine(line: String): List<String> {
        val tokens = mutableListOf<String>()
        val sb = StringBuilder()
        var inQuotes = false
        val delimiter = when {
            line.contains("\t") -> '\t'
            line.contains(";") -> ';'
            else -> ','
        }

        for (ch in line) {
            when (ch) {
                '"' -> inQuotes = !inQuotes
                delimiter -> {
                    if (inQuotes) {
                        sb.append(ch)
                    } else {
                        tokens.add(sb.toString().trim())
                        sb.clear()
                    }
                }
                else -> sb.append(ch)
            }
        }
        tokens.add(sb.toString().trim())
        return tokens
    }

    private fun parseXlsx(context: Context, uri: Uri, fileName: String): ParsedTable {
        val sharedStrings = mutableListOf<String>()
        var sheetBytes: ByteArray? = null

        // Step 1: Read ZIP entries (sharedStrings.xml & sheet1.xml)
        context.contentResolver.openInputStream(uri)?.use { stream ->
            ZipInputStream(stream).use { zip ->
                var entry = zip.nextEntry
                while (entry != null) {
                    val entryName = entry.name.lowercase()
                    if (entryName == "xl/sharedstrings.xml") {
                        sharedStrings.addAll(parseSharedStrings(zip))
                    } else if (sheetBytes == null && (entryName.startsWith("xl/worksheets/sheet") && entryName.endsWith(".xml"))) {
                        sheetBytes = zip.readBytes()
                    }
                    entry = zip.nextEntry
                }
            }
        }

        if (sheetBytes == null) {
            throw IllegalArgumentException("Could not read worksheet data from XLSX file.")
        }

        // Step 2: Parse sheet XML bytes
        val rows = parseSheetXml(sheetBytes!!, sharedStrings)
        if (rows.isEmpty()) {
            throw IllegalArgumentException("The Excel sheet contains no readable rows.")
        }

        val firstRow = rows[0]
        val headers = firstRow.mapIndexed { index, name ->
            name.ifBlank { "Column ${index + 1}" }
        }

        return ParsedTable(
            fileName = fileName,
            headers = headers,
            rows = rows
        )
    }

    private fun parseSharedStrings(stream: InputStream): List<String> {
        val strings = mutableListOf<String>()
        val parser = Xml.newPullParser()
        parser.setInput(stream, "UTF-8")

        var eventType = parser.eventType
        var currentText = StringBuilder()
        var inTextTag = false

        while (eventType != XmlPullParser.END_DOCUMENT) {
            when (eventType) {
                XmlPullParser.START_TAG -> {
                    if (parser.name == "t") {
                        inTextTag = true
                        currentText.clear()
                    }
                }
                XmlPullParser.TEXT -> {
                    if (inTextTag) {
                        currentText.append(parser.text)
                    }
                }
                XmlPullParser.END_TAG -> {
                    if (parser.name == "t") {
                        inTextTag = false
                        strings.add(currentText.toString())
                    }
                }
            }
            eventType = parser.next()
        }
        return strings
    }

    private fun parseSheetXml(bytes: ByteArray, sharedStrings: List<String>): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        val parser = Xml.newPullParser()
        parser.setInput(bytes.inputStream(), "UTF-8")

        var eventType = parser.eventType
        var currentRow = mutableListOf<String>()
        var cellType: String? = null
        var cellValue = StringBuilder()
        var inValue = false

        while (eventType != XmlPullParser.END_DOCUMENT) {
            when (eventType) {
                XmlPullParser.START_TAG -> {
                    val tagName = parser.name
                    if (tagName == "row") {
                        currentRow = mutableListOf()
                    } else if (tagName == "c") {
                        cellType = parser.getAttributeValue(null, "t")
                        cellValue.clear()
                    } else if (tagName == "v" || tagName == "t") {
                        inValue = true
                    }
                }
                XmlPullParser.TEXT -> {
                    if (inValue) {
                        cellValue.append(parser.text)
                    }
                }
                XmlPullParser.END_TAG -> {
                    val tagName = parser.name
                    if (tagName == "v" || tagName == "t") {
                        inValue = false
                    } else if (tagName == "c") {
                        val valStr = cellValue.toString().trim()
                        val textVal = if (cellType == "s" && valStr.isNotEmpty()) {
                            val index = valStr.toIntOrNull() ?: -1
                            if (index in sharedStrings.indices) sharedStrings[index] else valStr
                        } else {
                            valStr
                        }
                        currentRow.add(textVal)
                    } else if (tagName == "row") {
                        if (currentRow.any { it.isNotBlank() }) {
                            rows.add(currentRow)
                        }
                    }
                }
            }
            eventType = parser.next()
        }

        return rows
    }
}
