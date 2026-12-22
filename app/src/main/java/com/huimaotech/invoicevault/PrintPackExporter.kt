package com.huimaotech.invoicevault

import android.content.Context
import android.graphics.*
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.media.ExifInterface
import android.os.ParcelFileDescriptor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.min
import kotlin.math.sqrt

data class BoxRect(val left: Float, val top: Float, val right: Float, val bottom: Float) {
    val width: Float get() = (right - left).coerceAtLeast(0f)
    val height: Float get() = (bottom - top).coerceAtLeast(0f)
}

/** Pure layout geometry for A4 two-up reimbursement print PDFs (72 DPI: 595 x 842 pt). */
object PrintPackLayout {
    const val A4_WIDTH = 595
    const val A4_HEIGHT = 842
    const val MARGIN = 28f
    const val HEADER_HEIGHT = 28f
    const val SLOT_GAP = 24f
    const val SUMMARY_ROWS_PER_PAGE = 22

    fun twoUpSlots(): List<BoxRect> {
        val usableTop = MARGIN + HEADER_HEIGHT
        val usableHeight = A4_HEIGHT - usableTop - MARGIN - SLOT_GAP
        val slotHeight = usableHeight / 2f
        val left = MARGIN
        val right = A4_WIDTH - MARGIN
        return listOf(
            BoxRect(left, usableTop, right, usableTop + slotHeight),
            BoxRect(left, usableTop + slotHeight + SLOT_GAP, right, usableTop + 2f * slotHeight + SLOT_GAP)
        )
    }

    fun fitInside(srcWidth: Int, srcHeight: Int, target: BoxRect): BoxRect {
        if (srcWidth <= 0 || srcHeight <= 0 || target.width <= 0f || target.height <= 0f) return target
        val scale = min(target.width / srcWidth.toFloat(), target.height / srcHeight.toFloat())
        val w = srcWidth * scale
        val h = srcHeight * scale
        val left = target.left + (target.width - w) / 2f
        val top = target.top + (target.height - h) / 2f
        return BoxRect(left, top, left + w, top + h)
    }

    fun totalPages(invoiceCount: Int): Int {
        if (invoiceCount <= 0) return 0
        val summaryPages = ((invoiceCount - 1) / SUMMARY_ROWS_PER_PAGE) + 1
        val sheetPages = ((invoiceCount - 1) / 2) + 1
        return summaryPages + sheetPages
    }

    fun resolveTitle(rows: List<InvoiceEntity>, explicitTitle: String = ""): String {
        if (explicitTitle.isNotBlank()) return explicitTitle.trim()
        val batches = rows.map { it.reimbursementBatch.trim() }.filter { it.isNotEmpty() }.distinct()
        return if (batches.size == 1) "${batches.first()} · 报销打印包" else "报销发票打印包"
    }
}

object PrintPackExporter {
    private const val MAX_RENDER_PIXELS = 4_000_000L

