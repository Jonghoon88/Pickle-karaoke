package com.pickle.karaoke

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * v1.0.6 YouTube Data API v3 임베드 허용 필터 · 임베드 차단 기억 · 자동 스킵 계약 테스트.
 * - API 키 입력·저장·삭제 UI가 `설정 · 마이크` 다이얼로그에 있어야 한다.
 * - 키가 있으면 API 검색 → 실패(400/403/429) 시 토스트 후 기존 검색으로 폴백한다.
 * - 차단 목록 초기화 버튼과 검색 결과 숨김 필터가 연결되어야 한다.
 */
class EmbedFilterContractTest {

    private fun moduleFile(relative: String): File {
        val candidates = listOf(File(relative), File("app/$relative"))
        return candidates.firstOrNull { it.exists() }
            ?: error("파일을 찾을 수 없습니다: $relative")
    }

    private fun read(relative: String): String = moduleFile(relative).readText(Charsets.UTF_8)

    @Test
    fun settingsDialogHasApiKeyAndBlocklistControls() {
        val dialog = read("src/main/res/layout/dialog_settings.xml")
        for (id in listOf(
            "etYouTubeApiKey", "btnSaveApiKey", "btnDeleteApiKey", "tvApiKeyStatus", "tvApiKeyNote",
            "tvBlocklistStatus", "btnResetBlocklist",
        )) {
            assertTrue("@+id/$id 없음", dialog.contains("@+id/$id"))
        }
        assertTrue(dialog.contains("@string/api_key_title"))
        assertTrue(dialog.contains("@string/embed_blocklist_title"))
        // 비밀번호 필드로 입력해 키가 평문으로 노출되지 않게 한다.
        assertTrue(dialog.contains("android:inputType=\"textPassword"))
    }

    @Test
    fun stringsDescribeApiKeyAndBlocklist() {
        val strings = read("src/main/res/values/strings.xml")
        for (label in listOf(
            "YouTube Data API v3 키", "키 저장", "키 삭제",
            "videoEmbeddable=true", "차단 목록 초기화", "임베드 차단 기억",
            "유튜브 웹 재생", "101/150/153",
        )) {
            assertTrue("문구 누락: $label", strings.contains(label))
        }
    }

    @Test
    fun playerHasManualWebPlayButtons() {
        val layout = read("src/main/res/layout/activity_main.xml")
        // v1.0.10: 상단 빠른 열기 3버튼(YouTube 앱·브라우저·유튜브 웹 재생)은 제거, 오류 오버레이의 수동 웹 재생은 유지
        assertFalse(layout.contains("@+id/btnQuickWeb"))
        assertFalse(layout.contains("@+id/btnQuickYouTubeApp"))
        assertFalse(layout.contains("@+id/btnQuickBrowser"))
        assertTrue(layout.contains("@+id/btnErrorOpenWeb"))
        assertTrue(layout.contains("@string/error_open_web_play"))
        val strings = read("src/main/res/values/strings.xml")
        assertTrue(strings.contains("유튜브 웹 재생"))
    }

    @Test
    fun storePersistsApiKeyAndBlocklistInSharedPreferences() {
        val store = read("src/main/java/com/pickle/karaoke/KaraokeStore.kt")
        assertTrue(store.contains("var youtubeApiKey: String"))
        assertTrue(store.contains("var embedBlocklist: EmbedBlocklist"))
        assertTrue(store.contains("KEY_YOUTUBE_API_KEY"))
        assertTrue(store.contains("KEY_EMBED_BLOCKLIST"))
        assertTrue(store.contains("EmbedBlocklist.fromJson"))
        assertTrue(store.contains("EmbedBlocklist.toJson"))
        assertEquals("pickle_karaoke", KaraokeStore.PREFS_NAME)
    }

