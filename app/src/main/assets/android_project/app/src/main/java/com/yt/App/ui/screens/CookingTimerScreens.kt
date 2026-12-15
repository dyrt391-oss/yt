package com.yt.App.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.yt.App.YtApplication
import com.yt.App.alarm.GlobalAlertManager
import com.yt.App.cooking.CookingPhase
import com.yt.App.cooking.CookingSessionUiState
import com.yt.App.cooking.CookingStepSpec
import com.yt.App.cooking.CookingTimerEngine
import com.yt.App.data.AsbezaItemEntity
import com.yt.App.data.RecipeEntity
import com.yt.App.data.YtDao
import com.yt.App.ui.display.*
import com.yt.App.ui.theme.YtTheme
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max
import kotlin.math.round

private val CkBg: Color @Composable get() = YtTheme.colors.background
private val CkCard: Color @Composable get() = YtTheme.colors.surface
private val CkDivider: Color @Composable get() = YtTheme.colors.border
private val CkGold: Color @Composable get() = YtTheme.colors.primary
private val CkCream: Color @Composable get() = YtTheme.colors.onSurface
private val CkIvory: Color @Composable get() = YtTheme.colors.onSurface
private val CkMuted: Color @Composable get() = YtTheme.colors.textMuted
private val CkEmerald: Color @Composable get() = YtTheme.colors.success
private val CkOnPrimary: Color @Composable get() = YtTheme.colors.onPrimary
private val CkError: Color @Composable get() = YtTheme.colors.error
private val CkWarning: Color @Composable get() = YtTheme.colors.warning

private fun formatCookMmSs(sec: Int): String {
    val safe = sec.coerceAtLeast(0)
    return "%02d:%02d".format(safe / 60, safe % 60)
}

