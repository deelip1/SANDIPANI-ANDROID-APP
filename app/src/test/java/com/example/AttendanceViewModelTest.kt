package com.example

import com.example.data.model.AttendanceRecord
import com.example.data.model.AttendanceStatus
import com.example.data.model.BusBoardingStatus
import com.example.data.model.BusRoute
import com.example.data.model.BusTripType
import com.example.data.model.EffectivePermissions
import com.example.data.model.SchoolSettings
import com.example.data.model.StaffRole
import com.example.data.model.Student
import com.example.data.model.TransportAttendanceRecord
import com.example.data.repository.AttendanceRepository
import com.example.data.repository.BusAttendanceCrossCheckHelper
import com.example.data.repository.FirestoreAttendanceRepository
import com.example.ui.screens.BusRouteFilterHelper
import com.example.ui.screens.BusRouteFilterMode
import com.example.ui.viewmodel.AttendanceViewModel
import com.example.ui.viewmodel.UiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AttendanceViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private class FakeAttendanceRepository(
        initialRecords: List<AttendanceRecord> = emptyList()
    ) : AttendanceRepository {

        private val store = MutableStateFlow(initialRecords)
        var shouldFailWrites: Boolean = false
        var lastSavedOwnerId: String? = null
        var lastSavedRole: StaffRole? = null
        var lastSavedMarkerName: String? = null

        override fun observeAttendanceRecords(userId: String): Flow<List<AttendanceRecord>> =
            store.map { list ->
                list.filter { userId in it.authorizedUids || it.ownerId == userId }
                    .sortedWith(FirestoreAttendanceRepository.ATTENDANCE_COMPARATOR)
            }

        override fun observeAttendanceForSchool(
            userId: String,
            schoolOwnerId: String
        ): Flow<List<AttendanceRecord>> =
            store.map { list ->
                val targetOwner = schoolOwnerId.ifBlank { userId }
                list.filter { it.ownerId == targetOwner || userId in it.authorizedUids }
                    .sortedWith(FirestoreAttendanceRepository.ATTENDANCE_COMPARATOR)
            }

        override fun observeAttendanceByDate(
            userId: String,
            dateIso: String
        ): Flow<List<AttendanceRecord>> =
            observeAttendanceRecords(userId).map { list -> list.filter { it.dateIso == dateIso } }

        override fun observeClassAttendance(
            userId: String,
            dateIso: String,
            className: String,
            section: String
        ): Flow<AttendanceRecord?> =
            observeAttendanceByDate(userId, dateIso).map { list ->
                list.firstOrNull {
                    it.className.equals(className, ignoreCase = true) &&
                        it.section.equals(section, ignoreCase = true)
                }
            }

        override suspend fun getAttendanceRecords(userId: String): Result<List<AttendanceRecord>> {
            val filtered = store.value
                .filter { userId in it.authorizedUids || it.ownerId == userId }
                .sortedWith(FirestoreAttendanceRepository.ATTENDANCE_COMPARATOR)
            return Result.success(filtered)
        }

        override suspend fun getAttendanceForSchool(
            userId: String,
            schoolOwnerId: String
        ): Result<List<AttendanceRecord>> {
            val targetOwner = schoolOwnerId.ifBlank { userId }
            val filtered = store.value
                .filter { it.ownerId == targetOwner || userId in it.authorizedUids }
                .sortedWith(FirestoreAttendanceRepository.ATTENDANCE_COMPARATOR)
            return Result.success(filtered)
        }

        override suspend fun getAttendanceByDate(
            userId: String,
            dateIso: String
        ): Result<List<AttendanceRecord>> =
            getAttendanceRecords(userId).map { list -> list.filter { it.dateIso == dateIso } }

        override suspend fun getAttendanceForClassAndDate(
            ownerId: String,
            dateIso: String,
            className: String,
            section: String
        ): Result<AttendanceRecord?> {
            val id = FirestoreAttendanceRepository.buildRecordId(ownerId, dateIso, className, section)
            return Result.success(store.value.firstOrNull { it.id == id })
        }

        override suspend fun saveAttendance(
            ownerId: String,
            authorizedUids: List<String>,
            dateIso: String,
            className: String,
            section: String,
            entries: Map<String, String>,
            markedByRole: StaffRole,
            markedByNameOverride: String?,
            canApproveAttendance: Boolean
        ): Result<Unit> {
            if (shouldFailWrites) {
                return Result.failure(IllegalStateException("Simulated Firestore write failure"))
            }
            lastSavedOwnerId = ownerId
            lastSavedRole = markedByRole
            val resolvedMarker = markedByNameOverride?.trim()?.takeIf { it.isNotEmpty() } ?: "Test Staff"
            lastSavedMarkerName = resolvedMarker
            val id = FirestoreAttendanceRepository.buildRecordId(ownerId, dateIso, className, section)
            val sanitized = FirestoreAttendanceRepository.sanitizeEntries(entries)
            val counts = FirestoreAttendanceRepository.summarizeCounts(sanitized)
            val record = AttendanceRecord(
                id = id,
                ownerId = ownerId,
                authorizedUids = (authorizedUids + ownerId).distinct(),
                dateIso = dateIso,
                className = className,
                section = section,
                totalStudents = counts.totalStudents,
                presentCount = counts.presentCount,
                absentCount = counts.absentCount,
                leaveCount = counts.leaveCount,
                entries = sanitized,
                markedByUid = ownerId,
                markedByName = resolvedMarker,
                markedByRole = markedByRole.name
            )
            store.value = store.value.filterNot { it.id == id } + record
            return Result.success(Unit)
        }

        override suspend fun saveSingleStudentAttendance(
            ownerId: String,
            authorizedUids: List<String>,
            student: Student,
            dateIso: String,
            status: AttendanceStatus,
            markedByRole: StaffRole,
            markedByNameOverride: String?,
            canApproveAttendance: Boolean
        ): Result<Unit> {
            val id = FirestoreAttendanceRepository.buildRecordId(
                ownerId,
                dateIso,
                student.className,
                student.section
            )
            val existingEntries = store.value.firstOrNull { it.id == id }?.entries.orEmpty()
            val merged = FirestoreAttendanceRepository.mergeSingleStudentEntry(
                existingEntries = existingEntries,
                studentId = student.id,
                status = status
            )
            return saveAttendance(
                ownerId = ownerId,
                authorizedUids = authorizedUids,
                dateIso = dateIso,
                className = student.className,
                section = student.section,
                entries = merged,
                markedByRole = markedByRole,
                markedByNameOverride = markedByNameOverride,
                canApproveAttendance = canApproveAttendance
            )
        }

        override suspend fun repairStuckAdminAttendanceRecords(
            ownerId: String,
            records: List<AttendanceRecord>,
            actorName: String,
            actorRole: StaffRole
        ): Result<Int> {
            val stuckIds = records
                .filter { com.example.util.AttendanceApprovalEngine.isStuckAdminPendingRecord(it) }
                .map { it.id }
                .toSet()
            store.value = store.value.map { rec ->
                if (rec.id in stuckIds) {
                    rec.copy(
                        approvalStatus = com.example.util.AttendanceApprovalStatus.APPROVED.name,
                        autoApproved = true,
                        lockStatus = com.example.data.model.AttendanceLockStatus.LOCKED.name
                    )
                } else {
                    rec
                }
            }
            return Result.success(stuckIds.size)
        }

        override suspend fun deleteAttendanceRecord(recordId: String): Result<Unit> {
            if (shouldFailWrites) {
                return Result.failure(IllegalStateException("Delete failed"))
            }
            store.value = store.value.filterNot { it.id == recordId }
            return Result.success(Unit)
        }

        override suspend fun reviewAttendanceSubmission(
            ownerId: String,
            record: AttendanceRecord,
            decision: com.example.util.AttendanceApprovalDecision,
            remark: String,
            actorRole: StaffRole,
            actorName: String,
            canApproveAttendance: Boolean
        ): Result<Unit> {
            if (shouldFailWrites) {
                return Result.failure(IllegalStateException("Simulated review failure"))
            }
            if (!canApproveAttendance) {
                return Result.failure(SecurityException("Not permitted"))
            }
            val nextStatus = when (decision) {
                com.example.util.AttendanceApprovalDecision.APPROVE ->
                    com.example.util.AttendanceApprovalStatus.APPROVED.name
                com.example.util.AttendanceApprovalDecision.RETURN_FOR_CORRECTION ->
                    com.example.util.AttendanceApprovalStatus.RETURNED_FOR_CORRECTION.name
                com.example.util.AttendanceApprovalDecision.REJECT ->
                    com.example.util.AttendanceApprovalStatus.REJECTED.name
            }
            val updated = record.copy(
                approvalStatus = nextStatus,
                approvalRemark = remark,
                approvedByName = actorName
            )
            store.value = store.value.filterNot { it.id == record.id } + updated
            return Result.success(Unit)
        }
    }

    @Test
    fun `FirestoreAttendanceRepository builds valid Firestore record IDs and summarizes counts`() {
        val recordId = FirestoreAttendanceRepository.buildRecordId(
            ownerId = "owner_1",
            dateIso = "2026-11-24",
            className = "KG-1",
            section = "A"
        )
        assertEquals("owner_1_2026-11-24_KG-1_A", recordId)
        assertTrue(FirestoreAttendanceRepository.isValidDateIso("2026-11-24"))
        assertFalse(FirestoreAttendanceRepository.isValidDateIso("24-11-2026"))

        val sanitized = FirestoreAttendanceRepository.sanitizeEntries(
            mapOf(
                "s1" to "present",
                "s2" to "ABSENT",
                "s3" to "LEAVE",
                "  " to "ABSENT"
            )
        )
        assertEquals(3, sanitized.size)
        val counts = FirestoreAttendanceRepository.summarizeCounts(sanitized)
        assertEquals(3L, counts.totalStudents)
        assertEquals(1L, counts.presentCount)
        assertEquals(1L, counts.absentCount)
        assertEquals(1L, counts.leaveCount)
    }

    @Test
    fun `buildCreatePayload and buildUpdatePayload maintain exact firestore rules field parity`() {
        val entries = mapOf("s1" to "PRESENT", "s2" to "ABSENT")
        val counts = FirestoreAttendanceRepository.summarizeCounts(entries)

        val createPayload = FirestoreAttendanceRepository.buildCreatePayload(
            ownerId = "owner_1",
            authorizedUids = listOf("owner_1", "teacher_1"),
            dateIso = "2026-11-24",
            className = "8",
            section = "A",
            counts = counts,
            entries = entries,
            markedByUid = "teacher_1",
            markedByName = "Ramesh Sir",
            markedByRole = StaffRole.CONDUCTOR // normalized to TEACHER for rules compliance
        )
        assertEquals(
            setOf(
                "ownerId", "authorizedUids", "dateIso", "className", "section",
                "totalStudents", "presentCount", "absentCount", "leaveCount",
                "entries", "markedByUid", "markedByName", "markedByRole",
                "markedBy", "role",
                "createdAt", "updatedAt"
            ),
            createPayload.keys
        )
        assertEquals("TEACHER", createPayload["markedByRole"])

        val updatePayload = FirestoreAttendanceRepository.buildUpdatePayload(
            counts = counts,
            entries = entries,
            markedByUid = "teacher_1",
            markedByName = "Ramesh Sir",
            markedByRole = StaffRole.PRINCIPAL
        )
        assertFalse("Update payload must not modify immutable ownerId", updatePayload.containsKey("ownerId"))
        assertFalse("Update payload must not modify immutable createdAt", updatePayload.containsKey("createdAt"))
        assertEquals("PRINCIPAL", updatePayload["markedByRole"])
    }

    @Test
    fun `AttendanceViewModel loads live records, toggles draft status, and saves class attendance`() =
        runTest(testDispatcher) {
            val fakeRepo = FakeAttendanceRepository()
            val vm = AttendanceViewModel(fakeRepo, currentUserId = "teacher_1")
            vm.setCentralSchoolOwnerId("owner_1")

            // Collect state flows so WhileSubscribed stays active
            val job1 = backgroundScope.launch { vm.attendanceRecordsState.collect {} }
            val job2 = backgroundScope.launch { vm.selectedClassRecord.collect {} }

            val students = listOf(
                Student(id = "stu_1", name = "Aarav", className = "8", section = "A"),
                Student(id = "stu_2", name = "Diya", className = "8", section = "A")
            )
            vm.selectDate("2026-11-24")
            vm.selectClassAndSection("8", "A")
            vm.initializeDraftForStudents(students, existingRecord = null)
            vm.toggleStudentAttendance("stu_2", isPresent = false)

            assertEquals(AttendanceStatus.PRESENT, vm.draftEntries.value["stu_1"])
            assertEquals(AttendanceStatus.ABSENT, vm.draftEntries.value["stu_2"])

            val perms = EffectivePermissions.from(
                SchoolSettings(ownerId = "owner_1", teacherCanMarkAttendance = true),
                StaffRole.TEACHER
            )
            var savedOk = false
            vm.saveAttendance(
                ownerId = "owner_1",
                authorizedUids = listOf("owner_1", "teacher_1"),
                dateIso = "2026-11-24",
                className = "8",
                section = "A",
                entries = vm.draftEntries.value,
                permissions = perms
            ) { savedOk = it }

            advanceUntilIdle()

            assertTrue(savedOk)
            assertEquals("owner_1", fakeRepo.lastSavedOwnerId)
            assertEquals(StaffRole.TEACHER, fakeRepo.lastSavedRole)

            val loadedState = vm.attendanceRecordsState.value as UiState.Success
            assertEquals(1, loadedState.data.size)
            val savedRecord = vm.selectedClassRecord.value
            assertNotNull(savedRecord)
            assertEquals(1L, savedRecord?.presentCount)
            assertEquals(1L, savedRecord?.absentCount)
            assertEquals("PRESENT", savedRecord?.entries?.get("stu_1"))
            assertEquals("ABSENT", savedRecord?.entries?.get("stu_2"))

            job1.cancel()
            job2.cancel()
        }

    @Test
    fun `AttendanceViewModel merges single student attendance and enforces permissions`() =
        runTest(testDispatcher) {
            val initialRecord = AttendanceRecord(
                id = FirestoreAttendanceRepository.buildRecordId("owner_1", "2026-11-24", "8", "A"),
                ownerId = "owner_1",
                authorizedUids = listOf("owner_1", "teacher_1"),
                dateIso = "2026-11-24",
                className = "8",
                section = "A",
                totalStudents = 1L,
                presentCount = 1L,
                entries = mapOf("stu_1" to "PRESENT")
            )
            val fakeRepo = FakeAttendanceRepository(listOf(initialRecord))
            val vm = AttendanceViewModel(fakeRepo, currentUserId = "teacher_1")

            val blockedPerms = EffectivePermissions.from(
                SchoolSettings(ownerId = "owner_1", teacherCanMarkAttendance = false),
                StaffRole.TEACHER
            )
            val stu2 = Student(id = "stu_2", name = "Meera", className = "8", section = "A")

            var blockedResult = true
            vm.saveSingleStudentAttendance(
                ownerId = "owner_1",
                authorizedUids = listOf("owner_1", "teacher_1"),
                student = stu2,
                dateIso = "2026-11-24",
                status = AttendanceStatus.LEAVE,
                permissions = blockedPerms
            ) { blockedResult = it }
            advanceUntilIdle()
            assertFalse("Teacher with permission disabled must be blocked", blockedResult)
            assertNotNull(vm.errorMessage.value)

            val allowedPerms = EffectivePermissions.from(
                SchoolSettings(ownerId = "owner_1", teacherCanMarkAttendance = true),
                StaffRole.PRINCIPAL
            )
            var allowedResult = false
            vm.saveSingleStudentAttendance(
                ownerId = "owner_1",
                authorizedUids = listOf("owner_1", "teacher_1"),
                student = stu2,
                dateIso = "2026-11-24",
                status = AttendanceStatus.LEAVE,
                permissions = allowedPerms
            ) { allowedResult = it }
            advanceUntilIdle()
            assertTrue(allowedResult)

            var loadedRecord: AttendanceRecord? = null
            vm.loadAttendanceForClass(
                ownerId = "owner_1",
                dateIso = "2026-11-24",
                className = "8",
                section = "A"
            ) { loadedRecord = it }
            advanceUntilIdle()

            assertNotNull(loadedRecord)
            assertEquals("PRESENT", loadedRecord?.entries?.get("stu_1"))
            assertEquals("LEAVE", loadedRecord?.entries?.get("stu_2"))
            assertEquals(2L, loadedRecord?.totalStudents)
            assertEquals(1L, loadedRecord?.presentCount)
            assertEquals(1L, loadedRecord?.leaveCount)

            // Verify Principal can delete, Teacher cannot
            var deletedByTeacher = true
            vm.deleteAttendanceRecord(loadedRecord!!.id, blockedPerms) { deletedByTeacher = it }
            advanceUntilIdle()
            assertFalse(deletedByTeacher)

            var deletedByPrincipal = false
            vm.deleteAttendanceRecord(loadedRecord!!.id, allowedPerms) { deletedByPrincipal = it }
            advanceUntilIdle()
            assertTrue(deletedByPrincipal)

            var afterDelete: AttendanceRecord? = loadedRecord
            vm.loadAttendanceForClass("owner_1", "2026-11-24", "8", "A") { afterDelete = it }
            advanceUntilIdle()
            assertNull(afterDelete)
        }

    @Test
    fun `BusRoute supports 2 Bus In-Charge Teachers and Unique Staff IDs for arrival and departure`() {
        val teacher1Profile = com.example.data.model.StaffProfile(
            userId = "teacher_uid_1",
            displayName = "Sunita Sharma",
            role = StaffRole.TEACHER.name
        )
        val teacher2Profile = com.example.data.model.StaffProfile(
            userId = "teacher_uid_2",
            staffUniqueId = "TCH-5910",
            displayName = "Rajesh Joshi",
            role = StaffRole.TEACHER.name
        )
        assertTrue(teacher1Profile.resolvedUniqueId.startsWith("TCH-"))
        assertEquals(
            teacher1Profile.resolvedUniqueId,
            com.example.data.model.StaffProfile.generateUniqueId(StaffRole.TEACHER, "teacher_uid_1")
        )
        assertEquals("TCH-5910", teacher2Profile.resolvedUniqueId)

        val route = BusRoute(
            id = "route_1",
            routeNo = "Route-01",
            routeName = "Shajapur - Maksi",
            busNumber = "MP-42-P-1024",
            driverName = "Ramesh",
            driverMobile = "9826011111",
            driverStaffId = "DRV-1042",
            inchargeTeacherName = "Sunita Sharma",
            inchargeTeacherMobile = "9826033333",
            inchargeTeacherUid = "teacher_uid_1",
            inchargeTeacherStaffId = teacher1Profile.resolvedUniqueId,
            inchargeTeacher2Name = "Rajesh Joshi",
            inchargeTeacher2Mobile = "9826044444",
            inchargeTeacher2Uid = "teacher_uid_2",
            inchargeTeacher2StaffId = "TCH-5910",
            active = true
        )

        assertTrue(route.isInchargeTeacher("teacher_uid_1"))
        assertTrue(route.isInchargeTeacher("teacher_uid_2"))
        assertTrue(route.isInchargeTeacher("", staffUniqueId = "tch-5910"))
        assertTrue(route.isAssignedCrew("", staffUniqueId = "DRV-1042"))
        assertFalse(route.isInchargeTeacher("random_uid", staffUniqueId = "TCH-9999"))
        assertEquals(2, route.assignedInchargeTeacherCount)
        assertEquals("9826033333", route.primaryAvailableInchargeMobile)
        assertEquals(listOf("9826033333", "9826044444"), route.allInchargeMobiles)
        assertTrue(route.inchargeTeachersSummary.contains("Sunita Sharma"))
        assertTrue(route.inchargeTeachersSummary.contains("Rajesh Joshi"))

        // Search matches Teacher 2 name, mobile, and Unique Staff ID
        val byTeacher2Name = BusRouteFilterHelper.filterRoutes(listOf(route), "rajesh", BusRouteFilterMode.ALL)
        assertEquals(1, byTeacher2Name.size)
        val byTeacher2Mobile = BusRouteFilterHelper.filterRoutes(listOf(route), "9826044444", BusRouteFilterMode.ALL)
        assertEquals(1, byTeacher2Mobile.size)
        val byTeacher2UniqueId = BusRouteFilterHelper.filterRoutes(listOf(route), "tch-5910", BusRouteFilterMode.ALL)
        assertEquals(1, byTeacher2UniqueId.size)

        // Validation catches short Teacher 2 mobile and allows valid 10-digit mobile
        assertNotNull(
            BusRouteFilterHelper.validateRouteInput(
                routeNo = "Route-01",
                routeName = "Shajapur",
                busNumber = "MP-42-P-1024",
                driverMobile = "9826011111",
                conductorMobile = "",
                inchargeMobile = "9826033333",
                incharge2Mobile = "12345"
            )
        )
        assertNull(
            BusRouteFilterHelper.validateRouteInput(
                routeNo = "Route-01",
                routeName = "Shajapur",
                busNumber = "MP-42-P-1024",
                driverMobile = "9826011111",
                conductorMobile = "",
                inchargeMobile = "9826033333",
                incharge2Mobile = "9826044444"
            )
        )
    }

    @Test
    fun `BusAttendanceCrossCheckHelper surfaces bus attendance marked by teacher, driver, or conductor and flags mismatches`() {
        val classStudents = listOf(
            Student(id = "stu_1", name = "Aarav", className = "8", section = "A", busRouteNo = "Route-01"),
            Student(id = "stu_2", name = "Diya", className = "8", section = "A", busRouteNo = "Route-01"),
            Student(id = "stu_3", name = "Kabir", className = "8", section = "A", busRouteNo = "Route-02"),
            Student(id = "stu_4", name = "Meera", className = "8", section = "A", busRouteNo = "")
        )

        val driverMorningRecord = TransportAttendanceRecord(
            id = "owner_1_2026-11-24_r1_MORNING_PICKUP",
            ownerId = "owner_1",
            dateIso = "2026-11-24",
            routeId = "r1",
            routeNo = "Route-01",
            busNumber = "MP-42-P-1024",
            tripType = BusTripType.MORNING_PICKUP.name,
            entries = mapOf(
                "stu_1" to BusBoardingStatus.ARRIVED_DROPPED.name,
                "stu_2" to BusBoardingStatus.ABSENT.name
            ),
            entryTimestamps = mapOf(
                "stu_1" to "08:15 AM",
                "stu_2" to "08:15 AM"
            ),
            markedByUid = "driver_1",
            markedByName = "Ramesh Driver",
            markedByRole = StaffRole.DRIVER.name
        )

        val inchargeTeacherMorningRecord = TransportAttendanceRecord(
            id = "owner_1_2026-11-24_r2_MORNING_PICKUP",
            ownerId = "owner_1",
            dateIso = "2026-11-24",
            routeId = "r2",
            routeNo = "Route-02",
            busNumber = "MP-42-P-2048",
            tripType = BusTripType.MORNING_PICKUP.name,
            entries = mapOf(
                "stu_3" to BusBoardingStatus.BOARDED.name
            ),
            entryTimestamps = mapOf("stu_3" to "08:10 AM"),
            markedByUid = "teacher_uid_2",
            markedByName = "Rajesh Joshi",
            markedByRole = StaffRole.TEACHER.name
        )

        // Teacher toggles: stu_1 = PRESENT (matches bus), stu_2 = PRESENT (mismatches bus ABSENT!), stu_3 = LEAVE (override, not mismatch)
        val summary = BusAttendanceCrossCheckHelper.buildClassCrossCheck(
            dateIso = "2026-11-24",
            classStudents = classStudents,
            transportRecords = listOf(driverMorningRecord, inchargeTeacherMorningRecord),
            currentClassStatuses = mapOf(
                "stu_1" to AttendanceStatus.PRESENT,
                "stu_2" to AttendanceStatus.PRESENT,
                "stu_3" to AttendanceStatus.LEAVE,
                "stu_4" to AttendanceStatus.PRESENT
            )
        )

        assertTrue(summary.hasBusAttendance)
        assertEquals(3, summary.totalBusMarkedInClass)
        assertEquals(2, summary.busPresentCount)
        assertEquals(1, summary.busAbsentCount)
        assertEquals(1, summary.mismatchCount)
        assertNull(summary.studentBadges["stu_4"])

        val badge1 = summary.studentBadges["stu_1"]!!
        assertEquals(AttendanceStatus.PRESENT, badge1.suggestedClassStatus)
        assertEquals("08:15 AM", badge1.timestampLabel)
        assertFalse(badge1.hasMismatchWith(AttendanceStatus.PRESENT))
        assertTrue(badge1.markerRoleHindiLabel().contains("Driver"))

        val badge2 = summary.studentBadges["stu_2"]!!
        assertEquals(AttendanceStatus.ABSENT, badge2.suggestedClassStatus)
        assertTrue(badge2.hasMismatchWith(AttendanceStatus.PRESENT))
        assertFalse(badge2.hasMismatchWith(AttendanceStatus.ABSENT))

        val badge3 = summary.studentBadges["stu_3"]!!
        assertEquals(AttendanceStatus.PRESENT, badge3.suggestedClassStatus)
        assertFalse(badge3.hasMismatchWith(AttendanceStatus.LEAVE))
        assertTrue(badge3.markerRoleHindiLabel().contains("बस प्रभारी शिक्षक"))
    }

    @Test
    fun `PasswordSecurityHelper hashes with salted PBKDF2-SHA256, verifies safely, and generates unique Teacher IDs`() {
        val strongPw = "Shajapur@2026"
        val strongResult = com.example.util.PasswordSecurityHelper.validatePasswordStrength(strongPw)
        assertTrue(strongResult.isValid)
        assertEquals(com.example.util.PasswordStrengthLevel.STRONG, strongResult.level)
        assertFalse(com.example.util.PasswordSecurityHelper.validatePasswordStrength("short1!").isValid)
        assertFalse(com.example.util.PasswordSecurityHelper.validatePasswordStrength("NoDigitsHere!").isValid)
        val mediumResult = com.example.util.PasswordSecurityHelper.validatePasswordStrength("alllowercase123")
        assertTrue(mediumResult.isValid)
        assertEquals(com.example.util.PasswordStrengthLevel.MEDIUM, mediumResult.level)

        val hashed1 = com.example.util.PasswordSecurityHelper.hashPassword(strongPw)
        val hashed2 = com.example.util.PasswordSecurityHelper.hashPassword(strongPw)

        assertTrue(hashed1.saltHex.isNotBlank())
        assertTrue(hashed1.hashHex.isNotBlank())
        assertTrue("Each hash must generate a unique random salt", hashed1.saltHex != hashed2.saltHex)
        assertTrue("Hashes for identical passwords must differ due to unique salt", hashed1.hashHex != hashed2.hashHex)
        assertFalse("Hash must never contain plaintext password", hashed1.hashHex.contains(strongPw))

        assertTrue(com.example.util.PasswordSecurityHelper.verifyPassword(strongPw, hashed1.saltHex, hashed1.hashHex))
        assertTrue(com.example.util.PasswordSecurityHelper.verifyPassword(strongPw, hashed2.saltHex, hashed2.hashHex))
        assertFalse(com.example.util.PasswordSecurityHelper.verifyPassword("WrongPass@2026", hashed1.saltHex, hashed1.hashHex))
        assertFalse(com.example.util.PasswordSecurityHelper.verifyPassword(strongPw, hashed2.saltHex, hashed1.hashHex))
        assertFalse(com.example.util.PasswordSecurityHelper.verifyPassword("", hashed1.saltHex, hashed1.hashHex))

        val generatedPw = com.example.util.PasswordSecurityHelper.generateSecurePassword()
        val generatedValidation = com.example.util.PasswordSecurityHelper.validatePasswordStrength(generatedPw)
        assertTrue("Auto-generated password must meet strength requirements", generatedValidation.isValid)
        assertEquals(com.example.util.PasswordStrengthLevel.STRONG, generatedValidation.level)

        assertEquals("TCH-1001", com.example.util.PasswordSecurityHelper.normalizeUserId(" tch-1001 "))
        assertTrue(com.example.util.PasswordSecurityHelper.isValidUserId("TCH-1001"))
        assertFalse(com.example.util.PasswordSecurityHelper.isValidUserId("T!"))

        val nextTeacherId = com.example.util.PasswordSecurityHelper.generateUniqueUserId(
            role = StaffRole.TEACHER,
            existingIds = setOf("TCH-1001", "TCH-1002", "DRV-1001")
        )
        assertEquals("TCH-1003", nextTeacherId)
    }

    @Test
    fun `AttendanceMarkingHelper computes class chips, smart section fallback, daily progress, and filters`() =
        runTest(testDispatcher) {
            val students = listOf(
                Student(id = "s1", name = "Aarav Sharma", rollNo = "101", className = "8", section = "A", fatherName = "Mahesh"),
                Student(id = "s2", name = "Diya Verma", rollNo = "102", className = "8", section = "A", fatherName = "Suresh"),
                Student(id = "s3", name = "Kabir Patel", rollNo = "201", className = "9", section = "B", fatherName = "Ramesh")
            )
            val recordsForToday = listOf(
                AttendanceRecord(
                    id = "owner_1_2026-11-25_8_A",
                    ownerId = "owner_1",
                    dateIso = "2026-11-25",
                    className = "8",
                    section = "A",
                    totalStudents = 2,
                    presentCount = 1,
                    absentCount = 1,
                    entries = mapOf("s1" to "PRESENT", "s2" to "ABSENT")
                )
            )

            val classChips = com.example.util.AttendanceMarkingHelper.buildClassChipInfos(students, recordsForToday)
            assertEquals(listOf("8", "9"), classChips.map { it.className })
            assertTrue(classChips[0].isFullyMarked)
            assertEquals(2, classChips[0].studentCount)
            assertFalse(classChips[1].isFullyMarked)
            assertEquals(1, classChips[1].studentCount)

            // Smart section fallback switches to "B" for class 9 because class 9 only has students in section B
            assertEquals(
                "B",
                com.example.util.AttendanceMarkingHelper.resolveBestSectionForClass("9", "A", students)
            )
            assertEquals(
                "A",
                com.example.util.AttendanceMarkingHelper.resolveBestSectionForClass("8", "A", students)
            )

            val sectionChips9 = com.example.util.AttendanceMarkingHelper.buildSectionChipInfos("9", students, recordsForToday)
            val secB = sectionChips9.first { it.section == "B" }
            assertEquals(1, secB.studentCount)
            assertFalse(secB.isMarked)

            val progress = com.example.util.AttendanceMarkingHelper.computeDailyProgress(students, recordsForToday)
            assertEquals(2, progress.totalActiveClassSections)
            assertEquals(1, progress.markedClassSections)
            assertEquals(1, progress.pendingClassSections)
            assertEquals(50, progress.completionPercent)

            val filteredAbsent = com.example.util.AttendanceMarkingHelper.filterStudents(
                classStudents = students.take(2),
                statusMap = mapOf("s1" to AttendanceStatus.PRESENT, "s2" to AttendanceStatus.ABSENT),
                query = "102",
                filterMode = com.example.util.AttendanceFilterMode.ABSENT
            )
            assertEquals(listOf("s2"), filteredAbsent.map { it.id })

            // Verify markedByNameOverride flows through ViewModel into repository record
            val fakeRepo = FakeAttendanceRepository()
            val vm = AttendanceViewModel(fakeRepo, currentUserId = "teacher_1")
            val perms = EffectivePermissions.from(
                SchoolSettings(ownerId = "owner_1", teacherCanMarkAttendance = true),
                StaffRole.TEACHER
            )
            var saved = false
            vm.saveAttendance(
                ownerId = "owner_1",
                authorizedUids = listOf("owner_1", "teacher_1"),
                dateIso = "2026-11-25",
                className = "9",
                section = "B",
                entries = mapOf("s3" to AttendanceStatus.PRESENT),
                permissions = perms,
                markedByNameOverride = "Sunita Sharma (TCH-1002)"
            ) { saved = it }
            advanceUntilIdle()
            assertTrue(saved)
            assertEquals("Sunita Sharma (TCH-1002)", fakeRepo.lastSavedMarkerName)
        }

    @Test
    fun `AttendancePrintReportHelper builds printable reports by date, class, and history with escaped HTML and CSV`() {
        val students = listOf(
            Student(id = "s1", name = "Aarav <Test>", rollNo = "1", className = "8", section = "A", fatherName = "Mahesh, Sr.", mobileNumber = "9826011111"),
            Student(id = "s2", name = "Diya Verma", rollNo = "2", className = "8", section = "A", fatherName = "Suresh", mobileNumber = "9826022222"),
            Student(id = "s3", name = "Kabir Patel", rollNo = "1", className = "9", section = "B", fatherName = "Ramesh", mobileNumber = "9826033333")
        )
        val records = listOf(
            AttendanceRecord(
                id = "o_2026-11-25_8_A",
                ownerId = "o",
                dateIso = "2026-11-25",
                className = "8",
                section = "A",
                entries = mapOf("s1" to "PRESENT", "s2" to "ABSENT"),
                markedByName = "Sunita Sharma (TCH-1002)",
                markedByRole = "TEACHER"
            ),
            AttendanceRecord(
                id = "o_2026-11-24_8_A",
                ownerId = "o",
                dateIso = "2026-11-24",
                className = "8",
                section = "A",
                entries = mapOf("s1" to "LEAVE", "s2" to "PRESENT"),
                markedByName = "Principal",
                markedByRole = "PRINCIPAL"
            )
        )

        // 1. Specific Class & Date
        val classReport = com.example.util.AttendancePrintReportHelper.buildReportData(
            schoolName = "Sandipani Vidyalaya",
            scope = com.example.util.AttendancePrintScope.SPECIFIC_CLASS_AND_DATE,
            dateIso = "2026-11-25",
            className = "8",
            section = "A",
            students = students,
            attendanceRecords = records
        )
        assertEquals(2, classReport.totalCount)
        assertEquals(1, classReport.presentCount)
        assertEquals(1, classReport.absentCount)
        assertEquals(0, classReport.notMarkedCount)
        assertEquals(50.0, classReport.presentPercent, 0.01)
        assertEquals("Attendance_Class_8_A_2026-11-25", classReport.fileSlug)

        // 2. Specific Date — All Classes (Class 9-B is not marked yet on 2026-11-25)
        val dateReport = com.example.util.AttendancePrintReportHelper.buildReportData(
            schoolName = "Sandipani Vidyalaya",
            scope = com.example.util.AttendancePrintScope.SPECIFIC_DATE_ALL_CLASSES,
            dateIso = "2026-11-25",
            className = null,
            section = null,
            students = students,
            attendanceRecords = records
        )
        assertEquals(3, dateReport.totalCount)
        assertEquals(1, dateReport.notMarkedCount)
        assertEquals("NOT_MARKED", dateReport.rows.last().status)

        // 3. Class History — All Recorded Dates for Class 8-A (2 dates x 2 students = 4 rows)
        val historyReport = com.example.util.AttendancePrintReportHelper.buildReportData(
            schoolName = "Sandipani Vidyalaya",
            scope = com.example.util.AttendancePrintScope.CLASS_HISTORY_ALL_DATES,
            dateIso = "2026-11-25",
            className = "8",
            section = "A",
            students = students,
            attendanceRecords = records
        )
        assertEquals(4, historyReport.totalCount)
        assertEquals(2, historyReport.distinctDatesCount)
        assertEquals(2, historyReport.presentCount)
        assertEquals(1, historyReport.absentCount)
        assertEquals(1, historyReport.leaveCount)

        // 4. Printable HTML escaping + print CSS verification
        val html = com.example.util.AttendancePrintReportHelper.buildPrintableHtml(classReport)
        assertTrue(html.contains("@media print"))
        assertTrue(html.contains("Aarav &lt;Test&gt;"))
        assertFalse("Raw unescaped HTML tag must not appear", html.contains("Aarav <Test>"))
        assertTrue(html.contains("Sunita Sharma (TCH-1002)"))

        // 5. CSV UTF-8 BOM + proper comma quoting
        val csv = com.example.util.AttendancePrintReportHelper.buildCsv(classReport)
        assertTrue(csv.startsWith("\uFEFF"))
        assertTrue(csv.contains("\"Mahesh, Sr.\""))
        assertTrue(csv.contains("PRESENT"))
        assertTrue(csv.contains("ABSENT"))

        // 6. Date helpers
        val availableDates = com.example.util.AttendancePrintReportHelper.availableRecordedDates(records, "2026-11-26")
        assertEquals(listOf("2026-11-26", "2026-11-25", "2026-11-24"), availableDates)
        assertEquals("2026-11-24", com.example.util.AttendancePrintReportHelper.shiftIsoDate("2026-11-25", -1))
        val utcMillis = com.example.util.AttendancePrintReportHelper.isoDateToUtcMillis("2026-11-25")
        assertNotNull(utcMillis)
        assertEquals("2026-11-25", com.example.util.AttendancePrintReportHelper.utcMillisToIsoDate(utcMillis!!))
    }

    @Test
    fun `StudentAttendanceAnalyticsHelper computes overall percentage, streaks, monthly stats, standing tiers, and profile reports`() {
        val student = Student(
            id = "stu_1",
            name = "Aarav Sharma",
            rollNo = "12",
            className = "8",
            section = "A",
            fatherName = "Mahesh Sharma",
            mobileNumber = "9826011111"
        )
        val records = listOf(
            AttendanceRecord(id = "r1", ownerId = "o", dateIso = "2026-11-25", className = "8", section = "A", entries = mapOf("stu_1" to "PRESENT"), markedByName = "Sunita (TCH-1002)", markedByRole = "TEACHER"),
            AttendanceRecord(id = "r2", ownerId = "o", dateIso = "2026-11-24", className = "8", section = "A", entries = mapOf("stu_1" to "PRESENT"), markedByName = "Sunita (TCH-1002)", markedByRole = "TEACHER"),
            AttendanceRecord(id = "r3", ownerId = "o", dateIso = "2026-11-23", className = "8", section = "A", entries = mapOf("stu_1" to "ABSENT"), markedByName = "Principal", markedByRole = "PRINCIPAL"),
            AttendanceRecord(id = "r4", ownerId = "o", dateIso = "2026-10-30", className = "8", section = "A", entries = mapOf("stu_1" to "PRESENT"), markedByName = "Sunita (TCH-1002)", markedByRole = "TEACHER"),
            AttendanceRecord(id = "r5", ownerId = "o", dateIso = "2026-10-29", className = "8", section = "A", entries = mapOf("stu_1" to "LEAVE"), markedByName = "Sunita (TCH-1002)", markedByRole = "TEACHER")
        )

        val summary = com.example.util.StudentAttendanceAnalyticsHelper.computeProfileSummary("stu_1", records)
        assertEquals(5, summary.totalRecordedDays)
        assertEquals(3, summary.presentDays)
        assertEquals(1, summary.absentDays)
        assertEquals(1, summary.leaveDays)
        assertEquals(60.0, summary.overallAttendancePercent, 0.01)
        assertEquals(com.example.util.AttendanceStandingTier.ATTENTION, summary.standingTier)
        assertEquals(2, summary.currentPresentStreak)
        assertEquals("2026-11-25", summary.lastRecordedDateIso)
        assertEquals(AttendanceStatus.PRESENT, summary.lastRecordedStatus)
        assertEquals(listOf("2026-11", "2026-10"), summary.monthlyStats.map { it.yearMonth })
        assertEquals(2, summary.monthlyStats[0].presentDays)
        assertEquals(3, summary.monthlyStats[0].totalDays)

        val noDataSummary = com.example.util.StudentAttendanceAnalyticsHelper.computeProfileSummary("unknown_stu", records)
        assertEquals(0, noDataSummary.totalRecordedDays)
        assertEquals(0.0, noDataSummary.overallAttendancePercent, 0.01)
        assertEquals(com.example.util.AttendanceStandingTier.NO_DATA, noDataSummary.standingTier)

        val singleReport = com.example.util.StudentAttendanceAnalyticsHelper.buildSingleStudentReportData(
            schoolName = "Sandipani Vidyalaya",
            student = student,
            summary = summary
        )
        assertEquals(5, singleReport.totalCount)
        assertEquals(3, singleReport.presentCount)
        assertEquals(60.0, singleReport.presentPercent, 0.01)
        assertTrue(singleReport.reportTitleEn.contains("Aarav Sharma"))

        val waMsg = com.example.util.StudentAttendanceAnalyticsHelper.buildParentWhatsAppSummary(
            schoolName = "Sandipani Vidyalaya",
            student = student,
            summary = summary
        )
        assertTrue(waMsg.contains("60.0%"))
        assertTrue(waMsg.contains("Aarav Sharma"))
    }

    @Test
    fun `AppFontSizeOption defaults to 100 percent and steps cleanly across 80 to 200 percent`() {
        assertEquals(8, com.example.util.AppFontSizeOption.entries.size)
        assertEquals(com.example.util.AppFontSizeOption.ZOOM_100, com.example.util.AppFontSizeOption.DEFAULT)
        assertEquals(1.0f, com.example.util.AppFontSizeOption.DEFAULT.scaleFactor, 0.001f)
        assertEquals(com.example.util.AppFontSizeOption.ZOOM_100, com.example.util.AppFontSizeOption.fromName(null))
        assertEquals(com.example.util.AppFontSizeOption.ZOOM_100, com.example.util.AppFontSizeOption.fromName("unknown"))
        assertEquals(com.example.util.AppFontSizeOption.ZOOM_90, com.example.util.AppFontSizeOption.fromName("SMALL"))
        assertEquals(com.example.util.AppFontSizeOption.ZOOM_125, com.example.util.AppFontSizeOption.fromName("EXTRA_LARGE"))

        val defaultZoom = com.example.util.AppFontSizeOption.DEFAULT
        assertTrue(defaultZoom.canDecrease)
        assertTrue(defaultZoom.canIncrease)
        assertEquals(com.example.util.AppFontSizeOption.ZOOM_90, defaultZoom.decreased())
        assertEquals(com.example.util.AppFontSizeOption.ZOOM_110, defaultZoom.increased())

        // Clamping at 80% and 200% boundaries
        val minZoom = com.example.util.AppFontSizeOption.ZOOM_80
        assertFalse(minZoom.canDecrease)
        assertEquals(com.example.util.AppFontSizeOption.ZOOM_80, minZoom.decreased())

        val maxZoom = com.example.util.AppFontSizeOption.ZOOM_200
        assertFalse(maxZoom.canIncrease)
        assertEquals(com.example.util.AppFontSizeOption.ZOOM_200, maxZoom.increased())
        assertEquals(com.example.util.AppFontSizeOption.ZOOM_175, maxZoom.decreased())
    }
}

