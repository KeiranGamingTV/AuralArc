package com.keiranhaas.auralarc.storage

import java.io.BufferedOutputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.OutputStream
import java.io.RandomAccessFile
import java.nio.channels.FileChannel

enum class AudioContainer {
    WAV,
    AIFF,
    OPUS,
    AAC,
    MP4,
    OGG_VORBIS,
    FLAC,
    MP3,
    WMA,
    AMR,
    UNKNOWN
}

data class CustomTags(
    val title: String = "",
    val artist: String = "",
    val album: String = "",
    val albumArtist: String = "",
    val genre: String = "",
    val year: Int? = null,
    val trackNumber: Int? = null,
    val discNumber: Int? = null
) {
    val isEmpty: Boolean
        get() = title.isBlank() &&
                artist.isBlank() &&
                album.isBlank() &&
                albumArtist.isBlank() &&
                genre.isBlank() &&
                year == null &&
                trackNumber == null &&
                discNumber == null
}

class CustomArtwork(
    val data: ByteArray,
    val mimeType: String,
    val width: Int,
    val height: Int
)

object CustomTagIO {

    fun isCustomContainer(
        container: AudioContainer
    ): Boolean {
        return container == AudioContainer.WAV ||
                container == AudioContainer.AIFF ||
                container == AudioContainer.OPUS ||
                container == AudioContainer.AAC
    }

    fun sniff(
        file: File
    ): AudioContainer {
        return RandomAccessFile(file, "r").use { raf ->
            sniff(raf.channel)
        }
    }

    fun sniff(
        ch: FileChannel
    ): AudioContainer {
        val head = ch.readAt(0, 16)

        if (head.size < 4) {
            return AudioContainer.UNKNOWN
        }

        fun ascii(offset: Int, length: Int): String {
            if (offset + length > head.size) {
                return ""
            }

            return String(head, offset, length, LATIN1)
        }

        return when {
            ascii(0, 4) == "RIFF" &&
                    ascii(8, 4) == "WAVE" -> AudioContainer.WAV

            ascii(0, 4) == "FORM" &&
                    (ascii(8, 4) == "AIFF" ||
                            ascii(8, 4) == "AIFC") -> AudioContainer.AIFF

            ascii(0, 4) == "fLaC" -> AudioContainer.FLAC

            ascii(0, 4) == "OggS" -> sniffOgg(ch)

            ascii(4, 4) == "ftyp" -> AudioContainer.MP4

            head[0] == 0x30.toByte() &&
                    head[1] == 0x26.toByte() &&
                    head[2] == 0xB2.toByte() &&
                    head[3] == 0x75.toByte() -> AudioContainer.WMA

            ascii(0, 5) == "#!AMR" -> AudioContainer.AMR

            else -> sniffFrames(ch)
        }
    }

    private fun sniffOgg(
        ch: FileChannel
    ): AudioContainer {
        val header = ch.readAt(0, 27)

        if (header.size < 27) {
            return AudioContainer.UNKNOWN
        }

        val segmentCount = header[26].toInt() and 0xFF

        val first = ch.readAt(27L + segmentCount, 8)

        val text = String(first, LATIN1)

        return when {
            text.startsWith("OpusHead") -> AudioContainer.OPUS
            first.size >= 7 &&
                    first[0] == 1.toByte() &&
                    String(first, 1, 6, LATIN1) == "vorbis" ->
                AudioContainer.OGG_VORBIS

            else -> AudioContainer.UNKNOWN
        }
    }

    private fun sniffFrames(
        ch: FileChannel
    ): AudioContainer {
        var position = 0L

        repeat(4) {
            val head = ch.readAt(position, 10)

            val length = Id3.totalLength(head)

            if (length < 0) {
                return@repeat
            }

            position += length
        }

        val window = ch.readAt(position, 4096)

        for (index in 0 until window.size - 1) {
            val first = window[index].toInt() and 0xFF
            val second = window[index + 1].toInt() and 0xFF

            if (first == 0xFF && (second and 0xE0) == 0xE0) {
                return if ((second and 0x06) == 0) {
                    AudioContainer.AAC
                } else {
                    AudioContainer.MP3
                }
            }

            if (first == 0x66 &&
                String(window, index, 4, LATIN1) == "fLaC"
            ) {
                return AudioContainer.FLAC
            }
        }

        return AudioContainer.UNKNOWN
    }

