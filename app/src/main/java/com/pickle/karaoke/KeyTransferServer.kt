package com.pickle.karaoke

import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.Inet4Address
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketTimeoutException
import java.net.URLDecoder
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Locale

/**
 * 휴대폰으로 YouTube Data API v3 키를 보내는 **일회성 로컬 HTTP 수신기**(순수 Kotlin — Android 의존성 없음).
 *
 * - 같은 Wi-Fi/핫스팟 안에서만 닿는 `0.0.0.0` 바인딩 임시 서버를 열고, 6자리 일회성 토큰 경로(`/k/<token>`)로만
 *   폼을 보여 주고 키를 받는다. 토큰이 틀리면 404로 응답하며 아무것도 저장하지 않는다.
 * - 키를 받으면 [onKeyReceived]로만 넘기고, HTTP 응답·HTML 어디에도 키 값을 다시 쓰지 않는다.
 * - 전송 성공·[stop] 호출·[timeoutMs] 경과 중 먼저 오는 시점에 소켓을 즉시 닫는다.
 *
 * 요청 파싱·토큰 검증·폼 HTML 생성·키 검증은 [KeyTransferProtocol], IP 후보 선별은 [KeyTransferNetwork]에 분리해
 * 단위 테스트가 실제 소켓 없이도 검증할 수 있게 했다.
 */
