package com.habitwork.app.review.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.habitwork.app.data.db.ReviewItemEntity
import com.habitwork.app.data.db.ReviewItemStatus
import com.habitwork.app.domain.journal.JournalEntry
import com.habitwork.app.domain.journal.JournalPrivacy
import com.habitwork.app.domain.journal.ReviewTemplate
import com.habitwork.app.ui.components.DuolingoButton
import com.habitwork.app.ui.components.pressBounce
import com.habitwork.app.ui.theme.HabitColors
import com.habitwork.app.util.DateUtils
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

private val ReviewViolet = Color(0xFFA77BFF)
private val ReviewPink = Color(0xFFFF5C8A)
private val ReviewAmber = Color(0xFFFFB703)
private val ReviewGreen = Color(0xFF22C55E)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReviewScreen(
    onBack: (() -> Unit)? = null,
    viewModel: ReviewViewModel = viewModel(factory = ReviewViewModel.Factory)
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var showSearch by rememberSaveable { mutableStateOf(false) }
    var showAddItemDialog by remember { mutableStateOf(false) }
    var showAddJournalDialog by remember { mutableStateOf(false) }
    var editingEntry by remember { mutableStateOf<JournalEntry?>(null) }
    var showTemplatesManager by remember { mutableStateOf(false) }

    LaunchedEffect(state.message) {
        val message = state.message ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        viewModel.clearMessage()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF2A1F3D),
                        MaterialTheme.colorScheme.background,
                        MaterialTheme.colorScheme.background,
                    )
                )
            )
    ) {
        Scaffold(
            containerColor = Color.Transparent,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                TopAppBar(
                    title = { Text("Day Review", fontWeight = FontWeight.ExtraBold) },
                    navigationIcon = {
                        if (onBack != null) {
                            IconButton(onClick = onBack) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "Back",
                                )
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = Color.Transparent,
                        titleContentColor = MaterialTheme.colorScheme.onSurface,
                    ),
                    actions = {
                        IconButton(
                            onClick = {
                                if (showSearch) {
                                    viewModel.clearSearch()
                                    showSearch = false
                                } else {
                                    showSearch = true
                                }
                            }
                        ) {
                            Icon(
                                imageVector = if (showSearch) Icons.Default.Close else Icons.Default.Search,
                                contentDescription = if (showSearch) "Close search" else "Search history",
                            )
                        }
                        IconButton(onClick = { showTemplatesManager = true }) {
                            Icon(
                                imageVector = Icons.Default.List,
                                contentDescription = "Review templates",
                            )
                        }
                        if (!state.isCompleted) {
                            TextButton(onClick = { viewModel.completeReview() }) {
                                Text("Complete", fontWeight = FontWeight.Bold)
                            }
                        }
                    },
                )
            },
        ) { innerPadding ->
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 2.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                item {
                    DaySelector(
                        selectedDay = state.selectedDay,
                        today = state.today,
                        onPrevious = viewModel::previousDay,
                        onNext = viewModel::nextDay,
                        onToday = viewModel::goToToday,
                    )
                }

                if (showSearch) {
                    item {
                        OutlinedTextField(
                            value = state.searchQuery,
                            onValueChange = viewModel::onSearchQueryChange,
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text("Search history") },
                            placeholder = { Text("Journal text or review prompts") },
                            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                            trailingIcon = {
                                if (state.searchQuery.isNotEmpty()) {
                                    IconButton(onClick = viewModel::clearSearch) {
                                        Icon(Icons.Default.Close, contentDescription = "Clear search")
                                    }
                                }
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                        )
                    }
                    val results = state.searchResults
                    when {
                        state.searchQuery.isBlank() -> item {
                            HintCard("Search your journal entries and review prompts by text. Results open the matching day.")
                        }
                        state.isSearchLoading && results == null -> item {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 20.dp),
                                horizontalArrangement = Arrangement.Center,
                            ) {
                                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                            }
                        }
                        results == null -> Unit
                        results.isEmpty -> item {
                            HintCard("No matches for \"${state.searchQuery.trim()}\".")
                        }
                        else -> {
                            items(results.entries, key = { "search-journal-${it.id}" }) { entry ->
                                val hidden = state.previewsHidden && entry.id !in state.revealedEntryIds
                                SearchJournalResultCard(
                                    entry = entry,
                                    hidden = hidden,
                                    onToggleReveal = { viewModel.toggleEntryRevealed(entry.id) },
                                    onClick = {
                                        viewModel.selectDay(DateUtils.parseDayKey(entry.dayKey))
                                        showSearch = false
                                    },
                                )
                            }
                            items(results.reviewItems, key = { "search-item-${it.id}" }) { item ->
                                SearchReviewResultCard(
                                    item = item,
                                    onClick = {
                                        viewModel.selectDay(DateUtils.parseDayKey(item.dayKey))
                                        showSearch = false
                                    },
                                )
                            }
                        }
                    }
                } else {
                    if (state.isLoading) {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 48.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    } else {
                        item {
                            JournalSection(
                                entries = state.journalEntries,
                                previewsHidden = state.previewsHidden,
                                revealedEntryIds = state.revealedEntryIds,
                                onTogglePreviews = viewModel::setPreviewsHidden,
                                onToggleReveal = viewModel::toggleEntryRevealed,
                                onAdd = { showAddJournalDialog = true },
                                onEdit = { editingEntry = it },
                                onDelete = { viewModel.deleteJournalEntry(it.id) },
                            )
                        }

                        item {
                            TemplateChipsRow(
                                templates = state.templates,
                                onApply = { viewModel.applyTemplate(it) },
                                onManage = { showTemplatesManager = true },
                            )
                        }

                        item {
                            MoodSelector(
                                currentMood = state.review?.mood,
                                onMoodChange = { viewModel.updateMood(it) },
                            )
                        }

                        item {
                            Text(
                                text = "Review items",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 4.dp),
                            )
                        }

                        if (state.items.isEmpty()) {
                            item {
                                Card(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(22.dp),
                                    colors = CardDefaults.cardColors(
                                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                                    ),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.85f)),
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(20.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Checklist,
                                            contentDescription = null,
                                            tint = ReviewViolet,
                                            modifier = Modifier.size(40.dp),
                                        )
                                        Text(
                                            text = "No review items yet",
                                            fontSize = 16.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                        Text(
                                            text = "Apply a template or add your own prompt.",
                                            fontSize = 13.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            textAlign = TextAlign.Center,
                                        )
                                        DuolingoButton(
                                            text = "Add item",
                                            onClick = { showAddItemDialog = true },
                                            leadingIcon = Icons.Default.Add,
                                            containerColor = ReviewViolet,
                                        )
                                    }
                                }
                            }
                        } else {
                            items(state.items, key = { "review-item-${it.id}" }) { item ->
                                ReviewItemCard(
                                    item = item,
                                    onToggle = { viewModel.toggleItem(item) },
                                    onDelete = { if (item.isCustom) viewModel.deleteItem(item.id) },
                                )
                            }
                        }

                        if (!state.isCompleted) {
                            item {
                                DuolingoButton(
                                    text = "Add custom item",
                                    onClick = { showAddItemDialog = true },
                                    leadingIcon = Icons.Default.Add,
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                    contentColor = MaterialTheme.colorScheme.onSurface,
                                    lipColor = MaterialTheme.colorScheme.outlineVariant,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }

                        if (state.isCompleted) {
                            item {
                                Card(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(22.dp),
                                    colors = CardDefaults.cardColors(
                                        containerColor = ReviewGreen.copy(alpha = 0.14f)
                                    ),
                                    border = BorderStroke(1.dp, ReviewGreen.copy(alpha = 0.45f)),
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(18.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.CheckCircle,
                                            contentDescription = null,
                                            tint = ReviewGreen,
                                            modifier = Modifier.size(42.dp),
                                        )
                                        Text(
                                            text = "Review completed",
                                            fontSize = 19.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = ReviewGreen,
                                        )
                                        Text(
                                            text = "Good work reflecting on this day.",
                                            fontSize = 13.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            textAlign = TextAlign.Center,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddItemDialog) {
        AddReviewItemDialog(
            onDismiss = { showAddItemDialog = false },
            onSave = { title -> viewModel.addCustomItem(title) },
        )
    }

    if (showAddJournalDialog) {
        JournalEntryDialog(
            dialogTitle = "New journal entry",
            initialTitle = "",
            initialBody = "",
            onDismiss = { showAddJournalDialog = false },
            onSave = { title, body ->
                viewModel.addJournalEntry(title, body)
                showAddJournalDialog = false
            },
        )
    }

    editingEntry?.let { entry ->
        JournalEntryDialog(
            dialogTitle = "Edit journal entry",
            initialTitle = entry.title,
            initialBody = entry.body,
            onDismiss = { editingEntry = null },
            onSave = { title, body ->
                viewModel.updateJournalEntry(entry.id, title, body)
                editingEntry = null
            },
        )
    }

    if (showTemplatesManager) {
        TemplatesManagerDialog(
            templates = state.templates,
            onDismiss = { showTemplatesManager = false },
            onSaveTemplate = viewModel::saveTemplate,
            onDeleteTemplate = viewModel::deleteTemplate,
        )
    }
}

@Composable
private fun DaySelector(
    selectedDay: LocalDate,
    today: LocalDate,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onToday: () -> Unit,
) {
    val isToday = selectedDay == today
    val label = if (isToday) {
        "Today"
    } else {
        selectedDay.format(DateTimeFormatter.ofPattern("EEEE, MMM d", Locale.getDefault()))
    }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.85f)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onPrevious) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Previous day",
                    tint = MaterialTheme.colorScheme.onSurface,
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = label,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = selectedDay.format(DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.getDefault())),
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (!isToday) {
                TextButton(onClick = onToday) {
                    Text("Today", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
            IconButton(onClick = onNext, enabled = !isToday) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = "Next day",
                    tint = if (isToday) {
                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                )
            }
        }
    }
}

@Composable
private fun HintCard(text: String) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.8f)),
    ) {
        Text(
            text = text,
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(16.dp),
        )
    }
}