    fun readTags(
        ch: FileChannel
    ): CustomTags? {
        return try {
            when (sniff(ch)) {
                AudioContainer.WAV -> readRiffTags(ch)
                AudioContainer.AIFF -> readAiffTags(ch)
                AudioContainer.AAC -> readAacTags(ch)
                AudioContainer.OPUS -> OggOpus.readTags(ch)
                AudioContainer.WMA -> WmaTags.read(ch)
                else -> null
            }
        } catch (_: Exception) {
            null
        }
    }

    fun readArtwork(
        ch: FileChannel
    ): CustomArtwork? {
        return try {
            when (sniff(ch)) {
                AudioContainer.WAV -> {
                    val chunk = scanChunks(ch, true)
                        .firstOrNull { isId3Chunk(it.id) }
                        ?: return null

                    Id3.artworkOf(
                        ch.readAt(chunk.bodyStart, chunk.size.toInt())
                    )
                }

                AudioContainer.AIFF -> {
                    val chunk = scanChunks(ch, false)
                        .firstOrNull { isId3Chunk(it.id) }
                        ?: return null

                    Id3.artworkOf(
                        ch.readAt(chunk.bodyStart, chunk.size.toInt())
                    )
                }

                AudioContainer.AAC -> {
                    val prefix = readId3Prefix(ch)

                    if (prefix.isEmpty()) {
                        null
                    } else {
                        Id3.artworkOf(prefix)
                    }
                }

                AudioContainer.OPUS -> {
                    OggOpus.readArtwork(ch)
                }

                else -> null
            }
        } catch (_: Exception) {
            null
        }
    }

    fun editTags(
        file: File,
        container: AudioContainer,
        tags: CustomTags
    ) {
        rewrite(file, container, tags, null)
    }

    fun editArtwork(
        file: File,
        container: AudioContainer,
        artwork: CustomArtwork
    ) {
        rewrite(file, container, null, artwork)
    }

    private fun rewrite(
        file: File,
        container: AudioContainer,
        tags: CustomTags?,
        artwork: CustomArtwork?
    ) {
        val temporary = File(
            file.parentFile,
            file.name + ".tagtmp"
        )

        try {
            when (container) {
                AudioContainer.WAV ->
                    rewriteIff(file, temporary, true, tags, artwork)

                AudioContainer.AIFF ->
                    rewriteIff(file, temporary, false, tags, artwork)

                AudioContainer.AAC ->
                    rewriteAac(file, temporary, tags, artwork)

                AudioContainer.OPUS ->
                    OggOpus.rewrite(file, temporary, tags, artwork)

                else -> throw IOException(
                    "This file format has no custom tag writer."
                )
            }

            if (!temporary.exists() || temporary.length() <= 0L) {
                throw IOException("The rewritten file was empty.")
            }

            replaceFile(temporary, file)
        } finally {
            if (temporary.exists()) {
                temporary.delete()
            }
        }
    }

    fun validate(
        file: File,
        container: AudioContainer
    ) {
        RandomAccessFile(file, "r").use { raf ->
            val ch = raf.channel

            if (sniff(ch) != container) {
                throw IOException(
                    "The rewritten file is no longer recognised as ${container.name}."
                )
            }

            when (container) {
                AudioContainer.WAV,
                AudioContainer.AIFF -> {
                    val littleEndian = container == AudioContainer.WAV

                    val declared =
                        readU32(ch.readAt(0, 12), 4, littleEndian) + 8

                    if (declared != ch.size()) {
                        throw IOException(
                            "The rewritten file has an inconsistent size."
                        )
                    }

                    val last = scanChunks(ch, littleEndian).lastOrNull()
                        ?: throw IOException("The rewritten file has no chunks.")

                    val end = last.bodyStart + last.size + (last.size and 1L)

                    if (end != ch.size()) {
                        throw IOException(
                            "The rewritten file has trailing data."
                        )
                    }
                }

                AudioContainer.OPUS -> OggOpus.validate(ch)

                else -> Unit
            }
        }
    }

    private fun replaceFile(
        source: File,
        target: File
    ) {
        if (!target.delete() || !source.renameTo(target)) {
            source.copyTo(target, overwrite = true)
        }
    }

