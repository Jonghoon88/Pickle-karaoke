package com.pickle.karaoke

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.Socket
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference

/**
 * v1.0.7 `폰으로 키 보내기`: 일회성 로컬 HTTP 서버·토큰·폼 HTML·키 검증·IP 후보 선별 테스트.
 * (테스트용 가짜 키 문자열이며 실제 API 키가 아니다.)
 */
class KeyTransferServerTest {

    private val token = "Ab12Cd"
    private val sampleKey = "AIzaSyA1b2C3d4E5f6G7h8I9j0KlMnOpQrStUvW"

    // ---------------------------------------------------------- 토큰 · URL
    @Test
    fun tokenIsSixSafeAlphanumericChars() {
        repeat(100) {
            val t = KeyTransferServer.generateToken()
            assertEquals(KeyTransferProtocol.TOKEN_LENGTH, t.length)
            assertTrue(t.all { c -> c in KeyTransferProtocol.TOKEN_ALPHABET })
            assertFalse(t.contains('0') || t.contains('O') || t.contains('1') || t.contains('l') || t.contains('I'))
        }
        val many = (1..30).map { KeyTransferServer.generateToken() }.toSet()
        assertTrue("토큰이 매번 달라야 합니다", many.size > 1)
    }

    @Test
    fun buildsTokenPathAndUrl() {
        assertEquals("/k/Ab12Cd", KeyTransferProtocol.pathFor(token))
        assertEquals(
            "http://192.168.43.12:8787/k/Ab12Cd",
            KeyTransferProtocol.buildUrl("192.168.43.12", 8787, token),
        )
    }

    // ---------------------------------------------------------- 요청 줄 파싱
    @Test
    fun parsesHttpRequestLine() {
        assertEquals("GET" to "/k/Ab12Cd", KeyTransferProtocol.parseRequestLine("GET /k/Ab12Cd HTTP/1.1"))
        assertEquals("POST" to "/k/Ab12Cd", KeyTransferProtocol.parseRequestLine("POST /k/Ab12Cd?x=1 HTTP/1.1"))
        assertEquals("GET" to "/k/Ab12Cd", KeyTransferProtocol.parseRequestLine("  get   /k/Ab12Cd  HTTP/1.1  "))
        assertEquals(
            "GET" to "/k/Ab12Cd",
            KeyTransferProtocol.parseRequestLine("GET http://192.168.0.5:8787/k/Ab12Cd HTTP/1.1"),
        )
        assertNull(KeyTransferProtocol.parseRequestLine("garbage"))
        assertNull(KeyTransferProtocol.parseRequestLine("GET"))
        assertNull(KeyTransferProtocol.parseRequestLine("GET relative HTTP/1.1"))
        assertNull(KeyTransferProtocol.parseRequestLine("123 /k/Ab12Cd HTTP/1.1"))
    }

    // ---------------------------------------------------------- 일회성 토큰 검증
    @Test
    fun tokenMustMatchExactly() {
        assertTrue(KeyTransferProtocol.isAuthorized("/k/Ab12Cd", "Ab12Cd"))
        assertFalse("대소문자 구분", KeyTransferProtocol.isAuthorized("/k/ab12cd", "Ab12Cd"))
        assertFalse(KeyTransferProtocol.isAuthorized("/k/Ab12Cd/", "Ab12Cd"))
        assertFalse(KeyTransferProtocol.isAuthorized("/k/Ab12CdX", "Ab12Cd"))
        assertFalse(KeyTransferProtocol.isAuthorized("/k/", "Ab12Cd"))
        assertFalse(KeyTransferProtocol.isAuthorized("/", "Ab12Cd"))
        assertFalse(KeyTransferProtocol.isAuthorized("/k/Ab12Cd", ""))
        assertFalse(KeyTransferProtocol.isAuthorized("/k/", ""))
        assertFalse(KeyTransferProtocol.isAuthorized("/other", "Ab12Cd"))
    }

    // ---------------------------------------------------------- 폼 본문 · 키 검증
    @Test
    fun extractsKeyFromFormUrlEncodedBody() {
        assertEquals(sampleKey, KeyTransferProtocol.extractKeyFromBody("key=$sampleKey"))
        assertEquals(sampleKey, KeyTransferProtocol.extractKeyFromBody("foo=1&key=$sampleKey&bar=2"))
        assertEquals("AIza Sy", KeyTransferProtocol.extractKeyFromBody("key=AIza+Sy"))
        assertEquals("", KeyTransferProtocol.extractKeyFromBody(""))
        assertEquals("", KeyTransferProtocol.extractKeyFromBody("other=1"))
        assertEquals("", KeyTransferProtocol.extractKeyFromBody("key="))
    }

