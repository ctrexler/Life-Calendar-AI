package com.ctrexler.lifecalendarai.ui.sheets

import android.app.DatePickerDialog
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cake
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ctrexler.lifecalendarai.BuildConfig
import com.ctrexler.lifecalendarai.updater.ReleaseInfo
import com.ctrexler.lifecalendarai.updater.UpdateState
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsSheet(
    birthDateEpochMillis: Long?,
    updateState: UpdateState,
    onSetBirthDate: (Long?) -> Unit,
    onExportJson: () -> String,
    onImportJson: (String) -> Result<String>,
    onCheckUpdates: () -> Unit,
    onInstallUpdate: (ReleaseInfo) -> Unit,
    onGrantInstallPermission: () -> Unit,
    onRetryInstall: () -> Unit,
    onResetSampleData: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val zone = ZoneId.systemDefault()
    val dateFmt = DateTimeFormatter.ofPattern("MMMM d, yyyy")
    var backupStatus by remember { mutableStateOf<String?>(null) }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(onExportJson().toByteArray(Charsets.UTF_8))
                } ?: error("Unable to open destination file")
            }.onSuccess {
                backupStatus = "Timeline exported successfully."
            }.onFailure { err ->
                backupStatus = "Export failed: ${err.message}"
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            runCatching {
                val raw = context.contentResolver.openInputStream(uri)?.use { input ->
                    input.bufferedReader().readText()
                } ?: error("Unable to read selected file")
                onImportJson(raw).getOrThrow()
            }.onSuccess { msg ->
                backupStatus = msg
            }.onFailure { err ->
                backupStatus = "Import failed: ${err.message}"
            }
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = "Timeline Settings",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )

            // Birthdate for Age display
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .clickable {
                        val initial = birthDateEpochMillis ?: LocalDateTime.now().minusYears(25)
                            .atZone(zone).toInstant().toEpochMilli()
                        val dt = Instant.ofEpochMilli(initial).atZone(zone).toLocalDate()
                        DatePickerDialog(
                            context,
                            { _, y, m, d ->
                                val millis = LocalDateTime.of(y, m + 1, d, 0, 0)
                                    .atZone(zone).toInstant().toEpochMilli()
                                onSetBirthDate(millis)
                            },
                            dt.year,
                            dt.monthValue - 1,
                            dt.dayOfMonth,
                        ).show()
                    },
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(14.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Cake,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(22.dp),
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Your Birthdate (Age Display)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text(
                            text = if (birthDateEpochMillis != null) {
                                Instant.ofEpochMilli(birthDateEpochMillis).atZone(zone).toLocalDate().format(dateFmt)
                            } else {
                                "Not set — tap to show your age along the timeline"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (birthDateEpochMillis != null) {
                        TextButton(onClick = { onSetBirthDate(null) }) {
                            Text("Clear")
                        }
                    }
                }
            }

            HorizontalDivider()

            // App Updates
            Text(
                text = "App Updates (v${BuildConfig.VERSION_NAME} • build ${BuildConfig.VERSION_CODE})",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
            )

            when (updateState) {
                UpdateState.Idle, is UpdateState.UpToDate -> {
                    OutlinedButton(onClick = onCheckUpdates, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            if (updateState is UpdateState.UpToDate) {
                                "Up to date (Check again)"
                            } else {
                                "Check for Updates"
                            },
                        )
                    }
                }

                UpdateState.Checking -> {
                    Text("Checking GitHub Releases...", style = MaterialTheme.typography.bodySmall)
                }

                is UpdateState.Available -> {
                    Button(
                        onClick = { onInstallUpdate(updateState.release) },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Rounded.SystemUpdate, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Download & Install v${updateState.release.versionName}")
                    }
                }

                is UpdateState.Downloading -> {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Downloading update... ${updateState.progressPercent}%", style = MaterialTheme.typography.bodySmall)
                        LinearProgressIndicator(
                            progress = { updateState.progressPercent / 100f },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }

                UpdateState.NeedsInstallPermission -> {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(onClick = onGrantInstallPermission, modifier = Modifier.weight(1f)) {
                            Text("Allow Installs")
                        }
                        OutlinedButton(onClick = onRetryInstall, modifier = Modifier.weight(1f)) {
                            Text("Install")
                        }
                    }
                }

                is UpdateState.Error -> {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(updateState.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                        OutlinedButton(onClick = onCheckUpdates, modifier = Modifier.fillMaxWidth()) {
                            Text("Retry Update Check")
                        }
                    }
                }
            }

            HorizontalDivider()

            Text("Backup & Restore", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = { exportLauncher.launch("life-calendar-backup.json") },
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Rounded.FileUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Export")
                }
                OutlinedButton(
                    onClick = { importLauncher.launch(arrayOf("application/json", "text/*")) },
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Rounded.FileDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Import")
                }
            }
            if (backupStatus != null) {
                Text(
                    text = backupStatus!!,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }

            OutlinedButton(
                onClick = onResetSampleData,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Reset to Sample Timeline")
            }
        }
    }
}
