package com.ctrexler.lifecalendarai.data

import android.content.Context
import com.ctrexler.lifecalendarai.model.CategoryDisplaySettings
import com.ctrexler.lifecalendarai.model.CategoryIcon
import com.ctrexler.lifecalendarai.model.TimelineCategory
import com.ctrexler.lifecalendarai.model.TimelineEvent
import com.ctrexler.lifecalendarai.model.TimelineSnapshot
import com.ctrexler.lifecalendarai.model.UserSettings
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

class TimelineRepository(private val context: Context) {

    private val storageFile: File
        get() = File(context.filesDir, "life_calendar_data.json")

    fun load(): TimelineSnapshot {
        val file = storageFile
        if (!file.exists()) {
            val initial = createSampleSnapshot()
            save(initial)
            return initial
        }
        return runCatching {
            val json = JSONObject(file.readText())
            parseSnapshot(json)
        }.getOrElse {
            createSampleSnapshot()
        }
    }

    fun save(snapshot: TimelineSnapshot) {
        val json = serializeSnapshot(snapshot)
        storageFile.writeText(json.toString(2))
    }

    fun exportJson(snapshot: TimelineSnapshot): String {
        return serializeSnapshot(snapshot).toString(2)
    }

    fun importJson(rawJson: String): Result<TimelineSnapshot> = runCatching {
        val parsed = parseSnapshot(JSONObject(rawJson))
        save(parsed)
        parsed
    }

    fun resetToSample(): TimelineSnapshot {
        val sample = createSampleSnapshot()
        save(sample)
        return sample
    }

    private fun serializeSnapshot(snapshot: TimelineSnapshot): JSONObject {
        val root = JSONObject()
        val settingsObj = JSONObject().apply {
            if (snapshot.userSettings.birthDateEpochMillis != null) {
                put("birthDateEpochMillis", snapshot.userSettings.birthDateEpochMillis)
            } else {
                put("birthDateEpochMillis", JSONObject.NULL)
            }
        }
        root.put("userSettings", settingsObj)

        val catsArr = JSONArray()
        snapshot.categories.forEach { cat ->
            catsArr.put(
                JSONObject().apply {
                    put("id", cat.id)
                    put("name", cat.name)
                    put("colorArgb", cat.colorArgb)
                    put("icon", cat.icon.name)
                    if (cat.parentId != null) {
                        put("parentId", cat.parentId)
                    } else {
                        put("parentId", JSONObject.NULL)
                    }
                    put(
                        "settings",
                        JSONObject().apply {
                            put("showInAllTimeline", cat.settings.showInAllTimeline)
                            put("defaultSpanMultiDay", cat.settings.defaultSpanMultiDay)
                            put("showOnLeftRail", cat.settings.showOnLeftRail)
                        },
                    )
                },
            )
        }
        root.put("categories", catsArr)

        val eventsArr = JSONArray()
        snapshot.events.forEach { ev ->
            eventsArr.put(
                JSONObject().apply {
                    put("id", ev.id)
                    put("categoryId", ev.categoryId)
                    put("title", ev.title)
                    put("notes", ev.notes)
                    put("startEpochMillis", ev.startEpochMillis)
                    if (ev.endEpochMillis != null) {
                        put("endEpochMillis", ev.endEpochMillis)
                    } else {
                        put("endEpochMillis", JSONObject.NULL)
                    }
                    put("spanVertically", ev.spanVertically)
                },
            )
        }
        root.put("events", eventsArr)
        return root
    }

    private fun parseSnapshot(root: JSONObject): TimelineSnapshot {
        val settingsObj = root.optJSONObject("userSettings")
        val birthDate = if (settingsObj != null && !settingsObj.isNull("birthDateEpochMillis")) {
            settingsObj.optLong("birthDateEpochMillis")
        } else {
            null
        }

        val categories = mutableListOf<TimelineCategory>()
        val catsArr = root.optJSONArray("categories") ?: JSONArray()
        for (i in 0 until catsArr.length()) {
            val obj = catsArr.getJSONObject(i)
            val sObj = obj.optJSONObject("settings")
            val iconName = obj.optString("icon", CategoryIcon.EVENT.name)
            val icon = runCatching { CategoryIcon.valueOf(iconName) }.getOrDefault(CategoryIcon.EVENT)
            val parentId = if (obj.isNull("parentId")) null else obj.optString("parentId", "").ifBlank { null }
            categories.add(
                TimelineCategory(
                    id = obj.getString("id"),
                    name = obj.getString("name"),
                    colorArgb = obj.getLong("colorArgb"),
                    icon = icon,
                    parentId = parentId,
                    settings = CategoryDisplaySettings(
                        showInAllTimeline = sObj?.optBoolean("showInAllTimeline", true) ?: true,
                        defaultSpanMultiDay = sObj?.optBoolean("defaultSpanMultiDay", false) ?: false,
                        showOnLeftRail = sObj?.optBoolean("showOnLeftRail", true) ?: true,
                    ),
                ),
            )
        }

        val events = mutableListOf<TimelineEvent>()
        val eventsArr = root.optJSONArray("events") ?: JSONArray()
        for (i in 0 until eventsArr.length()) {
            val obj = eventsArr.getJSONObject(i)
            val endMillis = if (obj.isNull("endEpochMillis")) null else obj.optLong("endEpochMillis")
            events.add(
                TimelineEvent(
                    id = obj.getString("id"),
                    categoryId = obj.getString("categoryId"),
                    title = obj.getString("title"),
                    notes = obj.optString("notes", ""),
                    startEpochMillis = obj.getLong("startEpochMillis"),
                    endEpochMillis = endMillis,
                    spanVertically = obj.optBoolean("spanVertically", false),
                ),
            )
        }

        return TimelineSnapshot(
            categories = categories,
            events = events,
            userSettings = UserSettings(birthDateEpochMillis = birthDate),
        )
    }

