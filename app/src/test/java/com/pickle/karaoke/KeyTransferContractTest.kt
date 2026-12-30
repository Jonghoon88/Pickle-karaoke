package com.pickle.karaoke

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * v1.0.7 `폰으로 키 보내기` · API 키 `보기/숨기기` 토글 계약 테스트.
 * 실제 API 키나 실제 키처럼 보이는 하드코딩 문자열이 소스/리소스에 없는지도 함께 검사한다.
 */
class KeyTransferContractTest {

    private fun moduleFile(relative: String): File {
        val candidates = listOf(File(relative), File("app/$relative"))
        return candidates.firstOrNull { it.exists() }
            ?: error("파일을 찾을 수 없습니다: $relative")
    }

    private fun read(relative: String): String = moduleFile(relative).readText(Charsets.UTF_8)

    @Test
    fun versionWaitsFor108AndZxingDependencyAdded() {
        val gradle = read("build.gradle")
        assertTrue(gradle.contains("versionCode 11"))
        assertTrue(gradle.contains("versionName \"1.0.10\""))
        assertTrue(gradle.contains("com.google.zxing:core:3.5.3"))
    }

    @Test
    fun settingsDialogHasEyeToggleAndPhoneTransferPanel() {
        val dialog = read("src/main/res/layout/dialog_settings.xml")
        for (id in listOf(
            "etYouTubeApiKey", "btnToggleApiKeyVisibility", "btnKeyTransfer", "panelKeyTransfer",
            "ivKeyTransferQr", "tvKeyTransferUrl", "tvKeyTransferStatus", "tvKeyTransferGuide",
            "btnCancelKeyTransfer",
        )) {
            assertTrue("@+id/$id 없음", dialog.contains("@+id/$id"))
        }
        assertTrue(dialog.contains("@string/api_key_show"))
        assertTrue(dialog.contains("@string/api_key_transfer\""))
        // 기본은 숨김(textPassword)이고 눈 토글 버튼이 입력란 옆에 있다.
        val inputPos = dialog.indexOf("@+id/etYouTubeApiKey")
        val togglePos = dialog.indexOf("@+id/btnToggleApiKeyVisibility")
        assertTrue(inputPos > 0 && togglePos > inputPos)
        val inputIndex = dialog.indexOf("@+id/etYouTubeApiKey")
        val inputBlock = dialog.substring(inputIndex).substringBefore("/>")
        assertTrue("기본 숨김", inputBlock.contains("android:inputType=\"textPassword"))
        // 폰으로 키 보내기 패널은 처음에 숨겨 둔다.
        val panelBlock = dialog.substringAfter("@+id/panelKeyTransfer").substringBefore(">")
        assertTrue(panelBlock.contains("android:visibility=\"gone\""))
        assertTrue("큰 QR 이미지", dialog.contains("android:id=\"@+id/ivKeyTransferQr\""))
        assertTrue(dialog.contains("android:layout_width=\"280dp\""))
        assertFalse("QR은 카메라 권한 없이 비트맵으로 그린다", dialog.contains("CAMERA"))
    }

    @Test
    fun stringsDescribePhoneTransferAndVisibilityToggle() {
        val strings = read("src/main/res/values/strings.xml")
        for (label in listOf(
            "폰으로 키 보내기", "폰으로 키 보내기 중지", "보기", "숨기기",
            "휴대폰으로 키 보내기", "휴대폰에서 API 키를 받아 저장했습니다!",
            "상태: 설정됨 · YouTube API 임베드 허용 필터 사용 중",
            "남은 시간 %1\$d:%2\$02d",
            "업데이트 확인 (v1.0.10)",
        )) {
            assertTrue("문구 누락: $label", strings.contains(label))
        }
    }

