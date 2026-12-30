package com.tomas.lanueva.util

import com.tomas.lanueva.data.catalog.UnitType
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val SPANISH = Locale.forLanguageTag("es-AR")

// Símbolos fijos (no los del sistema) para que el formato sea siempre el argentino: 1.234
private val SYMBOLS = DecimalFormatSymbols(Locale.ROOT).apply {
    groupingSeparator = '.'
    decimalSeparator = ','
}
private val PESOS = DecimalFormat("#,##0", SYMBOLS)
private val KILOS = DecimalFormat("#,##0.###", SYMBOLS)
private val PERCENT = DecimalFormat("#,##0.#", SYMBOLS)

/** Pesos enteros: $ 4.500 */
fun formatPesos(amount: Long): String = (if (amount < 0) "- $ " else "$ ") + PESOS.format(kotlin.math.abs(amount))

/** Gramos como se dicen en el mostrador: 250 g, 1 kg, 1,25 kg. */
fun formatGrams(grams: Long): String =
    if (grams < 1000) "$grams g" else KILOS.format(grams / 1000.0) + " kg"

/** Cantidad según cómo se vende: "3" o "250 g". */
fun formatQuantity(unitType: UnitType, quantity: Long): String =
    if (unitType == UnitType.GRAM) formatGrams(quantity) else "$quantity"

/** +12,5 % / -3 % */
fun formatPercent(value: Double): String {
    val sign = if (value > 0) "+" else ""
    return sign + PERCENT.format(value) + " %"
}

private val TIME = DateTimeFormatter.ofPattern("HH:mm")
private val DATE_LONG = DateTimeFormatter.ofPattern("EEEE d 'de' MMMM", SPANISH)
private val DATE_SHORT = DateTimeFormatter.ofPattern("EEE d/M", SPANISH)

fun formatTime(instant: Instant, zone: ZoneId = ZoneId.systemDefault()): String =
    TIME.format(instant.atZone(zone))

fun formatDateLong(date: LocalDate): String = DATE_LONG.format(date).replaceFirstChar { it.uppercase() }

fun formatDateShort(date: LocalDate): String = DATE_SHORT.format(date).replaceFirstChar { it.uppercase() }
