package com.example.util

import android.content.Context
import android.net.Uri
import com.example.data.model.RegisteredUser
import com.example.data.model.StaffRole
import com.example.data.model.todayDdMmYyyyIst
import java.io.ByteArrayInputStream
import java.io.File
import java.util.Locale

enum class StaffImportField(
    val hindiLabel: String,
    val englishLabel: String,
    val isRequired: Boolean = false
) {
    FULL_NAME("शिक्षक / स्टाफ का नाम", "Full Name", isRequired = true),
    USER_ID("यूनिक यूज़र ID", "Unique User ID"),
    ROLE("भूमिका / पद श्रेणी", "Role"),
    EMAIL("ईमेल आईडी", "Email ID"),
    MOBILE_NUMBER("मोबाइल नंबर", "Mobile Number"),
    DESIGNATION("पदनाम", "Designation"),
    ASSIGNED_CLASS("आवंटित कक्षा", "Assigned Class"),
    ASSIGNED_SECTION("सेक्शन", "Assigned Section"),
    BUS_ROUTE_NO("बस रूट नंबर", "Bus Route No"),
    INITIAL_PASSWORD("प्रारंभिक पासवर्ड", "Initial Password");

    val displayLabel: String
        get() = "$hindiLabel ($englishLabel)"
}

data class ImportedStaffCandidate(
    val rowIndex: Int,
    val userId: String,
    val fullName: String,
    val email: String,
    val mobileNumber: String,
    val role: StaffRole,
    val designation: String,
    val assignedClass: String,
    val assignedSection: String,
    val busRouteNo: String,
    val initialPassword: String,
    val isDuplicate: Boolean = false,
    val duplicateReason: String = ""
)

data class StaffRawSpreadsheetData(
    val fileName: String,
    val isExcel: Boolean,
    val headers: List<String>,
    val dataRows: List<List<String>>,
    val autoMapping: Map<Int, StaffImportField>
)

data class StaffImportParseResult(
    val candidates: List<ImportedStaffCandidate>,
    val skippedRowsCount: Int,
    val warnings: List<String>
)

data class BulkStaffImportOutcome(
    val importedCandidates: List<ImportedStaffCandidate>,
    val skippedDuplicatesCount: Int,
    val failedRows: List<String>
)

/**
 * Parses Excel (.xlsx), CSV, and copied spreadsheet text for Teacher & Staff bulk onboarding
 * with automatic header detection, Hindi/English role normalization, unique User ID generation,
 * duplicate detection against existing registered_users, and credential CSV export.
 */
object StaffImportHelper {

    fun readStaffSpreadsheetFromUri(context: Context, uri: Uri): Result<StaffRawSpreadsheetData> = runCatching {
        val raw = StudentImportHelper.readSpreadsheetFromUri(context, uri).getOrThrow()
        val combinedRows = if (raw.sheets.size > 1) {
            raw.sheets.flatMap { it.dataRows }
        } else {
            raw.dataRows
        }
        val headers = raw.headers
        StaffRawSpreadsheetData(
            fileName = raw.fileName,
            isExcel = raw.isExcel,
            headers = headers,
            dataRows = combinedRows,
            autoMapping = autoMapStaffHeaders(headers)
        )
    }

    fun parsePastedStaffText(rawText: String): Result<StaffRawSpreadsheetData> = runCatching {
        val trimmed = rawText.trim()
        require(trimmed.isNotBlank()) { "कृपया Excel या CSV डेटा पेस्ट करें।" }
        val lines = trimmed.lines().filter { it.isNotBlank() }
        val delimiter = when {
            lines.first().contains('\t') -> '\t'
            lines.first().contains(',') -> ','
            else -> ','
        }
        val rows = if (delimiter == ',') {
            StudentImportHelper.readSpreadsheetFromStream(
                fileName = "pasted_staff.csv",
                isExcel = false,
                inputStream = ByteArrayInputStream(trimmed.toByteArray(Charsets.UTF_8))
            ).getOrThrow().let { listOf(it.headers) + it.dataRows }
        } else {
            lines.map { line -> line.split('\t').map { it.trim() } }
        }
        require(rows.size >= 2) { "हेडर के नीचे कम से कम 1 शिक्षक/स्टाफ पंक्ति आवश्यक है।" }
        val headers = rows.first().mapIndexed { idx, h -> h.ifBlank { "Column ${idx + 1}" } }
        val dataRows = rows.drop(1).filter { row -> row.any { it.isNotBlank() } }
        StaffRawSpreadsheetData(
            fileName = "Pasted_Staff_Data.csv",
            isExcel = false,
            headers = headers,
            dataRows = dataRows,
            autoMapping = autoMapStaffHeaders(headers)
        )
    }

