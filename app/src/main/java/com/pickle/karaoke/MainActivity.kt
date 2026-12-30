package com.pickle.karaoke

import android.Manifest
import android.annotation.SuppressLint
import android.app.Dialog
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.text.InputType
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.ProgressBar
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import org.json.JSONObject
import org.json.JSONTokener
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.Executors

class MainActivity : AppCompatActivity() {

    // ---------------------------------------------------------------- 상태
    private lateinit var store: KaraokeStore
    private lateinit var micEngine: MicEchoEngine

    private var queue: MutableList<Song> = mutableListOf()
    private var favorites: MutableList<Song> = mutableListOf()
    private var recent: MutableList<Song> = mutableListOf()
    private var history: MutableList<Song> = mutableListOf()

    private var currentSong: Song? = null
    private var isPlaying: Boolean = false
    private var playerReady: Boolean = false

    private var rawResults: List<Song> = emptyList()
    private var lastSearchUsedApi: Boolean = false
    private var searchInFlight: Boolean = false
    private var searchSeq: Int = 0
    private var lastQuery: String = ""

    private var selectedChip: SearchQuery.Chip = SearchQuery.DEFAULT_CHIP
    private var autoFilter: Boolean = true
    private var autoNext: Boolean = true
    private var currentSpeed: Float = 1.0f

    private var micTestMode: Boolean = false
    // 마지막으로 화면에 그린 마이크 상태 — 500ms 안전망 폴링이 어긋남을 감지하는 기준
    private var micUiRunning: Boolean? = null
    private var micUiVolume: Int = -1
    private var micUiEcho: Int = -1
    private var expandedPlayer: Boolean = false
    private var sidebarCollapsed: Boolean = false
    private var immersive: Boolean = false
    // 화면 크게 보기(확장)에 들어가기 직전의 몰입형 전체화면 상태 — 확장을 나갈 때 그대로 되돌린다.
    private var immersiveBeforeExpand: Boolean = false
    private var updating: Boolean = false

    // 임베드 재생 제한 오류(101/150/153) → 차단 기억·다음 후보 자동 전환 상태
    private var autoSkipAttempts: Int = 0
    private val autoSkipTried: MutableSet<String> = mutableSetOf()

    // 웹 재생 모드 전환 상태 (수동 `유튜브 웹 재생` 버튼·`반주 플레이어로 전환` 복귀)
    private var webMode: Boolean = false
    // YouTube 로그인 화면 상태(같은 webPlayer WebView 사용, webMode = true)
    private var loginMode: Boolean = false
    private var pendingPlayVideoId: String? = null
    private var webEndHandled: Boolean = false
    private var defaultUserAgent: String = ""

    private var lastPosMs: Double = 0.0
    private var lastDurMs: Double = 0.0
    private var seekingByUser: Boolean = false
    private var lastProgressProgress: Int = -1

    private var currentPage: Page = Page.MAIN
    private enum class Page { MAIN, FAVORITES, RECENT }

    private val executor = Executors.newSingleThreadExecutor()
    private val mainHandler = Handler(Looper.getMainLooper())

    // ---------------------------------------------------------------- 뷰
    private lateinit var root: View
    private lateinit var sidebar: View
    private lateinit var tvBrandSub: TextView
    private lateinit var tvMenuLabel: TextView
    private lateinit var tvSystemLabel: TextView
    private lateinit var brandTextBlock: View
    private lateinit var navPlayer: TextView
    private lateinit var navSearch: TextView
    private lateinit var navQueue: TextView
    private lateinit var navFavorites: TextView
    private lateinit var navRecent: TextView
    private lateinit var btnSettingsMic: TextView
    private lateinit var pillBtMic: TextView
    private lateinit var btnPlaybackMode: TextView
    private lateinit var btnUpdate: TextView
    private lateinit var btnFullscreen: TextView
    private lateinit var btnSidebarToggle: TextView

    private lateinit var tvNowPlayingTag: TextView
    private lateinit var tvNowPlayingTitle: TextView
    private lateinit var btnExpandPlayer: TextView
    private lateinit var topHeader: View
    private lateinit var centerColumn: View
    private lateinit var playerCard: View
    private lateinit var playerProgress: View
    private lateinit var btnFloatingRestore: TextView
    private lateinit var webPlayer: WebView
    private lateinit var tvYouTubeBadge: TextView
    private lateinit var btnSwitchEmbed: TextView
    private lateinit var tvSongTagBadge: TextView
    private lateinit var tvTapFeedback: TextView
    private lateinit var playerErrorOverlay: View
    private lateinit var tvPlayerError: TextView
    private lateinit var tvPlayerErrorDetail: TextView
    private lateinit var btnErrorOpenWeb: TextView
    private lateinit var btnErrorOpenYouTube: TextView
    private lateinit var btnErrorPlayNext: TextView
    private lateinit var tvPos: TextView
    private lateinit var tvDur: TextView
    private lateinit var seekProgress: SeekBar

    private lateinit var btnRestart: TextView
    private lateinit var btnPrev: TextView
    private lateinit var btnPlayPause: TextView
    private lateinit var btnNextPriority: TextView
    private lateinit var btnFavorite: TextView
    private lateinit var btnAutoNext: TextView

    private lateinit var btnMicToggle: TextView
    private lateinit var seekMicVol: SeekBar
    private lateinit var tvMicVolVal: TextView
    private lateinit var seekEcho: SeekBar
    private lateinit var tvEchoVal: TextView
    private lateinit var btnMicTest: TextView

    private lateinit var speedChips: List<Pair<Float, TextView>>
    private lateinit var seekAccomp: SeekBar
    private lateinit var tvAccompVal: TextView
    private lateinit var btnHowling: TextView

    private lateinit var tvNextTitle: TextView
    private lateinit var tvNextSub: TextView
    private lateinit var btnPlayNextNow: TextView
    private lateinit var dock: View
    private lateinit var nextBar: View

    private lateinit var rightPanel: View
    private lateinit var btnAutoFilter: TextView
    private lateinit var pageMain: View
    private lateinit var pageFavorites: View
    private lateinit var pageRecent: View
    private lateinit var etSearch: EditText
    private lateinit var btnSearch: TextView
    private lateinit var chipAll: TextView
    private lateinit var chipTJ: TextView
    private lateinit var chipKY: TextView
    private lateinit var chipMR: TextView
    private lateinit var chipPop: TextView
    private lateinit var tvResultsCount: TextView
    private lateinit var btnOpenWebSearch: TextView
    private lateinit var tvSearchStatus: TextView
    private lateinit var rvResults: RecyclerView
    private lateinit var tvQueueTitle: TextView
    private lateinit var btnClearQueue: TextView
    private lateinit var rvQueue: RecyclerView
    private lateinit var tvFavTitle: TextView
    private lateinit var btnFavBack: TextView
    private lateinit var tvFavEmpty: TextView
    private lateinit var rvFavorites: RecyclerView
    private lateinit var tvRecentTitle: TextView
    private lateinit var btnClearRecent: TextView
    private lateinit var btnRecentBack: TextView
    private lateinit var tvRecentEmpty: TextView
    private lateinit var rvRecent: RecyclerView

    private var resultsAdapter: SearchResultAdapter? = null
    private var queueAdapter: SongRowAdapter? = null
    private var favoritesAdapter: SongRowAdapter? = null
    private var recentAdapter: SongRowAdapter? = null

    // 설정 다이얼로그 뷰(열려 있을 때만)
    private var settingsDialog: Dialog? = null
    private var playbackModeDialog: Dialog? = null
    private var dlgMicState: TextView? = null
    private var dlgEngineInfo: TextView? = null
    private var dlgOutputs: TextView? = null
    private var dlgInputInfo: TextView? = null
    private var dlgMicTest: TextView? = null
    private var dlgSeekMicVol: SeekBar? = null
    private var dlgTvMicVolVal: TextView? = null
    private var dlgSeekEcho: SeekBar? = null
    private var dlgTvEchoVal: TextView? = null
    private var dlgApiKeyInput: EditText? = null
    private var dlgApiKeyStatus: TextView? = null
    private var dlgBlocklistStatus: TextView? = null
    private var dlgApiKeyToggle: TextView? = null
    private var dlgApiKeyTypeface: Typeface? = null
    private var dlgApiKeyVisible: Boolean = false
    private var dlgKeyTransferToggle: TextView? = null
    private var dlgKeyTransferPanel: View? = null
    private var dlgKeyTransferQr: ImageView? = null
    private var dlgKeyTransferUrl: TextView? = null
    private var dlgKeyTransferStatus: TextView? = null

    // 폰으로 키 보내기: 일회성 로컬 HTTP 서버 상태
    private var keyTransferServer: KeyTransferServer? = null
    private var keyTransferDeadline: Long = 0L

    private var webSearchDialog: Dialog? = null
    private var webSearchView: WebView? = null

