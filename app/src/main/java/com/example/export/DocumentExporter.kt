package com.example.export

import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import com.example.data.DocumentEntity
import com.example.ui.components.NoteBlock
import com.example.ui.components.NoteBlockType
import com.example.ui.components.RichNoteCodec
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Zero-dependency multi-format document exporter & share launcher.
 * - `.docx`: Valid OOXML archive with font families, colors, highlights, alignment, embedded inline images, and audio reference callouts.
 * - `.pdf` : Native A4 PdfDocument with font families, colors, highlights, dividers, embedded bitmaps, and styled audio cards.
 * - `.zip` : Complete self-contained bundle (document.docx + document.pdf + document.txt + document.json + images/ + audio/).
 * - `.txt` : Clean plain readable text with media filenames and captions.
 */
object DocumentExporter {

    private fun exportDir(context: Context): File =
        File(context.cacheDir, "exports").apply { if (!exists()) mkdirs() }

    private fun sanitizeFileName(raw: String): String {
        val cleaned = raw.trim()
            .replace(Regex("""[\\/:*?"<>|]+"""), "_")
            .replace(Regex("""\s+"""), "_")
            .take(48)
        return cleaned.ifEmpty { "document" }
    }

    private fun parseColorOr(raw: String?, fallback: Int): Int {
        if (raw.isNullOrBlank()) return fallback
        return runCatching { Color.parseColor(raw) }.getOrDefault(fallback)
    }

    private fun androidTypeface(family: String, style: Int): Typeface {
        val base = when (family) {
            NoteBlock.FONT_SERIF -> Typeface.SERIF
            NoteBlock.FONT_MONO -> Typeface.MONOSPACE
            NoteBlock.FONT_CURSIVE -> Typeface.create("cursive", Typeface.NORMAL)
            else -> Typeface.SANS_SERIF
        }
        return Typeface.create(base, style)
    }

    private fun docxFontName(family: String): String = when (family) {
        NoteBlock.FONT_SERIF -> "Georgia"
        NoteBlock.FONT_MONO -> "Courier New"
        NoteBlock.FONT_CURSIVE -> "Comic Sans MS"
        else -> "Calibri"
    }

    private fun docxHighlightName(hex: String?): String? = when (hex?.uppercase(Locale.ROOT)) {
        "#FEF08A" -> "yellow"
        "#BBF7D0" -> "green"
        "#BAE6FD" -> "cyan"
        "#FBCFE8" -> "magenta"
        "#DDD6FE" -> "lightGray"
        "#FED7AA" -> "darkYellow"
        else -> null
    }

    fun exportTxt(context: Context, doc: DocumentEntity): File {
        val file = File(exportDir(context), "${sanitizeFileName(doc.title)}.txt")
        val body = RichNoteCodec.toPlainReadableText(doc.content)
        val full = buildString {
            append(doc.title.trim().ifEmpty { "Dokument" })
            if (doc.category.isNotBlank()) {
                append("\nCategory: ${doc.category}")
            }
            append("\n\n")
            append(body)
        }
        file.writeText(full, Charsets.UTF_8)
        return file
    }

    fun exportPdf(context: Context, doc: DocumentEntity): File {
        val file = File(exportDir(context), "${sanitizeFileName(doc.title)}.pdf")
        val pdf = PdfDocument()
        val pageWidth = 595 // A4 at 72 dpi
        val pageHeight = 842
        val margin = 42f
        val contentWidth = (pageWidth - margin * 2).toInt()

        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(20, 26, 36)
            textSize = 21f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }

        val blocks = RichNoteCodec.parse(doc.content)
        var pageNum = 1
        var pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create()
        var page = pdf.startPage(pageInfo)
        var canvas: Canvas = page.canvas
        var y = margin

        fun newPage() {
            pdf.finishPage(page)
            pageNum++
            pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create()
            page = pdf.startPage(pageInfo)
            canvas = page.canvas
            y = margin
        }

