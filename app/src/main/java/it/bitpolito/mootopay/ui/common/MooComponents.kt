package it.bitpolito.mootopay.ui.common

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import it.bitpolito.mootopay.ui.theme.BpAccentLine
import it.bitpolito.mootopay.ui.theme.BpBg
import it.bitpolito.mootopay.ui.theme.BpBlue
import it.bitpolito.mootopay.ui.theme.BpBlueInk
import it.bitpolito.mootopay.ui.theme.BpBlueSoft
import it.bitpolito.mootopay.ui.theme.BpDanger
import it.bitpolito.mootopay.ui.theme.BpDangerBg
import it.bitpolito.mootopay.ui.theme.BpDangerInk
import it.bitpolito.mootopay.ui.theme.BpDangerLine
import it.bitpolito.mootopay.ui.theme.BpInk
import it.bitpolito.mootopay.ui.theme.BpLine
import it.bitpolito.mootopay.ui.theme.BpMuted
import it.bitpolito.mootopay.ui.theme.BpSuccess
import it.bitpolito.mootopay.ui.theme.BpSuccessBg
import it.bitpolito.mootopay.ui.theme.BpSuccessLine
import it.bitpolito.mootopay.ui.theme.BpSurface
import it.bitpolito.mootopay.ui.theme.BpSurface2
import it.bitpolito.mootopay.ui.theme.BpWarnBg
import it.bitpolito.mootopay.ui.theme.BpWarnInk
import it.bitpolito.mootopay.ui.theme.BpWarnLine
import it.bitpolito.mootopay.ui.theme.MooTheme

/** BitPolito Hub light shell background: #F9F9F9 base with soft #EDF0FF top wash. */
@Composable
fun MooPageBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(BpBg)
            .background(MooTheme.palette.pageWashGradient),
        content = content
    )
}

/** Crisp 1dp hairline divider matching BitPolito App `--line`. */
@Composable
fun MooDivider(
    modifier: Modifier = Modifier,
    color: Color = BpLine,
) {
    HorizontalDivider(
        modifier = modifier.fillMaxWidth(),
        thickness = 1.dp,
        color = color
    )
}

/** Uppercase section eyebrow matching BitPolito App `.eyebrow`. */
@Composable
fun MooEyebrow(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = BpBlue,
) {
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.titleSmall.copy(
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.4.sp
        ),
        color = color,
        modifier = modifier
    )
}

/**
 * Elevated clean surface card matching BitPolito App `.office-summary` / `.administration` / `.resource-card`.
 */
@Composable
fun MooCard(
    modifier: Modifier = Modifier,
    highlighted: Boolean = false,
    cornerRadius: Dp = 22.dp,
    containerColor: Color = BpSurface,
    borderColor: Color? = null,
    contentPadding: PaddingValues = PaddingValues(18.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(cornerRadius)
    val resolvedBorder = borderColor ?: if (highlighted) BpAccentLine else BpLine
    val bgModifier = if (highlighted) {
        Modifier.background(MooTheme.palette.highlightCardGradient)
    } else {
        Modifier.background(containerColor)
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .shadow(
                elevation = if (highlighted) 8.dp else 4.dp,
                shape = shape,
                ambientColor = BpBlue.copy(alpha = 0.08f),
                spotColor = BpBlue.copy(alpha = 0.10f)
            )
            .clip(shape)
            .then(bgModifier)
            .border(1.dp, resolvedBorder, shape)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(contentPadding),
            content = content
        )
    }
}

/** Brand electric-blue gradient card matching BitPolito App `--gradient-brand`. */
@Composable
fun MooGradientCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 24.dp,
    contentPadding: PaddingValues = PaddingValues(22.dp),
    watermark: (@Composable BoxScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(cornerRadius)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .shadow(
                elevation = 14.dp,
                shape = shape,
                ambientColor = BpBlue.copy(alpha = 0.25f),
                spotColor = BpBlue.copy(alpha = 0.30f)
            )
            .clip(shape)
            .background(MooTheme.palette.brandGradient)
    ) {
        if (watermark != null) {
            watermark()
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(contentPadding),
            content = content
        )
    }
}

