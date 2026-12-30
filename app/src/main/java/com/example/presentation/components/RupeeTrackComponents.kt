package com.example.presentation.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.DirectionsBus
import androidx.compose.material.icons.rounded.Fastfood
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LocalHospital
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Wallet
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.entity.TransactionWithDetails
import com.example.domain.calculation.DateUtilsLocal
import com.example.domain.calculation.MoneyUtils
import com.example.domain.model.BankType
import com.example.domain.model.TransactionType
import com.example.ui.theme.CanaraBankCyan
import com.example.ui.theme.CanaraBankGold
import com.example.ui.theme.CanaraBankSoft
import com.example.ui.theme.CardBorder
import com.example.ui.theme.CardSurface
import com.example.ui.theme.ExpenseRed
import com.example.ui.theme.IncomeGreen
import com.example.ui.theme.IndianBankBlue
import com.example.ui.theme.IndianBankSoft
import com.example.ui.theme.IndigoHeroBloom
import com.example.ui.theme.IndigoHeroEnd
import com.example.ui.theme.IndigoHeroMid
import com.example.ui.theme.IndigoHeroStart
import com.example.ui.theme.IndigoPrimary
import com.example.ui.theme.IndigoSoftTint
import com.example.ui.theme.InkMuted
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.SurfaceSubtle
import com.example.ui.theme.parseHexColor

@Composable
fun IndigoHeroContainer(
  modifier: Modifier = Modifier,
  content: @Composable BoxScope.() -> Unit
) {
  Box(
    modifier = modifier
      .fillMaxWidth()
      .drawBehind {
        drawRect(
          brush = Brush.linearGradient(
            colors = listOf(IndigoHeroStart, IndigoHeroMid, IndigoHeroEnd),
            start = Offset(0f, 0f),
            end = Offset(size.width, size.height)
          )
        )
        drawCircle(
          brush = Brush.radialGradient(
            colors = listOf(IndigoHeroBloom.copy(alpha = 0.42f), Color.Transparent),
            center = Offset(size.width * 0.85f, size.height * 0.12f),
            radius = size.width * 0.55f
          ),
          radius = size.width * 0.55f,
          center = Offset(size.width * 0.85f, size.height * 0.12f)
        )
        drawCircle(
          brush = Brush.radialGradient(
            colors = listOf(Color(0xFF4C50D9).copy(alpha = 0.35f), Color.Transparent),
            center = Offset(size.width * 0.12f, size.height * 0.85f),
            radius = size.width * 0.5f
          ),
          radius = size.width * 0.5f,
          center = Offset(size.width * 0.12f, size.height * 0.85f)
        )
      },
    content = content
  )
}

@Composable
fun CleanCard(
  modifier: Modifier = Modifier,
  cornerRadius: Dp = 22.dp,
  onClick: (() -> Unit)? = null,
  content: @Composable () -> Unit
) {
  val shape = RoundedCornerShape(cornerRadius)
  Surface(
    modifier = modifier
      .shadow(
        elevation = 4.dp,
        shape = shape,
        ambientColor = Color(0x14171928),
        spotColor = Color(0x14171928)
      )
      .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
    shape = shape,
    color = CardSurface,
    border = BorderStroke(1.dp, CardBorder),
    content = content
  )
}

fun categoryIconFor(iconKey: String): ImageVector = when (iconKey.lowercase()) {
  "food" -> Icons.Rounded.Fastfood
  "transport" -> Icons.Rounded.DirectionsBus
  "shopping" -> Icons.Rounded.ShoppingBag
  "education" -> Icons.Rounded.School
  "health" -> Icons.Rounded.LocalHospital
  "bills" -> Icons.Rounded.ReceiptLong
  "fun", "entertainment" -> Icons.Rounded.Movie
  "salary" -> Icons.Rounded.Payments
  "refund" -> Icons.Rounded.Replay
  "transfer" -> Icons.Rounded.SwapHoriz
  "uncategorized" -> Icons.Rounded.Category
  else -> Icons.Rounded.AccountBalanceWallet
}

