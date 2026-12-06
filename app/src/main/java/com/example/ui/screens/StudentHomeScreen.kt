package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.DownloadedMaterialEntity
import com.example.data.local.StudentPreferences
import com.example.data.model.AcademicSubject
import com.example.data.model.AcademicUnit
import com.example.data.model.ContentType
import com.example.data.model.LearningMaterial
import com.example.data.repository.CloudSyncState
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.FooterBranding
import com.example.ui.theme.GlassBadge
import com.example.ui.theme.GlassCard
import com.example.ui.theme.SubjectCodePill
import com.example.ui.theme.isDarkAppearance
import com.example.ui.theme.itLearnFilterChipBorder
import com.example.ui.theme.itLearnFilterChipColors
import com.example.ui.theme.itLearnOutlinedButtonBorder
import com.example.ui.theme.itLearnOutlinedButtonColors
import com.example.ui.theme.screenHeadingColor

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StudentHomeScreen(
    preferences: StudentPreferences,
    subjects: List<AcademicSubject>,
    downloads: List<DownloadedMaterialEntity>,
    unreadNotificationCount: Int,
    syncState: CloudSyncState,
    onSelectSemester: (Int) -> Unit,
    onOpenBranchSelector: () -> Unit,
    onOpenCurriculumSelector: () -> Unit,
    onOpenSubject: (String) -> Unit,
    onOpenSearch: () -> Unit,
    onOpenAiAssistant: () -> Unit,
    onOpenDownloads: () -> Unit,
    onOpenGroupStudy: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenSettings: () -> Unit,
    onRefreshCloud: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val branch = preferences.selectedBranchCode ?: "AI"
    val curriculum = preferences.selectedCurriculumCode ?: "C-23"
    val semester = preferences.selectedSemester
    val isDark = isDarkAppearance()

    val semesterSubjects = remember(subjects, branch, curriculum, semester) {
        subjects
            .filter {
                it.branchCode.equals(branch, true) &&
                    it.curriculumCode.equals(curriculum, true) &&
                    it.semester == semester
            }
            .distinctBy { it.code }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 840.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.headlineMedium,
                        color = screenHeadingColor(),
                    )
                    Text(
                        text = stringResource(R.string.app_tagline),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onRefreshCloud,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("home_refresh_button"),
                    ) {
                        Icon(
                            Icons.Filled.Refresh,
                            contentDescription = "Sync academic content",
                            tint = MaterialTheme.colorScheme.onBackground,
                        )
                    }
                    IconButton(
                        onClick = onOpenNotifications,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("home_notifications_button"),
                    ) {
                        BadgedBox(
                            badge = {
                                if (unreadNotificationCount > 0) {
                                    Badge(
                                        containerColor = MaterialTheme.colorScheme.error,
                                        contentColor = MaterialTheme.colorScheme.onError,
                                    ) {
                                        Text(unreadNotificationCount.toString())
                                    }
                                }
                            },
                        ) {
                            Icon(
                                Icons.Filled.Notifications,
                                contentDescription = "Notifications",
                                tint = MaterialTheme.colorScheme.onBackground,
                            )
                        }
                    }
                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("home_settings_button"),
                    ) {
                        Icon(
                            Icons.Filled.Settings,
                            contentDescription = "Settings",
                            tint = MaterialTheme.colorScheme.onBackground,
                        )
                    }
                }
            }
        }

        // Academic Profile & Search Quick Bar
        item {
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 840.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FilterChip(
                        selected = true,
                        onClick = onOpenBranchSelector,
                        colors = itLearnFilterChipColors(),
                        border = itLearnFilterChipBorder(true),
                        label = { Text("Branch: $branch", maxLines = 1) },
                        modifier = Modifier.testTag("home_branch_chip"),
                    )
                    FilterChip(
                        selected = true,
                        onClick = onOpenCurriculumSelector,
                        colors = itLearnFilterChipColors(),
                        border = itLearnFilterChipBorder(true),
                        label = { Text(curriculum, maxLines = 1) },
                        modifier = Modifier.testTag("home_curriculum_chip"),
                    )
                    Spacer(Modifier.weight(1f))
                    val syncIcon = if (syncState is CloudSyncState.Ready) Icons.Filled.CloudDone else Icons.Filled.CloudOff
                    Icon(
                        imageVector = syncIcon,
                        contentDescription = "Cloud status",
                        tint = if (syncState is CloudSyncState.Ready) EmeraldSuccess else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                }

                Spacer(Modifier.height(10.dp))

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (isDark) Color(0xFF102448) else Color(0xFFF0F6FF),
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 50.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .clickable(onClick = onOpenSearch)
                        .testTag("home_global_search_bar"),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            Icons.Filled.Search,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = "Search subjects, codes (AI-403), PDFs, transcripts…",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }

        // Quick Action Tiles (AI Tutor, Offline PDFs, Group Study)
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 840.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                HomeQuickActionCard(
                    icon = Icons.Filled.AutoAwesome,
                    title = "AI Tutor",
                    subtitle = "English & Telugu",
                    onClick = onOpenAiAssistant,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("home_ai_card"),
                )
                HomeQuickActionCard(
                    icon = Icons.Filled.FolderOpen,
                    title = "Offline (${downloads.size})",
                    subtitle = "PDFs & Notes",
                    onClick = onOpenDownloads,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("home_downloads_card"),
                )
                HomeQuickActionCard(
                    icon = Icons.Filled.Groups,
                    title = "Group Study",
                    subtitle = "Subject Rooms",
                    onClick = onOpenGroupStudy,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("home_group_study_card"),
                )
            }
        }

        // Semester 1–6 Selector
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 840.dp),
            ) {
                Text(
                    text = "Semester 1 – 6",
                    style = MaterialTheme.typography.titleLarge,
                    color = screenHeadingColor(),
                    modifier = Modifier.padding(bottom = 8.dp),
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    (1..6).forEach { sem ->
                        val selected = semester == sem
                        FilterChip(
                            selected = selected,
                            onClick = { onSelectSemester(sem) },
                            colors = itLearnFilterChipColors(),
                            border = itLearnFilterChipBorder(selected),
                            label = {
                                Text(
                                    text = "Sem $sem",
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                )
                            },
                            modifier = Modifier.testTag("semester_chip_$sem"),
                        )
                    }
                }
            }
        }

        // Subject List or Honest Empty State
        if (semesterSubjects.isEmpty()) {
            item {
                GlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 840.dp),
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Icon(
                            Icons.Filled.MenuBook,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(38.dp),
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = stringResource(R.string.syllabus_coming_soon),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "No verified subjects are published yet for $branch • $curriculum • Semester $semester.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        } else {
            items(semesterSubjects, key = { it.id }) { subject ->
                SubjectRowCard(
                    subject = subject,
                    onClick = { onOpenSubject(subject.id) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 840.dp),
                )
            }
        }

        item {
            FooterBranding()
        }
    }
}

