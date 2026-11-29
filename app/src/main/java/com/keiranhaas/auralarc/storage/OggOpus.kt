package com.keiranhaas.auralarc.storage

import java.io.BufferedOutputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.OutputStream
import java.io.RandomAccessFile
import java.nio.channels.FileChannel
import java.util.Base64

internal object OggOpus {

    fun readTags(
        ch: FileChannel
    ): CustomTags? {
        return readOpusTags(ch)
    }

    fun readArtwork(
        ch: FileChannel
    ): CustomArtwork? {
        val packet = readOpusTagPacket(ch)
            ?: return null

        return OpusTagsPacket.parse(packet)
            ?.artwork()
    }

    fun rewrite(
        source: File,
        target: File,
        tags: CustomTags?,
        artwork: CustomArtwork?
    ) {
        rewriteOpus(source, target, tags, artwork)
    }

    fun validate(
        ch: FileChannel
    ) {
        var position = 0L
        var expected = 0
        var serial: Int? = null

        while (position < ch.size()) {
            val page = readPage(ch, position)
                ?: throw IOException("The Ogg stream is damaged.")

            if (serial == null) {
                serial = page.serial
            }

            if (page.serial == serial) {
                if (page.sequence != expected) {
                    throw IOException("The Ogg page order is wrong.")
                }

                val copy = page.header.copyOf()

                val stored = readU32(copy, 22, true).toInt()

                ByteArray(4).copyInto(copy, 22)

                if (crcUpdate(crcUpdate(0, copy), page.body) != stored) {
                    throw IOException("An Ogg page checksum is wrong.")
                }

                expected += 1
            }

            position = page.next
        }
    }

    private class OggPage(
        val header: ByteArray,
        val body: ByteArray,
        val next: Long
    ) {
        val serial: Int
            get() = readU32(header, 14, true).toInt()

        val sequence: Int
            get() = readU32(header, 18, true).toInt()

        val segments: ByteArray
            get() = header.copyOfRange(27, header.size)
    }

    private fun readPage(
        ch: FileChannel,
        position: Long
    ): OggPage? {
        val fixed = ch.readAt(position, 27)

        if (fixed.size < 27 ||
            String(fixed, 0, 4, LATIN1) != "OggS"
        ) {
            return null
        }

        val segmentCount = fixed[26].toInt() and 0xFF

        val header = ch.readAt(position, 27 + segmentCount)

        if (header.size < 27 + segmentCount) {
            return null
        }

        var bodyLength = 0

        for (index in 0 until segmentCount) {
            bodyLength += header[27 + index].toInt() and 0xFF
        }

        val body = ch.readAt(position + header.size, bodyLength)

        if (body.size < bodyLength) {
            return null
        }

        return OggPage(
            header,
            body,
            position + header.size + bodyLength
        )
    }

    private fun readOpusTagPacket(
        ch: FileChannel
    ): ByteArray? {
        val first = readPage(ch, 0) ?: return null

        if (!String(first.body, LATIN1).startsWith("OpusHead")) {
            return null
        }

        var position = first.next
        val packet = ByteArrayOutputStream()

        while (true) {
            val page = readPage(ch, position)
                ?: return null

            if (page.serial != first.serial) {
                return null
            }

            packet.write(page.body)

            if (packet.size() > 32 * 1024 * 1024) {
                return null
            }

            position = page.next

            val ended = page.segments.indexOfFirst {
                (it.toInt() and 0xFF) < 255
            }

            if (ended >= 0) {
                return packet.toByteArray()
            }
        }
    }

    private fun readOpusTags(
        ch: FileChannel
    ): CustomTags? {
        val packet = readOpusTagPacket(ch) ?: return null

        return OpusTagsPacket.parse(packet)
            ?.fields()
            ?.takeUnless { it.isEmpty }
    }

