package com.videodesk.android;

import android.content.Context;
import android.media.MediaMetadataRetriever;
import android.net.Uri;
import androidx.media3.common.MediaItem;
import com.yausername.youtubedl_android.*;
import org.json.*;
import java.io.*;
import java.util.*;

final class NativeMusic {
    final String title,artist,code,job=UUID.randomUUID().toString();
    final long ms;
    volatile boolean stopped;
    NativeMusic(String t,String a,long duration,String isrc){title=t;artist=a;ms=duration;code=isrc;}
    void cancel(){
        stopped=true;
        new Thread(()->{try{YoutubeDL.getInstance().destroyProcessById(job);}catch(Exception ignored){}}).start();
    }
    static long length(Context c,String uri){
        MediaMetadataRetriever r=new MediaMetadataRetriever();
        try{
            r.setDataSource(c,Uri.parse(uri));
            if(!"yes".equals(r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO)))return 0;
            return Long.parseLong(r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION));
        }catch(Exception ignored){return 0;}finally{try{r.release();}catch(Exception ignored){}}
    }
    String local(Context c,List<MediaItem> tracks){
        for(MediaItem m:tracks){
            if(stopped)break;
            String n=String.valueOf(m.mediaMetadata.title).replaceFirst("(?i)(?:\\s*\\[[\\w-]{11}\\])?\\.[a-z0-9]{2,5}$","");
            String a=String.valueOf(m.mediaMetadata.artist);
            if((AudioRank.same(n,title)&&AudioRank.same(a,artist)||
                (a.isEmpty()||AudioRank.same(a,artist))&&(AudioRank.same(n,artist+" "+title)||AudioRank.same(n,title+" "+artist)))
                &&AudioRank.within(ms,length(c,m.mediaId)))return m.mediaId;
        }
        return null;
    }
    File file(Context c){
        String key=title+"\n"+artist+"\n"+ms+"\n"+code;
        return new File(c.getCacheDir(),"track-"+UUID.nameUUIDFromBytes(key.getBytes(java.nio.charset.StandardCharsets.UTF_8))+".audio");
    }
    String cached(Context c){
        File f=file(c);String uri=Uri.fromFile(f).toString();
        return f.isFile()&&AudioRank.within(ms,length(c,uri))?uri:null;
    }
    private String run(YoutubeDLRequest r)throws Exception{
        if(stopped)throw new InterruptedException();
        r.addOption("--socket-timeout","12");r.addOption("--retries","1");
        return YoutubeDL.getInstance().execute(r,job,(p,e,l)->kotlin.Unit.INSTANCE).getOut();
    }
    private String source(String t,String a)throws Exception{
        YoutubeDLRequest r=new YoutubeDLRequest("ytsearch20:\""+t.replace("\""," ")+"\" \"Provided to YouTube\"");
        r.addOption("--flat-playlist");r.addOption("--skip-download");r.addOption("--dump-single-json");
        JSONArray items=new JSONObject(run(r).trim()).getJSONArray("entries");
        int best=0;String id=null;
        for(int i=0;i<items.length();i++){
            JSONObject o=items.optJSONObject(i);
            if(o==null||o.optBoolean("is_live")||!o.optString("id").matches("[\\w-]{11}")||AudioRank.identity(code,o.optString("isrc"))<0)continue;
            int score=AudioRank.score(t,a,ms,o.optString("title"),o.optString("channel"),o.optInt("duration"));
            if(score>best){id=o.getString("id");best=score;}
        }
        return id;
    }
    String fetch(Context c)throws Exception{
        if(ms<=0||artist.trim().isEmpty())return null;
        MainActivity.prepareEngine(c);
        String id=source(title,artist);
        if(id==null&&!stopped){
            String alias=AudioRank.alias(title,artist,ms);
            if(alias!=null)id=source(alias,artist);
        }
        if(id==null||stopped)return null;
        File temp=new File(c.getCacheDir(),job+".audio");
        try{
            YoutubeDLRequest r=new YoutubeDLRequest("https://www.youtube.com/watch?v="+id);
            r.addOption("--no-playlist");r.addOption("--no-part");r.addOption("--max-filesize","40M");
            r.addOption("-f",c.getSharedPreferences("music_v2",0).getBoolean("small",false)?"worstaudio[ext=m4a]/worstaudio":"bestaudio[ext=m4a]/bestaudio");r.addOption("-o",temp.getAbsolutePath());
            run(r);
            if(stopped||!temp.isFile()||temp.length()>41943040||!AudioRank.within(ms,length(c,Uri.fromFile(temp).toString())))throw new IOException();
            if(!temp.renameTo(file(c)))throw new IOException();
            return Uri.fromFile(file(c)).toString();
        }finally{temp.delete();}
    }
}