    @Test
    fun sanitizeKeyStripsWhitespaceAndControlChars() {
        assertEquals(sampleKey, YouTubeDataApi.sanitizeKey(" \n$sampleKey\t\r "))
        assertEquals("abc", YouTubeDataApi.sanitizeKey(" a b\nc "))
        assertEquals("", YouTubeDataApi.sanitizeKey(null))
        assertEquals("", YouTubeDataApi.sanitizeKey("   "))
    }

    @Test
    fun keyFormatValidation() {
        assertTrue(YouTubeDataApi.isValidKeyFormat(sampleKey))
        assertTrue(YouTubeDataApi.isValidKeyFormat("AIzaSyA-B_C123456"))
        assertFalse("너무 짧음", YouTubeDataApi.isValidKeyFormat("short"))
        assertFalse("너무 김", YouTubeDataApi.isValidKeyFormat("A".repeat(YouTubeDataApi.MAX_API_KEY_LENGTH + 1)))
        assertFalse("한글 불가", YouTubeDataApi.isValidKeyFormat("AIzaSy한글키테스트1234567"))
        assertFalse("공백 불가", YouTubeDataApi.isValidKeyFormat("AIzaSy ABCDEFGHIJKLMN"))
        assertFalse("특수문자 불가", YouTubeDataApi.isValidKeyFormat("AIzaSyABC!@#1234567890"))
        assertFalse("빈 값", YouTubeDataApi.isValidKeyFormat(""))
    }

    @Test
    fun checkKeyClassifiesProblems() {
        assertEquals(KeyTransferProtocol.KeyCheck.OK, KeyTransferProtocol.checkKey(sampleKey))
        assertEquals(KeyTransferProtocol.KeyCheck.OK, KeyTransferProtocol.checkKey(" $sampleKey\n"))
        assertEquals(KeyTransferProtocol.KeyCheck.EMPTY, KeyTransferProtocol.checkKey(""))
        assertEquals(KeyTransferProtocol.KeyCheck.EMPTY, KeyTransferProtocol.checkKey("   \n"))
        assertEquals(KeyTransferProtocol.KeyCheck.TOO_SHORT, KeyTransferProtocol.checkKey("AIzaSy123"))
        assertEquals(
            KeyTransferProtocol.KeyCheck.TOO_LONG,
            KeyTransferProtocol.checkKey("A".repeat(YouTubeDataApi.MAX_API_KEY_LENGTH + 1)),
        )
        assertEquals(KeyTransferProtocol.KeyCheck.INVALID_CHARS, KeyTransferProtocol.checkKey("AIzaSy한글1234567890"))
    }

    // ---------------------------------------------------------- 순수 응답 처리
    @Test
    fun getWithWrongTokenIs404AndShowsNoForm() {
        val accepted = ArrayList<String>()
        val res = KeyTransferProtocol.handle(
            KeyTransferProtocol.Request("GET", "/k/Wrong1"),
            token,
        ) { accepted.add(it) }
        assertEquals(404, res.status)
        assertTrue(accepted.isEmpty())
        assertFalse(res.stopServer)
        assertFalse(res.body.contains("YouTube Data API v3 키"))
        assertFalse(res.body.contains("<form"))
    }

    @Test
    fun getWithTokenReturnsMobileDarkKoreanForm() {
        val res = KeyTransferProtocol.handle(KeyTransferProtocol.Request("GET", "/k/$token"), token)
        assertEquals(200, res.status)
        assertTrue(res.contentType.startsWith("text/html"))
        assertFalse(res.stopServer)
        val html = res.body
        assertTrue(html.contains("<!DOCTYPE html>"))
        assertTrue(html.contains("name=\"viewport\""))
        assertTrue(html.contains("lang=\"ko\""))
        assertTrue(html.contains("action=\"/k/$token\""))
        assertTrue(html.contains("method=\"post\""))
        assertTrue(html.contains("name=\"key\""))
        assertTrue(html.contains("type=\"password\""))
        assertTrue(html.contains("YouTube Data API v3 키"))
        assertTrue(html.contains(">전송<"))
        assertTrue("다크 배경", html.contains("#0D0F12"))
        assertTrue("보기/숨기기 토글", html.contains("보기") && html.contains("숨기기"))
        assertTrue("붙여넣기 자동 평문 표시 스크립트", html.contains("addEventListener('paste'"))
    }

