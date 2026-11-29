package com.example.util

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.location.Location
import android.net.Uri
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import com.example.data.model.ApprovalCredentialsDispatch
import com.example.data.model.BusBoardingStatus
import com.example.data.model.BusRoute
import com.example.data.model.BusTripType
import com.example.data.model.Student
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import java.net.URLEncoder
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

data class DeviceLocationReading(
    val latitude: Double,
    val longitude: Double,
    val accuracyMeters: Double,
    val capturedAtMillis: Long,
    val speedKmh: Double = 0.0,
    val bearing: Double = 0.0
)

object CommunicationAndLocationHelper {

    // Sardar Vallabhbhai Patel Sandipani Vidyalaya, Shajapur, Madhya Pradesh coordinates
    const val SCHOOL_LATITUDE = 23.4273
    const val SCHOOL_LONGITUDE = 76.2730
    const val SCHOOL_MAP_LABEL = "सरदार वल्लभभाई पटेल सांदीपनि विद्यालय शाजापुर"

    /**
     * Normalizes an Indian mobile number for WhatsApp `wa.me` deep links (e.g., `9876543210` -> `919876543210`).
     * Returns null when fewer than 10 valid digits are present.
     */
    fun formatIndianWhatsAppNumber(rawPhone: String): String? {
        val digits = rawPhone.filter { it.isDigit() }
        return when {
            digits.length == 10 -> "91$digits"
            digits.length == 11 && digits.startsWith("0") -> "91${digits.drop(1)}"
            digits.length == 12 && digits.startsWith("91") -> digits
            digits.length in 11..15 -> digits
            else -> null
        }
    }

    /**
     * Builds a safe `https://wa.me/<digits>?text=<encoded>` link for direct WhatsApp messaging.
     */
    fun buildWhatsAppUrl(rawPhone: String, message: String): String? {
        val normalized = formatIndianWhatsAppNumber(rawPhone) ?: return null
        val encodedText = URLEncoder.encode(message.trim(), Charsets.UTF_8.name())
        return if (encodedText.isBlank()) {
            "https://wa.me/$normalized"
        } else {
            "https://wa.me/$normalized?text=$encodedText"
        }
    }

    fun openWhatsAppChat(context: Context, rawPhone: String, message: String): Result<Unit> {
        val url = buildWhatsAppUrl(rawPhone, message)
            ?: return Result.failure(IllegalArgumentException("मान्य 10-अंकीय मोबाइल नंबर उपलब्ध नहीं है।"))
        return runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }

    /**
     * Validates a class WhatsApp group invite link (`https://chat.whatsapp.com/...`).
     */
    fun isValidWhatsAppGroupLink(rawUrl: String): Boolean {
        val trimmed = rawUrl.trim()
        return trimmed.startsWith("https://chat.whatsapp.com/", ignoreCase = true) &&
            trimmed.length > "https://chat.whatsapp.com/".length + 5
    }

    /**
     * Opens the assigned class WhatsApp group directly via its invite URL.
     */
    fun openWhatsAppGroupLink(context: Context, groupInviteUrl: String): Result<Unit> {
        val trimmed = groupInviteUrl.trim()
        if (!isValidWhatsAppGroupLink(trimmed)) {
            return Result.failure(IllegalArgumentException("मान्य WhatsApp ग्रुप लिंक (https://chat.whatsapp.com/...) दर्ज करें।"))
        }
        return runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(trimmed)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }

