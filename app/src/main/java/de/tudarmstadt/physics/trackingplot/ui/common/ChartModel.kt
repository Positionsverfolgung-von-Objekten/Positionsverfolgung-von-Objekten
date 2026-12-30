package de.tudarmstadt.physics.trackingplot.ui.common

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateSetOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.toArgb
import com.github.mikephil.charting.components.Legend
import com.github.mikephil.charting.data.Entry
import com.github.mikephil.charting.data.LineData
import com.github.mikephil.charting.data.LineDataSet
import com.github.mikephil.charting.charts.ScatterChart //new for Vx(x), Vy(x), Vx(y), Vy(y)
import com.github.mikephil.charting.data.ScatterData //new
import com.github.mikephil.charting.data.ScatterDataSet //new
import de.tudarmstadt.physics.trackingplot.geometry.RulerScale
import kotlin.math.max

/**
 * Chart data of one experiment: for every tracker an "x" and a "y" series over time.
 *
 * MPAndroidChart is not thread-safe, so every method must be called on the main thread. Values are
 * stored in real-world units when a [RulerScale] is available, otherwise as normalised frame
 * coordinates. Changes are published to the UI through [version]; call [commit] (or
 * [commitIfDirty]) after adding samples.
 */
class ChartModel(private val rulerScale: RulerScale?) {

    /** Unit of the plotted values, or null for normalised coordinates. */
    val unitLabel: String? = rulerScale?.unit?.symbol

    val data = LineData()

    //new: velocity charts
    val velocityData = LineData() //new: V_x(t), V_y(t)
    val velocityXData = ScatterData() //new: V_x(x), V_y(x)
    val velocityYData = ScatterData() //new: V_x(y), V_y(y)
    val trajectoryData = ScatterData() //new: trajectory y(x)
    val vxVyData = ScatterData() //new: velocity components Vx(Vy)

    /** Incremented on every committed change; the chart view re-reads the data when it changes. */
    var version by mutableIntStateOf(0)
        private set

    /** Time of the newest sample in milliseconds since the experiment start. */
    var latestTimeMs by mutableFloatStateOf(0f)
        private set

    private val _hiddenSeries = mutableStateSetOf<String>()
    val hiddenSeries: Set<String> get() = _hiddenSeries

    private val seriesByTracker = HashMap<Int, Pair<LineDataSet, LineDataSet>>()

    //new: Velocity series, stored separately for each horizontal axis
    private val velocitySeriesByTracker = HashMap<Int, Pair<LineDataSet, LineDataSet>>() //new: for t
    private val velocityXSeriesByTracker = HashMap<Int, Pair<ScatterDataSet, ScatterDataSet>>() //new: for x
    private val velocityYSeriesByTracker = HashMap<Int, Pair<ScatterDataSet, ScatterDataSet>>()//new: for y
    private val trajectorySeriesByTracker = HashMap<Int, ScatterDataSet>() //new: for trajectory

    private val vxVySeriesByTracker = HashMap<Int, ScatterDataSet>() //new: for Vx(Vy)
    //new:  Stores coordinate-velocity points in the order they were received.
    private val chronologicalPointsByLabel =
        HashMap<String, MutableList<Entry>>() //new

    fun chronologicalPoints(label: String): List<Entry> =
        chronologicalPointsByLabel[label].orEmpty() //new

    private var dirty = false
    private var pendingLatestTimeMs = 0f

    /** Tracker ids that have at least one sample, in ascending order. */
    val trackerIds: List<Int> get() = seriesByTracker.keys.sorted()

