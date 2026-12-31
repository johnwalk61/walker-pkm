package com.walkerware.walkerpkm

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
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
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledTonalButton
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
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
    data object Record : Screen
    data object Settings : Screen
    data class Detail(val noteId: String) : Screen
}

@Composable
private fun PkmRoot() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var screen by remember { mutableStateOf<Screen>(Screen.List) }
    var notes by remember { mutableStateOf<List<VoiceNote>>(emptyList()) }

    fun reload() {
        scope.launch {
            val loaded = withContext(Dispatchers.IO) { NoteStore.loadAll(context) }
            notes = loaded
        }
    }
    LaunchedEffect(Unit) { reload() }

    val recorder = remember { Recorder(context.applicationContext) }
    var ramp by remember { mutableLongStateOf(0L) }

    val micLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            screen = Screen.Record
        } else {
            Toast.makeText(context, R.string.mic_permission_needed, Toast.LENGTH_LONG).show()
        }
    }

    fun startRecording() {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
            screen = Screen.Record
        } else {
            micLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            Box(Modifier.weight(1f)) {
                when (val s = screen) {
                    Screen.List -> NoteList(notes = notes, onOpen = { screen = Screen.Detail(it.id) })
                    Screen.Record -> RecordScreen(recorder) { note ->
                        scope.launch {
                            withContext(Dispatchers.IO) { NoteStore.save(context, note) }
                            reload()
                            screen = Screen.Detail(note.id)
                        }
                    }
                    Screen.Settings -> SettingsScreen(notes)
                    is Screen.Detail -> {
                        val note = notes.firstOrNull { it.id == s.noteId }
                        if (note != null) {
                            DetailScreen(
                                note = note,
                                onBack = { screen = Screen.List },
                                onOpenSettings = { screen = Screen.Settings },
                                onChanged = {
                                    scope.launch {
                                        withContext(Dispatchers.IO) { NoteStore.save(context, note) }
                                        reload()
                                    }
                                },
                                onDelete = {
                                    scope.launch {
                                        withContext(Dispatchers.IO) { NoteStore.delete(context, note) }
                                        reload()
                                        screen = Screen.List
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
                recording = screen == Screen.Record,
                onList = { screen = Screen.List },
                onMic = {
                    if (screen == Screen.Record) {
                        // stop handled inside RecordScreen via its own button; mic press ignored there
                    } else {
                        startRecording()
                    }
                },
                onSettings = { screen = Screen.Settings },
            )
        }
    }
}

@Composable
private fun BottomBar(screen: Screen, recording: Boolean, onList: () -> Unit, onMic: () -> Unit, onSettings: () -> Unit) {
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

@Composable
private fun NoteList(notes: List<VoiceNote>, onOpen: (VoiceNote) -> Unit) {
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(com.walkerware.walkerpkm.data.NoteFilter.ALL) }
    var sort by remember { mutableStateOf(com.walkerware.walkerpkm.data.NoteSort.NEWEST) }
    val now = remember(query, filter, sort, notes) { System.currentTimeMillis() }
    val terms = remember(query) { com.walkerware.walkerpkm.data.NoteSearch.termsOf(query) }
    val hits = remember(notes, query, filter, sort, now) {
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
    val totalMs = remember(notes) { notes.sumOf { it.durationMs } }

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
            stringResource(R.string.notes_count_format, notes.size, formatDuration(totalMs)),
            style = MaterialTheme.typography.bodyMedium,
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
        }
        if (hits.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    stringResource(R.string.no_notes_yet),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
                        Surface(
                            shape = RoundedCornerShape(24.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier.fillMaxWidth().clickable { onOpen(note) },
                        ) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        formatDate(note.createdAt),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.weight(1f),
                                    )
                                    if (note.hasTranscript()) {
                                        Icon(Icons.Filled.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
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
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Text(
                                    formatDuration(note.durationMs),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
                item { Spacer(Modifier.height(8.dp)) }
            }
        }
    }
}

@Composable
private fun RecordScreen(recorder: Recorder, onSaved: (VoiceNote) -> Unit) {
    val context = LocalContext.current
    val state by recorder.state.collectAsState()
    var started by remember { mutableStateOf(false) }
    var elapsed by remember { mutableLongStateOf(0L) }
    var amplitude by remember { mutableStateOf(0f) }
    val pulse by rememberInfiniteTransition(label = "micPulse").animateFloat(
        initialValue = 1f, targetValue = 1.07f,
        infiniteRepeatable(tween(700), RepeatMode.Reverse), label = "pulse",
    )

    LaunchedEffect(state.recording) {
        if (state.recording) {
            while (true) {
                elapsed = recorder.state.value.elapsedMs
                amplitude = recorder.amplitude()
                delay(120)
            }
        }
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
                .clickable {
                    if (!state.recording) {
                        val file = File(NoteStore.dir(context), "pending.m4a")
                        recorder.start(file)
                        started = true
                    }
                },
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
private fun DetailScreen(note: VoiceNote, onBack: () -> Unit, onOpenSettings: () -> Unit, onChanged: () -> Unit, onDelete: () -> Unit) {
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
    var showRename by remember { mutableStateOf(false) }
    var showKeyPrompt by remember { mutableStateOf(false) }

    val player = remember(note.id) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(note.audioFile(NoteStore.dir(context)).toUri()))
            prepare()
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

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, contentDescription = null) }
            Text(title, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f), maxLines = 2, overflow = TextOverflow.Ellipsis)
            IconButton(onClick = { showRename = true }) { Icon(Icons.Filled.Edit, contentDescription = stringResource(R.string.rename)) }
        }
        Text(formatDateTime(note.createdAt), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)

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
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
                    }
                    SelectionContainer {
                        Text(transcript, style = MaterialTheme.typography.bodyLarge)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilledTonalButton(onClick = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("transcript", transcript))
                            Toast.makeText(context, R.string.copied, Toast.LENGTH_SHORT).show()
                        }) { Text(stringResource(R.string.copy_transcript)) }
                        FilledTonalButton(onClick = {
                            val send = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, title)
                                putExtra(Intent.EXTRA_TEXT, transcript)
                            }
                            context.startActivity(Intent.createChooser(send, null))
                        }) {
                            Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.share))
                        }
                    }
                }
            }
        }

        FilledTonalButton(
            enabled = !busy,
            onClick = {
                if (apiKey.isBlank()) {
                    showKeyPrompt = true
                    return@FilledTonalButton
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

        Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
                FilledTonalButton(
                    enabled = !busy && transcript.isNotBlank(),
                    onClick = {
                        busy = true
                        scope.launch {
                            val mode = runCatching { SummarizeMode.valueOf(prefs.getString("summarize_mode", "AUTO") ?: "AUTO") }.getOrDefault(SummarizeMode.AUTO)
                            val model = prefs.getString("gemini_model", GeminiAi.DEFAULT_MODEL) ?: GeminiAi.DEFAULT_MODEL
                            val result = withContext(Dispatchers.IO) {
                                SummaryEngine.summarize(context, transcript, mode, apiKey, model)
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
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    if (busy) CircularProgressIndicator(Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(if (busy) R.string.summarizing else R.string.summarize))
                }
            }
        }

        FilledTonalButton(onClick = { confirmDelete = true }, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Filled.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.delete_note))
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
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(stringResource(R.string.delete_note)) },
            text = { Text(stringResource(R.string.delete_confirm)) },
            confirmButton = {
                TextButton(onClick = { confirmDelete = false; onDelete() }) { Text(stringResource(R.string.delete_note)) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(stringResource(android.R.string.cancel)) } },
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

@Composable
private fun SettingsScreen(notes: List<VoiceNote>) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs = remember { context.getSharedPreferences("pkm_settings", Context.MODE_PRIVATE) }
    var keyDraft by remember { mutableStateOf(prefs.getString("gemini_key", "").orEmpty()) }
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
                OutlinedTextField(
                    value = keyDraft,
                    onValueChange = { keyDraft = it },
                    label = { Text(stringResource(R.string.gemini_key_label)) },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Button(onClick = {
                    prefs.edit().putString("gemini_key", keyDraft.trim()).apply()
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
        Column(Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Walker PKM v${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.headlineSmall)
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

private fun formatDate(millis: Long): String =
    SimpleDateFormat("EEE, MMM d", Locale.getDefault()).format(Date(millis))

private fun formatDateTime(millis: Long): String =
    SimpleDateFormat("EEE, MMM d, yyyy · HH:mm", Locale.getDefault()).format(Date(millis))
