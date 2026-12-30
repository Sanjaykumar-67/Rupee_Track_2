package com.example.presentation.transactions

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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.paging.LoadState
import androidx.paging.PagingData
import androidx.paging.compose.collectAsLazyPagingItems
import com.example.data.local.entity.CategoryEntity
import com.example.data.local.entity.TransactionWithDetails
import com.example.domain.model.BankType
import com.example.domain.model.TransactionType
import com.example.presentation.components.CleanCard
import com.example.presentation.components.EmptyStatePanel
import com.example.presentation.components.TransactionRowItem
import com.example.presentation.viewmodel.HistoryFilterState
import com.example.ui.theme.AppColors
import kotlinx.coroutines.flow.Flow

@Composable
fun TransactionHistoryScreen(
  pagedFlow: Flow<PagingData<TransactionWithDetails>>,
  filter: HistoryFilterState,
  categories: List<CategoryEntity>,
  onUpdateFilter: ((HistoryFilterState) -> HistoryFilterState) -> Unit,
  onBack: () -> Unit,
  onTransactionClick: (Long) -> Unit
) {
  val c = AppColors
  val lazyItems = pagedFlow.collectAsLazyPagingItems()

  Column(
    modifier = Modifier
      .fillMaxSize()
      .background(c.background)
      .windowInsetsPadding(WindowInsets.statusBars)
      .testTag("history_screen")
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 8.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically
    ) {
      IconButton(onClick = onBack, modifier = Modifier.testTag("history_back_button")) {
        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = c.inkPrimary)
      }
      Spacer(modifier = Modifier.width(4.dp))
      Column(modifier = Modifier.weight(1f)) {
        Text(
          "Transaction History",
          style = MaterialTheme.typography.titleLarge,
          color = c.inkPrimary,
          fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
          "Indian Bank & Canara Bank records",
          style = MaterialTheme.typography.labelSmall,
          color = c.inkSecondary
        )
      }
    }

    OutlinedTextField(
      value = filter.searchQuery,
      onValueChange = { q -> onUpdateFilter { it.copy(searchQuery = q) } },
      placeholder = { Text("Search merchant or UPI ref…") },
      leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = c.inkSecondary) },
      trailingIcon = {
        if (filter.searchQuery.isNotEmpty()) {
          IconButton(onClick = { onUpdateFilter { it.copy(searchQuery = "") } }) {
            Icon(Icons.Rounded.Clear, contentDescription = "Clear search", tint = c.inkSecondary)
          }
        }
      },
      singleLine = true,
      shape = RoundedCornerShape(14.dp),
      colors = OutlinedTextFieldDefaults.colors(
        focusedTextColor = c.inkPrimary,
        unfocusedTextColor = c.inkPrimary,
        focusedPlaceholderColor = c.inkMuted,
        unfocusedPlaceholderColor = c.inkMuted,
        unfocusedContainerColor = c.cardSurface,
        focusedContainerColor = c.cardSurface,
        unfocusedBorderColor = c.cardBorder,
        focusedBorderColor = c.primary
      ),
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 16.dp)
        .testTag("history_search_input")
    )

    Spacer(modifier = Modifier.height(10.dp))
    // Strict bank order: All -> Indian Bank -> Canara Bank -> Cash / Manual
    LazyRow(
      contentPadding = PaddingValues(horizontal = 16.dp),
      horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
      item {
        FilterChip(
          selected = filter.bankType == null,
          onClick = { onUpdateFilter { it.copy(bankType = null) } },
          label = { Text("All Banks", maxLines = 1) },
          colors = FilterChipDefaults.filterChipColors(
            containerColor = c.cardSurface,
            labelColor = c.inkSecondary,
            selectedContainerColor = c.primary,
            selectedLabelColor = Color.White
          ),
          border = FilterChipDefaults.filterChipBorder(
            enabled = true,
            selected = filter.bankType == null,
            borderColor = c.cardBorder,
            selectedBorderColor = c.primary
          )
        )
      }
      items(BankType.ALL_IN_ORDER, key = { it.name }) { bank ->
        FilterChip(
          selected = filter.bankType == bank,
          onClick = { onUpdateFilter { it.copy(bankType = if (it.bankType == bank) null else bank) } },
          label = { Text(bank.displayName, maxLines = 1) },
          colors = FilterChipDefaults.filterChipColors(
            containerColor = c.cardSurface,
            labelColor = c.inkSecondary,
            selectedContainerColor = c.primary,
            selectedLabelColor = Color.White
          ),
          border = FilterChipDefaults.filterChipBorder(
            enabled = true,
            selected = filter.bankType == bank,
            borderColor = c.cardBorder,
            selectedBorderColor = c.primary
          ),
          modifier = Modifier.testTag("history_bank_${bank.name.lowercase()}")
        )
      }
    }

    // Type & Category filter chips
    LazyRow(
      contentPadding = PaddingValues(horizontal = 16.dp),
      horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
      items(listOf(TransactionType.DEBIT, TransactionType.CREDIT, TransactionType.REFUND), key = { it.name }) { t ->
        FilterChip(
          selected = filter.txType == t,
          onClick = { onUpdateFilter { it.copy(txType = if (it.txType == t) null else t) } },
          label = { Text(t.label, maxLines = 1) },
          colors = FilterChipDefaults.filterChipColors(
            containerColor = c.cardSurface,
            labelColor = c.inkSecondary,
            selectedContainerColor = c.primarySoftTint,
            selectedLabelColor = c.primary
          ),
          border = FilterChipDefaults.filterChipBorder(
            enabled = true,
            selected = filter.txType == t,
            borderColor = c.cardBorder,
            selectedBorderColor = c.primaryBorderTint
          ),
          modifier = Modifier.testTag("history_type_${t.name.lowercase()}")
        )
      }
      items(categories.take(8), key = { "hcat_${it.id}" }) { cat ->
        FilterChip(
          selected = filter.categoryId == cat.id,
          onClick = { onUpdateFilter { it.copy(categoryId = if (it.categoryId == cat.id) null else cat.id) } },
          label = { Text(cat.name, maxLines = 1) },
          colors = FilterChipDefaults.filterChipColors(
            containerColor = c.cardSurface,
            labelColor = c.inkSecondary,
            selectedContainerColor = c.primarySoftTint,
            selectedLabelColor = c.primary
          ),
          border = FilterChipDefaults.filterChipBorder(
            enabled = true,
            selected = filter.categoryId == cat.id,
            borderColor = c.cardBorder,
            selectedBorderColor = c.primaryBorderTint
          )
        )
      }
    }

    Spacer(modifier = Modifier.height(8.dp))
    val isEmpty = lazyItems.loadState.refresh is LoadState.NotLoading && lazyItems.itemCount == 0
    if (isEmpty) {
      CleanCard(modifier = Modifier.padding(16.dp)) {
        EmptyStatePanel(
          icon = Icons.Rounded.History,
          title = "No matching transactions",
          subtitle = "Try clearing a filter or syncing bank SMS alerts."
        )
      }
    } else {
      LazyColumn(
        modifier = Modifier
          .weight(1f)
          .windowInsetsPadding(WindowInsets.navigationBars),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        items(
          count = lazyItems.itemCount,
          key = { idx -> lazyItems.peek(idx)?.transaction?.id ?: "placeholder_$idx" }
        ) { index ->
          val item = lazyItems[index]
          if (item != null) {
            CleanCard(cornerRadius = 16.dp) {
              TransactionRowItem(
                item = item,
                onClick = { onTransactionClick(item.transaction.id) }
              )
            }
          }
        }
      }
    }
  }
}
