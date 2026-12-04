package com.leafvibe.youtuberecovery

import android.app.Activity
import android.content.Intent
import android.content.pm.ActivityInfo
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.os.Build
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import org.json.JSONObject

/**
 * Full-screen LeafPlayer.
 * The WebView always occupies the complete app window; YouTube's own fullscreen
 * requests are handled through WebChromeClient custom-view callbacks.
 */
class LeafPlayerActivity : Activity() {
    private val backgroundColor = Color.rgb(107, 73, 53) // LeafColour · brun
    private val panel = Color.argb(226, 32, 107, 77) // LeafColour · vert
    private val green = Color.rgb(197, 164, 109) // LeafColour · or
    private val cream = Color.rgb(220, 203, 177) // LeafColour · sable

    private lateinit var root: FrameLayout
    private lateinit var player: WebView
    private lateinit var topBar: LinearLayout
    private lateinit var bottomPanel: LinearLayout
    private lateinit var toolsRow: LinearLayout
    private lateinit var toolsScroll: HorizontalScrollView
    private lateinit var showControlsButton: Button
    private lateinit var tools: MutableSet<String>
    private var currentVideoId: String = ""
    private var customView: View? = null
    private var customViewCallback: WebChromeClient.CustomViewCallback? = null
    private var previousOrientation: Int = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
    private var controlsVisible = true

    private val toolDescriptions = linkedMapOf(
        "LeafTranscript" to "Coller ou rédiger une transcription, puis la retrouver pour cette vidéo.",
        "LeafTranslate" to "Enregistrer la traduction ou les passages traduits. La traduction automatique n'est pas intégrée.",
        "LeafSummary" to "Rédiger et conserver un résumé personnel de cette vidéo.",
        "LeafSubtitles" to "Importer ou coller des sous-titres au format texte et les conserver par vidéo.",
        "LeafChapters" to "Conserver des repères temporels et retrouver les passages importants.",
        "LeafLinks" to "Noter et organiser les liens utiles associés à cette vidéo.",
        "LeafVocabulary" to "Enregistrer des mots, expressions et définitions à retenir.",
        "LeafNotes" to "Écrire des notes personnelles liées à cette vidéo.",
        "LeafSimilar" to "Regrouper des vidéos et chaînes similaires.",
        "LeafDiscover" to "Rechercher et découvrir des chaînes et vidéos YouTube.",
        "LeafPlaylist" to "Organiser des collections de vidéos et playlists.",
        "LeafGraph" to "Visualiser les relations entre chaînes et contenus.",
        "LeafStats" to "Consulter les statistiques de ta bibliothèque.",
        "LeafPlayer" to "Lire la vidéo avec le lecteur YouTube intégré."
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        applyImmersiveMode()

        val prefs = getSharedPreferences("leaf_youtube_recovery", MODE_PRIVATE)
        val defaults = setOf("LeafPlayer", "LeafTranscript", "LeafTranslate", "LeafSummary", "LeafNotes")
        tools = (prefs.getStringSet("active_video_tools", null) ?: defaults).toMutableSet()

        val rawUrl = intent.getStringExtra("video_url").orEmpty().trim()
        val videoId = extractVideoId(rawUrl)
        currentVideoId = videoId ?: rawUrl
        if (currentVideoId.isNotBlank()) {
            val history = (prefs.getStringSet("video_history", emptySet()) ?: emptySet()).toMutableSet()
            history.add(currentVideoId)
            val historyTimes = runCatching {
                JSONObject(prefs.getString("video_history_timestamps", "{}") ?: "{}")
            }.getOrDefault(JSONObject())
            historyTimes.put(currentVideoId, System.currentTimeMillis())
            prefs.edit().putStringSet("video_history", history)
                .putString("video_history_timestamps", historyTimes.toString()).apply()
        }

        root = FrameLayout(this).apply { setBackgroundColor(backgroundColor) }
        player = WebView(this).apply {
            setBackgroundColor(Color.BLACK)
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.mediaPlaybackRequiresUserGesture = true
            settings.loadsImagesAutomatically = true
            settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            CookieManager.getInstance().setAcceptCookie(true)
            CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                    val uri = request?.url ?: return false
                    val host = uri.host.orEmpty().lowercase()
                    return !(host == "youtube.com" || host.endsWith(".youtube.com") ||
                        host == "youtu.be" || host == "youtube-nocookie.com" ||
                        host.endsWith(".youtube-nocookie.com") || host == "googlevideo.com" ||
                        host.endsWith(".googlevideo.com") || host == "ytimg.com" ||
                        host.endsWith(".ytimg.com"))
                }

                override fun onReceivedError(view: WebView?, request: WebResourceRequest?, error: WebResourceError?) {
                    super.onReceivedError(view, request, error)
                    if (request?.isForMainFrame == true) {
                        Toast.makeText(this@LeafPlayerActivity, "Impossible de charger le lecteur. Vérifie ta connexion.", Toast.LENGTH_LONG).show()
                    }
                }
            }
            webChromeClient = object : WebChromeClient() {
                override fun onShowCustomView(view: View, callback: CustomViewCallback) {
                    if (customView != null) {
                        callback.onCustomViewHidden()
                        return
                    }
                    customView = view
                    customViewCallback = callback
                    previousOrientation = requestedOrientation
                    requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                    setControlsVisible(false)
                    root.addView(view, FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    ))
                    applyImmersiveMode()
                }

