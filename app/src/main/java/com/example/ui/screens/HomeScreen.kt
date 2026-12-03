package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.CellTower
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.PersonSearch
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.UserProfile
import com.example.ui.components.HomePrayerTimesSection
import com.example.ui.components.HomeWeatherSolarSection
import com.example.ui.components.SoftElevatedCard
import com.example.ui.components.UserAvatar
import com.example.ui.theme.SuccessEmerald
import com.example.ui.theme.rememberAppStrings

@Composable
fun HomeScreen(
    user: UserProfile,
    unreadCount: Int,
    onOpenGroupChats: () -> Unit,
    onOpenFindFriends: () -> Unit,
    onOpenInviteOthers: () -> Unit,
    onOpenChatsTab: () -> Unit,
    onOpenNearbyWalkie: () -> Unit = {},
    onOpenSavedVault: () -> Unit = {},
    onOpenMyQr: () -> Unit = {},
    onOpenScanQr: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val strings = rememberAppStrings()
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 640.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                // Hero Welcome Banner
                SoftElevatedCard(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = onOpenChatsTab,
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(152.dp),
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_hero_bangladesh_1795277799002),
                            contentDescription = "FaizoWorld banner",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop,
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        listOf(
                                            MaterialTheme.colorScheme.primary.copy(alpha = 0.44f),
                                            MaterialTheme.colorScheme.primary.copy(alpha = 0.90f),
                                        )
                                    )
                                )
                                .padding(18.dp),
                        ) {
                            Surface(
                                color = Color.White.copy(alpha = 0.18f),
                                shape = RoundedCornerShape(50),
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .testTag("home_open_chats_pill"),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                ) {
                                    Text(
                                        text = if (strings.isBangla) "চ্যাট খুলুন" else "Open Chats",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = Color.White,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(14.dp),
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.align(Alignment.BottomStart),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                UserAvatar(
                                    name = user.name,
                                    colorIndex = user.avatarColorIndex,
                                    size = 52.dp,
                                    avatarData = user.avatarData,
                                )
                                Spacer(Modifier.width(14.dp))
                                Column {
                                    Text(
                                        text = "${strings.welcomePrefix} ${user.name}",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Rounded.VerifiedUser,
                                            contentDescription = strings.verifiedBdAccount,
                                            tint = Color(0xFF7DD3FC),
                                            modifier = Modifier.size(15.dp),
                                        )
                                        Spacer(Modifier.width(5.dp))
                                        Text(
                                            text = if (unreadCount > 0) {
                                                val unreadUnit = if (unreadCount == 1) strings.unreadSingle else strings.unreadPlural
                                                "${user.phoneNumber} • $unreadCount $unreadUnit"
                                            } else {
                                                "${user.phoneNumber} • ${strings.readyToChat}"
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = Color.White.copy(alpha = 0.94f),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item {
                HomeWeatherSolarSection()
            }

            item {
                HomePrayerTimesSection()
            }

            item {
                Text(
                    text = strings.featuresHeading,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }

            item {
                FeatureActionCard(
                    icon = Icons.Rounded.CellTower,
                    title = strings.nearbyMeshCardTitle,
                    subtitle = strings.nearbyMeshCardSubtitle,
                    badgeText = strings.freeOfflineBadge,
                    badgeColor = SuccessEmerald,
                    accentColor = Color(0xFF0EA5E9),
                    testTag = "feature_nearby_mesh_card",
                    onClick = onOpenNearbyWalkie,
                )
            }

            item {
                FeatureActionCard(
                    icon = Icons.Rounded.Bookmark,
                    title = strings.savedVaultTitle,
                    subtitle = strings.savedVaultSubtitle,
                    badgeText = strings.availableBadge,
                    badgeColor = MaterialTheme.colorScheme.primary,
                    accentColor = Color(0xFF7C3AED),
                    testTag = "feature_saved_vault_card",
                    onClick = onOpenSavedVault,
                )
            }

            item {
                SoftElevatedCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("feature_qr_connect_card"),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(50.dp)
                                    .clip(RoundedCornerShape(15.dp))
                                    .background(
                                        Brush.linearGradient(
                                            listOf(
                                                MaterialTheme.colorScheme.secondary.copy(alpha = 0.20f),
                                                MaterialTheme.colorScheme.secondary.copy(alpha = 0.08f),
                                            )
                                        )
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.QrCode2,
                                    contentDescription = strings.qrConnectCardTitle,
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(26.dp),
                                )
                            }
                            Spacer(Modifier.width(16.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = strings.qrConnectCardTitle,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Spacer(Modifier.height(3.dp))
                                Text(
                                    text = strings.qrConnectCardSubtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            OutlinedButton(
                                onClick = onOpenMyQr,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("home_my_qr_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.QrCode2,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(strings.myQrCodeBtn)
                            }
                            Button(
                                onClick = onOpenScanQr,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("home_scan_qr_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.QrCodeScanner,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(strings.scanQrCodeBtn)
                            }
                        }
                    }
                }
            }

            item {
                FeatureActionCard(
                    icon = Icons.Rounded.Groups,
                    title = strings.groupChatsTitle,
                    subtitle = strings.groupChatsSubtitle,
                    badgeText = strings.availableBadge,
                    badgeColor = SuccessEmerald,
                    accentColor = MaterialTheme.colorScheme.primary,
                    testTag = "feature_group_chats_card",
                    onClick = onOpenGroupChats,
                )
            }

            item {
                FeatureActionCard(
                    icon = Icons.Rounded.PersonSearch,
                    title = strings.findFriendsTitle,
                    subtitle = strings.findFriendsSubtitle,
                    badgeText = strings.availableBadge,
                    badgeColor = MaterialTheme.colorScheme.secondary,
                    accentColor = MaterialTheme.colorScheme.secondary,
                    testTag = "feature_find_friends_card",
                    onClick = onOpenFindFriends,
                )
            }

            item {
                FeatureActionCard(
                    icon = Icons.Rounded.Share,
                    title = strings.inviteOthersTitle,
                    subtitle = strings.inviteOthersSubtitle,
                    badgeText = strings.availableBadge,
                    badgeColor = MaterialTheme.colorScheme.secondary,
                    accentColor = MaterialTheme.colorScheme.primary,
                    testTag = "feature_invite_others_card",
                    onClick = onOpenInviteOthers,
                )
            }

            item {
                // About FaizoWorld Section
                SoftElevatedCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp, bottom = 12.dp),
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                ) {
                    Column(modifier = Modifier.padding(20.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Shield,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Text(
                                text = strings.aboutFaizoTitle,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = strings.aboutFaizoBody,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FeatureActionCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    badgeText: String,
    badgeColor: Color,
    accentColor: Color,
    testTag: String,
    onClick: () -> Unit,
) {
    SoftElevatedCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag),
        onClick = onClick,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(50.dp)
                    .clip(RoundedCornerShape(15.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(
                                accentColor.copy(alpha = 0.18f),
                                accentColor.copy(alpha = 0.08f),
                            )
                        )
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = accentColor,
                    modifier = Modifier.size(25.dp),
                )
            }

            Spacer(Modifier.width(16.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Surface(
                        color = badgeColor.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(50),
                    ) {
                        Text(
                            text = badgeText,
                            style = MaterialTheme.typography.labelSmall,
                            color = badgeColor,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Spacer(Modifier.width(8.dp))

            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                contentDescription = title,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}