    private class Chunk(
        val id: String,
        val bodyStart: Long,
        val size: Long
    )

    private fun isId3Chunk(
        id: String
    ): Boolean {
        return id.equals("id3 ", ignoreCase = true)
    }

    private fun scanChunks(
        ch: FileChannel,
        littleEndian: Boolean
    ): List<Chunk> {
        val length = ch.size()
        val chunks = ArrayList<Chunk>()
        var position = 12L

        while (position + 8 <= length) {
            val header = ch.readAt(position, 8)

            if (header.size < 8) {
                break
            }

            val id = String(header, 0, 4, LATIN1)

            var size = readU32(header, 4, littleEndian)

            val bodyStart = position + 8

            if (bodyStart + size > length ||
                (littleEndian && id == "data" && size == 0xFFFFFFFFL)
            ) {
                size = length - bodyStart
            }

            chunks.add(Chunk(id, bodyStart, size))

            position = bodyStart + size + (size and 1L)
        }

        return chunks
    }

    private class CountingOutput(
        val delegate: OutputStream
    ) : OutputStream() {
        var count = 0L

        override fun write(b: Int) {
            delegate.write(b)
            count += 1
        }

        override fun write(b: ByteArray, off: Int, len: Int) {
            delegate.write(b, off, len)
            count += len
        }

        override fun flush() {
            delegate.flush()
        }

        override fun close() {
            delegate.close()
        }
    }

    private fun writeChunk(
        out: CountingOutput,
        id: String,
        body: ByteArray,
        littleEndian: Boolean
    ) {
        out.write(id.toByteArray(LATIN1))
        out.write(u32Bytes(body.size.toLong(), littleEndian))
        out.write(body)

        if (body.size % 2 == 1) {
            out.write(0)
        }
    }

    private fun copyChunk(
        ch: FileChannel,
        out: CountingOutput,
        chunk: Chunk,
        littleEndian: Boolean
    ) {
        out.write(chunk.id.toByteArray(LATIN1))
        out.write(u32Bytes(chunk.size, littleEndian))

        ch.copyRange(out, chunk.bodyStart, chunk.size)

        if (chunk.size % 2 == 1L) {
            out.write(0)
        }
    }

    private fun rewriteIff(
        source: File,
        target: File,
        littleEndian: Boolean,
        tags: CustomTags?,
        artwork: CustomArtwork?
    ) {
        RandomAccessFile(source, "r").use { raf ->
            val ch = raf.channel

            val chunks = scanChunks(ch, littleEndian)

            val id3Chunk = chunks.firstOrNull { isId3Chunk(it.id) }

            val existingId3 = id3Chunk?.let {
                ch.readAt(it.bodyStart, it.size.toInt())
            }

            val newId3 = Id3.edit(existingId3, tags, artwork, 3)

            val infoChunk = if (littleEndian) {
                chunks.firstOrNull {
                    it.id == "LIST" &&
                            it.size >= 4 &&
                            String(
                                ch.readAt(it.bodyStart, 4),
                                LATIN1
                            ) == "INFO"
                }
            } else {
                null
            }

            val newInfo = if (littleEndian && tags != null) {
                RiffInfo.edit(
                    infoChunk?.let {
                        ch.readAt(
                            it.bodyStart + 4,
                            (it.size - 4).toInt()
                        )
                    },
                    tags
                )
            } else {
                null
            }

            val aiffText = if (!littleEndian && tags != null) {
                listOf(
                    "NAME" to tags.title,
                    "AUTH" to tags.artist
                )
            } else {
                emptyList()
            }

            val managedAiffIds = aiffText.map { it.first }.toSet()

            val formType = ch.readAt(8, 4)

            BufferedOutputStream(
                FileOutputStream(target),
                64 * 1024
            ).use { buffered ->
                val out = CountingOutput(buffered)

                out.write(
                    (if (littleEndian) "RIFF" else "FORM")
                        .toByteArray(LATIN1)
                )
                out.write(ByteArray(4))
                out.write(formType)

                for (chunk in chunks) {
                    if (isId3Chunk(chunk.id)) {
                        continue
                    }

                    if (chunk === infoChunk && newInfo != null) {
                        continue
                    }

                    if (chunk.id in managedAiffIds) {
                        continue
                    }

                    copyChunk(ch, out, chunk, littleEndian)
                }

                if (newInfo != null && newInfo.isNotEmpty()) {
                    writeChunk(out, "LIST", newInfo, true)
                }

                for ((id, value) in aiffText) {
                    if (value.isNotBlank()) {
                        writeChunk(
                            out,
                            id,
                            value.trim().toByteArray(Charsets.UTF_8),
                            false
                        )
                    }
                }

                if (newId3.isNotEmpty()) {
                    writeChunk(
                        out,
                        if (littleEndian) "id3 " else "ID3 ",
                        newId3,
                        littleEndian
                    )
                }

                out.flush()

                patchSize(target, out.count - 8, littleEndian)
            }
        }
    }