    @Test
    fun formEscapesErrorAndToken() {
        val html = KeyTransferProtocol.formHtml("Ab12Cd", "<script>alert(1)</script>")
        assertFalse(html.contains("<script>alert(1)</script>"))
        assertTrue(html.contains("&lt;script&gt;alert(1)&lt;/script&gt;"))
        assertEquals("&lt;&amp;&gt;&quot;&#39;", KeyTransferProtocol.escapeHtml("<&>\"'"))
    }

    @Test
    fun postValidKeyCallsCallbackOnceAndNeverEchoesKey() {
        val accepted = ArrayList<String>()
        val res = KeyTransferProtocol.handle(
            KeyTransferProtocol.Request("POST", "/k/$token", "key=+$sampleKey+%0A"),
            token,
        ) { accepted.add(it) }
        assertEquals(200, res.status)
        assertTrue(res.stopServer)
        assertEquals(listOf(sampleKey), accepted)
        val html = res.body
        assertTrue(html.contains("저장했습니다"))
        assertTrue(html.contains("설정됨 · YouTube API 임베드 허용 필터 사용 중"))
        assertFalse("응답에 키 값이 남으면 안 됩니다", html.contains(sampleKey))
        assertFalse("응답에 키 일부가 남으면 안 됩니다", html.contains(sampleKey.substring(0, 12)))
    }

    @Test
    fun postInvalidKeyReturns400WithoutCallbackAndWithoutEcho() {
        val tooShort = "AIzaSy123"
        for ((body, errorText) in listOf(
            "key=" to KeyTransferProtocol.ERROR_EMPTY,
            "key=$tooShort" to KeyTransferProtocol.ERROR_LENGTH,
            "key=AIzaSy%ED%95%9C%EA%B8%80%ED%82%A41234567890" to KeyTransferProtocol.ERROR_CHARS,
        )) {
            val accepted = ArrayList<String>()
            val res = KeyTransferProtocol.handle(
                KeyTransferProtocol.Request("POST", "/k/$token", body),
                token,
            ) { accepted.add(it) }
            assertEquals("본문: $body", 400, res.status)
            assertFalse(res.stopServer)
            assertTrue(accepted.isEmpty())
            assertTrue(res.body.contains(errorText))
            assertFalse("오류 응답에 입력값을 다시 쓰지 않습니다", res.body.contains(tooShort))
            assertFalse(res.body.contains("한글키"))
        }
    }

    @Test
    fun postWithWrongTokenDoesNotAccept() {
        val accepted = ArrayList<String>()
        val res = KeyTransferProtocol.handle(
            KeyTransferProtocol.Request("POST", "/k/Nope99", "key=$sampleKey"),
            token,
        ) { accepted.add(it) }
        assertEquals(404, res.status)
        assertFalse(res.stopServer)
        assertTrue(accepted.isEmpty())
        assertFalse(res.body.contains(sampleKey))
    }

    @Test
    fun otherMethodsAreRejected() {
        val res = KeyTransferProtocol.handle(KeyTransferProtocol.Request("PUT", "/k/$token", "key=$sampleKey"), token)
        assertEquals(405, res.status)
        assertFalse(res.stopServer)
        assertEquals("GET, POST", res.headers["Allow"])
        assertFalse(res.body.contains(sampleKey))
    }

    // ---------------------------------------------------------- 로컬 IP 후보 선별
    @Test
    fun selectsWifiOverCellularAndSkipsNonPrivate() {
        val wifi = InterfaceSnapshot("wlan0", "wlan0", ipv4Addresses = listOf("192.168.43.12"))
        val cell = InterfaceSnapshot("rmnet_data0", "rmnet_data0", ipv4Addresses = listOf("10.20.30.40"))
        assertEquals("192.168.43.12", KeyTransferNetwork.selectBestIpv4(listOf(cell, wifi)))

        val loopback = InterfaceSnapshot("lo", "lo", isLoopback = true, ipv4Addresses = listOf("127.0.0.1"))
        assertNull(KeyTransferNetwork.selectBestIpv4(listOf(loopback)))
        assertNull(KeyTransferNetwork.selectBestIpv4(emptyList()))
        val linkLocal = InterfaceSnapshot("wlan0", "wlan0", ipv4Addresses = listOf("169.254.10.3"))
        assertNull(KeyTransferNetwork.selectBestIpv4(listOf(linkLocal)))
        val publicIp = InterfaceSnapshot("wlan0", "wlan0", ipv4Addresses = listOf("8.8.4.4"))
        assertNull(KeyTransferNetwork.selectBestIpv4(listOf(publicIp)))
    }

