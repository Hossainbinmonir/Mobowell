package com.example.engine

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.example.data.DeskWellRepository
import com.example.domain.Category
import com.example.domain.Delivery
import com.example.domain.Language
import com.example.domain.Settings
import com.example.domain.VoiceDescriptor
import com.example.domain.VoiceMode
import com.example.domain.VoicePackId
import com.example.domain.newUuid
import com.example.domain.packClipAssetPath
import com.example.domain.pickAudio
import com.example.domain.voiceMatchesLanguage
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.util.Locale
import kotlin.coroutines.resume

class VoicePlayer(
    private val context: Context,
    private val repository: DeskWellRepository,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val queue = ArrayDeque<suspend () -> Unit>()
    private var busy = false
    private var activeMediaPlayer: MediaPlayer? = null

    private var tts: TextToSpeech? = null
    private var ttsReadyDeferred: CompletableDeferred<Boolean>? = null

    private val _playing = MutableStateFlow(false)
    val playing: StateFlow<Boolean> = _playing.asStateFlow()

    private fun ensureTts(): CompletableDeferred<Boolean> {
        ttsReadyDeferred?.let { return it }
        val deferred = CompletableDeferred<Boolean>()
        ttsReadyDeferred = deferred
        tts = TextToSpeech(context.applicationContext) { status ->
            deferred.complete(status == TextToSpeech.SUCCESS)
        }
        return deferred
    }

    suspend fun getSystemVoices(): List<VoiceDescriptor> {
        val ready = withTimeoutOrNull(2500L) { ensureTts().await() } ?: false
        if (!ready) return emptyList()
        val engine = tts ?: return emptyList()
        return runCatching {
            engine.voices.orEmpty()
                .map { v ->
                    VoiceDescriptor(
                        id = v.name,
                        name = v.name,
                        lang = v.locale.toLanguageTag(),
                        provider = "system",
                        offline = !v.isNetworkConnectionRequired,
                    )
                }
                .sortedBy { it.name }
        }.getOrDefault(emptyList())
    }

    fun stop() {
        queue.clear()
        runCatching {
            activeMediaPlayer?.apply {
                if (isPlaying) stop()
                release()
            }
        }
        activeMediaPlayer = null
        runCatching { tts?.stop() }
        busy = false
        _playing.value = false
    }

    private fun enqueue(task: suspend () -> Unit) {
        scope.launch {
            queue.addLast(task)
            pump()
        }
    }

    private suspend fun pump() {
        if (busy) return
        val next = queue.removeFirstOrNull() ?: return
        busy = true
        _playing.value = true
        runCatching { next() }
        busy = false
        _playing.value = false
        pump()
    }

    fun playDelivery(d: Delivery, settings: Settings) {
        val v = d.voice
        if (v.mode == VoiceMode.NONE) return
        val master = settings.masterVolume.coerceIn(0f, 1f)
        val profile = settings.voiceProfiles.firstOrNull {
            it.id == (v.profileId ?: settings.defaultVoiceProfileId)
        } ?: settings.voiceProfiles.firstOrNull()

        val fallbackSpeak: suspend () -> Unit = {
            speakText(
                text = d.message,
                language = d.language,
                voiceName = profile?.voiceName,
                rate = profile?.rate ?: 1f,
                pitch = profile?.pitch ?: 1f,
                volume = ((profile?.volume ?: 1f) * v.volume * master).coerceIn(0f, 1f),
            )
        }

        enqueue {
            when (v.mode) {
                VoiceMode.PACK -> {
                    val path = packClipAssetPath(v.packId, d.category, d.language)
                    val ok = playAssetPath(path, (v.volume * master).coerceIn(0f, 1f))
                    if (!ok) fallbackSpeak()
                }
                VoiceMode.AUDIO -> {
                    val assets = repository.listAudioAssets()
                    val picked = pickAudio(v, assets.map { it.id }.toSet())
                    val file = picked?.let { repository.getAudioFile(it) }
                    val ok = if (file != null) playFile(file, (v.volume * master).coerceIn(0f, 1f)) else false
                    if (!ok) fallbackSpeak()
                }
                VoiceMode.TTS -> fallbackSpeak()
                VoiceMode.NONE -> Unit
            }
        }
    }

    fun previewPack(packId: VoicePackId, category: Category, language: Language, volume: Float) {
        stop()
        val path = packClipAssetPath(packId, category, language)
        enqueue {
            playAssetPath(path, volume.coerceIn(0f, 1f))
        }
    }

    fun previewSpeech(
        text: String,
        language: Language,
        voiceName: String?,
        rate: Float,
        pitch: Float,
        volume: Float,
    ) {
        stop()
        enqueue {
            speakText(text, language, voiceName, rate, pitch, volume.coerceIn(0f, 1f))
        }
    }

    fun previewAudioAsset(assetId: String, volume: Float) {
        stop()
        enqueue {
            val file = repository.getAudioFile(assetId)
            if (file != null) playFile(file, volume.coerceIn(0f, 1f))
        }
    }

    private suspend fun playAssetPath(assetPath: String, volume: Float): Boolean =
        suspendCancellableCoroutine { cont ->
            runCatching {
                val afd = context.assets.openFd(assetPath)
                val mp = MediaPlayer().apply {
                    setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ASSISTANCE_ACCESSIBILITY)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .build(),
                    )
                    setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                    afd.close()
                    setVolume(volume, volume)
                    setOnCompletionListener { player ->
                        runCatching { player.release() }
                        if (activeMediaPlayer === player) activeMediaPlayer = null
                        if (cont.isActive) cont.resume(true)
                    }
                    setOnErrorListener { player, _, _ ->
                        runCatching { player.release() }
                        if (activeMediaPlayer === player) activeMediaPlayer = null
                        if (cont.isActive) cont.resume(false)
                        true
                    }
                    prepare()
                    activeMediaPlayer = this
                    start()
                }
                cont.invokeOnCancellation {
                    runCatching {
                        if (mp.isPlaying) mp.stop()
                        mp.release()
                    }
                    if (activeMediaPlayer === mp) activeMediaPlayer = null
                }
            }.onFailure {
                if (cont.isActive) cont.resume(false)
            }
        }

    private suspend fun playFile(file: File, volume: Float): Boolean =
        suspendCancellableCoroutine { cont ->
            runCatching {
                val mp = MediaPlayer().apply {
                    setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ASSISTANCE_ACCESSIBILITY)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .build(),
                    )
                    setDataSource(file.absolutePath)
                    setVolume(volume, volume)
                    setOnCompletionListener { player ->
                        runCatching { player.release() }
                        if (activeMediaPlayer === player) activeMediaPlayer = null
                        if (cont.isActive) cont.resume(true)
                    }
                    setOnErrorListener { player, _, _ ->
                        runCatching { player.release() }
                        if (activeMediaPlayer === player) activeMediaPlayer = null
                        if (cont.isActive) cont.resume(false)
                        true
                    }
                    prepare()
                    activeMediaPlayer = this
                    start()
                }
                cont.invokeOnCancellation {
                    runCatching {
                        if (mp.isPlaying) mp.stop()
                        mp.release()
                    }
                    if (activeMediaPlayer === mp) activeMediaPlayer = null
                }
            }.onFailure {
                if (cont.isActive) cont.resume(false)
            }
        }

    private suspend fun speakText(
        text: String,
        language: Language,
        voiceName: String?,
        rate: Float,
        pitch: Float,
        volume: Float,
    ) {
        val ready = withTimeoutOrNull(2500L) { ensureTts().await() } ?: false
        if (!ready) return
        val engine = tts ?: return

        suspendCancellableCoroutine<Unit> { cont ->
            val utteranceId = newUuid()
            engine.setSpeechRate(rate.coerceIn(0.5f, 2f))
            engine.setPitch(pitch.coerceIn(0.25f, 2f))
            val voices = runCatching { engine.voices.orEmpty() }.getOrDefault(emptyList())
            val selected = voices.firstOrNull { voiceName != null && it.name == voiceName }
                ?: voices.firstOrNull { voiceMatchesLanguage(it.locale.toLanguageTag(), language) }
            if (selected != null) {
                runCatching { engine.voice = selected }
            } else {
                runCatching { engine.language = Locale.forLanguageTag(language.bcp47) }
            }
            engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(id: String?) {}
                override fun onDone(id: String?) {
                    if (id == utteranceId && cont.isActive) cont.resume(Unit)
                }

                @Deprecated("Deprecated in Java")
                override fun onError(id: String?) {
                    if (id == utteranceId && cont.isActive) cont.resume(Unit)
                }

                override fun onError(id: String?, errorCode: Int) {
                    if (id == utteranceId && cont.isActive) cont.resume(Unit)
                }
            })
            val params = Bundle().apply {
                putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, volume.coerceIn(0f, 1f))
            }
            val code = engine.speak(text, TextToSpeech.QUEUE_FLUSH, params, utteranceId)
            if (code != TextToSpeech.SUCCESS && cont.isActive) {
                cont.resume(Unit)
            }
            cont.invokeOnCancellation {
                runCatching { engine.stop() }
            }
        }
    }
}
