package com.example

import com.example.data.model.AccountStatus
import com.example.data.model.ClassSectionSubjectBatchItem
import com.example.data.model.ClassTeacherAssignment
import com.example.data.model.SCHOOL_ADDRESS_EN
import com.example.data.model.SCHOOL_ADDRESS_HI
import com.example.data.model.SchoolDayOfWeek
import com.example.data.model.SchoolSettings
import com.example.data.model.StaffRecord
import com.example.data.model.StaffRole
import com.example.data.model.TeacherSubjectMapping
import com.example.data.model.TimetableConfig
import com.example.data.model.TimetableEntry
import com.example.util.AppPresentationScreenshotRenderer
import com.example.util.AppPresentationSlideContent
import com.example.util.PresentationDeckContext
import com.example.util.PresentationLanguage
import com.example.util.SlotValidationErrorType
import com.example.util.TeacherActivationStatus
import com.example.util.TeacherAllocationEngine
import com.example.util.TeacherRecordSource
import com.example.util.TimetableAutoGenerator
import com.example.util.UnifiedTeacherRecord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Comprehensive verification suite covering:
 * - All 10 Master Prompt Teacher-Subject-Class Allocation & Conflict-Free Timetable scenarios
 * - Upgraded 23-Slide Admin PPT Presentation Deck (15 modules, Hindi/English/Bilingual, Deelip Jaiswal credit)
 * - Full-Space Teacher & Staff ID Card + School Address data integrity
 */
class TeacherAllocationAndTimetableVerificationTest {

    private val nisha = UnifiedTeacherRecord(
        canonicalKey = "uid_nisha",
        fullName = "Mehrun Nisha",
        normalizedEmail = "nisha@school.edu.in",
        mobileNumber = "9876543210",
        staffId = "TCH-101",
        authUid = "uid_nisha",
        role = StaffRole.TEACHER,
        designation = "Middle School Teacher",
        department = "Middle Wing (Classes 6–8)",
        source = TeacherRecordSource.ADMIN_CREATED,
        approvalStatus = AccountStatus.APPROVED,
        activationStatus = TeacherActivationStatus.ACTIVATED,
        isActive = true,
        classTeacherSections = emptyList(),
        assignedClasses = listOf("6", "7"),
        assignedSubjects = listOf("English", "Science")
    )

    private val rajesh = UnifiedTeacherRecord(
        canonicalKey = "uid_rajesh",
        fullName = "Rajesh Verma",
        normalizedEmail = "rajesh@school.edu.in",
        mobileNumber = "9876543211",
        staffId = "TCH-102",
        authUid = "uid_rajesh",
        role = StaffRole.TEACHER,
        designation = "Mathematics Teacher",
        department = "Middle Wing (Classes 6–8)",
        source = TeacherRecordSource.ADMIN_CREATED,
        approvalStatus = AccountStatus.APPROVED,
        activationStatus = TeacherActivationStatus.ACTIVATED,
        isActive = true,
        classTeacherSections = emptyList(),
        assignedClasses = listOf("6"),
        assignedSubjects = listOf("Mathematics")
    )

    private val defaultConfig = TimetableConfig(
        periodsPerDay = 8,
        maxTeacherPeriodsPerDay = 6,
        maxTeacherPeriodsPerWeek = 32
    )

    private fun mapping(
        id: String,
        teacher: UnifiedTeacherRecord,
        cls: String,
        sec: String,
        subject: String,
        periods: Int = 5,
        maxPerDay: Int = 2
    ) = TeacherSubjectMapping(
        id = id,
        ownerId = "owner_1",
        teacherUserId = teacher.displayTeacherId,
        teacherAuthUid = teacher.authUid,
        teacherName = teacher.fullName,
        teacherEmail = teacher.normalizedEmail,
        className = cls,
        section = sec,
        subjectName = subject,
        periodsPerWeek = periods,
        maxPeriodsPerDay = maxPerDay,
        active = true
    )

