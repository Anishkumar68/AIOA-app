package com.aioa.finance.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aioa.finance.R
import com.aioa.finance.ui.theme.AioaThemeTokens
import com.aioa.finance.ui.theme.TabularAmountStyle
import java.text.NumberFormat
import java.util.Locale

private val inrLocale = Locale.Builder().setLanguage("en").setRegion("IN").build()
private val currencyFormatters = ThreadLocal.withInitial {
  NumberFormat.getNumberInstance(inrLocale).apply {
    minimumFractionDigits = 2
    maximumFractionDigits = 2
  }
}

fun formatCurrency(amount: Double, currencyCode: String = "INR"): String {
  val symbol = when (currencyCode.uppercase()) {
    "INR" -> "₹"
    "USD" -> "$"
    "EUR" -> "€"
    "GBP" -> "£"
    else -> "$currencyCode "
  }
  val nf = currencyFormatters.get()!!
  val absFormatted = nf.format(kotlin.math.abs(amount))
  return if (amount < 0) "-$symbol$absFormatted" else "$symbol$absFormatted"
}

@Composable
fun AioaLogoMark(
  size: Dp = 32.dp,
  modifier: Modifier = Modifier,
) {
  Image(
    painter = painterResource(id = R.drawable.ic_aioa_logo),
    contentDescription = "AIOA",
    modifier = modifier.size(size),
  )
}

@Composable
fun SageHairlineRule(modifier: Modifier = Modifier) {
  val colors = AioaThemeTokens.colors
  HorizontalDivider(
    modifier = modifier.fillMaxWidth(),
    thickness = 1.dp,
    color = colors.sageRule,
  )
}

@Composable
fun AioaCard(
  modifier: Modifier = Modifier,
  onClick: (() -> Unit)? = null,
  content: @Composable ColumnScope.() -> Unit,
) {
  val colors = AioaThemeTokens.colors
  val baseModifier = modifier
    .fillMaxWidth()
    .clip(RoundedCornerShape(12.dp))
    .background(colors.surface)
    .border(BorderStroke(1.dp, colors.border), RoundedCornerShape(12.dp))
    .let { if (onClick != null) it.clickable(onClick = onClick) else it }
    .padding(16.dp)

  Column(modifier = baseModifier, content = content)
}

@Composable
fun SageSummaryCard(
  modifier: Modifier = Modifier,
  content: @Composable ColumnScope.() -> Unit,
) {
  val colors = AioaThemeTokens.colors
  Column(
    modifier = modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(12.dp))
      .background(colors.sageSurface)
      .border(BorderStroke(1.dp, colors.sageRule.copy(alpha = 0.65f)), RoundedCornerShape(12.dp))
      .padding(18.dp),
    content = content,
  )
}

@Composable
fun AioaPrimaryButton(
  label: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  enabled: Boolean = true,
) {
  val colors = AioaThemeTokens.colors
  Surface(
    modifier = modifier
      .clip(RoundedCornerShape(10.dp))
      .clickable(enabled = enabled, onClick = onClick),
    color = if (enabled) colors.ink else colors.border,
    contentColor = colors.onInk,
    shape = RoundedCornerShape(10.dp),
  ) {
    Box(
      modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
      contentAlignment = Alignment.Center,
    ) {
      Text(
        text = label,
        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

@Composable
fun AioaSecondaryButton(
  label: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  enabled: Boolean = true,
) {
  val colors = AioaThemeTokens.colors
  Surface(
    modifier = modifier
      .clip(RoundedCornerShape(10.dp))
      .clickable(enabled = enabled, onClick = onClick),
    color = colors.surface,
    contentColor = colors.ink,
    shape = RoundedCornerShape(10.dp),
    border = BorderStroke(1.dp, colors.border),
  ) {
    Box(
      modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
      contentAlignment = Alignment.Center,
    ) {
      Text(
        text = label,
        style = MaterialTheme.typography.labelMedium,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

@Composable
fun ThemeRadioSwitch(
  isDark: Boolean,
  onToggle: (Boolean) -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = AioaThemeTokens.colors
  Row(
    modifier = modifier
      .clip(RoundedCornerShape(999.dp))
      .background(colors.surfaceMuted)
      .border(1.dp, colors.border, RoundedCornerShape(999.dp))
      .padding(3.dp),
    horizontalArrangement = Arrangement.spacedBy(2.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    listOf("Light" to false, "Dark" to true).forEach { (label, targetDark) ->
      val selected = isDark == targetDark
      Box(
        modifier = Modifier
          .clip(RoundedCornerShape(999.dp))
          .background(if (selected) colors.ink else Color.Transparent)
          .clickable { onToggle(targetDark) }
          .padding(horizontal = 10.dp, vertical = 5.dp),
      ) {
        Text(
          text = label,
          style = MaterialTheme.typography.labelSmall.copy(
            color = if (selected) colors.onInk else colors.muted,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
          ),
        )
      }
    }
  }
}

data class NavTabItem(
  val key: String,
  val label: String,
  val icon: ImageVector,
)

@Composable
fun DotNavBar(
  items: List<NavTabItem>,
  selectedKey: String,
  onSelect: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = AioaThemeTokens.colors
  Box(
    modifier = modifier
      .fillMaxWidth()
      .windowInsetsPadding(WindowInsets.navigationBars)
      .padding(start = 16.dp, end = 16.dp, bottom = 10.dp),
  ) {
    Surface(
      modifier = Modifier.fillMaxWidth(),
      color = colors.surface,
      shape = RoundedCornerShape(16.dp),
      border = BorderStroke(1.dp, colors.border),
      shadowElevation = 2.dp,
    ) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 8.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        items.forEach { item ->
          val active = item.key == selectedKey
          Row(
            modifier = Modifier
              .clip(RoundedCornerShape(12.dp))
              .background(if (active) colors.ink else Color.Transparent)
              .clickable { onSelect(item.key) }
              .padding(horizontal = if (active) 14.dp else 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
          ) {
            Icon(
              imageVector = item.icon,
              contentDescription = item.label,
              tint = if (active) colors.sageSurface else colors.muted,
              modifier = Modifier.size(20.dp),
            )
            AnimatedVisibility(
              visible = active,
              enter = fadeIn() + expandHorizontally(),
              exit = fadeOut() + shrinkHorizontally(),
            ) {
              Row(verticalAlignment = Alignment.CenterVertically) {
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                  text = item.label,
                  style = MaterialTheme.typography.labelMedium.copy(
                    color = colors.onInk,
                    fontWeight = FontWeight.SemiBold,
                  ),
                  maxLines = 1,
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
fun InlineErrorBanner(message: String, modifier: Modifier = Modifier) {
  val colors = AioaThemeTokens.colors
  Box(
    modifier = modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(10.dp))
      .background(colors.expenseBg)
      .border(1.dp, colors.expense.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
      .padding(12.dp),
  ) {
    Text(
      text = message,
      style = MaterialTheme.typography.bodySmall.copy(color = colors.expense, fontWeight = FontWeight.Medium),
    )
  }
}

@Composable
fun TabularAmountText(
  amount: Double,
  modifier: Modifier = Modifier,
  color: Color? = null,
  fontSizeSp: Int = 15,
  fontWeight: FontWeight = FontWeight.SemiBold,
) {
  val colors = AioaThemeTokens.colors
  Text(
    text = formatCurrency(amount),
    modifier = modifier,
    style = TabularAmountStyle.copy(
      color = color ?: colors.ink,
      fontSize = fontSizeSp.sp,
      fontWeight = fontWeight,
    ),
    maxLines = 1,
    overflow = TextOverflow.Ellipsis,
  )
}
