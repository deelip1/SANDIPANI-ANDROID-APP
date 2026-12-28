package com.example.data.migration

import android.content.Context
import com.example.data.model.BusRoute
import com.example.data.model.TimetableEntry
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.nio.charset.StandardCharsets
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

/**
 * Pure-Kotlin record DTOs matching the Hostinger Laravel 12 `/api/sync/push` & `/api/sync/pull` contract.
 * Kept flat and JSON-friendly so merge & conflict resolution can be unit-tested on the JVM cleanly.
 */
data class SyncBusRouteRecord(
    val routeCode: String,
    val routeName: String,
    val vehicleNo: String,
    val driverName: String,
    val driverMobile: String,
    val conductorName: String,
    val conductorMobile: String,
    val status: String = "active",
    val updatedAt: String = ""
) {
    val uniqueKey: String get() = routeCode.trim().uppercase(Locale.US)

    fun toJson(): JSONObject = JSONObject().apply {
        put("route_code", routeCode.trim())
        put("route_name", routeName.trim())
        put("vehicle_no", vehicleNo.trim())
        put("driver_name", driverName.trim())
        put("driver_mobile", driverMobile.trim())
        put("conductor_name", conductorName.trim())
        put("conductor_mobile", conductorMobile.trim())
        put("status", status.trim().ifBlank { "active" })
        if (updatedAt.isNotBlank()) put("updated_at", updatedAt.trim())
    }

    companion object {
        fun fromJson(obj: JSONObject): SyncBusRouteRecord? {
            val code = obj.optString("route_code").ifBlank { obj.optString("routeNo") }.trim()
            if (code.isBlank()) return null
            return SyncBusRouteRecord(
                routeCode = code,
                routeName = obj.optString("route_name").ifBlank { obj.optString("routeName") }.trim(),
                vehicleNo = obj.optString("vehicle_no").ifBlank { obj.optString("busNumber") }.trim(),
                driverName = obj.optString("driver_name").ifBlank { obj.optString("driverName") }.trim(),
                driverMobile = obj.optString("driver_mobile").ifBlank { obj.optString("driverMobile") }.trim(),
                conductorName = obj.optString("conductor_name").ifBlank { obj.optString("conductorName") }.trim(),
                conductorMobile = obj.optString("conductor_mobile").ifBlank { obj.optString("conductorMobile") }.trim(),
                status = obj.optString("status").ifBlank { "active" }.trim(),
                updatedAt = obj.optString("updated_at").ifBlank { obj.optString("updatedAt") }.trim()
            )
        }

        fun fromBusRoute(route: BusRoute, updatedAtIso: String): SyncBusRouteRecord {
            val code = route.routeNo.ifBlank { route.busId }.ifBlank { route.id }.trim()
            return SyncBusRouteRecord(
                routeCode = code,
                routeName = route.routeName.ifBlank { "Route $code" }.trim(),
                vehicleNo = route.busNumber.trim(),
                driverName = route.driverName.trim(),
                driverMobile = route.driverMobile.trim(),
                conductorName = route.conductorName.trim(),
                conductorMobile = route.conductorMobile.trim(),
                status = if (route.active) "active" else "inactive",
                updatedAt = updatedAtIso
            )
        }
    }
}

data class SyncTimetableSlotRecord(
    val session: String,
    val className: String,
    val sectionName: String,
    val dayOfWeek: String,
    val periodNo: Int,
    val subjectName: String,
    val teacherId: String,
    val roomNo: String,
    val updatedAt: String = ""
) {
    val uniqueKey: String
        get() = listOf(
            session.trim().lowercase(Locale.US),
            className.trim().lowercase(Locale.US),
            sectionName.trim().lowercase(Locale.US),
            dayOfWeek.trim().uppercase(Locale.US),
            periodNo.toString()
        ).joinToString("|")

    fun toJson(): JSONObject = JSONObject().apply {
        put("session", session.trim())
        put("class_name", className.trim())
        put("section_name", sectionName.trim())
        put("day_of_week", dayOfWeek.trim())
        put("period_no", periodNo)
        put("subject_name", subjectName.trim())
        put("teacher_id", teacherId.trim())
        put("room_no", roomNo.trim())
        if (updatedAt.isNotBlank()) put("updated_at", updatedAt.trim())
    }

    companion object {
        fun fromJson(obj: JSONObject): SyncTimetableSlotRecord? {
            val className = obj.optString("class_name").ifBlank { obj.optString("className") }.trim()
            val dayOfWeek = obj.optString("day_of_week").ifBlank { obj.optString("dayOfWeek") }.trim()
            val periodNo = if (obj.has("period_no")) obj.optInt("period_no", 0) else obj.optInt("periodNumber", 0)
            if (className.isBlank() || dayOfWeek.isBlank() || periodNo <= 0) return null
            return SyncTimetableSlotRecord(
                session = obj.optString("session").ifBlank { "2026-27" }.trim(),
                className = className,
                sectionName = obj.optString("section_name").ifBlank { obj.optString("section", "A") }.trim(),
                dayOfWeek = dayOfWeek,
                periodNo = periodNo,
                subjectName = obj.optString("subject_name").ifBlank { obj.optString("subjectName") }.trim(),
                teacherId = obj.optString("teacher_id").ifBlank { obj.optString("teacherUserId") }.trim(),
                roomNo = obj.optString("room_no").ifBlank { obj.optString("roomNo") }.trim(),
                updatedAt = obj.optString("updated_at").ifBlank { obj.optString("updatedAt") }.trim()
            )
        }

        fun fromTimetableEntry(
            entry: TimetableEntry,
            session: String,
            updatedAtIso: String
        ): SyncTimetableSlotRecord = SyncTimetableSlotRecord(
            session = session.ifBlank { "2026-27" }.trim(),
            className = entry.className.trim(),
            sectionName = entry.section.ifBlank { "A" }.trim(),
            dayOfWeek = entry.dayOfWeek.trim(),
            periodNo = entry.periodNumber,
            subjectName = entry.subjectName.trim(),
            teacherId = entry.teacherUserId.ifBlank { entry.teacherAuthUid }.trim(),
            roomNo = entry.roomNo.trim(),
            updatedAt = updatedAtIso
        )
    }
}

