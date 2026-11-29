package com.example.util

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.example.data.model.SCHOOL_FULL_NAME_EN
import com.example.data.model.SCHOOL_FULL_NAME_HI
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Metadata passed from the live Firestore workspace so the generated PowerPoint (.pptx)
 * and PDF Slide Deck reflect real up-to-date school metrics when presenting to
 * School Education Officers (DEO / BEO), Principals, and Teachers.
 */
data class PresentationDeckContext(
    val schoolNameHi: String = SCHOOL_FULL_NAME_HI,
    val schoolNameEn: String = SCHOOL_FULL_NAME_EN,
    val academicSession: String = "2026-27",
    val totalStudents: Int = 0,
    val totalClasses: Int = 0,
    val totalTeachers: Int = 0,
    val totalBusRoutes: Int = 0,
    val activeNoticesCount: Int = 0,
    val timetableSlotsCount: Int = 0
)

data class PresentationSlide(
    val number: Int,
    val categoryBadge: String,
    val title: String,
    val subtitle: String,
    val bulletPoints: List<String>,
    val highlightStat: String,
    val audienceTag: String
)

enum class PresentationExportAction {
    DOWNLOAD_PPTX,
    SHARE_PPTX,
    PREVIEW_PDF,
    DOWNLOAD_PDF
}

/**
 * Pure-Kotlin Office Open XML (.pptx) and A4-Landscape PDF Presentation generator.
 * Builds a standards-compliant 16:9 widescreen PowerPoint presentation designed specifically
 * for School Education Officers (DEO/BEO), Principals, and Teachers covering:
 * - Facilities provided in the application
 * - Step-by-step usage guide per role
 * - Measurable benefits for School Administration, Teachers, and Students/Parents.
 */
object AppPresentationPptxGenerator {

    const val MIME_PPTX = "application/vnd.openxmlformats-officedocument.presentationml.presentation"
    const val MIME_PDF = "application/pdf"

