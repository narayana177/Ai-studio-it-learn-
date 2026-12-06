package com.example.ui.screens

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ai.GroundedSourceContext
import com.example.data.local.SearchIndexChunkEntity
import com.example.data.model.ExtractionStatus
import com.example.data.model.LearningMaterial
import com.example.data.repository.AcademicRepository
import com.example.ui.theme.GlassBadge
import com.example.ui.theme.GlassCard
import com.example.ui.theme.itLearnTextFieldColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun PdfReaderScreen(
    contentId: String,
    initialPage: Int,
    cloudMaterial: LearningMaterial?,
    academicRepository: AcademicRepository,
    onBack: () -> Unit,
    onAskAiWithSource: (GroundedSourceContext) -> Unit,
) {
    var isLoading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var retryToken by remember { mutableIntStateOf(0) }
    var pdfFile by remember { mutableStateOf<File?>(null) }
    var title by remember { mutableStateOf(cloudMaterial?.title ?: "PDF Reader") }
    var subjectCode by remember { mutableStateOf(cloudMaterial?.subjectCode ?: "") }
    var extractionStatus by remember { mutableStateOf(ExtractionStatus.PENDING) }
    var chunks by remember { mutableStateOf<List<SearchIndexChunkEntity>>(emptyList()) }

    var pageCount by remember { mutableIntStateOf(0) }
    var currentPage by remember { mutableIntStateOf(initialPage.coerceAtLeast(1)) }
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    var isFullScreen by remember { mutableStateOf(false) }

    var showInDocSearch by remember { mutableStateOf(false) }
    var inDocQuery by remember { mutableStateOf("") }
    var matchCursor by remember { mutableIntStateOf(0) }

    val pageCache = remember(contentId) { mutableStateMapOf<Int, Bitmap>() }
    var rendererHolder by remember { mutableStateOf<Pair<ParcelFileDescriptor, PdfRenderer>?>(null) }

    LaunchedEffect(contentId, retryToken) {
        isLoading = true
        errorMessage = null
        try {
            val local = academicRepository.getDownloadById(contentId)
            val resolvedFile = when {
                local != null && File(local.localFilePath).exists() -> {
                    title = local.title
                    subjectCode = local.subjectCode
                    extractionStatus = ExtractionStatus.entries.firstOrNull { it.name == local.extractionStatus }
                        ?: ExtractionStatus.PENDING
                    File(local.localFilePath)
                }
                cloudMaterial != null -> {
                    val dlResult = academicRepository.downloadMaterial(cloudMaterial)
                    val dl = dlResult.getOrThrow()
                    title = dl.title
                    subjectCode = dl.subjectCode
                    extractionStatus = ExtractionStatus.entries.firstOrNull { it.name == dl.extractionStatus }
                        ?: ExtractionStatus.PENDING
                    File(dl.localFilePath)
                }
                else -> throw IllegalStateException("PDF file is not available locally or in cloud cache.")
            }

            chunks = academicRepository.getChunksForContent(contentId)
            pdfFile = resolvedFile
            val holder = withContext(Dispatchers.IO) {
                val pfd = ParcelFileDescriptor.open(resolvedFile, ParcelFileDescriptor.MODE_READ_ONLY)
                val renderer = PdfRenderer(pfd)
                pfd to renderer
            }
            rendererHolder = holder
            pageCount = holder.second.pageCount
            currentPage = initialPage.coerceIn(1, pageCount.coerceAtLeast(1))
        } catch (e: Exception) {
            errorMessage = e.localizedMessage ?: "Failed to load PDF."
        } finally {
            isLoading = false
        }
    }

    DisposableEffect(contentId) {
        onDispose {
            pageCache.clear()
            try {
                rendererHolder?.second?.close()
                rendererHolder?.first?.close()
            } catch (_: Exception) {
            }
        }
    }

    // Render only the current page on demand and cache it (never reloads full PDF)
    LaunchedEffect(rendererHolder, currentPage) {
        val renderer = rendererHolder?.second ?: return@LaunchedEffect
        val pageIndex = (currentPage - 1).coerceIn(0, (renderer.pageCount - 1).coerceAtLeast(0))
        if (!pageCache.containsKey(pageIndex)) {
            val bmp = withContext(Dispatchers.IO) {
                renderer.openPage(pageIndex).use { page ->
                    val renderScale = 2
                    val width = (page.width * renderScale).coerceIn(400, 2200)
                    val height = (page.height * renderScale).coerceIn(400, 3000)
                    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                    Canvas(bitmap).drawColor(AndroidColor.WHITE)
                    page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    bitmap
                }
            }
            if (pageCache.size >= 8) {
                val oldestKey = pageCache.keys.firstOrNull { it != pageIndex }
                if (oldestKey != null) pageCache.remove(oldestKey)
            }
            pageCache[pageIndex] = bmp
        }
    }

    val searchMatches = remember(chunks, inDocQuery) {
        val q = inDocQuery.trim().lowercase()
        if (q.isBlank()) emptyList()
        else chunks.filter { it.pageNumber > 0 && it.text.lowercase().contains(q) }
    }

    val activeChunkForPage = remember(chunks, currentPage) {
        chunks.firstOrNull { it.pageNumber == currentPage }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding(),
    ) {
        if (!isFullScreen) {
            Surface(
                tonalElevation = 2.dp,
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                contentColor = MaterialTheme.colorScheme.onSurface,
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("pdf_back_button"),
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back",
                                tint = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = if (pageCount > 0) "Page $currentPage of $pageCount • ${extractionStatus.label}" else extractionStatus.label,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        IconButton(
                            onClick = { showInDocSearch = !showInDocSearch },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("pdf_search_toggle"),
                        ) {
                            Icon(
                                Icons.Filled.Search,
                                contentDescription = "Search inside PDF",
                                tint = if (showInDocSearch) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        IconButton(
                            onClick = {
                                val excerpt = activeChunkForPage?.text.orEmpty()
                                onAskAiWithSource(
                                    GroundedSourceContext(
                                        title = title,
                                        subjectCode = subjectCode,
                                        pageOrTimestamp = "Page $currentPage",
                                        excerpt = excerpt.ifBlank { "Document title: $title ($subjectCode), Page $currentPage." },
                                    )
                                )
                            },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("pdf_ask_ai_button"),
                        ) {
                            Icon(
                                Icons.Filled.AutoAwesome,
                                contentDescription = "Ask AI about this page",
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                        IconButton(
                            onClick = { isFullScreen = true },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("pdf_fullscreen_button"),
                        ) {
                            Icon(
                                Icons.Filled.Fullscreen,
                                contentDescription = "Full screen",
                                tint = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }

                    if (showInDocSearch) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                        ) {
                            OutlinedTextField(
                                value = inDocQuery,
                                onValueChange = {
                                    inDocQuery = it
                                    matchCursor = 0
                                },
                                placeholder = { Text("Search inside PDF text…") },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                colors = itLearnTextFieldColors(),
                                trailingIcon = {
                                    if (inDocQuery.isNotEmpty()) {
                                        IconButton(onClick = { inDocQuery = "" }) {
                                            Icon(Icons.Filled.Close, contentDescription = "Clear")
                                        }
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("pdf_in_doc_search_input"),
                            )
                            Spacer(Modifier.height(6.dp))
                            when {
                                extractionStatus == ExtractionStatus.SCANNED_UNAVAILABLE -> {
                                    Text(
                                        text = stringResource(R.string.scanned_pdf_notice),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.error,
                                    )
                                }
                                inDocQuery.isNotBlank() && searchMatches.isEmpty() -> {
                                    Text(
                                        text = "No matching text found in indexed pages.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                searchMatches.isNotEmpty() -> {
                                    val safeIdx = matchCursor.coerceIn(0, searchMatches.lastIndex)
                                    val activeHit = searchMatches[safeIdx]
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        GlassBadge(label = "Match ${safeIdx + 1}/${searchMatches.size} • Page ${activeHit.pageNumber}")
                                        Spacer(Modifier.weight(1f))
                                        IconButton(
                                            onClick = {
                                                val prev = if (safeIdx > 0) safeIdx - 1 else searchMatches.lastIndex
                                                matchCursor = prev
                                                currentPage = searchMatches[prev].pageNumber
                                            },
                                        ) {
                                            Icon(
                                                Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                                contentDescription = "Previous match",
                                                tint = MaterialTheme.colorScheme.onSurface,
                                            )
                                        }
                                        IconButton(
                                            onClick = {
                                                val next = if (safeIdx < searchMatches.lastIndex) safeIdx + 1 else 0
                                                matchCursor = next
                                                currentPage = searchMatches[next].pageNumber
                                            },
                                        ) {
                                            Icon(
                                                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                                contentDescription = "Next match",
                                                tint = MaterialTheme.colorScheme.onSurface,
                                            )
                                        }
                                    }
                                    HighlightedSnippetBox(
                                        text = activeHit.text,
                                        query = inDocQuery,
                                    )
                                }
                            }
                        }
                    }
                    HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
                }
            }
        }

        // Main PDF Viewport
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .clipToBounds()
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f)),
            contentAlignment = Alignment.Center,
        ) {
            when {
                isLoading -> {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = "Opening PDF…",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                    }
                }
                errorMessage != null -> {
                    GlassCard(modifier = Modifier.padding(24.dp)) {
                        Text(
                            text = "Unable to open PDF",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = errorMessage.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(12.dp))
                        Button(
                            onClick = { retryToken++ },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                            ),
                            modifier = Modifier.testTag("pdf_retry_button"),
                        ) {
                            Text("Retry")
                        }
                    }
                }
                else -> {
                    val bmp = pageCache[(currentPage - 1).coerceAtLeast(0)]
                    if (bmp == null) {
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                    } else {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "PDF Page $currentPage",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxSize()
                                .pointerInput(currentPage) {
                                    detectTapGestures(
                                        onDoubleTap = {
                                            if (scale > 1.2f) {
                                                scale = 1f
                                                offset = Offset.Zero
                                            } else {
                                                scale = 2.2f
                                            }
                                        }
                                    )
                                }
                                .pointerInput(currentPage) {
                                    detectTransformGestures { _, pan, zoom, _ ->
                                        val newScale = (scale * zoom).coerceIn(1f, 4f)
                                        scale = newScale
                                        offset = if (newScale > 1.02f) offset + pan else Offset.Zero
                                    }
                                }
                                .graphicsLayer(
                                    scaleX = scale,
                                    scaleY = scale,
                                    translationX = offset.x,
                                    translationY = offset.y,
                                ),
                        )
                    }

                    if (isFullScreen) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                            contentColor = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(12.dp),
                        ) {
                            IconButton(onClick = { isFullScreen = false }) {
                                Icon(
                                    Icons.Filled.FullscreenExit,
                                    contentDescription = "Exit full screen",
                                    tint = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }
                }
            }
        }

        // Bottom Page & Zoom Controls
        if (pageCount > 0 && !isFullScreen) {
            Surface(
                tonalElevation = 3.dp,
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                contentColor = MaterialTheme.colorScheme.onSurface,
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = {
                                    if (currentPage > 1) {
                                        currentPage--
                                        scale = 1f
                                        offset = Offset.Zero
                                    }
                                },
                                enabled = currentPage > 1,
                                modifier = Modifier.testTag("pdf_prev_page"),
                            ) {
                                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Previous page")
                            }
                            Text(
                                text = "$currentPage / $pageCount",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            IconButton(
                                onClick = {
                                    if (currentPage < pageCount) {
                                        currentPage++
                                        scale = 1f
                                        offset = Offset.Zero
                                    }
                                },
                                enabled = currentPage < pageCount,
                                modifier = Modifier.testTag("pdf_next_page"),
                            ) {
                                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next page")
                            }
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = { scale = (scale - 0.35f).coerceAtLeast(1f); if (scale <= 1.02f) offset = Offset.Zero },
                                modifier = Modifier.testTag("pdf_zoom_out"),
                            ) {
                                Icon(Icons.Filled.ZoomOut, contentDescription = "Zoom out")
                            }
                            Text(
                                text = "${(scale * 100).toInt()}%",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            IconButton(
                                onClick = { scale = (scale + 0.35f).coerceAtMost(4f) },
                                modifier = Modifier.testTag("pdf_zoom_in"),
                            ) {
                                Icon(Icons.Filled.ZoomIn, contentDescription = "Zoom in")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HighlightedSnippetBox(text: String, query: String) {
    val clean = text.replace(Regex("\\s+"), " ").trim()
    val qLower = query.trim().lowercase()
    val idx = clean.lowercase().indexOf(qLower)
    val start = (idx - 40).coerceAtLeast(0)
    val end = (start + 160).coerceAtMost(clean.length)
    val slice = clean.substring(start, end)
    val relIdx = slice.lowercase().indexOf(qLower)

    val highlightBg = MaterialTheme.colorScheme.primaryContainer
    val highlightFg = MaterialTheme.colorScheme.onPrimaryContainer
    val annotated = buildAnnotatedString {
        if (start > 0) append("…")
        if (relIdx >= 0 && qLower.isNotEmpty()) {
            append(slice.substring(0, relIdx))
            withStyle(
                SpanStyle(
                    background = highlightBg,
                    color = highlightFg,
                    fontWeight = FontWeight.Bold,
                )
            ) {
                append(slice.substring(relIdx, (relIdx + qLower.length).coerceAtMost(slice.length)))
            }
            append(slice.substring((relIdx + qLower.length).coerceAtMost(slice.length)))
        } else {
            append(slice)
        }
        if (end < clean.length) append("…")
    }

    Text(
        text = annotated,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 4.dp, bottom = 6.dp),
    )
}
