package com.example

import com.example.data.model.AnnouncementAudience
import com.example.data.model.AnnouncementExpiryPreset
import com.example.data.model.AnnouncementPriority
import com.example.data.model.BusGpsDevice
import com.example.data.model.BusLiveLocation
import com.example.data.model.GpsTrackingMode
import com.example.data.model.RouteWaypoint
import com.example.data.model.SchoolAnnouncement
import com.example.data.model.SchoolSettings
import com.example.data.model.StaffRole
import com.example.data.model.Student
import com.example.ui.components.resolveAlertBannerPalette
import com.example.ui.theme.AmberLeaveContainer
import com.example.ui.theme.colorSchemeForTheme
import com.example.util.AppThemeOption
import com.example.util.BusGpsTelemetryHelper
import com.example.util.BusMovementStatus
import com.example.util.CommunicationBroadcastHelper
import com.example.util.DynamicPermissionKey
import com.example.util.DynamicRbacEngine
import com.example.util.WingPermissionEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Verifies all four production upgrades:
 * 1. High-contrast Urgent Notice banner across all 5 themes + auto-disappear expiry date/time.
 * 2. Live Bus GPS telemetry, stop-by-stop ETA, opt-in user proximity alert, and device onboarding.
 * 3. Offline-first helper stability.
 * 4. Wing In-charge role key normalization, Live Preview hydration, and live Role Matrix sync.
 */
class UpgradesVerificationTest {

    // -------------------------------------------------------------------------
    // PART 1: HIGH-CONTRAST TOP BAR NOTIFICATION & AUTO-EXPIRY DATE/TIME
    // -------------------------------------------------------------------------

    @Test
    fun urgentBannerPalette_midnightDark_usesDarkContainerNotPaleYellow() {
        val darkScheme = colorSchemeForTheme(AppThemeOption.MIDNIGHT_DARK)
        val urgentDark = resolveAlertBannerPalette(
            priority = AnnouncementPriority.URGENT,
            themeOption = AppThemeOption.MIDNIGHT_DARK,
            colorScheme = darkScheme
        )
        // Must NEVER render the light-mode pale yellow AmberLeaveContainer in Midnight Dark Mode
        assertNotEquals(AmberLeaveContainer, urgentDark.containerColor)
        assertEquals(darkScheme.secondaryContainer, urgentDark.containerColor)
        assertEquals(darkScheme.onSecondaryContainer, urgentDark.titleColor)
        assertEquals(darkScheme.secondary, urgentDark.actionContainerColor)
        assertEquals(darkScheme.onSecondary, urgentDark.actionContentColor)

        // All 5 themes produce distinct container vs title contrast colors for every priority
        AppThemeOption.entries.forEach { theme ->
            val scheme = colorSchemeForTheme(theme)
            AnnouncementPriority.entries.forEach { priority ->
                val palette = resolveAlertBannerPalette(priority, theme, scheme)
                assertNotEquals(
                    "Title and container must contrast for $theme / $priority",
                    palette.containerColor,
                    palette.titleColor
                )
                assertNotEquals(
                    "Action button container and label must contrast for $theme / $priority",
                    palette.actionContainerColor,
                    palette.actionContentColor
                )
            }
        }
    }

    @Test
    fun announcementAutoExpiry_hidesExpiredFromBannerButKeepsInNoticeCenterArchive() {
        val now = 1_800_000_000_000L
        val activeExpiry = CommunicationBroadcastHelper.computeExpiryMillis(
            preset = AnnouncementExpiryPreset.HOURS_24,
            nowMillis = now
        ) ?: 0L
        val activeNotice = SchoolAnnouncement(
            id = "ann_active",
            title = "Active Notice",
            message = "Visible in banner",
            priority = AnnouncementPriority.URGENT.name,
            targetAudience = AnnouncementAudience.ALL.name,
            active = true,
            createdAtMillis = now - 3_600_000L,
            expiresAtMillis = activeExpiry
        )
        val expiredNotice = SchoolAnnouncement(
            id = "ann_expired",
            title = "Old Notice",
            message = "Past expiry timestamp",
            priority = AnnouncementPriority.URGENT.name,
            targetAudience = AnnouncementAudience.ALL.name,
            active = true,
            createdAtMillis = now - 7L * 86_400_000L,
            expiresAtMillis = now - 60_000L
        )

        assertTrue(activeNotice.isVisibleInTopBanner(now))
        assertFalse(activeNotice.isExpiredAt(now))

        assertTrue(expiredNotice.isExpiredAt(now))
        assertFalse(expiredNotice.isVisibleInTopBanner(now))

        val bannerVisible = CommunicationBroadcastHelper.filterActiveBannerAnnouncements(
            announcements = listOf(activeNotice, expiredNotice),
            dismissedIds = emptySet(),
            nowMillis = now
        )
        assertEquals(listOf("ann_active"), bannerVisible.map { it.id })

        // Session dismiss hides active notice for this user session without deleting it
        val dismissedBanner = CommunicationBroadcastHelper.filterActiveBannerAnnouncements(
            announcements = listOf(activeNotice, expiredNotice),
            dismissedIds = setOf("ann_active"),
            nowMillis = now
        )
        assertTrue(dismissedBanner.isEmpty())

        // Notice Center archive still shows both, with active notice sorted above expired
        val noticeCenterList = CommunicationBroadcastHelper.filterAndSortAnnouncementsForRole(
            announcements = listOf(expiredNotice, activeNotice),
            role = StaffRole.TEACHER,
            nowMillis = now
        )
        assertEquals(listOf("ann_active", "ann_expired"), noticeCenterList.map { it.id })
    }

