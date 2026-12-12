package com.example.engine

import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.charset.StandardCharsets
import java.util.Calendar
import java.util.TimeZone

internal object BinaryPrimitives {

    const val SECTOR_SIZE = 2048

    fun putU16LE(buf: ByteArray, offset: Int, value: Int) {
        buf[offset] = (value and 0xFF).toByte()
        buf[offset + 1] = ((value ushr 8) and 0xFF).toByte()
    }

    fun putU16BE(buf: ByteArray, offset: Int, value: Int) {
        buf[offset] = ((value ushr 8) and 0xFF).toByte()
        buf[offset + 1] = (value and 0xFF).toByte()
    }

    fun putBoth16(buf: ByteArray, offset: Int, value: Int) {
        putU16LE(buf, offset, value)
        putU16BE(buf, offset + 2, value)
    }

    fun putU32LE(buf: ByteArray, offset: Int, value: Long) {
        buf[offset] = (value and 0xFF).toByte()
        buf[offset + 1] = ((value ushr 8) and 0xFF).toByte()
        buf[offset + 2] = ((value ushr 16) and 0xFF).toByte()
        buf[offset + 3] = ((value ushr 24) and 0xFF).toByte()
    }

    fun putU32BE(buf: ByteArray, offset: Int, value: Long) {
        buf[offset] = ((value ushr 24) and 0xFF).toByte()
        buf[offset + 1] = ((value ushr 16) and 0xFF).toByte()
        buf[offset + 2] = ((value ushr 8) and 0xFF).toByte()
        buf[offset + 3] = (value and 0xFF).toByte()
    }

    fun putBoth32(buf: ByteArray, offset: Int, value: Long) {
        putU32LE(buf, offset, value)
        putU32BE(buf, offset + 4, value)
    }

    fun putU64LE(buf: ByteArray, offset: Int, value: Long) {
        for (i in 0 until 8) {
            buf[offset + i] = ((value ushr (i * 8)) and 0xFF).toByte()
        }
    }

    fun getU16LE(buf: ByteArray, offset: Int): Int {
        return (buf[offset].toInt() and 0xFF) or ((buf[offset + 1].toInt() and 0xFF) shl 8)
    }

    fun getU32LE(buf: ByteArray, offset: Int): Long {
        return (buf[offset].toLong() and 0xFF) or
            ((buf[offset + 1].toLong() and 0xFF) shl 8) or
            ((buf[offset + 2].toLong() and 0xFF) shl 16) or
            ((buf[offset + 3].toLong() and 0xFF) shl 24)
    }

    fun getU64LE(buf: ByteArray, offset: Int): Long {
        var result = 0L
        for (i in 0 until 8) {
            result = result or ((buf[offset + i].toLong() and 0xFF) shl (i * 8))
        }
        return result
    }

    fun putAsciiPadded(buf: ByteArray, offset: Int, length: Int, text: String, padByte: Byte = 0x20) {
        buf.fill(padByte, offset, offset + length)
        val raw = text.toByteArray(StandardCharsets.US_ASCII)
        val copyLen = minOf(raw.size, length)
        System.arraycopy(raw, 0, buf, offset, copyLen)
    }

    fun putJolietPadded(buf: ByteArray, offset: Int, length: Int, text: String) {
        // Joliet space padding is 0x00 0x20 in UTF-16BE
        var i = 0
        while (i + 1 < length) {
            buf[offset + i] = 0x00
            buf[offset + i + 1] = 0x20
            i += 2
        }
        val raw = text.toByteArray(StandardCharsets.UTF_16BE)
        val copyLen = minOf(raw.size, length - (length % 2))
        System.arraycopy(raw, 0, buf, offset, copyLen)
    }

