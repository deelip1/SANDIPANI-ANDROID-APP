package com.example.util

import com.example.data.model.SchoolSettings
import com.example.data.model.StaffRole

/**
 * Granular Document RBAC operations enforced across UI & Firestore rules.
 */
enum class DocumentRbacAction(
    val key: String,
    val labelHi: String,
    val labelEn: String
) {
    VIEW("view", "देखें", "View"),
    UPLOAD("upload", "अपलोड", "Upload"),
    EDIT("edit", "संपादन", "Edit"),
    DELETE("delete", "हटाएं", "Delete"),
    DOWNLOAD("download", "डाउनलोड", "Download");

    companion object {
        fun fromKey(raw: String?): DocumentRbacAction? =
            entries.firstOrNull { it.key.equals(raw?.trim(), ignoreCase = true) }
    }
}

/**
 * Complete Central Role Registry for the Document Access RBAC Matrix (all 14 school roles,
 * explicitly including Vice Principal, Wing In-charge, Class Teacher, Subject Teacher,
 * Office Staff/Clerk, Librarian, Lab Assistant, Parent, Student, Driver, Conductor).
 */
enum class DocumentRbacRole(
    val key: String,
    val labelHi: String,
    val labelEn: String,
    val mappedStaffRole: StaffRole,
    val lockedFullAccess: Boolean = false
) {
    SUPER_ADMIN("SUPER_ADMIN", "सुपर एडमिन / ओनर", "Super Admin / Owner", StaffRole.SUPER_ADMIN, lockedFullAccess = true),
    PRINCIPAL("PRINCIPAL", "प्राचार्य", "Principal", StaffRole.PRINCIPAL),
    VICE_PRINCIPAL("VICE_PRINCIPAL", "उप-प्राचार्य", "Vice Principal", StaffRole.VICE_PRINCIPAL),
    ADMIN("ADMIN", "एडमिन", "Admin", StaffRole.ADMIN),
    WING_INCHARGE("WING_INCHARGE", "विंग प्रभारी", "Wing In-charge", StaffRole.WING_INCHARGE),
    COUNSELOR("COUNSELOR", "परामर्शदाता / मेंटर", "School Counselor / Mentor", StaffRole.COUNSELOR),
    CLASS_TEACHER("CLASS_TEACHER", "कक्षा शिक्षक", "Class Teacher", StaffRole.TEACHER),
    SUBJECT_TEACHER("SUBJECT_TEACHER", "विषय शिक्षक", "Subject Teacher", StaffRole.TEACHER),
    OFFICE_STAFF("OFFICE_STAFF", "कार्यालय स्टाफ / लिपिक", "Office Staff / Clerk", StaffRole.COMPUTER_OPERATOR),
    LIBRARIAN("LIBRARIAN", "पुस्तकालयाध्यक्ष", "Librarian", StaffRole.STAFF),
    LAB_ASSISTANT("LAB_ASSISTANT", "प्रयोगशाला सहायक", "Lab Assistant", StaffRole.STAFF),
    PARENT("PARENT", "अभिभावक", "Parent", StaffRole.PARENT),
    STUDENT("STUDENT", "विद्यार्थी", "Student", StaffRole.STUDENT),
    DRIVER("DRIVER", "चालक", "Driver", StaffRole.DRIVER),
    CONDUCTOR("CONDUCTOR", "परिचालक", "Conductor", StaffRole.CONDUCTOR);

    companion object {
        fun fromKey(raw: String?): DocumentRbacRole? {
            val norm = raw?.trim()?.uppercase()?.replace('-', '_')?.replace(' ', '_') ?: return null
            return entries.firstOrNull { it.key == norm } ?: when (norm) {
                "TEACHER" -> CLASS_TEACHER
                "COMPUTER_OPERATOR", "CLERK" -> OFFICE_STAFF
                "STAFF" -> OFFICE_STAFF
                else -> null
            }
        }

        fun resolveForStaff(
            role: StaffRole,
            isClassTeacher: Boolean = false,
            designation: String = ""
        ): DocumentRbacRole {
            val desig = designation.trim().lowercase()
            return when (role) {
                StaffRole.SUPER_ADMIN -> SUPER_ADMIN
                StaffRole.PRINCIPAL -> PRINCIPAL
                StaffRole.VICE_PRINCIPAL -> VICE_PRINCIPAL
                StaffRole.ADMIN -> ADMIN
                StaffRole.WING_INCHARGE -> WING_INCHARGE
                StaffRole.COUNSELOR -> COUNSELOR
                StaffRole.CLASS_TEACHER -> CLASS_TEACHER
                StaffRole.TEACHER -> if (isClassTeacher) CLASS_TEACHER else SUBJECT_TEACHER
                StaffRole.COMPUTER_OPERATOR -> OFFICE_STAFF
                StaffRole.STAFF, StaffRole.REPORT_VIEWER -> when {
                    desig.contains("librarian") || desig.contains("पुस्तकालय") -> LIBRARIAN
                    desig.contains("lab") || desig.contains("प्रयोगशाला") -> LAB_ASSISTANT
                    else -> OFFICE_STAFF
                }
                StaffRole.PARENT -> PARENT
                StaffRole.STUDENT -> STUDENT
                StaffRole.DRIVER -> DRIVER
                StaffRole.CONDUCTOR, StaffRole.BUS_STAFF, StaffRole.BUS_INCHARGE -> CONDUCTOR
            }
        }
    }
}

