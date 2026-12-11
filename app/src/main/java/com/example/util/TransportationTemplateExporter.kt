package com.example.util

import android.content.Context
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Generates ready-to-use Excel (.xlsx) and CSV sample templates for all 7 Transportation
 * datasets, plus downloadable validation/error reports after bulk import preview.
 */
object TransportationTemplateExporter {

    private fun exportsDir(context: Context): File =
        File(context.cacheDir, "exports").apply { mkdirs() }

    fun sampleRowsFor(dataset: TransportImportDatasetType): Pair<List<String>, List<List<String>>> =
        when (dataset) {
            TransportImportDatasetType.BUS_ROUTE_STAFF_MAPPING -> Pair(
                listOf(
                    "Route ID", "Route Name", "Bus Registration No", "Bus ID",
                    "Driver ID", "Driver Name", "Driver Mobile",
                    "Conductor ID", "Conductor Name", "Conductor Mobile",
                    "In-Charge Teacher", "In-Charge Mobile",
                    "Stops", "Effective From", "Effective To", "Active Status"
                ),
                listOf(
                    listOf(
                        "Route-01", "Shajapur - Maksi Road", "MP-42-P-1024", "BUS-01",
                        "DRV-101", "Ramesh Patidar", "9826011111",
                        "CND-201", "Suresh Verma", "9826022222",
                        "Sunita Sharma", "9826033333",
                        "AB Road, Tanki Chauraha, Maksi Tiraha", "2026-04-01", "2027-03-31", "Active"
                    ),
                    listOf(
                        "Route-02", "Shajapur - Berchha Road", "MP-42-P-1025", "BUS-02",
                        "DRV-102", "Mahesh Sharma", "9826044444",
                        "CND-202", "Dinesh Malviya", "9826055555",
                        "Rajesh Joshi", "9826066666",
                        "Bus Stand, Lalghati, Berchha", "2026-04-01", "2027-03-31", "Active"
                    )
                )
            )

            TransportImportDatasetType.BUS_MASTER -> Pair(
                listOf(
                    "Bus ID", "Bus Registration No", "Bus Name", "Bus Capacity", "Bus Type",
                    "Fitness Expiry", "Insurance Expiry", "Permit Expiry",
                    "GPS Tracking ID", "Route ID", "Active Status", "Remarks"
                ),
                listOf(
                    listOf(
                        "BUS-01", "MP-42-P-1024", "Sandipani Express 1", "48", "Non-AC School Bus",
                        "2027-03-31", "2027-02-28", "2028-03-31", "GPS-SVP-01", "Route-01", "Active", "Primary & Middle"
                    ),
                    listOf(
                        "BUS-02", "MP-42-P-1025", "Sandipani Express 2", "42", "Non-AC School Bus",
                        "2027-05-15", "2027-04-20", "2028-05-15", "GPS-SVP-02", "Route-02", "Active", "Berchha sector"
                    )
                )
            )

            TransportImportDatasetType.ROUTE_MASTER -> Pair(
                listOf(
                    "Route ID", "Route Name", "Route Description", "Starting Point", "Destination",
                    "Route Sequence", "Estimated Distance", "Estimated Travel Time", "Bus Registration No", "Active Status"
                ),
                listOf(
                    listOf(
                        "Route-01", "Shajapur - Maksi Road", "Main Highway Morning/Afternoon Route",
                        "Maksi Tiraha", "Sandipani Vidyalaya Shajapur",
                        "Maksi Tiraha, Tanki Chauraha, AB Road, School Gate", "18 km", "40 min", "MP-42-P-1024", "Active"
                    )
                )
            )

            TransportImportDatasetType.BUS_STOP_MASTER -> Pair(
                listOf(
                    "Stop ID", "Stop Name", "Stop Address", "Route ID",
                    "Stop Sequence", "Pickup Time", "Drop Time", "Remarks"
                ),
                listOf(
                    listOf("STP-01", "Maksi Tiraha", "Near Highway Petrol Pump", "Route-01", "1", "07:15 AM", "02:35 PM", "Main junction"),
                    listOf("STP-02", "Tanki Chauraha", "Water Tank Circle", "Route-01", "2", "07:25 AM", "02:25 PM", "Primary students"),
                    listOf("STP-03", "AB Road Crossing", "Opposite Bus Stand", "Route-01", "3", "07:35 AM", "02:15 PM", "Final stop before school")
                )
            )

            TransportImportDatasetType.DRIVER_DETAILS -> Pair(
                listOf(
                    "Driver ID", "Driver Name", "Mobile Number", "Address",
                    "Driving Licence No", "Licence Expiry", "Assigned Bus", "Assigned Route", "Active Status"
                ),
                listOf(
                    listOf(
                        "DRV-101", "Ramesh Patidar", "9826011111", "Mohan Barodia Road, Shajapur",
                        "MP42-20190012345", "2029-08-15", "MP-42-P-1024", "Route-01", "Active"
                    )
                )
            )

            TransportImportDatasetType.CONDUCTOR_DETAILS -> Pair(
                listOf(
                    "Conductor ID", "Conductor Name", "Mobile Number", "Address",
                    "Assigned Bus", "Assigned Route", "Active Status"
                ),
                listOf(
                    listOf(
                        "CND-201", "Suresh Verma", "9826022222", "Nai Sadak, Shajapur",
                        "MP-42-P-1024", "Route-01", "Active"
                    )
                )
            )

            TransportImportDatasetType.STUDENT_TRANSPORT_MAPPING -> Pair(
                listOf(
                    "Scholar No", "Student Name", "Class", "Section",
                    "Assigned Bus", "Assigned Route", "Assigned Stop", "Transport Status"
                ),
                listOf(
                    listOf("SCH-1001", "Aarav Sharma", "6", "A", "MP-42-P-1024", "Route-01", "Tanki Chauraha", "Using Transport"),
                    listOf("SCH-1002", "Ananya Verma", "7", "B", "MP-42-P-1025", "Route-02", "Lalghati", "Using Transport")
                )
            )
        }

