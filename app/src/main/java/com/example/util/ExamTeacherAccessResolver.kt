package com.example.util

import com.example.data.model.AcademicDataScopeOverride
import com.example.data.model.AppModuleKey
import com.example.data.model.ClassTeacherAssignment
import com.example.data.model.EffectivePermissions
import com.example.data.model.ModuleActionKey
import com.example.data.model.MpbseStreamGroup
import com.example.data.model.MpbseSubjectCatalog
import com.example.data.model.SchoolSettings
import com.example.data.model.StaffProfile
import com.example.data.model.StaffRole
import com.example.data.model.Student
import com.example.data.model.StudentStreamAssignment
import com.example.data.model.TeacherSubjectMapping
import com.example.data.model.UserPermissionOverrideDoc
import java.util.Locale

/**
 * Normalized deduplicated (Class, Section, Subject, Stream) allocation derived from TeacherSubjectMapping.
 */
data class TeacherExamAllocation(
    val className: String,
    val section: String,
    val subjectName: String,
    val canonicalSubjectKey: String,
    val streamCode: String = "",
    val applicableStreamCodes: Set<String> = emptySet(),
    val sourceMappingId: String = ""
) {
    val classSectionKey: ClassSectionKey get() = ClassSectionKey(className, section)
}

/**
 * Grouped Class + Subject (+ Optional Stream for 11-12) selector option with its assigned sections.
 */
data class ExamClassSubjectGroup(
    val className: String,
    val subjectName: String,
    val canonicalSubjectKey: String,
    val streamCode: String = "",
    val sections: List<String>,
    val isAssignedViaMapping: Boolean = true
) {
    val groupId: String
        get() = "${className.trim()}|${canonicalSubjectKey.trim()}|${streamCode.trim()}"

    val supportsCombinedAllSections: Boolean
        get() = sections.size >= 2

    val displayTitle: String
        get() = buildString {
            append("कक्षा $className • $subjectName")
            if (streamCode.isNotBlank() && streamCode != MpbseStreamGroup.HIGH_SCHOOL_GENERAL.code) {
                val streamLabel = MpbseStreamGroup.entries.firstOrNull {
                    it.code.equals(streamCode, ignoreCase = true)
                }?.englishLabel ?: streamCode
                append(" ($streamLabel)")
            }
        }
}

/**
 * Full resolved permission + multi-section academic scope for a single exam/assessment module.
 */