@Composable
private fun JournalSection(
    entries: List<JournalEntry>,
    previewsHidden: Boolean,
    revealedEntryIds: Set<Long>,
    onTogglePreviews: (Boolean) -> Unit,
    onToggleReveal: (Long) -> Unit,
    onAdd: () -> Unit,
    onEdit: (JournalEntry) -> Unit,
    onDelete: (JournalEntry) -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.85f)),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Journal",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                Surface(
                    shape = RoundedCornerShape(50),
                    color = ReviewViolet.copy(alpha = 0.18f),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = null,
                            tint = ReviewViolet,
                            modifier = Modifier.size(13.dp),
                        )
                        Text(
                            text = "Private",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = ReviewViolet,
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Hide journal previews",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "Text stays hidden until you reveal it.",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = previewsHidden,
                    onCheckedChange = onTogglePreviews,
                )
            }

            Text(
                text = JournalPrivacy.PRIVATE_NOTE,
                fontSize = 11.sp,
                lineHeight = 15.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            if (entries.isEmpty()) {
                Text(
                    text = "No journal entries for this day yet.",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    entries.forEach { entry ->
                        val hidden = previewsHidden && entry.id !in revealedEntryIds
                        JournalEntryCard(
                            entry = entry,
                            hidden = hidden,
                            onToggleReveal = { onToggleReveal(entry.id) },
                            onEdit = { onEdit(entry) },
                            onDelete = { onDelete(entry) },
                        )
                    }
                }
            }

            DuolingoButton(
                text = "Add journal entry",
                onClick = onAdd,
                leadingIcon = Icons.Default.Add,
                containerColor = ReviewViolet,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun JournalEntryCard(
    entry: JournalEntry,
    hidden: Boolean,
    onToggleReveal: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
    ) {
        Column(
            modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = entry.title.ifBlank { "Untitled entry" },
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = journalTimeLabel(entry),
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = onToggleReveal) {
                    Icon(
                        imageVector = if (hidden) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                        contentDescription = if (hidden) "Reveal journal entry" else "Hide journal entry",
                        tint = ReviewViolet,
                    )
                }
                IconButton(onClick = onEdit) {
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = "Edit journal entry",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = "Delete journal entry",
                        tint = HabitColors.Error,
                    )
                }
            }
            if (hidden) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(end = 8.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = "Journal text hidden",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            } else {
                Text(
                    text = entry.body,
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(end = 8.dp),
                )
            }
        }
    }
}