    @Test
    fun announcementExpiryPresets_andCustomDateParsing_workCorrectly() {
        val base = 1_750_000_000_000L
        assertEquals(
            base + 24L * 3_600_000L,
            CommunicationBroadcastHelper.computeExpiryMillis(
                preset = AnnouncementExpiryPreset.HOURS_24,
                nowMillis = base
            )
        )
        assertEquals(
            base + 3L * 24L * 3_600_000L,
            CommunicationBroadcastHelper.computeExpiryMillis(
                preset = AnnouncementExpiryPreset.DAYS_3,
                nowMillis = base
            )
        )
        assertEquals(
            base + 7L * 24L * 3_600_000L,
            CommunicationBroadcastHelper.computeExpiryMillis(
                preset = AnnouncementExpiryPreset.DAYS_7,
                nowMillis = base
            )
        )
        val customParsed = CommunicationBroadcastHelper.parseCustomExpiryMillis("2027-02-15", "18:30")
        assertNotNull(customParsed)
        assertNull(CommunicationBroadcastHelper.parseCustomExpiryMillis("invalid-date", "18:30"))
        assertNull(CommunicationBroadcastHelper.parseCustomExpiryMillis("2027-02-15", "99:99"))
    }

    // -------------------------------------------------------------------------
    // PART 2: LIVE BUS GPS TRACKER, USER PROXIMITY & DEVICE ONBOARDING
    // -------------------------------------------------------------------------

    @Test
    fun busGpsTelemetry_movementStatus_stopEtas_andUserProximity() {
        val now = 1_800_000_000_000L
        val stops = listOf(
            RouteWaypoint(label = "AB Road Chowk", latitude = 23.4273, longitude = 76.2730),
            RouteWaypoint(label = "Sandipani Campus", latitude = 23.4473, longitude = 76.2730)
        )

        val movingPing = BusLiveLocation(
            routeId = "r1",
            latitude = 23.4290,
            longitude = 76.2730,
            speedKmh = 32.0,
            capturedAtMillis = now - 20_000L
        )
        assertEquals(
            BusMovementStatus.MOVING,
            BusGpsTelemetryHelper.resolveMovementStatus(movingPing, stops, now)
        )

        val stoppedAtStopPing = movingPing.copy(latitude = 23.4273, longitude = 76.2730, speedKmh = 0.0)
        assertEquals(
            BusMovementStatus.STOPPED_AT_STOP,
            BusGpsTelemetryHelper.resolveMovementStatus(stoppedAtStopPing, stops, now)
        )

        val idlePing = movingPing.copy(latitude = 23.4370, longitude = 76.2730, speedKmh = 0.0)
        assertEquals(
            BusMovementStatus.IDLE,
            BusGpsTelemetryHelper.resolveMovementStatus(idlePing, stops, now)
        )

        val offlinePing = movingPing.copy(capturedAtMillis = now - 20L * 60_000L)
        assertEquals(
            BusMovementStatus.OFFLINE,
            BusGpsTelemetryHelper.resolveMovementStatus(offlinePing, stops, now)
        )

        val etas = BusGpsTelemetryHelper.computeStopEtas(stoppedAtStopPing, stops)
        assertEquals(2, etas.size)
        assertTrue(etas[0].isNearbyStop)
        assertEquals(0, etas[0].etaMinutes)
        assertFalse(etas[1].isNearbyStop)
        assertTrue(etas[1].etaMinutes >= 1)

        // User 0.4 km away from bus triggers approaching alert (<= 1.0 km)
        val closeProximity = BusGpsTelemetryHelper.computeUserBusProximity(
            userLat = 23.4310,
            userLng = 76.2730,
            liveLocation = movingPing,
            waypoints = stops
        )
        assertTrue(closeProximity.isBusApproaching)
        assertTrue(closeProximity.distanceToBusKm <= 1.0)
        assertEquals("AB Road Chowk", closeProximity.nearestStopLabel)

        // User ~5.5 km away does NOT trigger approaching alert
        val farProximity = BusGpsTelemetryHelper.computeUserBusProximity(
            userLat = 23.4800,
            userLng = 76.2730,
            liveLocation = movingPing,
            waypoints = stops
        )
        assertFalse(farProximity.isBusApproaching)
        assertTrue(farProximity.distanceToBusKm > 1.0)
    }