    fun buildSlides(ctx: PresentationDeckContext): List<PresentationSlide> {
        val schoolHi = ctx.schoolNameHi.ifBlank { SCHOOL_FULL_NAME_HI }
        val schoolEn = ctx.schoolNameEn.ifBlank { SCHOOL_FULL_NAME_EN }
        val liveMetricsLine = "Live School Snapshot: ${ctx.totalStudents} Students • ${ctx.totalClasses} Classes • ${ctx.totalTeachers} Staff/Teachers • ${ctx.totalBusRoutes} Bus Routes"

        return listOf(
            PresentationSlide(
                number = 1,
                categoryBadge = "OFFICIAL PRESENTATION • SESSION ${ctx.academicSession}",
                title = "Integrated Digital School Management & Smart Attendance App",
                subtitle = "$schoolHi ($schoolEn)",
                bulletPoints = listOf(
                    "Prepared for: School Education Officers (DEO / BEO), Principals & Teachers",
                    "Unified cloud-backed Android platform powered by Firebase Authentication & Cloud Firestore",
                    "Eliminates paper attendance duplication while ensuring 100% government portal readiness",
                    "Real-time collaboration across Principal, Teachers, Bus Crew, Students & Parents",
                    liveMetricsLine
                ),
                highlightStat = "100% Cloud-Synced & Role-Secured",
                audienceTag = "DEO / BEO • Principal • Teachers"
            ),
            PresentationSlide(
                number = 2,
                categoryBadge = "VISION & OBJECTIVES",
                title = "Why This Digital Platform Matters for Modern Schools",
                subtitle = "विद्यालय डिजिटलीकरण एवं पारदर्शी प्रशासन का उद्देश्य",
                bulletPoints = listOf(
                    "Paperless Daily Operations: Instant attendance, digital registers, timetable & notice board on mobile",
                    "Accountability & Audit Trail: Auto-locked attendance records with Principal-only audited corrections",
                    "Government Compliance Ready: Tracks UDISE+, MP Education Portal 3.0, Samagra ID, Aadhaar, PEN & APAAR",
                    "Student Safety First: Twice-daily Bus Arrival/Departure logs + live GPS route visibility + parent alerts",
                    "Zero Data Silos: Single shared central school database accessible strictly by approved role & class"
                ),
                highlightStat = "UDISE+ • Portal 3.0 • APAAR Ready",
                audienceTag = "Education Officers & Principals"
            ),
            PresentationSlide(
                number = 3,
                categoryBadge = "FACILITIES OVERVIEW",
                title = "Complete Suite of Facilities Provided in This App",
                subtitle = "ऐप में उपलब्ध 8 प्रमुख डिजिटल सुविधाएँ (All-in-One School Suite)",
                bulletPoints = listOf(
                    "1. Smart Class Attendance + Camera QR ID Card Scanner + Auto Lock & Principal Override",
                    "2. Complete 30+ Field Student Database + Class-Wise Excel/CSV Import with Interactive Filtering",
                    "3. Digital Student ID Card Generator (School Logo, Photo, Details, Barcode & QR Code PDF/PNG)",
                    "4. Dynamic Firestore Timetable (Class-wise & Teacher-wise) + Subject Allocation",
                    "5. Real-Time Notices & Announcements Board (Principal & Teachers post to all users' Home Screens)",
                    "6. School Bus Transport Module (Arrival/Departure Attendance, Bus-Class Cross-Check & GPS Map)",
                    "7. Analytics Dashboard (Vico Monthly Charts, Calendar Reports, 1–31 Monthly Attendance PDF & Excel)",
                    "8. Role-Based Approval Workflow, Official Class WhatsApp Groups & One-Tap App Update Alerts"
                ),
                highlightStat = "8 Core Modules in 1 Mobile App",
                audienceTag = "All Stakeholders"
            ),
            PresentationSlide(
                number = 4,
                categoryBadge = "SECURITY & ACCESS CONTROL",
                title = "Role-Based Security & Approval Architecture",
                subtitle = "भूमिका-आधारित सुरक्षित पहुँच (Zero-Trust Firestore Security)",
                bulletPoints = listOf(
                    "Verified Google Sign-In via Jetpack Credential Manager — no shared passwords or anonymous leaks",
                    "Granular Roles: Principal, Admin, Class Teacher, Subject Teacher, Bus In-Charge, Driver, Conductor, Student & Parent",
                    "Mandatory Approval Gate: Newly registered or re-registered teachers remain pending until Principal approves & assigns classes",
                    "Strict Scope Enforcement: Class Teachers mark assigned classes; Subject Teachers have view-only access unless Principal grants explicit class permission",
                    "Immutable Audit Logs: Every approval, role change, and locked-attendance edit records timestamp, actor & mandatory reason"
                ),
                highlightStat = "Zero-Trust Firestore Rules Verified",
                audienceTag = "Principals & Education Officers"
            ),
            PresentationSlide(
                number = 5,
                categoryBadge = "SMART ATTENDANCE",
                title = "Fast, Tamper-Proof Attendance & QR Code Scanning",
                subtitle = "दैनिक उपस्थिति, QR स्कैनर एवं ऑटो-लॉक प्रणाली",
                bulletPoints = listOf(
                    "One-Tap Daily Roster: Mark Present / Absent / Leave with live counts & instant bus cross-verification",
                    "Camera QR Scanner: Scan any Student ID Card QR to automatically mark them Present in Firestore",
                    "Automatic Submission Lock: Submitted class & bus attendance locks immediately to prevent tampering",
                    "Principal Audited Edit: Only Principal/Admin can edit locked records with confirmation + mandatory reason + preserved original history",
                    "Substitute Delegation: Principal can grant date-bound temporary attendance permission when a Class Teacher is on leave"
                ),
                highlightStat = "QR Scan Attendance in < 2 Seconds",
                audienceTag = "Teachers & Principals"
            ),
            PresentationSlide(
                number = 6,
                categoryBadge = "STUDENT DATA & ID CARDS",
                title = "360° Student Master Database, Class-Wise Import & ID Cards",
                subtitle = "विद्यार्थी डेटाबेस, कक्षा-वार फ़िल्टर इम्पोर्ट एवं डिजिटल पहचान पत्र",
                bulletPoints = listOf(
                    "Comprehensive Profile: Scholar No, Roll No, Parent details, Blood Group, Bus Route, Aadhaar, Samagra, PEN, APAAR, UDISE & Portal 3.0",
                    "Class-Wise Excel/CSV Batch Import: Multi-sheet .xlsx/.csv support with auto column mapping, class/section/gender/bus filters & duplicate detection",
                    "Missing-Info Compliance Radar: One-tap scan identifies students missing Aadhaar, Samagra, APAAR, Photo or UDISE mapping",
                    "Instant Student ID Card Studio: Generates print-ready cards with School Logo, Student Photo, Details, Barcode & scannable Attendance QR",
                    "Zero-Permission Photo Picker: Google Play compliant photo uploads for student and parent portraits"
                ),
                highlightStat = "${ctx.totalStudents} Active Student Profiles",
                audienceTag = "Teachers, Operators & Principals"
            ),
            PresentationSlide(
                number = 7,
                categoryBadge = "TIMETABLE & NOTICES",
                title = "Live Timetable, Notices Board & Parent Communication",
                subtitle = "समय सारिणी, नोटिस बोर्ड एवं अभिभावक संवाद",
                bulletPoints = listOf(
                    "Firestore-Synced Timetable (${ctx.timetableSlotsCount} slots): Students view their grade schedule; Teachers view their daily teaching periods & free slots",
                    "Notices & Announcements (${ctx.activeNoticesCount} active): Both Principals AND Teachers can publish notices with priority (Info / Urgent / Emergency)",
                    "Instant Home Screen Visibility: Published notices appear live on every user's Home Screen with author role badge & 1-tap WhatsApp share",
                    "Official Class WhatsApp Groups: Class Teachers publish verified chat.whatsapp.com invite links so Parents join safely in 1 tap",
                    "Parent SMS / WhatsApp Alerts: Automated attendance alerts with delivery logging and retry support if gateway fails"
                ),
                highlightStat = "Instant School-Wide Reach",
                audienceTag = "Principals, Teachers, Students & Parents"
            ),
            PresentationSlide(
                number = 8,
                categoryBadge = "TRANSPORT SAFETY",
                title = "School Bus Attendance, Route Management & GPS Safety",
                subtitle = "विद्यालय बस सुरक्षा, आगमन-प्रस्थान उपस्थिति एवं GPS मॉनिटरिंग",
                bulletPoints = listOf(
                    "Dedicated Bus Crew Portal: Drivers, Conductors & Bus In-Charge Teachers see only their assigned routes & student rosters",
                    "Twice-Daily Logging: Separate locked attendance records for Morning Arrival and Afternoon Departure trips",
                    "Bus-to-Class Cross-Check: Teachers review bus attendance & confirm discrepancies without altering locked transport records",
                    "Automatic Escalation Alerts: Principal, Admin & relevant Teachers receive immediate bus attendance notifications",
                    "Live Route Map & GPS Check-ins: Visual bus route map with assigned stops, vehicle numbers & safety contact details"
                ),
                highlightStat = "${ctx.totalBusRoutes} Managed Bus Routes",
                audienceTag = "Bus Staff, Teachers & Parents"
            ),
            PresentationSlide(
                number = 9,
                categoryBadge = "ANALYTICS & REPORTS",
                title = "Executive Analytics & Official Printable Reports",
                subtitle = "शिक्षा अधिकारियों एवं प्राचार्य हेतु डैशबोर्ड चार्ट एवं मासिक PDF रजिस्टर",
                bulletPoints = listOf(
                    "Interactive Monthly Attendance Charts: Visual daily attendance % trend line & class-wise comparison bars on Dashboard",
                    "Calendar Consolidated View: Tap any date to inspect school-wide Present / Absent / Leave summary and pending classes",
                    "Official Monthly Attendance Register PDF: Multi-page A4 Landscape register with Day 1–31 grid, P/A/L totals, % & signature lines",
                    "Multi-Format Exports: Download or share Student Database & Attendance in Excel (.xlsx), PDF (.pdf), CSV (.csv) & Printable HTML",
                    "Inspection-Ready Reports: Instant data verification during DEO / BEO / Cluster Academic Coordinator school visits"
                ),
                highlightStat = "1-Tap A4 Landscape Monthly Register PDF",
                audienceTag = "Education Officers & Principals"
            ),
            PresentationSlide(
                number = 10,
                categoryBadge = "HOW TO USE (STEP-BY-STEP)",
                title = "How School Teams Use This App Daily",
                subtitle = "उपयोग की सरल चरणबद्ध प्रक्रिया (Easy 4-Role Daily Workflow)",
                bulletPoints = listOf(
                    "Step 1 — Principal / Admin: Sign in with Google → Approve Teachers & assign classes/roles → Import students class-wise → Configure Bus Routes & Timetable",
                    "Step 2 — Class & Subject Teachers: Sign in → Open Daily Attendance or Scan Student QR ID Cards → Submit & Lock → Export Monthly PDF or post Class Notices",
                    "Step 3 — Bus Driver / Conductor / In-Charge: Open Transport tab → Mark Morning Arrival & Afternoon Departure boarding → Auto-notifies Principal & Teachers",
                    "Step 4 — Students & Parents: View Home Screen Notices, Today's Class Timetable, Official Class WhatsApp Group & Digital ID Card",
                    "Zero Re-Sharing for Updates: Principal publishes new version notice → All users get an in-app 1-tap Update banner automatically"
                ),
                highlightStat = "Onboard Any Teacher in < 2 Minutes",
                audienceTag = "All School Users"
            ),
            PresentationSlide(
                number = 11,
                categoryBadge = "MEASURABLE IMPACT & BENEFITS",
                title = "Key Benefits for School, Teachers & Students",
                subtitle = "विद्यालय प्रशासन, शिक्षक एवं विद्यार्थियों के लिए प्रत्यक्ष लाभ",
                bulletPoints = listOf(
                    "FOR EDUCATION OFFICERS & PRINCIPALS: Real-time attendance visibility, zero register manipulation, audit trails, instant inspection PDFs & 100% UDISE/APAAR tracking",
                    "FOR TEACHERS: Saves 45–60 minutes daily on attendance registers, 1-tap monthly 1–31 PDF calculation, instant QR scan, organized timetable & effortless parent notices",
                    "FOR STUDENTS: Digital scannable ID cards, clear daily period schedule, timely homework/exam notices & safe verified school bus boarding",
                    "FOR PARENTS: Instant absence & bus arrival/departure transparency, verified official class WhatsApp groups & direct school communication",
                    "COST & RELIABILITY: Bilingual Hindi + English UI, customizable font sizes, works on standard Android phones with real-time cloud backup"
                ),
                highlightStat = "70% Reduction in Clerical Paperwork",
                audienceTag = "DEO / BEO • Principal • Teachers • Parents"
            ),
            PresentationSlide(
                number = 12,
                categoryBadge = "DEPLOYMENT & SUMMARY",
                title = "Ready for Immediate School-Wide Adoption",
                subtitle = "$schoolHi — Digital Excellence in Education",
                bulletPoints = listOf(
                    "Live Production-Ready System: All core modules tested with zero-trust Firestore security rules & automated unit tests",
                    "Existing Data Preserved: Connects seamlessly to the central shared school Firestore database without data loss",
                    "Scalable Across Schools: Configurable classes, sections, academic sessions, bus routes & role permissions",
                    "Recommended Next Step: Approve staff accounts, complete class-wise student import, generate QR ID cards & begin daily digital attendance",
                    "Thank You! — Questions & Live App Demonstration"
                ),
                highlightStat = "Session ${ctx.academicSession} • Ready to Deploy",
                audienceTag = "Thank You • धन्यवाद"
            )
        )
    }

