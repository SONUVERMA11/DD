package com.sonu.dd.feature.splash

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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sonu.dd.core.ui.theme.DDThemeColors
import kotlinx.coroutines.delay
import kotlin.math.cos
import kotlin.math.sin

/**
 * Launch screen: slow-drifting colour wash, a gradient app mark that springs in,
 * the name letter-spaced into place and a thin capsule progress. 1.5 s in total.
 */
@Composable
fun SplashScreen(onFinished: () -> Unit) {
    val colors = DDThemeColors.current
    var markVisible by remember { mutableStateOf(false) }
    var textVisible by remember { mutableStateOf(false) }
    var footerVisible by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        delay(80)
        markVisible = true
        delay(380)
        textVisible = true
        delay(250)
        footerVisible = true
        delay(850)
        onFinished()
    }

    val drift = rememberInfiniteTransition(label = "drift")
    val t by drift.animateFloat(0f, 1f, infiniteRepeatable(tween(9000, easing = LinearEasing)), label = "t")
    val sweep by drift.animateFloat(-0.4f, 1.4f, infiniteRepeatable(tween(1400, easing = FastOutSlowInEasing), RepeatMode.Restart), label = "sweep")
    val shine by drift.animateFloat(-1.2f, 2.2f, infiniteRepeatable(tween(2600, easing = FastOutSlowInEasing)), label = "shine")

    val markScale by animateFloatAsState(
        if (markVisible) 1f else 0.6f,
        spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = 260f), label = "ms",
    )
    val markAlpha by animateFloatAsState(if (markVisible) 1f else 0f, tween(450), label = "ma")
    val textAlpha by animateFloatAsState(if (textVisible) 1f else 0f, tween(600), label = "ta")
    val textRise by animateFloatAsState(if (textVisible) 0f else 14f, tween(600, easing = FastOutSlowInEasing), label = "tr")
    val letterSpacing by animateFloatAsState(if (textVisible) -0.5f else 6f, tween(900, easing = FastOutSlowInEasing), label = "ls")
    val footerAlpha by animateFloatAsState(if (footerVisible) 1f else 0f, tween(600), label = "fa")

    val accent = colors.accent
    val secondary = colors.accentSecondary

    Box(Modifier.fillMaxSize().background(colors.background), contentAlignment = Alignment.Center) {
        // Soft colour wash drifting behind everything
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val a = t * 2f * Math.PI.toFloat()
            fun blob(color: Color, cx: Float, cy: Float, r: Float, alpha: Float) {
                drawCircle(
                    brush = Brush.radialGradient(listOf(color.copy(alpha = alpha), Color.Transparent), center = Offset(cx, cy), radius = r),
                    radius = r, center = Offset(cx, cy),
                )
            }
            blob(accent, w * 0.3f + cos(a) * w * 0.08f, h * 0.35f + sin(a) * h * 0.05f, w * 0.75f, if (colors.isDark) 0.28f else 0.18f)
            blob(secondary, w * 0.78f + cos(a + 2f) * w * 0.07f, h * 0.62f + sin(a + 2f) * h * 0.05f, w * 0.65f, if (colors.isDark) 0.22f else 0.14f)
            blob(accent, w * 0.6f + sin(a * 0.7f) * w * 0.1f, h * 0.9f, w * 0.5f, if (colors.isDark) 0.14f else 0.08f)
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            // App mark
            Box(
                Modifier
                    .scale(markScale)
                    .alpha(markAlpha)
                    .size(112.dp)
                    .shadow(28.dp, RoundedCornerShape(32.dp), ambientColor = accent.copy(alpha = 0.5f), spotColor = accent.copy(alpha = 0.6f))
                    .clip(RoundedCornerShape(32.dp))
                    .background(Brush.linearGradient(listOf(accent, secondary), start = Offset(0f, 0f), end = Offset(300f, 340f)))
                    .border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(32.dp)),
                contentAlignment = Alignment.Center,
            ) {
                // Moving highlight
                Box(
                    Modifier.fillMaxSize().background(
                        Brush.linearGradient(
                            listOf(Color.Transparent, Color.White.copy(alpha = 0.22f), Color.Transparent),
                            start = Offset(shine * 300f, 0f), end = Offset(shine * 300f + 140f, 340f),
                        ),
                    ),
                )
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        "DD", color = Color.White,
                        style = MaterialTheme.typography.displayLarge.copy(fontSize = 46.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-3).sp),
                    )
                    Icon(
                        Icons.Rounded.ArrowDownward, null, tint = Color.White.copy(alpha = 0.95f),
                        modifier = Modifier.size(22.dp).offset(x = (-2).dp, y = (-6).dp),
                    )
                }
            }

            Spacer(Modifier.height(30.dp))

            Text(
                "Deep Downloader",
                style = MaterialTheme.typography.headlineLarge.copy(letterSpacing = letterSpacing.sp),
                color = colors.onBackground,
                modifier = Modifier.alpha(textAlpha).offset(y = textRise.dp),
            )
            Spacer(Modifier.height(6.dp))
            Text(
                "Every index. One search.",
                style = MaterialTheme.typography.bodyLarge,
                color = colors.textSecondary,
                modifier = Modifier.alpha(textAlpha).offset(y = textRise.dp),
            )

            Spacer(Modifier.height(44.dp))

            // Capsule progress
            Box(
                Modifier.alpha(footerAlpha).width(132.dp).height(4.dp).clip(RoundedCornerShape(2.dp))
                    .background(colors.surfaceVariant),
            ) {
                Box(
                    Modifier.fillMaxHeight().fillMaxWidth(0.4f).offset(x = (132 * sweep).dp).clip(RoundedCornerShape(2.dp))
                        .background(Brush.horizontalGradient(listOf(accent, secondary))),
                )
            }
            Spacer(Modifier.height(12.dp))
            Text(
                "Starting the download engine",
                style = MaterialTheme.typography.labelMedium, color = colors.textTertiary,
                modifier = Modifier.alpha(footerAlpha),
            )
        }

        Column(
            Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 28.dp).alpha(footerAlpha),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text("Made by Sonu Verma", style = MaterialTheme.typography.labelMedium, color = colors.textSecondary)
            Text("Free · open source · no ads", style = MaterialTheme.typography.labelSmall, color = colors.textTertiary)
        }
    }
}
