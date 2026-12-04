package com.ctrexler.lifecalendarai.model

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Celebration
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Flight
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.MedicalServices
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Work
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import java.util.UUID

enum class ZoomGranularity(val label: String, val defaultPixelsPerDay: Float) {
    YEAR("Year", 0.35f),
    MONTH("Month", 4.5f),
    DAY("Day", 56f),
    HOUR("Hour", 540f),
    MINUTE("Minute", 5400f),
}

enum class CategoryIcon(val label: String, val vector: ImageVector) {
    HOME("Home", Icons.Rounded.Home),
    WORK("Work", Icons.Rounded.Work),
    SCHOOL("School", Icons.Rounded.School),
    TRAVEL("Travel", Icons.Rounded.Flight),
    HEART("Life", Icons.Rounded.Favorite),
    STAR("Milestone", Icons.Rounded.Star),
    EVENT("Event", Icons.Rounded.Event),
    FITNESS("Fitness", Icons.Rounded.FitnessCenter),
    MUSIC("Music", Icons.Rounded.MusicNote),
    CAMERA("Memories", Icons.Rounded.PhotoCamera),
    BOOK("Learning", Icons.Rounded.MenuBook),
    IDEA("Ideas", Icons.Rounded.Lightbulb),
    CELEBRATION("Celebrate", Icons.Rounded.Celebration),
    HEALTH("Health", Icons.Rounded.MedicalServices),
    CAR("Auto", Icons.Rounded.DirectionsCar),
    FOOD("Dining", Icons.Rounded.Restaurant),
}

data class CategoryDisplaySettings(
    val showInAllTimeline: Boolean = true,
    val defaultSpanMultiDay: Boolean = false,
    val showOnLeftRail: Boolean = true,
)

data class TimelineCategory(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val colorArgb: Long,
    val icon: CategoryIcon = CategoryIcon.EVENT,
    val parentId: String? = null,
    val settings: CategoryDisplaySettings = CategoryDisplaySettings(),
) {
    val color: Color get() = Color(colorArgb)
}

data class TimelineEvent(
    val id: String = UUID.randomUUID().toString(),
    val categoryId: String,
    val title: String,
    val notes: String = "",
    val startEpochMillis: Long,
    val endEpochMillis: Long? = null,
    val spanVertically: Boolean = false,
) {
    val isMultiDay: Boolean
        get() = endEpochMillis != null && (endEpochMillis - startEpochMillis) >= MILLIS_PER_DAY

    companion object {
        const val MILLIS_PER_DAY = 86_400_000L
    }
}

data class UserSettings(
    val birthDateEpochMillis: Long? = null,
)

data class TimelineSnapshot(
    val categories: List<TimelineCategory>,
    val events: List<TimelineEvent>,
    val userSettings: UserSettings,
)

val CategoryColorPalette: List<Long> = listOf(
    0xFF6C63FF, // Indigo
    0xFF00BFA6, // Teal
    0xFFFF7043, // Coral
    0xFFE91E63, // Rose
    0xFF29B6F6, // Sky
    0xFFFFB300, // Amber
    0xFF66BB6A, // Emerald
    0xFFAB47BC, // Violet
    0xFFEC407A, // Pink
    0xFF26A69A, // Jade
    0xFF5C6BC0, // Periwinkle
    0xFF8D6E63, // Warm Brown
)