    private fun entry(
        id: String,
        teacher: UnifiedTeacherRecord,
        cls: String,
        sec: String,
        day: SchoolDayOfWeek,
        period: Int,
        subject: String,
        assignmentId: String = ""
    ) = TimetableEntry(
        id = id,
        ownerId = "owner_1",
        className = cls,
        section = sec,
        dayOfWeek = day.name,
        periodNumber = period,
        subjectName = subject,
        teacherUserId = teacher.displayTeacherId,
        teacherAuthUid = teacher.authUid,
        teacherName = teacher.fullName,
        assignmentId = assignmentId
    )

    // --- TEST 1 & 2: Multi-Subject in Same Class-Section + Multi-Class/Section Allocation ---
    @Test
    fun scenario1And2_teacherTeachesMultipleSubjectsInSameAndMultipleClassSections() {
        val mappings = listOf(
            mapping("m1", nisha, "6", "A", "English", 5),
            mapping("m2", nisha, "6", "A", "Science", 4),
            mapping("m3", nisha, "7", "B", "English", 5),
            mapping("m4", nisha, "7", "B", "Science", 4)
        )

        val subjects6A = TeacherAllocationEngine.allocatedSubjectsForSection("6", "A", mappings)
        assertEquals(listOf("English", "Science"), subjects6A)

        val metrics = TeacherAllocationEngine.computeDashboardMetrics(
            teachers = listOf(nisha, rajesh),
            mappings = mappings,
            classTeacherAssignments = emptyList(),
            timetableEntries = emptyList(),
            config = defaultConfig
        )
        assertEquals(2, metrics.totalTeachers)
        assertEquals(1, metrics.assignedTeachers)
        assertEquals(1, metrics.unassignedTeachers)
        assertEquals(1, metrics.multiSubjectTeachers)
        assertEquals(1, metrics.multiClassTeachers)
        val nishaSummary = metrics.teacherSummaries.first { it.teacher.authUid == nisha.authUid }
        assertEquals(18, nishaSummary.allocatedPeriodsPerWeek)
        assertEquals(listOf("English", "Science"), nishaSummary.distinctSubjects)
        assertEquals(listOf("6-A", "7-B"), nishaSummary.distinctClassSections)
    }

    // --- TEST 3: Same Teacher Teaching Two Different Subjects in Same Class at Different Periods ---
    @Test
    fun scenario3_sameTeacherTeachesEnglishP1AndScienceP3InClass6A() {
        val mappings = listOf(
            mapping("m1", nisha, "6", "A", "English", 5),
            mapping("m2", nisha, "6", "A", "Science", 4)
        )
        val existing = listOf(
            entry("e1", nisha, "6", "A", SchoolDayOfWeek.MONDAY, 1, "English", "m1")
        )
        val result = TeacherAllocationEngine.validateSlotPlacement(
            targetClassName = "6",
            targetSection = "A",
            dayOfWeek = SchoolDayOfWeek.MONDAY,
            periodNumber = 3,
            subjectName = "Science",
            teacherUserId = nisha.displayTeacherId,
            teacherAuthUid = nisha.authUid,
            teacherName = nisha.fullName,
            existingEntries = existing,
            mappings = mappings,
            config = defaultConfig
        )
        assertTrue("Period 3 Science for same teacher in 6-A must succeed", result.isValid)
        assertEquals("m2", result.matchedAssignmentId)
    }

    // --- TEST 4: Teacher Double-Booking Conflict with Exact Error Message & Free Slot Suggestions ---
    @Test
    fun scenario4_teacherPeriodConflictBlockedWithExactMessageAndFreeSlotSuggestions() {
        val mappings = listOf(
            mapping("m1", nisha, "6", "A", "English", 5),
            mapping("m3", nisha, "7", "B", "English", 5)
        )
        val existing = listOf(
            entry("e1", nisha, "6", "A", SchoolDayOfWeek.MONDAY, 1, "English", "m1")
        )
        val result = TeacherAllocationEngine.validateSlotPlacement(
            targetClassName = "7",
            targetSection = "B",
            dayOfWeek = SchoolDayOfWeek.MONDAY,
            periodNumber = 1,
            subjectName = "English",
            teacherUserId = nisha.displayTeacherId,
            teacherAuthUid = nisha.authUid,
            teacherName = nisha.fullName,
            existingEntries = existing,
            mappings = mappings,
            config = defaultConfig
        )
        assertFalse(result.isValid)
        assertEquals(SlotValidationErrorType.TEACHER_PERIOD_CONFLICT, result.errorType)
        assertEquals(
            "Teacher Mehrun Nisha is already assigned to Class 6 A, English, Period 1.",
            result.errorMessage
        )
        assertTrue("Must suggest free alternative slots", result.suggestedFreeSlots.isNotEmpty())
        assertTrue(result.suggestedFreeSlots.none { it.dayOfWeek == SchoolDayOfWeek.MONDAY && it.periodNumber == 1 })
    }

