package com.tokyosat.ordermaker.util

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
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.tokyosat.ordermaker.R
import com.tokyosat.ordermaker.data.CompanyEntity
import com.tokyosat.ordermaker.data.CompanyIds
import com.tokyosat.ordermaker.data.InvoiceType
import com.tokyosat.ordermaker.data.OrderItemEntity
import com.tokyosat.ordermaker.data.OrderWithItems
import java.io.File
import java.io.FileOutputStream

object PdfGenerator {
    // A4 portrait at 72 DPI
    private const val PAGE_WIDTH = 595
    private const val PAGE_HEIGHT = 842
    private const val MARGIN = 24f
    private const val CONTENT_WIDTH = PAGE_WIDTH - MARGIN * 2 // 547f

    private val NAVY = Color.rgb(14, 30, 107)
    private val GOLD = Color.rgb(168, 128, 22)
    private val LIGHT_BG = Color.rgb(244, 246, 252)
    private val ALT_ROW_BG = Color.rgb(249, 250, 253)
    private val BORDER_GRAY = Color.rgb(200, 206, 220)
    private val TEXT_DARK = Color.rgb(24, 28, 38)
    private val TEXT_MUTED = Color.rgb(92, 99, 118)

    private enum class ColKey {
        SERIAL, CODE, NAME, UNIT, SALE_QTY, FOC_QTY, TOTAL_QTY, PRICE, VAT, TOTAL
    }

    private data class ColDef(
        val key: ColKey,
        val title: String,
        val width: Float,
        val align: Paint.Align
    )

    // Tokyo Sat L.L.C.: NO FOC column (sum = 547f)
    private val TOKYO_SAT_COLUMNS = listOf(
        ColDef(ColKey.SERIAL, "#", 22f, Paint.Align.CENTER),
        ColDef(ColKey.CODE, "Item Code", 66f, Paint.Align.LEFT),
        ColDef(ColKey.NAME, "Item Name", 193f, Paint.Align.LEFT),
        ColDef(ColKey.UNIT, "Unit", 34f, Paint.Align.CENTER),
        ColDef(ColKey.SALE_QTY, "Qty", 46f, Paint.Align.RIGHT),
        ColDef(ColKey.PRICE, "Price", 58f, Paint.Align.RIGHT),
        ColDef(ColKey.VAT, "VAT 5%", 54f, Paint.Align.RIGHT),
        ColDef(ColKey.TOTAL, "Total", 74f, Paint.Align.RIGHT)
    )

    // Mohammed Mahabub Perfumes L.L.C.: Sale Qty + FOC + Total Qty (sum = 547f)
    private val MAHABUB_COLUMNS = listOf(
        ColDef(ColKey.SERIAL, "#", 20f, Paint.Align.CENTER),
        ColDef(ColKey.CODE, "Item Code", 56f, Paint.Align.LEFT),
        ColDef(ColKey.NAME, "Item Name", 141f, Paint.Align.LEFT),
        ColDef(ColKey.UNIT, "Unit", 30f, Paint.Align.CENTER),
        ColDef(ColKey.SALE_QTY, "Sale Qty", 42f, Paint.Align.RIGHT),
        ColDef(ColKey.FOC_QTY, "FOC", 30f, Paint.Align.RIGHT),
        ColDef(ColKey.TOTAL_QTY, "Total Qty", 44f, Paint.Align.RIGHT),
        ColDef(ColKey.PRICE, "Price", 54f, Paint.Align.RIGHT),
        ColDef(ColKey.VAT, "VAT 5%", 54f, Paint.Align.RIGHT),
        ColDef(ColKey.TOTAL, "Total", 76f, Paint.Align.RIGHT)
    )

