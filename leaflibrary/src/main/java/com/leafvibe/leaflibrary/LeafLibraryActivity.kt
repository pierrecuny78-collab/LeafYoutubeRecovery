package com.leafvibe.leaflibrary

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView

private val LeafGreen=androidx.compose.ui.graphics.Color(0xFF206B4D)
private val LeafNavy=androidx.compose.ui.graphics.Color(0xFFDCCBB1)
private val LeafPanel=androidx.compose.ui.graphics.Color(0xFFF0E5D5)

class LeafLibraryActivity:ComponentActivity(){
    override fun onCreate(savedInstanceState:Bundle?){
        super.onCreate(savedInstanceState)
        val moduleId=intent.getStringExtra("leaf_module_id")?.takeIf{it.isNotBlank()} ?: packageName
        val store=LeafLibraryStore(this,moduleId)
        setContent { LeafLibraryScreen(moduleId,store) }
    }
}

private data class LaunchableApp(val label:String,val packageName:String)

@Suppress("DEPRECATION")
private fun installedApps(context:Context):List<LaunchableApp> {
    val intent=Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    return context.packageManager.queryIntentActivities(intent,0).mapNotNull{info->
        val activity=info.activityInfo ?: return@mapNotNull null
        LaunchableApp(info.loadLabel(context.packageManager).toString(),activity.packageName)
    }.distinctBy{it.packageName}.sortedBy{it.label.lowercase()}
}

