package com.pickle.karaoke

import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** v1.0.7 `폰으로 키 보내기` QR 코드 생성 테스트(생성한 격자를 zxing으로 다시 디코드해 주소 일치 확인). */
class QrCodeBitmapTest {

    private val url = "http://192.168.43.12:8787/k/Ab12Cd"
    private val url2 = "http://10.0.0.7:8787/k/Zz99Yy"

    @Test
    fun encodesUrlIntoSquareMatrix() {
        val m = QrCodeBitmap.encodeMatrix(url, 720)
        assertNotNull(m)
        assertEquals(720, m!!.width)
        assertEquals(720, m.height)
    }

    @Test
    fun pixelsDecodeBackToExactUrl() {
        val matrix = QrCodeBitmap.encodeMatrix(url, 640)!!
        val pixels = QrCodeBitmap.toPixels(matrix)
        val source = RGBLuminanceSource(matrix.width, matrix.height, pixels)
        val bitmap = BinaryBitmap(HybridBinarizer(source))
        val result = MultiFormatReader().decode(bitmap, mapOf(DecodeHintType.TRY_HARDER to true))
        assertEquals(url, result.text)
    }

    @Test
    fun hotspotStyleUrlAlsoDecodes() {
        val matrix = QrCodeBitmap.encodeMatrix(url2, 480)!!
        val pixels = QrCodeBitmap.toPixels(matrix)
        val bitmap = BinaryBitmap(HybridBinarizer(RGBLuminanceSource(matrix.width, matrix.height, pixels)))
        assertEquals(url2, MultiFormatReader().decode(bitmap).text)
    }

    @Test
    fun differentUrlsProduceDifferentCodes() {
        val a = QrCodeBitmap.encodeMatrix(url, 360)!!
        val b = QrCodeBitmap.encodeMatrix(url2, 360)!!
        var diff = 0
        for (y in 0 until 360) for (x in 0 until 360) if (a.get(x, y) != b.get(x, y)) diff++
        assertTrue("서로 다른 주소는 다른 QR이어야 합니다", diff > 100)
    }

    @Test
    fun hasWhiteQuietZoneAroundCode() {
        val m = QrCodeBitmap.encodeMatrix(url, 400)!!
        // 여백(4모듈) 때문에 맨 윗줄·왼쪽 열·맨 아랫줄·오른쪽 열은 모두 흰색이어야 한다.
        for (x in 0 until m.width) {
            assertFalse("top row", m.get(x, 0))
            assertFalse("bottom row", m.get(x, m.height - 1))
        }
        for (y in 0 until m.height) {
            assertFalse("left col", m.get(0, y))
            assertFalse("right col", m.get(m.width - 1, y))
        }
        // 검은 모듈이 실제로 존재한다
        var black = 0
        for (y in 0 until m.height) for (x in 0 until m.width) if (m.get(x, y)) black++
        assertTrue(black > 1000)
        assertTrue("검은 영역이 흰 여백보다 작아야 합니다", black < m.width * m.height / 2)
    }

    @Test
    fun blankOrZeroSizeReturnsNull() {
        assertNull(QrCodeBitmap.encodeMatrix(""))
        assertNull(QrCodeBitmap.encodeMatrix("   "))
        assertNull(QrCodeBitmap.encodeMatrix(url, 0))
        assertNull(QrCodeBitmap.encodeMatrix(url, -10))
    }

    @Test
    fun pixelsUseBlackAndWhiteOnly() {
        val m = QrCodeBitmap.encodeMatrix(url, 240)!!
        val pixels = QrCodeBitmap.toPixels(m)
        assertEquals(m.width * m.height, pixels.size)
        for (p in pixels) {
            assertTrue(p == 0xFFFFFFFF.toInt() || p == 0xFF000000.toInt())
        }
    }
}
