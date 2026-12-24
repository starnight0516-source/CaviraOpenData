package com.cavira.opendata.ui

import android.annotation.SuppressLint
import android.webkit.WebView
import android.webkit.WebViewClient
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
import androidx.compose.ui.viewinterop.AndroidView
import com.cavira.opendata.NavApp
import com.cavira.opendata.data.OpenDataRepository
import com.cavira.opendata.data.TaiwanTownships
import com.cavira.opendata.model.*
import kotlinx.coroutines.launch
import kotlin.math.sin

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
    CCTV("影像", Icons.Default.Videocam),
    WEATHER("天氣", Icons.Default.WbSunny),
    MORE("更多", Icons.Default.Apps)
}

enum class MoreToolView {
    MENU,
    RADIO,
    FINANCE
}

private enum class WeatherScene {
    SUNNY,
    CLOUDY,
    RAINY,
    NIGHT
}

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
    currentTownship: String,
    isManualLocation: Boolean,
    currentLat: Double,
    currentLng: Double,
    onSelectTownship: (String, String) -> Unit,
    onResetToGps: () -> Unit,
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
    var activeTab by remember { mutableStateOf(MainTab.TRAFFIC) }
    var moreToolView by remember { mutableStateOf(MoreToolView.MENU) }
    var showCwaDialog by remember { mutableStateOf(false) }
    var showTownshipPicker by remember { mutableStateOf(false) }
    var keyDraft by remember(cwaApiKey) { mutableStateOf(cwaApiKey) }

    var customStations by remember { mutableStateOf<List<RadioStation>>(emptyList()) }
    var playlistUrl by remember { mutableStateOf("") }
    var isSyncingPlaylist by remember { mutableStateOf(false) }
    var playlistMessage by remember { mutableStateOf<String?>(null) }

    // 支援改查其他地點的查詢座標/縣市覆寫（null 代表嚴格依目前定位）
    var overrideQuery by remember { mutableStateOf<PlaceSearchResult?>(null) }
    val effectiveLat = overrideQuery?.lat ?: currentLat
    val effectiveLng = overrideQuery?.lng ?: currentLng
    val effectiveCounty = overrideQuery?.let { p ->
        when {
            p.address.contains("新竹縣") || p.name.contains("竹北") || p.name.contains("湖口") -> "新竹縣"
            p.address.contains("新竹市") || p.name.contains("巨城") || p.name.contains("科學園區") -> "新竹市"
            p.address.contains("臺南") || p.address.contains("台南") || p.name.contains("安平") -> "臺南市"
            p.address.contains("臺中") || p.address.contains("台中") -> "臺中市"
            p.address.contains("高雄") -> "高雄市"
            p.address.contains("桃園") -> "桃園市"
            p.address.contains("臺北") || p.address.contains("台北") -> "臺北市"
            else -> currentCounty
        }
    } ?: currentCounty
    val effectiveTownship = overrideQuery?.name ?: currentTownship
    val effectiveDistrict = if (overrideQuery != null) "查：${overrideQuery!!.name}" else currentDistrict

    LaunchedEffect(effectiveDistrict, effectiveCounty, effectiveTownship, effectiveLat, effectiveLng, cwaApiKey) {
        state = repository.loadDashboardData(
            district = effectiveDistrict,
            county = effectiveCounty,
            township = effectiveTownship,
            lat = effectiveLat,
            lng = effectiveLng,
            cwaApiKey = cwaApiKey,
            forceTdxRefresh = false
        )
    }

    if (showTownshipPicker) {
        var pickerCounty by remember(currentCounty) {
            mutableStateOf(TaiwanTownships.allCounties.firstOrNull { currentCounty.contains(it.take(2)) } ?: "新竹市")
        }
        AlertDialog(
            onDismissRequest = { showTownshipPicker = false },
            containerColor = CaviraTheme.BgElevated,
            title = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("選擇縣市與鄉鎮", color = CaviraTheme.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                    TextButton(onClick = {
                        onResetToGps()
                        showTownshipPicker = false
                    }) {
                        Text("自動定位", color = CaviraTheme.AccentEmerald, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    }
                }
            },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("1. 選擇縣市", fontSize = 15.sp, color = CaviraTheme.TextSecondary)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        TaiwanTownships.allCounties.forEach { c ->
                            val selected = c == pickerCounty
                            Box(
                                modifier = Modifier
                                    .background(
                                        if (selected) CaviraTheme.AccentBlue else CaviraTheme.BgSurface,
                                        RoundedCornerShape(10.dp)
                                    )
                                    .border(
                                        1.dp,
                                        if (selected) CaviraTheme.AccentCyan else CaviraTheme.BorderSubtle,
                                        RoundedCornerShape(10.dp)
                                    )
                                    .clickable { pickerCounty = c }
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    c,
                                    fontSize = 16.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                    color = Color.White
                                )
                            }
                        }
                    }
                    Text("2. 選擇鄉鎮市區（$pickerCounty）", fontSize = 15.sp, color = CaviraTheme.TextSecondary)
                    val towns = TaiwanTownships.townshipsByCounty[pickerCounty] ?: emptyList()
                    LazyColumn(
                        modifier = Modifier.heightIn(max = 260.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(towns.chunked(3)) { rowTowns ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                rowTowns.forEach { t ->
                                    val isCur = (pickerCounty == currentCounty && t == currentTownship)
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .background(
                                                if (isCur) CaviraTheme.AccentCyan.copy(alpha = 0.25f) else CaviraTheme.BgSurface,
                                                RoundedCornerShape(10.dp)
                                            )
                                            .border(
                                                1.dp,
                                                if (isCur) CaviraTheme.AccentCyan else CaviraTheme.BorderSubtle,
                                                RoundedCornerShape(10.dp)
                                            )
                                            .clickable {
                                                onSelectTownship(pickerCounty, t)
                                                showTownshipPicker = false
                                            }
                                            .padding(vertical = 9.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            t,
                                            fontSize = 16.sp,
                                            fontWeight = if (isCur) FontWeight.Bold else FontWeight.Normal,
                                            color = if (isCur) CaviraTheme.AccentCyan else Color.White,
                                            maxLines = 1
                                        )
                                    }
                                }
                                repeat(3 - rowTowns.size) { Spacer(Modifier.weight(1f)) }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showTownshipPicker = false }) {
                    Text("關閉", color = CaviraTheme.TextSecondary)
                }
            }
        )
    }

    if (showCwaDialog) {
        AlertDialog(
            onDismissRequest = { showCwaDialog = false },
            containerColor = CaviraTheme.BgElevated,
            title = { Text("中央氣象署 CWA 授權碼", color = CaviraTheme.TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("已內建預設授權碼，如需更換可於下方修改。", color = CaviraTheme.TextSecondary, fontSize = 17.sp)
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
                    onClick = {
                        onSaveCwaKey(keyDraft)
                        showCwaDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CaviraTheme.AccentBlue)
                ) {
                    Text("儲存並更新", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showCwaDialog = false }) {
                    Text("取消", color = CaviraTheme.TextSecondary)
                }
            }
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF0C1220), CaviraTheme.BgDeep)))
            .navigationBarsPadding()
            .imePadding()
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
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StudioHeaderBar(
                    env = currentState.env,
                    lastUpdated = currentState.lastUpdated,
                    isManualLocation = isManualLocation,
                    onOpenTownshipPicker = { showTownshipPicker = true },
                    onOpenCwaDialog = { showCwaDialog = true },
                    onRefresh = {
                        onRefreshLocation()
                        scope.launch {
                            state = repository.loadDashboardData(
                                district = effectiveDistrict,
                                county = effectiveCounty,
                                township = effectiveTownship,
                                lat = effectiveLat,
                                lng = effectiveLng,
                                cwaApiKey = cwaApiKey,
                                forceTdxRefresh = true
                            )
                        }
                    }
                )
                Box(Modifier.weight(1f)) {
                    when (activeTab) {
                        MainTab.NAV_SEARCH -> PlaceSearchStudioTab(
                            repository = repository,
                            selectedNavApp = selectedNavApp,
                            currentLat = effectiveLat,
                            currentLng = effectiveLng,
                            tempC = currentState.env.tempC,
                            chargers = currentState.chargers,
                            onNavigate = onNavigate,
                            onSetQueryPlace = { overrideQuery = it }
                        )
                        MainTab.CHARGING -> ChargingStudioTab(
                            chargers = currentState.chargers,
                            countyName = currentState.env.county,
                            overridePlace = overrideQuery,
                            onSelectPlace = { overrideQuery = it },
                            onResetToGps = { overrideQuery = null },
                            onNavigate = onNavigate
                        )
                        MainTab.PARKING -> ParkingStudioTab(
                            lots = currentState.parkingLots,
                            countyName = currentState.env.county,
                            overridePlace = overrideQuery,
                            onSelectPlace = { overrideQuery = it },
                            onResetToGps = { overrideQuery = null },
                            onNavigate = onNavigate
                        )
                        MainTab.TRAFFIC -> Traffic1968StyleTab(currentState.roadSections, currentState.travelTimes, currentState.tdxStatusText)
                        MainTab.CCTV -> LiveCctvWallTab(currentState.cctvFeeds, currentState.tdxStatusText)
                        MainTab.WEATHER -> WeatherIosAnimatedTab(
                            env = currentState.env,
                            isManualLocation = isManualLocation,
                            onOpenTownshipPicker = { showTownshipPicker = true },
                            onResetToGps = onResetToGps,
                            onOpenCwaDialog = { showCwaDialog = true }
                        )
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
                                            .onSuccess {
                                                customStations = it
                                                playlistMessage = "已成功匯入 ${it.size} 個外部電台"
                                            }
                                            .onFailure {
                                                playlistMessage = "匯入失敗：${it.localizedMessage ?: "請確認網址"}"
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
                StudioNavAppSwitch(selectedNavApp, onSelectNavApp)
                StudioBottomDock(activeTab) { selectedTab ->
                    activeTab = selectedTab
                    if (selectedTab == MainTab.MORE) {
                        moreToolView = MoreToolView.MENU
                    }
                }
            }
        }
    }
}

