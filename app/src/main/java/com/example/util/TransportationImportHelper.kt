package com.example.util

import android.content.Context
import android.net.Uri
import com.example.data.model.BusRoute
import com.example.data.model.StaffCategory
import com.example.data.model.StaffRecord
import com.example.data.model.StaffRole
import com.example.data.model.StaffServiceStatus
import com.example.data.model.Student
import com.example.data.model.TransportMode
import java.io.ByteArrayInputStream
import java.util.Locale

enum class TransportImportDatasetType(
    val hindiLabel: String,
    val englishLabel: String,
    val shortBadge: String,
    val description: String,
    val fields: List<TransportImportField>
) {
    BUS_ROUTE_STAFF_MAPPING(
        hindiLabel = "बस–रूट–स्टाफ मैपिंग",
        englishLabel = "Bus–Route–Staff Mapping",
        shortBadge = "All-in-One",
        description = "एक ही शीट में बस नंबर, रूट, स्टॉप, चालक, कंडक्टर व प्रभारी शिक्षक मैप करें",
        fields = listOf(
            TransportImportField.ROUTE_NO,
            TransportImportField.ROUTE_NAME,
            TransportImportField.BUS_NUMBER,
            TransportImportField.BUS_ID,
            TransportImportField.DRIVER_ID,
            TransportImportField.DRIVER_NAME,
            TransportImportField.DRIVER_MOBILE,
            TransportImportField.CONDUCTOR_ID,
            TransportImportField.CONDUCTOR_NAME,
            TransportImportField.CONDUCTOR_MOBILE,
            TransportImportField.INCHARGE_NAME,
            TransportImportField.INCHARGE_MOBILE,
            TransportImportField.STOPS,
            TransportImportField.EFFECTIVE_FROM,
            TransportImportField.EFFECTIVE_TO,
            TransportImportField.ACTIVE_STATUS
        )
    ),
    BUS_MASTER(
        hindiLabel = "बस मास्टर",
        englishLabel = "Bus Master",
        shortBadge = "Buses",
        description = "बस ID, रजिस्ट्रेशन नंबर, क्षमता, फिटनेस, बीमा, परमिट व GPS विवरण",
        fields = listOf(
            TransportImportField.BUS_ID,
            TransportImportField.BUS_NUMBER,
            TransportImportField.BUS_NAME,
            TransportImportField.BUS_CAPACITY,
            TransportImportField.BUS_TYPE,
            TransportImportField.FITNESS_EXPIRY,
            TransportImportField.INSURANCE_EXPIRY,
            TransportImportField.PERMIT_EXPIRY,
            TransportImportField.GPS_TRACKING_ID,
            TransportImportField.ROUTE_NO,
            TransportImportField.ACTIVE_STATUS,
            TransportImportField.REMARKS
        )
    ),
    ROUTE_MASTER(
        hindiLabel = "रूट मास्टर",
        englishLabel = "Route Master",
        shortBadge = "Routes",
        description = "रूट ID, नाम, प्रारंभ/गंतव्य, स्टॉप क्रम, अनुमानित दूरी व यात्रा समय",
        fields = listOf(
            TransportImportField.ROUTE_NO,
            TransportImportField.ROUTE_NAME,
            TransportImportField.ROUTE_DESCRIPTION,
            TransportImportField.STARTING_POINT,
            TransportImportField.DESTINATION,
            TransportImportField.STOPS,
            TransportImportField.ESTIMATED_DISTANCE,
            TransportImportField.ESTIMATED_TRAVEL_TIME,
            TransportImportField.BUS_NUMBER,
            TransportImportField.ACTIVE_STATUS
        )
    ),
    BUS_STOP_MASTER(
        hindiLabel = "बस स्टॉप मास्टर",
        englishLabel = "Bus Stop Master",
        shortBadge = "Stops",
        description = "रूटवार स्टॉप क्रम, पता, पिकअप व ड्रॉप समय इम्पोर्ट करें",
        fields = listOf(
            TransportImportField.STOP_ID,
            TransportImportField.STOP_NAME,
            TransportImportField.STOP_ADDRESS,
            TransportImportField.ROUTE_NO,
            TransportImportField.STOP_SEQUENCE,
            TransportImportField.PICKUP_TIME,
            TransportImportField.DROP_TIME,
            TransportImportField.REMARKS
        )
    ),
    DRIVER_DETAILS(
        hindiLabel = "चालक विवरण",
        englishLabel = "Driver Details",
        shortBadge = "Drivers",
        description = "चालक ID, नाम, मोबाइल, लाइसेंस व आवंटित बस/रूट (स्टाफ + रूट सिंक)",
        fields = listOf(
            TransportImportField.DRIVER_ID,
            TransportImportField.DRIVER_NAME,
            TransportImportField.DRIVER_MOBILE,
            TransportImportField.ADDRESS,
            TransportImportField.LICENCE_NO,
            TransportImportField.LICENCE_EXPIRY,
            TransportImportField.BUS_NUMBER,
            TransportImportField.ROUTE_NO,
            TransportImportField.ACTIVE_STATUS
        )
    ),
    CONDUCTOR_DETAILS(
        hindiLabel = "कंडक्टर विवरण",
        englishLabel = "Conductor Details",
        shortBadge = "Conductors",
        description = "कंडक्टर ID, नाम, मोबाइल, पता व आवंटित बस/रूट (स्टाफ + रूट सिंक)",
        fields = listOf(
            TransportImportField.CONDUCTOR_ID,
            TransportImportField.CONDUCTOR_NAME,
            TransportImportField.CONDUCTOR_MOBILE,
            TransportImportField.ADDRESS,
            TransportImportField.BUS_NUMBER,
            TransportImportField.ROUTE_NO,
            TransportImportField.ACTIVE_STATUS
        )
    ),
    STUDENT_TRANSPORT_MAPPING(
        hindiLabel = "विद्यार्थी परिवहन मैपिंग",
        englishLabel = "Student Transport Mapping",
        shortBadge = "Students",
        description = "मौजूदा विद्यार्थियों को स्कॉलर क्र. या नाम+कक्षा द्वारा बस/रूट/स्टॉप आवंटित करें",
        fields = listOf(
            TransportImportField.SCHOLAR_NO,
            TransportImportField.STUDENT_NAME,
            TransportImportField.CLASS_NAME,
            TransportImportField.SECTION,
            TransportImportField.BUS_NUMBER,
            TransportImportField.ROUTE_NO,
            TransportImportField.STOP_NAME,
            TransportImportField.TRANSPORT_STATUS
        )
    )
}