/**
 * Pure-Kotlin timestamp parser and Last-Write-Wins (LWW) merge utilities.
 */
object HostingerSyncMergeEngine {

    private val TIMESTAMP_PATTERNS = listOf(
        "yyyy-MM-dd'T'HH:mm:ss.SSSSSS'Z'",
        "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
        "yyyy-MM-dd'T'HH:mm:ss'Z'",
        "yyyy-MM-dd'T'HH:mm:ssXXX",
        "yyyy-MM-dd HH:mm:ss",
        "yyyy-MM-dd"
    )

    fun parseTimestampMillis(raw: String?): Long {
        val cleaned = raw?.trim().orEmpty()
        if (cleaned.isBlank()) return 0L
        cleaned.toLongOrNull()?.let { return it }
        for (pattern in TIMESTAMP_PATTERNS) {
            val parsed = runCatching {
                val fmt = SimpleDateFormat(pattern, Locale.US)
                fmt.timeZone = TimeZone.getTimeZone("UTC")
                fmt.isLenient = false
                fmt.parse(cleaned)?.time
            }.getOrNull()
            if (parsed != null) return parsed
        }
        return 0L
    }

    /**
     * Last-Write-Wins merge for `bus_routes` keyed by normalized `route_code`.
     * Remote wins on equal timestamps so authoritative server normalization always converges.
     */
    fun mergeBusRoutes(
        local: List<SyncBusRouteRecord>,
        remote: List<SyncBusRouteRecord>
    ): List<SyncBusRouteRecord> {
        val merged = LinkedHashMap<String, SyncBusRouteRecord>()
        for (item in local) {
            val k = item.uniqueKey
            if (k.isBlank()) continue
            val existing = merged[k]
            if (existing == null || parseTimestampMillis(item.updatedAt) >= parseTimestampMillis(existing.updatedAt)) {
                merged[k] = item
            }
        }
        for (item in remote) {
            val k = item.uniqueKey
            if (k.isBlank()) continue
            val existing = merged[k]
            if (existing == null || parseTimestampMillis(item.updatedAt) >= parseTimestampMillis(existing.updatedAt)) {
                merged[k] = item
            }
        }
        return merged.values.toList()
    }

    /**
     * Last-Write-Wins merge for `timetable_slots` keyed by `session|class_name|section_name|day_of_week|period_no`.
     */
    fun mergeTimetableSlots(
        local: List<SyncTimetableSlotRecord>,
        remote: List<SyncTimetableSlotRecord>
    ): List<SyncTimetableSlotRecord> {
        val merged = LinkedHashMap<String, SyncTimetableSlotRecord>()
        for (item in local) {
            val k = item.uniqueKey
            if (k.isBlank()) continue
            val existing = merged[k]
            if (existing == null || parseTimestampMillis(item.updatedAt) >= parseTimestampMillis(existing.updatedAt)) {
                merged[k] = item
            }
        }
        for (item in remote) {
            val k = item.uniqueKey
            if (k.isBlank()) continue
            val existing = merged[k]
            if (existing == null || parseTimestampMillis(item.updatedAt) >= parseTimestampMillis(existing.updatedAt)) {
                merged[k] = item
            }
        }
        return merged.values.toList()
    }

