package com.cavira.opendata.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cavira.opendata.NavApp
import com.cavira.opendata.data.OpenDataRepository
import com.cavira.opendata.model.*
import kotlinx.coroutines.launch

enum class DashboardTab(val label: String, val icon: ImageVector) {
    OVERVIEW("總覽", Icons.Default.Dashboard),
    EV_PARKING("能源充電", Icons.Default.EvStation),
    TRAFFIC("即時路況", Icons.Default.Traffic),
    RADIO("網路廣播", Icons.Default.Radio),
    CCTV("影像牆", Icons.Default.Videocam),
    LIFE_FINANCE("生活財經", Icons.Default.ShowChart)
}

@Composable
fun DashboardScreen(
    currentStation: RadioStation?,
    isRadioPlaying: Boolean,
    isRadioBuffering: Boolean,
    radioError: String?,
    selectedNavApp: NavApp,
    onSelectNavApp: (NavApp) -> Unit,
    onPlayStation: (RadioStation) -> Unit,
    onToggleRadio: () -> Unit,
    onStopRadio: () -> Unit,
    onNavigate: (Double, Double, String) -> Unit,
    onSpeak: (String) -> Unit
) {
    val repository = remember { OpenDataRepository() }
    val scope = rememberCoroutineScope()
    var state by remember { mutableStateOf<DashboardState?>(null) }
    var activeTab by remember { mutableStateOf(DashboardTab.OVERVIEW) }
    var drivingSafeMode by remember { mutableStateOf(false) }
    var showNavPicker by remember { mutableStateOf(false) }

    var customStations by remember { mutableStateOf<List<RadioStation>>(emptyList()) }
    var playlistUrl by remember { mutableStateOf("") }
    var isSyncingPlaylist by remember { mutableStateOf(false) }
    var playlistMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        state = repository.loadDashboardData()
    }

    if (showNavPicker) {
        AlertDialog(
            onDismissRequest = { showNavPicker = false },
            containerColor = Color(0xFF161B22),
            title = { Text("選擇預設導航軟體", color = Color.White, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    NavApp.entries.forEach { app ->
                        val isSelected = app == selectedNavApp
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    if (isSelected) Color(0xFF0284C7) else Color(0xFF0E1117),
                                    RoundedCornerShape(12.dp)
                                )
                                .border(
                                    1.dp,
                                    if (isSelected) Color(0xFF38BDF8) else Color(0xFF262D38),
                                    RoundedCornerShape(12.dp)
                                )
                                .clickable {
                                    onSelectNavApp(app)
                                    showNavPicker = false
                                }
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                app.label,
                                color = Color.White,
                                fontSize = 16.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                            )
                            if (isSelected) {
                                Icon(Icons.Default.Check, contentDescription = null, tint = Color.White)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showNavPicker = false }) {
                    Text("關閉", color = Color(0xFF38BDF8))
                }
            }
        )
    }

    val configuration = LocalConfiguration.current
    val isCompactSplitMode = configuration.screenHeightDp < 700

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = Color(0xFF0E1117)
    ) {
        val currentState = state
        if (currentState == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = Color(0xFF38BDF8))
            }
        } else {
            val allStations = remember(currentState.radioStations, customStations) {
                currentState.radioStations + customStations
            }

            if (isCompactSplitMode) {
                CompactSplitDashboard(
                    state = currentState,
                    allStations = allStations,
                    currentStation = currentStation,
                    isRadioPlaying = isRadioPlaying,
                    selectedNavApp = selectedNavApp,
                    onOpenNavPicker = { showNavPicker = true },
                    onPlayFirstRadio = {
                        val target = currentStation ?: allStations.first()
                        if (currentStation != null) onToggleRadio() else onPlayStation(target)
                    },
                    onNavigate = onNavigate,
                    onSpeak = onSpeak,
                    onRefresh = { scope.launch { state = repository.loadDashboardData() } }
                )
            } else {
                FullPortraitProDashboard(
                    state = currentState,
                    allStations = allStations,
                    activeTab = activeTab,
                    drivingSafeMode = drivingSafeMode,
                    selectedNavApp = selectedNavApp,
                    currentStation = currentStation,
                    isRadioPlaying = isRadioPlaying,
                    isRadioBuffering = isRadioBuffering,
                    radioError = radioError,
                    playlistUrl = playlistUrl,
                    isSyncingPlaylist = isSyncingPlaylist,
                    playlistMessage = playlistMessage,
                    onPlaylistUrlChange = { playlistUrl = it },
                    onImportPlaylist = {
                        if (playlistUrl.isNotBlank()) {
                            scope.launch {
                                isSyncingPlaylist = true
                                playlistMessage = null
                                repository.fetchExternalStations(playlistUrl)
                                    .onSuccess { list ->
                                        customStations = list
                                        playlistMessage = "✅ 已成功匯入 ${list.size} 個外部電台！"
                                    }
                                    .onFailure { err ->
                                        playlistMessage = "⚠️ 匯入失敗：${err.localizedMessage ?: "請確認網址"}"
                                    }
                                isSyncingPlaylist = false
                            }
                        }
                    },
                    onClearExternal = {
                        customStations = emptyList()
                        playlistMessage = "已清除外部清單，保留內建 30 台。"
                    },
                    onOpenNavPicker = { showNavPicker = true },
                    onPlayStation = onPlayStation,
                    onToggleRadio = onToggleRadio,
                    onStopRadio = onStopRadio,
                    onTabSelect = { activeTab = it },
                    onToggleSafeMode = { drivingSafeMode = !drivingSafeMode },
                    onNavigate = onNavigate,
                    onSpeak = onSpeak,
                    onRefresh = { scope.launch { state = repository.loadDashboardData() } }
                )
            }
        }
    }
}

