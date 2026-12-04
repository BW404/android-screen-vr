package com.bw404.screenvr

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Button
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import com.bw404.screenvr.core.SettingsStore
import com.bw404.screenvr.core.StereoParams
import com.bw404.screenvr.vr.VrActivity
import java.util.Locale

class MainActivity : androidx.activity.ComponentActivity() {

    private val pickVideo = registerForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.OpenDocument()) { uri -> onPicked(uri, "video") }
    private val pickImage = registerForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.OpenDocument()) { uri -> onPicked(uri, "image") }

    private val notifPerm = registerForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestPermission()) {
        // denial is fine: the foreground service still runs, its notification is
        // just suppressed — popup mode remains usable, so proceed regardless
        requestConsent()
    }
    private val consent = registerForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == RESULT_OK && result.data != null) {
            com.bw404.screenvr.capture.CaptureService.start(this, result.resultCode, result.data!!)
            VrActivity.start(this, VrActivity.MODE_POPUP)
        }
    }

    private fun requestConsent() {
        val mgr = getSystemService(android.media.projection.MediaProjectionManager::class.java)
        consent.launch(mgr.createScreenCaptureIntent())
    }

    /** Live-tunable copy of the lens params; saved on every slider change. */
    private var tuned: StereoParams = StereoParams()

    private fun onPicked(uri: Uri?, kind: String) {
        uri ?: return
        contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        SettingsStore.saveLastMedia(this, uri.toString(), kind)
        VrActivity.startWithMedia(this, uri, kind)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        tuned = SettingsStore.loadParams(this)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 96, 48, 48)
        }
        root.addView(TextView(this).apply { text = getString(R.string.app_name); textSize = 22f })

        val firstLaunch = SettingsStore.loadLastMedia(this) == null
        val help = TextView(this).apply {
            text = getString(
                if (firstLaunch) R.string.help_first else R.string.help_back)
            textSize = 13f
            setPadding(0, 8, 0, 24)
        }
        root.addView(help)
        if (firstLaunch) {
            // Review Focus 5: first launch opens the video picker instead of dead-ending
            window.decorView.post { pickVideo.launch(arrayOf("video/*")) }
        }

        root.addView(button(getString(R.string.vr_test)) { VrActivity.start(this, VrActivity.MODE_SCREEN) })
        root.addView(button(getString(R.string.pick_video)) { pickVideo.launch(arrayOf("video/*")) })
        root.addView(button(getString(R.string.pick_photo)) { pickImage.launch(arrayOf("image/*")) })
        root.addView(button(getString(R.string.popup_mode)) {
            if (android.os.Build.VERSION.SDK_INT >= 33) {
                notifPerm.launch(android.Manifest.permission.POST_NOTIFICATIONS)
            } else {
                requestConsent()
            }
        })
        root.addView(button(getString(R.string.calibrate)) {
            com.bw404.screenvr.capture.PopupCalibrateActivity.start(this)
        })
        root.addView(button(getString(R.string.resume_last)) {
            SettingsStore.loadLastMedia(this)?.let { (uri, kind) ->
                VrActivity.startWithMedia(this, Uri.parse(uri), kind)
            }
        })

        root.addView(TextView(this).apply { text = getString(R.string.lens_settings); setPadding(0, 48, 0, 8) })
        addSliders(root)
        setContentView(root)
    }

    private fun addSliders(root: LinearLayout) {
        slider(root, getString(R.string.slider_k1), tuned.k1, StereoParams.K_MIN, StereoParams.K_MAX) { v ->
            tuned.k1 = v; persist()
        }
        slider(root, getString(R.string.slider_k2), tuned.k2, StereoParams.K_MIN, StereoParams.K_MAX) { v ->
            tuned.k2 = v; persist()
        }
        slider(root, getString(R.string.slider_eye_gap), tuned.eyeGap, StereoParams.EYE_GAP_MIN, StereoParams.EYE_GAP_MAX) { v ->
            tuned.eyeGap = v; persist()
        }
        slider(root, getString(R.string.slider_zoom), tuned.zoom, StereoParams.ZOOM_MIN, StereoParams.ZOOM_MAX) { v ->
            tuned.zoom = v; persist()
        }
    }

    private fun persist() = SettingsStore.saveParams(this, tuned)

    private fun button(text: String, onClick: () -> Unit) = Button(this).apply {
        this.text = text
        setOnClickListener { onClick() }
    }

    /** Labeled SeekBar over a float range; the label doubles as a live value readout. */
    private fun slider(
        root: LinearLayout, label: String, current: Float, min: Float, max: Float,
        onCommit: (Float) -> Unit,
    ) {
        fun fmt(v: Float) = "$label: ${String.format(Locale.US, "%.2f", v)}"
        val readout = TextView(this).apply { text = fmt(current) }
        root.addView(readout)
        root.addView(SeekBar(this).apply {
            setMax(100)
            setProgress((((current - min) / (max - min)) * 100).toInt().coerceIn(0, 100))
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, progress: Int, fromUser: Boolean) {
                    if (!fromUser) return
                    val value = min + (progress / 100f) * (max - min)
                    readout.text = fmt(value)
                    onCommit(value)
                }
                override fun onStartTrackingTouch(sb: SeekBar?) {}
                override fun onStopTrackingTouch(sb: SeekBar?) {}
            })
        })
    }
}
