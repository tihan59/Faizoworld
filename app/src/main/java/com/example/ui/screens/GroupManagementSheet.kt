package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.automirrored.rounded.ExitToApp
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.GroupAdd
import androidx.compose.material.icons.rounded.PersonRemove
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.ContactEntry
import com.example.data.model.Conversation
import com.example.data.model.UserPresence
import com.example.ui.components.UserAvatar
import com.example.ui.theme.ErrorRose
import com.example.ui.theme.rememberAppStrings

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GroupManagementSheet(
    conversation: Conversation,
    currentUserId: String,
    savedContacts: List<ContactEntry>,
    peerPresenceMap: Map<String, UserPresence?>,
    isSaving: Boolean,
    onRenameGroup: (String) -> Unit,
    onUpdateGroupAvatar: (Uri) -> Unit = {},
    onRemoveGroupAvatar: () -> Unit = {},
    onAddMembers: (List<ContactEntry>) -> Unit,
    onRemoveMember: (targetUid: String) -> Unit = {},
    onLeaveGroup: () -> Unit,
    onDeleteGroup: () -> Unit = {},
    onDismiss: () -> Unit,
) {
    val strings = rememberAppStrings()
    var titleInput by remember(conversation.id, conversation.title) { mutableStateOf(conversation.title) }
    val selectedNewMemberIds = remember(conversation.memberUids) { mutableStateListOf<String>() }
    var showLeaveConfirm by remember { mutableStateOf(false) }
    var showDeleteGroupConfirm by remember { mutableStateOf(false) }
    var removingMemberConfirm by remember { mutableStateOf<Pair<String, String>?>(null) }

    val groupPhotoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onUpdateGroupAvatar(uri)
        }
    }

    val availableContactsToAdd = remember(savedContacts, conversation.memberUids) {
        savedContacts.filter { it.contactUid !in conversation.memberUids }
    }
    val canLeaveGroup = conversation.memberUids.size >= 3
    val isCreator = conversation.createdBy == currentUserId
    val canRemoveMembers = isCreator && conversation.memberUids.size >= 3

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = strings.groupInfoTitle,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )

            // Group Avatar Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                UserAvatar(
                    name = conversation.displayTitle(currentUserId, isBangla = strings.isBangla),
                    colorIndex = conversation.displayColorIndex(currentUserId),
                    isGroup = true,
                    size = 56.dp,
                    avatarData = conversation.groupAvatarData,
                )
                OutlinedButton(
                    onClick = {
                        groupPhotoPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    enabled = !isSaving,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("change_group_photo_button"),
                ) {
                    Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(strings.changeGroupPhoto)
                }
                if (!conversation.groupAvatarData.isNullOrBlank()) {
                    OutlinedButton(
                        onClick = onRemoveGroupAvatar,
                        enabled = !isSaving,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = ErrorRose),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("remove_group_photo_button"),
                    ) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = strings.removePhoto, modifier = Modifier.size(18.dp))
                    }
                }
            }

            // Rename Group Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = titleInput,
                    onValueChange = { titleInput = it.take(60) },
                    label = { Text(strings.renameGroupLabel) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("group_rename_input"),
                )
                Button(
                    onClick = { onRenameGroup(titleInput.trim()) },
                    enabled = !isSaving && titleInput.trim().isNotBlank() && titleInput.trim() != conversation.title,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .height(54.dp)
                        .testTag("group_rename_save_button"),
                ) {
                    if (isSaving) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Rounded.Edit, contentDescription = strings.saveName, modifier = Modifier.size(18.dp))
                    }
                }
            }

            HorizontalDivider()

            // Current Members List
            Text(
                text = "${strings.membersLabel} (${conversation.memberUids.size}/25)",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 170.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(conversation.memberUids, key = { it }) { memberUid ->
                    val name = conversation.memberNames[memberUid]?.ifBlank { strings.memberFallback } ?: strings.memberFallback
                    val colorIdx = conversation.memberColorIndices[memberUid] ?: 0L
                    val memberAvatar = conversation.memberAvatarData[memberUid]
                    val isSelf = memberUid == currentUserId
                    val isMemberCreator = memberUid == conversation.createdBy
                    val isOnline = if (isSelf) true else peerPresenceMap[memberUid]?.isEffectivelyOnline() == true
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        UserAvatar(
                            name = name,
                            colorIndex = colorIdx,
                            size = 38.dp,
                            isOnline = isOnline,
                            avatarData = memberAvatar,
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = if (isSelf) "$name (${strings.youSuffix})" else name,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (isSelf) FontWeight.SemiBold else FontWeight.Normal,
                                )
                                if (isMemberCreator) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.primaryContainer,
                                        shape = RoundedCornerShape(6.dp),
                                    ) {
                                        Text(
                                            text = strings.groupCreatorBadge,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                        )
                                    }
                                }
                            }
                            Text(
                                text = if (isOnline) strings.onlineLabel else strings.offlineLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (canRemoveMembers && !isSelf && !isMemberCreator) {
                            IconButton(
                                onClick = { removingMemberConfirm = memberUid to name },
                                enabled = !isSaving,
                                modifier = Modifier.testTag("remove_member_button_$memberUid"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PersonRemove,
                                    contentDescription = strings.removeMemberAction,
                                    tint = ErrorRose,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }
                }
            }
            if (isCreator && conversation.memberUids.size < 3) {
                Text(
                    text = strings.minMembersToRemoveHint,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            // Add New Members Section
            if (availableContactsToAdd.isNotEmpty() && conversation.memberUids.size < 25) {
                HorizontalDivider()
                Text(
                    text = strings.addMembersTitle,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 150.dp),
                ) {
                    items(availableContactsToAdd, key = { it.contactUid }) { contact ->
                        val checked = selectedNewMemberIds.contains(contact.contactUid)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = { isChecked ->
                                    if (isChecked) {
                                        if (!selectedNewMemberIds.contains(contact.contactUid)) {
                                            selectedNewMemberIds.add(contact.contactUid)
                                        }
                                    } else {
                                        selectedNewMemberIds.remove(contact.contactUid)
                                    }
                                },
                            )
                            UserAvatar(
                                name = contact.name,
                                colorIndex = contact.avatarColorIndex,
                                size = 34.dp,
                                avatarData = contact.avatarData,
                            )
                            Spacer(Modifier.width(10.dp))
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

                if (selectedNewMemberIds.isNotEmpty()) {
                    Button(
                        onClick = {
                            val picked = availableContactsToAdd.filter { it.contactUid in selectedNewMemberIds }
                            onAddMembers(picked)
                            selectedNewMemberIds.clear()
                        },
                        enabled = !isSaving,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("group_add_members_button"),
                    ) {
                        Icon(Icons.Rounded.GroupAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("${strings.addSelectedMembers} (${selectedNewMemberIds.size})")
                    }
                }
            }

            HorizontalDivider()

            OutlinedButton(
                onClick = { showLeaveConfirm = true },
                enabled = canLeaveGroup && !isSaving,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = ErrorRose),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("leave_group_button"),
            ) {
                Icon(Icons.AutoMirrored.Rounded.ExitToApp, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(strings.leaveGroup)
            }
            if (!canLeaveGroup) {
                Text(
                    text = strings.minMembersToLeaveHint,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (isCreator) {
                Button(
                    onClick = { showDeleteGroupConfirm = true },
                    enabled = !isSaving,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ErrorRose,
                        contentColor = MaterialTheme.colorScheme.onError,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("delete_group_button"),
                ) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(strings.deleteGroupAction)
                }
            }
            Spacer(Modifier.height(10.dp))
        }
    }

    if (showLeaveConfirm) {
        AlertDialog(
            onDismissRequest = { showLeaveConfirm = false },
            title = { Text(strings.leaveGroupConfirmTitle) },
            text = { Text(strings.leaveGroupConfirmBody) },
            confirmButton = {
                Button(
                    onClick = {
                        showLeaveConfirm = false
                        onLeaveGroup()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ErrorRose),
                ) {
                    Text(strings.leaveGroup)
                }
            },
            dismissButton = {
                TextButton(onClick = { showLeaveConfirm = false }) {
                    Text(strings.cancel)
                }
            },
        )
    }

    val pendingRemove = removingMemberConfirm
    if (pendingRemove != null) {
        AlertDialog(
            onDismissRequest = { removingMemberConfirm = null },
            title = { Text(strings.removeMemberConfirmTitle) },
            text = { Text("${pendingRemove.second}: ${strings.removeMemberConfirmBody}") },
            confirmButton = {
                Button(
                    onClick = {
                        removingMemberConfirm = null
                        onRemoveMember(pendingRemove.first)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ErrorRose),
                    modifier = Modifier.testTag("confirm_remove_member_button"),
                ) {
                    Text(strings.removeMemberAction)
                }
            },
            dismissButton = {
                TextButton(onClick = { removingMemberConfirm = null }) {
                    Text(strings.cancel)
                }
            },
        )
    }

    if (showDeleteGroupConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteGroupConfirm = false },
            title = { Text(strings.deleteGroupConfirmTitle) },
            text = { Text(strings.deleteGroupConfirmBody) },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteGroupConfirm = false
                        onDeleteGroup()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ErrorRose,
                        contentColor = MaterialTheme.colorScheme.onError,
                    ),
                    modifier = Modifier.testTag("confirm_delete_group_button"),
                ) {
                    Text(strings.deleteGroupAction)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteGroupConfirm = false }) {
                    Text(strings.cancel)
                }
            },
        )
    }
}
