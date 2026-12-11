package com.example.util

import com.example.data.model.AccountStatus
import com.example.data.model.BusRoute
import com.example.data.model.StaffCategory
import com.example.data.model.StaffProfile
import com.example.data.model.StaffRecord
import com.example.data.model.StaffRole
import com.example.data.model.StaffServiceStatus

/**
 * Unified, role-verified candidate model for Transportation Staff assignment:
 * - Bus Prabhari (Teacher In-Charge) -> ALL active teachers across the school
 * - Bus Driver -> STRICTLY active users with DRIVER role
 * - Bus Conductor -> STRICTLY active users with CONDUCTOR role
 */
data class TransportStaffCandidate(
    val uid: String = "",
    val staffUniqueId: String = "",
    val employeeCode: String = "",
    val displayName: String = "",
    val designation: String = "",
    val mobileNumber: String = "",
    val email: String = "",
    val licenceNumber: String = "",
    val licenceExpiry: String = "",
    val role: StaffRole = StaffRole.TEACHER,
    val isActive: Boolean = true,
    val subjectsSummary: String = "",
    val assignedClassDisplay: String = "",
    val sourceTag: String = ""
) {
    val bestIdentifier: String
        get() = employeeCode.ifBlank { staffUniqueId.ifBlank { uid.take(10) } }

    val primaryMatchKey: String
        get() = uid.ifBlank { staffUniqueId.ifBlank { employeeCode.ifBlank { displayName } } }
}

data class StaffAssignmentValidationResult(
    val isValid: Boolean,
    val errorMessage: String? = null
)

object TransportStaffSelectionEngine {

    private val ELIGIBLE_BUS_PRABHARI_ROLES: Set<StaffRole> = setOf(
        StaffRole.TEACHER,
        StaffRole.BUS_INCHARGE,
        StaffRole.WING_INCHARGE,
        StaffRole.VICE_PRINCIPAL,
        StaffRole.PRINCIPAL,
        StaffRole.ADMIN,
        StaffRole.SUPER_ADMIN
    )

    private val NON_TEACHER_ROLES: Set<StaffRole> = setOf(
        StaffRole.DRIVER,
        StaffRole.CONDUCTOR,
        StaffRole.BUS_STAFF,
        StaffRole.STUDENT,
        StaffRole.PARENT
    )

    /**
     * Returns ALL active teachers from BOTH the Teacher Management database ([staffRecords])
     * and approved user accounts ([staffProfiles]) without restricting to class teachers,
     * single-subject teachers, or truncating the list.
     */
    fun resolveEligibleBusPrabhariTeachers(
        staffProfiles: List<StaffProfile>,
        staffRecords: List<StaffRecord>
    ): List<TransportStaffCandidate> {
        val mergedByKey = LinkedHashMap<String, TransportStaffCandidate>()

        // 1. Ingest all ACTIVE teachers from the complete Teacher Management directory (staff_records)
        staffRecords.forEach { rec ->
            val role = rec.staffRoleEnum
            val isActive = rec.statusEnum == StaffServiceStatus.ACTIVE
            val isTeachingRole = role in ELIGIBLE_BUS_PRABHARI_ROLES ||
                (rec.staffCategoryEnum == StaffCategory.TEACHING && role !in NON_TEACHER_ROLES)
            if (!isActive || !isTeachingRole || role in NON_TEACHER_ROLES) return@forEach

            val name = rec.fullName.trim()
            if (name.isBlank()) return@forEach

            val candidate = TransportStaffCandidate(
                uid = "",
                staffUniqueId = rec.teacherPortalCode.trim().uppercase().ifBlank {
                    rec.employeeCode.trim().uppercase()
                },
                employeeCode = rec.employeeCode.trim().uppercase(),
                displayName = name,
                designation = rec.designation.trim().ifBlank { role.hindiLabel },
                mobileNumber = rec.mobileNumber.trim(),
                email = rec.email.trim().lowercase(),
                role = role,
                isActive = true,
                subjectsSummary = rec.assignedSubjects.filter { it.isNotBlank() }.joinToString(", "),
                assignedClassDisplay = rec.assignedClassDisplay,
                sourceTag = "Teacher Directory"
            )
            mergeCandidate(mergedByKey, candidate)
        }

        // 2. Merge / add all APPROVED active teaching accounts from staffProfiles / users
        staffProfiles.forEach { prof ->
            val role = prof.roleEnum
            val isActive = prof.accountStatusEnum == AccountStatus.APPROVED
            if (!isActive || role !in ELIGIBLE_BUS_PRABHARI_ROLES || role in NON_TEACHER_ROLES) return@forEach

            val name = prof.displayName.trim()
            if (name.isBlank()) return@forEach

            val uid = prof.userId.ifBlank { prof.id }.trim()
            val uniq = prof.resolvedUniqueId.trim().uppercase()
            val candidate = TransportStaffCandidate(
                uid = uid,
                staffUniqueId = uniq,
                employeeCode = prof.uniqueStaffId.trim().uppercase().ifBlank { uniq },
                displayName = name,
                designation = prof.designation.trim().ifBlank { role.hindiLabel },
                mobileNumber = prof.mobileNumber.trim(),
                email = prof.email.trim().lowercase(),
                role = role,
                isActive = true,
                assignedClassDisplay = if (prof.assignedClass.isNotBlank()) {
                    "कक्षा ${prof.assignedClass}${if (prof.assignedSection.isNotBlank()) "-${prof.assignedSection}" else ""}"
                } else "",
                sourceTag = "Staff Account"
            )
            mergeCandidate(mergedByKey, candidate)
        }

        return mergedByKey.values.sortedBy { it.displayName.lowercase() }
    }