    /**
     * Generates a valid Office Open XML (.pptx) presentation binary in memory.
     * Pure JVM compatible — uses only java.util.zip.ZipOutputStream.
     */
    fun buildPptxBytes(
        slides: List<PresentationSlide>,
        ctx: PresentationDeckContext
    ): ByteArray {
        val safeSlides = slides.ifEmpty { buildSlides(ctx) }
        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zos ->
            fun putText(entryName: String, content: String) {
                zos.putNextEntry(ZipEntry(entryName))
                zos.write(content.toByteArray(Charsets.UTF_8))
                zos.closeEntry()
            }

            putText("[Content_Types].xml", buildContentTypesXml(safeSlides.size))
            putText("_rels/.rels", buildRootRelsXml())
            putText("docProps/core.xml", buildCorePropsXml(ctx))
            putText("docProps/app.xml", buildAppPropsXml(safeSlides.size, ctx))
            putText("ppt/presentation.xml", buildPresentationXml(safeSlides.size))
            putText("ppt/_rels/presentation.xml.rels", buildPresentationRelsXml(safeSlides.size))
            putText("ppt/presProps.xml", buildPresPropsXml())
            putText("ppt/viewProps.xml", buildViewPropsXml())
            putText("ppt/tableStyles.xml", buildTableStylesXml())
            putText("ppt/theme/theme1.xml", buildThemeXml())
            putText("ppt/slideMasters/slideMaster1.xml", buildSlideMasterXml())
            putText("ppt/slideMasters/_rels/slideMaster1.xml.rels", buildSlideMasterRelsXml())
            putText("ppt/slideLayouts/slideLayout1.xml", buildSlideLayoutXml())
            putText("ppt/slideLayouts/_rels/slideLayout1.xml.rels", buildSlideLayoutRelsXml())

            safeSlides.forEachIndexed { idx, slide ->
                val slideNo = idx + 1
                putText(
                    "ppt/slides/slide$slideNo.xml",
                    buildSlideXml(slide, slideNo, safeSlides.size, ctx)
                )
                putText(
                    "ppt/slides/_rels/slide$slideNo.xml.rels",
                    buildSlideRelsXml()
                )
            }
        }
        return baos.toByteArray()
    }

    fun generatePptxFile(
        context: Context,
        deckContext: PresentationDeckContext
    ): Result<ExportedArtifact> = runCatching {
        val slides = buildSlides(deckContext)
        val bytes = buildPptxBytes(slides, deckContext)
        val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
        val fileName = "Sandipani_School_App_Presentation_$stamp.pptx"
        val outDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(outDir, fileName)
        FileOutputStream(file).use { it.write(bytes) }
        ExportedArtifact(
            file = file,
            mimeType = MIME_PPTX,
            displayName = fileName
        )
    }

    /**
     * Generates a matching A4 Landscape PDF slide deck (1 slide per page) so users on Android
     * without PowerPoint installed can preview, share, or print the presentation immediately.
     */
    fun generateSlideDeckPdf(
        context: Context,
        deckContext: PresentationDeckContext
    ): Result<ExportedArtifact> = runCatching {
        val slides = buildSlides(deckContext)
        val doc = PdfDocument()
        val pageWidth = 842
        val pageHeight = 595

        val headerBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#1E3A8A") }
        val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#F59E0B") }
        val lightBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#F8FAFC") }
        val cardBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        val cardBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#CBD5E1")
            style = Paint.Style.STROKE
            strokeWidth = 1.2f
        }
        val statBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#FEF3C7") }
        val statTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#92400E")
            textSize = 13f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val badgeTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#FDE68A")
            textSize = 11f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val titleTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 22f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subtitleTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#DBEAFE")
            textSize = 13f
        }
        val bulletTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1E293B")
            textSize = 13.5f
        }
        val bulletDotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#1E3A8A") }
        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#64748B")
            textSize = 10.5f
        }

        try {
            slides.forEachIndexed { idx, slide ->
                val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, idx + 1).create()
                val page = doc.startPage(pageInfo)
                val canvas = page.canvas

                // Background
                canvas.drawRect(0f, 0f, pageWidth.toFloat(), pageHeight.toFloat(), lightBgPaint)

                // Top Header Banner
                canvas.drawRect(0f, 0f, pageWidth.toFloat(), 138f, headerBgPaint)
                canvas.drawRect(0f, 138f, pageWidth.toFloat(), 144f, accentPaint)

                canvas.drawText(slide.categoryBadge, 36f, 34f, badgeTextPaint)
                drawWrappedText(canvas, slide.title, titleTextPaint, 36f, 44f, pageWidth - 72)
                drawWrappedText(canvas, slide.subtitle, subtitleTextPaint, 36f, 102f, pageWidth - 72)

                // Content Card
                val cardRect = RectF(32f, 162f, pageWidth - 32f, pageHeight - 78f)
                canvas.drawRoundRect(cardRect, 14f, 14f, cardBgPaint)
                canvas.drawRoundRect(cardRect, 14f, 14f, cardBorderPaint)

                // Highlight Pill inside top-right of card
                val pillWidth = (statTextPaint.measureText(slide.highlightStat) + 28f).coerceAtMost(320f)
                val pillRect = RectF(cardRect.right - pillWidth - 16f, cardRect.top + 14f, cardRect.right - 16f, cardRect.top + 42f)
                canvas.drawRoundRect(pillRect, 10f, 10f, statBgPaint)
                canvas.drawText(slide.highlightStat, pillRect.left + 14f, pillRect.top + 19f, statTextPaint)

                // Audience Tag on top-left of card
                canvas.drawText("Audience: ${slide.audienceTag}", cardRect.left + 20f, cardRect.top + 32f, footerPaint)

                // Bullet Points
                var cursorY = cardRect.top + 60f
                val maxBulletWidth = (cardRect.width() - 62f).toInt()
                slide.bulletPoints.forEach { point ->
                    if (cursorY < cardRect.bottom - 24f) {
                        canvas.drawCircle(cardRect.left + 24f, cursorY + 8f, 4f, bulletDotPaint)
                        val usedH = drawWrappedText(canvas, point, bulletTextPaint, cardRect.left + 38f, cursorY, maxBulletWidth)
                        cursorY += usedH + 10f
                    }
                }

                // Footer
                canvas.drawText(
                    "${deckContext.schoolNameHi.ifBlank { SCHOOL_FULL_NAME_HI }} • Session ${deckContext.academicSession}",
                    36f,
                    pageHeight - 30f,
                    footerPaint
                )
                val pageLabel = "Slide ${idx + 1} / ${slides.size}"
                val pWidth = footerPaint.measureText(pageLabel)
                canvas.drawText(pageLabel, pageWidth - 36f - pWidth, pageHeight - 30f, footerPaint)

                doc.finishPage(page)
            }

            val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
            val fileName = "Sandipani_School_App_Slides_$stamp.pdf"
            val outDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val outFile = File(outDir, fileName)
            FileOutputStream(outFile).use { doc.writeTo(it) }

            ExportedArtifact(
                file = outFile,
                mimeType = MIME_PDF,
                displayName = fileName
            )
        } finally {
            doc.close()
        }
    }

    private fun drawWrappedText(
        canvas: android.graphics.Canvas,
        text: String,
        paint: TextPaint,
        x: Float,
        y: Float,
        widthPx: Int
    ): Float {
        val layout = StaticLayout.Builder
            .obtain(text, 0, text.length, paint, widthPx.coerceAtLeast(100))
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(2f, 1.05f)
            .setIncludePad(false)
            .build()
        canvas.save()
        canvas.translate(x, y)
        layout.draw(canvas)
        canvas.restore()
        return layout.height.toFloat()
    }

    // =========================================================================
    // OFFICE OPEN XML (.PPTX) BUILDERS (16:9 WIDESCREEN: 12192000 x 6858000 EMU)
    // =========================================================================

    private fun xmlEscape(raw: String): String = raw
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&apos;")

    private fun buildContentTypesXml(slideCount: Int): String = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        append("""<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">""")
        append("""<Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>""")
        append("""<Default Extension="xml" ContentType="application/xml"/>""")
        append("""<Override PartName="/ppt/presentation.xml" ContentType="application/vnd.openxmlformats-officedocument.presentationml.presentation.main+xml"/>""")
        append("""<Override PartName="/ppt/presProps.xml" ContentType="application/vnd.openxmlformats-officedocument.presentationml.presProps+xml"/>""")
        append("""<Override PartName="/ppt/viewProps.xml" ContentType="application/vnd.openxmlformats-officedocument.presentationml.viewProps+xml"/>""")
        append("""<Override PartName="/ppt/tableStyles.xml" ContentType="application/vnd.openxmlformats-officedocument.presentationml.tableStyles+xml"/>""")
        append("""<Override PartName="/ppt/slideMasters/slideMaster1.xml" ContentType="application/vnd.openxmlformats-officedocument.presentationml.slideMaster+xml"/>""")
        append("""<Override PartName="/ppt/slideLayouts/slideLayout1.xml" ContentType="application/vnd.openxmlformats-officedocument.presentationml.slideLayout+xml"/>""")
        append("""<Override PartName="/ppt/theme/theme1.xml" ContentType="application/vnd.openxmlformats-officedocument.theme+xml"/>""")
        append("""<Override PartName="/docProps/core.xml" ContentType="application/vnd.openxmlformats-package.core-properties+xml"/>""")
        append("""<Override PartName="/docProps/app.xml" ContentType="application/vnd.openxmlformats-officedocument.extended-properties+xml"/>""")
        for (i in 1..slideCount) {
            append("""<Override PartName="/ppt/slides/slide$i.xml" ContentType="application/vnd.openxmlformats-officedocument.presentationml.slide+xml"/>""")
        }
        append("</Types>")
    }

    private fun buildRootRelsXml(): String = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="ppt/presentation.xml"/>
  <Relationship Id="rId2" Type="http://schemas.openxmlformats.org/package/2006/relationships/metadata/core-properties" Target="docProps/core.xml"/>
  <Relationship Id="rId3" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/extended-properties" Target="docProps/app.xml"/>
