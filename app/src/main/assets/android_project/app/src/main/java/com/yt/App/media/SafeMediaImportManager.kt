package com.yt.App.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.os.StatFs
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

enum class ManagedMediaKind { IMAGE, VIDEO }

data class InspectedMediaMeta(
    val displayName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val extension: String
)

/**
 * Crash-safe media validation, ContentResolver streaming, EXIF-aware OOM-guarded bitmap loading,
 * square/custom bitmap crop persistence, and managed app-private storage cleanup.
 */
object SafeMediaImportManager {

    const val MAX_IMAGE_BYTES = 25L * 1024L * 1024L      // 25 MB source ceiling
    const val MAX_VIDEO_BYTES = 350L * 1024L * 1024L     // 350 MB source ceiling
    private const val MIN_FREE_BUFFER_BYTES = 20L * 1024L * 1024L

    private val allowedImageExts = setOf("jpg", "jpeg", "png", "webp", "heic", "heif")
    private val allowedVideoExts = setOf("mp4", "mov", "m4v", "mkv", "webm", "3gp")

    fun validateImageCandidate(
        mimeType: String?,
        fileName: String?,
        sizeBytes: Long,
        maxBytes: Long = MAX_IMAGE_BYTES
    ): Result<String> {
        val cleanMime = mimeType?.trim()?.lowercase().orEmpty()
        val ext = fileName.orEmpty().substringAfterLast('.', "").trim().lowercase()
        val mimeOk = cleanMime.startsWith("image/")
        val extOk = ext in allowedImageExts
        if (!mimeOk && !extOk) {
            return Result.failure(IllegalArgumentException("Unsupported image format. Please choose JPG, PNG, or WEBP."))
        }
        if (sizeBytes == 0L) {
            return Result.failure(IllegalArgumentException("Selected image file is empty (0 bytes)."))
        }
        if (sizeBytes > maxBytes) {
            val mb = maxBytes / (1024 * 1024)
            return Result.failure(IllegalArgumentException("Image exceeds maximum allowed size (${mb}MB)."))
        }
        val finalExt = when {
            ext in allowedImageExts -> ext
            cleanMime.contains("png") -> "png"
            cleanMime.contains("webp") -> "webp"
            else -> "jpg"
        }
        return Result.success(finalExt)
    }

    fun validateVideoCandidate(
        mimeType: String?,
        fileName: String?,
        sizeBytes: Long,
        maxBytes: Long = MAX_VIDEO_BYTES
    ): Result<String> {
        val cleanMime = mimeType?.trim()?.lowercase().orEmpty()
        val ext = fileName.orEmpty().substringAfterLast('.', "").trim().lowercase()
        val mimeOk = cleanMime.startsWith("video/")
        val extOk = ext in allowedVideoExts
        if (!mimeOk && !extOk) {
            return Result.failure(IllegalArgumentException("Unsupported video format. Please choose MP4, MOV, MKV, or WEBM."))
        }
        if (sizeBytes == 0L) {
            return Result.failure(IllegalArgumentException("Selected video file is empty (0 bytes)."))
        }
        if (sizeBytes > maxBytes) {
            val mb = maxBytes / (1024 * 1024)
            return Result.failure(IllegalArgumentException("Video exceeds maximum allowed size (${mb}MB)."))
        }
        val finalExt = when {
            ext in allowedVideoExts -> ext
            cleanMime.contains("webm") -> "webm"
            cleanMime.contains("matroska") -> "mkv"
            cleanMime.contains("quicktime") -> "mov"
            else -> "mp4"
        }
        return Result.success(finalExt)
    }

