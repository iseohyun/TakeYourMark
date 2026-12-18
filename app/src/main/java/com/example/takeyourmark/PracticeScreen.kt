package com.example.takeyourmark

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.iseohyun.commongui.CardTitle
import com.iseohyun.commongui.GuiCard
import com.iseohyun.commongui.GuiIcon
import com.iseohyun.commongui.GuiIcons
import com.iseohyun.commongui.LocalTokens
import com.iseohyun.commongui.OptionChip
import com.iseohyun.commongui.PageColumn
import com.iseohyun.commongui.Radius
import com.iseohyun.commongui.RowDivider
import com.iseohyun.commongui.SettingRow
import java.util.Locale

/* ---------------- 출발 연습 화면 ---------------- */

@Composable
fun PracticePage(c: PracticeController) {
    val t = LocalTokens.current
    val state = c.practiceState
    // 구령 뒤 3초가 지나면 경고
    val warning = state == PracticeState.WAITING && c.elapsedTimeMillis >= 3000L

    // 자동 반복 중 1초 간격 깜빡임
    val blink by rememberInfiniteTransition(label = "Blink").animateFloat(
        initialValue = 1f, targetValue = 0.3f,
        animationSpec = infiniteRepeatable(tween(1000, easing = LinearEasing), RepeatMode.Reverse),
        label = "BlinkAlpha"
    )
    val edge by animateColorAsState(if (warning) t.alert else t.line, label = "WarnEdge")
    val next = c.nextStep

    PageColumn {
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(Radius.lg))
                .background(t.surface)
                .border(if (warning) 2.dp else 1.dp, edge, RoundedCornerShape(Radius.lg))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (state == PracticeState.WAITING) formatMillis(c.elapsedTimeMillis) else "00:00.00",
                    fontSize = 32.sp, fontWeight = FontWeight.Bold,
                    color = if (warning) t.alert else t.fg,
                    modifier = Modifier.weight(1f)
                )
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        when (state) {
                            PracticeState.READY -> "대기"
                            PracticeState.WHISTLE_SHORT -> "옷 벗고 출발대 뒤로"
                            PracticeState.WHISTLE_LONG -> "출발대에 올라가기"
                            PracticeState.WAITING -> "Take your marks"
                            PracticeState.RUNNING -> "출발!"
                        },
                        fontSize = 13.sp, fontWeight = FontWeight.Bold, color = t.fg
                    )
                    if (c.autoSettings.isEnabled) Text("자동 반복 중", fontSize = 11.sp, color = t.muted)
                }
            }

            // 단계 버튼: 호루라기 짧게 3번 → 호루라기 길게 1번 → 준비(Take your marks) → 출발(부저)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                val notWaiting = state != PracticeState.WAITING
                StepButton("호루라기", "짧게 ×3", notWaiting, if (next == PracticeState.WHISTLE_SHORT) blink else 1f) {
                    c.manual(c::shortWhistles)
                }
                StepButton("호루라기", "길게", notWaiting, if (next == PracticeState.WHISTLE_LONG) blink else 1f) {
                    c.manual(c::longWhistle)
                }
                StepButton("구령", "준비", notWaiting, if (next == PracticeState.WAITING) blink else 1f) {
                    c.manual(c::prepare)
                }
                StepButton("부저", "출발", !notWaiting, if (next == PracticeState.RUNNING) blink else 1f, strong = true) {
                    c.manual(c::start)
                }
            }
        }

        // 순환 동작하는 3개 타이머
        c.timerLabels.forEach { label ->
            TimerLabelCard(label, onRecord = { c.split(label) }, onStop = { c.stopAndSave(label) })
        }
    }
}