    /**
     * Strictly returns ONLY active users assigned the [StaffRole.DRIVER] role.
     * NEVER mixes teachers, conductors, students, parents, or unrelated staff,
     * and NEVER falls back to general staff lists when empty.
     */
    fun resolveEligibleDrivers(
        staffProfiles: List<StaffProfile>,
        staffRecords: List<StaffRecord>
    ): List<TransportStaffCandidate> {
        val mergedByKey = LinkedHashMap<String, TransportStaffCandidate>()

        staffRecords.forEach { rec ->
            if (rec.statusEnum != StaffServiceStatus.ACTIVE) return@forEach
            if (rec.staffRoleEnum != StaffRole.DRIVER) return@forEach
            val name = rec.fullName.trim()
            if (name.isBlank()) return@forEach

            val (licenceNo, licenceExp) = extractLicenceInfo(rec.remarks)
            val candidate = TransportStaffCandidate(
                uid = "",
                staffUniqueId = rec.teacherPortalCode.trim().uppercase().ifBlank {
                    rec.employeeCode.trim().uppercase()
                },
                employeeCode = rec.employeeCode.trim().uppercase(),
                displayName = name,
                designation = rec.designation.trim().ifBlank { StaffRole.DRIVER.hindiLabel },
                mobileNumber = rec.mobileNumber.trim(),
                email = rec.email.trim().lowercase(),
                licenceNumber = licenceNo,
                licenceExpiry = licenceExp,
                role = StaffRole.DRIVER,
                isActive = true,
                sourceTag = "Driver Directory"
            )
            mergeCandidate(mergedByKey, candidate)
        }

        staffProfiles.forEach { prof ->
            if (prof.accountStatusEnum != AccountStatus.APPROVED) return@forEach
            if (prof.roleEnum != StaffRole.DRIVER) return@forEach
            val name = prof.displayName.trim()
            if (name.isBlank()) return@forEach

            val uid = prof.userId.ifBlank { prof.id }.trim()
            val uniq = prof.resolvedUniqueId.trim().uppercase()
            val candidate = TransportStaffCandidate(
                uid = uid,
                staffUniqueId = uniq,
                employeeCode = prof.uniqueStaffId.trim().uppercase().ifBlank { uniq },
                displayName = name,
                designation = prof.designation.trim().ifBlank { StaffRole.DRIVER.hindiLabel },
                mobileNumber = prof.mobileNumber.trim(),
                email = prof.email.trim().lowercase(),
                role = StaffRole.DRIVER,
                isActive = true,
                sourceTag = "Driver Account"
            )
            mergeCandidate(mergedByKey, candidate)
        }

        return mergedByKey.values.sortedBy { it.displayName.lowercase() }
    }

