package com.cavira.opendata.ui

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cavira.opendata.NavApp
import com.cavira.opendata.data.OpenDataRepository
import com.cavira.opendata.model.*
import kotlinx.coroutines.launch
import kotlin.math.sin

// ─── Cavira Studio Design Tokens ───
private object CaviraTheme {
    val BgDeep = Color(0xFF070A10)
    val BgSurface = Color(0xFF101622)
    val BgElevated = Color(0xFF161F30)
    val BgGlass = Color(0xFF1A2538)
    val BorderSubtle = Color(0xFF243044)
    val AccentCyan = Color(0xFF38BDF8)
    val AccentBlue = Color(0xFF0284C7)
    val AccentEmerald = Color(0xFF34D399)
    val AccentAmber = Color(0xFFFBBF24)
    val AccentRose = Color(0xFFFB7185)
    val TextPrimary = Color(0xFFF8FAFC)
    val TextSecondary = Color(0xFF94A3B8)
    val TextMuted = Color(0xFF64748B)
}

enum class MainTab(val label: String, val icon: ImageVector) {
    NAV_SEARCH("導航", Icons.Default.Search),
    CHARGING("充電", Icons.Default.EvStation),
    PARKING("停車", Icons.Default.LocalParking),
    TRAFFIC("路況", Icons.Default.Traffic),
    WEATHER("天氣", Icons.Default.WbSunny),
    MORE("更多", Icons.Default.Apps)
}

enum class MoreToolView { MENU, RADIO, CCTV, FINANCE }

private enum class WeatherScene { SUNNY, CLOUDY, RAINY, NIGHT }

@Composable
fun DashboardScreen(
    currentStation: RadioStation?,
    isRadioPlaying: Boolean,
    isRadioBuffering: Boolean,
    radioError: String?,
    selectedNavApp: NavApp,
    cwaApiKey: String,
    currentDistrict: String,
    currentCounty: String,
    currentLat: Double,
    currentLng: Double,
    onSaveCwaKey: (String) -> Unit,
    onRefreshLocation: () -> Unit,
    onSelectNavApp: (NavApp) -> Unit,
    onPlayStation: (RadioStation) -> Unit,
    onToggleRadio: () -> Unit,
    onStopRadio: () -> Unit,
    onNavigate: (Double, Double, String) -> Unit
) {
    val repository = remember { OpenDataRepository() }
    val scope = rememberCoroutineScope()
    var state by remember { mutableStateOf<DashboardState?>(null) }
    var activeTab by remember { mutableStateOf(MainTab.WEATHER) }
    var moreToolView by remember { mutableStateOf(MoreToolView.MENU) }
    var showCwaDialog by remember { mutableStateOf(false) }
    var keyDraft by remember(cwaApiKey) { mutableStateOf(cwaApiKey) }

    var customStations by remember { mutableStateOf<List<RadioStation>>(emptyList()) }
    var playlistUrl by remember { mutableStateOf("") }
    var isSyncingPlaylist by remember { mutableStateOf(false) }
    var playlistMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(currentDistrict, currentCounty, currentLat, currentLng, cwaApiKey) {
        state = repository.loadDashboardData(currentDistrict, currentCounty, currentLat, currentLng, cwaApiKey)
    }

    if (showCwaDialog) {
        AlertDialog(
            onDismissRequest = { showCwaDialog = false },
            containerColor = CaviraTheme.BgElevated,
            title = { Text("中央氣象署 CWA 授權碼", color = CaviraTheme.TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("已內建預設授權碼，如需更換可於下方修改。", color = CaviraTheme.TextSecondary, fontSize = 13.sp)
                    OutlinedTextField(
                        value = keyDraft,
                        onValueChange = { keyDraft = it },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = { onSaveCwaKey(keyDraft); showCwaDialog = false },
                    colors = ButtonDefaults.buttonColors(containerColor = CaviraTheme.AccentBlue)
                ) { Text("儲存並更新", color = Color.White, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showCwaDialog = false }) { Text("取消", color = CaviraTheme.TextSecondary) }
            }
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF0C1220), CaviraTheme.BgDeep)))
    ) {
        val currentState = state
        if (currentState == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = CaviraTheme.AccentCyan, strokeWidth = 3.dp)
            }
        } else {
            val allStations = remember(currentState.radioStations, customStations) {
                currentState.radioStations + customStations
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StudioHeaderBar(
                    env = currentState.env,
                    lastUpdated = currentState.lastUpdated,
                    onOpenCwaDialog = { showCwaDialog = true },
                    onRefresh = {
                        onRefreshLocation()
                        scope.launch {
                            state = repository.loadDashboardData(currentDistrict, currentCounty, currentLat, currentLng, cwaApiKey)
                        }
                    }
                )

                Box(modifier = Modifier.weight(1f)) {
                    when (activeTab) {
                        MainTab.NAV_SEARCH -> PlaceSearchStudioTab(
                            repository = repository,
                            selectedNavApp = selectedNavApp,
                            onNavigate = onNavigate
                        )
                        MainTab.CHARGING -> ChargingStudioTab(currentState.chargers, onNavigate)
                        MainTab.PARKING -> ParkingStudioTab(currentState.parkingLots, onNavigate)
                        MainTab.TRAFFIC -> TrafficStudioTab(currentState.alerts, currentState.travelTimes)
                        MainTab.WEATHER -> WeatherIosAnimatedTab(currentState.env, onOpenCwaDialog = { showCwaDialog = true })
                        MainTab.MORE -> MoreStudioTab(
                            state = currentState,
                            allStations = allStations,
                            currentView = moreToolView,
                            onChangeView = { moreToolView = it },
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
                                                playlistMessage = "已成功匯入 ${list.size} 個外部電台"
                                            }
                                            .onFailure { err ->
                                                playlistMessage = "匯入失敗：${err.localizedMessage ?: "請確認網址"}"
                                            }
                                        isSyncingPlaylist = false
                                    }
                                }
                            },
                            onClearExternal = {
                                customStations = emptyList()
                                playlistMessage = "已清除外部清單，保留內建 30 台"
                            },
                            onPlayStation = onPlayStation,
                            onToggleRadio = onToggleRadio,
                            onStopRadio = onStopRadio
                        )
                    }
                }

                if (currentStation != null) {
                    StudioMiniRadioBar(
                        station = currentStation,
                        isPlaying = isRadioPlaying,
                        isBuffering = isRadioBuffering,
                        onToggle = onToggleRadio,
                        onStop = onStopRadio,
                        onOpenRadio = {
                            activeTab = MainTab.MORE
                            moreToolView = MoreToolView.RADIO
                        }
                    )
                }

                StudioNavAppSwitch(selectedNavApp = selectedNavApp, onSelectNavApp = onSelectNavApp)

                StudioBottomDock(
                    activeTab = activeTab,
                    onTabSelect = {
                        activeTab = it
                        if (it == MainTab.MORE) moreToolView = MoreToolView.MENU
                    }
                )
            }
        }
    }
}

