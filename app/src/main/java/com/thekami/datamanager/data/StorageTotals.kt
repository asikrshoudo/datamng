package com.thekami.datamanager.data

/** Missing stats are not zero. Sum one measurement per volume/UID, excluding cache already in data. */
internal fun measuredStorageTotal(bytes: Iterable<Long?>): Long? {
    var total = 0L
    var measured = false
    for (size in bytes) {
        if (size == null || size < 0) continue
        if (Long.MAX_VALUE - total < size) return null
        total += size
        measured = true
    }
    return total.takeIf { measured }
}

internal enum class FolderFileKind { DOCUMENT, OTHER, MEDIA }

internal fun folderFileKind(mime: String?, name: String?): FolderFileKind {
    val type = mime.orEmpty().lowercase()
    val extension = name.orEmpty().substringAfterLast('.', "").lowercase()
    return when {
        type.startsWith("image/") || type.startsWith("video/") || type.startsWith("audio/") ||
            ((type.isEmpty() || type == "application/octet-stream") && extension in mediaExtensions) -> FolderFileKind.MEDIA
        type.startsWith("text/") || type == "application/pdf" || type == "application/rtf" ||
            type.startsWith("application/vnd.openxmlformats-officedocument.") ||
            type.startsWith("application/vnd.oasis.opendocument.") ||
            extension in documentExtensions -> FolderFileKind.DOCUMENT
        else -> FolderFileKind.OTHER
    }
}

private val documentExtensions = setOf("pdf", "txt", "csv", "rtf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "odt", "ods", "odp", "epub")
private val mediaExtensions = setOf("jpg", "jpeg", "png", "gif", "webp", "heic", "avif", "bmp", "tiff", "mp4", "mkv", "mov",
    "webm", "3gp", "avi", "mp3", "m4a", "wav", "flac", "ogg", "opus", "aac")
