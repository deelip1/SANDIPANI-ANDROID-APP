package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Pure-Kotlin PowerPoint (.pptx OOXML) & A4 Landscape PDF Slide Deck generator (Admin-Only).
 * Embeds real module UI screenshots into BOTH .pptx (`ppt/media/slide_img_N.jpg` + `<p:pic>`) and PDF pages,
 * renders the 8-step visual workflow diagram, supports Hindi / English / Bilingual versions,
 * and prominently credits Deelip Jaiswal, Madhyamik Shikshak (English), Sandipani Vidyalaya, Shajapur (9993697276).
 */
object AppPresentationPptxGenerator {

    const val MIME_PPTX =
        "application/vnd.openxmlformats-officedocument.presentationml.presentation"
    private const val PPTX_MIME = MIME_PPTX

    private const val SLIDE_WIDTH_EMU = 12192000L   // 13.333 in (16:9 widescreen)
    private const val SLIDE_HEIGHT_EMU = 6858000L   // 7.5 in

    fun buildSlides(ctx: PresentationDeckContext): List<PresentationSlide> =
        AppPresentationSlideContent.buildSlides(ctx)

    fun generatePptxFile(
        context: Context,
        ctx: PresentationDeckContext
    ): Result<ExportedArtifact> = runCatching {
        val slides = buildSlides(ctx)
        val drawableCache = HashMap<Int, ByteArray?>()
        val templateCache = HashMap<String, ByteArray?>()
        val bytes = buildPptxBytesWithSlideProvider(slides, ctx) { slide ->
            if (slide.screenshotTemplateKey.isNotBlank()) {
                templateCache.getOrPut(slide.screenshotTemplateKey) {
                    renderTemplateToJpegBytes(context, slide.screenshotTemplateKey, slide.accentHex)
                }
            } else {
                slide.moduleDrawableRes?.let { resId ->
                    drawableCache.getOrPut(resId) { loadCompressedJpegBytes(context, resId, maxDim = 960) }
                }
            }
        }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
        val fileName = "Sandipani_App_Presentation_${ctx.language.fileSuffix}_$stamp.pptx"
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(dir, fileName)
        FileOutputStream(file).use { it.write(bytes) }
        ExportedArtifact(
            file = file,
            displayName = fileName,
            mimeType = PPTX_MIME
        )
    }

    /**
     * Pure-JVM builder so unit tests can verify valid OOXML ZIP structure, embedded media XML,
     * bilingual content, workflow nodes, sub-modules, and creator credit without Android Context.
     */
    fun buildPptxBytes(
        slides: List<PresentationSlide>,
        ctx: PresentationDeckContext = PresentationDeckContext(),
        imageBytesProvider: (Int) -> ByteArray? = { null }
    ): ByteArray = buildPptxBytesWithSlideProvider(slides, ctx) { slide ->
        slide.moduleDrawableRes?.let { resId -> imageBytesProvider(resId) }
    }

    fun buildPptxBytesWithSlideProvider(
        slides: List<PresentationSlide>,
        ctx: PresentationDeckContext = PresentationDeckContext(),
        slideImageProvider: (PresentationSlide) -> ByteArray?
    ): ByteArray {
        val baos = ByteArrayOutputStream()
        val slideImageMap = HashMap<Int, ByteArray>()
        slides.forEachIndexed { idx, slide ->
            if (slide.hasVisualScreenshot) {
                val imgBytes = slideImageProvider(slide)
                if (imgBytes != null && imgBytes.isNotEmpty()) {
                    slideImageMap[idx + 1] = imgBytes
                }
            }
        }

        ZipOutputStream(baos).use { zos ->
            putTextEntry(zos, "[Content_Types].xml", contentTypesXml(slides.size, slideImageMap.isNotEmpty()))
            putTextEntry(zos, "_rels/.rels", rootRelsXml())
            putTextEntry(zos, "docProps/app.xml", appPropsXml(slides.size))
            putTextEntry(zos, "docProps/core.xml", corePropsXml(ctx))
            putTextEntry(zos, "ppt/presentation.xml", presentationXml(slides.size))
            putTextEntry(zos, "ppt/_rels/presentation.xml.rels", presentationRelsXml(slides.size))
            putTextEntry(zos, "ppt/theme/theme1.xml", themeXml())
            putTextEntry(zos, "ppt/slideMasters/slideMaster1.xml", slideMasterXml())
            putTextEntry(zos, "ppt/slideMasters/_rels/slideMaster1.xml.rels", slideMasterRelsXml())
            putTextEntry(zos, "ppt/slideLayouts/slideLayout1.xml", slideLayoutXml())
            putTextEntry(zos, "ppt/slideLayouts/_rels/slideLayout1.xml.rels", slideLayoutRelsXml())

            slides.forEachIndexed { index, slide ->
                val num = index + 1
                val imgBytes = slideImageMap[num]
                if (imgBytes != null) {
                    putBinaryEntry(zos, "ppt/media/slide_img_$num.jpg", imgBytes)
                }
                putTextEntry(
                    zos,
                    "ppt/slides/slide$num.xml",
                    slideXml(slide, num, slides.size, ctx, hasImage = imgBytes != null)
                )
                putTextEntry(
                    zos,
                    "ppt/slides/_rels/slide$num.xml.rels",
                    slideRelsXml(num, hasImage = imgBytes != null)
                )
            }
        }
        return baos.toByteArray()
    }

