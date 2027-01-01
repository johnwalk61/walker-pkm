package com.walkerware.walkerpkm

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.provider.MediaStore
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.core.net.toUri
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import com.walkerware.walkerpkm.ai.GeminiAi
import com.walkerware.walkerpkm.ai.NanoStatus
import com.walkerware.walkerpkm.ai.NanoSummarizer
import com.walkerware.walkerpkm.ai.SummarizeMode
import com.walkerware.walkerpkm.ai.SummaryEngine
import com.walkerware.walkerpkm.audio.Recorder
import com.walkerware.walkerpkm.data.CallNote
import com.walkerware.walkerpkm.data.CallNoteStore
import com.walkerware.walkerpkm.data.NoteStore
import com.walkerware.walkerpkm.data.VoiceNote
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.absoluteValue
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        SuiteGrants.ensureListener(this)
        SuiteGrants.onDone = {
            Toast.makeText(this, "All Walker permissions granted", Toast.LENGTH_SHORT).show()
        }
        setContent {
            val dark = isSystemInDarkTheme()
            val context = LocalContext.current
            val scheme = remember(dark) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
                } else {
                    if (dark) darkColorScheme() else lightColorScheme()
                }
            }
            MaterialTheme(colorScheme = scheme) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    PkmRoot()
                }
            }
        }
    }
}

private sealed interface Screen {
    data object List : Screen
    data object Calls : Screen
    data class Record(val autoStart: Boolean = false) : Screen
    data object Settings : Screen
    data class Detail(val noteId: String) : Screen
    data class CallDetail(val item: ImportItem, val items: kotlin.collections.List<ImportItem>) : Screen
}

@Composable
private fun PkmRoot() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var screen by remember { mutableStateOf<Screen>(Screen.List) }
    var notes by remember { mutableStateOf<List<VoiceNote>>(emptyList()) }

    // Bumped on every reload: trash/archive mutate the live VoiceNote
    // objects, which can make a reloaded list EQUAL to the previous one,
    // defeating remember(notes) keys below (deleted rows stayed visible).
    var reloadTick by remember { mutableIntStateOf(0) }
    var seasonalOn by remember {
        mutableStateOf(
            context.getSharedPreferences("pkm_settings", Context.MODE_PRIVATE)
                .getBoolean("seasonal_overlay", true)
        )
    }

    fun reload() {
        scope.launch {
            val loaded = withContext(Dispatchers.IO) { NoteStore.loadAll(context) }
            notes = loaded
            reloadTick++
        }
    }
    LaunchedEffect(Unit) { reload() }

    val snackbarHostState = remember { androidx.compose.material3.SnackbarHostState() }
    fun showUndo(message: String, undo: () -> Unit) {
        scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            val result = snackbarHostState.showSnackbar(
                message = message,
                actionLabel = context.getString(R.string.undo_action),
                duration = androidx.compose.material3.SnackbarDuration.Long,
            )
            if (result == androidx.compose.material3.SnackbarResult.ActionPerformed) {
                undo()
            }
        }
    }

    val recorder = remember { Recorder(context.applicationContext) }
    var ramp by remember { mutableLongStateOf(0L) }

    var pendingAutoStart by remember { mutableStateOf(false) }
    var showMicOffer by remember { mutableStateOf(false) }
    val micLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            screen = Screen.Record(pendingAutoStart)
        } else {
            Toast.makeText(context, R.string.mic_permission_needed, Toast.LENGTH_LONG).show()
        }
    }

    fun startRecording(autoStart: Boolean = false) {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
            screen = Screen.Record(autoStart)
        } else {
            pendingAutoStart = autoStart
            showMicOffer = true
        }
    }

    if (showMicOffer) {
        AlertDialog(
            onDismissRequest = { showMicOffer = false },
            title = { Text("Microphone permission") },
            text = { Text("Grant the microphone (and other Walker permissions) through Shizuku, or allow it manually.") },
            confirmButton = {
                TextButton(onClick = {
                    when {
                        !SuiteGrants.isInstalled(context) ->
                            Toast.makeText(context, "Install Shizuku first", Toast.LENGTH_LONG).show()
                        !SuiteGrants.isRunning() ->
                            Toast.makeText(context, "Shizuku server not running — open Shizuku to start it", Toast.LENGTH_LONG).show()
                        else -> {
                            val prevDone = SuiteGrants.onDone
                            SuiteGrants.onDone = {
                                SuiteGrants.onDone = prevDone
                                showMicOffer = false
                                if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                                    screen = Screen.Record(pendingAutoStart)
                                }
                            }
                            val started = SuiteGrants.grantAll(context)
                            if (!started) {
                                SuiteGrants.onDone = prevDone
                                Toast.makeText(context, "Shizuku grant failed", Toast.LENGTH_SHORT).show()
                            } else {
                                Toast.makeText(context, "Granting all Walker permissions…", Toast.LENGTH_SHORT).show()
                                showMicOffer = false
                            }
                        }
                    }
                }) { Text("Grant via Shizuku") }
            },
            dismissButton = {
                TextButton(onClick = {
                    showMicOffer = false
                    micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                }) { Text("Allow manually") }
            },
        )
    }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            Box(Modifier.weight(1f)) {
                BackHandler(enabled = screen !is Screen.List) {
                    screen = when (screen) {
                        is Screen.CallDetail -> Screen.Calls
                        Screen.Calls, Screen.Settings -> Screen.List
                        is Screen.Detail -> Screen.List
                        is Screen.Record -> Screen.List
                        else -> Screen.List
                    }
                }
                when (val s = screen) {
                    Screen.List -> NoteList(
                        notes = notes,
                        refreshTick = reloadTick,
                        onOpen = { screen = Screen.Detail(it.id) },
                        onPullToRecord = { startRecording(autoStart = true) },
                        onArchiveSelected = { selectedNotes, archive ->
                            scope.launch {
                                withContext(Dispatchers.IO) {
                                    selectedNotes.forEach { n -> n.archived = archive; NoteStore.save(context, n) }
                                }
                                reload()
                                showUndo(
                                    context.getString(
                                        if (archive) R.string.archived_toast else R.string.unarchived_toast,
                                        selectedNotes.size,
                                    )
                                ) {
                                    scope.launch {
                                        withContext(Dispatchers.IO) {
                                            selectedNotes.forEach { n -> n.archived = !archive; NoteStore.save(context, n) }
                                        }
                                        reload()
                                    }
                                }
                            }
                        },
                        onDeleteSelected = { selectedNotes ->
                            scope.launch {
                                withContext(Dispatchers.IO) {
                                    selectedNotes.forEach { n ->
                                        NoteStore.trash(context, n)
                                        NoteStore.save(context, n)
                                    }
                                }
                                reload()
                                showUndo(context.getString(R.string.trashed_toast, selectedNotes.size)) {
                                    scope.launch {
                                        withContext(Dispatchers.IO) {
                                            selectedNotes.forEach { n -> NoteStore.restore(n); NoteStore.save(context, n) }
                                        }
                                        reload()
                                    }
                                }
                            }
                        },
                        onDeleteForeverSelected = { selectedNotes ->
                            scope.launch {
                                withContext(Dispatchers.IO) {
                                    selectedNotes.forEach { NoteStore.delete(context, it) }
                                }
                                reload()
                            }
                        },
                        onRestoreSelected = { selectedNotes ->
                            scope.launch {
                                withContext(Dispatchers.IO) {
                                    selectedNotes.forEach { n ->
                                        NoteStore.restore(n)
                                        NoteStore.save(context, n)
                                    }
                                }
                                reload()
                                showUndo(context.getString(R.string.restored_toast, selectedNotes.size)) {
                                    scope.launch {
                                        withContext(Dispatchers.IO) {
                                            selectedNotes.forEach { n -> NoteStore.trash(context, n); NoteStore.save(context, n) }
                                        }
                                        reload()
                                    }
                                }
                            }
                        },
                        onDeleteAudioSelected = { selectedNotes ->
                            scope.launch {
                                withContext(Dispatchers.IO) {
                                    selectedNotes.forEach { n ->
                                        NoteStore.deleteAudioFile(context, n)
                                        NoteStore.save(context, n)
                                    }
                                }
                                reload()
                                Toast.makeText(context, context.getString(R.string.audio_deleted_toast, selectedNotes.size), Toast.LENGTH_SHORT).show()
                            }
                        },
                    )
                    is Screen.Record -> RecordScreen(recorder, autoStart = s.autoStart) { note ->
                        scope.launch {
                            // Load before navigating, or Detail bounces back to
                            // List (note not in the old list yet -> fallback).
                            val loaded = withContext(Dispatchers.IO) {
                                NoteStore.save(context, note)
                                NoteStore.loadAll(context)
                            }
                            notes = loaded
                            screen = Screen.Detail(note.id)
                        }
                    }
                    Screen.Calls -> CallsScreen(
                        notes = notes,
                        onBack = { screen = Screen.List },
                        onOpenCall = { item, all -> screen = Screen.CallDetail(item, all) },
                        onShowUndo = { message, undo -> showUndo(message, undo) },
                    )
                    is Screen.CallDetail -> {
                        val callIndex = s.items.indexOfFirst { it.uriString == s.item.uriString }
                        CallDetailScreen(
                            item = s.item,
                            onBack = { screen = Screen.Calls },
                            onOpenSettings = { screen = Screen.Settings },
                            onPrevious = {
                                s.items.getOrNull(callIndex - 1)?.let { screen = Screen.CallDetail(it, s.items) }
                            },
                            onNext = {
                                s.items.getOrNull(callIndex + 1)?.let { screen = Screen.CallDetail(it, s.items) }
                            },
                        )
                    }
                    Screen.Settings -> SettingsScreen(
                        notes.filter { it.deletedAt == 0L },
                        seasonalOn = seasonalOn,
                        onSeasonalChange = { on ->
                            seasonalOn = on
                            context.getSharedPreferences("pkm_settings", Context.MODE_PRIVATE)
                                .edit().putBoolean("seasonal_overlay", on).apply()
                        },
                    )
                    is Screen.Detail -> {
                        val note = notes.firstOrNull { it.id == s.noteId }
                        if (note != null) {
                            val visibleNotes = notes.filter { it.deletedAt == 0L }
                                .sortedByDescending { it.createdAt }
                            val noteIndex = visibleNotes.indexOfFirst { it.id == s.noteId }
                            DetailScreen(
                                note = note,
                                onBack = { screen = Screen.List },
                                onPrevious = {
                                    visibleNotes.getOrNull(noteIndex - 1)?.let { screen = Screen.Detail(it.id) }
                                },
                                onNext = {
                                    visibleNotes.getOrNull(noteIndex + 1)?.let { screen = Screen.Detail(it.id) }
                                },
                                onOpenSettings = { screen = Screen.Settings },
                                onChanged = {
                                    scope.launch {
                                        withContext(Dispatchers.IO) { NoteStore.save(context, note) }
                                        reload()
                                    }
                                },
                                onDelete = {
                                    scope.launch {
                                        val wasTrashed = note.deletedAt > 0L
                                        withContext(Dispatchers.IO) {
                                            if (wasTrashed) {
                                                NoteStore.delete(context, note)
                                            } else {
                                                NoteStore.trash(context, note)
                                                NoteStore.save(context, note)
                                            }
                                        }
                                        reload()
                                        screen = Screen.List
                                        if (!wasTrashed) {
                                            showUndo(context.getString(R.string.trashed_toast, 1)) {
                                                scope.launch {
                                                    withContext(Dispatchers.IO) {
                                                        NoteStore.restore(note)
                                                        NoteStore.save(context, note)
                                                    }
                                                    reload()
                                                }
                                            }
                                        }
                                    }
                                },
                            )
                        } else {
                            screen = Screen.List
                        }
                    }
                }
            }
            BottomBar(
                screen = screen,
                recording = screen is Screen.Record,
                onList = { screen = Screen.List },
                onMic = {
                    if (screen is Screen.Record) {
                        // stop handled inside RecordScreen via its own button; mic press ignored there
                    } else {
                        startRecording()
                    }
                },
                onCalls = { screen = Screen.Calls },
                onSettings = { screen = Screen.Settings },
            )
        }
        if (seasonalOn) {
            SeasonalOverlay()
        }
        androidx.compose.material3.SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier.align(Alignment.BottomCenter).padding(start = 16.dp, end = 16.dp, bottom = 100.dp),
        )
    }
}