    /**
     * Strictly returns ONLY active users assigned the [StaffRole.CONDUCTOR] role.
     * NEVER mixes drivers, teachers, students, parents, or unrelated staff,
     * and NEVER falls back to driver or general staff lists when empty.
     */
    fun resolveEligibleConductors(
        staffProfiles: List<StaffProfile>,
        staffRecords: List<StaffRecord>
    ): List<TransportStaffCandidate> {
        val mergedByKey = LinkedHashMap<String, TransportStaffCandidate>()

        staffRecords.forEach { rec ->
            if (rec.statusEnum != StaffServiceStatus.ACTIVE) return@forEach
            if (rec.staffRoleEnum != StaffRole.CONDUCTOR) return@forEach
            val name = rec.fullName.trim()
            if (name.isBlank()) return@forEach

            val candidate = TransportStaffCandidate(
                uid = "",
                staffUniqueId = rec.teacherPortalCode.trim().uppercase().ifBlank {
                    rec.employeeCode.trim().uppercase()
                },
                employeeCode = rec.employeeCode.trim().uppercase(),
                displayName = name,
                designation = rec.designation.trim().ifBlank { StaffRole.CONDUCTOR.hindiLabel },
                mobileNumber = rec.mobileNumber.trim(),
                email = rec.email.trim().lowercase(),
                role = StaffRole.CONDUCTOR,
                isActive = true,
                sourceTag = "Conductor Directory"
            )
            mergeCandidate(mergedByKey, candidate)
        }

        staffProfiles.forEach { prof ->
            if (prof.accountStatusEnum != AccountStatus.APPROVED) return@forEach
            if (prof.roleEnum != StaffRole.CONDUCTOR) return@forEach
            val name = prof.displayName.trim()
            if (name.isBlank()) return@forEach

            val uid = prof.userId.ifBlank { prof.id }.trim()
            val uniq = prof.resolvedUniqueId.trim().uppercase()
            val candidate = TransportStaffCandidate(
                uid = uid,
                staffUniqueId = uniq,
                employeeCode = prof.uniqueStaffId.trim().uppercase().ifBlank { uniq },
                displayName = name,
                designation = prof.designation.trim().ifBlank { StaffRole.CONDUCTOR.hindiLabel },
                mobileNumber = prof.mobileNumber.trim(),
                email = prof.email.trim().lowercase(),
                role = StaffRole.CONDUCTOR,
                isActive = true,
                sourceTag = "Conductor Account"
            )
            mergeCandidate(mergedByKey, candidate)
        }

        return mergedByKey.values.sortedBy { it.displayName.lowercase() }
    }

    /**
     * Filters candidates by name, employee ID, unique staff ID, user ID, designation, mobile, or licence.
     */
    fun filterCandidates(
        candidates: List<TransportStaffCandidate>,
        query: String
    ): List<TransportStaffCandidate> {
        val q = query.trim().lowercase()
        if (q.isBlank()) return candidates
        return candidates.filter { c ->
            c.displayName.lowercase().contains(q) ||
                c.employeeCode.lowercase().contains(q) ||
                c.staffUniqueId.lowercase().contains(q) ||
                c.uid.lowercase().contains(q) ||
                c.designation.lowercase().contains(q) ||
                c.mobileNumber.lowercase().contains(q) ||
                c.licenceNumber.lowercase().contains(q) ||
                c.subjectsSummary.lowercase().contains(q)
        }
    }

