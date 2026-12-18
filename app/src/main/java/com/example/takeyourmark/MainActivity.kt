package com.example.takeyourmark

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.iseohyun.commongui.AppInfo
import com.iseohyun.commongui.AppShell
import com.iseohyun.commongui.ChangeEntry
import com.iseohyun.commongui.GuiIcons
import com.iseohyun.commongui.GuiSettings
import com.iseohyun.commongui.GuiTheme
import com.iseohyun.commongui.NavItem

private val appInfo = AppInfo(
    name = "Take Your Mark",
    versionName = BuildConfig.VERSION_NAME,
    buildMark = BuildConfig.BUILD_MARK,
    description = "수영 출발 연습 앱입니다. 정식 경기의 출발 신호(호루라기 짧게 3번 → 길게 1번 → Take your marks → 부저)를 단계마다 울리거나 자동으로 되풀이하고, 출발 뒤 시간을 타이머 세 개로 잽니다.",
    shareText = "Take Your Mark — 수영 출발 신호 연습\nhttps://iseohyun.com/#/promo.html",
    changelog = listOf(
        ChangeEntry(
            "1.2", "2026-12-19", listOf(
                "바꿈" to "폰 앱 아이콘을 홈페이지 홍보 페이지의 대표 아이콘(출발대 위 선수)으로"
            )
        ),
        ChangeEntry(
            "1.1", "2026-12-19", listOf(
                "바꿈" to "WebApp Common GUI 화면 틀: 헤더 · 왼쪽 서랍(출발 연습 · 출발 기록 · 경기 안내 · 출발 규정) · 문서 정보",
                "바꿈" to "출발신호 설정 창을 헤더 톱니의 「이 화면 설정」으로 옮김. 바꾸면 바로 적용",
                "추가" to "테마 11가지와 글자 크기(전체 설정)"
            )
        ),
        ChangeEntry(
            "1.0", "2026-12-18", listOf(
                "추가" to "호루라기 짧게 3번 · 길게 1번 단계와 자동 반복",
                "추가" to "부저 길이 설정(기본 0.5초)",
                "추가" to "경기 안내 화면",
                "바꿈" to "앱 이름을 com.iseohyun.takeyourmark로 바꾸고 앱 허브로 배포"
            )
        )
    ),
    sources = listOf("규정" to "World Aquatics Competition Regulations SW 2.1.5")
)

private val pages = listOf(
    NavItem("practice", "출발 연습", GuiIcons.timer),
    NavItem("records", "출발 기록", GuiIcons.clipboardList),
    NavItem("guide", "경기 안내", GuiIcons.bookOpen),
    NavItem("rules", "출발 규정", GuiIcons.scale)
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val settings = GuiSettings(this, "takeyourmark_settings_v1")
        setContent {
            GuiTheme(settings) { TakeYourMarkApp() }
        }
    }
}

@Composable
private fun TakeYourMarkApp() {
    val context = LocalContext.current
    // 연습 상태는 화면을 옮겨도 이어지도록 화면 틀 바깥에 둔다
    val practice = remember { PracticeController(context) }
    PracticeEffects(practice)

    val practiceSettings: @Composable ColumnScope.() -> Unit = { PracticeSettings(practice) }
    AppShell(
        info = appInfo,
        pages = pages,
        screenSettings = { id -> if (id == "practice") practiceSettings else null }
    ) { id ->
        when (id) {
            "records" -> RecordsPage(practice)
            "guide" -> GuidePage()
            "rules" -> RulesPage()
            else -> PracticePage(practice)
        }
    }
}
