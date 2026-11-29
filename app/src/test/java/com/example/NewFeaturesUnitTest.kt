package com.example

import com.example.data.model.AppReleaseInfo
import com.example.data.model.AttendanceRecord
import com.example.data.model.StaffRole
import com.example.data.model.Student
import com.example.util.BarcodeGenerator
import com.example.util.MonthlyAttendanceChartHelper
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
        assertEquals(12, slides.size)
        assertTrue(slides.first().bulletPoints.any { it.contains("420 Students") && it.contains("12 Classes") && it.contains("6 Bus Routes") })
        assertTrue(slides.any { it.audienceTag.contains("Education Officers", ignoreCase = true) || it.audienceTag.contains("DEO", ignoreCase = true) })
        assertTrue(slides.any { it.audienceTag.contains("Principal", ignoreCase = true) })
        assertTrue(slides.any { it.audienceTag.contains("Teacher", ignoreCase = true) })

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
        for (i in 1..12) {
            val slideXml = entries["ppt/slides/slide$i.xml"]
            assertNotNull("Missing slide$i.xml", slideXml)
            assertTrue("Slide $i XML must contain slide root", slideXml!!.contains("<p:sld"))
        }
        assertTrue(entries["ppt/slides/slide1.xml"]!!.contains("420 Students"))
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
}

