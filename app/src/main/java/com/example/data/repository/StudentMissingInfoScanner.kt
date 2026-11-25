package com.example.data.repository

import com.example.data.model.MissingFieldFilter
import com.example.data.model.MissingInfoScanReport
import com.example.data.model.Student
import com.example.data.model.StudentMissingInfoItem

/**
 * Pure scanner that evaluates student records fetched from Firestore against critical and
 * secondary completeness rules (Aadhaar number, Mobile number, Samagra ID, APAAR, PEN, Email,
 * UDISE, Education Portal 3.0, photos, and uploaded documents).
 */
object StudentMissingInfoScanner {

    private val allFilters: List<MissingFieldFilter> = MissingFieldFilter.entries

    fun analyze(
        students: List<Student>,
        scannedAtMillis: Long = System.currentTimeMillis()
    ): MissingInfoScanReport {
        if (students.isEmpty()) {
            return MissingInfoScanReport(
                totalScanned = 0,
                studentsWithAnyMissing = 0,
                studentsWithCriticalMissing = 0,
                completeStudentsCount = 0,
                fieldCounts = allFilters.associateWith { 0 },
                items = emptyList(),
                scannedAtMillis = scannedAtMillis
            )
        }

        val counts = allFilters.associateWith { 0 }.toMutableMap()
        val items = mutableListOf<StudentMissingInfoItem>()
        var criticalStudents = 0
        var completeStudents = 0

        students.forEach { student ->
            val missing = allFilters.filter { filter -> filter.matches(student) }
            missing.forEach { filter ->
                counts[filter] = (counts[filter] ?: 0) + 1
            }

            val criticalMissing = missing.filter { it.isCritical }
            if (criticalMissing.isNotEmpty()) criticalStudents++

            val completeness = (((allFilters.size - missing.size) * 100) / allFilters.size)
                .coerceIn(0, 100)

            if (missing.isEmpty()) {
                completeStudents++
            } else {
                items += StudentMissingInfoItem(
                    student = student,
                    missingFields = missing,
                    missingCriticalFields = criticalMissing,
                    completenessPercent = completeness
                )
            }
        }

        val sortedItems = items.sortedWith(
            compareByDescending<StudentMissingInfoItem> { it.missingCriticalFields.size }
                .thenByDescending { it.missingFields.size }
                .thenBy { it.student.className.toIntOrNull() ?: 99 }
                .thenBy { it.student.className }
                .thenBy { it.student.section }
                .thenBy { it.student.rollNo.trim().toIntOrNull() ?: Int.MAX_VALUE }
                .thenBy { it.student.name.lowercase() }
        )

        return MissingInfoScanReport(
            totalScanned = students.size,
            studentsWithAnyMissing = sortedItems.size,
            studentsWithCriticalMissing = criticalStudents,
            completeStudentsCount = completeStudents,
            fieldCounts = counts,
            items = sortedItems,
            scannedAtMillis = scannedAtMillis
        )
    }
}
