package com.leafvibe.youtuberecovery

import android.content.Context
import android.net.Uri
import android.os.Bundle
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView

class LeafTranscribeActivity:ComponentActivity(){
    override fun onCreate(savedInstanceState:Bundle?){
        super.onCreate(savedInstanceState)
        val prefs=getSharedPreferences("leaf_youtube_recovery",Context.MODE_PRIVATE)
        setContent {
            MaterialTheme(colorScheme=darkColorScheme(primary=androidx.compose.ui.graphics.Color(0xFF22C55E),background=androidx.compose.ui.graphics.Color(0xFF0F1B2B),surface=androidx.compose.ui.graphics.Color(0xFF17283B))) {
                var address by remember{mutableStateOf("https://www.youtube.com")}
                var current by remember{mutableStateOf("https://www.youtube.com")}
                var favorites by remember{mutableStateOf<List<String>>(prefs.getStringSet("transcribe_favorites",emptySet<String>())?.toList()?.sorted()?:emptyList())}
                var browser by remember{mutableStateOf<WebView?>(null)}
                Column(Modifier.fillMaxSize().padding(10.dp)) {
                    Row(horizontalArrangement=Arrangement.spacedBy(6.dp),modifier=Modifier.fillMaxWidth()) {
                        OutlinedTextField(value=address,onValueChange={address=it},modifier=Modifier.weight(1f),singleLine=true,label={Text("Site ou recherche")})
                        Button(onClick={
                            val target=if(address.startsWith("http://")||address.startsWith("https://"))address else if(address.contains(".")&&!address.contains(" "))"https://$address" else "https://www.google.com/search?q="+Uri.encode(address)
                            current=target
                        }){Text("Aller")}
                    }
                    Row(modifier=Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                        favorites.forEach { site -> AssistChip(onClick={address=site;current=site},label={Text(Uri.parse(site).host?:site)}) }
                    }
                    Row(horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(onClick={
                            val site=browser?.url ?: current
                            if(site.startsWith("http")){
                                favorites=(favorites+site).distinct().take(40).sorted()
                                prefs.edit().putStringSet("transcribe_favorites",favorites.toSet()).apply()
                            }
                        }){Text("Ajouter aux favoris")}
                        OutlinedButton(onClick={if(browser?.canGoBack()==true)browser?.goBack()}){Text("Retour")}
                        OutlinedButton(onClick={browser?.reload()}){Text("Actualiser")}
                    }
                    AndroidView(factory={ctx->WebView(ctx).apply{
                        settings.javaScriptEnabled=true
                        settings.domStorageEnabled=true
                        webViewClient=WebViewClient()
                        browser=this
                        loadUrl(current)
                    }},modifier=Modifier.weight(1f).fillMaxWidth(),update={browser=it})
                    LaunchedEffect(current){if(browser?.url!=current)browser?.loadUrl(current)}
                }
            }
        }
    }
}