@Composable
private fun ParkingStudioTab(
    lots: List<ParkingLot>,
    countyName: String,
    overridePlace: PlaceSearchResult?,
    onSelectPlace: (PlaceSearchResult) -> Unit,
    onResetToGps: () -> Unit,
    onNavigate: (Double, Double, String) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var onlyAvailable by remember { mutableStateOf(false) }
    var radiusKm by remember { mutableStateOf(5.0) } // 預設 5km，可切換 3km / 5km / 全縣市(999.0)
    val filtered = remember(lots, searchQuery, onlyAvailable, radiusKm) {
        lots.filter {
            it.distanceKm <= radiusKm &&
                (!onlyAvailable || it.available > 0) &&
                (searchQuery.isBlank() || it.name.contains(searchQuery, true) || it.address.contains(searchQuery, true))
        }
    }
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("搜尋 $countyName 停車場", fontSize = 16.sp, color = CaviraTheme.TextMuted) },
                singleLine = true,
                modifier = Modifier
                    .weight(1f)
                    .height(64.dp),
                shape = RoundedCornerShape(12.dp)
            )
            StudioTogglePill("只看有位", onlyAvailable, CaviraTheme.AccentEmerald) {
                onlyAvailable = !onlyAvailable
            }
        }
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            StudioTogglePill(if (overridePlace == null) "📍目前定位" else "📍回定位", overridePlace == null, CaviraTheme.AccentEmerald) { onResetToGps() }
            listOf(
                PlaceSearchResult("竹北高鐵", "新竹縣竹北市", 24.8084, 121.0402),
                PlaceSearchResult("新竹巨城", "新竹市東區", 24.8099, 120.9749),
                PlaceSearchResult("台南安平", "臺南市安平區", 22.9985, 120.1636)
            ).forEach { spot ->
                StudioTogglePill("改查:${spot.name}", overridePlace?.name == spot.name, CaviraTheme.AccentCyan) { onSelectPlace(spot) }
            }
            listOf(3.0 to "3 km內", 5.0 to "5 km內", 999.0 to "全$countyName").forEach { (r, label) ->
                StudioTogglePill(label, radiusKm == r, CaviraTheme.AccentAmber) { radiusKm = r }
            }
        }
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (filtered.isEmpty()) {
                item {
                    Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                        Text("目前範圍內無 TDX 即時停車場資料，請放寬距離或點右上角重整", fontSize = 18.sp, color = CaviraTheme.TextSecondary)
                    }
                }
            }
            items(filtered) { lot ->
                val isAvail = lot.available > 0
                val statusColor = if (isAvail) CaviraTheme.AccentEmerald else CaviraTheme.AccentRose
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(CaviraTheme.BgSurface, RoundedCornerShape(14.dp))
                        .border(1.dp, CaviraTheme.BorderSubtle, RoundedCornerShape(14.dp))
                        .clickable { onNavigate(lot.lat, lot.lng, lot.name) }
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                lot.name,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                color = CaviraTheme.TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (lot.isLive) {
                                Box(
                                    modifier = Modifier
                                        .background(CaviraTheme.AccentEmerald.copy(alpha = 0.2f), RoundedCornerShape(5.dp))
                                        .padding(horizontal = 5.dp, vertical = 1.dp)
                                ) {
                                    Text("TDX即時", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = CaviraTheme.AccentEmerald)
                                }
                            }
                        }
                        Text(
                            "${lot.address} • ${lot.distanceKm} km",
                            fontSize = 15.sp,
                            color = CaviraTheme.TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            lot.feePerHour,
                            fontSize = 14.sp,
                            color = CaviraTheme.TextMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .background(statusColor.copy(alpha = 0.14f), RoundedCornerShape(10.dp))
                            .border(1.dp, statusColor.copy(alpha = 0.6f), RoundedCornerShape(10.dp))
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text(
                            if (lot.total > 0) "${lot.available}/${lot.total}" else if (isAvail) "${lot.available} 空" else "滿位",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = statusColor
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun Traffic1968StyleTab(
    sections: List<RoadSection1968>,
    travelTimes: List<TravelTimeItem>,
    tdxStatus: String
) {
    var category by remember { mutableStateOf("國道") }
    var subFilter by remember { mutableStateOf("全部") }
    val cats = listOf("國道", "省道", "縣市", "旅行時間")
    val subOptions = remember(sections, category) {
        if (category == "旅行時間") emptyList()
        else listOf("全部") + sections.filter { it.roadGroup == category }.map { it.subGroup }.distinct()
    }

    fun speedColor(spd: Int): Color = when {
        spd >= 80 -> Color(0xFF22C55E)
        spd >= 60 -> Color(0xFFFACC15)
        spd >= 40 -> Color(0xFFF97316)
        else -> Color(0xFFEF4444)
    }

    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                cats.forEach { c ->
                    StudioTogglePill(c, category == c, CaviraTheme.AccentCyan) {
                        category = c
                        subFilter = "全部"
                    }
                }
            }
            Text(
                if (tdxStatus.contains("Live")) "TDX 8分快取" else "備援",
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = if (tdxStatus.contains("Live")) CaviraTheme.AccentEmerald else CaviraTheme.TextMuted
            )
        }
        if (subOptions.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                subOptions.forEach { sub ->
                    val selected = subFilter == sub
                    Box(
                        modifier = Modifier
                            .background(
                                if (selected) CaviraTheme.AccentEmerald.copy(alpha = 0.22f) else Color(0xFF0E1624),
                                RoundedCornerShape(8.dp)
                            )
                            .border(
                                1.dp,
                                if (selected) CaviraTheme.AccentEmerald else CaviraTheme.BorderSubtle,
                                RoundedCornerShape(8.dp)
                            )
                            .clickable { subFilter = sub }
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            sub,
                            fontSize = 15.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                            color = if (selected) CaviraTheme.AccentEmerald else CaviraTheme.TextSecondary
                        )
                    }
                }
            }
        }
        if (category == "旅行時間") {
            LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(travelTimes) { tt ->
                    val color = if (tt.status == "順暢") CaviraTheme.AccentEmerald else CaviraTheme.AccentAmber
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(CaviraTheme.BgSurface, RoundedCornerShape(14.dp))
                            .border(1.dp, CaviraTheme.BorderSubtle, RoundedCornerShape(14.dp))
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(tt.route, fontSize = 19.sp, fontWeight = FontWeight.Bold, color = CaviraTheme.TextPrimary)
                        Box(
                            modifier = Modifier
                                .background(color.copy(alpha = 0.16f), RoundedCornerShape(8.dp))
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            Text("${tt.minutes} 分・${tt.status}", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = color)
                        }
                    }
                }
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF0E1624), RoundedCornerShape(10.dp))
                    .border(1.dp, CaviraTheme.BorderSubtle, RoundedCornerShape(10.dp))
                    .padding(horizontal = 12.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("北上 / 東向", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = CaviraTheme.TextSecondary, modifier = Modifier.width(96.dp))
                Text("路段與里程", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = CaviraTheme.TextSecondary, modifier = Modifier.weight(1f), maxLines = 1)
                Text("南下 / 西向", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = CaviraTheme.TextSecondary, modifier = Modifier.width(96.dp))
            }
            val filtered = remember(sections, category, subFilter) {
                sections.filter { it.roadGroup == category && (subFilter == "全部" || it.subGroup == subFilter) }
            }
            LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items(filtered) { sec ->
                    val nCol = speedColor(sec.northSpeed)
                    val sCol = speedColor(sec.southSpeed)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(CaviraTheme.BgSurface, RoundedCornerShape(14.dp))
                            .border(
                                1.dp,
                                if (sec.eventNote.isNotEmpty()) CaviraTheme.AccentAmber.copy(alpha = 0.5f) else CaviraTheme.BorderSubtle,
                                RoundedCornerShape(14.dp)
                            )
                            .padding(horizontal = 10.dp, vertical = 9.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .width(92.dp)
                                    .background(nCol.copy(alpha = 0.18f), RoundedCornerShape(10.dp))
                                    .border(1.dp, nCol.copy(alpha = 0.7f), RoundedCornerShape(10.dp))
                                    .padding(vertical = 6.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("${sec.northSpeed} km", fontSize = 17.sp, fontWeight = FontWeight.ExtraBold, color = nCol)
                            }
                            Spacer(Modifier.width(8.dp))
                            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(sec.roadName, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = CaviraTheme.AccentCyan)
                                Text(sec.sectionName, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = CaviraTheme.TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(sec.kmRange, fontSize = 14.sp, color = CaviraTheme.TextMuted)
                            }
                            Spacer(Modifier.width(8.dp))
                            Box(
                                modifier = Modifier
                                    .width(92.dp)
                                    .background(sCol.copy(alpha = 0.18f), RoundedCornerShape(10.dp))
                                    .border(1.dp, sCol.copy(alpha = 0.7f), RoundedCornerShape(10.dp))
                                    .padding(vertical = 6.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("${sec.southSpeed} km", fontSize = 17.sp, fontWeight = FontWeight.ExtraBold, color = sCol)
                            }
                        }
                        if (sec.eventNote.isNotEmpty()) {
                            Text("⚠ ${sec.eventNote}", fontSize = 15.sp, color = CaviraTheme.AccentAmber, modifier = Modifier.padding(horizontal = 4.dp))
                        }
                    }
                }
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun LiveCctvWallTab(feeds: List<CctvFeed>, tdxStatus: String) {
    var category by remember { mutableStateOf("國道") }
    var subFilter by remember { mutableStateOf("全部") }
    val cats = listOf("國道", "省道", "縣市")
    var selectedCam by remember { mutableStateOf<CctvFeed?>(feeds.firstOrNull()) }
    val subOptions = remember(feeds, category) {
        listOf("全部") + feeds.filter { it.category == category }.map { it.subGroup }.distinct()
    }
    val filtered = remember(feeds, category, subFilter) {
        feeds.filter { it.category == category && (subFilter == "全部" || it.subGroup == subFilter) }
    }

    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                cats.forEach { c ->
                    StudioTogglePill(c, category == c, CaviraTheme.AccentCyan) {
                        category = c
                        subFilter = "全部"
                        selectedCam = feeds.firstOrNull { it.category == c }
                    }
                }
            }
            Text(
                if (tdxStatus.contains("Live")) "TDX LIVE" else "公開鏡頭",
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = if (tdxStatus.contains("Live")) CaviraTheme.AccentEmerald else CaviraTheme.TextMuted
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            subOptions.forEach { sub ->
                val selected = subFilter == sub
                Box(
                    modifier = Modifier
                        .background(
                            if (selected) CaviraTheme.AccentEmerald.copy(alpha = 0.22f) else Color(0xFF0E1624),
                            RoundedCornerShape(8.dp)
                        )
                        .border(
                            1.dp,
                            if (selected) CaviraTheme.AccentEmerald else CaviraTheme.BorderSubtle,
                            RoundedCornerShape(8.dp)
                        )
                        .clickable {
                            subFilter = sub
                            selectedCam = feeds.firstOrNull { it.category == category && (sub == "全部" || it.subGroup == sub) }
                        }
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        sub,
                        fontSize = 15.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                        color = if (selected) CaviraTheme.AccentEmerald else CaviraTheme.TextSecondary
                    )
                }
            }
        }
        val activeCam = selectedCam ?: filtered.firstOrNull()
        if (activeCam != null) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(180.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color.Black)
                    .border(1.dp, CaviraTheme.AccentCyan.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF0E1624))
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "● LIVE  ${activeCam.title}（${activeCam.location}）",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = CaviraTheme.AccentEmerald,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(activeCam.speedText, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = CaviraTheme.AccentCyan)
                }
                val html = remember(activeCam.streamUrl) {
                    """<html><body style="margin:0;padding:0;background:#000;display:flex;align-items:center;justify-content:center;width:100vw;height:100vh;overflow:hidden;"><img src="${activeCam.streamUrl}" style="width:100%;height:100%;object-fit:contain;" /></body></html>"""
                }
                AndroidView(
                    factory = { ctx ->
                        WebView(ctx).apply {
                            webViewClient = WebViewClient()
                            settings.javaScriptEnabled = true
                            settings.loadWithOverviewMode = true
                            settings.useWideViewPort = true
                            setBackgroundColor(android.graphics.Color.BLACK)
                            loadDataWithBaseURL(null, html, "text/html", "UTF-8", null)
                        }
                    },
                    modifier = Modifier.fillMaxSize(),
                    update = { webView ->
                        webView.loadDataWithBaseURL(null, html, "text/html", "UTF-8", null)
                    }
                )
            }
        }
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items(filtered, key = { it.id }) { cam ->
                val isPlaying = activeCam?.id == cam.id
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(if (isPlaying) CaviraTheme.BgGlass else CaviraTheme.BgSurface, RoundedCornerShape(12.dp))
                        .border(1.dp, if (isPlaying) CaviraTheme.AccentCyan else CaviraTheme.BorderSubtle, RoundedCornerShape(12.dp))
                        .clickable { selectedCam = cam }
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(cam.title, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = CaviraTheme.TextPrimary)
                        Text("${cam.location}・${cam.speedText}", fontSize = 15.sp, color = CaviraTheme.TextSecondary)
                    }
                    Box(
                        modifier = Modifier
                            .background(if (isPlaying) CaviraTheme.AccentEmerald.copy(alpha = 0.2f) else CaviraTheme.BgElevated, RoundedCornerShape(8.dp))
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            if (isPlaying) "播放中" else "切換",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isPlaying) CaviraTheme.AccentEmerald else CaviraTheme.AccentCyan
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WeatherIosAnimatedTab(
    env: EnvironmentStatus,
    isManualLocation: Boolean,
    onOpenTownshipPicker: () -> Unit,
    onResetToGps: () -> Unit,
    onOpenCwaDialog: () -> Unit
) {
    val autoScene = remember(env.weatherDesc, env.rainProb) {
        val hour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
        when {
            env.weatherDesc.contains("雨") || env.rainProb >= 60 -> WeatherScene.RAINY
            hour >= 18 || hour < 6 -> WeatherScene.NIGHT
            env.weatherDesc.contains("晴") -> WeatherScene.SUNNY
            else -> WeatherScene.CLOUDY
        }
    }
    var sceneOverride by remember { mutableStateOf<WeatherScene?>(null) }
    val activeScene = sceneOverride ?: autoScene
    val inf = rememberInfiniteTransition(label = "weather_anim")
    val animProgress by inf.animateFloat(0f, 1f, infiniteRepeatable(tween(8000, easing = LinearEasing), RepeatMode.Restart), label = "p")
    val twinkle by inf.animateFloat(0.25f, 1f, infiniteRepeatable(tween(2200, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "t")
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
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            when (activeScene) {
                WeatherScene.SUNNY -> {
                    val pulse = 1f + 0.08f * sin(animProgress * 2 * Math.PI).toFloat()
                    drawCircle(
                        Brush.radialGradient(
                            listOf(Color(0x99FFF7CC), Color(0x33FFD54F), Color.Transparent),
                            Offset(w * 0.85f, h * 0.14f),
                            w * 0.55f * pulse
                        ),
                        w * 0.55f * pulse,
                        Offset(w * 0.85f, h * 0.14f)
                    )
                    drawCircle(Color(0x66FFFFFF), w * 0.18f, Offset(((animProgress * w * 1.4f) - w * 0.2f), h * 0.22f))
                }
                WeatherScene.CLOUDY -> {
                    for (i in 0..3) {
                        val cx = ((animProgress * (0.6f + i * 0.22f) + i * 0.28f) % 1.35f - 0.18f) * w
                        drawCircle(Color.White.copy(alpha = 0.10f + i * 0.02f), w * (0.24f - i * 0.02f), Offset(cx, h * (0.14f + i * 0.16f)))
                    }
                }
                WeatherScene.RAINY -> {
                    for (i in 0 until 45) {
                        val x = ((i * 73 % 100) / 100f) * w
                        val y = (((i * 37 % 100) / 100f + animProgress * (2.5f + (i % 3))) % 1.15f) * h
                        drawLine(Color(0x88BAE6FD), Offset(x, y), Offset(x - 10f, y + 34f), 2.2f)
                    }
                }
                WeatherScene.NIGHT -> {
                    for (i in 0 until 32) {
                        val sx = ((i * 53 + 17) % 100) / 100f * w
                        val sy = ((i * 29 + 11) % 62) / 100f * h
                        drawCircle(
                            Color.White.copy(alpha = (if (i % 2 == 0) twinkle else (1.15f - twinkle)).coerceIn(0.2f, 0.95f)),
                            if (i % 5 == 0) 3.2f else 1.8f,
                            Offset(sx, sy)
                        )
                    }
                    val moonCenter = Offset(w * 0.80f, h * 0.15f)
                    drawCircle(Brush.radialGradient(listOf(Color(0x55E2E8F0), Color.Transparent), moonCenter, 95f), 95f, moonCenter)
                    drawCircle(Color(0xFFF1F5F9), 26f, moonCenter)
                    drawCircle(Color(0xFF0A1228), 22f, Offset(moonCenter.x + 10f, moonCenter.y - 6f))
                }
            }
        }
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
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
                                    .padding(horizontal = 9.dp, vertical = 4.dp)
                            ) {
                                Text(label, fontSize = 15.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium, color = Color.White)
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (isManualLocation) {
                            Box(
                                modifier = Modifier
                                    .background(Color.Black.copy(alpha = 0.25f), RoundedCornerShape(10.dp))
                                    .clickable(onClick = onResetToGps)
                                    .padding(horizontal = 8.dp, vertical = 5.dp)
                            ) {
                                Text("📍切回定位", fontSize = 14.sp, color = CaviraTheme.AccentEmerald, fontWeight = FontWeight.Bold)
                            }
                        }
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .background(Color.Black.copy(alpha = 0.22f), CircleShape)
                                .clickable(onClick = onOpenCwaDialog),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Tune, "CWA", tint = Color.White, modifier = Modifier.size(22.dp))
                        }
                    }
                }
            }
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 2.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(
                        modifier = Modifier
                            .background(Color.Black.copy(alpha = 0.20f), RoundedCornerShape(14.dp))
                            .border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(14.dp))
                            .clickable(onClick = onOpenTownshipPicker)
                            .padding(horizontal = 14.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(env.district, fontSize = 22.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
                        Icon(Icons.Default.ArrowDropDown, "選擇鄉鎮", tint = Color.White, modifier = Modifier.size(20.dp))
                    }
                    Text("${env.tempC}°", fontSize = 70.sp, fontWeight = FontWeight.Thin, color = Color.White, lineHeight = 74.sp)
                    Text(env.weatherDesc, fontSize = 22.sp, fontWeight = FontWeight.Medium, color = Color.White.copy(alpha = 0.92f))
                    Text("降雨機率 ${env.rainProb}%  •  濕度 ${env.humidityPct}%  •  風速 ${env.windKmh} km/h", fontSize = 16.sp, color = Color.White.copy(alpha = 0.80f))
                }
            }
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color.Black.copy(alpha = 0.24f), RoundedCornerShape(18.dp))
                        .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(18.dp))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("每 3 小時預報", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = Color.White.copy(alpha = 0.78f))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        env.hourlyForecasts.forEach { h ->
                            Column(
                                modifier = Modifier.width(64.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(h.timeLabel, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = Color.White.copy(alpha = 0.85f))
                                Text("${h.tempC}°", fontSize = 23.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
                                Text(h.weatherDesc, fontSize = 14.sp, color = Color.White.copy(alpha = 0.78f), maxLines = 1)
                                Text("${h.rainProb}%", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Color(0xFF7DD3FC))
                            }
                        }
                    }
                }
            }
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    GlassMetricCard(Modifier.weight(1f), "空氣品質 AQI", "${env.aqi} ${env.aqiStatus}", "PM2.5：${env.pm25} μg/m³", aqiColor)
                    GlassMetricCard(Modifier.weight(1f), "降雨與濕度", "${env.rainProb}%", "相對濕度 ${env.humidityPct}%", Color(0xFF7DD3FC))
                }
                Spacer(Modifier.height(10.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color.Black.copy(alpha = 0.24f), RoundedCornerShape(16.dp))
                        .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(16.dp))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(env.forecastSummary, fontSize = 17.sp, color = Color.White)
                    Text("來源：${env.weatherSource}", fontSize = 15.sp, color = Color.White.copy(alpha = 0.65f))
                }
            }
        }
    }
}

