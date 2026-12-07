package com.example.util

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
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
import com.example.data.model.StaffRecord
import java.io.File
import java.io.FileOutputStream

/**
 * High-resolution, full-space executive Teacher & Staff ID Card generator (PDF, HD PNG & A4 2x2 Batch).
 * Uses edge-to-edge full card space with BIG bold fonts, large framed staff photo, official SVBP
 * Sandipani School Logo (`R.drawable.img_school_id_emblem`), full School Address, scannable QR code,
 * Code-128B barcode, and Principal signature block.
 */
object StaffIdCardPdfHelper {

    private const val CARD_W = 540
    private const val CARD_H = 820

    private const val COLOR_NAVY = 0xFF0F172A.toInt()
    private const val COLOR_INDIGO_DARK = 0xFF1A237E.toInt()
    private const val COLOR_INDIGO = 0xFF1D4ED8.toInt()
    private const val COLOR_SAFFRON = 0xFFEA580C.toInt()
    private const val COLOR_GOLD = 0xFFF59E0B.toInt()
    private const val COLOR_CREAM_BG = 0xFFFCFBF7.toInt()
    private const val COLOR_PANEL_BG = 0xFFF1F5F9.toInt()
    private const val COLOR_SLATE = 0xFF475569.toInt()
    private const val COLOR_INK = 0xFF0F172A.toInt()
    private const val COLOR_EMERALD = 0xFF15803D.toInt()

    fun generateSingleStaffIdPdf(
        context: Context,
        staff: StaffRecord,
        resolvedPhotoBase64: String = staff.photoBase64,
        schoolNameHi: String = SCHOOL_FULL_NAME_HI,
        schoolNameEn: String = SCHOOL_FULL_NAME_EN,
        schoolAddress: String = SCHOOL_ADDRESS_HI,
        academicSession: String = "2026-27"
    ): Result<ExportedArtifact> = runCatching {
        val doc = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(CARD_W + 40, CARD_H + 40, 1).create()
        val page = doc.startPage(pageInfo)
        val canvas = page.canvas
        canvas.drawColor(Color.WHITE)
        val emblem = loadSchoolLogoBitmap(context)
        drawStaffIdCardOnCanvas(
            canvas = canvas,
            originX = 20f,
            originY = 20f,
            staff = staff,
            photoBase64 = resolvedPhotoBase64,
            emblem = emblem,
            schoolNameHi = schoolNameHi,
            schoolNameEn = schoolNameEn,
            schoolAddress = schoolAddress,
            academicSession = academicSession
        )
        doc.finishPage(page)

        val safeName = staff.fullName.replace(Regex("[^a-zA-Z0-9]+"), "_").trim('_').ifBlank { "Staff" }.take(28)
        val safeCode = staff.employeeCode.replace(Regex("[^a-zA-Z0-9]+"), "_").trim('_').ifBlank { "EMP" }.take(16)
        val fileName = "Staff_IDCard_${safeName}_${safeCode}.pdf"
        val outFile = File(ensureExportDir(context), fileName)
        FileOutputStream(outFile).use { doc.writeTo(it) }
        doc.close()

        ExportedArtifact(
            file = outFile,
            mimeType = "application/pdf",
            displayName = fileName
        )
    }

