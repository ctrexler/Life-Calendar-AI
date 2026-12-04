package com.ctrexler.lifecalendarai.ui.sheets

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ctrexler.lifecalendarai.model.CategoryColorPalette
import com.ctrexler.lifecalendarai.model.CategoryDisplaySettings
import com.ctrexler.lifecalendarai.model.CategoryIcon
import com.ctrexler.lifecalendarai.model.TimelineCategory

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CategoryEditorSheet(
    initialCategory: TimelineCategory?,
    topLevelCategories: List<TimelineCategory>,
    initialParentId: String? = null,
    hasChildren: Boolean = false,
    onDismiss: () -> Unit,
    onSave: (TimelineCategory) -> Unit,
    onDelete: ((TimelineCategory) -> Unit)? = null,
) {
    var name by remember(initialCategory) { mutableStateOf(initialCategory?.name ?: "") }
    var colorArgb by remember(initialCategory) {
        mutableLongStateOf(initialCategory?.colorArgb ?: CategoryColorPalette.first())
    }
    var icon by remember(initialCategory) { mutableStateOf(initialCategory?.icon ?: CategoryIcon.EVENT) }
    var parentId by remember(initialCategory, initialParentId) {
        mutableStateOf(initialCategory?.parentId ?: initialParentId)
    }
    var showInAll by remember(initialCategory) {
        mutableStateOf(initialCategory?.settings?.showInAllTimeline ?: true)
    }
    var defaultSpan by remember(initialCategory) {
        mutableStateOf(initialCategory?.settings?.defaultSpanMultiDay ?: false)
    }
    var showOnLeftRail by remember(initialCategory) {
        mutableStateOf(initialCategory?.settings?.showOnLeftRail ?: true)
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
                text = if (initialCategory == null) "New Category" else "Edit Category",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Category name (e.g. Homes, Career)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            if (!hasChildren) {
                val eligibleParents = topLevelCategories.filter { it.id != initialCategory?.id }
                if (eligibleParents.isNotEmpty()) {
                    Text("Parent Category (2-level hierarchy)", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        val isTopLevel = parentId == null
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isTopLevel) MaterialTheme.colorScheme.primary.copy(alpha = 0.18f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            border = if (isTopLevel) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null,
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { parentId = null },
                        ) {
                            Text(
                                text = "None (Top-level)",
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            )
                        }
                        eligibleParents.forEach { parent ->
                            val selected = parentId == parent.id
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (selected) parent.color.copy(alpha = 0.2f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                border = if (selected) BorderStroke(1.5.dp, parent.color) else null,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { parentId = parent.id },
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                ) {
                                    Icon(parent.icon.vector, contentDescription = null, tint = parent.color, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(parent.name, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }
            }

            Text("Color", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                CategoryColorPalette.forEach { argb ->
                    val selected = argb == colorArgb
                    val color = Color(argb)
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(color)
                            .then(
                                if (selected) {
                                    Modifier.border(2.5.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                } else {
                                    Modifier
                                },
                            )
                            .clickable { colorArgb = argb },
                    ) {
                        if (selected) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }

            Text("Icon", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                CategoryIcon.entries.forEach { item ->
                    val selected = item == icon
                    val accent = Color(colorArgb)
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) accent.copy(alpha = 0.2f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        border = if (selected) BorderStroke(1.5.dp, accent) else null,
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { icon = item },
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        ) {
                            Icon(
                                imageVector = item.vector,
                                contentDescription = item.label,
                                tint = if (selected) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = item.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selected) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            Text("Display Settings", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
            SettingSwitchRow(
                title = "Show in main 'All' timeline",
                subtitle = "Hide from the combined feed while keeping its own tab",
                checked = showInAll,
                onCheckedChange = { showInAll = it },
            )
            SettingSwitchRow(
                title = "Default multi-day events to span",
                subtitle = "Automatically enable vertical spanning for new multi-day events",
                checked = defaultSpan,
                onCheckedChange = { defaultSpan = it },
            )
            SettingSwitchRow(
                title = "Show spans on left rail",
                subtitle = "Display spanning events along the left era rail",
                checked = showOnLeftRail,
                onCheckedChange = { showOnLeftRail = it },
            )

            Spacer(Modifier.height(4.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                if (initialCategory != null && onDelete != null) {
                    OutlinedButton(
                        onClick = { onDelete(initialCategory) },
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Rounded.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Delete")
                    }
                }
                Button(
                    onClick = {
                        val trimmed = name.trim()
                        if (trimmed.isNotEmpty()) {
                            val updated = (initialCategory ?: TimelineCategory(name = trimmed, colorArgb = colorArgb))
                                .copy(
                                    name = trimmed,
                                    colorArgb = colorArgb,
                                    icon = icon,
                                    parentId = if (hasChildren) null else parentId,
                                    settings = CategoryDisplaySettings(
                                        showInAllTimeline = showInAll,
                                        defaultSpanMultiDay = defaultSpan,
                                        showOnLeftRail = showOnLeftRail,
                                    ),
                                )
                            onSave(updated)
                        }
                    },
                    enabled = name.trim().isNotEmpty(),
                    modifier = Modifier.weight(1f),
                ) {
                    Text("Save Category")
                }
            }
        }
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 4.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(12.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