data class ResolvedExamAccess(
    val module: AppModuleKey,
    val effectiveRole: StaffRole,
    val dataScope: AcademicDataScopeOverride,
    val hasSchoolWideAccess: Boolean,
    val canView: Boolean,
    val canCreate: Boolean,
    val canEdit: Boolean,
    val canDelete: Boolean,
    val canExport: Boolean,
    val canManage: Boolean,
    val allocations: List<TeacherExamAllocation>,
    val homeroomSections: Set<ClassSectionKey>,
    val teacherClassAccessScope: TeacherClassAccessScope
) {
    val hasZeroAllocationsForRestrictedTeacher: Boolean
        get() = !hasSchoolWideAccess && allocations.isEmpty() && homeroomSections.isEmpty()

    val hasZeroSubjectAllocationsOnly: Boolean
        get() = !hasSchoolWideAccess && allocations.isEmpty()

    val allowedClassNames: List<String>
        get() = allocations.map { it.className }
            .distinct()
            .sortedWith(compareBy({ it.filter { ch -> ch.isDigit() }.toIntOrNull() ?: 99 }, { it }))

    fun isHomeroomClassTeacher(className: String, section: String): Boolean {
        if (hasSchoolWideAccess) return true
        val target = ClassSectionKey(className, section)
        return homeroomSections.any { it == target } || teacherClassAccessScope.isClassTeacherFor(className, section)
    }

    fun sectionsForClass(className: String): List<String> {
        if (hasSchoolWideAccess) return emptyList()
        val fromMappings = allocations
            .filter { it.className.equals(className.trim(), ignoreCase = true) }
            .map { it.section }
        val fromHomeroom = homeroomSections
            .filter { it.normalizedClass.equals(className.trim(), ignoreCase = true) }
            .map { it.normalizedSection }
        return (fromMappings + fromHomeroom).distinct().sorted()
    }

    fun sectionsForClassAndSubject(
        className: String,
        subjectName: String,
        streamCode: String = ""
    ): List<String> {
        if (hasSchoolWideAccess) return emptyList()
        val cleanClass = className.trim()
        val cleanStream = streamCode.trim()
        return allocations
            .filter { alloc ->
                alloc.className.equals(cleanClass, ignoreCase = true) &&
                    ExamTeacherAccessResolver.subjectsMatch(alloc.subjectName, subjectName) &&
                    (cleanStream.isBlank() ||
                        alloc.streamCode.isBlank() ||
                        alloc.streamCode.equals(cleanStream, ignoreCase = true) ||
                        alloc.applicableStreamCodes.any { it.equals(cleanStream, ignoreCase = true) })
            }
            .map { it.section }
            .distinct()
            .sorted()
    }

    fun subjectsForClass(className: String, includeHomeroomSubjects: List<String> = emptyList()): List<String> {
        val cleanClass = className.trim()
        val mapped = allocations
            .filter { it.className.equals(cleanClass, ignoreCase = true) }
            .map { it.subjectName }
            .distinct()
        return mapped.ifEmpty {
            if (isHomeroomClassTeacher(cleanClass, "A")) includeHomeroomSubjects else emptyList()
        }
    }

    fun canViewEntry(
        className: String,
        section: String,
        subjectName: String = "",
        streamCode: String = ""
    ): Boolean {
        if (!canView) return false
        if (hasSchoolWideAccess) return true
        val sec = section.trim().ifBlank { "A" }
        val cls = className.trim()
        if (sec.equals("ALL", ignoreCase = true)) {
            val teachesAnyInClass = allocations.any {
                it.className.equals(cls, ignoreCase = true) &&
                    (subjectName.isBlank() || ExamTeacherAccessResolver.subjectsMatch(it.subjectName, subjectName))
            }
            return teachesAnyInClass || homeroomSections.any { it.normalizedClass.equals(cls, ignoreCase = true) }
        }
        val mappedMatch = allocations.any { alloc ->
            alloc.className.equals(cls, ignoreCase = true) &&
                alloc.section.equals(sec, ignoreCase = true) &&
                (subjectName.isBlank() || ExamTeacherAccessResolver.subjectsMatch(alloc.subjectName, subjectName)) &&
                (streamCode.isBlank() ||
                    alloc.streamCode.isBlank() ||
                    alloc.streamCode.equals(streamCode, ignoreCase = true) ||
                    alloc.applicableStreamCodes.any { it.equals(streamCode, ignoreCase = true) })
        }
        return mappedMatch || isHomeroomClassTeacher(cls, sec)
    }

    fun canEditMarksOrSetup(
        className: String,
        section: String,
        subjectName: String,
        streamCode: String = ""
    ): Boolean {
        if (!canEdit && !canCreate && !canManage) return false
        if (hasSchoolWideAccess) return true
        val cls = className.trim()
        val sec = section.trim().ifBlank { "A" }
        if (sec.equals("ALL", ignoreCase = true)) {
            return allocations.any {
                it.className.equals(cls, ignoreCase = true) &&
                    (subjectName.isBlank() || ExamTeacherAccessResolver.subjectsMatch(it.subjectName, subjectName))
            }
        }
        return allocations.any { alloc ->
            alloc.className.equals(cls, ignoreCase = true) &&
                alloc.section.equals(sec, ignoreCase = true) &&
                (subjectName.isBlank() || ExamTeacherAccessResolver.subjectsMatch(alloc.subjectName, subjectName)) &&
                (streamCode.isBlank() ||
                    alloc.streamCode.isBlank() ||
                    alloc.streamCode.equals(streamCode, ignoreCase = true) ||
                    alloc.applicableStreamCodes.any { it.equals(streamCode, ignoreCase = true) })
        }
    }

    fun buildGroupedClassSubjects(
        defaultSubjectsByClass: Map<String, List<String>> = emptyMap(),
        availableAllClasses: List<String> = emptyList(),
        availableSections: List<String> = emptyList()
    ): List<ExamClassSubjectGroup> {
        if (hasSchoolWideAccess) {
            val out = mutableListOf<ExamClassSubjectGroup>()
            availableAllClasses.forEach { cls ->
                val subs = defaultSubjectsByClass[cls].orEmpty()
                subs.forEach { sub ->
                    val canon = ExamTeacherAccessResolver.canonicalSubjectKey(sub)
                    out += ExamClassSubjectGroup(
                        className = cls,
                        subjectName = sub,
                        canonicalSubjectKey = canon,
                        streamCode = "",
                        sections = availableSections.distinct().sorted(),
                        isAssignedViaMapping = false
                    )
                }
            }
            return out
        }

        val grouped = LinkedHashMap<String, MutableList<TeacherExamAllocation>>()
        allocations.forEach { alloc ->
            val key = "${alloc.className.trim()}|${alloc.canonicalSubjectKey.lowercase(Locale.ROOT)}|${alloc.streamCode.trim()}"
            grouped.getOrPut(key) { mutableListOf() }.add(alloc)
        }
        return grouped.values.map { list ->
            val first = list.first()
            ExamClassSubjectGroup(
                className = first.className,
                subjectName = first.subjectName,
                canonicalSubjectKey = first.canonicalSubjectKey,
                streamCode = first.streamCode,
                sections = list.map { it.section }.distinct().sorted(),
                isAssignedViaMapping = true
            )
        }.sortedWith(
            compareBy<ExamClassSubjectGroup>(
                { it.className.filter { ch -> ch.isDigit() }.toIntOrNull() ?: 99 },
                { it.className },
                { it.subjectName.lowercase(Locale.ROOT) },
                { it.streamCode }
            )
        )
    }
}

