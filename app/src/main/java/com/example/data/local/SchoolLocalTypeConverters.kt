package com.example.data.local

import androidx.room.TypeConverter

/**
 * Room TypeConverters for list columns in local SQLite entities.
 */
class SchoolLocalTypeConverters {
    private val delimiter = "|||"

    @TypeConverter
    fun fromStringList(values: List<String>?): String {
        if (values.isNullOrEmpty()) return ""
        return values
            .map { it.trim().replace(delimiter, " ") }
            .filter { it.isNotEmpty() }
            .joinToString(delimiter)
    }

    @TypeConverter
    fun toStringList(raw: String?): List<String> {
        if (raw.isNullOrBlank()) return emptyList()
        return raw.split(delimiter)
            .map { it.trim() }
            .filter { it.isNotEmpty() }
    }
}