    fun putIso17DateTime(buf: ByteArray, offset: Int, millis: Long) {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply { timeInMillis = millis }
        val str = "%04d%02d%02d%02d%02d%02d00".format(
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH),
            cal.get(Calendar.HOUR_OF_DAY),
            cal.get(Calendar.MINUTE),
            cal.get(Calendar.SECOND)
        )
        putAsciiPadded(buf, offset, 16, str, 0x30)
        buf[offset + 16] = 0 // UTC offset in 15-min intervals
    }

    fun putIso7DateTime(buf: ByteArray, offset: Int, millis: Long) {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply { timeInMillis = millis }
        buf[offset] = (cal.get(Calendar.YEAR) - 1900).coerceIn(0, 255).toByte()
        buf[offset + 1] = (cal.get(Calendar.MONTH) + 1).toByte()
        buf[offset + 2] = cal.get(Calendar.DAY_OF_MONTH).toByte()
        buf[offset + 3] = cal.get(Calendar.HOUR_OF_DAY).toByte()
        buf[offset + 4] = cal.get(Calendar.MINUTE).toByte()
        buf[offset + 5] = cal.get(Calendar.SECOND).toByte()
        buf[offset + 6] = 0 // GMT offset
    }

    // ECMA-167 4/7.2 CRC-16-CCITT (polynomial 0x1021, initial value 0)
    private val CRC_TABLE = IntArray(256).apply {
        for (i in 0 until 256) {
            var crc = i shl 8
            for (bit in 0 until 8) {
                crc = if ((crc and 0x8000) != 0) {
                    ((crc shl 1) xor 0x1021) and 0xFFFF
                } else {
                    (crc shl 1) and 0xFFFF
                }
            }
            this[i] = crc
        }
    }

    fun udfCrc16(buf: ByteArray, offset: Int, length: Int): Int {
        var crc = 0
        for (i in 0 until length) {
            val b = buf[offset + i].toInt() and 0xFF
            crc = ((crc shl 8) xor CRC_TABLE[((crc ushr 8) xor b) and 0xFF]) and 0xFFFF
        }
        return crc
    }

    fun writeUdfDescriptorTag(
        buf: ByteArray,
        offset: Int,
        tagId: Int,
        descriptorVersion: Int,
        tagSerialNumber: Int,
        tagLocationLba: Long,
        totalDescriptorLength: Int
    ) {
        val crcLen = (totalDescriptorLength - 16).coerceAtLeast(0)
        val crc = udfCrc16(buf, offset + 16, crcLen)

        putU16LE(buf, offset + 0, tagId)
        putU16LE(buf, offset + 2, descriptorVersion)
        buf[offset + 4] = 0 // checksum placeholder
        buf[offset + 5] = 0 // reserved
        putU16LE(buf, offset + 6, tagSerialNumber)
        putU16LE(buf, offset + 8, crc)
        putU16LE(buf, offset + 10, crcLen)
        putU32LE(buf, offset + 12, tagLocationLba)

        var sum = 0
        for (i in 0 until 16) {
            if (i != 4) {
                sum = (sum + (buf[offset + i].toInt() and 0xFF)) and 0xFF
            }
        }
        buf[offset + 4] = sum.toByte()
    }

    fun putUdfDString(buf: ByteArray, offset: Int, fieldLen: Int, text: String) {
        buf.fill(0, offset, offset + fieldLen)
        if (text.isEmpty() || fieldLen < 2) return
        val isLatin1 = text.all { it.code <= 0xFF }
        val maxPayload = fieldLen - 2
        if (isLatin1) {
            val encoded = text.map { it.code.toByte() }.toByteArray()
            val len = minOf(encoded.size, maxPayload)
            buf[offset] = 8
            System.arraycopy(encoded, 0, buf, offset + 1, len)
            buf[offset + fieldLen - 1] = (1 + len).toByte()
        } else {
            val raw = text.toByteArray(StandardCharsets.UTF_16BE)
            val len = minOf(raw.size, maxPayload - (maxPayload % 2))
            buf[offset] = 16
            System.arraycopy(raw, 0, buf, offset + 1, len)
            buf[offset + fieldLen - 1] = (1 + len).toByte()
        }
    }

    fun encodeUdfCs0Identifier(text: String): ByteArray {
        if (text.isEmpty()) return ByteArray(0)
        val isLatin1 = text.all { it.code <= 0xFF }
        return if (isLatin1) {
            ByteArray(1 + text.length).apply {
                this[0] = 8
                for (i in text.indices) this[i + 1] = text[i].code.toByte()
            }
        } else {
            val utf16 = text.toByteArray(StandardCharsets.UTF_16BE)
            ByteArray(1 + utf16.size).apply {
                this[0] = 16
                System.arraycopy(utf16, 0, this, 1, utf16.size)
            }
        }
    }

    fun decodeUdfCs0(bytes: ByteArray, offset: Int, length: Int): String {
        if (length <= 0) return ""
        return when (bytes[offset].toInt() and 0xFF) {
            8 -> String(bytes, offset + 1, length - 1, StandardCharsets.ISO_8859_1)
            16 -> String(bytes, offset + 1, length - 1, StandardCharsets.UTF_16BE)
            else -> String(bytes, offset, length, StandardCharsets.UTF_8)
        }
    }

    fun putUdfTimestamp(buf: ByteArray, offset: Int, millis: Long) {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply { timeInMillis = millis }
        // Type 1 (UTC) in bits 15..12, timezone 0 (signed 12-bit)
        putU16LE(buf, offset + 0, 0x1000)
        putU16LE(buf, offset + 2, cal.get(Calendar.YEAR))
        buf[offset + 4] = (cal.get(Calendar.MONTH) + 1).toByte()
        buf[offset + 5] = cal.get(Calendar.DAY_OF_MONTH).toByte()
        buf[offset + 6] = cal.get(Calendar.HOUR_OF_DAY).toByte()
        buf[offset + 7] = cal.get(Calendar.MINUTE).toByte()
        buf[offset + 8] = cal.get(Calendar.SECOND).toByte()
        buf[offset + 9] = (cal.get(Calendar.MILLISECOND) / 10).toByte()
        buf[offset + 10] = 0
        buf[offset + 11] = 0
    }

    fun putUdfEntityId(
        buf: ByteArray,
        offset: Int,
        flags: Int,
        identifier: String,
        suffixBytes: ByteArray
    ) {
        buf.fill(0, offset, offset + 32)
        buf[offset] = flags.toByte()
        val idBytes = identifier.toByteArray(StandardCharsets.US_ASCII)
        System.arraycopy(idBytes, 0, buf, offset + 1, minOf(idBytes.size, 23))
        System.arraycopy(suffixBytes, 0, buf, offset + 24, minOf(suffixBytes.size, 8))
    }

    fun intToBcd(value: Int): Byte {
        val tens = (value / 10) % 10
        val ones = value % 10
        return ((tens shl 4) or ones).toByte()
    }

    // ECMA-130 / Yellow Book Mode 1 & Mode 2 Form 1 EDC CRC-32 (reflected polynomial 0xD8018001)
    private val EDC_TABLE = IntArray(256).apply {
        val poly = 0xD8018001.toInt()
        for (i in 0 until 256) {
            var crc = i
            for (bit in 0 until 8) {
                crc = if ((crc and 1) != 0) (crc ushr 1) xor poly else (crc ushr 1)
            }
            this[i] = crc
        }
    }

    fun computeEdc(buf: ByteArray, offset: Int, length: Int): Long {
        var edc = 0
        for (i in 0 until length) {
            val b = buf[offset + i].toInt() and 0xFF
            edc = (edc ushr 8) xor EDC_TABLE[(edc xor b) and 0xFF]
        }
        return edc.toLong() and 0xFFFFFFFFL
    }
}
