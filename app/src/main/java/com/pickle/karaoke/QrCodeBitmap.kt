package com.pickle.karaoke

import android.graphics.Bitmap
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.common.BitMatrix
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel

/**
 * `폰으로 키 보내기` 주소를 큰 QR 코드 비트맵으로 만든다.
 *
 * - `com.google.zxing:core`만 사용하며 카메라 권한은 필요 없다(화면에 그려 휴대폰 카메라로 찍는 방식).
 * - [encodeMatrix]·[toPixels]는 Android 클래스에 기대지 않는 순수 계산이라 JVM 단위 테스트에서 다시 디코드해 검증할 수 있다.
 * - [render]만 Android `Bitmap`을 만든다.
 */
object QrCodeBitmap {
    const val DEFAULT_SIZE_PX = 720
    const val QUIET_ZONE_MODULES = 4

    private const val BACKGROUND_ARGB = 0xFFFFFFFF.toInt()
    private const val FOREGROUND_ARGB = 0xFF000000.toInt()

    /** QR 코드 흑백 격자. 실패하면 null. */
    fun encodeMatrix(text: String, sizePx: Int = DEFAULT_SIZE_PX): BitMatrix? {
        if (text.isBlank() || sizePx <= 0) return null
        val hints = HashMap<EncodeHintType, Any>()
        hints[EncodeHintType.CHARACTER_SET] = "UTF-8"
        hints[EncodeHintType.ERROR_CORRECTION] = ErrorCorrectionLevel.M
        hints[EncodeHintType.MARGIN] = QUIET_ZONE_MODULES
        return try {
            QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
        } catch (_: Exception) {
            null
        }
    }

    /** 격자를 ARGB 픽셀 배열로 바꾼다(검은 모듈 = foreground, 나머지 = 흰 여백). */
    fun toPixels(
        matrix: BitMatrix,
        background: Int = BACKGROUND_ARGB,
        foreground: Int = FOREGROUND_ARGB,
    ): IntArray {
        val w = matrix.width
        val h = matrix.height
        val pixels = IntArray(w * h)
        for (y in 0 until h) {
            val row = y * w
            for (x in 0 until w) {
                pixels[row + x] = if (matrix.get(x, y)) foreground else background
            }
        }
        return pixels
    }

    /** 화면에 넣을 QR 비트맵. 실패하면 null. */
    fun render(text: String, sizePx: Int = DEFAULT_SIZE_PX): Bitmap? {
        val matrix = encodeMatrix(text, sizePx) ?: return null
        val pixels = toPixels(matrix)
        return try {
            Bitmap.createBitmap(pixels, matrix.width, matrix.height, Bitmap.Config.ARGB_8888)
        } catch (_: Exception) {
            null
        }
    }
}
