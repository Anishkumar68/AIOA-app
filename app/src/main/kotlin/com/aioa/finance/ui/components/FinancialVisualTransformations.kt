package com.aioa.finance.ui.components

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation

/**
 * Masks sensitive financial figures in OutlinedTextField (e.g. "12500.00" -> "••••••••")
 * with a safe 1:1 OffsetMapping.
 */
class FinancialMaskVisualTransformation(
  private val enabled: Boolean = true,
  private val maskChar: Char = '•',
) : VisualTransformation {
  override fun filter(text: AnnotatedString): TransformedText {
    if (!enabled) {
      return TransformedText(text, OffsetMapping.Identity)
    }
    val masked = AnnotatedString(maskChar.toString().repeat(text.text.length))
    return TransformedText(masked, OffsetMapping.Identity)
  }
}

/**
 * Prefixes "₹ " onto numeric amount inputs while keeping cursor mapping exact.
 */
class RupeePrefixVisualTransformation : VisualTransformation {
  override fun filter(text: AnnotatedString): TransformedText {
    if (text.text.isEmpty()) {
      return TransformedText(text, OffsetMapping.Identity)
    }
    val prefix = "₹ "
    val out = AnnotatedString(prefix + text.text)
    val offsetMapping = object : OffsetMapping {
      override fun originalToTransformed(offset: Int): Int = offset + prefix.length
      override fun transformedToOriginal(offset: Int): Int = (offset - prefix.length).coerceAtLeast(0)
    }
    return TransformedText(out, offsetMapping)
  }
}
