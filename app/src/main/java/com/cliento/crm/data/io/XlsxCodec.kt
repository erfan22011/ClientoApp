package com.cliento.crm.data.io

import org.w3c.dom.Element
import org.xml.sax.InputSource
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.io.StringReader
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import javax.xml.XMLConstants
import javax.xml.parsers.DocumentBuilder
import javax.xml.parsers.DocumentBuilderFactory

/**
 * Lightweight, zero-dependency OOXML (.xlsx) reader & writer.
 * - Safe against XXE (external entities/DTDs disabled).
 * - Safe against zip bombs (bounded entry size and row count).
 * - Protects exported cells against Excel formula injection.
 * - Works on Android and standard JVM unit tests.
 */
object XlsxCodec {

    private const val MAX_ENTRY_BYTES = 20 * 1024 * 1024 // 20 MB per XML entry
    private const val MAX_TOTAL_BYTES = 40 * 1024 * 1024 // 40 MB total uncompressed
    private const val MAX_ROWS = 50_000

    fun write(
        outputStream: OutputStream,
        headers: List<String>,
        rows: List<List<String>>,
        sheetName: String = "Customers",
        rightToLeft: Boolean = true
    ) {
        val safeSheetName = escapeXml(sheetName.take(31).ifBlank { "Sheet1" })
        ZipOutputStream(outputStream).use { zip ->
            writeEntry(zip, "[Content_Types].xml", contentTypesXml())
            writeEntry(zip, "_rels/.rels", rootRelsXml())
            writeEntry(zip, "xl/workbook.xml", workbookXml(safeSheetName))
            writeEntry(zip, "xl/_rels/workbook.xml.rels", workbookRelsXml())
            writeEntry(zip, "xl/styles.xml", stylesXml())
            writeEntry(zip, "xl/worksheets/sheet1.xml", sheetXml(headers, rows, rightToLeft))
        }
    }