    fun generateTemplateCsv(
        context: Context,
        dataset: TransportImportDatasetType
    ): Result<ExportedArtifact> = runCatching {
        val (headers, rows) = sampleRowsFor(dataset)
        val csv = buildCsvContent(headers, rows)
        val fileName = "SVP_${dataset.name}_Template.csv"
        val outFile = File(exportsDir(context), fileName)
        outFile.writeText(csv, Charsets.UTF_8)
        ExportedArtifact(outFile, "text/csv", fileName)
    }

    fun generateTemplateXlsx(
        context: Context,
        dataset: TransportImportDatasetType
    ): Result<ExportedArtifact> = runCatching {
        val (headers, rows) = sampleRowsFor(dataset)
        val bytes = buildSingleSheetXlsxBytes(dataset.shortBadge.take(28), headers, rows)
        val fileName = "SVP_${dataset.name}_Template.xlsx"
        val outFile = File(exportsDir(context), fileName)
        outFile.writeBytes(bytes)
        ExportedArtifact(
            outFile,
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
            fileName
        )
    }

    fun generateWarningsReportCsv(
        context: Context,
        dataset: TransportImportDatasetType,
        warnings: List<String>
    ): Result<ExportedArtifact> = runCatching {
        val headers = listOf("S.No", "Dataset", "Validation Warning / Skipped Reason")
        val rows = warnings.mapIndexed { idx, w -> listOf((idx + 1).toString(), dataset.englishLabel, w) }
        val fileName = "SVP_${dataset.name}_Warnings.csv"
        val outFile = File(exportsDir(context), fileName)
        outFile.writeText(buildCsvContent(headers, rows), Charsets.UTF_8)
        ExportedArtifact(outFile, "text/csv", fileName)
    }

    fun generateImportSummaryCsv(
        context: Context,
        fileNameImported: String,
        dataset: TransportImportDatasetType,
        actorName: String,
        timestampIst: String,
        routesCreated: Int,
        routesUpdated: Int,
        staffCreated: Int,
        staffUpdated: Int,
        studentsMapped: Int,
        skippedCount: Int,
        warnings: List<String>
    ): Result<ExportedArtifact> = runCatching {
        val headers = listOf("Field", "Value")
        val rows = buildList {
            add(listOf("Source File", fileNameImported))
            add(listOf("Dataset", "${dataset.hindiLabel} (${dataset.englishLabel})"))
            add(listOf("Imported By", actorName))
            add(listOf("Date & Time (IST)", timestampIst))
            add(listOf("Routes / Buses Created", routesCreated.toString()))
            add(listOf("Routes / Buses Updated", routesUpdated.toString()))
            add(listOf("Transport Staff Created", staffCreated.toString()))
            add(listOf("Transport Staff Updated", staffUpdated.toString()))
            add(listOf("Students Mapped", studentsMapped.toString()))
            add(listOf("Skipped / Rejected Rows", skippedCount.toString()))
            add(listOf("Total Warnings", warnings.size.toString()))
            warnings.forEachIndexed { i, w -> add(listOf("Warning #${i + 1}", w)) }
        }
        val fileName = "SVP_${dataset.name}_Import_Summary.csv"
        val outFile = File(exportsDir(context), fileName)
        outFile.writeText(buildCsvContent(headers, rows), Charsets.UTF_8)
        ExportedArtifact(outFile, "text/csv", fileName)
    }