class KeyTransferServer(
    private val token: String,
    private val timeoutMs: Long = DEFAULT_TIMEOUT_MS,
    private val preferredPorts: IntRange = DEFAULT_PORT_RANGE,
    private val onKeyReceived: (String) -> Unit,
    private val onTimeout: () -> Unit = {},
    private val clock: () -> Long = { System.currentTimeMillis() },
) {
    @Volatile
    private var serverSocket: ServerSocket? = null

    @Volatile
    private var clientSocket: Socket? = null

    @Volatile
    private var running: Boolean = false

    @Volatile
    private var stopRequested: Boolean = false

    @Volatile
    private var timeoutFired: Boolean = false

    private var acceptThread: Thread? = null
    private var deadline: Long = 0L

    /** 실제로 바인딩된 로컬 포트. [start] 뒤에 유효하다. */
    @Volatile
    var port: Int = 0
        private set

    val isRunning: Boolean get() = running

    /** 서버를 열고 수신 스레드를 시작한다. 포트를 열지 못하면 [IOException]. */
    @Synchronized
    fun start() {
        if (running) return
        val sock = bindSocket()
        serverSocket = sock
        port = sock.localPort
        stopRequested = false
        timeoutFired = false
        deadline = clock() + timeoutMs
        running = true
        acceptThread = Thread({ acceptLoop(sock) }, "KeyTransferServer").also {
            it.isDaemon = true
            it.start()
        }
    }

    /** 수신 스레드와 소켓을 즉시 닫는다. 여러 번 불러도 안전하다. */
    fun stop() {
        stopRequested = true
        running = false
        closeQuietly(clientSocket)
        closeQuietly(serverSocket)
        val t = acceptThread
        acceptThread = null
        if (t != null && t !== Thread.currentThread()) {
            try {
                t.join(1000)
            } catch (_: InterruptedException) {
                Thread.currentThread().interrupt()
            }
        }
    }

    private fun bindSocket(): ServerSocket {
        var lastError: Exception? = null
        for (p in preferredPorts) {
            val s = tryBind(p)
            if (s != null) return s
            lastError = IOException("포트 $p 사용 불가")
        }
        // 선호 포트가 모두 사용 중이면 OS가 고르는 임시 포트로 연다.
        val ephemeral = tryBind(0)
        if (ephemeral != null) return ephemeral
        throw IOException("로컬 키 전송 서버를 열지 못했습니다", lastError)
    }

    private fun tryBind(p: Int): ServerSocket? {
        var s: ServerSocket? = null
        return try {
            s = ServerSocket()
            s.reuseAddress = true
            s.bind(InetSocketAddress("0.0.0.0", p))
            s
        } catch (_: Exception) {
            closeQuietly(s)
            null
        }
    }

    private fun acceptLoop(sock: ServerSocket) {
        try {
            sock.soTimeout = ACCEPT_POLL_MS
            while (!stopRequested && running) {
                if (clock() >= deadline) {
                    running = false
                    if (!timeoutFired) {
                        timeoutFired = true
                        try {
                            onTimeout()
                        } catch (_: Exception) {
                        }
                    }
                    return
                }
                val client = try {
                    sock.accept()
                } catch (_: SocketTimeoutException) {
                    continue
                } catch (_: Exception) {
                    break
                }
                clientSocket = client
                try {
                    handleClient(client)
                } catch (_: Exception) {
                } finally {
                    clientSocket = null
                    closeQuietly(client)
                }
            }
        } finally {
            running = false
            closeQuietly(sock)
        }
    }

    private fun handleClient(client: Socket) {
        client.soTimeout = SOCKET_READ_TIMEOUT_MS
        val input = client.getInputStream()
        val requestLine = readLine(input, MAX_LINE_BYTES) ?: return
        val parsed = KeyTransferProtocol.parseRequestLine(requestLine)
        if (parsed == null) {
            writeResponse(
                client.getOutputStream(),
                KeyTransferProtocol.Response(400, KeyTransferProtocol.TEXT_CONTENT_TYPE, "잘못된 요청입니다."),
            )
            return
        }
        val method = parsed.first
        val path = parsed.second

        var contentLength = 0
        var headerBytes = requestLine.length
        var headerCount = 0
        while (true) {
            val line = readLine(input, MAX_LINE_BYTES) ?: break
            if (line.isEmpty()) break
            headerBytes += line.length + 2
            headerCount += 1
            if (headerBytes > KeyTransferProtocol.MAX_HEADER_BYTES || headerCount > MAX_HEADER_COUNT) {
                writeResponse(
                    client.getOutputStream(),
                    KeyTransferProtocol.Response(400, KeyTransferProtocol.TEXT_CONTENT_TYPE, "요청 헤더가 너무 큽니다."),
                )
                return
            }
            val colon = line.indexOf(':')
            if (colon > 0) {
                val name = line.substring(0, colon).trim().lowercase(Locale.US)
                if (name == "content-length") {
                    contentLength = line.substring(colon + 1).trim().toIntOrNull() ?: -1
                }
            }
        }

        if (contentLength < 0 || contentLength > KeyTransferProtocol.MAX_BODY_BYTES) {
            writeResponse(
                client.getOutputStream(),
                KeyTransferProtocol.Response(413, KeyTransferProtocol.TEXT_CONTENT_TYPE, "요청 본문이 너무 큽니다."),
            )
            return
        }

        val body = if (contentLength > 0) readBody(input, contentLength) else ""
        if (body == null) {
            writeResponse(
                client.getOutputStream(),
                KeyTransferProtocol.Response(400, KeyTransferProtocol.TEXT_CONTENT_TYPE, "요청을 읽지 못했습니다."),
            )
            return
        }

        var acceptedKey: String? = null
        val response = KeyTransferProtocol.handle(
            KeyTransferProtocol.Request(method, path, body),
            token,
        ) { key -> acceptedKey = key }
        writeResponse(client.getOutputStream(), response, headOnly = method == "HEAD")

        val key = acceptedKey
        if (response.stopServer && key != null) {
            stopRequested = true
            running = false
            closeQuietly(client)
            closeQuietly(serverSocket)
            try {
                onKeyReceived(key)
            } catch (_: Exception) {
            }
        }
    }

    private fun writeResponse(out: OutputStream, response: KeyTransferProtocol.Response, headOnly: Boolean = false) {
        val bodyBytes = response.body.toByteArray(Charsets.UTF_8)
        val statusText = when (response.status) {
            200 -> "OK"
            400 -> "Bad Request"
            404 -> "Not Found"
            405 -> "Method Not Allowed"
            413 -> "Payload Too Large"
            else -> "Error"
        }
        val head = StringBuilder()
        head.append("HTTP/1.1 ").append(response.status).append(' ').append(statusText).append("\r\n")
        head.append("Content-Type: ").append(response.contentType).append("\r\n")
        head.append("Content-Length: ").append(bodyBytes.size).append("\r\n")
        head.append("Cache-Control: no-store\r\n")
        head.append("Pragma: no-cache\r\n")
        head.append("Referrer-Policy: no-referrer\r\n")
        head.append("X-Content-Type-Options: nosniff\r\n")
        for ((k, v) in response.headers) head.append(k).append(": ").append(v).append("\r\n")
        head.append("Connection: close\r\n\r\n")
        out.write(head.toString().toByteArray(Charsets.US_ASCII))
        if (!headOnly) out.write(bodyBytes)
        out.flush()
    }

    /** `\n`(또는 `\r\n`)까지 한 줄을 UTF-8로 읽는다. 한 줄이 [maxChars]를 넘거나 EOF면 null. */
    private fun readLine(input: InputStream, maxChars: Int): String? {
        val buf = ByteArrayOutputStream()
        while (true) {
            val b = input.read()
            if (b == -1) {
                return if (buf.size() == 0) null else buf.toString("UTF-8")
            }
            if (b == '\n'.code) break
            if (b != '\r'.code) {
                if (buf.size() >= maxChars) return null
                buf.write(b)
            }
        }
        return buf.toString("UTF-8")
    }

    private fun readBody(input: InputStream, length: Int): String? {
        val buf = ByteArray(length)
        var offset = 0
        while (offset < length) {
            val n = input.read(buf, offset, length - offset)
            if (n <= 0) return null
            offset += n
        }
        return String(buf, Charsets.UTF_8)
    }

    private fun closeQuietly(c: AutoCloseable?) {
        try {
            c?.close()
        } catch (_: Exception) {
        }
    }

    companion object {
        const val DEFAULT_TIMEOUT_MS = 180_000L // 3분
        val DEFAULT_PORT_RANGE: IntRange = 8787..8799
        private const val ACCEPT_POLL_MS = 200
        private const val SOCKET_READ_TIMEOUT_MS = 5000
        private const val MAX_LINE_BYTES = 2048
        private const val MAX_HEADER_COUNT = 64

        /** 6자리 일회성 영숫자 토큰(혼동되기 쉬운 0/O/1/l/I 제외). */
        fun generateToken(random: SecureRandom = SecureRandom()): String =
            KeyTransferProtocol.generateToken(random)

        /** 지금 이 기기의 로컬 IPv4 후보 중 휴대폰에서 접근하기 좋은 하나를 고른다. 없으면 null. */
        fun findBestLocalIpv4(): String? = KeyTransferNetwork.findBestLocalIpv4()
    }
}