    /**
     * Generates a magazine-grade A4 Landscape (842 x 595 pt) PDF Slide Deck with real embedded
     * per-module UI screenshots, sub-module chips, per-module 4-step workflow diagrams,
     * official school logo, stakeholder benefits & Deelip Jaiswal credits.
     */
    fun generateSlideDeckPdf(
        context: Context,
        ctx: PresentationDeckContext
    ): Result<ExportedArtifact> = runCatching {
        val slides = buildSlides(ctx)
        val doc = PdfDocument()
        val pageWidth = 842
        val pageHeight = 595
        val drawableCache = HashMap<Int, Bitmap?>()
        val templateCache = HashMap<String, Bitmap?>()
        val schoolLogo = loadScaledBitmap(context, com.example.R.drawable.img_school_logo, maxDim = 180)

        try {
            slides.forEachIndexed { idx, slide ->
                val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, idx + 1).create()
                val page = doc.startPage(pageInfo)
                val bitmap = if (slide.screenshotTemplateKey.isNotBlank()) {
                    templateCache.getOrPut(slide.screenshotTemplateKey) {
                        AppPresentationScreenshotRenderer.renderModuleScreenshot(
                            context = context,
                            templateKey = slide.screenshotTemplateKey,
                            accentHex = slide.accentHex
                        )
                    }
                } else {
                    slide.moduleDrawableRes?.let { resId ->
                        drawableCache.getOrPut(resId) { loadScaledBitmap(context, resId, maxDim = 960) }
                    }
                }
                drawPdfSlide(page.canvas, slide, idx + 1, slides.size, ctx, pageWidth, pageHeight, bitmap, schoolLogo)
                doc.finishPage(page)
            }

            val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
            val fileName = "Sandipani_App_Presentation_${ctx.language.fileSuffix}_$stamp.pdf"
            val dir = File(context.cacheDir, "exports").apply { mkdirs() }
            val file = File(dir, fileName)
            FileOutputStream(file).use { out -> doc.writeTo(out) }

            ExportedArtifact(
                file = file,
                displayName = fileName,
                mimeType = "application/pdf"
            )
        } finally {
            drawableCache.values.forEach { bmp -> if (bmp != null && !bmp.isRecycled) bmp.recycle() }
            templateCache.values.forEach { bmp -> if (bmp != null && !bmp.isRecycled) bmp.recycle() }
            if (schoolLogo != null && !schoolLogo.isRecycled) schoolLogo.recycle()
            doc.close()
        }
    }

    private fun renderTemplateToJpegBytes(context: Context, templateKey: String, accentHex: String): ByteArray? {
        val bmp = runCatching {
            AppPresentationScreenshotRenderer.renderModuleScreenshot(context, templateKey, accentHex)
        }.getOrNull() ?: return null
        return try {
            val out = ByteArrayOutputStream()
            bmp.compress(Bitmap.CompressFormat.JPEG, 86, out)
            out.toByteArray()
        } finally {
            if (!bmp.isRecycled) bmp.recycle()
        }
    }

    private fun loadScaledBitmap(context: Context, resId: Int, maxDim: Int): Bitmap? {
        return runCatching {
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeResource(context.resources, resId, boundsOpts)
            val largest = maxOf(boundsOpts.outWidth, boundsOpts.outHeight)
            var sample = 1
            while (largest / sample > maxDim) sample *= 2
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
            BitmapFactory.decodeResource(context.resources, resId, decodeOpts)
        }.getOrNull()
    }

    private fun loadCompressedJpegBytes(context: Context, resId: Int, maxDim: Int): ByteArray? {
        val bmp = loadScaledBitmap(context, resId, maxDim) ?: return null
        return try {
            val out = ByteArrayOutputStream()
            bmp.compress(Bitmap.CompressFormat.JPEG, 82, out)
            out.toByteArray()
        } finally {
            if (!bmp.isRecycled) bmp.recycle()
        }
    }

    private fun drawPdfSlide(
        canvas: Canvas,
        slide: PresentationSlide,
        slideNum: Int,
        totalSlides: Int,
        ctx: PresentationDeckContext,
        w: Int,
        h: Int,
        moduleBitmap: Bitmap?,
        schoolLogo: Bitmap?
    ) {
        val accent = parseHexColor(slide.accentHex, Color.rgb(30, 58, 138))
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(244, 247, 252) }
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), bgPaint)

        // Header banner
        val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent }
        canvas.drawRect(0f, 0f, w.toFloat(), 112f, headerPaint)

        // Saffron accent stripe
        val goldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(245, 158, 11) }
        canvas.drawRect(0f, 112f, w.toFloat(), 117f, goldPaint)

        // Single official school emblem top-right inside header
        val logoOffsetRight = if (schoolLogo != null) {
            val lRect = RectF(w - 72f, 12f, w - 26f, 58f)
            canvas.drawRoundRect(lRect, 9f, 9f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
            canvas.drawBitmap(
                schoolLogo,
                Rect(0, 0, schoolLogo.width, schoolLogo.height),
                RectF(lRect.left + 3f, lRect.top + 3f, lRect.right - 3f, lRect.bottom - 3f),
                Paint(Paint.FILTER_BITMAP_FLAG)
            )
            56f
        } else 0f

        // Badge pill in header
        val badgeBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(65, 255, 255, 255) }
        canvas.drawRoundRect(RectF(30f, 14f, 470f, 35f), 10f, 10f, badgeBg)

        val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(254, 240, 138)
            textSize = 10.2f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText(slide.badge.take(70), 40f, 28f, badgePaint)

        // Slide counter pill top-right (left of logo)
        val pageChipRight = w - 26f - logoOffsetRight
        val pageChipBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(55, 255, 255, 255) }
        canvas.drawRoundRect(RectF(pageChipRight - 76f, 14f, pageChipRight, 35f), 10f, 10f, pageChipBg)
        val numPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 10.2f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("$slideNum / $totalSlides", pageChipRight - 38f, 28f, numPaint)

        // Title & Subtitle
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 19.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val titleLines = wrapText(slide.title, titlePaint, (w - 84f - logoOffsetRight), maxLines = 2)
        var titleY = 58f
        titleLines.forEach { line ->
            canvas.drawText(line, 32f, titleY, titlePaint)
            titleY += 21f
        }

        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(226, 232, 240)
            textSize = 11f
        }
        val subLine = wrapText(slide.subtitle, subPaint, (w - 64).toFloat(), maxLines = 1).firstOrNull().orEmpty()
        canvas.drawText(subLine, 32f, 103f, subPaint)

        // White content card
        val cardRect = RectF(28f, 128f, w - 28f, h - 62f)
        val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        val cardBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(203, 213, 225)
            style = Paint.Style.STROKE
            strokeWidth = 1.2f
        }
        canvas.drawRoundRect(cardRect, 14f, 14f, cardPaint)
        canvas.drawRoundRect(cardRect, 14f, 14f, cardBorder)

        // Highlight ribbon inside card top
        var contentTop = 142f
        if (slide.highlightStrip.isNotBlank()) {
            val stripBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(239, 246, 255) }
            val stripBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = accent
                style = Paint.Style.STROKE
                strokeWidth = 1f
            }
            val stripRect = RectF(44f, 138f, w - 44f, 163f)
            canvas.drawRoundRect(stripRect, 8f, 8f, stripBg)
            canvas.drawRoundRect(stripRect, 8f, 8f, stripBorder)
            val stripText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = accent
                textSize = 10.4f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            canvas.drawText(slide.highlightStrip.take(102), 54f, 154f, stripText)
            contentTop = 172f
        }

        // Sub-Modules Pill Strip (when present)
        if (slide.subModules.isNotEmpty()) {
            val subLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(51, 65, 85)
                textSize = 9.2f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val chipTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = accent
                textSize = 8.6f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val chipBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(241, 245, 249) }
            val chipStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = accent
                style = Paint.Style.STROKE
                strokeWidth = 0.8f
            }
            var cx = 44f
            canvas.drawText("Sub-Modules:", cx, contentTop + 13f, subLabelPaint)
            cx += 66f
            slide.subModules.take(6).forEach { sub ->
                val shortSub = sub.take(26)
                val tw = chipTextPaint.measureText(shortSub) + 14f
                if (cx + tw < w - 44f) {
                    val chipR = RectF(cx, contentTop, cx + tw, contentTop + 18f)
                    canvas.drawRoundRect(chipR, 9f, 9f, chipBg)
                    canvas.drawRoundRect(chipR, 9f, 9f, chipStroke)
                    canvas.drawText(shortSub, cx + 7f, contentTop + 12.5f, chipTextPaint)
                    cx += tw + 6f
                }
            }
            contentTop += 26f
        }

        // Reserve bottom strip inside card for per-module 4-step workflow bar when present
        val workflowBarReserve = if (slide.moduleWorkflowSteps.isNotEmpty()) 52f else 0f
        val bodyBottomLimit = cardRect.bottom - 10f - workflowBarReserve

        when {
            slide.workflowNodes.isNotEmpty() -> {
                drawWorkflowDiagramPdf(canvas, slide, contentTop, w, cardRect.bottom)
            }
            slide.isCreditsSlide -> {
                drawCreditsCardPdf(canvas, slide, contentTop, w, cardRect.bottom, accent)
            }
            moduleBitmap != null -> {
                // Split layout: left bullets (56%), right framed module screenshot (41%)
                val leftMaxWidth = 425f
                drawBulletsPdf(canvas, slide.bullets, 48f, contentTop, leftMaxWidth, bodyBottomLimit, accent)

                // Screenshot frame on right
                val frameLeft = 490f
                val frameRight = w - 44f
                val frameTop = contentTop - 2f
                val frameW = frameRight - frameLeft
                val maxImgH = (bodyBottomLimit - frameTop - 26f).coerceAtLeast(110f)
                val imgH = (frameW * 0.74f).coerceAtMost(maxImgH)
                val frameRect = RectF(frameLeft, frameTop, frameRight, frameTop + imgH + 24f)

                val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(241, 245, 249) }
                canvas.drawRoundRect(frameRect, 12f, 12f, shadowPaint)
                canvas.drawRoundRect(frameRect, 12f, 12f, cardBorder)

                val imgRect = RectF(frameLeft + 7f, frameTop + 7f, frameRight - 7f, frameTop + imgH)
                val srcRect = Rect(0, 0, moduleBitmap.width, moduleBitmap.height)
                canvas.drawBitmap(moduleBitmap, srcRect, imgRect, Paint(Paint.FILTER_BITMAP_FLAG))

                val capPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.rgb(51, 65, 85)
                    textSize = 9.0f
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                    textAlign = Paint.Align.CENTER
                }
                val caption = slide.screenshotCaption.ifBlank { "Module UI Preview" }
                canvas.drawText(caption.take(52), frameRect.centerX(), frameRect.bottom - 7f, capPaint)
            }
            else -> {
                drawBulletsPdf(canvas, slide.bullets, 48f, contentTop, (w - 110).toFloat(), bodyBottomLimit, accent)
            }
        }

        // Draw Per-Module 4-Step Workflow Flowchart Strip at bottom of module slide
        if (slide.moduleWorkflowSteps.isNotEmpty() && slide.workflowNodes.isEmpty()) {
            drawModuleWorkflowStripPdf(canvas, slide.moduleWorkflowSteps, 44f, bodyBottomLimit + 6f, w - 44f, cardRect.bottom - 8f, accent)
        }

        // Cover slide extra creator credit highlight bar at bottom of card
        if (slide.isCoverSlide) {
            val creditRect = RectF(44f, cardRect.bottom - 44f, 476f, cardRect.bottom - 10f)
            val creditBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(254, 243, 199) }
            val creditStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(217, 119, 6)
                style = Paint.Style.STROKE
                strokeWidth = 1.2f
            }
            canvas.drawRoundRect(creditRect, 8f, 8f, creditBg)
            canvas.drawRoundRect(creditRect, 8f, 8f, creditStroke)
            val cp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(120, 53, 15)
                textSize = 9.8f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            canvas.drawText("Made by: Deelip Jaiswal • Madhyamik Shikshak (English)", creditRect.left + 10f, creditRect.top + 14f, cp)
            canvas.drawText("Sandipani Vidyalaya, Shajapur • Mob: 9993697276", creditRect.left + 10f, creditRect.top + 28f, cp)
        }

        // Footer bar
        val footerBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(15, 23, 42) }
        canvas.drawRect(0f, h - 50f, w.toFloat(), h.toFloat(), footerBg)
        val footerLeft = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(254, 240, 138)
            textSize = 10f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText(AppPresentationSlideContent.creatorFooter(ctx.language).take(105), 30f, h - 29f, footerLeft)
        val footerSub = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(203, 213, 225)
            textSize = 9f
        }
        canvas.drawText("${ctx.schoolNameEn} • Session ${ctx.academicSession} • Admin-Only Official Deck", 30f, h - 13f, footerSub)
    }

    private fun drawBulletsPdf(
        canvas: Canvas,
        bullets: List<String>,
        startX: Float,
        startY: Float,
        maxWidth: Float,
        maxY: Float,
        accentColor: Int
    ) {
        val bulletDot = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentColor }
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(30, 41, 59)
            textSize = if (bullets.size >= 5) 11.8f else 12.6f
        }
        var curY = startY + 11f
        bullets.forEach { bullet ->
            if (curY > maxY - 10f) return@forEach
            canvas.drawCircle(startX + 4f, curY - 4f, 3.6f, bulletDot)
            val lines = wrapText(bullet, textPaint, maxWidth - 20f, maxLines = 3)
            lines.forEach { line ->
                if (curY <= maxY) {
                    canvas.drawText(line, startX + 15f, curY, textPaint)
                    curY += 14.8f
                }
            }
            curY += 6.5f
        }
    }

    private fun drawModuleWorkflowStripPdf(
        canvas: Canvas,
        steps: List<String>,
        left: Float,
        top: Float,
        right: Float,
        bottom: Float,
        accent: Int
    ) {
        val bounded = steps.take(4)
        if (bounded.isEmpty()) return
        val labelW = 68f
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accent
            textSize = 9.2f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText("WORKFLOW", left, top + (bottom - top) * 0.48f, labelPaint)
        canvas.drawText("कार्यप्रणाली", left, top + (bottom - top) * 0.80f, labelPaint)

        val gap = 18f
        val areaLeft = left + labelW
        val boxW = (right - areaLeft - gap * (bounded.size - 1)) / bounded.size
        val boxBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(248, 250, 252) }
        val boxStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accent
            style = Paint.Style.STROKE
            strokeWidth = 1.2f
        }
        val stepText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(15, 23, 42)
            textSize = 8.8f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val arrowP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accent
            textSize = 13f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }

        bounded.forEachIndexed { i, step ->
            val bx = areaLeft + i * (boxW + gap)
            val rect = RectF(bx, top + 2f, bx + boxW, bottom - 2f)
            canvas.drawRoundRect(rect, 8f, 8f, boxBg)
            canvas.drawRoundRect(rect, 8f, 8f, boxStroke)
            val lines = wrapText(step, stepText, boxW - 10f, maxLines = 2)
            var ty = rect.centerY() - if (lines.size > 1) 3f else -3f
            lines.forEach { ln ->
                canvas.drawText(ln, rect.centerX(), ty, stepText)
                ty += 11f
            }
            if (i < bounded.lastIndex) {
                canvas.drawText("→", rect.right + gap / 2f, rect.centerY() + 4f, arrowP)
            }
        }
    }

    private fun drawWorkflowDiagramPdf(
        canvas: Canvas,
        slide: PresentationSlide,
        startY: Float,
        pageW: Int,
        maxY: Float
    ) {
        val nodes = slide.workflowNodes.take(8)
        val marginX = 46f
        val gapX = 18f
        val cols = 4
        val boxW = (pageW - marginX * 2 - gapX * (cols - 1)) / cols
        val boxH = 88f
        val arrowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(100, 116, 139)
            textSize = 16f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }

        nodes.forEachIndexed { i, node ->
            val row = i / cols
            val col = i % cols
            val left = marginX + col * (boxW + gapX)
            val top = startY + row * (boxH + 22f)
            val rect = RectF(left, top, left + boxW, top + boxH)
            val nodeColor = parseHexColor(node.accentHex, Color.rgb(30, 58, 138))

            val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(248, 250, 252) }
            val border = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = nodeColor
                style = Paint.Style.STROKE
                strokeWidth = 1.6f
            }
            canvas.drawRoundRect(rect, 10f, 10f, fill)
            canvas.drawRoundRect(rect, 10f, 10f, border)

            val topBar = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = nodeColor }
            canvas.drawRoundRect(RectF(left, top, left + boxW, top + 24f), 10f, 10f, topBar)
            canvas.drawRect(left, top + 14f, left + boxW, top + 24f, topBar)

            val stepPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 10f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            canvas.drawText("STEP ${node.stepNumber}", left + 8f, top + 16f, stepPaint)

            val titleP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(15, 23, 42)
                textSize = 10.5f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val detailP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(71, 85, 105)
                textSize = 9.2f
            }
            var ty = top + 39f
            wrapText(node.title, titleP, boxW - 14f, maxLines = 2).forEach { line ->
                canvas.drawText(line, left + 7f, ty, titleP)
                ty += 12.5f
            }
            wrapText(node.detail, detailP, boxW - 14f, maxLines = 2).forEach { line ->
                if (ty < rect.bottom - 4f) {
                    canvas.drawText(line, left + 7f, ty, detailP)
                    ty += 11.5f
                }
            }

            if (col < cols - 1) {
                canvas.drawText("→", rect.right + gapX / 2f, rect.centerY() + 5f, arrowPaint)
            }
        }

        // Concise summary bullets below the 2-row workflow chart
        val summaryTop = startY + 2 * boxH + 34f
        if (summaryTop < maxY - 24f) {
            drawBulletsPdf(canvas, slide.bullets.take(3), 46f, summaryTop, (pageW - 96).toFloat(), maxY - 8f, Color.rgb(15, 118, 110))
        }
    }

    private fun drawCreditsCardPdf(
        canvas: Canvas,
        slide: PresentationSlide,
        startY: Float,
        pageW: Int,
        maxY: Float,
        accent: Int
    ) {
        val box = RectF(64f, startY + 8f, pageW - 64f, startY + 178f)
        val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(254, 249, 195) }
        val border = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(217, 119, 6)
            style = Paint.Style.STROKE
            strokeWidth = 2.2f
        }
        canvas.drawRoundRect(box, 16f, 16f, bg)
        canvas.drawRoundRect(box, 16f, 16f, border)

        val headP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(30, 58, 138)
            textSize = 13f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val nameP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(15, 23, 42)
            textSize = 23f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val roleP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(180, 83, 9)
            textSize = 14.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val schoolP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(30, 41, 59)
            textSize = 13.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val mobP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(21, 128, 61)
            textSize = 15f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val cx = box.centerX()
        canvas.drawText("APPLICATION DESIGNED & MADE BY • ऐप निर्माता", cx, box.top + 30f, headP)
        canvas.drawText("Deelip Jaiswal  |  दिलीप जायसवाल", cx, box.top + 66f, nameP)
        canvas.drawText("Madhyamik Shikshak (English) • माध्यमिक शिक्षक (अंग्रेज़ी)", cx, box.top + 96f, roleP)
        canvas.drawText("Sandipani Vidyalaya, Shajapur • सांदीपनि विद्यालय, शाजापुर", cx, box.top + 124f, schoolP)
        canvas.drawText("Mobile / संपर्क: 9993697276", cx, box.top + 154f, mobP)

        drawBulletsPdf(canvas, slide.bullets, 68f, box.bottom + 14f, (pageW - 136).toFloat(), maxY - 8f, accent)
    }

    private fun wrapText(text: String, paint: Paint, maxWidth: Float, maxLines: Int = 4): List<String> {
        val words = text.trim().split(Regex("\\s+"))
        if (words.isEmpty()) return emptyList()
        val lines = mutableListOf<String>()
        var current = StringBuilder()
        for (word in words) {
            val candidate = if (current.isEmpty()) word else "$current $word"
            if (paint.measureText(candidate) <= maxWidth) {
                current = StringBuilder(candidate)
            } else {
                if (current.isNotEmpty()) lines.add(current.toString())
                current = StringBuilder(word)
                if (lines.size >= maxLines) break
            }
        }
        if (current.isNotEmpty() && lines.size < maxLines) {
            lines.add(current.toString())
        }
        return lines
    }

    private fun parseHexColor(hex: String, fallback: Int): Int = try {
        Color.parseColor("#${hex.removePrefix("#")}")
    } catch (_: Exception) {
        fallback
    }

    // -------------------------------------------------------------------------
    // OOXML (.pptx) XML Generators with Embedded Module Screenshots (<p:pic>)
    // -------------------------------------------------------------------------

    private fun putTextEntry(zos: ZipOutputStream, path: String, content: String) {
        zos.putNextEntry(ZipEntry(path))
        zos.write(content.toByteArray(Charsets.UTF_8))
        zos.closeEntry()
    }

    private fun putBinaryEntry(zos: ZipOutputStream, path: String, bytes: ByteArray) {
        zos.putNextEntry(ZipEntry(path))
        zos.write(bytes)
        zos.closeEntry()
    }

    private fun xmlEscape(raw: String): String = buildString(raw.length) {
        raw.forEach { ch ->
            when (ch) {
                '&' -> append("&amp;")
                '<' -> append("&lt;")
                '>' -> append("&gt;")
                '"' -> append("&quot;")
                '\'' -> append("&apos;")
                else -> append(ch)
            }
        }
    }

    private fun contentTypesXml(slideCount: Int, hasImages: Boolean): String = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        append("""<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">""")
        append("""<Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>""")
        append("""<Default Extension="xml" ContentType="application/xml"/>""")
        if (hasImages) {
            append("""<Default Extension="jpg" ContentType="image/jpeg"/>""")
            append("""<Default Extension="png" ContentType="image/png"/>""")
        }
        append("""<Override PartName="/ppt/presentation.xml" ContentType="application/vnd.openxmlformats-officedocument.presentationml.presentation.main+xml"/>""")
        append("""<Override PartName="/ppt/slideMasters/slideMaster1.xml" ContentType="application/vnd.openxmlformats-officedocument.presentationml.slideMaster+xml"/>""")
        append("""<Override PartName="/ppt/slideLayouts/slideLayout1.xml" ContentType="application/vnd.openxmlformats-officedocument.presentationml.slideLayout+xml"/>""")
        append("""<Override PartName="/ppt/theme/theme1.xml" ContentType="application/vnd.openxmlformats-officedocument.theme+xml"/>""")
        append("""<Override PartName="/docProps/core.xml" ContentType="application/vnd.openxmlformats-package.core-properties+xml"/>""")
        append("""<Override PartName="/docProps/app.xml" ContentType="application/vnd.openxmlformats-officedocument.extended-properties+xml"/>""")
        for (i in 1..slideCount) {
            append("""<Override PartName="/ppt/slides/slide$i.xml" ContentType="application/vnd.openxmlformats-officedocument.presentationml.slide+xml"/>""")
        }
        append("""</Types>""")
    }

    private fun rootRelsXml(): String = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="ppt/presentation.xml"/>
  <Relationship Id="rId2" Type="http://schemas.openxmlformats.org/package/2006/relationships/metadata/core-properties" Target="docProps/core.xml"/>
  <Relationship Id="rId3" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/extended-properties" Target="docProps/app.xml"/>
