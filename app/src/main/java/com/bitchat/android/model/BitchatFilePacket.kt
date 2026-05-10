package com.bitchat.android.model

import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * BitchatFilePacket: TLV-encoded file transfer payload for BLE mesh.
 * TLVs:
 *  - 0x01: filename (UTF-8)
 *  - 0x02: file size (8 bytes, UInt64)
 *  - 0x03: mime type (UTF-8)
 *  - 0x04: content (bytes) — may appear multiple times for large files
 *
 * Length field for TLV is 2 bytes (UInt16, big-endian) for all TLVs.
 * For large files, CONTENT is chunked into multiple TLVs of up to 65535 bytes each.
 *
 * Note: The outer BitchatPacket uses version 2 (4-byte payload length), so this
 * TLV payload can exceed 64 KiB even though each TLV value is limited to 65535 bytes.
 * Transport-level fragmentation then splits the final packet for BLE MTU.
 */
data class BitchatFilePacket(
    val fileName: String,
    val fileSize: Long,
    val mimeType: String,
    val content: ByteArray
) {
    private enum class TLVType(val v: UByte) {
        FILE_NAME(0x01u), FILE_SIZE(0x02u), MIME_TYPE(0x03u), CONTENT(0x04u);
        companion object { fun from(value: UByte) = values().find { it.v == value } }
    }

    fun encode(): ByteArray? {
        try {
            android.util.Log.d("BitchatFilePacket", "🔄 Encoding: name=$fileName, size=$fileSize, mime=$mimeType")
            val nameBytes = fileName.toByteArray(Charsets.UTF_8)
            val mimeBytes = mimeType.toByteArray(Charsets.UTF_8)
            
            // Validate bounds for 2-byte TLV lengths
            if (nameBytes.size > 0xFFFF || mimeBytes.size > 0xFFFF) {
                android.util.Log.e("BitchatFilePacket", "❌ TLV field too large (max: 65535)")
                return null
            }
            
            val sizeFieldLen = 8 // UInt64 for FILE_SIZE
            val contentChunks = content.toList().chunked(0xFFFF).map { it.toByteArray() }
            
            // Compute capacity
            var capacity = (1 + 2 + nameBytes.size) + (1 + 2 + sizeFieldLen) + (1 + 2 + mimeBytes.size)
            for (chunk in contentChunks) {
                capacity += (1 + 2 + chunk.size)
            }
            
            val buf = ByteBuffer.allocate(capacity).order(ByteOrder.BIG_ENDIAN)

            // FILE_NAME
            buf.put(TLVType.FILE_NAME.v.toByte())
            buf.putShort(nameBytes.size.toShort())
            buf.put(nameBytes)

            // FILE_SIZE (8 bytes)
            buf.put(TLVType.FILE_SIZE.v.toByte())
            buf.putShort(sizeFieldLen.toShort())
            buf.putLong(fileSize)

            // MIME_TYPE
            buf.put(TLVType.MIME_TYPE.v.toByte())
            buf.putShort(mimeBytes.size.toShort())
            buf.put(mimeBytes)

            // CONTENT (multiple TLVs if needed)
            for (chunk in contentChunks) {
                buf.put(TLVType.CONTENT.v.toByte())
                buf.putShort(chunk.size.toShort())
                buf.put(chunk)
            }

            val result = buf.array()
            android.util.Log.d("BitchatFilePacket", "✅ Encoded successfully: ${result.size} bytes total across ${contentChunks.size} content chunks")
            return result
        } catch (e: Exception) {
            android.util.Log.e("BitchatFilePacket", "❌ Encoding failed: ${e.message}", e)
            return null
        }
    }

    companion object {
        fun decode(data: ByteArray): BitchatFilePacket? {
            android.util.Log.d("BitchatFilePacket", "🔄 Decoding ${data.size} bytes")
            try {
                var off = 0
                var name: String? = null
                var size: Long? = null
                var mime: String? = null
                var contentBytes = ByteArray(0)
                
                while (off + 3 <= data.size) { // minimum TLV header size (type + 2 bytes length)
                    val t = TLVType.from(data[off].toUByte()) ?: return null
                    off += 1
                    
                    if (off + 2 > data.size) return null
                    val len = ((data[off].toInt() and 0xFF) shl 8) or (data[off + 1].toInt() and 0xFF)
                    off += 2
                    
                    if (len < 0 || off + len > data.size) return null
                    val value = data.copyOfRange(off, off + len)
                    off += len
                    
                    when (t) {
                        TLVType.FILE_NAME -> name = String(value, Charsets.UTF_8)
                        TLVType.FILE_SIZE -> {
                            val bb = ByteBuffer.wrap(value).order(ByteOrder.BIG_ENDIAN)
                            size = if (len == 8) bb.long else if (len == 4) bb.int.toLong() else return null
                        }
                        TLVType.MIME_TYPE -> mime = String(value, Charsets.UTF_8)
                        TLVType.CONTENT -> {
                            contentBytes += value
                        }
                    }
                }
                val n = name ?: return null
                val c = contentBytes.takeIf { it.isNotEmpty() } ?: return null
                val s = size ?: c.size.toLong()
                val m = mime ?: "application/octet-stream"
                val result = BitchatFilePacket(n, s, m, c)
                android.util.Log.d("BitchatFilePacket", "✅ Decoded: name=$n, size=$s, mime=$m, content=${c.size} bytes")
                return result
            } catch (e: Exception) {
                android.util.Log.e("BitchatFilePacket", "❌ Decoding failed: ${e.message}", e)
                return null
            }
        }
    }
}

