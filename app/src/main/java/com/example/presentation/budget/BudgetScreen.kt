package com.example.presentation.budget

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.entity.CategoryEntity
import com.example.domain.calculation.DateUtilsLocal
import com.example.domain.calculation.MoneyUtils
import com.example.presentation.components.CategoryIconTile
import com.example.presentation.components.CleanCard
import com.example.presentation.viewmodel.BudgetUiState
import com.example.ui.theme.AppColors
import com.example.ui.theme.parseHexColor

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BudgetScreen(
  state: BudgetUiState,
  onUpdateDefaultBudget: (String) -> Unit,
  onUpdateCategoryLimit: (Long, String) -> Unit
) {
  val c = AppColors
  var showEditDailyDialog by remember { mutableStateOf(false) }
  var editingCategory by remember { mutableStateOf<CategoryEntity?>(null) }

  if (showEditDailyDialog) {
    var input by remember { mutableStateOf(MoneyUtils.paiseToInputString(state.defaultDailyBudgetPaise)) }
    AlertDialog(
      onDismissRequest = { showEditDailyDialog = false },
      containerColor = c.cardSurface,
      titleContentColor = c.inkPrimary,
      textContentColor = c.inkSecondary,
      title = { Text("Edit Daily Budget") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text(
            text = "Updates today and future days while preserving historical daily budgets.",
            style = MaterialTheme.typography.bodySmall,
            color = c.inkSecondary
          )
          OutlinedTextField(
            value = input,
            onValueChange = { input = it.filter { ch -> ch.isDigit() || ch == '.' } },
            label = { Text("Daily limit (₹)") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier
              .fillMaxWidth()
              .testTag("edit_daily_budget_input")
          )
        }
      },
      confirmButton = {
        Button(
          onClick = {
            onUpdateDefaultBudget(input)
            showEditDailyDialog = false
          },
          colors = ButtonDefaults.buttonColors(containerColor = c.primary, contentColor = Color.White),
          modifier = Modifier.testTag("confirm_daily_budget_button")
        ) { Text("Save") }
      },
      dismissButton = {
        TextButton(onClick = { showEditDailyDialog = false }) { Text("Cancel") }
      }
    )
  }

  editingCategory?.let { cat ->
    var input by remember { mutableStateOf(cat.monthlyLimitPaise?.let { MoneyUtils.paiseToInputString(it) }.orEmpty()) }
    AlertDialog(
      onDismissRequest = { editingCategory = null },
      containerColor = c.cardSurface,
      titleContentColor = c.inkPrimary,
      textContentColor = c.inkSecondary,
      title = { Text("${cat.name} Monthly Goal") },
      text = {
        OutlinedTextField(
          value = input,
          onValueChange = { input = it.filter { ch -> ch.isDigit() || ch == '.' } },
          label = { Text("Monthly limit (₹, blank clears)") },
          singleLine = true,
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
          modifier = Modifier.fillMaxWidth()
        )
      },
      confirmButton = {
        Button(
          onClick = {
            onUpdateCategoryLimit(cat.id, input)
            editingCategory = null
          },
          colors = ButtonDefaults.buttonColors(containerColor = c.primary, contentColor = Color.White)
        ) { Text("Save") }
      },
      dismissButton = {
        TextButton(onClick = { editingCategory = null }) { Text("Cancel") }
      }
    )
  }

  LazyColumn(
    modifier = Modifier
      .fillMaxSize()
      .background(c.background)
      .windowInsetsPadding(WindowInsets.statusBars)
      .testTag("budget_screen"),
    contentPadding = PaddingValues(top = 18.dp, bottom = 124.dp, start = 16.dp, end = 16.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp)
  ) {
    item(key = "header") {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            "Budget",
            style = MaterialTheme.typography.headlineLarge,
            color = c.inkPrimary,
            fontWeight = FontWeight.Bold
          )
          Spacer(modifier = Modifier.height(2.dp))
          Text(
            "Daily limit & refund-adjusted tracking",
            style = MaterialTheme.typography.bodySmall,
            color = c.inkSecondary
          )
        }
        Spacer(modifier = Modifier.width(8.dp))
        IconButton(
          onClick = { showEditDailyDialog = true },
          modifier = Modifier.testTag("budget_edit_button")
        ) {
          Icon(Icons.Rounded.Edit, contentDescription = "Edit daily budget", tint = c.primary)
        }
      }
    }

    // Today's exact formula card with airy 2x2 grid
    item(key = "today_card") {
      val b = state.todayBreakdown
      CleanCard {
        Column(
          modifier = Modifier.padding(18.dp),
          verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
          FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            Column {
              Text(
                "Daily Budget Target",
                style = MaterialTheme.typography.bodySmall,
                color = c.inkSecondary
              )
              Spacer(modifier = Modifier.height(2.dp))
              Text(
                MoneyUtils.formatRupees(state.defaultDailyBudgetPaise),
                style = MaterialTheme.typography.displayMedium,
                color = c.primary,
                fontWeight = FontWeight.Bold
              )
            }
            Surface(
              shape = RoundedCornerShape(999.dp),
              color = if (b.isOverBudget) c.expenseRedBg else c.incomeGreenBg
            ) {
              Text(
                text = if (b.isOverBudget) "Over ${MoneyUtils.formatRupees(b.overBudgetPaise)}" else "Within limit",
                style = MaterialTheme.typography.labelMedium,
                color = if (b.isOverBudget) c.expenseRed else c.incomeGreen,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
              )
            }
          }

          LinearProgressIndicator(
            progress = { b.progressFraction.coerceIn(0f, 1f) },
            modifier = Modifier
              .fillMaxWidth()
              .height(10.dp)
              .clip(RoundedCornerShape(999.dp)),
            color = if (b.isOverBudget) c.expenseRed else c.primary,
            trackColor = c.surfaceSubtle
          )

          // Airy 2x2 formula grid
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(14.dp))
              .background(c.surfaceSubtle)
              .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
              FormulaStat("Gross Debits", MoneyUtils.formatRupees(b.grossExpensePaise), c.expenseRed, Modifier.weight(1f))
              FormulaStat("Refunds", "−${MoneyUtils.formatRupees(b.refundPaise)}", c.incomeGreen, Modifier.weight(1f))
            }
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
              FormulaStat("Net Spent", MoneyUtils.formatRupees(b.netSpendPaise), c.inkPrimary, Modifier.weight(1f))
              FormulaStat(
                "Remaining",
                MoneyUtils.formatRupees(b.remainingPaise),
                if (b.isOverBudget) c.expenseRed else c.incomeGreen,
                Modifier.weight(1f)
              )
            }
          }

          Text(
            text = "Ordinary credits (salary, friend transfers) do not reduce spending. Only confirmed refunds adjust net daily spend.",
            style = MaterialTheme.typography.labelSmall,
            color = c.inkMuted
          )
        }
      }
    }

    // Monthly Summary
    item(key = "monthly_overview") {
      CleanCard {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(18.dp),
          horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
          FormulaStat(
            "Month Budget",
            MoneyUtils.formatRupeesCompact(state.monthlyBudgetTotalPaise),
            c.inkPrimary,
            Modifier.weight(1f),
            align = TextAlign.Center
          )
          FormulaStat(
            "Net Spend",
            MoneyUtils.formatRupeesCompact(state.monthlyNetSpendPaise),
            c.primary,
            Modifier.weight(1f),
            align = TextAlign.Center
          )
          FormulaStat(
            "Over Days",
            "${state.overBudgetDaysCount}",
            if (state.overBudgetDaysCount > 0) c.expenseRed else c.incomeGreen,
            Modifier.weight(1f),
            align = TextAlign.Center
          )
        }
      }
    }

    // Category Monthly Goals
    item(key = "cat_goals_header") {
      Text(
        text = "Category Monthly Goals",
        style = MaterialTheme.typography.titleMedium,
        color = c.inkPrimary,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(top = 4.dp)
      )
    }

    items(state.categories.take(8), key = { "goal_${it.id}" }) { cat ->
      val spent = state.categorySpendThisMonth[cat.id] ?: 0L
      val limit = cat.monthlyLimitPaise
      val barColor = parseHexColor(cat.colorHex)
      CleanCard(
        cornerRadius = 16.dp,
        onClick = { editingCategory = cat }
      ) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
          verticalAlignment = Alignment.CenterVertically
        ) {
          CategoryIconTile(iconKey = cat.iconKey, colorHex = cat.colorHex, size = 40.dp)
          Spacer(modifier = Modifier.width(14.dp))
          Column(modifier = Modifier.weight(1f)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Text(
                cat.name,
                style = MaterialTheme.typography.titleSmall,
                color = c.inkPrimary,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
              )
              Spacer(modifier = Modifier.width(10.dp))
              Text(
                text = if (limit != null) {
                  "${MoneyUtils.formatRupeesCompact(spent)} / ${MoneyUtils.formatRupeesCompact(limit)}"
                } else {
                  "${MoneyUtils.formatRupeesCompact(spent)}  •  Set goal"
                },
                style = MaterialTheme.typography.labelMedium,
                color = if (limit != null && spent > limit) c.expenseRed else c.inkSecondary,
                maxLines = 1
              )
            }
            if (limit != null && limit > 0L) {
              Spacer(modifier = Modifier.height(8.dp))
              LinearProgressIndicator(
                progress = { (spent.toFloat() / limit.toFloat()).coerceIn(0f, 1f) },
                modifier = Modifier
                  .fillMaxWidth()
                  .height(7.dp)
                  .clip(RoundedCornerShape(999.dp)),
                color = if (spent > limit) c.expenseRed else barColor,
                trackColor = c.surfaceSubtle
              )
            }
          }
        }
      }
    }

    // Historical Daily Budget List
    item(key = "hist_header") {
      Text(
        text = "Daily Budget History",
        style = MaterialTheme.typography.titleMedium,
        color = c.inkPrimary,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(top = 4.dp)
      )
    }

    items(state.historicalDays, key = { "day_${it.epochDay}" }) { day ->
      val isToday = day.epochDay == DateUtilsLocal.todayEpochDay()
      CleanCard(cornerRadius = 16.dp) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
          verticalAlignment = Alignment.CenterVertically
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = (if (isToday) "Today  •  " else "") + DateUtilsLocal.formatEpochDayFull(day.epochDay),
              style = MaterialTheme.typography.titleSmall,
              color = c.inkPrimary,
              fontWeight = FontWeight.SemiBold,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
              text = "Limit ${MoneyUtils.formatRupeesCompact(day.budgetPaise)}  •  Dr ${MoneyUtils.formatRupeesCompact(day.grossExpensePaise)}  •  Ref ${MoneyUtils.formatRupeesCompact(day.refundPaise)}",
              style = MaterialTheme.typography.labelSmall,
              color = c.inkMuted,
              maxLines = 2,
              overflow = TextOverflow.Ellipsis
            )
          }
          Spacer(modifier = Modifier.width(12.dp))
          Column(horizontalAlignment = Alignment.End) {
            Text(
              text = MoneyUtils.formatRupees(day.netSpendPaise),
              style = MaterialTheme.typography.titleSmall,
              color = if (day.isOverBudget) c.expenseRed else c.inkPrimary,
              fontWeight = FontWeight.Bold,
              maxLines = 1
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
              text = if (day.isOverBudget) "Over ${MoneyUtils.formatRupeesCompact(day.overBudgetPaise)}"
              else "Left ${MoneyUtils.formatRupeesCompact(day.remainingPaise)}",
              style = MaterialTheme.typography.labelSmall,
              color = if (day.isOverBudget) c.expenseRed else c.incomeGreen,
              maxLines = 1
            )
          }
        }
      }
    }
  }
}

@Composable
private fun FormulaStat(
  label: String,
  value: String,
  color: Color,
  modifier: Modifier = Modifier,
  align: TextAlign = TextAlign.Start
) {
  val c = AppColors
  Column(
    modifier = modifier,
    horizontalAlignment = when (align) {
      TextAlign.Center -> Alignment.CenterHorizontally
      TextAlign.End -> Alignment.End
      else -> Alignment.Start
    }
  ) {
    Text(
      label,
      style = MaterialTheme.typography.labelSmall,
      color = c.inkMuted,
      textAlign = align,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis
    )
    Spacer(modifier = Modifier.height(3.dp))
    Text(
      value,
      style = MaterialTheme.typography.titleSmall,
      color = color,
      fontWeight = FontWeight.Bold,
      textAlign = align,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis
    )
  }
}