@Composable
fun CategoryIconTile(
  iconKey: String,
  colorHex: String,
  size: Dp = 42.dp,
  modifier: Modifier = Modifier
) {
  val tint = parseHexColor(colorHex)
  Box(
    modifier = modifier
      .size(size)
      .clip(RoundedCornerShape(14.dp))
      .background(tint.copy(alpha = 0.14f)),
    contentAlignment = Alignment.Center
  ) {
    Icon(
      imageVector = categoryIconFor(iconKey),
      contentDescription = null,
      tint = tint,
      modifier = Modifier.size(size * 0.52f)
    )
  }
}

@Composable
fun BankIdentityBadge(
  bankType: BankType,
  compact: Boolean = false,
  modifier: Modifier = Modifier
) {
  val bg = when (bankType) {
    BankType.INDIAN_BANK -> IndianBankSoft
    BankType.CANARA_BANK -> CanaraBankSoft
    BankType.CASH_MANUAL -> SurfaceSubtle
  }
  val fg = when (bankType) {
    BankType.INDIAN_BANK -> IndianBankBlue
    BankType.CANARA_BANK -> CanaraBankCyan
    BankType.CASH_MANUAL -> InkSecondary
  }
  Row(
    modifier = modifier
      .clip(RoundedCornerShape(999.dp))
      .background(bg)
      .padding(horizontal = if (compact) 7.dp else 9.dp, vertical = if (compact) 2.dp else 4.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(4.dp)
  ) {
    if (bankType == BankType.CANARA_BANK) {
      Box(
        modifier = Modifier
          .size(6.dp)
          .clip(CircleShape)
          .background(CanaraBankGold)
      )
    } else if (bankType == BankType.INDIAN_BANK) {
      Box(
        modifier = Modifier
          .size(6.dp)
          .clip(CircleShape)
          .background(IndianBankBlue)
      )
    }
    Text(
      text = if (compact) bankType.shortCode else bankType.displayName,
      color = fg,
      fontSize = if (compact) 10.sp else 11.sp,
      fontWeight = FontWeight.SemiBold,
      maxLines = 1
    )
  }
}

@Composable
fun BankCircleEmblem(bankType: BankType, size: Dp = 36.dp) {
  val (bg, fg) = when (bankType) {
    BankType.INDIAN_BANK -> IndianBankSoft to IndianBankBlue
    BankType.CANARA_BANK -> CanaraBankSoft to CanaraBankCyan
    BankType.CASH_MANUAL -> SurfaceSubtle to InkSecondary
  }
  Box(
    modifier = Modifier
      .size(size)
      .clip(CircleShape)
      .background(bg),
    contentAlignment = Alignment.Center
  ) {
    if (bankType == BankType.CANARA_BANK) {
      Box(
        modifier = Modifier
          .size(size)
          .border(2.dp, CanaraBankGold.copy(alpha = 0.7f), CircleShape)
      )
    }
    Icon(
      imageVector = if (bankType == BankType.CASH_MANUAL) Icons.Rounded.Wallet else Icons.Rounded.AccountBalance,
      contentDescription = bankType.displayName,
      tint = fg,
      modifier = Modifier.size(size * 0.5f)
    )
  }
}

@Composable
fun TransactionRowItem(
  item: TransactionWithDetails,
  onClick: () -> Unit,
  modifier: Modifier = Modifier
) {
  val tx = item.transaction
  val cat = item.category
  val amountColor = when (tx.transactionType) {
    TransactionType.DEBIT -> ExpenseRed
    TransactionType.CREDIT, TransactionType.REFUND -> IncomeGreen
    else -> InkPrimary
  }
  Row(
    modifier = modifier
      .fillMaxWidth()
      .clickable(onClick = onClick)
      .padding(horizontal = 16.dp, vertical = 12.dp)
      .testTag("tx_row_${tx.id}"),
    verticalAlignment = Alignment.CenterVertically
  ) {
    CategoryIconTile(
      iconKey = cat?.iconKey ?: "other",
      colorHex = cat?.colorHex ?: "#7A8095",
      size = 42.dp
    )
    Spacer(modifier = Modifier.width(12.dp))
    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = tx.senderOrRecipient.ifBlank { tx.description },
        style = MaterialTheme.typography.titleSmall,
        color = InkPrimary,
        fontWeight = FontWeight.SemiBold,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
      )
      Spacer(modifier = Modifier.height(3.dp))
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
      ) {
        BankIdentityBadge(bankType = tx.bankType, compact = true)
        Text(
          text = cat?.name ?: "Uncategorized",
          style = MaterialTheme.typography.bodySmall,
          color = InkSecondary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
        Text(
          text = "• ${DateUtilsLocal.formatShortDate(tx.transactionDateMillis)}",
          style = MaterialTheme.typography.bodySmall,
          color = InkMuted,
          maxLines = 1
        )
      }
      if (!tx.transactionReference.isNullOrBlank()) {
        Spacer(modifier = Modifier.height(2.dp))
        Text(
          text = "Ref: ${tx.transactionReference}",
          style = MaterialTheme.typography.labelSmall,
          color = InkMuted,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
      }
    }
    Spacer(modifier = Modifier.width(8.dp))
    Column(horizontalAlignment = Alignment.End) {
      Text(
        text = MoneyUtils.formatSignedRupees(tx.amountPaise, tx.transactionType),
        style = MaterialTheme.typography.titleSmall,
        color = amountColor,
        fontWeight = FontWeight.Bold
      )
      Spacer(modifier = Modifier.height(2.dp))
      Text(
        text = when (tx.transactionType) {
          TransactionType.REFUND -> "Refund"
          else -> DateUtilsLocal.formatTime(tx.transactionDateMillis)
        },
        style = MaterialTheme.typography.labelSmall,
        color = if (tx.transactionType == TransactionType.REFUND) IncomeGreen else InkMuted
      )
    }
  }
}

