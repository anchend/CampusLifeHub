package app.campus.lifehub.ui.glass

import android.graphics.RenderEffect
import android.graphics.Shader
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.campus.lifehub.ui.theme.LocalIsDarkTheme

object LiquidGlassConfig {
  var enableRenderEffect: Boolean = true

  fun isRenderEffectActive(override: Boolean = enableRenderEffect): Boolean {
    return override && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
  }
}

@Immutable
data class LiquidGlassStyle(
  val topTint: Color,
  val bottomTint: Color,
  val sheenColor: Color,
  val rimStartColor: Color,
  val rimMidColor: Color,
  val rimEndColor: Color,
  val ambientGlowColor: Color,
  val shadowColor: Color
)

@Composable
fun defaultLiquidGlassStyle(
  isDark: Boolean = LocalIsDarkTheme.current,
  accentTint: Color = MaterialTheme.colorScheme.primary,
  elevated: Boolean = false
): LiquidGlassStyle {
  val hasBlur = LiquidGlassConfig.isRenderEffectActive()
  return if (isDark) {
    val topAlpha = when {
      elevated && hasBlur -> 0.80f
      elevated -> 0.88f
      hasBlur -> 0.68f
      else -> 0.80f
    }
    val bottomAlpha = when {
      elevated && hasBlur -> 0.68f
      elevated -> 0.80f
      hasBlur -> 0.56f
      else -> 0.72f
    }
    LiquidGlassStyle(
      topTint = Color(0xFF1F2B3D).copy(alpha = topAlpha),
      bottomTint = Color(0xFF121A26).copy(alpha = bottomAlpha),
      sheenColor = Color.White.copy(alpha = 0.09f),
      rimStartColor = Color.White.copy(alpha = 0.36f),
      rimMidColor = Color.White.copy(alpha = 0.09f),
      rimEndColor = accentTint.copy(alpha = 0.30f),
      ambientGlowColor = accentTint.copy(alpha = 0.24f),
      shadowColor = Color.Black.copy(alpha = 0.48f)
    )
  } else {
    val topAlpha = when {
      elevated && hasBlur -> 0.84f
      elevated -> 0.92f
      hasBlur -> 0.74f
      else -> 0.86f
    }
    val bottomAlpha = when {
      elevated && hasBlur -> 0.72f
      elevated -> 0.84f
      hasBlur -> 0.60f
      else -> 0.76f
    }
    LiquidGlassStyle(
      topTint = Color.White.copy(alpha = topAlpha),
      bottomTint = Color(0xFFF0F6FC).copy(alpha = bottomAlpha),
      sheenColor = Color.White.copy(alpha = 0.62f),
      rimStartColor = Color.White.copy(alpha = 0.92f),
      rimMidColor = Color.White.copy(alpha = 0.28f),
      rimEndColor = accentTint.copy(alpha = 0.22f),
      ambientGlowColor = accentTint.copy(alpha = 0.16f),
      shadowColor = Color(0xFF0F172A).copy(alpha = 0.13f)
    )
  }
}

@Composable
fun Modifier.liquidGlass(
  shape: Shape,
  style: LiquidGlassStyle = defaultLiquidGlassStyle(),
  elevation: Dp = 14.dp,
  rimWidth: Dp = 0.85.dp
): Modifier {
  return this
    .shadow(
      elevation = elevation,
      shape = shape,
      clip = false,
      ambientColor = style.shadowColor,
      spotColor = style.shadowColor
    )
    .clip(shape)
    .background(
      brush = Brush.verticalGradient(
        colors = listOf(style.topTint, style.bottomTint)
      ),
      shape = shape
    )
    .drawWithContent {
      // 玻璃顶部内弧光学高光
      drawRect(
        brush = Brush.verticalGradient(
          colorStops = arrayOf(
            0.0f to style.sheenColor,
            0.44f to Color.Transparent
          )
        )
      )

      drawContent()

      // 定向镜面高光描边（左上高光 -> 右下柔光反射）
      val outline = shape.createOutline(size, layoutDirection, this)
      val rimBrush = Brush.linearGradient(
        colorStops = arrayOf(
          0.0f to style.rimStartColor,
          0.48f to style.rimMidColor,
          1.0f to style.rimEndColor
        ),
        start = Offset.Zero,
        end = Offset(size.width, size.height)
      )
      drawOutline(
        outline = outline,
        brush = rimBrush,
        style = Stroke(width = (rimWidth * 2).toPx())
      )
    }
}

