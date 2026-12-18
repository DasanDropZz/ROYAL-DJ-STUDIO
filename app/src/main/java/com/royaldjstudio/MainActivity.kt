package com.royaldjstudio

import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.SeekParameters
import androidx.media3.exoplayer.ExoPlayer
import androidx.documentfile.provider.DocumentFile
import com.royaldjstudio.engine.AudioPcmDecoder
import com.royaldjstudio.engine.BeatAnalyzer
import com.royaldjstudio.engine.AutoMixEngine
import com.royaldjstudio.engine.DeckAudioEffects
import com.royaldjstudio.engine.StemSeparationManager
import com.royaldjstudio.engine.StemMixdown
import kotlinx.coroutines.Job
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val Night = Color(0xFF080812)
private val Panel = Color(0xFF141426)
private val Purple = Color(0xFFB34DFF)
private val Cyan = Color(0xFF38DFFF)
private val Muted = Color(0xFF9292AD)

class MainActivity : ComponentActivity() {
    private var deckA: ExoPlayer? = null
    private var deckB: ExoPlayer? = null
    private var voiceDeckA: ExoPlayer? = null
    private var voiceDeckB: ExoPlayer? = null
    private var effectsA: DeckAudioEffects? = null
    private var effectsB: DeckAudioEffects? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        deckA = ExoPlayer.Builder(this).build()
        deckB = ExoPlayer.Builder(this).build()
        voiceDeckA = ExoPlayer.Builder(this).build()
        voiceDeckB = ExoPlayer.Builder(this).build()
        setContent {
            var trackA by remember { mutableStateOf("LOAD TRACK A") }
            var trackB by remember { mutableStateOf("LOAD TRACK B") }
            var uriA by remember { mutableStateOf<Uri?>(null) }
            var uriB by remember { mutableStateOf<Uri?>(null) }
            var bpmA by remember { mutableStateOf<Double?>(null) }
            var bpmB by remember { mutableStateOf<Double?>(null) }
            var firstBeatA by remember { mutableStateOf(0.0) }
            var firstBeatB by remember { mutableStateOf(0.0) }
            var analysisMessage by remember { mutableStateOf("Load tracks, then analyze their beat grids") }
            var analyzing by remember { mutableStateOf(false) }
            var crossfade by remember { mutableFloatStateOf(0.5f) }
            var bassLevel by remember { mutableFloatStateOf(0.5f) }
            var trebleLevel by remember { mutableFloatStateOf(0.5f) }
            var autoDj by remember { mutableStateOf(false) }
            var playingA by remember { mutableStateOf(false) }
            var playingB by remember { mutableStateOf(false) }
            var loopBeatsA by remember { mutableIntStateOf(0) }
            var loopBeatsB by remember { mutableIntStateOf(0) }
            var loopStartA by remember { mutableLongStateOf(0L) }
            var loopStartB by remember { mutableLongStateOf(0L) }
            var waveformA by remember { mutableStateOf(emptyList<Float>()) }
            var waveformB by remember { mutableStateOf(emptyList<Float>()) }
            var progressA by remember { mutableFloatStateOf(0f) }
            var progressB by remember { mutableFloatStateOf(0f) }
            var queueUris by remember { mutableStateOf(listOf<Uri>()) }
            var queueMessage by remember { mutableStateOf("No tracks in queue") }
            val scope = rememberCoroutineScope()
            LaunchedEffect(playingA, playingB) {
                while (playingA || playingB) {
                    deckA?.let { if (it.duration > 0) progressA = (it.currentPosition.toFloat() / it.duration).coerceIn(0f, 1f) }
                    deckB?.let { if (it.duration > 0) progressB = (it.currentPosition.toFloat() / it.duration).coerceIn(0f, 1f) }
                    kotlinx.coroutines.delay(120)
                }
            }
            var autoMixJob by remember { mutableStateOf<Job?>(null) }
            var stemReadyA by remember { mutableStateOf(false) }
            var stemReadyB by remember { mutableStateOf(false) }
            var stemBusy by remember { mutableStateOf(false) }
            var stemStatus by remember { mutableStateOf("AI STEM SEPARATION • NOT RUN") }
            var voiceGainA by remember { mutableFloatStateOf(1f) }
            var voiceGainB by remember { mutableFloatStateOf(1f) }
            var instrumentGainA by remember { mutableFloatStateOf(1f) }
            var instrumentGainB by remember { mutableFloatStateOf(1f) }

            // Exact decoder seek plus fractional beat duration prevents integer-BPM drift.
            LaunchedEffect(loopBeatsA, loopStartA, bpmA, playingA) {
                val player = deckA
                val tempo = bpmA
                if (loopBeatsA > 0 && playingA && player != null && tempo != null && tempo > 0.0) {
                    player.setSeekParameters(SeekParameters.EXACT)
                    val beatMs = 60_000.0 / tempo
                    val endMs = loopStartA + beatMs * loopBeatsA
                    while (loopBeatsA > 0 && playingA) {
                        if (player.currentPosition.toDouble() >= endMs) player.seekTo(loopStartA)
                        kotlinx.coroutines.delay(8L)
                    }
                }
            }
            LaunchedEffect(loopBeatsB, loopStartB, bpmB, playingB) {
                val player = deckB
                val tempo = bpmB
                if (loopBeatsB > 0 && playingB && player != null && tempo != null && tempo > 0.0) {
                    player.setSeekParameters(SeekParameters.EXACT)
                    val beatMs = 60_000.0 / tempo
                    val endMs = loopStartB + beatMs * loopBeatsB
                    while (loopBeatsB > 0 && playingB) {
                        if (player.currentPosition.toDouble() >= endMs) player.seekTo(loopStartB)
                        kotlinx.coroutines.delay(8L)
                    }
                }
            }
            fun attachEffects() {
                deckA?.let { player ->
                    if (player.audioSessionId != 0) {
                        effectsA?.release()
                        effectsA = DeckAudioEffects(player.audioSessionId).also { it.setBass(bassLevel); it.setTreble(trebleLevel) }
                    }
                }
                deckB?.let { player ->
                    if (player.audioSessionId != 0) {
                        effectsB?.release()
                        effectsB = DeckAudioEffects(player.audioSessionId).also { it.setBass(bassLevel); it.setTreble(trebleLevel) }
                    }
                }
            }

            val pickerA = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
                uri?.let {
                    runCatching { contentResolver.takePersistableUriPermission(it, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION) }
                    uriA = it
                    stemReadyA = false
                    voiceDeckA?.pause(); voiceDeckA?.clearMediaItems()
                    bpmA = null
                    trackA = it.lastPathSegment?.substringAfterLast('/') ?: "TRACK A"
                    deckA?.setMediaItem(MediaItem.fromUri(it))
                    deckA?.prepare()
                    attachEffects()
                }
            }
            val multiPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
                if (uris.isNotEmpty()) {
                    uris.forEach { uri -> runCatching { contentResolver.takePersistableUriPermission(uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION) } }
                    val combined = queueUris + uris
                    queueUris = combined
                    uriA = combined.first()
                    stemReadyA = false
                    voiceDeckA?.pause(); voiceDeckA?.clearMediaItems()
                    deckA?.setMediaItems(combined.map { MediaItem.fromUri(it) })
                    deckA?.prepare()
                    trackA = "${combined.size} TRACK PLAYLIST"
                    queueMessage = "${combined.size} tracks • continuous playback ready"
                }
            }
            val folderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { treeUri ->
                if (treeUri != null) {
                    runCatching { contentResolver.takePersistableUriPermission(treeUri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION) }
                    val found = mutableListOf<Uri>()
                    fun scan(folder: DocumentFile) {
                        folder.listFiles().forEach { item ->
                            if (item.isDirectory) scan(item)
                            else if (item.isFile && (item.type?.startsWith("audio/") == true || item.name?.substringAfterLast('.', "")?.lowercase() in setOf("mp3", "m4a", "aac", "wav", "flac", "ogg", "opus"))) found.add(item.uri)
                        }
                    }
                    runCatching { DocumentFile.fromTreeUri(this@MainActivity, treeUri)?.let { scan(it) } }
                    if (found.isNotEmpty()) {
                        val combined = queueUris + found
                        queueUris = combined
                        uriA = combined.first()
                        deckA?.setMediaItems(combined.map { MediaItem.fromUri(it) })
                        deckA?.prepare()
                        trackA = "${combined.size} TRACK PLAYLIST"
                        queueMessage = "${combined.size} tracks imported from folder"
                    } else queueMessage = "No supported audio files found in selected folder"
                }
            }

            val pickerB = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
                uri?.let {
                    runCatching { contentResolver.takePersistableUriPermission(it, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION) }
                    uriB = it
                    stemReadyB = false
                    voiceDeckB?.pause(); voiceDeckB?.clearMediaItems()
                    bpmB = null
                    trackB = it.lastPathSegment?.substringAfterLast('/') ?: "TRACK B"
                    deckB?.setMediaItem(MediaItem.fromUri(it))
                    deckB?.prepare()
                    attachEffects()
                }
            }

            LaunchedEffect(crossfade, voiceGainA, voiceGainB, instrumentGainA, instrumentGainB) {
                val gainA = (1f - crossfade).coerceIn(0f, 1f)
                val gainB = crossfade.coerceIn(0f, 1f)
                deckA?.volume = gainA * instrumentGainA
                deckB?.volume = gainB * instrumentGainB
                voiceDeckA?.volume = gainA * voiceGainA
                voiceDeckB?.volume = gainB * voiceGainB
            }
            LaunchedEffect(playingA, playingB, stemReadyA, stemReadyB, voiceGainA, voiceGainB, instrumentGainA, instrumentGainB, crossfade) {
                while (playingA || playingB) {
                    if (stemReadyA) voiceDeckA?.let { voice ->
                        val music = deckA
                        if (music?.isPlaying == true) {
                            if (!voice.isPlaying) voice.play()
                            if (kotlin.math.abs(voice.currentPosition - music.currentPosition) > 70L) voice.seekTo(music.currentPosition)
                            voice.playbackParameters = music.playbackParameters
                            val baseGain = if (instrumentGainB > 0.001f) music.volume / instrumentGainB else crossfade
                            voice.volume = (baseGain * voiceGainB).coerceIn(0f, 1f)
                            val baseGain = if (instrumentGainA > 0.001f) music.volume / instrumentGainA else 1f - crossfade
                            voice.volume = (baseGain * voiceGainA).coerceIn(0f, 1f)
                        } else if (voice.isPlaying) voice.pause()
                    }
                    if (stemReadyB) voiceDeckB?.let { voice ->
                        val music = deckB
                        if (music?.isPlaying == true) {
                            if (!voice.isPlaying) voice.play()
                            if (kotlin.math.abs(voice.currentPosition - music.currentPosition) > 70L) voice.seekTo(music.currentPosition)
                            voice.playbackParameters = music.playbackParameters
                        } else if (voice.isPlaying) voice.pause()
                    }
                    kotlinx.coroutines.delay(40L)
                }
                voiceDeckA?.pause()
                voiceDeckB?.pause()
            }
            LaunchedEffect(bassLevel, trebleLevel) {
                effectsA?.setBass(bassLevel); effectsB?.setBass(bassLevel)
                effectsA?.setTreble(trebleLevel); effectsB?.setTreble(trebleLevel)
            }

            fun separateDeck(deck: String) {
                val source = if (deck == "A") uriA else uriB
                if (source == null) { stemStatus = "Load a song on Deck " + deck + " first"; return }
                if (stemBusy) return
                stemBusy = true
                stemStatus = "Deck " + deck + " • starting AI separation"
                scope.launch {
                    try {
                        val result = StemSeparationManager.separateTrack(this@MainActivity, source, deck) { status ->
                            scope.launch { stemStatus = "Deck " + deck + " • " + status }
                        }
                        val instrumental = withContext(Dispatchers.IO) {
                            StemMixdown.createInstrumental(result.stems, java.io.File(result.directory, "instrumental.wav"))
                        }
                        val vocal = result.stems["vocals"] ?: error("Vocal stem missing")
                        val musicPlayer = if (deck == "A") deckA else deckB
                        val voicePlayer = if (deck == "A") voiceDeckA else voiceDeckB
                        val wasPlaying = musicPlayer?.isPlaying == true
                        val position = musicPlayer?.currentPosition ?: 0L
                        musicPlayer?.pause(); voicePlayer?.pause()
                        musicPlayer?.setMediaItem(MediaItem.fromUri(Uri.fromFile(instrumental)))
                        voicePlayer?.setMediaItem(MediaItem.fromUri(Uri.fromFile(vocal)))
                        musicPlayer?.prepare(); voicePlayer?.prepare()
                        musicPlayer?.seekTo(position); voicePlayer?.seekTo(position)
                        if (deck == "A") stemReadyA = true else stemReadyB = true
                        if (wasPlaying) { musicPlayer?.play(); voicePlayer?.play() }
                        stemStatus = "Deck " + deck + " • vocals + instrumental ready (6 AI stems)"
                    } catch (error: Exception) {
                        stemStatus = "Deck " + deck + " • separation failed: " + (error.localizedMessage ?: "unknown error")
                    } finally { stemBusy = false }
                }
            }

            fun analyzeTracks() {
                val a = uriA
                val b = uriB
                if (a == null && b == null) {
                    analysisMessage = "Load at least one audio track first"
                    return
                }
                if (analyzing) return
                analyzing = true
                analysisMessage = "Decoding audio and detecting beat grid…"
                scope.launch {
                    try {
                        val resultA = if (a != null) withContext(Dispatchers.IO) {
                            val pcm = AudioPcmDecoder.decode(this@MainActivity, a)
                            BeatAnalyzer.analyze(pcm.samples, pcm.sampleRate) to makeWaveform(pcm.samples)
                        } else null
                        val resultB = if (b != null) withContext(Dispatchers.IO) {
                            val pcm = AudioPcmDecoder.decode(this@MainActivity, b)
                            BeatAnalyzer.analyze(pcm.samples, pcm.sampleRate) to makeWaveform(pcm.samples)
                        } else null
                        bpmA = resultA?.first?.bpm
                        bpmB = resultB?.first?.bpm
                        firstBeatA = resultA?.first?.firstBeatSeconds ?: 0.0
                        firstBeatB = resultB?.first?.firstBeatSeconds ?: 0.0
                        waveformA = resultA?.second ?: emptyList()
                        waveformB = resultB?.second ?: emptyList()
                        analysisMessage = buildString {
                            append("Analysis complete • ")
                            append(if (a != null) resultA?.first?.let { "A %.1f BPM".format(it.bpm) } ?: "A beat not detected" else "A not loaded")
                            append(" • ")
                            append(if (b != null) resultB?.first?.let { "B %.1f BPM".format(it.bpm) } ?: "B beat not detected" else "B not loaded")
                        }
                    } catch (error: Exception) {
                        analysisMessage = "Audio analysis failed: ${error.localizedMessage ?: "unsupported audio"}"
                    } finally {
                        analyzing = false
                    }
                }
            }

            MaterialTheme(colorScheme = darkColorScheme(background = Night, surface = Panel, primary = Purple)) {
                RaveScreen(
                    trackA = trackA,
                    trackB = trackB,
                    waveformA = waveformA,
                    waveformB = waveformB,
                    progressA = progressA,
                    progressB = progressB,
                    bpmA = bpmA,
                    bpmB = bpmB,
                    analysisMessage = analysisMessage,
                    analyzing = analyzing,
                    crossfade = crossfade,
                    autoDj = autoDj,
                    playingA = playingA,
                    playingB = playingB,
                    loopBeatsA = loopBeatsA,
                    loopBeatsB = loopBeatsB,
                    onLoopA = { beats ->
                        if (loopBeatsA == beats) {
                            loopBeatsA = 0
                        } else if (bpmA == null || bpmA!! <= 0.0) {
                            analysisMessage = "Analyze Deck A BPM before enabling beat loop"
                        } else if (deckA?.mediaItemCount == 0) {
                            analysisMessage = "Load a song on Deck A first"
                        } else {
                            val beatMs = 60_000.0 / bpmA!!
                            val current = deckA?.currentPosition?.toDouble() ?: 0.0
                            val phase = firstBeatA * 1000.0
                            val beatsElapsed = ((current - phase) / beatMs).coerceAtLeast(0.0)
                            val nextBeat = kotlin.math.ceil(beatsElapsed - 0.0001)
                            loopStartA = (phase + nextBeat * beatMs).toLong().coerceAtLeast(0L)
                            loopBeatsA = beats
                            analysisMessage = "Deck A • $beats-beat loop quantized to detected BPM"
                        }
                    },
                    onLoopB = { beats ->
                        if (loopBeatsB == beats) {
                            loopBeatsB = 0
                        } else if (bpmB == null || bpmB!! <= 0.0) {
                            analysisMessage = "Analyze Deck B BPM before enabling beat loop"
                        } else if (deckB?.mediaItemCount == 0) {
                            analysisMessage = "Load a song on Deck B first"
                        } else {
                            val beatMs = 60_000.0 / bpmB!!
                            val current = deckB?.currentPosition?.toDouble() ?: 0.0
                            val phase = firstBeatB * 1000.0
                            val beatsElapsed = ((current - phase) / beatMs).coerceAtLeast(0.0)
                            val nextBeat = kotlin.math.ceil(beatsElapsed - 0.0001)
                            loopStartB = (phase + nextBeat * beatMs).toLong().coerceAtLeast(0L)
                            loopBeatsB = beats
                            analysisMessage = "Deck B • $beats-beat loop quantized to detected BPM"
                        }
                    },
                    onLoadA = { pickerA.launch(arrayOf("audio/*")) },
                    onSeparateA = { separateDeck("A") },
                    onSeparateB = { separateDeck("B") },
                    stemBusy = stemBusy,
                    stemStatus = stemStatus,
                    stemReadyA = stemReadyA,
                    stemReadyB = stemReadyB,
                    voiceGainA = voiceGainA,
                    voiceGainB = voiceGainB,
                    instrumentGainA = instrumentGainA,
                    instrumentGainB = instrumentGainB,
                    onVoiceGainA = { voiceGainA = it },
                    onVoiceGainB = { voiceGainB = it },
                    onInstrumentGainA = { instrumentGainA = it },
                    onInstrumentGainB = { instrumentGainB = it },
                    onVoiceOnlyA = { voiceGainA = 1f; instrumentGainA = 0f },
                    onInstrumentOnlyA = { voiceGainA = 0f; instrumentGainA = 1f },
                    onBothA = { voiceGainA = 1f; instrumentGainA = 1f },
                    onVoiceOnlyB = { voiceGainB = 1f; instrumentGainB = 0f },
                    onInstrumentOnlyB = { voiceGainB = 0f; instrumentGainB = 1f },
                    onBothB = { voiceGainB = 1f; instrumentGainB = 1f },
                    onLoadB = { pickerB.launch(arrayOf("audio/*")) },
                    onSeparateA = { separateDeck("A") },
                    onSeparateB = { separateDeck("B") },
                    stemBusy = stemBusy,
                    stemStatus = stemStatus,
                    stemReadyA = stemReadyA,
                    stemReadyB = stemReadyB,
                    voiceGainA = voiceGainA,
                    voiceGainB = voiceGainB,
                    instrumentGainA = instrumentGainA,
                    instrumentGainB = instrumentGainB,
                    onVoiceGainA = { voiceGainA = it },
                    onVoiceGainB = { voiceGainB = it },
                    onInstrumentGainA = { instrumentGainA = it },
                    onInstrumentGainB = { instrumentGainB = it },
                    queueCount = queueUris.size,
                    queueTracks = queueUris.map { it.lastPathSegment?.substringAfterLast('/') ?: "Audio track" },
                    queueMessage = queueMessage,
                    onQueuePrevious = { deckA?.seekToPreviousMediaItem() },
                    onQueueNext = { deckA?.seekToNextMediaItem() },
                    onAddTracks = { multiPicker.launch(arrayOf("audio/*")) },
                    onAddFolder = { folderPicker.launch(null) },
                    onAnalyze = { analyzeTracks() },
                    onBeatSync = {
                        val sourceA = uriA
                        val sourceB = uriB
                        val playerA = deckA
                        val playerB = deckB
                        if (sourceA == null || sourceB == null || playerA == null || playerB == null) {
                            analysisMessage = "BEAT SYNC • Load songs on both Deck A and Deck B"
                        } else {
                            scope.launch {
                                try {
                                    analysisMessage = "BEAT SYNC • detecting both beat grids…"
                                    val gridA = if (bpmA != null && bpmA!! > 0.0) {
                                        com.royaldjstudio.engine.BeatGrid(bpmA!!, 60.0 / bpmA!!, firstBeatA, 0.5)
                                    } else withContext(Dispatchers.IO) {
                                        val pcm = AudioPcmDecoder.decode(this@MainActivity, sourceA)
                                        BeatAnalyzer.analyze(pcm.samples, pcm.sampleRate)
                                            ?: error("Could not detect Deck A beats")
                                    }
                                    val gridB = if (bpmB != null && bpmB!! > 0.0) {
                                        com.royaldjstudio.engine.BeatGrid(bpmB!!, 60.0 / bpmB!!, firstBeatB, 0.5)
                                    } else withContext(Dispatchers.IO) {
                                        val pcm = AudioPcmDecoder.decode(this@MainActivity, sourceB)
                                        BeatAnalyzer.analyze(pcm.samples, pcm.sampleRate)
                                            ?: error("Could not detect Deck B beats")
                                    }
                                    bpmA = gridA.bpm
                                    bpmB = gridB.bpm
                                    firstBeatA = gridA.firstBeatSeconds
                                    firstBeatB = gridB.firstBeatSeconds
                                    val targetBpm = gridB.bpm.coerceIn(gridA.bpm * 0.92, gridA.bpm * 1.08)
                                    playerB.playbackParameters = androidx.media3.common.PlaybackParameters((targetBpm / gridB.bpm).toFloat())
                                    playerA.setSeekParameters(SeekParameters.EXACT)
                                    playerB.setSeekParameters(SeekParameters.EXACT)
                                    if (!playerA.isPlaying) playerA.play()
                                    val beatMs = 60_000.0 / gridA.bpm
                                    val phaseMs = gridA.firstBeatSeconds * 1000.0
                                    val positionMs = playerA.currentPosition.toDouble()
                                    val elapsedBeats = ((positionMs - phaseMs) / beatMs).coerceAtLeast(0.0)
                                    val nextBeatMs = phaseMs + (kotlin.math.floor(elapsedBeats) + 1.0) * beatMs
                                    val waitMs = (nextBeatMs - positionMs).coerceIn(0.0, beatMs)
                                    analysisMessage = "BEAT SYNC • waiting for Deck A beat…"
                                    kotlinx.coroutines.delay(waitMs.toLong())
                                    playerB.pause()
                                    playerB.seekTo((gridB.firstBeatSeconds * 1000.0).toLong().coerceAtLeast(0L))
                                    playerB.volume = 1f
                                    playerB.play()
                                    playingA = true
                                    playingB = true
                                    analysisMessage = "BEAT SYNC ACTIVE • A %.1f BPM • B matched to %.1f BPM".format(gridA.bpm, targetBpm)
                                } catch (error: Exception) {
                                    analysisMessage = "BEAT SYNC failed: ${error.localizedMessage ?: "beat detection error"}"
                                }
                            }
                        }
                    },
                    onCrossfade = { crossfade = it },
                    bassLevel = bassLevel,
                    trebleLevel = trebleLevel,
                    onBassChange = { bassLevel = it },
                    onTrebleChange = { trebleLevel = it },
                    onAutoDj = { enabled ->
                        if (!enabled) {
                            autoMixJob?.cancel()
                            autoMixJob = null
                            autoDj = false
                            deckA?.pause()
                            deckB?.pause()
                            deckA?.volume = 1f
                            deckB?.volume = 0f
                            playingA = false
                            playingB = false
                            analysisMessage = "Auto DJ stopped"
                        } else if (queueUris.size < 2 && (uriA == null || uriB == null)) {
                            analysisMessage = "Add at least two queue tracks, or load two tracks and analyze them before Auto DJ"
                        } else {
                            autoDj = true
                            autoMixJob?.cancel()
                            autoMixJob = scope.launch {
                                try {
                                    if (queueUris.size >= 2) {
                                        playingA = true
                                        playingB = true
                                        AutoMixEngine.mixQueue(this@MainActivity, deckA ?: error("Deck A unavailable"), deckB ?: error("Deck B unavailable"), queueUris, effectsA, effectsB, bassLevel) { status -> analysisMessage = status }
                                        playingA = queueUris.size % 2 == 1
                                        playingB = !playingA
                                    } else {
                                        // Auto DJ must not silently depend on the user pressing Analyze first.
                                        // Analyze both loaded decks here when their beat grids are missing.
                                        var tempoA = bpmA
                                        var tempoB = bpmB
                                        var beatA = firstBeatA
                                        var beatB = firstBeatB
                                        if (tempoA == null || tempoB == null) {
                                            analysisMessage = "AUTO DJ • analyzing both loaded tracks…"
                                            val sourceA = uriA ?: error("Load a song on Deck A first")
                                            val sourceB = uriB ?: error("Load a song on Deck B first")
                                            val analyzedA = withContext(Dispatchers.IO) {
                                                val pcm = AudioPcmDecoder.decode(this@MainActivity, sourceA)
                                                BeatAnalyzer.analyze(pcm.samples, pcm.sampleRate)
                                                    ?: error("Could not detect a beat in Deck A")
                                            }
                                            val analyzedB = withContext(Dispatchers.IO) {
                                                val pcm = AudioPcmDecoder.decode(this@MainActivity, sourceB)
                                                BeatAnalyzer.analyze(pcm.samples, pcm.sampleRate)
                                                    ?: error("Could not detect a beat in Deck B")
                                            }
                                            tempoA = analyzedA.bpm
                                            tempoB = analyzedB.bpm
                                            beatA = analyzedA.firstBeatSeconds
                                            beatB = analyzedB.firstBeatSeconds
                                            bpmA = tempoA
                                            bpmB = tempoB
                                            firstBeatA = beatA
                                            firstBeatB = beatB
                                            analysisMessage = "AUTO DJ • beat analysis ready • A %.1f BPM / B %.1f BPM".format(tempoA, tempoB)
                                        }
                                        val gridA = com.royaldjstudio.engine.BeatGrid(
                                            bpm = tempoA ?: error("Deck A BPM unavailable"),
                                            beatPeriodSeconds = 60.0 / (tempoA ?: error("Deck A BPM unavailable")),
                                            firstBeatSeconds = beatA,
                                            confidence = 0.5
                                        )
                                        val gridB = com.royaldjstudio.engine.BeatGrid(
                                            bpm = tempoB ?: error("Deck B BPM unavailable"),
                                            beatPeriodSeconds = 60.0 / (tempoB ?: error("Deck B BPM unavailable")),
                                            firstBeatSeconds = beatB,
                                            confidence = 0.5
                                        )
                                        AutoMixEngine.mixOnce(
                                            deckA = deckA ?: error("Deck A unavailable"),
                                            deckB = deckB ?: error("Deck B unavailable"),
                                            gridA = gridA,
                                            gridB = gridB,
                                            outgoingGain = 1f,
                                            incomingGain = 1f,
                                            outgoingEffects = effectsA,
                                            incomingEffects = effectsB,
                                            baseBass = bassLevel
                                        ) { status -> analysisMessage = status }
                                        playingA = false
                                        playingB = true
                                    }
                                } catch (cancelled: kotlinx.coroutines.CancellationException) {
                                    throw cancelled
                                } catch (error: Exception) {
                                    analysisMessage = "Auto DJ stopped: " + (error.localizedMessage ?: "mix error")
                                } finally {
                                    autoDj = false
                                }
                            }
                        }
                    },
                    onPlayA = {
                        if (uriA != null) {
                            if (deckA?.isPlaying == true) { deckA?.pause(); playingA = false }
                            else { deckA?.play(); if (stemReadyA) voiceDeckA?.play(); playingA = true }
                        }
                    },
                    onPlayB = {
                        if (uriB != null) {
                            if (deckB?.isPlaying == true) { deckB?.pause(); playingB = false }
                            else { deckB?.play(); if (stemReadyB) voiceDeckB?.play(); playingB = true }
                        }
                    }
                )
            }
        }
    }

    override fun onDestroy() {
        effectsA?.release()
        effectsB?.release()
        deckA?.release()
        deckB?.release()
        voiceDeckA?.release()
        voiceDeckB?.release()
        deckA = null
        deckB = null
        voiceDeckA = null
        voiceDeckB = null
        super.onDestroy()
    }
}

