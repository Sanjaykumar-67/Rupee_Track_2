package com.example.presentation.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.entity.CategoryEntity
import com.example.data.local.entity.UnrecognizedAlertEntity
import com.example.domain.calculation.DateUtilsLocal
import com.example.domain.calculation.MoneyUtils
import com.example.domain.model.TransactionType
import com.example.presentation.components.BankIdentityBadge
import com.example.presentation.components.CategoryIconTile
import com.example.presentation.components.CleanCard
import com.example.presentation.components.EmptyStatePanel
import com.example.ui.theme.AppColors

@Composable
fun CategoriesScreen(
  categories: List<CategoryEntity>,
  onBack: () -> Unit,
  onCategoryClick: (Long) -> Unit,
  onUpdateLimit: (Long, String) -> Unit
) {
  val c = AppColors
  var editing by remember { mutableStateOf<CategoryEntity?>(null) }

  editing?.let { cat ->
    var input by remember { mutableStateOf(cat.monthlyLimitPaise?.let { MoneyUtils.paiseToInputString(it) }.orEmpty()) }
    AlertDialog(
      onDismissRequest = { editing = null },
      containerColor = c.cardSurface,
      titleContentColor = c.inkPrimary,
      textContentColor = c.inkSecondary,
      title = { Text("${cat.name} Monthly Limit") },
      text = {
        OutlinedTextField(
          value = input,
          onValueChange = { input = it.filter { ch -> ch.isDigit() || ch == '.' } },
          label = { Text("Limit in ₹ (blank clears)") },
          singleLine = true,
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
          modifier = Modifier.fillMaxWidth()
        )
      },
      confirmButton = {
        Button(
          onClick = {
            onUpdateLimit(cat.id, input)
            editing = null
          },
          colors = ButtonDefaults.buttonColors(containerColor = c.primary, contentColor = Color.White)
        ) { Text("Save") }
      },
      dismissButton = { TextButton(onClick = { editing = null }) { Text("Cancel") } }
    )
  }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .background(c.background)
      .windowInsetsPadding(WindowInsets.statusBars)
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 8.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically
    ) {
      IconButton(onClick = onBack) {
        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = c.inkPrimary)
      }
      Spacer(modifier = Modifier.width(4.dp))
      Text(
        "Categories",
        style = MaterialTheme.typography.titleLarge,
        color = c.inkPrimary,
        fontWeight = FontWeight.Bold
      )
    }

    LazyColumn(
      contentPadding = PaddingValues(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
      modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)
    ) {
      items(categories, key = { it.id }) { cat ->
        CleanCard(cornerRadius = 16.dp, onClick = { onCategoryClick(cat.id) }) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
          ) {
            CategoryIconTile(iconKey = cat.iconKey, colorHex = cat.colorHex, size = 42.dp)
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
              Text(
                cat.name,
                style = MaterialTheme.typography.titleSmall,
                color = c.inkPrimary,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
              )
              Spacer(modifier = Modifier.height(2.dp))
              Text(
                text = cat.monthlyLimitPaise?.let { "Monthly limit: ${MoneyUtils.formatRupeesCompact(it)}" } ?: "No limit set",
                style = MaterialTheme.typography.labelSmall,
                color = c.inkMuted,
                maxLines = 1
              )
            }
            Spacer(modifier = Modifier.width(8.dp))
            TextButton(onClick = { editing = cat }) {
              Text("Limit", color = c.primary, fontWeight = FontWeight.SemiBold)
            }
          }
        }
      }
    }
  }
}

