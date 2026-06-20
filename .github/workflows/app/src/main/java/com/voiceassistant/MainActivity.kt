package com.voiceassistant

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.provider.Settings
import android.speech.RecognizerIntent
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat

class MainActivity : AppCompatActivity() {

    private lateinit var statusText: TextView
    private lateinit var commandText: TextView
    private lateinit var btnStartListening: Button
    private lateinit var btnOpenAccessibility: Button

    private val speechManager: SpeechManager by lazy { SpeechManager(this) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        statusText = findViewById(R.id.statusText)
        commandText = findViewById(R.id.commandText)
        btnStartListening = findViewById(R.id.btnStartListening)
        btnOpenAccessibility = findViewById(R.id.btnOpenAccessibility)

        btnStartListening.setOnClickListener { requestPermissionsAndStart() }
        btnOpenAccessibility.setOnClickListener {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }

        checkPermissions()
    }

    override fun onResume() {
        super.onResume()
        val isAccessibilityEnabled = VoiceAssistantAccessibilityService.isRunning
        if (isAccessibilityEnabled) {
            statusText.text = "Erişilebilirlik: Açık"
            btnOpenAccessibility.text = "✓ Erişilebilirlik Aktif"
        } else {
            statusText.text = "Erişilebilirlik: Kapalı"
            btnOpenAccessibility.text = "⚙ Erişilebilirliği Aç"
        }
    }

    private fun checkPermissions() {
        val missing = PERMISSIONS.filter {
            ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
        }
        if (missing.isNotEmpty()) {
            ActivityCompat.requestPermissions(this, missing.toTypedArray(), PERMISSION_REQUEST_CODE)
        }
    }

    private fun requestPermissionsAndStart() {
        val missing = PERMISSIONS.filter {
            ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
        }
        if (missing.isNotEmpty()) {
            ActivityCompat.requestPermissions(this, missing.toTypedArray(), PERMISSION_REQUEST_CODE)
            return
        }
        if (!VoiceAssistantAccessibilityService.isRunning) {
            AlertDialog.Builder(this)
                .setTitle("Erişilebilirlik Gerekli")
                .setMessage("Telefonu sesle kontrol etmek için Erişilebilirlik servisini açmalısınız.")
                .setPositiveButton("Aç") { _, _ ->
                    startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                }
                .setNegativeButton("İptal", null)
                .show()
            return
        }
        startListening()
    }

    private fun startListening() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "tr-TR")
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Dinliyorum...")
        }
        try {
            speechManager.startListening(this, intent) { result ->
                commandText.text = "Komut: $result"
                processCommand(result)
            }
        } catch (e: Exception) {
            Toast.makeText(this, "Ses tanıma başlatılamadı: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }

    private fun processCommand(command: String) {
        val service = VoiceAssistantAccessibilityService.instance
        if (service != null) {
            val result = CommandProcessor.execute(service, command)
            speechManager.speak(result)
        } else {
            speechManager.speak("Erişilebilirlik servisi çalışmıyor.")
        }
    }

    override fun onDestroy() {
        speechManager.shutdown()
        super.onDestroy()
    }

    companion object {
        private const val PERMISSION_REQUEST_CODE = 1001
        private val PERMISSIONS = arrayOf(
            Manifest.permission.RECORD_AUDIO,
            Manifest.permission.CALL_PHONE,
            Manifest.permission.SEND_SMS,
            Manifest.permission.READ_CONTACTS,
            Manifest.permission.POST_NOTIFICATIONS
        )
    }
}
