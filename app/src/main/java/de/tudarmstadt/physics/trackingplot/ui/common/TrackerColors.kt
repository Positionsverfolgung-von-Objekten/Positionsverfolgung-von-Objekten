package de.tudarmstadt.physics.trackingplot.ui.common

import androidx.compose.ui.graphics.Color
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

/** Which set of display colours the trackers use. */
enum class ColorPalette {
    STANDARD,  // red, green, blue
    COLORBLIND // blue, orange, pink
}

/** Display colour and name of each tracker slot (by index) used consistently across all screens. */
object TrackerColors {
    /** Currently selected palette. Compose redraws everything that reads it when it changes. */
    var palette by mutableStateOf(ColorPalette.STANDARD)

    private val standardColors = listOf(
        Color(0xFFE53935), // red
        Color(0xFF43A047), // green
        Color(0xFF1E88E5)  // blue
    )

    private val colorblindColors = listOf(
        Color(0xFF1E88E5), // blue
        Color(0xFFEB8C00), // orange
        Color(0xFFCC79A7)  // pink
    )

    fun color(trackerIndex: Int): Color {
       val colors =  when (palette) {
            ColorPalette.STANDARD -> standardColors
            ColorPalette.COLORBLIND -> colorblindColors
        }
        return colors.getOrElse(trackerIndex) { Color.Gray }
    }


    /** 1-based human readable name, e.g. "Tracker 2". */
    fun name(trackerIndex: Int): String = "Tracker ${trackerIndex + 1}"
}