    @Test
    fun prefersWifiThenHotspotApThenEthernetAndUsbTethering() {
        val ap = InterfaceSnapshot("ap0", "ap0", ipv4Addresses = listOf("192.168.1.5"))
        val wifi = InterfaceSnapshot("wlan0", "wlan0", ipv4Addresses = listOf("10.0.0.7"))
        assertEquals("wlan0 우선", "10.0.0.7", KeyTransferNetwork.selectBestIpv4(listOf(ap, wifi)))

        val swlan = InterfaceSnapshot("swlan0", "swlan0", ipv4Addresses = listOf("192.168.49.1"))
        assertEquals("핫스팟 ap 우선", "192.168.49.1", KeyTransferNetwork.selectBestIpv4(listOf(ap, swlan)))

        val eth = InterfaceSnapshot("eth0", "eth0", ipv4Addresses = listOf("172.20.10.2"))
        val cell = InterfaceSnapshot("rmnet_data0", "rmnet_data0", ipv4Addresses = listOf("10.20.30.40"))
        assertEquals("핫스팟 ap가 이더넷보다 우선", "192.168.1.5", KeyTransferNetwork.selectBestIpv4(listOf(ap, eth)))
        assertEquals("USB/이더넷 아이폰 핫스팟 대역", "172.20.10.2", KeyTransferNetwork.selectBestIpv4(listOf(eth, cell)))

        val rndis = InterfaceSnapshot("rndis0", "rndis0", ipv4Addresses = listOf("192.168.42.129"))
        assertEquals("이더넷이 USB 테더링보다 우선", "172.20.10.2", KeyTransferNetwork.selectBestIpv4(listOf(eth, rndis)))
        assertEquals("USB 테더링", "192.168.42.129", KeyTransferNetwork.selectBestIpv4(listOf(rndis, cell)))
    }

    @Test
    fun skipsDownVirtualAndNonPrivateAddresses() {
        val down = InterfaceSnapshot("wlan0", "wlan0", isUp = false, ipv4Addresses = listOf("192.168.0.9"))
        val virtual = InterfaceSnapshot("wlan1", "wlan1", isVirtual = true, ipv4Addresses = listOf("192.168.0.10"))
        val eth = InterfaceSnapshot("eth0", "eth0", ipv4Addresses = listOf("192.168.0.11", "10.1.2.3"))
        assertEquals("192.168.0.11", KeyTransferNetwork.selectBestIpv4(listOf(down, virtual, eth)))
    }

    @Test
    fun privateRangeClassification() {
        assertTrue(KeyTransferNetwork.isPrivateIpv4("192.168.0.1"))
        assertTrue(KeyTransferNetwork.isPrivateIpv4("10.255.255.1"))
        assertTrue(KeyTransferNetwork.isPrivateIpv4("172.16.0.1"))
        assertTrue(KeyTransferNetwork.isPrivateIpv4("172.31.255.254"))
        assertFalse(KeyTransferNetwork.isPrivateIpv4("172.15.0.1"))
        assertFalse(KeyTransferNetwork.isPrivateIpv4("172.32.0.1"))
        assertFalse(KeyTransferNetwork.isPrivateIpv4("169.254.1.1"))
        assertFalse(KeyTransferNetwork.isPrivateIpv4("8.8.8.8"))
        assertFalse(KeyTransferNetwork.isPrivateIpv4("not-an-ip"))
        assertFalse(KeyTransferNetwork.isPrivateIpv4("192.168.0.999"))
    }

    // ---------------------------------------------------------- 실제 소켓 통합(루프백)
    private fun http(port: Int, request: String): String {
        Socket("127.0.0.1", port).use { s ->
            s.soTimeout = 3000
            val out = s.getOutputStream()
            out.write(request.toByteArray(Charsets.UTF_8))
            out.flush()
            return s.getInputStream().readBytes().toString(Charsets.UTF_8)
        }
    }

