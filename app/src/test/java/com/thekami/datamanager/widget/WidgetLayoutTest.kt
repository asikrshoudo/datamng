package com.thekami.datamanager.widget

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WidgetLayoutTest {
    @Test fun nominalPresetsShowTheExpectedContent() {
        WidgetSize.entries.forEach { size ->
            assertEquals(size, WidgetLayout.fit(size, size.width.toFloat(), size.height.toFloat()).content)
        }
        val large = WidgetLayout.fit(WidgetSize.LARGE, 220f, 220f)
        assertTrue(large.chart)
        assertTrue(large.storage)
    }

    @Test fun shortOrNarrowLaunchersPrioritizeUsageAndRefresh() {
        assertEquals(WidgetSize.SMALL, WidgetLayout.fit(WidgetSize.LARGE, 130f, 250f).content)
        assertEquals(WidgetSize.MEDIUM, WidgetLayout.fit(WidgetSize.LARGE, 210f, 115f).content)
        assertFalse(WidgetLayout.fit(WidgetSize.LARGE, 210f, 184f).storage)
        assertEquals(WidgetSize.SMALL, WidgetLayout.fit(WidgetSize.MEDIUM, 210f, 96f, 2f).content)
    }

    @Test fun resizingNeverAddsAnotherPresetsSections() {
        assertEquals(WidgetSize.SMALL, WidgetLayout.fit(WidgetSize.SMALL, 380f, 380f).content)
        assertEquals(WidgetSize.MEDIUM, WidgetLayout.fit(WidgetSize.MEDIUM, 380f, 380f).content)
    }

    @Test fun historyKeepsMissingDaysSeparateFromMeasuredZeroes() {
        val input = listOf(5L, null, 0L, 20L, null, null, 8L)
        assertEquals(listOf(listOf(IndexedValue(0, 5L)), listOf(IndexedValue(2, 0L), IndexedValue(3, 20L)),
            listOf(IndexedValue(6, 8L))), continuousRuns(input))
    }
}
