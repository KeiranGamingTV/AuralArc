package com.keiranhaas.auralarc.storage

import java.io.ByteArrayOutputStream
import java.nio.channels.FileChannel

internal object Id3 {

    class Frame(
        val id: String,
        val flags: Int,
        val data: ByteArray
    )

    class Tag(
        var version: Int,
        val frames: MutableList<Frame>
    )

    private val genres = listOf(
        "Blues", "Classic Rock", "Country", "Dance", "Disco", "Funk",
        "Grunge", "Hip-Hop", "Jazz", "Metal", "New Age", "Oldies",
        "Other", "Pop", "R&B", "Rap", "Reggae", "Rock", "Techno",
        "Industrial", "Alternative", "Ska", "Death Metal", "Pranks",
        "Soundtrack", "Euro-Techno", "Ambient", "Trip-Hop", "Vocal",
        "Jazz+Funk", "Fusion", "Trance", "Classical", "Instrumental",
        "Acid", "House", "Game", "Sound Clip", "Gospel", "Noise",
        "Alternative Rock", "Bass", "Soul", "Punk", "Space",
        "Meditative", "Instrumental Pop", "Instrumental Rock", "Ethnic",
        "Gothic", "Darkwave", "Techno-Industrial", "Electronic",
        "Pop-Folk", "Eurodance", "Dream", "Southern Rock", "Comedy",
        "Cult", "Gangsta", "Top 40", "Christian Rap", "Pop/Funk",
        "Jungle", "Native American", "Cabaret", "New Wave",
        "Psychadelic", "Rave", "Showtunes", "Trailer", "Lo-Fi",
        "Tribal", "Acid Punk", "Acid Jazz", "Polka", "Retro",
        "Musical", "Rock & Roll", "Hard Rock"
    )

    private val v22Ids = mapOf(
        "TT2" to "TIT2",
        "TP1" to "TPE1",
        "TAL" to "TALB",
        "TP2" to "TPE2",
        "TCO" to "TCON",
        "TYE" to "TYER",
        "TRK" to "TRCK",
        "TPA" to "TPOS",
        "ULT" to "USLT",
        "COM" to "COMM"
    )

    private val dateIds = setOf("TDRC", "TYER", "TDAT", "TIME", "TRDA")

    fun syncsafe(
        bytes: ByteArray,
        offset: Int
    ): Int {
        return ((bytes[offset].toInt() and 0x7F) shl 21) or
                ((bytes[offset + 1].toInt() and 0x7F) shl 14) or
                ((bytes[offset + 2].toInt() and 0x7F) shl 7) or
                (bytes[offset + 3].toInt() and 0x7F)
    }

    private fun syncsafeBytes(
        value: Int
    ): ByteArray {
        return byteArrayOf(
            ((value shr 21) and 0x7F).toByte(),
            ((value shr 14) and 0x7F).toByte(),
            ((value shr 7) and 0x7F).toByte(),
            (value and 0x7F).toByte()
        )
    }

    fun totalLength(
        head: ByteArray
    ): Int {
        if (head.size < 10 ||
            head[0] != 'I'.code.toByte() ||
            head[1] != 'D'.code.toByte() ||
            head[2] != '3'.code.toByte()
        ) {
            return -1
        }

        val version = head[3].toInt()

        if (version !in 2..4) {
            return -1
        }

        for (index in 6 until 10) {
            if (head[index].toInt() and 0x80 != 0) {
                return -1
            }
        }

        val footer = if (
            version == 4 && (head[5].toInt() and 0x10) != 0
        ) {
            10
        } else {
            0
        }

        return 10 + syncsafe(head, 6) + footer
    }

