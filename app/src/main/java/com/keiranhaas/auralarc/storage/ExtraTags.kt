package com.keiranhaas.auralarc.storage

import java.io.ByteArrayOutputStream
import java.nio.channels.FileChannel

object ExtraTags {

    private const val MAX_BLOCK = 32 * 1024 * 1024

    private class KnownField(
        val label: String,
        vararg val names: String
    )

    private val knownFields = listOf(
        KnownField("Composer", "COMPOSER"),
        KnownField("Lyricist", "LYRICIST", "WRITER", "TEXTWRITER"),
        KnownField("Conductor", "CONDUCTOR"),
        KnownField("Arranger", "ARRANGER"),
        KnownField("Producer", "PRODUCER"),
        KnownField("Remixer", "REMIXER", "MIXARTIST"),
        KnownField("Original Artist", "ORIGINALARTIST"),
        KnownField("Original Release Date", "ORIGINALDATE", "ORIGINALYEAR"),
        KnownField("Label", "LABEL", "PUBLISHER", "ORGANIZATION"),
        KnownField("Catalog Number", "CATALOGNUMBER", "CATALOGNO", "LABELNO"),
        KnownField("Barcode", "BARCODE", "UPC", "EAN"),
        KnownField("ISRC", "ISRC"),
        KnownField("Copyright", "COPYRIGHT"),
        KnownField("BPM", "BPM", "TEMPO", "BEATSPERMINUTE"),
        KnownField("Initial Key", "INITIALKEY", "KEY"),
        KnownField("Mood", "MOOD"),
        KnownField("Grouping", "GROUPING", "CONTENTGROUP", "CONTENTGROUPDESCRIPTION"),
        KnownField("Subtitle", "SUBTITLE"),
        KnownField("Language", "LANGUAGE"),
        KnownField("Media", "MEDIA", "MEDIATYPE"),
        KnownField("Compilation", "COMPILATION"),
        KnownField("Comment", "COMMENT", "COMMENTS", "DESCRIPTION"),
        KnownField("Encoder / Software", "ENCODER", "ENCODERSETTINGS", "ENCODINGSETTINGS", "SOFTWARE"),
        KnownField("Encoded By", "ENCODEDBY"),
        KnownField("Release Type", "RELEASETYPE", "MUSICBRAINZALBUMTYPE"),
        KnownField("Release Country", "RELEASECOUNTRY", "MUSICBRAINZALBUMRELEASECOUNTRY"),
        KnownField("MusicBrainz Recording ID", "MUSICBRAINZRECORDINGID", "MUSICBRAINZTRACKID"),
        KnownField("MusicBrainz Track ID", "MUSICBRAINZRELEASETRACKID"),
        KnownField("MusicBrainz Release ID", "MUSICBRAINZALBUMID", "MUSICBRAINZRELEASEID"),
        KnownField("MusicBrainz Release Group ID", "MUSICBRAINZRELEASEGROUPID"),
        KnownField("MusicBrainz Artist ID", "MUSICBRAINZARTISTID"),
        KnownField("MusicBrainz Album Artist ID", "MUSICBRAINZALBUMARTISTID"),
        KnownField("MusicBrainz Work ID", "MUSICBRAINZWORKID"),
        KnownField("AcoustID", "ACOUSTIDID"),
        KnownField("AcoustID Fingerprint", "ACOUSTIDFINGERPRINT")
    )

    private val knownByName: Map<String, String> =
        HashMap<String, String>().also { map ->
            for (field in knownFields) {
                for (name in field.names) {
                    map[name] = field.label
                }
            }
        }