/** 단계 버튼(위: 신호 종류, 아래: 단계 이름). 출발은 알림색 테두리 · 글자로 구별한다. */
@Composable
private fun RowScope.StepButton(
    caption: String,
    label: String,
    enabled: Boolean,
    blinkAlpha: Float,
    strong: Boolean = false,
    onClick: () -> Unit
) {
    val t = LocalTokens.current
    val shape = RoundedCornerShape(Radius.lg)
    val ink = if (strong) t.alert else t.fg
    Column(
        Modifier
            .weight(1f)
            .alpha(if (enabled) blinkAlpha else 0.4f)
            .clip(shape)
            .background(if (strong) t.surface else t.sunken)
            .border(if (strong) 2.dp else 1.dp, if (strong) t.alert else t.line, shape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(caption, fontSize = 11.sp, color = if (strong) t.alert else t.muted)
        Text(label, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = ink)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TimerLabelCard(label: TimerLabelState, onRecord: () -> Unit, onStop: () -> Unit) {
    val t = LocalTokens.current
    val shape = RoundedCornerShape(Radius.lg)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (label.isHighlighted) t.active else t.surface)
            .border(if (label.isHighlighted) 2.dp else 1.dp, if (label.isHighlighted) t.fg else t.line, shape)
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("타이머 #${label.labelIndex}", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = t.fg)
            Spacer(Modifier.width(8.dp))
            Text(
                formatMillis(label.currentTimerMillis), fontSize = 18.sp, fontWeight = FontWeight.ExtraBold,
                color = if (label.isRunning) t.fg else t.muted, modifier = Modifier.weight(1f)
            )
            SmallAction("기록", enabled = label.isRunning && label.splitTimes.size < 8, onClick = onRecord)
            Spacer(Modifier.width(6.dp))
            SmallAction("정지", enabled = label.isRunning, icon = true, onClick = onStop)
        }
        if (label.splitTimes.isNotEmpty()) {
            Spacer(Modifier.height(6.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                label.splitTimes.forEachIndexed { i, time ->
                    Text(
                        "${i + 1}: $time", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = t.fg,
                        modifier = Modifier
                            .clip(RoundedCornerShape(Radius.sm))
                            .background(t.sunken)
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
        }
    }
}

/** 작은 단추(알약형). icon이면 정지 아이콘 */
@Composable
private fun SmallAction(text: String, enabled: Boolean, icon: Boolean = false, onClick: () -> Unit) {
    val t = LocalTokens.current
    val shape = RoundedCornerShape(Radius.pill)
    Row(
        Modifier
            .alpha(if (enabled) 1f else 0.4f)
            .clip(shape)
            .background(t.surface)
            .border(1.dp, t.line, shape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon) {
            GuiIcon(GuiIcons.stop, null, size = 14.dp)
            Spacer(Modifier.width(4.dp))
        }
        Text(text, fontSize = 13.sp, color = t.fg)
    }
}

/* ---------------- 출발 연습의 화면별 설정(헤더 톱니) ---------------- */

private fun sec(v: Float, digits: Int = 1) = String.format(Locale.getDefault(), "%.${digits}f초", v)

/** 바꾸면 바로 적용된다(저장 단추 없음) */
@Composable
fun ColumnScope.PracticeSettings(c: PracticeController) {
    val s = c.autoSettings
    val set = { v: AutoSettings -> c.autoSettings = v }

    SwitchRow("자동 반복", "구령 뒤 정한 시간에 출발 신호를 자동으로", s.isEnabled) { set(s.copy(isEnabled = it)) }
    RowDivider()
    SettingRow("준비-출발") {
        SliderLine("최소 ${sec(s.minTimeSec)}", s.minTimeSec, 1f..5f, 7) {
            set(s.copy(minTimeSec = it, maxTimeSec = maxOf(s.maxTimeSec, it)))
        }
        SliderLine("최대 ${sec(s.maxTimeSec)}", s.maxTimeSec, 1f..5f, 7) {
            set(s.copy(maxTimeSec = it, minTimeSec = minOf(s.minTimeSec, it)))
        }
    }
    RowDivider()
    SwitchRow("랜덤 시간", "최소~최대 사이 무작위로 출발 신호", s.isRandom) { set(s.copy(isRandom = it)) }
    RowDivider()
    SettingRow("다음 준비") {
        SliderLine("대기 ${sec(s.nextPrepareIntervalSec)} (기본 10초)", s.nextPrepareIntervalSec, 1f..30f, 28) {
            set(s.copy(nextPrepareIntervalSec = it))
        }
    }
    RowDivider()
    SwitchRow("호루라기", "짧게 3번 → 길게 1번 → Take your marks → 부저", s.includeWhistles) {
        set(s.copy(includeWhistles = it))
    }
    if (s.includeWhistles) {
        SettingRow("") {
            SliderLine("짧게 3번 → 길게 1번 ${sec(s.shortToLongWhistleSec, 0)} (옷 벗는 시간)", s.shortToLongWhistleSec, 2f..30f, 27) {
                set(s.copy(shortToLongWhistleSec = it))
            }
            SliderLine("길게 1번 → Take your marks ${sec(s.longWhistleToMarksSec, 0)} (출발대에 오르는 시간)", s.longWhistleToMarksSec, 1f..10f, 8) {
                set(s.copy(longWhistleToMarksSec = it))
            }
        }
    }
    RowDivider()
    SettingRow("부저 길이") {
        SliderLine(
            "${sec(s.hornDurationSec, 2)} (기본 ${sec(SignalSounds.DEFAULT_HORN_MS / 1000f)})",
            s.hornDurationSec, 0.1f..1.0f, 17
        ) { set(s.copy(hornDurationSec = it)) }
        Text(
            "규정에 부저 길이 기준이 없어 국제 경기에서 들리는 길이로 기본값을 정했습니다.",
            fontSize = 11.sp, color = LocalTokens.current.muted
        )
    }
    RowDivider()
    SettingRow("정지 조건") {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            OptionChip("수동 조작 시", s.stopMode == AutoStopMode.MANUAL_CLICK) { set(s.copy(stopMode = AutoStopMode.MANUAL_CLICK)) }
            OptionChip("직접 끌 때까지", s.stopMode == AutoStopMode.EXPLICIT_DISABLE) { set(s.copy(stopMode = AutoStopMode.EXPLICIT_DISABLE)) }
        }
    }
}

@Composable
private fun SwitchRow(label: String, hint: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    SettingRow(label) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(hint, fontSize = 12.sp, color = LocalTokens.current.muted, modifier = Modifier.weight(1f))
            Spacer(Modifier.width(8.dp))
            Switch(checked = checked, onCheckedChange = onChange)
        }
    }
}

@Composable
private fun SliderLine(text: String, value: Float, range: ClosedFloatingPointRange<Float>, steps: Int, onChange: (Float) -> Unit) {
    Text(text, fontSize = 12.sp, color = LocalTokens.current.fg, modifier = Modifier.padding(top = 4.dp))
    Slider(value = value, onValueChange = onChange, valueRange = range, steps = steps, modifier = Modifier.height(32.dp))
}

/* ---------------- 출발 기록 화면 ---------------- */

@Composable
fun RecordsPage(c: PracticeController) {
    val t = LocalTokens.current
    var records by remember { mutableStateOf(c.repository.getAllRecords()) }
    var editingId by remember { mutableStateOf<String?>(null) }
    var memo by remember { mutableStateOf("") }

    PageColumn {
        Text("타이머를 멈추면 저장된 출발 기록 ${records.size}개", fontSize = 13.sp, color = t.muted)
        if (records.isEmpty()) {
            GuiCard { Text("저장된 기록이 없습니다.", fontSize = 14.sp, color = t.muted) }
        }
        records.forEach { record ->
            GuiCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(record.timestampFormatted, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = t.fg, modifier = Modifier.weight(1f))
                    TextButton(onClick = { editingId = record.id; memo = record.memo }) { Text("편집", fontSize = 12.sp, color = t.fg) }
                    TextButton(onClick = {
                        c.repository.deleteRecord(record.id)
                        records = c.repository.getAllRecords()
                    }) { Text("삭제", fontSize = 12.sp, color = t.alert) }
                }
                if (editingId == record.id) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = memo, onValueChange = { memo = it }, label = { Text("메모") },
                            singleLine = true, modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(6.dp))
                        Button(onClick = {
                            c.repository.updateMemo(record.id, memo)
                            records = c.repository.getAllRecords()
                            editingId = null
                        }) { Text("저장", fontSize = 12.sp) }
                    }
                } else if (record.memo.isNotEmpty()) {
                    Text("메모: ${record.memo}", fontSize = 12.sp, color = t.muted)
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    if (record.splitTimes.isNotEmpty()) "기록: ${record.splitTimes.joinToString(", ")}" else "기록된 랩 없음",
                    fontSize = 13.sp,
                    fontWeight = if (record.splitTimes.isNotEmpty()) FontWeight.Bold else FontWeight.Normal,
                    color = if (record.splitTimes.isNotEmpty()) t.fg else t.muted
                )
            }
        }
    }
}
