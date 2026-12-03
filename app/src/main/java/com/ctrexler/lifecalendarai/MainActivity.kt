package com.ctrexler.lifecalendarai

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ctrexler.lifecalendarai.ui.theme.LifeCalendarAITheme
import com.ctrexler.lifecalendarai.updater.GitHubUpdater
import com.ctrexler.lifecalendarai.updater.ReleaseInfo
import com.ctrexler.lifecalendarai.updater.UpdateState
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.abs

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            LifeCalendarAITheme {
                LifeCalendarHomeScreen()
            }
        }
    }
}

private data class CategoryGroup(
    val id: String,
    val title: String,
    val accent: Color,
    val items: List<String>,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LifeCalendarHomeScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    var updateState by remember { mutableStateOf<UpdateState>(UpdateState.Idle) }
    var downloadedApk by remember { mutableStateOf<File?>(null) }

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

    val sampleCategories = remember {
        listOf(
            CategoryGroup("today", "Today & Focus", Color(0xFF6C63FF), listOf("Morning routine", "Deep work block", "Evening wind-down")),
            CategoryGroup("goals", "Life Milestones", Color(0xFF00BFA6), listOf("Health & Fitness", "Creative Projects", "Learning Queue")),
            CategoryGroup("ideas", "AI Suggestions", Color(0xFFFF7043), listOf("Weekly reflection", "Habit streak review", "Smart rescheduling")),
        )
    }
    val expanded = remember { mutableStateMapOf("today" to true, "goals" to true, "ideas" to false) }

    val scrollElevation by remember {
        derivedStateOf { if (listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 20) 6.dp else 0.dp }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "Life Calendar AI",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "v${BuildConfig.VERSION_NAME} (build ${BuildConfig.VERSION_CODE})",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                },
                actions = {
                    IconButton(onClick = { checkUpdates() }) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Check for updates")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
            )
        },
    ) { innerPadding ->
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item(key = "update_banner") {
                UpdateBanner(
                    state = updateState,
                    onInstallClick = { release -> downloadAndInstall(release) },
                    onGrantPermissionClick = {
                        GitHubUpdater.openInstallPermissionSettings(context)
                    },
                    onRetryInstall = {
                        val file = downloadedApk
                        if (file != null && GitHubUpdater.canInstallPackages(context)) {
                            GitHubUpdater.installApk(context, file)
                        }
                    },
                )
            }

            itemsIndexed(sampleCategories, key = { _, item -> item.id }) { index, group ->
                val isExpanded = expanded[group.id] ?: false
                val itemInfo = listState.layoutInfo.visibleItemsInfo.find { it.key == group.id }
                val centerOffset = if (itemInfo != null && listState.layoutInfo.viewportSize.height > 0) {
                    val viewportCenter = listState.layoutInfo.viewportSize.height / 2f
                    val itemCenter = itemInfo.offset + itemInfo.size / 2f
                    abs(viewportCenter - itemCenter) / viewportCenter
                } else {
                    0f
                }
                val scrollScale = (1f - centerOffset * 0.04f).coerceIn(0.95f, 1f)

                CategoryCard(
                    group = group,
                    isExpanded = isExpanded,
                    scrollScale = scrollScale,
                    onToggle = { expanded[group.id] = !isExpanded },
                )
            }
        }
    }
}

@Composable
private fun UpdateBanner(
    state: UpdateState,
    onInstallClick: (ReleaseInfo) -> Unit,
    onGrantPermissionClick: () -> Unit,
    onRetryInstall: () -> Unit,
) {
    AnimatedVisibility(
        visible = state !is UpdateState.Idle,
        enter = fadeIn() + expandVertically(),
        exit = fadeOut() + shrinkVertically(),
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier
                .fillMaxWidth()
                .animateContentSize(spring(stiffness = Spring.StiffnessMediumLow)),
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                when (state) {
                    UpdateState.Idle -> Unit
                    UpdateState.Checking -> {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(12.dp))
                            Text("Checking GitHub for updates...", style = MaterialTheme.typography.bodyMedium)
                        }
                    }

                    is UpdateState.UpToDate -> {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(10.dp))
                            Text("Up to date (v${state.currentVersion})", style = MaterialTheme.typography.bodyMedium)
                        }
                    }

                    is UpdateState.Available -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Update available: v${state.release.versionName}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                )
                                if (state.release.releaseNotes.isNotBlank()) {
                                    Text(
                                        text = state.release.releaseNotes.lines().first(),
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 2,
                                    )
                                }
                            }
                            Spacer(Modifier.width(12.dp))
                            Button(onClick = { onInstallClick(state.release) }) {
                                Icon(Icons.Rounded.SystemUpdate, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Update")
                            }
                        }
                    }

                    is UpdateState.Downloading -> {
                        Text("Downloading update... ${state.progressPercent}%", style = MaterialTheme.typography.bodyMedium)
                        Spacer(Modifier.height(8.dp))
                        LinearProgressIndicator(
                            progress = { state.progressPercent / 100f },
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp)),
                        )
                    }

                    UpdateState.NeedsInstallPermission -> {
                        Text(
                            "Allow 'Install unknown apps' for Life Calendar AI, then tap Install.",
                            style = MaterialTheme.typography.bodySmall,
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = onGrantPermissionClick) { Text("Open Settings") }
                            Button(onClick = onRetryInstall) { Text("Install") }
                        }
                    }

                    is UpdateState.Error -> {
                        Text(
                            text = "Update check: ${state.message}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CategoryCard(
    group: CategoryGroup,
    isExpanded: Boolean,
    scrollScale: Float,
    onToggle: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (isPressed) 0.97f else scrollScale,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "cardScale",
    )
    val arrowRotation by animateFloatAsState(
        targetValue = if (isExpanded) 180f else 0f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "arrowRotation",
    )

    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .animateContentSize(
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMediumLow,
                ),
            )
            .clickable(interactionSource = interactionSource, indication = null, onClick = onToggle),
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Box(
                    modifier = Modifier
                        .size(12.dp)
                        .clip(CircleShape)
                        .background(Brush.linearGradient(listOf(group.accent, group.accent.copy(alpha = 0.6f)))),
                )
                Spacer(Modifier.width(12.dp))
                Text(
                    text = group.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
                Icon(
                    imageVector = Icons.Rounded.ExpandMore,
                    contentDescription = null,
                    modifier = Modifier.rotate(arrowRotation),
                )
            }

            if (isExpanded) {
                Spacer(Modifier.height(12.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    group.items.forEach { item ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = item,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}
