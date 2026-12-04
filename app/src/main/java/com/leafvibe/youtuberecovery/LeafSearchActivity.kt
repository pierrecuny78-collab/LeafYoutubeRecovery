package com.leafvibe.youtuberecovery

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.view.ViewGroup
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

class LeafSearchActivity:Activity(){
 private val green=Color.rgb(32,107,77)
 private val cream=Color.rgb(220,203,177)
 private var browser:WebView?=null
 override fun onCreate(savedInstanceState:Bundle?){
  super.onCreate(savedInstanceState)
  val root=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setBackgroundColor(cream);setPadding(10,8,10,8)}
  val bar=LinearLayout(this).apply{orientation=LinearLayout.HORIZONTAL}
  bar.addView(Button(this).apply{text="←";setOnClickListener{finish()}},LinearLayout.LayoutParams(48,48))
  val query=EditText(this).apply{hint="Rechercher vidéos ou chaînes";setSingleLine(true);setText(intent.getStringExtra("search_query").orEmpty())}
  bar.addView(query,LinearLayout.LayoutParams(0,48,1f))
  bar.addView(Button(this).apply{text="Chercher";setOnClickListener{loadSearch(query.text.toString())}},LinearLayout.LayoutParams(-2,48))
  root.addView(bar)
  root.addView(TextView(this).apply{text="Résultats YouTube · ouverture des vidéos dans LeafPlayer";setTextColor(green);textSize=13f})
  val web=WebView(this).apply{
   settings.javaScriptEnabled=true;settings.domStorageEnabled=true;settings.mediaPlaybackRequiresUserGesture=true
   webViewClient=object:WebViewClient(){
    override fun shouldOverrideUrlLoading(view:WebView?,request:WebResourceRequest?):Boolean{
     val uri=request?.url?:return true
     val host=uri.host.orEmpty().lowercase()
     val path=uri.path.orEmpty()
     if(host.endsWith("youtube.com")||host=="youtu.be"){
      val id=uri.getQueryParameter("v") ?: if(host=="youtu.be")path.trim('/') else Regex("/(?:shorts|embed|live)/([^/?]+)").find(path)?.groupValues?.getOrNull(1)
      if(id!=null && id.matches(Regex("^[A-Za-z0-9_-]{11}$"))){
       val videoUrl="https://www.youtube.com/watch?v=$id"
       if(intent.getBooleanExtra("pick_video",false)){
        setResult(Activity.RESULT_OK,Intent().putExtra("selected_video_url",videoUrl).putExtra("selected_video_id",id).putExtra("selected_video_title",browser?.title.orEmpty().removeSuffix(" - YouTube")))
        finish()
       } else {
        startActivity(Intent(this@LeafSearchActivity,LeafPlayerActivity::class.java).putExtra("video_url",videoUrl))
       }
       return true
      }
      return false
     }
     return true
    }
   }
   browser=this
  }
  root.addView(web,LinearLayout.LayoutParams(-1,0,1f))
  setContentView(root)
  loadSearch(query.text.toString())
 }
 private fun loadSearch(q:String){if(q.isBlank())return;browser?.loadUrl("https://www.youtube.com/results?search_query="+Uri.encode(q))}
 override fun onBackPressed(){if(browser?.canGoBack()==true)browser?.goBack() else super.onBackPressed()}
 override fun onDestroy(){browser?.apply{stopLoading();loadUrl("about:blank");destroy()};browser=null;super.onDestroy()}
}
