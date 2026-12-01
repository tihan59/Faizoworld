package com.example.ui.screens

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.ContactsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.rounded.Contacts
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.firebase.PhoneAndLookupUtils
import com.example.data.model.ContactEntry
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.ui.components.SoftElevatedCard
import com.example.ui.components.UserAvatar
import com.example.ui.theme.ErrorRose
import com.example.ui.theme.rememberAppStrings
import com.example.ui.viewmodel.DiscoveryViewModel
import com.example.ui.viewmodel.FriendLookupState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NewChatChooserSheet(
    onDismiss: () -> Unit,
    onSelectFindFriends: () -> Unit,
    onSelectCreateGroup: () -> Unit,
) {
    val strings = rememberAppStrings()
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = strings.startConversation,
                style = MaterialTheme.typography.titleLarge,
            )
            SoftElevatedCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("chooser_direct_chat_button"),
                onClick = {
                    onDismiss()
                    onSelectFindFriends()
                },
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PersonAdd,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                    )
                    Spacer(Modifier.width(14.dp))
                    Column {
                        Text(strings.newDirectChat, style = MaterialTheme.typography.titleMedium)
                        Text(
                            strings.newDirectChatSub,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            SoftElevatedCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("chooser_group_chat_button"),
                onClick = {
                    onDismiss()
                    onSelectCreateGroup()
                },
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Groups,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Spacer(Modifier.width(14.dp))
                    Column {
                        Text(strings.newGroupChat, style = MaterialTheme.typography.titleMedium)
                        Text(
                            strings.newGroupChatSub,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FindFriendsSheet(
    currentUser: UserProfile,
    searchQuery: String,
    lookupState: FriendLookupState,
    contactsState: UiState<List<ContactEntry>>,
    isCreatingChat: Boolean,
    creationError: String?,
    onQueryChange: (String) -> Unit,
    onSearchClick: () -> Unit,
    onStartChatWithFound: () -> Unit,
    onStartChatWithContact: (ContactEntry) -> Unit,
    onRemoveContact: (ContactEntry) -> Unit = {},
    onOpenMyQr: () -> Unit = {},
    onOpenScanQr: () -> Unit = {},
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val strings = rememberAppStrings()
    val baseInviteMessage = strings.inviteShareMessage
    val inviteIdentity = buildString {
        if (currentUser.email.isNotBlank()) append("${strings.emailLabel}: ${currentUser.email}")
        if (currentUser.phoneNumber.isNotBlank()) {
            if (isNotEmpty()) append("\n")
            append("${strings.phoneNumberLabel}: ${currentUser.phoneNumber}")
        }
    }
    val inviteBody = if (inviteIdentity.isNotBlank()) "$baseInviteMessage\n\n$inviteIdentity" else baseInviteMessage

    var pickerHint by remember { mutableStateOf<String?>(null) }
    var pendingRemoveContact by remember { mutableStateOf<ContactEntry?>(null) }
    val phoneContactPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val contactUri = result.data?.data
            if (contactUri != null) {
                try {
                    val pickedNumber = context.contentResolver.query(
                        contactUri,
                        arrayOf(ContactsContract.CommonDataKinds.Phone.NUMBER),
                        null,
                        null,
                        null,
                    )?.use { cursor ->
                        if (cursor.moveToFirst()) cursor.getString(0) else null
                    }
                    if (!pickedNumber.isNullOrBlank()) {
                        val cleaned = PhoneAndLookupUtils.normalizeBdPhone(pickedNumber)
                            ?: pickedNumber.trim()
                        pickerHint = null
                        onQueryChange(cleaned)
                        onSearchClick()
                    } else {
                        pickerHint = strings.contactNoPhoneHint
                    }
                } catch (_: Exception) {
                    pickerHint = strings.contactReadErrorHint
                }
            }
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp),
        ) {
            Text(
                text = strings.findFriendsTitle,
                style = MaterialTheme.typography.titleLarge,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = strings.findFriendsHint,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(14.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = {
                        pickerHint = null
                        onQueryChange(it)
                    },
                    placeholder = { Text(strings.gmailOrPhonePlaceholder) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("find_friend_input"),
                )
                Button(
                    onClick = onSearchClick,
                    enabled = lookupState !is FriendLookupState.Searching,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .height(54.dp)
                        .testTag("find_friend_search_button"),
                ) {
                    Icon(Icons.Rounded.Search, contentDescription = strings.findFriendsTitle)
                }
            }

            Spacer(Modifier.height(10.dp))
            OutlinedButton(
                onClick = {
                    try {
                        val pickIntent = Intent(
                            Intent.ACTION_PICK,
                            ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                        )
                        phoneContactPickerLauncher.launch(pickIntent)
                    } catch (_: Exception) {
                        pickerHint = strings.noContactsAppHint
                    }
                },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("pick_phone_contact_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Contacts,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(strings.pickPhoneContact)
            }

            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = onOpenMyQr,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("find_friends_my_qr_btn"),
                ) {
                    Icon(Icons.Rounded.QrCode2, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(strings.myQrCodeBtn)
                }
                OutlinedButton(
                    onClick = onOpenScanQr,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("find_friends_scan_qr_btn"),
                ) {
                    Icon(Icons.Rounded.QrCodeScanner, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(strings.scanQrCodeBtn)
                }
            }

            if (pickerHint != null) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = pickerHint.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }

            Spacer(Modifier.height(14.dp))

            when (lookupState) {
                is FriendLookupState.Searching -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.5.dp)
                        Spacer(Modifier.width(10.dp))
                        Text(strings.searchingDirectory)
                    }
                }

                is FriendLookupState.Found -> {
                    val user = lookupState.user
                    SoftElevatedCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            UserAvatar(
                                name = user.name,
                                colorIndex = user.avatarColorIndex,
                                size = 46.dp,
                                avatarData = user.avatarData,
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(user.name, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    user.phoneHint,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                val userBio = user.bio.orEmpty()
                                if (userBio.isNotBlank()) {
                                    Text(
                                        text = userBio,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            Button(
                                onClick = onStartChatWithFound,
                                enabled = !isCreatingChat,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.testTag("start_chat_button"),
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.Chat, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(strings.startChatAction)
                            }
                        }
                    }
                }

                is FriendLookupState.NotFound -> {
                    val normalizedPhone = PhoneAndLookupUtils.normalizeBdPhone(searchQuery)
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                text = strings.noFriendFoundHint,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                            putExtra(Intent.EXTRA_TEXT, inviteBody)
                                            type = "text/plain"
                                        }
                                        runCatching {
                                            context.startActivity(
                                                Intent.createChooser(shareIntent, strings.inviteViaShare)
                                            )
                                        }
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("not_found_share_invite_button"),
                                ) {
                                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(strings.inviteViaShare)
                                }

                                if (normalizedPhone != null) {
                                    Button(
                                        onClick = {
                                            val smsIntent = Intent(
                                                Intent.ACTION_SENDTO,
                                                Uri.parse("smsto:$normalizedPhone"),
                                            ).apply {
                                                putExtra("sms_body", inviteBody)
                                            }
                                            runCatching { context.startActivity(smsIntent) }
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("not_found_sms_invite_button"),
                                    ) {
                                        Icon(Icons.Rounded.Sms, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(strings.sendSmsInvite)
                                    }
                                }
                            }
                        }
                    }
                }

                is FriendLookupState.Error -> {
                    Text(
                        text = lookupState.message,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }

                FriendLookupState.Idle -> Unit
            }

            if (creationError != null) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = creationError,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                )
            }

            Spacer(Modifier.height(16.dp))
            HorizontalDivider()
            Spacer(Modifier.height(12.dp))

            Text(
                text = strings.savedContactsTitle,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(8.dp))

            when (contactsState) {
                is UiState.Loading -> {
                    Box(modifier = Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(modifier = Modifier.size(22.dp))
                    }
                }
                is UiState.Error -> {
                    Text(
                        text = contactsState.message,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                is UiState.Success -> {
                    val filteredContacts = remember(contactsState.data, searchQuery) {
                        DiscoveryViewModel.filterSavedContacts(contactsState.data, searchQuery)
                    }
                    if (contactsState.data.isEmpty()) {
                        Text(
                            text = strings.noSavedContactsYet,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 10.dp),
                        )
                    } else if (filteredContacts.isEmpty()) {
                        Text(
                            text = "${strings.noSavedContactMatchPrefix}$searchQuery${strings.noSavedContactMatchSuffix}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 10.dp),
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 240.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            items(filteredContacts, key = { it.contactUid }) { contact ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable(enabled = !isCreatingChat) {
                                            onStartChatWithContact(contact)
                                        }
                                        .padding(vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    UserAvatar(
                                        name = contact.name,
                                        colorIndex = contact.avatarColorIndex,
                                        size = 42.dp,
                                        avatarData = contact.avatarData,
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(contact.name, style = MaterialTheme.typography.titleSmall)
                                        Text(
                                            contact.phoneHint,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Text(
                                        text = strings.startChatAction,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.secondary,
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    IconButton(
                                        onClick = { pendingRemoveContact = contact },
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("remove_contact_${contact.contactUid}"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.DeleteOutline,
                                            contentDescription = strings.removeContactDesc,
                                            tint = ErrorRose.copy(alpha = 0.85f),
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
        }
    }

    val contactToRemove = pendingRemoveContact
    if (contactToRemove != null) {
        AlertDialog(
            onDismissRequest = { pendingRemoveContact = null },
            title = { Text(strings.removeContactConfirmTitle) },
            text = { Text("${contactToRemove.name} — ${strings.removeContactConfirmBody}") },
            confirmButton = {
                Button(
                    onClick = {
                        pendingRemoveContact = null
                        onRemoveContact(contactToRemove)
                    },
                    modifier = Modifier.testTag("confirm_remove_contact_button"),
                ) {
                    Text(strings.deleteAction)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingRemoveContact = null }) {
                    Text(strings.cancel)
                }
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateGroupSheet(
    contactsState: UiState<List<ContactEntry>>,
    isCreating: Boolean,
    errorMessage: String?,
    onCreateGroup: (title: String, selected: List<ContactEntry>) -> Unit,
    onOpenFindFriendsFirst: () -> Unit,
    onDismiss: () -> Unit,
) {
    val strings = rememberAppStrings()
    var groupTitle by remember { mutableStateOf("") }
    val selectedIds = remember { mutableStateListOf<String>() }
    var localError by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 10.dp),
        ) {
            Text(
                text = strings.createGroupTitle,
                style = MaterialTheme.typography.titleLarge,
            )
            Spacer(Modifier.height(12.dp))

            OutlinedTextField(
                value = groupTitle,
                onValueChange = {
                    groupTitle = it.take(60)
                    localError = null
                },
                label = { Text(strings.groupNameLabel) },
                placeholder = { Text(strings.groupNamePlaceholder) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("group_title_input"),
            )

            Spacer(Modifier.height(14.dp))
            Text(
                text = "${strings.selectFriendsLabel} (${selectedIds.size} ${strings.selectedSuffix})",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(8.dp))

            val contacts = (contactsState as? UiState.Success)?.data.orEmpty()
            if (contacts.isEmpty()) {
                SoftElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = strings.noContactsYetTitle,
                            style = MaterialTheme.typography.titleSmall,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = strings.noContactsYetBody,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = {
                                onDismiss()
                                onOpenFindFriendsFirst()
                            },
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Text(strings.findFriendsTitle)
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 220.dp),
                ) {
                    items(contacts, key = { it.contactUid }) { contact ->
                        val checked = selectedIds.contains(contact.contactUid)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    if (checked) selectedIds.remove(contact.contactUid)
                                    else selectedIds.add(contact.contactUid)
                                    localError = null
                                }
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = { isChecked ->
                                    if (isChecked) {
                                        if (!selectedIds.contains(contact.contactUid)) {
                                            selectedIds.add(contact.contactUid)
                                        }
                                    } else {
                                        selectedIds.remove(contact.contactUid)
                                    }
                                    localError = null
                                },
                            )
                            UserAvatar(
                                name = contact.name,
                                colorIndex = contact.avatarColorIndex,
                                size = 38.dp,
                                avatarData = contact.avatarData,
                            )
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text(contact.name, style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    contact.phoneHint,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }

            val displayedError = localError ?: errorMessage
            if (displayedError != null) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = displayedError,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                )
            }

            Spacer(Modifier.height(16.dp))

            Button(
                onClick = {
                    val trimmed = groupTitle.trim()
                    val picked = contacts.filter { selectedIds.contains(it.contactUid) }
                    when {
                        trimmed.isBlank() -> localError = strings.enterGroupNameError
                        picked.isEmpty() -> localError = strings.selectOneFriendError
                        else -> onCreateGroup(trimmed, picked)
                    }
                },
                enabled = !isCreating && contacts.isNotEmpty(),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("create_group_button"),
            ) {
                if (isCreating) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp,
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(strings.creatingGroup)
                } else {
                    Text(strings.createGroupTitle, style = MaterialTheme.typography.labelLarge)
                }
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InviteOthersSheet(
    user: UserProfile,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val strings = rememberAppStrings()
    val baseMessage = strings.inviteShareMessage
    val identityDetails = buildString {
        if (user.email.isNotBlank()) {
            append("${strings.emailLabel}: ${user.email}")
        }
        if (user.phoneNumber.isNotBlank()) {
            if (isNotEmpty()) append("\n")
            append("${strings.phoneNumberLabel}: ${user.phoneNumber}")
        }
    }
    val fullInvite = if (identityDetails.isNotBlank()) "$baseMessage\n\n$identityDetails" else baseMessage
    var copied by remember { mutableStateOf(false) }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp),
        ) {
            Text(strings.inviteFriendsTitle, style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(6.dp))
            Text(
                text = strings.inviteFriendsSubtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(14.dp))

            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = fullInvite,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(16.dp),
                )
            }

            Spacer(Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    onClick = {
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        clipboard.setPrimaryClip(ClipData.newPlainText(strings.appTitle, fullInvite))
                        copied = true
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("copy_invite_button"),
                ) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(if (copied) strings.copiedLabel else strings.copyLabel)
                }

                Button(
                    onClick = {
                        val sendIntent = Intent(Intent.ACTION_SEND).apply {
                            putExtra(Intent.EXTRA_TEXT, fullInvite)
                            type = "text/plain"
                        }
                        context.startActivity(Intent.createChooser(sendIntent, strings.inviteViaShare))
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("share_invite_button"),
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(strings.shareLabel)
                }
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}
