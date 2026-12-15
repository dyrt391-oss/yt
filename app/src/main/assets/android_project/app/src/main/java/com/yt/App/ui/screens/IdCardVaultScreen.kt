package com.yt.App.ui.screens

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.yt.App.YtApplication
import com.yt.App.data.IdCardEntity
import com.yt.App.media.SafeMediaImportManager
import com.yt.App.ui.display.*
import com.yt.App.ui.theme.YtCard
import com.yt.App.ui.theme.YtEmptyState
import com.yt.App.ui.theme.YtTheme
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun IdCardVaultScreen(app: YtApplication) {
    val context = LocalContext.current
    val dao = app.database.ytDao()
    val scope = rememberCoroutineScope()
    val c = YtTheme.colors

    val cards by dao.observeIdCards().collectAsState(initial = emptyList())
    val displayConfig by rememberSectionDisplayConfig(
        sectionKey = "yibe_id_cards",
        defaultViewMode = GlobalViewMode.GRID,
        defaultSortField = GlobalSortField.DATE,
        defaultSortDirection = GlobalSortDirection.DESCENDING
    )

    var query by remember { mutableStateOf("") }
    var selectedCardId by remember { mutableStateOf<Long?>(null) }
    var editingCard by remember { mutableStateOf<IdCardEntity?>(null) }
    var showFormDialog by remember { mutableStateOf(false) }
    var deletingCard by remember { mutableStateOf<IdCardEntity?>(null) }
    var revealIdNumber by remember { mutableStateOf(false) }
    var statusMsg by remember { mutableStateOf<String?>(null) }

    var multiSelectActive by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf(emptySet<String>()) }
    var confirmBulkDelete by remember { mutableStateOf(false) }

    // Form fields
    var fFullName by remember { mutableStateOf("") }
    var fIdNumber by remember { mutableStateOf("") }
    var fIssueDate by remember { mutableStateOf("") }
    var fExpiryDate by remember { mutableStateOf("") }
    var fNotes by remember { mutableStateOf("") }
    var fFrontUri by remember { mutableStateOf<String?>(null) }
    var fBackUri by remember { mutableStateOf<String?>(null) }

    // Image Cropper state
    var pendingCropUri by remember { mutableStateOf<Uri?>(null) }
    var pendingCropSide by remember { mutableStateOf("front") } // "front" | "back"
    var pendingCropForDetailCard by remember { mutableStateOf<IdCardEntity?>(null) }
    var fullscreenPhotoPath by remember { mutableStateOf<String?>(null) }
    var fullscreenPhotoTitle by remember { mutableStateOf("") }

    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            pendingCropUri = uri
        }
    }

    val selectedCard = remember(cards, selectedCardId) {
        selectedCardId?.let { id -> cards.firstOrNull { it.id == id } }
    }

    fun openForm(existing: IdCardEntity?) {
        editingCard = existing
        if (existing == null) {
            fFullName = ""
            fIdNumber = ""
            fIssueDate = ""
            fExpiryDate = ""
            fNotes = ""
            fFrontUri = null
            fBackUri = null
        } else {
            fFullName = existing.fullName
            fIdNumber = existing.idNumber
            fIssueDate = existing.issueDate
            fExpiryDate = existing.expiryDate
            fNotes = existing.notes
            fFrontUri = existing.frontImageUri
            fBackUri = existing.backImageUri
        }
        showFormDialog = true
    }

    val filtered = remember(cards, query) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) cards
        else cards.filter {
            it.fullName.lowercase().contains(q) ||
                it.idNumber.lowercase().contains(q) ||
                it.notes.lowercase().contains(q) ||
                it.issueDate.lowercase().contains(q) ||
                it.expiryDate.lowercase().contains(q)
        }
    }

    val displayItems = remember(filtered) {
        filtered.map { card ->
            val fmtDate = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(card.updatedAt))
            val sideStatus = listOfNotNull(
                card.frontImageUri?.takeIf { it.isNotBlank() }?.let { "Front" },
                card.backImageUri?.takeIf { it.isNotBlank() }?.let { "Back" }
            ).joinToString(" + ").ifBlank { "No Photos" }
            GlobalDisplayItem(
                data = card,
                id = "idc_${card.id}",
                title = card.fullName.ifBlank { "Unnamed ID Card" },
                subtitle = listOfNotNull(
                    card.idNumber.takeIf { it.isNotBlank() }?.let { "ID#: $it" },
                    card.expiryDate.takeIf { it.isNotBlank() }?.let { "Exp: $it" },
                    sideStatus
                ).joinToString(" · "),
                typeLabel = "መታወቂያ",
                sizeLabel = sideStatus,
                sizeSortValue = ((if (!card.frontImageUri.isNullOrBlank()) 1 else 0) +
                    (if (!card.backImageUri.isNullOrBlank()) 1 else 0)).toDouble(),
                dateLabel = card.expiryDate.ifBlank { fmtDate },
                dateSortEpochMs = card.updatedAt,
                imagePath = card.frontImageUri?.takeIf { it.isNotBlank() }
                    ?: card.backImageUri?.takeIf { it.isNotBlank() }
            )
        }
    }

    val displayResult = remember(displayItems, displayConfig) {
        applyDisplayFilterAndSort(displayItems, displayConfig)
    }

    // Active Free-Crop Studio Dialog
    pendingCropUri?.let { srcUri ->
        val detailTarget = pendingCropForDetailCard
        val existingPath = when {
            detailTarget != null -> if (pendingCropSide == "front") detailTarget.frontImageUri else detailTarget.backImageUri
            else -> if (pendingCropSide == "front") fFrontUri else fBackUri
        }
        ImageCropEditorDialog(
            title = if (pendingCropSide == "front") "ID Card Front Photo" else "ID Card Back Photo",
            sourceUri = srcUri,
            existingOriginalPath = existingPath,
            subDir = "id_cards",
            prefix = pendingCropSide,
            onDismiss = {
                pendingCropUri = null
                pendingCropForDetailCard = null
            },
            onResult = { res ->
                val savedPath = res.savedFile.absolutePath
                if (detailTarget != null) {
                    val oldPath = if (pendingCropSide == "front") detailTarget.frontImageUri else detailTarget.backImageUri
                    if (!oldPath.isNullOrBlank() && oldPath != savedPath) {
                        SafeMediaImportManager.deleteManagedFileIfOwned(context, oldPath)
                    }
                    val updated = if (pendingCropSide == "front") {
                        detailTarget.copy(frontImageUri = savedPath, updatedAt = System.currentTimeMillis())
                    } else {
                        detailTarget.copy(backImageUri = savedPath, updatedAt = System.currentTimeMillis())
                    }
                    scope.launch { dao.upsertIdCard(updated) }
                } else {
                    if (pendingCropSide == "front") {
                        if (!fFrontUri.isNullOrBlank() && fFrontUri != savedPath) {
                            SafeMediaImportManager.deleteManagedFileIfOwned(context, fFrontUri)
                        }
                        fFrontUri = savedPath
                    } else {
                        if (!fBackUri.isNullOrBlank() && fBackUri != savedPath) {
                            SafeMediaImportManager.deleteManagedFileIfOwned(context, fBackUri)
                        }
                        fBackUri = savedPath
                    }
                }
                statusMsg = "Saved ${pendingCropSide.uppercase()} ID photo (${res.widthPx}×${res.heightPx}px)."
                pendingCropUri = null
                pendingCropForDetailCard = null
            }
        )
    }

    // Fullscreen Image Preview Dialog
    fullscreenPhotoPath?.let { photoPath ->
        var fullBmp by remember(photoPath) { mutableStateOf<Bitmap?>(null) }
        LaunchedEffect(photoPath) {
            fullBmp = SafeMediaImportManager.decodeBitmapSafely(context, photoPath, maxDimPx = 2400).getOrNull()
        }
        Dialog(
            onDismissRequest = { fullscreenPhotoPath = null },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                color = Color.Black,
                modifier = Modifier.fillMaxSize()
            ) {
                Column(Modifier.fillMaxSize().padding(12.dp)) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(fullscreenPhotoTitle, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        IconButton(onClick = { fullscreenPhotoPath = null }) {
                            Icon(Icons.Default.Close, contentDescription = "Close", tint = Color.White)
                        }
                    }
                    Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        fullBmp?.let { bmp ->
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = fullscreenPhotoTitle,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.fillMaxSize()
                            )
                        } ?: CircularProgressIndicator(color = c.primary)
                    }
                }
            }
        }
    }

    // Add / Edit Form Dialog
    if (showFormDialog) {
        AlertDialog(
            onDismissRequest = { showFormDialog = false },
            containerColor = c.surface,
            title = {
                Text(
                    if (editingCard == null) "Add ID Card (መታወቂያ)" else "Edit ID Card",
                    color = c.primaryBright,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = fFullName,
                        onValueChange = { fFullName = it },
                        label = { Text("Full Name / ሙሉ ስም *") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = fIdNumber,
                        onValueChange = { fIdNumber = it },
                        label = { Text("ID Number / የመታወቂያ ቁጥር *") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = fIssueDate,
                        onValueChange = { fIssueDate = it },
                        label = { Text("Issue Date / የተሰጠበት ቀን") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = fExpiryDate,
                        onValueChange = { fExpiryDate = it },
                        label = { Text("Expiry Date / የሚያበቃበት ቀን") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = fNotes,
                        onValueChange = { fNotes = it },
                        label = { Text("Notes (Kebele, Woreda, FIN)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    HorizontalDivider(color = c.border)
                    Text("Front & Back ID Card Photos", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = c.primary)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                pendingCropForDetailCard = null
                                pendingCropSide = "front"
                                imagePicker.launch(arrayOf("image/*"))
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.PhotoCamera, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (!fFrontUri.isNullOrBlank()) "Front ✓" else "Front Photo", fontSize = 11.sp)
                        }
                        OutlinedButton(
                            onClick = {
                                pendingCropForDetailCard = null
                                pendingCropSide = "back"
                                imagePicker.launch(arrayOf("image/*"))
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.PhotoCamera, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (!fBackUri.isNullOrBlank()) "Back ✓" else "Back Photo", fontSize = 11.sp)
                        }
                    }
                    if (!fFrontUri.isNullOrBlank() || !fBackUri.isNullOrBlank()) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (!fFrontUri.isNullOrBlank()) {
                                TextButton(onClick = { fFrontUri = null }, modifier = Modifier.weight(1f)) {
                                    Text("Clear Front", color = c.error, fontSize = 11.sp)
                                }
                            } else {
                                Spacer(Modifier.weight(1f))
                            }
                            if (!fBackUri.isNullOrBlank()) {
                                TextButton(onClick = { fBackUri = null }, modifier = Modifier.weight(1f)) {
                                    Text("Clear Back", color = c.error, fontSize = 11.sp)
                                }
                            } else {
                                Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (fFullName.isNotBlank() || fIdNumber.isNotBlank()) {
                        scope.launch {
                            val existing = editingCard
                            val record = IdCardEntity(
                                id = existing?.id ?: 0L,
                                fullName = fFullName.trim().ifBlank { "ID Card" },
                                idNumber = fIdNumber.trim(),
                                issueDate = fIssueDate.trim(),
                                expiryDate = fExpiryDate.trim(),
                                frontImageUri = fFrontUri,
                                backImageUri = fBackUri,
                                notes = fNotes.trim(),
                                updatedAt = System.currentTimeMillis()
                            )
                            val savedId = dao.upsertIdCard(record)
                            if (existing != null) selectedCardId = existing.id
                            else if (savedId > 0L) selectedCardId = savedId
                        }
                        showFormDialog = false
                    }
                }) { Text("Save ID Card") }
            },
            dismissButton = {
                TextButton(onClick = { showFormDialog = false }) { Text("Cancel") }
            }
        )
    }

    deletingCard?.let { target ->
        AlertDialog(
            onDismissRequest = { deletingCard = null },
            containerColor = c.surface,
            title = { Text("Delete ID Card?", color = c.error, fontWeight = FontWeight.Bold) },
            text = { Text("Permanently remove \"${target.fullName}\" and its stored photos?") },
            confirmButton = {
                Button(
                    onClick = {
                        scope.launch {
                            SafeMediaImportManager.deleteManagedFileIfOwned(context, target.frontImageUri)
                            SafeMediaImportManager.deleteManagedFileIfOwned(context, target.backImageUri)
                            dao.deleteIdCard(target)
                            if (selectedCardId == target.id) selectedCardId = null
                        }
                        deletingCard = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = c.error)
                ) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { deletingCard = null }) { Text("Cancel") } }
        )
    }

    if (confirmBulkDelete) {
        val targets = displayResult.visibleItems.filter { selectedIds.contains(it.id) }.map { it.data }
        AlertDialog(
            onDismissRequest = { confirmBulkDelete = false },
            title = { Text("Delete ${targets.size} ID Card(s)?") },
            text = { Text("Permanently delete the selected ID cards and their Front/Back photos?") },
            confirmButton = {
                Button(onClick = {
                    scope.launch {
                        targets.forEach { card ->
                            SafeMediaImportManager.deleteManagedFileIfOwned(context, card.frontImageUri)
                            SafeMediaImportManager.deleteManagedFileIfOwned(context, card.backImageUri)
                            dao.deleteIdCard(card)
                        }
                    }
                    selectedIds = emptySet()
                    multiSelectActive = false
                    confirmBulkDelete = false
                }) { Text("Delete All") }
            },
            dismissButton = { TextButton(onClick = { confirmBulkDelete = false }) { Text("Cancel") } }
        )
    }

    // Detail View vs Vault List View
    if (selectedCard != null) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(c.background)
                .verticalScroll(rememberScrollState())
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = { selectedCardId = null }) {
                    Icon(Icons.Default.ArrowBack, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("All ID Cards")
                }
                Row {
                    IconButton(onClick = { openForm(selectedCard) }) {
                        Icon(Icons.Default.Edit, contentDescription = "Edit", tint = c.primary)
                    }
                    IconButton(onClick = { deletingCard = selectedCard }) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete", tint = c.error)
                    }
                }
            }

            statusMsg?.let { Text(it, color = c.success, fontSize = 12.sp) }

            YtCard(highlighted = true) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(selectedCard.fullName, fontSize = 19.sp, fontWeight = FontWeight.Bold, color = c.primaryBright)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("ID Number / የመታወቂያ ቁጥር", fontSize = 11.sp, color = c.textMuted)
                            val shownId = when {
                                selectedCard.idNumber.isBlank() -> "Not set"
                                revealIdNumber -> selectedCard.idNumber
                                selectedCard.idNumber.length <= 4 -> "••••"
                                else -> "${selectedCard.idNumber.take(2)}••••${selectedCard.idNumber.takeLast(2)}"
                            }
                            Text(shownId, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = c.onSurface)
                        }
                        if (selectedCard.idNumber.isNotBlank()) {
                            IconButton(onClick = { revealIdNumber = !revealIdNumber }) {
                                Icon(
                                    if (revealIdNumber) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = "Toggle ID"
                                )
                            }
                            IconButton(onClick = {
                                app.crypto.copyToClipboard("ID Number", selectedCard.idNumber, isSensitive = true)
                                statusMsg = "ID number copied"
                            }) {
                                Icon(Icons.Default.ContentCopy, contentDescription = "Copy ID")
                            }
                        }
                    }
                    HorizontalDivider(color = c.border)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Column(Modifier.weight(1f)) {
                            Text("Issue Date", fontSize = 11.sp, color = c.textMuted)
                            Text(selectedCard.issueDate.ifBlank { "—" }, fontWeight = FontWeight.SemiBold, color = c.onSurface)
                        }
                        Column(Modifier.weight(1f)) {
                            Text("Expiry Date", fontSize = 11.sp, color = c.textMuted)
                            Text(selectedCard.expiryDate.ifBlank { "—" }, fontWeight = FontWeight.SemiBold, color = c.onSurface)
                        }
                    }
                    if (selectedCard.notes.isNotBlank()) {
                        HorizontalDivider(color = c.border)
                        Text("Notes: ${selectedCard.notes}", fontSize = 12.sp, color = c.textMuted)
                    }
                }
            }

            Text(
                "Front & Back ID Photos (ፊትና ጀርባ ፎቶዎች)",
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                color = c.primary
            )

            IdCardSidePhotoCard(
                sideLabel = "Front Side (ፊት ገፅ)",
                imagePath = selectedCard.frontImageUri,
                onPickOrReplace = {
                    pendingCropForDetailCard = selectedCard
                    pendingCropSide = "front"
                    imagePicker.launch(arrayOf("image/*"))
                },
                onReCrop = { path ->
                    pendingCropForDetailCard = selectedCard
                    pendingCropSide = "front"
                    pendingCropUri = Uri.fromFile(File(path))
                },
                onRemove = { path ->
                    SafeMediaImportManager.deleteManagedFileIfOwned(context, path)
                    scope.launch {
                        dao.upsertIdCard(selectedCard.copy(frontImageUri = null, updatedAt = System.currentTimeMillis()))
                    }
                },
                onViewFullscreen = { path ->
                    fullscreenPhotoTitle = "${selectedCard.fullName} — Front Side"
                    fullscreenPhotoPath = path
                }
            )

            IdCardSidePhotoCard(
                sideLabel = "Back Side (ጀርባ ገፅ)",
                imagePath = selectedCard.backImageUri,
                onPickOrReplace = {
                    pendingCropForDetailCard = selectedCard
                    pendingCropSide = "back"
                    imagePicker.launch(arrayOf("image/*"))
                },
                onReCrop = { path ->
                    pendingCropForDetailCard = selectedCard
                    pendingCropSide = "back"
                    pendingCropUri = Uri.fromFile(File(path))
                },
                onRemove = { path ->
                    SafeMediaImportManager.deleteManagedFileIfOwned(context, path)
                    scope.launch {
                        dao.upsertIdCard(selectedCard.copy(backImageUri = null, updatedAt = System.currentTimeMillis()))
                    }
                },
                onViewFullscreen = { path ->
                    fullscreenPhotoTitle = "${selectedCard.fullName} — Back Side"
                    fullscreenPhotoPath = path
                }
            )
        }
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.background)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text("መታወቂያ Vault (${cards.size})", fontWeight = FontWeight.Bold, fontSize = 18.sp, color = c.onBackground)
                Text("Screen-capture protected · Front & Back Free Crop", fontSize = 11.sp, color = c.primary)
            }
            Button(onClick = { openForm(null) }) {
                Icon(Icons.Default.Add, contentDescription = null)
                Spacer(Modifier.width(4.dp))
                Text("Add ID Card")
            }
        }

        statusMsg?.let { Text(it, color = c.success, fontSize = 12.sp) }

        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            label = { Text("Search name, ID number, expiry or notes...") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        GlobalSectionToolbar(
            sectionKey = "yibe_id_cards",
            sectionTitle = "Yibe · መታወቂያ",
            config = displayConfig,
            visibleCount = displayResult.visibleItems.size,
            hiddenCount = displayResult.hiddenCount,
            multiSelectActive = multiSelectActive,
            selectedCount = selectedIds.size,
            onToggleMultiSelect = {
                multiSelectActive = !multiSelectActive
                if (!multiSelectActive) selectedIds = emptySet()
            },
            onSelectAll = { selectedIds = displayResult.visibleItems.map { it.id }.toSet() },
            onClearSelection = { selectedIds = emptySet() },
            onBulkHideOrUnhide = { hide ->
                GlobalDisplayStore.setItemsHidden(context, "yibe_id_cards", selectedIds, hide)
                selectedIds = emptySet()
            },
            onBulkDelete = { if (selectedIds.isNotEmpty()) confirmBulkDelete = true }
        )

        if (cards.isEmpty()) {
            YtEmptyState(
                icon = Icons.Default.Badge,
                title = "No ID Cards Saved Yet",
                subtitle = "Tap 'Add ID Card' to store Kebele ID, National ID, or Passport details with Front & Back photos."
            )
        } else {
            GlobalCollectionContainer(
                result = displayResult,
                config = displayConfig,
                scrollable = true,
                modifier = Modifier.weight(1f),
                emptyTitle = "No Matching ID Cards",
                emptySubtitle = "Clear your search filter or toggle Show Hidden.",
                multiSelectActive = multiSelectActive,
                selectedIds = selectedIds,
                onToggleSelect = { item ->
                    selectedIds = if (selectedIds.contains(item.id)) selectedIds - item.id else selectedIds + item.id
                },
                onItemClick = { selectedCardId = it.data.id },
                onEdit = { openForm(it.data) },
                onDelete = { deletingCard = it.data },
                onToggleHidden = { GlobalDisplayStore.toggleItemHidden(context, "yibe_id_cards", it.id) },
                onShowHiddenClick = { GlobalDisplayStore.setShowHiddenFiles(context, "yibe_id_cards", true) }
            )
        }
    }
}

