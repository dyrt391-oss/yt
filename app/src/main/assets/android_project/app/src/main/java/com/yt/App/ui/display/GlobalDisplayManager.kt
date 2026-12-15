package com.yt.App.ui.display

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

enum class GlobalViewMode(
    val label: String,
    val shortLabel: String,
    val amharicLabel: String
) {
    LIST("List View", "List", "በዝርዝር ማሳያ"),
    GRID("Grid View", "Grid", "በካሬ ካርዶች"),
    DETAILED_LIST("Detailed List View", "Detailed", "ሙሉ መረጃ"),
    SMALL_THUMBNAIL("Small Thumbnail View", "Small", "ትንሽ ምስል"),
    LARGE_THUMBNAIL("Large Thumbnail View", "Large", "ትልቅ ምስል")
}

enum class GlobalSortField(
    val label: String,
    val amharicLabel: String
) {
    DATE("Date", "ቀን"),
    NAME("Name", "ስም"),
    SIZE("Size", "መጠን"),
    TYPE("Type", "አይነት")
}

enum class GlobalSortDirection(
    val label: String,
    val amharicLabel: String
) {
    ASCENDING("Ascending", "ከትንሽ ወደ ትልቅ"),
    DESCENDING("Descending", "ከትልቅ ወደ ትንሽ");

    fun labelFor(field: GlobalSortField): String = when (field) {
        GlobalSortField.DATE -> if (this == DESCENDING) "Newest First" else "Oldest First"
        GlobalSortField.NAME -> if (this == ASCENDING) "Ascending (A–Z)" else "Descending (Z–A)"
        GlobalSortField.SIZE -> if (this == DESCENDING) "Descending (Largest)" else "Ascending (Smallest)"
        GlobalSortField.TYPE -> if (this == ASCENDING) "Ascending (A–Z)" else "Descending (Z–A)"
    }
}

enum class GlobalSortPreset(
    val label: String,
    val field: GlobalSortField,
    val direction: GlobalSortDirection
) {
    DATE_NEWEST("Date · Newest First", GlobalSortField.DATE, GlobalSortDirection.DESCENDING),
    DATE_OLDEST("Date · Oldest First", GlobalSortField.DATE, GlobalSortDirection.ASCENDING),
    NAME_ASC("Name · Ascending", GlobalSortField.NAME, GlobalSortDirection.ASCENDING),
    NAME_DESC("Name · Descending", GlobalSortField.NAME, GlobalSortDirection.DESCENDING),
    SIZE_DESC("Size · Descending", GlobalSortField.SIZE, GlobalSortDirection.DESCENDING),
    SIZE_ASC("Size · Ascending", GlobalSortField.SIZE, GlobalSortDirection.ASCENDING),
    TYPE_ASC("Type · Ascending", GlobalSortField.TYPE, GlobalSortDirection.ASCENDING),
    TYPE_DESC("Type · Descending", GlobalSortField.TYPE, GlobalSortDirection.DESCENDING);

    companion object {
        fun matching(field: GlobalSortField, direction: GlobalSortDirection): GlobalSortPreset =
            values().firstOrNull { it.field == field && it.direction == direction } ?: DATE_NEWEST
    }
}

data class SectionDisplayConfig(
    val sectionKey: String,
    val viewMode: GlobalViewMode = GlobalViewMode.LIST,
    val sortField: GlobalSortField = GlobalSortField.DATE,
    val sortDirection: GlobalSortDirection = GlobalSortDirection.DESCENDING,
    val showHiddenFiles: Boolean = false,
    val hiddenItemIds: Set<String> = emptySet()
) {
    fun isItemHidden(itemId: String, title: String = ""): Boolean {
        if (hiddenItemIds.contains(itemId)) return true
        val trimmed = title.trim()
        return trimmed.startsWith(".") || trimmed.contains("[hidden]", ignoreCase = true)
    }

    fun sortPreset(): GlobalSortPreset = GlobalSortPreset.matching(sortField, sortDirection)

    fun toJsonString(): String = JSONObject().apply {
        put("viewMode", viewMode.name)
        put("sortField", sortField.name)
        put("sortDirection", sortDirection.name)
        put("showHiddenFiles", showHiddenFiles)
        put("hiddenItemIds", JSONArray(hiddenItemIds.toList()))
    }.toString()

    companion object {
        fun fromJsonString(
            sectionKey: String,
            json: String?,
            defaultViewMode: GlobalViewMode = GlobalViewMode.LIST,
            defaultSortField: GlobalSortField = GlobalSortField.DATE,
            defaultSortDirection: GlobalSortDirection = GlobalSortDirection.DESCENDING
        ): SectionDisplayConfig {
            if (json.isNullOrBlank()) {
                return SectionDisplayConfig(
                    sectionKey = sectionKey,
                    viewMode = defaultViewMode,
                    sortField = defaultSortField,
                    sortDirection = defaultSortDirection
                )
            }
            return try {
                val obj = JSONObject(json)
                val vm = GlobalViewMode.values().firstOrNull { it.name == obj.optString("viewMode") } ?: defaultViewMode
                val sf = GlobalSortField.values().firstOrNull { it.name == obj.optString("sortField") } ?: defaultSortField
                val sd = GlobalSortDirection.values().firstOrNull { it.name == obj.optString("sortDirection") } ?: defaultSortDirection
                val showHidden = obj.optBoolean("showHiddenFiles", false)
                val arr = obj.optJSONArray("hiddenItemIds")
                val hidden = buildSet {
                    if (arr != null) {
                        for (i in 0 until arr.length()) {
                            val v = arr.optString(i).trim()
                            if (v.isNotEmpty()) add(v)
                        }
                    }
                }
                SectionDisplayConfig(
                    sectionKey = sectionKey,
                    viewMode = vm,
                    sortField = sf,
                    sortDirection = sd,
                    showHiddenFiles = showHidden,
                    hiddenItemIds = hidden
                )
            } catch (_: Exception) {
                SectionDisplayConfig(
                    sectionKey = sectionKey,
                    viewMode = defaultViewMode,
                    sortField = defaultSortField,
                    sortDirection = defaultSortDirection
                )
            }
        }
    }
}