    private class OpusTagsPacket(
        val vendor: ByteArray,
        val comments: MutableList<ByteArray>
    ) {

        fun keyOf(
            comment: ByteArray
        ): String {
            val equals = comment.indexOf('='.code.toByte())

            if (equals < 0) {
                return ""
            }

            return String(comment, 0, equals, LATIN1).uppercase()
        }

        fun valuesOf(
            vararg keys: String
        ): List<String> {
            val wanted = keys.toSet()

            return comments
                .filter { keyOf(it) in wanted }
                .map {
                    val equals = it.indexOf('='.code.toByte())

                    String(
                        it,
                        equals + 1,
                        it.size - equals - 1,
                        Charsets.UTF_8
                    ).trim()
                }
                .filter { it.isNotEmpty() }
        }

        fun fields(): CustomTags {
            return CustomTags(
                title = valuesOf("TITLE").joinToString("; "),
                artist = valuesOf("ARTIST").joinToString("; "),
                album = valuesOf("ALBUM").joinToString("; "),
                albumArtist = valuesOf(
                    "ALBUMARTIST",
                    "ALBUM ARTIST"
                ).joinToString("; "),
                genre = valuesOf("GENRE").joinToString("; "),
                year = valuesOf("DATE", "YEAR")
                    .firstNotNullOfOrNull { leadingYear(it) },
                trackNumber = valuesOf("TRACKNUMBER")
                    .firstNotNullOfOrNull { leadingNumber(it) },
                discNumber = valuesOf("DISCNUMBER")
                    .firstNotNullOfOrNull { leadingNumber(it) }
            )
        }

        fun replaceText(
            keys: List<String>,
            writeKey: String,
            newValue: String,
            oldValue: String
        ) {
            if (newValue.trim() == oldValue.trim()) {
                return
            }

            comments.removeAll { keyOf(it) in keys }

            if (newValue.isNotBlank()) {
                comments.add(
                    "$writeKey=${newValue.trim()}"
                        .toByteArray(Charsets.UTF_8)
                )
            }
        }

        fun applyTags(
            tags: CustomTags
        ) {
            val old = fields()

            replaceText(listOf("TITLE"), "TITLE", tags.title, old.title)
            replaceText(listOf("ARTIST"), "ARTIST", tags.artist, old.artist)
            replaceText(listOf("ALBUM"), "ALBUM", tags.album, old.album)

            replaceText(
                listOf("ALBUMARTIST", "ALBUM ARTIST"),
                "ALBUMARTIST",
                tags.albumArtist,
                old.albumArtist
            )

            replaceText(listOf("GENRE"), "GENRE", tags.genre, old.genre)

            replaceText(
                listOf("DATE", "YEAR"),
                "DATE",
                tags.year?.toString().orEmpty(),
                old.year?.toString().orEmpty()
            )

            replaceText(
                listOf("TRACKNUMBER"),
                "TRACKNUMBER",
                tags.trackNumber?.toString().orEmpty(),
                old.trackNumber?.toString().orEmpty()
            )

            replaceText(
                listOf("DISCNUMBER"),
                "DISCNUMBER",
                tags.discNumber?.toString().orEmpty(),
                old.discNumber?.toString().orEmpty()
            )
        }

        fun applyArtwork(
            artwork: CustomArtwork
        ) {
            comments.removeAll {
                keyOf(it) == "METADATA_BLOCK_PICTURE"
            }

            val mime = artwork.mimeType.toByteArray(LATIN1)

            val block = ByteArrayOutputStream()

            fun putInt(value: Int) {
                block.write(u32Bytes(value.toLong(), false))
            }

            putInt(3)
            putInt(mime.size)
            block.write(mime)
            putInt(0)
            putInt(artwork.width)
            putInt(artwork.height)
            putInt(0)
            putInt(0)
            putInt(artwork.data.size)
            block.write(artwork.data)

            val encoded = Base64.getEncoder()
                .encodeToString(block.toByteArray())

            comments.add(
                "METADATA_BLOCK_PICTURE=$encoded".toByteArray(LATIN1)
            )
        }

        fun artwork(): CustomArtwork? {
            val encoded = comments
                .filter { keyOf(it) == "METADATA_BLOCK_PICTURE" }
                .map {
                    val equals = it.indexOf('='.code.toByte())

                    String(it, equals + 1, it.size - equals - 1, LATIN1)
                }

            for (value in encoded) {
                try {
                    val block = Base64.getDecoder().decode(value)

                    var position = 4

                    fun int(): Int {
                        val result = readU32(block, position, false).toInt()
                        position += 4
                        return result
                    }

                    val mimeLength = int()
                    val mime = String(block, position, mimeLength, LATIN1)
                    position += mimeLength

                    val descriptionLength = int()
                    position += descriptionLength

                    val width = int()
                    val height = int()
                    int()
                    int()

                    val dataLength = int()

                    return CustomArtwork(
                        block.copyOfRange(position, position + dataLength),
                        mime,
                        width,
                        height
                    )
                } catch (_: Exception) {
                }
            }

            return null
        }

        fun build(): ByteArray {
            val out = ByteArrayOutputStream()

            out.write("OpusTags".toByteArray(LATIN1))
            out.write(u32Bytes(vendor.size.toLong(), true))
            out.write(vendor)
            out.write(u32Bytes(comments.size.toLong(), true))

            for (comment in comments) {
                out.write(u32Bytes(comment.size.toLong(), true))
                out.write(comment)
            }

            return out.toByteArray()
        }

        companion object {

            fun parse(
                packet: ByteArray
            ): OpusTagsPacket? {
                if (packet.size < 16 ||
                    String(packet, 0, 8, Charsets.ISO_8859_1) != "OpusTags"
                ) {
                    return null
                }

                var position = 8

                val vendorLength = readU32(packet, position, true).toInt()
                position += 4

                if (vendorLength < 0 || position + vendorLength + 4 > packet.size) {
                    return null
                }

                val vendor = packet.copyOfRange(position, position + vendorLength)
                position += vendorLength

                val count = readU32(packet, position, true)
                position += 4

                val comments = ArrayList<ByteArray>()

                var index = 0L

                while (index < count && position + 4 <= packet.size) {
                    val length = readU32(packet, position, true)
                    position += 4

                    if (length < 0 || position + length > packet.size) {
                        break
                    }

                    comments.add(
                        packet.copyOfRange(position, position + length.toInt())
                    )

                    position += length.toInt()
                    index += 1
                }

                return OpusTagsPacket(vendor, comments)
            }
        }
    }