                override fun onHideCustomView() {
                    leaveYouTubeFullscreen()
                }
            }
        }
        root.addView(player, FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT
        ))

        buildOverlay(prefs)
        setContentView(root)
        // Start with the video unobstructed; the floating control reopens Leaf actions.
        setControlsVisible(false)

        if (videoId != null) {
            val html = """
                <!doctype html>
                <html><head>
                <meta name="viewport" content="width=device-width, initial-scale=1, maximum-scale=1">
                <style>
                  html,body{margin:0;padding:0;width:100%;height:100%;overflow:hidden;background:#000}
                  iframe{position:fixed;inset:0;width:100%;height:100%;border:0}
                </style></head>
                <body>
                  <iframe src="https://www.youtube.com/embed/$videoId?playsinline=1&rel=0&enablejsapi=1"
                    title="YouTube video player"
                    allow="accelerometer; autoplay; clipboard-write; encrypted-media; gyroscope; picture-in-picture; web-share; fullscreen"
                    referrerpolicy="strict-origin-when-cross-origin" allowfullscreen="true"></iframe>
                </body></html>
            """.trimIndent()
            player.loadDataWithBaseURL("https://www.youtube.com", html, "text/html", "UTF-8", null)
        } else {
            showInvalidLinkMessage(rawUrl)
        }
        refreshTools()
        intent.getStringExtra("open_tool")?.let { requested ->
            if (requested in toolDescriptions.keys) showTool(requested)
        }
    }

    private fun buildOverlay(prefs: android.content.SharedPreferences) {
        topBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(8), dp(6), dp(8), dp(6))
            setBackgroundColor(panel)
        }
        topBar.addView(makeButton("←") { finish() })
        topBar.addView(TextView(this).apply {
            text = "LEAFPLAYER"
            textSize = 16f
            setTextColor(green)
            setPadding(dp(8), 0, 0, 0)
        }, LinearLayout.LayoutParams(0, dp(44), 1f))
        topBar.addView(makeButton("Masquer") { setControlsVisible(false) })
        root.addView(topBar, FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP
        ))

        bottomPanel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(8), dp(6), dp(8), dp(8))
            setBackgroundColor(panel)
        }
        val actions = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        actions.addView(makeButton(if ((prefs.getStringSet("video_favorites", emptySet()) ?: emptySet()).contains(currentVideoId)) "★ Favori" else "☆ Favori", 1f) {
            val set = (prefs.getStringSet("video_favorites", emptySet()) ?: emptySet()).toMutableSet()
            if (!set.add(currentVideoId)) set.remove(currentVideoId)
            prefs.edit().putStringSet("video_favorites", set).apply()
            Toast.makeText(this, if (currentVideoId in set) "Ajouté aux favoris" else "Retiré des favoris", Toast.LENGTH_SHORT).show()
        })
        actions.addView(makeButton("＋ File", 1f) {
            LeafQueueStore.add(prefs, currentVideoId)
            Toast.makeText(this, "Vidéo ajoutée à LeafQueue", Toast.LENGTH_SHORT).show()
        })
        actions.addView(makeButton("⏮", 0.7f) {
            val queue = LeafQueueStore.read(prefs)
            val index = queue.indexOf(currentVideoId)
            val previousId = if (index > 0) queue[index - 1] else null
            if (previousId != null) {
                startActivity(Intent(this, LeafPlayerActivity::class.java).putExtra("video_url", "https://www.youtube.com/watch?v=$previousId"))
                finish()
            } else Toast.makeText(this, "Aucune vidéo précédente dans LeafQueue", Toast.LENGTH_SHORT).show()
        })
        actions.addView(makeButton("⏭", 0.7f) {
            val queue = LeafQueueStore.read(prefs)
            val index = queue.indexOf(currentVideoId)
            val nextId = if (index >= 0) queue.getOrNull(index + 1) else queue.firstOrNull()
            if (nextId != null) {
                startActivity(Intent(this, LeafPlayerActivity::class.java).putExtra("video_url", "https://www.youtube.com/watch?v=$nextId"))
                finish()
            } else Toast.makeText(this, "Aucune vidéo suivante dans LeafQueue", Toast.LENGTH_SHORT).show()
        })
        actions.addView(makeButton("✓ Vue", 1f) {
            val statuses = runCatching { JSONObject(prefs.getString("video_watch_statuses", "{}") ?: "{}") }.getOrDefault(JSONObject())
            statuses.put(currentVideoId, "Terminé")
            prefs.edit().putString("video_watch_statuses", statuses.toString()).apply()
            Toast.makeText(this, "Vidéo marquée comme terminée", Toast.LENGTH_SHORT).show()
        })
        actions.addView(makeButton("Outils", 1f) {
            toolsScroll.visibility = if (toolsScroll.visibility == View.VISIBLE) View.GONE else View.VISIBLE
        })
        bottomPanel.addView(actions)

        toolsScroll = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            visibility = View.GONE
        }
        toolsRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; setPadding(0, dp(6), 0, 0) }
        toolsScroll.addView(toolsRow)
        bottomPanel.addView(toolsScroll)
        bottomPanel.addView(TextView(this).apply {
            text = "Lecture intégrée YouTube · connexion Internet requise"
            textSize = 11f
            setTextColor(cream)
            setPadding(dp(4), dp(4), dp(4), 0)
        })
        root.addView(bottomPanel, FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM
        ))

        showControlsButton = makeButton("☰") { setControlsVisible(true) }
        showControlsButton.visibility = View.GONE
        root.addView(showControlsButton, FrameLayout.LayoutParams(
            dp(52), dp(48), Gravity.BOTTOM or Gravity.END
        ).apply { setMargins(0, 0, dp(12), dp(12)) })
    }

    private fun makeButton(label: String, weight: Float = 0f, action: () -> Unit): Button {
        return Button(this).apply {
            text = label
            textSize = 12f
            isAllCaps = false
            setTextColor(Color.WHITE)
            setBackgroundColor(Color.rgb(32, 107, 77))
            setOnClickListener { action() }
            if (weight > 0f) layoutParams = LinearLayout.LayoutParams(0, dp(44), weight)
        }
    }

    private fun refreshTools() {
        toolsRow.removeAllViews()
        toolsRow.addView(makeButton("⚙ Gérer") { showToolManager() }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(44)).apply { setMargins(dp(4), 0, dp(4), 0) })
        val visible = tools.filter { it in toolDescriptions.keys }.sortedBy { toolDescriptions.keys.indexOf(it) }
        if (visible.isEmpty()) {
            toolsRow.addView(TextView(this).apply { text = "Aucun outil sélectionné"; setTextColor(Color.WHITE); setPadding(dp(8), dp(12), dp(8), dp(12)) })
        }
        visible.forEach { name ->
            toolsRow.addView(makeButton(name.removePrefix("Leaf")) { showTool(name) },
                LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(44)).apply {
                    setMargins(dp(4), 0, dp(4), 0)
                })
        }
    }

    private fun saveTools() {
        getSharedPreferences("leaf_youtube_recovery", MODE_PRIVATE).edit()
            .putStringSet("active_video_tools", tools.toSet()).apply()
    }

    private fun showToolManager() {
        val available = toolDescriptions.keys.toList()
        val checked = available.map { it in tools }.toBooleanArray()
        android.app.AlertDialog.Builder(this)
            .setTitle("Outils visibles dans LeafPlayer")
            .setMultiChoiceItems(available.map { it.removePrefix("Leaf") }.toTypedArray(), checked) { _, which, isChecked ->
                val name = available[which]
                if (isChecked) tools.add(name) else tools.remove(name)
            }
            .setPositiveButton("Enregistrer") { _, _ ->
                saveTools()
                refreshTools()
            }
            .setNegativeButton("Annuler") { _, _ -> refreshTools() }
            .show()
    }

    private fun showTool(name: String) {
        val savedTools = mapOf(
            "LeafNotes" to ("notes" to "Notes de cette vidéo"),
            "LeafChapters" to ("chapters" to "Chapitres et horodatages"),
            "LeafLinks" to ("links" to "Liens associés à cette vidéo"),
            "LeafTranscript" to ("transcript" to "Transcription de cette vidéo"),
            "LeafTranslate" to ("translation" to "Traduction de cette vidéo"),
            "LeafSummary" to ("summary" to "Résumé de cette vidéo"),
            "LeafSubtitles" to ("subtitles" to "Sous-titres de cette vidéo"),
            "LeafVocabulary" to ("vocabulary" to "Vocabulaire de cette vidéo")
        )
        savedTools[name]?.let { (kind, title) -> showSavedTextTool(kind, title); return }
        android.app.AlertDialog.Builder(this).setTitle(name)
            .setMessage(toolDescriptions[name] ?: "Outil Leaf")
            .setPositiveButton("Compris", null).show()
    }

    private fun showSavedTextTool(kind: String, title: String) {
        val prefs = getSharedPreferences("leaf_youtube_recovery", MODE_PRIVATE)
        val key = "${kind}_${currentVideoId}"
        val input = android.widget.EditText(this).apply {
            minLines = 5
            setText(prefs.getString(key, ""))
            hint = when (kind) {
                "chapters" -> "00:00 Introduction\n02:35 Sujet suivant"
                "links" -> "https://…"
                "transcript" -> "Colle ici la transcription disponible…"
                "translation" -> "Colle ou rédige ici ta traduction…"
                "summary" -> "Résumé, idées clés et points à retenir…"
                "subtitles" -> "Colle ici les sous-titres (texte ou SRT)…"
                "vocabulary" -> "Mot — définition — exemple…"
                else -> "Mes notes sur cette vidéo…"
            }
        }
        android.app.AlertDialog.Builder(this).setTitle(title).setView(input)
            .setPositiveButton("Enregistrer") { _, _ -> prefs.edit().putString(key, input.text.toString()).apply() }
            .setNegativeButton("Annuler", null).show()
    }

    private fun setControlsVisible(visible: Boolean) {
        controlsVisible = visible
        topBar.visibility = if (visible) View.VISIBLE else View.GONE
        bottomPanel.visibility = if (visible) View.VISIBLE else View.GONE
        showControlsButton.visibility = if (visible) View.GONE else View.VISIBLE
    }

    private fun leaveYouTubeFullscreen() {
        val view = customView ?: return
        (view.parent as? ViewGroup)?.removeView(view)
        customView = null
        customViewCallback?.onCustomViewHidden()
        customViewCallback = null
        requestedOrientation = previousOrientation
        setControlsVisible(true)
        applyImmersiveMode()
    }

    private fun showInvalidLinkMessage(rawUrl: String) {
        val message = TextView(this).apply {
            text = "Lien vidéo non reconnu.\n\nAjoute une URL YouTube valide (youtube.com/watch?v=… ou youtu.be/…).\n\n$rawUrl"
            textSize = 16f
            setTextColor(cream)
            gravity = Gravity.CENTER
            setPadding(dp(24), dp(24), dp(24), dp(24))
        }
        root.addView(message, FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT
        ))
    }

    private fun applyImmersiveMode() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            window.setDecorFitsSystemWindows(false)
            window.insetsController?.let { controller ->
                controller.hide(WindowInsets.Type.systemBars())
                controller.systemBarsBehavior =
                    WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            }
        } else {
            @Suppress("DEPRECATION")
            window.decorView.systemUiVisibility = (
                View.SYSTEM_UI_FLAG_FULLSCREEN or
                    View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
                    View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or
                    View.SYSTEM_UI_FLAG_LAYOUT_STABLE or
                    View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or
                    View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                )
        }
        window.statusBarColor = Color.BLACK
        window.navigationBarColor = Color.BLACK
    }

    override fun onConfigurationChanged(newConfig: android.content.res.Configuration) {
        super.onConfigurationChanged(newConfig)
        // Keep the same WebView instance across portrait/landscape changes:
        // the embedded player and its playback position must not be reloaded.
        root.requestLayout()
        player.requestLayout()
        customView?.requestLayout()
        applyImmersiveMode()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) applyImmersiveMode()
    }

    @Deprecated("Deprecated in Android")
    override fun onBackPressed() {
        if (customView != null) leaveYouTubeFullscreen() else super.onBackPressed()
    }

    override fun onResume() {
        super.onResume()
        player.onResume()
        applyImmersiveMode()
    }

    override fun onPause() {
        player.onPause()
        super.onPause()
    }

    override fun onDestroy() {
        if (customView != null) leaveYouTubeFullscreen()
        player.stopLoading()
        player.loadUrl("about:blank")
        player.webChromeClient = null
        player.webViewClient = WebViewClient()
        player.destroy()
        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        super.onDestroy()
    }

    private fun extractVideoId(raw: String): String? {
        val value = raw.trim()
        if (value.matches(Regex("^[A-Za-z0-9_-]{11}$"))) return value
        return runCatching {
            val uri = Uri.parse(if (value.startsWith("http://") || value.startsWith("https://")) value else "https://$value")
            val host = uri.host.orEmpty().lowercase()
            val path = uri.path.orEmpty().trim('/').split('/').filter { it.isNotBlank() }
            val id = when {
                host == "youtu.be" || host.endsWith(".youtu.be") -> path.firstOrNull()
                path.firstOrNull() in setOf("embed", "shorts", "live", "v") -> path.getOrNull(1)
                uri.getQueryParameter("v") != null -> uri.getQueryParameter("v")
                else -> null
            }
            id?.takeIf { it.matches(Regex("^[A-Za-z0-9_-]{11}$")) }
        }.getOrNull()
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}
