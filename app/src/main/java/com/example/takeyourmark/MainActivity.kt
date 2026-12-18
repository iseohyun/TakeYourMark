package com.example.takeyourmark

import android.content.Context
import android.media.MediaPlayer
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.edit
import com.example.takeyourmark.ui.theme.TakeYourMarkTheme
import kotlinx.coroutines.delay
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.random.Random

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            TakeYourMarkTheme {
                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    StartPracticeScreen(modifier = Modifier.padding(innerPadding))
                }
            }
        }
    }
}

// --- 레코드 데이터 모델 및 저장소 ---
data class StartRecord(
    val id: String = UUID.randomUUID().toString(),
    val timestampFormatted: String, // yyyyMMdd(E) HH:mm:ss
    val splitTimes: List<String>,   // 최대 8개 기록
    var memo: String = ""
)

class RecordRepository(context: Context) {
    private val prefs = context.getSharedPreferences("take_your_mark_db", Context.MODE_PRIVATE)

    fun getAllRecords(): List<StartRecord> {
        val jsonString = prefs.getString("records", "[]") ?: "[]"
        val list = mutableListOf<StartRecord>()
        try {
            val jsonArray = JSONArray(jsonString)
            for (i in 0 until jsonArray.length()) {
                val obj = jsonArray.getJSONObject(i)
                val id = obj.optString("id", UUID.randomUUID().toString())
                val timestamp = obj.optString("timestampFormatted", "")
                val memo = obj.optString("memo", "")
                val splitsJson = obj.optJSONArray("splitTimes")
                val splits = mutableListOf<String>()
                if (splitsJson != null) {
                    for (j in 0 until splitsJson.length()) {
                        splits.add(splitsJson.getString(j))
                    }
                }
                list.add(StartRecord(id, timestamp, splits, memo))
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return list
    }

    fun addRecord(record: StartRecord) {
        val records = getAllRecords().toMutableList()
        records.add(0, record) // 최신 기록이 상단에 위치
        saveAll(records)
    }

    fun updateMemo(id: String, newMemo: String) {
        val records = getAllRecords().toMutableList()
        val index = records.indexOfFirst { it.id == id }
        if (index != -1) {
            records[index] = records[index].copy(memo = newMemo)
            saveAll(records)
        }
    }

    fun deleteRecord(id: String) {
        val records = getAllRecords().toMutableList()
        records.removeAll { it.id == id }
        saveAll(records)
    }

    private fun saveAll(records: List<StartRecord>) {
        val jsonArray = JSONArray()
        for (r in records) {
            val obj = JSONObject()
            obj.put("id", r.id)
            obj.put("timestampFormatted", r.timestampFormatted)
            obj.put("memo", r.memo)
            val splitsArr = JSONArray()
            r.splitTimes.forEach { splitsArr.put(it) }
            obj.put("splitTimes", splitsArr)
            jsonArray.put(obj)
        }
        prefs.edit {
            putString("records", jsonArray.toString())
        }
    }
}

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

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StartPracticeScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val repository = remember { RecordRepository(context) }

    var practiceState by remember { mutableStateOf(PracticeState.READY) }
    var elapsedTimeMillis by remember { mutableLongStateOf(0L) }

    // 자동 설정 상태
    var autoSettings by remember { mutableStateOf(AutoSettings()) }

    // 다이얼로그 상태
    var showRulesDialog by remember { mutableStateOf(false) }
    var showRecordsDialog by remember { mutableStateOf(false) }
    var showSettingsDialog by remember { mutableStateOf(false) }
    var showGuide by remember { mutableStateOf(false) }

    // 활성화된 타이머 인덱스 (-1: 시작 전, 0: #1, 1: #2, 2: #3)
    var activeTimerIndex by remember { mutableIntStateOf(-1) }

    // 3개 타이머 레이블
    val timerLabels = remember {
        mutableStateListOf(
            TimerLabelState(1),
            TimerLabelState(2),
            TimerLabelState(3)
        )
    }

    // MediaPlayer 준비
    val preparePlayer = remember { MediaPlayer.create(context, R.raw.take_your_mark) }
    val signalSounds = remember { SignalSounds() }

    DisposableEffect(Unit) {
        onDispose {
            preparePlayer?.release()
            signalSounds.release()
        }
    }

    // 독립 스톱워치 틱 (모든 가동 중인 타이머들의 시간을 10ms 단위로 실시간 갱신)
    LaunchedEffect(Unit) {
        while (true) {
            delay(10L)
            val now = System.currentTimeMillis()
            timerLabels.forEach { label ->
                if (label.isRunning) {
                    label.currentTimerMillis = now - label.startTimestampMs
                }
            }
        }
    }

    // 자동 반복 중 1초 간격 부드러운 깜빡임 애니메이션
    val infiniteTransition = rememberInfiniteTransition(label = "BlinkAnimation")
    val animatedAlpha by infiniteTransition.animateFloat(
        initialValue = 1.0f,
        targetValue = 0.3f,
        animationSpec = infiniteRepeatable(
            animation = tween(1000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "BlinkAlpha"
    )

    // 함수: 정지 및 DB 저장
    val stopAndSaveLabel = { label: TimerLabelState ->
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

    // 함수: 호루라기 짧게 3번 (옷 벗고 출발대 뒤에 위치)
    val triggerShortWhistles = {
        signalSounds.playShortWhistles()
        practiceState = PracticeState.WHISTLE_SHORT
    }

    // 함수: 호루라기 길게 1번 (출발대에 올라감)
    val triggerLongWhistle = {
        signalSounds.playLongWhistle()
        practiceState = PracticeState.WHISTLE_LONG
    }

    // 함수: [준비] 실행 (순환 하이라이트 지정)
    val triggerPrepare = {
        preparePlayer?.apply {
            if (isPlaying) seekTo(0) else start()
        }

        // 다음 인덱스 순환 (0 -> 1 -> 2 -> 0 ...)
        val nextIndex = if (activeTimerIndex == -1) 0 else (activeTimerIndex + 1) % 3

        // 순환되어 자신의 타이머가 다시 하이라이트 되면 기존 타이머 정지(00:00.00) 후 DB 저장
        val targetLabel = timerLabels[nextIndex]
        if (targetLabel.isRunning) {
            stopAndSaveLabel(targetLabel)
            // 다음 회차를 위한 시간 및 슬롯 초기화
            targetLabel.currentTimerMillis = 0L
            targetLabel.splitTimes.clear()
            targetLabel.startTimestampFormatted = ""
        }

        // 하이라이트 상태 업데이트
        timerLabels.forEachIndexed { idx, label ->
            label.isHighlighted = (idx == nextIndex)
        }
        activeTimerIndex = nextIndex
        practiceState = PracticeState.WAITING
    }

    // 함수: [출발] 실행
    val triggerStart = {
        signalSounds.playHorn((autoSettings.hornDurationSec * 1000).toInt())

        if (activeTimerIndex in 0..2) {
            val targetLabel = timerLabels[activeTimerIndex]
            val sdf = SimpleDateFormat("yyyyMMdd(E) HH:mm:ss", Locale.KOREAN)

            targetLabel.startTimestampMs = System.currentTimeMillis()
            targetLabel.currentTimerMillis = 0L
            targetLabel.splitTimes.clear()
            targetLabel.startTimestampFormatted = sdf.format(Date())
            targetLabel.isRunning = true
        }

        practiceState = PracticeState.RUNNING
    }

    // 구령 후 대기 중 타이머 (WAITING 상태 시간)
    LaunchedEffect(practiceState) {
        if (practiceState == PracticeState.WAITING) {
            val startTime = System.currentTimeMillis()
            while (practiceState == PracticeState.WAITING) {
                delay(10L)
                elapsedTimeMillis = System.currentTimeMillis() - startTime
            }
        }
    }

    // --- 자동 반복 제어 코루틴 ---
    LaunchedEffect(autoSettings.isEnabled, practiceState) {
        if (autoSettings.isEnabled) {
            // 한 회차의 시작: 호루라기 절차를 넣었으면 짧게 3번부터, 아니면 바로 Take your marks
            val beginRound = {
                if (autoSettings.includeWhistles) triggerShortWhistles() else triggerPrepare()
            }
            when (practiceState) {
                PracticeState.READY -> {
                    delay(1500L) // READY 진입 후 1.5초 뒤 자동 시작
                    if (autoSettings.isEnabled && practiceState == PracticeState.READY) {
                        beginRound()
                    }
                }
                PracticeState.WHISTLE_SHORT -> {
                    // 호루라기 소리가 끝난 뒤부터 대기 시간을 잰다
                    delay(SignalSounds.SHORT_WHISTLES_TOTAL_MS + (autoSettings.shortToLongWhistleSec * 1000).toLong())
                    if (autoSettings.isEnabled && practiceState == PracticeState.WHISTLE_SHORT) {
                        triggerLongWhistle()
                    }
                }
                PracticeState.WHISTLE_LONG -> {
                    delay(SignalSounds.LONG_WHISTLE_MS + (autoSettings.longWhistleToMarksSec * 1000).toLong())
                    if (autoSettings.isEnabled && practiceState == PracticeState.WHISTLE_LONG) {
                        triggerPrepare()
                    }
                }
                PracticeState.WAITING -> {
                    val minMs = (autoSettings.minTimeSec * 1000).toLong()
                    val maxMs = (autoSettings.maxTimeSec * 1000).toLong().coerceAtLeast(minMs)

                    val targetDelayMs = if (autoSettings.isRandom && maxMs > minMs) {
                        Random.nextLong(minMs, maxMs)
                    } else {
                        minMs
                    }

                    delay(targetDelayMs)
                    if (autoSettings.isEnabled && practiceState == PracticeState.WAITING) {
                        triggerStart()
                    }
                }
                PracticeState.RUNNING -> {
                    val nextPrepareDelayMs = (autoSettings.nextPrepareIntervalSec * 1000).toLong()
                    delay(nextPrepareDelayMs)
                    if (autoSettings.isEnabled && practiceState == PracticeState.RUNNING) {
                        beginRound()
                    }
                }
            }
        }
    }

    // 3초 경과 상태 체크
    val isWarningColor = practiceState == PracticeState.WAITING && elapsedTimeMillis >= 3000L

    // 메인 컨트롤 카드의 배경색 애니메이션 (3초 경과 시 카드만 붉은색으로 연출)
    val cardBackgroundColor by animateColorAsState(
        targetValue = if (isWarningColor) Color(0xFFFFCDD2) else MaterialTheme.colorScheme.surfaceContainerHigh,
        label = "CardWarningColorAnimation"
    )

    // 📖 경기 안내 페이지 (연습 상태 · 타이머는 이 함수에 남아 있어 그대로 이어진다)
    if (showGuide) {
        GuideScreen(modifier = modifier, onBack = { showGuide = false })
    } else Box(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // 상단 Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Take Your Mark",
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    // 📖 경기 안내 페이지
                    FilledTonalIconButton(
                        onClick = { showGuide = true },
                        modifier = Modifier.size(38.dp)
                    ) {
                        Text(text = "📖", fontSize = 16.sp)
                    }

                    // ⚙️ 설정 아이콘
                    FilledTonalIconButton(
                        onClick = { showSettingsDialog = true },
                        modifier = Modifier.size(38.dp)
                    ) {
                        Text(text = "⚙️", fontSize = 16.sp)
                    }

                    // 📋 레코드 아이콘
                    FilledTonalIconButton(
                        onClick = { showRecordsDialog = true },
                        modifier = Modifier.size(38.dp)
                    ) {
                        Text(text = "📋", fontSize = 16.sp)
                    }

                    // ? 규정 아이콘
                    FilledTonalIconButton(
                        onClick = { showRulesDialog = true },
                        modifier = Modifier.size(38.dp)
                    ) {
                        Text(
                            text = "?",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            // 준비/출발 메인 컨트롤 카드 (3초 경과 시 해당 카드만 붉은 배경 연출)
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = cardBackgroundColor
                )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // 시간 표시 (항상 00:00.00 형식 통일)
                        val mainTimerFormatted = if (practiceState == PracticeState.WAITING) {
                            String.format(
                                Locale.getDefault(),
                                "%02d:%02d.%02d",
                                (elapsedTimeMillis / 1000) / 60,
                                (elapsedTimeMillis / 1000) % 60,
                                (elapsedTimeMillis % 1000) / 10
                            )
                        } else {
                            "00:00.00"
                        }

                        Text(
                            text = mainTimerFormatted,
                            fontSize = 32.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isWarningColor) Color(0xFFD32F2F) else MaterialTheme.colorScheme.primary
                        )

                        // 지금 단계 안내
                        Text(
                            text = when (practiceState) {
                                PracticeState.READY -> "대기"
                                PracticeState.WHISTLE_SHORT -> "옷 벗고 출발대 뒤로"
                                PracticeState.WHISTLE_LONG -> "출발대에 올라가기"
                                PracticeState.WAITING -> "Take your marks"
                                PracticeState.RUNNING -> "출발!"
                            },
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    // 자동 반복 중 다음에 울릴 단계의 버튼만 깜빡인다
                    val nextStep: PracticeState? = if (!autoSettings.isEnabled) null else when (practiceState) {
                        PracticeState.READY, PracticeState.RUNNING ->
                            if (autoSettings.includeWhistles) PracticeState.WHISTLE_SHORT else PracticeState.WAITING
                        PracticeState.WHISTLE_SHORT -> PracticeState.WHISTLE_LONG
                        PracticeState.WHISTLE_LONG -> PracticeState.WAITING
                        PracticeState.WAITING -> PracticeState.RUNNING
                    }
                    // 수동 조작 시 자동 반복 정지 (정지 조건이 '수동 조작 시'일 때)
                    val manual = { action: () -> Unit ->
                        if (autoSettings.isEnabled && autoSettings.stopMode == AutoStopMode.MANUAL_CLICK) {
                            autoSettings = autoSettings.copy(isEnabled = false)
                        }
                        action()
                    }

                    // 단계 버튼: 호루라기 짧게 3번 → 호루라기 길게 1번 → 준비(Take your marks) → 출발(부저)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        StepButton(
                            caption = "호루라기",
                            label = "짧게 ×3",
                            color = Color(0xFF00897B),
                            enabled = practiceState != PracticeState.WAITING,
                            blinkAlpha = if (nextStep == PracticeState.WHISTLE_SHORT) animatedAlpha else 1f,
                            onClick = { manual(triggerShortWhistles) }
                        )
                        StepButton(
                            caption = "호루라기",
                            label = "길게",
                            color = Color(0xFF00695C),
                            enabled = practiceState != PracticeState.WAITING,
                            blinkAlpha = if (nextStep == PracticeState.WHISTLE_LONG) animatedAlpha else 1f,
                            onClick = { manual(triggerLongWhistle) }
                        )
                        StepButton(
                            caption = "구령",
                            label = "준비",
                            color = Color(0xFF0288D1),
                            enabled = practiceState != PracticeState.WAITING,
                            blinkAlpha = if (nextStep == PracticeState.WAITING) animatedAlpha else 1f,
                            onClick = { manual(triggerPrepare) }
                        )
                        StepButton(
                            caption = "부저",
                            label = "출발",
                            color = Color(0xFFD32F2F),
                            enabled = practiceState == PracticeState.WAITING,
                            blinkAlpha = if (nextStep == PracticeState.RUNNING) animatedAlpha else 1f,
                            onClick = { manual(triggerStart) }
                        )
                    }
                }
            }

            // 하단: 순환 동작하는 3개 타이머 레이블
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                timerLabels.forEach { labelState ->
                    TimerLabelCard(
                        labelState = labelState,
                        onRecordClick = {
                            val formattedTime = String.format(
                                Locale.getDefault(),
                                "%02d:%02d.%02d",
                                (labelState.currentTimerMillis / 1000) / 60,
                                (labelState.currentTimerMillis / 1000) % 60,
                                (labelState.currentTimerMillis % 1000) / 10
                            )
                            if (labelState.splitTimes.size < 8) {
                                labelState.splitTimes.add(formattedTime)
                            }
                        },
                        onStopClick = {
                            stopAndSaveLabel(labelState)
                        }
                    )
                }
            }
        }
    }

    // ⚙️ 설정 다이얼로그
    if (showSettingsDialog) {
        SettingsDialog(
            settings = autoSettings,
            onSettingsChanged = { autoSettings = it },
            onDismiss = { showSettingsDialog = false }
        )
    }

    // 📋 레코드 DB 다이얼로그
    if (showRecordsDialog) {
        RecordListDialog(
            repository = repository,
            onDismiss = { showRecordsDialog = false }
        )
    }

    // ? 출발 규정 안내 다이얼로그
    if (showRulesDialog) {
        RulesDialog(onDismiss = { showRulesDialog = false })
    }
}

