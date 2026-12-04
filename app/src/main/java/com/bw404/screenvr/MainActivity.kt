package com.bw404.screenvr

import android.app.Activity
import android.os.Bundle
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import com.bw404.screenvr.vr.VrActivity

class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(64, 128, 64, 64)
        }
        root.addView(TextView(this).apply { text = getString(R.string.app_name); textSize = 24f })
        root.addView(Button(this).apply {
            text = getString(R.string.vr_test)
            setOnClickListener { VrActivity.start(this@MainActivity, VrActivity.MODE_SCREEN) }
        })
        setContentView(root)
    }
}
