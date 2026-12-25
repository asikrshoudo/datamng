package com.thekami.datamanager.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class StorageTotalsTest {
    @Test fun measuredTotalsExcludeMissingValuesButKeepZero() {
        assertNull(measuredStorageTotal(emptyList()))
        assertNull(measuredStorageTotal(listOf(null, -1L)))
        assertEquals(0L, measuredStorageTotal(listOf(null, 0L)))
        assertEquals(140L, measuredStorageTotal(listOf(100L, null, 40L)))
        assertNull(measuredStorageTotal(listOf(Long.MAX_VALUE, 1L)))
    }

    @Test fun folderDocumentsAndOtherFilesDoNotIncludeMedia() {
        assertEquals(FolderFileKind.DOCUMENT, folderFileKind("application/pdf", "report"))
        assertEquals(FolderFileKind.DOCUMENT, folderFileKind("application/octet-stream", "Budget.XLSX"))
        assertEquals(FolderFileKind.MEDIA, folderFileKind("video/mp4", "clip.mp4"))
        assertEquals(FolderFileKind.MEDIA, folderFileKind("audio/flac", "recording.flac"))
        assertEquals(FolderFileKind.MEDIA, folderFileKind("application/octet-stream", "photo.JPG"))
        assertEquals(FolderFileKind.OTHER, folderFileKind("application/zip", "archive.zip"))
    }
}
