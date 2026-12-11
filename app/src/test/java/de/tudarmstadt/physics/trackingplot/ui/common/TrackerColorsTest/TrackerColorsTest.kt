package de.tudarmstadt.physics.trackingplot.ui.common.TrackerColorsTest
import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Test
import de.tudarmstadt.physics.trackingplot.ui.common.ColorPalette
import de.tudarmstadt.physics.trackingplot.ui.common.TrackerColors



class TrackerColorsTest {
    @Test
    fun standardPaletteReturnsRedGreenAndBlueInOrder() {
        val originalPalette = TrackerColors.palette

        try {
            TrackerColors.palette = ColorPalette.STANDARD

            assertEquals("Tracker index 0 | Standard Palette", Color(0xFFE53935), TrackerColors.color(0))
            assertEquals("Tracker index 1 | Standard Palette", Color(0xFF43A047), TrackerColors.color(1))
            assertEquals("Tracker index 2 | Standard Palette", Color(0xFF1E88E5), TrackerColors.color(2))
        } finally {
            TrackerColors.palette = originalPalette
        }
    }

    @Test
    fun colorblindPaletteReturnsBlueOrangeAndPinkInOrder() {
        val originalPalette = TrackerColors.palette

        try {
            TrackerColors.palette = ColorPalette.COLORBLIND

            assertEquals("Tracker index 0 | Colorblind Palette", Color(0xFF1E88E5), TrackerColors.color(0))
            assertEquals("Tracker index 1 | Colorblind Palette", Color(0xFFEB8C00), TrackerColors.color(1))
            assertEquals("Tracker index 2 | Colorblind Palette", Color(0xFFCC79A7), TrackerColors.color(2))

        } finally {
            TrackerColors.palette = originalPalette
        }
    }

    @Test
    fun outOfBoundIndicesReturnGrey() {
        assertEquals("Tracker index -1", Color.Gray, TrackerColors.color(-1))
        assertEquals("Tracker index 4", Color.Gray, TrackerColors.color(4))

    }

}