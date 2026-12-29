package com.tokyosat.ordermaker.util

import java.math.BigDecimal
import java.math.RoundingMode

object AmountInWords {
    private val ones = arrayOf(
        "", "One", "Two", "Three", "Four", "Five", "Six", "Seven", "Eight", "Nine",
        "Ten", "Eleven", "Twelve", "Thirteen", "Fourteen", "Fifteen", "Sixteen",
        "Seventeen", "Eighteen", "Nineteen"
    )

    private val tens = arrayOf(
        "", "", "Twenty", "Thirty", "Forty", "Fifty", "Sixty", "Seventy", "Eighty", "Ninety"
    )

    fun toAedWords(amount: BigDecimal, currencyName: String = "UAE Dirhams"): String {
        val rounded = amount.setScale(2, RoundingMode.HALF_UP)
        val whole = rounded.toLong()
        val fils = rounded.subtract(BigDecimal.valueOf(whole))
            .multiply(BigDecimal("100"))
            .setScale(0, RoundingMode.HALF_UP)
            .toInt()

        if (whole == 0L && fils == 0) {
            return "$currencyName Zero Only"
        }

        val wholeWords = if (whole == 0L) "Zero" else convertNumber(whole)
        return if (fils > 0) {
            val filsWords = convertNumber(fils.toLong())
            "$currencyName $wholeWords and Fils $filsWords Only"
        } else {
            "$currencyName $wholeWords Only"
        }
    }

    fun toAedWords(raw: String): String = toAedWords(CalcUtils.parseDecimal(raw))

    private fun convertNumber(number: Long): String {
        if (number == 0L) return ""
        val parts = mutableListOf<String>()
        var remaining = number

        val billions = remaining / 1_000_000_000L
        if (billions > 0) {
            parts.add("${convertBelowThousand(billions.toInt())} Billion")
            remaining %= 1_000_000_000L
        }

        val millions = remaining / 1_000_000L
        if (millions > 0) {
            parts.add("${convertBelowThousand(millions.toInt())} Million")
            remaining %= 1_000_000L
        }

        val thousands = remaining / 1_000L
        if (thousands > 0) {
            parts.add("${convertBelowThousand(thousands.toInt())} Thousand")
            remaining %= 1_000L
        }

        if (remaining > 0) {
            parts.add(convertBelowThousand(remaining.toInt()))
        }

        return parts.joinToString(" ").trim()
    }

    private fun convertBelowThousand(n: Int): String {
        val parts = mutableListOf<String>()
        val hundred = n / 100
        val rem = n % 100
        if (hundred > 0) {
            parts.add("${ones[hundred]} Hundred")
        }
        if (rem >= 20) {
            val t = tens[rem / 10]
            val o = ones[rem % 10]
            parts.add(if (o.isNotEmpty()) "$t $o" else t)
        } else if (rem > 0) {
            parts.add(ones[rem])
        }
        return parts.joinToString(" ")
    }
}