enum class PillTone { DEFAULT, ACCENT, SUCCESS, WARN, DANGER }

/** Capsule status/badge pill matching BitPolito App `.pill` / `.pill-accent` / `.connected-badge`. */
@Composable
fun MooPill(
    text: String,
    modifier: Modifier = Modifier,
    tone: PillTone = PillTone.DEFAULT,
    showDot: Boolean = false,
    pulseDot: Boolean = false,
) {
    val shape = RoundedCornerShape(99.dp)
    val fg = when (tone) {
        PillTone.DEFAULT -> BpBlueInk
        PillTone.ACCENT -> Color.White
        PillTone.SUCCESS -> BpSuccess
        PillTone.WARN -> BpWarnInk
        PillTone.DANGER -> BpDangerInk
    }
    val dotColor = when (tone) {
        PillTone.DEFAULT -> BpBlue
        PillTone.ACCENT -> Color.White
        PillTone.SUCCESS -> BpSuccess
        PillTone.WARN -> BpWarnInk
        PillTone.DANGER -> BpDanger
    }

    val dotAlpha = if (showDot && pulseDot) {
        val transition = rememberInfiniteTransition(label = "pillDot")
        val alpha by transition.animateFloat(
            initialValue = 0.35f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(1100, easing = LinearEasing), RepeatMode.Reverse),
            label = "pillDotAlpha"
        )
        alpha
    } else {
        1f
    }

    val bgModifier = when (tone) {
        PillTone.ACCENT -> Modifier.background(MooTheme.palette.ctaGradient)
        PillTone.DEFAULT -> Modifier.background(BpBlueSoft).border(1.dp, BpAccentLine, shape)
        PillTone.SUCCESS -> Modifier.background(BpSuccessBg).border(1.dp, BpSuccessLine, shape)
        PillTone.WARN -> Modifier.background(BpWarnBg).border(1.dp, BpWarnLine, shape)
        PillTone.DANGER -> Modifier.background(BpDangerBg).border(1.dp, BpDangerLine, shape)
    }

    Row(
        modifier = modifier
            .clip(shape)
            .then(bgModifier)
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (showDot) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(dotColor.copy(alpha = dotAlpha))
            )
            Spacer(Modifier.width(6.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = fg,
            maxLines = 1
        )
    }
}