    private val coreNames = setOf(
        "TITLE", "ARTIST", "ALBUM", "ALBUMARTIST", "GENRE", "DATE",
        "YEAR", "TRACKNUMBER", "TRACK", "TRACKTOTAL", "TOTALTRACKS",
        "DISCNUMBER", "DISC", "DISCTOTAL", "TOTALDISCS", "AUTHOR",
        "WMALBUMTITLE", "WMALBUMARTIST", "WMGENRE", "WMYEAR",
        "WMTRACKNUMBER", "WMTRACK", "WMPARTOFSET", "WMGENREID",
        "WMPICTURE", "WMLYRICS", "WMLYRICSSYNCHRONISED"
    )

    private val ignoredPrefixes = listOf(
        "REPLAYGAIN", "R128", "METADATABLOCKPICTURE", "COVERART",
        "LYRICS", "UNSYNCEDLYRICS", "SYNCEDLYRICS"
    )

    private val id3Names = mapOf(
        "TCOM" to "COMPOSER",
        "TEXT" to "LYRICIST",
        "TPE3" to "CONDUCTOR",
        "TPE4" to "REMIXER",
        "TOPE" to "ORIGINALARTIST",
        "TPUB" to "LABEL",
        "TCOP" to "COPYRIGHT",
        "TSRC" to "ISRC",
        "TBPM" to "BPM",
        "TKEY" to "INITIALKEY",
        "TMOO" to "MOOD",
        "TIT1" to "GROUPING",
        "TIT3" to "SUBTITLE",
        "TLAN" to "LANGUAGE",
        "TMED" to "MEDIA",
        "TCMP" to "COMPILATION",
        "TSSE" to "ENCODERSETTINGS",
        "TENC" to "ENCODEDBY",
        "TDOR" to "ORIGINALDATE",
        "TORY" to "ORIGINALDATE",
        "TOAL" to "Original Album",
        "TSOT" to "Title Sort",
        "TSOP" to "Artist Sort",
        "TSO2" to "Album Artist Sort",
        "TSOA" to "Album Sort",
        "TSOC" to "Composer Sort",
        "TDEN" to "Encoding Time",
        "TDTG" to "Tagging Time"
    )

    private val id3Ignored = setOf(
        "TIT2", "TPE1", "TALB", "TPE2", "TCON", "TYER", "TDRC",
        "TDAT", "TIME", "TRDA", "TRCK", "TPOS", "TLEN", "TXXX",
        "TDRL", "TFLT", "TSIZ"
    )

    private val atomNames = mapOf(
        "\u00A9wrt" to "COMPOSER",
        "\u00A9grp" to "GROUPING",
        "\u00A9cmt" to "COMMENT",
        "cprt" to "COPYRIGHT",
        "\u00A9too" to "ENCODER",
        "tmpo" to "BPM",
        "cpil" to "COMPILATION",
        "desc" to "DESCRIPTION",
        "ldes" to "Long Description",
        "\u00A9mvn" to "Movement Name",
        "\u00A9mvi" to "Movement Number",
        "\u00A9mvc" to "Movement Count",
        "\u00A9wrk" to "Work",
        "pgap" to "Gapless Album",
        "sonm" to "Title Sort",
        "soar" to "Artist Sort",
        "soaa" to "Album Artist Sort",
        "soal" to "Album Sort",
        "soco" to "Composer Sort"
    )

    private val asfNames = mapOf(
        "WM/Composer" to "COMPOSER",
        "WM/Writer" to "LYRICIST",
        "WM/Conductor" to "CONDUCTOR",
        "WM/ModifiedBy" to "REMIXER",
        "WM/Producer" to "PRODUCER",
        "WM/Publisher" to "LABEL",
        "WM/ISRC" to "ISRC",
        "WM/BeatsPerMinute" to "BPM",
        "WM/InitialKey" to "INITIALKEY",
        "WM/Mood" to "MOOD",
        "WM/ContentGroupDescription" to "GROUPING",
        "WM/SubTitle" to "SUBTITLE",
        "WM/Language" to "LANGUAGE",
        "WM/EncodedBy" to "ENCODEDBY",
        "WM/EncodingSettings" to "ENCODER",
        "WM/CatalogNo" to "CATALOGNUMBER",
        "WM/Barcode" to "BARCODE",
        "WM/IsCompilation" to "COMPILATION",
        "WM/Media" to "MEDIA",
        "WM/OriginalArtist" to "ORIGINALARTIST",
        "WM/OriginalReleaseYear" to "ORIGINALDATE",
        "WM/Comments" to "COMMENT"
    )

