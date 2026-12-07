package com.example

import com.example.data.model.SCHOOL_FULL_NAME_EN
import com.example.data.model.SCHOOL_FULL_NAME_HI
import com.example.data.model.StaffProfile
import com.example.data.model.StaffRecord
import com.example.data.model.StaffRole
import com.example.data.model.Student
import com.example.util.BirthdayHelper
import com.example.util.BirthdayMessageLanguage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class BirthdayHelperTest {

    @Test
    fun findsStudentsAndStaffDirectoryBirthdaysWithoutDuplicates() {
        val today = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 5, 8, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }

        val students = listOf(
            Student(
                id = "stu_1",
                name = "Aarav Sharma",
                className = "6",
                section = "A",
                rollNo = "12",
                dateOfBirth = "05/12/2014",
                mobileNumber = "9876543210"
            ),
            Student(
                id = "stu_2",
                name = "Diya Verma",
                className = "8",
                section = "B",
                rollNo = "4",
                dateOfBirth = "08/12/2012",
                mobileNumber = "9876543211"
            )
        )
        val staffProfiles = listOf(
            StaffProfile(
                id = "sp_1",
                userId = "uid_mehrun",
                displayName = "MEHRUN NISHA",
                role = StaffRole.TEACHER.name,
                designation = "Teacher",
                dateOfBirth = "05/12/1984",
                mobileNumber = "9893204388"
            )
        )
        val staffRecords = listOf(
            // Duplicate of staffProfiles (should be deduplicated)
            StaffRecord(
                id = "sr_1",
                fullName = "MEHRUN NISHA",
                role = StaffRole.TEACHER.name,
                designation = "Madhyamik Shikshak",
                dateOfBirth = "05/12/1984",
                mobileNumber = "9893204388"
            ),
            // Unique bus staff user (should be included)
            StaffRecord(
                id = "sr_2",
                fullName = "Ramesh Driver",
                role = StaffRole.BUS_STAFF.name,
                designation = "Bus Staff",
                dateOfBirth = "07-12-1988",
                mobileNumber = "9999888877"
            )
        )

        val celebrants = BirthdayHelper.findBirthdayCelebrants(
            students = students,
            staffMembers = staffProfiles,
            staffRecords = staffRecords,
            todayCal = today,
            upcomingWindowDays = 7
        )

        assertEquals(4, celebrants.size)
        assertEquals(2, celebrants.count { it.isToday })
        assertTrue(celebrants.any { it.name == "Aarav Sharma" && !it.isTeacherOrStaff && it.isToday })
        assertTrue(celebrants.any { it.name == "MEHRUN NISHA" && it.isTeacherOrStaff && it.isToday })
        assertTrue(celebrants.any { it.name == "Ramesh Driver" && it.isTeacherOrStaff && it.daysUntil == 2 })
    }

    @Test
    fun buildsHindiEnglishAndBilingualPreMessagesForStudentsAndOtherUsers() {
        val studentCelebrant = BirthdayHelper.fromStudent(
            Student(
                id = "s1",
                name = "Ananya Patel",
                className = "10",
                section = "A",
                rollNo = "1",
                dateOfBirth = "05/12/2010"
            )
        )
        val staffCelebrant = BirthdayHelper.fromStaffRecord(
            StaffRecord(
                id = "t1",
                fullName = "MEHRUN NISHA",
                role = StaffRole.TEACHER.name,
                designation = "Teacher",
                dateOfBirth = "05/12/1984"
            )
        )

        val stuHindi = BirthdayHelper.buildBirthdayWishMessage(
            celebrant = studentCelebrant,
            schoolName = SCHOOL_FULL_NAME_HI,
            language = BirthdayMessageLanguage.HINDI,
            templateIndex = 0
        )
        val stuEnglish = BirthdayHelper.buildBirthdayWishMessage(
            celebrant = studentCelebrant,
            schoolName = SCHOOL_FULL_NAME_HI,
            language = BirthdayMessageLanguage.ENGLISH,
            templateIndex = 0
        )
        val stuBilingual = BirthdayHelper.buildBirthdayWishMessage(
            celebrant = studentCelebrant,
            schoolName = SCHOOL_FULL_NAME_HI,
            language = BirthdayMessageLanguage.BILINGUAL,
            templateIndex = 0
        )

        assertTrue(stuHindi.contains("जन्मदिन") && stuHindi.contains("Ananya Patel"))
        assertFalse(stuHindi.contains("Happy Birthday"))
        assertTrue(stuEnglish.contains("Happy Birthday") && stuEnglish.contains(SCHOOL_FULL_NAME_EN))
        assertFalse(stuEnglish.contains("जन्मदिन"))
        assertTrue(stuBilingual.contains("जन्मदिन") && stuBilingual.contains("Happy Birthday"))

        val staffHindi = BirthdayHelper.buildBirthdayWishMessage(
            celebrant = staffCelebrant,
            schoolName = SCHOOL_FULL_NAME_HI,
            language = BirthdayMessageLanguage.HINDI,
            templateIndex = 0
        )
        val staffEnglish = BirthdayHelper.buildBirthdayWishMessage(
            celebrant = staffCelebrant,
            schoolName = SCHOOL_FULL_NAME_HI,
            language = BirthdayMessageLanguage.ENGLISH,
            templateIndex = 1
        )
        assertTrue(staffHindi.contains("आदरणीय") && staffHindi.contains("MEHRUN NISHA"))
        assertTrue(staffEnglish.contains("Happy Birthday") && staffEnglish.contains("MEHRUN NISHA"))
    }
}
