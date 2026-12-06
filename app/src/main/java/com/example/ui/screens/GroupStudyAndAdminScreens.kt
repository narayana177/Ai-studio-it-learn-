package com.example.ui.screens

import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.data.model.AcademicSubject
import com.example.data.model.ContentType
import com.example.data.model.DiplomaBranch
import com.example.data.model.StudyMessage
import com.example.data.model.StudyMessageType
import com.example.data.repository.GroupStudyRepository
import com.example.firebase.attemptAutoSignIn
import com.example.firebase.authStateFlow
import com.example.firebase.onGoogleSignInClicked
import com.example.firebase.signOutUser
import com.example.ui.theme.GlassBadge
import com.example.ui.theme.GlassCard
import com.example.ui.theme.LiquidGlassBackground
import com.example.ui.theme.SubjectCodePill
import com.example.ui.theme.itLearnFilterChipBorder
import com.example.ui.theme.itLearnFilterChipColors
import com.example.ui.theme.itLearnOutlinedButtonBorder
import com.example.ui.theme.itLearnOutlinedButtonColors
import com.example.ui.theme.itLearnTextFieldColors
import com.example.ui.theme.screenHeadingColor
import com.example.viewmodel.FirestoreUiState
import com.example.viewmodel.GroupStudyViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

@Composable
fun GoogleSignInButton(
    label: String = "Sign in with Google",
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    var isLoading by remember { mutableStateOf(false) }

    Button(
        onClick = {
            isLoading = true
            onGoogleSignInClicked(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = {
                    isLoading = false
                    onAuthSuccess()
                },
                onAuthError = { msg ->
                    isLoading = false
                    onAuthError(msg)
                },
                scope = scope,
                onAuthCancelled = { isLoading = false },
            )
        },
        enabled = !isLoading,
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
        ),
        modifier = modifier
            .height(50.dp)
            .testTag("google_sign_in_button"),
        shape = RoundedCornerShape(14.dp),
    ) {
        if (isLoading) {
            CircularProgressIndicator(
                modifier = Modifier.size(22.dp),
                color = MaterialTheme.colorScheme.onPrimary,
                strokeWidth = 2.dp,
            )
        } else {
            Text(label, style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
fun GroupStudyGateScreen(
    branchCode: String,
    curriculumCode: String,
    semester: Int,
    subjects: List<AcademicSubject>,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val currentUser by Firebase.auth.authStateFlow()
        .collectAsStateWithLifecycle(initialValue = Firebase.auth.currentUser)
    var authError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        if (Firebase.auth.currentUser == null) {
            attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = {},
                onUnauthenticated = {},
                scope = scope,
            )
        }
    }

    val user = currentUser
    if (user == null) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .padding(20.dp),
            contentAlignment = Alignment.Center,
        ) {
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 520.dp),
            ) {
                Icon(
                    Icons.Filled.Groups,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(36.dp),
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "Verify Student Identity for Group Study",
                    style = MaterialTheme.typography.headlineSmall,
                    color = screenHeadingColor(),
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Browsing subjects, PDFs, videos, and AI Tutor requires no sign-in. To prevent spam and support safe moderation in real-time Group Study rooms, please sign in with Google.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (!authError.isNullOrBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = authError.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                Spacer(Modifier.height(16.dp))
                GoogleSignInButton(
                    label = "Continue with Google for Group Study",
                    onAuthSuccess = { authError = null },
                    onAuthError = { authError = it },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    } else {
        key(user.uid) {
            val vm: GroupStudyViewModel = viewModel(
                key = user.uid,
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY])
                        val dbId = app.getString(R.string.firestore_database_id)
                        val db = FirebaseFirestore.getInstance(dbId)
                        GroupStudyViewModel(GroupStudyRepository(db), user.uid)
                    }
                },
            )
            GroupStudyContent(
                viewModel = vm,
                currentUserId = user.uid,
                branchCode = branchCode,
                curriculumCode = curriculumCode,
                semester = semester,
                subjects = subjects,
                onSignOut = { signOutUser(credentialManager, scope) },
                modifier = modifier,
            )
        }
    }
}

