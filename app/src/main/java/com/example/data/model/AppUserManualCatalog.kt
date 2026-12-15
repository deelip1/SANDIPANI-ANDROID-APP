package com.example.data.model

enum class ManualRoleFilter(
    val hindiLabel: String,
    val englishLabel: String
) {
    ALL("सभी मॉड्यूल", "All Modules"),
    TEACHER("शिक्षक", "Teacher"),
    PRINCIPAL("प्राचार्य / एडमिन", "Principal / Admin"),
    TRANSPORT("बस / परिवहन", "Transport Crew"),
    STUDENT_PARENT("छात्र / अभिभावक", "Student / Parent");

    companion object {
        fun defaultForRole(role: StaffRole): ManualRoleFilter = when {
            role.isAdminOrPrincipal -> ALL
            role == StaffRole.TEACHER || role == StaffRole.CLASS_TEACHER -> TEACHER
            role.isTransportCrew -> TRANSPORT
            role.isStudentOrParent -> STUDENT_PARENT
            else -> ALL
        }
    }
}

enum class ManualModuleAction {
    OPEN_DASHBOARD,
    OPEN_STUDENTS,
    OPEN_ATTENDANCE,
    OPEN_TIMETABLE,
    OPEN_DAKSHATA,
    OPEN_STAFF_DIRECTORY,
    OPEN_TRANSPORT,
    OPEN_REPORTS,
    OPEN_ANNOUNCEMENTS,
    OPEN_ADMIN
}

data class UserManualStep(
    val hindiText: String,
    val englishText: String
)

data class UserManualModule(
    val id: String,
    val order: Int,
    val titleHi: String,
    val titleEn: String,
    val summaryHi: String,
    val summaryEn: String,
    val roles: Set<ManualRoleFilter>,
    val steps: List<UserManualStep>,
    val tipHi: String,
    val tipEn: String,
    val quickAction: ManualModuleAction? = null,
    val quickActionLabelHi: String = "",
    val quickActionLabelEn: String = ""
)

/**
 * Complete bilingual (Hindi + English) interactive user guide covering every module in
 * Sandipani Vidyalaya Shajapur app. Designed for newly imported teachers, Principals,
 * transport crew, and parents/students.
 */
object AppUserManualCatalog {