/**
 * Unified permission + multi-section teacher allocation resolver across Pratibha Parv and ALL Exam modules.
 * Sources strictly from deduplicated Teacher-Class-Subject Allocations (never double-counting timetable periods),
 * honors Per-User Permission Overrides (ALL_CLASSES_SUBJECTS / module ALLOW-DENY), and enforces Classes 11-12 stream matching.
 */
object ExamTeacherAccessResolver {

    fun resolve(
        module: AppModuleKey,
        effectiveRole: StaffRole,
        permissions: EffectivePermissions,
        settings: SchoolSettings,
        identity: TeacherIdentitySnapshot,
        teacherSubjectMappings: List<TeacherSubjectMapping>,
        classTeacherAssignments: List<ClassTeacherAssignment> = emptyList(),
        teacherClassAccessScope: TeacherClassAccessScope = TeacherClassAccessScope.UNRESTRICTED,
        ownOverride: UserPermissionOverrideDoc? = null,
        staffProfile: StaffProfile? = null,
        resolvedAcademicDataScope: AcademicDataScopeOverride? = null,
        allowedClassesFilter: Set<String>? = null
    ): ResolvedExamAccess {
        val isSuperAdminOwner = ModulePermissionResolver.isProtectedSuperAdmin(
            role = effectiveRole,
            email = identity.email,
            uid = identity.authUid,
            ownerId = settings.ownerId
        ) || permissions.isSuperAdminOwner

        val dataScope = resolvedAcademicDataScope ?: ModulePermissionResolver.resolveAcademicDataScope(
            role = effectiveRole,
            overrideDoc = ownOverride,
            userEmail = identity.email
        )

        val canView = isSuperAdminOwner || ModulePermissionResolver.resolveAction(
            module = module,
            action = ModuleActionKey.VIEW,
            role = effectiveRole,
            settings = settings,
            overrideDoc = ownOverride,
            staffProfile = staffProfile,
            userUid = identity.authUid,
            userEmail = identity.email
        )
        val canCreate = isSuperAdminOwner || ModulePermissionResolver.resolveAction(
            module = module,
            action = ModuleActionKey.CREATE,
            role = effectiveRole,
            settings = settings,
            overrideDoc = ownOverride,
            staffProfile = staffProfile,
            userUid = identity.authUid,
            userEmail = identity.email
        )
        val canEdit = isSuperAdminOwner || ModulePermissionResolver.resolveAction(
            module = module,
            action = ModuleActionKey.EDIT,
            role = effectiveRole,
            settings = settings,
            overrideDoc = ownOverride,
            staffProfile = staffProfile,
            userUid = identity.authUid,
            userEmail = identity.email
        )
        val canDelete = isSuperAdminOwner || ModulePermissionResolver.resolveAction(
            module = module,
            action = ModuleActionKey.DELETE,
            role = effectiveRole,
            settings = settings,
            overrideDoc = ownOverride,
            staffProfile = staffProfile,
            userUid = identity.authUid,
            userEmail = identity.email
        )
        val canExport = isSuperAdminOwner || ModulePermissionResolver.resolveAction(
            module = module,
            action = ModuleActionKey.EXPORT,
            role = effectiveRole,
            settings = settings,
            overrideDoc = ownOverride,
            staffProfile = staffProfile,
            userUid = identity.authUid,
            userEmail = identity.email
        )
        val canManage = isSuperAdminOwner || ModulePermissionResolver.resolveAction(
            module = module,
            action = ModuleActionKey.MANAGE,
            role = effectiveRole,
            settings = settings,
            overrideDoc = ownOverride,
            staffProfile = staffProfile,
            userUid = identity.authUid,
            userEmail = identity.email
        )

        val isRoleAdmin = isSuperAdminOwner ||
            effectiveRole in setOf(StaffRole.SUPER_ADMIN, StaffRole.ADMIN, StaffRole.PRINCIPAL, StaffRole.VICE_PRINCIPAL) ||
            permissions.actingAsPrincipal

        val hasSchoolWideAccess = isRoleAdmin ||
            dataScope == AcademicDataScopeOverride.ALL_CLASSES_SUBJECTS

        val homeroomSet = LinkedHashSet<ClassSectionKey>()
        classTeacherAssignments
            .filter { it.active && identity.matches(it.teacherUserId, it.teacherAuthUid, it.teacherEmail) }
            .forEach { homeroomSet.add(ClassSectionKey(it.className, it.section)) }
        teacherClassAccessScope.classTeacherClasses.forEach { homeroomSet.add(it) }
        if (identity.fallbackAssignedClass.isNotBlank()) {
            homeroomSet.add(
                ClassSectionKey(
                    identity.fallbackAssignedClass,
                    identity.fallbackAssignedSection.ifBlank { "A" }
                )
            )
        }

        val dedupedAllocations = deduplicateTeacherAllocations(
            identity = identity,
            mappings = teacherSubjectMappings,
            allowedClassesFilter = allowedClassesFilter
        )

        return ResolvedExamAccess(
            module = module,
            effectiveRole = effectiveRole,
            dataScope = dataScope,
            hasSchoolWideAccess = hasSchoolWideAccess,
            canView = canView,
            canCreate = canCreate,
            canEdit = canEdit,
            canDelete = canDelete,
            canExport = canExport,
            canManage = canManage,
            allocations = dedupedAllocations,
            homeroomSections = homeroomSet,
            teacherClassAccessScope = teacherClassAccessScope
        )
    }