    private val riffNames = mapOf(
        "ICMT" to "COMMENT",
        "ICOP" to "COPYRIGHT",
        "ISFT" to "ENCODER",
        "ITCH" to "ENCODEDBY",
        "IMED" to "MEDIA",
        "ILNG" to "LANGUAGE",
        "IENG" to "Engineer",
        "IKEY" to "Keywords",
        "ISBJ" to "Subject",
        "ISRC" to "Source",
        "ISRF" to "Source Form",
        "ICMS" to "Commissioned By"
    )

    private val riffCore = setOf(
        "INAM", "IART", "IPRD", "IGNR", "ICRD", "ITRK", "IPRT"
    )

    private class Collector {
        val known = LinkedHashMap<String, MutableList<String>>()
        val extras = LinkedHashMap<String, MutableList<String>>()
        val formats = ArrayList<String>()
        var vendor = ""

        fun addFormat(
            format: String
        ) {
            if (format !in formats) {
                formats.add(format)
            }
        }

        fun add(
            rawKey: String,
            rawValue: String
        ) {
            val value = rawValue
                .replace('\u0000', ' ')
                .trim()

            if (value.isEmpty()) {
                return
            }

            val norm = normalize(rawKey)

            if (norm.isEmpty() ||
                norm in coreNames ||
                ignoredPrefixes.any { norm.startsWith(it) }
            ) {
                return
            }

            val label = knownByName[norm]

            val target = if (label != null) {
                known.getOrPut(label) { ArrayList() }
            } else {
                extras.getOrPut(rawKey.trim()) { ArrayList() }
            }

            if (value !in target) {
                target.add(value)
            }
        }

        fun rows(): List<Pair<String, String>> {
            if (known.isEmpty() && extras.isEmpty()) {
                return emptyList()
            }

            val rows = ArrayList<Pair<String, String>>()

            if (formats.isNotEmpty()) {
                rows.add("Tag Format" to formats.joinToString(" + "))
            }

            if (vendor.isNotBlank()) {
                rows.add("Tag Writer" to vendor.trim())
            }

            for (field in knownFields) {
                val values = known[field.label] ?: continue

                rows.add(
                    field.label to display(field.label, values)
                )
            }

            var shown = 0

            for ((key, values) in extras) {
                if (shown >= 40) {
                    break
                }

                rows.add("Other: $key" to display(key, values))

                shown += 1
            }

            return rows
        }

        private fun display(
            label: String,
            values: List<String>
        ): String {
            val mapped = values.map { value ->
                when (label) {
                    "Compilation", "Gapless Album" -> when (
                        value.lowercase()
                    ) {
                        "1", "true", "yes" -> "Yes"
                        "0", "false", "no" -> "No"
                        else -> value
                    }

                    "BPM" -> value.toDoubleOrNull()
                        ?.takeIf { it == Math.rint(it) }
                        ?.toLong()
                        ?.toString()
                        ?: value

                    else -> value
                }
            }

            val joined = mapped.joinToString("; ")

            return if (joined.length > 400) {
                joined.take(400) + "\u2026"
            } else {
                joined
            }
        }
    }

    private fun normalize(
        key: String
    ): String {
        return key.uppercase().filter { it.isLetterOrDigit() }
    }

