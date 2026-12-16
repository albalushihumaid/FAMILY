package com.example.retrolauncher

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Button
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    private val pickRomLauncher =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
            uri?.let { launchGame(it) }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        val btnPickGame = findViewById<Button>(R.id.btnPickGame)
        btnPickGame.requestFocus()
        btnPickGame.setOnClickListener {
            pickRomLauncher.launch(arrayOf("*/*"))
        }
    }

    private fun launchGame(gameUri: Uri) {
        val retroArchIntent = Intent(Intent.ACTION_VIEW).apply {
            setClassName("com.retroarch", "com.retroarch.browser.retroactivity.RetroActivityFuture")
            setDataAndType(gameUri, "*/*")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }

        try {
            startActivity(retroArchIntent)
        } catch (_: ActivityNotFoundException) {
            val genericIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(gameUri, "*/*")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            try {
                startActivity(Intent.createChooser(genericIntent, "اختر المحاكي لتشغيل اللعبة"))
            } catch (_: Exception) {
                Toast.makeText(this, "ثبّت محاكياً مثل RetroArch أو DuckStation أولاً", Toast.LENGTH_LONG).show()
            }
        }
    }
}
