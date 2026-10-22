package com.codershubinc.aaxion_mob

import com.codershubinc.aaxion_mob.core.model.FileItem
import com.codershubinc.aaxion_mob.core.util.FileOpenHelper
import com.codershubinc.aaxion_mob.feature.drive.viwerModals.FileViewerType
import com.codershubinc.aaxion_mob.feature.drive.viwerModals.canOpenFileInViewer
import com.codershubinc.aaxion_mob.feature.drive.viwerModals.resolveFileViewerType
import org.junit.Assert.*
import org.junit.Test

class DocViewerAndOpenInAppTest {

    private fun createFile(name: String, size: Long = 1024L): FileItem {
        return FileItem(
            name = name,
            isDir = false,
            size = size,
            path = "/home/user/$name",
            rawPath = "/home/user/$name"
        )
    }

    @Test
    fun testDocViewerTypeResolution() {
        assertEquals(FileViewerType.DOC, resolveFileViewerType(createFile("Report.docx")))
        assertEquals(FileViewerType.DOC, resolveFileViewerType(createFile("Letter.doc")))
        assertEquals(FileViewerType.DOC, resolveFileViewerType(createFile("Budget.xlsx")))
        assertEquals(FileViewerType.DOC, resolveFileViewerType(createFile("Data.xls")))
        assertEquals(FileViewerType.DOC, resolveFileViewerType(createFile("Deck.pptx")))
        assertEquals(FileViewerType.DOC, resolveFileViewerType(createFile("Slides.ppt")))
        assertEquals(FileViewerType.DOC, resolveFileViewerType(createFile("Notes.odt")))
        assertEquals(FileViewerType.DOC, resolveFileViewerType(createFile("Sheet.ods")))
        assertEquals(FileViewerType.DOC, resolveFileViewerType(createFile("Book.epub")))
        assertEquals(FileViewerType.DOC, resolveFileViewerType(createFile("Document.rtf")))
        assertEquals(FileViewerType.DOC, resolveFileViewerType(createFile("Records.csv")))
        assertEquals(FileViewerType.DOC, resolveFileViewerType(createFile("Metrics.tsv")))
    }

    @Test
    fun testExistingViewerTypesPreserved() {
        assertEquals(FileViewerType.PDF, resolveFileViewerType(createFile("Manual.pdf")))
        assertEquals(FileViewerType.IMAGE, resolveFileViewerType(createFile("Photo.png")))
        assertEquals(FileViewerType.CODE, resolveFileViewerType(createFile("Main.kt")))
        assertEquals(FileViewerType.CODE, resolveFileViewerType(createFile("App.tsx")))
        assertEquals(FileViewerType.TEXT, resolveFileViewerType(createFile("ReadMe.txt")))
        assertEquals(FileViewerType.TEXT, resolveFileViewerType(createFile("Guide.md")))
    }

    @Test
    fun testUnsupportedFilesResolveToNoneForOpenInAppModal() {
        val apk = createFile("update.apk")
        val zip = createFile("backup.zip")
        val iso = createFile("linux.iso")
        val bin = createFile("firmware.bin")

        assertEquals(FileViewerType.NONE, resolveFileViewerType(apk))
        assertEquals(FileViewerType.NONE, resolveFileViewerType(zip))
        assertEquals(FileViewerType.NONE, resolveFileViewerType(iso))
        assertEquals(FileViewerType.NONE, resolveFileViewerType(bin))

        assertFalse(canOpenFileInViewer(apk))
        assertFalse(canOpenFileInViewer(zip))
        assertFalse(canOpenFileInViewer(iso))
        assertFalse(canOpenFileInViewer(bin))

        assertTrue(canOpenFileInViewer(createFile("Report.docx")))
        assertTrue(canOpenFileInViewer(createFile("Budget.xlsx")))
    }

    @Test
    fun testFileOpenHelperMimeTypeResolution() {
        assertEquals(
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
            FileOpenHelper.resolveMimeType("thesis.docx")
        )
        assertEquals(
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
            FileOpenHelper.resolveMimeType("q3_revenue.xlsx")
        )
        assertEquals(
            "application/vnd.openxmlformats-officedocument.presentationml.presentation",
            FileOpenHelper.resolveMimeType("pitch.pptx")
        )
        assertEquals(
            "application/vnd.android.package-archive",
            FileOpenHelper.resolveMimeType("aaxion.apk")
        )
        assertEquals(
            "application/zip",
            FileOpenHelper.resolveMimeType("photos.zip")
        )
        assertEquals(
            "application/pdf",
            FileOpenHelper.resolveMimeType("manual.pdf")
        )
    }
}