    // ---------------------------------------------------------------- 런처
    private val micPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        val audioOk = result[Manifest.permission.RECORD_AUDIO] == true || hasPermission(Manifest.permission.RECORD_AUDIO)
        val btOk = Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
            result[Manifest.permission.BLUETOOTH_CONNECT] == true ||
            hasPermission(Manifest.permission.BLUETOOTH_CONNECT)
        if (!audioOk) {
            micTestMode = false
            toast("마이크 권한이 없어 사용할 수 없습니다. 시스템 설정에서 '마이크' 권한을 허용해 주세요.")
            syncMicUi()
        } else {
            if (!btOk) toast("블루투스 연결 권한이 없어 내장 마이크로만 동작합니다.")
            startMicEngine()
        }
    }

    // ---------------------------------------------------------------- 생명주기
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        store = KaraokeStore(this)
        micEngine = MicEchoEngine(this) { msg -> runOnUiThread { handleMicEvent(msg) } }

        setContentView(R.layout.activity_main)
        bindViews()
        setupWebView()
        setupRecyclerViews()
        setupListeners()
        loadStoredState()
        applySidebarState()
        applyExpandedPlayer()
        updateAllUi()
    }

    override fun onResume() {
        super.onResume()
        updateBtPill()
        refreshSettingsDialog()
        refreshPlaybackModeUi()
        syncMicUi()
        mainHandler.removeCallbacks(btPoll)
        mainHandler.postDelayed(btPoll, 3000)
        mainHandler.removeCallbacks(micStatePoll)
        mainHandler.post(micStatePoll)
    }

    override fun onPause() {
        mainHandler.removeCallbacks(btPoll)
        mainHandler.removeCallbacks(micStatePoll)
        flushCookies()
        super.onPause()
    }

    override fun onStop() {
        flushCookies()
        super.onStop()
    }

    override fun onDestroy() {
        mainHandler.removeCallbacksAndMessages(null)
        flushCookies()
        try { stopKeyTransfer() } catch (_: Exception) {}
        try { micEngine.stop() } catch (_: Exception) {}
        try { webSearchView?.destroy() } catch (_: Exception) {}
        try { playbackModeDialog?.dismiss() } catch (_: Exception) {}
        try { webPlayer.destroy() } catch (_: Exception) {}
        executor.shutdownNow()
        super.onDestroy()
    }

    private val btPoll = object : Runnable {
        override fun run() {
            updateBtPill()
            mainHandler.postDelayed(this, 3000)
        }
    }

    // ---------------------------------------------------------------- 바인딩
    private fun bindViews() {
        root = findViewById(R.id.root)
        sidebar = findViewById(R.id.sidebar)
        tvBrandSub = findViewById(R.id.tvBrandSub)
        tvMenuLabel = findViewById(R.id.tvMenuLabel)
        tvSystemLabel = findViewById(R.id.tvSystemLabel)
        brandTextBlock = findViewById(R.id.brandTextBlock)
        navPlayer = findViewById(R.id.navPlayer)
        navSearch = findViewById(R.id.navSearch)
        navQueue = findViewById(R.id.navQueue)
        navFavorites = findViewById(R.id.navFavorites)
        navRecent = findViewById(R.id.navRecent)
        btnSettingsMic = findViewById(R.id.btnSettingsMic)
        pillBtMic = findViewById(R.id.pillBtMic)
        btnPlaybackMode = findViewById(R.id.btnPlaybackMode)
        btnUpdate = findViewById(R.id.btnUpdate)
        btnFullscreen = findViewById(R.id.btnFullscreen)
        btnSidebarToggle = findViewById(R.id.btnSidebarToggle)

        tvNowPlayingTag = findViewById(R.id.tvNowPlayingTag)
        tvNowPlayingTitle = findViewById(R.id.tvNowPlayingTitle)
        btnExpandPlayer = findViewById(R.id.btnExpandPlayer)
        topHeader = findViewById(R.id.topHeader)
        centerColumn = findViewById(R.id.centerColumn)
        playerCard = findViewById(R.id.playerCard)
        playerProgress = findViewById(R.id.playerProgress)
        btnFloatingRestore = findViewById(R.id.btnFloatingRestore)
        webPlayer = findViewById(R.id.webPlayer)
        tvYouTubeBadge = findViewById(R.id.tvYouTubeBadge)
        btnSwitchEmbed = findViewById(R.id.btnSwitchEmbed)
        tvSongTagBadge = findViewById(R.id.tvSongTagBadge)
        tvTapFeedback = findViewById(R.id.tvTapFeedback)
        playerErrorOverlay = findViewById(R.id.playerErrorOverlay)
        tvPlayerError = findViewById(R.id.tvPlayerError)
        tvPlayerErrorDetail = findViewById(R.id.tvPlayerErrorDetail)
        btnErrorOpenWeb = findViewById(R.id.btnErrorOpenWeb)
        btnErrorOpenYouTube = findViewById(R.id.btnErrorOpenYouTube)
        btnErrorPlayNext = findViewById(R.id.btnErrorPlayNext)
        tvPos = findViewById(R.id.tvPos)
        tvDur = findViewById(R.id.tvDur)
        seekProgress = findViewById(R.id.seekProgress)

        btnRestart = findViewById(R.id.btnRestart)
        btnPrev = findViewById(R.id.btnPrev)
        btnPlayPause = findViewById(R.id.btnPlayPause)
        btnNextPriority = findViewById(R.id.btnNextPriority)
        btnFavorite = findViewById(R.id.btnFavorite)
        btnAutoNext = findViewById(R.id.btnAutoNext)

        btnMicToggle = findViewById(R.id.btnMicToggle)
        seekMicVol = findViewById(R.id.seekMicVol)
        tvMicVolVal = findViewById(R.id.tvMicVolVal)
        seekEcho = findViewById(R.id.seekEcho)
        tvEchoVal = findViewById(R.id.tvEchoVal)
        btnMicTest = findViewById(R.id.btnMicTest)

        speedChips = listOf(
            0.8f to findViewById(R.id.speed08),
            0.9f to findViewById(R.id.speed09),
            1.0f to findViewById(R.id.speed10),
            1.1f to findViewById(R.id.speed11),
            1.2f to findViewById(R.id.speed12),
        )
        seekAccomp = findViewById(R.id.seekAccomp)
        tvAccompVal = findViewById(R.id.tvAccompVal)
        btnHowling = findViewById(R.id.btnHowling)

        tvNextTitle = findViewById(R.id.tvNextTitle)
        tvNextSub = findViewById(R.id.tvNextSub)
        btnPlayNextNow = findViewById(R.id.btnPlayNextNow)
        dock = findViewById(R.id.dock)
        nextBar = findViewById(R.id.nextBar)

        rightPanel = findViewById(R.id.rightPanel)
        btnAutoFilter = findViewById(R.id.btnAutoFilter)
        pageMain = findViewById(R.id.pageMain)
        pageFavorites = findViewById(R.id.pageFavorites)
        pageRecent = findViewById(R.id.pageRecent)
        etSearch = findViewById(R.id.etSearch)
        btnSearch = findViewById(R.id.btnSearch)
        chipAll = findViewById(R.id.chipAll)
        chipTJ = findViewById(R.id.chipTJ)
        chipKY = findViewById(R.id.chipKY)
        chipMR = findViewById(R.id.chipMR)
        chipPop = findViewById(R.id.chipPop)
        tvResultsCount = findViewById(R.id.tvResultsCount)
        btnOpenWebSearch = findViewById(R.id.btnOpenWebSearch)
        tvSearchStatus = findViewById(R.id.tvSearchStatus)
        rvResults = findViewById(R.id.rvResults)
        tvQueueTitle = findViewById(R.id.tvQueueTitle)
        btnClearQueue = findViewById(R.id.btnClearQueue)
        rvQueue = findViewById(R.id.rvQueue)
        tvFavTitle = findViewById(R.id.tvFavTitle)
        btnFavBack = findViewById(R.id.btnFavBack)
        tvFavEmpty = findViewById(R.id.tvFavEmpty)
        rvFavorites = findViewById(R.id.rvFavorites)
        tvRecentTitle = findViewById(R.id.tvRecentTitle)
        btnClearRecent = findViewById(R.id.btnClearRecent)
        btnRecentBack = findViewById(R.id.btnRecentBack)
        tvRecentEmpty = findViewById(R.id.tvRecentEmpty)
        rvRecent = findViewById(R.id.rvRecent)
    }

    private fun setupRecyclerViews() {
        resultsAdapter = SearchResultAdapter(
            onPlay = { song -> playSong(song) },
            onQueue = { song -> addToQueue(song) }
        )
        rvResults.layoutManager = LinearLayoutManager(this)
        rvResults.adapter = resultsAdapter
        rvResults.itemAnimator = null

        queueAdapter = SongRowAdapter(
            showIndex = true,
            actionLabel = "위",
            onAction = { idx, _ -> moveQueueUp(idx) },
            onRemove = { idx, _ -> removeFromQueue(idx) }
        )
        rvQueue.layoutManager = LinearLayoutManager(this)
        rvQueue.adapter = queueAdapter
        rvQueue.itemAnimator = null

        favoritesAdapter = SongRowAdapter(
            showIndex = true,
            actionLabel = "재생",
            onAction = { _, song -> playSong(song) },
            onRemove = { _, song -> removeFavorite(song) }
        )
        rvFavorites.layoutManager = LinearLayoutManager(this)
        rvFavorites.adapter = favoritesAdapter
        rvFavorites.itemAnimator = null

        recentAdapter = SongRowAdapter(
            showIndex = true,
            actionLabel = "다시",
            onAction = { _, song -> playSong(song) },
            onRemove = { _, song -> removeRecent(song) }
        )
        rvRecent.layoutManager = LinearLayoutManager(this)
        rvRecent.adapter = recentAdapter
        rvRecent.itemAnimator = null
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun setupWebView() {
        webPlayer.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            mediaPlaybackRequiresUserGesture = false
            allowFileAccess = true
            cacheMode = WebSettings.LOAD_DEFAULT
            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            setSupportZoom(false)
            builtInZoomControls = false
        }
        defaultUserAgent = webPlayer.settings.userAgentString ?: ""
        // YouTube 로그인 쿠키를 영구 저장해 앱을 껐다 켜도 로그인이 유지되게 한다.
        try {
            val cookieManager = CookieManager.getInstance()
            cookieManager.setAcceptCookie(true)
            cookieManager.setAcceptThirdPartyCookies(webPlayer, true)
        } catch (_: Exception) {
        }
        webPlayer.setBackgroundColor(0xFF0D0F12.toInt())
        // 터치 키보드로 로그인 정보를 입력하려면 WebView 자체가 포커스를 받아야 한다.
        webPlayer.isFocusable = true
        webPlayer.isFocusableInTouchMode = true
        webPlayer.setOnTouchListener { v, event ->
            if (event.action == MotionEvent.ACTION_DOWN || event.action == MotionEvent.ACTION_UP) {
                if (!v.hasFocus()) v.requestFocus()
            }
            // false를 반환해 WebView가 터치 이벤트(탭·스크롤·입력창 포커스)를 정상 수신하게 한다.
            false
        }
        webPlayer.webChromeClient = WebChromeClient()
        webPlayer.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                val url = request?.url ?: return true
                val scheme = url.scheme.orEmpty().lowercase(Locale.US)
                // YouTube iframe·Google 로그인 흐름의 서브프레임(about:blank 등)은 WebView가 그대로 로드하도록 둔다.
                // 서브프레임에서도 외부 앱 실행 인텐트(intent://, vnd.youtube:// 등)와 비웹 스킴은 막는다.
                if (!request.isForMainFrame) {
                    return !(scheme == "https" || scheme == "http" || scheme == "about" || scheme == "data" || scheme == "blob")
                }
                // 외부 앱 실행 인텐트(intent://, vnd.youtube:// 등)는 main frame·서브프레임 모두 막아 WebView 안에 머문다.
                if (WebPlayback.isBlockedExternalIntent(url.toString())) return true
                if (webMode) {
                    // 웹 재생·YouTube 로그인 모드: youtube.com / accounts.google.com / google.co.kr 등
                    // 정상 재생·인증에 필요한 이동만 WebView 안에서 허용한다.
                    if (!WebPlayback.isAllowedWebPlaybackUrl(url.scheme.orEmpty(), url.host.orEmpty())) return true
                    return false
                }
                // loadDataWithBaseURL의 기준 주소(https://com.pickle.karaoke)로의 이동은 WebView에 맡긴다.
                if (url.scheme == "https" && url.host == "com.pickle.karaoke") return false
                // 플레이어 페이지 밖으로 이동하지 않는다(iframe 내부 재생만 허용)
                return true
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                super.onPageFinished(view, url)
                // 로그인 등으로 생긴 쿠키를 즉시 디스크에 기록하고 재생 방식 버튼 표시를 갱신한다.
                flushCookies()
                refreshPlaybackModeUi()
            }
        }
        webPlayer.addJavascriptInterface(PlayerBridge(), "AndroidBridge")
        loadEmbedPlayer()
    }

    /**
     * player.html 임베드 플레이어를 로드한다.
     * YouTube IFrame Player API(오류 153)는 임베드 페이지의 HTTP Referer/origin을 검사하므로
     * file:// 대신 https 기준 주소를 가진 loadDataWithBaseURL로 로드한다.
     */
    private fun loadEmbedPlayer() {
        webMode = false
        loginMode = false
        playerReady = false
        webEndHandled = false
        mainHandler.removeCallbacks(webProgressPoll)
        try {
            if (defaultUserAgent.isNotEmpty()) webPlayer.settings.userAgentString = defaultUserAgent
        } catch (_: Exception) {
        }
        updatePlaybackModeUi()
        val playerHtml = try {
            assets.open("player.html").bufferedReader(Charsets.UTF_8).use { it.readText() }
        } catch (e: Exception) {
            showPlayerError(
                "YouTube 플레이어를 불러오지 못했습니다.",
                "앱 리소스(player.html)를 읽지 못했습니다."
            )
            return
        }
        webPlayer.loadDataWithBaseURL("https://com.pickle.karaoke", playerHtml, "text/html", "UTF-8", null)
    }

    private inner class PlayerBridge {
        @JavascriptInterface
        fun onPlayerReady() {
            runOnUiThread {
                if (webMode) return@runOnUiThread
                playerReady = true
                hidePlayerError()
                val pending = pendingPlayVideoId
                pendingPlayVideoId = null
                if (pending != null) {
                    eval("playVideo('${escapeJs(pending)}')")
                }
                applyPlaybackSettings()
            }
        }

        @JavascriptInterface
        fun onPlayerState(state: Int) {
            runOnUiThread { if (!webMode) handlePlayerState(state) }
        }

        @JavascriptInterface
        fun onProgress(posMs: Double, durMs: Double) {
            runOnUiThread { if (!webMode) updateProgress(posMs, durMs) }
        }

        @JavascriptInterface
        fun onPlayerError(code: Int) {
            runOnUiThread { handlePlayerError(code) }
        }

        @JavascriptInterface
        fun onBridgeError(code: Int) {
            runOnUiThread { if (!webMode) handleBridgeError(code) }
        }

        /** player.html 영상 영역 단일 탭 → 일시정지↔재생 토글. */
        @JavascriptInterface
        fun onPlayerTap() {
            runOnUiThread { if (!webMode && !loginMode) onVideoTapped() }
        }
    }

    /** player.html 임베드 플레이어 API 호출 (웹 재생 모드에서는 무시). */
    private fun eval(js: String) {
        if (webMode || !::webPlayer.isInitialized) return
        try {
            webPlayer.evaluateJavascript(js, null)
        } catch (_: Exception) {
        }
    }

    /** m.youtube.com 웹 페이지의 <video> 요소 제어용 JS (임베드 모드에서는 무시). */
    private fun evalWeb(body: String, callback: ((String?) -> Unit)? = null) {
        if (!webMode || !::webPlayer.isInitialized) return
        val js = "(function(){var v=document.querySelector('video'); if(!v) return ''; $body})()"
        try {
            webPlayer.evaluateJavascript(js) { raw -> callback?.invoke(raw) }
        } catch (_: Exception) {
        }
    }

    // m.youtube.com 웹 플레이어 상태 폴링(진행 바·재생/일시정지·영상 종료 감지)
    private val webProgressPoll = object : Runnable {
        override fun run() {
            if (!webMode || !::webPlayer.isInitialized) return
            try {
                webPlayer.evaluateJavascript(JS_WEB_STATE) { raw ->
                    if (webMode) handleWebVideoState(raw)
                }
            } catch (_: Exception) {
            }
            mainHandler.postDelayed(this, 1000)
        }
    }

    private fun handleWebVideoState(raw: String?) {
        if (raw == null || raw == "null") return
        val text = try {
            JSONTokener(raw).nextValue() as? String ?: return
        } catch (_: Exception) {
            return
        }
        if (text.isBlank()) return
        val parts = text.split(",")
        if (parts.size < 4) return
        val t = parts[0].toDoubleOrNull() ?: return
        val d = parts[1].toDoubleOrNull() ?: 0.0
        val paused = parts[2] == "1"
        val ended = parts[3] == "1"
        if (t.isFinite() && d.isFinite() && d > 0) updateProgress(t * 1000.0, d * 1000.0)
        if (ended) {
            if (!webEndHandled) {
                webEndHandled = true
                isPlaying = false
                updatePlayPauseButton()
                onSongEnded()
            }
            return
        }
        if (paused == isPlaying) {
            isPlaying = !paused
            updatePlayPauseButton()
        }
    }

    /** 임베드 오류 101/150 → 같은 플레이어 영역에서 일반 YouTube 모바일 웹 페이지로 자동 전환. */
    private fun openWebPlayer(song: Song) {
        webMode = true
        loginMode = false
        playerReady = false
        webEndHandled = false
        pendingPlayVideoId = null
        hidePlayerError()
        isPlaying = true
        updatePlayPauseButton()
        updatePlaybackModeUi()
        mainHandler.removeCallbacks(webProgressPoll)
        try {
            webPlayer.settings.userAgentString = WebPlayback.WEB_MODE_USER_AGENT
        } catch (_: Exception) {
        }
        webPlayer.loadUrl(WebPlayback.webWatchUrl(song.videoId))
        mainHandler.postDelayed(webProgressPoll, 1200)
        tvNowPlayingTag.text = "● ${WebPlayback.WEB_MODE_BADGE_TEXT}" +
            if (song.channel.isNotBlank()) " · ${song.channel}" else ""
        toast("유튜브 웹 재생으로 열었습니다")
    }

    /**
     * `유튜브 웹 재생` 버튼(플레이어 상단·오류 오버레이)을 사용자가 직접 눌렀을 때만
     * 같은 플레이어 영역에서 일반 YouTube 모바일 웹 페이지로 전환한다.
     */
    private fun openCurrentInWebPlayer() {
        val song = currentSong
        if (song == null) {
            toast("먼저 곡을 선택하세요")
            return
        }
        rememberPlayed(song)
        autoSkipAttempts = 0
        autoSkipTried.clear()
        openWebPlayer(song)
    }

    /** 웹 재생 모드에서 player.html 반주 플레이어(임베드)로 복귀하고 현재 곡을 다시 재생한다. */
    private fun switchToEmbedPlayer() {
        val wasLogin = loginMode
        loginMode = false
        val song = if (wasLogin) null else currentSong
        if (song == null) {
            loadEmbedPlayer()
            if (wasLogin) {
                updateNowPlayingUi()
                toast("반주 플레이어로 돌아왔습니다")
            }
            return
        }
        pendingPlayVideoId = song.videoId
        isPlaying = true
        updatePlayPauseButton()
        loadEmbedPlayer()
        toast("반주 플레이어(임베드)로 전환합니다")
    }

    /**
     * `YouTube 로그인` 버튼: 같은 webPlayer WebView를 일반 모바일 Chrome UA의 웹 모드로 전환해
     * Google 공식 로그인 화면을 연다. 광고 차단·프리미엄 우회 없이 본인 계정 로그인만 진행한다.
     */
    private fun openYouTubeLogin() {
        // 로그인 화면은 크롬을 숨긴 자체 레이아웃을 쓰므로, 확장(전체 영상) 중이면 먼저 빠져나온다.
        if (expandedPlayer) setTheaterMode(false)
        loginMode = true
        webMode = true
        playerReady = false
        webEndHandled = false
        pendingPlayVideoId = null
        hidePlayerError()
        mainHandler.removeCallbacks(webProgressPoll)
        try {
            webPlayer.settings.userAgentString = WebPlayback.WEB_MODE_USER_AGENT
        } catch (_: Exception) {
        }
        updatePlaybackModeUi()
        tvNowPlayingTag.text = "● ${WebPlayback.LOGIN_BADGE_TEXT} · ${getString(R.string.youtube_login_hint)}"
        webPlayer.loadUrl(WebPlayback.LOGIN_URL)
        webPlayer.requestFocus(View.FOCUS_DOWN)
        toast("YouTube 로그인 화면을 열었습니다. 로그인 후 '반주 플레이어로 전환'을 누르세요")
    }

    private fun flushCookies() {
        try {
            CookieManager.getInstance().flush()
        } catch (_: Exception) {
        }
    }

    /** 사이드바 `재생 방식 · 외부 열기` 버튼: 저장된 기본 재생 방식을 표시한다. */
    private fun refreshPlaybackModeUi() {
        if (!::btnPlaybackMode.isInitialized) return
        val mode = store.playbackMode
        btnPlaybackMode.text = if (sidebarCollapsed) "●" else ExternalPlayback.sidebarButtonText(mode)
        if (ExternalPlayback.shouldOpenExternal(mode)) {
            btnPlaybackMode.setBackgroundResource(R.drawable.bg_pill_green)
            btnPlaybackMode.setTextColor(col(R.color.green))
        } else {
            btnPlaybackMode.setBackgroundResource(R.drawable.bg_pill_blue)
            btnPlaybackMode.setTextColor(col(R.color.blue))
        }
    }

    private fun updatePlaybackModeUi() {
        val externalMode = ExternalPlayback.shouldOpenExternal(store.playbackMode)
        tvYouTubeBadge.text = when {
            loginMode -> WebPlayback.loginBadgeText()
            !webMode && externalMode -> ExternalPlayback.badgeText(store.playbackMode)
            else -> WebPlayback.modeBadgeText(webMode)
        }
        if (webMode || loginMode) {
            tvYouTubeBadge.setBackgroundResource(R.drawable.bg_pill_amber)
            tvYouTubeBadge.setTextColor(col(R.color.amber))
        } else {
            tvYouTubeBadge.setBackgroundResource(R.drawable.bg_badge_dark)
            tvYouTubeBadge.setTextColor(col(R.color.text_primary))
        }
        // 배지·`반주 플레이어로 전환` 버튼·확장 상태를 포함한 크롬 배치를 한 번에 적용한다.
        applyChromeLayout()
    }

    // ---------------------------------------------------------------- 저장 상태 불러오기
    private fun loadStoredState() {
        queue = store.queue.toMutableList()
        favorites = store.favorites.toMutableList()
        recent = store.recent.toMutableList()
        autoFilter = store.autoFilter
        autoNext = store.autoNext
        sidebarCollapsed = store.sidebarCollapsed
        currentSpeed = store.speed
        selectedChip = try {
            SearchQuery.Chip.valueOf(store.selectedChip)
        } catch (e: Exception) {
            SearchQuery.DEFAULT_CHIP
        }

        seekMicVol.progress = store.micVolume
        seekEcho.progress = store.echoStrength
        seekAccomp.progress = store.accompanimentVolume
        tvAccompVal.text = "${store.accompanimentVolume}%"
        seekProgress.max = 1000
        applyMicParams()
        syncMicUi()
    }

    // ---------------------------------------------------------------- 리스너
    private fun setupListeners() {
        // 사이드바
        btnSidebarToggle.setOnClickListener {
            sidebarCollapsed = !sidebarCollapsed
            store.sidebarCollapsed = sidebarCollapsed
            applySidebarState()
        }
        navPlayer.setOnClickListener { showPage(Page.MAIN) }
        navSearch.setOnClickListener {
            showPage(Page.MAIN)
            etSearch.requestFocus()
            etSearch.selectAll()
        }
        navQueue.setOnClickListener {
            showPage(Page.MAIN)
            rvQueue.smoothScrollToPosition(0)
        }
        navFavorites.setOnClickListener { showPage(Page.FAVORITES) }
        navRecent.setOnClickListener { showPage(Page.RECENT) }
        btnSettingsMic.setOnClickListener { showSettingsDialog() }
        btnFullscreen.setOnClickListener { toggleImmersive() }
        btnPlaybackMode.setOnClickListener { showPlaybackModeDialog() }
        btnUpdate.setOnClickListener { checkForUpdates() }

        // 플레이어
        btnExpandPlayer.setOnClickListener { setTheaterMode(!expandedPlayer) }
        btnFloatingRestore.setOnClickListener { setTheaterMode(false) }
        btnErrorOpenWeb.setOnClickListener { openCurrentInWebPlayer() }
        btnErrorOpenYouTube.setOnClickListener { openCurrentOnYouTube() }
        btnErrorPlayNext.setOnClickListener { playNextFromQueue() }
        btnSwitchEmbed.setOnClickListener { switchToEmbedPlayer() }

        btnRestart.setOnClickListener {
            if (currentSong == null) {
                toast("먼저 곡을 선택하세요")
            } else if (ExternalPlayback.shouldOpenExternal(store.playbackMode)) {
                currentSong?.let { openExternally(it, store.playbackMode) }
            } else if (webMode) {
                webEndHandled = false
                isPlaying = true
                updatePlayPauseButton()
                evalWeb("v.currentTime=0; v.play(); return '';")
            } else {
                eval("seekTo(0)")
                eval("play()")
            }
        }
        btnPrev.setOnClickListener { playPrevious() }
        btnPlayPause.setOnClickListener { togglePlayPause() }
        btnNextPriority.setOnClickListener { playNextFromQueue() }
        btnFavorite.setOnClickListener { toggleCurrentFavorite() }
        btnAutoNext.setOnClickListener {
            autoNext = !autoNext
            store.autoNext = autoNext
            updateAutoNextUi()
            toast(if (autoNext) "다음곡 자동재생을 켰습니다" else "다음곡 자동재생을 껐습니다")
        }

        // 마이크 바 — 메인 바와 `설정 · 마이크` 슬라이더가 같은 단일 변경 경로를 쓴다.
        btnMicToggle.setOnClickListener { toggleMic() }
        btnMicTest.setOnClickListener { toggleMicTest() }
        seekMicVol.setOnSeekBarChangeListener(simpleSeek { progress ->
            onMicVolumeChanged(progress)
        })
        seekEcho.setOnSeekBarChangeListener(simpleSeek { progress ->
            onEchoStrengthChanged(progress)
        })

        // 속도 칩
        speedChips.forEach { (value, view) ->
            view.setOnClickListener { setSpeed(value) }
        }
        seekAccomp.setOnSeekBarChangeListener(simpleSeek { progress ->
            store.accompanimentVolume = progress
            tvAccompVal.text = "$progress%"
            if (webMode) evalWeb("try{v.volume=${progress / 100.0};}catch(e){} return '';")
            else eval("setVolume($progress)")
        })
        btnHowling.setOnClickListener { showHowlingDialog() }

        // 다음 예약곡 바
        btnPlayNextNow.setOnClickListener { playNextFromQueue() }

        // 진행 바
        seekProgress.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                if (!fromUser) return
                val dur = lastDurMs
                if (dur > 0) {
                    tvPos.text = YouTubeSearchParser.formatDuration((progress / 1000.0 * dur / 1000.0).toInt())
                }
            }

            override fun onStartTrackingTouch(seekBar: SeekBar?) { seekingByUser = true }

            override fun onStopTrackingTouch(seekBar: SeekBar?) {
                seekingByUser = false
                val dur = lastDurMs
                if (dur > 0 && seekBar != null) {
                    val targetSec = seekBar.progress / 1000.0 * dur / 1000.0
                    if (webMode) {
                        webEndHandled = false
                        evalWeb("try{v.currentTime=${String.format(Locale.US, "%.2f", targetSec)};}catch(e){} return '';")
                    } else {
                        eval("seekTo(${String.format(Locale.US, "%.2f", targetSec)})")
                    }
                }
            }
        })

        // 검색
        btnSearch.setOnClickListener { doSearch() }
        etSearch.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEARCH || actionId == EditorInfo.IME_ACTION_DONE) {
                doSearch()
                true
            } else false
        }
        chipAll.setOnClickListener { toggleChip(SearchQuery.Chip.ALL) }
        chipTJ.setOnClickListener { toggleChip(SearchQuery.Chip.TJ) }
        chipKY.setOnClickListener { toggleChip(SearchQuery.Chip.KY) }
        chipMR.setOnClickListener { toggleChip(SearchQuery.Chip.MR) }
        chipPop.setOnClickListener { toggleChip(SearchQuery.Chip.POP) }
        btnAutoFilter.setOnClickListener {
            autoFilter = !autoFilter
            store.autoFilter = autoFilter
            updateAutoFilterUi()
            applyFilterToCurrentResults()
        }
        btnOpenWebSearch.setOnClickListener {
            val query = lastQuery.ifBlank {
                SearchQuery.buildQuery(etSearch.text.toString(), selectedChip, autoFilter)
            }.ifBlank { etSearch.text.toString().trim() }
            if (query.isBlank()) toast("검색어를 입력하세요") else openWebSearchDialog(query)
        }
        btnClearQueue.setOnClickListener { clearQueue() }
        btnFavBack.setOnClickListener { showPage(Page.MAIN) }
        btnRecentBack.setOnClickListener { showPage(Page.MAIN) }
        btnClearRecent.setOnClickListener {
            recent = LibraryLogic.clearRecent().toMutableList()
            store.recent = recent
            updateLibraryUi()
            toast("최근 부른 곡을 비웠습니다")
        }
    }

    private fun simpleSeek(onChange: (Int) -> Unit) = object : SeekBar.OnSeekBarChangeListener {
        override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
            if (fromUser) onChange(progress)
        }

        override fun onStartTrackingTouch(seekBar: SeekBar?) {}
        override fun onStopTrackingTouch(seekBar: SeekBar?) {}
    }

    // ---------------------------------------------------------------- UI 갱신
    private fun updateAllUi() {
        updateNavUi()
        updateNowPlayingUi()
        updatePlayPauseButton()
        updateFavoriteButton()
        updateAutoNextUi()
        updateAutoFilterUi()
        updateChipUi()
        updateSpeedChips()
        syncMicUi()
        updateBtPill()
        updateQueueUi()
        updateLibraryUi()
        updateNextBar()
        val v = BuildConfig.VERSION_NAME
        btnUpdate.text = if (sidebarCollapsed) "●" else "●  업데이트 확인 (v$v)"
    }

    private fun updateNavUi() {
        if (sidebarCollapsed) {
            navPlayer.text = "●"
            navSearch.text = "●"
            navQueue.text = "●"
            navFavorites.text = "●"
            navRecent.text = "●"
        } else {
            navPlayer.text = "● 노래방 화면"
            navSearch.text = "● 유튜브 검색"
            navQueue.text = "● 예약 목록 (${queue.size})"
            navFavorites.text = "● 즐겨찾기 (${favorites.size})"
            navRecent.text = "● 최근 부른 곡"
        }
        val activeBg = R.drawable.bg_nav_active
        val idleBg = R.drawable.bg_nav_item
        navPlayer.setBackgroundResource(if (currentPage == Page.MAIN) activeBg else idleBg)
        navPlayer.setTextColor(if (currentPage == Page.MAIN) col(R.color.btn_primary_text) else col(R.color.text_body))
        navSearch.setBackgroundResource(idleBg)
        navSearch.setTextColor(col(R.color.text_body))
        navQueue.setBackgroundResource(idleBg)
        navQueue.setTextColor(col(R.color.text_body))
        navFavorites.setBackgroundResource(if (currentPage == Page.FAVORITES) activeBg else idleBg)
        navFavorites.setTextColor(if (currentPage == Page.FAVORITES) col(R.color.btn_primary_text) else col(R.color.text_body))
        navRecent.setBackgroundResource(if (currentPage == Page.RECENT) activeBg else idleBg)
        navRecent.setTextColor(if (currentPage == Page.RECENT) col(R.color.btn_primary_text) else col(R.color.text_body))
    }

    private fun updateNowPlayingUi() {
        val song = currentSong
        if (song == null) {
            tvNowPlayingTag.text = "● 지금 재생 중"
            tvNowPlayingTitle.text = getString(R.string.no_song)
            tvSongTagBadge.text = "YouTube"
            tvPos.text = "00:00"
            tvDur.text = "00:00"
            seekProgress.progress = 0
            return
        }
        tvNowPlayingTag.text = if (song.channel.isNotBlank()) "● 지금 재생 중 · ${song.channel}" else "● 지금 재생 중"
        tvNowPlayingTitle.text = song.title
        tvSongTagBadge.text = song.tag.ifBlank { "YouTube" }
        tvDur.text = if (song.durationSec > 0) song.durationLabel else "00:00"
    }

    private fun updatePlayPauseButton() {
        btnPlayPause.text = ExternalPlayback.playButtonText(
            store.playbackMode,
            hasSong = currentSong != null,
            inAppPlaying = isPlaying,
        )
    }

    private fun updateFavoriteButton() {
        val song = currentSong
        val fav = song != null && LibraryLogic.isFavorite(favorites, song.videoId)
        if (fav) {
            btnFavorite.text = "★ 즐겨찾기"
            btnFavorite.setBackgroundResource(R.drawable.bg_btn_blue)
            btnFavorite.setTextColor(col(R.color.blue))
        } else {
            btnFavorite.text = "즐겨찾기"
            btnFavorite.setBackgroundResource(R.drawable.bg_btn_secondary)
            btnFavorite.setTextColor(col(R.color.btn_secondary_text))
        }
    }

    private fun updateAutoNextUi() {
        if (autoNext) {
            btnAutoNext.text = "● 다음곡 자동재생 켜짐"
            btnAutoNext.setBackgroundResource(R.drawable.bg_btn_green)
            btnAutoNext.setTextColor(col(R.color.green))
        } else {
            btnAutoNext.text = "○ 다음곡 자동재생 꺼짐"
            btnAutoNext.setBackgroundResource(R.drawable.bg_btn_secondary)
            btnAutoNext.setTextColor(col(R.color.text_secondary))
        }
    }

    private fun updateAutoFilterUi() {
        if (autoFilter) {
            btnAutoFilter.text = "● 반주 자동 필터"
            btnAutoFilter.setBackgroundResource(R.drawable.bg_pill_green)
            btnAutoFilter.setTextColor(col(R.color.green))
        } else {
            btnAutoFilter.text = "○ 반주 자동 필터"
            btnAutoFilter.setBackgroundResource(R.drawable.bg_pill_gray)
            btnAutoFilter.setTextColor(col(R.color.text_secondary))
        }
    }

    private fun updateChipUi() {
        val chips = listOf(
            SearchQuery.Chip.ALL to chipAll,
            SearchQuery.Chip.TJ to chipTJ,
            SearchQuery.Chip.KY to chipKY,
            SearchQuery.Chip.MR to chipMR,
            SearchQuery.Chip.POP to chipPop,
        )
        chips.forEach { (chip, view) ->
            val selected = selectedChip == chip
            view.setBackgroundResource(if (selected) R.drawable.bg_chip_selected else R.drawable.bg_chip)
            view.setTextColor(if (selected) col(R.color.btn_primary_text) else col(R.color.text_secondary))
        }
    }

    private fun updateSpeedChips() {
        speedChips.forEach { (value, view) ->
            val selected = kotlin.math.abs(value - currentSpeed) < 0.001f
            view.setBackgroundResource(if (selected) R.drawable.bg_chip_selected else R.drawable.bg_chip)
            view.setTextColor(if (selected) col(R.color.btn_primary_text) else col(R.color.text_secondary))
            view.setTypeface(null, if (selected) android.graphics.Typeface.BOLD else android.graphics.Typeface.NORMAL)
        }
    }

    /**
     * 마이크 관련 모든 화면을 단일 진실 소스([MicEchoEngine.isRunning], [KaraokeStore.micVolume],
     * [KaraokeStore.echoStrength])에서 다시 계산해 한 번에 맞춘다.
     *
     * - 메인 하단 바: `마이크 켜짐/꺼짐` 버튼 문구·활성(초록) 불, `마이크 테스트`/`테스트 중지`, `마이크 볼륨`·`에코 강도` 슬라이더와 수치
     * - `설정 · 마이크` 다이얼로그: 상태 문구, `마이크 테스트 시작/중지`, 볼륨·에코 슬라이더와 수치
     *
     * 메인 버튼·다이얼로그 버튼·권한 결과·엔진 이벤트·슬라이더 어느 경로로 바뀌든 이 함수만 거치므로
     * 두 화면이 어긋나지 않는다(양방향 동기화).
     */
    private fun syncMicUi() {
        if (!::btnMicToggle.isInitialized) return
        val snap = MicUiState.snapshot(micEngine.isRunning, store.micVolume, store.echoStrength)
        // 메인 하단 컨트롤 바 — 마이크 켜짐/꺼짐 버튼(초록 활성 불 + 문구)
        btnMicToggle.text = snap.toggleText
        btnMicToggle.setBackgroundResource(if (snap.toggleActive) R.drawable.bg_btn_green else R.drawable.bg_btn_secondary)
        btnMicToggle.setTextColor(col(if (snap.toggleActive) R.color.green else R.color.text_secondary))
        btnMicTest.text = snap.testButtonText
        // 메인 바 슬라이더·수치 — `설정 · 마이크`에서 바꿔도 여기로 즉시 따라온다.
        if (snap.needsVolumeSeekSync(seekMicVol.progress)) seekMicVol.progress = snap.volumePercent
        if (snap.needsEchoSeekSync(seekEcho.progress)) seekEcho.progress = snap.echoPercent
        tvMicVolVal.text = snap.volumeLabel
        tvEchoVal.text = snap.echoLabel
        // `설정 · 마이크` 다이얼로그(열려 있을 때만)
        if (settingsDialog != null) {
            dlgMicState?.text = snap.dialogStateText(micEngine.inputName, micEngine.sampleRate)
            dlgMicState?.setTextColor(col(if (snap.running) R.color.green else R.color.text_secondary))
            dlgMicTest?.text = snap.dialogTestButtonText
            dlgMicTest?.setBackgroundResource(if (snap.running) R.drawable.bg_btn_amber else R.drawable.bg_btn_green)
            dlgMicTest?.setTextColor(col(if (snap.running) R.color.amber else R.color.green))
            dlgSeekMicVol?.let { if (snap.needsVolumeSeekSync(it.progress)) it.progress = snap.volumePercent }
            dlgSeekEcho?.let { if (snap.needsEchoSeekSync(it.progress)) it.progress = snap.echoPercent }
            dlgTvMicVolVal?.text = snap.volumeLabel
            dlgTvEchoVal?.text = snap.echoLabel
        }
        micUiRunning = snap.running
        micUiVolume = snap.volumePercent
        micUiEcho = snap.echoPercent
    }

    /** 엔진 실행 상태나 저장값이 마지막으로 그린 값과 달라졌을 때만 다시 맞춘다. */
    private fun reconcileMicUi() {
        if (micUiRunning != micEngine.isRunning || micUiVolume != store.micVolume || micUiEcho != store.echoStrength) {
            syncMicUi()
        }
    }

    /** 엔진이 밖에서 멈추거나 값이 바뀌어도 화면이 어긋나지 않도록 500ms마다 확인하는 안전망. */
    private val micStatePoll = object : Runnable {
        override fun run() {
            reconcileMicUi()
            mainHandler.postDelayed(this, 500L)
        }
    }

    private fun updateBtPill() {
        val connected = try { micEngine.isBluetoothMicConnected() } catch (_: Exception) { false }
        if (connected) {
            pillBtMic.text = "● BT 마이크 연결됨"
            pillBtMic.setBackgroundResource(R.drawable.bg_pill_green)
            pillBtMic.setTextColor(col(R.color.green))
        } else {
            pillBtMic.text = "● BT 마이크 미연결"
            pillBtMic.setBackgroundResource(R.drawable.bg_pill_amber)
            pillBtMic.setTextColor(col(R.color.amber))
        }
    }

    private fun updateQueueUi() {
        queueAdapter?.submit(queue)
        tvQueueTitle.text = "예약 목록 (${queue.size}곡)"
        updateNextBar()
        updateNavUi()
    }

    private fun updateLibraryUi() {
        favoritesAdapter?.submit(favorites)
        recentAdapter?.submit(recent)
        tvFavTitle.text = "즐겨찾기 (${favorites.size})"
        tvFavEmpty.visibility = if (favorites.isEmpty()) View.VISIBLE else View.GONE
        tvRecentTitle.text = "최근 부른 곡 (${recent.size})"
        tvRecentEmpty.visibility = if (recent.isEmpty()) View.VISIBLE else View.GONE
        updateFavoriteButton()
        updateNavUi()
    }

    private fun updateNextBar() {
        val first = queue.firstOrNull()
        if (first == null) {
            tvNextTitle.text = getString(R.string.next_queue_empty)
            tvNextSub.text = ""
            return
        }
        tvNextTitle.text = "1. ${first.title}"
        val rest = queue.drop(1).take(3).mapIndexed { i, s -> "${i + 2}. ${s.title}" }
        tvNextSub.text = (listOf(first.subtitle()).filter { it.isNotBlank() } + rest).joinToString("  ·  ")
    }

    private fun applySidebarState() {
        sidebar.layoutParams = sidebar.layoutParams.apply {
            width = dp(if (sidebarCollapsed) 64 else 216)
        }
        sidebar.requestLayout()
        brandTextBlock.visibility = if (sidebarCollapsed) View.GONE else View.VISIBLE
        tvBrandSub.visibility = if (sidebarCollapsed) View.GONE else View.VISIBLE
        tvMenuLabel.visibility = if (sidebarCollapsed) View.GONE else View.VISIBLE
        tvSystemLabel.visibility = if (sidebarCollapsed) View.GONE else View.VISIBLE
        btnSettingsMic.text = if (sidebarCollapsed) "●" else "●  설정 · 마이크"
        btnFullscreen.text = if (sidebarCollapsed) "⛶" else getString(R.string.btn_fullscreen)
        btnSidebarToggle.text = if (sidebarCollapsed) "›" else getString(R.string.btn_collapse)
        val pad = dp(if (sidebarCollapsed) 6 else 12)
        sidebar.setPadding(pad, dp(14), pad, dp(12))
        val itemPad = dp(if (sidebarCollapsed) 0 else 12)
        listOf<TextView>(navPlayer, navSearch, navQueue, navFavorites, navRecent).forEach {
            it.setPadding(itemPad, 0, dp(4), 0)
            it.gravity = if (sidebarCollapsed) android.view.Gravity.CENTER else android.view.Gravity.CENTER_VERTICAL
        }
        listOf<TextView>(pillBtMic, btnPlaybackMode, btnUpdate).forEach {
            it.setPadding(dp(if (sidebarCollapsed) 0 else 14), 0, dp(4), 0)
            it.gravity = if (sidebarCollapsed) android.view.Gravity.CENTER else android.view.Gravity.CENTER_VERTICAL
        }
        btnSettingsMic.gravity = if (sidebarCollapsed) android.view.Gravity.CENTER else android.view.Gravity.CENTER_VERTICAL
        updateNavUi()
        updateBtPill()
        val v = BuildConfig.VERSION_NAME
        btnUpdate.text = if (sidebarCollapsed) "●" else "●  업데이트 확인 (v$v)"
        refreshPlaybackModeUi()
    }

    /**
     * `화면 크게 보기`(확장) ↔ `화면 복원` 전환.
     * 확장 중에는 몰입형 전체화면(시스템 바 숨김)으로 들어가고, 해제하면 확장 직전의 몰입 상태로 되돌린다.
     */
    private fun setTheaterMode(expand: Boolean) {
        if (expandedPlayer == expand) return
        if (expand) {
            immersiveBeforeExpand = immersive
            applyImmersiveBars(true)
        } else {
            applyImmersiveBars(immersiveBeforeExpand)
        }
        expandedPlayer = expand
        applyExpandedPlayer()
        if (expand) toast(getString(R.string.theater_hint))
    }

    private fun applyExpandedPlayer() {
        btnExpandPlayer.text = getString(if (expandedPlayer) R.string.restore_player else R.string.expand_player)
        applyChromeLayout()
    }

    /**
     * 로그인 모드(loginMode)와 `화면 크게 보기`(expandedPlayer) 상태에 맞춰 주변 크롬과 여백을
     * 한 번에 적용한다. 확장 중이면 사이드바·오른쪽 패널·상단 헤더·진행 바·하단 컨트롤 도크·
     * `바로 다음 예약곡` 바·플레이어 배지·`반주 플레이어로 전환` 버튼을 모두 숨기고,
     * 영상 위 오른쪽 위의 떠 있는 `화면 복원` 버튼만 남긴다. 여백을 0으로 만들어 플레이어
     * 카드(WebView)가 화면 전체를 채우게 한다. 로그인 모드를 나가면 이전 상태(사이드바 접힘,
     * 화면 크게 보기, 전체화면)를 그대로 복원한다.
     */
    private fun applyChromeLayout() {
        if (!::sidebar.isInitialized || !::rightPanel.isInitialized || !::centerColumn.isInitialized) return
        val login = loginMode
        val expanded = expandedPlayer
        sidebar.visibility = if (TheaterLayout.sidebarVisible(login, expanded)) View.VISIBLE else View.GONE
        rightPanel.visibility = if (TheaterLayout.rightPanelVisible(login, expanded)) View.VISIBLE else View.GONE
        topHeader.visibility = if (TheaterLayout.topHeaderVisible(login, expanded)) View.VISIBLE else View.GONE
        dock.visibility = if (TheaterLayout.dockVisible(login, expanded)) View.VISIBLE else View.GONE
        nextBar.visibility = if (TheaterLayout.nextBarVisible(login, expanded)) View.VISIBLE else View.GONE
        playerProgress.visibility = if (TheaterLayout.progressVisible(login, expanded)) View.VISIBLE else View.GONE
        btnExpandPlayer.visibility = if (TheaterLayout.expandButtonVisible(login, expanded)) View.VISIBLE else View.GONE
        btnFloatingRestore.visibility =
            if (TheaterLayout.floatingRestoreVisible(login, expanded)) View.VISIBLE else View.GONE
        tvYouTubeBadge.visibility = if (TheaterLayout.youtubeBadgeVisible(login, expanded)) View.VISIBLE else View.GONE
        tvSongTagBadge.visibility = if (TheaterLayout.songTagBadgeVisible(login, expanded)) View.VISIBLE else View.GONE
        if ((webMode || loginMode) && TheaterLayout.switchEmbedVisible(login, expanded)) {
            btnSwitchEmbed.visibility = View.VISIBLE
        } else {
            btnSwitchEmbed.visibility = View.GONE
        }
        btnExpandPlayer.text = getString(if (expanded) R.string.restore_player else R.string.expand_player)

        val hPad = dp(TheaterLayout.centerHorizontalPaddingDp(login, expanded))
        val vPad = dp(TheaterLayout.centerVerticalPaddingDp(login, expanded))
        val curHPad = centerColumn.paddingStart
        val curVPad = centerColumn.paddingTop
        if (curHPad != hPad || curVPad != vPad) {
            centerColumn.setPaddingRelative(hPad, vPad, hPad, vPad)
        }

        (playerCard.layoutParams as? ViewGroup.MarginLayoutParams)?.let {
            val top = dp(TheaterLayout.playerCardTopMarginDp(login, expanded))
            if (it.topMargin != top) {
                it.topMargin = top
                playerCard.layoutParams = it
            }
        }
        (webPlayer.layoutParams as? ViewGroup.MarginLayoutParams)?.let {
            val m = dp(TheaterLayout.webPlayerMarginDp(login, expanded))
            if (it.leftMargin != m || it.topMargin != m || it.rightMargin != m || it.bottomMargin != m) {
                it.setMargins(m, m, m, m)
                webPlayer.layoutParams = it
            }
        }
        // 확장 중에는 테두리·모서리 없는 검은 배경으로 바꾸고, 루트의 시스템 바 인셋 패딩을 걸지 않아
        // 16:9 영상이 화면 가장자리까지 꽉 찬다.
        val edgeToEdge = expanded && !login
        playerCard.setBackgroundResource(if (edgeToEdge) R.drawable.bg_player_expanded else R.drawable.bg_player)
        if (root.fitsSystemWindows == edgeToEdge) root.fitsSystemWindows = !edgeToEdge
        playerCard.requestLayout()
    }

    private fun showPage(page: Page) {
        currentPage = page
        pageMain.visibility = if (page == Page.MAIN) View.VISIBLE else View.GONE
        pageFavorites.visibility = if (page == Page.FAVORITES) View.VISIBLE else View.GONE
        pageRecent.visibility = if (page == Page.RECENT) View.VISIBLE else View.GONE
        updateNavUi()
    }

    // ---------------------------------------------------------------- 재생
    private fun playSong(song: Song, rememberPrevious: Boolean = true, fromAutoSkip: Boolean = false) {
        if (!fromAutoSkip) {
            // 사용자가 직접 고른 곡마다 자동 스킵 시도를 새로 센다(1곡당 최대 5회).
            autoSkipAttempts = 0
            autoSkipTried.clear()
        }
        val previous = currentSong
        if (rememberPrevious && previous != null && previous.videoId != song.videoId) {
            rememberPlayed(previous)
        }
        currentSong = song
        hidePlayerError()
        lastPosMs = 0.0
        lastDurMs = song.durationSec * 1000.0
        lastProgressProgress = -1
        seekProgress.progress = 0
        webEndHandled = false

        val mode = store.playbackMode
        if (ExternalPlayback.shouldOpenExternal(mode)) {
            // 외부 재생(공식 YouTube 앱·기본 브라우저): 앱은 외부 앱의 재생 상태를 감지할 수 없으므로
            // 고른 곡을 바로 '최근 부른 곡'에 기록하고 현재 곡만 표시한 채 외부 앱으로 연다.
            rememberPlayed(song)
            isPlaying = false
            updateNowPlayingUi()
            updatePlayPauseButton()
            updateFavoriteButton()
            tvNowPlayingTag.text = ExternalPlayback.nowPlayingTag(mode, song.channel)
            openExternally(song, mode)
            return
        }

        isPlaying = true
        updateNowPlayingUi()
        updatePlayPauseButton()
        updateFavoriteButton()
        if (webMode) {
            // 웹 재생 중 새 곡은 먼저 player.html 임베드로 시도하고, 막히면 다시 웹으로 자동 전환된다.
            pendingPlayVideoId = song.videoId
            loadEmbedPlayer()
        } else if (!playerReady) {
            // 임베드 페이지가 아직 준비 중이면 준비되는 대로 재생한다.
            pendingPlayVideoId = song.videoId
        } else {
            eval("playVideo('${escapeJs(song.videoId)}')")
            applyPlaybackSettings()
        }
        tvNowPlayingTag.text = "● 지금 재생 중" + if (song.channel.isNotBlank()) " · ${song.channel}" else ""
    }

    private fun applyPlaybackSettings() {
        if (webMode) {
            evalWeb("try{v.playbackRate=${String.format(Locale.US, "%.2f", currentSpeed)};}catch(e){} try{v.volume=${store.accompanimentVolume / 100.0};}catch(e){} return '';")
            return
        }
        eval("setRate(${String.format(Locale.US, "%.2f", currentSpeed)})")
        eval("setVolume(${store.accompanimentVolume})")
    }

    private fun togglePlayPause() {
        val song = currentSong
        if (song == null) {
            toast("먼저 곡을 선택하세요")
            return
        }
        val mode = store.playbackMode
        if (ExternalPlayback.shouldOpenExternal(mode)) {
            // 외부 재생 모드: 외부 앱의 재생/일시정지는 앱이 제어할 수 없으므로 곡을 다시 외부에서 연다.
            openExternally(song, mode)
            return
        }
        if (webMode) {
            if (isPlaying) {
                evalWeb("v.pause(); return '';")
                isPlaying = false
            } else {
                if (webEndHandled) {
                    webEndHandled = false
                    evalWeb("v.currentTime=0; v.play(); return '';")
                } else {
                    evalWeb("v.play(); return '';")
                }
                isPlaying = true
            }
        } else if (isPlaying) {
            eval("pause()")
            isPlaying = false
        } else {
            eval("play()")
            isPlaying = true
        }
        updatePlayPauseButton()
    }

    /**
     * 영상 화면을 한 번 탭하면 재생 중에는 일시정지, 멈춰 있으면 다시 재생한다.
     * player.html의 투명 탭 레이어가 YouTube iframe의 터치를 가로채지 않고
     * `AndroidBridge.onPlayerTap()`으로 알려 주며, `화면 복원`·진행 바 같은 Android 버튼은
     * WebView 위에 있어 이 경로와 겹치지 않는다. 일반 화면·`화면 크게 보기` 모두 같은 플레이어를 쓴다.
     */
    private fun onVideoTapped() {
        val allowed = VideoTap.shouldToggle(
            hasSong = currentSong != null,
            playerReady = playerReady,
            webMode = webMode,
            loginMode = loginMode,
            errorVisible = playerErrorOverlay.visibility == View.VISIBLE,
            externalMode = ExternalPlayback.shouldOpenExternal(store.playbackMode),
        )
        if (!allowed) return
        val wasPlaying = isPlaying
        togglePlayPause()
        showTapFeedback(pausedNow = wasPlaying)
    }

    /** 탭 토글 직후 영상 중앙에 재생/일시정지 아이콘을 잠깐 보여 준다. */
    private fun showTapFeedback(pausedNow: Boolean) {
        if (!::tvTapFeedback.isInitialized) return
        tvTapFeedback.text = VideoTap.feedbackText(pausedNow)
        tvTapFeedback.visibility = View.VISIBLE
        mainHandler.removeCallbacks(hideTapFeedback)
        mainHandler.postDelayed(hideTapFeedback, VideoTap.FEEDBACK_MS)
    }

    private val hideTapFeedback = Runnable {
        if (::tvTapFeedback.isInitialized) tvTapFeedback.visibility = View.GONE
    }

    private fun playNextFromQueue() {
        val (rest, next) = KaraokeQueue.popFirst(queue)
        if (next == null) {
            toast("예약된 곡이 없습니다. 검색 결과에서 '+ 예약'을 눌러 추가하세요.")
            return
        }
        queue = rest.toMutableList()
        store.queue = queue
        updateQueueUi()
        playSong(next, rememberPrevious = true)
    }

    private fun playPrevious() {
        val (rest, prev) = LibraryLogic.popHistory(history)
        if (prev == null) {
            toast("이전 곡이 없습니다")
            return
        }
        history = rest.toMutableList()
        playSong(prev, rememberPrevious = false)
    }

    private fun rememberPlayed(song: Song) {
        recent = LibraryLogic.addRecent(recent, song).toMutableList()
        store.recent = recent
        history = LibraryLogic.pushHistory(history, song).toMutableList()
        updateLibraryUi()
    }

    private fun handlePlayerState(state: Int) {
        when (state) {
            PlayerState.PLAYING -> {
                isPlaying = true
                hidePlayerError()
                updatePlayPauseButton()
                val song = currentSong
                tvNowPlayingTag.text = "● 지금 재생 중" + if (song != null && song.channel.isNotBlank()) " · ${song.channel}" else ""
            }
            PlayerState.PAUSED -> {
                isPlaying = false
                updatePlayPauseButton()
            }
            PlayerState.BUFFERING -> {
                tvNowPlayingTag.text = "● 연결 중…"
            }
            PlayerState.ENDED -> {
                isPlaying = false
                updatePlayPauseButton()
                onSongEnded()
            }
        }
    }

    private fun onSongEnded() {
        val finished = currentSong
        if (finished != null) rememberPlayed(finished)
        if (!autoNext) {
            currentSong = null
            updateNowPlayingUi()
            return
        }
        val (rest, next) = KaraokeQueue.popFirst(queue)
        if (next != null) {
            queue = rest.toMutableList()
            store.queue = queue
            updateQueueUi()
            playSong(next, rememberPrevious = false)
        } else {
            currentSong = null
            isPlaying = false
            updateNowPlayingUi()
            updatePlayPauseButton()
            updateFavoriteButton()
            tvNowPlayingTag.text = "● 재생 완료 — 예약된 곡이 없습니다"
        }
    }

    private fun updateProgress(posMs: Double, durMs: Double) {
        if (posMs < 0 || !posMs.isFinite()) return
        lastPosMs = posMs
        if (durMs > 0 && durMs.isFinite()) lastDurMs = durMs
        if (seekingByUser) return
        tvPos.text = YouTubeSearchParser.formatDuration((posMs / 1000.0).toInt())
        if (lastDurMs > 0) {
            tvDur.text = YouTubeSearchParser.formatDuration((lastDurMs / 1000.0).toInt())
            val p = ((posMs / lastDurMs) * 1000.0).toInt().coerceIn(0, 1000)
            if (p != lastProgressProgress) {
                lastProgressProgress = p
                seekProgress.progress = p
            }
        }
    }

    private fun handlePlayerError(code: Int) {
        val song = currentSong
        // 101/150/153(임베드 제한·설정 오류)이면 검은 웹 화면으로 떨어뜨리지 않고,
        // 차단 기억에 기록한 뒤 현재 검색 결과의 다음 임베드 허용 후보로 자동 전환한다.
        if (EmbedSkipPolicy.isEmbedBlockedError(code) && song != null && !webMode) {
            handleEmbedBlocked(song, code)
            return
        }
        when (code) {
            101, 150, 153 -> showPlayerError(
                "이 영상은 YouTube 임베드 재생이 제한되어 있습니다.",
                "'${song?.title ?: "선택한 곡"}'은(는) YouTube 정책상 앱 안 임베드로 재생할 수 없습니다. '유튜브 웹 재생'·'YouTube에서 열기'로 재생하거나 다른 검색 결과를 선택해 주세요."
            )
            100 -> showPlayerError(
                "영상을 찾을 수 없습니다.",
                "삭제되었거나 비공개 영상입니다. 다른 검색 결과를 선택해 주세요."
            )
            else -> showPlayerError(
                "YouTube 재생 중 오류가 발생했습니다 (코드 $code).",
                "다른 검색 결과를 선택하거나 YouTube에서 열어 주세요."
            )
        }
    }

    /**
     * 임베드 재생 오류(101/150/153): 실패한 영상·채널을 기기에 기억하고,
     * 현재 검색 결과에서 다음 임베드 허용 후보를 찾아 자동으로 이어 재생한다.
     * 자동 스킵은 사용자가 고른 곡당 최대 [EmbedSkipPolicy.MAX_AUTO_SKIPS]회까지만 시도한다.
     */
    private fun handleEmbedBlocked(song: Song, code: Int) {
        val updated = EmbedBlocklist.recordFailure(store.embedBlocklist, song)
        store.embedBlocklist = updated
        // 차단 목록이 바뀌었으니 검색 결과에서 실패한 영상을 바로 숨긴다.
        applyFilterToCurrentResults()
        if (!EmbedSkipPolicy.canAutoSkip(autoSkipAttempts)) {
            showPlayerError(
                EmbedSkipPolicy.LIMIT_TITLE,
                "임베드 차단 영상이 계속되어 자동 전환을 멈췄습니다. '유튜브 웹 재생' 또는 'YouTube에서 열기'로 직접 재생하거나 다른 곡을 골라 주세요. (오류 $code)"
            )
            return
        }
        autoSkipTried.add(song.videoId)
        val ordered = SearchQuery.filterResults(rawResults, autoFilter)
        val next = EmbedSkipPolicy.nextCandidate(song, ordered, autoSkipTried, updated)
        if (next == null) {
            showPlayerError(
                EmbedSkipPolicy.NO_CANDIDATE_TITLE,
                "'${song.title}'은(는) 임베드로 재생할 수 없어 차단 목록에 기억했습니다. 다음 검색부터 자동으로 숨겨집니다. '유튜브 웹 재생' 또는 'YouTube에서 열기'로 직접 재생하거나 다른 곡을 골라 주세요. (오류 $code)"
            )
            return
        }
        autoSkipAttempts += 1
        toast(EmbedSkipPolicy.AUTO_SKIP_TOAST)
        playSong(next, rememberPrevious = false, fromAutoSkip = true)
    }

    private fun handleBridgeError(code: Int) {
        showPlayerError(
            "YouTube 플레이어를 불러오지 못했습니다.",
            "네트워크 연결을 확인한 뒤 다시 시도해 주세요. (코드 $code)"
        )
    }

    private fun showPlayerError(title: String, detail: String) {
        tvPlayerError.text = title
        tvPlayerErrorDetail.text = detail
        playerErrorOverlay.visibility = View.VISIBLE
        isPlaying = false
        updatePlayPauseButton()
    }

    private fun hidePlayerError() {
        playerErrorOverlay.visibility = View.GONE
    }

    /** 오류 오버레이의 `YouTube에서 열기`: 공식 YouTube 앱(없으면 기본 브라우저)으로 현재 곡을 연다. */
    private fun openCurrentOnYouTube() {
        val song = currentSong
        if (song == null) {
            toast("재생 중인 곡이 없습니다")
            return
        }
        openExternally(song, ExternalPlayback.PlaybackMode.YOUTUBE_APP)
    }

    /** 플레이어 상단·재생 방식 다이얼로그의 빠른 열기 버튼: 고른 방식으로 현재 곡을 바로 외부에서 연다. */
    private fun openCurrentExternally(mode: ExternalPlayback.PlaybackMode) {
        val song = currentSong
        if (song == null) {
            toast(ExternalPlayback.NO_SONG_TOAST)
            return
        }
        rememberPlayed(song)
        openExternally(song, mode)
    }

    /**
     * 곡을 앱 밖에서 연다.
     * - [ExternalPlayback.PlaybackMode.YOUTUBE_APP]: 공식 YouTube 앱 패키지(`com.google.android.youtube`)로
     *   명시적 ACTION_VIEW. 설치되어 있지 않으면(ActivityNotFoundException) 안내 후 기본 브라우저로 대체한다.
     * - [ExternalPlayback.PlaybackMode.BROWSER]: `ACTION_VIEW` + `CATEGORY_BROWSABLE`로 기본 브라우저에서 연다.
     *   가능하면 공식 YouTube 앱이 가로채지 않도록 실제 브라우저 앱 패키지를 찾아 지정하고,
     *   찾지 못하면 패키지 없는 표준 ACTION_VIEW로 그대로 연다.
     * 앱 안 WebView의 로그인 세션을 외부로 옮기지 않으며, 광고 차단 기능은 없다.
     */
    private fun openExternally(song: Song, mode: ExternalPlayback.PlaybackMode) {
        val url = ExternalPlayback.watchUrl(song.videoId)
        if (url.isEmpty()) {
            toast(ExternalPlayback.INVALID_VIDEO_TOAST)
            return
        }
        if (mode == ExternalPlayback.PlaybackMode.YOUTUBE_APP) {
            val youtubeIntent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
                .addCategory(Intent.CATEGORY_BROWSABLE)
                .setPackage(ExternalPlayback.OFFICIAL_YOUTUBE_PACKAGE)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            try {
                startActivity(youtubeIntent)
                return
            } catch (e: ActivityNotFoundException) {
                toast(ExternalPlayback.YOUTUBE_APP_FALLBACK_TOAST)
            } catch (e: Exception) {
                toast(ExternalPlayback.YOUTUBE_APP_FALLBACK_TOAST)
            }
        }
        launchBrowser(url)
    }

    /** 표준 ACTION_VIEW(+CATEGORY_BROWSABLE)로 기본 브라우저에서 연다. 실패하면 패키지 없는 인텐트로 한 번 더 시도한다. */
    private fun launchBrowser(url: String) {
        val base = Intent(Intent.ACTION_VIEW, Uri.parse(url))
            .addCategory(Intent.CATEGORY_BROWSABLE)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val browserPkg = resolveBrowserPackage()
        val browserIntent = if (browserPkg != null) Intent(base).setPackage(browserPkg) else base
        try {
            startActivity(browserIntent)
            return
        } catch (_: ActivityNotFoundException) {
        } catch (_: Exception) {
            toast(ExternalPlayback.NO_EXTERNAL_APP_TOAST)
            return
        }
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (_: Exception) {
            toast(ExternalPlayback.NO_EXTERNAL_APP_TOAST)
        }
    }

    /**
     * `기본 브라우저` 모드에서 공식 YouTube 앱 대신 실제 브라우저 앱을 고르기 위한 패키지 조회.
     * 1) 일반 https 주소(공식 YouTube 앱이 처리하지 않는 주소)를 처리하는 기본 앱 = 기본 브라우저
     * 2) 못 찾으면 YouTube 시청 주소를 처리하는 앱 중 공식 YouTube 앱을 제외한 첫 번째 앱
     * 둘 다 없으면 null(호출부는 패키지 없는 표준 ACTION_VIEW를 사용).
     */
    private fun resolveBrowserPackage(): String? {
        try {
            val probe = Intent(Intent.ACTION_VIEW, Uri.parse(ExternalPlayback.BROWSER_PROBE_URL))
                .addCategory(Intent.CATEGORY_BROWSABLE)
            val resolved = packageManager.resolveActivity(probe, PackageManager.MATCH_DEFAULT_ONLY)
            val pkg = resolved?.activityInfo?.packageName
            if (pkg != null && pkg != ExternalPlayback.OFFICIAL_YOUTUBE_PACKAGE) return pkg
        } catch (_: Exception) {
        }
        try {
            val watch = Intent(Intent.ACTION_VIEW, Uri.parse(ExternalPlayback.WATCH_URL_PREFIX + "dQw4w9WgXcQ"))
                .addCategory(Intent.CATEGORY_BROWSABLE)
            val handlers = packageManager.queryIntentActivities(watch, PackageManager.MATCH_DEFAULT_ONLY)
            val pkg = handlers.firstOrNull { it.activityInfo?.packageName != ExternalPlayback.OFFICIAL_YOUTUBE_PACKAGE }
                ?.activityInfo?.packageName
            if (pkg != null) return pkg
        } catch (_: Exception) {
        }
        return null
    }

    private fun toggleCurrentFavorite() {
        val song = currentSong
        if (song == null) {
            toast("먼저 곡을 선택하세요")
            return
        }
        val updated = LibraryLogic.toggleFavorite(favorites, song)
        val added = updated.size > favorites.size
        favorites = updated.toMutableList()
        store.favorites = favorites
        updateLibraryUi()
        toast(if (added) "즐겨찾기에 추가했습니다" else "즐겨찾기에서 제거했습니다")
    }

    private fun removeFavorite(song: Song) {
        favorites = LibraryLogic.removeFavorite(favorites, song.videoId).toMutableList()
        store.favorites = favorites
        updateLibraryUi()
    }

    private fun removeRecent(song: Song) {
        recent = recent.filterNot { it.videoId == song.videoId }.toMutableList()
        store.recent = recent
        updateLibraryUi()
    }

    private fun setSpeed(value: Float) {
        currentSpeed = value.coerceIn(0.8f, 1.2f)
        store.speed = currentSpeed
        updateSpeedChips()
        if (webMode) evalWeb("try{v.playbackRate=${String.format(Locale.US, "%.2f", currentSpeed)};}catch(e){} return '';")
        else eval("setRate(${String.format(Locale.US, "%.2f", currentSpeed)})")
    }

    // ---------------------------------------------------------------- 예약 목록
    private fun addToQueue(song: Song) {
        val updated = KaraokeQueue.add(queue, song)
        if (updated.size == queue.size) {
            toast(if (KaraokeQueue.contains(queue, song.videoId)) "이미 예약 목록에 있습니다" else "예약 목록이 가득 찼습니다 (최대 ${KaraokeQueue.MAX_QUEUE}곡)")
            return
        }
        queue = updated.toMutableList()
        store.queue = queue
        updateQueueUi()
        toast("예약 목록에 추가: ${song.title}")
    }

    private fun moveQueueUp(index: Int) {
        val updated = KaraokeQueue.moveUp(queue, index)
        if (updated === queue) return
        queue = updated.toMutableList()
        store.queue = queue
        updateQueueUi()
    }

    private fun removeFromQueue(index: Int) {
        queue = KaraokeQueue.removeAt(queue, index).toMutableList()
        store.queue = queue
        updateQueueUi()
    }

    private fun clearQueue() {
        if (queue.isEmpty()) {
            toast("예약 목록이 이미 비어 있습니다")
            return
        }
        queue = KaraokeQueue.clear(queue).toMutableList()
        store.queue = queue
        updateQueueUi()
        toast("예약 목록을 비웠습니다")
    }

    // ---------------------------------------------------------------- 검색
    private fun toggleChip(chip: SearchQuery.Chip) {
        // 선택된 칩을 다시 누르면 통합 검색으로 돌아간다. 통합은 항상 기본 선택 상태를 유지한다.
        selectedChip = if (selectedChip == chip) SearchQuery.DEFAULT_CHIP else chip
        store.selectedChip = selectedChip.name
        updateChipUi()
        if (etSearch.text.toString().isNotBlank() && rawResults.isNotEmpty()) {
            // 칩이 바뀌면 같은 검색어로 다시 검색한다
            doSearch()
        }
    }

    private fun doSearch() {
        val raw = etSearch.text.toString().trim()
        if (raw.isBlank()) {
            toast("검색어를 입력하세요")
            return
        }
        if (searchInFlight) return
        val query = SearchQuery.buildQuery(raw, selectedChip, autoFilter)
        lastQuery = query
        searchInFlight = true
        val seq = ++searchSeq
        showSearchStatus("'$query' 검색 중…", showWebButton = false)
        btnSearch.isEnabled = false

        executor.execute {
            val apiKey = store.youtubeApiKey
            var apiFailure: YouTubeDataApi.ApiException? = null
            var songs: List<Song>? = null
            var usedApi = false
            if (YouTubeDataApi.isConfigured(apiKey)) {
                try {
                    // 키가 있으면 YouTube Data API v3(videoEmbeddable=true)로 임베드 허용 영상만 받아온다.
                    songs = YouTubeDataApi.search(apiKey, query)
                    usedApi = true
                } catch (e: YouTubeDataApi.ApiException) {
                    apiFailure = e
                }
            }
            if (songs == null) {
                // 키가 없거나 API 오류(키 오류·쿼터 초과·429 등)면 기존 검색으로 안전하게 폴백한다.
                songs = try {
                    YouTubeSearchClient.search(query)
                } catch (e: Exception) {
                    null
                }
            }
            val finalSongs = songs
            val failure = apiFailure
            runOnUiThread {
                if (seq != searchSeq) return@runOnUiThread
                searchInFlight = false
                btnSearch.isEnabled = true
                if (failure != null) toast(failure.userMessage)
                if (finalSongs == null) {
                    rawResults = emptyList()
                    lastSearchUsedApi = false
                    applyFilterToCurrentResults()
                    showSearchStatus("YouTube 검색을 불러오지 못했습니다. 네트워크를 확인하거나 'YouTube에서 열기'로 직접 찾아보세요.", showWebButton = true)
                    return@runOnUiThread
                }
                rawResults = finalSongs
                lastSearchUsedApi = usedApi
                applyFilterToCurrentResults()
                if (finalSongs.isEmpty()) {
                    showSearchStatus("검색 결과가 없습니다. 검색어를 바꾸거나 'YouTube에서 열기'로 직접 찾아보세요.", showWebButton = true)
                }
            }
        }
    }

    private fun applyFilterToCurrentResults() {
        val autoFiltered = SearchQuery.filterResults(rawResults, autoFilter)
        val filtered = EmbedBlocklist.apply(autoFiltered, store.embedBlocklist)
        val blocklistHidden = EmbedBlocklist.countHidden(autoFiltered, store.embedBlocklist)
        resultsAdapter?.submit(filtered)
        val label = StringBuilder("검색 결과 (${filtered.size})")
        if (autoFiltered.size != rawResults.size) label.append(" · 원본 ${rawResults.size}개에서 필터")
        if (blocklistHidden > 0) label.append(" · 차단 기억 ${blocklistHidden}개 숨김")
        if (lastSearchUsedApi) label.append(" · YouTube API 임베드 허용")
        tvResultsCount.text = label.toString()
        if (rawResults.isNotEmpty() && filtered.isEmpty()) {
            showSearchStatus("반주 자동 필터·차단 기억으로 모든 결과가 걸러졌습니다. 필터를 끄거나 설정에서 차단 목록을 초기화해 보세요.", showWebButton = true)
        } else if (rawResults.isNotEmpty()) {
            hideSearchStatus()
        }
    }

    private fun showSearchStatus(message: String, showWebButton: Boolean) {
        tvSearchStatus.visibility = View.VISIBLE
        tvSearchStatus.text = message
        btnOpenWebSearch.visibility = if (showWebButton) View.VISIBLE else View.GONE
    }

    private fun hideSearchStatus() {
        tvSearchStatus.visibility = View.GONE
        btnOpenWebSearch.visibility = View.GONE
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun openWebSearchDialog(query: String) {
        try { webSearchDialog?.dismiss() } catch (_: Exception) {}
        val dialog = Dialog(this, R.style.Theme_PickleKaraoke_Dialog)
        dialog.setContentView(R.layout.dialog_websearch)
        val title = dialog.findViewById<TextView>(R.id.tvWebSearchTitle)
        val btnClose = dialog.findViewById<TextView>(R.id.btnCloseWebSearch)
        val web = dialog.findViewById<WebView>(R.id.webSearchFallback)
        title.text = "YouTube 검색 · $query"
        web.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            mediaPlaybackRequiresUserGesture = false
            cacheMode = WebSettings.LOAD_DEFAULT
            userAgentString = YouTubeSearchClient.USER_AGENT
        }
        web.setBackgroundColor(0xFF0D0F12.toInt())
        web.webChromeClient = WebChromeClient()
        web.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                val uri = request?.url ?: return false
                val videoId = extractVideoId(uri)
                if (videoId != null) {
                    runOnUiThread { onWebSearchVideoPicked(videoId) }
                    return true
                }
                val host = uri.host.orEmpty()
                return !(host.contains("youtube.com") || host.contains("youtu.be") || host.contains("google.com"))
            }

            override fun doUpdateVisitedHistory(view: WebView?, url: String?, isReload: Boolean) {
                if (url == null) return
                val videoId = extractVideoId(Uri.parse(url))
                if (videoId != null) runOnUiThread { onWebSearchVideoPicked(videoId) }
            }
        }
        btnClose.setOnClickListener { dialog.dismiss() }
        dialog.setOnDismissListener {
            try { web.stopLoading() } catch (_: Exception) {}
            if (webSearchDialog === dialog) {
                webSearchDialog = null
                webSearchView = null
            }
        }
        val encoded = URLEncoder.encode(query, "UTF-8")
        web.loadUrl("https://m.youtube.com/results?search_query=$encoded")
        webSearchDialog = dialog
        webSearchView = web
        dialog.show()
        dialog.window?.let { w ->
            val dm = resources.displayMetrics
            w.setLayout((dm.widthPixels * 0.72).toInt().coerceAtLeast(dp(420)), (dm.heightPixels * 0.88).toInt())
        }
    }

    private fun onWebSearchVideoPicked(videoId: String) {
        try { webSearchDialog?.dismiss() } catch (_: Exception) {}
        if (videoId.length < 6) return
        val title = "YouTube에서 선택한 영상"
        val song = Song(
            videoId = videoId,
            title = title,
            channel = "YouTube",
            durationSec = 0,
            thumbnailUrl = String.format(Locale.US, YouTubeSearchParser.THUMBNAIL_URL_TEMPLATE, videoId),
        )
        playSong(song)
    }

    private fun extractVideoId(uri: Uri): String? {
        val host = uri.host.orEmpty().lowercase(Locale.US)
        val path = uri.path.orEmpty()
        if (host.contains("youtu.be")) {
            val id = path.trim('/').substringBefore('/')
            if (id.length >= 6) return id
        }
        if (host.contains("youtube.com")) {
            if (path.startsWith("/watch")) {
                val v = uri.getQueryParameter("v")
                if (!v.isNullOrBlank() && v.length >= 6) return v
            }
            if (path.startsWith("/shorts/")) {
                val id = path.removePrefix("/shorts/").substringBefore('/')
                if (id.length >= 6) return id
            }
        }
        return null
    }

    // ---------------------------------------------------------------- 마이크 / 설정
    private fun applyMicParams() {
        micEngine.micGain = MicEchoEngine.micVolumeToGain(store.micVolume)
        micEngine.echoWet = MicEchoEngine.echoStrengthToWet(store.echoStrength)
    }

    /**
     * `마이크 볼륨` 변경의 단일 경로: 메인 바 슬라이더와 `설정 · 마이크` 슬라이더가
     * 둘 다 이 함수를 부른다. 저장 → 실행 중인 엔진에 즉시 반영 → 양쪽 슬라이더·수치를 한 번에 맞춘다.
     */
    private fun onMicVolumeChanged(percent: Int) {
        val value = MicUiState.resolveVolume(store.micVolume, percent)
        if (store.micVolume != value) store.micVolume = value
        applyMicParams()
        syncMicUi()
    }

    /** `에코 강도` 변경의 단일 경로(메인 바 ↔ `설정 · 마이크` 양방향 동기화). */
    private fun onEchoStrengthChanged(percent: Int) {
        val value = MicUiState.resolveEcho(store.echoStrength, percent)
        if (store.echoStrength != value) store.echoStrength = value
        applyMicParams()
        syncMicUi()
    }

    private fun hasPermission(permission: String): Boolean =
        ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED

    private fun requestPermissionAndStartMic() {
        val needed = mutableListOf<String>()
        if (!hasPermission(Manifest.permission.RECORD_AUDIO)) needed.add(Manifest.permission.RECORD_AUDIO)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !hasPermission(Manifest.permission.BLUETOOTH_CONNECT)) {
            needed.add(Manifest.permission.BLUETOOTH_CONNECT)
        }
        if (needed.isNotEmpty()) {
            toast("마이크 사용을 위해 '마이크'와 '주변 기기(블루투스)' 권한을 허용해 주세요")
            micPermissionLauncher.launch(needed.toTypedArray())
        } else {
            startMicEngine()
        }
    }

    private fun startMicEngine() {
        applyMicParams()
        val ok = micEngine.start()
        if (!ok) micTestMode = false
        syncMicUi()
        updateBtPill()
    }

    private fun toggleMic() {
        setMicEnabled(on = !micEngine.isRunning, viaTest = false)
    }

    private fun toggleMicTest() {
        setMicEnabled(on = !micEngine.isRunning, viaTest = true)
    }

    /**
     * 마이크 켜기/끄기의 단일 경로. 메인 `마이크 켜짐/꺼짐` 버튼·`마이크 테스트` 버튼·
     * `설정 · 마이크`의 `마이크 테스트 시작/중지` 버튼이 모두 여기를 거치고,
     * 실제 상태가 바뀌면 [syncMicUi]가 양쪽 화면을 함께 맞춘다.
     */
    private fun setMicEnabled(on: Boolean, viaTest: Boolean) {
        if (on) {
            micTestMode = viaTest
            requestPermissionAndStartMic()
        } else {
            micTestMode = false
            micEngine.stop()
            syncMicUi()
            updateBtPill()
        }
    }

    private fun handleMicEvent(message: String) {
        when {
            message == "started" -> {
                syncMicUi()
                updateBtPill()
                if (micTestMode) toast("마이크 테스트 중 — 태블릿 스피커로 소리가 나는지 확인하세요")
            }
            message == "stopped" -> {
                micTestMode = false
                syncMicUi()
                updateBtPill()
            }
            message.startsWith("error:") -> {
                micTestMode = false
                toast(message.removePrefix("error:"))
                syncMicUi()
                updateBtPill()
            }
        }
    }

    // ---------------------------------------------------------------- 폰으로 키 보내기 / 키 보기 토글
    /** 설정 다이얼로그의 `보기`/`숨기기`를 눌렀을 때: 평문↔비밀번호로 바꾸고 커서 위치를 유지한다. */
    private fun toggleApiKeyVisibility() {
        val input = dlgApiKeyInput ?: return
        dlgApiKeyVisible = !dlgApiKeyVisible
        val text = input.text?.toString().orEmpty()
        val len = text.length
        var start = input.selectionStart
        var end = input.selectionEnd
        if (start < 0 || start > len) start = len
        if (end < 0 || end > len) end = len
        input.inputType = if (dlgApiKeyVisible) {
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
        } else {
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        }
        dlgApiKeyTypeface?.let { input.typeface = it }
        input.setText(text)
        input.setSelection(start, end)
        dlgApiKeyToggle?.text = getString(if (dlgApiKeyVisible) R.string.api_key_hide else R.string.api_key_show)
    }

    /** 키 전송 남은 시간 표시(1초마다)와 3분 타임아웃 종료를 처리한다. */
    private val keyTransferTick = object : Runnable {
        override fun run() {
            if (keyTransferServer == null) return
            val remainingMs = (keyTransferDeadline - System.currentTimeMillis()).coerceAtLeast(0L)
            if (remainingMs <= 0L) {
                stopKeyTransfer(getString(R.string.api_key_transfer_timeout))
                return
            }
            val totalSec = ((remainingMs + 999L) / 1000L).toInt()
            dlgKeyTransferStatus?.text = getString(R.string.api_key_transfer_remaining, totalSec / 60, totalSec % 60)
            mainHandler.postDelayed(this, 1000L)
        }
    }

    /** `폰으로 키 보내기` 버튼: 일회성 로컬 HTTP 서버를 시작하거나, 이미 켜져 있으면 중지한다. */
    private fun toggleKeyTransfer() {
        if (keyTransferServer != null) {
            stopKeyTransfer(getString(R.string.api_key_transfer_stopped))
            return
        }
        val token = KeyTransferServer.generateToken()
        val server = KeyTransferServer(
            token = token,
            timeoutMs = KEY_TRANSFER_TIMEOUT_MS,
            onKeyReceived = { key -> mainHandler.post { onApiKeyReceivedFromPhone(key) } },
            onTimeout = {
                mainHandler.post {
                    if (keyTransferServer != null) stopKeyTransfer(getString(R.string.api_key_transfer_timeout))
                }
            },
        )
        try {
            server.start()
        } catch (e: Exception) {
            try { server.stop() } catch (_: Exception) {}
            toast(getString(R.string.api_key_transfer_start_failed))
            return
        }
        keyTransferServer = server
        keyTransferDeadline = System.currentTimeMillis() + KEY_TRANSFER_TIMEOUT_MS
        dlgKeyTransferToggle?.text = getString(R.string.api_key_transfer_stop)
        dlgKeyTransferPanel?.visibility = View.VISIBLE
        val ip = KeyTransferServer.findBestLocalIpv4()
        if (ip.isNullOrEmpty()) {
            dlgKeyTransferQr?.setImageDrawable(null)
            dlgKeyTransferQr?.visibility = View.GONE
            dlgKeyTransferUrl?.text = getString(R.string.api_key_transfer_no_ip)
        } else {
            val url = KeyTransferProtocol.buildUrl(ip, server.port, token)
            dlgKeyTransferQr?.visibility = View.VISIBLE
            dlgKeyTransferQr?.setImageBitmap(QrCodeBitmap.render(url))
            dlgKeyTransferUrl?.text = url
        }
        mainHandler.removeCallbacks(keyTransferTick)
        mainHandler.post(keyTransferTick)
    }

    /** 키 전송 서버를 즉시 닫고 안내 패널을 숨긴다. [message]가 있으면 토스트로 알린다. */
    private fun stopKeyTransfer(message: String? = null) {
        mainHandler.removeCallbacks(keyTransferTick)
        val server = keyTransferServer
        keyTransferServer = null
        try { server?.stop() } catch (_: Exception) {}
        dlgKeyTransferPanel?.visibility = View.GONE
        dlgKeyTransferQr?.setImageDrawable(null)
        dlgKeyTransferUrl?.text = ""
        dlgKeyTransferStatus?.text = ""
        dlgKeyTransferToggle?.text = getString(R.string.api_key_transfer)
        if (!message.isNullOrEmpty() && settingsDialog != null) toast(message)
    }

    /** 휴대폰에서 받은 키를 검증해 즉시 저장한다. 키 값은 로그·토스트·화면에 출력하지 않는다. */
    private fun onApiKeyReceivedFromPhone(key: String) {
        val sanitized = YouTubeDataApi.sanitizeKey(key)
        if (!YouTubeDataApi.isValidKeyFormat(sanitized)) return
        store.youtubeApiKey = sanitized
        stopKeyTransfer()
        dlgApiKeyInput?.setText("")
        dlgApiKeyVisible = false
        dlgApiKeyToggle?.text = getString(R.string.api_key_show)
        dlgApiKeyInput?.inputType =
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        refreshSettingsDialog()
        toast(getString(R.string.api_key_transfer_received))
    }

    private fun showSettingsDialog() {
        try { settingsDialog?.dismiss() } catch (_: Exception) {}
        val dialog = Dialog(this, R.style.Theme_PickleKaraoke_Dialog)
        dialog.setContentView(R.layout.dialog_settings)
        dlgMicState = dialog.findViewById(R.id.tvDialogMicState)
        dlgEngineInfo = dialog.findViewById(R.id.tvEngineInfo)
        dlgOutputs = dialog.findViewById(R.id.tvOutputsList)
        dlgInputInfo = dialog.findViewById(R.id.tvInputInfo)
        dlgMicTest = dialog.findViewById(R.id.btnDialogMicTest)
        // `설정 · 마이크`의 마이크 볼륨·에코 강도 슬라이더 — 메인 바 슬라이더와 같은 단일 변경 경로를 쓴다.
        dlgSeekMicVol = dialog.findViewById(R.id.seekDlgMicVol)
        dlgTvMicVolVal = dialog.findViewById(R.id.tvDlgMicVolVal)
        dlgSeekEcho = dialog.findViewById(R.id.seekDlgEcho)
        dlgTvEchoVal = dialog.findViewById(R.id.tvDlgEchoVal)
        dlgSeekMicVol?.setOnSeekBarChangeListener(simpleSeek { progress -> onMicVolumeChanged(progress) })
        dlgSeekEcho?.setOnSeekBarChangeListener(simpleSeek { progress -> onEchoStrengthChanged(progress) })
        dialog.findViewById<TextView>(R.id.btnDialogBluetoothSettings).setOnClickListener {
            openBluetoothSettings()
        }
        // 기본 재생 방식 선택(설정 · 마이크 다이얼로그)
        dialog.findViewById<TextView>(R.id.btnDlgModeInApp).setOnClickListener {
            setPlaybackMode(ExternalPlayback.PlaybackMode.IN_APP)
        }
        dialog.findViewById<TextView>(R.id.btnDlgModeYouTubeApp).setOnClickListener {
            setPlaybackMode(ExternalPlayback.PlaybackMode.YOUTUBE_APP)
        }
        dialog.findViewById<TextView>(R.id.btnDlgModeBrowser).setOnClickListener {
            setPlaybackMode(ExternalPlayback.PlaybackMode.BROWSER)
        }
        dlgMicTest?.setOnClickListener { toggleMicTest() }
        dlgApiKeyInput = dialog.findViewById(R.id.etYouTubeApiKey)
        dlgApiKeyTypeface = dlgApiKeyInput?.typeface
        dlgApiKeyVisible = false
        dlgApiKeyToggle = dialog.findViewById(R.id.btnToggleApiKeyVisibility)
        dlgApiKeyToggle?.text = getString(R.string.api_key_show)
        dlgApiKeyStatus = dialog.findViewById(R.id.tvApiKeyStatus)
        dlgBlocklistStatus = dialog.findViewById(R.id.tvBlocklistStatus)
        dlgKeyTransferToggle = dialog.findViewById(R.id.btnKeyTransfer)
        dlgKeyTransferToggle?.text = getString(R.string.api_key_transfer)
        dlgKeyTransferPanel = dialog.findViewById(R.id.panelKeyTransfer)
        dlgKeyTransferPanel?.visibility = View.GONE
        dlgKeyTransferQr = dialog.findViewById(R.id.ivKeyTransferQr)
        dlgKeyTransferUrl = dialog.findViewById(R.id.tvKeyTransferUrl)
        dlgKeyTransferStatus = dialog.findViewById(R.id.tvKeyTransferStatus)
        dialog.findViewById<TextView>(R.id.btnToggleApiKeyVisibility).setOnClickListener { toggleApiKeyVisibility() }
        dialog.findViewById<TextView>(R.id.btnKeyTransfer).setOnClickListener { toggleKeyTransfer() }
        dialog.findViewById<TextView>(R.id.btnCancelKeyTransfer).setOnClickListener {
            stopKeyTransfer(getString(R.string.api_key_transfer_stopped))
        }
        dialog.findViewById<TextView>(R.id.btnSaveApiKey).setOnClickListener { saveApiKeyFromDialog() }
        dialog.findViewById<TextView>(R.id.btnDeleteApiKey).setOnClickListener { deleteApiKeyFromDialog() }
        dialog.findViewById<TextView>(R.id.btnResetBlocklist).setOnClickListener { resetEmbedBlocklist() }
        dialog.findViewById<TextView>(R.id.btnCloseSettings).setOnClickListener { dialog.dismiss() }
        dialog.setOnDismissListener {
            if (settingsDialog === dialog) settingsDialog = null
            // 다이얼로그가 닫히면 폰으로 키 보내기 서버를 즉시 종료한다.
            try { stopKeyTransfer() } catch (_: Exception) {}
            dlgMicState = null
            dlgEngineInfo = null
            dlgOutputs = null
            dlgInputInfo = null
            dlgMicTest = null
            dlgSeekMicVol = null
            dlgTvMicVolVal = null
            dlgSeekEcho = null
            dlgTvEchoVal = null
            dlgApiKeyInput = null
            dlgApiKeyStatus = null
            dlgBlocklistStatus = null
            dlgApiKeyToggle = null
            dlgApiKeyTypeface = null
            dlgApiKeyVisible = false
            dlgKeyTransferToggle = null
            dlgKeyTransferPanel = null
            dlgKeyTransferQr = null
            dlgKeyTransferUrl = null
            dlgKeyTransferStatus = null
        }
        settingsDialog = dialog
        dialog.show()
        dialog.window?.let { w ->
            val dm = resources.displayMetrics
            w.setLayout((dm.widthPixels * 0.5).toInt().coerceIn(dp(380), dp(620)), ViewGroup.LayoutParams.WRAP_CONTENT)
        }
        refreshSettingsDialog()
    }

    private fun refreshSettingsDialog() {
        if (settingsDialog == null) return
        // 마이크 상태 문구·테스트 버튼·볼륨/에코 슬라이더는 단일 소스(syncMicUi)가 함께 맞춘다.
        syncMicUi()
        val bt = try { micEngine.isBluetoothMicConnected() } catch (_: Exception) { false }
        val outputs = try { micEngine.audioOutputs() } catch (_: Exception) { emptyList() }
        dlgOutputs?.text = if (outputs.isEmpty()) "• 출력 장치를 찾지 못했습니다"
        else outputs.joinToString("\n") { "• $it" }
        dlgInputInfo?.text = if (bt) "입력 장치: Bluetooth SCO 마이크 연결됨 — 마이크를 켜면 Bluetooth 마이크로 입력합니다"
        else "입력 장치: Bluetooth 마이크 미연결 — 마이크를 켜면 내장 마이크로 입력합니다"
        dlgEngineInfo?.text =
            "마이크 엔진 모드: Bluetooth SCO (VOICE_COMMUNICATION) · 44.1kHz 모노 · 200ms 에코 딜레이 · AudioTrack 저지연 모드 선호\n" +
                "일반 Bluetooth SCO는 약 0.1~0.3초 지연이 있고, 일부 기기에서는 음질이 낮아질 수 있습니다. 스피커가 없는 블루투스 마이크의 소리는 태블릿 스피커로 출력됩니다. 마이크와 스피커가 가까우면 하울링이 생길 수 있으니 볼륨을 낮추세요."
        val mode = store.playbackMode
        listOf(
            R.id.btnDlgModeInApp to ExternalPlayback.PlaybackMode.IN_APP,
            R.id.btnDlgModeYouTubeApp to ExternalPlayback.PlaybackMode.YOUTUBE_APP,
            R.id.btnDlgModeBrowser to ExternalPlayback.PlaybackMode.BROWSER,
        ).forEach { (id, m) ->
            val chip = settingsDialog?.findViewById<TextView>(id) ?: return@forEach
            val selected = mode == m
            chip.setBackgroundResource(if (selected) R.drawable.bg_pill_green else R.drawable.bg_pill_gray)
            chip.setTextColor(col(if (selected) R.color.green else R.color.text_secondary))
        }
        // YouTube Data API v3 키 상태: 실제 키 값은 화면에 절대 표시하지 않고 설정 여부만 보여 준다.
        dlgApiKeyStatus?.text = YouTubeDataApi.keyStatusText(store.youtubeApiKey)
        dlgApiKeyInput?.hint = getString(
            if (YouTubeDataApi.isConfigured(store.youtubeApiKey)) R.string.api_key_hint_set else R.string.api_key_hint_none
        )
        val blocklist = store.embedBlocklist
        dlgBlocklistStatus?.text =
            "기억된 차단 영상 ${blocklist.videoIds.size}개 · 반복 차단 채널 ${blocklist.repeatedChannelCount()}개"
    }

    /** 설정 다이얼로그의 `키 저장`: 입력한 YouTube Data API v3 키를 기기 SharedPreferences에만 저장한다. */
    private fun saveApiKeyFromDialog() {
        val input = dlgApiKeyInput?.text?.toString()?.trim().orEmpty()
        if (input.isEmpty()) {
            toast("YouTube API 키를 입력하세요")
            return
        }
        store.youtubeApiKey = input
        dlgApiKeyInput?.setText("")
        toast("YouTube API 키를 기기에 저장했습니다. 이제 임베드 허용 영상만 검색합니다.")
        refreshSettingsDialog()
    }

    /** 설정 다이얼로그의 `키 삭제`: 저장된 YouTube Data API v3 키를 지운다. */
    private fun deleteApiKeyFromDialog() {
        if (!YouTubeDataApi.isConfigured(store.youtubeApiKey)) {
            toast("저장된 YouTube API 키가 없습니다")
            return
        }
        store.youtubeApiKey = ""
        dlgApiKeyInput?.setText("")
        toast("YouTube API 키를 삭제했습니다")
        refreshSettingsDialog()
    }

    /** 설정 다이얼로그의 `차단 목록 초기화`: 기억된 임베드 차단 영상·채널을 모두 지운다. */
    private fun resetEmbedBlocklist() {
        val before = store.embedBlocklist
        val count = before.videoIds.size
        store.embedBlocklist = EmbedBlocklist.EMPTY
        toast("임베드 차단 기억을 초기화했습니다 (영상 ${count}개)")
        refreshSettingsDialog()
        applyFilterToCurrentResults()
    }

    /** 사이드바 `재생 방식 · 외부 열기`: 기본 재생 방식 선택 다이얼로그(Google WebView 로그인 제한 안내 포함). */
    private fun showPlaybackModeDialog() {
        try { playbackModeDialog?.dismiss() } catch (_: Exception) {}
        val dialog = Dialog(this, R.style.Theme_PickleKaraoke_Dialog)
        dialog.setContentView(R.layout.dialog_playback_mode)
        dialog.findViewById<View>(R.id.rowModeInApp).setOnClickListener {
            setPlaybackMode(ExternalPlayback.PlaybackMode.IN_APP)
            dialog.dismiss()
        }
        dialog.findViewById<View>(R.id.rowModeYouTubeApp).setOnClickListener {
            setPlaybackMode(ExternalPlayback.PlaybackMode.YOUTUBE_APP)
            dialog.dismiss()
        }
        dialog.findViewById<View>(R.id.rowModeBrowser).setOnClickListener {
            setPlaybackMode(ExternalPlayback.PlaybackMode.BROWSER)
            dialog.dismiss()
        }
        dialog.findViewById<TextView>(R.id.btnDlgQuickYouTubeApp).setOnClickListener {
            dialog.dismiss()
            openCurrentExternally(ExternalPlayback.PlaybackMode.YOUTUBE_APP)
        }
        dialog.findViewById<TextView>(R.id.btnDlgQuickBrowser).setOnClickListener {
            dialog.dismiss()
            openCurrentExternally(ExternalPlayback.PlaybackMode.BROWSER)
        }
        dialog.findViewById<TextView>(R.id.btnClosePlaybackMode).setOnClickListener { dialog.dismiss() }
        dialog.setOnDismissListener {
            if (playbackModeDialog === dialog) playbackModeDialog = null
        }
        playbackModeDialog = dialog
        dialog.show()
        dialog.window?.let { w ->
            val dm = resources.displayMetrics
            w.setLayout((dm.widthPixels * 0.46).toInt().coerceIn(dp(420), dp(620)), ViewGroup.LayoutParams.WRAP_CONTENT)
        }
        refreshPlaybackModeDialog()
    }

    /** 재생 방식 다이얼로그의 선택 표시(현재 기본 모드 강조 + '선택됨')를 갱신한다. */
    private fun refreshPlaybackModeDialog() {
        val dialog = playbackModeDialog ?: return
        val mode = store.playbackMode
        listOf(
            Triple(R.id.rowModeInApp, R.id.tvRowModeInApp, ExternalPlayback.PlaybackMode.IN_APP),
            Triple(R.id.rowModeYouTubeApp, R.id.tvRowModeYouTubeApp, ExternalPlayback.PlaybackMode.YOUTUBE_APP),
            Triple(R.id.rowModeBrowser, R.id.tvRowModeBrowser, ExternalPlayback.PlaybackMode.BROWSER),
        ).forEach { (rowId, titleId, m) ->
            val row = dialog.findViewById<View>(rowId) ?: return@forEach
            val title = dialog.findViewById<TextView>(titleId) ?: return@forEach
            val selected = mode == m
            row.setBackgroundResource(if (selected) R.drawable.bg_pill_green else R.drawable.bg_card_inner)
            title.setTextColor(col(if (selected) R.color.green else R.color.text_primary))
            title.text = m.label + if (selected) getString(R.string.mode_selected_suffix) else ""
        }
    }

    /** 기본 재생 방식을 저장하고 사이드바 버튼·플레이어 배지·재생 버튼·다이얼로그 표시를 갱신한다. */
    private fun setPlaybackMode(mode: ExternalPlayback.PlaybackMode) {
        store.playbackMode = mode
        refreshPlaybackModeUi()
        updatePlaybackModeUi()
        updatePlayPauseButton()
        refreshSettingsDialog()
        refreshPlaybackModeDialog()
        toast(getString(R.string.playback_mode_saved, mode.label))
    }

    private fun openBluetoothSettings() {
        try {
            startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (e: Exception) {
            try {
                startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            } catch (e2: Exception) {
                toast("블루투스 설정 화면을 열 수 없습니다")
            }
        }
    }

    private fun showHowlingDialog() {
        AlertDialog.Builder(this, R.style.Theme_PickleKaraoke_Dialog)
            .setTitle(R.string.howling_title)
            .setMessage(R.string.howling_message)
            .setPositiveButton("확인", null)
            .show()
    }

    // ---------------------------------------------------------------- 전체화면
    /** 몰입형 전체화면(시스템 바 숨김 ↔ 복원) 상태를 적용한다. */
    private fun applyImmersiveBars(on: Boolean) {
        immersive = on
        val controller = WindowInsetsControllerCompat(window, window.decorView)
        if (on) {
            WindowCompat.setDecorFitsSystemWindows(window, false)
            controller.hide(WindowInsetsCompat.Type.systemBars())
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            btnFullscreen.text = if (sidebarCollapsed) "⛶" else "전체화면 끄기"
        } else {
            controller.show(WindowInsetsCompat.Type.systemBars())
            WindowCompat.setDecorFitsSystemWindows(window, true)
            btnFullscreen.text = if (sidebarCollapsed) "⛶" else getString(R.string.btn_fullscreen)
        }
    }

    private fun toggleImmersive() {
        val next = !immersive
        applyImmersiveBars(next)
        if (next) toast("전체화면 모드 — 화면 위쪽을 밀면 시스템 바가 잠깐 나타납니다")
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        // 확장(전체 영상) 중에는 포커스를 되찾을 때마다 시스템 바를 다시 숨겨 화면 전체를 영상에 내준다.
        if (hasFocus && expandedPlayer && immersive) {
            val controller = WindowInsetsControllerCompat(window, window.decorView)
            controller.hide(WindowInsetsCompat.Type.systemBars())
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
    }

    /** 확장(전체 영상) 중 Android 뒤로 가기는 `화면 복원`과 같이 이전 레이아웃으로 돌아간다. */
    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        if (expandedPlayer) {
            setTheaterMode(false)
            return
        }
        @Suppress("DEPRECATION")
        super.onBackPressed()
    }

    // ---------------------------------------------------------------- 업데이트
    private fun checkForUpdates() {
        if (updating) return
        updating = true
        btnUpdate.text = if (sidebarCollapsed) "●" else "●  업데이트 확인 중…"
        Thread {
            try {
                val release = AppUpdater.fetchLatestRelease()
                runOnUiThread {
                    updating = false
                    restoreUpdateButton()
                    if (AppUpdater.isNewer(release.tagName, BuildConfig.VERSION_NAME)) {
                        showUpdateConfirmDialog(release)
                    } else {
                        AlertDialog.Builder(this, R.style.Theme_PickleKaraoke_Dialog)
                            .setTitle("업데이트 확인")
                            .setMessage(
                                "현재 최신 버전입니다.\n" +
                                    "설치된 버전: v${BuildConfig.VERSION_NAME} (build ${BuildConfig.VERSION_CODE})\n" +
                                    "최신 릴리스: ${release.tagName}"
                            )
                            .setPositiveButton("확인", null)
                            .show()
                    }
                }
            } catch (e: AppUpdater.UpdaterException) {
                runOnUiThread {
                    updating = false
                    restoreUpdateButton()
                    showMessageDialog("업데이트 확인 실패", e.userMessage)
                }
            } catch (e: Exception) {
                runOnUiThread {
                    updating = false
                    restoreUpdateButton()
                    showMessageDialog("업데이트 확인 실패", "업데이트 정보를 확인하지 못했습니다: ${e.message ?: e.javaClass.simpleName}")
                }
            }
        }.start()
    }

    private fun restoreUpdateButton() {
        val v = BuildConfig.VERSION_NAME
        btnUpdate.text = if (sidebarCollapsed) "●" else "●  업데이트 확인 (v$v)"
    }

    private fun showUpdateConfirmDialog(release: AppUpdater.ReleaseInfo) {
        val sizeMb = String.format(Locale.US, "%.1f MB", release.asset.size / 1024.0 / 1024.0)
        val sha = release.sha256?.let { "${it.take(16)}…${it.takeLast(8)}" } ?: "릴리스 본문에 해시 없음"
        AlertDialog.Builder(this, R.style.Theme_PickleKaraoke_Dialog)
            .setTitle("새 버전 ${release.tagName}")
            .setMessage(
                "현재 버전: v${BuildConfig.VERSION_NAME}\n" +
                    "릴리스: ${release.title.ifBlank { release.tagName }}\n" +
                    "APK: ${release.asset.name} ($sizeMb)\n" +
                    "SHA-256: $sha\n\n" +
                    "다운로드 후 SHA-256 해시를 검증하고 시스템 설치 화면을 엽니다.\n" +
                    "같은 서명 키로 서명되어 기존 곡 목록·설정을 유지한 채 덮어쓰기 설치됩니다."
            )
            .setPositiveButton("다운로드 및 설치") { _, _ -> startUpdateDownload(release) }
            .setNegativeButton("나중에", null)
            .show()
    }

    private fun startUpdateDownload(release: AppUpdater.ReleaseInfo) {
        updating = true
        btnUpdate.text = if (sidebarCollapsed) "●" else "●  업데이트 다운로드 중…"
        val progressBar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100
            progress = 0
        }
        val container = FrameLayout(this).apply {
            val pad = dp(22)
            setPadding(pad, dp(8), pad, 0)
            addView(progressBar, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        }
        val progressDialog = AlertDialog.Builder(this, R.style.Theme_PickleKaraoke_Dialog)
            .setTitle("업데이트 다운로드")
            .setMessage("${release.asset.name} 내려받는 중…")
            .setView(container)
            .setCancelable(false)
            .show()

        Thread {
            try {
                val file = AppUpdater.downloadApk(this, release) { done, total ->
                    val pct = if (total > 0) ((done * 100) / total).toInt().coerceIn(0, 100) else 0
                    runOnUiThread {
                        progressBar.progress = pct
                        progressDialog.setMessage("${release.asset.name} 내려받는 중… ${pct}% (${done / 1024}KB / ${total / 1024}KB)")
                    }
                }
                val actual = AppUpdater.Sha256.ofFile(file)
                when (val verify = AppUpdater.verify(release.sha256, actual)) {
                    is AppUpdater.VerifyResult.Verified -> runOnUiThread {
                        progressDialog.dismiss()
                        updating = false
                        restoreUpdateButton()
                        when (val result = AppUpdater.installApk(this, file)) {
                            is AppUpdater.InstallResult.InstallerOpened ->
                                toast("SHA-256 검증 통과 — 설치 화면에서 '설치'를 눌러 주세요")
                            is AppUpdater.InstallResult.NeedUnknownSourcesPermission ->
                                showMessageDialog(
                                    "설치 권한 필요",
                                    "'알 수 없는 앱 설치' 화면이 열렸습니다. 피클 노래방을 허용한 뒤 업데이트 확인을 다시 눌러 주세요."
                                )
                            is AppUpdater.InstallResult.Failed ->
                                showMessageDialog("설치 화면 열기 실패", result.reason)
                        }
                    }
                    is AppUpdater.VerifyResult.Mismatch -> runOnUiThread {
                        progressDialog.dismiss()
                        file.delete()
                        updating = false
                        restoreUpdateButton()
                        showMessageDialog("SHA-256 검증 실패", AppUpdater.HASH_MISMATCH_MESSAGE)
                    }
                    is AppUpdater.VerifyResult.MissingHash -> runOnUiThread {
                        progressDialog.dismiss()
                        file.delete()
                        updating = false
                        restoreUpdateButton()
                        showMessageDialog("설치 중단", AppUpdater.MISSING_HASH_MESSAGE)
                    }
                }
            } catch (e: AppUpdater.UpdaterException) {
                runOnUiThread {
                    progressDialog.dismiss()
                    updating = false
                    restoreUpdateButton()
                    showMessageDialog("업데이트 실패", e.userMessage)
                }
            } catch (e: Exception) {
                runOnUiThread {
                    progressDialog.dismiss()
                    updating = false
                    restoreUpdateButton()
                    showMessageDialog("업데이트 실패", "업데이트 중 오류가 발생했습니다: ${e.message ?: e.javaClass.simpleName}")
                }
            }
        }.start()
    }

    private fun showMessageDialog(title: String, message: String) {
        try {
            AlertDialog.Builder(this, R.style.Theme_PickleKaraoke_Dialog)
                .setTitle(title)
                .setMessage(message)
                .setPositiveButton("확인", null)
                .show()
        } catch (_: Exception) {}
    }

    // ---------------------------------------------------------------- 도우미
    private fun col(resId: Int): Int = ContextCompat.getColor(this, resId)

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private fun toast(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }

    private fun escapeJs(value: String): String =
        value.replace("\\", "\\\\").replace("'", "\\'")

    private object PlayerState {
        const val ENDED = 0
        const val PLAYING = 1
        const val PAUSED = 2
        const val BUFFERING = 3
        const val CUED = 5
    }

    private companion object {
        /** 폰으로 키 보내기 일회성 서버 유지 시간(3분). */
        const val KEY_TRANSFER_TIMEOUT_MS = 180_000L

        /** m.youtube.com 웹 플레이어 상태: 현재시간(초),길이(초),일시정지(1/0),종료(1/0) */
        const val JS_WEB_STATE =
            "(function(){var v=document.querySelector('video'); if(!v) return ''; " +
                "return v.currentTime+','+v.duration+','+(v.paused?'1':'0')+','+(v.ended?'1':'0');})()"
    }
}