    private fun parseFrames(
        fetch: (Int, Int) -> ByteArray,
        bodyLength: Int,
        version: Int,
        flags: Int,
        want: (String) -> Boolean
    ): MutableList<Frame> {
        val frames = ArrayList<Frame>()

        var position = 0

        if (flags and 0x40 != 0) {
            val head = fetch(0, 4)

            if (head.size < 4) {
                return frames
            }

            position = if (version == 4) {
                syncsafe(head, 0)
            } else {
                readU32(head, 0, false).toInt() + 4
            }
        }

        val idLength = if (version == 2) 3 else 4
        val headerLength = if (version == 2) 6 else 10

        while (position + headerLength <= bodyLength) {
            val header = fetch(position, headerLength)

            if (header.size < headerLength || header[0].toInt() == 0) {
                break
            }

            val rawId = String(header, 0, idLength, Charsets.ISO_8859_1)

            if (!rawId.all { it in 'A'..'Z' || it in '0'..'9' }) {
                break
            }

            val size = when (version) {
                2 -> ((header[3].toInt() and 0xFF) shl 16) or
                        ((header[4].toInt() and 0xFF) shl 8) or
                        (header[5].toInt() and 0xFF)

                3 -> readU32(header, 4, false).toInt()
                else -> syncsafe(header, 4)
            }

            val frameFlags = if (version == 2) {
                0
            } else {
                ((header[8].toInt() and 0xFF) shl 8) or
                        (header[9].toInt() and 0xFF)
            }

            if (size < 0 || position + headerLength + size > bodyLength) {
                break
            }

            val id = if (version == 2) v22Ids[rawId] else rawId

            if (id != null) {
                val data = if (want(id)) {
                    fetch(position + headerLength, size)
                } else {
                    ByteArray(0)
                }

                frames.add(Frame(id, frameFlags, data))
            }

            position += headerLength + size
        }

        return frames
    }

    private fun deunsync(
        data: ByteArray
    ): ByteArray {
        val out = ByteArrayOutputStream(data.size)

        var index = 0

        while (index < data.size) {
            out.write(data[index].toInt())

            if (data[index] == 0xFF.toByte() &&
                index + 1 < data.size &&
                data[index + 1] == 0.toByte()
            ) {
                index += 1
            }

            index += 1
        }

        return out.toByteArray()
    }

    fun parseBytes(
        bytes: ByteArray,
        want: (String) -> Boolean
    ): Tag? {
        val total = totalLength(bytes)

        if (total < 0) {
            return null
        }

        val version = bytes[3].toInt()
        val flags = bytes[5].toInt() and 0xFF

        var bodyLength = syncsafe(bytes, 6)

        bodyLength = minOf(bodyLength, bytes.size - 10)

        val body = if (flags and 0x80 != 0 && version <= 3) {
            deunsync(bytes.copyOfRange(10, 10 + bodyLength))
        } else {
            bytes.copyOfRange(10, 10 + bodyLength)
        }

        val frames = parseFrames(
            fetch = { position, length ->
                if (position + length > body.size) {
                    ByteArray(0)
                } else {
                    body.copyOfRange(position, position + length)
                }
            },
            bodyLength = body.size,
            version = version,
            flags = flags,
            want = want
        )

        return Tag(if (version == 2) 3 else version, frames)
    }

    fun readFields(
        ch: FileChannel,
        start: Long,
        available: Long
    ): CustomTags? {
        val head = ch.readAt(start, 10)

        val total = totalLength(head)

        if (total < 0) {
            return null
        }

        val version = head[3].toInt()
        val flags = head[5].toInt() and 0xFF

        val bodyLength = minOf(
            syncsafe(head, 6).toLong(),
            available - 10
        ).toInt()

        if (bodyLength <= 0) {
            return null
        }

        val frames: List<Frame> = if (
            flags and 0x80 != 0 && version <= 3
        ) {
            val bytes = ch.readAt(start, 10 + bodyLength)

            parseBytes(bytes) { it.startsWith("T") }?.frames
                ?: return null
        } else {
            parseFrames(
                fetch = { position, length ->
                    ch.readAt(start + 10 + position, length)
                },
                bodyLength = bodyLength,
                version = version,
                flags = flags,
                want = { it.startsWith("T") }
            )
        }

        return fieldsOf(Tag(version, frames.toMutableList()))
    }

