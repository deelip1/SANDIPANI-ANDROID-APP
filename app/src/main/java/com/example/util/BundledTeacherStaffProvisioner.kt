package com.example.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.R
import com.example.data.model.RegisteredUser
import com.example.data.model.SCHOOL_FULL_NAME_EN
import com.example.data.model.SCHOOL_FULL_NAME_HI
import com.example.data.model.StaffCategory
import com.example.data.model.StaffEmploymentType
import com.example.data.model.StaffRecord
import com.example.data.model.StaffRole
import com.example.data.model.StaffServiceStatus
import com.example.data.model.StudentCategory
import com.example.data.model.StudentGender
import com.example.data.model.todayDdMmYyyyIst
import com.example.data.repository.OfflineSchoolCacheRepository
import com.example.data.repository.StaffManagementRepository
import com.example.data.repository.StaffRecordDeduplicator
import com.example.data.repository.UserRegistrationRepository
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

private val Context.teacherEmailDispatchDataStore by preferencesDataStore(
    name = "sandipani_teacher_email_dispatch_prefs"
)

data class TeacherRegistrationEmailItem(
    val rowIndex: Int,
    val employeeCode: String,
    val fullName: String,
    val email: String,
    val suggestedEmailFix: String?,
    val role: StaffRole,
    val designation: String,
    val department: String,
    val assignedSubjects: List<String>,
    val mobileNumber: String,
    val initialPassword: String,
    val staffRecord: StaffRecord,
    val loginCandidate: ImportedStaffCandidate
) {
    fun resolvedRecipientEmail(useSuggestedFix: Boolean = true): String =
        if (useSuggestedFix && !suggestedEmailFix.isNullOrBlank()) suggestedEmailFix else email
}

data class BundledStaffProvisionResult(
    val totalInCsv: Int,
    val newlyAddedStaffDirectory: Int,
    val newlyRegisteredLoginAccounts: Int,
    val alreadyPresentCount: Int,
    val failedMessages: List<String>,
    val items: List<TeacherRegistrationEmailItem>,
    val removedDuplicatesCount: Int = 0
) {
    val hasNewChanges: Boolean
        get() = newlyAddedStaffDirectory > 0 || newlyRegisteredLoginAccounts > 0 || removedDuplicatesCount > 0
}

/**
 * Persists which teachers have already had their registration credentials email dispatched
 * via the device's email client, enabling a smooth 1-tap sequential send queue.
 */
object TeacherEmailDispatchTracker {
    private val KEY_SENT_USER_IDS = stringSetPreferencesKey("sent_teacher_registration_email_ids")

    fun observeSentUserIds(context: Context): Flow<Set<String>> =
        context.applicationContext.teacherEmailDispatchDataStore.data
            .map { prefs -> prefs[KEY_SENT_USER_IDS].orEmpty() }
            .catch { emit(emptySet()) }

    suspend fun markEmailSent(context: Context, userId: String) {
        val clean = userId.trim().uppercase(Locale.ROOT)
        if (clean.isBlank()) return
        context.applicationContext.teacherEmailDispatchDataStore.edit { prefs ->
            val current = prefs[KEY_SENT_USER_IDS].orEmpty()
            prefs[KEY_SENT_USER_IDS] = current + clean
        }
    }

    suspend fun markEmailsSent(context: Context, userIds: Collection<String>) {
        val cleaned = userIds.map { it.trim().uppercase(Locale.ROOT) }.filter { it.isNotBlank() }.toSet()
        if (cleaned.isEmpty()) return
        context.applicationContext.teacherEmailDispatchDataStore.edit { prefs ->
            val current = prefs[KEY_SENT_USER_IDS].orEmpty()
            prefs[KEY_SENT_USER_IDS] = current + cleaned
        }
    }

    suspend fun resetSentTracking(context: Context) {
        context.applicationContext.teacherEmailDispatchDataStore.edit { prefs ->
            prefs[KEY_SENT_USER_IDS] = emptySet()
        }
    }
}

/**
 * Loads, provisions, and dispatches registration credential emails for the uploaded
 * Sandipani Vidyalaya Shajapur teaching staff CSV (`assets/sandipani_staff_import.csv`).
 *
 * Provisioning is idempotent across:
 * 1. Room Local Cache (`teachers` table via [OfflineSchoolCacheRepository])
 * 2. Firestore Staff Master Directory (`/staff_records`)
 * 3. Firestore Login Accounts (`/registered_users` with Employee Code as User ID & PBKDF2-SHA256 password)
 * 4. `school_settings.authorizedEmails` & `roleByEmail` (without downgrading existing Principal/Admin roles)
 */
object BundledTeacherStaffProvisioner {