    /**
     * Builds a normalized `attendance_sessions` JSON payload matching the Hostinger Laravel 12 contract.
     */
    fun buildAttendanceSessionJson(
        sessionId: String,
        dateIso: String,
        className: String,
        section: String,
        totalStudents: Int,
        presentCount: Int,
        absentCount: Int,
        leaveCount: Int,
        markedByUid: String,
        markedByName: String,
        markedByRole: String,
        lockStatus: String,
        approvalStatus: String,
        updatedAtIso: String
    ): JSONObject {
        val cleanId = sessionId.trim()
        val cleanDate = dateIso.trim()
        val cleanClass = className.trim()
        val cleanSection = section.trim().ifBlank { "A" }
        val cleanLock = lockStatus.trim().ifBlank { "DRAFT" }
        val cleanApproval = approvalStatus.trim().ifBlank { "PENDING_APPROVAL" }
        return JSONObject().apply {
            put("id", cleanId)
            put("session_id", cleanId)
            put("external_id", cleanId)
            put("date", cleanDate)
            put("attendance_date", cleanDate)
            put("class_name", cleanClass)
            put("section_name", cleanSection)
            put("total_students", totalStudents)
            put("present_count", presentCount)
            put("absent_count", absentCount)
            put("leave_count", leaveCount)
            put("marked_by_uid", markedByUid.trim())
            put("marked_by_name", markedByName.trim())
            put("marked_by_role", markedByRole.trim())
            put("status", cleanLock)
            put("lock_status", cleanLock)
            put("approval_status", cleanApproval)
            put("updated_at", updatedAtIso.trim())
        }
    }

    /**
     * Builds normalized `attendance_records` JSON payloads for all affected student entries.
     */
    fun buildAttendanceRecordJsons(
        sessionId: String,
        dateIso: String,
        className: String,
        section: String,
        entries: Map<String, String>,
        updatedAtIso: String
    ): List<JSONObject> {
        val cleanSessionId = sessionId.trim()
        val cleanDate = dateIso.trim()
        val cleanClass = className.trim()
        val cleanSection = section.trim().ifBlank { "A" }
        val cleanUpdatedAt = updatedAtIso.trim()
        return entries.entries.mapNotNull { (rawStudentId, rawStatus) ->
            val studentId = rawStudentId.trim()
            if (studentId.isBlank()) return@mapNotNull null
            val normalizedStatus = rawStatus.trim().uppercase(Locale.US).ifBlank { "PRESENT" }
            JSONObject().apply {
                put("id", "${cleanSessionId}_$studentId")
                put("session_id", cleanSessionId)
                put("date", cleanDate)
                put("attendance_date", cleanDate)
                put("class_name", cleanClass)
                put("section_name", cleanSection)
                put("student_id", studentId)
                put("status", normalizedStatus)
                put("updated_at", cleanUpdatedAt)
            }
        }
    }

    fun attendanceSessionKey(obj: JSONObject): String {
        val id = obj.optString("id").ifBlank { obj.optString("session_id") }.ifBlank { obj.optString("external_id") }.trim()
        if (id.isNotBlank()) return id
        val date = obj.optString("date").ifBlank { obj.optString("attendance_date") }.trim()
        val cls = obj.optString("class_name").ifBlank { obj.optString("className") }.trim().lowercase(Locale.US)
        val sec = obj.optString("section_name").ifBlank { obj.optString("section", "A") }.trim().lowercase(Locale.US)
        return listOf(date, cls, sec).filter { it.isNotBlank() }.joinToString("|")
            .ifBlank { obj.toString().hashCode().toString() }
    }

    fun attendanceRecordKey(obj: JSONObject): String {
        val id = obj.optString("id").trim()
        if (id.isNotBlank()) return id
        val sessionId = obj.optString("session_id").trim()
        val studentId = obj.optString("student_id").trim()
        return listOf(sessionId, studentId).filter { it.isNotBlank() }.joinToString("|")
            .ifBlank { obj.toString().hashCode().toString() }
    }

    fun isPushResponseSuccessful(httpCode: Int, okFlag: Boolean): Boolean =
        (httpCode == 200 || httpCode == 201) && okFlag

    fun formatSyncSuccessMessage(pushedTotal: Int, pulledTotal: Int): String =
        "MySQL सिंक सफल: $pushedTotal pushed, $pulledTotal pulled"

    fun mergeAttendanceSessions(
        local: List<JSONObject>,
        remote: List<JSONObject>
    ): List<JSONObject> = mergeJsonByKey(local, remote, ::attendanceSessionKey)

    fun mergeAttendanceRecords(
        local: List<JSONObject>,
        remote: List<JSONObject>
    ): List<JSONObject> = mergeJsonByKey(local, remote, ::attendanceRecordKey)

