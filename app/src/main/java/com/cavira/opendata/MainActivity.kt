package com.cavira.opendata

import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.Color
import com.cavira.opendata.model.RadioStation
import com.cavira.opendata.ui.DashboardScreen
import java.util.Locale

enum class NavApp(val id: String, val label: String) {
    GOOGLE_MAPS("google", "Google Maps"),
    NAVIKING("naviking", "導航王"),
    AMAP("amap", "高德地圖"),
    SYSTEM("system", "系統預設 (每次詢問)");

    companion object {
        fun fromId(id: String?): NavApp = entries.firstOrNull { it.id == id } ?: GOOGLE_MAPS
    }
}

class MainActivity : ComponentActivity(), TextToSpeech.OnInitListener {
    private var tts: TextToSpeech? = null
    private var mediaPlayer: MediaPlayer? = null
    private lateinit var audioManager: AudioManager
    private var audioFocusRequest: AudioFocusRequest? = null
    private var hasAudioFocus = false
    private var resumeOnFocusGain = false

    private var currentStationState = mutableStateOf<RadioStation?>(null)
    private var isRadioPlayingState = mutableStateOf(false)
    private var isRadioBufferingState = mutableStateOf(false)
    private var radioErrorState = mutableStateOf<String?>(null)
    private var selectedNavAppState = mutableStateOf(NavApp.GOOGLE_MAPS)

