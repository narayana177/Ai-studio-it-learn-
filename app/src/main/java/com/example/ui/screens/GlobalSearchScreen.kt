package com.example.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.example.data.model.ContentType
import com.example.data.model.DiplomaBranch
import com.example.data.search.GlobalSearchEngine
import com.example.data.search.SearchFilters
import com.example.data.search.SearchHit
import com.example.ui.theme.GlassBadge
import com.example.ui.theme.GlassCard
import com.example.ui.theme.SubjectCodePill
import com.example.ui.theme.itLearnFilterChipBorder
import com.example.ui.theme.itLearnFilterChipColors
import com.example.ui.theme.itLearnTextFieldColors
import com.example.ui.theme.screenHeadingColor

@Composable
fun GlobalSearchScreen(
    query: String,
    filters: SearchFilters,
    recentSearches: List<String>,
    branches: List<DiplomaBranch>,
    results: List<SearchHit>,
    onQueryChange: (String) -> Unit,
    onCommitQuery: (String) -> Unit,
    onClearRecent: () -> Unit,
    onUpdateFilters: (SearchFilters) -> Unit,
    onHitClicked: (SearchHit) -> Unit,
    modifier: Modifier = Modifier,
) {
    val suggestions = listOf("AI-403", "Database Management Systems", "Java Programming", "Machine Learning", "Operating Systems")

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 840.dp),
            ) {
                Text(
                    text = "Global Study Search",
                    style = MaterialTheme.typography.headlineMedium,
                    color = screenHeadingColor(),
                )
                Text(
                    text = "Search subjects, codes, extracted PDF pages & video transcripts (English & Telugu).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(10.dp))

                OutlinedTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    placeholder = { Text("Try AI-403, normalization, java lab…") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(
                                onClick = { onQueryChange("") },
                                modifier = Modifier.testTag("search_clear_button"),
                            ) {
                                Icon(Icons.Filled.Close, contentDescription = "Clear search")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = itLearnTextFieldColors(),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { onCommitQuery(query) }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("global_search_input"),
                )
            }
        }

        // Filters Row
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 840.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val allSelected = filters.branchCode == null && filters.curriculumCode == null &&
                        filters.semester == null && filters.contentType == null
                    FilterChip(
                        selected = allSelected,
                        onClick = { onUpdateFilters(SearchFilters()) },
                        colors = itLearnFilterChipColors(),
                        border = itLearnFilterChipBorder(allSelected),
                        label = { Text("All Filters") },
                    )
                    branches.take(4).forEach { branch ->
                        val selected = filters.branchCode == branch.code
                        FilterChip(
                            selected = selected,
                            onClick = {
                                onUpdateFilters(
                                    filters.copy(branchCode = if (selected) null else branch.code)
                                )
                            },
                            colors = itLearnFilterChipColors(),
                            border = itLearnFilterChipBorder(selected),
                            label = { Text(branch.code) },
                        )
                    }
                    listOf("C-23", "C-26").forEach { curr ->
                        val selected = filters.curriculumCode == curr
                        FilterChip(
                            selected = selected,
                            onClick = {
                                onUpdateFilters(
                                    filters.copy(curriculumCode = if (selected) null else curr)
                                )
                            },
                            colors = itLearnFilterChipColors(),
                            border = itLearnFilterChipBorder(selected),
                            label = { Text(curr) },
                        )
                    }
                    (3..6).forEach { sem ->
                        val selected = filters.semester == sem
                        FilterChip(
                            selected = selected,
                            onClick = {
                                onUpdateFilters(
                                    filters.copy(semester = if (selected) null else sem)
                                )
                            },
                            colors = itLearnFilterChipColors(),
                            border = itLearnFilterChipBorder(selected),
                            label = { Text("Sem $sem") },
                        )
                    }
                    listOf(ContentType.UNIT_NOTES, ContentType.IMPORTANT_QUESTIONS, ContentType.VIDEO).forEach { ct ->
                        val selected = filters.contentType == ct
                        FilterChip(
                            selected = selected,
                            onClick = {
                                onUpdateFilters(
                                    filters.copy(contentType = if (selected) null else ct)
                                )
                            },
                            colors = itLearnFilterChipColors(),
                            border = itLearnFilterChipBorder(selected),
                            label = { Text(ct.label) },
                        )
                    }
                }
            }
        }

        // Suggestions & Recent Searches when query is blank
        if (query.isBlank()) {
            if (recentSearches.isNotEmpty()) {
                item {
                    GlassCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 840.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Filled.History,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "Recent Searches",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                            TextButton(
                                onClick = onClearRecent,
                                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.primary),
                            ) { Text("Clear") }
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            recentSearches.forEach { rec ->
                                FilterChip(
                                    selected = false,
                                    onClick = { onCommitQuery(rec) },
                                    colors = itLearnFilterChipColors(),
                                    border = itLearnFilterChipBorder(false),
                                    label = { Text(rec) },
                                )
                            }
                        }
                    }
                }
            }

            item {
                GlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 840.dp),
                ) {
                    Text(
                        text = "Suggested Searches",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        suggestions.forEach { sug ->
                            FilterChip(
                                selected = false,
                                onClick = { onCommitQuery(sug) },
                                colors = itLearnFilterChipColors(),
                                border = itLearnFilterChipBorder(false),
                                label = { Text(sug) },
                            )
                        }
                    }
                }
            }
        } else {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 840.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "${results.size} result${if (results.size == 1) "" else "s"} found",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.testTag("search_result_count"),
                    )
                }
            }

            if (results.isEmpty()) {
                item {
                    GlassCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 840.dp),
                    ) {
                        Text(
                            text = "No matching results",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Try a subject code (like AI-403), fewer keywords, or import a local PDF in Offline Downloads to index its pages.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            } else {
                items(results, key = { it.id }) { hit ->
                    SearchHitCard(
                        hit = hit,
                        onClick = {
                            onCommitQuery(query)
                            onHitClicked(hit)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 840.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun SearchHitCard(
    hit: SearchHit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    GlassCard(
        modifier = modifier.testTag("search_hit_card_${hit.subjectCode.lowercase()}"),
        onClick = onClick,
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (hit.subjectCode.isNotBlank()) {
                SubjectCodePill(code = hit.subjectCode)
            }
            GlassBadge(label = hit.matchReason)
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = hit.title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(Modifier.height(4.dp))

        val highlightBg = MaterialTheme.colorScheme.primaryContainer
        val highlightFg = MaterialTheme.colorScheme.onPrimaryContainer
        val annotatedPreview = buildAnnotatedString {
            val text = hit.previewSnippet
            val firstTerm = hit.highlightedTerms.firstOrNull { it.isNotBlank() }
            val idx = if (firstTerm != null) text.lowercase().indexOf(firstTerm.lowercase()) else -1
            if (idx >= 0 && firstTerm != null) {
                append(text.substring(0, idx))
                withStyle(
                    SpanStyle(
                        background = highlightBg,
                        color = highlightFg,
                        fontWeight = FontWeight.Bold,
                    )
                ) {
                    append(text.substring(idx, (idx + firstTerm.length).coerceAtMost(text.length)))
                }
                append(text.substring((idx + firstTerm.length).coerceAtMost(text.length)))
            } else {
                append(text)
            }
        }
        Text(
            text = annotatedPreview,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        if (hit.pageNumber > 0 || hit.timestampMs >= 0L) {
            Spacer(Modifier.height(6.dp))
            val jumpLabel = if (hit.pageNumber > 0) {
                "Open PDF at Page ${hit.pageNumber}"
            } else {
                "Jump to Video ${GlobalSearchEngine.formatTimestamp(hit.timestampMs)}"
            }
            Text(
                text = jumpLabel,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}