    /**
     * Strict backend validation for Driver, Conductor, and Bus Prabhari Teacher assignments
     * prior to persisting [BusRoute] in Firestore.
     */
    fun validateRouteStaffAssignment(
        route: BusRoute,
        staffProfiles: List<StaffProfile>,
        staffRecords: List<StaffRecord>
    ): StaffAssignmentValidationResult {
        // Validate effective date window if both dates are supplied
        val from = route.effectiveFromDate.trim()
        val to = route.effectiveToDate.trim()
        if (from.isNotBlank() && to.isNotBlank() && to < from) {
            return StaffAssignmentValidationResult(
                isValid = false,
                errorMessage = "प्रभावी समाप्ति तिथि ($to), प्रारंभ तिथि ($from) से पहले नहीं हो सकती।"
            )
        }

        // Validate Driver role strictly (must be active DRIVER)
        if (route.driverUid.isNotBlank() || route.driverStaffId.isNotBlank()) {
            val matchedProfile = findProfile(staffProfiles, route.driverUid, route.driverStaffId)
            val matchedRecord = findRecord(staffRecords, route.driverStaffId, route.driverName)
            if (matchedProfile != null) {
                if (matchedProfile.accountStatusEnum != AccountStatus.APPROVED) {
                    return StaffAssignmentValidationResult(
                        isValid = false,
                        errorMessage = "चयनित ड्राइवर '${matchedProfile.displayName}' सक्रिय (Active/Approved) नहीं है।"
                    )
                }
                if (matchedProfile.roleEnum != StaffRole.DRIVER) {
                    return StaffAssignmentValidationResult(
                        isValid = false,
                        errorMessage = "'${matchedProfile.displayName}' का रोल '${matchedProfile.roleEnum.hindiLabel}' है — केवल सक्रिय DRIVER रोल वाले उपयोगकर्ता को ड्राइवर नियुक्त किया जा सकता है।"
                    )
                }
            } else if (matchedRecord != null) {
                if (matchedRecord.statusEnum != StaffServiceStatus.ACTIVE) {
                    return StaffAssignmentValidationResult(
                        isValid = false,
                        errorMessage = "चयनित ड्राइवर '${matchedRecord.fullName}' सक्रिय स्थिति में नहीं है।"
                    )
                }
                if (matchedRecord.staffRoleEnum != StaffRole.DRIVER) {
                    return StaffAssignmentValidationResult(
                        isValid = false,
                        errorMessage = "'${matchedRecord.fullName}' का रोल '${matchedRecord.staffRoleEnum.hindiLabel}' है — केवल DRIVER रोल वाले व्यक्ति को ही ड्राइवर चुना जा सकता है।"
                    )
                }
            }
        }

        // Validate Conductor role strictly (must be active CONDUCTOR)
        if (route.conductorUid.isNotBlank() || route.conductorStaffId.isNotBlank()) {
            val matchedProfile = findProfile(staffProfiles, route.conductorUid, route.conductorStaffId)
            val matchedRecord = findRecord(staffRecords, route.conductorStaffId, route.conductorName)
            if (matchedProfile != null) {
                if (matchedProfile.accountStatusEnum != AccountStatus.APPROVED) {
                    return StaffAssignmentValidationResult(
                        isValid = false,
                        errorMessage = "चयनित कंडक्टर '${matchedProfile.displayName}' सक्रिय (Active/Approved) नहीं है।"
                    )
                }
                if (matchedProfile.roleEnum != StaffRole.CONDUCTOR) {
                    return StaffAssignmentValidationResult(
                        isValid = false,
                        errorMessage = "'${matchedProfile.displayName}' का रोल '${matchedProfile.roleEnum.hindiLabel}' है — केवल सक्रिय CONDUCTOR रोल वाले उपयोगकर्ता को कंडक्टर नियुक्त किया जा सकता है।"
                    )
                }
            } else if (matchedRecord != null) {
                if (matchedRecord.statusEnum != StaffServiceStatus.ACTIVE) {
                    return StaffAssignmentValidationResult(
                        isValid = false,
                        errorMessage = "चयनित कंडक्टर '${matchedRecord.fullName}' सक्रिय स्थिति में नहीं है।"
                    )
                }
                if (matchedRecord.staffRoleEnum != StaffRole.CONDUCTOR) {
                    return StaffAssignmentValidationResult(
                        isValid = false,
                        errorMessage = "'${matchedRecord.fullName}' का रोल '${matchedRecord.staffRoleEnum.hindiLabel}' है — केवल CONDUCTOR रोल वाले व्यक्ति को ही कंडक्टर चुना जा सकता है।"
                    )
                }
            }
        }

        // Validate Bus Prabhari Teacher 1 (must be active Teacher / Academic staff — never Driver/Conductor/Student/Parent)
        validateBusPrabhariSlot(
            slotLabel = "बस प्रभारी शिक्षक 1",
            uid = route.inchargeTeacherUid,
            staffId = route.inchargeTeacherStaffId,
            name = route.inchargeTeacherName,
            staffProfiles = staffProfiles,
            staffRecords = staffRecords
        )?.let { return StaffAssignmentValidationResult(false, it) }

        // Validate Bus Prabhari Teacher 2
        validateBusPrabhariSlot(
            slotLabel = "बस प्रभारी शिक्षक 2",
            uid = route.inchargeTeacher2Uid,
            staffId = route.inchargeTeacher2StaffId,
            name = route.inchargeTeacher2Name,
            staffProfiles = staffProfiles,
            staffRecords = staffRecords
        )?.let { return StaffAssignmentValidationResult(false, it) }

        // Guard against assigning the exact same teacher to both Prabhari 1 and Prabhari 2
        val t1Id = route.inchargeTeacherUid.ifBlank { route.inchargeTeacherStaffId }.trim()
        val t2Id = route.inchargeTeacher2Uid.ifBlank { route.inchargeTeacher2StaffId }.trim()
        if (t1Id.isNotBlank() && t2Id.isNotBlank() && t1Id.equals(t2Id, ignoreCase = true)) {
            return StaffAssignmentValidationResult(
                isValid = false,
                errorMessage = "प्रभारी शिक्षक 1 और प्रभारी शिक्षक 2 एक ही शिक्षक नहीं हो सकते। कृपया अलग शिक्षक चुनें या दूसरा स्लॉट खाली रखें।"
            )
        }

        return StaffAssignmentValidationResult(isValid = true)
    }