/** Primary CTA button matching BitPolito App `.button.primary`. */
@Composable
fun MooPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    inverted: Boolean = false,
    height: Dp = 52.dp,
    leadingIcon: (@Composable () -> Unit)? = null,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.98f else 1f,
        animationSpec = tween(110),
        label = "primaryScale"
    )
    val shape = RoundedCornerShape(14.dp)

    val bgModifier = when {
        !enabled && inverted -> Modifier.background(Color.White.copy(alpha = 0.4f))
        !enabled -> Modifier.background(Color(0xFFE9ECF5))
        inverted -> Modifier.background(Color.White)
        else -> Modifier.background(MooTheme.palette.ctaGradient)
    }
    val fgColor = when {
        !enabled && inverted -> BpBlue.copy(alpha = 0.6f)
        !enabled -> BpMuted
        inverted -> BpBlue
        else -> Color.White
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .then(
                if (enabled) {
                    Modifier.shadow(
                        elevation = if (inverted) 4.dp else 10.dp,
                        shape = shape,
                        ambientColor = BpBlue.copy(alpha = 0.24f),
                        spotColor = BpBlue.copy(alpha = 0.30f)
                    )
                } else {
                    Modifier
                }
            )
            .clip(shape)
            .then(bgModifier)
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (leadingIcon != null) {
                androidx.compose.runtime.CompositionLocalProvider(
                    androidx.compose.material3.LocalContentColor provides fgColor
                ) {
                    leadingIcon()
                }
                Spacer(Modifier.width(8.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge,
                color = fgColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/** Secondary outlined surface button matching BitPolito App `.button.secondary`. */
@Composable
fun MooSecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    height: Dp = 52.dp,
    leadingIcon: (@Composable () -> Unit)? = null,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.98f else 1f,
        animationSpec = tween(110),
        label = "secondaryScale"
    )
    val shape = RoundedCornerShape(14.dp)
    val fgColor = if (enabled) BpBlueInk else BpMuted.copy(alpha = 0.55f)
    val bgColor = if (pressed && enabled) BpSurface2 else BpSurface
    val border = if (enabled) BpLine else BpLine.copy(alpha = 0.65f)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .then(
                if (enabled) {
                    Modifier.shadow(
                        elevation = 2.dp,
                        shape = shape,
                        ambientColor = Color(0xFF121629).copy(alpha = 0.05f),
                        spotColor = Color(0xFF121629).copy(alpha = 0.06f)
                    )
                } else {
                    Modifier
                }
            )
            .clip(shape)
            .background(bgColor)
            .border(1.dp, border, shape)
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (leadingIcon != null) {
                androidx.compose.runtime.CompositionLocalProvider(
                    androidx.compose.material3.LocalContentColor provides fgColor
                ) {
                    leadingIcon()
                }
                Spacer(Modifier.width(8.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge,
                color = fgColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/** Danger outlined button matching BitPolito App `.button.danger`. */
@Composable
fun MooDangerButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    height: Dp = 50.dp,
    leadingIcon: (@Composable () -> Unit)? = null,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.98f else 1f,
        animationSpec = tween(110),
        label = "dangerScale"
    )
    val shape = RoundedCornerShape(14.dp)
    val fgColor = if (enabled) BpDanger else BpDanger.copy(alpha = 0.5f)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .background(BpDangerBg)
            .border(1.dp, if (enabled) BpDangerLine else BpDangerLine.copy(alpha = 0.5f), shape)
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (leadingIcon != null) {
                androidx.compose.runtime.CompositionLocalProvider(
                    androidx.compose.material3.LocalContentColor provides fgColor
                ) {
                    leadingIcon()
                }
                Spacer(Modifier.width(8.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge,
                color = fgColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/** Non-overlapping top bar for subscreens matching BitPolito App `.topbar` + `.panel-back`. */
@Composable
fun MooSubscreenTopBar(
    title: String,
    backLabel: String = "Home",
    onBack: () -> Unit,
    trailing: (@Composable () -> Unit)? = null,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xFFEDF0FF))
            .statusBarsPadding()
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .padding(horizontal = 12.dp)
        ) {
            Row(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(onClick = onBack)
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = backLabel,
                    tint = BpBlue,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = backLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = BpBlue
                )
            }

            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = BpBlueInk,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.align(Alignment.Center)
            )

            if (trailing != null) {
                Box(modifier = Modifier.align(Alignment.CenterEnd)) {
                    trailing()
                }
            }
        }
        MooDivider(color = BpLine.copy(alpha = 0.85f))
    }
}

enum class NoticeTone { DANGER, INFO, WARN, SUCCESS }

/** Semantic alert/info banner matching BitPolito App `.notice` / `.hub-connection`. */
@Composable
fun MooNotice(
    message: String,
    modifier: Modifier = Modifier,
    tone: NoticeTone = NoticeTone.DANGER,
) {
    val bg = when (tone) {
        NoticeTone.DANGER -> BpDangerBg
        NoticeTone.INFO -> BpBlueSoft
        NoticeTone.WARN -> BpWarnBg
        NoticeTone.SUCCESS -> BpSuccessBg
    }
    val border = when (tone) {
        NoticeTone.DANGER -> BpDangerLine
        NoticeTone.INFO -> BpAccentLine
        NoticeTone.WARN -> BpWarnLine
        NoticeTone.SUCCESS -> BpSuccessLine
    }
    val fg = when (tone) {
        NoticeTone.DANGER -> BpDangerInk
        NoticeTone.INFO -> BpBlueInk
        NoticeTone.WARN -> BpWarnInk
        NoticeTone.SUCCESS -> BpSuccess
    }
    val shape = RoundedCornerShape(16.dp)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(bg)
            .border(1.dp, border, shape)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.Top
    ) {
        Icon(
            imageVector = if (tone == NoticeTone.INFO || tone == NoticeTone.SUCCESS) {
                Icons.Outlined.Info
            } else {
                Icons.Filled.Warning
            },
            contentDescription = null,
            tint = fg,
            modifier = Modifier
                .padding(top = 1.dp)
                .size(18.dp)
        )
        Spacer(Modifier.width(10.dp))
        Text(
            text = message,
            style = MaterialTheme.typography.bodySmall,
            color = fg,
            textAlign = TextAlign.Start,
            modifier = Modifier.weight(1f)
        )
    }
}

/** Segmented tabs matching BitPolito App `.tabs`. */
@Composable
fun MooSegmentedTabs(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val outerShape = RoundedCornerShape(14.dp)
    val tabShape = RoundedCornerShape(10.dp)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(outerShape)
            .background(BpSurface2)
            .border(1.dp, BpLine, outerShape)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        options.forEachIndexed { index, title ->
            val selected = index == selectedIndex
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(42.dp)
                    .then(
                        if (selected) {
                            Modifier.shadow(
                                elevation = 2.dp,
                                shape = tabShape,
                                ambientColor = Color(0xFF121629).copy(alpha = 0.08f),
                                spotColor = Color(0xFF121629).copy(alpha = 0.08f)
                            )
                        } else {
                            Modifier
                        }
                    )
                    .clip(tabShape)
                    .background(if (selected) BpSurface else Color.Transparent)
                    .clickable { onSelect(index) },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = if (selected) BpBlue else BpMuted,
                    maxLines = 1
                )
            }
        }
    }
}