    /**
     * Reads the first worksheet from an `.xlsx` input stream (or UTF-8 `.csv` fallback)
     * as rows of strings.
     */
    fun read(inputStream: InputStream): List<List<String>> {
        val allBytes = readBounded(inputStream, MAX_TOTAL_BYTES)
        if (allBytes.isEmpty()) {
            throw IllegalArgumentException("File is empty.")
        }

        // Detect ZIP/OOXML magic header (PK\x03\x04). If absent, treat as UTF-8 CSV.
        val isZip = allBytes.size >= 4 &&
            allBytes[0] == 0x50.toByte() &&
            allBytes[1] == 0x4B.toByte() &&
            allBytes[2] == 0x03.toByte() &&
            allBytes[3] == 0x04.toByte()
        if (!isZip) {
            return parseCsv(allBytes)
        }

        var sharedStringsBytes: ByteArray? = null
        var sheetBytes: ByteArray? = null
        var fallbackSheetName: String? = null
        var totalBytes = 0L

        ZipInputStream(allBytes.inputStream()).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                val name = entry.name.replace('\\', '/')
                if (!entry.isDirectory) {
                    val isSharedStrings = name.equals("xl/sharedStrings.xml", ignoreCase = true)
                    val isPrimarySheet = name.equals("xl/worksheets/sheet1.xml", ignoreCase = true)
                    val isAnySheet = name.startsWith("xl/worksheets/", ignoreCase = true) &&
                        name.endsWith(".xml", ignoreCase = true)

                    if (isSharedStrings || isPrimarySheet || (isAnySheet && sheetBytes == null)) {
                        val bytes = readBounded(zip, MAX_ENTRY_BYTES)
                        totalBytes += bytes.size
                        if (totalBytes > MAX_TOTAL_BYTES) {
                            throw IllegalArgumentException("Excel file exceeds maximum allowed uncompressed size.")
                        }
                        when {
                            isSharedStrings -> sharedStringsBytes = bytes
                            isPrimarySheet -> {
                                sheetBytes = bytes
                                fallbackSheetName = name
                            }
                            isAnySheet && (fallbackSheetName == null || name < fallbackSheetName!!) -> {
                                sheetBytes = bytes
                                fallbackSheetName = name
                            }
                        }
                    }
                }
                zip.closeEntry()
            }
        }

        val targetSheet = sheetBytes
            ?: throw IllegalArgumentException("Invalid .xlsx file: no worksheet found.")

        val sharedStrings = sharedStringsBytes?.let { parseSharedStrings(it) } ?: emptyList()
        return parseSheet(targetSheet, sharedStrings)
    }

    private fun readBounded(input: InputStream, maxBytes: Int): ByteArray {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        var total = 0
        while (true) {
            val read = input.read(buffer)
            if (read == -1) break
            total += read
            if (total > maxBytes) {
                throw IllegalArgumentException("Excel entry exceeds safe size limit.")
            }
            out.write(buffer, 0, read)
        }
        return out.toByteArray()
    }

    private fun newSecureDocumentBuilder(): DocumentBuilder {
        val factory = DocumentBuilderFactory.newInstance().apply {
            isNamespaceAware = false
            // On Android's bundled Expat/Harmony XML parser, isXIncludeAware and certain
            // Xerces features throw UnsupportedOperationException ("Unknown version 0.0").
            runCatching { isExpandEntityReferences = false }
            runCatching { isXIncludeAware = false }
            runCatching { setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true) }
            runCatching { setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
            runCatching { setFeature("http://xml.org/sax/features/external-general-entities", false) }
            runCatching { setFeature("http://xml.org/sax/features/external-parameter-entities", false) }
            runCatching { setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false) }
        }
        return factory.newDocumentBuilder().apply {
            // Always block external entity resolution even if the platform parser ignores setFeature.
            setEntityResolver { _, _ -> InputSource(StringReader("")) }
        }
    }

    internal fun parseCsv(bytes: ByteArray): List<List<String>> {
        var text = String(bytes, Charsets.UTF_8)
        if (text.startsWith("\uFEFF")) {
            text = text.substring(1)
        }
        val rows = ArrayList<List<String>>()
        var currentRow = ArrayList<String>()
        val currentField = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < text.length) {
            val ch = text[i]
            when {
                inQuotes -> {
                    if (ch == '"') {
                        if (i + 1 < text.length && text[i + 1] == '"') {
                            currentField.append('"')
                            i++
                        } else {
                            inQuotes = false
                        }
                    } else {
                        currentField.append(ch)
                    }
                }
                ch == '"' -> inQuotes = true
                ch == ',' -> {
                    currentRow.add(currentField.toString())
                    currentField.setLength(0)
                }
                ch == '\r' -> {
                    currentRow.add(currentField.toString())
                    currentField.setLength(0)
                    if (currentRow.any { it.isNotBlank() }) rows.add(currentRow)
                    currentRow = ArrayList()
                    if (i + 1 < text.length && text[i + 1] == '\n') i++
                    if (rows.size >= MAX_ROWS) break
                }
                ch == '\n' -> {
                    currentRow.add(currentField.toString())
                    currentField.setLength(0)
                    if (currentRow.any { it.isNotBlank() }) rows.add(currentRow)
                    currentRow = ArrayList()
                    if (rows.size >= MAX_ROWS) break
                }
                else -> currentField.append(ch)
            }
            i++
        }
        if ((currentField.isNotEmpty() || currentRow.isNotEmpty()) && rows.size < MAX_ROWS) {
            currentRow.add(currentField.toString())
            if (currentRow.any { it.isNotBlank() }) rows.add(currentRow)
        }
        return rows
    }

    private fun parseSharedStrings(bytes: ByteArray): List<String> {
        val doc = newSecureDocumentBuilder().parse(bytes.inputStream())
        val siNodes = doc.getElementsByTagName("si")
        val result = ArrayList<String>(siNodes.length)
        for (i in 0 until siNodes.length) {
            val si = siNodes.item(i) as? Element ?: continue
            val sb = StringBuilder()
            val children = si.childNodes
            for (j in 0 until children.length) {
                val child = children.item(j) as? Element ?: continue
                when (child.tagName) {
                    "t" -> sb.append(child.textContent.orEmpty())
                    "r" -> {
                        val rChildren = child.getElementsByTagName("t")
                        for (k in 0 until rChildren.length) {
                            sb.append(rChildren.item(k).textContent.orEmpty())
                        }
                    }
                    // Intentionally skip <rPh> phonetic reading nodes
                }
            }
            result.add(sb.toString())
        }
        return result
    }

    private fun parseSheet(bytes: ByteArray, sharedStrings: List<String>): List<List<String>> {
        val doc = newSecureDocumentBuilder().parse(bytes.inputStream())
        val rowNodes = doc.getElementsByTagName("row")
        val rows = ArrayList<List<String>>()
        val limit = minOf(rowNodes.length, MAX_ROWS)

        for (i in 0 until limit) {
            val rowEl = rowNodes.item(i) as? Element ?: continue
            val cellNodes = rowEl.getElementsByTagName("c")
            if (cellNodes.length == 0) continue

            val rowValues = mutableMapOf<Int, String>()
            var maxCol = -1
            var sequentialCol = 0

            for (j in 0 until cellNodes.length) {
                val cell = cellNodes.item(j) as? Element ?: continue
                val ref = cell.getAttribute("r")
                val colIndex = if (ref.isNotBlank()) columnIndexFromRef(ref) else sequentialCol
                sequentialCol = colIndex + 1
                if (colIndex > maxCol) maxCol = colIndex

                val cellType = cell.getAttribute("t")
                val value = when (cellType) {
                    "s" -> {
                        val vText = childText(cell, "v")?.trim()
                        val idx = vText?.toIntOrNull()
                        if (idx != null && idx in sharedStrings.indices) sharedStrings[idx] else ""
                    }
                    "inlineStr" -> {
                        val isNodes = cell.getElementsByTagName("t")
                        val sb = StringBuilder()
                        for (k in 0 until isNodes.length) {
                            sb.append(isNodes.item(k).textContent.orEmpty())
                        }
                        sb.toString()
                    }
                    "b" -> if (childText(cell, "v")?.trim() == "1") "TRUE" else "FALSE"
                    else -> childText(cell, "v").orEmpty()
                }
                rowValues[colIndex] = value
            }

            if (maxCol >= 0) {
                val rowList = List(maxCol + 1) { col -> rowValues[col].orEmpty() }
                rows.add(rowList)
            }
        }

        return rows
    }

    private fun childText(parent: Element, tagName: String): String? {
        val nodes = parent.getElementsByTagName(tagName)
        return if (nodes.length > 0) nodes.item(0).textContent else null
    }

    internal fun columnIndexFromRef(ref: String): Int {
        var index = 0
        for (ch in ref) {
            if (ch in 'A'..'Z') {
                index = index * 26 + (ch - 'A' + 1)
            } else if (ch in 'a'..'z') {
                index = index * 26 + (ch - 'a' + 1)
            } else {
                break
            }
        }
        return (index - 1).coerceAtLeast(0)
    }

    internal fun columnLetter(colIndex: Int): String {
        var n = colIndex + 1
        val sb = StringBuilder()
        while (n > 0) {
            val rem = (n - 1) % 26
            sb.append(('A' + rem))
            n = (n - 1) / 26
        }
        return sb.reverse().toString()
    }

    internal fun sanitizeForExport(value: String): String {
        if (value.isEmpty()) return value
        val first = value[0]
        return if (first == '=' || first == '+' || first == '-' || first == '@' || first == '\t' || first == '\r' || first == '\n') {
            "'$value"
        } else {
            value
        }
    }

    internal fun escapeXml(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            when (ch) {
                '&' -> sb.append("&amp;")
                '<' -> sb.append("&lt;")
                '>' -> sb.append("&gt;")
                '"' -> sb.append("&quot;")
                '\'' -> sb.append("&apos;")
                '\t', '\n', '\r' -> sb.append(ch)
                else -> {
                    // Strip illegal XML 1.0 control characters
                    if (ch.code >= 0x20) sb.append(ch)
                }
            }
        }
        return sb.toString()
    }

    private fun writeEntry(zip: ZipOutputStream, path: String, content: String) {
        zip.putNextEntry(ZipEntry(path))
        zip.write(content.toByteArray(Charsets.UTF_8))
        zip.closeEntry()
    }

    private fun contentTypesXml(): String = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
    <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
    <Default Extension="xml" ContentType="application/xml"/>
    <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
    <Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
    <Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>