    @Test
    fun mainActivityWiresEyeTogglePreservingCursor() {
        val activity = read("src/main/java/com/pickle/karaoke/MainActivity.kt")
        assertTrue(activity.contains("private fun toggleApiKeyVisibility()"))
        assertTrue(activity.contains("TYPE_TEXT_VARIATION_VISIBLE_PASSWORD"))
        assertTrue(activity.contains("TYPE_TEXT_VARIATION_PASSWORD"))
        assertTrue(activity.contains("dlgApiKeyTypeface?.let { input.typeface = it }"))
        assertTrue("커서 위치 유지", activity.contains("input.setSelection(start, end)"))
        assertTrue(activity.contains("btnToggleApiKeyVisibility).setOnClickListener { toggleApiKeyVisibility() }"))
        assertTrue(activity.contains("R.string.api_key_show") && activity.contains("R.string.api_key_hide"))
        val toggle = activity.substringAfter("private fun toggleApiKeyVisibility()").substringBefore("private val keyTransferTick")
        assertTrue(toggle.contains("input.selectionStart") && toggle.contains("input.selectionEnd"))
        assertTrue(toggle.contains("input.setText(text)"))
        assertTrue(toggle.contains("dlgApiKeyVisible = !dlgApiKeyVisible"))
    }

    @Test
    fun mainActivityStartsServerShowsQrAndStopsOnDismissAndSuccess() {
        val activity = read("src/main/java/com/pickle/karaoke/MainActivity.kt")
        assertTrue(activity.contains("KeyTransferServer.generateToken()"))
        assertTrue(activity.contains("KeyTransferServer("))
        assertTrue(activity.contains("KeyTransferServer.findBestLocalIpv4()"))
        assertTrue(activity.contains("KeyTransferProtocol.buildUrl(ip, server.port, token)"))
        assertTrue(activity.contains("QrCodeBitmap.render(url)"))
        assertTrue(activity.contains("dlgKeyTransferUrl?.text = url"))
        assertTrue(activity.contains("R.string.api_key_transfer_no_ip"))
        assertTrue(activity.contains("const val KEY_TRANSFER_TIMEOUT_MS = 180_000L"))
        assertTrue(activity.contains("btnKeyTransfer).setOnClickListener { toggleKeyTransfer() }"))
        assertTrue(activity.contains("btnCancelKeyTransfer).setOnClickListener"))
        assertTrue(activity.contains("KEY_TRANSFER_TIMEOUT_MS"))

        // 다이얼로그 dismiss → 서버 즉시 종료
        val dismiss = activity.substringAfter("dialog.setOnDismissListener {").substringBefore("settingsDialog = dialog")
        assertTrue("다이얼로그 닫으면 서버 종료", dismiss.contains("stopKeyTransfer()"))
        // onDestroy에서도 종료
        val destroy = activity.substringAfter("override fun onDestroy()").substringBefore("private val btPoll")
        assertTrue(destroy.contains("stopKeyTransfer()"))
        // 성공 시 즉시 저장 + 상태 갱신 + 토스트
        val received = activity.substringAfter("private fun onApiKeyReceivedFromPhone(key: String)").substringBefore("private fun showSettingsDialog()")
        assertTrue(received.contains("YouTubeDataApi.sanitizeKey(key)"))
        assertTrue(received.contains("YouTubeDataApi.isValidKeyFormat(sanitized)"))
        assertTrue(received.contains("store.youtubeApiKey = sanitized"))
        assertTrue(received.contains("stopKeyTransfer()"))
        assertTrue(received.contains("refreshSettingsDialog()"))
        assertTrue(received.contains("R.string.api_key_transfer_received"))
        // 키 값을 토스트/로그/문자열에 넣지 않는다
        assertFalse(received.contains("toast(sanitized"))
        assertFalse(received.contains("toast(key"))
        assertFalse(received.contains("Log."))
        assertFalse(activity.contains("Log.d(") || activity.contains("Log.i(") || activity.contains("Log.e("))
    }