    private fun patchSize(
        file: File,
        size: Long,
        littleEndian: Boolean
    ) {
        RandomAccessFile(file, "rw").use { raf ->
            raf.seek(4)
            raf.write(u32Bytes(size, littleEndian))
        }
    }

    private fun readRiffTags(
        ch: FileChannel
    ): CustomTags? {
        val chunks = scanChunks(ch, true)

        var info: CustomTags? = null
        var id3: CustomTags? = null

        for (chunk in chunks) {
            if (chunk.id == "LIST" &&
                chunk.size in 5..1_000_000
            ) {
                if (String(ch.readAt(chunk.bodyStart, 4), LATIN1) == "INFO") {
                    info = RiffInfo.fields(
                        ch.readAt(
                            chunk.bodyStart + 4,
                            (chunk.size - 4).toInt()
                        )
                    )
                }
            } else if (isId3Chunk(chunk.id) && id3 == null) {
                id3 = Id3.readFields(ch, chunk.bodyStart, chunk.size)
            }
        }

        return mergeTags(id3, info)
    }

    private fun readAiffTags(
        ch: FileChannel
    ): CustomTags? {
        val chunks = scanChunks(ch, false)

        var id3: CustomTags? = null
        var title = ""
        var artist = ""

        for (chunk in chunks) {
            when {
                isId3Chunk(chunk.id) && id3 == null ->
                    id3 = Id3.readFields(ch, chunk.bodyStart, chunk.size)

                chunk.id == "NAME" && chunk.size in 1..4096 ->
                    title = decodeBytes(
                        ch.readAt(chunk.bodyStart, chunk.size.toInt())
                    )

                chunk.id == "AUTH" && chunk.size in 1..4096 ->
                    artist = decodeBytes(
                        ch.readAt(chunk.bodyStart, chunk.size.toInt())
                    )
            }
        }

        return mergeTags(
            id3,
            CustomTags(title = title, artist = artist)
        )
    }

    private fun mergeTags(
        primary: CustomTags?,
        secondary: CustomTags?
    ): CustomTags? {
        if (primary == null) {
            return secondary?.takeUnless { it.isEmpty }
        }

        if (secondary == null) {
            return primary.takeUnless { it.isEmpty }
        }

        return CustomTags(
            title = primary.title.ifBlank { secondary.title },
            artist = primary.artist.ifBlank { secondary.artist },
            album = primary.album.ifBlank { secondary.album },
            albumArtist = primary.albumArtist.ifBlank { secondary.albumArtist },
            genre = primary.genre.ifBlank { secondary.genre },
            year = primary.year ?: secondary.year,
            trackNumber = primary.trackNumber ?: secondary.trackNumber,
            discNumber = primary.discNumber ?: secondary.discNumber
        ).takeUnless { it.isEmpty }
    }

    private object RiffInfo {

        fun parse(
            body: ByteArray
        ): List<Pair<String, ByteArray>> {
            val entries = ArrayList<Pair<String, ByteArray>>()
            var position = 0

            while (position + 8 <= body.size) {
                val id = String(body, position, 4, Charsets.ISO_8859_1)

                val size = readU32(body, position + 4, true)

                if (size < 0 || position + 8 + size > body.size) {
                    break
                }

                entries.add(
                    id to body.copyOfRange(
                        position + 8,
                        position + 8 + size.toInt()
                    )
                )

                position += 8 + size.toInt() + (size.toInt() and 1)
            }

            return entries
        }

