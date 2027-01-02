package com.example.animelog.data

import com.example.animelog.data.season.Season
import com.example.animelog.data.season.SeasonName
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals

class SeasonTest {
    @Test
    fun monthBoundaries() {
        assertEquals(Season(2026, SeasonName.WINTER), Season.of(LocalDate(2026, 1, 1)))
        assertEquals(Season(2026, SeasonName.WINTER), Season.of(LocalDate(2026, 3, 31)))
        assertEquals(Season(2026, SeasonName.SPRING), Season.of(LocalDate(2026, 4, 1)))
        assertEquals(Season(2026, SeasonName.SUMMER), Season.of(LocalDate(2026, 9, 30)))
        assertEquals(Season(2026, SeasonName.AUTUMN), Season.of(LocalDate(2026, 10, 1)))
        // annict.com showed 2026-autumn as this season on 2026-12-30
        assertEquals("2026-autumn", Season.of(LocalDate(2026, 12, 30)).apiValue)
    }

    @Test
    fun nextAndPreviousCrossTheYear() {
        assertEquals("2027-winter", Season(2026, SeasonName.AUTUMN).next().apiValue)
        assertEquals("2025-autumn", Season(2026, SeasonName.WINTER).previous().apiValue)
        val s = Season(2026, SeasonName.SPRING)
        assertEquals(s, s.next().previous())
    }
}