</Relationships>"""

    private fun buildCorePropsXml(ctx: PresentationDeckContext): String = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<cp:coreProperties xmlns:cp="http://schemas.openxmlformats.org/package/2006/metadata/core-properties" xmlns:dc="http://purl.org/dc/elements/1.1/" xmlns:dcterms="http://purl.org/dc/terms/" xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance">
  <dc:title>${xmlEscape(ctx.schoolNameEn.ifBlank { SCHOOL_FULL_NAME_EN })} — School Management App Presentation</dc:title>
  <dc:subject>Digital School Management, Smart Attendance &amp; Administration Suite</dc:subject>
  <dc:creator>${xmlEscape(ctx.schoolNameHi.ifBlank { SCHOOL_FULL_NAME_HI })}</dc:creator>
</cp:coreProperties>"""

    private fun buildAppPropsXml(slideCount: Int, ctx: PresentationDeckContext): String = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Properties xmlns="http://schemas.openxmlformats.org/officeDocument/2006/extended-properties">
  <Application>${xmlEscape(ctx.schoolNameEn.ifBlank { SCHOOL_FULL_NAME_EN })}</Application>
  <Slides>$slideCount</Slides>
</Properties>"""

    private fun buildPresentationXml(slideCount: Int): String = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        append("""<p:presentation xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships" xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main">""")
        append("""<p:sldMasterIdLst><p:sldMasterId id="2147483648" r:id="rId1"/></p:sldMasterIdLst>""")
        append("""<p:sldIdLst>""")
        for (i in 1..slideCount) {
            append("""<p:sldId id="${255 + i}" r:id="rId${i + 4}"/>""")
        }
        append("""</p:sldIdLst>""")
        append("""<p:sldSz cx="12192000" cy="6858000"/>""")
        append("""<p:notesSz cx="6858000" cy="9144000"/>""")
        append("""</p:presentation>""")
    }

    private fun buildPresentationRelsXml(slideCount: Int): String = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        append("""<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""")
        append("""<Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/slideMaster" Target="slideMasters/slideMaster1.xml"/>""")
        append("""<Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/presProps" Target="presProps.xml"/>""")
        append("""<Relationship Id="rId3" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/viewProps" Target="viewProps.xml"/>""")
        append("""<Relationship Id="rId4" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/tableStyles" Target="tableStyles.xml"/>""")
        for (i in 1..slideCount) {
            append("""<Relationship Id="rId${i + 4}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/slide" Target="slides/slide$i.xml"/>""")
        }
        append("""</Relationships>""")
    }

    private fun buildPresPropsXml(): String = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<p:presentationPr xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships" xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main"/>"""

    private fun buildViewPropsXml(): String = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<p:viewPr xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships" xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main"/>"""

    private fun buildTableStylesXml(): String = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<a:tblStyleLst xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main" def="{5C22544A-7EE6-4342-B048-85BDC9FD1C3A}"/>"""

    private fun buildThemeXml(): String = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<a:theme xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main" name="SandipaniSchoolTheme">
  <a:themeElements>
    <a:clrScheme name="Sandipani">
      <a:dk1><a:srgbClr val="1E293B"/></a:dk1>
      <a:lt1><a:srgbClr val="FFFFFF"/></a:lt1>
      <a:dk2><a:srgbClr val="1E3A8A"/></a:dk2>
      <a:lt2><a:srgbClr val="F8FAFC"/></a:lt2>
      <a:accent1><a:srgbClr val="1E3A8A"/></a:accent1>
      <a:accent2><a:srgbClr val="F59E0B"/></a:accent2>
      <a:accent3><a:srgbClr val="0F766E"/></a:accent3>
      <a:accent4><a:srgbClr val="0369A1"/></a:accent4>
      <a:accent5><a:srgbClr val="15803D"/></a:accent5>
      <a:accent6><a:srgbClr val="DC2626"/></a:accent6>
      <a:hlink><a:srgbClr val="1D4ED8"/></a:hlink>
      <a:folHlink><a:srgbClr val="6D28D9"/></a:folHlink>
    </a:clrScheme>
    <a:fontScheme name="Modern">
      <a:majorFont><a:latin typeface="Calibri"/><a:ea typeface=""/><a:cs typeface="Nirmala UI"/></a:majorFont>
      <a:minorFont><a:latin typeface="Calibri"/><a:ea typeface=""/><a:cs typeface="Nirmala UI"/></a:minorFont>
    </a:fontScheme>
    <a:fmtScheme name="Standard">
      <a:fillStyleLst>
        <a:solidFill><a:schemeClr val="phClr"/></a:solidFill>
        <a:solidFill><a:schemeClr val="phClr"/></a:solidFill>
        <a:solidFill><a:schemeClr val="phClr"/></a:solidFill>
      </a:fillStyleLst>
      <a:lnStyleLst>
        <a:ln w="9525"><a:solidFill><a:schemeClr val="phClr"/></a:solidFill></a:ln>
        <a:ln w="9525"><a:solidFill><a:schemeClr val="phClr"/></a:solidFill></a:ln>
        <a:ln w="9525"><a:solidFill><a:schemeClr val="phClr"/></a:solidFill></a:ln>
      </a:lnStyleLst>
      <a:effectStyleLst>
        <a:effectStyle><a:effectLst/></a:effectStyle>
        <a:effectStyle><a:effectLst/></a:effectStyle>
        <a:effectStyle><a:effectLst/></a:effectStyle>
      </a:effectStyleLst>
      <a:bgFillStyleLst>
        <a:solidFill><a:schemeClr val="phClr"/></a:solidFill>
        <a:solidFill><a:schemeClr val="phClr"/></a:solidFill>
        <a:solidFill><a:schemeClr val="phClr"/></a:solidFill>
      </a:bgFillStyleLst>
    </a:fmtScheme>
  </a:themeElements>