@Composable
fun UnrecognizedAlertsScreen(
  alerts: List<UnrecognizedAlertEntity>,
  onBack: () -> Unit,
  onConfirmAlert: (alertId: Long, type: TransactionType, amountText: String) -> Unit,
  onDismissAlert: (Long) -> Unit
) {
  val c = AppColors
  var confirmingAlert by remember { mutableStateOf<Pair<UnrecognizedAlertEntity, TransactionType>?>(null) }

  confirmingAlert?.let { (alert, initialType) ->
    var amountInput by remember {
      mutableStateOf(alert.candidateAmountPaise?.let { MoneyUtils.paiseToInputString(it) }.orEmpty())
    }
    AlertDialog(
      onDismissRequest = { confirmingAlert = null },
      containerColor = c.cardSurface,
      titleContentColor = c.inkPrimary,
      textContentColor = c.inkSecondary,
      title = { Text("Confirm as ${initialType.label}") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text(alert.redactedPreview, style = MaterialTheme.typography.bodySmall, color = c.inkSecondary)
          OutlinedTextField(
            value = amountInput,
            onValueChange = { amountInput = it.filter { ch -> ch.isDigit() || ch == '.' } },
            label = { Text("Exact amount (₹)") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier
              .fillMaxWidth()
              .testTag("review_amount_input")
          )
        }
      },
      confirmButton = {
        Button(
          onClick = {
            onConfirmAlert(alert.id, initialType, amountInput)
            confirmingAlert = null
          },
          colors = ButtonDefaults.buttonColors(containerColor = c.primary, contentColor = Color.White),
          modifier = Modifier.testTag("review_confirm_save")
        ) { Text("Save") }
      },
      dismissButton = { TextButton(onClick = { confirmingAlert = null }) { Text("Cancel") } }
    )
  }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .background(c.background)
      .windowInsetsPadding(WindowInsets.statusBars)
      .testTag("review_queue_screen")
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 8.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically
    ) {
      IconButton(onClick = onBack, modifier = Modifier.testTag("review_back_button")) {
        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = c.inkPrimary)
      }
      Spacer(modifier = Modifier.width(4.dp))
      Column(modifier = Modifier.weight(1f)) {
        Text(
          "Unrecognised Alerts",
          style = MaterialTheme.typography.titleLarge,
          color = c.inkPrimary,
          fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
          "Zero budget effect until you confirm",
          style = MaterialTheme.typography.labelSmall,
          color = c.inkSecondary
        )
      }
    }

    if (alerts.isEmpty()) {
      CleanCard(modifier = Modifier.padding(16.dp)) {
        EmptyStatePanel(
          icon = Icons.Rounded.CheckCircle,
          title = "Review queue is clear",
          subtitle = "Any valid Indian Bank or Canara Bank SMS whose format is uncertain will appear here safely redacted."
        )
      }
    } else {
      LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)
      ) {
        items(alerts, key = { it.id }) { alert ->
          CleanCard {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                  modifier = Modifier.weight(1f)
                ) {
                  BankIdentityBadge(bankType = alert.bankType)
                  Text(
                    alert.senderId,
                    style = MaterialTheme.typography.labelMedium,
                    color = c.inkSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                  )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                  DateUtilsLocal.formatShortDate(alert.receivedAtMillis),
                  style = MaterialTheme.typography.labelSmall,
                  color = c.inkMuted,
                  maxLines = 1
                )
              }
              Text(
                text = alert.redactedPreview,
                style = MaterialTheme.typography.bodyMedium,
                color = c.inkPrimary
              )
              if (alert.candidateAmountPaise != null || alert.candidateDirection != null) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                  Icon(
                    Icons.Rounded.WarningAmber,
                    contentDescription = null,
                    tint = c.primary,
                    modifier = Modifier.size(18.dp)
                  )
                  Text(
                    text = "Detected hint: ${alert.candidateDirection?.label ?: "Unknown"} ${alert.candidateAmountPaise?.let { MoneyUtils.formatRupees(it) }.orEmpty()}",
                    style = MaterialTheme.typography.labelMedium,
                    color = c.primary
                  )
                }
              }
              Spacer(modifier = Modifier.height(2.dp))
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
              ) {
                OutlinedButton(
                  onClick = { confirmingAlert = alert to TransactionType.DEBIT },
                  border = BorderStroke(1.dp, c.expenseRed.copy(alpha = 0.45f)),
                  contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                  modifier = Modifier.weight(1f)
                ) { Text("Debit", color = c.expenseRed, maxLines = 1) }
                OutlinedButton(
                  onClick = { confirmingAlert = alert to TransactionType.CREDIT },
                  border = BorderStroke(1.dp, c.incomeGreen.copy(alpha = 0.45f)),
                  contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                  modifier = Modifier.weight(1f)
                ) { Text("Credit", color = c.incomeGreen, maxLines = 1) }
                OutlinedButton(
                  onClick = { confirmingAlert = alert to TransactionType.REFUND },
                  border = BorderStroke(1.dp, c.incomeGreen.copy(alpha = 0.45f)),
                  contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                  modifier = Modifier.weight(1f)
                ) { Text("Refund", color = c.incomeGreen, maxLines = 1) }
              }
              TextButton(
                onClick = { onDismissAlert(alert.id) },
                modifier = Modifier.align(Alignment.End)
              ) { Text("Dismiss", color = c.inkMuted) }
            }
          }
        }
      }
    }
  }
}