/** 로컬 키 전송 HTTP 요청/응답·토큰·폼 HTML을 다루는 순수 로직. */
object KeyTransferProtocol {
    const val PATH_PREFIX = "/k/"
    const val TOKEN_LENGTH = 6
    const val TOKEN_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz23456789"
    const val FORM_FIELD = "key"
    const val MIN_KEY_LENGTH = YouTubeDataApi.MIN_API_KEY_LENGTH
    const val MAX_KEY_LENGTH = YouTubeDataApi.MAX_API_KEY_LENGTH
    const val MAX_BODY_BYTES = 4096
    const val MAX_HEADER_BYTES = 8192
    const val HTML_CONTENT_TYPE = "text/html; charset=utf-8"
    const val TEXT_CONTENT_TYPE = "text/plain; charset=utf-8"

    const val ERROR_EMPTY = "키를 입력하거나 붙여넣어 주세요."
    const val ERROR_LENGTH = "키 길이가 올바르지 않습니다. YouTube Data API v3 키 전체를 붙여넣어 주세요."
    const val ERROR_CHARS = "키에 사용할 수 없는 문자가 있습니다. 영문·숫자·-·_ 만 들어 있는 키를 붙여넣어 주세요."

    data class Request(val method: String, val path: String, val body: String = "")

    data class Response(
        val status: Int,
        val contentType: String,
        val body: String,
        val stopServer: Boolean = false,
        val headers: Map<String, String> = emptyMap(),
    )

    enum class KeyCheck { OK, EMPTY, TOO_SHORT, TOO_LONG, INVALID_CHARS }

    fun generateToken(random: SecureRandom = SecureRandom()): String {
        val sb = StringBuilder(TOKEN_LENGTH)
        repeat(TOKEN_LENGTH) {
            sb.append(TOKEN_ALPHABET[random.nextInt(TOKEN_ALPHABET.length)])
        }
        return sb.toString()
    }

