package com.example.util

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import com.example.R
import com.example.data.model.SCHOOL_FULL_NAME_EN
import com.example.data.model.SCHOOL_FULL_NAME_HI
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class BirthdayPosterTheme(
    val labelHi: String,
    val labelEn: String
) {
    ELEGANT_SCHOOL("रॉयल स्कूल उत्सव", "Elegant School Celebration"),
    BALLOONS_CONFETTI("रंगीन गुब्बारे व उत्सव", "Colorful Balloons & Confetti"),
    PREMIUM_FLORAL("प्रीमियम फ्लोरल", "Premium Floral"),
    MODERN_GRADIENT("मॉडर्न ग्रेडिएंट", "Modern Gradient"),
    MINIMAL_PROFESSIONAL("मिनिमल प्रोफेशनल", "Minimal Professional"),
    KIDS_CARTOON("बाल उत्सव कार्टून", "Children's Cartoon Celebration")
}

enum class BirthdayPosterLayout(
    val widthPx: Int,
    val heightPx: Int,
    val labelHi: String,
    val labelEn: String
) {
    PORTRAIT(1080, 1350, "पोर्ट्रेट (4:5)", "Portrait (1080×1350)"),
    SQUARE(1080, 1080, "वर्गाकार (1:1)", "Square (1080×1080)")
}

private data class PosterPalette(
    val gradStart: Int,
    val gradMid: Int,
    val gradEnd: Int,
    val frameOuter: Int,
    val frameInner: Int,
    val ribbonStart: Int,
    val ribbonEnd: Int,
    val nameColor: Int,
    val subtitleColor: Int,
    val cardBg: Int,
    val cardBorder: Int,
    val bodyText: Int,
    val footerTitle: Int,
    val footerSub: Int,
    val headerBg: Int,
    val headerTitle: Int,
    val headerSub: Int
)

/**
 * Generates high-resolution Birthday Wish Posters (Portrait 1080×1350 or Square 1080×1080 PNG).
 *
 * STRICT BRANDING & PHOTO INTEGRITY RULES:
 * 1. Displays the official school logo (`R.drawable.img_school_logo`) EXACTLY ONCE per poster.
 *    Never draws a second banner logo, duplicate crest, or watermark logo.
 * 2. Preserves actual uploaded student/teacher/staff photos untouched (no AI face distortion).
 *    When no photo exists, renders clean festive typography & decorative monogram only.
 * 3. Supports 6 distinct visual styles, Hindi/English/Bilingual wishes, privacy-safe DOB,
 *    and Principal / School Family signature line.
 */
object BirthdayPosterGenerator {

    /** Contract guarantee: exactly ONE official school logo rendered per poster. */
    const val LOGOS_DRAWN_PER_POSTER: Int = 1

    fun generatePoster(
        context: Context,
        celebrant: BirthdayCelebrant,
        wishMessage: String,
        schoolName: String = SCHOOL_FULL_NAME_HI,
        language: BirthdayMessageLanguage = BirthdayMessageLanguage.BILINGUAL,
        theme: BirthdayPosterTheme = if (celebrant.category == BirthdayCelebrantCategory.STUDENT) {
            BirthdayPosterTheme.ELEGANT_SCHOOL
        } else {
            BirthdayPosterTheme.MINIMAL_PROFESSIONAL
        },
        layout: BirthdayPosterLayout = BirthdayPosterLayout.PORTRAIT,
        signatureLine: String = "प्राचार्य एवं विद्यालय परिवार • Principal & School Family",
        revealFullBirthYear: Boolean = false
    ): Result<ExportedArtifact> = runCatching {
        val posterW = layout.widthPx
        val posterH = layout.heightPx
        val isSquare = layout == BirthdayPosterLayout.SQUARE
        val palette = paletteFor(theme)

        val bitmap = Bitmap.createBitmap(posterW, posterH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        // 1. Background gradient
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, posterW.toFloat(), posterH.toFloat(),
                intArrayOf(palette.gradStart, palette.gradMid, palette.gradEnd),
                floatArrayOf(0f, 0.52f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, posterW.toFloat(), posterH.toFloat(), bgPaint)

        // 2. Style-specific decorative artwork (balloons, florals, stars, bokeh)
        drawThemeDecorations(canvas, theme, posterW.toFloat(), posterH.toFloat())

        // 3. Double ornamental border frame
        val outerBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.frameOuter
            style = Paint.Style.STROKE
            strokeWidth = 6f
        }
        val innerBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.frameInner
            style = Paint.Style.STROKE
            strokeWidth = 2f
        }
        canvas.drawRoundRect(RectF(26f, 26f, posterW - 26f, posterH - 26f), 32f, 32f, outerBorder)
        canvas.drawRoundRect(RectF(40f, 40f, posterW - 40f, posterH - 40f), 24f, 24f, innerBorder)

