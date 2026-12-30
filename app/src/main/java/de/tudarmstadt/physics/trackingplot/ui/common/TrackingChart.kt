package de.tudarmstadt.physics.trackingplot.ui.common

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.github.mikephil.charting.charts.LineChart
import com.github.mikephil.charting.components.AxisBase
import com.github.mikephil.charting.components.XAxis
import com.github.mikephil.charting.data.LineData //new
import com.github.mikephil.charting.charts.ScatterChart //new
import com.github.mikephil.charting.data.ScatterData //new
import com.github.mikephil.charting.formatter.ValueFormatter
import java.util.Locale
import android.graphics.Canvas //new
import android.graphics.Paint //new
import android.graphics.Path //new
import android.graphics.DashPathEffect //new
import com.github.mikephil.charting.animation.ChartAnimator //new
import com.github.mikephil.charting.renderer.ScatterChartRenderer //new
import com.github.mikephil.charting.utils.Utils //new
import com.github.mikephil.charting.utils.ViewPortHandler //new

/**
 * Line chart of a [ChartModel] with a row of chips to show/hide individual series.
 *
 * @param axisWindow x-axis range (milliseconds) to display, or null to fit all data.
 */
@Composable
fun TrackingChart(
    model: ChartModel,
    modifier: Modifier = Modifier,
    axisWindow: ClosedFloatingPointRange<Float>? = null,
    trackerCount: Int = model.trackerIds.size,
    chartData: LineData = model.data, //new: Allows for the transmission of various LineData
    unitLabel: String? = model.unitLabel, //new: Allows specifying the unit of measurement for velocity
    chartType: ChartType = ChartType.POSITION //new: Determines the type of chart
) {
    Column(modifier = modifier) {
        if ( //new
            chartType == ChartType.VELOCITY_X ||
            chartType == ChartType.VELOCITY_Y ||
            chartType == ChartType.TRAJECTORY ||
            chartType == ChartType.VX_VY
        ) {
            val scatterData = when (chartType) {
                ChartType.VELOCITY_X -> model.velocityXData
                ChartType.VELOCITY_Y -> model.velocityYData
                ChartType.TRAJECTORY -> model.trajectoryData
                ChartType.VX_VY -> model.vxVyData
                else -> error("Unsupported scatter chart type")
            }

            val xAxisUnitLabel = when (chartType) {
                ChartType.VX_VY -> unitLabel
                else -> model.unitLabel
            }

            val yAxisUnitLabel = when (chartType) {
                ChartType.TRAJECTORY -> model.unitLabel
                else -> unitLabel
            }

            ScatterChartView( //new for Vx(x), Vy(x), Vx(y), Vy(y), y(x) and Vx(Vy)
                model = model,
                chartData = scatterData,
                xAxisUnitLabel = xAxisUnitLabel,
                yAxisUnitLabel = yAxisUnitLabel,
                invertYAxis = chartType == ChartType.TRAJECTORY, //new: needen only for trajectory
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            )
        } else {
            LineChartView(
                model = model,
                axisWindow = axisWindow,
                chartData = chartData, //new
                unitLabel = unitLabel, //new
                chartType = chartType, //new
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            )
        }
        SeriesChips(model = model, trackerCount = trackerCount, chartType = chartType) //new: added chartType
    }
}

