package de.tudarmstadt.physics.trackingplot.ui.common

/*новый код*/
enum class ChartType(val isTimeBased: Boolean) {
    POSITION(true),
    VELOCITY(true),
    VX_VY(false),
    VELOCITY_X(false),
    VELOCITY_Y(false),
}
