package com.example

import com.example.auth.AuthRolePolicy
import com.example.auth.LoginPortalChoice
import com.example.data.model.AttendanceRecord
import com.example.data.model.AttendanceStatus
import com.example.data.model.BusBoardingStatus
import com.example.data.model.BusRoute
import com.example.data.model.BusTripType
import com.example.data.model.DailyAttendanceTrendPoint
import com.example.data.model.DocumentType
import com.example.data.model.EduPortalStatus
import com.example.data.model.EffectivePermissions
import com.example.data.model.MissingFieldFilter
import com.example.data.model.SchoolSettings
import com.example.data.model.StaffProfile
import com.example.data.model.StaffRole
import com.example.data.model.Student
import com.example.data.model.StudentCategory
import com.example.data.model.StudentGender
import com.example.data.model.TransportMode
import com.example.data.model.UdiseStatus
import com.example.data.repository.FirestoreStudentRepository
import com.example.data.repository.PrincipalAttendanceAggregator
import com.example.data.repository.SchoolRepository
import com.example.data.repository.StudentMissingInfoScanner
import com.example.data.repository.StudentRoleAccessDeniedException
import com.example.ui.components.DashboardStatsCalculator
import com.example.ui.screens.BusRouteFilterHelper
import com.example.ui.screens.BusRouteFilterMode
import com.example.util.BirthdayHelper
import com.example.util.CommunicationAndLocationHelper
import com.example.util.StudentImportField
import com.example.util.StudentImportHelper
import com.example.util.StudentReconciliationEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.Calendar
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class StudentRepositoryUnitTest {

    @Test
    fun `buildCreatePayload includes all required Firestore fields and excludes document id`() {
        val student = Student(
            id = "should_not_be_serialized",
            name = "  आरव शर्मा  ",
            fatherName = "राजेश शर्मा",
            motherName = "सुनीता शर्मा",
            mobileNumber = "9876543210",
            email = "aarav@example.com",
            address = "एबी रोड, शाजापुर",
            busRouteNo = "Route-03",
            villageName = "शाजापुर",
            apaarId = "112233445566",
            samagraId = "123456789",
            rollNo = " 12 ",
            className = " 8 ",
            section = " A ",
            bloodGroup = "O+",
            aadhaarNumber = "123456789012",
            penNumber = "pen2026001",
            previousSchool = "शासकीय प्राथमिक विद्यालय",
            udiseStatus = "invalid_raw_value",
            eduPortalStatus = "MAPPED",
            studentPhotoUrl = "https://storage.example/student_12.jpg",
            parentsPhotoUrl = "https://storage.example/parents_12.jpg",
            aadhaarCardDocRef = "doc_aadhaar_12",
            previousMarksheetDocRef = "doc_marksheet_12",
            documentRefs = mapOf("AADHAAR_CARD" to "doc_aadhaar_12")
        )

        val payload = FirestoreStudentRepository.buildCreatePayload(
            student = student,
            ownerId = "owner_1",
            safeAuthorized = listOf("owner_1", "teacher_1"),
            uid = "owner_1",
            staffName = "Principal"
        )

        assertFalse("Payload must never include @DocumentId key 'id'", payload.containsKey("id"))
        assertEquals("आरव शर्मा", payload["name"])
        assertEquals("राजेश शर्मा", payload["fatherName"])
        assertEquals("सुनीता शर्मा", payload["motherName"])
        assertEquals("9876543210", payload["mobileNumber"])
        assertEquals("aarav@example.com", payload["email"])
        assertEquals("एबी रोड, शाजापुर", payload["address"])
        assertEquals("Route-03", payload["busRouteNo"])
        assertEquals("शाजापुर", payload["villageName"])
        assertEquals("112233445566", payload["apaarId"])
        assertEquals("123456789", payload["samagraId"])
        assertEquals("12", payload["rollNo"])
        assertEquals("8", payload["className"])
        assertEquals("A", payload["section"])
        assertEquals("O+", payload["bloodGroup"])
        assertEquals("123456789012", payload["aadhaarNumber"])
        assertEquals("PEN2026001", payload["penNumber"])
        assertEquals("शासकीय प्राथमिक विद्यालय", payload["previousSchool"])
        assertEquals(UdiseStatus.PROFILE_INCOMPLETE.name, payload["udiseStatus"])
        assertEquals(EduPortalStatus.MAPPED.name, payload["eduPortalStatus"])
        assertEquals("https://storage.example/student_12.jpg", payload["studentPhotoUrl"])
        assertEquals("https://storage.example/parents_12.jpg", payload["parentsPhotoUrl"])
        assertEquals("doc_aadhaar_12", payload["aadhaarCardDocRef"])
        assertEquals("doc_marksheet_12", payload["previousMarksheetDocRef"])
        assertEquals(mapOf("AADHAAR_CARD" to "doc_aadhaar_12"), payload["documentRefs"])
        assertEquals(StudentGender.MALE.name, payload["gender"])
        assertEquals(0L, payload["documentCount"])
        assertTrue(payload.containsKey("createdAt"))
        assertTrue(payload.containsKey("updatedAt"))
    }

    @Test
    fun `buildUpdateDiff only emits modified student fields`() {
        val existing = Student(
            id = "stu_1",
            name = "प्रिया वर्मा",
            rollNo = "5",
            className = "6",
            section = "A",
            mobileNumber = "9876543210"
        )
        val updated = existing.copy(
            rollNo = "7",
            className = "7",
            section = "B"
        )

        val diff = FirestoreStudentRepository.buildUpdateDiff(existing, updated)

        assertEquals(setOf("rollNo", "className", "section"), diff.keys)
        assertEquals("7", diff["rollNo"])
        assertEquals("7", diff["className"])
        assertEquals("B", diff["section"])
    }

    @Test
    fun `validateRequiredStudentFields rejects blank name, className, or section`() {
        val valid = Student(name = "रोहित", rollNo = "1", className = "5", section = "A")
        FirestoreStudentRepository.validateRequiredStudentFields(valid)

        listOf(
            valid.copy(name = "   "),
            valid.copy(className = ""),
            valid.copy(section = " ")
        ).forEach { invalid ->
            try {
                FirestoreStudentRepository.validateRequiredStudentFields(invalid)
                fail("Expected IllegalArgumentException for invalid student: $invalid")
            } catch (_: IllegalArgumentException) {
                // Expected
            }
        }
    }

    @Test
    fun `STUDENT_COMPARATOR sorts by school class order, section, numeric roll number, and name`() {
        val students = listOf(
            Student(name = "Zoya", className = "10", section = "A", rollNo = "2"),
            Student(name = "Aarav", className = "2", section = "A", rollNo = "10"),
            Student(name = "Bina", className = "2", section = "A", rollNo = "2"),
            Student(name = "Kabir", className = "Nursery", section = "A", rollNo = "1"),
            Student(name = "Meera", className = "2", section = "B", rollNo = "1")
        )

        val sorted = students.sortedWith(FirestoreStudentRepository.STUDENT_COMPARATOR)

        assertEquals(listOf("Kabir", "Bina", "Aarav", "Meera", "Zoya"), sorted.map { it.name })
    }

    @Test
    fun `matchesSearchCriteria filters accurately by name, class, section, and combined query tokens`() {
        val aarav8A = Student(name = "आरव शर्मा", className = "8", section = "A", rollNo = "12", villageName = "शाजापुर")
        val priya8B = Student(name = "Priya Verma", className = "8", section = "B", rollNo = "4", villageName = "Maksi")
        val kabir10A = Student(name = "Kabir Patel", className = "10", section = "A", rollNo = "7")

        val all = listOf(aarav8A, priya8B, kabir10A)

        // Filter by class + section chips
        assertEquals(
            listOf(priya8B),
            all.filter { FirestoreStudentRepository.matchesSearchCriteria(it, className = "8", section = "B") }
        )

        // Search by combined class-section query "8-A"
        assertEquals(
            listOf(aarav8A),
            all.filter { FirestoreStudentRepository.matchesSearchCriteria(it, query = "8-A") }
        )

        // Search by name + class multi-token query "priya 8"
        assertEquals(
            listOf(priya8B),
            all.filter { FirestoreStudentRepository.matchesSearchCriteria(it, query = "priya 8") }
        )

        // Search by class keyword "Class 10"
        assertEquals(
            listOf(kabir10A),
            all.filter { FirestoreStudentRepository.matchesSearchCriteria(it, query = "Class 10") }
        )
    }

    @Test
    fun `StudentMissingInfoScanner flags missing Aadhaar, Mobile, Samagra ID and sorts by severity`() {
        val completeStudent = Student(
            id = "stu_complete",
            name = "पूर्ण विद्यार्थी",
            rollNo = "1",
            className = "8",
            section = "A",
            aadhaarNumber = "123456789012",
            mobileNumber = "9876543210",
            samagraId = "123456789",
            apaarId = "112233445566",
            penNumber = "PEN202601",
            email = "complete@example.com",
            bloodGroup = "B+",
            transportMode = TransportMode.SELF.name,
            udiseStatus = UdiseStatus.COMPLETED.name,
            eduPortalStatus = EduPortalStatus.MAPPED.name,
            studentPhotoUrl = "https://example.com/photo.jpg",
            parentsPhotoUrl = "https://example.com/parents.jpg",
            aadhaarCardDocRef = "doc_1"
        )
        val missingAllPrimary = Student(
            id = "stu_critical_3",
            name = "आरव शर्मा",
            rollNo = "2",
            className = "8",
            section = "A",
            aadhaarNumber = "",
            mobileNumber = "",
            samagraId = "",
            apaarId = "998877665544",
            penNumber = "PEN202602",
            email = "aarav@example.com"
        )
        val missingOnlySamagra = Student(
            id = "stu_critical_1",
            name = "प्रिया वर्मा",
            rollNo = "3",
            className = "8",
            section = "A",
            aadhaarNumber = "987654321098",
            mobileNumber = "9988776655",
            samagraId = "",
            apaarId = "111122223333",
            penNumber = "PEN202603",
            email = "priya@example.com"
        )

        val report = StudentMissingInfoScanner.analyze(
            students = listOf(completeStudent, missingOnlySamagra, missingAllPrimary),
            scannedAtMillis = 1_700_000_000_000L
        )

        assertEquals(3, report.totalScanned)
        assertEquals(1, report.completeStudentsCount)
        assertEquals(2, report.studentsWithAnyMissing)
        assertEquals(2, report.studentsWithCriticalMissing)
        assertEquals(1, report.fieldCounts[MissingFieldFilter.MISSING_AADHAAR])
        assertEquals(1, report.fieldCounts[MissingFieldFilter.MISSING_MOBILE])
        assertEquals(2, report.fieldCounts[MissingFieldFilter.MISSING_SAMAGRA])

        // Student with 3 missing critical fields must appear ahead of student with 1 missing critical field
        assertEquals("stu_critical_3", report.items.first().student.id)
        assertTrue(MissingFieldFilter.MISSING_AADHAAR in report.items.first().missingCriticalFields)
        assertTrue(MissingFieldFilter.MISSING_MOBILE in report.items.first().missingCriticalFields)
        assertTrue(MissingFieldFilter.MISSING_SAMAGRA in report.items.first().missingCriticalFields)
        assertEquals("stu_critical_1", report.items[1].student.id)
        assertEquals(listOf(MissingFieldFilter.MISSING_SAMAGRA), report.items[1].missingCriticalFields)
    }

    @Test
    fun `PrincipalAttendanceAggregator rolls up sections into class percentages and 7-day trend`() {
        val dateIso = "2026-11-21"
        val prevDayIso = "2026-11-20"
        val students = listOf(
            Student(id = "1", name = "A", className = "8", section = "A"),
            Student(id = "2", name = "B", className = "8", section = "B"),
            Student(id = "3", name = "C", className = "10", section = "A")
        )
        val records = listOf(
            // Class 8 Section A: 18/20 present
            AttendanceRecord(
                id = "r1",
                dateIso = dateIso,
                className = "8",
                section = "A",
                totalStudents = 20,
                presentCount = 18,
                absentCount = 2,
                leaveCount = 0
            ),
            // Class 8 Section B: 14/20 present -> combined Class 8 = 32/40 = 80.0%
            AttendanceRecord(
                id = "r2",
                dateIso = dateIso,
                className = "8",
                section = "B",
                totalStudents = 20,
                presentCount = 14,
                absentCount = 5,
                leaveCount = 1
            ),
            // Class 10 Section A: 12/20 present = 60.0% (< 75% low attendance)
            AttendanceRecord(
                id = "r3",
                dateIso = dateIso,
                className = "10",
                section = "A",
                totalStudents = 20,
                presentCount = 12,
                absentCount = 8,
                leaveCount = 0
            ),
            // Previous day record for 7-day trend: 9/10 = 90.0%
            AttendanceRecord(
                id = "r_prev",
                dateIso = prevDayIso,
                className = "8",
                section = "A",
                totalStudents = 10,
                presentCount = 9,
                absentCount = 1,
                leaveCount = 0
            )
        )

        val analytics = PrincipalAttendanceAggregator.aggregate(
            dateIso = dateIso,
            students = students,
            allAttendanceRecords = records
        )

        assertEquals(2, analytics.classAggregates.size)
        val class8 = analytics.classAggregates.first { it.className == "8" }
        val class10 = analytics.classAggregates.first { it.className == "10" }

        assertEquals(2, class8.sectionsCount)
        assertEquals(2, class8.markedSectionsCount)
        assertEquals(40, class8.markedStudents)
        assertEquals(32, class8.presentCount)
        assertEquals(80.0, class8.presentPercent, 0.01)

        assertEquals(60.0, class10.presentPercent, 0.01)
        assertEquals("8", analytics.highestClass?.className)
        assertEquals("10", analytics.lowestClass?.className)
        assertEquals(1, analytics.lowAttendanceClassesCount)
        assertEquals(70.0, analytics.averageClassPresentPercent, 0.01)

        // 7-day trend check
        assertEquals(7, analytics.sevenDayTrend.size)
        assertEquals(dateIso, analytics.sevenDayTrend.last().dateIso)
        assertTrue(analytics.sevenDayTrend.last().hasData)
        assertEquals(73.33, analytics.sevenDayTrend.last().presentPercent, 0.05)
        assertEquals(prevDayIso, analytics.sevenDayTrend[5].dateIso)
        assertEquals(90.0, analytics.sevenDayTrend[5].presentPercent, 0.01)

        // Calendar day summaries check
        assertEquals(2, analytics.calendarDaySummaries.size)
        assertEquals(73.33, analytics.calendarDaySummaries[dateIso]!!.presentPercent, 0.05)
        assertEquals(90.0, analytics.calendarDaySummaries[prevDayIso]!!.presentPercent, 0.01)
    }

    @Test
    fun `buildMonthGrid produces 7-column Sun-Sat calendar grid with exact ISO dates`() {
        // November 2026 starts on Sunday (offset 0) and has 30 days -> 35 cells (5 full weeks)
        val grid = PrincipalAttendanceAggregator.buildMonthGrid(year = 2026, monthZeroBased = 10)
        assertEquals(0, grid.size % 7)
        val nonNullDays = grid.filter { it.dayOfMonth != null }
        assertEquals(30, nonNullDays.size)
        assertEquals("2026-11-01", nonNullDays.first().dateIso)
        assertEquals("2026-11-30", nonNullDays.last().dateIso)
    }

    @Test
    fun `StudentImportHelper parses CSV with BOM, quoted commas, auto-maps headers, and skips blank names`() {
        val csv = "\uFEFF" + """
            Roll No,विद्यार्थी का नाम,Class,Section,Father Name,Mobile Number,Address,Aadhaar Number,Samagra ID,UDISE Status,Education Portal Status
            1,आरव शर्मा,8,A,राजेश शर्मा,9876543210,"एबी रोड, शाजापुर",123456789012,123456789,COMPLETED,MAPPED
            2,,8,A,अज्ञात पिता,9999999999,शाजापुर,,,,
            3,प्रिया वर्मा,,,सुरेश वर्मा,9988776655,मक्सी,987654321098,987654321,IMPORTED,TC
        """.trimIndent()

        val raw = StudentImportHelper.readSpreadsheetFromStream(
            fileName = "students.csv",
            isExcel = false,
            inputStream = ByteArrayInputStream(csv.toByteArray(Charsets.UTF_8))
        ).getOrThrow()

        assertEquals(StudentImportField.ROLL_NO, raw.autoMapping[0])
        assertEquals(StudentImportField.NAME, raw.autoMapping[1])
        assertEquals(StudentImportField.CLASS_NAME, raw.autoMapping[2])
        assertEquals(StudentImportField.SECTION, raw.autoMapping[3])
        assertEquals(StudentImportField.FATHER_NAME, raw.autoMapping[4])
        assertEquals(StudentImportField.MOBILE_NUMBER, raw.autoMapping[5])
        assertEquals(StudentImportField.ADDRESS, raw.autoMapping[6])
        assertEquals(StudentImportField.AADHAAR_NUMBER, raw.autoMapping[7])
        assertEquals(StudentImportField.SAMAGRA_ID, raw.autoMapping[8])

        val parsed = StudentImportHelper.buildStudentsWithMapping(
            fileName = raw.fileName,
            dataRows = raw.dataRows,
            columnMapping = raw.autoMapping,
            defaultClassName = "7",
            defaultSection = "B"
        )

        assertEquals(2, parsed.validStudents.size)
        assertEquals(1, parsed.skippedRowsCount)
        assertEquals(1, parsed.warnings.size)

        val first = parsed.validStudents[0]
        assertEquals("आरव शर्मा", first.name)
        assertEquals("1", first.rollNo)
        assertEquals("8", first.className)
        assertEquals("A", first.section)
        assertEquals("एबी रोड, शाजापुर", first.address)
        assertEquals(UdiseStatus.COMPLETED.name, first.udiseStatus)
        assertEquals(EduPortalStatus.MAPPED.name, first.eduPortalStatus)

        // Row 3 had empty class & section -> falls back to defaults "7" and "B"
        val second = parsed.validStudents[1]
        assertEquals("प्रिया वर्मा", second.name)
        assertEquals("7", second.className)
        assertEquals("B", second.section)
        assertEquals(UdiseStatus.IMPORTED.name, second.udiseStatus)
        assertEquals(EduPortalStatus.TC.name, second.eduPortalStatus)
    }

    @Test
    fun `StudentImportHelper supports custom column remapping and validates required Name mapping`() {
        val csv = """
            Candidate,Std,Phone
            कबीर पटेल,Class 10,9826012345
        """.trimIndent()

        val raw = StudentImportHelper.readSpreadsheetFromStream(
            fileName = "custom_headers.csv",
            isExcel = false,
            inputStream = ByteArrayInputStream(csv.toByteArray(Charsets.UTF_8))
        ).getOrThrow()

        // "Candidate" is not auto-mapped to NAME -> buildStudentsWithMapping without NAME returns warning
        val unmappedResult = StudentImportHelper.buildStudentsWithMapping(
            fileName = raw.fileName,
            dataRows = raw.dataRows,
            columnMapping = raw.autoMapping
        )
        assertTrue(unmappedResult.validStudents.isEmpty())
        assertTrue(unmappedResult.warnings.isNotEmpty())

        // Manually remap columns
        val customMapping = mapOf(
            0 to StudentImportField.NAME,
            1 to StudentImportField.CLASS_NAME,
            2 to StudentImportField.MOBILE_NUMBER
        )
        val mappedResult = StudentImportHelper.buildStudentsWithMapping(
            fileName = raw.fileName,
            dataRows = raw.dataRows,
            columnMapping = customMapping,
            defaultClassName = "1",
            defaultSection = "C"
        )
        assertEquals(1, mappedResult.validStudents.size)
        val student = mappedResult.validStudents.first()
        assertEquals("कबीर पटेल", student.name)
        assertEquals("10", student.className)
        assertEquals("C", student.section)
        assertEquals("9826012345", student.mobileNumber)
    }

    @Test
    fun `StudentImportHelper parses Excel xlsx shared strings and cleans scientific notation numeric cells`() {
        val sharedStringsXml = """
            <?xml version="1.0" encoding="UTF-8"?>
            <sst xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
                <si><t>Roll No</t></si>
                <si><t>Student Name</t></si>
                <si><t>Class</t></si>
                <si><t>Mobile</t></si>
                <si><t>Aadhaar</t></si>
                <si><t>रोहित मालवीय</t></si>
            </sst>
        """.trimIndent()

        val sheet1Xml = """
            <?xml version="1.0" encoding="UTF-8"?>
            <worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
                <sheetData>
                    <row r="1">
                        <c r="A1" t="s"><v>0</v></c>
                        <c r="B1" t="s"><v>1</v></c>
                        <c r="C1" t="s"><v>2</v></c>
                        <c r="D1" t="s"><v>3</v></c>
                        <c r="E1" t="s"><v>4</v></c>
                    </row>
                    <row r="2">
                        <c r="A2"><v>12.0</v></c>
                        <c r="B2" t="s"><v>5</v></c>
                        <c r="C2"><v>9.0</v></c>
                        <c r="D2"><v>9.87654321E+09</v></c>
                        <c r="E2"><v>1.23456789012E+11</v></c>
                    </row>
                </sheetData>
            </worksheet>
        """.trimIndent()

        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zos ->
            zos.putNextEntry(ZipEntry("xl/sharedStrings.xml"))
            zos.write(sharedStringsXml.toByteArray(Charsets.UTF_8))
            zos.closeEntry()

            zos.putNextEntry(ZipEntry("xl/worksheets/sheet1.xml"))
            zos.write(sheet1Xml.toByteArray(Charsets.UTF_8))
            zos.closeEntry()
        }

        val raw = StudentImportHelper.readSpreadsheetFromStream(
            fileName = "class9.xlsx",
            isExcel = true,
            inputStream = ByteArrayInputStream(baos.toByteArray())
        ).getOrThrow()

        val parsed = StudentImportHelper.buildStudentsWithMapping(
            fileName = raw.fileName,
            dataRows = raw.dataRows,
            columnMapping = raw.autoMapping
        )

        assertEquals(1, parsed.validStudents.size)
        val student = parsed.validStudents.first()
        assertEquals("12", student.rollNo)
        assertEquals("रोहित मालवीय", student.name)
        assertEquals("9", student.className)
        assertEquals("9876543210", student.mobileNumber)
        assertEquals("123456789012", student.aadhaarNumber)
    }

    @Test
    fun `generateSampleTemplateCsv round-trips cleanly into valid Student records with all 27 fields including Gender`() {
        val csv = StudentImportHelper.generateSampleTemplateCsv()
        val raw = StudentImportHelper.readSpreadsheetFromStream(
            fileName = "template.csv",
            isExcel = false,
            inputStream = ByteArrayInputStream(csv.toByteArray(Charsets.UTF_8))
        ).getOrThrow()

        // Every single StudentImportField (all 27) must be present and auto-mapped
        assertEquals(StudentImportField.entries.size, raw.headers.size)
        assertEquals(StudentImportField.entries.toSet(), raw.autoMapping.values.toSet())

        val parsed = StudentImportHelper.buildStudentsWithMapping(
            fileName = raw.fileName,
            dataRows = raw.dataRows,
            columnMapping = raw.autoMapping
        )

        assertEquals(2, parsed.validStudents.size)
        assertEquals(0, parsed.skippedRowsCount)

        val boy = parsed.validStudents[0]
        assertEquals("आरव शर्मा", boy.name)
        assertEquals(StudentGender.MALE.name, boy.gender)
        assertEquals("15/08/2013", boy.dateOfBirth)
        assertEquals(StudentCategory.GEN.name, boy.category)
        assertEquals("O+", boy.bloodGroup)
        assertEquals("9876543211", boy.alternateMobile)
        assertEquals(TransportMode.SCHOOL_BUS.name, boy.transportMode)

        val girl = parsed.validStudents[1]
        assertEquals("प्रिया वर्मा", girl.name)
        assertEquals(StudentGender.FEMALE.name, girl.gender)
        assertEquals("22/11/2013", girl.dateOfBirth)
        assertEquals(StudentCategory.OBC.name, girl.category)
        assertEquals("B+", girl.bloodGroup)
        assertEquals("9988776656", girl.alternateMobile)
        assertEquals(TransportMode.SELF.name, girl.transportMode)
        assertEquals("665544332211", girl.apaarId)
    }

    @Test
    fun `generateSampleTemplateXlsx round-trips cleanly with all 27 fields and Gender`() {
        val xlsxBytes = StudentImportHelper.generateSampleTemplateXlsx()
        val raw = StudentImportHelper.readSpreadsheetFromStream(
            fileName = "sandipani_students_template.xlsx",
            isExcel = true,
            inputStream = ByteArrayInputStream(xlsxBytes)
        ).getOrThrow()

        assertEquals(StudentImportField.entries.size, raw.headers.size)
        assertEquals(StudentImportField.entries.toSet(), raw.autoMapping.values.toSet())

        val parsed = StudentImportHelper.buildStudentsWithMapping(
            fileName = raw.fileName,
            dataRows = raw.dataRows,
            columnMapping = raw.autoMapping
        )
        assertEquals(2, parsed.validStudents.size)
        assertEquals(StudentGender.MALE.name, parsed.validStudents[0].gender)
        assertEquals(StudentGender.FEMALE.name, parsed.validStudents[1].gender)
        assertEquals(StudentCategory.OBC.name, parsed.validStudents[1].category)
        assertEquals(TransportMode.SELF.name, parsed.validStudents[1].transportMode)
    }

    @Test
    fun `StudentImportHelper parses Hindi and English Gender, Category, Excel serial DOB, and reconciles transportMode`() {
        val csv = """
            Student Name,Sex,D.O.B,जाति,BG,WhatsApp,परिवहन,UDISE,Portal
            अंजलि पाटीदार,बालिका,41501,अन्य पिछड़ा,b +,9826000011,स्वयं,पूर्ण,मैप्ड
            रोहन मालवीय,M,05/03/2014,अनुसूचित जाति,O-,9826000022,पैदल,इम्पोर्टेड,टीसी
            सोनू यादव,अन्य,10/10/2012,ST,AB+,,प्राइवेट वैन,अपूर्ण,अनमॅप्ड
        """.trimIndent()

        val raw = StudentImportHelper.readSpreadsheetFromStream(
            fileName = "hindi_variants.csv",
            isExcel = false,
            inputStream = ByteArrayInputStream(csv.toByteArray(Charsets.UTF_8))
        ).getOrThrow()

        val parsed = StudentImportHelper.buildStudentsWithMapping(
            fileName = raw.fileName,
            dataRows = raw.dataRows,
            columnMapping = raw.autoMapping
        )
        assertEquals(3, parsed.validStudents.size)

        val s1 = parsed.validStudents[0]
        assertEquals(StudentGender.FEMALE.name, s1.gender)
        assertEquals("15/08/2013", s1.dateOfBirth)
        assertEquals(StudentCategory.OBC.name, s1.category)
        assertEquals("B+", s1.bloodGroup)
        assertEquals("9826000011", s1.alternateMobile)
        assertEquals(TransportMode.SELF.name, s1.transportMode)
        assertEquals(UdiseStatus.COMPLETED.name, s1.udiseStatus)
        assertEquals(EduPortalStatus.MAPPED.name, s1.eduPortalStatus)

        val s2 = parsed.validStudents[1]
        assertEquals(StudentGender.MALE.name, s2.gender)
        assertEquals(StudentCategory.SC.name, s2.category)
        assertEquals(TransportMode.WALKING.name, s2.transportMode)
        assertEquals(UdiseStatus.IMPORTED.name, s2.udiseStatus)
        assertEquals(EduPortalStatus.TC.name, s2.eduPortalStatus)

        val s3 = parsed.validStudents[2]
        assertEquals(StudentGender.OTHER.name, s3.gender)
        assertEquals(StudentCategory.ST.name, s3.category)
        assertEquals(TransportMode.PRIVATE_VAN.name, s3.transportMode)

        // Reconciliation should update gender, category, dob, bloodGroup, alternateMobile, and transportMode
        val existing = Student(id = "doc_1", name = "अंजलि पाटीदार", gender = StudentGender.MALE.name, transportMode = TransportMode.SCHOOL_BUS.name)
        val (merged, changedFields) = StudentReconciliationEngine.mergePreservingValidFields(existing, s1)
        assertEquals(StudentGender.FEMALE.name, merged.gender)
        assertEquals(StudentCategory.OBC.name, merged.category)
        assertEquals("15/08/2013", merged.dateOfBirth)
        assertEquals("B+", merged.bloodGroup)
        assertEquals("9826000011", merged.alternateMobile)
        assertEquals(TransportMode.SELF.name, merged.transportMode)
        assertTrue("gender" in changedFields)
        assertTrue("transportMode" in changedFields)
    }

    @Test
    fun `FirestoreStudentRepository RBAC restricts Edit and Delete strictly to Admin or Principal roles`() {
        // Admin and Principal are authorized
        assertTrue(FirestoreStudentRepository.canRoleEditOrDeleteStudent(StaffRole.ADMIN))
        assertTrue(FirestoreStudentRepository.canRoleEditOrDeleteStudent(StaffRole.PRINCIPAL))
        assertTrue(FirestoreStudentRepository.canRoleEditOrDeleteStudent("admin"))
        assertTrue(FirestoreStudentRepository.canRoleEditOrDeleteStudent("PRINCIPAL"))
        assertTrue(FirestoreStudentRepository.canRoleEditOrDeleteStudent("TEACHER", isBootstrapPrincipal = true))

        // Teacher and unknown/blank roles are denied
        assertFalse(FirestoreStudentRepository.canRoleEditOrDeleteStudent(StaffRole.TEACHER))
        assertFalse(FirestoreStudentRepository.canRoleEditOrDeleteStudent("TEACHER"))
        assertFalse(FirestoreStudentRepository.canRoleEditOrDeleteStudent(""))
        assertFalse(FirestoreStudentRepository.canRoleEditOrDeleteStudent(null))

        // requireAdminOrPrincipalRole allows ADMIN & PRINCIPAL without throwing
        FirestoreStudentRepository.requireAdminOrPrincipalRole(StaffRole.ADMIN, "Edit")
        FirestoreStudentRepository.requireAdminOrPrincipalRole(StaffRole.PRINCIPAL, "Delete")

        // requireAdminOrPrincipalRole throws StudentRoleAccessDeniedException for TEACHER
        try {
            FirestoreStudentRepository.requireAdminOrPrincipalRole(StaffRole.TEACHER, "Edit")
            fail("Expected StudentRoleAccessDeniedException for TEACHER role")
        } catch (_: StudentRoleAccessDeniedException) {
            // Expected
        }

        // resolveEffectiveRole can downgrade Principal -> Teacher for live testing, NEVER escalate Teacher -> Admin
        assertEquals(
            StaffRole.TEACHER,
            FirestoreStudentRepository.resolveEffectiveRole(StaffRole.PRINCIPAL, StaffRole.TEACHER)
        )
        assertEquals(
            StaffRole.TEACHER,
            FirestoreStudentRepository.resolveEffectiveRole(StaffRole.TEACHER, StaffRole.ADMIN)
        )
        assertEquals(
            StaffRole.ADMIN,
            FirestoreStudentRepository.resolveEffectiveRole(StaffRole.ADMIN, null)
        )

        // EffectivePermissions honors Principal-configured toggles for Teacher, Staff, Student, and Parent
        val lockedSettings = SchoolSettings(
            teacherCanAddStudent = false,
            teacherCanDeleteStudent = false,
            teacherCanEditBasicInfo = false,
            teacherCanEditContactAddress = false,
            teacherCanEditGovernmentIds = false,
            teacherCanEditAcademicTransport = false,
            staffCanEditContact = false,
            staffCanSendWhatsApp = false,
            studentParentCanEditContact = false,
            studentParentCanShareLocation = false
        )
        val lockedTeacherPerms = EffectivePermissions.from(lockedSettings, StaffRole.TEACHER)
        assertFalse(lockedTeacherPerms.canEditAnyStudentField)
        assertFalse(lockedTeacherPerms.canDeleteStudent)
        assertFalse(lockedTeacherPerms.canAddStudent)

        val lockedStaffPerms = EffectivePermissions.from(lockedSettings, StaffRole.STAFF)
        assertFalse(lockedStaffPerms.canEditContactAddress)
        assertFalse(lockedStaffPerms.canSendWhatsApp)

        val lockedParentPerms = EffectivePermissions.from(lockedSettings, StaffRole.PARENT)
        assertFalse(lockedParentPerms.canEditContactAddress)
        assertFalse(lockedParentPerms.canShareOwnLocation)

        val configuredSettings = SchoolSettings(
            teacherCanAddStudent = true,
            teacherCanDeleteStudent = true,
            teacherCanEditBasicInfo = true,
            teacherCanEditContactAddress = true,
            teacherCanEditGovernmentIds = true,
            teacherCanEditAcademicTransport = true,
            teacherCanSendWhatsApp = true,
            teacherCanTrackLocation = true,
            staffCanEditContact = true,
            staffCanSendWhatsApp = true,
            studentParentCanEditContact = true,
            studentParentCanShareLocation = true
        )
        val enabledTeacherPerms = EffectivePermissions.from(configuredSettings, StaffRole.TEACHER)
        assertTrue(enabledTeacherPerms.canEditAnyStudentField)
        assertTrue(enabledTeacherPerms.canDeleteStudent)
        assertTrue(enabledTeacherPerms.canAddStudent)
        assertTrue(enabledTeacherPerms.canSendWhatsApp)
        assertTrue(enabledTeacherPerms.canTrackLocation)
        assertFalse(enabledTeacherPerms.canManagePermissions)

        val enabledStaffPerms = EffectivePermissions.from(configuredSettings, StaffRole.STAFF)
        assertTrue(enabledStaffPerms.canEditContactAddress)
        assertTrue(enabledStaffPerms.canSendWhatsApp)
        assertFalse(enabledStaffPerms.canDeleteStudent)

        val enabledStudentPerms = EffectivePermissions.from(configuredSettings, StaffRole.STUDENT)
        assertTrue(enabledStudentPerms.canEditContactAddress)
        assertTrue(enabledStudentPerms.canShareOwnLocation)
        assertFalse(enabledStudentPerms.canManagePermissions)

        val adminPerms = EffectivePermissions.from(lockedSettings, StaffRole.PRINCIPAL)
        assertTrue(adminPerms.canEditAnyStudentField)
        assertTrue(adminPerms.canDeleteStudent)
        assertTrue(adminPerms.canManagePermissions)
    }

    @Test
    fun `AuthRolePolicy enforces server-verified Admin Principal vs Teacher login access across all combinations`() {
        // 1. PRINCIPAL + ADMIN_PRINCIPAL -> Full Admin/Principal access
        val principalAdmin = AuthRolePolicy.evaluateLoginAccess(
            authoritativeRole = StaffRole.PRINCIPAL,
            requestedPortal = LoginPortalChoice.ADMIN_PRINCIPAL
        )
        assertEquals(StaffRole.PRINCIPAL, principalAdmin.authoritativeRole)
        assertTrue(principalAdmin.effectiveAsAdminPrincipal)
        assertFalse(principalAdmin.startInTeacherPreview)
        assertNull(principalAdmin.accessDeniedReason)

        // 2. ADMIN + ADMIN_PRINCIPAL -> Full Admin/Principal access
        val adminPortal = AuthRolePolicy.evaluateLoginAccess(
            authoritativeRole = StaffRole.ADMIN,
            requestedPortal = LoginPortalChoice.ADMIN_PRINCIPAL
        )
        assertEquals(StaffRole.ADMIN, adminPortal.authoritativeRole)
        assertTrue(adminPortal.effectiveAsAdminPrincipal)
        assertFalse(adminPortal.startInTeacherPreview)
        assertNull(adminPortal.accessDeniedReason)

        // 3. TEACHER + ADMIN_PRINCIPAL -> Blocked from escalation with explicit reason
        val teacherEscalation = AuthRolePolicy.evaluateLoginAccess(
            authoritativeRole = StaffRole.TEACHER,
            requestedPortal = LoginPortalChoice.ADMIN_PRINCIPAL
        )
        assertEquals(StaffRole.TEACHER, teacherEscalation.authoritativeRole)
        assertFalse(teacherEscalation.effectiveAsAdminPrincipal)
        assertFalse(teacherEscalation.startInTeacherPreview)
        assertNotNull(teacherEscalation.accessDeniedReason)
        assertTrue(teacherEscalation.accessDeniedReason!!.isNotBlank())

        // 4. PRINCIPAL + TEACHER -> Safely enters Teacher-scoped preview mode
        val principalTeacherPreview = AuthRolePolicy.evaluateLoginAccess(
            authoritativeRole = StaffRole.PRINCIPAL,
            requestedPortal = LoginPortalChoice.TEACHER
        )
        assertEquals(StaffRole.PRINCIPAL, principalTeacherPreview.authoritativeRole)
        assertFalse(principalTeacherPreview.effectiveAsAdminPrincipal)
        assertTrue(principalTeacherPreview.startInTeacherPreview)
        assertNull(principalTeacherPreview.accessDeniedReason)

        // 5. ADMIN + TEACHER -> Safely enters Teacher-scoped preview mode
        val adminTeacherPreview = AuthRolePolicy.evaluateLoginAccess(
            authoritativeRole = StaffRole.ADMIN,
            requestedPortal = LoginPortalChoice.TEACHER
        )
        assertEquals(StaffRole.ADMIN, adminTeacherPreview.authoritativeRole)
        assertFalse(adminTeacherPreview.effectiveAsAdminPrincipal)
        assertTrue(adminTeacherPreview.startInTeacherPreview)
        assertNull(adminTeacherPreview.accessDeniedReason)

        // 6. TEACHER + TEACHER -> Standard Teacher access without preview banner or denial
        val teacherStandard = AuthRolePolicy.evaluateLoginAccess(
            authoritativeRole = StaffRole.TEACHER,
            requestedPortal = LoginPortalChoice.TEACHER
        )
        assertEquals(StaffRole.TEACHER, teacherStandard.authoritativeRole)
        assertFalse(teacherStandard.effectiveAsAdminPrincipal)
        assertFalse(teacherStandard.startInTeacherPreview)
        assertNull(teacherStandard.accessDeniedReason)
    }

    @Test
    fun `mergeSingleStudentEntry preserves existing classmates and updates target student status`() {
        val existing = mapOf(
            "stu_1" to AttendanceStatus.PRESENT.name,
            "stu_2" to AttendanceStatus.ABSENT.name
        )

        val updatedExisting = SchoolRepository.mergeSingleStudentEntry(
            existingEntries = existing,
            studentId = "stu_2",
            status = AttendanceStatus.PRESENT
        )
        assertEquals(2, updatedExisting.size)
        assertEquals(AttendanceStatus.PRESENT.name, updatedExisting["stu_1"])
        assertEquals(AttendanceStatus.PRESENT.name, updatedExisting["stu_2"])

        val addedNew = SchoolRepository.mergeSingleStudentEntry(
            existingEntries = updatedExisting,
            studentId = "stu_3",
            status = AttendanceStatus.ABSENT
        )
        assertEquals(3, addedNew.size)
        assertEquals(AttendanceStatus.ABSENT.name, addedNew["stu_3"])
    }

    @Test
    fun `AuthRolePolicy prevents Student or Parent from escalating to Teacher or Admin`() {
        val studentToAdmin = AuthRolePolicy.evaluateLoginAccess(
            authoritativeRole = StaffRole.STUDENT,
            requestedPortal = LoginPortalChoice.ADMIN_PRINCIPAL
        )
        assertFalse(studentToAdmin.effectiveAsAdminPrincipal)
        assertEquals(StaffRole.STUDENT, studentToAdmin.effectiveRole)
        assertNotNull(studentToAdmin.accessDeniedReason)

        val parentToTeacher = AuthRolePolicy.evaluateLoginAccess(
            authoritativeRole = StaffRole.PARENT,
            requestedPortal = LoginPortalChoice.TEACHER
        )
        assertEquals(StaffRole.PARENT, parentToTeacher.effectiveRole)
        assertNotNull(parentToTeacher.accessDeniedReason)

        val principalToParentPreview = AuthRolePolicy.evaluateLoginAccess(
            authoritativeRole = StaffRole.PRINCIPAL,
            requestedPortal = LoginPortalChoice.STUDENT_PARENT
        )
        assertEquals(StaffRole.PARENT, principalToParentPreview.effectiveRole)
        assertEquals(StaffRole.PARENT, principalToParentPreview.previewRoleOverride)
        assertNull(principalToParentPreview.accessDeniedReason)
    }

    @Test
    fun `BirthdayHelper parses Indian DOBs and finds today and upcoming student and teacher birthdays`() {
        assertEquals(15 to 8, BirthdayHelper.parseDayAndMonth("15/08/2012"))
        assertEquals(22 to 11, BirthdayHelper.parseDayAndMonth("2010-11-22"))
        assertNull(BirthdayHelper.parseDayAndMonth("invalid"))

        val todayCal = Calendar.getInstance().apply {
            set(2026, Calendar.NOVEMBER, 22, 9, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val students = listOf(
            Student(id = "s1", name = "आरव शर्मा", className = "8", section = "A", dateOfBirth = "22/11/2013", mobileNumber = "9876543210"),
            Student(id = "s2", name = "प्रिया वर्मा", className = "7", section = "B", dateOfBirth = "25/11/2014", mobileNumber = "9123456789"),
            Student(id = "s3", name = "दूर जन्मदिन", className = "6", section = "A", dateOfBirth = "01/03/2015")
        )
        val staff = listOf(
            StaffProfile(userId = "t1", displayName = "दिलीप जायसवाल", role = StaffRole.PRINCIPAL.name, dateOfBirth = "22/11/1985", mobileNumber = "9988776655")
        )

        val celebrants = BirthdayHelper.findBirthdayCelebrants(students, staff, todayCal, upcomingWindowDays = 7)
        assertEquals(3, celebrants.size)
        assertEquals(2, celebrants.count { it.isToday })
        assertTrue(celebrants.any { it.name == "आरव शर्मा" && it.isToday && !it.isTeacherOrStaff })
        assertTrue(celebrants.any { it.name == "दिलीप जायसवाल" && it.isToday && it.isTeacherOrStaff })
        assertTrue(celebrants.any { it.name == "प्रिया वर्मा" && it.daysUntil == 3 })

        val wish = BirthdayHelper.buildBirthdayWishMessage(celebrants.first())
        assertTrue(wish.contains("जन्मदिन"))
        assertTrue(wish.contains(celebrants.first().name))
    }

    @Test
    fun `CommunicationAndLocationHelper normalizes WhatsApp numbers, validates group links, and computes distance`() {
        assertEquals("919876543210", CommunicationAndLocationHelper.formatIndianWhatsAppNumber("98765 43210"))
        assertEquals("919876543210", CommunicationAndLocationHelper.formatIndianWhatsAppNumber("+91-9876543210"))
        assertEquals("919876543210", CommunicationAndLocationHelper.formatIndianWhatsAppNumber("09876543210"))
        assertNull(CommunicationAndLocationHelper.formatIndianWhatsAppNumber("12345"))

        val url = CommunicationAndLocationHelper.buildWhatsAppUrl("9876543210", "नमस्ते")
        assertNotNull(url)
        assertTrue(url!!.startsWith("https://wa.me/919876543210?text="))

        assertTrue(CommunicationAndLocationHelper.isValidWhatsAppGroupLink("https://chat.whatsapp.com/AbCdEf123456"))
        assertFalse(CommunicationAndLocationHelper.isValidWhatsAppGroupLink("https://example.com/group"))

        val zeroDist = CommunicationAndLocationHelper.calculateDistanceKm(
            CommunicationAndLocationHelper.SCHOOL_LATITUDE,
            CommunicationAndLocationHelper.SCHOOL_LONGITUDE,
            CommunicationAndLocationHelper.SCHOOL_LATITUDE,
            CommunicationAndLocationHelper.SCHOOL_LONGITUDE
        )
        assertTrue(zeroDist < 0.001)
    }

    @Test
    fun `EffectivePermissions enforces role-based document access and category restrictions`() {
        val settings = SchoolSettings(
            teacherCanViewDocuments = true,
            teacherCanUploadDocuments = true,
            teacherCanDeleteDocuments = false,
            studentCanViewDocuments = true,
            studentCanUploadDocuments = false,
            studentCanDeleteDocuments = false,
            staffCanViewDocuments = false,
            staffCanUploadDocuments = false,
            staffCanDeleteDocuments = false,
            restrictedDocTypesForStudents = listOf(
                DocumentType.AADHAAR_CARD.name,
                DocumentType.CASTE_CERTIFICATE.name
            ),
            restrictedDocTypesForTeachers = listOf(DocumentType.TRANSFER_CERTIFICATE.name)
        )

        val principalPerms = EffectivePermissions.from(settings, StaffRole.PRINCIPAL)
        assertTrue(principalPerms.canViewDocuments)
        assertTrue(principalPerms.canUploadDocuments)
        assertTrue(principalPerms.canDeleteDocuments)
        assertTrue(principalPerms.canAccessDocType(DocumentType.AADHAAR_CARD.name))
        assertTrue(principalPerms.canAccessDocType(DocumentType.TRANSFER_CERTIFICATE.name))

        val teacherPerms = EffectivePermissions.from(settings, StaffRole.TEACHER)
        assertTrue(teacherPerms.canViewDocuments)
        assertTrue(teacherPerms.canUploadDocuments)
        assertFalse(teacherPerms.canDeleteDocuments)
        assertTrue(teacherPerms.canAccessDocType(DocumentType.AADHAAR_CARD.name))
        assertFalse(teacherPerms.canAccessDocType(DocumentType.TRANSFER_CERTIFICATE.name))

        val studentPerms = EffectivePermissions.from(settings, StaffRole.STUDENT)
        assertTrue(studentPerms.canViewDocuments)
        assertFalse(studentPerms.canUploadDocuments)
        assertFalse(studentPerms.canDeleteDocuments)
        assertFalse(studentPerms.canAccessDocType(DocumentType.AADHAAR_CARD.name))
        assertFalse(studentPerms.canAccessDocType(DocumentType.CASTE_CERTIFICATE.name))
        assertTrue(studentPerms.canAccessDocType(DocumentType.PREVIOUS_MARKSHEET.name))

        val staffPerms = EffectivePermissions.from(settings, StaffRole.STAFF)
        assertFalse(staffPerms.canViewDocuments)
        assertFalse(staffPerms.canUploadDocuments)
        assertFalse(staffPerms.canDeleteDocuments)
    }

    @Test
    fun `DashboardStatsCalculator computes student counts and recent attendance stats accurately`() {
        val students = listOf(
            Student(id = "s1", name = "आरव", className = "8", section = "A", gender = StudentGender.MALE.name, mobileNumber = "9876543210"),
            Student(id = "s2", name = "प्रिया", className = "8", section = "A", gender = StudentGender.FEMALE.name, mobileNumber = ""),
            Student(id = "s3", name = "कबीर", className = "10", section = "B", gender = StudentGender.MALE.name, alternateMobile = "9123456789")
        )
        val counts = DashboardStatsCalculator.computeStudentCounts(students)
        assertEquals(3, counts.totalStudents)
        assertEquals(2, counts.boysCount)
        assertEquals(1, counts.girlsCount)
        assertEquals(2, counts.distinctClassesCount)
        assertEquals(2, counts.distinctSectionsCount)
        assertEquals(2, counts.contactReadyCount)

        val records = listOf(
            AttendanceRecord(id = "r1", dateIso = "2026-11-20", className = "8", section = "A", totalStudents = 20, presentCount = 16, absentCount = 4, markedByName = "राकेश"),
            AttendanceRecord(id = "r2", dateIso = "2026-11-22", className = "10", section = "B", totalStudents = 25, presentCount = 23, absentCount = 2, markedByName = "दिलीप")
        )
        val trend = listOf(
            DailyAttendanceTrendPoint("2026-11-20", "20 Nov", 80.0, 20, true),
            DailyAttendanceTrendPoint("2026-11-21", "21 Nov", 0.0, 0, false),
            DailyAttendanceTrendPoint("2026-11-22", "22 Nov", 92.0, 25, true)
        )
        val recent = DashboardStatsCalculator.computeRecentAttendance(records, trend)
        assertEquals(2, recent.recordedDaysInWindow)
        assertEquals(86.0, recent.sevenDayAveragePercent, 0.01)
        assertEquals("22 Nov", recent.bestDayLabel)
        assertEquals(92.0, recent.bestDayPercent, 0.01)
        assertEquals(2, recent.recentSessions.size)
        assertEquals("2026-11-22", recent.recentSessions.first().dateIso)
        assertEquals(92.0, recent.recentSessions.first().presentPercent, 0.01)
    }

    @Test
    fun `Driver and Conductor roles are strictly transport-only and cannot escalate privileges`() {
        val settings = SchoolSettings()

        val driverPerms = EffectivePermissions.from(settings, StaffRole.DRIVER)
        assertTrue(driverPerms.isTransportOnlyUser)
        assertTrue(driverPerms.canMarkTransportAttendance)
        assertTrue(driverPerms.canAssignStudentRoutes)
        assertTrue(driverPerms.canSendWhatsApp)
        assertFalse(driverPerms.canManageBusRoutes)
        assertFalse(driverPerms.canAddStudent)
        assertFalse(driverPerms.canEditBasicInfo)
        assertFalse(driverPerms.canDeleteStudent)
        assertFalse(driverPerms.canViewDocuments)
        assertFalse(driverPerms.canManagePermissions)

        val conductorPerms = EffectivePermissions.from(settings, StaffRole.CONDUCTOR)
        assertTrue(conductorPerms.isTransportOnlyUser)
        assertTrue(conductorPerms.canMarkTransportAttendance)
        assertTrue(conductorPerms.canAssignStudentRoutes)
        assertFalse(conductorPerms.canManageBusRoutes)

        val principalPerms = EffectivePermissions.from(settings, StaffRole.PRINCIPAL)
        assertFalse(principalPerms.isTransportOnlyUser)
        assertTrue(principalPerms.canManageBusRoutes)
        assertTrue(principalPerms.canMarkTransportAttendance)
        assertTrue(principalPerms.canAssignStudentRoutes)

        // AuthRolePolicy prevents Driver/Conductor from escalating to Admin or Teacher portals
        val driverEscalation = AuthRolePolicy.evaluateLoginAccess(
            authoritativeRole = StaffRole.DRIVER,
            requestedPortal = LoginPortalChoice.ADMIN_PRINCIPAL
        )
        assertEquals(StaffRole.DRIVER, driverEscalation.effectiveRole)
        assertFalse(driverEscalation.effectiveAsAdminPrincipal)
        assertNotNull(driverEscalation.accessDeniedReason)

        val conductorPortal = AuthRolePolicy.evaluateLoginAccess(
            authoritativeRole = StaffRole.CONDUCTOR,
            requestedPortal = LoginPortalChoice.TRANSPORT_CREW
        )
        assertEquals(StaffRole.CONDUCTOR, conductorPortal.effectiveRole)
        assertNull(conductorPortal.accessDeniedReason)

        val principalPreviewTransport = AuthRolePolicy.evaluateLoginAccess(
            authoritativeRole = StaffRole.PRINCIPAL,
            requestedPortal = LoginPortalChoice.TRANSPORT_CREW
        )
        assertEquals(StaffRole.CONDUCTOR, principalPreviewTransport.effectiveRole)
        assertEquals(StaffRole.CONDUCTOR, principalPreviewTransport.previewRoleOverride)
        assertNull(principalPreviewTransport.accessDeniedReason)
    }

    @Test
    fun `buildBusBoardingAlertMessage includes bus number, route, date, time, and boarding status`() {
        val student = Student(id = "s1", name = "आरव शर्मा", className = "8", section = "A", mobileNumber = "9876543210")
        val route = BusRoute(
            id = "r1",
            routeNo = "Route-03",
            routeName = "शाजापुर - मक्सी रोड",
            busNumber = "MP-42-P-1024",
            driverName = "रमेश पाटीदार",
            driverMobile = "9826011111",
            inchargeTeacherName = "सुनीता शर्मा"
        )
        val msg = CommunicationAndLocationHelper.buildBusBoardingAlertMessage(
            student = student,
            route = route,
            tripType = BusTripType.MORNING_PICKUP,
            status = BusBoardingStatus.BOARDED,
            dateIso = "2026-11-22",
            timeLabel = "07:45 AM",
            schoolName = "सांदीपनि विद्यालय शाजापुर"
        )
        assertTrue(msg.contains("आरव शर्मा"))
        assertTrue(msg.contains("MP-42-P-1024"))
        assertTrue(msg.contains("Route-03"))
        assertTrue(msg.contains("2026-11-22"))
        assertTrue(msg.contains("07:45 AM"))
        assertTrue(msg.contains("सुनीता शर्मा"))
    }

    @Test
    fun `BusRouteFilterHelper filters by query and status and validates bus route inputs`() {
        val routes = listOf(
            BusRoute(
                id = "r1",
                routeNo = "Route-01",
                routeName = "Shajapur - Maksi",
                busNumber = "MP-42-P-1024",
                driverName = "Ramesh Patidar",
                driverMobile = "9826011111",
                inchargeTeacherName = "Sunita Sharma",
                active = true
            ),
            BusRoute(
                id = "r2",
                routeNo = "Route-02",
                routeName = "Shajapur - Bercha",
                busNumber = "MP-42-P-2048",
                driverName = "",
                driverMobile = "",
                inchargeTeacherName = "",
                active = false
            )
        )

        assertEquals(1, BusRouteFilterHelper.filterRoutes(routes, "1024", BusRouteFilterMode.ALL).size)
        assertEquals(1, BusRouteFilterHelper.filterRoutes(routes, "Ramesh", BusRouteFilterMode.ACTIVE).size)
        assertEquals(1, BusRouteFilterHelper.filterRoutes(routes, "", BusRouteFilterMode.INACTIVE).size)
        assertEquals("r2", BusRouteFilterHelper.filterRoutes(routes, "", BusRouteFilterMode.MISSING_CONTACT).first().id)

        assertNull(
            BusRouteFilterHelper.validateRouteInput(
                routeNo = "Route-01",
                routeName = "Shajapur - Maksi",
                busNumber = "MP-42-P-1024",
                driverMobile = "9826011111",
                conductorMobile = "",
                inchargeMobile = "9826033333"
            )
        )
        assertNotNull(
            BusRouteFilterHelper.validateRouteInput(
                routeNo = "Route-01",
                routeName = "Shajapur - Maksi",
                busNumber = "",
                driverMobile = "9826011111",
                conductorMobile = "",
                inchargeMobile = ""
            )
        )
        assertNotNull(
            BusRouteFilterHelper.validateRouteInput(
                routeNo = "Route-01",
                routeName = "Shajapur - Maksi",
                busNumber = "MP-42-P-1024",
                driverMobile = "12345",
                conductorMobile = "",
                inchargeMobile = ""
            )
        )
    }

    @Test
    fun `BusMapRouteHelper encodes and parses waypoints, computes route distance, checks API key and GPS freshness`() {
        assertFalse(com.example.ui.screens.BusMapRouteHelper.isMapsApiKeyConfigured(""))
        assertFalse(com.example.ui.screens.BusMapRouteHelper.isMapsApiKeyConfigured("YOUR_GOOGLE_MAPS_API_KEY"))
        assertTrue(com.example.ui.screens.BusMapRouteHelper.isMapsApiKeyConfigured("AIzaSyDemoValidMapsKey1234567890"))

        val encoded1 = com.example.ui.screens.BusMapRouteHelper.encodeWaypoint("बस स्टैंड | शाजापुर", 23.4320, 76.2780)
        val encoded2 = com.example.ui.screens.BusMapRouteHelper.encodeWaypoint("मक्सी चौराहा", 23.4450, 76.2900)
        val parsed = com.example.ui.screens.BusMapRouteHelper.parseWaypoints(
            listOf(encoded1, "malformed_entry", "OutOfRange|99.0|76.0", encoded2)
        )
        assertEquals(2, parsed.size)
        assertEquals("बस स्टैंड   शाजापुर", parsed[0].label)
        assertEquals(23.4320, parsed[0].latitude, 0.0001)
        assertEquals(76.2900, parsed[1].longitude, 0.0001)

        val distanceKm = com.example.ui.screens.BusMapRouteHelper.calculateRoutePathDistanceKm(parsed, includeSchoolOrigin = true)
        assertTrue(distanceKm > 1.0 && distanceKm < 10.0)

        val now = 1_750_000_000_000L
        assertTrue(com.example.ui.screens.BusMapRouteHelper.isLocationFresh(now - 120_000L, now))
        assertFalse(com.example.ui.screens.BusMapRouteHelper.isLocationFresh(now - 30 * 60_000L, now))
        assertEquals("अभी लाइव (Live)", com.example.ui.screens.BusMapRouteHelper.formatLastUpdatedAgo(now - 20_000L, now))
        assertEquals("5 मिनट पहले", com.example.ui.screens.BusMapRouteHelper.formatLastUpdatedAgo(now - 5 * 60_000L, now))
    }

    @Test
    fun `StudentDatabaseHelper validates name, roll, class, and contact details, and filters, sorts, and searches contacts`() {
        val valid = com.example.util.StudentDatabaseHelper.validateStudentDatabaseEntry(
            name = "आरव शर्मा",
            rollNo = "12",
            className = "8",
            section = "A",
            mobileNumber = "9876543210",
            alternateMobile = "+919123456789",
            email = "aarav.sharma@school.edu.in",
            requireRollNo = true,
            requirePrimaryMobile = true
        )
        assertTrue(valid.isValid)
        assertNull(valid.firstErrorMessage)

        val invalid = com.example.util.StudentDatabaseHelper.validateStudentDatabaseEntry(
            name = "   ",
            rollNo = "",
            className = "8",
            section = "A",
            mobileNumber = "12345",
            alternateMobile = "999",
            email = "not-an-email",
            requireRollNo = true,
            requirePrimaryMobile = true
        )
        assertFalse(invalid.isValid)
        assertNotNull(invalid.nameError)
        assertNotNull(invalid.rollError)
        assertNotNull(invalid.mobileError)
        assertNotNull(invalid.alternateMobileError)
        assertNotNull(invalid.emailError)

        val s1 = Student(
            id = "stu_1",
            name = "Zoya Khan",
            rollNo = "2",
            className = "8",
            section = "A",
            mobileNumber = "",
            alternateMobile = "",
            email = "",
            address = "Station Road"
        )
        val s2 = Student(
            id = "stu_2",
            name = "Aarav Sharma",
            rollNo = "5",
            className = "8",
            section = "A",
            mobileNumber = "9876543210",
            alternateMobile = "9123456780",
            email = "aarav@example.com",
            villageName = "Shajapur",
            address = "AB Road, Near Bus Stand"
        )
        val s3 = Student(
            id = "stu_3",
            name = "Meera Verma",
            rollNo = "1",
            className = "7",
            section = "B",
            mobileNumber = "9988776655",
            email = ""
        )
        val list = listOf(s1, s2, s3)

        // Contact metrics
        val metrics = com.example.util.StudentDatabaseHelper.computeContactMetrics(list)
        assertEquals(3, metrics.totalStudents)
        assertEquals(2, metrics.withMobileCount)
        assertEquals(1, metrics.missingMobileCount)
        assertEquals(1, metrics.withEmailCount)
        assertEquals(2, metrics.withAddressCount)

        // Filtering & Sorting
        val missingOnly = com.example.util.StudentDatabaseHelper.filterAndSort(
            list,
            com.example.util.StudentContactFilter.MISSING_MOBILE,
            com.example.util.StudentSortOption.CLASS_ROLL
        )
        assertEquals(listOf("stu_1"), missingOnly.map { it.id })

        val byName = com.example.util.StudentDatabaseHelper.filterAndSort(
            list,
            com.example.util.StudentContactFilter.ALL,
            com.example.util.StudentSortOption.NAME_ASC
        )
        assertEquals(listOf("stu_2", "stu_3", "stu_1"), byName.map { it.id })

        val missingFirst = com.example.util.StudentDatabaseHelper.filterAndSort(
            list,
            com.example.util.StudentContactFilter.ALL,
            com.example.util.StudentSortOption.MISSING_CONTACT_FIRST
        )
        assertEquals("stu_1", missingFirst.first().id)

        // Next roll suggestion & duplicate roll check
        assertEquals("6", com.example.util.StudentDatabaseHelper.suggestNextRollNo(list, "8", "A"))
        assertEquals(
            s2,
            com.example.util.StudentDatabaseHelper.findDuplicateRollStudent(list, "8", "A", "5")
        )
        assertNull(
            com.example.util.StudentDatabaseHelper.findDuplicateRollStudent(list, "8", "A", "5", excludeStudentId = "stu_2")
        )

        // Expanded FirestoreStudentRepository contact search matches alternateMobile, email, and address
        assertTrue(FirestoreStudentRepository.matchesSearchCriteria(s2, query = "9123456780"))
        assertTrue(FirestoreStudentRepository.matchesSearchCriteria(s2, query = "aarav@example.com"))
        assertTrue(FirestoreStudentRepository.matchesSearchCriteria(s2, query = "Bus Stand"))
    }
}