@Composable
private fun BottomBar(screen: Screen, recording: Boolean, onList: () -> Unit, onMic: () -> Unit, onCalls: () -> Unit, onSettings: () -> Unit) {
    Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
        Surface(
            shape = RoundedCornerShape(50),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            shadowElevation = 6.dp,
            tonalElevation = 2.dp,
        ) {
            Row(
                Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                BarItem(Icons.Filled.List, stringResource(R.string.notes_title), screen == Screen.List, onList)
                BarItem(Icons.Filled.Call, stringResource(R.string.calls_title), screen == Screen.Calls, onCalls)
                Surface(
                    shape = CircleShape,
                    color = if (recording) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(62.dp).clickable(onClick = onMic),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Filled.Mic, contentDescription = stringResource(R.string.record_title), tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(30.dp))
                    }
                }
                BarItem(Icons.Filled.Settings, stringResource(R.string.settings_title), screen == Screen.Settings, onSettings)
            }
        }
    }
}

@Composable
private fun BarItem(icon: ImageVector, label: String, selected: Boolean, onClick: () -> Unit) {
    val tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
    Column(
        Modifier.clickable(onClick = onClick).padding(horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(24.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = tint)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun NoteList(
    notes: List<VoiceNote>,
    refreshTick: Int = 0,
    onOpen: (VoiceNote) -> Unit,
    onPullToRecord: () -> Unit,
    onArchiveSelected: (List<VoiceNote>, Boolean) -> Unit,
    onDeleteSelected: (List<VoiceNote>) -> Unit,
    onDeleteForeverSelected: (List<VoiceNote>) -> Unit,
    onRestoreSelected: (List<VoiceNote>) -> Unit,
    onDeleteAudioSelected: (List<VoiceNote>) -> Unit,
) {
    val context = LocalContext.current
    // Pull-down-to-record: accumulate downward drags while the list is at
    // the top; past ~90dp, fire once and jump straight into recording.
    val listState = rememberLazyListState()
    val onPullState = rememberUpdatedState(onPullToRecord)
    val pullThresholdPx = with(LocalDensity.current) { 90.dp.toPx() }
    val pullConnection = remember(listState, pullThresholdPx) {
        object : NestedScrollConnection {
            private var accum = 0f
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.Drag && available.y > 0f && !listState.canScrollBackward) {
                    accum += available.y
                    if (accum > pullThresholdPx) {
                        accum = 0f
                        onPullState.value()
                    }
                } else if (available.y < 0f) {
                    accum = 0f
                }
                return Offset.Zero
            }
        }
    }
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(com.walkerware.walkerpkm.data.NoteFilter.ALL) }
    var sort by remember { mutableStateOf(com.walkerware.walkerpkm.data.NoteSort.NEWEST) }
    // Long-press multi-select: ids of selected notes. Non-empty = selection mode.
    var selectedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var swipeDeleteNote by remember { mutableStateOf<VoiceNote?>(null) }
    var confirmEmptyTrash by remember { mutableStateOf(false) }
    val selectionMode = selectedIds.isNotEmpty()
    fun toggleSelected(id: String) {
        selectedIds = if (id in selectedIds) selectedIds - id else selectedIds + id
    }
    // Changing filter/sort/search drops the selection — it referred to the old view.
    LaunchedEffect(filter, sort, query) { selectedIds = emptySet() }
    val now = remember(query, filter, sort, notes) { System.currentTimeMillis() }
    val terms = remember(query) { com.walkerware.walkerpkm.data.NoteSearch.termsOf(query) }
    val hits = remember(notes, refreshTick, query, filter, sort, now) {
        val found = com.walkerware.walkerpkm.data.NoteSearch.search(notes, query, filter, now)
        if (query.isBlank()) {
            val sortedNotes = com.walkerware.walkerpkm.data.NoteSearch.sorted(
                found.map { it.note }, sort
            )
            val byId = found.associateBy { it.note.id }
            sortedNotes.mapNotNull { byId[it.id] }
        } else {
            found
        }
    }
    val pool = remember(notes, refreshTick, filter) {
        when (filter) {
            com.walkerware.walkerpkm.data.NoteFilter.TRASHED -> notes.filter { it.deletedAt > 0L }
            com.walkerware.walkerpkm.data.NoteFilter.ARCHIVED -> notes.filter { it.archived && it.deletedAt == 0L }
            else -> notes.filter { !it.archived && it.deletedAt == 0L }
        }
    }
    val totalMs = remember(pool) { pool.sumOf { it.durationMs } }
    val sizeById = remember(notes, refreshTick) {
        val dir = NoteStore.dir(context)
        notes.associate { it.id to runCatching { it.audioFile(dir).length() }.getOrDefault(0L) }
    }

    // Display rows: optional date-group headers when browsing unfiltered by text.
    val searching = query.isNotBlank()
    val showGroups = !searching && sort == com.walkerware.walkerpkm.data.NoteSort.NEWEST
    val zone = remember { java.time.ZoneId.systemDefault() }
    fun bucketOf(createdAt: Long): Int {
        val today = java.time.LocalDate.ofInstant(java.time.Instant.ofEpochMilli(now), zone)
        val day = java.time.LocalDate.ofInstant(java.time.Instant.ofEpochMilli(createdAt), zone)
        val diff = java.time.temporal.ChronoUnit.DAYS.between(day, today)
        return when {
            diff <= 0L -> 0
            diff == 1L -> 1
            diff < 7L -> 2
            diff < 30L -> 3
            else -> 4
        }
    }
    val groupLabels = listOf(
        stringResource(R.string.group_today),
        stringResource(R.string.group_yesterday),
        stringResource(R.string.group_week),
        stringResource(R.string.group_month),
        stringResource(R.string.group_older),
    )

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Text(
            stringResource(R.string.app_name),
            style = MaterialTheme.typography.headlineLarge,
            modifier = Modifier.padding(top = 20.dp, bottom = 2.dp),
        )
        Text(
            stringResource(R.string.notes_count_format, pool.size, formatDuration(totalMs)),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            stringResource(R.string.pull_to_record_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 10.dp),
        )
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text(stringResource(R.string.search_notes)) },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { query = "" }) {
                        Icon(Icons.Filled.Close, contentDescription = null)
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(50),
            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
        )
        Row(
            Modifier.fillMaxWidth().padding(bottom = 8.dp)
                .clip(RoundedCornerShape(50))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            val segments = listOf(
                com.walkerware.walkerpkm.data.NoteFilter.ALL to stringResource(R.string.search_chip_all),
                com.walkerware.walkerpkm.data.NoteFilter.LAST_7_DAYS to stringResource(R.string.search_chip_week),
                com.walkerware.walkerpkm.data.NoteFilter.TRANSCRIBED to stringResource(R.string.search_chip_transcribed),
                com.walkerware.walkerpkm.data.NoteFilter.SUMMARIZED to stringResource(R.string.search_chip_summarized),
            )
            segments.forEach { (value, label) ->
                val selected = filter == value
                Box(
                    Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(50))
                        .background(if (selected) MaterialTheme.colorScheme.primary else androidx.compose.ui.graphics.Color.Transparent)
                        .clickable { filter = value }
                        .padding(vertical = 9.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        label,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = if (selected) androidx.compose.ui.text.font.FontWeight.Bold else androidx.compose.ui.text.font.FontWeight.Normal,
                        ),
                        color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState()).padding(bottom = 12.dp)) {
            FilterChip(
                selected = sort == com.walkerware.walkerpkm.data.NoteSort.NEWEST,
                onClick = { sort = com.walkerware.walkerpkm.data.NoteSort.NEWEST },
                label = { Text(stringResource(R.string.sort_newest)) },
            )
            FilterChip(
                selected = sort == com.walkerware.walkerpkm.data.NoteSort.OLDEST,
                onClick = { sort = com.walkerware.walkerpkm.data.NoteSort.OLDEST },
                label = { Text(stringResource(R.string.sort_oldest)) },
            )
            FilterChip(
                selected = sort == com.walkerware.walkerpkm.data.NoteSort.TITLE,
                onClick = { sort = com.walkerware.walkerpkm.data.NoteSort.TITLE },
                label = { Text(stringResource(R.string.sort_title)) },
            )
            FilterChip(
                selected = filter == com.walkerware.walkerpkm.data.NoteFilter.ARCHIVED,
                onClick = {
                    filter = if (filter == com.walkerware.walkerpkm.data.NoteFilter.ARCHIVED) {
                        com.walkerware.walkerpkm.data.NoteFilter.ALL
                    } else {
                        com.walkerware.walkerpkm.data.NoteFilter.ARCHIVED
                    }
                },
                label = { Text(stringResource(R.string.search_chip_archived)) },
            )
            FilterChip(
                selected = filter == com.walkerware.walkerpkm.data.NoteFilter.TRASHED,
                onClick = {
                    filter = if (filter == com.walkerware.walkerpkm.data.NoteFilter.TRASHED) {
                        com.walkerware.walkerpkm.data.NoteFilter.ALL
                    } else {
                        com.walkerware.walkerpkm.data.NoteFilter.TRASHED
                    }
                },
                label = { Text(stringResource(R.string.search_chip_trash)) },
            )
        }
        if (filter == com.walkerware.walkerpkm.data.NoteFilter.TRASHED) {
            val trashedNotes = notes.filter { it.deletedAt > 0L }
            if (trashedNotes.isNotEmpty()) {
                FilledTonalButton(
                    onClick = { confirmEmptyTrash = true },
                    modifier = Modifier.padding(bottom = 12.dp),
                ) {
                    Icon(Icons.Filled.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.empty_trash))
                }
            }
        }
        if (selectionMode) {
            val allVisibleSelected = hits.isNotEmpty() && hits.all { it.note.id in selectedIds }
            val selectedNotes = notes.filter { it.id in selectedIds }
            val inArchived = filter == com.walkerware.walkerpkm.data.NoteFilter.ARCHIVED
            val inTrash = filter == com.walkerware.walkerpkm.data.NoteFilter.TRASHED
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
            ) {
                Column(Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            stringResource(R.string.selection_count, selectedIds.size),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(onClick = { selectedIds = emptySet() }) {
                            Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.deselect_all), tint = MaterialTheme.colorScheme.onPrimaryContainer)
                        }
                    }
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TextButton(onClick = {
                            selectedIds = if (allVisibleSelected) emptySet()
                            else hits.map { it.note.id }.toSet()
                        }) {
                            Text(
                                stringResource(if (allVisibleSelected) R.string.deselect_all else R.string.select_all),
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        }
                        TextButton(
                            enabled = selectedNotes.isNotEmpty(),
                            onClick = {
                                if (inTrash) onRestoreSelected(selectedNotes)
                                else onArchiveSelected(selectedNotes, !inArchived)
                                selectedIds = emptySet()
                            },
                        ) {
                            Icon(
                                if (inTrash) Icons.Filled.CheckCircle else Icons.Filled.Archive,
                                contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                stringResource(
                                    when {
                                        inTrash -> R.string.restore_action
                                        inArchived -> R.string.unarchive_action
                                        else -> R.string.archive_action
                                    }
                                ),
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        }
                        TextButton(
                            enabled = selectedNotes.isNotEmpty(),
                            onClick = { showDeleteConfirm = true },
                        ) {
                            Icon(Icons.Filled.Delete, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onPrimaryContainer)
                            Spacer(Modifier.width(6.dp))
                            Text(
                                stringResource(if (inTrash) R.string.delete_forever else R.string.delete_note),
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        }
                    }
                }
            }
        }
        if (hits.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    stringResource(
                        when (filter) {
                            com.walkerware.walkerpkm.data.NoteFilter.TRASHED -> R.string.trash_empty
                            com.walkerware.walkerpkm.data.NoteFilter.ARCHIVED -> R.string.archived_empty
                            else -> R.string.no_notes_yet
                        }
                    ),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier.nestedScroll(pullConnection),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                var lastBucket = -1
                hits.forEachIndexed { index, hit ->
                    val bucket = bucketOf(hit.note.createdAt)
                    if (showGroups && bucket != lastBucket) {
                        lastBucket = bucket
                        item(key = "header-$bucket") {
                            Text(
                                groupLabels[bucket],
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(top = 10.dp, bottom = 2.dp),
                            )
                        }
                    }
                    item(key = hit.note.id) {
                        val note = hit.note
                        val isSelected = note.id in selectedIds
                        val inArchivedView = filter == com.walkerware.walkerpkm.data.NoteFilter.ARCHIVED
                        val dismissState = androidx.compose.material3.rememberSwipeToDismissBoxState(
                            confirmValueChange = { value ->
                                when (value) {
                                    androidx.compose.material3.SwipeToDismissBoxValue.StartToEnd -> {
                                        swipeDeleteNote = note
                                        false
                                    }
                                    androidx.compose.material3.SwipeToDismissBoxValue.EndToStart -> {
                                        if (filter == com.walkerware.walkerpkm.data.NoteFilter.TRASHED) {
                                            onRestoreSelected(listOf(note))
                                        } else {
                                            onArchiveSelected(listOf(note), !inArchivedView)
                                        }
                                        false
                                    }
                                    androidx.compose.material3.SwipeToDismissBoxValue.Settled -> true
                                }
                            }
                        )
                        androidx.compose.material3.SwipeToDismissBox(
                            state = dismissState,
                            backgroundContent = {
                                val dir = dismissState.dismissDirection
                                Box(
                                    Modifier.fillMaxSize().clip(RoundedCornerShape(24.dp))
                                        .background(
                                            if (dir == androidx.compose.material3.SwipeToDismissBoxValue.StartToEnd)
                                                MaterialTheme.colorScheme.errorContainer
                                            else MaterialTheme.colorScheme.primaryContainer
                                        )
                                        .padding(horizontal = 20.dp),
                                    contentAlignment = if (dir == androidx.compose.material3.SwipeToDismissBoxValue.StartToEnd)
                                        Alignment.CenterStart
                                    else Alignment.CenterEnd,
                                ) {
                                    if (dir == androidx.compose.material3.SwipeToDismissBoxValue.StartToEnd) {
                                        Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.delete_note), tint = MaterialTheme.colorScheme.onErrorContainer)
                                    } else {
                                        Icon(Icons.Filled.Archive, contentDescription = stringResource(R.string.archive_action), tint = MaterialTheme.colorScheme.onPrimaryContainer)
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                        Surface(
                            shape = RoundedCornerShape(24.dp),
                            color = if (isSelected) MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier.fillMaxWidth()
                                .then(
                                    if (isSelected) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(24.dp))
                                    else Modifier
                                )
                                .combinedClickable(
                                    onClick = {
                                        if (selectionMode) toggleSelected(note.id) else onOpen(note)
                                    },
                                    onLongClick = { toggleSelected(note.id) },
                                ),
                        ) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        formatDate(note.createdAt) +
                                            formatSize(sizeById[note.id] ?: 0L).let { if (it.isNotEmpty()) " · $it" else "" },
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.weight(1f),
                                    )
                                    if (isSelected) {
                                        Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                    }
                                    if (note.hasTranscript()) {
                                        Icon(Icons.Filled.Check, contentDescription = null, tint = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                                    }
                                }
                                Text(note.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                val snippetText = if (searching) hit.snippet else note.summary.ifBlank { note.transcript }
                                if (snippetText.isNotBlank()) {
                                    Text(
                                        text = if (searching) {
                                            com.walkerware.walkerpkm.data.NoteSearch.highlight(
                                                snippetText, terms, MaterialTheme.colorScheme.primary
                                            )
                                        } else {
                                            androidx.compose.ui.text.AnnotatedString(snippetText)
                                        },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Text(
                                    formatDuration(note.durationMs),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        }
                    }
                }
                item { Spacer(Modifier.height(8.dp)) }
            }
        }
    }

    if (showDeleteConfirm) {
        val selectedNotes = notes.filter { it.id in selectedIds }
        val inTrashDialog = filter == com.walkerware.walkerpkm.data.NoteFilter.TRASHED
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text(stringResource(if (inTrashDialog) R.string.delete_forever else R.string.delete_note)) },
            text = {
                Text(
                    stringResource(
                        if (inTrashDialog) R.string.delete_forever_confirm else R.string.move_to_trash_confirm,
                        selectedNotes.size,
                    )
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showDeleteConfirm = false
                    if (inTrashDialog) onDeleteForeverSelected(selectedNotes) else onDeleteSelected(selectedNotes)
                    selectedIds = emptySet()
                }) {
                    Text(
                        stringResource(if (inTrashDialog) R.string.delete_forever else R.string.delete_note),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            },
            dismissButton = {
                Column(horizontalAlignment = Alignment.End) {
                    if (!inTrashDialog) {
                        TextButton(onClick = {
                            showDeleteConfirm = false
                            val withAudio = selectedNotes.filter { it.hasAudioFile(NoteStore.dir(context)) }
                            if (withAudio.isNotEmpty()) onDeleteAudioSelected(withAudio)
                            selectedIds = emptySet()
                        }) { Text(stringResource(R.string.delete_recordings_only)) }
                    }
                    TextButton(onClick = { showDeleteConfirm = false }) { Text(stringResource(android.R.string.cancel)) }
                }
            },
        )
    }

    if (confirmEmptyTrash) {
        val trashedCount = notes.count { it.deletedAt > 0L }
        AlertDialog(
            onDismissRequest = { confirmEmptyTrash = false },
            title = { Text(stringResource(R.string.empty_trash)) },
            text = { Text(stringResource(R.string.delete_forever_confirm, trashedCount)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmEmptyTrash = false
                    onDeleteForeverSelected(notes.filter { it.deletedAt > 0L })
                }) { Text(stringResource(R.string.empty_trash)) }
            },
            dismissButton = { TextButton(onClick = { confirmEmptyTrash = false }) { Text(stringResource(android.R.string.cancel)) } },
        )
    }

    val swipeTarget = swipeDeleteNote
    if (swipeTarget != null) {
        val inTrashSwipe = filter == com.walkerware.walkerpkm.data.NoteFilter.TRASHED
        AlertDialog(
            onDismissRequest = { swipeDeleteNote = null },
            title = { Text(stringResource(if (inTrashSwipe) R.string.delete_forever else R.string.delete_note)) },
            text = {
                Text(
                    stringResource(
                        if (inTrashSwipe) R.string.delete_forever_confirm else R.string.move_to_trash_confirm,
                        1,
                    )
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    swipeDeleteNote = null
                    if (inTrashSwipe) onDeleteForeverSelected(listOf(swipeTarget)) else onDeleteSelected(listOf(swipeTarget))
                }) {
                    Text(
                        stringResource(if (inTrashSwipe) R.string.delete_forever else R.string.delete_note),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            },
            dismissButton = {
                Column(horizontalAlignment = Alignment.End) {
                    if (!inTrashSwipe) {
                        TextButton(onClick = {
                            swipeDeleteNote = null
                            if (swipeTarget.hasAudioFile(NoteStore.dir(context))) {
                                onDeleteAudioSelected(listOf(swipeTarget))
                            }
                        }) { Text(stringResource(R.string.delete_recordings_only)) }
                    }
                    TextButton(onClick = { swipeDeleteNote = null }) { Text(stringResource(android.R.string.cancel)) }
                }
            },
        )
    }
}

