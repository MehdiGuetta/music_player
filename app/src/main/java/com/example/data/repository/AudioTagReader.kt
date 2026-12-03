package com.example.data.repository

import android.content.Context
import android.net.Uri
import com.example.data.model.parseMediaStoreDiscNumber
import java.io.ByteArrayOutputStream
import java.io.EOFException
import java.io.File
import java.io.FileInputStream
import java.io.InputStream
import java.nio.charset.Charset

data class AudioTagInfo(
    val discNumber: Int? = null,
    val trackNumber: Int? = null,
)

object AudioTagReader {

    private const val MAX_HEADER_PROBE_BYTES = 16
    private const val MAX_TAG_BLOCK_BYTES = 512 * 1024
    private const val MAX_MP4_BOX_DEPTH = 8
    private const val MAX_MP4_CONTAINER_BYTES = 8 * 1024 * 1024L

    fun readFromUri(
        context: Context,
        uri: Uri,
        filePath: String? = null,
    ): AudioTagInfo? {
        runCatching {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                parse(stream)
            }
        }.getOrNull()?.let { info ->
            if (info.discNumber != null || info.trackNumber != null) return info
        }

        if (!filePath.isNullOrBlank()) {
            val file = File(filePath)
            if (file.isFile && file.canRead()) {
                return runCatching {
                    FileInputStream(file).use { stream -> parse(stream) }
                }.getOrNull()
            }
        }
        return null
    }

    fun parse(stream: InputStream): AudioTagInfo {
        val header = readUpTo(stream, MAX_HEADER_PROBE_BYTES)
        if (header.size < 4) return AudioTagInfo()

        return when {
            header[0] == 'I'.code.toByte() &&
                header[1] == 'D'.code.toByte() &&
                header[2] == '3'.code.toByte() &&
                header.size >= 10 -> {
                parseId3v2(header, stream)
            }
            header[0] == 'f'.code.toByte() &&
                header[1] == 'L'.code.toByte() &&
                header[2] == 'a'.code.toByte() &&
                header[3] == 'C'.code.toByte() -> {
                parseFlac(header, stream)
            }
            header[0] == 'O'.code.toByte() &&
                header[1] == 'g'.code.toByte() &&
                header[2] == 'g'.code.toByte() &&
                header[3] == 'S'.code.toByte() -> {
                parseOgg(header, stream)
            }
            header.size >= 8 &&
                header[4] == 'f'.code.toByte() &&
                header[5] == 't'.code.toByte() &&
                header[6] == 'y'.code.toByte() &&
                header[7] == 'p'.code.toByte() -> {
                parseMp4(header, stream)
            }
            else -> AudioTagInfo()
        }
    }

    private fun parseId3v2(header: ByteArray, stream: InputStream): AudioTagInfo {
        val majorVersion = header[3].toInt() and 0xFF
        if (majorVersion !in 2..4) return AudioTagInfo()

        val flags = header[5].toInt() and 0xFF
        val tagSize = readSynchsafeInt(header, 6).coerceIn(0, MAX_TAG_BLOCK_BYTES)
        if (tagSize <= 0) return AudioTagInfo()

        val remainingHeaderBytes = header.copyOfRange(10, header.size)
        val bodyNeeded = (tagSize - remainingHeaderBytes.size).coerceAtLeast(0)
        val rest = if (bodyNeeded > 0) readUpTo(stream, bodyNeeded) else ByteArray(0)
        val body = remainingHeaderBytes + rest
        val limit = minOf(tagSize, body.size)

        var offset = 0
        val hasExtendedHeader = (flags and 0x40) != 0 && majorVersion >= 3
        if (hasExtendedHeader && offset + 4 <= limit) {
            val extSize = if (majorVersion == 4) {
                readSynchsafeInt(body, offset)
            } else {
                readIntBE(body, offset)
            }
            offset += if (majorVersion == 4) extSize else (4 + extSize)
            if (offset < 0 || offset > limit) return AudioTagInfo()
        }

        var disc: Int? = null
        var track: Int? = null

        while (offset < limit) {
            if (body[offset] == 0.toByte()) break

            if (majorVersion == 2) {
                if (offset + 6 > limit) break
                val frameId = String(body, offset, 3, Charsets.ISO_8859_1)
                val frameSize = readUInt24BE(body, offset + 3)
                offset += 6
                if (frameSize <= 0 || offset + frameSize > limit) break

                when (frameId) {
                    "TPA" -> disc = disc ?: parseId3TextFrame(body, offset, frameSize)?.let(::parseMediaStoreDiscNumber)
                    "TRK" -> track = track ?: parseId3TextFrame(body, offset, frameSize)?.let(::parsePositiveTrackNumber)
                }
                offset += frameSize
            } else {
                if (offset + 10 > limit) break
                val frameId = String(body, offset, 4, Charsets.ISO_8859_1)
                val frameSize = if (majorVersion == 4) {
                    readSynchsafeInt(body, offset + 4)
                } else {
                    readIntBE(body, offset + 4)
                }
                offset += 10
                if (frameSize <= 0 || offset + frameSize > limit) break

                when (frameId) {
                    "TPOS" -> disc = disc ?: parseId3TextFrame(body, offset, frameSize)?.let(::parseMediaStoreDiscNumber)
                    "TRCK" -> track = track ?: parseId3TextFrame(body, offset, frameSize)?.let(::parsePositiveTrackNumber)
                }
                offset += frameSize
            }

            if (disc != null && track != null) break
        }

        return AudioTagInfo(discNumber = disc, trackNumber = track)
    }

    private fun parseId3TextFrame(data: ByteArray, start: Int, length: Int): String? {
        if (length <= 1) return null
        val encoding = data[start].toInt() and 0xFF
        val raw = data.copyOfRange(start + 1, start + length)
        val decoded = when (encoding) {
            0 -> String(raw, Charsets.ISO_8859_1)
            1 -> decodeUtf16WithBom(raw)
            2 -> String(raw, Charsets.UTF_16BE)
            3 -> String(raw, Charsets.UTF_8)
            else -> String(raw, Charsets.UTF_8)
        }
        return decoded.trim('\u0000', ' ', '\r', '\n').takeIf { it.isNotEmpty() }
    }

    private fun decodeUtf16WithBom(bytes: ByteArray): String {
        if (bytes.size >= 2) {
            val b0 = bytes[0].toInt() and 0xFF
            val b1 = bytes[1].toInt() and 0xFF
            if (b0 == 0xFE && b1 == 0xFF) {
                return String(bytes, 2, bytes.size - 2, Charsets.UTF_16BE)
            }
            if (b0 == 0xFF && b1 == 0xFE) {
                return String(bytes, 2, bytes.size - 2, Charsets.UTF_16LE)
            }
        }
        return String(bytes, Charsets.UTF_16)
    }

    private fun parseFlac(header: ByteArray, stream: InputStream): AudioTagInfo {
        val buffered = PrefixedInputStream(header.copyOfRange(4, header.size), stream)
        val blockHeader = ByteArray(4)

        while (true) {
            if (!readFullyOrFalse(buffered, blockHeader, 0, 4)) break
            val isLast = (blockHeader[0].toInt() and 0x80) != 0
            val blockType = blockHeader[0].toInt() and 0x7F
            val blockSize = readUInt24BE(blockHeader, 1)

            if (blockSize < 0) break

            if (blockType == 4 && blockSize <= MAX_TAG_BLOCK_BYTES) {
                val commentBytes = ByteArray(blockSize)
                if (!readFullyOrFalse(buffered, commentBytes, 0, blockSize)) break
                return parseVorbisCommentBlock(commentBytes, 0, commentBytes.size)
            } else {
                if (!skipFully(buffered, blockSize.toLong())) break
            }

            if (isLast) break
        }
        return AudioTagInfo()
    }

    private fun parseOgg(header: ByteArray, stream: InputStream): AudioTagInfo {
        val buffered = PrefixedInputStream(header, stream)
        val pageHeader = ByteArray(27)
        val packetBuffer = ByteArrayOutputStream()
        var pagesRead = 0

        while (pagesRead < 8) {
            if (!readFullyOrFalse(buffered, pageHeader, 0, 27)) break
            if (pageHeader[0] != 'O'.code.toByte() ||
                pageHeader[1] != 'g'.code.toByte() ||
                pageHeader[2] != 'g'.code.toByte() ||
                pageHeader[3] != 'S'.code.toByte()
            ) {
                break
            }
            pagesRead++
            val segmentCount = pageHeader[26].toInt() and 0xFF
            val segmentTable = ByteArray(segmentCount)
            if (!readFullyOrFalse(buffered, segmentTable, 0, segmentCount)) break

            var pagePayloadSize = 0
            for (seg in segmentTable) {
                pagePayloadSize += seg.toInt() and 0xFF
            }
            if (pagePayloadSize > MAX_TAG_BLOCK_BYTES) break

            val pagePayload = ByteArray(pagePayloadSize)
            if (!readFullyOrFalse(buffered, pagePayload, 0, pagePayloadSize)) break

            var segOffset = 0
            for (seg in segmentTable) {
                val lacing = seg.toInt() and 0xFF
                if (packetBuffer.size() + lacing <= MAX_TAG_BLOCK_BYTES) {
                    packetBuffer.write(pagePayload, segOffset, lacing)
                }
                segOffset += lacing
                if (lacing < 255) {
                    val packet = packetBuffer.toByteArray()
                    packetBuffer.reset()
                    parseOggCommentPacket(packet)?.let { return it }
                }
            }
        }
        return AudioTagInfo()
    }

    private fun parseOggCommentPacket(packet: ByteArray): AudioTagInfo? {
        if (packet.size >= 8 &&
            String(packet, 0, 8, Charsets.ISO_8859_1) == "OpusTags"
        ) {
            return parseVorbisCommentBlock(packet, 8, packet.size)
        }
        if (packet.size >= 7 &&
            packet[0] == 3.toByte() &&
            String(packet, 1, 6, Charsets.ISO_8859_1) == "vorbis"
        ) {
            return parseVorbisCommentBlock(packet, 7, packet.size)
        }
        return null
    }

    private fun parseVorbisCommentBlock(
        data: ByteArray,
        startOffset: Int,
        endOffset: Int,
    ): AudioTagInfo {
        var offset = startOffset
        if (offset + 4 > endOffset) return AudioTagInfo()
        val vendorLen = readIntLE(data, offset)
        offset += 4
        if (vendorLen < 0 || offset + vendorLen > endOffset) return AudioTagInfo()
        offset += vendorLen

        if (offset + 4 > endOffset) return AudioTagInfo()
        val commentCount = readIntLE(data, offset)
        offset += 4
        if (commentCount <= 0) return AudioTagInfo()

        var disc: Int? = null
        var track: Int? = null
        val safeCount = commentCount.coerceAtMost(1024)

        for (i in 0 until safeCount) {
            if (offset + 4 > endOffset) break
            val entryLen = readIntLE(data, offset)
            offset += 4
            if (entryLen < 0 || offset + entryLen > endOffset) break
            val entry = String(data, offset, entryLen, Charsets.UTF_8)
            offset += entryLen

            val eqIdx = entry.indexOf('=')
            if (eqIdx <= 0) continue
            val key = entry.substring(0, eqIdx).trim().uppercase()
            val value = entry.substring(eqIdx + 1).trim()

            when (key) {
                "DISCNUMBER", "DISC", "DISC_NUMBER", "TPOS" -> {
                    disc = disc ?: parseMediaStoreDiscNumber(value)
                }
                "TRACKNUMBER", "TRACK", "TRCK" -> {
                    track = track ?: parsePositiveTrackNumber(value)
                }
            }
            if (disc != null && track != null) break
        }
        return AudioTagInfo(discNumber = disc, trackNumber = track)
    }

    private fun parseMp4(header: ByteArray, stream: InputStream): AudioTagInfo {
        val buffered = PrefixedInputStream(header, stream)
        var bytesScanned = 0L
        val boxHeader = ByteArray(8)
        val extSizeBytes = ByteArray(8)

        while (bytesScanned < MAX_MP4_CONTAINER_BYTES) {
            if (!readFullyOrFalse(buffered, boxHeader, 0, 8)) break
            var boxSize = readUInt32BE(boxHeader, 0)
            val boxType = String(boxHeader, 4, 4, Charsets.ISO_8859_1)
            var headerSize = 8L

            if (boxSize == 1L) {
                if (!readFullyOrFalse(buffered, extSizeBytes, 0, 8)) break
                boxSize = readLongBE(extSizeBytes, 0)
                headerSize = 16L
            } else if (boxSize == 0L) {
                break
            }

            if (boxSize < headerSize) break
            val payloadSize = boxSize - headerSize
            bytesScanned += boxSize

            if (boxType == "moov" && payloadSize <= MAX_MP4_CONTAINER_BYTES) {
                val moovBytes = ByteArray(payloadSize.toInt())
                if (!readFullyOrFalse(buffered, moovBytes, 0, moovBytes.size)) break
                return scanMp4ContainerForTags(moovBytes, 0, moovBytes.size, depth = 0)
            } else {
                if (!skipFully(buffered, payloadSize)) break
            }
        }
        return AudioTagInfo()
    }

    private fun scanMp4ContainerForTags(
        data: ByteArray,
        start: Int,
        end: Int,
        depth: Int,
    ): AudioTagInfo {
        if (depth > MAX_MP4_BOX_DEPTH) return AudioTagInfo()
        var offset = start
        var disc: Int? = null
        var track: Int? = null

        while (offset + 8 <= end) {
            var boxSize = readUInt32BE(data, offset)
            val boxType = String(data, offset + 4, 4, Charsets.ISO_8859_1)
            var headerSize = 8
            if (boxSize == 1L && offset + 16 <= end) {
                boxSize = readLongBE(data, offset + 8)
                headerSize = 16
            }
            if (boxSize < headerSize) break
            val boxEnd = (offset + boxSize).coerceAtMost(end.toLong()).toInt()
            val contentStart = offset + headerSize

            when (boxType) {
                "moov", "udta", "ilst" -> {
                    val nested = scanMp4ContainerForTags(data, contentStart, boxEnd, depth + 1)
                    disc = disc ?: nested.discNumber
                    track = track ?: nested.trackNumber
                }
                "meta" -> {
                    // FullBox header is 4 bytes (version + flags), though some writers omit it
                    val fullBoxNested = if (contentStart + 4 <= boxEnd) {
                        scanMp4ContainerForTags(data, contentStart + 4, boxEnd, depth + 1)
                    } else {
                        AudioTagInfo()
                    }
                    val plainNested = if (fullBoxNested.discNumber == null && fullBoxNested.trackNumber == null) {
                        scanMp4ContainerForTags(data, contentStart, boxEnd, depth + 1)
                    } else {
                        AudioTagInfo()
                    }
                    disc = disc ?: fullBoxNested.discNumber ?: plainNested.discNumber
                    track = track ?: fullBoxNested.trackNumber ?: plainNested.trackNumber
                }
                "disk" -> {
                    disc = disc ?: parseMp4DiskOrTrackAtom(data, contentStart, boxEnd, isDisc = true)
                }
                "trkn" -> {
                    track = track ?: parseMp4DiskOrTrackAtom(data, contentStart, boxEnd, isDisc = false)
                }
                "----" -> {
                    val freeform = parseMp4FreeformAtom(data, contentStart, boxEnd)
                    disc = disc ?: freeform.discNumber
                    track = track ?: freeform.trackNumber
                }
            }

            if (disc != null && track != null) break
            if (boxEnd <= offset) break
            offset = boxEnd
        }

        return AudioTagInfo(discNumber = disc, trackNumber = track)
    }

    private fun parseMp4DiskOrTrackAtom(
        data: ByteArray,
        start: Int,
        end: Int,
        isDisc: Boolean,
    ): Int? {
        var offset = start
        while (offset + 8 <= end) {
            val childSize = readUInt32BE(data, offset).toInt()
            val childType = String(data, offset + 4, 4, Charsets.ISO_8859_1)
            if (childSize < 8 || offset + childSize > end) break
            if (childType == "data" && offset + 16 <= offset + childSize) {
                val typeIndicator = readUInt24BE(data, offset + 9)
                val payloadStart = offset + 16
                val payloadEnd = offset + childSize
                val payloadLen = payloadEnd - payloadStart

                if (typeIndicator == 1) {
                    val text = String(data, payloadStart, payloadLen, Charsets.UTF_8)
                    return if (isDisc) parseMediaStoreDiscNumber(text) else parsePositiveTrackNumber(text)
                } else {
                    if (payloadLen >= 4) {
                        val value = readUInt16BE(data, payloadStart + 2)
                        if (value > 0) return value
                    } else if (payloadLen >= 2) {
                        val value = readUInt16BE(data, payloadStart)
                        if (value > 0) return value
                    }
                }
            }
            offset += childSize
        }
        return null
    }

    private fun parseMp4FreeformAtom(data: ByteArray, start: Int, end: Int): AudioTagInfo {
        var offset = start
        var name: String? = null
        var value: String? = null
        while (offset + 8 <= end) {
            val childSize = readUInt32BE(data, offset).toInt()
            val childType = String(data, offset + 4, 4, Charsets.ISO_8859_1)
            if (childSize < 8 || offset + childSize > end) break
            if (childType == "name" && offset + 12 <= offset + childSize) {
                name = String(data, offset + 12, childSize - 12, Charsets.UTF_8).trim().uppercase()
            } else if (childType == "data" && offset + 16 <= offset + childSize) {
                value = String(data, offset + 16, childSize - 16, Charsets.UTF_8).trim()
            }
            offset += childSize
        }
        if (name == null || value.isNullOrBlank()) return AudioTagInfo()
        return when (name) {
            "DISCNUMBER", "DISC", "DISC_NUMBER", "TPOS" -> AudioTagInfo(discNumber = parseMediaStoreDiscNumber(value))
            "TRACKNUMBER", "TRACK", "TRCK" -> AudioTagInfo(trackNumber = parsePositiveTrackNumber(value))
            else -> AudioTagInfo()
        }
    }

    private fun parsePositiveTrackNumber(raw: String): Int? =
        raw.substringBefore('/').trim().toIntOrNull()?.takeIf { it > 0 }

    private fun readUpTo(stream: InputStream, maxBytes: Int): ByteArray {
        val out = ByteArrayOutputStream(minOf(maxBytes, 4096))
        val chunk = ByteArray(minOf(maxBytes, 8192))
        var remaining = maxBytes
        while (remaining > 0) {
            val read = stream.read(chunk, 0, minOf(chunk.size, remaining))
            if (read <= 0) break
            out.write(chunk, 0, read)
            remaining -= read
        }
        return out.toByteArray()
    }

    private fun readFullyOrFalse(
        stream: InputStream,
        buffer: ByteArray,
        offset: Int,
        length: Int,
    ): Boolean {
        var total = 0
        while (total < length) {
            val read = stream.read(buffer, offset + total, length - total)
            if (read < 0) return false
            total += read
        }
        return true
    }

    private fun skipFully(stream: InputStream, count: Long): Boolean {
        var remaining = count
        val scratch = ByteArray(4096)
        while (remaining > 0) {
            val skipped = stream.skip(remaining)
            if (skipped > 0) {
                remaining -= skipped
            } else {
                val read = stream.read(scratch, 0, minOf(scratch.size.toLong(), remaining).toInt())
                if (read < 0) return false
                remaining -= read
            }
        }
        return true
    }

    private fun readSynchsafeInt(b: ByteArray, o: Int): Int =
        ((b[o].toInt() and 0x7F) shl 21) or
            ((b[o + 1].toInt() and 0x7F) shl 14) or
            ((b[o + 2].toInt() and 0x7F) shl 7) or
            (b[o + 3].toInt() and 0x7F)

    private fun readIntBE(b: ByteArray, o: Int): Int =
        ((b[o].toInt() and 0xFF) shl 24) or
            ((b[o + 1].toInt() and 0xFF) shl 16) or
            ((b[o + 2].toInt() and 0xFF) shl 8) or
            (b[o + 3].toInt() and 0xFF)

    private fun readUInt32BE(b: ByteArray, o: Int): Long =
        readIntBE(b, o).toLong() and 0xFFFFFFFFL

    private fun readLongBE(b: ByteArray, o: Int): Long {
        var result = 0L
        for (i in 0 until 8) {
            result = (result shl 8) or (b[o + i].toLong() and 0xFFL)
        }
        return result
    }

    private fun readUInt24BE(b: ByteArray, o: Int): Int =
        ((b[o].toInt() and 0xFF) shl 16) or
            ((b[o + 1].toInt() and 0xFF) shl 8) or
            (b[o + 2].toInt() and 0xFF)

    private fun readUInt16BE(b: ByteArray, o: Int): Int =
        ((b[o].toInt() and 0xFF) shl 8) or (b[o + 1].toInt() and 0xFF)

    private fun readIntLE(b: ByteArray, o: Int): Int =
        (b[o].toInt() and 0xFF) or
            ((b[o + 1].toInt() and 0xFF) shl 8) or
            ((b[o + 2].toInt() and 0xFF) shl 16) or
            ((b[o + 3].toInt() and 0xFF) shl 24)

    private class PrefixedInputStream(
        private val prefix: ByteArray,
        private val delegate: InputStream,
    ) : InputStream() {
        private var pos = 0

        override fun read(): Int {
            if (pos < prefix.size) {
                return prefix[pos++].toInt() and 0xFF
            }
            return delegate.read()
        }

        override fun read(b: ByteArray, off: Int, len: Int): Int {
            if (pos < prefix.size) {
                val copyCount = minOf(len, prefix.size - pos)
                System.arraycopy(prefix, pos, b, off, copyCount)
                pos += copyCount
                return copyCount
            }
            return delegate.read(b, off, len)
        }

        override fun skip(n: Long): Long {
            if (n <= 0) return 0
            if (pos < prefix.size) {
                val skipCount = minOf(n, (prefix.size - pos).toLong()).toInt()
                pos += skipCount
                return skipCount.toLong()
            }
            return delegate.skip(n)
        }
    }
}
