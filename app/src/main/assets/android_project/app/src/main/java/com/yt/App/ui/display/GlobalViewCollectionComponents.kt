package com.yt.App.ui.display

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.yt.App.media.SafeMediaImportManager
import com.yt.App.ui.theme.YtTheme

val ViewTeal: Color @Composable get() = YtTheme.colors.primary
val ViewTealBright: Color @Composable get() = YtTheme.colors.primaryBright
val ViewTealTint: Color @Composable get() = YtTheme.colors.selectedBg
val ViewGray: Color @Composable get() = YtTheme.colors.textMuted
val ViewCardDark: Color @Composable get() = YtTheme.colors.surface
val ViewSurfaceDark: Color @Composable get() = YtTheme.colors.background
val ViewBorderDark: Color @Composable get() = YtTheme.colors.border
val ViewTextLight: Color @Composable get() = YtTheme.colors.onSurface

fun GlobalViewMode.icon(): ImageVector = when (this) {
    GlobalViewMode.LIST -> Icons.AutoMirrored.Filled.ViewList
    GlobalViewMode.GRID -> Icons.Default.GridView
    GlobalViewMode.DETAILED_LIST -> Icons.AutoMirrored.Filled.FormatListBulleted
    GlobalViewMode.SMALL_THUMBNAIL -> Icons.Default.Apps
    GlobalViewMode.LARGE_THUMBNAIL -> Icons.Default.PhotoSizeSelectLarge
}

@Composable
fun rememberSectionDisplayConfig(
    sectionKey: String,
    defaultViewMode: GlobalViewMode = GlobalViewMode.LIST,
    defaultSortField: GlobalSortField = GlobalSortField.DATE,
    defaultSortDirection: GlobalSortDirection = GlobalSortDirection.DESCENDING
): State<SectionDisplayConfig> {
    val context = LocalContext.current
    val flow = remember(sectionKey, defaultViewMode, defaultSortField, defaultSortDirection) {
        GlobalDisplayStore.observeSection(
            context = context,
            sectionKey = sectionKey,
            defaultViewMode = defaultViewMode,
            defaultSortField = defaultSortField,
            defaultSortDirection = defaultSortDirection
        )
    }
    return flow.collectAsState()
}

/**
 * Compact organized Global View Switcher, Sort Dropdown, Hidden Files Toggle & Multi-Select Toolbar
 * ready to drop into every YT Section & Subsection.
 */
