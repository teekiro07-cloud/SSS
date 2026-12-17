package com.example

import com.example.data.network.ipp.IppConstants
import com.example.data.network.ipp.IppPacketBuilder
import com.example.data.network.ipp.IppPacketParser
import com.example.data.repository.BackupJobDto
import com.example.data.repository.BackupPrinterDto
import com.example.data.repository.LocalBackupPayload
import com.example.domain.model.ColorModeOption
import com.example.domain.model.DuplexModeOption
import com.example.domain.model.PageOrientationOption
import com.example.domain.model.PaperSizeOption
import com.example.domain.model.PrintSettings
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream

class BackupAndModelTest {

    @Test
    fun `local backup payload round-trips cleanly via Moshi`() {
        val moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
        val adapter = moshi.adapter(LocalBackupPayload::class.java)

        val payload = LocalBackupPayload(
            schemaVersion = 1,
            exportedAt = 123456L,
            languageTag = "ar",
            themeMode = "DARK",
            globalPrintSettings = PrintSettings(
                paperSize = PaperSizeOption.A5,
                orientation = PageOrientationOption.LANDSCAPE,
                colorMode = ColorModeOption.MONOCHROME,
                copies = 3,
                duplexMode = DuplexModeOption.LONG_EDGE
            ),
            printers = listOf(
                BackupPrinterDto(
                    id = "p1",
                    name = "UTAX TA 2506ci",
                    host = "192.168.1.50",
                    port = 631,
                    protocol = "IPP",
                    resourcePath = "/ipp/print",
                    manufacturer = "UTAX",
                    model = "TA 2506ci",
                    discoverySource = "NSD",
                    addedAt = 1000L,
                    isDefault = true,
                    capabilitiesJson = null,
                    customSettingsJson = null
                )
            ),
            printJobs = listOf(
                BackupJobDto(
                    id = "j1",
                    fileName = "report.pdf",
                    fileMimeType = "application/pdf",
                    fileSizeBytes = 4096L,
                    printerId = "p1",
                    printerName = "UTAX TA 2506ci",
                    printPath = "DIRECT_IPP",
                    createdAt = 2000L,
                    updatedAt = 2100L,
                    settingsSummary = "A5",
                    copies = 3,
                    status = "ACCEPTED",
                    statusDetail = "IPP successful-ok",
                    errorMessage = null,
                    externalJobId = "45"
                )
            )
        )

        val json = adapter.toJson(payload)
        val restored = adapter.fromJson(json)
        assertNotNull(restored)
        assertEquals(PaperSizeOption.A5, restored!!.globalPrintSettings.paperSize)
        assertEquals("UTAX TA 2506ci", restored.printers.first().name)
        assertEquals("45", restored.printJobs.first().externalJobId)
    }

    @Test
    fun `ipp parser handles job attributes and error status codes`() {
        val out = ByteArrayOutputStream()
        val dos = DataOutputStream(out)
        dos.writeByte(1)
        dos.writeByte(1)
        dos.writeShort(0x040A) // client-error-document-format-not-supported
        dos.writeInt(99)
        dos.writeByte(IppConstants.TAG_OPERATION_ATTRIBUTES.toInt())
        dos.writeByte(IppConstants.VALUE_TEXT_WITHOUT_LANG.toInt())
        val name = "status-message".toByteArray(Charsets.UTF_8)
        val msg = "Unsupported format".toByteArray(Charsets.UTF_8)
        dos.writeShort(name.size)
        dos.write(name)
        dos.writeShort(msg.size)
        dos.write(msg)
        dos.writeByte(IppConstants.TAG_END_OF_ATTRIBUTES.toInt())
        dos.flush()

        val parsed = IppPacketParser.parse(out.toByteArray())
        assertFalse(parsed.isSuccess)
        assertEquals("client-error-document-format-not-supported", parsed.statusDescription())
        assertEquals("Unsupported format", parsed.getFirstString("status-message"))

        val cancelPacket = IppPacketBuilder(IppConstants.OP_CANCEL_JOB, 12)
            .startGroup(IppConstants.TAG_OPERATION_ATTRIBUTES)
            .addIntAttr(IppConstants.VALUE_INTEGER, "job-id", 45)
            .build()
        assertTrue(cancelPacket.isNotEmpty())
    }
}