    @Test
    fun searchUsesApiWhenKeySetAndFallsBackOnApiError() {
        val activity = read("src/main/java/com/pickle/karaoke/MainActivity.kt")
        val search = activity.substringAfter("private fun doSearch()").substringBefore("private fun applyFilterToCurrentResults()")
        assertTrue(search.contains("val apiKey = store.youtubeApiKey"))
        assertTrue(search.contains("if (YouTubeDataApi.isConfigured(apiKey))"))
        assertTrue(search.contains("YouTubeDataApi.search(apiKey, query)"))
        assertTrue(search.contains("catch (e: YouTubeDataApi.ApiException)"))
        assertTrue("API 실패 시 사용자 안내 토스트", search.contains("toast(failure.userMessage)"))
        assertTrue("API 실패 시 기존 검색으로 안전 폴백", search.contains("YouTubeSearchClient.search(query)"))
        assertTrue(search.contains("lastSearchUsedApi = usedApi"))
        // API 키를 로그로 찍지 않는다.
        assertFalse(activity.contains("Log.d(") && activity.contains("apiKey"))
    }

    @Test
    fun settingsDialogWiresSaveDeleteAndReset() {
        val activity = read("src/main/java/com/pickle/karaoke/MainActivity.kt")
        assertTrue(activity.contains("dlgApiKeyInput = dialog.findViewById(R.id.etYouTubeApiKey)"))
        assertTrue(activity.contains("btnSaveApiKey).setOnClickListener { saveApiKeyFromDialog() }"))
        assertTrue(activity.contains("btnDeleteApiKey).setOnClickListener { deleteApiKeyFromDialog() }"))
        assertTrue(activity.contains("btnResetBlocklist).setOnClickListener { resetEmbedBlocklist() }"))
        val save = activity.substringAfter("private fun saveApiKeyFromDialog()").substringBefore("private fun deleteApiKeyFromDialog()")
        assertTrue(save.contains("store.youtubeApiKey = input"))
        val delete = activity.substringAfter("private fun deleteApiKeyFromDialog()").substringBefore("private fun resetEmbedBlocklist()")
        assertTrue(delete.contains("store.youtubeApiKey = \"\""))
        val reset = activity.substringAfter("private fun resetEmbedBlocklist()").substringBefore("private fun showPlaybackModeDialog()")
        assertTrue(reset.contains("store.embedBlocklist = EmbedBlocklist.EMPTY"))
        assertTrue(reset.contains("applyFilterToCurrentResults()"))
        // 상태 표시에는 실제 키를 넣지 않는다.
        val refresh = activity.substringAfter("private fun refreshSettingsDialog()").substringBefore("private fun saveApiKeyFromDialog()")
        assertTrue(refresh.contains("YouTubeDataApi.keyStatusText(store.youtubeApiKey)"))
        assertFalse(refresh.contains("store.youtubeApiKey}"))
    }

    @Test
    fun searchResultsHideBlockedVideosAndRepeatedChannels() {
        val activity = read("src/main/java/com/pickle/karaoke/MainActivity.kt")
        val filter = activity.substringAfter("private fun applyFilterToCurrentResults()").substringBefore("private fun showSearchStatus")
        assertTrue(filter.contains("SearchQuery.filterResults(rawResults, autoFilter)"))
        assertTrue(filter.contains("EmbedBlocklist.apply(autoFiltered, store.embedBlocklist)"))
        assertTrue(filter.contains("차단 기억 \${blocklistHidden}개 숨김"))
    }

    @Test
    fun policyCompliesWithNoUnofficialClientOrAdBlockReferences() {
        val dir = moduleFile("src/main/java/com/pickle/karaoke")
        val files = dir.listFiles()?.filter { it.extension == "kt" } ?: emptyList()
        assertTrue(files.isNotEmpty())
        for (f in files) {
            val lower = f.readText(Charsets.UTF_8).lowercase()
            for (forbidden in listOf("revanced", "newpipe", "smarttube", "adblock", "ad_block", "vanced")) {
                assertFalse("비공식 클라이언트/광고 차단 관련 코드 금지: ${f.name} → $forbidden", lower.contains(forbidden))
            }
        }
    }
}
