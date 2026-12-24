package com.example.util

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.os.Build
import android.os.CancellationSignal
import android.os.Environment
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import android.provider.MediaStore
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.example.R
import com.example.data.model.SCHOOL_ADDRESS_HI
import com.example.data.model.SCHOOL_FULL_NAME_EN
import com.example.data.model.SCHOOL_FULL_NAME_HI
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class BusPdfExportMode(val labelHi: String, val labelEn: String) {
    ACTIVE_FILTERED_VIEW("वर्तमान फ़िल्टर व्यू (Current View)", "Current View"),
    SINGLE_ROUTE("एकल बस रूट (Single Route)", "Single Route"),
    ALL_ROUTES_PAGE_BREAK("सभी बस रूट (प्रत्येक रूट नया पृष्ठ)", "All Routes (Page Break / Route)"),
    SINGLE_CLASS("एकल कक्षा (Single Class)", "Single Class"),
    ALL_CLASSES("सभी कक्षाएं (All Classes)", "All Classes")
}

data class BusPdfExportRequest(
    val schoolName: String,
    val schoolAddress: String = SCHOOL_ADDRESS_HI,
    val generatedByName: String,
    val generatedByRole: String,
    val dateIso: String,
    val mode: BusPdfExportMode,
    val activeTab: BusReportViewTab,
    val snapshot: BusReportSnapshot,
    val showFullMobileNumbers: Boolean,
    val targetRouteNo: String? = null,
    val targetClassName: String? = null,
    val targetSection: String? = null
)

object BusReportPdfExporter {

    private const val PAGE_WIDTH = 842 // A4 Landscape points
    private const val PAGE_HEIGHT = 595
    private const val MARGIN = 24f
    private const val CONTENT_WIDTH = PAGE_WIDTH - MARGIN * 2 // 794f
    private const val FOOTER_RESERVED = 42f
    private const val MAX_Y = PAGE_HEIGHT - MARGIN - FOOTER_RESERVED

    private sealed interface PdfSectionBlock {
        data class RouteSection(
            val group: BusRouteGroupSummary,
            val forceNewPageBefore: Boolean
        ) : PdfSectionBlock

        data class ClassSection(
            val group: BusClassGroupSummary,
            val forceNewPageBefore: Boolean
        ) : PdfSectionBlock
    }

    private data class PreparedRow(
        val row: BusReportStudentRow,
        val layouts: List<StaticLayout>,
        val height: Float
    )

    private sealed interface PageElement {
        data object SchoolBanner : PageElement
        data class GroupHeader(
            val title: String,
            val metaLine1: String,
            val metaLine2: String,
            val height: Float
        ) : PageElement
        data object TableHeader : PageElement
        data class RowItem(val prepared: PreparedRow, val indexInGroup: Int) : PageElement
        data class EmptyNotice(val message: String) : PageElement
        data class TotalsAndSignatures(val totalCount: Int) : PageElement
    }

    fun buildSuggestedFileName(request: BusPdfExportRequest): String {
        val date = request.dateIso.ifBlank {
            SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        }
        val scopeSlug = when (request.mode) {
            BusPdfExportMode.SINGLE_ROUTE -> {
                val r = sanitizeSlug(request.targetRouteNo.orEmpty().ifBlank { "Route" })
                "Route-$r"
            }
            BusPdfExportMode.ALL_ROUTES_PAGE_BREAK -> "All-Routes"
            BusPdfExportMode.SINGLE_CLASS -> {
                val cls = sanitizeSlug(request.targetClassName.orEmpty().ifBlank { "Class" })
                val sec = request.targetSection?.takeIf { it.isNotBlank() && it != "ALL" }
                    ?.let { sanitizeSlug(it) }
                    ?: ""
                if (sec.isNotBlank()) "Class-${cls}${sec}" else "Class-${cls}"
            }
            BusPdfExportMode.ALL_CLASSES -> "All-Classes"
            BusPdfExportMode.ACTIVE_FILTERED_VIEW -> {
                if (request.activeTab == BusReportViewTab.ROUTE_WISE) "Route-Wise" else "Class-Wise"
            }
        }
        return "Sandipani_Bus_Report_${scopeSlug}_${date}.pdf"
    }