    fun autoMapStaffHeaders(headers: List<String>): Map<Int, StaffImportField> {
        val result = linkedMapOf<Int, StaffImportField>()
        val usedFields = mutableSetOf<StaffImportField>()

        headers.forEachIndexed { idx, header ->
            val norm = header.trim().lowercase(Locale.ROOT).replace(Regex("[^a-z0-9\\u0900-\\u097F]+"), " ")
            val matched: StaffImportField? = when {
                norm.contains("password") || norm.contains("pass") || norm.contains("पासवर्ड") -> StaffImportField.INITIAL_PASSWORD
                norm.contains("user id") || norm.contains("userid") || norm.contains("emp id") ||
                    norm.contains("employee id") || norm.contains("staff id") || norm.contains("teacher id") ||
                    norm.contains("unique id") || norm.contains("कोड") -> StaffImportField.USER_ID
                norm.contains("email") || norm.contains("mail") || norm.contains("ईमेल") -> StaffImportField.EMAIL
                norm.contains("mobile") || norm.contains("phone") || norm.contains("contact") ||
                    norm.contains("मोबाइल") || norm.contains("फ़ोन") -> StaffImportField.MOBILE_NUMBER
                norm.contains("designation") || norm.contains("post") || norm.contains("पदनाम") -> StaffImportField.DESIGNATION
                norm.contains("role") || norm.contains("category") || norm.contains("type") || norm.contains("भूमिका") -> StaffImportField.ROLE
                norm.contains("class") || norm.contains("grade") || norm.contains("कक्षा") -> StaffImportField.ASSIGNED_CLASS
                norm.contains("section") || norm.contains("sec") || norm.contains("सेक्शन") -> StaffImportField.ASSIGNED_SECTION
                norm.contains("bus") || norm.contains("route") || norm.contains("बस") -> StaffImportField.BUS_ROUTE_NO
                norm.contains("name") || norm.contains("teacher") || norm.contains("staff") ||
                    norm.contains("नाम") || norm.contains("शिक्षक") -> StaffImportField.FULL_NAME
                else -> null
            }
            if (matched != null && matched !in usedFields) {
                result[idx] = matched
                usedFields.add(matched)
            }
        }
        return result
    }

    fun parseRole(raw: String, fallbackRole: StaffRole = StaffRole.TEACHER): StaffRole {
        val n = raw.trim().lowercase(Locale.ROOT)
        if (n.isBlank()) return fallbackRole
        return when {
            n.contains("principal") || n.contains("प्राचार्य") || n.contains("headmaster") || n.contains("hm") -> StaffRole.PRINCIPAL
            n.contains("admin") || n.contains("एडमिन") || n.contains("coordinator") -> StaffRole.ADMIN
            n.contains("bus staff") || n.contains("bus_staff") || n.contains("बस स्टाफ") -> StaffRole.BUS_STAFF
            n.contains("bus in") || n.contains("transport") || n.contains("बस प्रभारी") -> StaffRole.BUS_INCHARGE
            n.contains("driver") || n.contains("चालक") -> StaffRole.DRIVER
            n.contains("conductor") || n.contains("परिचालक") || n.contains("helper") -> StaffRole.CONDUCTOR
            n.contains("teacher") || n.contains("शिक्षक") || n.contains("faculty") ||
                n.contains("lecturer") || n.contains("prt") || n.contains("tgt") || n.contains("pgt") -> StaffRole.TEACHER
            else -> fallbackRole
        }
    }