@Composable
private fun RaveScreen(
    trackA: String,
    trackB: String,
    waveformA: List<Float>,
    waveformB: List<Float>,
    progressA: Float,
    progressB: Float,
    queueCount: Int,
    queueTracks: List<String>,
    queueMessage: String,
    onQueuePrevious: () -> Unit,
    onQueueNext: () -> Unit,
    onAddTracks: () -> Unit,
    onAddFolder: () -> Unit,
    bpmA: Double?,
    bpmB: Double?,
    analysisMessage: String,
    analyzing: Boolean,
    crossfade: Float,
    bassLevel: Float,
    trebleLevel: Float,
    onBassChange: (Float) -> Unit,
    onTrebleChange: (Float) -> Unit,
    autoDj: Boolean,
    playingA: Boolean,
    playingB: Boolean,
    loopBeatsA: Int,
    loopBeatsB: Int,
    onLoopA: (Int) -> Unit,
    onLoopB: (Int) -> Unit,
    onLoadA: () -> Unit,
    onLoadB: () -> Unit,
    onSeparateA: () -> Unit,
    onSeparateB: () -> Unit,
    stemBusy: Boolean,
    stemStatus: String,
    stemReadyA: Boolean,
    stemReadyB: Boolean,
    voiceGainA: Float,
    voiceGainB: Float,
    instrumentGainA: Float,
    instrumentGainB: Float,
    onVoiceGainA: (Float) -> Unit,
    onVoiceGainB: (Float) -> Unit,
    onInstrumentGainA: (Float) -> Unit,
    onInstrumentGainB: (Float) -> Unit,
    onVoiceOnlyA: () -> Unit,
    onInstrumentOnlyA: () -> Unit,
    onBothA: () -> Unit,
    onVoiceOnlyB: () -> Unit,
    onInstrumentOnlyB: () -> Unit,
    onBothB: () -> Unit,
    onAnalyze: () -> Unit,
    onBeatSync: () -> Unit,
    onCrossfade: (Float) -> Unit,
    onAutoDj: (Boolean) -> Unit,
    onPlayA: () -> Unit,
    onPlayB: () -> Unit
) {
    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF100B25), Night, Color(0xFF080D1A))))) {
        Column(
            Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()
                .verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(15.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                Column {
                    Text("ROYAL", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Black, letterSpacing = 5.sp)
                    Text("RAVE DJ", color = Purple, fontSize = 27.sp, fontWeight = FontWeight.Black, letterSpacing = 2.sp)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("LIVE MIX ENGINE", color = Cyan, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
                    Text("MOBILE EDITION", color = Muted, fontSize = 9.sp)
                }
            }
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Panel).padding(14.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("PLAYLIST QUEUE", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
                    Text("$queueCount TRACKS", color = Cyan, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }
                Text(queueMessage, color = Muted, fontSize = 10.sp)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onAddTracks, modifier = Modifier.weight(1f), contentPadding = PaddingValues(5.dp)) { Text("＋ ADD SONGS", fontSize = 10.sp) }
                    OutlinedButton(onClick = onAddFolder, modifier = Modifier.weight(1f), contentPadding = PaddingValues(5.dp)) { Text("▣ ADD FOLDER", fontSize = 10.sp) }
                }
                if (queueTracks.isNotEmpty()) {
                    queueTracks.take(5).forEachIndexed { index, name ->
                        Text("${index + 1}. $name", color = if (index == 0) Cyan else Muted, fontSize = 9.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = onQueuePrevious, modifier = Modifier.weight(1f), contentPadding = PaddingValues(3.dp)) { Text("|◀ PREVIOUS", fontSize = 9.sp) }
                        OutlinedButton(onClick = onQueueNext, modifier = Modifier.weight(1f), contentPadding = PaddingValues(3.dp)) { Text("NEXT ▶|", fontSize = 9.sp) }
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                DeckCard("DECK A", trackA, bpmA, playingA, waveformA, progressA, Cyan, loopBeatsA, onLoopA, onLoadA, onPlayA, Modifier.weight(1f))
                DeckCard("DECK B", trackB, bpmB, playingB, waveformB, progressB, Purple, loopBeatsB, onLoopB, onLoadB, onPlayB, Modifier.weight(1f))
            }
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Panel).padding(16.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                Text("AI STEM MIXER • HTDEMUCS 6-SOURCE", color = Color.White, fontWeight = FontWeight.Black, fontSize = 12.sp)
                Text(stemStatus, color = Cyan, fontSize = 10.sp)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = onSeparateA, enabled = !stemBusy, modifier = Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = Cyan, contentColor = Night)) {
                        Text(if (stemReadyA) "REBUILD A STEMS" else "SEPARATE DECK A", fontSize = 9.sp, fontWeight = FontWeight.Black)
                    }
                    Button(onClick = onSeparateB, enabled = !stemBusy, modifier = Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = Purple, contentColor = Night)) {
                        Text(if (stemReadyB) "REBUILD B STEMS" else "SEPARATE DECK B", fontSize = 9.sp, fontWeight = FontWeight.Black)
                    }
                }
                Text("DECK A OUTPUT MODE", color = Cyan, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    OutlinedButton(onClick = onVoiceOnlyA, modifier = Modifier.weight(1f), contentPadding = PaddingValues(2.dp)) { Text("VOICE ONLY", fontSize = 8.sp) }
                    OutlinedButton(onClick = onInstrumentOnlyA, modifier = Modifier.weight(1f), contentPadding = PaddingValues(2.dp)) { Text("INSTRUMENT", fontSize = 8.sp) }
                    OutlinedButton(onClick = onBothA, modifier = Modifier.weight(1f), contentPadding = PaddingValues(2.dp)) { Text("BOTH", fontSize = 8.sp) }
                }
                Text("DECK A • VOICE", color = Cyan, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                Slider(value = voiceGainA, onValueChange = onVoiceGainA)
                Text("DECK A • INSTRUMENTS", color = Cyan, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                Slider(value = instrumentGainA, onValueChange = onInstrumentGainA)
                Text("DECK B OUTPUT MODE", color = Purple, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    OutlinedButton(onClick = onVoiceOnlyB, modifier = Modifier.weight(1f), contentPadding = PaddingValues(2.dp)) { Text("VOICE ONLY", fontSize = 8.sp) }
                    OutlinedButton(onClick = onInstrumentOnlyB, modifier = Modifier.weight(1f), contentPadding = PaddingValues(2.dp)) { Text("INSTRUMENT", fontSize = 8.sp) }
                    OutlinedButton(onClick = onBothB, modifier = Modifier.weight(1f), contentPadding = PaddingValues(2.dp)) { Text("BOTH", fontSize = 8.sp) }
                }
                Text("DECK B • VOICE", color = Purple, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                Slider(value = voiceGainB, onValueChange = onVoiceGainB)
                Text("DECK B • INSTRUMENTS", color = Purple, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                Slider(value = instrumentGainB, onValueChange = onInstrumentGainB)
                Text("Voice and instrumental audio are separated on-device. First use requires the AI model download.", color = Muted, fontSize = 9.sp)
            }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp))
                    .background(Brush.linearGradient(listOf(Color(0xFF201538), Color(0xFF101B2D))))
                    .border(1.dp, Purple.copy(alpha = 0.45f), RoundedCornerShape(22.dp)).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("BEAT ANALYSIS", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
                    Text(if (analyzing) "ANALYZING" else "OFFLINE ENGINE", color = Cyan, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                }
                Text(analysisMessage, color = Muted, fontSize = 11.sp)
                Button(onClick = onAnalyze, enabled = !analyzing, modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = Purple, contentColor = Night)) {
                    if (analyzing) CircularProgressIndicator(modifier = Modifier.size(17.dp), strokeWidth = 2.dp, color = Night)
                    else Text("ANALYZE TRACKS", fontWeight = FontWeight.Black)
                }
                OutlinedButton(onClick = onBeatSync, enabled = !analyzing, modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Cyan)) {
                    Text("♫  BEAT SYNC • ALIGN DECK A + B", fontWeight = FontWeight.Black)
                }
            }
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Panel).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("CROSSFADER", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp, letterSpacing = 1.sp)
                    Text("${((1f-crossfade)*100).toInt()} : ${(crossfade*100).toInt()}", color = Cyan, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
                Slider(value = crossfade, onValueChange = onCrossfade, colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = Purple, inactiveTrackColor = Color(0xFF34344C)))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("DECK A", color = Cyan, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    Text("DECK B", color = Purple, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                }
            }
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Panel).padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("MASTER EQ • DEVICE DSP", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp, letterSpacing = 1.sp)
                Text("Bass and treble effects depend on Android audio hardware support.", color = Muted, fontSize = 9.sp)
                Text("BASS", color = Cyan, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                Slider(value = bassLevel, onValueChange = onBassChange, colors = SliderDefaults.colors(thumbColor = Cyan, activeTrackColor = Cyan))
                Text("TREBLE", color = Purple, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                Slider(value = trebleLevel, onValueChange = onTrebleChange, colors = SliderDefaults.colors(thumbColor = Purple, activeTrackColor = Purple))
            }
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
                    .background(if (autoDj) Brush.horizontalGradient(listOf(Color(0xFF51218B), Color(0xFF123B59))) else Brush.horizontalGradient(listOf(Color(0xFF21152F), Color(0xFF182338))))
                    .border(1.dp, if (autoDj) Cyan else Purple.copy(alpha = .4f), RoundedCornerShape(18.dp))
                    .clickable { onAutoDj(!autoDj) }.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text("SMART AI AUTO DJ", color = Color.White, fontWeight = FontWeight.Black, fontSize = 17.sp, letterSpacing = 1.sp)
                    Text(if (autoDj) "SMART MIX RUNNING • CONTINUOUS AUTO MIX" else "ADD 2+ SONGS • SMART ORDER • START AUTO DJ", color = Muted, fontSize = 9.sp)
                }
                Box(Modifier.size(44.dp).clip(CircleShape).background(if (autoDj) Cyan else Purple), contentAlignment = Alignment.Center) {
                    Text(if (autoDj) "ON" else "OFF", color = Night, fontWeight = FontWeight.Black, fontSize = 11.sp)
                }
            }
            Text("ROYAL RAVE DJ • DEVELOPMENT BUILD", color = Color(0xFF65657D), fontSize = 9.sp, letterSpacing = 2.sp, modifier = Modifier.align(Alignment.CenterHorizontally))
        }
    }
}

