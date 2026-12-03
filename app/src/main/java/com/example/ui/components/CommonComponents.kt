package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.firebase.PhoneAndLookupUtils
import com.example.data.media.ChatImageCodec
import com.example.ui.theme.AvatarColors
import com.example.ui.theme.rememberAppStrings
import com.google.firebase.Timestamp
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private val PresenceOnlineGreen = Color(0xFF10B981)
private val PresenceOfflineSlate = Color(0xFF94A3B8)

@Composable
fun AnimatedTypingDots(
    color: Color,
    dotSize: Dp = 5.dp,
    modifier: Modifier = Modifier,
) {
    val transition = rememberInfiniteTransition(label = "typing_dots_transition")
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        for (index in 0..2) {
            val phase by transition.animateFloat(
                initialValue = 0f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(
                        durationMillis = 600,
                        delayMillis = index * 140,
                        easing = LinearEasing,
                    ),
                    repeatMode = RepeatMode.Reverse,
                ),
                label = "typing_dot_$index",
            )
            Box(
                modifier = Modifier
                    .size(dotSize)
                    .graphicsLayer {
                        alpha = 0.35f + (0.65f * phase)
                        translationY = -3f * phase
                    }
                    .clip(CircleShape)
                    .background(color)
            )
        }
    }
}

@Composable
fun PresenceStatusDot(
    isOnline: Boolean,
    size: Dp = 10.dp,
    borderWidth: Dp = 0.dp,
    borderColor: Color = MaterialTheme.colorScheme.surface,
    modifier: Modifier = Modifier,
) {
    val strings = rememberAppStrings()
    val dotColor = if (isOnline) PresenceOnlineGreen else PresenceOfflineSlate
    val statusDescription = if (isOnline) strings.onlineLabel else strings.offlineLabel
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(dotColor)
            .then(
                if (borderWidth > 0.dp) {
                    Modifier.border(width = borderWidth, color = borderColor, shape = CircleShape)
                } else {
                    Modifier
                }
            )
            .semantics { contentDescription = statusDescription }
    )
}

@Composable
fun rememberDecodedBase64Image(data: String?): ImageBitmap? {
    if (data.isNullOrBlank() || ChatImageCodec.isRemoteUrl(data)) return null
    val cached = remember(data) { ChatImageCodec.getCachedImageBitmap(data) }
    val image by produceState(initialValue = cached, key1 = data) {
        value = cached ?: ChatImageCodec.decodeBase64ToImageBitmapCached(data)
    }
    return image
}

@Composable
fun UserAvatar(
    name: String,
    colorIndex: Long,
    isGroup: Boolean = false,
    size: Dp = 48.dp,
    isOnline: Boolean? = null,
    avatarData: String? = null,
    modifier: Modifier = Modifier,
) {
    val safeIndex = ((colorIndex % AvatarColors.size) + AvatarColors.size).toInt() % AvatarColors.size
    val baseColor = AvatarColors[safeIndex]
    val brush = remember(baseColor) {
        Brush.linearGradient(colors = listOf(baseColor, baseColor.copy(alpha = 0.78f)))
    }
    val isRemoteUrl = remember(avatarData) { ChatImageCodec.isRemoteUrl(avatarData) }
    val localBitmap = rememberDecodedBase64Image(if (!isRemoteUrl) avatarData else null)

    Box(modifier = modifier.size(size)) {
        Box(
            modifier = Modifier
                .size(size)
                .clip(CircleShape)
                .background(brush),
            contentAlignment = Alignment.Center,
        ) {
            if (isGroup) {
                Icon(
                    imageVector = Icons.Rounded.Groups,
                    contentDescription = name.ifBlank { "Group avatar" },
                    tint = Color.White,
                    modifier = Modifier.size(size * 0.54f),
                )
            } else {
                Text(
                    text = PhoneAndLookupUtils.initialsForName(name),
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = (size.value * 0.36f).sp,
                )
            }

            if (isRemoteUrl && !avatarData.isNullOrBlank()) {
                AsyncImage(
                    model = avatarData,
                    contentDescription = name.ifBlank { "Avatar" },
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(CircleShape),
                )
            } else if (localBitmap != null) {
                Image(
                    bitmap = localBitmap,
                    contentDescription = name.ifBlank { "Avatar" },
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(CircleShape),
                )
            }
        }

        if (isOnline != null) {
            val dotSize = (size * 0.28f).coerceIn(10.dp, 15.dp)
            PresenceStatusDot(
                isOnline = isOnline,
                size = dotSize,
                borderWidth = 2.dp,
                borderColor = MaterialTheme.colorScheme.surface,
                modifier = Modifier.align(Alignment.BottomEnd),
            )
        }
    }
}