@Composable
fun LiquidGlassSurface(
  shape: Shape,
  modifier: Modifier = Modifier,
  style: LiquidGlassStyle = defaultLiquidGlassStyle(),
  elevation: Dp = 14.dp,
  rimWidth: Dp = 0.85.dp,
  blurRadius: Dp = 18.dp,
  enableRenderEffect: Boolean = LiquidGlassConfig.enableRenderEffect,
  content: @Composable BoxScope.() -> Unit
) {
  val useNativeBlur = LiquidGlassConfig.isRenderEffectActive(enableRenderEffect)
  val density = LocalDensity.current
  val cachedRenderEffect = remember(useNativeBlur, blurRadius, density) {
    if (useNativeBlur && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
      val radiusPx = with(density) { blurRadius.toPx() }.coerceAtLeast(1f)
      RenderEffect
        .createBlurEffect(radiusPx, radiusPx, Shader.TileMode.CLAMP)
        .asComposeRenderEffect()
    } else {
      null
    }
  }

  Box(
    modifier = modifier.liquidGlass(
      shape = shape,
      style = style,
      elevation = elevation,
      rimWidth = rimWidth
    )
  ) {
    Box(
      modifier = Modifier
        .matchParentSize()
        .graphicsLayer {
          if (cachedRenderEffect != null) {
            renderEffect = cachedRenderEffect
          }
        }
        .drawBehind {
          val radius = (size.maxDimension * 1.1f).coerceAtLeast(1f)
          drawRect(
            brush = Brush.radialGradient(
              colorStops = arrayOf(
                0.0f to style.ambientGlowColor,
                0.72f to Color.Transparent
              ),
              center = Offset(size.width * 0.22f, 0f),
              radius = radius
            )
          )
        }
    )

    content()
  }
}

@Composable
fun LiquidGlassPill(
  selected: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  accentTint: Color = MaterialTheme.colorScheme.primary,
  content: @Composable BoxScope.() -> Unit
) {
  val isDark = LocalIsDarkTheme.current
  val shape = RoundedCornerShape(999.dp)
  val style = if (selected) {
    LiquidGlassStyle(
      topTint = accentTint.copy(alpha = if (isDark) 0.90f else 0.92f),
      bottomTint = accentTint.copy(alpha = if (isDark) 0.74f else 0.80f),
      sheenColor = Color.White.copy(alpha = 0.24f),
      rimStartColor = Color.White.copy(alpha = 0.72f),
      rimMidColor = Color.White.copy(alpha = 0.20f),
      rimEndColor = accentTint.copy(alpha = 0.35f),
      ambientGlowColor = accentTint.copy(alpha = 0.35f),
      shadowColor = accentTint.copy(alpha = if (isDark) 0.40f else 0.28f)
    )
  } else {
    defaultLiquidGlassStyle(isDark = isDark, accentTint = accentTint, elevated = false)
  }

  Box(
    modifier = modifier
      .bounceClick(haptic = GlassHapticType.TICK, onClick = onClick)
      .liquidGlass(
        shape = shape,
        style = style,
        elevation = if (selected) 10.dp else 5.dp,
        rimWidth = 0.8.dp
      )
      .padding(horizontal = 14.dp, vertical = 8.dp),
    contentAlignment = Alignment.Center,
    content = content
  )
}

fun Modifier.backdropBlurIfSupported(
  blurRadiusPx: Float,
  enableRenderEffect: Boolean = LiquidGlassConfig.enableRenderEffect
): Modifier {
  if (blurRadiusPx <= 0.5f || !LiquidGlassConfig.isRenderEffectActive(enableRenderEffect)) {
    return this
  }
  return this.graphicsLayer {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
      renderEffect = RenderEffect
        .createBlurEffect(blurRadiusPx, blurRadiusPx, Shader.TileMode.CLAMP)
        .asComposeRenderEffect()
    }
  }
}

/**
 * 柔和三点液态极光氛围底色，为前景 Liquid Glass 悬浮卡片提供通透的光学折射层次。
 */
@Composable
fun AmbientGlassBackground(
  modifier: Modifier = Modifier,
  content: @Composable BoxScope.() -> Unit
) {
  val isDark = LocalIsDarkTheme.current
  val primary = MaterialTheme.colorScheme.primary
  val secondary = MaterialTheme.colorScheme.secondary
  val tertiary = MaterialTheme.colorScheme.tertiary
  val background = MaterialTheme.colorScheme.background

  Box(
    modifier = modifier
      .fillMaxSize()
      .background(background)
      .drawBehind {
        // 左上冰青光晕
        drawCircle(
          brush = Brush.radialGradient(
            colorStops = arrayOf(
              0.0f to primary.copy(alpha = if (isDark) 0.28f else 0.19f),
              0.68f to Color.Transparent
            ),
            center = Offset(size.width * 0.14f, size.height * 0.08f),
            radius = size.width * 0.85f
          ),
          radius = size.width * 0.85f,
          center = Offset(size.width * 0.14f, size.height * 0.08f)
        )
        // 右上柔和靛紫折射光晕
        drawCircle(
          brush = Brush.radialGradient(
            colorStops = arrayOf(
              0.0f to secondary.copy(alpha = if (isDark) 0.22f else 0.14f),
              0.70f to Color.Transparent
            ),
            center = Offset(size.width * 0.92f, size.height * 0.20f),
            radius = size.width * 0.72f
          ),
          radius = size.width * 0.72f,
          center = Offset(size.width * 0.92f, size.height * 0.20f)
        )
        // 底部柔和青绿氛围光，托起悬浮液态玻璃胶囊栏
        drawCircle(
          brush = Brush.radialGradient(
            colorStops = arrayOf(
              0.0f to tertiary.copy(alpha = if (isDark) 0.18f else 0.12f),
              0.72f to Color.Transparent
            ),
            center = Offset(size.width * 0.50f, size.height * 0.96f),
            radius = size.width * 0.78f
          ),
          radius = size.width * 0.78f,
          center = Offset(size.width * 0.50f, size.height * 0.96f)
        )
      },
    content = content
  )
}
