package com.cavira.opendata.data

import com.cavira.opendata.model.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.*

class OpenDataRepository {

    private val tdxClient = TdxClient()

    val builtInStations: List<RadioStation> = listOf(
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
        RadioStation("icrt", "ICRT", "FM 100.7", "流行音樂", "http://live.leanstream.co/ICRTFM-MP3"),
        RadioStation("kiss_radio", "KISS Radio 大眾廣播", "FM 99.9", "流行音樂", "http://onair.kiss.com.tw:8000/kiss.mp3"),
        RadioStation("ufo", "飛碟聯播網", "FM 92.1", "流行音樂", "http://stream.rcs.revma.com/2478868f2zuv"),
        RadioStation("hitfm_north", "Hit FM 北部", "FM 107.7", "流行音樂", "http://stream.rcs.revma.com/aw9uc2n3f2zuv"),
        RadioStation("hitfm_central", "Hit FM 中部", "FM 91.5", "流行音樂", "http://stream.rcs.revma.com/9w9uc2n3f2zuv"),
        RadioStation("hitfm_south", "Hit FM 南部", "FM 90.1", "流行音樂", "http://stream.rcs.revma.com/7w9uc2n3f2zuv"),
        RadioStation("pop_radio", "POP Radio 台北", "FM 91.7", "流行音樂", "http://stream.rcs.revma.com/em90w4ae2zuv"),
        RadioStation("bcc_i_like", "中廣流行網", "FM 103.3", "流行音樂", "http://stream.rcs.revma.com/7896x4x3f2zuv"),
        RadioStation("city_fm", "City FM 都會音樂", "FM 92.9", "流行音樂", "http://fm929.cityfm.tw:8080/929.mp3"),
        RadioStation("ic_975", "竹科廣播 IC 之音", "FM 97.5", "在地台語", "http://live.ichub.com.tw:8000/live"),
        RadioStation("best_radio", "好事聯播網 Best", "FM 98.9", "在地台語", "http://stream.rcs.revma.com/h386998f2zuv"),
        RadioStation("super_fm", "寶島聯播網 大千", "FM 99.1", "在地台語", "http://stream.superfm99-1.com.tw:8554/"),
        RadioStation("formosa", "寶島聯播網 寶島新聲", "FM 98.5", "在地台語", "http://stream.superfm99-1.com.tw:8555/"),
        RadioStation("hakka", "講客廣播電台", "FM 105.9", "在地台語", "http://stream.hakka.gov.tw/live/hakka/playlist.m3u8"),
        RadioStation("classical", "愛樂電台", "FM 99.7", "放鬆知性", "https://onair.family977.com.tw:8977/live.mp3"),
        RadioStation("taipei_fm", "臺北廣播電台", "FM 93.1", "放鬆知性", "http://stream.ginnet.cloud/live0130lo-yfbo/_definst_/fm/playlist.m3u8"),
        RadioStation("ner_tw", "教育廣播電台", "FM 101.7", "放鬆知性", "https://cast.ner.gov.tw/1"),
        RadioStation("vhb", "漢聲廣播電台", "FM 106.5", "放鬆知性", "http://stream.rcs.revma.com/51652v3f2zuv"),
        RadioStation("bravo", "Bravo FM", "FM 91.3", "放鬆知性", "http://onair.bravo913.com.tw:8000/live.mp3"),
        RadioStation("gold_fm", "Gold FM 健康", "FM 90.1", "放鬆知性", "http://onair.goldfm.com.tw:8000/live.mp3")
    )