    // --- TEST 5: Section Period Conflict Blocked When Replacement Disabled ---
    @Test
    fun scenario5_sectionPeriodConflictBlocked() {
        val mappings = listOf(
            mapping("m1", nisha, "6", "A", "English", 5),
            mapping("m2", rajesh, "6", "A", "Mathematics", 6)
        )
        val existing = listOf(
            entry("e1", nisha, "6", "A", SchoolDayOfWeek.MONDAY, 1, "English", "m1")
        )
        val result = TeacherAllocationEngine.validateSlotPlacement(
            targetClassName = "6",
            targetSection = "A",
            dayOfWeek = SchoolDayOfWeek.MONDAY,
            periodNumber = 1,
            subjectName = "Mathematics",
            teacherUserId = rajesh.displayTeacherId,
            teacherAuthUid = rajesh.authUid,
            teacherName = rajesh.fullName,
            existingEntries = existing,
            mappings = mappings,
            config = defaultConfig,
            allowReplaceSameSectionSlot = false
        )
        assertFalse(result.isValid)
        assertEquals(SlotValidationErrorType.SECTION_PERIOD_CONFLICT, result.errorType)
        assertTrue(result.errorMessage.contains("Class 6 A already has English"))
    }

    // --- TEST 6: Weekly Period Quota Tracking (Required / Scheduled / Remaining / Extra) ---
    @Test
    fun scenario6_weeklyQuotaTrackerComputesRemainingAndExtraAccurately() {
        val mappings = listOf(
            mapping("m1", nisha, "6", "A", "English", 5),
            mapping("m2", nisha, "6", "A", "Science", 4)
        )
        val entries = listOf(
            entry("e1", nisha, "6", "A", SchoolDayOfWeek.MONDAY, 1, "English"),
            entry("e2", nisha, "6", "A", SchoolDayOfWeek.TUESDAY, 1, "English"),
            entry("e3", nisha, "6", "A", SchoolDayOfWeek.WEDNESDAY, 1, "English"),
            entry("e4", nisha, "6", "A", SchoolDayOfWeek.MONDAY, 3, "Science"),
            entry("e5", nisha, "6", "A", SchoolDayOfWeek.TUESDAY, 3, "Science"),
            entry("e6", nisha, "6", "A", SchoolDayOfWeek.WEDNESDAY, 3, "Science"),
            entry("e7", nisha, "6", "A", SchoolDayOfWeek.THURSDAY, 3, "Science")
        )
        val quotas = TeacherAllocationEngine.computeSubjectQuotasForSection("6", "A", mappings, entries)
        val eng = quotas.first { it.subjectName == "English" }
        val sci = quotas.first { it.subjectName == "Science" }

        assertEquals(5, eng.requiredPerWeek)
        assertEquals(3, eng.scheduledPerWeek)
        assertEquals(2, eng.remainingPerWeek)
        assertFalse(eng.isMet)

        assertEquals(4, sci.requiredPerWeek)
        assertEquals(4, sci.scheduledPerWeek)
        assertEquals(0, sci.remainingPerWeek)
        assertTrue(sci.isMet)
    }