@Composable
private fun GlassMetricCard(
    modifier: Modifier,
    title: String,
    value: String,
    subtitle: String,
    accent: Color
) {
    Column(
        modifier = modifier
            .background(Color.Black.copy(alpha = 0.24f), RoundedCornerShape(16.dp))
            .border(1.dp, Color.White.copy(alpha = 0.15f), RoundedCornerShape(16.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(title, fontSize = 15.sp, color = Color.White.copy(alpha = 0.72f))
        Text(value, fontSize = 24.sp, fontWeight = FontWeight.Bold, color = accent, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(subtitle, fontSize = 15.sp, color = Color.White.copy(alpha = 0.78f), maxLines = 1)
    }
}

@Composable
private fun StudioHeaderBar(
    env: EnvironmentStatus,
    lastUpdated: String,
    isManualLocation: Boolean,
    onOpenTownshipPicker: () -> Unit,
    onOpenCwaDialog: () -> Unit,
    onRefresh: () -> Unit
) {
    val aqiColor = when {
        env.aqi <= 50 -> CaviraTheme.AccentEmerald
        env.aqi <= 100 -> CaviraTheme.AccentAmber
        else -> CaviraTheme.AccentRose
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Brush.horizontalGradient(listOf(Color(0xFF131D2E), Color(0xFF0E1624))), RoundedCornerShape(16.dp))
            .border(1.dp, CaviraTheme.BorderSubtle, RoundedCornerShape(16.dp))
            .padding(horizontal = 12.dp, vertical = 9.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .clickable(onClick = onOpenTownshipPicker),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .background(Brush.linearGradient(listOf(Color(0xFF0284C7), Color(0xFF38BDF8))), RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.ElectricCar, null, tint = Color.White, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(9.dp))
            Column {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(env.district, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = CaviraTheme.TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Icon(Icons.Default.ArrowDropDown, null, tint = CaviraTheme.AccentCyan, modifier = Modifier.size(22.dp))
                    Box(
                        modifier = Modifier
                            .background(CaviraTheme.AccentCyan.copy(alpha = 0.16f), RoundedCornerShape(6.dp))
                            .padding(horizontal = 6.dp, vertical = 1.dp)
                    ) {
                        Text("${env.tempC}°C ${env.weatherDesc}", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = CaviraTheme.AccentCyan)
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Box(Modifier.size(6.dp).clip(CircleShape).background(aqiColor))
                    Text("${if (isManualLocation) "手動" else "定位"}・AQI ${env.aqi}・更新 $lastUpdated", fontSize = 14.sp, color = CaviraTheme.TextSecondary, maxLines = 1)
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
    Box(
        modifier = Modifier
            .size(34.dp)
            .background(CaviraTheme.BgElevated, RoundedCornerShape(9.dp))
            .border(1.dp, CaviraTheme.BorderSubtle, RoundedCornerShape(9.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(17.dp))
    }
}

@Composable
private fun PlaceSearchStudioTab(
    repository: OpenDataRepository,
    selectedNavApp: NavApp,
    currentLat: Double,
    currentLng: Double,
    tempC: Int,
    chargers: List<ChargerStation>,
    onNavigate: (Double, Double, String) -> Unit,
    onSetQueryPlace: (PlaceSearchResult) -> Unit = {}
) {
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf("") }
    var isSearching by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var results by remember { mutableStateOf<List<PlaceSearchResult>>(emptyList()) }

    // Foxtron CAVIRA Emerge (82.7 kWh LFP) 雙模式電耗與行程規劃狀態
    var startSocPct by remember { mutableStateOf(90) }
    var selectedDest by remember { mutableStateOf<PlaceSearchResult?>(null) }
    val batteryKwh = 82.7
    val baseKmPerKwh = 5.38 // 日常實測 ~445 km 基準
    val tempFactor = when {
        tempC >= 30 -> 0.92 // 高溫冷氣負載
        tempC <= 14 -> 0.90 // 低溫暖氣負載
        else -> 1.00
    }
    val liveKmPerKwh = baseKmPerKwh * tempFactor
    val liveKwhPer100Km = 100.0 / liveKmPerKwh
    val estTotalRangeKm = (batteryKwh * liveKmPerKwh).toInt()

    fun calcDistKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val r = 6371.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = kotlin.math.sin(dLat / 2) * kotlin.math.sin(dLat / 2) +
            kotlin.math.cos(Math.toRadians(lat1)) * kotlin.math.cos(Math.toRadians(lat2)) *
            kotlin.math.sin(dLon / 2) * kotlin.math.sin(dLon / 2)
        return r * 2 * kotlin.math.asin(kotlin.math.sqrt(a))
    }

    val quickSpots = remember {
        listOf(
            PlaceSearchResult("竹北高鐵站", "新竹縣竹北市高鐵七路", 24.8084, 121.0402),
            PlaceSearchResult("新竹巨城購物中心", "新竹市東區中央路229號", 24.8099, 120.9749),
            PlaceSearchResult("台中麗寶 / 國1沿線", "台中市后里區福容路", 24.3248, 120.6976),
            PlaceSearchResult("安平東東鮮蝦餅", "台南市安平區安平路", 22.9985, 120.1636)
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
            if (found.isEmpty()) errorMsg = "找不到「$q」，請嘗試更完整的地名或地址"
            isSearching = false
        }
    }

    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // 雙模式電耗卡片：沒設導航 -> 只秀即時電耗預估；有設導航 -> 計算抵達 SOC 與充電建議
        val dest = selectedDest
        if (dest == null) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(CaviraTheme.BgSurface, RoundedCornerShape(14.dp))
                    .border(1.dp, CaviraTheme.AccentCyan.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("⚡ CAVIRA 即時電耗預估", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = CaviraTheme.AccentCyan)
                    Text("氣溫 ${tempC}°C", fontSize = 15.sp, color = CaviraTheme.TextSecondary)
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(String.format("%.2f km/kWh", liveKmPerKwh), fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, color = CaviraTheme.AccentEmerald)
                    Text(String.format("%.1f kWh/100km", liveKwhPer100Km), fontSize = 16.sp, color = CaviraTheme.TextPrimary)
                    Text("滿電約 $estTotalRangeKm km", fontSize = 16.sp, color = CaviraTheme.TextSecondary)
                }
                Text("點選下方目的地即可自動試算抵達電量與充電站規劃", fontSize = 14.sp, color = CaviraTheme.TextMuted)
            }
        } else {
            // 路線距離估計係數 1.25（直線距離轉實際公路里程近似值）
            val roadDistKm = (calcDistKm(currentLat, currentLng, dest.lat, dest.lng) * 1.25).coerceAtLeast(1.0)
            val estUseKwh = roadDistKm / liveKmPerKwh
            val estUsePct = (estUseKwh / batteryKwh * 100.0).toInt()
            val arriveSoc = (startSocPct - estUsePct).coerceAtLeast(0)
            val needCharge = arriveSoc <= 20
            val badgeColor = when {
                arriveSoc >= 25 -> CaviraTheme.AccentEmerald
                arriveSoc >= 16 -> CaviraTheme.AccentAmber
                else -> CaviraTheme.AccentRose
            }
            val recCharger = chargers.minByOrNull { calcDistKm(currentLat, currentLng, it.lat, it.lng) }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(CaviraTheme.BgSurface, RoundedCornerShape(14.dp))
                    .border(1.5.dp, badgeColor.copy(alpha = 0.75f), RoundedCornerShape(14.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("行程：${dest.name}", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = CaviraTheme.TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    TextButton(onClick = { selectedDest = null }) { Text("清除行程", fontSize = 14.sp, color = CaviraTheme.TextSecondary) }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("出發 $startSocPct% → 抵達約 $arriveSoc%", fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, color = badgeColor)
                    Text("約 ${roadDistKm.toInt()} km / 耗 ${estUsePct}%", fontSize = 15.sp, color = CaviraTheme.TextSecondary)
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("出發電量：", fontSize = 14.sp, color = CaviraTheme.TextSecondary)
                    listOf(100, 90, 80, 60, 40).forEach { soc ->
                        StudioTogglePill("$soc%", startSocPct == soc, CaviraTheme.AccentCyan) { startSocPct = soc }
                    }
                }
                if (needCharge) {
                    val chargeMsg = if (recCharger != null) {
                        "建議補電：中途停靠「${recCharger.name}」（約 ${recCharger.distanceKm} km），充至 80%（約 20~25 分）"
                    } else {
                        "抵達電量偏低（≤20%），建議先開啟充電分頁尋找沿途快充站"
                    }
                    Text("⚠ $chargeMsg", fontSize = 15.sp, color = CaviraTheme.AccentAmber)
                } else {
                    Text("✓ 電量充足，可直接分屏導航前往目的地", fontSize = 15.sp, color = CaviraTheme.AccentEmerald)
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { onNavigate(dest.lat, dest.lng, dest.name) },
                        modifier = Modifier.weight(1f).height(46.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = CaviraTheme.AccentBlue)
                    ) { Text("導航目的地", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color.White) }
                    if (needCharge && recCharger != null) {
                        Button(
                            onClick = { onNavigate(recCharger.lat, recCharger.lng, recCharger.name) },
                            modifier = Modifier.weight(1f).height(46.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = CaviraTheme.AccentEmerald)
                        ) { Text("導航充電站", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color.Black) }
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("輸入地點或地址（例：台南安平）", fontSize = 16.sp, color = CaviraTheme.TextMuted) },
                leadingIcon = { Icon(Icons.Default.Place, null, tint = CaviraTheme.AccentCyan, modifier = Modifier.size(18.dp)) },
                singleLine = true,
                modifier = Modifier
                    .weight(1f)
                    .height(52.dp),
                shape = RoundedCornerShape(14.dp)
            )
            Button(
                onClick = { doSearch() },
                enabled = !isSearching && query.isNotBlank(),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = CaviraTheme.AccentBlue),
                modifier = Modifier.height(52.dp)
            ) {
                Text(if (isSearching) "搜尋中" else "搜尋", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 17.sp)
            }
        }
        if (errorMsg != null) {
            Text(errorMsg!!, fontSize = 16.sp, color = CaviraTheme.AccentRose, modifier = Modifier.padding(horizontal = 4.dp))
        }
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (results.isNotEmpty()) {
                item { Text("搜尋結果（點選計算電耗並分屏導航）", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = CaviraTheme.TextSecondary) }
                items(results) { place ->
                    PlaceResultRow(place, selectedNavApp) {
                        selectedDest = place
                        onSetQueryPlace(place)
                    }
                }
            } else {
                item { Text("常用快捷地點（點選試算電耗）", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = CaviraTheme.TextSecondary) }
                items(quickSpots) { place -> PlaceResultRow(place, selectedNavApp) { selectedDest = place } }
            }
        }
    }
}

@Composable
private fun PlaceResultRow(place: PlaceSearchResult, selectedNavApp: NavApp, onClick: () -> Unit) {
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
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(place.name, fontSize = 19.sp, fontWeight = FontWeight.Bold, color = CaviraTheme.TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(place.address, fontSize = 16.sp, color = CaviraTheme.TextSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis)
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
                Text("分屏導航", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = CaviraTheme.AccentCyan)
                Text(selectedNavApp.label, fontSize = 14.sp, color = CaviraTheme.TextSecondary)
            }
        }
    }
}

