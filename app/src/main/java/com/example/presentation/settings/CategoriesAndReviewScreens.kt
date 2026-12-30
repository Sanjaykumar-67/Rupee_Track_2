package com.example.presentation.settings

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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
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
import com.example.ui.theme.AppBackground
import com.example.ui.theme.ExpenseRed
import com.example.ui.theme.IncomeGreen
import com.example.ui.theme.IndigoPrimary
import com.example.ui.theme.InkMuted
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary

@Composable
fun CategoriesScreen(
  categories: List<CategoryEntity>,
  onBack: () -> Unit,
  onCategoryClick: (Long) -> Unit,
  onUpdateLimit: (Long, String) -> Unit
) {
  var editing by remember { mutableStateOf<CategoryEntity?>(null) }

  editing?.let { cat ->
    var input by remember { mutableStateOf(cat.monthlyLimitPaise?.let { MoneyUtils.paiseToInputString(it) }.orEmpty()) }
    AlertDialog(
      onDismissRequest = { editing = null },
      title = { Text("${cat.name} Monthly Limit") },
      text = {
        OutlinedTextField(
          value = input,
          onValueChange = { input = it.filter { ch -> ch.isDigit() || ch == '.' } },
          label = { Text("Limit in ₹ (blank clears)") },
          singleLine = true,
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
        )
      },
      confirmButton = {
        Button(
          onClick = {
            onUpdateLimit(cat.id, input)
            editing = null
          },
          colors = ButtonDefaults.buttonColors(containerColor = IndigoPrimary)
        ) { Text("Save") }
      },
      dismissButton = { TextButton(onClick = { editing = null }) { Text("Cancel") } }
    )
  }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .background(AppBackground)
      .windowInsetsPadding(WindowInsets.statusBars)
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(8.dp),
      verticalAlignment = Alignment.CenterVertically
    ) {
      IconButton(onClick = onBack) {
        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = InkPrimary)
      }
      Text("Categories", style = MaterialTheme.typography.titleLarge, color = InkPrimary, fontWeight = FontWeight.Bold)
    }

    LazyColumn(
      contentPadding = PaddingValues(16.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
      modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)
    ) {
      items(categories, key = { it.id }) { cat ->
        CleanCard(cornerRadius = 16.dp, onClick = { onCategoryClick(cat.id) }) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
          ) {
            CategoryIconTile(iconKey = cat.iconKey, colorHex = cat.colorHex, size = 40.dp)
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
              Text(cat.name, style = MaterialTheme.typography.titleSmall, color = InkPrimary, fontWeight = FontWeight.SemiBold)
              Text(
                text = cat.monthlyLimitPaise?.let { "Monthly limit: ${MoneyUtils.formatRupeesCompact(it)}" } ?: "No limit set",
                style = MaterialTheme.typography.labelSmall,
                color = InkMuted
              )
            }
            TextButton(onClick = { editing = cat }) {
              Text("Limit", color = IndigoPrimary)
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
  var confirmingAlert by remember { mutableStateOf<Pair<UnrecognizedAlertEntity, TransactionType>?>(null) }

  confirmingAlert?.let { (alert, initialType) ->
    var amountInput by remember {
      mutableStateOf(alert.candidateAmountPaise?.let { MoneyUtils.paiseToInputString(it) }.orEmpty())
    }
    AlertDialog(
      onDismissRequest = { confirmingAlert = null },
      title = { Text("Confirm as ${initialType.label}") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(alert.redactedPreview, style = MaterialTheme.typography.bodySmall, color = InkSecondary)
          OutlinedTextField(
            value = amountInput,
            onValueChange = { amountInput = it.filter { ch -> ch.isDigit() || ch == '.' } },
            label = { Text("Exact amount (₹)") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.testTag("review_amount_input")
          )
        }
      },
      confirmButton = {
        Button(
          onClick = {
            onConfirmAlert(alert.id, initialType, amountInput)
            confirmingAlert = null
          },
          colors = ButtonDefaults.buttonColors(containerColor = IndigoPrimary),
          modifier = Modifier.testTag("review_confirm_save")
        ) { Text("Save") }
      },
      dismissButton = { TextButton(onClick = { confirmingAlert = null }) { Text("Cancel") } }
    )
  }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .background(AppBackground)
      .windowInsetsPadding(WindowInsets.statusBars)
      .testTag("review_queue_screen")
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(8.dp),
      verticalAlignment = Alignment.CenterVertically
    ) {
      IconButton(onClick = onBack, modifier = Modifier.testTag("review_back_button")) {
        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = InkPrimary)
      }
      Column {
        Text("Unrecognised Alerts", style = MaterialTheme.typography.titleLarge, color = InkPrimary, fontWeight = FontWeight.Bold)
        Text("Zero budget effect until you confirm", style = MaterialTheme.typography.labelSmall, color = InkSecondary)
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
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)
      ) {
        items(alerts, key = { it.id }) { alert ->
          CleanCard {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
              ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                  BankIdentityBadge(bankType = alert.bankType)
                  Text(alert.senderId, style = MaterialTheme.typography.labelMedium, color = InkSecondary)
                }
                Text(DateUtilsLocal.formatShortDate(alert.receivedAtMillis), style = MaterialTheme.typography.labelSmall, color = InkMuted)
              }
              Text(
                text = alert.redactedPreview,
                style = MaterialTheme.typography.bodyMedium,
                color = InkPrimary
              )
              if (alert.candidateAmountPaise != null || alert.candidateDirection != null) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                  Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = IndigoPrimary)
                  Text(
                    text = "Detected hint: ${alert.candidateDirection?.label ?: "Unknown"} ${alert.candidateAmountPaise?.let { MoneyUtils.formatRupees(it) }.orEmpty()}",
                    style = MaterialTheme.typography.labelMedium,
                    color = IndigoPrimary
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
                  modifier = Modifier.weight(1f)
                ) { Text("Debit", color = ExpenseRed) }
                OutlinedButton(
                  onClick = { confirmingAlert = alert to TransactionType.CREDIT },
                  modifier = Modifier.weight(1f)
                ) { Text("Credit", color = IncomeGreen) }
                OutlinedButton(
                  onClick = { confirmingAlert = alert to TransactionType.REFUND },
                  modifier = Modifier.weight(1f)
                ) { Text("Refund", color = IncomeGreen) }
              }
              TextButton(
                onClick = { onDismissAlert(alert.id) },
                modifier = Modifier.align(Alignment.End)
              ) { Text("Dismiss", color = InkMuted) }
            }
          }
        }
      }
    }
  }
}