    fun pathFor(token: String): String = PATH_PREFIX + token

    fun buildUrl(host: String, port: Int, token: String): String = "http://$host:$port${pathFor(token)}"

    /** `GET /k/Ab12Cd HTTP/1.1` 요청 줄에서 (메서드, 경로)를 꺼낸다. 쿼리·프래그먼트는 버린다. */
    fun parseRequestLine(line: String): Pair<String, String>? {
        val parts = line.trim().split(Regex("\\s+"))
        if (parts.size < 2) return null
        val method = parts[0].uppercase(Locale.US)
        if (method.isEmpty() || !method.all { it in 'A'..'Z' }) return null
        var target = parts[1]
        val scheme = target.indexOf("://")
        if (scheme >= 0) {
            val slash = target.indexOf('/', scheme + 3)
            target = if (slash >= 0) target.substring(slash) else "/"
        }
        val path = target.substringBefore('?').substringBefore('#')
        if (path.isEmpty() || !path.startsWith("/")) return null
        return method to path
    }

    /** 요청 경로가 이번 회차의 일회성 토큰 경로와 정확히 같은지(대소문자 구분) 검사한다. */
    fun isAuthorized(path: String, token: String): Boolean {
        if (token.isEmpty()) return false
        val expected = pathFor(token).toByteArray(Charsets.UTF_8)
        val actual = path.toByteArray(Charsets.UTF_8)
        return MessageDigest.isEqual(expected, actual)
    }

    private fun decodeComponent(value: String): String = try {
        URLDecoder.decode(value, "UTF-8")
    } catch (_: Exception) {
        ""
    }

    /** `application/x-www-form-urlencoded` 본문에서 `key` 필드 값을 꺼낸다(없으면 빈 문자열). */
    fun extractKeyFromBody(body: String): String {
        if (body.isBlank()) return ""
        for (pair in body.split('&')) {
            val rawName = pair.substringBefore('=')
            if (decodeComponent(rawName) == FORM_FIELD) {
                return decodeComponent(pair.substringAfter('=', ""))
            }
        }
        return ""
    }

    fun checkKey(raw: String): KeyCheck {
        val key = YouTubeDataApi.sanitizeKey(raw)
        return when {
            key.isEmpty() -> KeyCheck.EMPTY
            key.length < MIN_KEY_LENGTH -> KeyCheck.TOO_SHORT
            key.length > MAX_KEY_LENGTH -> KeyCheck.TOO_LONG
            !YouTubeDataApi.isValidKeyFormat(key) -> KeyCheck.INVALID_CHARS
            else -> KeyCheck.OK
        }
    }

    /**
     * 요청 하나를 응답으로 바꾼다. 유효한 키가 들어오면 [onAccepted]를 정리된 키로 한 번만 부르고
     * `stopServer = true` 응답을 돌려준다. 응답 본문에는 키 값을 절대 넣지 않는다.
     */
    fun handle(
        request: Request,
        token: String,
        onAccepted: (String) -> Unit = {},
    ): Response {
        val path = request.path.substringBefore('?').substringBefore('#')
        if (!isAuthorized(path, token)) {
            return Response(404, TEXT_CONTENT_TYPE, "요청한 페이지를 찾을 수 없습니다.")
        }
        return when (request.method.uppercase(Locale.US)) {
            "GET" -> Response(200, HTML_CONTENT_TYPE, formHtml(token))
            "HEAD" -> Response(200, HTML_CONTENT_TYPE, "")
            "POST" -> {
                val raw = extractKeyFromBody(request.body)
                when (checkKey(raw)) {
                    KeyCheck.OK -> {
                        val key = YouTubeDataApi.sanitizeKey(raw)
                        onAccepted(key)
                        Response(200, HTML_CONTENT_TYPE, successHtml(), stopServer = true)
                    }
                    KeyCheck.EMPTY -> Response(400, HTML_CONTENT_TYPE, formHtml(token, ERROR_EMPTY))
                    KeyCheck.TOO_SHORT, KeyCheck.TOO_LONG -> Response(400, HTML_CONTENT_TYPE, formHtml(token, ERROR_LENGTH))
                    KeyCheck.INVALID_CHARS -> Response(400, HTML_CONTENT_TYPE, formHtml(token, ERROR_CHARS))
                }
            }
            else -> Response(
                405,
                TEXT_CONTENT_TYPE,
                "허용되지 않는 요청입니다.",
                headers = mapOf("Allow" to "GET, POST"),
            )
        }
    }