    /** Adds a sample; it becomes visible (and [latestTimeMs] updates) on the next [commit]. */
    fun addSample(trackerId: Int, timeMs: Long, normalizedX: Double, normalizedY: Double) {
        val (seriesX, seriesY) = series(trackerId)
        val x = rulerScale?.x(normalizedX) ?: normalizedX
        val y = rulerScale?.y(normalizedY) ?: normalizedY
        val time = timeMs.toFloat()
        // New: trajectory y(x) - store every position sample.
        val trajectoryPoint = Entry(x.toFloat(), y.toFloat())

        trajectorySeries(trackerId).addEntryOrdered(
            Entry(x.toFloat(), y.toFloat())
        )

        chronologicalPointsByLabel
            .getOrPut(trajectoryLabel(trackerId)) { ArrayList() }
            .add(trajectoryPoint)
        //new: Get the previous sample before adding the current one.
        val previousX = if (seriesX.entryCount > 0) {
            seriesX.getEntryForIndex(seriesX.entryCount - 1)
        } else {
            null
        }
        val previousY = if (seriesY.entryCount > 0) {
            seriesY.getEntryForIndex(seriesY.entryCount - 1)
        } else {
            null
        }
        //new: Calculate velocity only if a previous sample exists.
        if (previousX != null && previousY != null) {
            val dt = (time - previousX.x) / 1000.0 //new: Convert milliseconds to seconds.
            //new: Avoid division by zero or negative time intervals.
            if (dt > 0.0) {
                val vx = (x - previousX.y) / dt
                val vy = (y - previousY.y) / dt

                val (seriesVX, seriesVY) = velocitySeries(trackerId)
                val (seriesVXX, seriesVYX) = velocityXSeries(trackerId)
                val (seriesVXY, seriesVYY) = velocityYSeries(trackerId)
                // New: Vx(Vy)
                val seriesVxVy = vxVySeries(trackerId)

                val vxVyPoint = Entry(vy.toFloat(), vx.toFloat())

                seriesVxVy.addEntryOrdered(
                    Entry(vy.toFloat(), vx.toFloat())
                )

                chronologicalPointsByLabel
                    .getOrPut(vxVyLabel(trackerId)) { ArrayList() }
                    .add(vxVyPoint)

                //new: Vx(t), Vy(t)
                seriesVX.addEntry(Entry(time, vx.toFloat()))
                seriesVY.addEntry(Entry(time, vy.toFloat()))
                //new: Vx(x), Vy(x)
                seriesVXX.addEntryOrdered(Entry(x.toFloat(), vx.toFloat()))
                seriesVYX.addEntryOrdered(Entry(x.toFloat(), vy.toFloat()))
                chronologicalPointsByLabel
                    .getOrPut(vxxLabel(trackerId)) { ArrayList() }
                    .add(Entry(x.toFloat(), vx.toFloat()))

                chronologicalPointsByLabel
                    .getOrPut(vyxLabel(trackerId)) { ArrayList() }
                    .add(Entry(x.toFloat(), vy.toFloat()))

                //new: Vx(y), Vy(y)
                seriesVXY.addEntryOrdered(Entry(y.toFloat(), vx.toFloat()))
                seriesVYY.addEntryOrdered(Entry(y.toFloat(), vy.toFloat()))
                chronologicalPointsByLabel
                    .getOrPut(vxyLabel(trackerId)) { ArrayList() }
                    .add(Entry(y.toFloat(), vx.toFloat()))

                chronologicalPointsByLabel
                    .getOrPut(vyyLabel(trackerId)) { ArrayList() }
                    .add(Entry(y.toFloat(), vy.toFloat()))
            }
        }
        seriesX.addEntry(Entry(time, x.toFloat()))
        seriesY.addEntry(Entry(time, y.toFloat()))
        pendingLatestTimeMs = max(pendingLatestTimeMs, time)
        dirty = true
    }

    /** Publishes pending samples. Returns true when something changed. */
    fun commitIfDirty(): Boolean {
        if (!dirty) return false
        commit()
        return true
    }

    fun commit() {
        dirty = false
        data.notifyDataChanged()
        velocityData.notifyDataChanged() //new
        velocityXData.notifyDataChanged() //new
        velocityYData.notifyDataChanged() //new
        trajectoryData.notifyDataChanged() //new
        vxVyData.notifyDataChanged() //new
        latestTimeMs = pendingLatestTimeMs
        version++
    }

    fun isSeriesVisible(label: String): Boolean = label !in _hiddenSeries

    fun toggleSeries(label: String) {
        val visible = label in _hiddenSeries
        if (visible) _hiddenSeries.remove(label) else _hiddenSeries.add(label)
        (data.getDataSetByLabel(label, false) as? LineDataSet)?.isVisible = visible
        (velocityData.getDataSetByLabel(label, false) as? LineDataSet)?.isVisible = visible //new
        (velocityXData.getDataSetByLabel(label, false) as? ScatterDataSet)?.isVisible = visible//new
        (velocityYData.getDataSetByLabel(label, false) as? ScatterDataSet)?.isVisible = visible //new
        (trajectoryData.getDataSetByLabel(label, false) as? ScatterDataSet)?.isVisible = visible //new
        (vxVyData.getDataSetByLabel(label, false) as? ScatterDataSet)?.isVisible = visible //new
        commit()
    }

    private fun series(trackerId: Int): Pair<LineDataSet, LineDataSet> =
        seriesByTracker.getOrPut(trackerId) {
            val color = TrackerColors.color(trackerId).toArgb()
            val seriesX = newSeries(xLabel(trackerId), color, dashed = false)
            val seriesY = newSeries(yLabel(trackerId), color, dashed = true)
            data.addDataSet(seriesX)
            data.addDataSet(seriesY)
            seriesX to seriesY
        }