data class RoleDocumentAccessRights(
    val canView: Boolean,
    val canUpload: Boolean,
    val canEdit: Boolean,
    val canDelete: Boolean,
    val canDownload: Boolean
) {
    fun toActionMap(): Map<String, Boolean> = mapOf(
        DocumentRbacAction.VIEW.key to canView,
        DocumentRbacAction.UPLOAD.key to canUpload,
        DocumentRbacAction.EDIT.key to canEdit,
        DocumentRbacAction.DELETE.key to canDelete,
        DocumentRbacAction.DOWNLOAD.key to canDownload
    )
}

object DocumentRbacEngine {

    val ALL_ROLES: List<DocumentRbacRole> = DocumentRbacRole.entries

    fun defaultRightsFor(role: DocumentRbacRole, settings: SchoolSettings? = null): RoleDocumentAccessRights = when (role) {
        DocumentRbacRole.SUPER_ADMIN,
        DocumentRbacRole.PRINCIPAL,
        DocumentRbacRole.ADMIN -> RoleDocumentAccessRights(
            canView = true, canUpload = true, canEdit = true, canDelete = true, canDownload = true
        )
        DocumentRbacRole.VICE_PRINCIPAL -> RoleDocumentAccessRights(
            canView = true, canUpload = true, canEdit = true, canDelete = false, canDownload = true
        )
        DocumentRbacRole.WING_INCHARGE -> RoleDocumentAccessRights(
            canView = true, canUpload = true, canEdit = false, canDelete = false, canDownload = false
        )
        DocumentRbacRole.COUNSELOR -> RoleDocumentAccessRights(
            canView = true, canUpload = false, canEdit = false, canDelete = false, canDownload = true
        )
        DocumentRbacRole.CLASS_TEACHER -> RoleDocumentAccessRights(
            canView = settings?.teacherCanViewDocuments ?: true,
            canUpload = settings?.teacherCanUploadDocuments ?: true,
            canEdit = settings?.teacherCanUploadDocuments ?: true,
            canDelete = settings?.teacherCanDeleteDocuments ?: false,
            canDownload = settings?.teacherCanViewDocuments ?: true
        )
        DocumentRbacRole.SUBJECT_TEACHER -> RoleDocumentAccessRights(
            canView = settings?.teacherCanViewDocuments ?: true,
            canUpload = false,
            canEdit = false,
            canDelete = false,
            canDownload = false
        )
        DocumentRbacRole.OFFICE_STAFF -> RoleDocumentAccessRights(
            canView = settings?.staffCanViewDocuments ?: true,
            canUpload = settings?.staffCanUploadDocuments ?: true,
            canEdit = settings?.staffCanUploadDocuments ?: false,
            canDelete = settings?.staffCanDeleteDocuments ?: false,
            canDownload = settings?.staffCanViewDocuments ?: true
        )
        DocumentRbacRole.LIBRARIAN,
        DocumentRbacRole.LAB_ASSISTANT -> RoleDocumentAccessRights(
            canView = settings?.staffCanViewDocuments ?: false,
            canUpload = settings?.staffCanUploadDocuments ?: false,
            canEdit = false,
            canDelete = false,
            canDownload = false
        )
        DocumentRbacRole.PARENT,
        DocumentRbacRole.STUDENT -> RoleDocumentAccessRights(
            canView = settings?.studentCanViewDocuments ?: true,
            canUpload = settings?.studentCanUploadDocuments ?: false,
            canEdit = false,
            canDelete = settings?.studentCanDeleteDocuments ?: false,
            canDownload = settings?.studentCanViewDocuments ?: true
        )
        DocumentRbacRole.DRIVER,
        DocumentRbacRole.CONDUCTOR -> RoleDocumentAccessRights(
            canView = false, canUpload = false, canEdit = false, canDelete = false, canDownload = false
        )
    }