    fun read(
        ch: FileChannel
    ): List<Pair<String, String>> {
        val collector = Collector()

        try {
            when (CustomTagIO.sniff(ch)) {
                AudioContainer.MP3 -> readMp3(ch, collector)
                AudioContainer.AAC -> readId3At(ch, 0, collector)
                AudioContainer.FLAC -> readFlac(ch, collector)
                AudioContainer.OGG_VORBIS -> readOgg(ch, collector, false)
                AudioContainer.OPUS -> readOgg(ch, collector, true)
                AudioContainer.MP4 -> readMp4(ch, collector)
                AudioContainer.WMA -> readAsf(ch, collector)
                AudioContainer.WAV -> readIff(ch, collector, true)
                AudioContainer.AIFF -> readIff(ch, collector, false)
                else -> Unit
            }
        } catch (_: Exception) {
        } catch (_: OutOfMemoryError) {
        }

        return collector.rows()
    }

    private fun readMp3(
        ch: FileChannel,
        collector: Collector
    ) {
        readId3At(ch, 0, collector)

        val size = ch.size()

        if (size > 128) {
            val tail = ch.readAt(size - 128, 3)

            if (String(tail, LATIN1) == "TAG") {
                collector.addFormat("ID3v1")
            }
        }
    }

    private fun readId3At(
        ch: FileChannel,
        start: Long,
        collector: Collector
    ): Long {
        val head = ch.readAt(start, 10)

        val length = Id3.totalLength(head)

        if (length < 0 || length > MAX_BLOCK) {
            return 0L
        }

        readId3Bytes(
            ch.readAt(start, length),
            collector
        )

        return length.toLong()
    }

    private fun readId3Bytes(
        bytes: ByteArray,
        collector: Collector
    ) {
        if (bytes.size < 10) {
            return
        }

        val tag = Id3.parseBytes(bytes) { id ->
            id.startsWith("T") ||
                    id == "COMM" ||
                    id == "UFID"
        } ?: return

        collector.addFormat("ID3v2.${bytes[3].toInt()}")

        for (frame in tag.frames) {
            readId3Frame(frame, collector)
        }
    }

    private fun readId3Frame(
        frame: Id3.Frame,
        collector: Collector
    ) {
        var data = frame.data

        if (data.isEmpty()) {
            return
        }

        if (frame.flags and 0x0001 != 0 && data.size > 4) {
            data = data.copyOfRange(4, data.size)
        }

        when {
            frame.id == "TXXX" -> {
                val encoding = data[0].toInt()

                val parts = splitTerminated(data, 1, encoding, 2)

                if (parts.size >= 2) {
                    collector.add(parts[0], parts[1])
                }
            }

            frame.id == "COMM" -> {
                if (data.size < 5) {
                    return
                }

                val encoding = data[0].toInt()

                val parts = splitTerminated(data, 4, encoding, 2)

                if (parts.size >= 2) {
                    val description = parts[0]

                    if (description.isBlank()) {
                        collector.add("COMMENT", parts[1])
                    } else {
                        collector.add(
                            "Comment ($description)",
                            parts[1]
                        )
                    }
                }
            }

            frame.id == "UFID" -> {
                val end = data.indexOf(0.toByte())

                if (end > 0 && end + 1 < data.size) {
                    val owner = String(data, 0, end, LATIN1)

                    if (owner.contains("musicbrainz", true)) {
                        collector.add(
                            "MUSICBRAINZRECORDINGID",
                            String(
                                data,
                                end + 1,
                                data.size - end - 1,
                                Charsets.UTF_8
                            )
                        )
                    }
                }
            }

            frame.id.startsWith("T") && frame.id !in id3Ignored -> {
                val encoding = data[0].toInt()

                val parts = splitTerminated(data, 1, encoding, 1)

                val value = parts.joinToString("; ")

                collector.add(
                    id3Names[frame.id] ?: frame.id,
                    value
                )
            }
        }
    }

