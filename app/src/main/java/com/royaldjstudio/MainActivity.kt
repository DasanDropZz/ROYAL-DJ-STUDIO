package com.royaldjstudio

import android.Manifest
import android.app.AlertDialog
import android.content.pm.PackageManager
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.media.MediaRecorder
import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.Virtualizer
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.Environment
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.widget.*
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import java.io.File
import java.util.Locale
import kotlin.math.sqrt

class MainActivity : ComponentActivity() {
    private lateinit var deckA: ExoPlayer
    private lateinit var deckB: ExoPlayer
    private var eqA: Equalizer? = null
    private var eqB: Equalizer? = null
    private var bassA: BassBoost? = null
    private var bassB: BassBoost? = null
    private var virtualA: Virtualizer? = null
    private var virtualB: Virtualizer? = null
    private var recorder: MediaRecorder? = null
    private var recordFile: File? = null
    private var cross = 50
    private data class BeatLoopState(
        val player: ExoPlayer,
        val engine: PcmBeatCutEngine,
        val startMs: Long,
        val endMs: Long,
        val originalPositionMs: Long,
        val wasPlaying: Boolean,
        val beats: Int
    )
    private val beatLoops = mutableMapOf<String, BeatLoopState>()
    private var deckAUri: Uri? = null
    private var deckBUri: Uri? = null
    private var bpmA = 120f
    private var bpmB = 120f
    private lateinit var status: TextView
    private lateinit var trackA: TextView
    private lateinit var trackB: TextView
    private lateinit var seekA: SeekBar
    private lateinit var seekB: SeekBar
    private lateinit var timeA: TextView
    private lateinit var timeB: TextView
    private lateinit var low: SeekBar
    private lateinit var mid: SeekBar
    private lateinit var high: SeekBar
    private lateinit var recordBtn: Button
    private data class DeckStemState(
        val files: Map<String, File>,
        val players: MutableMap<String, ExoPlayer>,
        var mode: String = "ORIGINAL"
    )
    private val deckStemStates = mutableMapOf<String, DeckStemState>()
    private val processingDecks = mutableSetOf<String>()
    private val uiHandler = Handler(Looper.getMainLooper())

