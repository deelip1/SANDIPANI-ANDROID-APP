package com.example

import com.example.data.local.entities.toDakshataSubjectConfigs
import com.example.data.local.entities.toDomainModel
import com.example.data.local.entities.toLocalEntity
import com.example.data.local.entities.toLocalSubjectEntities
import com.example.data.local.entities.toRegisteredUserSummary
import com.example.data.local.entities.toStaffProfile
import com.example.data.local.entities.toUserEntity
import com.example.data.model.AppReleaseInfo
import com.example.data.model.AttendanceRecord
import com.example.data.model.StaffRole
import com.example.data.model.Student
import com.example.util.BarcodeGenerator
import com.example.util.MonthlyAttendanceChartHelper
import com.example.util.WeeklyAttendanceSummaryHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class NewFeaturesUnitTest {

    @Test
    fun monthlyAttendanceReport_aggregatesDailyAndOverallStats() {
        val records = listOf(
            AttendanceRecord(
                id = "r1",
                dateIso = "2026-11-02",
                className = "8",
                section = "A",
                totalStudents = 40,
                presentCount = 36,
                absentCount = 3,
                leaveCount = 1
            ),
            AttendanceRecord(
                id = "r2",
                dateIso = "2026-11-02",
                className = "8",
                section = "B",
                totalStudents = 40,
                presentCount = 34,
                absentCount = 6,
                leaveCount = 0
            ),
            AttendanceRecord(
                id = "r3",
                dateIso = "2026-11-05",
                className = "9",
                section = "A",
                totalStudents = 50,
                presentCount = 48,
                absentCount = 2,
                leaveCount = 0
            ),
            // Different month — must be ignored
            AttendanceRecord(
                id = "r_other",
                dateIso = "2026-10-15",
                className = "8",
                section = "A",
                totalStudents = 40,
                presentCount = 10,
                absentCount = 30,
                leaveCount = 0
            )
        )

        val report = MonthlyAttendanceChartHelper.computeMonthlyReport(
            year = 2026,
            monthZeroBased = Calendar.NOVEMBER,
            attendanceRecords = records
        )

        assertTrue(report.hasAnyData)
        assertEquals(30, report.daysInMonth)
        assertEquals(2, report.recordedDaysCount)
        assertEquals(118, report.totalPresentSum)
        assertEquals(11, report.totalAbsentSum)
        assertEquals(1, report.totalLeaveSum)
        // Day 2: (36+34)/80 = 87.5%, Day 5: 48/50 = 96.0%, Overall: 118/130 = 90.769%
        assertEquals(90.77, report.averageAttendancePercent, 0.05)
        assertNotNull(report.bestDay)
        assertEquals(5, report.bestDay?.dayOfMonth)
        assertEquals(96.0, report.bestDay?.attendancePercent ?: 0.0, 0.01)
        assertNotNull(report.lowestDay)
        assertEquals(2, report.lowestDay?.dayOfMonth)
        assertEquals(87.5, report.lowestDay?.attendancePercent ?: 0.0, 0.01)
        assertEquals(2, report.classSummaries.size)
    }

    @Test
    fun monthlyAttendanceReport_handlesEmptyMonthGracefully() {
        val report = MonthlyAttendanceChartHelper.computeMonthlyReport(
            year = 2026,
            monthZeroBased = Calendar.FEBRUARY,
            attendanceRecords = emptyList()
        )
        assertFalse(report.hasAnyData)
        assertEquals(28, report.daysInMonth)
        assertEquals(0, report.recordedDaysCount)
        assertEquals(0.0, report.averageAttendancePercent, 0.001)
        assertNull(report.bestDay)
        assertNull(report.lowestDay)
    }

    @Test
    fun barcodeGenerator_producesDeterministicCode128BWithQuietZones() {
        val student = Student(
            id = "stu_901",
            scholarNo = "2026-412",
            name = "Aarav Sharma",
            className = "8",
            section = "A",
            rollNo = "12"
        )
        val barcodeValue = BarcodeGenerator.buildStudentBarcodeValue(student)
        assertEquals("SVPSV-2026-412", barcodeValue)

        val modules1 = BarcodeGenerator.encodeCode128B(barcodeValue)
        val modules2 = BarcodeGenerator.encodeCode128B(barcodeValue)

        // Quiet zones (10 leading + 10 trailing) + Start(11) + N*11 + Checksum(11) + Stop(13)
        val expectedLength = 20 + (barcodeValue.length + 2) * 11 + 13
        assertEquals(expectedLength, modules1.size)
        assertTrue(modules1.contentEquals(modules2))
        // Leading & trailing quiet zones must be white (false)
        assertTrue((0 until 10).all { !modules1[it] })
        assertTrue((modules1.size - 10 until modules1.size).all { !modules1[it] })
        // Payload must contain both bars and spaces
        assertTrue(modules1.any { it })
        assertTrue(modules1.any { !it })
    }

    @Test
    fun appReleaseInfo_detectsUpdateAndValidatesSafeUrls() {
        val optionalRelease = AppReleaseInfo(
            latestVersionCode = 3,
            latestVersionName = "2.0",
            minSupportedVersionCode = 1,
            forceUpdate = false,
            updateUrl = "https://play.google.com/store/apps/details?id=com.aistudio.sandipanishajapur.mrvkqp"
        )
        assertTrue(optionalRelease.isUpdateAvailable(currentVersionCode = 1))
        assertFalse(optionalRelease.isUpdateAvailable(currentVersionCode = 3))
        assertFalse(optionalRelease.isForceUpdateRequired(currentVersionCode = 1))

        val mandatoryRelease = optionalRelease.copy(minSupportedVersionCode = 2)
        assertTrue(mandatoryRelease.isForceUpdateRequired(currentVersionCode = 1))
        assertFalse(mandatoryRelease.isForceUpdateRequired(currentVersionCode = 2))

        val forcedFlagRelease = optionalRelease.copy(forceUpdate = true)
        assertTrue(forcedFlagRelease.isForceUpdateRequired(currentVersionCode = 2))

        assertTrue(AppReleaseInfo.isValidSafeUpdateUrl(""))
        assertTrue(AppReleaseInfo.isValidSafeUpdateUrl("https://play.google.com/store/apps/details?id=pkg"))
        assertTrue(AppReleaseInfo.isValidSafeUpdateUrl("market://details?id=pkg"))
        assertFalse(AppReleaseInfo.isValidSafeUpdateUrl("http://insecure.example.com/app.apk"))
        assertFalse(AppReleaseInfo.isValidSafeUpdateUrl("file:///sdcard/app.apk"))
        assertFalse(AppReleaseInfo.isValidSafeUpdateUrl("javascript:alert(1)"))
    }

    @Test
    fun staffRole_clampSelfRegisterableRole_blocksPrivilegedEscalation() {
        assertEquals(StaffRole.TEACHER, StaffRole.clampSelfRegisterableRole(StaffRole.TEACHER))
        assertEquals(StaffRole.BUS_INCHARGE, StaffRole.clampSelfRegisterableRole(StaffRole.BUS_INCHARGE))
        assertEquals(StaffRole.DRIVER, StaffRole.clampSelfRegisterableRole(StaffRole.DRIVER))
        assertEquals(StaffRole.CONDUCTOR, StaffRole.clampSelfRegisterableRole(StaffRole.CONDUCTOR))
        assertEquals(StaffRole.STAFF, StaffRole.clampSelfRegisterableRole(StaffRole.STAFF))

        // Privileged roles MUST always clamp back to TEACHER
        assertEquals(StaffRole.TEACHER, StaffRole.clampSelfRegisterableRole(StaffRole.PRINCIPAL))
        assertEquals(StaffRole.TEACHER, StaffRole.clampSelfRegisterableRole(StaffRole.ADMIN))
        assertEquals(StaffRole.TEACHER, StaffRole.clampSelfRegisterableRole(StaffRole.SUPER_ADMIN))
        assertEquals(StaffRole.TEACHER, StaffRole.clampSelfRegisterableRole(StaffRole.VICE_PRINCIPAL))
    }

    @Test
    fun qrAttendanceHelper_encodesQrMatrixAndResolvesMultipleIdCardFormats() {
        val stu1 = Student(
            id = "stu_qr_001",
            scholarNo = "SR-2026-101",
            penNumber = "20012345678",
            samagraId = "123456789",
            name = "Rohan Verma",
            className = "8",
            section = "A",
            rollNo = "5"
        )
        val stu2 = Student(
            id = "stu_qr_002",
            scholarNo = "SR-2026-102",
            name = "Priya Joshi",
            className = "9",
            section = "B",
            rollNo = "14"
        )
        val roster = listOf(stu1, stu2)

        val qrPayload = com.example.util.QrAttendanceHelper.buildStudentQrPayload(stu1)
        assertTrue(qrPayload.startsWith("SVPSV|ID=stu_qr_001"))
        assertTrue(qrPayload.contains("SCH=SR-2026-101"))

        val matrix = com.example.util.QrAttendanceHelper.encodeQrMatrix(qrPayload, minSize = 29)
        assertTrue(matrix.size >= 29)
        assertEquals(matrix.size, matrix[0].size)
        assertTrue(matrix.any { row -> row.any { it } })
        assertTrue(matrix.any { row -> row.any { !it } })

        // 1. Official SVPSV QR payload
        assertEquals(stu1, com.example.util.QrAttendanceHelper.resolveStudentFromQrCode(qrPayload, roster))
        // 2. Existing Code-128B barcode from Student ID card
        val legacyBarcode = BarcodeGenerator.buildStudentBarcodeValue(stu2)
        assertEquals(stu2, com.example.util.QrAttendanceHelper.resolveStudentFromQrCode(legacyBarcode, roster))
        // 3. JSON QR payload
        assertEquals(
            stu2,
            com.example.util.QrAttendanceHelper.resolveStudentFromQrCode("""{"studentId":"stu_qr_002"}""", roster)
        )
        // 4. Raw Scholar No, PEN, Samagra ID, or Document ID
        assertEquals(stu1, com.example.util.QrAttendanceHelper.resolveStudentFromQrCode("SR-2026-101", roster))
        assertEquals(stu1, com.example.util.QrAttendanceHelper.resolveStudentFromQrCode("20012345678", roster))
        assertEquals(stu1, com.example.util.QrAttendanceHelper.resolveStudentFromQrCode("123456789", roster))
        // 5. Unknown QR returns null
        assertNull(com.example.util.QrAttendanceHelper.resolveStudentFromQrCode("SVPSV|ID=nonexistent_999", roster))
    }

    @Test
    fun monthlyAttendancePdfHelper_buildsDayByDayMatrixAndFiltersByClassAndMonth() {
        val stuA1 = Student(
            id = "s1",
            scholarNo = "101",
            rollNo = "2",
            name = "Bhanu Patidar",
            className = "8",
            section = "A"
        )
        val stuA2 = Student(
            id = "s2",
            scholarNo = "102",
            rollNo = "1",
            name = "Ananya Verma",
            className = "8",
            section = "A"
        )
        val stuB1 = Student(
            id = "s3",
            scholarNo = "103",
            rollNo = "1",
            name = "Chirag Malviya",
            className = "9",
            section = "B"
        )

        val records = listOf(
            AttendanceRecord(
                id = "rec_nov_1",
                dateIso = "2026-11-01",
                className = "8",
                section = "A",
                totalStudents = 2,
                presentCount = 1,
                absentCount = 1,
                leaveCount = 0,
                entries = mapOf("s1" to "PRESENT", "s2" to "ABSENT")
            ),
            AttendanceRecord(
                id = "rec_nov_3",
                dateIso = "2026-11-03",
                className = "8",
                section = "A",
                totalStudents = 2,
                presentCount = 1,
                absentCount = 0,
                leaveCount = 1,
                entries = mapOf("s1" to "LEAVE", "s2" to "PRESENT")
            ),
            AttendanceRecord(
                id = "rec_nov_3_cls9",
                dateIso = "2026-11-03",
                className = "9",
                section = "B",
                totalStudents = 1,
                presentCount = 1,
                absentCount = 0,
                leaveCount = 0,
                entries = mapOf("s3" to "PRESENT")
            ),
            // Different month — must NOT leak into November register
            AttendanceRecord(
                id = "rec_oct_28",
                dateIso = "2026-10-28",
                className = "8",
                section = "A",
                totalStudents = 2,
                presentCount = 2,
                absentCount = 0,
                leaveCount = 0,
                entries = mapOf("s1" to "PRESENT", "s2" to "PRESENT")
            )
        )

        // 1. Class 8-A filtered report
        val class8AReport = com.example.util.MonthlyAttendancePdfHelper.buildMonthlyPdfData(
            schoolNameHi = "सरदार वल्लभभाई पटेल संदीपनी विद्यालय, शाजापुर",
            year = 2026,
            monthZeroBased = Calendar.NOVEMBER,
            students = listOf(stuA1, stuA2, stuB1),
            attendanceRecords = records,
            classNameFilter = "8",
            sectionFilter = "A",
            generatedByName = "Principal"
        )

        assertTrue(class8AReport.hasAnyAttendanceData)
        assertEquals(30, class8AReport.daysInMonth)
        assertEquals(2, class8AReport.totalStudentsCount)
        assertEquals(2, class8AReport.recordedDaysCount)
        assertEquals("Monthly_Attendance_2026-11_Class_8_A", class8AReport.fileSlug)
        assertEquals("Class 8 - Section A", class8AReport.scopeLabel)

        // Roll 1 (Ananya) must be sorted before Roll 2 (Bhanu)
        assertEquals("s2", class8AReport.studentRows[0].student.id)
        assertEquals("s1", class8AReport.studentRows[1].student.id)

        val rowS2 = class8AReport.studentRows[0]
        assertEquals(com.example.data.model.AttendanceStatus.ABSENT, rowS2.dayStatuses[1])
        assertEquals(com.example.data.model.AttendanceStatus.PRESENT, rowS2.dayStatuses[3])
        assertNull(rowS2.dayStatuses[28]) // October record excluded
        assertEquals(1, rowS2.presentDays)
        assertEquals(1, rowS2.absentDays)
        assertEquals(0, rowS2.leaveDays)
        assertEquals(50.0, rowS2.attendancePercent, 0.01)

        val rowS1 = class8AReport.studentRows[1]
        assertEquals(com.example.data.model.AttendanceStatus.PRESENT, rowS1.dayStatuses[1])
        assertEquals(com.example.data.model.AttendanceStatus.LEAVE, rowS1.dayStatuses[3])
        assertEquals(1, rowS1.presentDays)
        assertEquals(0, rowS1.absentDays)
        assertEquals(1, rowS1.leaveDays)
        assertEquals(50.0, rowS1.attendancePercent, 0.01)

        // 2. All-classes school report includes both Class 8 and Class 9
        val allClassesReport = com.example.util.MonthlyAttendancePdfHelper.buildMonthlyPdfData(
            schoolNameHi = "सरदार वल्लभभाई पटेल संदीपनी विद्यालय, शाजापुर",
            year = 2026,
            monthZeroBased = Calendar.NOVEMBER,
            students = listOf(stuB1, stuA1, stuA2),
            attendanceRecords = records,
            classNameFilter = null,
            sectionFilter = null
        )
        assertEquals(3, allClassesReport.totalStudentsCount)
        assertEquals("s2", allClassesReport.studentRows[0].student.id) // Class 8-A Roll 1
        assertEquals("s1", allClassesReport.studentRows[1].student.id) // Class 8-A Roll 2
        assertEquals("s3", allClassesReport.studentRows[2].student.id) // Class 9-B Roll 1
        assertEquals(2, allClassesReport.classSummaries.size)
        assertEquals(3, allClassesReport.totalPresentSum)
        assertEquals(1, allClassesReport.totalAbsentSum)
        assertEquals(1, allClassesReport.totalLeaveSum)
    }

    @Test
    fun timetableScheduleHelper_resolvesStudentGradeTeacherSubjectAndLivePeriodStatus() {
        val entries = listOf(
            com.example.data.model.TimetableEntry(
                id = "t1",
                className = "8",
                section = "A",
                dayOfWeek = "MONDAY",
                periodNumber = 1,
                startTime = "08:00",
                endTime = "08:40",
                subjectName = "गणित (Mathematics)",
                teacherUserId = "TCH-1001",
                teacherName = "Ramesh Sharma",
                roomNo = "101"
            ),
            com.example.data.model.TimetableEntry(
                id = "t2",
                className = "8",
                section = "A",
                dayOfWeek = "MONDAY",
                periodNumber = 2,
                startTime = "08:40",
                endTime = "09:20",
                subjectName = "अंग्रेज़ी (English)",
                teacherUserId = "TCH-1002",
                teacherName = "Sunita Verma",
                roomNo = "101"
            ),
            com.example.data.model.TimetableEntry(
                id = "t3",
                className = "9",
                section = "B",
                dayOfWeek = "MONDAY",
                periodNumber = 3,
                startTime = "09:20",
                endTime = "10:00",
                subjectName = "गणित (Mathematics)",
                teacherUserId = "TCH-1001",
                teacherName = "Ramesh Sharma",
                roomNo = "204"
            ),
            com.example.data.model.TimetableEntry(
                id = "t4",
                className = "8",
                section = "A",
                dayOfWeek = "TUESDAY",
                periodNumber = 1,
                startTime = "08:00",
                endTime = "08:40",
                subjectName = "विज्ञान (Science)",
                teacherUserId = "TCH-1003",
                teacherName = "Amit Jain",
                roomNo = "Lab-1"
            )
        )

        // 1. Day resolution & time parser
        val (sunDay, isSun) = com.example.util.TimetableScheduleHelper.resolveTodaySchoolDay(Calendar.SUNDAY)
        assertEquals(com.example.data.model.SchoolDayOfWeek.MONDAY, sunDay)
        assertTrue(isSun)
        assertEquals(8 * 60 + 40, com.example.util.TimetableScheduleHelper.parseTimeToMinutes("08:40"))
        assertEquals(13 * 60 + 15, com.example.util.TimetableScheduleHelper.parseTimeToMinutes("01:15 PM"))

        // 2. Student grade resolution via email match
        val studentRecord = Student(
            id = "stu_tt_1",
            name = "Aarav",
            email = "aarav@school.in",
            className = "8",
            section = "A"
        )
        val assignedGrade = com.example.util.TimetableScheduleHelper.resolveAssignedGradeForUser(
            staffProfile = null,
            registeredUser = null,
            students = listOf(studentRecord),
            userEmail = "aarav@school.in"
        )
        assertNotNull(assignedGrade)
        assertEquals("8-A", assignedGrade?.displayKey)

        // 3. Student MY_SCHEDULE on Monday at 08:15 -> P1 ONGOING, P2 UPCOMING (nextUp)
        val studentWeek = com.example.util.TimetableScheduleHelper.filterEntriesForPerspective(
            entries = entries,
            perspective = com.example.util.TimetableViewPerspective.MY_SCHEDULE,
            effectiveRole = StaffRole.STUDENT,
            selectedClass = "8",
            selectedSection = "A",
            selectedSubject = "",
            teacherIdentity = com.example.util.TeacherIdentitySnapshot(),
            assignedGradeForUser = assignedGrade
        )
        val dayCounts = com.example.util.TimetableScheduleHelper.countWeeklyPeriodsByDay(studentWeek)
        assertEquals(2, dayCounts[com.example.data.model.SchoolDayOfWeek.MONDAY])
        assertEquals(1, dayCounts[com.example.data.model.SchoolDayOfWeek.TUESDAY])

        val mondayStudentSnap = com.example.util.TimetableScheduleHelper.buildDailySchedule(
            filteredWeekEntries = studentWeek,
            selectedDay = com.example.data.model.SchoolDayOfWeek.MONDAY,
            isToday = true,
            isSundayHoliday = false,
            includeEmptyGradePeriods = false,
            nowMinutes = 8 * 60 + 15 // 08:15
        )
        assertEquals(2, mondayStudentSnap.scheduledCount)
        assertEquals(1, mondayStudentSnap.activeSlot?.periodNumber)
        assertEquals(com.example.util.PeriodLiveStatus.ONGOING, mondayStudentSnap.activeSlot?.liveStatus)
        assertEquals(2, mondayStudentSnap.nextSlot?.periodNumber)
        assertTrue(mondayStudentSnap.nextSlot?.isNextUp == true)

        // 4. Teacher MY_SCHEDULE returns only TCH-1001's classes across Grade 8-A and 9-B
        val teacherWeek = com.example.util.TimetableScheduleHelper.filterEntriesForPerspective(
            entries = entries,
            perspective = com.example.util.TimetableViewPerspective.MY_SCHEDULE,
            effectiveRole = StaffRole.TEACHER,
            selectedClass = "",
            selectedSection = "",
            selectedSubject = "",
            teacherIdentity = com.example.util.TeacherIdentitySnapshot(uniqueUserId = "TCH-1001")
        )
        assertEquals(2, teacherWeek.size)
        assertTrue(teacherWeek.all { it.teacherUserId == "TCH-1001" })

        // 5. BY_SUBJECT bilingual matching ("Mathematics" matches "गणित (Mathematics)")
        val mathEntries = com.example.util.TimetableScheduleHelper.filterEntriesForPerspective(
            entries = entries,
            perspective = com.example.util.TimetableViewPerspective.BY_SUBJECT,
            effectiveRole = StaffRole.PRINCIPAL,
            selectedClass = "ALL",
            selectedSection = "ALL",
            selectedSubject = "Mathematics",
            teacherIdentity = com.example.util.TeacherIdentitySnapshot()
        )
        assertEquals(2, mathEntries.size)
    }

    @Test
    fun appPresentationPptxGenerator_buildsTwelveRoleSpecificSlidesAndValidPptxZipArchive() {
        val deckCtx = com.example.util.PresentationDeckContext(
            schoolNameHi = "सरदार वल्लभभाई पटेल संदीपनी विद्यालय, शाजापुर",
            schoolNameEn = "Sardar Vallabhbhai Patel Sandipani Vidyalaya, Shajapur",
            academicSession = "2026-27",
            totalStudents = 420,
            totalClasses = 12,
            totalTeachers = 28,
            totalBusRoutes = 6,
            activeNoticesCount = 4,
            timetableSlotsCount = 96
        )

        val slides = com.example.util.AppPresentationPptxGenerator.buildSlides(deckCtx)
        assertEquals(27, slides.size)
        assertTrue(slides.first().bulletPoints.any { it.contains("420+") && it.contains("12") && it.contains("6") })
        assertTrue(slides.any { it.audienceTag.contains("ADMIN", ignoreCase = true) || it.audienceTag.contains("SCHOOL", ignoreCase = true) })
        assertTrue(slides.any { it.audienceTag.contains("TEACHER", ignoreCase = true) })
        assertTrue(slides.any { it.audienceTag.contains("STUDENT", ignoreCase = true) })
        assertTrue(slides.any { it.audienceTag.contains("PARENT", ignoreCase = true) })

        val pptxBytes = com.example.util.AppPresentationPptxGenerator.buildPptxBytes(slides, deckCtx)
        assertTrue(pptxBytes.size > 5_000)

        val entries = mutableMapOf<String, String>()
        java.util.zip.ZipInputStream(java.io.ByteArrayInputStream(pptxBytes)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                entries[entry.name] = zis.readBytes().toString(Charsets.UTF_8)
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }

        assertTrue(entries.containsKey("[Content_Types].xml"))
        assertTrue(entries.containsKey("ppt/presentation.xml"))
        assertTrue(entries.containsKey("ppt/slideMasters/slideMaster1.xml"))
        assertTrue(entries.containsKey("ppt/slideLayouts/slideLayout1.xml"))
        for (i in 1..27) {
            val slideXml = entries["ppt/slides/slide$i.xml"]
            assertNotNull("Missing slide$i.xml", slideXml)
            assertTrue("Slide $i XML must contain slide root", slideXml!!.contains("<p:sld"))
        }
        assertTrue(entries["ppt/slides/slide1.xml"]!!.contains("420+ Students"))
        assertTrue(entries["ppt/slides/slide1.xml"]!!.contains("Deelip Jaiswal"))
    }

    @Test
    fun studentImportHelper_infersClassFromSheetLabelsAndFiltersClassWiseWithDuplicates() {
        assertEquals("8" to "A", com.example.util.StudentImportHelper.inferClassAndSectionFromLabel("Class 8-A"))
        assertEquals("10" to null, com.example.util.StudentImportHelper.inferClassAndSectionFromLabel("कक्षा 10"))
        assertEquals("Nursery" to null, com.example.util.StudentImportHelper.inferClassAndSectionFromLabel("Nursery"))
        assertEquals("7" to "B", com.example.util.StudentImportHelper.inferClassAndSectionFromLabel("7B"))

        val existing = listOf(
            Student(
                id = "ex_1",
                scholarNo = "SCH-101",
                name = "Aarav Sharma",
                fatherName = "Rajesh Sharma",
                className = "8",
                section = "A"
            )
        )
        val imported = listOf(
            // Duplicate by scholarNo
            Student(
                id = "",
                scholarNo = "SCH-101",
                name = "Aarav Sharma",
                fatherName = "Rajesh Sharma",
                className = "8",
                section = "A",
                mobileNumber = "9876543210",
                busRouteNo = "Bus-1"
            ),
            // New Class 8-A student with Bus
            Student(
                id = "",
                scholarNo = "SCH-102",
                name = "Kavya Patidar",
                fatherName = "Mahesh Patidar",
                className = "8",
                section = "A",
                gender = "FEMALE",
                mobileNumber = "9876500001",
                busRouteNo = "Bus-2"
            ),
            // New Class 9-B student without Bus
            Student(
                id = "",
                scholarNo = "SCH-201",
                name = "Devansh Joshi",
                fatherName = "Suresh Joshi",
                className = "9",
                section = "B",
                gender = "MALE",
                mobileNumber = "",
                busRouteNo = ""
            )
        )

        val classCounts = com.example.util.StudentImportHelper.computeClassCounts(imported)
        assertEquals(listOf("8" to 2, "9" to 1), classCounts)

        val dupIndices = com.example.util.StudentImportHelper.findDuplicateIndices(imported, existing)
        assertEquals(setOf(0), dupIndices)

        val class8NonDupBus = com.example.util.StudentImportHelper.filterImportStudents(
            students = imported,
            existingStudents = existing,
            criteria = com.example.util.StudentImportFilterCriteria(
                selectedClass = "8",
                selectedSection = "A",
                busFilter = com.example.util.ImportBusFilter.BUS_ONLY,
                hideDuplicates = true
            )
        )
        assertEquals(1, class8NonDupBus.size)
        assertEquals("Kavya Patidar", class8NonDupBus.first().student.name)

        val searchClass9 = com.example.util.StudentImportHelper.filterImportStudents(
            students = imported,
            existingStudents = existing,
            criteria = com.example.util.StudentImportFilterCriteria(
                searchQuery = "Devansh",
                hideDuplicates = true
            )
        )
        assertEquals(1, searchClass9.size)
        assertEquals("9", searchClass9.first().student.className)
    }

    @Test
    fun communicationBroadcastHelper_formatsAuthorRoleBadgesForPrincipalAndTeacher() {
        assertEquals(
            "शिक्षक (Teacher)",
            com.example.util.CommunicationBroadcastHelper.formatAuthorRoleBadge("TEACHER")
        )
        assertEquals(
            "प्राचार्य (Principal)",
            com.example.util.CommunicationBroadcastHelper.formatAuthorRoleBadge("PRINCIPAL")
        )
        assertEquals(
            "एडमिन (Admin)",
            com.example.util.CommunicationBroadcastHelper.formatAuthorRoleBadge("ADMIN")
        )
        assertTrue(com.example.util.CommunicationBroadcastHelper.TEACHER_QUICK_TEMPLATES.isNotEmpty())
    }

    @Test
    fun approvalNotificationReconciler_removesOrphanedDeletedTeacherPendingNotificationAndSyncsStaleStatus() {
        val orphanedReenaNotif = com.example.data.model.AppNotification(
            id = "reg_reena_deleted_1",
            ownerId = "principal_1",
            targetAudience = "ADMIN_PRINCIPAL",
            type = com.example.data.model.AppNotificationType.NEW_TEACHER_REGISTRATION.name,
            title = "New Teacher Registration Pending Approval",
            applicantUid = "uid_reena_old",
            applicantName = "Reena Jaiswal",
            applicantEmail = "reenajaiswal96@gmail.com",
            registrationStatus = com.example.data.model.AccountStatus.PENDING_APPROVAL.name,
            createdAtMillis = 1000L
        )
        val staleApprovedNotif = com.example.data.model.AppNotification(
            id = "reg_existing_teacher_2",
            ownerId = "principal_1",
            targetAudience = "ADMIN_PRINCIPAL",
            type = com.example.data.model.AppNotificationType.NEW_TEACHER_REGISTRATION.name,
            title = "New Teacher Registration Pending Approval",
            applicantUid = "uid_amit",
            applicantName = "Amit Sharma",
            applicantEmail = "amit@school.in",
            registrationStatus = com.example.data.model.AccountStatus.PENDING_APPROVAL.name,
            createdAtMillis = 2000L
        )
        val busNotif = com.example.data.model.AppNotification(
            id = "bus_alert_3",
            ownerId = "principal_1",
            targetAudience = "APPROVED_STAFF",
            type = com.example.data.model.AppNotificationType.BUS_ATTENDANCE_ARRIVAL.name,
            title = "Bus 1 Arrival Locked",
            createdAtMillis = 3000L
        )

        val liveAmitReg = com.example.data.model.TeacherRegistration(
            id = "uid_amit",
            authUid = "uid_amit",
            ownerId = "principal_1",
            fullName = "Amit Sharma",
            email = "amit@school.in",
            accountStatus = com.example.data.model.AccountStatus.APPROVED.name
        )

        // 1. Before initial snapshot loads, never prematurely purge from Firestore
        val uninitialized = com.example.util.ApprovalNotificationReconciler.reconcile(
            notifications = listOf(orphanedReenaNotif, staleApprovedNotif, busNotif),
            snapshotState = com.example.util.RegistrationsSnapshotState(
                registrations = emptyList(),
                hasSnapshot = false,
                isServerConfirmed = false
            )
        )
        assertEquals(3, uninitialized.activeNotifications.size)
        assertTrue(uninitialized.orphanedNotificationIds.isEmpty())

        // 2. Once server-confirmed, Reena's orphaned pending notification is stripped & queued for permanent deletion,
        //    Amit's stale PENDING_APPROVAL notification is synced to APPROVED, and Bus alert is preserved.
        val reconciled = com.example.util.ApprovalNotificationReconciler.reconcile(
            notifications = listOf(orphanedReenaNotif, staleApprovedNotif, busNotif),
            snapshotState = com.example.util.RegistrationsSnapshotState(
                registrations = listOf(liveAmitReg),
                hasSnapshot = true,
                isServerConfirmed = true
            )
        )
        assertEquals(2, reconciled.activeNotifications.size)
        assertFalse(reconciled.activeNotifications.any { it.id == "reg_reena_deleted_1" })
        assertEquals(listOf("reg_reena_deleted_1"), reconciled.orphanedNotificationIds)

        val syncedAmit = reconciled.activeNotifications.first { it.id == "reg_existing_teacher_2" }
        assertEquals(com.example.data.model.AccountStatus.APPROVED.name, syncedAmit.registrationStatus)
        assertEquals(
            listOf("reg_existing_teacher_2" to com.example.data.model.AccountStatus.APPROVED),
            reconciled.staleStatusUpdates
        )
        assertTrue(reconciled.activeNotifications.any { it.id == "bus_alert_3" })

        // 3. Even when 0 registrations remain in Firestore, server-confirmed snapshot purges orphans
        val emptySchoolReconciled = com.example.util.ApprovalNotificationReconciler.reconcile(
            notifications = listOf(orphanedReenaNotif),
            snapshotState = com.example.util.RegistrationsSnapshotState(
                registrations = emptyList(),
                hasSnapshot = true,
                isServerConfirmed = true
            )
        )
        assertTrue(emptySchoolReconciled.activeNotifications.isEmpty())
        assertEquals(listOf("reg_reena_deleted_1"), emptySchoolReconciled.orphanedNotificationIds)

        // 4. Case-insensitive email & UID matching for repository deletion cleanup
        assertTrue(
            com.example.util.ApprovalNotificationReconciler.matchesApplicant(
                applicantUid = "other_uid",
                targetUid = "",
                applicantEmail = "ReenaJaiswal96@GMAIL.com",
                matchUids = setOf("uid_different"),
                matchEmailLower = "reenajaiswal96@gmail.com"
            )
        )
        assertFalse(
            com.example.util.ApprovalNotificationReconciler.matchesApplicant(
                applicantUid = "uid_other",
                targetUid = "",
                applicantEmail = "someoneelse@gmail.com",
                matchUids = setOf("uid_reena"),
                matchEmailLower = "reenajaiswal96@gmail.com"
            )
        )
    }

    @Test
    fun dakshataEngine_validatesMarksParsesBulkCompilesResultsAndDetectsRemedial() {
        val engine = com.example.util.DakshataCalculationEngine
        val config = com.example.data.model.DakshataExamConfig(
            academicSession = "2026-27",
            enforcePassFail = true,
            enableClassRank = true,
            remedialThresholdPercent = 40.0
        )

        // 1. Mark validation (numeric, AB, EX, over-max, negative)
        val okNum = engine.parseAndValidateMarkInput("18.5", maxMarks = 20.0)
        assertTrue(okNum.isValid)
        assertEquals(com.example.data.model.MarkEntryStatus.PRESENT, okNum.cell.status)
        assertEquals(18.5, okNum.cell.marks ?: 0.0, 0.01)

        val okAb = engine.parseAndValidateMarkInput("AB", maxMarks = 20.0)
        assertTrue(okAb.isValid)
        assertEquals(com.example.data.model.MarkEntryStatus.AB, okAb.cell.status)

        val okEx = engine.parseAndValidateMarkInput("EX", maxMarks = 20.0)
        assertTrue(okEx.isValid)
        assertEquals(com.example.data.model.MarkEntryStatus.EX, okEx.cell.status)

        assertFalse(engine.parseAndValidateMarkInput("25", maxMarks = 20.0).isValid)
        assertFalse(engine.parseAndValidateMarkInput("-2", maxMarks = 20.0, allowNegativeMarks = false).isValid)

        // 2. Quick Entry & Bulk Paste parser
        val s1 = com.example.data.model.Student(id = "s1", rollNo = "1", name = "Aarav", className = "5", section = "A")
        val s2 = com.example.data.model.Student(id = "s2", rollNo = "2", name = "Meera", className = "5", section = "A")
        val s3 = com.example.data.model.Student(id = "s3", rollNo = "3", name = "Rohan", className = "5", section = "A")
        val students = listOf(s1, s2, s3)

        val pasteRes = engine.parseBulkOrQuickMarksText(
            rawText = "Student 1 – 18\nStudent 2 – 6\nStudent 3 – EX",
            orderedStudents = students,
            maxMarks = 20.0
        )
        assertEquals(3, pasteRes.matchedCount)
        assertEquals(18.0, pasteRes.parsedCellsByStudentId["s1"]?.marks ?: 0.0, 0.01)
        assertEquals(com.example.data.model.MarkEntryStatus.EX, pasteRes.parsedCellsByStudentId["s3"]?.status)

        // 3. Class compilation & exempt denominator exclusion + class rank
        val mathSheet = com.example.data.model.DakshataMarksSheet(
            id = "ms_1",
            examId = "ut1",
            examName = "Unit Test 1",
            className = "5",
            section = "A",
            subjectName = "Mathematics",
            maxMarks = 20.0,
            passingMarks = 7.0,
            entries = mapOf(
                "s1" to com.example.data.model.StudentMarkCell(com.example.data.model.MarkEntryStatus.PRESENT, 18.0).toFirestoreMap(),
                "s2" to com.example.data.model.StudentMarkCell(com.example.data.model.MarkEntryStatus.PRESENT, 6.0).toFirestoreMap(),
                "s3" to com.example.data.model.StudentMarkCell(com.example.data.model.MarkEntryStatus.EX, null).toFirestoreMap()
            )
        )
        val hindiSheet = com.example.data.model.DakshataMarksSheet(
            id = "ms_2",
            examId = "ut1",
            examName = "Unit Test 1",
            className = "5",
            section = "A",
            subjectName = "Hindi",
            maxMarks = 20.0,
            passingMarks = 7.0,
            entries = mapOf(
                "s1" to com.example.data.model.StudentMarkCell(com.example.data.model.MarkEntryStatus.PRESENT, 19.0).toFirestoreMap(),
                "s2" to com.example.data.model.StudentMarkCell(com.example.data.model.MarkEntryStatus.PRESENT, 14.0).toFirestoreMap(),
                "s3" to com.example.data.model.StudentMarkCell(com.example.data.model.MarkEntryStatus.PRESENT, 16.0).toFirestoreMap()
            )
        )
        val compiled = engine.compileClassResults(
            className = "5",
            section = "A",
            examName = "Unit Test 1",
            students = students,
            sheets = listOf(mathSheet, hindiSheet),
            competencyRecords = emptyList(),
            config = config
        )
        val s1Res = compiled.studentResults.first { it.student.id == "s1" }
        val s3Res = compiled.studentResults.first { it.student.id == "s3" }
        assertEquals(92.5, s1Res.overallPercent, 0.1)
        assertEquals("A+", s1Res.overallGrade)
        assertEquals(1, s1Res.classRank)
        // s3 was EX in Math -> denominator must exclude Math (only Hindi max=20 -> 16/20 = 80%)
        assertEquals(20.0, s3Res.totalMax, 0.01)
        assertEquals(80.0, s3Res.overallPercent, 0.1)

        // 4. Competency dashboard anti-double-counting (latest assessment wins)
        val oldComp = com.example.data.model.DakshataCompetencyRecord(
            id = "r1", studentId = "s2", studentName = "Meera", className = "5", section = "A",
            subjectName = "Mathematics", competencyId = "def_ma_1", competencyTitle = "Number recognition",
            level = 1, assessedAtMillis = 1000L
        )
        val improvedComp = oldComp.copy(id = "r2", level = 3, assessedAtMillis = 2000L)
        val compStats = engine.computeCompetencyDashboard(
            records = listOf(oldComp, improvedComp),
            competencies = com.example.data.model.DakshataDefaults.defaultCompetencyBank(),
            students = students
        )
        assertEquals(1, compStats.uniqueAssessedSlots)
        assertEquals(1, compStats.level3ProficientCount)
        assertEquals(0, compStats.level1BeginningCount)
        assertEquals(100.0, compStats.achievedPercent, 0.01)

        // 5. Auto-remedial detection picks up s2 (6/20 = 30% < 40% in Mathematics)
        val remedial = engine.detectRemedialCandidates(students, listOf(mathSheet, hindiSheet), emptyList(), config)
        assertTrue(remedial.any { it.student.id == "s2" && it.subjectName == "Mathematics" })
        assertFalse(remedial.any { it.student.id == "s1" })
    }

    @Test
    fun staffImportHelper_parsesCsvAutoMapsNormalizesRolesAndDetectsDuplicates() {
        val helper = com.example.util.StaffImportHelper
        val csv = """
            Full Name,Role,Email,Mobile Number,Designation,Assigned Class,Assigned Section,Bus Route No
            Ramesh Sharma,Teacher,ramesh@school.in,9826011122,Class Teacher,Class 5,a,
            Mahesh Patel,Driver,mahesh@school.in,9826033344,Bus Driver,,,Route 1
            Duplicate Teacher,शिक्षक,existing@school.in,9826099999,TGT,6,B,
        """.trimIndent()

        val raw = helper.parsePastedStaffText(csv).getOrThrow()
        assertEquals(3, raw.dataRows.size)
        assertEquals(com.example.util.StaffImportField.FULL_NAME, raw.autoMapping[0])
        assertEquals(com.example.util.StaffImportField.ROLE, raw.autoMapping[1])
        assertEquals(com.example.util.StaffImportField.EMAIL, raw.autoMapping[2])

        val existing = listOf(
            com.example.data.model.RegisteredUser(
                id = "TCH-1001",
                userId = "TCH-1001",
                email = "existing@school.in",
                fullName = "Existing Staff"
            )
        )
        val parsed = helper.buildStaffCandidates(raw, raw.autoMapping, existing)
        assertEquals(3, parsed.candidates.size)

        val ramesh = parsed.candidates[0]
        assertEquals(com.example.data.model.StaffRole.TEACHER, ramesh.role)
        assertEquals("5", ramesh.assignedClass)
        assertEquals("A", ramesh.assignedSection)
        assertFalse(ramesh.isDuplicate)
        assertTrue(ramesh.userId.startsWith("TCH-"))

        val mahesh = parsed.candidates[1]
        assertEquals(com.example.data.model.StaffRole.DRIVER, mahesh.role)
        assertEquals("Route 1", mahesh.busRouteNo)
        assertTrue(mahesh.userId.startsWith("DRV-"))

        val dup = parsed.candidates[2]
        assertTrue(dup.isDuplicate)
    }

    @Test
    fun staffRecordImportHelper_parsesDirectoryRowsMapsHeadersNormalizesSubjectsAndSkipsDuplicates() {
        val helper = com.example.util.StaffRecordImportHelper
        val csv = """
            Employee Code,Full Name,Gender,Staff Category,Role,Designation,Experience Years,Is Class Teacher,Assigned Class,Section,Assigned Subjects,Bus Route No,Mobile Number,Email
            TCH-1010,सुनीता वर्मा,Female,Teaching,Teacher,माध्यमिक शिक्षक,8,YES,Class 6,a,"Mathematics, Science", ,9826012345,sunita@school.edu
            ,रमेश मालवीय,Male,Transport,Driver,स्कूल बस चालक,12,NO,,,,R-02,9826055566,
            TCH-1001,Duplicate Code Teacher,Male,Teaching,Teacher,TGT,5,NO,7,B,Hindi,,9826099881,dup@school.edu
        """.trimIndent()

        val raw = helper.parsePastedText(csv).getOrThrow()
        assertEquals(3, raw.dataRows.size)
        assertEquals(com.example.util.StaffRecordColumnField.EMPLOYEE_CODE, raw.autoMapping[0])
        assertEquals(com.example.util.StaffRecordColumnField.FULL_NAME, raw.autoMapping[1])
        assertEquals(com.example.util.StaffRecordColumnField.ASSIGNED_SUBJECTS, raw.autoMapping[10])

        val existing = listOf(
            com.example.data.model.StaffRecord(
                id = "stf_existing",
                employeeCode = "TCH-1001",
                fullName = "Existing Teacher",
                mobileNumber = "9826000001"
            )
        )
        val preview = helper.buildPreview(raw, raw.autoMapping, existing)
        assertEquals(3, preview.rows.size)

        val sunita = preview.rows[0]
        assertFalse(sunita.isDuplicate)
        assertEquals("TCH-1010", sunita.record.employeeCode)
        assertEquals(com.example.data.model.StaffCategory.TEACHING, sunita.record.staffCategoryEnum)
        assertEquals(8, sunita.record.experienceYears)
        assertTrue(sunita.record.isClassTeacher)
        assertEquals("6", sunita.record.assignedClass)
        assertEquals("A", sunita.record.assignedSection)
        assertEquals(listOf("Mathematics", "Science"), sunita.record.assignedSubjects)

        val ramesh = preview.rows[1]
        assertFalse(ramesh.isDuplicate)
        assertTrue(ramesh.record.employeeCode.startsWith("TRN-"))
        assertEquals(com.example.data.model.StaffCategory.TRANSPORT, ramesh.record.staffCategoryEnum)
        assertEquals(com.example.data.model.StaffRole.DRIVER, ramesh.record.staffRoleEnum)
        assertEquals("R-02", ramesh.record.busRouteNo)

        val dup = preview.rows[2]
        assertTrue(dup.isDuplicate)

        val templateCsv = helper.buildStaffRecordTemplateCsv()
        assertTrue(templateCsv.contains("Employee Code,Full Name"))
        assertTrue(templateCsv.contains("TCH-1001"))
    }

    @Test
    fun allAndroidViewModelSubclasses_exposePublicApplicationConstructor_preventStartupCrash() {
        val dakshataCtor = com.example.ui.viewmodel.DakshataViewModel::class.java
            .getConstructor(android.app.Application::class.java)
        val staffCtor = com.example.ui.viewmodel.StaffManagementViewModel::class.java
            .getConstructor(android.app.Application::class.java)
        val advCtor = com.example.ui.viewmodel.AdvancedAttendanceViewModel::class.java
            .getConstructor(android.app.Application::class.java)
        assertTrue(dakshataCtor != null && staffCtor != null && advCtor != null)
    }

    @Test
    fun roomLocalEntities_roundTripStudentTeacherAndSubjectMappingsForOfflineFirstCache() {
        // 1. Student <-> StudentEntity round-trip
        val domainStudent = Student(
            id = "stu_room_101",
            ownerId = "owner_sandipani",
            scholarNo = "SCH-2026-101",
            rollNo = "12",
            name = "Aarav Sharma",
            fatherName = "Rajesh Sharma",
            motherName = "Kavita Sharma",
            dateOfBirth = "15-08-2015",
            gender = com.example.data.model.StudentGender.MALE.name,
            category = com.example.data.model.StudentCategory.GEN.name,
            className = "5",
            section = "A",
            mobileNumber = "9826012345",
            villageName = "Shajapur"
        )
        val studentEntity = domainStudent.toLocalEntity(
            academicSession = "2026-27",
            studentStatus = "ACTIVE",
            syncPending = true
        )
        assertEquals("stu_room_101", studentEntity.id)
        assertEquals("2026-27", studentEntity.academicSession)
        assertTrue(studentEntity.syncPending)
        val restoredStudent = studentEntity.toDomainModel()
        assertEquals(domainStudent.id, restoredStudent.id)
        assertEquals(domainStudent.scholarNo, restoredStudent.scholarNo)
        assertEquals(domainStudent.rollNo, restoredStudent.rollNo)
        assertEquals(domainStudent.name, restoredStudent.name)
        assertEquals(domainStudent.className, restoredStudent.className)
        assertEquals(domainStudent.section, restoredStudent.section)
        assertEquals(domainStudent.mobileNumber, restoredStudent.mobileNumber)

        // 2. StaffRecord <-> TeacherEntity round-trip + TypeConverter check
        val domainTeacher = com.example.data.model.StaffRecord(
            id = "tch_room_1",
            ownerId = "owner_sandipani",
            employeeCode = "TCH-1005",
            fullName = "Sunita Verma",
            role = StaffRole.TEACHER.name,
            designation = "Madhyamik Shikshak",
            isClassTeacher = true,
            assignedClass = "6",
            assignedSection = "B",
            assignedSubjects = listOf("Mathematics", "Science"),
            mobileNumber = "9826099988"
        )
        val teacherEntity = domainTeacher.toLocalEntity(syncPending = false)
        assertEquals("TCH-1005", teacherEntity.employeeCode)
        assertEquals(listOf("Mathematics", "Science"), teacherEntity.assignedSubjects)
        val restoredTeacher = teacherEntity.toDomainModel()
        assertEquals(domainTeacher.fullName, restoredTeacher.fullName)
        assertEquals(domainTeacher.assignedSubjects, restoredTeacher.assignedSubjects)
        assertTrue(restoredTeacher.isClassTeacher)

        val converters = com.example.data.local.SchoolLocalTypeConverters()
        val encodedSubjects = converters.fromStringList(listOf("Hindi", "Mathematics", "EVS"))
        assertEquals(listOf("Hindi", "Mathematics", "EVS"), converters.toStringList(encodedSubjects))
        assertEquals(emptyList<String>(), converters.toStringList(""))

        // 3. DakshataExamConfig -> SubjectEntity class expansion & grouping round-trip
        val defaultConfig = com.example.data.model.DakshataExamConfig(
            id = "cfg_2026",
            ownerId = "owner_sandipani",
            academicSession = "2026-27"
        )
        val subjectEntities = defaultConfig.toLocalSubjectEntities()
        assertTrue(subjectEntities.isNotEmpty())
        val class1Subjects = subjectEntities.filter { it.className == "1" }.map { it.subjectName }
        val class8Subjects = subjectEntities.filter { it.className == "8" }.map { it.subjectName }
        assertTrue("Environmental Studies (EVS)" in class1Subjects)
        assertFalse("Science" in class1Subjects)
        assertTrue("Science" in class8Subjects)
        assertTrue("Sanskrit" in class8Subjects)
        assertEquals(subjectEntities.size, subjectEntities.map { it.id }.distinct().size)

        val regrouped = subjectEntities.toDakshataSubjectConfigs()
        assertEquals(defaultConfig.resolvedSubjects.size, regrouped.size)
        val mathConfig = regrouped.first { it.name == "Mathematics" }
        assertEquals(listOf("1", "2", "3", "4", "5", "6", "7", "8"), mathConfig.applicableClasses)
    }

    @Test
    fun offlineAutoSync_mergesPendingLocalRecordsAndBuildsBilingualNotificationSummary() {
        // 1. Offline temporary IDs are reliably detected
        val tempStudentId = com.example.util.newOfflineStudentId()
        val tempTeacherId = com.example.util.newOfflineTeacherId()
        assertTrue(com.example.util.isOfflineTempId(tempStudentId))
        assertTrue(com.example.util.isOfflineTempId(tempTeacherId))
        assertFalse(com.example.util.isOfflineTempId("stu_cloud_12345"))
        assertTrue(com.example.util.isLikelyOfflineError(java.net.UnknownHostException("offline")))

        // 2. Pending offline student edits override cloud & new offline students appear immediately without duplicates
        val cloudStudents = listOf(
            Student(id = "stu_1", name = "Old Name", className = "5", section = "A", rollNo = "1"),
            Student(id = "stu_2", name = "Meera", className = "5", section = "A", rollNo = "2")
        )
        val pendingLocalStudents = listOf(
            Student(id = "stu_1", name = "Updated Offline Name", className = "5", section = "A", rollNo = "1")
                .toLocalEntity(syncPending = true),
            Student(id = tempStudentId, name = "New Offline Student", className = "5", section = "A", rollNo = "3")
                .toLocalEntity(syncPending = true)
        )
        val mergedStudents = com.example.util.mergeCloudAndPendingOfflineStudents(cloudStudents, pendingLocalStudents)
        assertEquals(3, mergedStudents.size)
        assertEquals("Updated Offline Name", mergedStudents.first { it.id == "stu_1" }.name)
        assertEquals("New Offline Student", mergedStudents.first { it.id == tempStudentId }.name)

        // 3. Pending offline teacher edits override cloud & new offline teachers appear immediately
        val cloudTeachers = listOf(
            com.example.data.model.StaffRecord(id = "tch_1", employeeCode = "TCH-01", fullName = "Anil Verma")
        )
        val pendingTeachers = listOf(
            com.example.data.model.StaffRecord(id = "tch_1", employeeCode = "TCH-01", fullName = "Anil Kumar Verma")
                .toLocalEntity(syncPending = true),
            com.example.data.model.StaffRecord(id = tempTeacherId, employeeCode = "TCH-99", fullName = "Priya Joshi")
                .toLocalEntity(syncPending = true)
        )
        val mergedTeachers = com.example.util.mergeCloudAndPendingOfflineTeachers(cloudTeachers, pendingTeachers)
        assertEquals(2, mergedTeachers.size)
        assertEquals("Anil Kumar Verma", mergedTeachers.first { it.id == "tch_1" }.fullName)
        assertEquals("Priya Joshi", mergedTeachers.first { it.id == tempTeacherId }.fullName)

        // 4. Bilingual notification summary accurately reflects synced counts and partial failure
        val fullSuccess = com.example.util.OfflineSyncResult(
            studentsSynced = 2,
            teachersSynced = 1,
            subjectsSynced = 1,
            failedCount = 0
        )
        assertEquals(4, fullSuccess.totalSynced)
        assertTrue(fullSuccess.hasAnySynced)
        val fullMsg = fullSuccess.buildBilingualSummaryMessage()
        assertTrue(fullMsg.contains("2 विद्यार्थी"))
        assertTrue(fullMsg.contains("1 शिक्षक/स्टाफ"))
        assertTrue(fullMsg.contains("2 students"))
        assertTrue(fullMsg.contains("1 teacher"))

        val partial = com.example.util.OfflineSyncResult(studentsSynced = 1, failedCount = 2)
        val partialMsg = partial.buildBilingualSummaryMessage()
        assertTrue(partialMsg.contains("आंशिक सिंक पूर्ण"))
        assertTrue(partialMsg.contains("2 pending"))
    }

    @Test
    fun bundledTeacherStaffProvisioner_parsesAll97UploadedTeachersWithStrongPasswordsAndEmails() {
        val assetFile = listOf(
            java.io.File("src/main/assets/sandipani_staff_import.csv"),
            java.io.File("app/src/main/assets/sandipani_staff_import.csv")
        ).first { it.exists() }

        val items = com.example.util.BundledTeacherStaffProvisioner.parseTeacherCsvText(
            assetFile.readText(Charsets.UTF_8)
        )
        assertEquals(97, items.size)

        // Verify first row and strong unique initial password + login candidate
        val first = items.first()
        assertEquals("TR11288868", first.employeeCode)
        assertEquals("NIKITA SHARMA", first.fullName)
        assertEquals("ns7869107415@gmail.com", first.email)
        assertEquals("Sandipani@8868", first.initialPassword)
        assertEquals(com.example.data.model.StaffRole.TEACHER, first.role)

        // Every teacher's initial password must pass STRONG validation
        items.forEach { item ->
            assertTrue("Empty employeeCode", item.employeeCode.isNotBlank())
            assertTrue("Empty fullName", item.fullName.isNotBlank())
            val strength = com.example.util.PasswordSecurityHelper.validatePasswordStrength(item.initialPassword)
            assertTrue("Weak password for ${item.employeeCode}", strength.isValid)
            assertEquals(com.example.util.PasswordStrengthLevel.STRONG, strength.level)
        }

        // Verify the 2 domain typos in the uploaded CSV are flagged with Gmail fixes
        val rajesh = items.first { it.employeeCode == "TP68982636" }
        assertEquals("raj123patidar@gmai.com", rajesh.email)
        assertEquals("raj123patidar@gmail.com", rajesh.suggestedEmailFix)
        assertEquals("raj123patidar@gmail.com", rajesh.resolvedRecipientEmail(useSuggestedFix = true))

        val harshika = items.first { it.employeeCode == "TR09134043" }
        assertEquals("harshikamalviya2000@gmaiol.com", harshika.email)
        assertEquals("harshikamalviya2000@gmail.com", harshika.suggestedEmailFix)

        // Verify bilingual registration email subject & body contain User ID, Email & Password
        val subject = com.example.util.BundledTeacherStaffProvisioner.buildTeacherRegistrationEmailSubject(first)
        val body = com.example.util.BundledTeacherStaffProvisioner.buildTeacherRegistrationEmailBody(first)
        assertTrue(subject.contains("TR11288868"))
        assertTrue(body.contains("NIKITA SHARMA"))
        assertTrue(body.contains("TR11288868"))
        assertTrue(body.contains("Sandipani@8868"))
        assertTrue(body.contains("ns7869107415@gmail.com"))
    }

    @Test
    fun userEntity_mapsStaffProfileRegisteredUserAndAuthStatesAndIntegratesWithAppDatabase() {
        val profile = com.example.data.model.StaffProfile(
            id = "uid_teacher_42",
            userId = "uid_teacher_42",
            ownerId = "owner_sandipani",
            staffUniqueId = "TR11288868",
            displayName = "NIKITA SHARMA",
            email = "ns7869107415@gmail.com",
            role = com.example.data.model.StaffRole.TEACHER.name,
            designation = "Samvida Shikshak - 2",
            assignedClass = "8",
            assignedSection = "A",
            assignedClasses = listOf("7", "8"),
            assignedSections = listOf("A"),
            assignedSubjects = listOf("English"),
            accountStatus = com.example.data.model.AccountStatus.APPROVED.name
        )

        val userEntity = profile.toUserEntity(
            authState = com.example.data.local.entities.LocalAuthState.AUTHENTICATED,
            authProvider = "GOOGLE",
            isActiveSession = true,
            lastLoginAtMillis = 1_700_000_000_000L
        )
        assertEquals("uid_teacher_42", userEntity.id)
        assertEquals("TR11288868", userEntity.staffUniqueId)
        assertEquals(com.example.data.local.entities.LocalAuthState.AUTHENTICATED, userEntity.authStateEnum)
        assertEquals(com.example.data.model.StaffRole.TEACHER, userEntity.staffRoleEnum)
        assertTrue(userEntity.isActiveSession)
        assertTrue(userEntity.isAccountActive)

        val restoredProfile = userEntity.toStaffProfile()
        assertEquals(profile.displayName, restoredProfile.displayName)
        assertEquals(profile.assignedSubjects, restoredProfile.assignedSubjects)
        assertEquals(profile.assignedClasses, restoredProfile.assignedClasses)

        val regUser = com.example.data.model.RegisteredUser(
            id = "TP36616868",
            userId = "TP36616868",
            ownerId = "owner_sandipani",
            fullName = "VIJAY KUMAR",
            email = "vijaypatel47749@gmail.com",
            role = com.example.data.model.StaffRole.TEACHER.name,
            designation = "Teacher",
            active = true
        )
        val regEntity = regUser.toUserEntity(
            authState = com.example.data.local.entities.LocalAuthState.AUTHENTICATED,
            isActiveSession = true
        )
        assertEquals("TP36616868", regEntity.staffUniqueId)
        assertEquals("CREDENTIALS", regEntity.authProvider)
        assertEquals("VIJAY KUMAR", regEntity.toRegisteredUserSummary().fullName)

        // Verify LocalAuthState derivation from AccountStatus
        assertEquals(
            com.example.data.local.entities.LocalAuthState.PENDING_APPROVAL,
            com.example.data.local.entities.LocalAuthState.fromAccountStatus(
                com.example.data.model.AccountStatus.PENDING_APPROVAL,
                isSignedIn = true
            )
        )
        assertEquals(
            com.example.data.local.entities.LocalAuthState.SIGNED_OUT,
            com.example.data.local.entities.LocalAuthState.fromAccountStatus(
                com.example.data.model.AccountStatus.APPROVED,
                isSignedIn = false
            )
        )

        // Verify AppDatabase exposes userDao() and MIGRATION_1_2
        val userDaoMethod = com.example.data.local.AppDatabase::class.java.getMethod("userDao")
        assertEquals(com.example.data.local.dao.UserDao::class.java, userDaoMethod.returnType)
        assertEquals(1, com.example.data.local.AppDatabase.MIGRATION_1_2.startVersion)
        assertEquals(2, com.example.data.local.AppDatabase.MIGRATION_1_2.endVersion)
    }

    @Test
    fun weeklyAttendanceSummaryHelper_aggregatesLast7DaysAccurately() {
        val records = listOf(
            AttendanceRecord(
                id = "w1",
                dateIso = "2026-11-30",
                className = "9",
                section = "A",
                totalStudents = 100,
                presentCount = 90,
                absentCount = 8,
                leaveCount = 2
            ),
            AttendanceRecord(
                id = "w2",
                dateIso = "2026-11-30",
                className = "8",
                section = "A",
                totalStudents = 50,
                presentCount = 45,
                absentCount = 5,
                leaveCount = 0
            ),
            AttendanceRecord(
                id = "w3",
                dateIso = "2026-11-28",
                className = "9",
                section = "A",
                totalStudents = 100,
                presentCount = 80,
                absentCount = 20,
                leaveCount = 0
            ),
            // Outside 7-day window (2026-11-24..2026-11-30) -> must be excluded
            AttendanceRecord(
                id = "w_old",
                dateIso = "2026-11-20",
                className = "9",
                section = "A",
                totalStudents = 100,
                presentCount = 10,
                absentCount = 90,
                leaveCount = 0
            )
        )

        val summary = WeeklyAttendanceSummaryHelper.buildLast7DaysSummary(
            attendanceRecords = records,
            students = emptyList(),
            anchorDateIso = "2026-11-30"
        )

        assertEquals(7, summary.days.size)
        assertEquals("2026-11-24", summary.startDateIso)
        assertEquals("2026-11-30", summary.endDateIso)
        assertEquals(2, summary.markedDaysCount)
        assertTrue(summary.hasAnyData)
        assertEquals(215, summary.totalPresent)
        assertEquals(33, summary.totalAbsent)
        assertEquals(2, summary.totalLeave)
        // Average of 90.0% (135/150 on Nov 30) and 80.0% (80/100 on Nov 28) = 85.0%
        assertEquals(85.0f, summary.averageAttendancePercent, 0.1f)
        assertEquals("2026-11-30", summary.peakDay?.dateIso)
        assertEquals(135, summary.peakDay?.presentCount)
    }

    @Test
    fun staffRecordDeduplicator_collapsesSixDuplicateCopiesPerTeacherAndPicksCanonicalWinner() {
        val owner = "principal_uid_shajapur"
        val canonicalId1 = com.example.data.repository.StaffRecordDeduplicator.canonicalDocId(owner, "TR53149861")
        val canonicalId1Lower = com.example.data.repository.StaffRecordDeduplicator.canonicalDocId(owner, " tr53149861 ")
        assertEquals(canonicalId1, canonicalId1Lower)
        assertTrue(canonicalId1.matches(Regex("^[a-zA-Z0-9_-]{1,128}$")))

        // Simulate 6x duplicates for Abdul Rajjak Khan & Reena Jaiswal (same bug as 97 * 6 = 582)
        val rawDuplicates = buildList {
            repeat(5) { idx ->
                add(
                    com.example.data.model.StaffRecord(
                        id = "stf_random_dup_abdul_$idx",
                        ownerId = owner,
                        employeeCode = "TR53149861",
                        fullName = "ABDUL RAJJAK KHAN",
                        email = "abdul@gmail.com"
                    )
                )
            }
            // Richest canonical copy with class teacher assignment
            add(
                com.example.data.model.StaffRecord(
                    id = canonicalId1,
                    ownerId = owner,
                    employeeCode = "TR53149861",
                    fullName = "ABDUL RAJJAK KHAN",
                    email = "abdul@gmail.com",
                    isClassTeacher = true,
                    assignedClass = "10",
                    assignedSection = "A"
                )
            )
            repeat(6) { idx ->
                add(
                    com.example.data.model.StaffRecord(
                        id = "stf_random_dup_reena_$idx",
                        ownerId = owner,
                        employeeCode = "TP11223344",
                        fullName = "REENA JAISWAL",
                        email = "reena@gmail.com"
                    )
                )
            }
        }

        val unique = com.example.data.repository.StaffRecordDeduplicator.deduplicate(rawDuplicates)
        assertEquals(2, unique.size)
        val abdul = unique.first { it.employeeCode == "TR53149861" }
        assertEquals(canonicalId1, abdul.id)
        assertTrue(abdul.isClassTeacher)

        val duplicateIds = com.example.data.repository.StaffRecordDeduplicator.findDuplicateDocIds(rawDuplicates)
        assertEquals(10, duplicateIds.size)
        assertTrue(canonicalId1 !in duplicateIds)
    }

    @Test
    fun principalPdfReportGenerator_buildsCleanPdfFilenames() {
        val student = Student(
            id = "stu_9a_1",
            name = "Aaryan Jaiswal",
            className = "9",
            section = "A"
        )
        val stuFile = com.example.util.PrincipalPdfReportGenerator.buildStudentReportFileName(student, "30-11-2026")
        assertEquals("Student_Report_Aaryan_Jaiswal_C9_A_30-11-2026.pdf", stuFile)

        val weeklyFile = com.example.util.PrincipalPdfReportGenerator.buildWeeklyAttendanceFileName("2026-11-30")
        assertEquals("Weekly_Attendance_Report_2026-11-30.pdf", weeklyFile)
    }

    @Test
    fun teacherPeriodAccess_grantsViewToAssignedPeriodsAndEditOnlyToClassTeacher() {
        val teacherIdentity = com.example.util.TeacherIdentitySnapshot(
            uniqueUserId = "TR53149861",
            authUid = "uid_teacher_abdul",
            email = "abdul@school.in"
        )
        val classTeacherAssignments = listOf(
            com.example.data.model.ClassTeacherAssignment(
                id = "cta_8a",
                className = "8",
                section = "A",
                teacherUserId = "TR53149861",
                teacherAuthUid = "uid_teacher_abdul",
                teacherEmail = "abdul@school.in",
                active = true
            )
        )
        val timetableEntries = listOf(
            com.example.data.model.TimetableEntry(
                id = "tt_9b_p2",
                className = "9",
                section = "B",
                periodNumber = 2,
                subjectName = "Mathematics",
                teacherUserId = "TR53149861",
                teacherName = "ABDUL RAJJAK KHAN"
            ),
            com.example.data.model.TimetableEntry(
                id = "tt_10a_p4",
                className = "10",
                section = "A",
                periodNumber = 4,
                subjectName = "Mathematics",
                teacherName = "ABDUL RAJJAK KHAN"
            )
        )

        val classTeacherOnly = com.example.util.AdvancedAttendanceAndPermissionHelper.collectTeacherClassTeacherSections(
            identity = teacherIdentity,
            assignments = classTeacherAssignments,
            permissionGrant = null
        )
        val allAccessible = com.example.util.AdvancedAttendanceAndPermissionHelper.collectAllTeacherAccessibleClassSections(
            identity = teacherIdentity,
            dateIso = "2026-12-01",
            assignments = classTeacherAssignments,
            delegations = emptyList(),
            subjectMappings = emptyList(),
            permissionGrant = null,
            timetableEntries = timetableEntries,
            teacherDisplayName = "ABDUL RAJJAK KHAN (TR53149861)"
        )

        assertEquals(listOf(com.example.util.ClassSectionKey("8", "A")), classTeacherOnly)
        assertEquals(3, allAccessible.size)
        assertTrue(com.example.util.ClassSectionKey("8", "A") in allAccessible)
        assertTrue(com.example.util.ClassSectionKey("9", "B") in allAccessible)
        assertTrue(com.example.util.ClassSectionKey("10", "A") in allAccessible)

        // Class Teacher class (8-A): full view + edit access
        val capsOwnClass = com.example.util.AdvancedAttendanceAndPermissionHelper.resolveClassCapabilities(
            role = StaffRole.TEACHER,
            identity = teacherIdentity,
            className = "8",
            section = "A",
            dateIso = "2026-12-01",
            classTeacherAssignments = classTeacherAssignments,
            delegations = emptyList(),
            subjectMappings = emptyList(),
            permissionGrant = null,
            timetableEntries = timetableEntries,
            teacherDisplayName = "ABDUL RAJJAK KHAN"
        )
        assertTrue(capsOwnClass.isClassTeacherForThisClass)
        assertTrue(capsOwnClass.canViewStudents)
        assertTrue(capsOwnClass.canEditStudentProfile)
        assertTrue(capsOwnClass.canEditAnyStudentField)
        assertFalse(capsOwnClass.isViewOnlySubjectAccess)

        // Assigned Period class (9-B): view access ONLY, NO edit access
        val capsPeriodClass = com.example.util.AdvancedAttendanceAndPermissionHelper.resolveClassCapabilities(
            role = StaffRole.TEACHER,
            identity = teacherIdentity,
            className = "9",
            section = "B",
            dateIso = "2026-12-01",
            classTeacherAssignments = classTeacherAssignments,
            delegations = emptyList(),
            subjectMappings = emptyList(),
            permissionGrant = null,
            timetableEntries = timetableEntries,
            teacherDisplayName = "ABDUL RAJJAK KHAN"
        )
        assertFalse(capsPeriodClass.isClassTeacherForThisClass)
        assertTrue(capsPeriodClass.isPeriodAssignedForThisClass)
        assertTrue(capsPeriodClass.canViewStudents)
        assertFalse(capsPeriodClass.canEditStudentProfile)
        assertFalse(capsPeriodClass.canEditAnyStudentField)
        assertTrue(capsPeriodClass.isViewOnlySubjectAccess)

        // Scope filters students cleanly to 8-A, 9-B, 10-A and excludes 7-C
        val periodOnly = allAccessible.filter { it !in classTeacherOnly }
        val scope = com.example.util.TeacherClassAccessScope(
            isRestrictedToAssignedClasses = true,
            primaryAssignedClasses = allAccessible,
            delegatedClasses = emptyList(),
            activeDelegationsForTeacher = emptyList(),
            classTeacherClasses = classTeacherOnly,
            periodViewOnlyClasses = periodOnly
        )
        assertTrue(scope.isClassTeacherFor("8", "A"))
        assertFalse(scope.isClassTeacherFor("9", "B"))
        assertTrue(scope.isPeriodViewOnlyFor("9", "B"))
        assertTrue(scope.canAccessClass("10", "A"))
        assertFalse(scope.canAccessClass("7", "C"))
    }

    @Test
    fun bilingualUserManualCatalog_hasCompleteHindiAndEnglishGuidesAndFiltersCleanly() {
        val allModules = com.example.data.model.AppUserManualCatalog.modules
        assertTrue(allModules.size >= 10)
        allModules.forEach { module ->
            assertTrue("Missing Hindi title on ${module.id}", module.titleHi.isNotBlank())
            assertTrue("Missing English title on ${module.id}", module.titleEn.isNotBlank())
            assertTrue("Missing Hindi summary on ${module.id}", module.summaryHi.isNotBlank())
            assertTrue("Missing English summary on ${module.id}", module.summaryEn.isNotBlank())
            assertTrue("Missing steps on ${module.id}", module.steps.isNotEmpty())
            module.steps.forEach { step ->
                assertTrue(step.hindiText.isNotBlank())
                assertTrue(step.englishText.isNotBlank())
            }
        }

        val teacherModules = com.example.data.model.AppUserManualCatalog.filterModules(
            roleFilter = com.example.data.model.ManualRoleFilter.TEACHER,
            query = ""
        )
        assertTrue(teacherModules.any { it.id == "students_class_vs_period_access" })
        assertTrue(teacherModules.any { it.id == "daily_qr_attendance" })

        val hindiSearch = com.example.data.model.AppUserManualCatalog.filterModules(
            roleFilter = com.example.data.model.ManualRoleFilter.ALL,
            query = "उपस्थिति"
        )
        assertTrue(hindiSearch.isNotEmpty())

        val englishSearch = com.example.data.model.AppUserManualCatalog.filterModules(
            roleFilter = com.example.data.model.ManualRoleFilter.ALL,
            query = "PDF"
        )
        assertTrue(englishSearch.any { it.id == "pdf_reports_sharing" })
    }

    @Test
    fun roomStudentEntity_preservesNameRollClassAndContactInfoRoundTrip() {
        val student = Student(
            id = "stu_room_101",
            scholarNo = "SC-2026-101",
            name = "Rohan Verma",
            fatherName = "Suresh Verma",
            motherName = "Meena Verma",
            className = "8",
            section = "A",
            rollNo = "14",
            mobileNumber = "9826012345",
            alternateMobile = "9826099999",
            email = "rohan.parent@example.com",
            villageName = "Shajapur",
            address = "Ward 4, AB Road, Shajapur (MP)"
        )
        val entity = student.toLocalEntity(academicSession = "2026-27", syncPending = true)
        assertEquals("stu_room_101", entity.id)
        assertEquals("Rohan Verma", entity.name)
        assertEquals("14", entity.rollNo)
        assertEquals("8", entity.className)
        assertEquals("A", entity.section)
        assertEquals("9826012345", entity.mobileNumber)
        assertEquals("9826099999", entity.alternateMobile)
        assertEquals("rohan.parent@example.com", entity.email)
        assertEquals("Shajapur", entity.villageName)
        assertEquals("Ward 4, AB Road, Shajapur (MP)", entity.address)
        assertTrue(entity.syncPending)

        val restored = entity.toDomainModel()
        assertEquals(student.name, restored.name)
        assertEquals(student.rollNo, restored.rollNo)
        assertEquals(student.className, restored.className)
        assertEquals(student.section, restored.section)
        assertEquals(student.mobileNumber, restored.mobileNumber)
        assertEquals(student.alternateMobile, restored.alternateMobile)
        assertEquals(student.email, restored.email)
        assertEquals(student.villageName, restored.villageName)
        assertEquals(student.address, restored.address)
    }
}




