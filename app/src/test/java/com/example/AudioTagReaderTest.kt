package com.example

import com.example.data.repository.AudioTagInfo
import com.example.data.repository.AudioTagReader
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import org.junit.Assert.assertEquals
import org.junit.Test

class AudioTagReaderTest {

    @Test
    fun `parses ID3v2_3 TPOS and TRCK frames`() {
        val frames = ByteArrayOutputStream().apply {
            writeId3v23TextFrame("TRCK", "05/24")
            writeId3v23TextFrame("TPOS", "2/2")
        }.toByteArray()

        val id3 = ByteArrayOutputStream().apply {
            write("ID3".toByteArray(Charsets.ISO_8859_1))
            write(3) // v2.3
            write(0)
            write(0)
            writeSynchsafeInt(frames.size)
            write(frames)
        }.toByteArray()

        val parsed = AudioTagReader.parse(ByteArrayInputStream(id3))
        assertEquals(AudioTagInfo(discNumber = 2, trackNumber = 5), parsed)
    }

    @Test
    fun `parses FLAC vorbis comment DISCNUMBER and TRACKNUMBER`() {
        val commentBlock = buildVorbisCommentPayload(
            listOf("DISCNUMBER=2/2", "TRACKNUMBER=12/26"),
        )
        val flac = ByteArrayOutputStream().apply {
            write("fLaC".toByteArray(Charsets.ISO_8859_1))
            // STREAMINFO block (not last, type 0, len 4 dummy)
            write(0x00)
            writeUInt24BE(4)
            write(byteArrayOf(0, 0, 0, 0))
            // VORBIS_COMMENT block (last = 0x80 | 4 = 0x84)
            write(0x84)
            writeUInt24BE(commentBlock.size)
            write(commentBlock)
        }.toByteArray()

        val parsed = AudioTagReader.parse(ByteArrayInputStream(flac))
        assertEquals(AudioTagInfo(discNumber = 2, trackNumber = 12), parsed)
    }

    @Test
    fun `parses Ogg Opus OpusTags DISCNUMBER and TRACKNUMBER`() {
        val commentPayload = ByteArrayOutputStream().apply {
            write("OpusTags".toByteArray(Charsets.ISO_8859_1))
            write(buildVorbisCommentPayload(listOf("DISC=1", "TRACKNUMBER=3")))
        }.toByteArray()

        val opusPage = ByteArrayOutputStream().apply {
            write("OggS".toByteArray(Charsets.ISO_8859_1))
            write(0) // version
            write(0) // header type
            write(ByteArray(8)) // granule pos
            write(ByteArray(4)) // serial
            write(ByteArray(4)) // seq
            write(ByteArray(4)) // crc
            write(1) // 1 segment
            write(commentPayload.size)
            write(commentPayload)
        }.toByteArray()

        val parsed = AudioTagReader.parse(ByteArrayInputStream(opusPage))
        assertEquals(AudioTagInfo(discNumber = 1, trackNumber = 3), parsed)
    }

    @Test
    fun `parses MP4 M4A disk and trkn atoms`() {
        val diskAtom = buildMp4Box(
            "disk",
            buildMp4DataBox(byteArrayOf(0, 0, 0, 2, 0, 2)), // disc 2 of 2
        )
        val trknAtom = buildMp4Box(
            "trkn",
            buildMp4DataBox(byteArrayOf(0, 0, 0, 7, 0, 26, 0, 0)), // track 7 of 26
        )
        val ilst = buildMp4Box("ilst", trknAtom + diskAtom)
        val meta = buildMp4Box("meta", byteArrayOf(0, 0, 0, 0) + ilst)
        val udta = buildMp4Box("udta", meta)
        val moov = buildMp4Box("moov", udta)
        val ftyp = buildMp4Box("ftyp", "M4A ".toByteArray(Charsets.ISO_8859_1) + byteArrayOf(0, 0, 0, 0))

        val mp4 = ftyp + moov
        val parsed = AudioTagReader.parse(ByteArrayInputStream(mp4))
        assertEquals(AudioTagInfo(discNumber = 2, trackNumber = 7), parsed)
    }

    private fun ByteArrayOutputStream.writeId3v23TextFrame(id: String, value: String) {
        val textBytes = value.toByteArray(Charsets.UTF_8)
        val framePayloadSize = 1 + textBytes.size
        write(id.toByteArray(Charsets.ISO_8859_1))
        writeIntBE(framePayloadSize)
        write(0)
        write(0)
        write(3) // UTF-8
        write(textBytes)
    }

    private fun buildVorbisCommentPayload(entries: List<String>): ByteArray {
        val out = ByteArrayOutputStream()
        val vendor = "Resonance".toByteArray(Charsets.UTF_8)
        out.writeIntLE(vendor.size)
        out.write(vendor)
        out.writeIntLE(entries.size)
        for (entry in entries) {
            val bytes = entry.toByteArray(Charsets.UTF_8)
            out.writeIntLE(bytes.size)
            out.write(bytes)
        }
        return out.toByteArray()
    }

    private fun buildMp4DataBox(payload: ByteArray): ByteArray {
        val body = byteArrayOf(0, 0, 0, 0, 0, 0, 0, 0) + payload
        return buildMp4Box("data", body)
    }

    private fun buildMp4Box(type: String, body: ByteArray): ByteArray {
        val out = ByteArrayOutputStream()
        out.writeIntBE(8 + body.size)
        out.write(type.toByteArray(Charsets.ISO_8859_1))
        out.write(body)
        return out.toByteArray()
    }

    private fun ByteArrayOutputStream.writeSynchsafeInt(value: Int) {
        write((value shr 21) and 0x7F)
        write((value shr 14) and 0x7F)
        write((value shr 7) and 0x7F)
        write(value and 0x7F)
    }

    private fun ByteArrayOutputStream.writeUInt24BE(value: Int) {
        write((value shr 16) and 0xFF)
        write((value shr 8) and 0xFF)
        write(value and 0xFF)
    }

    private fun ByteArrayOutputStream.writeIntBE(value: Int) {
        write((value shr 24) and 0xFF)
        write((value shr 16) and 0xFF)
        write((value shr 8) and 0xFF)
        write(value and 0xFF)
    }

    private fun ByteArrayOutputStream.writeIntLE(value: Int) {
        write(value and 0xFF)
        write((value shr 8) and 0xFF)
        write((value shr 16) and 0xFF)
        write((value shr 24) and 0xFF)
    }
}
