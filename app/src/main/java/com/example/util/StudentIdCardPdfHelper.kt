package com.example.util

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.util.Base64
import androidx.core.content.FileProvider
import com.example.R
import com.example.data.model.SCHOOL_ADDRESS_HI
import com.example.data.model.SCHOOL_FULL_NAME_EN
import com.example.data.model.SCHOOL_FULL_NAME_HI
import com.example.data.model.Student
import java.io.File
import java.io.FileOutputStream

/**
 * Generates high-resolution, print-ready Student ID Cards (both Single Student ID Card PDF/PNG
 * and Class Batch A4 PDF with 4 ID cards per sheet) featuring:
 * - Official School Crest Emblem (`R.drawable.img_school_id_emblem`)
 * - Student Photo (or clean monogram fallback)
 * - Brief student details (Name, Father's Name, Class-Section, Roll No., DOB, Blood Group, Mobile, Bus Route)
 * - Scannable Code-128B Barcode & Student ID number
 */
object StudentIdCardPdfHelper {

    private const val CARD_W = 540
    private const val CARD_H = 340

    private const val COLOR_INDIGO_DARK = 0xFF1A237E.toInt()
    private const val COLOR_INDIGO = 0xFF283593.toInt()
    private const val COLOR_SAFFRON = 0xFFEA580C.toInt()
    private const val COLOR_GOLD = 0xFFF59E0B.toInt()
    private const val COLOR_CREAM_BG = 0xFFFCFBF7.toInt()
    private const val COLOR_SLATE = 0xFF475569.toInt()
    private const val COLOR_INK = 0xFF0F172A.toInt()

    fun generateSingleIdCardPdf(
        context: Context,
        student: Student,
        schoolNameHi: String = SCHOOL_FULL_NAME_HI,
        schoolNameEn: String = SCHOOL_FULL_NAME_EN,
        academicSession: String = "2026-27",
        schoolAddress: String = SCHOOL_ADDRESS_HI
    ): Result<ExportedArtifact> = runCatching {
        val doc = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(CARD_W + 40, CARD_H + 40, 1).create()
        val page = doc.startPage(pageInfo)
        val canvas = page.canvas
        canvas.drawColor(Color.WHITE)
        val emblem = loadEmblemBitmap(context)
        drawStudentIdCardOnCanvas(
            canvas = canvas,
            originX = 20f,
            originY = 20f,
            student = student,
            emblem = emblem,
            schoolNameHi = schoolNameHi,
            schoolNameEn = schoolNameEn,
            academicSession = academicSession,
            schoolAddress = schoolAddress
        )
        doc.finishPage(page)

        val safeName = student.name.replace(Regex("[^a-zA-Z0-9]+"), "_").trim('_').ifBlank { "Student" }.take(28)
        val fileName = "IDCard_${safeName}_${student.className}_${student.section}.pdf"
        val outFile = File(ensureExportDir(context), fileName)
        FileOutputStream(outFile).use { doc.writeTo(it) }
        doc.close()

        ExportedArtifact(
            file = outFile,
            mimeType = "application/pdf",
            displayName = fileName
        )
    }