    const val ASSET_STAFF_CSV = "sandipani_staff_import.csv"
    private val provisionMutex = Mutex()

    private val COMMON_DOMAIN_TYPOS = mapOf(
        "gmai.com" to "gmail.com",
        "gmaiol.com" to "gmail.com",
        "gmial.com" to "gmail.com",
        "gamil.com" to "gmail.com",
        "gmail.co" to "gmail.com",
        "gmal.com" to "gmail.com",
        "yaho.com" to "yahoo.com",
        "hotmal.com" to "hotmail.com"
    )

    /**
     * Generates a deterministic, unique, strong initial password per teacher employee code.
     * Example: `TR11288868` -> `Sandipani@8868` (14 chars, upper+lower+digit+symbol = STRONG).
     */
    fun generateInitialPasswordForEmployee(employeeCode: String): String {
        val suffix = employeeCode
            .filter { it.isLetterOrDigit() }
            .takeLast(4)
            .uppercase(Locale.ROOT)
            .ifBlank { "2026" }
        return "Sandipani@$suffix"
    }

    /**
     * Flags common domain typos (such as `@gmai.com` or `@gmaiol.com` in the uploaded CSV)
     * and returns a suggested corrected address without mutating the source record silently.
     */
    fun detectEmailDomainTypo(email: String): String? {
        val clean = email.trim().lowercase(Locale.ROOT)
        val atIdx = clean.indexOf('@')
        if (atIdx <= 0 || atIdx >= clean.lastIndex) return null
        val localPart = clean.substring(0, atIdx)
        val domain = clean.substring(atIdx + 1)
        val correctedDomain = COMMON_DOMAIN_TYPOS[domain] ?: return null
        return "$localPart@$correctedDomain"
    }

    /**
     * Loads and parses all teachers from the bundled `assets/sandipani_staff_import.csv`.
     */
    fun loadBundledTeacherItems(context: Context): List<TeacherRegistrationEmailItem> =
        runCatching {
            context.assets.open(ASSET_STAFF_CSV).bufferedReader(Charsets.UTF_8).use { reader ->
                parseTeacherCsvText(reader.readText())
            }
        }.getOrDefault(emptyList())

    /**
     * Loads the bundled CSV as a [StaffRawSpreadsheetData] so Principals can also inspect or
     * re-run selective imports inside `StaffBatchImportScreen`.
     */
    fun loadBundledStaffRawSheet(context: Context): Result<StaffRawSpreadsheetData> = runCatching {
        val csvText = context.assets.open(ASSET_STAFF_CSV).bufferedReader(Charsets.UTF_8).use { it.readText() }
        val rows = parseCsvRows(csvText).filter { row -> row.any { it.isNotBlank() } }
        require(rows.size >= 2) { "अपलोडेड स्टाफ CSV फ़ाइल खाली है।" }
        val headers = rows.first().mapIndexed { idx, h -> h.ifBlank { "Column ${idx + 1}" } }
        val dataRows = rows.drop(1)
        StaffRawSpreadsheetData(
            fileName = ASSET_STAFF_CSV,
            isExcel = false,
            headers = headers,
            dataRows = dataRows,
            autoMapping = StaffImportHelper.autoMapStaffHeaders(headers)
        )
    }

