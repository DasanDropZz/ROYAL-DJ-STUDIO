package com.royaldjstudio

import androidx.activity.ComponentActivity
import android.media.audiofx.Equalizer
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer

class MainActivity : ComponentActivity() {
    private lateinit var deckA: ExoPlayer
    private lateinit var deckB: ExoPlayer
    private var eqA: Equalizer? = null
    private var eqB: Equalizer? = null
    private lateinit var status: TextView
    private lateinit var bass: SeekBar
    private var crossfade = 50

    private val pickA = registerForActivityResult(ActivityResultContracts.OpenDocument()) {
        it?.let { uri -> load(deckA, uri, true) }
    }
    private val pickB = registerForActivityResult(ActivityResultContracts.OpenDocument()) {
        it?.let { uri -> load(deckB, uri, false) }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        deckA = ExoPlayer.Builder(this).build()
        deckB = ExoPlayer.Builder(this).build()
        makeUi()
    }

    private fun makeUi() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(24, 24, 24, 24)
            setBackgroundColor(0xFF101014.toInt())
        }
        fun label(s: String, size: Float = 18f) = TextView(this).apply {
            text = s; textSize = size; gravity = Gravity.CENTER
            setTextColor(0xFFFFD36A.toInt()); setPadding(0, 10, 0, 10)
        }
        fun btn(s: String, action: () -> Unit) = Button(this).apply {
            text = s; setOnClickListener { action() }
        }
        root.addView(label("ROYAL DJ STUDIO", 27f))
        status = label("Load a track into each deck", 14f)
        root.addView(status)
        root.addView(label("DECK A"))
        root.addView(btn("LOAD TRACK A") { pickA.launch(arrayOf("audio/*")) })
        root.addView(btn("PLAY / PAUSE A") { toggle(deckA) })
        root.addView(label("DECK B"))
        root.addView(btn("LOAD TRACK B") { pickB.launch(arrayOf("audio/*")) })
        root.addView(btn("PLAY / PAUSE B") { toggle(deckB) })
        root.addView(label("CROSSFADER"))
        val cross = SeekBar(this).apply {
            max = 100; progress = 50
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar?, p: Int, user: Boolean) {
                    crossfade = p; applyCrossfade()
                }
                override fun onStartTrackingTouch(s: SeekBar?) {}
                override fun onStopTrackingTouch(s: SeekBar?) {}
            })
        }
        root.addView(cross, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        root.addView(label("BASS BOOST"))
        bass = SeekBar(this).apply {
            max = 100; progress = 50
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar?, p: Int, user: Boolean) { setBass(p) }
                override fun onStartTrackingTouch(s: SeekBar?) {}
                override fun onStopTrackingTouch(s: SeekBar?) {}
            })
        }
        root.addView(bass, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        root.addView(label("Local audio • Dual Deck • Live Crossfader", 13f))
        setContentView(root)
        applyCrossfade()
    }

    private fun load(player: ExoPlayer, uri: Uri, isA: Boolean) {
        try { contentResolver.takePersistableUriPermission(uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION) }
        catch (_: SecurityException) {}
        player.setMediaItem(MediaItem.fromUri(uri))
        player.prepare()
        status.text = if (isA) "Deck A track loaded" else "Deck B track loaded"
        try {
            val eq = Equalizer(0, player.audioSessionId).apply { enabled = true }
            if (isA) { eqA?.release(); eqA = eq } else { eqB?.release(); eqB = eq }
            setBass(bass.progress)
        } catch (_: Exception) { status.text = "Track loaded • EQ not available on this device" }
    }

    private fun toggle(p: ExoPlayer) {
        if (p.isPlaying) p.pause() else if (p.mediaItemCount > 0) p.play()
    }

    private fun applyCrossfade() {
        deckA.volume = (100 - crossfade) / 100f
        deckB.volume = crossfade / 100f
    }

    private fun setBass(value: Int) {
        listOfNotNull(eqA, eqB).forEach { eq ->
            try {
                val range = eq.bandLevelRange
                val level = (range[0] + (range[1] - range[0]) * value / 100).toShort()
                for (band in 0 until eq.numberOfBands) eq.setBandLevel(band.toShort(), level)
            } catch (_: Exception) {}
        }
    }

    override fun onDestroy() {
        eqA?.release(); eqB?.release()
        deckA.release(); deckB.release()
        super.onDestroy()
    }
}