// --- 개별 타이머 레이블 컴포넌트 ---
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TimerLabelCard(
    labelState: TimerLabelState,
    onRecordClick: () -> Unit,
    onStopClick: () -> Unit
) {
    val formattedTime = String.format(
        Locale.getDefault(),
        "%02d:%02d.%02d",
        (labelState.currentTimerMillis / 1000) / 60,
        (labelState.currentTimerMillis / 1000) % 60,
        (labelState.currentTimerMillis % 1000) / 10
    )

    // 하이라이트 시 테두리 및 배경 강조
    val cardBorderModifier = if (labelState.isHighlighted) {
        Modifier.border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(12.dp))
    } else {
        Modifier
    }

    val containerColor = if (labelState.isHighlighted) {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
    } else {
        MaterialTheme.colorScheme.surface
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .then(cardBorderModifier),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = containerColor),
        elevation = CardDefaults.cardElevation(defaultElevation = if (labelState.isHighlighted) 4.dp else 1.dp)
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "타이머 #${labelState.labelIndex}",
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = if (labelState.isHighlighted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = formattedTime,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (labelState.isRunning) MaterialTheme.colorScheme.primary else Color.Gray
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    // 기록 버튼
                    Button(
                        onClick = onRecordClick,
                        enabled = labelState.isRunning && labelState.splitTimes.size < 8,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.height(34.dp)
                    ) {
                        Text("기록", fontSize = 11.sp)
                    }

                    // 정지 버튼 (정지 아이콘 "⏹")
                    Button(
                        onClick = onStopClick,
                        enabled = labelState.isRunning,
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.height(34.dp)
                    ) {
                        Text("⏹", fontSize = 13.sp)
                    }
                }
            }

            // 기록 출력 슬롯 (FlowRow: 각 칩이 쪼개지지 않고 화면을 벗어나면 다음 줄로 자동 줄바꿈)
            if (labelState.splitTimes.isNotEmpty()) {
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    labelState.splitTimes.forEachIndexed { index, timeStr ->
                        RecordChip(index = index + 1, timeStr = timeStr)
                    }
                }
            }
        }
    }
}

