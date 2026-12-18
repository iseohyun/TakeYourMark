package com.example.takeyourmark

import android.content.Context
import android.media.MediaPlayer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.random.Random

// --- 자동 반복 설정 데이터 ---
enum class AutoStopMode {
    MANUAL_CLICK,    // 수동 조작 시 자동 정지 (디폴트)
    EXPLICIT_DISABLE // 세팅에서 직접 해제할 때까지 계속
}

data class AutoSettings(
    val isEnabled: Boolean = false,
    val minTimeSec: Float = 2.0f,
    val maxTimeSec: Float = 3.0f,
    val isRandom: Boolean = true,
    val nextPrepareIntervalSec: Float = 10.0f, // 다음 준비까지의 시간 (기본 10초)
    val stopMode: AutoStopMode = AutoStopMode.MANUAL_CLICK,
    // 자동 반복에 호루라기 절차(짧게 3번 → 길게 1번)를 넣을지
    val includeWhistles: Boolean = true,
    val shortToLongWhistleSec: Float = 5.0f,  // 짧게 3번 뒤 길게 1번까지 (옷 벗는 시간)
    val longWhistleToMarksSec: Float = 3.0f,  // 길게 1번 뒤 Take your marks까지 (출발대에 오르는 시간)
    // 출발 부저 길이 (모든 출발에 적용)
    val hornDurationSec: Float = SignalSounds.DEFAULT_HORN_MS / 1000f
)

// --- 연습 상태 ---
enum class PracticeState {
    READY,          // 준비 전 또는 대기 상태
    WHISTLE_SHORT,  // 호루라기 짧게 3번 뒤: 옷 벗고 출발대 뒤에 섬
    WHISTLE_LONG,   // 호루라기 길게 1번 뒤: 출발대에 올라감
    WAITING,        // Take your marks 구령 후 출발 대기 중
    RUNNING         // 출발 부저 뒤
}

// --- 독립 타이머 레이블 데이터 상태 ---
class TimerLabelState(val labelIndex: Int) {
    var isHighlighted by mutableStateOf(false)
    var isRunning by mutableStateOf(false)
    var startTimestampMs by mutableLongStateOf(0L)
    var currentTimerMillis by mutableLongStateOf(0L)
    val splitTimes = mutableStateListOf<String>()
    var startTimestampFormatted by mutableStateOf("")
}

/** 00:00.00 */
fun formatMillis(ms: Long): String = String.format(
    Locale.getDefault(), "%02d:%02d.%02d", (ms / 1000) / 60, (ms / 1000) % 60, (ms % 1000) / 10
)

/**
 * 출발 연습의 상태와 동작. 화면(서랍의 다른 화면으로 옮겨도)과 상관없이 이어지도록 액티비티 수준에서 하나를 둔다.
 * 시간 흐름 · 자동 반복은 [PracticeEffects]가 돌린다.
 */
class PracticeController(context: Context) {
    val repository = RecordRepository(context)

    var practiceState by mutableStateOf(PracticeState.READY)
    var elapsedTimeMillis by mutableLongStateOf(0L)
    var autoSettings by mutableStateOf(AutoSettings())

    // 활성화된 타이머 인덱스 (-1: 시작 전, 0: #1, 1: #2, 2: #3)
    var activeTimerIndex by mutableIntStateOf(-1)
    val timerLabels = listOf(TimerLabelState(1), TimerLabelState(2), TimerLabelState(3))

    private val preparePlayer: MediaPlayer? = MediaPlayer.create(context, R.raw.take_your_mark)
    private val signalSounds = SignalSounds()

    fun release() {
        preparePlayer?.release()
        signalSounds.release()
    }

    /** 정지 및 DB 저장 */
    fun stopAndSave(label: TimerLabelState) {
        if (label.isRunning) {
            label.isRunning = false
            val record = StartRecord(
                timestampFormatted = label.startTimestampFormatted.ifEmpty {
                    SimpleDateFormat("yyyyMMdd(E) HH:mm:ss", Locale.KOREAN).format(Date())
                },
                splitTimes = label.splitTimes.toList(),
                memo = "타이머 #${label.labelIndex} 기록"
            )
            repository.addRecord(record)
        }
    }

    /** 랩 기록(최대 8개) */
    fun split(label: TimerLabelState) {
        if (label.splitTimes.size < 8) label.splitTimes.add(formatMillis(label.currentTimerMillis))
    }

    /** 호루라기 짧게 3번 (옷 벗고 출발대 뒤에 위치) */
    fun shortWhistles() {
        signalSounds.playShortWhistles()
        practiceState = PracticeState.WHISTLE_SHORT
    }

    /** 호루라기 길게 1번 (출발대에 올라감) */
    fun longWhistle() {
        signalSounds.playLongWhistle()
        practiceState = PracticeState.WHISTLE_LONG
    }

