package com.example

import com.example.data.model.CounselingLanguageMode
import com.example.data.model.PtmAttendanceType
import com.example.data.model.PtmCounselingRecord
import com.example.data.model.PtmStreamConsentStatus
import com.example.data.model.SchoolSettings
import com.example.data.model.StaffRole
import com.example.data.model.Student
import com.example.util.DynamicPermissionKey
import com.example.util.DynamicRbacEngine
import com.example.util.PsychometricAssessmentEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Verifies the complete 30-question bilingual Psychometric Assessment Engine (Q1–Q30),
 * reverse-scoring rules (Q16, Q19, Q25, Q26, Q27), MP Board Class 9–12 stream mapping,
 * Early-Warning risk detection, PTM summary aggregation, WhatsApp summary formatting,
 * and dynamic RBAC enforcement for the School Counselor role.
 */
class PsychometricCounselingEngineTest {

    private val sampleClass10Student = Student(
        id = "stu_10a_aarav",
        ownerId = "owner_svbp",
        scholarNo = "SCH-1024",
        rollNo = "12",
        name = "आरव शर्मा (Aarav Sharma)",
        fatherName = "राजेश शर्मा",
        className = "10",
        section = "A",
        mobileNumber = "9826012345"
    )

    private val sampleClass12Student = Student(
        id = "stu_12b_ananya",
        ownerId = "owner_svbp",
        scholarNo = "SCH-1208",
        rollNo = "05",
        name = "अनन्या वर्मा (Ananya Verma)",
        fatherName = "सुरेश वर्मा",
        className = "12",
        section = "B",
        mobileNumber = "9826098765"
    )

    @Test
    fun seedQuestionBank_hasExact30BilingualQuestionsAnd5ReverseScoredItems() {
        val questions = PsychometricAssessmentEngine.builtInTestTemplates("owner_svbp").first().parsedQuestions
        assertEquals(30, questions.size)
        assertEquals("Q1", questions.first().id)
        assertEquals("Q30", questions.last().id)

        val reversedIds = questions.filter { it.reverseScored }.map { it.id }.toSet()
        assertEquals(setOf("Q16", "Q19", "Q25", "Q26", "Q27"), reversedIds)

        assertTrue(questions.all { it.textHi.isNotBlank() && it.textEn.isNotBlank() })
    }

    @Test
    fun class10Assessment_sciencePcmProfile_mapsRiasecToMpBoardStreamAndZeroEarlyWarnings() {
        val template = PsychometricAssessmentEngine.builtInTestTemplates("owner_svbp").first()
        // Strong Realistic (Q1, Q2) + Investigative (Q3, Q4) + Conventional (Q11, Q12)
        // Low anxiety/conflict/distraction on reverse items Q16, Q19, Q25, Q26, Q27 (raw 1 -> reversed 5)
        val answers = mapOf(
            "Q1" to 5, "Q2" to 5, "Q3" to 5, "Q4" to 5, "Q5" to 2, "Q6" to 2,
            "Q7" to 3, "Q8" to 3, "Q9" to 3, "Q10" to 3, "Q11" to 4, "Q12" to 4,
            "Q13" to 4, "Q14" to 5, "Q15" to 4, "Q16" to 1, "Q17" to 4, "Q18" to 5,
            "Q19" to 1, "Q20" to 5, "Q21" to 5, "Q22" to 4, "Q23" to 4, "Q24" to 5,
            "Q25" to 1, "Q26" to 1, "Q27" to 1, "Q28" to 5, "Q29" to 5, "Q30" to 5
        )

        val result = PsychometricAssessmentEngine.evaluateAssessment(
            ownerId = "owner_svbp",
            student = sampleClass10Student,
            template = template,
            rawAnswers = answers,
            attemptMode = "COUNSELOR_ASSISTED",
            languageUsed = CounselingLanguageMode.BILINGUAL,
            conductedByUid = "cns_1",
            conductedByName = "Dr. Meera Counselor"
        )

        assertEquals(30, result.answeredCount)
        assertTrue(
            "Expected I and R in Top 3 RIASEC, got ${result.top3RiasecCode}",
            result.top3RiasecCode.contains('I') && result.top3RiasecCode.contains('R')
        )
        assertTrue(
            "Expected Science PCM / Engineering stream recommendation, got ${result.recommendedStreams}",
            result.recommendedStreams.any { it.contains("PCM", ignoreCase = true) || it.contains("Science", ignoreCase = true) }
        )
        assertTrue("Expected low exam anxiety risk, got ${result.examAnxietyRisk}", result.examAnxietyRisk < 50)
        assertTrue("Expected low peer conflict risk, got ${result.peerConflictRisk}", result.peerConflictRisk < 50)
        assertTrue("Expected low isolation risk, got ${result.isolationRisk}", result.isolationRisk < 50)
        assertTrue("Expected low subject disinterest risk, got ${result.subjectDisinterestRisk}", result.subjectDisinterestRisk < 50)
        assertTrue("Expected low digital distraction risk, got ${result.digitalDistractionRisk}", result.digitalDistractionRisk < 50)
        assertFalse(result.remedialRecommended)
        assertTrue(result.eqScore >= 75)
        assertTrue(result.peerHarmonyScore >= 75)
        assertTrue(result.executiveSummaryHi.isNotBlank())
        assertTrue(result.executiveSummaryEn.isNotBlank())
    }