@Composable
fun GlobalSectionToolbar(
    sectionKey: String,
    sectionTitle: String,
    config: SectionDisplayConfig,
    visibleCount: Int,
    hiddenCount: Int,
    modifier: Modifier = Modifier,
    allowMultiSelect: Boolean = true,
    multiSelectActive: Boolean = false,
    selectedCount: Int = 0,
    onToggleMultiSelect: (() -> Unit)? = null,
    onSelectAll: (() -> Unit)? = null,
    onClearSelection: (() -> Unit)? = null,
    onBulkHideOrUnhide: ((hide: Boolean) -> Unit)? = null,
    onBulkDelete: (() -> Unit)? = null,
    onBulkExport: (() -> Unit)? = null,
    extraActions: (@Composable RowScope.() -> Unit)? = null
) {
    val context = LocalContext.current
    var showSettingsModal by remember { mutableStateOf(false) }
    var showSortDropdown by remember { mutableStateOf(false) }

    if (showSettingsModal) {
        GlobalViewSettingsDialog(
            sectionKey = sectionKey,
            sectionTitle = sectionTitle,
            config = config,
            hiddenCount = hiddenCount,
            onDismiss = { showSettingsModal = false }
        )
    }

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, YtTheme.colors.border),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(horizontal = 10.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // View Mode Switcher Trigger Button (Teal Green Active)
                Surface(
                    color = ViewTealTint,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, ViewTealBright.copy(alpha = 0.65f)),
                    modifier = Modifier.clickable { showSettingsModal = true }
                ) {
                    Row(
                        Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(config.viewMode.icon(), contentDescription = "View Mode", tint = ViewTealBright, modifier = Modifier.size(16.dp))
                        Text(config.viewMode.shortLabel, color = ViewTealBright, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        Icon(Icons.Default.ArrowDropDown, contentDescription = null, tint = ViewTealBright, modifier = Modifier.size(16.dp))
                    }
                }

                // Inline Quick 5-Mode Icon Strip (Instant single-tap switching)
                Surface(
                    color = MaterialTheme.colorScheme.background,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
                ) {
                    Row(
                        Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        GlobalViewMode.values().forEach { vm ->
                            val selected = config.viewMode == vm
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(if (selected) ViewTeal.copy(alpha = 0.24f) else Color.Transparent)
                                    .clickable { GlobalDisplayStore.setViewMode(context, sectionKey, vm) }
                                    .padding(6.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    vm.icon(),
                                    contentDescription = vm.label,
                                    tint = if (selected) ViewTealBright else ViewGray,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }

                // Sort Dropdown Button
                Box {
                    Surface(
                        color = MaterialTheme.colorScheme.background,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, ViewTeal.copy(alpha = 0.45f)),
                        modifier = Modifier.clickable { showSortDropdown = true }
                    ) {
                        Row(
                            Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Sort, contentDescription = "Sort", tint = ViewTealBright, modifier = Modifier.size(15.dp))
                            Text(
                                "${config.sortField.label} ${if (config.sortDirection == GlobalSortDirection.ASCENDING) "↑" else "↓"}",
                                color = MaterialTheme.colorScheme.onSurface,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    DropdownMenu(
                        expanded = showSortDropdown,
                        onDismissRequest = { showSortDropdown = false }
                    ) {
                        GlobalSortPreset.values().forEach { preset ->
                            val isSel = config.sortField == preset.field && config.sortDirection == preset.direction
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        preset.label,
                                        color = if (isSel) ViewTealBright else MaterialTheme.colorScheme.onSurface,
                                        fontWeight = if (isSel) FontWeight.Bold else FontWeight.Normal,
                                        fontSize = 12.sp
                                    )
                                },
                                leadingIcon = {
                                    RadioButton(
                                        selected = isSel,
                                        onClick = null,
                                        colors = RadioButtonDefaults.colors(
                                            selectedColor = ViewTealBright,
                                            unselectedColor = ViewGray
                                        )
                                    )
                                },
                                onClick = {
                                    GlobalDisplayStore.setSortPreset(context, sectionKey, preset)
                                    showSortDropdown = false
                                }
                            )
                        }
                    }
                }

                // Show Hidden Files Quick Toggle Pill
                Surface(
                    color = if (config.showHiddenFiles) ViewTealTint else MaterialTheme.colorScheme.background,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(
                        1.dp,
                        if (config.showHiddenFiles) ViewTealBright else MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)
                    ),
                    modifier = Modifier.clickable {
                        GlobalDisplayStore.setShowHiddenFiles(context, sectionKey, !config.showHiddenFiles)
                    }
                ) {
                    Row(
                        Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            if (config.showHiddenFiles) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                            contentDescription = "Show Hidden Files",
                            tint = if (config.showHiddenFiles) ViewTealBright else ViewGray,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            if (hiddenCount > 0) "Hidden ($hiddenCount)" else "Hidden",
                            color = if (config.showHiddenFiles) ViewTealBright else ViewGray,
                            fontSize = 11.sp,
                            fontWeight = if (config.showHiddenFiles) FontWeight.Bold else FontWeight.Medium
                        )
                    }
                }

                // Multi-Select Toggle Button
                if (allowMultiSelect && onToggleMultiSelect != null) {
                    Surface(
                        color = if (multiSelectActive) ViewTealTint else MaterialTheme.colorScheme.background,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(
                            1.dp,
                            if (multiSelectActive) ViewTealBright else MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)
                        ),
                        modifier = Modifier.clickable { onToggleMultiSelect() }
                    ) {
                        Row(
                            Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                Icons.Default.Checklist,
                                contentDescription = "Multi-Select",
                                tint = if (multiSelectActive) ViewTealBright else ViewGray,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                if (multiSelectActive) "Done ($selectedCount)" else "Select",
                                color = if (multiSelectActive) ViewTealBright else MaterialTheme.colorScheme.onSurface,
                                fontSize = 11.sp,
                                fontWeight = if (multiSelectActive) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    }
                }

                // Full Settings Sheet Button
                IconButton(
                    onClick = { showSettingsModal = true },
                    modifier = Modifier.size(30.dp)
                ) {
                    Icon(Icons.Default.Tune, contentDescription = "Display Settings", tint = ViewTealBright, modifier = Modifier.size(17.dp))
                }

                if (extraActions != null) {
                    extraActions()
                }
            }

            // Status summary line + Multi-Select Bulk Action Bar
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    buildString {
                        append("$visibleCount items")
                        if (hiddenCount > 0 && !config.showHiddenFiles) append(" · $hiddenCount hidden")
                        append(" · ${config.sortPreset().label}")
                    },
                    color = ViewGray,
                    fontSize = 10.sp
                )
            }

            AnimatedVisibility(visible = multiSelectActive) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "$selectedCount selected",
                        color = ViewTealBright,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                    if (onSelectAll != null) {
                        OutlinedButton(
                            onClick = onSelectAll,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                        ) { Text("Select All", fontSize = 11.sp) }
                    }
                    if (onClearSelection != null) {
                        OutlinedButton(
                            onClick = onClearSelection,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                        ) { Text("Clear", fontSize = 11.sp) }
                    }
                    if (onBulkHideOrUnhide != null && selectedCount > 0) {
                        OutlinedButton(
                            onClick = { onBulkHideOrUnhide(!config.showHiddenFiles) },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Icon(
                                if (config.showHiddenFiles) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                contentDescription = null,
                                tint = ViewTealBright,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(if (config.showHiddenFiles) "Unhide" else "Hide", color = ViewTealBright, fontSize = 11.sp)
                        }
                    }
                    if (onBulkExport != null && selectedCount > 0) {
                        OutlinedButton(
                            onClick = onBulkExport,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Icon(Icons.Default.Share, contentDescription = null, tint = ViewTealBright, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Export", color = ViewTealBright, fontSize = 11.sp)
                        }
                    }
                    if (onBulkDelete != null && selectedCount > 0) {
                        OutlinedButton(
                            onClick = onBulkDelete,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Icon(Icons.Default.Delete, contentDescription = null, tint = Color(0xFFEF4444), modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Delete", color = Color(0xFFEF4444), fontSize = 11.sp)
                        }
                    }
                }
            }
        }
    }
}

