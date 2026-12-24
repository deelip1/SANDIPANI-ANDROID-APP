package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import com.example.R

/**
 * High-resolution (960 x 720) Android Canvas UI Screenshot Renderer for EVERY module in the
 * Sandipani Vidyalaya Smart School App.
 *
 * Ensures every single module slide in BOTH PowerPoint (.pptx), A4 Landscape PDF (.pdf),
 * and the In-App Presentation Studio displays an authentic, crisp, bilingual UI screenshot
 * matching the live Jetpack Compose screens and official SVBP Sandipani branding.
 */
object AppPresentationScreenshotRenderer {

    private const val WIDTH = 960
    private const val HEIGHT = 720

    const val KEY_MODULES_OVERVIEW = "MODULES_OVERVIEW"
    const val KEY_LOW_ATTENDANCE = "LOW_ATTENDANCE"
    const val KEY_ENROLLMENT_REPORTS = "ENROLLMENT_REPORTS"
    const val KEY_TEACHER_ALLOCATION_TIMETABLE = "TEACHER_ALLOCATION_TIMETABLE"
    const val KEY_PRATIBHA_PARV = "PRATIBHA_PARV"
    const val KEY_AI_PAPER_SCANNER = "AI_PAPER_SCANNER"
    const val KEY_COMPETENCY_HPC = "COMPETENCY_HPC"
    const val KEY_FLN_MODULE = "FLN_MODULE"
    const val KEY_LESSON_PLAN_AI = "LESSON_PLAN_AI"
    const val KEY_STAFF_ID_CARDS = "STAFF_ID_CARDS"
    const val KEY_BIRTHDAY_STUDIO = "BIRTHDAY_STUDIO"
    const val KEY_ACADEMIC_AI_CHAT = "ACADEMIC_AI_CHAT"
    const val KEY_REPORTS_CENTER = "REPORTS_CENTER"
    const val KEY_RBAC_SECURITY = "RBAC_SECURITY"
    const val KEY_MPBSE_EXAMS_9_12 = "MPBSE_EXAMS_9_12"
    const val KEY_DPI_PREBOARD_TIMETABLE = "DPI_PREBOARD_TIMETABLE"
    const val KEY_ADMIT_CARD_QR_GATE = "ADMIT_CARD_QR_GATE"
    const val KEY_THEMES_VICO_SUPER_ADMIN = "THEMES_VICO_SUPER_ADMIN"
    const val KEY_VICE_PRINCIPAL_NOTIFICATIONS_TESTLAB = "VICE_PRINCIPAL_NOTIFICATIONS_TESTLAB"
    const val KEY_PSYCHOMETRIC_COUNSELING_PTM = "PSYCHOMETRIC_COUNSELING_PTM"
    const val KEY_APP_ZOOM_OFFLINE_REPORTS = "APP_ZOOM_OFFLINE_REPORTS"
    const val KEY_ANTI_FRAUD_GOVERNANCE = "ANTI_FRAUD_GOVERNANCE"
    const val KEY_PRIVACY_DPDP_CHARTER = "PRIVACY_DPDP_CHARTER"
    const val KEY_SECURITY_VERIFICATION_MATRIX = "SECURITY_VERIFICATION_MATRIX"

    fun renderModuleScreenshot(
        context: Context,
        templateKey: String,
        accentHex: String
    ): Bitmap {
        val bmp = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val accent = parseHex(accentHex, Color.rgb(30, 58, 138))

        // Clean slate background + phone/tablet app chrome frame
        c.drawColor(Color.rgb(238, 242, 249))

        val frame = RectF(22f, 18f, WIDTH - 22f, HEIGHT - 18f)
        val whitePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(203, 213, 225)
            style = Paint.Style.STROKE
            strokeWidth = 3f
        }
        c.drawRoundRect(frame, 24f, 24f, whitePaint)
        c.drawRoundRect(frame, 24f, 24f, borderPaint)

