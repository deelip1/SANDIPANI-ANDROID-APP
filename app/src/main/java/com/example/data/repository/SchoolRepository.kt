package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.firestore.OperationType
import com.example.data.firestore.handleFirestoreError
import com.example.data.model.AttendanceRecord
import com.example.data.model.AttendanceStatus
import com.example.data.model.BOOTSTRAP_PRINCIPAL_EMAIL
import com.example.data.model.BusLiveLocation
import com.example.data.model.BusRoute
import com.example.data.model.BusTripType
import com.example.data.model.LocationCheckIn
import com.example.data.model.MissingInfoScanReport
import com.example.data.model.RegisteredUser
import com.example.data.model.SCHOOL_CLASSES
import com.example.data.model.SCHOOL_FULL_NAME_HI
import com.example.data.model.SCHOOL_SECTIONS
import com.example.data.model.SchoolSettings
import com.example.data.model.StaffProfile
import com.example.data.model.StaffRole
import com.example.data.model.Student
import com.example.data.model.StudentDocument
import com.example.data.model.TransportAttendanceRecord
import com.example.data.model.TransportMode
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class SchoolRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
    val studentRepository: StudentRepository = FirestoreStudentRepository(db, auth),
    val attendanceRepository: AttendanceRepository = FirestoreAttendanceRepository(db, auth),
    val userRegistrationRepository: UserRegistrationRepository = UserRegistrationRepository(db, auth)
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            throw IllegalStateException("Google साइन-इन आवश्यक है।")
        }
        return uid
    }

    private fun currentUserName(): String {
        val user = auth.currentUser
        return (user?.displayName?.takeIf { it.isNotBlank() }
            ?: user?.email?.substringBefore("@")
            ?: "Staff").take(100)
    }

    private fun currentUserEmail(): String = (auth.currentUser?.email ?: "").take(150)

    private fun isBootstrapPrincipal(): Boolean {
        val user = auth.currentUser ?: return false
        return user.email.equals(BOOTSTRAP_PRINCIPAL_EMAIL, ignoreCase = true) && user.isEmailVerified
    }

    private fun sanitizeId(raw: String): String =
        raw.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(120)

    // --- INITIALIZATION ---

    suspend fun ensureWorkspaceInitialized(): Result<StaffProfile> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val profilePath = "staff_profiles/$uid"
        return try {
            val profileDoc = db.collection("staff_profiles").document(uid).get().await()
            if (profileDoc.exists()) {
                val existing = profileDoc.toObject(
                    StaffProfile::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
                if (existing != null) {
                    // Ensure school_settings exists if user is owner
                    if (existing.ownerId == uid) {
                        ensureSettingsDocExists(uid)
                    }
                    // Silently backfill human-readable Unique Staff ID if missing on legacy profile
                    if (existing.staffUniqueId.isBlank()) {
                        val generatedId = StaffProfile.generateUniqueId(
                            StaffRole.safeValueOf(existing.role),
                            existing.userId.ifBlank { uid }
                        )
                        runCatching {
                            db.collection("staff_profiles").document(uid).update(
                                mapOf(
                                    "staffUniqueId" to generatedId,
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            ).await()
                        }
                        return Result.success(existing.copy(staffUniqueId = generatedId))
                    }
                    return Result.success(existing)
                }
            }

            // Check if Admin pre-registered this user by Email in `registered_users` (Zero-UID onboarding)
            val matchedRegisteredUser = if (!isBootstrapPrincipal()) {
                userRegistrationRepository.findRegisteredUserByVerifiedEmail(currentUserEmail())
                    ?.takeIf { it.active }
            } else null

            // Check if a Principal already authorized this UID in their school_settings
            val matchingSettings = db.collection("school_settings")
                .whereArrayContains("authorizedUids", uid)
                .get()
                .await()
                .toObjects(SchoolSettings::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                .firstOrNull { it.ownerId != uid }

            val role: StaffRole
            val ownerId: String
            val designation: String
            val generatedStaffUniqueId: String
            val resolvedName: String
            val resolvedMobile: String
            val resolvedClass: String
            val resolvedSection: String

            if (matchedRegisteredUser != null && !isBootstrapPrincipal()) {
                role = matchedRegisteredUser.staffRole
                ownerId = matchedRegisteredUser.ownerId
                designation = matchedRegisteredUser.designation.ifBlank { role.hindiLabel }
                generatedStaffUniqueId = matchedRegisteredUser.userId
                resolvedName = matchedRegisteredUser.fullName.ifBlank { currentUserName() }
                resolvedMobile = matchedRegisteredUser.mobileNumber
                resolvedClass = matchedRegisteredUser.assignedClass
                resolvedSection = matchedRegisteredUser.assignedSection
                userRegistrationRepository.linkAuthUidIfNeeded(matchedRegisteredUser, uid)
            } else if (matchingSettings != null && !isBootstrapPrincipal()) {
                val assigned = StaffRole.safeValueOf(matchingSettings.roleByUid[uid])
                role = if (assigned == StaffRole.PRINCIPAL) StaffRole.TEACHER else assigned
                ownerId = matchingSettings.ownerId
                designation = role.hindiLabel
                generatedStaffUniqueId = StaffProfile.generateUniqueId(role, uid)
                resolvedName = currentUserName()
                resolvedMobile = ""
                resolvedClass = ""
                resolvedSection = ""
            } else {
                role = StaffRole.PRINCIPAL
                ownerId = uid
                designation = "प्राचार्य / एडमिन (Principal)"
                generatedStaffUniqueId = StaffProfile.generateUniqueId(role, uid)
                resolvedName = currentUserName()
                resolvedMobile = ""
                resolvedClass = ""
                resolvedSection = ""
                ensureSettingsDocExists(uid)
            }

            val profileMap = buildMap<String, Any> {
                put("userId", uid)
                put("ownerId", ownerId)
                put("staffUniqueId", generatedStaffUniqueId)
                put("displayName", resolvedName)
                put("email", currentUserEmail())
                put("role", role.name)
                put("designation", designation)
                put("assignedClass", resolvedClass)
                put("assignedSection", resolvedSection)
                if (resolvedMobile.isNotBlank()) put("mobileNumber", resolvedMobile)
                put("createdAt", FieldValue.serverTimestamp())
                put("updatedAt", FieldValue.serverTimestamp())
            }
            db.collection("staff_profiles").document(uid).set(profileMap).await()
            val saved = db.collection("staff_profiles").document(uid).get().await()
                .toObject(StaffProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: StaffProfile(
                    id = uid,
                    userId = uid,
                    ownerId = ownerId,
                    staffUniqueId = generatedStaffUniqueId,
                    displayName = resolvedName,
                    email = currentUserEmail(),
                    role = role.name,
                    designation = designation,
                    assignedClass = resolvedClass,
                    assignedSection = resolvedSection,
                    mobileNumber = resolvedMobile
                )
            Result.success(saved)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, profilePath)
            Result.failure(e)
        }
    }

    private suspend fun ensureSettingsDocExists(ownerId: String) {
        val docRef = db.collection("school_settings").document(ownerId)
        val snap = docRef.get().await()
        if (!snap.exists()) {
            val payload = mapOf(
                "ownerId" to ownerId,
                "authorizedUids" to listOf(ownerId),
                "schoolName" to SCHOOL_FULL_NAME_HI,
                "academicSession" to "2026-27",
                "teacherCanAddStudent" to true,
                "teacherCanDeleteStudent" to false,
                "teacherCanEditBasicInfo" to true,
                "teacherCanEditContactAddress" to true,
                "teacherCanEditGovernmentIds" to false,
                "teacherCanEditAcademicTransport" to true,
                "teacherCanUploadPhotoDocs" to true,
                "teacherCanMarkAttendance" to true,
                "teacherCanExportReports" to true,
                "teacherCanSendWhatsApp" to true,
                "teacherCanTrackLocation" to true,
                "staffCanViewStudents" to true,
                "staffCanEditContact" to false,
                "staffCanSendWhatsApp" to false,
                "staffCanTrackLocation" to true,
                "studentParentCanViewAttendance" to true,
                "studentParentCanShareLocation" to true,
                "studentParentCanEditContact" to false,
                "teacherCanViewDocuments" to true,
                "teacherCanUploadDocuments" to true,
                "teacherCanDeleteDocuments" to false,
                "studentCanViewDocuments" to true,
                "studentCanUploadDocuments" to false,
                "studentCanDeleteDocuments" to false,
                "staffCanViewDocuments" to false,
                "staffCanUploadDocuments" to false,
                "staffCanDeleteDocuments" to false,
                "restrictedDocTypesForStudents" to listOf("AADHAAR_CARD", "CASTE_CERTIFICATE"),
                "restrictedDocTypesForTeachers" to emptyList<String>(),
                "customClasses" to SCHOOL_CLASSES,
                "customSections" to SCHOOL_SECTIONS,
                "roleByUid" to mapOf(ownerId to StaffRole.PRINCIPAL.name),
                "classWhatsAppGroups" to emptyMap<String, String>(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
        }
    }

    // --- REALTIME OBSERVATION STREAMS ---

    @OptIn(ExperimentalCoroutinesApi::class)
    fun observeSchoolSettings(userId: String): Flow<SchoolSettings?> = flow {
        val uid = requireUserId()
        require(uid == userId) { "Session mismatch" }
        val email = currentUserEmail().trim().lowercase()
        val path = "school_settings"
        emitAll(
            db.collection(path)
                .whereArrayContains("authorizedUids", uid)
                .snapshots()
                .map { snapshot ->
                    val list = snapshot.toObjects(
                        SchoolSettings::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                    list.firstOrNull { it.ownerId == uid } ?: list.firstOrNull()
                }
                .flatMapLatest { byUid ->
                    if (byUid != null || email.isBlank()) {
                        flowOf(byUid)
                    } else {
                        db.collection(path)
                            .whereArrayContains("authorizedEmails", email)
                            .snapshots()
                            .map { snap ->
                                snap.toObjects(
                                    SchoolSettings::class.java,
                                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                                ).firstOrNull()
                            }
                            .catch { emit(null) }
                    }
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observeRegisteredUsers(userId: String, ownerId: String): Flow<List<RegisteredUser>> =
        userRegistrationRepository.observeRegisteredUsers(userId, ownerId)

    suspend fun verifyRegisteredUserCredentials(
        ownerId: String,
        identifier: String,
        plainPassword: String
    ): Result<RegisteredUser> =
        userRegistrationRepository.verifyUserCredentials(ownerId, identifier, plainPassword)

    fun observeStaffProfile(userId: String): Flow<StaffProfile?> = flow {
        val uid = requireUserId()
        require(uid == userId) { "Session mismatch" }
        val path = "staff_profiles/$uid"
        emitAll(
            db.collection("staff_profiles")
                .document(uid)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(
                            StaffProfile::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else null
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.GET, path, uid)
                    throw error
                }
        )
    }

    fun observeSchoolStaffProfiles(userId: String, ownerId: String): Flow<List<StaffProfile>> = flow {
        val uid = requireUserId()
        require(uid == userId) { "Session mismatch" }
        val targetOwner = ownerId.ifBlank { uid }
        val path = "staff_profiles"
        emitAll(
            db.collection(path)
                .whereEqualTo("ownerId", targetOwner)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        StaffProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedBy { it.displayName.lowercase() }
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.LIST, path, uid)
                    emit(emptyList())
                }
        )
    }

    fun observeLocationCheckIns(userId: String): Flow<List<LocationCheckIn>> = flow {
        val uid = requireUserId()
        require(uid == userId) { "Session mismatch" }
        val path = "location_checkins"
        emitAll(
            db.collection(path)
                .whereArrayContains("authorizedUids", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        LocationCheckIn::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.capturedAtMillis }
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observeBusRoutes(userId: String): Flow<List<BusRoute>> = flow {
        val uid = requireUserId()
        require(uid == userId) { "Session mismatch" }
        val path = "bus_routes"
        emitAll(
            db.collection(path)
                .whereArrayContains("authorizedUids", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        BusRoute::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(compareBy({ it.routeNo.lowercase() }, { it.busNumber.lowercase() }))
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observeTransportAttendance(userId: String): Flow<List<TransportAttendanceRecord>> = flow {
        val uid = requireUserId()
        require(uid == userId) { "Session mismatch" }
        val path = "transport_attendance"
        emitAll(
            db.collection(path)
                .whereArrayContains("authorizedUids", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        TransportAttendanceRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observeBusLiveLocations(userId: String): Flow<List<BusLiveLocation>> = flow {
        val uid = requireUserId()
        require(uid == userId) { "Session mismatch" }
        val path = "bus_live_locations"
        emitAll(
            db.collection(path)
                .whereArrayContains("authorizedUids", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        BusLiveLocation::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.capturedAtMillis }
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    suspend fun saveLocationCheckIn(
        ownerId: String,
        authorizedUids: List<String>,
        subjectName: String,
        subjectRole: StaffRole,
        className: String,
        section: String,
        latitude: Double,
        longitude: Double,
        accuracyMeters: Double,
        addressNote: String,
        capturedAtMillis: Long
    ): Result<String> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val checkInId = sanitizeId("${uid}_${subjectRole.name}_${capturedAtMillis}")
        val docPath = "location_checkins/$checkInId"
        return try {
            require(latitude in -90.0..90.0 && longitude in -180.0..180.0) { "अमान्य GPS निर्देशांक।" }
            val safeAuthorized = (authorizedUids + ownerId + uid).distinct().take(50)
            val payload = mapOf(
                "ownerId" to ownerId,
                "authorizedUids" to safeAuthorized,
                "userId" to uid,
                "subjectName" to subjectName.trim().ifBlank { currentUserName() }.take(120),
                "subjectRole" to subjectRole.name,
                "className" to className.trim().take(20),
                "section" to section.trim().take(10),
                "latitude" to latitude,
                "longitude" to longitude,
                "accuracyMeters" to accuracyMeters.coerceIn(0.0, 100000.0),
                "addressNote" to addressNote.trim().take(200),
                "capturedAtMillis" to capturedAtMillis,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("location_checkins").document(checkInId).set(payload).await()
            Result.success(checkInId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveClassWhatsAppGroup(
        ownerId: String,
        classKey: String,
        groupUrl: String,
        existingGroups: Map<String, String>
    ): Result<Unit> {
        val docPath = "school_settings/$ownerId"
        return try {
            requireUserId()
            val cleanedKey = classKey.trim().take(30)
            require(cleanedKey.isNotBlank()) { "कक्षा-सेक्शन चुनें।" }
            val updatedMap = existingGroups.toMutableMap()
            val trimmedUrl = groupUrl.trim()
            if (trimmedUrl.isBlank()) {
                updatedMap.remove(cleanedKey)
            } else {
                updatedMap[cleanedKey] = trimmedUrl.take(250)
            }
            db.collection("school_settings").document(ownerId).update(
                mapOf(
                    "classWhatsAppGroups" to updatedMap,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateOwnStaffProfile(
        displayName: String,
        designation: String,
        dateOfBirth: String,
        mobileNumber: String,
        photoBase64: String? = null
    ): Result<Unit> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val docPath = "staff_profiles/$uid"
        return try {
            val updates = mutableMapOf<String, Any>(
                "displayName" to displayName.trim().ifBlank { currentUserName() }.take(100),
                "designation" to designation.trim().take(80),
                "dateOfBirth" to dateOfBirth.trim().take(20),
                "mobileNumber" to mobileNumber.trim().take(20),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (photoBase64 != null) {
                updates["photoBase64"] = photoBase64.take(150000)
            }
            db.collection("staff_profiles").document(uid).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    fun observeStudents(userId: String): Flow<List<Student>> =
        studentRepository.observeStudents(userId)

    fun observeStudentsByClass(
        userId: String,
        className: String,
        section: String? = null
    ): Flow<List<Student>> =
        studentRepository.observeStudentsByClass(userId, className, section)

    fun observeStudentById(userId: String, studentId: String): Flow<Student?> =
        studentRepository.observeStudentById(userId, studentId)

    fun observeFilteredStudents(
        userId: String,
        query: String = "",
        className: String? = null,
        section: String? = null
    ): Flow<List<Student>> =
        studentRepository.observeFilteredStudents(userId, query, className, section)

    suspend fun getStudents(userId: String): Result<List<Student>> =
        studentRepository.getStudents(userId)

    suspend fun searchStudents(
        userId: String,
        query: String = "",
        className: String? = null,
        section: String? = null
    ): Result<List<Student>> =
        studentRepository.searchStudents(userId, query, className, section)

    suspend fun scanStudentsMissingInfo(
        userId: String,
        className: String? = null,
        section: String? = null
    ): Result<MissingInfoScanReport> =
        studentRepository.scanStudentsMissingInfo(userId, className, section)

    suspend fun getStudentsByClass(
        userId: String,
        className: String,
        section: String? = null
    ): Result<List<Student>> =
        studentRepository.getStudentsByClass(userId, className, section)

    suspend fun getStudentById(studentId: String): Result<Student?> =
        studentRepository.getStudentById(studentId)

    suspend fun findStudentByRollNumber(
        userId: String,
        className: String,
        section: String,
        rollNo: String
    ): Result<Student?> =
        studentRepository.findStudentByRollNumber(userId, className, section, rollNo)

    fun observeAttendanceRecords(userId: String): Flow<List<AttendanceRecord>> =
        attendanceRepository.observeAttendanceRecords(userId)

    fun observeAttendanceByDate(userId: String, dateIso: String): Flow<List<AttendanceRecord>> =
        attendanceRepository.observeAttendanceByDate(userId, dateIso)

    suspend fun getAttendanceRecords(userId: String): Result<List<AttendanceRecord>> =
        attendanceRepository.getAttendanceRecords(userId)

    suspend fun getAttendanceForClassAndDate(
        ownerId: String,
        dateIso: String,
        className: String,
        section: String
    ): Result<AttendanceRecord?> =
        attendanceRepository.getAttendanceForClassAndDate(ownerId, dateIso, className, section)

    fun observeDocuments(userId: String): Flow<List<StudentDocument>> = flow {
        val uid = requireUserId()
        require(uid == userId) { "Session mismatch" }
        val path = "student_documents"
        emitAll(
            db.collection(path)
                .whereArrayContains("authorizedUids", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        StudentDocument::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    private fun logStreamErrorIfActive(
        error: Throwable,
        operationType: OperationType,
        path: String,
        uid: String
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) return
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, operationType, path)
        }
    }

    // --- STUDENT CRUD & BULK IMPORT (Delegated to StudentRepository) ---

    suspend fun createStudent(
        student: Student,
        ownerId: String,
        authorizedUids: List<String>
    ): Result<String> = studentRepository.createStudent(student, ownerId, authorizedUids)

    suspend fun importStudentsBatch(
        students: List<Student>,
        ownerId: String,
        authorizedUids: List<String>
    ): Result<Int> = studentRepository.importStudentsBatch(students, ownerId, authorizedUids)

    suspend fun updateStudent(
        existing: Student,
        updated: Student,
        effectiveRoleOverride: StaffRole? = null
    ): Result<Unit> =
        studentRepository.updateStudent(existing, updated, effectiveRoleOverride)

    suspend fun deleteStudent(
        studentId: String,
        effectiveRoleOverride: StaffRole? = null
    ): Result<Unit> =
        studentRepository.deleteStudent(studentId, effectiveRoleOverride)

    // --- DOCUMENTS CRUD ---

    suspend fun uploadStudentDocument(
        student: Student,
        docType: String,
        title: String,
        fileName: String,
        mimeType: String,
        fileSizeBytes: Long,
        contentBase64: String
    ): Result<String> {
        var docPath = "student_documents"
        return try {
            val uid = requireUserId()
            require(student.id.isNotBlank()) { "विद्यार्थी आईडी आवश्यक है।" }
            require(fileSizeBytes <= 600_000L && contentBase64.length <= 650_000) {
                "फ़ाइल का आकार 450 KB से अधिक है। कृपया छोटा या कंप्रेस्ड दस्तावेज़ चुनें।"
            }

            val docRef = db.collection("student_documents").document()
            docPath = docRef.path
            val safeAuthorized = (student.authorizedUids + student.ownerId).distinct().take(50)

            val payload = mapOf(
                "ownerId" to student.ownerId,
                "authorizedUids" to safeAuthorized,
                "studentId" to student.id,
                "studentName" to student.name.take(120),
                "docType" to docType,
                "title" to title.trim().ifBlank { fileName }.take(120),
                "fileName" to fileName.trim().take(160),
                "mimeType" to mimeType.take(80),
                "fileSizeBytes" to fileSizeBytes,
                "contentBase64" to contentBase64,
                "uploadedByUid" to uid,
                "uploadedByName" to currentUserName(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()

            // Increment documentCount and sync document reference placeholders on student record
            val studentDocUpdates = mutableMapOf<String, Any>(
                "documentCount" to FieldValue.increment(1L),
                "documentRefs" to (student.documentRefs + (docType to docRef.id)).entries
                    .take(20)
                    .associate { (k, v) -> k to v },
                "updatedByUid" to uid,
                "updatedByName" to currentUserName(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (docType == "AADHAAR_CARD") {
                studentDocUpdates["aadhaarCardDocRef"] = docRef.id
            } else if (docType == "PREVIOUS_MARKSHEET") {
                studentDocUpdates["previousMarksheetDocRef"] = docRef.id
            }
            // Sync denormalized document counter on student record when caller has student-edit privileges
            runCatching {
                db.collection("students").document(student.id).update(studentDocUpdates).await()
            }

            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteStudentDocument(document: StudentDocument): Result<Unit> {
        val docPath = "student_documents/${document.id}"
        return try {
            val uid = requireUserId()
            require(document.id.isNotBlank()) { "अमान्य दस्तावेज़ आईडी।" }
            db.collection("student_documents").document(document.id).delete().await()

            if (document.studentId.isNotBlank()) {
                val studentDoc = db.collection("students").document(document.studentId).get().await()
                val currentCount = studentDoc.getLong("documentCount") ?: 0L
                if (studentDoc.exists()) {
                    val updates = mutableMapOf<String, Any>(
                        "updatedByUid" to uid,
                        "updatedByName" to currentUserName(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    if (currentCount > 0L) {
                        updates["documentCount"] = currentCount - 1L
                    }
                    if (studentDoc.getString("aadhaarCardDocRef") == document.id) {
                        updates["aadhaarCardDocRef"] = ""
                    }
                    if (studentDoc.getString("previousMarksheetDocRef") == document.id) {
                        updates["previousMarksheetDocRef"] = ""
                    }
                    val existingRefs = (studentDoc.get("documentRefs") as? Map<*, *>)
                        ?.entries
                        ?.mapNotNull { (k, v) ->
                            val ks = k as? String
                            val vs = v as? String
                            if (ks != null && vs != null && vs != document.id) ks to vs else null
                        }
                        ?.toMap()
                    if (existingRefs != null) {
                        updates["documentRefs"] = existingRefs
                    }
                    runCatching {
                        db.collection("students").document(document.studentId).update(updates).await()
                    }
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- ATTENDANCE MARKING & PRINCIPAL OVERRIDE (Delegated to AttendanceRepository) ---

    suspend fun saveAttendance(
        ownerId: String,
        authorizedUids: List<String>,
        dateIso: String,
        className: String,
        section: String,
        entries: Map<String, String>,
        markedByRole: StaffRole
    ): Result<Unit> = attendanceRepository.saveAttendance(
        ownerId = ownerId,
        authorizedUids = authorizedUids,
        dateIso = dateIso,
        className = className,
        section = section,
        entries = entries,
        markedByRole = markedByRole
    )

    suspend fun saveSingleStudentAttendance(
        ownerId: String,
        authorizedUids: List<String>,
        student: Student,
        dateIso: String,
        status: AttendanceStatus,
        markedByRole: StaffRole
    ): Result<Unit> = attendanceRepository.saveSingleStudentAttendance(
        ownerId = ownerId,
        authorizedUids = authorizedUids,
        student = student,
        dateIso = dateIso,
        status = status,
        markedByRole = markedByRole
    )

    suspend fun deleteAttendanceRecord(recordId: String): Result<Unit> =
        attendanceRepository.deleteAttendanceRecord(recordId)

    // --- PRINCIPAL PERMISSIONS & STAFF ACCESS ---

    suspend fun updateSchoolPermissions(settings: SchoolSettings): Result<Unit> {
        val docPath = "school_settings/${settings.ownerId}"
        return try {
            requireUserId()
            require(settings.ownerId.isNotBlank()) { "स्कूल आईडी उपलब्ध नहीं है।" }
            db.collection("school_settings").document(settings.ownerId).update(
                mapOf(
                    "schoolName" to settings.schoolName.trim().ifBlank { SCHOOL_FULL_NAME_HI }.take(160),
                    "academicSession" to settings.academicSession.trim().ifBlank { "2026-27" }.take(30),
                    "teacherCanAddStudent" to settings.teacherCanAddStudent,
                    "teacherCanDeleteStudent" to settings.teacherCanDeleteStudent,
                    "teacherCanEditBasicInfo" to settings.teacherCanEditBasicInfo,
                    "teacherCanEditContactAddress" to settings.teacherCanEditContactAddress,
                    "teacherCanEditGovernmentIds" to settings.teacherCanEditGovernmentIds,
                    "teacherCanEditAcademicTransport" to settings.teacherCanEditAcademicTransport,
                    "teacherCanUploadPhotoDocs" to settings.teacherCanUploadDocuments,
                    "teacherCanMarkAttendance" to settings.teacherCanMarkAttendance,
                    "teacherCanExportReports" to settings.teacherCanExportReports,
                    "teacherCanSendWhatsApp" to settings.teacherCanSendWhatsApp,
                    "teacherCanTrackLocation" to settings.teacherCanTrackLocation,
                    "staffCanViewStudents" to settings.staffCanViewStudents,
                    "staffCanEditContact" to settings.staffCanEditContact,
                    "staffCanSendWhatsApp" to settings.staffCanSendWhatsApp,
                    "staffCanTrackLocation" to settings.staffCanTrackLocation,
                    "studentParentCanViewAttendance" to settings.studentParentCanViewAttendance,
                    "studentParentCanShareLocation" to settings.studentParentCanShareLocation,
                    "studentParentCanEditContact" to settings.studentParentCanEditContact,
                    "teacherCanViewDocuments" to settings.teacherCanViewDocuments,
                    "teacherCanUploadDocuments" to settings.teacherCanUploadDocuments,
                    "teacherCanDeleteDocuments" to settings.teacherCanDeleteDocuments,
                    "studentCanViewDocuments" to settings.studentCanViewDocuments,
                    "studentCanUploadDocuments" to settings.studentCanUploadDocuments,
                    "studentCanDeleteDocuments" to settings.studentCanDeleteDocuments,
                    "staffCanViewDocuments" to settings.staffCanViewDocuments,
                    "staffCanUploadDocuments" to settings.staffCanUploadDocuments,
                    "staffCanDeleteDocuments" to settings.staffCanDeleteDocuments,
                    "restrictedDocTypesForStudents" to settings.restrictedDocTypesForStudents.distinct().take(10),
                    "restrictedDocTypesForTeachers" to settings.restrictedDocTypesForTeachers.distinct().take(10),
                    "customClasses" to settings.effectiveClasses.distinct().take(30),
                    "customSections" to settings.effectiveSections.distinct().take(20),
                    "classWhatsAppGroups" to settings.classWhatsAppGroups,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateMemberRole(
        ownerId: String,
        memberUidRaw: String,
        newRole: StaffRole,
        existingRoleMap: Map<String, String>
    ): Result<Unit> {
        val memberUid = memberUidRaw.trim()
        val docPath = "school_settings/$ownerId"
        return try {
            requireUserId()
            require(memberUid.matches(Regex("^[a-zA-Z0-9_\\-]{6,128}$"))) {
                "अमान्य यूज़र UID प्रारूप।"
            }
            require(memberUid != ownerId) {
                "प्राथमिक प्राचार्य (Workspace Owner) की भूमिका बदली नहीं जा सकती।"
            }
            val updatedRoles = existingRoleMap.toMutableMap().apply {
                put(memberUid, newRole.name)
            }
            db.collection("school_settings").document(ownerId).update(
                mapOf(
                    "authorizedUids" to FieldValue.arrayUnion(memberUid),
                    "roleByUid" to updatedRoles,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            runCatching {
                val profileRef = db.collection("staff_profiles").document(memberUid)
                val profileSnap = profileRef.get().await()
                if (profileSnap.exists()) {
                    profileRef.update(
                        mapOf(
                            "ownerId" to ownerId,
                            "role" to newRole.name,
                            "designation" to newRole.hindiLabel,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun authorizeTeacherUid(
        ownerId: String,
        teacherUidRaw: String,
        assignedRole: StaffRole = StaffRole.TEACHER,
        existingRoleMap: Map<String, String> = emptyMap()
    ): Result<Unit> {
        val rawInput = teacherUidRaw.trim()
        val docPath = "school_settings/$ownerId"
        return try {
            requireUserId()
            // Allow Principal to enter either a human-readable Unique Staff ID (e.g., TCH-4821) or Firebase UID
            var teacherUid = rawInput
            if (rawInput.matches(Regex("^[a-zA-Z]{2,5}-[0-9]{3,8}$"))) {
                val matchedProfile = runCatching {
                    db.collection("staff_profiles")
                        .whereEqualTo("staffUniqueId", rawInput.uppercase())
                        .get()
                        .await()
                        .toObjects(StaffProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .firstOrNull()
                }.getOrNull()
                if (matchedProfile != null && matchedProfile.userId.isNotBlank()) {
                    teacherUid = matchedProfile.userId
                } else {
                    throw IllegalArgumentException("यूनिक आईडी '${rawInput.uppercase()}' से कोई पंजीकृत शिक्षक/स्टाफ प्रोफ़ाइल नहीं मिली।")
                }
            }
            require(teacherUid.matches(Regex("^[a-zA-Z0-9_\\-]{6,128}$"))) {
                "अमान्य यूनिक आईडी या यूज़र UID प्रारूप।"
            }
            val updatedRoles = existingRoleMap.toMutableMap().apply {
                put(teacherUid, assignedRole.name)
            }
            val settingsRef = db.collection("school_settings").document(ownerId)
            settingsRef.update(
                mapOf(
                    "authorizedUids" to FieldValue.arrayUnion(teacherUid),
                    "roleByUid" to updatedRoles,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            // If this user already has a staff_profiles document, update their role & ownerId directly
            runCatching {
                val profileRef = db.collection("staff_profiles").document(teacherUid)
                val profileSnap = profileRef.get().await()
                if (profileSnap.exists()) {
                    profileRef.update(
                        mapOf(
                            "ownerId" to ownerId,
                            "role" to assignedRole.name,
                            "designation" to assignedRole.hindiLabel,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }

            // Propagate teacher access to existing school students, docs, and attendance
            val students = db.collection("students")
                .whereEqualTo("ownerId", ownerId)
                .get().await()
            val batch = db.batch()
            val uid = requireUserId()
            students.documents.forEach { doc ->
                batch.update(
                    doc.reference,
                    mapOf(
                        "authorizedUids" to FieldValue.arrayUnion(teacherUid),
                        "updatedByUid" to uid,
                        "updatedByName" to currentUserName(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            val docs = db.collection("student_documents")
                .whereEqualTo("ownerId", ownerId)
                .get().await()
            docs.documents.forEach { doc ->
                batch.update(
                    doc.reference,
                    mapOf(
                        "authorizedUids" to FieldValue.arrayUnion(teacherUid),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            val attendance = db.collection("attendance_records")
                .whereEqualTo("ownerId", ownerId)
                .get().await()
            attendance.documents.forEach { doc ->
                batch.update(
                    doc.reference,
                    mapOf(
                        "authorizedUids" to FieldValue.arrayUnion(teacherUid),
                        "markedByUid" to uid,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            val busRoutes = db.collection("bus_routes")
                .whereEqualTo("ownerId", ownerId)
                .get().await()
            busRoutes.documents.forEach { doc ->
                batch.update(
                    doc.reference,
                    mapOf(
                        "authorizedUids" to FieldValue.arrayUnion(teacherUid),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            val transportAtt = db.collection("transport_attendance")
                .whereEqualTo("ownerId", ownerId)
                .get().await()
            transportAtt.documents.forEach { doc ->
                batch.update(
                    doc.reference,
                    mapOf(
                        "authorizedUids" to FieldValue.arrayUnion(teacherUid),
                        "markedByUid" to uid,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            val busLive = db.collection("bus_live_locations")
                .whereEqualTo("ownerId", ownerId)
                .get().await()
            busLive.documents.forEach { doc ->
                batch.update(
                    doc.reference,
                    mapOf(
                        "authorizedUids" to FieldValue.arrayUnion(teacherUid),
                        "updatedByUid" to uid,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun revokeTeacherUid(
        ownerId: String,
        teacherUid: String,
        existingRoleMap: Map<String, String> = emptyMap()
    ): Result<Unit> {
        val docPath = "school_settings/$ownerId"
        return try {
            requireUserId()
            require(teacherUid != ownerId) { "प्रिंसिपल का स्वयं का एक्सेस हटाया नहीं जा सकता।" }
            val updates = mutableMapOf<String, Any>(
                "authorizedUids" to FieldValue.arrayRemove(teacherUid),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (existingRoleMap.containsKey(teacherUid)) {
                updates["roleByUid"] = existingRoleMap.filterKeys { it != teacherUid }
            }
            db.collection("school_settings").document(ownerId).update(updates).await()

            val uid = requireUserId()
            val batch = db.batch()
            db.collection("students").whereEqualTo("ownerId", ownerId).get().await()
                .documents.forEach { doc ->
                    batch.update(
                        doc.reference,
                        mapOf(
                            "authorizedUids" to FieldValue.arrayRemove(teacherUid),
                            "updatedByUid" to uid,
                            "updatedByName" to currentUserName(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            db.collection("student_documents").whereEqualTo("ownerId", ownerId).get().await()
                .documents.forEach { doc ->
                    batch.update(
                        doc.reference,
                        mapOf(
                            "authorizedUids" to FieldValue.arrayRemove(teacherUid),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            db.collection("attendance_records").whereEqualTo("ownerId", ownerId).get().await()
                .documents.forEach { doc ->
                    batch.update(
                        doc.reference,
                        mapOf(
                            "authorizedUids" to FieldValue.arrayRemove(teacherUid),
                            "markedByUid" to uid,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            db.collection("bus_routes").whereEqualTo("ownerId", ownerId).get().await()
                .documents.forEach { doc ->
                    batch.update(
                        doc.reference,
                        mapOf(
                            "authorizedUids" to FieldValue.arrayRemove(teacherUid),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            db.collection("transport_attendance").whereEqualTo("ownerId", ownerId).get().await()
                .documents.forEach { doc ->
                    batch.update(
                        doc.reference,
                        mapOf(
                            "authorizedUids" to FieldValue.arrayRemove(teacherUid),
                            "markedByUid" to uid,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            db.collection("bus_live_locations").whereEqualTo("ownerId", ownerId).get().await()
                .documents.forEach { doc ->
                    batch.update(
                        doc.reference,
                        mapOf(
                            "authorizedUids" to FieldValue.arrayRemove(teacherUid),
                            "updatedByUid" to uid,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    // --- BUS ROUTE MASTER, TRANSPORT ATTENDANCE & CLASSES/SECTIONS MASTER ---

    suspend fun saveBusRoute(
        route: BusRoute,
        ownerId: String,
        authorizedUids: List<String>
    ): Result<String> {
        val docRef = if (route.id.isNotBlank()) {
            db.collection("bus_routes").document(route.id)
        } else {
            db.collection("bus_routes").document()
        }
        val docPath = docRef.path
        return try {
            val uid = requireUserId()
            val cleanedRouteNo = route.routeNo.trim().take(40)
            val cleanedRouteName = route.routeName.trim().take(120)
            val cleanedBusNumber = route.busNumber.trim().take(40)
            require(cleanedRouteNo.isNotBlank()) { "रूट क्रमांक (Route No) आवश्यक है।" }
            require(cleanedRouteName.isNotBlank()) { "रूट का नाम आवश्यक है।" }
            require(cleanedBusNumber.isNotBlank()) { "बस नंबर आवश्यक है।" }

            val extraCrewUids = listOf(
                route.driverUid,
                route.conductorUid,
                route.inchargeTeacherUid,
                route.inchargeTeacher2Uid
            )
                .map { it.trim() }
                .filter { it.length >= 6 }
            val safeAuthorized = (authorizedUids + ownerId + uid + extraCrewUids).distinct().take(50)

            val cleanedWaypoints = route.routeWaypoints
                .map { it.trim().take(120) }
                .filter { it.isNotBlank() }
                .take(30)

            val existing = docRef.get().await()
            if (existing.exists()) {
                docRef.update(
                    mapOf(
                        "authorizedUids" to safeAuthorized,
                        "routeNo" to cleanedRouteNo,
                        "routeName" to cleanedRouteName,
                        "busNumber" to cleanedBusNumber,
                        "stops" to route.stops.trim().take(300),
                        "routeWaypoints" to cleanedWaypoints,
                        "driverName" to route.driverName.trim().take(100),
                        "driverMobile" to route.driverMobile.trim().take(20),
                        "driverUid" to route.driverUid.trim().take(128),
                        "driverStaffId" to route.driverStaffId.trim().uppercase().take(32),
                        "conductorName" to route.conductorName.trim().take(100),
                        "conductorMobile" to route.conductorMobile.trim().take(20),
                        "conductorUid" to route.conductorUid.trim().take(128),
                        "conductorStaffId" to route.conductorStaffId.trim().uppercase().take(32),
                        "inchargeTeacherName" to route.inchargeTeacherName.trim().take(100),
                        "inchargeTeacherMobile" to route.inchargeTeacherMobile.trim().take(20),
                        "inchargeTeacherUid" to route.inchargeTeacherUid.trim().take(128),
                        "inchargeTeacherStaffId" to route.inchargeTeacherStaffId.trim().uppercase().take(32),
                        "inchargeTeacher2Name" to route.inchargeTeacher2Name.trim().take(100),
                        "inchargeTeacher2Mobile" to route.inchargeTeacher2Mobile.trim().take(20),
                        "inchargeTeacher2Uid" to route.inchargeTeacher2Uid.trim().take(128),
                        "inchargeTeacher2StaffId" to route.inchargeTeacher2StaffId.trim().uppercase().take(32),
                        "active" to route.active,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "ownerId" to ownerId,
                        "authorizedUids" to safeAuthorized,
                        "routeNo" to cleanedRouteNo,
                        "routeName" to cleanedRouteName,
                        "busNumber" to cleanedBusNumber,
                        "stops" to route.stops.trim().take(300),
                        "routeWaypoints" to cleanedWaypoints,
                        "driverName" to route.driverName.trim().take(100),
                        "driverMobile" to route.driverMobile.trim().take(20),
                        "driverUid" to route.driverUid.trim().take(128),
                        "driverStaffId" to route.driverStaffId.trim().uppercase().take(32),
                        "conductorName" to route.conductorName.trim().take(100),
                        "conductorMobile" to route.conductorMobile.trim().take(20),
                        "conductorUid" to route.conductorUid.trim().take(128),
                        "conductorStaffId" to route.conductorStaffId.trim().uppercase().take(32),
                        "inchargeTeacherName" to route.inchargeTeacherName.trim().take(100),
                        "inchargeTeacherMobile" to route.inchargeTeacherMobile.trim().take(20),
                        "inchargeTeacherUid" to route.inchargeTeacherUid.trim().take(128),
                        "inchargeTeacherStaffId" to route.inchargeTeacherStaffId.trim().uppercase().take(32),
                        "inchargeTeacher2Name" to route.inchargeTeacher2Name.trim().take(100),
                        "inchargeTeacher2Mobile" to route.inchargeTeacher2Mobile.trim().take(20),
                        "inchargeTeacher2Uid" to route.inchargeTeacher2Uid.trim().take(128),
                        "inchargeTeacher2StaffId" to route.inchargeTeacher2StaffId.trim().uppercase().take(32),
                        "active" to route.active,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateBusRouteWaypoints(
        routeId: String,
        waypoints: List<String>
    ): Result<Unit> {
        val docPath = "bus_routes/$routeId"
        return try {
            requireUserId()
            require(routeId.isNotBlank()) { "अमान्य बस रूट आईडी।" }
            val cleaned = waypoints
                .map { it.trim().take(120) }
                .filter { it.isNotBlank() }
                .take(30)
            db.collection("bus_routes").document(routeId).update(
                mapOf(
                    "routeWaypoints" to cleaned,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun publishBusLiveLocation(
        ownerId: String,
        authorizedUids: List<String>,
        route: BusRoute,
        latitude: Double,
        longitude: Double,
        speedKmh: Double,
        bearing: Double,
        accuracyMeters: Double,
        statusNote: String,
        updatedByRole: StaffRole,
        capturedAtMillis: Long
    ): Result<Unit> {
        val safeRouteId = route.id.ifBlank { sanitizeId(route.routeNo) }
        val docPath = "bus_live_locations/$safeRouteId"
        return try {
            val uid = requireUserId()
            require(safeRouteId.isNotBlank()) { "बस रूट आईडी आवश्यक है।" }
            require(latitude in -90.0..90.0 && longitude in -180.0..180.0) { "अमान्य GPS निर्देशांक।" }

            val safeAuthorized = (authorizedUids + route.authorizedUids + ownerId + uid).distinct().take(50)
            val docRef = db.collection("bus_live_locations").document(safeRouteId)
            val existing = docRef.get().await()

            if (existing.exists()) {
                docRef.update(
                    mapOf(
                        "routeNo" to route.routeNo.trim().take(40),
                        "busNumber" to route.busNumber.trim().take(40),
                        "driverName" to route.driverName.trim().take(100),
                        "latitude" to latitude,
                        "longitude" to longitude,
                        "speedKmh" to speedKmh.coerceIn(0.0, 250.0),
                        "bearing" to bearing.coerceIn(0.0, 360.0),
                        "accuracyMeters" to accuracyMeters.coerceIn(0.0, 100000.0),
                        "statusNote" to statusNote.trim().take(200),
                        "updatedByUid" to uid,
                        "updatedByName" to currentUserName(),
                        "updatedByRole" to updatedByRole.name,
                        "capturedAtMillis" to capturedAtMillis,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "ownerId" to ownerId,
                        "authorizedUids" to safeAuthorized,
                        "routeId" to safeRouteId,
                        "routeNo" to route.routeNo.trim().take(40),
                        "busNumber" to route.busNumber.trim().take(40),
                        "driverName" to route.driverName.trim().take(100),
                        "latitude" to latitude,
                        "longitude" to longitude,
                        "speedKmh" to speedKmh.coerceIn(0.0, 250.0),
                        "bearing" to bearing.coerceIn(0.0, 360.0),
                        "accuracyMeters" to accuracyMeters.coerceIn(0.0, 100000.0),
                        "statusNote" to statusNote.trim().take(200),
                        "updatedByUid" to uid,
                        "updatedByName" to currentUserName(),
                        "updatedByRole" to updatedByRole.name,
                        "capturedAtMillis" to capturedAtMillis,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteBusRoute(routeId: String): Result<Unit> {
        val docPath = "bus_routes/$routeId"
        return try {
            requireUserId()
            require(routeId.isNotBlank()) { "अमान्य बस रूट आईडी।" }
            db.collection("bus_routes").document(routeId).delete().await()
            runCatching {
                db.collection("bus_live_locations").document(routeId).delete().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveTransportAttendance(
        ownerId: String,
        authorizedUids: List<String>,
        dateIso: String,
        route: BusRoute,
        tripType: BusTripType,
        entries: Map<String, String>,
        entryTimestamps: Map<String, String>,
        markedByRole: StaffRole
    ): Result<Unit> {
        val safeRouteId = route.id.ifBlank { sanitizeId(route.routeNo) }
        val recordId = sanitizeId("${ownerId}_${dateIso}_${safeRouteId}_${tripType.name}")
        val docPath = "transport_attendance/$recordId"
        return try {
            val uid = requireUserId()
            require(dateIso.matches(Regex("^\\d{4}-\\d{2}-\\d{2}$"))) { "अमान्य दिनांक प्रारूप।" }
            require(route.routeNo.isNotBlank() && route.busNumber.isNotBlank()) { "बस रूट विवरण आवश्यक हैं।" }

            val total = entries.size.toLong()
            val boarded = entries.values.count { it == "BOARDED" }.toLong()
            val arrivedDropped = entries.values.count { it == "ARRIVED_DROPPED" }.toLong()
            val absent = entries.values.count { it == "ABSENT" }.toLong()
            val safeAuthorized = (authorizedUids + route.authorizedUids + ownerId + uid).distinct().take(50)

            val docRef = db.collection("transport_attendance").document(recordId)
            val existing = docRef.get().await()
            if (existing.exists()) {
                docRef.update(
                    mapOf(
                        "routeNo" to route.routeNo.trim().take(40),
                        "busNumber" to route.busNumber.trim().take(40),
                        "totalStudents" to total,
                        "boardedCount" to boarded,
                        "arrivedDroppedCount" to arrivedDropped,
                        "absentCount" to absent,
                        "entries" to entries,
                        "entryTimestamps" to entryTimestamps,
                        "markedByUid" to uid,
                        "markedByName" to currentUserName(),
                        "markedByRole" to markedByRole.name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "ownerId" to ownerId,
                        "authorizedUids" to safeAuthorized,
                        "dateIso" to dateIso,
                        "routeId" to safeRouteId,
                        "routeNo" to route.routeNo.trim().take(40),
                        "busNumber" to route.busNumber.trim().take(40),
                        "tripType" to tripType.name,
                        "totalStudents" to total,
                        "boardedCount" to boarded,
                        "arrivedDroppedCount" to arrivedDropped,
                        "absentCount" to absent,
                        "entries" to entries,
                        "entryTimestamps" to entryTimestamps,
                        "markedByUid" to uid,
                        "markedByName" to currentUserName(),
                        "markedByRole" to markedByRole.name,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun assignStudentsToBusRoute(
        studentIdsToAssign: List<String>,
        studentIdsToUnassign: List<String>,
        routeNo: String
    ): Result<Int> {
        val docPath = "students"
        return try {
            val uid = requireUserId()
            val cleanedRoute = routeNo.trim().take(40)
            val totalOps = studentIdsToAssign.size + studentIdsToUnassign.size
            if (totalOps == 0) return Result.success(0)

            val allOps = buildList {
                studentIdsToAssign.distinct().forEach { id -> add(id to true) }
                studentIdsToUnassign.distinct().forEach { id -> add(id to false) }
            }
            allOps.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { (studentId, assign) ->
                    val ref = db.collection("students").document(studentId)
                    val updates = mapOf(
                        "busRouteNo" to if (assign) cleanedRoute else "",
                        "transportMode" to if (assign && cleanedRoute.isNotBlank()) TransportMode.SCHOOL_BUS.name else TransportMode.SELF.name,
                        "updatedByUid" to uid,
                        "updatedByName" to currentUserName(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    batch.update(ref, updates)
                }
                batch.commit().await()
            }
            Result.success(allOps.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateCustomClassesAndSections(
        ownerId: String,
        classes: List<String>,
        sections: List<String>
    ): Result<Unit> {
        val docPath = "school_settings/$ownerId"
        return try {
            requireUserId()
            val cleanedClasses = classes.map { it.trim().take(20) }.filter { it.isNotBlank() }.distinct().take(30)
            val cleanedSections = sections.map { it.trim().uppercase().take(10) }.filter { it.isNotBlank() }.distinct().take(20)
            require(cleanedClasses.isNotEmpty()) { "कम से कम 1 कक्षा आवश्यक है।" }
            require(cleanedSections.isNotEmpty()) { "कम से कम 1 सेक्शन आवश्यक है।" }
            db.collection("school_settings").document(ownerId).update(
                mapOf(
                    "customClasses" to cleanedClasses,
                    "customSections" to cleanedSections,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    companion object {
        fun mergeSingleStudentEntry(
            existingEntries: Map<String, String>,
            studentId: String,
            status: AttendanceStatus
        ): Map<String, String> =
            FirestoreAttendanceRepository.mergeSingleStudentEntry(
                existingEntries = existingEntries,
                studentId = studentId,
                status = status
            )
    }
}