@Composable
private fun ChargingStudioTab(
    chargers: List<ChargerStation>,
    countyName: String,
    overridePlace: PlaceSearchResult?,
    onSelectPlace: (PlaceSearchResult) -> Unit,
    onResetToGps: () -> Unit,
    onNavigate: (Double, Double, String) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var onlyAvailable by remember { mutableStateOf(false) }
    val filtered = remember(chargers, searchQuery, onlyAvailable) {
        chargers.filter {
            (!onlyAvailable || it.available > 0) &&
                (searchQuery.isBlank() || it.name.contains(searchQuery, true) || it.operator.contains(searchQuery, true))
        }
    }
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("搜尋站名、營運商", fontSize = 16.sp, color = CaviraTheme.TextMuted) },
                singleLine = true,
                modifier = Modifier
                    .weight(1f)
                    .height(64.dp),
                shape = RoundedCornerShape(12.dp)
            )
            StudioTogglePill("只看可用", onlyAvailable, CaviraTheme.AccentEmerald) { onlyAvailable = !onlyAvailable }
        }
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            StudioTogglePill(if (overridePlace == null) "📍目前定位" else "📍回定位", overridePlace == null, CaviraTheme.AccentEmerald) { onResetToGps() }
            listOf(
                PlaceSearchResult("竹北高鐵", "新竹縣竹北市", 24.8084, 121.0402),
                PlaceSearchResult("新竹巨城", "新竹市東區", 24.8099, 120.9749),
                PlaceSearchResult("台南安平", "臺南市安平區", 22.9985, 120.1636)
            ).forEach { spot ->
                StudioTogglePill("改查:${spot.name}", overridePlace?.name == spot.name, CaviraTheme.AccentCyan) { onSelectPlace(spot) }
            }
        }
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (filtered.isEmpty()) {
                item {
                    Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                        Text("$countyName 目前無 TDX 充電站資料，可改查其他地點或點右上角重整", fontSize = 18.sp, color = CaviraTheme.TextSecondary)
                    }
                }
            }
            items(filtered) { st ->
                val isAvail = st.available > 0
                val statusColor = if (isAvail) CaviraTheme.AccentEmerald else CaviraTheme.AccentRose
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(CaviraTheme.BgSurface, RoundedCornerShape(14.dp))
                        .border(1.dp, CaviraTheme.BorderSubtle, RoundedCornerShape(14.dp))
                        .clickable { onNavigate(st.lat, st.lng, st.name) }
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("${st.operator}・${st.name}", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = CaviraTheme.TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("${st.powerKw} kW • ${st.feePerKwh} • ${st.distanceKm} km", fontSize = 15.sp, color = CaviraTheme.TextSecondary)
                        Text(st.connectorInfo, fontSize = 15.sp, color = CaviraTheme.TextMuted)
                    }
                    Box(
                        modifier = Modifier
                            .background(statusColor.copy(alpha = 0.14f), RoundedCornerShape(10.dp))
                            .border(1.dp, statusColor.copy(alpha = 0.6f), RoundedCornerShape(10.dp))
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text(if (isAvail) "${st.available}/${st.total}" else "滿槍", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = statusColor)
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
                Triple("台股財經", "加權 / ETF / 匯率", Icons.Default.ShowChart) to MoreToolView.FINANCE
            )
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                item { Text("延伸工具", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = CaviraTheme.TextSecondary) }
                item {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        tools.forEach { (meta, target) ->
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(90.dp)
                                    .background(CaviraTheme.BgSurface, RoundedCornerShape(14.dp))
                                    .border(1.dp, CaviraTheme.BorderSubtle, RoundedCornerShape(14.dp))
                                    .clickable { onChangeView(target) }
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.SpaceBetween
                            ) {
                                Icon(meta.third, null, tint = CaviraTheme.AccentCyan, modifier = Modifier.size(22.dp))
                                Column {
                                    Text(meta.first, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = CaviraTheme.TextPrimary)
                                    Text(meta.second, fontSize = 15.sp, color = CaviraTheme.TextSecondary)
                                }
                            }
                        }
                    }
                }
                item { Text("系統與生活速報", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = CaviraTheme.TextSecondary) }
                items(state.lifeItems) { item ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(CaviraTheme.BgSurface, RoundedCornerShape(12.dp))
                            .border(1.dp, CaviraTheme.BorderSubtle, RoundedCornerShape(12.dp))
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(item.title, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = CaviraTheme.TextPrimary)
                            Text(item.subtitle, fontSize = 15.sp, color = CaviraTheme.TextSecondary)
                        }
                        Text(item.tag, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = CaviraTheme.AccentCyan)
                    }
                }
            }
        }
        MoreToolView.RADIO -> {
            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "← 返回工具選單",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = CaviraTheme.AccentCyan,
                    modifier = Modifier.clickable { onChangeView(MoreToolView.MENU) }
                )
                RadioInlineStudio(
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
            }
        }
        MoreToolView.FINANCE -> {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    Text(
                        "← 返回工具選單",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = CaviraTheme.AccentCyan,
                        modifier = Modifier.clickable { onChangeView(MoreToolView.MENU) }
                    )
                }
                items(state.financeItems.chunked(2)) { pair ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        pair.forEach { fin ->
                            val changeColor = if (fin.isUp) CaviraTheme.AccentRose else CaviraTheme.AccentEmerald
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .background(CaviraTheme.BgSurface, RoundedCornerShape(12.dp))
                                    .border(1.dp, CaviraTheme.BorderSubtle, RoundedCornerShape(12.dp))
                                    .padding(12.dp)
                            ) {
                                Text("${fin.name} (${fin.symbol})", fontSize = 15.sp, color = CaviraTheme.TextSecondary)
                                Text(fin.value, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, color = CaviraTheme.TextPrimary)
                                Text(fin.change, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = changeColor)
                            }
                        }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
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
    LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    categories.forEach { cat ->
                        StudioTogglePill(cat, cat == selectedCategory, CaviraTheme.AccentCyan) {
                            selectedCategory = cat
                        }
                    }
                }
                Spacer(Modifier.width(6.dp))
                HeaderActionIcon(Icons.Default.CloudDownload, CaviraTheme.AccentCyan) {
                    showImportBox = !showImportBox
                }
            }
        }
        if (showImportBox) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(CaviraTheme.BgSurface, RoundedCornerShape(12.dp))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OutlinedTextField(
                        value = playlistUrl,
                        onValueChange = onPlaylistUrlChange,
                        placeholder = { Text("貼上 .m3u 或 .json 網址", fontSize = 16.sp) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Button(
                            onClick = onImportPlaylist,
                            enabled = !isSyncingPlaylist && playlistUrl.isNotBlank(),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(if (isSyncingPlaylist) "載入中..." else "匯入清單", fontSize = 16.sp)
                        }
                        if (stations.any { it.isExternal }) {
                            OutlinedButton(onClick = onClearExternal) {
                                Text("清除", fontSize = 16.sp)
                            }
                        }
                    }
                    if (playlistMessage != null) {
                        Text(playlistMessage, fontSize = 15.sp, color = CaviraTheme.AccentEmerald)
                    }
                }
            }
        }
        if (radioError != null) {
            item { Text(radioError, color = CaviraTheme.AccentRose, fontSize = 15.sp) }
        }
        items(filteredStations, key = { it.id }) { st ->
            val isSelected = currentStation?.id == st.id
            val isLive = isSelected && isRadioPlaying
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(if (isSelected) CaviraTheme.BgGlass else CaviraTheme.BgSurface, RoundedCornerShape(12.dp))
                    .border(1.dp, if (isSelected) CaviraTheme.AccentCyan else CaviraTheme.BorderSubtle, RoundedCornerShape(12.dp))
                    .clickable { onPlayStation(st) }
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(st.name, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = CaviraTheme.TextPrimary)
                    Text("${st.freqOrTag}・${st.category}", fontSize = 15.sp, color = CaviraTheme.TextSecondary)
                }
                if (isSelected && isRadioBuffering) {
                    CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = CaviraTheme.AccentCyan)
                } else if (isSelected) {
                    Row {
                        IconButton(onClick = onToggleRadio) {
                            Icon(if (isLive) Icons.Default.Pause else Icons.Default.PlayArrow, null, tint = Color.White)
                        }
                        IconButton(onClick = onStopRadio) {
                            Icon(Icons.Default.Stop, null, tint = CaviraTheme.AccentRose)
                        }
                    }
                } else {
                    Text("收聽", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = CaviraTheme.AccentCyan)
                }
            }
        }
    }
}