@Composable
private fun DeckCard(
    label: String,
    track: String,
    bpm: Double?,
    playing: Boolean,
    waveform: List<Float>,
    progress: Float,
    accent: Color,
    loopBeats: Int,
    onLoopSelect: (Int) -> Unit,
    onLoad: () -> Unit,
    onPlay: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier.clip(RoundedCornerShape(20.dp)).background(Panel)
            .border(1.dp, accent.copy(alpha = .55f), RoundedCornerShape(20.dp)).padding(13.dp),
        verticalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, color = accent, fontSize = 11.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
            Text("●", color = if (playing) Color(0xFF55F59A) else Muted, fontSize = 10.sp)
        }
        Box(Modifier.fillMaxWidth().aspectRatio(1f).clip(CircleShape).background(Brush.radialGradient(listOf(accent.copy(alpha = .4f), Color(0xFF171727), Color(0xFF090910)))).border(2.dp, accent.copy(alpha = .75f), CircleShape), contentAlignment = Alignment.Center) {
            Box(Modifier.fillMaxWidth(.55f).aspectRatio(1f).clip(CircleShape).background(Color(0xFF080812)).border(1.dp, accent, CircleShape), contentAlignment = Alignment.Center) {
                Text("R", color = accent, fontSize = 32.sp, fontWeight = FontWeight.Black)
            }
        }
        Canvas(Modifier.fillMaxWidth().height(38.dp)) {
            if (waveform.isNotEmpty()) {
                val step = size.width / waveform.size
                waveform.forEachIndexed { index, amp ->
                    val h = (amp.coerceIn(0.04f, 1f) * size.height * 0.9f).coerceAtLeast(2f)
                    val x = index * step + step / 2f
                    drawLine(accent.copy(alpha = if (index.toFloat() / waveform.size <= progress) 1f else 0.42f), androidx.compose.ui.geometry.Offset(x, (size.height-h)/2f), androidx.compose.ui.geometry.Offset(x, (size.height+h)/2f), strokeWidth = (step*0.58f).coerceAtLeast(1f), cap = StrokeCap.Round)
                }
                val px = size.width * progress
                drawLine(Color.White, androidx.compose.ui.geometry.Offset(px, 0f), androidx.compose.ui.geometry.Offset(px, size.height), strokeWidth = 1.5f)
            } else {
                repeat(36) { index ->
                    val h = (0.15f + ((index * 37) % 83) / 100f) * size.height
                    val x = index * size.width / 36f
                    drawLine(accent.copy(alpha = 0.25f), androidx.compose.ui.geometry.Offset(x, (size.height-h)/2f), androidx.compose.ui.geometry.Offset(x, (size.height+h)/2f), strokeWidth = 2f, cap = StrokeCap.Round)
                }
            }
        }
        Text(track, color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis, minLines = 2)
        Text(bpm?.let { "%.1f BPM".format(it) } ?: "BPM --", color = accent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        Text("BEAT LOOP", color = Muted, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            listOf(2, 4, 8, 16).forEach { beats ->
                val selected = loopBeats == beats
                OutlinedButton(
                    onClick = { onLoopSelect(beats) },
                    modifier = Modifier.weight(1f).height(32.dp),
                    contentPadding = PaddingValues(0.dp),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = if (selected) accent else Color.Transparent,
                        contentColor = if (selected) Night else accent
                    ),
                    border = androidx.compose.foundation.BorderStroke(1.dp, accent.copy(alpha = if (selected) 1f else 0.55f))
                ) { Text("$beats", fontSize = 10.sp, fontWeight = FontWeight.Black) }
            }
        }
        Text(if (loopBeats > 0) "$loopBeats BEAT LOOP ACTIVE • TAP AGAIN TO OFF" else "LOOP OFF", color = if (loopBeats > 0) accent else Muted, fontSize = 8.sp, fontWeight = FontWeight.Bold)
        Button(onClick = onLoad, modifier = Modifier.fillMaxWidth().height(36.dp), contentPadding = PaddingValues(4.dp), colors = ButtonDefaults.buttonColors(containerColor = accent.copy(alpha = .18f), contentColor = accent)) {
            Text("＋ LOAD", fontSize = 10.sp, fontWeight = FontWeight.Black)
        }
        Button(onClick = onPlay, modifier = Modifier.fillMaxWidth().height(36.dp), contentPadding = PaddingValues(4.dp), colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Night)) {
            Text(if (playing) "Ⅱ PAUSE" else "▶ PLAY", fontSize = 10.sp, fontWeight = FontWeight.Black)
        }
    }
}


private fun makeWaveform(samples: FloatArray, bars: Int = 56): List<Float> {
    if (samples.isEmpty()) return emptyList()
    return List(bars) { index ->
        val start = index * samples.size / bars
        val end = ((index + 1) * samples.size / bars).coerceAtLeast(start + 1).coerceAtMost(samples.size)
        var peak = 0f
        for (i in start until end) peak = maxOf(peak, kotlin.math.abs(samples[i]))
        peak.coerceIn(0f, 1f)
    }
}
