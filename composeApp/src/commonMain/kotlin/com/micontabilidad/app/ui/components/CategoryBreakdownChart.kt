package com.micontabilidad.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.micontabilidad.app.presentation.format.MoneyFormat
import com.micontabilidad.app.ui.theme.AppTheme
import com.micontabilidad.domain.model.CategoryTotal
import kotlin.math.roundToInt

/**
 * Barras horizontales con el total por categoría. Un único color para todas las barras:
 * la longitud codifica la cantidad y el nombre de la categoría va siempre escrito al lado.
 */
@Composable
fun CategoryBreakdownChart(totals: List<CategoryTotal>, noCategoryLabel: String, modifier: Modifier = Modifier) {
    val grandTotal = totals.sumOf { it.total.cents }.coerceAtLeast(1)
    val max = totals.maxOf { it.total.cents }.coerceAtLeast(1)
    val barColor = AppTheme.colors.chartBar
    val trackColor = AppTheme.colors.chartTrack
    Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        totals.forEach { item ->
            val name = item.category?.name ?: noCategoryLabel
            val amount = MoneyFormat.display(item.total)
            val percent = (item.total.cents * 100.0 / grandTotal).roundToInt()
            Column(
                Modifier.semantics(mergeDescendants = true) { contentDescription = "$name: $amount, $percent %" },
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(name, style = MaterialTheme.typography.bodyMedium)
                    Text(
                        "$amount · $percent %",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                val fraction = item.total.cents.toFloat() / max
                Canvas(Modifier.fillMaxWidth().height(8.dp)) {
                    val radius = CornerRadius(4.dp.toPx())
                    drawRoundRect(color = trackColor, cornerRadius = radius)
                    drawRoundRect(
                        color = barColor,
                        size = Size(size.width * fraction, size.height),
                        cornerRadius = radius,
                    )
                }
            }
        }
    }
}