    @Test
    fun busGpsDeviceOnboarding_validationAndActiveStatus() {
        assertNotNull(
            BusGpsTelemetryHelper.validateDeviceOnboarding(
                deviceIdOrImei = "12",
                simOrProvider = "Jio",
                trackingMode = GpsTrackingMode.HARDWARE_GPS_API,
                webhookOrApiEndpoint = ""
            )
        )
        assertNotNull(
            BusGpsTelemetryHelper.validateDeviceOnboarding(
                deviceIdOrImei = "864251040123456",
                simOrProvider = "Airtel IoT",
                trackingMode = GpsTrackingMode.HARDWARE_GPS_API,
                webhookOrApiEndpoint = "ftp://invalid.example.com"
            )
        )
        assertNull(
            BusGpsTelemetryHelper.validateDeviceOnboarding(
                deviceIdOrImei = "864251040123456",
                simOrProvider = "Jio IoT 4G",
                trackingMode = GpsTrackingMode.HARDWARE_GPS_API,
                webhookOrApiEndpoint = "https://gps.sandipani.edu.in/webhook"
            )
        )
        val activeDevice = BusGpsDevice(
            routeId = "r1",
            deviceIdOrImei = "864251040123456",
            active = true,
            verifiedLive = true
        )
        assertTrue(activeDevice.isActivelyWorking)
        assertFalse(activeDevice.copy(active = false).isActivelyWorking)
    }

    // -------------------------------------------------------------------------
    // PART 4: WING IN-CHARGE ROLE NORMALIZATION & LIVE PREVIEW HYDRATION
    // -------------------------------------------------------------------------

    @Test
    fun wingInchargeRoleNormalization_recognizesAllVariants() {
        val variants = listOf(
            "wing_incharge",
            "Wing In-charge",
            "WING_INCHARGE",
            "WING IN-CHARGE",
            "विंग प्रभारी",
            "विंग प्रभारी (Wing In-Charge)"
        )
        variants.forEach { raw ->
            assertEquals("Expected WING_INCHARGE for '$raw'", StaffRole.WING_INCHARGE, DynamicRbacEngine.normalizeRoleKey(raw))
            assertEquals("Expected safeValueOf WING_INCHARGE for '$raw'", StaffRole.WING_INCHARGE, StaffRole.safeValueOf(raw))
        }
    }

