package com.example

import androidx.compose.ui.geometry.Offset
import com.example.auth.UserAuthRoleProfile
import com.example.data.model.StaffProfile
import com.example.ui.components.ZoomMath
import com.example.util.AppFontSizeOption
import com.example.util.DisplayZoomOption
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class InAppZoomAndDisplayScaleTest {

    @Test
    fun zoomMath_clampsScaleBetweenMinAndMax() {
        assertEquals(ZoomMath.MIN_SCALE, ZoomMath.clampScale(0.25f), 0.0001f)
        assertEquals(ZoomMath.MIN_SCALE, ZoomMath.clampScale(Float.NaN), 0.0001f)
        assertEquals(ZoomMath.MIN_SCALE, ZoomMath.clampScale(Float.POSITIVE_INFINITY), 0.0001f)
        assertEquals(1.75f, ZoomMath.clampScale(1.75f), 0.0001f)
        assertEquals(ZoomMath.MAX_SCALE, ZoomMath.clampScale(4.5f), 0.0001f)
    }

    @Test
    fun zoomMath_doubleTapTogglesBetweenDefaultAndTwoX() {
        assertEquals(ZoomMath.DOUBLE_TAP_SCALE, ZoomMath.nextDoubleTapScale(1.0f), 0.0001f)
        assertEquals(ZoomMath.DOUBLE_TAP_SCALE, ZoomMath.nextDoubleTapScale(1.05f), 0.0001f)
        assertEquals(ZoomMath.MIN_SCALE, ZoomMath.nextDoubleTapScale(1.5f), 0.0001f)
        assertEquals(ZoomMath.MIN_SCALE, ZoomMath.nextDoubleTapScale(2.0f), 0.0001f)
        assertEquals(ZoomMath.MIN_SCALE, ZoomMath.nextDoubleTapScale(3.0f), 0.0001f)
    }

    @Test
    fun zoomMath_stepScaleAndFormatPercent() {
        val increased = ZoomMath.stepScale(1.0f, ZoomMath.STEP_DELTA)
        assertEquals(1.25f, increased, 0.0001f)
        assertEquals("125%", ZoomMath.formatPercent(increased))

        val cappedMax = ZoomMath.stepScale(3.0f, ZoomMath.STEP_DELTA)
        assertEquals(3.0f, cappedMax, 0.0001f)

        val cappedMin = ZoomMath.stepScale(1.0f, -ZoomMath.STEP_DELTA)
        assertEquals(1.0f, cappedMin, 0.0001f)
    }

    @Test
    fun zoomMath_clampOffsetPreventsPanningAt1xAndRespectsBoundsAt2x() {
        assertEquals(
            Offset.Zero,
            ZoomMath.clampOffset(Offset(150f, -200f), scale = 1.0f, viewportWidth = 1000f, viewportHeight = 2000f)
        )

        // At 2.0x on a 1000x2000 viewport: maxX = 500f, maxY = 1000f
        val clamped = ZoomMath.clampOffset(
            Offset(850f, -1500f),
            scale = 2.0f,
            viewportWidth = 1000f,
            viewportHeight = 2000f
        )
        assertEquals(500f, clamped.x, 0.01f)
        assertEquals(-1000f, clamped.y, 0.01f)
    }

    @Test
    fun zoomMath_globalZoomSupportsZoomOutTo75PercentAndFocalPinch() {
        assertEquals(0.75f, ZoomMath.GLOBAL_MIN_SCALE, 0.0001f)
        assertEquals(
            0.75f,
            ZoomMath.clampScale(0.40f, minScale = ZoomMath.GLOBAL_MIN_SCALE),
            0.0001f
        )
        assertEquals(
            0.75f,
            ZoomMath.stepScale(1.0f, -ZoomMath.STEP_DELTA, minScale = ZoomMath.GLOBAL_MIN_SCALE),
            0.0001f
        )

        // Zooming out below 1.0x keeps content centered at Offset.Zero
        assertEquals(
            Offset.Zero,
            ZoomMath.computeFocalPinchOffset(
                currentOffset = Offset(120f, -180f),
                currentScale = 1.25f,
                targetScale = 0.85f,
                centroid = Offset(200f, 300f),
                panChange = Offset(10f, 10f),
                viewportWidth = 1000f,
                viewportHeight = 2000f
            )
        )

        // Zooming in at top focal centroid (500, 200) shifts content down (+800) so point stays under fingers
        val focal = ZoomMath.computeFocalPinchOffset(
            currentOffset = Offset.Zero,
            currentScale = 1.0f,
            targetScale = 2.0f,
            centroid = Offset(500f, 200f),
            panChange = Offset.Zero,
            viewportWidth = 1000f,
            viewportHeight = 2000f
        )
        assertEquals(0f, focal.x, 0.01f)
        assertEquals(800f, focal.y, 0.01f)
    }

    @Test
    fun displayZoomOption_exposesFivePresetsFrom85To150Percent() {
        assertEquals(5, DisplayZoomOption.entries.size)
        assertEquals(
            listOf("85%", "100%", "115%", "130%", "150%"),
            DisplayZoomOption.entries.map { it.percentLabel }
        )
        assertEquals(DisplayZoomOption.ZOOM_100, DisplayZoomOption.DEFAULT)
        assertFalse(DisplayZoomOption.ZOOM_85.canDecrease)
        assertTrue(DisplayZoomOption.ZOOM_85.canIncrease)
        assertEquals(DisplayZoomOption.ZOOM_115, DisplayZoomOption.ZOOM_100.increased())
        assertEquals(DisplayZoomOption.ZOOM_85, DisplayZoomOption.ZOOM_100.decreased())
        assertFalse(DisplayZoomOption.ZOOM_150.canIncrease)
    }

    @Test
    fun displayZoomOption_parsesAndClampsRemoteAndLegacyValues() {
        assertEquals(DisplayZoomOption.ZOOM_85, DisplayZoomOption.fromScale(0.50f))
        assertEquals(DisplayZoomOption.ZOOM_100, DisplayZoomOption.fromScale(null))
        assertEquals(DisplayZoomOption.ZOOM_100, DisplayZoomOption.fromScale(Float.NaN))
        assertEquals(DisplayZoomOption.ZOOM_115, DisplayZoomOption.fromScale(1.16f))
        assertEquals(DisplayZoomOption.ZOOM_150, DisplayZoomOption.fromScale(2.0f))

        assertEquals(DisplayZoomOption.ZOOM_130, DisplayZoomOption.fromName("130%"))
        assertEquals(DisplayZoomOption.ZOOM_100, DisplayZoomOption.fromName("100% Default"))
        assertEquals(DisplayZoomOption.ZOOM_115, DisplayZoomOption.fromName("ZOOM_115"))
        assertEquals(DisplayZoomOption.ZOOM_150, DisplayZoomOption.fromLegacyOption(AppFontSizeOption.ZOOM_150))
        assertEquals(AppFontSizeOption.ZOOM_100, DisplayZoomOption.ZOOM_100.toLegacyFontOption())
    }

    @Test
    fun profileModels_preservePreferredZoomScaleField() {
        val defaultStaff = StaffProfile()
        assertNull(defaultStaff.preferredZoomScale)

        val customStaff = StaffProfile(id = "u1", preferredZoomScale = 1.30)
        assertEquals(1.30, customStaff.preferredZoomScale ?: 0.0, 0.0001)

        val defaultAuthProfile = UserAuthRoleProfile()
        assertNull(defaultAuthProfile.preferredZoomScale)

        val customAuthProfile = UserAuthRoleProfile(uid = "u2", preferredZoomScale = 1.15)
        assertEquals(1.15, customAuthProfile.preferredZoomScale ?: 0.0, 0.0001)
    }
}
