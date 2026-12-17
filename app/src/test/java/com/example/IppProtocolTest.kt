package com.example

import com.example.data.network.ipp.IppConstants
import com.example.data.network.ipp.IppPacketBuilder
import com.example.data.network.ipp.IppPacketParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream

class IppProtocolTest {

    @Test
    fun `builder produces valid IPP header and attributes`() {
        val packet = IppPacketBuilder(
            operationId = IppConstants.OP_GET_PRINTER_ATTRIBUTES,
            requestId = 42
        )
            .startGroup(IppConstants.TAG_OPERATION_ATTRIBUTES)
            .addStringAttr(IppConstants.VALUE_CHARSET, "attributes-charset", "utf-8")
            .addStringAttr(IppConstants.VALUE_NATURAL_LANG, "attributes-natural-language", "en")
            .addStringAttr(IppConstants.VALUE_URI, "printer-uri", "ipp://192.168.1.50:631/ipp/print")
            .build()

        assertTrue(packet.size > 16)
        assertEquals(1, packet[0].toInt())
        assertEquals(1, packet[1].toInt())
        assertEquals(0x00, packet[2].toInt())
        assertEquals(0x0B, packet[3].toInt())
        assertEquals(IppConstants.TAG_END_OF_ATTRIBUTES, packet.last())
    }

    @Test
    fun `parser decodes multi-valued IPP printer attributes and capabilities`() {
        val out = ByteArrayOutputStream()
        val dos = DataOutputStream(out)
        // IPP 1.1, status 0x0000 (successful-ok), requestId 7
        dos.writeByte(1)
        dos.writeByte(1)
        dos.writeShort(0x0000)
        dos.writeInt(7)

        // Printer attributes group
        dos.writeByte(IppConstants.TAG_PRINTER_ATTRIBUTES.toInt())

        fun writeTextAttr(tag: Byte, name: String, value: String) {
            dos.writeByte(tag.toInt())
            val nb = name.toByteArray(Charsets.UTF_8)
            val vb = value.toByteArray(Charsets.UTF_8)
            dos.writeShort(nb.size)
            dos.write(nb)
            dos.writeShort(vb.size)
            dos.write(vb)
        }

        writeTextAttr(IppConstants.VALUE_NAME_WITHOUT_LANG, "printer-name", "UTAX TA 2506ci")
        writeTextAttr(IppConstants.VALUE_MIME_MEDIA_TYPE, "document-format-supported", "application/pdf")
        writeTextAttr(IppConstants.VALUE_MIME_MEDIA_TYPE, "", "image/jpeg")
        writeTextAttr(IppConstants.VALUE_KEYWORD, "media-supported", "iso_a4_210x297mm")
        writeTextAttr(IppConstants.VALUE_KEYWORD, "", "iso_a5_148x210mm")
        writeTextAttr(IppConstants.VALUE_KEYWORD, "sides-supported", "one-sided")
        writeTextAttr(IppConstants.VALUE_KEYWORD, "", "two-sided-long-edge")
        writeTextAttr(IppConstants.VALUE_KEYWORD, "media-source-supported", "tray-1")

        // Boolean color-supported = true
        dos.writeByte(IppConstants.VALUE_BOOLEAN.toInt())
        val colorName = "color-supported".toByteArray(Charsets.UTF_8)
        dos.writeShort(colorName.size)
        dos.write(colorName)
        dos.writeShort(1)
        dos.writeByte(1)

        // Range copies-supported 1..99
        dos.writeByte(IppConstants.VALUE_RANGE_OF_INT.toInt())
        val copiesName = "copies-supported".toByteArray(Charsets.UTF_8)
        dos.writeShort(copiesName.size)
        dos.write(copiesName)
        dos.writeShort(8)
        dos.writeInt(1)
        dos.writeInt(99)

        dos.writeByte(IppConstants.TAG_END_OF_ATTRIBUTES.toInt())
        dos.flush()

        val parsed = IppPacketParser.parse(out.toByteArray())
        assertTrue(parsed.isSuccess)
        assertEquals("UTAX TA 2506ci", parsed.getFirstString("printer-name"))

        val caps = IppPacketParser.extractCapabilities(parsed)
        assertEquals(listOf("application/pdf", "image/jpeg"), caps.supportedDocumentFormats)
        assertEquals(listOf("A4", "A5"), caps.supportedPaperSizes)
        assertEquals(true, caps.supportsColor)
        assertTrue(caps.supportsLongEdgeDuplex())
        assertEquals(listOf("tray-1"), caps.supportedTrays)
        assertEquals(1, caps.minCopies)
        assertEquals(99, caps.maxCopies)
    }
}
