package com.example.util

import com.example.data.model.AttendanceRecord
import com.example.data.model.ClassTeacherAssignment
import com.example.data.model.RegisteredUser
import com.example.data.model.StaffProfile
import com.example.data.model.StaffRecord
import com.example.data.model.StaffRole
import com.example.data.model.StaffServiceStatus
import com.example.data.model.TeacherRegistration
import com.example.data.model.TeacherSubjectMapping
import com.example.data.model.TimetableEntry
import java.util.Locale

enum class DuplicateCandidateSource(val labelHi: String, val labelEn: String) {
    STAFF_RECORD("स्टाफ डायरेक्टरी", "Staff Directory"),
    REGISTERED_USER("पंजीकृत खाता", "Registered User"),
    STAFF_PROFILE("लॉगिन प्रोफ़ाइल", "Auth Profile"),
    TEACHER_REGISTRATION("स्व-पंजीयन", "Self Registration")
}

/**
 * Single identity entry discovered during duplicate staff/teacher scanning across all collections.
 */
data class DuplicateStaffCandidate(
    val candidateKey: String,
    val primaryId: String,
    val fullName: String,
    val employeeCode: String,
    val email: String,
    val mobileNumber: String,
    val authUid: String,
    val role: StaffRole,
    val designation: String,
    val sources: List<DuplicateCandidateSource>,
    val staffRecordId: String = "",
    val registeredUserId: String = "",
    val staffProfileId: String = "",
    val teacherRegistrationId: String = "",
    val linkedMappingsCount: Int = 0,
    val linkedClassTeacherCount: Int = 0,
    val linkedTimetablePeriodsCount: Int = 0,
    val linkedAttendanceCount: Int = 0,
    val isActive: Boolean = true
) {
    val totalLinkedRecords: Int
        get() = linkedMappingsCount + linkedClassTeacherCount + linkedTimetablePeriodsCount + linkedAttendanceCount
}

data class DuplicateStaffCluster(
    val clusterKey: String,
    val displayName: String,
    val matchReasonHi: String,
    val candidates: List<DuplicateStaffCandidate>,
    val recommendedPrimaryKey: String
)

data class DuplicateStaffMergeReport(
    val primaryId: String,
    val primaryName: String,
    val mergedDuplicateIds: List<String>,
    val relinkedMappings: Int,
    val relinkedClassTeachers: Int,
    val relinkedTimetablePeriods: Int,
    val relinkedAttendance: Int,
    val relinkedRubrics: Int,
    val relinkedExamSchedules: Int,
    val archivedRecordsCount: Int
)

/**
 * Pure Kotlin Duplicate Detection & Normalization Engine across Staff Directory,
 * Registered Users, Auth Profiles, and Self-Registrations.
 *
 * Detects duplicate staff/teacher profiles that received different unique IDs
 * (for example, "Shefali Joshi" / "शेफाली जोशी" appearing with two different Employee/User IDs)
 * via normalized name (with honorific stripping & Devanagari-Latin phonetic folding),
 * employee code, email, and mobile number.
 */
object StaffDuplicateMergeEngine {

    private val HONORIFIC_REGEX = Regex(
        "^(shri|smt|kumari|ku|mr|mrs|ms|miss|dr|prof|er|श्री|श्रीमती|सुश्री|कु\\.?|डॉ\\.?)\\.?\\s+",
        RegexOption.IGNORE_CASE
    )

    private val DEVANAGARI_TO_LATIN: Map<Char, String> = mapOf(
        'अ' to "a", 'आ' to "a", 'इ' to "i", 'ई' to "i", 'उ' to "u", 'ऊ' to "u",
        'ए' to "e", 'ऐ' to "ai", 'ओ' to "o", 'औ' to "au",
        'क' to "k", 'ख' to "kh", 'ग' to "g", 'घ' to "gh",
        'च' to "ch", 'छ' to "chh", 'ज' to "j", 'झ' to "jh",
        'ट' to "t", 'ठ' to "th", 'ड' to "d", 'ढ' to "dh", 'ण' to "n",
        'त' to "t", 'थ' to "th", 'द' to "d", 'ध' to "dh", 'न' to "n",
        'प' to "p", 'फ' to "f", 'ब' to "b", 'भ' to "bh", 'म' to "m",
        'य' to "y", 'र' to "r", 'ल' to "l", 'व' to "v",
        'श' to "sh", 'ष' to "sh", 'स' to "s", 'ह' to "h",
        'ा' to "a", 'ि' to "i", 'ी' to "i", 'ु' to "u", 'ू' to "u",
        'े' to "e", 'ै' to "ai", 'ो' to "o", 'ौ' to "au",
        'ं' to "n", 'ँ' to "n", '्' to "", '़' to ""
    )

