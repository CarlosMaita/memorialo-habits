package com.memorialo.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.memorialo.app.ui.theme.LocalMemorialoPalette
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

@Composable
fun SlideToFillProgressBar(
    value: Int,
    maxValue: Int,
    unitLabel: String,
    completedLabel: String,
    dragHint: String,
    onValuePreview: (Int) -> Unit,
    onValueCommit: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val safeMax = maxValue.coerceAtLeast(1)
    val haptics = LocalHapticFeedback.current
    val latestOnPreview by rememberUpdatedState(onValuePreview)
    val latestOnCommit by rememberUpdatedState(onValueCommit)

    var widthPx by remember { mutableFloatStateOf(1f) }
    var isDragging by remember { mutableStateOf(false) }
    var dragRatio by remember {
        mutableFloatStateOf((value.toFloat() / safeMax.toFloat()).coerceIn(0f, 1f))
    }
    var lastHapticCompleted by remember { mutableStateOf(value >= safeMax) }

    LaunchedEffect(value, safeMax, isDragging) {
        if (!isDragging) {
            dragRatio = (value.toFloat() / safeMax.toFloat()).coerceIn(0f, 1f)
            lastHapticCompleted = value >= safeMax
        }
    }

    val targetRatio = if (isDragging) {
        dragRatio
    } else {
        (value.toFloat() / safeMax.toFloat()).coerceIn(0f, 1f)
    }

    val animatedRatio by animateFloatAsState(
        targetValue = targetRatio,
        animationSpec = if (isDragging) {
            tween(durationMillis = 0)
        } else {
            spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium)
        },
        label = "slideBarFill",
    )

    val displayedValue = if (isDragging) {
        (dragRatio * safeMax).roundToInt().coerceIn(0, safeMax)
    } else {
        value.coerceAtLeast(0)
    }
    val pct = ((displayedValue.toFloat() / safeMax.toFloat()) * 100f).roundToInt().coerceIn(0, 100)
    val isComplete = displayedValue >= safeMax

    fun ratioFromX(x: Float): Float {
        val raw = (x / widthPx.coerceAtLeast(1f)).coerceIn(0f, 1f)
        return if (raw > 0.96f) 1f else if (raw < 0.03f) 0f else raw
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .border(
                    width = 1.dp,
                    color = if (isComplete) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                    shape = RoundedCornerShape(16.dp),
                )
                .onSizeChanged { widthPx = it.width.toFloat().coerceAtLeast(1f) }
                .pointerInput(safeMax) {
                    detectTapGestures { offset ->
                        val ratio = ratioFromX(offset.x)
                        val committed = (ratio * safeMax).roundToInt().coerceIn(0, safeMax)
                        dragRatio = committed.toFloat() / safeMax.toFloat()
                        latestOnPreview(committed)
                        latestOnCommit(committed)
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    }
                }
                .pointerInput(safeMax) {
                    detectHorizontalDragGestures(
                        onDragStart = { offset ->
                            isDragging = true
                            val ratio = ratioFromX(offset.x)
                            dragRatio = ratio
                            val previewVal = (ratio * safeMax).roundToInt().coerceIn(0, safeMax)
                            latestOnPreview(previewVal)
                        },
                        onHorizontalDrag = { change, _ ->
                            change.consume()
                            val ratio = ratioFromX(change.position.x)
                            dragRatio = ratio
                            val previewVal = (ratio * safeMax).roundToInt().coerceIn(0, safeMax)
                            latestOnPreview(previewVal)
                            val nowComplete = previewVal >= safeMax
                            if (nowComplete && !lastHapticCompleted) {
                                lastHapticCompleted = true
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            } else if (!nowComplete) {
                                lastHapticCompleted = false
                            }
                        },
                        onDragEnd = {
                            isDragging = false
                            val committed = (dragRatio * safeMax).roundToInt().coerceIn(0, safeMax)
                            latestOnCommit(committed)
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        },
                        onDragCancel = {
                            isDragging = false
                        },
                    )
                },
        ) {
            // Active fill layer
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(animatedRatio)
                    .background(MaterialTheme.colorScheme.primary),
            ) {
                if (animatedRatio > 0.08f) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .padding(end = 6.dp)
                            .width(4.dp)
                            .height(24.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.7f)),
                    )
                }
            }

            val textColor = if (animatedRatio > 0.55f) {
                MaterialTheme.colorScheme.onPrimary
            } else {
                MaterialTheme.colorScheme.onSurface
            }

            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (isComplete) {
                        "✓ $completedLabel ($displayedValue / $safeMax $unitLabel)"
                    } else {
                        "$displayedValue / $safeMax $unitLabel"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = textColor,
                )
                Text(
                    text = "$pct%",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.ExtraBold,
                    color = textColor,
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = dragHint,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private data class ConfettiParticle(
    val angleRad: Float,
    val speed: Float,
    val sizeDp: Float,
    val rotationSpeed: Float,
    val colorIndex: Int,
)

@Composable
fun CelebrationConfettiOverlay(
    triggerKey: Int,
    message: String,
    modifier: Modifier = Modifier,
) {
    val palette = LocalMemorialoPalette.current
    val progress = remember { Animatable(0f) }
    var visible by remember { mutableStateOf(false) }

    val particles = remember {
        val rng = Random(42)
        List(38) {
            ConfettiParticle(
                angleRad = (rng.nextFloat() * Math.PI * 2.0).toFloat(),
                speed = 180f + rng.nextFloat() * 440f,
                sizeDp = 6f + rng.nextFloat() * 7f,
                rotationSpeed = -360f + rng.nextFloat() * 720f,
                colorIndex = it,
            )
        }
    }

    LaunchedEffect(triggerKey) {
        if (triggerKey <= 0) return@LaunchedEffect
        visible = true
        progress.snapTo(0f)
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 1350, easing = FastOutSlowInEasing),
        )
        visible = false
    }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        if (visible) {
            val t = progress.value
            val alpha = (1f - ((t - 0.55f).coerceAtLeast(0f) / 0.45f)).coerceIn(0f, 1f)
            Canvas(modifier = Modifier.fillMaxSize()) {
                val originX = size.width / 2f
                val originY = size.height * 0.42f
                val gravity = 980f * t * t
                particles.forEach { p ->
                    val dist = p.speed * t
                    val x = originX + cos(p.angleRad) * dist
                    val y = originY + sin(p.angleRad) * dist + gravity
                    val c = palette.confettiColors[p.colorIndex % palette.confettiColors.size].copy(alpha = alpha)
                    val s = p.sizeDp.dp.toPx()
                    rotate(degrees = p.rotationSpeed * t, pivot = Offset(x, y)) {
                        drawRect(
                            color = c,
                            topLeft = Offset(x - s / 2f, y - s / 2f),
                            size = Size(s, s * 0.65f),
                        )
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = visible,
            enter = scaleIn(
                initialScale = 0.72f,
                animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
            ) + fadeIn(),
            exit = scaleOut(targetScale = 0.9f) + fadeOut(),
        ) {
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = MaterialTheme.colorScheme.primary,
                shadowElevation = 8.dp,
            ) {
                Text(
                    text = "✓ $message",
                    color = MaterialTheme.colorScheme.onPrimary,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp),
                )
            }
        }
    }
}