    fun generateOrderPdf(
        context: Context,
        company: CompanyEntity,
        orderWithItems: OrderWithItems
    ): File {
        val dir = File(context.filesDir, "pdfs").apply { mkdirs() }
        val fileName = orderWithItems.order.pdfFileName.ifBlank {
            "${company.key}_${orderWithItems.order.orderNumber}.pdf"
        }
        val outFile = File(dir, fileName)

        val isMahabub = company.id == CompanyIds.MAHABUB_PERFUMES
        val accentColor = if (isMahabub) Color.rgb(18, 42, 110) else NAVY
        val logoRes = if (isMahabub) R.drawable.logo_mahabub else R.drawable.logo_tokyosat
        val logoBitmap = BitmapFactory.decodeResource(context.resources, logoRes)

        val order = orderWithItems.order
        val items = orderWithItems.items
        val vatLabel = "VAT ${CalcUtils.formatQty(order.vatRatePercent)}%"

        val baseColumns = if (isMahabub) MAHABUB_COLUMNS else TOKYO_SAT_COLUMNS
        val dynamicColumns = baseColumns.map {
            if (it.key == ColKey.VAT) it.copy(title = vatLabel) else it
        }

        val document = PdfDocument()
        val rowTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = TEXT_DARK
            textSize = 7.9f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        }

        val footerReserve = 42f
        val maxTableBottom = PAGE_HEIGHT - MARGIN - footerReserve
        val pagesData = paginateItems(items, rowTextPaint, dynamicColumns, maxTableBottom)

        val totalPages = pagesData.size
        var runningIndex = 1

        pagesData.forEachIndexed { pageIdx, pageSlice ->
            val pageNumber = pageIdx + 1
            val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
            val page = document.startPage(pageInfo)
            val canvas = page.canvas

            canvas.drawColor(Color.WHITE)

            var y = MARGIN

            if (pageNumber == 1) {
                y = drawCompanyHeader(canvas, company, logoBitmap, accentColor, y)
                y = drawOrderBannerAndMeta(canvas, order, accentColor, y + 8f)
            } else {
                y = drawContinuationHeader(canvas, company, order.orderNumber, accentColor, y)
            }

            y = drawTableHeader(canvas, dynamicColumns, accentColor, y + 8f)

            pageSlice.rows.forEachIndexed { localIdx, rowItem ->
                val bg = if (localIdx % 2 == 1) ALT_ROW_BG else null
                y = drawTableRow(canvas, dynamicColumns, runningIndex, rowItem, rowTextPaint, bg, y)
                runningIndex++
            }

            if (pageSlice.includeSummary) {
                val summaryHeight = estimateSummaryHeight(order.notes, order.grandTotal)
                if (y + summaryHeight > maxTableBottom) {
                    drawFooter(canvas, pageNumber, totalPages + 1)
                    document.finishPage(page)

                    val extraPageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, totalPages + 1).create()
                    val extraPage = document.startPage(extraPageInfo)
                    extraPage.canvas.drawColor(Color.WHITE)
                    val extraY = drawContinuationHeader(extraPage.canvas, company, order.orderNumber, accentColor, MARGIN)
                    drawSummaryAndNotes(extraPage.canvas, order, vatLabel, isMahabub, accentColor, extraY + 14f)
                    drawFooter(extraPage.canvas, totalPages + 1, totalPages + 1)
                    document.finishPage(extraPage)
                    return@forEachIndexed
                } else {
                    drawSummaryAndNotes(canvas, order, vatLabel, isMahabub, accentColor, y + 10f)
                }
            }

