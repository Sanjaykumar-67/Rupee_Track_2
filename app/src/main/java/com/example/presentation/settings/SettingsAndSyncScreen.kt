package com.example.presentation.settings

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Policy
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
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
import com.example.data.local.entity.ProcessingErrorLogEntity
import com.example.data.sms.LiveImportProgress
import com.example.domain.calculation.DateUtilsLocal
import com.example.domain.calculation.MoneyUtils
import com.example.domain.model.ImportStatus
import com.example.domain.model.SmsPermissionStatus
import com.example.domain.model.SyncTelemetrySummary
import com.example.domain.model.ThemeMode
import com.example.presentation.components.CleanCard
import com.example.ui.theme.AppColors

@Composable
fun SettingsAndSyncScreen(
  themeMode: ThemeMode,
  onSelectThemeMode: (ThemeMode) -> Unit,
  permissionStatus: SmsPermissionStatus,
  smsAutoSyncEnabled: Boolean,
  telemetry: SyncTelemetrySummary,
  liveProgress: LiveImportProgress,
  pendingAlertCount: Int,
  defaultDailyBudgetPaise: Long,
  errorLogs: List<ProcessingErrorLogEntity>,
  onRequestSmsPermission: () -> Unit,
  onOpenAppSettings: () -> Unit,
  onToggleAutoSync: (Boolean) -> Unit,
  onRescanSms: () -> Unit,
  onUpdateDailyBudget: (String) -> Unit,
  onOpenReviewQueue: () -> Unit,
  onOpenCategories: () -> Unit,
  onExportJson: (Uri) -> Unit,
  onExportCsv: (Uri) -> Unit,
  onClearErrorLogs: () -> Unit
) {
  val c = AppColors
  var showBudgetDialog by remember { mutableStateOf(false) }

  val jsonExportLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.CreateDocument("application/json")
  ) { uri -> if (uri != null) onExportJson(uri) }

  val csvExportLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.CreateDocument("text/csv")
  ) { uri -> if (uri != null) onExportCsv(uri) }

  if (showBudgetDialog) {
    var input by remember { mutableStateOf(MoneyUtils.paiseToInputString(defaultDailyBudgetPaise)) }
    AlertDialog(
      onDismissRequest = { showBudgetDialog = false },
      containerColor = c.cardSurface,
      titleContentColor = c.inkPrimary,
      textContentColor = c.inkSecondary,
      title = { Text("Default Daily Budget") },
      text = {
        OutlinedTextField(
          value = input,
          onValueChange = { input = it.filter { ch -> ch.isDigit() || ch == '.' } },
          label = { Text("Daily budget (₹)") },
          singleLine = true,
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
          modifier = Modifier.fillMaxWidth()
        )
      },
      confirmButton = {
        Button(
          onClick = {
            onUpdateDailyBudget(input)
            showBudgetDialog = false
          },
          colors = ButtonDefaults.buttonColors(containerColor = c.primary, contentColor = Color.White)
        ) { Text("Save") }
      },
      dismissButton = { TextButton(onClick = { showBudgetDialog = false }) { Text("Cancel") } }
    )
  }

  LazyColumn(
    modifier = Modifier
      .fillMaxSize()
      .background(c.background)
      .windowInsetsPadding(WindowInsets.statusBars)
      .testTag("settings_screen"),
    contentPadding = PaddingValues(top = 18.dp, bottom = 124.dp, start = 16.dp, end = 16.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp)
  ) {
    item(key = "header") {
      Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
          "Settings & Sync",
          style = MaterialTheme.typography.headlineLarge,
          color = c.inkPrimary,
          fontWeight = FontWeight.Bold
        )
        Text(
          "Rupee Track v1.2  •  Local-first finance tracker",
          style = MaterialTheme.typography.bodySmall,
          color = c.inkSecondary
        )
      }
    }

    // Appearance (System / Light / Dark) Card
    item(key = "appearance_card") {
      CleanCard {
        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                "Appearance",
                style = MaterialTheme.typography.titleMedium,
                color = c.inkPrimary,
                fontWeight = FontWeight.Bold
              )
              Spacer(modifier = Modifier.height(2.dp))
              Text(
                "Choose Light, Deep Indigo-Slate Dark, or follow system",
                style = MaterialTheme.typography.bodySmall,
                color = c.inkSecondary
              )
            }
          }

          Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            color = c.surfaceSubtle,
            border = BorderStroke(1.dp, c.cardBorder)
          ) {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
              horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
              ThemeMode.entries.forEach { mode ->
                val active = themeMode == mode
                val icon = when (mode) {
                  ThemeMode.SYSTEM -> Icons.Rounded.BrightnessAuto
                  ThemeMode.LIGHT -> Icons.Rounded.LightMode
                  ThemeMode.DARK -> Icons.Rounded.DarkMode
                }
                val tag = "theme_mode_${mode.name.lowercase()}"
                Surface(
                  shape = RoundedCornerShape(10.dp),
                  color = if (active) c.cardSurface else Color.Transparent,
                  shadowElevation = if (active && !c.isDark) 2.dp else 0.dp,
                  border = if (active) BorderStroke(1.dp, c.primaryBorderTint) else null,
                  modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .height(48.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { onSelectThemeMode(mode) }
                    .testTag(tag)
                ) {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier.padding(horizontal = 6.dp)
                  ) {
                    Icon(
                      imageVector = icon,
                      contentDescription = null,
                      tint = if (active) c.primary else c.inkSecondary,
                      modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                      text = mode.label,
                      style = MaterialTheme.typography.labelLarge,
                      color = if (active) c.primary else c.inkSecondary,
                      fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis
                    )
                  }
                }
              }
            }
          }
        }
      }
    }

    // Separate Permission Status Card (READ_SMS vs RECEIVE_SMS)
    item(key = "permissions_card") {
      CleanCard {
        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
          Text(
            "SMS Permission Status",
            style = MaterialTheme.typography.titleMedium,
            color = c.inkPrimary,
            fontWeight = FontWeight.Bold
          )
          PermissionRow("Historical Inbox (READ_SMS)", permissionStatus.canReadHistoricalSms)
          PermissionRow("Live Alerts (RECEIVE_SMS)", permissionStatus.canReceiveLiveSms)
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
          ) {
            if (!permissionStatus.isFullyGranted) {
              Button(
                onClick = onRequestSmsPermission,
                colors = ButtonDefaults.buttonColors(containerColor = c.primary, contentColor = Color.White),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                  .weight(1f)
                  .height(48.dp)
                  .testTag("settings_grant_sms_button")
              ) { Text("Request Access", maxLines = 1, overflow = TextOverflow.Ellipsis) }
            }
            OutlinedButton(
              onClick = onOpenAppSettings,
              border = BorderStroke(1.dp, c.cardBorder),
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .testTag("settings_open_android_settings")
            ) {
              Icon(Icons.Rounded.Settings, contentDescription = null, tint = c.inkPrimary, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text("App Settings", color = c.inkPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
          }
        }
      }
    }

    // Sync Control & Honest Telemetry
    item(key = "sync_telemetry_card") {
      CleanCard {
        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
          ) {
            Text(
              "Automatic SMS Processing",
              style = MaterialTheme.typography.titleMedium,
              color = c.inkPrimary,
              fontWeight = FontWeight.Bold,
              modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Switch(
              checked = smsAutoSyncEnabled,
              onCheckedChange = onToggleAutoSync,
              colors = SwitchDefaults.colors(
                checkedTrackColor = c.primary,
                checkedThumbColor = Color.White
              ),
              modifier = Modifier.testTag("settings_auto_sync_switch")
            )
          }

          val (badgeBg, badgeFg) = when (telemetry.overallStatus) {
            ImportStatus.COMPLETED -> c.incomeGreenBg to c.incomeGreen
            ImportStatus.FAILED -> c.expenseRedBg to c.expenseRed
            ImportStatus.RUNNING -> c.primarySoftTint to c.primary
            ImportStatus.PAUSED -> c.warningAmberBg to c.warningAmber
            ImportStatus.IDLE -> c.surfaceSubtle to c.inkSecondary
          }
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Text("Sync Status", style = MaterialTheme.typography.bodyMedium, color = c.inkSecondary)
            Surface(shape = RoundedCornerShape(999.dp), color = badgeBg) {
              Text(
                text = if (liveProgress.isRunning) "Syncing…" else telemetry.overallStatus.label,
                style = MaterialTheme.typography.labelMedium,
                color = badgeFg,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
              )
            }
          }

          if (liveProgress.isRunning) {
            LinearProgressIndicator(
              modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(999.dp)),
              color = c.primary,
              trackColor = c.primarySoftTint
            )
          }

          HorizontalDivider(color = c.divider)
          TelemetryRow(
            "Last successful import",
            telemetry.lastSuccessfulImportMillis?.let { DateUtilsLocal.formatDateTime(it) } ?: "Never"
          )
          if (telemetry.lastFailedImportMillis != null) {
            TelemetryRow("Last failed attempt", DateUtilsLocal.formatDateTime(telemetry.lastFailedImportMillis))
          }
          TelemetryRow("Messages scanned", telemetry.scannedCount.toString())
          TelemetryRow("Indian Bank detected", telemetry.indianDetectedCount.toString())
          TelemetryRow("Canara Bank detected", telemetry.canaraDetectedCount.toString())
          TelemetryRow(
            "Imported (Dr / Cr / Ref)",
            "${telemetry.debitImportedCount} / ${telemetry.creditImportedCount} / ${telemetry.refundImportedCount}"
          )
          TelemetryRow("Duplicates skipped", telemetry.duplicateSkippedCount.toString())
          TelemetryRow("OTPs / promo ignored", telemetry.ignoredCount.toString())
          TelemetryRow("Queued for review", telemetry.reviewQueuedCount.toString())
          TelemetryRow("Import errors", telemetry.failedCount.toString())

          Spacer(modifier = Modifier.height(2.dp))
          Button(
            onClick = onRescanSms,
            enabled = !liveProgress.isRunning && permissionStatus.canReadHistoricalSms,
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = c.primary, contentColor = Color.White),
            modifier = Modifier
              .fillMaxWidth()
              .height(50.dp)
              .testTag("settings_rescan_sms_button")
          ) {
            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Re-scan SMS Inbox", maxLines = 1, overflow = TextOverflow.Ellipsis)
          }
        }
      }
    }

    // Shortcuts: Review Queue, Daily Budget, Categories
    item(key = "shortcuts_card") {
      CleanCard {
        Column {
          SettingLinkRow(
            title = "Unrecognised Bank Alerts",
            subtitle = if (pendingAlertCount > 0) "$pendingAlertCount alert(s) waiting for confirmation" else "All clear",
            trailing = if (pendingAlertCount > 0) "$pendingAlertCount" else "Open",
            highlight = pendingAlertCount > 0,
            onClick = onOpenReviewQueue
          )
          HorizontalDivider(color = c.divider, modifier = Modifier.padding(horizontal = 18.dp))
          SettingLinkRow(
            title = "Default Daily Budget",
            subtitle = "Applies to today & future days; past preserved",
            trailing = MoneyUtils.formatRupees(defaultDailyBudgetPaise),
            onClick = { showBudgetDialog = true }
          )
          HorizontalDivider(color = c.divider, modifier = Modifier.padding(horizontal = 18.dp))
          SettingLinkRow(
            title = "Categories & Goals",
            subtitle = "Browse categories and monthly limits",
            trailing = "Manage",
            onClick = onOpenCategories
          )
        }
      }
    }

    // Local Backup / Export (Zero-permission SAF)
    item(key = "backup_card") {
      CleanCard {
        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Rounded.Backup, contentDescription = null, tint = c.primary, modifier = Modifier.size(20.dp))
            Text(
              "Local Backup & Export",
              style = MaterialTheme.typography.titleMedium,
              color = c.inkPrimary,
              fontWeight = FontWeight.Bold
            )
          }
          Text(
            text = "Exports your saved transactions, categories, references, and daily budgets (never OTPs or raw SMS bodies) to a file you choose on your device.",
            style = MaterialTheme.typography.bodySmall,
            color = c.inkSecondary
          )
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
          ) {
            OutlinedButton(
              onClick = { jsonExportLauncher.launch("rupee_track_backup.json") },
              border = BorderStroke(1.dp, c.cardBorder),
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .testTag("export_json_button")
            ) { Text("Export JSON", color = c.inkPrimary, maxLines = 1) }
            OutlinedButton(
              onClick = { csvExportLauncher.launch("rupee_track_transactions.csv") },
              border = BorderStroke(1.dp, c.cardBorder),
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .testTag("export_csv_button")
            ) { Text("Export CSV", color = c.inkPrimary, maxLines = 1) }
          }
        }
      }
    }

    // Privacy & Google Play SMS Policy disclosure
    item(key = "privacy_card") {
      CleanCard {
        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Rounded.Policy, contentDescription = null, tint = c.primary, modifier = Modifier.size(20.dp))
            Text(
              "Privacy & Play Policy Notice",
              style = MaterialTheme.typography.titleSmall,
              color = c.inkPrimary,
              fontWeight = FontWeight.Bold
            )
          }
          Text(
            text = "All bank SMS classification and parsing runs strictly on this device. No SMS contents, account digits, or financial records are uploaded. Sender IDs (INDBNK / CANBNK) are classification clues only—not cryptographic proof—and CANRWD reward senders are isolated from account transactions. For Google Play distribution, READ_SMS and RECEIVE_SMS are restricted permissions requiring formal policy review and approval.",
            style = MaterialTheme.typography.bodySmall,
            color = c.inkSecondary
          )
        }
      }
    }

    // Redacted Processing Error Log
    item(key = "error_log_header") {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Text(
          "Processing Log (Redacted)",
          style = MaterialTheme.typography.titleMedium,
          color = c.inkPrimary,
          fontWeight = FontWeight.Bold,
          modifier = Modifier.weight(1f)
        )
        if (errorLogs.isNotEmpty()) {
          TextButton(onClick = onClearErrorLogs) { Text("Clear", color = c.inkSecondary) }
        }
      }
    }

    if (errorLogs.isEmpty()) {
      item(key = "error_log_empty") {
        CleanCard(cornerRadius = 16.dp) {
          Text(
            text = "No processing errors logged.",
            style = MaterialTheme.typography.bodySmall,
            color = c.inkMuted,
            modifier = Modifier.padding(16.dp)
          )
        }
      }
    } else {
      items(errorLogs.take(15), key = { "err_${it.id}" }) { log ->
        CleanCard(cornerRadius = 14.dp) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(14.dp),
            verticalAlignment = Alignment.Top
          ) {
            Icon(
              Icons.Rounded.ErrorOutline,
              contentDescription = null,
              tint = c.expenseRed,
              modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
              Text(
                text = "${log.bankType?.displayName ?: "System"}  •  ${log.stage}",
                style = MaterialTheme.typography.labelMedium,
                color = c.inkPrimary,
                fontWeight = FontWeight.SemiBold
              )
              Text(log.safeErrorMessage, style = MaterialTheme.typography.bodySmall, color = c.inkSecondary)
              Text(
                DateUtilsLocal.formatDateTime(log.occurredAtMillis),
                style = MaterialTheme.typography.labelSmall,
                color = c.inkMuted
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun PermissionRow(label: String, granted: Boolean) {
  val c = AppColors
  Row(
    modifier = Modifier.fillMaxWidth(),
    verticalAlignment = Alignment.CenterVertically
  ) {
    Text(
      label,
      style = MaterialTheme.typography.bodyMedium,
      color = c.inkSecondary,
      modifier = Modifier.weight(1f)
    )
    Spacer(modifier = Modifier.width(12.dp))
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
      Icon(
        imageVector = if (granted) Icons.Rounded.CheckCircle else Icons.Rounded.WarningAmber,
        contentDescription = null,
        tint = if (granted) c.incomeGreen else c.warningAmber,
        modifier = Modifier.size(16.dp)
      )
      Text(
        text = if (granted) "Granted" else "Not granted",
        style = MaterialTheme.typography.labelMedium,
        color = if (granted) c.incomeGreen else c.warningAmber,
        fontWeight = FontWeight.SemiBold,
        maxLines = 1
      )
    }
  }
}

@Composable
private fun TelemetryRow(label: String, value: String) {
  val c = AppColors
  Row(
    modifier = Modifier.fillMaxWidth(),
    verticalAlignment = Alignment.CenterVertically
  ) {
    Text(
      label,
      style = MaterialTheme.typography.bodySmall,
      color = c.inkSecondary,
      modifier = Modifier.weight(0.58f)
    )
    Spacer(modifier = Modifier.width(12.dp))
    Text(
      value,
      style = MaterialTheme.typography.labelMedium,
      color = c.inkPrimary,
      fontWeight = FontWeight.SemiBold,
      textAlign = TextAlign.End,
      maxLines = 2,
      overflow = TextOverflow.Ellipsis,
      modifier = Modifier.weight(0.42f)
    )
  }
}

@Composable
private fun SettingLinkRow(
  title: String,
  subtitle: String,
  trailing: String,
  highlight: Boolean = false,
  onClick: () -> Unit
) {
  val c = AppColors
  Surface(
    onClick = onClick,
    color = Color.Transparent,
    modifier = Modifier.fillMaxWidth()
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 18.dp, vertical = 16.dp),
      verticalAlignment = Alignment.CenterVertically
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Text(
          title,
          style = MaterialTheme.typography.titleSmall,
          color = c.inkPrimary,
          fontWeight = FontWeight.SemiBold
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
          subtitle,
          style = MaterialTheme.typography.labelSmall,
          color = c.inkMuted
        )
      }
      Spacer(modifier = Modifier.width(12.dp))
      Text(
        text = trailing,
        style = MaterialTheme.typography.labelLarge,
        color = if (highlight) c.warningAmber else c.primary,
        fontWeight = FontWeight.Bold,
        maxLines = 1
      )
    }
  }
}