@Composable
private fun RecordChip(index: Int, timeStr: String) {
    Surface(
        color = MaterialTheme.colorScheme.primaryContainer,
        shape = RoundedCornerShape(6.dp)
    ) {
        Text(
            text = "$index: $timeStr",
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}

// --- 출발 절차 단계 버튼 (위: 신호 종류, 아래: 단계 이름) ---
@Composable
private fun RowScope.StepButton(
    caption: String,
    label: String,
    color: Color,
    enabled: Boolean,
    blinkAlpha: Float,
    onClick: () -> Unit
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        colors = ButtonDefaults.buttonColors(containerColor = color),
        shape = RoundedCornerShape(12.dp),
        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp),
        modifier = Modifier
            .weight(1f)
            .alpha(blinkAlpha)
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(caption, fontSize = 10.sp)
            Text(label, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        }
    }
}

// --- ⚙️ 설정 다이얼로그 ---
@Composable
fun SettingsDialog(
    settings: AutoSettings,
    onSettingsChanged: (AutoSettings) -> Unit,
    onDismiss: () -> Unit
) {
    var isEnabled by remember { mutableStateOf(settings.isEnabled) }
    var minTime by remember { mutableFloatStateOf(settings.minTimeSec) }
    var maxTime by remember { mutableFloatStateOf(settings.maxTimeSec) }
    var isRandom by remember { mutableStateOf(settings.isRandom) }
    var nextPrepareInterval by remember { mutableFloatStateOf(settings.nextPrepareIntervalSec) }
    var stopMode by remember { mutableStateOf(settings.stopMode) }
    var includeWhistles by remember { mutableStateOf(settings.includeWhistles) }
    var shortToLong by remember { mutableFloatStateOf(settings.shortToLongWhistleSec) }
    var longToMarks by remember { mutableFloatStateOf(settings.longWhistleToMarksSec) }
    var hornDuration by remember { mutableFloatStateOf(settings.hornDurationSec) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "출발신호 설정 ⚙️",
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // 1. 자동 반복 사용 여부
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("자동 반복 사용", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        Text("구령 후 설정 시간에 출발 자동 신호", fontSize = 11.sp, color = Color.Gray)
                    }
                    Switch(
                        checked = isEnabled,
                        onCheckedChange = { isEnabled = it }
                    )
                }

                HorizontalDivider()

                // 2. 최소/최대 시간 설정
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "준비-출발 간격 시간 설정",
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )

                    Text("최소 시간: ${String.format(Locale.getDefault(), "%.1f초", minTime)}", fontSize = 12.sp)
                    Slider(
                        value = minTime,
                        onValueChange = {
                            minTime = it
                            if (maxTime < minTime) maxTime = minTime
                        },
                        valueRange = 1.0f..5.0f,
                        steps = 7
                    )

                    Text("최대 시간: ${String.format(Locale.getDefault(), "%.1f초", maxTime)}", fontSize = 12.sp)
                    Slider(
                        value = maxTime,
                        onValueChange = {
                            maxTime = it
                            if (minTime > maxTime) minTime = maxTime
                        },
                        valueRange = 1.0f..5.0f,
                        steps = 7
                    )
                }

                HorizontalDivider()

                // 3. 출발 신호 랜덤 여부
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("출발 신호 랜덤 시간", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        Text("최소~최대 시간 사이 무작위 신호", fontSize = 11.sp, color = Color.Gray)
                    }
                    Switch(
                        checked = isRandom,
                        onCheckedChange = { isRandom = it }
                    )
                }

                HorizontalDivider()

                // 4. 다음 준비까지의 시간 설정 (기본값 10초)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "다음 준비까지의 시간 설정",
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                    Text("대기 시간: ${String.format(Locale.getDefault(), "%.1f초", nextPrepareInterval)} (기본 10초)", fontSize = 12.sp)
                    Slider(
                        value = nextPrepareInterval,
                        onValueChange = { nextPrepareInterval = it },
                        valueRange = 1.0f..30.0f,
                        steps = 28
                    )
                }

                HorizontalDivider()

                // 5. 호루라기 절차 (정식 경기 순서)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("호루라기 절차 포함", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        Text("짧게 3번 → 길게 1번 → Take your marks → 부저", fontSize = 11.sp, color = Color.Gray)
                    }
                    Switch(
                        checked = includeWhistles,
                        onCheckedChange = { includeWhistles = it }
                    )
                }
                if (includeWhistles) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("짧게 3번 → 길게 1번: ${String.format(Locale.getDefault(), "%.0f초", shortToLong)} (옷 벗는 시간)", fontSize = 12.sp)
                        Slider(
                            value = shortToLong,
                            onValueChange = { shortToLong = it },
                            valueRange = 2.0f..30.0f,
                            steps = 27
                        )
                        Text("길게 1번 → Take your marks: ${String.format(Locale.getDefault(), "%.0f초", longToMarks)} (출발대에 오르는 시간)", fontSize = 12.sp)
                        Slider(
                            value = longToMarks,
                            onValueChange = { longToMarks = it },
                            valueRange = 1.0f..10.0f,
                            steps = 8
                        )
                    }
                }

                HorizontalDivider()

                // 6. 출발 부저 길이 (자동 · 수동 모두 적용)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("출발 부저 길이", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    Text(
                        "부저 길이: ${String.format(Locale.getDefault(), "%.2f초", hornDuration)} (기본 ${String.format(Locale.getDefault(), "%.1f초", SignalSounds.DEFAULT_HORN_MS / 1000f)})",
                        fontSize = 12.sp
                    )
                    Slider(
                        value = hornDuration,
                        onValueChange = { hornDuration = it },
                        valueRange = 0.1f..1.0f,
                        steps = 17
                    )
                    Text("규정에 부저 길이 기준이 없어 국제 경기에서 들리는 길이로 기본값을 정했습니다.", fontSize = 11.sp, color = Color.Gray)
                }

                HorizontalDivider()

                // 7. 자동 반복 정지 조건
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("자동 반복 정지 조건", fontWeight = FontWeight.Bold, fontSize = 14.sp)

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(
                            selected = stopMode == AutoStopMode.MANUAL_CLICK,
                            onClick = { stopMode = AutoStopMode.MANUAL_CLICK }
                        )
                        Text("수동 조작 시 정지 (디폴트)", fontSize = 13.sp)
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(
                            selected = stopMode == AutoStopMode.EXPLICIT_DISABLE,
                            onClick = { stopMode = AutoStopMode.EXPLICIT_DISABLE }
                        )
                        Text("설정에서 직접 해제할 때까지 계속", fontSize = 13.sp)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSettingsChanged(
                        AutoSettings(
                            isEnabled = isEnabled,
                            minTimeSec = minTime,
                            maxTimeSec = maxTime,
                            isRandom = isRandom,
                            nextPrepareIntervalSec = nextPrepareInterval,
                            stopMode = stopMode,
                            includeWhistles = includeWhistles,
                            shortToLongWhistleSec = shortToLong,
                            longWhistleToMarksSec = longToMarks,
                            hornDurationSec = hornDuration
                        )
                    )
                    onDismiss()
                }
            ) {
                Text("저장")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("취소")
            }
        }
    )
}

