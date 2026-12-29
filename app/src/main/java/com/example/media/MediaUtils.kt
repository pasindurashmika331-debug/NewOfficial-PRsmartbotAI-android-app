package com.example.media

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.util.Base64
import android.util.Log
import androidx.core.content.FileProvider
import com.example.data.ChatAttachment
import com.example.data.ChatMessage
import com.example.data.ChatSession
import com.example.data.MessageContentType
import com.example.data.MessageRole
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import java.util.zip.ZipInputStream

object MediaUtils {
    private const val TAG = "MediaUtils"
    const val MAX_ATTACHMENT_BYTES = 5L * 1024L * 1024L // 5MB

    private val allowedExtensions = setOf("jpg", "jpeg", "png", "webp", "pdf", "docx", "txt", "md")

    fun formatFileSize(bytes: Long): String = when {
        bytes < 1024 -> "$bytes B"
        bytes < 1024 * 1024 -> String.format(Locale.US, "%.1f KB", bytes / 1024.0)
        else -> String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))
    }

    fun formatTimestamp(millis: Long): String {
        val sdf = SimpleDateFormat("h:mm a", Locale.getDefault())
        return sdf.format(Date(millis))
    }

    fun generatedImagesDir(context: Context): File =
        File(context.filesDir, "generated_images").apply { mkdirs() }

    fun generatedVideosDir(context: Context): File =
        File(context.filesDir, "generated_videos").apply { mkdirs() }

    fun attachmentsDir(context: Context): File =
        File(context.filesDir, "attachments").apply { mkdirs() }

    fun createCameraPhotoFile(context: Context): File {
        val dir = File(context.cacheDir, "camera_photos").apply { mkdirs() }
        return File(dir, "photo_${System.currentTimeMillis()}.jpg")
    }

    fun fileProviderUri(context: Context, file: File): Uri =
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)

    fun copyUriToAttachment(context: Context, uri: Uri): Result<ChatAttachment> {
        return try {
            val resolver = context.contentResolver
            var displayName = "attachment_${System.currentTimeMillis()}"
            var reportedSize = -1L

            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (nameIdx >= 0 && !cursor.isNull(nameIdx)) displayName = cursor.getString(nameIdx)
                    if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) reportedSize = cursor.getLong(sizeIdx)
                }
            }

            if (reportedSize > MAX_ATTACHMENT_BYTES) {
                return Result.failure(IllegalArgumentException("Files must be 5 MB or smaller."))
            }

            val mimeType = resolver.getType(uri) ?: guessMimeType(displayName)
            val ext = displayName.substringAfterLast('.', "").lowercase()
            val isImage = mimeType.startsWith("image/")

            if (!isImage && ext.isNotBlank() && ext !in allowedExtensions) {
                return Result.failure(IllegalArgumentException("Supported files: Images, PDF, DOCX, TXT."))
            }

            val safeName = displayName.replace(Regex("""[^a-zA-Z0-9._-]"""), "_")
            val destFile = File(attachmentsDir(context), "${UUID.randomUUID()}_$safeName")

            var totalBytes = 0L
            resolver.openInputStream(uri)?.use { input ->
                FileOutputStream(destFile).use { output ->
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        totalBytes += read
                        if (totalBytes > MAX_ATTACHMENT_BYTES) {
                            destFile.delete()
                            return Result.failure(IllegalArgumentException("Files must be 5 MB or smaller."))
                        }
                        output.write(buffer, 0, read)
                    }
                }
            } ?: return Result.failure(IllegalStateException("Couldn't read that file."))

            Result.success(
                ChatAttachment(
                    name = displayName,
                    mimeType = mimeType,
                    sizeBytes = totalBytes,
                    localPath = destFile.absolutePath,
                    isImage = isImage
                )
            )
        } catch (e: Exception) {
            Log.e(TAG, "Failed to import attachment", e)
            Result.failure(IllegalArgumentException("Couldn't attach that file. Please try another."))
        }
    }

    fun registerCapturedPhoto(context: Context, photoFile: File): Result<ChatAttachment> {
        return try {
            if (!photoFile.exists() || photoFile.length() == 0L) {
                return Result.failure(IllegalStateException("No photo captured."))
            }
            val destFile = File(attachmentsDir(context), "camera_${System.currentTimeMillis()}.jpg")
            photoFile.copyTo(destFile, overwrite = true)
            Result.success(
                ChatAttachment(
                    name = "Camera photo.jpg",
                    mimeType = "image/jpeg",
                    sizeBytes = destFile.length(),
                    localPath = destFile.absolutePath,
                    isImage = true
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun guessMimeType(name: String): String = when (name.substringAfterLast('.', "").lowercase()) {
        "jpg", "jpeg" -> "image/jpeg"
        "png" -> "image/png"
        "webp" -> "image/webp"
        "pdf" -> "application/pdf"
        "docx" -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
        "md" -> "text/markdown"
        else -> "text/plain"
    }

    fun saveBitmapToInternalFile(context: Context, bitmap: Bitmap, prefix: String = "img"): File {
        val file = File(generatedImagesDir(context), "${prefix}_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}.png")
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 95, out)
        }
        return file
    }

    fun createThumbnailBase64(bitmap: Bitmap, maxDim: Int = 320, quality: Int = 65): String? {
        return try {
            val scaled = scaleDownBitmap(bitmap, maxDim)
            val stream = ByteArrayOutputStream()
            scaled.compress(Bitmap.CompressFormat.JPEG, quality, stream)
            val encoded = Base64.encodeToString(stream.toByteArray(), Base64.NO_WRAP)
            if (encoded.length <= 400_000) encoded else null
        } catch (e: Exception) {
            Log.w(TAG, "Thumbnail encode failed", e)
            null
        }
    }

    fun decodeBase64Bitmap(base64: String?): Bitmap? {
        if (base64.isNullOrBlank()) return null
        return try {
            val bytes = Base64.decode(base64, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        } catch (_: Exception) {
            null
        }
    }

    fun decodeSampledBitmap(file: File, maxDimension: Int = 1280): Bitmap? {
        if (!file.exists()) return null
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, bounds)
            var sampleSize = 1
            val maxSrc = maxOf(bounds.outWidth, bounds.outHeight)
            while (maxSrc / sampleSize > maxDimension) {
                sampleSize *= 2
            }
            val opts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            BitmapFactory.decodeFile(file.absolutePath, opts)?.let { scaleDownBitmap(it, maxDimension) }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to decode bitmap", e)
            null
        }
    }

    private fun scaleDownBitmap(source: Bitmap, maxDim: Int): Bitmap {
        val maxSide = maxOf(source.width, source.height)
        if (maxSide <= maxDim) return source
        val scale = maxDim.toFloat() / maxSide.toFloat()
        val width = (source.width * scale).toInt().coerceAtLeast(1)
        val height = (source.height * scale).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(source, width, height, true)
    }

    fun extractDocxPlainText(file: File): String {
        return try {
            ZipInputStream(FileInputStream(file)).use { zip ->
                var entry = zip.nextEntry
                while (entry != null) {
                    if (entry.name == "word/document.xml") {
                        val xml = zip.bufferedReader().readText()
                        return xml
                            .replace(Regex("""</w:p>"""), "\n")
                            .replace(Regex("""<[^>]+>"""), "")
                            .replace("&amp;", "&")
                            .replace("&lt;", "<")
                            .replace("&gt;", ">")
                            .trim()
                    }
                    entry = zip.nextEntry
                }
            }
            ""
        } catch (_: Exception) {
            ""
        }
    }

    fun saveImageToGallery(context: Context, imageFile: File): Result<Unit> {
        return try {
            if (!imageFile.exists()) return Result.failure(IllegalStateException("Image file missing"))
            val fileName = "PRSmartbot_${System.currentTimeMillis()}.png"
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/PR Smartbot AI")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: return Result.failure(IllegalStateException("Couldn't save to gallery"))
            resolver.openOutputStream(uri)?.use { out ->
                FileInputStream(imageFile).use { input -> input.copyTo(out) }
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "Save image failed", e)
            Result.failure(e)
        }
    }

    fun saveBitmapToGallery(context: Context, bitmap: Bitmap): Result<Unit> {
        val temp = saveBitmapToInternalFile(context, bitmap, "save")
        return saveImageToGallery(context, temp)
    }

    fun saveVideoToGallery(context: Context, videoFile: File): Result<Unit> {
        return try {
            if (!videoFile.exists()) return Result.failure(IllegalStateException("Video file missing"))
            val fileName = "PRSmartbot_${System.currentTimeMillis()}.mp4"
            val values = ContentValues().apply {
                put(MediaStore.Video.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/PR Smartbot AI")
                    put(MediaStore.Video.Media.IS_PENDING, 1)
                }
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
                ?: return Result.failure(IllegalStateException("Couldn't save video"))
            resolver.openOutputStream(uri)?.use { out ->
                FileInputStream(videoFile).use { input -> input.copyTo(out) }
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                values.clear()
                values.put(MediaStore.Video.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "Save video failed", e)
            Result.failure(e)
        }
    }

    fun shareFile(context: Context, file: File, mimeType: String, chooserTitle: String) {
        try {
            val uri = fileProviderUri(context, file)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = mimeType
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, chooserTitle))
        } catch (e: Exception) {
            Log.e(TAG, "Share failed", e)
        }
    }

    fun exportChatAsMarkdown(context: Context, session: ChatSession, messages: List<ChatMessage>): File {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val safeTitle = session.title.replace(Regex("""[^a-zA-Z0-9_-]"""), "_").take(32).ifBlank { "chat" }
        val file = File(dir, "${safeTitle}_${System.currentTimeMillis()}.md")
        val content = buildString {
            appendLine("# ${session.title}")
            appendLine("_Exported from PR Smartbot AI_")
            appendLine()
            messages.forEach { msg ->
                val who = if (msg.role == MessageRole.USER) "**You**" else "**PR Smartbot AI**"
                val time = formatTimestamp(msg.timestamp)
                appendLine("### $who ($time)")
                when (msg.contentType) {
                    MessageContentType.IMAGE -> appendLine("_[Generated Image]_ ${msg.text}")
                    MessageContentType.VIDEO -> appendLine("_[Generated Video]_ ${msg.text}")
                    MessageContentType.TEXT -> appendLine(msg.text)
                }
                appendLine()
            }
        }
        file.writeText(content)
        return file
    }
}