    //new: Creates and stores velocity-over-time series (Vx(t), Vy(t) for a tracker.
    private fun velocitySeries(trackerId: Int): Pair<LineDataSet, LineDataSet> =
        velocitySeriesByTracker.getOrPut(trackerId) {
            val color = TrackerColors.color(trackerId).toArgb()
            val seriesVX = newSeries(vxLabel(trackerId), color, dashed = false)
            val seriesVY = newSeries(vyLabel(trackerId), color, dashed = true)
            velocityData.addDataSet(seriesVX)
            velocityData.addDataSet(seriesVY)
            seriesVX to seriesVY
        }
    // new: Creates a scatter series for coordinate-dependent velocity measurements.
    private fun newScatterSeries(
        label: String,
        color: Int
    ): ScatterDataSet =
        ScatterDataSet(ArrayList(), label).apply {
            this.color = color
            setScatterShape(ScatterChart.ScatterShape.CIRCLE)
            scatterShapeSize = 6f
            setDrawValues(false)
            isVisible = label !in _hiddenSeries
        }
    // new: Creates and stores trajectory series y(x).
    private fun trajectorySeries(trackerId: Int): ScatterDataSet =
        trajectorySeriesByTracker.getOrPut(trackerId) {
            val color = TrackerColors.color(trackerId).toArgb()

            val series = newScatterSeries(
                trajectoryLabel(trackerId),
                color
            )

            trajectoryData.addDataSet(series)

            series
        }

    // new: Creates and stores velocity components series Vx(Vy).
    private fun vxVySeries(trackerId: Int): ScatterDataSet =
        vxVySeriesByTracker.getOrPut(trackerId) {
            val color = TrackerColors.color(trackerId).toArgb()

            val series = newScatterSeries(
                vxVyLabel(trackerId),
                color
            )

            vxVyData.addDataSet(series)

            series
        }
    //new: Creates and stores velocity-over-x-coordinate series (Vx(x), Vy(x) for a tracker.
    private fun velocityXSeries(trackerId: Int): Pair<ScatterDataSet, ScatterDataSet> =
        velocityXSeriesByTracker.getOrPut(trackerId) { //new an entirely new method
            val color = TrackerColors.color(trackerId).toArgb()

            val seriesVXX = newScatterSeries(vxxLabel(trackerId), color)
            val seriesVYX = newScatterSeries(vyxLabel(trackerId), color)

            velocityXData.addDataSet(seriesVXX)
            velocityXData.addDataSet(seriesVYX)

            seriesVXX to seriesVYX
        }
    //new: Creates and stores velocity-over-y-coordinate series (Vx(y), Vy(y) for a tracker
    private fun velocityYSeries(trackerId: Int): Pair<ScatterDataSet, ScatterDataSet> =
        velocityYSeriesByTracker.getOrPut(trackerId) {
            val color = TrackerColors.color(trackerId).toArgb()

            val seriesVXY = newScatterSeries(vxyLabel(trackerId), color)
            val seriesVYY = newScatterSeries(vyyLabel(trackerId), color)

            velocityYData.addDataSet(seriesVXY)
            velocityYData.addDataSet(seriesVYY)

            seriesVXY to seriesVYY
        }

    private fun newSeries(label: String, color: Int, dashed: Boolean): LineDataSet =
        LineDataSet(ArrayList(), label).apply {
            this.color = color
            lineWidth = 2f
            setDrawCircles(false)
            setDrawValues(false)
            setDrawIcons(false) //new
            mode = LineDataSet.Mode.LINEAR
            form = Legend.LegendForm.LINE
            if (dashed) {
                enableDashedLine(12f, 8f, 0f)
                setFormLineDashEffect(android.graphics.DashPathEffect(floatArrayOf(12f, 8f), 0f))
            }
            isVisible = label !in _hiddenSeries
        }

    companion object {
        fun xLabel(trackerId: Int): String = "${TrackerColors.name(trackerId)} x"
        fun yLabel(trackerId: Int): String = "${TrackerColors.name(trackerId)} y"
        fun vxLabel(trackerId: Int): String = "${TrackerColors.name(trackerId)} Vx" //new: for Vx(t)
        fun vyLabel(trackerId: Int): String = "${TrackerColors.name(trackerId)} Vy" //new: for Vy(t)
        fun vxxLabel(trackerId: Int): String = "${TrackerColors.name(trackerId)} Vx(x)" //new: for Vx(x)
        fun vyxLabel(trackerId: Int): String = "${TrackerColors.name(trackerId)} Vy(x)" //new: for Vy(x)
        fun vxyLabel(trackerId: Int): String = "${TrackerColors.name(trackerId)} Vx(y)" //new: for Vx(y)
        fun vyyLabel(trackerId: Int): String = "${TrackerColors.name(trackerId)} Vy(y)" //new: for Vy(y)
        fun trajectoryLabel(trackerId: Int): String = "${TrackerColors.name(trackerId)} y(x)" //new: for y(x)

        fun vxVyLabel(trackerId: Int): String = "${TrackerColors.name(trackerId)} Vx(Vy)" //new: for Vx(Vy)
    }
}
