package com.yt.App.ui.screens

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Matrix
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.RotateLeft
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import com.yt.App.media.SafeMediaImportManager
import com.yt.App.ui.display.*
import com.yt.App.ui.theme.YtTheme
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.Locale
import java.util.UUID
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

private val CropBg: Color @Composable get() = YtTheme.colors.background
private val CropCard: Color @Composable get() = YtTheme.colors.surface
private val CropGreen: Color @Composable get() = YtTheme.colors.primary
private val CropEmerald: Color @Composable get() = YtTheme.colors.secondary
private val CropMint: Color @Composable get() = YtTheme.colors.primaryBright
private val CropCream: Color @Composable get() = YtTheme.colors.onSurface
private val CropMuted: Color @Composable get() = YtTheme.colors.textMuted
private val CropBorder: Color @Composable get() = YtTheme.colors.border
private val CropOnPrimary: Color @Composable get() = YtTheme.colors.onPrimary
private val CropError: Color @Composable get() = YtTheme.colors.error
private val CropErrorBg: Color @Composable get() = YtTheme.colors.errorContainer

private enum class CropDragHandle {
    NONE, TOP_LEFT, TOP_RIGHT, BOTTOM_LEFT, BOTTOM_RIGHT, LEFT, TOP, RIGHT, BOTTOM, MOVE
}

enum class PropertyCropCategoryPreset(
    val id: String,
    val labelEn: String,
    val labelAm: String,
    val defaultAspectRatio: Float?
) {
    PROPERTY_PHOTOS("property_photos", "Property Photos", "የንብረት ፎቶዎች", 4f / 3f),
    BUILDING_EXTERIOR("building_exterior", "Building Exterior", "የውጭ ሕንፃ ገጽታ", 16f / 9f),
    INTERIOR_ROOMS("interior_rooms", "Interior Rooms", "የውስጥ ክፍሎች", 4f / 3f),
    KITCHEN("kitchen", "Kitchen", "ማብሰያ / ኩሽና", 4f / 3f),
    BATHROOM("bathroom", "Bathroom", "መታጠቢያ ቤት", 1f),
    BEDROOM("bedroom", "Bedroom", "መኝታ ቤት", 4f / 3f),
    LIVING_ROOM("living_room", "Living Room", "ሳሎን", 16f / 9f),
    LAND_LOCATION("land_location", "Land / Location", "የቦታ እና አካባቢ ገጽታ", 16f / 9f),
    SUPPORTING_DOCUMENTS("supporting_documents", "Supporting Docs", "ደጋፊ ሰነዶች", 3f / 4f),
    FLOOR_PLANS("floor_plans", "Floor Plans", "የወለል ፕላን", null);

    companion object {
        fun fromId(id: String): PropertyCropCategoryPreset =
            values().firstOrNull { it.id == id } ?: PROPERTY_PHOTOS
    }
}

enum class CropAspectChoice(val label: String, val ratio: Float?) {
    FREE("Free", null),
    ORIGINAL("Original", null),
    RATIO_1_1("1:1", 1f),
    RATIO_4_3("4:3", 4f / 3f),
    RATIO_3_4("3:4", 3f / 4f),
    RATIO_16_9("16:9", 16f / 9f),
    RATIO_9_16("9:16", 9f / 16f),
    RATIO_3_2("3:2", 3f / 2f),
    RATIO_2_3("2:3", 2f / 3f),
    RATIO_21_9("21:9", 21f / 9f),
    CUSTOM("Custom", null)
}

enum class ImageDisplayMode(val label: String) {
    FIT("Fit"),
    FILL("Fill"),
    CROP("Crop"),
    STRETCH("Stretch"),
    ORIGINAL("Original"),
    CUSTOM_POSITION("Custom Pos")
}

data class UniversalImageDisplayMeta(
    val displayMode: ImageDisplayMode = ImageDisplayMode.FIT,
    val aspectLabel: String = "Original",
    val flipHorizontal: Boolean = false,
    val flipVertical: Boolean = false,
    val cornerRadiusDp: Int = 10,
    val borderWidthDp: Int = 0
)

object UniversalImageDisplayStore {
    private const val PREF = "yt_universal_image_display_meta"

    fun save(context: android.content.Context, filePath: String, meta: UniversalImageDisplayMeta) {
        if (filePath.isBlank()) return
        val obj = JSONObject().apply {
            put("mode", meta.displayMode.name)
            put("aspect", meta.aspectLabel)
            put("flipH", meta.flipHorizontal)
            put("flipV", meta.flipVertical)
            put("radius", meta.cornerRadiusDp)
            put("border", meta.borderWidthDp)
        }
        context.getSharedPreferences(PREF, android.content.Context.MODE_PRIVATE)
            .edit().putString(filePath, obj.toString()).apply()
    }

    fun load(context: android.content.Context, filePath: String): UniversalImageDisplayMeta {
        if (filePath.isBlank()) return UniversalImageDisplayMeta()
        val raw = context.getSharedPreferences(PREF, android.content.Context.MODE_PRIVATE)
            .getString(filePath, null) ?: return UniversalImageDisplayMeta()
        return runCatching {
            val obj = JSONObject(raw)
            UniversalImageDisplayMeta(
                displayMode = runCatching { ImageDisplayMode.valueOf(obj.optString("mode")) }
                    .getOrDefault(ImageDisplayMode.FIT),
                aspectLabel = obj.optString("aspect", "Original"),
                flipHorizontal = obj.optBoolean("flipH", false),
                flipVertical = obj.optBoolean("flipV", false),
                cornerRadiusDp = obj.optInt("radius", 10).coerceIn(0, 40),
                borderWidthDp = obj.optInt("border", 0).coerceIn(0, 8)
            )
        }.getOrDefault(UniversalImageDisplayMeta())
    }
}

data class GlobalCropResult(
    val savedFile: File,
    val originalFilePath: String,
    val widthPx: Int,
    val heightPx: Int,
    val rotationDeg: Int,
    val isEdited: Boolean,
    val aspectLabel: String,
    val displayMode: ImageDisplayMode = ImageDisplayMode.FIT,
    val flipHorizontal: Boolean = false,
    val flipVertical: Boolean = false
)

data class PropertyPhotoAttachment(
    val id: String = UUID.randomUUID().toString(),
    val filePath: String,
    val originalPath: String = "",
    val categoryId: String = PropertyCropCategoryPreset.PROPERTY_PHOTOS.id,
    val conditionSectionId: String = "",
    val itemName: String = "",
    val qtyOrSize: String = "",
    val plannedPrice: String = "",
    val note: String = "",
    val caption: String = "",
    val widthPx: Int = 0,
    val heightPx: Int = 0,
    val rotationDeg: Int = 0,
    val isEdited: Boolean = false,
    val aspectRatioLabel: String = "Original",
    val createdAt: Long = System.currentTimeMillis()
) {
    fun effectiveOriginalPath(): String = originalPath.ifBlank { filePath }

    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("filePath", filePath)
        put("originalPath", originalPath)
        put("categoryId", categoryId)
        put("conditionSectionId", conditionSectionId)
        put("itemName", itemName)
        put("qtyOrSize", qtyOrSize)
        put("plannedPrice", plannedPrice)
        put("note", note)
        put("caption", caption)
        put("widthPx", widthPx)
        put("heightPx", heightPx)
        put("rotationDeg", rotationDeg)
        put("isEdited", isEdited)
        put("aspectRatioLabel", aspectRatioLabel)
        put("createdAt", createdAt)
    }

    companion object {
        fun fromJson(obj: JSONObject): PropertyPhotoAttachment = PropertyPhotoAttachment(
            id = obj.optString("id").ifBlank { UUID.randomUUID().toString() },
            filePath = obj.optString("filePath"),
            originalPath = obj.optString("originalPath"),
            categoryId = obj.optString("categoryId").ifBlank { PropertyCropCategoryPreset.PROPERTY_PHOTOS.id },
            conditionSectionId = obj.optString("conditionSectionId"),
            itemName = obj.optString("itemName"),
            qtyOrSize = obj.optString("qtyOrSize"),
            plannedPrice = obj.optString("plannedPrice"),
            note = obj.optString("note"),
            caption = obj.optString("caption"),
            widthPx = obj.optInt("widthPx", 0),
            heightPx = obj.optInt("heightPx", 0),
            rotationDeg = obj.optInt("rotationDeg", 0),
            isEdited = obj.optBoolean("isEdited", false),
            aspectRatioLabel = obj.optString("aspectRatioLabel", "Original"),
            createdAt = obj.optLong("createdAt", System.currentTimeMillis())
        )

        fun decodeList(arr: JSONArray?): List<PropertyPhotoAttachment> {
            if (arr == null) return emptyList()
            val out = mutableListOf<PropertyPhotoAttachment>()
            for (i in 0 until arr.length()) {
                arr.optJSONObject(i)?.let {
                    val item = fromJson(it)
                    if (item.filePath.isNotBlank()) out.add(item)
                }
            }
            return out
        }
    }
}

/**
 * Backward-compatible wrapper preserving existing call sites while delegating to the
 * full Global Free Crop & Resolution Editor.
 */
@Composable
fun ImageCropDialog(
    title: String,
    sourceUri: Uri,
    subDir: String = "purchases",
    prefix: String = "item",
    initialAspectRatio: Float? = null,
    onDismiss: () -> Unit,
    onCroppedSaved: (File) -> Unit
) {
    ImageCropEditorDialog(
        title = title,
        sourceUri = sourceUri,
        existingOriginalPath = null,
        subDir = subDir,
        prefix = prefix,
        initialAspectRatio = initialAspectRatio,
        onDismiss = onDismiss,
        onResult = { res -> onCroppedSaved(res.savedFile) }
    )
}

/**
 * Full-featured Global Image Editor:
 * - Unrestricted Free Crop with all 4 corners + all 4 edges + move + sliders
 * - Free Aspect Ratio: Free, Original, 1:1, 4:3, 16:9, 3:4, Custom W:H
 * - Manual Output Resolution (Width x Height), Original Resolution, or presets (960/1280/1920px)
 * - Format choice: Auto, JPG, PNG, WEBP with zero aspect distortion
 * - Rotate (-90°/+90°), Zoom (1x–4x + pinch), Reposition/Pan, Reset to Original
 * - Optional Crop: "Use Original (No Crop)" OR "Apply & Save"
 */
