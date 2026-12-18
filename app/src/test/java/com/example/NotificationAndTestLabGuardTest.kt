package com.example

import com.example.data.model.AppNotification
import com.example.data.model.TeacherRegistration
import com.example.util.TestLabRegistrationDetector
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NotificationAndTestLabGuardTest {

    @Test
    fun detectsCloudTestLabAccountsByEmailDomain() {
        assertTrue(TestLabRegistrationDetector.isTestLabEmail("crawler123@cloudtestlabaccounts.com"))
        assertTrue(TestLabRegistrationDetector.isTestLabEmail("  USER@CloudTestLabAccounts.COM  "))
        assertFalse(TestLabRegistrationDetector.isTestLabEmail("teacher.shajapur@gmail.com"))
        assertFalse(TestLabRegistrationDetector.isTestLabEmail(""))
    }

    @Test
    fun detectsAutomatedCrawlerNamesIncludingNuageLaboratoire() {
        assertTrue(TestLabRegistrationDetector.isTestLabCrawlerName("Nuage Laboratoire"))
        assertTrue(TestLabRegistrationDetector.isTestLabCrawlerName("  nuage   laboratoire  "))
        assertTrue(TestLabRegistrationDetector.isTestLabCrawlerName("Firebase Test Lab Crawler"))
        assertFalse(TestLabRegistrationDetector.isTestLabCrawlerName("Ramesh Kumar Sharma"))
    }

    @Test
    fun detectsTestLabAccountAcrossRegistrationAndNotificationModels() {
        val botReg = TeacherRegistration(
            id = "bot_1",
            fullName = "Nuage Laboratoire",
            email = "test.user@cloudtestlabaccounts.com"
        )
        assertTrue(TestLabRegistrationDetector.isAutomatedTestLabRegistration(botReg))

        val botNotif = AppNotification(
            id = "notif_1",
            title = "New Teacher Registration Pending Approval",
            applicantName = "Nuage Laboratoire",
            applicantEmail = "bot@cloudtestlabaccounts.com"
        )
        assertTrue(TestLabRegistrationDetector.isAutomatedTestLabNotification(botNotif))

        val realReg = TeacherRegistration(
            id = "teacher_1",
            fullName = "Sunita Verma",
            email = "sunita.verma@gmail.com",
            designation = "PGT Mathematics"
        )
        val realNotif = AppNotification(
            id = "notif_2",
            title = "New Teacher Registration Pending Approval",
            applicantName = "Sunita Verma",
            applicantEmail = "sunita.verma@gmail.com"
        )
        assertFalse(TestLabRegistrationDetector.isAutomatedTestLabRegistration(realReg))
        assertFalse(TestLabRegistrationDetector.isAutomatedTestLabNotification(realNotif, realReg))
    }
}
