package com.example.ui.screens

import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.BatteryAlert
import androidx.compose.material.icons.rounded.CellTower
import androidx.compose.material.icons.rounded.FlashlightOff
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Sos
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.UserProfile
import com.example.data.nearby.NearbyWalkieMeshManager
import com.example.data.nearby.OfflineMeshMessage
import com.example.ui.components.SoftElevatedCard
import com.example.ui.theme.ErrorRose
import com.example.ui.theme.SuccessEmerald
import com.example.ui.theme.rememberAppStrings
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NearbyWalkieTalkieScreen(
    currentUser: UserProfile,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val strings = rememberAppStrings()
    val manager = remember(context) { NearbyWalkieMeshManager(context.applicationContext) }

    DisposableEffect(manager) {
        onDispose { manager.dispose() }
    }

    val isMeshActive by manager.isMeshActive.collectAsStateWithLifecycle()
    val peers by manager.peers.collectAsStateWithLifecycle()
    val messages by manager.messages.collectAsStateWithLifecycle()
    val activeSosAlert by manager.activeSosAlert.collectAsStateWithLifecycle()
    val isTalkingPtt by manager.isTalkingPtt.collectAsStateWithLifecycle()
    val incomingVoiceSpeaker by manager.incomingVoiceSpeaker.collectAsStateWithLifecycle()
    val isTorchStrobeActive by manager.isTorchStrobeActive.collectAsStateWithLifecycle()
    val statusMessage by manager.statusMessage.collectAsStateWithLifecycle()

    var hasPermissions by remember {
        mutableStateOf(NearbyWalkieMeshManager.hasNearbyPermissions(context))
    }
    var draftText by remember { mutableStateOf("") }
    var showSosDialog by remember { mutableStateOf(false) }
    var sosNoteInput by remember { mutableStateOf("") }

    val listState = rememberLazyListState()
    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    val permissionsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) {
        hasPermissions = NearbyWalkieMeshManager.hasNearbyPermissions(context)
        if (hasPermissions && !isMeshActive) {
            manager.startMesh(currentUser.name)
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            manager.sendPhoto(currentUser.uid, currentUser.name, uri)
        }
    }

    val connectedCount = peers.count { it.isConnected }
    val discoveredCount = peers.count { !it.isConnected }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("nearby_back_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = strings.backToChatsDesc,
                        )
                    }
                },
                title = {
                    Column {
                        Text(
                            text = strings.nearbyMeshScreenTitle,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "${strings.nearbyPeersConnectedLabel}: $connectedCount • ${strings.nearbyPeersDiscoveredLabel}: $discoveredCount",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (connectedCount > 0) SuccessEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = { manager.toggleTorchStrobe() },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("sos_torch_toggle_button"),
                    ) {
                        Icon(
                            imageVector = if (isTorchStrobeActive) Icons.Rounded.FlashlightOn else Icons.Rounded.FlashlightOff,
                            contentDescription = if (isTorchStrobeActive) strings.sosTorchStrobeOn else strings.sosTorchStrobeOff,
                            tint = if (isTorchStrobeActive) ErrorRose else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Button(
                        onClick = { showSosDialog = true },
                        colors = ButtonDefaults.buttonColors(containerColor = ErrorRose),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .padding(end = 8.dp)
                            .height(40.dp)
                            .testTag("sos_beacon_button"),
                    ) {
                        Icon(Icons.Rounded.Sos, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                },
            )
        },
        bottomBar = {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 4.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .imePadding()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    // Push-to-Talk Walkie-Talkie Hold Bar
                    val pttColor = if (isTalkingPtt) ErrorRose else MaterialTheme.colorScheme.primary
                    Surface(
                        color = pttColor,
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                            .pointerInput(connectedCount, hasPermissions) {
                                awaitEachGesture {
                                    awaitFirstDown(requireUnconsumed = false)
                                    manager.startPushToTalk()
                                    waitForUpOrCancellation()
                                    manager.stopPushToTalk()
                                }
                            }
                            .testTag("walkie_ptt_hold_button"),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxSize(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            Icon(
                                imageVector = if (isTalkingPtt) Icons.Rounded.GraphicEq else Icons.Rounded.Mic,
                                contentDescription = null,
                                tint = Color.White,
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = if (isTalkingPtt) strings.nearbySpeakingNow else strings.nearbyHoldToTalk,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        IconButton(
                            onClick = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            enabled = connectedCount > 0,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("nearby_send_photo_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PhotoLibrary,
                                contentDescription = strings.nearbySendPhotoAction,
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                        OutlinedTextField(
                            value = draftText,
                            onValueChange = { draftText = it.take(800) },
                            placeholder = {
                                Text(
                                    strings.nearbyMeshChatPlaceholder,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            },
                            maxLines = 3,
                            shape = RoundedCornerShape(22.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("nearby_chat_input"),
                        )
                        IconButton(
                            onClick = {
                                if (draftText.isNotBlank()) {
                                    manager.sendTextMessage(currentUser.uid, currentUser.name, draftText)
                                    draftText = ""
                                }
                            },
                            enabled = draftText.isNotBlank() && isMeshActive,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(
                                    if (draftText.isNotBlank() && isMeshActive) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.surfaceVariant
                                    }
                                )
                                .testTag("nearby_send_text_button"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Send,
                                contentDescription = strings.sendMessageDesc,
                                tint = if (draftText.isNotBlank() && isMeshActive) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (!hasPermissions) {
                SoftElevatedCard(
                    modifier = Modifier.fillMaxWidth(),
                    containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = strings.nearbyPermissionsTitle,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = strings.nearbyPermissionsBody,
                            style = MaterialTheme.typography.bodySmall,
                        )
                        Button(
                            onClick = {
                                permissionsLauncher.launch(NearbyWalkieMeshManager.requiredRuntimePermissions())
                            },
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("nearby_grant_permissions_button"),
                        ) {
                            Text(strings.nearbyGrantPermissionsBtn)
                        }
                    }
                }
            }

            // SOS Alert Banner when received
            activeSosAlert?.let { sos ->
                Surface(
                    color = ErrorRose,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("sos_incoming_banner"),
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WarningAmber,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(28.dp),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${strings.sosAlertBannerTitle} • ${sos.senderName}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                            )
                            Text(
                                text = sos.text,
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White,
                            )
                            sos.batteryPercent?.let { bat ->
                                Text(
                                    text = "Battery: $bat% • Hops: ${sos.hopCount}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.9f),
                                )
                            }
                        }
                        TextButton(onClick = manager::dismissSosAlert) {
                            Text(strings.sosDismissAlert, color = Color.White, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // Incoming Walkie-Talkie Audio Indicator
            incomingVoiceSpeaker?.let { speaker ->
                Surface(
                    color = SuccessEmerald.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, SuccessEmerald),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = SuccessEmerald)
                        Text(
                            text = "${strings.nearbyReceivingVoice}: $speaker",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = SuccessEmerald,
                        )
                    }
                }
            }

            // Mesh Control & Connected Peers Row
            SoftElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (isMeshActive) SuccessEmerald.copy(alpha = 0.18f)
                                        else MaterialTheme.colorScheme.primaryContainer
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CellTower,
                                    contentDescription = null,
                                    tint = if (isMeshActive) SuccessEmerald else MaterialTheme.colorScheme.primary,
                                )
                            }
                            Column {
                                Text(
                                    text = if (isMeshActive) strings.activeLabel else strings.freeOfflineBadge,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = statusMessage ?: if (peers.isEmpty()) strings.nearbyNoPeersHint else "${peers.size} peers in range",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }

                        if (isMeshActive) {
                            OutlinedButton(
                                onClick = manager::stopMesh,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("nearby_stop_mesh_button"),
                            ) {
                                Text(strings.nearbyStopMeshBtn)
                            }
                        } else {
                            Button(
                                onClick = {
                                    if (hasPermissions) {
                                        manager.startMesh(currentUser.name)
                                    } else {
                                        permissionsLauncher.launch(NearbyWalkieMeshManager.requiredRuntimePermissions())
                                    }
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("nearby_start_mesh_button"),
                            ) {
                                Text(strings.nearbyStartMeshBtn)
                            }
                        }
                    }

                    if (peers.isNotEmpty()) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(peers, key = { it.endpointId }) { peer ->
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = if (peer.isConnected) {
                                        SuccessEmerald.copy(alpha = 0.14f)
                                    } else {
                                        MaterialTheme.colorScheme.surfaceVariant
                                    },
                                    border = BorderStroke(
                                        1.dp,
                                        if (peer.isConnected) SuccessEmerald else MaterialTheme.colorScheme.outlineVariant,
                                    ),
                                ) {
                                    Text(
                                        text = if (peer.isConnected) "● ${peer.endpointName}" else "◌ ${peer.endpointName}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (peer.isConnected) SuccessEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Offline Mesh Messages Feed
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .testTag("nearby_messages_list"),
                contentPadding = PaddingValues(vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(messages, key = { it.id }) { msg ->
                    OfflineMeshMessageBubble(message = msg)
                }
            }
        }
    }

    if (showSosDialog) {
        AlertDialog(
            onDismissRequest = { showSosDialog = false },
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Rounded.Sos, contentDescription = null, tint = ErrorRose)
                    Text(strings.sosConfirmTitle, fontWeight = FontWeight.Bold)
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(strings.sosConfirmBody, style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(
                        value = sosNoteInput,
                        onValueChange = { sosNoteInput = it.take(180) },
                        placeholder = { Text(strings.sosNotePlaceholder) },
                        maxLines = 3,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("sos_note_input"),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showSosDialog = false
                        if (!isMeshActive && hasPermissions) {
                            manager.startMesh(currentUser.name)
                        }
                        manager.sendSosBeacon(currentUser.uid, currentUser.name, sosNoteInput)
                        sosNoteInput = ""
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ErrorRose),
                    modifier = Modifier.testTag("sos_confirm_send_button"),
                ) {
                    Text(strings.sosSendNowAction)
                }
            },
            dismissButton = {
                TextButton(onClick = { showSosDialog = false }) {
                    Text(strings.cancel)
                }
            },
        )
    }
}

@Composable
private fun OfflineMeshMessageBubble(message: OfflineMeshMessage) {
    val timeText = remember(message.timestampMs) {
        SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date(message.timestampMs))
    }
    val imgBitmap = remember(message.id, message.imageBytes) {
        message.imageBytes?.let { bytes ->
            runCatching { BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap() }.getOrNull()
        }
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (message.isMine) Arrangement.End else Arrangement.Start,
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = when {
                message.isSos -> ErrorRose
                message.isMine -> MaterialTheme.colorScheme.primary
                else -> MaterialTheme.colorScheme.surfaceVariant
            },
            modifier = Modifier.widthIn(max = 290.dp),
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (message.isSos) {
                        Icon(
                            Icons.Rounded.WarningAmber,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                    Text(
                        text = message.senderName,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (message.isMine || message.isSos) Color.White else MaterialTheme.colorScheme.primary,
                    )
                    if (message.hopCount > 0) {
                        Text(
                            text = "• Hop ${message.hopCount}",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (message.isMine || message.isSos) Color.White.copy(alpha = 0.8f) else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                if (imgBitmap != null) {
                    Image(
                        bitmap = imgBitmap,
                        contentDescription = message.text,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(170.dp)
                            .clip(RoundedCornerShape(12.dp)),
                    )
                } else {
                    Text(
                        text = message.text,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (message.isMine || message.isSos) Color.White else MaterialTheme.colorScheme.onSurface,
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = timeText,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (message.isMine || message.isSos) Color.White.copy(alpha = 0.78f) else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    message.batteryPercent?.let { bat ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Icon(
                                Icons.Rounded.BatteryAlert,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(12.dp),
                            )
                            Text(
                                text = "$bat%",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                            )
                        }
                    }
                }
            }
        }
    }
}
