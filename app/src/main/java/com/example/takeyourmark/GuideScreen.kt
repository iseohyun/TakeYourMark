package com.example.takeyourmark

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.iseohyun.commongui.CardTitle
import com.iseohyun.commongui.GuiCard
import com.iseohyun.commongui.LocalTokens
import com.iseohyun.commongui.PageColumn

/** 안내 페이지의 한 묶음. 설명을 더하려면 [guideSections]에 항목을 추가한다. */
data class GuideSection(
    val title: String,
    val lines: List<GuideLine>
)

/** step이 있으면 왼쪽에 신호 이름을 두고 오른쪽에 할 일을 쓴다. 없으면 글머리표 한 줄. */
data class GuideLine(
    val text: String,
    val step: String? = null
)

val guideSections = listOf(
    GuideSection(
        title = "정식 경기 출발 순서",
        lines = listOf(
            GuideLine("옷을 벗고 출발대 뒤에 섭니다. 경기 전에 수경과 팔을 물에 살짝 적셔도 됩니다.", step = "호루라기 짧게 3번"),
            GuideLine("출발대에 올라갑니다.", step = "호루라기 길게 1번"),
            GuideLine("출발 자세를 잡고 완전히 멈춥니다.", step = "Take your marks"),
            GuideLine("도약합니다. 부저는 생각보다 짧습니다.", step = "부저(혼)")
        )
    ),
    GuideSection(
        title = "주의사항",
        lines = listOf(
            GuideLine("부저를 예측하고 출발하면 실수(부정출발)하기 쉽습니다. 소리를 듣고 뛰세요."),
            GuideLine("출발대가 자신 없으면 출발대 옆 지면에서 뛰어도 됩니다.")
        )
    ),
    GuideSection(
        title = "학생부 경기",
        lines = listOf(
            GuideLine("물속 출발도 인정합니다. 한 손으로 출발대를 잡고 앞으로 나아갈 자세를 잡으면 됩니다.")
        )
    )
)

/** 경기 안내 화면 */
@Composable
fun GuidePage() {
    PageColumn {
        guideSections.forEach { section -> GuideSectionCard(section) }
    }
}

@Composable
private fun GuideSectionCard(section: GuideSection) {
    val t = LocalTokens.current
    GuiCard {
        CardTitle(section.title)
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            section.lines.forEach { line ->
                if (line.step != null) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(text = line.step, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = t.muted)
                        Text(text = line.text, fontSize = 14.sp, lineHeight = 20.sp, color = t.fg)
                    }
                } else {
                    Row {
                        Text("•  ", fontSize = 14.sp, color = t.muted)
                        Text(text = line.text, fontSize = 14.sp, lineHeight = 20.sp, color = t.fg)
                    }
                }
            }
        }
    }
}
