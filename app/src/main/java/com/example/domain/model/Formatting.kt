package com.example.domain.model

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

object Formatting {

    fun parseRupeesToPaise(input: String): Long? {
        val cleaned = input.trim().replace(",", "").replace("₹", "").trim()
        if (cleaned.isEmpty()) return null
        val value = cleaned.toDoubleOrNull() ?: return null
        if (value.isNaN() || value.isInfinite()) return null
        return (value * 100.0).roundToLong()
    }

    fun paiseToInputString(paise: Long): String {
        if (paise == 0L) return ""
        val absVal = abs(paise)
        val rupees = absVal / 100L
        val rem = absVal % 100L
        val sign = if (paise < 0L) "-" else ""
        return if (rem == 0L) {
            "$sign$rupees"
        } else {
            val dec = rem.toString().padStart(2, '0').trimEnd('0')
            "$sign$rupees.$dec"
        }
    }

    fun formatCurrency(
        paise: Long,
        currency: CurrencyOption = CurrencyOption.INR,
        showDecimalsIfWhole: Boolean = false,
        showPlusSign: Boolean = false
    ): String {
        val sign = when {
            paise < 0L -> "-"
            paise > 0L && showPlusSign -> "+"
            else -> ""
        }
        val absPaise = abs(paise)
        val whole = absPaise / 100L
        val fraction = (absPaise % 100L).toInt()

        val formattedWhole = if (currency == CurrencyOption.INR) {
            formatIndianGrouping(whole)
        } else {
            formatWesternGrouping(whole)
        }

        val decimalPart = if (fraction != 0 || showDecimalsIfWhole) {
            ".${fraction.toString().padStart(2, '0')}"
        } else {
            ""
        }
        return "$sign${currency.symbol}$formattedWhole$decimalPart"
    }

    private fun formatIndianGrouping(value: Long): String {
        val str = value.toString()
        if (str.length <= 3) return str
        val lastThree = str.takeLast(3)
        val rest = str.dropLast(3)
        val sb = StringBuilder()
        var count = 0
        for (i in rest.length - 1 downTo 0) {
            sb.append(rest[i])
            count++
            if (count == 2 && i != 0) {
                sb.append(',')
                count = 0
            }
        }
        return sb.reverse().toString() + "," + lastThree
    }

    private fun formatWesternGrouping(value: Long): String {
        val str = value.toString()
        if (str.length <= 3) return str
        val sb = StringBuilder()
        var count = 0
        for (i in str.length - 1 downTo 0) {
            sb.append(str[i])
            count++
            if (count == 3 && i != 0) {
                sb.append(',')
                count = 0
            }
        }
        return sb.reverse().toString()
    }

    fun formatCompactCurrency(paise: Long, currency: CurrencyOption = CurrencyOption.INR): String {
        val sign = if (paise < 0L) "-" else ""
        val rupees = abs(paise) / 100.0
        return when {
            currency == CurrencyOption.INR && rupees >= 10_000_000.0 ->
                String.format(Locale.US, "%s%s%.2fCr", sign, currency.symbol, rupees / 10_000_000.0)
            currency == CurrencyOption.INR && rupees >= 100_000.0 ->
                String.format(Locale.US, "%s%s%.2fL", sign, currency.symbol, rupees / 100_000.0)
            rupees >= 1_000.0 ->
                String.format(Locale.US, "%s%s%.1fK", sign, currency.symbol, rupees / 1_000.0)
            else -> formatCurrency(paise, currency)
        }
    }

    fun formatDate(
        millis: Long,
        pattern: DateFormatPattern = DateFormatPattern.DD_MM_YYYY
    ): String {
        val sdf = SimpleDateFormat(pattern.pattern, Locale.ENGLISH)
        return sdf.format(Date(millis))
    }

    fun formatDateTime(
        millis: Long,
        pattern: DateFormatPattern = DateFormatPattern.DD_MM_YYYY
    ): String {
        val sdf = SimpleDateFormat("${pattern.pattern} hh:mm a", Locale.ENGLISH)
        return sdf.format(Date(millis))
    }

    fun startOfDay(millis: Long): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = millis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    fun endOfDay(millis: Long): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = millis
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 59)
            set(Calendar.SECOND, 59)
            set(Calendar.MILLISECOND, 999)
        }
        return cal.timeInMillis
    }

    fun startOfWeek(millis: Long): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = startOfDay(millis)
            firstDayOfWeek = Calendar.MONDAY
            set(Calendar.DAY_OF_WEEK, Calendar.MONDAY)
        }
        return cal.timeInMillis
    }

    fun endOfWeek(millis: Long): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = startOfWeek(millis)
            add(Calendar.DAY_OF_YEAR, 6)
        }
        return endOfDay(cal.timeInMillis)
    }

    fun startOfMonth(year: Int, monthZeroBased: Int): Long {
        val cal = Calendar.getInstance().apply {
            clear()
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, monthZeroBased)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        return cal.timeInMillis
    }

    fun endOfMonth(year: Int, monthZeroBased: Int): Long {
        val cal = Calendar.getInstance().apply {
            clear()
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, monthZeroBased)
            set(Calendar.DAY_OF_MONTH, getActualMaximum(Calendar.DAY_OF_MONTH))
        }
        return endOfDay(cal.timeInMillis)
    }

    fun startOfYear(year: Int): Long {
        val cal = Calendar.getInstance().apply {
            clear()
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, Calendar.JANUARY)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        return cal.timeInMillis
    }

    fun endOfYear(year: Int): Long {
        val cal = Calendar.getInstance().apply {
            clear()
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, Calendar.DECEMBER)
            set(Calendar.DAY_OF_MONTH, 31)
        }
        return endOfDay(cal.timeInMillis)
    }

    fun monthShortLabel(year: Int, monthZeroBased: Int): String {
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, monthZeroBased)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        return SimpleDateFormat("MMM", Locale.ENGLISH).format(cal.time)
    }

    fun monthYearLabel(year: Int, monthZeroBased: Int): String {
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, monthZeroBased)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        return SimpleDateFormat("MMMM yyyy", Locale.ENGLISH).format(cal.time)
    }
}
