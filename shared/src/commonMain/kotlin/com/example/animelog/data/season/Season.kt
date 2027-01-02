package com.example.animelog.data.season

import kotlinx.datetime.LocalDate

/** Annict's SeasonName values, in calendar order. */
enum class SeasonName(val apiValue: String, val label: String) {
    WINTER("winter", "Winter"),
    SPRING("spring", "Spring"),
    SUMMER("summer", "Summer"),
    AUTUMN("autumn", "Autumn"),
}

/** A broadcast season. [apiValue] is the format searchWorks(seasons:) takes, e.g. "2026-autumn". */
data class Season(val year: Int, val name: SeasonName) {
    val apiValue: String get() = "$year-${name.apiValue}"
    val label: String get() = "${name.label} $year"

    fun next(): Season =
        if (name == SeasonName.AUTUMN) Season(year + 1, SeasonName.WINTER) else Season(year, SeasonName.entries[name.ordinal + 1])

    fun previous(): Season =
        if (name == SeasonName.WINTER) Season(year - 1, SeasonName.AUTUMN) else Season(year, SeasonName.entries[name.ordinal - 1])

    companion object {
        /** Jan-Mar winter, Apr-Jun spring, Jul-Sep summer, Oct-Dec autumn (Annict's seasons). */
        fun of(date: LocalDate): Season = Season(date.year, SeasonName.entries[(date.month.ordinal) / 3])
    }
}