    companion object {
        private fun millisOf(year: Int, month: Int, day: Int, hour: Int = 9, minute: Int = 0): Long {
            return LocalDateTime.of(year, month, day, hour, minute)
                .atZone(ZoneId.systemDefault())
                .toInstant()
                .toEpochMilli()
        }

        fun createSampleSnapshot(): TimelineSnapshot {
            val homes = TimelineCategory(
                id = "cat_homes",
                name = "Homes",
                colorArgb = 0xFF6C63FF,
                icon = CategoryIcon.HOME,
                settings = CategoryDisplaySettings(
                    showInAllTimeline = true,
                    defaultSpanMultiDay = true,
                    showOnLeftRail = true,
                ),
            )
            val career = TimelineCategory(
                id = "cat_career",
                name = "Career",
                colorArgb = 0xFF00BFA6,
                icon = CategoryIcon.WORK,
                settings = CategoryDisplaySettings(
                    showInAllTimeline = true,
                    defaultSpanMultiDay = true,
                    showOnLeftRail = true,
                ),
            )
            val milestones = TimelineCategory(
                id = "cat_milestones",
                name = "Milestones",
                colorArgb = 0xFFFFB300,
                icon = CategoryIcon.STAR,
                settings = CategoryDisplaySettings(
                    showInAllTimeline = true,
                    defaultSpanMultiDay = false,
                    showOnLeftRail = false,
                ),
            )
            val travel = TimelineCategory(
                id = "cat_travel",
                name = "Travel",
                colorArgb = 0xFFFF7043,
                icon = CategoryIcon.TRAVEL,
                settings = CategoryDisplaySettings(
                    showInAllTimeline = true,
                    defaultSpanMultiDay = true,
                    showOnLeftRail = true,
                ),
            )

            val nowYear = LocalDate.now().year
            val sampleBirth = millisOf(nowYear - 28, 5, 14, 8, 30)

            val events = listOf(
                TimelineEvent(
                    id = "ev_home_1",
                    categoryId = homes.id,
                    title = "142 Oakwood Ave",
                    notes = "Childhood home",
                    startEpochMillis = millisOf(nowYear - 12, 6, 1),
                    endEpochMillis = millisOf(nowYear - 6, 8, 15),
                    spanVertically = true,
                ),
                TimelineEvent(
                    id = "ev_home_2",
                    categoryId = homes.id,
                    title = "408 Pine St, Apt 4B",
                    notes = "First apartment",
                    startEpochMillis = millisOf(nowYear - 6, 8, 16),
                    endEpochMillis = millisOf(nowYear - 2, 3, 1),
                    spanVertically = true,
                ),
                TimelineEvent(
                    id = "ev_home_3",
                    categoryId = homes.id,
                    title = "742 Evergreen Terrace",
                    notes = "Current home",
                    startEpochMillis = millisOf(nowYear - 2, 3, 2),
                    endEpochMillis = millisOf(nowYear + 1, 12, 31),
                    spanVertically = true,
                ),
                TimelineEvent(
                    id = "ev_career_1",
                    categoryId = career.id,
                    title = "University Years",
                    notes = "B.S. Computer Science",
                    startEpochMillis = millisOf(nowYear - 9, 9, 1),
                    endEpochMillis = millisOf(nowYear - 5, 5, 20),
                    spanVertically = true,
                ),
                TimelineEvent(
                    id = "ev_mile_1",
                    categoryId = milestones.id,
                    title = "Graduated College",
                    notes = "Commencement ceremony",
                    startEpochMillis = millisOf(nowYear - 5, 5, 20, 10, 0),
                ),
                TimelineEvent(
                    id = "ev_career_2",
                    categoryId = career.id,
                    title = "Started First Tech Role",
                    notes = "Android & Kotlin team",
                    startEpochMillis = millisOf(nowYear - 5, 7, 12, 9, 0),
                ),
                TimelineEvent(
                    id = "ev_travel_1",
                    categoryId = travel.id,
                    title = "Japan Autumn Trip",
                    notes = "Tokyo, Kyoto & Osaka",
                    startEpochMillis = millisOf(nowYear - 3, 10, 10, 7, 30),
                    endEpochMillis = millisOf(nowYear - 3, 10, 24, 19, 0),
                    spanVertically = false,
                ),
                TimelineEvent(
                    id = "ev_mile_2",
                    categoryId = milestones.id,
                    title = "Moved Into Current Home",
                    notes = "Got the keys!",
                    startEpochMillis = millisOf(nowYear - 2, 3, 2, 14, 15),
                ),
                TimelineEvent(
                    id = "ev_mile_3",
                    categoryId = milestones.id,
                    title = "Started Life Calendar AI",
                    notes = "Building my personal timeline app",
                    startEpochMillis = System.currentTimeMillis(),
                ),
            )

            return TimelineSnapshot(
                categories = listOf(homes, career, milestones, travel),
                events = events,
                userSettings = UserSettings(birthDateEpochMillis = sampleBirth),
            )
        }
    }
}