    suspend fun exportPdf(
        context: Context,
        rows: List<InvoiceEntity>,
        output: OutputStream,
        title: String = ""
    ) = withContext(Dispatchers.IO) {
        require(rows.isNotEmpty()) { "请至少选择一张发票" }
        val resolvedTitle = PrintPackLayout.resolveTitle(rows, title)
        val totals = InvoiceLogic.totals(rows)
        val generatedAt = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date())
        val doc = PdfDocument()
        var pageNo = 0
        try {
            val summaryChunks = rows.chunked(PrintPackLayout.SUMMARY_ROWS_PER_PAGE)
            summaryChunks.forEachIndexed { chunkIdx, chunk ->
                pageNo++
                val pageInfo = PdfDocument.PageInfo.Builder(PrintPackLayout.A4_WIDTH, PrintPackLayout.A4_HEIGHT, pageNo).create()
                val page = doc.startPage(pageInfo)
                drawSummaryPage(
                    canvas = page.canvas,
                    title = resolvedTitle,
                    generatedAt = generatedAt,
                    totals = totals,
                    chunk = chunk,
                    startIndex = chunkIdx * PrintPackLayout.SUMMARY_ROWS_PER_PAGE,
                    pageIndex = chunkIdx + 1,
                    totalSummaryPages = summaryChunks.size
                )
                doc.finishPage(page)
            }

            val slots = PrintPackLayout.twoUpSlots()
            val pairs = rows.chunked(2)
            pairs.forEachIndexed { pairIdx, pair ->
                pageNo++
                val pageInfo = PdfDocument.PageInfo.Builder(PrintPackLayout.A4_WIDTH, PrintPackLayout.A4_HEIGHT, pageNo).create()
                val page = doc.startPage(pageInfo)
                val canvas = page.canvas
                canvas.drawColor(Color.WHITE)
                drawSheetHeader(canvas, resolvedTitle, pairIdx + 1, pairs.size)
                pair.forEachIndexed { slotIdx, invoice ->
                    val indexNum = pairIdx * 2 + slotIdx + 1
                    drawInvoiceSlot(context, canvas, invoice, indexNum, slots[slotIdx])
                }
                if (pair.size == 2) {
                    val midY = (slots[0].bottom + slots[1].top) / 2f
                    val dashPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.LTGRAY
                        strokeWidth = 1f
                        style = Paint.Style.STROKE
                        pathEffect = DashPathEffect(floatArrayOf(6f, 6f), 0f)
                    }
                    canvas.drawLine(PrintPackLayout.MARGIN, midY, PrintPackLayout.A4_WIDTH - PrintPackLayout.MARGIN, midY, dashPaint)
                }
                doc.finishPage(page)
            }

