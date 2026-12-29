package com.aioa.finance.ui.icons

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.aioa.finance.R
import com.aioa.finance.ui.theme.AioaThemeTokens

/**
 * Cashiro-style BankIconMapper:
 * - Parsers / data models store only `iconName: String`, never hardcoded drawables.
 * - `getDrawable(iconName)` resolves `iconName` to a vector drawable via a `when` expression.
 */
object BankIconMapper {

  fun resolveIconName(bankOrAccountName: String, accountType: String = "bank"): String {
    val norm = bankOrAccountName.trim().lowercase()
    return when {
      norm.contains("state bank") || norm.contains("sbi") -> "bank_sbi"
      norm.contains("hdfc") -> "bank_hdfc"
      norm.contains("icici") -> "bank_icici"
      norm.contains("kotak") -> "bank_kotak"
      norm.contains("axis") -> "bank_axis"
      norm.contains("punjab national") || norm.contains("pnb") -> "bank_pnb"
      norm.contains("baroda") || norm.contains("bob") -> "bank_bob"
      norm.contains("idfc") -> "bank_idfc"
      norm.contains("yes bank") || norm == "yes" -> "bank_yes"
      norm.contains("paytm") -> "bank_paytm"
      accountType.lowercase() == "cash" || norm.contains("cash") -> "wallet_cash"
      else -> "bank_generic"
    }
  }

  fun shortBankName(bankOrAccountName: String): String {
    val norm = bankOrAccountName.trim().lowercase()
    return when {
      norm.contains("state bank") || norm.contains("sbi") -> "SBI"
      norm.contains("hdfc") -> "HDFC"
      norm.contains("icici") -> "ICICI"
      norm.contains("kotak") -> "KOTAK"
      norm.contains("axis") -> "AXIS"
      norm.contains("punjab national") || norm.contains("pnb") -> "PNB"
      norm.contains("baroda") || norm.contains("bob") -> "BOB"
      norm.contains("canara") -> "CANARA"
      norm.contains("union bank") -> "UNION"
      norm.contains("indusind") -> "INDUS"
      norm.contains("idfc") -> "IDFC"
      norm.contains("yes bank") || norm == "yes" -> "YES"
      norm.contains("federal") -> "FED"
      norm.contains("rbl") -> "RBL"
      norm.contains("paytm") -> "PAYTM"
      norm.contains("au small") || norm.contains("au bank") -> "AU"
      else -> bankOrAccountName.trim()
    }
  }

  @DrawableRes
  fun getDrawable(iconName: String): Int = when (iconName) {
    "bank_sbi" -> R.drawable.ic_bank_sbi
    "bank_hdfc" -> R.drawable.ic_bank_hdfc
    "bank_icici" -> R.drawable.ic_bank_icici
    "bank_kotak" -> R.drawable.ic_bank_kotak
    "bank_axis" -> R.drawable.ic_bank_axis
    "bank_pnb" -> R.drawable.ic_bank_pnb
    "bank_bob" -> R.drawable.ic_bank_bob
    "bank_idfc" -> R.drawable.ic_bank_idfc
    "bank_yes" -> R.drawable.ic_bank_yes
    "bank_paytm" -> R.drawable.ic_bank_paytm
    "wallet_cash" -> R.drawable.ic_brand_rupee
    else -> R.drawable.ic_bank_generic
  }
}

/**
 * Cashiro-style BrandIconMapper:
 * - Resolves merchant / UPI / brand `iconName` strings via a `when` expression to vector drawables.
 */
object BrandIconMapper {

  fun resolveIconName(note: String?, categoryName: String? = null): String {
    val text = "${note.orEmpty()} ${categoryName.orEmpty()}".trim().lowercase()
    return when {
      text.contains("swiggy") -> "brand_swiggy"
      text.contains("zomato") -> "brand_zomato"
      text.contains("amazon") -> "brand_amazon"
      text.contains("flipkart") -> "brand_flipkart"
      text.contains("uber") || text.contains("ola") || text.contains("rapido") -> "brand_uber"
      text.contains("jio") || text.contains("airtel") -> "brand_jio"
      text.contains("netflix") || text.contains("hotstar") || text.contains("spotify") -> "brand_netflix"
      text.contains("gpay") || text.contains("google pay") || text.contains("phonepe") || text.contains("upi") || text.contains("paytm") -> "brand_upi"
      else -> "brand_rupee"
    }
  }

  @DrawableRes
  fun getDrawable(iconName: String): Int = when (iconName) {
    "brand_swiggy" -> R.drawable.ic_brand_swiggy
    "brand_zomato" -> R.drawable.ic_brand_zomato
    "brand_amazon" -> R.drawable.ic_brand_amazon
    "brand_flipkart" -> R.drawable.ic_brand_flipkart
    "brand_uber" -> R.drawable.ic_brand_uber
    "brand_jio" -> R.drawable.ic_brand_jio
    "brand_netflix" -> R.drawable.ic_brand_netflix
    "brand_upi" -> R.drawable.ic_brand_upi
    else -> R.drawable.ic_brand_rupee
  }
}

@Composable
fun BankBadgeIcon(
  accountName: String,
  accountType: String = "bank",
  size: Dp = 36.dp,
) {
  val colors = AioaThemeTokens.colors
  val iconName = BankIconMapper.resolveIconName(accountName, accountType)
  val drawableRes = BankIconMapper.getDrawable(iconName)

  Box(
    modifier = Modifier
      .size(size)
      .clip(RoundedCornerShape(10.dp))
      .background(colors.surfaceMuted)
      .border(BorderStroke(1.dp, colors.border), RoundedCornerShape(10.dp))
      .padding(6.dp),
    contentAlignment = Alignment.Center,
  ) {
    Image(
      painter = painterResource(id = drawableRes),
      contentDescription = accountName,
      modifier = Modifier.size(size - 12.dp),
    )
  }
}

@Composable
fun BrandBadgeIcon(
  note: String?,
  categoryName: String? = null,
  size: Dp = 36.dp,
) {
  val colors = AioaThemeTokens.colors
  val iconName = BrandIconMapper.resolveIconName(note, categoryName)
  val drawableRes = BrandIconMapper.getDrawable(iconName)

  Box(
    modifier = Modifier
      .size(size)
      .clip(RoundedCornerShape(10.dp))
      .background(colors.surfaceMuted)
      .border(BorderStroke(1.dp, colors.border), RoundedCornerShape(10.dp))
      .padding(6.dp),
    contentAlignment = Alignment.Center,
  ) {
    Image(
      painter = painterResource(id = drawableRes),
      contentDescription = note ?: categoryName ?: "Transaction",
      modifier = Modifier.size(size - 12.dp),
    )
  }
}