    fun buildStaffCandidates(
        raw: StaffRawSpreadsheetData,
        columnMapping: Map<Int, StaffImportField>,
        existingUsers: List<RegisteredUser>,
        defaultRole: StaffRole = StaffRole.TEACHER,
        defaultPassword: String = "Sandipani@2026"
    ): StaffImportParseResult {
        val fieldToCol = columnMapping.entries.associate { (col, field) -> field to col }
        val existingIds = existingUsers.map { it.userId.trim().uppercase(Locale.ROOT) }.toMutableSet()
        val existingEmails = existingUsers
            .map { it.email.trim().lowercase(Locale.ROOT) }
            .filter { it.isNotBlank() }
            .toMutableSet()

        val prefixCounters = mutableMapOf<String, Int>()
        val candidates = mutableListOf<ImportedStaffCandidate>()
        val warnings = mutableListOf<String>()
        var skipped = 0

        fun nextUniqueId(role: StaffRole): String {
            val prefix = when (role) {
                StaffRole.PRINCIPAL -> "PRN"
                StaffRole.ADMIN -> "ADM"
                StaffRole.CLASS_TEACHER -> "CTR"
                StaffRole.TEACHER -> "TCH"
                StaffRole.BUS_STAFF -> "BST"
                StaffRole.BUS_INCHARGE -> "BUS"
                StaffRole.DRIVER -> "DRV"
                StaffRole.CONDUCTOR -> "CND"
                else -> "STF"
            }
            var seq = prefixCounters[prefix] ?: (1001 + existingUsers.size)
            var candidateId = "$prefix-$seq"
            while (candidateId in existingIds) {
                seq++
                candidateId = "$prefix-$seq"
            }
            prefixCounters[prefix] = seq + 1
            return candidateId
        }

        val cleanFallbackPw = defaultPassword.trim().ifBlank { "Sandipani@2026" }

        raw.dataRows.forEachIndexed { idx, row ->
            fun cell(field: StaffImportField): String {
                val col = fieldToCol[field] ?: return ""
                return row.getOrNull(col)?.trim().orEmpty()
            }

            val fullName = cell(StaffImportField.FULL_NAME)
            if (fullName.isBlank()) {
                skipped++
                warnings.add("Row ${idx + 2}: नाम खाली है, पंक्ति छोड़ी गई।")
                return@forEachIndexed
            }

            val roleRaw = cell(StaffImportField.ROLE)
            val designationRaw = cell(StaffImportField.DESIGNATION)
            val role = parseRole(roleRaw.ifBlank { designationRaw }, fallbackRole = defaultRole)
            val email = cell(StaffImportField.EMAIL).lowercase(Locale.ROOT)
            val mobile = cell(StaffImportField.MOBILE_NUMBER).replace(Regex("[^0-9+]"), "").take(15)
            val rawUserId = cell(StaffImportField.USER_ID)
            val normalizedId = if (rawUserId.isNotBlank()) {
                PasswordSecurityHelper.normalizeUserId(rawUserId)
            } else {
                nextUniqueId(role)
            }

            val assignedClass = normalizeClassToken(cell(StaffImportField.ASSIGNED_CLASS))
            val assignedSection = cell(StaffImportField.ASSIGNED_SECTION).uppercase(Locale.ROOT).take(4)
            val busRoute = cell(StaffImportField.BUS_ROUTE_NO).take(30)
            val password = cell(StaffImportField.INITIAL_PASSWORD).ifBlank { cleanFallbackPw }

            if (email.isNotBlank() && (!email.contains("@") || !email.contains("."))) {
                warnings.add("Row ${idx + 2} ($fullName): अमान्य ईमेल '$email' हटाया गया।")
            }
            val safeEmail = if (email.contains("@") && email.contains(".")) email else ""

            var isDup = false
            var dupReason = ""
            if (normalizedId in existingIds) {
                isDup = true
                dupReason = "User ID '$normalizedId' पहले से मौजूद है"
            } else if (safeEmail.isNotBlank() && safeEmail in existingEmails) {
                isDup = true
                dupReason = "Email '$safeEmail' पहले से पंजीकृत है"
            }

            if (!isDup) {
                existingIds.add(normalizedId)
                if (safeEmail.isNotBlank()) existingEmails.add(safeEmail)
            }

            candidates.add(
                ImportedStaffCandidate(
                    rowIndex = idx,
                    userId = normalizedId,
                    fullName = fullName.take(120),
                    email = safeEmail,
                    mobileNumber = mobile,
                    role = role,
                    designation = designationRaw.ifBlank { role.hindiLabel }.take(80),
                    assignedClass = assignedClass,
                    assignedSection = assignedSection,
                    busRouteNo = busRoute,
                    initialPassword = password,
                    isDuplicate = isDup,
                    duplicateReason = dupReason
                )
            )
        }

        return StaffImportParseResult(
            candidates = candidates,
            skippedRowsCount = skipped,
            warnings = warnings.take(20)
        )
    }

