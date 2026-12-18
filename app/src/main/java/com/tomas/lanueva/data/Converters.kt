package com.tomas.lanueva.data

import androidx.room.TypeConverter
import java.time.Instant
import java.time.LocalDate

// Room solo guarda tipos simples; estos conversores traducen los tipos de la app a columnas.
// Los enums (UnitType, PaymentMethod) Room ya los guarda por nombre: no renombrar sus constantes.
class Converters {
    @TypeConverter
    fun localDateToEpochDay(date: LocalDate?): Long? = date?.toEpochDay()

    @TypeConverter
    fun epochDayToLocalDate(epochDay: Long?): LocalDate? = epochDay?.let(LocalDate::ofEpochDay)

    @TypeConverter
    fun instantToEpochMilli(instant: Instant?): Long? = instant?.toEpochMilli()

    @TypeConverter
    fun epochMilliToInstant(epochMilli: Long?): Instant? = epochMilli?.let(Instant::ofEpochMilli)
}