private data class ImportItem(
    val uriString: String,
    val name: String,
    val dateAddedMs: Long,
    val durationMs: Long,
    val sizeBytes: Long,
    val callLabel: String = "",
    val reasonTag: String = "",
)

@Composable
private fun CallsScreen(
    notes: List<VoiceNote>,
    onBack: () -> Unit,
    onOpenCall: (ImportItem, List<ImportItem>) -> Unit,
    onShowUndo: (String, () -> Unit) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var items by remember { mutableStateOf<List<ImportItem>>(emptyList()) }
    var denied by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<ImportItem?>(null) }
    val deleteLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult(),
    ) { result ->
        val item = pendingDelete
        pendingDelete = null
        if (item != null && result.resultCode == android.app.Activity.RESULT_OK) {
            CallNoteStore.delete(context, item.uriString)
            items = items.filterNot { it.uriString == item.uriString }
            Toast.makeText(context, R.string.calls_recording_deleted, Toast.LENGTH_SHORT).show()
        }
    }
    fun hideItem(item: ImportItem) {
        scope.launch(Dispatchers.IO) {
            val stored = CallNoteStore.load(context, item.uriString) ?: CallNote()
            stored.hidden = true
            CallNoteStore.save(context, item.uriString, stored)
        }
        items = items.filterNot { it.uriString == item.uriString }
        onShowUndo(context.getString(R.string.calls_remove_from_list)) {
            scope.launch(Dispatchers.IO) {
                val restored = CallNoteStore.load(context, item.uriString) ?: CallNote()
                restored.hidden = false
                CallNoteStore.save(context, item.uriString, restored)
            }
            scope.launch {
                items = withContext(Dispatchers.IO) {
                    queryCallRecordings(context).filter { !CallNoteStore.isHidden(context, it.uriString) }
                }
            }
        }
    }
    fun requestDeleteRecording(item: ImportItem) {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
            runCatching {
                val sender = MediaStore.createDeleteRequest(
                    context.contentResolver, listOf(Uri.parse(item.uriString)),
                )
                deleteLauncher.launch(
                    androidx.activity.result.IntentSenderRequest.Builder(sender).build(),
                )
            }.onFailure {
                Toast.makeText(context, R.string.calls_delete_failed, Toast.LENGTH_LONG).show()
            }
        } else {
            hideItem(item)
        }
    }
    var playingUri by remember { mutableStateOf<String?>(null) }
    val player = remember { ExoPlayer.Builder(context).build() }
    DisposableEffect(Unit) { onDispose { player.release() } }
    LaunchedEffect(playingUri) {
        while (playingUri != null) {
            if (player.playbackState == androidx.media3.common.Player.STATE_ENDED) playingUri = null
            delay(400)
        }
    }
    val importedUris = remember(notes) {
        notes.mapNotNull { it.sourceUri.takeIf { s -> s.isNotEmpty() } }.toSet()
    }
    suspend fun loadItems() {
        items = withContext(Dispatchers.IO) {
            queryCallRecordings(context).filter { !CallNoteStore.isHidden(context, it.uriString) }
        }
    }
    val callLogLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) {
        scope.launch { loadItems() }
    }
    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            if (androidx.core.content.ContextCompat.checkSelfPermission(
                    context, Manifest.permission.READ_CALL_LOG,
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                callLogLauncher.launch(Manifest.permission.READ_CALL_LOG)
            }
            scope.launch { loadItems() }
        } else {
            denied = true
        }
    }
    LaunchedEffect(Unit) {
        val needed = android.os.Build.VERSION.SDK_INT >= 33 &&
            androidx.core.content.ContextCompat.checkSelfPermission(
                context, Manifest.permission.READ_MEDIA_AUDIO,
            ) != PackageManager.PERMISSION_GRANTED
        val callLogNeeded = androidx.core.content.ContextCompat.checkSelfPermission(
            context, Manifest.permission.READ_CALL_LOG,
        ) != PackageManager.PERMISSION_GRANTED
        if (needed) {
            permLauncher.launch(Manifest.permission.READ_MEDIA_AUDIO)
        } else if (callLogNeeded) {
            callLogLauncher.launch(Manifest.permission.READ_CALL_LOG)
        }
        loadItems()
    }

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(top = 20.dp, bottom = 4.dp),
        ) {
            IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, contentDescription = null) }
            Text(
                stringResource(R.string.calls_title),
                style = MaterialTheme.typography.headlineSmall,
            )
        }
        Text(
            stringResource(R.string.calls_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 12.dp),
        )
        when {
            denied -> Text(
                stringResource(R.string.import_permission_denied),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
            )
            items.isEmpty() -> Text(
                stringResource(R.string.import_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            else -> LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(items, key = { it.uriString }) { item ->
                    val already = item.uriString in importedUris
                    val dismissState = androidx.compose.material3.rememberSwipeToDismissBoxState(
                        confirmValueChange = { value ->
                            when (value) {
                                androidx.compose.material3.SwipeToDismissBoxValue.StartToEnd -> {
                                    hideItem(item)
                                    false
                                }
                                androidx.compose.material3.SwipeToDismissBoxValue.EndToStart -> {
                                    pendingDelete = item
                                    false
                                }
                                androidx.compose.material3.SwipeToDismissBoxValue.Settled -> true
                            }
                        }
                    )
                    androidx.compose.material3.SwipeToDismissBox(
                        state = dismissState,
                        backgroundContent = {
                            val dir = dismissState.dismissDirection
                            Box(
                                Modifier.fillMaxSize().clip(RoundedCornerShape(20.dp))
                                    .background(
                                        if (dir == androidx.compose.material3.SwipeToDismissBoxValue.StartToEnd)
                                            MaterialTheme.colorScheme.primaryContainer
                                        else MaterialTheme.colorScheme.errorContainer
                                    )
                                    .padding(horizontal = 20.dp),
                                contentAlignment = if (dir == androidx.compose.material3.SwipeToDismissBoxValue.StartToEnd)
                                    Alignment.CenterStart
                                else Alignment.CenterEnd,
                            ) {
                                if (dir == androidx.compose.material3.SwipeToDismissBoxValue.StartToEnd) {
                                    Icon(Icons.Filled.Archive, contentDescription = stringResource(R.string.calls_remove_from_list), tint = MaterialTheme.colorScheme.onPrimaryContainer)
                                } else {
                                    Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.delete_recording), tint = MaterialTheme.colorScheme.onErrorContainer)
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = if (already) MaterialTheme.colorScheme.surfaceContainerLow
                        else MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            Modifier.padding(14.dp)
                                .clickable { onOpenCall(item, items) },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            val isPlayingThis = playingUri == item.uriString
                            IconButton(onClick = {
                                if (isPlayingThis) {
                                    player.stop()
                                    playingUri = null
                                } else {
                                    player.setMediaItem(MediaItem.fromUri(Uri.parse(item.uriString)))
                                    player.prepare()
                                    player.play()
                                    playingUri = item.uriString
                                }
                            }) {
                                Icon(
                                    if (isPlayingThis) Icons.Filled.Stop else Icons.Filled.PlayArrow,
                                    contentDescription = stringResource(R.string.listen),
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                            }
                            Column(Modifier.weight(1f)) {
                                Text(item.name, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    "${formatDate(item.dateAddedMs)} · ${formatDuration(item.durationMs)}" +
                                        formatSize(item.sizeBytes).let { if (it.isNotEmpty()) " · $it" else "" } +
                                        item.callLabel.let { if (it.isNotEmpty()) " · $it" else "" } +
                                        item.reasonTag.let { if (it.isNotEmpty()) " · $it" else "" },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            if (already) {
                                Text(
                                    stringResource(R.string.imported_label),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                    }
                }
                item { Spacer(Modifier.height(8.dp)) }
            }
        }
    }

    val pending = pendingDelete
    if (pending != null) {
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text(stringResource(R.string.delete_recording)) },
            text = { Text(stringResource(R.string.calls_delete_confirm)) },
            confirmButton = {
                TextButton(onClick = {
                    pendingDelete = null
                    requestDeleteRecording(pending)
                }) { Text(stringResource(R.string.delete_recording)) }
            },
            dismissButton = { TextButton(onClick = { pendingDelete = null }) { Text(stringResource(android.R.string.cancel)) } },
        )
    }
}

private fun queryCallRecordings(context: Context): List<ImportItem> {
    val out = mutableListOf<ImportItem>()
    val projection = arrayOf(
        MediaStore.Audio.Media._ID,
        MediaStore.Audio.Media.DISPLAY_NAME,
        MediaStore.Audio.Media.DATE_ADDED,
        MediaStore.Audio.Media.DURATION,
        MediaStore.Audio.Media.SIZE,
    )
    val baseUri = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
    for (folder in listOf("Recordings/Walker Call Answer", "Recordings/AM Call Assistant")) {
        runCatching {
            context.contentResolver.query(
                baseUri,
                projection,
                "${MediaStore.Audio.Media.RELATIVE_PATH} LIKE ?",
                arrayOf("$folder%"),
                "${MediaStore.Audio.Media.DATE_ADDED} DESC",
            )?.use { cursor ->
                val idIdx = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val nameIdx = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DISPLAY_NAME)
                val dateIdx = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_ADDED)
                val durIdx = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                val sizeIdx = cursor.getColumnIndex(MediaStore.Audio.Media.SIZE)
                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idIdx)
                    if (id <= 0) continue
                    val rawName = cursor.getString(nameIdx).orEmpty()
                    val tag = Regex("_(?:in|out)_(.+)\\.[^.]+$").find(rawName)?.groupValues?.get(1).orEmpty()
                    out += ImportItem(
                        uriString = Uri.withAppendedPath(baseUri, id.toString()).toString(),
                        name = rawName,
                        dateAddedMs = cursor.getLong(dateIdx) * 1000L,
                        durationMs = cursor.getLong(durIdx),
                        sizeBytes = if (sizeIdx >= 0) cursor.getLong(sizeIdx) else 0L,
                        reasonTag = tag.replace('-', ' '),
                    )
                }
            }
        }
    }
    val labels = callLogLabels(context, out)
    return out.map { item ->
        val stored = CallNoteStore.load(context, item.uriString)
        val matched = labels[item.uriString].orEmpty()
        if (matched.isNotBlank() && matched != stored?.callerLabel) {
            // Persist at first match: clearing the call log later must not
            // unlabel this recording.
            val updated = stored ?: CallNote()
            updated.callerLabel = matched
            CallNoteStore.save(context, item.uriString, updated)
        }
        val label = matched
            .ifBlank { stored?.callerLabel.orEmpty() }
            .ifBlank { contactLabelFromTag(context, item) }
            .ifEmpty {
                when {
                    "_in" in item.name -> "Incoming call"
                    "_out" in item.name -> "Outgoing call"
                    else -> ""
                }
            }
        item.copy(callLabel = label)
    }.sortedByDescending { it.dateAddedMs }
}