    /**
     * Deduplicates active Teacher-Class-Subject Mapping records by (Class, Section, CanonicalSubject, Stream)
     * so multiple weekly timetable periods NEVER inflate counts or create duplicate pills.
     */
    fun deduplicateTeacherAllocations(
        identity: TeacherIdentitySnapshot,
        mappings: List<TeacherSubjectMapping>,
        allowedClassesFilter: Set<String>? = null
    ): List<TeacherExamAllocation> {
        val seen = LinkedHashMap<String, TeacherExamAllocation>()
        mappings.asSequence()
            .filter { it.active && it.className.isNotBlank() && it.subjectName.isNotBlank() }
            .filter { identity.matches(it.teacherUserId, it.teacherAuthUid, it.teacherEmail) }
            .forEach { mapping ->
                val cleanClass = mapping.className.trim()
                if (allowedClassesFilter != null && cleanClass !in allowedClassesFilter) return@forEach
                val cleanSection = mapping.section.trim().ifBlank { "A" }.uppercase(Locale.ROOT)
                val cleanSubject = mapping.subjectName.trim()
                val canonKey = canonicalSubjectKey(cleanSubject)
                val bp = MpbseSubjectCatalog.findBlueprint(cleanSubject, cleanClass)
                val applicableStreams = if (cleanClass in setOf("11", "12")) {
                    bp?.streamCodes.orEmpty()
                } else {
                    emptySet()
                }
                val primaryStream = if (applicableStreams.size == 1) applicableStreams.first() else ""
                val dedupeKey = "${cleanClass.lowercase(Locale.ROOT)}|$cleanSection|${canonKey.lowercase(Locale.ROOT)}|$primaryStream"
                if (dedupeKey !in seen) {
                    seen[dedupeKey] = TeacherExamAllocation(
                        className = cleanClass,
                        section = cleanSection,
                        subjectName = cleanSubject,
                        canonicalSubjectKey = canonKey,
                        streamCode = primaryStream,
                        applicableStreamCodes = applicableStreams,
                        sourceMappingId = mapping.id
                    )
                }
            }
        return seen.values.sortedWith(
            compareBy<TeacherExamAllocation>(
                { it.className.filter { ch -> ch.isDigit() }.toIntOrNull() ?: 99 },
                { it.className },
                { it.subjectName.lowercase(Locale.ROOT) },
                { it.section }
            )
        )
    }

