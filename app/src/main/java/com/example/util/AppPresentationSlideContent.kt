package com.example.util

import androidx.annotation.DrawableRes
import com.example.R
import com.example.data.model.SCHOOL_FULL_NAME_HI

enum class PresentationExportAction {
    DOWNLOAD_PPTX,
    SHARE_PPTX,
    PREVIEW_PDF,
    DOWNLOAD_PDF
}

/**
 * Language variant for the Application Master Presentation (.pptx & .pdf).
 */
enum class PresentationLanguage(
    val hindiLabel: String,
    val englishLabel: String,
    val fileSuffix: String
) {
    BILINGUAL("हिंदी + English", "Bilingual", "Hindi_English"),
    HINDI("केवल हिंदी", "Hindi Only", "Hindi"),
    ENGLISH("English Only", "English", "English")
}

data class PresentationDeckContext(
    val schoolNameHi: String = SCHOOL_FULL_NAME_HI,
    val schoolNameEn: String = "Sardar Vallabhbhai Patel Sandipani Vidyalaya, Shajapur",
    val academicSession: String = "2026-27",
    val totalStudents: Int = 0,
    val totalClasses: Int = 12,
    val totalTeachers: Int = 0,
    val totalBusRoutes: Int = 0,
    val activeNoticesCount: Int = 0,
    val timetableSlotsCount: Int = 0,
    val language: PresentationLanguage = PresentationLanguage.BILINGUAL
)

data class PresentationWorkflowNode(
    val stepNumber: Int,
    val title: String,
    val detail: String,
    val accentHex: String
)

data class PresentationSlide(
    val slideNumber: Int,
    val badge: String,
    val title: String,
    val subtitle: String,
    val bullets: List<String>,
    val accentHex: String,
    val highlightStrip: String = "",
    @DrawableRes val moduleDrawableRes: Int? = null,
    val screenshotCaption: String = "",
    val workflowNodes: List<PresentationWorkflowNode> = emptyList(),
    val isCoverSlide: Boolean = false,
    val isCreditsSlide: Boolean = false,
    val subModules: List<String> = emptyList(),
    val moduleWorkflowSteps: List<String> = emptyList(),
    val screenshotTemplateKey: String = ""
) {
    val bulletPoints: List<String> get() = bullets
    val audienceTag: String get() = badge
    val hasVisualScreenshot: Boolean get() = screenshotTemplateKey.isNotBlank() || moduleDrawableRes != null
}

/**
 * Complete 33-Slide Bilingual (Hindi + English) Master Deck Catalog covering ALL 22 Modules,
 * 85+ sub-modules, facilities, per-module workflows, anti-fraud & DPDP Act 2023 security controls,
 * high-resolution UI screenshots, stakeholder benefits, and creator credit for SVBP Sandipani Vidyalaya, Shajapur.
 */
object AppPresentationSlideContent {

    const val CREATOR_NAME_EN = "Deelip Jaiswal"
    const val CREATOR_ROLE_EN = "Madhyamik Shikshak (English)"
    const val CREATOR_SCHOOL_EN = "Sandipani Vidyalaya, Shajapur"
    const val CREATOR_MOBILE = "9993697276"

    const val CREATOR_CREDIT_EN =
        "Made by: Deelip Jaiswal, Madhyamik Shikshak (English), Sandipani Vidyalaya, Shajapur • Mob: 9993697276"

    const val CREATOR_CREDIT_HI =
        "निर्माता: दिलीप जायसवाल, माध्यमिक शिक्षक (अंग्रेज़ी), सांदीपनि विद्यालय शाजापुर • मो.: 9993697276"

    fun creatorFooter(language: PresentationLanguage): String = when (language) {
        PresentationLanguage.HINDI -> CREATOR_CREDIT_HI
        PresentationLanguage.ENGLISH -> CREATOR_CREDIT_EN
        PresentationLanguage.BILINGUAL ->
            "Made by: Deelip Jaiswal, Madhyamik Shikshak (English), Sandipani Vidyalaya, Shajapur | Mob: 9993697276"
    }

    private fun pick(lang: PresentationLanguage, hi: String, en: String): String = when (lang) {
        PresentationLanguage.HINDI -> hi
        PresentationLanguage.ENGLISH -> en
        PresentationLanguage.BILINGUAL -> "$hi | $en"
    }

