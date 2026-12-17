package com.videodesk.android;

import android.app.Activity;
import android.content.*;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.view.*;
import android.webkit.*;
import android.widget.*;
import java.util.*;

public final class ListeningActivity extends Activity {
    private WebView web;
    private LinearLayout strip;
    private TextView status;
    private String initial,term,provider,link,prefKey;
    private SharedPreferences prefs;
    private final Set<String> failed=new HashSet<>();
    private int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    private Button button(String title,Runnable press){
        Button b=new Button(this);b.setText(title);b.setAllCaps(false);b.setTextSize(14);
        b.setOnClickListener(v->press.run());return b;
    }
    @Override public void onCreate(Bundle state){
        super.onCreate(state);
        prefs=getSharedPreferences("music_v2",0);
        initial=Listening.direct(getIntent().getStringExtra("link"));
        term=getIntent().getStringExtra("term");
        if(term==null||term.equals(".")||term.equals(".."))term="";
        String seed=initial.isEmpty()?term.trim().toLowerCase(Locale.ROOT):initial;
        prefKey="provider:"+UUID.nameUUIDFromBytes(seed.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        if(initial.isEmpty()&&term.trim().isEmpty()){finish();return;}
        LinearLayout root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setBackgroundColor(0xff091322);
        root.setFitsSystemWindows(true);
        LinearLayout top=new LinearLayout(this);
        top.addView(button("‹ Music",this::finish));
        top.addView(button("Open app",this::external),new LinearLayout.LayoutParams(0,-2,1));
        top.addView(button("Preference",this::pin));root.addView(top);
        HorizontalScrollView scroller=new HorizontalScrollView(this);strip=new LinearLayout(this);scroller.addView(strip);root.addView(scroller);
        status=new TextView(this);status.setTextColor(0xffffd583);status.setPadding(dp(12),dp(6),dp(12),dp(9));root.addView(status);
        web=new WebView(this);web.setBackgroundColor(Color.BLACK);
        root.addView(web,new LinearLayout.LayoutParams(-1,0,1));setContentView(root);
        WebSettings ws=web.getSettings();
        ws.setAllowFileAccess(false);ws.setAllowContentAccess(false);ws.setJavaScriptEnabled(true);ws.setDomStorageEnabled(true);
        ws.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);ws.setMediaPlaybackRequiresUserGesture(true);
        web.setWebViewClient(new WebViewClient(){
            @Override public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest r){
                if(!r.isForMainFrame())return false;
                if(provider.equals(Listening.service(r.getUrl().toString())))return false;
                status.setText("Use Open app to continue outside this player's website.");return true;
            }
            @Override public void onReceivedError(WebView v,WebResourceRequest r,WebResourceError error){
                if(r.isForMainFrame())failure(r.getUrl());
            }
            @Override public void onReceivedHttpError(WebView v,WebResourceRequest r,WebResourceResponse response){
                if(r.isForMainFrame()&&response.getStatusCode()>=400)failure(r.getUrl());
            }
        });
        choose(getIntent().getStringExtra("choice"));
    }
    private void failure(Uri url){
        if(web==null||!provider.equals(Listening.service(url.toString())))return;
        failed.add(provider);
        status.setText(provider+" could not open this page. Try Open app or another service.");
        buttons();
    }
    private void buttons(){
        strip.removeAllViews();
        for(String s:Listening.order(prefs.getString(prefKey,""),Listening.service(initial),Collections.emptySet())){
            if(term.isEmpty()&&!s.equals(Listening.service(initial)))continue;
            Button b=button(s+(failed.contains(s)?" • retry":""),()->choose(s));
            b.setTextColor(s.equals(provider)?0xffffd583:Color.WHITE);
            strip.addView(b);
        }
    }
    private void choose(String requested){
        String source=Listening.service(initial);
        List<String> order=Listening.order(prefs.getString(prefKey,""),source,Collections.emptySet());
        provider=term.isEmpty()?source:order.contains(requested)?requested:order.get(0);
        link=source.equals(provider)?initial:Listening.search(provider,Uri.encode(term));
        failed.remove(provider);buttons();
        status.setText(provider+"  ·  "+(link.equals(initial)?"Track":"Search results")+"  ·  Tap play on the provider page. Access may be limited.");
        web.stopLoading();web.loadUrl(Listening.page(link));
    }
    private void external(){
        String target=Listening.direct(web.getUrl());
        if(target.isEmpty()||!provider.equals(Listening.service(target)))target=link;
        try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(target)));}
        catch(Exception e){status.setText("No app or browser could open this link.");}
    }
    private void pin(){
        if(failed.contains(provider)){status.setText("Choose a working service to remember.");return;}
        if(provider.equals(prefs.getString(prefKey,""))){prefs.edit().remove(prefKey).apply();status.setText("Preference cleared.");}
        else{prefs.edit().putString(prefKey,provider).apply();status.setText("Remembered "+provider+" for this search or track. Tap Preference again to clear.");}
        buttons();
    }
    @Override protected void onPause(){if(web!=null)web.onPause();super.onPause();}
    @Override protected void onResume(){super.onResume();if(web!=null)web.onResume();}
    @Override protected void onDestroy(){
        WebView old=web;web=null;
        if(old!=null){((ViewGroup)old.getParent()).removeView(old);old.stopLoading();old.destroy();}
        super.onDestroy();
    }
}