// ─── 新增：地點 / 地址查詢 + 分屏導航分頁 ───
@Composable
private fun PlaceSearchStudioTab(
    repository: OpenDataRepository,
    selectedNavApp: NavApp,
    onNavigate: (Double, Double, String) -> Unit
) {
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf("") }
    var isSearching by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var results by remember { mutableStateOf<List<PlaceSearchResult>>(emptyList()) }

    val quickSpots = remember {
        listOf(
            PlaceSearchResult("竹北高鐵站", "新竹縣竹北市高鐵七路", 24.8084, 121.0402),
            PlaceSearchResult("新竹巨城購物中心", "新竹市東區中央路229號", 24.8099, 120.9749),
            PlaceSearchResult("新竹科學園區", "新竹市東區新安路2號", 24.7819, 121.0063),
            PlaceSearchResult("湖口服務區", "新竹縣湖口鄉榮光路", 24.8726, 121.0315)
        )
    }

    fun doSearch() {
        val q = query.trim()
        if (q.isEmpty()) return
        scope.launch {
            isSearching = true
            errorMsg = null
            val found = repository.searchPlacesOnline(q)
            results = found
            if (found.isEmpty()) {
                errorMsg = "找不到「$q」，請嘗試更完整的地名或地址"
            }
            isSearching = false
        }
    }

    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // 搜尋列
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("輸入地點或地址（例：竹北高鐵）", fontSize = 12.sp, color = CaviraTheme.TextMuted) },
                leadingIcon = { Icon(Icons.Default.Place, null, tint = CaviraTheme.AccentCyan, modifier = Modifier.size(18.dp)) },
                singleLine = true,
                modifier = Modifier.weight(1f).height(52.dp),
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = CaviraTheme.AccentCyan,
                    unfocusedBorderColor = CaviraTheme.BorderSubtle,
                    focusedContainerColor = CaviraTheme.BgSurface,
                    unfocusedContainerColor = CaviraTheme.BgSurface,
                    focusedTextColor = CaviraTheme.TextPrimary,
                    unfocusedTextColor = CaviraTheme.TextPrimary
                )
            )
            Button(
                onClick = { doSearch() },
                enabled = !isSearching && query.isNotBlank(),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = CaviraTheme.AccentBlue),
                modifier = Modifier.height(52.dp)
            ) {
                Text(if (isSearching) "搜尋中" else "搜尋", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }
        }

        // 目前導航目標提示
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(CaviraTheme.BgElevated, RoundedCornerShape(10.dp))
                .border(1.dp, CaviraTheme.BorderSubtle, RoundedCornerShape(10.dp))
                .padding(horizontal = 12.dp, vertical = 7.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "點擊結果後，將以分屏方式開啟「${selectedNavApp.label}」",
                fontSize = 11.sp,
                color = CaviraTheme.AccentCyan
            )
            Text("相鄰視窗", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = CaviraTheme.AccentEmerald)
        }

        if (errorMsg != null) {
            Text(errorMsg!!, fontSize = 12.sp, color = CaviraTheme.AccentRose, modifier = Modifier.padding(horizontal = 4.dp))
        }

        LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (results.isNotEmpty()) {
                item {
                    Text("搜尋結果（${results.size} 筆）", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = CaviraTheme.TextSecondary)
                }
                items(results) { place ->
                    PlaceResultRow(place, selectedNavApp) {
                        onNavigate(place.lat, place.lng, place.name)
                    }
                }
            } else {
                item {
                    Text("常用快捷地點", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = CaviraTheme.TextSecondary)
                }
                items(quickSpots) { place ->
                    PlaceResultRow(place, selectedNavApp) {
                        onNavigate(place.lat, place.lng, place.name)
                    }
                }
            }
        }
    }
}