@Composable
private fun LineChartView(
    model: ChartModel,
    axisWindow: ClosedFloatingPointRange<Float>?,
    chartData: LineData,
    unitLabel: String?,
    chartType: ChartType,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    val textColor = colorScheme.onSurface.toArgb()
    val gridColor = colorScheme.outlineVariant.toArgb()
    //val unitLabel = model.unitLabel //it is no longer needed

    AndroidView(
        modifier = modifier,
        factory = { context ->
            LineChart(context).apply {
                description.isEnabled = false
                axisRight.isEnabled = false
                setNoDataText("")
                setTouchEnabled(true)
                isDragEnabled = true
                setScaleEnabled(true)
                setPinchZoom(false)
                xAxis.position = XAxis.XAxisPosition.BOTTOM
                //new: Configure the X-axis formatter depending on whether the chart
                //new: displays values over spatial coordinates.
                if (chartType.isTimeBased){
                    xAxis.valueFormatter = TimeAxisFormatter()
                } else {
                    xAxis.valueFormatter = ValueAxisFormatter(model.unitLabel)
                    setDrawMarkers(false)
                    //setMaxVisibleValueCount(0) //might not be needed
                }
                axisLeft.valueFormatter = ValueAxisFormatter(unitLabel)
                legend.isWordWrapEnabled = true
            }
        },
        update = { chart ->
            // Reading the version here re-runs this block whenever the model commits.
            val version = model.version
            if (chart.data !== chartData) { //new
                chart.data = chartData //new
            }
            chart.xAxis.textColor = textColor
            chart.xAxis.gridColor = gridColor
            chart.xAxis.axisLineColor = gridColor
            chart.axisLeft.textColor = textColor
            chart.axisLeft.gridColor = gridColor
            chart.axisLeft.axisLineColor = gridColor
            chart.legend.textColor = textColor

            if (axisWindow != null && chartType.isTimeBased) { //new: second condition
                chart.xAxis.axisMinimum = axisWindow.start
                chart.xAxis.axisMaximum = axisWindow.endInclusive
            } else {
                chart.xAxis.resetAxisMinimum()
                chart.xAxis.resetAxisMaximum()
            }
            chart.tag = version
            chart.notifyDataSetChanged()
            chart.invalidate()
        }
    )
}
@Composable
private fun ScatterChartView( //new for Vx(x), Vy(x), Vx(y), Vy(y), y(x) and Vx(Vy)
    model: ChartModel,
    chartData: ScatterData,
    xAxisUnitLabel: String?,
    yAxisUnitLabel: String?,
    invertYAxis: Boolean,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    val textColor = colorScheme.onSurface.toArgb()
    val gridColor = colorScheme.outlineVariant.toArgb()

    AndroidView(
        modifier = modifier,
        factory = { context ->
            ScatterChart(context).apply {
                description.isEnabled = false
                setMaxVisibleValueCount(0) //new
                axisRight.isEnabled = false
                axisLeft.setInverted(invertYAxis) //new: needed only for trajectory
                setNoDataText("")
                setTouchEnabled(true)
                isDragEnabled = true
                setScaleEnabled(true)
                setPinchZoom(false)

                xAxis.position = XAxis.XAxisPosition.BOTTOM
                xAxis.valueFormatter = ValueAxisFormatter(xAxisUnitLabel)
                axisLeft.valueFormatter = ValueAxisFormatter(yAxisUnitLabel)

                legend.isWordWrapEnabled = true
                setRenderer( //new for lines
                    ChronologicalScatterChartRenderer(
                        chart = this,
                        animator = getAnimator(),
                        viewPortHandler = getViewPortHandler(),
                        model = model
                    )
                )
            }
        },
        update = { chart ->
            val version = model.version

            if (chart.data !== chartData) {
                chart.data = chartData
            }

            chart.xAxis.textColor = textColor
            chart.xAxis.gridColor = gridColor
            chart.xAxis.axisLineColor = gridColor

            chart.axisLeft.textColor = textColor
            chart.axisLeft.gridColor = gridColor
            chart.axisLeft.axisLineColor = gridColor
            chart.axisLeft.setInverted(invertYAxis)

            chart.legend.textColor = textColor

            chart.tag = version
            chart.notifyDataSetChanged()
            chart.invalidate()
        }
    )
}
//new: class for lines in Vx(x) and others
private class ChronologicalScatterChartRenderer(
    private val chart: ScatterChart,
    animator: ChartAnimator,
    viewPortHandler: ViewPortHandler,
    private val model: ChartModel
) : ScatterChartRenderer(chart, animator, viewPortHandler) {

    private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = Utils.convertDpToPixel(2f)
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    private val path = Path()
    private val pixelBuffer = FloatArray(2)

    override fun drawData(canvas: Canvas) {
        val scatterData = chart.scatterData ?: return

        for (dataSet in scatterData.dataSets) {

            if (!dataSet.isVisible) continue

            val points = model.chronologicalPoints(dataSet.label)

            if (points.size < 2) continue

            val transformer =
                chart.getTransformer(dataSet.axisDependency)

            path.reset()

            points.forEachIndexed { index, entry ->

                pixelBuffer[0] = entry.x
                pixelBuffer[1] = entry.y

                transformer.pointValuesToPixel(pixelBuffer)

                if (index == 0) {
                    path.moveTo(pixelBuffer[0], pixelBuffer[1])
                } else {
                    path.lineTo(pixelBuffer[0], pixelBuffer[1])
                }
            }

            linePaint.color = dataSet.color

            linePaint.pathEffect =
                if (dataSet.label.contains("Vy(")) {
                    DashPathEffect(floatArrayOf(12f, 8f), 0f)
                } else {
                    null
                }

            canvas.drawPath(path, linePaint)
        }

        // Draw the original scatter points over the connecting lines.
        super.drawData(canvas)
    }
}