@Composable
fun ImageCropEditorDialog(
    title: String,
    sourceUri: Uri,
    existingOriginalPath: String? = null,
    subDir: String = "purchases",
    prefix: String = "item",
    initialAspectRatio: Float? = null,
    onDismiss: () -> Unit,
    onResult: (GlobalCropResult) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var persistedOriginalFile by remember { mutableStateOf<File?>(null) }
    var baseBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var originalFullWidth by remember { mutableIntStateOf(0) }
    var originalFullHeight by remember { mutableIntStateOf(0) }
    var rotationDeg by remember { mutableIntStateOf(0) }
    var loadError by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }

    var aspectChoice by remember {
        mutableStateOf(
            when {
                initialAspectRatio == null -> CropAspectChoice.FREE
                abs(initialAspectRatio - 1f) < 0.05f -> CropAspectChoice.RATIO_1_1
                abs(initialAspectRatio - (4f / 3f)) < 0.05f -> CropAspectChoice.RATIO_4_3
                abs(initialAspectRatio - (16f / 9f)) < 0.05f -> CropAspectChoice.RATIO_16_9
                abs(initialAspectRatio - (3f / 4f)) < 0.05f -> CropAspectChoice.RATIO_3_4
                else -> CropAspectChoice.FREE
            }
        )
    }
    var customRatioWText by remember { mutableStateOf("4") }
    var customRatioHText by remember { mutableStateOf("3") }

    // Direct normalized crop rectangle in rotated-image coordinates [0..1]
    var cropLeft by remember { mutableFloatStateOf(0f) }
    var cropTop by remember { mutableFloatStateOf(0f) }
    var cropRight by remember { mutableFloatStateOf(1f) }
    var cropBottom by remember { mutableFloatStateOf(1f) }

    // Viewport magnification & pan for precision cropping
    var zoomFactor by remember { mutableFloatStateOf(1.0f) }
    var viewPanX by remember { mutableFloatStateOf(0f) }
    var viewPanY by remember { mutableFloatStateOf(0f) }

    // Resolution modes: -1 = Original Res, -2 = Custom W x H, >0 = Max Dim
    var resolutionMode by remember { mutableIntStateOf(-1) }
    var customOutWidthText by remember { mutableStateOf("1280") }
    var customOutHeightText by remember { mutableStateOf("960") }
    var matchCropToCustomWh by remember { mutableStateOf(true) }
    var jpegQuality by remember { mutableIntStateOf(92) }
    var outputFormatChoice by remember { mutableStateOf("AUTO") } // AUTO | jpg | png | webp
    var displayMode by remember { mutableStateOf(ImageDisplayMode.FIT) }
    var flipH by remember { mutableStateOf(false) }
    var flipV by remember { mutableStateOf(false) }
    var cornerRadiusDp by remember { mutableIntStateOf(10) }
    var borderWidthDp by remember { mutableIntStateOf(0) }
    var previewCanvasSize by remember { mutableStateOf(IntSize.Zero) }
    var activeHandle by remember { mutableStateOf(CropDragHandle.NONE) }

    LaunchedEffect(sourceUri, existingOriginalPath) {
        loadError = null
        val resolvedRegistryPath = runCatching {
            val rawStr = if (sourceUri.scheme == "file") sourceUri.path.orEmpty() else sourceUri.toString()
            SafeMediaImportManager.resolveOriginalPath(context, rawStr)
        }.getOrDefault("")
        val origFile = when {
            !existingOriginalPath.isNullOrBlank() && File(existingOriginalPath).exists() -> File(existingOriginalPath)
            resolvedRegistryPath.isNotBlank() && File(resolvedRegistryPath).exists() -> File(resolvedRegistryPath)
            sourceUri.scheme == "file" && sourceUri.path != null && File(sourceUri.path!!).exists() -> File(sourceUri.path!!)
            else -> SafeMediaImportManager.copyOriginalImageSafely(context, sourceUri, subDir, prefix).getOrNull()
        }
        persistedOriginalFile = origFile
        val decodeTarget = origFile?.absolutePath ?: sourceUri.toString()
        val (origW, origH) = SafeMediaImportManager.inspectImageBounds(context, decodeTarget)
        originalFullWidth = origW
        originalFullHeight = origH
        if (origW > 0 && origH > 0) {
            customOutWidthText = origW.toString()
            customOutHeightText = origH.toString()
        }
        val res = SafeMediaImportManager.decodeBitmapSafely(context, decodeTarget, maxDimPx = 2400)
        res.onSuccess { bmp ->
            baseBitmap = bmp
            if (initialAspectRatio != null) {
                val imgR = bmp.width.toFloat() / bmp.height.toFloat().coerceAtLeast(1f)
                val wFrac: Float
                val hFrac: Float
                if (initialAspectRatio > imgR) {
                    wFrac = 0.94f
                    hFrac = ((0.94f * imgR) / initialAspectRatio).coerceIn(0.2f, 0.98f)
                } else {
                    hFrac = 0.94f
                    wFrac = ((0.94f * initialAspectRatio) / imgR).coerceIn(0.2f, 0.98f)
                }
                cropLeft = ((1f - wFrac) / 2f).coerceIn(0f, 0.9f)
                cropRight = (cropLeft + wFrac).coerceIn(cropLeft + 0.08f, 1f)
                cropTop = ((1f - hFrac) / 2f).coerceIn(0f, 0.9f)
                cropBottom = (cropTop + hFrac).coerceIn(cropTop + 0.08f, 1f)
            } else {
                cropLeft = 0f; cropTop = 0f; cropRight = 1f; cropBottom = 1f
            }
        }.onFailure { err ->
            loadError = err.message ?: "Unable to decode selected image."
        }
    }

    val displayBitmap by remember(baseBitmap, rotationDeg, flipH, flipV) {
        derivedStateOf {
            val raw = baseBitmap ?: return@derivedStateOf null
            val normRot = ((rotationDeg % 360) + 360) % 360
            if (normRot == 0 && !flipH && !flipV) raw
            else runCatching {
                val m = Matrix().apply {
                    postRotate(normRot.toFloat())
                    postScale(if (flipH) -1f else 1f, if (flipV) -1f else 1f)
                }
                Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, m, true)
            }.getOrDefault(raw)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            baseBitmap?.let { if (!it.isRecycled) it.recycle() }
            baseBitmap = null
        }
    }

    fun applyTargetAspectRatio(targetRatio: Float?, imgBmp: Bitmap?) {
        val bmp = imgBmp ?: return
        if (targetRatio == null) return
        val imgRatio = bmp.width.toFloat() / bmp.height.toFloat().coerceAtLeast(1f)
        val wFrac: Float
        val hFrac: Float
        if (targetRatio >= imgRatio) {
            wFrac = 0.92f
            hFrac = ((0.92f * imgRatio) / targetRatio).coerceIn(0.14f, 1.0f)
        } else {
            hFrac = 0.92f
            wFrac = ((0.92f * targetRatio) / imgRatio).coerceIn(0.14f, 1.0f)
        }
        val cx = ((cropLeft + cropRight) / 2f).coerceIn(wFrac / 2f, 1f - wFrac / 2f)
        val cy = ((cropTop + cropBottom) / 2f).coerceIn(hFrac / 2f, 1f - hFrac / 2f)
        cropLeft = (cx - wFrac / 2f).coerceIn(0f, 1f - wFrac)
        cropRight = (cropLeft + wFrac).coerceIn(cropLeft + 0.06f, 1f)
        cropTop = (cy - hFrac / 2f).coerceIn(0f, 1f - hFrac)
        cropBottom = (cropTop + hFrac).coerceIn(cropTop + 0.06f, 1f)
    }

    fun applyAspectRatioPreset(choice: CropAspectChoice, imgBmp: Bitmap?) {
        aspectChoice = choice
        when (choice) {
            CropAspectChoice.FREE -> Unit
            CropAspectChoice.ORIGINAL -> {
                cropLeft = 0f; cropTop = 0f; cropRight = 1f; cropBottom = 1f
            }
            CropAspectChoice.CUSTOM -> {
                val rw = customRatioWText.toFloatOrNull()?.coerceAtLeast(0.1f) ?: 4f
                val rh = customRatioHText.toFloatOrNull()?.coerceAtLeast(0.1f) ?: 3f
                applyTargetAspectRatio(rw / rh, imgBmp)
            }
            else -> applyTargetAspectRatio(choice.ratio, imgBmp)
        }
    }

    fun clampViewportPan(z: Float, px: Float, py: Float, cw: Float, ch: Float): Pair<Float, Float> {
        val maxPx = (cw * (z - 1f) * 0.5f).coerceAtLeast(0f)
        val maxPy = (ch * (z - 1f) * 0.5f).coerceAtLeast(0f)
        return px.coerceIn(-maxPx, maxPx) to py.coerceIn(-maxPy, maxPy)
    }

    val safeLeft = cropLeft.coerceIn(0f, 0.94f)
    val safeRight = cropRight.coerceIn(safeLeft + 0.06f, 1f)
    val safeTop = cropTop.coerceIn(0f, 0.94f)
    val safeBottom = cropBottom.coerceIn(safeTop + 0.06f, 1f)

    // Determine effective visual ratio lock (in bitmap pixels W/H)
    val activePixelAspectLock: Float? = when {
        resolutionMode == -2 && matchCropToCustomWh -> {
            val cw = customOutWidthText.toFloatOrNull()?.takeIf { it > 0f }
            val ch = customOutHeightText.toFloatOrNull()?.takeIf { it > 0f }
            if (cw != null && ch != null) cw / ch else null
        }
        aspectChoice == CropAspectChoice.FREE -> null
        aspectChoice == CropAspectChoice.ORIGINAL -> displayBitmap?.let { it.width.toFloat() / it.height.toFloat().coerceAtLeast(1f) }
        aspectChoice == CropAspectChoice.CUSTOM -> {
            val rw = customRatioWText.toFloatOrNull()?.coerceAtLeast(0.1f) ?: 4f
            val rh = customRatioHText.toFloatOrNull()?.coerceAtLeast(0.1f) ?: 3f
            rw / rh
        }
        else -> aspectChoice.ratio
    }

    val stateRef = rememberUpdatedState(
        Triple(
            floatArrayOf(safeLeft, safeTop, safeRight, safeBottom),
            activePixelAspectLock,
            Triple(zoomFactor, viewPanX, viewPanY)
        )
    )

    Dialog(
        onDismissRequest = { if (!saving) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = CropBg,
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.5.dp, CropGreen.copy(alpha = 0.7f)),
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp)
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.Crop, contentDescription = null, tint = CropGreen)
                        Column {
                            Text("IMAGE IMPORT & FREE CROP STUDIO", color = CropGreen, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            Text(title.ifBlank { "Image Editor" }, color = CropCream, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            if (originalFullWidth > 0 && originalFullHeight > 0) {
                                Text("Source: ${originalFullWidth}×${originalFullHeight} px · JPG / PNG / WEBP", color = CropMuted, fontSize = 11.sp)
                            }
                        }
                    }
                    if (!saving) {
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Default.Close, contentDescription = "Close", tint = CropMuted)
                        }
                    }
                }

                val bmp = displayBitmap
                if (loadError != null) {
                    Surface(
                        color = CropErrorBg,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, CropError)
                    ) {
                        Text(loadError.orEmpty(), color = CropError, fontSize = 12.sp, modifier = Modifier.padding(12.dp))
                    }
                } else if (bmp == null) {
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 28.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(color = CropGreen, modifier = Modifier.size(28.dp))
                        Spacer(Modifier.width(10.dp))
                        Text("Loading full image...", color = CropCream, fontSize = 13.sp)
                    }
                } else {
                    val imgAspect = (bmp.width.toFloat() / bmp.height.toFloat().coerceAtLeast(1f)).coerceIn(0.42f, 2.3f)
                    val bmpAspect = bmp.width.toFloat() / bmp.height.toFloat().coerceAtLeast(1f)
                    Text(
                        "Drag any corner or edge to resize crop · Drag inside to reposition · Use Zoom & Sliders to fine-tune",
                        color = CropMuted,
                        fontSize = 10.sp
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 290.dp)
                            .aspectRatio(imgAspect, matchHeightConstraintsFirst = true)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color.Black)
                            .onSizeChanged { sz ->
                                previewCanvasSize = sz
                                val clamped = clampViewportPan(zoomFactor, viewPanX, viewPanY, sz.width.toFloat(), sz.height.toFloat())
                                viewPanX = clamped.first
                                viewPanY = clamped.second
                            }
                            .pointerInput(bmp) {
                                detectTransformGestures { _, pan, zoom, _ ->
                                    if (activeHandle == CropDragHandle.NONE && abs(zoom - 1f) > 0.01f) {
                                        val cw = previewCanvasSize.width.toFloat().coerceAtLeast(1f)
                                        val ch = previewCanvasSize.height.toFloat().coerceAtLeast(1f)
                                        val nextZoom = (zoomFactor * zoom).coerceIn(1.0f, 4.0f)
                                        val (clX, clY) = clampViewportPan(nextZoom, viewPanX + pan.x, viewPanY + pan.y, cw, ch)
                                        zoomFactor = nextZoom
                                        viewPanX = clX
                                        viewPanY = clY
                                    }
                                }
                            }
                            .pointerInput(bmp, bmpAspect) {
                                detectDragGestures(
                                    onDragStart = { startOffset ->
                                        val (bounds, _, vp) = stateRef.value
                                        val cw = previewCanvasSize.width.toFloat().coerceAtLeast(1f)
                                        val ch = previewCanvasSize.height.toFloat().coerceAtLeast(1f)
                                        val z = vp.first.coerceAtLeast(1f)
                                        val px = vp.second
                                        val py = vp.third
                                        val tx = (0.5f + ((startOffset.x - px) - cw * 0.5f) / (cw * z)).coerceIn(0f, 1f)
                                        val ty = (0.5f + ((startOffset.y - py) - ch * 0.5f) / (ch * z)).coerceIn(0f, 1f)
                                        val l = bounds[0]; val t = bounds[1]; val r = bounds[2]; val b = bounds[3]
                                        val thr = (0.085f / z).coerceIn(0.03f, 0.11f)
                                        val nearL = abs(tx - l) < thr
                                        val nearR = abs(tx - r) < thr
                                        val nearT = abs(ty - t) < thr
                                        val nearB = abs(ty - b) < thr
                                        activeHandle = when {
                                            nearL && nearT -> CropDragHandle.TOP_LEFT
                                            nearR && nearT -> CropDragHandle.TOP_RIGHT
                                            nearL && nearB -> CropDragHandle.BOTTOM_LEFT
                                            nearR && nearB -> CropDragHandle.BOTTOM_RIGHT
                                            nearL && ty in (t - thr)..(b + thr) -> CropDragHandle.LEFT
                                            nearR && ty in (t - thr)..(b + thr) -> CropDragHandle.RIGHT
                                            nearT && tx in (l - thr)..(r + thr) -> CropDragHandle.TOP
                                            nearB && tx in (l - thr)..(r + thr) -> CropDragHandle.BOTTOM
                                            tx in l..r && ty in t..b -> CropDragHandle.MOVE
                                            else -> CropDragHandle.NONE
                                        }
                                    },
                                    onDragEnd = { activeHandle = CropDragHandle.NONE },
                                    onDragCancel = { activeHandle = CropDragHandle.NONE },
                                    onDrag = { change, dragAmount ->
                                        change.consume()
                                        val (bounds, lockPixRatio, vp) = stateRef.value
                                        val cw = previewCanvasSize.width.toFloat().coerceAtLeast(1f)
                                        val ch = previewCanvasSize.height.toFloat().coerceAtLeast(1f)
                                        val z = vp.first.coerceAtLeast(1f)
                                        val dx = dragAmount.x / (cw * z)
                                        val dy = dragAmount.y / (ch * z)
                                        var l = bounds[0]; var t = bounds[1]; var r = bounds[2]; var b = bounds[3]
                                        val minSpan = 0.07f
                                        val normAspectLock = lockPixRatio?.let { it / bmpAspect }

                                        when (activeHandle) {
                                            CropDragHandle.MOVE -> {
                                                val w = r - l; val h = b - t
                                                val nl = (l + dx).coerceIn(0f, 1f - w)
                                                val nt = (t + dy).coerceIn(0f, 1f - h)
                                                l = nl; r = nl + w; t = nt; b = nt + h
                                            }
                                            CropDragHandle.NONE -> {
                                                val (clX, clY) = clampViewportPan(z, viewPanX + dragAmount.x, viewPanY + dragAmount.y, cw, ch)
                                                viewPanX = clX; viewPanY = clY
                                            }
                                            else -> {
                                                if (activeHandle == CropDragHandle.LEFT || activeHandle == CropDragHandle.TOP_LEFT || activeHandle == CropDragHandle.BOTTOM_LEFT) {
                                                    l = (l + dx).coerceIn(0f, r - minSpan)
                                                }
                                                if (activeHandle == CropDragHandle.RIGHT || activeHandle == CropDragHandle.TOP_RIGHT || activeHandle == CropDragHandle.BOTTOM_RIGHT) {
                                                    r = (r + dx).coerceIn(l + minSpan, 1f)
                                                }
                                                if (activeHandle == CropDragHandle.TOP || activeHandle == CropDragHandle.TOP_LEFT || activeHandle == CropDragHandle.TOP_RIGHT) {
                                                    t = (t + dy).coerceIn(0f, b - minSpan)
                                                }
                                                if (activeHandle == CropDragHandle.BOTTOM || activeHandle == CropDragHandle.BOTTOM_LEFT || activeHandle == CropDragHandle.BOTTOM_RIGHT) {
                                                    b = (b + dy).coerceIn(t + minSpan, 1f)
                                                }
                                                if (normAspectLock != null && normAspectLock > 0.05f) {
                                                    when (activeHandle) {
                                                        CropDragHandle.LEFT, CropDragHandle.RIGHT -> {
                                                            val targetH = ((r - l) / normAspectLock).coerceIn(minSpan, 1f)
                                                            val cy = ((t + b) / 2f).coerceIn(targetH / 2f, 1f - targetH / 2f)
                                                            t = (cy - targetH / 2f).coerceIn(0f, 1f - targetH)
                                                            b = (t + targetH).coerceIn(t + minSpan, 1f)
                                                            val maxW = (b - t) * normAspectLock
                                                            if (r - l > maxW) {
                                                                if (activeHandle == CropDragHandle.LEFT) l = r - maxW else r = l + maxW
                                                            }
                                                        }
                                                        CropDragHandle.TOP, CropDragHandle.BOTTOM -> {
                                                            val targetW = ((b - t) * normAspectLock).coerceIn(minSpan, 1f)
                                                            val cx = ((l + r) / 2f).coerceIn(targetW / 2f, 1f - targetW / 2f)
                                                            l = (cx - targetW / 2f).coerceIn(0f, 1f - targetW)
                                                            r = (l + targetW).coerceIn(l + minSpan, 1f)
                                                            val maxH = (r - l) / normAspectLock
                                                            if (b - t > maxH) {
                                                                if (activeHandle == CropDragHandle.TOP) t = b - maxH else b = t + maxH
                                                            }
                                                        }
                                                        else -> {
                                                            val targetH = ((r - l) / normAspectLock).coerceIn(minSpan, 1f)
                                                            if (activeHandle == CropDragHandle.TOP_LEFT || activeHandle == CropDragHandle.TOP_RIGHT) {
                                                                t = (b - targetH).coerceIn(0f, b - minSpan)
                                                            } else {
                                                                b = (t + targetH).coerceIn(t + minSpan, 1f)
                                                            }
                                                            val allowedW = ((b - t) * normAspectLock).coerceIn(minSpan, 1f)
                                                            if (abs((r - l) - allowedW) > 0.005f) {
                                                                if (activeHandle == CropDragHandle.TOP_LEFT || activeHandle == CropDragHandle.BOTTOM_LEFT) {
                                                                    l = (r - allowedW).coerceIn(0f, r - minSpan)
                                                                } else {
                                                                    r = (l + allowedW).coerceIn(l + minSpan, 1f)
                                                                }
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                        cropLeft = l; cropTop = t; cropRight = r; cropBottom = b
                                    }
                                )
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "Crop source",
                            contentScale = ContentScale.FillBounds,
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    scaleX = zoomFactor
                                    scaleY = zoomFactor
                                    translationX = viewPanX
                                    translationY = viewPanY
                                }
                        )
                        val cropBoxStroke = CropGreen
                        val cropHandleFill = CropMint
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            fun mapX(nx: Float): Float = size.width * 0.5f + ((nx - 0.5f) * size.width) * zoomFactor + viewPanX
                            fun mapY(ny: Float): Float = size.height * 0.5f + ((ny - 0.5f) * size.height) * zoomFactor + viewPanY

                            val leftPx = mapX(safeLeft).coerceIn(0f, size.width)
                            val topPx = mapY(safeTop).coerceIn(0f, size.height)
                            val rightPx = mapX(safeRight).coerceIn(leftPx, size.width)
                            val bottomPx = mapY(safeBottom).coerceIn(topPx, size.height)
                            val boxW = (rightPx - leftPx).coerceAtLeast(1f)
                            val boxH = (bottomPx - topPx).coerceAtLeast(1f)
                            val dimColor = Color.Black.copy(alpha = 0.58f)

                            drawRect(dimColor, topLeft = Offset.Zero, size = Size(size.width, topPx))
                            drawRect(dimColor, topLeft = Offset(0f, bottomPx), size = Size(size.width, size.height - bottomPx))
                            drawRect(dimColor, topLeft = Offset(0f, topPx), size = Size(leftPx, boxH))
                            drawRect(dimColor, topLeft = Offset(rightPx, topPx), size = Size(size.width - rightPx, boxH))

                            drawRect(
                                color = cropBoxStroke,
                                topLeft = Offset(leftPx, topPx),
                                size = Size(boxW, boxH),
                                style = Stroke(width = 4.5f)
                            )
                            val gridColor = cropBoxStroke.copy(alpha = 0.35f)
                            drawLine(gridColor, Offset(leftPx + boxW / 3f, topPx), Offset(leftPx + boxW / 3f, bottomPx), strokeWidth = 1.5f)
                            drawLine(gridColor, Offset(leftPx + 2f * boxW / 3f, topPx), Offset(leftPx + 2f * boxW / 3f, bottomPx), strokeWidth = 1.5f)
                            drawLine(gridColor, Offset(leftPx, topPx + boxH / 3f), Offset(rightPx, topPx + boxH / 3f), strokeWidth = 1.5f)
                            drawLine(gridColor, Offset(leftPx, topPx + 2f * boxH / 3f), Offset(rightPx, topPx + 2f * boxH / 3f), strokeWidth = 1.5f)

                            // All 4 Corner handles + 4 Edge midpoint pills
                            listOf(
                                Offset(leftPx, topPx),
                                Offset(rightPx, topPx),
                                Offset(leftPx, bottomPx),
                                Offset(rightPx, bottomPx)
                            ).forEach { corner ->
                                drawCircle(color = cropBoxStroke, radius = 10f, center = corner)
                            }
                            listOf(
                                Offset((leftPx + rightPx) / 2f, topPx),
                                Offset((leftPx + rightPx) / 2f, bottomPx),
                                Offset(leftPx, (topPx + bottomPx) / 2f),
                                Offset(rightPx, (topPx + bottomPx) / 2f)
                            ).forEach { edgeMid ->
                                drawCircle(color = cropHandleFill, radius = 6.5f, center = edgeMid)
                            }
                        }
                    }

                    // Crop pixel readout & live planned output size
                    val normRot = ((rotationDeg % 360) + 360) % 360
                    val fullW = if (originalFullWidth > 0 && originalFullHeight > 0) {
                        if (normRot == 90 || normRot == 270) originalFullHeight else originalFullWidth
                    } else bmp.width
                    val fullH = if (originalFullWidth > 0 && originalFullHeight > 0) {
                        if (normRot == 90 || normRot == 270) originalFullWidth else originalFullHeight
                    } else bmp.height
                    val selFullW = ((safeRight - safeLeft) * fullW).roundToInt().coerceAtLeast(1)
                    val selFullH = ((safeBottom - safeTop) * fullH).roundToInt().coerceAtLeast(1)
                    val plannedOutSize = when {
                        resolutionMode == -2 -> {
                            val cw = customOutWidthText.toIntOrNull()?.coerceIn(32, 4096) ?: selFullW
                            val ch = customOutHeightText.toIntOrNull()?.coerceIn(32, 4096) ?: selFullH
                            cw to ch
                        }
                        resolutionMode > 0 && max(selFullW, selFullH) > resolutionMode -> {
                            val sc = resolutionMode.toFloat() / max(selFullW, selFullH).toFloat()
                            max(1, (selFullW * sc).roundToInt()) to max(1, (selFullH * sc).roundToInt())
                        }
                        else -> selFullW to selFullH
                    }
                    Surface(
                        color = CropCard,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, CropBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            "Crop Selection: ${selFullW}×${selFullH} px  ·  Export: ${plannedOutSize.first}×${plannedOutSize.second} px  ·  Rot: ${rotationDeg}° · Zoom: ${"%.2f".format(Locale.US, zoomFactor)}x",
                            color = CropMint,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                        )
                    }

                    // Rotate & Reset Actions
                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        OutlinedButton(
                            onClick = { rotationDeg = (rotationDeg - 90) % 360 },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Filled.RotateLeft, contentDescription = null, tint = CropGreen, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("-90°", color = CropCream, fontSize = 11.sp)
                        }
                        OutlinedButton(
                            onClick = { rotationDeg = (rotationDeg + 90) % 360 },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Filled.RotateRight, contentDescription = null, tint = CropGreen, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("+90°", color = CropCream, fontSize = 11.sp)
                        }
                        OutlinedButton(
                            onClick = { flipH = !flipH },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text(if (flipH) "Flip H ✓" else "Flip H", color = if (flipH) CropMint else CropCream, fontSize = 11.sp)
                        }
                        OutlinedButton(
                            onClick = { flipV = !flipV },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text(if (flipV) "Flip V ✓" else "Flip V", color = if (flipV) CropMint else CropCream, fontSize = 11.sp)
                        }
                        OutlinedButton(
                            onClick = {
                                rotationDeg = 0
                                flipH = false; flipV = false
                                displayMode = ImageDisplayMode.FIT
                                cornerRadiusDp = 10; borderWidthDp = 0
                                aspectChoice = CropAspectChoice.FREE
                                cropLeft = 0f; cropTop = 0f; cropRight = 1f; cropBottom = 1f
                                zoomFactor = 1.0f; viewPanX = 0f; viewPanY = 0f
                                resolutionMode = -1
                                outputFormatChoice = "AUTO"
                            },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Icon(Icons.Default.RestartAlt, contentDescription = null, tint = CropGreen, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Reset", color = CropCream, fontSize = 11.sp)
                        }
                    }

                    // Display Mode Chips (Fit, Fill, Crop, Stretch, Original, Custom Pos)
                    Text("Display Mode:", color = CropMuted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ImageDisplayMode.values().forEach { dm ->
                            FilterChip(
                                selected = displayMode == dm,
                                onClick = { displayMode = dm },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = CropGreen.copy(alpha = 0.22f),
                                    selectedLabelColor = CropMint
                                ),
                                label = { Text(dm.label, fontSize = 11.sp) }
                            )
                        }
                    }

                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Column(Modifier.weight(1f)) {
                            Text("Corner Radius: ${cornerRadiusDp}dp", color = CropMuted, fontSize = 10.sp)
                            Slider(
                                value = cornerRadiusDp.toFloat(),
                                onValueChange = { cornerRadiusDp = it.roundToInt() },
                                valueRange = 0f..36f,
                                colors = SliderDefaults.colors(thumbColor = CropGreen, activeTrackColor = CropGreen)
                            )
                        }
                        Column(Modifier.weight(1f)) {
                            Text("Border: ${borderWidthDp}dp", color = CropMuted, fontSize = 10.sp)
                            Slider(
                                value = borderWidthDp.toFloat(),
                                onValueChange = { borderWidthDp = it.roundToInt() },
                                valueRange = 0f..6f,
                                colors = SliderDefaults.colors(thumbColor = CropGreen, activeTrackColor = CropGreen)
                            )
                        }
                    }

                    // Aspect Ratio Chips (10 Ratios + Free)
                    Text("Aspect Ratio:", color = CropMuted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        CropAspectChoice.values().forEach { choice ->
                            FilterChip(
                                selected = aspectChoice == choice,
                                onClick = { applyAspectRatioPreset(choice, bmp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = CropGreen.copy(alpha = 0.22f),
                                    selectedLabelColor = CropMint
                                ),
                                label = { Text(choice.label, fontSize = 11.sp) }
                            )
                        }
                    }

                    if (aspectChoice == CropAspectChoice.CUSTOM) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(
                                value = customRatioWText,
                                onValueChange = {
                                    customRatioWText = it.filter { ch -> ch.isDigit() || ch == '.' }
                                    applyAspectRatioPreset(CropAspectChoice.CUSTOM, bmp)
                                },
                                label = { Text("Ratio W", fontSize = 11.sp) },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.weight(1f)
                            )
                            Text(":", color = CropGreen, fontWeight = FontWeight.Bold)
                            OutlinedTextField(
                                value = customRatioHText,
                                onValueChange = {
                                    customRatioHText = it.filter { ch -> ch.isDigit() || ch == '.' }
                                    applyAspectRatioPreset(CropAspectChoice.CUSTOM, bmp)
                                },
                                label = { Text("Ratio H", fontSize = 11.sp) },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    // Zoom & Fine Crop Adjustments
                    Text("Zoom (${"%.2f".format(Locale.US, zoomFactor)}x)", color = CropMuted, fontSize = 11.sp)
                    Slider(
                        value = zoomFactor,
                        onValueChange = {
                            val nextZ = it.coerceIn(1.0f, 4.0f)
                            zoomFactor = nextZ
                            val cw = previewCanvasSize.width.toFloat().coerceAtLeast(1f)
                            val ch = previewCanvasSize.height.toFloat().coerceAtLeast(1f)
                            val cl = clampViewportPan(nextZ, viewPanX, viewPanY, cw, ch)
                            viewPanX = cl.first
                            viewPanY = cl.second
                        },
                        valueRange = 1.0f..4.0f,
                        colors = SliderDefaults.colors(thumbColor = CropGreen, activeTrackColor = CropGreen)
                    )

                    val curCropWFrac = (safeRight - safeLeft).coerceIn(0.06f, 1f)
                    val curCropHFrac = (safeBottom - safeTop).coerceIn(0.06f, 1f)
                    val curCx = ((safeLeft + safeRight) / 2f).coerceIn(0f, 1f)
                    val curCy = ((safeTop + safeBottom) / 2f).coerceIn(0f, 1f)

                    Text("Crop Width (${(curCropWFrac * 100).toInt()}%) & Horizontal Shift", color = CropMuted, fontSize = 10.sp)
                    Slider(
                        value = curCropWFrac,
                        onValueChange = { newW ->
                            val clampedW = newW.coerceIn(0.08f, 1f)
                            val hAdj = if (activePixelAspectLock != null) {
                                (clampedW * bmpAspect / activePixelAspectLock).coerceIn(0.08f, 1f)
                            } else curCropHFrac
                            val cx = curCx.coerceIn(clampedW / 2f, 1f - clampedW / 2f)
                            val cy = curCy.coerceIn(hAdj / 2f, 1f - hAdj / 2f)
                            cropLeft = (cx - clampedW / 2f).coerceIn(0f, 1f - clampedW)
                            cropRight = (cropLeft + clampedW).coerceIn(cropLeft + 0.06f, 1f)
                            cropTop = (cy - hAdj / 2f).coerceIn(0f, 1f - hAdj)
                            cropBottom = (cropTop + hAdj).coerceIn(cropTop + 0.06f, 1f)
                        },
                        valueRange = 0.08f..1.0f,
                        colors = SliderDefaults.colors(thumbColor = CropGreen, activeTrackColor = CropGreen)
                    )
                    Slider(
                        value = curCx,
                        onValueChange = { nextCx ->
                            val half = curCropWFrac / 2f
                            val scx = nextCx.coerceIn(half, 1f - half)
                            cropLeft = (scx - half).coerceIn(0f, 1f - curCropWFrac)
                            cropRight = (cropLeft + curCropWFrac).coerceIn(cropLeft + 0.06f, 1f)
                        },
                        valueRange = 0f..1f,
                        colors = SliderDefaults.colors(thumbColor = CropEmerald, activeTrackColor = CropEmerald)
                    )

                    Text("Crop Height (${(curCropHFrac * 100).toInt()}%) & Vertical Shift", color = CropMuted, fontSize = 10.sp)
                    Slider(
                        value = curCropHFrac,
                        onValueChange = { newH ->
                            val clampedH = newH.coerceIn(0.08f, 1f)
                            val wAdj = if (activePixelAspectLock != null) {
                                (clampedH * activePixelAspectLock / bmpAspect).coerceIn(0.08f, 1f)
                            } else curCropWFrac
                            val cx = curCx.coerceIn(wAdj / 2f, 1f - wAdj / 2f)
                            val cy = curCy.coerceIn(clampedH / 2f, 1f - clampedH / 2f)
                            cropTop = (cy - clampedH / 2f).coerceIn(0f, 1f - clampedH)
                            cropBottom = (cropTop + clampedH).coerceIn(cropTop + 0.06f, 1f)
                            cropLeft = (cx - wAdj / 2f).coerceIn(0f, 1f - wAdj)
                            cropRight = (cropLeft + wAdj).coerceIn(cropLeft + 0.06f, 1f)
                        },
                        valueRange = 0.08f..1.0f,
                        colors = SliderDefaults.colors(thumbColor = CropGreen, activeTrackColor = CropGreen)
                    )
                    Slider(
                        value = curCy,
                        onValueChange = { nextCy ->
                            val half = curCropHFrac / 2f
                            val scy = nextCy.coerceIn(half, 1f - half)
                            cropTop = (scy - half).coerceIn(0f, 1f - curCropHFrac)
                            cropBottom = (cropTop + curCropHFrac).coerceIn(cropTop + 0.06f, 1f)
                        },
                        valueRange = 0f..1f,
                        colors = SliderDefaults.colors(thumbColor = CropEmerald, activeTrackColor = CropEmerald)
                    )

                    // Output Resolution & Format Control
                    Text("Output Resolution, Format & Quality:", color = CropMuted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(-1 to "Original Res", 960 to "960px", 1280 to "1280px", 1920 to "1920px", -2 to "Custom W×H").forEach { (mode, lbl) ->
                            FilterChip(
                                selected = resolutionMode == mode,
                                onClick = {
                                    resolutionMode = mode
                                    if (mode == -2 && matchCropToCustomWh) {
                                        val cw = customOutWidthText.toFloatOrNull()?.takeIf { it > 0f }
                                        val ch = customOutHeightText.toFloatOrNull()?.takeIf { it > 0f }
                                        if (cw != null && ch != null) applyTargetAspectRatio(cw / ch, bmp)
                                    }
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = CropGreen.copy(alpha = 0.22f),
                                    selectedLabelColor = CropMint
                                ),
                                label = { Text(lbl, fontSize = 11.sp) }
                            )
                        }
                    }

                    if (resolutionMode == -2) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(
                                value = customOutWidthText,
                                onValueChange = { txt ->
                                    customOutWidthText = txt.filter { ch -> ch.isDigit() }
                                    if (matchCropToCustomWh) {
                                        val cw = customOutWidthText.toFloatOrNull()?.takeIf { it > 0f }
                                        val ch = customOutHeightText.toFloatOrNull()?.takeIf { it > 0f }
                                        if (cw != null && ch != null) applyTargetAspectRatio(cw / ch, bmp)
                                    }
                                },
                                label = { Text("Width px", fontSize = 11.sp) },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f)
                            )
                            Text("×", color = CropGreen, fontWeight = FontWeight.Bold)
                            OutlinedTextField(
                                value = customOutHeightText,
                                onValueChange = { txt ->
                                    customOutHeightText = txt.filter { ch -> ch.isDigit() }
                                    if (matchCropToCustomWh) {
                                        val cw = customOutWidthText.toFloatOrNull()?.takeIf { it > 0f }
                                        val ch = customOutHeightText.toFloatOrNull()?.takeIf { it > 0f }
                                        if (cw != null && ch != null) applyTargetAspectRatio(cw / ch, bmp)
                                    }
                                },
                                label = { Text("Height px", fontSize = 11.sp) },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(
                                checked = matchCropToCustomWh,
                                onCheckedChange = { checked ->
                                    matchCropToCustomWh = checked
                                    if (checked) {
                                        val cw = customOutWidthText.toFloatOrNull()?.takeIf { it > 0f }
                                        val ch = customOutHeightText.toFloatOrNull()?.takeIf { it > 0f }
                                        if (cw != null && ch != null) applyTargetAspectRatio(cw / ch, bmp)
                                    }
                                },
                                colors = CheckboxDefaults.colors(checkedColor = CropGreen)
                            )
                            Text(
                                "Lock crop frame to Width × Height ratio (prevents distortion)",
                                color = CropMuted,
                                fontSize = 11.sp
                            )
                        }
                    }

                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf("AUTO" to "Auto Format", "jpg" to "JPG", "png" to "PNG", "webp" to "WEBP").forEach { (fmtKey, lbl) ->
                            FilterChip(
                                selected = outputFormatChoice == fmtKey,
                                onClick = { outputFormatChoice = fmtKey },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = CropGreen.copy(alpha = 0.22f),
                                    selectedLabelColor = CropMint
                                ),
                                label = { Text(lbl, fontSize = 11.sp) }
                            )
                        }
                        listOf(80, 92, 98).forEach { qOpt ->
                            FilterChip(
                                selected = jpegQuality == qOpt,
                                onClick = { jpegQuality = qOpt },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = CropGreen.copy(alpha = 0.22f),
                                    selectedLabelColor = CropMint
                                ),
                                label = { Text("Q$qOpt%", fontSize = 11.sp) }
                            )
                        }
                    }

                    // Bottom Action Buttons: Optional Direct Original vs Crop & Apply (Green Accent Primary Action)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(
                            enabled = !saving,
                            onClick = onDismiss,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
                        ) { Text("Cancel", color = CropMuted, fontSize = 11.sp) }

                        OutlinedButton(
                            enabled = !saving && persistedOriginalFile != null,
                            onClick = {
                                val orig = persistedOriginalFile ?: return@OutlinedButton
                                saving = true
                                scope.launch {
                                    val (w, h) = SafeMediaImportManager.inspectImageBounds(context, orig.absolutePath)
                                    saving = false
                                    onResult(
                                        GlobalCropResult(
                                            savedFile = orig,
                                            originalFilePath = orig.absolutePath,
                                            widthPx = w,
                                            heightPx = h,
                                            rotationDeg = 0,
                                            isEdited = false,
                                            aspectLabel = "Original"
                                        )
                                    )
                                }
                            },
                            border = BorderStroke(1.dp, CropGreen.copy(alpha = 0.7f)),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Use Original (No Crop)", color = CropMint, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }

                        Button(
                            enabled = !saving,
                            onClick = {
                                saving = true
                                scope.launch {
                                    val origPath = persistedOriginalFile?.absolutePath ?: ""
                                    val customW = if (resolutionMode == -2) customOutWidthText.toIntOrNull() else null
                                    val customH = if (resolutionMode == -2) customOutHeightText.toIntOrNull() else null
                                    val saved = SafeMediaImportManager.saveEditedBitmap(
                                        context = context,
                                        source = bmp,
                                        normLeft = safeLeft,
                                        normTop = safeTop,
                                        normRight = safeRight,
                                        normBottom = safeBottom,
                                        subDir = subDir,
                                        prefix = prefix,
                                        keepOriginalResolution = resolutionMode == -1,
                                        customTargetWidth = customW,
                                        customTargetHeight = customH,
                                        maxOutputDimPx = if (resolutionMode > 0) resolutionMode else 2400,
                                        quality = jpegQuality,
                                        rotationDeg = rotationDeg,
                                        originalSourcePath = origPath.ifBlank { null },
                                        outputFormatExt = if (outputFormatChoice == "AUTO") null else outputFormatChoice,
                                        preventStretchToCustomSize = true
                                    )
                                    saving = false
                                    saved.onSuccess { outFile ->
                                        val (rw, rh) = SafeMediaImportManager.inspectImageBounds(context, outFile.absolutePath)
                                        val changedCrop = safeLeft > 0.01f || safeTop > 0.01f || safeRight < 0.99f || safeBottom < 0.99f || rotationDeg % 360 != 0 || flipH || flipV || resolutionMode != -1 || outputFormatChoice != "AUTO"
                                        val finalAspectLabel = if (resolutionMode == -2) "${rw}x${rh}" else aspectChoice.label
                                        UniversalImageDisplayStore.save(
                                            context,
                                            outFile.absolutePath,
                                            UniversalImageDisplayMeta(
                                                displayMode = displayMode,
                                                aspectLabel = finalAspectLabel,
                                                flipHorizontal = flipH,
                                                flipVertical = flipV,
                                                cornerRadiusDp = cornerRadiusDp,
                                                borderWidthDp = borderWidthDp
                                            )
                                        )
                                        onResult(
                                            GlobalCropResult(
                                                savedFile = outFile,
                                                originalFilePath = origPath.ifBlank { outFile.absolutePath },
                                                widthPx = rw,
                                                heightPx = rh,
                                                rotationDeg = rotationDeg,
                                                isEdited = changedCrop,
                                                aspectLabel = finalAspectLabel,
                                                displayMode = displayMode,
                                                flipHorizontal = flipH,
                                                flipVertical = flipV
                                            )
                                        )
                                    }.onFailure { err ->
                                        loadError = err.message ?: "Failed to save image."
                                    }
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = CropGreen, contentColor = CropOnPrimary),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(if (saving) "Saving..." else "Apply & Save", fontWeight = FontWeight.ExtraBold, fontSize = 11.sp)
                        }
                    }
                }
            }
        }
    }
}