    private fun splitTerminated(
        data: ByteArray,
        start: Int,
        encoding: Int,
        maxParts: Int
    ): List<String> {
        val charset = when (encoding) {
            1 -> Charsets.UTF_16
            2 -> Charsets.UTF_16BE
            3 -> Charsets.UTF_8
            else -> Charsets.ISO_8859_1
        }

        val wide = encoding == 1 || encoding == 2

        val parts = ArrayList<String>()

        var from = start

        while (from <= data.size && parts.size < maxParts - 1) {
            var end = from

            if (wide) {
                while (end + 1 < data.size &&
                    !(data[end] == 0.toByte() &&
                            data[end + 1] == 0.toByte())
                ) {
                    end += 2
                }
            } else {
                while (end < data.size && data[end] != 0.toByte()) {
                    end += 1
                }
            }

            if (end >= data.size) {
                break
            }

            parts.add(decode(data, from, end, charset))

            from = end + if (wide) 2 else 1
        }

        if (from <= data.size) {
            val rest = decode(data, from, data.size, charset)

            if (maxParts == 1) {
                return rest
                    .split('\u0000')
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
            }

            parts.add(rest)
        }

        return parts
    }

    private fun decode(
        data: ByteArray,
        from: Int,
        to: Int,
        charset: java.nio.charset.Charset
    ): String {
        if (to <= from) {
            return ""
        }

        return String(data, from, to - from, charset)
            .trimEnd('\u0000')
            .trim()
    }

    private fun readVorbisBody(
        collector: Collector,
        data: ByteArray,
        start: Int
    ) {
        var position = start

        if (position + 4 > data.size) {
            return
        }

        val vendorLength = readU32(data, position, true).toInt()

        position += 4

        if (vendorLength < 0 ||
            position + vendorLength + 4 > data.size
        ) {
            return
        }

        collector.vendor = String(
            data,
            position,
            vendorLength,
            Charsets.UTF_8
        )

        position += vendorLength

        val count = readU32(data, position, true)

        position += 4

        var index = 0L

        while (index < count && position + 4 <= data.size) {
            val length = readU32(data, position, true).toInt()

            position += 4

            if (length < 0 || position + length > data.size) {
                break
            }

            val text = String(
                data,
                position,
                length,
                Charsets.UTF_8
            )

            position += length
            index += 1

            val equals = text.indexOf('=')

            if (equals > 0) {
                collector.add(
                    text.substring(0, equals),
                    text.substring(equals + 1)
                )
            }
        }
    }

    private fun readFlac(
        ch: FileChannel,
        collector: Collector
    ) {
        val prefix = readId3At(ch, 0, collector)

        var position = prefix

        if (String(ch.readAt(position, 4), LATIN1) != "fLaC") {
            return
        }

        position += 4

        val size = ch.size()

        while (position + 4 <= size) {
            val header = ch.readAt(position, 4)

            if (header.size < 4) {
                return
            }

            val type = header[0].toInt() and 0x7F
            val last = header[0].toInt() and 0x80 != 0

            val length = ((header[1].toInt() and 0xFF) shl 16) or
                    ((header[2].toInt() and 0xFF) shl 8) or
                    (header[3].toInt() and 0xFF)

            if (type == 4 && length in 8..MAX_BLOCK) {
                readVorbisBody(
                    collector,
                    ch.readAt(position + 4, length),
                    0
                )

                collector.addFormat("Vorbis Comment (FLAC)")
            }

            position += 4L + length

            if (last) {
                return
            }
        }
    }

    private fun readOgg(
        ch: FileChannel,
        collector: Collector,
        opus: Boolean
    ) {
        val packet = readSecondOggPacket(ch)
            ?: return

        if (opus) {
            if (packet.size >= 8 &&
                String(packet, 0, 8, LATIN1) == "OpusTags"
            ) {
                readVorbisBody(collector, packet, 8)
                collector.addFormat("Vorbis Comment (Opus)")
            }
        } else if (packet.size >= 7 &&
            packet[0] == 3.toByte() &&
            String(packet, 1, 6, LATIN1) == "vorbis"
        ) {
            readVorbisBody(collector, packet, 7)
            collector.addFormat("Vorbis Comment (Ogg Vorbis)")
        }
    }

