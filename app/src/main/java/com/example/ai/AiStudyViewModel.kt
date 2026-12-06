package com.example.ai

import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.AiChatMessageEntity
import com.example.data.local.ITLearnDatabase
import com.example.data.search.PdfTextExtractor
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.io.ByteArrayOutputStream
import java.util.UUID

enum class StudyLanguageMode(val label: String, val instruction: String) {
    SIMPLE_ENGLISH(
        "Simple English",
        "Respond in clear, simple, student-friendly English suitable for Indian Diploma students."
    ),
    TELUGU(
        "Telugu",
        "Respond strictly in natural, accurate Telugu (తెలుగు), keeping essential technical keywords in English brackets where helpful."
    ),
    TELUGU_ENGLISH(
        "Telugu + English",
        "Respond bilingually in clear Telugu + English (Tenglish / bilingual academic style) so Indian Diploma students understand easily."
    ),
}

enum class StudyTaskMode(val label: String) {
    CONCEPT("Explain Concept"),
    EXAM_ANSWER("Exam Answer"),
    PROGRAMMING("Code Help"),
    SUMMARIZE("Summarize Notes"),
}

enum class AttachmentKind(val label: String) {
    PDF("PDF"),
    IMAGE("Image"),
    TEXT("TXT"),
}

data class AiAttachment(
    val id: String,
    val uri: Uri,
    val fileName: String,
    val mimeType: String,
    val kind: AttachmentKind,
    val sizeBytes: Long,
    val isProcessing: Boolean = false,
    val preparedBytes: ByteArray? = null,
    val extractedText: String? = null,
) {
    val isReady: Boolean
        get() = !isProcessing && (preparedBytes != null || !extractedText.isNullOrBlank())
}

data class AiChatMessage(
    val id: String,
    val isUser: Boolean,
    val text: String,
    val timestampMillis: Long = System.currentTimeMillis(),
    val sourceLabel: String? = null,
    val attachmentSummary: String? = null,
    val isStreaming: Boolean = false,
)

sealed interface AiUiState {
    data object Idle : AiUiState
    data object Loading : AiUiState
    data class Streaming(val partialText: String) : AiUiState
    data class Success(val lastReply: String) : AiUiState
    data class Error(val message: String, val canRetry: Boolean = false) : AiUiState
}

data class GroundedSourceContext(
    val title: String,
    val subjectCode: String,
    val pageOrTimestamp: String,
    val excerpt: String,
)

private data class FailedChatSubmission(
    val prompt: String,
    val branchCode: String,
    val curriculumCode: String,
    val semester: Int,
    val attachments: List<AiAttachment>,
    val grounded: GroundedSourceContext?,
    val language: StudyLanguageMode,
    val taskMode: StudyTaskMode,
)

class AiStudyViewModel(application: Application) : AndroidViewModel(application) {

    companion object {
        private const val TAG = "AiStudyVM"
        private const val PRIMARY_TIMEOUT_MS = 25_000L
        private const val FALLBACK_TIMEOUT_MS = 35_000L
        private const val MAX_SINGLE_FILE_BYTES = 15L * 1024L * 1024L // 15 MB
        private const val MAX_TOTAL_PAYLOAD_BYTES = 18L * 1024L * 1024L // < 20 MB Gemini limit
        private const val MAX_ATTACHMENTS = 4
        private const val MAX_TEXT_CHARS = 40_000
        private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
        private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
        private val TRANSIENT_PHRASES = listOf(
            "unavailable", "overloaded", "high demand", "resource exhausted",
            "resource_exhausted", "quota", "rate limit", "too many requests", "deadline exceeded",
        )
        private val SUPPORTED_IMAGE_MIMES = setOf("image/jpeg", "image/jpg", "image/png", "image/webp")
    }

    private val appContext = application.applicationContext
    private val aiChatDao = ITLearnDatabase.getInstance(appContext).aiChatDao()