/**
 * Best-effort caller identification from the system call log: nearest call
 * starting within 3 minutes of the recording. Empty when the call-log
 * permission is denied (the caller then just sees date/direction).
 */
/**
 * Recovers a caller label from a phone number embedded in the reason tag
 * (e.g. a RegEx rule's number), resolved through Contacts. Used when the
 * call log has no matching entry (e.g. after the user cleared it).
 */
private fun contactLabelFromTag(context: Context, item: ImportItem): String {
    val digits = item.reasonTag.filter { it.isDigit() }
    if (digits.length < 7) return ""
    val kind = when {
        "_in" in item.name -> "Incoming"
        "_out" in item.name -> "Outgoing"
        else -> return ""
    }
    val name = runCatching {
        val uri = android.provider.ContactsContract.PhoneLookup.CONTENT_FILTER_URI
            .buildUpon().appendPath(android.net.Uri.encode(digits)).build()
        context.contentResolver.query(
            uri,
            arrayOf(android.provider.ContactsContract.PhoneLookup.DISPLAY_NAME),
            null, null, null,
        )?.use { c -> if (c.moveToFirst()) c.getString(0).orEmpty() else "" }
    }.getOrNull().orEmpty()
    return if (name.isNotBlank()) "$kind · $name" else ""
}

private fun callLogLabels(context: Context, items: List<ImportItem>): Map<String, String> {
    if (items.isEmpty()) return emptyMap()
    val calls = mutableListOf<Triple<Long, Int, String>>()
    runCatching {
        context.contentResolver.query(
            android.provider.CallLog.Calls.CONTENT_URI,
            arrayOf(
                android.provider.CallLog.Calls.NUMBER,
                android.provider.CallLog.Calls.DATE,
                android.provider.CallLog.Calls.TYPE,
            ),
            null,
            null,
            "${android.provider.CallLog.Calls.DATE} DESC",
        )?.use { cursor ->
            val numIdx = cursor.getColumnIndexOrThrow(android.provider.CallLog.Calls.NUMBER)
            val dateIdx = cursor.getColumnIndexOrThrow(android.provider.CallLog.Calls.DATE)
            val typeIdx = cursor.getColumnIndexOrThrow(android.provider.CallLog.Calls.TYPE)
            while (cursor.moveToNext()) {
                val number = cursor.getString(numIdx).orEmpty()
                val date = cursor.getLong(dateIdx)
                val type = cursor.getInt(typeIdx)
                val who = number
                if (who.isNotBlank() && date > 0) calls += Triple(date, type, who)
            }
        }
    }
    if (calls.isEmpty()) return emptyMap()
    // Contact display names by number (the call log's cached_name column is
    // rejected by this provider build, which silently emptied the labels).
    val contactNames = mutableMapOf<String, String>()
    for (number in calls.map { it.third }.distinct()) {
        runCatching {
            val uri = android.provider.ContactsContract.PhoneLookup.CONTENT_FILTER_URI
                .buildUpon().appendPath(android.net.Uri.encode(number)).build()
            context.contentResolver.query(
                uri,
                arrayOf(android.provider.ContactsContract.PhoneLookup.DISPLAY_NAME),
                null, null, null,
            )?.use { c ->
                if (c.moveToFirst()) {
                    val n = c.getString(0).orEmpty()
                    if (n.isNotBlank()) contactNames[number] = n
                }
            }
        }
    }
    val result = mutableMapOf<String, String>()
    for (item in items) {
        val best = calls.minByOrNull { kotlin.math.abs(it.first - item.dateAddedMs) } ?: continue
        if (kotlin.math.abs(best.first - item.dateAddedMs) > 180_000L) continue
        val kind = when (best.second) {
            android.provider.CallLog.Calls.INCOMING_TYPE -> "Incoming"
            android.provider.CallLog.Calls.OUTGOING_TYPE -> "Outgoing"
            android.provider.CallLog.Calls.MISSED_TYPE -> "Missed"
            else -> "Call"
        }
        val who2 = contactNames[best.third] ?: best.third
        result[item.uriString] = "$kind · $who2"
    }
    return result
}

private fun importRecording(context: Context, item: ImportItem): VoiceNote? = runCatching {
    val dir = NoteStore.dir(context)
    val ext = item.name.substringAfterLast('.', "m4a").lowercase().take(5).ifBlank { "m4a" }
    val audioName = "import_${item.dateAddedMs}.$ext"
    val target = java.io.File(dir, audioName)
    context.contentResolver.openInputStream(Uri.parse(item.uriString))?.use { input ->
        target.outputStream().use { output -> input.copyTo(output) }
    } ?: return null
    if (!target.exists() || target.length() == 0L) {
        target.delete()
        return null
    }
    val stamp = SimpleDateFormat("MMM d, yyyy · HH:mm", Locale.getDefault())
        .format(Date(item.dateAddedMs))
    val title = listOf(item.callLabel, item.reasonTag, stamp)
        .filter { it.isNotBlank() }
        .joinToString(" · ")
    NoteStore.importedNote(
        sourceUri = item.uriString,
        audioName = audioName,
        durationMs = item.durationMs,
        title = title,
    )
}.getOrNull()