    private val crcTable = IntArray(256).also { table ->
        for (index in 0 until 256) {
            var value = index shl 24

            repeat(8) {
                value = if (value and Int.MIN_VALUE != 0) {
                    (value shl 1) xor 0x04C11DB7
                } else {
                    value shl 1
                }
            }

            table[index] = value
        }
    }

    private fun crcUpdate(
        crc: Int,
        data: ByteArray
    ): Int {
        var value = crc

        for (byte in data) {
            value = (value shl 8) xor
                    crcTable[((value ushr 24) xor (byte.toInt() and 0xFF)) and 0xFF]
        }

        return value
    }

    private fun writePage(
        out: OutputStream,
        headerType: Int,
        granule: ByteArray,
        serial: ByteArray,
        sequence: Int,
        segments: ByteArray,
        body: ByteArray
    ) {
        val header = ByteArray(27 + segments.size)

        "OggS".toByteArray(LATIN1).copyInto(header, 0)

        header[5] = headerType.toByte()

        granule.copyInto(header, 6)
        serial.copyInto(header, 14)

        u32Bytes(sequence.toLong() and 0xFFFFFFFFL, true).copyInto(header, 18)

        header[26] = segments.size.toByte()

        segments.copyInto(header, 27)

        val crc = crcUpdate(crcUpdate(0, header), body)

        u32Bytes(crc.toLong() and 0xFFFFFFFFL, true).copyInto(header, 22)

        out.write(header)
        out.write(body)
    }