/** Clean white QR container matching BitPolito App `.qr-connect img`. */
@Composable
fun MooQrCard(
    bitmap: ImageBitmap?,
    contentDescription: String,
    modifier: Modifier = Modifier,
    qrSize: Dp = 204.dp,
) {
    val shape = RoundedCornerShape(22.dp)
    Surface(
        modifier = modifier.shadow(
            elevation = 6.dp,
            shape = shape,
            ambientColor = BpBlue.copy(alpha = 0.08f),
            spotColor = BpBlue.copy(alpha = 0.10f)
        ),
        shape = shape,
        color = BpSurface,
        border = BorderStroke(1.dp, BpLine)
    ) {
        Box(
            modifier = Modifier
                .padding(16.dp)
                .size(qrSize),
            contentAlignment = Alignment.Center
        ) {
            if (bitmap != null) {
                Image(
                    bitmap = bitmap,
                    contentDescription = contentDescription,
                    modifier = Modifier
                        .size(qrSize)
                        .clip(RoundedCornerShape(10.dp))
                )
            } else {
                CircularProgressIndicator(
                    color = BpBlue,
                    strokeWidth = 2.5.dp,
                    modifier = Modifier.size(28.dp)
                )
            }
        }
    }
}

@Composable
fun mooTextFieldColors(): TextFieldColors = OutlinedTextFieldDefaults.colors(
    focusedTextColor = BpInk,
    unfocusedTextColor = BpInk,
    disabledTextColor = BpMuted,
    focusedBorderColor = BpBlue,
    unfocusedBorderColor = BpLine,
    disabledBorderColor = BpLine,
    focusedLabelColor = BpBlue,
    unfocusedLabelColor = BpMuted,
    cursorColor = BpBlue,
    focusedContainerColor = BpSurface,
    unfocusedContainerColor = BpSurface2,
    disabledContainerColor = BpSurface2,
)
