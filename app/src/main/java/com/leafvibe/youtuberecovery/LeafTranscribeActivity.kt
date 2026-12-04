package com.leafvibe.youtuberecovery

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import org.json.JSONObject
import java.util.Locale

class LeafTranscribeActivity : ComponentActivity() {
    private val prefs by lazy { getSharedPreferences("leaf_youtube_recovery", Context.MODE_PRIVATE) }
    private var videoUrl: String = ""
    private var storageKey: String = "manual"
    private var transcript by mutableStateOf("")
    private var partialText by mutableStateOf("")
    private var statusText by mutableStateOf("Prêt à transcrire")
    private var isListening by mutableStateOf(false)
    private var speechRecognizer: SpeechRecognizer? = null
    private var selectedLanguage by mutableStateOf("fr-FR")
    private var searchText by mutableStateOf("")
    private var sourceFormat by mutableStateOf("txt")
    private var importedFileName by mutableStateOf("")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        videoUrl = intent.getStringExtra("video_url").orEmpty()
        storageKey = Regex("[A-Za-z0-9_-]{11}").find(videoUrl)?.value
            ?: videoUrl.hashCode().toString().replace("-", "m")
        transcript = prefs.getString("transcript_$storageKey", "").orEmpty()
        sourceFormat = prefs.getString("transcript_format_$storageKey", "txt").orEmpty()
        importedFileName = prefs.getString("transcript_source_$storageKey", "").orEmpty()
        selectedLanguage = prefs.getString("transcript_language_$storageKey", "fr-FR").orEmpty()