@Composable
private fun LeafLibraryScreen(moduleId:String,store:LeafLibraryStore){
    val context= LocalContext.current
    var tab by remember{mutableStateOf(0)}
    var sites by remember{mutableStateOf(store.loadSites())}
    var apps by remember{mutableStateOf(installedApps(context))}
    var apks by remember{mutableStateOf(store.listApks())}
    var address by remember{mutableStateOf("https://www.google.com")}
    var pageUrl by remember{mutableStateOf("https://www.google.com")}
    var webView by remember{mutableStateOf<WebView?>(null)}
    var message by remember{mutableStateOf("")}
    val treePicker= rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()){uri->
        if(uri!=null){runCatching{store.setTree(uri)}.onSuccess{message="Carte SD sélectionnée."}.onFailure{message="Impossible d'accéder au dossier sélectionné."}}
    }
    val apkPicker= rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){uri->
        if(uri!=null){val saved=store.importApk(uri);if(saved!=null){apks=store.listApks();message="APK enregistré : $saved"}else message="Import APK impossible."}
    }

    MaterialTheme(colorScheme=lightColorScheme(primary=LeafGreen,onPrimary=androidx.compose.ui.graphics.Color.White,background=LeafNavy,surface=LeafPanel,onSurface=androidx.compose.ui.graphics.Color(0xFF6B4935),secondary=androidx.compose.ui.graphics.Color(0xFFC5A46D))){
        Column(Modifier.fillMaxSize().padding(12.dp)) {
            Text("LeafLibrary",style=MaterialTheme.typography.headlineMedium,color=LeafGreen)
            Text("Module : $moduleId",style=MaterialTheme.typography.labelMedium,color=MaterialTheme.colorScheme.onSurfaceVariant)
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                Text(store.storageDescription(),modifier=Modifier.weight(1f),style=MaterialTheme.typography.bodySmall)
                TextButton(onClick={treePicker.launch(null)}){Text("Choisir SD")}
            }
            if(message.isNotBlank())Text(message,style=MaterialTheme.typography.bodySmall,color=LeafGreen)
            TabRow(selectedTabIndex=tab){
                listOf("Sites","Navigateur","Applications","APK").forEachIndexed{i,label->Tab(selected=tab==i,onClick={tab=i},text={Text(label)})}
            }
            when(tab){
                0->{
                    var siteUrl by remember{mutableStateOf("")}
                    var siteTitle by remember{mutableStateOf("")}
                    Column(Modifier.fillMaxWidth().padding(vertical=8.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){
                        OutlinedTextField(siteTitle,{siteTitle=it},modifier=Modifier.fillMaxWidth(),singleLine=true,label={Text("Nom du site")})
                        OutlinedTextField(siteUrl,{siteUrl=it},modifier=Modifier.fillMaxWidth(),singleLine=true,label={Text("Adresse https://…")})
                        Button(onClick={
                            val normalized=siteUrl.trim().let{if(it.startsWith("http://")||it.startsWith("https://"))it else "https://$it"}
                            if(siteTitle.isNotBlank() && normalized.contains(".") ){
                                sites=(sites+LeafSite(System.currentTimeMillis().toString(),siteTitle.trim(),normalized)).distinctBy{it.url}
                                store.saveSites(sites);siteTitle="";siteUrl="";message="Site ajouté aux favoris."
                            }else message="Indique un nom et une adresse valide."
                        },modifier=Modifier.fillMaxWidth()){Text("Ajouter aux favoris")}
                    }
                    LazyColumn(verticalArrangement=Arrangement.spacedBy(6.dp)){
                        items(sites,key={it.id}){site->
                            Card(shape=RoundedCornerShape(12.dp),colors=CardDefaults.cardColors(containerColor=LeafPanel)){
                                Row(Modifier.fillMaxWidth().padding(10.dp),verticalAlignment=Alignment.CenterVertically){
                                    Column(Modifier.weight(1f).clickable{address=site.url;pageUrl=site.url;tab=1}){
                                        Text(site.title,style=MaterialTheme.typography.titleMedium)
                                        Text(site.url,style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    TextButton(onClick={sites=sites.filterNot{it.id==site.id};store.saveSites(sites)}){Text("Supprimer")}
                                }
                            }
                        }
                    }
                }
                1->{
                    Row(verticalAlignment=Alignment.CenterVertically){
                        OutlinedTextField(address,{address=it},modifier=Modifier.weight(1f),singleLine=true,label={Text("Site ou recherche")})
                        Button(onClick={
                            pageUrl=when{
                                address.startsWith("http://")||address.startsWith("https://")->address
                                address.contains(".")&&!address.contains(" ")->"https://$address"
                                else->"https://www.google.com/search?q="+Uri.encode(address)
                            }
                        }){Text("Aller")}
                    }
                    Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){
                        TextButton(onClick={webView?.goBack()}){Text("Retour")}
                        TextButton(onClick={webView?.goForward()}){Text("Suivant")}
                        TextButton(onClick={webView?.reload()}){Text("Actualiser")}
                        TextButton(onClick={
                            val url=webView?.url ?: pageUrl
                            if(url.startsWith("http")){
                                val host=Uri.parse(url).host ?: url
                                sites=(sites+LeafSite(System.currentTimeMillis().toString(),host,url)).distinctBy{it.url}
                                store.saveSites(sites);message="Page ajoutée aux favoris."
                            }
                        }){Text("Favori ☆")}
                    }
                    AndroidView(factory={ctx->WebView(ctx).apply{
                        settings.javaScriptEnabled=true
                        settings.domStorageEnabled=true
                        settings.allowFileAccess=false
                        settings.allowContentAccess=false
                        webChromeClient=WebChromeClient()
                        webViewClient=object:WebViewClient(){
                            override fun shouldOverrideUrlLoading(view:WebView?,request:WebResourceRequest?):Boolean {
                                val scheme=request?.url?.scheme ?: return true
                                return scheme!="http" && scheme!="https"
                            }
                            override fun onPageFinished(view:WebView?,url:String?){if(url!=null){address=url}}
                        }
                        webView=this
                        loadUrl(pageUrl)
                    }},modifier=Modifier.weight(1f).fillMaxWidth(),update={webView=it})
                    LaunchedEffect(pageUrl){if(webView?.url!=pageUrl)webView?.loadUrl(pageUrl)}
                }
                2->{
                    Row(verticalAlignment=Alignment.CenterVertically){
                        Text("Applications installées",modifier=Modifier.weight(1f),style=MaterialTheme.typography.titleMedium)
                        TextButton(onClick={apps=installedApps(context)}){Text("Actualiser")}
                    }
                    LazyColumn{
                        items(apps,key={it.packageName}){app->
                            ListItem(headlineContent={Text(app.label)},supportingContent={Text(app.packageName)},trailingContent={
                                TextButton(onClick={
                                    val launch=context.packageManager.getLaunchIntentForPackage(app.packageName)
                                    if(launch!=null)context.startActivity(launch)
                                }){Text("Ouvrir")}
                            },colors=ListItemDefaults.colors(containerColor=LeafNavy))
                        }
                    }
                }
                3->{
                    Button(onClick={apkPicker.launch(arrayOf("application/vnd.android.package-archive","application/octet-stream"))},modifier=Modifier.fillMaxWidth()){Text("Importer un APK depuis le téléphone ou la SD")}
                    Text("Les APK restent des fichiers : l'installation est toujours confirmée par Android.",style=MaterialTheme.typography.bodySmall)
                    LazyColumn{
                        items(apks,key={it}){apk->
                            ListItem(headlineContent={Text(apk)},supportingContent={Text("APK enregistré dans LeafLibrary")},trailingContent={
                                TextButton(onClick={runCatching{store.installApk(apk)}.onFailure{message="Installation impossible : " + it.message}}){Text("Installer")}
                            },colors=ListItemDefaults.colors(containerColor=LeafNavy))
                        }
                    }
                }
            }
        }
    }
}