    private fun mergeJsonByKey(
        local: List<JSONObject>,
        remote: List<JSONObject>,
        keySelector: (JSONObject) -> String
    ): List<JSONObject> {
        fun tsOf(obj: JSONObject): Long =
            parseTimestampMillis(obj.optString("updated_at").ifBlank { obj.optString("updatedAt") })

        val merged = LinkedHashMap<String, JSONObject>()
        for (item in local) {
            val k = keySelector(item)
            val prev = merged[k]
            if (prev == null || tsOf(item) >= tsOf(prev)) {
                merged[k] = item
            }
        }
        for (item in remote) {
            val k = keySelector(item)
            val prev = merged[k]
            if (prev == null || tsOf(item) >= tsOf(prev)) {
                merged[k] = item
            }
        }
        return merged.values.toList()
    }

    /**
     * Generic Last-Write-Wins merge for pull-only modules (`bus_student_assignments`,
     * `counseling_records`) keyed by `id` or composite fallback.
     */
    fun mergeGenericJsonRecords(
        local: List<JSONObject>,
        remote: List<JSONObject>,
        keyFields: List<String> = listOf("id")
    ): List<JSONObject> = mergeJsonByKey(local, remote) { obj ->
        val primary = keyFields.map { obj.optString(it).trim() }.filter { it.isNotBlank() }
        if (primary.isNotEmpty()) primary.joinToString("|")
        else obj.toString().hashCode().toString()
    }
}

/**
 * Crash-safe atomic local JSON cache and pending-push dirty queue for Hostinger MySQL two-way sync.
 * Writes strictly under app-private `filesDir/hostinger_sync_cache/` using `.tmp` + atomic rename,
 * keeping Room schemas untouched and never wiping local cache on failed sync responses.
 */
object HostingerSyncLocalCache {

    private const val CACHE_DIR_NAME = "hostinger_sync_cache"

    private const val FILE_BUS_ROUTES = "bus_routes.json"
    private const val FILE_TIMETABLE_SLOTS = "timetable_slots.json"
    private const val FILE_BUS_ASSIGNMENTS = "bus_student_assignments.json"
    private const val FILE_ATTENDANCE_SESSIONS = "attendance_sessions.json"
    private const val FILE_ATTENDANCE_RECORDS = "attendance_records.json"
    private const val FILE_COUNSELING_RECORDS = "counseling_records.json"
    private const val FILE_SCHOOL_HOLIDAYS = "school_holidays.json"

    private const val FILE_DIRTY_BUS_ROUTES = "dirty_bus_routes.json"
    private const val FILE_DIRTY_TIMETABLE_SLOTS = "dirty_timetable_slots.json"
    private const val FILE_DIRTY_ATTENDANCE_SESSIONS = "dirty_attendance_sessions.json"
    private const val FILE_DIRTY_ATTENDANCE_RECORDS = "dirty_attendance_records.json"
    private const val FILE_DIRTY_SCHOOL_HOLIDAYS = "dirty_school_holidays.json"

    private val fileLock = Any()

    private fun cacheDir(context: Context): File =
        File(context.applicationContext.filesDir, CACHE_DIR_NAME).apply { mkdirs() }

    private fun writeArrayAtomic(dir: File, fileName: String, array: JSONArray) {
        synchronized(fileLock) {
            val target = File(dir, fileName)
            val tmp = File(dir, "$fileName.tmp")
            tmp.writeText(array.toString(), StandardCharsets.UTF_8)
            if (!tmp.renameTo(target)) {
                target.writeText(array.toString(), StandardCharsets.UTF_8)
                runCatching { tmp.delete() }
            }
        }
    }

    private fun readArraySafe(dir: File, fileName: String): JSONArray {
        synchronized(fileLock) {
            val file = File(dir, fileName)
            if (!file.exists()) return JSONArray()
            return runCatching {
                val raw = file.readText(StandardCharsets.UTF_8)
                if (raw.isBlank()) JSONArray() else JSONArray(raw)
            }.getOrDefault(JSONArray())
        }
    }

    fun readBusRoutes(context: Context): List<SyncBusRouteRecord> {
        val arr = readArraySafe(cacheDir(context), FILE_BUS_ROUTES)
        val out = mutableListOf<SyncBusRouteRecord>()
        for (i in 0 until arr.length()) {
            arr.optJSONObject(i)?.let(SyncBusRouteRecord::fromJson)?.let(out::add)
        }
        return out
    }

    fun readTimetableSlots(context: Context): List<SyncTimetableSlotRecord> {
        val arr = readArraySafe(cacheDir(context), FILE_TIMETABLE_SLOTS)
        val out = mutableListOf<SyncTimetableSlotRecord>()
        for (i in 0 until arr.length()) {
            arr.optJSONObject(i)?.let(SyncTimetableSlotRecord::fromJson)?.let(out::add)
        }
        return out
    }

    fun readDirtyBusRoutes(context: Context): List<SyncBusRouteRecord> {
        val arr = readArraySafe(cacheDir(context), FILE_DIRTY_BUS_ROUTES)
        val out = mutableListOf<SyncBusRouteRecord>()
        for (i in 0 until arr.length()) {
            arr.optJSONObject(i)?.let(SyncBusRouteRecord::fromJson)?.let(out::add)
        }
        return out
    }