    private fun buildSystemInstruction(): Content = content {
        text(
            """
            You are IT Learn AI Study Assistant for Indian Polytechnic / Diploma students (C-23 & C-26 curricula).
            Rules:
            1. Always answer strictly based on the attached study files, images, PDFs, or grounded context when provided.
            2. Clearly distinguish between "From Attached Study Material" and any optional "General Explanation".
            3. NEVER invent citations, page numbers, or claim you read an attachment if none was supplied or if it could not be parsed.
            4. When analyzing PDFs, notes, or images/diagrams, give clear, structured, exam-oriented explanations, definitions, formulas, or important questions as asked.
            5. Never ask for or output passwords, API keys, or private credentials.
            """.trimIndent()
        )
    }

    private fun createModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = buildSystemInstruction(),
        )

    private val primaryModel by lazy {
        createModel(modelName = "gemini-4-hydrogen", level = ThinkingLevel.LOW)
    }

    private val fallbackModel by lazy {
        createModel(modelName = "gemini-3.5-flash-lite", level = ThinkingLevel.MINIMAL)
    }

    private val history = mutableListOf<Content>()
    private var lastFailedSubmission: FailedChatSubmission? = null

    private val _messages = MutableStateFlow<List<AiChatMessage>>(emptyList())
    val messages: StateFlow<List<AiChatMessage>> = _messages.asStateFlow()

    private val _uiState = MutableStateFlow<AiUiState>(AiUiState.Idle)
    val uiState: StateFlow<AiUiState> = _uiState.asStateFlow()

    private val _selectedLanguage = MutableStateFlow(StudyLanguageMode.SIMPLE_ENGLISH)
    val selectedLanguage: StateFlow<StudyLanguageMode> = _selectedLanguage.asStateFlow()

    private val _selectedTaskMode = MutableStateFlow(StudyTaskMode.CONCEPT)
    val selectedTaskMode: StateFlow<StudyTaskMode> = _selectedTaskMode.asStateFlow()

    private val _groundedSource = MutableStateFlow<GroundedSourceContext?>(null)
    val groundedSource: StateFlow<GroundedSourceContext?> = _groundedSource.asStateFlow()

    private val _pendingAttachments = MutableStateFlow<List<AiAttachment>>(emptyList())
    val pendingAttachments: StateFlow<List<AiAttachment>> = _pendingAttachments.asStateFlow()

    private val _attachmentError = MutableStateFlow<String?>(null)
    val attachmentError: StateFlow<String?> = _attachmentError.asStateFlow()

    init {
        viewModelScope.launch(Dispatchers.IO) {
            val saved = aiChatDao.getAllMessages()
            if (saved.isNotEmpty()) {
                val restored = saved.map { entity ->
                    AiChatMessage(
                        id = entity.id,
                        isUser = entity.isUser,
                        text = entity.text,
                        timestampMillis = entity.timestampMillis,
                        sourceLabel = entity.sourceLabel,
                        attachmentSummary = entity.attachmentNames,
                        isStreaming = false,
                    )
                }
                _messages.value = restored
                saved.takeLast(12).forEach { entity ->
                    history.add(
                        content(if (entity.isUser) "user" else "model") {
                            text(entity.text)
                        }
                    )
                }
            }
        }
    }

    fun setLanguage(language: StudyLanguageMode) {
        _selectedLanguage.value = language
    }

    fun setTaskMode(mode: StudyTaskMode) {
        _selectedTaskMode.value = mode
    }

    fun attachGroundedSource(source: GroundedSourceContext?) {
        _groundedSource.value = source
    }

    fun clearAttachmentError() {
        _attachmentError.value = null
    }

    fun removeAttachment(attachmentId: String) {
        _pendingAttachments.value = _pendingAttachments.value.filterNot { it.id == attachmentId }
        _attachmentError.value = null
    }

    fun startNewChat() {
        clearChat()
    }

    fun clearChat() {
        history.clear()
        lastFailedSubmission = null
        _messages.value = emptyList()
        _pendingAttachments.value = emptyList()
        _attachmentError.value = null
        _uiState.value = AiUiState.Idle
        viewModelScope.launch(Dispatchers.IO) {
            aiChatDao.clearAll()
        }
    }

    fun addAttachments(uris: List<Uri>) {
        if (uris.isEmpty()) return
        _attachmentError.value = null

        val currentCount = _pendingAttachments.value.size
        val remainingSlots = (MAX_ATTACHMENTS - currentCount).coerceAtLeast(0)
        if (remainingSlots == 0) {
            _attachmentError.value = "You can attach up to $MAX_ATTACHMENTS files per message."
            return
        }

        val toProcess = uris.take(remainingSlots)
        if (uris.size > remainingSlots) {
            _attachmentError.value = "Only the first $remainingSlots file(s) were added (max $MAX_ATTACHMENTS)."
        }

        viewModelScope.launch {
            for (uri in toProcess) {
                val placeholderId = UUID.randomUUID().toString().take(8)
                val meta = withContext(Dispatchers.IO) { inspectUriMeta(uri) }
                val placeholder = AiAttachment(
                    id = placeholderId,
                    uri = uri,
                    fileName = meta.fileName,
                    mimeType = meta.mimeType,
                    kind = meta.kind ?: AttachmentKind.PDF,
                    sizeBytes = meta.sizeBytes,
                    isProcessing = true,
                )
                _pendingAttachments.value = _pendingAttachments.value + placeholder

                val processedResult = withContext(Dispatchers.IO) {
                    prepareAttachmentPayload(uri, placeholderId, meta)
                }

                processedResult.onSuccess { readyAttachment ->
                    val currentTotal = _pendingAttachments.value
                        .filter { it.id != placeholderId }
                        .sumOf { it.preparedBytes?.size?.toLong() ?: it.sizeBytes }
                    val newBytes = readyAttachment.preparedBytes?.size?.toLong() ?: 0L
                    if (currentTotal + newBytes > MAX_TOTAL_PAYLOAD_BYTES) {
                        _pendingAttachments.value = _pendingAttachments.value.filterNot { it.id == placeholderId }
                        _attachmentError.value =
                            "Combined attachment payload exceeds 18 MB limit. Remove a file before adding '${readyAttachment.fileName}'."
                    } else {
                        _pendingAttachments.value = _pendingAttachments.value.map {
                            if (it.id == placeholderId) readyAttachment else it
                        }
                    }
                }.onFailure { err ->
                    _pendingAttachments.value = _pendingAttachments.value.filterNot { it.id == placeholderId }
                    _attachmentError.value = err.localizedMessage ?: "Failed to process attachment '${meta.fileName}'."
                }
            }
        }
    }

    private data class UriMeta(
        val fileName: String,
        val mimeType: String,
        val kind: AttachmentKind?,
        val sizeBytes: Long,
    )

    private fun inspectUriMeta(uri: Uri): UriMeta {
        var name = uri.lastPathSegment?.substringAfterLast('/') ?: "attachment"
        var size = -1L
        appContext.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
            if (cursor.moveToFirst()) {
                if (nameIdx >= 0) {
                    cursor.getString(nameIdx)?.takeIf { it.isNotBlank() }?.let { name = it }
                }
                if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                    size = cursor.getLong(sizeIdx)
                }
            }
        }

        val rawMime = appContext.contentResolver.getType(uri)?.lowercase().orEmpty()
        val ext = name.substringAfterLast('.', "").lowercase()
        val (resolvedMime, kind) = when {
            rawMime == "application/pdf" || ext == "pdf" -> "application/pdf" to AttachmentKind.PDF
            rawMime in SUPPORTED_IMAGE_MIMES || ext in setOf("jpg", "jpeg", "png", "webp") -> {
                val imgMime = if (rawMime == "image/png" || ext == "png") "image/png" else "image/jpeg"
                imgMime to AttachmentKind.IMAGE
            }
            rawMime == "text/plain" || ext == "txt" -> "text/plain" to AttachmentKind.TEXT
            else -> rawMime to null
        }

        return UriMeta(fileName = name, mimeType = resolvedMime, kind = kind, sizeBytes = size)
    }

    private fun prepareAttachmentPayload(uri: Uri, id: String, meta: UriMeta): Result<AiAttachment> {
        val kind = meta.kind ?: return Result.failure(
            IllegalArgumentException(
                "Unsupported file '${meta.fileName}'. Please attach a PDF, JPG/PNG/WEBP image, or TXT file."
            )
        )

        if (meta.sizeBytes > MAX_SINGLE_FILE_BYTES) {
            return Result.failure(
                IllegalArgumentException(
                    "'${meta.fileName}' is larger than 15 MB (${meta.sizeBytes / (1024 * 1024)} MB). Please choose a smaller file."
                )
            )
        }

        val rawBytes = appContext.contentResolver.openInputStream(uri)?.use { input ->
            val out = ByteArrayOutputStream()
            val buf = ByteArray(16 * 1024)
            var total = 0L
            while (true) {
                val read = input.read(buf)
                if (read <= 0) break
                total += read
                if (total > MAX_SINGLE_FILE_BYTES) {
                    return Result.failure(
                        IllegalArgumentException("'${meta.fileName}' exceeds the 15 MB size limit.")
                    )
                }
                out.write(buf, 0, read)
            }
            out.toByteArray()
        } ?: return Result.failure(
            IllegalStateException("Unable to read '${meta.fileName}'. Check file permissions and retry.")
        )

        if (rawBytes.isEmpty()) {
            return Result.failure(IllegalArgumentException("'${meta.fileName}' is empty (0 bytes)."))
        }

        return when (kind) {
            AttachmentKind.IMAGE -> {
                val decoded = decodeSampledBitmap(rawBytes, maxEdge = 1600)
                    ?: return Result.failure(IllegalArgumentException("Could not decode image '${meta.fileName}'."))
                val compressed = ByteArrayOutputStream().use { bos ->
                    decoded.compress(Bitmap.CompressFormat.JPEG, 86, bos)
                    bos.toByteArray()
                }
                decoded.recycle()
                Result.success(
                    AiAttachment(
                        id = id,
                        uri = uri,
                        fileName = meta.fileName,
                        mimeType = "image/jpeg",
                        kind = AttachmentKind.IMAGE,
                        sizeBytes = rawBytes.size.toLong(),
                        isProcessing = false,
                        preparedBytes = compressed,
                    )
                )
            }

            AttachmentKind.PDF -> {
                val extractedBlocks = try {
                    PdfTextExtractor.extractAllTextBlocks(rawBytes)
                        .joinToString("\n\n")
                        .take(MAX_TEXT_CHARS)
                } catch (_: Exception) {
                    ""
                }
                Result.success(
                    AiAttachment(
                        id = id,
                        uri = uri,
                        fileName = meta.fileName,
                        mimeType = "application/pdf",
                        kind = AttachmentKind.PDF,
                        sizeBytes = rawBytes.size.toLong(),
                        isProcessing = false,
                        preparedBytes = rawBytes,
                        extractedText = extractedBlocks.ifBlank { null },
                    )
                )
            }

            AttachmentKind.TEXT -> {
                val textBody = rawBytes.toString(Charsets.UTF_8).trim()
                if (textBody.isBlank()) {
                    return Result.failure(IllegalArgumentException("Text file '${meta.fileName}' contains no readable text."))
                }
                val truncated = if (textBody.length > MAX_TEXT_CHARS) {
                    textBody.take(MAX_TEXT_CHARS) + "\n\n[Truncated at $MAX_TEXT_CHARS characters]"
                } else {
                    textBody
                }
                Result.success(
                    AiAttachment(
                        id = id,
                        uri = uri,
                        fileName = meta.fileName,
                        mimeType = "text/plain",
                        kind = AttachmentKind.TEXT,
                        sizeBytes = rawBytes.size.toLong(),
                        isProcessing = false,
                        extractedText = truncated,
                    )
                )
            }
        }
    }

    private fun decodeSampledBitmap(bytes: ByteArray, maxEdge: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        var sampleSize = 1
        while ((bounds.outWidth / sampleSize) > maxEdge || (bounds.outHeight / sampleSize) > maxEdge) {
            sampleSize *= 2
        }
        val opts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg)) return false
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg) || TRANSIENT_PHRASES.any { it in msg }
        }
        return false
    }

    private suspend fun <T> runWithFallback(block: suspend (GenerativeModel) -> T): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary Gemini model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary Gemini model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    fun sendPrompt(
        userPrompt: String,
        branchCode: String,
        curriculumCode: String,
        semester: Int,
        subjectName: String? = null,
    ) {
        val attachments = _pendingAttachments.value
        if (attachments.any { it.isProcessing }) {
            _attachmentError.value = "Please wait for attachment processing to finish."
            return
        }

        val cleanPrompt = userPrompt.trim()
        val readyAttachments = attachments.filter { it.isReady }
        if (cleanPrompt.isEmpty() && readyAttachments.isEmpty()) return

        val effectivePrompt = cleanPrompt.ifBlank {
            "Analyze the attached study material and explain the key topics clearly."
        }
        val grounded = _groundedSource.value
        val languageMode = _selectedLanguage.value
        val taskMode = _selectedTaskMode.value

        val attachmentSummary = if (readyAttachments.isEmpty()) {
            null
        } else {
            readyAttachments.joinToString(" • ") { "${it.fileName} (${it.kind.label})" }
        }

        val now = System.currentTimeMillis()
        val userMsg = AiChatMessage(
            id = "u_$now",
            isUser = true,
            text = effectivePrompt,
            timestampMillis = now,
            sourceLabel = grounded?.let { "${it.subjectCode} • ${it.title} (${it.pageOrTimestamp})" },
            attachmentSummary = attachmentSummary,
        )
        _messages.value = _messages.value + userMsg
        _pendingAttachments.value = emptyList()
        _attachmentError.value = null

        viewModelScope.launch(Dispatchers.IO) {
            aiChatDao.upsert(
                AiChatMessageEntity(
                    id = userMsg.id,
                    isUser = true,
                    text = userMsg.text,
                    timestampMillis = userMsg.timestampMillis,
                    sourceLabel = userMsg.sourceLabel,
                    attachmentNames = userMsg.attachmentSummary,
                )
            )
        }

        val submission = FailedChatSubmission(
            prompt = effectivePrompt,
            branchCode = branchCode,
            curriculumCode = curriculumCode,
            semester = semester,
            attachments = readyAttachments,
            grounded = grounded,
            language = languageMode,
            taskMode = taskMode,
        )
        executeGeminiSubmission(submission, botMsgId = "a_${now + 1}", subjectName = subjectName)
    }

    fun retryLastFailed() {
        val failed = lastFailedSubmission ?: return
        if (_uiState.value is AiUiState.Loading || _uiState.value is AiUiState.Streaming) return
        executeGeminiSubmission(
            submission = failed,
            botMsgId = "a_${System.currentTimeMillis()}",
            subjectName = null,
        )
    }

    private fun executeGeminiSubmission(
        submission: FailedChatSubmission,
        botMsgId: String,
        subjectName: String?,
    ) {
        val headerPrompt = buildString {
            appendLine("Student Profile: Program=Diploma, Branch=${submission.branchCode}, Curriculum=${submission.curriculumCode}, Semester=${submission.semester}")
            if (!subjectName.isNullOrBlank()) {
                appendLine("Selected Subject: $subjectName")
            }
            appendLine("Study Task Mode: ${submission.taskMode.label}")
            appendLine("Language Requirement: ${submission.language.instruction}")
            submission.grounded?.let { g ->
                appendLine("\n--- ATTACHED STUDY SOURCE ---")
                appendLine("Document: ${g.title} (${g.subjectCode})")
                appendLine("Location: ${g.pageOrTimestamp}")
                appendLine("Content Excerpt:\n${g.excerpt.take(4500)}")
                appendLine("--- END STUDY SOURCE ---")
            }
            submission.attachments.forEachIndexed { idx, att ->
                when (att.kind) {
                    AttachmentKind.TEXT -> {
                        appendLine("\n--- ATTACHED TEXT FILE ${idx + 1}: ${att.fileName} ---")
                        appendLine(att.extractedText.orEmpty())
                        appendLine("--- END TEXT FILE ---")
                    }
                    AttachmentKind.PDF -> {
                        if (!att.extractedText.isNullOrBlank()) {
                            appendLine("\n--- EXTRACTED PDF TEXT (${att.fileName}) ---")
                            appendLine(att.extractedText.take(12_000))
                            appendLine("--- END EXTRACTED PDF TEXT ---")
                        }
                    }
                    AttachmentKind.IMAGE -> Unit
                }
            }
            appendLine("\nStudent Question: ${submission.prompt}")
        }

        val multimodalContent: Content = content("user") {
            text(headerPrompt)
            submission.attachments.forEach { att ->
                val bytes = att.preparedBytes
                if (bytes != null && (att.kind == AttachmentKind.IMAGE || att.kind == AttachmentKind.PDF)) {
                    inlineData(bytes, att.mimeType)
                }
            }
        }

        val sourceLabel = submission.attachments.joinToString(" • ") { it.fileName }
            .ifBlank { submission.grounded?.title }

        viewModelScope.launch {
            _uiState.value = AiUiState.Loading
            lastFailedSubmission = submission
            try {
                val replyText = runWithFallback { model ->
                    val chat = model.startChat(history = history.toList())
                    val buffer = StringBuilder()
                    chat.sendMessageStream(multimodalContent).collect { chunk ->
                        val delta = chunk.text
                        if (!delta.isNullOrEmpty()) {
                            buffer.append(delta)
                            val partial = buffer.toString()
                            _uiState.value = AiUiState.Streaming(partial)
                            upsertStreamingMessage(botMsgId, partial, sourceLabel)
                        }
                    }
                    buffer.toString()
                }

                if (replyText.isNotBlank()) {
                    lastFailedSubmission = null
                    history.add(content("user") { text(headerPrompt) })
                    history.add(content("model") { text(replyText) })
                    val finalMsg = finalizeStreamingMessage(botMsgId, replyText, sourceLabel)
                    withContext(Dispatchers.IO) {
                        aiChatDao.upsert(
                            AiChatMessageEntity(
                                id = finalMsg.id,
                                isUser = false,
                                text = finalMsg.text,
                                timestampMillis = finalMsg.timestampMillis,
                                sourceLabel = finalMsg.sourceLabel,
                                attachmentNames = null,
                            )
                        )
                    }
                    _uiState.value = AiUiState.Success(replyText)
                } else {
                    _uiState.value = AiUiState.Error(
                        message = "Gemini returned an empty response. Tap Retry to try again.",
                        canRetry = true,
                    )
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Gemini request timed out", e)
                _uiState.value = AiUiState.Error(
                    message = "Request timed out. Check your internet connection and tap Retry.",
                    canRetry = true,
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Gemini generation failed", e)
                _uiState.value = AiUiState.Error(
                    message = e.localizedMessage ?: "Failed to reach Gemini AI. Check connection and retry.",
                    canRetry = true,
                )
            }
        }
    }

    private fun upsertStreamingMessage(id: String, text: String, sourceLabel: String?) {
        val current = _messages.value
        val idx = current.indexOfFirst { it.id == id }
        val msg = AiChatMessage(
            id = id,
            isUser = false,
            text = text,
            timestampMillis = if (idx >= 0) current[idx].timestampMillis else System.currentTimeMillis(),
            sourceLabel = sourceLabel,
            isStreaming = true,
        )
        _messages.value = if (idx >= 0) current.toMutableList().apply { set(idx, msg) } else current + msg
    }

    private fun finalizeStreamingMessage(id: String, text: String, sourceLabel: String?): AiChatMessage {
        val current = _messages.value
        val idx = current.indexOfFirst { it.id == id }
        val msg = AiChatMessage(
            id = id,
            isUser = false,
            text = text,
            timestampMillis = if (idx >= 0) current[idx].timestampMillis else System.currentTimeMillis(),
            sourceLabel = sourceLabel,
            isStreaming = false,
        )
        _messages.value = if (idx >= 0) current.toMutableList().apply { set(idx, msg) } else current + msg
        return msg
    }
}
