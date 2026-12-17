package com.example.data.network.ipp

import com.example.domain.model.PaperSizeOption
import com.example.domain.model.PrinterCapabilities
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

object IppConstants {
    const val OP_PRINT_JOB: Short = 0x0002
    const val OP_VALIDATE_JOB: Short = 0x0004
    const val OP_CANCEL_JOB: Short = 0x0008
    const val OP_GET_JOB_ATTRIBUTES: Short = 0x0009
    const val OP_GET_PRINTER_ATTRIBUTES: Short = 0x000B

    const val TAG_OPERATION_ATTRIBUTES: Byte = 0x01
    const val TAG_JOB_ATTRIBUTES: Byte = 0x02
    const val TAG_END_OF_ATTRIBUTES: Byte = 0x03
    const val TAG_PRINTER_ATTRIBUTES: Byte = 0x04

    const val VALUE_INTEGER: Byte = 0x21
    const val VALUE_BOOLEAN: Byte = 0x22
    const val VALUE_ENUM: Byte = 0x23
    const val VALUE_DATE_TIME: Byte = 0x31
    const val VALUE_RESOLUTION: Byte = 0x32
    const val VALUE_RANGE_OF_INT: Byte = 0x33
    const val VALUE_TEXT_WITHOUT_LANG: Byte = 0x41
    const val VALUE_NAME_WITHOUT_LANG: Byte = 0x42
    const val VALUE_KEYWORD: Byte = 0x44
    const val VALUE_URI: Byte = 0x45
    const val VALUE_CHARSET: Byte = 0x47
    const val VALUE_NATURAL_LANG: Byte = 0x48
    const val VALUE_MIME_MEDIA_TYPE: Byte = 0x49

    const val STATUS_OK: Int = 0x0000
    const val STATUS_OK_IGNORED_OR_SUBSTITUTED: Int = 0x0001
    const val STATUS_OK_CONFLICTING: Int = 0x0002
}

sealed class IppValue {
    data class Text(val value: String) : IppValue()
    data class IntVal(val value: Int) : IppValue()
    data class BoolVal(val value: Boolean) : IppValue()
    data class RangeVal(val lower: Int, val upper: Int) : IppValue()
    data class RawBytes(val tag: Byte, val bytes: ByteArray) : IppValue()
}

data class IppAttributeGroup(
    val groupTag: Byte,
    val attributes: Map<String, List<IppValue>>
)

data class IppParsedResponse(
    val majorVersion: Int,
    val minorVersion: Int,
    val statusCode: Int,
    val requestId: Int,
    val groups: List<IppAttributeGroup>
) {
    val isSuccess: Boolean get() = statusCode in 0x0000..0x00FF

    fun allAttributes(): Map<String, List<IppValue>> {
        val merged = linkedMapOf<String, MutableList<IppValue>>()
        for (group in groups) {
            for ((k, v) in group.attributes) {
                merged.getOrPut(k) { mutableListOf() }.addAll(v)
            }
        }
        return merged
    }

    fun getFirstString(name: String): String? {
        for (g in groups) {
            val values = g.attributes[name] ?: continue
            val first = values.firstOrNull()
            if (first is IppValue.Text) return first.value
        }
        return null
    }

    fun getStrings(name: String): List<String> =
        groups.flatMap { it.attributes[name].orEmpty() }
            .filterIsInstance<IppValue.Text>()
            .map { it.value }

    fun getFirstInt(name: String): Int? =
        groups.flatMap { it.attributes[name].orEmpty() }
            .filterIsInstance<IppValue.IntVal>()
            .firstOrNull()?.value

    fun getInts(name: String): List<Int> =
        groups.flatMap { it.attributes[name].orEmpty() }
            .filterIsInstance<IppValue.IntVal>()
            .map { it.value }

    fun getFirstBoolean(name: String): Boolean? =
        groups.flatMap { it.attributes[name].orEmpty() }
            .filterIsInstance<IppValue.BoolVal>()
            .firstOrNull()?.value

    fun getFirstRange(name: String): Pair<Int, Int>? =
        groups.flatMap { it.attributes[name].orEmpty() }
            .filterIsInstance<IppValue.RangeVal>()
            .firstOrNull()?.let { it.lower to it.upper }

    fun statusDescription(): String = when (statusCode) {
        0x0000 -> "successful-ok"
        0x0001 -> "successful-ok-ignored-or-substituted-attributes"
        0x0002 -> "successful-ok-conflicting-attributes"
        0x0400 -> "client-error-bad-request"
        0x0401 -> "client-error-forbidden"
        0x0402 -> "client-error-not-authenticated"
        0x0403 -> "client-error-not-authorized"
        0x0404 -> "client-error-not-possible"
        0x0405 -> "client-error-timeout"
        0x0406 -> "client-error-not-found"
        0x040A -> "client-error-document-format-not-supported"
        0x040B -> "client-error-attributes-or-values-not-supported"
        0x0500 -> "server-error-internal-error"
        0x0501 -> "server-error-operation-not-supported"
        0x0507 -> "server-error-busy"
        else -> "ipp-status-0x${statusCode.toString(16).padStart(4, '0')}"
    }
}

