package com.example.presentation.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.calculation.MoneyUtils
import com.example.domain.model.CategoryBreakdownItem
import com.example.domain.model.TrendPoint
import com.example.ui.theme.IncomeGreen
import com.example.ui.theme.IndigoPrimary
import com.example.ui.theme.InkMuted
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.SurfaceSubtle
import com.example.ui.theme.parseHexColor
import kotlin.math.abs

/**
 * Smooth cubic-bezier spline line chart modeled after the approved Light Indigo reference.
 * Supports optional secondary income series and tap tooltip selection.
 */
@Composable
fun SpendingSplineChart(
  points: List<TrendPoint>,
  showIncomeSeries: Boolean = false,
  heightDp: Int = 148,
  modifier: Modifier = Modifier
) {
  if (points.isEmpty()) {
    Box(
      modifier = modifier
        .fillMaxWidth()
        .height(heightDp.dp),
      contentAlignment = Alignment.Center
    ) {
      Text(
        text = "No spending trend data yet",
        style = MaterialTheme.typography.bodyMedium,
        color = InkMuted
      )
    }
    return
  }

  var selectedIndex by remember(points) { mutableStateOf<Int?>(null) }
  val maxValue = remember(points, showIncomeSeries) {
    val maxExp = points.maxOfOrNull { it.expensePaise } ?: 0L
    val maxInc = if (showIncomeSeries) (points.maxOfOrNull { it.incomePaise } ?: 0L) else 0L
    maxOf(maxExp, maxInc, 100L).toFloat()
  }

  Column(modifier = modifier.fillMaxWidth()) {
    selectedIndex?.let { idx ->
      points.getOrNull(idx)?.let { p ->
        Row(
          modifier = Modifier
            .padding(bottom = 6.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(SurfaceSubtle)
            .padding(horizontal = 10.dp, vertical = 5.dp),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          verticalAlignment = Alignment.CenterVertically
        ) {
          Text(text = p.label, style = MaterialTheme.typography.labelMedium, color = InkPrimary, fontWeight = FontWeight.SemiBold)
          Text(text = "Exp ${MoneyUtils.formatRupeesCompact(p.expensePaise)}", style = MaterialTheme.typography.labelMedium, color = IndigoPrimary)
          if (showIncomeSeries) {
            Text(text = "Inc ${MoneyUtils.formatRupeesCompact(p.incomePaise)}", style = MaterialTheme.typography.labelMedium, color = IncomeGreen)
          }
        }
      }
    }

    Canvas(
      modifier = Modifier
        .fillMaxWidth()
        .height(heightDp.dp)
        .pointerInput(points) {
          detectTapGestures { offset ->
            if (points.size > 1) {
              val step = size.width.toFloat() / (points.size - 1)
              val nearest = (offset.x / step).toInt().coerceIn(0, points.lastIndex)
              selectedIndex = if (selectedIndex == nearest) null else nearest
            } else {
              selectedIndex = 0
            }
          }
        }
    ) {
      val padTop = 14.dp.toPx()
      val padBottom = 10.dp.toPx()
      val usableHeight = (size.height - padTop - padBottom).coerceAtLeast(1f)
      val count = points.size

      // Subtle horizontal baseline guides
      for (i in 0..2) {
        val gy = padTop + (usableHeight * i / 2f)
        drawLine(
          color = Color(0xFFECEEF5),
          start = Offset(0f, gy),
          end = Offset(size.width, gy),
          strokeWidth = 1.dp.toPx()
        )
      }

      fun xFor(index: Int): Float =
        if (count <= 1) size.width / 2f else (index.toFloat() / (count - 1).toFloat()) * size.width

      fun yFor(valuePaise: Long): Float =
        padTop + usableHeight * (1f - (valuePaise.toFloat() / maxValue).coerceIn(0f, 1f))

      fun buildSplinePath(values: List<Long>): Pair<Path, Path> {
        val line = Path()
        val fill = Path()
        val firstX = xFor(0)
        val firstY = yFor(values[0])
        line.moveTo(firstX, firstY)
        fill.moveTo(firstX, size.height - padBottom)
        fill.lineTo(firstX, firstY)

        for (i in 1 until values.size) {
          val prevX = xFor(i - 1)
          val prevY = yFor(values[i - 1])
          val curX = xFor(i)
          val curY = yFor(values[i])
          val midX = (prevX + curX) / 2f
          line.cubicTo(midX, prevY, midX, curY, curX, curY)
          fill.cubicTo(midX, prevY, midX, curY, curX, curY)
        }
        val lastX = xFor(values.lastIndex)
        fill.lineTo(lastX, size.height - padBottom)
        fill.close()
        return line to fill
      }

      if (showIncomeSeries) {
        val (incLine, incFill) = buildSplinePath(points.map { it.incomePaise })
        drawPath(
          path = incFill,
          brush = Brush.verticalGradient(
            colors = listOf(IncomeGreen.copy(alpha = 0.16f), Color.Transparent),
            startY = padTop,
            endY = size.height
          )
        )
        drawPath(
          path = incLine,
          color = IncomeGreen,
          style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round)
        )
      }

      val (expLine, expFill) = buildSplinePath(points.map { it.expensePaise })
      drawPath(
        path = expFill,
        brush = Brush.verticalGradient(
          colors = listOf(IndigoPrimary.copy(alpha = 0.22f), Color.Transparent),
          startY = padTop,
          endY = size.height
        )
      )
      drawPath(
        path = expLine,
        color = IndigoPrimary,
        style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round)
      )

      // Highlight selected or latest point
      val activeIdx = selectedIndex ?: points.lastIndex
      val activeX = xFor(activeIdx)
      val activeY = yFor(points[activeIdx].expensePaise)
      if (selectedIndex != null) {
        drawLine(
          color = IndigoPrimary.copy(alpha = 0.28f),
          start = Offset(activeX, padTop),
          end = Offset(activeX, size.height - padBottom),
          strokeWidth = 1.dp.toPx()
        )
      }
      drawCircle(color = Color.White, radius = 6.dp.toPx(), center = Offset(activeX, activeY))
      drawCircle(color = IndigoPrimary, radius = 4.dp.toPx(), center = Offset(activeX, activeY))
    }

    Spacer(modifier = Modifier.height(6.dp))
    val labelIndices = remember(points) {
      if (points.size <= 5) points.indices.toList()
      else {
        val step = (points.size - 1) / 4f
        (0..4).map { (it * step).toInt().coerceIn(0, points.lastIndex) }.distinct()
      }
    }
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween
    ) {
      labelIndices.forEach { idx ->
        Text(
          text = points[idx].label,
          fontSize = 11.sp,
          color = if (selectedIndex == idx) IndigoPrimary else InkMuted,
          fontWeight = if (selectedIndex == idx) FontWeight.SemiBold else FontWeight.Normal
        )
      }
    }
  }
}