    fun escapeHtml(text: String): String {
        val sb = StringBuilder(text.length + 16)
        for (c in text) {
            when (c) {
                '&' -> sb.append("&amp;")
                '<' -> sb.append("&lt;")
                '>' -> sb.append("&gt;")
                '"' -> sb.append("&quot;")
                '\'' -> sb.append("&#39;")
                else -> sb.append(c)
            }
        }
        return sb.toString()
    }

    /** 휴대폰에서 열리는 다크 한국어 키 입력 폼(입력값·키는 서버로만 가고 화면에 다시 쓰지 않는다). */
    fun formHtml(token: String, error: String? = null): String {
        val action = escapeHtml(pathFor(token))
        val errorBlock = if (error.isNullOrBlank()) {
            ""
        } else {
            "<p class=\"err\" role=\"alert\">${escapeHtml(error)}</p>"
        }
        return """
<!DOCTYPE html>
<html lang="ko">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1, viewport-fit=cover">
<meta name="theme-color" content="#0D0F12">
<meta name="robots" content="noindex, nofollow">
<title>피클 노래방 · YouTube API 키 보내기</title>
<style>
:root{color-scheme:dark}
*{box-sizing:border-box}
html,body{margin:0;padding:0;background:#0D0F12;color:#F3F4F6;}
body{min-height:100vh;padding:22px 16px;font-family:-apple-system,BlinkMacSystemFont,"Apple SD Gothic Neo","Malgun Gothic","Noto Sans KR",sans-serif;}
.wrap{max-width:480px;margin:0 auto;}
.card{background:#16181D;border:1px solid #23262E;border-radius:18px;padding:22px 18px;}
.badge{display:inline-block;padding:5px 10px;border-radius:999px;background:#112633;border:1px solid #1F4E66;color:#38BDF8;font-size:11px;font-weight:700;margin-bottom:12px;}
h1{font-size:21px;line-height:1.3;margin:0 0 8px;}
.sub{color:#8B929E;font-size:13px;line-height:1.6;margin:0 0 18px;}
label{display:block;font-size:13px;font-weight:700;margin:0 0 8px;color:#F3F4F6;}
.field{display:flex;gap:8px;}
input[type=password],input[type=text]{flex:1;min-width:0;height:52px;font-size:16px;padding:0 14px;border-radius:12px;border:1px solid #363B47;background:#1F2229;color:#F3F4F6;outline:none;}
input:focus{border-color:#34D399;}
.toggle{flex:0 0 auto;height:52px;padding:0 14px;border-radius:12px;border:1px solid #363B47;background:#23262E;color:#E5E7EB;font-size:14px;font-weight:700;-webkit-tap-highlight-color:transparent;}
button.send{margin-top:16px;width:100%;height:54px;border-radius:14px;border:0;background:#F3F4F6;color:#111317;font-size:16px;font-weight:800;-webkit-tap-highlight-color:transparent;}
button.send:active{opacity:.85;}
.err{margin:0 0 14px;padding:11px 12px;border-radius:10px;background:#26191B;border:1px solid #522B2F;color:#F87171;font-size:13px;line-height:1.5;}
.note{margin:14px 0 0;color:#8B929E;font-size:12px;line-height:1.6;}
.ok-icon{width:56px;height:56px;border-radius:50%;background:#112922;border:1px solid #1F5A46;color:#34D399;font-size:30px;line-height:56px;text-align:center;margin:0 0 14px;font-weight:800;}
</style>
</head>
<body>
<div class="wrap">
<div class="card">
<div class="badge">피클 노래방 · 1회용 전송</div>
<h1>YouTube API 키 보내기</h1>
<p class="sub">아래 입력란에 YouTube Data API v3 키를 붙여넣고 <b>전송</b>을 누르면 같은 Wi-Fi 안의 태블릿 앱에 바로 저장됩니다. 키는 인터넷이나 다른 서버로 전송되지 않습니다.</p>
$errorBlock
<form method="post" action="$action" autocomplete="off" novalidate>
<label for="key">YouTube Data API v3 키</label>
<div class="field">
<input id="key" name="key" type="password" inputmode="text" autocapitalize="none" autocorrect="off" spellcheck="false" autocomplete="off" placeholder="여기에 붙여넣기" required>
<button type="button" class="toggle" id="toggle" aria-label="키 보기">보기</button>
</div>
<button type="submit" class="send">전송</button>
</form>
<p class="note">전송이 끝나면 태블릿에 즉시 저장되고 이 전송 페이지는 바로 꺼집니다. 3분이 지나면 자동으로 만료됩니다. 화면에는 키 값을 다시 표시하지 않습니다.</p>
</div>
</div>
<script>
(function(){
  var input=document.getElementById('key');
  var btn=document.getElementById('toggle');
  function setVisible(show){
    input.type=show?'text':'password';
    btn.textContent=show?'숨기기':'보기';
    btn.setAttribute('aria-label',show?'키 숨기기':'키 보기');
    var s=input.selectionStart,e=input.selectionEnd;
    try{input.focus();input.setSelectionRange(s,e);}catch(_){}
  }
  btn.addEventListener('click',function(){ setVisible(input.type==='password'); });
  input.addEventListener('paste',function(){ setTimeout(function(){ if(input.type==='password'){ setVisible(true); } },0); });
})();
</script>
</body>
</html>
""".trimIndent()
    }

