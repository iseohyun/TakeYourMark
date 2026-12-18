package com.example.takeyourmark

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.iseohyun.commongui.GuiCard
import com.iseohyun.commongui.LocalTokens
import com.iseohyun.commongui.PageColumn
import com.iseohyun.commongui.Radius

/** 규정 화면: World Aquatics 출발 규정 안내 */
@Composable
fun RulesPage() {
    PageColumn {
        Text(
            "World Aquatics 출발 규정 안내",
            color = LocalTokens.current.muted, fontSize = 13.sp
        )
        GuiCard {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    RuleItem(
                        title = "0. 정식 경기 출발 절차 (호루라기 신호)",
                        subTitle = "World Aquatics Competition Regulations - Swimming, Rule SW 2.1.5",
                        quote = "\"At the start of each event, the Referee shall signal to the swimmers by a series of short whistles inviting them to remove all clothing except for swimwear, followed by a long whistle indicating that they should take their position on the starting platform.\"",
                        description = "① 호루라기 짧게 3번: 수영복만 남기고 옷을 벗은 뒤 출발대 뒤에 섭니다.\n② 호루라기 길게 1번: 출발대에 올라갑니다. (배영 · 혼계영은 바로 물에 들어가고, 두 번째 긴 호루라기에 출발 자세를 잡습니다.)\n③ \"Take your marks\": 출발 자세를 잡고 완전히 정지합니다.\n④ 부저(혼): 도약합니다.\n앱에서는 단계마다 버튼을 누르거나, ⚙️ 설정의 자동 반복으로 전체 순서를 되풀이할 수 있습니다."
                    )

                    HorizontalDivider(color = LocalTokens.current.line)

                    RuleItem(
                        title = "1. 차려 명령 및 예비 동작(정지 상태) 규정",
                        subTitle = "World Aquatics Competition Regulations - Part 2, Chapter 3 (Swimming), Rule 4.1 & 4.2",
                        quote = "\"On the starter’s command 'take your marks', they shall immediately take up a starting position with at least one foot at the front of the starting platforms. The position of the hands is not relevant. When all swimmers are stationary, the Starter shall give the starting signal.\" (Rule 4.1)\n\n\"Any swimmer starting before the starting signal has been given, shall be disqualified.\" (Rule 4.2)",
                        description = "출발심판의 \"Take your marks\" 구령이 내려지면 선수는 지체 없이 블록 전면에 최소 한 발을 둔 준비 자세를 취해야 합니다. 규정상 예비 동작은 허용되지 않으며, 모든 영자가 완벽한 정지 상태(stationary)에 도달해야만 출발 신호가 주어집니다. 신호 출력 전 몸을 움직이거나 반동을 주는 행위는 부정출발로 실격 처리됩니다."
                    )

                    HorizontalDivider(color = LocalTokens.current.line)

                    RuleItem(
                        title = "2. 비프음 출력 간격 규정",
                        subTitle = "World Aquatics Competition Regulations - Part 2, Chapter 2 (Officials), Rule 2.4.2 & Rule 4.1",
                        quote = "\"The Starter shall have full control of the swimmers from the time the Referee turns the swimmers over to him/her until the race has commenced.\" (Rule 2.4.2)\n\n\"When all swimmers are stationary, the Starter shall give the starting signal.\" (Rule 4.1)",
                        description = "규정에는 구령 후 비프음(신호) 발생까지 몇 초를 기다려야 한다는 고정 시간 조항이 없습니다. 출발 통제권은 전적으로 출발심판에게 있으며, 출발심판이 8~10개 레인의 모든 선수가 흔들림 없이 완전히 멈춘 것을 육안으로 확인한 시점에 수동으로 신호를 작동시킵니다."
                    )

                    HorizontalDivider(color = LocalTokens.current.line)

                    RuleItem(
                        title = "3. 출발 신호 취소(Stand up) 규정",
                        subTitle = "World Aquatics Competition Regulations - Part 2, Chapter 2 (Officials), Rule 2.4.3",
                        quote = "\"If the Starter decides that a swimmer does not comply with the command, or for any other reason the start is not fair, the Starter may order the swimmers to stand up and the Referee will restart the race.\" (Rule 2.4.3)",
                        description = "선수가 구령 후에도 정지하지 않거나, 장내 소음 등으로 정상적이고 공정한 출발이 불가능하다고 판단될 경우 출발심판은 비프음을 울리지 않고 \"Stand up\"을 선언하여 선수를 일으켜 세운 뒤 절차를 재진행합니다."
                    )

                    HorizontalDivider(color = LocalTokens.current.line)

                    RuleItem(
                        title = "4. 최소 반응속도 및 계측 허용 오차 규정",
                        subTitle = "World Aquatics Competition Regulations - Part 2, Chapter 15 (Automatic Officiating Equipment), Rule 15.3.1 (구 SW 13.3)",
                        quote = "\"When Automatic Equipment is used, the results shall be official only to 1/100 of a second. (...) In relays, a swimmer shall be disqualified if their feet leave the starting platform before the preceding swimmer touches the wall, allowing for a tolerance of -0.03 seconds.\"",
                        description = "공식 계측 장비(스타팅 블록 패드 및 터치패드)는 1/100초 단위로 반응속도와 인계 시간을 판정합니다. 센서의 기계적 오차와 압력 해제 임계치를 감안하여 계측 시스템상 -0.03초(-30ms)까지는 규칙 준수로 간주하며, -0.04초 이하로 측정된 경우에 한해 부정출발(플라잉)로 자동 판정됩니다."
                    )
            }
        }
    }
}

@Composable
private fun RuleItem(
    title: String,
    subTitle: String,
    quote: String,
    description: String
) {
    val t = LocalTokens.current
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(text = title, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = t.fg)
        Text(text = subTitle, fontWeight = FontWeight.Medium, fontSize = 12.sp, color = t.muted)
        Surface(color = t.sunken, shape = RoundedCornerShape(Radius.md), modifier = Modifier.padding(vertical = 4.dp)) {
            Text(
                text = quote, fontSize = 12.sp, fontStyle = FontStyle.Italic, color = t.muted,
                modifier = Modifier.padding(10.dp)
            )
        }
        Text(text = description, fontSize = 13.sp, color = t.fg, lineHeight = 18.sp)
    }
}