@Composable
private fun FullPortraitProDashboard(
    state: DashboardState,
    allStations: List<RadioStation>,
    activeTab: DashboardTab,
    drivingSafeMode: Boolean,
    selectedNavApp: NavApp,
    currentStation: RadioStation?,
    isRadioPlaying: Boolean,
    isRadioBuffering: Boolean,
    radioError: String?,
    playlistUrl: String,
    isSyncingPlaylist: Boolean,
    playlistMessage: String?,
    onPlaylistUrlChange: (String) -> Unit,
    onImportPlaylist: () -> Unit,
    onClearExternal: () -> Unit,
    onOpenNavPicker: () -> Unit,
    onPlayStation: (RadioStation) -> Unit,
    onToggleRadio: () -> Unit,
    onStopRadio: () -> Unit,
    onTabSelect: (DashboardTab) -> Unit,
    onToggleSafeMode: () -> Unit,
    onNavigate: (Double, Double, String) -> Unit,
    onSpeak: (String) -> Unit,
    onRefresh: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        TopStatusBar(
            state = state,
            drivingSafeMode = drivingSafeMode,
            selectedNavApp = selectedNavApp,
            onOpenNavPicker = onOpenNavPicker,
            onToggleSafeMode = onToggleSafeMode,
            onRefresh = onRefresh
        )

        val severeAlert = state.alerts.firstOrNull { it.isSevere }
        if (severeAlert != null) {
            AlertBanner(
                alert = severeAlert,
                onSpeak = { onSpeak(severeAlert.detail) }
            )
        }

        Box(modifier = Modifier.weight(1f)) {
            when (activeTab) {
                DashboardTab.OVERVIEW -> OverviewTabContent(
                    state = state,
                    allStations = allStations,
                    drivingSafeMode = drivingSafeMode,
                    currentStation = currentStation,
                    isRadioPlaying = isRadioPlaying,
                    onPlayStation = onPlayStation,
                    onNavigate = onNavigate,
                    onSpeak = onSpeak
                )
                DashboardTab.EV_PARKING -> EvParkingTabContent(
                    state = state,
                    selectedNavApp = selectedNavApp,
                    onOpenNavPicker = onOpenNavPicker,
                    onNavigate = onNavigate
                )
                DashboardTab.TRAFFIC -> TrafficTabContent(state = state, onSpeak = onSpeak)
                DashboardTab.RADIO -> RadioTabContent(
                    stations = allStations,
                    currentStation = currentStation,
                    isRadioPlaying = isRadioPlaying,
                    isRadioBuffering = isRadioBuffering,
                    radioError = radioError,
                    playlistUrl = playlistUrl,
                    isSyncingPlaylist = isSyncingPlaylist,
                    playlistMessage = playlistMessage,
                    onPlaylistUrlChange = onPlaylistUrlChange,
                    onImportPlaylist = onImportPlaylist,
                    onClearExternal = onClearExternal,
                    onPlayStation = onPlayStation,
                    onToggleRadio = onToggleRadio,
                    onStopRadio = onStopRadio
                )
                DashboardTab.CCTV -> CctvTabContent(state = state, drivingSafeMode = drivingSafeMode, onSpeak = onSpeak)
                DashboardTab.LIFE_FINANCE -> LifeFinanceTabContent(state = state, onSpeak = onSpeak)
            }
        }

        if (currentStation != null) {
            MiniRadioPlayerBar(
                station = currentStation,
                isPlaying = isRadioPlaying,
                isBuffering = isRadioBuffering,
                onToggle = onToggleRadio,
                onStop = onStopRadio,
                onOpenTab = { onTabSelect(DashboardTab.RADIO) }
            )
        }

        BottomNavBar(activeTab = activeTab, onTabSelect = onTabSelect)
    }
}

