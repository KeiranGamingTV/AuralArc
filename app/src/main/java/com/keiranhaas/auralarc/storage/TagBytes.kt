package com.keiranhaas.auralarc.storage

import java.io.IOException
import java.io.OutputStream
import java.nio.ByteBuffer
import java.nio.channels.FileChannel
import java.nio.charset.CharacterCodingException
import java.nio.charset.CodingErrorAction

internal val LATIN1 = Charsets.ISO_8859_1

internal fun readU32(
    bytes: ByteArray,
    offset: Int,
    littleEndian: Boolean
): Long {
    var value = 0L

    for (index in 0 until 4) {
        val byte = bytes[
            if (littleEndian) offset + 3 - index else offset + index
        ].toLong() and 0xFF

        value = (value shl 8) or byte
    }

    return value
}

internal fun u32Bytes(
    value: Long,
    littleEndian: Boolean
): ByteArray {
    val bytes = ByteArray(4)

    for (index in 0 until 4) {
        val shift = if (littleEndian) index * 8 else (3 - index) * 8

        bytes[index] = ((value shr shift) and 0xFF).toByte()
    }

    return bytes
}

internal fun decodeBytes(
    bytes: ByteArray
): String {
    var end = bytes.indexOf(0.toByte())

    if (end < 0) {
        end = bytes.size
    }

    return try {
        Charsets.UTF_8
            .newDecoder()
            .onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT)
            .decode(ByteBuffer.wrap(bytes, 0, end))
            .toString()
            .trim()
    } catch (_: CharacterCodingException) {
        String(bytes, 0, end, Charsets.ISO_8859_1).trim()
    }
}

internal fun leadingYear(
    value: String
): Int? {
    val match = Regex("^\\s*(\\d{4})").find(value)
        ?: return null

    return match.groupValues[1].toIntOrNull()?.takeIf { it > 0 }
}

internal fun leadingNumber(
    value: String
): Int? {
    val match = Regex("^\\s*(\\d{1,5})").find(value)
        ?: return null

    return match.groupValues[1].toIntOrNull()?.takeIf { it > 0 }
}

internal fun FileChannel.readAt(
    position: Long,
    length: Int
): ByteArray {
    if (length <= 0 || position < 0) {
        return ByteArray(0)
    }

    val buffer = ByteBuffer.allocate(length)

    var current = position

    while (buffer.hasRemaining()) {
        val read = read(buffer, current)

        if (read < 0) {
            break
        }

        current += read
    }

    return buffer.array().copyOf(buffer.position())
}

internal fun FileChannel.copyRange(
    out: OutputStream,
    position: Long,
    length: Long
) {
    val buffer = ByteBuffer.allocate(64 * 1024)

    var current = position
    var remaining = length

    while (remaining > 0) {
        buffer.clear()

        if (remaining < buffer.capacity()) {
            buffer.limit(remaining.toInt())
        }

        val read = read(buffer, current)

        if (read <= 0) {
            throw IOException("The audio data ended unexpectedly.")
        }

        out.write(buffer.array(), 0, read)

        current += read
        remaining -= read
    }
}