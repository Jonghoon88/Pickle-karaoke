package com.pickle.karaoke

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.os.Build
import kotlin.math.max

/**
 * 실시간 블루투스 마이크 + 에코 DSP 엔진.
 *
 * 스피커가 없는 블루투스 마이크(입력) → 태블릿 스피커(출력) 용도.
 * - 입력: `AudioRecord` (VOICE_COMMUNICATION) · 블루투스 SCO 마이크 우선 라우팅
 *   (Android 12+ `setCommunicationDevice`, 이전 버전 `startBluetoothSco`)
 * - 처리: [EchoProcessor] 소프트웨어 순환 버퍼 에코/딜레이 DSP (마이크 볼륨 · 에코 강도)
 * - 출력: `AudioTrack` (USAGE_MEDIA → 내장 스피커 선호, 가능하면 저지연 모드)
 *
 * 한계(정직한 안내): 일반 Bluetooth SCO는 약 0.1~0.3초 지연과 일부 기기의 음질 저하가 있고,
 * 스피커와 마이크가 가까우면 하울링이 생길 수 있다. 권한(RECORD_AUDIO, BLUETOOTH_CONNECT)이
 * 없으면 [start]가 예외 없이 실패 메시지를 돌려준다.
 */
class MicEchoEngine(
    context: Context,
    private val onEngineEvent: (String) -> Unit = {},
) {
    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val lock = Any()

    @Volatile
    var isRunning: Boolean = false
        private set

    /**
     * 마이크 입력 이득(0..[MAX_MIC_GAIN] 배). 슬라이더 0~100%를 제곱 커브([micVolumeToGain])로 매핑해 넣는다.
     * 0%면 정확히 0f(무음)다.
     */
    @Volatile
    var micGain: Float = 0.35f

    /** 에코 섞임(0..1). 슬라이더 0~100%를 [echoStrengthToWet]로 매핑해 넣는다. */
    @Volatile
    var echoWet: Float = 0.41f

    @Volatile
    var sampleRate: Int = 44100
        private set

    @Volatile
    var routedToBluetooth: Boolean = false
        private set

    @Volatile
    var inputName: String = "선택 안 됨"
        private set

    private var record: AudioRecord? = null
    private var track: AudioTrack? = null
    private var thread: Thread? = null

    // ------------------------------------------------------------------
    // 기기 상태 조회 (권한 없이 호출 가능한 AudioManager.getDevices 기반)
    // ------------------------------------------------------------------

    fun findBluetoothInput(): AudioDeviceInfo? {
        return try {
            audioManager.getDevices(AudioManager.GET_DEVICES_INPUTS).firstOrNull { isBluetoothMicType(it.type) }
        } catch (e: Exception) {
            null
        }
    }

    fun isBluetoothMicConnected(): Boolean = findBluetoothInput() != null

    fun audioOutputs(): List<String> {
        val out = try {
            audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
        } catch (e: Exception) {
            return emptyList()
        }
        val names = out.map { describeDeviceType(it.type) }.distinct()
        return names.map { name ->
            val count = out.count { describeDeviceType(it.type) == name }
            if (count > 1) "$name (${count}개)" else name
        }
    }

    private fun isBluetoothMicType(type: Int): Boolean =
        type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
            (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && type == AudioDeviceInfo.TYPE_BLE_HEADSET)

    private fun findSpeakerOutput(): AudioDeviceInfo? {
        return try {
            audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
                .firstOrNull { it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER }
        } catch (e: Exception) {
            null
        }
    }

    // ------------------------------------------------------------------
    // 시작 / 정지
    // ------------------------------------------------------------------

    /**
     * 엔진을 시작한다. 권한이 없거나 기기가 오디오를 열지 못하면 예외 없이
     * `onEngineEvent("error:...")`를 부르고 false를 돌려준다.
     */
    @SuppressLint("MissingPermission")
    fun start(): Boolean {
        synchronized(lock) {
            if (isRunning) return true
            try {
                routedToBluetooth = routeInputToBluetooth()
                val rate = chooseSampleRate()
                val recorder = buildRecorder(rate)
                val player = buildPlayer(rate)

                applyInputPreference(recorder)
                inputName = when {
                    routedToBluetooth -> "블루투스 SCO 마이크"
                    findBluetoothInput() != null -> "블루투스 마이크(SC0)"
                    else -> "내장 마이크"
                }
                findSpeakerOutput()?.let { speaker ->
                    try { player.setPreferredDevice(speaker) } catch (_: Exception) {}
                }

                recorder.startRecording()
                player.play()
                record = recorder
                track = player
                sampleRate = rate
                isRunning = true
                thread = Thread({ captureLoop(recorder, player, rate) }, "MicEchoEngine").also {
                    it.isDaemon = true
                    it.start()
                }
                onEngineEvent("started")
                return true
            } catch (e: SecurityException) {
                releaseInternal()
                unrouteBluetooth()
                onEngineEvent("error:마이크/블루투스 권한이 없어 엔진을 시작할 수 없습니다. 설정에서 권한을 허용해 주세요.")
                return false
            } catch (e: Exception) {
                releaseInternal()
                unrouteBluetooth()
                onEngineEvent("error:마이크 엔진을 시작하지 못했습니다: ${e.message ?: e.javaClass.simpleName}")
                return false
            }
        }
    }

    fun stop() {
        val t: Thread?
        synchronized(lock) {
            if (!isRunning && thread == null && record == null && track == null) return
            isRunning = false
            t = thread
            thread = null
            try { record?.stop() } catch (_: Exception) {}
            try { track?.pause() } catch (_: Exception) {}
        }
        try {
            t?.interrupt()
            t?.join(600)
        } catch (_: Exception) {}
        synchronized(lock) {
            releaseInternal()
            unrouteBluetooth()
        }
        onEngineEvent("stopped")
    }

    private fun chooseSampleRate(): Int {
        for (rate in intArrayOf(44100, 48000)) {
            val inMin = AudioRecord.getMinBufferSize(rate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
            val outMin = AudioTrack.getMinBufferSize(rate, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT)
            if (inMin > 0 && outMin > 0) return rate
        }
        return 44100
    }

    @SuppressLint("MissingPermission")
    private fun buildRecorder(rate: Int): AudioRecord {
        val minBuf = AudioRecord.getMinBufferSize(rate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        val bufBytes = max(minBuf * 2, rate / 10 * 2)
        val format = AudioFormat.Builder()
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .setSampleRate(rate)
            .setChannelMask(AudioFormat.CHANNEL_IN_MONO)
            .build()
        val recorder = AudioRecord.Builder()
            .setAudioSource(MediaRecorder.AudioSource.VOICE_COMMUNICATION)
            .setAudioFormat(format)
            .setBufferSizeInBytes(bufBytes)
            .build()
        if (recorder.state != AudioRecord.STATE_INITIALIZED) {
            try { recorder.release() } catch (_: Exception) {}
            throw IllegalStateException("마이크 장치를 초기화하지 못했습니다(사용 중이거나 마이크가 없음)")
        }
        return recorder
    }

    private fun buildPlayer(rate: Int): AudioTrack {
        val minBuf = AudioTrack.getMinBufferSize(rate, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT)
        val bufBytes = max(minBuf * 2, rate / 10 * 2)
        val format = AudioFormat.Builder()
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .setSampleRate(rate)
            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
            .build()
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
            .build()
        val builder = AudioTrack.Builder()
            .setAudioAttributes(attrs)
            .setAudioFormat(format)
            .setBufferSizeInBytes(bufBytes)
            .setTransferMode(AudioTrack.MODE_STREAM)
        try {
            builder.setPerformanceMode(AudioTrack.PERFORMANCE_MODE_LOW_LATENCY)
        } catch (_: Exception) {}
        val player = try {
            builder.build()
        } catch (e: Exception) {
            // 일부 기기에서 저지연 모드를 지원하지 않으면 기본 모드로 다시 연다
            AudioTrack.Builder()
                .setAudioAttributes(attrs)
                .setAudioFormat(format)
                .setBufferSizeInBytes(bufBytes)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()
        }
        if (player.state != AudioTrack.STATE_INITIALIZED) {
            try { player.release() } catch (_: Exception) {}
            throw IllegalStateException("오디오 출력 장치를 초기화하지 못했습니다")
        }
        return player
    }

    private fun applyInputPreference(recorder: AudioRecord) {
        val bt = findBluetoothInput() ?: return
        try {
            recorder.setPreferredDevice(bt)
        } catch (_: Exception) {
        }
    }

    @SuppressLint("MissingPermission")
    private fun routeInputToBluetooth(): Boolean {
        val btInput = findBluetoothInput() ?: return false
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val comm = audioManager.availableCommunicationDevices
                    .firstOrNull { it.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO }
                if (comm != null) {
                    audioManager.mode = AudioManager.MODE_IN_COMMUNICATION
                    return audioManager.setCommunicationDevice(comm)
                }
                return false
            } else {
                @Suppress("DEPRECATION")
                audioManager.mode = AudioManager.MODE_IN_COMMUNICATION
                @Suppress("DEPRECATION")
                audioManager.startBluetoothSco()
                @Suppress("DEPRECATION")
                audioManager.isBluetoothScoOn = true
                return true
            }
        } catch (e: SecurityException) {
            throw e
        } catch (e: Exception) {
            return false
        }
    }

    @SuppressLint("MissingPermission")
    private fun unrouteBluetooth() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                audioManager.clearCommunicationDevice()
            } else {
                @Suppress("DEPRECATION")
                audioManager.stopBluetoothSco()
                @Suppress("DEPRECATION")
                audioManager.isBluetoothScoOn = false
            }
        } catch (_: Exception) {
        }
        try {
            audioManager.mode = AudioManager.MODE_NORMAL
        } catch (_: Exception) {
        }
        routedToBluetooth = false
    }

    private fun releaseInternal() {
        try { record?.release() } catch (_: Exception) {}
        try { track?.release() } catch (_: Exception) {}
        record = null
        track = null
        isRunning = false
    }

    private fun captureLoop(recorder: AudioRecord, player: AudioTrack, rate: Int) {
        val processor = EchoProcessor(rate, delayMs = ECHO_DELAY_MS)
        val buffer = ShortArray(1024)
        var failure: String? = null
        try {
            while (isRunning) {
                val n = recorder.read(buffer, 0, buffer.size)
                if (n <= 0) {
                    if (n < 0) break
                    continue
                }
                val wet = echoWet.coerceIn(0f, 1f)
                processor.gain = micGain.coerceIn(0f, MAX_MIC_GAIN)
                processor.echoWet = wet
                processor.feedback = feedbackForWet(wet)
                processor.processShorts(buffer, 0, n)
                player.write(buffer, 0, n)
            }
        } catch (e: Exception) {
            if (isRunning) failure = "마이크 처리 중 오류: ${e.message ?: e.javaClass.simpleName}"
        } finally {
            // read 오류·예외로 캡처 루프가 스스로 끝나면 isRunning 이 true 로 남아
            // 화면이 '켜짐'으로 어긋나므로 여기서 실제 상태를 내리고 알린다.
            var endedByItself = false
            synchronized(lock) {
                if (isRunning && thread === Thread.currentThread()) {
                    endedByItself = true
                    isRunning = false
                    thread = null
                    try { record?.release() } catch (_: Exception) {}
                    try { track?.release() } catch (_: Exception) {}
                    record = null
                    track = null
                    try { unrouteBluetooth() } catch (_: Exception) {}
                }
            }
            if (failure != null) onEngineEvent("error:$failure")
            if (endedByItself) onEngineEvent("stopped")
        }
    }

    companion object {
        /** 에코 지연(ms): 노래방 에코 체감 구간 180~220ms의 200ms. */
        const val ECHO_DELAY_MS = 200

        /** 마이크 볼륨 100%에서의 최대 이득(입력 원음 대비 0.9배 — 과증폭·하울링 방지). */
        const val MAX_MIC_GAIN = 0.9f

        /** 에코 강도 100%에서의 wet 비율. */
        const val MAX_ECHO_WET = 0.85f

        /** wet 비율에서 feedback으로 가는 비율과 상한(0.65 — 반복이 또렷하되 폭주 방지). */
        const val ECHO_FEEDBACK_RATIO = 0.70f
        const val MAX_ECHO_FEEDBACK = 0.65f

        /**
         * 슬라이더 0..100% → 마이크 이득(제곱 커브, 0..0.9).
         * 0% = 0f(무음), 50% ≈ 0.225, 100% = 0.9. 낮은 구간을 촘촘하게 미세 조절할 수 있다.
         */
        fun micVolumeToGain(percent: Int): Float {
            val unit = EchoProcessor.percentToUnit(percent)
            return unit * unit * MAX_MIC_GAIN
        }

        /** 슬라이더 0..100% → 에코 wet 0..0.85 (0% = 완전히 dry, 100% = 확실한 노래방 에코). */
        fun echoStrengthToWet(percent: Int): Float =
            EchoProcessor.percentToUnit(percent) * MAX_ECHO_WET

        /** wet 비율 → feedback. 0.65 상한으로 폭주를 막는다. */
        fun feedbackForWet(wet: Float): Float =
            (wet.coerceIn(0f, 1f) * ECHO_FEEDBACK_RATIO).coerceIn(0f, MAX_ECHO_FEEDBACK)

        /** 슬라이더 0..100% → feedback. */
        fun echoStrengthToFeedback(percent: Int): Float = feedbackForWet(echoStrengthToWet(percent))

        fun describeDeviceType(type: Int): String = when (type) {
            AudioDeviceInfo.TYPE_BUILTIN_SPEAKER -> "내장 스피커"
            AudioDeviceInfo.TYPE_BUILTIN_EARPIECE -> "수화부"
            AudioDeviceInfo.TYPE_BLUETOOTH_SCO -> "블루투스 SCO"
            AudioDeviceInfo.TYPE_BLUETOOTH_A2DP -> "블루투스 A2DP"
            AudioDeviceInfo.TYPE_WIRED_HEADSET -> "유선 헤드셋"
            AudioDeviceInfo.TYPE_WIRED_HEADPHONES -> "유선 헤드폰"
            AudioDeviceInfo.TYPE_USB_DEVICE, AudioDeviceInfo.TYPE_USB_HEADSET -> "USB 오디오"
            AudioDeviceInfo.TYPE_HDMI -> "HDMI"
            AudioDeviceInfo.TYPE_TELEPHONY -> "통화 오디오"
            AudioDeviceInfo.TYPE_LINE_ANALOG, AudioDeviceInfo.TYPE_LINE_DIGITAL -> "라인 출력"
            else -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                when (type) {
                    AudioDeviceInfo.TYPE_BLE_HEADSET -> "블루투스 LE 헤드셋"
                    AudioDeviceInfo.TYPE_BLE_SPEAKER -> "블루투스 LE 스피커"
                    AudioDeviceInfo.TYPE_BLE_BROADCAST -> "블루투스 LE 브로드캐스트"
                    else -> "오디오 장치($type)"
                }
            } else {
                "오디오 장치($type)"
            }
        }
    }
}