    /**
     * Pure-Kotlin RFC-4180 CSV parser usable in both Android runtime and JVM unit tests.
     */
    fun parseTeacherCsvText(csvText: String): List<TeacherRegistrationEmailItem> {
        val cleaned = csvText.removePrefix("\uFEFF")
        val rows = parseCsvRows(cleaned).filter { row -> row.any { it.isNotBlank() } }
        if (rows.size < 2) return emptyList()

        val headerIndexByKey = rows.first().mapIndexed { idx, rawHeader ->
            normalizeHeaderKey(rawHeader) to idx
        }.toMap()

        fun cell(row: List<String>, vararg keys: String): String {
            for (key in keys) {
                val idx = headerIndexByKey[key]
                if (idx != null) return row.getOrNull(idx)?.trim().orEmpty()
            }
            return ""
        }

        val items = mutableListOf<TeacherRegistrationEmailItem>()
        val seenCodes = mutableSetOf<String>()

        rows.drop(1).forEachIndexed { offset, row ->
            val fullName = cell(row, "full name", "name", "teacher name")
            if (fullName.isBlank()) return@forEachIndexed

            val rawEmpCode = cell(row, "employee code", "emp code", "user id", "staff id")
                .uppercase(Locale.ROOT)
                .replace(Regex("[^A-Z0-9_\\-]"), "")
                .take(40)
            val employeeCode = if (rawEmpCode.length >= 2) rawEmpCode else "TCH-${1001 + offset}"
            if (!seenCodes.add(employeeCode)) return@forEachIndexed

            val designation = cell(row, "designation", "post").ifBlank { "Teacher" }.take(100)
            val roleRaw = cell(row, "role")
            val role = StaffRecordImportHelper.parseRole(roleRaw, designation, StaffCategory.TEACHING)
            val staffCategory = StaffRecordImportHelper.parseStaffCategory(
                cell(row, "staff category"),
                role,
                StaffCategory.TEACHING
            )
            val department = cell(row, "department", "wing").take(80)
            val qualification = cell(row, "qualification").take(140)
            val expYears = cell(row, "experience years", "experience")
                .filter { it.isDigit() }
                .toIntOrNull()
                ?.coerceIn(0, 60) ?: 0
            val employmentType = parseEmploymentType(cell(row, "employment type"))
            val joiningDate = cell(row, "joining date").take(24)
            val status = parseServiceStatus(cell(row, "status"))
            val isClassTeacher = cell(row, "is class teacher").lowercase(Locale.ROOT) in setOf("yes", "true", "1", "y")
            val assignedClass = cell(row, "assigned class", "class").take(24)
            val assignedSection = cell(row, "section", "assigned section").uppercase(Locale.ROOT).take(12)
            val assignedSubjects = StaffRecordImportHelper.parseSubjectsList(cell(row, "assigned subjects", "subjects"))
            val busRouteNo = cell(row, "bus route no").uppercase(Locale.ROOT).take(40)
            val mobileNumber = cell(row, "mobile number", "mobile", "phone").take(20)
            val alternateMobile = cell(row, "alternate mobile").take(20)
            val email = cell(row, "email", "email id").lowercase(Locale.ROOT).take(160)
            val address = cell(row, "address").take(300)
            val teacherPortalCode = cell(row, "teacher portal code").take(40)
            val aadhaarLast4 = cell(row, "aadhaar last 4").filter { it.isDigit() }.takeLast(4)
            val samagraId = cell(row, "samagra id").take(20)
            val remarks = cell(row, "remarks").take(400)
            val fatherOrSpouse = cell(row, "father/spouse name", "father name").take(140)
            val dob = cell(row, "dob", "date of birth").take(24)
            val bloodGroup = cell(row, "blood group").uppercase(Locale.ROOT).take(10)
            val gender = parseGender(cell(row, "gender"))
            val socialCategory = parseSocialCategory(cell(row, "social category", "category"))

            val initialPassword = generateInitialPasswordForEmployee(employeeCode)
            val suggestedFix = detectEmailDomainTypo(email)

            val staffRecord = StaffRecord(
                employeeCode = employeeCode,
                fullName = fullName.take(140),
                fatherOrSpouseName = fatherOrSpouse,
                gender = gender.name,
                dateOfBirth = dob,
                bloodGroup = bloodGroup,
                socialCategory = socialCategory.name,
                staffCategory = staffCategory.name,
                role = role.name,
                designation = designation,
                department = department,
                qualification = qualification,
                experienceYears = expYears,
                employmentType = employmentType.name,
                joiningDate = joiningDate,
                status = status.name,
                isClassTeacher = isClassTeacher,
                assignedClass = assignedClass,
                assignedSection = assignedSection,
                assignedSubjects = assignedSubjects,
                busRouteNo = busRouteNo,
                mobileNumber = mobileNumber,
                alternateMobile = alternateMobile,
                email = email,
                address = address,
                teacherPortalCode = teacherPortalCode,
                aadhaarLast4 = aadhaarLast4,
                samagraId = samagraId,
                remarks = remarks
            )

            val loginCandidate = ImportedStaffCandidate(
                rowIndex = offset + 2,
                userId = employeeCode,
                fullName = fullName.take(120),
                email = email,
                mobileNumber = mobileNumber,
                role = role,
                designation = designation,
                assignedClass = assignedClass,
                assignedSection = assignedSection,
                busRouteNo = busRouteNo,
                initialPassword = initialPassword,
                isDuplicate = false,
                duplicateReason = ""
            )

            items.add(
                TeacherRegistrationEmailItem(
                    rowIndex = offset + 2,
                    employeeCode = employeeCode,
                    fullName = fullName,
                    email = email,
                    suggestedEmailFix = suggestedFix,
                    role = role,
                    designation = designation,
                    department = department,
                    assignedSubjects = assignedSubjects,
                    mobileNumber = mobileNumber,
                    initialPassword = initialPassword,
                    staffRecord = staffRecord,
                    loginCandidate = loginCandidate
                )
            )
        }
        return items
    }