    private fun postRequest(path: String, body: String): String {
        val len = body.toByteArray(Charsets.UTF_8).size
        return "POST $path HTTP/1.1\r\nHost: 127.0.0.1\r\n" +
            "Content-Type: application/x-www-form-urlencoded\r\nContent-Length: $len\r\nConnection: close\r\n\r\n$body"
    }

    private fun awaitTrue(timeoutMs: Long, cond: () -> Boolean): Boolean {
        val end = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < end) {
            if (cond()) return true
            Thread.sleep(20)
        }
        return cond()
    }

    private fun connectionRefused(port: Int): Boolean = try {
        Socket("127.0.0.1", port).use { false }
    } catch (_: Exception) {
        true
    }

    @Test
    fun liveServerServesFormAcceptsKeyAndStopsImmediately() {
        val received = AtomicReference<String>()
        val latch = CountDownLatch(1)
        val server = KeyTransferServer(
            token = "Test9x",
            timeoutMs = 15_000,
            preferredPorts = 0..0,
            onKeyReceived = { key ->
                received.set(key)
                latch.countDown()
            },
        )
        server.start()
        try {
            assertTrue("임시 포트 바인딩", server.port > 0)

            val get = http(server.port, "GET /k/Test9x HTTP/1.1\r\nHost: 127.0.0.1\r\nConnection: close\r\n\r\n")
            assertTrue(get.startsWith("HTTP/1.1 200"))
            assertTrue(get.contains("YouTube Data API v3 키"))
            assertTrue(get.contains("action=\"/k/Test9x\""))
            assertTrue(get.contains("Cache-Control: no-store"))

            val wrong = http(server.port, "GET /k/Wrong1 HTTP/1.1\r\nHost: 127.0.0.1\r\nConnection: close\r\n\r\n")
            assertTrue(wrong.startsWith("HTTP/1.1 404"))
            assertTrue(server.isRunning)

            val bad = http(server.port, postRequest("/k/Test9x", "key=short"))
            assertTrue(bad.startsWith("HTTP/1.1 400"))
            assertTrue(server.isRunning)
            assertNull(received.get())

            val ok = http(server.port, postRequest("/k/Test9x", "key=$sampleKey"))
            assertTrue(ok.startsWith("HTTP/1.1 200"))
            assertTrue(ok.contains("저장했습니다"))
            assertFalse(ok.contains(sampleKey))
            assertTrue(latch.await(3, TimeUnit.SECONDS))
            assertEquals(sampleKey, received.get())
            assertTrue("전송 성공 후 서버가 즉시 멈춰야 합니다", awaitTrue(3000) { !server.isRunning })
            assertTrue("소켓도 닫혀야 합니다", connectionRefused(server.port))
        } finally {
            server.stop()
        }
    }

    @Test
    fun liveServerTimesOutAfterConfiguredDuration() {
        val timedOut = CountDownLatch(1)
        val server = KeyTransferServer(
            token = "Time7x",
            timeoutMs = 250,
            preferredPorts = 0..0,
            onKeyReceived = {},
            onTimeout = { timedOut.countDown() },
        )
        server.start()
        try {
            assertTrue("타임아웃 콜백", timedOut.await(3, TimeUnit.SECONDS))
            assertTrue("타임아웃 후 종료", awaitTrue(2000) { !server.isRunning })
            assertTrue(connectionRefused(server.port))
        } finally {
            server.stop()
        }
    }

    @Test
    fun stopClosesServerBeforeTimeout() {
        val server = KeyTransferServer(
            token = "Stop7x",
            timeoutMs = 15_000,
            preferredPorts = 0..0,
            onKeyReceived = {},
        )
        server.start()
        val port = server.port
        assertTrue(server.isRunning)
        server.stop()
        assertFalse(server.isRunning)
        assertTrue(connectionRefused(port))
        // 여러 번 불러도 안전
        server.stop()
    }

    @Test
    fun findBestLocalIpv4DoesNotCrash() {
        // 환경에 따라 null일 수 있지만 예외 없이 사설 IPv4 또는 null을 돌려줘야 한다.
        val ip = KeyTransferServer.findBestLocalIpv4()
        if (ip != null) assertNotNull(ip)
        assertTrue(ip == null || KeyTransferNetwork.isPrivateIpv4(ip))
    }
}