enum class BottomNavTab(val route: String, val label: String, val icon: ImageVector, val testTag: String) {
  HOME("home", "Home", Icons.Rounded.Home, "nav_home"),
  INSIGHT("insight", "Insight", Icons.Rounded.AutoGraph, "nav_insight"),
  BUDGET("budget", "Budget", Icons.Rounded.Assessment, "nav_budget"),
  SETTINGS("settings", "Settings", Icons.Rounded.Settings, "nav_settings")
}

@Composable
fun FloatingBottomNavigationBar(
  currentRoute: String?,
  onNavigateTab: (BottomNavTab) -> Unit,
  onAddClick: () -> Unit,
  modifier: Modifier = Modifier
) {
  Box(
    modifier = modifier
      .fillMaxWidth()
      .background(Color.Transparent)
      .windowInsetsPadding(WindowInsets.navigationBars)
      .padding(horizontal = 12.dp, vertical = 6.dp),
    contentAlignment = Alignment.BottomCenter
  ) {
    Surface(
      modifier = Modifier
        .fillMaxWidth()
        .height(64.dp)
        .shadow(
          elevation = 14.dp,
          shape = RoundedCornerShape(24.dp),
          ambientColor = Color(0x1F171928),
          spotColor = Color(0x1F171928)
        ),
      shape = RoundedCornerShape(24.dp),
      color = CardSurface,
      border = BorderStroke(1.dp, CardBorder)
    ) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 6.dp),
        horizontalArrangement = Arrangement.SpaceAround,
        verticalAlignment = Alignment.CenterVertically
      ) {
        BottomNavItem(
          tab = BottomNavTab.HOME,
          selected = currentRoute == BottomNavTab.HOME.route,
          onClick = { onNavigateTab(BottomNavTab.HOME) },
          modifier = Modifier.weight(1f)
        )
        BottomNavItem(
          tab = BottomNavTab.INSIGHT,
          selected = currentRoute == BottomNavTab.INSIGHT.route,
          onClick = { onNavigateTab(BottomNavTab.INSIGHT) },
          modifier = Modifier.weight(1f)
        )
        // Center slot reserved for elevated circular + button
        Spacer(modifier = Modifier.width(64.dp))
        BottomNavItem(
          tab = BottomNavTab.BUDGET,
          selected = currentRoute == BottomNavTab.BUDGET.route,
          onClick = { onNavigateTab(BottomNavTab.BUDGET) },
          modifier = Modifier.weight(1f)
        )
        BottomNavItem(
          tab = BottomNavTab.SETTINGS,
          selected = currentRoute == BottomNavTab.SETTINGS.route,
          onClick = { onNavigateTab(BottomNavTab.SETTINGS) },
          modifier = Modifier.weight(1f)
        )
      }
    }

    // Prominent circular Indigo + action matching approved reference
    Box(
      modifier = Modifier
        .offset(y = (-22).dp)
        .minimumInteractiveComponentSize()
        .size(56.dp)
        .shadow(
          elevation = 10.dp,
          shape = CircleShape,
          ambientColor = IndigoPrimary.copy(alpha = 0.45f),
          spotColor = IndigoPrimary.copy(alpha = 0.45f)
        )
        .clip(CircleShape)
        .background(
          Brush.linearGradient(listOf(IndigoHeroStart, IndigoHeroEnd))
        )
        .border(3.dp, CardSurface, CircleShape)
        .clickable(onClick = onAddClick)
        .testTag("nav_add_button"),
      contentAlignment = Alignment.Center
    ) {
      Icon(
        imageVector = Icons.Rounded.Add,
        contentDescription = "Add transaction",
        tint = Color.White,
        modifier = Modifier.size(28.dp)
      )
    }
  }
}