@Composable
private fun MiniRadioPlayerBar(
    station: RadioStation,
    isPlaying: Boolean,
    isBuffering: Boolean,
    onToggle: () -> Unit,
    onStop: () -> Unit,
    onOpenTab: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xFF1E293B), RoundedCornerShape(14.dp))
            .border(1.dp, Color(0xFF38BDF8).copy(alpha = 0.4f), RoundedCornerShape(14.dp))
            .clickable(onClick = onOpenTab)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
            Icon(Icons.Default.Radio, contentDescription = null, tint = Color(0xFF38BDF8), modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(10.dp))
            Column {
                Text("${station.name} (${station.freqOrTag})", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color.White)
                Text(
                    when {
                        isBuffering -> "緩衝連線中..."
                        isPlaying -> "LIVE 播放中"
                        else -> "已暫停"
                    },
                    fontSize = 12.sp,
                    color = if (isPlaying) Color(0xFF4ADE80) else Color(0xFFFACC15)
                )
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onToggle) {
                Icon(
                    if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                    contentDescription = "播放或暫停",
                    tint = Color.White
                )
            }
            IconButton(onClick = onStop) {
                Icon(Icons.Default.Stop, contentDescription = "停止", tint = Color(0xFFF87171))
            }
        }
    }
}

@Composable
private fun TopStatusBar(
    state: DashboardState,
    drivingSafeMode: Boolean,
    selectedNavApp: NavApp,
    onOpenNavPicker: () -> Unit,
    onToggleSafeMode: () -> Unit,
    onRefresh: () -> Unit
) {
    val aqiColor = when {
        state.env.aqi <= 50 -> Color(0xFF4ADE80)
        state.env.aqi <= 100 -> Color(0xFFFACC15)
        else -> Color(0xFFF87171)
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xFF161B22), RoundedCornerShape(16.dp))
            .border(1.dp, Color(0xFF262D38), RoundedCornerShape(16.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
            Icon(Icons.Default.DirectionsCar, contentDescription = null, tint = Color(0xFF38BDF8), modifier = Modifier.size(26.dp))
            Spacer(Modifier.width(8.dp))
            Column {
                Text("Cavira OpenData Pro", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Color.White, maxLines = 1)
                Text("${state.env.district}・導航:${selectedNavApp.label}", fontSize = 12.sp, color = Color(0xFF9CA3AF), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier
                    .background(Color(0xFF0E1117), RoundedCornerShape(12.dp))
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("${state.env.tempC}°C", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Color.White)
                Spacer(Modifier.width(6.dp))
                Box(Modifier.size(9.dp).clip(CircleShape).background(aqiColor))
                Spacer(Modifier.width(4.dp))
                Text("${state.env.aqi}", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = aqiColor)
            }
            IconButton(
                onClick = onOpenNavPicker,
                modifier = Modifier.background(Color(0xFF262D38), RoundedCornerShape(12.dp))
            ) {
                Icon(Icons.Default.Navigation, contentDescription = "選擇導航軟體", tint = Color(0xFF4ADE80))
            }
            IconButton(
                onClick = onToggleSafeMode,
                modifier = Modifier
                    .background(if (drivingSafeMode) Color(0xFF0284C7) else Color(0xFF262D38), RoundedCornerShape(12.dp))
            ) {
                Icon(
                    if (drivingSafeMode) Icons.Default.VisibilityOff else Icons.Default.Shield,
                    contentDescription = "行車安全模式",
                    tint = Color.White
                )
            }
            IconButton(
                onClick = onRefresh,
                modifier = Modifier.background(Color(0xFF262D38), RoundedCornerShape(12.dp))
            ) {
                Icon(Icons.Default.Refresh, contentDescription = "重新整理", tint = Color(0xFF38BDF8))
            }
        }
    }
}