        setContent {
            val importSubtitle = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
                if (uri != null) runCatching {
                    val imported = contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } ?: error("Fichier illisible")
                    require(imported.isNotBlank()) { "Le fichier est vide" }
                    val hasTiming = Regex("\\d{2}:\\d{2}:\\d{2}[,.]\\d{3}\\s*-->\\s*\\d{2}:\\d{2}:\\d{2}[,.]\\d{3}").containsMatchIn(imported)
                    require(hasTiming || imported.trimStart().startsWith("WEBVTT")) { "Aucun repère temporel SRT/VTT détecté" }
                    transcript = imported
                    sourceFormat = if (imported.trimStart().startsWith("WEBVTT")) "vtt" else "srt"
                    importedFileName = uri.lastPathSegment.orEmpty()
                    saveTranscript()
                    statusText = "Sous-titres importés et enregistrés"
                }.onFailure { statusText = "Import impossible : " + it.message }
            }
            val exportSubtitle = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(
                if (sourceFormat == "vtt") "text/vtt" else if (sourceFormat == "srt") "application/x-subrip" else "text/plain"
            )) { uri ->
                if (uri != null) runCatching {
                    contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(transcript) } ?: error("Impossible d\u0027écrire le fichier")
                    statusText = "Export terminé"
                }.onFailure { statusText = "Export impossible : " + it.message }
            }
            MaterialTheme(colorScheme = darkColorScheme(
                primary = Color(0xFF22C55E),
                background = Color(0xFF0F1B2B),
                surface = Color(0xFF17283B)
            )) {
                Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("LeafTranscribe", style = MaterialTheme.typography.headlineMedium)
                    Text(
                        if (videoUrl.isBlank()) "Transcription indépendante" else "Transcription liée à cette vidéo",
                        color = Color.LightGray
                    )
                    if (videoUrl.isNotBlank()) {
                        Text(videoUrl, style = MaterialTheme.typography.bodySmall, color = Color.LightGray)
                        OutlinedButton(onClick = {
                            startActivity(Intent(this@LeafTranscribeActivity, LeafPlayerActivity::class.java)
                                .putExtra("video_url", videoUrl))
                        }, modifier = Modifier.fillMaxWidth()) { Text("Ouvrir la vidéo dans LeafPlayer") }
                    }

                    Text("Dictée vocale", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "La dictée utilise le service vocal disponible sur ton Android. La disponibilité hors ligne dépend de ton appareil et de sa configuration.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.LightGray
                    )
                    var languageMenu by remember { mutableStateOf(false) }
                    Box {
                        OutlinedButton(onClick = { languageMenu = true }) {
                            Text(if (selectedLanguage == "fr-FR") "Français" else if (selectedLanguage == "en-US") "English" else "Español")
                        }
                        DropdownMenu(expanded = languageMenu, onDismissRequest = { languageMenu = false }) {
                            listOf("fr-FR" to "Français", "en-US" to "English", "es-ES" to "Español").forEach { (code, label) ->
                                DropdownMenuItem(text = { Text(label) }, onClick = {
                                    selectedLanguage = code
                                    languageMenu = false
                                })
                            }
                        }
                    }
                    Button(
                        onClick = { if (isListening) stopRecognition() else requestAndStartRecognition() },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text(if (isListening) "Arrêter la dictée" else "Démarrer la dictée") }
                    Text(statusText, color = if (isListening) Color(0xFF22C55E) else Color.LightGray)
                    if (partialText.isNotBlank()) {
                        Text("En cours : $partialText", color = Color(0xFFB7C7D8), style = MaterialTheme.typography.bodySmall)
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(onClick = {
                            val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            clipboard.setPrimaryClip(ClipData.newPlainText("LeafTranscribe", transcript))
                            Toast.makeText(this@LeafTranscribeActivity, "Texte copié", Toast.LENGTH_SHORT).show()
                        }, enabled = transcript.isNotBlank(), modifier = Modifier.weight(1f)) { Text("Copier") }
                        OutlinedButton(onClick = { saveTranscript(); exportText() }, enabled = transcript.isNotBlank(), modifier = Modifier.weight(1f)) { Text("Exporter TXT") }
                    }

                    Text("Texte transcrit", style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(value = searchText, onValueChange = { searchText = it }, modifier = Modifier.fillMaxWidth(), singleLine = true, label = { Text("Rechercher dans le texte") })
                    if (searchText.isNotBlank()) {
                        val count = Regex(Regex.escape(searchText), RegexOption.IGNORE_CASE).findAll(transcript).count()
                        Text(count.toString() + " occurrence(s)", style = MaterialTheme.typography.bodySmall, color = Color.LightGray)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(onClick = { importSubtitle.launch(arrayOf("text/*", "application/x-subrip", "application/octet-stream")) }, modifier = Modifier.weight(1f)) { Text("Importer SRT/VTT") }
                        OutlinedButton(onClick = { exportSubtitle.launch("LeafTranscribe-" + storageKey + "." + sourceFormat) }, enabled = transcript.isNotBlank(), modifier = Modifier.weight(1f)) { Text("Exporter") }
                    }
                    if (importedFileName.isNotBlank()) Text("Source : " + importedFileName, style = MaterialTheme.typography.bodySmall, color = Color.LightGray)
                    OutlinedTextField(
                        value = transcript,
                        onValueChange = { transcript = it; saveTranscript() },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 260.dp),
                        placeholder = { Text("La transcription apparaîtra ici. Tu peux aussi écrire ou corriger le texte manuellement.") },
                        minLines = 10
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(onClick = { saveTranscript(); Toast.makeText(this@LeafTranscribeActivity, "Transcription enregistrée", Toast.LENGTH_SHORT).show() }, modifier = Modifier.weight(1f)) { Text("Enregistrer") }
                        TextButton(onClick = {
                            transcript = ""
                            partialText = ""
                            saveTranscript()
                        }, modifier = Modifier.weight(1f)) { Text("Effacer") }
                    }
                    Text(
                        "À savoir : cette version transcrit la voix captée par le microphone et conserve le texte par vidéo. Elle ne récupère pas encore automatiquement la piste audio interne d'une vidéo YouTube. Cette étape nécessitera un moteur de transcription audio dédié.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFFFD18A)
                    )
                }
            }
        }
    }

    private fun saveTranscript() {
        prefs.edit()
            .putString("transcript_$storageKey", transcript)
            .putString("transcript_format_$storageKey", sourceFormat)
            .putString("transcript_source_$storageKey", importedFileName)
            .putString("transcript_language_$storageKey", selectedLanguage)
            .apply()
    }

    private fun exportText() {
        val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "text/plain"
            putExtra(Intent.EXTRA_TITLE, "LeafTranscribe-$storageKey.txt")
        }
        @Suppress("DEPRECATION")
        startActivityForResult(intent, 7412)
    }

    @Deprecated("Deprecated in Android")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 7412 && resultCode == RESULT_OK) {
            data?.data?.let { uri ->
                runCatching {
                    contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(transcript) }
                        ?: error("Impossible d'écrire le fichier")
                }.onSuccess {
                    Toast.makeText(this, "Transcription exportée", Toast.LENGTH_SHORT).show()
                }.onFailure {
                    Toast.makeText(this, "Export impossible : ${it.message}", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    private fun requestAndStartRecognition() {
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            statusText = "Aucun service de reconnaissance vocale disponible sur cet appareil."
            return
        }
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), 7411)
            return
        }
        startRecognition()
    }

    @Deprecated("Deprecated in Android")
    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 7411) {
            if (grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED) startRecognition()
            else statusText = "Autorisation microphone refusée."
        }
    }

    private fun startRecognition() {
        runCatching {
            speechRecognizer?.destroy()
            speechRecognizer = SpeechRecognizer.createSpeechRecognizer(this).apply {
                setRecognitionListener(object : RecognitionListener {
                    override fun onReadyForSpeech(params: Bundle?) { isListening = true; statusText = "Écoute en cours…" }
                    override fun onBeginningOfSpeech() { statusText = "Voix détectée…" }
                    override fun onRmsChanged(rmsdB: Float) {}
                    override fun onBufferReceived(buffer: ByteArray?) {}
                    override fun onEndOfSpeech() { statusText = "Traitement de la phrase…" }
                    override fun onError(error: Int) {
                        isListening = false
                        partialText = ""
                        statusText = when (error) {
                            SpeechRecognizer.ERROR_NO_MATCH -> "Aucune phrase reconnue. Réessaie."
                            SpeechRecognizer.ERROR_NETWORK -> "Service vocal indisponible : vérifie la connexion."
                            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Autorisation microphone manquante."
                            SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Le service vocal est déjà occupé."
                            SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "Aucune voix détectée."
                            else -> "Erreur de reconnaissance ($error)."
                        }
                    }
                    override fun onResults(results: Bundle?) {
                        val phrase = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                        if (phrase.isNotBlank()) {
                            transcript = listOf(transcript.trim(), phrase.trim()).filter { it.isNotBlank() }.joinToString("\n")
                            saveTranscript()
                        }
                        partialText = ""
                        isListening = false
                        statusText = if (phrase.isBlank()) "Aucun texte reconnu." else "Phrase ajoutée et enregistrée."
                    }
                    override fun onPartialResults(partialResults: Bundle?) {
                        partialText = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                    }
                    override fun onEvent(eventType: Int, params: Bundle?) {}
                })
                val request = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, selectedLanguage)
                    putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                    putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
                    putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
                }
                startListening(request)
            }
        }.onFailure {
            isListening = false
            statusText = "Impossible de démarrer la dictée : ${it.message}"
        }
    }

    private fun stopRecognition() {
        runCatching { speechRecognizer?.stopListening() }
        isListening = false
        statusText = "Arrêt demandé…"
    }

    override fun onDestroy() {
        runCatching { speechRecognizer?.destroy() }
        speechRecognizer = null
        super.onDestroy()
    }
}