/**
 * Full-Screen Zoomable & Pannable Image Viewer preserving aspect ratio with ContentScale.Fit.
 */
@Composable
fun GlobalFullScreenImageDialog(
    title: String,
    filePath: String,
    originalPath: String = "",
    subtitle: String = "",
    onDismiss: () -> Unit,
    onEditCrop: (() -> Unit)? = null,
    onReplace: (() -> Unit)? = null,
    onRemove: (() -> Unit)? = null
) {
    val context = LocalContext.current
    var showOriginal by remember { mutableStateOf(false) }
    val effectiveOrig = remember(filePath, originalPath) {
        originalPath.takeIf { it.isNotBlank() && File(it).exists() }
            ?: SafeMediaImportManager.resolveOriginalPath(context, filePath)
    }
    val activePath = if (showOriginal && effectiveOrig.isNotBlank() && File(effectiveOrig).exists()) effectiveOrig else filePath
    var bmp by remember(activePath) { mutableStateOf<Bitmap?>(null) }
    var zoom by remember { mutableFloatStateOf(1f) }
    var panX by remember { mutableFloatStateOf(0f) }
    var panY by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(activePath) {
        bmp = SafeMediaImportManager.decodeBitmapSafely(context, activePath, maxDimPx = 2400).getOrNull()
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = CropBg,
            modifier = Modifier.fillMaxSize()
        ) {
            Column(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(title.ifBlank { "Full Image View" }, color = CropCream, fontWeight = FontWeight.Bold, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (subtitle.isNotBlank()) {
                            Text(subtitle, color = CropMint, fontSize = 11.sp)
                        }
                    }
                    if (originalPath.isNotBlank() && originalPath != filePath) {
                        FilterChip(
                            selected = showOriginal,
                            onClick = { showOriginal = !showOriginal },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = CropGreen.copy(alpha = 0.22f),
                                selectedLabelColor = CropMint
                            ),
                            label = { Text(if (showOriginal) "Original" else "Edited", fontSize = 11.sp) }
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = CropCream)
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.Black)
                        .pointerInput(zoom) {
                            detectDragGestures { change, drag ->
                                change.consume()
                                if (zoom > 1.02f) {
                                    panX += drag.x
                                    panY += drag.y
                                }
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    val loaded = bmp
                    if (loaded != null) {
                        Image(
                            bitmap = loaded.asImageBitmap(),
                            contentDescription = title,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    scaleX = zoom
                                    scaleY = zoom
                                    translationX = panX
                                    translationY = panY
                                }
                        )
                    } else {
                        CircularProgressIndicator(color = CropGreen)
                    }
                }

                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Zoom ${"%.1f".format(Locale.US, zoom)}x", color = CropMuted, fontSize = 11.sp)
                    Slider(
                        value = zoom,
                        onValueChange = {
                            zoom = it
                            if (it <= 1.02f) { panX = 0f; panY = 0f }
                        },
                        valueRange = 1f..4f,
                        colors = SliderDefaults.colors(thumbColor = CropGreen, activeTrackColor = CropGreen),
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = { zoom = 1f; panX = 0f; panY = 0f }) {
                        Text("Fit", color = CropMint, fontSize = 11.sp)
                    }
                }

                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    onEditCrop?.let { editFn ->
                        Button(
                            onClick = { onDismiss(); editFn() },
                            colors = ButtonDefaults.buttonColors(containerColor = CropGreen, contentColor = CropOnPrimary)
                        ) {
                            Icon(Icons.Default.Crop, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Edit Crop", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                    }
                    onReplace?.let { repFn ->
                        OutlinedButton(onClick = { onDismiss(); repFn() }) {
                            Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp), tint = CropCream)
                            Spacer(Modifier.width(4.dp))
                            Text("Replace", color = CropCream, fontSize = 12.sp)
                        }
                    }
                    onRemove?.let { remFn ->
                        OutlinedButton(onClick = { onDismiss(); remFn() }) {
                            Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(16.dp), tint = CropError)
                            Spacer(Modifier.width(4.dp))
                            Text("Remove", color = CropError, fontSize = 12.sp)
                        }
                    }
                }
            }
        }
    }
}