/**
 * Unified persistent preference store for per-section View Mode, Sort Field/Direction,
 * Show Hidden Files toggle, and per-item hidden IDs across all YT sections & subsections.
 * Each sectionKey operates independently and persists cleanly across app restarts.
 */
object GlobalDisplayStore {
    private const val PREFS_NAME = "yt_global_display_prefs_v1"
    private const val KEY_PREFIX = "sec_"

    private val flows = ConcurrentHashMap<String, MutableStateFlow<SectionDisplayConfig>>()

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun observeSection(
        context: Context,
        sectionKey: String,
        defaultViewMode: GlobalViewMode = GlobalViewMode.LIST,
        defaultSortField: GlobalSortField = GlobalSortField.DATE,
        defaultSortDirection: GlobalSortDirection = GlobalSortDirection.DESCENDING
    ): StateFlow<SectionDisplayConfig> {
        val existing = flows[sectionKey]
        if (existing != null) return existing.asStateFlow()

        val loaded = SectionDisplayConfig.fromJsonString(
            sectionKey = sectionKey,
            json = prefs(context).getString(KEY_PREFIX + sectionKey, null),
            defaultViewMode = defaultViewMode,
            defaultSortField = defaultSortField,
            defaultSortDirection = defaultSortDirection
        )
        val created = MutableStateFlow(loaded)
        val raced = flows.putIfAbsent(sectionKey, created)
        return (raced ?: created).asStateFlow()
    }

    fun getCurrentConfig(
        context: Context,
        sectionKey: String,
        defaultViewMode: GlobalViewMode = GlobalViewMode.LIST,
        defaultSortField: GlobalSortField = GlobalSortField.DATE,
        defaultSortDirection: GlobalSortDirection = GlobalSortDirection.DESCENDING
    ): SectionDisplayConfig {
        return observeSection(
            context = context,
            sectionKey = sectionKey,
            defaultViewMode = defaultViewMode,
            defaultSortField = defaultSortField,
            defaultSortDirection = defaultSortDirection
        ).value
    }

    private fun updateSection(
        context: Context,
        sectionKey: String,
        transform: (SectionDisplayConfig) -> SectionDisplayConfig
    ): SectionDisplayConfig {
        val flow = flows.getOrPut(sectionKey) {
            MutableStateFlow(
                SectionDisplayConfig.fromJsonString(
                    sectionKey = sectionKey,
                    json = prefs(context).getString(KEY_PREFIX + sectionKey, null)
                )
            )
        }
        val next = transform(flow.value)
        flow.value = next
        prefs(context).edit().putString(KEY_PREFIX + sectionKey, next.toJsonString()).apply()
        return next
    }

    fun setViewMode(context: Context, sectionKey: String, viewMode: GlobalViewMode) {
        updateSection(context, sectionKey) { it.copy(viewMode = viewMode) }
    }

    fun setSort(
        context: Context,
        sectionKey: String,
        field: GlobalSortField,
        direction: GlobalSortDirection
    ) {
        updateSection(context, sectionKey) {
            it.copy(sortField = field, sortDirection = direction)
        }
    }

    fun setSortPreset(context: Context, sectionKey: String, preset: GlobalSortPreset) {
        setSort(context, sectionKey, preset.field, preset.direction)
    }