        // 4. Official School Header Card — EXACTLY ONE SCHOOL LOGO (`img_school_logo`)
        val headerH = if (isSquare) 136f else 152f
        val headerRect = RectF(64f, 58f, posterW - 64f, 58f + headerH)
        canvas.drawRoundRect(headerRect, 22f, 22f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = palette.headerBg })

        val singleCrestBmp = runCatching {
            BitmapFactory.decodeResource(context.resources, R.drawable.img_school_logo)
        }.getOrNull()

        val crestSize = if (isSquare) 104f else 118f
        val crestTop = headerRect.top + (headerH - crestSize) / 2f
        if (singleCrestBmp != null) {
            val crestRect = RectF(84f, crestTop, 84f + crestSize, crestTop + crestSize)
            canvas.drawBitmap(
                singleCrestBmp,
                null,
                crestRect,
                Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
            )
            singleCrestBmp.recycle()
        }

        // Clean school name typography beside the single crest (NO second logo!)
        val headerTextX = if (singleCrestBmp != null) 84f + crestSize + 20f else 88f
        val headerTextW = (headerRect.right - 22f - headerTextX).toInt()
        val schoolTitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.headerTitle
            textSize = if (isSquare) 29f else 32f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val schoolSubPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.headerSub
            textSize = if (isSquare) 19f else 21f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val titleEndY = drawWrapped(
            canvas,
            schoolName.ifBlank { SCHOOL_FULL_NAME_HI },
            schoolTitlePaint,
            headerTextX,
            headerRect.top + if (isSquare) 24f else 28f,
            headerTextW,
            Layout.Alignment.ALIGN_CENTER
        )
        drawWrapped(
            canvas,
            "$SCHOOL_FULL_NAME_EN • DISE: 23220617504",
            schoolSubPaint,
            headerTextX,
            titleEndY + 8f,
            headerTextW,
            Layout.Alignment.ALIGN_CENTER
        )

        // 5. Festive Title Ribbon
        val ribbonTop = headerRect.bottom + if (isSquare) 18f else 22f
        val ribbonH = if (isSquare) 74f else 86f
        val ribbonRect = RectF(98f, ribbonTop, posterW - 98f, ribbonTop + ribbonH)
        val ribbonPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                ribbonRect.left, ribbonRect.top, ribbonRect.right, ribbonRect.bottom,
                palette.ribbonStart, palette.ribbonEnd, Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(ribbonRect, 42f, 42f, ribbonPaint)
        val ribbonTitle = when (language) {
            BirthdayMessageLanguage.HINDI -> "🎂 जन्मदिन की हार्दिक शुभकामनाएँ 🎉"
            BirthdayMessageLanguage.ENGLISH -> "🎂 HAPPY BIRTHDAY! 🎉"
            BirthdayMessageLanguage.BILINGUAL -> "🎂 जन्मदिन की हार्दिक शुभकामनाएँ • HAPPY BIRTHDAY 🎉"
        }
        val ribbonTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = when {
                language == BirthdayMessageLanguage.BILINGUAL && isSquare -> 25f
                language == BirthdayMessageLanguage.BILINGUAL -> 28f
                else -> 34f
            }
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        drawWrapped(
            canvas,
            ribbonTitle,
            ribbonTextPaint,
            ribbonRect.left + 18f,
            ribbonRect.top + if (isSquare) 20f else 24f,
            (ribbonRect.width() - 36f).toInt(),
            Layout.Alignment.ALIGN_CENTER
        )

        // 6. Real Saved Photo (Untouched) or Festive Typography Medallion (Never Invented Face)
        val centerX = posterW / 2f
        val photoRadius = if (isSquare) 96f else 124f
        val photoCenterY = ribbonRect.bottom + photoRadius + if (isSquare) 24f else 32f

        canvas.drawCircle(centerX, photoCenterY, photoRadius + 13f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = palette.frameOuter })
        canvas.drawCircle(centerX, photoCenterY, photoRadius + 5f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })

        val photoBmp = BirthdayHelper.decodePhotoBitmap(celebrant.photoBase64)
        if (photoBmp != null) {
            drawCircularBitmap(canvas, photoBmp, centerX, photoCenterY, photoRadius)
            photoBmp.recycle()
        } else {
            val avatarBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    centerX - photoRadius, photoCenterY - photoRadius,
                    centerX + photoRadius, photoCenterY + photoRadius,
                    palette.ribbonStart, palette.ribbonEnd, Shader.TileMode.CLAMP
                )
            }
            canvas.drawCircle(centerX, photoCenterY, photoRadius, avatarBg)
            val initialPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = if (isSquare) 86f else 108f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }
            val initial = celebrant.name.trim().take(1).uppercase(Locale.ROOT).ifBlank { "🎂" }
            val fm = initialPaint.fontMetrics
            val baseline = photoCenterY - (fm.ascent + fm.descent) / 2f
            canvas.drawText(initial, centerX, baseline, initialPaint)
        }

        // 7. Celebrant Name & Role / Class / Privacy-Safe DOB
        val namePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.nameColor
            textSize = if (isSquare) 44f else 50f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val nameEndY = drawWrapped(
            canvas,
            celebrant.name.trim(),
            namePaint,
            80f,
            photoCenterY + photoRadius + if (isSquare) 20f else 24f,
            posterW - 160,
            Layout.Alignment.ALIGN_CENTER
        )

        val subtitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.subtitleColor
            textSize = if (isSquare) 24f else 28f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val safeDob = BirthdayHelper.formatPrivacySafeBirthday(celebrant.dateOfBirth, revealFullBirthYear)
        val dobPart = safeDob.takeIf { it.isNotBlank() }?.let { " • 🎂 $it" }.orEmpty()
        val subEndY = drawWrapped(
            canvas,
            "${celebrant.roleLabel} • ${celebrant.subtitle}$dobPart",
            subtitlePaint,
            84f,
            nameEndY + 6f,
            posterW - 168,
            Layout.Alignment.ALIGN_CENTER
        )

        // 8. Message Card
        val footerReserve = if (isSquare) 114f else 132f
        val cardTop = (subEndY + 18f)
        val cardBottom = posterH - footerReserve
        val msgRect = RectF(70f, cardTop, posterW - 70f, cardBottom)
        canvas.drawRoundRect(msgRect, 26f, 26f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = palette.cardBg })
        canvas.drawRoundRect(
            msgRect,
            26f,
            26f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = palette.cardBorder
                style = Paint.Style.STROKE
                strokeWidth = 3f
            }
        )

        val cleanWish = wishMessage.trim().ifBlank {
            BirthdayHelper.buildBirthdayWishMessage(celebrant, schoolName, language)
        }
        val msgTextSize = when {
            isSquare && cleanWish.length > 340 -> 20f
            isSquare && cleanWish.length > 220 -> 23f
            isSquare -> 26f
            cleanWish.length > 420 -> 24f
            cleanWish.length > 280 -> 27f
            else -> 31f
        }
        val wishPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.bodyText
            textSize = msgTextSize
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        }
        val staticLayout = StaticLayout.Builder.obtain(
            cleanWish, 0, cleanWish.length, wishPaint, (msgRect.width() - 60f).toInt().coerceAtLeast(100)
        )
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setLineSpacing(5f, 1.14f)
            .setIncludePad(false)
            .build()
        val textTop = msgRect.top + ((msgRect.height() - staticLayout.height).coerceAtLeast(16f) / 2f)
        canvas.save()
        canvas.clipRect(msgRect.left + 16f, msgRect.top + 12f, msgRect.right - 16f, msgRect.bottom - 12f)
        canvas.translate(msgRect.left + 30f, textTop.coerceAtLeast(msgRect.top + 16f))
        staticLayout.draw(canvas)
        canvas.restore()

        // 9. Official School Footer & Signature Strip (Typography only — NO second logo!)
        val footerPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.footerTitle
            textSize = if (isSquare) 22f else 24f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val footerSubPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.footerSub
            textSize = if (isSquare) 18f else 20f
        }
        drawWrapped(
            canvas,
            signatureLine.ifBlank { "प्राचार्य एवं विद्यालय परिवार • Principal & School Family" },
            footerPaint,
            64f,
            posterH - footerReserve + 18f,
            posterW - 128,
            Layout.Alignment.ALIGN_CENTER
        )
        drawWrapped(
            canvas,
            "${schoolName.ifBlank { SCHOOL_FULL_NAME_HI }} (शाजापुर, म.प्र.)",
            footerSubPaint,
            64f,
            posterH - footerReserve + 52f,
            posterW - 128,
            Layout.Alignment.ALIGN_CENTER
        )

        val safeName = celebrant.name
            .replace(Regex("[^a-zA-Z0-9\\u0900-\\u097F]+"), "_")
            .trim('_')
            .take(28)
            .ifBlank { "Birthday" }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val fileName = "Birthday_${theme.name}_${layout.name}_${safeName}_$stamp.png"
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(dir, fileName)
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 95, out)
        }
        bitmap.recycle()

        ExportedArtifact(
            file = file,
            displayName = fileName,
            mimeType = "image/png"
        )
    }

    fun sharePosterArtifact(
        context: Context,
        artifact: ExportedArtifact,
        wishMessage: String,
        preferWhatsApp: Boolean = true
    ): Result<Unit> = runCatching {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            artifact.file
        )
        val baseIntent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            if (wishMessage.isNotBlank()) {
                putExtra(Intent.EXTRA_TEXT, wishMessage)
            }
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        if (preferWhatsApp) {
            val pm = context.packageManager
            val waPkg = listOf("com.whatsapp", "com.whatsapp.w4b").firstOrNull { pkg ->
                runCatching { pm.getPackageInfo(pkg, 0) }.isSuccess
            }
            if (waPkg != null) {
                val waIntent = Intent(baseIntent).apply { setPackage(waPkg) }
                if (waIntent.resolveActivity(pm) != null) {
                    context.startActivity(waIntent)
                    return@runCatching
                }
            }
        }

        val chooser = Intent.createChooser(baseIntent, "जन्मदिन पोस्टर शेयर करें / Share Birthday Poster").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    private fun paletteFor(theme: BirthdayPosterTheme): PosterPalette = when (theme) {
        BirthdayPosterTheme.ELEGANT_SCHOOL -> PosterPalette(
            gradStart = Color.rgb(18, 39, 99),
            gradMid = Color.rgb(34, 65, 148),
            gradEnd = Color.rgb(74, 38, 128),
            frameOuter = Color.rgb(245, 198, 72),
            frameInner = Color.argb(170, 255, 224, 130),
            ribbonStart = Color.rgb(245, 158, 11),
            ribbonEnd = Color.rgb(234, 88, 12),
            nameColor = Color.rgb(254, 240, 138),
            subtitleColor = Color.rgb(226, 232, 240),
            cardBg = Color.argb(246, 255, 252, 244),
            cardBorder = Color.rgb(245, 198, 72),
            bodyText = Color.rgb(26, 36, 68),
            footerTitle = Color.rgb(254, 240, 138),
            footerSub = Color.rgb(203, 213, 225),
            headerBg = Color.WHITE,
            headerTitle = Color.rgb(20, 45, 110),
            headerSub = Color.rgb(71, 85, 105)
        )
        BirthdayPosterTheme.BALLOONS_CONFETTI -> PosterPalette(
            gradStart = Color.rgb(14, 116, 144),
            gradMid = Color.rgb(2, 132, 199),
            gradEnd = Color.rgb(124, 58, 237),
            frameOuter = Color.rgb(253, 224, 71),
            frameInner = Color.argb(180, 255, 255, 255),
            ribbonStart = Color.rgb(236, 72, 153),
            ribbonEnd = Color.rgb(249, 115, 22),
            nameColor = Color.WHITE,
            subtitleColor = Color.rgb(254, 249, 195),
            cardBg = Color.argb(248, 255, 255, 255),
            cardBorder = Color.rgb(244, 114, 182),
            bodyText = Color.rgb(30, 41, 59),
            footerTitle = Color.rgb(254, 240, 138),
            footerSub = Color.rgb(241, 245, 249),
            headerBg = Color.WHITE,
            headerTitle = Color.rgb(14, 116, 144),
            headerSub = Color.rgb(71, 85, 105)
        )
        BirthdayPosterTheme.PREMIUM_FLORAL -> PosterPalette(
            gradStart = Color.rgb(253, 242, 248),
            gradMid = Color.rgb(255, 247, 237),
            gradEnd = Color.rgb(252, 231, 243),
            frameOuter = Color.rgb(190, 24, 93),
            frameInner = Color.rgb(217, 119, 6),
            ribbonStart = Color.rgb(190, 24, 93),
            ribbonEnd = Color.rgb(219, 39, 119),
            nameColor = Color.rgb(131, 24, 67),
            subtitleColor = Color.rgb(120, 53, 15),
            cardBg = Color.WHITE,
            cardBorder = Color.rgb(244, 114, 182),
            bodyText = Color.rgb(55, 48, 63),
            footerTitle = Color.rgb(131, 24, 67),
            footerSub = Color.rgb(107, 114, 128),
            headerBg = Color.WHITE,
            headerTitle = Color.rgb(131, 24, 67),
            headerSub = Color.rgb(100, 116, 139)
        )
        BirthdayPosterTheme.MODERN_GRADIENT -> PosterPalette(
            gradStart = Color.rgb(15, 23, 42),
            gradMid = Color.rgb(17, 94, 89),
            gradEnd = Color.rgb(49, 46, 129),
            frameOuter = Color.rgb(45, 212, 191),
            frameInner = Color.argb(160, 129, 140, 248),
            ribbonStart = Color.rgb(20, 184, 166),
            ribbonEnd = Color.rgb(99, 102, 241),
            nameColor = Color.rgb(153, 246, 228),
            subtitleColor = Color.rgb(224, 231, 255),
            cardBg = Color.argb(245, 248, 250, 252),
            cardBorder = Color.rgb(45, 212, 191),
            bodyText = Color.rgb(15, 23, 42),
            footerTitle = Color.rgb(153, 246, 228),
            footerSub = Color.rgb(203, 213, 225),
            headerBg = Color.WHITE,
            headerTitle = Color.rgb(15, 23, 42),
            headerSub = Color.rgb(71, 85, 105)
        )
        BirthdayPosterTheme.MINIMAL_PROFESSIONAL -> PosterPalette(
            gradStart = Color.rgb(248, 250, 252),
            gradMid = Color.rgb(241, 245, 249),
            gradEnd = Color.rgb(226, 232, 240),
            frameOuter = Color.rgb(30, 58, 138),
            frameInner = Color.rgb(148, 163, 184),
            ribbonStart = Color.rgb(30, 58, 138),
            ribbonEnd = Color.rgb(51, 65, 85),
            nameColor = Color.rgb(15, 23, 42),
            subtitleColor = Color.rgb(51, 65, 85),
            cardBg = Color.WHITE,
            cardBorder = Color.rgb(148, 163, 184),
            bodyText = Color.rgb(30, 41, 59),
            footerTitle = Color.rgb(30, 58, 138),
            footerSub = Color.rgb(71, 85, 105),
            headerBg = Color.WHITE,
            headerTitle = Color.rgb(15, 23, 42),
            headerSub = Color.rgb(71, 85, 105)
        )
        BirthdayPosterTheme.KIDS_CARTOON -> PosterPalette(
            gradStart = Color.rgb(254, 240, 138),
            gradMid = Color.rgb(253, 186, 116),
            gradEnd = Color.rgb(249, 168, 212),
            frameOuter = Color.rgb(234, 88, 12),
            frameInner = Color.rgb(14, 165, 233),
            ribbonStart = Color.rgb(239, 68, 68),
            ribbonEnd = Color.rgb(245, 158, 11),
            nameColor = Color.rgb(124, 45, 18),
            subtitleColor = Color.rgb(30, 58, 138),
            cardBg = Color.argb(248, 255, 255, 255),
            cardBorder = Color.rgb(249, 115, 22),
            bodyText = Color.rgb(30, 41, 59),
            footerTitle = Color.rgb(124, 45, 18),
            footerSub = Color.rgb(51, 65, 85),
            headerBg = Color.WHITE,
            headerTitle = Color.rgb(180, 83, 9),
            headerSub = Color.rgb(71, 85, 105)
        )
    }

    private fun drawThemeDecorations(canvas: Canvas, theme: BirthdayPosterTheme, w: Float, h: Float) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        when (theme) {
            BirthdayPosterTheme.BALLOONS_CONFETTI, BirthdayPosterTheme.KIDS_CARTOON -> {
                val balloonSpecs = listOf(
                    Triple(120f, 340f, Color.argb(145, 244, 63, 94)),
                    Triple(180f, 400f, Color.argb(145, 59, 130, 246)),
                    Triple(w - 120f, 350f, Color.argb(145, 234, 179, 8)),
                    Triple(w - 180f, 415f, Color.argb(145, 34, 197, 94))
                )
                val stringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb(110, 255, 255, 255)
                    strokeWidth = 3f
                }
                balloonSpecs.forEach { (bx, by, col) ->
                    paint.color = col
                    canvas.drawOval(RectF(bx - 38f, by - 50f, bx + 38f, by + 50f), paint)
                    canvas.drawLine(bx, by + 50f, bx - 6f, by + 125f, stringPaint)
                }
                val confettiColors = intArrayOf(
                    Color.rgb(253, 224, 71), Color.rgb(251, 146, 60),
                    Color.rgb(244, 114, 182), Color.rgb(56, 189, 248), Color.rgb(74, 222, 128)
                )
                val coords = listOf(
                    95f to 270f, 240f to 360f, w - 240f to 365f, w - 95f to 280f,
                    150f to 580f, w - 150f to 575f, 110f to h - 180f, w - 110f to h - 175f
                )
                coords.forEachIndexed { idx, (x, y) ->
                    paint.color = confettiColors[idx % confettiColors.size]
                    canvas.drawCircle(x, y, if (idx % 2 == 0) 10f else 7f, paint)
                }
            }
            BirthdayPosterTheme.PREMIUM_FLORAL -> {
                val petalColors = intArrayOf(
                    Color.argb(70, 244, 114, 182),
                    Color.argb(60, 251, 146, 60),
                    Color.argb(60, 192, 132, 252)
                )
                val corners = listOf(90f to 290f, w - 90f to 290f, 95f to h - 160f, w - 95f to h - 160f)
                corners.forEachIndexed { cIdx, (cx, cy) ->
                    paint.color = petalColors[cIdx % petalColors.size]
                    for (angle in 0 until 360 step 60) {
                        val rad = Math.toRadians(angle.toDouble())
                        val px = cx + (Math.cos(rad) * 28.0).toFloat()
                        val py = cy + (Math.sin(rad) * 28.0).toFloat()
                        canvas.drawCircle(px, py, 20f, paint)
                    }
                    paint.color = Color.argb(120, 250, 204, 21)
                    canvas.drawCircle(cx, cy, 14f, paint)
                }
            }
            BirthdayPosterTheme.MINIMAL_PROFESSIONAL -> {
                paint.color = Color.argb(24, 30, 58, 138)
                canvas.drawCircle(95f, 340f, 80f, paint)
                canvas.drawCircle(w - 95f, h - 220f, 95f, paint)
            }
            else -> {
                val bokeh = listOf(
                    Triple(110f, 350f, 68f),
                    Triple(w - 110f, 370f, 82f),
                    Triple(140f, 650f, 52f),
                    Triple(w - 140f, 640f, 60f),
                    Triple(120f, h - 150f, 66f),
                    Triple(w - 120f, h - 160f, 72f)
                )
                bokeh.forEachIndexed { idx, (cx, cy, r) ->
                    paint.color = if (idx % 2 == 0) {
                        Color.argb(28, 254, 240, 138)
                    } else {
                        Color.argb(26, 251, 146, 60)
                    }
                    canvas.drawCircle(cx, cy, r, paint)
                }
            }
        }
    }

    private fun drawCircularBitmap(
        canvas: Canvas,
        source: Bitmap,
        cx: Float,
        cy: Float,
        radius: Float
    ) {
        val diameter = radius * 2f
        val scale = maxOf(diameter / source.width.coerceAtLeast(1), diameter / source.height.coerceAtLeast(1))
        val dx = cx - (source.width * scale) / 2f
        val dy = cy - (source.height * scale) / 2f
        val matrix = Matrix().apply {
            setScale(scale, scale)
            postTranslate(dx, dy)
        }
        val shader = BitmapShader(source, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply {
            setLocalMatrix(matrix)
        }
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            this.shader = shader
        }
        canvas.drawCircle(cx, cy, radius, paint)
    }

    private fun drawWrapped(
        canvas: Canvas,
        text: String,
        paint: TextPaint,
        x: Float,
        y: Float,
        width: Int,
        align: Layout.Alignment
    ): Float {
        val safeW = width.coerceAtLeast(40)
        val layout = StaticLayout.Builder.obtain(text, 0, text.length, paint, safeW)
            .setAlignment(align)
            .setIncludePad(false)
            .build()
        canvas.save()
        canvas.translate(x, y)
        layout.draw(canvas)
        canvas.restore()
        return y + layout.height
    }
}
