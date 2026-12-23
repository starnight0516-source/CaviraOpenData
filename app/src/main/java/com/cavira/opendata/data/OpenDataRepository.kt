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

    private fun httpGet(urlStr: String, timeoutMs: Int = 8000): String? {
        return runCatching {
            val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                connectTimeout = timeoutMs
                readTimeout = timeoutMs
                requestMethod = "GET"
                setRequestProperty("User-Agent", "CaviraOpenDataPro/6.2 (Android Automotive)")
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
        val encoded = URLEncoder.encode(q, "UTF-8")
        val url = "https://nominatim.openstreetmap.org/search?format=json&limit=8&countrycodes=tw&accept-language=zh-TW&q=$encoded"
        val body = httpGet(url, timeoutMs = 8000) ?: return@withContext emptyList()
        runCatching {
            val arr = JSONArray(body)
            val list = mutableListOf<PlaceSearchResult>()
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val displayName = obj.optString("display_name")
                val lat = obj.optString("lat").toDoubleOrNull() ?: continue
                val lng = obj.optString("lon").toDoubleOrNull() ?: continue
                val shortName = obj.optString("name").ifBlank { displayName.substringBefore(",").trim() }
                list.add(
                    PlaceSearchResult(
                        name = shortName,
                        address = displayName,
                        lat = lat,
                        lng = lng
                    )
                )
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
        val supported = listOf(
            "臺北市", "新北市", "桃園市", "臺中市", "臺南市", "高雄市",
            "基隆市", "新竹市", "新竹縣", "苗栗縣", "彰化縣", "南投縣",
            "雲林縣", "嘉義市", "嘉義縣", "屏東縣", "宜蘭縣", "花蓮縣",
            "臺東縣", "澎湖縣", "金門縣", "連江縣"
        )
        return supported.firstOrNull { c.contains(it) || c.startsWith(it.take(2)) } ?: "新竹市"
    }

    private data class CwaObsResult(
        val tempC: Int,
        val humidityPct: Int,
        val windKmh: Int,
        val weatherDesc: String,
        val source: String
    )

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
            val stName = chosen.optString("StationName", "測站")
            val el = chosen.getJSONObject("WeatherElement")
            val temp = el.optString("AirTemperature", "21").toDoubleOrNull()?.roundToInt() ?: 21
            val humidity = el.optString("RelativeHumidity", "65").toDoubleOrNull()?.roundToInt() ?: 65
            val windMs = el.optString("WindSpeed", "2.0").toDoubleOrNull() ?: 2.0
            val windKmh = (windMs * 3.6).roundToInt()
            val wx = el.optString("Weather", "多雲")
            CwaObsResult(temp, humidity, windKmh, wx, "中央氣象署 $stName 測站（${String.format(Locale.US, "%.1f", minDist)} km）")
        }.getOrNull()
    }

    private fun fetchCwaForecast36h(apiKey: String, county: String): Pair<Int, String>? {
        val locName = URLEncoder.encode(normalizeCountyName(county), "UTF-8")
        val url = "https://opendata.cwa.gov.tw/api/v1/rest/datastore/F-C0032-001?Authorization=${URLEncoder.encode(apiKey, "UTF-8")}&locationName=$locName"
        val body = httpGet(url, timeoutMs = 10000) ?: return null
        return runCatching {
            val locations = JSONObject(body).getJSONObject("records").getJSONArray("location")
            if (locations.length() == 0) return null
            val elements = locations.getJSONObject(0).getJSONArray("weatherElement")
            var wx = "多雲"
            var pop = 10
            var minT = "--"
            var maxT = "--"
            var ci = ""
            for (i in 0 until elements.length()) {
                val el = elements.getJSONObject(i)
                val name = el.optString("elementName")
                val param = el.getJSONArray("time").getJSONObject(0).getJSONObject("parameter")
                val pName = param.optString("parameterName")
                when (name) {
                    "Wx" -> wx = pName
                    "PoP" -> pop = pName.toIntOrNull() ?: 10
                    "MinT" -> minT = pName
                    "MaxT" -> maxT = pName
                    "CI" -> ci = pName
                }
            }
            Pair(pop, "$wx・氣溫 $minT～$maxT°C・降雨 $pop%・$ci")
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
        val weatherUrl =
            "https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lng&current=temperature_2m,relative_humidity_2m,wind_speed_10m,precipitation_probability,weather_code&hourly=temperature_2m,precipitation_probability,weather_code&forecast_days=2&timezone=Asia%2FTaipei"
        val body = httpGet(weatherUrl) ?: return null
        return runCatching {
            val obj = JSONObject(body)
            val current = obj.getJSONObject("current")
            val temp = current.optDouble("temperature_2m", 21.0).roundToInt()
            val hum = current.optInt("relative_humidity_2m", 65)
            val wind = current.optDouble("wind_speed_10m", 8.0).roundToInt()
            val code = current.optInt("weather_code", 2)
            val obs = CwaObsResult(temp, hum, wind, weatherCodeToText(code), "Open-Meteo")

            val hourly = obj.getJSONObject("hourly")
            val times = hourly.getJSONArray("time")
            val temps = hourly.getJSONArray("temperature_2m")
            val pops = hourly.getJSONArray("precipitation_probability")
            val codes = hourly.getJSONArray("weather_code")

            val currentHourPrefix = SimpleDateFormat("yyyy-MM-dd'T'HH", Locale.TAIWAN).format(Date())
            var startIdx = 0
            for (i in 0 until times.length()) {
                if (times.optString(i).startsWith(currentHourPrefix)) {
                    startIdx = i
                    break
                }
            }
            val list = mutableListOf<HourlyForecastItem>()
            var idx = startIdx
            while (idx < times.length() && list.size < 6) {
                val rawTime = times.optString(idx)
                val hhmm = if (rawTime.length >= 16) rawTime.substring(11, 16) else rawTime
                list.add(
                    HourlyForecastItem(
                        timeLabel = if (list.isEmpty()) "現在" else hhmm,
                        tempC = temps.optDouble(idx, temp.toDouble()).roundToInt(),
                        weatherDesc = weatherCodeToText(codes.optInt(idx, 2)),
                        rainProb = pops.optInt(idx, 10)
                    )
                )
                idx += 3
            }
            Pair(obs, list)
        }.getOrNull()
    }

    private fun fetchLivePm25Aqi(lat: Double, lng: Double): Pair<Int, Int>? {
        val url = "https://air-quality-api.open-meteo.com/v1/air-quality?latitude=$lat&longitude=$lng&current=us_aqi,pm2_5&timezone=Asia%2FTaipei"
        val body = httpGet(url) ?: return null
        return runCatching {
            val current = JSONObject(body).getJSONObject("current")
            val aqi = current.optInt("us_aqi", 42)
            val pm25 = current.optDouble("pm2_5", 8.0).roundToInt()
            Pair(aqi, pm25)
        }.getOrNull()
    }

    private fun fetchLiveExchangeRates(): Pair<String, String>? {
        val body = httpGet("https://open.er-api.com/v6/latest/TWD") ?: return null
        return runCatching {
            val rates = JSONObject(body).getJSONObject("rates")
            val usd = 1.0 / rates.optDouble("USD", 0.0308)
            val jpy = 1.0 / rates.optDouble("JPY", 4.82)
            Pair(String.format(Locale.US, "%.2f", usd), String.format(Locale.US, "%.3f", jpy))
        }.getOrNull()
    }

    private fun fetchYahooQuote(symbol: String, displayName: String, displaySymbol: String): FinanceItem? {
        val url = "https://query1.finance.yahoo.com/v8/finance/chart/$symbol?interval=1d&range=2d"
        val body = httpGet(url, timeoutMs = 6000) ?: return null
        return runCatching {
            val result = JSONObject(body).getJSONObject("chart").getJSONArray("result").getJSONObject(0)
            val meta = result.getJSONObject("meta")
            val price = meta.optDouble("regularMarketPrice", Double.NaN)
            val prev = meta.optDouble("chartPreviousClose", meta.optDouble("previousClose", price))
            if (price.isNaN()) return null
            val diff = price - prev
            val isUp = diff >= 0.0
            val sign = if (isUp) "+" else ""
            val priceStr = if (price >= 1000) String.format(Locale.US, "%,.0f", price) else String.format(Locale.US, "%.2f", price)
            val diffStr = if (abs(diff) >= 10) String.format(Locale.US, "%s%.1f", sign, diff) else String.format(Locale.US, "%s%.2f", sign, diff)
            FinanceItem(displaySymbol, displayName, priceStr, diffStr, isUp)
        }.getOrNull()
    }

    suspend fun loadDashboardData(
        district: String = "新竹市北區",
        county: String = "新竹市",
        lat: Double = 24.8138,
        lng: Double = 120.9675,
        cwaApiKey: String = DEFAULT_CWA_KEY
    ): DashboardState = withContext(Dispatchers.IO) {
        val now = SimpleDateFormat("HH:mm", Locale.TAIWAN).format(Date())

        val activeKey = cwaApiKey.trim().ifBlank { DEFAULT_CWA_KEY }
        val cwaObs = fetchCwaObservation(activeKey, lat, lng)
        val cwaFcst = fetchCwaForecast36h(activeKey, county)
        val omPair = fetchOpenMeteoHourlyAndFallback(lat, lng)

        val tempC = cwaObs?.tempC ?: omPair?.first?.tempC ?: 21
        val humidityPct = cwaObs?.humidityPct ?: omPair?.first?.humidityPct ?: 65
        val windKmh = cwaObs?.windKmh ?: omPair?.first?.windKmh ?: 8
        val weatherDesc = cwaObs?.weatherDesc ?: omPair?.first?.weatherDesc ?: "多雲"
        val rainProb = cwaFcst?.first ?: omPair?.second?.firstOrNull()?.rainProb ?: 10
        val weatherSource = cwaObs?.source ?: "Open-Meteo（CWA 連線失敗備援）"
        val forecastSummary = cwaFcst?.second ?: "${tempC}°C ${weatherDesc}・降雨機率 ${rainProb}%"

        val fallbackHourly = listOf(
            HourlyForecastItem("現在", tempC, weatherDesc, rainProb),
            HourlyForecastItem("+3h", tempC - 1, weatherDesc, rainProb),
            HourlyForecastItem("+6h", tempC - 2, "多雲", 10),
            HourlyForecastItem("+9h", tempC - 2, "多雲", 10),
            HourlyForecastItem("+12h", tempC - 1, "多雲時晴", 10)
        )
        val hourlyList = omPair?.second?.takeIf { it.isNotEmpty() } ?: fallbackHourly

        val liveAqi = fetchLivePm25Aqi(lat, lng)
        val liveFx = fetchLiveExchangeRates()

        val targetQuotes = listOf(
            Triple("^TWII", "台股加權", "TAIEX"),
            Triple("2330.TW", "台積電", "2330"),
            Triple("2308.TW", "台達電", "2308"),
            Triple("0050.TW", "元大台灣50", "0050"),
            Triple("2356.TW", "英業達", "2356"),
            Triple("2408.TW", "南亞科", "2408")
        )
        val liveFinance = targetQuotes.mapNotNull { (sym, name, dSym) ->
            fetchYahooQuote(sym, name, dSym)
        }

        val isConnected = (cwaObs != null || omPair != null || liveAqi != null || liveFx != null || liveFinance.isNotEmpty())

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
            env = EnvironmentStatus(
                district = district,
                county = normalizeCountyName(county),
                tempC = tempC,
                humidityPct = humidityPct,
                windKmh = windKmh,
                weatherDesc = weatherDesc,
                rainProb = rainProb,
                aqi = aqiVal,
                aqiStatus = aqiLabel,
                pm25 = liveAqi?.second ?: 8,
                uvIndex = if (rainProb >= 50) "低量級" else "中量級",
                weatherSource = weatherSource,
                forecastSummary = forecastSummary,
                hourlyForecasts = hourlyList,
                fuel95 = "32.7",
                usdRate = liveFx?.first ?: "32.50",
                jpyRate = liveFx?.second ?: "0.208",
                trashTime = "今晚 19:15 清運"
            ),
            alerts = listOf(
                TrafficAlert("國道 1 號", "北上 85K 湖口段", "車多壅塞", 42, "北上 85K 湖口路段事故排除中，回堵約 3 公里，建議改走台 1 線。", true, "事故"),
                TrafficAlert("國道 1 號", "南下 92K 竹北段", "施工封閉", 58, "南下 92K 竹北路段外側車道施工，請提前變換車道。", true, "施工"),
                TrafficAlert("國道 3 號", "南下 79K 關西段", "順暢", 96, "關西路段車流順暢，雙向行車正常。", false, "高快速"),
                TrafficAlert("台 68 線", "東向 12K 新竹一", "順暢", 78, "快速道路車流正常，無異常回堵。", false, "高快速")
            ),
            chargers = listOf(
                ChargerStation("國道湖口服務區 (北向)", "EVOASIS", "新竹縣湖口鄉", "CCS1 4/6・CCS2 2/4", 6, 10, 2.5, 180, "$9.5/度", 24.8726, 121.0315),
                ChargerStation("竹北喜來登超充站", "U-POWER", "新竹縣竹北市光明六路", "CCS1 2/2・CCS2 1/2", 3, 4, 3.5, 360, "$8.8/度", 24.8211, 121.0229),
                ChargerStation("新竹大遠百地下充電站", "iCharging", "新竹市西大路", "CCS1 1/2・CCS2 1/2", 2, 4, 1.9, 60, "$7.5/度", 24.8016, 120.9648),
                ChargerStation("新竹科學園區科技生活館", "TAIL", "新竹市東區工業東二路", "CCS1 0/4・CCS2 0/2", 0, 6, 6.2, 180, "$9.0/度", 24.7819, 121.0063)
            ),
            parkingLots = listOf(
                ParkingLot("新竹市文化局地下停車場", "新竹市東大路二段", 248, 350, "$30/hr", 0.8, 24.8152, 120.9693),
                ParkingLot("府後地下停車場", "新竹市府後街", 42, 180, "$40/hr", 1.2, 24.8078, 120.9698),
                ParkingLot("新竹火車站前廣場", "新竹市中華路二段", 0, 120, "$50/hr", 1.6, 24.8019, 120.9716),
                ParkingLot("巨城購物中心停車場", "新竹市中央路", 186, 1200, "$60/hr", 2.1, 24.8099, 120.9749)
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
                CctvFeed("hehuanshan", "合歡山武嶺", "標高 3275m", "即時影像", "檢視", "https://www.opendata.vip")
            ),
            financeItems = if (liveFinance.isNotEmpty()) liveFinance else fallbackFinance,
            lifeItems = listOf(
                LifeEventItem("匯率速報", "今日美金／日圓即時參考匯率", "USD ${liveFx?.first ?: "32.50"}・JPY ${liveFx?.second ?: "0.208"}", if (liveFx != null) "LIVE" else "離線"),
                LifeEventItem("空氣品質", "即時 AQI $aqiVal ($aqiLabel)", "PM2.5：${liveAqi?.second ?: 8} μg/m³", "環境"),
                LifeEventItem("涼適點補給", "附近冷氣 / 飲水 / 廁所補給點", "距離 5 處內可免費使用", "補給"),
                LifeEventItem("露營區", "五峰 / 尖石高海拔露營場", "假日仍有營位・出發前留意低溫", "戶外")
            ),
            radioStations = builtInStations,
            lastUpdated = now,
            isLiveApiConnected = isConnected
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
            result.add(RadioStation("ext_$i", name, freq, category, streamUrl, true))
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
                result.add(RadioStation("m3u_$idx", stationName, "M3U", pendingGroup, line, true))
                pendingName = ""
            }
        }
        return result
    }

    companion object {
        const val DEFAULT_CWA_KEY = "CWA-8FEB8AB0-DB8E-4902-BE68-31D012F02E9B"
    }
}