    /**
     * Strictly matches Class 11–12 student/section stream assignments when loading rosters and saving marks.
     * For Classes 1–10 (or when streamCode is blank / HIGH_SCHOOL_GENERAL), returns the class-section roster normally.
     */
    fun filterRosterWithStream(
        students: List<Student>,
        className: String,
        section: String,
        streamCode: String = "",
        studentStreams: List<StudentStreamAssignment> = emptyList(),
        academicSession: String = ""
    ): List<Student> {
        val cleanClass = className.trim()
        val cleanSection = section.trim()
        val sectionRoster = students.filter { stu ->
            stu.className.trim().equals(cleanClass, ignoreCase = true) &&
                (cleanSection.equals("ALL", ignoreCase = true) ||
                    cleanSection.isBlank() ||
                    stu.section.trim().ifBlank { "A" }.equals(cleanSection, ignoreCase = true))
        }

        val cleanStream = streamCode.trim()
        val isHigherSecondary = cleanClass in setOf("11", "12")
        if (!isHigherSecondary || cleanStream.isBlank() || cleanStream.equals(MpbseStreamGroup.HIGH_SCHOOL_GENERAL.code, ignoreCase = true)) {
            return sectionRoster
        }

        val relevantStreamDocs = studentStreams.filter { doc ->
            doc.className.trim().equals(cleanClass, ignoreCase = true) &&
                (cleanSection.equals("ALL", ignoreCase = true) ||
                    cleanSection.isBlank() ||
                    doc.section.trim().ifBlank { "A" }.equals(cleanSection, ignoreCase = true)) &&
                (academicSession.isBlank() || doc.academicSession.isBlank() ||
                    doc.academicSession.trim().equals(academicSession.trim(), ignoreCase = true))
        }
        // Only enforce strict assignment filtering when stream assignments exist for this class/section;
        // once any student in this class-section has a stream assignment, strictly restrict to matching streamCode.
        if (relevantStreamDocs.isEmpty()) return sectionRoster

        val byStudentId = relevantStreamDocs.associateBy { it.studentId.trim() }
        return sectionRoster.filter { stu ->
            val assigned = byStudentId[stu.id.trim()] ?: return@filter false
            assigned.streamCode.trim().equals(cleanStream, ignoreCase = true)
        }
    }