    private fun rewriteOpus(
        source: File,
        target: File,
        tags: CustomTags?,
        artwork: CustomArtwork?
    ) {
        RandomAccessFile(source, "r").use { raf ->
            val ch = raf.channel

            val first = readPage(ch, 0)
                ?: throw IOException("This is not a valid Ogg file.")

            if (!String(first.body, LATIN1).startsWith("OpusHead")) {
                throw IOException("This is not an Opus stream.")
            }

            var position = first.next
            val packetBytes = ByteArrayOutputStream()
            var oldPageCount = 0

            while (true) {
                val page = readPage(ch, position)
                    ?: throw IOException("The Opus tag header is truncated.")

                if (page.serial != first.serial) {
                    throw IOException("Unexpected Ogg stream layout.")
                }

                packetBytes.write(page.body)

                oldPageCount += 1
                position = page.next

                val segments = page.segments

                val ended = segments.indexOfFirst {
                    (it.toInt() and 0xFF) < 255
                }

                if (ended >= 0) {
                    if (ended != segments.size - 1) {
                        throw IOException(
                            "The Opus tag header shares a page with audio."
                        )
                    }

                    break
                }
            }

            val packet = OpusTagsPacket.parse(packetBytes.toByteArray())
                ?: throw IOException("The Opus tag header is invalid.")

            if (tags != null) {
                packet.applyTags(tags)
            }

            if (artwork != null) {
                packet.applyArtwork(artwork)
            }

            val newPacket = packet.build()

            val serialBytes = first.header.copyOfRange(14, 18)

            BufferedOutputStream(
                FileOutputStream(target),
                64 * 1024
            ).use { out ->
                out.write(first.header)
                out.write(first.body)

                val lacing = ArrayList<Int>()

                var remaining = newPacket.size

                while (remaining >= 255) {
                    lacing.add(255)
                    remaining -= 255
                }

                lacing.add(remaining)

                var lacingIndex = 0
                var bodyOffset = 0
                var sequence = 1
                var continued = false

                while (lacingIndex < lacing.size) {
                    val take = minOf(255, lacing.size - lacingIndex)

                    val pageLacing = lacing.subList(
                        lacingIndex,
                        lacingIndex + take
                    )

                    val bodyLength = pageLacing.sum()

                    val isLast = lacingIndex + take == lacing.size

                    writePage(
                        out = out,
                        headerType = if (continued) 1 else 0,
                        granule = ByteArray(8) {
                            if (isLast) 0 else 0xFF.toByte()
                        },
                        serial = serialBytes,
                        sequence = sequence,
                        segments = ByteArray(take) { pageLacing[it].toByte() },
                        body = newPacket.copyOfRange(
                            bodyOffset,
                            bodyOffset + bodyLength
                        )
                    )

                    bodyOffset += bodyLength
                    lacingIndex += take
                    sequence += 1
                    continued = true
                }

                val delta = (sequence - 1) - oldPageCount

                while (true) {
                    val page = readPage(ch, position) ?: break

                    position = page.next

                    if (delta == 0 || page.serial != first.serial) {
                        out.write(page.header)
                        out.write(page.body)
                    } else {
                        val header = page.header.copyOf()

                        u32Bytes(
                            (page.sequence + delta).toLong() and 0xFFFFFFFFL,
                            true
                        ).copyInto(header, 18)

                        ByteArray(4).copyInto(header, 22)

                        val crc = crcUpdate(crcUpdate(0, header), page.body)

                        u32Bytes(
                            crc.toLong() and 0xFFFFFFFFL,
                            true
                        ).copyInto(header, 22)

                        out.write(header)
                        out.write(page.body)
                    }
                }

                out.flush()
            }
        }
    }
}