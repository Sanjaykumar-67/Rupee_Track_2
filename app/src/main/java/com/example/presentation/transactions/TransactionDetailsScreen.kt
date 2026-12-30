package com.example.presentation.transactions

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.local.entity.CategoryEntity
import com.example.data.local.entity.TransactionWithDetails
import com.example.domain.calculation.DateUtilsLocal
import com.example.domain.calculation.MoneyUtils
import com.example.domain.model.TransactionType
import com.example.presentation.components.BankIdentityBadge
import com.example.presentation.components.CleanCard
import com.example.presentation.components.IndigoHeroContainer
import com.example.ui.theme.AppBackground
import com.example.ui.theme.DividerLight
import com.example.ui.theme.ExpenseRed
import com.example.ui.theme.IncomeGreen
import com.example.ui.theme.IndigoPrimary
import com.example.ui.theme.IndigoSoftTint
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TransactionDetailsScreen(
  details: TransactionWithDetails?,
  categories: List<CategoryEntity>,
  onBack: () -> Unit,
  onUpdateCategory: (Long) -> Unit,
  onUpdateType: (TransactionType) -> Unit,
  onUpdateNote: (String) -> Unit,
  onDelete: () -> Unit
) {
  var showDeleteDialog by remember { mutableStateOf(false) }
  var showEditNoteDialog by remember { mutableStateOf(false) }

  if (details == null) {
    Column(
      modifier = Modifier
        .fillMaxSize()
        .background(AppBackground)
        .windowInsetsPadding(WindowInsets.statusBars)
        .padding(16.dp)
    ) {
      IconButton(onClick = onBack) {
        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
      }
      Spacer(modifier = Modifier.height(24.dp))
      Text("Transaction not found", style = MaterialTheme.typography.titleMedium, color = InkPrimary)
    }
    return
  }

  val tx = details.transaction
  val cat = details.category

  if (showDeleteDialog) {
    AlertDialog(
      onDismissRequest = { showDeleteDialog = false },
      title = { Text("Delete transaction?") },
      text = { Text("This removes the saved record permanently from your local database.") },
      confirmButton = {
        Button(
          onClick = {
            showDeleteDialog = false
            onDelete()
          },
          colors = ButtonDefaults.buttonColors(containerColor = ExpenseRed),
          modifier = Modifier.testTag("confirm_delete_tx")
        ) { Text("Delete") }
      },
      dismissButton = {
        TextButton(onClick = { showDeleteDialog = false }) { Text("Cancel") }
      }
    )
  }

  if (showEditNoteDialog) {
    var noteText by remember { mutableStateOf(tx.senderOrRecipient) }
    AlertDialog(
      onDismissRequest = { showEditNoteDialog = false },
      title = { Text("Edit Merchant / Note") },
      text = {
        OutlinedTextField(
          value = noteText,
          onValueChange = { noteText = it },
          singleLine = true,
          label = { Text("Merchant / Note") }
        )
      },
      confirmButton = {
        Button(
          onClick = {
            onUpdateNote(noteText)
            showEditNoteDialog = false
          },
          colors = ButtonDefaults.buttonColors(containerColor = IndigoPrimary)
        ) { Text("Save") }
      },
      dismissButton = { TextButton(onClick = { showEditNoteDialog = false }) { Text("Cancel") } }
    )
  }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .background(AppBackground)
      .testTag("transaction_details_screen")
  ) {
    IndigoHeroContainer {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .windowInsetsPadding(WindowInsets.statusBars)
          .padding(horizontal = 8.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          IconButton(onClick = onBack, modifier = Modifier.testTag("details_back_button")) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = Color.White)
          }
          Text("Transaction Details", style = MaterialTheme.typography.titleMedium, color = Color.White, fontWeight = FontWeight.Bold)
          IconButton(onClick = { showDeleteDialog = true }, modifier = Modifier.testTag("details_delete_button")) {
            Icon(Icons.Rounded.Delete, contentDescription = "Delete transaction", tint = Color.White)
          }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
          text = MoneyUtils.formatSignedRupees(tx.amountPaise, tx.transactionType),
          style = MaterialTheme.typography.displayLarge,
          color = Color.White,
          fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
          text = tx.transactionType.label,
          style = MaterialTheme.typography.labelLarge,
          color = Color.White.copy(alpha = 0.88f)
        )
        Spacer(modifier = Modifier.height(14.dp))
      }
    }

    Column(
      modifier = Modifier
        .weight(1f)
        .verticalScroll(rememberScrollState())
        .windowInsetsPadding(WindowInsets.navigationBars)
        .padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
      CleanCard {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          DetailLine("Merchant / Party", tx.senderOrRecipient, onClick = { showEditNoteDialog = true })
          HorizontalDivider(color = DividerLight)
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Text("Bank Account", style = MaterialTheme.typography.bodyMedium, color = InkSecondary)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              BankIdentityBadge(bankType = tx.bankType)
              details.bankAccount?.accountSuffix?.takeIf { it.isNotBlank() }?.let {
                Text("••$it", style = MaterialTheme.typography.bodyMedium, color = InkPrimary, fontWeight = FontWeight.SemiBold)
              }
            }
          }
          HorizontalDivider(color = DividerLight)
          DetailLine("Date & Time", DateUtilsLocal.formatDateTime(tx.transactionDateMillis))
          HorizontalDivider(color = DividerLight)
          DetailLine("Reference / UPI", tx.transactionReference ?: "Not available")
          HorizontalDivider(color = DividerLight)
          DetailLine(
            "Last SMS Balance",
            tx.balanceAfterPaise?.let { MoneyUtils.formatRupees(it) } ?: "Not reported"
          )
          HorizontalDivider(color = DividerLight)
          DetailLine("Source", tx.sourceType.label)
          if (tx.originalTransactionId != null) {
            HorizontalDivider(color = DividerLight)
            DetailLine("Refund Link", "Linked to original debit #${tx.originalTransactionId}")
          }
        }
      }

      // Direction review (lets user fix credit -> refund if bank didn't include refund keyword)
      CleanCard {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text("Transaction Direction", style = MaterialTheme.typography.titleSmall, color = InkPrimary, fontWeight = FontWeight.Bold)
          FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(TransactionType.DEBIT, TransactionType.CREDIT, TransactionType.REFUND, TransactionType.TRANSFER).forEach { type ->
              FilterChip(
                selected = tx.transactionType == type,
                onClick = { onUpdateType(type) },
                label = { Text(type.label) },
                colors = FilterChipDefaults.filterChipColors(
                  selectedContainerColor = if (type == TransactionType.DEBIT) ExpenseRed.copy(alpha = 0.14f) else IncomeGreen.copy(alpha = 0.14f),
                  selectedLabelColor = if (type == TransactionType.DEBIT) ExpenseRed else IncomeGreen
                )
              )
            }
          }
        }
      }

      // Category correction
      CleanCard {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text("Category (${cat?.name ?: "Uncategorized"})", style = MaterialTheme.typography.titleSmall, color = InkPrimary, fontWeight = FontWeight.Bold)
          FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            categories.forEach { c ->
              FilterChip(
                selected = c.id == tx.categoryId,
                onClick = { onUpdateCategory(c.id) },
                label = { Text(c.name) },
                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = IndigoSoftTint, selectedLabelColor = IndigoPrimary)
              )
            }
          }
        }
      }

      // Receipt preview if attached
      if (!tx.receiptUri.isNullOrBlank()) {
        CleanCard {
          Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Attached Receipt", style = MaterialTheme.typography.titleSmall, color = InkPrimary, fontWeight = FontWeight.Bold)
            AsyncImage(
              model = Uri.parse(tx.receiptUri),
              contentDescription = "Receipt image",
              contentScale = ContentScale.Crop,
              modifier = Modifier
                .fillMaxWidth()
                .height(220.dp)
                .clip(RoundedCornerShape(14.dp))
            )
          }
        }
      }
    }
  }
}

@Composable
private fun DetailLine(label: String, value: String, onClick: (() -> Unit)? = null) {
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
      .padding(vertical = 2.dp),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically
  ) {
    Text(label, style = MaterialTheme.typography.bodyMedium, color = InkSecondary)
    Spacer(modifier = Modifier.width(12.dp))
    Text(value, style = MaterialTheme.typography.bodyMedium, color = InkPrimary, fontWeight = FontWeight.SemiBold)
  }
}
