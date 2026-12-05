package com.example.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.CallMade
import androidx.compose.material.icons.automirrored.rounded.CallMissed
import androidx.compose.material.icons.automirrored.rounded.CallReceived
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Done
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.PersonSearch
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Unarchive
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.model.CallHistoryItem
import com.example.data.model.ChatFilter
import com.example.data.model.Conversation
import com.example.data.model.MessageSearchHit
import com.example.data.model.UiState
import com.example.data.model.UserPresence
import com.example.ui.components.LockedPrivacyOverlay
import com.example.ui.components.PresenceStatusDot
import com.example.ui.components.SoftElevatedCard
import com.example.ui.components.UnreadBadge
import com.example.ui.components.UserAvatar
import com.example.ui.components.formatDuration
import com.example.ui.components.formatRelativeTime
import com.example.ui.theme.ErrorRose
import com.example.ui.theme.SuccessEmerald
import com.example.ui.theme.rememberAppStrings
import com.example.ui.viewmodel.ChatsViewModel
import kotlinx.coroutines.delay

@Composable
fun ChatListScreen(
    viewModel: ChatsViewModel,
    currentUserId: String,
    lockedConversationIds: Set<String> = emptySet(),
    isLockedFolderUnlocked: Boolean = false,
    onUnlockLockedFolderClick: () -> Unit = {},
    onRelockFolderClick: () -> Unit = {},
    onChangeChatPinClick: () -> Unit = {},
    onToggleLockConversation: (conversationId: String, lock: Boolean) -> Unit = { _, _ -> },
    onConversationClick: (String) -> Unit,
    onSearchMessageClick: (conversationId: String, messageId: String) -> Unit = { convId, _ ->
        onConversationClick(convId)
    },
    onNewChatClick: () -> Unit,
    onFindFriendsClick: () -> Unit,
    onCreateGroupClick: () -> Unit,
    onOpenSavedVault: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val conversationsState by viewModel.filteredConversationsState.collectAsStateWithLifecycle()
    val hasAnyConversations by viewModel.hasAnyConversations.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val activeFilter by viewModel.activeFilter.collectAsStateWithLifecycle()
    val isSearching by viewModel.isSearching.collectAsStateWithLifecycle()
    val searchMatchSnippets by viewModel.searchMatchSnippets.collectAsStateWithLifecycle()
    val searchParticipantBadges by viewModel.searchParticipantBadges.collectAsStateWithLifecycle()
    val messageSearchHits by viewModel.messageSearchHits.collectAsStateWithLifecycle()
    val presenceMap by viewModel.presenceMapState.collectAsStateWithLifecycle()
    val callHistoryState by viewModel.filteredCallHistoryState.collectAsStateWithLifecycle()

    LaunchedEffect(lockedConversationIds) {
        viewModel.updateLockedConversationIds(lockedConversationIds)
    }

    LaunchedEffect(activeFilter, hasAnyConversations) {
        if (activeFilter == ChatFilter.CALLS && hasAnyConversations) {
            viewModel.refreshCallHistory()
        }
    }

    ChatListScreen(
        conversationsState = conversationsState,
        hasAnyConversations = hasAnyConversations,
        currentUserId = currentUserId,
        lockedConversationIds = lockedConversationIds,
        isLockedFolderUnlocked = isLockedFolderUnlocked,
        searchQuery = searchQuery,
        activeFilter = activeFilter,
        callHistoryState = callHistoryState,
        isSearching = isSearching,
        searchMatchSnippets = searchMatchSnippets,
        searchParticipantBadges = searchParticipantBadges,
        messageSearchHits = messageSearchHits,
        presenceMap = presenceMap,
        onSearchQueryChange = viewModel::updateSearchQuery,
        onSearchSubmit = viewModel::submitSearch,
        onFilterSelect = viewModel::selectFilter,
        onRefreshCallHistory = viewModel::refreshCallHistory,
        onToggleArchive = viewModel::toggleArchiveConversation,
        onToggleMute = viewModel::toggleMuteConversation,
        onUnlockLockedFolderClick = onUnlockLockedFolderClick,
        onRelockFolderClick = onRelockFolderClick,
        onChangeChatPinClick = onChangeChatPinClick,
        onToggleLockConversation = onToggleLockConversation,
        onRetryClick = viewModel::retry,
        onConversationClick = onConversationClick,
        onSearchMessageClick = onSearchMessageClick,
        onNewChatClick = onNewChatClick,
        onFindFriendsClick = onFindFriendsClick,
        onCreateGroupClick = onCreateGroupClick,
        onOpenSavedVault = onOpenSavedVault,
        modifier = modifier,
    )
}