@Composable
fun RecipesCookingFullScreen(app: YtApplication, dao: YtDao) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current

    val recipes by dao.observeRecipes().collectAsState(initial = emptyList())
    val cookingHistory by dao.observeCookingHistory().collectAsState(initial = emptyList())
    val cookState by app.cookingEngine.state.collectAsState()
    val isAlertPlaying by GlobalAlertManager.isAlertPlaying.collectAsState()

    var activeTab by remember { mutableIntStateOf(0) } // 0=Recipes, 1=History
    var query by remember { mutableStateOf("") }
    var favoritesOnly by remember { mutableStateOf(false) }
    var quickOnly by remember { mutableStateOf(false) }
    var selectedRecipeId by remember { mutableStateOf<String?>(null) }
    var targetServings by remember { mutableIntStateOf(4) }
    var addedAsbezaToast by remember { mutableStateOf(false) }

    var preAutoAdvance by remember { mutableStateOf(true) }
    var preSoundEnabled by remember { mutableStateOf(true) }
    var preVibrationEnabled by remember { mutableStateOf(true) }

    var isCookingSessionOpen by remember { mutableStateOf(cookState.phase != CookingPhase.IDLE) }
    var showCreateRecipeDialog by remember { mutableStateOf(false) }
    var editingStepIndex by remember { mutableStateOf<Int?>(null) }

    DisposableEffect(lifecycleOwner) {
        val obs = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                app.cookingEngine.syncClockNow()
            }
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }

    if (isCookingSessionOpen && cookState.phase != CookingPhase.IDLE) {
        CookingExecutionFullScreenDialog(
            app = app,
            state = cookState,
            isAlertPlaying = isAlertPlaying,
            onMinimize = { isCookingSessionOpen = false }
        )
    }

    if (showCreateRecipeDialog) {
        var rName by remember { mutableStateOf("") }
        var rEnglish by remember { mutableStateOf("") }
        var rServings by remember { mutableStateOf("4") }
        var rStepDesc by remember { mutableStateOf("ሽንኩርት እና ዘይት ማብሰል።") }
        var rStepMin by remember { mutableStateOf("5") }
        AlertDialog(
            onDismissRequest = { showCreateRecipeDialog = false },
            containerColor = CkCard,
            title = { Text("Add Custom Ethiopian Recipe", color = CkCream) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = rName, onValueChange = { rName = it }, label = { Text("Recipe Name (Amharic)") }, singleLine = true)
                    OutlinedTextField(value = rEnglish, onValueChange = { rEnglish = it }, label = { Text("English Subtitle") }, singleLine = true)
                    OutlinedTextField(value = rServings, onValueChange = { rServings = it }, label = { Text("Default Servings") }, singleLine = true)
                    OutlinedTextField(value = rStepDesc, onValueChange = { rStepDesc = it }, label = { Text("First Step Description") })
                    OutlinedTextField(value = rStepMin, onValueChange = { rStepMin = it }, label = { Text("First Step Timer (minutes)") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(onClick = {
                    val clean = rName.trim()
                    if (clean.isNotEmpty()) {
                        val minVal = rStepMin.toIntOrNull()?.coerceAtLeast(0) ?: 5
                        val stepsArr = JSONArray().put(
                            JSONObject().put("instruction", rStepDesc.ifBlank { "Prepare ingredients" })
                                .put("timerSeconds", minVal * 60)
                        )
                        val ingArr = JSONArray().put(
                            JSONObject().put("name", "ዋና ግብዓት").put("qty", 1.0).put("unit", "portion")
                        )
                        scope.launch {
                            val newId = "rec_custom_${System.currentTimeMillis()}"
                            dao.upsertRecipe(
                                RecipeEntity(
                                    id = newId,
                                    name = clean,
                                    englishName = rEnglish.ifBlank { "Homemade Recipe" },
                                    servings = rServings.toIntOrNull()?.coerceAtLeast(1) ?: 4,
                                    prepMinutes = 10,
                                    cookMinutes = minVal.coerceAtLeast(5),
                                    ingredientsJson = ingArr.toString(),
                                    stepsJson = stepsArr.toString(),
                                    favorite = false,
                                    notes = "",
                                    rating = 5
                                )
                            )
                            selectedRecipeId = newId
                            showCreateRecipeDialog = false
                        }
                    }
                }) { Text("Save Recipe") }
            },
            dismissButton = {
                TextButton(onClick = { showCreateRecipeDialog = false }) { Text("Cancel") }
            }
        )
    }

    val openRec = recipes.firstOrNull { it.id == selectedRecipeId }
    if (openRec != null) {
        val factor = targetServings.toDouble() / max(1, openRec.servings).toDouble()
        var notesDraft by remember(openRec.id) { mutableStateOf(openRec.notes) }
        var statusBanner by remember(openRec.id) { mutableStateOf<String?>(null) }

        val ingredients = remember(openRec.id, openRec.ingredientsJson) {
            val arr = JSONArray(openRec.ingredientsJson)
            (0 until arr.length()).map { arr.getJSONObject(it) }
        }
        val parsedSteps = remember(openRec.id, openRec.stepsJson) {
            CookingTimerEngine.parseStepsFromJson(openRec.stepsJson)
        }

        val safeEditIdx = editingStepIndex
        if (safeEditIdx != null) {
            val stepBeingEdited = parsedSteps.getOrNull(safeEditIdx)
            if (stepBeingEdited != null) {
                var instDraft by remember(stepBeingEdited) { mutableStateOf(stepBeingEdited.instruction) }
                var secDraft by remember(stepBeingEdited) { mutableStateOf(stepBeingEdited.durationSeconds.toString()) }
                AlertDialog(
                    onDismissRequest = { editingStepIndex = null },
                    containerColor = CkCard,
                    title = { Text("Edit Step ${stepBeingEdited.stepNumber}", color = CkCream) },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(value = instDraft, onValueChange = { instDraft = it }, label = { Text("Step Instruction") })
                            OutlinedTextField(value = secDraft, onValueChange = { secDraft = it }, label = { Text("Timer (seconds, 0 = Manual)") }, singleLine = true)
                        }
                    },
                    confirmButton = {
                        Button(onClick = {
                            val updatedSteps = parsedSteps.toMutableList()
                            val newSec = secDraft.toIntOrNull()?.coerceAtLeast(0) ?: 0
                            updatedSteps[safeEditIdx] = stepBeingEdited.copy(
                                instruction = instDraft.trim().ifBlank { stepBeingEdited.instruction },
                                durationSeconds = newSec,
                                isTimed = newSec > 0
                            )
                            scope.launch {
                                dao.upsertRecipe(openRec.copy(stepsJson = CookingTimerEngine.encodeStepsToJson(updatedSteps)))
                                editingStepIndex = null
                                statusBanner = "Step ${stepBeingEdited.stepNumber} saved to SQLite!"
                            }
                        }) { Text("Save Step") }
                    },
                    dismissButton = {
                        TextButton(onClick = { editingStepIndex = null }) { Text("Cancel") }
                    }
                )
            }
        }

        Column(
            Modifier
                .fillMaxSize()
                .background(CkBg)
                .padding(14.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = { selectedRecipeId = null; addedAsbezaToast = false }) { Text("← Back to Recipes", color = CkGold) }
                IconButton(onClick = { scope.launch { dao.upsertRecipe(openRec.copy(favorite = !openRec.favorite)) } }) {
                    Icon(if (openRec.favorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder, contentDescription = "Favorite", tint = CkGold)
                }
            }

            Text(openRec.name, color = CkCream, fontWeight = FontWeight.Bold, fontSize = 20.sp)
            Text("${openRec.englishName} · Prep ${openRec.prepMinutes}m · Cook ${openRec.cookMinutes}m · ${parsedSteps.size} Steps", color = CkMuted, fontSize = 12.sp)

            // Prominent START COOKING / CONTINUE COOKING Control Card
            Card(
                colors = CardDefaults.cardColors(containerColor = YtTheme.colors.successContainer),
                border = BorderStroke(1.5.dp, CkEmerald)
            ) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Automatic Cooking Step Timer", color = CkEmerald, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Switch(checked = preAutoAdvance, onCheckedChange = { preAutoAdvance = it })
                            Spacer(Modifier.width(6.dp))
                            Text("Auto Next", color = CkCream, fontSize = 11.sp)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Switch(checked = preSoundEnabled, onCheckedChange = { preSoundEnabled = it })
                            Spacer(Modifier.width(6.dp))
                            Text("Sound", color = CkCream, fontSize = 11.sp)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Switch(checked = preVibrationEnabled, onCheckedChange = { preVibrationEnabled = it })
                            Spacer(Modifier.width(6.dp))
                            Text("Vibrate", color = CkCream, fontSize = 11.sp)
                        }
                    }

                    if (cookState.phase != CookingPhase.IDLE && cookState.recipeId == openRec.id) {
                        Button(
                            onClick = { isCookingSessionOpen = true },
                            colors = ButtonDefaults.buttonColors(containerColor = CkEmerald, contentColor = CkOnPrimary),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text(
                                "CONTINUE COOKING · Step ${cookState.currentStepIndex + 1}/${cookState.steps.size} (${formatCookMmSs(cookState.secondsRemaining)})",
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    } else {
                        Button(
                            onClick = {
                                app.cookingEngine.startCooking(
                                    recipe = openRec,
                                    servings = targetServings,
                                    autoAdvance = preAutoAdvance,
                                    soundEnabled = preSoundEnabled,
                                    vibrationEnabled = preVibrationEnabled
                                )
                                isCookingSessionOpen = true
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = CkEmerald, contentColor = CkOnPrimary),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("START COOKING (${parsedSteps.size} Steps)", fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
                        }
                    }
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Rating:", color = CkMuted, fontSize = 12.sp)
                for (star in 1..5) {
                    IconButton(onClick = { scope.launch { dao.upsertRecipe(openRec.copy(rating = star)) } }, modifier = Modifier.size(30.dp)) {
                        Icon(if (star <= openRec.rating) Icons.Default.Star else Icons.Default.StarBorder, contentDescription = "$star Star", tint = CkGold, modifier = Modifier.size(20.dp))
                    }
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Servings: $targetServings", color = CkGold, fontWeight = FontWeight.Bold)
                OutlinedButton(onClick = { targetServings = max(1, targetServings - 1) }) { Text("-") }
                OutlinedButton(onClick = { targetServings += 1 }) { Text("+") }
                Button(onClick = {
                    scope.launch {
                        ingredients.forEach { obj ->
                            val scaled = round(obj.getDouble("qty") * factor * 100.0) / 100.0
                            dao.insertAsbeza(AsbezaItemEntity(sortOrder = 99, name = obj.getString("name"), quantity = "$scaled ${obj.getString("unit")}"))
                        }
                        addedAsbezaToast = true
                    }
                }) { Text("+ Asbeza") }
            }
            if (addedAsbezaToast) Text("Scaled ingredients added to Asbeza list!", color = CkEmerald, fontSize = 12.sp)
            statusBanner?.let { Text(it, color = CkEmerald, fontSize = 12.sp) }

            Text("ግብዓቶች (Ingredients)", color = CkGold, fontWeight = FontWeight.Bold)
            ingredients.forEach { obj ->
                val scaled = round(obj.getDouble("qty") * factor * 100.0) / 100.0
                Text("• ${obj.getString("name")}: $scaled ${obj.getString("unit")}", color = CkIvory, fontSize = 13.sp)
            }

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("የአሰራር ደረጃዎች (Cooking Steps)", color = CkGold, fontWeight = FontWeight.Bold)
                TextButton(onClick = {
                    val updated = parsedSteps + CookingStepSpec(
                        stepNumber = parsedSteps.size + 1,
                        title = "Step ${parsedSteps.size + 1}",
                        instruction = "አዲስ የማብሰያ ደረጃ (New cooking step)",
                        durationSeconds = 180,
                        isTimed = true
                    )
                    scope.launch {
                        dao.upsertRecipe(openRec.copy(stepsJson = CookingTimerEngine.encodeStepsToJson(updated)))
                        editingStepIndex = updated.lastIndex
                    }
                }) { Text("+ Add Step", color = CkEmerald, fontSize = 12.sp) }
            }

            parsedSteps.forEachIndexed { idx, step ->
                Card(colors = CardDefaults.cardColors(containerColor = CkCard), border = BorderStroke(1.dp, CkDivider)) {
                    Row(Modifier.fillMaxWidth().padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("${step.stepNumber}. ${step.instruction}", color = CkIvory, fontSize = 13.sp)
                            Text(
                                if (step.isTimed) "Duration: ${formatCookMmSs(step.durationSeconds)} (${step.durationSeconds / 60}m)" else "Manual Step (No Timer)",
                                color = if (step.isTimed) CkGold else CkMuted,
                                fontSize = 11.sp
                            )
                        }
                        IconButton(onClick = { editingStepIndex = idx }) {
                            Icon(Icons.Default.Edit, contentDescription = "Edit Step Timer", tint = CkGold, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }

            Text("Personal Cooking Notes", color = CkGold, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(value = notesDraft, onValueChange = { notesDraft = it }, label = { Text("Add spice/taste note...") }, modifier = Modifier.weight(1f))
                Button(onClick = {
                    scope.launch {
                        dao.upsertRecipe(openRec.copy(notes = notesDraft.trim()))
                        statusBanner = "Recipe notes saved!"
                    }
                }) { Text("Save") }
            }
        }
    } else {
        val filtered = recipes.filter { r ->
            (!favoritesOnly || r.favorite) &&
                (!quickOnly || (r.prepMinutes + r.cookMinutes) <= 45) &&
                (query.isBlank() || r.name.contains(query, ignoreCase = true) || r.englishName.contains(query, ignoreCase = true) || r.ingredientsJson.contains(query, ignoreCase = true))
        }
        Column(Modifier.fillMaxSize().background(CkBg).padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("ምግብ · የምግብ አሰራር (${recipes.size})", fontWeight = FontWeight.Bold, color = CkCream, fontSize = 18.sp)
                Button(
                    onClick = { showCreateRecipeDialog = true },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                ) { Text("+ New Recipe", fontSize = 12.sp) }
            }

            if (cookState.phase != CookingPhase.IDLE) {
                Surface(
                    color = YtTheme.colors.successContainer,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.5.dp, CkEmerald),
                    modifier = Modifier.fillMaxWidth().clickable { isCookingSessionOpen = true }
                ) {
                    Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("COOKING NOW · ${cookState.recipeName}", color = CkEmerald, fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                "Step ${cookState.currentStepIndex + 1}/${cookState.steps.size} · ${if (cookState.phase == CookingPhase.PAUSED) "PAUSED" else formatCookMmSs(cookState.secondsRemaining)}",
                                color = CkCream,
                                fontSize = 12.sp
                            )
                        }
                        Text("OPEN →", color = CkEmerald, fontWeight = FontWeight.ExtraBold, fontSize = 12.sp)
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = activeTab == 0, onClick = { activeTab = 0 }, label = { Text("Recipes (${recipes.size})") })
                FilterChip(selected = activeTab == 1, onClick = { activeTab = 1 }, label = { Text("Cooking History (${cookingHistory.size})") })
            }

            if (activeTab == 0) {
                val recipeConfig by rememberSectionDisplayConfig(sectionKey = "yibe_recipes")
                val recipeDisplayItems = remember(filtered) {
                    filtered.map { r ->
                        val totalMins = r.prepMinutes + r.cookMinutes
                        GlobalDisplayItem(
                            data = r,
                            id = "rec_${r.id}",
                            title = r.name,
                            subtitle = "${r.englishName} · ${totalMins} min${if (r.rating > 0) " · ${"★".repeat(r.rating)}" else ""}",
                            typeLabel = if (r.favorite) "Favorite Recipe" else "Recipe",
                            sizeLabel = "${totalMins}m · ${r.servings} srv",
                            sizeSortValue = totalMins.toDouble(),
                            dateLabel = "${r.rating}★",
                            dateSortEpochMs = r.rating.toLong(),
                            isFavorite = r.favorite
                        )
                    }
                }
                val recipeResult = remember(recipeDisplayItems, recipeConfig) {
                    applyDisplayFilterAndSort(recipeDisplayItems, recipeConfig)
                }

                OutlinedTextField(value = query, onValueChange = { query = it }, label = { Text("Search Ethiopian dishes or ingredients...") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(selected = !favoritesOnly && !quickOnly, onClick = { favoritesOnly = false; quickOnly = false }, label = { Text("All (${recipes.size})") })
                    FilterChip(selected = favoritesOnly, onClick = { favoritesOnly = !favoritesOnly }, label = { Text("Favorites") })
                    FilterChip(selected = quickOnly, onClick = { quickOnly = !quickOnly }, label = { Text("Quick ≤45m") })
                }
                GlobalSectionToolbar(
                    sectionKey = "yibe_recipes",
                    sectionTitle = "Recipes (${recipes.size})",
                    config = recipeConfig,
                    visibleCount = recipeResult.visibleItems.size,
                    hiddenCount = recipeResult.hiddenCount,
                    allowMultiSelect = false
                )
                GlobalCollectionContainer(
                    result = recipeResult,
                    config = recipeConfig,
                    scrollable = true,
                    modifier = Modifier.weight(1f),
                    emptyTitle = "No Matching Recipes",
                    emptySubtitle = "Clear filters or tap '+ New Recipe'.",
                    onItemClick = { d ->
                        val r = d.data
                        selectedRecipeId = r.id
                        targetServings = r.servings
                        addedAsbezaToast = false
                    },
                    onToggleHidden = { GlobalDisplayStore.toggleItemHidden(context, "yibe_recipes", it.id) },
                    onShowHiddenClick = { GlobalDisplayStore.setShowHiddenFiles(context, "yibe_recipes", true) },
                    customRowActions = { d ->
                        val r = d.data
                        IconButton(onClick = { scope.launch { dao.upsertRecipe(r.copy(favorite = !r.favorite)) } }, modifier = Modifier.size(30.dp)) {
                            Icon(if (r.favorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder, contentDescription = "Favorite", tint = CkGold, modifier = Modifier.size(18.dp))
                        }
                    }
                )
            } else {
                val historyConfig by rememberSectionDisplayConfig(sectionKey = "yibe_cooking_history")
                val historyItems = remember(cookingHistory) {
                    cookingHistory.map { h ->
                        val dateFmt = SimpleDateFormat("MMM dd, yyyy · HH:mm", Locale.US).format(Date(h.completedAt))
                        GlobalDisplayItem(
                            data = h,
                            id = "cookh_${h.id}",
                            title = h.recipeName,
                            subtitle = "$dateFmt · Servings: ${h.servingsUsed} · Steps: ${h.stepsCompleted}/${h.totalSteps}",
                            typeLabel = h.status.uppercase(),
                            sizeLabel = formatCookMmSs(h.totalDurationSeconds),
                            sizeSortValue = h.totalDurationSeconds.toDouble(),
                            dateLabel = dateFmt,
                            dateSortEpochMs = h.completedAt,
                            isHighlighted = h.status == "completed"
                        )
                    }
                }
                val historyResult = remember(historyItems, historyConfig) {
                    applyDisplayFilterAndSort(historyItems, historyConfig)
                }
                GlobalSectionToolbar(
                    sectionKey = "yibe_cooking_history",
                    sectionTitle = "Cooking History",
                    config = historyConfig,
                    visibleCount = historyResult.visibleItems.size,
                    hiddenCount = historyResult.hiddenCount,
                    allowMultiSelect = false
                )
                GlobalCollectionContainer(
                    result = historyResult,
                    config = historyConfig,
                    scrollable = true,
                    modifier = Modifier.weight(1f),
                    emptyTitle = "No Cooking History Yet",
                    emptySubtitle = "Open a recipe and tap START COOKING!",
                    onToggleHidden = { GlobalDisplayStore.toggleItemHidden(context, "yibe_cooking_history", it.id) },
                    onShowHiddenClick = { GlobalDisplayStore.setShowHiddenFiles(context, "yibe_cooking_history", true) }
                )
            }
        }
    }
}

@Composable
private fun CookingExecutionFullScreenDialog(
    app: YtApplication,
    state: CookingSessionUiState,
    isAlertPlaying: Boolean,
    onMinimize: () -> Unit
) {
    val context = LocalContext.current
    val envStatus = remember(context, state.soundEnabled, state.vibrationEnabled) {
        GlobalAlertManager.inspectEnvironment(context)
    }
    var showStopConfirm by remember { mutableStateOf(false) }

    if (showStopConfirm) {
        AlertDialog(
            onDismissRequest = { showStopConfirm = false },
            containerColor = CkCard,
            title = { Text("Stop Cooking Session?", color = CkCream) },
            text = { Text("Save progress up to Step ${state.currentStepIndex + 1} or discard session?", color = CkMuted) },
            confirmButton = {
                Button(onClick = {
                    showStopConfirm = false
                    app.cookingEngine.stopCooking(saveStoppedHistory = true)
                    onMinimize()
                }) { Text("Save & Stop") }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = { showStopConfirm = false }) { Text("Resume") }
                    TextButton(onClick = {
                        showStopConfirm = false
                        app.cookingEngine.stopCooking(saveStoppedHistory = false)
                        onMinimize()
                    }) { Text("Discard", color = CkError) }
                }
            }
        )
    }

    Dialog(
        onDismissRequest = onMinimize,
        properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnBackPress = true, dismissOnClickOutside = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(CkBg)
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Top Bar
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(state.recipeName, color = CkCream, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        "Step ${state.currentStepIndex + 1}/${state.steps.size} · Servings: ${state.servings} · Elapsed ${formatCookMmSs(state.elapsedActiveSeconds)}",
                        color = CkGold,
                        fontSize = 12.sp
                    )
                }
                OutlinedButton(onClick = onMinimize) { Text("Hide", color = CkCream, fontSize = 12.sp) }
            }

            if (isAlertPlaying || state.alarmRinging) {
                Button(
                    onClick = { app.cookingEngine.acknowledgeAlarm() },
                    colors = ButtonDefaults.buttonColors(containerColor = CkError, contentColor = CkOnPrimary),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.NotificationsOff, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("STOP ALARM SOUND / ACKNOWLEDGE", fontWeight = FontWeight.ExtraBold)
                }
            }

            if (envStatus.isDndSilenced && state.soundEnabled) {
                Text(
                    "Note: Device Do Not Disturb is set to Total Silence — visual & vibration cues will still activate.",
                    color = CkWarning,
                    fontSize = 11.sp
                )
            }

            if (state.phase == CookingPhase.RECIPE_COMPLETED) {
                Surface(
                    color = YtTheme.colors.successContainer,
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(2.dp, CkEmerald),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Icon(Icons.Default.CheckCircle, contentDescription = null, tint = CkEmerald, modifier = Modifier.size(56.dp))
                        Text("ምግብ ተጠናቋል! · RECIPE COMPLETED!", color = CkCream, fontWeight = FontWeight.Black, fontSize = 20.sp)
                        Text(
                            "Completed ${state.completedStepIndices.size}/${state.steps.size} steps · Skipped ${state.skippedStepIndices.size} · Total Time ${formatCookMmSs(state.elapsedActiveSeconds)}",
                            color = CkGold,
                            fontSize = 13.sp
                        )
                        Button(
                            onClick = {
                                app.cookingEngine.dismissCompletedSession()
                                onMinimize()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = CkEmerald, contentColor = CkOnPrimary),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("SAVE & FINISH COOKING", fontWeight = FontWeight.ExtraBold)
                        }
                    }
                }
            } else {
                val activeStep = state.steps.getOrNull(state.currentStepIndex)
                val nextStep = state.steps.getOrNull(state.currentStepIndex + 1)

                Surface(
                    color = CkCard,
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(
                        2.dp,
                        when (state.phase) {
                            CookingPhase.WAITING_STEP_CONFIRM -> CkWarning
                            CookingPhase.PAUSED -> CkMuted
                            else -> CkEmerald
                        }
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            when (state.phase) {
                                CookingPhase.PAUSED -> "PAUSED · STEP ${activeStep?.stepNumber ?: 1}"
                                CookingPhase.WAITING_STEP_CONFIRM -> "STEP ${activeStep?.stepNumber ?: 1} FINISHED — TAP NEXT"
                                else -> "ACTIVE STEP ${activeStep?.stepNumber ?: 1} OF ${state.steps.size}"
                            },
                            color = if (state.phase == CookingPhase.WAITING_STEP_CONFIRM) CkWarning else CkEmerald,
                            fontWeight = FontWeight.Black,
                            fontSize = 13.sp
                        )

                        if (activeStep != null) {
                            Text(activeStep.instruction, color = CkCream, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                            if (activeStep.isTimed && state.stepTotalSeconds > 0) {
                                Text(
                                    formatCookMmSs(state.secondsRemaining),
                                    color = if (state.phase == CookingPhase.WAITING_STEP_CONFIRM) CkWarning else CkEmerald,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 62.sp
                                )
                                LinearProgressIndicator(
                                    progress = {
                                        val total = state.stepTotalSeconds.coerceAtLeast(1).toFloat()
                                        ((total - state.secondsRemaining) / total).coerceIn(0f, 1f)
                                    },
                                    color = CkEmerald,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(onClick = { app.cookingEngine.adjustCurrentStepSeconds(-30) }) { Text("-30s", color = CkMuted) }
                                    OutlinedButton(onClick = { app.cookingEngine.adjustCurrentStepSeconds(30) }) { Text("+30s", color = CkGold) }
                                    OutlinedButton(onClick = { app.cookingEngine.adjustCurrentStepSeconds(60) }) { Text("+1m", color = CkGold) }
                                }
                            } else {
                                Text("Manual Preparation Step (Untimed)", color = CkGold, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                            }
                        }

                        // Primary Controls
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (activeStep?.isTimed == true && state.phase != CookingPhase.WAITING_STEP_CONFIRM) {
                                OutlinedButton(
                                    onClick = { app.cookingEngine.togglePause() },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(if (state.phase == CookingPhase.PAUSED) "RESUME" else "PAUSE", color = CkCream, fontWeight = FontWeight.Bold)
                                }
                            }
                            OutlinedButton(
                                onClick = { app.cookingEngine.restartCurrentStep() },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("RESTART", color = CkGold, fontWeight = FontWeight.Bold)
                            }
                        }

                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { app.cookingEngine.previousStep() },
                                enabled = state.currentStepIndex > 0,
                                modifier = Modifier.weight(1f)
                            ) { Text("PREV STEP", color = CkCream) }

                            Button(
                                onClick = { app.cookingEngine.completeOrAdvanceStep(markSkipped = false) },
                                colors = ButtonDefaults.buttonColors(containerColor = CkEmerald, contentColor = CkOnPrimary),
                                modifier = Modifier.weight(1.4f)
                            ) {
                                Text(
                                    if (state.currentStepIndex >= state.steps.lastIndex) "FINISH RECIPE" else "NEXT STEP →",
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                        }

                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { app.cookingEngine.completeOrAdvanceStep(markSkipped = true) },
                                modifier = Modifier.weight(1f)
                            ) { Text("SKIP STEP", color = CkMuted) }
                            OutlinedButton(
                                onClick = { showStopConfirm = true },
                                modifier = Modifier.weight(1f)
                            ) { Text("STOP COOKING", color = CkError) }
                        }
                    }
                }

                // Toggles Card
                Surface(color = CkCard, shape = RoundedCornerShape(14.dp), border = BorderStroke(1.dp, CkDivider), modifier = Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Switch(checked = state.autoAdvanceSteps, onCheckedChange = { app.cookingEngine.setAutoAdvance(it) })
                            Spacer(Modifier.width(4.dp))
                            Text("Auto Next", color = CkCream, fontSize = 11.sp)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Switch(checked = state.soundEnabled, onCheckedChange = { app.cookingEngine.setSoundEnabled(it) })
                            Spacer(Modifier.width(4.dp))
                            Text("Sound", color = CkCream, fontSize = 11.sp)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Switch(checked = state.vibrationEnabled, onCheckedChange = { app.cookingEngine.setVibrationEnabled(it) })
                            Spacer(Modifier.width(4.dp))
                            Text("Vib", color = CkCream, fontSize = 11.sp)
                        }
                    }
                }

                if (nextStep != null) {
                    Surface(color = YtTheme.colors.primaryContainer, shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, CkGold.copy(alpha = 0.5f)), modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                "NEXT STEP PREVIEW · Step ${nextStep.stepNumber} (${if (nextStep.isTimed) formatCookMmSs(nextStep.durationSeconds) else "Manual"})",
                                color = CkGold,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(nextStep.instruction, color = CkCream, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }

                Text("Step Checklist (${state.completedStepIndices.size}/${state.steps.size} Done)", color = CkGold, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                state.steps.forEachIndexed { idx, sp ->
                    val isCurrent = idx == state.currentStepIndex
                    val isDone = idx in state.completedStepIndices
                    val isSkipped = idx in state.skippedStepIndices
                    Surface(
                        color = if (isCurrent) YtTheme.colors.successContainer else CkCard,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, if (isCurrent) CkEmerald else CkDivider),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                when {
                                    isDone -> "✓"
                                    isSkipped -> "↷"
                                    isCurrent -> "▶"
                                    else -> "${sp.stepNumber}."
                                },
                                color = if (isDone || isCurrent) CkEmerald else CkMuted,
                                fontWeight = FontWeight.Bold
                            )
                            Text(sp.instruction, color = if (isDone) CkMuted else CkCream, fontSize = 12.sp, modifier = Modifier.weight(1f))
                            Text(if (sp.isTimed) formatCookMmSs(sp.durationSeconds) else "Manual", color = CkGold, fontSize = 11.sp)
                        }
                    }
                }
            }
        }
    }
}