@Composable
fun IdCardSidePhotoCard(
    sideLabel: String,
    imagePath: String?,
    onPickOrReplace: () -> Unit,
    onReCrop: (String) -> Unit,
    onRemove: (String) -> Unit,
    onViewFullscreen: (String) -> Unit
) {
    val context = LocalContext.current
    val c = YtTheme.colors
    val validPath = imagePath?.takeIf { it.isNotBlank() && File(it).exists() }
    var bmp by remember(validPath) { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(validPath) {
        bmp = if (validPath != null) {
            SafeMediaImportManager.decodeBitmapSafely(context, validPath, maxDimPx = 1440).getOrNull()
        } else null
    }

    YtCard {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(sideLabel, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = c.primary)
                if (bmp != null) {
                    Text(
                        "${bmp!!.width}×${bmp!!.height}px",
                        fontSize = 11.sp,
                        color = c.textMuted
                    )
                }
            }
            if (validPath != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 160.dp, max = 260.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color.Black)
                        .clickable { onViewFullscreen(validPath) },
                    contentAlignment = Alignment.Center
                ) {
                    bmp?.let { b ->
                        Image(
                            bitmap = b.asImageBitmap(),
                            contentDescription = sideLabel,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize()
                        )
                    } ?: CircularProgressIndicator(color = c.primary)
                }
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(onClick = { onReCrop(validPath) }, modifier = Modifier.weight(1f)) {
                        Text("Crop", fontSize = 11.sp)
                    }
                    OutlinedButton(onClick = onPickOrReplace, modifier = Modifier.weight(1f)) {
                        Text("Replace", fontSize = 11.sp)
                    }
                    TextButton(onClick = { onRemove(validPath) }) {
                        Text("Remove", color = c.error, fontSize = 11.sp)
                    }
                }
            } else {
                OutlinedButton(
                    onClick = onPickOrReplace,
                    modifier = Modifier.fillMaxWidth(),
                    border = BorderStroke(1.dp, c.primary.copy(alpha = 0.5f))
                ) {
                    Icon(Icons.Default.Upload, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Upload $sideLabel (Free Crop)")
                }
            }
        }
    }
}
