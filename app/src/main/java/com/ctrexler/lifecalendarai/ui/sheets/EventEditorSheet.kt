package com.ctrexler.lifecalendarai.ui.sheets

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ctrexler.lifecalendarai.model.TimelineCategory
import com.ctrexler.lifecalendarai.model.TimelineEvent
import com.ctrexler.lifecalendarai.util.TimeScale
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EventEditorSheet(
    initialEvent: TimelineEvent?,
    categories: List<TimelineCategory>,
    preselectedCategoryId: String?,
    onDismiss: () -> Unit,
    onSave: (TimelineEvent) -> Unit,
    onDelete: ((TimelineEvent) -> Unit)? = null,
) {
    val context = LocalContext.current
    val defaultCat = categories.firstOrNull { it.id == (initialEvent?.categoryId ?: preselectedCategoryId) }
        ?: categories.firstOrNull()

    var categoryId by remember(initialEvent) { mutableStateOf(defaultCat?.id ?: "") }
    var title by remember(initialEvent) { mutableStateOf(initialEvent?.title ?: "") }
    var notes by remember(initialEvent) { mutableStateOf(initialEvent?.notes ?: "") }
    var startMillis by remember(initialEvent) {
        mutableLongStateOf(initialEvent?.startEpochMillis ?: System.currentTimeMillis())
    }
    var hasEndDate by remember(initialEvent) { mutableStateOf(initialEvent?.endEpochMillis != null) }
    var endMillis by remember(initialEvent) {
        mutableLongStateOf(initialEvent?.endEpochMillis ?: (startMillis + TimelineEvent.MILLIS_PER_DAY * 2))
    }
    var spanVertically by remember(initialEvent) {
        mutableStateOf(
            initialEvent?.spanVertically ?: (defaultCat?.settings?.defaultSpanMultiDay ?: false),
        )
    }

    val isMultiDay = hasEndDate && (endMillis - startMillis) >= TimelineEvent.MILLIS_PER_DAY

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = if (initialEvent == null) "New Event" else "Edit Event",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )

            Text("Category", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(vertical = 2.dp),
            ) {
                items(categories, key = { it.id }) { cat ->
                    val selected = cat.id == categoryId
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (selected) cat.color else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                        border = if (selected) null else BorderStroke(1.dp, cat.color.copy(alpha = 0.35f)),
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .clickable {
                                categoryId = cat.id
                                if (initialEvent == null) {
                                    spanVertically = cat.settings.defaultSpanMultiDay
                                }
                            },
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        ) {
                            Icon(
                                imageVector = cat.icon.vector,
                                contentDescription = null,
                                tint = if (selected) Color.White else cat.color,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = cat.name,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }

            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Event title") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Notes (optional)") },
                maxLines = 3,
                modifier = Modifier.fillMaxWidth(),
            )

            DateTimePickerRow(
                label = "Starts",
                epochMillis = startMillis,
                onPick = {
                    pickDateTime(context, startMillis) { picked ->
                        startMillis = picked
                        if (endMillis < picked) {
                            endMillis = picked + TimelineEvent.MILLIS_PER_DAY
                        }
                    }
                },
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Multi-day / End date", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                    Text(
                        "Enable if this event spans a time range",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(checked = hasEndDate, onCheckedChange = { hasEndDate = it })
            }

            if (hasEndDate) {
                DateTimePickerRow(
                    label = "Ends",
                    epochMillis = endMillis,
                    onPick = {
                        pickDateTime(context, endMillis) { picked ->
                            endMillis = maxOf(picked, startMillis)
                        }
                    },
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "Span vertically on left rail",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                        )
                        Text(
                            if (isMultiDay) {
                                "Render as a continuous vertical bar along the left side"
                            } else {
                                "Available when duration is at least 1 day"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = spanVertically && isMultiDay,
                        onCheckedChange = { spanVertically = it },
                        enabled = isMultiDay,
                    )
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                if (initialEvent != null && onDelete != null) {
                    OutlinedButton(
                        onClick = { onDelete(initialEvent) },
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Rounded.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Delete")
                    }
                }
                Button(
                    onClick = {
                        val trimmed = title.trim()
                        if (trimmed.isNotEmpty() && categoryId.isNotEmpty()) {
                            val updated = (initialEvent ?: TimelineEvent(
                                categoryId = categoryId,
                                title = trimmed,
                                startEpochMillis = startMillis,
                            )).copy(
                                categoryId = categoryId,
                                title = trimmed,
                                notes = notes.trim(),
                                startEpochMillis = startMillis,
                                endEpochMillis = if (hasEndDate) endMillis else null,
                                spanVertically = hasEndDate && isMultiDay && spanVertically,
                            )
                            onSave(updated)
                        }
                    },
                    enabled = title.trim().isNotEmpty() && categoryId.isNotEmpty(),
                    modifier = Modifier.weight(1f),
                ) {
                    Text("Save Event")
                }
            }
        }
    }
}

@Composable
private fun DateTimePickerRow(
    label: String,
    epochMillis: Long,
    onPick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onPick),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.CalendarMonth,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(TimeScale.formatFullDateTime(epochMillis), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            }
            Text("Change", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        }
    }
}

private fun pickDateTime(
    context: Context,
    initialMillis: Long,
    onResult: (Long) -> Unit,
) {
    val zone = ZoneId.systemDefault()
    val dt = Instant.ofEpochMilli(initialMillis).atZone(zone).toLocalDateTime()
    DatePickerDialog(
        context,
        { _, year, month, day ->
            TimePickerDialog(
                context,
                { _, hour, minute ->
                    val picked = LocalDateTime.of(year, month + 1, day, hour, minute)
                        .atZone(zone)
                        .toInstant()
                        .toEpochMilli()
                    onResult(picked)
                },
                dt.hour,
                dt.minute,
                false,
            ).show()
        },
        dt.year,
        dt.monthValue - 1,
        dt.dayOfMonth,
    ).show()
}