    fun setShowHiddenFiles(context: Context, sectionKey: String, show: Boolean) {
        updateSection(context, sectionKey) { it.copy(showHiddenFiles = show) }
    }

    fun toggleItemHidden(context: Context, sectionKey: String, itemId: String): Boolean {
        var nowHidden = false
        updateSection(context, sectionKey) { cur ->
            val nextSet = if (cur.hiddenItemIds.contains(itemId)) {
                nowHidden = false
                cur.hiddenItemIds - itemId
            } else {
                nowHidden = true
                cur.hiddenItemIds + itemId
            }
            cur.copy(hiddenItemIds = nextSet)
        }
        return nowHidden
    }

    fun setItemsHidden(
        context: Context,
        sectionKey: String,
        itemIds: Collection<String>,
        hidden: Boolean
    ) {
        if (itemIds.isEmpty()) return
        updateSection(context, sectionKey) { cur ->
            val nextSet = if (hidden) cur.hiddenItemIds + itemIds else cur.hiddenItemIds - itemIds.toSet()
            cur.copy(hiddenItemIds = nextSet)
        }
    }

    fun resetSection(
        context: Context,
        sectionKey: String,
        defaultViewMode: GlobalViewMode = GlobalViewMode.LIST
    ) {
        val reset = SectionDisplayConfig(sectionKey = sectionKey, viewMode = defaultViewMode)
        flows.getOrPut(sectionKey) { MutableStateFlow(reset) }.value = reset
        prefs(context).edit().remove(KEY_PREFIX + sectionKey).apply()
    }

    fun resetAllSections(context: Context) {
        prefs(context).edit().clear().apply()
        flows.forEach { (key, flow) ->
            flow.value = SectionDisplayConfig(sectionKey = key)
        }
    }

    fun configuredSectionsCount(context: Context): Int =
        prefs(context).all.keys.count { it.startsWith(KEY_PREFIX) }
}

/**
 * Normalized presentation model allowing any domain entity or section item
 * to render natively across all 5 global view modes with full sorting and hidden support.
 */
data class GlobalDisplayItem<T>(
    val data: T,
    val id: String,
    val title: String,
    val subtitle: String = "",
    val typeLabel: String = "",
    val sizeLabel: String = "",
    val sizeSortValue: Double = 0.0,
    val dateLabel: String = "",
    val dateSortEpochMs: Long = 0L,
    val imagePath: String? = null,
    val badgeText: String? = null,
    val isChecked: Boolean = false,
    val isFavorite: Boolean = false,
    val isHighlighted: Boolean = false,
    val isHiddenFlagged: Boolean = false
)

data class GlobalDisplayResult<T>(
    val visibleItems: List<GlobalDisplayItem<T>>,
    val totalInputCount: Int,
    val hiddenCount: Int
)

fun <T> applyDisplayFilterAndSort(
    items: List<GlobalDisplayItem<T>>,
    config: SectionDisplayConfig
): GlobalDisplayResult<T> {
    var hiddenCount = 0
    val enriched = items.map { item ->
        val hidden = item.isHiddenFlagged || config.isItemHidden(item.id, item.title)
        if (hidden) hiddenCount++
        if (hidden != item.isHiddenFlagged) item.copy(isHiddenFlagged = hidden) else item
    }

    val filtered = if (config.showHiddenFiles) {
        enriched
    } else {
        enriched.filterNot { it.isHiddenFlagged }
    }

    val comparator = Comparator<GlobalDisplayItem<T>> { a, b ->
        val primary = when (config.sortField) {
            GlobalSortField.DATE -> a.dateSortEpochMs.compareTo(b.dateSortEpochMs)
            GlobalSortField.NAME -> a.title.lowercase(Locale.US).compareTo(b.title.lowercase(Locale.US))
            GlobalSortField.SIZE -> a.sizeSortValue.compareTo(b.sizeSortValue)
            GlobalSortField.TYPE -> a.typeLabel.lowercase(Locale.US).compareTo(b.typeLabel.lowercase(Locale.US))
        }
        val directed = if (config.sortDirection == GlobalSortDirection.DESCENDING) -primary else primary
        if (directed != 0) directed
        else a.title.lowercase(Locale.US).compareTo(b.title.lowercase(Locale.US))
    }

    return GlobalDisplayResult(
        visibleItems = filtered.sortedWith(comparator),
        totalInputCount = items.size,
        hiddenCount = hiddenCount
    )
}

fun formatShortEpochDate(epochMs: Long): String {
    if (epochMs <= 0L) return "—"
    return SimpleDateFormat("MMM dd, yyyy", Locale.US).format(Date(epochMs))
}
