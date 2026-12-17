package com.veyra.browser.ui.theme

import android.graphics.RenderEffect
import android.graphics.Shader
import android.os.Build
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.veyra.browser.data.model.AnimatedBgPreset
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

fun Modifier.liquidGlass(
    cornerRadius: Dp = 24.dp,
    elevated: Boolean = false,
    accentGlow: Boolean = false
): Modifier = composed {
    val palette = LocalVeyraPalette.current
    val shape: Shape = RoundedCornerShape(cornerRadius)
    val baseFill = if (elevated) palette.glassElevated else palette.glassSurface
    val topSheen = if (palette.isDark) {
        Color.White.copy(alpha = 0.14f * palette.glassIntensity)
    } else {
        Color.White.copy(alpha = 0.45f)
    }
    val bottomTint = if (accentGlow) {
        palette.accentPrimary.copy(alpha = 0.16f)
    } else {
        palette.accentSecondary.copy(alpha = 0.05f)
    }

    val borderBrush = Brush.linearGradient(
        colors = listOf(
            palette.glassSpecularTop,
            if (accentGlow) palette.accentPrimary.copy(alpha = 0.48f) else palette.accentSecondary.copy(alpha = 0.22f),
            palette.glassSpecularBottom
        )
    )

    this
        .shadow(
            elevation = if (elevated) 16.dp else 8.dp,
            shape = shape,
            ambientColor = palette.accentPrimary.copy(alpha = 0.22f),
            spotColor = palette.accentSecondary.copy(alpha = 0.25f)
        )
        .clip(shape)
        .background(
            brush = Brush.verticalGradient(
                colors = listOf(
                    baseFill.copy(alpha = (baseFill.alpha + 0.08f).coerceAtMost(0.98f)),
                    baseFill,
                    baseFill.copy(alpha = (baseFill.alpha - 0.04f).coerceAtLeast(0.32f))
                )
            )
        )
        .background(
            brush = Brush.linearGradient(
                colors = listOf(topSheen, Color.Transparent, bottomTint)
            )
        )
        .border(width = 1.dp, brush = borderBrush, shape = shape)
}

fun Modifier.backdropBlur(blurDp: Float): Modifier {
    if (blurDp <= 0.5f || Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return this
    val radiusPx = blurDp * 2.2f
    return this.graphicsLayer {
        renderEffect = RenderEffect.createBlurEffect(
            radiusPx,
            radiusPx,
            Shader.TileMode.CLAMP
        ).asComposeRenderEffect()
    }
}

@Composable
fun LiquidGlassBox(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 24.dp,
    elevated: Boolean = false,
    accentGlow: Boolean = false,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val palette = LocalVeyraPalette.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && !palette.reducedMotion) 0.97f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "liquid_scale"
    )

    val clickModifier = if (onClick != null) {
        Modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
    } else Modifier

    Box(
        modifier = modifier
            .then(clickModifier)
            .liquidGlass(
                cornerRadius = cornerRadius,
                elevated = elevated,
                accentGlow = accentGlow
            ),
        content = content
    )
}

@Composable
fun LiquidLoadingBar(
    progress: Int,
    visible: Boolean,
    modifier: Modifier = Modifier
) {
    val palette = LocalVeyraPalette.current
    val animatedProgress by animateFloatAsState(
        targetValue = if (visible) (progress.coerceIn(5, 100) / 100f) else 0f,
        animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
        label = "loading_progress"
    )
    if (!visible && animatedProgress <= 0.01f) return

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(2.5.dp)
            .background(Color.Transparent)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(animatedProgress)
                .height(2.5.dp)
                .background(
                    brush = Brush.horizontalGradient(
                        colors = listOf(
                            palette.accentSecondary,
                            palette.accentPrimary,
                            Color.White.copy(alpha = 0.9f)
                        )
                    )
                )
        )
    }
}