    // --- TEST 7: Edit Allocation In-Place Without Duplication + Timetable Sync Review Flagging ---
    @Test
    fun scenario7_reconcileUpdatesInPlaceWithoutDuplicatesAndFlagsAffectedTimetableSlots() {
        val existingMappings = listOf(
            mapping("doc_eng_6a", nisha, "6", "A", "English", 5),
            mapping("doc_sci_6a", nisha, "6", "A", "Science", 4),
            mapping("doc_hin_7b", nisha, "7", "B", "Hindi", 4)
        )
        val existingTimetable = listOf(
            entry("tt_1", nisha, "6", "A", SchoolDayOfWeek.MONDAY, 1, "English", "doc_eng_6a"),
            entry("tt_2", nisha, "7", "B", SchoolDayOfWeek.TUESDAY, 2, "Hindi", "doc_hin_7b")
        )
        // Update Science 4 -> 5, keep English 5 unchanged, remove Hindi 7-B, add Sanskrit 6-A
        val desired = listOf(
            ClassSectionSubjectBatchItem("6", "A", "English", periodsPerWeek = 5, maxPeriodsPerDay = 2),
            ClassSectionSubjectBatchItem("6", "A", "Science", periodsPerWeek = 5, maxPeriodsPerDay = 2),
            ClassSectionSubjectBatchItem("6", "A", "Sanskrit", periodsPerWeek = 3, maxPeriodsPerDay = 1)
        )
        val plan = TeacherAllocationEngine.planReconciliation(
            teacher = nisha,
            existingMappingsForTeacher = existingMappings,
            desiredItems = desired,
            allTimetableEntries = existingTimetable
        )

        assertEquals(1, plan.unchanged.size)
        assertEquals("doc_eng_6a", plan.unchanged.first().id)

        assertEquals(1, plan.toUpdate.size)
        assertEquals("doc_sci_6a", plan.toUpdate.first().first.id)
        assertEquals("doc_sci_6a", plan.toUpdate.first().second.existingMappingId)
        assertEquals(5, plan.toUpdate.first().second.periodsPerWeek)

        assertEquals(1, plan.toCreate.size)
        assertEquals("Sanskrit", plan.toCreate.first().subjectName)

        assertEquals(1, plan.toRemove.size)
        assertEquals("doc_hin_7b", plan.toRemove.first().id)

        // Affected timetable entry tt_2 must be flagged for review (not deleted!)
        assertEquals(1, plan.affectedTimetableEntries.size)
        assertEquals("tt_2", plan.affectedTimetableEntries.first().entry.id)
    }

    // --- TEST 8: Class Teacher + Subject Teacher Separation & Coexistence ---
    @Test
    fun scenario8_classTeacherAndSubjectTeacherCoexistIndependently() {
        val ctAssignment = ClassTeacherAssignment(
            id = "ct_6a",
            ownerId = "owner_1",
            className = "6",
            section = "A",
            teacherUserId = nisha.displayTeacherId,
            teacherAuthUid = nisha.authUid,
            teacherName = nisha.fullName,
            teacherEmail = nisha.normalizedEmail,
            active = true
        )
        val mappings = listOf(
            mapping("m1", nisha, "6", "A", "English", 5),
            mapping("m2", nisha, "7", "A", "Science", 4)
        )
        val metrics = TeacherAllocationEngine.computeDashboardMetrics(
            teachers = listOf(nisha),
            mappings = mappings,
            classTeacherAssignments = listOf(ctAssignment),
            timetableEntries = emptyList(),
            config = defaultConfig
        )
        val summary = metrics.teacherSummaries.single()
        assertTrue(summary.isClassTeacher)
        assertEquals(1, summary.classTeacherAssignments.size)
        assertEquals(2, summary.subjectMappings.size)
        assertEquals(listOf("6-A", "7-A"), summary.distinctClassSections)
    }