    /**
     * Produces a clean phonetic/normalized full name key so "Shefali Joshi",
     * "Smt. Shefali  Joshi", "shefali joshi", and "शेफाली जोशी" produce the SAME match key!
     */
    fun normalizeFullNameKey(rawName: String?): String {
        var s = rawName?.trim().orEmpty()
        if (s.isBlank()) return ""
        repeat(2) { s = HONORIFIC_REGEX.replace(s, "").trim() }
        val folded = buildString(s.length) {
            for (ch in s.lowercase(Locale.ROOT)) {
                val mapped = DEVANAGARI_TO_LATIN[ch]
                when {
                    mapped != null -> append(mapped)
                    ch in 'a'..'z' || ch == ' ' -> append(ch)
                }
            }
        }
        return folded
            .replace("ph", "f")
            .replace("sh", "s")
            .replace("ee", "i")
            .replace("oo", "u")
            .replace("aa", "a")
            .replace("w", "v")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    fun normalizePhone10(rawPhone: String?): String {
        val digits = rawPhone.orEmpty().filter { it.isDigit() }
        return if (digits.length >= 10) digits.takeLast(10) else ""
    }

    fun normalizeEmail(rawEmail: String?): String =
        rawEmail?.trim()?.lowercase(Locale.ROOT).orEmpty()

    fun normalizeCode(rawCode: String?): String =
        rawCode?.trim()?.uppercase(Locale.ROOT)?.replace(Regex("[^A-Z0-9_\\-]"), "").orEmpty()

    /**
     * Scans ALL unified teacher/staff records AND raw staff records to find every cluster
     * of duplicate profiles (same normalized name, phone, email, or employee code across
     * multiple unique IDs) and computes linked record counts for each candidate.
     */
    fun detectDuplicateClusters(
        unifiedRecords: List<UnifiedTeacherRecord>,
        staffRecords: List<StaffRecord> = emptyList(),
        mappings: List<TeacherSubjectMapping> = emptyList(),
        classTeacherAssignments: List<ClassTeacherAssignment> = emptyList(),
        timetableEntries: List<TimetableEntry> = emptyList(),
        attendanceRecords: List<AttendanceRecord> = emptyList()
    ): List<DuplicateStaffCluster> {
        val candidates = mutableListOf<DuplicateStaffCandidate>()

        // 1. Convert active/non-archived unified records into distinct candidates
        unifiedRecords.forEachIndexed { idx, u ->
            if (!u.isActive && u.staffRecord?.statusEnum == StaffServiceStatus.RESIGNED) return@forEachIndexed
            val id = u.displayTeacherId.ifBlank { u.canonicalKey }
            val sources = buildList {
                if (u.staffRecord != null) add(DuplicateCandidateSource.STAFF_RECORD)
                if (u.registeredUser != null) add(DuplicateCandidateSource.REGISTERED_USER)
                if (u.staffProfile != null) add(DuplicateCandidateSource.STAFF_PROFILE)
                if (u.teacherRegistration != null) add(DuplicateCandidateSource.TEACHER_REGISTRATION)
            }
            val mapCount = mappings.count { m ->
                m.active && u.matchesTeacherReference(m.teacherUserId, m.teacherAuthUid, m.teacherEmail)
            }
            val ctCount = classTeacherAssignments.count { ct ->
                ct.active && u.matchesTeacherReference(ct.teacherUserId, ct.teacherAuthUid, ct.teacherEmail)
            }
            val ttCount = timetableEntries.count { t ->
                u.matchesTeacherReference(t.teacherUserId, t.teacherAuthUid, "")
            }
            val attCount = attendanceRecords.count { a ->
                u.authUid.isNotBlank() && a.markedByUid.equals(u.authUid, ignoreCase = true)
            }
            candidates += DuplicateStaffCandidate(
                candidateKey = "U_${idx}_${u.canonicalKey}",
                primaryId = id,
                fullName = u.fullName,
                employeeCode = u.staffId,
                email = u.normalizedEmail,
                mobileNumber = u.mobileNumber,
                authUid = u.authUid,
                role = u.role,
                designation = u.designation,
                sources = sources,
                staffRecordId = u.staffRecord?.id.orEmpty(),
                registeredUserId = u.registeredUser?.id.orEmpty(),
                staffProfileId = u.staffProfile?.id.orEmpty(),
                teacherRegistrationId = u.teacherRegistration?.id.orEmpty(),
                linkedMappingsCount = mapCount,
                linkedClassTeacherCount = ctCount,
                linkedTimetablePeriodsCount = ttCount,
                linkedAttendanceCount = attCount,
                isActive = u.isActive
            )
        }

        // 2. Also inspect raw staffRecords in case two /staff_records docs collapsed in unified list
        val capturedStaffDocIds = candidates.map { it.staffRecordId }.filter { it.isNotBlank() }.toSet()
        staffRecords.forEach { rec ->
            if (rec.id.isBlank() || rec.id in capturedStaffDocIds) return@forEach
            if (rec.statusEnum == StaffServiceStatus.RESIGNED || rec.statusEnum == StaffServiceStatus.RETIRED) return@forEach
            candidates += DuplicateStaffCandidate(
                candidateKey = "S_${rec.id}",
                primaryId = rec.employeeCode.ifBlank { rec.id },
                fullName = rec.fullName,
                employeeCode = rec.employeeCode,
                email = normalizeEmail(rec.email),
                mobileNumber = rec.mobileNumber,
                authUid = "",
                role = rec.staffRoleEnum,
                designation = rec.designation,
                sources = listOf(DuplicateCandidateSource.STAFF_RECORD),
                staffRecordId = rec.id,
                isActive = rec.statusEnum == StaffServiceStatus.ACTIVE || rec.statusEnum == StaffServiceStatus.ON_LEAVE
            )
        }

        if (candidates.size <= 1) return emptyList()

        // Union-Find clustering across matching name, phone, email, or employee code
        val parent = IntArray(candidates.size) { it }
        val reasons = mutableMapOf<Pair<Int, Int>, String>()

        fun find(i: Int): Int {
            var x = i
            while (parent[x] != x) {
                parent[x] = parent[parent[x]]
                x = parent[x]
            }
            return x
        }

        fun union(a: Int, b: Int, reason: String) {
            val ra = find(a)
            val rb = find(b)
            if (ra != rb) {
                parent[rb] = ra
                reasons[minOf(a, b) to maxOf(a, b)] = reason
            }
        }

        val byName = mutableMapOf<String, Int>()
        val byPhone = mutableMapOf<String, Int>()
        val byEmail = mutableMapOf<String, Int>()
        val byCode = mutableMapOf<String, Int>()

        candidates.forEachIndexed { idx, c ->
            val nameKey = normalizeFullNameKey(c.fullName)
            if (nameKey.length >= 3 && nameKey.contains(" ")) {
                byName[nameKey]?.let { prev -> union(prev, idx, "समान नाम (Same Name)") } ?: run { byName[nameKey] = idx }
            }
            val phone = normalizePhone10(c.mobileNumber)
            if (phone.length == 10) {
                byPhone[phone]?.let { prev -> union(prev, idx, "समान मोबाइल नंबर (Same Phone)") } ?: run { byPhone[phone] = idx }
            }
            val email = normalizeEmail(c.email)
            if (email.contains("@")) {
                byEmail[email]?.let { prev -> union(prev, idx, "समान ईमेल (Same Email)") } ?: run { byEmail[email] = idx }
            }
            val code = normalizeCode(c.employeeCode)
            if (code.length >= 3) {
                byCode[code]?.let { prev -> union(prev, idx, "समान Employee ID") } ?: run { byCode[code] = idx }
            }
        }

        val groups = candidates.indices.groupBy { find(it) }.values.filter { it.size > 1 }
        return groups.map { indexGroup ->
            val groupCandidates = indexGroup.map { candidates[it] }
                .sortedWith(
                    compareByDescending<DuplicateStaffCandidate> { it.totalLinkedRecords }
                        .thenByDescending { if (it.authUid.isNotBlank()) 1 else 0 }
                        .thenByDescending { if (it.staffRecordId.isNotBlank()) 1 else 0 }
                        .thenByDescending { if (it.email.contains("@")) 1 else 0 }
                        .thenByDescending { if (normalizePhone10(it.mobileNumber).length == 10) 1 else 0 }
                        .thenBy { it.primaryId }
                )
            val reasonText = indexGroup.flatMap { i ->
                indexGroup.mapNotNull { j -> if (i < j) reasons[i to j] else null }
            }.distinct().joinToString(" • ").ifBlank { "समान पहचान (Duplicate ID)" }

            val recommended = groupCandidates.first()
            DuplicateStaffCluster(
                clusterKey = "DUP_${normalizeFullNameKey(recommended.fullName).ifBlank { recommended.primaryId }}_${groupCandidates.size}",
                displayName = recommended.fullName,
                matchReasonHi = reasonText,
                candidates = groupCandidates,
                recommendedPrimaryKey = recommended.candidateKey
            )
        }.sortedBy { it.displayName.lowercase(Locale.ROOT) }
    }

    /**
     * Converts any [UnifiedTeacherRecord] that doesn't yet have a `/staff_records` document
     * into a displayable/editable [StaffRecord] so 100% of teachers & staff appear inside
     * the Staff & Teacher Module (zero discrepancy with Teacher-Subject Mapping!).
     */
    fun buildUnifiedStaffRecordsForDisplay(
        staffRecords: List<StaffRecord>,
        unifiedDirectory: List<UnifiedTeacherRecord>
    ): List<StaffRecord> {
        val byDocId = staffRecords.associateBy { it.id }
        val existingEmails = staffRecords.map { normalizeEmail(it.email) }.filter { it.contains("@") }.toSet()
        val existingCodes = staffRecords.map { normalizeCode(it.employeeCode) }.filter { it.length >= 2 }.toSet()
        val existingNamesWithPhone = staffRecords.mapNotNull { r ->
            val n = normalizeFullNameKey(r.fullName)
            val p = normalizePhone10(r.mobileNumber)
            if (n.isNotBlank() && p.length == 10) "$n|$p" else null
        }.toSet()

        val extras = mutableListOf<StaffRecord>()
        unifiedDirectory.forEach { u ->
            if (u.staffRecord != null && u.staffRecord.id in byDocId) return@forEach
            val email = normalizeEmail(u.normalizedEmail)
            val code = normalizeCode(u.staffId)
            val np = "${normalizeFullNameKey(u.fullName)}|${normalizePhone10(u.mobileNumber)}"
            if ((email.contains("@") && email in existingEmails) ||
                (code.length >= 2 && code in existingCodes) ||
                (normalizePhone10(u.mobileNumber).length == 10 && np in existingNamesWithPhone)
            ) {
                return@forEach
            }
            extras += StaffRecord(
                id = "", // blank id signals "create/promote into /staff_records on edit"
                ownerId = u.registeredUser?.ownerId
                    ?: u.staffProfile?.ownerId
                    ?: u.teacherRegistration?.ownerId
                    ?: "",
                employeeCode = u.displayTeacherId.ifBlank { "TR${u.fullName.hashCode().toString().takeLast(6)}" },
                fullName = u.fullName,
                role = u.role.name,
                designation = u.designation.ifBlank { u.role.hindiLabel },
                department = u.department,
                mobileNumber = u.mobileNumber,
                email = u.normalizedEmail,
                assignedSubjects = u.assignedSubjects,
                status = if (u.isActive) StaffServiceStatus.ACTIVE.name else StaffServiceStatus.RESIGNED.name,
                remarks = "सिंक्ड प्रोफ़ाइल (${u.source.hindiLabel})"
            )
        }
        return (staffRecords + extras).sortedBy { it.fullName.lowercase(Locale.ROOT) }
    }
}
