package com.example.util

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import com.example.data.model.Student

/**
 * Pure-Kotlin, zero-dependency ISO/IEC 15417 Code-128B linear barcode encoder & renderer.
 * Produces standard scannable 1D barcodes for official Student ID cards both in Jetpack Compose
 * (via [encodeCode128B]) and in printed/exported PDFs & PNGs (via [renderBarcodeBitmap]).
 */
object BarcodeGenerator {

    // Official ISO/IEC 15417 Code-128 module width patterns (indices 0..106)
    // Each string consists of alternating bar/space module widths summing to 11 (Stop=13).
    private val CODE128_PATTERNS = arrayOf(
        "212222", "222122", "222221", "121223", "121322", "131222", "122213", "122312",
        "132212", "221213", "221312", "231212", "112232", "122132", "122231", "113222",
        "123122", "123221", "223211", "221132", "221231", "213212", "223112", "312131",
        "311222", "321122", "321221", "312212", "322112", "322211", "212123", "212321",
        "232121", "111323", "131123", "131321", "112313", "132113", "132311", "211313",
        "231113", "231311", "112133", "112331", "132131", "113123", "113321", "133121",
        "313121", "211331", "231131", "213113", "213311", "213131", "311123", "311321",
        "331121", "312113", "312311", "332111", "314111", "221411", "431111", "111224",
        "111422", "121124", "121421", "141122", "141221", "112214", "112412", "122114",
        "122411", "142112", "142211", "241211", "221114", "413111", "241112", "134111",
        "111242", "121142", "121241", "114212", "124112", "124211", "411212", "421112",
        "421211", "212141", "214121", "412121", "111143", "111341", "131141", "114113",
        "114311", "411113", "411311", "113141", "114131", "311141", "411131", "211412",
        "211214", "211232", "2331112"
    )

    private const val START_CODE_B = 104
    private const val STOP_CODE = 106
    private const val QUIET_ZONE_MODULES = 10

    /**
     * Builds a canonical, scanner-friendly Student ID barcode string for a student.
     * Prefers Scholar No., PEN, Samagra ID, or a clean Class-Section-Roll/DocId composite.
     */
    fun buildStudentBarcodeValue(student: Student): String {
        val primaryToken = when {
            student.scholarNo.isNotBlank() -> sanitizeCode128Text(student.scholarNo)
            student.penNumber.isNotBlank() -> sanitizeCode128Text(student.penNumber)
            student.samagraId.isNotBlank() -> sanitizeCode128Text(student.samagraId)
            else -> {
                val cls = sanitizeCode128Text(student.className).ifBlank { "0" }
                val sec = sanitizeCode128Text(student.section).ifBlank { "A" }
                val roll = sanitizeCode128Text(student.rollNo).ifBlank {
                    sanitizeCode128Text(student.id).takeLast(6).ifBlank { "001" }
                }
                "$cls$sec-$roll"
            }
        }
        val prefixed = if (primaryToken.startsWith("SVPSV-", ignoreCase = true)) {
            primaryToken.uppercase()
        } else {
            "SVPSV-${primaryToken.uppercase()}"
        }
        return prefixed.take(24)
    }

    fun sanitizeCode128Text(raw: String): String {
        val sb = StringBuilder()
        for (ch in raw.trim()) {
            if (ch.code in 32..126 && (ch.isLetterOrDigit() || ch == '-' || ch == '_' || ch == '/')) {
                sb.append(ch)
            }
        }
        return sb.toString().ifBlank { "SVPSV-0001" }.take(32)
    }

    /**
     * Encodes printable ASCII text (codes 32..126) into a Code-128B boolean module array
     * where `true` = dark bar and `false` = white space, including leading/trailing quiet zones
     * and the mandatory Modulo-103 checksum symbol.
     */
    fun encodeCode128B(rawText: String): BooleanArray {
        val text = rawText.trim().filter { it.code in 32..126 }.ifBlank { "SVPSV-0001" }
        val codes = ArrayList<Int>(text.length + 3)
        codes.add(START_CODE_B)
        var checksum = START_CODE_B
        text.forEachIndexed { idx, ch ->
            val value = ch.code - 32
            codes.add(value)
            checksum += value * (idx + 1)
        }
        codes.add(checksum % 103)
        codes.add(STOP_CODE)

        val totalModules = QUIET_ZONE_MODULES * 2 + codes.sumOf { code ->
            CODE128_PATTERNS[code].sumOf { it - '0' }
        }
        val modules = BooleanArray(totalModules)
        var cursor = QUIET_ZONE_MODULES
        for (code in codes) {
            val pattern = CODE128_PATTERNS[code]
            var isBar = true
            for (digitChar in pattern) {
                val width = digitChar - '0'
                for (i in 0 until width) {
                    if (cursor < modules.size) {
                        modules[cursor++] = isBar
                    }
                }
                isBar = !isBar
            }
        }
        return modules
    }

    /**
     * Renders a crisp, high-contrast black-on-white Code-128B barcode [Bitmap].
     */
    fun renderBarcodeBitmap(
        rawText: String,
        widthPx: Int = 640,
        heightPx: Int = 140
    ): Bitmap {
        val modules = encodeCode128B(rawText)
        val safeW = widthPx.coerceAtLeast(modules.size)
        val safeH = heightPx.coerceAtLeast(48)
        val bitmap = Bitmap.createBitmap(safeW, safeH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.WHITE)
        val paint = Paint().apply {
            color = Color.BLACK
            style = Paint.Style.FILL
            isAntiAlias = false
        }
        val moduleWidth = safeW.toFloat() / modules.size.toFloat()
        var i = 0
        while (i < modules.size) {
            if (modules[i]) {
                val start = i
                while (i < modules.size && modules[i]) i++
                val left = start * moduleWidth
                val right = i * moduleWidth
                canvas.drawRect(left, 0f, right, safeH.toFloat(), paint)
            } else {
                i++
            }
        }
        return bitmap
    }
}