    private fun readSecondOggPacket(
        ch: FileChannel
    ): ByteArray? {
        var completed = 0

        val current = ByteArrayOutputStream()

        var position = 0L

        while (true) {
            val fixed = ch.readAt(position, 27)

            if (fixed.size < 27 ||
                String(fixed, 0, 4, LATIN1) != "OggS"
            ) {
                return null
            }

            val segmentCount = fixed[26].toInt() and 0xFF

            val table = ch.readAt(position + 27, segmentCount)

            if (table.size < segmentCount) {
                return null
            }

            var bodyLength = 0

            for (segment in table) {
                bodyLength += segment.toInt() and 0xFF
            }

            val body = ch.readAt(
                position + 27 + segmentCount,
                bodyLength
            )

            if (body.size < bodyLength) {
                return null
            }

            var offset = 0

            for (segment in table) {
                val length = segment.toInt() and 0xFF

                current.write(body, offset, length)

                offset += length

                if (length < 255) {
                    completed += 1

                    if (completed == 2) {
                        return current.toByteArray()
                    }

                    current.reset()
                }
            }

            if (current.size() > MAX_BLOCK) {
                return null
            }

            position += 27L + segmentCount + bodyLength
        }
    }

    private class Box(
        val bodyStart: Long,
        val end: Long
    )

    private fun findBox(
        ch: FileChannel,
        start: Long,
        end: Long,
        type: String
    ): Box? {
        var position = start

        while (position + 8 <= end) {
            val header = ch.readAt(position, 16)

            if (header.size < 8) {
                return null
            }

            var size = readU32(header, 0, false)

            val name = String(header, 4, 4, LATIN1)

            var headerLength = 8L

            if (size == 1L) {
                if (header.size < 16) {
                    return null
                }

                size = (readU32(header, 8, false) shl 32) or
                        readU32(header, 12, false)

                headerLength = 16L
            } else if (size == 0L) {
                size = end - position
            }

            if (size < headerLength) {
                return null
            }

            val boxEnd = minOf(position + size, end)

            if (name == type) {
                return Box(position + headerLength, boxEnd)
            }

            position += size
        }

        return null
    }

    private fun readMp4(
        ch: FileChannel,
        collector: Collector
    ) {
        val moov = findBox(ch, 0, ch.size(), "moov")
            ?: return

        val udta = findBox(ch, moov.bodyStart, moov.end, "udta")
            ?: return

        val meta = findBox(ch, udta.bodyStart, udta.end, "meta")
            ?: return

        val peek = ch.readAt(meta.bodyStart, 8)

        val metaStart = if (
            peek.size == 8 &&
            String(peek, 4, 4, LATIN1) == "hdlr"
        ) {
            meta.bodyStart
        } else {
            meta.bodyStart + 4
        }

        val ilst = findBox(ch, metaStart, meta.end, "ilst")
            ?: return

        val length = ilst.end - ilst.bodyStart

        if (length <= 0 || length > MAX_BLOCK) {
            return
        }

        val bytes = ch.readAt(ilst.bodyStart, length.toInt())

        collector.addFormat("MP4 / iTunes metadata")

        var position = 0

        while (position + 8 <= bytes.size) {
            val size = readU32(bytes, position, false).toInt()

            if (size < 8 || position + size > bytes.size) {
                break
            }

            readMp4Item(
                collector,
                String(bytes, position + 4, 4, LATIN1),
                bytes,
                position + 8,
                position + size
            )

            position += size
        }
    }