@Composable
private fun GroupStudyContent(
    viewModel: GroupStudyViewModel,
    currentUserId: String,
    branchCode: String,
    curriculumCode: String,
    semester: Int,
    subjects: List<AcademicSubject>,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val roomsState by viewModel.roomsState.collectAsStateWithLifecycle()
    val selectedRoomId by viewModel.selectedRoomId.collectAsStateWithLifecycle()
    val messagesState by viewModel.activeRoomMessagesState.collectAsStateWithLifecycle()
    val blockedUsersState by viewModel.blockedUsersState.collectAsStateWithLifecycle()
    val announcementsState by viewModel.announcementsState.collectAsStateWithLifecycle()
    val banner by viewModel.actionBanner.collectAsStateWithLifecycle()
    val isAdmin by viewModel.isAdminVerified.collectAsStateWithLifecycle()

    var showCreateRoomDialog by remember { mutableStateOf(false) }
    var reportTarget by remember { mutableStateOf<StudyMessage?>(null) }
    var messageInput by remember { mutableStateOf("") }
    var messageType by remember { mutableStateOf(StudyMessageType.DISCUSSION) }

    val blockedIds = remember(blockedUsersState) {
        (blockedUsersState as? FirestoreUiState.Success)?.data?.map { it.blockedUserId }?.toSet() ?: emptySet()
    }

    if (selectedRoomId == null) {
        LazyColumn(
            modifier = modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 840.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(
                            text = "Group Study",
                            style = MaterialTheme.typography.headlineMedium,
                            color = screenHeadingColor(),
                        )
                        Text(
                            text = "Subject study rooms & announcements",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Row {
                        IconButton(onClick = { showCreateRoomDialog = true }, modifier = Modifier.testTag("create_room_button")) {
                            Icon(
                                Icons.Filled.Add,
                                contentDescription = "Create study room",
                                tint = MaterialTheme.colorScheme.onBackground,
                            )
                        }
                        IconButton(onClick = onSignOut, modifier = Modifier.testTag("group_sign_out_button")) {
                            Icon(
                                Icons.Filled.Logout,
                                contentDescription = "Sign out",
                                tint = MaterialTheme.colorScheme.onBackground,
                            )
                        }
                    }
                }
            }

            if (!banner.isNullOrBlank()) {
                item {
                    GlassCard(modifier = Modifier.fillMaxWidth().widthIn(max = 840.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = banner.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(onClick = { viewModel.clearBanner() }) { Text("OK") }
                        }
                    }
                }
            }

            // Official Announcements
            if (announcementsState is FirestoreUiState.Success) {
                val anns = (announcementsState as FirestoreUiState.Success).data
                if (anns.isNotEmpty()) {
                    item {
                        Text(
                            text = "Announcements",
                            style = MaterialTheme.typography.titleMedium,
                            color = screenHeadingColor(),
                            modifier = Modifier.fillMaxWidth().widthIn(max = 840.dp),
                        )
                    }
                    items(anns.take(3), key = { "ann_${it.id}" }) { ann ->
                        GlassCard(modifier = Modifier.fillMaxWidth().widthIn(max = 840.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.Campaign, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = ann.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = ann.body,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            when (val state = roomsState) {
                FirestoreUiState.Loading -> {
                    item { CircularProgressIndicator(color = MaterialTheme.colorScheme.primary) }
                }
                is FirestoreUiState.Error -> {
                    item {
                        GlassCard(modifier = Modifier.fillMaxWidth().widthIn(max = 840.dp)) {
                            Text(
                                text = "Unable to load study rooms",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = state.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                }
                is FirestoreUiState.Success -> {
                    if (state.data.isEmpty()) {
                        item {
                            GlassCard(modifier = Modifier.fillMaxWidth().widthIn(max = 840.dp)) {
                                Text(
                                    text = "No study rooms yet",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "Create the first subject study room for $branchCode • $curriculumCode Sem $semester.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Spacer(Modifier.height(10.dp))
                                Button(
                                    onClick = { showCreateRoomDialog = true },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.primary,
                                        contentColor = MaterialTheme.colorScheme.onPrimary,
                                    ),
                                ) {
                                    Text("Create Study Room")
                                }
                            }
                        }
                    } else {
                        items(state.data, key = { it.id }) { room ->
                            GlassCard(
                                modifier = Modifier.fillMaxWidth().widthIn(max = 840.dp),
                                onClick = { viewModel.selectRoom(room.id) },
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    SubjectCodePill(code = room.subjectCode)
                                    GlassBadge(label = "${room.branchCode} • ${room.curriculumCode} Sem ${room.semester}")
                                }
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = room.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                if (room.description.isNotBlank()) {
                                    Text(
                                        text = room.description,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    } else {
        // Inside Active Room
        val activeRoom = (roomsState as? FirestoreUiState.Success)?.data?.firstOrNull { it.id == selectedRoomId }
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp, vertical = 8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { viewModel.selectRoom(null) }) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back to rooms",
                        tint = MaterialTheme.colorScheme.onBackground,
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = activeRoom?.title ?: "Study Room",
                        style = MaterialTheme.typography.titleMedium,
                        color = screenHeadingColor(),
                    )
                    Text(
                        text = activeRoom?.subjectCode.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                when (val msgState = messagesState) {
                    FirestoreUiState.Loading -> item { CircularProgressIndicator(color = MaterialTheme.colorScheme.primary) }
                    is FirestoreUiState.Error -> item {
                        Text(msgState.message, color = MaterialTheme.colorScheme.error)
                    }
                    is FirestoreUiState.Success -> {
                        val visible = msgState.data.filterNot { it.senderId in blockedIds }
                        if (visible.isEmpty()) {
                            item {
                                GlassCard(modifier = Modifier.fillMaxWidth()) {
                                    Text(
                                        text = "No messages yet. Start the discussion!",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        } else {
                            items(visible, key = { it.id }) { msg ->
                                val isMine = msg.senderId == currentUserId
                                val bubbleContentColor = if (isMine) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                }
                                GlassCard(
                                    modifier = Modifier.fillMaxWidth(),
                                    containerColor = if (isMine) MaterialTheme.colorScheme.primaryContainer else null,
                                    contentColor = bubbleContentColor,
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = msg.senderName,
                                                style = MaterialTheme.typography.labelLarge,
                                                color = bubbleContentColor,
                                            )
                                            GlassBadge(label = StudyMessageType.fromRaw(msg.messageType).label)
                                        }
                                        if (!isMine) {
                                            Row {
                                                IconButton(onClick = { reportTarget = msg }, modifier = Modifier.size(32.dp)) {
                                                    Icon(
                                                        Icons.Filled.Flag,
                                                        contentDescription = "Report message",
                                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        modifier = Modifier.size(18.dp),
                                                    )
                                                }
                                                IconButton(onClick = { viewModel.blockUser(msg.senderId) }, modifier = Modifier.size(32.dp)) {
                                                    Icon(
                                                        Icons.Filled.Block,
                                                        contentDescription = "Block user",
                                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        modifier = Modifier.size(18.dp),
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = msg.body,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = bubbleContentColor,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Message Type & Input
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val allowedTypes = if (isAdmin) StudyMessageType.entries else listOf(StudyMessageType.DISCUSSION, StudyMessageType.QUESTION)
                allowedTypes.forEach { t ->
                    val selected = messageType == t
                    FilterChip(
                        selected = selected,
                        onClick = { messageType = t },
                        colors = itLearnFilterChipColors(),
                        border = itLearnFilterChipBorder(selected),
                        label = { Text(t.label) },
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = messageInput,
                    onValueChange = { messageInput = it },
                    placeholder = { Text("Share a doubt or study tip…") },
                    colors = itLearnTextFieldColors(),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f),
                    maxLines = 3,
                )
                Spacer(Modifier.width(6.dp))
                IconButton(
                    onClick = {
                        val text = messageInput
                        messageInput = ""
                        selectedRoomId?.let { rid ->
                            viewModel.sendMessage(rid, activeRoom?.branchCode ?: branchCode, messageType, text)
                        }
                    },
                    enabled = messageInput.isNotBlank(),
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.Send,
                        contentDescription = "Send",
                        tint = if (messageInput.isNotBlank()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                    )
                }
            }
        }
    }

    if (showCreateRoomDialog) {
        var roomTitle by remember { mutableStateOf("") }
        var subjCode by remember { mutableStateOf(subjects.firstOrNull()?.code ?: "AI-403") }
        var roomDesc by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCreateRoomDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            titleContentColor = MaterialTheme.colorScheme.onSurface,
            textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            title = { Text("Create Study Room") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = roomTitle,
                        onValueChange = { roomTitle = it },
                        label = { Text("Room Title") },
                        colors = itLearnTextFieldColors(),
                        singleLine = true,
                    )
                    OutlinedTextField(
                        value = subjCode,
                        onValueChange = { subjCode = it },
                        label = { Text("Subject Code (e.g. AI-403)") },
                        colors = itLearnTextFieldColors(),
                        singleLine = true,
                    )
                    OutlinedTextField(
                        value = roomDesc,
                        onValueChange = { roomDesc = it },
                        label = { Text("Topic / Goal (Optional)") },
                        colors = itLearnTextFieldColors(),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.createRoom(roomTitle, branchCode, curriculumCode, semester, subjCode, roomDesc)
                        showCreateRoomDialog = false
                    },
                    enabled = roomTitle.trim().length >= 3 && subjCode.isNotBlank(),
                ) { Text("Create") }
            },
            dismissButton = {
                TextButton(onClick = { showCreateRoomDialog = false }) { Text("Cancel") }
            },
        )
    }

    reportTarget?.let { target ->
        var reason by remember { mutableStateOf("Spam or off-topic content") }
        AlertDialog(
            onDismissRequest = { reportTarget = null },
            containerColor = MaterialTheme.colorScheme.surface,
            titleContentColor = MaterialTheme.colorScheme.onSurface,
            textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            title = { Text("Report Message") },
            text = {
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = { Text("Reason") },
                    colors = itLearnTextFieldColors(),
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.reportMessage(target.roomId, target.id, target.senderId, reason)
                        reportTarget = null
                    },
                    enabled = reason.trim().length >= 3,
                ) { Text("Submit Report") }
            },
            dismissButton = {
                TextButton(onClick = { reportTarget = null }) { Text("Cancel") }
            },
        )
    }
}

@Composable
fun AdminPortalScreen(
    branches: List<DiplomaBranch>,
    subjects: List<AcademicSubject>,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val currentUser by Firebase.auth.authStateFlow()
        .collectAsStateWithLifecycle(initialValue = Firebase.auth.currentUser)
    var authError by remember { mutableStateOf<String?>(null) }

    LiquidGlassBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack, modifier = Modifier.minimumInteractiveComponentSize()) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = MaterialTheme.colorScheme.onBackground,
                    )
                }
                Text(
                    text = "Admin Portal",
                    style = MaterialTheme.typography.titleLarge,
                    color = screenHeadingColor(),
                    modifier = Modifier.weight(1f),
                )
                if (currentUser != null) {
                    IconButton(onClick = { signOutUser(credentialManager, scope) }) {
                        Icon(
                            Icons.Filled.Logout,
                            contentDescription = "Admin sign out",
                            tint = MaterialTheme.colorScheme.onBackground,
                        )
                    }
                }
            }

            val user = currentUser
            if (user == null) {
                Box(modifier = Modifier.fillMaxSize().padding(20.dp), contentAlignment = Alignment.Center) {
                    GlassCard(modifier = Modifier.fillMaxWidth().widthIn(max = 520.dp)) {
                        Icon(
                            Icons.Filled.AdminPanelSettings,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(38.dp),
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = "Server-Verified Admin Login",
                            style = MaterialTheme.typography.headlineSmall,
                            color = screenHeadingColor(),
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Admin access is restricted to authorized accounts verified by Firebase Auth and server security rules. No default passwords or client-side role switches exist.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (!authError.isNullOrBlank()) {
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = authError.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                        Spacer(Modifier.height(16.dp))
                        GoogleSignInButton(
                            label = "Admin Sign in with Google",
                            onAuthSuccess = { authError = null },
                            onAuthError = { authError = it },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            } else {
                key(user.uid) {
                    val vm: GroupStudyViewModel = viewModel(
                        key = "admin_${user.uid}",
                        factory = viewModelFactory {
                            initializer {
                                val app = checkNotNull(this[APPLICATION_KEY])
                                val dbId = app.getString(R.string.firestore_database_id)
                                GroupStudyViewModel(GroupStudyRepository(FirebaseFirestore.getInstance(dbId)), user.uid)
                            }
                        },
                    )
                    val isAdminVerified by vm.isAdminVerified.collectAsStateWithLifecycle()
                    val banner by vm.actionBanner.collectAsStateWithLifecycle()

                    if (!isAdminVerified) {
                        Box(modifier = Modifier.fillMaxSize().padding(20.dp), contentAlignment = Alignment.Center) {
                            GlassCard(modifier = Modifier.fillMaxWidth().widthIn(max = 520.dp)) {
                                Text(
                                    text = "Authorization Required",
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = "Signed in as ${user.email ?: user.uid}, which does not hold server-verified Admin privileges in /admins.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Spacer(Modifier.height(14.dp))
                                OutlinedButton(
                                    onClick = { signOutUser(credentialManager, scope) },
                                    colors = itLearnOutlinedButtonColors(),
                                    border = itLearnOutlinedButtonBorder(),
                                ) {
                                    Text("Sign Out")
                                }
                            }
                        }
                    } else {
                        AuthorizedAdminDashboard(
                            vm = vm,
                            banner = banner,
                            branches = branches,
                            subjects = subjects,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AuthorizedAdminDashboard(
    vm: GroupStudyViewModel,
    banner: String?,
    branches: List<DiplomaBranch>,
    subjects: List<AcademicSubject>,
) {
    val context = LocalContext.current
    var branchCode by remember { mutableStateOf(branches.firstOrNull()?.code ?: "AI") }
    var curriculumCode by remember { mutableStateOf("C-23") }
    var semester by remember { mutableIntStateOf(4) }
    var subjectCode by remember { mutableStateOf("AI-403") }
    var unitTitle by remember { mutableStateOf("") }
    var topicTitle by remember { mutableStateOf("") }
    var contentType by remember { mutableStateOf(ContentType.UNIT_NOTES) }
    var examType by remember { mutableStateOf("") }
    var academicYear by remember { mutableStateOf("2025-26") }
    var description by remember { mutableStateOf("") }
    var pickedFileName by remember { mutableStateOf<String?>(null) }
    var pickedFileError by remember { mutableStateOf<String?>(null) }

    var annTitle by remember { mutableStateOf("") }
    var annBody by remember { mutableStateOf("") }

    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            val mime = context.contentResolver.getType(uri).orEmpty()
            val allowed = mime in setOf(
                "application/pdf", "image/jpeg", "image/png", "image/webp", "video/mp4", "video/webm"
            )
            if (!allowed) {
                pickedFileError = "Unsupported MIME type ($mime). Allowed: PDF, JPEG, PNG, WebP, MP4, WebM."
                pickedFileName = null
            } else {
                pickedFileError = null
                context.contentResolver.query(uri, null, null, null, null)?.use { c ->
                    val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    pickedFileName = if (idx >= 0 && c.moveToFirst()) c.getString(idx) else uri.lastPathSegment
                }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            modifier = Modifier.widthIn(max = 720.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.VerifiedUser, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Verified Administrator Workspace",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Subjects indexed: ${subjects.size} • Private Supabase bucket: it-learn-content (100 MiB limit)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (!banner.isNullOrBlank()) {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = banner,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(onClick = { vm.clearBanner() }) { Text("Dismiss") }
                    }
                }
            }

            // Live Firestore Official Announcement Publisher
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "Publish Official Announcement (Live Firestore)",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = annTitle,
                    onValueChange = { annTitle = it },
                    label = { Text("Announcement Title") },
                    colors = itLearnTextFieldColors(),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = annBody,
                    onValueChange = { annBody = it },
                    label = { Text("Message to Students") },
                    colors = itLearnTextFieldColors(),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = {
                        vm.publishAnnouncement(annTitle, annBody, branchCode, curriculumCode)
                        annTitle = ""
                        annBody = ""
                    },
                    enabled = annTitle.trim().length >= 3 && annBody.trim().length >= 3,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                ) {
                    Text("Publish Announcement")
                }
            }

            // Academic Material Upload Validator & Staging
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "Upload Academic Material",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    branches.forEach { b ->
                        val selected = branchCode == b.code
                        FilterChip(
                            selected = selected,
                            onClick = { branchCode = b.code },
                            colors = itLearnFilterChipColors(),
                            border = itLearnFilterChipBorder(selected),
                            label = { Text(b.code) },
                        )
                    }
                    listOf("C-23", "C-26").forEach { c ->
                        val selected = curriculumCode == c
                        FilterChip(
                            selected = selected,
                            onClick = { curriculumCode = c },
                            colors = itLearnFilterChipColors(),
                            border = itLearnFilterChipBorder(selected),
                            label = { Text(c) },
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    (1..6).forEach { sem ->
                        val selected = semester == sem
                        FilterChip(
                            selected = selected,
                            onClick = { semester = sem },
                            colors = itLearnFilterChipColors(),
                            border = itLearnFilterChipBorder(selected),
                            label = { Text("Sem $sem") },
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = subjectCode,
                    onValueChange = { subjectCode = it },
                    label = { Text("Subject Code (e.g. AI-403)") },
                    colors = itLearnTextFieldColors(),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = unitTitle,
                    onValueChange = { unitTitle = it },
                    label = { Text("Unit Title") },
                    colors = itLearnTextFieldColors(),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = topicTitle,
                    onValueChange = { topicTitle = it },
                    label = { Text("Topic Title") },
                    colors = itLearnTextFieldColors(),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ContentType.entries.forEach { ct ->
                        val selected = contentType == ct
                        FilterChip(
                            selected = selected,
                            onClick = { contentType = ct },
                            colors = itLearnFilterChipColors(),
                            border = itLearnFilterChipBorder(selected),
                            label = { Text(ct.label) },
                        )
                    }
                }
                if (contentType.category == "Exams") {
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(
                        value = examType,
                        onValueChange = { examType = it },
                        label = { Text("Exam Type (Mid-1 / Mid-2 / Regular / Supply)") },
                        colors = itLearnTextFieldColors(),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = academicYear,
                    onValueChange = { academicYear = it },
                    label = { Text("Academic Year") },
                    colors = itLearnTextFieldColors(),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Description (Optional)") },
                    colors = itLearnTextFieldColors(),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(10.dp))
                OutlinedButton(
                    onClick = {
                        filePicker.launch(
                            arrayOf("application/pdf", "image/jpeg", "image/png", "image/webp", "video/mp4", "video/webm")
                        )
                    },
                    colors = itLearnOutlinedButtonColors(),
                    border = itLearnOutlinedButtonBorder(),
                ) {
                    Icon(Icons.Filled.UploadFile, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(pickedFileName ?: "Select File (PDF / Image / Video)")
                }
                if (!pickedFileError.isNullOrBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Text(pickedFileError.orEmpty(), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Note: Supabase Storage bucket 'it-learn-content' is private and protected by RLS. Deploy your server-authorized upload Edge Function after explicit approval to publish files directly from mobile.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
