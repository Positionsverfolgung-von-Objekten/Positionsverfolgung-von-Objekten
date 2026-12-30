package de.tudarmstadt.physics.trackingplot.ui.common

//new
enum class ChartType(val isTimeBased: Boolean) {
    POSITION(true),
    VELOCITY(true),
    TRAJECTORY(false), // new: for y(x)
    VX_VY(false),
    VELOCITY_X(false),
    VELOCITY_Y(false)
}