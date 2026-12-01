package com.example.data.repository

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.example.domain.model.AttachmentModel
import java.io.File
import java.util.UUID

class AttachmentStorage(private val context: Context) {

    private val baseDir: File
        get() = File(context.filesDir, "attachments").apply {
            if (!exists()) mkdirs()
        }

    fun copyFromUri(uri: Uri, transactionId: String): AttachmentModel? {
        val resolver = context.contentResolver
        val mimeType = resolver.getType(uri) ?: "application/octet-stream"
        val displayName = queryDisplayName(uri) ?: "attachment_${System.currentTimeMillis()}"
        val ext = displayName.substringAfterLast('.', missingDelimiterValue = "")
            .takeIf { it.matches(Regex("[a-zA-Z0-9]{1,8}")) }
            ?: guessExtension(mimeType)

        val id = UUID.randomUUID().toString()
        val safeFileName = "$id.$ext"
        val destFile = File(baseDir, safeFileName).canonicalFile
        val canonicalBase = baseDir.canonicalFile
        if (!destFile.path.startsWith(canonicalBase.path + File.separator)) {
            return null
        }

        resolver.openInputStream(uri)?.use { input ->
            destFile.outputStream().use { output ->
                input.copyTo(output)
            }
        } ?: return null

        return AttachmentModel(
            id = id,
            transactionId = transactionId,
            displayName = displayName,
            mimeType = mimeType,
            localPath = destFile.absolutePath,
            sizeBytes = destFile.length(),
            createdAtMillis = System.currentTimeMillis()
        )
    }

    fun writeRestoredAttachment(
        attachmentId: String,
        displayName: String,
        bytes: ByteArray
    ): String {
        val ext = displayName.substringAfterLast('.', missingDelimiterValue = "")
            .takeIf { it.matches(Regex("[a-zA-Z0-9]{1,8}")) } ?: "bin"
        val safeId = attachmentId.replace(Regex("[^a-zA-Z0-9_-]"), "")
        val destFile = File(baseDir, "$safeId.$ext").canonicalFile
        val canonicalBase = baseDir.canonicalFile
        require(destFile.path.startsWith(canonicalBase.path + File.separator)) {
            "Invalid attachment path"
        }
        destFile.writeBytes(bytes)
        return destFile.absolutePath
    }

    fun deleteFile(localPath: String) {
        runCatching {
            val file = File(localPath).canonicalFile
            val canonicalBase = baseDir.canonicalFile
            if (file.path.startsWith(canonicalBase.path + File.separator) && file.exists()) {
                file.delete()
            }
        }
    }

    fun clearAll() {
        runCatching {
            baseDir.listFiles()?.forEach { it.delete() }
        }
    }

    private fun queryDisplayName(uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (idx >= 0) cursor.getString(idx) else null
                    } else null
                }
        }.getOrNull()
    }

    private fun guessExtension(mimeType: String): String = when {
        mimeType.contains("jpeg") || mimeType.contains("jpg") -> "jpg"
        mimeType.contains("png") -> "png"
        mimeType.contains("webp") -> "webp"
        mimeType.contains("pdf") -> "pdf"
        else -> "dat"
    }
}