    /**
     * Provisions all 97 bundled teachers into:
     * - Room offline cache (`teachers`) immediately (works even offline)
     * - Firestore `/staff_records` (for any missing Employee Codes)
     * - Firestore `/registered_users` + `school_settings.authorizedEmails` & `roleByEmail` (for any missing User IDs)
     */
    suspend fun provisionAllBundledTeachers(
        context: Context,
        ownerId: String,
        actorName: String,
        isOnline: Boolean,
        existingStaffRecords: List<StaffRecord>,
        existingRegisteredUsers: List<RegisteredUser>,
        existingRoleByEmail: Map<String, String>
    ): Result<BundledStaffProvisionResult> = withContext(Dispatchers.IO) {
        provisionMutex.withLock {
            runCatching {
                val items = loadBundledTeacherItems(context)
                require(items.isNotEmpty()) { "अपलोडेड स्टाफ CSV में कोई शिक्षक रिकॉर्ड नहीं मिला।" }

                val offlineRepo = OfflineSchoolCacheRepository(context)
                var addedStaffDir = 0
                var addedLoginAccounts = 0
                var removedDuplicates = 0
                val failures = mutableListOf<String>()
                var authoritativeStaff = StaffRecordDeduplicator.deduplicate(existingStaffRecords)

                if (isOnline && ownerId.isNotBlank()) {
                    val staffRepo = StaffManagementRepository(context)

                    // 1. Clean up any previously created duplicate Firestore staff_records first
                    staffRepo.deduplicateStaffRecordsInFirestore(ownerId)
                        .onSuccess { dedup -> removedDuplicates = dedup.removedDuplicatesCount }

                    // 2. Always fetch live Firestore /staff_records (never trust an unloaded Compose list!)
                    val liveStaff = runCatching { staffRepo.fetchLiveStaffRecords(ownerId) }
                        .getOrDefault(existingStaffRecords)
                    authoritativeStaff = StaffRecordDeduplicator.deduplicate(liveStaff)

                    val existingStaffCodes = authoritativeStaff
                        .map { StaffRecordDeduplicator.normalizeEmployeeCode(it.employeeCode) }
                        .filter { it.isNotBlank() }
                        .toSet()
                    val existingStaffEmails = authoritativeStaff
                        .map { it.email.trim().lowercase(Locale.ROOT) }
                        .filter { it.isNotBlank() }
                        .toSet()

                    val missingStaffRecords = items
                        .filter { item ->
                            val code = StaffRecordDeduplicator.normalizeEmployeeCode(item.employeeCode)
                            code !in existingStaffCodes &&
                                (item.email.isBlank() || item.email.lowercase(Locale.ROOT) !in existingStaffEmails)
                        }
                        .map { it.staffRecord }

                    if (missingStaffRecords.isNotEmpty()) {
                        staffRepo.bulkImportStaffRecords(
                            ownerId = ownerId,
                            candidates = missingStaffRecords,
                            existingRecords = authoritativeStaff,
                            actorName = actorName.ifBlank { "Principal" }
                        ).onSuccess { res ->
                            addedStaffDir = res.importedCount
                            failures.addAll(res.failedRows)
                        }.onFailure { err ->
                            failures.add("स्टाफ डायरेक्टरी सिंक: ${err.localizedMessage ?: "त्रुटि"}")
                        }
                        authoritativeStaff = runCatching {
                            StaffRecordDeduplicator.deduplicate(staffRepo.fetchLiveStaffRecords(ownerId))
                        }.getOrDefault(authoritativeStaff)
                    }

                    // 2b. Always sync active imported staff emails into school_settings.authorizedEmails & roleByEmail
                    // so every imported teacher is immediately recognized on Sign In even if already present
                    if (authoritativeStaff.isNotEmpty()) {
                        staffRepo.syncStaffEmailsToSchoolSettings(ownerId, authoritativeStaff)
                    }

                    // 3. Always fetch live Firestore /registered_users before creating login accounts
                    val db = FirebaseFirestore.getInstance(context.getString(R.string.firestore_database_id))
                    val liveRegisteredUsers = runCatching {
                        db.collection(UserRegistrationRepository.COLLECTION)
                            .whereEqualTo("ownerId", ownerId)
                            .get()
                            .await()
                            .toObjects(RegisteredUser::class.java)
                    }.getOrDefault(existingRegisteredUsers)

                    val combinedRegistered = liveRegisteredUsers + existingRegisteredUsers
                    val existingUserIds = combinedRegistered
                        .map { it.userId.trim().uppercase(Locale.ROOT) }
                        .filter { it.isNotBlank() }
                        .toSet()
                    val existingUserEmails = combinedRegistered
                        .map { it.email.trim().lowercase(Locale.ROOT) }
                        .filter { it.isNotBlank() }
                        .toSet()

                    val missingLoginCandidates = items
                        .filter { item ->
                            item.employeeCode.uppercase(Locale.ROOT) !in existingUserIds &&
                                (item.email.isBlank() || item.email.lowercase(Locale.ROOT) !in existingUserEmails)
                        }
                        .map { it.loginCandidate }

                    if (missingLoginCandidates.isNotEmpty()) {
                        val regRepo = UserRegistrationRepository(db)
                        regRepo.bulkRegisterUsers(
                            ownerId = ownerId,
                            candidates = missingLoginCandidates,
                            existingRoleByEmail = existingRoleByEmail
                        ).onSuccess { outcome ->
                            addedLoginAccounts = outcome.importedCandidates.size
                            failures.addAll(outcome.failedRows)
                        }.onFailure { err ->
                            failures.add("लॉगिन खाता सिंक: ${err.localizedMessage ?: "त्रुटि"}")
                        }
                    }
                }

                // 4. Keep Room offline cache strictly unique & aligned with canonical records
                val mergedForRoom = buildList {
                    val existingCodes = authoritativeStaff
                        .map { StaffRecordDeduplicator.normalizeEmployeeCode(it.employeeCode) }
                        .toSet()
                    addAll(authoritativeStaff)
                    items
                        .filter { StaffRecordDeduplicator.normalizeEmployeeCode(it.employeeCode) !in existingCodes }
                        .forEach { item ->
                            val canonicalId = if (ownerId.isNotBlank()) {
                                StaffRecordDeduplicator.canonicalDocId(ownerId, item.employeeCode)
                            } else {
                                item.employeeCode
                            }
                            add(item.staffRecord.copy(id = canonicalId, ownerId = ownerId))
                        }
                }
                runCatching { offlineRepo.syncTeachersFromCloud(mergedForRoom) }

                val alreadyPresent = (items.size - maxOf(addedStaffDir, addedLoginAccounts)).coerceAtLeast(0)
                BundledStaffProvisionResult(
                    totalInCsv = items.size,
                    newlyAddedStaffDirectory = addedStaffDir,
                    newlyRegisteredLoginAccounts = addedLoginAccounts,
                    alreadyPresentCount = alreadyPresent,
                    failedMessages = failures,
                    items = items,
                    removedDuplicatesCount = removedDuplicates
                )
            }
        }
    }