</Relationships>"""

    private fun appPropsXml(slideCount: Int): String = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Properties xmlns="http://schemas.openxmlformats.org/officeDocument/2006/extended-properties">
  <Application>Sandipani Vidyalaya Smart School Admin Studio</Application>
  <Slides>$slideCount</Slides>
</Properties>"""

    private fun corePropsXml(ctx: PresentationDeckContext): String = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<cp:coreProperties xmlns:cp="http://schemas.openxmlformats.org/package/2006/metadata/core-properties"
  xmlns:dc="http://purl.org/dc/elements/1.1/">
  <dc:title>${xmlEscape(ctx.schoolNameEn)} — Official Admin App Presentation (${ctx.language.englishLabel})</dc:title>
  <dc:creator>${xmlEscape(AppPresentationSlideContent.CREATOR_CREDIT_EN)}</dc:creator>
  <dc:subject>Admin Presentation • Workflow • Module Screenshots • Stakeholder Benefits</dc:subject>
</cp:coreProperties>"""

    private fun presentationXml(slideCount: Int): String = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        append("""<p:presentation xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships" xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main">""")
        append("""<p:sldMasterIdLst><p:sldMasterId id="2147483648" r:id="rId1"/></p:sldMasterIdLst>""")
        append("""<p:sldIdLst>""")
        for (i in 1..slideCount) {
            append("""<p:sldId id="${255 + i}" r:id="rId${i + 1}"/>""")
        }
        append("""</p:sldIdLst>""")
        append("""<p:sldSz cx="$SLIDE_WIDTH_EMU" cy="$SLIDE_HEIGHT_EMU"/>""")
        append("""<p:notesSz cx="6858000" cy="9144000"/>""")
        append("""</p:presentation>""")
    }

    private fun presentationRelsXml(slideCount: Int): String = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        append("""<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""")
        append("""<Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/slideMaster" Target="slideMasters/slideMaster1.xml"/>""")
        for (i in 1..slideCount) {
            append("""<Relationship Id="rId${i + 1}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/slide" Target="slides/slide$i.xml"/>""")
        }
        append("""</Relationships>""")
    }

    private fun slideMasterXml(): String = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<p:sldMaster xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main"
  xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships"
  xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main">
  <p:cSld>
    <p:bg><p:bgPr><a:solidFill><a:srgbClr val="F4F7FC"/></a:solidFill><a:effectLst/></p:bgPr></p:bg>
    <p:spTree>
      <p:nvGrpSpPr><p:cNvPr id="1" name=""/><p:cNvGrpSpPr/><p:nvPr/></p:nvGrpSpPr>
      <p:grpSpPr><a:xfrm><a:off x="0" y="0"/><a:ext cx="0" cy="0"/><a:chOff x="0" y="0"/><a:chExt cx="0" cy="0"/></a:xfrm></p:grpSpPr>
    </p:spTree>
  </p:cSld>
  <p:clrMap bg1="lt1" tx1="dk1" bg2="lt2" tx2="dk2" accent1="accent1" accent2="accent2" accent3="accent3" accent4="accent4" accent5="accent5" accent6="accent6" hlink="hlink" folHlink="folHlink"/>
  <p:sldLayoutIdLst><p:sldLayoutId id="2147483649" r:id="rId1"/></p:sldLayoutIdLst>
