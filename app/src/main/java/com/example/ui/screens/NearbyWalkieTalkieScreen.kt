package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.BatteryAlert
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CellTower
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.FlashlightOff
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Sos
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.core.content.FileProvider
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
import androidx.compose.material3.Switch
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
import com.example.data.nearby.NearbyMeshPacket
import com.example.data.nearby.NearbyWalkieMeshManager
import com.example.data.nearby.OfflineMeshMessage
import com.example.ui.components.MorseSignalDialog
import com.example.ui.components.OfflineCompassRadarDialog
import com.example.ui.components.SoftElevatedCard
import com.example.ui.theme.ErrorRose
import com.example.ui.theme.SuccessEmerald
import com.example.ui.theme.rememberAppStrings
import java.io.File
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
    val activeFileTransferLabel by manager.activeFileTransferLabel.collectAsStateWithLifecycle()
    val statusMessage by manager.statusMessage.collectAsStateWithLifecycle()
    val cachedGpsCoords by manager.cachedGpsCoords.collectAsStateWithLifecycle()

    var hasPermissions by remember {
        mutableStateOf(NearbyWalkieMeshManager.hasNearbyPermissions(context))
    }
    var hasLocationPermission by remember {
        mutableStateOf(NearbyWalkieMeshManager.hasLocationPermission(context))
    }
    var includeGpsInSos by remember { mutableStateOf(true) }
    var draftText by remember { mutableStateOf("") }
    var showSosDialog by remember { mutableStateOf(false) }
    var sosNoteInput by remember { mutableStateOf("") }
    var showMorseDialog by remember { mutableStateOf(false) }
    var compassTargetMessage by remember { mutableStateOf<OfflineMeshMessage?>(null) }

    val listState = rememberLazyListState()
    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    LaunchedEffect(showSosDialog, compassTargetMessage, hasLocationPermission) {
        if ((showSosDialog || compassTargetMessage != null) && hasLocationPermission) {
            manager.refreshOfflineGpsPreview()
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

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) {
        hasLocationPermission = NearbyWalkieMeshManager.hasLocationPermission(context)
        if (hasLocationPermission) {
            includeGpsInSos = true
            manager.refreshOfflineGpsPreview()
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            manager.sendPhoto(currentUser.uid, currentUser.name, uri)
        }
    }

    val documentDropLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            manager.sendOfflineFile(currentUser.uid, currentUser.name, uri)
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
                        onClick = { showMorseDialog = true },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("morse_dialog_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Bolt,
                            contentDescription = strings.morseSignalAction,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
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
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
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
                        IconButton(
                            onClick = { documentDropLauncher.launch(arrayOf("*/*")) },
                            enabled = connectedCount > 0,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("nearby_send_file_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AttachFile,
                                contentDescription = strings.nearbySendFileAction,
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
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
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

                        if (sos.hasLocation()) {
                            val lat = sos.latitude!!
                            val lon = sos.longitude!!
                            val coordsText = NearbyMeshPacket.formatCoordinates(lat, lon)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Surface(
                                    color = Color.White.copy(alpha = 0.18f),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable {
                                            copyCoordsToClipboard(context, coordsText, strings.sosCoordsCopiedNotice)
                                        },
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.LocationOn,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Text(
                                            text = coordsText,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = Color.White,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.weight(1f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Icon(
                                            imageVector = Icons.Rounded.ContentCopy,
                                            contentDescription = null,
                                            tint = Color.White.copy(alpha = 0.85f),
                                            modifier = Modifier.size(14.dp),
                                        )
                                    }
                                }
                                Surface(
                                    color = Color.White,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .height(36.dp)
                                        .clickable { compassTargetMessage = sos }
                                        .testTag("sos_banner_radar_button"),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 9.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Explore,
                                            contentDescription = null,
                                            tint = ErrorRose,
                                            modifier = Modifier.size(15.dp),
                                        )
                                        Text(
                                            text = strings.compassRadarAction,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = ErrorRose,
                                        )
                                    }
                                }
                                Surface(
                                    color = Color.White,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .height(36.dp)
                                        .clickable {
                                            openSosLocationInMap(context, lat, lon, "SOS • ${sos.senderName}", strings.sosCoordsCopiedNotice)
                                        }
                                        .testTag("sos_banner_open_map_button"),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 9.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Map,
                                            contentDescription = null,
                                            tint = ErrorRose,
                                            modifier = Modifier.size(15.dp),
                                        )
                                        Text(
                                            text = strings.sosOpenInMapAction,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = ErrorRose,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            activeFileTransferLabel?.let { transferName ->
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            Icons.Rounded.AttachFile,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = "${strings.nearbyFileTransferring} $transferName",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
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
                    OfflineMeshMessageBubble(
                        message = msg,
                        onOpenRadar = { compassTargetMessage = msg },
                    )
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

                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.LocationOn,
                                    contentDescription = null,
                                    tint = if (hasLocationPermission) SuccessEmerald else MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp),
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = strings.sosAttachGpsTitle,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    Text(
                                        text = if (hasLocationPermission) {
                                            cachedGpsCoords?.let { (lat, lon) ->
                                                "GPS: ${NearbyMeshPacket.formatCoordinates(lat, lon)}"
                                            } ?: strings.sosGpsReadyLabel
                                        } else {
                                            strings.sosGpsPermissionMissing
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                if (hasLocationPermission) {
                                    Switch(
                                        checked = includeGpsInSos,
                                        onCheckedChange = { includeGpsInSos = it },
                                        modifier = Modifier.testTag("sos_include_gps_switch"),
                                    )
                                }
                            }
                            if (!hasLocationPermission) {
                                OutlinedButton(
                                    onClick = {
                                        locationPermissionLauncher.launch(NearbyWalkieMeshManager.locationPermissions())
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(44.dp)
                                        .testTag("sos_grant_location_button"),
                                ) {
                                    Icon(Icons.Rounded.LocationOn, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(strings.sosGrantGpsBtn)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showSosDialog = false
                        if (!isMeshActive && hasPermissions) {
                            manager.startMesh(currentUser.name)
                        }
                        manager.sendSosBeacon(
                            senderUid = currentUser.uid,
                            senderName = currentUser.name,
                            note = sosNoteInput,
                            includeGpsLocation = includeGpsInSos && hasLocationPermission,
                        )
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

    if (showMorseDialog) {
        MorseSignalDialog(onDismiss = { showMorseDialog = false })
    }

    compassTargetMessage?.takeIf { it.hasLocation() }?.let { targetMsg ->
        val lat = targetMsg.latitude ?: return@let
        val lon = targetMsg.longitude ?: return@let
        OfflineCompassRadarDialog(
            targetName = targetMsg.senderName,
            targetLat = lat,
            targetLon = lon,
            cachedMyCoords = cachedGpsCoords,
            hasLocationPermission = hasLocationPermission,
            onRequestLocationPermission = {
                locationPermissionLauncher.launch(NearbyWalkieMeshManager.locationPermissions())
            },
            onOpenInMap = {
                openSosLocationInMap(
                    context = context,
                    lat = lat,
                    lon = lon,
                    label = "SOS • ${targetMsg.senderName}",
                    copiedNotice = strings.sosCoordsCopiedNotice,
                )
            },
            onDismiss = { compassTargetMessage = null },
        )
    }
}

@Composable
private fun OfflineMeshMessageBubble(
    message: OfflineMeshMessage,
    onOpenRadar: () -> Unit,
) {
    val context = LocalContext.current
    val strings = rememberAppStrings()
    val timeText = remember(message.timestampMs) {
        SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date(message.timestampMs))
    }
    val imgBitmap = remember(message.id, message.imageBytes) {
        message.imageBytes?.let { bytes ->
            runCatching { BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap() }.getOrNull()
        }
    }
    val filePreviewBitmap = remember(message.id, message.localFilePath, message.mimeType) {
        if (message.hasFile() && message.mimeType?.startsWith("image/") == true) {
            runCatching { BitmapFactory.decodeFile(message.localFilePath)?.asImageBitmap() }.getOrNull()
        } else {
            null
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
                } else if (message.hasFile()) {
                    val filePath = message.localFilePath!!
                    val sizeLabel = formatBytesCompact(message.fileSizeBytes ?: 0L)
                    if (filePreviewBitmap != null) {
                        Image(
                            bitmap = filePreviewBitmap,
                            contentDescription = message.fileName ?: message.text,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(160.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { openNearbyDroppedFile(context, filePath, message.mimeType) },
                        )
                    }
                    Surface(
                        color = if (message.isMine) Color.White.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { openNearbyDroppedFile(context, filePath, message.mimeType) }
                            .testTag("nearby_file_card_${message.id}"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Description,
                                contentDescription = null,
                                tint = if (message.isMine) Color.White else MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp),
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = message.fileName ?: message.text,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (message.isMine) Color.White else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "$sizeLabel • ${strings.nearbyFileOpenAction}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (message.isMine) Color.White.copy(alpha = 0.82f) else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                } else {
                    Text(
                        text = message.text,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (message.isMine || message.isSos) Color.White else MaterialTheme.colorScheme.onSurface,
                    )
                }

                if (message.hasLocation()) {
                    val lat = message.latitude!!
                    val lon = message.longitude!!
                    val coordsText = NearbyMeshPacket.formatCoordinates(lat, lon)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Surface(
                            color = Color.White.copy(alpha = 0.18f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .clickable {
                                    openSosLocationInMap(
                                        context = context,
                                        lat = lat,
                                        lon = lon,
                                        label = "SOS • ${message.senderName}",
                                        copiedNotice = strings.sosCoordsCopiedNotice,
                                    )
                                }
                                .testTag("sos_bubble_map_button_${message.id}"),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.LocationOn,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(14.dp),
                                )
                                Text(
                                    text = coordsText,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        Surface(
                            color = Color.White.copy(alpha = 0.22f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .clickable { onOpenRadar() }
                                .testTag("sos_bubble_radar_button_${message.id}"),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Explore,
                                    contentDescription = strings.compassRadarAction,
                                    tint = Color.White,
                                    modifier = Modifier.size(14.dp),
                                )
                                Text(
                                    text = strings.compassRadarAction,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                )
                            }
                        }
                    }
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

private fun openNearbyDroppedFile(
    context: Context,
    filePath: String,
    mimeType: String?,
) {
    val file = File(filePath)
    if (!file.exists()) return
    val uri = runCatching {
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }.getOrNull() ?: return
    val resolvedMime = mimeType?.takeIf { it.isNotBlank() } ?: "*/*"
    val viewIntent = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(uri, resolvedMime)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    if (runCatching { context.startActivity(viewIntent) }.isFailure) {
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = resolvedMime
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        runCatching { context.startActivity(Intent.createChooser(shareIntent, file.name)) }
    }
}

private fun formatBytesCompact(bytes: Long): String {
    return when {
        bytes < 1024L -> "$bytes B"
        bytes < 1024L * 1024L -> "${(bytes / 1024.0).toInt()} KB"
        else -> String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))
    }
}

private fun openSosLocationInMap(
    context: Context,
    lat: Double,
    lon: Double,
    label: String,
    copiedNotice: String,
) {
    val geoIntent = Intent(Intent.ACTION_VIEW, Uri.parse(NearbyMeshPacket.buildGeoUri(lat, lon, label)))
    val openedGeo = runCatching { context.startActivity(geoIntent) }.isSuccess
    if (!openedGeo) {
        val webIntent = Intent(Intent.ACTION_VIEW, Uri.parse(NearbyMeshPacket.buildGoogleMapsUrl(lat, lon)))
        val openedWeb = runCatching { context.startActivity(webIntent) }.isSuccess
        if (!openedWeb) {
            copyCoordsToClipboard(context, NearbyMeshPacket.formatCoordinates(lat, lon), copiedNotice)
        }
    }
}

private fun copyCoordsToClipboard(
    context: Context,
    coordsText: String,
    copiedNotice: String,
) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    clipboard?.setPrimaryClip(ClipData.newPlainText("GPS Coordinates", coordsText))
    Toast.makeText(context, copiedNotice, Toast.LENGTH_SHORT).show()
}