/**
 * Full File-Manager-inspired View Switcher, Sort Dropdown, and Hidden Files Modal Dialog.
 * Implements:
 * - "View" section with 5 Radio Icons (List, Grid, Detailed List, Small Thumbnail, Large Thumbnail)
 * - Teal Green selected icon & radio button vs Gray unselected icon & radio button
 * - "Sort by" Dropdown (Date, Name, Size, Type) + Newest First / Oldest First / Ascending / Descending
 * - "Other settings" with persistent "Show hidden files" Switch
 */
@Composable
fun GlobalViewSettingsDialog(
    sectionKey: String,
    sectionTitle: String,
    config: SectionDisplayConfig,
    hiddenCount: Int,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var sortFieldDropdownExpanded by remember { mutableStateOf(false) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(1.dp, ViewTeal.copy(alpha = 0.55f)),
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            "View & Display Settings",
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            sectionTitle,
                            fontSize = 12.sp,
                            color = ViewTealBright,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    TextButton(onClick = { GlobalDisplayStore.resetSection(context, sectionKey) }) {
                        Text("Reset", color = ViewGray, fontSize = 12.sp)
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = ViewGray)
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))

                // 1. View Section (5 Radio Options)
                Text(
                    "View",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = ViewTealBright
                )

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    GlobalViewMode.values().forEach { mode ->
                        val selected = config.viewMode == mode
                        Surface(
                            color = if (selected) ViewTeal.copy(alpha = 0.14f) else Color.Transparent,
                            shape = RoundedCornerShape(10.dp),
                            border = if (selected) BorderStroke(1.dp, ViewTealBright.copy(alpha = 0.55f)) else null,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { GlobalDisplayStore.setViewMode(context, sectionKey, mode) }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    mode.icon(),
                                    contentDescription = mode.label,
                                    tint = if (selected) ViewTealBright else ViewGray,
                                    modifier = Modifier.size(22.dp)
                                )
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        mode.label,
                                        fontSize = 14.sp,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (selected) ViewTealBright else MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        mode.amharicLabel,
                                        fontSize = 11.sp,
                                        color = ViewGray
                                    )
                                }
                                RadioButton(
                                    selected = selected,
                                    onClick = { GlobalDisplayStore.setViewMode(context, sectionKey, mode) },
                                    colors = RadioButtonDefaults.colors(
                                        selectedColor = ViewTealBright,
                                        unselectedColor = ViewGray
                                    )
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))

                // 2. Sort by Section
                Text(
                    "Sort by",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = ViewTealBright
                )

                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(Modifier.weight(1f)) {
                        OutlinedButton(
                            onClick = { sortFieldDropdownExpanded = true },
                            border = BorderStroke(1.dp, ViewTealBright.copy(alpha = 0.55f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Sort, contentDescription = null, tint = ViewTealBright, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                "${config.sortField.label} (${config.sortField.amharicLabel})",
                                color = MaterialTheme.colorScheme.onSurface,
                                fontSize = 13.sp,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(Icons.Default.ArrowDropDown, contentDescription = null, tint = ViewTealBright)
                        }
                        DropdownMenu(
                            expanded = sortFieldDropdownExpanded,
                            onDismissRequest = { sortFieldDropdownExpanded = false }
                        ) {
                            GlobalSortField.values().forEach { sf ->
                                val isSel = config.sortField == sf
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            "${sf.label} (${sf.amharicLabel})",
                                            color = if (isSel) ViewTealBright else MaterialTheme.colorScheme.onSurface,
                                            fontWeight = if (isSel) FontWeight.Bold else FontWeight.Normal
                                        )
                                    },
                                    leadingIcon = {
                                        RadioButton(
                                            selected = isSel,
                                            onClick = null,
                                            colors = RadioButtonDefaults.colors(
                                                selectedColor = ViewTealBright,
                                                unselectedColor = ViewGray
                                            )
                                        )
                                    },
                                    onClick = {
                                        val defaultDir = if (sf == GlobalSortField.DATE || sf == GlobalSortField.SIZE) {
                                            GlobalSortDirection.DESCENDING
                                        } else {
                                            GlobalSortDirection.ASCENDING
                                        }
                                        GlobalDisplayStore.setSort(context, sectionKey, sf, defaultDir)
                                        sortFieldDropdownExpanded = false
                                    }
                                )
                            }
                        }
                    }
                }

                // Direction Pills (Newest First / Oldest First / Ascending / Descending)
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(GlobalSortDirection.DESCENDING, GlobalSortDirection.ASCENDING).forEach { dir ->
                        val isSelected = config.sortDirection == dir
                        FilterChip(
                            selected = isSelected,
                            onClick = {
                                GlobalDisplayStore.setSort(context, sectionKey, config.sortField, dir)
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ViewTeal.copy(alpha = 0.22f),
                                selectedLabelColor = ViewTealBright
                            ),
                            leadingIcon = {
                                Icon(
                                    if (dir == GlobalSortDirection.ASCENDING) Icons.Default.ArrowUpward else Icons.Default.ArrowDownward,
                                    contentDescription = null,
                                    tint = if (isSelected) ViewTealBright else ViewGray,
                                    modifier = Modifier.size(15.dp)
                                )
                            },
                            label = {
                                Text(
                                    dir.labelFor(config.sortField),
                                    fontSize = 11.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                )
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))

                // 3. Other Settings: Show Hidden Files Toggle
                Text(
                    "Other settings",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = ViewTealBright
                )

                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable {
                            GlobalDisplayStore.setShowHiddenFiles(context, sectionKey, !config.showHiddenFiles)
                        }
                        .padding(vertical = 6.dp, horizontal = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            if (config.showHiddenFiles) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                            contentDescription = "Show Hidden Files",
                            tint = if (config.showHiddenFiles) ViewTealBright else ViewGray,
                            modifier = Modifier.size(22.dp)
                        )
                        Column {
                            Text(
                                "Show hidden files",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                if (hiddenCount > 0) "$hiddenCount hidden item(s) in this section" else "Reveal hidden items & .dot entries",
                                fontSize = 11.sp,
                                color = ViewGray
                            )
                        }
                    }
                    Switch(
                        checked = config.showHiddenFiles,
                        onCheckedChange = {
                            GlobalDisplayStore.setShowHiddenFiles(context, sectionKey, it)
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = YtTheme.colors.onPrimary,
                            checkedTrackColor = ViewTeal,
                            uncheckedThumbColor = ViewGray,
                            uncheckedTrackColor = MaterialTheme.colorScheme.background
                        )
                    )
                }

                Button(
                    onClick = onDismiss,
                    colors = ButtonDefaults.buttonColors(containerColor = ViewTeal, contentColor = YtTheme.colors.onPrimary),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Apply View", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun SafeThumbnailBitmap(
    imagePath: String?,
    fallbackType: String,
    modifier: Modifier = Modifier,
    maxDimPx: Int = 640
) {
    val context = LocalContext.current
    val clean = imagePath?.trim().orEmpty()
    if (clean.isNotEmpty()) {
        var bmp by remember(clean) { mutableStateOf<Bitmap?>(null) }
        var failed by remember(clean) { mutableStateOf(false) }
        LaunchedEffect(clean) {
            failed = false
            SafeMediaImportManager.decodeBitmapSafely(context, clean, maxDimPx = maxDimPx)
                .onSuccess { bmp = it }
                .onFailure { failed = true }
        }
        val loaded = bmp
        Box(
            modifier = modifier.background(Color.Black),
            contentAlignment = Alignment.Center
        ) {
            when {
                loaded != null -> Image(
                    bitmap = loaded.asImageBitmap(),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
                failed -> Icon(
                    Icons.Default.BrokenImage,
                    contentDescription = null,
                    tint = Color(0xFFE07A7A),
                    modifier = Modifier.size(22.dp)
                )
                else -> CircularProgressIndicator(
                    strokeWidth = 2.dp,
                    color = ViewTealBright,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    } else {
        val icon = when {
            fallbackType.contains("pdf", true) -> Icons.Default.PictureAsPdf
            fallbackType.contains("video", true) -> Icons.Default.Movie
            fallbackType.contains("audio", true) || fallbackType.contains("record", true) -> Icons.Default.GraphicEq
            fallbackType.contains("calc", true) -> Icons.Default.Calculate
            fallbackType.contains("bank", true) || fallbackType.contains("sav", true) || fallbackType.contains("finance", true) -> Icons.Default.AccountBalance
            fallbackType.contains("vault", true) -> Icons.Default.Badge
            fallbackType.contains("gym", true) || fallbackType.contains("fit", true) -> Icons.Default.FitnessCenter
            fallbackType.contains("recipe", true) || fallbackType.contains("cook", true) || fallbackType.contains("kitchen", true) -> Icons.Default.Restaurant
            fallbackType.contains("cad", true) || fallbackType.contains("plan", true) || fallbackType.contains("survey", true) -> Icons.Default.Architecture
            fallbackType.contains("email", true) -> Icons.Default.Email
            fallbackType.contains("shop", true) -> Icons.Default.ShoppingBag
            fallbackType.contains("groc", true) -> Icons.Default.ShoppingBasket
            fallbackType.contains("sched", true) || fallbackType.contains("track", true) -> Icons.Default.CalendarMonth
            fallbackType.contains("person", true) || fallbackType.contains("astro", true) -> Icons.Default.Star
            fallbackType.contains("rem", true) || fallbackType.contains("notif", true) -> Icons.Default.Notifications
            fallbackType.contains("set", true) -> Icons.Default.Settings
            fallbackType.contains("zoning", true) || fallbackType.contains("map", true) -> Icons.Default.Map
            fallbackType.contains("val", true) || fallbackType.contains("land", true) || fallbackType.contains("check", true) -> Icons.Default.Apartment
            fallbackType.contains("site", true) -> Icons.Default.Explore
            fallbackType.contains("princ", true) -> Icons.Default.SwapHoriz
            fallbackType.contains("table", true) -> Icons.Default.Layers
            else -> Icons.Default.FolderOpen
        }
        Box(
            modifier = modifier.background(ViewTealTint.copy(alpha = 0.42f)),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, ViewTealBright.copy(alpha = 0.35f)),
                modifier = Modifier.size(48.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(icon, contentDescription = null, tint = ViewTealBright, modifier = Modifier.size(26.dp))
                }
            }
        }
    }
}

/**
 * Multi-mode responsive Collection Renderer supporting ALL 5 View Modes:
 * - List View
 * - Grid View
 * - Detailed List View
 * - Small Thumbnail View
 * - Large Thumbnail View
 * Works safely both as standalone full-weight Lazy containers (scrollable = true) and embedded
 * inside outer LazyColumns (scrollable = false) with zero nested-scroll exceptions.
 */
@Composable
fun <T> GlobalCollectionContainer(
    result: GlobalDisplayResult<T>,
    config: SectionDisplayConfig,
    modifier: Modifier = Modifier,
    scrollable: Boolean = true,
    isLoading: Boolean = false,
    emptyTitle: String = "No items in this section",
    emptySubtitle: String = "Add a new item or clear search filters.",
    multiSelectActive: Boolean = false,
    selectedIds: Set<String> = emptySet(),
    onToggleSelect: ((GlobalDisplayItem<T>) -> Unit)? = null,
    onItemClick: ((GlobalDisplayItem<T>) -> Unit)? = null,
    onImageClick: ((GlobalDisplayItem<T>) -> Unit)? = null,
    onEdit: ((GlobalDisplayItem<T>) -> Unit)? = null,
    onDelete: ((GlobalDisplayItem<T>) -> Unit)? = null,
    onToggleHidden: ((GlobalDisplayItem<T>) -> Unit)? = null,
    onShowHiddenClick: (() -> Unit)? = null,
    customRowActions: (@Composable RowScope.(GlobalDisplayItem<T>) -> Unit)? = null
) {
    if (isLoading) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .padding(vertical = 32.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                CircularProgressIndicator(color = ViewTealBright, modifier = Modifier.size(30.dp))
                Text("Loading items...", color = ViewGray, fontSize = 12.sp)
            }
        }
        return
    }

    val itemsList = result.visibleItems
    if (itemsList.isEmpty()) {
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
            modifier = modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Default.Inbox, contentDescription = null, tint = ViewGray, modifier = Modifier.size(36.dp))
                Text(emptyTitle, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface, fontSize = 14.sp)
                Text(
                    if (result.hiddenCount > 0 && !config.showHiddenFiles) {
                        "${result.hiddenCount} hidden item(s) concealed. Toggle 'Show hidden files' to view them."
                    } else emptySubtitle,
                    color = ViewGray,
                    fontSize = 12.sp
                )
                if (result.hiddenCount > 0 && !config.showHiddenFiles && onShowHiddenClick != null) {
                    OutlinedButton(onClick = onShowHiddenClick) {
                        Icon(Icons.Default.Visibility, contentDescription = null, tint = ViewTealBright, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Show ${result.hiddenCount} Hidden", color = ViewTealBright, fontSize = 12.sp)
                    }
                }
            }
        }
        return
    }

    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val widthDp = maxWidth
        val gridCols = when {
            widthDp >= 840.dp -> 4
            widthDp >= 560.dp -> 3
            else -> 2
        }
        val smallThumbCols = when {
            widthDp >= 840.dp -> 5
            widthDp >= 560.dp -> 4
            else -> 3
        }
        val largeThumbCols = when {
            widthDp >= 720.dp -> 2
            else -> 1
        }

        AnimatedContent(
            targetState = config.viewMode,
            transitionSpec = { fadeIn(tween(160)).togetherWith(fadeOut(tween(120))) },
            label = "GlobalViewModeTransition"
        ) { viewMode ->
            if (scrollable) {
                when (viewMode) {
                    GlobalViewMode.LIST, GlobalViewMode.DETAILED_LIST -> {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(itemsList, key = { it.id }) { item ->
                                GlobalDisplayItemCard(
                                    item = item,
                                    viewMode = viewMode,
                                    multiSelectActive = multiSelectActive,
                                    selected = selectedIds.contains(item.id),
                                    onToggleSelect = onToggleSelect,
                                    onItemClick = onItemClick,
                                    onImageClick = onImageClick,
                                    onEdit = onEdit,
                                    onDelete = onDelete,
                                    onToggleHidden = onToggleHidden,
                                    customRowActions = customRowActions
                                )
                            }
                        }
                    }
                    GlobalViewMode.GRID, GlobalViewMode.SMALL_THUMBNAIL, GlobalViewMode.LARGE_THUMBNAIL -> {
                        val cols = when (viewMode) {
                            GlobalViewMode.GRID -> gridCols
                            GlobalViewMode.SMALL_THUMBNAIL -> smallThumbCols
                            else -> largeThumbCols
                        }
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(cols),
                            modifier = Modifier.fillMaxSize(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(itemsList, key = { it.id }) { item ->
                                GlobalDisplayItemCard(
                                    item = item,
                                    viewMode = viewMode,
                                    multiSelectActive = multiSelectActive,
                                    selected = selectedIds.contains(item.id),
                                    onToggleSelect = onToggleSelect,
                                    onItemClick = onItemClick,
                                    onImageClick = onImageClick,
                                    onEdit = onEdit,
                                    onDelete = onDelete,
                                    onToggleHidden = onToggleHidden,
                                    customRowActions = customRowActions
                                )
                            }
                        }
                    }
                }
            } else {
                val cols = when (viewMode) {
                    GlobalViewMode.LIST, GlobalViewMode.DETAILED_LIST -> 1
                    GlobalViewMode.GRID -> gridCols
                    GlobalViewMode.SMALL_THUMBNAIL -> smallThumbCols
                    GlobalViewMode.LARGE_THUMBNAIL -> largeThumbCols
                }
                if (cols <= 1) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        itemsList.forEach { item ->
                            key(item.id) {
                                GlobalDisplayItemCard(
                                    item = item,
                                    viewMode = viewMode,
                                    multiSelectActive = multiSelectActive,
                                    selected = selectedIds.contains(item.id),
                                    onToggleSelect = onToggleSelect,
                                    onItemClick = onItemClick,
                                    onImageClick = onImageClick,
                                    onEdit = onEdit,
                                    onDelete = onDelete,
                                    onToggleHidden = onToggleHidden,
                                    customRowActions = customRowActions
                                )
                            }
                        }
                    }
                } else {
                    val rows = remember(itemsList, cols) { itemsList.chunked(cols) }
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        rows.forEach { rowItems ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                rowItems.forEach { item ->
                                    Box(Modifier.weight(1f)) {
                                        GlobalDisplayItemCard(
                                            item = item,
                                            viewMode = viewMode,
                                            multiSelectActive = multiSelectActive,
                                            selected = selectedIds.contains(item.id),
                                            onToggleSelect = onToggleSelect,
                                            onItemClick = onItemClick,
                                            onImageClick = onImageClick,
                                            onEdit = onEdit,
                                            onDelete = onDelete,
                                            onToggleHidden = onToggleHidden,
                                            customRowActions = customRowActions
                                        )
                                    }
                                }
                                repeat(cols - rowItems.size) {
                                    Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun <T> GlobalDisplayItemCard(
    item: GlobalDisplayItem<T>,
    viewMode: GlobalViewMode,
    multiSelectActive: Boolean,
    selected: Boolean,
    onToggleSelect: ((GlobalDisplayItem<T>) -> Unit)?,
    onItemClick: ((GlobalDisplayItem<T>) -> Unit)?,
    onImageClick: ((GlobalDisplayItem<T>) -> Unit)?,
    onEdit: ((GlobalDisplayItem<T>) -> Unit)?,
    onDelete: ((GlobalDisplayItem<T>) -> Unit)?,
    onToggleHidden: ((GlobalDisplayItem<T>) -> Unit)?,
    customRowActions: (@Composable RowScope.(GlobalDisplayItem<T>) -> Unit)?
) {
    val borderColor = when {
        selected -> ViewTealBright
        item.isHighlighted -> ViewTealBright.copy(alpha = 0.7f)
        item.isHiddenFlagged -> Color(0xFFF59E0B).copy(alpha = 0.55f)
        else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.75f)
    }
    val containerColor = when {
        selected -> ViewTealTint
        item.isHiddenFlagged -> MaterialTheme.colorScheme.surface.copy(alpha = 0.78f)
        else -> MaterialTheme.colorScheme.surface
    }

    val handleCardClick = {
        if (multiSelectActive && onToggleSelect != null) {
            onToggleSelect(item)
        } else {
            onItemClick?.invoke(item)
        }
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = containerColor),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(if (selected) 1.5.dp else 1.dp, borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = (multiSelectActive && onToggleSelect != null) || onItemClick != null) {
                handleCardClick()
            }
    ) {
        when (viewMode) {
            GlobalViewMode.LIST -> {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (multiSelectActive && onToggleSelect != null) {
                        Checkbox(
                            checked = selected,
                            onCheckedChange = { onToggleSelect(item) },
                            colors = CheckboxDefaults.colors(checkedColor = ViewTealBright)
                        )
                    }
                    SafeThumbnailBitmap(
                        imagePath = item.imagePath,
                        fallbackType = item.typeLabel,
                        maxDimPx = 280,
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(enabled = !item.imagePath.isNullOrBlank() && onImageClick != null) {
                                onImageClick?.invoke(item)
                            }
                    )
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                item.title,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.onSurface,
                                textDecoration = if (item.isChecked) TextDecoration.LineThrough else TextDecoration.None,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            if (item.isHiddenFlagged) {
                                Text("HIDDEN", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = Color(0xFFF59E0B))
                            }
                        }
                        if (item.subtitle.isNotBlank()) {
                            Text(
                                item.subtitle,
                                fontSize = 11.sp,
                                color = ViewGray,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    if (customRowActions != null) {
                        customRowActions(item)
                    }
                    if (onToggleHidden != null) {
                        IconButton(onClick = { onToggleHidden(item) }, modifier = Modifier.size(30.dp)) {
                            Icon(
                                if (item.isHiddenFlagged) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                contentDescription = if (item.isHiddenFlagged) "Unhide" else "Hide",
                                tint = ViewGray,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                    if (onEdit != null) {
                        IconButton(onClick = { onEdit(item) }, modifier = Modifier.size(30.dp)) {
                            Icon(Icons.Default.Edit, contentDescription = "Edit", tint = ViewTealBright, modifier = Modifier.size(17.dp))
                        }
                    }
                    if (onDelete != null) {
                        IconButton(onClick = { onDelete(item) }, modifier = Modifier.size(30.dp)) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete", tint = Color(0xFFEF4444), modifier = Modifier.size(17.dp))
                        }
                    }
                }
            }

            GlobalViewMode.DETAILED_LIST -> {
                Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (multiSelectActive && onToggleSelect != null) {
                            Checkbox(
                                checked = selected,
                                onCheckedChange = { onToggleSelect(item) },
                                colors = CheckboxDefaults.colors(checkedColor = ViewTealBright)
                            )
                        }
                        SafeThumbnailBitmap(
                            imagePath = item.imagePath,
                            fallbackType = item.typeLabel,
                            maxDimPx = 420,
                            modifier = Modifier
                                .size(62.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable(enabled = !item.imagePath.isNullOrBlank() && onImageClick != null) {
                                    onImageClick?.invoke(item)
                                }
                        )
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                if (item.typeLabel.isNotBlank()) {
                                    Surface(color = ViewTealTint, shape = RoundedCornerShape(5.dp)) {
                                        Text(
                                            item.typeLabel,
                                            color = ViewTealBright,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                if (item.isHiddenFlagged) {
                                    Surface(color = YtTheme.colors.warningContainer, shape = RoundedCornerShape(5.dp)) {
                                        Text(
                                            "HIDDEN",
                                            color = YtTheme.colors.warning,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                            Text(
                                item.title,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = MaterialTheme.colorScheme.onSurface,
                                textDecoration = if (item.isChecked) TextDecoration.LineThrough else TextDecoration.None
                            )
                            if (item.subtitle.isNotBlank()) {
                                Text(item.subtitle, fontSize = 12.sp, color = ViewGray, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }

                    // Full Metadata Strip (Date · Size · Badge)
                    Surface(
                        color = MaterialTheme.colorScheme.background,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                    ) {
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                listOfNotNull(
                                    item.dateLabel.takeIf { it.isNotBlank() }?.let { "Date: $it" },
                                    item.sizeLabel.takeIf { it.isNotBlank() }?.let { "Size/Qty: $it" },
                                    item.badgeText?.takeIf { it.isNotBlank() }
                                ).joinToString("  ·  ").ifBlank { "Record #${item.id}" },
                                color = ViewGray,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (customRowActions != null) {
                            customRowActions(item)
                        }
                        if (onToggleHidden != null) {
                            OutlinedButton(
                                onClick = { onToggleHidden(item) },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                Icon(
                                    if (item.isHiddenFlagged) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                    contentDescription = null,
                                    tint = ViewTealBright,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(if (item.isHiddenFlagged) "Unhide" else "Hide", color = ViewTealBright, fontSize = 11.sp)
                            }
                        }
                        if (onEdit != null) {
                            OutlinedButton(
                                onClick = { onEdit(item) },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                Icon(Icons.Default.Edit, contentDescription = null, tint = ViewTealBright, modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Edit", color = MaterialTheme.colorScheme.onSurface, fontSize = 11.sp)
                            }
                        }
                        if (onDelete != null) {
                            OutlinedButton(
                                onClick = { onDelete(item) },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                Icon(Icons.Default.Delete, contentDescription = null, tint = Color(0xFFEF4444), modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Delete", color = Color(0xFFEF4444), fontSize = 11.sp)
                            }
                        }
                    }
                }
            }

            GlobalViewMode.GRID -> {
                Column(
                    Modifier.fillMaxWidth().padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(104.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(enabled = !item.imagePath.isNullOrBlank() && onImageClick != null) {
                                onImageClick?.invoke(item)
                            }
                    ) {
                        SafeThumbnailBitmap(
                            imagePath = item.imagePath,
                            fallbackType = item.typeLabel,
                            maxDimPx = 480,
                            modifier = Modifier.fillMaxSize()
                        )
                        if (multiSelectActive && onToggleSelect != null) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .padding(4.dp)
                                    .clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.65f))
                            ) {
                                Checkbox(
                                    checked = selected,
                                    onCheckedChange = { onToggleSelect(item) },
                                    colors = CheckboxDefaults.colors(checkedColor = ViewTealBright),
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                        }
                        if (item.isHiddenFlagged) {
                            Surface(
                                color = Color.Black.copy(alpha = 0.72f),
                                shape = RoundedCornerShape(5.dp),
                                modifier = Modifier.align(Alignment.TopEnd).padding(4.dp)
                            ) {
                                Text("HIDDEN", color = Color(0xFFF59E0B), fontSize = 9.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp))
                            }
                        }
                    }
                    Text(
                        item.title,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textDecoration = if (item.isChecked) TextDecoration.LineThrough else TextDecoration.None
                    )
                    Text(
                        item.sizeLabel.ifBlank { item.subtitle }.ifBlank { item.typeLabel },
                        color = ViewGray,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (customRowActions != null) customRowActions(item)
                        if (onToggleHidden != null) {
                            IconButton(onClick = { onToggleHidden(item) }, modifier = Modifier.size(28.dp)) {
                                Icon(
                                    if (item.isHiddenFlagged) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                    contentDescription = "Toggle Hide",
                                    tint = ViewGray,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        }
                        if (onEdit != null) {
                            IconButton(onClick = { onEdit(item) }, modifier = Modifier.size(28.dp)) {
                                Icon(Icons.Default.Edit, contentDescription = "Edit", tint = ViewTealBright, modifier = Modifier.size(15.dp))
                            }
                        }
                        if (onDelete != null) {
                            IconButton(onClick = { onDelete(item) }, modifier = Modifier.size(28.dp)) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete", tint = Color(0xFFEF4444), modifier = Modifier.size(15.dp))
                            }
                        }
                    }
                }
            }

            GlobalViewMode.SMALL_THUMBNAIL -> {
                Column(
                    Modifier.fillMaxWidth().padding(7.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(70.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(enabled = !item.imagePath.isNullOrBlank() && onImageClick != null) {
                                onImageClick?.invoke(item)
                            }
                    ) {
                        SafeThumbnailBitmap(
                            imagePath = item.imagePath,
                            fallbackType = item.typeLabel,
                            maxDimPx = 320,
                            modifier = Modifier.fillMaxSize()
                        )
                        if (multiSelectActive && onToggleSelect != null) {
                            Checkbox(
                                checked = selected,
                                onCheckedChange = { onToggleSelect(item) },
                                colors = CheckboxDefaults.colors(checkedColor = ViewTealBright),
                                modifier = Modifier.align(Alignment.TopStart).size(24.dp)
                            )
                        }
                    }
                    Text(
                        item.title,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textDecoration = if (item.isChecked) TextDecoration.LineThrough else TextDecoration.None
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                        if (onEdit != null) {
                            IconButton(onClick = { onEdit(item) }, modifier = Modifier.size(24.dp)) {
                                Icon(Icons.Default.Edit, contentDescription = "Edit", tint = ViewTealBright, modifier = Modifier.size(13.dp))
                            }
                        }
                        if (onToggleHidden != null) {
                            IconButton(onClick = { onToggleHidden(item) }, modifier = Modifier.size(24.dp)) {
                                Icon(
                                    if (item.isHiddenFlagged) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                    contentDescription = "Hide",
                                    tint = ViewGray,
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                        }
                        if (onDelete != null) {
                            IconButton(onClick = { onDelete(item) }, modifier = Modifier.size(24.dp)) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete", tint = Color(0xFFEF4444), modifier = Modifier.size(13.dp))
                            }
                        }
                    }
                }
            }

            GlobalViewMode.LARGE_THUMBNAIL -> {
                Column(
                    Modifier.fillMaxWidth().padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 170.dp, max = 240.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(enabled = !item.imagePath.isNullOrBlank() && onImageClick != null) {
                                onImageClick?.invoke(item)
                            }
                    ) {
                        SafeThumbnailBitmap(
                            imagePath = item.imagePath,
                            fallbackType = item.typeLabel,
                            maxDimPx = 1080,
                            modifier = Modifier.fillMaxSize()
                        )
                        if (multiSelectActive && onToggleSelect != null) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .padding(8.dp)
                                    .clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.7f))
                            ) {
                                Checkbox(
                                    checked = selected,
                                    onCheckedChange = { onToggleSelect(item) },
                                    colors = CheckboxDefaults.colors(checkedColor = ViewTealBright)
                                )
                            }
                        }
                        if (item.typeLabel.isNotBlank() || item.isHiddenFlagged) {
                            Surface(
                                color = Color.Black.copy(alpha = 0.72f),
                                shape = RoundedCornerShape(6.dp),
                                modifier = Modifier.align(Alignment.TopEnd).padding(8.dp)
                            ) {
                                Text(
                                    if (item.isHiddenFlagged) "${item.typeLabel} · HIDDEN" else item.typeLabel,
                                    color = if (item.isHiddenFlagged) Color(0xFFF59E0B) else ViewTealBright,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }
                    Text(
                        item.title,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                        textDecoration = if (item.isChecked) TextDecoration.LineThrough else TextDecoration.None
                    )
                    val meta = listOfNotNull(
                        item.subtitle.takeIf { it.isNotBlank() },
                        item.sizeLabel.takeIf { it.isNotBlank() },
                        item.dateLabel.takeIf { it.isNotBlank() }
                    ).joinToString(" · ")
                    if (meta.isNotBlank()) {
                        Text(meta, color = ViewGray, fontSize = 12.sp)
                    }
                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (customRowActions != null) customRowActions(item)
                        if (!item.imagePath.isNullOrBlank() && onImageClick != null) {
                            OutlinedButton(
                                onClick = { onImageClick(item) },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                Icon(Icons.Default.ZoomIn, contentDescription = null, tint = ViewTealBright, modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Full", color = MaterialTheme.colorScheme.onSurface, fontSize = 11.sp)
                            }
                        }
                        if (onToggleHidden != null) {
                            OutlinedButton(
                                onClick = { onToggleHidden(item) },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                Icon(
                                    if (item.isHiddenFlagged) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                    contentDescription = null,
                                    tint = ViewTealBright,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(if (item.isHiddenFlagged) "Unhide" else "Hide", color = ViewTealBright, fontSize = 11.sp)
                            }
                        }
                        if (onEdit != null) {
                            OutlinedButton(
                                onClick = { onEdit(item) },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                Icon(Icons.Default.Edit, contentDescription = null, tint = ViewTealBright, modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Edit", color = MaterialTheme.colorScheme.onSurface, fontSize = 11.sp)
                            }
                        }
                        if (onDelete != null) {
                            OutlinedButton(
                                onClick = { onDelete(item) },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                Icon(Icons.Default.Delete, contentDescription = null, tint = Color(0xFFEF4444), modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Delete", color = Color(0xFFEF4444), fontSize = 11.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}