</p:sldMaster>"""

    private fun slideMasterRelsXml(): String = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/slideLayout" Target="../slideLayouts/slideLayout1.xml"/>
  <Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/theme" Target="../theme/theme1.xml"/>
</Relationships>"""

    private fun slideLayoutXml(): String = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<p:sldLayout xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main"
  xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships"
  xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main" type="blank">
  <p:cSld name="Blank">
    <p:spTree>
      <p:nvGrpSpPr><p:cNvPr id="1" name=""/><p:cNvGrpSpPr/><p:nvPr/></p:nvGrpSpPr>
      <p:grpSpPr><a:xfrm><a:off x="0" y="0"/><a:ext cx="0" cy="0"/><a:chOff x="0" y="0"/><a:chExt cx="0" cy="0"/></a:xfrm></p:grpSpPr>
    </p:spTree>
  </p:cSld>
  <p:clrMapOvr><a:masterClrMapping/></p:clrMapOvr>
</p:sldLayout>"""

    private fun slideLayoutRelsXml(): String = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/slideMaster" Target="../slideMasters/slideMaster1.xml"/>
</Relationships>"""

    private fun slideRelsXml(slideNum: Int, hasImage: Boolean): String = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        append("""<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""")
        append("""<Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/slideLayout" Target="../slideLayouts/slideLayout1.xml"/>""")
        if (hasImage) {
            append("""<Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/image" Target="../media/slide_img_$slideNum.jpg"/>""")
        }
        append("""</Relationships>""")
    }

    private fun themeXml(): String = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<a:theme xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main" name="SandipaniTheme">
  <a:themeElements>
    <a:clrScheme name="Sandipani">
      <a:dk1><a:srgbClr val="0F172A"/></a:dk1>
      <a:lt1><a:srgbClr val="FFFFFF"/></a:lt1>
      <a:dk2><a:srgbClr val="1E3A8A"/></a:dk2>
      <a:lt2><a:srgbClr val="F4F7FC"/></a:lt2>
      <a:accent1><a:srgbClr val="1E3A8A"/></a:accent1>
      <a:accent2><a:srgbClr val="F59E0B"/></a:accent2>
      <a:accent3><a:srgbClr val="15803D"/></a:accent3>
      <a:accent4><a:srgbClr val="7C3AED"/></a:accent4>
      <a:accent5><a:srgbClr val="0F766E"/></a:accent5>
      <a:accent6><a:srgbClr val="BE123C"/></a:accent6>
      <a:hlink><a:srgbClr val="1D4ED8"/></a:hlink>
      <a:folHlink><a:srgbClr val="6D28D9"/></a:folHlink>
    </a:clrScheme>
    <a:fontScheme name="SandipaniFonts">
      <a:majorFont><a:latin typeface="Calibri"/><a:ea typeface="Noto Sans Devanagari"/><a:cs typeface="Noto Sans Devanagari"/></a:majorFont>
      <a:minorFont><a:latin typeface="Calibri"/><a:ea typeface="Noto Sans Devanagari"/><a:cs typeface="Noto Sans Devanagari"/></a:minorFont>
    </a:fontScheme>
    <a:fmtScheme name="SandipaniFmt">
      <a:fillStyleLst><a:solidFill><a:schemeClr val="phClr"/></a:solidFill><a:solidFill><a:schemeClr val="phClr"/></a:solidFill><a:solidFill><a:schemeClr val="phClr"/></a:solidFill></a:fillStyleLst>
      <a:lnStyleLst><a:ln w="9525"><a:solidFill><a:schemeClr val="phClr"/></a:solidFill></a:ln><a:ln w="9525"><a:solidFill><a:schemeClr val="phClr"/></a:solidFill></a:ln><a:ln w="9525"><a:solidFill><a:schemeClr val="phClr"/></a:solidFill></a:ln></a:lnStyleLst>
      <a:effectStyleLst><a:effectStyle><a:effectLst/></a:effectStyle><a:effectStyle><a:effectLst/></a:effectStyle><a:effectStyle><a:effectLst/></a:effectStyle></a:effectStyleLst>
      <a:bgFillStyleLst><a:solidFill><a:schemeClr val="phClr"/></a:solidFill><a:solidFill><a:schemeClr val="phClr"/></a:solidFill><a:solidFill><a:schemeClr val="phClr"/></a:solidFill></a:bgFillStyleLst>
    </a:fmtScheme>
  </a:themeElements>
