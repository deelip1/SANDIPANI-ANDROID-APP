package com.example.util

import com.example.data.model.AcademicDataScopeOverride
import com.example.data.model.BusRoute
import com.example.data.model.EffectivePermissions
import com.example.data.model.SchoolSettings
import com.example.data.model.StaffProfile
import com.example.data.model.StaffRole
import com.example.data.model.Student
import com.example.data.model.TransportMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BusReportEngineTest {

    private fun sampleRoutes(): List<BusRoute> = listOf(
        BusRoute(
            id = "route_10",
            routeNo = "Route-10",
            routeName = "Shajapur - Maksi",
            busNumber = "MP-42-P-0110",
            stops = "Maksi, Tukrana, Shajapur",
            driverName = "RameshDriver",
            driverMobile = "9876500010",
            driverUid = "drv_10",
            driverStaffId = "DRV-1010",
            conductorName = "SureshCond",
            conductorMobile = "9876500011",
            conductorUid = "cnd_10",
            conductorStaffId = "CND-1010",
            inchargeTeacherName = "Anita Mam",
            inchargeTeacherUid = "tch_incharge",
            inchargeTeacherStaffId = "TCH-2010",
            busCapacity = 40,
            active = true
        ),
        BusRoute(
            id = "route_2",
            routeNo = "Route-2",
            routeName = "Shajapur - Bercha",
            busNumber = "MP-42-P-0102",
            stops = "Bercha, Sunderci, Lalghati",
            driverName = "MaheshDriver",
            driverMobile = "9876500002",
            driverUid = "drv_2",
            driverStaffId = "DRV-1002",
            busCapacity = 32,
            active = true
        )
    )

    private fun sampleStudents(): List<Student> = listOf(
        Student(
            id = "stu_1",
            name = "Aarav Sharma",
            fatherName = "Rajesh Sharma",
            className = "10",
            section = "A",
            rollNo = "12",
            scholarNo = "SCH-101",
            transportMode = TransportMode.SCHOOL_BUS.name,
            busRouteNo = "Route-10",
            busStopName = "Maksi",
            mobileNumber = "+91 9876543210"
        ),
        Student(
            id = "stu_2",
            name = "Bhavna Verma",
            fatherName = "Suresh Verma",
            className = "2",
            section = "B",
            rollNo = "5",
            scholarNo = "SCH-022",
            transportMode = TransportMode.SCHOOL_BUS.name,
            busRouteNo = "Route-2",
            busStopName = "Sunderci",
            mobileNumber = "invalid",
            alternateMobile = "09123456789"
        ),
        Student(
            id = "stu_3",
            name = "Chirag Patel",
            fatherName = "Mahesh Patel",
            className = "Nursery",
            section = "A",
            rollNo = "1",
            scholarNo = "SCH-001",
            transportMode = TransportMode.SELF.name,
            busRouteNo = "Route-2",
            busStopName = "Bercha",
            mobileNumber = "8888877777 / 7777766666"
        ),
        Student(
            id = "stu_unassigned",
            name = "Deepak Joshi",
            fatherName = "Kailash Joshi",
            className = "7",
            section = "A",
            rollNo = "19",
            scholarNo = "SCH-075",
            transportMode = TransportMode.SCHOOL_BUS.name,
            busRouteNo = "",
            busStopName = "",
            villageName = "Kheda",
            mobileNumber = "",
            extraPhoneCandidates = listOf("9988776655")
        ),
        Student(
            id = "stu_pedestrian",
            name = "Esha Gupta",
            fatherName = "Mohan Gupta",
            className = "12",
            section = "A",
            rollNo = "3",
            scholarNo = "SCH-200",
            transportMode = TransportMode.WALKING.name,
            busRouteNo = "",
            busStopName = "",
            mobileNumber = "9000011111"
        )
    )

    @Test
    fun `isBusUsingStudent identifies school bus mode and route-linked students`() {
        val students = sampleStudents()
        val knownRoutes = setOf("route-2", "route-10")

        assertTrue(BusReportEngine.isBusUsingStudent(students[0], knownRoutes))
        assertTrue(BusReportEngine.isBusUsingStudent(students[1], knownRoutes))
        assertTrue(BusReportEngine.isBusUsingStudent(students[2], knownRoutes))
        assertTrue(BusReportEngine.isBusUsingStudent(students[3], knownRoutes))
        assertFalse(BusReportEngine.isBusUsingStudent(students[4], knownRoutes))
    }

    @Test
    fun `resolveBestContactPhone handles primary, alternate, multi-number, extra candidates and invalid`() {
        val students = sampleStudents()

        assertEquals("9876543210" to "9876543210", BusReportEngine.resolveBestContactPhone(students[0]))
        assertEquals("9123456789" to "9123456789", BusReportEngine.resolveBestContactPhone(students[1]))
        assertEquals("8888877777" to "8888877777", BusReportEngine.resolveBestContactPhone(students[2]))
        assertEquals("9988776655" to "9988776655", BusReportEngine.resolveBestContactPhone(students[3]))

        val invalidOnly = Student(id = "x", mobileNumber = "12345", alternateMobile = "abc")
        val (fallback, validTen) = BusReportEngine.resolveBestContactPhone(invalidOnly)
        assertEquals("12345", fallback)
        assertNull(validTen)
    }

    @Test
    fun `maskPhoneForDisplay masks ten digit numbers while keeping N A safe`() {
        assertEquals("XXXXXX3210", BusReportEngine.maskPhoneForDisplay("9876543210"))
        assertEquals("XXXXXX3210", BusReportEngine.maskPhoneForDisplay("+91 98765-43210"))
        assertEquals("N/A", BusReportEngine.maskPhoneForDisplay(""))
        assertEquals("N/A", BusReportEngine.maskPhoneForDisplay("N/A"))
        assertEquals("XXXX", BusReportEngine.maskPhoneForDisplay("123"))
    }

    @Test
    fun `classSortOrder orders lower classes before higher numeric classes`() {
        val sorted = listOf("12", "2", "Nursery", "10", "UKG", "1", "LKG")
            .sortedBy { BusReportEngine.classSortOrder(it) }
        assertEquals(listOf("Nursery", "LKG", "UKG", "1", "2", "10", "12"), sorted)
    }

    @Test
    fun `principal access includes all bus students routes and unassigned bucket sorted naturally`() {
        val settings = SchoolSettings()
        val scope = BusReportEngine.resolveAccessScope(
            role = StaffRole.PRINCIPAL,
            permissions = EffectivePermissions.from(settings, StaffRole.PRINCIPAL),
            currentUserId = "principal_1",
            staffProfile = null,
            allStudents = sampleStudents(),
            scopedStudents = emptyList(),
            accessibleRoutes = sampleRoutes()
        )

        assertTrue(scope.canAccess)
        assertTrue(scope.isFullSchoolAccess)
        assertTrue(scope.canUnmaskPhone)
        assertTrue(scope.defaultShowFullPhone)
        assertEquals(4, scope.scopedBusStudents.size)
        assertEquals(1, scope.unassignedBusStudents.size)

        val snapshot = BusReportEngine.buildReport(scope)
        assertEquals(2, snapshot.kpis.totalActiveRoutes)
        assertEquals(4, snapshot.kpis.totalBusStudents)
        assertEquals(4, snapshot.kpis.filteredResultCount)
        assertEquals(1, snapshot.kpis.unassignedCount)

        // Route-2 must sort before Route-10 (natural sort), followed by Unassigned bucket
        assertEquals(listOf("Route-2", "Route-10", "Unassigned"), snapshot.routeGroups.map { it.routeNo })
        assertEquals(2, snapshot.routeGroups[0].students.size)
        assertEquals(32, snapshot.routeGroups[0].seatCapacity)
        assertEquals(1, snapshot.routeGroups[1].students.size)

        // Class groups sorted Nursery -> 2 -> 7 -> 10
        assertEquals(listOf("Nursery-A", "2-B", "7-A", "10-A"), snapshot.classGroups.map { it.classSectionLabel })
    }

    @Test
    fun `student and parent roles are strictly denied bus report access`() {
        val settings = SchoolSettings()
        val studentScope = BusReportEngine.resolveAccessScope(
            role = StaffRole.STUDENT,
            permissions = EffectivePermissions.from(settings, StaffRole.STUDENT),
            currentUserId = "stu_1",
            staffProfile = null,
            allStudents = sampleStudents(),
            scopedStudents = sampleStudents(),
            accessibleRoutes = sampleRoutes()
        )
        assertFalse(studentScope.canAccess)

        val parentScope = BusReportEngine.resolveAccessScope(
            role = StaffRole.PARENT,
            permissions = EffectivePermissions.from(settings, StaffRole.PARENT),
            currentUserId = "prt_1",
            staffProfile = null,
            allStudents = sampleStudents(),
            scopedStudents = sampleStudents(),
            accessibleRoutes = sampleRoutes()
        )
        assertFalse(parentScope.canAccess)
    }

    @Test
    fun `driver role strictly sees only assigned route students with masked phones by default`() {
        val settings = SchoolSettings()
        val driverProfile = StaffProfile(
            id = "drv_2",
            userId = "drv_2",
            role = StaffRole.DRIVER.name,
            assignedBusRoutes = listOf("Route-2")
        )
        val scope = BusReportEngine.resolveAccessScope(
            role = StaffRole.DRIVER,
            permissions = EffectivePermissions.from(settings, StaffRole.DRIVER, driverProfile),
            currentUserId = "drv_2",
            staffProfile = driverProfile,
            allStudents = sampleStudents(),
            scopedStudents = emptyList(),
            accessibleRoutes = sampleRoutes()
        )

        assertTrue(scope.canAccess)
        assertTrue(scope.isTransportCrewScoped)
        assertFalse(scope.defaultShowFullPhone)
        assertEquals(listOf("Route-2"), scope.scopedRoutes.map { it.routeNo })
        assertEquals(setOf("stu_2", "stu_3"), scope.scopedBusStudents.map { it.id }.toSet())
        assertTrue(scope.unassignedBusStudents.isEmpty())
    }

    @Test
    fun `teacher with route incharge access sees assigned classes plus incharge route students`() {
        val settings = SchoolSettings()
        val teacherProfile = StaffProfile(
            id = "tch_incharge",
            userId = "tch_incharge",
            role = StaffRole.CLASS_TEACHER.name,
            classTeacherClass = "2",
            classTeacherSection = "B"
        )
        val teacherAccessScope = TeacherClassAccessScope(
            isRestrictedToAssignedClasses = true,
            primaryAssignedClasses = listOf(ClassSectionKey("2", "B")),
            delegatedClasses = emptyList(),
            activeDelegationsForTeacher = emptyList()
        )
        val scope = BusReportEngine.resolveAccessScope(
            role = StaffRole.CLASS_TEACHER,
            permissions = EffectivePermissions.from(settings, StaffRole.CLASS_TEACHER, teacherProfile),
            currentUserId = "tch_incharge",
            staffProfile = teacherProfile,
            allStudents = sampleStudents(),
            scopedStudents = listOf(sampleStudents()[1]), // Class 2-B student
            accessibleRoutes = sampleRoutes(),
            teacherAccessScope = teacherAccessScope,
            resolvedAcademicDataScope = AcademicDataScopeOverride.ASSIGNED_ONLY
        )

        assertTrue(scope.canAccess)
        assertTrue(scope.defaultShowFullPhone)
        // stu_2 (Class 2-B on Route-2) + stu_1 (Class 10-A on incharge Route-10)
        assertEquals(setOf("stu_1", "stu_2"), scope.scopedBusStudents.map { it.id }.toSet())
    }

    @Test
    fun `filters and search query narrow rows and keep serial numbers sequential`() {
        val settings = SchoolSettings()
        val scope = BusReportEngine.resolveAccessScope(
            role = StaffRole.ADMIN,
            permissions = EffectivePermissions.from(settings, StaffRole.ADMIN),
            currentUserId = "adm_1",
            staffProfile = null,
            allStudents = sampleStudents(),
            scopedStudents = emptyList(),
            accessibleRoutes = sampleRoutes()
        )

        val routeFiltered = BusReportEngine.buildReport(
            scope,
            BusReportFilterState(
                scope = BusReportFilterScope.SINGLE_ROUTE,
                selectedRouteNo = "Route-2",
                searchQuery = "sunderci"
            )
        )
        assertEquals(1, routeFiltered.filteredRows.size)
        assertEquals(1, routeFiltered.filteredRows.first().serialNo)
        assertEquals("Bhavna Verma", routeFiltered.filteredRows.first().studentName)

        val unassignedOnly = BusReportEngine.buildReport(
            scope,
            BusReportFilterState(scope = BusReportFilterScope.UNASSIGNED_ONLY)
        )
        assertEquals(1, unassignedOnly.filteredRows.size)
        assertEquals("Deepak Joshi", unassignedOnly.filteredRows.first().studentName)
        assertEquals("Kheda", unassignedOnly.filteredRows.first().pickupStop)
    }

    @Test
    fun `whatsApp summary omits phone numbers when includePhoneNumbers is false`() {
        val settings = SchoolSettings()
        val scope = BusReportEngine.resolveAccessScope(
            role = StaffRole.PRINCIPAL,
            permissions = EffectivePermissions.from(settings, StaffRole.PRINCIPAL),
            currentUserId = "p1",
            staffProfile = null,
            allStudents = sampleStudents(),
            scopedStudents = emptyList(),
            accessibleRoutes = sampleRoutes()
        )
        val filter = BusReportFilterState(
            scope = BusReportFilterScope.SINGLE_ROUTE,
            selectedRouteNo = "Route-10"
        )
        val snapshot = BusReportEngine.buildReport(scope, filter)

        val maskedSummary = BusReportEngine.buildWhatsAppTextSummary(
            schoolName = "Sandipani School",
            activeTab = BusReportViewTab.ROUTE_WISE,
            snapshot = snapshot,
            filters = filter,
            includePhoneNumbers = false
        )
        assertTrue(maskedSummary.contains("Aarav Sharma"))
        assertFalse(maskedSummary.contains("9876543210"))

        val unmaskedSummary = BusReportEngine.buildWhatsAppTextSummary(
            schoolName = "Sandipani School",
            activeTab = BusReportViewTab.ROUTE_WISE,
            snapshot = snapshot,
            filters = filter,
            includePhoneNumbers = true
        )
        assertTrue(unmaskedSummary.contains("9876543210"))
    }
}