    /**
     * Shares any school activity (attendance summary, birthday wish, notice, location update)
     * directly to WhatsApp so the teacher can tap the connected class WhatsApp group immediately.
     */
    fun shareTextToWhatsAppGroup(context: Context, message: String): Result<Unit> {
        val body = message.trim()
        if (body.isBlank()) {
            return Result.failure(IllegalArgumentException("शेयर करने के लिए संदेश खाली है।"))
        }
        return runCatching {
            val directWhatsApp = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, body)
                setPackage("com.whatsapp")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val businessWhatsApp = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, body)
                setPackage("com.whatsapp.w4b")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            when {
                directWhatsApp.resolveActivity(context.packageManager) != null ->
                    context.startActivity(directWhatsApp)
                businessWhatsApp.resolveActivity(context.packageManager) != null ->
                    context.startActivity(businessWhatsApp)
                else -> {
                    val chooser = Intent.createChooser(
                        Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, body)
                        },
                        "WhatsApp ग्रुप में शेयर करें"
                    ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
                    context.startActivity(chooser)
                }
            }
        }
    }

    fun openPhoneDialer(context: Context, rawPhone: String): Result<Unit> {
        val digits = rawPhone.filter { it.isDigit() || it == '+' }
        if (digits.length < 10) {
            return Result.failure(IllegalArgumentException("मान्य मोबाइल नंबर उपलब्ध नहीं है।"))
        }
        return runCatching {
            val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$digits")).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }

    /**
     * Opens the device's default SMS app prefilled with recipient and message using ACTION_SENDTO (`smsto:`).
     * Requires zero dangerous permissions and complies strictly with Google Play policies.
     */
    fun openSmsMessage(context: Context, rawPhone: String, message: String): Result<Unit> {
        val digits = rawPhone.filter { it.isDigit() || it == '+' }
        if (digits.length < 10) {
            return Result.failure(IllegalArgumentException("SMS भेजने के लिए मान्य मोबाइल नंबर उपलब्ध नहीं है।"))
        }
        return runCatching {
            val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:$digits")).apply {
                putExtra("sms_body", message.trim())
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }

    /**
     * Sanitizes header text (email/subject) against CR/LF header injection.
     */
    private fun sanitizeEmailHeader(raw: String, maxLen: Int): String =
        raw.replace("\r", " ").replace("\n", " ").trim().take(maxLen)

    fun buildApprovalCredentialsEmailSubject(dispatch: ApprovalCredentialsDispatch): String {
        val schoolShort = sanitizeEmailHeader(dispatch.schoolNameEn.ifBlank { SCHOOL_MAP_LABEL }, 90)
        return sanitizeEmailHeader("Account Approved - Login User ID & Password | $schoolShort", 160)
    }

    fun buildApprovalCredentialsEmailBody(dispatch: ApprovalCredentialsDispatch): String {
        val cleanName = dispatch.recipientName.trim().ifBlank { "Teacher" }
        val classesText = if (dispatch.assignedClasses.isNotEmpty()) {
            dispatch.assignedClasses.joinToString(", ")
        } else {
            "Assigned by Principal"
        }
        val sectionsText = if (dispatch.assignedSections.isNotEmpty()) {
            dispatch.assignedSections.joinToString(", ")
        } else {
            "A"
        }
        val classIdsText = dispatch.classIds.joinToString(", ").ifBlank { "—" }
        val sectionIdsText = dispatch.sectionIds.joinToString(", ").ifBlank { "—" }

        return buildString {
            appendLine("नमस्ते $cleanName जी / Dear $cleanName,")
            appendLine()
            appendLine("${dispatch.schoolName} (${dispatch.schoolNameEn}) में आपका शिक्षक पंजीयन प्राचार्य/एडमिन द्वारा स्वीकृत (APPROVED) कर दिया गया है।")
            appendLine("Your teacher account has been approved by the Principal/Administrator.")
            appendLine()
            appendLine("=== लॉगिन विवरण (Login Credentials) ===")
            appendLine("User ID (यूज़र आईडी): ${dispatch.userId}")
            if (dispatch.recipientEmail.isNotBlank()) {
                appendLine("Registered Email: ${dispatch.recipientEmail.trim()}")
            }
            if (dispatch.temporaryPassword.isNotBlank()) {
                appendLine("Temporary Password (अस्थायी पासवर्ड): ${dispatch.temporaryPassword}")
            }
            appendLine("Role (भूमिका): ${dispatch.roleLabel}")
            appendLine("Assigned Classes: $classesText (class_ids: $classIdsText)")
            appendLine("Assigned Sections: $sectionsText (section_ids: $sectionIdsText)")
            appendLine()
            appendLine("सुरक्षा निर्देश (Security Note):")
            appendLine("1. कृपया ऐप में इस User ID एवं अस्थायी पासवर्ड से लॉगिन करें।")
            appendLine("2. पहले लॉगिन के बाद 'My Profile -> Change Password' से अपना पासवर्ड तुरंत बदल लें।")
            appendLine("3. यह विवरण किसी अन्य व्यक्ति के साथ साझा न करें।")
            appendLine()
            appendLine("सादर / Regards,")
            appendLine("प्राचार्य कार्यालय / Principal's Office")
            appendLine(dispatch.schoolName)
        }.trim()
    }

    /**
     * Launches the device's email client pre-addressed to the approved teacher with their
     * User ID and temporary password using ACTION_SENDTO (`mailto:`) with a safe chooser fallback.
     */
    fun openApprovalCredentialsEmail(
        context: Context,
        dispatch: ApprovalCredentialsDispatch
    ): Result<Unit> {
        val cleanEmail = sanitizeEmailHeader(dispatch.recipientEmail, 150)
        if (!cleanEmail.contains("@") || !cleanEmail.contains(".")) {
            return Result.failure(
                IllegalArgumentException("शिक्षक का मान्य ईमेल पता उपलब्ध नहीं है। (Valid recipient email not available.)")
            )
        }
        val subject = buildApprovalCredentialsEmailSubject(dispatch)
        val body = buildApprovalCredentialsEmailBody(dispatch)

        return runCatching {
            val mailtoUri = Uri.parse(
                "mailto:${Uri.encode(cleanEmail)}?subject=${Uri.encode(subject)}&body=${Uri.encode(body)}"
            )
            val mailtoIntent = Intent(Intent.ACTION_SENDTO, mailtoUri).apply {
                putExtra(Intent.EXTRA_EMAIL, arrayOf(cleanEmail))
                putExtra(Intent.EXTRA_SUBJECT, subject)
                putExtra(Intent.EXTRA_TEXT, body)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (mailtoIntent.resolveActivity(context.packageManager) != null) {
                context.startActivity(mailtoIntent)
            } else {
                val fallbackSend = Intent(Intent.ACTION_SEND).apply {
                    type = "message/rfc822"
                    putExtra(Intent.EXTRA_EMAIL, arrayOf(cleanEmail))
                    putExtra(Intent.EXTRA_SUBJECT, subject)
                    putExtra(Intent.EXTRA_TEXT, body)
                }
                val chooser = Intent.createChooser(fallbackSend, "ईमेल ऐप चुनें (Send Credentials Email)").apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(chooser)
            }
        }
    }

    /**
     * Builds a clear bilingual Hindi + English WhatsApp/SMS notification for parents & bus in-charge teachers
     * confirming student boarding, school arrival, or departure/drop with exact bus route, date, and time.
     */
    fun buildBusBoardingAlertMessage(
        student: Student,
        route: BusRoute,
        tripType: BusTripType,
        status: BusBoardingStatus,
        dateIso: String,
        timeLabel: String,
        schoolName: String = SCHOOL_MAP_LABEL
    ): String {
        val actionText = when (tripType) {
            BusTripType.MORNING_PICKUP -> when (status) {
                BusBoardingStatus.BOARDED -> "स्कूल बस में सुरक्षित चढ़ गए हैं (Boarded Bus)"
                BusBoardingStatus.ARRIVED_DROPPED -> "विद्यालय सुरक्षित पहुँच गए हैं (Arrived at School)"
                BusBoardingStatus.ABSENT -> "आज सुबह बस में अनुपस्थित रहे (Absent from Bus)"
                BusBoardingStatus.LATE -> "आज सुबह बस में विलंब से उपस्थित हुए (Late Boarding)"
                BusBoardingStatus.PARENT_PICKUP -> "अभिभावक द्वारा विद्यालय पहुँचाए गए (Dropped by Parent)"
                BusBoardingStatus.LEFT_INDEPENDENTLY -> "स्वयं विद्यालय पहुँचे (Arrived Independently)"
                BusBoardingStatus.NOT_ASSIGNED_TO_BUS -> "इस बस रूट हेतु आवंटित नहीं (Not Assigned to Bus)"
            }
            BusTripType.AFTERNOON_DROP -> when (status) {
                BusBoardingStatus.BOARDED -> "विद्यालय से घर हेतु बस में रवाना हो गए हैं (Departed from School)"
                BusBoardingStatus.ARRIVED_DROPPED -> "निर्धारित स्टॉप पर सुरक्षित पहुँच गए हैं (Dropped Safely)"
                BusBoardingStatus.ABSENT -> "आज दोपहर बस प्रस्थान में अनुपस्थित रहे (Absent from Return Bus)"
                BusBoardingStatus.LATE -> "दोपहर प्रस्थान में विलंब दर्ज (Late Departure)"
                BusBoardingStatus.PARENT_PICKUP -> "अभिभावक द्वारा विद्यालय से ले जाया गया (Picked Up by Parent)"
                BusBoardingStatus.LEFT_INDEPENDENTLY -> "स्वयं विद्यालय से प्रस्थान किया (Left Independently)"
                BusBoardingStatus.NOT_ASSIGNED_TO_BUS -> "इस बस रूट हेतु आवंटित नहीं (Not Assigned to Bus)"
            }
        }
        return buildString {
            appendLine("🚌 बस परिवहन सूचना — $schoolName")
            appendLine("विद्यार्थी: ${student.name} (कक्षा ${student.className}-${student.section})")
            appendLine("स्थिति: $actionText")
            appendLine("बस रूट: ${route.routeNo} (${route.routeName})")
            appendLine("बस क्रमांक: ${route.busNumber}")
            appendLine("दिनांक एवं समय: $dateIso • $timeLabel")
            if (route.driverName.isNotBlank()) {
                appendLine("चालक (Driver): ${route.driverName} (${route.driverMobile})")
            }
            if (route.conductorName.isNotBlank()) {
                appendLine("कंडक्टर (Conductor): ${route.conductorName} (${route.conductorMobile})")
            }
            if (route.inchargeTeacherName.isNotBlank()) {
                appendLine("बस प्रभारी शिक्षक 1 (आगमन): ${route.inchargeTeacherName} (${route.inchargeTeacherMobile})")
            }
            if (route.inchargeTeacher2Name.isNotBlank()) {
                appendLine("बस प्रभारी शिक्षक 2 (प्रस्थान): ${route.inchargeTeacher2Name} (${route.inchargeTeacher2Mobile})")
            }
        }.trim()
    }

    fun openGoogleMapsCoordinates(
        context: Context,
        latitude: Double,
        longitude: Double,
        label: String
    ): Result<Unit> {
        return runCatching {
            val encodedLabel = URLEncoder.encode(label.ifBlank { SCHOOL_MAP_LABEL }, Charsets.UTF_8.name())
            val geoUri = Uri.parse("geo:$latitude,$longitude?q=$latitude,$longitude($encodedLabel)")
            val mapsIntent = Intent(Intent.ACTION_VIEW, geoUri).apply {
                setPackage("com.google.android.apps.maps")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (mapsIntent.resolveActivity(context.packageManager) != null) {
                context.startActivity(mapsIntent)
            } else {
                val webUri = Uri.parse(
                    "https://www.google.com/maps/search/?api=1&query=$latitude,$longitude"
                )
                context.startActivity(
                    Intent(Intent.ACTION_VIEW, webUri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            }
        }
    }

    fun openGoogleMapsAddress(context: Context, query: String): Result<Unit> {
        val trimmed = query.trim()
        if (trimmed.isBlank()) {
            return openGoogleMapsCoordinates(context, SCHOOL_LATITUDE, SCHOOL_LONGITUDE, SCHOOL_MAP_LABEL)
        }
        return runCatching {
            val encoded = URLEncoder.encode(trimmed, Charsets.UTF_8.name())
            val geoUri = Uri.parse("geo:0,0?q=$encoded")
            val mapsIntent = Intent(Intent.ACTION_VIEW, geoUri).apply {
                setPackage("com.google.android.apps.maps")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (mapsIntent.resolveActivity(context.packageManager) != null) {
                context.startActivity(mapsIntent)
            } else {
                val webUri = Uri.parse("https://www.google.com/maps/search/?api=1&query=$encoded")
                context.startActivity(
                    Intent(Intent.ACTION_VIEW, webUri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            }
        }
    }

    /**
     * Haversine distance in kilometers between two latitude/longitude coordinates.
     */
    fun calculateDistanceKm(
        lat1: Double,
        lng1: Double,
        lat2: Double,
        lng2: Double
    ): Double {
        val earthRadiusKm = 6371.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLng = Math.toRadians(lng2 - lng1)
        val a = sin(dLat / 2).pow(2) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLng / 2).pow(2)
        val c = 2 * atan2(sqrt(a), sqrt(1 - a))
        return earthRadiusKm * c
    }

    /**
     * Captures the device's real GPS location using Google Play Services FusedLocationProviderClient.
     * Caller MUST ensure ACCESS_FINE_LOCATION or ACCESS_COARSE_LOCATION has already been granted.
     */
    @SuppressLint("MissingPermission")
    suspend fun fetchCurrentDeviceLocation(context: Context): Result<DeviceLocationReading> {
        return try {
            val fusedClient = LocationServices.getFusedLocationProviderClient(context)
            val cts = CancellationTokenSource()
            val location: Location? = runCatching {
                fusedClient.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, cts.token).await()
            }.getOrNull() ?: runCatching {
                fusedClient.lastLocation.await()
            }.getOrNull()

            if (location == null) {
                Result.failure(
                    IllegalStateException("GPS लोकेशन प्राप्त नहीं हो सकी। कृपया मोबाइल का Location (GPS) चालू करें और पुनः प्रयास करें।")
                )
            } else {
                Result.success(
                    DeviceLocationReading(
                        latitude = location.latitude,
                        longitude = location.longitude,
                        accuracyMeters = location.accuracy.toDouble(),
                        capturedAtMillis = if (location.time > 0L) location.time else System.currentTimeMillis(),
                        speedKmh = if (location.hasSpeed()) (location.speed * 3.6).toDouble().coerceIn(0.0, 200.0) else 0.0,
                        bearing = if (location.hasBearing()) location.bearing.toDouble().coerceIn(0.0, 360.0) else 0.0
                    )
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
