package com.codershubinc.aaxion_mob.core.util

import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel

data class QrMatrix(
    val size: Int,
    val modules: BooleanArray
) {
    fun isDark(x: Int, y: Int): Boolean {
        if (x !in 0 until size || y !in 0 until size) return false
        return modules[y * size + x]
    }
}

/**
 * Pure JVM QR code matrix encoder backed by ZXing (`com.google.zxing:core`).
 */
object QrCodeMatrixEncoder {
    fun encode(content: String, marginModules: Int = 1): QrMatrix? {
        val trimmed = content.trim()
        if (trimmed.isBlank()) return null
        return runCatching {
            val hints = mapOf(
                EncodeHintType.CHARACTER_SET to "UTF-8",
                EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M,
                EncodeHintType.MARGIN to marginModules.coerceAtLeast(0)
            )
            val bitMatrix = QRCodeWriter().encode(trimmed, BarcodeFormat.QR_CODE, 0, 0, hints)
            val size = minOf(bitMatrix.width, bitMatrix.height)
            val modules = BooleanArray(size * size) { idx ->
                val x = idx % size
                val y = idx / size
                bitMatrix.get(x, y)
            }
            QrMatrix(size = size, modules = modules)
        }.getOrNull()
    }
}