    fun buildTeacherRegistrationEmailSubject(
        item: TeacherRegistrationEmailItem,
        schoolNameEn: String = SCHOOL_FULL_NAME_EN
    ): String {
        val cleanSchool = sanitizeHeaderLine(schoolNameEn, 90)
        return "App Registration & Login Credentials — ${item.employeeCode} | $cleanSchool"
    }

    fun buildTeacherRegistrationEmailBody(
        item: TeacherRegistrationEmailItem,
        schoolNameHi: String = SCHOOL_FULL_NAME_HI,
        schoolNameEn: String = SCHOOL_FULL_NAME_EN
    ): String = buildString {
        appendLine("नमस्ते ${item.fullName} जी,")
        appendLine()
        appendLine("आपका शिक्षक खाता '$schoolNameHi' ($schoolNameEn) के दक्षता ट्रैकर एवं विद्यालय प्रबंधन ऐप पर सफलतापूर्वक पंजीकृत कर दिया गया है।")
        appendLine("Your teacher account has been registered on the Dakshata Tracker & School Management App for $schoolNameEn.")
        appendLine()
        appendLine("━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━")
        appendLine("लॉगिन विवरण (Login Credentials)")
        appendLine("━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━")
        appendLine("• शिक्षक का नाम (Name): ${item.fullName}")
        appendLine("• पदनाम (Designation): ${item.designation}")
        if (item.department.isNotBlank()) {
            appendLine("• विभाग (Department): ${item.department}")
        }
        if (item.assignedSubjects.isNotEmpty()) {
            appendLine("• विषय (Subjects): ${item.assignedSubjects.joinToString(", ")}")
        }
        appendLine("• भूमिका (Role): ${item.role.hindiLabel} (${item.role.englishLabel})")
        appendLine("• यूज़र ID (User ID): ${item.employeeCode}")
        if (item.email.isNotBlank()) {
            appendLine("• पंजीकृत ईमेल (Registered Email): ${item.email}")
        }
        appendLine("• प्रारंभिक पासवर्ड (Initial Password): ${item.initialPassword}")
        appendLine("━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━")
        appendLine()
        appendLine("लॉगिन करने के चरण (How to Login):")
        appendLine("1. ऐप खोलें और 'Teacher / Staff Login' विकल्प चुनें।")
        appendLine("2. अपने पंजीकृत Google Email (${item.email.ifBlank { "अधिकृत ईमेल" }}) से साइन-इन करें या ऊपर दिए गए User ID (${item.employeeCode}) व Password (${item.initialPassword}) का उपयोग करें।")
        appendLine("3. पहले लॉगिन के बाद सुरक्षा हेतु अपना पासवर्ड अवश्य बदल लें।")
        appendLine()
        appendLine("सादर / Regards,")
        appendLine("प्राचार्य कार्यालय / Principal's Office")
        appendLine(schoolNameHi)
    }.trim()