@Composable
private fun PlaceResultRow(
    place: PlaceSearchResult,
    selectedNavApp: NavApp,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(CaviraTheme.BgSurface, RoundedCornerShape(16.dp))
            .border(1.dp, CaviraTheme.BorderSubtle, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(place.name, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = CaviraTheme.TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(place.address, fontSize = 12.sp, color = CaviraTheme.TextSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.width(10.dp))
        Box(
            modifier = Modifier
                .background(CaviraTheme.AccentBlue.copy(alpha = 0.22f), RoundedCornerShape(10.dp))
                .border(1.dp, CaviraTheme.AccentCyan.copy(alpha = 0.65f), RoundedCornerShape(10.dp))
                .padding(horizontal = 12.dp, vertical = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("分屏導航", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = CaviraTheme.AccentCyan)
                Text(selectedNavApp.label, fontSize = 9.sp, color = CaviraTheme.TextSecondary)
            }
        }
    }
}

// ─── iPhone (iOS Weather) 風格動態天氣分頁 ───
@Composable
private fun WeatherIosAnimatedTab(
    env: EnvironmentStatus,
    onOpenCwaDialog: () -> Unit
) {
    val autoScene = remember(env.weatherDesc, env.rainProb) {
        val desc = env.weatherDesc
        val hour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
        when {
            desc.contains("雨") || env.rainProb >= 60 -> WeatherScene.RAINY
            hour >= 18 || hour < 6 -> WeatherScene.NIGHT
            desc.contains("晴") -> WeatherScene.SUNNY
            else -> WeatherScene.CLOUDY
        }
    }
    var sceneOverride by remember { mutableStateOf<WeatherScene?>(null) }
    val activeScene = sceneOverride ?: autoScene

    val infiniteTransition = rememberInfiniteTransition(label = "weather_anim")
    val animProgress by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 8000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "progress"
    )
    val twinkle by infiniteTransition.animateFloat(
        initialValue = 0.25f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "twinkle"
    )

    val bgGradient = when (activeScene) {
        WeatherScene.SUNNY -> Brush.verticalGradient(listOf(Color(0xFF1D6FE2), Color(0xFF4CA5F5), Color(0xFF83C6FF)))
        WeatherScene.CLOUDY -> Brush.verticalGradient(listOf(Color(0xFF334155), Color(0xFF475569), Color(0xFF1E293B)))
        WeatherScene.RAINY -> Brush.verticalGradient(listOf(Color(0xFF0F172A), Color(0xFF1E3A5F), Color(0xFF0B1120)))
        WeatherScene.NIGHT -> Brush.verticalGradient(listOf(Color(0xFF050814), Color(0xFF0F1B38), Color(0xFF1A294A)))
    }

    val aqiColor = when {
        env.aqi <= 50 -> CaviraTheme.AccentEmerald
        env.aqi <= 100 -> CaviraTheme.AccentAmber
        else -> CaviraTheme.AccentRose
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(22.dp))
            .background(bgGradient)
            .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(22.dp))
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            when (activeScene) {
                WeatherScene.SUNNY -> {
                    val pulse = 1f + 0.08f * sin(animProgress * 2 * Math.PI).toFloat()
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(Color(0x99FFF7CC), Color(0x33FFD54F), Color.Transparent),
                            center = Offset(w * 0.85f, h * 0.14f),
                            radius = w * 0.55f * pulse
                        ),
                        radius = w * 0.55f * pulse,
                        center = Offset(w * 0.85f, h * 0.14f)
                    )
                    drawCircle(color = Color(0x66FFFFFF), radius = w * 0.18f, center = Offset(((animProgress * w * 1.4f) - w * 0.2f), h * 0.22f))
                    drawCircle(color = Color(0x44FFFFFF), radius = w * 0.14f, center = Offset(((animProgress * w * 1.4f) - w * 0.1f), h * 0.24f))
                }
                WeatherScene.CLOUDY -> {
                    for (i in 0..3) {
                        val speed = 0.6f + i * 0.22f
                        val cx = ((animProgress * speed + i * 0.28f) % 1.35f - 0.18f) * w
                        val cy = h * (0.14f + i * 0.16f)
                        drawCircle(color = Color.White.copy(alpha = 0.10f + i * 0.02f), radius = w * (0.24f - i * 0.02f), center = Offset(cx, cy))
                    }
                }
                WeatherScene.RAINY -> {
                    for (i in 0 until 45) {
                        val seedX = (i * 73 % 100) / 100f
                        val seedY = ((i * 37 % 100) / 100f + animProgress * (2.5f + (i % 3))) % 1.15f
                        val x = seedX * w
                        val y = seedY * h
                        drawLine(color = Color(0x88BAE6FD), start = Offset(x, y), end = Offset(x - 10f, y + 34f), strokeWidth = 2.2f)
                    }
                }
                WeatherScene.NIGHT -> {
                    for (i in 0 until 32) {
                        val sx = ((i * 53 + 17) % 100) / 100f * w
                        val sy = ((i * 29 + 11) % 62) / 100f * h
                        val alpha = if (i % 2 == 0) twinkle else (1.15f - twinkle)
                        drawCircle(color = Color.White.copy(alpha = alpha.coerceIn(0.2f, 0.95f)), radius = if (i % 5 == 0) 3.2f else 1.8f, center = Offset(sx, sy))
                    }
                    val moonCenter = Offset(w * 0.80f, h * 0.15f)
                    drawCircle(brush = Brush.radialGradient(colors = listOf(Color(0x55E2E8F0), Color.Transparent), center = moonCenter, radius = 95f), radius = 95f, center = moonCenter)
                    drawCircle(color = Color(0xFFF1F5F9), radius = 26f, center = moonCenter)
                    drawCircle(color = Color(0xFF0A1228), radius = 22f, center = Offset(moonCenter.x + 10f, moonCenter.y - 6f))
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(
                            WeatherScene.SUNNY to "晴朗",
                            WeatherScene.CLOUDY to "多雲",
                            WeatherScene.RAINY to "有雨",
                            WeatherScene.NIGHT to "夜晚"
                        ).forEach { (sc, label) ->
                            val selected = activeScene == sc
                            Box(
                                modifier = Modifier
                                    .background(if (selected) Color.White.copy(alpha = 0.28f) else Color.Black.copy(alpha = 0.20f), RoundedCornerShape(10.dp))
                                    .border(1.dp, if (selected) Color.White.copy(alpha = 0.65f) else Color.White.copy(alpha = 0.14f), RoundedCornerShape(10.dp))
                                    .clickable { sceneOverride = sc }
                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Text(label, fontSize = 11.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium, color = Color.White)
                            }
                        }
                    }
                    Box(modifier = Modifier.size(30.dp).background(Color.Black.copy(alpha = 0.22f), CircleShape).clickable(onClick = onOpenCwaDialog), contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.Tune, contentDescription = "CWA 設定", tint = Color.White, modifier = Modifier.size(16.dp))
                    }
                }
            }

            item {
                Column(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(env.district, fontSize = 22.sp, fontWeight = FontWeight.Medium, color = Color.White)
                    Text("${env.tempC}°", fontSize = 72.sp, fontWeight = FontWeight.Thin, color = Color.White, lineHeight = 76.sp)
                    Text(env.weatherDesc, fontSize = 18.sp, fontWeight = FontWeight.Medium, color = Color.White.copy(alpha = 0.92f))
                    Spacer(Modifier.height(2.dp))
                    Text("降雨機率 ${env.rainProb}%  •  濕度 ${env.humidityPct}%  •  風速 ${env.windKmh} km/h", fontSize = 12.sp, color = Color.White.copy(alpha = 0.80f))
                }
            }

            item {
                Column(
                    modifier = Modifier.fillMaxWidth().background(Color.Black.copy(alpha = 0.24f), RoundedCornerShape(18.dp)).border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(18.dp)).padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("每 3 小時預報", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Color.White.copy(alpha = 0.78f))
                    Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        env.hourlyForecasts.forEach { h ->
                            Column(modifier = Modifier.width(64.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(h.timeLabel, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Color.White.copy(alpha = 0.85f))
                                Text("${h.tempC}°", fontSize = 19.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
                                Text(h.weatherDesc, fontSize = 10.sp, color = Color.White.copy(alpha = 0.78f), maxLines = 1)
                                Text("${h.rainProb}%", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFF7DD3FC))
                            }
                        }
                    }
                }
            }

            item {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    GlassMetricCard(Modifier.weight(1f), "空氣品質 AQI", "${env.aqi} ${env.aqiStatus}", "PM2.5：${env.pm25} μg/m³", aqiColor)
                    GlassMetricCard(Modifier.weight(1f), "降雨與濕度", "${env.rainProb}%", "相對濕度 ${env.humidityPct}%", Color(0xFF7DD3FC))
                }
                Spacer(Modifier.height(10.dp))
                Column(
                    modifier = Modifier.fillMaxWidth().background(Color.Black.copy(alpha = 0.24f), RoundedCornerShape(16.dp)).border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(16.dp)).padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(env.forecastSummary, fontSize = 13.sp, color = Color.White)
                    Text("來源：${env.weatherSource}", fontSize = 11.sp, color = Color.White.copy(alpha = 0.65f))
                }
            }
        }
    }
}

