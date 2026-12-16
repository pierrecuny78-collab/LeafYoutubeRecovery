package com.leafvibe.youtuberecovery

import android.content.Intent
import android.content.Context
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.*
import coil.compose.AsyncImage
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.json.JSONArray
import org.json.JSONObject

private val Navy=Color(0xFF6B4935)
private val Green=Color(0xFFC5A46D)
private val Panel=Color(0xFF206B4D)
private val LeafBrown=Color(0xFF6B4935)
private val LeafGold=Color(0xFFC5A46D)
private val LeafSand=Color(0xFFB69A7B)
private val defaults=listOf("Divertissement","Jeux vidéo","Jeux de société","Mode","Technologie","Musique","Cuisine","Voyages","Sport","Éducation","Autres","Non classées")
data class Channel(val id:String,val name:String,val url:String,val category:String,val notes:String="",val videos:String="",val playlists:String="",val favorite:Boolean=false,val collection:String="",val description:String="",val videoFolders:String="{}",val avatarUrl:String="",val socialLinks:String="")

class MainActivity:ComponentActivity(){
 private val prefs by lazy{getSharedPreferences("leaf_youtube_recovery",MODE_PRIVATE)}
 private fun readCategories():List<String> = runCatching{val a=JSONArray(prefs.getString("categories",null)?:return defaults);(0 until a.length()).map{a.getString(it)}}.getOrDefault(defaults)
 private fun saveCategories(v:List<String>){prefs.edit().putString("categories",JSONArray(v).toString()).apply()}
 private fun load():List<Channel> = runCatching {
  val array = JSONArray(prefs.getString("channels", "[]"))
  (0 until array.length()).mapNotNull { index ->
   val item = array.optJSONObject(index) ?: return@mapNotNull null
   runCatching {
    val url = item.optString("url").trim()
    val name = item.optString("name").trim().ifBlank { url.ifBlank { "Chaîne sans nom" } }
    val id = item.optString("id").trim().ifBlank { url.ifBlank { "legacy-$index" } }
    Channel(
     id = id,
     name = name,
     url = url,
     category = item.optString("category", "Non classées").ifBlank { "Non classées" },
     notes = item.optString("notes"),
     videos = item.optString("videos"),
     playlists = item.optString("playlists"),
     favorite = item.optBoolean("favorite", false),
     collection = item.optString("collection"),
     description = item.optString("description"),
     videoFolders = item.optString("videoFolders", "{}").ifBlank { "{}" },
     avatarUrl = item.optString("avatarUrl"),
     socialLinks = item.optString("socialLinks")
    )
   }.getOrNull()
  }
 }.getOrDefault(emptyList())
 private fun save(v:List<Channel>){val a=JSONArray();v.forEach{c->a.put(JSONObject().put("id",c.id).put("name",c.name).put("url",c.url).put("category",c.category).put("notes",c.notes).put("videos",c.videos).put("playlists",c.playlists).put("favorite",c.favorite).put("collection",c.collection) .put("description",c.description).put("videoFolders",c.videoFolders).put("avatarUrl",c.avatarUrl).put("socialLinks",c.socialLinks))};prefs.edit().putString("channels",a.toString()).apply()}
 override fun onCreate(savedInstanceState:Bundle?){super.onCreate(savedInstanceState);if(!prefs.getBoolean("dock_v04_migrated",false)){prefs.edit().putStringSet("home_tools",setOf("LeafPlayer")).putBoolean("dock_v04_migrated",true).apply()}
 if(!prefs.getBoolean("dock_v05_migrated",false)){prefs.edit().putBoolean("dock_v05_migrated",true).apply()}
 if(!prefs.getBoolean("dock_v06_selection_only",false)){val allowed=setOf("LeafPlayer");prefs.edit().putStringSet("home_tools",(prefs.getStringSet("home_tools",emptySet())?:emptySet()).intersect(allowed)).putBoolean("dock_v06_selection_only",true).apply()};setContent{
  var cats by remember{mutableStateOf(readCategories())};var channels by remember{mutableStateOf(load())};var selected by remember{mutableStateOf<Channel?>(null)};var showVideoLibrary by remember{mutableStateOf(false)};var requestedVideoTool by remember{mutableStateOf<String?>(null)}
  MaterialTheme(colorScheme=darkColorScheme(primary=Green,onPrimary=LeafBrown,background=Navy,surface=Panel,onSurface=Color(0xFFDCCBB1),onBackground=Color(0xFFDCCBB1),secondary=LeafSand,outline=LeafSand)){
   if(showVideoLibrary) VideoLibrary(channels,{updated->channels=updated;save(updated)},{showVideoLibrary=false;requestedVideoTool=null},{u->startActivity(Intent(this@MainActivity,LeafPlayerActivity::class.java).putExtra("video_url",u))},{channelId->selected=channels.firstOrNull{it.id==channelId};showVideoLibrary=false;requestedVideoTool=null},requestedVideoTool)
   else if(selected==null) Home(cats,channels,{cats=it;saveCategories(it)},{channels=it;save(it)},{selected=it},{q->startActivity(Intent(this@MainActivity,LeafSearchActivity::class.java).putExtra("search_query",q))},{tool->requestedVideoTool=tool;showVideoLibrary=true})
   else Detail(selected!!,cats,{selected=null},{u->channels=channels.map{if(it.id==u.id)u else it};save(channels);selected=u},{ChannelCatalogImporter.backupBeforeManualDelete(this@MainActivity,channels,cats);channels=channels.filterNot{it.id==selected!!.id};save(channels);selected=null},{u->startActivity(Intent(Intent.ACTION_VIEW,Uri.parse(if(u.startsWith("http"))u else "https://www.youtube.com/$u")))})
  }
 }}
}