@Composable
private fun StudioTogglePill(
    label: String,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .height(46.dp)
            .background(if (selected) accent.copy(alpha = 0.2f) else CaviraTheme.BgSurface, RoundedCornerShape(10.dp))
            .border(1.dp, if (selected) accent else CaviraTheme.BorderSubtle, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            label,
            fontSize = 16.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) accent else CaviraTheme.TextSecondary,
            maxLines = 1
        )
    }
}

@Composable
private fun StudioMiniRadioBar(
    station: RadioStation,
    isPlaying: Boolean,
    isBuffering: Boolean,
    onToggle: () -> Unit,
    onStop: () -> Unit,
    onOpenRadio: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(CaviraTheme.BgGlass, RoundedCornerShape(10.dp))
            .border(1.dp, CaviraTheme.AccentCyan.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
            .clickable(onClick = onOpenRadio)
            .padding(horizontal = 10.dp, vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            "📻 ${station.name}・" + when {
                isBuffering -> "緩衝中"
                isPlaying -> "LIVE"
                else -> "暫停"
            },
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            color = if (isPlaying) CaviraTheme.AccentEmerald else CaviraTheme.AccentAmber,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Row {
            IconButton(onClick = onToggle, modifier = Modifier.size(28.dp)) {
                Icon(if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow, null, tint = Color.White, modifier = Modifier.size(22.dp))
            }
            IconButton(onClick = onStop, modifier = Modifier.size(28.dp)) {
                Icon(Icons.Default.Stop, null, tint = CaviraTheme.AccentRose, modifier = Modifier.size(22.dp))
            }
        }
    }
}

@Composable
private fun StudioNavAppSwitch(
    selectedNavApp: NavApp,
    onSelectNavApp: (NavApp) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(CaviraTheme.BgSurface, RoundedCornerShape(10.dp))
            .border(1.dp, CaviraTheme.BorderSubtle, RoundedCornerShape(10.dp))
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        NavApp.entries.forEach { app ->
            val selected = app == selectedNavApp
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(46.dp)
                    .background(
                        if (selected) Brush.horizontalGradient(listOf(Color(0xFF0284C7), Color(0xFF38BDF8)))
                        else Brush.horizontalGradient(listOf(Color.Transparent, Color.Transparent)),
                        RoundedCornerShape(8.dp)
                    )
                    .clickable { onSelectNavApp(app) },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    app.label,
                    fontSize = 15.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    color = if (selected) Color.White else CaviraTheme.TextSecondary
                )
            }
        }
    }
}

