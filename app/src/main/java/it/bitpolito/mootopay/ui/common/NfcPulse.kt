package it.bitpolito.mootopay.ui.common

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import it.bitpolito.mootopay.R
import it.bitpolito.mootopay.ui.theme.BpBlue
import it.bitpolito.mootopay.ui.theme.BpBlueMid
import it.bitpolito.mootopay.ui.theme.MooTheme

/** Clean circular NFC pulse radiating around the centered BitPolito cow medallion. */
@Composable
fun NfcPulse(modifier: Modifier = Modifier, size: Dp = 212.dp) {
    val transition = rememberInfiniteTransition(label = "nfcPulse")
    val progress by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(durationMillis = 2100, easing = LinearEasing)),
        label = "nfcPulseProgress"
    )
    val circleDiameter = size * 0.45f
    val iconSize = size * 0.23f

    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(size)) {
            val minRadius = this.size.minDimension * 0.23f
            val maxRadius = this.size.minDimension * 0.49f
            for (i in 0 until 3) {
                val p = (progress + i / 3f) % 1f
                val radius = minRadius + (maxRadius - minRadius) * p
                drawCircle(
                    color = (if (i % 2 == 0) BpBlue else BpBlueMid).copy(alpha = (1f - p) * 0.40f),
                    radius = radius,
                    style = Stroke(width = 2.dp.toPx())
                )
            }
        }
        Box(
            modifier = Modifier
                .size(circleDiameter)
                .shadow(
                    elevation = 16.dp,
                    shape = CircleShape,
                    ambientColor = BpBlue.copy(alpha = 0.28f),
                    spotColor = BpBlue.copy(alpha = 0.34f)
                )
                .clip(CircleShape)
                .background(MooTheme.palette.brandGradient)
                .border(1.5.dp, Color.White.copy(alpha = 0.28f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_bp_cow),
                contentDescription = "NFC ready",
                tint = Color.White,
                modifier = Modifier.size(iconSize)
            )
        }
    }
}