    /** 전송 완료 화면. 키 값은 다시 표시하지 않는다. */
    fun successHtml(): String = """
<!DOCTYPE html>
<html lang="ko">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1, viewport-fit=cover">
<meta name="theme-color" content="#0D0F12">
<meta name="robots" content="noindex, nofollow">
<title>피클 노래방 · 저장 완료</title>
<style>
:root{color-scheme:dark}
*{box-sizing:border-box}
html,body{margin:0;padding:0;background:#0D0F12;color:#F3F4F6;}
body{min-height:100vh;padding:22px 16px;font-family:-apple-system,BlinkMacSystemFont,"Apple SD Gothic Neo","Malgun Gothic","Noto Sans KR",sans-serif;}
.wrap{max-width:480px;margin:0 auto;}
.card{background:#16181D;border:1px solid #23262E;border-radius:18px;padding:24px 18px;}
.ok-icon{width:56px;height:56px;border-radius:50%;background:#112922;border:1px solid #1F5A46;color:#34D399;font-size:30px;line-height:56px;text-align:center;margin:0 0 14px;font-weight:800;}
h1{font-size:21px;line-height:1.3;margin:0 0 8px;color:#34D399;}
.sub{color:#E5E7EB;font-size:14px;line-height:1.65;margin:0 0 12px;}
.note{margin:0;color:#8B929E;font-size:12px;line-height:1.6;}
</style>
</head>
<body>
<div class="wrap">
<div class="card">
<div class="ok-icon">✓</div>
<h1>저장했습니다!</h1>
<p class="sub">YouTube API 키가 태블릿의 <b>피클 노래방</b>에 저장되었습니다. 태블릿 화면의 상태가 <b>설정됨 · YouTube API 임베드 허용 필터 사용 중</b>으로 바뀌었는지 확인한 뒤 이 창은 닫으셔도 됩니다.</p>
<p class="note">보안을 위해 키 값은 이 화면에도 다시 표시하지 않습니다. 전송 서버는 지금 바로 꺼졌습니다.</p>
</div>
</div>
</body>
</html>
""".trimIndent()
}

/**
 * 로컬 네트워크 인터페이스에서 휴대폰이 접근할 IPv4 주소를 고르는 순수 로직.
 * Wi-Fi(`wlan*`)·핫스팟(`ap*`/`softap*`/`swlan*`)·이더넷(`eth*`)·USB 테더링(`rndis*`)을 우선하고,
 * 사설 대역(`192.168.*`, `10.*`, `172.16~31.*`)만 후보로 삼는다. 셀룰러(`rmnet*` 등)는 제외한다.
 */