@Composable
private fun SeriesChips(model: ChartModel, trackerCount: Int, chartType: ChartType) { //new: third parameter
    val ids = if (trackerCount > 0) (0 until trackerCount).toList() else model.trackerIds
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        for (trackerId in ids) {
            //new: Displays switches only for the relevant lines
            when (chartType) {
                ChartType.POSITION -> {
                    SeriesChip(model, ChartModel.xLabel(trackerId), trackerId)
                    SeriesChip(model, ChartModel.yLabel(trackerId), trackerId)
                }

                ChartType.VELOCITY -> {
                    SeriesChip(model, ChartModel.vxLabel(trackerId), trackerId)
                    SeriesChip(model, ChartModel.vyLabel(trackerId), trackerId)
                }
                ChartType.VELOCITY_X -> {
                    SeriesChip(model, ChartModel.vxxLabel(trackerId), trackerId)
                    SeriesChip(model, ChartModel.vyxLabel(trackerId), trackerId)
                }
                ChartType.VELOCITY_Y -> {
                    SeriesChip(model, ChartModel.vxyLabel(trackerId), trackerId)
                    SeriesChip(model, ChartModel.vyyLabel(trackerId), trackerId)
                }
                ChartType.TRAJECTORY -> {
                    SeriesChip(
                        model,
                        ChartModel.trajectoryLabel(trackerId),
                        trackerId
                    )
                }

                ChartType.VX_VY -> {
                    SeriesChip(
                        model,
                        ChartModel.vxVyLabel(trackerId),
                        trackerId
                    )
                }
            }
        }
    }
}

@Composable
private fun SeriesChip(model: ChartModel, label: String, trackerId: Int) {
    val selected = model.isSeriesVisible(label)
    val trackerColor = TrackerColors.color(trackerId)
    FilterChip(
        selected = selected,
        onClick = { model.toggleSeries(label) },
        label = { Text(label) },
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = trackerColor.copy(alpha = 0.25f),
            selectedLabelColor = MaterialTheme.colorScheme.onSurface
        )
    )
}

/** Formats milliseconds as m:ss or h:mm:ss. */
private class TimeAxisFormatter : ValueFormatter() {
    override fun getAxisLabel(value: Float, axis: AxisBase?): String {
        val totalSeconds = (value / 1000f).toLong()
        val seconds = totalSeconds % 60
        val minutes = (totalSeconds / 60) % 60
        val hours = totalSeconds / 3600
        return if (hours > 0) {
            String.format(Locale.getDefault(), "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.getDefault(), "%d:%02d", minutes, seconds)
        }
    }
}

private class ValueAxisFormatter(private val unitLabel: String?) : ValueFormatter() {
    override fun getAxisLabel(value: Float, axis: AxisBase?): String =
        if (unitLabel == null) {
            String.format(Locale.getDefault(), "%.3f", value)
        } else {
            String.format(Locale.getDefault(), "%.2f %s", value, unitLabel)
        }
}