    fun buildSlides(ctx: PresentationDeckContext): List<PresentationSlide> {
        val lang = ctx.language
        val studentsLabel = if (ctx.totalStudents > 0) "${ctx.totalStudents}+" else "All"
        val teachersLabel = if (ctx.totalTeachers > 0) "${ctx.totalTeachers}+" else "Staff"
        val routesLabel = if (ctx.totalBusRoutes > 0) "${ctx.totalBusRoutes}" else "Active"

        val masterWorkflowNodes = listOf(
            PresentationWorkflowNode(
                stepNumber = 1,
                title = pick(lang, "लॉगिन व RBAC", "Login & RBAC"),
                detail = pick(lang, "ऑफ़लाइन-फ़र्स्ट + Google रोल लॉगिन", "Instant cache & 6-role auth"),
                accentHex = "1E3A8A"
            ),
            PresentationWorkflowNode(
                stepNumber = 2,
                title = pick(lang, "शिक्षक व विषय हब", "Teacher & Subject Hub"),
                detail = pick(lang, "कक्षा, बहु-विषय व समय-सारणी", "Multi-subject & auto-timetable"),
                accentHex = "7C3AED"
            ),
            PresentationWorkflowNode(
                stepNumber = 3,
                title = pick(lang, "बस आगमन/GPS", "Bus Pickup & GPS"),
                detail = pick(lang, "प्रातः पिकअप + कक्षा को सिंक", "Morning boarding -> Class sync"),
                accentHex = "D97706"
            ),
            PresentationWorkflowNode(
                stepNumber = 4,
                title = pick(lang, "उपस्थिति व <70%", "Attendance & <70%"),
                detail = pick(lang, "दैनिक उपस्थिति + कम उपस्थिति नोटिस", "Daily roll call + low-att notices"),
                accentHex = "15803D"
            ),
            PresentationWorkflowNode(
                stepNumber = 5,
                title = pick(lang, "प्रतिभा पर्व + AI", "Pratibha Parv + AI"),
                detail = pick(lang, "पेपर फोटो स्कैन -> LO व 26-Q अंक", "Paper photo AI -> LO & 26-Q grid"),
                accentHex = "0E7490"
            ),
            PresentationWorkflowNode(
                stepNumber = 6,
                title = pick(lang, "दक्षता व HPC (1–8)", "Competency & HPC"),
                detail = pick(lang, "मौखिक/लिखित/पठन व प्रगति कार्ड", "6-mode rubric & holistic PDF"),
                accentHex = "0F766E"
            ),
            PresentationWorkflowNode(
                stepNumber = 7,
                title = pick(lang, "जन्मदिन व नोटिस", "Birthday & Notices"),
                detail = pick(lang, "बधाई पोस्टर, गृहकार्य व AI चैट", "Posters, circulars & Gemini AI"),
                accentHex = "DB2777"
            ),
            PresentationWorkflowNode(
                stepNumber = 8,
                title = pick(lang, "PDF/PPTX व प्रस्थान", "PDF/PPTX & Drop"),
                detail = pick(lang, "आधिकारिक लोगो PDF + बस ड्रॉप अलर्ट", "Official logo reports & safe drop"),
                accentHex = "BE123C"
            )
        )

        return listOf(
            // Slide 1: Cover Slide
            PresentationSlide(
                slideNumber = 1,
                badge = pick(lang, "आधिकारिक संपूर्ण ऐप प्रस्तुति • सत्र ${ctx.academicSession}", "OFFICIAL COMPLETE APP DECK • SESSION ${ctx.academicSession}"),
                title = pick(lang, ctx.schoolNameHi, ctx.schoolNameEn),
                subtitle = pick(
                    lang,
                    "सभी 22 मॉड्यूल, 85+ उप-मॉड्यूल, DPI प्रीबोर्ड 2026–27, QR प्रवेश पत्र, मनोवैज्ञानिक काउंसलिंग, ऐप ज़ूम (85–150%) व ऑफ़लाइन सिंक — हिंदी व English संपूर्ण गाइड",
                    "All 22 Modules, 85+ Sub-Modules, DPI Pre-Board 2026–27, QR Admit Card, Psychometric Counseling, App Zoom (85–150%) & Offline Sync — Bilingual Guide"
                ),
                bullets = listOf(
                    pick(
                        lang,
                        "संपूर्ण डिजिटल विद्यालय इकोसिस्टम: उपस्थिति, <70% नोटिस, क्लास टीचर/अल्पसंख्यक रिपोर्ट, एनिमेटेड समय-सारणी, MPBSE 9–12 व DPI प्रीबोर्ड, QR प्रवेश पत्र, मनोवैज्ञानिक/PTM हब, उप-प्राचार्य विंग शासन, सूचना केंद्र, ऐप ज़ूम व ऑफ़लाइन-फ़र्स्ट सिंक।",
                        "Complete School Ecosystem: Attendance, <70% Notices, Class Teacher/Minority Reports, Animated Timetable, MPBSE 9–12 & DPI Pre-Board, QR Admit Cards, Psychometric/PTM Hub, Vice Principal Governance, Notification Center, App Zoom & Offline Sync."
                    ),
                    pick(
                        lang,
                        "लाइव विद्यालय आँकड़े: विद्यार्थी $studentsLabel • शिक्षक/स्टाफ $teachersLabel • कक्षाएँ ${ctx.totalClasses} • बस रूट $routesLabel • सक्रिय नोटिस ${ctx.activeNoticesCount}",
                        "Live School Metrics: $studentsLabel Students • $teachersLabel Staff • ${ctx.totalClasses} Classes • $routesLabel Bus Routes • ${ctx.activeNoticesCount} Active Notices"
                    ),
                    pick(
                        lang,
                        "हर मॉड्यूल के साथ शामिल: उप-मॉड्यूल सूची, 4-चरणीय कार्यप्रणाली, प्रमुख सुविधाएँ और उच्च-रिज़ॉल्यूशन ग्राफ़िकल स्क्रीनशॉट (केवल Super Admin कंसोल से उपलब्ध)।",
                        "Every Module Includes: Sub-Modules List, 4-Step Workflow Diagram, Key Facilities & High-Res UI Screenshot (Exclusively in Super Admin Console)."
                    ),
                    pick(lang, CREATOR_CREDIT_HI, CREATOR_CREDIT_EN)
                ),
                accentHex = "1E3A8A",
                highlightStrip = pick(
                    lang,
                    "33-स्लाइड संपूर्ण ग्राफ़िकल मास्टर डेक • PowerPoint (.pptx) + प्रिंट-रेडी PDF (.pdf) • केवल Super Admin कंसोल",
                    "33-Slide Graphical Master Presentation Deck • PowerPoint (.pptx) + Print-Ready PDF (.pdf) • Super Admin Exclusive"
                ),
                moduleDrawableRes = R.drawable.img_ppt_dashboard_attendance_1796386931667,
                screenshotTemplateKey = AppPresentationScreenshotRenderer.KEY_MODULES_OVERVIEW,
                screenshotCaption = pick(lang, "सांदीपनि स्मार्ट स्कूल • 22-मॉड्यूल संपूर्ण इकोसिस्टम", "Sandipani Smart School • 22-Module Complete Ecosystem"),
                isCoverSlide = true
            ),

            // Slide 2: Master 8-Step Application Workflow
            PresentationSlide(
                slideNumber = 2,
                badge = pick(lang, "संपूर्ण कार्यप्रणाली (MASTER WORKFLOW)", "MASTER APPLICATION WORKFLOW"),
                title = pick(lang, "संपूर्ण ऐप कैसे कार्य करता है? — 8-चरणीय दैनिक विद्यालय चक्र", "How the Entire App Works — 8-Step School Lifecycle"),
                subtitle = pick(
                    lang,
                    "ऑफ़लाइन लॉगिन से प्रातः बस पिकअप, उपस्थिति, प्रतिभा पर्व AI स्कैन, दक्षता HPC व आधिकारिक PDF रिपोर्ट्स तक",
                    "Seamless digital flow from Offline Login & Bus Pickup to Attendance, Pratibha Parv AI, HPC & Reports"
                ),
                bullets = listOf(
                    pick(
                        lang,
                        "चरण 1–2: त्वरित ऑफ़लाइन-फ़र्स्ट लॉन्च + 6-रोल RBAC सुरक्षा; प्राचार्य एक केंद्रीकृत हब से कक्षा, बहु-विषय व समय-सारणी नियंत्रित करते हैं।",
                        "Steps 1–2: Instant offline-first launch + 6-role RBAC; Principal configures classes, multi-subject teachers & auto-timetable from one hub."
                    ),
                    pick(
                        lang,
                        "चरण 3–4: बस पिकअप स्वतः कक्षा उपस्थिति में सिंक होता है; <70% कम उपस्थिति छात्र स्वतः फ़िल्टर होकर अभिभावक नोटिस तैयार करते हैं।",
                        "Steps 3–4: Morning bus boarding auto-syncs into class attendance; <70% low-attendance students auto-filter for parent warning notices."
                    ),
                    pick(
                        lang,
                        "चरण 5–6: शिक्षक परीक्षा पेपर की फोटो खींचते हैं — Gemini AI प्रश्न व NCERT LO स्वतः भरता है; कक्षा 1–8 दक्षता से HPC PDF तैयार होता है।",
                        "Steps 5–6: Teachers click exam paper photos — Gemini AI auto-fills questions & NCERT LOs; Classes 1–8 competencies generate HPC PDFs."
                    ),
                    pick(
                        lang,
                        "चरण 7–8: जन्मदिन बधाई पोस्टर, डिजिटल नोटिस, Gemini AI चैट, दोपहर बस ड्रॉप अलर्ट व आधिकारिक लोगो PDF/PPTX एक्सपोर्ट।",
                        "Steps 7–8: Birthday posters, timed circulars, Gemini AI chat, afternoon bus drop alerts & official single-logo PDF/PPTX exports."
                    )
                ),
                accentHex = "0F766E",
                highlightStrip = pick(
                    lang,
                    "शून्य डेटा दोहराव (Zero Duplication) • 100% रीयल-टाइम Firebase क्लाउड + ऑफ़लाइन कैश",
                    "Zero Data Duplication • 100% Real-Time Firebase Cloud Sync + Offline Cache"
                ),
                workflowNodes = masterWorkflowNodes
            ),

            // Slide 3: Complete Modules & Sub-Modules Architecture Matrix
            PresentationSlide(
                slideNumber = 3,
                badge = pick(lang, "मॉड्यूल आर्किटेक्चर • 22 मॉड्यूल व 85+ उप-मॉड्यूल", "SYSTEM ARCHITECTURE • 22 MODULES & 85+ SUB-MODULES"),
                title = pick(lang, "सभी 22 मॉड्यूल एवं 85+ उप-मॉड्यूल का संपूर्ण मानचित्र", "Complete Map of All 22 Modules & 85+ Sub-Modules"),
                subtitle = pick(
                    lang,
                    "प्रशासन, MPBSE 9–12 परीक्षा, DPI प्रीबोर्ड, QR प्रवेश पत्र, मनोवैज्ञानिक काउंसलिंग, ऐप ज़ूम (85–150%) व ऑफ़लाइन सिंक एक ऐप में",
                    "Governance, MPBSE 9–12, DPI Pre-Board, QR Admit Cards, Psychometric Counseling, App Zoom (85–150%) & Offline Sync"
                ),
                subModules = listOf(
                    pick(lang, "प्रशासन व एनिमेटेड टाइमटेबल", "Admin & Animated TT"),
                    pick(lang, "MPBSE 9–12 व DPI प्रीबोर्ड", "MPBSE & DPI Pre-Board"),
                    pick(lang, "प्रवेश पत्र + QR स्कैनर", "Admit Card & QR Gate"),
                    pick(lang, "मनोवैज्ञानिक/PTM व उप-प्राचार्य", "Psychometric & Vice Principal"),
                    pick(lang, "ऐप ज़ूम (85–150%) व ऑफ़लाइन", "Full App Zoom & Offline")
                ),
                bullets = listOf(
                    pick(
                        lang,
                        "कोर संचालन व एनिमेटेड टाइमटेबल (मॉड्यूल 1–4): स्मार्ट डैशबोर्ड व QR उपस्थिति, <70% नोटिस हब, विद्यार्थी 360°/CSV/नामांकन, बहु-विषय आवंटन व एनिमेटेड लाइव समय-सारणी।",
                        "Core Ops & Animated Timetable (Modules 1–4): Smart Dashboard & QR Attendance, <70% Notices, Student 360°/CSV, Multi-Subject Allocation & Animated Live Timetable."
                    ),
                    pick(
                        lang,
                        "AI अकादमिक व मूल्यांकन (मॉड्यूल 5–9): प्रतिभा पर्व 2026, AI प्रश्नपत्र फोटो स्कैनर, दक्षता HPC (1–8), AI FLN (कक्षा 1–5 H1–M3) और AI दैनिक पाठ योजना (शिक्षक डायरी)।",
                        "AI Academics (Modules 5–9): Pratibha Parv 2026, AI Exam Paper Scanner, Competency HPC (1–8), AI FLN (Classes 1–5 H1–M3) & AI Daily Lesson Plan Generator."
                    ),
                    pick(
                        lang,
                        "पहचान, GPS, रिपोर्ट्स, MPBSE व QR गेट (मॉड्यूल 10–17): स्टाफ/छात्र ID, बस GPS, जन्मदिन, नोटिस/Gemini AI, क्लास/अल्पसंख्यक रिपोर्ट्स, MPBSE 9–12, DPI प्रीबोर्ड व प्रवेश पत्र QR स्कैनर।",
                        "Identity, Reports, MPBSE & QR Gate (Modules 10–17): IDs, Bus GPS, Birthday, Notices/AI, Class/Minority Reports, MPBSE 9–12, DPI Pre-Board & QR Admit Card Gate."
                    ),
                    pick(
                        lang,
                        "आधुनिक शासन, काउंसलिंग, ज़ूम व सुरक्षा (मॉड्यूल 18–22): 5 थीम व Vico चार्ट्स, उप-प्राचार्य व सूचना केंद्र/Test-Lab गार्ड, मनोवैज्ञानिक व PTM हब, ऐप ज़ूम (85–150%) + ज़िरो-हैंग ऑफ़लाइन तथा Super Admin RBAC।",
                        "Governance, Counseling, Zoom & Security (Modules 18–22): 5 Themes & Vico Charts, Vice Principal & Notice/Test-Lab Guard, Psychometric/PTM Hub, Full App Zoom (85–150%) + Offline Sync & Super Admin RBAC."
                    )
                ),
                moduleWorkflowSteps = listOf(
                    pick(lang, "1. रोल लॉगिन व ज़ूम/थीम", "1. Login, Zoom & Theme"),
                    pick(lang, "2. 22-मॉड्यूल हब खोलें", "2. Open 22 Modules"),
                    pick(lang, "3. लाइव AI / QR व ऑफ़लाइन", "3. Live AI, QR & Offline"),
                    pick(lang, "4. Vico चार्ट व PDF/PPTX", "4. Vico & PDF/PPTX")
                ),
                accentHex = "1E3A8A",
                highlightStrip = pick(
                    lang,
                    "22 मुख्य मॉड्यूल • 85+ उप-मॉड्यूल • 100% एकसमान Firebase + ज़िरो-हैंग ऑफ़लाइन डेटाबेस",
                    "22 Core Modules • 85+ Sub-Modules • Single Source of Truth Firebase + Zero-Hang Offline Database"
                ),
                moduleDrawableRes = R.drawable.img_ppt_dashboard_attendance_1796386931667,
                screenshotTemplateKey = AppPresentationScreenshotRenderer.KEY_MODULES_OVERVIEW,
                screenshotCaption = pick(lang, "संपूर्ण 22-मॉड्यूल इकोसिस्टम स्क्रीनशॉट", "Complete 22-Module App Ecosystem Screen")
            ),

            // Slide 4: Module 1 — Smart Dashboard, Daily Attendance & QR Scanner
            PresentationSlide(
                slideNumber = 4,
                badge = pick(lang, "मॉड्यूल 1 • डैशबोर्ड एवं दैनिक उपस्थिति", "MODULE 1 • DASHBOARD & DAILY ATTENDANCE"),
                title = pick(lang, "स्मार्ट डैशबोर्ड, कक्षा उपस्थिति, QR स्कैनर व लॉक सुरक्षा", "Smart Dashboard, Class Attendance, QR Scanner & Lock"),
                subtitle = pick(
                    lang,
                    "कक्षा शिक्षक द्वारा सुरक्षित उपस्थिति प्रविष्टि, बस पिकअप ऑटो-सिंक और प्राचार्य ऑडिट लॉक",
                    "Permission-verified class roll call, bus pickup auto-attribution & Principal audit lock"
                ),
                subModules = listOf(
                    pick(lang, "लाइव KPI डैशबोर्ड", "Live KPI Dashboard"),
                    pick(lang, "P/A/L उपस्थिति ग्रिड", "P/A/L Roll Call"),
                    pick(lang, "QR कोड स्कैनर", "QR Code Scanner"),
                    pick(lang, "बस पिकअप सिंक", "Bus Pickup Sync"),
                    pick(lang, "सबमिट व ऑडिट लॉक", "Submit & Audit Lock")
                ),
                bullets = listOf(
                    pick(
                        lang,
                        "मुख्य डैशबोर्ड: आज के कुल उपस्थित, अनुपस्थित, अवकाश, प्रतिशत व कक्षावार पूर्णता स्थिति रियल-टाइम में।",
                        "Main Dashboard: Real-time Present, Absent, Leave counts, percentages & class-wise completion progress."
                    ),
                    pick(
                        lang,
                        "कक्षा शिक्षक अनुमति सुरक्षा: प्राचार्य/एडमिन द्वारा कक्षा आवंटित होते ही कक्षा शिक्षक बिना त्रुटि तुरंत उपस्थिति दर्ज कर सकते हैं।",
                        "Verified Class Teacher Permissions: Assigned class teachers mark attendance seamlessly with profile class-ID checks."
                    ),
                    pick(
                        lang,
                        "बस क्रॉस-चेक बैज: बस कंडक्टर/चालक द्वारा पिकअप छात्र कक्षा सूची में नाम व पद सहित स्वतः 'उपस्थित' दिखते हैं।",
                        "Bus Attribution Badge: Bus-picked students auto-display as 'Present — Marked by <User> (<Role>)' inside class roll call."
                    ),
                    pick(
                        lang,
                        "सबमिट-व-लॉक सुरक्षा: लॉक के बाद केवल प्राचार्य अनिवार्य कारण (Audit Trail) के साथ संशोधन कर सकते हैं + तत्काल अलर्ट।",
                        "Submit & Lock Security: Tamper-proof lock editable only by Principal with mandatory reason + instant date-time alerts."
                    )
                ),
                moduleWorkflowSteps = listOf(
                    pick(lang, "1. कक्षा-सेक्शन चुनें", "1. Select Class-Sec"),
                    pick(lang, "2. QR या 1-टैप P/A/L", "2. QR / 1-Tap P/A/L"),
                    pick(lang, "3. बस पिकअप मिलान", "3. Bus Cross-Check"),
                    pick(lang, "4. सबमिट व लॉक अलर्ट", "4. Lock & Notify")
                ),
                accentHex = "15803D",
                highlightStrip = pick(
                    lang,
                    "30 सेकंड में पूरी कक्षा उपस्थिति • छेड़छाड़-रहित लॉक • प्राचार्य को लाइव नोटिफिकेशन",
                    "30-Second Roll Call • Tamper-Proof Lock • Live Principal Notification"
                ),
                moduleDrawableRes = R.drawable.img_ppt_dashboard_attendance_1796386931667,
                screenshotCaption = pick(lang, "मॉड्यूल 1 स्क्रीनशॉट: डैशबोर्ड व दैनिक उपस्थिति", "Module 1 Screenshot: Dashboard & Daily Attendance")
            ),

            // Slide 5: Module 2 — Low Attendance Analysis (<70%) & Student Notice System
            PresentationSlide(
                slideNumber = 5,
                badge = pick(lang, "मॉड्यूल 2 • कम उपस्थिति विश्लेषण (<70%) व नोटिस", "MODULE 2 • LOW ATTENDANCE (<70%) & NOTICES"),
                title = pick(lang, "कम उपस्थिति निगरानी (<70%), श्रेणी वर्गीकरण व स्वचालित अभिभावक नोटिस", "Low Attendance Monitoring (<70%), Categories & Parent Notices"),
                subtitle = pick(
                    lang,
                    "अवकाश व प्रवेश पूर्व दिन स्वतः हटाकर सटीक प्रतिशत गणना, नोटिस PDF/WhatsApp एवं एस्केलेशन ट्रैकिंग",
                    "Policy-accurate attendance calculation, automated categories, parent warning PDFs & escalation log"
                ),
                subModules = listOf(
                    pick(lang, "<70% स्मार्ट फ़िल्टर", "<70% Smart Filter"),
                    pick(lang, "4-स्तरीय श्रेणी", "4-Tier Categories"),
                    pick(lang, "अभिभावक नोटिस PDF", "Parent Notice PDF"),
                    pick(lang, "WhatsApp प्रेषण", "WhatsApp Dispatch"),
                    pick(lang, "एस्केलेशन इतिहास", "Escalation History")
                ),
                bullets = listOf(
                    pick(
                        lang,
                        "सटीक नीति गणना: (उपस्थित दिन ÷ लागू कार्यदिवस) × 100 — छुट्टियाँ, प्रवेश से पहले के दिन, स्थानांतरण व दर्ज न हुए दिन स्वतः बाहर।",
                        "Policy-Accurate Formula: Excludes holidays, pre-admission dates, transfers & unmarked days; Admin configures approved leave rule."
                    ),
                    pick(
                        lang,
                        "4 स्वचालित श्रेणियाँ (सुपर एडमिन द्वारा कॉन्फ़िगर योग्य): 90%+ उत्कृष्ट, 80–89.9% अच्छा, 70–79.9% निगरानी, <70% कम उपस्थिति नोटिस आवश्यक।",
                        "4 Auto Categories (Super Admin configurable): 90%+ Excellent, 80–89.9% Good, 70–79.9% Watch, Below 70% Notice Required."
                    ),
                    pick(
                        lang,
                        "उन्नत फ़िल्टर: शैक्षणिक सत्र, कक्षा, सेक्शन, जेंडर, दिनांक सीमा, नाम/रोल नंबर व नोटिस स्थिति द्वारा तुरंत खोज।",
                        "Multi-Filter Console: Filter by Session, Class, Section, Gender, Date Range, Name/Roll No & Notice Status."
                    ),
                    pick(
                        lang,
                        "आधिकारिक नोटिस व एस्केलेशन: 1st Warning -> 2nd Notice -> PTM Summons PDF (स्कूल लोगो सहित) + WhatsApp शेयर + पूरा इतिहास।",
                        "Official Notices & Escalation: Generate branded Warning/PTM Notice PDFs, share via WhatsApp & track delivery history."
                    )
                ),
                moduleWorkflowSteps = listOf(
                    pick(lang, "1. सत्र व <70% फ़िल्टर", "1. Filter <70%"),
                    pick(lang, "2. छात्र श्रेणी जाँचें", "2. Review Status"),
                    pick(lang, "3. नोटिस PDF/WhatsApp", "3. Generate Notice"),
                    pick(lang, "4. एस्केलेशन लॉग ट्रैक", "4. Track Follow-Up")
                ),
                accentHex = "BE123C",
                highlightStrip = pick(
                    lang,
                    "समय पर हस्तक्षेप द्वारा ड्रॉपआउट रोकथाम • 100% सटीक कार्यदिवस गणना",
                    "Prevent Dropouts with Timely Action • 100% Accurate Working-Day Calculation"
                ),
                moduleDrawableRes = R.drawable.img_ppt_dashboard_attendance_1796386931667,
                screenshotTemplateKey = AppPresentationScreenshotRenderer.KEY_LOW_ATTENDANCE,
                screenshotCaption = pick(lang, "मॉड्यूल 2 स्क्रीनशॉट: <70% कम उपस्थिति व नोटिस हब", "Module 2 Screenshot: <70% Low Attendance & Notice Hub")
            ),

            // Slide 6: Module 3 — Student 360°, CSV Import, Enrollment Reports & QR ID Cards
            PresentationSlide(
                slideNumber = 6,
                badge = pick(lang, "मॉड्यूल 3 • विद्यार्थी 360°, CSV इम्पोर्ट व ID कार्ड", "MODULE 3 • STUDENTS, ENROLLMENT & QR ID CARDS"),
                title = pick(lang, "विद्यार्थी 360°, CSV बल्क इम्पोर्ट, सेक्शन/जेंडर नामांकन रिपोर्ट व QR ID कार्ड", "Student 360°, CSV Bulk Import, Gender Enrollment Reports & QR IDs"),
                subtitle = pick(
                    lang,
                    "जेंडर, सेक्शन, जन्मतिथि व समग्र ID सहित पूर्ण प्रोफ़ाइल, कक्षा-सेक्शन-जेंडर नामांकन व आधिकारिक लोगो ID कार्ड",
                    "Full student profiles with Gender/Section/DOB/Samagra, enrollment analytics & branded QR ID cards"
                ),
                subModules = listOf(
                    pick(lang, "360° छात्र प्रोफ़ाइल", "360° Student Profile"),
                    pick(lang, "CSV/Excel बल्क इम्पोर्ट", "CSV/Excel Import"),
                    pick(lang, "कक्षा-सेक्शन-जेंडर रिपोर्ट", "Class-Sec-Gender Report"),
                    pick(lang, "आधिकारिक लोगो ID कार्ड", "Official Logo ID Card"),
                    pick(lang, "1-टैप कॉल/WhatsApp", "1-Tap Parent Connect")
                ),
                bullets = listOf(
                    pick(
                        lang,
                        "पूर्ण CSV/Excel बल्क इम्पोर्ट व अपडेट: नाम, कक्षा, सेक्शन, जेंडर (Male/Female), जन्मतिथि, पिता/माता नाम, मोबाइल, समग्र ID व बस रूट स्वतः अपडेट।",
                        "Smart CSV/Excel Import & Upsert: Updates existing students and adds new ones with Gender, Section, DOB, Parent Mobile & Samagra ID."
                    ),
                    pick(
                        lang,
                        "सेक्शन-वार, कक्षा-वार एवं जेंडर-वार नामांकन रिपोर्ट: हर कक्षा व सेक्शन में कुल बालक, बालिका व समग्र संख्या का लाइव चार्ट व PDF।",
                        "Section-Wise, Class-Wise & Gender-Wise Enrollment Report: Live Boys/Girls/Total breakdown table & printable PDF."
                    ),
                    pick(
                        lang,
                        "आधिकारिक SVBP सांदीपनि लोगो युक्त QR डिजिटल ID कार्ड: कक्षा व बस उपस्थिति स्कैन हेतु प्रिंट-रेडी बैच PDF जनरेशन।",
                        "Official SVBP Sandipani Branded QR ID Cards: Print-ready batch PDF with student photo, blood group, bus route & QR code."
                    ),
                    pick(
                        lang,
                        "तत्काल खोज व कक्षा-स्कोप्ड WhatsApp संपर्क: नाम, रोल नं. या मोबाइल से खोजकर आवंटित छात्र के 91XXXXXXXXXX पर 1-टैप कॉल/WhatsApp (शून्य अंक/आधार PII संदेश)।",
                        "Instant Search & Teacher-Scoped WhatsApp: Search by name/roll/mobile and tap green WhatsApp (91XXXXXXXXXX) strictly for assigned classes with zero-PII generic greetings."
                    )
                ),
                moduleWorkflowSteps = listOf(
                    pick(lang, "1. CSV अपलोड / प्रविष्टि", "1. CSV Import / Add"),
                    pick(lang, "2. सेक्शन-जेंडर सत्यापन", "2. Verify Roster"),
                    pick(lang, "3. नामांकन रिपोर्ट देखें", "3. Enrollment Report"),
                    pick(lang, "4. QR ID कार्ड PDF प्रिंट", "4. Print QR ID Cards")
                ),
                accentHex = "1D4ED8",
                highlightStrip = pick(
                    lang,
                    "सभी रिपोर्ट्स व ID कार्ड में आधिकारिक SVBP सांदीपनि लोगो • जेंडर व सेक्शन सटीकता",
                    "Official SVBP Sandipani Logo on All IDs & Reports • Accurate Gender & Section Data"
                ),
                moduleDrawableRes = R.drawable.img_ppt_students_idcards_1796386933713,
                screenshotTemplateKey = AppPresentationScreenshotRenderer.KEY_ENROLLMENT_REPORTS,
                screenshotCaption = pick(lang, "मॉड्यूल 3 स्क्रीनशॉट: कक्षा-सेक्शन-जेंडर नामांकन व QR ID कार्ड", "Module 3 Screenshot: Enrollment Analytics & QR ID Card")
            ),

            // Slide 7: Module 4 — Multi-Subject Teacher–Class Allocation & Conflict-Free Timetable Studio
            PresentationSlide(
                slideNumber = 7,
                badge = pick(lang, "मॉड्यूल 4 • शिक्षक–विषय–कक्षा आवंटन व समय-सारणी", "MODULE 4 • TEACHER ALLOCATION & CONFLICT-FREE TIMETABLE"),
                title = pick(lang, "पुनर्निर्मित शिक्षक–विषय–कक्षा आवंटन, संघर्ष-मुक्त समय-सारणी व फ्री व्यवस्था", "Redesigned Teacher–Subject–Class Allocation, Timetable & Cover"),
                subtitle = pick(
                    lang,
                    "एक ही कक्षा-सेक्शन में एक शिक्षक को एकाधिक विषय आवंटन, लाइव टकराव रोकथाम, कार्यभार संतुलन व ऑटो-जनरेटर",
                    "Multi-subject same-class teacher mapping, live double-booking prevention, workload caps & auto-generator"
                ),
                subModules = listOf(
                    pick(lang, "6-चरण आवंटन विज़ार्ड", "6-Step Allocation"),
                    pick(lang, "बहु-विषय / बहु-कक्षा", "Multi-Subject Map"),
                    pick(lang, "लाइव क्लैश गार्ड", "Zero Clash Guard"),
                    pick(lang, "ऑटो-समय-सारणी", "1-Class / All Auto"),
                    pick(lang, "फ्री-पीरियड व्यवस्था", "Free-Teacher Cover")
                ),
                bullets = listOf(
                    pick(
                        lang,
                        "एक शिक्षक = एकाधिक विषय व कक्षाएँ: एक ही कक्षा-सेक्शन (जैसे 6-A में English P1 व Science P3) और अन्य कक्षाओं में बिना डुप्लिकेट सटीक आवंटन।",
                        "One Teacher, Multiple Subjects & Classes: Seamlessly assign multiple subjects in the same section (e.g., 6-A English + Science) with zero duplicates."
                    ),
                    pick(
                        lang,
                        "सख्त आवंटन-आधारित समय-सारणी: समय-सारणी में केवल उस विषय व कक्षा हेतु आवंटित शिक्षक ही चुने जा सकते हैं + डबल-बुकिंग पर सटीक चेतावनी।",
                        "Allocation-Backed Timetable Validation: Only mapped teachers appear for a subject-class; instant double-booking rejection with free-slot suggestions."
                    ),
                    pick(
                        lang,
                        "कक्षा शिक्षक बनाम विषय शिक्षक पृथक्करण: विषय आवंटन बदलने पर कक्षा शिक्षक का दर्जा सुरक्षित रहता है; प्रभावित स्लॉट 'समीक्षा आवश्यक' दिखते हैं।",
                        "Class Teacher vs Subject Teacher Separation: Subject updates never overwrite Class Teacher rights; impacted slots are flagged for safe review."
                    ),
                    pick(
                        lang,
                        "ऑटो-जनरेटर व फ्री पीरियड ग्रिड: 1 कक्षा या पूरे विद्यालय हेतु दैनिक/साप्ताहिक कार्यभार सीमा सहित समय-सारणी + अनुपस्थिति पर फ्री-शिक्षक व्यवस्था।",
                        "Smart Auto-Generator & Free Grid: Single-class or full-school scheduling respecting daily/weekly workload limits + free-teacher cover."
                    )
                ),
                moduleWorkflowSteps = listOf(
                    pick(lang, "1. शिक्षक व कक्षाएँ चुनें", "1. Pick Staff & Class"),
                    pick(lang, "2. विषय व पीरियड सेट", "2. Set Subjects/Week"),
                    pick(lang, "3. संघर्ष-मुक्त ग्रिड", "3. Clash-Free Grid"),
                    pick(lang, "4. सिंक व फ्री व्यवस्था", "4. Sync & Cover")
                ),
                accentHex = "7C3AED",
                highlightStrip = pick(
                    lang,
                    "शून्य शिक्षक टकराव • बहु-विषय एक ही कक्षा में • सुरक्षित सिंक व ऑडिट लॉग",
                    "Zero Teacher Double-Booking • Multi-Subject Same Section • Safe Sync & Audit Trail"
                ),
                moduleDrawableRes = R.drawable.img_ppt_teacher_timetable_1796386935507,
                screenshotTemplateKey = AppPresentationScreenshotRenderer.KEY_TEACHER_ALLOCATION_TIMETABLE,
                screenshotCaption = pick(lang, "मॉड्यूल 4 स्क्रीनशॉट: बहु-विषय आवंटन व संघर्ष-मुक्त समय-सारणी", "Module 4 Screenshot: Multi-Subject Allocation & Timetable")
            ),

            // Slide 8: Module 5 — Pratibha Parv 2026 (Classes 3–8) Complete 7-Tab Module
            PresentationSlide(
                slideNumber = 8,
                badge = pick(lang, "मॉड्यूल 5 • प्रतिभा पर्व 2026 (कक्षा 3 से 8)", "MODULE 5 • PRATIBHA PARV 2026 (CLASSES 3–8)"),
                title = pick(lang, "प्रतिभा पर्व – अर्धवार्षिक परीक्षा एवं विद्यार्थीवार–प्रश्नवार विश्लेषण", "Pratibha Parv — Half-Yearly Exam & Question-Wise Analysis"),
                subtitle = pick(
                    lang,
                    "म.प्र. शासन व सांदीपनि विद्यालय के मूल 3-पेज पत्रक प्रारूप का 100% डिजिटल रूपांतरण (7 उप-मॉड्यूल)",
                    "100% faithful digitization of MP Government School 3-page Pratibha Parv analysis format (7 tabs)"
                ),
                subModules = listOf(
                    pick(lang, "1. समेकित डैशबोर्ड", "1. Dashboard"),
                    pick(lang, "2. परीक्षा व 26-Q प्रारूप", "2. 26-Q Paper"),
                    pick(lang, "3. अंक पत्रक + Excel", "3. Marks Grid"),
                    pick(lang, "4. प्रश्न एवं LO", "4. Q & LO Graph"),
                    pick(lang, "5. सारांश शीट 2", "5. Sheet 2 & Top-10"),
                    pick(lang, "6. उपचारात्मक", "6. Remedial Plan"),
                    pick(lang, "7. 3-पेज PDF", "7. Official PDF")
                ),
                bullets = listOf(
                    pick(
                        lang,
                        "मूल 26-प्रश्न / 60-अंक संरचना: प्र.1–10 (1 अंक), प्र.11–16 (2 अंक), प्र.17–22 (3 अंक), प्र.23–26 (5 अंक) + कस्टम संशोधन व ग्रेड सीमा (A+ से E)।",
                        "Official 26-Question / 60-Mark Pattern: Q1–10 (1m), Q11–16 (2m), Q17–22 (3m), Q23–26 (5m) + customizable A+ to E grade bands."
                    ),
                    pick(
                        lang,
                        "सटीक अंक प्रविष्टि नियम: 0 = गलत, — = प्रयास नहीं, रिक्त = अपूर्ण (कभी 0 नहीं बनता), AB = अनुपस्थित + Excel कॉपी-पेस्ट व ऑटो-सेव।",
                        "Exact Scoring Rules: 0 = Wrong, — = Not Attempted, Blank = Incomplete (never zero), AB = Absent + Excel paste & auto-save."
                    ),
                    pick(
                        lang,
                        "प्रश्नवार व LO विश्लेषण + सारांश शीट 2: रंग-कोडित ग्राफ (<50% लाल, 50–74% नारंगी, 75%+ हरा), शीर्ष 10 कठिन प्रश्न व कारण/सुधार योजना।",
                        "Question/LO & Sheet 2 Analytics: Color-coded bars, auto-ranked Top 10 weakest questions, grade distribution & teacher remarks."
                    ),
                    pick(
                        lang,
                        "अनुमोदन, सुरक्षित आर्काइव व आधिकारिक PDF: ड्राफ्ट -> प्राचार्य अनुमोदन -> प्रकाशित + सॉफ्ट-आर्काइव/रिस्टोर व सुपर एडमिन स्थायी डिलीट ऑडिट + 3-पेज PDF।",
                        "Approval, Safe Archive & Official PDF: Draft -> Principal Approved -> Published + Soft-Archive/Restore, Super-Admin-only permanent delete audit & 3-Page PDF."
                    )
                ),
                moduleWorkflowSteps = listOf(
                    pick(lang, "1. प्रश्नपत्र व LO सेट", "1. Setup Paper & LO"),
                    pick(lang, "2. प्रश्नवार अंक प्रविष्टि", "2. Enter Q-Marks"),
                    pick(lang, "3. शीट 2 व उपचारात्मक", "3. Sheet 2 & Remedial"),
                    pick(lang, "4. प्राचार्य अनुमोदन PDF", "4. Approve & PDF")
                ),
                accentHex = "1E3A8A",
                highlightStrip = pick(
                    lang,
                    "50+ विद्यार्थियों हेतु निरंतर क्रमांकन • विषय पृथक्करण • सिंगल-लोगो आधिकारिक PDF",
                    "Continuous Numbering for 50+ Students • Strict Subject Separation • Single-Logo PDF"
                ),
                moduleDrawableRes = R.drawable.img_ppt_dakshata_reports_1796386937471,
                screenshotTemplateKey = AppPresentationScreenshotRenderer.KEY_PRATIBHA_PARV,
                screenshotCaption = pick(lang, "मॉड्यूल 5 स्क्रीनशॉट: प्रतिभा पर्व 7-टैब अंक ग्रिड व शीट 2", "Module 5 Screenshot: Pratibha Parv 7-Tab Grid & Sheet 2")
            ),

            // Slide 9: Module 6 — AI Exam Paper Photo Scanner & NCERT LO Auto-Filler
            PresentationSlide(
                slideNumber = 9,
                badge = pick(lang, "मॉड्यूल 6 • AI प्रश्नपत्र फोटो स्कैनर (MP Board / NCERT)", "MODULE 6 • AI EXAM PAPER SCANNER (GEMINI VISION)"),
                title = pick(lang, "फोटो खींचकर AI द्वारा प्रश्न एवं NCERT LO विवरण स्वतः भरें", "Click Paper Photo -> AI Auto-Fills Questions & NCERT LOs"),
                subtitle = pick(
                    lang,
                    "म.प्र. बोर्ड / RSK MP / NCERT कक्षा 6 से 8 (एवं 3–8) परीक्षा प्रश्नपत्र का मल्टी-पेज Gemini AI विश्लेषण",
                    "Multi-page Gemini AI analysis of MP Board / RSK MP / NCERT Class 6–8 (and 3–8) exam papers"
                ),
                subModules = listOf(
                    pick(lang, "मल्टी-पेज कैमरा स्कैन", "Multi-Page Camera"),
                    pick(lang, "गैलरी फोटो पिकर", "Zero-Perm Picker"),
                    pick(lang, "Gemini AI विज़न", "Gemini AI Vision"),
                    pick(lang, "समीक्षा व संपादन", "Review & Edit"),
                    pick(lang, "1-टैप LO ऑटो-फ़िल", "1-Tap Auto-Fill")
                ),
                bullets = listOf(
                    pick(
                        lang,
                        "मल्टी-पेज फोटो कैप्चर: 'प्रश्न एवं LO' या 'परीक्षा एवं प्रश्नपत्र' टैब से प्रश्नपत्र के 1 से 8 पृष्ठ कैमरे से खींचें या गैलरी से चुनें।",
                        "Multi-Page Capture: Launch right from 'Questions & LO' or 'Exam Config' to capture 1–8 exam pages via Camera or Photo Picker."
                    ),
                    pick(
                        lang,
                        "MP Board / NCERT स्मार्ट विश्लेषण: Gemini AI हर प्रश्न का क्रमांक, पूर्णांक, प्रश्न पाठ, प्रकार (MCQ/VSA/SA/LA) व NCERT अध्याय स्वतः पहचानता है।",
                        "MP Board / NCERT Intelligence: Gemini Vision extracts question numbers, marks, question text, type & NCERT chapter accurately."
                    ),
                    pick(
                        lang,
                        "आधिकारिक NCERT LO कोड व द्विभाषी विवरण: M601–M820, SCI601–815, H601–814, E601–816, SST601–814 आदि हिंदी व English विवरण सहित स्वतः मैप।",
                        "Official NCERT LO Mapping: Maps official codes (M601–M820, SCI601–815, H/E/SST/SKT) with full Hindi & English descriptions."
                    ),
                    pick(
                        lang,
                        "सत्यापन व 1-टैप सेव: शिक्षक हर प्रश्न की समीक्षा/संपादन कर 1 टैप में प्रश्नपत्र व LO मास्टर (बिना डुप्लिकेट) में सहेज सकते हैं।",
                        "Review & 1-Tap Save: Teachers review/edit extracted items and auto-fill the exam sheet & deduplicated LO Master safely."
                    )
                ),
                moduleWorkflowSteps = listOf(
                    pick(lang, "1. पेपर की फोटो खींचें", "1. Click Paper Photo"),
                    pick(lang, "2. Gemini AI विश्लेषण", "2. Gemini AI Scan"),
                    pick(lang, "3. प्रश्न व LO जाँचें", "3. Review & Edit"),
                    pick(lang, "4. 1-टैप स्वतः भरें", "4. 1-Tap Auto-Fill")
                ),
                accentHex = "0E7490",
                highlightStrip = pick(
                    lang,
                    "Firebase AI Logic + App Check द्वारा सुरक्षित • 26 प्रश्नों का मैनुअल टाइपिंग समय 95% कम",
                    "Secured by Firebase AI Logic + App Check • Cuts 26-Question Manual Entry Time by 95%"
                ),
                moduleDrawableRes = R.drawable.img_ppt_dakshata_reports_1796386937471,
                screenshotTemplateKey = AppPresentationScreenshotRenderer.KEY_AI_PAPER_SCANNER,
                screenshotCaption = pick(lang, "मॉड्यूल 6 स्क्रीनशॉट: कैमरा फोटो -> AI प्रश्न व NCERT LO स्वतः भरण", "Module 6 Screenshot: Paper Photo -> AI NCERT LO Auto-Fill")
            ),

            // Slide 10: Module 7 — Student Competency Assessment & Holistic Progress Report (Classes 1–8)
            PresentationSlide(
                slideNumber = 10,
                badge = pick(lang, "मॉड्यूल 7 • दक्षता मूल्यांकन व समग्र प्रगति (कक्षा 1–8)", "MODULE 7 • COMPETENCY & HOLISTIC PROGRESS (1–8)"),
                title = pick(lang, "विद्यार्थी दक्षता मूल्यांकन, 6-आयामी परीक्षण एवं समग्र प्रगति रिपोर्ट (HPC)", "Student Competency Assessment, 6-Mode Tests & Holistic Progress Card"),
                subtitle = pick(
                    lang,
                    "अंकों से आगे बढ़कर मौखिक, लिखित, पठन, श्रवण, प्रायोगिक व कक्षा अवलोकन द्वारा वास्तविक दक्षता मूल्यांकन",
                    "Beyond exam marks: Individual oral, written, reading, listening, practical & classroom observation rubrics"
                ),
                subModules = listOf(
                    pick(lang, "दक्षता डैशबोर्ड", "Competency Dashboard"),
                    pick(lang, "विषय शिक्षक मूल्यांकन", "Teacher Evaluation"),
                    pick(lang, "6 परीक्षण माध्यम", "6 Assessment Modes"),
                    pick(lang, "समग्र प्रगति कार्ड (HPC)", "Holistic Card PDF"),
                    pick(lang, "विशेष सहयोग सूची", "Special Support List")
                ),
                bullets = listOf(
                    pick(
                        lang,
                        "6 समग्र मूल्यांकन विधाएँ: मौखिक परीक्षा (Oral), लिखित परीक्षा (Written), पठन गतिविधि (Reading), श्रवण (Listening), प्रायोगिक (Practical) व अवलोकन।",
                        "6 Holistic Modes: Oral Test, Written Test, Reading Activity, Listening Activity, Practical Activity & Classroom Observation."
                    ),
                    pick(
                        lang,
                        "विषय शिक्षक व कक्षावार स्कोप: प्रत्येक विषय शिक्षक केवल अपने आवंटित विषय व कक्षा (1–8) में प्रत्येक विद्यार्थी का व्यक्तिगत मूल्यांकन करते हैं।",
                        "Subject-Teacher Individual Entry: Teachers assess each student in their assigned subjects/classes (Classes 1–8) with evidence notes."
                    ),
                    pick(
                        lang,
                        "स्पष्ट दक्षता स्तर व ग्राफ: प्राप्त (Achieved), आंशिक प्राप्त (Partial), सुधार आवश्यक (Needs Support) + मौखिक बनाम लिखित तुलना ग्राफ।",
                        "Clear Rubrics & Visual Charts: Achieved / Partially Achieved / Requires Improvement + Oral vs Written & Subject comparison charts."
                    ),
                    pick(
                        lang,
                        "विद्यार्थीवार समग्र प्रगति रिपोर्ट PDF (HPC): वास्तविक शिक्षक-दर्ज डेटा से 1-क्लिक द्विभाषी प्रगति कार्ड व विशेष सहयोग सूची तैयार।",
                        "Student-Wise Holistic Progress Card PDF: 1-click official bilingual HPC PDF built strictly from verified teacher records."
                    )
                ),
                moduleWorkflowSteps = listOf(
                    pick(lang, "1. कक्षा-विषय व दक्षता चुनें", "1. Pick Class & Skill"),
                    pick(lang, "2. 6 विधाओं में मूल्यांकन", "2. Assess 6 Modes"),
                    pick(lang, "3. ग्राफ व अंतर विश्लेषण", "3. Analyze Gaps"),
                    pick(lang, "4. HPC प्रगति कार्ड PDF", "4. Export HPC PDF")
                ),
                accentHex = "0F766E",
                highlightStrip = pick(
                    lang,
                    "NEP 2020 एवं समग्र प्रगति कार्ड (HPC) अनुरूप • 100% वास्तविक शिक्षक मूल्यांकन",
                    "Aligned with NEP 2020 Holistic Progress Card • 100% Authentic Teacher Data"
                ),
                moduleDrawableRes = R.drawable.img_ppt_dakshata_reports_1796386937471,
                screenshotTemplateKey = AppPresentationScreenshotRenderer.KEY_COMPETENCY_HPC,
                screenshotCaption = pick(lang, "मॉड्यूल 7 स्क्रीनशॉट: 6-विधा दक्षता मूल्यांकन व समग्र प्रगति कार्ड", "Module 7 Screenshot: 6-Mode Competency & HPC")
            ),

            // Slide 11: Module 8 — AI-Powered FLN Module (Classes 1–5 | Original H1–M3 Trackers)
            PresentationSlide(
                slideNumber = 11,
                badge = pick(lang, "मॉड्यूल 8 • AI-सक्षम FLN मॉड्यूल (कक्षा 1–5 | H1–M3)", "MODULE 8 • AI-POWERED FLN MODULE (CLASSES 1–5)"),
                title = pick(lang, "बुनियादी साक्षरता एवं संख्याज्ञान (FLN) — मूल प्रपत्र H1–M3 व AI सुधार योजना", "Foundational Literacy & Numeracy (FLN) — Original H1–M3 & AI Plans"),
                subtitle = pick(
                    lang,
                    "म.प्र. शासन के मूल 6 ट्रैकर प्रपत्रों (H1, M1, H2, M2, H3, M3) व कक्षा 4–5 ब्रिज का 100% प्रामाणिक डिजिटलीकरण",
                    "100% faithful digitization of original MP Govt H1–M3 trackers + Classes 4–5 bridge & Gemini AI plans"
                ),
                subModules = listOf(
                    pick(lang, "प्रपत्र H1–H3 (हिंदी)", "H1–H3 Hindi"),
                    pick(lang, "प्रपत्र M1–M3 (गणित)", "M1–M3 Maths"),
                    pick(lang, "कक्षा 4–5 ब्रिज FLN", "Class 4–5 Bridge"),
                    pick(lang, "AI साप्ताहिक समूह", "AI 3-Group Plan"),
                    pick(lang, "मूल प्रारूप PDF/Excel", "Original PDF/Excel")
                ),
                bullets = listOf(
                    pick(
                        lang,
                        "6 मूल शासकीय प्रपत्र 100% यथावत: कक्षा 1–3 हिंदी (H1, H2, H3) व गणित (M1, M2, M3) के सभी वास्तविक कॉलम, दक्षताएँ व स्तर।",
                        "All 6 Original Tracker Formats Preserved: Classes 1–3 Hindi (H1–H3) & Maths (M1–M3) with exact columns, criteria & levels."
                    ),
                    pick(
                        lang,
                        "सटीक मूल्यांकन शुद्धता: 'अमूल्यांकित (Not Assessed)' कभी शून्य (Level 0) नहीं बनता — बेसलाइन, मिडलाइन व एंडलाइन प्रगति का वास्तविक तुलनात्मक चार्ट।",
                        "Strict Assessment Integrity: 'Not Assessed' is never treated as Level 0 — genuine Baseline, Midline & Endline growth analytics."
                    ),
                    pick(
                        lang,
                        "Gemini AI 3-समूह उपचारात्मक योजना: विद्यार्थियों के वास्तविक FLN स्तर के अनुसार सघन सहयोग, मध्यम अभ्यास व समृद्धि समूहों हेतु साप्ताहिक गतिविधियाँ।",
                        "Gemini AI 3-Group Remedial Engine: Auto-generates weekly classroom activities for Intensive, Moderate & Enrichment groups."
                    ),
                    pick(
                        lang,
                        "मूल प्रपत्र A4 PDF व Excel एक्सपोर्ट: ब्लॉक/जिला निरीक्षण (BRCC/DEO) हेतु मूल शासकीय तालिका प्रारूप में 1-क्लिक प्रिंट-रेडी PDF व CSV/Excel।",
                        "Original Format A4 PDF & Excel Export: 1-click official inspection-ready PDF & spreadsheet matching the printed tracker sheets."
                    )
                ),
                moduleWorkflowSteps = listOf(
                    pick(lang, "1. प्रपत्र H1–M3 चुनें", "1. Pick H1–M3 Form"),
                    pick(lang, "2. स्तर L0–L4 दर्ज करें", "2. Record L0–L4"),
                    pick(lang, "3. AI समूह व योजना", "3. AI Remedial Plan"),
                    pick(lang, "4. मूल PDF / Excel", "4. Export PDF/Excel")
                ),
                accentHex = "D97706",
                highlightStrip = pick(
                    lang,
                    "निपुण भारत / मिशन अंकुर अनुरूप • 6 मूल शासकीय प्रपत्र • Not Assessed ≠ Level 0",
                    "NIPUN Bharat / Mission Ankur Aligned • 6 Authentic Formats • Not Assessed ≠ Level 0"
                ),
                moduleDrawableRes = R.drawable.img_ppt_dakshata_reports_1796386937471,
                screenshotTemplateKey = AppPresentationScreenshotRenderer.KEY_FLN_MODULE,
                screenshotCaption = pick(lang, "मॉड्यूल 8 स्क्रीनशॉट: AI FLN (कक्षा 1–5) मूल H1–M3 ट्रैकर", "Module 8 Screenshot: AI FLN Original H1–M3 Trackers")
            ),

            // Slide 12: Module 9 — AI Daily Lesson Plan Generator (Classes 1–8 | Teacher Diary)
            PresentationSlide(
                slideNumber = 12,
                badge = pick(lang, "मॉड्यूल 9 • AI दैनिक पाठ योजना निर्माता (कक्षा 1–8)", "MODULE 9 • AI DAILY LESSON PLAN GENERATOR (1–8)"),
                title = pick(lang, "AI दैनिक पाठ योजना निर्माता — सरल हिंदी शिक्षक डायरी (MP Board / NCERT)", "AI Daily Lesson Plan Generator — Practical Hindi Teacher Diary"),
                subtitle = pick(
                    lang,
                    "मैनुअल प्रविष्टि, अध्याय PDF या पाठ्यपुस्तक पेज की फोटो से 40 मिनट की व्यावहारिक गतिविधि-आधारित पाठ योजना",
                    "Generate realistic 40-min child-centred Hindi lesson plans via Manual Input, Chapter PDF or Textbook Photo"
                ),
                subModules = listOf(
                    pick(lang, "मैनुअल पाठ चयन", "Manual Builder"),
                    pick(lang, "पाठ्यपुस्तक PDF अपलोड", "Chapter PDF Input"),
                    pick(lang, "पेज फोटो AI स्कैन", "Book Photo Scan"),
                    pick(lang, "शिक्षक डायरी प्रारूप", "Teacher Diary View"),
                    pick(lang, "डायरी PDF व इतिहास", "Diary PDF & Archive")
                ),
                bullets = listOf(
                    pick(
                        lang,
                        "3 आसान इनपुट विकल्प: कक्षा (1–8), विषय व अध्याय मैनुअल चुनें, या NCERT अध्याय PDF अपलोड करें, या पुस्तक के पन्ने की फोटो खींचें।",
                        "3 Flexible Input Modes: Select Class (1–8), Subject & Chapter manually, upload Chapter PDF, or click a Textbook Page photo."
                    ),
                    pick(
                        lang,
                        "सरल, व्यावहारिक शिक्षक डायरी प्रारूप: सीखने के प्रतिफल (LO), TLM, पूर्व ज्ञान, 40-मिनट गतिविधि-आधारित शिक्षण प्रवाह, श्यामपट्ट कार्य व मूल्यांकन।",
                        "Ready-to-Write Teacher Diary Format: Learning Outcomes, TLM, Prior Knowledge, 40-min Activity Flow, Board Work & Assessment."
                    ),
                    pick(
                        lang,
                        "शासकीय विद्यालय परिस्थितियों के अनुकूल: सरल हिंदी भाषा, बाल-केंद्रित गतिविधि, कमज़ोर विद्यार्थियों हेतु उपचारात्मक अभ्यास व गृहकार्य शामिल।",
                        "Built for Govt School Classrooms: Clear Hindi language, zero-cost TLM activities, remedial tips & concise homework."
                    ),
                    pick(
                        lang,
                        "क्लाउड सेव, प्रिंट-रेडी PDF व प्राचार्य निगरानी: हर पाठ योजना तारीख व पीरियड सहित सेव होती है और 1 क्लिक में डायरी PDF/WhatsApp में शेयर।",
                        "Cloud Archive, PDF & Principal Oversight: Saves by date/period in Firestore with 1-click printable Teacher Diary PDF."
                    )
                ),
                moduleWorkflowSteps = listOf(
                    pick(lang, "1. मैनुअल/PDF/फोटो दें", "1. Pick Input Mode"),
                    pick(lang, "2. Gemini AI निर्माण", "2. AI Generates Plan"),
                    pick(lang, "3. संपादन व क्लाउड सेव", "3. Edit & Cloud Save"),
                    pick(lang, "4. डायरी PDF प्रिंट", "4. Print Diary PDF")
                ),
                accentHex = "4338CA",
                highlightStrip = pick(
                    lang,
                    "MP Board & NCERT कक्षा 1–8 • 10 सेकंड में शिक्षक डायरी पाठ योजना तैयार",
                    "MP Board & NCERT Classes 1–8 • Complete Teacher Diary Lesson Plan in 10 Seconds"
                ),
                moduleDrawableRes = R.drawable.img_ppt_dakshata_reports_1796386937471,
                screenshotTemplateKey = AppPresentationScreenshotRenderer.KEY_LESSON_PLAN_AI,
                screenshotCaption = pick(lang, "मॉड्यूल 9 स्क्रीनशॉट: AI दैनिक पाठ योजना व शिक्षक डायरी PDF", "Module 9 Screenshot: AI Daily Lesson Plan & Diary PDF")
            ),

            // Slide 13: Module 10 — Official Teacher, Staff & Student Full-Space ID Card Studio
            PresentationSlide(
                slideNumber = 13,
                badge = pick(lang, "मॉड्यूल 10 • आधिकारिक शिक्षक, स्टाफ व विद्यार्थी ID कार्ड", "MODULE 10 • OFFICIAL STAFF & STUDENT ID CARD STUDIO"),
                title = pick(lang, "फुल-स्पेस आकर्षक शिक्षक/स्टाफ एवं विद्यार्थी ID कार्ड (लोगो, फोटो व स्कूल पता)", "Full-Space Teacher/Staff & Student ID Cards (Big Font, Logo & Address)"),
                subtitle = pick(
                    lang,
                    "बड़े स्पष्ट फ़ॉन्ट, 100% स्पेस उपयोग, फोटो अपलोड, आधिकारिक SVBP लोगो एवं विद्यालय के पूर्ण पते सहित प्रिंट-रेडी कार्ड",
                    "Edge-to-edge attractive layout with bold large typography, photo picker, official school logo & full school address"
                ),
                subModules = listOf(
                    pick(lang, "शिक्षक व स्टाफ ID", "Teacher & Staff ID"),
                    pick(lang, "विद्यार्थी QR ID", "Student QR ID"),
                    pick(lang, "फोटो पिकर (Zero-Perm)", "Photo Picker"),
                    pick(lang, "लोगो व स्कूल पता", "Logo & Full Address"),
                    pick(lang, "A4 2×2 बैच प्रिंट", "A4 2×2 Batch PDF")
                ),
                bullets = listOf(
                    pick(
                        lang,
                        "फुल-स्पेस प्रीमियम शिक्षक व स्टाफ ID कार्ड: बड़े व स्पष्ट फ़ॉन्ट में नाम, पदनाम, Emp ID, विषय/कक्षा प्रभार, मोबाइल, ब्लड ग्रुप, फोटो, लोगो व पूर्ण स्कूल पता।",
                        "Full-Space Teacher & Staff ID Cards: Big bold typography showing Name, Designation, Emp ID, Subjects/Class, Mobile, Blood Group, Photo, Logo & School Address."
                    ),
                    pick(
                        lang,
                        "आधिकारिक स्कूल लोगो व पूर्ण पता हर कार्ड पर: शिक्षक, स्टाफ एवं विद्यार्थी — सभी ID कार्ड्स में SVBP सांदीपनि लोगो और 'ए.बी. रोड, शाजापुर (म.प्र.)' स्पष्ट अंकित।",
                        "Official Logo & Full School Address on Every Card: Unified SVBP Sandipani emblem and complete campus address on both Staff & Student IDs."
                    ),
                    pick(
                        lang,
                        "तत्काल फोटो अपलोड व सुरक्षित स्टोरेज: बिना स्टोरेज अनुमति के Android Photo Picker से स्टाफ/छात्र फोटो लगाएँ और क्लाउड में सहेजें।",
                        "Zero-Permission Photo Upload: Attach crisp staff or student photos via Android Photo Picker directly from the ID Card Studio."
                    ),
                    pick(
                        lang,
                        "सिंगल HD PNG, PDF, प्रिंट व A4 2×2 बैच एक्सपोर्ट: QR सत्यापन, बारकोड व प्राचार्य हस्ताक्षर सहित तुरंत प्रिंट या WhatsApp पर साझा करें।",
                        "Single HD PNG/PDF, Direct Print & A4 2×2 Batch PDF: Includes scannable QR, Code-128 barcode & Principal signature."
                    )
                ),
                moduleWorkflowSteps = listOf(
                    pick(lang, "1. स्टाफ/छात्र चुनें", "1. Select Member"),
                    pick(lang, "2. फोटो व पता जाँचें", "2. Photo & Address"),
                    pick(lang, "3. लाइव कार्ड प्रीव्यू", "3. Live Card Preview"),
                    pick(lang, "4. PDF / PNG / प्रिंट", "4. Export / Print")
                ),
                accentHex = "B45309",
                highlightStrip = pick(
                    lang,
                    "100% स्पेस उपयोग • बड़े बोल्ड फ़ॉन्ट • आधिकारिक SVBP लोगो + पूर्ण विद्यालय पता",
                    "Full-Space Layout • Big Bold Typography • Official School Logo + Full Campus Address"
                ),
                moduleDrawableRes = R.drawable.img_ppt_students_idcards_1796386933713,
                screenshotTemplateKey = AppPresentationScreenshotRenderer.KEY_STAFF_ID_CARDS,
                screenshotCaption = pick(lang, "मॉड्यूल 10 स्क्रीनशॉट: फुल-स्पेस शिक्षक/स्टाफ व विद्यार्थी ID कार्ड", "Module 10 Screenshot: Full-Space Staff & Student ID Studio")
            ),

            // Slide 14: Module 11 — School Bus Transport, Dual Tracking & GPS Map
            PresentationSlide(
                slideNumber = 14,
                badge = pick(lang, "मॉड्यूल 11 • स्कूल बस परिवहन व लाइव GPS", "MODULE 11 • SCHOOL BUS TRANSPORT & LIVE GPS"),
                title = pick(lang, "बस आगमन/प्रस्थान दोहरी उपस्थिति, पिकअप विश्लेषण व रूट GPS मैप", "Bus Arrival/Departure Dual Attendance, Pickup Sync & GPS Map"),
                subtitle = pick(
                    lang,
                    "कंडक्टर, चालक और बस प्रभारी शिक्षक हेतु प्रातः पिकअप व दोपहर सुरक्षित ड्रॉप ट्रैकिंग",
                    "Two-event Morning Pickup & Afternoon Drop tracking for Conductor, Driver & Bus In-Charge"
                ),
                subModules = listOf(
                    pick(lang, "प्रातः बस आगमन", "Morning Pickup"),
                    pick(lang, "दोपहर बस प्रस्थान", "Afternoon Drop"),
                    pick(lang, "लाइव GPS रूट मैप", "Live GPS Route Map"),
                    pick(lang, "कक्षा क्रॉस-चेक", "Class Cross-Check"),
                    pick(lang, "दिनांक-समय अलर्ट", "Date-Time Alerts")
                ),
                bullets = listOf(
                    pick(
                        lang,
                        "दोहरी बस उपस्थिति: प्रातः आगमन (Pickup) व दोपहर प्रस्थान (Departure) के लिए अलग-अलग समय-मुहर युक्त लॉक्ड रिकॉर्ड।",
                        "Dual Trip Tracking: Separate timestamped & locked records for Morning Pickup and Afternoon Departure."
                    ),
                    pick(
                        lang,
                        "कक्षा उपस्थिति से सीधा समन्वय: बस में चढ़े छात्र कक्षा शिक्षक स्क्रीन पर नाम, रोल व समय सहित 'उपस्थित' बैज के साथ दिखते हैं।",
                        "Auto Class Attribution: Bus-boarded students appear immediately inside Class Teacher attendance with marker name & role."
                    ),
                    pick(
                        lang,
                        "रूट व स्टॉप प्रबंधन: हर बस का नंबर, चालक/कंडक्टर संपर्क, स्टॉप सूची, आवंटित छात्र व लाइव GPS मानचित्र।",
                        "Route & Stop Management: Manage bus numbers, crew contacts, stops, assigned rosters & live OSM/GPS map."
                    ),
                    pick(
                        lang,
                        "तत्काल सुरक्षा सूचना: आगमन व प्रस्थान दोनों समय प्राचार्य और संबंधित कक्षा शिक्षक को लाइव अलर्ट।",
                        "Instant Safety Alerts: Notifies Principal and Class Teacher immediately upon arrival & departure completion."
                    )
                ),
                moduleWorkflowSteps = listOf(
                    pick(lang, "1. बस रूट व ट्रिप चुनें", "1. Pick Route & Trip"),
                    pick(lang, "2. बोर्डिंग QR/टैप मार्क", "2. Mark Boarding"),
                    pick(lang, "3. कक्षा सूची ऑटो-सिंक", "3. Auto-Sync Class"),
                    pick(lang, "4. सुरक्षित ड्रॉप अलर्ट", "4. Safe Drop Alert")
                ),
                accentHex = "D97706",
                highlightStrip = pick(
                    lang,
                    "आगमन + प्रस्थान पूर्ण सुरक्षा चक्र • शून्य लापता छात्र जोखिम",
                    "Complete Arrival + Departure Safety Loop • Zero Unaccounted Student Risk"
                ),
                moduleDrawableRes = R.drawable.img_ppt_bus_transport_1796386968971,
                screenshotCaption = pick(lang, "मॉड्यूल 11 स्क्रीनशॉट: बस आगमन/प्रस्थान एवं GPS रूट मैप", "Module 11 Screenshot: Bus Attendance & GPS Map")
            ),

            // Slide 15: Module 12 — Birthday Wishes Hub, Bilingual Pre-Messages & Poster Studio
            PresentationSlide(
                slideNumber = 15,
                badge = pick(lang, "मॉड्यूल 12 • जन्मदिन बधाई हब एवं पोस्टर स्टूडियो", "MODULE 12 • BIRTHDAY WISHES & POSTER STUDIO"),
                title = pick(lang, "विद्यार्थी व स्टाफ जन्मदिन टैब, हिंदी/English संदेश व ब्रांडेड पोस्टर मेकर", "Student & Staff Birthday Hub, Bilingual Wishes & Poster Studio"),
                subtitle = pick(
                    lang,
                    "अलग जन्मदिन बधाई टैब, खारिज करने योग्य (Dismissible) सूचनाएँ, प्री-लिखित संदेश व वैकल्पिक स्कूल-लोगो पोस्टर",
                    "Dedicated birthday wish tab, dismissible alerts, Hindi/English templates & optional branded posters"
                ),
                subModules = listOf(
                    pick(lang, "आज के जन्मदिन टैब", "Today's Birthdays Tab"),
                    pick(lang, "हिंदी/English प्री-मैसेज", "Hindi/Eng Templates"),
                    pick(lang, "खारिज योग्य अलर्ट", "Dismissible Alerts"),
                    pick(lang, "जन्मदिन पोस्टर मेकर", "Birthday Poster Maker"),
                    pick(lang, "1-टैप WhatsApp शेयर", "1-Tap WhatsApp Share")
                ),
                bullets = listOf(
                    pick(
                        lang,
                        "समर्पित जन्मदिन टैब: आज व आगामी जन्मदिन वाले सभी विद्यार्थियों और शिक्षक/स्टाफ की स्वतः पहचान (DOB के आधार पर)।",
                        "Dedicated Birthday Tab: Automatically detects today's & upcoming birthdays for both Students and Teachers/Staff from DOB."
                    ),
                    pick(
                        lang,
                        "प्री-लिखित हिंदी एवं English बधाई संदेश: एक क्लिक में औपचारिक या स्नेहपूर्ण संदेश चुनें, संपादित करें व सीधे WhatsApp/SMS से भेजें।",
                        "Ready Hindi & English Pre-Messages: Choose warm Hindi or English greetings, customize instantly & send via WhatsApp/SMS."
                    ),
                    pick(
                        lang,
                        "खारिज करने योग्य सूचना (Dismissible): बधाई भेजने या देखने के बाद जन्मदिन अलर्ट बैनर को साफ़ तरीके से Dismiss करें।",
                        "Dismissible Notification Banner: Cleanly dismiss birthday alerts once wished so the dashboard stays clutter-free."
                    ),
                    pick(
                        lang,
                        "वैकल्पिक ब्रांडेड जन्मदिन पोस्टर: आधिकारिक SVBP सांदीपनि लोगो, छात्र/स्टाफ नाम व शुभकामना संदेश सहित सुंदर PNG पोस्टर डाउनलोड व शेयर करें।",
                        "Optional Branded Birthday Poster: Generate high-res PNG birthday posters with official school logo & share on WhatsApp."
                    )
                ),
                moduleWorkflowSteps = listOf(
                    pick(lang, "1. जन्मदिन टैब खोलें", "1. Open Birthday Tab"),
                    pick(lang, "2. हिंदी/Eng संदेश चुनें", "2. Pick Hi/En Wish"),
                    pick(lang, "3. वैकल्पिक पोस्टर बनाएँ", "3. Optional Poster"),
                    pick(lang, "4. WhatsApp व Dismiss", "4. Share & Dismiss")
                ),
                accentHex = "DB2777",
                highlightStrip = pick(
                    lang,
                    "हर विद्यार्थी व शिक्षक का विशेष दिन यादगार • 1-क्लिक ब्रांडेड पोस्टर व बधाई",
                    "Celebrate Every Student & Staff Member • 1-Click Branded Poster & Wishes"
                ),
                moduleDrawableRes = R.drawable.img_ppt_students_idcards_1796386933713,
                screenshotTemplateKey = AppPresentationScreenshotRenderer.KEY_BIRTHDAY_STUDIO,
                screenshotCaption = pick(lang, "मॉड्यूल 12 स्क्रीनशॉट: जन्मदिन बधाई टैब व पोस्टर स्टूडियो", "Module 12 Screenshot: Birthday Wishes & Poster Studio")
            ),

            // Slide 16: Module 13 — Academic Hub, Digital Notice Board & Gemini AI Assistant
            PresentationSlide(
                slideNumber = 16,
                badge = pick(lang, "मॉड्यूल 13 • शैक्षणिक हब, नोटिस बोर्ड व Gemini AI", "MODULE 13 • ACADEMICS, NOTICES & GEMINI AI"),
                title = pick(lang, "गृहकार्य, डिजिटल नोटिस बोर्ड (एक्सपायरी नियंत्रण) एवं Gemini AI सहायक", "Homework Hub, Timed Digital Notices & Gemini AI Assistant"),
                subtitle = pick(
                    lang,
                    "कक्षावार गृहकार्य व असाइनमेंट, समयबद्ध स्कूल परिपत्र और स्मार्ट Gemini AI चैट सहायक",
                    "Class-wise homework & assignments, expiry-controlled circulars & Gemini AI school assistant"
                ),
                subModules = listOf(
                    pick(lang, "गृहकार्य व असाइनमेंट", "Homework & Tasks"),
                    pick(lang, "डिजिटल नोटिस बोर्ड", "Digital Notice Board"),
                    pick(lang, "एक्सपायरी / पिन नियंत्रण", "Expiry / Pin Control"),
                    pick(lang, "Gemini AI स्कूल चैट", "Gemini AI Assistant"),
                    pick(lang, "WhatsApp ड्राफ्टर", "WhatsApp Drafter")
                ),
                bullets = listOf(
                    pick(
                        lang,
                        "गृहकार्य व शैक्षणिक ट्रैकर: विषय शिक्षक कक्षावार गृहकार्य, अध्ययन सामग्री व नियत तिथि सीधे विद्यार्थियों व अभिभावकों को भेजें।",
                        "Homework & Assignment Hub: Subject teachers post class-wise homework, study tasks & due dates for students and parents."
                    ),
                    pick(
                        lang,
                        "स्मार्ट नोटिस बोर्ड: प्राचार्य द्वारा नियंत्रित परिपत्र — कस्टम एक्सपायरी तिथि (जैसे 7 दिन) या स्थायी पिन (Infinite) विकल्प।",
                        "Timed Notice Board: Principal publishes circulars with custom Expiry Dates or Infinite pinning for key school orders."
                    ),
                    pick(
                        lang,
                        "Gemini AI स्मार्ट स्कूल सहायक: हिंदी व English में अभिभावक WhatsApp नोटिस, PTM संदेश, अवकाश सूचना व लाइव उपस्थिति सारांश लिखें।",
                        "Gemini AI Smart Assistant: Drafts polite Hindi/English WhatsApp parent messages, PTM notices & summarizes live metrics."
                    ),
                    pick(
                        lang,
                        "शाजापुर स्थानीय बस रूट व मैप मार्गदर्शन: एबी रोड, मक्सी, बेरछा, आगर रोड, शुजालपुर व लालघाटी आदि रूट नियोजन सहायता।",
                        "Local Shajapur Bus Route Help: Practical route planning & Google Maps guidance around Shajapur campus."
                    )
                ),
                moduleWorkflowSteps = listOf(
                    pick(lang, "1. नोटिस/गृहकार्य चुनें", "1. Open Hub / AI"),
                    pick(lang, "2. AI से ड्राफ्ट तैयार", "2. Draft with AI"),
                    pick(lang, "3. अवधि / कक्षा चुनें", "3. Set Target/Expiry"),
                    pick(lang, "4. प्रकाशित व शेयर करें", "4. Publish & Share")
                ),
                accentHex = "4338CA",
                highlightStrip = pick(
                    lang,
                    "तुरंत अभिभावक संवाद • Firebase AI Logic (Gemini) से स्मार्ट लेखन सहायता",
                    "Instant School-Parent Communication • Powered by Firebase AI Logic (Gemini)"
                ),
                moduleDrawableRes = R.drawable.img_ppt_dashboard_attendance_1796386931667,
                screenshotTemplateKey = AppPresentationScreenshotRenderer.KEY_ACADEMIC_AI_CHAT,
                screenshotCaption = pick(lang, "मॉड्यूल 13 स्क्रीनशॉट: नोटिस बोर्ड व Gemini AI सहायक", "Module 13 Screenshot: Notices & Gemini AI Chat")
            ),

            // Slide 17: Module 14 — Consolidated Reports, Class Teacher Reports, Official Logo PDFs & PPTX Studio
            PresentationSlide(
                slideNumber = 17,
                badge = pick(lang, "मॉड्यूल 14 • रिपोर्ट्स, क्लास टीचर रिपोर्ट व PPTX स्टूडियो", "MODULE 14 • REPORTS CENTER, CLASS REPORTS & PPTX"),
                title = pick(lang, "आधिकारिक रिपोर्ट सेंटर: मासिक 1–31, क्लास टीचर, अल्पसंख्यक व 33-स्लाइड PPTX", "Official Reports: Monthly Register, Class Teacher, Minority & PPTX"),
                subtitle = pick(
                    lang,
                    "सभी रिपोर्ट्स व ID कार्ड में एकसमान SVBP सांदीपनि लोगो मानक — DEO / BEO निरीक्षण हेतु 1-क्लिक तैयार",
                    "Unified official SVBP Sandipani logo on all PDFs & ID cards — 1-click ready for DEO / BEO reviews"
                ),
                subModules = listOf(
                    pick(lang, "मासिक 1–31 व दैनिक रजिस्टर", "Monthly & Daily Register"),
                    pick(lang, "क्लास टीचर रिपोर्ट्स", "Class Teacher Reports"),
                    pick(lang, "अल्पसंख्यक व अर्ली डिपार्चर", "Minority & Early Exit"),
                    pick(lang, "दक्षता HPC व प्रतिभा PDF", "HPC & Pratibha PDF"),
                    pick(lang, "33-स्लाइड PPTX व PDF", "33-Slide PPTX Studio")
                ),
                bullets = listOf(
                    pick(
                        lang,
                        "मासिक 1–31 एवं दैनिक उपस्थिति रजिस्टर PDF: A4 लैंडस्केप प्रारूप में दैनिक P/A/L, कुल योग, प्रतिशत व प्राचार्य/शिक्षक हस्ताक्षर ब्लॉक।",
                        "Monthly 1–31 & Daily Register PDF: Official A4 Landscape grid with daily status, totals, percentage & signature blocks."
                    ),
                    pick(
                        lang,
                        "क्लास टीचर रिपोर्ट्स, अल्पसंख्यक (Minority Auto-Identify) व अर्ली डिपार्चर रिपोर्ट: कक्षा शिक्षकों के डिफ़ॉल्ट व्यू/एक्सपोर्ट अनुमतियों सहित।" ,
                        "Class Teacher, Minority Auto-Identify & Early Departure Reports: Built-in default view & PDF export rights for Class Teachers."
                    ),
                    pick(
                        lang,
                        "प्रतिभा पर्व 3-पेज विश्लेषण व दक्षता HPC कार्ड: दोनों मॉड्यूल से सिंगल-लोगो आधिकारिक PDF तुरंत डाउनलोड, प्रिंट व शेयर करें।",
                        "Pratibha Parv & Competency HPC PDFs: Instant download, print preview & WhatsApp share with single official logo."
                    ),
                    pick(
                        lang,
                        "इन-ऐप PowerPoint (.pptx) व PDF प्रेजेंटेशन स्टूडियो: हिंदी, English और द्विभाषी संस्करणों में 33-स्लाइड आधिकारिक डेक।",
                        "In-App PowerPoint (.pptx) & PDF Studio: Generates complete 33-slide official presentation in Hindi, English & Bilingual."
                    )
                ),
                moduleWorkflowSteps = listOf(
                    pick(lang, "1. रिपोर्ट प्रकार चुनें", "1. Select Report Type"),
                    pick(lang, "2. कक्षा/माह फ़िल्टर करें", "2. Choose Filters"),
                    pick(lang, "3. पिंच ज़ूम व Vico ग्राफ़", "3. Pinch Zoom & Vico"),
                    pick(lang, "4. 100% A4 PDF एक्सपोर्ट", "4. Save 100% A4 PDF")
                ),
                accentHex = "0369A1",
                highlightStrip = pick(
                    lang,
                    "Vico प्रदर्शन ट्रेंड व ग्रेड वितरण ग्राफ़ • 100% कागज़-रहित निरीक्षण तैयारी",
                    "Vico Performance Trend & Grade Distribution Charts • 100% Paperless Inspection Readiness"
                ),
                moduleDrawableRes = R.drawable.img_ppt_dakshata_reports_1796386937471,
                screenshotTemplateKey = AppPresentationScreenshotRenderer.KEY_REPORTS_CENTER,
                screenshotCaption = pick(lang, "मॉड्यूल 14 स्क्रीनशॉट: आधिकारिक PDF, Excel व Vico रिपोर्ट सेंटर", "Module 14 Screenshot: Official PDF, Excel & Vico Report Center")
            ),

            // Slide 18: Module 15 — MPBSE Class 9–12 Streams, Split Marks Entry, CCLE/UMANG & Official Marksheets
            PresentationSlide(
                slideNumber = 18,
                badge = pick(lang, "मॉड्यूल 15 • MPBSE कक्षा 9–12 संकाय, अंक व अंकसूची", "MODULE 15 • MPBSE CLASS 9–12 EXAMS, STREAMS & MARKSHEETS"),
                title = pick(lang, "MPBSE कक्षा 9–12 संकाय/विषय समूह, विभाजित अंक प्रविष्टि, CCLE/UMANG व A4 अंकसूची", "MPBSE Class 9–12 Streams, Split Marks Entry, CCLE/UMANG & Marksheets"),
                subtitle = pick(
                    lang,
                    "हाईस्कूल (Basic/Standard गणित, Best-of-5) एवं हायर सेकेंडरी (PCM/PCB/Commerce/Arts/Agri/NSQF) हेतु पूर्ण बोर्ड पैटर्न",
                    "Complete MP Board pattern for High School (Basic/Standard Maths, Best-of-5) & Higher Secondary Streams"
                ),
                subModules = listOf(
                    pick(lang, "कक्षा 9–10 व Basic/Std गणित", "Class 9–10 & Basic/Std Maths"),
                    pick(lang, "11–12 संकाय (PCM/PCB/Com/Arts)", "11–12 Stream Groups"),
                    pick(lang, "थ्योरी + प्रैक्टिकल अंक", "Split Theory/Practical"),
                    pick(lang, "CCLE व उमंग (UMANG)", "CCLE & UMANG Grades"),
                    pick(lang, "MPBSE A4 अंकसूची PDF", "Official A4 Marksheet")
                ),
                bullets = listOf(
                    pick(
                        lang,
                        "कक्षा 9–10 (हाईस्कूल): 6 मुख्य विषय (75 थ्योरी + 25 प्रोजेक्ट), Basic बनाम Standard गणित टैगिंग, NSQF व्यावसायिक/AI विषय एवं MPBSE 'Best of 5' ऑटो परिणाम गणना।",
                        "Class 9–10 (High School): 6 core subjects (75 Theory + 25 Internal), Basic vs Standard Maths tagging, NSQF Vocational/AI & configurable MPBSE 'Best of 5' calculation."
                    ),
                    pick(
                        lang,
                        "कक्षा 11–12 (हायर सेकेंडरी): विज्ञान (PCM/PCB/PCMB), वाणिज्य, कला/मानविकी, कृषि व गृह विज्ञान संकाय + 70+30 प्रैक्टिकल विभाजित अंक प्रविष्टि।",
                        "Class 11–12 (Higher Secondary): Science (PCM/PCB/PCMB), Commerce, Arts, Agriculture & Home Science streams with 70+30 split Theory/Practical marks entry."
                    ),
                    pick(
                        lang,
                        "CCLE एवं उमंग (UMANG) गतिविधि ट्रैकर: बालसभा, खेल, योग, साहित्यिक/सांस्कृतिक व जीवन कौशल सत्र लॉग तथा ग्रेड (A+ से D) सीधे अंकसूची में।",
                        "CCLE & UMANG Co-Scholastic Hub: Log Balsabha, Sports, Yoga & Life Skills sessions with A+ to D grades auto-merged into student marksheets."
                    ),
                    pick(
                        lang,
                        "आधिकारिक MP बोर्ड A4 पोर्ट्रेट अंकसूची PDF: छात्र फोटो, थ्योरी/प्रैक्टिकल कॉलम, डिवीज़न (1st/2nd/3rd/Distinction), पूरक (Supplementary) स्थिति व सत्यापन QR।",
                        "Official MP Board A4 Portrait Marksheet PDF: Student photo, split columns, Division/Distinction/Supplementary flags, Principal seal & verification QR."
                    )
                ),
                moduleWorkflowSteps = listOf(
                    pick(lang, "1. संकाय व गणित स्तर चुनें", "1. Assign Stream/Maths"),
                    pick(lang, "2. विभाजित अंक भरें", "2. Enter Split Marks"),
                    pick(lang, "3. CCLE/Best-of-5 जाँच", "3. Auto Best-of-5"),
                    pick(lang, "4. A4 अंकसूची PDF प्रिंट", "4. Print A4 Marksheet")
                ),
                accentHex = "1E3A8A",
                highlightStrip = pick(
                    lang,
                    "100% MPBSE व DPI म.प्र. मानकों के अनुरूप • कक्षा 1–8 प्रतिभा पर्व व 9–12 बोर्ड पैटर्न एक साथ",
                    "100% Aligned with MPBSE & DPI MP Norms • Classes 1–8 & 9–12 Unified Exam Engine"
                ),
                moduleDrawableRes = R.drawable.img_ppt_dakshata_reports_1796386937471,
                screenshotTemplateKey = AppPresentationScreenshotRenderer.KEY_MPBSE_EXAMS_9_12,
                screenshotCaption = pick(lang, "मॉड्यूल 15 स्क्रीनशॉट: MPBSE 9–12 संकाय, विभाजित अंक व अंकसूची", "Module 15 Screenshot: MPBSE 9–12 Streams & Marksheet Hub")
            ),

            // Slide 19: Module 16 — Official DPI MP Pre-Board 2026–27 & Animated Examination Time Table Generator
            PresentationSlide(
                slideNumber = 19,
                badge = pick(lang, "मॉड्यूल 16 • DPI म.प्र. प्रीबोर्ड 2026–27 व एनिमेटेड समय-सारिणी", "MODULE 16 • DPI MP PRE-BOARD 2026–27 & ANIMATED TIMETABLE"),
                title = pick(lang, "आधिकारिक DPI प्रीबोर्ड 2026–27 समय-सारिणी, ऑटो डेटशीट जनरेटर व एनिमेटेड टाइमटेबल", "Official DPI Pre-Board 2026–27, Date Sheet Generator & Animated Timetables"),
                subtitle = pick(
                    lang,
                    "कक्षा 10वीं व 12वीं (परिशिष्ट-2) प्री-लोडेड शेड्यूल, गैप-डेज़ ऑटो जनरेटर, ग्लोइंग शिफ्ट बैज व एनिमेटेड दैनिक/परीक्षा टाइमटेबल",
                    "Pre-loaded Class 10 & 12 (परिशिष्ट-2) schedules, gap-days generator, glowing shift badges & animated timetables"
                ),
                subModules = listOf(
                    pick(lang, "DPI प्रीबोर्ड 2026–27", "DPI Pre-Board 2026–27"),
                    pick(lang, "7 परीक्षा श्रेणियाँ", "7 Exam Categories"),
                    pick(lang, "गैप-डेज़ ऑटो शेड्यूल", "Gap-Days Auto Build"),
                    pick(lang, "अवकाश पुनर्निर्धारण", "Holiday Reschedule"),
                    pick(lang, "एनिमेटेड टाइमटेबल व ग्लो", "Animated UI & Glow")
                ),
                bullets = listOf(
                    pick(
                        lang,
                        "आधिकारिक DPI म.प्र. प्रीबोर्ड 2026–27 प्री-लोडेड: परिपत्र क्र./असे.सेल/प्रीबोर्ड/2026-27/ (11:00–2:00, रिपोर्टिंग 10:30 AM), कक्षा 10वीं (11–21 जन 2027) व 12वीं (09–23 जन 2027) तथा सभी 6 आधिकारिक निर्देश।",
                        "Pre-Loaded Official DPI MP Pre-Board 2026–27: Circular ref, 11:00 AM–02:00 PM shift (10:30 AM reporting), Class 10 (11–21 Jan) & Class 12 (09–23 Jan) + all 6 official instructions."
                    ),
                    pick(
                        lang,
                        "सभी 7 परीक्षा श्रेणियाँ व क्लैश गार्ड: मासिक, त्रैमासिक, अर्धवार्षिक, प्री-बोर्ड, स्थानीय वार्षिक, वार्षिक व पूरक परीक्षा + रविवार/अवकाश व छात्र विषय-टकराव स्वतः रोकथाम।",
                        "All 7 Exam Categories & Clash Guard: Monthly, Quarterly, Half-Yearly, Pre-Board, Local Annual, Annual & Supplementary with Sunday/Holiday & student subject-clash detection."
                    ),
                    pick(
                        lang,
                        "प्राचार्य स्थानीय अवकाश पुनर्निर्धारण व A4 नोटिस-बोर्ड PDF: DPI निर्देश #1/#2 के अनुसार वैध विंडो में तिथि बदलाव + लैंडस्केप/पोर्ट्रेट A4 PDF व Excel/CSV एक्सपोर्ट।",
                        "Principal Local Holiday Reschedule & Notice-Board PDF: Reschedule within DPI window per Instruction #1/#2 + print-ready A4 Landscape/Portrait PDF & Excel/CSV."
                    ),
                    pick(
                        lang,
                        "एनिमेटेड परीक्षा एवं दैनिक समय-सारिणी UI: स्मूथ स्प्रिंग कार्ड एनीमेशन, सक्रिय पाली व समय बैज पर सॉफ्ट ग्लोइंग पल्स, दिशात्मक दिन स्लाइड व लाइव-नाउ बीकन।",
                        "Animated Exam & Daily Timetable UI: Smooth spring staggered cards, subtle glowing pulse on active shift/timing badges, directional day slides & pulsing Live-Now beacon."
                    )
                ),
                moduleWorkflowSteps = listOf(
                    pick(lang, "1. DPI प्रीबोर्ड / ऑटो लोड", "1. Load DPI / Auto"),
                    pick(lang, "2. अवकाश व क्लैश जाँच", "2. Check Clashes"),
                    pick(lang, "3. एनिमेटेड डेटशीट देखें", "3. Animated Preview"),
                    pick(lang, "4. A4 नोटिस PDF प्रिंट", "4. Print Notice PDF")
                ),
                accentHex = "0F766E",
                highlightStrip = pick(
                    lang,
                    "लोक शिक्षण संचालनालय म.प्र. (भोपाल) परिशिष्ट-2 मानक • ग्लोइंग शिफ्ट बैज व 1-क्लिक A4 नोटिस-बोर्ड PDF",
                    "DPI Madhya Pradesh (Bhopal) Official Format • Glowing Shift Badges & 1-Click A4 Notice-Board PDF"
                ),
                moduleDrawableRes = R.drawable.img_ppt_teacher_timetable_1796386935507,
                screenshotTemplateKey = AppPresentationScreenshotRenderer.KEY_DPI_PREBOARD_TIMETABLE,
                screenshotCaption = pick(lang, "मॉड्यूल 16 स्क्रीनशॉट: DPI प्रीबोर्ड 2026–27 व एनिमेटेड समय-सारिणी", "Module 16 Screenshot: DPI Pre-Board 2026–27 & Animated Timetable")
            ),

            // Slide 20: Module 17 — Student Admit Card (प्रवेश पत्र) Studio & Live Exam Room Entry QR Scanner
            PresentationSlide(
                slideNumber = 20,
                badge = pick(lang, "मॉड्यूल 17 • प्रवेश पत्र (ADMIT CARD) एवं लाइव कक्ष प्रवेश QR स्कैनर", "MODULE 17 • ADMIT CARD STUDIO & LIVE EXAM ROOM QR SCANNER"),
                title = pick(lang, "व्यक्तिगत प्रवेश पत्र, बैठक व्यवस्था, 75% उपस्थिति गेट व लाइव कक्ष प्रवेश QR सत्यापन", "Personalized Admit Cards, Seating Plan, 75% Gate & Live Room Entry QR Scanner"),
                subtitle = pick(
                    lang,
                    "ऑटो रोल नं./कक्ष आवंटन, तिथि-वार पर्यवेक्षक ड्यूटी मांग तथा शिक्षक के मोबाइल से CameraX + ML Kit तत्काल QR प्रवेश जाँच",
                    "Auto Roll/Room allocation, date-wise invigilator demand & instant CameraX + ML Kit teacher QR gate verification"
                ),
                subModules = listOf(
                    pick(lang, "ऑटो रोल नं. व कक्ष सीट", "Auto Roll & Seating"),
                    pick(lang, "75% उपस्थिति होल्ड गेट", "75% Hold / Override"),
                    pick(lang, "2-per-A4 प्रवेश पत्र PDF", "2-per-A4 / Full PDF"),
                    pick(lang, "तिथि-वार ड्यूटी कैलकुलेटर", "Date-Wise Duty Plan"),
                    pick(lang, "लाइव कक्ष प्रवेश QR स्कैनर", "Live Entry QR Scanner")
                ),
                bullets = listOf(
                    pick(
                        lang,
                        "व्यक्तिगत प्रवेश पत्र (प्रवेश पत्र स्टूडियो): प्रत्येक छात्र के केवल पंजीकृत विषय (Basic/Standard गणित, PCM/Arts, NSQF/AI), फोटो, QR कोड, 2-per-A4 कटिंग लाइन PDF व छात्र सेल्फ-व्यू।",
                        "Personalized Admit Cards: Lists only each student's enrolled subjects (Basic/Std Maths, PCM/Arts, NSQF/AI), portrait photo, QR code, 2-per-A4 PDF & Student Self-View."
                    ),
                    pick(
                        lang,
                        "ऑटो बैठक व्यवस्था व तिथि-वार ड्यूटी: एक क्लिक में रोल नंबर, कक्ष व सीट आवंटन, 75% उपस्थिति चेक (प्राचार्य Hold/Allow नियंत्रण) तथा प्रत्येक परीक्षा तिथि हेतु आवश्यक कक्ष व पर्यवेक्षक संख्या।",
                        "Auto Seating & Date-Wise Invigilation: 1-click Roll/Room/Seat allocation, 75% attendance gate (Principal Hold/Allow) & date-wise room + invigilator demand calculator."
                    ),
                    pick(
                        lang,
                        "लाइव कक्ष प्रवेश QR स्कैनर (CameraX + ML Kit): शिक्षक/पर्यवेक्षक परीक्षा कक्ष के द्वार पर प्रवेश पत्र QR स्कैन करते ही छात्र फोटो, कक्ष/सीट व आज का पेपर 1 सेकंड में सत्यापित करते हैं।",
                        "Live Exam Room Entry QR Scanner (CameraX + ML Kit): Invigilators scan student admit card QR at room entry to verify photo, room/seat & today's paper in under 1 second."
                    ),
                    pick(
                        lang,
                        "स्मार्ट अलर्ट व गेट चेक-इन लॉग: सही प्रवेश (हरा), गलत कक्ष / आज पेपर नहीं (नारंगी), होल्ड / अमान्य QR (लाल), ऑडियो-वाइब्रेशन अलर्ट, टॉर्च, मैनुअल रोल नंबर खोज व लाइव चेक-इन लॉग।",
                        "Smart Gate Alerts & Check-In Log: Green (Approved), Amber (Wrong Room / No Paper Today), Red (On Hold / Invalid) with sound/haptic feedback, torch, manual lookup & live log."
                    )
                ),
                moduleWorkflowSteps = listOf(
                    pick(lang, "1. रोल व कक्ष आवंटन", "1. Allocate Roll/Room"),
                    pick(lang, "2. 75% गेट व PDF प्रिंट", "2. 75% Check & Print"),
                    pick(lang, "3. कक्ष द्वार पर QR स्कैन", "3. Scan QR at Gate"),
                    pick(lang, "4. लाइव चेक-इन लॉग", "4. Live Gate Log")
                ),
                accentHex = "15803D",
                highlightStrip = pick(
                    lang,
                    "शून्य गलत कक्ष प्रवेश • लाइव 75% होल्ड सुरक्षा • 1-सेकंड CameraX + ML Kit QR सत्यापन",
                    "Zero Wrong-Room Entry • Live 75% Hold Enforcement • 1-Second CameraX + ML Kit Verification"
                ),
                moduleDrawableRes = R.drawable.img_ppt_students_idcards_1796386933713,
                screenshotTemplateKey = AppPresentationScreenshotRenderer.KEY_ADMIT_CARD_QR_GATE,
                screenshotCaption = pick(lang, "मॉड्यूल 17 स्क्रीनशॉट: प्रवेश पत्र एवं लाइव कक्ष प्रवेश QR स्कैनर", "Module 17 Screenshot: Admit Card Studio & Live Entry QR Scanner")
            ),

            // Slide 21: Module 18 — Multi-Theme Eye-Comfort System, Vico Analytics Charts & Super Admin Dynamic Permissions
            PresentationSlide(
                slideNumber = 21,
                badge = pick(lang, "मॉड्यूल 18 • 5 आई-फ्रेंडली थीम, Vico ग्राफ़ व Super Admin कंसोल", "MODULE 18 • 5 EYE-COMFORT THEMES, VICO CHARTS & SUPER ADMIN"),
                title = pick(lang, "5 आई-फ्रेंडली थीम सिस्टम, Vico प्रदर्शन चार्ट्स एवं डायनामिक Super Admin अनुमति कंसोल", "5 Eye-Friendly Themes, Vico Performance Charts & Super Admin Governance"),
                subtitle = pick(
                    lang,
                    "हर उपयोगकर्ता हेतु त्वरित थीम स्विचर, Vico ट्रेंड/ग्रेड ग्राफ़, रोल व व्यक्तिगत अनुमति मैट्रिक्स तथा एक्सक्लूसिव Super Admin PPTX स्टूडियो",
                    "Per-user instant theme switcher, Vico trend/grade graphs, dynamic role/user permissions & Super Admin-only PPTX"
                ),
                subModules = listOf(
                    pick(lang, "5 आई-फ्रेंडली थीम", "5 Eye-Comfort Themes"),
                    pick(lang, "स्कूल डिफ़ॉल्ट थीम", "School Default Theme"),
                    pick(lang, "Vico ट्रेंड व ग्रेड चार्ट", "Vico Analytics Charts"),
                    pick(lang, "रोल व यूज़र ओवरराइड", "Role & User Matrix"),
                    pick(lang, "Super Admin PPTX स्टूडियो", "Super Admin PPTX Only")
                ),
                bullets = listOf(
                    pick(
                        lang,
                        "5 आई-फ्रेंडली थीम (शून्य फ्लिकर + क्लाउड सिंक): Sandipani Classic Light, Eye-Comfort Warm (Sepia), Midnight Dark Mode, Emerald Academic Green और Oceanic Sky & Teal + प्रिंट PDF हमेशा स्वच्छ सफ़ेद।",
                        "5 Eye-Friendly Themes (Zero-Flicker + Cloud Sync): Classic Light, Eye-Comfort Warm (Sepia), Midnight Dark, Emerald Academic Green & Oceanic Sky-Teal; printable PDFs always crisp white."
                    ),
                    pick(
                        lang,
                        "Vico छात्र प्रदर्शन ट्रेंड व ग्रेड वितरण ग्राफ़: रिपोर्ट्स अनुभाग में टर्म-वार औसत प्रतिशत ट्रेंड लाइन तथा A+ से E ग्रेड वितरण बार चार्ट (कक्षा व विषय फ़िल्टर सहित)।",
                        "Vico Performance Trend & Grade Distribution Graphs: Term-wise average percentage trend charts and A+ to E grade distribution bars inside Reports with class/subject filters."
                    ),
                    pick(
                        lang,
                        "संपूर्ण Super Admin कंसोल (Deelip Jaiswal — Owner / Super Admin): 8 भूमिकाओं का लाइव अनुमति मैट्रिक्स, व्यक्तिगत यूज़र ओवरराइड, प्राचार्य/उप-प्राचार्य नियुक्ति, साइलेंट नोटिफिकेशन मोड व लाइव रोल प्रीव्यू।",
                        "Complete Super Admin Console (Deelip Jaiswal — Owner): Live 8-role permission matrix, per-user overrides, Principal & Vice Principal appointments, Silent Notification mode & Live Role Preview."
                    ),
                    pick(
                        lang,
                        "एक्सक्लूसिव Super Admin PPTX, डुअल-मोड डेटाबेस बैकअप व MySQL स्विच: आधिकारिक 33-स्लाइड प्रस्तुति, रीड-लिमिट सुरक्षित चंक JSON बैकअप (13 कलेक्शन) और /api/health जाँच + 1-क्लिक Firebase Rollback केवल Super Admin कंसोल में उपलब्ध।",
                        "Exclusive Super Admin PPTX, Dual-Mode Backup & Zero-Downtime Switch: 33-slide deck, read-limit-safe chunked JSON backup (13 collections), live /api/health parity gate & 1-click Firebase Rollback exclusively in Super Admin Console."
                    )
                ),
                moduleWorkflowSteps = listOf(
                    pick(lang, "1. थीम चुनें (5 विकल्प)", "1. Pick Eye Theme"),
                    pick(lang, "2. Vico ग्राफ़ विश्लेषण", "2. View Vico Graphs"),
                    pick(lang, "3. रोल/यूज़र अनुमति सेट", "3. Tune Role Matrix"),
                    pick(lang, "4. लाइव सिंक व ऑडिट", "4. Live Sync & Audit")
                ),
                accentHex = "BE123C",
                highlightStrip = pick(
                    lang,
                    "आँखों के लिए आरामदायक 5 थीम • Vico विज़ुअल एनालिटिक्स • Super Admin का पूर्ण नियंत्रण",
                    "Eye-Friendly 5-Theme System • Vico Visual Analytics • Complete Super Admin Governance"
                ),
                moduleDrawableRes = R.drawable.img_ppt_dashboard_attendance_1796386931667,
                screenshotTemplateKey = AppPresentationScreenshotRenderer.KEY_THEMES_VICO_SUPER_ADMIN,
                screenshotCaption = pick(lang, "मॉड्यूल 18 स्क्रीनशॉट: 5 थीम, Vico ग्राफ़ व Super Admin कंसोल", "Module 18 Screenshot: 5 Themes, Vico Charts & Super Admin Console")
            ),

            // Slide 22: Module 19 — Vice Principal Governance, Wing Scope, Notification Center & Automated Test-Lab Guard
            PresentationSlide(
                slideNumber = 22,
                badge = pick(lang, "मॉड्यूल 19 • उप-प्राचार्य विंग शासन, सूचना केंद्र व Test-Lab सुरक्षा", "MODULE 19 • VICE PRINCIPAL, NOTIFICATION CENTER & TEST-LAB GUARD"),
                title = pick(lang, "उप-प्राचार्य (Vice Principal) विंग नियंत्रण, सूचना केंद्र एवं ऑटो टेस्ट-लैब बॉट सुरक्षा", "Vice Principal Wing Governance, Clean Notification Hub & Test-Lab Guard"),
                subtitle = pick(
                    lang,
                    "प्राथमिक/माध्यमिक/उ.मा. विंग दायरा, पूर्ण-चौड़ाई सूचना कार्ड शीर्षक व @cloudtestlabaccounts बॉट फ़िल्टरिंग",
                    "Scoped Primary/Middle/Higher-Secondary governance, clean full-width notifications & Test-Lab crawler guard"
                ),
                subModules = listOf(
                    pick(lang, "उप-प्राचार्य (Vice Principal) टैब", "Vice Principal Mgmt"),
                    pick(lang, "विंग दायरा (Wing Scope)", "Primary / Mid / HS Scope"),
                    pick(lang, "कस्टम एक्सपायरी सूचना", "Expiry / Infinite Alerts"),
                    pick(lang, "पूर्ण-चौड़ाई कार्ड लेआउट", "Non-Breaking Titles"),
                    pick(lang, "Test-Lab बॉट सुरक्षा", "Test Lab Bot Filter")
                ),
                bullets = listOf(
                    pick(
                        lang,
                        "उप-प्राचार्य नियुक्ति एवं विंग नियंत्रण: Super Admin द्वारा कार्यकाल सहित Vice Principal की नियुक्ति व प्राथमिक (1–5), माध्यमिक (6–8) या उ.मा. (9–12) विंग अधिकार आवंटन।",
                        "Vice Principal Appointment & Wing Scoping: Super Admin appoints Vice Principals with explicit term dates and Primary/Middle/HS Wing access control."
                    ),
                    pick(
                        lang,
                        "सूचना केंद्र (Notifications Center) सुधार: स्टेटस बैज व डिलीट बटन शीर्ष पंक्ति में तथा शीर्षक को पूर्ण कार्ड चौड़ाई दी गई है ताकि शब्द कभी बीच से न टूटें।",
                        "Clean Notification Card Header: Metadata badge and delete icon sit on top row so card titles receive full width with zero awkward word-breaks."
                    ),
                    pick(
                        lang,
                        "कस्टम अवधि एवं अनंत सूचना प्रसारण: प्राचार्य/एडमिन शिक्षक, छात्र या संपूर्ण विद्यालय को कस्टम एक्सपायरी या स्थायी (Infinite) अलर्ट भेज सकते हैं।",
                        "Custom Expiry & Infinite Broadcasts: Send targeted or school-wide notices with configurable auto-expiry or permanent pinning."
                    ),
                    pick(
                        lang,
                        "ऑटो टेस्ट-लैब बॉट रोकथाम: @cloudtestlabaccounts.com व Nuage Laboratoire जैसे स्वचालित क्रॉलर साइन-अप को लाइव शिक्षक अनुमोदन कतार से स्वतः अलग/टैग करता है।",
                        "Automated Test-Lab Bot Guard: Automatically blocks or tags crawler registrations (@cloudtestlabaccounts.com / Nuage Laboratoire) so real teacher approvals stay clean."
                    )
                ),
                moduleWorkflowSteps = listOf(
                    pick(lang, "1. उप-प्राचार्य व विंग चुनें", "1. Set VP & Wing Scope"),
                    pick(lang, "2. कस्टम सूचना प्रसारित", "2. Send Timed Alerts"),
                    pick(lang, "3. पूर्ण-चौड़ाई सूचना पठन", "3. Read Clean Alerts"),
                    pick(lang, "4. बॉट मुक्त अनुमोदन", "4. Clean Staff Queue")
                ),
                accentHex = "7C3AED",
                highlightStrip = pick(
                    lang,
                    "स्वच्छ स्टाफ अनुमोदन कतार • विंग-स्तरीय उप-प्राचार्य नियंत्रण • पठनीय सूचना केंद्र",
                    "Clutter-Free Staff Approval Queue • Wing-Scoped Vice Principal • Readable Alert Cards"
                ),
                moduleDrawableRes = R.drawable.img_ppt_dashboard_attendance_1796386931667,
                screenshotTemplateKey = AppPresentationScreenshotRenderer.KEY_VICE_PRINCIPAL_NOTIFICATIONS_TESTLAB,
                screenshotCaption = pick(lang, "मॉड्यूल 19 स्क्रीनशॉट: उप-प्राचार्य विंग शासन, सूचना केंद्र व Test-Lab सुरक्षा", "Module 19 Screenshot: Vice Principal, Notifications & Test-Lab Guard")
            ),

            // Slide 23: Module 20 — Psychometric Assessment, Career Counseling & PTM Tracker Hub
            PresentationSlide(
                slideNumber = 23,
                badge = pick(lang, "मॉड्यूल 20 • मनोवैज्ञानिक परीक्षण, करियर काउंसलिंग व PTM हब", "MODULE 20 • PSYCHOMETRIC TESTING, COUNSELING & PTM HUB"),
                title = pick(lang, "मनोवैज्ञानिक अभिरुचि परीक्षण, करियर परामर्श केस नोट्स व PTM ट्रैकर", "Psychometric Assessments, Confidential Counseling Notes & PTM Tracker"),
                subtitle = pick(
                    lang,
                    "NEP 2020 के अनुरूप संकाय चयन मार्गदर्शन, गोपनीय काउंसलिंग लॉग, PTM रिकॉर्ड एवं ज़ूम-सक्षम A4 रिपोर्ट PDF",
                    "NEP 2020 stream guidance, role-protected counseling logs, parent-teacher meeting tracker & zoomable A4 PDFs"
                ),
                subModules = listOf(
                    pick(lang, "अभिरुचि व रुचि परीक्षण", "Psychometric Question Bank"),
                    pick(lang, "स्ट्रीम व करियर सुझाव", "Stream Recommendations"),
                    pick(lang, "गोपनीय केस नोट्स", "Counseling Case Notes"),
                    pick(lang, "PTM परामर्श रिकॉर्ड", "PTM Counseling Tracker"),
                    pick(lang, "ज़ूम-सक्षम A4 रिपोर्ट PDF", "Zoomable Report PDF")
                ),
                bullets = listOf(
                    pick(
                        lang,
                        "मानकीकृत मनोवैज्ञानिक परीक्षण (psychometric_tests): विज्ञान, वाणिज्य, कला व कौशल अभिरुचि आकलन हेतु द्विभाषी प्रश्न बैंक व बहु-आयामी स्कोरिंग।",
                        "Standardized Psychometric Assessments: Bilingual aptitude and career interest question banks with automated multi-dimensional scoring."
                    ),
                    pick(
                        lang,
                        "Super Admin / Owner एवं परामर्शदाता सिंक: केस-असंवेदनशील भूमिका सत्यापन (super_admin / owner / isOwner) व मानकीकृत संग्रह नामों से त्रुटि-रहित सेव।",
                        "Super Admin & Counselor Save Parity: Case-insensitive role authorization & standardized Firestore collections ensure zero permission save errors."
                    ),
                    pick(
                        lang,
                        "गोपनीय केस नोट्स एवं PTM ट्रैकर (counseling_case_notes & ptm_counseling_records): छात्र अनुवर्ती कार्रवाई व अभिभावक बैठक विवरण सुरक्षित।",
                        "Confidential Case Notes & PTM Records: Securely logs individual student sessions, parent consultation feedback & follow-up plans."
                    ),
                    pick(
                        lang,
                        "पिंच-टू-ज़ूम एवं A4 द्विभाषी रिपोर्ट कार्ड: अभिभावक-शिक्षक बैठक में साझा करने हेतु स्पष्ट संकाय अनुशंसा चार्ट व हस्ताक्षर युक्त PDF।",
                        "Pinch-Zoomable Reports & A4 PTM PDFs: Visual aptitude profile bars and clear stream guidance cards ready for PTM discussions."
                    )
                ),
                moduleWorkflowSteps = listOf(
                    pick(lang, "1. परीक्षण व छात्र चुनें", "1. Select Test & Student"),
                    pick(lang, "2. अभिरुचि उत्तर दर्ज", "2. Record Responses"),
                    pick(lang, "3. केस नोट्स व PTM लॉग", "3. Log Case & PTM Notes"),
                    pick(lang, "4. ज़ूम व A4 PDF साझा", "4. Zoom & Share PDF")
                ),
                accentHex = "0E7490",
                highlightStrip = pick(
                    lang,
                    "सही संकाय व करियर चुनाव • गोपनीय काउंसलिंग सुरक्षा • Zero Permission Error सेव",
                    "Data-Driven Stream Choice • Confidential Counseling Logs • Zero-Error Super Admin Save"
                ),
                moduleDrawableRes = R.drawable.img_ppt_dakshata_reports_1796386937471,
                screenshotTemplateKey = AppPresentationScreenshotRenderer.KEY_PSYCHOMETRIC_COUNSELING_PTM,
                screenshotCaption = pick(lang, "मॉड्यूल 20 स्क्रीनशॉट: मनोवैज्ञानिक परीक्षण, करियर काउंसलिंग व PTM हब", "Module 20 Screenshot: Psychometric Testing, Counseling & PTM Hub")
            ),

            // Slide 24: Module 21 — Full-App Display Zoom (85%–150%), Pinch-to-Zoom (1.0x–3.0x) & Zero-Hang Offline Sync
            PresentationSlide(
                slideNumber = 24,
                badge = pick(lang, "मॉड्यूल 21 • संपूर्ण ऐप ज़ूम (85–150%), पिंच ज़ूम व ज़िरो-हैंग ऑफ़लाइन", "MODULE 21 • FULL-APP ZOOM (85–150%), PINCH ZOOM & OFFLINE SYNC"),
                title = pick(lang, "संपूर्ण ऐप डिस्प्ले ज़ूम (85–150%), पिंच-टू-ज़ूम (1x–3x) व ज़िरो-हैंग ऑफ़लाइन आर्किटेक्चर", "Global App Zoom (85–150%), Pinch-to-Zoom (1x–3x) & Zero-Hang Offline Mode"),
                subtitle = pick(
                    lang,
                    "लॉगिन से डैशबोर्ड व रिपोर्ट्स तक हर स्क्रीन पर त्वरित ज़ूम नियंत्रण + इंटरनेट न होने पर भी तुरंत सेव व पठन",
                    "Instant zoom control from Auth & Gates to all Tabs & Sub-Screens + non-blocking offline writes & cached reads"
                ),
                subModules = listOf(
                    pick(lang, "वैश्विक ज़ूम 85%–150%", "Global App Zoom 85–150%"),
                    pick(lang, "पिंच व डबल-टैप (1x–3x)", "Pinch & Double-Tap 1–3x"),
                    pick(lang, "PDF/प्रिंट 100% लॉक", "100% A4 Print Integrity"),
                    pick(lang, "ज़िरो-हैंग ऑफ़लाइन सेव", "Instant Offline Writes"),
                    pick(lang, "सेफ़ कैश पठन फ़ॉलबैक", "Safe Cache Read Fallback")
                ),
                bullets = listOf(
                    pick(
                        lang,
                        "संपूर्ण ऐप ज़ूम स्तर (85%, 100%, 115%, 130%, 150%): लॉगिन, अनुमोदन गेट, मुख्य टैब, एडमिन व हर स्क्रीन से 1-टैप सुलभ; क्लाउड (preferredZoomScale) में स्वतः सिंक।",
                        "Global App Zoom (85% to 150%): Accessible on Auth, Gates, Top Bar & Display Settings with DataStore + Firestore sync; Navigation Bar stays unclipped."
                    ),
                    pick(
                        lang,
                        "पिंच-टू-ज़ूम (1.0x–3.0x) व डबल-टैप कंटेनर: समय-सारणी, प्रवेश पत्र, MPBSE/प्रतिभा पर्व अंकसूची, मनोवैज्ञानिक रिपोर्ट, उपस्थिति रजिस्टर व प्रोफ़ाइल फोटो पर सक्रिय; A4 PDF सदैव 100% मानक पर।",
                        "Pinch-to-Zoom & Double-Tap (1.0x–3.0x): Active on Timetables, Admit Cards, Marksheets, Psychometric & Class Teacher/Attendance Reports while keeping A4 PDFs at 100%."
                    ),
                    pick(
                        lang,
                        "ज़िरो-हैंग ऑफ़लाइन राइट्स (Firestore में सेव हो रहा है फिक्स): नेटवर्क न होने पर रिकॉर्ड तुरंत स्थानीय कैश व कतार में सहेजा जाता है — बटन कभी अटकता नहीं और इंटरनेट आते ही स्वतः सिंक।",
                        "Zero-Hang Offline Writes: Attendance, Student edits, Deletes & Marks immediately commit locally with confirmation toast when offline and auto-sync upon reconnection."
                    ),
                    pick(
                        lang,
                        "त्रुटि-रहित ऑफ़लाइन रीड्स: safeGetDocument() पहले कैश जाँचता है ताकि बिना नेटवर्क के भी कक्षा सूची, संपादन व रिपोर्ट खोलने पर 'client is offline' त्रुटि न आए।",
                        "Safe Offline Cache Reads: safeGetDocument() falls back seamlessly to Source.CACHE so opening class rosters offline works instantaneously without offline error toasts."
                    )
                ),
                moduleWorkflowSteps = listOf(
                    pick(lang, "1. शीर्ष बार से ज़ूम चुनें", "1. Tap Header Zoom Pill"),
                    pick(lang, "2. रिपोर्ट पर पिंच/डबल-टैप", "2. Pinch Dense Reports"),
                    pick(lang, "3. ऑफ़लाइन तुरंत कार्य", "3. Save Offline Instantly"),
                    pick(lang, "4. ऑटो क्लाउड सिंक व PDF", "4. Auto Sync & 100% PDF")
                ),
                accentHex = "D97706",
                highlightStrip = pick(
                    lang,
                    "हर स्क्रीन पर आरामदायक पठनीयता (85–150%) • ग्रामीण नेटवर्क पर भी 100% तेज़ और विश्वसनीय",
                    "Effortless Readability on Every Screen (85–150%) • 100% Reliable in Low/No Connectivity"
                ),
                moduleDrawableRes = R.drawable.img_ppt_dakshata_reports_1796386937471,
                screenshotTemplateKey = AppPresentationScreenshotRenderer.KEY_APP_ZOOM_OFFLINE_REPORTS,
                screenshotCaption = pick(lang, "मॉड्यूल 21 स्क्रीनशॉट: ऐप ज़ूम (85–150%), पिंच ज़ूम व ऑफ़लाइन सिंक", "Module 21 Screenshot: Full-App Zoom, Pinch Zoom & Offline Sync")
            ),

            // Slide 25: Module 22 — Zero-Trust RBAC, Super Admin & Offline-First Security
            PresentationSlide(
                slideNumber = 25,
                badge = pick(lang, "मॉड्यूल 22 • डायनामिक RBAC, ज़ीरो-ट्रस्ट नियम व सुरक्षा", "MODULE 22 • DYNAMIC RBAC, FIRESTORE RULES & ZERO-TRUST"),
                title = pick(lang, "सुपर एडमिन नियंत्रण, डायनामिक RBAC ज़ीरो-ट्रस्ट सुरक्षा एवं ऑफ़लाइन-फ़र्स्ट गति", "Super Admin Access, Dynamic RBAC Zero-Trust Security & Offline Speed"),
                subtitle = pick(
                    lang,
                    "Google Sign-In, Firebase App Check, सभी 33+ संग्रहों के लिए Firestore ज़ीरो-ट्रस्ट नियम व त्वरित कैश",
                    "Google Sign-In, Firebase App Check, Firestore rules covering 33+ collections & instant offline cache"
                ),
                subModules = listOf(
                    pick(lang, "सुपर एडमिन कंसोल", "Super Admin Console"),
                    pick(lang, "डायनामिक RBAC मैट्रिक्स", "Dynamic RBAC Rules"),
                    pick(lang, "Google Sign-In", "Credential Manager"),
                    pick(lang, "Firebase App Check", "App Check Shield"),
                    pick(lang, "33+ संग्रह Firestore नियम", "Production Rules")
                ),
                bullets = listOf(
                    pick(
                        lang,
                        "स्पष्ट भूमिकाएँ (RBAC): सुपर एडमिन (ओनर), प्राचार्य, उप-प्राचार्य, विंग प्रभारी, परामर्शदाता, कक्षा शिक्षक, विषय शिक्षक, बस स्टाफ तथा विद्यार्थी/अभिभावक।",
                        "Granular Roles (RBAC): Super Admin (Owner), Principal, Vice Principal, Wing In-Charge, Counselor, Class Teacher, Subject Teacher, Bus Crew & Student/Parent."
                    ),
                    pick(
                        lang,
                        "सुपर एडमिन विशेषाधिकार: डायनामिक रोल/यूज़र अनुमति मैट्रिक्स, प्राचार्य/उप-प्राचार्य नियुक्ति, स्कूल डिफ़ॉल्ट थीम, साइलेंट नोटिफिकेशन व एक्सक्लूसिव 33-स्लाइड PPTX स्टूडियो।",
                        "Super Admin Privileges: Dynamic role/user permission matrix, Principal/VP appointments, school default theme, silent mode & exclusive 33-slide PPTX Studio."
                    ),
                    pick(
                        lang,
                        "ऑफ़लाइन-फ़र्स्ट तेज़ लोडिंग: स्थानीय कैश व नॉन-ब्लॉकिंग राइट कतार से ऐप मिलीसेकंड में खुलता है; इंटरनेट आते ही Firestore क्लाउड से स्वतः सिंक होता है।",
                        "Offline-First Instant Load: Local cache and non-blocking write queue keep dashboards fast offline and auto-sync when connected."
                    ),
                    pick(
                        lang,
                        "ज़ीरो-ट्रस्ट क्लाउड सुरक्षा: Google Sign-In + Firebase App Check + सत्यापित Firestore नियम सुनिश्चित करते हैं कि डेटा केवल अधिकृत उपयोगकर्ता देखें।",
                        "Zero-Trust Cloud Security: Google Sign-In + Firebase App Check + production Firestore rules safeguard every record."
                    )
                ),
                moduleWorkflowSteps = listOf(
                    pick(lang, "1. Google Sign-In लॉगिन", "1. Google Sign-In"),
                    pick(lang, "2. App Check व रोल जाँच", "2. Verify Role Scope"),
                    pick(lang, "3. ऑफ़लाइन/ऑनलाइन कार्य", "3. Work Offline/Online"),
                    pick(lang, "4. ऑडिट लॉग क्लाउड सिंक", "4. Audited Cloud Sync")
                ),
                accentHex = "334155",
                highlightStrip = pick(
                    lang,
                    "शहरी व ग्रामीण दोनों क्षेत्रों हेतु तेज़, विश्वसनीय और बैंक-स्तरीय सुरक्षित विद्यालय डेटा",
                    "Fast, Reliable & Enterprise-Secure Across Urban and Rural Connectivity"
                ),
                moduleDrawableRes = R.drawable.img_ppt_dashboard_attendance_1796386931667,
                screenshotTemplateKey = AppPresentationScreenshotRenderer.KEY_RBAC_SECURITY,
                screenshotCaption = pick(lang, "मॉड्यूल 22 स्क्रीनशॉट: डायनामिक RBAC व ज़ीरो-ट्रस्ट सुरक्षा", "Module 22 Screenshot: Dynamic RBAC & Zero-Trust Security")
            ),

            // Slide 26: Anti-Fraud & Zero Unauthorized Data Sharing
            PresentationSlide(
                slideNumber = 26,
                badge = pick(lang, "सुरक्षा 1 • एंटी-फ्रॉड एवं डेटा संरक्षण", "SECURITY 1 • ANTI-FRAUD & DATA PROTECTION"),
                title = pick(lang, "एंटी-फ्रॉड सुरक्षा, SHA-256 वॉटरमार्क एवं अपरिवर्तनीय ऑडिट लॉग", "Anti-Fraud Controls, SHA-256 Watermarks & Immutable Audit Logs"),
                subtitle = pick(
                    lang,
                    "अनाधिकृत डेटा साझाकरण, अंकों से छेड़छाड़ व असुरक्षित बाहरी लिंक के विरुद्ध बहु-स्तरीय रक्षा",
                    "Layered safeguards against unauthorized sharing, marks tampering & unsafe external endpoints"
                ),
                subModules = listOf(
                    pick(lang, "SHA-256 सत्यापन कोड", "SHA-256 Doc Ref ID"),
                    pick(lang, "अंक सीमा व अनलॉक कारण", "Marks Bounds & Unlock"),
                    pick(lang, "HTTPS-Only लिंक गार्ड", "HTTPS-Only URL Guard"),
                    pick(lang, "अपरिवर्तनीय ऑडिट लॉग", "Immutable Audit Trail")
                ),
                bullets = listOf(
                    pick(
                        lang,
                        "PDF, HTML एवं Excel वॉटरमार्क: प्रपत्र-1/2/3, प्रवेश पत्र, DPI प्रीबोर्ड, MPBSE अंकसूची व उपस्थिति रिपोर्ट पर डाउनलोडकर्ता, समय व SHA-256 Ref ID अंकित।",
                        "Watermarked Exports: Every PDF, HTML & XLSX report stamps downloader identity, timestamp & deterministic SHA-256 verification Ref ID."
                    ),
                    pick(
                        lang,
                        "अंक छेड़छाड़ रोकथाम: प्रतिभा पर्व अंक 0..प्रश्न-अधिकतम सीमा में सत्यापित होते हैं; स्वीकृत/प्रकाशित शीट को अनलॉक करने हेतु स्पष्ट लिखित कारण अनिवार्य।",
                        "Marks Integrity Guards: Pratibha Parv scores are bounded to 0..questionMax; unlocking APPROVED/PUBLISHED sheets requires a written justification."
                    ),
                    pick(
                        lang,
                        "असुरक्षित लिंक व HTTP अवरोध: केवल HTTPS वेबहुक, Google Maps व आधिकारिक WhatsApp ग्रुप लिंक अनुमत; प्राइवेट IP व localhost ब्लॉक।",
                        "Strict HTTPS-Only Links: External URL guard enforces HTTPS across GPS webhooks, maps & WhatsApp links while rejecting cleartext HTTP and private IPs."
                    ),
                    pick(
                        lang,
                        "अपरिवर्तनीय सुरक्षा व परीक्षा आर्काइव ऑडिट (audit_logs / security_audit_logs): परीक्षा सॉफ्ट-आर्काइव (EXAM_ARCHIVED), रिस्टोर (EXAM_RESTORED), सुपर एडमिन स्थायी डिलीट (EXAM_PERMANENTLY_DELETED), बल्क एक्सपोर्ट व अनलॉक स्थायी रूप से दर्ज (Update/Delete पूर्णतः बंद)।",
                        "Append-Only Security & Exam Archive Logs: EXAM_ARCHIVED, EXAM_RESTORED, EXAM_PERMANENTLY_DELETED (Super-Admin-only), bulk exports & unlocks are immutably logged with zero update/delete."
                    )
                ),
                moduleWorkflowSteps = listOf(
                    pick(lang, "1. इनपुट व HTTPS जाँच", "1. Validate Bounds & HTTPS"),
                    pick(lang, "2. SHA-256 Ref ID निर्माण", "2. Stamp SHA-256 Ref"),
                    pick(lang, "3. सुरक्षा ऑडिट लॉग", "3. Log Immutable Event"),
                    pick(lang, "4. एडमिन अलर्ट निगरानी", "4. Admin Alert Review")
                ),
                accentHex = "0F172A",
                highlightStrip = pick(
                    lang,
                    "हर डाउनलोड और संवेदनशील बदलाव पर पूर्ण जवाबदेही • अनधिकृत साझाकरण पर रोक",
                    "Accountable Exports & Tamper-Evident Controls Across School Operations"
                ),
                screenshotTemplateKey = AppPresentationScreenshotRenderer.KEY_ANTI_FRAUD_GOVERNANCE,
                screenshotCaption = pick(lang, "एंटी-फ्रॉड व सुरक्षा नियंत्रण डैशबोर्ड", "Anti-Fraud & Export Verification Dashboard")
            ),

            // Slide 27: Privacy Shield & DPDP Act 2023 Charter
            PresentationSlide(
                slideNumber = 27,
                badge = pick(lang, "सुरक्षा 2 • गोपनीयता व DPDP 2023", "SECURITY 2 • PRIVACY & DPDP ACT 2023"),
                title = pick(lang, "AI प्राइवेसी शील्ड, डिवाइस सुरक्षा एवं DPDP Act 2023 चार्टर", "Client-Side AI Privacy Shield, Device Hygiene & DPDP Act 2023"),
                subtitle = pick(
                    lang,
                    "विद्यार्थी पहचान डेटा भेजने से पहले डिवाइस पर ही मास्क • साझा डिवाइस पर 1-टैप कैश सफाई व निष्क्रिय सत्र लॉक",
                    "PII redacted on-device before AI prompts • shared-device sign-out cache clear & idle auto-lock"
                ),
                subModules = listOf(
                    pick(lang, "AI प्राइवेसी शील्ड", "On-Device AI Redaction"),
                    pick(lang, "बैकअप सुरक्षा नियम", "Excluded Cloud Backups"),
                    pick(lang, "साझा डिवाइस कैश सफाई", "Clear Cache Sign-Out"),
                    pick(lang, "निष्क्रिय सत्र लॉक", "Idle Session Auto-Lock")
                ),
                bullets = listOf(
                    pick(
                        lang,
                        "क्लाइंट-साइड AI प्राइवेसी शील्ड: आधार, समग्र ID, फ़ोन, ईमेल, GPS व छात्र नाम सभी 4 Gemini AI मॉड्यूल (स्कैनर, FLN, पाठ योजना, चैट) से पहले स्वतः मास्क।",
                        "On-Device AI Redaction: Aadhaar, Samagra ID, phone numbers, emails, GPS coords & student names are redacted before prompts leave the device."
                    ),
                    pick(
                        lang,
                        "डिवाइस व बैकअप हार्डनिंग: network_security_config से cleartext HTTP बंद तथा Room डेटाबेस, SharedPreferences, exports व camera_scans क्लाउड बैकअप से बाहर।",
                        "Device & Backup Hygiene: Cleartext HTTP disabled app-wide; Room database, preferences, exports & camera scans excluded from unencrypted cloud backups."
                    ),
                    pick(
                        lang,
                        "साझा डिवाइस सुरक्षा: साइन-आउट संवाद में 'ऑफ़लाइन डेटा साफ करें' विकल्प तथा 45 मिनट निष्क्रियता पर गैर-विनाशकारी सत्र लॉक (30/45/60 मिनट विकल्प)।",
                        "Shared Device Controls: Optional local cache/export wipe on sign-out plus configurable 30/45/60-min idle session lock warning."
                    ),
                    pick(
                        lang,
                        "द्विभाषी DPDP Act 2023 चार्टर: लॉगिन स्क्रीन व सुपर एडमिन कंसोल पर उपलब्ध; शिकायत निवारण हेतु प्राचार्य संपर्क व cybercrime.gov.in / 1930 संदर्भ।",
                        "Bilingual DPDP Act 2023 Charter: Accessible on Auth Screen & Super Admin Console with school grievance contact and cybercrime.gov.in / 1930 notice."
                    )
                ),
                moduleWorkflowSteps = listOf(
                    pick(lang, "1. PII स्वतः मास्किंग", "1. Mask PII Locally"),
                    pick(lang, "2. एन्क्रिप्टेड HTTPS ट्रांसफर", "2. Encrypted HTTPS Send"),
                    pick(lang, "3. निष्क्रियता ऑटो-लॉक", "3. Idle Auto-Lock"),
                    pick(lang, "4. साइन-आउट कैश सफाई", "4. Wipe Local Cache")
                ),
                accentHex = "0F766E",
                highlightStrip = pick(
                    lang,
                    "विद्यार्थी व अभिभावक गोपनीयता सर्वप्रथम • DPDP Act 2023 सिद्धांतों के अनुरूप",
                    "Student & Family Privacy First • Aligned with India DPDP Act, 2023"
                ),
                screenshotTemplateKey = AppPresentationScreenshotRenderer.KEY_PRIVACY_DPDP_CHARTER,
                screenshotCaption = pick(lang, "DPDP 2023 गोपनीयता चार्टर एवं AI प्राइवेसी शील्ड", "DPDP 2023 Privacy Charter & AI Shield")
            ),

            // Slide 28: Security & App Check Verification Matrix
            PresentationSlide(
                slideNumber = 28,
                badge = pick(lang, "सुरक्षा 3 • App Check व सत्यापन", "SECURITY 3 • APP CHECK & VERIFICATION"),
                title = pick(lang, "Firebase App Check पेपर स्कैनर सुधार एवं सुरक्षा सत्यापन मैट्रिक्स", "Firebase App Check Paper-Scanner Fix & Verification Matrix"),
                subtitle = pick(
                    lang,
                    "टोकन प्री-फ़ेच, 1-बार फ़ोर्स रिफ़्रेश रिट्राई, JPEG पेलोड बजट और Firestore एम्यूलेटर सत्यापित नियम",
                    "Token pre-fetch, single forced-refresh retry, JPEG budget & emulator-verified rules"
                ),
                subModules = listOf(
                    pick(lang, "App Check प्री-फ़ेच", "Token Pre-Fetch & Retry"),
                    pick(lang, "डायग्नोस्टिक कोड", "Diagnostic Error Codes"),
                    pick(lang, "सुरक्षित पेलोड बजट", "JPEG Payload Budget"),
                    pick(lang, "एम्यूलेटर सत्यापित नियम", "Emulator-Tested Rules")
                ),
                bullets = listOf(
                    pick(
                        lang,
                        "AI प्रश्नपत्र स्कैनर फिक्स: चारों Gemini कॉलर में AppCheckTokenHelper द्वारा प्री-फ़ेच + 1-बार फ़ोर्स टोकन रिफ़्रेश रिट्राई एवं समय-सिंक (autoTimeEnabled) जाँच।",
                        "App Check Hardening: All 4 Gemini callers use AppCheckTokenHelper for pre-fetch, 1-time forced token refresh retry & device clock-skew check."
                    ),
                    pick(
                        lang,
                        "संरचित त्रुटि संवाद व गैर-AI विकल्प: ERR_AI_CREDITS_DEPLETED / ERR_AI_RATE_LIMIT हेतु भूमिका-अनुसार संदेश (शिक्षक को बिलिंग URL नहीं); अन्य सेक्शन से LO कॉपी, मैन्युअल प्रविष्टि, CSV/JSON इम्पोर्ट व सुरक्षित Retry।",
                        "Resilient Credit/Quota UX & Non-AI Fallbacks: Role-aware ERR_AI_CREDITS_DEPLETED & ERR_AI_RATE_LIMIT handling (no billing URLs for teachers), Copy from Section, Manual Edit, CSV/JSON Blueprint Import & preserved-page Retry."
                    ),
                    pick(
                        lang,
                        "JPEG कम्प्रेशन बजट: अपलोड से पहले इमेज को स्वचालित रूप से संपीड़ित किया जाता है ताकि नेटवर्क टाइमआउट व टोकन लागत कम रहे।",
                        "Payload Optimization: Bitmaps are compressed within a tighter JPEG budget prior to upload to avoid timeouts and excess token usage."
                    ),
                    pick(
                        lang,
                        "PERMISSION_DENIED व Dual-Mode सुरक्षा (Changelog): pratibha_parv_snapshots व dakshata_competencies नियम, रोल-केसिंग नॉर्मलाइजेशन, HTTPS-ओनली Hostinger MySQL /api/health पैरिटी गेट, इन-मेमोरी Bearer टोकन (Logout पर साफ़) व 1-क्लिक Firebase Rollback।",
                        "Rule Alignment & Dual-Mode Switch Safeguards (Changelog): Restored pratibha_parv_snapshots & dakshata_competencies rules, HTTPS-only Hostinger MySQL /api/health parity gate, volatile in-memory Bearer token cleared on logout & 1-click Firebase Rollback."
                    )
                ),
                moduleWorkflowSteps = listOf(
                    pick(lang, "1. टोकन प्री-फ़ेच", "1. Pre-Fetch Token"),
                    pick(lang, "2. प्राइवेसी शील्ड + JPEG", "2. Redact & Compress"),
                    pick(lang, "3. 1-बार रिफ़्रेश रिट्राई", "3. Force-Refresh Retry"),
                    pick(lang, "4. सुरक्षित परिणाम / Retry", "4. Safe UI & Diagnostics")
                ),
                accentHex = "1D4ED8",
                highlightStrip = pick(
                    lang,
                    "बिना App Check सुरक्षा कमजोर किए विश्वसनीय AI पेपर स्कैनिंग व सुरक्षित क्लाउड पहुँच",
                    "Reliable AI Paper Scanning with Strict App Check Enforcement Intact"
                ),
                screenshotTemplateKey = AppPresentationScreenshotRenderer.KEY_SECURITY_VERIFICATION_MATRIX,
                screenshotCaption = pick(lang, "App Check व सुरक्षा सत्यापन मैट्रिक्स", "App Check & Verification Matrix")
            ),

            // Slide 26: Benefits for School & Administration
            PresentationSlide(
                slideNumber = 26,
                badge = pick(lang, "लाभ 1 • विद्यालय एवं प्रशासन", "BENEFITS 1 • SCHOOL & ADMINISTRATION"),
                title = pick(lang, "विद्यालय, प्राचार्य एवं सुपर एडमिन के प्रमुख लाभ", "Key Benefits for School, Principal & Super Admin"),
                subtitle = pick(
                    lang,
                    "पूर्ण पारदर्शिता, कागज़-रहित शासन और एक स्क्रीन पर पूरे विद्यालय का लाइव नियंत्रण",
                    "Paperless governance, real-time visibility & effortless compliance for School Leadership"
                ),
                bullets = listOf(
                    pick(
                        lang,
                        "100% लाइव निगरानी: उपस्थिति, <70% छात्र, बस आगमन/प्रस्थान, प्रतिभा पर्व, दक्षता HPC, मनोवैज्ञानिक/PTM व शिक्षक व्यवस्था एक डैशबोर्ड पर।",
                        "Real-Time Oversight: Monitor attendance, <70% alerts, bus trips, Pratibha Parv, Competency HPC, Psychometric/PTM & substitutions on one console."
                    ),
                    pick(
                        lang,
                        "केंद्रीकृत नियंत्रण: एक ही मॉड्यूल से स्टाफ स्वीकृति (Test-Lab बॉट मुक्त), उप-प्राचार्य विंग दायरा, कक्षा-विषय आवंटन व समय-सारणी नियंत्रित।",
                        "Centralized Control: Bot-free staff approvals, Vice Principal wing governance, teacher mapping & auto-timetables from one place."
                    ),
                    pick(
                        lang,
                        "AI से समय की भारी बचत: प्रतिभा पर्व पेपर स्कैन से 26 प्रश्न व NCERT LO सेकंडों में तैयार + Gemini AI से तुरंत नोटिस लेखन।",
                        "Massive AI Time Savings: Scan exam papers to populate 26 questions & NCERT LOs in seconds + draft parent notices with Gemini."
                    ),
                    pick(
                        lang,
                        "निरीक्षण-रेडी आधिकारिक दस्तावेज़: मासिक 1–31 रजिस्टर, क्लास टीचर/अल्पसंख्यक रिपोर्ट, 3-पेज प्रतिभा पर्व, HPC व 33-स्लाइड PPTX 1 क्लिक में।",
                        "Inspection-Ready Exports: Monthly 1–31 PDFs, Class Teacher/Minority reports, Pratibha Parv PDFs, HPC cards & 33-slide PPTX in 1 click."
                    ),
                    pick(
                        lang,
                        "छेड़छाड़-रहित ऑडिट ट्रेल: हर लॉक्ड उपस्थिति बदलाव, पत्रक अनुमोदन व नोटिस प्रेषण का स्थायी रिकॉर्ड।",
                        "Tamper-Proof Audit Trail: Permanent logs of locked edits, Principal sheet approvals & parent notice escalations."
                    )
                ),
                accentHex = "1E3A8A",
                highlightStrip = pick(
                    lang,
                    "आधुनिक, AI-सक्षम एवं अनुशासित सांदीपनि विद्यालय प्रशासन",
                    "Modern, AI-Enabled & Accountable Sandipani Vidyalaya Governance"
                )
            ),

            // Slide 17: Benefits for Teachers
            PresentationSlide(
                slideNumber = 17,
                badge = pick(lang, "लाभ 2 • शिक्षक वर्ग", "BENEFITS 2 • TEACHERS"),
                title = pick(lang, "कक्षा शिक्षकों एवं विषय शिक्षकों के लिए प्रमुख लाभ", "Key Benefits for Class Teachers & Subject Teachers"),
                subtitle = pick(
                    lang,
                    "दैनिक रजिस्टर व परीक्षा विश्लेषण कार्य का 85% समय बचता है — शिक्षण गुणवत्ता पर पूरा फोकस",
                    "Saves up to 85% of clerical register & exam analysis workload so teachers focus on teaching"
                ),
                bullets = listOf(
                    pick(
                        lang,
                        "30 सेकंड में उपस्थिति + बस सिंक: QR या 1-टैप उपस्थिति दर्ज; बस से आए छात्र स्वतः नाम व समय सहित 'उपस्थित' दिखते हैं।",
                        "30-Second Attendance + Bus Sync: Mark via QR or 1-tap; bus-picked students auto-appear with attribution badge."
                    ),
                    pick(
                        lang,
                        "AI पेपर स्कैनर (प्रतिभा पर्व): प्रश्नपत्र की फोटो खींचें — सभी प्रश्न, अंक और NCERT LO विवरण स्वतः भर जाते हैं, मैनुअल टाइपिंग समाप्त।",
                        "AI Paper Scanner (Pratibha Parv): Click paper photo to auto-fill all questions, marks & NCERT LOs — zero manual typing."
                    ),
                    pick(
                        lang,
                        "स्वचालित गणना व शीट 2: प्रतिभा पर्व में ग्रेड, प्रश्नवार प्रतिशत व शीर्ष 10 कठिन प्रश्न स्वतः निकलते हैं; Excel पेस्ट समर्थित।",
                        "Zero Manual Counting: Auto-computes grades, question % & Top 10 weakest questions in Pratibha Parv + Excel bulk paste."
                    ),
                    pick(
                        lang,
                        "सरल दक्षता मूल्यांकन व समय-सारणी: मौखिक/लिखित/पठन दक्षता 1-टैप में दर्ज करें और अपनी समय-सारणी व व्यवस्था अलर्ट देखें।",
                        "Effortless Competency & Timetable: Log 6-mode competencies easily and track personal periods & substitution alerts."
                    ),
                    pick(
                        lang,
                        "कम उपस्थिति नोटिस व जन्मदिन बधाई: <70% छात्रों को तुरंत नोटिस व विद्यार्थियों को 1-क्लिक जन्मदिन पोस्टर भेजें।",
                        "1-Click Parent Outreach: Send <70% attendance warnings & branded Hindi/English birthday posters effortlessly."
                    )
                ),
                accentHex = "15803D",
                highlightStrip = pick(
                    lang,
                    "कम कागज़ी कार्य • AI सहायक मूल्यांकन • विद्यार्थियों हेतु अधिक शिक्षण समय",
                    "Minimal Clerical Work • AI-Assisted Analysis • More Quality Teaching Time"
                )
            ),

            // Slide 18: Benefits for Students
            PresentationSlide(
                slideNumber = 18,
                badge = pick(lang, "लाभ 3 • विद्यार्थी", "BENEFITS 3 • STUDENTS"),
                title = pick(lang, "विद्यार्थियों के लिए प्रमुख लाभ", "Key Benefits for Students"),
                subtitle = pick(
                    lang,
                    "सुरक्षित बस यात्रा, दक्षता-आधारित व्यक्तिगत सहयोग, नियमित कक्षाएँ और डिजिटल पहचान",
                    "Safer daily commute, personalized competency support, zero empty periods & smart digital identity"
                ),
                bullets = listOf(
                    pick(
                        lang,
                        "व्यक्तिगत उपचारात्मक सहयोग: प्रतिभा पर्व व दक्षता मूल्यांकन से कठिन विषयों की समय पर पहचान और लक्षित अभ्यास।",
                        "Personalized Remedial Support: Pratibha Parv & Competency tracking identify exact learning gaps early for targeted help."
                    ),
                    pick(
                        lang,
                        "सुरक्षित दोहरी बस ट्रैकिंग: प्रातः पिकअप से दोपहर सुरक्षित ड्रॉप तक प्रत्येक विद्यार्थी का प्रमाणित समय-लॉग।",
                        "Safe Dual Bus Commute: Verified Morning Pickup & Afternoon Drop check-ins safeguard every student daily."
                    ),
                    pick(
                        lang,
                        "कोई पीरियड खाली नहीं: शिक्षक अनुपस्थित होने पर तुरंत फ्री-टीचर व्यवस्था से पढ़ाई निरंतर चलती है।",
                        "Uninterrupted Learning: Instant free-teacher arrangements ensure classes never go unstaffed."
                    ),
                    pick(
                        lang,
                        "स्मार्ट QR डिजिटल ID कार्ड व जन्मदिन सम्मान: आधिकारिक लोगो युक्त ID कार्ड और जन्मदिन पर विशेष बधाई पोस्टर।",
                        "Branded QR ID Card & Celebrations: Official school-logo QR ID card plus joyful branded birthday posters."
                    )
                ),
                accentHex = "7C3AED",
                highlightStrip = pick(
                    lang,
                    "सुरक्षित परिसर • दक्षता आधारित प्रगति • डिजिटल छात्र सशक्तिकरण",
                    "Safer Campus • Competency-Driven Growth • Empowered Digital Students"
                )
            ),

            // Slide 19: Benefits for Parents & Guardians
            PresentationSlide(
                slideNumber = 19,
                badge = pick(lang, "लाभ 4 • अभिभावक", "BENEFITS 4 • PARENTS & GUARDIANS"),
                title = pick(lang, "अभिभावकों के लिए प्रमुख लाभ", "Key Benefits for Parents & Guardians"),
                subtitle = pick(
                    lang,
                    "बच्चे की सुरक्षा, नियमित उपस्थिति और समग्र शैक्षणिक प्रगति की पूर्ण पारदर्शिता",
                    "Complete peace of mind on child safety, regular attendance & holistic academic progress"
                ),
                bullets = listOf(
                    pick(
                        lang,
                        "बच्चे की सुरक्षा की निश्चिंतता: बस आगमन, विद्यालय उपस्थिति व दोपहर प्रस्थान का सटीक दिनांक-समय रिकॉर्ड।",
                        "Total Safety Assurance: Verified date-and-time logs of morning bus boarding, school attendance & afternoon drop."
                    ),
                    pick(
                        lang,
                        "अनुपस्थिति व <70% पर समय पर सूचना: अनुपस्थिति या कम उपस्थिति होने पर तुरंत WhatsApp संदेश व आधिकारिक नोटिस PDF।",
                        "Timely Absence & <70% Alerts: Prompt WhatsApp alerts and official warning notices help parents keep attendance high."
                    ),
                    pick(
                        lang,
                        "समग्र प्रगति कार्ड (HPC) व प्रतिभा पर्व रिपोर्ट: केवल अंक नहीं बल्कि पठन, मौखिक, लिखित व व्यावहारिक दक्षता की स्पष्ट रिपोर्ट।",
                        "Holistic Progress Card (HPC) & Pratibha Reports: Clear view of oral, written, reading & practical growth during PTMs."
                    ),
                    pick(
                        lang,
                        "गृहकार्य, समय-सारणी व आधिकारिक सूचनाएँ: विद्यालय के सभी परिपत्र, अवकाश व कक्षा गृहकार्य समय पर मोबाइल पर उपलब्ध।",
                        "Verified Homework & Circulars: Receive official notices, holiday updates, timetable & daily homework reliably."
                    )
                ),
                accentHex = "D97706",
                highlightStrip = pick(
                    lang,
                    "विद्यालय व अभिभावक के बीच मज़बूत विश्वास और पारदर्शी संवाद",
                    "Stronger Trust & Transparent Partnership Between School and Parents"
                )
            ),

            // Slide 20: Daily Role-Wise Operation Guide & Creator Credits
            PresentationSlide(
                slideNumber = 20,
                badge = pick(lang, "दैनिक उपयोग व निर्माता परिचय", "DAILY GUIDE & CREATOR CREDITS"),
                title = pick(lang, "डिजिटल सांदीपनि विद्यालय शाजापुर — निर्माता परिचय एवं धन्यवाद", "Digital Sandipani Vidyalaya Shajapur — Application Credits"),
                subtitle = pick(
                    lang,
                    "प्राचार्य • कक्षा/विषय शिक्षक • बस स्टाफ • अभिभावक हेतु समर्पित स्मार्ट विद्यालय पहल",
                    "Dedicated digital initiative empowering Principals, Teachers, Bus Crew, Students & Parents"
                ),
                bullets = listOf(
                    pick(
                        lang,
                        "ऐप निर्माता (Made By): दिलीप जायसवाल (Deelip Jaiswal) — माध्यमिक शिक्षक, अंग्रेज़ी (Madhyamik Shikshak, English)",
                        "Application Made By: Deelip Jaiswal — Madhyamik Shikshak (English)"
                    ),
                    pick(
                        lang,
                        "संस्था (Institution): सरदार वल्लभभाई पटेल सांदीपनि विद्यालय, शाजापुर (म.प्र.) • संपर्क मोबाइल: 9993697276",
                        "Institution: Sardar Vallabhbhai Patel Sandipani Vidyalaya, Shajapur (M.P.) • Mobile: 9993697276"
                    ),
                    pick(
                        lang,
                        "दैनिक भूमिका सार: सुपर एडमिन (डायनामिक RBAC/थीम/PPTX) • प्राचार्य/उप-प्राचार्य (अनुमोदन/विंग/DPI प्रीबोर्ड) • शिक्षक (उपस्थिति/क्लास रिपोर्ट्स/QR स्कैनर/AI) • अभिभावक (प्रवेश पत्र/प्रगति/नोटिस) व सभी स्क्रीन पर 85%–150% ज़ूम।",
                        "Daily Roles: Super Admin (RBAC/Themes/PPTX) • Principal/VP (Approvals/Wings/DPI Pre-Board) • Teachers (Attendance/Class Reports/QR Gate/AI) • Parents (Admit Card/Progress) with 85%–150% Full-App Zoom."
                    ),
                    pick(
                        lang,
                        "धन्यवाद! यह संपूर्ण 33-स्लाइड ग्राफ़िकल प्रस्तुति (सभी 22 मॉड्यूल व एंटी-फ्रॉड/DPDP सुरक्षा सहित) हिंदी, English एवं द्विभाषी रूपों (PowerPoint .pptx + Print PDF) में केवल Super Admin कंसोल में उपलब्ध है।",
                        "Thank You! This complete 33-slide graphical deck (all 22 modules + Anti-Fraud & DPDP Privacy controls) is available in Hindi, English & Bilingual formats (PowerPoint .pptx + Print PDF) exclusively on the Super Admin screen."
                    )
                ),
                accentHex = "1E3A8A",
                highlightStrip = pick(lang, CREATOR_CREDIT_HI, CREATOR_CREDIT_EN),
                isCreditsSlide = true
            )
        ).mapIndexed { index, slide ->
            slide.copy(slideNumber = index + 1)
        }
    }
}