@Composable
private fun RecordScreen(recorder: Recorder, autoStart: Boolean, onSaved: (VoiceNote) -> Unit) {
    val context = LocalContext.current
    val state by recorder.state.collectAsState()
    var started by remember { mutableStateOf(false) }
    var elapsed by remember { mutableLongStateOf(0L) }
    var amplitude by remember { mutableStateOf(0f) }
    val pulse by rememberInfiniteTransition(label = "micPulse").animateFloat(
        initialValue = 1f, targetValue = 1.07f,
        infiniteRepeatable(tween(700), RepeatMode.Reverse), label = "pulse",
    )

    var startedAtMs by remember { mutableLongStateOf(0L) }
    LaunchedEffect(state.recording) {
        if (state.recording) {
            while (true) {
                // Local clock: recorder elapsedMs only advances on dictation
                // partials, so silence would freeze the on-screen timer.
                elapsed = if (startedAtMs > 0L) System.currentTimeMillis() - startedAtMs
                else recorder.state.value.elapsedMs
                amplitude = recorder.amplitude()
                delay(120)
            }
        }
    }

    fun beginRecording() {
        if (!state.recording) {
            val file = File(NoteStore.dir(context), "pending.m4a")
            startedAtMs = System.currentTimeMillis()
            recorder.start(file)
            started = true
        }
    }

    // Arrived via pull-down on the list: capture immediately, no extra tap.
    LaunchedEffect(Unit) {
        if (autoStart) beginRecording()
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(stringResource(R.string.record_title), style = MaterialTheme.typography.headlineSmall)
        Box(
            Modifier
                .size(150.dp)
                .scale(if (state.recording) pulse else 1f)
                .clip(CircleShape)
                .background(if (state.recording) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)
                .clickable { beginRecording() },
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Filled.Mic, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(64.dp))
        }
        Text(
            if (state.recording) formatDuration(elapsed) else stringResource(R.string.tap_to_record),
            style = MaterialTheme.typography.titleLarge,
        )
        if (state.recording) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                val level = (amplitude / 32767f).coerceIn(0f, 1f)
                for (i in 0 until 9) {
                    val h = (10f + level * 46f * kotlin.math.sin(i * 1.7f + elapsed / 180f).absoluteValue).dp
                    Box(Modifier.width(5.dp).height(h).clip(RoundedCornerShape(50)).background(MaterialTheme.colorScheme.primary))
                }
            }
            Text(stringResource(R.string.tap_to_stop), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (!state.dictationAvailable) {
                Text(stringResource(R.string.stt_unavailable), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Button(onClick = {
                val duration = recorder.stop()
                val transcript = recorder.liveTranscript()
                val pending = File(NoteStore.dir(context), "pending.m4a")
                val note = NoteStore.newNote(context, duration, transcript)
                pending.renameTo(note.audioFile(NoteStore.dir(context)))
                onSaved(note)
            }) {
                Text(stringResource(R.string.save))
            }
        }
        if (state.liveText.isNotBlank()) {
            Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text(stringResource(R.string.transcript), style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(6.dp))
                    Text(state.liveText, style = MaterialTheme.typography.bodyLarge)
                }
            }
        }
    }
}