        fun fields(
            body: ByteArray
        ): CustomTags {
            val entries = parse(body)

            fun text(vararg ids: String): String {
                for (id in ids) {
                    val entry = entries.firstOrNull { it.first == id }

                    if (entry != null) {
                        val value = decodeBytes(entry.second)

                        if (value.isNotBlank()) {
                            return value
                        }
                    }
                }

                return ""
            }

            return CustomTags(
                title = text("INAM"),
                artist = text("IART"),
                album = text("IPRD"),
                genre = text("IGNR"),
                year = leadingYear(text("ICRD")),
                trackNumber = leadingNumber(text("ITRK", "IPRT"))
            )
        }

        fun edit(
            existingBody: ByteArray?,
            tags: CustomTags
        ): ByteArray {
            val entries = existingBody
                ?.let { parse(it) }
                ?.toMutableList()
                ?: ArrayList()

            val old = fields(
                existingBody ?: ByteArray(0)
            )

            fun replace(
                id: String,
                aliases: List<String>,
                newValue: String,
                oldValue: String
            ) {
                if (newValue.trim() == oldValue.trim() &&
                    entries.any { it.first == id }
                ) {
                    return
                }

                entries.removeAll { it.first == id || it.first in aliases }

                if (newValue.isNotBlank()) {
                    entries.add(
                        id to (newValue.trim().toByteArray(Charsets.UTF_8) +
                                byteArrayOf(0))
                    )
                }
            }

            replace("INAM", emptyList(), tags.title, old.title)
            replace("IART", emptyList(), tags.artist, old.artist)
            replace("IPRD", emptyList(), tags.album, old.album)
            replace("IGNR", emptyList(), tags.genre, old.genre)

            if (tags.year != old.year ||
                entries.none { it.first == "ICRD" }
            ) {
                entries.removeAll { it.first == "ICRD" }

                if (tags.year != null) {
                    entries.add(
                        "ICRD" to (tags.year.toString()
                            .toByteArray(Charsets.UTF_8) + byteArrayOf(0))
                    )
                }
            }

            if (tags.trackNumber != old.trackNumber ||
                entries.none { it.first == "ITRK" || it.first == "IPRT" }
            ) {
                entries.removeAll { it.first == "ITRK" || it.first == "IPRT" }

                if (tags.trackNumber != null) {
                    entries.add(
                        "ITRK" to (tags.trackNumber.toString()
                            .toByteArray(Charsets.UTF_8) + byteArrayOf(0))
                    )
                }
            }

            if (entries.isEmpty()) {
                return ByteArray(0)
            }

            val out = ByteArrayOutputStream()

            out.write("INFO".toByteArray(Charsets.ISO_8859_1))

            for ((id, data) in entries) {
                out.write(id.toByteArray(Charsets.ISO_8859_1))
                out.write(u32Bytes(data.size.toLong(), true))
                out.write(data)

                if (data.size % 2 == 1) {
                    out.write(0)
                }
            }

            return out.toByteArray()
        }
    }

    private fun readId3Prefix(
        ch: FileChannel
    ): ByteArray {
        val head = ch.readAt(0, 10)

        val length = Id3.totalLength(head)

        if (length < 0 || length > 64 * 1024 * 1024) {
            return ByteArray(0)
        }

        return ch.readAt(0, length)
    }

    private fun readAacTags(
        ch: FileChannel
    ): CustomTags? {
        val head = ch.readAt(0, 10)

        val length = Id3.totalLength(head)

        if (length < 0) {
            return null
        }

        return Id3.readFields(ch, 0, length.toLong())
            ?.takeUnless { it.isEmpty }
    }

    private fun rewriteAac(
        source: File,
        target: File,
        tags: CustomTags?,
        artwork: CustomArtwork?
    ) {
        RandomAccessFile(source, "r").use { raf ->
            val ch = raf.channel

            var audioStart = 0L
            var existing: ByteArray? = null

            while (true) {
                val head = ch.readAt(audioStart, 10)

                val length = Id3.totalLength(head)

                if (length < 0) {
                    break
                }

                if (existing == null) {
                    existing = ch.readAt(audioStart, length)
                }

                audioStart += length
            }

            val newTag = Id3.edit(
                existing,
                tags,
                artwork,
                3
            )

            BufferedOutputStream(
                FileOutputStream(target),
                64 * 1024
            ).use { out ->
                out.write(newTag)

                ch.copyRange(out, audioStart, ch.size() - audioStart)

                out.flush()
            }
        }
    }
}