    fun generateSingleStaffIdPng(
        context: Context,
        staff: StaffRecord,
        resolvedPhotoBase64: String = staff.photoBase64,
        schoolNameHi: String = SCHOOL_FULL_NAME_HI,
        schoolNameEn: String = SCHOOL_FULL_NAME_EN,
        schoolAddress: String = SCHOOL_ADDRESS_HI,
        academicSession: String = "2026-27"
    ): Result<ExportedArtifact> = runCatching {
        val scale = 2
        val bmp = Bitmap.createBitmap(CARD_W * scale, CARD_H * scale, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.scale(scale.toFloat(), scale.toFloat())
        val emblem = loadSchoolLogoBitmap(context)
        drawStaffIdCardOnCanvas(
            canvas = canvas,
            originX = 0f,
            originY = 0f,
            staff = staff,
            photoBase64 = resolvedPhotoBase64,
            emblem = emblem,
            schoolNameHi = schoolNameHi,
            schoolNameEn = schoolNameEn,
            schoolAddress = schoolAddress,
            academicSession = academicSession
        )

        val safeName = staff.fullName.replace(Regex("[^a-zA-Z0-9]+"), "_").trim('_').ifBlank { "Staff" }.take(28)
        val safeCode = staff.employeeCode.replace(Regex("[^a-zA-Z0-9]+"), "_").trim('_').ifBlank { "EMP" }.take(16)
        val fileName = "Staff_IDCard_${safeName}_${safeCode}.png"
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
     * Generates a print-ready A4 Portrait Batch PDF with 4 full-space Teacher/Staff ID Cards per sheet (2x2).
     */
    fun generateBatchStaffIdsPdf(
        context: Context,
        staffList: List<StaffRecord>,
        photoByStaffId: Map<String, String> = emptyMap(),
        batchLabel: String = "All_Staff",
        schoolNameHi: String = SCHOOL_FULL_NAME_HI,
        schoolNameEn: String = SCHOOL_FULL_NAME_EN,
        schoolAddress: String = SCHOOL_ADDRESS_HI,
        academicSession: String = "2026-27"
    ): Result<ExportedArtifact> = runCatching {
        require(staffList.isNotEmpty()) { "ID कार्ड बनाने के लिए कम से कम एक शिक्षक/स्टाफ आवश्यक है।" }
        val doc = PdfDocument()
        val pageWidth = 1190
        val pageHeight = 1760
        val emblem = loadSchoolLogoBitmap(context)

        val chunks = staffList.chunked(4)
        chunks.forEachIndexed { pageIdx, pageStaff ->
            val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageIdx + 1).create()
            val page = doc.startPage(pageInfo)
            val canvas = page.canvas
            canvas.drawColor(Color.WHITE)

            val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = COLOR_SLATE
                textSize = 18f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            canvas.drawText(
                "$schoolNameEn • $schoolAddress — Teacher & Staff ID Cards ($batchLabel) • Page ${pageIdx + 1}/${chunks.size}",
                36f,
                38f,
                titlePaint
            )

            val positions = listOf(
                36f to 64f,
                614f to 64f,
                36f to 914f,
                614f to 914f
            )
            pageStaff.forEachIndexed { idx, member ->
                val (ox, oy) = positions[idx]
                val photo = photoByStaffId[member.id]?.takeIf { it.isNotBlank() } ?: member.photoBase64
                drawStaffIdCardOnCanvas(
                    canvas = canvas,
                    originX = ox,
                    originY = oy,
                    staff = member,
                    photoBase64 = photo,
                    emblem = emblem,
                    schoolNameHi = schoolNameHi,
                    schoolNameEn = schoolNameEn,
                    schoolAddress = schoolAddress,
                    academicSession = academicSession
                )
            }
            doc.finishPage(page)
        }

        val slug = batchLabel.replace(Regex("[^a-zA-Z0-9]+"), "_").trim('_').ifBlank { "Staff" }.take(24)
        val fileName = "Teacher_Staff_ID_Cards_${slug}.pdf"
        val outFile = File(ensureExportDir(context), fileName)
        FileOutputStream(outFile).use { doc.writeTo(it) }
        doc.close()

        ExportedArtifact(
            file = outFile,
            mimeType = "application/pdf",
            displayName = fileName
        )
    }

    fun buildStaffQrPayload(staff: StaffRecord, schoolNameEn: String): String =
        "SVBP_STAFF|ID=${staff.employeeCode.ifBlank { staff.id }}|NAME=${staff.fullName}|ROLE=${staff.role}|DESIG=${staff.designation}|MOB=${staff.mobileNumber}|SCHOOL=${schoolNameEn.take(36)}"

    fun shareArtifact(context: Context, artifact: ExportedArtifact): Result<Unit> = runCatching {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", artifact.file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = artifact.mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, artifact.displayName)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(Intent.createChooser(intent, "शिक्षक / स्टाफ ID कार्ड साझा करें"))
    }

    fun openArtifactPreview(context: Context, artifact: ExportedArtifact): Result<Unit> = runCatching {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", artifact.file)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, artifact.mimeType)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    private fun drawStaffIdCardOnCanvas(
        canvas: Canvas,
        originX: Float,
        originY: Float,
        staff: StaffRecord,
        photoBase64: String,
        emblem: Bitmap?,
        schoolNameHi: String,
        schoolNameEn: String,
        schoolAddress: String,
        academicSession: String
    ) {
        canvas.save()
        canvas.translate(originX, originY)

        val w = CARD_W.toFloat()
        val h = CARD_H.toFloat()
        val cardRect = RectF(0f, 0f, w, h)
        val clipPath = Path().apply { addRoundRect(cardRect, 22f, 22f, Path.Direction.CW) }

        canvas.drawRoundRect(cardRect, 22f, 22f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_CREAM_BG })
        canvas.save()
        canvas.clipPath(clipPath)

        // 1. BOLD FULL-WIDTH SCHOOL HEADER WITH OFFICIAL LOGO & FULL SCHOOL ADDRESS
        val headerH = 166f
        val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, 0f, w, headerH, COLOR_NAVY, COLOR_INDIGO, Shader.TileMode.CLAMP)
        }
        canvas.drawRect(0f, 0f, w, headerH, headerPaint)
        // Gold decorative ribbon under header
        canvas.drawRect(0f, headerH, w, headerH + 9f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_GOLD })

        // Official School Logo Emblem (large crisp circular badge on top-left)
        val logoCx = 66f
        val logoCy = 74f
        canvas.drawCircle(logoCx, logoCy, 48f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_GOLD })
        canvas.drawCircle(logoCx, logoCy, 44f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
        if (emblem != null) {
            val dest = Rect((logoCx - 38).toInt(), (logoCy - 38).toInt(), (logoCx + 38).toInt(), (logoCy + 38).toInt())
            canvas.drawBitmap(emblem, null, dest, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
        }

        // Big School Name (Hindi + English) & School Address
        val schoolHiPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 20.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val schoolEnPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(219, 234, 254)
            textSize = 13.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val addressPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(254, 240, 138)
            textSize = 14f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val cleanHi = schoolNameHi.ifBlank { SCHOOL_FULL_NAME_HI }
        val cleanEn = schoolNameEn.ifBlank { SCHOOL_FULL_NAME_EN }
        val cleanAddr = schoolAddress.ifBlank { SCHOOL_ADDRESS_HI }

        // Wrap Hindi school name gracefully across up to 2 lines so it stays BIG and unclipped
        val hiLines = wrapTextToLines(cleanHi, schoolHiPaint, w - 140f, 2)
        var textY = 44f
        hiLines.forEach { line ->
            canvas.drawText(line, 126f, textY, schoolHiPaint)
            textY += 25f
        }
        canvas.drawText(cleanEn.take(46), 126f, textY + 2f, schoolEnPaint)
        canvas.drawText("पता: ${cleanAddr.take(48)}", 126f, textY + 24f, addressPaint)

        // Official Identity Ribbon Pill
        val roleBannerLabel = if (staff.staffCategory == "TEACHING" || staff.role == "TEACHER" || staff.role == "PRINCIPAL") {
            "OFFICIAL TEACHER / STAFF ID CARD  •  $academicSession"
        } else {
            "OFFICIAL SCHOOL STAFF ID CARD  •  $academicSession"
        }
        val ribbonRect = RectF(18f, headerH + 18f, w - 18f, headerH + 54f)
        canvas.drawRoundRect(ribbonRect, 10f, 10f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_SAFFRON })
        val ribbonTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 15.5f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText(roleBannerLabel, w / 2f, ribbonRect.centerY() + 6f, ribbonTextPaint)

        // 2. LARGE FRAMED PHOTO + BIG BOLD NAME & DESIGNATION SECTION
        val photoTop = headerH + 68f
        val photoW = 196f
        val photoH = 228f
        val photoRect = RectF(22f, photoTop, 22f + photoW, photoTop + photoH)
        canvas.drawRoundRect(
            RectF(photoRect.left - 4f, photoRect.top - 4f, photoRect.right + 4f, photoRect.bottom + 4f),
            16f, 16f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_GOLD }
        )
        canvas.drawRoundRect(photoRect, 14f, 14f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFE0E7FF.toInt() })

        val staffPhoto = decodeBase64Photo(photoBase64)
        if (staffPhoto != null) {
            canvas.save()
            val photoClip = Path().apply { addRoundRect(photoRect, 14f, 14f, Path.Direction.CW) }
            canvas.clipPath(photoClip)
            drawBitmapCenterCrop(canvas, staffPhoto, photoRect)
            canvas.restore()
            staffPhoto.recycle()
        } else {
            val initials = staff.fullName.trim().split(" ")
                .filter { it.isNotBlank() }
                .take(2)
                .joinToString("") { it.first().uppercase() }
                .ifBlank { "ST" }
            val initPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = COLOR_INDIGO_DARK
                textSize = 66f
                textAlign = Paint.Align.CENTER
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            canvas.drawText(initials, photoRect.centerX(), photoRect.centerY() + 22f, initPaint)
        }
        canvas.drawRoundRect(
            photoRect, 14f, 14f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = COLOR_INDIGO_DARK
                style = Paint.Style.STROKE
                strokeWidth = 3f
            }
        )

        // Right of Photo: BIG BOLD Name, Designation Badge, Employee ID & Role
        val infoLeft = photoRect.right + 18f
        val infoW = w - infoLeft - 20f
        val bigNamePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_INDIGO_DARK
            textSize = 29f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val nameLines = wrapTextToLines(staff.fullName.ifBlank { "Staff Member" }, bigNamePaint, infoW, 2)
        var ny = photoTop + 34f
        nameLines.forEach { line ->
            canvas.drawText(line, infoLeft, ny, bigNamePaint)
            ny += 34f
        }

        // Bold Designation Pill
        val desigText = staff.designation.ifBlank { staff.staffRoleEnum.hindiLabel }.take(28)
        val desigRect = RectF(infoLeft, ny - 6f, w - 20f, ny + 30f)
        canvas.drawRoundRect(desigRect, 8f, 8f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_INDIGO })
        val desigPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 16.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText(desigText, infoLeft + 10f, desigRect.centerY() + 6f, desigPaint)

        // Big Employee ID + Blood Group + Class Teacher Status
        val empIdPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_INK
            textSize = 19f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subInfoPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_SLATE
            textSize = 16f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        var sy = desigRect.bottom + 28f
        canvas.drawText("EMP ID: ${staff.employeeCode.ifBlank { "SVBP-STF" }}", infoLeft, sy, empIdPaint)
        sy += 26f
        canvas.drawText("मोबाइल: ${staff.mobileNumber.ifBlank { "—" }}", infoLeft, sy, empIdPaint)
        sy += 26f
        val bloodDob = listOfNotNull(
            staff.bloodGroup.takeIf { it.isNotBlank() }?.let { "Blood: $it" },
            staff.dateOfBirth.takeIf { it.isNotBlank() }?.let { "DOB: $it" }
        ).joinToString(" • ").ifBlank { "सक्रिय स्टाफ (Active)" }
        canvas.drawText(bloodDob.take(30), infoLeft, sy, subInfoPaint)
        if (staff.isClassTeacher && staff.assignedClass.isNotBlank()) {
            sy += 28f
            val ctPill = RectF(infoLeft, sy - 20f, w - 20f, sy + 10f)
            canvas.drawRoundRect(ctPill, 8f, 8f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_EMERALD })
            canvas.drawText("कक्षा शिक्षक: ${staff.assignedClassDisplay}", infoLeft + 10f, ctPill.centerY() + 5f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 15f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            })
        }

        // 3. FULL-WIDTH BOLD DETAILS PANEL (fills middle area cleanly with big legible text)
        val panelTop = photoRect.bottom + 18f
        val panelBottom = h - 178f
        val panelRect = RectF(20f, panelTop, w - 20f, panelBottom)
        canvas.drawRoundRect(panelRect, 14f, 14f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_PANEL_BG })
        canvas.drawRoundRect(panelRect, 14f, 14f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFCBD5E1.toInt()
            style = Paint.Style.STROKE
            strokeWidth = 2f
        })

        val fieldLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_INDIGO_DARK
            textSize = 16.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val fieldValPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_INK
            textSize = 17f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }

        val subjectsText = staff.assignedSubjects.takeIf { it.isNotEmpty() }?.joinToString(", ") ?: staff.department.ifBlank { staff.staffCategoryEnum.hindiLabel }
        val detailRows = listOf(
            "विभाग / विषय:" to subjectsText.take(34),
            "भूमिका (Role):" to staff.staffRoleEnum.hindiLabel.take(32),
            "ईमेल / पोर्टल:" to staff.email.ifBlank { staff.teacherPortalCode.ifBlank { "—" } }.take(34),
            "निवास पता:" to staff.address.ifBlank { "शाजापुर, मध्य प्रदेश" }.take(36),
            "विद्यालय पता:" to cleanAddr.take(38)
        )
        var ry = panelTop + 32f
        val rowStep = ((panelBottom - panelTop - 22f) / detailRows.size).coerceAtLeast(30f)
        detailRows.forEach { (lbl, value) ->
            canvas.drawText(lbl, panelRect.left + 16f, ry, fieldLabelPaint)
            canvas.drawText(value, panelRect.left + 158f, ry, fieldValPaint)
            ry += rowStep
        }

        // 4. BOTTOM VERIFICATION STRIP: QR CODE + BARCODE + PRINCIPAL SIGNATURE + SCHOOL FOOTER
        val footerTop = panelBottom + 14f
        // QR Code box (left)
        val qrSize = 104f
        val qrRect = RectF(22f, footerTop, 22f + qrSize, footerTop + qrSize)
        canvas.drawRoundRect(qrRect, 10f, 10f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
        canvas.drawRoundRect(qrRect, 10f, 10f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_INDIGO_DARK
            style = Paint.Style.STROKE
            strokeWidth = 2f
        })
        val qrMatrix = QrAttendanceHelper.encodeQrMatrix(buildStaffQrPayload(staff, cleanEn))
        val qrRows = qrMatrix.size.coerceAtLeast(1)
        val qrCols = qrMatrix[0].size.coerceAtLeast(1)
        val qrPad = 6f
        val cellW = (qrSize - qrPad * 2) / qrCols.toFloat()
        val cellH = (qrSize - qrPad * 2) / qrRows.toFloat()
        val qrPaint = Paint().apply { color = Color.BLACK }
        for (y in 0 until qrRows) {
            for (x in 0 until qrCols) {
                if (qrMatrix[y][x]) {
                    canvas.drawRect(
                        qrRect.left + qrPad + x * cellW,
                        qrRect.top + qrPad + y * cellH,
                        qrRect.left + qrPad + (x + 1) * cellW + 0.3f,
                        qrRect.top + qrPad + (y + 1) * cellH + 0.3f,
                        qrPaint
                    )
                }
            }
        }

        // Center: Code-128B Barcode
        val barcodeValue = staff.employeeCode.ifBlank { staff.id.take(12) }.ifBlank { "SVBP-STF" }
        val bars = BarcodeGenerator.encodeCode128B(barcodeValue)
        val barLeft = qrRect.right + 16f
        val barWidthTotal = 218f
        val moduleW = barWidthTotal / bars.size.coerceAtLeast(1).toFloat()
        val barTop = footerTop + 14f
        val barBottom = footerTop + 72f
        val barPaint = Paint().apply { color = Color.BLACK }
        for (i in bars.indices) {
            if (bars[i]) {
                val x1 = barLeft + i * moduleW
                canvas.drawRect(x1, barTop, x1 + moduleW + 0.25f, barBottom, barPaint)
            }
        }
        val codeTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_INK
            textSize = 13.5f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.MONOSPACE
        }
        canvas.drawText(barcodeValue, barLeft + barWidthTotal / 2f, barBottom + 18f, codeTextPaint)

        // Right: Principal Signature Block
        val sigLeft = w - 154f
        val sigLineY = footerTop + 72f
        canvas.drawLine(sigLeft, sigLineY, w - 22f, sigLineY, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_INDIGO_DARK
            strokeWidth = 2f
        })
        val sigPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_INDIGO_DARK
            textSize = 14.5f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText("प्राचार्य / Principal", (sigLeft + w - 22f) / 2f, sigLineY + 20f, sigPaint)

        // Bottom Dark-Navy Official School Address Bar
        val bottomBar = RectF(0f, h - 46f, w, h)
        canvas.drawRect(bottomBar, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_NAVY })
        val bottomTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(254, 240, 138)
            textSize = 14f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText("$cleanHi  •  $cleanAddr", w / 2f, h - 17f, bottomTextPaint)

        canvas.restore()

        // Outer crisp royal border
        canvas.drawRoundRect(
            cardRect, 22f, 22f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = COLOR_INDIGO_DARK
                style = Paint.Style.STROKE
                strokeWidth = 4f
            }
        )
        canvas.restore()
    }

    private fun drawBitmapCenterCrop(canvas: Canvas, bmp: Bitmap, dest: RectF) {
        val srcRatio = bmp.width.toFloat() / bmp.height.coerceAtLeast(1).toFloat()
        val dstRatio = dest.width() / dest.height().coerceAtLeast(1f)
        val srcRect = if (srcRatio > dstRatio) {
            val newW = (bmp.height * dstRatio).toInt().coerceIn(1, bmp.width)
            val left = (bmp.width - newW) / 2
            Rect(left, 0, left + newW, bmp.height)
        } else {
            val newH = (bmp.width / dstRatio).toInt().coerceIn(1, bmp.height)
            val top = (bmp.height - newH) / 2
            Rect(0, top, bmp.width, top + newH)
        }
        canvas.drawBitmap(bmp, srcRect, dest, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
    }

    private fun wrapTextToLines(text: String, paint: Paint, maxWidth: Float, maxLines: Int): List<String> {
        val words = text.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        if (words.isEmpty()) return listOf("")
        val lines = mutableListOf<String>()
        var current = ""
        for (word in words) {
            val candidate = if (current.isEmpty()) word else "$current $word"
            if (paint.measureText(candidate) <= maxWidth) {
                current = candidate
            } else {
                if (current.isNotEmpty()) lines.add(current)
                current = word
                if (lines.size == maxLines - 1) break
            }
        }
        if (current.isNotEmpty() && lines.size < maxLines) {
            lines.add(current)
        }
        return lines.ifEmpty { listOf(text.take(28)) }
    }

    private fun loadSchoolLogoBitmap(context: Context): Bitmap? = runCatching {
        BitmapFactory.decodeResource(context.resources, R.drawable.img_school_id_emblem)
            ?: BitmapFactory.decodeResource(context.resources, R.drawable.img_school_logo)
    }.getOrNull()

    private fun decodeBase64Photo(raw: String): Bitmap? {
        if (raw.isBlank()) return null
        return runCatching {
            val clean = raw.substringAfter("base64,", raw).trim()
            val bytes = Base64.decode(clean, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        }.getOrNull()
    }

    private fun ensureExportDir(context: Context): File {
        val dir = File(context.cacheDir, "exports")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }
}
