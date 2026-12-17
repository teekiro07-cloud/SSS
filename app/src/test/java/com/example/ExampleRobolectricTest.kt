package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.files.DocumentManager
import com.example.data.local.db.PrintJobEntity
import com.example.data.local.db.SavedPrinterEntity
import com.example.data.local.db.YaseenDatabase
import com.example.data.preferences.AppPreferencesRepository
import com.example.data.repository.DiagnosticRepository
import com.example.data.repository.LocalBackupManager
import com.example.data.repository.PrintJobRepository
import com.example.data.repository.PrinterRepository
import com.example.domain.model.ConnectionStatus
import com.example.domain.model.DiscoverySource
import com.example.domain.model.PrintJobStatus
import com.example.domain.model.PrintPath
import com.example.domain.model.PrinterProtocol
import com.example.ui.i18n.resourcesForLanguage
import com.example.domain.model.AppLanguage
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.io.FileOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    private lateinit var context: Context
    private lateinit var db: YaseenDatabase
    private lateinit var printerRepo: PrinterRepository
    private lateinit var jobRepo: PrintJobRepository
    private lateinit var diagRepo: DiagnosticRepository
    private lateinit var docManager: DocumentManager

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, YaseenDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        printerRepo = PrinterRepository(db.printerDao())
        jobRepo = PrintJobRepository(db.printJobDao())
        diagRepo = DiagnosticRepository(db.diagnosticLogDao())
        docManager = DocumentManager(context, diagRepo)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `bilingual app names match Arabic default and English locale`() {
        val arName = context.resourcesForLanguage(AppLanguage.ARABIC).getString(R.string.app_name)
        val enName = context.resourcesForLanguage(AppLanguage.ENGLISH).getString(R.string.app_name)
        assertEquals("مكتبة ياسين", arName)
        assertEquals("Yaseen Library Print", enName)
    }

    @Test
    fun `room printer persistence and default printer transaction`() = runTest {
        val p1 = SavedPrinterEntity(
            id = "p1",
            name = "UTAX TA 2506ci",
            host = "192.168.1.50",
            port = 631,
            protocol = PrinterProtocol.IPP,
            resourcePath = "/ipp/print",
            manufacturer = "UTAX",
            model = "TA 2506ci",
            discoverySource = DiscoverySource.MANUAL,
            addedAt = 1000L,
            lastVerifiedAt = null,
            lastSuccessfulConnectionAt = null,
            lastConnectionStatus = ConnectionStatus.NOT_TESTED,
            lastStatusDetail = null,
            isDefault = true,
            capabilitiesJson = null,
            customSettingsJson = null
        )
        val p2 = p1.copy(id = "p2", name = "Office Backup", host = "192.168.1.51", isDefault = false)
        printerRepo.savePrinter(p1)
        printerRepo.savePrinter(p2)

        printerRepo.setDefaultPrinter("p2")
        val all = printerRepo.getAllPrintersOnce()
        assertEquals(2, all.size)
        assertFalse(all.first { it.id == "p1" }.isDefault)
        assertTrue(all.first { it.id == "p2" }.isDefault)
    }

    @Test
    fun `document manager validates PNG, corrupt file, and unsupported format`() = runTest {
        val tempDir = File(context.cacheDir, "test_docs").apply { mkdirs() }

        // Valid PNG
        val pngFile = File(tempDir, "valid.png")
        val bmp = Bitmap.createBitmap(120, 80, Bitmap.Config.ARGB_8888)
        FileOutputStream(pngFile).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        bmp.recycle()
        val pngDoc = docManager.inspectAndValidateUri(Uri.fromFile(pngFile))
        assertTrue(pngDoc.isValid)
        assertEquals("image/png", pngDoc.mimeType)
        assertEquals(120, pngDoc.imageWidth)
        assertEquals(80, pngDoc.imageHeight)

        // Corrupt empty file
        val emptyFile = File(tempDir, "corrupt.pdf").apply { writeBytes(ByteArray(0)) }
        val corruptDoc = docManager.inspectAndValidateUri(Uri.fromFile(emptyFile))
        assertFalse(corruptDoc.isValid)
        assertEquals(R.string.err_file_corrupt, corruptDoc.errorResId)

        // Unsupported TXT file
        val txtFile = File(tempDir, "notes.txt").apply { writeText("Hello Yaseen") }
        val txtDoc = docManager.inspectAndValidateUri(Uri.fromFile(txtFile))
        assertFalse(txtDoc.isValid)
        assertEquals(R.string.err_unsupported_format, txtDoc.errorResId)

        // Valid PDF generated with PdfDocument
        val pdfFile = File(tempDir, "sample.pdf")
        val pdfDocObj = PdfDocument()
        val page = pdfDocObj.startPage(PdfDocument.PageInfo.Builder(200, 300, 1).create())
        pdfDocObj.finishPage(page)
        FileOutputStream(pdfFile).use { pdfDocObj.writeTo(it) }
        pdfDocObj.close()
        // Verify magic bytes recognized (Note: PdfRenderer in Robolectric may throw or succeed depending on shadow; check header)
        val header = pdfFile.readBytes().take(5).toByteArray().toString(Charsets.ISO_8859_1)
        assertEquals("%PDF-", header)
    }

    @Test
    fun `local backup exports and restores printers and jobs resetting verified connection`() = runTest {
        val prefs = AppPreferencesRepository(context)
        val backupMgr = LocalBackupManager(context, printerRepo, jobRepo, prefs, diagRepo)

        val printer = SavedPrinterEntity(
            id = "prn-1",
            name = "UTAX TA 2506ci",
            host = "192.168.1.90",
            port = 631,
            protocol = PrinterProtocol.IPPS,
            resourcePath = "/ipp/print",
            manufacturer = "UTAX",
            model = "TA 2506ci",
            discoverySource = DiscoverySource.NSD,
            addedAt = 5000L,
            lastVerifiedAt = 6000L,
            lastSuccessfulConnectionAt = 6000L,
            lastConnectionStatus = ConnectionStatus.SERVICE_VERIFIED,
            lastStatusDetail = "OK",
            isDefault = true,
            capabilitiesJson = null,
            customSettingsJson = null
        )
        printerRepo.savePrinter(printer)
        jobRepo.upsertJob(
            PrintJobEntity(
                id = "job-1",
                fileName = "invoice.pdf",
                fileMimeType = "application/pdf",
                fileSizeBytes = 2048L,
                printerId = "prn-1",
                printerName = "UTAX TA 2506ci",
                printPath = PrintPath.DIRECT_IPP,
                createdAt = 7000L,
                updatedAt = 7100L,
                settingsSummary = "A4 • PORTRAIT",
                copies = 2,
                status = PrintJobStatus.ACCEPTED,
                statusDetail = "Accepted",
                errorMessage = null,
                externalJobId = "12",
                externalJobUri = null
            )
        )

        val backupFile = File(context.cacheDir, "backup.json")
        val exportRes = backupMgr.exportToUri(Uri.fromFile(backupFile))
        assertTrue(exportRes.isSuccess)
        assertTrue(backupFile.readText().contains("UTAX TA 2506ci"))

        printerRepo.deletePrinter("prn-1")
        jobRepo.clearAllJobs()
        assertEquals(0, printerRepo.getAllPrintersOnce().size)

        val restoreRes = backupMgr.restoreFromUri(Uri.fromFile(backupFile))
        assertTrue(restoreRes.isSuccess)
        val restored = printerRepo.getPrinter("prn-1")
        assertNotNull(restored)
        assertEquals(ConnectionStatus.NOT_TESTED, restored!!.lastConnectionStatus)
        assertEquals(1, jobRepo.getAllJobsOnce().size)
    }
}