/**
 * Reusable Global Inline Image Card:
 * Displays full-width Fit/Contain image directly inside a rounded dark card (never truncated or cropped),
 * along with Item Name, Category, Qty/Size, Planned Price, Note, and direct actions below the image.
 */
@Composable
fun GlobalInlineImageCard(
    imagePath: String,
    originalPath: String = "",
    itemName: String = "",
    categoryLabel: String = "",
    qtyOrSize: String = "",
    plannedPrice: String = "",
    note: String = "",
    resolutionLabel: String = "",
    isEdited: Boolean = false,
    onViewFull: () -> Unit,
    onEditCrop: (() -> Unit)? = null,
    onReplace: (() -> Unit)? = null,
    onRemove: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    extraContent: (@Composable ColumnScope.() -> Unit)? = null
) {
    val context = LocalContext.current
    var bmp by remember(imagePath) { mutableStateOf<Bitmap?>(null) }
    var loadFailed by remember(imagePath) { mutableStateOf(false) }

    LaunchedEffect(imagePath) {
        loadFailed = false
        val res = SafeMediaImportManager.decodeBitmapSafely(context, imagePath, maxDimPx = 1440)
        res.onSuccess { bmp = it }
            .onFailure { loadFailed = true }
    }

    Surface(
        color = CropCard,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, CropGreen.copy(alpha = 0.45f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    categoryLabel.ifBlank { "Image Attachment" },
                    color = CropMint,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Surface(
                    color = if (isEdited) YtTheme.colors.primaryContainer else YtTheme.colors.surfaceElevated,
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        text = buildString {
                            append(if (isEdited) "Edited" else "Original")
                            if (resolutionLabel.isNotBlank()) append(" · $resolutionLabel")
                        },
                        color = if (isEdited) CropMint else CropCream,
                        fontSize = 10.sp,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }

            // Complete Image Preview honoring UniversalImageDisplayStore
            val displayMeta = remember(imagePath) { UniversalImageDisplayStore.load(context, imagePath) }
            val cardContentScale = when (displayMeta.displayMode) {
                ImageDisplayMode.FILL, ImageDisplayMode.CROP -> ContentScale.Crop
                ImageDisplayMode.STRETCH -> ContentScale.FillBounds
                ImageDisplayMode.ORIGINAL -> ContentScale.None
                else -> ContentScale.Fit
            }
            val loaded = bmp
            val imgRatio = if (loaded != null && loaded.height > 0) {
                (loaded.width.toFloat() / loaded.height.toFloat()).coerceIn(0.6f, 2.2f)
            } else 4f / 3f

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 160.dp, max = 280.dp)
                    .aspectRatio(imgRatio, matchHeightConstraintsFirst = false)
                    .clip(RoundedCornerShape(displayMeta.cornerRadiusDp.dp))
                    .then(
                        if (displayMeta.borderWidthDp > 0) {
                            Modifier.background(Color.Black).clickable { onViewFull() }
                        } else {
                            Modifier.background(Color.Black).clickable { onViewFull() }
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                when {
                    loaded != null -> Image(
                        bitmap = loaded.asImageBitmap(),
                        contentDescription = itemName.ifBlank { categoryLabel },
                        contentScale = cardContentScale,
                        modifier = Modifier.fillMaxSize().graphicsLayer {
                            scaleX = if (displayMeta.flipHorizontal) -1f else 1f
                            scaleY = if (displayMeta.flipVertical) -1f else 1f
                        }
                    )
                    loadFailed -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Default.BrokenImage, contentDescription = null, tint = CropError, modifier = Modifier.size(32.dp))
                        Text("Image unavailable", color = CropError, fontSize = 11.sp)
                    }
                    else -> CircularProgressIndicator(color = CropGreen, modifier = Modifier.size(26.dp))
                }
            }

            if (itemName.isNotBlank() || qtyOrSize.isNotBlank() || plannedPrice.isNotBlank() || note.isNotBlank()) {
                Surface(color = YtTheme.colors.surfaceElevated, shape = RoundedCornerShape(8.dp), border = BorderStroke(1.dp, CropBorder)) {
                    Column(Modifier.fillMaxWidth().padding(8.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        if (itemName.isNotBlank()) {
                            Text("Item / ስም: $itemName", color = CropCream, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                        if (qtyOrSize.isNotBlank() || plannedPrice.isNotBlank()) {
                            Text(
                                listOfNotNull(
                                    qtyOrSize.takeIf { it.isNotBlank() }?.let { "Qty/Size: $it" },
                                    plannedPrice.takeIf { it.isNotBlank() }?.let { "Price/ዋጋ: $it" }
                                ).joinToString("  ·  "),
                                color = CropMint,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        if (note.isNotBlank()) {
                            Text("Note: $note", color = CropMuted, fontSize = 11.sp)
                        }
                    }
                }
            }

            if (extraContent != null) {
                extraContent()
            }

            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                OutlinedButton(
                    onClick = onViewFull,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Icon(Icons.Default.ZoomIn, contentDescription = null, tint = CropGreen, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("View Full", color = CropCream, fontSize = 11.sp)
                }
                if (onEditCrop != null) {
                    OutlinedButton(
                        onClick = onEditCrop,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Icon(Icons.Default.Crop, contentDescription = null, tint = CropGreen, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Edit / Crop", color = CropCream, fontSize = 11.sp)
                    }
                }
                if (onReplace != null) {
                    OutlinedButton(
                        onClick = onReplace,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Icon(Icons.Default.PhotoLibrary, contentDescription = null, tint = CropGreen, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Replace", color = CropCream, fontSize = 11.sp)
                    }
                }
                if (onRemove != null) {
                    OutlinedButton(
                        onClick = onRemove,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Icon(Icons.Default.Delete, contentDescription = null, tint = CropError, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Remove", color = CropError, fontSize = 11.sp)
                    }
                }
            }
        }
    }
}

/**
 * Reusable Single-Slot Image Attachment Card & Picker for Forms (DrawPlan, Estimate, Customer Info, PDF Designer).
 * Supports Direct Gallery/File Manager Import, Camera Capture, Optional Free Crop, Full Inline Fit Display, Replace & Remove.
 */
@Composable
fun GlobalSingleImageAttachmentBox(
    label: String,
    imagePath: String,
    originalPath: String = "",
    subDir: String = "global_images",
    prefix: String = "img",
    itemName: String = "",
    qtyOrSize: String = "",
    plannedPrice: String = "",
    note: String = "",
    onImageChanged: (newPath: String, origPath: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var cropUri by remember { mutableStateOf<Uri?>(null) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }
    var showFullScreen by remember { mutableStateOf(false) }

    val pickerLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            cropUri = uri
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val uri = pendingCameraUri
        if (ok && uri != null) cropUri = uri
        pendingCameraUri = null
    }

    val activeCrop = cropUri
    if (activeCrop != null) {
        ImageCropEditorDialog(
            title = label,
            sourceUri = activeCrop,
            existingOriginalPath = originalPath.takeIf { it.isNotBlank() },
            subDir = subDir,
            prefix = prefix,
            onDismiss = { cropUri = null },
            onResult = { res ->
                if (imagePath.isNotBlank() && imagePath != res.savedFile.absolutePath && imagePath != res.originalFilePath) {
                    SafeMediaImportManager.deleteManagedFileIfOwned(context, imagePath)
                }
                onImageChanged(res.savedFile.absolutePath, res.originalFilePath)
                cropUri = null
            }
        )
    }

    if (showFullScreen && imagePath.isNotBlank()) {
        GlobalFullScreenImageDialog(
            title = label,
            filePath = imagePath,
            originalPath = originalPath,
            onDismiss = { showFullScreen = false },
            onEditCrop = { cropUri = SafeMediaImportManager.toReadableUri(originalPath.ifBlank { imagePath }) },
            onReplace = { pickerLauncher.launch(arrayOf("image/*")) },
            onRemove = {
                SafeMediaImportManager.deleteManagedFileIfOwned(context, imagePath)
                SafeMediaImportManager.deleteManagedFileIfOwned(context, originalPath)
                onImageChanged("", "")
            }
        )
    }

    if (imagePath.isNotBlank()) {
        GlobalInlineImageCard(
            imagePath = imagePath,
            originalPath = originalPath,
            itemName = itemName,
            categoryLabel = label,
            qtyOrSize = qtyOrSize,
            plannedPrice = plannedPrice,
            note = note,
            isEdited = originalPath.isNotBlank() && originalPath != imagePath,
            onViewFull = { showFullScreen = true },
            onEditCrop = { cropUri = SafeMediaImportManager.toReadableUri(originalPath.ifBlank { imagePath }) },
            onReplace = { pickerLauncher.launch(arrayOf("image/*")) },
            onRemove = {
                SafeMediaImportManager.deleteManagedFileIfOwned(context, imagePath)
                SafeMediaImportManager.deleteManagedFileIfOwned(context, originalPath)
                onImageChanged("", "")
            },
            modifier = modifier
        )
    } else {
        Surface(
            color = CropCard,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, CropBorder),
            modifier = modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(label, color = CropMint, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { pickerLauncher.launch(arrayOf("image/*")) },
                        colors = ButtonDefaults.buttonColors(containerColor = CropGreen, contentColor = CropOnPrimary),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Upload Image", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = {
                            val dir = SafeMediaImportManager.mediaRootDir(context, "camera_tmp")
                            val photoFile = File(dir, "cam_${System.currentTimeMillis()}.jpg")
                            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", photoFile)
                            pendingCameraUri = uri
                            cameraLauncher.launch(uri)
                        },
                        border = BorderStroke(1.dp, CropGreen.copy(alpha = 0.7f)),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.CameraAlt, contentDescription = null, tint = CropGreen, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Camera", color = CropMint, fontSize = 11.sp)
                    }
                }
            }
        }
    }
}

/**
 * Complete Property Photo Manager supporting all 10 Category Presets, multi-image upload,
 * Free Crop & Resolution Editor, Optional Direct Insert (no crop forced), Full Inline Fit Card
 * with Item Name, Category, Qty/Size, Planned Price, Note, plus Reorder, Replace, Edit, Delete & Full-Screen.
 */
@Composable
fun PropertyPhotoManagerSection(
    photos: List<PropertyPhotoAttachment>,
    onChangePhotos: (List<PropertyPhotoAttachment>) -> Unit,
    isAmharic: Boolean,
    defaultCategory: PropertyCropCategoryPreset = PropertyCropCategoryPreset.PROPERTY_PHOTOS,
    fixedConditionSectionId: String = ""
) {
    val context = LocalContext.current
    var selectedCategory by remember { mutableStateOf(defaultCategory) }
    var filterCategoryId by remember { mutableStateOf<String?>("ALL") }
    val pendingQueue = remember { mutableStateListOf<Uri>() }
    var editingExistingPhoto by remember { mutableStateOf<PropertyPhotoAttachment?>(null) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }
    var previewPhoto by remember { mutableStateOf<PropertyPhotoAttachment?>(null) }

    val galleryMultiPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.GetMultipleContents()
    ) { uris ->
        if (uris.isNotEmpty()) {
            pendingQueue.addAll(uris)
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { ok ->
        val uri = pendingCameraUri
        if (ok && uri != null) {
            pendingQueue.add(uri)
        }
        pendingCameraUri = null
    }

    val activeCropUri = pendingQueue.firstOrNull()
    if (activeCropUri != null) {
        val targetEdit = editingExistingPhoto
        ImageCropEditorDialog(
            title = if (isAmharic) selectedCategory.labelAm else selectedCategory.labelEn,
            sourceUri = activeCropUri,
            existingOriginalPath = targetEdit?.originalPath?.takeIf { it.isNotBlank() },
            subDir = "property_photos",
            prefix = selectedCategory.id,
            initialAspectRatio = selectedCategory.defaultAspectRatio,
            onDismiss = {
                if (pendingQueue.isNotEmpty()) pendingQueue.removeAt(0)
                editingExistingPhoto = null
            },
            onResult = { res ->
                val updated = PropertyPhotoAttachment(
                    id = targetEdit?.id ?: UUID.randomUUID().toString(),
                    filePath = res.savedFile.absolutePath,
                    originalPath = res.originalFilePath,
                    categoryId = selectedCategory.id,
                    conditionSectionId = targetEdit?.conditionSectionId ?: fixedConditionSectionId,
                    itemName = targetEdit?.itemName ?: "",
                    qtyOrSize = targetEdit?.qtyOrSize ?: "",
                    plannedPrice = targetEdit?.plannedPrice ?: "",
                    note = targetEdit?.note ?: "",
                    caption = targetEdit?.caption ?: selectedCategory.labelEn,
                    widthPx = res.widthPx,
                    heightPx = res.heightPx,
                    rotationDeg = res.rotationDeg,
                    isEdited = res.isEdited,
                    aspectRatioLabel = res.aspectLabel,
                    createdAt = targetEdit?.createdAt ?: System.currentTimeMillis()
                )
                if (targetEdit != null) {
                    if (targetEdit.filePath != updated.filePath && targetEdit.filePath != updated.originalPath) {
                        SafeMediaImportManager.deleteManagedFileIfOwned(context, targetEdit.filePath)
                    }
                    onChangePhotos(photos.map { if (it.id == targetEdit.id) updated else it })
                    editingExistingPhoto = null
                } else {
                    onChangePhotos(photos + updated)
                }
                if (pendingQueue.isNotEmpty()) pendingQueue.removeAt(0)
            }
        )
    }

    previewPhoto?.let { item ->
        val cat = PropertyCropCategoryPreset.fromId(item.categoryId)
        GlobalFullScreenImageDialog(
            title = item.itemName.ifBlank { item.caption.ifBlank { if (isAmharic) cat.labelAm else cat.labelEn } },
            filePath = item.filePath,
            originalPath = item.originalPath,
            subtitle = "${if (isAmharic) cat.labelAm else cat.labelEn} · ${item.widthPx}×${item.heightPx}px",
            onDismiss = { previewPhoto = null },
            onEditCrop = {
                selectedCategory = cat
                editingExistingPhoto = item
                pendingQueue.add(SafeMediaImportManager.toReadableUri(item.effectiveOriginalPath()))
            },
            onReplace = {
                selectedCategory = cat
                editingExistingPhoto = item
                galleryMultiPicker.launch("image/*")
            },
            onRemove = {
                SafeMediaImportManager.deleteManagedFileIfOwned(context, item.filePath)
                SafeMediaImportManager.deleteManagedFileIfOwned(context, item.originalPath)
                onChangePhotos(photos.filterNot { it.id == item.id })
            }
        )
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            if (isAmharic) "የፎቶ ምድብ ይምረጡ (10 Presets)" else "Select Photo Category (10 Presets)",
            color = CropMint, fontSize = 12.sp, fontWeight = FontWeight.Bold
        )
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            PropertyCropCategoryPreset.values().forEach { cat ->
                val count = photos.count { it.categoryId == cat.id }
                FilterChip(
                    selected = selectedCategory == cat,
                    onClick = { selectedCategory = cat },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = CropGreen.copy(alpha = 0.22f),
                        selectedLabelColor = CropMint
                    ),
                    label = {
                        Text(
                            "${if (isAmharic) cat.labelAm else cat.labelEn} ($count)",
                            fontSize = 11.sp
                        )
                    }
                )
            }
        }

        // Upload + Camera Buttons (supports Add & Add More Images)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = {
                    editingExistingPhoto = null
                    galleryMultiPicker.launch("image/*")
                },
                colors = ButtonDefaults.buttonColors(containerColor = CropGreen, contentColor = CropOnPrimary),
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Default.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    if (photos.isEmpty()) (if (isAmharic) "ምስል አስገባ" else "Add Image")
                    else (if (isAmharic) "ተጨማሪ ምስል (+)" else "Add More Images"),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            OutlinedButton(
                onClick = {
                    editingExistingPhoto = null
                    val dir = SafeMediaImportManager.mediaRootDir(context, "camera_tmp")
                    val photoFile = File(dir, "cam_${System.currentTimeMillis()}.jpg")
                    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", photoFile)
                    pendingCameraUri = uri
                    cameraLauncher.launch(uri)
                },
                border = BorderStroke(1.dp, CropGreen.copy(alpha = 0.7f)),
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Default.CameraAlt, contentDescription = null, tint = CropGreen, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (isAmharic) "ካሜራ ክፈት" else "Capture Photo", color = CropMint, fontSize = 12.sp)
            }
        }

        // Filter row
        if (photos.isNotEmpty()) {
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilterChip(
                    selected = filterCategoryId == "ALL",
                    onClick = { filterCategoryId = "ALL" },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = CropGreen.copy(alpha = 0.22f),
                        selectedLabelColor = CropMint
                    ),
                    label = { Text(if (isAmharic) "ሁሉም (${photos.size})" else "All (${photos.size})", fontSize = 11.sp) }
                )
                PropertyCropCategoryPreset.values().filter { cat -> photos.any { it.categoryId == cat.id } }.forEach { cat ->
                    FilterChip(
                        selected = filterCategoryId == cat.id,
                        onClick = { filterCategoryId = cat.id },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = CropGreen.copy(alpha = 0.22f),
                            selectedLabelColor = CropMint
                        ),
                        label = { Text(if (isAmharic) cat.labelAm else cat.labelEn, fontSize = 11.sp) }
                    )
                }
            }
        }

        val visiblePhotos = if (filterCategoryId == "ALL" || filterCategoryId == null) {
            photos
        } else {
            photos.filter { it.categoryId == filterCategoryId }
        }

        val photoSectionKey = "servey_property_photos_${fixedConditionSectionId.ifBlank { defaultCategory.id }}"
        val photoDisplayConfig by rememberSectionDisplayConfig(photoSectionKey, defaultViewMode = GlobalViewMode.DETAILED_LIST)
        var photoMultiSelect by remember { mutableStateOf(false) }
        var photoSelectedIds by remember { mutableStateOf<Set<String>>(emptySet()) }

        val photoDisplayItems = remember(visiblePhotos, isAmharic) {
            visiblePhotos.map { photo ->
                val cat = PropertyCropCategoryPreset.fromId(photo.categoryId)
                val catLabel = if (isAmharic) cat.labelAm else cat.labelEn
                GlobalDisplayItem(
                    data = photo,
                    id = photo.id,
                    title = photo.itemName.ifBlank { photo.caption.ifBlank { catLabel } },
                    subtitle = listOfNotNull(
                        photo.qtyOrSize.takeIf { it.isNotBlank() }?.let { "Qty: $it" },
                        photo.plannedPrice.takeIf { it.isNotBlank() }?.let { "Price: $it" },
                        photo.note.takeIf { it.isNotBlank() }
                    ).joinToString(" · ").ifBlank { catLabel },
                    typeLabel = catLabel,
                    sizeLabel = if (photo.widthPx > 0 && photo.heightPx > 0) "${photo.widthPx}×${photo.heightPx}px" else "",
                    sizeSortValue = (photo.widthPx.toLong() * photo.heightPx.toLong()).toDouble(),
                    dateLabel = formatShortEpochDate(photo.createdAt),
                    dateSortEpochMs = photo.createdAt,
                    imagePath = photo.filePath
                )
            }
        }
        val photoDisplayResult = remember(photoDisplayItems, photoDisplayConfig) {
            applyDisplayFilterAndSort(photoDisplayItems, photoDisplayConfig)
        }

        GlobalSectionToolbar(
            sectionKey = photoSectionKey,
            sectionTitle = if (isAmharic) "የንብረት ምስሎች" else "Property Photos",
            config = photoDisplayConfig,
            visibleCount = photoDisplayResult.visibleItems.size,
            hiddenCount = photoDisplayResult.hiddenCount,
            multiSelectActive = photoMultiSelect,
            selectedCount = photoSelectedIds.size,
            onToggleMultiSelect = {
                photoMultiSelect = !photoMultiSelect
                if (!photoMultiSelect) photoSelectedIds = emptySet()
            },
            onSelectAll = { photoSelectedIds = photoDisplayResult.visibleItems.map { it.id }.toSet() },
            onClearSelection = { photoSelectedIds = emptySet() },
            onBulkHideOrUnhide = { hide ->
                GlobalDisplayStore.setItemsHidden(context, photoSectionKey, photoSelectedIds, hide)
                photoSelectedIds = emptySet()
            },
            onBulkDelete = {
                val victims = photos.filter { photoSelectedIds.contains(it.id) }
                victims.forEach {
                    SafeMediaImportManager.deleteManagedFileIfOwned(context, it.filePath)
                    SafeMediaImportManager.deleteManagedFileIfOwned(context, it.originalPath)
                }
                onChangePhotos(photos.filterNot { photoSelectedIds.contains(it.id) })
                photoSelectedIds = emptySet()
                photoMultiSelect = false
            }
        )

        if (photoDisplayResult.visibleItems.isEmpty()) {
            GlobalCollectionContainer(
                result = photoDisplayResult,
                config = photoDisplayConfig,
                scrollable = false,
                emptyTitle = if (isAmharic) "ምንም የተጨመረ ምስል የለም" else "No images visible",
                emptySubtitle = if (isAmharic) "ከላይ ያለውን አዝራር ተጭነው ምስል ይምረጡ" else "Tap Add Image above or adjust filters/hidden toggle.",
                onShowHiddenClick = { GlobalDisplayStore.setShowHiddenFiles(context, photoSectionKey, true) }
            )
        } else if (photoDisplayConfig.viewMode == GlobalViewMode.DETAILED_LIST) {
            photoDisplayResult.visibleItems.forEach { displayItem ->
                val photo = displayItem.data
                val cat = PropertyCropCategoryPreset.fromId(photo.categoryId)
                key(photo.id) {
                    GlobalInlineImageCard(
                        imagePath = photo.filePath,
                        originalPath = photo.originalPath,
                        itemName = photo.itemName,
                        categoryLabel = if (isAmharic) cat.labelAm else cat.labelEn,
                        qtyOrSize = photo.qtyOrSize,
                        plannedPrice = photo.plannedPrice,
                        note = photo.note,
                        resolutionLabel = if (photo.widthPx > 0 && photo.heightPx > 0) "${photo.widthPx}×${photo.heightPx}px" else "",
                        isEdited = photo.isEdited || (photo.originalPath.isNotBlank() && photo.originalPath != photo.filePath),
                        onViewFull = { previewPhoto = photo },
                        onEditCrop = {
                            selectedCategory = cat
                            editingExistingPhoto = photo
                            pendingQueue.add(SafeMediaImportManager.toReadableUri(photo.effectiveOriginalPath()))
                        },
                        onReplace = {
                            selectedCategory = cat
                            editingExistingPhoto = photo
                            galleryMultiPicker.launch("image/*")
                        },
                        onRemove = {
                            SafeMediaImportManager.deleteManagedFileIfOwned(context, photo.filePath)
                            SafeMediaImportManager.deleteManagedFileIfOwned(context, photo.originalPath)
                            onChangePhotos(photos.filterNot { it.id == photo.id })
                        }
                    ) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                            if (photoMultiSelect) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Checkbox(
                                        checked = photoSelectedIds.contains(photo.id),
                                        onCheckedChange = {
                                            photoSelectedIds = if (photoSelectedIds.contains(photo.id)) photoSelectedIds - photo.id else photoSelectedIds + photo.id
                                        },
                                        colors = CheckboxDefaults.colors(checkedColor = ViewTealBright)
                                    )
                                    Text("Select", color = CropMint, fontSize = 11.sp)
                                }
                            } else {
                                Spacer(Modifier.width(1.dp))
                            }
                            TextButton(
                                onClick = { GlobalDisplayStore.toggleItemHidden(context, photoSectionKey, photo.id) }
                            ) {
                                Icon(
                                    if (displayItem.isHiddenFlagged) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                    contentDescription = null,
                                    tint = ViewTealBright,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(if (displayItem.isHiddenFlagged) "Unhide" else "Hide", color = ViewTealBright, fontSize = 11.sp)
                            }
                        }
                        // Inline Editable Card Fields: Item Name, Category, Qty/Size, Planned Price, Note
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedTextField(
                                value = photo.itemName,
                                onValueChange = { v ->
                                    onChangePhotos(photos.map { if (it.id == photo.id) it.copy(itemName = v, caption = if (v.isNotBlank()) v else it.caption) else it })
                                },
                                label = { Text(if (isAmharic) "የእቃ/ክፍል ስም (Item Name)" else "Item Name", fontSize = 10.sp) },
                                singleLine = true,
                                modifier = Modifier.weight(1.2f)
                            )
                            OutlinedTextField(
                                value = photo.qtyOrSize,
                                onValueChange = { v ->
                                    onChangePhotos(photos.map { if (it.id == photo.id) it.copy(qtyOrSize = v) else it })
                                },
                                label = { Text(if (isAmharic) "መጠን / ስፋት" else "Qty / Size", fontSize = 10.sp) },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedTextField(
                                value = photo.plannedPrice,
                                onValueChange = { v ->
                                    onChangePhotos(photos.map { if (it.id == photo.id) it.copy(plannedPrice = v) else it })
                                },
                                label = { Text(if (isAmharic) "የታቀደ ዋጋ (Price)" else "Planned Price", fontSize = 10.sp) },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = photo.note,
                                onValueChange = { v ->
                                    onChangePhotos(photos.map { if (it.id == photo.id) it.copy(note = v) else it })
                                },
                                label = { Text(if (isAmharic) "ማስታወሻ (Note)" else "Note", fontSize = 10.sp) },
                                singleLine = true,
                                modifier = Modifier.weight(1.3f)
                            )
                        }
                        // Order & quick category move
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "Category: ${if (isAmharic) cat.labelAm else cat.labelEn}",
                                color = CropMuted,
                                fontSize = 10.sp
                            )
                            Row {
                                IconButton(
                                    onClick = {
                                        val idx = photos.indexOfFirst { it.id == photo.id }
                                        if (idx > 0) {
                                            val mut = photos.toMutableList()
                                            val prev = mut[idx - 1]
                                            mut[idx - 1] = mut[idx]
                                            mut[idx] = prev
                                            onChangePhotos(mut)
                                        }
                                    },
                                    modifier = Modifier.size(28.dp)
                                ) { Icon(Icons.Default.ArrowUpward, contentDescription = "Move Up", tint = CropMuted, modifier = Modifier.size(15.dp)) }
                                IconButton(
                                    onClick = {
                                        val idx = photos.indexOfFirst { it.id == photo.id }
                                        if (idx >= 0 && idx < photos.lastIndex) {
                                            val mut = photos.toMutableList()
                                            val nxt = mut[idx + 1]
                                            mut[idx + 1] = mut[idx]
                                            mut[idx] = nxt
                                            onChangePhotos(mut)
                                        }
                                    },
                                    modifier = Modifier.size(28.dp)
                                ) { Icon(Icons.Default.ArrowDownward, contentDescription = "Move Down", tint = CropMuted, modifier = Modifier.size(15.dp)) }
                            }
                        }
                    }
                }
            }
        } else {
            GlobalCollectionContainer(
                result = photoDisplayResult,
                config = photoDisplayConfig,
                scrollable = false,
                multiSelectActive = photoMultiSelect,
                selectedIds = photoSelectedIds,
                onToggleSelect = { item ->
                    photoSelectedIds = if (photoSelectedIds.contains(item.id)) photoSelectedIds - item.id else photoSelectedIds + item.id
                },
                onItemClick = { item -> previewPhoto = item.data },
                onImageClick = { item -> previewPhoto = item.data },
                onEdit = { item ->
                    val photo = item.data
                    selectedCategory = PropertyCropCategoryPreset.fromId(photo.categoryId)
                    editingExistingPhoto = photo
                    pendingQueue.add(SafeMediaImportManager.toReadableUri(photo.effectiveOriginalPath()))
                },
                onDelete = { item ->
                    val photo = item.data
                    SafeMediaImportManager.deleteManagedFileIfOwned(context, photo.filePath)
                    SafeMediaImportManager.deleteManagedFileIfOwned(context, photo.originalPath)
                    onChangePhotos(photos.filterNot { it.id == photo.id })
                },
                onToggleHidden = { item ->
                    GlobalDisplayStore.toggleItemHidden(context, photoSectionKey, item.id)
                },
                onShowHiddenClick = {
                    GlobalDisplayStore.setShowHiddenFiles(context, photoSectionKey, true)
                }
            )
        }
    }
}

