package com.cavira.opendata.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun DashboardScreen(
    onNavigate: (Double, Double, String) -> Unit,
    onSpeak: (String) -> Unit
) {
    val configuration = LocalConfiguration.current
    // 依據視窗高度判斷：小於 700dp 自動切換為「上下分割精簡模式」
    val isCompactSplitMode = configuration.screenHeightDp < 700

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        if (isCompactSplitMode) {
            CompactSplitLayout(onNavigate = onNavigate, onSpeak = onSpeak)
        } else {
            FullPortraitLayout(onNavigate = onNavigate, onSpeak = onSpeak)
        }
    }
}

/**
 * 模式一：全螢幕直立儀表板 (P 檔 / 充電 / 出發前瀏覽)
 */
@Composable
private fun FullPortraitLayout(
    onNavigate: (Double, Double, String) -> Unit,
    onSpeak: (String) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. 頂部狀態列
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF1E1E1E), RoundedCornerShape(16.dp))
                .padding(horizontal = 20.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.LocationOn, contentDescription = null, tint = Color(0xFF38BDF8))
                Spacer(Modifier.width(8.dp))
                Text("新竹市北區", fontSize = 22.sp, fontWeight = FontWeight.Bold)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("21°C", fontSize = 22.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.width(16.dp))
                Box(
                    modifier = Modifier
                        .size(14.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF22C55E))
                )
                Spacer(Modifier.width(6.dp))
                Text("AQI 46", fontSize = 20.sp, color = Color(0xFF4ADE80), fontWeight = FontWeight.Bold)
            }
        }

        // 2. 路況警報橫幅 (點擊可 TTS 語音播報)
        val alertText = "國道一號北上湖口路段目前車多壅塞，時速約 45 公里。"
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF7F1D1D), RoundedCornerShape(16.dp))
                .clickable { onSpeak(alertText) }
                .padding(20.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Default.Warning, contentDescription = null, tint = Color(0xFFFCA5A5), modifier = Modifier.size(32.dp))
            Spacer(Modifier.width(12.dp))
            Text(alertText, fontSize = 20.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
            Icon(Icons.Default.VolumeUp, contentDescription = "語音播報", tint = Color.White, modifier = Modifier.size(28.dp))
        }

        // 3. 充電與停車雙欄卡片
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            InfoCard(
                modifier = Modifier.weight(1f).fillMaxHeight(),
                title = "附近快充站",
                highlightValue = "3 / 4",
                highlightSub = "空槍可用",
                accentColor = Color(0xFF38BDF8),
                actionText = "導航至最近站點",
                onClick = { onNavigate(24.8138, 120.9675, "EV 快充站") }
            )
            InfoCard(
                modifier = Modifier.weight(1f).fillMaxHeight(),
                title = "附近停車場",
                highlightValue = "42",
                highlightSub = "剩餘車位",
                accentColor = Color(0xFF4ADE80),
                actionText = "導航至停車場",
                onClick = { onNavigate(24.8080, 120.9710, "公有停車場") }
            )
        }

        // 4. 底部大按鈕導覽列 (最小高度 72dp 防誤觸)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            listOf("總覽", "充電停車", "路況影像", "生活財經").forEachIndexed { idx, label ->
                Button(
                    onClick = { },
                    modifier = Modifier.weight(1f).height(72.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (idx == 0) Color(0xFF0284C7) else Color(0xFF27272A)
                    )
                ) {
                    Text(label, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

/**
 * 模式二：上下分割精簡 3 欄卡片 (行車搭配導航使用)
 */
@Composable
private fun CompactSplitLayout(
    onNavigate: (Double, Double, String) -> Unit,
    onSpeak: (String) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        InfoCard(
            modifier = Modifier.weight(1f).fillMaxHeight(),
            title = "前方路況",
            highlightValue = "湖口壅塞",
            highlightSub = "點擊語音播報",
            accentColor = Color(0xFFF87171),
            actionText = "播報路況",
            onClick = { onSpeak("前方國道一號北上湖口路段壅塞，建議注意車距。") }
        )
        InfoCard(
            modifier = Modifier.weight(1f).fillMaxHeight(),
            title = "最近快充",
            highlightValue = "3 / 4 空槍",
            highlightSub = "距離 1.8 km",
            accentColor = Color(0xFF38BDF8),
            actionText = "一鍵導航",
            onClick = { onNavigate(24.8138, 120.9675, "最近 EV 快充站") }
        )
        InfoCard(
            modifier = Modifier.weight(1f).fillMaxHeight(),
            title = "環境 AQI",
            highlightValue = "21°C",
            highlightSub = "AQI 46 良好",
            accentColor = Color(0xFF4ADE80),
            actionText = "建議外循環",
            onClick = { onSpeak("目前氣溫 21 度，空氣品質良好，AQI 46。") }
        )
    }
}

@Composable
private fun InfoCard(
    modifier: Modifier = Modifier,
    title: String,
    highlightValue: String,
    highlightSub: String,
    accentColor: Color,
    actionText: String,
    onClick: () -> Unit
) {
    Card(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF1E1E1E))
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Text(title, fontSize = 18.sp, color = Color(0xFFA1A1AA), fontWeight = FontWeight.Medium)
            Column {
                Text(highlightValue, fontSize = 30.sp, color = accentColor, fontWeight = FontWeight.ExtraBold)
                Spacer(Modifier.height(4.dp))
                Text(highlightSub, fontSize = 18.sp, color = Color.White)
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(accentColor.copy(alpha = 0.2f), RoundedCornerShape(12.dp))
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(actionText, fontSize = 16.sp, color = accentColor, fontWeight = FontWeight.Bold)
            }
        }
    }
}
