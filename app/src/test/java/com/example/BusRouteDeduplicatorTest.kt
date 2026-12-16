package com.example

import com.example.data.model.BusRoute
import com.example.ui.components.StudentBusRoutePickerHelper
import com.example.ui.screens.BusRouteFilterHelper
import com.example.ui.screens.BusRouteFilterMode
import com.example.util.BusRouteDeduplicator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BusRouteDeduplicatorTest {

    @Test
    fun normalizeRouteKey_unifiesCommonPrefixAndZeroPaddingVariants() {
        val variants = listOf("Route 1", "Route-01", "R-01", "R-1", "RT-01", "01", "1", "रूट 1")
        val keys = variants.map { BusRouteDeduplicator.normalizeRouteKey(it) }.toSet()
        assertEquals(setOf("NUM:1"), keys)

        assertEquals("ALNUM:1a", BusRouteDeduplicator.normalizeRouteKey("Route 1A"))
        assertEquals("ALNUM:1a", BusRouteDeduplicator.normalizeRouteKey("R-01A"))
        assertNotEquals(
            BusRouteDeduplicator.normalizeRouteKey("Route 1"),
            BusRouteDeduplicator.normalizeRouteKey("Route 10")
        )
    }

    @Test
    fun deduplicate_collapsesTripleRepeatedRoutesAndMergesComplementaryFields() {
        val copy1 = BusRoute(
            id = "dup_1",
            ownerId = "owner_1",
            routeNo = "Route 1",
            routeName = "Shajapur Main Route",
            busNumber = "MP-42-P-1001",
            driverName = "Ramesh Yadav",
            driverMobile = "9876543210",
            stops = "AB Road, Nai Sadak",
            routeWaypoints = listOf("AB Road", "Nai Sadak"),
            active = true
        )
        val copy2 = BusRoute(
            id = "dup_2",
            ownerId = "owner_1",
            routeNo = "R-01",
            routeName = "Route R-01",
            busNumber = "PENDING-R-01",
            conductorName = "Suresh Sharma",
            conductorMobile = "9876500001",
            gpsTrackingId = "GPS-101",
            active = true
        )
        val copy3 = BusRoute(
            id = "dup_3",
            ownerId = "owner_1",
            routeNo = "1",
            routeName = "Route 1",
            busNumber = "MP-42-P-1001",
            inchargeTeacherName = "Anil Verma",
            inchargeTeacherMobile = "9876500002",
            stops = "AB Road, Nai Sadak, Lalghati, School Gate",
            routeWaypoints = listOf("Lalghati", "School Gate"),
            active = true
        )

        val unique = BusRouteDeduplicator.deduplicate(listOf(copy1, copy2, copy3))
        assertEquals(1, unique.size)

        val merged = unique.first()
        assertEquals("MP-42-P-1001", merged.busNumber)
        assertEquals("Shajapur Main Route", merged.routeName)
        assertEquals("Ramesh Yadav", merged.driverName)
        assertEquals("Suresh Sharma", merged.conductorName)
        assertEquals("Anil Verma", merged.inchargeTeacherName)
        assertEquals("GPS-101", merged.gpsTrackingId)
        assertEquals(4, merged.routeWaypoints.size)
        assertTrue(merged.stops.contains("School Gate"))

        val groups = BusRouteDeduplicator.groupDuplicates(listOf(copy1, copy2, copy3))
        assertEquals(1, groups.size)
        assertEquals(2, groups.first().duplicateDocIds.size)
        assertTrue(groups.first().winnerNeedsUpdate)
    }

    @Test
    fun deduplicate_preservesDistinctRoutesAndSortsNaturally() {
        val routes = listOf(
            BusRoute(id = "r10", ownerId = "o", routeNo = "R-10", routeName = "Route 10", busNumber = "MP-42-1010"),
            BusRoute(id = "r2_a", ownerId = "o", routeNo = "R-02", routeName = "Route 2", busNumber = "MP-42-1002"),
            BusRoute(id = "r2_b", ownerId = "o", routeNo = "Route 2", routeName = "Route 2", busNumber = "MP-42-1002"),
            BusRoute(id = "r2_c", ownerId = "o", routeNo = "2", routeName = "Route 2", busNumber = "MP-42-1002"),
            BusRoute(id = "r1", ownerId = "o", routeNo = "R-01", routeName = "Route 1", busNumber = "MP-42-1001")
        )

        val unique = BusRouteDeduplicator.deduplicate(routes)
        assertEquals(3, unique.size)
        assertEquals(
            listOf("NUM:1", "NUM:2", "NUM:10"),
            unique.map { BusRouteDeduplicator.normalizeRouteKey(it.routeNo) }
        )

        // Verify UI filter helpers also never repeat routes
        val adminFiltered = BusRouteFilterHelper.filterRoutes(routes, "", BusRouteFilterMode.ALL)
        assertEquals(3, adminFiltered.size)

        val pickerFiltered = StudentBusRoutePickerHelper.filterRoutes(routes, "")
        assertEquals(3, pickerFiltered.size)

        val matched = StudentBusRoutePickerHelper.findMatchingRoute(routes, "Route 2")
        assertNotNull(matched)
    }

    @Test
    fun canonicalDocId_isDeterministicAndFirestoreCompliant() {
        val id1 = BusRouteDeduplicator.canonicalDocId("owner_abc", "Route 1", "MP-42-1001")
        val id2 = BusRouteDeduplicator.canonicalDocId("owner_abc", "R-01", "MP-42-1001")
        val id3 = BusRouteDeduplicator.canonicalDocId("owner_abc", "1", "MP-42-1001")
        assertEquals(id1, id2)
        assertEquals(id2, id3)
        assertTrue(Regex("^[a-zA-Z0-9_\\-]{1,128}$").matches(id1))
    }
}