    fun mediaRootDir(context: Context, subDir: String): File {
        val dir = File(File(context.filesDir, "yt_media"), subDir)
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    fun hasEnoughStorage(dir: File, requiredBytes: Long): Boolean {
        return try {
            if (!dir.exists()) dir.mkdirs()
            val stat = StatFs(dir.absolutePath)
            val available = stat.availableBlocksLong * stat.blockSizeLong
            available > (requiredBytes.coerceAtLeast(0L) + MIN_FREE_BUFFER_BYTES)
        } catch (_: Exception) {
            true
        }
    }

    fun inspectUri(context: Context, uri: Uri): InspectedMediaMeta {
        val cr = context.contentResolver
        val mime = runCatching { cr.getType(uri) }.getOrNull().orEmpty()
        var name = ""
        var size = -1L
        runCatching {
            cr.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    val nameIdx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = c.getColumnIndex(OpenableColumns.SIZE)
                    if (nameIdx >= 0 && !c.isNull(nameIdx)) name = c.getString(nameIdx).orEmpty()
                    if (sizeIdx >= 0 && !c.isNull(sizeIdx)) size = c.getLong(sizeIdx)
                }
            }
        }
        if (name.isBlank()) {
            name = uri.lastPathSegment?.substringAfterLast('/')?.ifBlank { "media" } ?: "media"
        }
        val ext = name.substringAfterLast('.', "").lowercase()
        return InspectedMediaMeta(name, mime, size, ext)
    }

    suspend fun importVideoSafely(
        context: Context,
        uri: Uri,
        subDir: String,
        prefix: String
    ): Result<File> = withContext(Dispatchers.IO) {
        try {
            val meta = inspectUri(context, uri)
            val ext = validateVideoCandidate(meta.mimeType, meta.displayName, meta.sizeBytes).getOrElse {
                return@withContext Result.failure(it)
            }
            val targetDir = mediaRootDir(context, subDir)
            val expectedBytes = if (meta.sizeBytes > 0L) meta.sizeBytes else 5L * 1024L * 1024L
            if (!hasEnoughStorage(targetDir, expectedBytes)) {
                return@withContext Result.failure(IllegalStateException("Insufficient free device storage to import video."))
            }
            val dest = File(targetDir, "${prefix}_${System.currentTimeMillis()}.$ext")
            var copied = 0L
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(dest).use { output ->
                    val buf = ByteArray(16384)
                    while (true) {
                        val r = input.read(buf)
                        if (r <= 0) break
                        copied += r
                        if (copied > MAX_VIDEO_BYTES) {
                            throw IllegalArgumentException("Video exceeds maximum 350MB limit.")
                        }
                        output.write(buf, 0, r)
                    }
                    output.flush()
                }
            } ?: return@withContext Result.failure(IllegalStateException("Cannot open selected video URI."))
            if (copied <= 0L || !dest.exists() || dest.length() <= 0L) {
                dest.delete()
                return@withContext Result.failure(IllegalStateException("Imported video file is empty."))
            }
            Result.success(dest)
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    suspend fun decodeBitmapSafely(
        context: Context,
        uriOrPath: String,
        maxDimPx: Int = 1280
    ): Result<Bitmap> = withContext(Dispatchers.IO) {
        try {
            val trimmed = uriOrPath.trim()
            if (trimmed.isEmpty()) {
                return@withContext Result.failure(IllegalArgumentException("Empty image reference."))
            }

            fun openStream(): InputStream? {
                return when {
                    trimmed.startsWith("content://") -> context.contentResolver.openInputStream(Uri.parse(trimmed))
                    trimmed.startsWith("file://") -> {
                        val p = Uri.parse(trimmed).path ?: return null
                        val f = File(p)
                        if (f.exists()) FileInputStream(f) else null
                    }
                    else -> {
                        val f = File(trimmed)
                        if (f.exists()) FileInputStream(f) else context.contentResolver.openInputStream(Uri.parse(trimmed))
                    }
                }
            }

            if (trimmed.startsWith("content://")) {
                val meta = inspectUri(context, Uri.parse(trimmed))
                validateImageCandidate(meta.mimeType, meta.displayName, meta.sizeBytes).getOrElse {
                    return@withContext Result.failure(it)
                }
            }

            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            openStream()?.use { BitmapFactory.decodeStream(it, null, boundsOpts) }
                ?: return@withContext Result.failure(IllegalStateException("Unable to read selected image."))

            if (boundsOpts.outWidth <= 0 || boundsOpts.outHeight <= 0) {
                return@withContext Result.failure(IllegalArgumentException("Corrupted or unsupported image file."))
            }

            var inSample = 1
            while ((boundsOpts.outWidth / inSample) > maxDimPx || (boundsOpts.outHeight / inSample) > maxDimPx) {
                inSample *= 2
            }

            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = inSample
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val rawBmp = openStream()?.use { BitmapFactory.decodeStream(it, null, decodeOpts) }
                ?: return@withContext Result.failure(IllegalStateException("Failed to decode image pixels."))

            val rotationDeg = runCatching {
                openStream()?.use { exifStream ->
                    val exif = ExifInterface(exifStream)
                    when (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                        ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                        ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                        ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                        else -> 0f
                    }
                } ?: 0f
            }.getOrDefault(0f)

            val finalBmp = if (rotationDeg != 0f) {
                val matrix = Matrix().apply { postRotate(rotationDeg) }
                val rotated = Bitmap.createBitmap(rawBmp, 0, 0, rawBmp.width, rawBmp.height, matrix, true)
                if (rotated !== rawBmp) rawBmp.recycle()
                rotated
            } else {
                rawBmp
            }
            Result.success(finalBmp)
        } catch (_: OutOfMemoryError) {
            Result.failure(IllegalStateException("Image resolution is too large for device memory."))
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    suspend fun saveCroppedImage(
        context: Context,
        source: Bitmap,
        normLeft: Float,
        normTop: Float,
        normRight: Float,
        normBottom: Float,
        subDir: String,
        prefix: String,
        maxOutputDimPx: Int = 1080,
        quality: Int = 88
    ): Result<File> = withContext(Dispatchers.IO) {
        try {
            val w = source.width
            val h = source.height
            if (w <= 0 || h <= 0) {
                return@withContext Result.failure(IllegalArgumentException("Invalid source bitmap dimensions."))
            }
            val l = (normLeft.coerceIn(0f, 0.95f) * w).roundToInt().coerceIn(0, w - 2)
            val t = (normTop.coerceIn(0f, 0.95f) * h).roundToInt().coerceIn(0, h - 2)
            val r = (normRight.coerceIn(0.05f, 1f) * w).roundToInt().coerceIn(l + 1, w)
            val b = (normBottom.coerceIn(0.05f, 1f) * h).roundToInt().coerceIn(t + 1, h)
            val cropW = (r - l).coerceAtLeast(1)
            val cropH = (b - t).coerceAtLeast(1)

            val cropped = Bitmap.createBitmap(source, l, t, cropW, cropH)
            val maxEdge = max(cropped.width, cropped.height)
            val outputBmp = if (maxEdge > maxOutputDimPx) {
                val scale = maxOutputDimPx.toFloat() / maxEdge.toFloat()
                val outW = max(1, (cropped.width * scale).roundToInt())
                val outH = max(1, (cropped.height * scale).roundToInt())
                Bitmap.createScaledBitmap(cropped, outW, outH, true).also {
                    if (it !== cropped) cropped.recycle()
                }
            } else {
                cropped
            }

            val dir = mediaRootDir(context, subDir)
            if (!hasEnoughStorage(dir, 2L * 1024L * 1024L)) {
                if (outputBmp !== source) outputBmp.recycle()
                return@withContext Result.failure(IllegalStateException("Not enough storage space to save cropped image."))
            }

            val outFile = File(dir, "${prefix}_${System.currentTimeMillis()}.jpg")
            FileOutputStream(outFile).use { fos ->
                outputBmp.compress(Bitmap.CompressFormat.JPEG, quality.coerceIn(60, 96), fos)
                fos.flush()
            }
            if (outputBmp !== source) outputBmp.recycle()

            if (!outFile.exists() || outFile.length() <= 0L) {
                return@withContext Result.failure(IllegalStateException("Failed to write compressed image file."))
            }
            Result.success(outFile)
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    suspend fun copyOriginalImageSafely(
        context: Context,
        uri: Uri,
        subDir: String,
        prefix: String
    ): Result<File> = withContext(Dispatchers.IO) {
        try {
            val meta = inspectUri(context, uri)
            val ext = validateImageCandidate(meta.mimeType, meta.displayName, meta.sizeBytes).getOrElse {
                return@withContext Result.failure(it)
            }
            val targetDir = mediaRootDir(context, subDir)
            val expectedBytes = if (meta.sizeBytes > 0L) meta.sizeBytes else 2L * 1024L * 1024L
            if (!hasEnoughStorage(targetDir, expectedBytes)) {
                return@withContext Result.failure(IllegalStateException("Insufficient free device storage to import image."))
            }
            val dest = File(targetDir, "${prefix}_orig_${System.currentTimeMillis()}.$ext")
            var copied = 0L
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(dest).use { output ->
                    val buf = ByteArray(16384)
                    while (true) {
                        val r = input.read(buf)
                        if (r <= 0) break
                        copied += r
                        if (copied > MAX_IMAGE_BYTES) {
                            throw IllegalArgumentException("Image exceeds maximum 25MB limit.")
                        }
                        output.write(buf, 0, r)
                    }
                    output.flush()
                }
            } ?: return@withContext Result.failure(IllegalStateException("Cannot open selected image URI."))
            if (copied <= 0L || !dest.exists() || dest.length() <= 0L) {
                dest.delete()
                return@withContext Result.failure(IllegalStateException("Imported image file is empty."))
            }
            Result.success(dest)
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    suspend fun inspectImageBounds(context: Context, uriOrPath: String): Pair<Int, Int> = withContext(Dispatchers.IO) {
        runCatching {
            val trimmed = uriOrPath.trim()
            if (trimmed.isEmpty()) return@runCatching 0 to 0
            fun openStream(): InputStream? = when {
                trimmed.startsWith("content://") -> context.contentResolver.openInputStream(Uri.parse(trimmed))
                trimmed.startsWith("file://") -> Uri.parse(trimmed).path?.let { File(it) }?.takeIf { it.exists() }?.let { FileInputStream(it) }
                else -> {
                    val f = File(trimmed)
                    if (f.exists()) FileInputStream(f) else context.contentResolver.openInputStream(Uri.parse(trimmed))
                }
            }
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            openStream()?.use { BitmapFactory.decodeStream(it, null, opts) }
            val w = opts.outWidth.coerceAtLeast(0)
            val h = opts.outHeight.coerceAtLeast(0)
            if (w <= 0 || h <= 0) return@runCatching 0 to 0
            val swap = runCatching {
                openStream()?.use { exifStream ->
                    val ori = ExifInterface(exifStream).getAttributeInt(
                        ExifInterface.TAG_ORIENTATION,
                        ExifInterface.ORIENTATION_NORMAL
                    )
                    ori == ExifInterface.ORIENTATION_ROTATE_90 || ori == ExifInterface.ORIENTATION_ROTATE_270
                } ?: false
            }.getOrDefault(false)
            if (swap) h to w else w to h
        }.getOrDefault(0 to 0)
    }

    fun normalizeFormatExt(extOrMime: String?): String {
        val raw = extOrMime?.trim()?.lowercase().orEmpty()
        return when {
            raw.contains("png") -> "png"
            raw.contains("webp") -> "webp"
            else -> "jpg"
        }
    }

    @Suppress("DEPRECATION")
    private fun compressBitmapToFile(
        bmp: Bitmap,
        outFile: File,
        ext: String,
        quality: Int
    ) {
        val q = quality.coerceIn(60, 100)
        val fmt = when (ext.lowercase()) {
            "png" -> Bitmap.CompressFormat.PNG
            "webp" -> if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
                Bitmap.CompressFormat.WEBP_LOSSY
            } else {
                Bitmap.CompressFormat.WEBP
            }
            else -> Bitmap.CompressFormat.JPEG
        }
        FileOutputStream(outFile).use { fos ->
            bmp.compress(fmt, q, fos)
            fos.flush()
        }
    }

    suspend fun saveEditedBitmap(
        context: Context,
        source: Bitmap,
        normLeft: Float,
        normTop: Float,
        normRight: Float,
        normBottom: Float,
        subDir: String,
        prefix: String,
        keepOriginalResolution: Boolean = false,
        customTargetWidth: Int? = null,
        customTargetHeight: Int? = null,
        maxOutputDimPx: Int = 1600,
        quality: Int = 92,
        rotationDeg: Int = 0,
        originalSourcePath: String? = null,
        outputFormatExt: String? = null,
        preventStretchToCustomSize: Boolean = true
    ): Result<File> = withContext(Dispatchers.IO) {
        var highResDecoded: Bitmap? = null
        try {
            val safeOrig = originalSourcePath?.takeIf { it.isNotBlank() }
            val needFullRes = safeOrig != null && (
                keepOriginalResolution ||
                    (customTargetWidth != null && customTargetWidth > source.width) ||
                    (customTargetHeight != null && customTargetHeight > source.height)
                )
            val workingSource: Bitmap = if (needFullRes) {
                val decoded = decodeBitmapSafely(context, safeOrig, maxDimPx = 4096).getOrNull()
                if (decoded != null) {
                    val normRot = ((rotationDeg % 360) + 360) % 360
                    val rotated = if (normRot != 0) {
                        val m = Matrix().apply { postRotate(normRot.toFloat()) }
                        Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, m, true).also {
                            if (it !== decoded) decoded.recycle()
                        }
                    } else decoded
                    highResDecoded = rotated
                    rotated
                } else {
                    source
                }
            } else {
                source
            }

            val w = workingSource.width
            val h = workingSource.height
            if (w <= 0 || h <= 0) {
                return@withContext Result.failure(IllegalArgumentException("Invalid source bitmap dimensions."))
            }
            val l = (normLeft.coerceIn(0f, 0.96f) * w).roundToInt().coerceIn(0, (w - 2).coerceAtLeast(0))
            val t = (normTop.coerceIn(0f, 0.96f) * h).roundToInt().coerceIn(0, (h - 2).coerceAtLeast(0))
            val r = (normRight.coerceIn(0.04f, 1f) * w).roundToInt().coerceIn(l + 1, w)
            val b = (normBottom.coerceIn(0.04f, 1f) * h).roundToInt().coerceIn(t + 1, h)
            val cropW = (r - l).coerceAtLeast(1)
            val cropH = (b - t).coerceAtLeast(1)

            val cropped = Bitmap.createBitmap(workingSource, l, t, cropW, cropH)
            val outputBmp = when {
                customTargetWidth != null && customTargetWidth > 0 && customTargetHeight != null && customTargetHeight > 0 -> {
                    val cw = customTargetWidth.coerceIn(32, 4096)
                    val ch = customTargetHeight.coerceIn(32, 4096)
                    val ratioAlignedCrop = if (preventStretchToCustomSize) {
                        val targetRatio = cw.toFloat() / ch.toFloat()
                        val cropRatio = cropped.width.toFloat() / cropped.height.toFloat().coerceAtLeast(1f)
                        if (kotlin.math.abs(cropRatio - targetRatio) / max(cropRatio, targetRatio) > 0.015f) {
                            val subW: Int
                            val subH: Int
                            if (cropRatio > targetRatio) {
                                subH = cropped.height
                                subW = (subH * targetRatio).roundToInt().coerceIn(1, cropped.width)
                            } else {
                                subW = cropped.width
                                subH = (subW / targetRatio).roundToInt().coerceIn(1, cropped.height)
                            }
                            val sx = ((cropped.width - subW) / 2).coerceAtLeast(0)
                            val sy = ((cropped.height - subH) / 2).coerceAtLeast(0)
                            Bitmap.createBitmap(cropped, sx, sy, subW, subH).also {
                                if (it !== cropped && cropped !== workingSource) cropped.recycle()
                            }
                        } else cropped
                    } else cropped
                    if (ratioAlignedCrop.width == cw && ratioAlignedCrop.height == ch) {
                        ratioAlignedCrop
                    } else {
                        Bitmap.createScaledBitmap(ratioAlignedCrop, cw, ch, true).also {
                            if (it !== ratioAlignedCrop && ratioAlignedCrop !== workingSource) ratioAlignedCrop.recycle()
                        }
                    }
                }
                keepOriginalResolution -> cropped
                max(cropped.width, cropped.height) > maxOutputDimPx -> {
                    val maxEdge = max(cropped.width, cropped.height)
                    val scale = maxOutputDimPx.toFloat() / maxEdge.toFloat()
                    val outW = max(1, (cropped.width * scale).roundToInt())
                    val outH = max(1, (cropped.height * scale).roundToInt())
                    Bitmap.createScaledBitmap(cropped, outW, outH, true).also {
                        if (it !== cropped && cropped !== workingSource) cropped.recycle()
                    }
                }
                else -> cropped
            }

            val dir = mediaRootDir(context, subDir)
            if (!hasEnoughStorage(dir, 2L * 1024L * 1024L)) {
                if (outputBmp !== workingSource && outputBmp !== source) outputBmp.recycle()
                return@withContext Result.failure(IllegalStateException("Not enough storage space to save image."))
            }

            val resolvedExt = when {
                !outputFormatExt.isNullOrBlank() -> normalizeFormatExt(outputFormatExt)
                !originalSourcePath.isNullOrBlank() -> normalizeFormatExt(originalSourcePath.substringAfterLast('.', ""))
                else -> "jpg"
            }
            val outFile = File(dir, "${prefix}_${System.currentTimeMillis()}.$resolvedExt")
            compressBitmapToFile(outputBmp, outFile, resolvedExt, quality)
            if (outputBmp !== workingSource && outputBmp !== source) outputBmp.recycle()

            if (!outFile.exists() || outFile.length() <= 0L) {
                return@withContext Result.failure(IllegalStateException("Failed to write edited image file."))
            }
            if (!safeOrig.isNullOrBlank() && File(safeOrig).exists()) {
                registerOriginalSource(context, outFile.absolutePath, safeOrig)
            }
            Result.success(outFile)
        } catch (t: Throwable) {
            Result.failure(t)
        } finally {
            if (highResDecoded != null && highResDecoded !== source && !highResDecoded.isRecycled) {
                highResDecoded.recycle()
            }
        }
    }

    fun registerOriginalSource(context: Context, savedPath: String, originalPath: String) {
        if (savedPath.isBlank() || originalPath.isBlank()) return
        runCatching {
            val prefs = context.getSharedPreferences("yt_image_originals", Context.MODE_PRIVATE)
            // Always resolve root original so repeated edits never chain-overwrite the true source
            val rootOrig = prefs.getString(originalPath, null)?.takeIf { File(it).exists() } ?: originalPath
            prefs.edit().putString(savedPath, rootOrig).apply()
        }
    }

    fun resolveOriginalPath(context: Context, currentPath: String?): String {
        val raw = currentPath?.trim().orEmpty()
        if (raw.isEmpty()) return ""
        val cleanPath = when {
            raw.startsWith("file://") -> Uri.parse(raw).path.orEmpty()
            else -> raw
        }
        if (cleanPath.isBlank()) return raw
        val mapped = runCatching {
            context.getSharedPreferences("yt_image_originals", Context.MODE_PRIVATE).getString(cleanPath, null)
        }.getOrNull()
        return if (!mapped.isNullOrBlank() && File(mapped).exists()) mapped else cleanPath
    }

    fun deleteManagedFileIfOwned(context: Context, pathOrUri: String?, preserveRegisteredOriginals: Boolean = true) {
        val raw = pathOrUri?.trim().orEmpty()
        if (raw.isEmpty()) return
        runCatching {
            val managedRoot = File(context.filesDir, "yt_media").canonicalPath
            val targetPath = when {
                raw.startsWith("file://") -> Uri.parse(raw).path
                raw.startsWith("/") -> raw
                else -> null
            } ?: return
            if (preserveRegisteredOriginals) {
                val prefs = context.getSharedPreferences("yt_image_originals", Context.MODE_PRIVATE)
                val isReferencedOriginal = prefs.all.values.any { it?.toString() == targetPath }
                if (isReferencedOriginal) return
            }
            val targetFile = File(targetPath)
            if (targetFile.exists() && targetFile.canonicalPath.startsWith(managedRoot)) {
                targetFile.delete()
            }
        }
    }

    fun deleteManagedWithOriginal(context: Context, pathOrUri: String?) {
        val raw = pathOrUri?.trim().orEmpty()
        if (raw.isEmpty()) return
        val orig = resolveOriginalPath(context, raw)
        deleteManagedFileIfOwned(context, raw, preserveRegisteredOriginals = false)
        if (orig.isNotBlank() && orig != raw) {
            val prefs = context.getSharedPreferences("yt_image_originals", Context.MODE_PRIVATE)
            prefs.edit().remove(raw).apply()
            val stillReferenced = prefs.all.values.any { it?.toString() == orig }
            if (!stillReferenced) {
                deleteManagedFileIfOwned(context, orig, preserveRegisteredOriginals = false)
            }
        }
    }

    fun toReadableUri(pathOrUri: String): Uri {
        val raw = pathOrUri.trim()
        return if (raw.startsWith("/")) Uri.fromFile(File(raw)) else Uri.parse(raw)
    }
}