    private val audioFocusChangeListener = AudioManager.OnAudioFocusChangeListener { focusChange ->
        val player = mediaPlayer
        when (focusChange) {
            AudioManager.AUDIOFOCUS_GAIN -> {
                hasAudioFocus = true
                // 導航語音播畢，恢復廣播正常音量
                player?.setVolume(1.0f, 1.0f)
                if (resumeOnFocusGain && player != null && !player.isPlaying) {
                    runCatching {
                        player.start()
                        isRadioPlayingState.value = true
                    }
                    resumeOnFocusGain = false
                }
            }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                // 導航語音播報中，自動壓低廣播音量至 25%（Audio Ducking）
                player?.setVolume(0.25f, 0.25f)
            }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                // 暫時失去音訊焦點（例如來電或長語音），暫停並標記恢復
                if (player != null && player.isPlaying) {
                    runCatching { player.pause() }
                    isRadioPlayingState.value = false
                    resumeOnFocusGain = true
                }
            }
            AudioManager.AUDIOFOCUS_LOSS -> {
                // 永久失去音訊焦點（例如切換到其他音樂 App）
                hasAudioFocus = false
                resumeOnFocusGain = false
                if (player != null && player.isPlaying) {
                    runCatching { player.pause() }
                    isRadioPlayingState.value = false
                }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        tts = TextToSpeech(this, this)

        val prefs = getSharedPreferences("cavira_prefs", Context.MODE_PRIVATE)
        selectedNavAppState.value = NavApp.fromId(prefs.getString("nav_app", NavApp.GOOGLE_MAPS.id))

        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    background = Color(0xFF0E1117),
                    surface = Color(0xFF161B22),
                    primary = Color(0xFF38BDF8),
                    secondary = Color(0xFF4ADE80),
                    onBackground = Color(0xFFF3F4F6),
                    onSurface = Color(0xFFF3F4F6)
                )
            ) {
                DashboardScreen(
                    currentStation = currentStationState.value,
                    isRadioPlaying = isRadioPlayingState.value,
                    isRadioBuffering = isRadioBufferingState.value,
                    radioError = radioErrorState.value,
                    selectedNavApp = selectedNavAppState.value,
                    onSelectNavApp = { app ->
                        selectedNavAppState.value = app
                        prefs.edit().putString("nav_app", app.id).apply()
                        Toast.makeText(this, "預設導航已切換為：${app.label}", Toast.LENGTH_SHORT).show()
                    },
                    onPlayStation = { station -> playRadioStation(station) },
                    onToggleRadio = { toggleRadioPlayback() },
                    onStopRadio = { stopRadio() },
                    onNavigate = { lat, lng, label -> launchNavigation(lat, lng, label) },
                    onSpeak = { text ->
                        tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "cavira_alert")
                    }
                )
            }
        }
    }

    private fun requestRadioAudioFocus(): Boolean {
        val playbackAttributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
            .build()

        val result = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                .setAudioAttributes(playbackAttributes)
                .setAcceptsDelayedFocusGain(true)
                .setOnAudioFocusChangeListener(audioFocusChangeListener)
                .build()
            audioFocusRequest = req
            audioManager.requestAudioFocus(req)
        } else {
            @Suppress("DEPRECATION")
            audioManager.requestAudioFocus(
                audioFocusChangeListener,
                AudioManager.STREAM_MUSIC,
                AudioManager.AUDIOFOCUS_GAIN
            )
        }
        hasAudioFocus = (result == AudioManager.AUDIOFOCUS_REQUEST_GRANTED)
        return hasAudioFocus
    }

    private fun abandonRadioAudioFocus() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            audioFocusRequest?.let { audioManager.abandonAudioFocusRequest(it) }
            audioFocusRequest = null
        } else {
            @Suppress("DEPRECATION")
            audioManager.abandonAudioFocus(audioFocusChangeListener)
        }
        hasAudioFocus = false
    }

    private fun launchNavigation(lat: Double, lng: Double, label: String) {
        val encodedLabel = Uri.encode(label)
        val launched = when (selectedNavAppState.value) {
            NavApp.GOOGLE_MAPS -> {
                val gmmIntent = Intent(
                    Intent.ACTION_VIEW,
                    Uri.parse("google.navigation:q=$lat,$lng($encodedLabel)")
                ).apply {
                    setPackage("com.google.android.apps.maps")
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                tryStart(gmmIntent)
            }
            NavApp.NAVIKING -> {
                val candidates = listOf(
                    "com.kingwaytek.naviking",
                    "com.kingwaytek.naviking3d",
                    "com.kingwaytek.naviking.a",
                    "com.kingwaytek.navikingn5"
                )
                candidates.any { pkg ->
                    val intent = Intent(
                        Intent.ACTION_VIEW,
                        Uri.parse("geo:$lat,$lng?q=$lat,$lng($encodedLabel)")
                    ).apply {
                        setPackage(pkg)
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    tryStart(intent)
                }
            }
            NavApp.AMAP -> {
                val amapIntent = Intent(
                    Intent.ACTION_VIEW,
                    Uri.parse("androidamap://navi?sourceApplication=CaviraOpenData&poiname=$encodedLabel&lat=$lat&lon=$lng&dev=0&style=2")
                ).apply {
                    setPackage("com.autonavi.minimap")
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                tryStart(amapIntent) || tryStart(
                    Intent(
                        Intent.ACTION_VIEW,
                        Uri.parse("amapuri://route/plan/?dlat=$lat&dlon=$lng&dname=$encodedLabel&dev=0&t=0")
                    ).apply {
                        setPackage("com.autonavi.minimap")
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                )
            }
            NavApp.SYSTEM -> false
        }

        if (!launched) {
            val fallback = Intent(
                Intent.ACTION_VIEW,
                Uri.parse("geo:$lat,$lng?q=$lat,$lng($encodedLabel)")
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (!tryStart(fallback)) {
                Toast.makeText(this, "找不到可用的導航 App", Toast.LENGTH_SHORT).show()
            } else if (selectedNavAppState.value != NavApp.SYSTEM) {
                Toast.makeText(
                    this,
                    "未偵測到「${selectedNavAppState.value.label}」，已改用系統預設導航",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    private fun tryStart(intent: Intent): Boolean {
        return runCatching { startActivity(intent) }.isSuccess
    }

    private fun playRadioStation(station: RadioStation) {
        if (currentStationState.value?.id == station.id && isRadioPlayingState.value) {
            stopRadio()
            return
        }
        releasePlayer()
        currentStationState.value = station
        isRadioBufferingState.value = true
        isRadioPlayingState.value = false
        radioErrorState.value = null
        resumeOnFocusGain = false

        requestRadioAudioFocus()

        try {
            mediaPlayer = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .build()
                )
                setVolume(1.0f, 1.0f)
                setDataSource(station.streamUrl)
                setOnPreparedListener {
                    it.start()
                    isRadioBufferingState.value = false
                    isRadioPlayingState.value = true
                }
                setOnErrorListener { _, _, _ ->
                    isRadioBufferingState.value = false
                    isRadioPlayingState.value = false
                    radioErrorState.value = "「${station.name}」串流暫時無法連線，請切換其他電台"
                    true
                }
                prepareAsync()
            }
        } catch (e: Exception) {
            isRadioBufferingState.value = false
            isRadioPlayingState.value = false
            radioErrorState.value = "無法開啟串流：${e.localizedMessage ?: "未知錯誤"}"
        }
    }

    private fun toggleRadioPlayback() {
        val player = mediaPlayer
        if (player != null) {
            if (player.isPlaying) {
                player.pause()
                isRadioPlayingState.value = false
                resumeOnFocusGain = false
            } else {
                requestRadioAudioFocus()
                player.setVolume(1.0f, 1.0f)
                player.start()
                isRadioPlayingState.value = true
            }
        } else {
            currentStationState.value?.let { playRadioStation(it) }
        }
    }

    private fun stopRadio() {
        releasePlayer()
        abandonRadioAudioFocus()
        isRadioPlayingState.value = false
        isRadioBufferingState.value = false
        radioErrorState.value = null
        resumeOnFocusGain = false
    }

    private fun releasePlayer() {
        mediaPlayer?.let {
            runCatching { if (it.isPlaying) it.stop() }
            runCatching { it.reset() }
            runCatching { it.release() }
        }
        mediaPlayer = null
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            tts?.language = Locale.TRADITIONAL_CHINESE
        }
    }

    override fun onDestroy() {
        releasePlayer()
        abandonRadioAudioFocus()
        tts?.stop()
        tts?.shutdown()
        super.onDestroy()
    }
}
