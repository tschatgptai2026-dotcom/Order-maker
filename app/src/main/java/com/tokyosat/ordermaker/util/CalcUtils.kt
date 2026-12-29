package com.tokyosat.ordermaker.util

import com.tokyosat.ordermaker.data.DraftOrderLine
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class CalculatedLine(
    val line: DraftOrderLine,
    val saleQty: BigDecimal,
    val focQty: BigDecimal,
    val unitPrice: BigDecimal,
    val lineSubtotal: BigDecimal,
    val lineVat: BigDecimal,
    val lineTotal: BigDecimal
)

data class OrderSummary(
    val lines: List<CalculatedLine>,
    val totalSaleQty: BigDecimal,
    val totalFocQty: BigDecimal,
    val subtotal: BigDecimal,
    val vatTotal: BigDecimal,
    val grandTotal: BigDecimal,
    val vatRatePercent: BigDecimal
)

object CalcUtils {
    private val HUNDRED = BigDecimal("100")
    private val moneySymbols = DecimalFormatSymbols(Locale.US)
    private val moneyDisplayFormat = DecimalFormat("#,##0.00", moneySymbols)

    fun parseDecimal(raw: String?): BigDecimal {
        if (raw.isNullOrBlank()) return BigDecimal.ZERO
        val cleaned = raw.trim().replace(",", "").replace("AED", "", ignoreCase = true).trim()
        return try {
            val bd = BigDecimal(cleaned)
            if (bd.signum() < 0) BigDecimal.ZERO else bd
        } catch (_: Exception) {
            BigDecimal.ZERO
        }
    }

    fun roundMoney(value: BigDecimal): BigDecimal =
        value.setScale(2, RoundingMode.HALF_UP)

    fun formatMoneyPlain(value: BigDecimal): String =
        roundMoney(value).toPlainString()

    fun formatMoneyPlain(raw: String?): String =
        formatMoneyPlain(parseDecimal(raw))

    fun formatMoneyDisplay(value: BigDecimal): String =
        moneyDisplayFormat.format(roundMoney(value))

    fun formatMoneyDisplay(raw: String?): String =
        formatMoneyDisplay(parseDecimal(raw))

    fun formatQty(value: BigDecimal): String {
        val stripped = value.stripTrailingZeros()
        return if (stripped.scale() <= 0) {
            stripped.setScale(0, RoundingMode.HALF_UP).toPlainString()
        } else {
            stripped.toPlainString()
        }
    }

    fun formatQty(raw: String?): String = formatQty(parseDecimal(raw))

    fun calculateLine(line: DraftOrderLine, vatRatePercent: BigDecimal): CalculatedLine {
        val saleQty = parseDecimal(line.saleQty)
        val focQty = parseDecimal(line.focQty)
        val unitPrice = parseDecimal(line.unitPrice)

        // VAT-exclusive pricing: FOC qty is free and excluded from monetary calculations
        val lineSubtotal = roundMoney(saleQty.multiply(unitPrice))
        val lineVat = roundMoney(
            lineSubtotal.multiply(vatRatePercent).divide(HUNDRED, 6, RoundingMode.HALF_UP)
        )
        val lineTotal = roundMoney(lineSubtotal.add(lineVat))

        return CalculatedLine(
            line = line,
            saleQty = saleQty,
            focQty = focQty,
            unitPrice = unitPrice,
            lineSubtotal = lineSubtotal,
            lineVat = lineVat,
            lineTotal = lineTotal
        )
    }

    fun calculateOrder(
        lines: List<DraftOrderLine>,
        vatRatePercent: BigDecimal = BigDecimal("5")
    ): OrderSummary {
        val calcLines = lines.map { calculateLine(it, vatRatePercent) }
        var totalSale = BigDecimal.ZERO
        var totalFoc = BigDecimal.ZERO
        var subtotal = BigDecimal.ZERO
        var vatTotal = BigDecimal.ZERO
        var grandTotal = BigDecimal.ZERO

        for (cl in calcLines) {
            totalSale = totalSale.add(cl.saleQty)
            totalFoc = totalFoc.add(cl.focQty)
            subtotal = subtotal.add(cl.lineSubtotal)
            vatTotal = vatTotal.add(cl.lineVat)
            grandTotal = grandTotal.add(cl.lineTotal)
        }

        return OrderSummary(
            lines = calcLines,
            totalSaleQty = totalSale,
            totalFocQty = totalFoc,
            subtotal = roundMoney(subtotal),
            vatTotal = roundMoney(vatTotal),
            grandTotal = roundMoney(grandTotal),
            vatRatePercent = vatRatePercent
        )
    }

    fun formatDateTime(timestampMs: Long): String =
        SimpleDateFormat("dd/MM/yyyy hh:mm a", Locale.US).format(Date(timestampMs))

    fun formatDate(timestampMs: Long): String =
        SimpleDateFormat("dd/MM/yyyy", Locale.US).format(Date(timestampMs))

    fun formatDateFile(timestampMs: Long): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(timestampMs))

    fun startOfDay(timestampMs: Long): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = timestampMs
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    fun endOfDay(timestampMs: Long): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = timestampMs
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 59)
            set(Calendar.SECOND, 59)
            set(Calendar.MILLISECOND, 999)
        }
        return cal.timeInMillis
    }

    fun daysAgoStart(days: Int): Long {
        val cal = Calendar.getInstance().apply {
            add(Calendar.DAY_OF_YEAR, -days)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    fun sanitizeDecimalInput(input: String, maxDecimals: Int = 3): String {
        val filtered = buildString {
            var hasDot = false
            var decCount = 0
            for (ch in input) {
                if (ch.isDigit()) {
                    if (!hasDot || decCount < maxDecimals) {
                        append(ch)
                        if (hasDot) decCount++
                    }
                } else if (ch == '.' && !hasDot) {
                    if (isEmpty()) append('0')
                    append('.')
                    hasDot = true
                }
            }
        }
        return filtered
    }
}