    fun readDirtyTimetableSlots(context: Context): List<SyncTimetableSlotRecord> {
        val arr = readArraySafe(cacheDir(context), FILE_DIRTY_TIMETABLE_SLOTS)
        val out = mutableListOf<SyncTimetableSlotRecord>()
        for (i in 0 until arr.length()) {
            arr.optJSONObject(i)?.let(SyncTimetableSlotRecord::fromJson)?.let(out::add)
        }
        return out
    }

    private fun readJsonObjects(dir: File, fileName: String): List<JSONObject> {
        val arr = readArraySafe(dir, fileName)
        val out = mutableListOf<JSONObject>()
        for (i in 0 until arr.length()) {
            arr.optJSONObject(i)?.let(out::add)
        }
        return out
    }

    fun readAttendanceSessions(context: Context): List<JSONObject> =
        readJsonObjects(cacheDir(context), FILE_ATTENDANCE_SESSIONS)

    fun readAttendanceRecords(context: Context): List<JSONObject> =
        readJsonObjects(cacheDir(context), FILE_ATTENDANCE_RECORDS)

    fun readDirtyAttendanceSessions(context: Context): List<JSONObject> =
        readJsonObjects(cacheDir(context), FILE_DIRTY_ATTENDANCE_SESSIONS)

    fun readDirtyAttendanceRecords(context: Context): List<JSONObject> =
        readJsonObjects(cacheDir(context), FILE_DIRTY_ATTENDANCE_RECORDS)

    fun readSchoolHolidays(context: Context): List<JSONObject> =
        readJsonObjects(cacheDir(context), FILE_SCHOOL_HOLIDAYS)

    fun readDirtySchoolHolidays(context: Context): List<JSONObject> =
        readJsonObjects(cacheDir(context), FILE_DIRTY_SCHOOL_HOLIDAYS)

    fun readActiveSchoolHolidayDates(context: Context): Set<String> {
        val out = linkedSetOf<String>()
        readSchoolHolidays(context).forEach { obj ->
            if (!obj.optBoolean("is_non_working", true)) return@forEach
            val date = obj.optString("holiday_date")
                .ifBlank { obj.optString("date") }
                .ifBlank { obj.optString("id") }
                .trim()
            if (date.isNotBlank()) out.add(date)
        }
        return out
    }

    private fun schoolHolidayKey(obj: JSONObject): String =
        obj.optString("holiday_date")
            .ifBlank { obj.optString("date") }
            .ifBlank { obj.optString("id") }
            .trim()

    /**
     * Persists the updated holiday set to `school_holidays.json` and enqueues both active
     * holiday rows and tombstones (`is_non_working = false`) for any removed dates so the
     * Hostinger web backend stays consistent with the app's calendar.
     */
    fun enqueueDirtySchoolHolidays(
        context: Context,
        holidayDatesIso: Set<String>,
        updatedAtIso: String
    ) {
        val dir = cacheDir(context)
        val normalizedNext = com.example.util.SchoolHolidayCalendarHelper.normalizeHolidaySet(holidayDatesIso)
        val nextActiveObjs = com.example.util.SchoolHolidayCalendarHelper.buildHolidaySyncObjects(
            holidayDatesIso = normalizedNext,
            updatedAtIso = updatedAtIso
        )
        synchronized(fileLock) {
            val prevActiveDates = linkedSetOf<String>()
            readJsonObjects(dir, FILE_SCHOOL_HOLIDAYS).forEach { obj ->
                if (obj.optBoolean("is_non_working", true)) {
                    schoolHolidayKey(obj).takeIf { it.isNotBlank() }?.let(prevActiveDates::add)
                }
            }
            readJsonObjects(dir, FILE_DIRTY_SCHOOL_HOLIDAYS).forEach { obj ->
                if (obj.optBoolean("is_non_working", true)) {
                    schoolHolidayKey(obj).takeIf { it.isNotBlank() }?.let(prevActiveDates::add)
                }
            }

            val removedDates = prevActiveDates.filter { it !in normalizedNext }.sorted()
            val tombstoneObjs = removedDates.map { dateIso ->
                JSONObject().apply {
                    put("id", dateIso)
                    put("holiday_date", dateIso)
                    put("date", dateIso)
                    put("title", "")
                    put("is_non_working", false)
                    put("updated_at", updatedAtIso.trim())
                }
            }

            val mergedDirty = HostingerSyncMergeEngine.mergeGenericJsonRecords(
                readJsonObjects(dir, FILE_DIRTY_SCHOOL_HOLIDAYS),
                nextActiveObjs + tombstoneObjs,
                keyFields = listOf("holiday_date", "date", "id")
            )
            // Keep dirty queue normalized by holiday date key so a re-added date overwrites its tombstone cleanly.
            val dirtyByKey = LinkedHashMap<String, JSONObject>()
            mergedDirty.forEach { obj ->
                val k = schoolHolidayKey(obj)
                if (k.isNotBlank()) dirtyByKey[k] = obj
            }

            writeArrayAtomic(dir, FILE_SCHOOL_HOLIDAYS, JSONArray().apply { nextActiveObjs.forEach { put(it) } })
            writeArrayAtomic(dir, FILE_DIRTY_SCHOOL_HOLIDAYS, JSONArray().apply { dirtyByKey.values.forEach { put(it) } })
        }
    }