    /**
     * Hydrates the full 14-role Document Access RBAC Matrix from [settings], preserving all
     * Super Admin customizations and auto-filling sensible defaults for any missing roles.
     */
    fun hydrateMatrix(settings: SchoolSettings): Map<String, Map<String, Boolean>> {
        val persistedNormalized = linkedMapOf<String, Map<String, Boolean>>()
        settings.documentRbacMatrix.forEach { (rawRole, perms) ->
            DocumentRbacRole.fromKey(rawRole)?.let { canonical ->
                persistedNormalized[canonical.key] = perms
            }
        }

        return ALL_ROLES.associate { role ->
            if (role.lockedFullAccess) {
                role.key to DocumentRbacAction.entries.associate { it.key to true }
            } else {
                val defaults = defaultRightsFor(role, settings).toActionMap()
                val saved = persistedNormalized[role.key].orEmpty()
                role.key to DocumentRbacAction.entries.associate { action ->
                    action.key to (saved[action.key] ?: defaults[action.key] ?: false)
                }
            }
        }
    }

    fun resolveRightsForRole(
        settings: SchoolSettings,
        role: DocumentRbacRole
    ): RoleDocumentAccessRights {
        if (role.lockedFullAccess) {
            return RoleDocumentAccessRights(true, true, true, true, true)
        }
        val row = hydrateMatrix(settings)[role.key].orEmpty()
        return RoleDocumentAccessRights(
            canView = row[DocumentRbacAction.VIEW.key] == true,
            canUpload = row[DocumentRbacAction.UPLOAD.key] == true,
            canEdit = row[DocumentRbacAction.EDIT.key] == true,
            canDelete = row[DocumentRbacAction.DELETE.key] == true,
            canDownload = row[DocumentRbacAction.DOWNLOAD.key] == true
        )
    }

    /**
     * Applies the full 14-role [matrix] onto [settings] while keeping legacy boolean fields
     * synchronized for full backward compatibility with older rules and clients.
     */
    fun applyMatrixToSettings(
        settings: SchoolSettings,
        matrix: Map<String, Map<String, Boolean>>
    ): SchoolSettings {
        val clean = ALL_ROLES.associate { role ->
            if (role.lockedFullAccess) {
                role.key to DocumentRbacAction.entries.associate { it.key to true }
            } else {
                val row = matrix[role.key].orEmpty()
                val view = row[DocumentRbacAction.VIEW.key] == true
                role.key to mapOf(
                    DocumentRbacAction.VIEW.key to view,
                    DocumentRbacAction.UPLOAD.key to (view && row[DocumentRbacAction.UPLOAD.key] == true),
                    DocumentRbacAction.EDIT.key to (view && row[DocumentRbacAction.EDIT.key] == true),
                    DocumentRbacAction.DELETE.key to (view && row[DocumentRbacAction.DELETE.key] == true),
                    DocumentRbacAction.DOWNLOAD.key to (view && row[DocumentRbacAction.DOWNLOAD.key] == true)
                )
            }
        }

        val ct = clean[DocumentRbacRole.CLASS_TEACHER.key].orEmpty()
        val st = clean[DocumentRbacRole.SUBJECT_TEACHER.key].orEmpty()
        val stu = clean[DocumentRbacRole.STUDENT.key].orEmpty()
        val par = clean[DocumentRbacRole.PARENT.key].orEmpty()
        val off = clean[DocumentRbacRole.OFFICE_STAFF.key].orEmpty()

        val teacherView = ct["view"] == true || st["view"] == true
        val teacherUpload = ct["upload"] == true || st["upload"] == true
        val teacherDelete = ct["delete"] == true || st["delete"] == true
        val studentView = stu["view"] == true || par["view"] == true
        val studentUpload = stu["upload"] == true || par["upload"] == true
        val studentDelete = stu["delete"] == true || par["delete"] == true
        val staffView = off["view"] == true
        val staffUpload = off["upload"] == true
        val staffDelete = off["delete"] == true

        return settings.copy(
            documentRbacMatrix = clean,
            teacherCanViewDocuments = teacherView,
            teacherCanUploadDocuments = teacherUpload,
            teacherCanUploadPhotoDocs = teacherUpload,
            teacherCanDeleteDocuments = teacherDelete,
            studentCanViewDocuments = studentView,
            studentCanUploadDocuments = studentUpload,
            studentCanDeleteDocuments = studentDelete,
            staffCanViewDocuments = staffView,
            staffCanUploadDocuments = staffUpload,
            staffCanDeleteDocuments = staffDelete
        )
    }
}
