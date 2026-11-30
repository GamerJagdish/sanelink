package com.sanelink.app.ui.screens

import androidx.graphics.shapes.RoundedPolygon
import androidx.graphics.shapes.circle
import org.junit.Assert.assertEquals
import org.junit.Test

class GuideShapeFitTest {

    @Test
    fun roundShapeNeedsNoScaling() {
        val circle = RoundedPolygon.circle(numVertices = 8, radius = 0.5f, centerX = 0.5f, centerY = 0.5f)
        assertEquals(1f, fitInSquare(circle), 0.02f)
    }

    @Test
    fun cornersReachingPastTheCircleShrinkToFitAnyTurn() {
        // A square's corners sit √2/2 from its center: turned 45° it would poke out of its box
        val square = RoundedPolygon(floatArrayOf(0f, 0f, 1f, 0f, 1f, 1f, 0f, 1f))
        assertEquals(0.7071f, fitInSquare(square), 0.01f)
    }
}