// --- 레코드 DB 다이얼로그 ---
@Composable
fun RecordListDialog(
    repository: RecordRepository,
    onDismiss: () -> Unit
) {
    var records by remember { mutableStateOf(repository.getAllRecords()) }
    var editingRecordId by remember { mutableStateOf<String?>(null) }
    var editMemoText by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "레코드 DB (저장된 출발 기록)",
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(360.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (records.isEmpty()) {
                    Text(
                        text = "저장된 레코드가 없습니다.",
                        fontSize = 14.sp,
                        color = MaterialTheme.colorScheme.outline,
                        modifier = Modifier.padding(top = 24.dp)
                    )
                } else {
                    records.forEach { record ->
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = record.timestampFormatted,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp,
                                        color = MaterialTheme.colorScheme.primary
                                    )

                                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        TextButton(
                                            onClick = {
                                                editingRecordId = record.id
                                                editMemoText = record.memo
                                            }
                                        ) {
                                            Text("편집", fontSize = 12.sp)
                                        }

                                        TextButton(
                                            onClick = {
                                                repository.deleteRecord(record.id)
                                                records = repository.getAllRecords()
                                            }
                                        ) {
                                            Text("삭제", fontSize = 12.sp, color = MaterialTheme.colorScheme.error)
                                        }
                                    }
                                }

                                if (editingRecordId == record.id) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        OutlinedTextField(
                                            value = editMemoText,
                                            onValueChange = { editMemoText = it },
                                            label = { Text("메모 입력") },
                                            modifier = Modifier.weight(1f),
                                            singleLine = true
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Button(
                                            onClick = {
                                                repository.updateMemo(record.id, editMemoText)
                                                records = repository.getAllRecords()
                                                editingRecordId = null
                                            }
                                        ) {
                                            Text("저장", fontSize = 12.sp)
                                        }
                                    }
                                } else {
                                    if (record.memo.isNotEmpty()) {
                                        Text(
                                            text = "메모: ${record.memo}",
                                            fontSize = 12.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(4.dp))
                                if (record.splitTimes.isNotEmpty()) {
                                    Text(
                                        text = "기록: ${record.splitTimes.joinToString(", ")}",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                } else {
                                    Text(
                                        text = "기록된 슬롯 없음",
                                        fontSize = 12.sp,
                                        color = Color.Gray
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("닫기")
            }
        }
    )
}

// --- 출발 규정 다이얼로그 ---
@Composable
fun RulesDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "World Aquatics 출발 규정 안내",
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                RuleItem(
                    title = "0. 정식 경기 출발 절차 (호루라기 신호)",
                    subTitle = "World Aquatics Competition Regulations - Swimming, Rule SW 2.1.5",
                    quote = "\"At the start of each event, the Referee shall signal to the swimmers by a series of short whistles inviting them to remove all clothing except for swimwear, followed by a long whistle indicating that they should take their position on the starting platform.\"",
                    description = "① 호루라기 짧게 3번: 수영복만 남기고 옷을 벗은 뒤 출발대 뒤에 섭니다.\n② 호루라기 길게 1번: 출발대에 올라갑니다. (배영 · 혼계영은 바로 물에 들어가고, 두 번째 긴 호루라기에 출발 자세를 잡습니다.)\n③ \"Take your marks\": 출발 자세를 잡고 완전히 정지합니다.\n④ 부저(혼): 도약합니다.\n앱에서는 단계마다 버튼을 누르거나, ⚙️ 설정의 자동 반복으로 전체 순서를 되풀이할 수 있습니다."
                )

                HorizontalDivider()

                RuleItem(
                    title = "1. 차려 명령 및 예비 동작(정지 상태) 규정",
                    subTitle = "World Aquatics Competition Regulations - Part 2, Chapter 3 (Swimming), Rule 4.1 & 4.2",
                    quote = "\"On the starter’s command 'take your marks', they shall immediately take up a starting position with at least one foot at the front of the starting platforms. The position of the hands is not relevant. When all swimmers are stationary, the Starter shall give the starting signal.\" (Rule 4.1)\n\n\"Any swimmer starting before the starting signal has been given, shall be disqualified.\" (Rule 4.2)",
                    description = "출발심판의 \"Take your marks\" 구령이 내려지면 선수는 지체 없이 블록 전면에 최소 한 발을 둔 준비 자세를 취해야 합니다. 규정상 예비 동작은 허용되지 않으며, 모든 영자가 완벽한 정지 상태(stationary)에 도달해야만 출발 신호가 주어집니다. 신호 출력 전 몸을 움직이거나 반동을 주는 행위는 부정출발로 실격 처리됩니다."
                )

                HorizontalDivider()

                RuleItem(
                    title = "2. 비프음 출력 간격 규정",
                    subTitle = "World Aquatics Competition Regulations - Part 2, Chapter 2 (Officials), Rule 2.4.2 & Rule 4.1",
                    quote = "\"The Starter shall have full control of the swimmers from the time the Referee turns the swimmers over to him/her until the race has commenced.\" (Rule 2.4.2)\n\n\"When all swimmers are stationary, the Starter shall give the starting signal.\" (Rule 4.1)",
                    description = "규정에는 구령 후 비프음(신호) 발생까지 몇 초를 기다려야 한다는 고정 시간 조항이 없습니다. 출발 통제권은 전적으로 출발심판에게 있으며, 출발심판이 8~10개 레인의 모든 선수가 흔들림 없이 완전히 멈춘 것을 육안으로 확인한 시점에 수동으로 신호를 작동시킵니다."
                )

                HorizontalDivider()

                RuleItem(
                    title = "3. 출발 신호 취소(Stand up) 규정",
                    subTitle = "World Aquatics Competition Regulations - Part 2, Chapter 2 (Officials), Rule 2.4.3",
                    quote = "\"If the Starter decides that a swimmer does not comply with the command, or for any other reason the start is not fair, the Starter may order the swimmers to stand up and the Referee will restart the race.\" (Rule 2.4.3)",
                    description = "선수가 구령 후에도 정지하지 않거나, 장내 소음 등으로 정상적이고 공정한 출발이 불가능하다고 판단될 경우 출발심판은 비프음을 울리지 않고 \"Stand up\"을 선언하여 선수를 일으켜 세운 뒤 절차를 재진행합니다."
                )

                HorizontalDivider()

                RuleItem(
                    title = "4. 최소 반응속도 및 계측 허용 오차 규정",
                    subTitle = "World Aquatics Competition Regulations - Part 2, Chapter 15 (Automatic Officiating Equipment), Rule 15.3.1 (구 SW 13.3)",
                    quote = "\"When Automatic Equipment is used, the results shall be official only to 1/100 of a second. (...) In relays, a swimmer shall be disqualified if their feet leave the starting platform before the preceding swimmer touches the wall, allowing for a tolerance of -0.03 seconds.\"",
                    description = "공식 계측 장비(스타팅 블록 패드 및 터치패드)는 1/100초 단위로 반응속도와 인계 시간을 판정합니다. 센서의 기계적 오차와 압력 해제 임계치를 감안하여 계측 시스템상 -0.03초(-30ms)까지는 규칙 준수로 간주하며, -0.04초 이하로 측정된 경우에 한해 부정출발(플라잉)로 자동 판정됩니다."
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("확인")
            }
        }
    )
}

@Composable
private fun RuleItem(
    title: String,
    subTitle: String,
    quote: String,
    description: String
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = title,
            fontWeight = FontWeight.Bold,
            fontSize = 15.sp,
            color = MaterialTheme.colorScheme.primary
        )
        Text(
            text = subTitle,
            fontWeight = FontWeight.Medium,
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.secondary
        )
        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant,
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier.padding(vertical = 4.dp)
        ) {
            Text(
                text = quote,
                fontSize = 12.sp,
                fontStyle = FontStyle.Italic,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(10.dp)
            )
        }
        Text(
            text = description,
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurface,
            lineHeight = 18.sp
        )
    }
}