@Composable
private fun GlassMetricCard(modifier: Modifier, title: String, value: String, subtitle: String, accent: Color) {
    Column(
        modifier = modifier.background(Color.Black.copy(alpha = 0.24f), RoundedCornerShape(16.dp)).border(1.dp, Color.White.copy(alpha = 0.15f), RoundedCornerShape(16.dp)).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(title, fontSize = 11.sp, color = Color.White.copy(alpha = 0.72f))
        Text(value, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = accent, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(subtitle, fontSize = 11.sp, color = Color.White.copy(alpha = 0.78f), maxLines = 1)
    }
}

@Composable
private fun StudioHeaderBar(
    env: EnvironmentStatus,
    lastUpdated: String,
    onOpenCwaDialog: () -> Unit,
    onRefresh: () -> Unit
) {
    val aqiColor = when {
        env.aqi <= 50 -> CaviraTheme.AccentEmerald
        env.aqi <= 100 -> CaviraTheme.AccentAmber
        else -> CaviraTheme.AccentRose
    }
    Row(
        modifier = Modifier.fillMaxWidth().background(Brush.horizontalGradient(listOf(Color(0xFF131D2E), Color(0xFF0E1624))), RoundedCornerShape(16.dp)).border(1.dp, CaviraTheme.BorderSubtle, RoundedCornerShape(16.dp)).padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
            Box(modifier = Modifier.size(38.dp).background(Brush.linearGradient(listOf(Color(0xFF0284C7), Color(0xFF38BDF8))), RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) {
                Icon(Icons.Default.ElectricCar, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
            }
            Spacer(Modifier.width(10.dp))
            Column {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(env.district, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = CaviraTheme.TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Box(modifier = Modifier.background(CaviraTheme.AccentCyan.copy(alpha = 0.16f), RoundedCornerShape(6.dp)).padding(horizontal = 6.dp, vertical = 2.dp)) {
                        Text("${env.tempC}°C ${env.weatherDesc}", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = CaviraTheme.AccentCyan)
                    }
                }
                Spacer(Modifier.height(2.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(Modifier.size(7.dp).clip(CircleShape).background(aqiColor))
                    Text("AQI ${env.aqi} ${env.aqiStatus}・更新 $lastUpdated", fontSize = 11.sp, color = CaviraTheme.TextSecondary, maxLines = 1)
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            HeaderActionIcon(Icons.Default.Cloud, CaviraTheme.AccentCyan, onOpenCwaDialog)
            HeaderActionIcon(Icons.Default.Refresh, CaviraTheme.AccentEmerald, onRefresh)
        }
    }
}

@Composable
private fun HeaderActionIcon(icon: ImageVector, tint: Color, onClick: () -> Unit) {
    Box(modifier = Modifier.size(36.dp).background(CaviraTheme.BgElevated, RoundedCornerShape(10.dp)).border(1.dp, CaviraTheme.BorderSubtle, RoundedCornerShape(10.dp)).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun ChargingStudioTab(chargers: List<ChargerStation>, onNavigate: (Double, Double, String) -> Unit) {
    var searchQuery by remember { mutableStateOf("") }
    var onlyAvailable by remember { mutableStateOf(false) }

    val filtered = remember(chargers, searchQuery, onlyAvailable) {
        chargers.filter { st ->
            val matchAvail = !onlyAvailable || st.available > 0
            val q = searchQuery.trim().lowercase()
            val matchQuery = q.isEmpty() || st.name.lowercase().contains(q) || st.operator.lowercase().contains(q) || st.address.lowercase().contains(q)
            matchAvail && matchQuery
        }
    }

    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("搜尋站名、營運商或路段", fontSize = 12.sp, color = CaviraTheme.TextMuted) },
                leadingIcon = { Icon(Icons.Default.Search, null, tint = CaviraTheme.TextMuted, modifier = Modifier.size(18.dp)) },
                singleLine = true,
                modifier = Modifier.weight(1f).height(50.dp),
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = CaviraTheme.AccentCyan, unfocusedBorderColor = CaviraTheme.BorderSubtle, focusedContainerColor = CaviraTheme.BgSurface, unfocusedContainerColor = CaviraTheme.BgSurface, focusedTextColor = CaviraTheme.TextPrimary, unfocusedTextColor = CaviraTheme.TextPrimary)
            )
            StudioTogglePill("只看可用", onlyAvailable, CaviraTheme.AccentEmerald) { onlyAvailable = !onlyAvailable }
        }

        LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(filtered) { st ->
                val isAvail = st.available > 0
                val statusColor = if (isAvail) CaviraTheme.AccentEmerald else CaviraTheme.AccentRose
                Row(
                    modifier = Modifier.fillMaxWidth().background(CaviraTheme.BgSurface, RoundedCornerShape(16.dp)).border(1.dp, if (isAvail) CaviraTheme.BorderSubtle else CaviraTheme.AccentRose.copy(alpha = 0.35f), RoundedCornerShape(16.dp)).clickable { onNavigate(st.lat, st.lng, st.name) }.padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Box(modifier = Modifier.background(CaviraTheme.AccentCyan.copy(alpha = 0.14f), RoundedCornerShape(6.dp)).padding(horizontal = 6.dp, vertical = 2.dp)) {
                                Text(st.operator, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = CaviraTheme.AccentCyan)
                            }
                            Text(st.name, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = CaviraTheme.TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Text("${st.powerKw} kW  •  ${st.feePerKwh}  •  ${st.distanceKm} km", fontSize = 12.sp, color = CaviraTheme.TextSecondary)
                        Text(st.connectorInfo, fontSize = 12.sp, color = CaviraTheme.TextMuted)
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(
                        modifier = Modifier.width(68.dp).background(statusColor.copy(alpha = 0.14f), RoundedCornerShape(12.dp)).border(1.dp, statusColor.copy(alpha = 0.6f), RoundedCornerShape(12.dp)).padding(vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(if (isAvail) "${st.available}/${st.total}" else "滿槍", fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, color = statusColor)
                        Text(if (isAvail) "可用" else "等候", fontSize = 10.sp, color = statusColor.copy(alpha = 0.9f))
                    }
                }
            }
        }
    }
}

@Composable
private fun ParkingStudioTab(lots: List<ParkingLot>, onNavigate: (Double, Double, String) -> Unit) {
    var searchQuery by remember { mutableStateOf("") }
    var onlyAvailable by remember { mutableStateOf(false) }

    val filtered = remember(lots, searchQuery, onlyAvailable) {
        lots.filter { lot ->
            val matchAvail = !onlyAvailable || lot.available > 0
            val q = searchQuery.trim().lowercase()
            val matchQuery = q.isEmpty() || lot.name.lowercase().contains(q) || lot.address.lowercase().contains(q)
            matchAvail && matchQuery
        }
    }

    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("搜尋停車場或路段", fontSize = 12.sp, color = CaviraTheme.TextMuted) },
                leadingIcon = { Icon(Icons.Default.Search, null, tint = CaviraTheme.TextMuted, modifier = Modifier.size(18.dp)) },
                singleLine = true,
                modifier = Modifier.weight(1f).height(50.dp),
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = CaviraTheme.AccentCyan, unfocusedBorderColor = CaviraTheme.BorderSubtle, focusedContainerColor = CaviraTheme.BgSurface, unfocusedContainerColor = CaviraTheme.BgSurface, focusedTextColor = CaviraTheme.TextPrimary, unfocusedTextColor = CaviraTheme.TextPrimary)
            )
            StudioTogglePill("只看有位", onlyAvailable, CaviraTheme.AccentEmerald) { onlyAvailable = !onlyAvailable }
        }

        LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(filtered) { lot ->
                val isAvail = lot.available > 0
                val statusColor = if (isAvail) CaviraTheme.AccentEmerald else CaviraTheme.AccentRose
                Row(
                    modifier = Modifier.fillMaxWidth().background(CaviraTheme.BgSurface, RoundedCornerShape(16.dp)).border(1.dp, CaviraTheme.BorderSubtle, RoundedCornerShape(16.dp)).clickable { onNavigate(lot.lat, lot.lng, lot.name) }.padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(lot.name, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = CaviraTheme.TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(lot.address, fontSize = 12.sp, color = CaviraTheme.TextSecondary)
                        Text("${lot.feePerHour}  •  ${lot.distanceKm} km", fontSize = 12.sp, color = CaviraTheme.TextMuted)
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(
                        modifier = Modifier.width(68.dp).background(statusColor.copy(alpha = 0.14f), RoundedCornerShape(12.dp)).border(1.dp, statusColor.copy(alpha = 0.6f), RoundedCornerShape(12.dp)).padding(vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(if (isAvail) "${lot.available}" else "0", fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, color = statusColor)
                        Text(if (isAvail) "空位" else "滿位", fontSize = 10.sp, color = statusColor.copy(alpha = 0.9f))
                    }
                }
            }
        }
    }
}