class IppPacketBuilder(
    private val operationId: Short,
    private val requestId: Int = 1,
    private val majorVersion: Byte = 1,
    private val minorVersion: Byte = 1
) {
    private val out = ByteArrayOutputStream()
    private val dos = DataOutputStream(out)
    private var currentGroup: Byte? = null

    init {
        dos.writeByte(majorVersion.toInt())
        dos.writeByte(minorVersion.toInt())
        dos.writeShort(operationId.toInt())
        dos.writeInt(requestId)
    }

    fun startGroup(groupTag: Byte): IppPacketBuilder {
        dos.writeByte(groupTag.toInt())
        currentGroup = groupTag
        return this
    }

    fun addStringAttr(valueTag: Byte, name: String, value: String): IppPacketBuilder {
        val nameBytes = name.toByteArray(Charsets.UTF_8)
        val valBytes = value.toByteArray(Charsets.UTF_8)
        dos.writeByte(valueTag.toInt())
        dos.writeShort(nameBytes.size)
        dos.write(nameBytes)
        dos.writeShort(valBytes.size)
        dos.write(valBytes)
        return this
    }

    fun addStringListAttr(valueTag: Byte, name: String, values: List<String>): IppPacketBuilder {
        values.forEachIndexed { index, value ->
            val attrName = if (index == 0) name else ""
            addStringAttr(valueTag, attrName, value)
        }
        return this
    }

    fun addIntAttr(valueTag: Byte, name: String, value: Int): IppPacketBuilder {
        val nameBytes = name.toByteArray(Charsets.UTF_8)
        dos.writeByte(valueTag.toInt())
        dos.writeShort(nameBytes.size)
        dos.write(nameBytes)
        dos.writeShort(4)
        dos.writeInt(value)
        return this
    }

    fun build(documentPayload: ByteArray? = null): ByteArray {
        dos.writeByte(IppConstants.TAG_END_OF_ATTRIBUTES.toInt())
        if (documentPayload != null) {
            dos.write(documentPayload)
        }
        dos.flush()
        return out.toByteArray()
    }
}