    fun enqueueDirtyBusRoute(context: Context, record: SyncBusRouteRecord) {
        if (record.uniqueKey.isBlank()) return
        val dir = cacheDir(context)
        val updatedDirty = HostingerSyncMergeEngine.mergeBusRoutes(readDirtyBusRoutes(context), listOf(record))
        val updatedCache = HostingerSyncMergeEngine.mergeBusRoutes(readBusRoutes(context), listOf(record))
        writeArrayAtomic(dir, FILE_DIRTY_BUS_ROUTES, JSONArray().apply { updatedDirty.forEach { put(it.toJson()) } })
        writeArrayAtomic(dir, FILE_BUS_ROUTES, JSONArray().apply { updatedCache.forEach { put(it.toJson()) } })
    }

    fun enqueueDirtyTimetableSlot(context: Context, record: SyncTimetableSlotRecord) {
        if (record.uniqueKey.isBlank()) return
        val dir = cacheDir(context)
        val updatedDirty = HostingerSyncMergeEngine.mergeTimetableSlots(readDirtyTimetableSlots(context), listOf(record))
        val updatedCache = HostingerSyncMergeEngine.mergeTimetableSlots(readTimetableSlots(context), listOf(record))
        writeArrayAtomic(dir, FILE_DIRTY_TIMETABLE_SLOTS, JSONArray().apply { updatedDirty.forEach { put(it.toJson()) } })
        writeArrayAtomic(dir, FILE_TIMETABLE_SLOTS, JSONArray().apply { updatedCache.forEach { put(it.toJson()) } })
    }

    /**
     * Enqueues a saved/updated attendance session and its affected student attendance records
     * into both the dirty MySQL push queue and the local offline cache atomically.
     * When [recomputeCountsFromRecords] is true (single-student / QR mark), session totals are
     * recalculated from the merged cached records so untouched students in the same session are preserved.
     */
    fun enqueueDirtyAttendance(
        context: Context,
        sessionObj: JSONObject,
        recordObjs: List<JSONObject>,
        recomputeCountsFromRecords: Boolean = false
    ) {
        val dir = cacheDir(context)
        val sessionId = sessionObj.optString("session_id").ifBlank { sessionObj.optString("id") }.trim()
        if (sessionId.isBlank()) return

        synchronized(fileLock) {
            val updatedRecordCache = HostingerSyncMergeEngine.mergeAttendanceRecords(
                readJsonObjects(dir, FILE_ATTENDANCE_RECORDS),
                recordObjs
            )
            val updatedRecordDirty = HostingerSyncMergeEngine.mergeAttendanceRecords(
                readJsonObjects(dir, FILE_DIRTY_ATTENDANCE_RECORDS),
                recordObjs
            )

            val finalSessionObj = if (recomputeCountsFromRecords) {
                val sessionRecords = updatedRecordCache.filter {
                    it.optString("session_id").trim() == sessionId
                }
                if (sessionRecords.isNotEmpty()) {
                    var present = 0
                    var absent = 0
                    var leave = 0
                    for (rec in sessionRecords) {
                        when (rec.optString("status").trim().uppercase(Locale.US)) {
                            "PRESENT" -> present++
                            "ABSENT" -> absent++
                            "LEAVE" -> leave++
                        }
                    }
                    JSONObject(sessionObj.toString()).apply {
                        put("total_students", sessionRecords.size)
                        put("present_count", present)
                        put("absent_count", absent)
                        put("leave_count", leave)
                    }
                } else {
                    sessionObj
                }
            } else {
                sessionObj
            }

            val updatedSessionCache = HostingerSyncMergeEngine.mergeAttendanceSessions(
                readJsonObjects(dir, FILE_ATTENDANCE_SESSIONS),
                listOf(finalSessionObj)
            )
            val updatedSessionDirty = HostingerSyncMergeEngine.mergeAttendanceSessions(
                readJsonObjects(dir, FILE_DIRTY_ATTENDANCE_SESSIONS),
                listOf(finalSessionObj)
            )

            writeArrayAtomic(dir, FILE_ATTENDANCE_RECORDS, JSONArray().apply { updatedRecordCache.forEach { put(it) } })
            writeArrayAtomic(dir, FILE_DIRTY_ATTENDANCE_RECORDS, JSONArray().apply { updatedRecordDirty.forEach { put(it) } })
            writeArrayAtomic(dir, FILE_ATTENDANCE_SESSIONS, JSONArray().apply { updatedSessionCache.forEach { put(it) } })
            writeArrayAtomic(dir, FILE_DIRTY_ATTENDANCE_SESSIONS, JSONArray().apply { updatedSessionDirty.forEach { put(it) } })
        }
    }

