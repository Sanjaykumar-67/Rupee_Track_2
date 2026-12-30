package com.example.domain.calculation

import com.example.domain.model.TransactionType
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

object MoneyUtils {
  const val DEFAULT_DAILY_BUDGET_PAISE: Long = 25_000L // ₹250.00
  const val MIN_BUDGET_PAISE: Long = 100L // ₹1.00
  const val MAX_BUDGET_PAISE: Long = 100_000_000L // ₹10,00,000.00

  private val indianSymbols = DecimalFormatSymbols(Locale("en", "IN"))

  fun parseRupeesToPaise(raw: String): Long? {
    val cleaned = raw
      .replace(",", "")
      .replace("₹", "")
      .replace("INR", "", ignoreCase = true)
      .replace("Rs.", "", ignoreCase = true)
      .replace("Rs", "", ignoreCase = true)
      .trim()
    if (cleaned.isEmpty()) return null
    return try {
      val bd = BigDecimal(cleaned).setScale(2, RoundingMode.HALF_UP)
      if (bd <= BigDecimal.ZERO) return null
      bd.movePointRight(2).longValueExact()
    } catch (_: Exception) {
      null
    }
  }

  fun parseNonNegativeRupeesToPaise(raw: String): Long? {
    val cleaned = raw
      .replace(",", "")
      .replace("₹", "")
      .replace("INR", "", ignoreCase = true)
      .replace("Rs.", "", ignoreCase = true)
      .replace("Rs", "", ignoreCase = true)
      .trim()
    if (cleaned.isEmpty()) return null
    return try {
      val bd = BigDecimal(cleaned).setScale(2, RoundingMode.HALF_UP)
      if (bd < BigDecimal.ZERO) return null
      bd.movePointRight(2).longValueExact()
    } catch (_: Exception) {
      null
    }
  }

  fun formatRupees(paise: Long, showDecimals: Boolean = true): String {
    val isNeg = paise < 0L
    val abs = kotlin.math.abs(paise)
    val rupees = abs / 100L
    val remPaise = abs % 100L
    val formattedInt = formatIndianGrouping(rupees)
    val body = if (showDecimals || remPaise != 0L) {
      String.format(Locale.US, "₹%s.%02d", formattedInt, remPaise)
    } else {
      "₹$formattedInt"
    }
    return if (isNeg) "−$body" else body
  }

  fun formatRupeesCompact(paise: Long): String {
    val isNeg = paise < 0L
    val abs = kotlin.math.abs(paise)
    val sign = if (isNeg) "−" else ""
    return when {
      abs >= 10_000_000_00L -> String.format(Locale.US, "%s₹%.1fCr", sign, abs / 1_000_000_000.0)
      abs >= 10_000_000L -> String.format(Locale.US, "%s₹%.1fL", sign, abs / 10_000_000.0)
      abs % 100L == 0L -> "$sign₹${formatIndianGrouping(abs / 100L)}"
      else -> formatRupees(paise, showDecimals = true)
    }
  }

  fun formatSignedRupees(amountPaise: Long, type: TransactionType): String {
    val magnitude = formatRupees(kotlin.math.abs(amountPaise), showDecimals = true)
    return when (type) {
      TransactionType.DEBIT -> "−$magnitude"
      TransactionType.CREDIT, TransactionType.REFUND -> "+$magnitude"
      TransactionType.TRANSFER -> magnitude
      TransactionType.UNKNOWN -> magnitude
    }
  }

  private fun formatIndianGrouping(value: Long): String {
    if (value < 1000L) return value.toString()
    val s = value.toString()
    val last3 = s.takeLast(3)
    val rest = s.dropLast(3)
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
    return sb.reverse().toString() + "," + last3
  }

  fun paiseToInputString(paise: Long): String {
    val rupees = paise / 100L
    val rem = paise % 100L
    return if (rem == 0L) rupees.toString() else String.format(Locale.US, "%d.%02d", rupees, rem)
  }

  @Suppress("unused")
  fun formatDecimalPaise(paise: Long): String {
    val df = DecimalFormat("#,##,##0.00", indianSymbols)
    return df.format(BigDecimal.valueOf(paise, 2))
  }
}