enum class TransportImportField(
    val hindiLabel: String,
    val englishLabel: String,
    val isKeyHint: Boolean = false
) {
    BUS_ID("बस ID", "Bus ID"),
    BUS_NUMBER("बस रजिस्ट्रेशन / नंबर", "Bus Registration No", isKeyHint = true),
    BUS_NAME("बस का नाम", "Bus Name"),
    BUS_CAPACITY("बस क्षमता", "Bus Capacity"),
    BUS_TYPE("बस प्रकार", "Bus Type"),
    FITNESS_EXPIRY("फिटनेस समाप्ति", "Fitness Expiry"),
    INSURANCE_EXPIRY("बीमा समाप्ति", "Insurance Expiry"),
    PERMIT_EXPIRY("परमिट समाप्ति", "Permit Expiry"),
    GPS_TRACKING_ID("GPS / ट्रैकिंग ID", "GPS Tracking ID"),

    ROUTE_NO("रूट ID / क्रमांक", "Route ID / No", isKeyHint = true),
    ROUTE_NAME("रूट का नाम", "Route Name"),
    ROUTE_DESCRIPTION("रूट विवरण", "Route Description"),
    STARTING_POINT("प्रारंभिक स्थान", "Starting Point"),
    DESTINATION("गंतव्य स्थान", "Destination"),
    STOPS("स्टॉप / रूट क्रम", "Stops / Route Sequence"),
    ESTIMATED_DISTANCE("अनुमानित दूरी", "Estimated Distance"),
    ESTIMATED_TRAVEL_TIME("अनुमानित समय", "Estimated Travel Time"),

    STOP_ID("स्टॉप ID", "Stop ID"),
    STOP_NAME("स्टॉप का नाम", "Stop Name", isKeyHint = true),
    STOP_ADDRESS("स्टॉप पता / लोकेशन", "Stop Address"),
    STOP_SEQUENCE("स्टॉप क्रम संख्या", "Stop Sequence"),
    PICKUP_TIME("पिकअप समय", "Pickup Time"),
    DROP_TIME("ड्रॉप समय", "Drop Time"),

    DRIVER_ID("चालक ID", "Driver ID"),
    DRIVER_NAME("चालक का नाम", "Driver Name", isKeyHint = true),
    DRIVER_MOBILE("चालक मोबाइल", "Driver Mobile"),
    LICENCE_NO("ड्राइविंग लाइसेंस क्र.", "Driving Licence No"),
    LICENCE_EXPIRY("लाइसेंस समाप्ति तिथि", "Licence Expiry"),

    CONDUCTOR_ID("कंडक्टर ID", "Conductor ID"),
    CONDUCTOR_NAME("कंडक्टर का नाम", "Conductor Name", isKeyHint = true),
    CONDUCTOR_MOBILE("कंडक्टर मोबाइल", "Conductor Mobile"),

    INCHARGE_NAME("प्रभारी शिक्षक नाम", "In-Charge Teacher"),
    INCHARGE_MOBILE("प्रभारी शिक्षक मोबाइल", "In-Charge Mobile"),

    ADDRESS("पता", "Address"),
    EFFECTIVE_FROM("प्रभावी तिथि से", "Effective From"),
    EFFECTIVE_TO("प्रभावी तिथि तक", "Effective To"),
    ACTIVE_STATUS("सक्रिय / निष्क्रिय स्थिति", "Active Status"),
    REMARKS("टिप्पणी / रिमार्क्स", "Remarks"),

    SCHOLAR_NO("स्कॉलर / प्रवेश क्र.", "Scholar / Admission No", isKeyHint = true),
    STUDENT_NAME("विद्यार्थी का नाम", "Student Name"),
    CLASS_NAME("कक्षा", "Class"),
    SECTION("सेक्शन", "Section"),
    TRANSPORT_STATUS("परिवहन स्थिति", "Transport Status");

    val displayLabel: String get() = "$hindiLabel ($englishLabel)"
}

data class TransportRawSheet(
    val sheetName: String,
    val headers: List<String>,
    val dataRows: List<List<String>>
)

data class TransportRawSpreadsheet(
    val fileName: String,
    val isExcel: Boolean,
    val sheets: List<TransportRawSheet>
)

enum class TransportImportMode(val hindiLabel: String, val englishLabel: String) {
    ADD_AND_UPDATE_EXISTING("नए जोड़ें व मौजूदा अपडेट करें", "Add New & Update Existing"),
    ADD_NEW_ONLY("केवल नए रिकॉर्ड जोड़ें", "Add New Records Only")
}

data class TransportFieldDiff(
    val fieldLabel: String,
    val oldValue: String,
    val newValue: String
)

enum class TransportPreviewAction { CREATE, UPDATE, SKIP }

data class TransportPreviewRow(
    val rowNumber: Int,
    val title: String,
    val subtitle: String,
    val action: TransportPreviewAction,
    val note: String = "",
    val diffs: List<TransportFieldDiff> = emptyList()
)

data class StudentTransportAllocationPlan(
    val studentId: String,
    val studentName: String,
    val scholarNo: String,
    val classSection: String,
    val routeNo: String,
    val transportMode: TransportMode,
    val stopName: String
)

data class TransportImportPlan(
    val datasetType: TransportImportDatasetType,
    val importMode: TransportImportMode = TransportImportMode.ADD_AND_UPDATE_EXISTING,
    val routesToCreate: List<BusRoute> = emptyList(),
    val routesToUpdate: List<BusRoute> = emptyList(),
    val staffToUpsert: List<StaffRecord> = emptyList(),
    val studentAllocations: List<StudentTransportAllocationPlan> = emptyList(),
    val previewRows: List<TransportPreviewRow> = emptyList(),
    val warnings: List<String> = emptyList(),
    val skippedRowCount: Int = 0
) {
    val allRoutesToUpsert: List<BusRoute> get() = routesToCreate + routesToUpdate
    val existingUpdateCount: Int get() = routesToUpdate.size + studentAllocations.size
    val totalActionableCount: Int
        get() = routesToCreate.size + routesToUpdate.size + staffToUpsert.size + studentAllocations.size
}

/**
 * Pure-Kotlin Transportation Data Bulk Import Engine (Excel .xlsx / CSV / pasted text).
 * Reconciles Bus Master, Route Master, Bus Stop Master, Driver Details, Conductor Details,
 * Bus–Route–Staff Mapping, and Student–Bus–Route Allocation safely against existing Firestore records.
 */
object TransportationImportHelper {

    fun readSpreadsheetFromUri(context: Context, uri: Uri): Result<TransportRawSpreadsheet> = runCatching {
        val raw = StudentImportHelper.readSpreadsheetFromUri(context, uri).getOrThrow()
        val sheets = if (raw.sheets.isNotEmpty()) {
            raw.sheets.map { TransportRawSheet(it.sheetName, it.headers, it.dataRows) }
        } else {
            listOf(TransportRawSheet("Sheet1", raw.headers, raw.dataRows))
        }
        TransportRawSpreadsheet(
            fileName = raw.fileName,
            isExcel = raw.isExcel,
            sheets = sheets
        )
    }

    fun parsePastedText(rawText: String): Result<TransportRawSpreadsheet> = runCatching {
        val trimmed = rawText.trim()
        require(trimmed.isNotBlank()) { "कृपया Excel या CSV परिवहन डेटा पेस्ट करें।" }
        val lines = trimmed.lines().filter { it.isNotBlank() }
        val rows = if (lines.first().contains('\t')) {
            lines.map { line -> line.split('\t').map { it.trim() } }
        } else {
            val raw = StudentImportHelper.readSpreadsheetFromStream(
                fileName = "Pasted_Transport_Data.csv",
                isExcel = false,
                inputStream = ByteArrayInputStream(trimmed.toByteArray(Charsets.UTF_8))
            ).getOrThrow()
            listOf(raw.headers) + raw.dataRows
        }
        require(rows.size >= 2) { "हेडर के नीचे कम से कम 1 डेटा पंक्ति आवश्यक है।" }
        val headers = rows.first().mapIndexed { idx, h -> h.ifBlank { "Column ${idx + 1}" } }
        val dataRows = rows.drop(1).filter { row -> row.any { it.isNotBlank() } }
        TransportRawSpreadsheet(
            fileName = "Pasted_Transport_Data.csv",
            isExcel = false,
            sheets = listOf(TransportRawSheet("Pasted Sheet", headers, dataRows))
        )
    }

    fun autoMapHeaders(
        headers: List<String>,
        datasetType: TransportImportDatasetType
    ): Map<Int, TransportImportField> {
        val allowed = datasetType.fields.toSet()
        val mapped = linkedMapOf<Int, TransportImportField>()
        val used = mutableSetOf<TransportImportField>()

        headers.forEachIndexed { colIdx, rawHeader ->
            val norm = normalizeHeader(rawHeader)
            val candidate = matchHeaderToField(norm, datasetType)
            if (candidate != null && candidate in allowed && candidate !in used) {
                mapped[colIdx] = candidate
                used.add(candidate)
            }
        }
        return mapped
    }

