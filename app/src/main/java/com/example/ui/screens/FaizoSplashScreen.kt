package com.example.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R

internal const val SPLASH_DURATION_MS = 4300L
internal const val SPLASH_CAPTION_TEXT = "Faizoworld Powered by ZenthioniX"

private val SplashNightTop = Color(0xFF070D1F)
private val SplashNightMid = Color(0xFF101D40)
private val SplashNightBottom = Color(0xFF1A2B5E)
private val SplashAmbientCyan = Color(0xFF38BDF8)
private val SplashAmbientViolet = Color(0xFF818CF8)
private val SplashCaptionColor = Color(0xFFE2E8F0)

@Composable
fun FaizoSplashScreen(
    modifier: Modifier = Modifier,
) {
    var entered by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        entered = true
    }

    val entranceAlpha by animateFloatAsState(
        targetValue = if (entered) 1f else 0f,
        animationSpec = tween(durationMillis = 700, easing = FastOutSlowInEasing),
        label = "splash_entrance_alpha",
    )
    val entranceScale by animateFloatAsState(
        targetValue = if (entered) 1f else 0.86f,
        animationSpec = tween(durationMillis = 800, easing = FastOutSlowInEasing),
        label = "splash_entrance_scale",
    )

    val captionAlpha by animateFloatAsState(
        targetValue = if (entered) 1f else 0f,
        animationSpec = tween(durationMillis = 850, delayMillis = 250, easing = FastOutSlowInEasing),
        label = "splash_caption_alpha",
    )

    val infiniteTransition = rememberInfiniteTransition(label = "splash_float_loop")
    val floatOffsetDp by infiniteTransition.animateFloat(
        initialValue = -7f,
        targetValue = 7f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "splash_float_y",
    )
    val glowAlpha by infiniteTransition.animateFloat(
        initialValue = 0.24f,
        targetValue = 0.42f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2400, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "splash_glow_pulse",
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        SplashNightTop,
                        SplashNightMid,
                        SplashNightBottom,
                    )
                )
            )
            .drawBehind {
                val center = Offset(x = size.width / 2f, y = size.height * 0.45f)
                val radius = size.minDimension * 0.44f
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            SplashAmbientCyan.copy(alpha = glowAlpha),
                            SplashAmbientViolet.copy(alpha = glowAlpha * 0.45f),
                            Color.Transparent,
                        ),
                        center = center,
                        radius = radius,
                    ),
                    radius = radius,
                    center = center,
                )
            }
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 28.dp)
            .testTag("faizo_splash_screen"),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Image(
                painter = painterResource(id = R.drawable.ic_faizo_logo_mark),
                contentDescription = stringResource(id = R.string.app_name),
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .size(188.dp)
                    .offset(y = floatOffsetDp.dp)
                    .scale(entranceScale)
                    .alpha(entranceAlpha)
                    .testTag("splash_logo_mark"),
            )

            Spacer(modifier = Modifier.height(28.dp))

            Text(
                text = stringResource(id = R.string.splash_powered_caption),
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 0.75.sp,
                    lineHeight = 24.sp,
                ),
                color = SplashCaptionColor,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .alpha(captionAlpha)
                    .offset(y = (floatOffsetDp * 0.25f).dp)
                    .testTag("splash_caption_text"),
            )
        }
    }
}