@Composable private fun Home(cats:List<String>,channels:List<Channel>,saveCats:(List<String>)->Unit,saveChannels:(List<Channel>)->Unit,open:(Channel)->Unit,search:(String)->Unit,openLibrary:(String?)->Unit){
 var filter by remember{mutableStateOf("Toutes")};var query by remember{mutableStateOf("")};val context=LocalContext.current;var toolDialog by remember{mutableStateOf(false)};var selectedTool by remember{mutableStateOf("LeafPlayer")};var backupDialog by remember{mutableStateOf(false)};var backupText by remember{mutableStateOf("")};var backupMessage by remember{mutableStateOf("")};var exportPayload by remember{mutableStateOf("")};val exportLauncher=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")){uri->if(uri!=null)runCatching{context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use{it.write(exportPayload)}?:error("Impossible d’écrire le fichier.")}.onSuccess{android.widget.Toast.makeText(context,"Sauvegarde JSON enregistrée.",android.widget.Toast.LENGTH_LONG).show()}.onFailure{android.widget.Toast.makeText(context,"Export impossible : "+(it.message?:"erreur"),android.widget.Toast.LENGTH_LONG).show()}};var tools by remember{mutableStateOf(context.getSharedPreferences("leaf_youtube_recovery",Context.MODE_PRIVATE).getStringSet("home_tools",setOf("LeafPlayer","LeafTranscript","LeafTranslate","LeafSummary","LeafSubtitles","LeafChapters","LeafLinks","LeafVocabulary","LeafNotes","LeafSimilar","LeafDiscover","LeafPlaylist","LeafGraph","LeafStats","LeafSound","LeafColour","LeafBridge","LeafTracker","LeafWallpaper","LeafSearch","LeafExport"))!!.toSet())};val availableTools=listOf("LeafPlayer","LeafTranscript","LeafTranscribe","LeafTranslate","LeafSummary","LeafSubtitles","LeafChapters","LeafLinks","LeafVocabulary","LeafNotes","LeafSimilar","LeafDiscover","LeafPlaylist","LeafGraph","LeafStats","LeafSound","LeafColour","LeafBridge","LeafTracker","LeafWallpaper","LeafSearch","LeafExport","LeafActu","LeafLibrary","LeafBrowser","LeafFavorites","LeafBackup","LeafStorage","LeafAppManager","LeafUpdate","LeafHistory","LeafWidgets","LeafNavigation","LeafChannel","LeafWatch","LeafQueue","LeafMarkers","LeafCollections","LeafWeb","LeafMath","LeafPhysique-chimie","LeafHistoire","LeafGeographie","LeafTechnologie","LeafAstronomie","LeafAstrologie","LeafGeologie","LeafRecorder","LeafMontage","LeafRepair","LeafMotion","LeafMind","LeafMood","LeafDream","LeafJourney","LeafDiscovery","LeafQuest","LeafAlive","LeafAdventure")
 val importLauncher=rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()){uris->if(uris.isNotEmpty()){val result=runCatching{LeafBackupImporter.import(context,uris)};result.onSuccess{saveChannels(it.channels);saveCats(it.categories);backupMessage=it.message}.onFailure{backupMessage="Import impossible : "+(it.message ?: "fichier invalide")};backupDialog=true}}
 var catDialog by remember{mutableStateOf(false)};var editing by remember{mutableStateOf<String?>(null)};var catName by remember{mutableStateOf("")}
 var duplicateAuditDialog by remember{mutableStateOf(false)};var catalogueRollbackAvailable by remember{mutableStateOf(ChannelCatalogImporter.hasRollback(context))};var deleteRollbackAvailable by remember{mutableStateOf(ChannelCatalogImporter.hasManualDeleteRollback(context))};var homeSettingsDialog by remember{mutableStateOf(false)};var addDialog by remember{mutableStateOf(false)};var name by remember{mutableStateOf("")};var url by remember{mutableStateOf("")};var newCat by remember{mutableStateOf("Non classées")};var addError by remember{mutableStateOf("")};var avatarUrl by remember{mutableStateOf("")};var autoDescription by remember{mutableStateOf("")};var lookupBusy by remember{mutableStateOf(false)};var lookupMessage by remember{mutableStateOf("")}
 val shown=channels.filter{(filter=="Toutes"||it.category==filter)&&(query.isBlank()||it.name.contains(query,true)||it.url.contains(query,true)||it.description.contains(query,true)||it.notes.contains(query,true))}
 val duplicateGroups=channels.mapNotNull{channel->val groups=channel.videos.lines().map{it.trim()}.filter{it.isNotBlank()}.mapNotNull{url->extractYouTubeVideoId(url)?.let{id->id to url}}.groupBy({it.first},{it.second}).filterValues{it.size>1};if(groups.isEmpty())null else channel to groups}
 Scaffold(containerColor=Navy,bottomBar={Surface(color=Panel,tonalElevation=8.dp){Column(Modifier.fillMaxWidth().padding(vertical=6.dp)){Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal=8.dp),horizontalArrangement=Arrangement.spacedBy(8.dp)){tools.sortedBy{availableTools.indexOf(it)}.forEach{name->Surface(onClick={if(name in setOf("LeafBridge","LeafNotes","LeafSound","LeafTracker","LeafActu")){if(!launchLeafApp(context,name)){selectedTool=name;toolDialog=true}}else{selectedTool=name;toolDialog=true}},shape=MaterialTheme.shapes.medium,color=if(name=="LeafPlayer")Green else Navy){Column(Modifier.padding(horizontal=12.dp, vertical=8.dp),horizontalAlignment=androidx.compose.ui.Alignment.CenterHorizontally){Text(name.removePrefix("Leaf"),color=if(name=="LeafPlayer")Navy else Color.White,fontWeight=FontWeight.SemiBold,maxLines=1);Text("Leaf",color=if(name=="LeafPlayer")Navy else Green,style=MaterialTheme.typography.labelSmall)}}}};Row(Modifier.fillMaxWidth().padding(horizontal=12.dp),horizontalArrangement=Arrangement.End){TextButton(onClick={toolDialog=true;selectedTool="Personnaliser les Leaf visibles"}){Text("Personnaliser les Leaf visibles",color=Green)}}}}},floatingActionButton={FloatingActionButton(onClick={addDialog=true;name="";url="";addError="";avatarUrl="";autoDescription="";lookupMessage=""},containerColor=Green,contentColor=Navy){Icon(Icons.Default.Add,"Ajouter")}}){p->
 Column(Modifier.fillMaxSize().padding(p).verticalScroll(rememberScrollState()).padding(16.dp)){
 Text("LEAF COLOUR",color=Green,fontWeight=FontWeight.Bold);Text("YoutubeRecovery",style=MaterialTheme.typography.headlineMedium,fontWeight=FontWeight.Bold);Text("Bibliothèque de chaînes YouTube",color=Color.LightGray)
 Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp),verticalAlignment=androidx.compose.ui.Alignment.CenterVertically){
 Button(onClick={openLibrary(null)},modifier=Modifier.weight(1f).height(42.dp),contentPadding=PaddingValues(horizontal=10.dp,vertical=4.dp),colors=ButtonDefaults.buttonColors(containerColor=Green,contentColor=Navy)){Text("Bibliothèque vidéo",style=MaterialTheme.typography.labelLarge)}
 OutlinedButton(onClick={homeSettingsDialog=true},modifier=Modifier.height(42.dp),contentPadding=PaddingValues(horizontal=12.dp,vertical=4.dp)){Text("⚙ Paramètres")}
 }
 OutlinedTextField(query,{query=it},Modifier.fillMaxWidth(),placeholder={Text("Rechercher mes chaînes")},leadingIcon={Icon(Icons.Default.Search,null)},singleLine=true)
 TextButton(onClick={search(query)},enabled=query.isNotBlank()){Text("Rechercher sur YouTube")}
 Row(verticalAlignment=androidx.compose.ui.Alignment.CenterVertically){Text("Catégories",style=MaterialTheme.typography.titleLarge);Spacer(Modifier.weight(1f));TextButton(onClick={editing=null;catName="";catDialog=true}){Icon(Icons.Default.Add,null);Text("Ajouter")}}
 Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(8.dp)){
 FilterChip(selected=filter=="Toutes",onClick={filter="Toutes"},label={Text("Toutes ("+channels.size+")")})
 cats.forEach{c->FilterChip(selected=filter==c,onClick={filter=c},label={Text(c+" ("+channels.count{it.category==c}+")")})}
 }
 Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.End){TextButton(onClick={editing=null;catName="";catDialog=true}){Text("Gérer les catégories")}}
 Row(verticalAlignment=androidx.compose.ui.Alignment.CenterVertically){Text("Chaînes ("+shown.size+")",style=MaterialTheme.typography.titleLarge);Spacer(Modifier.weight(1f));TextButton(onClick={exportPayload=buildLeafYoutubeBackup(context,channels,cats);exportLauncher.launch("LeafYoutubeRecovery-backup-${System.currentTimeMillis()}.json")}){Icon(Icons.Default.Share,null);Text("Exporter")};TextButton(onClick={backupText="";backupDialog=true}){Text("Importer")}}
 Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(6.dp)){
  OutlinedButton(onClick={
   runCatching{ChannelCatalogImporter.importBundled(context,channels,cats)}
    .onSuccess{result->saveChannels(result.channels);saveCats(result.categories);catalogueRollbackAvailable=true;android.widget.Toast.makeText(context,"Catalogue ajouté : "+result.message,android.widget.Toast.LENGTH_LONG).show()}
    .onFailure{error->android.widget.Toast.makeText(context,"Catalogue impossible à importer : "+(error.message?:"erreur"),android.widget.Toast.LENGTH_LONG).show()}
  },modifier=Modifier.fillMaxWidth()){Text("Importer le catalogue (64 chaînes)")}
  if(catalogueRollbackAvailable) OutlinedButton(onClick={
   val restored=ChannelCatalogImporter.restoreLastImport(context)
   if(restored!=null){saveChannels(restored.channels);saveCats(restored.categories);catalogueRollbackAvailable=false;android.widget.Toast.makeText(context,"Dernier import annulé. Bibliothèque restaurée.",android.widget.Toast.LENGTH_LONG).show()}
  },modifier=Modifier.fillMaxWidth()){Text("Annuler le dernier import du catalogue")}
  if(deleteRollbackAvailable) OutlinedButton(onClick={
   val restored=ChannelCatalogImporter.restoreLastManualDelete(context)
   if(restored!=null){saveChannels(restored.channels);saveCats(restored.categories);deleteRollbackAvailable=false;android.widget.Toast.makeText(context,"Chaînes supprimées restaurées.",android.widget.Toast.LENGTH_LONG).show()}
  },modifier=Modifier.fillMaxWidth()){Text("Restaurer la dernière suppression de chaîne")}
 }
 Column(verticalArrangement=Arrangement.spacedBy(8.dp)){shown.forEach{c->Card(Modifier.fillMaxWidth().clickable{open(c)},colors=CardDefaults.cardColors(containerColor=Panel)){Row(Modifier.padding(12.dp),verticalAlignment=androidx.compose.ui.Alignment.CenterVertically){AsyncImage(model=c.avatarUrl.takeIf{it.isNotBlank()},contentDescription="Photo de profil de "+c.name,modifier=Modifier.size(52.dp));Column(Modifier.weight(1f).padding(start=10.dp)){Text(c.name,fontWeight=FontWeight.Bold);Text(c.category,color=Green);Text(c.url,color=Color.LightGray,maxLines=1);if(c.description.isNotBlank())Text(c.description,color=Color.LightGray,maxLines=2);if(c.collection.isNotBlank())Text("Collection : "+c.collection,color=Color.LightGray)}};IconButton(onClick={saveChannels(channels.map{if(it.id==c.id)it.copy(favorite=!it.favorite)else it})}){Icon(if(c.favorite)Icons.Default.Favorite else Icons.Default.FavoriteBorder,"Favori",tint=if(c.favorite)Green else Color.LightGray)}}}}

 }}
 if(homeSettingsDialog)AlertDialog(onDismissRequest={homeSettingsDialog=false},title={Text("Paramètres de l’accueil")},text={Column(verticalArrangement=Arrangement.spacedBy(8.dp)){
 Text("Outils de gestion",fontWeight=FontWeight.Bold)
 OutlinedButton(onClick={homeSettingsDialog=false;duplicateAuditDialog=true},modifier=Modifier.fillMaxWidth()){Text("Détecter et nettoyer les doublons")}
 OutlinedButton(onClick={homeSettingsDialog=false;context.startActivity(Intent(context,com.leafvibe.leaflibrary.LeafLibraryActivity::class.java).putExtra("leaf_module_id","leaf-youtube-recovery"))},modifier=Modifier.fillMaxWidth()){Text("Ouvrir LeafLibrary")}
 OutlinedButton(onClick={homeSettingsDialog=false;toolDialog=true;selectedTool="Personnaliser les Leaf visibles"},modifier=Modifier.fillMaxWidth()){Text("Personnaliser les modules Leaf")}
 Text("Les catégories restent accessibles directement sur l’accueil.")
 }},confirmButton={TextButton(onClick={homeSettingsDialog=false}){Text("Fermer")}})
 if(toolDialog)AlertDialog(onDismissRequest={toolDialog=false},title={Text(if(selectedTool=="Personnaliser les Leaf visibles")"Personnaliser les Leaf visibles" else selectedTool)},text={Column(Modifier.heightIn(max=440.dp).verticalScroll(rememberScrollState())){if(selectedTool=="Personnaliser les Leaf visibles"){
 Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){TextButton(onClick={tools=availableTools.toSet();context.getSharedPreferences("leaf_youtube_recovery",Context.MODE_PRIVATE).edit().putStringSet("home_tools",tools).apply()}){Text("Tout cocher")};TextButton(onClick={tools=emptySet();context.getSharedPreferences("leaf_youtube_recovery",Context.MODE_PRIVATE).edit().putStringSet("home_tools",tools).apply()}){Text("Tout décocher")}}
 Text("Coche les modules à afficher dans la barre du bas. La sélection est enregistrée sur cet appareil.")
 availableTools.forEach{name->Row(verticalAlignment=androidx.compose.ui.Alignment.CenterVertically){Checkbox(checked=name in tools,onCheckedChange={checked->tools=if(checked)tools+name else tools-name;context.getSharedPreferences("leaf_youtube_recovery",Context.MODE_PRIVATE).edit().putStringSet("home_tools",tools).apply()});Text(name,modifier=Modifier.weight(1f));Text(if(name in setOf("LeafBridge","LeafNotes","LeafSound","LeafTracker","LeafActu"))if(context.packageManager.getLaunchIntentForPackage(mapOf("LeafBridge" to "org.leafvibe.leafbridge","LeafNotes" to "com.leafvibe.leafnotes","LeafSound" to "com.leafvibe.leafsound","LeafTracker" to "com.leafvibe.leaftracker","LeafActu" to "fr.leafvibe.leafactu")[name] ?: "")!=null)"Installé" else "APK à installer" else "Module",color=Color.LightGray,style=MaterialTheme.typography.labelSmall)}}}else when(selectedTool){
 "LeafStats"->{val p=context.getSharedPreferences("leaf_youtube_recovery",Context.MODE_PRIVATE);val totalVideos=channels.sumOf{it.videos.lines().count{line->line.isNotBlank()}};val favorites=p.getStringSet("video_favorites",emptySet())?.size?:0;val history=p.getStringSet("video_history",emptySet())?.size?:0;val statuses=runCatching{JSONObject(p.getString("video_watch_statuses","{}")?:"{}")}.getOrDefault(JSONObject());val playlists=runCatching{JSONObject(p.getString("global_video_playlists","{}")?:"{}")}.getOrDefault(JSONObject());Text("Statistiques de ta bibliothèque",fontWeight=FontWeight.Bold);Text("Chaînes : "+channels.size);Text("Catégories : "+cats.size);Text("Vidéos enregistrées : "+totalVideos);Text("Favoris vidéo : "+favorites);Text("Vidéos consultées : "+history);Text("Statuts de visionnage : "+statuses.length());Text("Playlists globales : "+playlists.length());Text("Chaînes favorites : "+channels.count{it.favorite})}
 "LeafGraph"->{Text("Relations entre catégories et chaînes",fontWeight=FontWeight.Bold);cats.forEach{cat->val group=channels.filter{it.category==cat};if(group.isNotEmpty()){Text("📁 "+cat+" · "+group.size+" chaîne(s)",color=Green,fontWeight=FontWeight.SemiBold);group.forEach{Text("   ↳ "+it.name)}}}}
 "LeafSimilar"->{Text("Groupes de chaînes similaires (même catégorie)",fontWeight=FontWeight.Bold);val groups=cats.map{cat->cat to channels.filter{it.category==cat}}.filter{it.second.size>1};if(groups.isEmpty())Text("Ajoute plusieurs chaînes dans une même catégorie pour créer des groupes de comparaison.");groups.forEach{(cat,group)->Text(cat+" : "+group.joinToString(" · "){it.name})}}
 "LeafDiscover"->{Text("Recherche de nouvelles chaînes et vidéos sur YouTube.");OutlinedTextField(query,{query=it},Modifier.fillMaxWidth(),label={Text("Sujet, chaîne ou mots-clés")});Button(onClick={toolDialog=false;if(query.isNotBlank())search(query)},enabled=query.isNotBlank(),modifier=Modifier.fillMaxWidth()){Text("Rechercher sur YouTube")}}
 "LeafSearch"->{Text("Recherche locale dans tes chaînes.");OutlinedTextField(query,{query=it},Modifier.fillMaxWidth(),label={Text("Nom ou URL de chaîne")});channels.filter{query.isNotBlank()&&(it.name.contains(query,true)||it.url.contains(query,true)||it.description.contains(query,true))}.take(15).forEach{TextButton(onClick={toolDialog=false;open(it)}){Text(it.name+" · "+it.category)}}}
 "LeafPlaylist"->{Text("Gestion des playlists multi-chaînes : crée des listes, ajoute des vidéos et filtre la bibliothèque.");OutlinedButton(onClick={toolDialog=false;openLibrary(null)},modifier=Modifier.fillMaxWidth()){Text("Ouvrir le gestionnaire de playlists")}}
 "LeafExport"->{Text("La sauvegarde inclut les chaînes, catégories, vidéos, playlists globales, favoris, historique, statuts et outils texte.");Text("Utilise le bouton Exporter sur l'écran principal pour partager le fichier JSON.")}
 "LeafSound","LeafColour","LeafBridge","LeafTracker","LeafWallpaper","LeafNotes","LeafActu"->{Text("Application Leaf autonome. Si elle est installée, utilise le bouton pour la lancer. Les applications disponibles sont détectées par Android.");OutlinedButton(onClick={if(!launchLeafApp(context,selectedTool)) android.widget.Toast.makeText(context,"Application non installée",android.widget.Toast.LENGTH_LONG).show()},modifier=Modifier.fillMaxWidth()){Text("Ouvrir "+selectedTool)};val repoUrl=mapOf("LeafBridge" to "https://github.com/pierrecuny78-collab/LeafBridge","LeafNotes" to "https://github.com/pierrecuny78-collab/LeafNotes","LeafSound" to "https://github.com/pierrecuny78-collab/LeafSound","LeafTracker" to "https://github.com/pierrecuny78-collab/LeafTracker","LeafActu" to "https://github.com/pierrecuny78-collab/LeafActu")[selectedTool];if(repoUrl!=null)TextButton(onClick={context.startActivity(Intent(Intent.ACTION_VIEW,Uri.parse(repoUrl)))}){Text("Voir le dépôt GitHub")}}
 else->{if(selectedTool=="LeafTranscript")OutlinedButton(onClick={context.startActivity(Intent(context,LeafTranscribeActivity::class.java))},modifier=Modifier.fillMaxWidth()){Text("Ouvrir LeafTranscribe")};Text(when(selectedTool){"LeafPlayer"->"Lecteur vidéo YouTube intégré.";"LeafTranscript"->"Éditeur de transcription par vidéo.";"LeafTranslate"->"Éditeur de traduction par vidéo.";"LeafSummary"->"Éditeur de résumé par vidéo.";"LeafSubtitles"->"Éditeur de sous-titres par vidéo.";"LeafChapters"->"Repères temporels par vidéo.";"LeafLinks"->"Liens enregistrés par vidéo.";"LeafVocabulary"->"Vocabulaire enregistré par vidéo.";"LeafNotes"->"Notes personnelles par vidéo.";else->"Outil Leaf"});Text("Sélectionne une vidéo pour ouvrir directement cet outil. Le contenu est sauvegardé localement sur cet appareil.");OutlinedButton(onClick={toolDialog=false;openLibrary(selectedTool)},modifier=Modifier.fillMaxWidth()){Text("Choisir une vidéo et ouvrir l'outil")}}
}}},confirmButton={TextButton(onClick={toolDialog=false}){Text("Fermer")}})
 if(backupDialog) AlertDialog(
  onDismissRequest={backupDialog=false},
  title={Text("Importer une sauvegarde JSON ou ZIP")},
  text={Column(Modifier.heightIn(max=480.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)){
   Text("Importe plusieurs fichiers en une fois. Les chaînes et vidéos existantes sont fusionnées, sans remplacer tes données.")
   if(backupMessage.isNotBlank()) Text(backupMessage,color=Green)
   OutlinedButton(onClick={backupDialog=false;importLauncher.launch(arrayOf("application/json","application/zip","application/octet-stream","*/*"))},modifier=Modifier.fillMaxWidth()){Text("Choisir des fichiers JSON / ZIP")}
   Text("Ou colle le contenu d’une sauvegarde JSON :")
   OutlinedTextField(value=backupText,onValueChange={backupText=it},modifier=Modifier.fillMaxWidth(),minLines=5,maxLines=10)
  }},
  confirmButton={TextButton(onClick={
   if(backupText.isBlank()) backupDialog=false
   else runCatching{LeafBackupImporter.importJson(context,backupText,channels,cats)}
    .onSuccess{result->saveChannels(result.channels);saveCats(result.categories);backupMessage=result.message;backupText=""}
    .onFailure{error->backupMessage="Import impossible : "+(error.message?:"JSON invalide")}
  }){Text("Importer")}},
  dismissButton={TextButton(onClick={backupDialog=false}){Text("Fermer")}}
 )
 if(catDialog)AlertDialog(onDismissRequest={catDialog=false},title={Text(if(editing==null)"Ajouter une catégorie" else "Renommer la catégorie")},text={OutlinedTextField(catName,{catName=it},label={Text("Nom de catégorie")})},confirmButton={TextButton(onClick={val n=catName.trim();if(n.isNotBlank()&&n!="Non classées"){if(editing==null){if(n !in cats)saveCats(cats+n)}else if(n !in cats){saveCats(cats.map{if(it==editing)n else it});saveChannels(channels.map{if(it.category==editing)it.copy(category=n)else it});if(filter==editing)filter=n}};catDialog=false}){Text("Enregistrer")}},dismissButton={TextButton(onClick={catDialog=false}){Text("Annuler")}})
 if(duplicateAuditDialog) AlertDialog(
  onDismissRequest={duplicateAuditDialog=false},
  title={Text("Contrôle des doublons")},
  text={Column(Modifier.heightIn(max=420.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)){
   val duplicateCount=duplicateGroups.sumOf{it.second.values.sumOf{urls->urls.size-1}}
   Text(if(duplicateCount==0)"Aucun doublon vidéo détecté dans une même chaîne." else "$duplicateCount doublon(s) détecté(s) dans ${duplicateGroups.size} chaîne(s).")
   Text("Le contrôle compare les identifiants YouTube, pas seulement les URL. Une même vidéo enregistrée dans deux chaînes différentes est conservée dans les deux : cela préserve ton classement.")
   duplicateGroups.forEach{(channel,groups)->
    Text(channel.name,fontWeight=FontWeight.Bold,color=Green)
    groups.forEach{(id,urls)->Text("• ${urls.size} liens pour la même vidéo ($id)",style=MaterialTheme.typography.bodySmall)}
   }
   Text("Le nettoyage garde le premier lien de chaque vidéo dans chaque chaîne et conserve les classements du premier lien.")
  }},
  confirmButton={TextButton(enabled=duplicateGroups.isNotEmpty(),onClick={
   val cleaned=channels.map{channel->
    val seen=mutableSetOf<String>()
    val kept=mutableListOf<String>()
    val oldFolders=runCatching{JSONObject(channel.videoFolders)}.getOrDefault(JSONObject())
    val newFolders=JSONObject()
    channel.videos.lines().map{it.trim()}.filter{it.isNotBlank()}.forEach{url->
     val key=extractYouTubeVideoId(url)?.let{"yt:$it"} ?: "url:$url"
     if(seen.add(key)){kept.add(url);if(oldFolders.has(url))newFolders.put(url,oldFolders.optString(url,"À classer"))}
    }
    channel.copy(videos=kept.joinToString("\n"),videoFolders=newFolders.toString())
   }
   saveChannels(cleaned)
   duplicateAuditDialog=false
   android.widget.Toast.makeText(context,"Doublons internes supprimés. Les vidéos présentes dans plusieurs chaînes ont été conservées.",android.widget.Toast.LENGTH_LONG).show()
  }){Text("Nettoyer les doublons")}},
  dismissButton={TextButton(onClick={duplicateAuditDialog=false}){Text("Fermer")}}
 )
 if(addDialog)AlertDialog(onDismissRequest={addDialog=false},title={Text("Ajouter une chaîne existante")},text={Column(verticalArrangement=Arrangement.spacedBy(7.dp)){OutlinedTextField(name,{name=it;addError=""},label={Text("Nom de la chaîne ou @identifiant")},singleLine=true);OutlinedTextField(url,{url=it;addError=""},label={Text("URL ou identifiant (facultatif si recherche)")},singleLine=true);Button(enabled=name.isNotBlank()||url.isNotBlank(),onClick={lookupBusy=true;lookupMessage="Recherche de la chaîne…";Thread{val result=resolveYouTubeChannel(url.ifBlank{name});android.os.Handler(android.os.Looper.getMainLooper()).post{lookupBusy=false;if(result!=null){name=result.name.ifBlank{name};url=result.url;avatarUrl=result.avatarUrl;autoDescription=result.description;lookupMessage="Chaîne trouvée automatiquement."}else{lookupMessage="Aucun résultat fiable. Essaie avec le @identifiant ou le lien exact."}}}.start()},modifier=Modifier.fillMaxWidth()){Text(if(lookupBusy)"Recherche…" else "Trouver automatiquement la chaîne")};if(avatarUrl.isNotBlank())Row(verticalAlignment=androidx.compose.ui.Alignment.CenterVertically){AsyncImage(model=avatarUrl,contentDescription="Photo de profil",modifier=Modifier.size(64.dp));Text(name,fontWeight=FontWeight.Bold)};if(lookupMessage.isNotBlank())Text(lookupMessage,color=Green);if(autoDescription.isNotBlank())Text(autoDescription,color=Color.LightGray,maxLines=3);if(addError.isNotBlank())Text(addError,color=MaterialTheme.colorScheme.error);Text("Catégorie");var categoryMenuExpanded by remember{mutableStateOf(false)};Box{OutlinedButton(onClick={categoryMenuExpanded=true},modifier=Modifier.fillMaxWidth()){Text("Catégorie : $newCat")};DropdownMenu(expanded=categoryMenuExpanded,onDismissRequest={categoryMenuExpanded=false}){cats.forEach{c->DropdownMenuItem(text={Text(c)},onClick={newCat=c;categoryMenuExpanded=false})}}};TextButton(onClick={search(name)},enabled=name.isNotBlank()){Text("Ouvrir la recherche YouTube")}}},confirmButton={TextButton(enabled=name.isNotBlank()&&url.isNotBlank(),onClick={val normalized=normalizeYouTubeChannelUrl(url);when{normalized==null->addError="Lien non reconnu. Utilise une URL de chaîne YouTube, un @handle ou un ID UC…";channels.any{it.url.equals(normalized,true)}->addError="Cette chaîne est déjà enregistrée.";else->{saveChannels(channels+Channel(System.currentTimeMillis().toString(),name.trim(),normalized,newCat,description=autoDescription,avatarUrl=avatarUrl));name="";url="";addError="";avatarUrl="";autoDescription="";lookupMessage="";addDialog=false}}}){Text("Ajouter")}},dismissButton={TextButton(onClick={addDialog=false}){Text("Annuler")}})
}

