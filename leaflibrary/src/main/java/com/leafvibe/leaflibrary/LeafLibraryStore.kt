package com.leafvibe.leaflibrary

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.documentfile.provider.DocumentFile
import androidx.core.content.FileProvider
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class LeafSite(val id:String,val title:String,val url:String,val favorite:Boolean=true)

class LeafLibraryStore(private val context:Context, val moduleId:String) {
    private val prefs=context.getSharedPreferences("leaflibrary_$moduleId",Context.MODE_PRIVATE)
    private val safeModule=moduleId.lowercase().replace(Regex("[^a-z0-9._-]"),"-").ifBlank{"module"}
    val treeUri:Uri? get()=prefs.getString("sd_tree_uri",null)?.let(Uri::parse)

    fun setTree(uri:Uri) {
        context.contentResolver.takePersistableUriPermission(uri,Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
        prefs.edit().putString("sd_tree_uri",uri.toString()).apply()
        sdModuleDirectory(true)
    }

    private fun sdModuleDirectory(create:Boolean):DocumentFile? {
        val tree=treeUri?.let{DocumentFile.fromTreeUri(context,it)} ?: return null
        if(!tree.canWrite())return null
        val root=tree.findFile("LeafLibrary") ?: if(create)tree.createDirectory("LeafLibrary") else null
        val module=root?.findFile(safeModule) ?: if(create)root?.createDirectory(safeModule) else null
        return module
    }

    private fun internalDirectory():File = File(context.filesDir,"LeafLibrary/$safeModule").apply{if(!exists())mkdirs()}

    private fun readText(name:String):String? {
        val sd=sdModuleDirectory(false)?.findFile(name)
        if(sd!=null) return runCatching{context.contentResolver.openInputStream(sd.uri)?.bufferedReader()?.use{it.readText()}}.getOrNull()
        return File(internalDirectory(),name).takeIf{it.exists()}?.readText()
    }

    private fun writeText(name:String,value:String) {
        val sd=sdModuleDirectory(true)
        if(sd!=null) {
            val file=sd.findFile(name) ?: sd.createFile("application/json",name)
            if(file!=null) runCatching{context.contentResolver.openOutputStream(file.uri,"wt")?.bufferedWriter()?.use{it.write(value)}}
            return
        }
        File(internalDirectory(),name).writeText(value)
    }

    fun loadSites():List<LeafSite> = runCatching {
        val array=JSONArray(readText("sites.json") ?: "[]")
        (0 until array.length()).map{index->array.getJSONObject(index).let{o->
            LeafSite(o.optString("id"),o.optString("title"),o.optString("url"),o.optBoolean("favorite",true))
        }}
    }.getOrDefault(emptyList())

    fun saveSites(sites:List<LeafSite>) {
        val array=JSONArray()
        sites.forEach{array.put(JSONObject().put("id",it.id).put("title",it.title).put("url",it.url).put("favorite",it.favorite))}
        writeText("sites.json",array.toString(2))
    }

    fun importApk(uri:Uri):String? = runCatching {
        val displayName=context.contentResolver.query(uri,null,null,null,null)?.use{cursor->
            if(cursor.moveToFirst()){val index=cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME);if(index>=0)cursor.getString(index) else null}else null
        } ?: "application.apk"
        val fileName=displayName.substringBeforeLast('.',displayName).replace(Regex("[^A-Za-z0-9._-]"),"_").take(70)+".apk"
        val directory=sdModuleDirectory(true)
        if(directory!=null){
            val target=directory.findFile(fileName) ?: directory.createFile("application/vnd.android.package-archive",fileName)
                ?: error("Impossible de créer le fichier APK sur la carte SD")
            context.contentResolver.openInputStream(uri)!!.use{input->context.contentResolver.openOutputStream(target.uri,"w")!!.use{output->input.copyTo(output)}}
        }else{
            val target=File(internalDirectory(),fileName)
            context.contentResolver.openInputStream(uri)!!.use{input->target.outputStream().use{output->input.copyTo(output)}}
        }
        fileName
    }.getOrNull()

    fun listApks():List<String> {
        val sd=sdModuleDirectory(false)
        if(sd!=null)return sd.listFiles().filter{it.isFile && it.name?.endsWith(".apk",true)==true}.mapNotNull{it.name}.sorted()
        return internalDirectory().listFiles()?.filter{it.isFile && it.extension.equals("apk",true)}?.map{it.name}?.sorted() ?: emptyList()
    }

    fun installApk(name:String) {
        val sd=sdModuleDirectory(false)?.findFile(name)
        val uri=sd?.uri ?: FileProvider.getUriForFile(context,"${context.packageName}.leaflibrary.fileprovider",File(internalDirectory(),name))
        val intent=Intent(Intent.ACTION_VIEW).setDataAndType(uri,"application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }

    fun storageDescription():String = if(treeUri!=null && runCatching{sdModuleDirectory(true)?.canWrite()==true}.getOrDefault(false))"Carte SD · LeafLibrary/$safeModule" else "Stockage interne · choisissez la carte SD pour la priorité"
}
