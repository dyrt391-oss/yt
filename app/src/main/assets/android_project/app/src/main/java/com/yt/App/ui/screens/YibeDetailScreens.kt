package com.yt.App.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.yt.App.YtApplication
import com.yt.App.alarm.DailyScheduleAlarmReceiver
import com.yt.App.alarm.DailyScheduleAlarmScheduler
import com.yt.App.data.*
import com.yt.App.media.SafeMediaImportManager
import com.yt.App.security.KeystoreCryptoManager
import com.yt.App.ui.display.*
import com.yt.App.ui.theme.YtTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@Composable
fun BankVaultScreen(
    app: YtApplication,
    onSelectBank: (BankAccountEntity) -> Unit
) {
    val context = LocalContext.current
    val dao = app.database.ytDao()
    val banks by dao.observeBanks().collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()

    var query by remember { mutableStateOf("") }
    var showAddDialog by remember { mutableStateOf(false) }
    var editingBank by remember { mutableStateOf<BankAccountEntity?>(null) }
    var deletingBank by remember { mutableStateOf<BankAccountEntity?>(null) }

    var bankName by remember { mutableStateOf("") }
    var accNumber by remember { mutableStateOf("") }
    var atmPin by remember { mutableStateOf("") }
    var mobilePass by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var editFrontUri by remember { mutableStateOf<String?>(null) }
    var editBackUri by remember { mutableStateOf<String?>(null) }
    var bankCropUri by remember { mutableStateOf<Uri?>(null) }
    var bankCropSide by remember { mutableStateOf("front") }

    val bankPhotoPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) bankCropUri = uri
    }

    bankCropUri?.let { srcUri ->
        ImageCropEditorDialog(
            title = if (bankCropSide == "front") "Bank Passbook Front Photo" else "Bank Passbook Back Photo",
            sourceUri = srcUri,
            existingOriginalPath = if (bankCropSide == "front") editFrontUri else editBackUri,
            subDir = "bank_passbooks",
            prefix = bankCropSide,
            onDismiss = { bankCropUri = null },
            onResult = { res ->
                val newPath = res.savedFile.absolutePath
                if (bankCropSide == "front") {
                    if (!editFrontUri.isNullOrBlank() && editFrontUri != newPath) {
                        SafeMediaImportManager.deleteManagedFileIfOwned(context, editFrontUri)
                    }
                    editFrontUri = newPath
                } else {
                    if (!editBackUri.isNullOrBlank() && editBackUri != newPath) {
                        SafeMediaImportManager.deleteManagedFileIfOwned(context, editBackUri)
                    }
                    editBackUri = newPath
                }
                bankCropUri = null
            }
        )
    }

    fun openEditor(existing: BankAccountEntity?) {
        editingBank = existing
        if (existing == null) {
            bankName = ""
            accNumber = ""
            atmPin = ""
            mobilePass = ""
            note = ""
            editFrontUri = null
            editBackUri = null
        } else {
            bankName = existing.bankName
            accNumber = existing.accountNumber
            atmPin = app.crypto.decrypt(existing.encryptedAtmPin)
            mobilePass = app.crypto.decrypt(existing.encryptedMobilePassword)
            note = existing.note
            editFrontUri = existing.frontImageUri
            editBackUri = existing.backImageUri
        }
        showAddDialog = true
    }

    if (showAddDialog) {
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text(if (editingBank == null) "Add Bank Account" else "Edit Bank Account") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(value = bankName, onValueChange = { bankName = it }, label = { Text("Bank Name") }, singleLine = true)
                    OutlinedTextField(value = accNumber, onValueChange = { accNumber = it }, label = { Text("Account Number") }, singleLine = true)
                    OutlinedTextField(
                        value = atmPin,
                        onValueChange = { atmPin = it },
                        label = { Text("ATM PIN (AES-256 Encrypted)") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = mobilePass,
                        onValueChange = { mobilePass = it },
                        label = { Text("Mobile Banking Password") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true
                    )
                    OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text("Branch / Note") })
                    HorizontalDivider()
                    Text("Passbook Front & Back Photos", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { bankCropSide = "front"; bankPhotoPicker.launch(arrayOf("image/*")) },
                            modifier = Modifier.weight(1f)
                        ) { Text(if (!editFrontUri.isNullOrBlank()) "Front ✓" else "Front Photo", fontSize = 11.sp) }
                        OutlinedButton(
                            onClick = { bankCropSide = "back"; bankPhotoPicker.launch(arrayOf("image/*")) },
                            modifier = Modifier.weight(1f)
                        ) { Text(if (!editBackUri.isNullOrBlank()) "Back ✓" else "Back Photo", fontSize = 11.sp) }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (bankName.isNotBlank()) {
                        scope.launch {
                            val encPin = app.crypto.encrypt(atmPin.trim())
                            val encMob = app.crypto.encrypt(mobilePass.trim())
                            val cur = editingBank
                            if (cur == null) {
                                dao.insertBank(
                                    BankAccountEntity(
                                        sortOrder = (banks.maxOfOrNull { it.sortOrder } ?: 0) + 1,
                                        bankName = bankName.trim(),
                                        accountNumber = accNumber.trim(),
                                        encryptedAtmPin = encPin,
                                        encryptedMobilePassword = encMob,
                                        note = note.trim(),
                                        frontImageUri = editFrontUri,
                                        backImageUri = editBackUri
                                    )
                                )
                            } else {
                                dao.updateBank(
                                    cur.copy(
                                        bankName = bankName.trim(),
                                        accountNumber = accNumber.trim(),
                                        encryptedAtmPin = encPin,
                                        encryptedMobilePassword = encMob,
                                        note = note.trim(),
                                        frontImageUri = editFrontUri,
                                        backImageUri = editBackUri
                                    )
                                )
                            }
                        }
                        showAddDialog = false
                    }
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showAddDialog = false }) { Text("Cancel") } }
        )
    }

    deletingBank?.let { target ->
        AlertDialog(
            onDismissRequest = { deletingBank = null },
            title = { Text("Delete Bank Account?") },
            text = { Text("Permanently remove \"${target.bankName}\" from your encrypted vault?") },
            confirmButton = {
                Button(onClick = {
                    scope.launch {
                        SafeMediaImportManager.deleteManagedFileIfOwned(context, target.frontImageUri)
                        SafeMediaImportManager.deleteManagedFileIfOwned(context, target.backImageUri)
                        dao.deleteBank(target)
                    }
                    deletingBank = null
                }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { deletingBank = null }) { Text("Cancel") } }
        )
    }

    val displayConfig by rememberSectionDisplayConfig(sectionKey = "yibe_bank_vault")
    var multiSelectActive by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf(emptySet<String>()) }
    var confirmBulkDelete by remember { mutableStateOf(false) }

    val filtered = banks.filter {
        query.isBlank() || it.bankName.contains(query, ignoreCase = true) || it.note.contains(query, ignoreCase = true)
    }
    val displayItems = remember(filtered) {
        filtered.map { bank ->
            GlobalDisplayItem(
                data = bank,
                id = "bank_${bank.id}",
                title = "${bank.sortOrder}. ${bank.bankName}",
                subtitle = listOfNotNull(
                    bank.accountNumber.ifBlank { "Tap to edit account" }.let { "Acc: $it" },
                    bank.note.takeIf { it.isNotBlank() }
                ).joinToString(" · "),
                typeLabel = "Bank Vault",
                sizeLabel = if (bank.encryptedAtmPin.isNotBlank()) "PIN + Mobile" else "Account",
                sizeSortValue = bank.sortOrder.toDouble(),
                dateLabel = "#${bank.sortOrder}",
                dateSortEpochMs = bank.sortOrder.toLong(),
                imagePath = bank.frontImageUri?.takeIf { it.isNotBlank() }
                    ?: bank.backImageUri?.takeIf { it.isNotBlank() }
            )
        }
    }
    val displayResult = remember(displayItems, displayConfig) {
        applyDisplayFilterAndSort(displayItems, displayConfig)
    }

    if (confirmBulkDelete) {
        val targets = displayResult.visibleItems.filter { selectedIds.contains(it.id) }.map { it.data }
        AlertDialog(
            onDismissRequest = { confirmBulkDelete = false },
            title = { Text("Delete ${targets.size} Bank Account(s)?") },
            text = { Text("Permanently remove the selected accounts from your encrypted vault?") },
            confirmButton = {
                Button(onClick = {
                    scope.launch { targets.forEach { dao.deleteBank(it) } }
                    selectedIds = emptySet()
                    multiSelectActive = false
                    confirmBulkDelete = false
                }) { Text("Delete All") }
            },
            dismissButton = { TextButton(onClick = { confirmBulkDelete = false }) { Text("Cancel") } }
        )
    }

    Column(
        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column {
                Text("Bank Vault (${banks.size})", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                Text("Screen-capture protected · Keystore AES-256", fontSize = 11.sp, color = MaterialTheme.colorScheme.primary)
            }
            Button(onClick = { openEditor(null) }) {
                Icon(Icons.Default.Add, contentDescription = null)
                Spacer(Modifier.width(4.dp))
                Text("Add Bank")
            }
        }
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            label = { Text("Search bank name or branch note...") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        GlobalSectionToolbar(
            sectionKey = "yibe_bank_vault",
            sectionTitle = "Yibe · Bank Vault",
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
                GlobalDisplayStore.setItemsHidden(context, "yibe_bank_vault", selectedIds, hide)
                selectedIds = emptySet()
            },
            onBulkDelete = { if (selectedIds.isNotEmpty()) confirmBulkDelete = true }
        )
        GlobalCollectionContainer(
            result = displayResult,
            config = displayConfig,
            scrollable = true,
            modifier = Modifier.weight(1f),
            emptyTitle = "No Bank Accounts Found",
            emptySubtitle = "Tap 'Add Bank' to store encrypted credentials.",
            multiSelectActive = multiSelectActive,
            selectedIds = selectedIds,
            onToggleSelect = { item ->
                selectedIds = if (selectedIds.contains(item.id)) selectedIds - item.id else selectedIds + item.id
            },
            onItemClick = { onSelectBank(it.data) },
            onEdit = { openEditor(it.data) },
            onDelete = { deletingBank = it.data },
            onToggleHidden = { GlobalDisplayStore.toggleItemHidden(context, "yibe_bank_vault", it.id) },
            onShowHiddenClick = { GlobalDisplayStore.setShowHiddenFiles(context, "yibe_bank_vault", true) }
        )
    }
}