@Composable
private fun Detail(
    c: Channel,
    cats: List<String>,
    back: () -> Unit,
    save: (Channel) -> Unit,
    delete: () -> Unit,
    openLink: (String) -> Unit
) {
    val context = LocalContext.current
    var category by remember(c.id) { mutableStateOf(c.category) }
    var notes by remember(c.id) { mutableStateOf(c.notes) }
    var videos by remember(c.id) { mutableStateOf(c.videos) }
    var bulkVideoText by remember(c.id) { mutableStateOf("") }
    var bulkVideoMessage by remember(c.id) { mutableStateOf("") }
    var playlists by remember(c.id) { mutableStateOf(c.playlists) }
    var collection by remember(c.id) { mutableStateOf(c.collection) }
    var description by remember(c.id) { mutableStateOf(c.description) }
    var socialLinks by remember(c.id) { mutableStateOf(c.socialLinks) }
    val videoFolders = remember(c.id) {
        mutableStateMapOf<String, String>().apply {
            runCatching { JSONObject(c.videoFolders) }.getOrDefault(JSONObject()).let { saved ->
                saved.keys().forEach { key -> put(key, saved.optString(key, "À classer")) }
            }
        }
    }
    var videoCategoryFilter by remember(c.id) { mutableStateOf("Toutes") }
    var favorite by remember(c.id) { mutableStateOf(c.favorite) }
    var confirmDelete by remember(c.id) { mutableStateOf(false) }
    val folderNames = remember(c.id) { runCatching { val raw=context.getSharedPreferences("leaf_youtube_recovery",Context.MODE_PRIVATE).getString("video_categories",null); if(raw.isNullOrBlank()) listOf("À classer","À regarder","À revoir","Favoris","Tutoriels","Musique","Divertissement","Jeux vidéo","Autres") else { val arr=JSONArray(raw); (0 until arr.length()).map{arr.getString(it)}.filter{it.isNotBlank()}.distinct().let{if("À classer" in it)it else listOf("À classer")+it} } }.getOrDefault(listOf("À classer","À regarder","À revoir","Favoris","Tutoriels","Musique","Divertissement","Jeux vidéo","Autres")) }
    val videoList = videos.lines().map { it.trim() }.filter { it.isNotBlank() }

    Column(
        modifier = Modifier.fillMaxSize().background(Navy).padding(16.dp)
    ) {
        TextButton(onClick = back) { Text("← Retour") }
        if (c.avatarUrl.isNotBlank()) AsyncImage(model=c.avatarUrl,contentDescription="Photo de profil de ${c.name}",modifier=Modifier.size(88.dp))
        Text(c.name, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Text(c.url, color = Color.LightGray)
        if (c.description.isNotBlank()) Text(c.description, color = Color.LightGray)
        Button(onClick = { openLink(c.url) }) { Text("Ouvrir sur YouTube") }

        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
                Text("Description de la chaîne", color = Green)
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 3,
                    label = { Text("Présentation, contenu, thèmes…") }
                )
            }
            item {
                Text("Catégorie", color = Green)
                var channelCategoryMenuExpanded by remember(c.id) { mutableStateOf(false) }
                Box {
                    OutlinedButton(onClick = { channelCategoryMenuExpanded = true }, modifier = Modifier.fillMaxWidth()) { Text("Catégorie : $category") }
                    DropdownMenu(expanded = channelCategoryMenuExpanded, onDismissRequest = { channelCategoryMenuExpanded = false }) {
                        cats.forEach { cat -> DropdownMenuItem(text = { Text(cat) }, onClick = { category = cat; channelCategoryMenuExpanded = false }) }
                    }
                }
            }
            item {
                Text("Vidéos enregistrées", color = Green)
                Text(
                    "Colle une URL YouTube par ligne. Les vidéos sont lues dans LeafPlayer sans téléchargement.",
                    color = Color.LightGray
                )
                OutlinedTextField(
                    value = videos,
                    onValueChange = { videos = it },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 4,
                    label = { Text("Une URL par ligne") }
                )
                OutlinedTextField(
                    value=bulkVideoText,
                    onValueChange={bulkVideoText=it},
                    modifier=Modifier.fillMaxWidth(),
                    minLines=3,
                    label={Text("Coller plusieurs liens en une fois")}
                )
                OutlinedButton(onClick={
                    val candidates=bulkVideoText.split(Regex("[\\s,;]+"))
                        .map{it.trim().trimEnd('.',',',')',']','}')}
                        .filter{it.isNotBlank()}
                    val existing=videos.lines().map{it.trim()}.filter{it.isNotBlank()}.distinctBy{extractYouTubeVideoId(it) ?: it}
                    val known=existing.mapNotNull{extractYouTubeVideoId(it)}.toMutableSet()
                    val added=mutableListOf<String>()
                    var invalid=0
                    candidates.forEach{candidate->
                        val id=extractYouTubeVideoId(candidate)
                        if(id==null) invalid++
                        else if(known.add(id)) added.add(candidate)
                    }
                    videos=(existing+added).distinct().joinToString("\n")
                    bulkVideoText=""
                    bulkVideoMessage="${added.size} lien(s) ajouté(s), $invalid lien(s) ignoré(s), doublons évités."
                },enabled=bulkVideoText.isNotBlank(),modifier=Modifier.fillMaxWidth()) { Text("Importer les liens collés") }
                if(bulkVideoMessage.isNotBlank()) Text(bulkVideoMessage,color=Green,style=MaterialTheme.typography.bodySmall)
            }
            item {
                Text("Collections de vidéos", color = Green)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = videoCategoryFilter == "Toutes",
                        onClick = { videoCategoryFilter = "Toutes" },
                        label = { Text("Toutes") }
                    )
                    folderNames.forEach { folder ->
                        FilterChip(
                            selected = videoCategoryFilter == folder,
                            onClick = { videoCategoryFilter = folder },
                            label = { Text(folder) }
                        )
                    }
                }
                val visibleCount = videoList.count {
                    videoCategoryFilter == "Toutes" ||
                        (videoFolders[it] ?: "À classer") == videoCategoryFilter
                }
                Text("$visibleCount vidéo(s)", color = Color.LightGray)
            }
            items(
                videoList.filter {
                    videoCategoryFilter == "Toutes" ||
                        (videoFolders[it] ?: "À classer") == videoCategoryFilter
                },
                key = { it }
            ) { videoUrl ->
                val videoIndex = videoList.indexOf(videoUrl) + 1
                val videoId = extractYouTubeVideoId(videoUrl)
                var menuExpanded by remember(videoUrl) { mutableStateOf(false) }
                var toolsExpanded by remember(videoUrl) { mutableStateOf(false) }

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = Panel)
                ) {
                    Column(modifier = Modifier.padding(8.dp)) {
                        Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                            if (videoId != null) {
                                AsyncImage(
                                    model = "https://img.youtube.com/vi/$videoId/hqdefault.jpg",
                                    contentDescription = "Miniature vidéo",
                                    modifier = Modifier.width(104.dp).height(60.dp)
                                )
                            }
                            Column(
                                modifier = Modifier.weight(1f).padding(start = 8.dp)
                            ) {
                                Text("Vidéo $videoIndex", color = Color.White, fontWeight = FontWeight.Bold)
                                Text(
                                    (videoFolders[videoUrl] ?: "À classer"),
                                    color = Green,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                            Button(
                                onClick = {
                                    context.startActivity(
                                        Intent(context, LeafPlayerActivity::class.java)
                                            .putExtra("video_url", videoUrl)
                                    )
                                }
                            ) { Text("Lire") }
                        }
                        TextButton(onClick = { menuExpanded = true }) {
                            Text("Ranger dans une catégorie")
                        }
                        DropdownMenu(
                            expanded = menuExpanded,
                            onDismissRequest = { menuExpanded = false }
                        ) {
                            folderNames.forEach { folder ->
                                DropdownMenuItem(
                                    text = { Text(folder) },
                                    onClick = {
                                        videoFolders[videoUrl] = folder
                                        menuExpanded = false
                                    }
                                )
                            }
                        }
                        Box {
                            OutlinedButton(onClick = { toolsExpanded = true }, modifier = Modifier.fillMaxWidth()) { Text("Outils de cette vidéo") }
                            DropdownMenu(expanded = toolsExpanded, onDismissRequest = { toolsExpanded = false }) {
                                listOf(
                                    "LeafTranscript" to "Transcrire",
                                    "LeafTranslate" to "Traduire",
                                    "LeafSummary" to "Résumé",
                                    "LeafSubtitles" to "Sous-titres",
                                    "LeafNotes" to "Notes",
                                    "LeafChapters" to "Chapitres",
                                    "LeafLinks" to "Liens",
                                    "LeafVocabulary" to "Vocabulaire"
                                ).forEach { (tool, label) ->
                                    DropdownMenuItem(text = { Text(label) }, onClick = {
                                        toolsExpanded = false
                                        playTool(context, videoUrl, tool)
                                    })
                                }
                            }
                        }
                    }
                }
            }
            item {
                Text("Liens de la chaîne", color = Green)
                Text("Un lien par ligne au format Nom | URL (Discord, Twitch, Instagram…)", color = Color.LightGray)
                OutlinedTextField(value=socialLinks,onValueChange={socialLinks=it},modifier=Modifier.fillMaxWidth(),minLines=3,label={Text("Discord | https://…")})
                socialLinks.lines().filter{it.contains("|")}.forEach { line -> val parts=line.split("|",limit=2); if(parts.size==2 && parts[1].trim().startsWith("http")) TextButton(onClick={openLink(parts[1].trim())}) { Text(parts[0].trim()+" ↗") } }
            }
            item {
                Text("Collection personnelle", color = Green)
                OutlinedTextField(
                    value = collection,
                    onValueChange = { collection = it },
                    modifier = Modifier.fillMaxWidth()
                )
            }
            item {
                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    Checkbox(checked = favorite, onCheckedChange = { favorite = it })
                    Text("Ajouter aux favoris")
                }
            }
            item {
                Text("Playlists", color = Green)
                OutlinedTextField(
                    value = playlists,
                    onValueChange = { playlists = it },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2
                )
            }
            item {
                Text("LeafNotes de cette chaîne", color = Green)
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 5
                )
            }
            item {
                Button(
                    onClick = {
                        save(
                            c.copy(
                                category = category,
                                notes = notes,
                                videos = videos,
                                playlists = playlists,
                                favorite = favorite,
                                collection = collection,
                                description = description,
                                socialLinks = socialLinks,
                                videoFolders = JSONObject().apply { videoFolders.forEach { (url, folder) -> put(url, folder) } }.toString()
                            )
                        )
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Enregistrer") }
                OutlinedButton(
                    onClick = { confirmDelete = true },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Supprimer cette fiche") }
            }
        }
    }
    if (confirmDelete) AlertDialog(
        onDismissRequest = { confirmDelete = false },
        title = { Text("Supprimer cette chaîne ?") },
        text = { Text("Cette action retire la fiche de ta bibliothèque. Une sauvegarde locale de toutes les chaînes sera créée avant la suppression et pourra être restaurée depuis l’accueil.") },
        confirmButton = {
            TextButton(onClick = { confirmDelete = false; delete() }) { Text("Confirmer la suppression") }
        },
        dismissButton = {
            TextButton(onClick = { confirmDelete = false }) { Text("Annuler") }
        }
    )
}