@Composable
private fun AlertBanner(alert: TrafficAlert, onSpeak: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xFF7F1D1D), RoundedCornerShape(14.dp))
            .clickable(onClick = onSpeak)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Default.Warning, contentDescription = null, tint = Color(0xFFFCA5A5), modifier = Modifier.size(28.dp))
        Spacer(Modifier.width(12.dp))
        Text(
            "${alert.road} ${alert.section} ${alert.status}・${alert.detail}",
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold,
            color = Color.White,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Spacer(Modifier.width(8.dp))
        Icon(Icons.Default.VolumeUp, contentDescription = "語音播報", tint = Color.White, modifier = Modifier.size(26.dp))
    }
}

@Composable
private fun OverviewTabContent(
    state: DashboardState,
    allStations: List<RadioStation>,
    drivingSafeMode: Boolean,
    currentStation: RadioStation?,
    isRadioPlaying: Boolean,
    onPlayStation: (RadioStation) -> Unit,
    onNavigate: (Double, Double, String) -> Unit,
    onSpeak: (String) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF161B22))
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("📻 一鍵收聽網路廣播（共 ${allStations.size} 台）", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color(0xFF38BDF8))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        allStations.take(3).forEach { station ->
                            val active = currentStation?.id == station.id && isRadioPlaying
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .background(if (active) Color(0xFF0284C7) else Color(0xFF0E1117), RoundedCornerShape(10.dp))
                                    .border(1.dp, if (active) Color(0xFF38BDF8) else Color(0xFF262D38), RoundedCornerShape(10.dp))
                                    .clickable { onPlayStation(station) }
                                    .padding(10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(station.name, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(if (active) "播放中" else station.freqOrTag, fontSize = 11.sp, color = if (active) Color.White else Color(0xFF9CA3AF))
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Card(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF161B22))
                ) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("⚡ EV 即時充電樁 (5km)", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color(0xFF38BDF8))
                        state.chargers.take(3).forEach { charger ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(Color(0xFF0E1117), RoundedCornerShape(10.dp))
                                    .clickable { onNavigate(charger.lat, charger.lng, charger.name) }
                                    .padding(10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(charger.name, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(charger.connectorInfo, fontSize = 12.sp, color = Color(0xFF9CA3AF))
                                }
                                Text("${charger.distanceKm}km", fontSize = 13.sp, color = Color(0xFF38BDF8), fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
                Card(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF161B22))
                ) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("🅿️ 即時停車場空位", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color(0xFF4ADE80))
                        state.parkingLots.take(3).forEach { lot ->
                            val badgeColor = if (lot.available > 0) Color(0xFF4ADE80) else Color(0xFFF87171)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(Color(0xFF0E1117), RoundedCornerShape(10.dp))
                                    .clickable { onNavigate(lot.lat, lot.lng, lot.name) }
                                    .padding(10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(lot.name, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        if (lot.available > 0) "${lot.available}/${lot.total} 空位・${lot.feePerHour}" else "滿位・${lot.feePerHour}",
                                        fontSize = 12.sp,
                                        color = badgeColor
                                    )
                                }
                                Text("${lot.distanceKm}km", fontSize = 13.sp, color = badgeColor, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF161B22))
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("🎥 即時路況影像監控 (停等紅燈模式)", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color.White)
                        if (drivingSafeMode) {
                            Text("行車保護已遮蔽畫面", fontSize = 12.sp, color = Color(0xFFFACC15))
                        }
                    }
                    if (drivingSafeMode) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(90.dp)
                                .background(Color(0xFF0E1117), RoundedCornerShape(12.dp))
                                .clickable { onSpeak("目前行車安全模式開啟中，僅提供語音路況提醒。") },
                            contentAlignment = Alignment.Center
                        ) {
                            Text("行車中已隱藏影像・點擊語音播報路況", color = Color(0xFF9CA3AF), fontSize = 15.sp)
                        }
                    } else {
                        val rows = state.cctvFeeds.chunked(2)
                        rows.forEach { rowFeeds ->
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                rowFeeds.forEach { feed ->
                                    CctvMiniCard(
                                        feed = feed,
                                        modifier = Modifier.weight(1f),
                                        onClick = { onSpeak("${feed.title}，目前${feed.status}，${feed.speedText}") }
                                    )
                                }
                            }
                        }
                    }
                    Text(
                        "⏱ 旅行時間：" + state.travelTimes.take(2).joinToString(" ｜ ") { "${it.route} ${it.minutes}分 (${it.status})" },
                        fontSize = 14.sp,
                        color = Color(0xFFCBD5E1)
                    )
                }
            }
        }
    }
}