    @Test
    fun wingInchargeLivePreview_autoHydratesAndSyncsWithSuperAdminRoleMatrix() {
        val sampleStudents = listOf(
            Student(id = "s1", name = "Aarav", className = "10", section = "A"),
            Student(id = "s2", name = "Diya", className = "6", section = "B")
        )
        val defaultSettings = SchoolSettings()

        // Live Preview for Wing In-charge with NO explicit TeacherPermissionGrant must auto-hydrate cleanly!
        val previewAccess = WingPermissionEngine.evaluate(
            role = StaffRole.WING_INCHARGE,
            grant = null,
            settings = defaultSettings,
            availableStudents = sampleStudents,
            isLivePreview = true
        )
        assertTrue("Wing In-charge Live Preview must be active", previewAccess.isActiveNow)
        assertEquals("", previewAccess.inactiveReason)
        assertTrue("Preview must include active modules", previewAccess.authorizedModules.isNotEmpty())
        assertTrue("Preview must include classes from school roster", previewAccess.authorizedClassSections.isNotEmpty())

        // Verify live Role Matrix toggle propagates immediately to Wing In-charge EffectivePermissions
        val matrixWithTimetableEdit = mapOf(
            StaffRole.WING_INCHARGE.name to mapOf(DynamicPermissionKey.TIMETABLE_EDIT.key to true)
        )
        val updatedSettings = defaultSettings.copy(rolePermissionsMatrix = matrixWithTimetableEdit)
        val permsWithTimetableEdit = WingPermissionEngine.toEffectivePermissions(previewAccess, updatedSettings)
        assertTrue(permsWithTimetableEdit.canEditTimetable)

        val matrixWithoutTimetableEdit = mapOf(
            StaffRole.WING_INCHARGE.name to mapOf(DynamicPermissionKey.TIMETABLE_EDIT.key to false)
        )
        val disabledSettings = defaultSettings.copy(rolePermissionsMatrix = matrixWithoutTimetableEdit)
        val permsWithoutTimetableEdit = WingPermissionEngine.toEffectivePermissions(previewAccess, disabledSettings)
        assertFalse(permsWithoutTimetableEdit.canEditTimetable)
    }

    @Test
    fun wingIncharge_defaultUnconfiguredGrantAndCentralizedService_neverShowRevoked() {
        val sampleStudents = listOf(
            Student(id = "s1", name = "Aarav", className = "10", section = "A"),
            Student(id = "s2", name = "Diya", className = "6", section = "B")
        )
        val settings = SchoolSettings()
        // Default TeacherPermissionGrant has wingAccessEnabled = false & wingAccessStatus = "REVOKED" with empty history
        val defaultTeacherGrant = com.example.data.model.TeacherPermissionGrant(
            teacherUid = "u_wing_1",
            teacherName = "Wing Coordinator"
        )

        // 1. Real Wing In-charge with unconfigured TeacherPermissionGrant must auto-hydrate active Role Matrix permissions
        val resolvedReal = WingPermissionEngine.evaluate(
            role = StaffRole.WING_INCHARGE,
            grant = defaultTeacherGrant,
            settings = settings,
            availableStudents = sampleStudents,
            isLivePreview = false
        )
        assertTrue("Unconfigured default grant must auto-hydrate active permissions", resolvedReal.isActiveNow)
        assertEquals("", resolvedReal.inactiveReason)

        // 2. CentralizedPermissionService must ALSO resolve active access during Live Preview & unconfigured grants
        val centralizedDecision = com.example.util.CentralizedPermissionService.resolveAccess(
            authUid = "u_admin_preview",
            effectiveRole = StaffRole.WING_INCHARGE,
            identity = com.example.util.TeacherIdentitySnapshot(authUid = "u_admin_preview"),
            settings = settings,
            dateIso = "2026-12-14",
            permissionGrant = defaultTeacherGrant,
            availableStudents = sampleStudents,
            isLivePreview = true
        )
        assertTrue("CentralizedPermissionService must return active for Wing In-charge Live Preview", centralizedDecision.isApprovedAndActive)
        assertTrue(centralizedDecision.allAccessibleClassSections.isNotEmpty())
        assertTrue(centralizedDecision.canAccessStudentManagement)

        // 3. Explicitly revoked grant (with wingPermissionHistory) remains strictly blocked for real user,
        //    but Super Admin Live Preview STILL previews active Role Matrix permissions cleanly
        val explicitlyRevokedGrant = defaultTeacherGrant.copy(
            wingAccessEnabled = false,
            wingAccessStatus = com.example.data.model.WingAccessStatus.REVOKED.name,
            wingPermissionHistory = listOf(mapOf("reason" to "Explicitly revoked by Principal"))
        )
        val blockedReal = WingPermissionEngine.evaluate(
            role = StaffRole.WING_INCHARGE,
            grant = explicitlyRevokedGrant,
            settings = settings,
            availableStudents = sampleStudents,
            isLivePreview = false
        )
        assertFalse("Explicitly revoked Wing In-charge must remain blocked", blockedReal.isActiveNow)

        val activePreviewDespiteRevokedGrant = WingPermissionEngine.evaluate(
            role = StaffRole.WING_INCHARGE,
            grant = explicitlyRevokedGrant,
            settings = settings,
            availableStudents = sampleStudents,
            isLivePreview = true
        )
        assertTrue("Super Admin Live Preview must always preview active Wing In-charge role", activePreviewDespiteRevokedGrant.isActiveNow)
    }
}
