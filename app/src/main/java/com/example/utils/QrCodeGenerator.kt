package com.example.utils

import android.graphics.Bitmap
import android.graphics.Color
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter

object QrCodeGenerator {
    fun generateQrBitmap(content: String, sizePx: Int = 512): Bitmap? {
        if (content.isBlank()) return null
        return try {
            val hints = mapOf(
                EncodeHintType.MARGIN to 1
            )
            val bitMatrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
            val width = bitMatrix.width
            val height = bitMatrix.height
            val pixels = IntArray(width * height)
            for (y in 0 until height) {
                val offset = y * width
                for (x in 0 until width) {
                    pixels[offset + x] = if (bitMatrix[x, y]) {
                        0xFF1E2448.toInt()
                    } else {
                        Color.WHITE
                    }
                }
            }
            Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).apply {
                setPixels(pixels, 0, width, 0, 0, width, height)
            }
        } catch (_: Exception) {
            null
        }
    }

    fun extractRoomCode(rawValue: String): String? {
        val trimmed = rawValue.trim()
        if (trimmed.matches(Regex("^\\d{6}$"))) {
            return trimmed
        }
        val uriMatch = Regex("(?:quizai://room/|roomCode=|room/)(\\d{6})").find(trimmed)
        if (uriMatch != null) {
            return uriMatch.groupValues[1]
        }
        val sixDigitMatch = Regex("\\b(\\d{6})\\b").find(trimmed)
        return sixDigitMatch?.groupValues?.get(1)
    }
}
