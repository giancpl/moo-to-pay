package it.bitpolito.mootopay.ui.common

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import it.bitpolito.mootopay.ui.theme.BpBlue
import it.bitpolito.mootopay.ui.theme.BpBlueInk
import it.bitpolito.mootopay.ui.theme.BpBlueSoft
import it.bitpolito.mootopay.ui.theme.BpLine
import it.bitpolito.mootopay.ui.theme.BpMuted
import it.bitpolito.mootopay.ui.theme.BpSurface
import java.text.NumberFormat
import java.util.Locale

/** Borderless, auto-scaling satoshi display with integer BTC conversion preview. */
@Composable
fun MooAmountDisplay(
    amountText: String,
    modifier: Modifier = Modifier,
    emptyHint: String? = null,
    bottomSlot: (@Composable () -> Unit)? = null,
) {
    val fmt = remember { NumberFormat.getIntegerInstance() }
    val satsValue = amountText.toULongOrNull()?.takeIf { it > 0uL }
    val formatted = satsValue?.let { fmt.format(it.toLong()) } ?: "0"

    val digitsCount = amountText.length
    val numberFontSize = when {
        digitsCount <= 6 -> 52.sp
        digitsCount <= 9 -> 42.sp
        else -> 32.sp
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.Center
        ) {
            Text(
                text = formatted,
                style = MaterialTheme.typography.displayLarge.copy(
                    fontSize = numberFontSize,
                    lineHeight = (numberFontSize.value + 6).sp,
                    letterSpacing = (-1.4).sp
                ),
                color = if (satsValue == null) BpBlueInk.copy(alpha = 0.22f) else BpBlueInk,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = "sats",
                style = MaterialTheme.typography.titleMedium,
                color = BpMuted,
                modifier = Modifier.padding(bottom = 8.dp)
            )
        }

        Spacer(Modifier.height(4.dp))
        val subText = if (satsValue != null) {
            val whole = satsValue / 100_000_000uL
            val frac = satsValue % 100_000_000uL
            String.format(Locale.US, "≈ %d.%08d BTC", whole.toLong(), frac.toLong())
        } else {
            emptyHint ?: ""
        }
        Text(
            text = subText.ifEmpty { " " },
            style = MaterialTheme.typography.bodySmall,
            color = BpMuted,
            maxLines = 1
        )

        if (bottomSlot != null) {
            Spacer(Modifier.height(10.dp))
            bottomSlot()
        }
    }
}

/** Clean horizontal row of floating pill presets (plus optional Max when spending). */
@Composable
fun MooAmountPresets(
    amountText: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    maxSats: ULong? = null,
) {
    val items = remember(maxSats) {
        buildList {
            add(1_000L to "1k")
            add(5_000L to "5k")
            add(10_000L to "10k")
            add(25_000L to "25k")
            if (maxSats != null && maxSats > 0uL) {
                add(maxSats.toLong() to "Max")
            }
        }
    }

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
    ) {
        items.forEach { (value, label) ->
            val selected = amountText == value.toString()
            val shape = RoundedCornerShape(99.dp)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(shape)
                    .background(if (selected) BpBlue else BpSurface)
                    .border(1.dp, if (selected) BpBlue else BpLine, shape)
                    .clickable { onSelect(value.toString()) }
                    .padding(vertical = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (selected) Color.White else BpBlueInk,
                    maxLines = 1
                )
            }
        }
    }
}

/** Airy, borderless 3x4 tactile satoshi keypad with haptic feedback and hold-to-clear. */
@Composable
fun MooCleanKeypad(
    onDigit: (String) -> Unit,
    onBackspace: () -> Unit,
    onClearAll: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    val rows = listOf(
        listOf("1", "2", "3"),
        listOf("4", "5", "6"),
        listOf("7", "8", "9"),
        listOf("000", "0", "⌫")
    )
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        rows.forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                row.forEach { key ->
                    CleanKey(
                        label = key,
                        isBackspace = key == "⌫",
                        onTap = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            if (key == "⌫") onBackspace() else onDigit(key)
                        },
                        onLongTap = if (key == "⌫") {
                            {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onClearAll()
                            }
                        } else null,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CleanKey(
    label: String,
    isBackspace: Boolean,
    onTap: () -> Unit,
    onLongTap: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val shape = RoundedCornerShape(16.dp)

    Box(
        modifier = modifier
            .height(52.dp)
            .clip(shape)
            .background(if (pressed) BpBlueSoft else Color.Transparent)
            .combinedClickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onTap,
                onLongClick = onLongTap
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = if (label == "000") {
                MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
            } else {
                MaterialTheme.typography.headlineSmall.copy(fontSize = 24.sp, fontWeight = FontWeight.SemiBold)
            },
            fontFamily = if (isBackspace) FontFamily.Monospace else MaterialTheme.typography.headlineSmall.fontFamily,
            color = if (pressed) BpBlue else BpBlueInk
        )
    }
}

fun appendSatsToken(current: String, token: String, maxDigits: Int = 12): String =
    when (token) {
        "000" -> if (current.isNotEmpty() && current.length <= maxDigits - 3) current + "000" else current
        "0" -> if (current.isNotEmpty() && current.length < maxDigits) current + "0" else current
        else -> if (current.length < maxDigits) current + token else current
    }