/**
 * Interactive Category Donut Chart displaying exact database totals and percentages.
 */
@Composable
fun CategoryDonutChart(
  items: List<CategoryBreakdownItem>,
  totalExpensePaise: Long,
  onCategoryClick: (CategoryBreakdownItem) -> Unit,
  modifier: Modifier = Modifier
) {
  if (items.isEmpty() || totalExpensePaise <= 0L) {
    Box(
      modifier = modifier
        .fillMaxWidth()
        .height(200.dp),
      contentAlignment = Alignment.Center
    ) {
      Text(
        text = "No expense categories recorded yet",
        style = MaterialTheme.typography.bodyMedium,
        color = InkMuted
      )
    }
    return
  }

  Column(modifier = modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
    Box(
      modifier = Modifier.size(196.dp),
      contentAlignment = Alignment.Center
    ) {
      Canvas(modifier = Modifier.size(190.dp)) {
        val strokeWidth = 26.dp.toPx()
        val inset = strokeWidth / 2f
        val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)
        var startAngle = -90f
        val gap = if (items.size > 1) 2.5f else 0f

        items.forEach { item ->
          val sweep = ((item.percentage / 100f) * 360f).coerceAtLeast(1f)
          drawArc(
            color = parseHexColor(item.colorHex),
            startAngle = startAngle + gap / 2f,
            sweepAngle = (sweep - gap).coerceAtLeast(0.5f),
            useCenter = false,
            topLeft = Offset(inset, inset),
            size = arcSize,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
          )
          startAngle += sweep
        }
      }
      Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
          text = "Total Spent",
          style = MaterialTheme.typography.labelMedium,
          color = InkSecondary
        )
        Text(
          text = MoneyUtils.formatRupeesCompact(totalExpensePaise),
          style = MaterialTheme.typography.headlineMedium,
          color = InkPrimary,
          fontWeight = FontWeight.Bold
        )
      }
    }

    Spacer(modifier = Modifier.height(14.dp))
    CategoryBreakdownBars(
      items = items,
      onCategoryClick = onCategoryClick
    )
  }
}

/**
 * Horizontal colored category breakdown list directly matching Screen 2 of the approved reference.
 */
@Composable
fun CategoryBreakdownBars(
  items: List<CategoryBreakdownItem>,
  onCategoryClick: (CategoryBreakdownItem) -> Unit,
  modifier: Modifier = Modifier
) {
  if (items.isEmpty()) {
    Text(
      text = "No expense categories recorded for this period.",
      style = MaterialTheme.typography.bodyMedium,
      color = InkMuted,
      modifier = modifier.padding(vertical = 12.dp)
    )
    return
  }
  val maxPaise = (items.maxOfOrNull { it.spentPaise } ?: 1L).coerceAtLeast(1L)
  Column(
    modifier = modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(12.dp)
  ) {
    items.forEach { item ->
      val barColor = parseHexColor(item.colorHex)
      val fraction = (item.spentPaise.toFloat() / maxPaise.toFloat()).coerceIn(0.04f, 1f)
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(12.dp))
          .clickable { onCategoryClick(item) }
          .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
      ) {
        CategoryIconTile(
          iconKey = item.iconKey,
          colorHex = item.colorHex,
          size = 34.dp
        )
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.width(86.dp)) {
          Text(
            text = item.name,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            color = InkPrimary,
            maxLines = 1
          )
          Text(
            text = "${item.transactionCount} txn • ${String.format(java.util.Locale.US, "%.0f%%", item.percentage)}",
            fontSize = 10.sp,
            color = InkMuted,
            maxLines = 1
          )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Box(
          modifier = Modifier
            .weight(1f)
            .height(7.dp)
            .clip(RoundedCornerShape(999.dp))
            .background(SurfaceSubtle)
        ) {
          Box(
            modifier = Modifier
              .fillMaxWidth(fraction)
              .height(7.dp)
              .clip(RoundedCornerShape(999.dp))
              .background(barColor)
          )
        }
        Spacer(modifier = Modifier.width(10.dp))
        Text(
          text = MoneyUtils.formatRupeesCompact(item.spentPaise),
          style = MaterialTheme.typography.labelLarge,
          color = InkPrimary,
          fontWeight = FontWeight.SemiBold,
          modifier = Modifier.width(62.dp),
          textAlign = androidx.compose.ui.text.style.TextAlign.End
        )
      }
    }
  }
}

@Suppress("unused")
private fun safeRatio(a: Long, b: Long): Float = if (b <= 0L) 0f else abs(a.toFloat() / b.toFloat())