@Composable
fun ChatListScreen(
    conversationsState: UiState<List<Conversation>>,
    hasAnyConversations: Boolean,
    currentUserId: String,
    lockedConversationIds: Set<String> = emptySet(),
    isLockedFolderUnlocked: Boolean = false,
    searchQuery: String,
    activeFilter: ChatFilter,
    callHistoryState: UiState<List<CallHistoryItem>> = UiState.Success(emptyList()),
    isSearching: Boolean = false,
    searchMatchSnippets: Map<String, String> = emptyMap(),
    searchParticipantBadges: Map<String, String> = emptyMap(),
    messageSearchHits: List<MessageSearchHit> = emptyList(),
    presenceMap: Map<String, UserPresence?> = emptyMap(),
    onSearchQueryChange: (String) -> Unit,
    onSearchSubmit: () -> Unit = {},
    onFilterSelect: (ChatFilter) -> Unit,
    onRefreshCallHistory: () -> Unit = {},
    onToggleArchive: (String, Boolean) -> Unit = { _, _ -> },
    onToggleMute: (String, Boolean) -> Unit = { _, _ -> },
    onUnlockLockedFolderClick: () -> Unit = {},
    onRelockFolderClick: () -> Unit = {},
    onChangeChatPinClick: () -> Unit = {},
    onToggleLockConversation: (conversationId: String, lock: Boolean) -> Unit = { _, _ -> },
    onRetryClick: () -> Unit,
    onConversationClick: (String) -> Unit,
    onSearchMessageClick: (conversationId: String, messageId: String) -> Unit = { convId, _ ->
        onConversationClick(convId)
    },
    onNewChatClick: () -> Unit,
    onFindFriendsClick: () -> Unit,
    onCreateGroupClick: () -> Unit,
    onOpenSavedVault: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val strings = rememberAppStrings()
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            nowMillis = System.currentTimeMillis()
            delay(60_000L)
        }
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 640.dp)
                .fillMaxSize(),
        ) {
            // Search & Filter Header
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = onSearchQueryChange,
                    placeholder = {
                        Text(
                            if (activeFilter == ChatFilter.CALLS) strings.searchCallsPlaceholder
                            else strings.searchChatsPlaceholder
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = if (activeFilter == ChatFilter.CALLS) {
                                strings.searchCallsPlaceholder
                            } else {
                                strings.searchChatsPlaceholder
                            },
                            tint = MaterialTheme.colorScheme.secondary,
                        )
                    },
                    trailingIcon = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (isSearching) {
                                CircularProgressIndicator(
                                    modifier = Modifier
                                        .padding(end = 4.dp)
                                        .size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                            if (searchQuery.isNotEmpty()) {
                                IconButton(
                                    onClick = { onSearchQueryChange("") },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("chats_search_clear_button"),
                                ) {
                                    Icon(Icons.Rounded.Close, contentDescription = strings.clearSearchDesc)
                                }
                            }
                        }
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { onSearchSubmit() }),
                    shape = RoundedCornerShape(26.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f),
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("chats_search_input"),
                )

                if (searchQuery.isNotBlank()) {
                    Spacer(Modifier.height(6.dp))
                    val statusLabel = if (activeFilter == ChatFilter.CALLS) {
                        val callsCount = (callHistoryState as? UiState.Success)?.data?.size
                        if (callsCount != null) "$callsCount ${strings.callsMatchSuffix}" else ""
                    } else {
                        val resultCount = (conversationsState as? UiState.Success)?.data?.size
                        val msgCount = messageSearchHits.size
                        when {
                            isSearching -> strings.searchingAllChats
                            resultCount != null && msgCount > 0 ->
                                "$resultCount ${strings.conversationsMatchSuffix} • $msgCount ${strings.messagesMatchSuffix}"
                            resultCount != null ->
                                "$resultCount ${strings.conversationsMatchSuffix}"
                            else -> ""
                        }
                    }
                    if (statusLabel.isNotBlank()) {
                        Text(
                            text = statusLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier
                                .padding(horizontal = 4.dp)
                                .testTag("chats_search_status"),
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val lockedChipLabel = if (lockedConversationIds.isNotEmpty()) {
                        "🔒 ${strings.filterLocked} (${lockedConversationIds.size})"
                    } else {
                        "🔒 ${strings.filterLocked}"
                    }
                    val filters = listOf(
                        ChatFilter.ALL to strings.filterAll,
                        ChatFilter.DIRECT to strings.filterDirect,
                        ChatFilter.GROUP to strings.filterGroups,
                        ChatFilter.UNREAD to strings.filterUnread,
                        ChatFilter.CALLS to strings.filterCalls,
                        ChatFilter.ARCHIVED to strings.filterArchived,
                        ChatFilter.LOCKED to lockedChipLabel,
                    )
                    items(filters) { (filter, label) ->
                        FilterChip(
                            selected = activeFilter == filter,
                            onClick = { onFilterSelect(filter) },
                            label = {
                                Text(
                                    text = label,
                                    fontWeight = if (activeFilter == filter) FontWeight.SemiBold else FontWeight.Medium,
                                )
                            },
                            shape = RoundedCornerShape(50),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            ),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("chat_filter_${filter.name.lowercase()}"),
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                    onClick = onOpenSavedVault,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("chats_saved_vault_shortcut"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Bookmark,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = strings.savedVaultTitle,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = strings.savedVaultCategoryNote,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }

            if (activeFilter == ChatFilter.LOCKED && !isLockedFolderUnlocked) {
                LockedPrivacyOverlay(
                    title = strings.lockedChatsFolderTitle,
                    subtitle = strings.lockedFolderSubtitle,
                    buttonLabel = strings.unlockFolderBtn,
                    onUnlockClick = onUnlockLockedFolderClick,
                    buttonTestTag = "unlock_locked_folder_button",
                )
            } else if (activeFilter == ChatFilter.CALLS) {
                when (callHistoryState) {
                    is UiState.Loading -> {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                        }
                    }

                    is UiState.Error -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(24.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            SoftElevatedCard(modifier = Modifier.fillMaxWidth()) {
                                Column(
                                    modifier = Modifier.padding(20.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    Text(
                                        text = callHistoryState.message,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.error,
                                        textAlign = TextAlign.Center,
                                    )
                                    Spacer(Modifier.height(12.dp))
                                    Button(
                                        onClick = onRefreshCallHistory,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("calls_retry_button"),
                                    ) {
                                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(8.dp))
                                        Text(strings.retry)
                                    }
                                }
                            }
                        }
                    }

                    is UiState.Success -> {
                        val calls = callHistoryState.data
                        if (calls.isEmpty()) {
                            val isSearchingCalls = searchQuery.isNotBlank()
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(24.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier.widthIn(max = 340.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(64.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.surfaceVariant),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = if (isSearchingCalls) Icons.Rounded.Search else Icons.Rounded.Call,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Spacer(Modifier.height(14.dp))
                                    Text(
                                        text = if (isSearchingCalls) strings.noMatchingCallsTitle else strings.emptyCallsTitle,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        textAlign = TextAlign.Center,
                                    )
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        text = if (isSearchingCalls) strings.noMatchingCallsSubtitle else strings.emptyCallsSubtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center,
                                    )
                                    Spacer(Modifier.height(14.dp))
                                    if (isSearchingCalls) {
                                        OutlinedButton(
                                            onClick = { onSearchQueryChange("") },
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .testTag("calls_clear_search_button"),
                                        ) {
                                            Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(8.dp))
                                            Text(strings.clearSearchDesc)
                                        }
                                    } else {
                                        OutlinedButton(
                                            onClick = onRefreshCallHistory,
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .testTag("calls_refresh_button"),
                                        ) {
                                            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(8.dp))
                                            Text(strings.callsRefreshAction)
                                        }
                                    }
                                }
                            }
                        } else {
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .testTag("call_history_list"),
                                contentPadding = PaddingValues(
                                    start = 20.dp,
                                    end = 20.dp,
                                    top = 4.dp,
                                    bottom = 96.dp,
                                ),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                items(
                                    items = calls,
                                    key = { "${it.conversationId}_${it.callId}" },
                                    contentType = { "call_history" },
                                ) { item ->
                                    val openCallConversation = remember(item.conversationId) {
                                        { onConversationClick(item.conversationId) }
                                    }
                                    CallHistoryRowCard(
                                        item = item,
                                        currentUserId = currentUserId,
                                        onClick = openCallConversation,
                                    )
                                }
                            }
                        }
                    }
                }
            } else when (conversationsState) {
                is UiState.Loading -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.height(12.dp))
                            Text(
                                text = strings.loadingConversations,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                is UiState.Error -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        SoftElevatedCard(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.padding(20.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Text(
                                    text = strings.couldNotLoadChats,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = conversationsState.message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error,
                                    textAlign = TextAlign.Center,
                                )
                                Spacer(Modifier.height(14.dp))
                                Button(
                                    onClick = onRetryClick,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("chats_retry_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Refresh,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(strings.retry)
                                }
                            }
                        }
                    }
                }

                is UiState.Success -> {
                    if (activeFilter == ChatFilter.LOCKED) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Lock,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = strings.lockedChatsFolderTitle,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.weight(1f),
                            )
                            androidx.compose.material3.TextButton(
                                onClick = onChangeChatPinClick,
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                            ) {
                                Text(strings.changeChatPinAction, style = MaterialTheme.typography.labelSmall)
                            }
                            OutlinedButton(
                                onClick = onRelockFolderClick,
                                shape = RoundedCornerShape(50),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                                modifier = Modifier.testTag("relock_folder_button"),
                            ) {
                                Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(strings.relockFolderBtn, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }

                    val conversations = conversationsState.data
                    val isSearchActive = searchQuery.isNotBlank()
                    if (conversations.isEmpty() && messageSearchHits.isEmpty()) {
                        EmptyChatListView(
                            isFiltered = hasAnyConversations || isSearchActive,
                            isArchivedFilter = activeFilter == ChatFilter.ARCHIVED && !isSearchActive,
                            isLockedFilter = activeFilter == ChatFilter.LOCKED && !isSearchActive,
                            onFindFriendsClick = onFindFriendsClick,
                            onCreateGroupClick = onCreateGroupClick,
                            onClearFilters = {
                                onSearchQueryChange("")
                                onFilterSelect(ChatFilter.ALL)
                            },
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("chat_list_lazy_column"),
                            contentPadding = PaddingValues(
                                start = 20.dp,
                                end = 20.dp,
                                top = 4.dp,
                                bottom = 96.dp,
                            ),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            if (isSearchActive && conversations.isNotEmpty()) {
                                item(key = "header_conversations") {
                                    Text(
                                        text = "${strings.conversationsHeader} (${conversations.size})",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier
                                            .padding(top = 4.dp, bottom = 2.dp)
                                            .testTag("search_conversations_header"),
                                    )
                                }
                            }

                            items(
                                items = conversations,
                                key = { it.id },
                                contentType = { "conversation" },
                            ) { conversation ->
                                val isArchived = conversation.isArchivedBy(currentUserId)
                                val isMuted = conversation.isMutedBy(currentUserId)
                                val isLocked = conversation.id in lockedConversationIds
                                val openConv = remember(conversation.id) {
                                    { onConversationClick(conversation.id) }
                                }
                                val toggleArchiveConv = remember(conversation.id, isArchived) {
                                    { onToggleArchive(conversation.id, !isArchived) }
                                }
                                val toggleMuteConv = remember(conversation.id, isMuted) {
                                    { onToggleMute(conversation.id, !isMuted) }
                                }
                                val toggleLockConv = remember(conversation.id, isLocked) {
                                    { onToggleLockConversation(conversation.id, !isLocked) }
                                }
                                ConversationRowCard(
                                    conversation = conversation,
                                    currentUserId = currentUserId,
                                    isLocked = isLocked,
                                    searchQuery = searchQuery,
                                    searchMatchSnippet = searchMatchSnippets[conversation.id],
                                    matchedParticipantBadge = searchParticipantBadges[conversation.id],
                                    presenceMap = presenceMap,
                                    nowMillis = nowMillis,
                                    onClick = openConv,
                                    onToggleArchive = toggleArchiveConv,
                                    onToggleMute = toggleMuteConv,
                                    onToggleLock = toggleLockConv,
                                )
                            }

                            if (isSearchActive && messageSearchHits.isNotEmpty()) {
                                item(key = "header_messages", contentType = "section_header") {
                                    Text(
                                        text = "${strings.messagesHeader} (${messageSearchHits.size})",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier
                                            .padding(top = 8.dp, bottom = 2.dp)
                                            .testTag("search_messages_header"),
                                    )
                                }

                                items(
                                    items = messageSearchHits,
                                    key = { "msg_hit_${it.conversationId}_${it.message.id}" },
                                    contentType = { "search_msg_hit" },
                                ) { hit ->
                                    val openHit = remember(hit.conversationId, hit.message.id) {
                                        { onSearchMessageClick(hit.conversationId, hit.message.id) }
                                    }
                                    SearchMessageHitCard(
                                        hit = hit,
                                        currentUserId = currentUserId,
                                        searchQuery = searchQuery,
                                        onClick = openHit,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Round floating "+" button in bottom-end corner
        FloatingActionButton(
            onClick = onNewChatClick,
            shape = CircleShape,
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 4.dp),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(20.dp)
                .size(58.dp)
                .testTag("new_chat_fab"),
        ) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = strings.startNewChatDesc,
                modifier = Modifier.size(28.dp),
            )
        }
    }
}

@Composable
private fun CallHistoryRowCard(
    item: CallHistoryItem,
    currentUserId: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val strings = rememberAppStrings()
    val outgoing = item.isOutgoing(currentUserId)
    val normalizedStatus = item.status.trim().lowercase()
    val isMissedOrDeclined = !outgoing && normalizedStatus in setOf("missed", "declined")
    val directionLabel = when {
        normalizedStatus == "missed" -> strings.callOutcomeMissed
        normalizedStatus == "declined" -> strings.callOutcomeDeclined
        outgoing -> strings.callOutcomeOutgoing
        else -> strings.callOutcomeIncoming
    }
    val typeLabel = if (item.isVideoCall()) strings.callTypeVideo else strings.callTypeVoice
    val detailText = if (item.durationSec > 0L) {
        "$directionLabel • $typeLabel (${formatDuration(item.durationSec)})"
    } else {
        "$directionLabel • $typeLabel"
    }
    val directionIcon = when {
        isMissedOrDeclined -> Icons.AutoMirrored.Rounded.CallMissed
        outgoing -> Icons.AutoMirrored.Rounded.CallMade
        else -> Icons.AutoMirrored.Rounded.CallReceived
    }
    val statusTint = if (isMissedOrDeclined) ErrorRose else SuccessEmerald

    SoftElevatedCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("call_history_item_${item.callId}"),
        onClick = onClick,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            UserAvatar(
                name = item.conversationTitle,
                colorIndex = item.conversationColorIndex,
                isGroup = item.isGroup,
                size = 48.dp,
                avatarData = item.conversationAvatarData,
            )
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.conversationTitle,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(3.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Icon(
                        imageVector = directionIcon,
                        contentDescription = null,
                        tint = statusTint,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = detailText,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isMissedOrDeclined) ErrorRose else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            Column(horizontalAlignment = Alignment.End) {
                Icon(
                    imageVector = if (item.isVideoCall()) Icons.Rounded.Videocam else Icons.Rounded.Call,
                    contentDescription = typeLabel,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.height(4.dp))
                val callTimeText = remember(item.createdAt?.seconds, strings.isBangla) {
                    formatRelativeTime(item.createdAt, isBangla = strings.isBangla)
                }
                Text(
                    text = callTimeText,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ConversationRowCard(
    conversation: Conversation,
    currentUserId: String,
    isLocked: Boolean = false,
    searchQuery: String = "",
    searchMatchSnippet: String? = null,
    matchedParticipantBadge: String? = null,
    presenceMap: Map<String, UserPresence?> = emptyMap(),
    nowMillis: Long = System.currentTimeMillis(),
    onClick: () -> Unit,
    onToggleArchive: () -> Unit = {},
    onToggleMute: () -> Unit = {},
    onToggleLock: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val strings = rememberAppStrings()
    val haptic = LocalHapticFeedback.current
    var showCardMenu by remember { mutableStateOf(false) }

    val displayName = conversation.displayTitle(currentUserId, isBangla = strings.isBangla)
    val unreadCount = conversation.unreadFor(currentUserId)
    val rowTime = conversation.lastMessageAt ?: conversation.createdAt
    val timestampText = remember(rowTime?.seconds, strings.isBangla, nowMillis) {
        formatRelativeTime(rowTime, isBangla = strings.isBangla)
    }
    val isGroup = conversation.isGroup()
    val isArchived = conversation.isArchivedBy(currentUserId)
    val isMuted = conversation.isMutedBy(currentUserId)

    val partnerUid = conversation.directPartnerUid(currentUserId)
    val partnerPresence = partnerUid?.let { presenceMap[it] }
    val isDirectOnline = !isGroup && partnerPresence?.isEffectivelyOnline(nowMillis) == true
    val groupOnlinePeers = if (isGroup) {
        conversation.memberUids.count { uid ->
            uid != currentUserId && presenceMap[uid]?.isEffectivelyOnline(nowMillis) == true
        }
    } else {
        0
    }
    val avatarOnlineFlag: Boolean? = if (isGroup) {
        if (groupOnlinePeers > 0) true else null
    } else {
        isDirectOnline
    }

    val isClearedLatest = conversation.isClearedLatestMessage(currentUserId)
    val effectiveLastText = if (isClearedLatest) "" else conversation.lastMessageText
    val lastMsgSentByMe = effectiveLastText.isNotBlank() &&
        conversation.lastMessageSenderId == currentUserId
    val lastMsgMillis = conversation.lastMessageAt?.toDate()?.time ?: 0L
    val lastMsgSeenByOther = lastMsgSentByMe && lastMsgMillis > 0L && conversation.lastReadAt.entries.any { (uid, ts) ->
        uid != currentUserId && uid in conversation.memberUids && ts.toDate().time >= lastMsgMillis
    }

    val snippetPrefix = when {
        effectiveLastText.isBlank() -> ""
        lastMsgSentByMe -> strings.youPrefix
        isGroup -> {
            val senderName = conversation.memberNames[conversation.lastMessageSenderId]
                ?.trim()
                ?.substringBefore(" ")
                .orEmpty()
            if (senderName.isNotBlank()) "$senderName: " else ""
        }
        else -> ""
    }
    val snippetText = when {
        !searchMatchSnippet.isNullOrBlank() -> searchMatchSnippet
        effectiveLastText.isBlank() -> strings.sayHelloOnFaizo
        else -> "$snippetPrefix$effectiveLastText"
    }

    Box(modifier = modifier.fillMaxWidth()) {
        SoftElevatedCard(
            containerColor = if (unreadCount > 0) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.22f)
            } else {
                MaterialTheme.colorScheme.surface
            },
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .combinedClickable(
                    onClick = onClick,
                    onLongClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        showCardMenu = true
                    },
                )
                .testTag("conversation_card_${conversation.id}"),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(contentAlignment = Alignment.Center) {
                    UserAvatar(
                        name = displayName,
                        colorIndex = conversation.displayColorIndex(currentUserId),
                        isGroup = isGroup,
                        size = 52.dp,
                        isOnline = avatarOnlineFlag,
                        avatarData = conversation.displayAvatarData(currentUserId),
                        modifier = if (unreadCount > 0) {
                            Modifier
                                .border(
                                    width = 2.dp,
                                    color = MaterialTheme.colorScheme.secondary,
                                    shape = CircleShape,
                                )
                                .padding(3.dp)
                        } else {
                            Modifier
                        },
                    )
                }

                Spacer(Modifier.width(14.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = displayName,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = if (unreadCount > 0) FontWeight.Bold else FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false),
                            )
                            if (isGroup) {
                                Spacer(Modifier.width(6.dp))
                                Surface(
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    shape = RoundedCornerShape(6.dp),
                                ) {
                                    Text(
                                        text = if (groupOnlinePeers > 0) {
                                            "${conversation.memberUids.size} • $groupOnlinePeers ${strings.onlineLabel.lowercase()}"
                                        } else {
                                            "${conversation.memberUids.size}"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                                    )
                                }
                            } else if (isDirectOnline) {
                                Spacer(Modifier.width(6.dp))
                                Surface(
                                    color = Color(0xFF10B981).copy(alpha = 0.14f),
                                    shape = RoundedCornerShape(6.dp),
                                    modifier = Modifier.testTag("presence_badge_${conversation.id}"),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                                    ) {
                                        PresenceStatusDot(isOnline = true, size = 6.dp)
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            text = strings.onlineLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color(0xFF047857),
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(Modifier.width(8.dp))
                        if (isLocked) {
                            Icon(
                                imageVector = Icons.Rounded.Lock,
                                contentDescription = strings.lockChatAction,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .size(14.dp)
                                    .testTag("locked_badge_${conversation.id}"),
                            )
                            Spacer(Modifier.width(4.dp))
                        }
                        if (isMuted) {
                            Icon(
                                imageVector = Icons.Rounded.NotificationsOff,
                                contentDescription = strings.mutedBadgeLabel,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier
                                    .size(14.dp)
                                    .testTag("muted_badge_${conversation.id}"),
                            )
                            Spacer(Modifier.width(4.dp))
                        }
                        Text(
                            text = timestampText,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (unreadCount > 0) {
                                MaterialTheme.colorScheme.secondary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            fontWeight = if (unreadCount > 0) FontWeight.Bold else FontWeight.Normal,
                        )
                    }

                    Spacer(Modifier.height(4.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (lastMsgSentByMe && searchMatchSnippet.isNullOrBlank()) {
                            val isPending = conversation.isPendingSync && !lastMsgSeenByOther
                            Icon(
                                imageVector = when {
                                    isPending -> Icons.Rounded.Schedule
                                    lastMsgSeenByOther -> Icons.Rounded.DoneAll
                                    else -> Icons.Rounded.Done
                                },
                                contentDescription = when {
                                    isPending -> strings.queuedOfflineDesc
                                    lastMsgSeenByOther -> strings.seenDesc
                                    else -> strings.sentDesc
                                },
                                tint = when {
                                    isPending -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f)
                                    lastMsgSeenByOther -> MaterialTheme.colorScheme.primary
                                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.size(15.dp),
                            )
                            Spacer(Modifier.width(4.dp))
                        }

                        val primaryColor = MaterialTheme.colorScheme.primary
                        val primaryContainerColor = MaterialTheme.colorScheme.primaryContainer
                        val highlightedSnippet = remember(
                            snippetText,
                            searchQuery,
                            primaryColor,
                            primaryContainerColor,
                        ) {
                            if (searchQuery.isBlank()) {
                                AnnotatedString(snippetText)
                            } else {
                                highlightSearchTerms(
                                    text = snippetText,
                                    query = searchQuery,
                                    highlightColor = primaryColor,
                                    highlightContainer = primaryContainerColor,
                                )
                            }
                        }
                        Text(
                            text = highlightedSnippet,
                            style = MaterialTheme.typography.bodyMedium,
                            color = when {
                                !searchMatchSnippet.isNullOrBlank() -> MaterialTheme.colorScheme.secondary
                                unreadCount > 0 -> MaterialTheme.colorScheme.onSurface
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            fontWeight = if (unreadCount > 0 || !searchMatchSnippet.isNullOrBlank()) FontWeight.Medium else FontWeight.Normal,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        if (unreadCount > 0) {
                            Spacer(Modifier.width(10.dp))
                            UnreadBadge(count = unreadCount)
                        }
                    }

                    if (!matchedParticipantBadge.isNullOrBlank() && isGroup && searchQuery.isNotBlank()) {
                        Spacer(Modifier.height(6.dp))
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                            shape = RoundedCornerShape(8.dp),
                        ) {
                            Text(
                                text = "${strings.participantPrefix}: $matchedParticipantBadge",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                            )
                        }
                    }
                }
            }
        }

        DropdownMenu(
            expanded = showCardMenu,
            onDismissRequest = { showCardMenu = false },
        ) {
            DropdownMenuItem(
                text = {
                    Text(if (isMuted) strings.unmuteChatAction else strings.muteChatAction)
                },
                leadingIcon = {
                    Icon(
                        imageVector = if (isMuted) Icons.Rounded.NotificationsActive else Icons.Rounded.NotificationsOff,
                        contentDescription = null,
                    )
                },
                onClick = {
                    showCardMenu = false
                    onToggleMute()
                },
            )
            DropdownMenuItem(
                text = {
                    Text(if (isArchived) strings.unarchiveChatAction else strings.archiveChatAction)
                },
                leadingIcon = {
                    Icon(
                        imageVector = if (isArchived) Icons.Rounded.Unarchive else Icons.Rounded.Archive,
                        contentDescription = null,
                    )
                },
                onClick = {
                    showCardMenu = false
                    onToggleArchive()
                },
            )
            DropdownMenuItem(
                text = {
                    Text(if (isLocked) strings.unlockChatAction else strings.lockChatAction)
                },
                leadingIcon = {
                    Icon(
                        imageVector = if (isLocked) Icons.Rounded.LockOpen else Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                },
                onClick = {
                    showCardMenu = false
                    onToggleLock()
                },
                modifier = Modifier.testTag("card_lock_menu_${conversation.id}"),
            )
        }
    }
}

@Composable
private fun SearchMessageHitCard(
    hit: MessageSearchHit,
    currentUserId: String,
    searchQuery: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val strings = rememberAppStrings()
    val msg = hit.message
    val senderLabel = if (msg.senderId == currentUserId) {
        strings.youSuffix
    } else {
        msg.senderName.ifBlank { strings.memberFallback }
    }
    val timestampText = remember(msg.createdAt?.seconds, strings.isBangla) {
        formatRelativeTime(msg.createdAt, isBangla = strings.isBangla)
    }
    val primaryColor = MaterialTheme.colorScheme.primary
    val primaryContainerColor = MaterialTheme.colorScheme.primaryContainer
    val highlightedBody = remember(
        senderLabel,
        msg.text,
        searchQuery,
        primaryColor,
        primaryContainerColor,
    ) {
        if (searchQuery.isBlank()) {
            AnnotatedString("$senderLabel: ${msg.text}")
        } else {
            highlightSearchTerms(
                text = "$senderLabel: ${msg.text}",
                query = searchQuery,
                highlightColor = primaryColor,
                highlightContainer = primaryContainerColor,
            )
        }
    }

    SoftElevatedCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("search_message_hit_${msg.id}"),
        onClick = onClick,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            UserAvatar(
                name = hit.conversationTitle,
                colorIndex = hit.avatarColorIndex,
                isGroup = hit.isGroup,
                size = 42.dp,
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = hit.conversationTitle,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = timestampText,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.height(3.dp))
                Text(
                    text = highlightedBody,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

private fun highlightSearchTerms(
    text: String,
    query: String,
    highlightColor: Color,
    highlightContainer: Color,
): AnnotatedString {
    val trimmed = query.trim()
    if (trimmed.isBlank() || text.isBlank()) return AnnotatedString(text)
    val tokens = trimmed.split(Regex("\\s+")).filter { it.isNotBlank() }.distinct()
    return buildAnnotatedString {
        append(text)
        val lower = text.lowercase()
        val fullIdx = lower.indexOf(trimmed.lowercase())
        if (fullIdx >= 0) {
            addStyle(
                style = SpanStyle(
                    color = highlightColor,
                    background = highlightContainer,
                    fontWeight = FontWeight.Bold,
                ),
                start = fullIdx,
                end = fullIdx + trimmed.length,
            )
        } else {
            tokens.forEach { token ->
                var searchFrom = 0
                val tokenLower = token.lowercase()
                while (searchFrom < lower.length) {
                    val idx = lower.indexOf(tokenLower, startIndex = searchFrom)
                    if (idx < 0) break
                    addStyle(
                        style = SpanStyle(
                            color = highlightColor,
                            background = highlightContainer,
                            fontWeight = FontWeight.Bold,
                        ),
                        start = idx,
                        end = idx + token.length,
                    )
                    searchFrom = idx + token.length
                }
            }
        }
    }
}

@Composable
private fun EmptyChatListView(
    isFiltered: Boolean,
    isArchivedFilter: Boolean = false,
    isLockedFilter: Boolean = false,
    onFindFriendsClick: () -> Unit,
    onCreateGroupClick: () -> Unit,
    onClearFilters: () -> Unit,
) {
    val strings = rememberAppStrings()
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.widthIn(max = 360.dp),
        ) {
            if (isLockedFilter) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
                Spacer(Modifier.height(14.dp))
                Text(
                    text = strings.emptyLockedTitle,
                    style = MaterialTheme.typography.titleMedium,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = strings.emptyLockedSubtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            } else if (isArchivedFilter) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Archive,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.height(14.dp))
                Text(
                    text = strings.emptyArchivedTitle,
                    style = MaterialTheme.typography.titleMedium,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = strings.emptyArchivedSubtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            } else if (!isFiltered) {
                Image(
                    painter = painterResource(id = R.drawable.img_empty_chats_1795277798620),
                    contentDescription = strings.emptyChatsTitle,
                    modifier = Modifier
                        .size(168.dp)
                        .clip(RoundedCornerShape(24.dp)),
                    contentScale = ContentScale.Crop,
                )
                Spacer(Modifier.height(18.dp))
                Text(
                    text = strings.emptyChatsTitle,
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = strings.emptyChatsSubtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(20.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = onFindFriendsClick,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("empty_find_friends_button"),
                    ) {
                        Icon(Icons.Rounded.PersonSearch, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(strings.findFriendsTitle)
                    }
                    OutlinedButton(
                        onClick = onCreateGroupClick,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("empty_create_group_button"),
                    ) {
                        Icon(Icons.Rounded.Groups, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(strings.groupChatsTitle)
                    }
                }
            } else {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.height(14.dp))
                Text(
                    text = strings.noMatchingConversations,
                    style = MaterialTheme.typography.titleMedium,
                )
                Spacer(Modifier.height(12.dp))
                OutlinedButton(
                    onClick = onClearFilters,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.minimumInteractiveComponentSize(),
                ) {
                    Text(strings.resetSearchFilters)
                }
            }
        }
    }
}
