package com.naijavoicetotext.app

import android.Manifest
import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.view.Gravity
import android.view.View
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable

class MainActivity : Activity(), RecognitionListener {
    private data class SpeechLanguage(val label: String, val tag: String)

    private val languages = listOf(
        SpeechLanguage("English (Nigeria)", "en-NG"),
        SpeechLanguage("Hausa", "ha-NG"),
        SpeechLanguage("Yorùbá", "yo-NG"),
        SpeechLanguage("Igbo", "ig-NG"),
        SpeechLanguage("Nigerian Pidgin", "en-NG"),
        SpeechLanguage("Fulfulde", "ff"),
        SpeechLanguage("Kanuri", "kr"),
        SpeechLanguage("Tiv", "tiv"),
        SpeechLanguage("Nupe", "nup"),
        SpeechLanguage("English (United States)", "en-US"),
        SpeechLanguage("French", "fr-FR"),
        SpeechLanguage("Arabic", "ar"),
        SpeechLanguage("Spanish", "es-ES"),
        SpeechLanguage("Portuguese", "pt-PT")
    )

    private lateinit var languagePicker: Spinner
    private lateinit var transcript: EditText
    private lateinit var status: TextView
    private lateinit var listenButton: Button
    private var speechRecognizer: SpeechRecognizer? = null
    private var isListening = false
    private var darkMode = false
    private val gold = Color.rgb(198, 154, 53)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        buildInterface()
        if (SpeechRecognizer.isRecognitionAvailable(this)) {
            speechRecognizer = SpeechRecognizer.createSpeechRecognizer(this).also {
                it.setRecognitionListener(this)
            }
        } else {
            status.text = "No speech-recognition service is available on this device."
            listenButton.isEnabled = false
        }
    }

    private fun buildInterface() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(24), dp(20), dp(20))
            setBackgroundColor(if (darkMode) Color.rgb(24, 24, 24) else Color.rgb(250, 247, 239))
        }
        val scroll = ScrollView(this)
        val content = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val brand = TextView(this).apply {
            text = "NAIJA VOICE"
            textSize = 13f
            letterSpacing = 0.18f
            setTextColor(gold)
            typeface = Typeface.DEFAULT_BOLD
        }
        val title = TextView(this).apply {
            text = "Voice to Text"
            textSize = 30f
            setTextColor(if (darkMode) Color.WHITE else Color.rgb(35, 31, 24))
            typeface = Typeface.DEFAULT_BOLD
            setPadding(0, dp(4), 0, dp(4))
        }
        val intro = TextView(this).apply {
            text = "Speak naturally. Your words appear here."
            textSize = 15f
            setTextColor(if (darkMode) Color.LTGRAY else Color.DKGRAY)
        }
        content.addView(brand)
        content.addView(title)
        content.addView(intro)

        val languageLabel = label("Choose speaking language")
        content.addView(languageLabel, margins(top = 24, bottom = 8))
        languagePicker = Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, languages.map { it.label })
        }
        content.addView(languagePicker, margins(bottom = 16))

        listenButton = Button(this).apply {
            text = "●  Start speaking"
            setTextColor(Color.WHITE)
            setBackgroundColor(gold)
            isAllCaps = false
            textSize = 17f
            setOnClickListener { if (isListening) stopListening() else beginListening() }
        }
        content.addView(listenButton, margins(bottom = 12))

        status = TextView(this).apply {
            text = "Ready. Select a language and tap Start speaking."
            textSize = 13f
            setTextColor(if (darkMode) Color.LTGRAY else Color.DKGRAY)
        }
        content.addView(status, margins(bottom = 12))

        val transcriptTitle = label("Your transcript")
        content.addView(transcriptTitle, margins(top = 8, bottom = 8))
        transcript = EditText(this).apply {
            hint = "Your recognized speech will appear here. You can edit it."
            gravity = Gravity.TOP or Gravity.START
            textSize = 17f
            minLines = 9
            setPadding(dp(14), dp(14), dp(14), dp(14))
            setTextColor(if (darkMode) Color.WHITE else Color.rgb(35, 31, 24))
            setHintTextColor(Color.GRAY)
            background = rounded(if (darkMode) Color.rgb(48, 48, 48) else Color.WHITE, 14)
        }
        content.addView(transcript, LinearLayout.LayoutParams(-1, dp(230)))

        val actions = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val copy = actionButton("Copy")
        copy.setOnClickListener {
            val text = transcript.text.toString()
            if (text.isNotBlank()) {
                val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                clipboard.setPrimaryClip(ClipData.newPlainText("Transcript", text))
                toast("Transcript copied")
            } else toast("There is no text to copy yet")
        }
        val share = actionButton("Share")
        share.setOnClickListener {
            val text = transcript.text.toString()
            if (text.isNotBlank()) {
                startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, text)
                }, "Share transcript"))
            } else toast("There is no text to share yet")
        }
        val clear = actionButton("Clear")
        clear.setOnClickListener { transcript.text.clear() }
        actions.addView(copy, weightParams())
        actions.addView(share, weightParams())
        actions.addView(clear, weightParams())
        content.addView(actions, margins(top = 12))

        val theme = Button(this).apply {
            text = "Switch to " + if (darkMode) "light" else "dark" + " theme"
            isAllCaps = false
            setOnClickListener { darkMode = !darkMode; buildInterface() }
        }
        content.addView(theme, margins(top = 12))
        val note = TextView(this).apply {
            text = "Language availability depends on the speech service installed on your phone. Some Nigerian languages may not be recognized yet."
            textSize = 12f
            setTextColor(if (darkMode) Color.LTGRAY else Color.GRAY)
        }
        content.addView(note, margins(top = 18))
        scroll.addView(content)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(root)
    }

    private fun beginListening() {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), REQUEST_AUDIO)
            return
        }
        val recognizer = speechRecognizer
        if (recognizer == null) {
            toast("Speech recognition is unavailable on this device")
            return
        }
        val language = languages[languagePicker.selectedItemPosition]
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, language.tag)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, language.tag)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak in ${language.label}")
        }
        try {
            recognizer.startListening(intent)
            isListening = true
            listenButton.text = "■  Stop speaking"
            status.text = "Listening in ${language.label}…"
        } catch (error: Exception) {
            status.text = "Could not start listening: ${error.localizedMessage ?: "Please try again."}"
            isListening = false
        }
    }

    private fun stopListening() {
        speechRecognizer?.stopListening()
        isListening = false
        listenButton.text = "●  Start speaking"
        status.text = "Finishing transcription…"
    }

    override fun onReadyForSpeech(params: Bundle?) { status.text = "Listening… speak now." }
    override fun onBeginningOfSpeech() { status.text = "I can hear you…" }
    override fun onRmsChanged(rmsdB: Float) {}
    override fun onBufferReceived(buffer: ByteArray?) {}
    override fun onEndOfSpeech() {
        isListening = false
        listenButton.text = "●  Start speaking"
        status.text = "Processing your speech…"
    }
    override fun onError(error: Int) {
        isListening = false
        listenButton.text = "●  Start speaking"
        status.text = when (error) {
            SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Network problem. Check your internet and try again."
            SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "I couldn't recognize speech. Try speaking clearly or choose another language."
            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission is required."
            SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED, SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE -> "This speech service does not support the selected language."
            else -> "Speech recognition stopped. Please try again."
        }
    }
    override fun onResults(results: Bundle?) {
        isListening = false
        listenButton.text = "●  Start speaking"
        val spoken = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
        if (!spoken.isNullOrBlank()) {
            val current = transcript.text.toString().trim()
            transcript.setText(if (current.isEmpty()) spoken else "$current\n$spoken")
            transcript.setSelection(transcript.text.length)
            status.text = "Transcription complete."
        } else status.text = "No speech was recognized."
    }
    override fun onPartialResults(partialResults: Bundle?) {
        val partial = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
        if (!partial.isNullOrBlank()) status.text = "Hearing: $partial"
    }
    override fun onEvent(eventType: Int, params: Bundle?) {}

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQUEST_AUDIO && grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED) beginListening()
        else if (requestCode == REQUEST_AUDIO) toast("Microphone permission was not granted")
    }

    override fun onDestroy() {
        speechRecognizer?.destroy()
        speechRecognizer = null
        super.onDestroy()
    }

    private fun label(value: String) = TextView(this).apply {
        text = value
        textSize = 15f
        typeface = Typeface.DEFAULT_BOLD
        setTextColor(if (darkMode) Color.WHITE else Color.rgb(50, 45, 35))
    }
    private fun actionButton(value: String) = Button(this).apply {
        text = value
        isAllCaps = false
        textSize = 13f
    }
    private fun rounded(color: Int, radius: Int) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(radius).toFloat()
        setStroke(dp(1), if (darkMode) Color.DKGRAY else Color.rgb(225, 219, 207))
    }
    private fun margins(top: Int = 0, bottom: Int = 0) = LinearLayout.LayoutParams(-1, -2).apply {
        setMargins(0, dp(top), 0, dp(bottom))
    }
    private fun weightParams() = LinearLayout.LayoutParams(0, -2, 1f).apply {
        setMargins(dp(2), 0, dp(2), 0)
    }
    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()
    private fun toast(message: String) = Toast.makeText(this, message, Toast.LENGTH_SHORT).show()

    companion object { private const val REQUEST_AUDIO = 101 }
}