</a:theme>"""

    private fun slideXml(
        slide: PresentationSlide,
        slideNum: Int,
        totalSlides: Int,
        ctx: PresentationDeckContext,
        hasImage: Boolean
    ): String {
        val accent = slide.accentHex.removePrefix("#").ifBlank { "1E3A8A" }
        val hasSubModules = slide.subModules.isNotEmpty()
        val hasModuleWorkflow = slide.moduleWorkflowSteps.isNotEmpty() && slide.workflowNodes.isEmpty()

        val bulletX = 680000L
        val bulletCx = if (hasImage) 6150000L else 10800000L
        val bulletY = when {
            slide.workflowNodes.isNotEmpty() -> 4550000L
            hasSubModules -> 2400000L
            else -> 2100000L
        }
        val bulletCy = when {
            slide.workflowNodes.isNotEmpty() -> 1550000L
            hasModuleWorkflow -> 2880000L
            else -> 3820000L
        }
        val bulletFontSz = if (hasImage || slide.bullets.size >= 5) 1320 else 1550

        val bulletsXml = buildString {
            slide.bullets.forEach { line ->
                append("""<a:p><a:pPr marL="240000" indent="-170000"><a:spcAft><a:spcPts val="550"/></a:spcAft><a:buClr><a:srgbClr val="$accent"/></a:buClr><a:buChar char="•"/></a:pPr><a:r><a:rPr lang="en-IN" sz="$bulletFontSz"><a:solidFill><a:srgbClr val="1E293B"/></a:solidFill></a:rPr><a:t>${xmlEscape(line)}</a:t></a:r></a:p>""")
            }
        }

        val subModulesXml = if (hasSubModules) {
            val joined = "Sub-Modules / उप-मॉड्यूल: " + slide.subModules.joinToString("  •  ")
            rectBoxXml(
                id = 25,
                name = "SubModulesStrip",
                x = 660000L,
                y = 2040000L,
                cx = 10870000L,
                cy = 290000L,
                fillHex = "F1F5F9",
                borderHex = "CBD5E1",
                text = joined,
                textColorHex = "334155",
                fontSize = 1000,
                bold = true
            )
        } else ""

        val workflowShapesXml = buildString {
            if (slide.workflowNodes.isNotEmpty()) {
                val nodes = slide.workflowNodes.take(8)
                val startX = 680000L
                val gapX = 200000L
                val boxW = 2560000L
                val boxH = 1040000L
                nodes.forEachIndexed { idx, node ->
                    val row = idx / 4
                    val col = idx % 4
                    val x = startX + col * (boxW + gapX)
                    val y = 2120000L + row * (boxH + 170000L)
                    val nodeClr = node.accentHex.removePrefix("#")
                    append(
                        rectBoxXml(
                            id = 30 + idx,
                            name = "WorkflowStep${node.stepNumber}",
                            x = x,
                            y = y,
                            cx = boxW,
                            cy = boxH,
                            fillHex = "F8FAFC",
                            borderHex = nodeClr,
                            text = "STEP ${node.stepNumber}: ${node.title}\n${node.detail}",
                            textColorHex = "0F172A",
                            fontSize = 1100,
                            bold = true
                        )
                    )
                }
            } else if (hasModuleWorkflow) {
                val steps = slide.moduleWorkflowSteps.take(4)
                val startX = 660000L
                val gapX = 180000L
                val boxW = (10870000L - gapX * (steps.size - 1)) / steps.size
                val boxY = 5420000L
                val boxH = 560000L
                steps.forEachIndexed { idx, stepText ->
                    val x = startX + idx * (boxW + gapX)
                    append(
                        rectBoxXml(
                            id = 60 + idx,
                            name = "ModuleWorkflow${idx + 1}",
                            x = x,
                            y = boxY,
                            cx = boxW,
                            cy = boxH,
                            fillHex = "F8FAFC",
                            borderHex = accent,
                            text = stepText,
                            textColorHex = accent,
                            fontSize = 1020,
                            bold = true
                        )
                    )
                }
            }
        }

        val picFrameY = if (hasSubModules) 2390000L else 2050000L
        val picFrameH = if (hasModuleWorkflow) 2940000L else 3680000L
        val picImgH = (picFrameH - 420000L).coerceAtLeast(2100000L)

        val pictureXml = if (hasImage) {
            """
            <p:sp>
              <p:nvSpPr><p:cNvPr id="50" name="ScreenshotFrame"/><p:cNvSpPr/><p:nvPr/></p:nvSpPr>
              <p:spPr>
                <a:xfrm><a:off x="7060000" y="$picFrameY"/><a:ext cx="4480000" cy="$picFrameH"/></a:xfrm>
                <a:prstGeom prst="roundRect"><a:avLst/></a:prstGeom>
                <a:solidFill><a:srgbClr val="F1F5F9"/></a:solidFill>
                <a:ln w="12700"><a:solidFill><a:srgbClr val="CBD5E1"/></a:solidFill></a:ln>
              </p:spPr>
            </p:sp>
            <p:pic>
              <p:nvPicPr>
                <p:cNvPr id="51" name="ModuleScreenshot$slideNum"/>
                <p:cNvPicPr><a:picLocks noChangeAspect="1"/></p:cNvPicPr>
                <p:nvPr/>
              </p:nvPicPr>
              <p:blipFill>
                <a:blip r:embed="rId2"/>
                <a:stretch><a:fillRect/></a:stretch>
              </p:blipFill>
              <p:spPr>
                <a:xfrm><a:off x="7160000" y="${picFrameY + 80000L}"/><a:ext cx="4280000" cy="$picImgH"/></a:xfrm>
                <a:prstGeom prst="rect"><a:avLst/></a:prstGeom>
              </p:spPr>
            </p:pic>
            ${
                textBoxXml(
                    id = 52,
                    name = "ScreenshotCaption",
                    x = 7100000L,
                    y = picFrameY + picImgH + 110000L,
                    cx = 4400000L,
                    cy = 250000L,
                    text = slide.screenshotCaption.ifBlank { "Module UI Preview" },
                    colorHex = "334155",
                    fontSize = 980,
                    bold = true,
                    align = "ctr"
                )
            }
            """.trimIndent()
        } else ""

        val footerText = "${AppPresentationSlideContent.creatorFooter(ctx.language)}  |  Slide $slideNum/$totalSlides"

        return """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<p:sld xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main"
  xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships"
  xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main">
  <p:cSld>
    <p:spTree>
      <p:nvGrpSpPr><p:cNvPr id="1" name=""/><p:cNvGrpSpPr/><p:nvPr/></p:nvGrpSpPr>
      <p:grpSpPr><a:xfrm><a:off x="0" y="0"/><a:ext cx="0" cy="0"/><a:chOff x="0" y="0"/><a:chExt cx="0" cy="0"/></a:xfrm></p:grpSpPr>
      <p:sp>
        <p:nvSpPr><p:cNvPr id="2" name="HeaderBanner"/><p:cNvSpPr/><p:nvPr/></p:nvSpPr>
        <p:spPr>
          <a:xfrm><a:off x="0" y="0"/><a:ext cx="$SLIDE_WIDTH_EMU" cy="1360000"/></a:xfrm>
          <a:prstGeom prst="rect"><a:avLst/></a:prstGeom>
          <a:solidFill><a:srgbClr val="$accent"/></a:solidFill>
        </p:spPr>
      </p:sp>
      <p:sp>
        <p:nvSpPr><p:cNvPr id="3" name="SaffronStripe"/><p:cNvSpPr/><p:nvPr/></p:nvSpPr>
        <p:spPr>
          <a:xfrm><a:off x="0" y="1360000"/><a:ext cx="$SLIDE_WIDTH_EMU" cy="70000"/></a:xfrm>
          <a:prstGeom prst="rect"><a:avLst/></a:prstGeom>
          <a:solidFill><a:srgbClr val="F59E0B"/></a:solidFill>
        </p:spPr>
      </p:sp>
      <p:sp>
        <p:nvSpPr><p:cNvPr id="4" name="ContentCard"/><p:cNvSpPr/><p:nvPr/></p:nvSpPr>
        <p:spPr>
          <a:xfrm><a:off x="460000" y="1580000"/><a:ext cx="11272000" cy="4580000"/></a:xfrm>
          <a:prstGeom prst="roundRect"><a:avLst/></a:prstGeom>
          <a:solidFill><a:srgbClr val="FFFFFF"/></a:solidFill>
          <a:ln w="12700"><a:solidFill><a:srgbClr val="CBD5E1"/></a:solidFill></a:ln>
        </p:spPr>
      </p:sp>
      ${textBoxXml(5, "Badge", 520000L, 120000L, 9000000L, 260000L, slide.badge, "FEF08A", 1100, bold = true)}
      ${textBoxXml(6, "SlideCounter", 10400000L, 120000L, 1320000L, 260000L, "$slideNum / $totalSlides", "FFFFFF", 1100, bold = true, align = "r")}
      ${textBoxXml(7, "Title", 520000L, 380000L, 11150000L, 540000L, slide.title, "FFFFFF", 2100, bold = true)}
      ${textBoxXml(8, "Subtitle", 520000L, 940000L, 11150000L, 340000L, slide.subtitle, "E2E8F0", 1200, bold = false)}
      ${
            if (slide.highlightStrip.isNotBlank()) {
                rectBoxXml(
                    id = 9,
                    name = "HighlightStrip",
                    x = 660000L,
                    y = 1690000L,
                    cx = 10870000L,
                    cy = 290000L,
                    fillHex = "EFF6FF",
                    borderHex = accent,
                    text = slide.highlightStrip,
                    textColorHex = accent,
                    fontSize = 1080,
                    bold = true
                )
            } else ""
        }
      $subModulesXml
      $workflowShapesXml
      <p:sp>
        <p:nvSpPr><p:cNvPr id="10" name="Bullets"/><p:cNvSpPr txBox="1"/><p:nvPr/></p:nvSpPr>
        <p:spPr><a:xfrm><a:off x="$bulletX" y="$bulletY"/><a:ext cx="$bulletCx" cy="$bulletCy"/></a:xfrm><a:prstGeom prst="rect"><a:avLst/></a:prstGeom></p:spPr>
        <p:txBody><a:bodyPr wrap="square"/><a:lstStyle/>$bulletsXml</p:txBody>
      </p:sp>
      $pictureXml
      <p:sp>
        <p:nvSpPr><p:cNvPr id="11" name="FooterBar"/><p:cNvSpPr/><p:nvPr/></p:nvSpPr>
        <p:spPr>
          <a:xfrm><a:off x="0" y="6310000"/><a:ext cx="$SLIDE_WIDTH_EMU" cy="548000"/></a:xfrm>
          <a:prstGeom prst="rect"><a:avLst/></a:prstGeom>
          <a:solidFill><a:srgbClr val="0F172A"/></a:solidFill>
        </p:spPr>
      </p:sp>
      ${textBoxXml(12, "FooterText", 460000L, 6420000L, 11270000L, 320000L, footerText, "FEF08A", 1050, bold = true)}
    </p:spTree>
  </p:cSld>
  <p:clrMapOvr><a:masterClrMapping/></p:clrMapOvr>