@Composable
private fun StudioBottomDock(
    activeTab: MainTab,
    onTabSelect: (MainTab) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xFF0D131F), RoundedCornerShape(16.dp))
            .border(1.dp, CaviraTheme.BorderSubtle, RoundedCornerShape(16.dp))
            .horizontalScroll(rememberScrollState())
            .padding(6.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        MainTab.entries.forEach { tab ->
            val selected = tab == activeTab
            Box(
                modifier = Modifier
                    .widthIn(min = 84.dp)
                    .height(66.dp)
                    .background(
                        if (selected) CaviraTheme.AccentBlue.copy(alpha = 0.30f) else CaviraTheme.BgSurface,
                        RoundedCornerShape(12.dp)
                    )
                    .border(
                        1.5.dp,
                        if (selected) CaviraTheme.AccentCyan else CaviraTheme.BorderSubtle,
                        RoundedCornerShape(12.dp)
                    )
                    .clickable { onTabSelect(tab) }
                    .padding(horizontal = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Icon(
                        tab.icon,
                        null,
                        tint = if (selected) CaviraTheme.AccentCyan else CaviraTheme.TextSecondary,
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        tab.label,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (selected) Color.White else CaviraTheme.TextSecondary,
                        maxLines = 1
                    )
                }
            }
        }
    }
}
