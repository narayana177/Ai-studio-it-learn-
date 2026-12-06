package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AddComment
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.ai.AiAttachment
import com.example.ai.AiChatMessage
import com.example.ai.AiStudyViewModel
import com.example.ai.AiUiState
import com.example.ai.AttachmentKind
import com.example.ai.GroundedSourceContext
import com.example.ai.StudyLanguageMode
import com.example.ai.StudyTaskMode
import com.example.data.local.SearchIndexChunkEntity
import com.example.ui.theme.GlassBadge
import com.example.ui.theme.GlassCard
import com.example.ui.theme.RoyalBlue
import com.example.ui.theme.itLearnFilterChipBorder
import com.example.ui.theme.itLearnFilterChipColors
import com.example.ui.theme.itLearnTextFieldColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val SUPPORTED_PICKER_MIMES = arrayOf(
    "application/pdf",
    "image/jpeg",
    "image/png",
    "image/webp",
    "text/plain",
)

@Composable
fun AiAssistantScreen(
    aiViewModel: AiStudyViewModel,
    branchCode: String,
    curriculumCode: String,
    semester: Int,
    indexedChunks: List<SearchIndexChunkEntity>,
    modifier: Modifier = Modifier,
) {
    val messages by aiViewModel.messages.collectAsStateWithLifecycle()
    val uiState by aiViewModel.uiState.collectAsStateWithLifecycle()
    val language by aiViewModel.selectedLanguage.collectAsStateWithLifecycle()
    val taskMode by aiViewModel.selectedTaskMode.collectAsStateWithLifecycle()
    val groundedSource by aiViewModel.groundedSource.collectAsStateWithLifecycle()
    val pendingAttachments by aiViewModel.pendingAttachments.collectAsStateWithLifecycle()
    val attachmentError by aiViewModel.attachmentError.collectAsStateWithLifecycle()

    var inputText by remember { mutableStateOf("") }
    var showOfflineLibraryDialog by remember { mutableStateOf(false) }
    var showClearConfirmDialog by remember { mutableStateOf(false) }

    val listState = rememberLazyListState()
    val lastMsgLength = messages.lastOrNull()?.text?.length ?: 0
    LaunchedEffect(messages.size, lastMsgLength, uiState) {
        val totalItems = messages.size + if (uiState is AiUiState.Loading || uiState is AiUiState.Error) 1 else 0
        if (totalItems > 0) {
            listState.animateScrollToItem(totalItems - 1)
        }
    }

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments(),
    ) { uris ->
        if (uris.isNotEmpty()) {
            aiViewModel.addAttachments(uris)
        }
    }

    val isBusy = uiState is AiUiState.Loading || uiState is AiUiState.Streaming
    val isProcessingAttachments = pendingAttachments.any { it.isProcessing }
    val hasReadyAttachments = pendingAttachments.any { it.isReady }
    val canSend = !isBusy && !isProcessingAttachments && (inputText.isNotBlank() || hasReadyAttachments)

    val triggerSend = {
        if (canSend) {
            val q = inputText
            inputText = ""
            aiViewModel.sendPrompt(q, branchCode, curriculumCode, semester)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .imePadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 840.dp),
        ) {
            // Gemini-only Hero Banner with New Chat & Clear Chat controls
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(100.dp)
                    .clip(RoundedCornerShape(20.dp)),
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_ai_banner),
                    contentDescription = "IT Learn AI Tutor Banner",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.horizontalGradient(
                                listOf(RoyalBlue.copy(alpha = 0.92f), RoyalBlue.copy(alpha = 0.48f))
                            )
                        )
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = "AI Tutor",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = Color.White,
                                )
                                GlassBadge(
                                    label = "Google Gemini",
                                    icon = Icons.Filled.AutoAwesome,
                                    tint = Color.White,
                                )
                            }
                            Spacer(Modifier.height(3.dp))
                            Text(
                                text = "Diploma • $branchCode • $curriculumCode Sem $semester",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.92f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (indexedChunks.isNotEmpty()) {
                                IconButton(
                                    onClick = { showOfflineLibraryDialog = true },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("ai_attach_offline_button"),
                                ) {
                                    Icon(
                                        Icons.Filled.FolderOpen,
                                        contentDescription = "Attach offline study PDF",
                                        tint = Color.White,
                                    )
                                }
                            }
                            IconButton(
                                onClick = { aiViewModel.startNewChat() },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("ai_new_chat_button"),
                            ) {
                                Icon(
                                    Icons.Filled.AddComment,
                                    contentDescription = "New chat",
                                    tint = Color.White,
                                )
                            }
                            if (messages.isNotEmpty()) {
                                IconButton(
                                    onClick = { showClearConfirmDialog = true },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("ai_clear_chat_button"),
                                ) {
                                    Icon(
                                        Icons.Filled.DeleteSweep,
                                        contentDescription = "Clear chat",
                                        tint = Color.White,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(8.dp))

            // Language & Study Task Mode Selectors (No OpenAI / Provider Selector)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                StudyLanguageMode.entries.forEach { lang ->
                    val selected = language == lang
                    FilterChip(
                        selected = selected,
                        onClick = { aiViewModel.setLanguage(lang) },
                        colors = itLearnFilterChipColors(),
                        border = itLearnFilterChipBorder(selected),
                        label = { Text(lang.label) },
                        modifier = Modifier.testTag("ai_lang_${lang.name.lowercase()}"),
                    )
                }
                StudyTaskMode.entries.forEach { mode ->
                    val selected = taskMode == mode
                    FilterChip(
                        selected = selected,
                        onClick = { aiViewModel.setTaskMode(mode) },
                        colors = itLearnFilterChipColors(),
                        border = itLearnFilterChipBorder(selected),
                        label = { Text(mode.label) },
                    )
                }
            }

            // Grounded Subject/PDF Context Banner (when jumped from Subject Details / PDF Reader / Offline Library)
            if (groundedSource != null) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            Icons.Filled.Description,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "Context: ${groundedSource!!.title} (${groundedSource!!.pageOrTimestamp})",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        IconButton(
                            onClick = { aiViewModel.attachGroundedSource(null) },
                            modifier = Modifier.size(28.dp),
                        ) {
                            Icon(
                                Icons.Filled.Close,
                                contentDescription = "Detach context",
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }
            }

            // Chat Message Feed
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (messages.isEmpty()) {
                    item {
                        EmptyAiChatCard(
                            onSuggestionClick = { prompt ->
                                inputText = prompt
                            },
                        )
                    }
                } else {
                    items(messages, key = { it.id }) { msg ->
                        AiMessageBubble(msg = msg)
                    }
                }

                if (uiState is AiUiState.Loading) {
                    item {
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(22.dp),
                                    color = MaterialTheme.colorScheme.primary,
                                    strokeWidth = 2.5.dp,
                                )
                                Text(
                                    text = "Gemini is analyzing your request…",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }
                }

                if (uiState is AiUiState.Error) {
                    val errState = uiState as AiUiState.Error
                    item {
                        GlassCard(
                            modifier = Modifier.fillMaxWidth(),
                            containerColor = MaterialTheme.colorScheme.errorContainer,
                            contentColor = MaterialTheme.colorScheme.onErrorContainer,
                        ) {
                            Text(
                                text = errState.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                            )
                            if (errState.canRetry) {
                                Spacer(Modifier.height(8.dp))
                                Button(
                                    onClick = { aiViewModel.retryLastFailed() },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.error,
                                        contentColor = MaterialTheme.colorScheme.onError,
                                    ),
                                    modifier = Modifier.testTag("ai_retry_button"),
                                ) {
                                    Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Retry")
                                }
                            }
                        }
                    }
                }
            }

            // Attachment Error Banner
            if (!attachmentError.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 6.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = attachmentError.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(
                            onClick = { aiViewModel.clearAttachmentError() },
                            modifier = Modifier.size(28.dp),
                        ) {
                            Icon(
                                Icons.Filled.Close,
                                contentDescription = "Dismiss attachment error",
                                tint = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }
            }

            // Pending Attachments Preview Strip
            if (pendingAttachments.isNotEmpty()) {
                if (isProcessingAttachments) {
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 6.dp),
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(bottom = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    pendingAttachments.forEach { att ->
                        AttachmentPreviewChip(
                            attachment = att,
                            onRemove = { aiViewModel.removeAttachment(att.id) },
                        )
                    }
                }
            }

            // Fixed Bottom Chat Composer Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp, bottom = 2.dp),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                FilledIconButton(
                    onClick = { filePickerLauncher.launch(SUPPORTED_PICKER_MIMES) },
                    enabled = !isBusy,
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = MaterialTheme.colorScheme.primary,
                    ),
                    modifier = Modifier
                        .size(50.dp)
                        .testTag("ai_attach_file_button"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.AttachFile,
                        contentDescription = "Attach PDF, image, or TXT file",
                    )
                }

                OutlinedTextField(
                    value = inputText,
                    onValueChange = { inputText = it },
                    placeholder = { Text("Ask Gemini or attach PDF, image, TXT…") },
                    maxLines = 4,
                    shape = RoundedCornerShape(18.dp),
                    colors = itLearnTextFieldColors(),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = { triggerSend() }),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("ai_prompt_input"),
                )

                FilledIconButton(
                    onClick = triggerSend,
                    enabled = canSend,
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                        disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                    ),
                    modifier = Modifier
                        .size(50.dp)
                        .testTag("ai_send_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = "Send message",
                    )
                }
            }
        }
    }

    if (showClearConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showClearConfirmDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            titleContentColor = MaterialTheme.colorScheme.onSurface,
            textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            title = { Text("Clear Chat History?") },
            text = {
                Text(
                    "This removes all messages in this AI Tutor conversation from your device.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        aiViewModel.clearChat()
                        showClearConfirmDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                    ),
                ) {
                    Text("Clear Chat")
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirmDialog = false }) {
                    Text("Cancel")
                }
            },
        )
    }

    if (showOfflineLibraryDialog) {
        val groupedDocs = remember(indexedChunks) {
            indexedChunks.filter { it.text.isNotBlank() }.groupBy { it.contentId }
        }
        AlertDialog(
            onDismissRequest = { showOfflineLibraryDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            titleContentColor = MaterialTheme.colorScheme.onSurface,
            textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            title = { Text("Attach Offline Study Material") },
            text = {
                if (groupedDocs.isEmpty()) {
                    Text(
                        text = "No indexed offline PDFs are cached yet. Use the paperclip button to attach any PDF, image, or TXT file directly.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    LazyColumn(modifier = Modifier.height(260.dp)) {
                        items(groupedDocs.entries.toList(), key = { it.key }) { (_, chunks) ->
                            val first = chunks.first()
                            val combined = chunks.take(3).joinToString("\n\n") { chunk ->
                                val loc = if (chunk.pageNumber > 0) "[Page ${chunk.pageNumber}]" else "[Metadata]"
                                "$loc ${chunk.text.take(900)}"
                            }
                            TextButton(
                                onClick = {
                                    aiViewModel.attachGroundedSource(
                                        GroundedSourceContext(
                                            title = first.title,
                                            subjectCode = first.subjectCode,
                                            pageOrTimestamp = if (first.pageNumber > 0) "Pages 1–${chunks.size}" else "Metadata",
                                            excerpt = combined,
                                        )
                                    )
                                    showOfflineLibraryDialog = false
                                },
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = "${first.subjectCode} • ${first.title} (${chunks.size} sections)",
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showOfflineLibraryDialog = false }) { Text("Close") }
            },
        )
    }
}

@Composable
private fun EmptyAiChatCard(onSuggestionClick: (String) -> Unit) {
    val quickPrompts = listOf(
        "Summarize this PDF",
        "Explain this topic in simple English",
        "Explain this image or diagram",
        "Extract important exam questions from these notes",
        "Explain this document in Telugu",
        "Find important definitions and formulas",
    )

    GlassCard(modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(8.dp))
            Text(
                text = "Ask Gemini Anything About Your Subjects",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = "Type a question or tap the paperclip button below to attach PDFs, JPG/PNG/WEBP diagrams, or TXT notes for real Gemini analysis.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            quickPrompts.forEach { suggestion ->
                FilterChip(
                    selected = false,
                    onClick = { onSuggestionClick(suggestion) },
                    colors = itLearnFilterChipColors(),
                    border = itLearnFilterChipBorder(false),
                    label = { Text(suggestion, maxLines = 1) },
                )
            }
        }
    }
}