            drawFooter(canvas, pageNumber, totalPages)
            document.finishPage(page)
        }

        FileOutputStream(outFile).use { fos ->
            document.writeTo(fos)
        }
        document.close()
        logoBitmap?.recycle()
        return outFile
    }

    private data class PageSlice(
        val rows: List<OrderItemEntity>,
        val includeSummary: Boolean
    )

    private fun paginateItems(
        items: List<OrderItemEntity>,
        textPaint: TextPaint,
        columns: List<ColDef>,
        maxTableBottom: Float
    ): List<PageSlice> {
        if (items.isEmpty()) {
            return listOf(PageSlice(emptyList(), includeSummary = true))
        }

        val nameColWidth = ((columns.first { it.key == ColKey.NAME }.width) - 8f).toInt()
        val firstPageStartY = MARGIN + 92f + 8f + 92f + 8f + 22f
        val nextPageStartY = MARGIN + 30f + 8f + 22f

        val result = mutableListOf<PageSlice>()
        var currentRows = mutableListOf<OrderItemEntity>()
        var y = firstPageStartY

        for (item in items) {
            val rowHeight = measureRowHeight(item.itemName, nameColWidth, textPaint)
            if (y + rowHeight > maxTableBottom && currentRows.isNotEmpty()) {
                result.add(PageSlice(currentRows, includeSummary = false))
                currentRows = mutableListOf()
                y = nextPageStartY
            }
            currentRows.add(item)
            y += rowHeight
        }

        result.add(PageSlice(currentRows, includeSummary = true))
        return result
    }

    private fun drawCompanyHeader(
        canvas: Canvas,
        company: CompanyEntity,
        logo: Bitmap?,
        accentColor: Int,
        startY: Float
    ): Float {
        val headerHeight = 90f
        val rect = RectF(MARGIN, startY, PAGE_WIDTH - MARGIN, startY + headerHeight)

        val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentColor }
        canvas.drawRect(MARGIN, startY, PAGE_WIDTH - MARGIN, startY + 4f, barPaint)

        // Left contact block (English)
        val leftPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = TEXT_DARK
            textSize = 7.1f
        }
        val leftLines = buildList {
            add("Tel.: ${company.tel}")
            if (company.fax.isNotBlank()) add("Fax : ${company.fax}")
            add("P.O. Box : ${company.poBox}")
            add("Shop No : ${company.shopNo}")
            add(company.addressLine1)
            add(company.addressLine2)
        }.joinToString("\n")
        val leftLayout = buildStaticLayout(leftLines, leftPaint, 130, Layout.Alignment.ALIGN_NORMAL, 1.15f)
        canvas.save()
        canvas.translate(MARGIN + 2f, startY + 11f)
        leftLayout.draw(canvas)
        canvas.restore()

        // Right contact block (Arabic)
        val rightPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = TEXT_DARK
            textSize = 7.4f
        }
        val rightLines = buildList {
            add("تليفون: ${company.telAr}")
            if (company.faxAr.isNotBlank()) add("فاكس: ${company.faxAr}")
            add("ص.ب: ${company.poBox}")
            add("محل رقم: ${company.shopNo}")
            add(company.addressLine1Ar)
            add(company.addressLine2Ar)
        }.joinToString("\n")
        val rightLayout = buildStaticLayout(rightLines, rightPaint, 130, Layout.Alignment.ALIGN_OPPOSITE, 1.18f)
        canvas.save()
        canvas.translate(PAGE_WIDTH - MARGIN - 132f, startY + 10f)
        rightLayout.draw(canvas)
        canvas.restore()

        // Center area: logo + bilingual company name + email + TRN
        val centerLeft = MARGIN + 135f
        val centerWidth = CONTENT_WIDTH - 270f
        if (logo != null) {
            val logoSize = 44f
            val logoTop = startY + 15f
            val dst = RectF(centerLeft, logoTop, centerLeft + logoSize, logoTop + logoSize)
            val src = Rect(0, 0, logo.width, logo.height)
            canvas.drawBitmap(logo, src, dst, Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG))
        }

        val textStart = centerLeft + if (logo != null) 49f else 0f
        val textWidth = (centerWidth - if (logo != null) 49f else 0f).toInt().coerceAtLeast(100)

        val arNamePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentColor
            textSize = 11.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val arNameLayout = buildStaticLayout(company.nameAr, arNamePaint, textWidth, Layout.Alignment.ALIGN_CENTER, 1.0f)
        canvas.save()
        canvas.translate(textStart, startY + 8f)
        arNameLayout.draw(canvas)
        canvas.restore()

        var cy = startY + 8f + arNameLayout.height + 1f

        val enNamePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentColor
            textSize = if (company.nameEn.length > 22) 10.5f else 13.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val enNameLayout = buildStaticLayout(company.nameEn, enNamePaint, textWidth, Layout.Alignment.ALIGN_CENTER, 1.0f)
        canvas.save()
        canvas.translate(textStart, cy)
        enNameLayout.draw(canvas)
        canvas.restore()
        cy += enNameLayout.height + 2f

        if (company.taglineEn.isNotBlank()) {
            val tagPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = TEXT_MUTED
                textSize = 5.4f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val tagLayout = buildStaticLayout(company.taglineEn, tagPaint, textWidth, Layout.Alignment.ALIGN_CENTER, 1.05f)
            canvas.save()
            canvas.translate(textStart, cy)
            tagLayout.draw(canvas)
            canvas.restore()
            cy += tagLayout.height + 1.5f
        }

        val emailPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = TEXT_DARK
            textSize = 6.7f
        }
        val emailLayout = buildStaticLayout("Email: ${company.email}", emailPaint, textWidth, Layout.Alignment.ALIGN_CENTER, 1.0f)
        canvas.save()
        canvas.translate(textStart, cy)
        emailLayout.draw(canvas)
        canvas.restore()
        cy += emailLayout.height + 1.5f

        val trnPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentColor
            textSize = 8.4f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val trnLayout = buildStaticLayout("TRN : ${company.trn}", trnPaint, textWidth, Layout.Alignment.ALIGN_CENTER, 1.0f)
        canvas.save()
        canvas.translate(textStart, cy)
        trnLayout.draw(canvas)
        canvas.restore()

        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentColor
            strokeWidth = 1.4f
        }
        canvas.drawLine(MARGIN, rect.bottom, PAGE_WIDTH - MARGIN, rect.bottom, linePaint)
        return rect.bottom
    }

    private fun drawContinuationHeader(
        canvas: Canvas,
        company: CompanyEntity,
        orderNumber: String,
        accentColor: Int,
        startY: Float
    ): Float {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentColor
            textSize = 10f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText("${company.nameEn} — SALES ORDER $orderNumber (Continued)", MARGIN, startY + 14f, paint)
        val linePaint = Paint().apply {
            color = accentColor
            strokeWidth = 1f
        }
        canvas.drawLine(MARGIN, startY + 22f, PAGE_WIDTH - MARGIN, startY + 22f, linePaint)
        return startY + 24f
    }

    private fun drawOrderBannerAndMeta(
        canvas: Canvas,
        order: com.tokyosat.ordermaker.data.OrderEntity,
        accentColor: Int,
        startY: Float
    ): Float {
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentColor
            textSize = 14f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText("SALES ORDER", MARGIN, startY + 16f, titlePaint)

        val invType = InvoiceType.fromString(order.invoiceType)
        val badgeColor = when (invType) {
            InvoiceType.CREDIT -> Color.rgb(194, 65, 12)
            InvoiceType.CASH -> Color.rgb(21, 128, 61)
            InvoiceType.ADVANCE -> Color.rgb(29, 78, 216)
        }
        val badgeRect = RectF(PAGE_WIDTH / 2f - 44f, startY, PAGE_WIDTH / 2f + 44f, startY + 22f)
        canvas.drawRoundRect(badgeRect, 4f, 4f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = badgeColor })
        val badgeText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 10f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText(invType.label, badgeRect.centerX(), badgeRect.centerY() + 3.5f, badgeText)

        // Car No. box on right
        val carBoxRight = PAGE_WIDTH - MARGIN
        val carBoxLeft = carBoxRight - 106f
        val carLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentColor
            textSize = 9.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText("Car No:", carBoxLeft, startY + 15f, carLabelPaint)
        val carRect = RectF(carBoxLeft + 44f, startY, carBoxRight, startY + 22f)
        canvas.drawRoundRect(carRect, 3f, 3f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = LIGHT_BG })
        canvas.drawRoundRect(carRect, 3f, 3f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentColor
            style = Paint.Style.STROKE
            strokeWidth = 1f
        })
        val carValPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = TEXT_DARK
            textSize = 10.5f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText(order.carNo.ifBlank { "-" }, carRect.centerX(), carRect.centerY() + 3.8f, carValPaint)

        // Meta box
        val boxTop = startY + 28f
        val boxHeight = 60f
        val boxRect = RectF(MARGIN, boxTop, PAGE_WIDTH - MARGIN, boxTop + boxHeight)
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = BORDER_GRAY
            style = Paint.Style.STROKE
            strokeWidth = 0.8f
        }
        canvas.drawRoundRect(boxRect, 4f, 4f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = LIGHT_BG })
        canvas.drawRoundRect(boxRect, 4f, 4f, strokePaint)

        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = TEXT_MUTED
            textSize = 8f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val valPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = TEXT_DARK
            textSize = 9.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }

        // Left column: Customer
        canvas.drawText("CUSTOMER CODE", MARGIN + 10f, boxTop + 15f, labelPaint)
        canvas.drawText(order.customerCode.ifBlank { "-" }, MARGIN + 100f, boxTop + 15f, valPaint)

        canvas.drawText("CUSTOMER NAME", MARGIN + 10f, boxTop + 33f, labelPaint)
        val custNamePaint = TextPaint(valPaint)
        val custLayout = buildStaticLayout(order.customerName.ifBlank { "-" }, custNamePaint, 230, Layout.Alignment.ALIGN_NORMAL, 1.0f)
        canvas.save()
        canvas.translate(MARGIN + 100f, boxTop + 23f)
        custLayout.draw(canvas)
        canvas.restore()

        // Vertical divider
        val midX = PAGE_WIDTH - MARGIN - 190f
        canvas.drawLine(midX, boxTop + 6f, midX, boxRect.bottom - 6f, strokePaint)

        // Right column: Order No, Date & Salesman
        canvas.drawText("ORDER NO.", midX + 10f, boxTop + 15f, labelPaint)
        canvas.drawText(order.orderNumber, midX + 70f, boxTop + 15f, valPaint)

        canvas.drawText("DATE", midX + 10f, boxTop + 32f, labelPaint)
        canvas.drawText(CalcUtils.formatDateTime(order.orderTimestamp), midX + 70f, boxTop + 32f, valPaint.apply { textSize = 8.4f })

        val salesmanDisplay = buildString {
            if (order.salesmanId.isNotBlank()) append(order.salesmanId)
            if (order.salesmanName.isNotBlank()) {
                if (isNotEmpty()) append(" — ")
                append(order.salesmanName)
            }
        }.ifBlank { "-" }
        canvas.drawText("SALESMAN", midX + 10f, boxTop + 49f, labelPaint)
        canvas.drawText(salesmanDisplay.take(26), midX + 70f, boxTop + 49f, valPaint.apply { textSize = 8.4f })

        return boxRect.bottom
    }

    private fun drawTableHeader(
        canvas: Canvas,
        columns: List<ColDef>,
        accentColor: Int,
        startY: Float
    ): Float {
        val headerH = 22f
        canvas.drawRect(MARGIN, startY, PAGE_WIDTH - MARGIN, startY + headerH, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentColor })

        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 7.4f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }

        var x = MARGIN
        for (col in columns) {
            textPaint.textAlign = col.align
            val tx = when (col.align) {
                Paint.Align.LEFT -> x + 3f
                Paint.Align.RIGHT -> x + col.width - 3f
                Paint.Align.CENTER -> x + col.width / 2f
            }
            canvas.drawText(col.title, tx, startY + 14f, textPaint)
            x += col.width
        }
        return startY + headerH
    }

    private fun measureRowHeight(name: String, nameWidth: Int, paint: TextPaint): Float {
        val layout = buildStaticLayout(name, paint, nameWidth, Layout.Alignment.ALIGN_NORMAL, 1.08f)
        return (layout.height + 10f).coerceAtLeast(20f)
    }

    private fun drawTableRow(
        canvas: Canvas,
        columns: List<ColDef>,
        serialNo: Int,
        item: OrderItemEntity,
        textPaint: TextPaint,
        rowBgColor: Int?,
        startY: Float
    ): Float {
        val nameColWidth = (columns.first { it.key == ColKey.NAME }.width - 8f).toInt()
        val nameLayout = buildStaticLayout(item.itemName, textPaint, nameColWidth, Layout.Alignment.ALIGN_NORMAL, 1.08f)
        val rowH = (nameLayout.height + 10f).coerceAtLeast(20f)

        if (rowBgColor != null) {
            canvas.drawRect(MARGIN, startY, PAGE_WIDTH - MARGIN, startY + rowH, Paint().apply { color = rowBgColor })
        }

        val cellBorder = Paint().apply {
            color = BORDER_GRAY
            strokeWidth = 0.5f
        }
        val basePaint = Paint(textPaint)
        val textY = startY + 13f

        val rowTotalQty = CalcUtils.parseDecimal(item.saleQty).add(CalcUtils.parseDecimal(item.focQty))

        var x = MARGIN
        for (col in columns) {
            if (col.key == ColKey.NAME) {
                canvas.save()
                canvas.translate(x + 4f, startY + 5f)
                nameLayout.draw(canvas)
                canvas.restore()
            } else {
                val cellText = when (col.key) {
                    ColKey.SERIAL -> serialNo.toString()
                    ColKey.CODE -> item.itemCode
                    ColKey.NAME -> ""
                    ColKey.UNIT -> item.unit.ifBlank { "PCS" }
                    ColKey.SALE_QTY -> CalcUtils.formatQty(item.saleQty)
                    ColKey.FOC_QTY -> CalcUtils.formatQty(item.focQty)
                    ColKey.TOTAL_QTY -> CalcUtils.formatQty(rowTotalQty)
                    ColKey.PRICE -> CalcUtils.formatMoneyDisplay(item.unitPrice)
                    ColKey.VAT -> CalcUtils.formatMoneyDisplay(item.lineVat)
                    ColKey.TOTAL -> CalcUtils.formatMoneyDisplay(item.lineTotal)
                }
                basePaint.textAlign = col.align
                basePaint.typeface = if (col.key == ColKey.TOTAL || col.key == ColKey.TOTAL_QTY) {
                    Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                } else {
                    Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
                }
                val tx = when (col.align) {
                    Paint.Align.LEFT -> x + 3f
                    Paint.Align.RIGHT -> x + col.width - 3f
                    Paint.Align.CENTER -> x + col.width / 2f
                }
                canvas.drawText(cellText, tx, textY, basePaint)
            }
            canvas.drawLine(x, startY, x, startY + rowH, cellBorder)
            x += col.width
        }
        canvas.drawLine(x, startY, x, startY + rowH, cellBorder)
        canvas.drawLine(MARGIN, startY + rowH, PAGE_WIDTH - MARGIN, startY + rowH, cellBorder)
        return startY + rowH
    }

    private fun estimateSummaryHeight(notes: String, grandTotal: String): Float {
        val base = 118f
        val notesExtra = if (notes.isNotBlank()) 32f else 0f
        val wordsExtra = if (AmountInWords.toAedWords(grandTotal).length > 65) 14f else 0f
        return base + notesExtra + wordsExtra
    }

    private fun drawSummaryAndNotes(
        canvas: Canvas,
        order: com.tokyosat.ordermaker.data.OrderEntity,
        vatLabel: String,
        isMahabub: Boolean,
        accentColor: Int,
        startY: Float
    ) {
        val leftBoxWidth = 315f
        val totalsLeft = MARGIN + leftBoxWidth + 16f
        val totalsRight = PAGE_WIDTH - MARGIN

        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = BORDER_GRAY
            style = Paint.Style.STROKE
            strokeWidth = 0.8f
        }
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = TEXT_MUTED
            textSize = 7.8f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = TEXT_DARK
            textSize = 8.4f
        }

        // Qty summary pill (Tokyo Sat: Total Qty only | Mahabub: Sale + FOC + Total Qty)
        val qtyLine = if (isMahabub) {
            val combined = CalcUtils.parseDecimal(order.totalSaleQty).add(CalcUtils.parseDecimal(order.totalFocQty))
            "Sale Qty: ${CalcUtils.formatQty(order.totalSaleQty)}   |   FOC Qty: ${CalcUtils.formatQty(order.totalFocQty)}   |   Total Qty: ${CalcUtils.formatQty(combined)}"
        } else {
            "Total Qty: ${CalcUtils.formatQty(order.totalSaleQty)}"
        }
        val qtyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = TEXT_DARK
            textSize = 8.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val qtyRect = RectF(MARGIN, startY, MARGIN + leftBoxWidth, startY + 22f)
        canvas.drawRoundRect(qtyRect, 3f, 3f, Paint().apply { color = LIGHT_BG })
        canvas.drawRoundRect(qtyRect, 3f, 3f, strokePaint)
        canvas.drawText(qtyLine, MARGIN + 10f, startY + 14.5f, qtyPaint)

        // Amount in Words
        val words = AmountInWords.toAedWords(order.grandTotal)
        val wordsLayout = buildStaticLayout(words, TextPaint(bodyPaint).apply {
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD_ITALIC)
            textSize = 8.3f
        }, (leftBoxWidth - 16f).toInt(), Layout.Alignment.ALIGN_NORMAL, 1.2f)
        val wordsTop = startY + 28f
        val wordsH = (wordsLayout.height + 22f).coerceAtLeast(38f)
        val wordsRect = RectF(MARGIN, wordsTop, MARGIN + leftBoxWidth, wordsTop + wordsH)
        canvas.drawRoundRect(wordsRect, 3f, 3f, Paint().apply { color = Color.rgb(252, 250, 244) })
        canvas.drawRoundRect(wordsRect, 3f, 3f, Paint(strokePaint).apply { color = GOLD })
        canvas.drawText("AMOUNT IN WORDS", MARGIN + 8f, wordsTop + 12f, labelPaint.apply { color = GOLD })
        canvas.save()
        canvas.translate(MARGIN + 8f, wordsTop + 17f)
        wordsLayout.draw(canvas)
        canvas.restore()

        if (order.notes.isNotBlank()) {
            val notesTop = wordsRect.bottom + 8f
            val notesLayout = buildStaticLayout(order.notes, bodyPaint, (leftBoxWidth - 16f).toInt(), Layout.Alignment.ALIGN_NORMAL, 1.15f)
            canvas.drawText("NOTES:", MARGIN + 2f, notesTop + 10f, labelPaint.apply { color = TEXT_MUTED })
            canvas.save()
            canvas.translate(MARGIN + 2f, notesTop + 14f)
            notesLayout.draw(canvas)
            canvas.restore()
        }

        // Right side: Totals Box
        val rowH = 22f
        val boxBottom = startY + rowH * 3 + 28f
        val totalsRect = RectF(totalsLeft, startY, totalsRight, boxBottom)
        canvas.drawRoundRect(totalsRect, 4f, 4f, Paint().apply { color = Color.WHITE })
        canvas.drawRoundRect(totalsRect, 4f, 4f, strokePaint)

        val tLabel = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = TEXT_MUTED
            textSize = 8.4f
        }
        val tVal = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = TEXT_DARK
            textSize = 9f
            textAlign = Paint.Align.RIGHT
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }

        canvas.drawText("Subtotal (Excl. VAT)", totalsLeft + 10f, startY + 14.5f, tLabel)
        canvas.drawText("AED ${CalcUtils.formatMoneyDisplay(order.subtotal)}", totalsRight - 10f, startY + 14.5f, tVal)
        canvas.drawLine(totalsLeft, startY + rowH, totalsRight, startY + rowH, strokePaint)

        canvas.drawText(vatLabel, totalsLeft + 10f, startY + rowH + 14.5f, tLabel)
        canvas.drawText("AED ${CalcUtils.formatMoneyDisplay(order.vatTotal)}", totalsRight - 10f, startY + rowH + 14.5f, tVal)
        canvas.drawLine(totalsLeft, startY + rowH * 2, totalsRight, startY + rowH * 2, strokePaint)

        canvas.drawText("Invoice Type", totalsLeft + 10f, startY + rowH * 2 + 14.5f, tLabel)
        canvas.drawText(InvoiceType.fromString(order.invoiceType).label, totalsRight - 10f, startY + rowH * 2 + 14.5f, tVal)

        val gtTop = startY + rowH * 3
        val gtRect = RectF(totalsLeft, gtTop, totalsRight, boxBottom)
        canvas.drawRoundRect(gtRect, 3f, 3f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentColor })
        val gtLabel = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 9.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val gtVal = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 11f
            textAlign = Paint.Align.RIGHT
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText("GRAND TOTAL", totalsLeft + 10f, gtTop + 18f, gtLabel)
        canvas.drawText("AED ${CalcUtils.formatMoneyDisplay(order.grandTotal)}", totalsRight - 10f, gtTop + 18f, gtVal)
    }

    private fun drawFooter(canvas: Canvas, pageNumber: Int, totalPages: Int) {
        val y = PAGE_HEIGHT - MARGIN - 8f
        val linePaint = Paint().apply {
            color = BORDER_GRAY
            strokeWidth = 0.6f
        }
        canvas.drawLine(MARGIN, y - 14f, PAGE_WIDTH - MARGIN, y - 14f, linePaint)

        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = TEXT_MUTED
            textSize = 7.5f
        }
        canvas.drawText("Computer-generated Sales Order — All amounts in AED", MARGIN, y, paint)
        paint.textAlign = Paint.Align.RIGHT
        canvas.drawText("Page $pageNumber of $totalPages", PAGE_WIDTH - MARGIN, y, paint)
    }

    private fun buildStaticLayout(
        text: String,
        paint: TextPaint,
        width: Int,
        alignment: Layout.Alignment,
        spacingMult: Float
    ): StaticLayout {
        val safeWidth = width.coerceAtLeast(10)
        return StaticLayout.Builder
            .obtain(text, 0, text.length, paint, safeWidth)
            .setAlignment(alignment)
            .setLineSpacing(0f, spacingMult)
            .setIncludePad(false)
            .build()
    }
}