@Composable
private fun TemplateChipsRow(
    templates: List<ReviewTemplate>,
    onApply: (Long) -> Unit,
    onManage: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Prompt templates",
                fontSize = 16.sp,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onManage) {
                Text("Manage", fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            templates.forEach { template ->
                AssistChip(
                    onClick = { onApply(template.id) },
                    label = { Text(template.name, fontSize = 12.sp, fontWeight = FontWeight.SemiBold) },
                )
            }
            AssistChip(
                onClick = onManage,
                label = { Text("Edit templates", fontSize = 12.sp, fontWeight = FontWeight.SemiBold) },
                leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(15.dp)) },
            )
        }
    }
}

@Composable
private fun SearchJournalResultCard(
    entry: JournalEntry,
    hidden: Boolean,
    onToggleReveal: () -> Unit,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    Surface(
        onClick = onClick,
        interactionSource = interactionSource,
        modifier = Modifier
            .fillMaxWidth()
            .pressBounce(interactionSource),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.85f)),
    ) {
        Row(
            modifier = Modifier.padding(start = 14.dp, end = 4.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = DateUtils.formatDayKey(entry.dayKey),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = ReviewViolet,
                )
                Text(
                    text = entry.title.ifBlank { "Untitled entry" },
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = if (hidden) "Journal text hidden" else entry.body,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
            IconButton(onClick = onToggleReveal) {
                Icon(
                    imageVector = if (hidden) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                    contentDescription = if (hidden) "Reveal journal entry" else "Hide journal entry",
                    tint = ReviewViolet,
                )
            }
        }
    }
}

