package com.example.util

import com.example.data.model.AppNotificationType
import com.example.data.model.BusTripType
import com.example.data.model.StaffRole
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class AttendanceAlertContent(
    val type: AppNotificationType,
    val title: String,
    val message: String,
    val dateTimeLabel: String,
    val roleLabel: String,
    val subjectLabel: String
)

/**
 * Pure bilingual formatter for timestamped attendance notifications sent to BOTH Admin/Principal
 * and relevant Class Teacher(s) whenever attendance is marked by a Bus Conductor, Bus Driver,
 * Bus In-Charge Teacher, or Class Teacher — including Arrival Date & Time and Departure Date & Time.
 */
object AttendanceNotificationFormatter {

    fun formatDateTime(dateIso: String, nowMillis: Long): String {
        val timeText = SimpleDateFormat("hh:mm a", Locale.US).format(Date(nowMillis))
        val cleanDate = dateIso.trim().ifBlank {
            SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(nowMillis))
        }
        return "$cleanDate • $timeText"
    }

    fun formatRoleLabel(role: StaffRole): String = when (role) {
        StaffRole.CONDUCTOR -> "कंडक्टर (Conductor)"
        StaffRole.DRIVER -> "चालक (Driver)"
        StaffRole.BUS_STAFF -> "बस स्टाफ (Bus Staff)"
        StaffRole.BUS_INCHARGE -> "बस प्रभारी (Bus In-Charge)"
        StaffRole.CLASS_TEACHER -> "कक्षा शिक्षक (Class Teacher)"
        StaffRole.TEACHER -> "कक्षा / बस प्रभारी शिक्षक (Teacher)"
        StaffRole.PRINCIPAL, StaffRole.ADMIN, StaffRole.SUPER_ADMIN, StaffRole.VICE_PRINCIPAL -> "प्राचार्य / एडमिन (Admin)"
        else -> role.englishLabel
    }

    fun buildBusAttendanceAlert(
        dateIso: String,
        tripType: BusTripType,
        routeNo: String,
        busNumber: String,
        markedByName: String,
        markedByRole: StaffRole,
        totalStudents: Long,
        pickedUpOrDroppedCount: Long,
        absentCount: Long,
        parentPickupCount: Int = 0,
        nowMillis: Long,
        affectedClassesSummary: String = ""
    ): AttendanceAlertContent {
        val dtLabel = formatDateTime(dateIso, nowMillis)
        val roleLabel = formatRoleLabel(markedByRole)
        val isArrival = tripType == BusTripType.MORNING_PICKUP
        val notifType = if (isArrival) {
            AppNotificationType.BUS_ATTENDANCE_ARRIVAL
        } else {
            AppNotificationType.BUS_ATTENDANCE_DEPARTURE
        }
        val title = if (isArrival) {
            "🚌 बस आगमन (Arrival) • $routeNo ($busNumber) • $dtLabel"
        } else {
            "🚌 बस प्रस्थान (Departure) • $routeNo ($busNumber) • $dtLabel"
        }
        val eventLine = if (isArrival) {
            "आगमन उपस्थिति दिनांक व समय (Arrival Date & Time): $dtLabel"
        } else {
            "प्रस्थान उपस्थिति दिनांक व समय (Departure Date & Time): $dtLabel"
        }
        val countLine = if (isArrival) {
            "बस पिकअप (Present): $pickedUpOrDroppedCount / $totalStudents | अनुपस्थित: $absentCount"
        } else {
            "सुरक्षित प्रस्थान (Departed/Dropped): $pickedUpOrDroppedCount / $totalStudents | अनुपस्थित: $absentCount"
        }
        val message = buildString {
            append(eventLine)
            append("\nबस / रूट: $busNumber ($routeNo)")
            append("\nदर्जकर्ता (Marked By): $markedByName — $roleLabel")
            append("\n$countLine")
            if (parentPickupCount > 0) append(" | अभिभावक पिकअप: $parentPickupCount")
            if (affectedClassesSummary.isNotBlank()) {
                append("\nप्रभावित कक्षाएँ: $affectedClassesSummary")
            }
        }
        return AttendanceAlertContent(
            type = notifType,
            title = title.take(160),
            message = message.take(1200),
            dateTimeLabel = dtLabel,
            roleLabel = roleLabel,
            subjectLabel = "$busNumber ($routeNo)".take(80)
        )
    }

    fun buildClassAttendanceAlert(
        dateIso: String,
        className: String,
        section: String,
        markedByName: String,
        markedByRole: StaffRole,
        totalStudents: Long,
        presentCount: Long,
        absentCount: Long,
        leaveCount: Long,
        isLocked: Boolean,
        nowMillis: Long
    ): AttendanceAlertContent {
        val dtLabel = formatDateTime(dateIso, nowMillis)
        val roleLabel = if (markedByRole == StaffRole.TEACHER) {
            "कक्षा शिक्षक (Class Teacher)"
        } else {
            formatRoleLabel(markedByRole)
        }
        val statusSuffix = if (isLocked) "लॉक (Locked)" else "सेव (Saved)"
        val title = "📋 कक्षा उपस्थिति ($className-$section) $statusSuffix • $dtLabel"
        val message = buildString {
            append("उपस्थिति दिनांक व समय (Attendance Date & Time): $dtLabel")
            append("\nकक्षा-सेक्शन: $className-$section")
            append("\nदर्जकर्ता (Marked By): $markedByName — $roleLabel")
            append("\nकुल: $totalStudents | उपस्थित (Present): $presentCount | अनुपस्थित (Absent): $absentCount | अवकाश (Leave): $leaveCount")
        }
        return AttendanceAlertContent(
            type = AppNotificationType.ATTENDANCE_LOCKED,
            title = title.take(160),
            message = message.take(1200),
            dateTimeLabel = dtLabel,
            roleLabel = roleLabel,
            subjectLabel = "Class $className-$section".take(80)
        )
    }
}