    private val builtInRoadSections: List<RoadSection1968> = listOf(
        RoadSection1968("國道1號", "國道", "國1", "楊梅 — 湖口", "71K ~ 83K", 68, 72),
        RoadSection1968("國道1號", "國道", "國1", "湖口 — 竹北", "83K ~ 91K", 36, 54, "北上 85K 事故排除中，回堵約 3km"),
        RoadSection1968("國道1號", "國道", "國1", "竹北 — 新竹", "91K ~ 95K", 74, 48, "南下 92K 外側施工"),
        RoadSection1968("國道1號", "國道", "國1", "新竹 — 頭份", "95K ~ 110K", 92, 88),
        RoadSection1968("國道1號", "國道", "國1", "台中 — 彰化", "178K ~ 198K", 82, 79),
        RoadSection1968("國道1號", "國道", "國1", "仁德 — 高雄", "330K ~ 367K", 86, 90),
        RoadSection1968("國道3號", "國道", "國3", "大溪 — 龍潭", "62K ~ 68K", 86, 82),
        RoadSection1968("國道3號", "國道", "國3", "關西 — 竹林", "79K ~ 90K", 98, 94),
        RoadSection1968("國道3號", "國道", "國3", "竹林 — 寶山", "90K ~ 98K", 90, 89),
        RoadSection1968("國道3號", "國道", "國3", "快官 — 草屯", "202K ~ 217K", 95, 93),
        RoadSection1968("國道5號", "國道", "國5", "石碇 — 坪林", "4K ~ 15K", 76, 72),
        RoadSection1968("國道5號", "國道", "國5", "坪林 — 頭城", "15K ~ 30K", 62, 68, "雪山隧道北口車多"),
        RoadSection1968("台68線", "省道", "台68", "南寮 — 新竹一", "0K ~ 9K", 78, 80),
        RoadSection1968("台68線", "省道", "台68", "新竹一 — 竹東", "9K ~ 23K", 72, 66, "經國橋匝道車多"),
        RoadSection1968("台61線", "省道", "台61", "新豐 — 鳳鼻隧道", "60K ~ 70K", 84, 82),
        RoadSection1968("台61線", "省道", "台61", "香山 — 後龍", "80K ~ 105K", 88, 86),
        RoadSection1968("台1線", "省道", "台1", "湖口 — 竹北中華路", "58K ~ 68K", 45, 52),
        RoadSection1968("台9線", "省道", "台9", "蘇花改 蘇澳 — 東澳", "104K ~ 113K", 64, 62),
        RoadSection1968("新竹縣", "縣市", "新竹縣", "竹北光明六路東一段", "高鐵 ⇄ 國1", 32, 28, "尖峰時段車多"),
        RoadSection1968("新竹縣", "縣市", "新竹縣", "興隆路 / 嘉興路", "竹北 ⇄ 經國橋", 36, 40),
        RoadSection1968("新竹市", "縣市", "新竹市", "慈雲路 / 經國橋", "竹北 ⇄ 園區", 26, 38, "往園區方向緩慢"),
        RoadSection1968("新竹市", "縣市", "新竹市", "公道五路 / 光復路", "市區 ⇄ 交流道", 42, 46),
        RoadSection1968("臺北市", "縣市", "臺北市", "建國高架道路", "圓山 ⇄ 辛亥", 55, 62),
        RoadSection1968("臺中市", "縣市", "臺中市", "台灣大道三段", "秋紅谷 ⇄ 交流道", 35, 39),
        RoadSection1968("高雄市", "縣市", "高雄市", "中正一路 / 國1", "市區 ⇄ 九如", 44, 48)
    )