object DateUtilsLocal {
  fun millisToEpochDay(millis: Long, timeZone: TimeZone = TimeZone.getDefault()): Long {
    val cal = Calendar.getInstance(timeZone).apply { timeInMillis = millis }
    val year = cal.get(Calendar.YEAR)
    val month = cal.get(Calendar.MONTH)
    val day = cal.get(Calendar.DAY_OF_MONTH)
    val utcCal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
      clear()
      set(year, month, day, 0, 0, 0)
    }
    return utcCal.timeInMillis / 86_400_000L
  }

  fun todayEpochDay(timeZone: TimeZone = TimeZone.getDefault()): Long =
    millisToEpochDay(System.currentTimeMillis(), timeZone)

  fun epochDayToLocalStartMillis(epochDay: Long, timeZone: TimeZone = TimeZone.getDefault()): Long {
    val utcCal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
      timeInMillis = epochDay * 86_400_000L
    }
    val localCal = Calendar.getInstance(timeZone).apply {
      clear()
      set(
        utcCal.get(Calendar.YEAR),
        utcCal.get(Calendar.MONTH),
        utcCal.get(Calendar.DAY_OF_MONTH),
        0,
        0,
        0
      )
      set(Calendar.MILLISECOND, 0)
    }
    return localCal.timeInMillis
  }

  fun epochDayToLocalMiddayMillis(epochDay: Long, timeZone: TimeZone = TimeZone.getDefault()): Long =
    epochDayToLocalStartMillis(epochDay, timeZone) + 12L * 3_600_000L

  fun monthRangeEpochDays(year: Int, monthZeroIndexed: Int, timeZone: TimeZone = TimeZone.getDefault()): Pair<Long, Long> {
    val cal = Calendar.getInstance(timeZone).apply {
      clear()
      set(year, monthZeroIndexed, 1, 12, 0, 0)
    }
    val startDay = millisToEpochDay(cal.timeInMillis, timeZone)
    val maxDay = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
    return startDay to (startDay + maxDay - 1)
  }

  fun currentYearMonth(timeZone: TimeZone = TimeZone.getDefault()): Pair<Int, Int> {
    val cal = Calendar.getInstance(timeZone)
    return cal.get(Calendar.YEAR) to cal.get(Calendar.MONTH)
  }

  fun formatMonthYear(year: Int, monthZeroIndexed: Int): String {
    val cal = Calendar.getInstance().apply {
      clear()
      set(year, monthZeroIndexed, 1)
    }
    return SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(cal.time)
  }

  fun formatShortDate(millis: Long): String =
    SimpleDateFormat("d MMM", Locale.getDefault()).format(Date(millis))

  fun formatDayMonthYear(millis: Long): String =
    SimpleDateFormat("d MMM yyyy", Locale.getDefault()).format(Date(millis))

  fun formatEpochDayShort(epochDay: Long): String =
    formatShortDate(epochDayToLocalMiddayMillis(epochDay))

  fun formatEpochDayFull(epochDay: Long): String =
    formatDayMonthYear(epochDayToLocalMiddayMillis(epochDay))

  fun formatDateTime(millis: Long): String =
    SimpleDateFormat("d MMM yyyy, h:mm a", Locale.getDefault()).format(Date(millis))

  fun formatTime(millis: Long): String =
    SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(millis))

  fun formatGreeting(hourOfDay: Int = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)): String = when (hourOfDay) {
    in 5..11 -> "Good morning"
    in 12..16 -> "Good afternoon"
    in 17..21 -> "Good evening"
    else -> "Hello"
  }

  fun parseBankDateToMillis(dateStr: String, fallbackMillis: Long, timeZone: TimeZone = TimeZone.getDefault()): Long {
    val normalized = dateStr.trim()
      .replace('-', '/')
      .replace('.', '/')
    val patterns = listOf("dd/MM/yyyy", "dd/MM/yy", "d/M/yyyy", "d/M/yy", "yyyy/MM/dd", "dd/MMM/yyyy", "dd/MMM/yy", "dd MMM yyyy", "dd MMM yy")
    val fallbackCal = Calendar.getInstance(timeZone).apply { timeInMillis = fallbackMillis }
    for (pattern in patterns) {
      try {
        val sdf = SimpleDateFormat(pattern, Locale.ENGLISH).apply {
          isLenient = false
          this.timeZone = timeZone
          if (pattern.contains("yy") && !pattern.contains("yyyy")) {
            val centuryStart = Calendar.getInstance(timeZone).apply { set(2000, 0, 1, 0, 0, 0) }
            set2DigitYearStart(centuryStart.time)
          }
        }
        val parsed = sdf.parse(normalized) ?: continue
        val parsedCal = Calendar.getInstance(timeZone).apply { time = parsed }
        val year = parsedCal.get(Calendar.YEAR)
        if (year in 2010..2040) {
          // Preserve time-of-day from fallback SMS timestamp if it is on the same calendar day
          val isSameDay = parsedCal.get(Calendar.YEAR) == fallbackCal.get(Calendar.YEAR) &&
            parsedCal.get(Calendar.DAY_OF_YEAR) == fallbackCal.get(Calendar.DAY_OF_YEAR)
          if (isSameDay) {
            return fallbackMillis
          }
          parsedCal.set(Calendar.HOUR_OF_DAY, 12)
          parsedCal.set(Calendar.MINUTE, 0)
          parsedCal.set(Calendar.SECOND, 0)
          parsedCal.set(Calendar.MILLISECOND, 0)
          return parsedCal.timeInMillis
        }
      } catch (_: Exception) {
        // try next pattern
      }
    }
    return fallbackMillis
  }
}
