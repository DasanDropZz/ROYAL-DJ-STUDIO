package com.royaldjstudio

import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.media.audiofx.Equalizer
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer

class MainActivity : ComponentActivity() {
    private lateinit var deckA: ExoPlayer
    private lateinit var deckB: ExoPlayer
    private var eqA: Equalizer? = null
    private var eqB: Equalizer? = null
    private lateinit var status: TextView
    private lateinit var trackA: TextView
    private lateinit var trackB: TextView
    private lateinit var bass: SeekBar
    private var crossfade = 50

    private val pickA = registerForActivityResult(ActivityResultContracts.OpenDocument()) { it?.let { uri -> load(deckA, uri, true) } }
    private val pickB = registerForActivityResult(ActivityResultContracts.OpenDocument()) { it?.let { uri -> load(deckB, uri, false) } }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        deckA = ExoPlayer.Builder(this).build()
        deckB = ExoPlayer.Builder(this).build()
        buildStudio()
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun panel() = GradientDrawable().apply { setColor(Color.rgb(25, 27, 34)); cornerRadius = dp(18).toFloat(); setStroke(dp(1), Color.rgb(65, 59, 43)) }
    private fun text(value: String, size: Float, color: Int = 0xFFF4F0E6.toInt(), bold: Boolean = false) = TextView(this).apply {
        text = value; textSize = size; setTextColor(color); gravity = Gravity.CENTER
        if (bold) setTypeface(null, Typeface.BOLD)
    }
    private fun actionButton(value: String, primary: Boolean = false, click: () -> Unit) = Button(this).apply {
        text = value; textSize = 12f; isAllCaps = false; setTextColor(if (primary) 0xFF171717.toInt() else 0xFFFFD36A.toInt())
        background = GradientDrawable().apply { setColor(if (primary) 0xFFFFC857.toInt() else 0xFF34343B.toInt()); cornerRadius = dp(12).toFloat(); if (!primary) setStroke(dp(1), 0xFF76613A.toInt()) }
        setPadding(dp(12), dp(8), dp(12), dp(8)); setOnClickListener { click() }
    }
    private fun row(vararg views: View) = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
        views.forEachIndexed { i, v -> addView(v, LinearLayout.LayoutParams(0, dp(54), 1f).apply { if (i > 0) marginStart = dp(8) }) }
    }
    private fun buildStudio() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setPadding(dp(16), dp(14), dp(16), dp(18))
            setBackgroundColor(0xFF101116.toInt())
        }
        val header = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val brand = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        brand.addView(text("ROYAL", 13f, 0xFFFFC857.toInt(), true))
        brand.addView(text("DJ STUDIO", 25f, 0xFFFFE6AC.toInt(), true))
        header.addView(brand, LinearLayout.LayoutParams(0, -2, 1f))
        header.addView(text("●  LIVE MIX", 11f, 0xFF66D69A.toInt(), true))
        root.addView(header)
        root.addView(text("PROFESSIONAL  •  DUAL DECK MIXER", 10f, 0xFF898B96.toInt()).apply { gravity = Gravity.LEFT; setPadding(0, dp(4), 0, dp(16) })
        status = text("READY TO MIX  |  Load tracks to begin", 11f, 0xFFFFD36A.toInt())
        root.addView(status, LinearLayout.LayoutParams(-1, dp(34)))
        val decks = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val a = deckPanel("DECK A", "01", true)
        val b = deckPanel("DECK B", "02", false)
        decks.addView(a, LinearLayout.LayoutParams(0, -2, 1f).apply { marginEnd = dp(6) })
        decks.addView(b, LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = dp(6) })
        root.addView(decks)
        root.addView(sectionTitle("MASTER MIX"))
        val mix = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; background = panel(); setPadding(dp(14), dp(12), dp(14), dp(12)) }
        mix.addView(row(text("A", 12f, 0xFFFFD36A.toInt(), true), text("CROSSFADER", 12f, 0xFFEDE7DA.toInt(), true), text("B", 12f, 0xFFFFD36A.toInt(), true)))
        val cross = SeekBar(this).apply {
            max = 100; progress = 50
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar?, p: Int, user: Boolean) { crossfade = p; applyCrossfade() }
                override fun onStartTrackingTouch(s: SeekBar?) {}
                override fun onStopTrackingTouch(s: SeekBar?) {}
            })
        }
        mix.addView(cross)
        mix.addView(text("A  ◀────────●────────▶  B", 10f, 0xFF9B9BA4.toInt()))
        root.addView(mix)
        root.addView(sectionTitle("LOW FREQUENCY CONTROL"))
        val bassPanel = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; background = panel(); setPadding(dp(14), dp(10), dp(14), dp(10)) }
        bassPanel.addView(row(text("BASS", 12f, 0xFFFFD36A.toInt(), true), text("BOOST", 12f, 0xFFEDE7DA.toInt(), true)))
        bass = SeekBar(this).apply {
            max = 100; progress = 50
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar?, p: Int, user: Boolean) { setBass(p) }
                override fun onStartTrackingTouch(s: SeekBar?) {}
                override fun onStopTrackingTouch(s: SeekBar?) {}
            })
        }
        bassPanel.addView(bass)
        root.addView(bassPanel)
        root.addView(text("MORE PERFORMANCE TOOLS", 10f, 0xFF858793.toInt(), true).apply { gravity = Gravity.LEFT; setPadding(0, dp(14), 0, dp(7)) })
        val toolsRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        listOf("SCRATCH", "VOICE FX", "RECORD").forEach { name ->
            toolsRow.addView(actionButton(name) { status.text = "$name  •  Coming in next build" }, LinearLayout.LayoutParams(0, dp(48), 1f).apply { marginEnd = dp(5) })
        }
        root.addView(toolsRow)
        root.addView(text("ROYAL DJ STUDIO  •  BUILT FOR THE MIX", 9f, 0xFF666873.toInt()).apply { setPadding(0, dp(14), 0, 0) })
        setContentView(root)
        applyCrossfade()
    }

    private fun sectionTitle(value: String) = text(value, 11f, 0xFFFFD36A.toInt(), true).apply {
        gravity = Gravity.LEFT; setPadding(dp(2), dp(14), 0, dp(7))
    }

    private fun deckPanel(name: String, number: String, isA: Boolean): View {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; background = panel(); setPadding(dp(10), dp(12), dp(10), dp(12))
        }
        card.addView(text(name, 14f, 0xFFFFD36A.toInt(), true))
        card.addView(text("TRACK $number", 9f, 0xFF888A95.toInt()))
        val platter = TextView(this).apply {
            text = "◉"; textSize = 65f; gravity = Gravity.CENTER; setTextColor(0xFFFFC857.toInt())
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(0xFF171920.toInt()); setStroke(dp(2), 0xFF76613A.toInt()) }
        }
        card.addView(platter, LinearLayout.LayoutParams(-1, dp(125)).apply { setMargins(dp(5), dp(12), dp(5), dp(10)) })
        val track = text("No track loaded", 10f, 0xFFD5D1C8.toInt()).apply { maxLines = 2 }
        if (isA) trackA = track else trackB = track
        card.addView(track, LinearLayout.LayoutParams(-1, dp(42)))
        card.addView(actionButton("＋ LOAD", true) { if (isA) pickA.launch(arrayOf("audio/*")) else pickB.launch(arrayOf("audio/*")) }, LinearLayout.LayoutParams(-1, dp(48)).apply { topMargin = dp(8) })
        card.addView(actionButton("▶  PLAY / PAUSE") { toggle(if (isA) deckA else deckB) }, LinearLayout.LayoutParams(-1, dp(48)).apply { topMargin = dp(7) })
        return card
    }

    private fun load(player: ExoPlayer, uri: Uri, isA: Boolean) {
        try { contentResolver.takePersistableUriPermission(uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION) } catch (_: SecurityException) {}
        player.setMediaItem(MediaItem.fromUri(uri)); player.prepare()
        val name = uri.lastPathSegment?.substringAfterLast('/') ?: "Audio track loaded"
        (if (isA) trackA else trackB).text = name
        status.text = if (isA) "DECK A READY" else "DECK B READY"
        try {
            val eq = Equalizer(0, player.audioSessionId).apply { enabled = true }
            if (isA) { eqA?.release(); eqA = eq } else { eqB?.release(); eqB = eq }
            setBass(bass.progress)
        } catch (_: Exception) { status.text = "TRACK LOADED  •  DEVICE EQ UNAVAILABLE" }
    }
    private fun toggle(p: ExoPlayer) { if (p.isPlaying) p.pause() else if (p.mediaItemCount > 0) p.play() }
    private fun applyCrossfade() { deckA.volume = (100 - crossfade) / 100f; deckB.volume = crossfade / 100f }
    private fun setBass(value: Int) {
        listOfNotNull(eqA, eqB).forEach { eq -> try {
            val range = eq.bandLevelRange
            val level = (range[0] + (range[1] - range[0]) * value / 100).toShort()
            for (band in 0 until eq.numberOfBands) eq.setBandLevel(band.toShort(), level)
        } catch (_: Exception) {} }
    }
    override fun onDestroy() { eqA?.release(); eqB?.release(); deckA.release(); deckB.release(); super.onDestroy() }
}