package com.example

import com.example.data.model.AnnouncementAudience
import com.example.data.model.AnnouncementPriority
import com.example.data.model.ClassWhatsAppGroupLink
import com.example.data.model.SchoolAnnouncement
import com.example.data.model.StaffRole
import com.example.util.ClassSectionKey
import com.example.util.CommunicationBroadcastHelper
import com.example.util.TeacherClassAccessScope
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CommunicationBroadcastHelperTest {

    @Test
    fun whatsappInviteUrlValidationAcceptsOfficialLinksAndRejectsMaliciousUrls() {
        assertTrue(CommunicationBroadcastHelper.isValidWhatsAppInviteUrl("https://chat.whatsapp.com/AbCdEfGh123456"))
        assertTrue(CommunicationBroadcastHelper.isValidWhatsAppInviteUrl("chat.whatsapp.com/XyZ987"))
        assertEquals(
            "https://chat.whatsapp.com/XyZ987",
            CommunicationBroadcastHelper.normalizeWhatsAppInviteUrl("http://chat.whatsapp.com/XyZ987")
        )
        assertFalse(CommunicationBroadcastHelper.isValidWhatsAppInviteUrl("https://chat.whatsapp.com/"))
        assertFalse(CommunicationBroadcastHelper.isValidWhatsAppInviteUrl("https://evil.example.com/chat.whatsapp.com/abc"))
        assertFalse(CommunicationBroadcastHelper.isValidWhatsAppInviteUrl("javascript:alert(1)"))
        assertFalse(CommunicationBroadcastHelper.isValidWhatsAppInviteUrl(""))
    }

    @Test
    fun classTeacherEditScopeRestrictsWhatsAppEditsToAssignedClassOnly() {
        val scopedTeacher = TeacherClassAccessScope(
            isRestrictedToAssignedClasses = true,
            primaryAssignedClasses = listOf(ClassSectionKey("8", "A")),
            delegatedClasses = emptyList(),
            activeDelegationsForTeacher = emptyList()
        )
        assertTrue(
            CommunicationBroadcastHelper.canEditClassWhatsAppGroup(
                StaffRole.TEACHER, scopedTeacher, "8", "A"
            )
        )
        assertFalse(
            CommunicationBroadcastHelper.canEditClassWhatsAppGroup(
                StaffRole.TEACHER, scopedTeacher, "9", "A"
            )
        )
        assertTrue(
            CommunicationBroadcastHelper.canEditClassWhatsAppGroup(
                StaffRole.PRINCIPAL, scopedTeacher, "9", "A"
            )
        )
        assertFalse(
            CommunicationBroadcastHelper.canEditClassWhatsAppGroup(
                StaffRole.STUDENT, TeacherClassAccessScope.UNRESTRICTED, "8", "A"
            )
        )
        assertFalse(
            CommunicationBroadcastHelper.canEditClassWhatsAppGroup(
                StaffRole.PARENT, TeacherClassAccessScope.UNRESTRICTED, "8", "A"
            )
        )
    }

    @Test
    fun prioritizeWhatsAppGroupsPlacesStudentsOwnClassFirstAndHidesInactiveLinks() {
        val groups = listOf(
            ClassWhatsAppGroupLink(
                id = "wa_10_A", className = "10", section = "A",
                inviteUrl = "https://chat.whatsapp.com/Class10A", active = true
            ),
            ClassWhatsAppGroupLink(
                id = "wa_8_A", className = "8", section = "A",
                inviteUrl = "https://chat.whatsapp.com/Class8A", active = true
            ),
            ClassWhatsAppGroupLink(
                id = "wa_7_B", className = "7", section = "B",
                inviteUrl = "https://chat.whatsapp.com/Class7B", active = false
            )
        )

        val forStudent = CommunicationBroadcastHelper.prioritizeWhatsAppGroupsForUser(
            groups = groups,
            preferredClass = "8",
            preferredSection = "A",
            onlyActiveWithValidLink = true
        )
        assertEquals(2, forStudent.size)
        assertEquals("8", forStudent.first().className)
        assertEquals("10", forStudent[1].className)
    }

    @Test
    fun announcementsFilterByRoleAndSortPinnedEmergencyFirst() {
        val list = listOf(
            SchoolAnnouncement(
                id = "a1", title = "Info Notice", message = "Routine update",
                priority = AnnouncementPriority.INFO.name,
                targetAudience = AnnouncementAudience.ALL.name,
                pinned = false, active = true, createdAtMillis = 5000L
            ),
            SchoolAnnouncement(
                id = "a2", title = "Teachers Meeting", message = "Staff room at 2pm",
                priority = AnnouncementPriority.URGENT.name,
                targetAudience = AnnouncementAudience.TEACHERS.name,
                pinned = true, active = true, createdAtMillis = 4000L
            ),
            SchoolAnnouncement(
                id = "a3", title = "Heavy Rain Holiday", message = "School closed today",
                priority = AnnouncementPriority.EMERGENCY.name,
                targetAudience = AnnouncementAudience.ALL.name,
                pinned = true, active = true, createdAtMillis = 3000L
            ),
            SchoolAnnouncement(
                id = "a4", title = "Old Archived", message = "Expired",
                priority = AnnouncementPriority.EMERGENCY.name,
                targetAudience = AnnouncementAudience.ALL.name,
                pinned = true, active = false, createdAtMillis = 9000L
            )
        )

        val studentView = CommunicationBroadcastHelper.filterAndSortAnnouncementsForRole(
            announcements = list,
            role = StaffRole.STUDENT,
            includeInactiveForAdmin = false
        )
        assertEquals(listOf("a3", "a1"), studentView.map { it.id })

        val teacherView = CommunicationBroadcastHelper.filterAndSortAnnouncementsForRole(
            announcements = list,
            role = StaffRole.TEACHER,
            includeInactiveForAdmin = false
        )
        assertEquals(listOf("a3", "a2", "a1"), teacherView.map { it.id })

        val adminView = CommunicationBroadcastHelper.filterAndSortAnnouncementsForRole(
            announcements = list,
            role = StaffRole.PRINCIPAL,
            includeInactiveForAdmin = true
        )
        assertEquals(listOf("a3", "a2", "a1", "a4"), adminView.map { it.id })
    }

    @Test
    fun newlyArrivedAlertsExcludePreviousIdsAndSelfBroadcasts() {
        val incoming = listOf(
            SchoolAnnouncement(id = "a1", active = true, createdByUid = "principal1"),
            SchoolAnnouncement(id = "a2", active = true, createdByUid = "principal1"),
            SchoolAnnouncement(id = "a3", active = true, createdByUid = "teacher1")
        )
        val newForTeacher = CommunicationBroadcastHelper.findNewlyArrivedAlerts(
            previousIds = setOf("a1"),
            currentAnnouncements = incoming,
            currentUserUid = "teacher1"
        )
        assertEquals(listOf("a2"), newForTeacher.map { it.id })
    }
}