    // --- TEST 9: Unauthorized Teacher & Unallocated Subject Rejection ---
    @Test
    fun scenario9_unallocatedTeacherAndMissingAllocationStrictlyRejected() {
        val mappings = listOf(
            mapping("m1", nisha, "6", "A", "Science", 4)
        )
        // Rajesh is NOT assigned to Science in Class 6-A
        val wrongTeacherResult = TeacherAllocationEngine.validateSlotPlacement(
            targetClassName = "6",
            targetSection = "A",
            dayOfWeek = SchoolDayOfWeek.MONDAY,
            periodNumber = 2,
            subjectName = "Science",
            teacherUserId = rajesh.displayTeacherId,
            teacherAuthUid = rajesh.authUid,
            teacherName = rajesh.fullName,
            existingEntries = emptyList(),
            mappings = mappings,
            config = defaultConfig
        )
        assertFalse(wrongTeacherResult.isValid)
        assertEquals(SlotValidationErrorType.UNALLOCATED_TEACHER, wrongTeacherResult.errorType)
        assertTrue(wrongTeacherResult.errorMessage.contains("not allocated to teach Science"))

        // Computer has NO teacher allocated in Class 6-A
        val noTeacherResult = TeacherAllocationEngine.validateSlotPlacement(
            targetClassName = "6",
            targetSection = "A",
            dayOfWeek = SchoolDayOfWeek.MONDAY,
            periodNumber = 2,
            subjectName = "Computer",
            teacherUserId = rajesh.displayTeacherId,
            teacherAuthUid = rajesh.authUid,
            teacherName = rajesh.fullName,
            existingEntries = emptyList(),
            mappings = mappings,
            config = defaultConfig
        )
        assertFalse(noTeacherResult.isValid)
        assertEquals(TeacherAllocationEngine.NO_ALLOCATED_TEACHER_MESSAGE, noTeacherResult.errorMessage)
    }

    // --- TEST 10: Single-Class Auto-Generation Preserves Other Classes & Prevents Cross-Class Conflicts ---
    @Test
    fun scenario10_singleClassAutoGeneratePreservesOtherClassesWithZeroConflicts() {
        val mappings = listOf(
            mapping("m1", nisha, "6", "A", "English", 5, maxPerDay = 1),
            mapping("m2", nisha, "6", "A", "Science", 4, maxPerDay = 1),
            mapping("m3", rajesh, "6", "A", "Mathematics", 6, maxPerDay = 2),
            mapping("m4", nisha, "7", "B", "English", 5, maxPerDay = 1)
        )
        // Pre-existing Class 7-B Monday P1 entry for Nisha
        val existingOtherClass = listOf(
            entry("existing_7b_mon_p1", nisha, "7", "B", SchoolDayOfWeek.MONDAY, 1, "English", "m4")
        )

        val genResult = TimetableAutoGenerator.generateConflictFreeTimetable(
            mappings = mappings,
            config = defaultConfig,
            existingEntries = existingOtherClass,
            preserveExisting = false,
            targetClassName = "6",
            targetSection = "A"
        )

        assertTrue("Generated timetable must be 100% conflict-free", genResult.isConflictFree)
        assertEquals(15, genResult.generatedSlots.size) // 5 + 4 + 6 for Class 6-A
        assertTrue(genResult.generatedSlots.all { it.className == "6" && it.section == "A" })
        // Nisha must NOT be placed in Class 6-A on Monday P1 because she is locked in Class 7-B Monday P1!
        val nishaMonP1In6A = genResult.generatedSlots.any {
            it.teacherAuthUid == nisha.authUid && it.dayOfWeek == SchoolDayOfWeek.MONDAY && it.periodNumber == 1
        }
        assertFalse("Nisha must not conflict with locked Class 7-B Mon P1", nishaMonP1In6A)
        assertTrue(genResult.generatedSlots.all { it.assignmentId.isNotBlank() })
    }

