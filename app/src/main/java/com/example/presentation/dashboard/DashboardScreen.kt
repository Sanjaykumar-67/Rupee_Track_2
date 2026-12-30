package com.example.presentation.dashboard

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.domain.calculation.DateUtilsLocal
import com.example.domain.calculation.MoneyUtils
import com.example.domain.model.BankAccountSummary
import com.example.domain.model.BankType
import com.example.domain.model.CategoryBreakdownItem
import com.example.domain.model.DailyBudgetBreakdown
import com.example.domain.model.ImportStatus
import com.example.domain.model.TransactionType
import com.example.presentation.components.BankCircleEmblem
import com.example.presentation.components.CleanCard
import com.example.presentation.components.EmptyStatePanel
import com.example.presentation.components.IndigoHeroContainer
import com.example.presentation.components.SpendingSplineChart
import com.example.presentation.components.TransactionRowItem
import com.example.presentation.viewmodel.DashboardUiState
import com.example.ui.theme.AppColors
import com.example.ui.theme.parseHexColor

@Composable
fun DashboardScreen(
  state: DashboardUiState,
  onPrevMonth: () -> Unit,
  onNextMonth: () -> Unit,
  onOpenSearch: () -> Unit,
  onOpenSyncStatus: () -> Unit,
  onOpenReviewQueue: () -> Unit,
  onTriggerSync: () -> Unit,
  onRequestSmsPermission: () -> Unit,
  onOpenBankHistory: (BankType) -> Unit,
  onOpenCategoryHistory: (Long) -> Unit,
  onOpenAllHistory: () -> Unit,
  onOpenTransactionDetails: (Long) -> Unit,
  onOpenBudgetTab: () -> Unit,
  onOpenCategories: () -> Unit,
  onOpenAddEntry: () -> Unit
) {
  val c = AppColors

  LazyColumn(
    modifier = Modifier
      .fillMaxSize()
      .background(c.background)
      .testTag("dashboard_list"),
    contentPadding = PaddingValues(bottom = 124.dp)
  ) {
    // 1. Vibrant Indigo Hero Header with uncluttered top bar + dedicated month selector row
    item(key = "hero_header") {
      IndigoHeroContainer {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(horizontal = 18.dp, vertical = 14.dp)
        ) {
          // Top bar: Brand mark + title + action icons
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              modifier = Modifier.weight(1f)
            ) {
              Box(
                modifier = Modifier
                  .size(40.dp)
                  .clip(CircleShape)
                  .background(Color.White)
                  .padding(4.dp)
              ) {
                Image(
                  painter = painterResource(R.drawable.rt_logo_foreground),
                  contentDescription = "Rupee Track",
                  modifier = Modifier.fillMaxSize()
                )
              }
              Spacer(modifier = Modifier.width(12.dp))
              Text(
                text = "Rupee Track",
                style = MaterialTheme.typography.titleLarge,
                color = Color.White,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
              )
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
              IconButton(
                onClick = onOpenSearch,
                modifier = Modifier.testTag("dashboard_search_button")
              ) {
                Icon(
                  imageVector = Icons.Rounded.Search,
                  contentDescription = "Search transactions",
                  tint = Color.White,
                  modifier = Modifier.size(22.dp)
                )
              }
              Box {
                IconButton(
                  onClick = if (state.pendingAlertCount > 0) onOpenReviewQueue else onOpenSyncStatus,
                  modifier = Modifier.testTag("dashboard_notification_button")
                ) {
                  Icon(
                    imageVector = Icons.Rounded.Notifications,
                    contentDescription = "Sync and alerts",
                    tint = Color.White,
                    modifier = Modifier.size(22.dp)
                  )
                }
                if (state.pendingAlertCount > 0) {
                  Box(
                    modifier = Modifier
                      .align(Alignment.TopEnd)
                      .padding(top = 9.dp, end = 9.dp)
                      .size(9.dp)
                      .clip(CircleShape)
                      .background(c.expenseRed)
                  )
                }
              }
            }
          }

          Spacer(modifier = Modifier.height(14.dp))

          // Centered Month selector pill on its own row so text never squeezes
          Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center
          ) {
            Surface(
              shape = RoundedCornerShape(999.dp),
              color = Color.White.copy(alpha = 0.18f),
              border = BorderStroke(1.dp, Color.White.copy(alpha = 0.24f))
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 4.dp)
              ) {
                IconButton(
                  onClick = onPrevMonth,
                  modifier = Modifier.testTag("month_prev_button")
                ) {
                  Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                    contentDescription = "Previous month",
                    tint = Color.White,
                    modifier = Modifier.size(20.dp)
                  )
                }
                Text(
                  text = state.monthLabel,
                  style = MaterialTheme.typography.titleSmall,
                  color = Color.White,
                  fontWeight = FontWeight.SemiBold,
                  maxLines = 1,
                  modifier = Modifier.padding(horizontal = 8.dp)
                )
                IconButton(
                  onClick = onNextMonth,
                  modifier = Modifier.testTag("month_next_button")
                ) {
                  Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = "Next month",
                    tint = Color.White,
                    modifier = Modifier.size(20.dp)
                  )
                }
              }
            }
          }

          Spacer(modifier = Modifier.height(18.dp))

          Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
          ) {
            Text(
              text = "Net spent this month",
              style = MaterialTheme.typography.bodyMedium,
              color = Color.White.copy(alpha = 0.86f)
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
              text = MoneyUtils.formatRupees(state.monthSummary.netSpendPaise),
              style = MaterialTheme.typography.displayLarge,
              color = Color.White,
              fontWeight = FontWeight.Bold,
              textAlign = TextAlign.Center,
              modifier = Modifier.testTag("hero_net_spent_value")
            )
            Spacer(modifier = Modifier.height(6.dp))
            val pct = if (state.monthlyBudgetPaise > 0L) {
              ((state.monthSummary.netSpendPaise.coerceAtLeast(0L) * 100L) / state.monthlyBudgetPaise).toInt()
            } else 0
            Text(
              text = "of ${MoneyUtils.formatRupeesCompact(state.monthlyBudgetPaise)} budget  •  $pct% used",
              style = MaterialTheme.typography.bodySmall,
              color = Color.White.copy(alpha = 0.86f),
              textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
              text = "Income ${MoneyUtils.formatRupeesCompact(state.monthSummary.totalIncomePaise)}",
              style = MaterialTheme.typography.labelMedium,
              color = Color.White.copy(alpha = 0.9f),
              textAlign = TextAlign.Center
            )
          }

          Spacer(modifier = Modifier.height(20.dp))

          // 3-column translucent stat tiles with generous padding and balanced lines
          Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            color = Color.White.copy(alpha = 0.16f),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f))
          ) {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 14.dp, horizontal = 8.dp),
              verticalAlignment = Alignment.CenterVertically
            ) {
              HeroStatColumn(
                label = "Daily Avg",
                value = MoneyUtils.formatRupeesCompact(state.monthSummary.dailyAverageExpensePaise),
                sub = state.previousMonthExpenseDeltaPercent?.let {
                  if (it >= 0) "+$it% vs prev" else "$it% vs prev"
                } ?: "No prev data",
                modifier = Modifier.weight(1f)
              )
              Box(
                modifier = Modifier
                  .width(1.dp)
                  .height(42.dp)
                  .background(Color.White.copy(alpha = 0.22f))
              )
              HeroStatColumn(
                label = "Txns",
                value = state.monthSummary.transactionCount.toString(),
                sub = "Ref ${MoneyUtils.formatRupeesCompact(state.monthSummary.totalRefundPaise)}",
                modifier = Modifier.weight(1f)
              )
              Box(
                modifier = Modifier
                  .width(1.dp)
                  .height(42.dp)
                  .background(Color.White.copy(alpha = 0.22f))
              )
              HeroStatColumn(
                label = "Largest",
                value = MoneyUtils.formatRupeesCompact(state.monthSummary.largestExpensePaise),
                sub = state.monthSummary.largestExpenseLabel.ifBlank { "None yet" },
                modifier = Modifier.weight(1f)
              )
            }
          }
          Spacer(modifier = Modifier.height(8.dp))
        }
      }
    }

    // Live import progress or permission banner
    item(key = "sync_banners") {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        AnimatedVisibility(visible = state.liveProgress.isRunning) {
          CleanCard(cornerRadius = 16.dp) {
            Column(modifier = Modifier.padding(16.dp)) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
              ) {
                Text(
                  text = "Scanning bank SMS inbox…",
                  style = MaterialTheme.typography.titleSmall,
                  color = c.primary,
                  fontWeight = FontWeight.SemiBold,
                  modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                  text = "${state.liveProgress.scannedSoFar} scanned",
                  style = MaterialTheme.typography.labelMedium,
                  color = c.inkSecondary
                )
              }
              Spacer(modifier = Modifier.height(10.dp))
              LinearProgressIndicator(
                modifier = Modifier
                  .fillMaxWidth()
                  .height(6.dp)
                  .clip(RoundedCornerShape(999.dp)),
                color = c.primary,
                trackColor = c.primarySoftTint
              )
              Spacer(modifier = Modifier.height(8.dp))
              Text(
                text = "Saved ${state.liveProgress.savedSoFar}  •  Duplicates ${state.liveProgress.duplicatesSoFar}  •  Review ${state.liveProgress.reviewQueuedSoFar}",
                style = MaterialTheme.typography.labelSmall,
                color = c.inkMuted
              )
            }
          }
        }

        if (!state.permissionStatus.isFullyGranted && !state.liveProgress.isRunning) {
          CleanCard(cornerRadius = 16.dp, onClick = onRequestSmsPermission) {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
              verticalAlignment = Alignment.CenterVertically
            ) {
              Box(
                modifier = Modifier
                  .size(42.dp)
                  .clip(CircleShape)
                  .background(c.primarySoftTint),
                contentAlignment = Alignment.Center
              ) {
                Icon(
                  Icons.Rounded.Sms,
                  contentDescription = null,
                  tint = c.primary,
                  modifier = Modifier.size(20.dp)
                )
              }
              Spacer(modifier = Modifier.width(12.dp))
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = if (state.permissionStatus.isPartiallyGranted) "SMS access partially enabled" else "Enable automatic bank SMS sync",
                  style = MaterialTheme.typography.titleSmall,
                  color = c.inkPrimary,
                  fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                  text = "Reads only Indian Bank & Canara Bank alerts on-device.",
                  style = MaterialTheme.typography.bodySmall,
                  color = c.inkSecondary
                )
              }
              Spacer(modifier = Modifier.width(10.dp))
              Text(
                text = "Enable",
                style = MaterialTheme.typography.labelLarge,
                color = c.primary,
                fontWeight = FontWeight.Bold
              )
            }
          }
        }

        if (state.syncTelemetry.overallStatus == ImportStatus.FAILED && !state.liveProgress.isRunning) {
          CleanCard(cornerRadius = 16.dp, onClick = onOpenSyncStatus) {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .background(c.expenseRedBg)
                .padding(14.dp),
              verticalAlignment = Alignment.CenterVertically
            ) {
              Icon(
                Icons.Rounded.WarningAmber,
                contentDescription = null,
                tint = c.expenseRed,
                modifier = Modifier.size(20.dp)
              )
              Spacer(modifier = Modifier.width(10.dp))
              Text(
                text = "Last SMS sync did not complete. Tap to view status or retry.",
                style = MaterialTheme.typography.bodySmall,
                color = c.expenseRed,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.weight(1f)
              )
            }
          }
        }

        if (state.pendingAlertCount > 0) {
          CleanCard(cornerRadius = 16.dp, onClick = onOpenReviewQueue) {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .background(c.warningAmberBg)
                .padding(14.dp),
              verticalAlignment = Alignment.CenterVertically
            ) {
              Icon(
                Icons.Rounded.WarningAmber,
                contentDescription = null,
                tint = c.warningAmber,
                modifier = Modifier.size(20.dp)
              )
              Spacer(modifier = Modifier.width(10.dp))
              Text(
                text = "${state.pendingAlertCount} unrecognised bank alert(s) awaiting review",
                style = MaterialTheme.typography.bodySmall,
                color = c.inkPrimary,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f)
              )
              Spacer(modifier = Modifier.width(8.dp))
              Text(
                text = "Review",
                style = MaterialTheme.typography.labelLarge,
                color = c.warningAmber,
                fontWeight = FontWeight.Bold
              )
            }
          }
        }
      }
    }

    // 2. Daily Budget Tracker Card (default ₹250.00)
    item(key = "daily_budget_card") {
      DailyBudgetSummaryCard(
        budget = state.dailyBudget,
        onClick = onOpenBudgetTab,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
      )
    }

    // 3. Bank-Separated Cards (STRICT ORDER: 1. Indian Bank, 2. Canara Bank)
    item(key = "banks_header") {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(start = 18.dp, end = 8.dp, top = 20.dp, bottom = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "Tracked Bank Accounts",
            style = MaterialTheme.typography.titleMedium,
            color = c.inkPrimary,
            fontWeight = FontWeight.Bold
          )
          Spacer(modifier = Modifier.height(2.dp))
          Text(
            text = "Balances show last SMS-reported amount",
            style = MaterialTheme.typography.labelSmall,
            color = c.inkMuted
          )
        }
        IconButton(
          onClick = onTriggerSync,
          enabled = !state.liveProgress.isRunning,
          modifier = Modifier.testTag("dashboard_sync_button")
        ) {
          Icon(
            imageVector = Icons.Rounded.Refresh,
            contentDescription = "Re-scan SMS",
            tint = c.primary
          )
        }
      }
    }

    items(
      items = state.bankSummaries,
      key = { "bank_${it.bankType.name}" }
    ) { bankSummary ->
      BankAccountCard(
        summary = bankSummary,
        onViewAll = { onOpenBankHistory(bankSummary.bankType) },
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
      )
    }

    // 4. Spending Trend Card
    item(key = "spending_trend") {
      CleanCard(
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
      ) {
        Column(modifier = Modifier.padding(18.dp)) {
          val maxDaily = state.trendPoints.maxOfOrNull { it.expensePaise } ?: 0L
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Text(
              text = "Spending Trend",
              style = MaterialTheme.typography.titleMedium,
              color = c.inkPrimary,
              fontWeight = FontWeight.Bold,
              modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
              text = "₹0 – ${MoneyUtils.formatRupeesCompact(maxDaily)}/day",
              style = MaterialTheme.typography.labelMedium,
              color = c.primary,
              fontWeight = FontWeight.SemiBold,
              maxLines = 1
            )
          }
          Spacer(modifier = Modifier.height(12.dp))
          SpendingSplineChart(points = state.trendPoints, heightDp = 136)
        }
      }
    }

    // 5. Categories horizontal preview strip
    item(key = "categories_preview") {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(start = 18.dp, end = 10.dp, top = 8.dp, bottom = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Text(
          text = "Categories",
          style = MaterialTheme.typography.titleMedium,
          color = c.inkPrimary,
          fontWeight = FontWeight.Bold
        )
        Box(
          modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onOpenCategories)
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .testTag("dashboard_view_categories"),
          contentAlignment = Alignment.Center
        ) {
          Text(
            text = "View All",
            style = MaterialTheme.typography.labelLarge,
            color = c.primary
          )
        }
      }
      if (state.categoryBreakdown.isEmpty()) {
        CleanCard(modifier = Modifier.padding(horizontal = 16.dp)) {
          Text(
            text = "Category spending cards appear here once debits are recorded.",
            style = MaterialTheme.typography.bodyMedium,
            color = c.inkMuted,
            modifier = Modifier.padding(18.dp)
          )
        }
      } else {
        LazyRow(
          contentPadding = PaddingValues(horizontal = 16.dp),
          horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
          items(state.categoryBreakdown.take(6), key = { "cat_preview_${it.categoryId}" }) { cat ->
            CategoryPreviewCard(
              item = cat,
              onClick = { onOpenCategoryHistory(cat.categoryId) }
            )
          }
        }
      }
    }

    // 6. Latest Transactions
    item(key = "latest_header") {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(start = 18.dp, end = 10.dp, top = 20.dp, bottom = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Text(
          text = "Latest",
          style = MaterialTheme.typography.titleMedium,
          color = c.inkPrimary,
          fontWeight = FontWeight.Bold
        )
        Box(
          modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onOpenAllHistory)
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .testTag("dashboard_view_all_tx"),
          contentAlignment = Alignment.Center
        ) {
          Text(
            text = "View All",
            style = MaterialTheme.typography.labelLarge,
            color = c.primary
          )
        }
      }
    }

    if (state.latestTransactions.isEmpty()) {
      item(key = "latest_empty") {
        CleanCard(modifier = Modifier.padding(horizontal = 16.dp)) {
          EmptyStatePanel(
            icon = Icons.Rounded.ReceiptLong,
            title = "No transactions yet",
            subtitle = "Enable SMS sync for Indian Bank & Canara Bank, or tap + to add an entry manually.",
            actionLabel = "Add First Entry",
            onAction = onOpenAddEntry
          )
        }
      }
    } else {
      item(key = "latest_card") {
        CleanCard(modifier = Modifier.padding(horizontal = 16.dp)) {
          Column {
            state.latestTransactions.forEachIndexed { idx, item ->
              TransactionRowItem(
                item = item,
                onClick = { onOpenTransactionDetails(item.transaction.id) }
              )
              if (idx < state.latestTransactions.lastIndex) {
                HorizontalDivider(
                  color = c.divider,
                  thickness = 1.dp,
                  modifier = Modifier.padding(horizontal = 16.dp)
                )
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun HeroStatColumn(
  label: String,
  value: String,
  sub: String,
  modifier: Modifier = Modifier
) {
  Column(
    modifier = modifier.padding(horizontal = 6.dp),
    horizontalAlignment = Alignment.CenterHorizontally
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall,
      color = Color.White.copy(alpha = 0.82f),
      textAlign = TextAlign.Center,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis
    )
    Spacer(modifier = Modifier.height(4.dp))
    Text(
      text = value,
      style = MaterialTheme.typography.titleMedium,
      color = Color.White,
      fontWeight = FontWeight.Bold,
      textAlign = TextAlign.Center,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis
    )
    Spacer(modifier = Modifier.height(3.dp))
    Text(
      text = sub,
      fontSize = 11.sp,
      lineHeight = 14.sp,
      color = Color.White.copy(alpha = 0.78f),
      textAlign = TextAlign.Center,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis
    )
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DailyBudgetSummaryCard(
  budget: DailyBudgetBreakdown,
  onClick: () -> Unit,
  modifier: Modifier = Modifier
) {
  val c = AppColors
  val accentColor = if (budget.isOverBudget) c.expenseRed else c.primary
  val badgeBg = if (budget.isOverBudget) c.expenseRedBg else c.incomeGreenBg
  val badgeText = if (budget.isOverBudget) {
    "Over ${MoneyUtils.formatRupees(budget.overBudgetPaise)}"
  } else {
    "Left ${MoneyUtils.formatRupees(budget.remainingPaise)}"
  }
  val badgeFg = if (budget.isOverBudget) c.expenseRed else c.incomeGreen

  CleanCard(
    modifier = modifier.testTag("daily_budget_card"),
    onClick = onClick
  ) {
    Column(modifier = Modifier.padding(18.dp)) {
      FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        Column {
          Text(
            text = "Today's Daily Budget",
            style = MaterialTheme.typography.titleMedium,
            color = c.inkPrimary,
            fontWeight = FontWeight.Bold
          )
          Spacer(modifier = Modifier.height(2.dp))
          Text(
            text = "Gross Debits − Refunds = Net Spend",
            style = MaterialTheme.typography.labelSmall,
            color = c.inkMuted
          )
        }
        Surface(
          shape = RoundedCornerShape(999.dp),
          color = badgeBg
        ) {
          Text(
            text = badgeText,
            style = MaterialTheme.typography.labelMedium,
            color = badgeFg,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
          )
        }
      }

      Spacer(modifier = Modifier.height(14.dp))
      LinearProgressIndicator(
        progress = { budget.progressFraction.coerceIn(0f, 1f) },
        modifier = Modifier
          .fillMaxWidth()
          .height(9.dp)
          .clip(RoundedCornerShape(999.dp)),
        color = accentColor,
        trackColor = c.surfaceSubtle
      )
      Spacer(modifier = Modifier.height(14.dp))

      // Airy 2x2 grid so large amounts never collide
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
          MiniBudgetStat(
            label = "Daily Limit",
            value = MoneyUtils.formatRupees(budget.budgetPaise),
            valueColor = c.inkPrimary,
            modifier = Modifier.weight(1f)
          )
          MiniBudgetStat(
            label = "Gross Debits",
            value = MoneyUtils.formatRupees(budget.grossExpensePaise),
            valueColor = c.expenseRed,
            modifier = Modifier.weight(1f)
          )
        }
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
          MiniBudgetStat(
            label = "Refunds",
            value = MoneyUtils.formatRupees(budget.refundPaise),
            valueColor = c.incomeGreen,
            modifier = Modifier.weight(1f)
          )
          MiniBudgetStat(
            label = "Net Spent",
            value = MoneyUtils.formatRupees(budget.netSpendPaise),
            valueColor = accentColor,
            modifier = Modifier.weight(1f)
          )
        }
      }
    }
  }
}

@Composable
private fun MiniBudgetStat(
  label: String,
  value: String,
  valueColor: Color,
  modifier: Modifier = Modifier
) {
  val c = AppColors
  Column(modifier = modifier) {
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall,
      color = c.inkMuted,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis
    )
    Spacer(modifier = Modifier.height(2.dp))
    Text(
      text = value,
      style = MaterialTheme.typography.titleSmall,
      color = valueColor,
      fontWeight = FontWeight.Bold,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis
    )
  }
}

@Composable
private fun BankAccountCard(
  summary: BankAccountSummary,
  onViewAll: () -> Unit,
  modifier: Modifier = Modifier
) {
  val c = AppColors
  CleanCard(
    modifier = modifier
      .fillMaxWidth()
      .testTag("bank_card_${summary.bankType.name.lowercase()}"),
    onClick = onViewAll
  ) {
    Column(modifier = Modifier.padding(18.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
      ) {
        BankCircleEmblem(bankType = summary.bankType, size = 42.dp)
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = summary.bankType.displayName + if (!summary.accountSuffix.isNullOrBlank()) "  ••${summary.accountSuffix}" else "",
            style = MaterialTheme.typography.titleSmall,
            color = c.inkPrimary,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
          Spacer(modifier = Modifier.height(2.dp))
          Text(
            text = if (summary.lastReportedBalancePaise != null) {
              "Last SMS Bal • ${DateUtilsLocal.formatShortDate(summary.lastBalanceTimestampMillis ?: 0L)}"
            } else {
              "No SMS balance yet"
            },
            style = MaterialTheme.typography.labelSmall,
            color = c.inkMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(horizontalAlignment = Alignment.End) {
          Text(
            text = summary.lastReportedBalancePaise?.let { MoneyUtils.formatRupees(it) } ?: "—",
            style = MaterialTheme.typography.titleMedium,
            color = c.inkPrimary,
            fontWeight = FontWeight.Bold,
            maxLines = 1
          )
          Spacer(modifier = Modifier.height(2.dp))
          Text(
            text = "${summary.totalTransactionCount} txns  •  View All",
            style = MaterialTheme.typography.labelSmall,
            color = c.primary,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
          )
        }
      }

      Spacer(modifier = Modifier.height(14.dp))

      // Airy 2x2 grid for daily bank activity
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(14.dp))
          .background(c.surfaceSubtle)
          .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
          MiniBudgetStat(
            label = "Today Debit",
            value = "−${MoneyUtils.formatRupeesCompact(summary.todayDebitPaise)}",
            valueColor = c.expenseRed,
            modifier = Modifier.weight(1f)
          )
          MiniBudgetStat(
            label = "Today Credit",
            value = "+${MoneyUtils.formatRupeesCompact(summary.todayCreditPaise)}",
            valueColor = c.incomeGreen,
            modifier = Modifier.weight(1f)
          )
        }
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
          MiniBudgetStat(
            label = "Today Refunds",
            value = "+${MoneyUtils.formatRupeesCompact(summary.todayRefundPaise)}",
            valueColor = c.incomeGreen,
            modifier = Modifier.weight(1f)
          )
          MiniBudgetStat(
            label = "Net Spend",
            value = MoneyUtils.formatRupeesCompact(summary.todayNetSpendPaise),
            valueColor = c.inkPrimary,
            modifier = Modifier.weight(1f)
          )
        }
      }

      if (!summary.latestTitle.isNullOrBlank() && summary.latestAmountPaise != null && summary.latestType != null) {
        Spacer(modifier = Modifier.height(12.dp))
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Text(
            text = "Latest: ${summary.latestTitle}",
            style = MaterialTheme.typography.bodySmall,
            color = c.inkSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
          )
          Spacer(modifier = Modifier.width(12.dp))
          Text(
            text = MoneyUtils.formatSignedRupees(summary.latestAmountPaise, summary.latestType),
            style = MaterialTheme.typography.labelLarge,
            color = if (summary.latestType == TransactionType.DEBIT) c.expenseRed else c.incomeGreen,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
          )
        }
      }
    }
  }
}