    private fun normalizeHeader(raw: String): String =
        raw.trim().lowercase(Locale.ROOT)
            .replace(Regex("[^a-z0-9\\u0900-\\u097F]+"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()

    private fun matchHeaderToField(norm: String, dataset: TransportImportDatasetType): TransportImportField? {
        return when {
            // Student mapping specifics
            norm.contains("scholar") || norm.contains("admission") || norm.contains("student id") ||
                norm.contains("sr no") && dataset == TransportImportDatasetType.STUDENT_TRANSPORT_MAPPING ||
                norm.contains("स्कॉलर") || norm.contains("प्रवेश") -> TransportImportField.SCHOLAR_NO
            norm.contains("student name") || (norm == "name" && dataset == TransportImportDatasetType.STUDENT_TRANSPORT_MAPPING) ||
                norm.contains("विद्यार्थी") -> TransportImportField.STUDENT_NAME
            norm.contains("class") || norm.contains("grade") || norm.contains("कक्षा") -> TransportImportField.CLASS_NAME
            norm.contains("section") || norm == "sec" || norm.contains("सेक्शन") -> TransportImportField.SECTION
            norm.contains("transport status") || norm.contains("using transport") || norm.contains("परिवहन स्थिति") ->
                TransportImportField.TRANSPORT_STATUS

            // Driver specifics
            norm.contains("driver id") || norm.contains("चालक id") -> TransportImportField.DRIVER_ID
            norm.contains("driver mobile") || norm.contains("driver phone") || norm.contains("driver contact") ||
                (dataset == TransportImportDatasetType.DRIVER_DETAILS &&
                    (norm.contains("mobile") || norm.contains("phone") || norm.contains("contact") || norm.contains("मोबाइल"))) ->
                TransportImportField.DRIVER_MOBILE
            norm.contains("driver name") || norm == "driver" || norm.contains("चालक") ||
                (dataset == TransportImportDatasetType.DRIVER_DETAILS && (norm == "name" || norm.contains("नाम"))) ->
                TransportImportField.DRIVER_NAME
            norm.contains("licence exp") || norm.contains("license exp") || norm.contains("लाइसेंस समाप्ति") ->
                TransportImportField.LICENCE_EXPIRY
            norm.contains("licence") || norm.contains("license") || norm.contains("dl no") || norm.contains("लाइसेंस") ->
                TransportImportField.LICENCE_NO

            // Conductor specifics
            norm.contains("conductor id") || norm.contains("कंडक्टर id") -> TransportImportField.CONDUCTOR_ID
            norm.contains("conductor mobile") || norm.contains("conductor phone") || norm.contains("conductor contact") ||
                (dataset == TransportImportDatasetType.CONDUCTOR_DETAILS &&
                    (norm.contains("mobile") || norm.contains("phone") || norm.contains("contact") || norm.contains("मोबाइल"))) ->
                TransportImportField.CONDUCTOR_MOBILE
            norm.contains("conductor name") || norm == "conductor" || norm.contains("helper") || norm.contains("कंडक्टर") ||
                (dataset == TransportImportDatasetType.CONDUCTOR_DETAILS && (norm == "name" || norm.contains("नाम"))) ->
                TransportImportField.CONDUCTOR_NAME

            // In-Charge Teacher specifics
            norm.contains("incharge mobile") || norm.contains("in charge mobile") || norm.contains("teacher mobile") ||
                norm.contains("प्रभारी मोबाइल") -> TransportImportField.INCHARGE_MOBILE
            norm.contains("incharge") || norm.contains("in charge") || norm.contains("teacher") || norm.contains("प्रभारी") ->
                TransportImportField.INCHARGE_NAME

            // Stop specifics
            norm.contains("stop id") || norm.contains("स्टॉप id") -> TransportImportField.STOP_ID
            norm.contains("stop seq") || norm.contains("sequence") && dataset == TransportImportDatasetType.BUS_STOP_MASTER ||
                norm.contains("क्रम") -> TransportImportField.STOP_SEQUENCE
            norm.contains("stop address") || norm.contains("location") || norm.contains("स्टॉप पता") ->
                TransportImportField.STOP_ADDRESS
            norm.contains("pickup") || norm.contains("pick up") || norm.contains("पिकअप") ->
                TransportImportField.PICKUP_TIME
            norm.contains("drop time") || norm == "drop" || norm.contains("ड्रॉप") ->
                TransportImportField.DROP_TIME
            norm.contains("stop name") || norm.contains("bus stop") || norm.contains("assigned stop") ||
                (dataset == TransportImportDatasetType.BUS_STOP_MASTER && norm == "name") ||
                norm.contains("स्टॉप का नाम") -> TransportImportField.STOP_NAME

            // Bus master specifics
            norm.contains("bus id") || norm.contains("unique bus") || norm.contains("बस id") -> TransportImportField.BUS_ID
            norm.contains("registration") || norm.contains("reg no") || norm.contains("bus no") ||
                norm.contains("bus number") || norm.contains("assigned bus") || norm.contains("vehicle") ||
                norm.contains("बस नंबर") || norm.contains("रजिस्ट्रेशन") -> TransportImportField.BUS_NUMBER
            norm.contains("bus name") || norm.contains("बस का नाम") -> TransportImportField.BUS_NAME
            norm.contains("capacity") || norm.contains("seats") || norm.contains("क्षमता") -> TransportImportField.BUS_CAPACITY
            norm.contains("bus type") || norm == "type" || norm.contains("प्रकार") -> TransportImportField.BUS_TYPE
            norm.contains("fitness") || norm.contains("फिटनेस") -> TransportImportField.FITNESS_EXPIRY
            norm.contains("insurance") || norm.contains("बीमा") -> TransportImportField.INSURANCE_EXPIRY
            norm.contains("permit") || norm.contains("परमिट") -> TransportImportField.PERMIT_EXPIRY
            norm.contains("gps") || norm.contains("tracking") -> TransportImportField.GPS_TRACKING_ID

            // Route master specifics
            norm.contains("route id") || norm.contains("route no") || norm.contains("route number") ||
                norm.contains("assigned route") || norm == "route" || norm.contains("रूट क्र") || norm.contains("रूट id") ->
                TransportImportField.ROUTE_NO
            norm.contains("route name") || norm.contains("रूट का नाम") -> TransportImportField.ROUTE_NAME
            norm.contains("description") || norm.contains("विवरण") -> TransportImportField.ROUTE_DESCRIPTION
            norm.contains("start") || norm.contains("origin") || norm.contains("from") && !norm.contains("effective") ||
                norm.contains("प्रारंभ") -> TransportImportField.STARTING_POINT
            norm.contains("dest") || norm.contains("end point") || norm.contains("गंतव्य") -> TransportImportField.DESTINATION
            norm.contains("distance") || norm.contains("km") || norm.contains("दूरी") -> TransportImportField.ESTIMATED_DISTANCE
            norm.contains("travel time") || norm.contains("duration") || norm.contains("समय") ->
                TransportImportField.ESTIMATED_TRAVEL_TIME
            norm.contains("stops") || norm.contains("sequence") || norm.contains("waypoints") || norm.contains("स्टॉप") ->
                TransportImportField.STOPS

            // Dates / Common
            norm.contains("effective from") || norm.contains("start date") || norm.contains("प्रभावी तिथि से") ->
                TransportImportField.EFFECTIVE_FROM
            norm.contains("effective to") || norm.contains("end date") || norm.contains("प्रभावी तिथि तक") ->
                TransportImportField.EFFECTIVE_TO
            norm.contains("address") || norm.contains("पता") -> TransportImportField.ADDRESS
            norm.contains("status") || norm.contains("active") || norm.contains("स्थिति") ->
                TransportImportField.ACTIVE_STATUS
            norm.contains("remark") || norm.contains("note") || norm.contains("टिप्पणी") ->
                TransportImportField.REMARKS

            else -> null
        }
    }

    fun buildImportPlan(
        sheet: TransportRawSheet,
        datasetType: TransportImportDatasetType,
        columnMapping: Map<Int, TransportImportField>,
        existingRoutes: List<BusRoute>,
        existingStudents: List<Student>,
        existingStaff: List<StaffRecord>,
        importMode: TransportImportMode = TransportImportMode.ADD_AND_UPDATE_EXISTING
    ): TransportImportPlan {
        val fieldToCol = columnMapping.entries.associate { (col, field) -> field to col }
        fun cell(row: List<String>, field: TransportImportField): String {
            val idx = fieldToCol[field] ?: return ""
            return row.getOrNull(idx)?.trim().orEmpty()
        }

        val rawPlan = when (datasetType) {
            TransportImportDatasetType.BUS_ROUTE_STAFF_MAPPING -> buildBusRouteStaffPlan(sheet, ::cell, existingRoutes)
            TransportImportDatasetType.BUS_MASTER -> buildBusMasterPlan(sheet, ::cell, existingRoutes)
            TransportImportDatasetType.ROUTE_MASTER -> buildRouteMasterPlan(sheet, ::cell, existingRoutes)
            TransportImportDatasetType.BUS_STOP_MASTER -> buildBusStopMasterPlan(sheet, ::cell, existingRoutes)
            TransportImportDatasetType.DRIVER_DETAILS -> buildCrewPlan(sheet, ::cell, existingRoutes, isDriver = true)
            TransportImportDatasetType.CONDUCTOR_DETAILS -> buildCrewPlan(sheet, ::cell, existingRoutes, isDriver = false)
            TransportImportDatasetType.STUDENT_TRANSPORT_MAPPING ->
                buildStudentMappingPlan(sheet, ::cell, existingRoutes, existingStudents)
        }
        return enrichAndFilterPlan(rawPlan, existingRoutes, existingStudents, existingStaff, importMode)
    }

    private fun enrichAndFilterPlan(
        plan: TransportImportPlan,
        existingRoutes: List<BusRoute>,
        existingStudents: List<Student>,
        existingStaff: List<StaffRecord>,
        importMode: TransportImportMode
    ): TransportImportPlan {
        val existingRouteById = existingRoutes.associateBy { it.id }
        val existingStudentById = existingStudents.associateBy { it.id }
        val extraWarnings = plan.warnings.toMutableList()

        // Detect conflicting active bus numbers across planned + existing routes
        val mergedRouteSet = (existingRoutes.filter { r -> plan.routesToUpdate.none { it.id == r.id } } +
            plan.routesToUpdate + plan.routesToCreate).filter { it.active }
        mergedRouteSet
            .filter { it.busNumber.isNotBlank() && !it.busNumber.startsWith("PENDING-", ignoreCase = true) }
            .groupBy { normalizeBusKey(it.busNumber) }
            .filter { it.value.size > 1 }
            .forEach { (_, group) ->
                val busNo = group.first().busNumber
                extraWarnings.add(
                    "संघर्ष चेतावनी (Conflict): बस '$busNo' एक से अधिक सक्रिय रूट (${group.joinToString(", ") { it.routeNo }}) पर मैप हो रही है।"
                )
            }

        // Compute Old -> New diffs for route updates
        val routeDiffsByRouteNo = plan.routesToUpdate.associate { updated ->
            val old = existingRouteById[updated.id]
            val diffs = if (old != null) computeRouteDiffs(old, updated) else emptyList()
            normalizeRouteKey(updated.routeNo) to diffs
        }
        val studentDiffsById = plan.studentAllocations.associate { alloc ->
            val old = existingStudentById[alloc.studentId]
            val diffs = buildList {
                if (old != null) {
                    if (!old.busRouteNo.equals(alloc.routeNo, ignoreCase = true)) {
                        add(TransportFieldDiff("बस रूट", old.busRouteNo.ifBlank { "—" }, alloc.routeNo.ifBlank { "Self" }))
                    }
                    if (!old.transportMode.equals(alloc.transportMode.name, ignoreCase = true)) {
                        add(TransportFieldDiff("परिवहन माध्यम", old.transportMode.ifBlank { "SELF" }, alloc.transportMode.name))
                    }
                    if (alloc.stopName.isNotBlank() && !old.villageName.equals(alloc.stopName, ignoreCase = true)) {
                        add(TransportFieldDiff("स्टॉप / ग्राम", old.villageName.ifBlank { "—" }, alloc.stopName))
                    }
                }
            }
            alloc.studentId to diffs
        }

        // Attach diffs & apply ADD_NEW_ONLY mode when selected
        val existingStaffCodes = existingStaff.map { it.employeeCode.trim().uppercase(Locale.ROOT) }.toSet()
        val existingStaffMobiles = existingStaff.map { it.mobileNumber.filter { c -> c.isDigit() }.takeLast(10) }
            .filter { it.length == 10 }.toSet()

        val filteredRoutesToUpdate = if (importMode == TransportImportMode.ADD_NEW_ONLY) emptyList() else plan.routesToUpdate
        val filteredStaff = if (importMode == TransportImportMode.ADD_NEW_ONLY) {
            plan.staffToUpsert.filter { s ->
                val code = s.employeeCode.trim().uppercase(Locale.ROOT)
                val mob = s.mobileNumber.filter { c -> c.isDigit() }.takeLast(10)
                code !in existingStaffCodes && (mob.length < 10 || mob !in existingStaffMobiles)
            }
        } else {
            plan.staffToUpsert
        }

        var extraSkipped = 0
        val enrichedPreview = plan.previewRows.mapIndexed { idx, row ->
            if (row.action == TransportPreviewAction.UPDATE && importMode == TransportImportMode.ADD_NEW_ONLY &&
                plan.datasetType != TransportImportDatasetType.STUDENT_TRANSPORT_MAPPING
            ) {
                extraSkipped++
                row.copy(
                    action = TransportPreviewAction.SKIP,
                    note = "केवल नए जोड़ें मोड — मौजूदा रिकॉर्ड छोड़ा गया"
                )
            } else if (row.action == TransportPreviewAction.UPDATE) {
                val matchedRouteDiffs = routeDiffsByRouteNo.entries.firstOrNull { (rKey, _) ->
                    normalizeRouteKey(row.title).contains(rKey) && rKey.isNotBlank()
                }?.value.orEmpty()
                val matchedStudentDiffs = plan.studentAllocations.getOrNull(idx)?.let { studentDiffsById[it.studentId] }.orEmpty()
                row.copy(diffs = (matchedRouteDiffs + matchedStudentDiffs).take(5))
            } else {
                row
            }
        }

        return plan.copy(
            importMode = importMode,
            routesToUpdate = filteredRoutesToUpdate,
            staffToUpsert = filteredStaff,
            previewRows = enrichedPreview,
            warnings = extraWarnings.distinct(),
            skippedRowCount = plan.skippedRowCount + extraSkipped
        )
    }

    private fun computeRouteDiffs(old: BusRoute, updated: BusRoute): List<TransportFieldDiff> = buildList {
        fun cmp(label: String, a: String, b: String) {
            if (a.trim() != b.trim() && b.isNotBlank()) {
                add(TransportFieldDiff(label, a.ifBlank { "—" }, b))
            }
        }
        cmp("बस नंबर", old.busNumber, updated.busNumber)
        cmp("रूट नाम", old.routeName, updated.routeName)
        cmp("चालक", old.driverName, updated.driverName)
        cmp("चालक मोबाइल", old.driverMobile, updated.driverMobile)
        cmp("कंडक्टर", old.conductorName, updated.conductorName)
        cmp("कंडक्टर मोबाइल", old.conductorMobile, updated.conductorMobile)
        cmp("प्रभारी शिक्षक", old.inchargeTeacherName, updated.inchargeTeacherName)
        if (old.busCapacity != updated.busCapacity && updated.busCapacity > 0) {
            add(TransportFieldDiff("क्षमता", old.busCapacity.toString(), updated.busCapacity.toString()))
        }
        cmp("फिटनेस समाप्ति", old.fitnessExpiry, updated.fitnessExpiry)
        cmp("बीमा समाप्ति", old.insuranceExpiry, updated.insuranceExpiry)
        cmp("स्टॉप सूची", old.stops.take(40), updated.stops.take(40))
    }

    private fun buildBusRouteStaffPlan(
        sheet: TransportRawSheet,
        cell: (List<String>, TransportImportField) -> String,
        existingRoutes: List<BusRoute>
    ): TransportImportPlan {
        val routesByKey = existingRoutes.associateBy { normalizeRouteKey(it.routeNo) }.toMutableMap()
        val routesByBus = existingRoutes.filter { it.busNumber.isNotBlank() }
            .associateBy { normalizeBusKey(it.busNumber) }.toMutableMap()

        val createdMap = linkedMapOf<String, BusRoute>()
        val updatedMap = linkedMapOf<String, BusRoute>()
        val staffList = mutableListOf<StaffRecord>()
        val preview = mutableListOf<TransportPreviewRow>()
        val warnings = mutableListOf<String>()
        var skipped = 0

        sheet.dataRows.forEachIndexed { idx, row ->
            val rowNo = idx + 2
            val routeNo = cell(row, TransportImportField.ROUTE_NO)
            val busNumber = cell(row, TransportImportField.BUS_NUMBER)
            val routeName = cell(row, TransportImportField.ROUTE_NAME)
            val busId = cell(row, TransportImportField.BUS_ID)

            if (routeNo.isBlank() && busNumber.isBlank()) {
                skipped++
                warnings.add("Row $rowNo: रूट नंबर और बस नंबर दोनों खाली हैं — छोड़ा गया।")
                return@forEachIndexed
            }

            val resolvedRouteNo = routeNo.ifBlank { busId.ifBlank { "Route-${rowNo - 1}" } }
            val resolvedBusNo = busNumber.ifBlank { busId.ifBlank { "BUS-$resolvedRouteNo" } }
            val key = normalizeRouteKey(resolvedRouteNo)
            val existing = updatedMap[key] ?: createdMap[key] ?: routesByKey[key]
                ?: routesByBus[normalizeBusKey(resolvedBusNo)]

            val driverId = cell(row, TransportImportField.DRIVER_ID)
            val driverName = cell(row, TransportImportField.DRIVER_NAME)
            val driverMob = cleanPhone(cell(row, TransportImportField.DRIVER_MOBILE))
            val conductorId = cell(row, TransportImportField.CONDUCTOR_ID)
            val conductorName = cell(row, TransportImportField.CONDUCTOR_NAME)
            val conductorMob = cleanPhone(cell(row, TransportImportField.CONDUCTOR_MOBILE))
            val inchargeName = cell(row, TransportImportField.INCHARGE_NAME)
            val inchargeMob = cleanPhone(cell(row, TransportImportField.INCHARGE_MOBILE))
            val stops = cell(row, TransportImportField.STOPS)
            val effFrom = cell(row, TransportImportField.EFFECTIVE_FROM)
            val effTo = cell(row, TransportImportField.EFFECTIVE_TO)
            val active = parseActiveFlag(cell(row, TransportImportField.ACTIVE_STATUS), existing?.active ?: true)

            val waypoints = if (stops.isNotBlank()) {
                stops.split(",", ";", "->", "|").map { it.trim() }.filter { it.isNotBlank() }.distinct().take(40)
            } else {
                existing?.routeWaypoints.orEmpty()
            }

            val merged = (existing ?: BusRoute()).copy(
                routeNo = resolvedRouteNo,
                routeName = routeName.ifBlank { existing?.routeName.orEmpty().ifBlank { "Route $resolvedRouteNo" } },
                busNumber = resolvedBusNo,
                busId = busId.ifBlank { existing?.busId.orEmpty() },
                stops = stops.ifBlank { existing?.stops.orEmpty() },
                routeWaypoints = waypoints,
                driverName = driverName.ifBlank { existing?.driverName.orEmpty() },
                driverMobile = driverMob.ifBlank { existing?.driverMobile.orEmpty() },
                driverStaffId = driverId.ifBlank { existing?.driverStaffId.orEmpty() },
                conductorName = conductorName.ifBlank { existing?.conductorName.orEmpty() },
                conductorMobile = conductorMob.ifBlank { existing?.conductorMobile.orEmpty() },
                conductorStaffId = conductorId.ifBlank { existing?.conductorStaffId.orEmpty() },
                inchargeTeacherName = inchargeName.ifBlank { existing?.inchargeTeacherName.orEmpty() },
                inchargeTeacherMobile = inchargeMob.ifBlank { existing?.inchargeTeacherMobile.orEmpty() },
                effectiveFromDate = effFrom.ifBlank { existing?.effectiveFromDate.orEmpty() },
                effectiveToDate = effTo.ifBlank { existing?.effectiveToDate.orEmpty() },
                active = active
            )

            val isExistingRecord = merged.id.isNotBlank()
            if (isExistingRecord) {
                updatedMap[key] = merged
            } else {
                createdMap[key] = merged
            }
            routesByKey[key] = merged
            routesByBus[normalizeBusKey(merged.busNumber)] = merged

            if (driverName.isNotBlank()) {
                staffList.add(
                    StaffRecord(
                        employeeCode = driverId.ifBlank { "DRV-${sanitizeCode(resolvedRouteNo)}" },
                        fullName = driverName,
                        staffCategory = StaffCategory.TRANSPORT.name,
                        role = StaffRole.DRIVER.name,
                        designation = "Bus Driver",
                        department = "Transport & Bus Fleet",
                        busRouteNo = merged.routeNo,
                        mobileNumber = driverMob,
                        status = if (active) StaffServiceStatus.ACTIVE.name else StaffServiceStatus.ON_LEAVE.name
                    )
                )
            }
            if (conductorName.isNotBlank()) {
                staffList.add(
                    StaffRecord(
                        employeeCode = conductorId.ifBlank { "CND-${sanitizeCode(resolvedRouteNo)}" },
                        fullName = conductorName,
                        staffCategory = StaffCategory.TRANSPORT.name,
                        role = StaffRole.CONDUCTOR.name,
                        designation = "Bus Conductor",
                        department = "Transport & Bus Fleet",
                        busRouteNo = merged.routeNo,
                        mobileNumber = conductorMob,
                        status = if (active) StaffServiceStatus.ACTIVE.name else StaffServiceStatus.ON_LEAVE.name
                    )
                )
            }

            preview.add(
                TransportPreviewRow(
                    rowNumber = rowNo,
                    title = "${merged.routeNo} • ${merged.busNumber}",
                    subtitle = buildString {
                        append(merged.routeName)
                        if (merged.driverName.isNotBlank()) append(" | चालक: ${merged.driverName}")
                        if (merged.conductorName.isNotBlank()) append(" | कंडक्टर: ${merged.conductorName}")
                    },
                    action = if (isExistingRecord) TransportPreviewAction.UPDATE else TransportPreviewAction.CREATE,
                    note = if (isExistingRecord) "मौजूदा रूट अपडेट होगा" else "नया रूट बनेगा"
                )
            )
        }

        return TransportImportPlan(
            datasetType = TransportImportDatasetType.BUS_ROUTE_STAFF_MAPPING,
            routesToCreate = createdMap.values.toList(),
            routesToUpdate = updatedMap.values.toList(),
            staffToUpsert = staffList,
            previewRows = preview,
            warnings = warnings,
            skippedRowCount = skipped
        )
    }

    private fun buildBusMasterPlan(
        sheet: TransportRawSheet,
        cell: (List<String>, TransportImportField) -> String,
        existingRoutes: List<BusRoute>
    ): TransportImportPlan {
        val byBus = existingRoutes.filter { it.busNumber.isNotBlank() }
            .associateBy { normalizeBusKey(it.busNumber) }.toMutableMap()
        val byBusId = existingRoutes.filter { it.busId.isNotBlank() }
            .associateBy { normalizeRouteKey(it.busId) }.toMutableMap()
        val byRoute = existingRoutes.associateBy { normalizeRouteKey(it.routeNo) }.toMutableMap()

        val createdMap = linkedMapOf<String, BusRoute>()
        val updatedMap = linkedMapOf<String, BusRoute>()
        val preview = mutableListOf<TransportPreviewRow>()
        val warnings = mutableListOf<String>()
        var skipped = 0

        sheet.dataRows.forEachIndexed { idx, row ->
            val rowNo = idx + 2
            val busReg = cell(row, TransportImportField.BUS_NUMBER)
            val busId = cell(row, TransportImportField.BUS_ID)
            if (busReg.isBlank() && busId.isBlank()) {
                skipped++
                warnings.add("Row $rowNo: बस नंबर / रजिस्ट्रेशन नंबर खाली है — छोड़ा गया।")
                return@forEachIndexed
            }

            val resolvedBusNo = busReg.ifBlank { busId }
            val routeHint = cell(row, TransportImportField.ROUTE_NO)
            val busName = cell(row, TransportImportField.BUS_NAME)
            val capacity = cell(row, TransportImportField.BUS_CAPACITY).filter { it.isDigit() }.toIntOrNull() ?: 0
            val busType = cell(row, TransportImportField.BUS_TYPE)
            val fitness = cell(row, TransportImportField.FITNESS_EXPIRY)
            val insurance = cell(row, TransportImportField.INSURANCE_EXPIRY)
            val permit = cell(row, TransportImportField.PERMIT_EXPIRY)
            val gpsId = cell(row, TransportImportField.GPS_TRACKING_ID)
            val remarks = cell(row, TransportImportField.REMARKS)

            val existing = (if (routeHint.isNotBlank()) byRoute[normalizeRouteKey(routeHint)] else null)
                ?: byBus[normalizeBusKey(resolvedBusNo)]
                ?: (if (busId.isNotBlank()) byBusId[normalizeRouteKey(busId)] else null)

            val active = parseActiveFlag(cell(row, TransportImportField.ACTIVE_STATUS), existing?.active ?: true)
            val resolvedRouteNo = existing?.routeNo?.ifBlank { null }
                ?: routeHint.ifBlank { busId.ifBlank { "BUS-${rowNo - 1}" } }
            val resolvedRouteName = existing?.routeName?.ifBlank { null }
                ?: busName.ifBlank { "Bus $resolvedBusNo" }

            val merged = (existing ?: BusRoute()).copy(
                routeNo = resolvedRouteNo,
                routeName = resolvedRouteName,
                busNumber = resolvedBusNo,
                busId = busId.ifBlank { existing?.busId.orEmpty() },
                busName = busName.ifBlank { existing?.busName.orEmpty() },
                busCapacity = if (capacity > 0) capacity else (existing?.busCapacity ?: 0),
                busType = busType.ifBlank { existing?.busType.orEmpty() },
                fitnessExpiry = fitness.ifBlank { existing?.fitnessExpiry.orEmpty() },
                insuranceExpiry = insurance.ifBlank { existing?.insuranceExpiry.orEmpty() },
                permitExpiry = permit.ifBlank { existing?.permitExpiry.orEmpty() },
                gpsTrackingId = gpsId.ifBlank { existing?.gpsTrackingId.orEmpty() },
                remarks = remarks.ifBlank { existing?.remarks.orEmpty() },
                active = active
            )

            val mapKey = normalizeBusKey(resolvedBusNo)
            if (merged.id.isNotBlank()) updatedMap[mapKey] = merged else createdMap[mapKey] = merged
            byBus[mapKey] = merged
            byRoute[normalizeRouteKey(merged.routeNo)] = merged
            if (merged.busId.isNotBlank()) byBusId[normalizeRouteKey(merged.busId)] = merged

            preview.add(
                TransportPreviewRow(
                    rowNumber = rowNo,
                    title = "${merged.busNumber}${if (merged.busName.isNotBlank()) " (${merged.busName})" else ""}",
                    subtitle = buildString {
                        append("रूट: ${merged.routeNo}")
                        if (merged.busCapacity > 0) append(" • क्षमता: ${merged.busCapacity}")
                        if (merged.busType.isNotBlank()) append(" • ${merged.busType}")
                        if (merged.fitnessExpiry.isNotBlank()) append(" • फिटनेस: ${merged.fitnessExpiry}")
                    },
                    action = if (merged.id.isNotBlank()) TransportPreviewAction.UPDATE else TransportPreviewAction.CREATE,
                    note = if (merged.id.isNotBlank()) "बस रिकॉर्ड अपडेट होगा" else "नया बस रिकॉर्ड बनेगा"
                )
            )
        }

        return TransportImportPlan(
            datasetType = TransportImportDatasetType.BUS_MASTER,
            routesToCreate = createdMap.values.toList(),
            routesToUpdate = updatedMap.values.toList(),
            previewRows = preview,
            warnings = warnings,
            skippedRowCount = skipped
        )
    }

    private fun buildRouteMasterPlan(
        sheet: TransportRawSheet,
        cell: (List<String>, TransportImportField) -> String,
        existingRoutes: List<BusRoute>
    ): TransportImportPlan {
        val byRoute = existingRoutes.associateBy { normalizeRouteKey(it.routeNo) }.toMutableMap()
        val createdMap = linkedMapOf<String, BusRoute>()
        val updatedMap = linkedMapOf<String, BusRoute>()
        val preview = mutableListOf<TransportPreviewRow>()
        val warnings = mutableListOf<String>()
        var skipped = 0

        sheet.dataRows.forEachIndexed { idx, row ->
            val rowNo = idx + 2
            val routeNo = cell(row, TransportImportField.ROUTE_NO)
            val routeName = cell(row, TransportImportField.ROUTE_NAME)
            if (routeNo.isBlank() && routeName.isBlank()) {
                skipped++
                warnings.add("Row $rowNo: रूट ID और रूट नाम दोनों खाली हैं — छोड़ा गया।")
                return@forEachIndexed
            }

            val resolvedNo = routeNo.ifBlank { "Route-${rowNo - 1}" }
            val key = normalizeRouteKey(resolvedNo)
            val existing = updatedMap[key] ?: createdMap[key] ?: byRoute[key]
            val desc = cell(row, TransportImportField.ROUTE_DESCRIPTION)
            val startPt = cell(row, TransportImportField.STARTING_POINT)
            val dest = cell(row, TransportImportField.DESTINATION)
            val stops = cell(row, TransportImportField.STOPS)
            val distance = cell(row, TransportImportField.ESTIMATED_DISTANCE)
            val travelTime = cell(row, TransportImportField.ESTIMATED_TRAVEL_TIME)
            val busNo = cell(row, TransportImportField.BUS_NUMBER)
            val active = parseActiveFlag(cell(row, TransportImportField.ACTIVE_STATUS), existing?.active ?: true)

            val waypoints = if (stops.isNotBlank()) {
                stops.split(",", ";", "->", "|").map { it.trim() }.filter { it.isNotBlank() }.distinct().take(40)
            } else {
                existing?.routeWaypoints.orEmpty()
            }

            val merged = (existing ?: BusRoute()).copy(
                routeNo = resolvedNo,
                routeName = routeName.ifBlank { existing?.routeName.orEmpty().ifBlank { "$startPt - $dest".trim('-', ' ').ifBlank { "Route $resolvedNo" } } },
                busNumber = busNo.ifBlank { existing?.busNumber.orEmpty().ifBlank { "PENDING-$resolvedNo" } },
                routeDescription = desc.ifBlank { existing?.routeDescription.orEmpty() },
                startingPoint = startPt.ifBlank { existing?.startingPoint.orEmpty() },
                destination = dest.ifBlank { existing?.destination.orEmpty() },
                stops = stops.ifBlank { existing?.stops.orEmpty() },
                routeWaypoints = waypoints,
                estimatedDistance = distance.ifBlank { existing?.estimatedDistance.orEmpty() },
                estimatedTravelTime = travelTime.ifBlank { existing?.estimatedTravelTime.orEmpty() },
                active = active
            )

            if (merged.id.isNotBlank()) updatedMap[key] = merged else createdMap[key] = merged
            byRoute[key] = merged

            preview.add(
                TransportPreviewRow(
                    rowNumber = rowNo,
                    title = "${merged.routeNo} — ${merged.routeName}",
                    subtitle = buildString {
                        if (merged.startingPoint.isNotBlank() || merged.destination.isNotBlank()) {
                            append("${merged.startingPoint} → ${merged.destination}")
                        }
                        if (merged.estimatedDistance.isNotBlank()) append(" • ${merged.estimatedDistance}")
                        if (merged.estimatedTravelTime.isNotBlank()) append(" • ${merged.estimatedTravelTime}")
                    }.ifBlank { "बस: ${merged.busNumber}" },
                    action = if (merged.id.isNotBlank()) TransportPreviewAction.UPDATE else TransportPreviewAction.CREATE,
                    note = if (merged.id.isNotBlank()) "रूट अपडेट होगा" else "नया रूट बनेगा"
                )
            )
        }

        return TransportImportPlan(
            datasetType = TransportImportDatasetType.ROUTE_MASTER,
            routesToCreate = createdMap.values.toList(),
            routesToUpdate = updatedMap.values.toList(),
            previewRows = preview,
            warnings = warnings,
            skippedRowCount = skipped
        )
    }

    private data class ParsedStopEntry(
        val rowNo: Int,
        val sequence: Int,
        val stopName: String,
        val address: String,
        val pickup: String,
        val drop: String,
        val remarks: String
    )

    private fun buildBusStopMasterPlan(
        sheet: TransportRawSheet,
        cell: (List<String>, TransportImportField) -> String,
        existingRoutes: List<BusRoute>
    ): TransportImportPlan {
        val byRoute = existingRoutes.associateBy { normalizeRouteKey(it.routeNo) }
        val grouped = linkedMapOf<String, MutableList<ParsedStopEntry>>()
        val displayRouteNoByKey = linkedMapOf<String, String>()
        val warnings = mutableListOf<String>()
        val preview = mutableListOf<TransportPreviewRow>()
        var skipped = 0

        sheet.dataRows.forEachIndexed { idx, row ->
            val rowNo = idx + 2
            val routeNo = cell(row, TransportImportField.ROUTE_NO)
            val stopName = cell(row, TransportImportField.STOP_NAME)
            if (routeNo.isBlank() || stopName.isBlank()) {
                skipped++
                warnings.add("Row $rowNo: रूट ID या स्टॉप नाम खाली है — छोड़ा गया।")
                return@forEachIndexed
            }
            val seq = cell(row, TransportImportField.STOP_SEQUENCE).filter { it.isDigit() }.toIntOrNull() ?: rowNo
            val entry = ParsedStopEntry(
                rowNo = rowNo,
                sequence = seq,
                stopName = stopName,
                address = cell(row, TransportImportField.STOP_ADDRESS),
                pickup = cell(row, TransportImportField.PICKUP_TIME),
                drop = cell(row, TransportImportField.DROP_TIME),
                remarks = cell(row, TransportImportField.REMARKS)
            )
            val routeKey = normalizeRouteKey(routeNo).ifBlank { routeNo.trim().lowercase(Locale.ROOT) }
            grouped.getOrPut(routeKey) { mutableListOf() }.add(entry)
            displayRouteNoByKey.putIfAbsent(routeKey, routeNo.trim())
        }

        val toCreate = mutableListOf<BusRoute>()
        val toUpdate = mutableListOf<BusRoute>()

        grouped.forEach { (key, stopEntries) ->
            val routeNo = displayRouteNoByKey[key] ?: key
            val sorted = stopEntries.sortedBy { it.sequence }
            val existing = byRoute[key]
            val waypoints = sorted.map { it.stopName }.distinct().take(40)
            val timings = sorted.mapIndexed { i, s ->
                buildString {
                    append("${i + 1}. ${s.stopName}")
                    if (s.pickup.isNotBlank()) append(" | Pickup: ${s.pickup}")
                    if (s.drop.isNotBlank()) append(" | Drop: ${s.drop}")
                    if (s.address.isNotBlank()) append(" | ${s.address}")
                }.take(180)
            }.take(60)
            val stopsJoined = waypoints.joinToString(", ").take(600)

            val merged = (existing ?: BusRoute(
                routeNo = routeNo,
                routeName = "Route $routeNo",
                busNumber = "PENDING-$routeNo"
            )).copy(
                stops = stopsJoined,
                routeWaypoints = waypoints,
                stopTimings = timings
            )
            if (existing != null) {
                toUpdate.add(merged)
            } else {
                toCreate.add(merged)
                warnings.add("रूट '$routeNo' पहले से मौजूद नहीं था — ${sorted.size} स्टॉप के साथ नया रूट बनाया जाएगा।")
            }
            preview.add(
                TransportPreviewRow(
                    rowNumber = sorted.first().rowNo,
                    title = "$routeNo — ${sorted.size} स्टॉप",
                    subtitle = waypoints.take(4).joinToString(" → ") + if (waypoints.size > 4) " ..." else "",
                    action = if (existing != null) TransportPreviewAction.UPDATE else TransportPreviewAction.CREATE,
                    note = if (existing != null) "रूट के स्टॉप अपडेट होंगे" else "नया रूट + स्टॉप जुड़ेंगे"
                )
            )
        }

        return TransportImportPlan(
            datasetType = TransportImportDatasetType.BUS_STOP_MASTER,
            routesToCreate = toCreate,
            routesToUpdate = toUpdate,
            previewRows = preview,
            warnings = warnings,
            skippedRowCount = skipped
        )
    }

    private fun buildCrewPlan(
        sheet: TransportRawSheet,
        cell: (List<String>, TransportImportField) -> String,
        existingRoutes: List<BusRoute>,
        isDriver: Boolean
    ): TransportImportPlan {
        val byRoute = existingRoutes.associateBy { normalizeRouteKey(it.routeNo) }.toMutableMap()
        val byBus = existingRoutes.filter { it.busNumber.isNotBlank() }
            .associateBy { normalizeBusKey(it.busNumber) }.toMutableMap()
        val updatedRoutes = linkedMapOf<String, BusRoute>()
        val staffList = mutableListOf<StaffRecord>()
        val preview = mutableListOf<TransportPreviewRow>()
        val warnings = mutableListOf<String>()
        var skipped = 0

        sheet.dataRows.forEachIndexed { idx, row ->
            val rowNo = idx + 2
            val idVal = cell(row, if (isDriver) TransportImportField.DRIVER_ID else TransportImportField.CONDUCTOR_ID)
            val nameVal = cell(row, if (isDriver) TransportImportField.DRIVER_NAME else TransportImportField.CONDUCTOR_NAME)
            val mobVal = cleanPhone(cell(row, if (isDriver) TransportImportField.DRIVER_MOBILE else TransportImportField.CONDUCTOR_MOBILE))
            val addr = cell(row, TransportImportField.ADDRESS)
            val licenceNo = if (isDriver) cell(row, TransportImportField.LICENCE_NO) else ""
            val licenceExp = if (isDriver) cell(row, TransportImportField.LICENCE_EXPIRY) else ""
            val assignedBus = cell(row, TransportImportField.BUS_NUMBER)
            val assignedRoute = cell(row, TransportImportField.ROUTE_NO)
            val active = parseActiveFlag(cell(row, TransportImportField.ACTIVE_STATUS), true)

            if (nameVal.isBlank()) {
                skipped++
                warnings.add("Row $rowNo: ${if (isDriver) "चालक" else "कंडक्टर"} का नाम खाली है — छोड़ा गया।")
                return@forEachIndexed
            }

            val empCode = idVal.ifBlank {
                val prefix = if (isDriver) "DRV" else "CND"
                "$prefix-${sanitizeCode(nameVal.take(4))}${rowNo}"
            }
            val licenceSummary = listOfNotNull(
                licenceNo.takeIf { it.isNotBlank() }?.let { "DL: $it" },
                licenceExp.takeIf { it.isNotBlank() }?.let { "Exp: $it" }
            ).joinToString(" | ")

            val matchedRoute = (if (assignedRoute.isNotBlank()) byRoute[normalizeRouteKey(assignedRoute)] else null)
                ?: (if (assignedBus.isNotBlank()) byBus[normalizeBusKey(assignedBus)] else null)

            val resolvedRouteNo = matchedRoute?.routeNo ?: assignedRoute
            staffList.add(
                StaffRecord(
                    employeeCode = empCode,
                    fullName = nameVal,
                    staffCategory = StaffCategory.TRANSPORT.name,
                    role = if (isDriver) StaffRole.DRIVER.name else StaffRole.CONDUCTOR.name,
                    designation = if (isDriver) "Bus Driver" else "Bus Conductor",
                    department = "Transport & Bus Fleet",
                    qualification = licenceSummary,
                    busRouteNo = resolvedRouteNo,
                    mobileNumber = mobVal,
                    address = addr,
                    status = if (active) StaffServiceStatus.ACTIVE.name else StaffServiceStatus.ON_LEAVE.name,
                    remarks = if (assignedBus.isNotBlank()) "Assigned Bus: $assignedBus" else ""
                )
            )

            var routeLinkedNote = "स्टाफ रिकॉर्ड सेव होगा"
            if (matchedRoute != null) {
                val rKey = normalizeRouteKey(matchedRoute.routeNo)
                val current = updatedRoutes[rKey] ?: matchedRoute
                val patched = if (isDriver) {
                    current.copy(
                        driverName = nameVal,
                        driverMobile = mobVal.ifBlank { current.driverMobile },
                        driverStaffId = empCode
                    )
                } else {
                    current.copy(
                        conductorName = nameVal,
                        conductorMobile = mobVal.ifBlank { current.conductorMobile },
                        conductorStaffId = empCode
                    )
                }
                updatedRoutes[rKey] = patched
                byRoute[rKey] = patched
                routeLinkedNote = "स्टाफ + रूट '${patched.routeNo}' लिंक होगा"
            } else if (assignedRoute.isNotBlank() || assignedBus.isNotBlank()) {
                warnings.add("Row $rowNo ($nameVal): आवंटित बस/रूट '${assignedRoute.ifBlank { assignedBus }}' अभी रूट मास्टर में नहीं मिला — स्टाफ रिकॉर्ड फिर भी सेव होगा।")
            }

            preview.add(
                TransportPreviewRow(
                    rowNumber = rowNo,
                    title = "$nameVal ($empCode)",
                    subtitle = listOfNotNull(
                        mobVal.takeIf { it.isNotBlank() },
                        resolvedRouteNo.takeIf { it.isNotBlank() }?.let { "रूट: $it" },
                        licenceSummary.takeIf { it.isNotBlank() }
                    ).joinToString(" • ").ifBlank { if (isDriver) "Driver" else "Conductor" },
                    action = TransportPreviewAction.UPDATE,
                    note = routeLinkedNote
                )
            )
        }

        return TransportImportPlan(
            datasetType = if (isDriver) TransportImportDatasetType.DRIVER_DETAILS else TransportImportDatasetType.CONDUCTOR_DETAILS,
            routesToUpdate = updatedRoutes.values.filter { it.id.isNotBlank() },
            staffToUpsert = staffList,
            previewRows = preview,
            warnings = warnings,
            skippedRowCount = skipped
        )
    }

    private fun buildStudentMappingPlan(
        sheet: TransportRawSheet,
        cell: (List<String>, TransportImportField) -> String,
        existingRoutes: List<BusRoute>,
        existingStudents: List<Student>
    ): TransportImportPlan {
        val byScholar = existingStudents
            .filter { it.scholarNo.isNotBlank() }
            .associateBy { normalizeScholarKey(it.scholarNo) }
        val byNameClass = existingStudents.groupBy {
            "${it.name.trim().lowercase(Locale.ROOT)}|${normalizeClassToken(it.className)}|${it.section.trim().uppercase(Locale.ROOT)}"
        }
        val byNameOnly = existingStudents.groupBy { it.name.trim().lowercase(Locale.ROOT) }
        val routeByBus = existingRoutes.filter { it.busNumber.isNotBlank() }
            .associateBy { normalizeBusKey(it.busNumber) }
        val routeByNo = existingRoutes.associateBy { normalizeRouteKey(it.routeNo) }

        val allocations = mutableListOf<StudentTransportAllocationPlan>()
        val preview = mutableListOf<TransportPreviewRow>()
        val warnings = mutableListOf<String>()
        var skipped = 0

        sheet.dataRows.forEachIndexed { idx, row ->
            val rowNo = idx + 2
            val scholar = cell(row, TransportImportField.SCHOLAR_NO)
            val studentName = cell(row, TransportImportField.STUDENT_NAME)
            val cls = normalizeClassToken(cell(row, TransportImportField.CLASS_NAME))
            val sec = cell(row, TransportImportField.SECTION).uppercase(Locale.ROOT)
            val assignedBus = cell(row, TransportImportField.BUS_NUMBER)
            val assignedRouteRaw = cell(row, TransportImportField.ROUTE_NO)
            val stopName = cell(row, TransportImportField.STOP_NAME)
            val statusRaw = cell(row, TransportImportField.TRANSPORT_STATUS)

            if (scholar.isBlank() && studentName.isBlank()) {
                skipped++
                warnings.add("Row $rowNo: स्कॉलर नंबर और विद्यार्थी नाम दोनों खाली हैं — छोड़ा गया।")
                return@forEachIndexed
            }

            val nameMatches = byNameOnly[studentName.trim().lowercase(Locale.ROOT)].orEmpty()
            val matchedByScholar = if (scholar.isNotBlank()) byScholar[normalizeScholarKey(scholar)] else null
            val nameClassMatches = if (studentName.isNotBlank() && cls.isNotBlank()) {
                byNameClass["${studentName.trim().lowercase(Locale.ROOT)}|$cls|$sec"].orEmpty()
            } else emptyList()

            val isAmbiguousNameClass = matchedByScholar == null && nameClassMatches.size > 1
            val isAmbiguousNameOnly = matchedByScholar == null && nameClassMatches.isEmpty() && nameMatches.size > 1

            if (isAmbiguousNameClass || isAmbiguousNameOnly) {
                val dupCount = if (isAmbiguousNameClass) nameClassMatches.size else nameMatches.size
                skipped++
                warnings.add(
                    "Row $rowNo: नाम '$studentName' के $dupCount विद्यार्थी मिले — केवल नाम से मिलान अस्वीकार किया गया। कृपया सटीक स्कॉलर क्र. (Scholar No) दें।"
                )
                preview.add(
                    TransportPreviewRow(
                        rowNumber = rowNo,
                        title = studentName,
                        subtitle = "$dupCount समान नाम मिले — स्कॉलर क्र. आवश्यक",
                        action = TransportPreviewAction.SKIP,
                        note = "अस्पष्ट मिलान छोड़ा गया"
                    )
                )
                return@forEachIndexed
            }

            val matchedStudent = matchedByScholar ?: nameClassMatches.singleOrNull() ?: nameMatches.singleOrNull()

            if (matchedStudent == null) {
                skipped++
                warnings.add("Row $rowNo: विद्यार्थी '${studentName.ifBlank { scholar }}' विद्यालय रिकॉर्ड में नहीं मिला — नया डुप्लिकेट नहीं बनाया गया।")
                preview.add(
                    TransportPreviewRow(
                        rowNumber = rowNo,
                        title = studentName.ifBlank { scholar },
                        subtitle = "कक्षा $cls $sec • स्कॉलर: $scholar",
                        action = TransportPreviewAction.SKIP,
                        note = "विद्यार्थी नहीं मिला"
                    )
                )
                return@forEachIndexed
            }

            val notUsing = statusRaw.lowercase(Locale.ROOT).let {
                it.contains("not") || it.contains("no") || it.contains("self") || it.contains("नहीं")
            }
            val resolvedRoute = when {
                notUsing -> ""
                assignedRouteRaw.isNotBlank() ->
                    routeByNo[normalizeRouteKey(assignedRouteRaw)]?.routeNo ?: assignedRouteRaw.trim()
                assignedBus.isNotBlank() ->
                    routeByBus[normalizeBusKey(assignedBus)]?.routeNo ?: assignedBus.trim()
                else -> ""
            }
            val mode = if (!notUsing && resolvedRoute.isNotBlank()) TransportMode.SCHOOL_BUS else TransportMode.SELF

            if (mode == TransportMode.SCHOOL_BUS && routeByNo[normalizeRouteKey(resolvedRoute)] == null) {
                warnings.add("Row $rowNo (${matchedStudent.name}): रूट '$resolvedRoute' अभी रूट मास्टर में नहीं है, फिर भी विद्यार्थी प्रोफ़ाइल में मैप किया जाएगा।")
            }

            allocations.add(
                StudentTransportAllocationPlan(
                    studentId = matchedStudent.id,
                    studentName = matchedStudent.name,
                    scholarNo = matchedStudent.scholarNo,
                    classSection = "${matchedStudent.className}-${matchedStudent.section}".trim('-'),
                    routeNo = resolvedRoute,
                    transportMode = mode,
                    stopName = stopName
                )
            )
            preview.add(
                TransportPreviewRow(
                    rowNumber = rowNo,
                    title = "${matchedStudent.name} (${matchedStudent.className}-${matchedStudent.section})",
                    subtitle = if (mode == TransportMode.SCHOOL_BUS) {
                        "रूट: $resolvedRoute${if (stopName.isNotBlank()) " • स्टॉप: $stopName" else ""}"
                    } else {
                        "स्वयं परिवहन (Not Using School Bus)"
                    },
                    action = TransportPreviewAction.UPDATE,
                    note = "विद्यार्थी मैप होगा"
                )
            )
        }

        return TransportImportPlan(
            datasetType = TransportImportDatasetType.STUDENT_TRANSPORT_MAPPING,
            studentAllocations = allocations,
            previewRows = preview,
            warnings = warnings,
            skippedRowCount = skipped
        )
    }

    private fun normalizeRouteKey(raw: String): String =
        BusRouteDeduplicator.normalizeRouteKey(raw)

    private fun normalizeBusKey(raw: String): String =
        BusRouteDeduplicator.normalizeBusKey(raw)

    private fun normalizeScholarKey(raw: String): String =
        raw.trim().lowercase(Locale.ROOT).replace(Regex("\\s+"), "")

    private fun sanitizeCode(raw: String): String =
        raw.trim().uppercase(Locale.ROOT).replace(Regex("[^A-Z0-9]+"), "").ifBlank { "TR" }.take(12)

    private fun cleanPhone(raw: String): String =
        raw.filter { it.isDigit() || it == '+' }.take(15)

    private fun normalizeClassToken(raw: String): String {
        val cleaned = raw.trim()
            .replace(Regex("(?i)^(class|cls|grade|std|कक्षा)\\s*[-:.]?\\s*"), "")
            .trim()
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
            else -> cleaned.uppercase(Locale.ROOT)
        }
    }

    private fun parseActiveFlag(raw: String, fallback: Boolean): Boolean {
        val n = raw.trim().lowercase(Locale.ROOT)
        if (n.isBlank()) return fallback
        return when {
            n.contains("inactive") || n == "no" || n == "false" || n == "0" || n.contains("निष्क्रिय") || n.contains("बंद") -> false
            n.contains("active") || n == "yes" || n == "true" || n == "1" || n.contains("सक्रिय") -> true
            else -> fallback
        }
    }
}