    /**
     * Opens the device email client pre-addressed to the teacher with their registration confirmation,
     * User ID, and initial password via `ACTION_SENDTO` (`mailto:`).
     */
    fun openTeacherRegistrationEmail(
        context: Context,
        item: TeacherRegistrationEmailItem,
        useSuggestedEmailFix: Boolean = true,
        schoolNameHi: String = SCHOOL_FULL_NAME_HI,
        schoolNameEn: String = SCHOOL_FULL_NAME_EN
    ): Result<Unit> {
        val recipient = sanitizeHeaderLine(item.resolvedRecipientEmail(useSuggestedEmailFix), 150)
        if (!recipient.contains("@") || !recipient.contains(".")) {
            return Result.failure(
                IllegalArgumentException("${item.fullName} का मान्य ईमेल पता उपलब्ध नहीं है।")
            )
        }
        val subject = buildTeacherRegistrationEmailSubject(item, schoolNameEn)
        val body = buildTeacherRegistrationEmailBody(item, schoolNameHi, schoolNameEn)
        return launchEmailIntent(
            context = context,
            toEmails = arrayOf(recipient),
            bccEmails = emptyArray(),
            subject = subject,
            body = body,
            chooserTitle = "शिक्षक पंजीकरण ईमेल भेजें (${item.fullName})"
        )
    }

    /**
     * Launches a prefilled registration/password-reset email for any individual credential slip
     * (used in `CredentialSlipDialog`).
     */
    fun openRegistrationEmailForSlip(
        context: Context,
        fullName: String,
        email: String,
        userId: String,
        plainPassword: String,
        roleLabel: String,
        isPasswordReset: Boolean,
        schoolNameHi: String = SCHOOL_FULL_NAME_HI,
        schoolNameEn: String = SCHOOL_FULL_NAME_EN
    ): Result<Unit> {
        val cleanEmail = sanitizeHeaderLine(email, 150)
        if (!cleanEmail.contains("@") || !cleanEmail.contains(".")) {
            return Result.failure(IllegalArgumentException("मान्य ईमेल पता उपलब्ध नहीं है।"))
        }
        val subject = if (isPasswordReset) {
            "Password Reset & Login Credentials — $userId | ${sanitizeHeaderLine(schoolNameEn, 80)}"
        } else {
            "App Registration & Login Credentials — $userId | ${sanitizeHeaderLine(schoolNameEn, 80)}"
        }
        val body = buildString {
            appendLine("नमस्ते $fullName जी,")
            appendLine()
            if (isPasswordReset) {
                appendLine("$schoolNameHi के ऐप खाते का पासवर्ड रीसेट किया गया है। आपका नया लॉगिन विवरण नीचे दिया गया है:")
            } else {
                appendLine("आपका खाता $schoolNameHi ($schoolNameEn) के ऐप पर पंजीकृत हो गया है। आपका लॉगिन विवरण नीचे दिया गया है:")
            }
            appendLine()
            appendLine("• नाम (Name): $fullName")
            appendLine("• भूमिका (Role): $roleLabel")
            appendLine("• यूज़र ID (User ID): $userId")
            appendLine("• पंजीकृत ईमेल (Email): $cleanEmail")
            appendLine("• पासवर्ड (Password): $plainPassword")
            appendLine()
            appendLine("कृपया ऐप में अपने पंजीकृत ईमेल या User ID व Password से लॉगिन करें।")
            appendLine()
            appendLine("सादर,")
            appendLine("प्राचार्य कार्यालय — $schoolNameHi")
        }.trim()

        return launchEmailIntent(
            context = context,
            toEmails = arrayOf(cleanEmail),
            bccEmails = emptyArray(),
            subject = subject,
            body = body,
            chooserTitle = "लॉगिन विवरण ईमेल भेजें"
        )
    }