@Composable
fun LiquidAuroraCanvas(
    preset: AnimatedBgPreset,
    accentPrimary: Color,
    accentSecondary: Color,
    isDark: Boolean,
    reducedMotion: Boolean,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "liquid_aurora")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = if (reducedMotion) 0f else (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 16000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "phase"
    )

    val baseBg = if (isDark) Color(0xFF05060B) else Color(0xFFE7ECF8)

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .background(baseBg)
    ) {
        val w = size.width
        val h = size.height
        val c1 = when (preset) {
            AnimatedBgPreset.LIQUID_AURORA -> accentPrimary
            AnimatedBgPreset.NEBULA_MESH -> Color(0xFF8B5CF6)
            AnimatedBgPreset.PRISM_WAVES -> Color(0xFF22D3EE)
            AnimatedBgPreset.OBSIDIAN_FLOW -> Color(0xFF6366F1)
            AnimatedBgPreset.CYBER_RIPPLE -> Color(0xFFFF4D9E)
        }
        val c2 = when (preset) {
            AnimatedBgPreset.LIQUID_AURORA -> accentSecondary
            AnimatedBgPreset.NEBULA_MESH -> Color(0xFFEC4899)
            AnimatedBgPreset.PRISM_WAVES -> Color(0xFFA855F7)
            AnimatedBgPreset.OBSIDIAN_FLOW -> Color(0xFF38BDF8)
            AnimatedBgPreset.CYBER_RIPPLE -> Color(0xFF38E4FF)
        }

        // Floating liquid orbs with smooth refraction
        val orb1 = Offset(
            x = w * (0.28f + 0.18f * cos(phase)),
            y = h * (0.24f + 0.12f * sin(phase * 0.8f))
        )
        val orb2 = Offset(
            x = w * (0.76f + 0.15f * sin(phase * 1.1f)),
            y = h * (0.62f + 0.16f * cos(phase * 0.9f))
        )
        val orb3 = Offset(
            x = w * (0.45f + 0.22f * sin(phase + 1.8f)),
            y = h * (0.85f + 0.08f * cos(phase * 1.3f))
        )

        val alphaScale = if (isDark) 1f else 0.68f
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(c1.copy(alpha = 0.48f * alphaScale), Color.Transparent),
                center = orb1,
                radius = w * 0.85f
            ),
            radius = w * 0.85f,
            center = orb1
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(c2.copy(alpha = 0.42f * alphaScale), Color.Transparent),
                center = orb2,
                radius = w * 0.90f
            ),
            radius = w * 0.90f,
            center = orb2
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(accentPrimary.copy(alpha = 0.28f * alphaScale), Color.Transparent),
                center = orb3,
                radius = w * 0.72f
            ),
            radius = w * 0.72f,
            center = orb3
        )

        if (preset == AnimatedBgPreset.PRISM_WAVES || preset == AnimatedBgPreset.LIQUID_AURORA) {
            for (layer in 0..2) {
                val path = Path()
                val yBase = h * (0.36f + layer * 0.14f)
                path.moveTo(0f, yBase)
                val step = w / 24f
                for (i in 0..24) {
                    val x = i * step
                    val wave = sin(phase + i * 0.35f + layer * 1.1f) * (h * 0.045f)
                    path.lineTo(x, yBase + wave)
                }
                drawPath(
                    path = path,
                    color = (if (layer % 2 == 0) c1 else c2).copy(alpha = 0.14f * alphaScale),
                    style = Stroke(width = (3.5f - layer * 0.8f).dp.toPx())
                )
            }
        }

        if (preset == AnimatedBgPreset.CYBER_RIPPLE) {
            val center = Offset(w * 0.5f, h * 0.38f)
            for (r in 1..5) {
                val animR = ((r * 0.18f + (phase / (2f * PI.toFloat()))) % 1f) * w * 0.95f
                drawCircle(
                    color = c2.copy(alpha = (1f - animR / (w * 0.95f)) * 0.22f * alphaScale),
                    radius = animR,
                    center = center,
                    style = Stroke(width = 1.5.dp.toPx())
                )
            }
        }
    }
}