            doc.writeTo(output)
        } finally {
            doc.close()
        }
    }

    private fun drawSummaryPage(
        canvas: Canvas,
        title: String,
        generatedAt: String,
        totals: Totals,
        chunk: List<InvoiceEntity>,
        startIndex: Int,
        pageIndex: Int,
        totalSummaryPages: Int
    ) {
        canvas.drawColor(Color.WHITE)
        val margin = PrintPackLayout.MARGIN
        val right = PrintPackLayout.A4_WIDTH - margin
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK; textSize = 18f; isFakeBoldText = true }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.DKGRAY; textSize = 10f }
        val boldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK; textSize = 10f; isFakeBoldText = true }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK; textSize = 9.5f }
        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(210, 214, 220); strokeWidth = 0.8f }
        val boxPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(245, 247, 250); style = Paint.Style.FILL }

        var y = margin + 18f
        canvas.drawText(title, margin, y, titlePaint)
        val pageTag = "清单第 $pageIndex/$totalSummaryPages 页 · $generatedAt"
        canvas.drawText(pageTag, right - subPaint.measureText(pageTag), y, subPaint)
        y += 16f

        if (pageIndex == 1) {
            canvas.drawRoundRect(RectF(margin, y, right, y + 48f), 8f, 8f, boxPaint)
            val colW = (right - margin) / 4f
            val metrics = listOf(
                "发票张数" to "${totals.count} 张",
                "不含税金额" to money(totals.amount),
                "税额合计" to money(totals.tax),
                "价税合计" to money(totals.total)
            )
            metrics.forEachIndexed { idx, (k, v) ->
                val x = margin + idx * colW + 12f
                canvas.drawText(k, x, y + 18f, subPaint)
                canvas.drawText(v, x, y + 36f, boldPaint.apply { textSize = 12f })
            }
            boldPaint.textSize = 10f
            y += 64f
        } else {
            y += 8f
        }

        val cols = floatArrayOf(margin, margin + 28f, margin + 96f, margin + 258f, margin + 356f, margin + 422f, right)
        canvas.drawRect(margin, y, right, y + 22f, boxPaint)
        val headers = listOf("#", "开票日期", "销售方", "发票号码", "分类", "报销状态", "价税合计")
        headers.forEachIndexed { i, h ->
            if (i == headers.lastIndex) {
                canvas.drawText(h, cols[i] - boldPaint.measureText(h) - 4f, y + 15f, boldPaint)
            } else {
                canvas.drawText(h, cols[i] + 4f, y + 15f, boldPaint)
            }
        }
        y += 22f
        canvas.drawLine(margin, y, right, y, linePaint)

        chunk.forEachIndexed { idx, v ->
            val rowTop = y
            val baseline = rowTop + 17f
            canvas.drawText("${startIndex + idx + 1}", cols[0] + 4f, baseline, bodyPaint)
            canvas.drawText(v.date.ifBlank { "-" }.take(10), cols[1] + 4f, baseline, bodyPaint)
            canvas.drawText(ellipsize(v.seller.ifBlank { "未识别销方" }, bodyPaint, cols[3] - cols[2] - 8f), cols[2] + 4f, baseline, bodyPaint)
            canvas.drawText(ellipsize(v.number.ifBlank { "-" }, bodyPaint, cols[4] - cols[3] - 8f), cols[3] + 4f, baseline, bodyPaint)
            canvas.drawText(ellipsize(Category.fromId(v.categoryId)?.title ?: "未分类", bodyPaint, cols[5] - cols[4] - 8f), cols[4] + 4f, baseline, bodyPaint)
            canvas.drawText(ReimbursementStatus.fromId(v.reimbursementStatus).label, cols[5] + 4f, baseline, bodyPaint)
            val amt = money(v.totalCents)
            canvas.drawText(amt, cols[6] - bodyPaint.measureText(amt) - 4f, baseline, bodyPaint)
            y += 24f
            canvas.drawLine(margin, y, right, y, linePaint)
        }
    }

    private fun drawSheetHeader(canvas: Canvas, title: String, sheetIndex: Int, totalSheets: Int) {
        val margin = PrintPackLayout.MARGIN
        val right = PrintPackLayout.A4_WIDTH - margin
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.DKGRAY; textSize = 9.5f }
        val y = margin + 12f
        canvas.drawText(title, margin, y, paint)
        val rightLabel = "票面拼接第 $sheetIndex/$totalSheets 页"
        canvas.drawText(rightLabel, right - paint.measureText(rightLabel), y, paint)
    }

    private fun drawInvoiceSlot(context: Context, canvas: Canvas, invoice: InvoiceEntity, indexNum: Int, slot: BoxRect) {
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.DKGRAY; textSize = 8.5f }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(220, 224, 230); strokeWidth = 0.8f; style = Paint.Style.STROKE }
        val caption = "#$indexNum · ${invoice.date.ifBlank { "无日期" }} · ${invoice.seller.ifBlank { "未识别销方" }} · ${money(invoice.totalCents)}"
        canvas.drawText(ellipsize(caption, labelPaint, slot.width), slot.left, slot.top + 10f, labelPaint)

        val contentBox = BoxRect(slot.left, slot.top + 14f, slot.right, slot.bottom)
        val file = InvoiceFileActions.originalFile(context, invoice)
        val bitmap = if (file != null && file.isFile) renderOriginalBitmap(file, invoice.mimeType) else null
        if (bitmap != null) {
            try {
                val dest = PrintPackLayout.fitInside(bitmap.width, bitmap.height, contentBox)
                val destRect = RectF(dest.left, dest.top, dest.right, dest.bottom)
                val bmpPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
                canvas.drawBitmap(bitmap, null, destRect, bmpPaint)
                canvas.drawRect(destRect, borderPaint)
            } finally {
                bitmap.recycle()
            }
        } else {
            drawStructuredCard(canvas, invoice, contentBox, borderPaint)
        }
    }

    private fun drawStructuredCard(canvas: Canvas, v: InvoiceEntity, box: BoxRect, borderPaint: Paint) {
        val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(250, 251, 253); style = Paint.Style.FILL }
        val rect = RectF(box.left, box.top, box.right, box.bottom)
        canvas.drawRoundRect(rect, 8f, 8f, bg)
        canvas.drawRoundRect(rect, 8f, 8f, borderPaint)
        val heading = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK; textSize = 13f; isFakeBoldText = true }
        val body = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.DKGRAY; textSize = 10f }
        var y = box.top + 28f
        val x = box.left + 18f
        val maxW = box.width - 36f
        canvas.drawText("${invoiceType(v)}摘要（原件为结构化数据或未找到影像）", x, y, heading)
        y += 24f
        listOf(
            "发票号码：${v.number.ifBlank { "未录入" }}   发票代码：${v.code.ifBlank { "-" }}",
            "开票日期：${v.date.ifBlank { "未录入" }}   报销状态：${ReimbursementStatus.fromId(v.reimbursementStatus).label}",
            "购方名称：${v.buyer.ifBlank { "未识别" }}",
            "销方名称：${v.seller.ifBlank { "未识别" }}（${v.sellerTaxId.ifBlank { "-" }}）",
            "商品明细：${v.itemContent.ifBlank { "-" }}",
            "不含税：${money(v.amountCents)}   税额：${money(v.taxCents)}   价税合计：${money(v.totalCents)}"
        ).forEach { line ->
            canvas.drawText(ellipsize(line, body, maxW), x, y, body)
            y += 20f
        }
    }

    private fun renderOriginalBitmap(file: File, mimeType: String): Bitmap? = runCatching {
        when {
            mimeType.contains("pdf", ignoreCase = true) || file.extension.equals("pdf", ignoreCase = true) -> renderPdfFirstPage(file)
            mimeType.startsWith("image/", ignoreCase = true) -> decodeSampledImage(file)
            else -> null
        }
    }.getOrNull()

    private fun renderPdfFirstPage(file: File): Bitmap? {
        ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { fd ->
            PdfRenderer(fd).use { renderer ->
                if (renderer.pageCount <= 0) return null
                renderer.openPage(0).use { page ->
                    var w = ceil(page.width * 2.5).toInt().coerceAtLeast(1)
                    var h = ceil(page.height * 2.5).toInt().coerceAtLeast(1)
                    val pixels = w.toLong() * h
                    if (pixels > MAX_RENDER_PIXELS) {
                        val scale = sqrt(MAX_RENDER_PIXELS.toDouble() / pixels)
                        w = (w * scale).toInt().coerceAtLeast(1)
                        h = (h * scale).toInt().coerceAtLeast(1)
                    }
                    val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                    bitmap.eraseColor(Color.WHITE)
                    page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_PRINT)
                    return bitmap
                }
            }
        }
    }

    private fun decodeSampledImage(file: File): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.path, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (bounds.outWidth.toLong() / sample * (bounds.outHeight / sample) > MAX_RENDER_PIXELS) sample *= 2
        val decoded = BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = sample }) ?: return null
        val orientation = runCatching { ExifInterface(file).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL) }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
        if (orientation == ExifInterface.ORIENTATION_NORMAL || orientation == ExifInterface.ORIENTATION_UNDEFINED) return decoded
        val matrix = Matrix().apply {
            when (orientation) {
                ExifInterface.ORIENTATION_ROTATE_90 -> setRotate(90f)
                ExifInterface.ORIENTATION_ROTATE_180 -> setRotate(180f)
                ExifInterface.ORIENTATION_ROTATE_270 -> setRotate(-90f)
                ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> setScale(-1f, 1f)
                ExifInterface.ORIENTATION_FLIP_VERTICAL -> setScale(1f, -1f)
            }
        }
        return runCatching { Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true).also { if (it !== decoded) decoded.recycle() } }.getOrDefault(decoded)
    }

    private fun ellipsize(text: String, paint: Paint, maxWidth: Float): String {
        if (maxWidth <= 0f || paint.measureText(text) <= maxWidth) return text
        val suffix = "…"
        val suffixW = paint.measureText(suffix)
        var end = text.length
        while (end > 0 && paint.measureText(text, 0, end) + suffixW > maxWidth) end--
        return text.substring(0, end) + suffix
    }
}
