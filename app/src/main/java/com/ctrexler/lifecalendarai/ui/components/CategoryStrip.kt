package com.ctrexler.lifecalendarai.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AllInclusive
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ctrexler.lifecalendarai.model.TimelineCategory

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun CategoryStrip(
    categories: List<TimelineCategory>,
    selectedCategoryId: String?,
    eventCounts: Map<String, Int>,
    onSelectCategory: (String?) -> Unit,
    onEditCategory: (TimelineCategory) -> Unit,
    onAddCategory: (parentId: String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val topLevelCategories = remember(categories) {
        categories.filter { it.parentId == null }
    }
    val subCategoriesByParent = remember(categories) {
        categories.filter { it.parentId != null }.groupBy { it.parentId!! }
    }

    LazyRow(
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        item(key = "all_categories") {
            val isSelected = selectedCategoryId == null
            val scale by animateFloatAsState(
                targetValue = if (isSelected) 1.03f else 1f,
                animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
                label = "allPillScale",
            )
            val bgColor by animateColorAsState(
                targetValue = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                label = "allPillBg",
            )
            val contentColor by animateColorAsState(
                targetValue = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                label = "allPillFg",
            )

            Surface(
                shape = RoundedCornerShape(20.dp),
                color = bgColor,
                border = if (isSelected) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                shadowElevation = if (isSelected) 3.dp else 0.dp,
                modifier = Modifier
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                    }
                    .clip(RoundedCornerShape(20.dp))
                    .combinedClickable(
                        onClick = { onSelectCategory(null) },
                    ),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AllInclusive,
                        contentDescription = null,
                        tint = contentColor,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "All",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        color = contentColor,
                    )
                }
            }
        }

        items(topLevelCategories, key = { it.id }) { category ->
            val subcats = subCategoriesByParent[category.id].orEmpty()
            val selectedSub = subcats.firstOrNull { it.id == selectedCategoryId }
            val isParentOrChildSelected = selectedCategoryId == category.id || selectedSub != null
            var dropdownExpanded by remember(category.id) { mutableStateOf(false) }

            val activeColor = selectedSub?.color ?: category.color
            val scale by animateFloatAsState(
                targetValue = if (isParentOrChildSelected) 1.04f else 1f,
                animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
                label = "catScale_${category.id}",
            )
            val bgColor by animateColorAsState(
                targetValue = if (isParentOrChildSelected) activeColor else MaterialTheme.colorScheme.surface,
                label = "catBg_${category.id}",
            )
            val fgColor by animateColorAsState(
                targetValue = if (isParentOrChildSelected) Color.White else MaterialTheme.colorScheme.onSurface,
                label = "catFg_${category.id}",
            )
            val totalCount = (eventCounts[category.id] ?: 0) + subcats.sumOf { eventCounts[it.id] ?: 0 }

            Box {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = bgColor,
                    border = if (isParentOrChildSelected) {
                        null
                    } else {
                        BorderStroke(1.dp, category.color.copy(alpha = 0.4f))
                    },
                    shadowElevation = if (isParentOrChildSelected) 4.dp else 0.dp,
                    modifier = Modifier
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                        }
                        .animateContentSize(spring(stiffness = Spring.StiffnessMediumLow))
                        .clip(RoundedCornerShape(20.dp))
                        .combinedClickable(
                            onClick = {
                                if (subcats.isNotEmpty()) {
                                    onSelectCategory(category.id)
                                    dropdownExpanded = true
                                } else {
                                    if (selectedCategoryId == category.id) {
                                        onSelectCategory(null)
                                    } else {
                                        onSelectCategory(category.id)
                                    }
                                }
                            },
                            onLongClick = { onEditCategory(selectedSub ?: category) },
                        ),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(
                            start = 12.dp,
                            end = if (isParentOrChildSelected) 4.dp else 10.dp,
                            top = 7.dp,
                            bottom = 7.dp,
                        ),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(if (isParentOrChildSelected) Color.White.copy(alpha = 0.9f) else category.color),
                        )
                        Spacer(Modifier.width(6.dp))
                        Icon(
                            imageVector = (selectedSub ?: category).icon.vector,
                            contentDescription = null,
                            tint = if (isParentOrChildSelected) Color.White else category.color,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (selectedSub != null) "${category.name} › ${selectedSub.name}" else category.name,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (isParentOrChildSelected) FontWeight.Bold else FontWeight.Medium,
                            color = fgColor,
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = totalCount.toString(),
                            style = MaterialTheme.typography.labelSmall,
                            color = fgColor.copy(alpha = 0.75f),
                        )
                        if (subcats.isNotEmpty()) {
                            Icon(
                                imageVector = Icons.Rounded.ArrowDropDown,
                                contentDescription = "Subcategories",
                                tint = fgColor,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        if (isParentOrChildSelected) {
                            IconButton(
                                onClick = { dropdownExpanded = true },
                                modifier = Modifier.size(26.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Tune,
                                    contentDescription = "Category options",
                                    tint = Color.White,
                                    modifier = Modifier.size(15.dp),
                                )
                            }
                        }
                    }
                }

                DropdownMenu(
                    expanded = dropdownExpanded,
                    onDismissRequest = { dropdownExpanded = false },
                ) {
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = "All in ${category.name}",
                                fontWeight = if (selectedCategoryId == category.id) FontWeight.Bold else FontWeight.Normal,
                            )
                        },
                        leadingIcon = {
                            Icon(category.icon.vector, contentDescription = null, tint = category.color, modifier = Modifier.size(18.dp))
                        },
                        trailingIcon = {
                            if (selectedCategoryId == category.id) {
                                Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                            }
                        },
                        onClick = {
                            onSelectCategory(category.id)
                            dropdownExpanded = false
                        },
                    )

                    if (subcats.isNotEmpty()) {
                        HorizontalDivider()
                        subcats.forEach { sub ->
                            val subSelected = selectedCategoryId == sub.id
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = "${sub.name} (${eventCounts[sub.id] ?: 0})",
                                        fontWeight = if (subSelected) FontWeight.Bold else FontWeight.Normal,
                                    )
                                },
                                leadingIcon = {
                                    Icon(sub.icon.vector, contentDescription = null, tint = sub.color, modifier = Modifier.size(18.dp))
                                },
                                trailingIcon = {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        if (subSelected) {
                                            Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                        }
                                        IconButton(
                                            onClick = {
                                                dropdownExpanded = false
                                                onEditCategory(sub)
                                            },
                                            modifier = Modifier.size(24.dp),
                                        ) {
                                            Icon(Icons.Rounded.Tune, contentDescription = "Edit subcategory", modifier = Modifier.size(14.dp))
                                        }
                                    }
                                },
                                onClick = {
                                    onSelectCategory(sub.id)
                                    dropdownExpanded = false
                                },
                            )
                        }
                    }

                    HorizontalDivider()
                    DropdownMenuItem(
                        text = { Text("Add subcategory") },
                        leadingIcon = { Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        onClick = {
                            dropdownExpanded = false
                            onAddCategory(category.id)
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("Edit ${category.name}") },
                        leadingIcon = { Icon(Icons.Rounded.Tune, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        onClick = {
                            dropdownExpanded = false
                            onEditCategory(category)
                        },
                    )
                }
            }
        }

        item(key = "add_category") {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                modifier = Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .combinedClickable(onClick = { onAddCategory(null) }),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "New category",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "Category",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }
}