    fun generatePdf(
        context: Context,
        request: BusPdfExportRequest
    ): Result<ExportedArtifact> = runCatching {
        val sections = resolveSections(request)
        val generatedTimestamp = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US).format(Date())
        val isRouteMode = request.mode == BusPdfExportMode.SINGLE_ROUTE ||
            request.mode == BusPdfExportMode.ALL_ROUTES_PAGE_BREAK ||
            (request.mode == BusPdfExportMode.ACTIVE_FILTERED_VIEW && request.activeTab == BusReportViewTab.ROUTE_WISE)

        // Paints
        val primaryPaint = Paint().apply { color = Color.rgb(25, 55, 125); isAntiAlias = true }
        val accentPaint = Paint().apply { color = Color.rgb(217, 119, 6); isAntiAlias = true }
        val subBannerBgPaint = Paint().apply { color = Color.rgb(238, 244, 255); isAntiAlias = true }
        val altRowPaint = Paint().apply { color = Color.rgb(248, 250, 252); isAntiAlias = true }
        val borderPaint = Paint().apply {
            color = Color.rgb(203, 213, 225)
            style = Paint.Style.STROKE
            strokeWidth = 0.7f
        }
        val titlePaint = TextPaint().apply {
            color = Color.WHITE
            textSize = 13.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val subTitlePaint = TextPaint().apply {
            color = Color.rgb(254, 243, 199)
            textSize = 9.2f
            isAntiAlias = true
        }
        val groupTitlePaint = TextPaint().apply {
            color = Color.rgb(25, 55, 125)
            textSize = 10f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val groupMetaPaint = TextPaint().apply {
            color = Color.rgb(51, 65, 85)
            textSize = 8.4f
            isAntiAlias = true
        }
        val colHeaderPaint = TextPaint().apply {
            color = Color.WHITE
            textSize = 8.4f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val cellPaint = TextPaint().apply {
            color = Color.rgb(17, 24, 39)
            textSize = 8.3f
            isAntiAlias = true
        }
        val boldCellPaint = TextPaint().apply {
            color = Color.rgb(17, 24, 39)
            textSize = 8.3f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val footerPaint = TextPaint().apply {
            color = Color.rgb(71, 85, 105)
            textSize = 7.8f
            isAntiAlias = true
        }

        // Columns (total = CONTENT_WIDTH = 794f)
        // S.No | Student Name | Father Name | Class-Sec | Bus / Route | Stop / Pickup | Mobile | Scholar No
        val colWidths = floatArrayOf(34f, 136f, 126f, 66f, 130f, 130f, 94f, 78f)
        val colHeaders = listOf(
            "क्र.\nS.No",
            "विद्यार्थी नाम\nStudent Name",
            "पिता/अभिभावक\nFather Name",
            "कक्षा-सेक्शन\nClass-Sec",
            "बस / रूट\nBus & Route",
            "स्टॉप / पिकअप\nPickup Stop",
            if (request.showFullMobileNumbers) "मोबाइल नं.\nMobile" else "मोबाइल (Masked)\nMobile",
            "प्रवेश / रोल\nScholar No"
        )
        val tableHeaderH = 26f

        fun prepareRow(row: BusReportStudentRow): PreparedRow {
            val values = listOf(
                row.serialNo.toString(),
                row.studentName,
                row.fatherName,
                row.classSectionLabel,
                row.busAndRouteLabel,
                row.pickupStop,
                row.displayMobile(request.showFullMobileNumbers),
                row.scholarNo
            )
            var maxH = 14f
            val layouts = values.mapIndexed { idx, txt ->
                val p = if (idx == 1) boldCellPaint else cellPaint
                val availW = (colWidths[idx] - 8f).toInt().coerceAtLeast(16)
                val sl = buildStaticLayout(txt, p, availW)
                if (sl.height > maxH) maxH = sl.height.toFloat()
                sl
            }
            return PreparedRow(row = row, layouts = layouts, height = (maxH + 9f).coerceAtLeast(20f))
        }

        // Virtual pagination so we know exact totalPages BEFORE rendering Canvas (guarantees "Page X of Y")
        val pages = mutableListOf<MutableList<PageElement>>()
        fun newPage(): MutableList<PageElement> = mutableListOf<PageElement>().also { pages.add(it) }

        var curPage = newPage()
        var curY = MARGIN
        val schoolHeaderHeight = 68f
        curPage.add(PageElement.SchoolBanner)
        curY += schoolHeaderHeight

        val totalExportedStudents = sections.sumOf {
            when (it) {
                is PdfSectionBlock.RouteSection -> it.group.students.size
                is PdfSectionBlock.ClassSection -> it.group.students.size
            }
        }

        if (sections.isEmpty()) {
            curPage.add(PageElement.EmptyNotice("चयनित फ़िल्टर के अनुसार कोई बस विद्यार्थी रिकॉर्ड उपलब्ध नहीं है।"))
        } else {
            sections.forEachIndexed { secIdx, sec ->
                val forceBreak = when (sec) {
                    is PdfSectionBlock.RouteSection -> sec.forceNewPageBefore
                    is PdfSectionBlock.ClassSection -> sec.forceNewPageBefore
                }
                if (secIdx > 0 && forceBreak) {
                    curPage = newPage()
                    curY = MARGIN
                    curPage.add(PageElement.SchoolBanner)
                    curY += schoolHeaderHeight
                }

                val groupHeader: PageElement.GroupHeader
                val studentRows: List<BusReportStudentRow>
                when (sec) {
                    is PdfSectionBlock.RouteSection -> {
                        val g = sec.group
                        val driverTxt = if (g.driverName == "N/A") "चालक: N/A"
                        else "चालक (Driver): ${g.driverName}${if (g.driverMobile.isNotBlank()) " (${g.driverMobile})" else ""}"
                        val condTxt = if (g.conductorName == "N/A") "कंडक्टर: N/A"
                        else "कंडक्टर (Conductor): ${g.conductorName}${if (g.conductorMobile.isNotBlank()) " (${g.conductorMobile})" else ""}"
                        val capTxt = if (g.seatCapacity > 0) "सीट क्षमता: ${g.students.size}/${g.seatCapacity}" else "कुल आवंटित: ${g.students.size}"
                        groupHeader = PageElement.GroupHeader(
                            title = g.headerTitle,
                            metaLine1 = "$driverTxt  •  $condTxt",
                            metaLine2 = "स्टॉप संख्या: ${g.stopCount}  •  $capTxt  •  प्रभारी: ${g.inchargeSummary}",
                            height = 46f
                        )
                        studentRows = g.students
                    }
                    is PdfSectionBlock.ClassSection -> {
                        val g = sec.group
                        groupHeader = PageElement.GroupHeader(
                            title = "कक्षा ${g.classSectionLabel} — बस परिवहन सूची",
                            metaLine1 = "कुल बस विद्यार्थी: ${g.totalStudents}",
                            metaLine2 = "प्रत्येक विद्यार्थी का आवंटित बस/रूट एवं स्टॉप विवरण",
                            height = 36f
                        )
                        studentRows = g.students
                    }
                }

                // Ensure group header + table header + at least 1 row fit cleanly without orphan header
                val minBlockH = groupHeader.height + tableHeaderH + 24f
                if (curY + minBlockH > MAX_Y) {
                    curPage = newPage()
                    curY = MARGIN
                }
                curPage.add(groupHeader)
                curY += groupHeader.height + 4f

                if (studentRows.isEmpty()) {
                    curPage.add(PageElement.EmptyNotice("इस समूह में कोई विद्यार्थी आवंटित नहीं है।"))
                    curY += 26f
                } else {
                    curPage.add(PageElement.TableHeader)
                    curY += tableHeaderH
                    studentRows.forEachIndexed { idx, row ->
                        val prepared = prepareRow(row)
                        if (curY + prepared.height > MAX_Y) {
                            curPage = newPage()
                            curY = MARGIN
                            curPage.add(
                                PageElement.GroupHeader(
                                    title = "${groupHeader.title} (जारी / Contd.)",
                                    metaLine1 = groupHeader.metaLine1,
                                    metaLine2 = "",
                                    height = 28f
                                )
                            )
                            curY += 32f
                            curPage.add(PageElement.TableHeader)
                            curY += tableHeaderH
                        }
                        curPage.add(PageElement.RowItem(prepared, idx))
                        curY += prepared.height
                    }
                    curY += 10f
                }
            }
        }

        // Signature + Total block at end
        val sigHeight = 56f
        if (curY + sigHeight > MAX_Y) {
            curPage = newPage()
            curY = MARGIN
        }
        curPage.add(PageElement.TotalsAndSignatures(totalExportedStudents))

        val totalPages = pages.size.coerceAtLeast(1)
        val logoBmp = runCatching {
            BitmapFactory.decodeResource(context.resources, R.drawable.img_school_logo)
        }.getOrNull()

        val pdf = PdfDocument()
        try {
            val scopeTitleHi = when {
                request.mode == BusPdfExportMode.SINGLE_ROUTE -> "बस रूट रिपोर्ट (${request.targetRouteNo.orEmpty()})"
                request.mode == BusPdfExportMode.ALL_ROUTES_PAGE_BREAK -> "समस्त बस रूटवार विद्यार्थी रिपोर्ट"
                request.mode == BusPdfExportMode.SINGLE_CLASS -> "कक्षावार बस रिपोर्ट (${request.targetClassName.orEmpty()} ${request.targetSection.orEmpty()})"
                request.mode == BusPdfExportMode.ALL_CLASSES -> "समस्त कक्षावार बस परिवहन रिपोर्ट"
                isRouteMode -> "स्कूल बस परिवहन रिपोर्ट — रूट-वार (Route-wise)"
                else -> "स्कूल बस परिवहन रिपोर्ट — कक्षा-वार (Class-wise)"
            }

            pages.forEachIndexed { pageIdx, elements ->
                val pageNum = pageIdx + 1
                val pdfPage = pdf.startPage(
                    PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNum).create()
                )
                val canvas = pdfPage.canvas
                var y = MARGIN

                elements.forEach { el ->
                    when (el) {
                        PageElement.SchoolBanner -> {
                            val bannerRect = RectF(MARGIN, y, PAGE_WIDTH - MARGIN, y + 58f)
                            canvas.drawRoundRect(bannerRect, 6f, 6f, primaryPaint)
                            canvas.drawRect(MARGIN, y + 54f, PAGE_WIDTH - MARGIN, y + 58f, accentPaint)

                            if (logoBmp != null) {
                                val circleP = Paint().apply { color = Color.WHITE; isAntiAlias = true }
                                canvas.drawCircle(MARGIN + 28f, y + 28f, 21f, circleP)
                                canvas.drawBitmap(
                                    logoBmp,
                                    null,
                                    RectF(MARGIN + 10f, y + 10f, MARGIN + 46f, y + 46f),
                                    null
                                )
                            }
                            val textStart = MARGIN + 60f
                            val textW = (CONTENT_WIDTH - 70f).toInt()
                            drawText(
                                canvas,
                                request.schoolName.ifBlank { SCHOOL_FULL_NAME_HI },
                                titlePaint,
                                textStart,
                                y + 6f,
                                textW,
                                Layout.Alignment.ALIGN_CENTER
                            )
                            drawText(
                                canvas,
                                "$SCHOOL_FULL_NAME_EN  •  $scopeTitleHi",
                                subTitlePaint,
                                textStart,
                                y + 25f,
                                textW,
                                Layout.Alignment.ALIGN_CENTER
                            )
                            val phoneStatus = if (request.showFullMobileNumbers) "Full Mobiles" else "Masked Privacy Mode"
                            drawText(
                                canvas,
                                "दिनांक: ${request.dateIso}  |  Generated: $generatedTimestamp  |  By: ${request.generatedByName} (${request.generatedByRole})  |  $phoneStatus",
                                subTitlePaint,
                                textStart,
                                y + 39f,
                                textW,
                                Layout.Alignment.ALIGN_CENTER
                            )
                            y += schoolHeaderHeight
                        }

                        is PageElement.GroupHeader -> {
                            val rect = RectF(MARGIN, y, PAGE_WIDTH - MARGIN, y + el.height)
                            canvas.drawRoundRect(rect, 5f, 5f, subBannerBgPaint)
                            canvas.drawRoundRect(rect, 5f, 5f, borderPaint)
                            drawText(canvas, el.title, groupTitlePaint, MARGIN + 8f, y + 4f, (CONTENT_WIDTH - 16f).toInt())
                            if (el.metaLine1.isNotBlank()) {
                                drawText(canvas, el.metaLine1, groupMetaPaint, MARGIN + 8f, y + 18f, (CONTENT_WIDTH - 16f).toInt())
                            }
                            if (el.metaLine2.isNotBlank()) {
                                drawText(canvas, el.metaLine2, groupMetaPaint, MARGIN + 8f, y + 31f, (CONTENT_WIDTH - 16f).toInt())
                            }
                            y += el.height + 4f
                        }

                        PageElement.TableHeader -> {
                            canvas.drawRect(MARGIN, y, PAGE_WIDTH - MARGIN, y + tableHeaderH, primaryPaint)
                            var x = MARGIN
                            colHeaders.forEachIndexed { colIdx, h ->
                                drawText(canvas, h, colHeaderPaint, x + 4f, y + 3f, (colWidths[colIdx] - 8f).toInt())
                                x += colWidths[colIdx]
                            }
                            y += tableHeaderH
                        }

                        is PageElement.RowItem -> {
                            val rowH = el.prepared.height
                            if (el.indexInGroup % 2 == 1) {
                                canvas.drawRect(MARGIN, y, PAGE_WIDTH - MARGIN, y + rowH, altRowPaint)
                            }
                            canvas.drawRect(MARGIN, y, PAGE_WIDTH - MARGIN, y + rowH, borderPaint)
                            var x = MARGIN
                            el.prepared.layouts.forEachIndexed { colIdx, layout ->
                                canvas.save()
                                canvas.translate(x + 4f, y + 4f)
                                layout.draw(canvas)
                                canvas.restore()
                                if (colIdx < colWidths.lastIndex) {
                                    canvas.drawLine(
                                        x + colWidths[colIdx],
                                        y,
                                        x + colWidths[colIdx],
                                        y + rowH,
                                        borderPaint
                                    )
                                }
                                x += colWidths[colIdx]
                            }
                            y += rowH
                        }

                        is PageElement.EmptyNotice -> {
                            val rect = RectF(MARGIN, y, PAGE_WIDTH - MARGIN, y + 24f)
                            canvas.drawRect(rect, altRowPaint)
                            canvas.drawRect(rect, borderPaint)
                            drawText(canvas, el.message, cellPaint, MARGIN + 8f, y + 6f, (CONTENT_WIDTH - 16f).toInt())
                            y += 26f
                        }

                        is PageElement.TotalsAndSignatures -> {
                            y += 6f
                            canvas.drawRect(MARGIN, y, PAGE_WIDTH - MARGIN, y + 20f, subBannerBgPaint)
                            canvas.drawRect(MARGIN, y, PAGE_WIDTH - MARGIN, y + 20f, borderPaint)
                            drawText(
                                canvas,
                                "कुल बस विद्यार्थी (Total Students): ${el.totalCount}   |   सक्रिय रूट: ${request.snapshot.kpis.totalActiveRoutes}",
                                groupTitlePaint,
                                MARGIN + 8f,
                                y + 4f,
                                (CONTENT_WIDTH - 16f).toInt()
                            )
                            y += 32f
                            drawText(
                                canvas,
                                "परिवहन प्रभारी हस्ताक्षर (Transport In-charge) ____________________",
                                boldCellPaint,
                                MARGIN + 8f,
                                y,
                                360
                            )
                            drawText(
                                canvas,
                                "प्राचार्य हस्ताक्षर (Principal Signature) ____________________",
                                boldCellPaint,
                                PAGE_WIDTH - MARGIN - 360f,
                                y,
                                352,
                                Layout.Alignment.ALIGN_OPPOSITE
                            )
                        }
                    }
                }

                // Footer with exact Page X of Y + On-Device stamp
                val footerY = PAGE_HEIGHT - MARGIN - 16f
                canvas.drawLine(MARGIN, footerY - 4f, PAGE_WIDTH - MARGIN, footerY - 4f, borderPaint)
                drawText(
                    canvas,
                    "100% On-Device Verified Bus Report • Total Students: $totalExportedStudents • ${request.schoolAddress}",
                    footerPaint,
                    MARGIN,
                    footerY,
                    580
                )
                drawText(
                    canvas,
                    "Page $pageNum of $totalPages",
                    boldCellPaint,
                    PAGE_WIDTH - MARGIN - 150f,
                    footerY,
                    150,
                    Layout.Alignment.ALIGN_OPPOSITE
                )

                pdf.finishPage(pdfPage)
            }

            val dir = File(context.cacheDir, "exports").apply { mkdirs() }
            val fileName = buildSuggestedFileName(request)
            val outFile = File(dir, fileName)
            outFile.outputStream().use { pdf.writeTo(it) }
            ExportedArtifact(file = outFile, mimeType = "application/pdf", displayName = fileName)
        } finally {
            logoBmp?.recycle()
            pdf.close()
        }
    }

    private fun resolveSections(request: BusPdfExportRequest): List<PdfSectionBlock> {
        val snap = request.snapshot
        return when (request.mode) {
            BusPdfExportMode.SINGLE_ROUTE -> {
                val targetKey = request.targetRouteNo?.trim().orEmpty()
                val matching = snap.routeGroups.filter { g ->
                    targetKey.isBlank() ||
                        g.routeNo.equals(targetKey, ignoreCase = true) ||
                        g.routeKey.equals(targetKey, ignoreCase = true)
                }
                val selected = if (matching.isNotEmpty()) matching else snap.routeGroups.take(1)
                selected.mapIndexed { idx, g -> PdfSectionBlock.RouteSection(g, forceNewPageBefore = idx > 0) }
            }

            BusPdfExportMode.ALL_ROUTES_PAGE_BREAK -> {
                snap.routeGroups.mapIndexed { idx, g ->
                    PdfSectionBlock.RouteSection(g, forceNewPageBefore = idx > 0)
                }
            }

            BusPdfExportMode.SINGLE_CLASS -> {
                val cls = request.targetClassName?.trim().orEmpty()
                val sec = request.targetSection?.trim().orEmpty()
                val matching = snap.classGroups.filter { g ->
                    (cls.isBlank() || cls == "ALL" || g.className.equals(cls, ignoreCase = true)) &&
                        (sec.isBlank() || sec == "ALL" || g.section.equals(sec, ignoreCase = true))
                }
                val selected = if (matching.isNotEmpty()) matching else snap.classGroups.take(1)
                selected.map { PdfSectionBlock.ClassSection(it, forceNewPageBefore = false) }
            }

            BusPdfExportMode.ALL_CLASSES -> {
                snap.classGroups.map { PdfSectionBlock.ClassSection(it, forceNewPageBefore = false) }
            }

            BusPdfExportMode.ACTIVE_FILTERED_VIEW -> {
                if (request.activeTab == BusReportViewTab.ROUTE_WISE) {
                    snap.routeGroups.map { PdfSectionBlock.RouteSection(it, forceNewPageBefore = false) }
                } else {
                    snap.classGroups.map { PdfSectionBlock.ClassSection(it, forceNewPageBefore = false) }
                }
            }
        }
    }

    fun renderPreviewPageBitmap(
        file: File,
        pageIndex: Int,
        targetWidthPx: Int = 1440
    ): Result<Pair<Int, Bitmap>> = runCatching {
        ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
            PdfRenderer(pfd).use { renderer ->
                val total = renderer.pageCount
                require(total > 0) { "PDF में कोई पृष्ठ उपलब्ध नहीं है।" }
                val safeIdx = pageIndex.coerceIn(0, total - 1)
                renderer.openPage(safeIdx).use { page ->
                    val w = targetWidthPx.coerceAtLeast(600)
                    val h = ((w.toFloat() / page.width.coerceAtLeast(1)) * page.height.coerceAtLeast(1))
                        .toInt()
                        .coerceAtLeast(360)
                    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                    Canvas(bmp).drawColor(Color.WHITE)
                    page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    total to bmp
                }
            }
        }
    }

    /**
     * Zero-permission Downloads export using Android MediaStore on API 29+,
     * or app external files/Downloads fallback on older APIs.
     */
    fun savePdfToDeviceDownloads(
        context: Context,
        artifact: ExportedArtifact
    ): Result<String> = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = context.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, artifact.displayName)
                put(MediaStore.Downloads.MIME_TYPE, "application/pdf")
                put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/SandipaniReports")
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: error("Downloads फ़ोल्डर में फ़ाइल नहीं बन सकी।")
            resolver.openOutputStream(uri)?.use { out ->
                artifact.file.inputStream().use { input -> input.copyTo(out) }
            } ?: error("PDF लिखने में त्रुटि।")
            values.clear()
            values.put(MediaStore.Downloads.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            "Downloads/SandipaniReports/${artifact.displayName}"
        } else {
            val outDir = File(context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.filesDir, "SandipaniReports")
                .apply { mkdirs() }
            val dest = File(outDir, artifact.displayName)
            artifact.file.copyTo(dest, overwrite = true)
            dest.absolutePath
        }
    }

    fun printPdfArtifact(context: Context, artifact: ExportedArtifact, jobName: String): Result<Unit> = runCatching {
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager
            ?: error("Android Print सेवा इस डिवाइस पर उपलब्ध नहीं है।")
        val adapter = object : PrintDocumentAdapter() {
            override fun onLayout(
                oldAttributes: PrintAttributes?,
                newAttributes: PrintAttributes,
                cancellationSignal: CancellationSignal?,
                callback: LayoutResultCallback,
                extras: android.os.Bundle?
            ) {
                if (cancellationSignal?.isCanceled == true) {
                    callback.onLayoutCancelled()
                    return
                }
                val info = PrintDocumentInfo.Builder(artifact.displayName)
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                    .setPageCount(PrintDocumentInfo.PAGE_COUNT_UNKNOWN)
                    .build()
                callback.onLayoutFinished(info, true)
            }

            override fun onWrite(
                pages: Array<out PageRange>?,
                destination: ParcelFileDescriptor,
                cancellationSignal: CancellationSignal?,
                callback: WriteResultCallback
            ) {
                try {
                    FileInputStream(artifact.file).use { input ->
                        FileOutputStream(destination.fileDescriptor).use { output ->
                            input.copyTo(output)
                        }
                    }
                    callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                } catch (e: Exception) {
                    callback.onWriteFailed(e.message)
                }
            }
        }
        val attrs = PrintAttributes.Builder()
            .setMediaSize(PrintAttributes.MediaSize.ISO_A4.asLandscape())
            .setMinMargins(PrintAttributes.Margins.NO_MARGINS)
            .build()
        printManager.print(jobName, adapter, attrs)
    }

    private fun sanitizeSlug(raw: String): String =
        raw.trim().replace(Regex("[^A-Za-z0-9._-]"), "_").trim('_').ifBlank { "All" }

    private fun buildStaticLayout(
        text: String,
        paint: TextPaint,
        widthPx: Int,
        alignment: Layout.Alignment = Layout.Alignment.ALIGN_NORMAL
    ): StaticLayout {
        return StaticLayout.Builder
            .obtain(text, 0, text.length, paint, widthPx.coerceAtLeast(10))
            .setAlignment(alignment)
            .setLineSpacing(0f, 1.05f)
            .setIncludePad(false)
            .build()
    }

    private fun drawText(
        canvas: Canvas,
        text: String,
        paint: TextPaint,
        x: Float,
        y: Float,
        widthPx: Int,
        alignment: Layout.Alignment = Layout.Alignment.ALIGN_NORMAL
    ) {
        val sl = buildStaticLayout(text, paint, widthPx, alignment)
        canvas.save()
        canvas.translate(x, y)
        sl.draw(canvas)
        canvas.restore()
    }
}