data class InterfaceSnapshot(
    val name: String,
    val displayName: String = name,
    val isUp: Boolean = true,
    val isLoopback: Boolean = false,
    val isVirtual: Boolean = false,
    val ipv4Addresses: List<String> = emptyList(),
)

object KeyTransferNetwork {
    fun isPrivateIpv4(ip: String): Boolean {
        val parts = ip.trim().split('.')
        if (parts.size != 4) return false
        val octets = IntArray(4)
        for (i in 0 until 4) {
            val v = parts[i].toIntOrNull() ?: return false
            if (v !in 0..255) return false
            octets[i] = v
        }
        return when {
            octets[0] == 192 && octets[1] == 168 -> true
            octets[0] == 10 -> true
            octets[0] == 172 && octets[1] in 16..31 -> true
            else -> false
        }
    }

    private fun ipScore(ip: String): Int = when {
        ip.startsWith("192.168.") -> 30
        ip.startsWith("172.") -> 24
        ip.startsWith("10.") -> 20
        else -> -100
    }

    private fun interfaceScore(name: String, displayName: String): Int {
        val n = name.lowercase(Locale.US)
        val d = displayName.lowercase(Locale.US)
        val combined = "$n $d"
        return when {
            n.startsWith("rmnet") || n.startsWith("ccmni") || n.startsWith("pdp") ||
                n.startsWith("ppp") || n.startsWith("tun") || n.startsWith("wg") -> -1000
            n.startsWith("wlan") || n.startsWith("wifi") || combined.contains("wi-fi") -> 110
            n.startsWith("swlan") -> 105
            n.startsWith("softap") -> 96
            n.startsWith("ap") -> 95
            n.startsWith("eth") -> 80
            n.startsWith("rndis") || n.startsWith("usb") -> 60
            else -> 10
        }
    }

    /** 후보 중 점수가 가장 높은 사설 IPv4 하나를 고른다. 후보가 없으면 null. */
    fun selectBestIpv4(interfaces: List<InterfaceSnapshot>): String? {
        var best: String? = null
        var bestScore = Int.MIN_VALUE
        for (iface in interfaces) {
            if (!iface.isUp || iface.isLoopback || iface.isVirtual) continue
            val ifScore = interfaceScore(iface.name, iface.displayName)
            if (ifScore < 0) continue
            for (ip in iface.ipv4Addresses) {
                val clean = ip.substringBefore('%').trim()
                if (!isPrivateIpv4(clean)) continue
                val score = ifScore + ipScore(clean)
                if (score > bestScore) {
                    bestScore = score
                    best = clean
                }
            }
        }
        return best
    }

    /** 이 기기의 실제 네트워크 인터페이스를 [InterfaceSnapshot] 목록으로 읽는다. */
    fun listLocalInterfaces(): List<InterfaceSnapshot> {
        val out = ArrayList<InterfaceSnapshot>()
        val all = try {
            NetworkInterface.getNetworkInterfaces()
        } catch (_: Exception) {
            null
        } ?: return out
        while (all.hasMoreElements()) {
            val nif = all.nextElement() ?: continue
            val ips = ArrayList<String>()
            val addrs = try {
                nif.inetAddresses
            } catch (_: Exception) {
                null
            }
            if (addrs != null) {
                while (addrs.hasMoreElements()) {
                    val a = addrs.nextElement()
                    if (a is Inet4Address && !a.isLoopbackAddress) {
                        val host = a.hostAddress?.substringBefore('%')?.trim().orEmpty()
                        if (host.isNotEmpty()) ips.add(host)
                    }
                }
            }
            out.add(
                InterfaceSnapshot(
                    name = nif.name.orEmpty(),
                    displayName = nif.displayName.orEmpty(),
                    isUp = try { nif.isUp } catch (_: Exception) { true },
                    isLoopback = try { nif.isLoopback } catch (_: Exception) { false },
                    isVirtual = try { nif.isVirtual } catch (_: Exception) { false },
                    ipv4Addresses = ips,
                )
            )
        }
        return out
    }

    fun findBestLocalIpv4(): String? = selectBestIpv4(listLocalInterfaces())
}