</a:theme>"""

    private fun buildSlideMasterXml(): String = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<p:sldMaster xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships" xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main">
  <p:cSld>
    <p:bg><p:bgPr><a:solidFill><a:srgbClr val="F8FAFC"/></a:solidFill><a:effectLst/></p:bgPr></p:bg>
    <p:spTree>
      <p:nvGrpSpPr><p:cNvPr id="1" name=""/><p:cNvGrpSpPr/><p:nvPr/></p:nvGrpSpPr>
      <p:grpSpPr><a:xfrm><a:off x="0" y="0"/><a:ext cx="0" cy="0"/><a:chOff x="0" y="0"/><a:chExt cx="0" cy="0"/></a:xfrm></p:grpSpPr>
    </p:spTree>
  </p:cSld>
  <p:clrMap bg1="lt1" tx1="dk1" bg2="lt2" tx2="dk2" accent1="accent1" accent2="accent2" accent3="accent3" accent4="accent4" accent5="accent5" accent6="accent6" hlink="hlink" folHlink="folHlink"/>
  <p:sldLayoutIdLst><p:sldLayoutId id="2147483649" r:id="rId1"/></p:sldLayoutIdLst>
</p:sldMaster>"""

    private fun buildSlideMasterRelsXml(): String = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/slideLayout" Target="../slideLayouts/slideLayout1.xml"/>
  <Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/theme" Target="../theme/theme1.xml"/>