@Composable
private fun TrafficStudioTab(alerts: List<TrafficAlert>, travelTimes: List<TravelTimeItem>) {
    var subMode by remember { mutableStateOf("事故・施工") }
    val modes = listOf("事故・施工", "全台高快速", "旅行時間試算")

    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            modes.forEach { m -> StudioTogglePill(m, subMode == m, CaviraTheme.AccentCyan) { subMode = m } }
        }

        LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (subMode == "旅行時間試算") {
                items(travelTimes) { tt ->
                    val statusColor = if (tt.status == "順暢") CaviraTheme.AccentEmerald else CaviraTheme.AccentAmber
                    Row(
                        modifier = Modifier.fillMaxWidth().background(CaviraTheme.BgSurface, RoundedCornerShape(16.dp)).border(1.dp, CaviraTheme.BorderSubtle, RoundedCornerShape(16.dp)).padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(tt.route, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = CaviraTheme.TextPrimary)
                        Box(modifier = Modifier.background(statusColor.copy(alpha = 0.14f), RoundedCornerShape(10.dp)).padding(horizontal = 12.dp, vertical = 6.dp)) {
                            Text("${tt.minutes} 分・${tt.status}", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = statusColor)
                        }
                    }
                }
            } else {
                val filteredAlerts = if (subMode == "事故・施工") alerts.filter { it.type == "事故" || it.type == "施工" || it.isSevere } else alerts
                items(filteredAlerts) { alert ->
                    val accent = if (alert.isSevere) CaviraTheme.AccentRose else CaviraTheme.AccentEmerald
                    Row(
                        modifier = Modifier.fillMaxWidth().background(CaviraTheme.BgSurface, RoundedCornerShape(16.dp)).border(1.dp, if (alert.isSevere) accent.copy(alpha = 0.45f) else CaviraTheme.BorderSubtle, RoundedCornerShape(16.dp)).padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Box(modifier = Modifier.background(accent.copy(alpha = 0.18f), RoundedCornerShape(6.dp)).padding(horizontal = 7.dp, vertical = 2.dp)) {
                                    Text(alert.type, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = accent)
                                }
                                Text("${alert.road} ${alert.section}", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = CaviraTheme.TextPrimary)
                            }
                            Text(alert.detail, fontSize = 13.sp, color = CaviraTheme.TextSecondary)
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("${alert.speedKmh}", fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, color = accent)
                            Text("km/h", fontSize = 10.sp, color = CaviraTheme.TextMuted)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MoreStudioTab(
    state: DashboardState,
    allStations: List<RadioStation>,
    currentView: MoreToolView,
    onChangeView: (MoreToolView) -> Unit,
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
    when (currentView) {
        MoreToolView.MENU -> {
            val tools = listOf(
                Triple("網路廣播", "${allStations.size} 台 + 外部匯入", Icons.Default.Radio) to MoreToolView.RADIO,
                Triple("即時影像", "國道 CCTV 路況", Icons.Default.Videocam) to MoreToolView.CCTV,
                Triple("台股財經", "加權 / ETF / 匯率", Icons.Default.ShowChart) to MoreToolView.FINANCE
            )
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                item { Text("延伸工具", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = CaviraTheme.TextSecondary) }
                items(tools.chunked(2)) { pair ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        pair.forEach { (meta, target) ->
                            Column(
                                modifier = Modifier.weight(1f).height(92.dp).background(CaviraTheme.BgSurface, RoundedCornerShape(16.dp)).border(1.dp, CaviraTheme.BorderSubtle, RoundedCornerShape(16.dp)).clickable { onChangeView(target) }.padding(14.dp),
                                verticalArrangement = Arrangement.SpaceBetween
                            ) {
                                Icon(meta.third, contentDescription = null, tint = CaviraTheme.AccentCyan, modifier = Modifier.size(22.dp))
                                Column {
                                    Text(meta.first, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = CaviraTheme.TextPrimary)
                                    Text(meta.second, fontSize = 11.sp, color = CaviraTheme.TextSecondary)
                                }
                            }
                        }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
                item { Spacer(Modifier.height(2.dp)); Text("生活與環境速報", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = CaviraTheme.TextSecondary) }
                items(state.lifeItems) { item ->
                    Row(
                        modifier = Modifier.fillMaxWidth().background(CaviraTheme.BgSurface, RoundedCornerShape(14.dp)).border(1.dp, CaviraTheme.BorderSubtle, RoundedCornerShape(14.dp)).padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(item.title, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = CaviraTheme.TextPrimary)
                            Text(item.subtitle, fontSize = 12.sp, color = CaviraTheme.TextSecondary)
                        }
                        Box(modifier = Modifier.background(CaviraTheme.AccentCyan.copy(alpha = 0.14f), RoundedCornerShape(6.dp)).padding(horizontal = 8.dp, vertical = 3.dp)) {
                            Text(item.tag, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = CaviraTheme.AccentCyan)
                        }
                    }
                }
            }
        }
        MoreToolView.RADIO -> {
            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("← 返回工具選單", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = CaviraTheme.AccentCyan, modifier = Modifier.clickable { onChangeView(MoreToolView.MENU) })
                RadioInlineStudio(allStations, currentStation, isRadioPlaying, isRadioBuffering, radioError, playlistUrl, isSyncingPlaylist, playlistMessage, onPlaylistUrlChange, onImportPlaylist, onClearExternal, onPlayStation, onToggleRadio, onStopRadio)
            }
        }
        MoreToolView.CCTV -> {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                item { Text("← 返回工具選單", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = CaviraTheme.AccentCyan, modifier = Modifier.clickable { onChangeView(MoreToolView.MENU) }) }
                items(state.cctvFeeds.chunked(2)) { pair ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        pair.forEach { feed ->
                            Column(
                                modifier = Modifier.weight(1f).height(98.dp).background(CaviraTheme.BgSurface, RoundedCornerShape(14.dp)).border(1.dp, CaviraTheme.BorderSubtle, RoundedCornerShape(14.dp)).padding(12.dp),
                                verticalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(feed.title, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = CaviraTheme.TextPrimary)
                                Text("${feed.location}・${feed.speedText}", fontSize = 12.sp, color = CaviraTheme.TextSecondary)
                            }
                        }
                    }
                }
            }
        }
        MoreToolView.FINANCE -> {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                item { Text("← 返回工具選單", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = CaviraTheme.AccentCyan, modifier = Modifier.clickable { onChangeView(MoreToolView.MENU) }) }
                items(state.financeItems.chunked(2)) { pair ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        pair.forEach { fin ->
                            val changeColor = if (fin.isUp) CaviraTheme.AccentRose else CaviraTheme.AccentEmerald
                            Column(modifier = Modifier.weight(1f).background(CaviraTheme.BgSurface, RoundedCornerShape(14.dp)).border(1.dp, CaviraTheme.BorderSubtle, RoundedCornerShape(14.dp)).padding(14.dp)) {
                                Text("${fin.name} (${fin.symbol})", fontSize = 12.sp, color = CaviraTheme.TextSecondary)
                                Text(fin.value, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, color = CaviraTheme.TextPrimary)
                                Text(fin.change, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = changeColor)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RadioInlineStudio(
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
    val categories = remember(stations) { listOf("全部") + stations.map { it.category }.distinct() }
    var selectedCategory by remember { mutableStateOf("全部") }
    var showImportBox by remember { mutableStateOf(false) }
    val filteredStations = remember(stations, selectedCategory) {
        if (selectedCategory == "全部") stations else stations.filter { it.category == selectedCategory }
    }

    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Row(modifier = Modifier.weight(1f).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    categories.forEach { cat -> StudioTogglePill(cat, cat == selectedCategory, CaviraTheme.AccentCyan) { selectedCategory = cat } }
                }
                Spacer(Modifier.width(6.dp))
                HeaderActionIcon(Icons.Default.CloudDownload, CaviraTheme.AccentCyan) { showImportBox = !showImportBox }
            }
        }
        if (showImportBox) {
            item {
                Column(Modifier.fillMaxWidth().background(CaviraTheme.BgSurface, RoundedCornerShape(14.dp)).border(1.dp, CaviraTheme.BorderSubtle, RoundedCornerShape(14.dp)).padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = playlistUrl, onValueChange = onPlaylistUrlChange, placeholder = { Text("貼上 .m3u 或 .json 網址", fontSize = 12.sp) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = onImportPlaylist, enabled = !isSyncingPlaylist && playlistUrl.isNotBlank(), modifier = Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = CaviraTheme.AccentBlue)) {
                            Text(if (isSyncingPlaylist) "載入中..." else "匯入清單", fontSize = 12.sp, color = Color.White)
                        }
                        if (stations.any { it.isExternal }) OutlinedButton(onClick = onClearExternal) { Text("清除", fontSize = 12.sp) }
                    }
                    if (playlistMessage != null) Text(playlistMessage, fontSize = 12.sp, color = CaviraTheme.AccentEmerald)
                }
            }
        }
        if (radioError != null) item { Text(radioError, color = CaviraTheme.AccentRose, fontSize = 12.sp) }
        items(filteredStations, key = { it.id }) { st ->
            val isSelected = currentStation?.id == st.id
            val isLive = isSelected && isRadioPlaying
            Row(
                modifier = Modifier.fillMaxWidth().background(if (isSelected) CaviraTheme.BgGlass else CaviraTheme.BgSurface, RoundedCornerShape(14.dp)).border(1.dp, if (isSelected) CaviraTheme.AccentCyan else CaviraTheme.BorderSubtle, RoundedCornerShape(14.dp)).clickable { onPlayStation(st) }.padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(st.name, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = CaviraTheme.TextPrimary)
                    Text("${st.freqOrTag}・${st.category}", fontSize = 11.sp, color = CaviraTheme.TextSecondary)
                }
                if (isSelected && isRadioBuffering) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = CaviraTheme.AccentCyan)
                else if (isSelected) {
                    Row {
                        IconButton(onClick = onToggleRadio) { Icon(if (isLive) Icons.Default.Pause else Icons.Default.PlayArrow, null, tint = Color.White) }
                        IconButton(onClick = onStopRadio) { Icon(Icons.Default.Stop, null, tint = CaviraTheme.AccentRose) }
                    }
                } else {
                    Box(modifier = Modifier.background(CaviraTheme.AccentBlue.copy(alpha = 0.2f), RoundedCornerShape(8.dp)).border(1.dp, CaviraTheme.AccentCyan.copy(alpha = 0.5f), RoundedCornerShape(8.dp)).padding(horizontal = 12.dp, vertical = 5.dp)) {
                        Text("收聽", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = CaviraTheme.AccentCyan)
                    }
                }
            }
        }
    }
}

