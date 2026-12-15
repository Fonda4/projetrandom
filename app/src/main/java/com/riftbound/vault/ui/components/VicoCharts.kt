package com.riftbound.vault.ui.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.os.ConfigurationCompat
import com.patrykandpatrick.vico.compose.cartesian.CartesianChartHost
import com.patrykandpatrick.vico.compose.cartesian.axis.HorizontalAxis
import com.patrykandpatrick.vico.compose.cartesian.axis.VerticalAxis
import com.patrykandpatrick.vico.compose.cartesian.data.CartesianChartModelProducer
import com.patrykandpatrick.vico.compose.cartesian.data.CartesianValueFormatter
import com.patrykandpatrick.vico.compose.cartesian.data.columnModel
import com.patrykandpatrick.vico.compose.cartesian.data.lineModel
import com.patrykandpatrick.vico.compose.cartesian.layer.ColumnCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.layer.LineCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberColumnCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberLine
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberLineCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.marker.CartesianMarkerController
import com.patrykandpatrick.vico.compose.cartesian.marker.DefaultCartesianMarker
import com.patrykandpatrick.vico.compose.cartesian.marker.rememberDefaultCartesianMarker
import com.patrykandpatrick.vico.compose.cartesian.rememberCartesianChart
import com.patrykandpatrick.vico.compose.common.Fill
import com.patrykandpatrick.vico.compose.common.ProvideVicoTheme
import com.patrykandpatrick.vico.compose.common.component.rememberLineComponent
import com.patrykandpatrick.vico.compose.common.component.rememberTextComponent
import com.patrykandpatrick.vico.compose.m3.common.rememberM3VicoTheme
import com.riftbound.vault.ui.theme.HextechGoldLight
import com.riftbound.vault.ui.theme.TextSecondary
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun VicoLabeledBarChart(
    labels: List<String>,
    values: List<Double>,
    barColor: Color,
    isIntegerY: Boolean,
    modifier: Modifier = Modifier,
    currencySymbol: String = ""
) {
    if (labels.isEmpty() || values.isEmpty()) return

    val configuration = LocalConfiguration.current
    val locale = remember(configuration) {
        ConfigurationCompat.getLocales(configuration)[0] ?: Locale.getDefault()
    }

    val modelProducer = remember { CartesianChartModelProducer() }
    LaunchedEffect(labels, values) {
        modelProducer.runTransaction {
            columnModel {
                series(values)
            }
        }
    }

    val bottomFormatter = remember(labels) {
        CartesianValueFormatter { _, value, _ ->
            val idx = value.roundToInt()
            labels.getOrElse(idx) { "" }.take(7)
        }
    }
    val startFormatter = remember(isIntegerY, currencySymbol, locale) {
        CartesianValueFormatter { _, value, _ ->
            formatYAxisValue(
                value = value,
                isIntegerY = isIntegerY,
                currencySymbol = currencySymbol,
                locale = locale
            )
        }
    }
    val markerFormatter = remember(isIntegerY, currencySymbol) {
        DefaultCartesianMarker.ValueFormatter.default(
            decimalCount = if (isIntegerY) 0 else 2,
            suffix = if (!isIntegerY && currencySymbol.isNotEmpty()) " $currencySymbol" else ""
        )
    }

    val vicoTheme = rememberM3VicoTheme()
    ProvideVicoTheme(vicoTheme) {
        val columnComponent = rememberLineComponent(
            fill = Fill(barColor),
            thickness = 16.dp
        )
        val axisLabel = rememberTextComponent(
            style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary)
        )
        val markerLabel = rememberTextComponent(
            style = MaterialTheme.typography.labelSmall.copy(
                color = HextechGoldLight,
                fontWeight = FontWeight.Bold
            )
        )
        val marker = rememberDefaultCartesianMarker(
            label = markerLabel,
            valueFormatter = markerFormatter
        )
        val markerController = CartesianMarkerController.rememberToggleOnTap()
        val verticalItemPlacer = remember(isIntegerY, values) {
            if (isIntegerY) {
                val maxV = (values.maxOrNull() ?: 1.0).coerceAtLeast(1.0)
                val step = when {
                    maxV <= 5.0 -> 1.0
                    maxV <= 12.0 -> 2.0
                    else -> (maxV / 5.0).roundToInt().coerceAtLeast(1).toDouble()
                }
                VerticalAxis.ItemPlacer.step({ step })
            } else {
                VerticalAxis.ItemPlacer.count({ 4 })
            }
        }
        CartesianChartHost(
            chart = rememberCartesianChart(
                rememberColumnCartesianLayer(
                    columnProvider = ColumnCartesianLayer.ColumnProvider.series(columnComponent)
                ),
                startAxis = VerticalAxis.rememberStart(
                    label = axisLabel,
                    valueFormatter = startFormatter,
                    itemPlacer = verticalItemPlacer
                ),
                bottomAxis = HorizontalAxis.rememberBottom(
                    label = axisLabel,
                    valueFormatter = bottomFormatter
                ),
                marker = marker,
                markerController = markerController
            ),
            modelProducer = modelProducer,
            modifier = modifier
        )
    }
}