@Composable
fun SoftElevatedCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(20.dp)
    val borderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
    val border = remember(borderColor) { BorderStroke(1.dp, borderColor) }

    if (onClick != null) {
        Surface(
            onClick = onClick,
            modifier = modifier,
            shape = shape,
            color = containerColor,
            tonalElevation = 1.dp,
            shadowElevation = 0.dp,
            border = border,
        ) {
            Column(content = content)
        }
    } else {
        Surface(
            modifier = modifier,
            shape = shape,
            color = containerColor,
            tonalElevation = 1.dp,
            shadowElevation = 0.dp,
            border = border,
        ) {
            Column(content = content)
        }
    }
}

@Composable
fun UnreadBadge(
    count: Int,
    modifier: Modifier = Modifier,
) {
    if (count <= 0) return
    val label = if (count > 99) "99+" else count.toString()
    Box(
        modifier = modifier
            .defaultMinSize(minWidth = 22.dp, minHeight = 22.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.secondary)
            .padding(horizontal = 6.dp, vertical = 2.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = MaterialTheme.colorScheme.onSecondary,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
        )
    }
}

private val timeOnlyFormatter = object : ThreadLocal<SimpleDateFormat>() {
    override fun initialValue(): SimpleDateFormat = SimpleDateFormat("h:mm a", Locale.getDefault())
}

private val dayMonthFormatter = object : ThreadLocal<SimpleDateFormat>() {
    override fun initialValue(): SimpleDateFormat = SimpleDateFormat("d MMM", Locale.getDefault())
}

private val calendarPairThreadLocal = object : ThreadLocal<Pair<Calendar, Calendar>>() {
    override fun initialValue(): Pair<Calendar, Calendar> =
        Calendar.getInstance() to Calendar.getInstance()
}

fun formatRelativeTime(timestamp: Timestamp?, isBangla: Boolean = false): String {
    if (timestamp == null) return ""
    val msgMillis = timestamp.seconds * 1000L + timestamp.nanoseconds / 1_000_000L
    val nowMillis = System.currentTimeMillis()
    val diffMillis = (nowMillis - msgMillis).coerceAtLeast(0L)
    val minutes = diffMillis / 60_000L

    return when {
        minutes < 1 -> if (isBangla) "এখন" else "Now"
        minutes < 60 -> if (isBangla) "${minutes}মি" else "${minutes}m"
        else -> {
            val pair = calendarPairThreadLocal.get() ?: (Calendar.getInstance() to Calendar.getInstance())
            val calDate = pair.first
            val calNow = pair.second
            calDate.timeInMillis = msgMillis
            calNow.timeInMillis = nowMillis
            val sameDay = calDate.get(Calendar.YEAR) == calNow.get(Calendar.YEAR) &&
                calDate.get(Calendar.DAY_OF_YEAR) == calNow.get(Calendar.DAY_OF_YEAR)
            val date = Date(msgMillis)
            if (sameDay) {
                timeOnlyFormatter.get()?.format(date).orEmpty()
            } else {
                dayMonthFormatter.get()?.format(date).orEmpty()
            }
        }
    }
}

@Composable
fun DeveloperWatermarkBadge(
    modifier: Modifier = Modifier,
) {
    val prefix = stringResource(R.string.developer_credit_prefix)
    val brandName = stringResource(R.string.developer_brand_name)
    val label = buildAnnotatedString {
        withStyle(
            SpanStyle(
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.Medium,
            )
        ) {
            append("$prefix ")
        }
        withStyle(
            SpanStyle(
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold,
            )
        ) {
            append(brandName)
        }
    }

    Surface(
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.56f),
        tonalElevation = 1.dp,
        border = BorderStroke(
            width = 1.dp,
            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.22f),
        ),
        modifier = modifier
            .semantics(mergeDescendants = true) {
                contentDescription = "$prefix $brandName"
            }
            .testTag("developer_watermark_badge"),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary),
            )
            Spacer(Modifier.width(7.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
            )
        }
    }
}

@Composable
fun AuthFeedbackBanner(
    message: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = MaterialTheme.colorScheme.error.copy(alpha = 0.11f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.28f)),
        shape = RoundedCornerShape(14.dp),
        modifier = modifier
            .fillMaxWidth()
            .testTag("auth_error_banner"),
    ) {
        Text(
            text = message,
            color = MaterialTheme.colorScheme.error,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(14.dp),
        )
    }
}