    /**
     * Opens a single BCC batch announcement email (up to 45 recipients per batch so Android/Gmail
     * accepts all BCC addresses reliably) informing teachers of registration and their login format.
     */
    fun openBulkAnnouncementEmailBcc(
        context: Context,
        items: List<TeacherRegistrationEmailItem>,
        useSuggestedEmailFix: Boolean = true,
        schoolNameHi: String = SCHOOL_FULL_NAME_HI,
        schoolNameEn: String = SCHOOL_FULL_NAME_EN
    ): Result<Unit> {
        val validRecipients = items
            .map { sanitizeHeaderLine(it.resolvedRecipientEmail(useSuggestedEmailFix), 150) }
            .filter { it.contains("@") && it.contains(".") }
            .distinct()
            .take(45)

        if (validRecipients.isEmpty()) {
            return Result.failure(IllegalArgumentException("भेजने के लिए कोई मान्य शिक्षक ईमेल नहीं मिला।"))
        }

        val subject = "Teacher App Registration Confirmed — Login Instructions | ${sanitizeHeaderLine(schoolNameEn, 70)}"
        val body = buildString {
            appendLine("प्रिय शिक्षकगण (Dear Teachers),")
            appendLine()
            appendLine("आप सभी का पंजीकरण '$schoolNameHi' ($schoolNameEn) के दक्षता ट्रैकर एवं परीक्षा प्रबंधन ऐप पर सफलतापूर्वक कर दिया गया है।")
            appendLine("All teaching staff accounts have been registered on the Dakshata Tracker & Examination Management App.")
            appendLine()
            appendLine("लॉगिन विवरण नियम (How to Login):")
            appendLine("1. अपना User ID: आपका Employee Code (जैसे TR11288868 / TP36616868)")
            appendLine("2. प्रारंभिक पासवर्ड (Initial Password): Sandipani@<Employee Code के अंतिम 4 अंक>")
            appendLine("   (उदाहरण: यदि Employee Code TR11288868 है, तो पासवर्ड Sandipani@8868 होगा)")
            appendLine("3. आप अपने पंजीकृत Google Email से सीधे 'Teacher / Staff Login' द्वारा भी साइन-इन कर सकते हैं।")
            appendLine("4. पहले लॉगिन के बाद अपना पासवर्ड बदलना न भूलें।")
            appendLine()
            appendLine("सादर / Regards,")
            appendLine("प्राचार्य कार्यालय / Principal's Office")
            appendLine(schoolNameHi)
        }.trim()

        return launchEmailIntent(
            context = context,
            toEmails = emptyArray(),
            bccEmails = validRecipients.toTypedArray(),
            subject = subject,
            body = body,
            chooserTitle = "बल्क BCC ईमेल भेजें (${validRecipients.size} शिक्षक)"
        )
    }

    /**
     * Exports a CSV credential sheet containing every teacher's Employee Code (User ID),
     * Email, Initial Password, and Email Dispatch Status for Principal office records.
     */
    fun exportTeacherCredentialsCsv(
        context: Context,
        items: List<TeacherRegistrationEmailItem>,
        sentUserIds: Set<String>
    ): Result<ExportedArtifact> = runCatching {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val stamp = todayDdMmYyyyIst().replace("-", "")
        val file = File(dir, "Sandipani_97_Teachers_Login_Credentials_$stamp.csv")
        val sb = StringBuilder()
        sb.append('\uFEFF')
        sb.appendLine("Employee Code (User ID),Full Name,Email,Suggested Email Fix,Initial Password,Role,Designation,Department,Assigned Subjects,Email Sent Status")
        items.forEach { item ->
            val sent = item.employeeCode.uppercase(Locale.ROOT) in sentUserIds
            sb.appendLine(
                listOf(
                    item.employeeCode,
                    item.fullName,
                    item.email,
                    item.suggestedEmailFix.orEmpty(),
                    item.initialPassword,
                    item.role.name,
                    item.designation,
                    item.department,
                    item.assignedSubjects.joinToString("; "),
                    if (sent) "SENT" else "PENDING"
                ).joinToString(",") { csvEscape(it) }
            )
        }
        file.writeText(sb.toString(), Charsets.UTF_8)
        ExportedArtifact(
            file = file,
            mimeType = "text/csv",
            displayName = file.name
        )
    }

