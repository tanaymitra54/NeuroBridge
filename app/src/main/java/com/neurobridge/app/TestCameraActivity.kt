package com.neurobridge.app

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import android.view.Gravity
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.google.android.material.floatingactionbutton.FloatingActionButton
import kotlinx.coroutines.launch

class TestCameraActivity : AppCompatActivity() {

    private lateinit var previewView: PreviewView
    private lateinit var cameraManager: CameraManager
    private lateinit var startButton: FloatingActionButton
    private lateinit var describeButton: FloatingActionButton
    private lateinit var voiceButton: FloatingActionButton
    private lateinit var descriptionTextView: TextView

    private lateinit var aiManager: AiManager
    private lateinit var voiceManager: VoiceManager

    private var isCameraRunning = false
    private var isListening = false

    private val requestPermissionsLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        if (permissions[Manifest.permission.CAMERA] == true && permissions[Manifest.permission.RECORD_AUDIO] == true) {
            Toast.makeText(this, "✅ Camera & Audio permissions granted", Toast.LENGTH_SHORT).show()
            startCamera()
        } else {
            Toast.makeText(this, "❌ Permissions denied", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setupLayout()
        checkPermissions()

        aiManager = AiManager(BuildConfig.OPEN_ROUTER_API_KEY)
        voiceManager = VoiceManager(
            context = this,
            onReady = { /* TTS is ready */ },
            onSpeechResult = { result ->
                Toast.makeText(this, "You said: $result", Toast.LENGTH_SHORT).show()
                // We can process the user's voice command here
            }
        )
    }

    private fun setupLayout() {
        previewView = PreviewView(this).apply {
            layoutParams = android.view.ViewGroup.LayoutParams(
                android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                android.view.ViewGroup.LayoutParams.MATCH_PARENT
            )
        }

        descriptionTextView = TextView(this).apply {
            layoutParams = android.widget.FrameLayout.LayoutParams(
                android.widget.FrameLayout.LayoutParams.MATCH_PARENT,
                android.widget.FrameLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                gravity = Gravity.TOP
            }
            setTextColor(ContextCompat.getColor(context, android.R.color.white))
            setBackgroundColor(ContextCompat.getColor(context, android.R.color.black))
            setPadding(16, 16, 16, 16)
        }

        startButton = FloatingActionButton(this).apply {
            layoutParams = android.widget.FrameLayout.LayoutParams(
                android.widget.FrameLayout.LayoutParams.WRAP_CONTENT,
                android.widget.FrameLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
                bottomMargin = 100
            }
            setImageResource(android.R.drawable.ic_media_play)
            setOnClickListener { toggleCamera() }
        }

        describeButton = FloatingActionButton(this).apply {
            layoutParams = android.widget.FrameLayout.LayoutParams(
                android.widget.FrameLayout.LayoutParams.WRAP_CONTENT,
                android.widget.FrameLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                gravity = Gravity.BOTTOM or Gravity.END
                bottomMargin = 100
                marginEnd = 32
            }
            setImageResource(android.R.drawable.ic_menu_search)
            setOnClickListener { describeScene() }
        }

        voiceButton = FloatingActionButton(this).apply {
            layoutParams = android.widget.FrameLayout.LayoutParams(
                android.widget.FrameLayout.LayoutParams.WRAP_CONTENT,
                android.widget.FrameLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                gravity = Gravity.BOTTOM or Gravity.START
                bottomMargin = 100
                marginStart = 32
            }
            setImageResource(android.R.drawable.ic_btn_speak_now)
            setOnClickListener { toggleListening() }
        }

        val frameLayout = android.widget.FrameLayout(this).apply {
            addView(previewView)
            addView(descriptionTextView)
            addView(startButton)
            addView(describeButton)
            addView(voiceButton)
        }

        setContentView(frameLayout)
    }

    private fun checkPermissions() {
        val requiredPermissions = arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)
        if (requiredPermissions.all { ContextCompat.checkSelfPermission(this, it) == PackageManager.PERMISSION_GRANTED }) {
            Toast.makeText(this, "✅ Permissions already granted", Toast.LENGTH_SHORT).show()
        } else {
            requestPermissionsLauncher.launch(requiredPermissions)
        }
    }

    private fun toggleCamera() {
        if (isCameraRunning) {
            stopCamera()
        } else {
            startCamera()
        }
    }

    private fun startCamera() {
        cameraManager = CameraManager(this, this, previewView) { /* Face detection callback */ }
        cameraManager.startCamera()
        isCameraRunning = true
        startButton.setImageResource(android.R.drawable.ic_media_pause)
    }

    private fun stopCamera() {
        if (::cameraManager.isInitialized) {
            cameraManager.stopCamera()
        }
        isCameraRunning = false
        startButton.setImageResource(android.R.drawable.ic_media_play)
    }

    private fun describeScene() {
        if (!isCameraRunning) {
            Toast.makeText(this, "Please start the camera first", Toast.LENGTH_SHORT).show()
            return
        }

        lifecycleScope.launch {
            val bitmap = previewView.bitmap ?: return@launch
            val base64Image = aiManager.bitmapToBase64(bitmap)
            val description = aiManager.getDescription(base64Image)
            descriptionTextView.text = description
            voiceManager.speak(description)
        }
    }

    private fun toggleListening() {
        if (isListening) {
            voiceManager.stopListening()
            isListening = false
            voiceButton.setImageResource(android.R.drawable.ic_btn_speak_now)
        } else {
            voiceManager.startListening()
            isListening = true
            voiceButton.setImageResource(android.R.drawable.ic_media_ff)
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        stopCamera()
        voiceManager.shutdown()
    }
}