    fun buildCsvContent(headers: List<String>, rows: List<List<String>>): String {
        val sb = StringBuilder("\uFEFF")
        sb.appendLine(headers.joinToString(",") { escapeCsv(it) })
        rows.forEach { row ->
            sb.appendLine(row.joinToString(",") { escapeCsv(it) })
        }
        return sb.toString()
    }

    fun buildSingleSheetXlsxBytes(
        sheetName: String,
        headers: List<String>,
        rows: List<List<String>>
    ): ByteArray {
        val safeSheetName = sheetName.replace(Regex("[\\\\/?*\\[\\]:]"), " ").trim().ifBlank { "Transport" }.take(30)
        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zos ->
            writeZipEntry(
                zos,
                "[Content_Types].xml",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
  <Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
  <Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>
</Types>"""
            )
            writeZipEntry(
                zos,
                "_rels/.rels",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
</Relationships>"""
            )
            writeZipEntry(
                zos,
                "xl/workbook.xml",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
  <sheets><sheet name="${xmlEscape(safeSheetName)}" sheetId="1" r:id="rId1"/></sheets>
</workbook>"""
            )
            writeZipEntry(
                zos,
                "xl/_rels/workbook.xml.rels",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
  <Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>
</Relationships>"""
            )
            writeZipEntry(
                zos,
                "xl/styles.xml",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
  <fonts count="2">
    <font><sz val="11"/><name val="Calibri"/></font>
    <font><b/><color rgb="FFFFFFFF"/><sz val="11"/><name val="Calibri"/></font>
  </fonts>
  <fills count="3">
    <fill><patternFill patternType="none"/></fill>
    <fill><patternFill patternType="gray125"/></fill>
    <fill><patternFill patternType="solid"><fgColor rgb="FF1D3983"/></patternFill></fill>
  </fills>
  <borders count="1"><border><left/><right/><top/><bottom/><diagonal/></border></borders>
  <cellStyleXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0"/></cellStyleXfs>
  <cellXfs count="2">
    <xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/>
    <xf numFmtId="0" fontId="1" fillId="2" borderId="0" xfId="0" applyFont="1" applyFill="1"/>
  </cellXfs>
</styleSheet>"""
            )
            val sheetXml = StringBuilder()
            sheetXml.append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
            sheetXml.append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><sheetData>""")
            sheetXml.append("""<row r="1">""")
            headers.forEachIndexed { colIdx, text ->
                val ref = "${excelColName(colIdx)}1"
                sheetXml.append("""<c r="$ref" t="inlineStr" s="1"><is><t>${xmlEscape(text)}</t></is></c>""")
            }
            sheetXml.append("</row>")
            rows.forEachIndexed { rowIdx, row ->
                val rNum = rowIdx + 2
                sheetXml.append("""<row r="$rNum">""")
                row.forEachIndexed { colIdx, value ->
                    val ref = "${excelColName(colIdx)}$rNum"
                    sheetXml.append("""<c r="$ref" t="inlineStr" s="0"><is><t>${xmlEscape(value)}</t></is></c>""")
                }
                sheetXml.append("</row>")
            }
            sheetXml.append("</sheetData></worksheet>")
            writeZipEntry(zos, "xl/worksheets/sheet1.xml", sheetXml.toString())
        }
        return baos.toByteArray()
    }

    private fun escapeCsv(raw: String): String {
        val cleaned = raw.replace("\r", " ").replace("\n", " ")
        return if (cleaned.contains(",") || cleaned.contains("\"")) {
            "\"${cleaned.replace("\"", "\"\"")}\""
        } else cleaned
    }

    private fun xmlEscape(raw: String): String = raw
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&apos;")

    private fun excelColName(index: Int): String {
        var n = index + 1
        val sb = StringBuilder()
        while (n > 0) {
            val rem = (n - 1) % 26
            sb.insert(0, ('A'.code + rem).toChar())
            n = (n - 1) / 26
        }
        return sb.toString()
    }

    private fun writeZipEntry(zos: ZipOutputStream, name: String, content: String) {
        zos.putNextEntry(ZipEntry(name))
        zos.write(content.toByteArray(Charsets.UTF_8))
        zos.closeEntry()
    }
}
