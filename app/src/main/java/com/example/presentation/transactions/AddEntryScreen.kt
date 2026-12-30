package com.example.presentation.transactions

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.local.entity.CategoryEntity
import com.example.domain.calculation.DateUtilsLocal
import com.example.domain.calculation.MoneyUtils
import com.example.domain.model.BankType
import com.example.domain.model.CategoryType
import com.example.domain.model.TransactionType
import com.example.presentation.components.IndigoHeroContainer
import com.example.presentation.components.categoryIconFor
import com.example.ui.theme.AppColors
import com.example.ui.theme.OutfitFont
import com.example.ui.theme.parseHexColor

/**
 * Add Expense / Add Income screen: indigo gradient header + live ₹ amount + rounded form sheet
 * with full Light & Deep Indigo-Slate Dark theme support.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddEntryScreen(
  categories: List<CategoryEntity>,
  initialIsIncome: Boolean = false,
  onBack: () -> Unit,
  onSave: (
    bankType: BankType,
    transactionType: TransactionType,
    amountText: String,
    categoryId: Long?,
    dateMillis: Long,
    note: String,
    receiptUri: String?
  ) -> Unit
) {
  val c = AppColors
  var isIncome by remember { mutableStateOf(initialIsIncome) }
  var amountText by remember { mutableStateOf("") }
  var selectedBank by remember { mutableStateOf(BankType.INDIAN_BANK) }
  var selectedDateMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
  var note by remember { mutableStateOf("") }
  var receiptUri by remember { mutableStateOf<Uri?>(null) }
  var showDatePicker by remember { mutableStateOf(false) }

  val visibleCategories = remember(categories, isIncome) {
    categories.filter { cat ->
      if (isIncome) cat.categoryType != CategoryType.EXPENSE else cat.categoryType != CategoryType.INCOME
    }.ifEmpty { categories }
  }
  var selectedCategoryId by remember(visibleCategories) {
    mutableStateOf(visibleCategories.firstOrNull()?.id)
  }
  LaunchedEffect(visibleCategories) {
    if (visibleCategories.none { it.id == selectedCategoryId }) {
      selectedCategoryId = visibleCategories.firstOrNull()?.id
    }
  }

  // Zero-permission Android Photo Picker (Play Policy compliant)
  val photoPickerLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.PickVisualMedia()
  ) { uri -> if (uri != null) receiptUri = uri }

  if (showDatePicker) {
    val dateState = rememberDatePickerState(initialSelectedDateMillis = selectedDateMillis)
    DatePickerDialog(
      onDismissRequest = { showDatePicker = false },
      confirmButton = {
        TextButton(
          onClick = {
            dateState.selectedDateMillis?.let { selectedDateMillis = it }
            showDatePicker = false
          }
        ) { Text("OK") }
      },
      dismissButton = {
        TextButton(onClick = { showDatePicker = false }) { Text("Cancel") }
      }
    ) {
      DatePicker(state = dateState)
    }
  }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .background(c.heroStart)
  ) {
    // Indigo gradient header
    IndigoHeroContainer {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .windowInsetsPadding(WindowInsets.statusBars)
          .padding(horizontal = 14.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween
        ) {
          IconButton(
            onClick = onBack,
            modifier = Modifier
              .clip(CircleShape)
              .background(Color.White.copy(alpha = 0.16f))
              .testTag("add_back_button")
          ) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = Color.White)
          }
          Text(
            text = if (isIncome) "Add Income" else "Add Expense",
            style = MaterialTheme.typography.titleMedium,
            color = Color.White,
            fontWeight = FontWeight.Bold
          )
          Spacer(modifier = Modifier.size(48.dp))
        }

        Spacer(modifier = Modifier.height(12.dp))
        Surface(
          shape = RoundedCornerShape(999.dp),
          color = Color.White.copy(alpha = 0.18f)
        ) {
          Row(modifier = Modifier.padding(4.dp)) {
            listOf(false to "Expense", true to "Income").forEach { (inc, label) ->
              val active = isIncome == inc
              Box(
                modifier = Modifier
                  .minimumInteractiveComponentSize()
                  .clip(RoundedCornerShape(999.dp))
                  .background(if (active) Color.White else Color.Transparent)
                  .clickable { isIncome = inc }
                  .padding(horizontal = 24.dp, vertical = 10.dp)
                  .testTag(if (inc) "toggle_add_income" else "toggle_add_expense"),
                contentAlignment = Alignment.Center
              ) {
                Text(
                  text = label,
                  style = MaterialTheme.typography.labelLarge,
                  color = if (active) c.heroStart else Color.White,
                  fontWeight = FontWeight.SemiBold,
                  maxLines = 1
                )
              }
            }
          }
        }

        Spacer(modifier = Modifier.height(18.dp))
        Text(
          text = "Enter Amount",
          style = MaterialTheme.typography.bodySmall,
          color = Color.White.copy(alpha = 0.86f)
        )
        Spacer(modifier = Modifier.height(6.dp))
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.Center,
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
        ) {
          Text(
            text = "₹",
            fontFamily = OutfitFont,
            fontSize = 36.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White.copy(alpha = 0.92f)
          )
          Spacer(modifier = Modifier.width(6.dp))
          Box(contentAlignment = Alignment.Center) {
            if (amountText.isEmpty()) {
              Text(
                text = "0.00",
                fontFamily = OutfitFont,
                fontSize = 40.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White.copy(alpha = 0.45f)
              )
            }
            BasicTextField(
              value = amountText,
              onValueChange = { raw ->
                val filtered = raw.filter { it.isDigit() || it == '.' }
                if (filtered.count { it == '.' } <= 1 && filtered.length <= 10) {
                  amountText = filtered
                }
              },
              singleLine = true,
              cursorBrush = SolidColor(Color.White),
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
              textStyle = TextStyle(
                fontFamily = OutfitFont,
                fontSize = 40.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                textAlign = TextAlign.Center
              ),
              modifier = Modifier
                .widthIn(min = 120.dp, max = 260.dp)
                .testTag("add_amount_input")
            )
          }
        }
        Spacer(modifier = Modifier.height(20.dp))
      }
    }

    // Rounded Form Sheet matching active Light / Dark palette
    Surface(
      modifier = Modifier.weight(1f),
      shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
      color = c.cardSurface
    ) {
      Column(
        modifier = Modifier
          .fillMaxSize()
          .windowInsetsPadding(WindowInsets.navigationBars)
      ) {
        Column(
          modifier = Modifier
            .weight(1f)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 22.dp),
          verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
          Text(
            text = "Category",
            style = MaterialTheme.typography.titleMedium,
            color = c.inkPrimary,
            fontWeight = FontWeight.Bold
          )

          // 3-column Category Grid with generous spacing
          val rows = remember(visibleCategories) { visibleCategories.take(9).chunked(3) }
          Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            rows.forEach { rowCats ->
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
              ) {
                rowCats.forEach { cat ->
                  val selected = cat.id == selectedCategoryId
                  val tint = parseHexColor(cat.colorHex)
                  Surface(
                    modifier = Modifier
                      .weight(1f)
                      .height(78.dp)
                      .clip(RoundedCornerShape(16.dp))
                      .clickable { selectedCategoryId = cat.id }
                      .testTag("add_cat_${cat.name.lowercase()}"),
                    shape = RoundedCornerShape(16.dp),
                    color = if (selected) c.primarySoftTint else c.surfaceSubtle,
                    border = BorderStroke(
                      width = if (selected) 1.5.dp else 1.dp,
                      color = if (selected) c.primaryBorderTint else c.cardBorder
                    )
                  ) {
                    Column(
                      modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 6.dp, vertical = 8.dp),
                      horizontalAlignment = Alignment.CenterHorizontally,
                      verticalArrangement = Arrangement.Center
                    ) {
                      Icon(
                        imageVector = categoryIconFor(cat.iconKey),
                        contentDescription = cat.name,
                        tint = if (selected) c.primary else tint,
                        modifier = Modifier.size(22.dp)
                      )
                      Spacer(modifier = Modifier.height(6.dp))
                      Text(
                        text = cat.name,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        color = if (selected) c.primary else c.inkSecondary,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                      )
                    }
                  }
                }
                repeat(3 - rowCats.size) { Spacer(modifier = Modifier.weight(1f)) }
              }
            }
          }

          // Date & Payment Account side-by-side with safe icon spacing
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text("Date", style = MaterialTheme.typography.labelMedium, color = c.inkSecondary)
              Spacer(modifier = Modifier.height(6.dp))
              Surface(
                shape = RoundedCornerShape(14.dp),
                color = c.surfaceSubtle,
                border = BorderStroke(1.dp, c.cardBorder),
                modifier = Modifier
                  .fillMaxWidth()
                  .height(52.dp)
                  .clickable { showDatePicker = true }
                  .testTag("add_date_button")
              ) {
                Row(
                  modifier = Modifier.padding(horizontal = 14.dp),
                  verticalAlignment = Alignment.CenterVertically
                ) {
                  Text(
                    text = DateUtilsLocal.formatShortDate(selectedDateMillis),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = c.inkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                  )
                  Spacer(modifier = Modifier.width(8.dp))
                  Icon(
                    Icons.Rounded.CalendarToday,
                    contentDescription = "Pick date",
                    tint = c.inkSecondary,
                    modifier = Modifier.size(18.dp)
                  )
                }
              }
            }

            Column(modifier = Modifier.weight(1f)) {
              Text("Account", style = MaterialTheme.typography.labelMedium, color = c.inkSecondary)
              Spacer(modifier = Modifier.height(6.dp))
              Surface(
                shape = RoundedCornerShape(14.dp),
                color = c.surfaceSubtle,
                border = BorderStroke(1.dp, c.cardBorder),
                modifier = Modifier
                  .fillMaxWidth()
                  .height(52.dp)
                  .clickable {
                    val idx = BankType.ALL_IN_ORDER.indexOf(selectedBank)
                    selectedBank = BankType.ALL_IN_ORDER[(idx + 1) % BankType.ALL_IN_ORDER.size]
                  }
                  .testTag("add_account_cycle_button")
              ) {
                Row(
                  modifier = Modifier.padding(horizontal = 14.dp),
                  verticalAlignment = Alignment.CenterVertically
                ) {
                  Text(
                    text = if (selectedBank == BankType.CASH_MANUAL) "Cash" else selectedBank.displayName,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = c.inkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                  )
                  Spacer(modifier = Modifier.width(8.dp))
                  Icon(
                    Icons.Rounded.AccountBalance,
                    contentDescription = "Switch account",
                    tint = c.inkSecondary,
                    modifier = Modifier.size(18.dp)
                  )
                }
              }
            }
          }

          // Quick bank pills enforcing 1. Indian Bank, 2. Canara Bank, 3. Cash
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            BankType.ALL_IN_ORDER.forEach { bank ->
              val active = selectedBank == bank
              Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (active) c.primarySoftTint else c.surfaceSubtle,
                border = BorderStroke(1.dp, if (active) c.primary else c.cardBorder),
                modifier = Modifier
                  .weight(1f)
                  .minimumInteractiveComponentSize()
                  .height(46.dp)
                  .clickable { selectedBank = bank }
              ) {
                Box(
                  contentAlignment = Alignment.Center,
                  modifier = Modifier.padding(horizontal = 6.dp)
                ) {
                  Text(
                    text = if (bank == BankType.CASH_MANUAL) "Cash" else bank.displayName,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                    color = if (active) c.primary else c.inkSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                  )
                }
              }
            }
          }

          // Note / Merchant field
          Column {
            Text("Note / Merchant", style = MaterialTheme.typography.labelMedium, color = c.inkSecondary)
            Spacer(modifier = Modifier.height(6.dp))
            OutlinedTextField(
              value = note,
              onValueChange = { note = it },
              placeholder = { Text("e.g., Lunch, Metro pass, Freelance") },
              singleLine = true,
              shape = RoundedCornerShape(14.dp),
              colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = c.inkPrimary,
                unfocusedTextColor = c.inkPrimary,
                focusedPlaceholderColor = c.inkMuted,
                unfocusedPlaceholderColor = c.inkMuted,
                unfocusedBorderColor = c.cardBorder,
                focusedBorderColor = c.primary,
                unfocusedContainerColor = c.surfaceSubtle,
                focusedContainerColor = c.cardSurface
              ),
              modifier = Modifier
                .fillMaxWidth()
                .testTag("add_note_input")
            )
          }

          // Attach receipt row using zero-permission Android Photo Picker
          Surface(
            shape = RoundedCornerShape(14.dp),
            color = c.surfaceSubtle,
            border = BorderStroke(1.dp, c.cardBorder),
            modifier = Modifier
              .fillMaxWidth()
              .clickable {
                photoPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
              }
              .testTag("add_attach_receipt")
          ) {
            Row(
              modifier = Modifier.padding(14.dp),
              verticalAlignment = Alignment.CenterVertically
            ) {
              if (receiptUri != null) {
                AsyncImage(
                  model = receiptUri,
                  contentDescription = "Receipt thumbnail",
                  contentScale = ContentScale.Crop,
                  modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(10.dp))
                )
              } else {
                Icon(
                  Icons.Rounded.Image,
                  contentDescription = null,
                  tint = c.inkSecondary,
                  modifier = Modifier.size(22.dp)
                )
              }
              Spacer(modifier = Modifier.width(12.dp))
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = if (receiptUri != null) "Receipt attached" else "Attach receipt",
                  style = MaterialTheme.typography.bodyMedium,
                  fontWeight = FontWeight.Medium,
                  color = c.inkPrimary
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                  text = "Optional — pick securely via Photo Picker",
                  style = MaterialTheme.typography.labelSmall,
                  color = c.inkMuted
                )
              }
            }
          }
        }

        val parsedPreview = MoneyUtils.parseRupeesToPaise(amountText)
        Button(
          onClick = {
            onSave(
              selectedBank,
              if (isIncome) TransactionType.CREDIT else TransactionType.DEBIT,
              amountText,
              selectedCategoryId,
              selectedDateMillis,
              note,
              receiptUri?.toString()
            )
          },
          shape = RoundedCornerShape(16.dp),
          colors = ButtonDefaults.buttonColors(
            containerColor = c.primary,
            contentColor = Color.White
          ),
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 14.dp)
            .height(54.dp)
            .testTag("add_save_button")
        ) {
          val actionName = if (isIncome) "Save Income" else "Save Expense"
          val suffix = parsedPreview?.let { "  •  ${MoneyUtils.formatRupees(it)}" }.orEmpty()
          Text(
            text = "$actionName$suffix",
            style = MaterialTheme.typography.titleMedium,
            color = Color.White,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
        }
      }
    }
  }
}
