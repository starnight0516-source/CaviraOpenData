package com.cavira.opendata.data

import com.cavira.opendata.model.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class OpenDataRepository {

    val builtInStations: List<RadioStation> = listOf(
        // 路況與新聞
        RadioStation("pbs_taipei", "警廣台北總台", "FM 104.9", "路況新聞", "http://stream.pbs.gov.tw:1935/live/TPS/playlist.m3u8"),
        RadioStation("pbs_hsinchu", "警廣新竹台", "FM 94.3", "路況新聞", "http://stream.pbs.gov.tw:1935/live/HC/playlist.m3u8"),
        RadioStation("pbs_taichung", "警廣台中台", "FM 94.5", "路況新聞", "http://stream.pbs.gov.tw:1935/live/TC/playlist.m3u8"),
        RadioStation("pbs_kaohsiung", "警廣高雄台", "FM 93.1", "路況新聞", "http://stream.pbs.gov.tw:1935/live/KS/playlist.m3u8"),
        RadioStation("pbs_hualien", "警廣花蓮台", "FM 94.3", "路況新聞", "http://stream.pbs.gov.tw:1935/live/HL/playlist.m3u8"),
        RadioStation("pbs_taitung", "警廣台東台", "FM 94.3", "路況新聞", "http://stream.pbs.gov.tw:1935/live/TT/playlist.m3u8"),
        RadioStation("pbs_yilan", "警廣宜蘭台", "FM 101.3", "路況新聞", "http://stream.pbs.gov.tw:1935/live/IL/playlist.m3u8"),
        RadioStation("news98", "News 98 新聞網", "FM 98.1", "路況新聞", "http://stream.superfm99-1.com.tw:8555/"),
        RadioStation("bcc_news", "中廣新聞網", "AM 648", "路況新聞", "http://stream.rcs.revma.com/fg12v0x3f2zuv"),
        RadioStation("rti_news", "中央廣播電台", "RTI", "路況新聞", "http://streamak0138.akamaized.net/live0138lh-mbm9/index.m3u8"),

        // 流行與音樂
        RadioStation("icrt", "ICRT", "FM 100.7", "流行音樂", "http://live.leanstream.co/ICRTFM-MP3"),
        RadioStation("kiss_radio", "KISS Radio 大眾廣播", "FM 99.9", "流行音樂", "http://onair.kiss.com.tw:8000/kiss.mp3"),
        RadioStation("ufo", "飛碟聯播網", "FM 92.1", "流行音樂", "http://stream.rcs.revma.com/2478868f2zuv"),
        RadioStation("hitfm_north", "Hit FM 北部", "FM 107.7", "流行音樂", "http://stream.rcs.revma.com/aw9uc2n3f2zuv"),
        RadioStation("hitfm_central", "Hit FM 中部", "FM 91.5", "流行音樂", "http://stream.rcs.revma.com/9w9uc2n3f2zuv"),
        RadioStation("hitfm_south", "Hit FM 南部", "FM 90.1", "流行音樂", "http://stream.rcs.revma.com/7w9uc2n3f2zuv"),
        RadioStation("pop_radio", "POP Radio 台北", "FM 91.7", "流行音樂", "http://stream.rcs.revma.com/em90w4ae2zuv"),
        RadioStation("bcc_i_like", "中廣流行網", "FM 103.3", "流行音樂", "http://stream.rcs.revma.com/7896x4x3f2zuv"),
        RadioStation("city_fm", "City FM 都會音樂", "FM 92.9", "流行音樂", "http://fm929.cityfm.tw:8080/929.mp3"),

        // 在地與台語
        RadioStation("ic_975", "竹科廣播 IC 之音", "FM 97.5", "在地台語", "http://live.ichub.com.tw:8000/live"),
        RadioStation("best_radio", "好事聯播網 Best", "FM 98.9", "在地台語", "http://stream.rcs.revma.com/h386998f2zuv"),
        RadioStation("super_fm", "寶島聯播網 大千", "FM 99.1", "在地台語", "http://stream.superfm99-1.com.tw:8554/"),
        RadioStation("formosa", "寶島聯播網 寶島新聲", "FM 98.5", "在地台語", "http://stream.superfm99-1.com.tw:8555/"),
        RadioStation("hakka", "講客廣播電台", "FM 105.9", "在地台語", "http://stream.hakka.gov.tw/live/hakka/playlist.m3u8"),

        // 放鬆與知性
        RadioStation("classical", "愛樂電台", "FM 99.7", "放鬆知性", "https://onair.family977.com.tw:8977/live.mp3"),
        RadioStation("taipei_fm", "臺北廣播電台", "FM 93.1", "放鬆知性", "http://stream.ginnet.cloud/live0130lo-yfbo/_definst_/fm/playlist.m3u8"),
        RadioStation("ner_tw", "教育廣播電台", "FM 101.7", "放鬆知性", "https://cast.ner.gov.tw/1"),
        RadioStation("vhb", "漢聲廣播電台", "FM 106.5", "放鬆知性", "http://stream.rcs.revma.com/51652v3f2zuv"),
        RadioStation("bravo", "Bravo FM", "FM 91.3", "放鬆知性", "http://onair.bravo913.com.tw:8000/live.mp3"),
        RadioStation("gold_fm", "Gold FM 健康", "FM 90.1", "放鬆知性", "http://onair.goldfm.com.tw:8000/live.mp3")
    )

    suspend fun loadDashboardData(district: String = "新竹市北區"): DashboardState = withContext(Dispatchers.IO) {
        val now = SimpleDateFormat("HH:mm:ss", Locale.TAIWAN).format(Date())

        DashboardState(
            env = EnvironmentStatus(
                district = district,
                tempC = 21,
                weatherDesc = "多雲時晴",
                rainProb = 10,
                aqi = 42,
                aqiStatus = "良好",
                pm25 = 8,
                uvIndex = "中量級",
                fuel95 = "32.7",
                usdRate = "33.12",
                jpyRate = "0.205",
                trashTime = "今晚 19:15 清運"
            ),
            alerts = listOf(
                TrafficAlert(
                    road = "國道 1 號",
                    section = "北上 85K 湖口段",
                    status = "車多壅塞",
                    speedKmh = 42,
                    detail = "國道一號北上 85 公里湖口路段有事故排除中，回堵約 3 公里，建議改走台 1 線。",
                    isSevere = true
                ),
                TrafficAlert(
                    road = "國道 3 號",
                    section = "南下 79K 關西段",
                    status = "順暢",
                    speedKmh = 96,
                    detail = "國道三號關西路段車流順暢，平均時速 96 公里。",
                    isSevere = false
                )
            ),
            chargers = listOf(
                ChargerStation("國道湖口服務區 (北向)", "CCS1 4/6・CCS2 2/4", 6, 10, 2.5, 180, "$9.5/度", 24.8726, 121.0315),
                ChargerStation("竹北喜來登超充站", "CCS1 2/2・CCS2 1/2", 3, 4, 3.5, 120, "$8.8/度", 24.8211, 121.0229),
                ChargerStation("新竹大遠百地下充電站", "CCS1 1/2・TPC 1/2", 2, 4, 1.9, 60, "$7.5/度", 24.8016, 120.9648),
                ChargerStation("新竹科學園區科技生活館", "CCS1 2/4・CCS2 2/2", 4, 6, 6.2, 180, "$9.0/度", 24.7819, 121.0063)
            ),
            parkingLots = listOf(
                ParkingLot("新竹市文化局地下停車場", 248, 350, "$30/hr", 0.8, 24.8152, 120.9693),
                ParkingLot("府後地下停車場", 42, 180, "$40/hr", 1.2, 24.8078, 120.9698),
                ParkingLot("新竹火車站前廣場", 0, 120, "$50/hr", 1.6, 24.8019, 120.9716),
                ParkingLot("巨城購物中心停車場", 186, 1200, "$60/hr", 2.1, 24.8099, 120.9749)
            ),
            travelTimes = listOf(
                TravelTimeItem("台北 ⇄ 新竹", 52, "順暢"),
                TravelTimeItem("新竹 ⇄ 台中", 66, "車多"),
                TravelTimeItem("新竹 ⇄ 桃園機場", 38, "順暢"),
                TravelTimeItem("台中 ⇄ 高雄", 118, "順暢")
            ),
            cctvFeeds = listOf(
                CctvFeed("n1_hukou", "國1 湖口 84.5K", "北上車道", "42 km/h", "壅塞", "https://cctv.freeway.gov.tw"),
                CctvFeed("n1_zhubei", "國1 竹北 91.2K", "雙向車道", "86 km/h", "順暢", "https://cctv.freeway.gov.tw"),
                CctvFeed("p68_hsinchu", "台68 新竹一", "往竹東", "78 km/h", "順暢", "https://thb.gov.tw"),
                CctvFeed("hehuanshan", "合歡山武嶺", "標高 3275m", "8°C 起霧", "管制中", "https://www.opendata.vip")
            ),
            financeItems = listOf(
                FinanceItem("TAIEX", "台股加權", "22,854.21", "+142.50", true),
                FinanceItem("2330", "台積電", "1,025", "+15", true),
                FinanceItem("2308", "台達電", "398.5", "+6.5", true),
                FinanceItem("0050", "元大台灣50", "194.2", "+1.8", true),
                FinanceItem("2356", "英業達", "51.8", "-0.4", false),
                FinanceItem("2408", "南亞科", "44.2", "+0.6", true)
            ),
            lifeItems = listOf(
                LifeEventItem("登山氣象", "合歡山 / 玉山即時天氣", "8°C 陰・降雨 20%・雪季管制注意", "戶外"),
                LifeEventItem("露營推薦", "五峰 / 尖石高海拔露營場", "假日仍有營位・夜間低溫 11°C", "車宿"),
                LifeEventItem("涼適點補給", "附近冷氣 / 飲水 / 廁所補給點", "距離 5 處內可免費使用", "補給"),
                LifeEventItem("週末藝文", "新竹巨城週末市集與展演", "週六日 11:00 - 20:00", "活動")
            ),
            radioStations = builtInStations,
            lastUpdated = now,
            isLiveApiConnected = false
        )
    }

    suspend fun fetchExternalStations(urlString: String): Result<List<RadioStation>> = withContext(Dispatchers.IO) {
        runCatching {
            val conn = (URL(urlString.trim()).openConnection() as HttpURLConnection).apply {
                connectTimeout = 8000
                readTimeout = 10000
                requestMethod = "GET"
            }
            val code = conn.responseCode
            if (code !in 200..299) error("HTTP $code")
            val body = BufferedReader(InputStreamReader(conn.inputStream, Charsets.UTF_8)).use { it.readText() }
            conn.disconnect()

            val parsed = if (body.trimStart().startsWith("[")) {
                parseJsonStations(body)
            } else {
                parseM3uStations(body)
            }
            if (parsed.isEmpty()) error("清單格式無法解析或無有效電台")
            parsed
        }
    }

    private fun parseJsonStations(jsonText: String): List<RadioStation> {
        val arr = JSONArray(jsonText)
        val result = mutableListOf<RadioStation>()
        for (i in 0 until arr.length()) {
            val obj = arr.getJSONObject(i)
            val name = obj.optString("name")
            val streamUrl = obj.optString("url", obj.optString("streamUrl"))
            if (name.isBlank() || streamUrl.isBlank()) continue
            val freq = obj.optString("freq", obj.optString("freqOrTag", "線上清單"))
            val category = obj.optString("category", "外部清單")
            result.add(
                RadioStation(
                    id = "ext_$i",
                    name = name,
                    freqOrTag = freq,
                    category = category,
                    streamUrl = streamUrl,
                    isExternal = true
                )
            )
        }
        return result
    }

    private fun parseM3uStations(m3uText: String): List<RadioStation> {
        val lines = m3uText.lines().map { it.trim() }.filter { it.isNotEmpty() }
        val result = mutableListOf<RadioStation>()
        var pendingName = ""
        var pendingGroup = "外部清單"
        val groupRegex = Regex("group-title=\"([^\"]+)\"")
        lines.forEachIndexed { idx, line ->
            if (line.startsWith("#EXTINF")) {
                val groupMatch = groupRegex.find(line)
                pendingGroup = groupMatch?.groupValues?.get(1)?.ifBlank { "外部清單" } ?: "外部清單"
                pendingName = line.substringAfterLast(",").trim()
            } else if (line.startsWith("http://") || line.startsWith("https://")) {
                val stationName = pendingName.ifBlank { "電台 #${result.size + 1}" }
                result.add(
                    RadioStation(
                        id = "m3u_$idx",
                        name = stationName,
                        freqOrTag = "M3U",
                        category = pendingGroup,
                        streamUrl = line,
                        isExternal = true
                    )
                )
                pendingName = ""
            }
        }
        return result
    }
}