@Composable
private fun AiMessageBubble(msg: AiChatMessage) {
    val isMine = msg.isUser
    val msgContentColor = if (isMine) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    val timeText = remember(msg.timestampMillis) {
        SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date(msg.timestampMillis))
    }

    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        containerColor = if (isMine) MaterialTheme.colorScheme.primaryContainer else null,
        contentColor = msgContentColor,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = if (isMine) "You" else "Gemini AI Tutor",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = if (isMine) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.primary,
            )
            Text(
                text = timeText,
                style = MaterialTheme.typography.labelSmall,
                color = if (isMine) {
                    MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.78f)
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
        }

        if (!msg.attachmentSummary.isNullOrBlank()) {
            Spacer(Modifier.height(6.dp))
            GlassBadge(
                label = msg.attachmentSummary,
                icon = Icons.Filled.AttachFile,
                tint = if (isMine) MaterialTheme.colorScheme.onPrimaryContainer else null,
            )
        } else if (!msg.sourceLabel.isNullOrBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Source: ${msg.sourceLabel}",
                style = MaterialTheme.typography.labelSmall,
                color = if (isMine) {
                    MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
        }

        Spacer(Modifier.height(6.dp))
        Text(
            text = msg.text,
            style = MaterialTheme.typography.bodyMedium,
            color = msgContentColor,
        )
    }
}

