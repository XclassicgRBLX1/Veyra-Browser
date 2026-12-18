package com.veyra.browser.ui.theme

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.veyra.browser.rust.AnimatedBgPreset
import com.veyra.browser.rust.GlassRenderSpec
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

// AGSL Shader inspired by Stapxs/liquid-glass-rs physical glass refraction & chromatic rim dispersion
private const val LIQUID_GLASS_AGSL = """
    uniform float2 uSize;
    uniform float uCornerRadius;
    uniform float uRefract;
    uniform float uDispersion;
    uniform half4 uTint;
    uniform half4 uRimColor;

    float sdRoundedBox(float2 p, float2 b, float r) {
        float2 q = abs(p) - b + r;
        return min(max(q.x, q.y), 0.0) + length(max(q, 0.0)) - r;
    }

    half4 main(float2 fragCoord) {
        float2 halfSize = max(uSize * 0.5, float2(1.0));
        float2 p = fragCoord - halfSize;
        float r = min(uCornerRadius, min(halfSize.x, halfSize.y));
        float d = sdRoundedBox(p, halfSize, r);

        if (d > 0.0) {
            return half4(0.0);
        }

        // Edge refraction falloff (stronger near glass bezel, calm in interior for legible text)
        float edgeDist = clamp(-d / max(r * 0.85, 10.0), 0.0, 1.0);
        float bezel = pow(1.0 - edgeDist, 2.2);

        // Directional studio specular highlight (top-left light source)
        float2 normP = p / halfSize;
        float specular = clamp((-normP.x * 0.55 - normP.y * 0.85) * 0.5 + 0.5, 0.0, 1.0);
        float rimGlow = bezel * (0.28 + 0.72 * specular) * (0.45 + 0.55 * uRefract);

        // Subtle chromatic dispersion tint along curved edges
        half3 dispersionShift = half3(
            uDispersion * 0.14 * bezel * (1.0 - normP.x),
            uDispersion * 0.08 * bezel,
            uDispersion * 0.16 * bezel * (1.0 + normP.x)
        );

        half3 baseRgb = uTint.rgb + dispersionShift + uRimColor.rgb * rimGlow * 0.55;
        half outAlpha = clamp(uTint.a + rimGlow * 0.16, 0.0, 0.98);
        return half4(baseRgb * outAlpha, outAlpha);
    }
"""

enum class LiquidGlassRole {
    DOCK, WIDGET, FOCUS_PLATTER, CONTROL, POPOVER
}

fun Modifier.liquidGlass(
    role: LiquidGlassRole = LiquidGlassRole.WIDGET,
    cornerRadius: Dp? = null,
    elevated: Boolean = false,
    accentGlow: Boolean = false
): Modifier = composed {
    val palette = LocalVeyraPalette.current
    val spec: GlassRenderSpec = when (role) {
        LiquidGlassRole.DOCK -> palette.glassBundle.dock
        LiquidGlassRole.WIDGET -> palette.glassBundle.widget
        LiquidGlassRole.FOCUS_PLATTER -> palette.glassBundle.focusPlatter
        LiquidGlassRole.CONTROL -> palette.glassBundle.control
        LiquidGlassRole.POPOVER -> palette.glassBundle.popover
    }
    val effectiveSpec = if (accentGlow && role == LiquidGlassRole.WIDGET) palette.glassBundle.focusPlatter else spec
    val radius = cornerRadius ?: effectiveSpec.cornerRadiusDp.dp
    val shape: Shape = RoundedCornerShape(radius)

    if (!palette.liquidGlassEnabled) {
        val solidBg = if (elevated) palette.surfaceSolid else palette.surfaceSolid.copy(alpha = 0.96f)
        val borderColor = if (accentGlow) palette.accentPrimary.copy(alpha = 0.72f) else palette.hairline
        return@composed this
            .clip(shape)
            .background(solidBg)
            .border(width = 1.dp, color = borderColor, shape = shape)
    }

    val fillColor = Color(effectiveSpec.fillArgb)
    val topRim = Color(effectiveSpec.topRimArgb)
    val bottomRim = Color(effectiveSpec.bottomRimArgb)
    val innerSheen = Color(effectiveSpec.innerSheenArgb)

    val density = LocalDensity.current
    val radiusPx = with(density) { radius.toPx() }
    var boxSize = remember { IntSize.Zero }

    val shaderModifier = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && palette.glassBlurEnabled) {
        val shader = remember { runCatching { RuntimeShader(LIQUID_GLASS_AGSL) }.getOrNull() }
        if (shader != null) {
            Modifier
                .onSizeChanged { boxSize = it }
                .drawBehind {
                    if (size.width > 1f && size.height > 1f) {
                        shader.setFloatUniform("uSize", size.width, size.height)
                        shader.setFloatUniform("uCornerRadius", radiusPx)
                        shader.setFloatUniform("uRefract", effectiveSpec.refractionStrength)
                        shader.setFloatUniform("uDispersion", effectiveSpec.chromaticDispersion)
                        shader.setFloatUniform(
                            "uTint",
                            fillColor.red,
                            fillColor.green,
                            fillColor.blue,
                            fillColor.alpha
                        )
                        shader.setFloatUniform(
                            "uRimColor",
                            topRim.red,
                            topRim.green,
                            topRim.blue,
                            topRim.alpha
                        )
                        drawRect(brush = androidx.compose.ui.graphics.ShaderBrush(shader))
                    }
                }
        } else {
            Modifier.background(fillColor)
        }
    } else {
        Modifier.background(
            brush = Brush.verticalGradient(
                colors = listOf(
                    fillColor.copy(alpha = (fillColor.alpha + (if (elevated) 0.08f else 0.02f)).coerceAtMost(0.96f)),
                    fillColor
                )
            )
        )
    }

    val borderBrush = Brush.linearGradient(
        colors = listOf(
            if (accentGlow) palette.accentPrimary.copy(alpha = 0.78f) else topRim,
            innerSheen,
            bottomRim
        )
    )

    this
        .clip(shape)
        .then(shaderModifier)
        .border(width = 1.dp, brush = borderBrush, shape = shape)
}