    fun removePushedDirtyItems(
        context: Context,
        pushedBusRouteKeys: Set<String>,
        pushedTimetableKeys: Set<String>,
        pushedAttendanceSessionKeys: Set<String> = emptySet(),
        pushedAttendanceRecordKeys: Set<String> = emptySet(),
        pushedHolidayKeys: Set<String> = emptySet(),
        pushedBusRouteTimestamps: Map<String, Long> = emptyMap(),
        pushedTimetableTimestamps: Map<String, Long> = emptyMap(),
        pushedAttendanceSessionTimestamps: Map<String, Long> = emptyMap(),
        pushedAttendanceRecordTimestamps: Map<String, Long> = emptyMap(),
        pushedHolidayTimestamps: Map<String, Long> = emptyMap()
    ) {
        val dir = cacheDir(context)
        fun shouldRemove(key: String, currentUpdatedAt: String, keys: Set<String>, snapshotTs: Map<String, Long>): Boolean {
            if (key !in keys) return false
            val pushedTs = snapshotTs[key] ?: return true
            val currentTs = HostingerSyncMergeEngine.parseTimestampMillis(currentUpdatedAt)
            return currentTs <= pushedTs
        }
        synchronized(fileLock) {
            if (pushedBusRouteKeys.isNotEmpty()) {
                val remaining = readDirtyBusRoutes(context).filterNot {
                    shouldRemove(it.uniqueKey, it.updatedAt, pushedBusRouteKeys, pushedBusRouteTimestamps)
                }
                writeArrayAtomic(dir, FILE_DIRTY_BUS_ROUTES, JSONArray().apply { remaining.forEach { put(it.toJson()) } })
            }
            if (pushedTimetableKeys.isNotEmpty()) {
                val remaining = readDirtyTimetableSlots(context).filterNot {
                    shouldRemove(it.uniqueKey, it.updatedAt, pushedTimetableKeys, pushedTimetableTimestamps)
                }
                writeArrayAtomic(dir, FILE_DIRTY_TIMETABLE_SLOTS, JSONArray().apply { remaining.forEach { put(it.toJson()) } })
            }
            if (pushedAttendanceSessionKeys.isNotEmpty()) {
                val remaining = readJsonObjects(dir, FILE_DIRTY_ATTENDANCE_SESSIONS).filterNot {
                    shouldRemove(
                        HostingerSyncMergeEngine.attendanceSessionKey(it),
                        it.optString("updated_at").ifBlank { it.optString("updatedAt") },
                        pushedAttendanceSessionKeys,
                        pushedAttendanceSessionTimestamps
                    )
                }
                writeArrayAtomic(dir, FILE_DIRTY_ATTENDANCE_SESSIONS, JSONArray().apply { remaining.forEach { put(it) } })
            }
            if (pushedAttendanceRecordKeys.isNotEmpty()) {
                val remaining = readJsonObjects(dir, FILE_DIRTY_ATTENDANCE_RECORDS).filterNot {
                    shouldRemove(
                        HostingerSyncMergeEngine.attendanceRecordKey(it),
                        it.optString("updated_at").ifBlank { it.optString("updatedAt") },
                        pushedAttendanceRecordKeys,
                        pushedAttendanceRecordTimestamps
                    )
                }
                writeArrayAtomic(dir, FILE_DIRTY_ATTENDANCE_RECORDS, JSONArray().apply { remaining.forEach { put(it) } })
            }
            if (pushedHolidayKeys.isNotEmpty()) {
                val remaining = readJsonObjects(dir, FILE_DIRTY_SCHOOL_HOLIDAYS).filterNot {
                    shouldRemove(
                        schoolHolidayKey(it),
                        it.optString("updated_at").ifBlank { it.optString("updatedAt") },
                        pushedHolidayKeys,
                        pushedHolidayTimestamps
                    )
                }
                writeArrayAtomic(dir, FILE_DIRTY_SCHOOL_HOLIDAYS, JSONArray().apply { remaining.forEach { put(it) } })
            }
        }
    }