@Composable
private fun RadioTabContent(
    stations: List<RadioStation>,
    currentStation: RadioStation?,
    isRadioPlaying: Boolean,
    isRadioBuffering: Boolean,
    radioError: String?,
    playlistUrl: String,
    isSyncingPlaylist: Boolean,
    playlistMessage: String?,
    onPlaylistUrlChange: (String) -> Unit,
    onImportPlaylist: () -> Unit,
    onClearExternal: () -> Unit,
    onPlayStation: (RadioStation) -> Unit,
    onToggleRadio: () -> Unit,
    onStopRadio: () -> Unit
) {
    val categories = remember(stations) {
        listOf("全部") + stations.map { it.category }.distinct()
    }
    var selectedCategory by remember { mutableStateOf("全部") }
    var showImportBox by remember { mutableStateOf(false) }

    val filteredStations = remember(stations, selectedCategory) {
        if (selectedCategory == "全部") stations else stations.filter { it.category == selectedCategory }
    }

    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text("📻 網路廣播（共 ${stations.size} 台）", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Color(0xFF38BDF8))
                    Text("內建 30 台台灣常用電台 + 支援匯入外部 M3U / JSON 清單", fontSize = 12.sp, color = Color(0xFF9CA3AF))
                }
                OutlinedButton(onClick = { showImportBox = !showImportBox }) {
                    Icon(Icons.Default.CloudDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (showImportBox) "收起匯入" else "匯入清單", fontSize = 13.sp)
                }
            }
        }

        if (showImportBox) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF161B22)),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("輸入外部 M3U 或 JSON 電台清單網址：", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color.White)
                        OutlinedTextField(
                            value = playlistUrl,
                            onValueChange = onPlaylistUrlChange,
                            placeholder = { Text("https://example.com/tw-radio.m3u 或 .json", fontSize = 13.sp) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = onImportPlaylist,
                                enabled = !isSyncingPlaylist && playlistUrl.isNotBlank(),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(if (isSyncingPlaylist) "抓取中..." else "載入外部清單")
                            }
                            if (stations.any { it.isExternal }) {
                                OutlinedButton(onClick = onClearExternal) {
                                    Text("清除外部")
                                }
                            }
                        }
                        if (playlistMessage != null) {
                            Text(playlistMessage, fontSize = 13.sp, color = Color(0xFF4ADE80))
                        }
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                categories.forEach { cat ->
                    val selected = cat == selectedCategory
                    FilterChip(
                        selected = selected,
                        onClick = { selectedCategory = cat },
                        label = {
                            val count = if (cat == "全部") stations.size else stations.count { it.category == cat }
                            Text("$cat ($count)", fontSize = 13.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal)
                        }
                    )
                }
            }
        }

        if (radioError != null) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF7F1D1D), RoundedCornerShape(12.dp))
                        .padding(12.dp)
                ) {
                    Text(radioError, color = Color.White, fontSize = 14.sp)
                }
            }
        }

        items(filteredStations, key = { it.id }) { station ->
            val isSelected = currentStation?.id == station.id
            val isLive = isSelected && isRadioPlaying
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        width = if (isSelected) 2.dp else 1.dp,
                        color = if (isSelected) Color(0xFF38BDF8) else Color(0xFF262D38),
                        shape = RoundedCornerShape(16.dp)
                    )
                    .clickable { onPlayStation(station) },
                colors = CardDefaults.cardColors(containerColor = if (isSelected) Color(0xFF1E293B) else Color(0xFF161B22)),
                shape = RoundedCornerShape(16.dp)
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .background(if (isLive) Color(0xFF0284C7) else Color(0xFF0E1117), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            if (isSelected && isRadioBuffering) {
                                CircularProgressIndicator(modifier = Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
                            } else {
                                Icon(
                                    if (isLive) Icons.Default.GraphicEq else Icons.Default.Radio,
                                    contentDescription = null,
                                    tint = if (isLive) Color.White else Color(0xFF38BDF8)
                                )
                            }
                        }
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(station.name, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Color.White)
                            Text(
                                "${station.freqOrTag}・${station.category}" + if (station.isExternal) "・外部" else "",
                                fontSize = 12.sp,
                                color = if (station.isExternal) Color(0xFFFACC15) else Color(0xFF9CA3AF)
                            )
                        }
                    }
                    if (isSelected) {
                        Row {
                            IconButton(onClick = onToggleRadio) {
                                Icon(if (isRadioPlaying) Icons.Default.Pause else Icons.Default.PlayArrow, contentDescription = null, tint = Color.White)
                            }
                            IconButton(onClick = onStopRadio) {
                                Icon(Icons.Default.Stop, contentDescription = null, tint = Color(0xFFF87171))
                            }
                        }
                    } else {
                        Button(onClick = { onPlayStation(station) }) {
                            Text("收聽")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EvParkingTabContent(
    state: DashboardState,
    selectedNavApp: NavApp,
    onOpenNavPicker: () -> Unit,
    onNavigate: (Double, Double, String) -> Unit
) {
    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("⚡ 附近快充站（依距離排序）", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Color(0xFF38BDF8))
                OutlinedButton(onClick = onOpenNavPicker) {
                    Icon(Icons.Default.Navigation, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(selectedNavApp.label, fontSize = 12.sp)
                }
            }
        }
        items(state.chargers) { charger ->
            Card(
                modifier = Modifier.fillMaxWidth().clickable { onNavigate(charger.lat, charger.lng, charger.name) },
                colors = CardDefaults.cardColors(containerColor = Color(0xFF161B22)),
                shape = RoundedCornerShape(14.dp)
            ) {
                Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(charger.name, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        Text("${charger.connectorInfo}・最高 ${charger.powerKw}kW・${charger.feePerKwh}", fontSize = 14.sp, color = Color(0xFF9CA3AF))
                    }
                    Button(onClick = { onNavigate(charger.lat, charger.lng, charger.name) }) {
                        Text("${charger.distanceKm}km 導航")
                    }
                }
            }
        }
        item { Spacer(Modifier.height(8.dp)); Text("🅿️ 附近即時停車場", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Color(0xFF4ADE80)) }
        items(state.parkingLots) { lot ->
            val color = if (lot.available > 0) Color(0xFF4ADE80) else Color(0xFFF87171)
            Card(
                modifier = Modifier.fillMaxWidth().clickable { onNavigate(lot.lat, lot.lng, lot.name) },
                colors = CardDefaults.cardColors(containerColor = Color(0xFF161B22)),
                shape = RoundedCornerShape(14.dp)
            ) {
                Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(lot.name, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        Text("剩餘 ${lot.available}/${lot.total}・${lot.feePerHour}・距離 ${lot.distanceKm}km", fontSize = 14.sp, color = color)
                    }
                    Button(onClick = { onNavigate(lot.lat, lot.lng, lot.name) }) {
                        Text("導航")
                    }
                }
            }
        }
    }
}