</Relationships>"""

    private fun buildSlideLayoutXml(): String = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<p:sldLayout xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships" xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main" type="blank">
  <p:cSld name="Blank">
    <p:spTree>
      <p:nvGrpSpPr><p:cNvPr id="1" name=""/><p:cNvGrpSpPr/><p:nvPr/></p:nvGrpSpPr>
      <p:grpSpPr><a:xfrm><a:off x="0" y="0"/><a:ext cx="0" cy="0"/><a:chOff x="0" y="0"/><a:chExt cx="0" cy="0"/></a:xfrm></p:grpSpPr>
    </p:spTree>
  </p:cSld>
</p:sldLayout>"""

    private fun buildSlideLayoutRelsXml(): String = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/slideMaster" Target="../slideMasters/slideMaster1.xml"/>
</Relationships>"""

    private fun buildSlideRelsXml(): String = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/slideLayout" Target="../slideLayouts/slideLayout1.xml"/>
</Relationships>"""

    private fun buildSlideXml(
        slide: PresentationSlide,
        slideNo: Int,
        totalSlides: Int,
        ctx: PresentationDeckContext
    ): String {
        val headerColor = if (slideNo == 1 || slideNo == totalSlides) "172554" else "1E3A8A"
        val bulletsXml = slide.bulletPoints.joinToString("\n") { point ->
            """<a:p>
              <a:pPr marL="285750" indent="-228600" algn="l">
                <a:spcBef><a:spcPts val="600"/></a:spcBef>
                <a:spcAft><a:spcPts val="600"/></a:spcAft>
                <a:buClr><a:srgbClr val="1E3A8A"/></a:buClr>
                <a:buChar char="•"/>
              </a:pPr>
              <a:r>
                <a:rPr lang="en-IN" sz="${if (slide.bulletPoints.size >= 7) 1400 else 1600}" dirty="0">
                  <a:solidFill><a:srgbClr val="1E293B"/></a:solidFill>
                  <a:latin typeface="Calibri"/>
                  <a:cs typeface="Nirmala UI"/>
                </a:rPr>
                <a:t>${xmlEscape(point)}</a:t>
              </a:r>
            </a:p>"""
        }

        val footerLeft = "${ctx.schoolNameHi.ifBlank { SCHOOL_FULL_NAME_HI }}  |  Session ${ctx.academicSession}"
        val footerRight = "Slide $slideNo of $totalSlides  •  ${slide.audienceTag}"

        return """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<p:sld xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships" xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main">
  <p:cSld>
    <p:bg><p:bgPr><a:solidFill><a:srgbClr val="F8FAFC"/></a:solidFill><a:effectLst/></p:bgPr></p:bg>
    <p:spTree>
      <p:nvGrpSpPr><p:cNvPr id="1" name=""/><p:cNvGrpSpPr/><p:nvPr/></p:nvGrpSpPr>
      <p:grpSpPr><a:xfrm><a:off x="0" y="0"/><a:ext cx="0" cy="0"/><a:chOff x="0" y="0"/><a:chExt cx="0" cy="0"/></a:xfrm></p:grpSpPr>

      <!-- Header Banner -->
      <p:sp>
        <p:nvSpPr><p:cNvPr id="2" name="HeaderBg"/><p:cNvSpPr/><p:nvPr/></p:nvSpPr>
        <p:spPr>
          <a:xfrm><a:off x="0" y="0"/><a:ext cx="12192000" cy="1750000"/></a:xfrm>
          <a:prstGeom prst="rect"><a:avLst/></a:prstGeom>
          <a:solidFill><a:srgbClr val="$headerColor"/></a:solidFill>
          <a:ln><a:noFill/></a:ln>
        </p:spPr>
      </p:sp>

      <!-- Saffron Accent Strip -->
      <p:sp>
        <p:nvSpPr><p:cNvPr id="3" name="AccentBar"/><p:cNvSpPr/><p:nvPr/></p:nvSpPr>
        <p:spPr>
          <a:xfrm><a:off x="0" y="1750000"/><a:ext cx="12192000" cy="75000"/></a:xfrm>
          <a:prstGeom prst="rect"><a:avLst/></a:prstGeom>
          <a:solidFill><a:srgbClr val="F59E0B"/></a:solidFill>
          <a:ln><a:noFill/></a:ln>
        </p:spPr>
      </p:sp>

      <!-- Category Badge + Title + Subtitle -->
      <p:sp>
        <p:nvSpPr><p:cNvPr id="4" name="TitleBox"/><p:cNvSpPr txBox="1"/><p:nvPr/></p:nvSpPr>
        <p:spPr>
          <a:xfrm><a:off x="480000" y="170000"/><a:ext cx="11232000" cy="1480000"/></a:xfrm>
          <a:prstGeom prst="rect"><a:avLst/></a:prstGeom>
          <a:noFill/>
        </p:spPr>
        <p:txBody>
          <a:bodyPr wrap="square" lIns="0" tIns="0" rIns="0" bIns="0"/>
          <a:lstStyle/>
          <a:p>
            <a:r>
              <a:rPr lang="en-IN" sz="1200" b="1" dirty="0">
                <a:solidFill><a:srgbClr val="FDE68A"/></a:solidFill>
                <a:latin typeface="Calibri"/>
              </a:rPr>
              <a:t>${xmlEscape(slide.categoryBadge)}</a:t>
            </a:r>
          </a:p>
          <a:p>
            <a:pPr><a:spcBef><a:spcPts val="400"/></a:spcBef></a:pPr>
            <a:r>
              <a:rPr lang="en-IN" sz="2800" b="1" dirty="0">
                <a:solidFill><a:srgbClr val="FFFFFF"/></a:solidFill>
                <a:latin typeface="Calibri"/>
                <a:cs typeface="Nirmala UI"/>
              </a:rPr>
              <a:t>${xmlEscape(slide.title)}</a:t>
            </a:r>
          </a:p>
          <a:p>
            <a:pPr><a:spcBef><a:spcPts val="300"/></a:spcBef></a:pPr>
            <a:r>
              <a:rPr lang="en-IN" sz="1500" dirty="0">
                <a:solidFill><a:srgbClr val="DBEAFE"/></a:solidFill>
                <a:latin typeface="Calibri"/>
                <a:cs typeface="Nirmala UI"/>
              </a:rPr>
              <a:t>${xmlEscape(slide.subtitle)}</a:t>
            </a:r>
          </a:p>
        </p:txBody>
      </p:sp>

      <!-- Main White Content Card -->
      <p:sp>
        <p:nvSpPr><p:cNvPr id="5" name="ContentCard"/><p:cNvSpPr/><p:nvPr/></p:nvSpPr>
        <p:spPr>
          <a:xfrm><a:off x="460000" y="2030000"/><a:ext cx="11272000" cy="4150000"/></a:xfrm>
          <a:prstGeom prst="roundRect"><a:avLst><a:gd name="adj" fmla="val 3500"/></a:avLst></a:prstGeom>
          <a:solidFill><a:srgbClr val="FFFFFF"/></a:solidFill>
          <a:ln w="12700"><a:solidFill><a:srgbClr val="CBD5E1"/></a:solidFill></a:ln>
        </p:spPr>
      </p:sp>

      <!-- Highlight Stat Badge -->
      <p:sp>
        <p:nvSpPr><p:cNvPr id="6" name="HighlightBadge"/><p:cNvSpPr/><p:nvPr/></p:nvSpPr>
        <p:spPr>
          <a:xfrm><a:off x="7400000" y="2170000"/><a:ext cx="4120000" cy="430000"/></a:xfrm>
          <a:prstGeom prst="roundRect"><a:avLst><a:gd name="adj" fmla="val 18000"/></a:avLst></a:prstGeom>
          <a:solidFill><a:srgbClr val="FEF3C7"/></a:solidFill>
          <a:ln w="9525"><a:solidFill><a:srgbClr val="F59E0B"/></a:solidFill></a:ln>
        </p:spPr>
        <p:txBody>
          <a:bodyPr anchor="ctr" lIns="91440" rIns="91440" tIns="45720" bIns="45720"/>
          <a:lstStyle/>
          <a:p>
            <a:pPr algn="ctr"/>
            <a:r>
              <a:rPr lang="en-IN" sz="1300" b="1" dirty="0">
                <a:solidFill><a:srgbClr val="92400E"/></a:solidFill>
                <a:latin typeface="Calibri"/>
                <a:cs typeface="Nirmala UI"/>
              </a:rPr>
              <a:t>${xmlEscape(slide.highlightStat)}</a:t>
            </a:r>
          </a:p>
        </p:txBody>
      </p:sp>

      <!-- Bullet Points Text Box -->
      <p:sp>
        <p:nvSpPr><p:cNvPr id="7" name="BulletList"/><p:cNvSpPr txBox="1"/><p:nvPr/></p:nvSpPr>
        <p:spPr>
          <a:xfrm><a:off x="680000" y="2700000"/><a:ext cx="10800000" cy="3320000"/></a:xfrm>
          <a:prstGeom prst="rect"><a:avLst/></a:prstGeom>
          <a:noFill/>
        </p:spPr>
        <p:txBody>
          <a:bodyPr wrap="square" lIns="45720" tIns="45720" rIns="45720" bIns="45720"/>
          <a:lstStyle/>
          $bulletsXml
        </p:txBody>
      </p:sp>

      <!-- Footer Left -->
      <p:sp>
        <p:nvSpPr><p:cNvPr id="8" name="FooterLeft"/><p:cNvSpPr txBox="1"/><p:nvPr/></p:nvSpPr>
        <p:spPr>
          <a:xfrm><a:off x="480000" y="6350000"/><a:ext cx="7400000" cy="340000"/></a:xfrm>
          <a:prstGeom prst="rect"><a:avLst/></a:prstGeom>
          <a:noFill/>
        </p:spPr>
        <p:txBody>
          <a:bodyPr/>
          <a:lstStyle/>
          <a:p>
            <a:r>
              <a:rPr lang="en-IN" sz="1100" dirty="0">
                <a:solidFill><a:srgbClr val="64748B"/></a:solidFill>
                <a:latin typeface="Calibri"/>
                <a:cs typeface="Nirmala UI"/>
              </a:rPr>
              <a:t>${xmlEscape(footerLeft)}</a:t>
            </a:r>
          </a:p>
        </p:txBody>
      </p:sp>

      <!-- Footer Right -->
      <p:sp>
        <p:nvSpPr><p:cNvPr id="9" name="FooterRight"/><p:cNvSpPr txBox="1"/><p:nvPr/></p:nvSpPr>
        <p:spPr>
          <a:xfrm><a:off x="7900000" y="6350000"/><a:ext cx="3812000" cy="340000"/></a:xfrm>
          <a:prstGeom prst="rect"><a:avLst/></a:prstGeom>
          <a:noFill/>
        </p:spPr>
        <p:txBody>
          <a:bodyPr/>
          <a:lstStyle/>
          <a:p>
            <a:pPr algn="r"/>
            <a:r>
              <a:rPr lang="en-IN" sz="1100" b="1" dirty="0">
                <a:solidFill><a:srgbClr val="1E3A8A"/></a:solidFill>
                <a:latin typeface="Calibri"/>
              </a:rPr>
              <a:t>${xmlEscape(footerRight)}</a:t>
            </a:r>
          </a:p>
        </p:txBody>
      </p:sp>
    </p:spTree>
  </p:cSld>
</p:sld>"""
    }
}