@Composable
private fun DetailScreen(note: VoiceNote, onBack: () -> Unit, onOpenSettings: () -> Unit, onChanged: () -> Unit, onDelete: () -> Unit, onPrevious: (() -> Unit)? = null, onNext: (() -> Unit)? = null) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs = remember { context.getSharedPreferences("pkm_settings", Context.MODE_PRIVATE) }
    val apiKey = prefs.getString("gemini_key", "").orEmpty()
    var title by remember(note.id) { mutableStateOf(note.title) }
    var transcript by remember(note.id) { mutableStateOf(note.transcript) }
    var summary by remember(note.id) { mutableStateOf(note.summary) }
    var actions by remember(note.id) { mutableStateOf(note.actionItems) }
    var busy by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var confirmDeleteAudio by remember { mutableStateOf(false) }
    var audioGone by remember(note.id) { mutableStateOf(!note.hasAudioFile(NoteStore.dir(context))) }
    var showRename by remember { mutableStateOf(false) }
    var showKeyPrompt by remember { mutableStateOf(false) }
    var showNanoPrompt by remember { mutableStateOf(false) }
    var pendingMode by remember { mutableStateOf(SummarizeMode.AUTO) }

    fun doSummarize(effectiveMode: SummarizeMode) {
        busy = true
        scope.launch {
            val model = prefs.getString("gemini_model", GeminiAi.DEFAULT_MODEL) ?: GeminiAi.DEFAULT_MODEL
            val result = withContext(Dispatchers.IO) {
                SummaryEngine.summarize(context, transcript, effectiveMode, apiKey, model)
            }
            busy = false
            if (result != null) {
                summary = result.summary
                if (result.actionItems.isNotEmpty()) actions = result.actionItems
                note.summary = result.summary
                note.actionItems = actions
                note.summarySource = result.source
                onChanged()
            } else {
                Toast.makeText(context, R.string.summarize_failed, Toast.LENGTH_LONG).show()
            }
        }
    }

    var speaking by remember(note.id) { mutableStateOf<String?>(null) }
    val speaker = remember(note.id) { Speaker(context) { speaking = null } }
    DisposableEffect(note.id) { onDispose { speaker.shutdown() } }

    val player = remember(note.id) {
        ExoPlayer.Builder(context).build().apply {
            if (!audioGone) {
                setMediaItem(MediaItem.fromUri(note.audioFile(NoteStore.dir(context)).toUri()))
                prepare()
            }
        }
    }
    DisposableEffect(player) { onDispose { player.release() } }
    var playing by remember { mutableStateOf(false) }
    var position by remember { mutableLongStateOf(0L) }
    val duration = note.durationMs.coerceAtLeast(1L)
    LaunchedEffect(playing) {
        while (playing) {
            position = player.currentPosition
            if (!player.isPlaying && player.playbackState != androidx.media3.common.Player.STATE_BUFFERING) {
                playing = false
            }
            delay(250)
        }
    }

    val swipeThresholdPx = with(LocalDensity.current) { 120.dp.toPx() }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .pointerInput(note.id, onPrevious, onNext) {
                var total = 0f
                detectHorizontalDragGestures(
                    onHorizontalDrag = { change, amount -> total += amount; change.consume() },
                    onDragEnd = {
                        when {
                            total < -swipeThresholdPx -> onNext?.invoke()
                            total > swipeThresholdPx -> onPrevious?.invoke()
                        }
                        total = 0f
                    },
                    onDragCancel = { total = 0f },
                )
            }
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, contentDescription = null) }
            Text(title, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f), maxLines = 2, overflow = TextOverflow.Ellipsis)
            IconButton(onClick = { showRename = true }) { Icon(Icons.Filled.Edit, contentDescription = stringResource(R.string.rename)) }
        }
        Text(formatDateTime(note.createdAt), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (note.deletedAt > 0L) {
            Text(
                stringResource(R.string.trash_banner, formatDateTime(note.deletedAt)),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.error,
            )
        }

        if (audioGone) {
            Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
                Text(
                    stringResource(R.string.recording_deleted),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(16.dp),
                )
            }
        } else {
        Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = {
                    if (player.isPlaying) {
                        player.pause(); playing = false
                    } else {
                        player.play(); playing = true
                    }
                }) {
                    Icon(if (playing) Icons.Filled.Pause else Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(36.dp))
                }
                Slider(
                    value = position.toFloat().coerceIn(0f, duration.toFloat()),
                    onValueChange = { player.seekTo(it.toLong()); position = it.toLong() },
                    valueRange = 0f..duration.toFloat(),
                    modifier = Modifier.weight(1f),
                )
                Text(formatDuration(position), style = MaterialTheme.typography.labelMedium)
            }
        }
        }

        if (transcript.isBlank()) {
            Text(stringResource(R.string.no_transcript_yet), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(R.string.transcript), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                        if (note.transcriptSource.isNotBlank()) {
                            Text(
                                if (note.transcriptSource == "gemini") stringResource(R.string.source_note_transcribed_gemini)
                                else stringResource(R.string.source_note_transcribed_live),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        IconButton(onClick = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("transcript", transcript))
                            Toast.makeText(context, R.string.copied, Toast.LENGTH_SHORT).show()
                        }) {
                            Icon(Icons.Filled.ContentCopy, contentDescription = stringResource(R.string.copy_transcript), modifier = Modifier.size(18.dp))
                        }
                        IconButton(onClick = {
                            val send = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, title)
                                putExtra(Intent.EXTRA_TEXT, transcript)
                            }
                            context.startActivity(Intent.createChooser(send, null))
                        }) {
                            Icon(Icons.Filled.Share, contentDescription = stringResource(R.string.share), modifier = Modifier.size(18.dp))
                        }
                        IconButton(onClick = {
                            if (speaking == "transcript") speaker.stop()
                            else { speaking = "transcript"; speaker.speak(transcript) }
                        }) {
                            Icon(
                                if (speaking == "transcript") Icons.Filled.Stop else Icons.Filled.VolumeUp,
                                contentDescription = stringResource(if (speaking == "transcript") R.string.stop_listen else R.string.listen),
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                    SelectionContainer {
                        Text(transcript, style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        }

        if (!audioGone) {
        Button(
            enabled = !busy && transcript.isBlank(),
            onClick = {
                if (apiKey.isBlank()) {
                    showKeyPrompt = true
                    return@Button
                }
                busy = true
                scope.launch {
                    try {
                        val model = prefs.getString("gemini_model", GeminiAi.DEFAULT_MODEL) ?: GeminiAi.DEFAULT_MODEL
                        val result = withContext(Dispatchers.IO) { GeminiAi.transcribe(apiKey, model, note.audioFile(NoteStore.dir(context))) }
                        transcript = result.transcript
                        if (result.title.isNotBlank()) {
                            title = result.title
                            note.title = result.title
                        }
                        if (summary.isBlank() && result.summary.isNotBlank()) {
                            summary = result.summary
                            note.summary = result.summary
                            note.summarySource = "cloud"
                        }
                        if (actions.isEmpty() && result.actionItems.isNotEmpty()) {
                            actions = result.actionItems
                            note.actionItems = result.actionItems
                        }
                        note.transcript = transcript
                        note.transcriptSource = "gemini"
                        onChanged()
                    } catch (e: Exception) {
                        Toast.makeText(context, "${context.getString(R.string.transcribe_failed)}: ${e.message}", Toast.LENGTH_LONG).show()
                    }
                    busy = false
                }
            },
            modifier = Modifier.fillMaxWidth(),
        ) {
            if (busy) CircularProgressIndicator(Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(stringResource(if (busy) R.string.transcribing else R.string.transcribe))
        }
        if (apiKey.isBlank()) {
            Text(stringResource(R.string.need_gemini_key), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        }

        Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.summary), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    if (note.summarySource.isNotBlank()) {
                        Text(
                            when (note.summarySource) {
                                "nano" -> stringResource(R.string.source_note_summary_nano)
                                "cloud" -> stringResource(R.string.source_note_summary_cloud)
                                else -> stringResource(R.string.source_note_summary_simple)
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    if (summary.isNotBlank()) {
                        IconButton(onClick = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("summary", summary))
                            Toast.makeText(context, R.string.copied, Toast.LENGTH_SHORT).show()
                        }) {
                            Icon(Icons.Filled.ContentCopy, contentDescription = stringResource(R.string.copy_summary), modifier = Modifier.size(18.dp))
                        }
                        IconButton(onClick = {
                            val send = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, title)
                                putExtra(Intent.EXTRA_TEXT, summary)
                            }
                            context.startActivity(Intent.createChooser(send, null))
                        }) {
                            Icon(Icons.Filled.Share, contentDescription = stringResource(R.string.share), modifier = Modifier.size(18.dp))
                        }
                        IconButton(onClick = {
                            if (speaking == "summary") speaker.stop()
                            else { speaking = "summary"; speaker.speak(summary) }
                        }) {
                            Icon(
                                if (speaking == "summary") Icons.Filled.Stop else Icons.Filled.VolumeUp,
                                contentDescription = stringResource(R.string.listen_summary),
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
                if (summary.isBlank()) {
                    Text("—", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    Text(summary, style = MaterialTheme.typography.bodyLarge)
                }
                if (actions.isNotEmpty()) {
                    Text(stringResource(R.string.action_items), style = MaterialTheme.typography.titleSmall)
                    actions.forEach { item ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(item, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
                Button(
                    enabled = !busy && transcript.isNotBlank() && summary.isBlank(),
                    onClick = {
                        val mode = runCatching { SummarizeMode.valueOf(prefs.getString("summarize_mode", "AUTO") ?: "AUTO") }.getOrDefault(SummarizeMode.AUTO)
                        if (apiKey.isBlank() &&
                            (mode == SummarizeMode.AUTO || mode == SummarizeMode.CLOUD) &&
                            !prefs.getBoolean("nano_prompt_dismissed", false)
                        ) {
                            pendingMode = mode
                            showNanoPrompt = true
                        } else {
                            doSummarize(mode)
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    if (busy) CircularProgressIndicator(Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(if (busy) R.string.summarizing else R.string.summarize))
                }
            }
        }

        if (!audioGone && note.deletedAt == 0L) {
            FilledTonalButton(onClick = { confirmDeleteAudio = true }, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Filled.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.delete_recording))
            }
        }

        FilledTonalButton(onClick = { confirmDelete = true }, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Filled.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(stringResource(if (note.deletedAt > 0L) R.string.delete_forever else R.string.delete_note))
        }
        Spacer(Modifier.height(24.dp))
    }

    if (showRename) {
        var draft by remember { mutableStateOf(title) }
        AlertDialog(
            onDismissRequest = { showRename = false },
            title = { Text(stringResource(R.string.rename)) },
            text = {
                OutlinedTextField(value = draft, onValueChange = { draft = it }, label = { Text(stringResource(R.string.title_label)) })
            },
            confirmButton = {
                TextButton(onClick = {
                    title = draft
                    note.title = draft
                    showRename = false
                    onChanged()
                }) { Text(stringResource(R.string.save)) }
            },
            dismissButton = { TextButton(onClick = { showRename = false }) { Text(stringResource(android.R.string.cancel)) } },
        )
    }

    if (confirmDelete) {
        val isTrashed = note.deletedAt > 0L
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(stringResource(if (isTrashed) R.string.delete_forever else R.string.delete_note)) },
            text = { Text(stringResource(if (isTrashed) R.string.delete_forever_one_confirm else R.string.delete_confirm)) },
            confirmButton = {
                TextButton(onClick = { confirmDelete = false; onDelete() }) {
                    Text(stringResource(if (isTrashed) R.string.delete_forever else R.string.delete_note))
                }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(stringResource(android.R.string.cancel)) } },
        )
    }

    if (confirmDeleteAudio) {
        AlertDialog(
            onDismissRequest = { confirmDeleteAudio = false },
            title = { Text(stringResource(R.string.delete_recording)) },
            text = { Text(stringResource(R.string.delete_recording_confirm)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmDeleteAudio = false
                    scope.launch {
                        withContext(Dispatchers.IO) {
                            NoteStore.deleteAudioFile(context, note)
                            NoteStore.save(context, note)
                        }
                        audioGone = true
                        Toast.makeText(context, context.getString(R.string.audio_deleted_toast, 1), Toast.LENGTH_SHORT).show()
                        onChanged()
                    }
                }) { Text(stringResource(R.string.delete_recording)) }
            },
            dismissButton = { TextButton(onClick = { confirmDeleteAudio = false }) { Text(stringResource(android.R.string.cancel)) } },
        )
    }

    if (showNanoPrompt) {
        AlertDialog(
            onDismissRequest = {
                showNanoPrompt = false
                prefs.edit().putBoolean("nano_prompt_dismissed", true).apply()
            },
            title = { Text(stringResource(R.string.nano_prompt_title)) },
            text = { Text(stringResource(R.string.nano_prompt_text)) },
            confirmButton = {
                TextButton(onClick = {
                    showNanoPrompt = false
                    prefs.edit()
                        .putString("summarize_mode", "NANO")
                        .putBoolean("nano_prompt_dismissed", true)
                        .apply()
                    doSummarize(SummarizeMode.NANO)
                }) { Text(stringResource(R.string.nano_prompt_switch)) }
            },
            dismissButton = {
                TextButton(onClick = {
                    showNanoPrompt = false
                    prefs.edit().putBoolean("nano_prompt_dismissed", true).apply()
                    doSummarize(pendingMode)
                }) { Text(stringResource(R.string.nano_prompt_keep)) }
            },
        )
    }

    if (showKeyPrompt) {
        AlertDialog(
            onDismissRequest = { showKeyPrompt = false },
            title = { Text(stringResource(R.string.gemini_key_title)) },
            text = { Text(stringResource(R.string.need_gemini_key)) },
            confirmButton = {
                TextButton(onClick = {
                    showKeyPrompt = false
                    onOpenSettings()
                }) { Text(stringResource(R.string.settings_title)) }
            },
            dismissButton = { TextButton(onClick = { showKeyPrompt = false }) { Text(stringResource(android.R.string.cancel)) } },
        )
    }
}

/**
 * A call recording's own detail screen: same features as a note's detail
 * (play, transcribe, summarize, listen, copy/share) but backed by the
 * MediaStore recording itself, with results kept in a CallNote sidecar.
 * Calls stay separate from notes — nothing is imported or copied into notes.
 */
@Composable
private fun CallDetailScreen(item: ImportItem, onBack: () -> Unit, onOpenSettings: () -> Unit, onPrevious: (() -> Unit)? = null, onNext: (() -> Unit)? = null) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs = remember { context.getSharedPreferences("pkm_settings", Context.MODE_PRIVATE) }
    val apiKey = prefs.getString("gemini_key", "").orEmpty()
    val stored = remember(item.uriString) { CallNoteStore.load(context, item.uriString) }
    var title by remember(item.uriString) {
        mutableStateOf(stored?.title?.takeIf { it.isNotBlank() } ?: derivedCallTitle(item))
    }
    var transcript by remember(item.uriString) { mutableStateOf(stored?.transcript.orEmpty()) }
    var summary by remember(item.uriString) { mutableStateOf(stored?.summary.orEmpty()) }
    var actions by remember(item.uriString) { mutableStateOf(stored?.actionItems.orEmpty()) }
    var transcriptSource by remember(item.uriString) { mutableStateOf(stored?.transcriptSource.orEmpty()) }
    var summarySource by remember(item.uriString) { mutableStateOf(stored?.summarySource.orEmpty()) }
    var busy by remember { mutableStateOf(false) }
    var showRename by remember { mutableStateOf(false) }
    var showKeyPrompt by remember { mutableStateOf(false) }
    var showNanoPrompt by remember { mutableStateOf(false) }
    var pendingMode by remember { mutableStateOf(SummarizeMode.AUTO) }
    var confirmDeleteRecording by remember { mutableStateOf(false) }
    var confirmRemove by remember { mutableStateOf(false) }

    fun persist() {
        CallNoteStore.save(
            context, item.uriString,
            CallNote(
                title = title, transcript = transcript, summary = summary,
                actionItems = actions, transcriptSource = transcriptSource,
                summarySource = summarySource, hidden = false,
            ),
        )
    }

    fun doSummarize(effectiveMode: SummarizeMode) {
        busy = true
        scope.launch {
            val model = prefs.getString("gemini_model", GeminiAi.DEFAULT_MODEL) ?: GeminiAi.DEFAULT_MODEL
            val result = withContext(Dispatchers.IO) {
                SummaryEngine.summarize(context, transcript, effectiveMode, apiKey, model)
            }
            busy = false
            if (result != null) {
                summary = result.summary
                if (result.actionItems.isNotEmpty()) actions = result.actionItems
                summarySource = result.source
                persist()
            } else {
                Toast.makeText(context, R.string.summarize_failed, Toast.LENGTH_LONG).show()
            }
        }
    }

    var speaking by remember(item.uriString) { mutableStateOf<String?>(null) }
    val speaker = remember(item.uriString) { Speaker(context) { speaking = null } }
    DisposableEffect(item.uriString) { onDispose { speaker.shutdown() } }

    val player = remember(item.uriString) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(Uri.parse(item.uriString)))
            prepare()
        }
    }
    DisposableEffect(player) { onDispose { player.release() } }
    var playing by remember { mutableStateOf(false) }
    var position by remember { mutableLongStateOf(0L) }
    val duration = item.durationMs.coerceAtLeast(1L)
    LaunchedEffect(playing) {
        while (playing) {
            position = player.currentPosition
            if (!player.isPlaying && player.playbackState != androidx.media3.common.Player.STATE_BUFFERING) {
                playing = false
            }
            delay(250)
        }
    }

    val deleteLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult(),
    ) { result ->
        if (result.resultCode == android.app.Activity.RESULT_OK) {
            CallNoteStore.delete(context, item.uriString)
            Toast.makeText(context, R.string.calls_recording_deleted, Toast.LENGTH_SHORT).show()
            onBack()
        }
    }
    fun deleteRecording() {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
            runCatching {
                val sender = MediaStore.createDeleteRequest(
                    context.contentResolver, listOf(Uri.parse(item.uriString)),
                )
                deleteLauncher.launch(
                    androidx.activity.result.IntentSenderRequest.Builder(sender).build(),
                )
            }.onFailure {
                Toast.makeText(context, R.string.calls_delete_failed, Toast.LENGTH_LONG).show()
            }
        } else {
            CallNoteStore.save(
                context, item.uriString,
                CallNote(title = title, transcript = transcript, summary = summary,
                    actionItems = actions, transcriptSource = transcriptSource,
                    summarySource = summarySource, hidden = true),
            )
            onBack()
        }
    }

    val swipeThresholdPx = with(LocalDensity.current) { 120.dp.toPx() }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .pointerInput(item.uriString, onPrevious, onNext) {
                var total = 0f
                detectHorizontalDragGestures(
                    onHorizontalDrag = { change, amount -> total += amount; change.consume() },
                    onDragEnd = {
                        when {
                            total < -swipeThresholdPx -> onNext?.invoke()
                            total > swipeThresholdPx -> onPrevious?.invoke()
                        }
                        total = 0f
                    },
                    onDragCancel = { total = 0f },
                )
            }
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, contentDescription = null) }
            Text(title, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f), maxLines = 2, overflow = TextOverflow.Ellipsis)
            IconButton(onClick = { showRename = true }) { Icon(Icons.Filled.Edit, contentDescription = stringResource(R.string.rename)) }
        }
        Text(
            "${formatDateTime(item.dateAddedMs)} · ${formatDuration(item.durationMs)}" +
                formatSize(item.sizeBytes).let { if (it.isNotEmpty()) " · $it" else "" } +
                item.callLabel.let { if (it.isNotEmpty()) " · $it" else "" } +
                item.reasonTag.let { if (it.isNotEmpty()) " · $it" else "" },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = {
                    if (player.isPlaying) {
                        player.pause(); playing = false
                    } else {
                        player.play(); playing = true
                    }
                }) {
                    Icon(if (playing) Icons.Filled.Pause else Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(36.dp))
                }
                Slider(
                    value = position.toFloat().coerceIn(0f, duration.toFloat()),
                    onValueChange = { player.seekTo(it.toLong()); position = it.toLong() },
                    valueRange = 0f..duration.toFloat(),
                    modifier = Modifier.weight(1f),
                )
                Text(formatDuration(position), style = MaterialTheme.typography.labelMedium)
            }
        }

        if (transcript.isBlank()) {
            Text(stringResource(R.string.no_transcript_yet), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(R.string.transcript), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                        if (transcriptSource.isNotBlank()) {
                            Text(
                                if (transcriptSource == "gemini") stringResource(R.string.source_note_transcribed_gemini)
                                else stringResource(R.string.source_note_transcribed_live),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        IconButton(onClick = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("transcript", transcript))
                            Toast.makeText(context, R.string.copied, Toast.LENGTH_SHORT).show()
                        }) {
                            Icon(Icons.Filled.ContentCopy, contentDescription = stringResource(R.string.copy_transcript), modifier = Modifier.size(18.dp))
                        }
                        IconButton(onClick = {
                            val send = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, title)
                                putExtra(Intent.EXTRA_TEXT, transcript)
                            }
                            context.startActivity(Intent.createChooser(send, null))
                        }) {
                            Icon(Icons.Filled.Share, contentDescription = stringResource(R.string.share), modifier = Modifier.size(18.dp))
                        }
                        IconButton(onClick = {
                            if (speaking == "transcript") speaker.stop()
                            else { speaking = "transcript"; speaker.speak(transcript) }
                        }) {
                            Icon(
                                if (speaking == "transcript") Icons.Filled.Stop else Icons.Filled.VolumeUp,
                                contentDescription = stringResource(if (speaking == "transcript") R.string.stop_listen else R.string.listen),
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                    SelectionContainer {
                        Text(transcript, style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        }

        Button(
            enabled = !busy && transcript.isBlank(),
            onClick = {
                if (apiKey.isBlank()) {
                    showKeyPrompt = true
                    return@Button
                }
                busy = true
                scope.launch {
                    try {
                        val model = prefs.getString("gemini_model", GeminiAi.DEFAULT_MODEL) ?: GeminiAi.DEFAULT_MODEL
                        val result = withContext(Dispatchers.IO) {
                            val ext = item.name.substringAfterLast('.', "ogg").lowercase().take(5).ifBlank { "ogg" }
                            val tmp = java.io.File(context.cacheDir, "call-transcribe.${ext}")
                            context.contentResolver.openInputStream(Uri.parse(item.uriString))?.use { input ->
                                tmp.outputStream().use { output -> input.copyTo(output) }
                            } ?: throw java.io.IOException("Could not read recording")
                            try {
                                GeminiAi.transcribe(apiKey, model, tmp)
                            } finally {
                                tmp.delete()
                            }
                        }
                        transcript = result.transcript
                        transcriptSource = "gemini"
                        if (result.title.isNotBlank()) title = result.title
                        if (summary.isBlank() && result.summary.isNotBlank()) {
                            summary = result.summary
                            summarySource = "cloud"
                        }
                        if (actions.isEmpty() && result.actionItems.isNotEmpty()) {
                            actions = result.actionItems
                        }
                        persist()
                    } catch (e: Exception) {
                        Toast.makeText(context, "${context.getString(R.string.transcribe_failed)}: ${e.message}", Toast.LENGTH_LONG).show()
                    }
                    busy = false
                }
            },
            modifier = Modifier.fillMaxWidth(),
        ) {
            if (busy) CircularProgressIndicator(Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(stringResource(if (busy) R.string.transcribing else R.string.transcribe))
        }
        if (apiKey.isBlank()) {
            Text(stringResource(R.string.need_gemini_key), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.summary), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    if (summarySource.isNotBlank()) {
                        Text(
                            when (summarySource) {
                                "nano" -> stringResource(R.string.source_note_summary_nano)
                                "cloud" -> stringResource(R.string.source_note_summary_cloud)
                                else -> stringResource(R.string.source_note_summary_simple)
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    if (summary.isNotBlank()) {
                        IconButton(onClick = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("summary", summary))
                            Toast.makeText(context, R.string.copied, Toast.LENGTH_SHORT).show()
                        }) {
                            Icon(Icons.Filled.ContentCopy, contentDescription = stringResource(R.string.copy_summary), modifier = Modifier.size(18.dp))
                        }
                        IconButton(onClick = {
                            val send = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, title)
                                putExtra(Intent.EXTRA_TEXT, summary)
                            }
                            context.startActivity(Intent.createChooser(send, null))
                        }) {
                            Icon(Icons.Filled.Share, contentDescription = stringResource(R.string.share), modifier = Modifier.size(18.dp))
                        }
                        IconButton(onClick = {
                            if (speaking == "summary") speaker.stop()
                            else { speaking = "summary"; speaker.speak(summary) }
                        }) {
                            Icon(
                                if (speaking == "summary") Icons.Filled.Stop else Icons.Filled.VolumeUp,
                                contentDescription = stringResource(R.string.listen_summary),
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
                if (summary.isBlank()) {
                    Text("—", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    Text(summary, style = MaterialTheme.typography.bodyLarge)
                }
                if (actions.isNotEmpty()) {
                    Text(stringResource(R.string.action_items), style = MaterialTheme.typography.titleSmall)
                    actions.forEach { actionItem ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(actionItem, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
                Button(
                    enabled = !busy && transcript.isNotBlank() && summary.isBlank(),
                    onClick = {
                        val mode = runCatching { SummarizeMode.valueOf(prefs.getString("summarize_mode", "AUTO") ?: "AUTO") }.getOrDefault(SummarizeMode.AUTO)
                        if (apiKey.isBlank() &&
                            (mode == SummarizeMode.AUTO || mode == SummarizeMode.CLOUD) &&
                            !prefs.getBoolean("nano_prompt_dismissed", false)
                        ) {
                            pendingMode = mode
                            showNanoPrompt = true
                        } else {
                            doSummarize(mode)
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    if (busy) CircularProgressIndicator(Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(if (busy) R.string.summarizing else R.string.summarize))
                }
            }
        }

        FilledTonalButton(onClick = { confirmDeleteRecording = true }, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Filled.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.delete_recording))
        }
        FilledTonalButton(onClick = { confirmRemove = true }, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Filled.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.calls_remove_from_list))
        }
        Spacer(Modifier.height(24.dp))
    }

    if (showRename) {
        var draft by remember { mutableStateOf(title) }
        AlertDialog(
            onDismissRequest = { showRename = false },
            title = { Text(stringResource(R.string.rename)) },
            text = {
                OutlinedTextField(value = draft, onValueChange = { draft = it }, label = { Text(stringResource(R.string.title_label)) })
            },
            confirmButton = {
                TextButton(onClick = {
                    title = draft
                    showRename = false
                    persist()
                }) { Text(stringResource(R.string.save)) }
            },
            dismissButton = { TextButton(onClick = { showRename = false }) { Text(stringResource(android.R.string.cancel)) } },
        )
    }

    if (confirmDeleteRecording) {
        AlertDialog(
            onDismissRequest = { confirmDeleteRecording = false },
            title = { Text(stringResource(R.string.delete_recording)) },
            text = { Text(stringResource(R.string.calls_delete_confirm)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmDeleteRecording = false
                    deleteRecording()
                }) { Text(stringResource(R.string.delete_recording)) }
            },
            dismissButton = { TextButton(onClick = { confirmDeleteRecording = false }) { Text(stringResource(android.R.string.cancel)) } },
        )
    }

    if (confirmRemove) {
        AlertDialog(
            onDismissRequest = { confirmRemove = false },
            title = { Text(stringResource(R.string.calls_remove_from_list)) },
            text = { Text(stringResource(R.string.calls_remove_confirm)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmRemove = false
                    CallNoteStore.save(
                        context, item.uriString,
                        CallNote(
                            title = title, transcript = transcript, summary = summary,
                            actionItems = actions, transcriptSource = transcriptSource,
                            summarySource = summarySource, hidden = true,
                        ),
                    )
                    onBack()
                }) { Text(stringResource(R.string.calls_remove_from_list)) }
            },
            dismissButton = { TextButton(onClick = { confirmRemove = false }) { Text(stringResource(android.R.string.cancel)) } },
        )
    }

    if (showNanoPrompt) {
        AlertDialog(
            onDismissRequest = {
                showNanoPrompt = false
                prefs.edit().putBoolean("nano_prompt_dismissed", true).apply()
            },
            title = { Text(stringResource(R.string.nano_prompt_title)) },
            text = { Text(stringResource(R.string.nano_prompt_text)) },
            confirmButton = {
                TextButton(onClick = {
                    showNanoPrompt = false
                    prefs.edit()
                        .putString("summarize_mode", "NANO")
                        .putBoolean("nano_prompt_dismissed", true)
                        .apply()
                    doSummarize(SummarizeMode.NANO)
                }) { Text(stringResource(R.string.nano_prompt_switch)) }
            },
            dismissButton = {
                TextButton(onClick = {
                    showNanoPrompt = false
                    prefs.edit().putBoolean("nano_prompt_dismissed", true).apply()
                    doSummarize(pendingMode)
                }) { Text(stringResource(R.string.nano_prompt_keep)) }
            },
        )
    }

    if (showKeyPrompt) {
        AlertDialog(
            onDismissRequest = { showKeyPrompt = false },
            title = { Text(stringResource(R.string.gemini_key_title)) },
            text = { Text(stringResource(R.string.need_gemini_key)) },
            confirmButton = {
                TextButton(onClick = {
                    showKeyPrompt = false
                    onOpenSettings()
                }) { Text(stringResource(R.string.settings_title)) }
            },
            dismissButton = { TextButton(onClick = { showKeyPrompt = false }) { Text(stringResource(android.R.string.cancel)) } },
        )
    }
}

private fun derivedCallTitle(item: ImportItem): String {
    val stamp = SimpleDateFormat("MMM d, yyyy · HH:mm", Locale.getDefault())
        .format(Date(item.dateAddedMs))
    return listOf(item.callLabel, item.reasonTag, stamp)
        .filter { it.isNotBlank() }
        .joinToString(" · ")
}


@Composable
private fun SettingsScreen(
    notes: List<VoiceNote>,
    seasonalOn: Boolean,
    onSeasonalChange: (Boolean) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs = remember { context.getSharedPreferences("pkm_settings", Context.MODE_PRIVATE) }
    var keyDraft by remember { mutableStateOf(prefs.getString("gemini_key", "").orEmpty()) }
    var modelDraft by remember { mutableStateOf(prefs.getString("gemini_model", GeminiAi.DEFAULT_MODEL) ?: GeminiAi.DEFAULT_MODEL) }
    var detecting by remember { mutableStateOf(false) }
    var detectedModel by remember { mutableStateOf<String?>(null) }
    var modelMenuOpen by remember { mutableStateOf(false) }
    val modelOptions = listOfNotNull(
        detectedModel,
        GeminiAi.DEFAULT_MODEL,
        "gemini-2.5-flash-lite",
        "gemini-2.0-flash-lite",
        "gemini-2.0-flash",
        "gemini-1.5-flash",
    ).distinct()
    var mode by remember { mutableStateOf(runCatching { SummarizeMode.valueOf(prefs.getString("summarize_mode", "AUTO") ?: "AUTO") }.getOrDefault(SummarizeMode.AUTO)) }
    var nanoStatus by remember { mutableStateOf<NanoStatus?>(null) }
    var checking by remember { mutableStateOf(false) }
    var downloading by remember { mutableStateOf(false) }
    var updateInfo by remember { mutableStateOf<UpdateCheck.Info?>(null) }
    var showUpdate by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        nanoStatus = withContext(Dispatchers.IO) { runCatching { NanoSummarizer.status(context) }.getOrDefault(NanoStatus.UNAVAILABLE) }
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text(stringResource(R.string.settings_title), style = MaterialTheme.typography.headlineSmall)

        Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(stringResource(R.string.gemini_key_title), style = MaterialTheme.typography.titleMedium)
                Text(stringResource(R.string.gemini_key_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                TextButton(onClick = { openUrl(context, "https://aistudio.google.com/apikey") }) {
                    Text(stringResource(R.string.get_gemini_key_link))
                }
                OutlinedTextField(
                    value = keyDraft,
                    onValueChange = { keyDraft = it },
                    label = { Text(stringResource(R.string.gemini_key_label)) },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                androidx.compose.material3.ExposedDropdownMenuBox(
                    expanded = modelMenuOpen,
                    onExpandedChange = { modelMenuOpen = it },
                ) {
                    OutlinedTextField(
                        value = modelDraft,
                        onValueChange = { modelDraft = it },
                        label = { Text(stringResource(R.string.gemini_model_label)) },
                        trailingIcon = {
                            androidx.compose.material3.ExposedDropdownMenuDefaults.TrailingIcon(expanded = modelMenuOpen)
                        },
                        singleLine = true,
                        modifier = Modifier.menuAnchor().fillMaxWidth(),
                    )
                    ExposedDropdownMenu(
                        expanded = modelMenuOpen,
                        onDismissRequest = { modelMenuOpen = false },
                    ) {
                        modelOptions.forEach { option ->
                            androidx.compose.material3.DropdownMenuItem(
                                text = { Text(option) },
                                onClick = {
                                    modelDraft = option
                                    modelMenuOpen = false
                                },
                            )
                        }
                    }
                }
                Text(stringResource(R.string.gemini_model_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                OutlinedButton(
                    enabled = !detecting,
                    onClick = {
                        val key = keyDraft.trim().ifBlank { prefs.getString("gemini_key", "").orEmpty() }
                        if (key.isBlank()) {
                            Toast.makeText(context, R.string.need_gemini_key, Toast.LENGTH_LONG).show()
                            return@OutlinedButton
                        }
                        detecting = true
                        scope.launch {
                            val found = runCatching { GeminiAi.detectLatestFlashModel(key) }.getOrNull()
                            detecting = false
                            if (!found.isNullOrBlank()) {
                                detectedModel = found
                                modelDraft = found
                                prefs.edit().putString("gemini_model", found).apply()
                                Toast.makeText(context, context.getString(R.string.detect_model_done, found), Toast.LENGTH_SHORT).show()
                            } else {
                                Toast.makeText(context, R.string.detect_model_failed, Toast.LENGTH_LONG).show()
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    if (detecting) CircularProgressIndicator(Modifier.size(16.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.detect_model))
                }
                Button(onClick = {
                    val model = modelDraft.trim().ifBlank { GeminiAi.DEFAULT_MODEL }
                    modelDraft = model
                    prefs.edit()
                        .putString("gemini_key", keyDraft.trim())
                        .putString("gemini_model", model)
                        .apply()
                    Toast.makeText(context, R.string.saved, Toast.LENGTH_SHORT).show()
                }) { Text(stringResource(R.string.save)) }
            }
        }

        Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(stringResource(R.string.summarize_mode_title), style = MaterialTheme.typography.titleMedium)
                ModeRow(stringResource(R.string.mode_auto), mode == SummarizeMode.AUTO) {
                    mode = SummarizeMode.AUTO; prefs.edit().putString("summarize_mode", "AUTO").apply()
                }
                ModeRow(stringResource(R.string.mode_nano), mode == SummarizeMode.NANO) {
                    mode = SummarizeMode.NANO; prefs.edit().putString("summarize_mode", "NANO").apply()
                }
                ModeRow(stringResource(R.string.mode_cloud), mode == SummarizeMode.CLOUD) {
                    mode = SummarizeMode.CLOUD; prefs.edit().putString("summarize_mode", "CLOUD").apply()
                }
                ModeRow(stringResource(R.string.mode_simple), mode == SummarizeMode.SIMPLE) {
                    mode = SummarizeMode.SIMPLE; prefs.edit().putString("summarize_mode", "SIMPLE").apply()
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    when (nanoStatus) {
                        NanoStatus.AVAILABLE -> stringResource(R.string.nano_status_available)
                        NanoStatus.DOWNLOADABLE -> stringResource(R.string.nano_status_downloadable)
                        NanoStatus.DOWNLOADING -> stringResource(R.string.nano_status_checking)
                        NanoStatus.UNAVAILABLE -> stringResource(R.string.nano_status_unavailable)
                        null -> stringResource(R.string.nano_status_checking)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        var exporting by remember { mutableStateOf(false) }
        Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(stringResource(R.string.export_title), style = MaterialTheme.typography.titleMedium)
                OutlinedButton(
                    enabled = !exporting && notes.isNotEmpty(),
                    onClick = {
                        exporting = true
                        scope.launch {
                            val file = withContext(Dispatchers.IO) {
                                runCatching { com.walkerware.walkerpkm.data.Exporter.exportJex(context, notes) }.getOrNull()
                            }
                            exporting = false
                            if (file != null) {
                                shareFile(context, file, "application/octet-stream")
                            } else {
                                Toast.makeText(context, R.string.export_failed, Toast.LENGTH_LONG).show()
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(stringResource(R.string.export_joplin)) }
                OutlinedButton(
                    enabled = !exporting && notes.isNotEmpty(),
                    onClick = {
                        exporting = true
                        scope.launch {
                            val file = withContext(Dispatchers.IO) {
                                runCatching { com.walkerware.walkerpkm.data.Exporter.exportMarkdownZip(context, notes) }.getOrNull()
                            }
                            exporting = false
                            if (file != null) {
                                shareFile(context, file, "application/zip")
                            } else {
                                Toast.makeText(context, R.string.export_failed, Toast.LENGTH_LONG).show()
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(stringResource(R.string.export_markdown)) }
                if (exporting) {
                    CircularProgressIndicator(Modifier.align(Alignment.CenterHorizontally))
                }
            }
        }

        OutlinedButton(
            onClick = {
                when {
                    !SuiteGrants.isInstalled(context) ->
                        Toast.makeText(context, "Install Shizuku first", Toast.LENGTH_LONG).show()
                    !SuiteGrants.isRunning() ->
                        Toast.makeText(context, "Shizuku server not running — open Shizuku to start it", Toast.LENGTH_LONG).show()
                    else -> {
                        val started = SuiteGrants.grantAll(context)
                        Toast.makeText(
                            context,
                            if (started) "Granting all Walker permissions…" else "Shizuku grant failed",
                            Toast.LENGTH_SHORT,
                        ).show()
                    }
                }
            },
            modifier = Modifier.fillMaxWidth(),
        ) { Text("Grant all permissions (suite)") }

        Surface(shape = RoundedCornerShape(28.dp), color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
            Row(
                Modifier.padding(20.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.seasonal_overlay), style = MaterialTheme.typography.titleMedium)
                    Text(
                        stringResource(R.string.seasonal_overlay_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(checked = seasonalOn, onCheckedChange = onSeasonalChange)
            }
        }

        AboutCard()

        OutlinedButton(
            onClick = {
                if (checking) return@OutlinedButton
                checking = true
                scope.launch {
                    val info = UpdateCheck.fetchLatest()
                    checking = false
                    if (info != null && UpdateCheck.isNewer(info.version)) {
                        updateInfo = info
                        showUpdate = true
                    } else if (info != null) {
                        Toast.makeText(context, R.string.update_latest, Toast.LENGTH_SHORT).show()
                    } else {
                        Toast.makeText(context, R.string.update_failed, Toast.LENGTH_LONG).show()
                    }
                }
            },
            enabled = !checking,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(stringResource(if (checking) R.string.update_checking else R.string.check_for_updates))
        }
        Spacer(Modifier.height(16.dp))
    }

    val info = updateInfo
    if (showUpdate && info != null) {
        AlertDialog(
            onDismissRequest = { showUpdate = false },
            title = { Text(stringResource(R.string.update_available) + " v" + info.version) },
            text = { Text(info.notes) },
            confirmButton = {
                TextButton(
                    enabled = !downloading,
                    onClick = {
                        downloading = true
                        scope.launch {
                            val apk = UpdateCheck.download(context, info.apkUrl)
                            downloading = false
                            if (apk != null) {
                                showUpdate = false
                                runCatching {
                                    if (!context.packageManager.canRequestPackageInstalls()) {
                                        context.startActivity(
                                            Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))
                                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        )
                                    } else {
                                        context.startActivity(UpdateCheck.installIntent(context, apk))
                                    }
                                }.onFailure {
                                    Toast.makeText(context, R.string.update_failed, Toast.LENGTH_LONG).show()
                                }
                            } else {
                                Toast.makeText(context, R.string.update_failed, Toast.LENGTH_LONG).show()
                            }
                        }
                    },
                ) { Text(stringResource(if (downloading) R.string.update_downloading else R.string.update_install)) }
            },
            dismissButton = { TextButton(enabled = !downloading, onClick = { showUpdate = false }) { Text(stringResource(android.R.string.cancel)) } },
        )
    }
}

@Composable
private fun ModeRow(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = onClick)
        Spacer(Modifier.width(8.dp))
        Text(label, style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun AboutCard() {
    val context = LocalContext.current
    val tagline = remember {
        val synonyms = listOf("awesome", "brilliant", "fantastic", "superb", "ace", "neat", "sweet", "stellar", "classy", "wonderful")
        "Walker PKM is really ${synonyms.random()}"
    }
    Surface(shape = RoundedCornerShape(28.dp), color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Walker PKM v${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.headlineSmall)
            Text("Personal Knowledge Manager — your second brain", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(tagline, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            androidx.compose.foundation.Image(
                painter = painterResource(R.drawable.avatar),
                contentDescription = null,
                contentScale = androidx.compose.ui.layout.ContentScale.Fit,
                modifier = Modifier.fillMaxWidth().height(220.dp).clip(RoundedCornerShape(20.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
            )
            Text(stringResource(R.string.developed_by_format, stringResource(R.string.app_developer_name)), style = MaterialTheme.typography.titleSmall)
            LinkRow("Walker Climate") { openUrl(context, "https://github.com/johnwalk61/walker-climate/releases") }
            LinkRow("Walker Capsule") { openUrl(context, "https://github.com/johnwalk61/walker-capsule/releases") }
            LinkRow("FrigDroid") { openUrl(context, "https://github.com/johnwalk61/frig-droid/releases") }
            LinkRow("Call Valet") { openUrl(context, "https://github.com/johnwalk61/call-valet/releases") }
        }
    }
}

@Composable
private fun LinkRow(label: String, onClick: () -> Unit) {
    Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.surfaceContainerHigh, modifier = Modifier.fillMaxWidth()) {
        Text(
            label,
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier.clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 12.dp),
        )
    }
}

private fun shareFile(context: Context, file: File, mime: String) {
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    val send = Intent(Intent.ACTION_SEND).apply {
        type = mime
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(send, context.getString(R.string.export_share_title)))
}

private fun openUrl(context: Context, url: String) {
    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
}

private fun formatDuration(ms: Long): String {
    val totalSec = (ms / 1000).toInt()
    val m = totalSec / 60
    val s = totalSec % 60
    return if (m > 0) "%d:%02d".format(m, s) else "%d:%02d".format(0, s)
}

private fun formatSize(bytes: Long): String = when {
    bytes <= 0L -> ""
    bytes < 1024 -> "$bytes B"
    bytes < 1024 * 1024 -> "%.0f KB".format(bytes / 1024.0)
    else -> "%.1f MB".format(bytes / (1024.0 * 1024.0))
}

private fun formatDate(millis: Long): String =
    SimpleDateFormat("EEE, MMM d · HH:mm", Locale.getDefault()).format(Date(millis))

private fun formatDateTime(millis: Long): String =
    SimpleDateFormat("EEE, MMM d, yyyy · HH:mm", Locale.getDefault()).format(Date(millis))