    private fun frameText(
        frame: Frame
    ): List<String> {
        val data = frame.data

        var offset = 0

        if (!frame.id.startsWith("T") || data.isEmpty()) {
            return emptyList()
        }

        return try {
            if (frame.flags and 0x0001 != 0) {
                offset = 4
            }

            if (data.size <= offset) {
                return emptyList()
            }

            val encoding = data[offset].toInt()

            val body = data.copyOfRange(offset + 1, data.size)

            val text = when (encoding) {
                1 -> String(body, Charsets.UTF_16)
                2 -> String(body, Charsets.UTF_16BE)
                3 -> String(body, Charsets.UTF_8)
                else -> String(body, Charsets.ISO_8859_1)
            }

            text.split('\u0000')
                .map { it.trim() }
                .filter { it.isNotEmpty() }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun decodeGenre(
        entries: List<String>
    ): String {
        val names = ArrayList<String>()

        for (entry in entries) {
            var rest = entry.trim()

            while (true) {
                val match = Regex("^\\((\\d{1,3})\\)").find(rest)
                    ?: break

                rest = rest.substring(match.value.length)

                if (rest.isEmpty() || rest.startsWith("(")) {
                    genres.getOrNull(
                        match.groupValues[1].toInt()
                    )?.let { names.add(it) }
                }
            }

            if (rest.isNotBlank()) {
                val number = rest.trim().toIntOrNull()

                if (number != null) {
                    genres.getOrNull(number)?.let { names.add(it) }
                } else {
                    names.add(rest.trim())
                }
            }
        }

        return names.distinct().joinToString("; ")
    }

    fun fieldsOf(
        tag: Tag
    ): CustomTags {
        fun text(id: String): String {
            return tag.frames
                .filter { it.id == id }
                .flatMap { frameText(it) }
                .joinToString("; ")
        }

        val yearText = text("TDRC").ifBlank { text("TYER") }

        return CustomTags(
            title = text("TIT2"),
            artist = text("TPE1"),
            album = text("TALB"),
            albumArtist = text("TPE2"),
            genre = decodeGenre(
                tag.frames
                    .filter { it.id == "TCON" }
                    .flatMap { frameText(it) }
            ),
            year = leadingYear(yearText),
            trackNumber = leadingNumber(text("TRCK")),
            discNumber = leadingNumber(text("TPOS"))
        )
    }

    private fun textFrame(
        version: Int,
        id: String,
        value: String
    ): Frame {
        val data = when {
            version >= 4 ->
                byteArrayOf(3) + value.toByteArray(Charsets.UTF_8)

            value.all { it.code <= 0xFF } ->
                byteArrayOf(0) + value.toByteArray(Charsets.ISO_8859_1)

            else ->
                byteArrayOf(1, 0xFF.toByte(), 0xFE.toByte()) +
                        value.toByteArray(Charsets.UTF_16LE)
        }

        return Frame(id, 0, data)
    }

    private fun setText(
        tag: Tag,
        id: String,
        newValue: String,
        oldValue: String
    ) {
        if (newValue.trim() == oldValue.trim()) {
            return
        }

        tag.frames.removeAll { it.id == id }

        if (newValue.isNotBlank()) {
            tag.frames.add(textFrame(tag.version, id, newValue.trim()))
        }
    }

    private fun setNumber(
        tag: Tag,
        id: String,
        newValue: Int?,
        oldValue: Int?
    ) {
        if (newValue == oldValue) {
            return
        }

        tag.frames.removeAll { it.id == id }

        if (newValue != null) {
            tag.frames.add(textFrame(tag.version, id, newValue.toString()))
        }
    }

    fun edit(
        existing: ByteArray?,
        tags: CustomTags?,
        artwork: CustomArtwork?,
        defaultVersion: Int
    ): ByteArray {
        val tag = existing?.let { parseBytes(it) { true } }
            ?: Tag(defaultVersion, ArrayList())

        if (tags != null) {
            val old = fieldsOf(tag)

            setText(tag, "TIT2", tags.title, old.title)
            setText(tag, "TPE1", tags.artist, old.artist)
            setText(tag, "TALB", tags.album, old.album)
            setText(tag, "TPE2", tags.albumArtist, old.albumArtist)
            setText(tag, "TCON", tags.genre, old.genre)

            if (tags.year != old.year) {
                tag.frames.removeAll { it.id in dateIds }

                if (tags.year != null) {
                    tag.frames.add(
                        textFrame(
                            tag.version,
                            if (tag.version >= 4) "TDRC" else "TYER",
                            tags.year.toString()
                        )
                    )
                }
            }

            setNumber(tag, "TRCK", tags.trackNumber, old.trackNumber)
            setNumber(tag, "TPOS", tags.discNumber, old.discNumber)
        }

        if (artwork != null) {
            tag.frames.removeAll { it.id == "APIC" }

            val data = ByteArrayOutputStream()

            data.write(0)
            data.write(artwork.mimeType.toByteArray(LATIN1_CS))
            data.write(0)
            data.write(3)
            data.write(0)
            data.write(artwork.data)

            tag.frames.add(Frame("APIC", 0, data.toByteArray()))
        }

        return build(tag)
    }

    private val LATIN1_CS = Charsets.ISO_8859_1

    fun build(
        tag: Tag
    ): ByteArray {
        if (tag.frames.isEmpty()) {
            return ByteArray(0)
        }

        val body = ByteArrayOutputStream()

        for (frame in tag.frames) {
            body.write(frame.id.toByteArray(LATIN1_CS))

            body.write(
                if (tag.version >= 4) {
                    syncsafeBytes(frame.data.size)
                } else {
                    u32Bytes(frame.data.size.toLong(), false)
                }
            )

            body.write((frame.flags shr 8) and 0xFF)
            body.write(frame.flags and 0xFF)
            body.write(frame.data)
        }

        val out = ByteArrayOutputStream()

        out.write("ID3".toByteArray(LATIN1_CS))
        out.write(tag.version)
        out.write(0)
        out.write(0)
        out.write(syncsafeBytes(body.size()))
        out.write(body.toByteArray())

        return out.toByteArray()
    }

    fun artworkOf(
        bytes: ByteArray
    ): CustomArtwork? {
        val tag = parseBytes(bytes) { it == "APIC" }
            ?: return null

        val frames = tag.frames.filter { it.id == "APIC" }

        var best: CustomArtwork? = null

        for (frame in frames) {
            try {
                val data = frame.data

                val encoding = data[0].toInt()

                var position = 1

                val mimeEnd = data.indexOf(0.toByte(), position)

                val mime = String(
                    data,
                    position,
                    mimeEnd - position,
                    LATIN1_CS
                )

                position = mimeEnd + 1

                val pictureType = data[position].toInt()

                position += 1

                if (encoding == 1 || encoding == 2) {
                    while (position + 1 < data.size &&
                        !(data[position] == 0.toByte() &&
                                data[position + 1] == 0.toByte())
                    ) {
                        position += 2
                    }

                    position += 2
                } else {
                    position = data.indexOf(0.toByte(), position) + 1
                }

                val picture = CustomArtwork(
                    data.copyOfRange(position, data.size),
                    mime.ifBlank { "image/jpeg" },
                    0,
                    0
                )

                if (best == null || pictureType == 3) {
                    best = picture
                }

                if (pictureType == 3) {
                    break
                }
            } catch (_: Exception) {
            }
        }

        return best
    }

    private fun ByteArray.indexOf(
        value: Byte,
        from: Int
    ): Int {
        for (index in from until size) {
            if (this[index] == value) {
                return index
            }
        }

        return -1
    }
}