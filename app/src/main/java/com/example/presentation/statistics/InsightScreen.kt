package com.example.presentation.statistics

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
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
import com.example.ui.theme.AppColors

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun InsightScreen(
  state: InsightUiState,
  onSelectTab: (InsightTab) -> Unit,
  onSelectRange: (TimeRangeFilter) -> Unit,
  onSelectCustomRange: (Long, Long) -> Unit,
  onSelectBankFilter: (BankType?) -> Unit,
  onCategoryClick: (Long) -> Unit
) {
  val c = AppColors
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
      .background(c.background)
      .windowInsetsPadding(WindowInsets.statusBars)
      .testTag("insight_screen"),
    contentPadding = PaddingValues(top = 18.dp, bottom = 124.dp, start = 16.dp, end = 16.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp)
  ) {
    // Clean header with generous breathing room
    item(key = "header") {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 2.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
      ) {
        Text(
          text = "Insight",
          style = MaterialTheme.typography.headlineLarge,
          color = c.inkPrimary,
          fontWeight = FontWeight.Bold
        )
        Text(
          text = "Spending patterns, trends & budget adherence",
          style = MaterialTheme.typography.bodySmall,
          color = c.inkSecondary
        )
      }
    }

    // Segmented Month / Quarter / Year tab pill
    item(key = "segmented_tabs") {
      Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(999.dp),
        color = c.surfaceSubtle,
        border = BorderStroke(1.dp, c.cardBorder)
      ) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(4.dp),
          horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
          InsightTab.entries.forEach { tab ->
            val active = state.activeTab == tab
            Box(
              modifier = Modifier
                .weight(1f)
                .minimumInteractiveComponentSize()
                .height(42.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(if (active) c.cardSurface else Color.Transparent)
                .clickable { onSelectTab(tab) }
                .testTag("insight_tab_${tab.name.lowercase()}"),
              contentAlignment = Alignment.Center
            ) {
              Text(
                text = tab.label,
                style = MaterialTheme.typography.labelLarge,
                color = if (active) c.inkPrimary else c.inkSecondary,
                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1
              )
            }
          }
        }
      }
    }

    // Range chips + strict bank filter order (All -> Indian Bank -> Canara Bank)
    item(key = "filters") {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          items(TimeRangeFilter.entries, key = { it.name }) { rf ->
            FilterChip(
              selected = state.rangeFilter == rf,
              onClick = {
                if (rf == TimeRangeFilter.CUSTOM) showCustomPicker = true else onSelectRange(rf)
              },
              label = { Text(rf.label, maxLines = 1) },
              colors = FilterChipDefaults.filterChipColors(
                containerColor = c.cardSurface,
                labelColor = c.inkSecondary,
                selectedContainerColor = c.primarySoftTint,
                selectedLabelColor = c.primary
              ),
              border = FilterChipDefaults.filterChipBorder(
                enabled = true,
                selected = state.rangeFilter == rf,
                borderColor = c.cardBorder,
                selectedBorderColor = c.primaryBorderTint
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
              label = { Text("All Banks", maxLines = 1) },
              colors = FilterChipDefaults.filterChipColors(
                containerColor = c.cardSurface,
                labelColor = c.inkSecondary,
                selectedContainerColor = c.primary,
                selectedLabelColor = Color.White
              ),
              border = FilterChipDefaults.filterChipBorder(
                enabled = true,
                selected = state.selectedBankFilter == null,
                borderColor = c.cardBorder,
                selectedBorderColor = c.primary
              )
            )
          }
          items(BankType.TRACKED_BANKS, key = { it.name }) { bank ->
            FilterChip(
              selected = state.selectedBankFilter == bank,
              onClick = { onSelectBankFilter(bank) },
              label = { Text(bank.displayName, maxLines = 1) },
              colors = FilterChipDefaults.filterChipColors(
                containerColor = c.cardSurface,
                labelColor = c.inkSecondary,
                selectedContainerColor = c.primary,
                selectedLabelColor = Color.White
              ),
              border = FilterChipDefaults.filterChipBorder(
                enabled = true,
                selected = state.selectedBankFilter == bank,
                borderColor = c.cardBorder,
                selectedBorderColor = c.primary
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
        Column(modifier = Modifier.padding(18.dp)) {
          FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            Column {
              Text(
                text = MoneyUtils.formatRupees(state.summary.netSpendPaise),
                style = MaterialTheme.typography.displayMedium,
                color = c.inkPrimary,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.testTag("insight_total_value")
              )
              Spacer(modifier = Modifier.height(2.dp))
              Text(
                text = "${state.rangeLabel} net spending",
                style = MaterialTheme.typography.bodySmall,
                color = c.inkSecondary
              )
            }
            state.percentDeltaVsPrevious?.let { delta ->
              val isUp = delta > 0
              Surface(
                shape = RoundedCornerShape(999.dp),
                color = if (isUp) c.expenseRedBg else c.incomeGreenBg
              ) {
                Text(
                  text = "${if (isUp) "+" else ""}$delta% vs prev",
                  style = MaterialTheme.typography.labelMedium,
                  color = if (isUp) c.expenseRed else c.incomeGreen,
                  fontWeight = FontWeight.SemiBold,
                  maxLines = 1,
                  modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
              }
            }
          }

          Spacer(modifier = Modifier.height(14.dp))
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            LegendDot(
              color = c.primary,
              label = "Expense ${MoneyUtils.formatRupeesCompact(state.summary.totalExpensePaise)}"
            )
            LegendDot(
              color = c.incomeGreen,
              label = "Income ${MoneyUtils.formatRupeesCompact(state.summary.totalIncomePaise)}"
            )
            LegendDot(
              color = c.canaraBankCyan,
              label = "Refunds ${MoneyUtils.formatRupeesCompact(state.summary.totalRefundPaise)}"
            )
          }
          Spacer(modifier = Modifier.height(14.dp))
          SpendingSplineChart(
            points = state.trendPoints,
            showIncomeSeries = true,
            heightDp = 160
          )
        }
      }
    }

    // Category Breakdown (Toggleable Horizontal Bars + Interactive Donut)
    item(key = "category_breakdown") {
      CleanCard {
        Column(modifier = Modifier.padding(18.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Text(
              text = "Category Breakdown",
              style = MaterialTheme.typography.titleMedium,
              color = c.inkPrimary,
              fontWeight = FontWeight.Bold,
              modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Surface(
              shape = RoundedCornerShape(12.dp),
              color = c.surfaceSubtle
            ) {
              Row(modifier = Modifier.padding(2.dp)) {
                Box(
                  modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (!showDonut) c.cardSurface else Color.Transparent)
                    .clickable { showDonut = false }
                    .padding(horizontal = 12.dp, vertical = 10.dp)
                    .testTag("toggle_bars_view"),
                  contentAlignment = Alignment.Center
                ) {
                  Icon(
                    Icons.Rounded.FormatListBulleted,
                    contentDescription = "Bar view",
                    tint = if (!showDonut) c.primary else c.inkMuted,
                    modifier = Modifier.size(18.dp)
                  )
                }
                Box(
                  modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (showDonut) c.cardSurface else Color.Transparent)
                    .clickable { showDonut = true }
                    .padding(horizontal = 12.dp, vertical = 10.dp)
                    .testTag("toggle_donut_view"),
                  contentAlignment = Alignment.Center
                ) {
                  Icon(
                    Icons.Rounded.DonutLarge,
                    contentDescription = "Donut view",
                    tint = if (showDonut) c.primary else c.inkMuted,
                    modifier = Modifier.size(18.dp)
                  )
                }
              }
            }
          }

          Spacer(modifier = Modifier.height(16.dp))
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

    // Budget Goals & Summary Card
    item(key = "adherence_card") {
      CleanCard {
        Column(
          modifier = Modifier.padding(18.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
          Text(
            text = "Budget Adherence & Summary",
            style = MaterialTheme.typography.titleMedium,
            color = c.inkPrimary,
            fontWeight = FontWeight.Bold
          )
          val ratio = if (state.budgetAdherenceTotalDays > 0) {
            state.budgetAdherenceDaysWithin.toFloat() / state.budgetAdherenceTotalDays.toFloat()
          } else 0f
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Text(
              "Days within daily budget",
              style = MaterialTheme.typography.bodyMedium,
              color = c.inkSecondary,
              modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
              "${state.budgetAdherenceDaysWithin} / ${state.budgetAdherenceTotalDays} days",
              style = MaterialTheme.typography.titleSmall,
              color = c.incomeGreen,
              fontWeight = FontWeight.Bold,
              maxLines = 1
            )
          }
          LinearProgressIndicator(
            progress = { ratio.coerceIn(0f, 1f) },
            modifier = Modifier
              .fillMaxWidth()
              .height(8.dp)
              .clip(RoundedCornerShape(999.dp)),
            color = c.incomeGreen,
            trackColor = c.surfaceSubtle
          )
          Spacer(modifier = Modifier.height(2.dp))
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
          ) {
            SummarySmall(
              label = "Avg Daily",
              value = MoneyUtils.formatRupeesCompact(state.summary.dailyAverageExpensePaise),
              modifier = Modifier.weight(1f)
            )
            SummarySmall(
              label = "Top Category",
              value = state.categoryBreakdown.firstOrNull()?.name ?: "—",
              modifier = Modifier.weight(1f)
            )
            SummarySmall(
              label = "Refunds",
              value = MoneyUtils.formatRupeesCompact(state.summary.totalRefundPaise),
              modifier = Modifier.weight(1f)
            )
          }
        }
      }
    }
  }
}

@Composable
private fun LegendDot(color: Color, label: String) {
  val c = AppColors
  Row(verticalAlignment = Alignment.CenterVertically) {
    Box(
      modifier = Modifier
        .size(9.dp)
        .clip(RoundedCornerShape(999.dp))
        .background(color)
    )
    Spacer(modifier = Modifier.width(6.dp))
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall,
      color = c.inkSecondary,
      fontWeight = FontWeight.Medium,
      maxLines = 1
    )
  }
}

@Composable
private fun SummarySmall(
  label: String,
  value: String,
  modifier: Modifier = Modifier
) {
  val c = AppColors
  Column(modifier = modifier) {
    Text(
      label,
      style = MaterialTheme.typography.labelSmall,
      color = c.inkMuted,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis
    )
    Spacer(modifier = Modifier.height(2.dp))
    Text(
      value,
      style = MaterialTheme.typography.titleSmall,
      color = c.inkPrimary,
      fontWeight = FontWeight.Bold,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis
    )
  }
}