fun Modifier.backdropBlur(blurDp: Float): Modifier = composed {
    val palette = LocalVeyraPalette.current
    if (!palette.liquidGlassEnabled || !palette.glassBlurEnabled) return@composed this
    val clamped = blurDp.coerceIn(0f, 24f)
    if (clamped < 1f || Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return@composed this
    val radiusPx = clamped * 2.0f
    this.graphicsLayer {
        renderEffect = runCatching {
            RenderEffect.createBlurEffect(
                radiusPx,
                radiusPx,
                Shader.TileMode.CLAMP
            ).asComposeRenderEffect()
        }.getOrNull()
    }
}

@Composable
fun LiquidGlassBox(
    modifier: Modifier = Modifier,
    role: LiquidGlassRole = LiquidGlassRole.WIDGET,
    cornerRadius: Dp? = null,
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
                role = role,
                cornerRadius = cornerRadius,
                elevated = elevated,
                accentGlow = accentGlow
            ),
        content = content
    )
}

@Composable
fun AdaptivePrimaryButton(
    label: String,
    icon: ImageVector? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 24.dp
) {
    val palette = LocalVeyraPalette.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && !palette.reducedMotion) 0.96f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "adaptive_cta_scale"
    )

    Row(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(cornerRadius))
            .background(palette.accentPrimary)
            .border(1.dp, Color.White.copy(alpha = 0.28f), RoundedCornerShape(cornerRadius))
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = palette.onAccent,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
            color = palette.onAccent
        )
    }
}

@Composable
fun HudPillButton(
    label: String,
    icon: ImageVector,
    selected: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalVeyraPalette.current
    val shape = RoundedCornerShape(24.dp)
    val bg = if (selected) palette.accentPrimary else palette.glassSurface
    val fg = if (selected) palette.onAccent else palette.textPrimary
    val badgeBg = if (selected) palette.onAccent.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.35f)
    val borderColor = if (selected) Color.White.copy(alpha = 0.35f) else palette.glassSpecularTop

    Row(
        modifier = modifier
            .clip(shape)
            .background(bg)
            .border(1.dp, borderColor, shape)
            .clickable(onClick = onClick)
            .padding(start = 6.dp, end = 14.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(26.dp)
                .clip(CircleShape)
                .background(badgeBg),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = fg,
                modifier = Modifier.size(15.dp)
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            ),
            color = fg
        )
    }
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
                        colors = listOf(palette.accentSecondary, palette.accentPrimary)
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
            animation = tween(durationMillis = 18000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "phase"
    )

    val baseBg = if (isDark) Color(0xFF06080C) else Color(0xFFE7ECF8)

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

        val orb1 = Offset(
            x = w * (0.28f + 0.16f * cos(phase)),
            y = h * (0.24f + 0.10f * sin(phase * 0.8f))
        )
        val orb2 = Offset(
            x = w * (0.76f + 0.14f * sin(phase * 1.1f)),
            y = h * (0.64f + 0.14f * cos(phase * 0.9f))
        )

        val alphaScale = if (isDark) 0.88f else 0.58f
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(c1.copy(alpha = 0.44f * alphaScale), Color.Transparent),
                center = orb1,
                radius = w * 0.82f
            ),
            radius = w * 0.82f,
            center = orb1
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(c2.copy(alpha = 0.38f * alphaScale), Color.Transparent),
                center = orb2,
                radius = w * 0.88f
            ),
            radius = w * 0.88f,
            center = orb2
        )

        if (preset == AnimatedBgPreset.PRISM_WAVES || preset == AnimatedBgPreset.LIQUID_AURORA) {
            for (layer in 0..1) {
                val path = Path()
                val yBase = h * (0.38f + layer * 0.16f)
                path.moveTo(0f, yBase)
                val step = w / 24f
                for (i in 0..24) {
                    val x = i * step
                    val wave = sin(phase + i * 0.35f + layer * 1.1f) * (h * 0.04f)
                    path.lineTo(x, yBase + wave)
                }
                drawPath(
                    path = path,
                    color = (if (layer == 0) c1 else c2).copy(alpha = 0.12f * alphaScale),
                    style = Stroke(width = 2.5f.dp.toPx())
                )
            }
        }

        if (preset == AnimatedBgPreset.CYBER_RIPPLE) {
            val center = Offset(w * 0.5f, h * 0.38f)
            for (r in 1..4) {
                val animR = ((r * 0.22f + (phase / (2f * PI.toFloat()))) % 1f) * w * 0.90f
                drawCircle(
                    color = c2.copy(alpha = (1f - animR / (w * 0.90f)) * 0.18f * alphaScale),
                    radius = animR,
                    center = center,
                    style = Stroke(width = 1.5.dp.toPx())
                )
            }
        }
    }
}