    private fun normalizeClassToken(raw: String): String {
        val cleaned = raw.trim().replace(Regex("(?i)class|कक्षा|-"), "").trim()
        if (cleaned.isBlank()) return ""
        return when (cleaned.uppercase(Locale.ROOT)) {
            "I" -> "1"
            "II" -> "2"
            "III" -> "3"
            "IV" -> "4"
            "V" -> "5"
            "VI" -> "6"
            "VII" -> "7"
            "VIII" -> "8"
            "IX" -> "9"
            "X" -> "10"
            "XI" -> "11"
            "XII" -> "12"
            else -> cleaned.take(12)
        }
    }

    fun buildStaffTemplateCsv(): String {
        return buildString {
            append("\uFEFF")
            appendLine("Unique User ID,Full Name,Role,Email,Mobile Number,Designation,Assigned Class,Assigned Section,Bus Route No,Initial Password")
            appendLine("TCH-2001,Ramesh Sharma,Teacher,ramesh.sharma@gmail.com,9826011122,Class Teacher,5,A,,Sandipani@2026")
            appendLine("TCH-2002,Sunita Verma,Teacher,sunita.verma@gmail.com,9826022233,Subject Teacher (Maths),6,A,,Sandipani@2026")
            appendLine("DRV-2001,Mahesh Patel,Driver,mahesh.driver@gmail.com,9826033344,Bus Driver,,,Route 1,Sandipani@2026")
            appendLine("CND-2001,Suresh Yadav,Conductor,suresh.conductor@gmail.com,9826044455,Bus Conductor,,,Route 1,Sandipani@2026")
        }
    }

    fun exportImportedCredentialsCsv(
        context: Context,
        imported: List<ImportedStaffCandidate>
    ): Result<ExportedArtifact> = runCatching {
        val sb = StringBuilder("\uFEFF")
        sb.appendLine("User ID,Full Name,Role,Designation,Email,Mobile,Assigned Class,Section,Bus Route,Initial Password")
        for (c in imported) {
            val row = listOf(
                c.userId, c.fullName, c.role.name, c.designation, c.email,
                c.mobileNumber, c.assignedClass, c.assignedSection, c.busRouteNo, c.initialPassword
            ).joinToString(",") { value ->
                val clean = value.replace("\r", " ").replace("\n", " ")
                if (clean.contains(',') || clean.contains('"')) "\"${clean.replace("\"", "\"\"")}\"" else clean
            }
            sb.appendLine(row)
        }
        val fileName = "Imported_Staff_Credentials_${todayDdMmYyyyIst()}.csv"
        val outDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(outDir, fileName)
        file.writeText(sb.toString(), Charsets.UTF_8)
        ExportedArtifact(file = file, mimeType = "text/csv", displayName = fileName)
    }
}