    private fun validateBusPrabhariSlot(
        slotLabel: String,
        uid: String,
        staffId: String,
        name: String,
        staffProfiles: List<StaffProfile>,
        staffRecords: List<StaffRecord>
    ): String? {
        if (uid.isBlank() && staffId.isBlank()) return null
        val matchedProfile = findProfile(staffProfiles, uid, staffId)
        val matchedRecord = findRecord(staffRecords, staffId, name)
        if (matchedProfile != null) {
            if (matchedProfile.accountStatusEnum != AccountStatus.APPROVED) {
                return "$slotLabel '${matchedProfile.displayName}' सक्रिय स्थिति में नहीं हैं।"
            }
            if (matchedProfile.roleEnum in NON_TEACHER_ROLES || matchedProfile.roleEnum !in ELIGIBLE_BUS_PRABHARI_ROLES) {
                return "$slotLabel केवल सक्रिय शिक्षक ही हो सकते हैं — '${matchedProfile.displayName}' (${matchedProfile.roleEnum.hindiLabel}) पात्र नहीं हैं।"
            }
        } else if (matchedRecord != null) {
            if (matchedRecord.statusEnum != StaffServiceStatus.ACTIVE) {
                return "$slotLabel '${matchedRecord.fullName}' सक्रिय (Active) स्थिति में नहीं हैं।"
            }
            val r = matchedRecord.staffRoleEnum
            val eligible = r in ELIGIBLE_BUS_PRABHARI_ROLES ||
                (matchedRecord.staffCategoryEnum == StaffCategory.TEACHING && r !in NON_TEACHER_ROLES)
            if (!eligible || r in NON_TEACHER_ROLES) {
                return "$slotLabel केवल सक्रिय शिक्षक ही हो सकते हैं — '${matchedRecord.fullName}' (${r.hindiLabel}) पात्र नहीं हैं।"
            }
        }
        return null
    }

    private fun findProfile(
        profiles: List<StaffProfile>,
        uid: String,
        staffId: String
    ): StaffProfile? {
        val cleanUid = uid.trim()
        val cleanId = staffId.trim().uppercase()
        if (cleanUid.isNotBlank()) {
            profiles.firstOrNull {
                it.userId.equals(cleanUid, ignoreCase = true) || it.id.equals(cleanUid, ignoreCase = true)
            }?.let { return it }
        }
        if (cleanId.isNotBlank()) {
            profiles.firstOrNull {
                it.resolvedUniqueId.equals(cleanId, ignoreCase = true) ||
                    it.uniqueStaffId.equals(cleanId, ignoreCase = true)
            }?.let { return it }
        }
        return null
    }

