package com.cavira.opendata

import android.content.Intent
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.net.Uri
import android.os.Bundle
import android.speech.tts.TextToSpeech
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.Color
import com.cavira.opendata.model.RadioStation
import com.cavira.opendata.ui.DashboardScreen
import java.util.Locale

class MainActivity : ComponentActivity(), TextToSpeech.OnInitListener {
    private var tts: TextToSpeech? = null
    private var mediaPlayer: MediaPlayer? = null

    private var currentStationState = mutableStateOf<RadioStation?>(null)
    private var isRadioPlayingState = mutableStateOf(false)
    private var isRadioBufferingState = mutableStateOf(false)
    private var radioErrorState = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        tts = TextToSpeech(this, this)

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
                    onPlayStation = { station -> playRadioStation(station) },
                    onToggleRadio = { toggleRadioPlayback() },
                    onStopRadio = { stopRadio() },
                    onNavigate = { lat, lng, label ->
                        val uri = Uri.parse("geo:$lat,$lng?q=$lat,$lng(${Uri.encode(label)})")
                        val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        runCatching { startActivity(intent) }
                    },
                    onSpeak = { text ->
                        tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "cavira_alert")
                    }
                )
            }
        }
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

        try {
            mediaPlayer = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .build()
                )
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
            } else {
                player.start()
                isRadioPlayingState.value = true
            }
        } else {
            currentStationState.value?.let { playRadioStation(it) }
        }
    }

    private fun stopRadio() {
        releasePlayer()
        isRadioPlayingState.value = false
        isRadioBufferingState.value = false
        radioErrorState.value = null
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
        tts?.stop()
        tts?.shutdown()
        super.onDestroy()
    }
}