        fun drawWrapped(
            text: String,
            paint: TextPaint,
            leftOffset: Float = 0f,
            spaceAfter: Float = 6f,
            alignment: Layout.Alignment = Layout.Alignment.ALIGN_NORMAL,
            highlightHex: String? = null,
            quoteBar: Boolean = false
        ) {
            val width = (contentWidth - leftOffset).toInt().coerceAtLeast(100)
            val safeText = text.ifEmpty { " " }
            val layout = StaticLayout.Builder
                .obtain(safeText, 0, safeText.length, paint, width)
                .setAlignment(alignment)
                .setLineSpacing(3.5f, 1.15f)
                .build()
            if (y + layout.height > pageHeight - margin) newPage()

            if (!highlightHex.isNullOrBlank()) {
                val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = parseColorOr(highlightHex, Color.YELLOW)
                }
                canvas.drawRoundRect(
                    RectF(margin + leftOffset - 2f, y - 1f, margin + leftOffset + width + 2f, y + layout.height + 2f),
                    4f, 4f, bgPaint
                )
            }
            if (quoteBar) {
                val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.rgb(15, 118, 110)
                }
                canvas.drawRoundRect(
                    RectF(margin + leftOffset - 9f, y, margin + leftOffset - 5f, y + layout.height),
                    2f, 2f, barPaint
                )
            }
            canvas.save()
            canvas.translate(margin + leftOffset, y)
            layout.draw(canvas)
            canvas.restore()
            y += layout.height + spaceAfter
        }

        // Document title & metadata header
        drawWrapped(doc.title.trim().ifEmpty { "Dokument" }, titlePaint, spaceAfter = 6f)
        val dividerPaint = Paint().apply {
            color = Color.rgb(210, 218, 228)
            strokeWidth = 1f
        }
        canvas.drawLine(margin, y, pageWidth - margin, y, dividerPaint)
        y += 12f

        var numbered = 0
        for (block in blocks) {
            if (block.type == NoteBlockType.NUMBERED) numbered++ else numbered = 0
            val indentPx = (block.indent.coerceIn(0, 3) * 16).toFloat()

            when (block.type) {
                NoteBlockType.DIVIDER -> {
                    if (y + 16f > pageHeight - margin) newPage()
                    canvas.drawLine(margin, y + 6f, pageWidth - margin, y + 6f, dividerPaint)
                    y += 14f
                }

                NoteBlockType.IMAGE -> {
                    val imgFile = block.mediaPath?.let(::File)
                    if (imgFile != null && imgFile.exists()) {
                        val decoded = runCatching {
                            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                            BitmapFactory.decodeFile(imgFile.absolutePath, bounds)
                            var sample = 1
                            while (bounds.outWidth / sample > 1200) sample *= 2
                            BitmapFactory.decodeFile(
                                imgFile.absolutePath,
                                BitmapFactory.Options().apply { inSampleSize = sample }
                            )
                        }.getOrNull()
                        if (decoded != null) {
                            val maxW = (contentWidth - indentPx).coerceAtLeast(120f)
                            val maxH = 340f
                            val scale = minOf(maxW / decoded.width.toFloat(), maxH / decoded.height.toFloat(), 1f)
                            val drawW = decoded.width * scale
                            val drawH = decoded.height * scale
                            if (y + drawH + 22f > pageHeight - margin) newPage()
                            canvas.drawBitmap(
                                decoded,
                                null,
                                RectF(margin + indentPx, y, margin + indentPx + drawW, y + drawH),
                                Paint(Paint.FILTER_BITMAP_FLAG)
                            )
                            decoded.recycle()
                            y += drawH + 6f
                        }
                    }
                    val caption = block.mediaCaption.ifBlank { block.text }.trim()
                    if (caption.isNotEmpty()) {
                        val capPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = Color.DKGRAY
                            textSize = 10f
                            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.ITALIC)
                        }
                        drawWrapped(caption, capPaint, leftOffset = indentPx, spaceAfter = 10f)
                    } else {
                        y += 6f
                    }
                }

                NoteBlockType.AUDIO -> {
                    val boxHeight = 36f
                    if (y + boxHeight + 8f > pageHeight - margin) newPage()
                    val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.rgb(238, 244, 250)
                    }
                    val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.rgb(185, 200, 218)
                        style = Paint.Style.STROKE
                        strokeWidth = 1f
                    }
                    val rect = RectF(margin + indentPx, y, pageWidth - margin, y + boxHeight)
                    canvas.drawRoundRect(rect, 8f, 8f, cardPaint)
                    canvas.drawRoundRect(rect, 8f, 8f, strokePaint)
                    val fileName = block.mediaPath?.let { File(it).name }.orEmpty()
                    val label = "Audio: ${block.mediaCaption.ifBlank { "Sprachaufnahme" }} (${RichNoteCodec.formatDurationShort(block.mediaDurationMs)}) — $fileName"
                    val labelPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.rgb(30, 46, 68)
                        textSize = 10.5f
                        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                    }
                    canvas.drawText(label.take(78), rect.left + 12f, rect.centerY() + 4f, labelPaint)
                    y += boxHeight + 10f
                }

                else -> {
                    val prefix = when (block.type) {
                        NoteBlockType.BULLET -> "• "
                        NoteBlockType.NUMBERED -> "$numbered. "
                        NoteBlockType.TASK -> if (block.checked) "☑ " else "☐ "
                        else -> ""
                    }
                    val isHeading = block.type == NoteBlockType.H1 ||
                        block.type == NoteBlockType.H2 ||
                        block.type == NoteBlockType.H3
                    val style = when {
                        (block.bold || isHeading) && (block.italic || block.type == NoteBlockType.QUOTE) -> Typeface.BOLD_ITALIC
                        block.bold || isHeading -> Typeface.BOLD
                        block.italic || block.type == NoteBlockType.QUOTE -> Typeface.ITALIC
                        else -> Typeface.NORMAL
                    }
                    val defaultColor = if (block.type == NoteBlockType.TASK && block.checked) {
                        Color.GRAY
                    } else Color.rgb(28, 36, 48)
                    val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = parseColorOr(block.textColor, defaultColor)
                        textSize = (RichNoteCodec.fontSizeSp(block) * 0.8f).coerceIn(9.5f, 26f)
                        typeface = androidTypeface(block.fontFamily, style)
                        isUnderlineText = block.underline
                        isStrikeThruText = block.strike || (block.type == NoteBlockType.TASK && block.checked)
                    }
                    val alignment = when (block.align) {
                        NoteBlock.ALIGN_CENTER -> Layout.Alignment.ALIGN_CENTER
                        NoteBlock.ALIGN_END -> Layout.Alignment.ALIGN_OPPOSITE
                        else -> Layout.Alignment.ALIGN_NORMAL
                    }
                    val gap = when (block.type) {
                        NoteBlockType.H1 -> 10f
                        NoteBlockType.H2, NoteBlockType.H3 -> 7f
                        else -> 5f
                    }
                    drawWrapped(
                        text = "$prefix${block.text}",
                        paint = paint,
                        leftOffset = if (block.type == NoteBlockType.QUOTE) indentPx + 12f else indentPx,
                        spaceAfter = gap,
                        alignment = alignment,
                        highlightHex = block.highlightColor,
                        quoteBar = block.type == NoteBlockType.QUOTE
                    )
                }
            }
        }

        pdf.finishPage(page)
        FileOutputStream(file).use { pdf.writeTo(it) }
        pdf.close()
        return file
    }

    fun exportDocx(context: Context, doc: DocumentEntity): File {
        val file = File(exportDir(context), "${sanitizeFileName(doc.title)}.docx")
        val blocks = RichNoteCodec.parse(doc.content)

        data class EmbeddedImg(val rId: String, val zipPath: String, val ext: String, val file: File, val docPrId: Int)
        val embeddedImages = mutableListOf<EmbeddedImg>()
        var imgCounter = 1
        var rIdCounter = 2 // rId1 reserved for styles if needed, keep clean starting at rId2

        val bodyInnerXml = buildString {
            append(
                paragraphXml(
                    text = doc.title.trim().ifEmpty { "Dokument" },
                    bold = true,
                    italic = false,
                    underline = false,
                    strike = false,
                    sizeHalfPts = 40,
                    indentTwips = 0,
                    fontFamily = NoteBlock.FONT_SANS,
                    colorHex = "141A24",
                    highlightName = null,
                    align = NoteBlock.ALIGN_START
                )
            )

            var numbered = 0
            for (block in blocks) {
                if (block.type == NoteBlockType.NUMBERED) numbered++ else numbered = 0
                val indentTwips = block.indent.coerceIn(0, 3) * 360

                when (block.type) {
                    NoteBlockType.DIVIDER -> {
                        append(
                            """<w:p><w:pPr><w:pBdr><w:bottom w:val="single" w:sz="6" w:space="1" w:color="CBD5E1"/></w:pBdr></w:pPr></w:p>"""
                        )
                    }

                    NoteBlockType.IMAGE -> {
                        val imgFile = block.mediaPath?.let(::File)
                        if (imgFile != null && imgFile.exists() && imgFile.isFile) {
                            val ext = imgFile.extension.lowercase(Locale.ROOT)
                                .let { if (it in setOf("jpg", "jpeg", "png", "webp")) it else "jpg" }
                            val rId = "rId$rIdCounter"
                            val docPrId = imgCounter
                            val zipPath = "word/media/image$imgCounter.$ext"
                            rIdCounter++
                            imgCounter++
                            embeddedImages.add(EmbeddedImg(rId, zipPath, ext, imgFile, docPrId))
                            val dims = readImageEmus(imgFile)
                            append(inlineImageXml(rId, docPrId, dims.first, dims.second, imgFile.name))
                        }
                        val caption = block.mediaCaption.ifBlank { block.text }.trim()
                        if (caption.isNotEmpty()) {
                            append(
                                paragraphXml(
                                    text = caption,
                                    bold = false,
                                    italic = true,
                                    underline = false,
                                    strike = false,
                                    sizeHalfPts = 19,
                                    indentTwips = indentTwips,
                                    fontFamily = NoteBlock.FONT_SANS,
                                    colorHex = "64748B",
                                    highlightName = null,
                                    align = NoteBlock.ALIGN_CENTER
                                )
                            )
                        }
                    }

                    NoteBlockType.AUDIO -> {
                        val refName = block.mediaPath?.let { File(it).name }.orEmpty()
                        val dur = RichNoteCodec.formatDurationShort(block.mediaDurationMs)
                        val text = "[Audio: ${block.mediaCaption.ifBlank { "Sprachaufnahme" }} ($dur) — $refName]"
                        append(
                            paragraphXml(
                                text = text,
                                bold = true,
                                italic = false,
                                underline = false,
                                strike = false,
                                sizeHalfPts = 21,
                                indentTwips = indentTwips,
                                fontFamily = NoteBlock.FONT_SANS,
                                colorHex = "0F766E",
                                highlightName = "lightGray",
                                align = NoteBlock.ALIGN_START
                            )
                        )
                    }

                    else -> {
                        val prefix = when (block.type) {
                            NoteBlockType.BULLET -> "• "
                            NoteBlockType.NUMBERED -> "$numbered. "
                            NoteBlockType.TASK -> if (block.checked) "☑ " else "☐ "
                            NoteBlockType.QUOTE -> "“ "
                            else -> ""
                        }
                        val isHeading = block.type == NoteBlockType.H1 ||
                            block.type == NoteBlockType.H2 ||
                            block.type == NoteBlockType.H3
                        val sizeHalfPts = (RichNoteCodec.fontSizeSp(block) * 1.45f).toInt().coerceIn(18, 52)
                        val colorHex = block.textColor?.removePrefix("#")?.uppercase(Locale.ROOT)
                            ?: if (block.type == NoteBlockType.TASK && block.checked) "6B7280" else null
                        append(
                            paragraphXml(
                                text = "$prefix${block.text}",
                                bold = block.bold || isHeading,
                                italic = block.italic || block.type == NoteBlockType.QUOTE,
                                underline = block.underline,
                                strike = block.strike || (block.type == NoteBlockType.TASK && block.checked),
                                sizeHalfPts = sizeHalfPts,
                                indentTwips = if (block.type == NoteBlockType.QUOTE) indentTwips + 360 else indentTwips,
                                fontFamily = block.fontFamily,
                                colorHex = colorHex,
                                highlightName = docxHighlightName(block.highlightColor),
                                align = block.align
                            )
                        )
                    }
                }
            }
        }

        val usedExts = embeddedImages.map { it.ext }.distinct()
        val contentTypesXml = buildString {
            append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
            append("""<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">""")
            append("""<Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>""")
            append("""<Default Extension="xml" ContentType="application/xml"/>""")
            for (ext in usedExts) {
                val mime = when (ext) {
                    "png" -> "image/png"
                    "webp" -> "image/webp"
                    else -> "image/jpeg"
                }
                append("""<Default Extension="$ext" ContentType="$mime"/>""")
            }
            append("""<Override PartName="/word/document.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml"/>""")
            append("""</Types>""")
        }

        val rootRelsXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="word/document.xml"/>
</Relationships>"""

        val docRelsXml = buildString {
            append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
            append("""<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""")
            for (img in embeddedImages) {
                val target = img.zipPath.removePrefix("word/")
                append("""<Relationship Id="${img.rId}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/image" Target="$target"/>""")
            }
            append("""</Relationships>""")
        }

        val fullDocXml = buildString {
            append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
            append(
                """<w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main" """ +
                    """xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships" """ +
                    """xmlns:wp="http://schemas.openxmlformats.org/drawingml/2006/wordprocessingDrawing" """ +
                    """xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main" """ +
                    """xmlns:pic="http://schemas.openxmlformats.org/drawingml/2006/picture">"""
            )
            append("<w:body>")
            append(bodyInnerXml)
            append("""<w:sectPr><w:pgSz w:w="11906" w:h="16838"/><w:pgMar w:top="1000" w:right="1000" w:bottom="1000" w:left="1000"/></w:sectPr>""")
            append("</w:body></w:document>")
        }

        ZipOutputStream(FileOutputStream(file)).use { zip ->
            zip.putNextEntry(ZipEntry("[Content_Types].xml"))
            zip.write(contentTypesXml.toByteArray(Charsets.UTF_8))
            zip.closeEntry()

            zip.putNextEntry(ZipEntry("_rels/.rels"))
            zip.write(rootRelsXml.toByteArray(Charsets.UTF_8))
            zip.closeEntry()

            zip.putNextEntry(ZipEntry("word/_rels/document.xml.rels"))
            zip.write(docRelsXml.toByteArray(Charsets.UTF_8))
            zip.closeEntry()

            zip.putNextEntry(ZipEntry("word/document.xml"))
            zip.write(fullDocXml.toByteArray(Charsets.UTF_8))
            zip.closeEntry()

            for (img in embeddedImages) {
                zip.putNextEntry(ZipEntry(img.zipPath))
                img.file.inputStream().use { it.copyTo(zip) }
                zip.closeEntry()
            }
        }
        return file
    }

    /**
     * Self-contained complete bundle containing `.docx`, `.pdf`, `.txt`, `document.json`,
     * and every embedded image and audio recording file.
     */
    fun exportZipBundle(context: Context, doc: DocumentEntity): File {
        val baseName = sanitizeFileName(doc.title)
        val zipFile = File(exportDir(context), "${baseName}_bundle.zip")
        val docx = exportDocx(context, doc)
        val pdf = exportPdf(context, doc)
        val txt = exportTxt(context, doc)

        val blocks = RichNoteCodec.parse(doc.content)
        val mediaJson = JSONArray()
        val mediaFilesToPack = mutableListOf<Pair<String, File>>()
        val packedNames = mutableSetOf<String>()

        for (b in blocks) {
            if (!b.isMedia()) continue
            val src = b.mediaPath?.let(::File) ?: continue
            if (!src.exists() || !src.isFile) continue
            val folder = if (b.type == NoteBlockType.IMAGE) "images" else "audio"
            val entry = "$folder/${src.name}"
            if (packedNames.add(entry)) {
                mediaFilesToPack.add(entry to src)
                mediaJson.put(JSONObject().apply {
                    put("type", b.type.name)
                    put("file", entry)
                    put("caption", b.mediaCaption)
                    if (b.type == NoteBlockType.AUDIO) put("durationMs", b.mediaDurationMs)
                })
            }
        }

        val docJson = JSONObject().apply {
            put("id", doc.id)
            put("title", doc.title)
            put("category", doc.category)
            put("pinned", doc.pinned)
            put("repeatType", doc.repeatType)
            put("repeatDaysMask", doc.repeatDaysMask)
            if (doc.startDate != null) put("startDate", doc.startDate)
            if (doc.endDate != null) put("endDate", doc.endDate)
            put("plainText", RichNoteCodec.toPlainReadableText(doc.content))
            put("media", mediaJson)
        }

        ZipOutputStream(FileOutputStream(zipFile)).use { zip ->
            zip.putNextEntry(ZipEntry("$baseName.docx"))
            docx.inputStream().use { it.copyTo(zip) }
            zip.closeEntry()

            zip.putNextEntry(ZipEntry("$baseName.pdf"))
            pdf.inputStream().use { it.copyTo(zip) }
            zip.closeEntry()

            zip.putNextEntry(ZipEntry("$baseName.txt"))
            txt.inputStream().use { it.copyTo(zip) }
            zip.closeEntry()

            zip.putNextEntry(ZipEntry("document.json"))
            zip.write(docJson.toString(2).toByteArray(Charsets.UTF_8))
            zip.closeEntry()

            for ((entryName, src) in mediaFilesToPack) {
                zip.putNextEntry(ZipEntry(entryName))
                src.inputStream().use { it.copyTo(zip) }
                zip.closeEntry()
            }
        }
        return zipFile
    }

    private fun readImageEmus(file: File): Pair<Long, Long> {
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, opts)
        val w = opts.outWidth.takeIf { it > 0 } ?: 800
        val h = opts.outHeight.takeIf { it > 0 } ?: 600
        val maxWidthEmu = 5_400_000L // ~15 cm
        val aspect = h.toDouble() / w.toDouble()
        val cy = (maxWidthEmu * aspect).toLong().coerceIn(900_000L, 6_800_000L)
        return maxWidthEmu to cy
    }

    private fun inlineImageXml(rId: String, docPrId: Int, cx: Long, cy: Long, name: String): String {
        val safeName = escapeXml(name)
        return """<w:p><w:r><w:drawing><wp:inline distT="0" distB="0" distL="0" distR="0">""" +
            """<wp:extent cx="$cx" cy="$cy"/>""" +
            """<wp:docPr id="$docPrId" name="$safeName"/>""" +
            """<a:graphic><a:graphicData uri="http://schemas.openxmlformats.org/drawingml/2006/picture">""" +
            """<pic:pic><pic:nvPicPr><pic:cNvPr id="$docPrId" name="$safeName"/><pic:cNvPicPr/></pic:nvPicPr>""" +
            """<pic:blipFill><a:blip r:embed="$rId"/><a:stretch><a:fillRect/></a:stretch></pic:blipFill>""" +
            """<pic:spPr><a:xfrm><a:off x="0" y="0"/><a:ext cx="$cx" cy="$cy"/></a:xfrm>""" +
            """<a:prstGeom prst="rect"><a:avLst/></a:prstGeom></pic:spPr></pic:pic>""" +
            """</a:graphicData></a:graphic></wp:inline></w:drawing></w:r></w:p>"""
    }

    private fun paragraphXml(
        text: String,
        bold: Boolean,
        italic: Boolean,
        underline: Boolean,
        strike: Boolean,
        sizeHalfPts: Int,
        indentTwips: Int,
        fontFamily: String,
        colorHex: String?,
        highlightName: String?,
        align: String
    ): String {
        val escaped = escapeXml(text)
        val jc = when (align) {
            NoteBlock.ALIGN_CENTER -> "center"
            NoteBlock.ALIGN_END -> "right"
            else -> "left"
        }
        val pPr = buildString {
            append("<w:pPr>")
            if (indentTwips > 0) append("""<w:ind w:left="$indentTwips"/>""")
            if (jc != "left") append("""<w:jc w:val="$jc"/>""")
            append("</w:pPr>")
        }
        val fName = docxFontName(fontFamily)
        val rPr = buildString {
            append("<w:rPr>")
            append("""<w:rFonts w:ascii="$fName" w:hAnsi="$fName" w:cs="$fName"/>""")
            if (bold) append("<w:b/>")
            if (italic) append("<w:i/>")
            if (underline) append("""<w:u w:val="single"/>""")
            if (strike) append("<w:strike/>")
            if (!colorHex.isNullOrBlank()) append("""<w:color w:val="$colorHex"/>""")
            if (!highlightName.isNullOrBlank()) append("""<w:highlight w:val="$highlightName"/>""")
            append("""<w:sz w:val="$sizeHalfPts"/><w:szCs w:val="$sizeHalfPts"/>""")
            append("</w:rPr>")
        }
        return """<w:p>$pPr<w:r>$rPr<w:t xml:space="preserve">$escaped</w:t></w:r></w:p>"""
    }

    private fun escapeXml(input: String): String = buildString(input.length) {
        for (ch in input) {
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

    fun shareFile(context: Context, file: File, mimeType: String, chooserTitle: String) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, chooserTitle))
    }
}