@Composable
fun BankDetailScreen(
    app: YtApplication,
    initialBank: BankAccountEntity?,
    onDeleted: () -> Unit
) {
    val context = LocalContext.current
    val dao = app.database.ytDao()
    val banks by dao.observeBanks().collectAsState(initial = emptyList())
    val bank = banks.firstOrNull { it.id == initialBank?.id } ?: initialBank
    val scope = rememberCoroutineScope()

    var showPin by remember { mutableStateOf(false) }
    var showMobilePass by remember { mutableStateOf(false) }
    var copiedMsg by remember { mutableStateOf<String?>(null) }
    var showEdit by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var pendingCropUri by remember { mutableStateOf<Uri?>(null) }
    var pendingCropSide by remember { mutableStateOf("front") }
    var fullScreenPassbookPath by remember { mutableStateOf<String?>(null) }
    var fullScreenPassbookTitle by remember { mutableStateOf("") }

    val passbookPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) pendingCropUri = uri
    }

    if (bank == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("No bank account selected.")
        }
        return
    }

    pendingCropUri?.let { srcUri ->
        ImageCropEditorDialog(
            title = if (pendingCropSide == "front") "${bank.bankName} — Passbook Front" else "${bank.bankName} — Passbook Back",
            sourceUri = srcUri,
            existingOriginalPath = if (pendingCropSide == "front") bank.frontImageUri else bank.backImageUri,
            subDir = "bank_passbooks",
            prefix = pendingCropSide,
            onDismiss = { pendingCropUri = null },
            onResult = { res ->
                val savedPath = res.savedFile.absolutePath
                val oldPath = if (pendingCropSide == "front") bank.frontImageUri else bank.backImageUri
                if (!oldPath.isNullOrBlank() && oldPath != savedPath) {
                    SafeMediaImportManager.deleteManagedFileIfOwned(context, oldPath)
                }
                scope.launch {
                    dao.updateBank(
                        if (pendingCropSide == "front") bank.copy(frontImageUri = savedPath)
                        else bank.copy(backImageUri = savedPath)
                    )
                }
                copiedMsg = "Passbook ${pendingCropSide.uppercase()} saved (${res.widthPx}×${res.heightPx}px)"
                pendingCropUri = null
            }
        )
    }

    fullScreenPassbookPath?.let { photoPath ->
        var fullBmp by remember(photoPath) { mutableStateOf<android.graphics.Bitmap?>(null) }
        LaunchedEffect(photoPath) {
            fullBmp = SafeMediaImportManager.decodeBitmapSafely(context, photoPath, maxDimPx = 2400).getOrNull()
        }
        androidx.compose.ui.window.Dialog(
            onDismissRequest = { fullScreenPassbookPath = null },
            properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(color = Color.Black, modifier = Modifier.fillMaxSize()) {
                Column(Modifier.fillMaxSize().padding(12.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(fullScreenPassbookTitle, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        IconButton(onClick = { fullScreenPassbookPath = null }) {
                            Icon(Icons.Default.Close, contentDescription = "Close", tint = Color.White)
                        }
                    }
                    Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        fullBmp?.let { bmp ->
                            androidx.compose.foundation.Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = fullScreenPassbookTitle,
                                contentScale = androidx.compose.ui.layout.ContentScale.Fit,
                                modifier = Modifier.fillMaxSize()
                            )
                        } ?: CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }
    }

    var editAcc by remember(bank) { mutableStateOf(bank.accountNumber) }
    var editPin by remember(bank) { mutableStateOf(app.crypto.decrypt(bank.encryptedAtmPin)) }
    var editMob by remember(bank) { mutableStateOf(app.crypto.decrypt(bank.encryptedMobilePassword)) }
    var editNote by remember(bank) { mutableStateOf(bank.note) }

    if (showEdit) {
        AlertDialog(
            onDismissRequest = { showEdit = false },
            title = { Text("Update ${bank.bankName}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = editAcc, onValueChange = { editAcc = it }, label = { Text("Account Number") })
                    OutlinedTextField(value = editPin, onValueChange = { editPin = it }, label = { Text("ATM PIN") }, visualTransformation = PasswordVisualTransformation())
                    OutlinedTextField(value = editMob, onValueChange = { editMob = it }, label = { Text("Mobile Password") }, visualTransformation = PasswordVisualTransformation())
                    OutlinedTextField(value = editNote, onValueChange = { editNote = it }, label = { Text("Note") })
                }
            },
            confirmButton = {
                Button(onClick = {
                    scope.launch {
                        dao.updateBank(
                            bank.copy(
                                accountNumber = editAcc.trim(),
                                encryptedAtmPin = app.crypto.encrypt(editPin.trim()),
                                encryptedMobilePassword = app.crypto.encrypt(editMob.trim()),
                                note = editNote.trim()
                            )
                        )
                    }
                    showEdit = false
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showEdit = false }) { Text("Cancel") } }
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete ${bank.bankName}?") },
            text = { Text("Remove this account and all encrypted credentials permanently?") },
            confirmButton = {
                Button(onClick = {
                    scope.launch {
                        SafeMediaImportManager.deleteManagedFileIfOwned(context, bank.frontImageUri)
                        SafeMediaImportManager.deleteManagedFileIfOwned(context, bank.backImageUri)
                        dao.deleteBank(bank)
                    }
                    showDeleteConfirm = false
                    onDeleted()
                }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel") } }
        )
    }

    val decPin = app.crypto.decrypt(bank.encryptedAtmPin)
    val decMob = app.crypto.decrypt(bank.encryptedMobilePassword)
    val sensGuard = app.crypto.getUserSettings().sensitiveClipboardGuard

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(bank.bankName, fontWeight = FontWeight.Bold, fontSize = 20.sp, color = MaterialTheme.colorScheme.primary)
            Row {
                IconButton(onClick = { showEdit = true }) { Icon(Icons.Default.Edit, contentDescription = "Edit") }
                IconButton(onClick = { showDeleteConfirm = true }) { Icon(Icons.Default.Delete, contentDescription = "Delete", tint = YtTheme.colors.error) }
            }
        }
        copiedMsg?.let { Text(it, color = YtTheme.colors.success, fontSize = 12.sp) }

        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Account Number", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(bank.accountNumber.ifBlank { "Not set" }, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    }
                    if (bank.accountNumber.isNotBlank()) {
                        IconButton(onClick = {
                            app.crypto.copyToClipboard("Account Number", bank.accountNumber, isSensitive = false)
                            copiedMsg = "Account Number copied"
                        }) { Icon(Icons.Default.ContentCopy, contentDescription = "Copy Acc") }
                    }
                }
                HorizontalDivider()
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("ATM PIN", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(if (showPin) decPin.ifBlank { "—" } else "••••••••", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    }
                    IconButton(onClick = { showPin = !showPin }) {
                        Icon(if (showPin) Icons.Default.VisibilityOff else Icons.Default.Visibility, contentDescription = "Toggle PIN")
                    }
                    if (decPin.isNotBlank()) {
                        IconButton(onClick = {
                            app.crypto.copyToClipboard("ATM PIN", decPin, isSensitive = sensGuard)
                            copiedMsg = "ATM PIN copied (clipboard protected)"
                        }) { Icon(Icons.Default.ContentCopy, contentDescription = "Copy PIN") }
                    }
                }
                HorizontalDivider()
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Mobile Banking Password", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(if (showMobilePass) decMob.ifBlank { "—" } else "••••••••", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    }
                    IconButton(onClick = { showMobilePass = !showMobilePass }) {
                        Icon(if (showMobilePass) Icons.Default.VisibilityOff else Icons.Default.Visibility, contentDescription = "Toggle Pass")
                    }
                    if (decMob.isNotBlank()) {
                        IconButton(onClick = {
                            app.crypto.copyToClipboard("Mobile Password", decMob, isSensitive = sensGuard)
                            copiedMsg = "Password copied (clipboard protected)"
                        }) { Icon(Icons.Default.ContentCopy, contentDescription = "Copy Mobile Password") }
                    }
                }
                if (bank.note.isNotBlank()) {
                    HorizontalDivider()
                    Text("Note: ${bank.note}", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        Text(
            "Passbook Front & Back Photos (የባንክ ደብተር ፊትና ጀርባ ፎቶ)",
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp,
            color = MaterialTheme.colorScheme.primary
        )

        IdCardSidePhotoCard(
            sideLabel = "Passbook Front (ፊት ገፅ)",
            imagePath = bank.frontImageUri,
            onPickOrReplace = {
                pendingCropSide = "front"
                passbookPicker.launch(arrayOf("image/*"))
            },
            onReCrop = { path ->
                pendingCropSide = "front"
                pendingCropUri = Uri.fromFile(File(path))
            },
            onRemove = { path ->
                SafeMediaImportManager.deleteManagedFileIfOwned(context, path)
                scope.launch { dao.updateBank(bank.copy(frontImageUri = null)) }
            },
            onViewFullscreen = { path ->
                fullScreenPassbookTitle = "${bank.bankName} — Passbook Front"
                fullScreenPassbookPath = path
            }
        )

        IdCardSidePhotoCard(
            sideLabel = "Passbook Back (ጀርባ ገፅ)",
            imagePath = bank.backImageUri,
            onPickOrReplace = {
                pendingCropSide = "back"
                passbookPicker.launch(arrayOf("image/*"))
            },
            onReCrop = { path ->
                pendingCropSide = "back"
                pendingCropUri = Uri.fromFile(File(path))
            },
            onRemove = { path ->
                SafeMediaImportManager.deleteManagedFileIfOwned(context, path)
                scope.launch { dao.updateBank(bank.copy(backImageUri = null)) }
            },
            onViewFullscreen = { path ->
                fullScreenPassbookTitle = "${bank.bankName} — Passbook Back"
                fullScreenPassbookPath = path
            }
        )
    }
}

private data class LocalEmailDraft(
    val id: String,
    val to: String,
    val subject: String,
    val body: String,
    val updatedAt: Long
)

private fun loadLocalEmailDrafts(context: Context): List<LocalEmailDraft> {
    val raw = context.getSharedPreferences("yt_email_drafts", Context.MODE_PRIVATE)
        .getString("drafts_json", null).orEmpty()
    if (raw.isBlank()) return emptyList()
    return runCatching {
        val arr = JSONArray(raw)
        (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            LocalEmailDraft(
                id = o.optString("id", "dr_$i"),
                to = o.optString("to", ""),
                subject = o.optString("subject", ""),
                body = o.optString("body", ""),
                updatedAt = o.optLong("updatedAt", System.currentTimeMillis())
            )
        }
    }.getOrDefault(emptyList())
}

private fun saveLocalEmailDrafts(context: Context, list: List<LocalEmailDraft>) {
    val arr = JSONArray()
    list.forEach { d ->
        arr.put(
            JSONObject().apply {
                put("id", d.id)
                put("to", d.to)
                put("subject", d.subject)
                put("body", d.body)
                put("updatedAt", d.updatedAt)
            }
        )
    }
    context.getSharedPreferences("yt_email_drafts", Context.MODE_PRIVATE)
        .edit().putString("drafts_json", arr.toString()).apply()
}

@Composable
fun EmailManagerScreen(app: YtApplication) {
    val dao = app.database.ytDao()
    val context = LocalContext.current
    val emails by dao.observeEmails().collectAsState(initial = emptyList())
    val socials by dao.observeSocials().collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
    val c = YtTheme.colors

    var activeTab by remember { mutableStateOf("EMAILS") } // EMAILS | SOCIAL | COMPOSE
    var query by remember { mutableStateOf("") }
    var copiedMsg by remember { mutableStateOf<String?>(null) }

    // Email state
    var showEmailEditor by remember { mutableStateOf(false) }
    var editingEmail by remember { mutableStateOf<EmailAccountEntity?>(null) }
    var deletingEmail by remember { mutableStateOf<EmailAccountEntity?>(null) }
    var revealedEmailIds by remember { mutableStateOf(setOf<Long>()) }
    var name by remember { mutableStateOf("") }
    var addr by remember { mutableStateOf("") }
    var pass by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }

    // Social Media state
    var showSocialEditor by remember { mutableStateOf(false) }
    var editingSocial by remember { mutableStateOf<SocialAccountEntity?>(null) }
    var deletingSocial by remember { mutableStateOf<SocialAccountEntity?>(null) }
    var revealedSocialIds by remember { mutableStateOf(setOf<Long>()) }
    var socPlatform by remember { mutableStateOf(ServeyCanonicalData.socialPlatforms.firstOrNull() ?: "TikTok") }
    var socLinkedEmailId by remember { mutableStateOf<Long?>(null) }
    var socAccountName by remember { mutableStateOf("") }
    var socUsername by remember { mutableStateOf("") }
    var socPassword by remember { mutableStateOf("") }
    var socNote by remember { mutableStateOf("") }

    // Compose & Local Drafts state
    var drafts by remember { mutableStateOf(loadLocalEmailDrafts(context)) }
    var composeTo by remember { mutableStateOf("") }
    var composeSubject by remember { mutableStateOf("") }
    var composeBody by remember { mutableStateOf("") }

    fun openEmailEdit(em: EmailAccountEntity?) {
        editingEmail = em
        if (em == null) {
            name = ""; addr = ""; pass = ""; note = ""
        } else {
            name = em.emailName
            addr = em.emailAddress
            pass = app.crypto.decrypt(em.encryptedPassword)
            note = em.note
        }
        showEmailEditor = true
    }

    fun openSocialEdit(soc: SocialAccountEntity?, defaultLinkedEmailId: Long? = null) {
        editingSocial = soc
        if (soc == null) {
            socPlatform = ServeyCanonicalData.socialPlatforms.firstOrNull() ?: "TikTok"
            socLinkedEmailId = defaultLinkedEmailId
            socAccountName = ""
            socUsername = ""
            socPassword = ""
            socNote = ""
        } else {
            socPlatform = soc.platform.ifBlank { "TikTok" }
            socLinkedEmailId = soc.linkedEmailId
            socAccountName = soc.accountName
            socUsername = soc.usernameOrEmail
            socPassword = app.crypto.decrypt(soc.encryptedPassword)
            socNote = soc.note
        }
        showSocialEditor = true
    }

    if (showEmailEditor) {
        AlertDialog(
            onDismissRequest = { showEmailEditor = false },
            title = { Text(if (editingEmail == null) "Add Email Account" else "Edit Email Account") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Account Label") }, singleLine = true)
                    OutlinedTextField(value = addr, onValueChange = { addr = it }, label = { Text("Email Address") }, singleLine = true)
                    OutlinedTextField(
                        value = pass,
                        onValueChange = { pass = it },
                        label = { Text("Password (Encrypted)") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true
                    )
                    OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text("Recovery / Note") })
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (addr.isNotBlank() || name.isNotBlank()) {
                        scope.launch {
                            val enc = app.crypto.encrypt(pass.trim())
                            val cur = editingEmail
                            if (cur == null) {
                                dao.insertEmail(
                                    EmailAccountEntity(
                                        sortOrder = (emails.maxOfOrNull { it.sortOrder } ?: 0) + 1,
                                        emailName = name.ifBlank { addr }.trim(),
                                        emailAddress = addr.trim(),
                                        encryptedPassword = enc,
                                        note = note.trim()
                                    )
                                )
                            } else {
                                dao.updateEmail(
                                    cur.copy(
                                        emailName = name.ifBlank { addr }.trim(),
                                        emailAddress = addr.trim(),
                                        encryptedPassword = enc,
                                        note = note.trim()
                                    )
                                )
                            }
                        }
                        showEmailEditor = false
                    }
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showEmailEditor = false }) { Text("Cancel") } }
        )
    }

    if (showSocialEditor) {
        AlertDialog(
            onDismissRequest = { showSocialEditor = false },
            title = { Text(if (editingSocial == null) "Add Social Media Account" else "Edit Social Media Account") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Platform", fontSize = 11.sp, color = c.primary, fontWeight = FontWeight.SemiBold)
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ServeyCanonicalData.socialPlatforms.forEach { plat ->
                            FilterChip(
                                selected = socPlatform == plat,
                                onClick = { socPlatform = plat },
                                label = { Text(plat, fontSize = 11.sp) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = socAccountName,
                        onValueChange = { socAccountName = it },
                        label = { Text("Account / Channel Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = socUsername,
                        onValueChange = { socUsername = it },
                        label = { Text("Username / Handle / Phone") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = socPassword,
                        onValueChange = { socPassword = it },
                        label = { Text("Password (Encrypted)") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (emails.isNotEmpty()) {
                        Text("Linked Recovery Email (Optional)", fontSize = 11.sp, color = c.primary, fontWeight = FontWeight.SemiBold)
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            FilterChip(
                                selected = socLinkedEmailId == null,
                                onClick = { socLinkedEmailId = null },
                                label = { Text("None", fontSize = 11.sp) }
                            )
                            emails.forEach { em ->
                                FilterChip(
                                    selected = socLinkedEmailId == em.id,
                                    onClick = { socLinkedEmailId = em.id },
                                    label = { Text(em.emailName.ifBlank { em.emailAddress }, fontSize = 11.sp) }
                                )
                            }
                        }
                    }
                    OutlinedTextField(
                        value = socNote,
                        onValueChange = { socNote = it },
                        label = { Text("2FA / Note") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (socAccountName.isNotBlank() || socUsername.isNotBlank()) {
                        scope.launch {
                            val enc = app.crypto.encrypt(socPassword.trim())
                            val cur = editingSocial
                            if (cur == null) {
                                dao.insertSocial(
                                    SocialAccountEntity(
                                        linkedEmailId = socLinkedEmailId,
                                        platform = socPlatform,
                                        accountName = socAccountName.ifBlank { socUsername }.trim(),
                                        usernameOrEmail = socUsername.trim(),
                                        encryptedPassword = enc,
                                        note = socNote.trim()
                                    )
                                )
                            } else {
                                dao.updateSocial(
                                    cur.copy(
                                        linkedEmailId = socLinkedEmailId,
                                        platform = socPlatform,
                                        accountName = socAccountName.ifBlank { socUsername }.trim(),
                                        usernameOrEmail = socUsername.trim(),
                                        encryptedPassword = enc,
                                        note = socNote.trim()
                                    )
                                )
                            }
                        }
                        showSocialEditor = false
                    }
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showSocialEditor = false }) { Text("Cancel") } }
        )
    }

    deletingEmail?.let { target ->
        AlertDialog(
            onDismissRequest = { deletingEmail = null },
            title = { Text("Delete Email?") },
            text = { Text("Remove \"${target.emailAddress.ifBlank { target.emailName }}\"?") },
            confirmButton = {
                Button(onClick = {
                    scope.launch { dao.deleteEmail(target) }
                    deletingEmail = null
                }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { deletingEmail = null }) { Text("Cancel") } }
        )
    }

    deletingSocial?.let { target ->
        AlertDialog(
            onDismissRequest = { deletingSocial = null },
            title = { Text("Delete Social Account?") },
            text = { Text("Remove \"${target.platform} · ${target.accountName}\"?") },
            confirmButton = {
                Button(onClick = {
                    scope.launch { dao.deleteSocial(target) }
                    deletingSocial = null
                }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { deletingSocial = null }) { Text("Cancel") } }
        )
    }

    val sensGuard = app.crypto.getUserSettings().sensitiveClipboardGuard

    val emailDisplayConfig by rememberSectionDisplayConfig(sectionKey = "yibe_email_manager")
    var emailMultiSelect by remember { mutableStateOf(false) }
    var emailSelectedIds by remember { mutableStateOf(emptySet<String>()) }
    var confirmBulkDeleteEmails by remember { mutableStateOf(false) }

    val socialDisplayConfig by rememberSectionDisplayConfig(sectionKey = "yibe_social_manager")
    var socialMultiSelect by remember { mutableStateOf(false) }
    var socialSelectedIds by remember { mutableStateOf(emptySet<String>()) }
    var confirmBulkDeleteSocials by remember { mutableStateOf(false) }

    val filteredEmails = emails.filter {
        query.isBlank() || it.emailName.contains(query, ignoreCase = true) ||
            it.emailAddress.contains(query, ignoreCase = true) ||
            it.note.contains(query, ignoreCase = true)
    }
    val emailDisplayItems = remember(filteredEmails, revealedEmailIds, socials) {
        filteredEmails.map { em ->
            val revealed = revealedEmailIds.contains(em.id)
            val passPreview = if (revealed) app.crypto.decrypt(em.encryptedPassword) else "••••••••"
            val linkedCount = socials.count { it.linkedEmailId == em.id }
            GlobalDisplayItem(
                data = em,
                id = "email_${em.id}",
                title = em.emailName,
                subtitle = listOfNotNull(
                    em.emailAddress.takeIf { it.isNotBlank() },
                    "Pass: $passPreview",
                    if (linkedCount > 0) "$linkedCount linked social(s)" else null,
                    em.note.takeIf { it.isNotBlank() }
                ).joinToString(" · "),
                typeLabel = "Email",
                sizeLabel = if (em.encryptedPassword.isNotBlank()) "Encrypted" else "No Pass",
                sizeSortValue = em.sortOrder.toDouble(),
                dateLabel = "#${em.sortOrder}",
                dateSortEpochMs = em.sortOrder.toLong()
            )
        }
    }
    val emailResult = remember(emailDisplayItems, emailDisplayConfig) {
        applyDisplayFilterAndSort(emailDisplayItems, emailDisplayConfig)
    }

    val filteredSocials = socials.filter { s ->
        query.isBlank() || s.platform.contains(query, ignoreCase = true) ||
            s.accountName.contains(query, ignoreCase = true) ||
            s.usernameOrEmail.contains(query, ignoreCase = true) ||
            s.note.contains(query, ignoreCase = true)
    }
    val socialDisplayItems = remember(filteredSocials, revealedSocialIds, emails) {
        filteredSocials.map { soc ->
            val revealed = revealedSocialIds.contains(soc.id)
            val passPreview = if (revealed) app.crypto.decrypt(soc.encryptedPassword) else "••••••••"
            val linkedAddr = emails.firstOrNull { it.id == soc.linkedEmailId }?.let { it.emailAddress.ifBlank { it.emailName } }
            GlobalDisplayItem(
                data = soc,
                id = "soc_${soc.id}",
                title = "${soc.platform} · ${soc.accountName}",
                subtitle = listOfNotNull(
                    soc.usernameOrEmail.takeIf { it.isNotBlank() },
                    "Pass: $passPreview",
                    linkedAddr?.let { "Linked: $it" },
                    soc.note.takeIf { it.isNotBlank() }
                ).joinToString(" · "),
                typeLabel = soc.platform,
                sizeLabel = if (soc.encryptedPassword.isNotBlank()) "Encrypted" else "No Pass",
                sizeSortValue = soc.id.toDouble(),
                dateLabel = soc.platform,
                dateSortEpochMs = soc.id
            )
        }
    }
    val socialResult = remember(socialDisplayItems, socialDisplayConfig) {
        applyDisplayFilterAndSort(socialDisplayItems, socialDisplayConfig)
    }

    if (confirmBulkDeleteEmails) {
        val targets = emailResult.visibleItems.filter { emailSelectedIds.contains(it.id) }.map { it.data }
        AlertDialog(
            onDismissRequest = { confirmBulkDeleteEmails = false },
            title = { Text("Delete ${targets.size} Email(s)?") },
            text = { Text("Remove selected email entries permanently?") },
            confirmButton = {
                Button(onClick = {
                    scope.launch { targets.forEach { dao.deleteEmail(it) } }
                    emailSelectedIds = emptySet()
                    emailMultiSelect = false
                    confirmBulkDeleteEmails = false
                }) { Text("Delete All") }
            },
            dismissButton = { TextButton(onClick = { confirmBulkDeleteEmails = false }) { Text("Cancel") } }
        )
    }

    if (confirmBulkDeleteSocials) {
        val targets = socialResult.visibleItems.filter { socialSelectedIds.contains(it.id) }.map { it.data }
        AlertDialog(
            onDismissRequest = { confirmBulkDeleteSocials = false },
            title = { Text("Delete ${targets.size} Social Account(s)?") },
            text = { Text("Remove selected social media entries permanently?") },
            confirmButton = {
                Button(onClick = {
                    scope.launch { targets.forEach { dao.deleteSocial(it) } }
                    socialSelectedIds = emptySet()
                    socialMultiSelect = false
                    confirmBulkDeleteSocials = false
                }) { Text("Delete All") }
            },
            dismissButton = { TextButton(onClick = { confirmBulkDeleteSocials = false }) { Text("Cancel") } }
        )
    }

    Column(
        modifier = Modifier.fillMaxSize().background(c.background).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Email & Social Media (${emails.size + socials.size})", fontWeight = FontWeight.Bold, fontSize = 18.sp, color = c.primaryBright)
                Text("Screen-capture protected · Encrypted vault + Compose", fontSize = 11.sp, color = c.primary)
            }
            when (activeTab) {
                "EMAILS" -> Button(onClick = { openEmailEdit(null) }) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Spacer(Modifier.width(4.dp))
                    Text("Add Email")
                }
                "SOCIAL" -> Button(onClick = { openSocialEdit(null) }) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Spacer(Modifier.width(4.dp))
                    Text("Add Social")
                }
                else -> OutlinedButton(onClick = {
                    composeTo = ""; composeSubject = ""; composeBody = ""
                }) { Text("Clear Draft") }
            }
        }

        // 3-Mode Tab Bar: Emails | Social Media | Compose & Drafts
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = activeTab == "EMAILS",
                onClick = { activeTab = "EMAILS" },
                leadingIcon = { Icon(Icons.Default.Email, contentDescription = null, modifier = Modifier.size(16.dp)) },
                label = { Text("Emails (${emails.size})", fontSize = 12.sp) }
            )
            FilterChip(
                selected = activeTab == "SOCIAL",
                onClick = { activeTab = "SOCIAL" },
                leadingIcon = { Icon(Icons.Default.Public, contentDescription = null, modifier = Modifier.size(16.dp)) },
                label = { Text("Social Media (${socials.size})", fontSize = 12.sp) }
            )
            FilterChip(
                selected = activeTab == "COMPOSE",
                onClick = { activeTab = "COMPOSE" },
                leadingIcon = { Icon(Icons.Default.EditNote, contentDescription = null, modifier = Modifier.size(16.dp)) },
                label = { Text("Compose & Drafts (${drafts.size})", fontSize = 12.sp) }
            )
        }

        copiedMsg?.let { Text(it, color = c.success, fontSize = 12.sp) }

        if (activeTab != "COMPOSE") {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                label = { Text(if (activeTab == "EMAILS") "Search email accounts..." else "Search social accounts...") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }

        when (activeTab) {
            "EMAILS" -> {
                GlobalSectionToolbar(
                    sectionKey = "yibe_email_manager",
                    sectionTitle = "Yibe · Email Accounts",
                    config = emailDisplayConfig,
                    visibleCount = emailResult.visibleItems.size,
                    hiddenCount = emailResult.hiddenCount,
                    multiSelectActive = emailMultiSelect,
                    selectedCount = emailSelectedIds.size,
                    onToggleMultiSelect = {
                        emailMultiSelect = !emailMultiSelect
                        if (!emailMultiSelect) emailSelectedIds = emptySet()
                    },
                    onSelectAll = { emailSelectedIds = emailResult.visibleItems.map { it.id }.toSet() },
                    onClearSelection = { emailSelectedIds = emptySet() },
                    onBulkHideOrUnhide = { hide ->
                        GlobalDisplayStore.setItemsHidden(context, "yibe_email_manager", emailSelectedIds, hide)
                        emailSelectedIds = emptySet()
                    },
                    onBulkDelete = { if (emailSelectedIds.isNotEmpty()) confirmBulkDeleteEmails = true }
                )
                GlobalCollectionContainer(
                    result = emailResult,
                    config = emailDisplayConfig,
                    scrollable = true,
                    modifier = Modifier.weight(1f),
                    emptyTitle = "No Email Accounts Found",
                    emptySubtitle = "Tap 'Add Email' to save encrypted accounts.",
                    multiSelectActive = emailMultiSelect,
                    selectedIds = emailSelectedIds,
                    onToggleSelect = { item ->
                        emailSelectedIds = if (emailSelectedIds.contains(item.id)) emailSelectedIds - item.id else emailSelectedIds + item.id
                    },
                    onEdit = { openEmailEdit(it.data) },
                    onDelete = { deletingEmail = it.data },
                    onToggleHidden = { GlobalDisplayStore.toggleItemHidden(context, "yibe_email_manager", it.id) },
                    onShowHiddenClick = { GlobalDisplayStore.setShowHiddenFiles(context, "yibe_email_manager", true) },
                    customRowActions = { dItem ->
                        val em = dItem.data
                        val revealed = revealedEmailIds.contains(em.id)
                        IconButton(onClick = {
                            composeTo = em.emailAddress
                            activeTab = "COMPOSE"
                        }, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Default.Send, contentDescription = "Compose to Email", modifier = Modifier.size(16.dp))
                        }
                        IconButton(onClick = {
                            openSocialEdit(null, defaultLinkedEmailId = em.id)
                        }, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Default.Link, contentDescription = "Link Social Account", modifier = Modifier.size(16.dp))
                        }
                        IconButton(onClick = {
                            app.crypto.copyToClipboard("Email Address", em.emailAddress, isSensitive = false)
                            copiedMsg = "Copied ${em.emailAddress}"
                        }, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Default.ContentCopy, contentDescription = "Copy Email", modifier = Modifier.size(16.dp))
                        }
                        IconButton(onClick = {
                            revealedEmailIds = if (revealed) revealedEmailIds - em.id else revealedEmailIds + em.id
                        }, modifier = Modifier.size(28.dp)) {
                            Icon(if (revealed) Icons.Default.VisibilityOff else Icons.Default.Visibility, contentDescription = "Reveal", modifier = Modifier.size(16.dp))
                        }
                        if (em.encryptedPassword.isNotBlank()) {
                            IconButton(onClick = {
                                app.crypto.copyToClipboard("Email Password", app.crypto.decrypt(em.encryptedPassword), isSensitive = sensGuard)
                                copiedMsg = "Password copied (protected)"
                            }, modifier = Modifier.size(28.dp)) {
                                Icon(Icons.Default.VpnKey, contentDescription = "Copy Pass", modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                )
            }
            "SOCIAL" -> {
                GlobalSectionToolbar(
                    sectionKey = "yibe_social_manager",
                    sectionTitle = "Yibe · Social Media Accounts",
                    config = socialDisplayConfig,
                    visibleCount = socialResult.visibleItems.size,
                    hiddenCount = socialResult.hiddenCount,
                    multiSelectActive = socialMultiSelect,
                    selectedCount = socialSelectedIds.size,
                    onToggleMultiSelect = {
                        socialMultiSelect = !socialMultiSelect
                        if (!socialMultiSelect) socialSelectedIds = emptySet()
                    },
                    onSelectAll = { socialSelectedIds = socialResult.visibleItems.map { it.id }.toSet() },
                    onClearSelection = { socialSelectedIds = emptySet() },
                    onBulkHideOrUnhide = { hide ->
                        GlobalDisplayStore.setItemsHidden(context, "yibe_social_manager", socialSelectedIds, hide)
                        socialSelectedIds = emptySet()
                    },
                    onBulkDelete = { if (socialSelectedIds.isNotEmpty()) confirmBulkDeleteSocials = true }
                )
                GlobalCollectionContainer(
                    result = socialResult,
                    config = socialDisplayConfig,
                    scrollable = true,
                    modifier = Modifier.weight(1f),
                    emptyTitle = "No Social Media Accounts Found",
                    emptySubtitle = "Tap 'Add Social' to store TikTok, YouTube, Instagram, Telegram or other credentials.",
                    multiSelectActive = socialMultiSelect,
                    selectedIds = socialSelectedIds,
                    onToggleSelect = { item ->
                        socialSelectedIds = if (socialSelectedIds.contains(item.id)) socialSelectedIds - item.id else socialSelectedIds + item.id
                    },
                    onEdit = { openSocialEdit(it.data) },
                    onDelete = { deletingSocial = it.data },
                    onToggleHidden = { GlobalDisplayStore.toggleItemHidden(context, "yibe_social_manager", it.id) },
                    onShowHiddenClick = { GlobalDisplayStore.setShowHiddenFiles(context, "yibe_social_manager", true) },
                    customRowActions = { dItem ->
                        val soc = dItem.data
                        val revealed = revealedSocialIds.contains(soc.id)
                        IconButton(onClick = {
                            app.crypto.copyToClipboard("Social Username", soc.usernameOrEmail, isSensitive = false)
                            copiedMsg = "Copied ${soc.usernameOrEmail}"
                        }, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Default.ContentCopy, contentDescription = "Copy Handle", modifier = Modifier.size(16.dp))
                        }
                        IconButton(onClick = {
                            revealedSocialIds = if (revealed) revealedSocialIds - soc.id else revealedSocialIds + soc.id
                        }, modifier = Modifier.size(28.dp)) {
                            Icon(if (revealed) Icons.Default.VisibilityOff else Icons.Default.Visibility, contentDescription = "Reveal", modifier = Modifier.size(16.dp))
                        }
                        if (soc.encryptedPassword.isNotBlank()) {
                            IconButton(onClick = {
                                app.crypto.copyToClipboard("Social Password", app.crypto.decrypt(soc.encryptedPassword), isSensitive = sensGuard)
                                copiedMsg = "Social password copied (protected)"
                            }, modifier = Modifier.size(28.dp)) {
                                Icon(Icons.Default.VpnKey, contentDescription = "Copy Pass", modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                )
            }
            else -> {
                // Compose & Local Drafts View
                Column(
                    modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = c.surface),
                        border = BorderStroke(1.dp, c.borderStrong),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                "Compose Email (Opens Local Mail Client via mailto:)",
                                color = c.primaryBright,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                            Text(
                                "Drafts are stored offline on-device. Sending hands off to your installed mail app.",
                                color = c.textMuted,
                                fontSize = 11.sp
                            )
                            OutlinedTextField(
                                value = composeTo,
                                onValueChange = { composeTo = it },
                                label = { Text("To (recipient@example.com)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = composeSubject,
                                onValueChange = { composeSubject = it },
                                label = { Text("Subject") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = composeBody,
                                onValueChange = { composeBody = it },
                                label = { Text("Message Body") },
                                minLines = 4,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = {
                                        val mailto = Uri.parse(
                                            "mailto:${Uri.encode(composeTo.trim())}?subject=${Uri.encode(composeSubject.trim())}&body=${Uri.encode(composeBody)}"
                                        )
                                        val intent = Intent(Intent.ACTION_SENDTO, mailto)
                                        val launched = runCatching { context.startActivity(Intent.createChooser(intent, "Send Email")) }.isSuccess
                                        copiedMsg = if (launched) "Opened mail app" else "No mail client installed on this device"
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = c.primary, contentColor = c.onPrimary),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Default.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Open Mail App", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                }
                                OutlinedButton(
                                    onClick = {
                                        if (composeTo.isBlank() && composeSubject.isBlank() && composeBody.isBlank()) return@OutlinedButton
                                        val newDraft = LocalEmailDraft(
                                            id = "dr_${System.currentTimeMillis()}",
                                            to = composeTo.trim(),
                                            subject = composeSubject.trim(),
                                            body = composeBody,
                                            updatedAt = System.currentTimeMillis()
                                        )
                                        val next = listOf(newDraft) + drafts
                                        drafts = next
                                        saveLocalEmailDrafts(context, next)
                                        composeTo = ""; composeSubject = ""; composeBody = ""
                                        copiedMsg = "Draft saved locally"
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Save Draft", fontSize = 12.sp)
                                }
                            }
                        }
                    }

                    if (drafts.isNotEmpty()) {
                        Text("Saved Local Drafts (${drafts.size})", color = c.primary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        drafts.forEach { d ->
                            Card(
                                colors = CardDefaults.cardColors(containerColor = c.surface),
                                border = BorderStroke(1.dp, c.border),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth().clickable {
                                    composeTo = d.to
                                    composeSubject = d.subject
                                    composeBody = d.body
                                }
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(d.subject.ifBlank { "(No subject)" }, color = c.primaryBright, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                        Text("To: ${d.to.ifBlank { "—" }}", color = c.textMuted, fontSize = 11.sp)
                                        if (d.body.isNotBlank()) {
                                            Text(d.body, color = c.onSurface, fontSize = 11.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                        }
                                    }
                                    IconButton(onClick = {
                                        val next = drafts.filterNot { it.id == d.id }
                                        drafts = next
                                        saveLocalEmailDrafts(context, next)
                                    }) {
                                        Icon(Icons.Default.Delete, contentDescription = "Delete Draft", tint = c.error)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private data class PurchaseDraftRow(
    val selected: Boolean = true,
    val name: String = "",
    val qty: String = "",
    val mediaUri: String? = null
)

@Composable
fun PurchaseDomainScreen(
    dao: YtDao,
    domain: String
) {
    val context = LocalContext.current
    val items by dao.observePurchases(domain).collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()

    var query by remember { mutableStateOf("") }
    var statusFilter by remember { mutableStateOf("ALL") } // ALL | PENDING | PURCHASED
    var editingItem by remember { mutableStateOf<PurchaseItemEntity?>(null) }
    var deletingItem by remember { mutableStateOf<PurchaseItemEntity?>(null) }

    var editName by remember { mutableStateOf("") }
    var editQty by remember { mutableStateOf("") }
    var editNote by remember { mutableStateOf("") }
    var editMediaUri by remember { mutableStateOf<String?>(null) }

    var pendingCropTargetItem by remember { mutableStateOf<PurchaseItemEntity?>(null) }
    var pendingCropDraftIndex by remember { mutableStateOf<Int?>(null) }
    var pendingCropForEditDialog by remember { mutableStateOf(false) }

    var cropSourceUri by remember { mutableStateOf<Uri?>(null) }
    var cropExistingOriginalPath by remember { mutableStateOf<String?>(null) }
    var cropTitle by remember { mutableStateOf("") }
    var cropPrefix by remember { mutableStateOf("item") }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }
    var statusBanner by remember { mutableStateOf<String?>(null) }

    var fullScreenTitle by remember { mutableStateOf("") }
    var fullScreenPath by remember { mutableStateOf<String?>(null) }
    var fullScreenSubtitle by remember { mutableStateOf("") }
    var fullScreenOnEditCrop by remember { mutableStateOf<(() -> Unit)?>(null) }
    var fullScreenOnReplace by remember { mutableStateOf<(() -> Unit)?>(null) }
    var fullScreenOnRemove by remember { mutableStateOf<(() -> Unit)?>(null) }

    val purchaseGreen = YtTheme.colors.primary
    val purchaseMint = YtTheme.colors.primaryBright

    val drafts = remember {
        mutableStateListOf(
            PurchaseDraftRow(true, "", "", null),
            PurchaseDraftRow(true, "", "", null),
            PurchaseDraftRow(true, "", "", null)
        )
    }

    fun syncCropMetadata() {
        when {
            pendingCropForEditDialog -> {
                val cur = editingItem
                cropTitle = editName.ifBlank { cur?.name ?: "Shopping Item" }
                cropPrefix = "item_${cur?.id ?: System.currentTimeMillis()}"
            }
            pendingCropTargetItem != null -> {
                val target = pendingCropTargetItem
                cropTitle = target?.name ?: "Shopping Item"
                cropPrefix = "item_${target?.id ?: System.currentTimeMillis()}"
            }
            pendingCropDraftIndex != null -> {
                val idx = pendingCropDraftIndex ?: 0
                val row = drafts.getOrNull(idx)
                cropTitle = row?.name?.takeIf { it.isNotBlank() } ?: "New Item ${idx + 1}"
                cropPrefix = "draft_${System.currentTimeMillis()}"
            }
        }
    }

    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            syncCropMetadata()
            cropExistingOriginalPath = null
            cropSourceUri = uri
        } else {
            pendingCropTargetItem = null
            pendingCropDraftIndex = null
            pendingCropForEditDialog = false
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val uri = pendingCameraUri
        pendingCameraUri = null
        if (ok && uri != null) {
            syncCropMetadata()
            cropExistingOriginalPath = null
            cropSourceUri = uri
        } else {
            pendingCropTargetItem = null
            pendingCropDraftIndex = null
            pendingCropForEditDialog = false
        }
    }

    fun launchCameraCapture() {
        val dir = SafeMediaImportManager.mediaRootDir(context, "camera_tmp")
        val photoFile = File(dir, "cam_${System.currentTimeMillis()}.jpg")
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", photoFile)
        pendingCameraUri = uri
        cameraLauncher.launch(uri)
    }

    val domainTitle = when (domain) {
        "furniture" -> "የሚገዙ እቃ / ፈርኒቸር"
        "home_goods" -> "የሚገዙ እቃ / የቤት እቃ"
        "clothing" -> "የሚገዙ ልብሶች/"
        "cosmotics" -> "cosmotics/"
        "food" -> "food/"
        else -> domain
    }

    val activeCropUri = cropSourceUri
    if (activeCropUri != null) {
        ImageCropEditorDialog(
            title = cropTitle.ifBlank { "Shopping Item Image" },
            sourceUri = activeCropUri,
            existingOriginalPath = cropExistingOriginalPath,
            subDir = "purchases",
            prefix = cropPrefix,
            onDismiss = {
                cropSourceUri = null
                cropExistingOriginalPath = null
                pendingCropTargetItem = null
                pendingCropDraftIndex = null
                pendingCropForEditDialog = false
            },
            onResult = { res ->
                val newPath = res.savedFile.absolutePath
                when {
                    pendingCropForEditDialog -> {
                        SafeMediaImportManager.deleteManagedFileIfOwned(context, editMediaUri)
                        editMediaUri = newPath
                        editingItem?.let { cur ->
                            scope.launch {
                                dao.updatePurchase(cur.copy(mediaUri = newPath))
                            }
                            editingItem = cur.copy(mediaUri = newPath)
                        }
                        statusBanner = "Image saved (${res.widthPx}×${res.heightPx}px)."
                    }
                    pendingCropTargetItem != null -> {
                        val target = pendingCropTargetItem
                        if (target != null) {
                            scope.launch {
                                SafeMediaImportManager.deleteManagedFileIfOwned(context, target.mediaUri)
                                dao.updatePurchase(target.copy(mediaUri = newPath))
                            }
                            statusBanner = "Updated photo for '${target.name}' (${res.widthPx}×${res.heightPx}px)."
                        }
                    }
                    pendingCropDraftIndex != null -> {
                        val idx = pendingCropDraftIndex
                        if (idx != null && idx in drafts.indices) {
                            SafeMediaImportManager.deleteManagedFileIfOwned(context, drafts[idx].mediaUri)
                            drafts[idx] = drafts[idx].copy(mediaUri = newPath)
                            statusBanner = "Draft image attached (${res.widthPx}×${res.heightPx}px)."
                        }
                    }
                }
                cropSourceUri = null
                cropExistingOriginalPath = null
                pendingCropTargetItem = null
                pendingCropDraftIndex = null
                pendingCropForEditDialog = false
            }
        )
    }

    val activeFullPath = fullScreenPath
    if (activeFullPath != null) {
        GlobalFullScreenImageDialog(
            title = fullScreenTitle.ifBlank { "Shopping Item Image" },
            filePath = activeFullPath,
            subtitle = fullScreenSubtitle,
            onDismiss = { fullScreenPath = null },
            onEditCrop = fullScreenOnEditCrop,
            onReplace = fullScreenOnReplace,
            onRemove = fullScreenOnRemove
        )
    }

    editingItem?.let { item ->
        AlertDialog(
            onDismissRequest = { editingItem = null },
            title = { Text("Edit Shopping Item") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(value = editName, onValueChange = { editName = it }, label = { Text("Item Name") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = editQty, onValueChange = { editQty = it }, label = { Text("Quantity / Price Note") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = editNote, onValueChange = { editNote = it }, label = { Text("Notes") }, modifier = Modifier.fillMaxWidth())
                    val currentEditMedia = editMediaUri
                    if (!currentEditMedia.isNullOrBlank()) {
                        GlobalInlineImageCard(
                            imagePath = currentEditMedia,
                            itemName = editName.ifBlank { item.name },
                            categoryLabel = domainTitle,
                            qtyOrSize = editQty,
                            note = editNote,
                            onViewFull = {
                                fullScreenTitle = editName.ifBlank { item.name }
                                fullScreenPath = currentEditMedia
                                fullScreenSubtitle = listOfNotNull(
                                    editQty.takeIf { it.isNotBlank() }?.let { "Qty: $it" },
                                    editNote.takeIf { it.isNotBlank() }
                                ).joinToString(" · ")
                                fullScreenOnEditCrop = {
                                    pendingCropTargetItem = null
                                    pendingCropDraftIndex = null
                                    pendingCropForEditDialog = true
                                    syncCropMetadata()
                                    val orig = SafeMediaImportManager.resolveOriginalPath(context, currentEditMedia)
                                    cropExistingOriginalPath = orig
                                    cropSourceUri = SafeMediaImportManager.toReadableUri(orig)
                                }
                                fullScreenOnReplace = {
                                    pendingCropTargetItem = null
                                    pendingCropDraftIndex = null
                                    pendingCropForEditDialog = true
                                    imagePicker.launch(arrayOf("image/*"))
                                }
                                fullScreenOnRemove = {
                                    SafeMediaImportManager.deleteManagedWithOriginal(context, currentEditMedia)
                                    editMediaUri = null
                                }
                            },
                            onEditCrop = {
                                pendingCropTargetItem = null
                                pendingCropDraftIndex = null
                                pendingCropForEditDialog = true
                                syncCropMetadata()
                                val orig = SafeMediaImportManager.resolveOriginalPath(context, currentEditMedia)
                                cropExistingOriginalPath = orig
                                cropSourceUri = SafeMediaImportManager.toReadableUri(orig)
                            },
                            onReplace = {
                                pendingCropTargetItem = null
                                pendingCropDraftIndex = null
                                pendingCropForEditDialog = true
                                imagePicker.launch(arrayOf("image/*"))
                            },
                            onRemove = {
                                SafeMediaImportManager.deleteManagedWithOriginal(context, currentEditMedia)
                                editMediaUri = null
                            }
                        )
                    } else {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    pendingCropTargetItem = null
                                    pendingCropDraftIndex = null
                                    pendingCropForEditDialog = true
                                    imagePicker.launch(arrayOf("image/*"))
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = purchaseGreen, contentColor = YtTheme.colors.onPrimary),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Upload Image", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(
                                onClick = {
                                    pendingCropTargetItem = null
                                    pendingCropDraftIndex = null
                                    pendingCropForEditDialog = true
                                    launchCameraCapture()
                                },
                                border = BorderStroke(1.dp, purchaseGreen.copy(alpha = 0.7f)),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.CameraAlt, contentDescription = null, tint = purchaseGreen, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Camera", color = purchaseMint, fontSize = 12.sp)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (editName.isNotBlank()) {
                            scope.launch {
                                dao.updatePurchase(
                                    item.copy(
                                        name = editName.trim(),
                                        quantity = editQty.trim(),
                                        note = editNote.trim(),
                                        mediaUri = editMediaUri
                                    )
                                )
                            }
                        }
                        editingItem = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = purchaseGreen, contentColor = YtTheme.colors.onPrimary)
                ) { Text("Save", fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { editingItem = null }) { Text("Cancel") } }
        )
    }

    deletingItem?.let { item ->
        AlertDialog(
            onDismissRequest = { deletingItem = null },
            title = { Text("Remove Item?") },
            text = { Text("Delete \"${item.name}\" from $domainTitle?") },
            confirmButton = {
                Button(onClick = {
                    scope.launch {
                        SafeMediaImportManager.deleteManagedWithOriginal(context, item.mediaUri)
                        dao.deletePurchase(item)
                    }
                    deletingItem = null
                }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { deletingItem = null }) { Text("Cancel") } }
        )
    }

    val pendingCount = items.count { !it.purchased }
    val doneCount = items.count { it.purchased }
    val filtered = items.filter { it ->
        (statusFilter == "ALL" || (statusFilter == "PENDING" && !it.purchased) || (statusFilter == "PURCHASED" && it.purchased)) &&
            (query.isBlank() || it.name.contains(query, ignoreCase = true) || it.note.contains(query, ignoreCase = true))
    }

    Column(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(domainTitle, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                Text("Pending: $pendingCount · Purchased: $doneCount", fontSize = 12.sp, color = purchaseMint)
            }
            IconButton(onClick = {
                val summary = items.joinToString("\n") { p ->
                    "${if (p.purchased) "[✓]" else "[ ]"} ${p.name} (${p.quantity}) ${p.note}"
                }
                val intent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_SUBJECT, domainTitle)
                    putExtra(Intent.EXTRA_TEXT, "$domainTitle\n\n$summary")
                }
                context.startActivity(Intent.createChooser(intent, "Share Shopping List"))
            }) { Icon(Icons.Default.Share, contentDescription = "Share List") }
        }

        statusBanner?.let { banner ->
            Surface(
                color = YtTheme.colors.surface,
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, purchaseGreen.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(Modifier.padding(horizontal = 10.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(banner, fontSize = 12.sp, color = purchaseMint, modifier = Modifier.weight(1f))
                    TextButton(onClick = { statusBanner = null }) { Text("OK", fontSize = 11.sp, color = purchaseGreen) }
                }
            }
        }

        // Preserve Sequential Batch Add + Full Inline Unclipped Photo Card per Draft
        Text("Mark & Add Sequentially", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
        drafts.forEachIndexed { idx, row ->
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Checkbox(checked = row.selected, onCheckedChange = { drafts[idx] = row.copy(selected = it) })
                    OutlinedTextField(
                        value = row.name,
                        onValueChange = { drafts[idx] = row.copy(name = it) },
                        label = { Text("Item ${items.size + idx + 1}") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = row.qty,
                        onValueChange = { drafts[idx] = row.copy(qty = it) },
                        label = { Text("Qty") },
                        singleLine = true,
                        modifier = Modifier.width(74.dp)
                    )
                    IconButton(onClick = {
                        pendingCropTargetItem = null
                        pendingCropForEditDialog = false
                        pendingCropDraftIndex = idx
                        imagePicker.launch(arrayOf("image/*"))
                    }) {
                        Icon(
                            if (row.mediaUri.isNullOrBlank()) Icons.Default.AddPhotoAlternate else Icons.Default.Photo,
                            contentDescription = "Upload & Crop Image",
                            tint = if (row.mediaUri.isNullOrBlank()) purchaseGreen else purchaseMint
                        )
                    }
                    IconButton(onClick = {
                        pendingCropTargetItem = null
                        pendingCropForEditDialog = false
                        pendingCropDraftIndex = idx
                        launchCameraCapture()
                    }) {
                        Icon(
                            Icons.Default.CameraAlt,
                            contentDescription = "Capture Photo",
                            tint = purchaseGreen
                        )
                    }
                }
                val draftMedia = row.mediaUri
                if (!draftMedia.isNullOrBlank()) {
                    GlobalInlineImageCard(
                        imagePath = draftMedia,
                        itemName = row.name.ifBlank { "Draft Item ${items.size + idx + 1}" },
                        categoryLabel = "$domainTitle · Draft",
                        qtyOrSize = row.qty,
                        onViewFull = {
                            fullScreenTitle = row.name.ifBlank { "Draft Item ${items.size + idx + 1}" }
                            fullScreenPath = draftMedia
                            fullScreenSubtitle = row.qty.takeIf { it.isNotBlank() }?.let { "Qty: $it" }.orEmpty()
                            fullScreenOnEditCrop = {
                                pendingCropTargetItem = null
                                pendingCropForEditDialog = false
                                pendingCropDraftIndex = idx
                                syncCropMetadata()
                                val orig = SafeMediaImportManager.resolveOriginalPath(context, draftMedia)
                                cropExistingOriginalPath = orig
                                cropSourceUri = SafeMediaImportManager.toReadableUri(orig)
                            }
                            fullScreenOnReplace = {
                                pendingCropTargetItem = null
                                pendingCropForEditDialog = false
                                pendingCropDraftIndex = idx
                                imagePicker.launch(arrayOf("image/*"))
                            }
                            fullScreenOnRemove = {
                                SafeMediaImportManager.deleteManagedWithOriginal(context, draftMedia)
                                drafts[idx] = drafts[idx].copy(mediaUri = null)
                            }
                        },
                        onEditCrop = {
                            pendingCropTargetItem = null
                            pendingCropForEditDialog = false
                            pendingCropDraftIndex = idx
                            syncCropMetadata()
                            val orig = SafeMediaImportManager.resolveOriginalPath(context, draftMedia)
                            cropExistingOriginalPath = orig
                            cropSourceUri = SafeMediaImportManager.toReadableUri(orig)
                        },
                        onReplace = {
                            pendingCropTargetItem = null
                            pendingCropForEditDialog = false
                            pendingCropDraftIndex = idx
                            imagePicker.launch(arrayOf("image/*"))
                        },
                        onRemove = {
                            SafeMediaImportManager.deleteManagedWithOriginal(context, draftMedia)
                            drafts[idx] = drafts[idx].copy(mediaUri = null)
                        }
                    )
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { drafts.add(PurchaseDraftRow(true, "", "", null)) }) { Text("+ Row") }
            Button(
                onClick = {
                    val selected = drafts.filter { it.selected && it.name.isNotBlank() }
                    if (selected.isNotEmpty()) {
                        scope.launch {
                            dao.insertPurchases(
                                selected.map {
                                    PurchaseItemEntity(
                                        domain = domain,
                                        name = it.name.trim(),
                                        quantity = it.qty.trim(),
                                        note = "",
                                        purchased = false,
                                        mediaUri = it.mediaUri
                                    )
                                }
                            )
                            drafts.clear()
                            drafts.addAll(
                                listOf(
                                    PurchaseDraftRow(true, "", "", null),
                                    PurchaseDraftRow(true, "", "", null),
                                    PurchaseDraftRow(true, "", "", null)
                                )
                            )
                        }
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = purchaseGreen, contentColor = YtTheme.colors.onPrimary)
            ) { Text("Add Marked Items", fontWeight = FontWeight.Bold) }
        }

        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            label = { Text("Search items...") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("ALL", "PENDING", "PURCHASED").forEach { st ->
                FilterChip(
                    selected = statusFilter == st,
                    onClick = { statusFilter = st },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = purchaseGreen.copy(alpha = 0.22f),
                        selectedLabelColor = purchaseMint
                    ),
                    label = { Text(st, fontSize = 11.sp) }
                )
            }
        }

        val purchaseSectionKey = "yibe_purchase_$domain"
        val purchaseDisplayConfig by rememberSectionDisplayConfig(
            sectionKey = purchaseSectionKey,
            defaultViewMode = GlobalViewMode.DETAILED_LIST
        )
        var multiSelectActive by remember { mutableStateOf(false) }
        var selectedIds by remember { mutableStateOf(emptySet<String>()) }
        var confirmBulkDelete by remember { mutableStateOf(false) }

        val purchaseDisplayItems = remember(filtered, domainTitle) {
            filtered.map { item ->
                GlobalDisplayItem(
                    data = item,
                    id = "pur_${item.id}",
                    title = item.name,
                    subtitle = listOfNotNull(
                        item.quantity.takeIf { it.isNotBlank() }?.let { "Qty: $it" },
                        item.note.takeIf { it.isNotBlank() }
                    ).joinToString(" · "),
                    typeLabel = if (item.purchased) "Purchased" else "Pending",
                    sizeLabel = item.quantity.ifBlank { domainTitle },
                    sizeSortValue = item.id.toDouble(),
                    dateLabel = if (item.purchased) "Done" else "Pending",
                    dateSortEpochMs = item.id,
                    imagePath = item.mediaUri,
                    isChecked = item.purchased
                )
            }
        }
        val purchaseResult = remember(purchaseDisplayItems, purchaseDisplayConfig) {
            applyDisplayFilterAndSort(purchaseDisplayItems, purchaseDisplayConfig)
        }

        if (confirmBulkDelete) {
            val targets = purchaseResult.visibleItems.filter { selectedIds.contains(it.id) }.map { it.data }
            AlertDialog(
                onDismissRequest = { confirmBulkDelete = false },
                title = { Text("Remove ${targets.size} Item(s)?") },
                text = { Text("Delete selected items from $domainTitle?") },
                confirmButton = {
                    Button(onClick = {
                        scope.launch {
                            targets.forEach {
                                SafeMediaImportManager.deleteManagedWithOriginal(context, it.mediaUri)
                                dao.deletePurchase(it)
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

        GlobalSectionToolbar(
            sectionKey = purchaseSectionKey,
            sectionTitle = domainTitle,
            config = purchaseDisplayConfig,
            visibleCount = purchaseResult.visibleItems.size,
            hiddenCount = purchaseResult.hiddenCount,
            multiSelectActive = multiSelectActive,
            selectedCount = selectedIds.size,
            onToggleMultiSelect = {
                multiSelectActive = !multiSelectActive
                if (!multiSelectActive) selectedIds = emptySet()
            },
            onSelectAll = { selectedIds = purchaseResult.visibleItems.map { it.id }.toSet() },
            onClearSelection = { selectedIds = emptySet() },
            onBulkHideOrUnhide = { hide ->
                GlobalDisplayStore.setItemsHidden(context, purchaseSectionKey, selectedIds, hide)
                selectedIds = emptySet()
            },
            onBulkDelete = { if (selectedIds.isNotEmpty()) confirmBulkDelete = true }
        )

        if (purchaseDisplayConfig.viewMode == GlobalViewMode.DETAILED_LIST) {
            if (purchaseResult.visibleItems.isEmpty()) {
                GlobalCollectionContainer(
                    result = purchaseResult,
                    config = purchaseDisplayConfig,
                    scrollable = false,
                    emptyTitle = "No Shopping Items",
                    emptySubtitle = "Add items above or adjust status filter.",
                    onShowHiddenClick = { GlobalDisplayStore.setShowHiddenFiles(context, purchaseSectionKey, true) }
                )
            } else {
                LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(purchaseResult.visibleItems, key = { it.id }) { dItem ->
                        val item = dItem.data
                        val isHiddenItem = dItem.isHiddenFlagged
                        Card(
                            colors = CardDefaults.cardColors(containerColor = YtTheme.colors.surface),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(
                                1.dp,
                                when {
                                    selectedIds.contains(dItem.id) -> ViewTealBright
                                    !item.mediaUri.isNullOrBlank() -> purchaseGreen.copy(alpha = 0.45f)
                                    else -> YtTheme.colors.border
                                }
                            )
                        ) {
                            Column(Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    if (multiSelectActive) {
                                        Checkbox(
                                            checked = selectedIds.contains(dItem.id),
                                            onCheckedChange = {
                                                selectedIds = if (selectedIds.contains(dItem.id)) selectedIds - dItem.id else selectedIds + dItem.id
                                            }
                                        )
                                    }
                                    Checkbox(
                                        checked = item.purchased,
                                        onCheckedChange = { checked -> scope.launch { dao.updatePurchase(item.copy(purchased = checked)) } }
                                    )
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            if (isHiddenItem) "${item.name} [HIDDEN]" else item.name,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isHiddenItem) YtTheme.colors.warning else YtTheme.colors.onSurface,
                                            textDecoration = if (item.purchased) TextDecoration.LineThrough else TextDecoration.None
                                        )
                                        Text(
                                            listOfNotNull(
                                                item.quantity.takeIf { it.isNotBlank() }?.let { "Qty: $it" },
                                                item.note.takeIf { it.isNotBlank() }
                                            ).joinToString(" · "),
                                            fontSize = 12.sp,
                                            color = YtTheme.colors.textMuted
                                        )
                                    }
                                    if (item.mediaUri.isNullOrBlank()) {
                                        IconButton(onClick = {
                                            pendingCropDraftIndex = null
                                            pendingCropForEditDialog = false
                                            pendingCropTargetItem = item
                                            imagePicker.launch(arrayOf("image/*"))
                                        }) {
                                            Icon(Icons.Default.AddPhotoAlternate, contentDescription = "Upload & Crop Photo", tint = purchaseGreen)
                                        }
                                        IconButton(onClick = {
                                            pendingCropDraftIndex = null
                                            pendingCropForEditDialog = false
                                            pendingCropTargetItem = item
                                            launchCameraCapture()
                                        }) {
                                            Icon(Icons.Default.CameraAlt, contentDescription = "Capture Photo", tint = purchaseMint)
                                        }
                                    }
                                    IconButton(onClick = { GlobalDisplayStore.toggleItemHidden(context, purchaseSectionKey, dItem.id) }) {
                                        Icon(
                                            if (isHiddenItem) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                            contentDescription = "Hide/Unhide",
                                            tint = ViewTealBright
                                        )
                                    }
                                    IconButton(onClick = {
                                        editingItem = item
                                        editName = item.name
                                        editQty = item.quantity
                                        editNote = item.note
                                        editMediaUri = item.mediaUri
                                    }) { Icon(Icons.Default.Edit, contentDescription = "Edit", tint = YtTheme.colors.onSurface) }
                                    IconButton(onClick = { deletingItem = item }) { Icon(Icons.Default.Delete, contentDescription = "Delete", tint = YtTheme.colors.error) }
                                }

                                val itemMedia = item.mediaUri
                                if (!itemMedia.isNullOrBlank()) {
                                    GlobalInlineImageCard(
                                        imagePath = itemMedia,
                                        itemName = item.name,
                                        categoryLabel = domainTitle,
                                        qtyOrSize = item.quantity,
                                        note = item.note,
                                        onViewFull = {
                                            fullScreenTitle = item.name
                                            fullScreenPath = itemMedia
                                            fullScreenSubtitle = listOfNotNull(
                                                item.quantity.takeIf { it.isNotBlank() }?.let { "Qty: $it" },
                                                item.note.takeIf { it.isNotBlank() }
                                            ).joinToString(" · ")
                                            fullScreenOnEditCrop = {
                                                pendingCropDraftIndex = null
                                                pendingCropForEditDialog = false
                                                pendingCropTargetItem = item
                                                syncCropMetadata()
                                                val orig = SafeMediaImportManager.resolveOriginalPath(context, itemMedia)
                                                cropExistingOriginalPath = orig
                                                cropSourceUri = SafeMediaImportManager.toReadableUri(orig)
                                            }
                                            fullScreenOnReplace = {
                                                pendingCropDraftIndex = null
                                                pendingCropForEditDialog = false
                                                pendingCropTargetItem = item
                                                imagePicker.launch(arrayOf("image/*"))
                                            }
                                            fullScreenOnRemove = {
                                                scope.launch {
                                                    SafeMediaImportManager.deleteManagedWithOriginal(context, itemMedia)
                                                    dao.updatePurchase(item.copy(mediaUri = null))
                                                }
                                                statusBanner = "Removed photo from '${item.name}'."
                                            }
                                        },
                                        onEditCrop = {
                                            pendingCropDraftIndex = null
                                            pendingCropForEditDialog = false
                                            pendingCropTargetItem = item
                                            syncCropMetadata()
                                            val orig = SafeMediaImportManager.resolveOriginalPath(context, itemMedia)
                                            cropExistingOriginalPath = orig
                                            cropSourceUri = SafeMediaImportManager.toReadableUri(orig)
                                        },
                                        onReplace = {
                                            pendingCropDraftIndex = null
                                            pendingCropForEditDialog = false
                                            pendingCropTargetItem = item
                                            imagePicker.launch(arrayOf("image/*"))
                                        },
                                        onRemove = {
                                            scope.launch {
                                                SafeMediaImportManager.deleteManagedWithOriginal(context, itemMedia)
                                                dao.updatePurchase(item.copy(mediaUri = null))
                                            }
                                            statusBanner = "Removed photo from '${item.name}'."
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        } else {
            GlobalCollectionContainer(
                result = purchaseResult,
                config = purchaseDisplayConfig,
                scrollable = true,
                modifier = Modifier.weight(1f),
                emptyTitle = "No Shopping Items",
                emptySubtitle = "Add items above or adjust status filter.",
                multiSelectActive = multiSelectActive,
                selectedIds = selectedIds,
                onToggleSelect = { dItem ->
                    selectedIds = if (selectedIds.contains(dItem.id)) selectedIds - dItem.id else selectedIds + dItem.id
                },
                onImageClick = { dItem ->
                    val item = dItem.data
                    val path = item.mediaUri
                    if (!path.isNullOrBlank()) {
                        fullScreenTitle = item.name
                        fullScreenPath = path
                        fullScreenSubtitle = listOfNotNull(
                            item.quantity.takeIf { it.isNotBlank() }?.let { "Qty: $it" },
                            item.note.takeIf { it.isNotBlank() }
                        ).joinToString(" · ")
                        fullScreenOnEditCrop = {
                            pendingCropDraftIndex = null
                            pendingCropForEditDialog = false
                            pendingCropTargetItem = item
                            syncCropMetadata()
                            val orig = SafeMediaImportManager.resolveOriginalPath(context, path)
                            cropExistingOriginalPath = orig
                            cropSourceUri = SafeMediaImportManager.toReadableUri(orig)
                        }
                        fullScreenOnReplace = {
                            pendingCropDraftIndex = null
                            pendingCropForEditDialog = false
                            pendingCropTargetItem = item
                            imagePicker.launch(arrayOf("image/*"))
                        }
                        fullScreenOnRemove = {
                            scope.launch {
                                SafeMediaImportManager.deleteManagedWithOriginal(context, path)
                                dao.updatePurchase(item.copy(mediaUri = null))
                            }
                            statusBanner = "Removed photo from '${item.name}'."
                        }
                    }
                },
                onEdit = { dItem ->
                    val item = dItem.data
                    editingItem = item
                    editName = item.name
                    editQty = item.quantity
                    editNote = item.note
                    editMediaUri = item.mediaUri
                },
                onDelete = { deletingItem = it.data },
                onToggleHidden = { GlobalDisplayStore.toggleItemHidden(context, purchaseSectionKey, it.id) },
                onShowHiddenClick = { GlobalDisplayStore.setShowHiddenFiles(context, purchaseSectionKey, true) },
                customRowActions = { dItem ->
                    val item = dItem.data
                    Checkbox(
                        checked = item.purchased,
                        onCheckedChange = { checked -> scope.launch { dao.updatePurchase(item.copy(purchased = checked)) } }
                    )
                    if (item.mediaUri.isNullOrBlank()) {
                        IconButton(onClick = {
                            pendingCropDraftIndex = null
                            pendingCropForEditDialog = false
                            pendingCropTargetItem = item
                            imagePicker.launch(arrayOf("image/*"))
                        }, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Default.AddPhotoAlternate, contentDescription = "Photo", tint = purchaseGreen, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            )
        }
    }
}

@Composable
fun AsbezaManagerScreen(dao: YtDao) {
    val context = LocalContext.current
    val items by dao.observeAsbeza().collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()

    var query by remember { mutableStateOf("") }
    var sortAlpha by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<AsbezaItemEntity?>(null) }
    var deleting by remember { mutableStateOf<AsbezaItemEntity?>(null) }
    var editName by remember { mutableStateOf("") }
    var editQty by remember { mutableStateOf("") }

    val drafts = remember {
        mutableStateListOf(
            Triple(true, "", ""),
            Triple(true, "", "")
        )
    }

    editing?.let { item ->
        AlertDialog(
            onDismissRequest = { editing = null },
            title = { Text("Edit Asbeza Item") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = editName, onValueChange = { editName = it }, label = { Text("አይነት") })
                    OutlinedTextField(value = editQty, onValueChange = { editQty = it }, label = { Text("መጠን") })
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (editName.isNotBlank()) {
                        scope.launch { dao.updateAsbeza(item.copy(name = editName.trim(), quantity = editQty.trim())) }
                    }
                    editing = null
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { editing = null }) { Text("Cancel") } }
        )
    }

    deleting?.let { item ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("Delete Asbeza Item?") },
            text = { Text("Remove \"${item.name}\"?") },
            confirmButton = {
                Button(onClick = {
                    scope.launch { dao.deleteAsbeza(item) }
                    deleting = null
                }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("Cancel") } }
        )
    }

    val asbezaConfig by rememberSectionDisplayConfig(sectionKey = "yibe_asbeza")
    var multiSelectActive by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf(emptySet<String>()) }
    var confirmBulkDelete by remember { mutableStateOf(false) }

    val filtered = remember(items, query, sortAlpha) {
        val f = items.filter { query.isBlank() || it.name.contains(query, ignoreCase = true) || it.quantity.contains(query, ignoreCase = true) }
        if (sortAlpha) f.sortedBy { it.name.lowercase() } else f
    }
    val displayItems = remember(filtered) {
        filtered.map { item ->
            GlobalDisplayItem(
                data = item,
                id = "asb_${item.id}",
                title = "${item.sortOrder}. ${item.name}",
                subtitle = item.quantity.ifBlank { "Asbeza item" },
                typeLabel = "Asbeza",
                sizeLabel = item.quantity,
                sizeSortValue = item.sortOrder.toDouble(),
                dateLabel = "#${item.sortOrder}",
                dateSortEpochMs = item.sortOrder.toLong()
            )
        }
    }
    val displayResult = remember(displayItems, asbezaConfig) {
        applyDisplayFilterAndSort(displayItems, asbezaConfig)
    }

    if (confirmBulkDelete) {
        val targets = displayResult.visibleItems.filter { selectedIds.contains(it.id) }.map { it.data }
        AlertDialog(
            onDismissRequest = { confirmBulkDelete = false },
            title = { Text("Delete ${targets.size} Asbeza Item(s)?") },
            text = { Text("Remove selected items from Asbeza list?") },
            confirmButton = {
                Button(onClick = {
                    scope.launch { targets.forEach { dao.deleteAsbeza(it) } }
                    selectedIds = emptySet()
                    multiSelectActive = false
                    confirmBulkDelete = false
                }) { Text("Delete All") }
            },
            dismissButton = { TextButton(onClick = { confirmBulkDelete = false }) { Text("Cancel") } }
        )
    }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Asbeza (${items.size} items)", fontWeight = FontWeight.Bold, fontSize = 18.sp)
            Row {
                FilterChip(selected = sortAlpha, onClick = { sortAlpha = !sortAlpha }, label = { Text("A-Z", fontSize = 11.sp) })
                IconButton(onClick = {
                    val txt = items.joinToString("\n") { "${it.sortOrder}. ${it.name} — ${it.quantity}" }
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_SUBJECT, "Asbeza List")
                        putExtra(Intent.EXTRA_TEXT, "Asbeza List\n\n$txt")
                    }
                    context.startActivity(Intent.createChooser(intent, "Share Asbeza"))
                }) { Icon(Icons.Default.Share, contentDescription = "Share") }
            }
        }
        drafts.forEachIndexed { idx, row ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Checkbox(checked = row.first, onCheckedChange = { drafts[idx] = row.copy(first = it) })
                OutlinedTextField(value = row.second, onValueChange = { drafts[idx] = row.copy(second = it) }, label = { Text("አይነት ${items.size + idx + 1}") }, singleLine = true, modifier = Modifier.weight(1f))
                OutlinedTextField(value = row.third, onValueChange = { drafts[idx] = row.copy(third = it) }, label = { Text("መጠን") }, singleLine = true, modifier = Modifier.width(86.dp))
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { drafts.add(Triple(true, "", "")) }) { Text("+ Row") }
            Button(onClick = {
                val selected = drafts.filter { it.first && it.second.isNotBlank() }
                if (selected.isNotEmpty()) {
                    scope.launch {
                        val start = items.size
                        dao.insertAsbezaBatch(selected.mapIndexed { i, it ->
                            AsbezaItemEntity(sortOrder = start + i + 1, name = it.second.trim(), quantity = it.third.trim())
                        })
                        drafts.clear()
                        drafts.addAll(listOf(Triple(true, "", ""), Triple(true, "", "")))
                    }
                }
            }) { Text("Add Marked Items") }
        }
        OutlinedTextField(value = query, onValueChange = { query = it }, label = { Text("Search Asbeza items...") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        GlobalSectionToolbar(
            sectionKey = "yibe_asbeza",
            sectionTitle = "Yibe · Asbeza List",
            config = asbezaConfig,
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
                GlobalDisplayStore.setItemsHidden(context, "yibe_asbeza", selectedIds, hide)
                selectedIds = emptySet()
            },
            onBulkDelete = { if (selectedIds.isNotEmpty()) confirmBulkDelete = true }
        )
        GlobalCollectionContainer(
            result = displayResult,
            config = asbezaConfig,
            scrollable = true,
            modifier = Modifier.weight(1f),
            emptyTitle = "No Asbeza Items Found",
            emptySubtitle = "Add grocery items above or reveal hidden entries.",
            multiSelectActive = multiSelectActive,
            selectedIds = selectedIds,
            onToggleSelect = { d ->
                selectedIds = if (selectedIds.contains(d.id)) selectedIds - d.id else selectedIds + d.id
            },
            onEdit = { d -> editing = d.data; editName = d.data.name; editQty = d.data.quantity },
            onDelete = { deleting = it.data },
            onToggleHidden = { GlobalDisplayStore.toggleItemHidden(context, "yibe_asbeza", it.id) },
            onShowHiddenClick = { GlobalDisplayStore.setShowHiddenFiles(context, "yibe_asbeza", true) }
        )
    }
}

private fun parseHhMmMinutes(hhmm: String): Int {
    val parts = hhmm.trim().split(":")
    val h = parts.getOrNull(0)?.toIntOrNull()?.coerceIn(0, 23) ?: 0
    val m = parts.getOrNull(1)?.toIntOrNull()?.coerceIn(0, 59) ?: 0
    return h * 60 + m
}

@Composable
fun DailyScheduleManagerScreen(
    dao: YtDao,
    dailyUserName: String = "",
    onSaveDailyUserName: ((String) -> Unit)? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val crypto = remember(context) { KeystoreCryptoManager(context) }

    val slots by dao.observeSchedule().collectAsState(initial = emptyList())
    val smartPrograms by dao.observeSmartDailyPrograms().collectAsState(initial = emptyList())
    val smartHistory by dao.observeSmartDailyHistory().collectAsState(initial = emptyList())

    var activeTab by remember { mutableStateOf("WEEKLY") } // WEEKLY | SMART
    var selectedDay by remember { mutableStateOf("Monday") }
    var editingSlot by remember { mutableStateOf<DailyScheduleSlotEntity?>(null) }
    var timeRangeInput by remember { mutableStateOf("") }
    var programInput by remember { mutableStateOf("") }
    var slotAlarmInput by remember { mutableStateOf(false) }

    var showAddSlotDialog by remember { mutableStateOf(false) }
    var addSlotDay by remember { mutableStateOf("Monday") }
    var addSlotTimeRange by remember { mutableStateOf("12:00-1:30") }
    var addSlotProgram by remember { mutableStateOf("") }
    var addSlotAlarm by remember { mutableStateOf(true) }

    suspend fun syncSlotAlarm(slot: DailyScheduleSlotEntity, alarmOn: Boolean) {
        val updatedSlot = slot.copy(alarmEnabled = alarmOn)
        dao.updateScheduleSlot(updatedSlot)
        val existing = dao.getAllSmartDailyProgramsSync().firstOrNull { it.linkedSlotId == slot.id }
        if (!alarmOn) {
            if (existing != null) {
                dao.upsertSmartDailyProgram(existing.copy(reminderEnabled = false))
                DailyScheduleAlarmScheduler.cancelProgram(context, existing.id)
            }
            return
        }
        val parsed = DailyScheduleAlarmScheduler.parseScheduleTimeRange(updatedSlot.timeRange) ?: return
        val candidate = SmartDailyProgramEntity(
            id = existing?.id ?: 0L,
            dayKey = updatedSlot.dayName,
            title = updatedSlot.program.trim().ifBlank { "${updatedSlot.dayName} (${updatedSlot.timeRange})" },
            description = "${updatedSlot.dayName} · ${updatedSlot.timeRange}",
            startTimeHHMM = parsed.first,
            endTimeHHMM = parsed.second,
            repeatMode = "WEEKLY",
            reminderEnabled = true,
            soundKey = existing?.soundKey ?: "ALARM_TONE",
            status = "UPCOMING",
            extendedMinutes = 0,
            lastStartDateIso = "",
            lastEndDateIso = "",
            linkedSlotId = updatedSlot.id,
            updatedAt = System.currentTimeMillis()
        )
        val savedId = dao.upsertSmartDailyProgram(candidate)
        DailyScheduleAlarmScheduler.scheduleProgram(context, candidate.copy(id = savedId))
    }

    var greetingNameInput by remember(dailyUserName) {
        mutableStateOf(dailyUserName.ifBlank { crypto.getUserSettings().dailyUserName })
    }
    var showProgramDialog by remember { mutableStateOf(false) }
    var editingSmart by remember { mutableStateOf<SmartDailyProgramEntity?>(null) }
    var smartTitle by remember { mutableStateOf("") }
    var smartDesc by remember { mutableStateOf("") }
    var smartDayKey by remember { mutableStateOf("DAILY") }
    var smartStart by remember { mutableStateOf("08:00") }
    var smartEnd by remember { mutableStateOf("09:00") }
    var smartRepeat by remember { mutableStateOf("DAILY") }
    var smartSound by remember { mutableStateOf("ALARM_TONE") }
    var smartReminder by remember { mutableStateOf(true) }

    var testStartProgram by remember { mutableStateOf<SmartDailyProgramEntity?>(null) }
    var testEndProgram by remember { mutableStateOf<SmartDailyProgramEntity?>(null) }
    var deletingSmart by remember { mutableStateOf<SmartDailyProgramEntity?>(null) }

    var nowEpochMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            nowEpochMs = System.currentTimeMillis()
            delay(1000L)
        }
    }

    val nowCal = remember(nowEpochMs) { Calendar.getInstance().apply { timeInMillis = nowEpochMs } }
    val nowMinutes = nowCal.get(Calendar.HOUR_OF_DAY) * 60 + nowCal.get(Calendar.MINUTE)
    val todayIso = remember(nowEpochMs) { SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(nowEpochMs)) }

    fun openSmartEditor(existing: SmartDailyProgramEntity?) {
        editingSmart = existing
        if (existing == null) {
            smartTitle = ""
            smartDesc = ""
            smartDayKey = "DAILY"
            smartStart = "08:00"
            smartEnd = "09:00"
            smartRepeat = "DAILY"
            smartSound = "ALARM_TONE"
            smartReminder = true
        } else {
            smartTitle = existing.title
            smartDesc = existing.description
            smartDayKey = existing.dayKey
            smartStart = existing.startTimeHHMM
            smartEnd = existing.endTimeHHMM
            smartRepeat = existing.repeatMode
            smartSound = existing.soundKey
            smartReminder = existing.reminderEnabled
        }
        showProgramDialog = true
    }

    val overlapWarning = remember(smartPrograms, smartStart, smartEnd, smartDayKey, editingSmart) {
        val sMin = parseHhMmMinutes(smartStart)
        val eMin = parseHhMmMinutes(smartEnd)
        if (eMin <= sMin) {
            "End time should be after Start time."
        } else {
            val conflict = smartPrograms.firstOrNull { p ->
                p.id != (editingSmart?.id ?: -1L) &&
                    (p.dayKey == smartDayKey || p.dayKey == "DAILY" || smartDayKey == "DAILY") &&
                    parseHhMmMinutes(p.startTimeHHMM) < eMin &&
                    sMin < parseHhMmMinutes(p.endTimeHHMM)
            }
            conflict?.let { "Time overlaps with \"${it.title}\" (${it.startTimeHHMM}–${it.endTimeHHMM})" }
        }
    }

    if (showProgramDialog) {
        AlertDialog(
            onDismissRequest = { showProgramDialog = false },
            title = { Text(if (editingSmart == null) "አዲስ የቀን ፕሮግራም (New Program)" else "Edit Program") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(value = smartTitle, onValueChange = { smartTitle = it }, label = { Text("Program Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = smartDesc, onValueChange = { smartDesc = it }, label = { Text("Description / Purpose") }, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = smartStart, onValueChange = { smartStart = it }, label = { Text("Start (HH:MM)") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = smartEnd, onValueChange = { smartEnd = it }, label = { Text("End (HH:MM)") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    Text("Day", fontSize = 11.sp, color = YtTheme.colors.textMuted)
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("DAILY", "MON", "TUE", "WED", "THU", "FRI", "SAT", "SUN").forEach { d ->
                            FilterChip(selected = smartDayKey == d, onClick = { smartDayKey = d }, label = { Text(d, fontSize = 11.sp) })
                        }
                    }
                    Text("Repeat Mode", fontSize = 11.sp, color = YtTheme.colors.textMuted)
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("DAILY", "WEEKDAYS", "WEEKLY", "ONCE").forEach { r ->
                            FilterChip(selected = smartRepeat == r, onClick = { smartRepeat = r }, label = { Text(r, fontSize = 11.sp) })
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Start & End Alarm Reminders", fontSize = 12.sp)
                        Switch(checked = smartReminder, onCheckedChange = { smartReminder = it })
                    }
                    overlapWarning?.let { warn ->
                        Text(warn, color = YtTheme.colors.warning, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    val cleanTitle = smartTitle.trim()
                    if (cleanTitle.isEmpty()) return@Button
                    val cur = editingSmart
                    val candidate = SmartDailyProgramEntity(
                        id = cur?.id ?: 0L,
                        dayKey = smartDayKey,
                        title = cleanTitle,
                        description = smartDesc.trim(),
                        startTimeHHMM = smartStart.trim(),
                        endTimeHHMM = smartEnd.trim(),
                        repeatMode = smartRepeat,
                        reminderEnabled = smartReminder,
                        soundKey = smartSound,
                        status = cur?.status ?: "UPCOMING",
                        extendedMinutes = cur?.extendedMinutes ?: 0,
                        lastStartDateIso = cur?.lastStartDateIso.orEmpty(),
                        lastEndDateIso = cur?.lastEndDateIso.orEmpty(),
                        updatedAt = System.currentTimeMillis()
                    )
                    scope.launch {
                        val savedId = dao.upsertSmartDailyProgram(candidate)
                        DailyScheduleAlarmScheduler.scheduleProgram(context, candidate.copy(id = savedId))
                    }
                    showProgramDialog = false
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showProgramDialog = false }) { Text("Cancel") } }
        )
    }

    deletingSmart?.let { target ->
        AlertDialog(
            onDismissRequest = { deletingSmart = null },
            title = { Text("Delete Daily Program?") },
            text = { Text("Remove \"${target.title}\" (${target.startTimeHHMM}–${target.endTimeHHMM})?") },
            confirmButton = {
                Button(onClick = {
                    scope.launch {
                        DailyScheduleAlarmScheduler.cancelProgram(context, target.id)
                        if (target.linkedSlotId > 0L) {
                            dao.getScheduleSlotById(target.linkedSlotId)?.let { slot ->
                                dao.updateScheduleSlot(slot.copy(alarmEnabled = false))
                            }
                        }
                        dao.deleteSmartDailyProgram(target)
                    }
                    deletingSmart = null
                }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { deletingSmart = null }) { Text("Cancel") } }
        )
    }

    testStartProgram?.let { prog ->
        val nameLabel = greetingNameInput.trim().ifBlank { "ወዳጄ" }
        AlertDialog(
            onDismissRequest = { testStartProgram = null },
            title = { Text("የቀን ውሎ · Start Alarm", color = YtTheme.colors.primary, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("ሰላም $nameLabel! አሁን ${prog.startTimeHHMM} ሰዓት ሆኗል።", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    Text("${prog.title} (${prog.startTimeHHMM} – ${prog.endTimeHHMM})", fontSize = 13.sp)
                    if (prog.description.isNotBlank()) Text(prog.description, fontSize = 12.sp, color = YtTheme.colors.textMuted)
                }
            },
            confirmButton = {
                Button(onClick = {
                    scope.launch {
                        dao.upsertSmartDailyProgram(prog.copy(status = "ACTIVE_NOW", lastStartDateIso = todayIso))
                    }
                    testStartProgram = null
                }) { Text("እሺ / START") }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TextButton(onClick = {
                        context.sendBroadcast(Intent(context, DailyScheduleAlarmReceiver::class.java).apply {
                            action = DailyScheduleAlarmScheduler.ACTION_USER_SNOOZE
                            putExtra("program_id", prog.id)
                        })
                        testStartProgram = null
                    }) { Text("Snooze 5m") }
                    TextButton(onClick = { testStartProgram = null }) { Text("Dismiss") }
                }
            }
        )
    }

    testEndProgram?.let { prog ->
        AlertDialog(
            onDismissRequest = { testEndProgram = null },
            title = { Text("የፕሮግራም መጠናቀቂያ ምርመራ", color = YtTheme.colors.primary, fontWeight = FontWeight.Bold) },
            text = {
                Text("የ${prog.title} ፕሮግራም ጊዜ ተጠናቋል። ተግባሩን ጨርሰሃል?", fontSize = 14.sp)
            },
            confirmButton = {
                Button(onClick = {
                    scope.launch {
                        dao.upsertSmartDailyProgram(prog.copy(status = "COMPLETED", lastEndDateIso = todayIso, extendedMinutes = 0))
                        if (prog.linkedSlotId > 0L) {
                            dao.getScheduleSlotById(prog.linkedSlotId)?.let { slot ->
                                dao.updateScheduleSlot(slot.copy(completed = true))
                            }
                        }
                        dao.insertSmartDailyHistory(
                            SmartDailyHistoryEntity(
                                programId = prog.id,
                                title = prog.title,
                                dateIso = todayIso,
                                startTimeHHMM = prog.startTimeHHMM,
                                endTimeHHMM = prog.endTimeHHMM,
                                status = "COMPLETED",
                                extendedMinutes = prog.extendedMinutes
                            )
                        )
                    }
                    testEndProgram = null
                }) { Text("YES / ጨርሻለሁ") }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = {
                        scope.launch {
                            dao.upsertSmartDailyProgram(prog.copy(status = "NOT_COMPLETED", lastEndDateIso = todayIso))
                            dao.insertSmartDailyHistory(
                                SmartDailyHistoryEntity(
                                    programId = prog.id,
                                    title = prog.title,
                                    dateIso = todayIso,
                                    startTimeHHMM = prog.startTimeHHMM,
                                    endTimeHHMM = prog.endTimeHHMM,
                                    status = "NOT_COMPLETED",
                                    extendedMinutes = prog.extendedMinutes
                                )
                            )
                        }
                        testEndProgram = null
                    }) { Text("NO") }
                    TextButton(onClick = {
                        scope.launch {
                            val updated = prog.copy(status = "ACTIVE_NOW", extendedMinutes = prog.extendedMinutes + 15)
                            dao.upsertSmartDailyProgram(updated)
                            DailyScheduleAlarmScheduler.scheduleProgram(context, updated)
                        }
                        testEndProgram = null
                    }) { Text("+15m ቀጥል") }
                }
            }
        )
    }

    editingSlot?.let { slot ->
        val parsedPreview = remember(timeRangeInput) {
            DailyScheduleAlarmScheduler.parseScheduleTimeRange(timeRangeInput)
        }
        AlertDialog(
            onDismissRequest = { editingSlot = null },
            title = { Text("${slot.dayName} · Edit Time & Program") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = timeRangeInput,
                        onValueChange = { timeRangeInput = it },
                        label = { Text("Time (e.g. 12:00-1:30 or 6:00-7:30 AM)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = programInput,
                        onValueChange = { programInput = it },
                        label = { Text("Program / Activity (e.g. gym)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("Auto Start & End Alarm (አላርም)", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            Text(
                                parsedPreview?.let { "${it.first} → ${it.second}" } ?: "Format: 12:00-1:30",
                                fontSize = 11.sp,
                                color = if (parsedPreview != null) YtTheme.colors.primary else YtTheme.colors.warning
                            )
                        }
                        Switch(
                            checked = slotAlarmInput,
                            enabled = parsedPreview != null || !slotAlarmInput,
                            onCheckedChange = { slotAlarmInput = it }
                        )
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    val cleanRange = timeRangeInput.trim().ifBlank { slot.timeRange }
                    val updated = slot.copy(
                        timeRange = cleanRange,
                        program = programInput.trim(),
                        alarmEnabled = slotAlarmInput
                    )
                    scope.launch { syncSlotAlarm(updated, slotAlarmInput) }
                    editingSlot = null
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { editingSlot = null }) { Text("Cancel") } }
        )
    }

    if (showAddSlotDialog) {
        val addParsedPreview = remember(addSlotTimeRange) {
            DailyScheduleAlarmScheduler.parseScheduleTimeRange(addSlotTimeRange)
        }
        AlertDialog(
            onDismissRequest = { showAddSlotDialog = false },
            title = { Text("ሰዓት + አላርም ጨምር (Add Schedule Slot)") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ServeyCanonicalData.daysOfWeek.forEach { d ->
                            FilterChip(selected = addSlotDay == d, onClick = { addSlotDay = d }, label = { Text(d.take(3), fontSize = 11.sp) })
                        }
                    }
                    OutlinedTextField(
                        value = addSlotTimeRange,
                        onValueChange = { addSlotTimeRange = it },
                        label = { Text("Time Range (e.g. 12:00-1:30)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = addSlotProgram,
                        onValueChange = { addSlotProgram = it },
                        label = { Text("Program (e.g. gym)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("Enable Auto Alarm", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            Text(
                                addParsedPreview?.let { "${it.first} → ${it.second}" } ?: "Format: 12:00-1:30",
                                fontSize = 11.sp,
                                color = if (addParsedPreview != null) YtTheme.colors.primary else YtTheme.colors.warning
                            )
                        }
                        Switch(checked = addSlotAlarm, onCheckedChange = { addSlotAlarm = it })
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    val cleanRange = addSlotTimeRange.trim()
                    if (cleanRange.isEmpty()) return@Button
                    val dayOrder = slots.filter { it.dayName.equals(addSlotDay, ignoreCase = true) }.size
                    scope.launch {
                        val newSlot = DailyScheduleSlotEntity(
                            dayName = addSlotDay,
                            slotOrder = dayOrder,
                            timeRange = cleanRange,
                            program = addSlotProgram.trim(),
                            completed = false,
                            alarmEnabled = addSlotAlarm
                        )
                        val insertedId = dao.insertScheduleSlot(newSlot)
                        if (addSlotAlarm) {
                            syncSlotAlarm(newSlot.copy(id = insertedId), true)
                        }
                    }
                    showAddSlotDialog = false
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showAddSlotDialog = false }) { Text("Cancel") } }
        )
    }

    val scheduleConfig by rememberSectionDisplayConfig(sectionKey = "yibe_daily_schedule")
    var multiSelectActive by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf(emptySet<String>()) }

    val daySlots = if (selectedDay == "ALL") slots else slots.filter { it.dayName.equals(selectedDay, ignoreCase = true) }
    val completedCount = daySlots.count { it.completed }
    val totalCount = daySlots.size.coerceAtLeast(1)

    val slotDisplayItems = remember(daySlots) {
        daySlots.map { slot ->
            val parsedWin = DailyScheduleAlarmScheduler.parseScheduleTimeRange(slot.timeRange)
            val alarmBadge = if (slot.alarmEnabled && parsedWin != null) {
                "Alarm ON ${parsedWin.first}→${parsedWin.second}"
            } else if (slot.alarmEnabled) {
                "Alarm ON"
            } else if (slot.completed) {
                "Done"
            } else {
                "Planned"
            }
            GlobalDisplayItem(
                data = slot,
                id = "slot_${slot.id}",
                title = "${slot.dayName} · ${slot.timeRange}",
                subtitle = slot.program.ifBlank { "Tap to plan activity..." },
                typeLabel = slot.dayName,
                sizeLabel = alarmBadge,
                sizeSortValue = slot.id.toDouble(),
                dateLabel = slot.timeRange,
                dateSortEpochMs = slot.id,
                isChecked = slot.completed
            )
        }
    }
    val slotResult = remember(slotDisplayItems, scheduleConfig) {
        applyDisplayFilterAndSort(slotDisplayItems, scheduleConfig)
    }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f))) {
            Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("የቀን ውሎ · Smart Daily Schedule & Alarms", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Text("የግል እቅድ · ትጋት · ስኬት · ሚዛናዊ ሕይወት (${smartPrograms.size} Smart · $completedCount/${daySlots.size} Slots)", color = MaterialTheme.colorScheme.primary, fontSize = 12.sp)
                LinearProgressIndicator(
                    progress = { (completedCount.toFloat() / totalCount.toFloat()).coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = activeTab == "WEEKLY",
                onClick = { activeTab = "WEEKLY" },
                label = { Text("የሳምንቱ ሰንጠረዥ (Inline Alarms)", fontSize = 12.sp) }
            )
            FilterChip(
                selected = activeTab == "SMART",
                onClick = { activeTab = "SMART" },
                label = { Text("Smart Programs (${smartPrograms.size})", fontSize = 12.sp) }
            )
        }

        if (activeTab == "SMART") {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), border = BorderStroke(1.dp, YtTheme.colors.border)) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Personalized Greeting Name", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = MaterialTheme.colorScheme.primary)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                OutlinedTextField(
                                    value = greetingNameInput,
                                    onValueChange = { greetingNameInput = it },
                                    label = { Text("Your Name (ለምሳሌ፡ ይበልጣል)") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                Button(onClick = {
                                    val clean = greetingNameInput.trim()
                                    if (onSaveDailyUserName != null) {
                                        onSaveDailyUserName(clean)
                                    } else {
                                        crypto.saveUserSettings(crypto.getUserSettings().copy(dailyUserName = clean))
                                    }
                                }) { Text("Save") }
                            }
                            Button(
                                onClick = { openSmartEditor(null) },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Default.AddAlarm, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text("Add Smart Daily Program (Start & End Alarm)")
                            }
                        }
                    }
                }

                if (smartPrograms.isEmpty()) {
                    item {
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                            Text(
                                "No Smart Daily Programs yet. Tap 'Add Smart Daily Program' above to schedule start/end alarms.",
                                modifier = Modifier.padding(14.dp),
                                color = YtTheme.colors.textMuted,
                                fontSize = 12.sp
                            )
                        }
                    }
                } else {
                    items(smartPrograms, key = { "sdp_${it.id}" }) { prog ->
                        val sMin = parseHhMmMinutes(prog.startTimeHHMM)
                        val eMin = parseHhMmMinutes(prog.endTimeHHMM) + prog.extendedMinutes
                        val liveLabel = when {
                            prog.status == "COMPLETED" && prog.lastEndDateIso == todayIso -> "COMPLETED TODAY"
                            prog.status == "NOT_COMPLETED" && prog.lastEndDateIso == todayIso -> "NOT COMPLETED"
                            nowMinutes in sMin until eMin -> "ACTIVE NOW · Ends in ${eMin - nowMinutes}m"
                            nowMinutes < sMin -> "UPCOMING · Starts in ${sMin - nowMinutes}m"
                            else -> "FINISHED WINDOW"
                        }
                        val statusColor = when {
                            liveLabel.startsWith("ACTIVE") -> YtTheme.colors.success
                            liveLabel.startsWith("COMPLETED") -> MaterialTheme.colorScheme.primary
                            liveLabel.startsWith("NOT COMPLETED") -> YtTheme.colors.error
                            else -> YtTheme.colors.textMuted
                        }
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, if (liveLabel.startsWith("ACTIVE")) YtTheme.colors.success else YtTheme.colors.border)
                        ) {
                            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text(prog.title, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                        Text("${prog.startTimeHHMM} – ${prog.endTimeHHMM}${if (prog.extendedMinutes > 0) " (+${prog.extendedMinutes}m)" else ""} · ${prog.dayKey} · ${prog.repeatMode}", fontSize = 11.sp, color = YtTheme.colors.textMuted)
                                    }
                                    Switch(
                                        checked = prog.reminderEnabled,
                                        onCheckedChange = { enabled ->
                                            scope.launch {
                                                val upd = prog.copy(reminderEnabled = enabled)
                                                dao.upsertSmartDailyProgram(upd)
                                                DailyScheduleAlarmScheduler.scheduleProgram(context, upd)
                                            }
                                        }
                                    )
                                }
                                if (prog.description.isNotBlank()) {
                                    Text(prog.description, fontSize = 12.sp, color = YtTheme.colors.textMuted)
                                }
                                Text(liveLabel, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = statusColor)
                                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    OutlinedButton(onClick = { testStartProgram = prog }, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)) {
                                        Text("Test Start", fontSize = 11.sp)
                                    }
                                    OutlinedButton(onClick = { testEndProgram = prog }, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)) {
                                        Text("Test End", fontSize = 11.sp)
                                    }
                                    TextButton(onClick = { openSmartEditor(prog) }) { Text("Edit", fontSize = 11.sp) }
                                    TextButton(onClick = { deletingSmart = prog }) { Text("Delete", color = YtTheme.colors.error, fontSize = 11.sp) }
                                }
                            }
                        }
                    }
                }

                if (smartHistory.isNotEmpty()) {
                    item {
                        Text("Program History Log (${smartHistory.size})", fontWeight = FontWeight.Bold, fontSize = 14.sp, modifier = Modifier.padding(top = 4.dp))
                    }
                    items(smartHistory.take(30), key = { "sdh_${it.id}" }) { h ->
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), border = BorderStroke(1.dp, YtTheme.colors.border)) {
                            Row(Modifier.fillMaxWidth().padding(10.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(h.title, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                    Text("${h.dateIso} · ${h.startTimeHHMM}–${h.endTimeHHMM}${if (h.extendedMinutes > 0) " (+${h.extendedMinutes}m)" else ""}", fontSize = 11.sp, color = YtTheme.colors.textMuted)
                                }
                                Text(
                                    h.status,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (h.status == "COMPLETED") YtTheme.colors.success else YtTheme.colors.warning
                                )
                            }
                        }
                    }
                }
            }
        } else {
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                (listOf("ALL") + ServeyCanonicalData.daysOfWeek).forEach { day ->
                    FilterChip(selected = selectedDay == day, onClick = { selectedDay = day }, label = { Text(day.take(3), fontSize = 12.sp) })
                }
                FilledTonalButton(
                    onClick = {
                        addSlotDay = if (selectedDay == "ALL") "Monday" else selectedDay
                        addSlotTimeRange = "12:00-1:30"
                        addSlotProgram = ""
                        addSlotAlarm = true
                        showAddSlotDialog = true
                    },
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                ) {
                    Icon(Icons.Default.AddAlarm, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("ሰዓት ጨምር", fontSize = 12.sp)
                }
            }
            GlobalSectionToolbar(
                sectionKey = "yibe_daily_schedule",
                sectionTitle = "Yibe · Daily Schedule ($selectedDay)",
                config = scheduleConfig,
                visibleCount = slotResult.visibleItems.size,
                hiddenCount = slotResult.hiddenCount,
                multiSelectActive = multiSelectActive,
                selectedCount = selectedIds.size,
                onToggleMultiSelect = {
                    multiSelectActive = !multiSelectActive
                    if (!multiSelectActive) selectedIds = emptySet()
                },
                onSelectAll = { selectedIds = slotResult.visibleItems.map { it.id }.toSet() },
                onClearSelection = { selectedIds = emptySet() },
                onBulkHideOrUnhide = { hide ->
                    GlobalDisplayStore.setItemsHidden(context, "yibe_daily_schedule", selectedIds, hide)
                    selectedIds = emptySet()
                }
            )
            GlobalCollectionContainer(
                result = slotResult,
                config = scheduleConfig,
                scrollable = true,
                modifier = Modifier.weight(1f),
                emptyTitle = "No Schedule Slots Found",
                emptySubtitle = "Switch day filter, tap ሰዓት ጨምር, or reveal hidden slots.",
                multiSelectActive = multiSelectActive,
                selectedIds = selectedIds,
                onToggleSelect = { d ->
                    selectedIds = if (selectedIds.contains(d.id)) selectedIds - d.id else selectedIds + d.id
                },
                onItemClick = { d ->
                    editingSlot = d.data
                    timeRangeInput = d.data.timeRange
                    programInput = d.data.program
                    slotAlarmInput = d.data.alarmEnabled
                },
                onEdit = { d ->
                    editingSlot = d.data
                    timeRangeInput = d.data.timeRange
                    programInput = d.data.program
                    slotAlarmInput = d.data.alarmEnabled
                },
                onDelete = { d ->
                    val slot = d.data
                    scope.launch {
                        val existing = dao.getAllSmartDailyProgramsSync().firstOrNull { it.linkedSlotId == slot.id }
                        if (existing != null) {
                            DailyScheduleAlarmScheduler.cancelProgram(context, existing.id)
                            dao.deleteSmartDailyProgram(existing)
                        }
                        dao.deleteScheduleSlot(slot)
                    }
                },
                onToggleHidden = { GlobalDisplayStore.toggleItemHidden(context, "yibe_daily_schedule", it.id) },
                onShowHiddenClick = { GlobalDisplayStore.setShowHiddenFiles(context, "yibe_daily_schedule", true) },
                customRowActions = { d ->
                    val slot = d.data
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                if (slot.alarmEnabled) "ON" else "አላርም",
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (slot.alarmEnabled) MaterialTheme.colorScheme.primary else YtTheme.colors.textMuted
                            )
                            Switch(
                                checked = slot.alarmEnabled,
                                onCheckedChange = { enabled ->
                                    scope.launch { syncSlotAlarm(slot, enabled) }
                                }
                            )
                        }
                        Checkbox(
                            checked = slot.completed,
                            onCheckedChange = { checked ->
                                scope.launch { dao.updateScheduleSlot(slot.copy(completed = checked)) }
                            }
                        )
                    }
                }
            )
        }
    }
}