    // --- SUPER ADMIN PPT DECK VERIFICATION (27 SLIDES, ALL 19 MODULES, CREDIT) ---
    @Test
    fun adminPptDeck_coversAll15ModulesInAllLanguagesWithCreatorCredit() {
        for (lang in PresentationLanguage.entries) {
            val slides = AppPresentationSlideContent.buildSlides(
                PresentationDeckContext(
                    schoolNameHi = "सांदीपनि शासकीय विद्यालय, शाजापुर",
                    academicSession = "2026-27",
                    totalStudents = 640,
                    totalClasses = 12,
                    totalTeachers = 38,
                    language = lang
                )
            )
            assertEquals("Expected 30 slides for $lang", 30, slides.size)
            assertEquals((1..30).toList(), slides.map { it.slideNumber })

            val allText = slides.joinToString("\n") {
                "${it.title} ${it.subtitle} ${it.bulletPoints.joinToString(" ")} ${it.highlightStrip}"
            }
            assertTrue("Missing FLN coverage in $lang", allText.contains("FLN", ignoreCase = true))
            assertTrue("Missing AI Lesson Plan coverage in $lang", allText.contains("Lesson Plan", ignoreCase = true) || allText.contains("पाठ योजना"))
            assertTrue("Missing Teacher Allocation coverage in $lang", allText.contains("Allocation", ignoreCase = true) || allText.contains("आवंटन"))
            assertTrue("Missing Staff ID Card coverage in $lang", allText.contains("ID Card", ignoreCase = true) || allText.contains("ID कार्ड"))
            assertTrue("Missing MPBSE 9–12 coverage in $lang", allText.contains("MPBSE", ignoreCase = true))
            assertTrue("Missing DPI Pre-Board 2026–27 coverage in $lang", allText.contains("Pre-Board", ignoreCase = true) || allText.contains("प्रीबोर्ड"))
            assertTrue("Missing Admit Card QR Scanner coverage in $lang", allText.contains("QR", ignoreCase = true))
            assertTrue("Missing Vico charts coverage in $lang", allText.contains("Vico", ignoreCase = true))
            assertTrue("Missing App Zoom coverage in $lang", allText.contains("Zoom", ignoreCase = true) || allText.contains("ज़ूम"))
            assertTrue("Missing Psychometric coverage in $lang", allText.contains("Psychometric", ignoreCase = true) || allText.contains("मनोवैज्ञानिक"))
            assertTrue("Missing Vice Principal coverage in $lang", allText.contains("Vice Principal", ignoreCase = true) || allText.contains("उप-प्राचार्य"))
            assertTrue("Missing creator credit in $lang", allText.contains("Deelip Jaiswal", ignoreCase = true))
            val templateKeys = slides.map { it.screenshotTemplateKey }.toSet()
            assertTrue(AppPresentationScreenshotRenderer.KEY_TEACHER_ALLOCATION_TIMETABLE in templateKeys)
            assertTrue(AppPresentationScreenshotRenderer.KEY_FLN_MODULE in templateKeys)
            assertTrue(AppPresentationScreenshotRenderer.KEY_LESSON_PLAN_AI in templateKeys)
            assertTrue(AppPresentationScreenshotRenderer.KEY_STAFF_ID_CARDS in templateKeys)
            assertTrue(AppPresentationScreenshotRenderer.KEY_MPBSE_EXAMS_9_12 in templateKeys)
            assertTrue(AppPresentationScreenshotRenderer.KEY_DPI_PREBOARD_TIMETABLE in templateKeys)
            assertTrue(AppPresentationScreenshotRenderer.KEY_ADMIT_CARD_QR_GATE in templateKeys)
            assertTrue(AppPresentationScreenshotRenderer.KEY_THEMES_VICO_SUPER_ADMIN in templateKeys)
            assertTrue(AppPresentationScreenshotRenderer.KEY_VICE_PRINCIPAL_NOTIFICATIONS_TESTLAB in templateKeys)
            assertTrue(AppPresentationScreenshotRenderer.KEY_PSYCHOMETRIC_COUNSELING_PTM in templateKeys)
            assertTrue(AppPresentationScreenshotRenderer.KEY_APP_ZOOM_OFFLINE_REPORTS in templateKeys)
        }
    }

    // --- STAFF & STUDENT ID CARD ADDRESS + PHOTO MODEL VERIFICATION ---
    @Test
    fun staffAndStudentIdCard_includesSchoolAddressAndPhotoFields() {
        val settings = SchoolSettings()
        assertEquals(SCHOOL_ADDRESS_HI, settings.schoolAddress)
        assertTrue(SCHOOL_ADDRESS_HI.contains("शाजापुर"))
        assertTrue(SCHOOL_ADDRESS_EN.contains("Shajapur"))

        val staff = StaffRecord(
            id = "stf_1",
            employeeCode = "EMP-2026-01",
            fullName = "Mehrun Nisha",
            designation = "Middle School Teacher",
            mobileNumber = "9876543210",
            photoBase64 = "base64_sample_photo"
        )
        assertEquals("EMP-2026-01", staff.employeeCode)
        assertEquals("base64_sample_photo", staff.photoBase64)
    }
}