/**
 * Thumbnail & Full-Screen Zoom Viewer bound to Purchase / Shopping Items.
 */
@Composable
fun PurchaseItemThumbnailBox(
    itemId: Long,
    itemName: String,
    mediaUri: String?,
    sizeDp: Int = 52,
    qtyLabel: String = "",
    noteLabel: String = "",
    onEditCropImage: (() -> Unit)? = null,
    onReplaceImage: (() -> Unit)? = null,
    onRemoveImage: (() -> Unit)? = null
) {
    val raw = mediaUri?.trim().orEmpty()
    if (raw.isEmpty()) return

    val context = LocalContext.current
    var thumbBmp by remember(itemId, raw) { mutableStateOf<Bitmap?>(null) }
    var missing by remember(itemId, raw) { mutableStateOf(false) }
    var showZoom by remember { mutableStateOf(false) }

    LaunchedEffect(itemId, raw) {
        missing = false
        val res = SafeMediaImportManager.decodeBitmapSafely(context, raw, maxDimPx = 420)
        res.onSuccess { thumbBmp = it }
            .onFailure { missing = true }
    }

    val loaded = thumbBmp
    Surface(
        color = YtTheme.colors.surfaceElevated,
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, CropGreen.copy(alpha = 0.55f)),
        modifier = Modifier
            .size(sizeDp.dp)
            .clickable { showZoom = true }
    ) {
        when {
            loaded != null -> Image(
                bitmap = loaded.asImageBitmap(),
                contentDescription = itemName,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize().background(Color.Black)
            )
            missing -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Icon(Icons.Default.BrokenImage, contentDescription = "Missing image", tint = CropError, modifier = Modifier.size(20.dp))
            }
            else -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(strokeWidth = 2.dp, color = CropGreen, modifier = Modifier.size(18.dp))
            }
        }
    }

    if (showZoom) {
        GlobalFullScreenImageDialog(
            title = itemName,
            filePath = raw,
            subtitle = listOfNotNull(
                qtyLabel.takeIf { it.isNotBlank() }?.let { "Qty/Price: $it" },
                noteLabel.takeIf { it.isNotBlank() }?.let { "Note: $it" }
            ).joinToString(" · "),
            onDismiss = { showZoom = false },
            onEditCrop = onEditCropImage ?: onReplaceImage,
            onReplace = onReplaceImage,
            onRemove = onRemoveImage
        )
    }
}