    val modules: List<UserManualModule> = listOf(
        UserManualModule(
            id = "login_password_setup",
            order = 1,
            titleHi = "लॉगिन, पासवर्ड और पहली बार प्रवेश",
            titleEn = "Login, Password & First-Time Access",
            summaryHi = "शिक्षक अपनी Employee Code / User ID या पंजीकृत ईमेल व पासवर्ड से तुरंत लॉगिन करें।",
            summaryEn = "Imported teachers sign in quickly using their Employee Code / User ID or email and password.",
            roles = setOf(ManualRoleFilter.ALL, ManualRoleFilter.TEACHER, ManualRoleFilter.PRINCIPAL, ManualRoleFilter.TRANSPORT, ManualRoleFilter.STUDENT_PARENT),
            steps = listOf(
                UserManualStep(
                    hindiText = "लॉगिन स्क्रीन पर अपनी भूमिका चुनें (शिक्षक, प्राचार्य, बस स्टाफ या छात्र/अभिभावक)।",
                    englishText = "Choose your role portal on the Login screen (Teacher, Principal, Transport, or Student/Parent)."
                ),
                UserManualStep(
                    hindiText = "अपना Google खाता सत्यापित करें या प्राचार्य द्वारा ईमेल पर भेजे गए User ID व पासवर्ड से लॉगिन करें।",
                    englishText = "Sign in with Google or enter the User ID (Employee Code) and Password emailed by the Principal."
                ),
                UserManualStep(
                    hindiText = "सुरक्षा के लिए पहले लॉगिन के बाद 'पासवर्ड बदलें (Change Password)' विकल्प से नया पासवर्ड सेट करें।",
                    englishText = "For security, update your default password from 'Change Password' on your Dashboard after first login."
                ),
                UserManualStep(
                    hindiText = "आप ऊपर दिए गए गाइड (पुस्तक) आइकन को दबाकर यह यूज़र मैनुअल कभी भी दोबारा खोल सकते हैं।",
                    englishText = "Tap the Manual (Book) icon in the top bar anytime to reopen this bilingual guide from any screen."
                )
            ),
            tipHi = "प्रत्येक शिक्षक का केवल 1 यूनिक रिकॉर्ड होता है। ईमेल प्राप्त न होने पर प्राचार्य 'स्टाफ डायरेक्टरी' से पासवर्ड पुनः भेज सकते हैं।",
            tipEn = "Each teacher has a single unique account. If you missed your credential email, ask the Principal to resend it from Staff Directory.",
            quickAction = ManualModuleAction.OPEN_DASHBOARD,
            quickActionLabelHi = "होम डैशबोर्ड खोलें",
            quickActionLabelEn = "Open Home Dashboard"
        ),
        UserManualModule(
            id = "students_class_vs_period_access",
            order = 2,
            titleHi = "विद्यार्थी सूची: पीरियड व्यू बनाम कक्षा शिक्षक एडिट",
            titleEn = "Students: Assigned Period View vs Class Teacher Edit",
            summaryHi = "प्रत्येक शिक्षक अपने आवंटित पीरियड की सभी कक्षाओं के छात्र देख सकता है; संपादन (Edit) केवल कक्षा शिक्षक कर सकते हैं।",
            summaryEn = "Teachers can view students of every class they teach a period in; editing student profiles is restricted to the Class Teacher.",
            roles = setOf(ManualRoleFilter.ALL, ManualRoleFilter.TEACHER, ManualRoleFilter.PRINCIPAL),
            steps = listOf(
                UserManualStep(
                    hindiText = "नीचे 'छात्र (Students)' टैब खोलें। ऊपर आपको आपकी 'कक्षा शिक्षक (Edit Allowed)' और 'आवंटित पीरियड (View Only)' कक्षाएं अलग-अलग रंग में दिखेंगी।",
                    englishText = "Open the 'Students' tab. The top banner clearly separates your Class Teacher sections (Edit Allowed) from Assigned Period sections (View Only)."
                ),
                UserManualStep(
                    hindiText = "आप समय-सारणी (Timetable) में आवंटित किसी भी पीरियड की कक्षा के सभी विद्यार्थियों की सूची, रोल नंबर, उपस्थिति व संपर्क विवरण देख सकते हैं।",
                    englishText = "You automatically get full View access to students, roll numbers, attendance history, and contact info for every class where you have a scheduled period."
                ),
                UserManualStep(
                    hindiText = "छात्र का नाम, मोबाइल, पता या दस्तावेज़ केवल उस कक्षा के 'कक्षा शिक्षक (Class Teacher)' या 'प्राचार्य' ही संपादित (Edit) कर सकते हैं।",
                    englishText = "Only the assigned Class Teacher of that specific class-section (or the Principal/Admin) sees the Edit & Quick-Edit controls."
                ),
                UserManualStep(
                    hindiText = "किसी भी छात्र को नाम, रोल नंबर, कक्षा, सेक्शन, मोबाइल नंबर, गांव या ईमेल से तुरंत खोजें।",
                    englishText = "Search any student instantly by name, roll number, class-section (e.g. 8-A), mobile number, village, or email."
                )
            ),
            tipHi = "पीरियड शिक्षकों के कार्ड पर 'केवल देखें (Period)' बैज दिखता है ताकि डेटा सुरक्षित रहे और गलत बदलाव न हो।",
            tipEn = "Period-only classes display a 'View Only (Period)' badge to protect student records from accidental edits.",
            quickAction = ManualModuleAction.OPEN_STUDENTS,
            quickActionLabelHi = "छात्र मॉड्यूल खोलें",
            quickActionLabelEn = "Open Students Tab"
        ),
        UserManualModule(
            id = "daily_qr_attendance",
            order = 3,
            titleHi = "दैनिक एवं QR कोड उपस्थिति (Attendance)",
            titleEn = "Daily & QR Code Attendance",
            summaryHi = "कक्षा शिक्षक दैनिक उपस्थिति दर्ज कर लॉक करें, या विद्यार्थी ID कार्ड का QR स्कैन करके तुरंत उपस्थिति लगाएं।",
            summaryEn = "Class Teachers mark and lock daily attendance, or scan Student ID Card QR codes for rapid attendance.",
            roles = setOf(ManualRoleFilter.ALL, ManualRoleFilter.TEACHER, ManualRoleFilter.PRINCIPAL, ManualRoleFilter.STUDENT_PARENT),
            steps = listOf(
                UserManualStep(
                    hindiText = "'उपस्थिति (Attendance)' टैब खोलें और अपनी आवंटित कक्षा-सेक्शन चुनें।",
                    englishText = "Open the 'Attendance' tab and select your assigned class and section."
                ),
                UserManualStep(
                    hindiText = "बस स्टाफ द्वारा पहले से मार्क किए गए छात्र स्वतः दिखाई देते हैं; शेष छात्रों के लिए P (उपस्थित), A (अनुपस्थित) या L (अवकाश) चुनें।",
                    englishText = "Students already marked by bus staff appear automatically; mark remaining students as Present (P), Absent (A), or Leave (L)."
                ),
                UserManualStep(
                    hindiText = "तेज़ उपस्थिति के लिए ऊपर दिए गए QR स्कैनर से विद्यार्थी के पहचान पत्र को स्कैन करें।",
                    englishText = "For faster marking, tap the QR Scanner button and scan each student's ID card."
                ),
                UserManualStep(
                    hindiText = "सहेजने के बाद 'सबमिट व लॉक' दबाएं। लॉक उपस्थिति केवल प्राचार्य द्वारा कारण दर्ज करके बदली जा सकती है।",
                    englishText = "Tap 'Submit & Lock' when done. Locked attendance can only be modified by the Principal with an audit reason."
                )
            ),
            tipHi = "कक्षा शिक्षक के अवकाश पर होने पर प्राचार्य किसी अन्य शिक्षक को अस्थायी स्थानापन्न (Substitute Delegation) नियुक्त कर सकते हैं।",
            tipEn = "If a Class Teacher is on leave, the Principal can assign a temporary Substitute Delegation for that date.",
            quickAction = ManualModuleAction.OPEN_ATTENDANCE,
            quickActionLabelHi = "उपस्थिति टैब खोलें",
            quickActionLabelEn = "Open Attendance Tab"
        ),
        UserManualModule(
            id = "timetable_schedule",
            order = 4,
            titleHi = "समय-सारणी एवं पीरियड आवंटन (Timetable)",
            titleEn = "Timetable & Period Schedule",
            summaryHi = "अपना दैनिक व साप्ताहिक पीरियड शेड्यूल देखें; प्राचार्य कक्षा-वार पीरियड व शिक्षक आवंटित कर सकते हैं।",
            summaryEn = "View your daily and weekly teaching schedule; Principals can manage period slots and detect conflicts.",
            roles = setOf(ManualRoleFilter.ALL, ManualRoleFilter.TEACHER, ManualRoleFilter.PRINCIPAL, ManualRoleFilter.STUDENT_PARENT),
            steps = listOf(
                UserManualStep(
                    hindiText = "'समय-सारणी (Timetable)' टैब खोलें — शिक्षक को सीधे आज के उनके आवंटित पीरियड दिखते हैं।",
                    englishText = "Open the 'Timetable' tab — teachers immediately see today's assigned teaching periods."
                ),
                UserManualStep(
                    hindiText = "सोमवार से शनिवार तक किसी भी दिन पर टैप करके कक्षा, विषय, कमरा नंबर और समय देखें।",
                    englishText = "Switch between Monday and Saturday to view class, subject, room number, and period timings."
                ),
                UserManualStep(
                    hindiText = "प्राचार्य 'एडमिन -> समय-सारणी एवं विषय मैपिंग' से नए पीरियड जोड़ सकते हैं। पीरियड जोड़ते ही शिक्षक को उस कक्षा के छात्र देखने का अधिकार स्वतः मिल जाता है।",
                    englishText = "Principals assign periods in 'Admin -> Timetable & Subject Mapping'. Assigning a period automatically grants that teacher View access to the class's students."
                )
            ),
            tipHi = "एक ही समय पर एक शिक्षक को दो कक्षाएं आवंटित करने पर ऐप स्वतः टकराव (Conflict) चेतावनी देता है।",
            tipEn = "The timetable editor automatically warns if the same teacher is scheduled in two classes at the same period.",
            quickAction = ManualModuleAction.OPEN_TIMETABLE,
            quickActionLabelHi = "समय-सारणी खोलें",
            quickActionLabelEn = "Open Timetable"
        ),
        UserManualModule(
            id = "dakshata_exam_system",
            order = 5,
            titleHi = "दक्षता ट्रैकर एवं परीक्षा प्रणाली (कक्षा 1–8)",
            titleEn = "Dakshata Tracker & Exam System (Classes 1–8)",
            summaryHi = "MP बोर्ड पैटर्न पर परीक्षा बनाएं, विषयवार अंक दर्ज करें, ग्रेड निकालें और रिपोर्ट कार्ड तैयार करें।",
            summaryEn = "Create exams, enter subject marks, track FLN/Dakshata competencies, and generate report cards.",
            roles = setOf(ManualRoleFilter.ALL, ManualRoleFilter.TEACHER, ManualRoleFilter.PRINCIPAL),
            steps = listOf(
                UserManualStep(
                    hindiText = "डैशबोर्ड से 'दक्षता ट्रैकर एवं परीक्षा अंक प्रविष्टि' बटन दबाएं।",
                    englishText = "Tap 'Dakshata Tracker & Exam Marks Entry' from your Home Dashboard."
                ),
                UserManualStep(
                    hindiText = "परीक्षा (मासिक टेस्ट, त्रैमासिक, अर्धवार्षिक या वार्षिक), कक्षा और विषय चुनें।",
                    englishText = "Select the exam (Monthly, Quarterly, Half-Yearly, or Annual), class, and subject."
                ),
                UserManualStep(
                    hindiText = "प्रत्येक विद्यार्थी के अंक दर्ज करें — प्रतिशत, ग्रेड (A+ से E) और उपचारात्मक शिक्षण (Remedial) सूची स्वतः तैयार होती है।",
                    englishText = "Enter student marks — percentages, grades (A+ to E), and remedial focus lists calculate automatically."
                )
            ),
            tipHi = "इंटरनेट न होने पर भी अंक स्थानीय Room डेटाबेस में सुरक्षित रहते हैं और नेटवर्क आते ही क्लाउड में सिंक हो जाते हैं।",
            tipEn = "Marks save safely to the local Room database offline and automatically sync to the cloud when back online.",
            quickAction = ManualModuleAction.OPEN_DAKSHATA,
            quickActionLabelHi = "दक्षता परीक्षा खोलें",
            quickActionLabelEn = "Open Dakshata System"
        ),
        UserManualModule(
            id = "staff_directory_emails",
            order = 6,
            titleHi = "स्टाफ डायरेक्टरी एवं शिक्षक ईमेल केंद्र",
            titleEn = "Staff Directory & Teacher Credential Emails",
            summaryHi = "सभी 97 यूनिक शिक्षकों की सूची प्रबंधित करें, कक्षा शिक्षक नियुक्त करें और User ID व पासवर्ड ईमेल भेजें।",
            summaryEn = "Manage all 97 unique teachers, assign Class Teachers, and dispatch login credentials via email.",
            roles = setOf(ManualRoleFilter.ALL, ManualRoleFilter.PRINCIPAL),
            steps = listOf(
                UserManualStep(
                    hindiText = "प्राचार्य डैशबोर्ड या एडमिन टैब से 'स्टाफ एवं शिक्षक प्रबंधन' खोलें।",
                    englishText = "Open 'Staff & Teacher Management' from the Principal Dashboard or Admin tab."
                ),
                UserManualStep(
                    hindiText = "'शिक्षकों को User ID व पासवर्ड ईमेल भेजें' बटन से किसी भी शिक्षक या सभी शिक्षकों को लॉगिन विवरण भेजें।",
                    englishText = "Use 'Email User ID & Password to Teachers' to dispatch credentials individually or track delivery status."
                ),
                UserManualStep(
                    hindiText = "'कक्षा शिक्षक एवं स्थानापन्न (Class Teacher & Delegation)' में जाकर प्रत्येक कक्षा-सेक्शन के लिए कक्षा शिक्षक नियुक्त करें।",
                    englishText = "Use 'Admin -> Class Teacher & Delegation' to assign the official Class Teacher for each class-section."
                )
            ),
            tipHi = "ऐप स्वतः डुप्लिकेट शिक्षक एंट्री को रोकता है और प्रत्येक Employee Code के लिए एक ही यूनिक रिकॉर्ड रखता है।",
            tipEn = "Automatic deduplication guarantees one unique record per Employee Code across Firestore and Room.",
            quickAction = ManualModuleAction.OPEN_STAFF_DIRECTORY,
            quickActionLabelHi = "स्टाफ डायरेक्टरी खोलें",
            quickActionLabelEn = "Open Staff Directory"
        ),
        UserManualModule(
            id = "pdf_reports_sharing",
            order = 7,
            titleHi = "PDF रिपोर्ट एक्सपोर्ट एवं बाहरी शेयरिंग",
            titleEn = "PDF Reports Export & External Sharing",
            summaryHi = "साप्ताहिक उपस्थिति, मासिक रजिस्टर और छात्र की संपूर्ण रिपोर्ट PDF बनाएं और WhatsApp/Email पर शेयर करें।",
            summaryEn = "Export weekly attendance, monthly registers, and individual student report PDFs to share via WhatsApp or Email.",
            roles = setOf(ManualRoleFilter.ALL, ManualRoleFilter.PRINCIPAL, ManualRoleFilter.TEACHER),
            steps = listOf(
                UserManualStep(
                    hindiText = "'रिपोर्ट (Reports)' टैब खोलें। प्राचार्य के लिए ऊपर 'Principal PDF Export Hub' उपलब्ध है।",
                    englishText = "Open the 'Reports' tab. Principals see the dedicated 'Principal PDF Export Hub' right at the top."
                ),
                UserManualStep(
                    hindiText = "आज की उपस्थिति, पिछले 7 दिनों की साप्ताहिक उपस्थिति या मासिक उपस्थिति PDF एक टैप में बनाएं।",
                    englishText = "Generate Today's Attendance, 7-Day Weekly Attendance, or Monthly Attendance PDFs in one tap."
                ),
                UserManualStep(
                    hindiText = "किसी विद्यार्थी की संपूर्ण रिपोर्ट कार्ड PDF बनाने के लिए विद्यार्थी प्रोफ़ाइल के ऊपर PDF आइकन दबाएं या रिपोर्ट टैब से छात्र चुनें।",
                    englishText = "Generate an individual Student Report PDF from the Student Detail top bar or from the Reports tab."
                ),
                UserManualStep(
                    hindiText = "'शेयर करें (Share)' दबाकर सीधे WhatsApp, Gmail, Drive या DEO/BEO को सुरक्षित रूप से भेजें।",
                    englishText = "Tap 'Share' to send securely via WhatsApp, Gmail, Drive, or save directly to your device."
                )
            ),
            tipHi = "PDF फ़ाइलें Android FileProvider के माध्यम से सुरक्षित रूप से शेयर होती हैं और प्रिंट के लिए A4 फॉर्मेट में तैयार होती हैं।",
            tipEn = "PDFs are formatted for A4 printing and shared securely through Android FileProvider.",
            quickAction = ManualModuleAction.OPEN_REPORTS,
            quickActionLabelHi = "रिपोर्ट टैब खोलें",
            quickActionLabelEn = "Open Reports Tab"
        ),
        UserManualModule(
            id = "transport_bus_tracking",
            order = 8,
            titleHi = "बस रूट एवं परिवहन उपस्थिति (Transport)",
            titleEn = "Bus Routes & Transport Attendance",
            summaryHi = "ड्राइवर, कंडक्टर और बस प्रभारी सुबह आगमन व दोपहर प्रस्थान उपस्थिति तथा लाइव GPS लोकेशन दर्ज करें।",
            summaryEn = "Drivers, conductors, and bus in-charges record morning pickup & afternoon drop attendance plus live bus GPS.",
            roles = setOf(ManualRoleFilter.ALL, ManualRoleFilter.TRANSPORT, ManualRoleFilter.PRINCIPAL, ManualRoleFilter.TEACHER, ManualRoleFilter.STUDENT_PARENT),
            steps = listOf(
                UserManualStep(
                    hindiText = "'बस (Transport)' टैब खोलें और अपना आवंटित बस रूट चुनें।",
                    englishText = "Open the 'Transport' tab and choose your assigned bus route."
                ),
                UserManualStep(
                    hindiText = "सुबह (Arrival) और दोपहर (Departure) ट्रिप के लिए छात्रों की बस उपस्थिति दर्ज करें।",
                    englishText = "Mark student boarding status for both Morning Arrival and Afternoon Departure trips."
                ),
                UserManualStep(
                    hindiText = "बस उपस्थिति तुरंत कक्षा शिक्षक के रजिस्टर से क्रॉस-चेक हो जाती है ताकि कोई छात्र छूटे नहीं।",
                    englishText = "Bus attendance automatically cross-checks with the Class Teacher's register for student safety."
                )
            ),
            tipHi = "अभिभावक और प्राचार्य बस रूट मैप पर लाइव अपडेट और छात्र की दैनिक टाइमलाइन देख सकते हैं।",
            tipEn = "Parents and Principals can review bus route status and each student's daily arrival/departure timeline.",
            quickAction = ManualModuleAction.OPEN_TRANSPORT,
            quickActionLabelHi = "बस मॉड्यूल खोलें",
            quickActionLabelEn = "Open Transport Tab"
        ),
        UserManualModule(
            id = "announcements_whatsapp",
            order = 9,
            titleHi = "विद्यालय सूचनाएं, अलर्ट एवं WhatsApp ग्रुप",
            titleEn = "School Notices, Emergency Alerts & WhatsApp Groups",
            summaryHi = "जरूरी सूचनाएं, अवकाश संदेश और कक्षा WhatsApp ग्रुप लिंक तुरंत सभी तक पहुंचाएं।",
            summaryEn = "Broadcast school announcements, holiday notices, and official class WhatsApp group links.",
            roles = setOf(ManualRoleFilter.ALL, ManualRoleFilter.PRINCIPAL, ManualRoleFilter.TEACHER, ManualRoleFilter.STUDENT_PARENT),
            steps = listOf(
                UserManualStep(
                    hindiText = "ऊपर घंटी (Notifications) आइकन या होम स्क्रीन पर 'विद्यालय सूचना पट्ट' खोलें।",
                    englishText = "Tap the Bell icon in the top bar or open 'School Notice Board' on the Home Dashboard."
                ),
                UserManualStep(
                    hindiText = "प्राचार्य व शिक्षक नई सूचना प्रकाशित कर सकते हैं और लक्ष्य समूह (सभी/शिक्षक/अभिभावक) चुन सकते हैं।",
                    englishText = "Principals and teachers can post notices targeted to Everyone, Teachers, or Parents/Students."
                ),
                UserManualStep(
                    hindiText = "छात्र टैब से किसी भी छात्र के अभिभावक को सीधे कॉल, WhatsApp संदेश या ईमेल भेजें।",
                    englishText = "From the Students tab, call, WhatsApp, or email parents directly in one tap."
                )
            ),
            tipHi = "आपातकालीन (Emergency) सूचनाएं ऐप खोलते ही सभी उपयोगकर्ताओं के होम स्क्रीन पर लाल अलर्ट बैनर में दिखती हैं।",
            tipEn = "Emergency announcements appear as a high-priority banner on every recipient's Home screen.",
            quickAction = ManualModuleAction.OPEN_ANNOUNCEMENTS,
            quickActionLabelHi = "सूचनाएं खोलें",
            quickActionLabelEn = "Open Announcements"
        ),
        UserManualModule(
            id = "offline_room_sync",
            order = 10,
            titleHi = "ऑफ़लाइन मोड एवं Room डेटाबेस ऑटो-सिंक",
            titleEn = "Offline Mode & Local Room Auto-Sync",
            summaryHi = "कम नेटवर्क या बिना इंटरनेट के भी छात्र प्रोफ़ाइल व डेटा देखें और सुरक्षित रूप से काम जारी रखें।",
            summaryEn = "Keep viewing student profiles and working smoothly even with weak or no internet connectivity.",
            roles = setOf(ManualRoleFilter.ALL, ManualRoleFilter.TEACHER, ManualRoleFilter.PRINCIPAL, ManualRoleFilter.TRANSPORT),
            steps = listOf(
                UserManualStep(
                    hindiText = "विद्यार्थियों के नाम, रोल नंबर, कक्षा और संपर्क विवरण ऐप के सुरक्षित स्थानीय Room SQLite डेटाबेस में कैश रहते हैं।",
                    englishText = "Student profiles (name, roll number, class, section, and contact info) are cached in the local Room SQLite database."
                ),
                UserManualStep(
                    hindiText = "इंटरनेट बंद होने पर ऊपर 'ऑफ़लाइन मोड' बैनर दिखेगा और आपके बदलाव सुरक्षित कतार में सहेजे जाएंगे।",
                    englishText = "When offline, an 'Offline Mode' banner appears at the top and pending updates queue safely on device."
                ),
                UserManualStep(
                    hindiText = "नेटवर्क वापस आते ही ऐप स्वतः क्लाउड (Firestore) के साथ सिंक हो जाता है — आप 'अभी सिंक करें' बटन भी दबा सकते हैं।",
                    englishText = "Once internet returns, changes auto-sync to Firestore — or tap 'Sync Now' anytime."
                )
            ),
            tipHi = "ऊपर 'TT' (फ़ॉन्ट साइज़) आइकन से आप अपनी सुविधा के अनुसार अक्षरों का आकार छोटा, सामान्य, बड़ा या अतिरिक्त बड़ा कर सकते हैं।",
            tipEn = "Use the 'TT' (Font Size) icon in the top bar to adjust text size anytime for comfortable reading."
        )
    )

    fun filterModules(
        roleFilter: ManualRoleFilter,
        query: String
    ): List<UserManualModule> {
        val cleanQuery = query.trim().lowercase()
        return modules.filter { module ->
            val roleMatches = roleFilter == ManualRoleFilter.ALL || roleFilter in module.roles
            if (!roleMatches) return@filter false
            if (cleanQuery.isBlank()) return@filter true
            module.titleHi.lowercase().contains(cleanQuery) ||
                module.titleEn.lowercase().contains(cleanQuery) ||
                module.summaryHi.lowercase().contains(cleanQuery) ||
                module.summaryEn.lowercase().contains(cleanQuery) ||
                module.tipHi.lowercase().contains(cleanQuery) ||
                module.tipEn.lowercase().contains(cleanQuery) ||
                module.steps.any {
                    it.hindiText.lowercase().contains(cleanQuery) ||
                        it.englishText.lowercase().contains(cleanQuery)
                }
        }
    }
}
