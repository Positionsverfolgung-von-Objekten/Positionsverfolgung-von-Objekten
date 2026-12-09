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

    //новое
    val velocityData = LineData()
    val velocityXData = LineData()

    /** Incremented on every committed change; the chart view re-reads the data when it changes. */
    var version by mutableIntStateOf(0)
        private set

    /** Time of the newest sample in milliseconds since the experiment start. */
    var latestTimeMs by mutableFloatStateOf(0f)
        private set

    private val _hiddenSeries = mutableStateSetOf<String>()
    val hiddenSeries: Set<String> get() = _hiddenSeries

    private val seriesByTracker = HashMap<Int, Pair<LineDataSet, LineDataSet>>()

    //новое
    private val velocityByTracker = HashMap<Int, Pair<LineDataSet, LineDataSet>>()

    private val velocityXByTracker = HashMap<Int, Pair<LineDataSet, LineDataSet>>()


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

        //новое
        if (seriesX.entryCount > 0){
            val previousX = seriesX.getEntryForIndex(seriesX.entryCount - 1)
            val previousY = seriesY.getEntryForIndex(seriesY.entryCount - 1)
            val dt = (time - previousX.x)/1000.0

            if(dt > 0){
                val vx = (x - previousX.y)/dt
                val vy = (y - previousY.y)/dt
                val (seriesVX, seriesVY)  = velocitySeries(trackerId)
                val (seriesVXX, seriesVYX)  = velocityXSeries(trackerId)

                if (vx.toFloat().isFinite()){
                    seriesVX.addEntry(Entry(time, vx.toFloat()))
                    seriesVXX.addEntryOrdered(Entry(x.toFloat(), vx.toFloat()))
                }

                if (vy.toFloat().isFinite()){
                    seriesVY.addEntry(Entry(time, vy.toFloat()))
                    seriesVYX.addEntryOrdered(Entry(x.toFloat(), vy.toFloat()))
                }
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
        //новое
        velocityData.notifyDataChanged()
        velocityXData.notifyDataChanged()

        latestTimeMs = pendingLatestTimeMs
        version++
    }

    fun isSeriesVisible(label: String): Boolean = label !in _hiddenSeries

    fun toggleSeries(label: String) {
        val visible = label in _hiddenSeries
        if (visible) _hiddenSeries.remove(label) else _hiddenSeries.add(label)
        (data.getDataSetByLabel(label, false) as? LineDataSet)?.isVisible = visible

        //новое
        (velocityData.getDataSetByLabel(label, false) as? LineDataSet)?.isVisible = visible
        (velocityXData.getDataSetByLabel(label, false) as? LineDataSet)?.isVisible = visible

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

    //новое
    private fun velocitySeries(trackerId: Int): Pair<LineDataSet, LineDataSet> =
        velocityByTracker.getOrPut(trackerId) {
            val color = TrackerColors.color(trackerId).toArgb()
            val seriesVX = newSeries(vxLabel(trackerId), color, dashed = false)
            val seriesVY = newSeries(vyLabel(trackerId), color, dashed = true)
            velocityData.addDataSet(seriesVX)
            velocityData.addDataSet(seriesVY)
            seriesVX to seriesVY
        }

    private fun velocityXSeries(trackerId: Int): Pair<LineDataSet, LineDataSet> =
        velocityXByTracker.getOrPut(trackerId) {
            val color = TrackerColors.color(trackerId).toArgb()
            val seriesVXX = newSeries(vxXLabel(trackerId), color, dashed = false)
            val seriesVYX = newSeries(vyXLabel(trackerId), color, dashed = true)
            velocityXData.addDataSet(seriesVXX)
            velocityXData.addDataSet(seriesVYX)
            seriesVXX to seriesVYX
        }

    private fun newSeries(label: String, color: Int, dashed: Boolean): LineDataSet =
        LineDataSet(ArrayList(), label).apply {
            this.color = color
            lineWidth = 2f
            setDrawCircles(false)
            setDrawValues(false)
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
        fun vxLabel(trackerId: Int): String = "${TrackerColors.name(trackerId)} vx"
        fun vyLabel(trackerId: Int): String = "${TrackerColors.name(trackerId)} vy"

        fun vxXLabel(trackerId: Int): String = "${TrackerColors.name(trackerId)} vx(x)"
        fun vyXLabel(trackerId: Int): String = "${TrackerColors.name(trackerId)} vy(x)"
    }
}