    private val builtInCctvFeeds: List<CctvFeed> = listOf(
        CctvFeed("n1_hukou_84", "國1 湖口 84.5K", "國道", "國1", "北上車道", "42 km/h", "壅塞", "https://cctvn.freeway.gov.tw/abs2mjpg/bmjpg?camera=10845"),
        CctvFeed("n1_zhubei_91", "國1 竹北 91.2K", "國道", "國1", "雙向車道", "74 km/h", "順暢", "https://cctvn.freeway.gov.tw/abs2mjpg/bmjpg?camera=10912"),
        CctvFeed("n1_hsinchu_95", "國1 新竹 95.0K", "國道", "國1", "新竹交流道", "68 km/h", "順暢", "https://cctvn.freeway.gov.tw/abs2mjpg/bmjpg?camera=10950"),
        CctvFeed("n3_guanxi_79", "國3 關西 79.0K", "國道", "國3", "關西交流道", "96 km/h", "順暢", "https://cctvn.freeway.gov.tw/abs2mjpg/bmjpg?camera=30790"),
        CctvFeed("n3_zhulin_90", "國3 竹林 90.0K", "國道", "國3", "竹林交流道", "90 km/h", "順暢", "https://cctvn.freeway.gov.tw/abs2mjpg/bmjpg?camera=30900"),
        CctvFeed("n5_xueshan", "國5 雪山隧道北口", "國道", "國5", "坪林 — 頭城", "62 km/h", "車多", "https://cctvn.freeway.gov.tw/abs2mjpg/bmjpg?camera=50150"),
        CctvFeed("t68_hc1", "台68 新竹一", "省道", "台68", "往竹東方向", "78 km/h", "順暢", "https://1968services.tw/cam/t68_9k"),
        CctvFeed("t61_fengbi", "台61 鳳鼻隧道口", "省道", "台61", "西濱快速", "82 km/h", "順暢", "https://1968services.tw/cam/t61_65k"),
        CctvFeed("t14a_wuling", "台14甲 武嶺亭", "省道", "台14甲", "合歡山 3275m", "即時景觀", "暢通", "https://twipcam.com/cam/hehuanshan"),
        CctvFeed("hcc_gm6", "竹北 光明六路", "縣市", "新竹縣", "新竹縣・國1路口", "32 km/h", "車多", "https://twipcam.com/cam/zhubei"),
        CctvFeed("hcc_ciyun", "新竹 慈雲路", "縣市", "新竹市", "新竹市・往園區", "26 km/h", "壅塞", "https://twipcam.com/cam/hsinchu-ciyun"),
        CctvFeed("tpe_jianguo", "台北 建國高架", "縣市", "臺北市", "台北市・民權東", "58 km/h", "順暢", "https://twipcam.com/cam/taipei-jianguo"),
        CctvFeed("txg_twblvd", "台中 台灣大道", "縣市", "臺中市", "台中市・朝馬段", "36 km/h", "車多", "https://twipcam.com/cam/taichung-blvd")
    )

    
    private val localFallbackChargers: List<ChargerStation> = listOf(
        ChargerStation("新竹嘉豐國小地下停車場", "U-POWER / 縣府", "新竹縣竹北市嘉豐五路一段59號", "J1772 15/17", 15, 17, 0.4, 7, "8 元/度", 24.8129, 121.0319, false),
        ChargerStation("新竹豐邑喜來登大飯店", "EVOASIS / 喜來登", "新竹縣竹北市光明六路東一段265號B3", "J1772、Type 2", 9, 9, 0.5, 11, "7.7 元/度", 24.8211, 121.0229, false),
        ChargerStation("星舟x城市車旅_竹北P9(停四勝利停車場)", "星舟快充", "新竹縣竹北市勝利二路169號", "CCS1、CCS2", 17, 18, 0.5, 180, "依系統公告為準", 24.8245, 121.0281, false),
        ChargerStation("星舟x城市車旅_竹北中興公園停車場", "星舟快充", "新竹縣竹北市福興東路二段31-2號", "CCS1、CCS2", 5, 6, 0.6, 120, "依時段或方案", 24.8172, 121.0265, false),
        ChargerStation("國道湖口服務區 (北向)", "EVOASIS", "新竹縣湖口鄉榮光路", "CCS1、CCS2", 6, 10, 6.2, 180, "9.5 元/度", 24.8726, 121.0315, false),
        ChargerStation("新竹大遠百地下充電站", "iCharging", "新竹市西大路323號", "CCS1、CCS2", 2, 4, 7.1, 60, "7.5 元/度", 24.8016, 120.9648, false),
        ChargerStation("新竹科學園區科技生活館", "TAIL", "新竹市東區工業東二路1號", "CCS1、CCS2", 4, 6, 5.4, 180, "9.0 元/度", 24.7819, 121.0063, false),
        ChargerStation("台南中華西路超級綠洲", "EVOASIS", "臺南市中西區中華西路二段", "CCS1、CCS2", 6, 8, 220.0, 360, "8.4 元/度", 22.9935, 120.1862, false)
    )

    private val fallbackParkingLots: List<ParkingLot> = listOf(
        ParkingLot("新竹市文化局地下停車場", "新竹市東大路二段", 248, 350, "$30/hr", 0.8, 24.8152, 120.9693, false),
        ParkingLot("府後地下停車場", "新竹市府後街", 42, 180, "$40/hr", 1.2, 24.8078, 120.9698, false),
        ParkingLot("新竹火車站前廣場", "新竹市中華路二段", 0, 120, "$50/hr", 1.6, 24.8019, 120.9716, false),
        ParkingLot("巨城購物中心停車場", "新竹市中央路", 186, 1200, "$60/hr", 2.1, 24.8099, 120.9749, false)
    )