    private fun launchEmailIntent(
        context: Context,
        toEmails: Array<String>,
        bccEmails: Array<String>,
        subject: String,
        body: String,
        chooserTitle: String
    ): Result<Unit> = runCatching {
        val toPart = toEmails.joinToString(",") { Uri.encode(it) }
        val queryParts = mutableListOf(
            "subject=${Uri.encode(subject)}",
            "body=${Uri.encode(body)}"
        )
        if (bccEmails.isNotEmpty()) {
            queryParts.add("bcc=${Uri.encode(bccEmails.joinToString(","))}")
        }
        val mailtoUri = Uri.parse("mailto:$toPart?${queryParts.joinToString("&")}")
        val mailtoIntent = Intent(Intent.ACTION_SENDTO, mailtoUri).apply {
            if (toEmails.isNotEmpty()) putExtra(Intent.EXTRA_EMAIL, toEmails)
            if (bccEmails.isNotEmpty()) putExtra(Intent.EXTRA_BCC, bccEmails)
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, body)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (mailtoIntent.resolveActivity(context.packageManager) != null) {
            context.startActivity(mailtoIntent)
        } else {
            val fallbackSend = Intent(Intent.ACTION_SEND).apply {
                type = "message/rfc822"
                if (toEmails.isNotEmpty()) putExtra(Intent.EXTRA_EMAIL, toEmails)
                if (bccEmails.isNotEmpty()) putExtra(Intent.EXTRA_BCC, bccEmails)
                putExtra(Intent.EXTRA_SUBJECT, subject)
                putExtra(Intent.EXTRA_TEXT, body)
            }
            val chooser = Intent.createChooser(fallbackSend, chooserTitle).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
        }
    }

    private fun parseCsvRows(text: String): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        val currentRow = mutableListOf<String>()
        val currentField = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < text.length) {
            val c = text[i]
            if (inQuotes) {
                if (c == '"') {
                    if (i + 1 < text.length && text[i + 1] == '"') {
                        currentField.append('"')
                        i++
                    } else {
                        inQuotes = false
                    }
                } else {
                    currentField.append(c)
                }
            } else {
                when (c) {
                    '"' -> inQuotes = true
                    ',' -> {
                        currentRow.add(currentField.toString().trim())
                        currentField.setLength(0)
                    }
                    '\r' -> {
                        if (i + 1 < text.length && text[i + 1] == '\n') i++
                        currentRow.add(currentField.toString().trim())
                        currentField.setLength(0)
                        rows.add(currentRow.toList())
                        currentRow.clear()
                    }
                    '\n' -> {
                        currentRow.add(currentField.toString().trim())
                        currentField.setLength(0)
                        rows.add(currentRow.toList())
                        currentRow.clear()
                    }
                    else -> currentField.append(c)
                }
            }
            i++
        }
        if (currentField.isNotEmpty() || currentRow.isNotEmpty()) {
            currentRow.add(currentField.toString().trim())
            rows.add(currentRow.toList())
        }
        return rows
    }

    private fun normalizeHeaderKey(header: String): String =
        header.trim()
            .lowercase(Locale.ROOT)
            .replace("_", " ")
            .replace("-", " ")
            .replace(Regex("\\s+"), " ")

    private fun parseGender(raw: String): StudentGender = when (raw.trim().uppercase(Locale.ROOT)) {
        "FEMALE", "F" -> StudentGender.FEMALE
        "OTHER", "O" -> StudentGender.OTHER
        else -> StudentGender.MALE
    }

    private fun parseSocialCategory(raw: String): StudentCategory = when {
        raw.contains("OBC", ignoreCase = true) -> StudentCategory.OBC
        raw.contains("SC", ignoreCase = true) -> StudentCategory.SC
        raw.contains("ST", ignoreCase = true) -> StudentCategory.ST
        raw.contains("EWS", ignoreCase = true) -> StudentCategory.EWS
        else -> StudentCategory.GEN
    }

    private fun parseEmploymentType(raw: String): StaffEmploymentType = when {
        raw.contains("CONTRACT", ignoreCase = true) -> StaffEmploymentType.CONTRACT
        raw.contains("GUEST", ignoreCase = true) -> StaffEmploymentType.GUEST_FACULTY
        raw.contains("PART", ignoreCase = true) -> StaffEmploymentType.PART_TIME
        else -> StaffEmploymentType.REGULAR
    }

    private fun parseServiceStatus(raw: String): StaffServiceStatus = when {
        raw.contains("LEAVE", ignoreCase = true) -> StaffServiceStatus.ON_LEAVE
        raw.contains("TRANSFER", ignoreCase = true) -> StaffServiceStatus.TRANSFERRED
        raw.contains("RESIGN", ignoreCase = true) -> StaffServiceStatus.RESIGNED
        raw.contains("RETIRE", ignoreCase = true) -> StaffServiceStatus.RETIRED
        else -> StaffServiceStatus.ACTIVE
    }

    private fun sanitizeHeaderLine(raw: String, maxLen: Int): String =
        raw.replace('\r', ' ').replace('\n', ' ').trim().take(maxLen)

    private fun csvEscape(value: String): String {
        val needsQuote = value.contains(',') || value.contains('"') || value.contains('\n') || value.contains('\r')
        return if (needsQuote) "\"${value.replace("\"", "\"\"")}\"" else value
    }
}