    @Test
    fun class12Assessment_highDistressAndPeerConflict_triggersEarlyWarningAndRemedialFlag() {
        val template = PsychometricAssessmentEngine.builtInTestTemplates("owner_svbp").first()
        // High stress/distress on reverse items Q16=5, Q19=5, Q25=5, Q26=5, Q27=5, low social/motivation
        val answers = (1..30).associate { i ->
            val qId = "Q$i"
            val score = when (qId) {
                "Q3", "Q4", "Q10", "Q11" -> 5 // Artistic + Social
                "Q16", "Q19", "Q25", "Q26", "Q27" -> 5 // High stress/conflict/isolation/disinterest/distraction
                "Q20", "Q28", "Q29", "Q30" -> 1 // Low peer harmony, low motivation, low home/school adjustment
                else -> 3
            }
            qId to score
        }

        val result = PsychometricAssessmentEngine.evaluateAssessment(
            ownerId = "owner_svbp",
            student = sampleClass12Student,
            template = template,
            rawAnswers = answers,
            attemptMode = "STUDENT_SELF",
            languageUsed = CounselingLanguageMode.HINDI,
            conductedByUid = "stu_uid_12",
            conductedByName = "Ananya Verma"
        )

        assertTrue("Expected elevated exam anxiety risk, got ${result.examAnxietyRisk}", result.examAnxietyRisk >= 70)
        assertTrue("Expected elevated peer conflict risk, got ${result.peerConflictRisk}", result.peerConflictRisk >= 70)
        assertTrue("Expected elevated isolation risk, got ${result.isolationRisk}", result.isolationRisk >= 70)
        assertTrue("Expected elevated subject disinterest risk, got ${result.subjectDisinterestRisk}", result.subjectDisinterestRisk >= 70)
        assertTrue("Expected elevated digital distraction risk, got ${result.digitalDistractionRisk}", result.digitalDistractionRisk >= 70)
        assertTrue(result.remedialRecommended)
        assertTrue(result.earlyWarningFlags.size >= 4)

        val whatsappMsg = PsychometricAssessmentEngine.buildWhatsAppSummaryMessage(
            result = result,
            languageMode = CounselingLanguageMode.BILINGUAL,
            schoolNameHi = "SVBP सांदीपनि हायर सेकेण्डरी स्कूल, शाजापुर"
        )
        assertTrue(whatsappMsg.contains("Ananya Verma"))
        assertTrue(whatsappMsg.contains(result.top3RiasecCode))
        assertTrue(whatsappMsg.contains("Disclaimer") || whatsappMsg.contains("अस्वीकरण") || whatsappMsg.contains("शैक्षणिक"))
    }