@Composable
private fun HomeQuickActionCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    GlassCard(
        modifier = modifier.heightIn(min = 114.dp),
        onClick = onClick,
        contentPadding = PaddingValues(12.dp),
    ) {
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.size(36.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun SubjectRowCard(
    subject: AcademicSubject,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    GlassCard(
        modifier = modifier.testTag("subject_card_${subject.code.lowercase().replace("-", "_")}"),
        onClick = onClick,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(46.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (subject.isPractical) Icons.Filled.Science else Icons.Filled.MenuBook,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SubjectCodePill(code = subject.code)
                    if (subject.isPractical) {
                        GlassBadge(label = "Lab / Practical")
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = subject.name,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "${subject.curriculumCode} • Semester ${subject.semester} • ${if (subject.isPractical) "Practical" else "Theory"}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(6.dp))
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = "Open ${subject.name}",
                tint = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

@Composable
fun SubjectDetailsScreen(
    subject: AcademicSubject?,
    units: List<AcademicUnit>,
    materials: List<LearningMaterial>,
    downloads: List<DownloadedMaterialEntity>,
    onBack: () -> Unit,
    onOpenPdf: (String, Int) -> Unit,
    onOpenVideo: (String, Long) -> Unit,
    onDownloadMaterial: (LearningMaterial) -> Unit,
    onAskAiForSubject: (AcademicSubject) -> Unit,
    onOpenDownloadsImport: () -> Unit,
) {
    if (subject == null) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            GlassCard(modifier = Modifier.fillMaxWidth().widthIn(max = 520.dp)) {
                Text(
                    text = stringResource(R.string.syllabus_coming_soon),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(Modifier.height(12.dp))
                OutlinedButton(
                    onClick = onBack,
                    colors = itLearnOutlinedButtonColors(),
                    border = itLearnOutlinedButtonBorder(),
                ) {
                    Text("Go Back")
                }
            }
        }
        return
    }

    var selectedCategory by remember { mutableStateOf("All") }
    val categories = listOf("All", "Syllabus", "Notes", "Exams", "Labs", "Media")

    val filteredMaterials = remember(materials, selectedCategory) {
        materials.filter {
            it.isPublished && (selectedCategory == "All" || it.contentType.category == selectedCategory)
        }
    }
    val localSubjectDownloads = remember(downloads, subject.code) {
        downloads.filter { it.subjectCode.equals(subject.code, ignoreCase = true) }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 840.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("subject_back_button"),
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = MaterialTheme.colorScheme.onBackground,
                    )
                }
                Spacer(Modifier.width(6.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SubjectCodePill(code = subject.code)
                        GlassBadge(label = "${subject.curriculumCode} • Sem ${subject.semester}")
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = subject.name,
                        style = MaterialTheme.typography.headlineSmall,
                        color = screenHeadingColor(),
                    )
                }
            }
        }

        item {
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 840.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedButton(
                        onClick = { onAskAiForSubject(subject) },
                        colors = itLearnOutlinedButtonColors(),
                        border = itLearnOutlinedButtonBorder(),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("subject_ask_ai_button"),
                    ) {
                        Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Ask AI Tutor", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    OutlinedButton(
                        onClick = onOpenDownloadsImport,
                        colors = itLearnOutlinedButtonColors(),
                        border = itLearnOutlinedButtonBorder(),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("subject_import_pdf_button"),
                    ) {
                        Icon(Icons.Filled.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Add Local PDF", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }

        // Units & Topics Section
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 840.dp),
            ) {
                Text(
                    text = "Units & Topics",
                    style = MaterialTheme.typography.titleLarge,
                    color = screenHeadingColor(),
                )
                Spacer(Modifier.height(8.dp))
                if (units.isEmpty()) {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = stringResource(R.string.syllabus_coming_soon),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Official units and topics for ${subject.code} will appear automatically once published by the Admin.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else {
                    units.sortedBy { it.unitNumber }.forEach { unit ->
                        GlassCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 8.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                GlassBadge(label = "Unit ${unit.unitNumber}")
                                Text(
                                    text = unit.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            if (unit.topics.isNotEmpty()) {
                                Spacer(Modifier.height(8.dp))
                                unit.topics.forEach { topic ->
                                    Text(
                                        text = "• $topic",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(vertical = 2.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Content Type Filters
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 840.dp),
            ) {
                Text(
                    text = "Learning Materials",
                    style = MaterialTheme.typography.titleLarge,
                    color = screenHeadingColor(),
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    categories.forEach { cat ->
                        val selected = selectedCategory == cat
                        FilterChip(
                            selected = selected,
                            onClick = { selectedCategory = cat },
                            colors = itLearnFilterChipColors(),
                            border = itLearnFilterChipBorder(selected),
                            label = { Text(cat) },
                        )
                    }
                }
            }
        }

        // Local Offline Imports/Downloads for this subject
        if (localSubjectDownloads.isNotEmpty()) {
            items(localSubjectDownloads, key = { "dl_${it.contentId}" }) { dl ->
                GlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 840.dp),
                    onClick = { onOpenPdf(dl.contentId, 1) },
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Description, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = dl.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "Offline • ${dl.pageCount} pages • ${dl.extractionStatus}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        GlassBadge(label = "Open PDF")
                    }
                }
            }
        }

        // Cloud Published Materials
        if (filteredMaterials.isEmpty() && localSubjectDownloads.isEmpty()) {
            item {
                GlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 840.dp),
                ) {
                    Text(
                        text = "No published materials yet",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Published notes, exam papers, lab manuals, and videos for ${subject.code} will sync here automatically.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        } else {
            items(filteredMaterials, key = { it.id }) { mat ->
                GlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 840.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        val icon = when (mat.contentType) {
                            ContentType.VIDEO -> Icons.Filled.PlayCircle
                            ContentType.IMAGE -> Icons.Filled.Image
                            else -> Icons.Filled.Description
                        }
                        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            GlassBadge(label = mat.contentType.label)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = mat.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            if (mat.unitTitle.isNotBlank() || mat.topicTitle.isNotBlank()) {
                                Text(
                                    text = listOf(mat.unitTitle, mat.topicTitle).filter { it.isNotBlank() }.joinToString(" • "),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        if (mat.contentType == ContentType.VIDEO) {
                            IconButton(onClick = { onOpenVideo(mat.id, 0L) }) {
                                Icon(
                                    Icons.Filled.PlayCircle,
                                    contentDescription = "Play video",
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                            }
                        } else if (mat.contentType.isPdf) {
                            IconButton(onClick = { onDownloadMaterial(mat) }) {
                                Icon(
                                    Icons.Filled.Download,
                                    contentDescription = "Download PDF",
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                            }
                            IconButton(onClick = { onOpenPdf(mat.id, 1) }) {
                                Icon(
                                    Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                    contentDescription = "Open PDF",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