    private val chooseA = registerForActivityResult(ActivityResultContracts.OpenDocument()) { it?.let { load(deckA, it, true) } }
    private val chooseB = registerForActivityResult(ActivityResultContracts.OpenDocument()) { it?.let { load(deckB, it, false) } }
    private val micPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { if (it) startRecording() else status.text = "Microphone permission denied" }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = 0xFF0C0D12.toInt()
        window.navigationBarColor = 0xFF0C0D12.toInt()
        deckA = ExoPlayer.Builder(this).build()
        deckB = ExoPlayer.Builder(this).build()
        buildUi()
        deckA.addListener(playerListener(true))
        deckB.addListener(playerListener(false))
    }

    private fun dp(n: Int) = (n * resources.displayMetrics.density).toInt()
    private fun panel() = GradientDrawable().apply { setColor(0xFF1B1D25.toInt()); cornerRadius = dp(17).toFloat(); setStroke(dp(1), 0xFF6B542D.toInt()) }
    private fun txt(s: String, size: Float = 12f, color: Int = 0xFFF5F0E5.toInt(), bold: Boolean = false) = TextView(this).apply {
        text = s; textSize = size; setTextColor(color); gravity = Gravity.CENTER
        if (bold) setTypeface(null, Typeface.BOLD)
    }
    private fun btn(s: String, gold: Boolean = false, action: () -> Unit) = Button(this).apply {
        text = s; textSize = 11f; isAllCaps = false
        setTextColor(if (gold) 0xFF17130B.toInt() else 0xFFFFD36A.toInt())
        background = GradientDrawable().apply { setColor(if (gold) 0xFFFFC857.toInt() else 0xFF30323B.toInt()); cornerRadius = dp(11).toFloat(); if (!gold) setStroke(dp(1), 0xFF756039.toInt()) }
        setOnClickListener { action() }
    }
    private fun card() = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; background = panel(); setPadding(dp(11), dp(11), dp(11), dp(11)) }
    private fun heading(s: String) = txt(s, 11f, 0xFFFFC857.toInt(), true).apply { gravity = Gravity.START; setPadding(dp(3), dp(14), 0, dp(7)) }
    private fun gap(parent: LinearLayout, h: Int = 6) { parent.addView(View(this), LinearLayout.LayoutParams(1, dp(h))) }

    private fun buildUi() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(dp(10), dp(8), dp(10), dp(8))
            setBackgroundColor(0xFF07090F.toInt())
        }
        val left = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val rightContent = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(7), dp(2), dp(2), dp(8)) }
        val rightScroll = ScrollView(this).apply { isFillViewport = true; addView(rightContent) }
        root.addView(left, LinearLayout.LayoutParams(0, -1, 1.72f).apply { marginEnd = dp(7) })
        root.addView(rightScroll, LinearLayout.LayoutParams(0, -1, 1f))

        val header = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val brand = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        brand.addView(txt("♛  ROYAL", 13f, 0xFFFFC857.toInt(), true).apply { gravity = Gravity.START })
        brand.addView(txt("DJ STUDIO  •  PRO MIX CONSOLE", 19f, 0xFFF8F2E7.toInt(), true).apply { gravity = Gravity.START })
        header.addView(brand, LinearLayout.LayoutParams(0, -2, 1f))
        header.addView(txt("● LIVE DECKS", 10f, 0xFF72E6B0.toInt(), true))
        left.addView(header)
        status = txt("READY • LOAD TRACKS TO START", 9f, 0xFFFFD36A.toInt(), true)
        status.gravity = Gravity.START
        left.addView(status, LinearLayout.LayoutParams(-1, dp(24)))

        val decks = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        decks.addView(makeDeck(true), LinearLayout.LayoutParams(0, -1, 1f).apply { marginEnd = dp(5) })
        decks.addView(makeDeck(false), LinearLayout.LayoutParams(0, -1, 1f).apply { marginStart = dp(5) })
        left.addView(decks, LinearLayout.LayoutParams(-1, 0, 1f))

        left.addView(heading("MASTER MIXER  •  CROSSFADE"))
        val mixer = card().apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        mixer.addView(txt("A", 11f, 0xFF29BFFF.toInt(), true), LinearLayout.LayoutParams(dp(22), dp(36)))
        mixer.addView(SeekBar(this).apply {
            max = 100; progress = 50
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar?, p: Int, user: Boolean) { cross = p; applyCrossfade() }
                override fun onStartTrackingTouch(s: SeekBar?) {}
                override fun onStopTrackingTouch(s: SeekBar?) {}
            })
        }, LinearLayout.LayoutParams(0, dp(40), 1f))
        mixer.addView(txt("B", 11f, 0xFFFF4A58.toInt(), true), LinearLayout.LayoutParams(dp(22), dp(36)))
        left.addView(mixer)
        val eq = card().apply { orientation = LinearLayout.HORIZONTAL }
        val lowCol = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val midCol = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val highCol = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        low = eqSlider(lowCol, "LOW")
        mid = eqSlider(midCol, "MID")
        high = eqSlider(highCol, "HIGH")
        eq.addView(lowCol, LinearLayout.LayoutParams(0, -2, 1f))
        eq.addView(midCol, LinearLayout.LayoutParams(0, -2, 1f))
        eq.addView(highCol, LinearLayout.LayoutParams(0, -2, 1f))
        left.addView(eq)

        rightContent.addView(txt("DJ PERFORMANCE", 12f, 0xFFFFC857.toInt(), true).apply { gravity = Gravity.START; setPadding(0, 0, 0, dp(5)) })
        val perf1 = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        perf1.addView(btn("⚡ BEAT SYNC") { beatSync() }, LinearLayout.LayoutParams(0, dp(43), 1f).apply { marginEnd = dp(4) })
        perf1.addView(btn("SCRATCH / CUE") { scratchMenu() }, LinearLayout.LayoutParams(0, dp(43), 1f).apply { marginStart = dp(4) })
        rightContent.addView(perf1)
        gap(rightContent, 5)
        val perf2 = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        perf2.addView(btn("FX / FILTER") { voiceFx() }, LinearLayout.LayoutParams(0, dp(43), 1f).apply { marginEnd = dp(4) })
        recordBtn = btn("● REC", true) { toggleRecord() }
        perf2.addView(recordBtn, LinearLayout.LayoutParams(0, dp(43), 1f).apply { marginStart = dp(4) })
        rightContent.addView(perf2)
        rightContent.addView(heading("PRO BEAT LOOP • 2 / 4 / 8 / 16 BEATS"))
        rightContent.addView(txt("DECK A", 9f, 0xFF29BFFF.toInt(), true).apply { gravity = Gravity.START })
        val cutA = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        listOf(2, 4, 8, 16).forEach { multiplier ->
            cutA.addView(btn("${multiplier} BEAT") { toggleBeatCut("A", multiplier) }, LinearLayout.LayoutParams(0, dp(40), 1f).apply { marginEnd = dp(3) })
        }
        rightContent.addView(cutA)
        rightContent.addView(txt("DECK B", 9f, 0xFFFF4057.toInt(), true).apply { gravity = Gravity.START })
        val cutB = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        listOf(2, 4, 8, 16).forEach { multiplier ->
            cutB.addView(btn("${multiplier} BEAT") { toggleBeatCut("B", multiplier) }, LinearLayout.LayoutParams(0, dp(40), 1f).apply { marginEnd = dp(3) })
        }
        rightContent.addView(cutB)

        rightContent.addView(heading("MUSIC SOURCE"))
        rightContent.addView(btn("＋ LOAD DIRECT AUDIO URL") { urlDialog() }, LinearLayout.LayoutParams(-1, dp(42)))
        rightContent.addView(txt("AI VOCAL / INSTRUMENT SPLIT IS BUILT INTO EACH DECK", 8f, 0xFFFFD36A.toInt()))
        rightContent.addView(txt("ROYAL DJ STUDIO  •  BUILT FOR THE MIX", 8f, 0xFF777F91.toInt()).apply { setPadding(0, dp(9), 0, 0) })
        setContentView(root)
        applyCrossfade()
    }

    private fun splitDeck(isA: Boolean) {
        val deck = if (isA) "A" else "B"
        val uri = if (isA) deckAUri else deckBUri
        if (uri == null) { status.text = "LOAD A TRACK ON DECK $deck FIRST"; return }
        if (deckStemStates.containsKey(deck)) { status.text = "DECK $deck AI SPLIT READY • CHOOSE VOCAL OR INSTRUMENT"; return }
        if (!processingDecks.add(deck)) return
        status.text = "DECK $deck • DOWNLOADING / PREPARING AI MODEL"
        Thread {
            try {
                val input = File(cacheDir, "royal_deck_${deck}_ai_input.wav")
                AudioUriDecoder.decodeToWav(this, uri, input)
                val output = File(getExternalFilesDir(Environment.DIRECTORY_MUSIC) ?: filesDir, "RoyalDJ-Stems/Deck$deck")
                val result = DemucsSeparationService.separateWav(this, input, output) { done, total ->
                    runOnUiThread { status.text = "DECK $deck • AI SEPARATION $done / $total" }
                }
                val players = linkedMapOf<String, ExoPlayer>()
                result.files.forEach { (name, file) ->
                    val player = ExoPlayer.Builder(this).build()
                    player.setMediaItem(MediaItem.fromUri(Uri.fromFile(file)))
                    player.prepare()
                    players[name.lowercase(Locale.US)] = player
                }
                runOnUiThread {
                    deckStemStates[deck] = DeckStemState(result.files, players)
                    processingDecks.remove(deck)
                    status.text = "DECK $deck READY • VOCAL + INSTRUMENTAL AVAILABLE"
                }
            } catch (e: Exception) {
                runOnUiThread {
                    processingDecks.remove(deck)
                    status.text = "DECK $deck AI SPLIT FAILED • ${e.message ?: "CHECK AUDIO / MODEL"}"
                }
            }
        }.start()
    }

    private fun setDeckStemMode(isA: Boolean, mode: String) {
        val deck = if (isA) "A" else "B"
        val original = if (isA) deckA else deckB
        val state = deckStemStates[deck]
        if (mode != "ORIGINAL" && state == null) {
            status.text = "DECK $deck • TAP AI SPLIT FIRST"
            return
        }
        val wasPlaying = deckIsPlaying(isA)
        val position = deckPosition(isA)
        if (mode == "ORIGINAL") {
            state?.players?.values?.forEach { it.pause() }
            original.seekTo(position)
            state?.mode = "ORIGINAL"
            if (wasPlaying && original.mediaItemCount > 0) original.play()
            applyCrossfade()
            status.text = "DECK $deck • ORIGINAL TRACK"
            return
        }
        val wanted = if (mode == "VOCAL") listOf("vocals") else listOf("drums", "bass", "other")
        val selected = wanted.mapNotNull { state?.players?.get(it) }
        if (selected.size != wanted.size) {
            status.text = "DECK $deck • REQUIRED AI STEM FILE NOT FOUND"
            return
        }
        original.pause()
        state!!.players.values.forEach { it.pause(); it.seekTo(position) }
        state.mode = mode
        selected.forEach { it.volume = deckVolume(isA); if (wasPlaying) it.play() }
        status.text = if (mode == "VOCAL") "DECK $deck • VOCAL ONLY" else "DECK $deck • INSTRUMENTAL ONLY"
    }

    private fun toggleDeckPlayback(isA: Boolean) {
        val deck = if (isA) "A" else "B"
        val original = if (isA) deckA else deckB
        val state = deckStemStates[deck]
        if (state != null && state.mode != "ORIGINAL") {
            val active = if (state.mode == "VOCAL") listOfNotNull(state.players["vocals"])
                else listOfNotNull(state.players["drums"], state.players["bass"], state.players["other"])
            if (active.any { it.isPlaying }) active.forEach { it.pause() } else active.forEach { it.play() }
        } else {
            if (original.isPlaying) original.pause() else if (original.mediaItemCount > 0) original.play()
        }
    }

    private fun deckIsPlaying(isA: Boolean): Boolean {
        val deck = if (isA) "A" else "B"
        val state = deckStemStates[deck]
        if (state != null && state.mode != "ORIGINAL") {
            return if (state.mode == "VOCAL") state.players["vocals"]?.isPlaying == true
            else listOf("drums", "bass", "other").any { state.players[it]?.isPlaying == true }
        }
        return (if (isA) deckA else deckB).isPlaying
    }

    private fun deckPosition(isA: Boolean): Long {
        val deck = if (isA) "A" else "B"
        val state = deckStemStates[deck]
        if (state != null && state.mode != "ORIGINAL") {
            val key = if (state.mode == "VOCAL") "vocals" else "drums"
            return state.players[key]?.currentPosition ?: 0L
        }
        return (if (isA) deckA else deckB).currentPosition
    }

    private fun seekDeck(isA: Boolean, position: Long) {
        val deck = if (isA) "A" else "B"
        val original = if (isA) deckA else deckB
        original.seekTo(position)
        deckStemStates[deck]?.players?.values?.forEach { it.seekTo(position) }
    }

    private fun deckVolume(isA: Boolean): Float {
        val x = cross / 100f
        return if (isA) sqrt(1f - x) else sqrt(x)
    }

    private fun applyDeckVolume(isA: Boolean, volume: Float) {
        val deck = if (isA) "A" else "B"
        val original = if (isA) deckA else deckB
        val state = deckStemStates[deck]
        if (state == null || state.mode == "ORIGINAL") original.volume = volume
        state?.players?.values?.forEach { it.volume = volume }
    }

    private fun clearDeckStemState(isA: Boolean) {
        val deck = if (isA) "A" else "B"
        deckStemStates.remove(deck)?.players?.values?.forEach { it.release() }
        processingDecks.remove(deck)
    }

    private fun eqSlider(parent: LinearLayout, title: String): SeekBar {
        parent.addView(txt(title, 9f, 0xFFE1D4B6.toInt(), true).apply { gravity = Gravity.START })
        return SeekBar(this).apply {
            max = 100; progress = 50
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar?, p: Int, user: Boolean) { applyEq() }
                override fun onStartTrackingTouch(s: SeekBar?) {}
                override fun onStopTrackingTouch(s: SeekBar?) {}
            })
            parent.addView(this)
        }
    }

    private fun makeDeck(isA: Boolean): View {
        val p = if (isA) deckA else deckB
        val accent = if (isA) 0xFF25BFFF.toInt() else 0xFFFF4057.toInt()
        val c = card().apply { setPadding(dp(8), dp(7), dp(8), dp(7)) }
        c.background = GradientDrawable().apply {
            setColor(0xFF10141E.toInt()); cornerRadius = dp(15).toFloat()
            setStroke(dp(1), accent)
        }
        val title = txt(if (isA) "DECK A  •  PLAYER 01" else "DECK B  •  PLAYER 02", 11f, accent, true)
        c.addView(title, LinearLayout.LayoutParams(-1, dp(24)))
        val name = txt("NO TRACK LOADED", 9f, 0xFFF2F0E9.toInt(), true)
        if (isA) trackA = name else trackB = name
        c.addView(name, LinearLayout.LayoutParams(-1, dp(30)))
        val platter = FrameLayout(this).apply {
            val disc = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(0xFF303744.toInt(), 0xFF080A10.toInt(), 0xFF222936.toInt(), 0xFF050609.toInt()))
            disc.shape = GradientDrawable.OVAL
            disc.setStroke(dp(3), accent)
            background = disc
            val center = txt("♛\nDJ", 20f, 0xFFFFD36A.toInt(), true)
            center.background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(0xFF151923.toInt()); setStroke(dp(2), accent) }
            addView(center, FrameLayout.LayoutParams(dp(68), dp(68), Gravity.CENTER))
            addView(txt("VINYL  •  33⅓ RPM", 7f, 0xFFB8C0CF.toInt(), true), FrameLayout.LayoutParams(-1, dp(18), Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL))
        }
        c.addView(platter, LinearLayout.LayoutParams(-1, 0, 1f).apply { setMargins(dp(8), dp(4), dp(8), dp(5)) })
        c.addView(btn("＋ LOAD TRACK", true) { if (isA) chooseA.launch(arrayOf("audio/*")) else chooseB.launch(arrayOf("audio/*")) }, LinearLayout.LayoutParams(-1, dp(37)))
        val controls = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        controls.addView(btn("Ⅱ / ▶") { toggleDeckPlayback(isA) }, LinearLayout.LayoutParams(0, dp(37), 1f).apply { marginEnd = dp(3) })
        controls.addView(btn("CUE") { seekDeck(isA, 0L) }, LinearLayout.LayoutParams(0, dp(37), 1f).apply { marginStart = dp(3); marginEnd = dp(3) })
        controls.addView(btn("SYNC") { beatSync() }, LinearLayout.LayoutParams(0, dp(37), 1f).apply { marginStart = dp(3) })
        c.addView(controls)
        val aiSplitRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        aiSplitRow.addView(
            btn("✦  AI SPLIT  •  SEPARATE VOCAL + INSTRUMENT", true) { splitDeck(isA) },
            LinearLayout.LayoutParams(-1, dp(38))
        )
        c.addView(aiSplitRow)
        val aiModeRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        aiModeRow.addView(btn("VOCAL") { setDeckStemMode(isA, "VOCAL") }, LinearLayout.LayoutParams(0, dp(34), 1f).apply { marginEnd = dp(3) })
        aiModeRow.addView(btn("INSTRUMENT") { setDeckStemMode(isA, "INSTRUMENTAL") }, LinearLayout.LayoutParams(0, dp(34), 1f).apply { marginStart = dp(3); marginEnd = dp(3) })
        aiModeRow.addView(btn("ORIGINAL") { setDeckStemMode(isA, "ORIGINAL") }, LinearLayout.LayoutParams(0, dp(34), 1f).apply { marginStart = dp(3) })
        c.addView(aiModeRow)
        val seek = SeekBar(this).apply {
            max = 1000
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar?, value: Int, user: Boolean) { if (user && p.duration > 0) seekDeck(isA, p.duration * value / 1000) }
                override fun onStartTrackingTouch(s: SeekBar?) {}
                override fun onStopTrackingTouch(s: SeekBar?) {}
            })
        }
        val time = txt("00:00 / 00:00", 8f, 0xFFB9C2D1.toInt())
        if (isA) { seekA = seek; timeA = time } else { seekB = seek; timeB = time }
        c.addView(seek)
        c.addView(time)
        return c
    }

    private fun playerListener(isA: Boolean) = object : Player.Listener {
        override fun onPlaybackStateChanged(state: Int) {
            if (state == Player.STATE_READY) status.text = if (isA) "DECK A READY" else "DECK B READY"
        }
    }
    private fun load(p: ExoPlayer, uri: Uri, isA: Boolean) {
        try { contentResolver.takePersistableUriPermission(uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION) } catch (_: Exception) {}
        stopBeatCut(if (isA) "A" else "B", resumeAtEnd = false, resumePlayback = false)
        clearDeckStemState(isA)
        if (isA) deckAUri = uri else deckBUri = uri
        p.setMediaItem(MediaItem.fromUri(uri)); p.prepare()
        val name = uri.lastPathSegment?.substringAfterLast('/')?.substringAfterLast(':') ?: "Audio track loaded"
        (if (isA) trackA else trackB).text = name
        status.text = if (isA) "DECK A LOADED" else "DECK B LOADED"
        attachEffects(p, isA)
    }
    private fun attachEffects(p: ExoPlayer, isA: Boolean) {
        try {
            if (isA) {
                eqA?.release(); bassA?.release(); virtualA?.release()
                eqA = Equalizer(0, p.audioSessionId).apply { enabled = true }
                bassA = BassBoost(0, p.audioSessionId).apply { enabled = true }
                virtualA = Virtualizer(0, p.audioSessionId).apply { enabled = true }
            } else {
                eqB?.release(); bassB?.release(); virtualB?.release()
                eqB = Equalizer(0, p.audioSessionId).apply { enabled = true }
                bassB = BassBoost(0, p.audioSessionId).apply { enabled = true }
                virtualB = Virtualizer(0, p.audioSessionId).apply { enabled = true }
            }
            applyEq()
        } catch (_: Exception) { status.text = "TRACK LOADED • DEVICE FX LIMITED" }
    }
    private fun applyEq() {
        listOfNotNull(eqA, eqB).forEach { eq ->
            try {
                for (i in 0 until eq.numberOfBands.toInt()) {
                    val hz = eq.getCenterFreq(i.toShort()) / 1000
                    val bar = when { hz < 250 -> low; hz < 4000 -> mid; else -> high }
                    val r = eq.bandLevelRange
                    eq.setBandLevel(i.toShort(), (r[0] + (r[1] - r[0]) * bar.progress / 100).toShort())
                }
            } catch (_: Exception) {}
        }
        val strength = (low.progress * 10).coerceIn(0, 1000).toShort()
        listOfNotNull(bassA, bassB).forEach { try { it.setStrength(strength) } catch (_: Exception) {} }
    }
    private fun applyCrossfade() {
        if (!::deckA.isInitialized || !::deckB.isInitialized) return
        val x = cross / 100f
        applyDeckVolume(true, sqrt(1f - x))
        applyDeckVolume(false, sqrt(x))
    }
    private fun urlDialog() {
        val input = EditText(this).apply { hint = "https://host.com/song.mp3"; inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI }
        AlertDialog.Builder(this).setTitle("Direct audio stream URL").setView(input)
            .setPositiveButton("LOAD DECK A") { _, _ -> openUrl(input.text.toString(), true) }
            .setNeutralButton("LOAD DECK B") { _, _ -> openUrl(input.text.toString(), false) }
            .setNegativeButton("CANCEL", null).show()
    }
    private fun openUrl(value: String, isA: Boolean) {
        val u = value.trim()
        if (!u.startsWith("http://") && !u.startsWith("https://")) { status.text = "ENTER A VALID DIRECT AUDIO URL"; return }
        load(if (isA) deckA else deckB, Uri.parse(u), isA)
    }
    private fun beatSync() {
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(16), 0, dp(16), 0) }
        val x = EditText(this).apply { hint = "Deck A BPM"; inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL; setText(bpmA.toString()) }
        val y = EditText(this).apply { hint = "Deck B BPM"; inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL; setText(bpmB.toString()) }
        box.addView(x); box.addView(y)
        AlertDialog.Builder(this).setTitle("Auto Beat Sync • BPM").setView(box)
            .setPositiveButton("SYNC") { _, _ ->
                bpmA = x.text.toString().toFloatOrNull()?.coerceIn(60f, 200f) ?: 120f
                bpmB = y.text.toString().toFloatOrNull()?.coerceIn(60f, 200f) ?: 120f
                val target = maxOf(bpmA, bpmB)
                deckA.playbackParameters = PlaybackParameters(target / bpmA)
                deckB.playbackParameters = PlaybackParameters(target / bpmB)
                status.text = String.format(Locale.US, "TEMPO MATCHED • %.1f BPM", target)
            }.setNegativeButton("CANCEL", null).show()
    }
    /** Independent PCM beat loop per deck. Tap the active beat length again to turn it off. */
    private fun toggleBeatCut(deck: String, beats: Int) {
        val active = beatLoops[deck]
        if (active?.beats == beats) {
            stopBeatCut(deck, resumeAtEnd = true)
            return
        }
        if (active != null) stopBeatCut(deck, resumeAtEnd = false, resumePlayback = false)

        val player = if (deck == "A") deckA else deckB
        val uri = if (deck == "A") deckAUri else deckBUri
        if (uri == null || player.mediaItemCount == 0 || player.duration <= 0 || !player.isPlaying) {
            status.text = "PLAY DECK $deck FIRST, THEN TAP ${beats} BEAT LOOP"
            return
        }

        val bpm = (if (deck == "A") bpmA else bpmB).coerceIn(60f, 200f)
        val beatMs = 60_000.0 / bpm
        val loopMs = (beatMs * beats).toLong().coerceAtLeast(1L)
        val originalPosition = player.currentPosition.coerceAtLeast(0L)
        if (originalPosition < loopMs) {
            status.text = "DECK $deck • WAIT UNTIL $beats BEATS HAVE PLAYED"
            return
        }
        // Quantize the loop end to the latest BPM beat boundary (song-time phase origin).
        val loopEnd = ((originalPosition / beatMs).toLong() * beatMs).toLong()
            .coerceIn(1L, player.duration)
        val loopStart = (loopEnd - loopMs).coerceAtLeast(0L)
        val actualLoopMs = (loopEnd - loopStart).coerceAtLeast(1L)
        val wasPlaying = player.isPlaying
        val engine = PcmBeatCutEngine(this)
        val state = BeatLoopState(player, engine, loopStart, loopEnd, originalPosition, wasPlaying, beats)
        beatLoops[deck] = state
        player.pause()
        status.text = "PREPARING DECK $deck • $beats-BEAT PCM LOOP"

        engine.start(uri, loopStart, actualLoopMs,
            onReady = {
                runOnUiThread {
                    if (beatLoops[deck]?.engine === engine) {
                        status.text = "DECK $deck • $beats-BEAT LOOP ON • TAP SAME BUTTON TO EXIT"
                    }
                }
            },
            onError = { message ->
                runOnUiThread {
                    val current = beatLoops[deck]
                    if (current?.engine === engine) {
                        engine.stop()
                        beatLoops.remove(deck)
                        if (current.wasPlaying && !isFinishing) {
                            player.seekTo(current.originalPositionMs)
                            player.play()
                        }
                        status.text = "DECK $deck LOOP ERROR • $message"
                    }
                }
            }
        )
    }

    private fun stopBeatCut(deck: String, resumeAtEnd: Boolean = true, resumePlayback: Boolean = true) {
        val state = beatLoops.remove(deck) ?: return
        state.engine.stop()
        if (state.wasPlaying && resumePlayback && !isFinishing) {
            state.player.seekTo(if (resumeAtEnd) state.endMs else state.originalPositionMs)
            state.player.play()
        }
        if (::status.isInitialized && !isFinishing) status.text = "DECK $deck • BEAT LOOP OFF"
    }

    private fun scratchMenu() {
        val opts = arrayOf("A • rewind 5 sec", "A • forward 5 sec", "B • rewind 5 sec", "B • forward 5 sec")
        AlertDialog.Builder(this).setTitle("Scratch / Cue").setItems(opts) { _, n ->
            val p = if (n < 2) deckA else deckB
            if (p.duration > 0) p.seekTo((p.currentPosition + if (n % 2 == 0) -5000 else 5000).coerceIn(0L, p.duration))
        }.show()
    }
    private fun voiceFx() {
        val opts = arrayOf("Normal", "Bass Punch", "Wide Stereo")
        AlertDialog.Builder(this).setTitle("Voice / Audio FX").setItems(opts) { _, n ->
            listOfNotNull(bassA, bassB).forEach { try { it.setStrength((if (n == 1) 900 else 0).toShort()) } catch (_: Exception) {} }
            listOfNotNull(virtualA, virtualB).forEach { try { it.setStrength((if (n == 2) 900 else 0).toShort()) } catch (_: Exception) {} }
            status.text = "AUDIO FX • ${opts[n].uppercase(Locale.US)}"
        }.show()
    }
    private fun toggleRecord() {
        if (recorder != null) { stopRecord(); return }
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            micPermission.launch(Manifest.permission.RECORD_AUDIO); return
        }
        startRecording()
    }
    private fun startRecording() {
        try {
            val dir = getExternalFilesDir(Environment.DIRECTORY_MUSIC) ?: filesDir
            recordFile = File(dir, "RoyalDJ-${System.currentTimeMillis()}.m4a")
            @Suppress("DEPRECATION")
            recorder = MediaRecorder().apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setOutputFile(recordFile!!.absolutePath)
                prepare(); start()
            }
            recordBtn.text = "■ STOP RECORDING"
            status.text = "MIC RECORDING • SAVING M4A IN APP MUSIC"
        } catch (e: Exception) {
            recorder?.release(); recorder = null
            status.text = "RECORD ERROR: ${e.message ?: "MIC UNAVAILABLE"}"
        }
    }
    private fun stopRecord() {
        try { recorder?.stop(); status.text = "RECORD SAVED • ${recordFile?.name ?: "M4A"}" }
        catch (_: Exception) { status.text = "RECORD TOO SHORT • DISCARDED" }
        recorder?.release(); recorder = null; recordBtn.text = "● RECORD"
    }
    private fun clock(ms: Long) = String.format(Locale.US, "%02d:%02d", ms / 60000, (ms / 1000) % 60)
    private fun updateUi() {
        if (!::seekA.isInitialized || isFinishing) return
        listOf(Triple(deckA, seekA, timeA), Triple(deckB, seekB, timeB)).forEach { (p, seek, time) ->
            if (p.duration > 0) { val pos = if (p === deckA) deckPosition(true) else deckPosition(false); seek.progress = (pos * 1000 / p.duration).toInt().coerceIn(0, 1000); time.text = "${clock(pos)} / ${clock(p.duration)}" }
        }
        seekA.postDelayed({ updateUi() }, 400)
    }
    override fun onResume() { super.onResume(); if (::seekA.isInitialized) seekA.post { updateUi() } }
    override fun onDestroy() {
        stopBeatCut("A", resumeAtEnd = false, resumePlayback = false)
        stopBeatCut("B", resumeAtEnd = false, resumePlayback = false)
        try { recorder?.stop() } catch (_: Exception) {}
        recorder?.release()
        eqA?.release(); eqB?.release(); bassA?.release(); bassB?.release(); virtualA?.release(); virtualB?.release()
        if (::deckA.isInitialized) deckA.release()
        if (::deckB.isInitialized) deckB.release()
        clearDeckStemState(true)
        clearDeckStemState(false)
        super.onDestroy()
    }
}