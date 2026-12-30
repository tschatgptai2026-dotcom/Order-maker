package com.tokyosat.ordermaker.util

import android.content.Context
import com.tokyosat.ordermaker.data.CompanyEntity
import com.tokyosat.ordermaker.data.OrderWithItems
import java.io.File

object OrderCsvExporter {

    fun exportDetailedCsv(
        context: Context,
        companiesById: Map<Long, CompanyEntity>,
        orders: List<OrderWithItems>,
        fileTag: String
    ): File {
        val dir = File(context.filesDir, "exports").apply { mkdirs() }
        val file = File(dir, "orders_${fileTag}_${CalcUtils.formatDateFile(System.currentTimeMillis())}.csv")

        val content = buildString {
            // UTF-8 BOM so Excel opens Arabic/special characters cleanly
            append('\uFEFF')
            appendLine(
                listOf(
                    "Company",
                    "Order No",
                    "Date",
                    "Invoice Type",
                    "Car No",
                    "Salesman ID",
                    "Salesman Name",
                    "Customer Code",
                    "Customer Name",
                    "Item Code",
                    "Item Name",
                    "Unit",
                    "Sale Qty",
                    "FOC Qty",
                    "Total Qty",
                    "Unit Price (Excl VAT)",
                    "Subtotal (Excl VAT)",
                    "VAT 5%",
                    "Line Total (AED)",
                    "Order Subtotal",
                    "Order VAT",
                    "Order Grand Total (AED)",
                    "Notes"
                ).joinToString(",")
            )

            for (ow in orders) {
                val o = ow.order
                val companyName = companiesById[o.companyId]?.nameEn ?: "Company ${o.companyId}"
                val dateStr = CalcUtils.formatDateTime(o.orderTimestamp)

                if (ow.items.isEmpty()) {
                    appendLine(
                        listOf(
                            companyName, o.orderNumber, dateStr, o.invoiceType, o.carNo,
                            o.salesmanId, o.salesmanName,
                            o.customerCode, o.customerName, "", "", "", "0", "0", "0", "0.00",
                            "0.00", "0.00", "0.00", o.subtotal, o.vatTotal, o.grandTotal, o.notes
                        ).joinToString(",") { CsvXlsxImporter.csvEscape(it) }
                    )
                } else {
                    for (it in ow.items) {
                        val totalQty = CalcUtils.formatQty(
                            CalcUtils.parseDecimal(it.saleQty).add(CalcUtils.parseDecimal(it.focQty))
                        )
                        appendLine(
                            listOf(
                                companyName, o.orderNumber, dateStr, o.invoiceType, o.carNo,
                                o.salesmanId, o.salesmanName,
                                o.customerCode, o.customerName, it.itemCode, it.itemName,
                                it.unit, it.saleQty, it.focQty, totalQty, it.unitPrice,
                                it.lineSubtotal, it.lineVat, it.lineTotal,
                                o.subtotal, o.vatTotal, o.grandTotal, o.notes
                            ).joinToString(",") { v -> CsvXlsxImporter.csvEscape(v) }
                        )
                    }
                }
            }
        }

        file.writeText(content, Charsets.UTF_8)
        return file
    }
}