@Composable
fun VicoPriceHistoryLineChart(
    labels: List<String>,
    values: List<Double>,
    lineColor: Color,
    currencySymbol: String,
    modifier: Modifier = Modifier
) {
    if (labels.isEmpty() || values.isEmpty()) return

    val configuration = LocalConfiguration.current
    val locale = remember(configuration) {
        ConfigurationCompat.getLocales(configuration)[0] ?: Locale.getDefault()
    }

    val modelProducer = remember { CartesianChartModelProducer() }
    LaunchedEffect(labels, values) {
        modelProducer.runTransaction {
            lineModel {
                series(values)
            }
        }
    }

    val bottomFormatter = remember(labels) {
        CartesianValueFormatter { _, value, _ ->
            val idx = value.roundToInt()
            if (labels.size <= 6 || idx == 0 || idx == labels.lastIndex || idx % ((labels.size / 4).coerceAtLeast(1)) == 0) {
                labels.getOrElse(idx) { "" }
            } else {
                ""
            }
        }
    }
    val startFormatter = remember(currencySymbol, locale) {
        CartesianValueFormatter { _, value, _ ->
            formatYAxisValue(
                value = value,
                isIntegerY = false,
                currencySymbol = currencySymbol,
                locale = locale
            )
        }
    }
    val markerFormatter = remember(currencySymbol) {
        DefaultCartesianMarker.ValueFormatter.default(
            decimalCount = 2,
            suffix = if (currencySymbol.isNotEmpty()) " $currencySymbol" else ""
        )
    }

    val vicoTheme = rememberM3VicoTheme()
    ProvideVicoTheme(vicoTheme) {
        val axisLabel = rememberTextComponent(
            style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary)
        )
        val markerLabel = rememberTextComponent(
            style = MaterialTheme.typography.labelSmall.copy(
                color = HextechGoldLight,
                fontWeight = FontWeight.Bold
            )
        )
        val marker = rememberDefaultCartesianMarker(
            label = markerLabel,
            valueFormatter = markerFormatter
        )
        val markerController = CartesianMarkerController.rememberToggleOnTap()
        val lineSpec = LineCartesianLayer.rememberLine(
            fill = LineCartesianLayer.LineFill.single(Fill(lineColor)),
            areaFill = LineCartesianLayer.AreaFill.single(Fill(lineColor.copy(alpha = 0.20f)))
        )
        CartesianChartHost(
            chart = rememberCartesianChart(
                rememberLineCartesianLayer(
                    lineProvider = LineCartesianLayer.LineProvider.series(lineSpec)
                ),
                startAxis = VerticalAxis.rememberStart(
                    label = axisLabel,
                    valueFormatter = startFormatter,
                    itemPlacer = remember { VerticalAxis.ItemPlacer.count({ 4 }) }
                ),
                bottomAxis = HorizontalAxis.rememberBottom(
                    label = axisLabel,
                    valueFormatter = bottomFormatter
                ),
                marker = marker,
                markerController = markerController
            ),
            modelProducer = modelProducer,
            modifier = modifier
        )
    }
}

private fun formatYAxisValue(
    value: Double,
    isIntegerY: Boolean,
    currencySymbol: String,
    locale: Locale
): String {
    if (isIntegerY) return value.roundToInt().toString()
    val numberPart = when {
        value < 10.0 && value > 0.0 -> String.format(locale, "%.1f", value)
        else -> value.roundToInt().toString()
    }
    return if (currencySymbol.isNotEmpty()) "$numberPart$currencySymbol" else numberPart
}
