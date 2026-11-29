package com.keiranhaas.auralarc.storage

import java.nio.channels.FileChannel

internal object WmaTags {
    fun read(
        ch: FileChannel
    ): CustomTags? {
        val head = ch.readAt(0, 30)

        if (head.size < 30) {
            return null
        }

        val objectCount = readU32(head, 24, true)

        var position = 30L

        var title = ""
        var artist = ""
        val extended = HashMap<String, String>()

        fun utf16(bytes: ByteArray, from: Int, length: Int): String {
            if (length <= 0 || from + length > bytes.size) {
                return ""
            }

            return String(bytes, from, length, Charsets.UTF_16LE)
                .trimEnd('\u0000')
                .trim()
        }

        var index = 0L

        while (index < objectCount) {
            val header = ch.readAt(position, 24)

            if (header.size < 24) {
                break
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

                    title = utf16(body, 10, titleLength)
                    artist = utf16(body, 10 + titleLength, authorLength)
                }
            } else if (first == 0x40 && second == 0xA4) {
                val body = ch.readAt(position + 24, (size - 24).toInt())

                if (body.size >= 2) {
                    fun word(at: Int): Int {
                        return (body[at].toInt() and 0xFF) or
                                ((body[at + 1].toInt() and 0xFF) shl 8)
                    }

                    var cursor = 2
                    val count = word(0)

                    repeat(count) {
                        if (cursor + 2 > body.size) {
                            return@repeat
                        }

                        val nameLength = word(cursor)
                        cursor += 2

                        val name = utf16(body, cursor, nameLength)
                        cursor += nameLength

                        if (cursor + 4 > body.size) {
                            return@repeat
                        }

                        val type = word(cursor)
                        val valueLength = word(cursor + 2)
                        cursor += 4

                        if (cursor + valueLength > body.size) {
                            return@repeat
                        }

                        val value = when (type) {
                            0 -> utf16(body, cursor, valueLength)

                            2, 3 -> if (valueLength >= 4) {
                                readU32(body, cursor, true).toString()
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

                        if (value.isNotBlank()) {
                            extended[name] = value
                        }
                    }
                }
            }

            position += size
            index += 1
        }

        fun ext(vararg names: String): String {
            for (name in names) {
                val value = extended[name]

                if (!value.isNullOrBlank()) {
                    return value
                }
            }

            return ""
        }

        return CustomTags(
            title = title.ifBlank { ext("Title", "title") },
            artist = artist.ifBlank { ext("Author", "author") },
            album = ext("WM/AlbumTitle"),
            albumArtist = ext("WM/AlbumArtist"),
            genre = ext("WM/Genre"),
            year = leadingYear(ext("WM/Year", "date")),
            trackNumber = leadingNumber(ext("WM/TrackNumber", "WM/Track")),
            discNumber = leadingNumber(ext("WM/PartOfSet"))
        ).takeUnless { it.isEmpty }
    }
}