        // Status bar + App Top Bar
        val topBar = RectF(frame.left, frame.top, frame.right, frame.top + 92f)
        val topPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent }
        c.drawRoundRect(topBar, 24f, 24f, topPaint)
        c.drawRect(frame.left, frame.top + 56f, frame.right, frame.top + 92f, topPaint)

        // Small official school emblem on top-left of app bar
        val logo = runCatching {
            BitmapFactory.decodeResource(context.resources, R.drawable.img_school_logo)
        }.getOrNull()
        if (logo != null) {
            val logoBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
            c.drawRoundRect(RectF(frame.left + 18f, frame.top + 16f, frame.left + 76f, frame.top + 74f), 12f, 12f, logoBg)
            c.drawBitmap(
                logo,
                Rect(0, 0, logo.width, logo.height),
                RectF(frame.left + 22f, frame.top + 20f, frame.left + 72f, frame.top + 70f),
                Paint(Paint.FILTER_BITMAP_FLAG)
            )
            if (!logo.isRecycled) logo.recycle()
        }

        val barTitle = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 26f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val barSub = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(226, 232, 240)
            textSize = 16f
        }

        val headerTitle = when (templateKey) {
            KEY_MODULES_OVERVIEW -> "सांदीपनि स्मार्ट स्कूल • 22-मॉड्यूल संपूर्ण इकोसिस्टम"
            KEY_LOW_ATTENDANCE -> "कम उपस्थिति निगरानी (<70%) व नोटिस हब"
            KEY_ENROLLMENT_REPORTS -> "कक्षा, सेक्शन व जेंडर नामांकन रिपोर्ट + विद्यार्थी ID"
            KEY_TEACHER_ALLOCATION_TIMETABLE -> "शिक्षक–विषय–कक्षा आवंटन व एनिमेटेड समय-सारणी"
            KEY_PRATIBHA_PARV -> "प्रतिभा पर्व 2026 • अर्धवार्षिक विश्लेषण (कक्षा 3–8)"
            KEY_AI_PAPER_SCANNER -> "AI प्रश्नपत्र फोटो स्कैनर (MP Board / NCERT)"
            KEY_COMPETENCY_HPC -> "विद्यार्थी दक्षता मूल्यांकन एवं समग्र प्रगति (HPC)"
            KEY_FLN_MODULE -> "AI-सक्षम FLN मॉड्यूल (कक्षा 1–5 • प्रपत्र H1–M3)"
            KEY_LESSON_PLAN_AI -> "AI दैनिक पाठ योजना निर्माता (शिक्षक डायरी • कक्षा 1–8)"
            KEY_STAFF_ID_CARDS -> "आधिकारिक शिक्षक, स्टाफ व विद्यार्थी ID कार्ड स्टूडियो"
            KEY_BIRTHDAY_STUDIO -> "जन्मदिन बधाई हब एवं ब्रांडेड पोस्टर स्टूडियो"
            KEY_ACADEMIC_AI_CHAT -> "शैक्षणिक हब, नोटिस बोर्ड एवं Gemini AI सहायक"
            KEY_REPORTS_CENTER -> "आधिकारिक रिपोर्ट्स, Vico ग्राफ एवं PDF / Excel एक्सपोर्ट"
            KEY_RBAC_SECURITY -> "सुपर एडमिन, डायनामिक RBAC मैट्रिक्स व सुरक्षा"
            KEY_MPBSE_EXAMS_9_12 -> "MPBSE कक्षा 9–12 संकाय, विभाजित अंक व अंकसूची हब"
            KEY_DPI_PREBOARD_TIMETABLE -> "DPI म.प्र. प्रीबोर्ड 2026–27 व एनिमेटेड डेटशीट"
            KEY_ADMIT_CARD_QR_GATE -> "प्रवेश पत्र (Admit Card) एवं कक्ष प्रवेश QR स्कैनर"
            KEY_THEMES_VICO_SUPER_ADMIN -> "5 आई-फ्रेंडली थीम, Vico चार्ट्स व Super Admin कंसोल"
            KEY_VICE_PRINCIPAL_NOTIFICATIONS_TESTLAB -> "उप-प्राचार्य विंग शासन, सूचना केंद्र व Test-Lab सुरक्षा"
            KEY_PSYCHOMETRIC_COUNSELING_PTM -> "मनोवैज्ञानिक परीक्षण, करियर काउंसलिंग व PTM ट्रैकर"
            KEY_APP_ZOOM_OFFLINE_REPORTS -> "संपूर्ण ऐप ज़ूम (85–150%), पिंच ज़ूम व ऑफ़लाइन सिंक"
            KEY_ANTI_FRAUD_GOVERNANCE -> "एंटी-फ्रॉड, SHA-256 वॉटरमार्क एवं अपरिवर्तनीय ऑडिट"
            KEY_PRIVACY_DPDP_CHARTER -> "AI प्राइवेसी शील्ड एवं DPDP Act 2023 चार्टर"
            KEY_SECURITY_VERIFICATION_MATRIX -> "App Check पेपर स्कैनर एवं सत्यापन मैट्रिक्स"
            else -> "सांदीपनि विद्यालय स्मार्ट ऐप"
        }
        val headerSub = when (templateKey) {
            KEY_MODULES_OVERVIEW -> "22 Core Modules • 85+ Sub-Modules • Psychometric • App Zoom • Offline Sync"
            KEY_LOW_ATTENDANCE -> "Low Attendance Analysis • Auto Categories • Parent Notice Escalation"
            KEY_ENROLLMENT_REPORTS -> "CSV Bulk Import • Gender/Section Analytics • School Logo + Address IDs"
            KEY_TEACHER_ALLOCATION_TIMETABLE -> "Multi-Subject Mapping • Zero Clash • Animated Live Timetable & Glow Badges"
            KEY_PRATIBHA_PARV -> "7-Tab Suite • 26-Q / 60-Mark Grid • LO & Sheet-2 Summary PDF"
            KEY_AI_PAPER_SCANNER -> "Camera Photo -> Gemini AI NCERT LO Extraction -> 1-Tap Auto-Fill"
            KEY_COMPETENCY_HPC -> "Classes 1–8 • Oral, Written, Reading, Listening, Practical & HPC PDF"
            KEY_FLN_MODULE -> "Original H1/M1/H2/M2/H3/M3 Formats • Not Assessed vs Level 0–4 • AI Plan"
            KEY_LESSON_PLAN_AI -> "MP Board / NCERT 40-Min Hindi Diary • Manual / PDF / Photo Input • PDF"
            KEY_STAFF_ID_CARDS -> "Full-Space Bold Typography • Photo • Official Logo • Full School Address"
            KEY_BIRTHDAY_STUDIO -> "Hindi & English Pre-Messages • Dismissible Alerts • Poster Maker"
            KEY_ACADEMIC_AI_CHAT -> "Homework • Timed Circulars • Gemini WhatsApp & Bus Route Guide"
            KEY_REPORTS_CENTER -> "Vico Trend & Grade Charts • Monthly 1–31 PDF • Super Admin 33-Slide PPTX"
            KEY_RBAC_SECURITY -> "Dynamic Role Matrix • User Overrides • Google Sign-In • App Check"
            KEY_MPBSE_EXAMS_9_12 -> "PCM/PCB/Commerce/Arts • Basic/Std Maths • Best-of-5 • CCLE/UMANG & A4 PDF"
            KEY_DPI_PREBOARD_TIMETABLE -> "Class 10 & 12 (परिशिष्ट-2) • 11:00–02:00 Glowing Shift • Gap Auto-Schedule"
            KEY_ADMIT_CARD_QR_GATE -> "Auto Roll/Room • 75% Hold Gate • CameraX + ML Kit Instant Entry Verify"
            KEY_THEMES_VICO_SUPER_ADMIN -> "5 Eye-Comfort Themes • Vico Performance Graphs • Super Admin 33-Slide PPTX"
            KEY_VICE_PRINCIPAL_NOTIFICATIONS_TESTLAB -> "Wing Scope Appointment • Full-Width Notification Center • Test Lab Bot Guard"
            KEY_PSYCHOMETRIC_COUNSELING_PTM -> "Aptitude & Interest Tests • Counseling Case Notes • PTM Records & A4 PDF"
            KEY_APP_ZOOM_OFFLINE_REPORTS -> "Full-App 85–150% Zoom + 1x–3x Pinch • Zero-Hang Offline Writes • Class Reports"
            KEY_ANTI_FRAUD_GOVERNANCE -> "SHA-256 Watermarks • Marks Bounds • HTTPS-Only URLs • Immutable Audit Logs"
            KEY_PRIVACY_DPDP_CHARTER -> "On-Device AI PII Redaction • Excluded Backups • Cache Wipe • Idle Lock"
            KEY_SECURITY_VERIFICATION_MATRIX -> "App Check Pre-Fetch & Retry • JPEG Budget • Emulator Rule Tests (T1–T47)"
            else -> "Sandipani Vidyalaya, Shajapur (M.P.)"
        }

        c.drawText(headerTitle, frame.left + 92f, frame.top + 44f, barTitle)
        c.drawText(headerSub, frame.left + 92f, frame.top + 72f, barSub)

        val bodyLeft = frame.left + 24f
        val bodyRight = frame.right - 24f
        val bodyTop = topBar.bottom + 18f
        val bodyBottom = frame.bottom - 20f

        when (templateKey) {
            KEY_MODULES_OVERVIEW -> drawModulesOverview(c, bodyLeft, bodyTop, bodyRight, bodyBottom)
            KEY_LOW_ATTENDANCE -> drawLowAttendanceScreen(c, bodyLeft, bodyTop, bodyRight, bodyBottom)
            KEY_ENROLLMENT_REPORTS -> drawEnrollmentReportsScreen(c, bodyLeft, bodyTop, bodyRight, bodyBottom)
            KEY_TEACHER_ALLOCATION_TIMETABLE -> drawTeacherAllocationTimetableScreen(c, bodyLeft, bodyTop, bodyRight, bodyBottom)
            KEY_PRATIBHA_PARV -> drawPratibhaParvScreen(c, bodyLeft, bodyTop, bodyRight, bodyBottom)
            KEY_AI_PAPER_SCANNER -> drawAiPaperScannerScreen(c, bodyLeft, bodyTop, bodyRight, bodyBottom)
            KEY_COMPETENCY_HPC -> drawCompetencyHpcScreen(c, bodyLeft, bodyTop, bodyRight, bodyBottom)
            KEY_FLN_MODULE -> drawFlnModuleScreen(c, bodyLeft, bodyTop, bodyRight, bodyBottom)
            KEY_LESSON_PLAN_AI -> drawLessonPlanAiScreen(c, bodyLeft, bodyTop, bodyRight, bodyBottom)
            KEY_STAFF_ID_CARDS -> drawStaffIdCardStudioScreen(c, bodyLeft, bodyTop, bodyRight, bodyBottom)
            KEY_BIRTHDAY_STUDIO -> drawBirthdayStudioScreen(c, bodyLeft, bodyTop, bodyRight, bodyBottom)
            KEY_ACADEMIC_AI_CHAT -> drawAcademicAiChatScreen(c, bodyLeft, bodyTop, bodyRight, bodyBottom)
            KEY_REPORTS_CENTER -> drawReportsCenterScreen(c, bodyLeft, bodyTop, bodyRight, bodyBottom)
            KEY_RBAC_SECURITY -> drawRbacSecurityScreen(c, bodyLeft, bodyTop, bodyRight, bodyBottom)
            KEY_MPBSE_EXAMS_9_12 -> drawMpbseExams912Screen(c, bodyLeft, bodyTop, bodyRight, bodyBottom)
            KEY_DPI_PREBOARD_TIMETABLE -> drawDpiPreBoardTimetableScreen(c, bodyLeft, bodyTop, bodyRight, bodyBottom)
            KEY_ADMIT_CARD_QR_GATE -> drawAdmitCardQrGateScreen(c, bodyLeft, bodyTop, bodyRight, bodyBottom)
            KEY_THEMES_VICO_SUPER_ADMIN -> drawThemesVicoSuperAdminScreen(c, bodyLeft, bodyTop, bodyRight, bodyBottom)
            KEY_VICE_PRINCIPAL_NOTIFICATIONS_TESTLAB -> drawVicePrincipalNotificationsScreen(c, bodyLeft, bodyTop, bodyRight, bodyBottom)
            KEY_PSYCHOMETRIC_COUNSELING_PTM -> drawPsychometricCounselingScreen(c, bodyLeft, bodyTop, bodyRight, bodyBottom)
            KEY_APP_ZOOM_OFFLINE_REPORTS -> drawAppZoomOfflineReportsScreen(c, bodyLeft, bodyTop, bodyRight, bodyBottom)
            KEY_ANTI_FRAUD_GOVERNANCE -> drawAntiFraudGovernanceScreen(c, bodyLeft, bodyTop, bodyRight, bodyBottom)
            KEY_PRIVACY_DPDP_CHARTER -> drawPrivacyDpdpCharterScreen(c, bodyLeft, bodyTop, bodyRight, bodyBottom)
            KEY_SECURITY_VERIFICATION_MATRIX -> drawSecurityVerificationMatrixScreen(c, bodyLeft, bodyTop, bodyRight, bodyBottom)
            else -> drawModulesOverview(c, bodyLeft, bodyTop, bodyRight, bodyBottom)
        }

        return bmp
    }

    private fun drawModulesOverview(c: Canvas, l: Float, t: Float, r: Float, b: Float) {
        val items = listOf(
            Triple("1. उपस्थिति व QR", "Daily Roll & Lock", Color.rgb(21, 128, 61)),
            Triple("2. कम उपस्थिति <70%", "Notices & Tiers", Color.rgb(190, 18, 60)),
            Triple("3. छात्र 360° & CSV", "Enrollment & Roster", Color.rgb(29, 78, 216)),
            Triple("4. शिक्षक आवंटन", "Timetable + Clash", Color.rgb(124, 58, 237)),
            Triple("5. प्रतिभा पर्व 2026", "26-Q Grid & Sheet 2", Color.rgb(30, 58, 138)),
            Triple("6. AI पेपर स्कैनर", "Photo -> NCERT LO", Color.rgb(14, 116, 144)),
            Triple("7. दक्षता व HPC (1–8)", "6-Mode & Holistic", Color.rgb(15, 118, 110)),
            Triple("8. AI FLN (कक्षा 1–5)", "H1–M3 Trackers", Color.rgb(217, 119, 6)),
            Triple("9. AI पाठ योजना", "40-Min Hindi Diary", Color.rgb(67, 56, 202)),
            Triple("10. स्टाफ/छात्र ID", "Logo & Campus Addr", Color.rgb(180, 83, 9)),
            Triple("11. स्कूल बस GPS", "Arrival/Drop + Map", Color.rgb(234, 88, 12)),
            Triple("12. जन्मदिन पोस्टर", "Hi/En Wish & PNG", Color.rgb(219, 39, 119)),
            Triple("13. नोटिस & Gemini", "Circulars & AI Chat", Color.rgb(79, 70, 229)),
            Triple("14. रिपोर्ट्स व Class", "1–31 & Minority PDF", Color.rgb(3, 105, 161)),
            Triple("15. MPBSE 9–12", "Streams & Marksheet", Color.rgb(30, 58, 138)),
            Triple("16. DPI प्रीबोर्ड", "Animated DateSheet", Color.rgb(15, 118, 110)),
            Triple("17. प्रवेश पत्र QR", "75% Gate & Scan", Color.rgb(21, 128, 61)),
            Triple("18. 5 थीम व Vico", "Eye-Comfort Charts", Color.rgb(190, 18, 60)),
            Triple("19. उप-प्राचार्य/नोटिस", "Wing + Test-Lab Guard", Color.rgb(124, 58, 237)),
            Triple("20. मनोवैज्ञानिक/PTM", "Career & Case Notes", Color.rgb(14, 116, 144)),
            Triple("21. ज़ूम व ऑफ़लाइन", "85–150% + Zero-Hang", Color.rgb(217, 119, 6)),
            Triple("22. सुपर एडमिन", "8-Role RBAC Matrix", Color.rgb(51, 65, 85)),
            Triple("★ 85+ उप-मॉड्यूल", "Bilingual Hi + En", Color.rgb(30, 64, 175)),
            Triple("★ 33-Slide PPTX", "Super Admin Studio", Color.rgb(180, 83, 9))
        )
        val cols = 4
        val rows = 6
        val gapX = 10f
        val gapY = 8f
        val cardW = (r - l - gapX * (cols - 1)) / cols
        val cardH = (b - t - gapY * (rows - 1)) / rows
        items.forEachIndexed { i, (title, sub, clr) ->
            val col = i % cols
            val row = i / cols
            val x = l + col * (cardW + gapX)
            val y = t + row * (cardH + gapY)
            drawCard(c, RectF(x, y, x + cardW, y + cardH), Color.rgb(248, 250, 252), clr, 2.0f)
            c.drawRoundRect(RectF(x, y, x + 7f, y + cardH), 6f, 6f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = clr })
            drawText(c, title, x + 13f, y + 31f, 15.0f, clr, true)
            drawText(c, sub, x + 13f, y + 54f, 12.2f, Color.rgb(71, 85, 105), false)
            drawPill(c, x + cardW - 68f, y + cardH - 24f, 60f, 18f, clr, "LIVE ✓")
        }
    }

    private fun drawTeacherAllocationTimetableScreen(c: Canvas, l: Float, t: Float, r: Float, b: Float) {
        drawKpiRow(
            c, l, t, r,
            listOf(
                Triple("बहु-विषय मैपिंग", "Multi-Subject Same Class", Color.rgb(124, 58, 237)),
                Triple("शून्य टकराव", "Zero Teacher Clash", Color.rgb(21, 128, 61)),
                Triple("कार्यभार संतुलन", "Daily / Weekly Caps", Color.rgb(3, 105, 161)),
                Triple("सिंक अलर्ट", "Review Flagged Slots", Color.rgb(217, 119, 6))
            )
        )
        val top = t + 114f
        val splitX = l + (r - l) * 0.46f
        // Left: Multi-Subject Teacher Allocation Card
        drawCard(c, RectF(l, top, splitX - 10f, b), Color.rgb(245, 243, 255), Color.rgb(124, 58, 237), 2.2f)
        drawText(c, "6-चरणीय शिक्षक आवंटन (Allocation)", l + 16f, top + 34f, 18.5f, Color.rgb(91, 33, 182), true)
        val allocs = listOf(
            Triple("कक्षा 6-A • English", "5 पीरियड/सप्ताह • Max 1/दिन", Color.rgb(30, 58, 138)),
            Triple("कक्षा 6-A • Science", "4 पीरियड/सप्ताह • Max 1/दिन", Color.rgb(15, 118, 110)),
            Triple("कक्षा 7-B • English + Sci", "9 पीरियड/सप्ताह • पूर्ण आवंटित", Color.rgb(124, 58, 237))
        )
        var ay = top + 58f
        allocs.forEach { (head, sub, clr) ->
            drawCard(c, RectF(l + 16f, ay, splitX - 24f, ay + 84f), Color.WHITE, clr, 1.8f)
            drawText(c, head, l + 28f, ay + 34f, 16.5f, clr, true)
            drawText(c, sub, l + 28f, ay + 62f, 14f, Color.rgb(71, 85, 105), false)
            ay += 98f
        }
        drawPill(c, l + 16f, b - 52f, splitX - l - 40f, 36f, Color.rgb(21, 128, 61), "कक्षा शिक्षक व विषय शिक्षक पृथक ✓")

        // Right: Conflict-Free Weekly Timetable Grid
        drawCard(c, RectF(splitX + 10f, top, r, b), Color.WHITE, Color.rgb(30, 58, 138), 2.2f)
        drawText(c, "संघर्ष-मुक्त समय-सारणी ग्रिड (Class & Teacher View)", splitX + 24f, top + 34f, 18f, Color.rgb(30, 58, 138), true)
        val cols = listOf("पीरियड", "सोमवार", "मंगलवार", "बुधवार", "गुरुवार")
        val cw = (r - splitX - 42f) / cols.size
        var gx = splitX + 22f
        val gy0 = top + 56f
        cols.forEach { col ->
            c.drawRect(gx, gy0, gx + cw - 3f, gy0 + 34f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(30, 58, 138) })
            drawText(c, col, gx + 8f, gy0 + 22f, 13.5f, Color.WHITE, true)
            gx += cw
        }
        val gridRows = listOf(
            listOf("P1", "6-A Eng", "6-A Eng", "7-B Eng", "6-A Eng"),
            listOf("P2", "7-B Eng", "FREE ✓", "6-A Eng", "7-B Eng"),
            listOf("P3", "6-A Sci", "6-A Sci", "FREE ✓", "6-A Sci"),
            listOf("P4", "7-B Sci", "7-B Sci", "7-B Sci", "FREE ✓")
        )
        var gy = gy0 + 40f
        gridRows.forEach { row ->
            gx = splitX + 22f
            row.forEachIndexed { idx, cell ->
                val bg = when {
                    idx == 0 -> Color.rgb(241, 245, 249)
                    cell.startsWith("FREE") -> Color.rgb(220, 252, 231)
                    else -> Color.rgb(238, 242, 255)
                }
                val fg = when {
                    cell.startsWith("FREE") -> Color.rgb(21, 128, 61)
                    idx == 0 -> Color.rgb(30, 41, 59)
                    else -> Color.rgb(30, 58, 138)
                }
                c.drawRoundRect(RectF(gx, gy, gx + cw - 4f, gy + 54f), 8f, 8f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = bg })
                drawText(c, cell, gx + 10f, gy + 34f, 14f, fg, true)
                gx += cw
            }
            gy += 62f
        }
        drawPill(c, splitX + 22f, b - 52f, r - splitX - 44f, 36f, Color.rgb(124, 58, 237), "ऑटो-जनरेट (1 कक्षा या संपूर्ण विद्यालय) • Live Clash Guard")
    }

    private fun drawFlnModuleScreen(c: Canvas, l: Float, t: Float, r: Float, b: Float) {
        drawKpiRow(
            c, l, t, r,
            listOf(
                Triple("प्रपत्र H1–H3", "कक्षा 1–3 हिंदी", Color.rgb(217, 119, 6)),
                Triple("प्रपत्र M1–M3", "कक्षा 1–3 गणित", Color.rgb(30, 58, 138)),
                Triple("कक्षा 4–5 FLN", "आधारभूत ब्रिज ट्रैकर", Color.rgb(15, 118, 110)),
                Triple("AI उपचारात्मक", "3-समूह कार्ययोजना", Color.rgb(190, 18, 60))
            )
        )
        val top = t + 114f
        drawCard(c, RectF(l, top, r, b), Color.WHITE, Color.rgb(217, 119, 6), 2.2f)
        drawText(c, "मूल शासकीय FLN मूल्यांकन प्रपत्र (100% Faithfully Digitized • Not Assessed ≠ Level 0)", l + 18f, top + 34f, 18f, Color.rgb(180, 83, 9), true)
        val headers = listOf("क्र.", "विद्यार्थी", "मौखिक/ध्वनि", "अक्षर/शब्द", "पठन/बोध", "संख्या/जोड़", "स्तर", "समूह")
        val widths = listOf(42f, 162f, 114f, 114f, 114f, 114f, 76f, 108f)
        var gx = l + 16f
        var gy = top + 54f
        headers.forEachIndexed { idx, h ->
            c.drawRect(gx, gy, gx + widths[idx] - 2f, gy + 34f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(180, 83, 9) })
            drawText(c, h, gx + 8f, gy + 23f, 13f, Color.WHITE, true)
            gx += widths[idx]
        }
        val rows = listOf(
            listOf("1", "आरव मालवीय", "L4 ✓", "L4 ✓", "L3 ✓", "L4 ✓", "L4", "समृद्ध"),
            listOf("2", "मीरा परमार", "L3 ✓", "L2", "L2", "L3 ✓", "L2", "मध्यम"),
            listOf("3", "कार्तिक यादव", "L1", "L0", "L0", "L1", "L0", "सघन मदद"),
            listOf("4", "पलक शर्मा", "—", "—", "—", "—", "N/A", "अमूल्यांकित")
        )
        gy += 38f
        rows.forEachIndexed { rIdx, row ->
            gx = l + 16f
            val rowBg = if (rIdx % 2 == 0) Color.rgb(255, 251, 235) else Color.WHITE
            row.forEachIndexed { cIdx, cell ->
                c.drawRect(gx, gy, gx + widths[cIdx] - 2f, gy + 44f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = rowBg })
                val clr = when {
                    cell.contains("L4") || cell == "समृद्ध" -> Color.rgb(21, 128, 61)
                    cell.contains("L0") || cell == "सघन मदद" -> Color.rgb(220, 38, 38)
                    cell == "—" || cell == "N/A" -> Color.rgb(100, 116, 139)
                    else -> Color.rgb(30, 41, 59)
                }
                drawText(c, cell, gx + 8f, gy + 28f, 14f, clr, cIdx >= 6)
                gx += widths[cIdx]
            }
            gy += 48f
        }
        drawPill(c, l + 18f, b - 54f, 285f, 36f, Color.rgb(30, 58, 138), "मूल H1–M3 प्रारूप A4 PDF एक्सपोर्ट")
        drawPill(c, l + 318f, b - 54f, 245f, 36f, Color.rgb(21, 128, 61), "Excel / CSV शीट डाउनलोड")
        drawPill(c, l + 578f, b - 54f, 270f, 36f, Color.rgb(124, 58, 237), "✦ Gemini AI साप्ताहिक प्लान")
    }

    private fun drawLessonPlanAiScreen(c: Canvas, l: Float, t: Float, r: Float, b: Float) {
        val splitX = l + (r - l) * 0.42f
        // Left: 3 Smart Teacher Inputs
        drawCard(c, RectF(l, t, splitX - 10f, b), Color.rgb(238, 242, 255), Color.rgb(67, 56, 202), 2.2f)
        drawText(c, "शिक्षक इनपुट विकल्प (कक्षा 1–8)", l + 16f, t + 36f, 18.5f, Color.rgb(67, 56, 202), true)
        val inputs = listOf(
            Triple("1. मैनुअल चयन", "कक्षा • विषय • अध्याय • 40 मिनट • माध्यम", Color.rgb(30, 58, 138)),
            Triple("2. पाठ PDF अपलोड", "NCERT / MP Board अध्याय PDF से निर्माण", Color.rgb(15, 118, 110)),
            Triple("3. पुस्तक पेज फोटो", "कैमरा फोटो -> Gemini AI सीधा पाठ विश्लेषण", Color.rgb(217, 119, 6))
        )
        var iy = t + 62f
        inputs.forEach { (head, desc, clr) ->
            drawCard(c, RectF(l + 16f, iy, splitX - 24f, iy + 112f), Color.WHITE, clr, 2f)
            drawText(c, head, l + 28f, iy + 36f, 17f, clr, true)
            drawText(c, desc, l + 28f, iy + 68f, 14f, Color.rgb(51, 65, 85), false)
            drawPill(c, l + 28f, iy + 78f, 136f, 24f, clr, "समर्थित ✓")
            iy += 126f
        }
        drawPill(c, l + 16f, b - 54f, splitX - l - 40f, 38f, Color.rgb(67, 56, 202), "✦ AI दैनिक पाठ योजना बनाएँ")

        // Right: Teacher Diary Formatted Output
        drawCard(c, RectF(splitX + 10f, t, r, b), Color.WHITE, Color.rgb(21, 128, 61), 2.2f)
        drawText(c, "शिक्षक डायरी प्रारूप — दैनिक पाठ योजना (सरल हिंदी)", splitX + 24f, t + 36f, 18.5f, Color.rgb(21, 128, 61), true)
        drawText(c, "कक्षा 7 • विज्ञान • अध्याय: पौधों में पोषण • अवधि: 40 मिनट • MP Board", splitX + 24f, t + 64f, 14.5f, Color.rgb(71, 85, 105), true)
        val sections = listOf(
            Pair("1. सीखने के प्रतिफल (Learning Outcomes)", "प्रकाश-संश्लेषण की प्रक्रिया व आवश्यक घटक समझाना (SCI702)"),
            Pair("2. सहायक सामग्री (TLM) एवं पूर्व ज्ञान", "हरी पत्तियाँ, चार्ट, धूप प्रयोग • पूर्व ज्ञान प्रश्नोत्तरी (5 मि.)"),
            Pair("3. गतिविधि-आधारित शिक्षण प्रक्रिया (25 मि.)", "समूह प्रयोग + श्यामपट्ट कार्य + बाल-केंद्रित संवाद"),
            Pair("4. मूल्यांकन, गृहकार्य एवं उपचारात्मक गतिविधि", "3 त्वरित मौखिक प्रश्न • अभ्यास कार्य • कमज़ोर छात्र सहयोग")
        )
        var sy = t + 86f
        sections.forEach { (h, d) ->
            drawCard(c, RectF(splitX + 22f, sy, r - 18f, sy + 88f), Color.rgb(240, 253, 244), Color.rgb(134, 239, 172), 1.5f)
            drawText(c, h, splitX + 34f, sy + 30f, 15.5f, Color.rgb(21, 128, 61), true)
            drawText(c, d, splitX + 34f, sy + 58f, 14f, Color.rgb(30, 41, 59), false)
            sy += 98f
        }
        drawPill(c, splitX + 24f, b - 54f, 215f, 36f, Color.rgb(30, 58, 138), "डायरी PDF डाउनलोड")
        drawPill(c, splitX + 254f, b - 54f, 215f, 36f, Color.rgb(21, 128, 61), "क्लाउड सेव व WhatsApp")
    }

    private fun drawStaffIdCardStudioScreen(c: Canvas, l: Float, t: Float, r: Float, b: Float) {
        val midX = l + (r - l) * 0.50f
        // Left: Full-Space Attractive Teacher/Staff ID Card
        drawCard(c, RectF(l, t, midX - 12f, b), Color.WHITE, Color.rgb(30, 58, 138), 3f)
        c.drawRoundRect(RectF(l, t, midX - 12f, t + 112f), 14f, 14f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(30, 58, 138) })
        c.drawCircle(l + 52f, t + 54f, 34f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
        drawText(c, "LOGO", l + 28f, t + 61f, 15f, Color.rgb(30, 58, 138), true)
        drawText(c, "SVBP सांदीपनि विद्यालय, शाजापुर", l + 98f, t + 44f, 19f, Color.WHITE, true)
        drawText(c, "ए.बी. रोड, शाजापुर, म.प्र. – 465001", l + 98f, t + 72f, 15f, Color.rgb(254, 240, 138), true)
        drawText(c, "OFFICIAL TEACHER / STAFF ID CARD", l + 98f, t + 98f, 13f, Color.rgb(191, 219, 254), true)
        // Gold bar
        c.drawRect(l, t + 112f, midX - 12f, t + 120f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(245, 158, 11) })
        // Big Framed Staff Photo + Big Bold Font details
        drawCard(c, RectF(l + 20f, t + 140f, l + 168f, t + 318f), Color.rgb(224, 231, 255), Color.rgb(30, 58, 138), 3f)
        drawText(c, "STAFF", l + 54f, t + 224f, 22f, Color.rgb(30, 58, 138), true)
        drawText(c, "PHOTO", l + 50f, t + 254f, 22f, Color.rgb(30, 58, 138), true)
        drawText(c, "दिलीप जायसवाल", l + 184f, t + 178f, 24f, Color.rgb(15, 23, 42), true)
        drawPill(c, l + 184f, t + 194f, 212f, 30f, Color.rgb(180, 83, 9), "माध्यमिक शिक्षक (English)")
        drawText(c, "EMP ID: SVBP-T-014", l + 184f, t + 256f, 17f, Color.rgb(30, 58, 138), true)
        drawText(c, "Mob: 9993697276 • O+", l + 184f, t + 286f, 16f, Color.rgb(51, 65, 85), true)
        drawText(c, "कक्षा 6–8 • विषय शिक्षक", l + 184f, t + 314f, 16f, Color.rgb(21, 128, 61), true)
        // Full-width bottom address & QR bar
        drawCard(c, RectF(l + 20f, t + 340f, midX - 32f, b - 20f), Color.rgb(248, 250, 252), Color.rgb(203, 213, 225), 1.5f)
        drawText(c, "पता: ए.बी. रोड, शाजापुर (म.प्र.) • QR सत्यापन + प्राचार्य हस्ताक्षर", l + 32f, t + 382f, 15f, Color.rgb(15, 23, 42), true)
        drawPill(c, l + 32f, b - 74f, 175f, 34f, Color.rgb(30, 58, 138), "HD PDF / PNG")
        drawPill(c, l + 220f, b - 74f, 165f, 34f, Color.rgb(21, 128, 61), "A4 बैच प्रिंट")

        // Right: Features & Student ID Card Parity
        drawCard(c, RectF(midX + 12f, t, r, b), Color.rgb(255, 251, 235), Color.rgb(217, 119, 6), 2.2f)
        drawText(c, "फुल-स्पेस आकर्षक ID कार्ड विशेषताएँ", midX + 28f, t + 38f, 20f, Color.rgb(180, 83, 9), true)
        val feats = listOf(
            "✓ बड़े व स्पष्ट बोल्ड फ़ॉन्ट (Big Readable Typography)",
            "✓ 100% कार्ड स्पेस का संतुलित आकर्षक उपयोग",
            "✓ उच्च-रिज़ॉल्यूशन स्टाफ/विद्यार्थी फोटो (Photo Picker)",
            "✓ आधिकारिक SVBP सांदीपनि विद्यालय लोगो",
            "✓ विद्यालय का पूर्ण पता (A.B. Road, Shajapur M.P.)",
            "✓ स्कैन-योग्य QR कोड, बारकोड व प्राचार्य हस्ताक्षर",
            "✓ सिंगल कार्ड PDF/PNG + A4 2×2 बैच प्रिंट रेडी"
        )
        var fy = t + 84f
        feats.forEach { feat ->
            drawCard(c, RectF(midX + 26f, fy, r - 18f, fy + 48f), Color.WHITE, Color.rgb(253, 230, 138), 1.5f)
            drawText(c, feat, midX + 38f, fy + 31f, 15.5f, Color.rgb(30, 41, 59), true)
            fy += 58f
        }
    }

    private fun drawLowAttendanceScreen(c: Canvas, l: Float, t: Float, r: Float, b: Float) {
        drawKpiRow(
            c, l, t, r,
            listOf(
                Triple("90%+ उत्कृष्ट", "Excellent", Color.rgb(21, 128, 61)),
                Triple("80–89% अच्छा", "Good", Color.rgb(29, 78, 216)),
                Triple("70–79% निगरानी", "Watch List", Color.rgb(217, 119, 6)),
                Triple("<70% नोटिस", "Notice Required", Color.rgb(220, 38, 38))
            )
        )
        val tableTop = t + 116f
        drawCard(c, RectF(l, tableTop, r, tableTop + 260f), Color.rgb(254, 242, 242), Color.rgb(220, 38, 38), 2f)
        drawText(c, "कम उपस्थिति विद्यार्थी सूची (<70% Filter • Session 2026-27)", l + 18f, tableTop + 34f, 20f, Color.rgb(185, 28, 28), true)
        val rows = listOf(
            Triple("कक्षा 8-A • रोल 14 — आरव शर्मा", "62.5% (50/80 दिन)", "Notice #1 Sent"),
            Triple("कक्षा 7-B • रोल 09 — काव्या पटेल", "58.0% (46/80 दिन)", "Escalated #2"),
            Triple("कक्षा 6-A • रोल 21 — देव वर्मा", "66.2% (53/80 दिन)", "Pending Notice")
        )
        var ry = tableTop + 60f
        rows.forEach { (name, pct, status) ->
            drawCard(c, RectF(l + 16f, ry, r - 16f, ry + 54f), Color.WHITE, Color.rgb(252, 165, 165), 1.5f)
            drawText(c, name, l + 30f, ry + 34f, 18f, Color.rgb(15, 23, 42), true)
            drawText(c, pct, r - 340f, ry + 34f, 18f, Color.rgb(220, 38, 38), true)
            drawPill(c, r - 170f, ry + 13f, 140f, 28f, Color.rgb(185, 28, 28), status)
            ry += 64f
        }
        val actTop = tableTop + 280f
        drawCard(c, RectF(l, actTop, r, b), Color.rgb(239, 246, 255), Color.rgb(30, 58, 138), 2f)
        drawText(c, "स्वचालित अभिभावक नोटिस एवं एस्केलेशन (Auto Notice + WhatsApp + PDF)", l + 18f, actTop + 34f, 19f, Color.rgb(30, 58, 138), true)
        drawText(c, "• अवकाश/छुट्टियाँ व प्रवेश पूर्व दिन स्वतः बाहर  • 1st Warning -> 2nd Notice -> PTM Summons", l + 18f, actTop + 68f, 16f, Color.rgb(51, 65, 85), false)
        drawPill(c, l + 18f, actTop + 90f, 240f, 34f, Color.rgb(21, 128, 61), "WhatsApp नोटिस भेजें")
        drawPill(c, l + 276f, actTop + 90f, 220f, 34f, Color.rgb(30, 58, 138), "आधिकारिक नोटिस PDF")
        drawPill(c, l + 514f, actTop + 90f, 210f, 34f, Color.rgb(217, 119, 6), "नोटिस इतिहास देखें")
    }

    private fun drawEnrollmentReportsScreen(c: Canvas, l: Float, t: Float, r: Float, b: Float) {
        drawKpiRow(
            c, l, t, r,
            listOf(
                Triple("कुल नामांकन", "Total Enrolled", Color.rgb(30, 58, 138)),
                Triple("बालक (Boys)", "Male Count", Color.rgb(3, 105, 161)),
                Triple("बालिका (Girls)", "Female Count", Color.rgb(219, 39, 119)),
                Triple("कक्षा / सेक्शन", "Class 1–12 • A–E", Color.rgb(15, 118, 110))
            )
        )
        val midTop = t + 116f
        val splitX = l + (r - l) * 0.56f
        // Left: Section-wise & Gender-wise enrollment bar chart
        drawCard(c, RectF(l, midTop, splitX - 10f, b), Color.rgb(248, 250, 252), Color.rgb(203, 213, 225), 2f)
        drawText(c, "कक्षा • सेक्शन • जेंडर नामांकन तालिका", l + 16f, midTop + 34f, 19f, Color.rgb(30, 58, 138), true)
        val classes = listOf("कक्षा 6 (A/B)" to Pair(0.54f, 0.46f), "कक्षा 7 (A/B)" to Pair(0.49f, 0.51f), "कक्षा 8 (A/B/C)" to Pair(0.52f, 0.48f), "कक्षा 9 (A/B)" to Pair(0.55f, 0.45f), "कक्षा 10 (A/B)" to Pair(0.48f, 0.52f))
        var cy = midTop + 62f
        classes.forEach { (cls, ratio) ->
            drawText(c, cls, l + 16f, cy + 20f, 16f, Color.rgb(30, 41, 59), true)
            val barLeft = l + 160f
            val barW = splitX - 36f - barLeft
            c.drawRoundRect(RectF(barLeft, cy + 4f, barLeft + barW * ratio.first, cy + 26f), 6f, 6f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(3, 105, 161) })
            c.drawRoundRect(RectF(barLeft + barW * ratio.first + 4f, cy + 4f, barLeft + barW, cy + 26f), 6f, 6f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(219, 39, 119) })
            cy += 58f
        }
        drawText(c, "■ बालक (Boys)   ■ बालिका (Girls)   • CSV Bulk Import Ready", l + 16f, b - 20f, 15f, Color.rgb(71, 85, 105), true)

        // Right: Branded Digital QR ID Card preview
        drawCard(c, RectF(splitX + 10f, midTop, r, b), Color.WHITE, Color.rgb(30, 58, 138), 2.5f)
        c.drawRoundRect(RectF(splitX + 10f, midTop, r, midTop + 72f), 14f, 14f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(30, 58, 138) })
        drawText(c, "SVBP सांदीपनि डिजिटल ID कार्ड", splitX + 26f, midTop + 34f, 18f, Color.WHITE, true)
        drawText(c, "Official School Logo + QR Code", splitX + 26f, midTop + 58f, 14f, Color.rgb(254, 240, 138), false)
        // Avatar circle + student details
        c.drawCircle(splitX + 76f, midTop + 140f, 38f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(224, 231, 255) })
        drawText(c, "छात्र", splitX + 56f, midTop + 148f, 18f, Color.rgb(30, 58, 138), true)
        drawText(c, "नाम: विद्यार्थी प्रोफ़ाइल", splitX + 128f, midTop + 124f, 17f, Color.rgb(15, 23, 42), true)
        drawText(c, "कक्षा 8-A • रोल नं. 01", splitX + 128f, midTop + 150f, 15f, Color.rgb(71, 85, 105), false)
        drawText(c, "जेंडर • DOB • समग्र ID", splitX + 128f, midTop + 174f, 15f, Color.rgb(71, 85, 105), false)
        // QR Mock Box
        val qrRect = RectF(splitX + 115f, midTop + 210f, splitX + 255f, midTop + 350f)
        drawCard(c, qrRect, Color.rgb(15, 23, 42), Color.rgb(30, 58, 138), 2f)
        drawText(c, "QR CODE", qrRect.left + 26f, qrRect.centerY() + 6f, 20f, Color.WHITE, true)
        drawPill(c, splitX + 46f, b - 46f, r - splitX - 92f, 32f, Color.rgb(21, 128, 61), "प्रिंट-रेडी PDF ID कार्ड डाउनलोड")
    }

    private fun drawPratibhaParvScreen(c: Canvas, l: Float, t: Float, r: Float, b: Float) {
        // 7-Tab Strip
        val tabs = listOf("डैशबोर्ड", "प्रश्नपत्र", "अंक पत्रक", "प्रश्न & LO", "शीट 2", "उपचारात्मक", "PDF")
        val tabW = (r - l - 36f) / tabs.size
        tabs.forEachIndexed { idx, label ->
            val tx = l + idx * (tabW + 6f)
            val clr = if (idx == 2 || idx == 3) Color.rgb(30, 58, 138) else Color.rgb(226, 232, 240)
            val txtClr = if (idx == 2 || idx == 3) Color.WHITE else Color.rgb(30, 41, 59)
            c.drawRoundRect(RectF(tx, t, tx + tabW, t + 38f), 10f, 10f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = clr })
            drawText(c, label, tx + 10f, t + 25f, 14f, txtClr, true)
        }
        // Marks Grid + Sheet 2 Grade Distribution split
        val gridTop = t + 54f
        val splitX = l + (r - l) * 0.58f
        drawCard(c, RectF(l, gridTop, splitX - 10f, b), Color.WHITE, Color.rgb(30, 58, 138), 2f)
        drawText(c, "26-प्रश्न / 60-अंक प्रविष्टि ग्रिड (Excel Paste Ready)", l + 14f, gridTop + 32f, 18f, Color.rgb(30, 58, 138), true)
        drawText(c, "प्र.1–10 (1 अंक) • प्र.11–16 (2 अंक) • प्र.17–22 (3) • प्र.23–26 (5)", l + 14f, gridTop + 58f, 14f, Color.rgb(71, 85, 105), false)
        // Mini grid cells
        val headers = listOf("क्र.", "विद्यार्थी", "Q1", "Q2", "Q11", "Q23", "कुल", "ग्रेड")
        val colWidths = listOf(40f, 130f, 44f, 44f, 46f, 46f, 54f, 54f)
        var gy = gridTop + 80f
        var gx = l + 14f
        headers.forEachIndexed { i, h ->
            c.drawRect(gx, gy, gx + colWidths[i], gy + 34f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(30, 58, 138) })
            drawText(c, h, gx + 6f, gy + 23f, 13f, Color.WHITE, true)
            gx += colWidths[i] + 2f
        }
        val sampleRows = listOf(
            listOf("1", "अनन्या जोशी", "1", "1", "2", "5", "54", "A+"),
            listOf("2", "रोहित परमार", "1", "0", "1", "4", "43", "B+"),
            listOf("3", "साक्षी मालवीय", "1", "—", "2", "3", "35", "B"),
            listOf("4", "प्रतीक चौहान", "0", "0", "1", "2", "18", "E"),
            listOf("5", "खुशी यादव", "AB", "—", "—", "—", "AB", "AB")
        )
        gy += 38f
        sampleRows.forEachIndexed { rIdx, row ->
            gx = l + 14f
            val bg = if (rIdx % 2 == 0) Color.rgb(248, 250, 252) else Color.WHITE
            row.forEachIndexed { i, cell ->
                c.drawRect(gx, gy, gx + colWidths[i], gy + 38f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = bg })
                val cellClr = when (cell) {
                    "A+" -> Color.rgb(21, 128, 61)
                    "E", "0", "AB" -> Color.rgb(220, 38, 38)
                    else -> Color.rgb(15, 23, 42)
                }
                drawText(c, cell, gx + 6f, gy + 25f, 14f, cellClr, i >= 6)
                gx += colWidths[i] + 2f
            }
            gy += 42f
        }
        drawText(c, "✓ 0 = गलत  ✓ — = प्रयास नहीं  ✓ रिक्त = अपूर्ण (शून्य नहीं)", l + 14f, b - 18f, 14f, Color.rgb(15, 118, 110), true)

        // Right: Sheet 2 Weak Questions & Grades
        drawCard(c, RectF(splitX + 10f, gridTop, r, b), Color.rgb(248, 250, 252), Color.rgb(217, 119, 6), 2f)
        drawText(c, "सारांश शीट 2 • ग्रेड एवं कमज़ोर प्रश्न", splitX + 24f, gridTop + 32f, 18f, Color.rgb(180, 83, 9), true)
        val bars = listOf(
            Triple("प्र.18 (LO: M704)", 0.32f, Color.rgb(220, 38, 38)),
            Triple("प्र.23 (LO: M712)", 0.44f, Color.rgb(220, 38, 38)),
            Triple("प्र.14 (LO: M708)", 0.62f, Color.rgb(217, 119, 6)),
            Triple("प्र.05 (LO: M701)", 0.88f, Color.rgb(21, 128, 61))
        )
        var by = gridTop + 62f
        bars.forEach { (label, pct, clr) ->
            drawText(c, "$label — ${(pct * 100).toInt()}% पूर्ण सही", splitX + 24f, by + 18f, 15f, Color.rgb(30, 41, 59), true)
            val bw = r - splitX - 48f
            c.drawRoundRect(RectF(splitX + 24f, by + 26f, splitX + 24f + bw, by + 44f), 6f, 6f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(226, 232, 240) })
            c.drawRoundRect(RectF(splitX + 24f, by + 26f, splitX + 24f + bw * pct, by + 44f), 6f, 6f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = clr })
            by += 62f
        }
        drawPill(c, splitX + 24f, b - 54f, r - splitX - 48f, 36f, Color.rgb(30, 58, 138), "आधिकारिक 3-पेज PDF + उपचारात्मक योजना")
    }

    private fun drawAiPaperScannerScreen(c: Canvas, l: Float, t: Float, r: Float, b: Float) {
        val splitX = l + (r - l) * 0.44f
        // Left: Camera Paper Photo Capture View
        drawCard(c, RectF(l, t, splitX - 10f, b), Color.rgb(15, 23, 42), Color.rgb(14, 116, 144), 2.5f)
        drawText(c, "MP Board / NCERT पेपर फोटो", l + 18f, t + 36f, 19f, Color.rgb(103, 232, 249), true)
        // Simulated photographed printed exam paper inside viewfinder
        val paper = RectF(l + 28f, t + 56f, splitX - 38f, b - 110f)
        drawCard(c, paper, Color.WHITE, Color.rgb(56, 189, 248), 3f)
        drawText(c, "प्रतिभा पर्व मूल्यांकन (कक्षा 7)", paper.left + 16f, paper.top + 32f, 16f, Color.rgb(15, 23, 42), true)
        drawText(c, "विषय: गणित (NCERT MP Board)", paper.left + 16f, paper.top + 56f, 14f, Color.rgb(71, 85, 105), false)
        drawText(c, "प्र.1 पूर्णांकों का गुणनफल ज्ञात कीजिए (1)", paper.left + 16f, paper.top + 92f, 13f, Color.rgb(30, 41, 59), false)
        drawText(c, "प्र.2 भिन्न 3/4 का दशमलव रूप लिखिए (1)", paper.left + 16f, paper.top + 122f, 13f, Color.rgb(30, 41, 59), false)
        drawText(c, "प्र.17 त्रिभुज के कोणों का योग सिद्ध करें (3)", paper.left + 16f, paper.top + 152f, 13f, Color.rgb(30, 41, 59), false)
        drawText(c, "प्र.23 आयत का क्षेत्रफल व परिमाप (5)", paper.left + 16f, paper.top + 182f, 13f, Color.rgb(30, 41, 59), false)
        drawPill(c, paper.left + 18f, paper.bottom - 44f, paper.width() - 36f, 30f, Color.rgb(14, 116, 144), "पृष्ठ 1 • पृष्ठ 2 • पृष्ठ 3 स्कैन ✓")
        drawPill(c, l + 22f, b - 74f, 156f, 44f, Color.rgb(30, 58, 138), "कैमरा फोटो")
        drawPill(c, l + 190f, b - 74f, 156f, 44f, Color.rgb(15, 118, 110), "गैलरी चुनें")

        // Right: Gemini AI Extracted Questions + NCERT LO Auto-Fill Review
        drawCard(c, RectF(splitX + 10f, t, r, b), Color.rgb(240, 253, 250), Color.rgb(15, 118, 110), 2f)
        drawText(c, "✦ Gemini AI स्वतः विश्लेषण एवं LO मैपिंग", splitX + 24f, t + 36f, 19f, Color.rgb(15, 118, 110), true)
        val extracted = listOf(
            Triple("प्र.1 (1 अंक) • M701", "पूर्णांकों का गुणन एवं विभाजन (Integers)", "NCERT अध्याय 1 • बहुविकल्पीय"),
            Triple("प्र.2 (1 अंक) • M702", "भिन्न और दशमलव रूपांतरण (Fractions)", "NCERT अध्याय 2 • रिक्त स्थान"),
            Triple("प्र.17 (3 अंक) • M712", "त्रिभुज के कोण योग गुणधर्म (Triangles)", "NCERT अध्याय 6 • लघु उत्तरीय"),
            Triple("प्र.23 (5 अंक) • M716", "परिमाप और क्षेत्रफल अनुप्रयोग (Area)", "NCERT अध्याय 9 • दीर्घ उत्तरीय")
        )
        var ey = t + 58f
        extracted.forEach { (head, loHi, meta) ->
            drawCard(c, RectF(splitX + 22f, ey, r - 18f, ey + 88f), Color.WHITE, Color.rgb(153, 246, 228), 1.5f)
            drawText(c, "☑ $head", splitX + 34f, ey + 28f, 16f, Color.rgb(30, 58, 138), true)
            drawText(c, "LO: $loHi", splitX + 34f, ey + 52f, 14.5f, Color.rgb(21, 128, 61), true)
            drawText(c, meta, splitX + 34f, ey + 74f, 13.5f, Color.rgb(100, 116, 139), false)
            ey += 96f
        }
        drawPill(c, splitX + 24f, b - 54f, r - splitX - 44f, 40f, Color.rgb(21, 128, 61), "1-टैप स्वतः भरें: प्रश्नपत्र + LO मास्टर सहेजें")
    }

    private fun drawCompetencyHpcScreen(c: Canvas, l: Float, t: Float, r: Float, b: Float) {
        drawKpiRow(
            c, l, t, r,
            listOf(
                Triple("मौखिक (Oral)", "Reading & Viva", Color.rgb(30, 58, 138)),
                Triple("लिखित (Written)", "Concept Test", Color.rgb(124, 58, 237)),
                Triple("पठन / श्रवण", "Read & Listen", Color.rgb(15, 118, 110)),
                Triple("प्रायोगिक / अवलोकन", "Practical & Obs", Color.rgb(217, 119, 6))
            )
        )
        val top = t + 116f
        drawCard(c, RectF(l, top, r, b), Color.WHITE, Color.rgb(15, 118, 110), 2f)
        drawText(c, "विद्यार्थी समग्र प्रगति रिपोर्ट (Holistic Progress Card • कक्षा 1–8)", l + 20f, top + 36f, 20f, Color.rgb(15, 118, 110), true)
        val competencies = listOf(
            Triple("धाराप्रवाह पठन एवं बोध (Reading Comprehension)", "दक्षता प्राप्त (Achieved)", Color.rgb(21, 128, 61)),
            Triple("संख्यात्मक संक्रियाएँ एवं तर्क (Numeracy & Logic)", "आंशिक प्राप्त (Partial)", Color.rgb(217, 119, 6)),
            Triple("वैज्ञानिक अवलोकन एवं प्रयोग (Practical Activity)", "दक्षता प्राप्त (Achieved)", Color.rgb(21, 128, 61)),
            Triple("लिखित अभिव्यक्ति एवं वर्तनी (Written Expression)", "सुधार आवश्यक (Support)", Color.rgb(220, 38, 38))
        )
        var y = top + 64f
        competencies.forEach { (comp, badge, clr) ->
            drawCard(c, RectF(l + 18f, y, r - 18f, y + 62f), Color.rgb(248, 250, 252), clr, 1.5f)
            drawText(c, comp, l + 32f, y + 38f, 17f, Color.rgb(15, 23, 42), true)
            drawPill(c, r - 250f, y + 15f, 218f, 32f, clr, badge)
            y += 74f
        }
        drawPill(c, l + 18f, b - 52f, 270f, 36f, Color.rgb(30, 58, 138), "समग्र प्रगति कार्ड (HPC PDF)")
        drawPill(c, l + 306f, b - 52f, 290f, 36f, Color.rgb(220, 38, 38), "विशेष सहयोग सूची (Remedial)")
    }

    private fun drawBirthdayStudioScreen(c: Canvas, l: Float, t: Float, r: Float, b: Float) {
        val splitX = l + (r - l) * 0.48f
        // Left: Birthday Hub + Hindi/English Pre-Messages
        drawCard(c, RectF(l, t, splitX - 10f, b), Color.rgb(253, 242, 248), Color.rgb(219, 39, 119), 2f)
        drawText(c, "🎂 आज के जन्मदिन एवं बधाई टैब", l + 16f, t + 36f, 19f, Color.rgb(190, 24, 93), true)
        drawCard(c, RectF(l + 16f, t + 56f, splitX - 26f, t + 148f), Color.WHITE, Color.rgb(244, 114, 182), 1.5f)
        drawText(c, "रिद्धिमा सोनी (कक्षा 6-A) • विद्यार्थी", l + 28f, t + 88f, 17f, Color.rgb(15, 23, 42), true)
        drawPill(c, l + 28f, t + 104f, 150f, 30f, Color.rgb(21, 128, 61), "हिंदी बधाई भेजें")
        drawPill(c, l + 190f, t + 104f, 165f, 30f, Color.rgb(30, 58, 138), "English Wish")

        drawCard(c, RectF(l + 16f, t + 168f, splitX - 26f, t + 332f), Color.WHITE, Color.rgb(203, 213, 225), 1.5f)
        drawText(c, "प्री-लिखित द्विभाषी बधाई संदेश:", l + 28f, t + 196f, 16f, Color.rgb(30, 58, 138), true)
        drawText(c, "हिंदी: जन्मदिन की हार्दिक शुभकामनाएँ! उज्ज्वल भविष्य...", l + 28f, t + 228f, 14f, Color.rgb(51, 65, 85), false)
        drawText(c, "English: Warm Birthday Wishes from Sandipani...", l + 28f, t + 258f, 14f, Color.rgb(51, 65, 85), false)
        drawPill(c, l + 28f, t + 282f, 250f, 32f, Color.rgb(100, 116, 139), "सूचना खारिज करें (Dismiss ✓)")

        drawText(c, "✓ विद्यार्थी व स्टाफ दोनों के जन्मदिन स्वतः अलर्ट", l + 16f, b - 24f, 15f, Color.rgb(157, 23, 77), true)

        // Right: Branded Birthday Poster Preview
        drawCard(c, RectF(splitX + 10f, t, r, b), Color.rgb(254, 243, 199), Color.rgb(217, 119, 6), 3f)
        c.drawRoundRect(RectF(splitX + 10f, t, r, t + 84f), 14f, 14f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(30, 58, 138) })
        drawText(c, "✨ जन्मदिन की हार्दिक शुभकामनाएँ ✨", splitX + 32f, t + 40f, 20f, Color.rgb(254, 240, 138), true)
        drawText(c, "SVBP सांदीपनि विद्यालय, शाजापुर", splitX + 76f, t + 68f, 16f, Color.WHITE, false)
        c.drawCircle(splitX + (r - splitX) / 2f, t + 195f, 68f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
        c.drawCircle(splitX + (r - splitX) / 2f, t + 195f, 64f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(219, 39, 119); style = Paint.Style.STROKE; strokeWidth = 5f })
        drawText(c, "HAPPY", splitX + (r - splitX) / 2f - 42f, t + 190f, 22f, Color.rgb(190, 24, 93), true)
        drawText(c, "BIRTHDAY!", splitX + (r - splitX) / 2f - 58f, t + 218f, 21f, Color.rgb(30, 58, 138), true)
        drawText(c, "आधिकारिक स्कूल लोगो + छात्र फोटो", splitX + 70f, t + 310f, 17f, Color.rgb(120, 53, 15), true)
        drawText(c, "Optional Poster • Hindi / English Theme", splitX + 54f, t + 340f, 15f, Color.rgb(146, 64, 14), false)
        drawPill(c, splitX + 34f, b - 56f, r - splitX - 68f, 38f, Color.rgb(21, 128, 61), "पोस्टर डाउनलोड / WhatsApp शेयर")
    }

    private fun drawAcademicAiChatScreen(c: Canvas, l: Float, t: Float, r: Float, b: Float) {
        val splitX = l + (r - l) * 0.48f
        drawCard(c, RectF(l, t, splitX - 10f, b), Color.rgb(248, 250, 252), Color.rgb(67, 56, 202), 2f)
        drawText(c, "📚 गृहकार्य एवं डिजिटल नोटिस बोर्ड", l + 16f, t + 36f, 19f, Color.rgb(67, 56, 202), true)
        val cards = listOf(
            Triple("अभिभावक बैठक (PTM) सूचना", "Expiry: 7 दिन • सभी कक्षाएँ", Color.rgb(30, 58, 138)),
            Triple("प्रतिभा पर्व समय-सारणी", "Infinite Pin • कक्षा 3–8", Color.rgb(217, 119, 6)),
            Triple("कक्षा 8 गणित गृहकार्य", "अध्याय 6 प्रश्नावली • PDF संलग्न", Color.rgb(21, 128, 61))
        )
        var y = t + 58f
        cards.forEach { (title, meta, clr) ->
            drawCard(c, RectF(l + 16f, y, splitX - 24f, y + 92f), Color.WHITE, clr, 1.8f)
            drawText(c, title, l + 28f, y + 34f, 17f, clr, true)
            drawText(c, meta, l + 28f, y + 64f, 15f, Color.rgb(71, 85, 105), false)
            y += 108f
        }

        // Right: Gemini AI Chat Assistant
        drawCard(c, RectF(splitX + 10f, t, r, b), Color.rgb(238, 242, 255), Color.rgb(30, 58, 138), 2f)
        drawText(c, "✦ Gemini AI स्मार्ट स्कूल सहायक", splitX + 24f, t + 36f, 19f, Color.rgb(30, 58, 138), true)
        drawCard(c, RectF(splitX + 60f, t + 62f, r - 18f, t + 126f), Color.rgb(30, 58, 138), Color.rgb(30, 58, 138), 1f)
        drawText(c, "कक्षा 7 कम उपस्थिति हेतु WhatsApp संदेश लिखें", splitX + 74f, t + 100f, 15f, Color.WHITE, true)
        drawCard(c, RectF(splitX + 22f, t + 146f, r - 36f, t + 318f), Color.WHITE, Color.rgb(165, 180, 252), 1.8f)
        drawText(c, "नमस्ते अभिभावक जी, सांदीपनि विद्यालय शाजापुर...", splitX + 34f, t + 180f, 15f, Color.rgb(15, 23, 42), true)
        drawText(c, "• लाइव स्कूल उपस्थिति सारांश", splitX + 34f, t + 216f, 14.5f, Color.rgb(71, 85, 105), false)
        drawText(c, "• शाजापुर बस रूट व Google Maps मार्गदर्शन", splitX + 34f, t + 246f, 14.5f, Color.rgb(71, 85, 105), false)
        drawText(c, "• हिंदी / English में तुरंत तैयार नोटिस", splitX + 34f, t + 276f, 14.5f, Color.rgb(71, 85, 105), false)
        drawPill(c, splitX + 24f, b - 54f, r - splitX - 44f, 36f, Color.rgb(21, 128, 61), "1-टैप कॉपी / WhatsApp शेयर")
    }

    private fun drawReportsCenterScreen(c: Canvas, l: Float, t: Float, r: Float, b: Float) {
        val reports = listOf(
            Triple("मासिक 1–31 उपस्थिति रजिस्टर", "Official A4 Landscape PDF", Color.rgb(30, 58, 138)),
            Triple("सेक्शन / कक्षा / जेंडर नामांकन", "Class-Section-Gender Report", Color.rgb(29, 78, 216)),
            Triple("प्रतिभा पर्व 3-पेज विश्लेषण PDF", "Sheet 1, Sheet 2 & Remedial", Color.rgb(15, 118, 110)),
            Triple("विद्यार्थी समग्र प्रगति कार्ड (HPC)", "Holistic Competency PDF", Color.rgb(124, 58, 237)),
            Triple("कम उपस्थिति (<70%) नोटिस PDF", "Parent Warning & Escalation", Color.rgb(220, 38, 38)),
            Triple("ब्रांडेड QR ID कार्ड व PPTX डेक", "Single-Logo Official Standard", Color.rgb(217, 119, 6))
        )
        val cols = 2
        val gapX = 16f
        val gapY = 16f
        val cw = (r - l - gapX) / cols
        val ch = (b - t - gapY * 2 - 58f) / 3
        reports.forEachIndexed { i, (title, sub, clr) ->
            val col = i % cols
            val row = i / cols
            val x = l + col * (cw + gapX)
            val y = t + row * (ch + gapY)
            drawCard(c, RectF(x, y, x + cw, y + ch), Color.WHITE, clr, 2f)
            drawText(c, title, x + 18f, y + 40f, 18f, clr, true)
            drawText(c, sub, x + 18f, y + 68f, 15f, Color.rgb(71, 85, 105), false)
            drawPill(c, x + 18f, y + ch - 40f, 115f, 28f, clr, "PDF एक्सपोर्ट")
            drawPill(c, x + 144f, y + ch - 40f, 125f, 28f, Color.rgb(21, 128, 61), "Excel / CSV")
        }
        drawCard(c, RectF(l, b - 48f, r, b), Color.rgb(15, 23, 42), Color.rgb(245, 158, 11), 2f)
        drawText(c, "✓ सभी रिपोर्ट्स एवं ID कार्ड में एकसमान आधिकारिक SVBP सांदीपनि लोगो मानक", l + 24f, b - 18f, 17f, Color.rgb(254, 240, 138), true)
    }

    private fun drawRbacSecurityScreen(c: Canvas, l: Float, t: Float, r: Float, b: Float) {
        val roles = listOf(
            Triple("सुपर एडमिन (Super Admin)", "पूर्ण विद्यालय नियंत्रण, थ्रेशोल्ड, लॉक ओवरराइड", Color.rgb(190, 18, 60)),
            Triple("प्राचार्य / एडमिन (Principal)", "स्टाफ स्वीकृति, परीक्षा/पत्रक अनुमोदन, PPTX/PDF", Color.rgb(30, 58, 138)),
            Triple("कक्षा शिक्षक (Class Teacher)", "आवंटित कक्षा उपस्थिति, छात्र सूची, मासिक PDF", Color.rgb(21, 128, 61)),
            Triple("विषय शिक्षक (Subject Teacher)", "प्रतिभा पर्व, AI स्कैन, दक्षता मूल्यांकन, समय-सारणी", Color.rgb(124, 58, 237)),
            Triple("बस चालक / कंडक्टर / प्रभारी", "प्रातः पिकअप एवं दोपहर प्रस्थान उपस्थिति व GPS", Color.rgb(217, 119, 6)),
            Triple("विद्यार्थी / अभिभावक (Parent)", "स्वयं की उपस्थिति, नोटिस, ID कार्ड व बस रूट", Color.rgb(15, 118, 110))
        )
        var y = t
        val rowH = (b - t - 60f) / roles.size - 10f
        roles.forEach { (role, scope, clr) ->
            drawCard(c, RectF(l, y, r, y + rowH), Color.WHITE, clr, 2f)
            c.drawRoundRect(RectF(l, y, l + 12f, y + rowH), 6f, 6f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = clr })
            drawText(c, role, l + 26f, y + rowH * 0.48f, 18f, clr, true)
            drawText(c, scope, l + 360f, y + rowH * 0.48f, 15.5f, Color.rgb(51, 65, 85), false)
            y += rowH + 10f
        }
        drawPill(c, l, b - 44f, r - l, 40f, Color.rgb(15, 23, 42), "Google Sign-In (Credential Manager) • Firebase App Check • Zero-Trust Rules • Offline Cache")
    }

    private fun drawMpbseExams912Screen(c: Canvas, l: Float, t: Float, r: Float, b: Float) {
        drawKpiRow(
            c, l, t, r,
            listOf(
                Triple("संकाय 9–12", "PCM • PCB • Com • Arts", Color.rgb(30, 58, 138)),
                Triple("Best of 5", "MPBSE Auto Result", Color.rgb(21, 128, 61)),
                Triple("Basic / Std", "Class 10 Maths Tag", Color.rgb(124, 58, 237)),
                Triple("CCLE / UMANG", "Co-Scholastic A+–D", Color.rgb(217, 119, 6))
            )
        )
        val midTop = t + 114f
        val leftR = RectF(l, midTop, l + (r - l) * 0.52f, b - 54f)
        val rightR = RectF(leftR.right + 14f, midTop, r, b - 54f)
        drawCard(c, leftR, Color.WHITE, Color.rgb(30, 58, 138), 2f)
        drawText(c, "MPBSE 11–12 संकाय एवं विषय समूह", leftR.left + 16f, leftR.top + 34f, 18f, Color.rgb(30, 58, 138), true)
        val streams = listOf(
            "• Science (PCM / PCB / PCMB) + AI / NSQF",
            "• Commerce (Accountancy, Business, Econ)",
            "• Arts / Humanities (History, Pol Sci, Geo, Soc)",
            "• Agriculture & Home Science + Vocational",
            "• 70 Theory + 30 Practical / 75+25 Split Marks"
        )
        var sy = leftR.top + 70f
        streams.forEach { s ->
            drawText(c, s, leftR.left + 16f, sy, 15.5f, Color.rgb(30, 41, 59), false)
            sy += 44f
        }

        drawCard(c, rightR, Color.rgb(248, 250, 252), Color.rgb(15, 118, 110), 2f)
        drawText(c, "आधिकारिक MP Board A4 अंकसूची", rightR.left + 16f, rightR.top + 34f, 18f, Color.rgb(15, 118, 110), true)
        drawPill(c, rightR.left + 16f, rightR.top + 56f, 155f, 30f, Color.rgb(21, 128, 61), "Theory + Practical")
        drawPill(c, rightR.left + 182f, rightR.top + 56f, 145f, 30f, Color.rgb(124, 58, 237), "Best-of-5 Auto")
        drawText(c, "✓ 1st/2nd/3rd Division • Distinction (75%+)", rightR.left + 16f, rightR.top + 124f, 15f, Color.rgb(30, 41, 59), true)
        drawText(c, "✓ Supplementary (1–2 Subjects) Auto Flag", rightR.left + 16f, rightR.top + 162f, 15f, Color.rgb(30, 41, 59), false)
        drawText(c, "✓ Single-Student & Class Bulk A4 PDF Print", rightR.left + 16f, rightR.top + 200f, 15f, Color.rgb(30, 41, 59), false)
        drawText(c, "✓ Principal Seal, Photo & Verification QR", rightR.left + 16f, rightR.top + 238f, 15f, Color.rgb(30, 41, 59), false)

        drawPill(c, l, b - 42f, r - l, 38f, Color.rgb(15, 23, 42), "MPBSE High School (9–10) & Higher Secondary (11–12) • Full Hindi/English Bilingual Engine")
    }

    private fun drawDpiPreBoardTimetableScreen(c: Canvas, l: Float, t: Float, r: Float, b: Float) {
        drawCard(c, RectF(l, t, r, t + 86f), Color.rgb(239, 246, 255), Color.rgb(30, 58, 138), 2.2f)
        drawText(c, "DPI म.प्र. प्रीबोर्ड परीक्षा समय-सारिणी 2026–27 (परिशिष्ट-2)", l + 18f, t + 32f, 19f, Color.rgb(30, 58, 138), true)
        drawPill(c, l + 18f, t + 46f, 250f, 28f, Color.rgb(30, 58, 138), "● समय: प्रातः 11:00 से 2:00 तक")
        drawPill(c, l + 280f, t + 46f, 195f, 28f, Color.rgb(21, 128, 61), "● रिपोर्टिंग: 10:30 AM")
        drawPill(c, l + 488f, t + 46f, 220f, 28f, Color.rgb(217, 119, 6), "● Glowing Shift Badge")

        val rows = listOf(
            Triple("09.01.2027 (शनिवार)", "कक्षा 12वीं: अंग्रेज़ी (English)", "UPCOMING"),
            Triple("11.01.2027 (सोमवार)", "10वीं: अंग्रेज़ी  |  12वीं: भौतिक/अर्थशास्त्र/एनिमल हसबैण्डरी", "TODAY ●"),
            Triple("16.01.2027 (शनिवार)", "10वीं: गणित (Basic/Standard)  |  12वीं: रसायन/इतिहास/लेखाशास्त्र", "UPCOMING"),
            Triple("20.01.2027 (बुधवार)", "10वीं: NSQF / AI  |  12वीं: हिन्दी (Hindi)", "UPCOMING"),
            Triple("22.01.2027 (शुक्रवार)", "12वीं: एन.एस.क्यू.एफ. के समस्त विषय / ए.आई.", "UPCOMING")
        )
        var y = t + 102f
        val rowH = (b - y - 54f) / rows.size - 8f
        rows.forEachIndexed { idx, (dt, subj, badge) ->
            val clr = if (idx == 1) Color.rgb(21, 128, 61) else Color.rgb(30, 58, 138)
            drawCard(c, RectF(l, y, r, y + rowH), if (idx == 1) Color.rgb(236, 253, 245) else Color.WHITE, clr, 2f)
            drawText(c, dt, l + 16f, y + rowH * 0.42f, 16f, clr, true)
            drawText(c, subj, l + 16f, y + rowH * 0.78f, 15f, Color.rgb(30, 41, 59), false)
            drawPill(c, r - 128f, y + (rowH - 26f) / 2f, 114f, 26f, clr, badge)
            y += rowH + 8f
        }
        drawPill(c, l, b - 42f, r - l, 38f, Color.rgb(15, 23, 42), "7 Exam Categories • Gap-Days Auto-Scheduler • Holiday Reschedule • Animated UI • A4 Notice PDF")
    }

    private fun drawAdmitCardQrGateScreen(c: Canvas, l: Float, t: Float, r: Float, b: Float) {
        val midX = l + (r - l) * 0.48f
        // Left: Student Admit Card Preview
        drawCard(c, RectF(l, t, midX - 8f, b - 54f), Color.WHITE, Color.rgb(30, 58, 138), 2.2f)
        drawText(c, "प्रवेश पत्र (ADMIT CARD 2026–27)", l + 16f, t + 34f, 18f, Color.rgb(30, 58, 138), true)
        drawText(c, "रोल नं.: 2610A001 • कक्ष: Room 01 • सीट #5", l + 16f, t + 66f, 15f, Color.rgb(15, 118, 110), true)
        drawText(c, "• छात्र फोटो + आधिकारिक QR सत्यापन कोड", l + 16f, t + 108f, 15f, Color.rgb(30, 41, 59), false)
        drawText(c, "• केवल पंजीकृत संकाय व Basic/Std गणित", l + 16f, t + 144f, 15f, Color.rgb(30, 41, 59), false)
        drawText(c, "• 75% उपस्थिति नियम + प्राचार्य Hold/Allow", l + 16f, t + 180f, 15f, Color.rgb(30, 41, 59), false)
        drawText(c, "• 2-per-A4 (कटिंग लाइन) व फुल-पेज PDF", l + 16f, t + 216f, 15f, Color.rgb(30, 41, 59), false)
        drawText(c, "• तिथि-वार कक्ष व पर्यवेक्षक ड्यूटी मांग PDF", l + 16f, t + 252f, 15f, Color.rgb(30, 41, 59), false)
        drawPill(c, l + 16f, b - 102f, 180f, 30f, Color.rgb(30, 58, 138), "2-per-A4 Bulk PDF")
        drawPill(c, l + 206f, b - 102f, 165f, 30f, Color.rgb(21, 128, 61), "Student Self-View")

        // Right: Teacher Live CameraX QR Entry Gate Scanner
        drawCard(c, RectF(midX + 8f, t, r, b - 54f), Color.rgb(15, 23, 42), Color.rgb(16, 185, 129), 2.5f)
        drawText(c, "लाइव कक्ष प्रवेश QR स्कैनर (CameraX + ML Kit)", midX + 24f, t + 34f, 17f, Color.rgb(110, 231, 183), true)
        drawCard(c, RectF(midX + 24f, t + 52f, r - 16f, t + 150f), Color.rgb(6, 78, 59), Color.rgb(52, 211, 153), 2f)
        drawText(c, "✓ प्रवेश स्वीकृत (VERIFIED ENTRY)", midX + 38f, t + 86f, 17f, Color.WHITE, true)
        drawText(c, "Room 01 • Seat #5 • गणित (Basic) • उप. 89%", midX + 38f, t + 118f, 14.5f, Color.rgb(209, 250, 229), false)
        drawCard(c, RectF(midX + 24f, t + 166f, r - 16f, t + 236f), Color.rgb(120, 53, 15), Color.rgb(251, 191, 36), 1.8f)
        drawText(c, "⚠ गलत कक्ष चेतावनी (Wrong Room -> Room 03)", midX + 38f, t + 208f, 14.5f, Color.rgb(254, 243, 199), true)
        drawCard(c, RectF(midX + 24f, t + 250f, r - 16f, t + 320f), Color.rgb(127, 29, 29), Color.rgb(248, 113, 113), 1.8f)
        drawText(c, "✕ प्रवेश रोका गया (ON HOLD <75% / Principal)", midX + 38f, t + 292f, 14.5f, Color.rgb(254, 226, 226), true)
        drawText(c, "Torch • Haptic/Audio Beep • Manual Roll Lookup • Live Gate Log", midX + 24f, b - 74f, 13.5f, Color.rgb(203, 213, 225), false)

        drawPill(c, l, b - 42f, r - l, 38f, Color.rgb(21, 128, 61), "Zero Proxy Entry • Instant Student Photo Verification • Real-Time Room Check-In Counter")
    }

    private fun drawThemesVicoSuperAdminScreen(c: Canvas, l: Float, t: Float, r: Float, b: Float) {
        // Top Row: 5 Eye-Friendly Themes
        val themes = listOf(
            Triple("Classic Light", "Royal Navy", Color.rgb(30, 58, 138)),
            Triple("Warm Sepia", "Low Blue-Light", Color.rgb(146, 64, 14)),
            Triple("Midnight Dark", "Night Slate", Color.rgb(15, 23, 42)),
            Triple("Emerald Green", "Calm Sage", Color.rgb(5, 122, 85)),
            Triple("Oceanic Teal", "High Clarity", Color.rgb(14, 116, 144))
        )
        val gap = 10f
        val tw = (r - l - gap * 4) / 5f
        themes.forEachIndexed { i, (name, sub, clr) ->
            val x = l + i * (tw + gap)
            drawCard(c, RectF(x, t, x + tw, t + 86f), Color.WHITE, clr, 2.2f)
            c.drawRoundRect(RectF(x, t, x + tw, t + 14f), 8f, 8f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = clr })
            drawText(c, name, x + 10f, t + 46f, 15f, clr, true)
            drawText(c, sub, x + 10f, t + 70f, 13f, Color.rgb(71, 85, 105), false)
        }

        val midTop = t + 104f
        val midX = l + (r - l) * 0.50f
        // Bottom-Left: Vico Performance Trend & Grade Distribution
        drawCard(c, RectF(l, midTop, midX - 8f, b - 54f), Color.WHITE, Color.rgb(14, 116, 144), 2f)
        drawText(c, "Vico ग्राफ़: प्रदर्शन ट्रेंड व ग्रेड वितरण", l + 16f, midTop + 34f, 17.5f, Color.rgb(14, 116, 144), true)
        val barHeights = listOf(0.85f, 0.92f, 0.78f, 0.62f, 0.45f, 0.22f)
        val barLabels = listOf("A+", "A", "B", "C", "D", "E")
        val barColors = listOf(Color.rgb(21, 128, 61), Color.rgb(15, 118, 110), Color.rgb(29, 78, 216), Color.rgb(217, 119, 6), Color.rgb(234, 88, 12), Color.rgb(220, 38, 38))
        val chartBaseY = b - 96f
        val chartMaxH = 155f
        barHeights.forEachIndexed { idx, frac ->
            val bx = l + 24f + idx * 62f
            val bh = chartMaxH * frac
            c.drawRoundRect(RectF(bx, chartBaseY - bh, bx + 42f, chartBaseY), 8f, 8f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = barColors[idx] })
            drawText(c, barLabels[idx], bx + 11f, chartBaseY + 24f, 14.5f, Color.rgb(30, 41, 59), true)
        }

        // Bottom-Right: Super Admin Governance Console
        drawCard(c, RectF(midX + 8f, midTop, r, b - 54f), Color.rgb(248, 250, 252), Color.rgb(190, 18, 60), 2f)
        drawText(c, "Super Admin कंसोल (Deelip Jaiswal)", midX + 24f, midTop + 34f, 17.5f, Color.rgb(190, 18, 60), true)
        val controls = listOf(
            "✓ 8-Role Dynamic Permission Matrix (Live Sync)",
            "✓ Principal & Vice Principal Appointment Control",
            "✓ Test-Lab Guard & Full-Width Notification Hub",
            "✓ App Zoom (85–150%) & School Default Theme",
            "✓ Exclusive Super Admin 33-Slide PPTX Studio"
        )
        var cy = midTop + 72f
        controls.forEach { line ->
            drawText(c, line, midX + 24f, cy, 14.5f, Color.rgb(30, 41, 59), false)
            cy += 42f
        }

        drawPill(c, l, b - 42f, r - l, 38f, Color.rgb(15, 23, 42), "Zero-Flicker Local + Firestore Theme Sync • Vico Charts • Exclusive Super Admin Controls")
    }

    private fun drawVicePrincipalNotificationsScreen(c: Canvas, l: Float, t: Float, r: Float, b: Float) {
        drawKpiRow(
            c, l, t, r,
            listOf(
                Triple("उप-प्राचार्य नियुक्ति", "Wing-Scoped Role", Color.rgb(124, 58, 237)),
                Triple("विंग प्रभारी नियंत्रण", "Primary / Middle / HS", Color.rgb(30, 58, 138)),
                Triple("सूचना केंद्र UI", "Full-Width Card Title", Color.rgb(14, 116, 144)),
                Triple("Test-Lab गार्ड", "Bot Auto-Quarantine", Color.rgb(190, 18, 60))
            )
        )
        val top = t + 114f
        val splitX = l + (r - l) * 0.48f
        // Left: Vice Principal & Wing Governance
        drawCard(c, RectF(l, top, splitX - 10f, b - 54f), Color.rgb(245, 243, 255), Color.rgb(124, 58, 237), 2.2f)
        drawText(c, "उप-प्राचार्य (Vice Principal) विंग प्रबंधन", l + 16f, top + 34f, 17.5f, Color.rgb(91, 33, 182), true)
        val vpItems = listOf(
            Triple("Wing Scope: Classes 1–5 (प्राथमिक)", "Active Term • Audit Logged", Color.rgb(15, 118, 110)),
            Triple("Wing Scope: Classes 6–8 (माध्यमिक)", "Approval + Timetable Scope", Color.rgb(29, 78, 216)),
            Triple("Wing Scope: Classes 9–12 (उ.मा.)", "MPBSE & Counseling Review", Color.rgb(124, 58, 237))
        )
        var vy = top + 58f
        vpItems.forEach { (head, sub, clr) ->
            drawCard(c, RectF(l + 16f, vy, splitX - 24f, vy + 78f), Color.WHITE, clr, 1.8f)
            drawText(c, head, l + 28f, vy + 32f, 15.0f, clr, true)
            drawText(c, sub, l + 28f, vy + 58f, 13.5f, Color.rgb(71, 85, 105), false)
            vy += 90f
        }

        // Right: Notification Center + Test-Lab Guard
        drawCard(c, RectF(splitX + 10f, top, r, b - 54f), Color.WHITE, Color.rgb(190, 18, 60), 2.2f)
        drawText(c, "सूचना केंद्र (Notifications Center & Guard)", splitX + 24f, top + 34f, 17.5f, Color.rgb(190, 18, 60), true)
        drawCard(c, RectF(splitX + 22f, top + 54f, r - 20f, top + 168f), Color.rgb(239, 246, 255), Color.rgb(29, 78, 216), 1.8f)
        drawPill(c, splitX + 34f, top + 66f, 145f, 22f, Color.rgb(217, 119, 6), "PENDING APPROVAL")
        drawText(c, "New Teacher Registration Pending Approval", splitX + 34f, top + 118f, 15.5f, Color.rgb(15, 23, 42), true)
        drawText(c, "Full-width wrapping • Approve / Reject / Custom Expiry", splitX + 34f, top + 146f, 13.5f, Color.rgb(71, 85, 105), false)

        drawCard(c, RectF(splitX + 22f, top + 184f, r - 20f, b - 68f), Color.rgb(254, 242, 242), Color.rgb(190, 18, 60), 1.8f)
        drawPill(c, splitX + 34f, top + 196f, 128f, 22f, Color.rgb(190, 18, 60), "TEST LAB BOT")
        drawText(c, "@cloudtestlabaccounts.com / Crawler Blocked", splitX + 34f, top + 246f, 15.0f, Color.rgb(153, 27, 27), true)
        drawText(c, "Keeps live Teacher Approval Queue 100% clean for real staff", splitX + 34f, top + 274f, 13.0f, Color.rgb(71, 85, 105), false)

        drawPill(c, l, b - 42f, r - l, 38f, Color.rgb(91, 33, 182), "Clean Approval Queue • Non-Breaking Full-Width Alerts • Vice Principal Wing Governance")
    }

    private fun drawPsychometricCounselingScreen(c: Canvas, l: Float, t: Float, r: Float, b: Float) {
        drawKpiRow(
            c, l, t, r,
            listOf(
                Triple("अभिरुचि परीक्षण", "Aptitude & Interest", Color.rgb(14, 116, 144)),
                Triple("करियर परामर्श", "Counseling Notes", Color.rgb(124, 58, 237)),
                Triple("PTM ट्रैकर", "Parent Meeting Log", Color.rgb(21, 128, 61)),
                Triple("सुपर एडमिन RBAC", "Case-Insensitive Save", Color.rgb(180, 83, 9))
            )
        )
        val top = t + 114f
        val splitX = l + (r - l) * 0.50f
        // Left: Psychometric Assessment Dimensions
        drawCard(c, RectF(l, top, splitX - 10f, b - 54f), Color.rgb(240, 253, 250), Color.rgb(15, 118, 110), 2.2f)
        drawText(c, "मनोवैज्ञानिक मूल्यांकन एवं संकाय सुझाव (9–12)", l + 16f, top + 34f, 17.5f, Color.rgb(15, 118, 110), true)
        val traits = listOf(
            Triple("Scientific & Analytical (विज्ञान)", 0.88f, Color.rgb(29, 78, 216)),
            Triple("Commerce & Numeric (वाणिज्य)", 0.74f, Color.rgb(21, 128, 61)),
            Triple("Creative & Humanities (कला/साहित्य)", 0.66f, Color.rgb(124, 58, 237)),
            Triple("Social & Leadership (नेतृत्व/कौशल)", 0.82f, Color.rgb(217, 119, 6))
        )
        var ty = top + 58f
        traits.forEach { (label, frac, clr) ->
            drawText(c, label, l + 20f, ty + 20f, 14.5f, Color.rgb(30, 41, 59), true)
            c.drawRoundRect(RectF(l + 20f, ty + 30f, splitX - 30f, ty + 48f), 8f, 8f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(226, 232, 240) })
            val barW = (splitX - 50f - l) * frac
            c.drawRoundRect(RectF(l + 20f, ty + 30f, l + 20f + barW, ty + 48f), 8f, 8f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = clr })
            ty += 70f
        }

        // Right: Counseling Case Notes & PTM Sheet
        drawCard(c, RectF(splitX + 10f, top, r, b - 54f), Color.WHITE, Color.rgb(124, 58, 237), 2.2f)
        drawText(c, "काउंसलिंग केस नोट्स व PTM रिकॉर्ड", splitX + 24f, top + 34f, 17.5f, Color.rgb(91, 33, 182), true)
        val notes = listOf(
            "✓ psychometric_tests & student_psychometric_results Sync",
            "✓ Confidential counseling_case_notes (Role Protected)",
            "✓ ptm_counseling_records: Parent Feedback & Action",
            "✓ Zoomable Bilingual A4 Report PDF + Signature Block"
        )
        var ny = top + 72f
        notes.forEach { item ->
            drawCard(c, RectF(splitX + 24f, ny, r - 24f, ny + 52f), Color.rgb(248, 250, 252), Color.rgb(203, 213, 225), 1.5f)
            drawText(c, item, splitX + 36f, ny + 32f, 14.0f, Color.rgb(30, 41, 59), false)
            ny += 64f
        }
        drawPill(c, l, b - 42f, r - l, 38f, Color.rgb(14, 116, 144), "NEP 2020 Holistic Career Guidance • Super Admin & Counselor Permission Parity")
    }

    private fun drawAppZoomOfflineReportsScreen(c: Canvas, l: Float, t: Float, r: Float, b: Float) {
        drawKpiRow(
            c, l, t, r,
            listOf(
                Triple("ऐप ज़ूम (85–150%)", "Full-App Scale Sync", Color.rgb(29, 78, 216)),
                Triple("पिंच ज़ूम (1x–3x)", "Double-Tap & Pan", Color.rgb(15, 118, 110)),
                Triple("ज़िरो-हैंग ऑफ़लाइन", "Local Save + Cache", Color.rgb(21, 128, 61)),
                Triple("क्लास टीचर रिपोर्ट्स", "Minority & Register", Color.rgb(217, 119, 6))
            )
        )
        val top = t + 114f
        val splitX = l + (r - l) * 0.48f
        // Left: Global App Zoom & Pinch Controls
        drawCard(c, RectF(l, top, splitX - 10f, b - 54f), Color.rgb(239, 246, 255), Color.rgb(29, 78, 216), 2.2f)
        drawText(c, "संपूर्ण ऐप डिस्प्ले ज़ूम व पिंच-टू-ज़ूम", l + 16f, top + 34f, 17.5f, Color.rgb(30, 58, 138), true)
        val presets = listOf("85%", "100%", "115%", "130%", "150%")
        val pw = (splitX - 36f - l) / presets.size
        presets.forEachIndexed { i, p ->
            val px = l + 16f + i * pw
            val active = p == "115%"
            drawPill(c, px, top + 54f, pw - 6f, 34f, if (active) Color.rgb(29, 78, 216) else Color.rgb(100, 116, 139), p)
        }
        val zoomFeatures = listOf(
            "✓ Auth, Gate, Tabs & Sub-Screens Quick Zoom Pill",
            "✓ DataStore + Firestore preferredZoomScale Sync",
            "✓ Pinch (1x–3x) & Floating Pill on Dense Reports",
            "✓ A4 PDF & Print Exports Always Crisp at 100%"
        )
        var zy = top + 116f
        zoomFeatures.forEach { line ->
            drawText(c, line, l + 18f, zy, 14.2f, Color.rgb(30, 41, 59), false)
            zy += 46f
        }

        // Right: Zero-Hang Offline + New Class Reports
        drawCard(c, RectF(splitX + 10f, top, r, b - 54f), Color.rgb(240, 253, 244), Color.rgb(21, 128, 61), 2.2f)
        drawText(c, "ऑफ़लाइन-फ़र्स्ट सिंक व उन्नत रिपोर्ट्स", splitX + 24f, top + 34f, 17.5f, Color.rgb(21, 128, 61), true)
        val offItems = listOf(
            "✓ Instant Local Write + Auto Background Sync",
            "✓ safeGetDocument() Cache Fallback (Zero Toast Error)",
            "✓ Class Teacher Reports + Daily Attendance Register",
            "✓ Minority Auto-Identify & Early Departure Reports"
        )
        var oy = top + 78f
        offItems.forEach { item ->
            drawCard(c, RectF(splitX + 24f, oy, r - 24f, oy + 48f), Color.WHITE, Color.rgb(134, 239, 172), 1.6f)
            drawText(c, item, splitX + 36f, oy + 30f, 13.8f, Color.rgb(20, 83, 45), false)
            oy += 58f
        }

        drawPill(c, l, b - 42f, r - l, 38f, Color.rgb(21, 128, 61), "Full-App Zoom Control • Zero Offline Hang • Class Teacher & Minority Inspection Reports")
    }

    private fun drawAntiFraudGovernanceScreen(c: Canvas, l: Float, t: Float, r: Float, b: Float) {
        drawKpiRow(
            c, l, t, r,
            listOf(
                Triple("SHA-256 वॉटरमार्क", "All PDF/HTML/XLSX", Color.rgb(15, 23, 42)),
                Triple("अंक छेड़छाड़ गार्ड", "0..Max + Reason", Color.rgb(190, 18, 60)),
                Triple("HTTPS-Only लिंक", "No HTTP / RFC1918", Color.rgb(29, 78, 216)),
                Triple("अपरिवर्तनीय लॉग", "security_audit_logs", Color.rgb(21, 128, 61))
            )
        )
        val top = t + 114f
        val splitX = l + (r - l) * 0.50f
        drawCard(c, RectF(l, top, splitX - 10f, b - 54f), Color.rgb(248, 250, 252), Color.rgb(15, 23, 42), 2.2f)
        drawText(c, "निर्यात व अंक अखंडता नियंत्रण", l + 16f, top + 34f, 17.5f, Color.rgb(15, 23, 42), true)
        val leftItems = listOf(
            "✓ Prapatra-1 / 2 / 3 Watermarks + Ref ID",
            "✓ Admit Cards & DPI Pre-Board Stamped",
            "✓ MPBSE Marksheet & Attendance PDFs",
            "✓ Locked Sheet Unlock Requires Reason"
        )
        var ly = top + 76f
        leftItems.forEach { line ->
            drawCard(c, RectF(l + 18f, ly, splitX - 24f, ly + 48f), Color.WHITE, Color.rgb(203, 213, 225), 1.5f)
            drawText(c, line, l + 30f, ly + 30f, 13.8f, Color.rgb(30, 41, 59), false)
            ly += 60f
        }
        drawCard(c, RectF(splitX + 10f, top, r, b - 54f), Color.rgb(254, 242, 242), Color.rgb(190, 18, 60), 2.2f)
        drawText(c, "सुपर एडमिन सुरक्षा अलर्ट ट्रेल", splitX + 24f, top + 34f, 17.5f, Color.rgb(190, 18, 60), true)
        val rightItems = listOf(
            "• SECURITY_EXPORT_BULK (Admin Read)",
            "• MARKSHEET_UNLOCKED (Audit Recorded)",
            "• APPCHECK_VERIFICATION_FAILED",
            "• AI_PRIVACY_REDACTED (Zero PII Leak)"
        )
        var ry = top + 76f
        rightItems.forEach { line ->
            drawCard(c, RectF(splitX + 24f, ry, r - 24f, ry + 48f), Color.WHITE, Color.rgb(252, 165, 165), 1.5f)
            drawText(c, line, splitX + 36f, ry + 30f, 13.6f, Color.rgb(127, 29, 29), true)
            ry += 60f
        }
        drawPill(c, l, b - 42f, r - l, 38f, Color.rgb(15, 23, 42), "Tamper-Evident School Records • Zero Update/Delete Audit Trail • Admin Alert Hub")
    }

    private fun drawPrivacyDpdpCharterScreen(c: Canvas, l: Float, t: Float, r: Float, b: Float) {
        drawKpiRow(
            c, l, t, r,
            listOf(
                Triple("AI प्राइवेसी शील्ड", "On-Device Redact", Color.rgb(15, 118, 110)),
                Triple("बैकअप हार्डनिंग", "DB & Scans Excluded", Color.rgb(29, 78, 216)),
                Triple("निष्क्रिय सत्र लॉक", "30 / 45 / 60 Min", Color.rgb(124, 58, 237)),
                Triple("DPDP Act 2023", "Bilingual Charter", Color.rgb(21, 128, 61))
            )
        )
        val top = t + 114f
        val splitX = l + (r - l) * 0.50f
        drawCard(c, RectF(l, top, splitX - 10f, b - 54f), Color.rgb(240, 253, 250), Color.rgb(15, 118, 110), 2.2f)
        drawText(c, "ऑन-डिवाइस गोपनीयता मास्किंग", l + 16f, top + 34f, 17.5f, Color.rgb(15, 118, 110), true)
        val shields = listOf(
            "✓ Aadhaar / Samagra ID -> [REDACTED]",
            "✓ 10-Digit Phone / Email -> Masked",
            "✓ GPS Coordinates -> Stripped Before AI",
            "✓ Student Names Masked in FLN Prompts"
        )
        var sy = top + 76f
        shields.forEach { item ->
            drawCard(c, RectF(l + 18f, sy, splitX - 24f, sy + 48f), Color.WHITE, Color.rgb(153, 246, 228), 1.5f)
            drawText(c, item, l + 30f, sy + 30f, 13.8f, Color.rgb(17, 94, 89), false)
            sy += 60f
        }
        drawCard(c, RectF(splitX + 10f, top, r, b - 54f), Color.rgb(239, 246, 255), Color.rgb(29, 78, 216), 2.2f)
        drawText(c, "डिवाइस स्वच्छता व सहमति चार्टर", splitX + 24f, top + 34f, 17.5f, Color.rgb(30, 58, 138), true)
        val hygiene = listOf(
            "✓ HTTPS-Only network_security_config",
            "✓ Optional Clear Cache on Sign-Out",
            "✓ Auth & Admin Privacy Charter Modal",
            "✓ Discreet Help: cybercrime.gov.in | 1930"
        )
        var hy = top + 76f
        hygiene.forEach { item ->
            drawCard(c, RectF(splitX + 24f, hy, r - 24f, hy + 48f), Color.WHITE, Color.rgb(191, 219, 254), 1.5f)
            drawText(c, item, splitX + 36f, hy + 30f, 13.8f, Color.rgb(30, 58, 138), false)
            hy += 60f
        }
        drawPill(c, l, b - 42f, r - l, 38f, Color.rgb(15, 118, 110), "Zero Unauthorized Data Sharing • DPDP Act 2023 Aligned • Shared Device Safety")
    }

    private fun drawSecurityVerificationMatrixScreen(c: Canvas, l: Float, t: Float, r: Float, b: Float) {
        drawKpiRow(
            c, l, t, r,
            listOf(
                Triple("App Check रिट्राई", "Pre-Fetch + 1x", Color.rgb(29, 78, 216)),
                Triple("JPEG बजट", "Safe Upload Cap", Color.rgb(15, 118, 110)),
                Triple("सुरक्षित Retry UX", "Pages Preserved", Color.rgb(217, 119, 6)),
                Triple("नियम सत्यापन", "T1–T47 Emulator", Color.rgb(21, 128, 61))
            )
        )
        val top = t + 114f
        drawCard(c, RectF(l, top, r, b - 54f), Color.WHITE, Color.rgb(29, 78, 216), 2.2f)
        drawText(c, "सभी 4 Gemini कॉलर एवं क्लाउड सत्यापन मैट्रिक्स", l + 20f, top + 36f, 18f, Color.rgb(30, 58, 138), true)
        val rows = listOf(
            Triple("AI Paper Scanner", "AppCheckTokenHelper + JPEG Budget + Retry UI", "VERIFIED ✓"),
            Triple("AI FLN Generator", "Name Masking + PII Redact + App Check Retry", "VERIFIED ✓"),
            Triple("AI Lesson Plan", "PII Redact + App Check Pre-Fetch & Retry", "VERIFIED ✓"),
            Triple("School AI Chat", "PII Redact + App Check Pre-Fetch & Retry", "VERIFIED ✓"),
            Triple("Firestore Rules", "audit_logs & security_audit_logs Immutable (T47)", "VERIFIED ✓")
        )
        var ry = top + 64f
        rows.forEach { (mod, detail, status) ->
            drawCard(c, RectF(l + 20f, ry, r - 20f, ry + 50f), Color.rgb(248, 250, 252), Color.rgb(203, 213, 225), 1.4f)
            drawText(c, mod, l + 34f, ry + 31f, 14.5f, Color.rgb(15, 23, 42), true)
            drawText(c, detail, l + 225f, ry + 31f, 13.8f, Color.rgb(71, 85, 105), false)
            drawPill(c, r - 148f, ry + 11f, 114f, 28f, Color.rgb(21, 128, 61), status)
            ry += 60f
        }
        drawPill(c, l, b - 42f, r - l, 38f, Color.rgb(29, 78, 216), "Strict App Check Preserved • Non-Secret Diagnostic Codes • Play Integrity Checklist Ready")
    }

    private fun drawKpiRow(c: Canvas, l: Float, t: Float, r: Float, kpis: List<Triple<String, String, Int>>) {
        val gap = 12f
        val w = (r - l - gap * (kpis.size - 1)) / kpis.size
        kpis.forEachIndexed { idx, (hi, en, clr) ->
            val x = l + idx * (w + gap)
            drawCard(c, RectF(x, t, x + w, t + 96f), Color.WHITE, clr, 2.2f)
            c.drawRoundRect(RectF(x, t, x + w, t + 10f), 8f, 8f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = clr })
            drawText(c, hi, x + 14f, t + 46f, 18f, clr, true)
            drawText(c, en, x + 14f, t + 76f, 15f, Color.rgb(71, 85, 105), false)
        }
    }

    private fun drawCard(c: Canvas, rect: RectF, fill: Int, stroke: Int, strokeW: Float) {
        c.drawRoundRect(rect, 14f, 14f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = fill })
        c.drawRoundRect(rect, 14f, 14f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = stroke
            style = Paint.Style.STROKE
            strokeWidth = strokeW
        })
    }

    private fun drawPill(c: Canvas, x: Float, y: Float, w: Float, h: Float, bg: Int, label: String) {
        c.drawRoundRect(RectF(x, y, x + w, y + h), h / 2f, h / 2f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = bg })
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 14f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        c.drawText(label, x + w / 2f, y + h * 0.68f, p)
    }

    private fun drawText(c: Canvas, text: String, x: Float, y: Float, size: Float, color: Int, bold: Boolean) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            textSize = size
            typeface = Typeface.create(Typeface.DEFAULT, if (bold) Typeface.BOLD else Typeface.NORMAL)
        }
        c.drawText(text, x, y, p)
    }

    private fun parseHex(hex: String, fallback: Int): Int = try {
        Color.parseColor("#${hex.removePrefix("#")}")
    } catch (_: Exception) {
        fallback
    }
}