    fun generateSingleIdCardPng(
        context: Context,
        student: Student,
        schoolNameHi: String = SCHOOL_FULL_NAME_HI,
        schoolNameEn: String = SCHOOL_FULL_NAME_EN,
        academicSession: String = "2026-27",
        schoolAddress: String = SCHOOL_ADDRESS_HI
    ): Result<ExportedArtifact> = runCatching {
        val scale = 2
        val bmp = Bitmap.createBitmap(CARD_W * scale, CARD_H * scale, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.scale(scale.toFloat(), scale.toFloat())
        val emblem = loadEmblemBitmap(context)
        drawStudentIdCardOnCanvas(
            canvas = canvas,
            originX = 0f,
            originY = 0f,
            student = student,
            emblem = emblem,
            schoolNameHi = schoolNameHi,
            schoolNameEn = schoolNameEn,
            academicSession = academicSession,
            schoolAddress = schoolAddress
        )

        val safeName = student.name.replace(Regex("[^a-zA-Z0-9]+"), "_").trim('_').ifBlank { "Student" }.take(28)
        val fileName = "IDCard_${safeName}_${student.className}_${student.section}.png"
        val outFile = File(ensureExportDir(context), fileName)
        FileOutputStream(outFile).use { out ->
            bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        bmp.recycle()

        ExportedArtifact(
            file = outFile,
            mimeType = "image/png",
            displayName = fileName
        )
    }

    /**
     * Generates a printable A4 batch PDF with 4 Student ID Cards per page (2x2 grid).
     */
    fun generateBatchIdCardsPdf(
        context: Context,
        students: List<Student>,
        batchLabel: String,
        schoolNameHi: String = SCHOOL_FULL_NAME_HI,
        schoolNameEn: String = SCHOOL_FULL_NAME_EN,
        academicSession: String = "2026-27",
        schoolAddress: String = SCHOOL_ADDRESS_HI
    ): Result<ExportedArtifact> = runCatching {
        require(students.isNotEmpty()) { "ID कार्ड बनाने के लिए कम से कम एक विद्यार्थी आवश्यक है।" }
        val doc = PdfDocument()
        val pageWidth = 1190 // A4 landscape-friendly high-res grid for 2x2 ID cards
        val pageHeight = 842
        val emblem = loadEmblemBitmap(context)

        val chunks = students.chunked(4)
        chunks.forEachIndexed { pageIdx, pageStudents ->
            val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageIdx + 1).create()
            val page = doc.startPage(pageInfo)
            val canvas = page.canvas
            canvas.drawColor(Color.WHITE)

            // Subtle page header
            val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = COLOR_SLATE
                textSize = 14f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            canvas.drawText(
                "$schoolNameEn ($schoolAddress) — Student ID Cards ($batchLabel) • Page ${pageIdx + 1}/${chunks.size}",
                36f,
                34f,
                titlePaint
            )

            val positions = listOf(
                36f to 58f,
                614f to 58f,
                36f to 440f,
                614f to 440f
            )
            pageStudents.forEachIndexed { idx, stu ->
                val (ox, oy) = positions[idx]
                drawStudentIdCardOnCanvas(
                    canvas = canvas,
                    originX = ox,
                    originY = oy,
                    student = stu,
                    emblem = emblem,
                    schoolNameHi = schoolNameHi,
                    schoolNameEn = schoolNameEn,
                    academicSession = academicSession,
                    schoolAddress = schoolAddress
                )
            }
            doc.finishPage(page)
        }

        val slug = batchLabel.replace(Regex("[^a-zA-Z0-9]+"), "_").trim('_').ifBlank { "Class" }.take(24)
        val fileName = "Student_ID_Cards_${slug}.pdf"
        val outFile = File(ensureExportDir(context), fileName)
        FileOutputStream(outFile).use { doc.writeTo(it) }
        doc.close()

        ExportedArtifact(
            file = outFile,
            mimeType = "application/pdf",
            displayName = fileName
        )
    }

    fun shareArtifact(context: Context, artifact: ExportedArtifact): Result<Unit> = runCatching {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            artifact.file
        )
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = artifact.mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, artifact.displayName)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(Intent.createChooser(shareIntent, "विद्यार्थी ID कार्ड साझा करें"))
    }

    fun openArtifactPreview(context: Context, artifact: ExportedArtifact): Result<Unit> = runCatching {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            artifact.file
        )
        val viewIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, artifact.mimeType)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(viewIntent)
    }

    private fun drawStudentIdCardOnCanvas(
        canvas: Canvas,
        originX: Float,
        originY: Float,
        student: Student,
        emblem: Bitmap?,
        schoolNameHi: String,
        schoolNameEn: String,
        academicSession: String,
        schoolAddress: String
    ) {
        canvas.save()
        canvas.translate(originX, originY)

        val cardRect = RectF(0f, 0f, CARD_W.toFloat(), CARD_H.toFloat())
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_CREAM_BG }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_INDIGO
            style = Paint.Style.STROKE
            strokeWidth = 3f
        }
        canvas.drawRoundRect(cardRect, 18f, 18f, bgPaint)

        // Header banner gradient
        val headerRect = RectF(0f, 0f, CARD_W.toFloat(), 92f)
        val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, CARD_W.toFloat(), 92f,
                COLOR_INDIGO_DARK, COLOR_INDIGO, Shader.TileMode.CLAMP
            )
        }
        canvas.save()
        val clipPath = android.graphics.Path().apply {
            addRoundRect(cardRect, 18f, 18f, android.graphics.Path.Direction.CW)
        }
        canvas.clipPath(clipPath)
        canvas.drawRect(headerRect, headerPaint)

        // Gold accent stripe under header
        val stripePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_GOLD }
        canvas.drawRect(0f, 92f, CARD_W.toFloat(), 97f, stripePaint)

        // School Emblem inside white circle
        val emblemCenterX = 44f
        val emblemCenterY = 46f
        val whiteCirclePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        canvas.drawCircle(emblemCenterX, emblemCenterY, 30f, whiteCirclePaint)
        if (emblem != null) {
            val dest = Rect(17, 19, 71, 73)
            canvas.drawBitmap(emblem, null, dest, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
        }

        // School title + official address texts
        val headerTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 14.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val headerSubPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(245, 254, 240, 138)
            textSize = 10.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val badgeTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 9.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText(schoolNameHi.take(46), 82f, 28f, headerTitlePaint)
        canvas.drawText("पता: ${schoolAddress.ifBlank { SCHOOL_ADDRESS_HI }.take(56)}", 82f, 47f, headerSubPaint)

        // "STUDENT IDENTITY CARD" pill
        val pillRect = RectF(82f, 56f, 290f, 76f)
        val pillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_SAFFRON }
        canvas.drawRoundRect(pillRect, 6f, 6f, pillPaint)
        canvas.drawText("STUDENT IDENTITY CARD • $academicSession", 90f, 70f, badgeTextPaint)

        // Student Photo Box (left column)
        val photoRect = RectF(20f, 104f, 128f, 232f)
        val photoBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFE8EAF6.toInt() }
        val photoBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_INDIGO
            style = Paint.Style.STROKE
            strokeWidth = 2f
        }
        canvas.drawRoundRect(photoRect, 10f, 10f, photoBgPaint)

        val studentPhoto = decodeBase64Photo(student.photoBase64)
        if (studentPhoto != null) {
            canvas.save()
            val photoClip = android.graphics.Path().apply {
                addRoundRect(photoRect, 10f, 10f, android.graphics.Path.Direction.CW)
            }
            canvas.clipPath(photoClip)
            val destRect = RectF(photoRect)
            canvas.drawBitmap(studentPhoto, null, destRect, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
            canvas.restore()
            studentPhoto.recycle()
        } else {
            val initials = student.name.trim().split(" ")
                .filter { it.isNotBlank() }
                .take(2)
                .joinToString("") { it.first().uppercase() }
                .ifBlank { "ST" }
            val initPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = COLOR_INDIGO
                textSize = 34f
                textAlign = Paint.Align.CENTER
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            canvas.drawText(initials, photoRect.centerX(), photoRect.centerY() + 12f, initPaint)
        }
        canvas.drawRoundRect(photoRect, 10f, 10f, photoBorderPaint)

        // Brief Student Details (right column)
        val namePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_INDIGO_DARK
            textSize = 18f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_SLATE
            textSize = 11.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_INK
            textSize = 11.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        }

        val leftCol = 144f
        val valCol = 246f
        canvas.drawText(student.name.ifBlank { "Student Name" }.take(30), leftCol, 122f, namePaint)

        val details = buildList {
            add("Class / Roll:" to "Class ${student.className}-${student.section}" + if (student.rollNo.isNotBlank()) "  •  Roll: ${student.rollNo}" else "")
            add("Father's Name:" to student.fatherName.ifBlank { "—" }.take(28))
            val dobAndBlood = listOfNotNull(
                student.dateOfBirth.takeIf { it.isNotBlank() }?.let { "DOB: $it" },
                student.bloodGroup.takeIf { it.isNotBlank() }?.let { "Blood: $it" }
            ).joinToString("  •  ").ifBlank { "—" }
            add("DOB / Blood:" to dobAndBlood)
            add("Mobile No.:" to student.mobileNumber.ifBlank { student.alternateMobile }.ifBlank { "—" })
            val busOrVillage = listOfNotNull(
                student.busRouteNo.takeIf { it.isNotBlank() }?.let { "Bus: $it" },
                student.villageName.takeIf { it.isNotBlank() }
            ).joinToString("  •  ").ifBlank { "Shajapur, M.P." }
            add("Bus / Place:" to busOrVillage.take(30))
        }

        var rowY = 146f
        for ((lbl, v) in details) {
            canvas.drawText(lbl, leftCol, rowY, labelPaint)
            canvas.drawText(v, valCol, rowY, valuePaint)
            rowY += 20f
        }

        // Divider above barcode strip
        val dividerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFCBD5E1.toInt()
            strokeWidth = 1.2f
        }
        canvas.drawLine(20f, 246f, CARD_W - 20f, 246f, dividerPaint)

        // Scannable Attendance QR Code (bottom left)
        val qrPayload = QrAttendanceHelper.buildStudentQrPayload(student)
        val qrBmp = QrAttendanceHelper.renderQrBitmap(qrPayload, 160)
        val qrRect = RectF(20f, 252f, 94f, 326f)
        canvas.drawBitmap(qrBmp, null, qrRect, Paint())
        qrBmp.recycle()

        // Code-128B Scannable Barcode (bottom center)
        val barcodeValue = BarcodeGenerator.buildStudentBarcodeValue(student)
        val barcodeBmp = BarcodeGenerator.renderBarcodeBitmap(barcodeValue, 260, 52)
        canvas.drawBitmap(barcodeBmp, null, RectF(108f, 256f, 356f, 304f), Paint())
        barcodeBmp.recycle()

        val codeTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_INK
            textSize = 10f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        canvas.drawText(barcodeValue, 232f, 321f, codeTextPaint)

        // Principal Signature Line (bottom right)
        val sigLinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_INDIGO
            strokeWidth = 1.2f
        }
        canvas.drawLine(378f, 298f, 518f, 298f, sigLinePaint)
        val sigLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_INDIGO_DARK
            textSize = 10.5f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText("Principal / प्राचार्य", 448f, 314f, sigLabelPaint)
        val cityPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_SLATE
            textSize = 9f
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("Shajapur (M.P.)", 448f, 327f, cityPaint)

        canvas.restore()
        canvas.drawRoundRect(cardRect, 18f, 18f, borderPaint)
        canvas.restore()
    }

    private fun loadEmblemBitmap(context: Context): Bitmap? = runCatching {
        BitmapFactory.decodeResource(context.resources, R.drawable.img_school_id_emblem)
            ?: BitmapFactory.decodeResource(context.resources, R.drawable.img_school_logo)
    }.getOrNull()

    private fun decodeBase64Photo(base64: String): Bitmap? {
        if (base64.isBlank()) return null
        return runCatching {
            val bytes = Base64.decode(base64, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        }.getOrNull()
    }

    private fun ensureExportDir(context: Context): File {
        val dir = File(context.cacheDir, "exports")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }
}
