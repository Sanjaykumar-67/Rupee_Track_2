package com.example.presentation.statistics

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DonutLarge
import androidx.compose.material.icons.rounded.FormatListBulleted
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.calculation.DateUtilsLocal
import com.example.domain.calculation.MoneyUtils
import com.example.domain.model.BankType
import com.example.domain.model.InsightTab
import com.example.domain.model.TimeRangeFilter
import com.example.presentation.components.CategoryBreakdownBars
import com.example.presentation.components.CategoryDonutChart
import com.example.presentation.components.CleanCard
import com.example.presentation.components.SpendingSplineChart
import com.example.presentation.viewmodel.InsightUiState
import com.example.ui.theme.AppBackground
import com.example.ui.theme.CardSurface
import com.example.ui.theme.ExpenseRed
import com.example.ui.theme.ExpenseRedBg
import com.example.ui.theme.IncomeGreen
import com.example.ui.theme.IncomeGreenBg
import com.example.ui.theme.IndigoPrimary
import com.example.ui.theme.IndigoSoftTint
import com.example.ui.theme.InkMuted
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.SurfaceSubtle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InsightScreen(
  state: InsightUiState,
  onSelectTab: (InsightTab) -> Unit,
  onSelectRange: (TimeRangeFilter) -> Unit,
  onSelectCustomRange: (Long, Long) -> Unit,
  onSelectBankFilter: (BankType?) -> Unit,
  onCategoryClick: (Long) -> Unit
) {
  var showDonut by remember { mutableStateOf(false) }
  var showCustomPicker by remember { mutableStateOf(false) }

  if (showCustomPicker) {
    val pickerState = rememberDateRangePickerState(
      initialSelectedStartDateMillis = DateUtilsLocal.epochDayToLocalMiddayMillis(state.customStartEpochDay),
      initialSelectedEndDateMillis = DateUtilsLocal.epochDayToLocalMiddayMillis(state.customEndEpochDay)
    )
    DatePickerDialog(
      onDismissRequest = { showCustomPicker = false },
      confirmButton = {
        TextButton(
          onClick = {
            val s = pickerState.selectedStartDateMillis
            val e = pickerState.selectedEndDateMillis
            if (s != null && e != null) {
              onSelectCustomRange(DateUtilsLocal.millisToEpochDay(s), DateUtilsLocal.millisToEpochDay(e))
            }
            showCustomPicker = false
          }
        ) { Text("Apply") }
      },
      dismissButton = {
        TextButton(onClick = { showCustomPicker = false }) { Text("Cancel") }
      }
    ) {
      DateRangePicker(state = pickerState, modifier = Modifier.weight(1f))
    }
  }

  LazyColumn(
    modifier = Modifier
      .fillMaxSize()
      .background(AppBackground)
      .windowInsetsPadding(WindowInsets.statusBars)
      .testTag("insight_screen"),
    contentPadding = PaddingValues(top = 16.dp, bottom = 112.dp, start = 16.dp, end = 16.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp)
  ) {
    // Clean header matching Screen 2 reference
    item(key = "header") {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Text(
          text = "Insight",
          style = MaterialTheme.typography.headlineLarge,
          color = InkPrimary,
          fontWeight = FontWeight.Bold
        )
        Text(
          text = "Spending patterns & goals",
          style = MaterialTheme.typography.bodySmall,
          color = InkSecondary
        )
      }
    }

    // Segmented Month / Quarter / Year tab pill matching Screen 2 reference
    item(key = "segmented_tabs") {
      Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(999.dp),
        color = SurfaceSubtle
      ) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(4.dp)
        ) {
          InsightTab.entries.forEach { tab ->
            val active = state.activeTab == tab
            Box(
              modifier = Modifier
                .weight(1f)
                .height(40.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(if (active) CardSurface else Color.Transparent)
                .clickable { onSelectTab(tab) }
                .testTag("insight_tab_${tab.name.lowercase()}"),
              contentAlignment = Alignment.Center
            ) {
              Text(
                text = tab.label,
                style = MaterialTheme.typography.labelLarge,
                color = if (active) InkPrimary else InkSecondary,
                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
              )
            }
          }
        }
      }
    }

    // Range chips + strict bank filter order (All -> Indian Bank -> Canara Bank)
    item(key = "filters") {
      Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          items(TimeRangeFilter.entries, key = { it.name }) { rf ->
            FilterChip(
              selected = state.rangeFilter == rf,
              onClick = {
                if (rf == TimeRangeFilter.CUSTOM) showCustomPicker = true else onSelectRange(rf)
              },
              label = { Text(rf.label) },
              colors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = IndigoSoftTint,
                selectedLabelColor = IndigoPrimary
              ),
              modifier = Modifier.testTag("insight_range_${rf.name.lowercase()}")
            )
          }
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          item {
            FilterChip(
              selected = state.selectedBankFilter == null,
              onClick = { onSelectBankFilter(null) },
              label = { Text("All Banks") },
              colors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = IndigoPrimary,
                selectedLabelColor = Color.White
              )
            )
          }
          items(BankType.TRACKED_BANKS, key = { it.name }) { bank ->
            FilterChip(
              selected = state.selectedBankFilter == bank,
              onClick = { onSelectBankFilter(bank) },
              label = { Text(bank.displayName) },
              colors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = IndigoPrimary,
                selectedLabelColor = Color.White
              ),
              modifier = Modifier.testTag("insight_bank_${bank.name.lowercase()}")
            )
          }
        }
      }
    }

    // Primary spending + comparative income/expense spline chart
    item(key = "trend_card") {
      CleanCard {
        Column(modifier = Modifier.padding(16.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
          ) {
            Column {
              Text(
                text = MoneyUtils.formatRupees(state.summary.netSpendPaise),
                style = MaterialTheme.typography.displayMedium,
                color = InkPrimary,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.testTag("insight_total_value")
              )
              Text(
                text = "${state.rangeLabel} net spending",
                style = MaterialTheme.typography.bodySmall,
                color = InkSecondary
              )
            }
            state.percentDeltaVsPrevious?.let { delta ->
              val isUp = delta > 0
              Surface(
                shape = RoundedCornerShape(999.dp),
                color = if (isUp) ExpenseRedBg else IncomeGreenBg
              ) {
                Text(
                  text = "${if (isUp) "+" else ""}$delta% vs prev",
                  style = MaterialTheme.typography.labelMedium,
                  color = if (isUp) ExpenseRed else IncomeGreen,
                  fontWeight = FontWeight.SemiBold,
                  modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
              }
            }
          }

          Spacer(modifier = Modifier.height(10.dp))
          Row(
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically
          ) {
            LegendDot(color = IndigoPrimary, label = "Expense ${MoneyUtils.formatRupeesCompact(state.summary.totalExpensePaise)}")
            LegendDot(color = IncomeGreen, label = "Income ${MoneyUtils.formatRupeesCompact(state.summary.totalIncomePaise)}")
            LegendDot(color = Color(0xFF0EA5A4), label = "Refunds ${MoneyUtils.formatRupeesCompact(state.summary.totalRefundPaise)}")
          }
          Spacer(modifier = Modifier.height(12.dp))
          SpendingSplineChart(
            points = state.trendPoints,
            showIncomeSeries = true,
            heightDp = 156
          )
        }
      }
    }

    // Category Breakdown (Toggleable Horizontal Bars matching Screen 2 + Interactive Donut)
    item(key = "category_breakdown") {
      CleanCard {
        Column(modifier = Modifier.padding(16.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Text(
              text = "Category Breakdown",
              style = MaterialTheme.typography.titleMedium,
              color = InkPrimary,
              fontWeight = FontWeight.Bold
            )
            Surface(
              shape = RoundedCornerShape(10.dp),
              color = SurfaceSubtle
            ) {
              Row(modifier = Modifier.padding(2.dp)) {
                Box(
                  modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (!showDonut) CardSurface else Color.Transparent)
                    .clickable { showDonut = false }
                    .padding(horizontal = 10.dp, vertical = 6.dp)
                    .testTag("toggle_bars_view")
                ) {
                  Icon(Icons.Rounded.FormatListBulleted, contentDescription = "Bar view", tint = if (!showDonut) IndigoPrimary else InkMuted, modifier = Modifier.size(18.dp))
                }
                Box(
                  modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (showDonut) CardSurface else Color.Transparent)
                    .clickable { showDonut = true }
                    .padding(horizontal = 10.dp, vertical = 6.dp)
                    .testTag("toggle_donut_view")
                ) {
                  Icon(Icons.Rounded.DonutLarge, contentDescription = "Donut view", tint = if (showDonut) IndigoPrimary else InkMuted, modifier = Modifier.size(18.dp))
                }
              }
            }
          }

          Spacer(modifier = Modifier.height(14.dp))
          if (showDonut) {
            CategoryDonutChart(
              items = state.categoryBreakdown,
              totalExpensePaise = state.summary.totalExpensePaise,
              onCategoryClick = { onCategoryClick(it.categoryId) }
            )
          } else {
            CategoryBreakdownBars(
              items = state.categoryBreakdown,
              onCategoryClick = { onCategoryClick(it.categoryId) }
            )
          }
        }
      }
    }

    // Budget Goals & Summary Card (matching Screen 2 bottom card)
    item(key = "adherence_card") {
      CleanCard {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text(
            text = "Budget Adherence & Summary",
            style = MaterialTheme.typography.titleMedium,
            color = InkPrimary,
            fontWeight = FontWeight.Bold
          )
          val ratio = if (state.budgetAdherenceTotalDays > 0) {
            state.budgetAdherenceDaysWithin.toFloat() / state.budgetAdherenceTotalDays.toFloat()
          } else 0f
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
          ) {
            Text("Days within daily budget", style = MaterialTheme.typography.bodyMedium, color = InkSecondary)
            Text(
              "${state.budgetAdherenceDaysWithin} / ${state.budgetAdherenceTotalDays} days",
              style = MaterialTheme.typography.titleSmall,
              color = IncomeGreen,
              fontWeight = FontWeight.Bold
            )
          }
          LinearProgressIndicator(
            progress = { ratio.coerceIn(0f, 1f) },
            modifier = Modifier
              .fillMaxWidth()
              .height(8.dp)
              .clip(RoundedCornerShape(999.dp)),
            color = IncomeGreen,
            trackColor = SurfaceSubtle
          )
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
          ) {
            SummarySmall("Avg Daily", MoneyUtils.formatRupeesCompact(state.summary.dailyAverageExpensePaise))
            SummarySmall("Largest Cat.", state.categoryBreakdown.firstOrNull()?.name ?: "—")
            SummarySmall("Refunds", MoneyUtils.formatRupeesCompact(state.summary.totalRefundPaise))
          }
        }
      }
    }
  }
}

@Composable
private fun LegendDot(color: Color, label: String) {
  Row(verticalAlignment = Alignment.CenterVertically) {
    Box(
      modifier = Modifier
        .size(8.dp)
        .clip(RoundedCornerShape(999.dp))
        .background(color)
    )
    Spacer(modifier = Modifier.width(5.dp))
    Text(text = label, fontSize = 11.sp, color = InkSecondary, fontWeight = FontWeight.Medium)
  }
}

@Composable
private fun SummarySmall(label: String, value: String) {
  Column {
    Text(label, style = MaterialTheme.typography.labelSmall, color = InkMuted)
    Text(value, style = MaterialTheme.typography.titleSmall, color = InkPrimary, fontWeight = FontWeight.Bold)
  }
}
