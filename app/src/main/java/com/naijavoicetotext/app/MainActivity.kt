package com.naijavoicetotext.app

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.view.Gravity
import android.view.View
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.Editable
import android.text.TextWatcher
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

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
    private lateinit var timerText: TextView
    private lateinit var levelBar: ProgressBar
    private lateinit var listenButton: Button
    private lateinit var finishButton: Button
    private var speechRecognizer: SpeechRecognizer? = null
    private var isListening = false
    private var isPaused = false
    private var pauseRequested = false
    private var darkMode = false
    private var recordingStartedAt = 0L
    private var elapsedBeforePause = 0L
    private var autoSave = true
    private val gold = Color.rgb(198, 154, 53)
    private val handler = Handler(Looper.getMainLooper())
    private val historyPrefs by lazy { getSharedPreferences("transcript_history", Context.MODE_PRIVATE) }
    private val timerRunnable = object : Runnable {
        override fun run() {
            if (isListening) {
                val elapsed = elapsedBeforePause + (System.currentTimeMillis() - recordingStartedAt)
                timerText.text = formatDuration(elapsed)
                handler.postDelayed(this, 500)
            }
        }
    }
    private val saveRunnable = Runnable { saveTranscriptToHistory() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        darkMode = getPreferences(Context.MODE_PRIVATE).getBoolean("dark_mode", false)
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
        content.addView(TextView(this).apply {
            text = "NAIJA VOICE"
            textSize = 13f
            letterSpacing = 0.18f
            setTextColor(gold)
            typeface = Typeface.DEFAULT_BOLD
        })
        content.addView(TextView(this).apply {
            text = "Voice to Text"
            textSize = 30f
            setTextColor(if (darkMode) Color.WHITE else Color.rgb(35, 31, 24))
            typeface = Typeface.DEFAULT_BOLD
            setPadding(0, dp(4), 0, dp(4))
        })
        content.addView(TextView(this).apply {
            text = "Speak naturally. Your words appear here."
            textSize = 15f
            setTextColor(if (darkMode) Color.LTGRAY else Color.DKGRAY)
        })

        val topActions = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val historyButton = actionButton("History")
        historyButton.setOnClickListener { showHistoryDialog() }
        val themeButton = actionButton(if (darkMode) "Light theme" else "Dark theme")
        themeButton.setOnClickListener {
            darkMode = !darkMode
            getPreferences(Context.MODE_PRIVATE).edit().putBoolean("dark_mode", darkMode).apply()
            val savedText = transcript.text.toString()
            buildInterface()
            transcript.setText(savedText)
        }
        topActions.addView(historyButton, weightParams())
        topActions.addView(themeButton, weightParams())
        content.addView(topActions, margins(top = 16))

        content.addView(label("Choose speaking language"), margins(top = 20, bottom = 8))
        languagePicker = Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, languages.map { it.label })
        }
        content.addView(languagePicker, margins(bottom = 14))

        val recordPanel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(12), dp(14), dp(12))
            background = rounded(if (darkMode) Color.rgb(43, 40, 34) else Color.WHITE, 14)
        }
        val recordRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        timerText = TextView(this).apply {
            text = "00:00"
            textSize = 22f
            typeface = Typeface.MONOSPACE
            setTextColor(if (darkMode) Color.WHITE else Color.rgb(35, 31, 24))
        }
        recordRow.addView(timerText, LinearLayout.LayoutParams(0, -2, 1f))
        listenButton = Button(this).apply {
            text = "●  Start speaking"
            setTextColor(Color.WHITE)
            setBackgroundColor(gold)
            isAllCaps = false
            textSize = 15f
            setOnClickListener {
                when {
                    isListening -> pauseListening()
                    isPaused -> resumeListening()
                    else -> beginListening()
                }
            }
        }
        recordRow.addView(listenButton)
        recordPanel.addView(recordRow)
        levelBar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100
            progress = 0
            progressTintList = android.content.res.ColorStateList.valueOf(gold)
        }
        recordPanel.addView(levelBar, margins(top = 8))
        finishButton = actionButton("Finish recording")
        finishButton.visibility = View.GONE
        finishButton.setOnClickListener { finishRecording() }
        recordPanel.addView(finishButton, margins(top = 6))
        content.addView(recordPanel, margins(bottom = 12))

        status = TextView(this).apply {
            text = "Ready. Select a language and tap Start speaking."
            textSize = 13f
            setTextColor(if (darkMode) Color.LTGRAY else Color.DKGRAY)
        }
        content.addView(status, margins(bottom = 12))
        content.addView(label("Your transcript"), margins(top = 8, bottom = 8))
        transcript = EditText(this).apply {
            hint = "Your recognized speech will appear here. You can edit it."
            gravity = Gravity.TOP or Gravity.START
            textSize = 17f
            minLines = 9
            setPadding(dp(14), dp(14), dp(14), dp(14))
            setTextColor(if (darkMode) Color.WHITE else Color.rgb(35, 31, 24))
            setHintTextColor(Color.GRAY)
            background = rounded(if (darkMode) Color.rgb(48, 48, 48) else Color.WHITE, 14)
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                    if (autoSave) {
                        handler.removeCallbacks(saveRunnable)
                        handler.postDelayed(saveRunnable, 900)
                    }
                }
                override fun afterTextChanged(s: Editable?) {}
            })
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
            if (text.isNotBlank()) startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, text)
            }, "Share transcript")) else toast("There is no text to share yet")
        }
        val clear = actionButton("Clear")
        clear.setOnClickListener {
            transcript.text.clear()
            timerText.text = "00:00"
            elapsedBeforePause = 0L
        }
        actions.addView(copy, weightParams())
        actions.addView(share, weightParams())
        actions.addView(clear, weightParams())
        content.addView(actions, margins(top = 12))

        content.addView(TextView(this).apply {
            text = "Your transcripts are saved on this device. Language availability depends on your phone's speech service; some Nigerian languages may not be supported yet."
            textSize = 12f
            setTextColor(if (darkMode) Color.LTGRAY else Color.GRAY)
        }, margins(top = 18))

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
            isPaused = false
            pauseRequested = false
            recordingStartedAt = System.currentTimeMillis()
            listenButton.text = "Ⅱ  Pause"
            finishButton.visibility = View.VISIBLE
            status.text = "Listening in ${language.label}…"
            handler.removeCallbacks(timerRunnable)
            handler.post(timerRunnable)
        } catch (error: Exception) {
            status.text = "Could not start listening: ${error.localizedMessage ?: "Please try again."}"
            isListening = false
        }
    }

    private fun pauseListening() {
        if (!isListening) return
        elapsedBeforePause += System.currentTimeMillis() - recordingStartedAt
        isListening = false
        isPaused = true
        pauseRequested = true
        handler.removeCallbacks(timerRunnable)
        speechRecognizer?.stopListening()
        listenButton.text = "▶  Resume"
        status.text = "Pausing… your current words are being saved."
    }

    private fun resumeListening() {
        isPaused = false
        beginListening()
    }

    private fun finishRecording() {
        if (isListening || isPaused) {
            pauseRequested = false
            isListening = false
            isPaused = false
            handler.removeCallbacks(timerRunnable)
            speechRecognizer?.stopListening()
            listenButton.text = "●  Start speaking"
            finishButton.visibility = View.GONE
            status.text = "Finishing transcription…"
        }
        handler.postDelayed(saveRunnable, 500)
    }

    private fun formatDuration(milliseconds: Long): String {
        val seconds = milliseconds / 1000
        return String.format(Locale.getDefault(), "%02d:%02d", seconds / 60, seconds % 60)
    }

    private fun saveTranscriptToHistory() {
        val text = transcript.text.toString().trim()
        if (text.isBlank()) return
        val items = readHistory()
        val language = languages.getOrNull(if (::languagePicker.isInitialized) languagePicker.selectedItemPosition else 0)?.label ?: "Unknown"
        val now = System.currentTimeMillis()
        val existing = items.optJSONObject(0)
        if (existing != null && existing.optString("text") == text) {
            existing.put("updated", now)
            existing.put("language", language)
        } else {
            items.put(0, JSONObject().put("text", text).put("language", language).put("updated", now))
        }
        while (items.length() > 100) items.remove(items.length() - 1)
        historyPrefs.edit().putString("items", items.toString()).apply()
    }

    private fun readHistory(): JSONArray = try {
        JSONArray(historyPrefs.getString("items", "[]"))
    } catch (_: Exception) { JSONArray() }

    private fun showHistoryDialog() {
        val allItems = readHistory()
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(8), dp(18), 0)
        }
        val search = EditText(this).apply { hint = "Search saved transcripts" }
        val list = android.widget.ListView(this)
        panel.addView(search)
        panel.addView(list, LinearLayout.LayoutParams(-1, dp(360)))
        val dialog = AlertDialog.Builder(this)
            .setTitle("Transcript history")
            .setView(panel)
            .setNegativeButton("Close", null)
            .setNeutralButton("Clear history", null)
            .create()

        fun refresh(query: String) {
            val labels = ArrayList<String>()
            val indexes = ArrayList<Int>()
            for (i in 0 until allItems.length()) {
                val item = allItems.optJSONObject(i) ?: continue
                val text = item.optString("text")
                val language = item.optString("language")
                if (query.isBlank() || text.contains(query, true) || language.contains(query, true)) {
                    val date = SimpleDateFormat("dd MMM, HH:mm", Locale.getDefault()).format(Date(item.optLong("updated")))
                    labels.add("$language • $date\n$text")
                    indexes.add(i)
                }
            }
            list.adapter = ArrayAdapter(this, android.R.layout.simple_list_item_1, labels)
            list.setOnItemClickListener { _, _, position, _ ->
                val item = allItems.optJSONObject(indexes[position])
                autoSave = false
                transcript.setText(item?.optString("text") ?: "")
                autoSave = true
                dialog.dismiss()
                status.text = "Transcript loaded from history."
            }
        }
        search.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) { refresh(s?.toString().orEmpty()) }
            override fun afterTextChanged(s: Editable?) {}
        })
        refresh("")
        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener {
                AlertDialog.Builder(this)
                    .setMessage("Delete all saved transcripts from this device?")
                    .setNegativeButton("Cancel", null)
                    .setPositiveButton("Delete") { _, _ ->
                        historyPrefs.edit().remove("items").apply()
                        refresh(search.text.toString())
                        toast("History cleared")
                    }.show()
            }
        }
        dialog.show()
    }

    override fun onReadyForSpeech(params: Bundle?) { status.text = "Listening… speak now." }
    override fun onBeginningOfSpeech() { status.text = "I can hear you…" }
    override fun onRmsChanged(rmsdB: Float) {
        if (::levelBar.isInitialized) levelBar.progress = (((rmsdB + 2f) / 12f) * 100).toInt().coerceIn(0, 100)
    }
    override fun onBufferReceived(buffer: ByteArray?) {}
    override fun onEndOfSpeech() {
        if (!pauseRequested) {
            isListening = false
            handler.removeCallbacks(timerRunnable)
            listenButton.text = "●  Start speaking"
            status.text = "Processing your speech…"
        }
    }
    override fun onError(error: Int) {
        isListening = false
        isPaused = false
        pauseRequested = false
        handler.removeCallbacks(timerRunnable)
        listenButton.text = "●  Start speaking"
        finishButton.visibility = View.GONE
        status.text = when (error) {
            SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Network problem. Check your internet and try again."
            SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> if (isPaused) "Paused. No words were recognized in that segment." else "I couldn't recognize speech. Try speaking clearly or choose another language."
            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission is required."
            SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED, SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE -> "This speech service does not support the selected language."
            else -> "Speech recognition stopped. Please try again."
        }
    }
    override fun onResults(results: Bundle?) {
        val spoken = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
        if (!spoken.isNullOrBlank()) {
            val current = transcript.text.toString().trim()
            autoSave = false
            transcript.setText(if (current.isEmpty()) spoken else "$current\n$spoken")
            transcript.setSelection(transcript.text.length)
            autoSave = true
            saveTranscriptToHistory()
        }
        if (pauseRequested) {
            pauseRequested = false
            isPaused = true
            isListening = false
            listenButton.text = "▶  Resume"
            status.text = "Paused. Tap Resume to continue."
        } else {
            isListening = false
            isPaused = false
            handler.removeCallbacks(timerRunnable)
            listenButton.text = "●  Start speaking"
            finishButton.visibility = View.GONE
            status.text = if (!spoken.isNullOrBlank()) "Transcription saved." else "No speech was recognized."
        }
    }
    override fun onPartialResults(partialResults: Bundle?) {
        val partial = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
        if (!partial.isNullOrBlank()) status.text = "Live: $partial"
    }
    override fun onEvent(eventType: Int, params: Bundle?) {}

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQUEST_AUDIO && grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED) beginListening()
        else if (requestCode == REQUEST_AUDIO) toast("Microphone permission was not granted")
    }

    override fun onDestroy() {
        handler.removeCallbacks(timerRunnable)
        handler.removeCallbacks(saveRunnable)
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