    private fun findRecord(
        records: List<StaffRecord>,
        staffId: String,
        name: String
    ): StaffRecord? {
        val cleanId = staffId.trim().uppercase()
        if (cleanId.isNotBlank()) {
            records.firstOrNull {
                it.employeeCode.equals(cleanId, ignoreCase = true) ||
                    it.teacherPortalCode.equals(cleanId, ignoreCase = true)
            }?.let { return it }
        }
        val cleanName = name.trim().lowercase()
        if (cleanName.isNotBlank() && cleanId.isBlank()) {
            return records.firstOrNull { it.fullName.trim().lowercase() == cleanName }
        }
        return null
    }

    private fun mergeCandidate(
        map: LinkedHashMap<String, TransportStaffCandidate>,
        incoming: TransportStaffCandidate
    ) {
        val existingKey = map.entries.firstOrNull { (_, ex) ->
            (incoming.uid.isNotBlank() && ex.uid.equals(incoming.uid, ignoreCase = true)) ||
                (incoming.employeeCode.isNotBlank() && (
                    ex.employeeCode.equals(incoming.employeeCode, ignoreCase = true) ||
                        ex.staffUniqueId.equals(incoming.employeeCode, ignoreCase = true)
                    )) ||
                (incoming.staffUniqueId.isNotBlank() && (
                    ex.staffUniqueId.equals(incoming.staffUniqueId, ignoreCase = true) ||
                        ex.employeeCode.equals(incoming.staffUniqueId, ignoreCase = true)
                    )) ||
                (incoming.email.isNotBlank() && ex.email.equals(incoming.email, ignoreCase = true)) ||
                (incoming.displayName.equals(ex.displayName, ignoreCase = true) &&
                    incoming.mobileNumber.isNotBlank() &&
                    incoming.mobileNumber.filter { it.isDigit() }.takeLast(10) ==
                    ex.mobileNumber.filter { it.isDigit() }.takeLast(10))
        }?.key

        if (existingKey == null) {
            val key = incoming.uid.ifBlank {
                incoming.employeeCode.ifBlank {
                    incoming.staffUniqueId.ifBlank {
                        "${incoming.displayName.lowercase()}|${incoming.mobileNumber.filter { it.isDigit() }}"
                    }
                }
            }
            map[key] = incoming
        } else {
            val ex = map[existingKey]!!
            map[existingKey] = ex.copy(
                uid = ex.uid.ifBlank { incoming.uid },
                staffUniqueId = ex.staffUniqueId.ifBlank { incoming.staffUniqueId },
                employeeCode = ex.employeeCode.ifBlank { incoming.employeeCode },
                displayName = if (ex.displayName.length >= incoming.displayName.length) ex.displayName else incoming.displayName,
                designation = ex.designation.ifBlank { incoming.designation },
                mobileNumber = ex.mobileNumber.ifBlank { incoming.mobileNumber },
                email = ex.email.ifBlank { incoming.email },
                licenceNumber = ex.licenceNumber.ifBlank { incoming.licenceNumber },
                licenceExpiry = ex.licenceExpiry.ifBlank { incoming.licenceExpiry },
                subjectsSummary = ex.subjectsSummary.ifBlank { incoming.subjectsSummary },
                assignedClassDisplay = ex.assignedClassDisplay.ifBlank { incoming.assignedClassDisplay }
            )
        }
    }

    private fun extractLicenceInfo(remarks: String): Pair<String, String> {
        if (remarks.isBlank()) return "" to ""
        val dlRegex = Regex("""(?:DL|LICENCE|LICENSE|LIC)\s*[:#-]?\s*([A-Z0-9/-]{5,24})""", RegexOption.IGNORE_CASE)
        val expRegex = Regex("""(?:EXP|EXPIRY|VALID\s*TILL)\s*[:#-]?\s*([0-9./-]{6,12})""", RegexOption.IGNORE_CASE)
        val dl = dlRegex.find(remarks)?.groupValues?.getOrNull(1)?.trim().orEmpty()
        val exp = expRegex.find(remarks)?.groupValues?.getOrNull(1)?.trim().orEmpty()
        return dl to exp
    }
}
