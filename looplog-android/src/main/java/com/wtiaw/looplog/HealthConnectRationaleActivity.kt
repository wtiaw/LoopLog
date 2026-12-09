package com.wtiaw.looplog

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.wtiaw.looplog.designsystem.LoopLogCard
import com.wtiaw.looplog.designsystem.LoopLogPillButton
import com.wtiaw.looplog.designsystem.LoopLogTheme

/**
 * Displays LoopLog's local-only privacy rationale when Android Health Connect
 * opens the app's permission rationale or permission usage link.
 */
class HealthConnectRationaleActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            LoopLogTheme {
                val colors = LoopLogTheme.colors
                val typography = LoopLogTheme.typography
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(colors.canvas)
                        .safeDrawingPadding()
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Text(
                        text = "LoopLog 隐私与数据说明",
                        style = typography.titleSm,
                        color = colors.textPrimary,
                    )
                    LoopLogCard(modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = "LoopLog 仅申请读取您的体重、体脂率与身高数据，用于在本地绘制身体指标趋势图与轨迹汇总。",
                                style = typography.body,
                                color = colors.textPrimary,
                            )
                            Text(
                                text = "所有健康与体测数据仅保存在您本机数据库中，不会上传至任何第三方服务器。",
                                style = typography.body,
                                color = colors.textSecondary,
                            )
                        }
                    }
                    LoopLogPillButton(
                        text = "我知道了",
                        onClick = { finish() },
                        accentColor = colors.habit,
                    )
                }
            }
        }
    }
}