@Composable
private fun SearchReviewResultCard(
    item: ReviewItemEntity,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    Surface(
        onClick = onClick,
        interactionSource = interactionSource,
        modifier = Modifier
            .fillMaxWidth()
            .pressBounce(interactionSource),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.85f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = Icons.Default.Checklist,
                contentDescription = null,
                tint = ReviewAmber,
                modifier = Modifier.size(20.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = DateUtils.formatDayKey(item.dayKey),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = ReviewAmber,
                )
                Text(
                    text = item.title,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
fun MoodSelector(
    currentMood: Int?,
    onMoodChange: (Int) -> Unit
) {
    var mood by remember(currentMood) { mutableStateOf(currentMood ?: 5) }
    val accent = moodColor(mood)

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.85f)),
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "How was your day?",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                Surface(
                    shape = RoundedCornerShape(50),
                    color = accent.copy(alpha = 0.18f),
                ) {
                    Text(
                        text = if (currentMood == null) "Not rated" else "${currentMood}/10",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = accent,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }

            Text(
                text = moodDescription(mood),
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = accent,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )

            Slider(
                value = mood.toFloat(),
                onValueChange = {
                    mood = it.roundToInt()
                    onMoodChange(mood)
                },
                valueRange = 1f..10f,
                steps = 8,
                modifier = Modifier.fillMaxWidth(),
                colors = SliderDefaults.colors(
                    thumbColor = accent,
                    activeTrackColor = accent,
                    inactiveTrackColor = accent.copy(alpha = 0.3f)
                )
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Terrible", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("Amazing", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
fun ReviewItemCard(
    item: ReviewItemEntity,
    onToggle: () -> Unit,
    onDelete: () -> Unit
) {
    val isDone = item.status == ReviewItemStatus.DONE
    val isMissed = item.status == ReviewItemStatus.MISSED
    val interactionSource = remember { MutableInteractionSource() }

    Card(
        onClick = onToggle,
        interactionSource = interactionSource,
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .pressBounce(interactionSource),
        colors = CardDefaults.cardColors(
            containerColor = if (isDone) ReviewGreen.copy(alpha = 0.12f)
            else if (isMissed) HabitColors.Error.copy(alpha = 0.1f)
            else MaterialTheme.colorScheme.surfaceContainerHigh
        ),
        border = BorderStroke(
            width = 1.dp,
            color = if (isDone) ReviewGreen.copy(alpha = 0.45f)
            else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.85f),
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(
                        if (isDone) ReviewGreen
                        else if (isMissed) HabitColors.Error
                        else Color.Transparent
                    )
                    .border(
                        width = 2.dp,
                        color = if (isDone) ReviewGreen
                        else if (isMissed) HabitColors.Error
                        else MaterialTheme.colorScheme.outline,
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (isDone) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = "Done",
                        tint = Color.Black,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Text(
                text = item.title,
                fontSize = 15.sp,
                fontWeight = if (isDone) FontWeight.Medium else FontWeight.SemiBold,
                color = if (isDone) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
                else if (isMissed) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f)
                else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 12.dp)
            )

            if (item.isCustom) {
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Delete item",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            } else {
                IconButton(onClick = onToggle) {
                    Icon(
                        imageVector = if (isDone) Icons.AutoMirrored.Filled.Undo else Icons.Default.CheckCircle,
                        contentDescription = if (isDone) "Mark pending" else "Mark done",
                        tint = if (isDone) MaterialTheme.colorScheme.onSurfaceVariant else ReviewGreen
                    )
                }
            }
        }
    }
}

@Composable
fun AddReviewItemDialog(
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    var title by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Review Item") },
        text = {
            TextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Item") },
                placeholder = { Text("e.g. Did I drink enough water?") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp)
            )
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (title.isNotBlank()) {
                        onSave(title.trim())
                        onDismiss()
                    }
                },
                enabled = title.isNotBlank()
            ) {
                Text("Add")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
private fun JournalEntryDialog(
    dialogTitle: String,
    initialTitle: String,
    initialBody: String,
    onDismiss: () -> Unit,
    onSave: (String, String) -> Unit,
) {
    var title by remember { mutableStateOf(initialTitle) }
    var body by remember { mutableStateOf(initialBody) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(dialogTitle, fontWeight = FontWeight.ExtraBold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { if (it.length <= JournalPrivacy.MAX_TITLE_LENGTH) title = it },
                    label = { Text("Title (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                )
                OutlinedTextField(
                    value = body,
                    onValueChange = { if (it.length <= JournalPrivacy.MAX_BODY_LENGTH) body = it },
                    label = { Text("Journal entry") },
                    placeholder = { Text("What happened, and how do you feel?") },
                    minLines = 5,
                    maxLines = 9,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    supportingText = {
                        Text(
                            text = "${body.length}/${JournalPrivacy.MAX_BODY_LENGTH}",
                            fontSize = 10.sp,
                        )
                    },
                )
                Text(
                    text = JournalPrivacy.PRIVATE_NOTE,
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (body.isNotBlank()) {
                        onSave(title, body)
                    }
                },
                enabled = body.isNotBlank(),
            ) {
                Text("Save", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
    )
}

@Composable
private fun TemplatesManagerDialog(
    templates: List<ReviewTemplate>,
    onDismiss: () -> Unit,
    onSaveTemplate: (Long?, String, List<String>) -> Unit,
    onDeleteTemplate: (Long) -> Unit,
) {
    var editing by remember { mutableStateOf<ReviewTemplate?>(null) }
    var creatingNew by remember { mutableStateOf(false) }
    var deleteCandidate by remember { mutableStateOf<ReviewTemplate?>(null) }

    val active = editing ?: if (creatingNew) ReviewTemplate(name = "", prompts = listOf("")) else null
    if (active != null) {
        TemplateEditorDialog(
            initial = if (creatingNew) null else active,
            onDismiss = {
                editing = null
                creatingNew = false
            },
            onSave = { id, name, prompts ->
                onSaveTemplate(id, name, prompts)
                editing = null
                creatingNew = false
            },
        )
        return
    }

    val candidate = deleteCandidate
    if (candidate != null) {
        AlertDialog(
            onDismissRequest = { deleteCandidate = null },
            title = { Text("Delete template?") },
            text = { Text("Delete \"${candidate.name}\"? Days that already used it keep their items.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteTemplate(candidate.id)
                        deleteCandidate = null
                    }
                ) {
                    Text("Delete", color = HabitColors.Error, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteCandidate = null }) {
                    Text("Cancel")
                }
            },
        )
        return
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Review templates", fontWeight = FontWeight.ExtraBold) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 380.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (templates.isEmpty()) {
                    Text(
                        text = "No templates yet. Create one to reuse prompts each day.",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                templates.forEach { template ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 12.dp, end = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = template.name,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = "${template.prompts.size} prompts",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            IconButton(onClick = { editing = template }) {
                                Icon(
                                    imageVector = Icons.Default.Edit,
                                    contentDescription = "Edit ${template.name}",
                                )
                            }
                            IconButton(onClick = { deleteCandidate = template }) {
                                Icon(
                                    imageVector = Icons.Default.Delete,
                                    contentDescription = "Delete ${template.name}",
                                    tint = HabitColors.Error,
                                )
                            }
                        }
                    }
                }
                TextButton(onClick = { creatingNew = true }) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("New template", fontWeight = FontWeight.Bold)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close")
            }
        },
    )
}

@Composable
private fun TemplateEditorDialog(
    initial: ReviewTemplate?,
    onDismiss: () -> Unit,
    onSave: (Long?, String, List<String>) -> Unit,
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    val prompts = remember {
        mutableStateListOf<String>().apply {
            if (initial != null && initial.prompts.isNotEmpty()) addAll(initial.prompts) else add("")
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (initial == null) "New template" else "Edit template",
                fontWeight = FontWeight.ExtraBold,
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 400.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { if (it.length <= JournalPrivacy.MAX_TEMPLATE_NAME_LENGTH) name = it },
                    label = { Text("Template name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                )
                prompts.forEachIndexed { index, prompt ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        OutlinedTextField(
                            value = prompt,
                            onValueChange = {
                                if (it.length <= JournalPrivacy.MAX_PROMPT_LENGTH && !it.contains('\n')) {
                                    prompts[index] = it
                                }
                            },
                            label = { Text("Prompt ${index + 1}") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp),
                        )
                        if (prompts.size > 1) {
                            IconButton(onClick = { prompts.removeAt(index) }) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Remove prompt ${index + 1}",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
                if (prompts.size < JournalPrivacy.MAX_TEMPLATE_PROMPTS) {
                    TextButton(onClick = { prompts.add("") }) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Add prompt", fontWeight = FontWeight.Bold)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(initial?.id, name, prompts.toList()) },
                enabled = name.isNotBlank() && prompts.any { it.isNotBlank() },
            ) {
                Text("Save", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
    )
}

private fun journalTimeLabel(entry: JournalEntry): String = try {
    Instant.ofEpochMilli(entry.createdAtEpochMillis)
        .atZone(ZoneId.of(entry.timezoneId))
        .format(DateTimeFormatter.ofPattern("HH:mm", Locale.getDefault()))
} catch (e: Exception) {
    "--:--"
}

fun moodColor(mood: Int): Color = when {
    mood <= 3 -> HabitColors.Error
    mood <= 6 -> HabitColors.Warning
    else -> HabitColors.Secondary
}

fun moodDescription(mood: Int): String = when {
    mood <= 2 -> "Terrible 😞"
    mood == 3 -> "Bad 😔"
    mood == 4 -> "Not great 😕"
    mood == 5 -> "Okay 😐"
    mood == 6 -> "Decent 🙂"
    mood == 7 -> "Good 😊"
    mood == 8 -> "Great 😄"
    mood == 9 -> "Amazing 🤩"
    else -> "Perfect 🌟"
}
