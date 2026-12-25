package com.sanelink.app.ui.screens

import com.sanelink.app.ui.components.cappedTextSize
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class OnboardingSheetTest {

    @Test
    fun sheetTopIsNullUntilEveryStageIsMeasured() {
        assertNull(guideSheetTop(listOf(0f, 0f, 0f, 0f), listOf(false, false, false, false), 0f))
        assertNull(guideSheetTop(listOf(300f, 0f, 0f, 0f), listOf(true, false, false, false), 0f))
    }

    @Test
    fun stagesMeasuredAtZeroStillPaintTheSheetFromTheTop() {
        assertEquals(0f, guideSheetTop(listOf(0f, 0f, 0f, 0f), listOf(true, true, true, true), 1.5f)!!, 0f)
    }

    @Test
    fun sheetTopBlendsBetweenPagesMidSwipe() {
        val heights = listOf(400f, 200f, 300f, 100f)
        val measured = listOf(true, true, true, true)
        assertEquals(400f, guideSheetTop(heights, measured, 0f)!!, 0.001f)
        assertEquals(300f, guideSheetTop(heights, measured, 0.5f)!!, 0.001f)
        assertEquals(100f, guideSheetTop(heights, measured, 3f)!!, 0.001f)
        // Overscroll past either end stays on the end pages
        assertEquals(400f, guideSheetTop(heights, measured, -0.4f)!!, 0.001f)
        assertEquals(100f, guideSheetTop(heights, measured, 3.4f)!!, 0.001f)
    }

    @Test
    fun cappedTextSizeGrowsOnlyUpToTheCap() {
        assertEquals(14f, cappedTextSize(14f, 1f, 1.5f), 0.001f)
        // 14sp at 1.5x already renders 21dp; at 2.0x it still renders 21dp
        assertEquals(14f * 1.5f, cappedTextSize(14f, 2f, 1.5f) * 2f, 0.001f)
        assertEquals(14f, cappedTextSize(14f, 0.85f, 1.5f), 0.001f)
    }
}