    /** Take your marks: 다음 타이머를 순환 하이라이트 */
    fun prepare() {
        preparePlayer?.apply { if (isPlaying) seekTo(0) else start() }

        // 다음 인덱스 순환 (0 -> 1 -> 2 -> 0 ...)
        val nextIndex = if (activeTimerIndex == -1) 0 else (activeTimerIndex + 1) % 3

        // 순환되어 자신의 타이머가 다시 하이라이트 되면 기존 타이머 정지 후 DB 저장, 다음 회차를 위해 비움
        val target = timerLabels[nextIndex]
        if (target.isRunning) {
            stopAndSave(target)
            target.currentTimerMillis = 0L
            target.splitTimes.clear()
            target.startTimestampFormatted = ""
        }
        timerLabels.forEachIndexed { idx, label -> label.isHighlighted = (idx == nextIndex) }
        activeTimerIndex = nextIndex
        practiceState = PracticeState.WAITING
    }

    /** 출발 부저 */
    fun start() {
        signalSounds.playHorn((autoSettings.hornDurationSec * 1000).toInt())
        if (activeTimerIndex in 0..2) {
            val target = timerLabels[activeTimerIndex]
            target.startTimestampMs = System.currentTimeMillis()
            target.currentTimerMillis = 0L
            target.splitTimes.clear()
            target.startTimestampFormatted = SimpleDateFormat("yyyyMMdd(E) HH:mm:ss", Locale.KOREAN).format(Date())
            target.isRunning = true
        }
        practiceState = PracticeState.RUNNING
    }

    /** 수동 조작: 정지 조건이 '수동 조작 시'면 자동 반복을 멈추고 실행 */
    fun manual(action: () -> Unit) {
        if (autoSettings.isEnabled && autoSettings.stopMode == AutoStopMode.MANUAL_CLICK) {
            autoSettings = autoSettings.copy(isEnabled = false)
        }
        action()
    }

    /** 한 회차의 시작: 호루라기 절차를 넣었으면 짧게 3번부터, 아니면 바로 Take your marks */
    fun beginRound() {
        if (autoSettings.includeWhistles) shortWhistles() else prepare()
    }

    /** 자동 반복 중 다음에 울릴 단계(그 버튼만 깜빡인다) */
    val nextStep: PracticeState?
        get() = if (!autoSettings.isEnabled) null else when (practiceState) {
            PracticeState.READY, PracticeState.RUNNING ->
                if (autoSettings.includeWhistles) PracticeState.WHISTLE_SHORT else PracticeState.WAITING
            PracticeState.WHISTLE_SHORT -> PracticeState.WHISTLE_LONG
            PracticeState.WHISTLE_LONG -> PracticeState.WAITING
            PracticeState.WAITING -> PracticeState.RUNNING
        }
}

/** 시간 흐름과 자동 반복. 어느 화면을 보든 돌도록 화면 틀 바깥에서 부른다. */
@Composable
fun PracticeEffects(c: PracticeController) {
    DisposableEffect(c) { onDispose { c.release() } }

    // 독립 스톱워치 틱 (가동 중인 타이머를 10ms 단위로 갱신)
    LaunchedEffect(c) {
        while (true) {
            delay(10L)
            val now = System.currentTimeMillis()
            c.timerLabels.forEach { if (it.isRunning) it.currentTimerMillis = now - it.startTimestampMs }
        }
    }

    // 구령 후 대기 시간
    LaunchedEffect(c.practiceState) {
        if (c.practiceState == PracticeState.WAITING) {
            val startTime = System.currentTimeMillis()
            while (c.practiceState == PracticeState.WAITING) {
                delay(10L)
                c.elapsedTimeMillis = System.currentTimeMillis() - startTime
            }
        }
    }

    // 자동 반복
    val s = c.autoSettings
    LaunchedEffect(s.isEnabled, c.practiceState) {
        if (!c.autoSettings.isEnabled) return@LaunchedEffect
        val state = c.practiceState
        val still = { c.autoSettings.isEnabled && c.practiceState == state }
        when (state) {
            PracticeState.READY -> {
                delay(1500L) // READY 진입 후 1.5초 뒤 자동 시작
                if (still()) c.beginRound()
            }
            PracticeState.WHISTLE_SHORT -> {
                // 호루라기 소리가 끝난 뒤부터 대기 시간을 잰다
                delay(SignalSounds.SHORT_WHISTLES_TOTAL_MS + (c.autoSettings.shortToLongWhistleSec * 1000).toLong())
                if (still()) c.longWhistle()
            }
            PracticeState.WHISTLE_LONG -> {
                delay(SignalSounds.LONG_WHISTLE_MS + (c.autoSettings.longWhistleToMarksSec * 1000).toLong())
                if (still()) c.prepare()
            }
            PracticeState.WAITING -> {
                val minMs = (c.autoSettings.minTimeSec * 1000).toLong()
                val maxMs = (c.autoSettings.maxTimeSec * 1000).toLong().coerceAtLeast(minMs)
                delay(if (c.autoSettings.isRandom && maxMs > minMs) Random.nextLong(minMs, maxMs) else minMs)
                if (still()) c.start()
            }
            PracticeState.RUNNING -> {
                delay((c.autoSettings.nextPrepareIntervalSec * 1000).toLong())
                if (still()) c.beginRound()
            }
        }
    }
}