    private fun httpGet(urlStr: String, timeoutMs: Int = 8000): String? {
        return runCatching {
            val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                connectTimeout = timeoutMs
                readTimeout = timeoutMs
                requestMethod = "GET"
                setRequestProperty("User-Agent", "CaviraOpenDataPro/6.6.1 (Android Automotive)")
            }
            if (conn.responseCode !in 200..299) {
                conn.disconnect()
                return null
            }
            val text = BufferedReader(InputStreamReader(conn.inputStream, Charsets.UTF_8)).use { it.readText() }
            conn.disconnect()
            text
        }.getOrNull()
    }

    suspend fun searchPlacesOnline(query: String): List<PlaceSearchResult> = withContext(Dispatchers.IO) {
        val q = query.trim()
        if (q.isEmpty()) return@withContext emptyList()
        val url = "https://nominatim.openstreetmap.org/search?format=json&limit=8&countrycodes=tw&accept-language=zh-TW&q=${URLEncoder.encode(q, "UTF-8")}"
        val body = httpGet(url, timeoutMs = 8000) ?: return@withContext emptyList()
        runCatching {
            val arr = JSONArray(body)
            val list = mutableListOf<PlaceSearchResult>()
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val displayName = obj.optString("display_name")
                val lat = obj.optString("lat").toDoubleOrNull() ?: continue
                val lng = obj.optString("lon").toDoubleOrNull() ?: continue
                list.add(PlaceSearchResult(obj.optString("name").ifBlank { displayName.substringBefore(",").trim() }, displayName, lat, lng))
            }
            list
        }.getOrElse { emptyList() }
    }

    private fun haversineKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val r = 6371.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2).pow(2) + cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2).pow(2)
        return r * 2 * asin(sqrt(a))
    }

    private fun normalizeCountyName(rawCounty: String): String {
        val c = rawCounty.replace("台", "臺").trim()
        if (c.contains("新竹縣")) return "新竹縣"
        if (c.contains("新竹市")) return "新竹市"
        if (c.contains("嘉義縣")) return "嘉義縣"
        if (c.contains("嘉義市")) return "嘉義市"
        return TaiwanTownships.allCounties.firstOrNull { c.contains(it) }
            ?: TaiwanTownships.allCounties.firstOrNull { c.startsWith(it.take(2)) }
            ?: "新竹縣"
    }

    private data class CwaObsResult(val tempC: Int, val humidityPct: Int, val windKmh: Int, val weatherDesc: String, val source: String)

    private fun fetchCwaTownship3Day(apiKey: String, county: String, township: String): Pair<List<HourlyForecastItem>, String>? {
        val normCounty = normalizeCountyName(county)
        val datasetId = TaiwanTownships.cwa3DayDatasetIdByCounty[normCounty] ?: return null
        val url = "https://opendata.cwa.gov.tw/api/v1/rest/datastore/$datasetId?Authorization=${URLEncoder.encode(apiKey, "UTF-8")}&LocationName=${URLEncoder.encode(township, "UTF-8")}"
        val body = httpGet(url, timeoutMs = 10000) ?: return null
        return runCatching {
            val root = JSONObject(body).getJSONObject("records")
            val locsArr = root.optJSONArray("Locations") ?: root.optJSONArray("locations") ?: return null
            val locArr = locsArr.getJSONObject(0).optJSONArray("Location") ?: locsArr.getJSONObject(0).optJSONArray("location") ?: return null
            val locObj = locArr.getJSONObject(0)
            val elements = locObj.optJSONArray("WeatherElement") ?: locObj.optJSONArray("weatherElement") ?: return null
            var temps: JSONArray? = null
            var wxs: JSONArray? = null
            var pops: JSONArray? = null
            var summaryDesc = ""
            for (i in 0 until elements.length()) {
                val el = elements.getJSONObject(i)
                val name = el.optString("ElementName", el.optString("elementName"))
                val timeArr = el.optJSONArray("Time") ?: el.optJSONArray("time") ?: continue
                when (name) {
                    "溫度", "T" -> temps = timeArr
                    "天氣現象", "Wx" -> wxs = timeArr
                    "3小時降雨機率", "PoP6h", "PoP" -> pops = timeArr
                    "天氣預報綜合描述", "WeatherDescription" -> if (timeArr.length() > 0) {
                        summaryDesc = timeArr.getJSONObject(0).optJSONArray("ElementValue")?.getJSONObject(0)?.optString("WeatherDescription", "") ?: ""
                    }
                }
            }
            val items = mutableListOf<HourlyForecastItem>()
            for (i in 0 until minOf(6, temps?.length() ?: 0)) {
                val tObj = temps!!.getJSONObject(i)
                val rawTime = tObj.optString("DataTime", tObj.optString("startTime", ""))
                val label = if (i == 0) "現在" else if (rawTime.length >= 16) rawTime.substring(11, 16) else "+${i * 3}h"
                val tempVal = tObj.optJSONArray("ElementValue")?.getJSONObject(0)?.optString("Temperature")?.toIntOrNull() ?: 21
                val wxText = wxs?.optJSONObject(i)?.optJSONArray("ElementValue")?.optJSONObject(0)?.optString("Weather", "多雲") ?: "多雲"
                val popVal = pops?.optJSONObject(i)?.optJSONArray("ElementValue")?.optJSONObject(0)?.optString("ProbabilityOfPrecipitation")?.toIntOrNull() ?: 10
                items.add(HourlyForecastItem(label, tempVal, wxText, popVal))
            }
            if (items.isEmpty()) return null
            Pair(items, summaryDesc)
        }.getOrNull()
    }

    private fun fetchCwaObservation(apiKey: String, lat: Double, lng: Double): CwaObsResult? {
        val url = "https://opendata.cwa.gov.tw/api/v1/rest/datastore/O-A0003-001?Authorization=${URLEncoder.encode(apiKey, "UTF-8")}"
        val body = httpGet(url, timeoutMs = 10000) ?: return null
        return runCatching {
            val stations = JSONObject(body).getJSONObject("records").getJSONArray("Station")
            var bestStation: JSONObject? = null
            var minDist = Double.MAX_VALUE
            for (i in 0 until stations.length()) {
                val st = stations.getJSONObject(i)
                val coords = st.getJSONObject("GeoInfo").optJSONArray("Coordinates") ?: continue
                var stLat = Double.NaN
                var stLng = Double.NaN
                for (j in 0 until coords.length()) {
                    val c = coords.getJSONObject(j)
                    if (c.optString("CoordinateName") == "WGS84") {
                        stLat = c.optDouble("StationLatitude", Double.NaN)
                        stLng = c.optDouble("StationLongitude", Double.NaN)
                        break
                    }
                }
                if (stLat.isNaN() || stLng.isNaN()) continue
                val d = haversineKm(lat, lng, stLat, stLng)
                if (d < minDist) {
                    minDist = d
                    bestStation = st
                }
            }
            val chosen = bestStation ?: return null
            val el = chosen.getJSONObject("WeatherElement")
            CwaObsResult(
                el.optString("AirTemperature", "21").toDoubleOrNull()?.roundToInt() ?: 21,
                el.optString("RelativeHumidity", "65").toDoubleOrNull()?.roundToInt() ?: 65,
                ((el.optString("WindSpeed", "2.0").toDoubleOrNull() ?: 2.0) * 3.6).roundToInt(),
                el.optString("Weather", "多雲"),
                "中央氣象署 ${chosen.optString("StationName", "測站")}（${String.format(Locale.US, "%.1f", minDist)} km）"
            )
        }.getOrNull()
    }

    private fun weatherCodeToText(code: Int): String = when (code) {
        0 -> "晴朗"
        1, 2 -> "多雲時晴"
        3 -> "陰天"
        45, 48 -> "起霧"
        51, 53, 55, 61, 63, 65 -> "有雨"
        80, 81, 82 -> "陣雨"
        95, 96, 99 -> "雷陣雨"
        else -> "多雲"
    }

    private fun fetchOpenMeteoHourlyAndFallback(lat: Double, lng: Double): Pair<CwaObsResult, List<HourlyForecastItem>>? {
        val body = httpGet("https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lng&current=temperature_2m,relative_humidity_2m,wind_speed_10m,precipitation_probability,weather_code&hourly=temperature_2m,precipitation_probability,weather_code&forecast_days=2&timezone=Asia%2FTaipei") ?: return null
        return runCatching {
            val obj = JSONObject(body)
            val cur = obj.getJSONObject("current")
            val temp = cur.optDouble("temperature_2m", 21.0).roundToInt()
            val obs = CwaObsResult(temp, cur.optInt("relative_humidity_2m", 65), cur.optDouble("wind_speed_10m", 8.0).roundToInt(), weatherCodeToText(cur.optInt("weather_code", 2)), "Open-Meteo")
            val hourly = obj.getJSONObject("hourly")
            val times = hourly.getJSONArray("time")
            val temps = hourly.getJSONArray("temperature_2m")
            val pops = hourly.getJSONArray("precipitation_probability")
            val codes = hourly.getJSONArray("weather_code")
            val prefix = SimpleDateFormat("yyyy-MM-dd'T'HH", Locale.TAIWAN).format(Date())
            var startIdx = 0
            for (i in 0 until times.length()) {
                if (times.optString(i).startsWith(prefix)) {
                    startIdx = i
                    break
                }
            }
            val list = mutableListOf<HourlyForecastItem>()
            var idx = startIdx
            while (idx < times.length() && list.size < 6) {
                val rawTime = times.optString(idx)
                list.add(HourlyForecastItem(if (list.isEmpty()) "現在" else if (rawTime.length >= 16) rawTime.substring(11, 16) else rawTime, temps.optDouble(idx, temp.toDouble()).roundToInt(), weatherCodeToText(codes.optInt(idx, 2)), pops.optInt(idx, 10)))
                idx += 3
            }
            Pair(obs, list)
        }.getOrNull()
    }

    private fun fetchLivePm25Aqi(lat: Double, lng: Double): Pair<Int, Int>? =
        httpGet("https://air-quality-api.open-meteo.com/v1/air-quality?latitude=$lat&longitude=$lng&current=us_aqi,pm2_5&timezone=Asia%2FTaipei")?.let {
            runCatching {
                val c = JSONObject(it).getJSONObject("current")
                Pair(c.optInt("us_aqi", 42), c.optDouble("pm2_5", 8.0).roundToInt())
            }.getOrNull()
        }

    private fun fetchLiveExchangeRates(): Pair<String, String>? =
        httpGet("https://open.er-api.com/v6/latest/TWD")?.let {
            runCatching {
                val r = JSONObject(it).getJSONObject("rates")
                Pair(String.format(Locale.US, "%.2f", 1.0 / r.optDouble("USD", 0.0308)), String.format(Locale.US, "%.3f", 1.0 / r.optDouble("JPY", 4.82)))
            }.getOrNull()
        }

    private fun fetchYahooQuote(symbol: String, displayName: String, displaySymbol: String): FinanceItem? {
        val body = httpGet("https://query1.finance.yahoo.com/v8/finance/chart/$symbol?interval=1d&range=2d", timeoutMs = 6000) ?: return null
        return runCatching {
            val meta = JSONObject(body).getJSONObject("chart").getJSONArray("result").getJSONObject(0).getJSONObject("meta")
            val price = meta.optDouble("regularMarketPrice", Double.NaN)
            val prev = meta.optDouble("chartPreviousClose", meta.optDouble("previousClose", price))
            if (price.isNaN()) return null
            val diff = price - prev
            val isUp = diff >= 0.0
            val sign = if (isUp) "+" else ""
            FinanceItem(
                displaySymbol,
                displayName,
                if (price >= 1000) String.format(Locale.US, "%,.0f", price) else String.format(Locale.US, "%.2f", price),
                if (abs(diff) >= 10) String.format(Locale.US, "%s%.1f", sign, diff) else String.format(Locale.US, "%s%.2f", sign, diff),
                isUp
            )
        }.getOrNull()
    }

    suspend fun loadDashboardData(
        district: String = "新竹市北區",
        county: String = "新竹市",
        township: String = "北區",
        lat: Double = 24.8138,
        lng: Double = 120.9675,
        cwaApiKey: String = DEFAULT_CWA_KEY,
        forceTdxRefresh: Boolean = false
    ): DashboardState = withContext(Dispatchers.IO) {
        val now = SimpleDateFormat("HH:mm", Locale.TAIWAN).format(Date())
        val activeKey = cwaApiKey.trim().ifBlank { DEFAULT_CWA_KEY }
        val normCounty = normalizeCountyName(county)

        val cwaTownship = fetchCwaTownship3Day(activeKey, normCounty, township)
        val cwaObs = fetchCwaObservation(activeKey, lat, lng)
        val omPair = fetchOpenMeteoHourlyAndFallback(lat, lng)

        val tdxCctvs = tdxClient.fetchFreewayCctvs(forceRefresh = forceTdxRefresh, nearLat = lat, nearLng = lng)
        val tdxSections = tdxClient.fetchFreewayLiveSections(forceRefresh = forceTdxRefresh)
        val tdxParking = tdxClient.fetchCityParkingLots(normCounty, lat, lng, forceRefresh = forceTdxRefresh)
        val tdxChargers = tdxClient.fetchCityChargers(normCounty, lat, lng, forceRefresh = forceTdxRefresh)

        val mergedCctvs = if (tdxCctvs.isNotEmpty()) tdxCctvs + builtInCctvFeeds.filter { it.category != "國道" } else builtInCctvFeeds
        val mergedSections = if (tdxSections.isNotEmpty()) tdxSections + builtInRoadSections.filter { it.roadGroup != "國道" } else builtInRoadSections
        val mergedParking = if (tdxParking.isNotEmpty()) tdxParking else fallbackParkingLots.map { p ->
            p.copy(distanceKm = ((haversineKm(lat, lng, p.lat, p.lng) * 10).roundToInt()) / 10.0)
        }.sortedBy { it.distanceKm }

        val tdxStatus = when {
            tdxParking.any { it.isLive } || tdxCctvs.isNotEmpty() || tdxSections.isNotEmpty() -> "TDX Live（8分快取）"
            else -> "內建備援清單"
        }

        val tempC = cwaObs?.tempC ?: cwaTownship?.first?.firstOrNull()?.tempC ?: omPair?.first?.tempC ?: 21
        val humidityPct = cwaObs?.humidityPct ?: omPair?.first?.humidityPct ?: 65
        val windKmh = cwaObs?.windKmh ?: omPair?.first?.windKmh ?: 8
        val weatherDesc = cwaTownship?.first?.firstOrNull()?.weatherDesc ?: cwaObs?.weatherDesc ?: omPair?.first?.weatherDesc ?: "多雲"
        val rainProb = cwaTownship?.first?.firstOrNull()?.rainProb ?: omPair?.second?.firstOrNull()?.rainProb ?: 10
        val weatherSource = when {
            cwaTownship != null -> "中央氣象署鄉鎮預報（$normCounty $township）"
            cwaObs != null -> cwaObs.source
            else -> "Open-Meteo（CWA 備援）"
        }
        val forecastSummary = cwaTownship?.second?.takeIf { it.isNotBlank() } ?: "$normCounty$township・${tempC}°C $weatherDesc・降雨機率 ${rainProb}%"

        val hourlyList = cwaTownship?.first ?: omPair?.second?.takeIf { it.isNotEmpty() } ?: listOf(
            HourlyForecastItem("現在", tempC, weatherDesc, rainProb),
            HourlyForecastItem("+3h", tempC - 1, weatherDesc, rainProb),
            HourlyForecastItem("+6h", tempC - 2, "多雲", 10),
            HourlyForecastItem("+9h", tempC - 2, "多雲", 10),
            HourlyForecastItem("+12h", tempC - 1, "多雲時晴", 10)
        )
        val liveAqi = fetchLivePm25Aqi(lat, lng)
        val liveFx = fetchLiveExchangeRates()
        val liveFinance = listOf(
            Triple("^TWII", "台股加權", "TAIEX"),
            Triple("2330.TW", "台積電", "2330"),
            Triple("2308.TW", "台達電", "2308"),
            Triple("0050.TW", "元大台灣50", "0050"),
            Triple("2356.TW", "英業達", "2356"),
            Triple("2408.TW", "南亞科", "2408")
        ).mapNotNull { (sym, name, dSym) -> fetchYahooQuote(sym, name, dSym) }
        val aqiVal = liveAqi?.first ?: 42
        val aqiLabel = when {
            aqiVal <= 50 -> "良好"
            aqiVal <= 100 -> "普通"
            aqiVal <= 150 -> "敏感注意"
            else -> "不良"
        }
        val fallbackFinance = listOf(
            FinanceItem("TAIEX", "台股加權", "連線失敗", "--", true),
            FinanceItem("2330", "台積電", "--", "--", true),
            FinanceItem("2308", "台達電", "--", "--", true),
            FinanceItem("0050", "元大台灣50", "--", "--", true),
            FinanceItem("2356", "英業達", "--", "--", false),
            FinanceItem("2408", "南亞科", "--", "--", true)
        )

        DashboardState(
            env = EnvironmentStatus(district, normCounty, tempC, humidityPct, windKmh, weatherDesc, rainProb, aqiVal, aqiLabel, liveAqi?.second ?: 8, if (rainProb >= 50) "低量級" else "中量級", weatherSource, forecastSummary, hourlyList, "32.7", liveFx?.first ?: "32.50", liveFx?.second ?: "0.208", "今晚 19:15 清運"),
            roadSections = mergedSections,
            chargers = if (tdxChargers.isNotEmpty()) tdxChargers else localFallbackChargers.map { c ->
                c.copy(distanceKm = ((haversineKm(lat, lng, c.lat, c.lng) * 10).roundToInt()) / 10.0)
            }.sortedBy { it.distanceKm },
            parkingLots = mergedParking,
            travelTimes = listOf(
                TravelTimeItem("台北 ⇄ 新竹", 52, "順暢"),
                TravelTimeItem("新竹 ⇄ 台中", 66, "車多"),
                TravelTimeItem("新竹 ⇄ 桃園機場", 38, "順暢"),
                TravelTimeItem("台中 ⇄ 高雄", 118, "順暢")
            ),
            cctvFeeds = mergedCctvs,
            financeItems = if (liveFinance.isNotEmpty()) liveFinance else fallbackFinance,
            lifeItems = listOf(
                LifeEventItem("TDX 狀態", "$tdxStatus（$normCounty）", "停車 ${mergedParking.size} 處・充電 ${tdxChargers.size} 處", "TDX"),
                LifeEventItem("匯率速報", "今日美金／日圓即時參考匯率", "USD ${liveFx?.first ?: "32.50"}・JPY ${liveFx?.second ?: "0.208"}", if (liveFx != null) "LIVE" else "離線"),
                LifeEventItem("空氣品質", "即時 AQI $aqiVal ($aqiLabel)", "PM2.5：${liveAqi?.second ?: 8} μg/m³", "環境"),
                LifeEventItem("涼適點補給", "附近冷氣 / 飲水 / 廁所補給點", "距離 5 處內可免費使用", "補給")
            ),
            radioStations = builtInStations,
            lastUpdated = now,
            isLiveApiConnected = (cwaTownship != null || cwaObs != null || omPair != null || tdxCctvs.isNotEmpty() || tdxParking.isNotEmpty()),
            tdxStatusText = tdxStatus
        )
    }

    suspend fun fetchExternalStations(urlString: String): Result<List<RadioStation>> = withContext(Dispatchers.IO) {
        runCatching {
            val conn = (URL(urlString.trim()).openConnection() as HttpURLConnection).apply {
                connectTimeout = 8000
                readTimeout = 10000
                requestMethod = "GET"
            }
            if (conn.responseCode !in 200..299) error("HTTP ${conn.responseCode}")
            val body = BufferedReader(InputStreamReader(conn.inputStream, Charsets.UTF_8)).use { it.readText() }
            conn.disconnect()
            val parsed = if (body.trimStart().startsWith("[")) parseJsonStations(body) else parseM3uStations(body)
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
            result.add(RadioStation("ext_$i", name, obj.optString("freq", "線上清單"), obj.optString("category", "外部清單"), streamUrl, true))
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
                pendingGroup = groupRegex.find(line)?.groupValues?.get(1)?.ifBlank { "外部清單" } ?: "外部清單"
                pendingName = line.substringAfterLast(",").trim()
            } else if (line.startsWith("http://") || line.startsWith("https://")) {
                result.add(RadioStation("m3u_$idx", pendingName.ifBlank { "電台 #${result.size + 1}" }, "M3U", pendingGroup, line, true))
                pendingName = ""
            }
        }
        return result
    }

    companion object {
        const val DEFAULT_CWA_KEY = "CWA-8FEB8AB0-DB8E-4902-BE68-31D012F02E9B"
    }
}