object IppPacketParser {
    fun parse(bytes: ByteArray): IppParsedResponse {
        require(bytes.size >= 8) { "IPP response too short (${bytes.size} bytes)" }
        val buf = ByteBuffer.wrap(bytes).order(ByteOrder.BIG_ENDIAN)
        val major = buf.get().toInt() and 0xFF
        val minor = buf.get().toInt() and 0xFF
        val statusCode = buf.short.toInt() and 0xFFFF
        val requestId = buf.int

        val groups = mutableListOf<IppAttributeGroup>()
        var currentGroupTag: Byte? = null
        var currentAttrs = linkedMapOf<String, MutableList<IppValue>>()
        var lastAttrName: String? = null

        while (buf.hasRemaining()) {
            val tag = buf.get()
            if (tag == IppConstants.TAG_END_OF_ATTRIBUTES) {
                if (currentGroupTag != null) {
                    groups.add(IppAttributeGroup(currentGroupTag, currentAttrs))
                    currentGroupTag = null
                }
                break
            }
            if (tag in 0x00..0x0F) {
                if (currentGroupTag != null) {
                    groups.add(IppAttributeGroup(currentGroupTag, currentAttrs))
                }
                currentGroupTag = tag
                currentAttrs = linkedMapOf()
                lastAttrName = null
                continue
            }

            if (buf.remaining() < 2) break
            val nameLen = buf.short.toInt() and 0xFFFF
            if (buf.remaining() < nameLen + 2) break
            val attrName = if (nameLen > 0) {
                val nb = ByteArray(nameLen)
                buf.get(nb)
                String(nb, Charsets.UTF_8).also { lastAttrName = it }
            } else {
                lastAttrName ?: ""
            }

            val valLen = buf.short.toInt() and 0xFFFF
            if (buf.remaining() < valLen) break
            val valBytes = ByteArray(valLen)
            buf.get(valBytes)

            val parsedValue: IppValue = when (tag) {
                IppConstants.VALUE_INTEGER, IppConstants.VALUE_ENUM -> {
                    if (valBytes.size == 4) {
                        IppValue.IntVal(ByteBuffer.wrap(valBytes).order(ByteOrder.BIG_ENDIAN).int)
                    } else {
                        IppValue.RawBytes(tag, valBytes)
                    }
                }
                IppConstants.VALUE_BOOLEAN -> {
                    if (valBytes.isNotEmpty()) {
                        IppValue.BoolVal(valBytes[0].toInt() != 0)
                    } else {
                        IppValue.RawBytes(tag, valBytes)
                    }
                }
                IppConstants.VALUE_RANGE_OF_INT -> {
                    if (valBytes.size == 8) {
                        val rb = ByteBuffer.wrap(valBytes).order(ByteOrder.BIG_ENDIAN)
                        IppValue.RangeVal(rb.int, rb.int)
                    } else {
                        IppValue.RawBytes(tag, valBytes)
                    }
                }
                IppConstants.VALUE_TEXT_WITHOUT_LANG,
                IppConstants.VALUE_NAME_WITHOUT_LANG,
                IppConstants.VALUE_KEYWORD,
                IppConstants.VALUE_URI,
                IppConstants.VALUE_CHARSET,
                IppConstants.VALUE_NATURAL_LANG,
                IppConstants.VALUE_MIME_MEDIA_TYPE -> {
                    IppValue.Text(String(valBytes, Charsets.UTF_8))
                }
                else -> IppValue.RawBytes(tag, valBytes)
            }

            if (attrName.isNotEmpty()) {
                currentAttrs.getOrPut(attrName) { mutableListOf() }.add(parsedValue)
            }
        }

        if (currentGroupTag != null) {
            groups.add(IppAttributeGroup(currentGroupTag, currentAttrs))
        }

        return IppParsedResponse(
            majorVersion = major,
            minorVersion = minor,
            statusCode = statusCode,
            requestId = requestId,
            groups = groups
        )
    }

    fun extractCapabilities(response: IppParsedResponse): PrinterCapabilities {
        val rawMedia = response.getStrings("media-supported").distinct()
        val mappedPaperSizes = PaperSizeOption.entries.mapNotNull { option ->
            val match = rawMedia.any { raw ->
                raw.equals(option.pwgMediaName, ignoreCase = true) ||
                    raw.contains("_${option.displayLabel.lowercase()}_", ignoreCase = true) ||
                    raw.endsWith("_${option.displayLabel.lowercase()}", ignoreCase = true)
            }
            if (match) option.name else null
        }

        val copiesRange = response.getFirstRange("copies-supported")
        val rawColorSupported = response.getFirstBoolean("color-supported")
        val colorModes = response.getStrings("print-color-mode-supported").distinct()

        return PrinterCapabilities(
            supportedDocumentFormats = response.getStrings("document-format-supported").distinct(),
            supportedMediaRaw = rawMedia,
            supportedPaperSizes = mappedPaperSizes,
            supportsColor = rawColorSupported ?: colorModes.any { it.contains("color", ignoreCase = true) }
                .takeIf { colorModes.isNotEmpty() },
            supportedColorModes = colorModes,
            supportedSides = response.getStrings("sides-supported").distinct(),
            minCopies = copiesRange?.first ?: 1,
            maxCopies = copiesRange?.second,
            supportedTrays = response.getStrings("media-source-supported").distinct(),
            supportedQualities = response.getInts("print-quality-supported").distinct(),
            printerStateCode = response.getFirstInt("printer-state"),
            printerStateReasons = response.getStrings("printer-state-reasons").distinct(),
            ippVersions = response.getStrings("ipp-versions-supported").distinct(),
            uriAuthSupported = response.getStrings("uri-authentication-supported").distinct(),
            markerNames = response.getStrings("marker-names"),
            markerLevels = response.getInts("marker-levels"),
            queriedAt = System.currentTimeMillis()
        )
    }
}
