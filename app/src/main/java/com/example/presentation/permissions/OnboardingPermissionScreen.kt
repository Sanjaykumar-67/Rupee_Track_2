package com.example.presentation.permissions

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.presentation.components.CleanCard
import com.example.presentation.components.IndigoHeroContainer
import com.example.ui.theme.AppBackground
import com.example.ui.theme.IncomeGreen
import com.example.ui.theme.IndigoPrimary
import com.example.ui.theme.IndigoSoftTint
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary

/**
 * Prominent upfront SMS permission disclosure shown before triggering Android runtime permissions.
 */
@Composable
fun OnboardingPermissionScreen(
  onEnableSmsSync: () -> Unit,
  onSkipToManual: () -> Unit
) {
  Column(
    modifier = Modifier
      .fillMaxSize()
      .background(AppBackground)
  ) {
    IndigoHeroContainer(
      modifier = Modifier
        .windowInsetsPadding(WindowInsets.statusBars)
        .padding(top = 24.dp, bottom = 36.dp, start = 24.dp, end = 24.dp)
    ) {
      Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
      ) {
        Box(
          modifier = Modifier
            .size(84.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(Color.White)
            .padding(8.dp),
          contentAlignment = Alignment.Center
        ) {
          Image(
            painter = painterResource(R.drawable.rt_logo_foreground),
            contentDescription = "Rupee Track logo",
            modifier = Modifier.fillMaxSize()
          )
        }
        Spacer(modifier = Modifier.height(18.dp))
        Text(
          text = "Welcome to Rupee Track",
          style = MaterialTheme.typography.headlineLarge,
          color = Color.White,
          textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
          text = "Private, automatic expense tracking for Indian Bank & Canara Bank",
          style = MaterialTheme.typography.bodyLarge,
          color = Color.White.copy(alpha = 0.88f),
          textAlign = TextAlign.Center
        )
      }
    }

    Column(
      modifier = Modifier
        .weight(1f)
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 20.dp, vertical = 20.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
      Text(
        text = "Why SMS access is requested",
        style = MaterialTheme.typography.titleMedium,
        color = InkPrimary,
        fontWeight = FontWeight.Bold
      )
      DisclosureItemCard(
        icon = Icons.Rounded.AccountBalance,
        tint = IndigoPrimary,
        title = "Only supported bank alerts",
        body = "We inspect sender headers for Indian Bank (INDBNK) and Canara Bank (CANBNK) to extract debits, credits, refunds, references, and last reported balances."
      )
      DisclosureItemCard(
        icon = Icons.Rounded.Block,
        tint = IncomeGreen,
        title = "OTPs & personal chats ignored",
        body = "Personal messages, OTPs, and promotional offers are filtered out and never saved or displayed as transactions."
      )
      DisclosureItemCard(
        icon = Icons.Rounded.Lock,
        tint = IndigoPrimary,
        title = "100% local on your phone",
        body = "Financial records stay inside your device database. Nothing is uploaded to any external server."
      )
      DisclosureItemCard(
        icon = Icons.Rounded.Sync,
        tint = IncomeGreen,
        title = "Historical + live tracking",
        body = "READ_SMS imports past bank alerts with resumable checkpoints; RECEIVE_SMS catches new alerts automatically. You can still use manual tracking if you decline."
      )
    }

    Column(
      modifier = Modifier
        .fillMaxWidth()
        .windowInsetsPadding(WindowInsets.navigationBars)
        .padding(horizontal = 20.dp, vertical = 14.dp),
      horizontalAlignment = Alignment.CenterHorizontally
    ) {
      Button(
        onClick = onEnableSmsSync,
        modifier = Modifier
          .fillMaxWidth()
          .height(54.dp)
          .testTag("onboarding_enable_sms_button"),
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(containerColor = IndigoPrimary)
      ) {
        Text(
          text = "Enable SMS Synchronization",
          style = MaterialTheme.typography.titleMedium,
          color = Color.White,
          fontWeight = FontWeight.SemiBold
        )
      }
      Spacer(modifier = Modifier.height(6.dp))
      TextButton(
        onClick = onSkipToManual,
        modifier = Modifier
          .height(48.dp)
          .testTag("onboarding_skip_button")
      ) {
        Text(
          text = "Continue Manually (No SMS Access)",
          style = MaterialTheme.typography.labelLarge,
          color = InkSecondary
        )
      }
    }
  }
}

@Composable
private fun DisclosureItemCard(
  icon: ImageVector,
  tint: Color,
  title: String,
  body: String
) {
  CleanCard(cornerRadius = 18.dp) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(14.dp),
      verticalAlignment = Alignment.Top
    ) {
      Box(
        modifier = Modifier
          .size(40.dp)
          .clip(CircleShape)
          .background(if (tint == IncomeGreen) tint.copy(alpha = 0.14f) else IndigoSoftTint),
        contentAlignment = Alignment.Center
      ) {
        Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
      }
      Spacer(modifier = Modifier.width(12.dp))
      Column(modifier = Modifier.weight(1f)) {
        Text(text = title, style = MaterialTheme.typography.titleSmall, color = InkPrimary, fontWeight = FontWeight.SemiBold)
        Spacer(modifier = Modifier.height(3.dp))
        Text(text = body, style = MaterialTheme.typography.bodyMedium, color = InkSecondary)
      }
    }
  }
}