@Composable
private fun TrafficTabContent(state: DashboardState, onSpeak: (String) -> Unit) {
    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { Text("🛣️ 國道即時路況與旅行時間", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Color.White) }
        items(state.alerts) { alert ->
            val color = if (alert.isSevere) Color(0xFFF87171) else Color(0xFF4ADE80)
            Card(
                modifier = Modifier.fillMaxWidth().clickable { onSpeak(alert.detail) },
                colors = CardDefaults.cardColors(containerColor = Color(0xFF161B22)),
                shape = RoundedCornerShape(14.dp)
            ) {
                Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("${alert.road} ${alert.section}・${alert.status} (${alert.speedKmh} km/h)", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = color)
                        Spacer(Modifier.height(4.dp))
                        Text(alert.detail, fontSize = 14.sp, color = Color(0xFFD1D5DB))
                    }
                    Icon(Icons.Default.VolumeUp, contentDescription = null, tint = Color.White)
                }
            }
        }
        items(state.travelTimes) { item ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF161B22), RoundedCornerShape(12.dp))
                    .padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(item.route, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                Text("${item.minutes} 分鐘・${item.status}", fontSize = 17.sp, color = if (item.status == "順暢") Color(0xFF4ADE80) else Color(0xFFFACC15))
            }
        }
    }
}