@Composable
private fun CategoryPreviewCard(
  item: CategoryBreakdownItem,
  onClick: () -> Unit
) {
  val c = AppColors
  val barColor = parseHexColor(item.colorHex)
  val limit = item.monthlyLimitPaise
  val progress = if (limit != null && limit > 0L) {
    (item.spentPaise.toFloat() / limit.toFloat()).coerceIn(0f, 1f)
  } else {
    (item.percentage / 100f).coerceIn(0.05f, 1f)
  }
  CleanCard(
    modifier = Modifier
      .width(166.dp)
      .testTag("cat_preview_${item.categoryId}"),
    cornerRadius = 18.dp,
    onClick = onClick
  ) {
    Column(modifier = Modifier.padding(16.dp)) {
      Text(
        text = item.name,
        style = MaterialTheme.typography.labelLarge,
        color = c.inkSecondary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
      )
      Spacer(modifier = Modifier.height(6.dp))
      Text(
        text = MoneyUtils.formatRupeesCompact(item.spentPaise),
        style = MaterialTheme.typography.titleLarge,
        color = c.inkPrimary,
        fontWeight = FontWeight.Bold,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
      )
      Spacer(modifier = Modifier.height(12.dp))
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .height(6.dp)
          .clip(RoundedCornerShape(999.dp))
          .background(c.surfaceSubtle)
      ) {
        Box(
          modifier = Modifier
            .fillMaxWidth(progress)
            .height(6.dp)
            .clip(RoundedCornerShape(999.dp))
            .background(barColor)
        )
      }
      Spacer(modifier = Modifier.height(8.dp))
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
      ) {
        Text(
          text = String.format(java.util.Locale.US, "%.0f%%", item.percentage),
          style = MaterialTheme.typography.labelSmall,
          fontWeight = FontWeight.SemiBold,
          color = barColor
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
          text = limit?.let { "of ${MoneyUtils.formatRupeesCompact(it)}" } ?: "${item.transactionCount} txns",
          style = MaterialTheme.typography.labelSmall,
          color = c.inkMuted,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
      }
    }
  }
}