private data class LibraryVideo(val channelId:String,val channelName:String,val channelCategory:String,val url:String,val folder:String)

@Composable
private fun VideoLibrary(channels:List<Channel>,saveChannels:(List<Channel>)->Unit,back:()->Unit,play:(String)->Unit,openChannel:(String)->Unit,initialTool:String?=null) {
    val context = LocalContext.current
    val videoPrefs = context.getSharedPreferences("leaf_youtube_recovery", Context.MODE_PRIVATE)
    var query by remember { mutableStateOf("") }
    var manualVideoUrl by remember { mutableStateOf("") }
    var manualVideoTitle by remember { mutableStateOf("") }
    var manualVideoMessage by remember { mutableStateOf("") }
    var youtubeSearchQuery by remember { mutableStateOf("") }
    var folderFilter by remember { mutableStateOf("Toutes") }
    var quickFilter by remember { mutableStateOf("Toutes") }
    var watchFilter by remember { mutableStateOf("Tous les statuts") }
    var showAdvancedFilters by remember { mutableStateOf(false) }
    var sortMode by remember { mutableStateOf("Chaîne A–Z") }
    var sortMenuExpanded by remember { mutableStateOf(false) }
    var videoQueueOrder by remember { mutableStateOf(LeafQueueStore.read(videoPrefs)) }
    val videoQueueIds = videoQueueOrder.toSet()
    var queueDialog by remember { mutableStateOf(false) }
    val launchTool = initialTool?.takeIf { it in setOf("LeafTranscript","LeafTranslate","LeafSummary","LeafSubtitles","LeafChapters","LeafLinks","LeafVocabulary","LeafNotes") }
    var watchStatuses by remember { mutableStateOf(runCatching { JSONObject(videoPrefs.getString("video_watch_statuses", "{}") ?: "{}") }.getOrDefault(JSONObject())) }
    var favoriteVideoIds by remember { mutableStateOf(videoPrefs.getStringSet("video_favorites", emptySet())?.toSet() ?: emptySet()) }
    var historyVideoIds by remember { mutableStateOf(videoPrefs.getStringSet("video_history", emptySet())?.toSet() ?: emptySet()) }
    var historyTimestamps by remember { mutableStateOf(runCatching { JSONObject(videoPrefs.getString("video_history_timestamps", "{}") ?: "{}") }.getOrDefault(JSONObject())) }
    var selectedVideoDetails by remember { mutableStateOf<LibraryVideo?>(null) }
    var selectedCategoryVideo by remember { mutableStateOf<LibraryVideo?>(null) }
    val youtubePickLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if(result.resultCode == android.app.Activity.RESULT_OK) {
            val data=result.data
            val id=data?.getStringExtra("selected_video_id").orEmpty()
            val url=data?.getStringExtra("selected_video_url").orEmpty()
            val title=data?.getStringExtra("selected_video_title").orEmpty()
            if(id.isNotBlank() && url.isNotBlank()) {
                val next=historyVideoIds+id
                val times=JSONObject(historyTimestamps.toString()).put(id,System.currentTimeMillis())
                historyVideoIds=next
                historyTimestamps=times
                val editor=videoPrefs.edit().putStringSet("video_history",next).putString("video_history_timestamps",times.toString())
                if(title.isNotBlank()) editor.putString("video_title_$id",title)
                editor.apply()
                selectedCategoryVideo=LibraryVideo("","YouTube","Recherche",url,"À classer")
                manualVideoMessage="Vidéo sélectionnée. Choisis maintenant sa catégorie."
            }
        }
    }
    var globalPlaylists by remember { mutableStateOf(runCatching { JSONObject(context.getSharedPreferences("leaf_youtube_recovery", Context.MODE_PRIVATE).getString("global_video_playlists", "{}") ?: "{}") }.getOrDefault(JSONObject())) }
    var playlistDialogVideo by remember { mutableStateOf<LibraryVideo?>(null) }
    var createPlaylistDialog by remember { mutableStateOf(false) }
    var manageFoldersDialog by remember { mutableStateOf(false) }
    var newFolderName by remember { mutableStateOf("") }
    var renameFolderFrom by remember { mutableStateOf<String?>(null) }
    var renameFolderText by remember { mutableStateOf("") }
    var deleteFolderName by remember { mutableStateOf<String?>(null) }
    var removeVideoTarget by remember { mutableStateOf<LibraryVideo?>(null) }
    var newPlaylistName by remember { mutableStateOf("") }
    var importPlaylistDialog by remember { mutableStateOf(false) }
    var importPlaylistName by remember { mutableStateOf("") }
    var importPlaylistText by remember { mutableStateOf("") }
    var importTargetChannelId by remember { mutableStateOf(channels.firstOrNull()?.id.orEmpty()) }
    var importPlaylistResult by remember { mutableStateOf("") }
    var exportPlaylistText by remember { mutableStateOf("") }
    val exportPlaylistLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        if(uri!=null) runCatching {
            context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(exportPlaylistText) } ?: error("Impossible d'écrire le fichier.")
        }.onSuccess {
            android.widget.Toast.makeText(context,"Playlist exportée.",android.widget.Toast.LENGTH_LONG).show()
        }.onFailure {
            android.widget.Toast.makeText(context,"Export impossible : "+(it.message ?: "erreur"),android.widget.Toast.LENGTH_LONG).show()
        }
    }
    var playlistFilter by remember { mutableStateOf("Toutes") }
    var managePlaylistsDialog by remember { mutableStateOf(false) }
    var renamePlaylistName by remember { mutableStateOf<String?>(null) }
    var renamedPlaylistText by remember { mutableStateOf("") }
    var deletePlaylistName by remember { mutableStateOf<String?>(null) }
    var folders by remember { mutableStateOf(runCatching { val raw=videoPrefs.getString("video_categories",null); if(raw.isNullOrBlank()) listOf("À classer","À regarder","À revoir","Favoris","Tutoriels","Musique","Divertissement","Jeux vidéo","Autres") else { val arr=JSONArray(raw); (0 until arr.length()).map { arr.getString(it) }.filter { it.isNotBlank() }.distinct().let { if("À classer" in it) it else listOf("À classer")+it } } }.getOrDefault(listOf("À classer","À regarder","À revoir","Favoris","Tutoriels","Musique","Divertissement","Jeux vidéo","Autres"))) }
    val playlistNames = globalPlaylists.keys().asSequence().toList().sorted()
    fun savePlaylists(updated: JSONObject) {
        globalPlaylists = updated
        context.getSharedPreferences("leaf_youtube_recovery", Context.MODE_PRIVATE).edit().putString("global_video_playlists", updated.toString()).apply()
    }
    fun playlistUrls(name: String): Set<String> {
        val arr = globalPlaylists.optJSONArray(name) ?: JSONArray()
        return (0 until arr.length()).mapNotNull { arr.optString(it).takeIf { value -> value.isNotBlank() } }.toSet()
    }
    val rawChannelVideos = channels.flatMap { channel ->
        val saved = runCatching { JSONObject(channel.videoFolders) }.getOrDefault(JSONObject())
        channel.videos.lines().map { it.trim() }.filter { it.isNotBlank() }.map { url ->
            LibraryVideo(channel.id,channel.name,channel.category,url,saved.optString(url,"À classer"))
        }
    }
    // Deduplicate globally by YouTube video ID, not by URL spelling or channel.
    val channelVideos = rawChannelVideos.groupBy { video ->
        extractYouTubeVideoId(video.url)?.let { "yt:$it" } ?: "url:${video.url.trim().trimEnd('/')}"
    }.values.map { copies ->
        // Keep one library card per video, but retain every channel association for display/search.
        val primary = copies.firstOrNull { it.folder != "À classer" } ?: copies.first()
        primary.copy(
            channelName = copies.map { it.channelName }.filter { it.isNotBlank() }.distinct().joinToString(" · ").ifBlank { primary.channelName },
            channelCategory = copies.map { it.channelCategory }.filter { it.isNotBlank() }.distinct().joinToString(" · ").ifBlank { primary.channelCategory }
        )
    }
    // LeafPlayer history must not add a second copy of a video already in a channel.
    val knownVideoIds = channelVideos.mapNotNull { extractYouTubeVideoId(it.url) }.toSet()
    val standaloneFolders = runCatching { JSONObject(videoPrefs.getString("video_library_folders","{}") ?: "{}") }.getOrDefault(JSONObject())
    val historyVideos = historyVideoIds.filterNot { it in knownVideoIds }.map { id ->
        val url = "https://www.youtube.com/watch?v=$id"
        LibraryVideo("", "Historique LeafPlayer", "Historique", url, standaloneFolders.optString(id,"À classer"))
    }
    val allVideos = (channelVideos + historyVideos).distinctBy { video ->
        extractYouTubeVideoId(video.url)?.let { "yt:$it" } ?: "url:${video.url.trim().trimEnd('/')}"
    }
    val filteredVideos = allVideos.filter { video ->
        val id = extractYouTubeVideoId(video.url) ?: video.url
        (folderFilter=="Toutes" || video.folder==folderFilter || video.folder.startsWith(folderFilter+"/")) &&
        (playlistFilter=="Toutes" || video.url in playlistUrls(playlistFilter)) &&
        (quickFilter=="Toutes" || (quickFilter=="Favoris" && id in favoriteVideoIds) || (quickFilter=="Historique" && id in historyVideoIds) || (quickFilter=="File" && id in videoQueueIds) || (quickFilter=="À reprendre" && watchStatuses.optString(id,"À regarder")=="En cours") || (quickFilter=="À voir" && watchStatuses.optString(id,"À regarder")=="À regarder")) &&
        (watchFilter=="Tous les statuts" || watchStatuses.optString(id, "À regarder")==watchFilter) &&
        (query.isBlank() || listOf(video.url,video.channelName,video.channelCategory,video.folder,videoPrefs.getString("notes_$id","").orEmpty(),videoPrefs.getString("chapters_$id","").orEmpty(),videoPrefs.getString("links_$id","").orEmpty(),videoPrefs.getString("transcript_$id","").orEmpty(),videoPrefs.getString("summary_$id","").orEmpty(),videoPrefs.getString("translation_$id","").orEmpty(),videoPrefs.getString("subtitles_$id","").orEmpty(),videoPrefs.getString("vocabulary_$id","").orEmpty(),videoPrefs.getString("video_title_$id","").orEmpty()).any{it.contains(query,true)})
    }
    val shown = when {
        quickFilter=="File" -> filteredVideos.sortedBy { videoQueueOrder.indexOf(extractYouTubeVideoId(it.url) ?: it.url).let { index -> if(index<0) Int.MAX_VALUE else index } }
        sortMode=="Chaîne Z–A" -> filteredVideos.sortedByDescending{it.channelName.lowercase()}
        sortMode=="Catégorie" -> filteredVideos.sortedBy{it.folder.lowercase()}
        sortMode=="Lien A–Z" -> filteredVideos.sortedBy{it.url.lowercase()}
        sortMode=="Historique récent" -> filteredVideos.sortedByDescending{video->historyTimestamps.optLong(extractYouTubeVideoId(video.url) ?: video.url,0L)}
        else -> filteredVideos.sortedBy{it.channelName.lowercase()}
    }
    val watchingCount = watchStatuses.keys().asSequence().count { watchStatuses.optString(it)=="En cours" }
    val finishedCount = watchStatuses.keys().asSequence().count { watchStatuses.optString(it)=="Terminé" }
    Column(Modifier.fillMaxSize().background(Navy).padding(16.dp)) {
        TextButton(onClick=back) { Text("← Retour aux chaînes") }
        Text("Bibliothèque vidéo",style=MaterialTheme.typography.headlineMedium,fontWeight=FontWeight.Bold)
        Text("${allVideos.size} vidéos · ${watchingCount} en cours · ${finishedCount} terminées",color=Color.LightGray)
        Button(onClick={youtubePickLauncher.launch(Intent(context,LeafSearchActivity::class.java).putExtra("pick_video",true))},modifier=Modifier.fillMaxWidth()) {
            Icon(Icons.Default.Search,contentDescription=null)
            Spacer(Modifier.width(8.dp))
            Text("Rechercher une vidéo sur YouTube et l'enregistrer")
        }
        Text("Ajoute une vidéo en collant son lien YouTube. Elle sera enregistrée ici, même si tu ne l’as pas encore regardée.",color=Color.LightGray,style=MaterialTheme.typography.bodySmall)
        OutlinedTextField(value=youtubeSearchQuery,onValueChange={youtubeSearchQuery=it},modifier=Modifier.fillMaxWidth(),singleLine=true,placeholder={Text("Titre, sujet ou nom de chaîne…")},label={Text("Recherche YouTube sans lien")})
        Button(onClick={youtubePickLauncher.launch(Intent(context,LeafSearchActivity::class.java).putExtra("pick_video",true).putExtra("search_query",youtubeSearchQuery))},enabled=youtubeSearchQuery.isNotBlank(),modifier=Modifier.fillMaxWidth()) { Text("Rechercher sur YouTube") }
        OutlinedTextField(value=manualVideoUrl,onValueChange={manualVideoUrl=it;manualVideoMessage=""},modifier=Modifier.fillMaxWidth(),singleLine=true,placeholder={Text("https://www.youtube.com/watch?v=…")},label={Text("Lien de la vidéo")})
        OutlinedTextField(value=manualVideoTitle,onValueChange={manualVideoTitle=it},modifier=Modifier.fillMaxWidth(),singleLine=true,placeholder={Text("Facultatif si le titre est détecté automatiquement")},label={Text("Titre personnalisé")})
        Button(onClick={
            val id=extractYouTubeVideoId(manualVideoUrl.trim())
            if(id==null) manualVideoMessage="Lien YouTube invalide. Colle un lien de vidéo, pas celui d’une chaîne." else {
                val next=historyVideoIds+id
                val times=JSONObject(historyTimestamps.toString()).put(id,System.currentTimeMillis())
                historyVideoIds=next
                historyTimestamps=times
                val editor=videoPrefs.edit().putStringSet("video_history",next).putString("video_history_timestamps",times.toString())
                if(manualVideoTitle.isNotBlank()) editor.putString("video_title_$id",manualVideoTitle.trim())
                editor.apply()
                manualVideoUrl=""
                manualVideoTitle=""
                manualVideoMessage="Vidéo ajoutée. Tu peux maintenant la lire, la classer ou ouvrir ses détails."
            }
        },enabled=manualVideoUrl.isNotBlank(),modifier=Modifier.fillMaxWidth()) { Text("＋ Ajouter à ma bibliothèque") }
        if(manualVideoMessage.isNotBlank()) Text(manualVideoMessage,color=if(manualVideoMessage.contains("invalide")) Color(0xFFFF8A80) else Green,style=MaterialTheme.typography.labelSmall)
        Row(Modifier.fillMaxWidth(), horizontalArrangement=Arrangement.spacedBy(6.dp)) {
            Button(onClick={createPlaylistDialog=true}, modifier=Modifier.weight(1f)) { Text("+ Playlist") }
            OutlinedButton(onClick={managePlaylistsDialog=true}) { Text("Gérer ("+playlistNames.size+")") }
            OutlinedButton(onClick={manageFoldersDialog=true}) { Text("Catégories") }
            OutlinedButton(onClick={queueDialog=true}) { Text("File · ${videoQueueOrder.size}") }
        }
        OutlinedButton(onClick={
            importPlaylistDialog=true
            importPlaylistName=""
            importPlaylistText=""
            importPlaylistResult=""
            importTargetChannelId=channels.firstOrNull()?.id.orEmpty()
        },modifier=Modifier.fillMaxWidth(),enabled=channels.isNotEmpty()) { Text("Importer une liste de vidéos dans une playlist") }
        Row(Modifier.fillMaxWidth(), horizontalArrangement=Arrangement.spacedBy(6.dp)) {
            OutlinedButton(onClick={showAdvancedFilters=!showAdvancedFilters},modifier=Modifier.weight(1f)){Text(if(showAdvancedFilters) "Masquer les filtres" else "Filtres avancés")}
            Box {
                OutlinedButton(onClick={sortMenuExpanded=true}) { Text("Trier : $sortMode") }
                DropdownMenu(expanded=sortMenuExpanded,onDismissRequest={sortMenuExpanded=false}) {
                    listOf("Chaîne A–Z","Chaîne Z–A","Catégorie","Lien A–Z","Historique récent").forEach{mode->DropdownMenuItem(text={Text(mode)},onClick={sortMode=mode;sortMenuExpanded=false})}
                }
            }
        }
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp)) {
            OutlinedButton(onClick={
                favoriteVideoIds=videoPrefs.getStringSet("video_favorites",emptySet())?.toSet() ?: emptySet()
                historyVideoIds=videoPrefs.getStringSet("video_history",emptySet())?.toSet() ?: emptySet()
                videoQueueOrder=LeafQueueStore.read(videoPrefs)
                historyTimestamps=runCatching { JSONObject(videoPrefs.getString("video_history_timestamps", "{}") ?: "{}") }.getOrDefault(JSONObject())
                watchStatuses=runCatching { JSONObject(videoPrefs.getString("video_watch_statuses", "{}") ?: "{}") }.getOrDefault(JSONObject())
            },modifier=Modifier.weight(1f)) { Text("Actualiser") }
            OutlinedButton(onClick={playlistFilter="Toutes";folderFilter="Toutes";quickFilter="Toutes";watchFilter="Tous les statuts";query="";sortMode="Chaîne A–Z"},modifier=Modifier.weight(1f)) { Text("Réinitialiser") }
        }
        OutlinedTextField(value=query,onValueChange={query=it},modifier=Modifier.fillMaxWidth(),singleLine=true,placeholder={Text("Rechercher une vidéo ou une chaîne")},leadingIcon={Icon(Icons.Default.Search,null)})
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)) {
            listOf("Toutes","Favoris","Historique","File","À reprendre","À voir").forEach { mode ->
                FilterChip(selected=quickFilter==mode,onClick={quickFilter=mode},label={Text(when(mode){"Favoris"->"★ Favoris (${favoriteVideoIds.size})";"Historique"->"Récemment ouvertes (${historyVideoIds.size})";"File"->"File (${videoQueueIds.size})";"À reprendre"->"À reprendre (${allVideos.count{watchStatuses.optString(extractYouTubeVideoId(it.url) ?: it.url,"À regarder")=="En cours"}})";"À voir"->"À voir (${allVideos.count{watchStatuses.optString(extractYouTubeVideoId(it.url) ?: it.url,"À regarder")=="À regarder"}})";else->"Toutes (${allVideos.size})"})})
            }
        }
        Text("Catégories de vidéos",color=Green,fontWeight=FontWeight.SemiBold)
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)) {
            FilterChip(selected=folderFilter=="Toutes",onClick={folderFilter="Toutes"},label={Text("Toutes (${allVideos.size})")})
            folders.forEach { folder -> FilterChip(selected=folderFilter==folder,onClick={folderFilter=folder},label={Text("$folder (${allVideos.count{it.folder==folder}})")}) }
        }
        if(showAdvancedFilters) {
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)) {
            listOf("Tous les statuts","À regarder","En cours","Terminé").forEach { status ->
                FilterChip(selected=watchFilter==status,onClick={watchFilter=status},label={Text(status)})
            }
        }
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)) {
            FilterChip(selected=playlistFilter=="Toutes",onClick={playlistFilter="Toutes"},label={Text("Toutes les playlists")})
            playlistNames.forEach { name -> FilterChip(selected=playlistFilter==name,onClick={playlistFilter=name},label={Text("$name (${playlistUrls(name).size})")}) }
        }
        }
        Text("${shown.size} résultat(s)",color=Green)
        LazyColumn(
            modifier=Modifier.weight(1f).fillMaxWidth(),
            verticalArrangement=Arrangement.spacedBy(8.dp)
        ) {
            if (shown.isEmpty()) {
                item {
                    Card(Modifier.fillMaxWidth(),colors=CardDefaults.cardColors(containerColor=Panel)) {
                        Column(Modifier.fillMaxWidth().padding(18.dp),horizontalAlignment=androidx.compose.ui.Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(8.dp)) {
                            Text(if(allVideos.isEmpty()) "Ta bibliothèque est vide" else "Aucun résultat",fontWeight=FontWeight.Bold,color=Color.White)
                            Text(if(allVideos.isEmpty()) "Colle un lien YouTube dans « Lien de la vidéo » ci-dessus puis touche « Ajouter à ma bibliothèque ». Tu peux aussi ouvrir une vidéo dans LeafPlayer : elle sera ajoutée à l’historique." else "Modifie la recherche ou réinitialise les filtres.",color=Color.LightGray)
                            if(allVideos.isNotEmpty()) OutlinedButton(onClick={playlistFilter="Toutes";folderFilter="Toutes";quickFilter="Toutes";watchFilter="Tous les statuts";query=""}) { Text("Effacer les filtres") }
                        }
                    }
                }
            }
            items(shown,key={it.channelId+"|"+it.url}) { video ->
                val quickTool = launchTool
                val videoId=extractYouTubeVideoId(video.url)
                val videoKey=videoId ?: video.url
                var videoTitle by remember(videoKey) { mutableStateOf(videoPrefs.getString("video_title_$videoKey","").orEmpty()) }
                LaunchedEffect(videoKey) {
                    if(videoTitle.isBlank() && videoId!=null) {
                        val resolved=resolveYouTubeVideoTitle(video.url)
                        if(!resolved.isNullOrBlank()) {
                            videoTitle=resolved
                            videoPrefs.edit().putString("video_title_$videoKey",resolved).apply()
                        }
                    }
                }
                var statusMenuExpanded by remember(video.channelId,video.url) { mutableStateOf(false) }
                var moreActionsExpanded by remember(video.channelId,video.url) { mutableStateOf(false) }
                Card(Modifier.fillMaxWidth(),colors=CardDefaults.cardColors(containerColor=Panel)) {
                    Column(Modifier.padding(10.dp)) {
                        Row(verticalAlignment=androidx.compose.ui.Alignment.CenterVertically) {
                            if(videoId!=null) AsyncImage(model="https://img.youtube.com/vi/$videoId/hqdefault.jpg",contentDescription="Miniature vidéo",modifier=Modifier.width(104.dp).height(60.dp))
                            Column(Modifier.weight(1f).padding(start=8.dp)) {
                                Text(videoTitle.ifBlank { videoId?.let { "Vidéo YouTube · $it" } ?: video.url },fontWeight=FontWeight.Bold,color=Color.White,maxLines=2)
                                Text(video.channelName,color=Green,style=MaterialTheme.typography.bodySmall)
                                Text(video.folder,color=Color.LightGray,style=MaterialTheme.typography.labelSmall)
                                if(quickTool!=null) TextButton(onClick={playTool(context,video.url,quickTool)}) { Text("Ouvrir "+quickTool.removePrefix("Leaf")) }
                            }
                            Column(horizontalAlignment=androidx.compose.ui.Alignment.End) {
                                Button(onClick={play(video.url)}) { Text("Lire") }
                                TextButton(onClick={ runCatching { context.startActivity(Intent(Intent.ACTION_VIEW,Uri.parse(video.url))) }.onFailure { android.widget.Toast.makeText(context,"Impossible d'ouvrir YouTube.",android.widget.Toast.LENGTH_SHORT).show() } }) { Text("YouTube ↗") }
                            }
                        }
                        Row(verticalAlignment=androidx.compose.ui.Alignment.CenterVertically) {
                            TextButton(onClick={statusMenuExpanded=true}) { Text("Statut : ${watchStatuses.optString(videoKey, "À regarder")}") }
                            DropdownMenu(expanded=statusMenuExpanded,onDismissRequest={statusMenuExpanded=false}) {
                                listOf("À regarder","En cours","Terminé").forEach { status ->
                                    DropdownMenuItem(text={Text(status)},onClick={
                                        val updated=JSONObject(watchStatuses.toString()).put(videoKey,status)
                                        watchStatuses=updated
                                        videoPrefs.edit().putString("video_watch_statuses",updated.toString()).apply()
                                        statusMenuExpanded=false
                                    })
                                }
                            }
                        }
                        Row(verticalAlignment=androidx.compose.ui.Alignment.CenterVertically) {
                            Spacer(Modifier.weight(1f))
                            Box {
                                TextButton(onClick={moreActionsExpanded=true}) { Text("Plus ⋮") }
                                DropdownMenu(expanded=moreActionsExpanded,onDismissRequest={moreActionsExpanded=false}) {
                                    DropdownMenuItem(text={Text(if(videoKey in favoriteVideoIds) "Retirer des favoris" else "Ajouter aux favoris")},onClick={
                                        val next=favoriteVideoIds.toMutableSet()
                                        if(videoKey in next) next.remove(videoKey) else next.add(videoKey)
                                        favoriteVideoIds=next
                                        videoPrefs.edit().putStringSet("video_favorites",next).apply()
                                        moreActionsExpanded=false
                                    })
                                    DropdownMenuItem(text={Text(if(videoKey in historyVideoIds) "Déjà dans l’historique" else "Marquer comme ouverte")},onClick={
                                        val next=historyVideoIds+videoKey
                                        historyVideoIds=next
                                        val times=JSONObject(historyTimestamps.toString()).put(videoKey,System.currentTimeMillis())
                                        historyTimestamps=times
                                        videoPrefs.edit().putStringSet("video_history",next).putString("video_history_timestamps",times.toString()).apply()
                                        moreActionsExpanded=false
                                    })
                                    DropdownMenuItem(text={Text("Classer dans une catégorie")},onClick={selectedCategoryVideo=video;moreActionsExpanded=false})
                                    DropdownMenuItem(text={Text(if(videoKey in videoQueueIds) "Retirer de la file" else "Ajouter à la file")},onClick={
                                        videoQueueOrder=if(videoKey in videoQueueIds) LeafQueueStore.remove(videoPrefs,videoKey) else LeafQueueStore.add(videoPrefs,videoKey)
                                        moreActionsExpanded=false
                                    })
                                    DropdownMenuItem(text={Text("Gérer les playlists")},onClick={playlistDialogVideo=video;moreActionsExpanded=false})
                                    DropdownMenuItem(text={Text("Notes")},onClick={playTool(context,video.url,"LeafNotes");moreActionsExpanded=false})
                                    DropdownMenuItem(text={Text("Chapitres")},onClick={playTool(context,video.url,"LeafChapters");moreActionsExpanded=false})
                                    DropdownMenuItem(text={Text("Liens")},onClick={playTool(context,video.url,"LeafLinks");moreActionsExpanded=false})
                                    DropdownMenuItem(text={Text("Transcription")},onClick={playTool(context,video.url,"LeafTranscript");moreActionsExpanded=false})
                                    DropdownMenuItem(text={Text("Traduction")},onClick={playTool(context,video.url,"LeafTranslate");moreActionsExpanded=false})
                                    DropdownMenuItem(text={Text("Résumé")},onClick={playTool(context,video.url,"LeafSummary");moreActionsExpanded=false})
                                    DropdownMenuItem(text={Text("Sous-titres")},onClick={playTool(context,video.url,"LeafSubtitles");moreActionsExpanded=false})
                                    DropdownMenuItem(text={Text("Vocabulaire")},onClick={playTool(context,video.url,"LeafVocabulary");moreActionsExpanded=false})
                                    DropdownMenuItem(text={Text("Retirer de la bibliothèque")},onClick={removeVideoTarget=video;moreActionsExpanded=false})
                                }
                            }
                        }
                        val toolVideoKey = videoId ?: video.url
                        val hasNotes = !videoPrefs.getString("notes_$toolVideoKey", "").isNullOrBlank()
                        val hasChapters = !videoPrefs.getString("chapters_$toolVideoKey", "").isNullOrBlank()
                        val hasLinks = !videoPrefs.getString("links_$toolVideoKey", "").isNullOrBlank()
                        Row(Modifier.fillMaxWidth(), horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                            if(hasNotes) Text("Notes ✓",color=Green,style=MaterialTheme.typography.labelSmall)
                            if(hasChapters) Text("Chapitres ✓",color=Green,style=MaterialTheme.typography.labelSmall)
                            if(hasLinks) Text("Liens ✓",color=Green,style=MaterialTheme.typography.labelSmall)
                            val hasTranscript=!videoPrefs.getString("transcript_$toolVideoKey","").isNullOrBlank()
                            val hasSummary=!videoPrefs.getString("summary_$toolVideoKey","").isNullOrBlank()
                            if(hasTranscript) Text("Transcription ✓",color=Green,style=MaterialTheme.typography.labelSmall)
                            if(hasSummary) Text("Résumé ✓",color=Green,style=MaterialTheme.typography.labelSmall)
                            if(!videoPrefs.getString("translation_$toolVideoKey","").isNullOrBlank()) Text("Traduction ✓",color=Green,style=MaterialTheme.typography.labelSmall)
                            if(!videoPrefs.getString("subtitles_$toolVideoKey","").isNullOrBlank()) Text("Sous-titres ✓",color=Green,style=MaterialTheme.typography.labelSmall)
                            if(!videoPrefs.getString("vocabulary_$toolVideoKey","").isNullOrBlank()) Text("Vocabulaire ✓",color=Green,style=MaterialTheme.typography.labelSmall)
                        }
                        Row(Modifier.fillMaxWidth(),verticalAlignment=androidx.compose.ui.Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(4.dp)) {
                            OutlinedButton(onClick={selectedCategoryVideo=video},modifier=Modifier.weight(1f)) { Text("Classer") }
                            OutlinedButton(onClick={selectedVideoDetails=video},modifier=Modifier.weight(1f)) { Text("Détails") }
                            if(video.channelId.isNotBlank()) TextButton(onClick={openChannel(video.channelId)}) { Text("Chaîne") }
                        }
                        Text("Origine : ${video.channelCategory}",color=Color.LightGray,style=MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }
    if(queueDialog) AlertDialog(
        onDismissRequest={queueDialog=false},
        title={Text("LeafQueue · ordre de lecture")},
        text={Column(Modifier.heightIn(max=480.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(6.dp)) {
            Text("Les vidéos seront lues dans cet ordre. Tu peux déplacer chaque élément sans perdre ta file.")
            val queuedVideos=videoQueueOrder.mapNotNull { id -> allVideos.firstOrNull { (extractYouTubeVideoId(it.url) ?: it.url)==id }?.let { id to it } }
            if(queuedVideos.isEmpty()) Text("Ta file est vide. Ajoute des vidéos depuis le menu « Plus » de chaque carte.")
            queuedVideos.forEachIndexed { index, pair ->
                val (id,video)=pair
                Card(colors=CardDefaults.cardColors(containerColor=Panel)) {
                    Row(Modifier.fillMaxWidth().padding(8.dp),verticalAlignment=androidx.compose.ui.Alignment.CenterVertically) {
                        Text("${index+1}.",color=Green,fontWeight=FontWeight.Bold)
                        Column(Modifier.weight(1f).padding(horizontal=8.dp)) {
                            Text(videoPrefs.getString("video_title_$id","").orEmpty().ifBlank { video.channelName },maxLines=2,fontWeight=FontWeight.SemiBold)
                            Text(video.channelName,color=Color.LightGray,style=MaterialTheme.typography.labelSmall)
                        }
                        TextButton(enabled=index>0,onClick={videoQueueOrder=LeafQueueStore.move(videoPrefs,id,-1)}) { Text("↑") }
                        TextButton(enabled=index<queuedVideos.lastIndex,onClick={videoQueueOrder=LeafQueueStore.move(videoPrefs,id,1)}) { Text("↓") }
                        TextButton(onClick={videoQueueOrder=LeafQueueStore.remove(videoPrefs,id)}) { Text("×") }
                        TextButton(onClick={queueDialog=false;play(video.url)}) { Text("Lire") }
                    }
                }
            }
        }},
        confirmButton={TextButton(onClick={queueDialog=false}){Text("Fermer")}},
        dismissButton={TextButton(onClick={videoQueueOrder=emptyList();LeafQueueStore.clear(videoPrefs)}){Text("Vider la file")}}
    )
    selectedCategoryVideo?.let { target ->
        AlertDialog(
            onDismissRequest={selectedCategoryVideo=null},
            title={Text("Classer la vidéo")},
            text={Column(Modifier.heightIn(max=360.dp).verticalScroll(rememberScrollState())) {
                Text("Choisis une catégorie pour ${target.channelName}.")
                folders.forEach { folder ->
                    TextButton(onClick={
                        val channel=channels.firstOrNull{it.id==target.channelId}
                        if(channel!=null) {
                            val map=runCatching{JSONObject(channel.videoFolders)}.getOrDefault(JSONObject())
                            map.put(target.url,folder)
                            saveChannels(channels.map{if(it.id==target.channelId)it.copy(videoFolders=map.toString())else it})
                        } else {
                            val id=extractYouTubeVideoId(target.url) ?: target.url
                            val map=runCatching{JSONObject(videoPrefs.getString("video_library_folders","{}") ?: "{}")}.getOrDefault(JSONObject())
                            map.put(id,folder)
                            videoPrefs.edit().putString("video_library_folders",map.toString()).apply()
                        }
                        selectedCategoryVideo=null
                    },modifier=Modifier.fillMaxWidth()) { Text(folder) }
                }
            }},
            confirmButton={TextButton(onClick={selectedCategoryVideo=null}){Text("Fermer")}}
        )
    }
    selectedVideoDetails?.let { detailVideo ->
        val detailKey=extractYouTubeVideoId(detailVideo.url) ?: detailVideo.url
        AlertDialog(onDismissRequest={selectedVideoDetails=null},
            title={Text("Fiche vidéo")},
            text={Column(Modifier.heightIn(max=460.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(7.dp)) {
                Text(detailVideo.channelName,fontWeight=FontWeight.Bold,color=Green)
                Text("Catégorie : ${detailVideo.channelCategory}")
                Text("Classement : ${detailVideo.folder}")
                Text("Statut : ${watchStatuses.optString(detailKey,"À regarder")}")
                Text(if(detailKey in favoriteVideoIds) "★ Dans les favoris" else "☆ Pas dans les favoris")
                Text(if(detailKey in historyVideoIds) "Déjà ouverte" else "Pas encore ouverte")
                val lastOpened=historyTimestamps.optLong(detailKey,0L)
                Text(if(lastOpened>0L) "Dernière ouverture : ${java.text.DateFormat.getDateTimeInstance().format(java.util.Date(lastOpened))}" else "Aucune date d'ouverture enregistrée",color=Color.LightGray)
                Text("Lien : ${detailVideo.url}",style=MaterialTheme.typography.bodySmall)
                val notes=videoPrefs.getString("notes_$detailKey","").orEmpty()
                val chapters=videoPrefs.getString("chapters_$detailKey","").orEmpty()
                val links=videoPrefs.getString("links_$detailKey","").orEmpty()
                val transcript=videoPrefs.getString("transcript_$detailKey","").orEmpty()
                val translation=videoPrefs.getString("translation_$detailKey","").orEmpty()
                val summary=videoPrefs.getString("summary_$detailKey","").orEmpty()
                val subtitles=videoPrefs.getString("subtitles_$detailKey","").orEmpty()
                val vocabulary=videoPrefs.getString("vocabulary_$detailKey","").orEmpty()
                Text("Notes : ${if(notes.isBlank()) "Aucune" else notes}",style=MaterialTheme.typography.bodySmall)
                Text("Chapitres : ${if(chapters.isBlank()) "Aucun" else chapters}",style=MaterialTheme.typography.bodySmall)
                Text("Liens : ${if(links.isBlank()) "Aucun" else links}",style=MaterialTheme.typography.bodySmall)
                Text("Transcription : ${if(transcript.isBlank()) "Aucune" else transcript}",style=MaterialTheme.typography.bodySmall)
                val transcriptFormat=videoPrefs.getString("transcript_format_$detailKey","txt").orEmpty()
                Text(if(transcript.isBlank()) "Aucune transcription enregistrée" else "Transcription disponible · " + transcriptFormat.uppercase(),color=if(transcript.isBlank()) Color.LightGray else Green,style=MaterialTheme.typography.labelMedium)
                if(transcript.isNotBlank()) TextButton(onClick={
                    selectedVideoDetails=null
                    context.startActivity(Intent(context,LeafTranscribeActivity::class.java).putExtra("video_url",detailVideo.url))
                },modifier=Modifier.fillMaxWidth()) { Text("Ouvrir la transcription dans LeafTranscribe") }
                Text("Traduction : ${if(translation.isBlank()) "Aucune" else translation}",style=MaterialTheme.typography.bodySmall)
                Text("Résumé : ${if(summary.isBlank()) "Aucun" else summary}",style=MaterialTheme.typography.bodySmall)
                Text("Sous-titres : ${if(subtitles.isBlank()) "Aucun" else subtitles}",style=MaterialTheme.typography.bodySmall)
                Text("Vocabulaire : ${if(vocabulary.isBlank()) "Aucun" else vocabulary}",style=MaterialTheme.typography.bodySmall)
            }},
            confirmButton={TextButton(onClick={selectedVideoDetails=null;play(detailVideo.url)}){Text("Lire")}},
            dismissButton={TextButton(onClick={selectedVideoDetails=null}){Text("Fermer")}})
    }
    if (createPlaylistDialog) AlertDialog(onDismissRequest={createPlaylistDialog=false}, title={Text("Créer une playlist commune")}, text={OutlinedTextField(value=newPlaylistName,onValueChange={newPlaylistName=it},label={Text("Nom de la playlist")},singleLine=true)}, confirmButton={TextButton(onClick={
        val name=newPlaylistName.trim()
        if(name.isNotBlank() && !globalPlaylists.has(name)) {
            val updated=JSONObject(globalPlaylists.toString()).put(name,JSONArray())
            savePlaylists(updated); playlistFilter=name
        }
        newPlaylistName=""; createPlaylistDialog=false
    }) { Text("Créer") }}, dismissButton={TextButton(onClick={createPlaylistDialog=false}) { Text("Annuler") }})
    if (importPlaylistDialog) AlertDialog(
        onDismissRequest={importPlaylistDialog=false},
        title={Text("Importer une liste de vidéos")},
        text={Column(Modifier.heightIn(max=480.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)) {
            Text("Colle les liens YouTube copiés depuis une playlist ou une liste personnelle. Un lien par ligne. Cette fonction importe les liens fournis ; elle ne récupère pas automatiquement le contenu privé ou distant d'une playlist YouTube.")
            OutlinedTextField(value=importPlaylistName,onValueChange={importPlaylistName=it},modifier=Modifier.fillMaxWidth(),singleLine=true,label={Text("Nom de la playlist")})
            var targetMenuExpanded by remember { mutableStateOf(false) }
            Box {
                OutlinedButton(onClick={targetMenuExpanded=true},modifier=Modifier.fillMaxWidth()) {
                    Text("Chaîne de destination : "+(channels.firstOrNull{it.id==importTargetChannelId}?.name ?: "Choisir"))
                }
                DropdownMenu(expanded=targetMenuExpanded,onDismissRequest={targetMenuExpanded=false}) {
                    channels.forEach { channel ->
                        DropdownMenuItem(text={Text(channel.name)},onClick={importTargetChannelId=channel.id;targetMenuExpanded=false})
                    }
                }
            }
            OutlinedTextField(value=importPlaylistText,onValueChange={importPlaylistText=it},modifier=Modifier.fillMaxWidth(),minLines=6,maxLines=12,label={Text("Liens YouTube (un par ligne)")})
            if(importPlaylistResult.isNotBlank()) Text(importPlaylistResult,color=Green)
        }},
        confirmButton={TextButton(onClick={
            val name=importPlaylistName.trim()
            val target=channels.firstOrNull{it.id==importTargetChannelId}
            if(name.isBlank()) importPlaylistResult="Donne un nom à cette playlist."
            else if(target==null) importPlaylistResult="Choisis une chaîne de destination."
            else if(globalPlaylists.has(name)) importPlaylistResult="Une playlist porte déjà ce nom."
            else {
                val known=allVideos.mapNotNull{video->extractYouTubeVideoId(video.url)?.let{id->id to video.url}}.toMap()
                val targetExistingIds=target.videos.lines().mapNotNull{extractYouTubeVideoId(it.trim())}.toSet()
                val seen=mutableSetOf<String>()
                val urls=mutableListOf<String>()
                var invalid=0
                var duplicates=0
                importPlaylistText.lines().map{it.trim()}.filter{it.isNotBlank()}.forEach { raw ->
                    val id=extractYouTubeVideoId(raw)
                    if(id==null) invalid++
                    else if(!seen.add(id)) duplicates++
                    else urls.add(known[id] ?: "https://www.youtube.com/watch?v=$id")
                }
                if(urls.isEmpty()) importPlaylistResult="Aucun lien YouTube valide. Vérifie les liens collés."
                else {
                    // Keep channel-specific copies: a video may belong to more than one channel.
                    val newUrls=urls.filter{url->(extractYouTubeVideoId(url) ?: url) !in targetExistingIds}
                    val existingLines=target.videos.lines().map{it.trim()}.filter{it.isNotBlank()}
                    val updatedChannels=channels.map{channel->
                        if(channel.id==target.id) channel.copy(videos=(existingLines+newUrls).distinct().joinToString("\n")) else channel
                    }
                    saveChannels(updatedChannels)
                    val updatedPlaylists=JSONObject(globalPlaylists.toString()).put(name,JSONArray(urls))
                    savePlaylists(updatedPlaylists)
                    playlistFilter=name
                    importPlaylistResult="Playlist créée · ${urls.size} vidéo(s) · ${newUrls.size} ajoutée(s) à cette chaîne · $duplicates doublon(s) ignoré(s) · $invalid lien(s) invalide(s)."
                    importPlaylistText=""
                }
            }
        }) { Text("Importer") }},
        dismissButton={TextButton(onClick={importPlaylistDialog=false}) { Text("Fermer") }}
    )
    if (managePlaylistsDialog) AlertDialog(
        onDismissRequest={managePlaylistsDialog=false},
        title={Text("Gérer les playlists")},
        text={Column(Modifier.heightIn(max=420.dp).verticalScroll(rememberScrollState())) {
            if(playlistNames.isEmpty()) Text("Aucune playlist créée.")
            playlistNames.forEach { name ->
                Row(verticalAlignment=androidx.compose.ui.Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(name,fontWeight=FontWeight.SemiBold)
                        Text("${playlistUrls(name).size} vidéo(s)",color=Color.LightGray,style=MaterialTheme.typography.labelSmall)
                    }
                    TextButton(onClick={
                        exportPlaylistText=playlistUrls(name).joinToString("\n")
                        exportPlaylistLauncher.launch(name.replace(Regex("[^A-Za-z0-9._-]"),"_")+".txt")
                    }) { Text("Exporter") }
                    TextButton(onClick={renamedPlaylistText=name;renamePlaylistName=name;managePlaylistsDialog=false}) { Text("Renommer") }
                    TextButton(onClick={deletePlaylistName=name;managePlaylistsDialog=false}) { Text("Supprimer",color=MaterialTheme.colorScheme.error) }
                }
            }
        }},
        confirmButton={TextButton(onClick={managePlaylistsDialog=false}) { Text("Fermer") }}
    )
    renamePlaylistName?.let { oldName ->
        AlertDialog(
            onDismissRequest={renamePlaylistName=null},
            title={Text("Renommer la playlist")},
            text={OutlinedTextField(value=renamedPlaylistText,onValueChange={renamedPlaylistText=it},singleLine=true,label={Text("Nouveau nom")})},
            confirmButton={TextButton(onClick={
                val newName=renamedPlaylistText.trim()
                if(newName.isNotBlank() && (newName==oldName || !globalPlaylists.has(newName))) {
                    val updated=JSONObject()
                    globalPlaylists.keys().forEach { key -> updated.put(if(key==oldName)newName else key,globalPlaylists.optJSONArray(key) ?: JSONArray()) }
                    savePlaylists(updated)
                    if(playlistFilter==oldName) playlistFilter=newName
                }
                renamePlaylistName=null
            }) { Text("Enregistrer") }},
            dismissButton={TextButton(onClick={renamePlaylistName=null}) { Text("Annuler") }}
        )
    }
    deletePlaylistName?.let { name ->
        AlertDialog(
            onDismissRequest={deletePlaylistName=null},
            title={Text("Supprimer « $name » ?")},
            text={Text("Seule la playlist sera supprimée. Les vidéos resteront dans leurs chaînes et dans la bibliothèque.")},
            confirmButton={TextButton(onClick={
                val updated=JSONObject()
                globalPlaylists.keys().asSequence().filterNot{it==name}.forEach{key->updated.put(key,globalPlaylists.optJSONArray(key)?:JSONArray())}
                savePlaylists(updated)
                if(playlistFilter==name) playlistFilter="Toutes"
                deletePlaylistName=null
            }) { Text("Supprimer") }},
            dismissButton={TextButton(onClick={deletePlaylistName=null}) { Text("Annuler") }}
        )
    }

    if (manageFoldersDialog) AlertDialog(
        onDismissRequest={manageFoldersDialog=false},
        title={Text("Catégories de vidéos")},
        text={Column(Modifier.heightIn(max=440.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)) {
            Text("Crée tes propres catégories, puis classe chaque vidéo dedans. Les catégories sont communes à toutes les chaînes.")
            folders.forEach { folder ->
                Row(verticalAlignment=androidx.compose.ui.Alignment.CenterVertically) {
                    Text(folder,modifier=Modifier.weight(1f),fontWeight=FontWeight.SemiBold)
                    TextButton(onClick={renameFolderFrom=folder;renameFolderText=folder;manageFoldersDialog=false}) { Text("Renommer") }
                    if(folder!="À classer") TextButton(onClick={deleteFolderName=folder;manageFoldersDialog=false}) { Text("Supprimer",color=MaterialTheme.colorScheme.error) }
                }
            }
            Text("Catégories imbriquées sans limite : saisis le chemin avec /, par exemple Jeux/RPG/Guides.",color=Color.LightGray,style=MaterialTheme.typography.bodySmall)
            OutlinedTextField(value=newFolderName,onValueChange={newFolderName=it},singleLine=true,label={Text("Chemin de catégorie (ex. Jeux/RPG/Guides)")},modifier=Modifier.fillMaxWidth())
            Button(onClick={
                val name=newFolderName.trim().trim('/')
                if(name.isNotBlank() && name !in folders && name.split("/").all{it.isNotBlank()}) {
                    val parts=name.split("/")
                    val paths=parts.indices.map { parts.take(it+1).joinToString("/") }
                    folders=(folders+paths).distinct()
                    videoPrefs.edit().putString("video_categories",JSONArray(folders).toString()).apply()
                    newFolderName=""
                }
            },enabled=newFolderName.trim().isNotBlank() && newFolderName.trim().trim('/') !in folders,modifier=Modifier.fillMaxWidth()) { Text("Créer la catégorie / sous-catégories") }
        }},
        confirmButton={TextButton(onClick={manageFoldersDialog=false}) { Text("Terminé") }}
    )
    renameFolderFrom?.let { oldName ->
        AlertDialog(onDismissRequest={renameFolderFrom=null},
            title={Text("Renommer la catégorie")},
            text={OutlinedTextField(value=renameFolderText,onValueChange={renameFolderText=it},singleLine=true,label={Text("Nouveau nom")})},
            confirmButton={TextButton(onClick={
                val newName=renameFolderText.trim()
                if(newName.isNotBlank() && newName!="À classer" && (newName==oldName || newName !in folders)) {
                    val updatedChannels=channels.map { channel ->
                        val map=runCatching { JSONObject(channel.videoFolders) }.getOrDefault(JSONObject())
                        map.keys().asSequence().toList().forEach { key -> if(map.optString(key)==oldName) map.put(key,newName) }
                        channel.copy(videoFolders=map.toString())
                    }
                    saveChannels(updatedChannels)
                    folders=folders.map { if(it==oldName) newName else it }
                    videoPrefs.edit().putString("video_categories",JSONArray(folders).toString()).apply()
                    if(folderFilter==oldName) folderFilter=newName
                }
                renameFolderFrom=null
            }) { Text("Enregistrer") }},
            dismissButton={TextButton(onClick={renameFolderFrom=null}) { Text("Annuler") }}
        )
    }
    deleteFolderName?.let { name ->
        AlertDialog(onDismissRequest={deleteFolderName=null},
            title={Text("Supprimer « $name » ?")},
            text={Text("Les vidéos classées dans cette catégorie seront replacées dans « À classer ». Elles ne seront pas supprimées.")},
            confirmButton={TextButton(onClick={
                val updatedChannels=channels.map { channel ->
                    val map=runCatching { JSONObject(channel.videoFolders) }.getOrDefault(JSONObject())
                    map.keys().asSequence().toList().forEach { key -> if(map.optString(key)==name) map.put(key,"À classer") }
                    channel.copy(videoFolders=map.toString())
                }
                saveChannels(updatedChannels)
                folders=folders.filterNot { it==name }
                videoPrefs.edit().putString("video_categories",JSONArray(folders).toString()).apply()
                if(folderFilter==name) folderFilter="Toutes"
                deleteFolderName=null
            }) { Text("Supprimer") }},
            dismissButton={TextButton(onClick={deleteFolderName=null}) { Text("Annuler") }}
        )
    }
    removeVideoTarget?.let { target ->
        AlertDialog(onDismissRequest={removeVideoTarget=null},
            title={Text("Retirer cette vidéo ?")},
            text={Text(if(target.channelId.isBlank()) "La vidéo sera retirée de l’historique et de la bibliothèque LeafPlayer." else "La vidéo sera retirée de la bibliothèque de sa chaîne. Les autres vidéos ne seront pas touchées.")},
            confirmButton={TextButton(onClick={
                val updatedChannels=channels.map { channel ->
                    if(target.channelId.isBlank() || channel.id!=target.channelId) channel else {
                        val remaining=channel.videos.lines().map { it.trim() }.filter { it.isNotBlank() && it!=target.url }
                        val map=runCatching { JSONObject(channel.videoFolders) }.getOrDefault(JSONObject())
                        map.remove(target.url)
                        channel.copy(videos=remaining.joinToString("\n"),videoFolders=map.toString())
                    }
                }
                saveChannels(updatedChannels)
                val key=extractYouTubeVideoId(target.url) ?: target.url
                favoriteVideoIds=favoriteVideoIds-key
                historyVideoIds=historyVideoIds-key
                videoQueueOrder=LeafQueueStore.remove(videoPrefs,key)
                videoPrefs.edit().putStringSet("video_favorites",favoriteVideoIds).putStringSet("video_history",historyVideoIds).apply()
                val standalone=runCatching{JSONObject(videoPrefs.getString("video_library_folders","{}") ?: "{}")}.getOrDefault(JSONObject()).apply{remove(key)}
                videoPrefs.edit().putString("video_library_folders",standalone.toString()).apply()
                val statuses=JSONObject(watchStatuses.toString()).apply { remove(key) }
                watchStatuses=statuses
                videoPrefs.edit().putString("video_watch_statuses",statuses.toString()).apply()
                val updatedPlaylists=JSONObject(globalPlaylists.toString())
                updatedPlaylists.keys().asSequence().toList().forEach { playlist ->
                    val urls=playlistUrls(playlist).filterNot { it==target.url }
                    updatedPlaylists.put(playlist,JSONArray(urls))
                }
                savePlaylists(updatedPlaylists)
                removeVideoTarget=null
            }) { Text("Retirer") }},
            dismissButton={TextButton(onClick={removeVideoTarget=null}) { Text("Annuler") }}
        )
    }

    playlistDialogVideo?.let { video ->
        AlertDialog(onDismissRequest={playlistDialogVideo=null}, title={Text("Ajouter à une playlist")}, text={Column(Modifier.heightIn(max=360.dp).verticalScroll(rememberScrollState())) {
            if(playlistNames.isEmpty()) Text("Crée d’abord une playlist commune.")
            playlistNames.forEach { name ->
                val selectedUrl=video.url in playlistUrls(name)
                Row(verticalAlignment=androidx.compose.ui.Alignment.CenterVertically) {
                    Checkbox(checked=selectedUrl,onCheckedChange={checked->
                        val updated=JSONObject(globalPlaylists.toString())
                        val urls=playlistUrls(name).toMutableSet()
                        if(checked) urls.add(video.url) else urls.remove(video.url)
                        updated.put(name,JSONArray(urls.toList())); savePlaylists(updated)
                    })
                    Text(name)
                }
            }
        }}, confirmButton={TextButton(onClick={playlistDialogVideo=null}) { Text("Terminé") }})
    }
}

private fun normalizeYouTubeChannelUrl(raw: String): String? {
    val value = raw.trim()
    if (value.isBlank()) return null
    if (value.matches(Regex("^UC[A-Za-z0-9_-]{22}$"))) return "https://www.youtube.com/channel/$value"
    if (value.startsWith("@") && value.length > 1 && !value.contains(" ")) return "https://www.youtube.com/$value"
    return runCatching {
        val uri = Uri.parse(if (value.startsWith("http://") || value.startsWith("https://")) value else "https://$value")
        val host = uri.host.orEmpty().lowercase()
        val path = uri.path.orEmpty().trim('/')
        val validHost = host == "youtube.com" || host == "www.youtube.com" || host == "m.youtube.com"
        val validPath = path.startsWith("@") || path.startsWith("channel/UC") || path.startsWith("c/") || path.startsWith("user/")
        if (validHost && validPath) "https://www.youtube.com/$path" else null
    }.getOrNull()
}

private fun extractYouTubeVideoId(raw: String): String? {
    val value = raw.trim()
    if (value.matches(Regex("^[A-Za-z0-9_-]{11}$"))) return value
    return runCatching {
        val uri = Uri.parse(if (value.startsWith("http://") || value.startsWith("https://")) value else "https://$value")
        val host = uri.host.orEmpty().lowercase()
        val path = uri.path.orEmpty().trim('/').split('/').filter { it.isNotBlank() }
        when {
            host == "youtu.be" || host.endsWith(".youtu.be") -> path.firstOrNull()
            path.firstOrNull() in setOf("embed", "shorts", "live", "v") -> path.getOrNull(1)
            uri.getQueryParameter("v") != null -> uri.getQueryParameter("v")
            else -> null
        }?.takeIf { it.matches(Regex("^[A-Za-z0-9_-]{11}$")) }
    }.getOrNull()
}

private fun launchLeafApp(context: Context, module: String): Boolean {
    val packageName = mapOf("LeafBridge" to "org.leafvibe.leafbridge", "LeafNotes" to "com.leafvibe.leafnotes", "LeafSound" to "com.leafvibe.leafsound", "LeafTracker" to "com.leafvibe.leaftracker", "LeafActu" to "fr.leafvibe.leafactu")[module] ?: return false
    val launchIntent = context.packageManager.getLaunchIntentForPackage(packageName) ?: return false
    return runCatching { context.startActivity(launchIntent); true }.getOrDefault(false)
}

private fun playTool(context: android.content.Context, url: String, tool: String) {
    if (tool == "LeafTranscript") {
        context.startActivity(Intent(context, LeafTranscribeActivity::class.java).putExtra("video_url", url))
    } else {
        context.startActivity(Intent(context, LeafPlayerActivity::class.java)
            .putExtra("video_url", url)
            .putExtra("open_tool", tool))
    }
}