@Composable
private fun CctvTabContent(state: DashboardState, drivingSafeMode: Boolean, onSpeak: (String) -> Unit) {
    LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Text(
                if (drivingSafeMode) "🎥 影像牆（行車安全模式已開啟）" else "🎥 常用路段即時監控影像牆",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )
        }
        items(state.cctvFeeds.chunked(2)) { pair ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                pair.forEach { feed ->
                    CctvMiniCard(
                        feed = feed,
                        modifier = Modifier.weight(1f).height(150.dp),
                        onClick = { onSpeak("${feed.title}，目前${feed.status}，${feed.speedText}") }
                    )
                }
            }
        }
    }
}

@Composable
private fun LifeFinanceTabContent(state: DashboardState, onSpeak: (String) -> Unit) {
    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { Text("📈 台股與 ETF 即時看板", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Color(0xFF38BDF8)) }
        items(state.financeItems.chunked(2)) { pair ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                pair.forEach { fin ->
                    val changeColor = if (fin.isUp) Color(0xFFF87171) else Color(0xFF4ADE80)
                    Card(
                        modifier = Modifier.weight(1f),
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF161B22)),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Column(Modifier.padding(14.dp)) {
                            Text("${fin.name} (${fin.symbol})", fontSize = 14.sp, color = Color(0xFF9CA3AF))
                            Text(fin.value, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Color.White)
                            Text(fin.change, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = changeColor)
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(6.dp)); Text("🌄 戶外露營・涼適點與藝文活動", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Color(0xFF4ADE80)) }
        items(state.lifeItems) { item ->
            Card(
                modifier = Modifier.fillMaxWidth().clickable { onSpeak("${item.title}，${item.subtitle}") },
                colors = CardDefaults.cardColors(containerColor = Color(0xFF161B22)),
                shape = RoundedCornerShape(14.dp)
            ) {
                Row(Modifier.padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(item.title, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        Text(item.subtitle, fontSize = 13.sp, color = Color(0xFF9CA3AF))
                    }
                    Surface(color = Color(0xFF262D38), shape = RoundedCornerShape(8.dp)) {
                        Text(item.tag, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp), fontSize = 12.sp, color = Color(0xFF38BDF8))
                    }
                }
            }
        }
    }
}

