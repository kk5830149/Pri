package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import com.example.model.formatDuration

private val AppleNumericEase = CubicBezierEasing(0.18f, 0.96f, 0.30f, 1.0f)

/**
 * Apple-style rolling numeric timer:
 * Only digits that change animate. When incrementing, the incoming digit
 * enters from below and sharpens into focus while the outgoing digit glides
 * upward and blurs into mist.
 */
@Composable
fun AppleRollingTimeText(
    positionMs: Long,
    textStyle: TextStyle,
    color: Color,
    modifier: Modifier = Modifier
) {
    val totalSeconds = (positionMs.coerceAtLeast(0L) / 1000L)
    var previousSeconds by remember { mutableStateOf(totalSeconds) }
    var isIncrementing by remember { mutableStateOf(true) }

    if (totalSeconds != previousSeconds) {
        isIncrementing = totalSeconds >= previousSeconds
        previousSeconds = totalSeconds
    }

    val formatted = formatDuration(totalSeconds * 1000L)

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Start
    ) {
        // Key slots from the right so tens/ones digits preserve identity when minute length grows
        val len = formatted.length
        for (i in formatted.indices) {
            val ch = formatted[i]
            val slotKey = len - 1 - i
            if (ch.isDigit()) {
                androidx.compose.runtime.key(slotKey) {
                    RollingDigitSlot(
                        digit = ch,
                        isIncrementing = isIncrementing,
                        textStyle = textStyle,
                        color = color
                    )
                }
            } else {
                Text(
                    text = ch.toString(),
                    style = textStyle,
                    color = color,
                    softWrap = false
                )
            }
        }
    }
}

/**
 * Apple-style rolling numeric counter for integers (e.g., track count).
 */
@Composable
fun AppleRollingCountText(
    count: Int,
    textStyle: TextStyle,
    color: Color,
    modifier: Modifier = Modifier
) {
    var previousCount by remember { mutableIntStateOf(count) }
    var isIncrementing by remember { mutableStateOf(true) }

    if (count != previousCount) {
        isIncrementing = count >= previousCount
        previousCount = count
    }

    val formatted = count.toString()
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically
    ) {
        val len = formatted.length
        for (i in formatted.indices) {
            val ch = formatted[i]
            val slotKey = len - 1 - i
            androidx.compose.runtime.key(slotKey) {
                RollingDigitSlot(
                    digit = ch,
                    isIncrementing = isIncrementing,
                    textStyle = textStyle,
                    color = color
                )
            }
        }
    }
}

@Composable
private fun RollingDigitSlot(
    digit: Char,
    isIncrementing: Boolean,
    textStyle: TextStyle,
    color: Color
) {
    var displayedDigit by remember { mutableStateOf(digit) }
    var outgoingDigit by remember { mutableStateOf<Char?>(null) }
    var direction by remember { mutableIntStateOf(1) }
    val progress = remember { Animatable(1f) }
    var slotHeightPx by remember { mutableIntStateOf(64) }

    LaunchedEffect(digit) {
        if (digit != displayedDigit) {
            outgoingDigit = displayedDigit
            displayedDigit = digit
            direction = if (isIncrementing) 1 else -1
            progress.snapTo(0f)
            progress.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = 340,
                    easing = AppleNumericEase
                )
            )
            outgoingDigit = null
        }
    }

    val p = progress.value
    val isAnimating = outgoingDigit != null && p < 1f

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .clipToBounds()
            .onSizeChanged { size ->
                if (size.height > 0) slotHeightPx = size.height
            }
            .graphicsLayer {
                compositingStrategy = CompositingStrategy.Offscreen
            }
            .drawWithContent {
                drawContent()
                if (isAnimating) {
                    // Soft top & bottom fade feather so rising blurred digits dissolve cleanly
                    drawRect(
                        brush = Brush.verticalGradient(
                            0.0f to Color.Transparent,
                            0.14f to Color.Black,
                            0.86f to Color.Black,
                            1.0f to Color.Transparent
                        ),
                        blendMode = BlendMode.DstIn
                    )
                }
            }
            .padding(vertical = 2.dp)
    ) {
        // Invisible widest digit keeps slot width rock-solid during roll
        Text(
            text = "0",
            style = textStyle,
            color = Color.Transparent,
            softWrap = false
        )

        if (isAnimating && outgoingDigit != null) {
            val outChar = outgoingDigit!!
            val outBlur = (9f * p).dp
            val outAlpha = (1f - p * 1.25f).coerceIn(0f, 1f)
            val outScale = 1f - 0.14f * p
            val outOffsetY = -direction * slotHeightPx * 0.72f * p

            Text(
                text = outChar.toString(),
                style = textStyle,
                color = color,
                softWrap = false,
                modifier = Modifier
                    .graphicsLayer {
                        translationY = outOffsetY
                        alpha = outAlpha
                        scaleX = outScale
                        scaleY = outScale
                    }
                    .then(if (outBlur > 0.2.dp) Modifier.blur(outBlur) else Modifier)
            )

            val inBlur = (8f * (1f - p)).dp
            val inAlpha = ((p - 0.05f) / 0.85f).coerceIn(0f, 1f)
            val inScale = 0.86f + 0.14f * p
            val inOffsetY = direction * slotHeightPx * 0.76f * (1f - p)

            Text(
                text = displayedDigit.toString(),
                style = textStyle,
                color = color,
                softWrap = false,
                modifier = Modifier
                    .graphicsLayer {
                        translationY = inOffsetY
                        alpha = inAlpha
                        scaleX = inScale
                        scaleY = inScale
                    }
                    .then(if (inBlur > 0.2.dp) Modifier.blur(inBlur) else Modifier)
            )
        } else {
            Text(
                text = displayedDigit.toString(),
                style = textStyle,
                color = color,
                softWrap = false
            )
        }
    }
}