    fun canonicalSubjectKey(raw: String): String {
        val s = raw.trim().lowercase(Locale.ROOT)
        if (s.isBlank()) return ""
        val mpbse = MpbseSubjectCatalog.findBlueprint(raw)
        if (mpbse != null && !mpbse.nameEn.equals("Hindi", ignoreCase = true) && !mpbse.nameEn.equals("English", ignoreCase = true)) {
            // Preserve exact elective identity for Higher Secondary (e.g. Applied Mathematics vs Mathematics)
            return mpbse.nameEn.lowercase(Locale.ROOT)
        }
        return when {
            s.contains("applied math") || s.contains("एप्लाइड") -> "applied mathematics"
            s.contains("hindi") || s.contains("हिन्द") || s.contains("हिंद") -> "hindi"
            s.contains("english") || s.contains("अंग्रे") -> "english"
            s.contains("sanskrit") || s.contains("संस्कृत") -> "sanskrit"
            s.contains("urdu") || s.contains("उर्दू") -> "urdu"
            s.contains("marathi") || s.contains("मराठी") -> "marathi"
            s.contains("math") || s.contains("गणित") -> "mathematics"
            s.contains("social") || s.contains("सामाजिक") -> "social science"
            s.contains("home science") || s.contains("गृह विज्ञान") -> "home science"
            s.contains("evs") || s.contains("environ") || s.contains("पर्यावरण") -> "evs"
            s.contains("physics") || s.contains("भौतिक") -> "physics"
            s.contains("chemistry") || s.contains("रसायन") -> "chemistry"
            s.contains("biology") || s.contains("जीव विज्ञान") -> "biology"
            s.contains("account") || s.contains("लेखाशास्त्र") -> "accountancy"
            s.contains("business") || s.contains("व्यवसाय") -> "business studies"
            s.contains("econom") || s.contains("अर्थशास्त्र") -> "economics"
            s.contains("history") || s.contains("इतिहास") -> "history"
            s.contains("politic") || s.contains("राजनीति") -> "political science"
            s.contains("geograph") || s.contains("भूगोल") -> "geography"
            s.contains("sociolog") || s.contains("समाजशास्त्र") -> "sociology"
            s.contains("psycholog") || s.contains("मनोविज्ञान") -> "psychology"
            s.contains("science") || s.contains("विज्ञान") -> "science"
            s.contains("computer") || s.contains("कंप्यूटर") || s.contains("informatics") -> "computer"
            s.contains("general") || s.contains("gk") || s.contains("सामान्य") -> "general knowledge"
            else -> s
        }
    }

    fun subjectsMatch(a: String, b: String): Boolean {
        val cleanA = a.trim()
        val cleanB = b.trim()
        if (cleanA.isBlank() || cleanB.isBlank()) return false
        if (cleanA.equals(cleanB, ignoreCase = true)) return true
        if (cleanA.contains(cleanB, ignoreCase = true) || cleanB.contains(cleanA, ignoreCase = true)) return true
        val keyA = canonicalSubjectKey(cleanA)
        val keyB = canonicalSubjectKey(cleanB)
        return keyA.isNotBlank() && keyA == keyB
    }
}