    @Test
    fun ptmAndRbacMatrix_counselorHasPrivateNotesWhileTeacherDoesNot() {
        val settings = SchoolSettings(ownerId = "owner_svbp")
        val counselorPerms = DynamicRbacEngine.resolveEffectivePermissions(settings, StaffRole.COUNSELOR)
        val teacherPerms = DynamicRbacEngine.resolveEffectivePermissions(settings, StaffRole.TEACHER)
        val studentPerms = DynamicRbacEngine.resolveEffectivePermissions(settings, StaffRole.STUDENT)

        assertTrue(counselorPerms[DynamicPermissionKey.COUNSELING_MANAGE_PRIVATE_NOTES] == true)
        assertTrue(counselorPerms[DynamicPermissionKey.COUNSELING_CONDUCT_TEST] == true)
        assertTrue(counselorPerms[DynamicPermissionKey.COUNSELING_PTM_TRACKER] == true)
        assertTrue(counselorPerms[DynamicPermissionKey.COUNSELING_PRINT_SHARE_PDF] == true)

        assertFalse(
            "Teacher MUST NOT have private counseling notes access by default",
            teacherPerms[DynamicPermissionKey.COUNSELING_MANAGE_PRIVATE_NOTES] == true
        )
        assertTrue(teacherPerms[DynamicPermissionKey.COUNSELING_PTM_TRACKER] == true)
        assertTrue(studentPerms[DynamicPermissionKey.STUDENT_TAKE_PSYCHOMETRIC_TEST] == true)
        assertFalse(studentPerms[DynamicPermissionKey.COUNSELING_MANAGE_PRIVATE_NOTES] == true)

        val ptmRecords = listOf(
            PtmCounselingRecord(
                id = "p1",
                className = "10",
                section = "A",
                studentId = sampleClass10Student.id,
                attendedBy = PtmAttendanceType.FATHER.name,
                streamConsentStatus = PtmStreamConsentStatus.AGREED.name,
                parentAcknowledged = true,
                followUpDateIso = "2027-01-10",
                followUpCompleted = false
            ),
            PtmCounselingRecord(
                id = "p2",
                className = "12",
                section = "B",
                studentId = sampleClass12Student.id,
                attendedBy = PtmAttendanceType.ABSENT.name,
                streamConsentStatus = PtmStreamConsentStatus.PENDING.name,
                parentAcknowledged = false
            )
        )
        val analytics = PsychometricAssessmentEngine.computeAnalyticsSummary(
            results = emptyList(),
            ptmRecords = ptmRecords
        )
        assertEquals(2, analytics.ptmTotalLogged)
        assertEquals(1, analytics.ptmParentsAttendedCount)
        assertEquals(1, analytics.ptmPendingFollowUps)
    }

    @Test
    fun centralizedSuperAdminRoleMatrix_registersAll6CounselingPermissionsAndHydratesWithoutClobbering() {
        val counselingKeys = DynamicPermissionKey.entries.filter { it.group == "Counseling & PTM" }
        assertEquals(6, counselingKeys.size)
        assertEquals(
            setOf(
                "counseling.conduct_test",
                "counseling.view_reports",
                "counseling.manage_private_notes",
                "counseling.ptm_tracker",
                "counseling.print_share_pdf",
                "student.take_psychometric_test"
            ),
            counselingKeys.map { it.key }.toSet()
        )
        assertTrue(DynamicRbacEngine.MATRIX_ROLES.contains(StaffRole.COUNSELOR))

        // Simulate an existing saved Firestore rolePermissionsMatrix from before Counseling & PTM was added,
        // including a custom Super Admin toggle (TEACHER attendance.approve = true, COUNSELOR counseling.print_share_pdf = false).
        val legacySavedMatrix = mapOf(
            StaffRole.TEACHER.name to mapOf(
                DynamicPermissionKey.ATTENDANCE_APPROVE.key to true
            ),
            StaffRole.COUNSELOR.name to mapOf(
                DynamicPermissionKey.COUNSELING_PRINT_SHARE_PDF.key to false
            )
        )
        val hydrated = DynamicRbacEngine.hydrateMissingRoleDefaults(legacySavedMatrix)

        // Every matrix role must have all 6 counseling keys hydrated
        DynamicRbacEngine.MATRIX_ROLES.forEach { role ->
            val roleMap = hydrated[role.name].orEmpty()
            counselingKeys.forEach { key ->
                assertTrue(
                    "Missing hydrated key ${key.key} for role ${role.name}",
                    roleMap.containsKey(key.key)
                )
            }
        }
        // Existing Super Admin customizations MUST be preserved untouched
        assertEquals(true, hydrated[StaffRole.TEACHER.name]?.get(DynamicPermissionKey.ATTENDANCE_APPROVE.key))
        assertEquals(false, hydrated[StaffRole.COUNSELOR.name]?.get(DynamicPermissionKey.COUNSELING_PRINT_SHARE_PDF.key))
        // Missing counseling keys for Counselor MUST hydrate to true
        assertEquals(true, hydrated[StaffRole.COUNSELOR.name]?.get(DynamicPermissionKey.COUNSELING_MANAGE_PRIVATE_NOTES.key))
    }