    fun mergeAndPersistPulledData(
        context: Context,
        busRoutes: List<SyncBusRouteRecord>,
        timetableSlots: List<SyncTimetableSlotRecord>,
        busAssignments: List<JSONObject>,
        attendanceSessions: List<JSONObject>,
        attendanceRecords: List<JSONObject>,
        counselingRecords: List<JSONObject>,
        schoolHolidays: List<JSONObject> = emptyList()
    ): Map<String, Int> {
        val dir = cacheDir(context)

        val mergedBus = HostingerSyncMergeEngine.mergeBusRoutes(readBusRoutes(context), busRoutes)
        writeArrayAtomic(dir, FILE_BUS_ROUTES, JSONArray().apply { mergedBus.forEach { put(it.toJson()) } })

        val mergedSlots = HostingerSyncMergeEngine.mergeTimetableSlots(readTimetableSlots(context), timetableSlots)
        writeArrayAtomic(dir, FILE_TIMETABLE_SLOTS, JSONArray().apply { mergedSlots.forEach { put(it.toJson()) } })

        val mergedBusAssign = mergeGenericFile(dir, FILE_BUS_ASSIGNMENTS, busAssignments, listOf("id", "student_id", "route_code"))
        val mergedAttSessions = HostingerSyncMergeEngine.mergeAttendanceSessions(
            readJsonObjects(dir, FILE_ATTENDANCE_SESSIONS),
            attendanceSessions
        )
        writeArrayAtomic(dir, FILE_ATTENDANCE_SESSIONS, JSONArray().apply { mergedAttSessions.forEach { put(it) } })
        val mergedAttRecords = HostingerSyncMergeEngine.mergeAttendanceRecords(
            readJsonObjects(dir, FILE_ATTENDANCE_RECORDS),
            attendanceRecords
        )
        writeArrayAtomic(dir, FILE_ATTENDANCE_RECORDS, JSONArray().apply { mergedAttRecords.forEach { put(it) } })
        val mergedCounseling = mergeGenericFile(dir, FILE_COUNSELING_RECORDS, counselingRecords, listOf("id"))

        val mergedHolidaysCount = if (schoolHolidays.isNotEmpty()) {
            val byKey = LinkedHashMap<String, JSONObject>()
            fun tsOf(obj: JSONObject): Long =
                HostingerSyncMergeEngine.parseTimestampMillis(
                    obj.optString("updated_at").ifBlank { obj.optString("updatedAt") }
                )
            readJsonObjects(dir, FILE_SCHOOL_HOLIDAYS).forEach { obj ->
                val k = schoolHolidayKey(obj)
                if (k.isNotBlank()) byKey[k] = obj
            }
            schoolHolidays.forEach { remote ->
                val k = schoolHolidayKey(remote)
                if (k.isBlank()) return@forEach
                val prev = byKey[k]
                if (prev == null || tsOf(remote) >= tsOf(prev)) {
                    byKey[k] = remote
                }
            }
            val activeOnly = byKey.values.filter { it.optBoolean("is_non_working", true) }
            writeArrayAtomic(dir, FILE_SCHOOL_HOLIDAYS, JSONArray().apply { activeOnly.forEach { put(it) } })
            activeOnly.size
        } else {
            readArraySafe(dir, FILE_SCHOOL_HOLIDAYS).length()
        }

        return linkedMapOf(
            "bus_routes" to mergedBus.size,
            "bus_student_assignments" to mergedBusAssign,
            "timetable_slots" to mergedSlots.size,
            "attendance_sessions" to mergedAttSessions.size,
            "attendance_records" to mergedAttRecords.size,
            "counseling_records" to mergedCounseling,
            "school_holidays" to mergedHolidaysCount
        )
    }

    private fun mergeGenericFile(
        dir: File,
        fileName: String,
        remote: List<JSONObject>,
        keyFields: List<String>
    ): Int {
        val existing = readJsonObjects(dir, fileName)
        val merged = HostingerSyncMergeEngine.mergeGenericJsonRecords(existing, remote, keyFields)
        writeArrayAtomic(dir, fileName, JSONArray().apply { merged.forEach { put(it) } })
        return merged.size
    }

    fun getCachedCounts(context: Context): Map<String, Int> {
        val dir = cacheDir(context)
        return linkedMapOf(
            "bus_routes" to readArraySafe(dir, FILE_BUS_ROUTES).length(),
            "bus_student_assignments" to readArraySafe(dir, FILE_BUS_ASSIGNMENTS).length(),
            "timetable_slots" to readArraySafe(dir, FILE_TIMETABLE_SLOTS).length(),
            "attendance_sessions" to readArraySafe(dir, FILE_ATTENDANCE_SESSIONS).length(),
            "attendance_records" to readArraySafe(dir, FILE_ATTENDANCE_RECORDS).length(),
            "counseling_records" to readArraySafe(dir, FILE_COUNSELING_RECORDS).length(),
            "school_holidays" to readArraySafe(dir, FILE_SCHOOL_HOLIDAYS).length()
        )
    }

    fun getPendingPushCount(context: Context): Int =
        readDirtyBusRoutes(context).size +
            readDirtyTimetableSlots(context).size +
            readDirtyAttendanceSessions(context).size +
            readDirtyAttendanceRecords(context).size +
            readDirtySchoolHolidays(context).size
}
