package com.ctrexler.lifecalendarai

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ctrexler.lifecalendarai.data.TimelineRepository
import com.ctrexler.lifecalendarai.model.TimelineCategory
import com.ctrexler.lifecalendarai.model.TimelineEvent
import com.ctrexler.lifecalendarai.ui.components.CategoryStrip
import com.ctrexler.lifecalendarai.ui.components.TimelineCanvas
import com.ctrexler.lifecalendarai.ui.sheets.CategoryEditorSheet
import com.ctrexler.lifecalendarai.ui.sheets.EventEditorSheet
import com.ctrexler.lifecalendarai.ui.sheets.SettingsSheet
import com.ctrexler.lifecalendarai.ui.theme.LifeCalendarAITheme
import com.ctrexler.lifecalendarai.updater.GitHubUpdater
import com.ctrexler.lifecalendarai.updater.ReleaseInfo
import com.ctrexler.lifecalendarai.updater.UpdateState
import kotlinx.coroutines.launch
import java.io.File

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            LifeCalendarAITheme {
                LifeCalendarApp()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LifeCalendarApp() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val repository = remember { TimelineRepository(context) }

    var snapshot by remember { mutableStateOf(repository.load()) }
    var selectedCategoryId by remember { mutableStateOf<String?>(null) }

    var editingCategory by remember { mutableStateOf<TimelineCategory?>(null) }
    var newCategoryParentId by remember { mutableStateOf<String?>(null) }
    var showCategorySheet by remember { mutableStateOf(false) }

    var editingEvent by remember { mutableStateOf<TimelineEvent?>(null) }
    var showEventSheet by remember { mutableStateOf(false) }

    var showSettingsSheet by remember { mutableStateOf(false) }

    var updateState by remember { mutableStateOf<UpdateState>(UpdateState.Idle) }
    var downloadedApk by remember { mutableStateOf<File?>(null) }

    fun persist(newSnapshot: com.ctrexler.lifecalendarai.model.TimelineSnapshot) {
        snapshot = newSnapshot
        repository.save(newSnapshot)
    }

    fun checkUpdates() {
        scope.launch {
            updateState = UpdateState.Checking
            GitHubUpdater.checkForUpdate()
                .onSuccess { release ->
                    updateState = if (release != null) {
                        UpdateState.Available(release)
                    } else {
                        UpdateState.UpToDate(BuildConfig.VERSION_NAME)
                    }
                }
                .onFailure { err ->
                    updateState = UpdateState.Error(err.message ?: "Update check failed")
                }
        }
    }

    fun downloadAndInstall(release: ReleaseInfo) {
        scope.launch {
            updateState = UpdateState.Downloading(0)
            GitHubUpdater.downloadApk(context, release.apkDownloadUrl) { pct ->
                updateState = UpdateState.Downloading(pct)
            }.onSuccess { file ->
                downloadedApk = file
                if (GitHubUpdater.canInstallPackages(context)) {
                    GitHubUpdater.installApk(context, file)
                    updateState = UpdateState.Available(release)
                } else {
                    updateState = UpdateState.NeedsInstallPermission
                }
            }.onFailure { err ->
                updateState = UpdateState.Error(err.message ?: "Download failed")
            }
        }
    }

    LaunchedEffect(Unit) {
        checkUpdates()
    }

    val categoriesById = remember(snapshot.categories) {
        snapshot.categories.associateBy { it.id }
    }
    val eventCounts = remember(snapshot.events) {
        snapshot.events.groupingBy { it.categoryId }.eachCount()
    }
    val visibleEvents = remember(snapshot.events, snapshot.categories, categoriesById, selectedCategoryId) {
        if (selectedCategoryId != null) {
            val childIds = snapshot.categories
                .filter { it.parentId == selectedCategoryId }
                .map { it.id }
                .toSet()
            snapshot.events.filter { it.categoryId == selectedCategoryId || it.categoryId in childIds }
        } else {
            snapshot.events.filter { ev ->
                categoriesById[ev.categoryId]?.settings?.showInAllTimeline == true
            }
        }
    }

    val selectedCategory = selectedCategoryId?.let { categoriesById[it] }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = selectedCategory?.icon?.vector ?: Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = selectedCategory?.color ?: MaterialTheme.colorScheme.primary,
                        )
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "Life Calendar AI",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                            )
                            AnimatedContent(
                                targetState = selectedCategory?.name ?: "All Categories • Chronological",
                                transitionSpec = {
                                    fadeIn(tween(220)) togetherWith fadeOut(tween(180))
                                },
                                label = "subtitleAnim",
                            ) { subtitle ->
                                Text(
                                    text = subtitle,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = selectedCategory?.color ?: MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                },
                actions = {
                    IconButton(onClick = { showSettingsSheet = true }) {
                        Icon(Icons.Rounded.Settings, contentDescription = "Settings")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editingEvent = null
                    showEventSheet = true
                },
                containerColor = selectedCategory?.color ?: MaterialTheme.colorScheme.primary,
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Add Event")
            }
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            // Compact in-app update banner only when an update is ready or downloading
            AnimatedVisibility(
                visible = updateState is UpdateState.Available ||
                    updateState is UpdateState.Downloading ||
                    updateState is UpdateState.NeedsInstallPermission,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically(),
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                ) {
                    when (val st = updateState) {
                        is UpdateState.Available -> {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            ) {
                                Text(
                                    text = "Update v${st.release.versionName} available",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Button(onClick = { downloadAndInstall(st.release) }) {
                                    Icon(Icons.Rounded.SystemUpdate, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Update")
                                }
                            }
                        }

                        is UpdateState.Downloading -> {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text("Downloading update... ${st.progressPercent}%", style = MaterialTheme.typography.labelMedium)
                                LinearProgressIndicator(
                                    progress = { st.progressPercent / 100f },
                                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                                )
                            }
                        }

                        UpdateState.NeedsInstallPermission -> {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            ) {
                                Text("Allow unknown app installs", style = MaterialTheme.typography.labelMedium)
                                Button(onClick = { GitHubUpdater.openInstallPermissionSettings(context) }) {
                                    Text("Settings")
                                }
                            }
                        }

                        else -> Unit
                    }
                }
            }

            CategoryStrip(
                categories = snapshot.categories,
                selectedCategoryId = selectedCategoryId,
                eventCounts = eventCounts,
                onSelectCategory = { selectedCategoryId = it },
                onEditCategory = { cat ->
                    editingCategory = cat
                    newCategoryParentId = cat.parentId
                    showCategorySheet = true
                },
                onAddCategory = { parentId ->
                    editingCategory = null
                    newCategoryParentId = parentId
                    showCategorySheet = true
                },
            )

            AnimatedContent(
                targetState = selectedCategoryId,
                transitionSpec = {
                    fadeIn(tween(260)) togetherWith fadeOut(tween(200))
                },
                label = "timelineFilterTransition",
                modifier = Modifier.weight(1f),
            ) { activeCatId ->
                TimelineCanvas(
                    categoriesById = categoriesById,
                    events = visibleEvents,
                    selectedCategoryId = activeCatId,
                    birthDateEpochMillis = snapshot.userSettings.birthDateEpochMillis,
                    onEventClick = { ev ->
                        editingEvent = ev
                        showEventSheet = true
                    },
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }

    if (showCategorySheet) {
        val topLevelCategories = remember(snapshot.categories) {
            snapshot.categories.filter { it.parentId == null }
        }
        val hasChildren = editingCategory != null && snapshot.categories.any { it.parentId == editingCategory?.id }
        CategoryEditorSheet(
            initialCategory = editingCategory,
            topLevelCategories = topLevelCategories,
            initialParentId = newCategoryParentId,
            hasChildren = hasChildren,
            onDismiss = { showCategorySheet = false },
            onSave = { saved ->
                val exists = snapshot.categories.any { it.id == saved.id }
                val updatedCats = if (exists) {
                    snapshot.categories.map { if (it.id == saved.id) saved else it }
                } else {
                    snapshot.categories + saved
                }
                persist(snapshot.copy(categories = updatedCats))
                showCategorySheet = false
            },
            onDelete = { toDelete ->
                val remainingCats = snapshot.categories
                    .filterNot { it.id == toDelete.id }
                    .map { if (it.parentId == toDelete.id) it.copy(parentId = null) else it }
                val remainingEvents = snapshot.events.filterNot { it.categoryId == toDelete.id }
                if (selectedCategoryId == toDelete.id) selectedCategoryId = null
                persist(snapshot.copy(categories = remainingCats, events = remainingEvents))
                showCategorySheet = false
            },
        )
    }

    if (showEventSheet) {
        EventEditorSheet(
            initialEvent = editingEvent,
            categories = snapshot.categories,
            preselectedCategoryId = selectedCategoryId,
            onDismiss = { showEventSheet = false },
            onSave = { saved ->
                val exists = snapshot.events.any { it.id == saved.id }
                val updatedEvents = if (exists) {
                    snapshot.events.map { if (it.id == saved.id) saved else it }
                } else {
                    snapshot.events + saved
                }
                persist(snapshot.copy(events = updatedEvents))
                showEventSheet = false
            },
            onDelete = { toDelete ->
                persist(snapshot.copy(events = snapshot.events.filterNot { it.id == toDelete.id }))
                showEventSheet = false
            },
        )
    }

    if (showSettingsSheet) {
        SettingsSheet(
            birthDateEpochMillis = snapshot.userSettings.birthDateEpochMillis,
            updateState = updateState,
            onSetBirthDate = { birthMillis ->
                persist(snapshot.copy(userSettings = snapshot.userSettings.copy(birthDateEpochMillis = birthMillis)))
            },
            onExportJson = { repository.exportJson(snapshot) },
            onImportJson = { raw ->
                repository.importJson(raw).map { imported ->
                    selectedCategoryId = null
                    snapshot = imported
                    "Imported ${imported.categories.size} categories & ${imported.events.size} events."
                }
            },
            onCheckUpdates = { checkUpdates() },
            onInstallUpdate = { release -> downloadAndInstall(release) },
            onGrantInstallPermission = { GitHubUpdater.openInstallPermissionSettings(context) },
            onRetryInstall = {
                val file = downloadedApk
                if (file != null && GitHubUpdater.canInstallPackages(context)) {
                    GitHubUpdater.installApk(context, file)
                }
            },
            onResetSampleData = {
                selectedCategoryId = null
                persist(repository.resetToSample())
                showSettingsSheet = false
            },
            onDismiss = { showSettingsSheet = false },
        )
    }
}