    @Test
    fun effectivePermissionsAndUserOverrides_propagateCounselingRightsAcrossAllRolesAndKeepStudentSafe() {
        val settings = SchoolSettings(
            ownerId = "owner_svbp",
            rolePermissionsMatrix = mapOf(
                StaffRole.STAFF.name to mapOf(
                    DynamicPermissionKey.COUNSELING_VIEW_REPORTS.key to true,
                    DynamicPermissionKey.COUNSELING_PTM_TRACKER.key to true
                ),
                StaffRole.BUS_INCHARGE.name to mapOf(
                    DynamicPermissionKey.COUNSELING_VIEW_REPORTS.key to true
                ),
                StaffRole.STUDENT.name to mapOf(
                    DynamicPermissionKey.COUNSELING_MANAGE_PRIVATE_NOTES.key to true,
                    DynamicPermissionKey.COUNSELING_PTM_TRACKER.key to true,
                    DynamicPermissionKey.STUDENT_TAKE_PSYCHOMETRIC_TEST.key to false
                )
            ),
            userPermissionOverrides = mapOf(
                "teacher_mentor_1" to mapOf(
                    DynamicPermissionKey.COUNSELING_CONDUCT_TEST.key to true,
                    DynamicPermissionKey.COUNSELING_PRINT_SHARE_PDF.key to true
                )
            )
        )

        val staffEffective = com.example.data.model.EffectivePermissions.from(settings, StaffRole.STAFF)
        assertTrue(staffEffective.canViewCounselingReports)
        assertTrue(staffEffective.canManagePtmTracker)
        assertFalse(staffEffective.canManagePrivateCounselingNotes)

        val busEffective = com.example.data.model.EffectivePermissions.from(settings, StaffRole.BUS_INCHARGE)
        assertTrue(busEffective.canViewCounselingReports)

        val overriddenTeacher = com.example.data.model.EffectivePermissions.from(
            settings = settings,
            role = StaffRole.TEACHER,
            userUid = "teacher_mentor_1"
        )
        assertTrue(overriddenTeacher.canConductPsychometricTest)
        assertTrue(overriddenTeacher.canPrintShareCounselingPdf)
        assertFalse(overriddenTeacher.canManagePrivateCounselingNotes)

        // Student/Parent MUST NEVER receive private notes or PTM tracker even if toggled,
        // while student.take_psychometric_test respects the Super Admin matrix toggle.
        val studentEffective = com.example.data.model.EffectivePermissions.from(settings, StaffRole.STUDENT)
        assertFalse(studentEffective.canManagePrivateCounselingNotes)
        assertFalse(studentEffective.canManagePtmTracker)
        assertFalse(studentEffective.canStudentTakePsychometricTest)
    }

    @Test
    fun counselorRole_isRegisteredInCentralizedPermissionServiceAndDocumentRbacEngine() {
        val settings = SchoolSettings(ownerId = "owner_svbp")

        val access = com.example.util.CentralizedPermissionService.resolveAccess(
            authUid = "counselor_uid_1",
            effectiveRole = StaffRole.COUNSELOR,
            identity = com.example.util.TeacherIdentitySnapshot(
                authUid = "counselor_uid_1",
                email = "counselor@svbp.edu"
            ),
            dateIso = "2027-01-12",
            classTeacherAssignments = emptyList(),
            delegations = emptyList(),
            subjectMappings = emptyList(),
            permissionGrant = null,
            settings = settings
        )
        assertTrue(access.isApprovedAndActive)
        assertTrue(access.isUnrestrictedSchoolWide)
        assertFalse("Counselor must NOT be blocked as an unassigned teacher", access.isUnassignedTeacher)
        assertFalse("Counselor must NOT mark classroom attendance", access.canMarkAnyClassAttendance)
        assertTrue(access.canAccessStudentManagement)

        val docRole = com.example.util.DocumentRbacRole.resolveForStaff(StaffRole.COUNSELOR)
        assertEquals(com.example.util.DocumentRbacRole.COUNSELOR, docRole)
        val hydratedDocMatrix = com.example.util.DocumentRbacEngine.hydrateMatrix(settings)
        assertTrue(hydratedDocMatrix.containsKey(com.example.util.DocumentRbacRole.COUNSELOR.key))
        assertEquals(true, hydratedDocMatrix[com.example.util.DocumentRbacRole.COUNSELOR.key]?.get("view"))
        assertEquals(false, hydratedDocMatrix[com.example.util.DocumentRbacRole.COUNSELOR.key]?.get("delete"))
    }
}