@Composable
private fun BottomNavItem(
  tab: BottomNavTab,
  selected: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier
) {
  val tint = if (selected) IndigoPrimary else InkMuted
  Column(
    modifier = modifier
      .height(52.dp)
      .clip(RoundedCornerShape(14.dp))
      .clickable(onClick = onClick)
      .testTag(tab.testTag),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.Center
  ) {
    Box(
      modifier = Modifier
        .clip(RoundedCornerShape(10.dp))
        .background(if (selected) IndigoSoftTint else Color.Transparent)
        .padding(horizontal = 10.dp, vertical = 3.dp)
    ) {
      Icon(
        imageVector = tab.icon,
        contentDescription = tab.label,
        tint = tint,
        modifier = Modifier.size(21.dp)
      )
    }
    Spacer(modifier = Modifier.height(2.dp))
    Text(
      text = tab.label,
      fontSize = 11.sp,
      fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
      color = tint,
      maxLines = 1
    )
  }
}

@Composable
fun EmptyStatePanel(
  icon: ImageVector,
  title: String,
  subtitle: String,
  actionLabel: String? = null,
  onAction: (() -> Unit)? = null,
  modifier: Modifier = Modifier
) {
  Column(
    modifier = modifier
      .fillMaxWidth()
      .padding(horizontal = 24.dp, vertical = 28.dp),
    horizontalAlignment = Alignment.CenterHorizontally
  ) {
    Box(
      modifier = Modifier
        .size(56.dp)
        .clip(CircleShape)
        .background(IndigoSoftTint),
      contentAlignment = Alignment.Center
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = IndigoPrimary,
        modifier = Modifier.size(26.dp)
      )
    }
    Spacer(modifier = Modifier.height(12.dp))
    Text(
      text = title,
      style = MaterialTheme.typography.titleMedium,
      color = InkPrimary,
      fontWeight = FontWeight.SemiBold
    )
    Spacer(modifier = Modifier.height(4.dp))
    Text(
      text = subtitle,
      style = MaterialTheme.typography.bodyMedium,
      color = InkSecondary
    )
    if (actionLabel != null && onAction != null) {
      Spacer(modifier = Modifier.height(14.dp))
      Surface(
        shape = RoundedCornerShape(12.dp),
        color = IndigoPrimary,
        modifier = Modifier
          .clip(RoundedCornerShape(12.dp))
          .clickable(onClick = onAction)
          .testTag("empty_state_action")
      ) {
        Text(
          text = actionLabel,
          style = MaterialTheme.typography.labelLarge,
          color = Color.White,
          modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp)
        )
      }
    }
  }
}