@Composable
private fun AttachmentPreviewChip(
    attachment: AiAttachment,
    onRemove: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.widthIn(min = 170.dp, max = 240.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (attachment.kind == AttachmentKind.IMAGE) {
                AsyncImage(
                    model = attachment.uri,
                    contentDescription = attachment.fileName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(8.dp)),
                )
            } else {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(40.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (attachment.kind == AttachmentKind.PDF) {
                                Icons.Filled.PictureAsPdf
                            } else {
                                Icons.Filled.Description
                            },
                            contentDescription = attachment.kind.label,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
            }

            Spacer(Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = attachment.fileName,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val sizeLabel = if (attachment.sizeBytes > 0) {
                    val kb = (attachment.sizeBytes / 1024L).coerceAtLeast(1L)
                    if (kb >= 1024L) "${kb / 1024L} MB" else "$kb KB"
                } else {
                    ""
                }
                Text(
                    text = if (attachment.isProcessing) {
                        "Processing ${attachment.kind.label}…"
                    } else if (sizeLabel.isNotBlank()) {
                        "${attachment.kind.label} • $sizeLabel"
                    } else {
                        attachment.kind.label
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }

            if (attachment.isProcessing) {
                CircularProgressIndicator(
                    modifier = Modifier
                        .padding(start = 4.dp)
                        .size(18.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.primary,
                )
            } else {
                IconButton(
                    onClick = onRemove,
                    modifier = Modifier
                        .size(32.dp)
                        .testTag("remove_attachment_${attachment.id}"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Remove ${attachment.fileName}",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
    }
}