</Types>"""

    private fun rootRelsXml(): String = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
    <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
</Relationships>"""

    private fun workbookXml(sheetName: String): String = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
    <sheets>
        <sheet name="$sheetName" sheetId="1" r:id="rId1"/>
    </sheets>
</workbook>"""

    private fun workbookRelsXml(): String = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
    <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
    <Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>
</Relationships>"""

    private fun stylesXml(): String = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
    <fonts count="2">
        <font><sz val="11"/><name val="Calibri"/></font>
        <font><b/><sz val="11"/><color rgb="FFFFFFFF"/><name val="Calibri"/></font>
    </fonts>
    <fills count="3">
        <fill><patternFill patternType="none"/></fill>
        <fill><patternFill patternType="gray125"/></fill>
        <fill><patternFill patternType="solid"><fgColor rgb="FF0F4C81"/><bgColor indexed="64"/></patternFill></fill>
    </fills>
    <borders count="1">
        <border><left/><right/><top/><bottom/><diagonal/></border>
    </borders>
    <cellStyleXfs count="1">
        <xf numFmtId="0" fontId="0" fillId="0" borderId="0"/>
    </cellStyleXfs>
    <cellXfs count="2">
        <xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/>
        <xf numFmtId="0" fontId="1" fillId="2" borderId="0" xfId="0" applyFont="1" applyFill="1"/>
    </cellXfs>
</styleSheet>"""

    private fun sheetXml(headers: List<String>, rows: List<List<String>>, rightToLeft: Boolean): String {
        val sb = StringBuilder(4096)
        sb.append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        sb.append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">""")
        sb.append("""<sheetViews><sheetView workbookViewId="0" rightToLeft="${if (rightToLeft) "1" else "0"}"/></sheetViews>""")
        sb.append("<sheetData>")

        // Header row (style s="1")
        sb.append("""<row r="1">""")
        headers.forEachIndexed { colIndex, header ->
            val ref = "${columnLetter(colIndex)}1"
            val escaped = escapeXml(sanitizeForExport(header))
            sb.append("""<c r="$ref" s="1" t="inlineStr"><is><t xml:space="preserve">$escaped</t></is></c>""")
        }
        sb.append("</row>")

        // Data rows
        rows.forEachIndexed { rowIdx, row ->
            val r = rowIdx + 2
            sb.append("""<row r="$r">""")
            row.forEachIndexed { colIndex, value ->
                val ref = "${columnLetter(colIndex)}$r"
                val escaped = escapeXml(sanitizeForExport(value))
                sb.append("""<c r="$ref" t="inlineStr"><is><t xml:space="preserve">$escaped</t></is></c>""")
            }
            sb.append("</row>")
        }

        sb.append("</sheetData></worksheet>")
        return sb.toString()
    }
}
