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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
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
import com.example.ui.theme.AppColors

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
  val c = AppColors
  var showDeleteDialog by remember { mutableStateOf(false) }
  var showEditNoteDialog by remember { mutableStateOf(false) }

  if (details == null) {
    Column(
      modifier = Modifier
        .fillMaxSize()
        .background(c.background)
        .windowInsetsPadding(WindowInsets.statusBars)
        .padding(16.dp)
    ) {
      IconButton(onClick = onBack) {
        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = c.inkPrimary)
      }
      Spacer(modifier = Modifier.height(24.dp))
      Text("Transaction not found", style = MaterialTheme.typography.titleMedium, color = c.inkPrimary)
    }
    return
  }

  val tx = details.transaction
  val cat = details.category

  if (showDeleteDialog) {
    AlertDialog(
      onDismissRequest = { showDeleteDialog = false },
      containerColor = c.cardSurface,
      titleContentColor = c.inkPrimary,
      textContentColor = c.inkSecondary,
      title = { Text("Delete transaction?") },
      text = { Text("This removes the saved record permanently from your local database.") },
      confirmButton = {
        Button(
          onClick = {
            showDeleteDialog = false
            onDelete()
          },
          colors = ButtonDefaults.buttonColors(containerColor = c.expenseRed, contentColor = Color.White),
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
      containerColor = c.cardSurface,
      titleContentColor = c.inkPrimary,
      textContentColor = c.inkSecondary,
      title = { Text("Edit Merchant / Note") },
      text = {
        OutlinedTextField(
          value = noteText,
          onValueChange = { noteText = it },
          singleLine = true,
          label = { Text("Merchant / Note") },
          modifier = Modifier.fillMaxWidth()
        )
      },
      confirmButton = {
        Button(
          onClick = {
            onUpdateNote(noteText)
            showEditNoteDialog = false
          },
          colors = ButtonDefaults.buttonColors(containerColor = c.primary, contentColor = Color.White)
        ) { Text("Save") }
      },
      dismissButton = { TextButton(onClick = { showEditNoteDialog = false }) { Text("Cancel") } }
    )
  }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .background(c.background)
      .testTag("transaction_details_screen")
  ) {
    IndigoHeroContainer {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .windowInsetsPadding(WindowInsets.statusBars)
          .padding(horizontal = 10.dp, vertical = 12.dp),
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
          Text(
            "Transaction Details",
            style = MaterialTheme.typography.titleMedium,
            color = Color.White,
            fontWeight = FontWeight.Bold
          )
          IconButton(onClick = { showDeleteDialog = true }, modifier = Modifier.testTag("details_delete_button")) {
            Icon(Icons.Rounded.Delete, contentDescription = "Delete transaction", tint = Color.White)
          }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
          text = MoneyUtils.formatSignedRupees(tx.amountPaise, tx.transactionType),
          style = MaterialTheme.typography.displayLarge,
          color = Color.White,
          fontWeight = FontWeight.Bold,
          textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
          text = tx.transactionType.label,
          style = MaterialTheme.typography.labelLarge,
          color = Color.White.copy(alpha = 0.88f)
        )
        Spacer(modifier = Modifier.height(16.dp))
      }
    }

    Column(
      modifier = Modifier
        .weight(1f)
        .verticalScroll(rememberScrollState())
        .windowInsetsPadding(WindowInsets.navigationBars)
        .padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
      CleanCard {
        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
          DetailLine("Merchant / Party", tx.senderOrRecipient, onClick = { showEditNoteDialog = true })
          HorizontalDivider(color = c.divider)
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
          ) {
            Text(
              "Bank Account",
              style = MaterialTheme.typography.bodyMedium,
              color = c.inkSecondary,
              modifier = Modifier.weight(0.42f)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
              modifier = Modifier.weight(0.58f)
            ) {
              BankIdentityBadge(bankType = tx.bankType)
              details.bankAccount?.accountSuffix?.takeIf { it.isNotBlank() }?.let {
                Text(
                  "••$it",
                  style = MaterialTheme.typography.bodyMedium,
                  color = c.inkPrimary,
                  fontWeight = FontWeight.SemiBold,
                  maxLines = 1
                )
              }
            }
          }
          HorizontalDivider(color = c.divider)
          DetailLine("Date & Time", DateUtilsLocal.formatDateTime(tx.transactionDateMillis))
          HorizontalDivider(color = c.divider)
          DetailLine("Reference / UPI", tx.transactionReference ?: "Not available")
          HorizontalDivider(color = c.divider)
          DetailLine(
            "Last SMS Balance",
            tx.balanceAfterPaise?.let { MoneyUtils.formatRupees(it) } ?: "Not reported"
          )
          HorizontalDivider(color = c.divider)
          DetailLine("Source", tx.sourceType.label)
          if (tx.originalTransactionId != null) {
            HorizontalDivider(color = c.divider)
            DetailLine("Refund Link", "Original debit #${tx.originalTransactionId}")
          }
        }
      }

      // Direction review
      CleanCard {
        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text(
            "Transaction Direction",
            style = MaterialTheme.typography.titleSmall,
            color = c.inkPrimary,
            fontWeight = FontWeight.Bold
          )
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
          ) {
            listOf(TransactionType.DEBIT, TransactionType.CREDIT, TransactionType.REFUND, TransactionType.TRANSFER).forEach { type ->
              val isDebit = type == TransactionType.DEBIT
              FilterChip(
                selected = tx.transactionType == type,
                onClick = { onUpdateType(type) },
                label = { Text(type.label, maxLines = 1) },
                colors = FilterChipDefaults.filterChipColors(
                  containerColor = c.surfaceSubtle,
                  labelColor = c.inkSecondary,
                  selectedContainerColor = if (isDebit) c.expenseRedBg else c.incomeGreenBg,
                  selectedLabelColor = if (isDebit) c.expenseRed else c.incomeGreen
                ),
                border = FilterChipDefaults.filterChipBorder(
                  enabled = true,
                  selected = tx.transactionType == type,
                  borderColor = c.cardBorder,
                  selectedBorderColor = if (isDebit) c.expenseRed.copy(alpha = 0.4f) else c.incomeGreen.copy(alpha = 0.4f)
                )
              )
            }
          }
        }
      }

      // Category correction
      CleanCard {
        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text(
            "Category (${cat?.name ?: "Uncategorized"})",
            style = MaterialTheme.typography.titleSmall,
            color = c.inkPrimary,
            fontWeight = FontWeight.Bold
          )
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
          ) {
            categories.forEach { category ->
              FilterChip(
                selected = category.id == tx.categoryId,
                onClick = { onUpdateCategory(category.id) },
                label = { Text(category.name, maxLines = 1) },
                colors = FilterChipDefaults.filterChipColors(
                  containerColor = c.surfaceSubtle,
                  labelColor = c.inkSecondary,
                  selectedContainerColor = c.primarySoftTint,
                  selectedLabelColor = c.primary
                ),
                border = FilterChipDefaults.filterChipBorder(
                  enabled = true,
                  selected = category.id == tx.categoryId,
                  borderColor = c.cardBorder,
                  selectedBorderColor = c.primaryBorderTint
                )
              )
            }
          }
        }
      }

      // Receipt preview if attached
      if (!tx.receiptUri.isNullOrBlank()) {
        CleanCard {
          Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
              "Attached Receipt",
              style = MaterialTheme.typography.titleSmall,
              color = c.inkPrimary,
              fontWeight = FontWeight.Bold
            )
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
  val c = AppColors
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
      .padding(vertical = 3.dp),
    verticalAlignment = Alignment.Top
  ) {
    Text(
      label,
      style = MaterialTheme.typography.bodyMedium,
      color = c.inkSecondary,
      modifier = Modifier.weight(0.42f)
    )
    Spacer(modifier = Modifier.width(12.dp))
    Text(
      value,
      style = MaterialTheme.typography.bodyMedium,
      color = c.inkPrimary,
      fontWeight = FontWeight.SemiBold,
      textAlign = TextAlign.End,
      maxLines = 3,
      overflow = TextOverflow.Ellipsis,
      modifier = Modifier.weight(0.58f)
    )
  }
}