@Composable
private fun StudioTogglePill(label: String, selected: Boolean, accent: Color, onClick: () -> Unit) {
    Box(
        modifier = Modifier.height(38.dp).background(if (selected) accent.copy(alpha = 0.2f) else CaviraTheme.BgSurface, RoundedCornerShape(12.dp)).border(1.dp, if (selected) accent else CaviraTheme.BorderSubtle, RoundedCornerShape(12.dp)).clickable(onClick = onClick).padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(label, fontSize = 12.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium, color = if (selected) accent else CaviraTheme.TextSecondary, maxLines = 1)
    }
}

@Composable
private fun StudioMiniRadioBar(station: RadioStation, isPlaying: Boolean, isBuffering: Boolean, onToggle: () -> Unit, onStop: () -> Unit, onOpenRadio: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().background(CaviraTheme.BgGlass, RoundedCornerShape(12.dp)).border(1.dp, CaviraTheme.AccentCyan.copy(alpha = 0.45f), RoundedCornerShape(12.dp)).clickable(onClick = onOpenRadio).padding(horizontal = 12.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text("📻 ${station.name}・" + when { isBuffering -> "緩衝中"; isPlaying -> "LIVE"; else -> "暫停" }, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = if (isPlaying) CaviraTheme.AccentEmerald else CaviraTheme.AccentAmber, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        Row {
            IconButton(onClick = onToggle, modifier = Modifier.size(32.dp)) { Icon(if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow, null, tint = Color.White, modifier = Modifier.size(18.dp)) }
            IconButton(onClick = onStop, modifier = Modifier.size(32.dp)) { Icon(Icons.Default.Stop, null, tint = CaviraTheme.AccentRose, modifier = Modifier.size(18.dp)) }
        }
    }
}

@Composable
private fun StudioNavAppSwitch(selectedNavApp: NavApp, onSelectNavApp: (NavApp) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().background(CaviraTheme.BgSurface, RoundedCornerShape(12.dp)).border(1.dp, CaviraTheme.BorderSubtle, RoundedCornerShape(12.dp)).padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        NavApp.entries.forEach { app ->
            val selected = app == selectedNavApp
            Box(
                modifier = Modifier.weight(1f).height(34.dp).background(if (selected) Brush.horizontalGradient(listOf(Color(0xFF0284C7), Color(0xFF38BDF8))) else Brush.horizontalGradient(listOf(Color.Transparent, Color.Transparent)), RoundedCornerShape(9.dp)).clickable { onSelectNavApp(app) },
                contentAlignment = Alignment.Center
            ) {
                Text(app.label, fontSize = 12.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium, color = if (selected) Color.White else CaviraTheme.TextSecondary)
            }
        }
    }
}

@Composable
private fun StudioBottomDock(activeTab: MainTab, onTabSelect: (MainTab) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().background(Color(0xFF0D131F), RoundedCornerShape(16.dp)).border(1.dp, CaviraTheme.BorderSubtle, RoundedCornerShape(16.dp)).padding(5.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        MainTab.entries.forEach { tab ->
            val selected = tab == activeTab
            Box(
                modifier = Modifier.weight(1f).height(50.dp).background(if (selected) CaviraTheme.AccentBlue.copy(alpha = 0.25f) else Color.Transparent, RoundedCornerShape(12.dp)).border(1.dp, if (selected) CaviraTheme.AccentCyan.copy(alpha = 0.7f) else Color.Transparent, RoundedCornerShape(12.dp)).clickable { onTabSelect(tab) },
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Icon(tab.icon, contentDescription = tab.label, tint = if (selected) CaviraTheme.AccentCyan else CaviraTheme.TextMuted, modifier = Modifier.size(18.dp))
                    Text(tab.label, fontSize = 10.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium, color = if (selected) CaviraTheme.TextPrimary else CaviraTheme.TextMuted)
                }
            }
        }
    }
}