    private fun readMp4Item(
        collector: Collector,
        type: String,
        bytes: ByteArray,
        start: Int,
        end: Int
    ) {
        var name = ""

        val values = ArrayList<String>()

        var position = start

        while (position + 8 <= end) {
            val size = readU32(bytes, position, false).toInt()

            if (size < 8 || position + size > end) {
                break
            }

            val child = String(bytes, position + 4, 4, LATIN1)

            when (child) {
                "name" -> if (size > 12) {
                    name = String(
                        bytes,
                        position + 12,
                        size - 12,
                        Charsets.UTF_8
                    )
                }

                "data" -> if (size > 16) {
                    val flags = (readU32(bytes, position + 8, false) and
                            0xFFFFFFL).toInt()

                    val payloadStart = position + 16
                    val payloadLength = size - 16

                    when (flags) {
                        1 -> values.add(
                            String(
                                bytes,
                                payloadStart,
                                payloadLength,
                                Charsets.UTF_8
                            )
                        )

                        21 -> if (payloadLength in 1..8) {
                            var number = 0L

                            for (index in 0 until payloadLength) {
                                number = (number shl 8) or
                                        (bytes[payloadStart + index]
                                            .toLong() and 0xFF)
                            }

                            values.add(number.toString())
                        }
                    }
                }
            }

            position += size
        }

        val key = if (type == "----") {
            name
        } else {
            atomNames[type] ?: return
        }

        if (key.isBlank()) {
            return
        }

        for (value in values) {
            collector.add(key, value)
        }
    }

    private fun asfString(
        bytes: ByteArray,
        from: Int,
        length: Int
    ): String {
        if (length <= 0 || from + length > bytes.size) {
            return ""
        }

        return String(bytes, from, length, Charsets.UTF_16LE)
            .trimEnd('\u0000')
            .trim()
    }

    private fun readAsf(
        ch: FileChannel,
        collector: Collector
    ) {
        val head = ch.readAt(0, 30)

        if (head.size < 30) {
            return
        }

        val objectCount = readU32(head, 24, true)

        var position = 30L
        var index = 0L

        collector.addFormat("ASF / WMA tags")

        while (index < objectCount) {
            val header = ch.readAt(position, 24)

            if (header.size < 24) {
                return
            }

            val size = readU32(header, 16, true) or
                    (readU32(header, 20, true) shl 32)

            if (size < 24 || size > 16L * 1024 * 1024) {
                position += maxOf(size, 24L)
                index += 1
                continue
            }

            val first = header[0].toInt() and 0xFF
            val second = header[1].toInt() and 0xFF

            if (first == 0x33 && second == 0x26) {
                val body = ch.readAt(position + 24, (size - 24).toInt())

                if (body.size >= 10) {
                    fun length(slot: Int): Int {
                        return (body[slot * 2].toInt() and 0xFF) or
                                ((body[slot * 2 + 1].toInt() and 0xFF) shl 8)
                    }

                    val titleLength = length(0)
                    val authorLength = length(1)
                    val copyrightLength = length(2)
                    val descriptionLength = length(3)

                    var cursor = 10 + titleLength + authorLength

                    collector.add(
                        "COPYRIGHT",
                        asfString(body, cursor, copyrightLength)
                    )

                    cursor += copyrightLength

                    collector.add(
                        "COMMENT",
                        asfString(body, cursor, descriptionLength)
                    )
                }
            } else if (first == 0x40 && second == 0xA4) {
                val body = ch.readAt(position + 24, (size - 24).toInt())

                readAsfExtended(collector, body)
            }

            position += size
            index += 1
        }
    }