</p:sld>"""
    }

    private fun textBoxXml(
        id: Int,
        name: String,
        x: Long,
        y: Long,
        cx: Long,
        cy: Long,
        text: String,
        colorHex: String,
        fontSize: Int,
        bold: Boolean,
        align: String = "l"
    ): String = """
      <p:sp>
        <p:nvSpPr><p:cNvPr id="$id" name="$name"/><p:cNvSpPr txBox="1"/><p:nvPr/></p:nvSpPr>
        <p:spPr><a:xfrm><a:off x="$x" y="$y"/><a:ext cx="$cx" cy="$cy"/></a:xfrm><a:prstGeom prst="rect"><a:avLst/></a:prstGeom></p:spPr>
        <p:txBody>
          <a:bodyPr wrap="square"/>
          <a:lstStyle/>
          <a:p><a:pPr algn="$align"/><a:r><a:rPr lang="en-IN" sz="$fontSize" b="${if (bold) "1" else "0"}"><a:solidFill><a:srgbClr val="$colorHex"/></a:solidFill></a:rPr><a:t>${xmlEscape(text)}</a:t></a:r></a:p>
        </p:txBody>
      </p:sp>"""

    private fun rectBoxXml(
        id: Int,
        name: String,
        x: Long,
        y: Long,
        cx: Long,
        cy: Long,
        fillHex: String,
        borderHex: String,
        text: String,
        textColorHex: String,
        fontSize: Int,
        bold: Boolean
    ): String {
        val paragraphs = text.split("\n").joinToString("") { line ->
            """<a:p><a:r><a:rPr lang="en-IN" sz="$fontSize" b="${if (bold) "1" else "0"}"><a:solidFill><a:srgbClr val="$textColorHex"/></a:solidFill></a:rPr><a:t>${xmlEscape(line)}</a:t></a:r></a:p>"""
        }
        return """
      <p:sp>
        <p:nvSpPr><p:cNvPr id="$id" name="$name"/><p:cNvSpPr/><p:nvPr/></p:nvSpPr>
        <p:spPr>
          <a:xfrm><a:off x="$x" y="$y"/><a:ext cx="$cx" cy="$cy"/></a:xfrm>
          <a:prstGeom prst="roundRect"><a:avLst/></a:prstGeom>
          <a:solidFill><a:srgbClr val="$fillHex"/></a:solidFill>
          <a:ln w="12700"><a:solidFill><a:srgbClr val="$borderHex"/></a:solidFill></a:ln>
        </p:spPr>
        <p:txBody><a:bodyPr wrap="square" lIns="91440" rIns="91440" tIns="45720" bIns="45720"/><a:lstStyle/>$paragraphs</p:txBody>
      </p:sp>"""
    }
}
