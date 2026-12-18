package com.personal.jarvis

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.camera2.CameraManager
import android.net.Uri
import android.os.Bundle
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import android.widget.Button
import android.widget.LinearLayout
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.net.HttpURLConnection
import java.net.URL
import java.io.OutputStreamWriter
import java.util.concurrent.Executors
import org.json.JSONObject
import org.json.JSONArray

class MainActivity : Activity(), TextToSpeech.OnInitListener {
    private lateinit var status: TextView
    private lateinit var tts: TextToSpeech
    private var torchOn = false
    private lateinit var messageInput: EditText
    private val networkExecutor = Executors.newSingleThreadExecutor()
    // Set this to your deployed HTTPS backend URL. Never put your OpenAI API key here.
    private val aiBackendUrl = "https://YOUR-BACKEND-DOMAIN.example/chat"
    private val micRequest = 41
    private val speechRequest = 42

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        tts = TextToSpeech(this, this)
        buildScreen()
    }

    private fun buildScreen() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(28, 42, 28, 24)
            setBackgroundColor(0xFF071426.toInt())
        }
        val title = TextView(this).apply {
            text = "J.A.R.V.I.S"
            textSize = 32f
            setTextColor(0xFF55C7FF.toInt())
            textAlignment = TextView.TEXT_ALIGNMENT_CENTER
        }
        val subtitle = TextView(this).apply {
            text = "PERSONAL AI ASSISTANT  •  VERSION 3 AI"
            textSize = 12f
            setTextColor(0xFF9DB8D1.toInt())
            textAlignment = TextView.TEXT_ALIGNMENT_CENTER
        }
        status = TextView(this).apply {
            text = "System online. Tap a command or start Wake Mode."
            textSize = 16f
            setTextColor(0xFFFFFFFF.toInt())
            setPadding(8, 30, 8, 30)
            textAlignment = TextView.TEXT_ALIGNMENT_CENTER
        }
        root.addView(title)
        root.addView(subtitle)
        root.addView(status)
        messageInput = EditText(this).apply {
            hint = "Ask JARVIS anything / kuch bhi poochhein"
            textSize = 16f
            setTextColor(0xFFFFFFFF.toInt())
            setHintTextColor(0xFF9DB8D1.toInt())
            setPadding(18, 12, 18, 12)
            setSingleLine(false)
            minLines = 2
        }
        root.addView(messageInput)
        root.addView(makeButton("🧠  ASK JARVIS AI") { sendToAI() })
        root.addView(makeButton("🎙  SPEAK TO JARVIS") { startListening() })
        root.addView(makeButton("👂  START WAKE MODE (foreground)") { startWakeMode() })
        root.addView(makeButton("⏹  STOP WAKE MODE") { stopWakeMode() })
        root.addView(makeButton("🔦  Toggle flashlight") { toggleTorch() })
        root.addView(makeButton("▶  Open YouTube") { openPackageOrSearch("com.google.android.youtube", "https://www.youtube.com") })
        root.addView(makeButton("🌐  Search the web") { openWebSearch("latest technology") })
        root.addView(makeButton("💬  Open WhatsApp") {
            openPackageOrSearch("com.whatsapp", "https://www.whatsapp.com")
        })
        root.addView(makeButton("ℹ  Help / commands") {
            respond("Try: open YouTube, search for cats, tell me the time, turn on flashlight, or type a question for AI chat.")
        })
        setContentView(root)
    }

    private fun makeButton(label: String, action: () -> Unit): Button =
        Button(this).apply {
            text = label
            textSize = 14f
            setOnClickListener { action() }
        }

    private fun ensureMicPermission(onGranted: () -> Unit) {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) onGranted()
        else {
            requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), micRequest)
            pendingWakeStart = onGranted
        }
    }

    private var pendingWakeStart: (() -> Unit)? = null

    private fun startWakeMode() {
        ensureMicPermission {
            val service = Intent(this, WakeWordService::class.java)
            try {
                startForegroundService(service)
                status.text = "Wake Mode starting. Keep the JARVIS notification visible."
            } catch (e: Exception) {
                respond("Wake Mode could not start. Open the app and try again.")
            }
        }
    }

    private fun stopWakeMode() {
        stopService(Intent(this, WakeWordService::class.java))
        status.text = "Wake Mode stopped."
    }

    private fun startListening() {
        ensureMicPermission {
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "hi-IN")
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "hi-IN")
                putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak to JARVIS / JARVIS se baat karein")
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
            }
            try { startActivityForResult(intent, speechRequest) }
            catch (_: Exception) { respond("Speech recognition is not available on this phone.") }
        }
    }

    @Deprecated("Legacy activity result API retained for broad Android compatibility")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == speechRequest && resultCode == RESULT_OK) {
            val spoken = data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull().orEmpty()
            status.text = "You: $spoken"
            handleCommand(spoken)
        }
    }

    private fun handleCommand(raw: String) {
        val command = raw.lowercase(Locale.ROOT)
        when {
            command.contains("youtube") || command.contains("यूट्यूब") -> {
                openPackageOrSearch("com.google.android.youtube", "https://www.youtube.com")
                respond("Opening YouTube.")
            }
            command.contains("whatsapp") || command.contains("व्हाट्सएप") -> {
                openPackageOrSearch("com.whatsapp", "https://www.whatsapp.com")
                respond("Opening WhatsApp.")
            }
            command.contains("search") || command.contains("खोज") || command.contains("सर्च") -> {
                val query = raw.replace(Regex("(?i)search( for)?|खोजो|सर्च करो|सर्च"), "").trim().ifBlank { raw }
                openWebSearch(query)
                respond("Searching the web.")
            }
            command.contains("torch") || command.contains("flash") || command.contains("टॉर्च") -> toggleTorch()
            command.contains("date") || command.contains("तारीख") -> {
                val date = SimpleDateFormat("dd MMMM yyyy", Locale.getDefault()).format(Date())
                respond("Today is $date.")
            }
            command.contains("time") || command.contains("समय") || command.contains("कितने बजे") -> {
                val time = SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date())
                respond("The time is $time.")
            }
            command.contains("call") || command.contains("कॉल") -> {
                val number = Regex("[+]?\\d[\\d -]{7,}\\d").find(raw)?.value?.replace(" ", "")?.replace("-", "")
                if (number != null) {
                    startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$number")))
                    respond("Opening the dialer. Please confirm the call.")
                } else respond("Please say the phone number. I will open the dialer for your confirmation.")
            }
            command.contains("hello") || command.contains("नमस्ते") || command.contains("हेलो") || command.contains("jarvis") -> respond("Hello! Main JARVIS hoon. Ji, boliye. How can I help?")
            else -> askAI(raw)
        }
    }


    private fun sendToAI() {
        val prompt = messageInput.text.toString().trim()
        if (prompt.isBlank()) {
            respond("Please type a question or tap Speak to JARVIS.")
            return
        }
        messageInput.text.clear()
        askAI(prompt)
    }

    private fun askAI(prompt: String) {
        if (aiBackendUrl.contains("YOUR-BACKEND-DOMAIN")) {
            respond("AI Brain setup pending. Please add your secure backend URL in MainActivity.kt and follow the README setup steps.")
            return
        }
        runOnUiThread { status.text = "JARVIS AI is thinking…" }
        networkExecutor.execute {
            var connection: HttpURLConnection? = null
            try {
                connection = (URL(aiBackendUrl).openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 15000
                    readTimeout = 45000
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json; charset=utf-8")
                }
                val body = JSONObject().put("message", prompt).toString()
                OutputStreamWriter(connection.outputStream, Charsets.UTF_8).use { it.write(body) }
                val code = connection.responseCode
                val stream = if (code in 200..299) connection.inputStream else connection.errorStream
                val responseText = stream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                if (code !in 200..299) throw Exception("AI server error ($code)")
                val answer = JSONObject(responseText).optString("reply").ifBlank { "Sorry, I could not understand the AI response." }
                runOnUiThread { respond(answer) }
            } catch (e: Exception) {
                runOnUiThread { respond("AI connection failed. Check internet and backend setup, then try again.") }
            } finally {
                connection?.disconnect()
            }
        }
    }

    private fun openWebSearch(query: String) {
        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q=" + Uri.encode(query))))
    }

    private fun openPackageOrSearch(packageName: String, fallback: String) {
        val launch = packageManager.getLaunchIntentForPackage(packageName)
        if (launch != null) startActivity(launch) else startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(fallback)))
    }

    private fun toggleTorch() {
        try {
            val manager = getSystemService(CAMERA_SERVICE) as CameraManager
            val cameraId = manager.cameraIdList.firstOrNull { id ->
                manager.getCameraCharacteristics(id).get(android.hardware.camera2.CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
            if (cameraId == null) { respond("Flashlight is not available."); return }
            torchOn = !torchOn
            manager.setTorchMode(cameraId, torchOn)
            respond(if (torchOn) "Flashlight on." else "Flashlight off.")
        } catch (_: Exception) { respond("I could not control the flashlight on this device.") }
    }

    private fun respond(message: String) {
        status.text = message
        speak(message)
    }

    private fun speak(message: String) {
        if (::tts.isInitialized) tts.speak(message, TextToSpeech.QUEUE_FLUSH, null, "jarvis_reply")
    }

    override fun onInit(statusCode: Int) {
        if (statusCode == TextToSpeech.SUCCESS) tts.language = Locale("en", "IN")
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == micRequest && grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED) {
            val pending = pendingWakeStart
            pendingWakeStart = null
            pending?.invoke()
            Toast.makeText(this, "Microphone permission granted.", Toast.LENGTH_SHORT).show()
        } else if (requestCode == micRequest) {
            pendingWakeStart = null
            Toast.makeText(this, "Microphone permission is needed for voice features.", Toast.LENGTH_LONG).show()
        }
    }

    override fun onDestroy() {
        if (::tts.isInitialized) { tts.stop(); tts.shutdown() }
        networkExecutor.shutdownNow()
        super.onDestroy()
    }
}