@Composable
private fun CctvMiniCard(feed: CctvFeed, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val badgeColor = when (feed.status) {
        "順暢" -> Color(0xFF4ADE80)
        "壅塞" -> Color(0xFFF87171)
        else -> Color(0xFFFACC15)
    }
    Column(
        modifier = modifier
            .background(Color(0xFF0E1117), RoundedCornerShape(12.dp))
            .border(1.dp, Color(0xFF262D38), RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(10.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(feed.title, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color.White)
            Text(feed.status, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = badgeColor)
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
                .background(Color(0xFF1F2937), RoundedCornerShape(8.dp)),
            contentAlignment = Alignment.Center
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Videocam, contentDescription = null, tint = Color(0xFF9CA3AF), modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("${feed.location}・點擊播報", fontSize = 12.sp, color = Color(0xFFD1D5DB))
            }
        }
        Text(feed.speedText, fontSize = 12.sp, color = Color(0xFF9CA3AF))
    }
}

@Composable
private fun BottomNavBar(activeTab: DashboardTab, onTabSelect: (DashboardTab) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xFF161B22), RoundedCornerShape(18.dp))
            .border(1.dp, Color(0xFF262D38), RoundedCornerShape(18.dp))
            .padding(6.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        DashboardTab.entries.forEach { tab ->
            val selected = tab == activeTab
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(64.dp)
                    .background(if (selected) Color(0xFF0284C7) else Color.Transparent, RoundedCornerShape(14.dp))
                    .clickable { onTabSelect(tab) },
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(tab.icon, contentDescription = tab.label, tint = if (selected) Color.White else Color(0xFF9CA3AF), modifier = Modifier.size(20.dp))
                    Spacer(Modifier.height(2.dp))
                    Text(
                        tab.label,
                        fontSize = 11.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                        color = if (selected) Color.White else Color(0xFF9CA3AF),
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun CompactSplitDashboard(
    state: DashboardState,
    allStations: List<RadioStation>,
    currentStation: RadioStation?,
    isRadioPlaying: Boolean,
    selectedNavApp: NavApp,
    onOpenNavPicker: () -> Unit,
    onPlayFirstRadio: () -> Unit,
    onNavigate: (Double, Double, String) -> Unit,
    onSpeak: (String) -> Unit,
    onRefresh: () -> Unit
) {
    val severe = state.alerts.firstOrNull()
    val nearestCharger = state.chargers.minByOrNull { it.distanceKm } ?: return

    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        SplitCard(
            modifier = Modifier.weight(1f).fillMaxHeight(),
            title = "前方路況",
            value = severe?.status ?: "順暢",
            sub = severe?.section ?: "路況正常",
            accent = if (severe?.isSevere == true) Color(0xFFF87171) else Color(0xFF4ADE80),
            action = "語音播報",
            onClick = { onSpeak(severe?.detail ?: "目前前方路況順暢。") }
        )
        SplitCard(
            modifier = Modifier.weight(1f).fillMaxHeight(),
            title = "最近快充 (${selectedNavApp.label})",
            value = "${nearestCharger.available}/${nearestCharger.total} 空槍",
            sub = "${nearestCharger.name}・${nearestCharger.distanceKm}km",
            accent = Color(0xFF38BDF8),
            action = "一鍵導航",
            onClick = { onNavigate(nearestCharger.lat, nearestCharger.lng, nearestCharger.name) }
        )
        SplitCard(
            modifier = Modifier.weight(1f).fillMaxHeight(),
            title = "網路廣播",
            value = if (isRadioPlaying) "播放中" else "共 ${allStations.size} 台",
            sub = currentStation?.name ?: allStations.first().name,
            accent = if (isRadioPlaying) Color(0xFF4ADE80) else Color(0xFFFACC15),
            action = if (isRadioPlaying) "暫停廣播" else "開啟廣播",
            onClick = onPlayFirstRadio
        )
    }
}

@Composable
private fun SplitCard(
    modifier: Modifier,
    title: String,
    value: String,
    sub: String,
    accent: Color,
    action: String,
    onClick: () -> Unit
) {
    Card(
        modifier = modifier.clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF161B22)),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(14.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Text(title, fontSize = 14.sp, color = Color(0xFF9CA3AF), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Column {
                Text(value, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, color = accent, maxLines = 1)
                Text(sub, fontSize = 13.sp, color = Color.White, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(accent.copy(alpha = 0.2f), RoundedCornerShape(10.dp))
                    .padding(vertical = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(action, fontSize = 14.sp, color = accent, fontWeight = FontWeight.Bold)
            }
        }
    }
}