    @Test
    fun serverIsPureKotlinOneTimeTokenServerOnAllInterfaces() {
        val server = read("src/main/java/com/pickle/karaoke/KeyTransferServer.kt")
        assertFalse("단위 테스트 가능한 순수 Kotlin이어야 합니다", server.contains("import android"))
        assertTrue(server.contains("ServerSocket"))
        assertTrue("모든 인터페이스 바인딩", server.contains("InetSocketAddress(\"0.0.0.0\""))
        assertTrue(server.contains("const val DEFAULT_TIMEOUT_MS = 180_000L"))
        assertTrue(server.contains("const val PATH_PREFIX = \"/k/\""))
        assertTrue(server.contains("const val TOKEN_LENGTH = 6"))
        assertTrue(server.contains("SecureRandom"))
        assertTrue("성공 시 즉시 stop", server.contains("stopRequested = true"))
        assertTrue(server.contains("closeQuietly(serverSocket)"))
        assertTrue("토큰 검증", server.contains("fun isAuthorized(path: String, token: String)"))
        assertTrue(server.contains("MessageDigest.isEqual"))
        assertTrue(server.contains("NetworkInterface"))
        assertTrue(server.contains("n.startsWith(\"wlan\")"))
        assertTrue(server.contains("n.startsWith(\"swlan\")"))
        assertTrue(server.contains("n.startsWith(\"ap\")"))
        assertTrue(server.contains("n.startsWith(\"eth\")"))
        assertTrue(server.contains("192.168.") && server.contains("172") && server.contains("10."))
        assertFalse("키 값을 로그로 찍지 않는다", server.contains("println") || server.contains("Log."))
        // 응답 본문에는 성공 화면(successHtml)만 쓰고 키 값을 넣지 않는다.
        val handleFn = server.substringAfter("fun handle(").substringBefore("fun escapeHtml")
        assertTrue(handleFn.contains("successHtml()"))
        assertFalse(handleFn.contains("Response(200, HTML_CONTENT_TYPE, key"))
    }

    @Test
    fun qrCodeUsesZxingWithoutCameraPermission() {
        val qr = read("src/main/java/com/pickle/karaoke/QrCodeBitmap.kt")
        assertTrue(qr.contains("com.google.zxing.qrcode.QRCodeWriter"))
        assertTrue(qr.contains("BarcodeFormat.QR_CODE"))
        assertTrue(qr.contains("ErrorCorrectionLevel.M"))
        assertTrue(qr.contains("fun encodeMatrix("))
        assertTrue(qr.contains("fun render("))
        val manifest = read("src/main/AndroidManifest.xml")
        assertFalse("카메라 권한 불필요", manifest.contains("android.permission.CAMERA"))
    }

    @Test
    fun noHardcodedApiKeyInMainSourcesOrResources() {
        // v1.0.0부터 있던 YouTube InnerTube 공개 웹 키 1개만 허용한다(비밀 값 아님).
        // 새 YouTube Data API v3 키나 다른 AIza… 키는 소스·리소스 어디에도 하드코딩하면 안 된다.
        val knownPublicInnertubeKey = "AIzaSyAO_FJ2SlqU8Q4STEHLGCilw_Y9_11qcW8"
        val regex = Regex("AIza[0-9A-Za-z_\\-]{35}")
        val roots = listOf("src/main/java", "src/main/res", "src/main/assets")
        var scanned = 0
        val found = ArrayList<String>()
        for (root in roots) {
            val dir = moduleFile(root)
            dir.walkTopDown().filter { it.isFile }.forEach { f ->
                scanned++
                regex.findAll(f.readText(Charsets.UTF_8)).forEach { m ->
                    if (m.value != knownPublicInnertubeKey) found.add("${f.name}: ${m.value.take(12)}…")
                }
            }
        }
        assertTrue(scanned > 10)
        assertTrue("새 하드코딩 API 키 의심: $found", found.isEmpty())
    }

    @Test
    fun apiKeyRelatedSourcesHaveNoHardcodedKey() {
        val regex = Regex("AIza[0-9A-Za-z_\\-]{35}")
        for (rel in listOf(
            "src/main/java/com/pickle/karaoke/KeyTransferServer.kt",
            "src/main/java/com/pickle/karaoke/QrCodeBitmap.kt",
            "src/main/java/com/pickle/karaoke/YouTubeDataApi.kt",
            "src/main/res/layout/dialog_settings.xml",
            "src/main/res/values/strings.xml",
        )) {
            assertTrue("하드코딩 API 키 금지: $rel", regex.find(read(rel)) == null)
        }
    }

    @Test
    fun serverTestSampleKeyIsNotInProductionSources() {
        // 테스트에서 쓰는 가짜 키 문자열이 본 소스/리소스에 새어 들어가지 않았는지 확인
        val sample = "AIzaSyA1b2C3d4E5f6G7h8I9j0KlMnOpQrStUvW"
        assertEquals(39, sample.length)
        for (root in listOf("src/main/java", "src/main/res")) {
            moduleFile(root).walkTopDown().filter { it.isFile }.forEach { f ->
                assertFalse("가짜 키가 본 소스에 있음: ${f.name}", f.readText(Charsets.UTF_8).contains(sample))
            }
        }
    }
}