    private fun readAsfExtended(
        collector: Collector,
        body: ByteArray
    ) {
        fun word(at: Int): Int {
            return (body[at].toInt() and 0xFF) or
                    ((body[at + 1].toInt() and 0xFF) shl 8)
        }

        if (body.size < 2) {
            return
        }

        val count = word(0)

        var cursor = 2

        repeat(count) {
            if (cursor + 2 > body.size) {
                return
            }

            val nameLength = word(cursor)

            cursor += 2

            val name = asfString(body, cursor, nameLength)

            cursor += nameLength

            if (cursor + 4 > body.size) {
                return
            }

            val type = word(cursor)
            val valueLength = word(cursor + 2)

            cursor += 4

            if (cursor + valueLength > body.size) {
                return
            }

            val value = when (type) {
                0 -> asfString(body, cursor, valueLength)

                2, 3 -> if (valueLength >= 4) {
                    readU32(body, cursor, true).toString()
                } else {
                    ""
                }

                4 -> if (valueLength >= 8) {
                    (readU32(body, cursor, true) or
                            (readU32(body, cursor + 4, true) shl 32))
                        .toString()
                } else {
                    ""
                }

                5 -> if (valueLength >= 2) {
                    word(cursor).toString()
                } else {
                    ""
                }

                else -> ""
            }

            cursor += valueLength

            collector.add(asfNames[name] ?: name, value)
        }
    }

    private class Chunk(
        val id: String,
        val bodyStart: Long,
        val size: Long
    )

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

            if (bodyStart + size > length) {
                size = length - bodyStart
            }

            chunks.add(Chunk(id, bodyStart, size))

            position = bodyStart + size + (size and 1L)
        }

        return chunks
    }

    private fun readIff(
        ch: FileChannel,
        collector: Collector,
        riff: Boolean
    ) {
        for (chunk in scanChunks(ch, riff)) {
            when {
                chunk.id.equals("id3 ", ignoreCase = true) &&
                        chunk.size in 10..MAX_BLOCK ->
                    readId3Bytes(
                        ch.readAt(chunk.bodyStart, chunk.size.toInt()),
                        collector
                    )

                riff && chunk.id == "LIST" &&
                        chunk.size in 12..1_000_000 -> {
                    val body = ch.readAt(
                        chunk.bodyStart,
                        chunk.size.toInt()
                    )

                    if (String(body, 0, 4, LATIN1) == "INFO") {
                        readRiffInfo(body, collector)
                    }
                }

                riff && chunk.id == "bext" && chunk.size >= 346 -> {
                    val body = ch.readAt(chunk.bodyStart, 346)

                    collector.add(
                        "Broadcast Description",
                        decodeBytes(body.copyOfRange(0, 256))
                    )

                    collector.add(
                        "Broadcast Originator",
                        decodeBytes(body.copyOfRange(256, 288))
                    )

                    collector.add(
                        "Broadcast Origination",
                        (decodeBytes(body.copyOfRange(320, 330)) +
                                " " +
                                decodeBytes(body.copyOfRange(330, 338)))
                            .trim()
                    )

                    collector.addFormat("Broadcast WAV")
                }

                !riff && chunk.id == "(c) " && chunk.size in 1..4096 -> {
                    collector.addFormat("AIFF text chunks")

                    collector.add(
                        "COPYRIGHT",
                        decodeBytes(
                            ch.readAt(chunk.bodyStart, chunk.size.toInt())
                        )
                    )
                }

                !riff && chunk.id == "ANNO" && chunk.size in 1..4096 -> {
                    collector.addFormat("AIFF text chunks")

                    collector.add(
                        "COMMENT",
                        decodeBytes(
                            ch.readAt(chunk.bodyStart, chunk.size.toInt())
                        )
                    )
                }
            }
        }
    }

    private fun readRiffInfo(
        body: ByteArray,
        collector: Collector
    ) {
        var position = 4

        var found = false

        while (position + 8 <= body.size) {
            val id = String(body, position, 4, LATIN1)

            val size = readU32(body, position + 4, true)

            if (size < 0 || position + 8 + size > body.size) {
                break
            }

            val start = position + 8

            if (id !in riffCore) {
                val key = riffNames[id] ?: "INFO $id"

                collector.add(
                    key,
                    decodeBytes(
                        body.copyOfRange(start, start + size.toInt())
                    )
                )
            }

            found = true

            position = start + size.toInt() + (size.toInt() and 1)
        }

        if (found) {
            collector.addFormat("RIFF INFO")
        }
    }
}