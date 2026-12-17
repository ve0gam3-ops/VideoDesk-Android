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
    String reference="",resolved="";
    NativeMusic from(String source){reference=source;return this;}
    String refKey(){
        return "route:"+UUID.nameUUIDFromBytes((title+"\n"+artist+"\n"+ms+"\n"+code).getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }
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
    static List<MusicSearch.Hit> search(Context c,String term)throws Exception{
        MainActivity.prepareEngine(c);
        NativeMusic request=new NativeMusic(term,"",0,"");
        YoutubeDLRequest r=new YoutubeDLRequest("ytsearch12:"+term);
        r.addOption("--flat-playlist");r.addOption("--skip-download");r.addOption("--dump-single-json");
        JSONArray data=new JSONObject(request.run(r).trim()).getJSONArray("entries");
        List<MusicSearch.Hit> out=new ArrayList<>();
        for(int i=0;i<data.length();i++){
            JSONObject o=data.optJSONObject(i);
            if(o==null||o.optBoolean("is_live")||o.optInt("duration")<=0||!o.optString("id").matches("[A-Za-z0-9_-]{11}"))continue;
            String id=o.getString("id");
            MusicSearch.Hit h=new MusicSearch.Hit(o.getString("title"),o.optString("channel","YouTube"),"YouTube",o.optInt("duration")*1000L,"https://www.youtube.com/watch?v="+id,"");
            h.art="https://i.ytimg.com/vi/"+id+"/hqdefault.jpg";out.add(h);
        }
        return out;
    }
    static String studioQuery(String title,String artist,int round){
        String track=title.replace("\""," ").trim();
        String performer=artist.replace("\""," ").trim();
        if(round==3)return "ytsearch12:"+track+" "+performer;
        return "ytsearch20:\""+track+"\" "+(round==0&&!performer.isEmpty()?"\""+performer+"\" ":"")+"\"Provided to YouTube\"";
    }
    private List<String> sources(String t,String a,int round)throws Exception{
        YoutubeDLRequest r=new YoutubeDLRequest(studioQuery(t,a,round));
        r.addOption("--flat-playlist");r.addOption("--skip-download");r.addOption("--dump-single-json");
        JSONArray items=new JSONObject(run(r).trim()).getJSONArray("entries");
        return rank(items,t,a,ms,code);
    }
    static List<String> rank(JSONArray items,String t,String a,long ms,String code){
        Map<String,Integer> scores=new LinkedHashMap<>();
        for(int i=0;i<items.length();i++){
            JSONObject o=items.optJSONObject(i);
            if(o==null||o.optBoolean("is_live")||!o.optString("id").matches("[\\w-]{11}")||AudioRank.identity(code,o.optString("isrc"))<0)continue;
            int score=AudioRank.score(t,a,ms,o.optString("title"),o.optString("channel"),o.optInt("duration"));
            if(score>0){
                int evidence=MatchPolicy.rank(t,a,ms,o.optString("title"),o.optString("channel"),o.optInt("duration")*1000L,3);
                score=score*100000+evidence;
            }
            if(score>0)scores.merge(o.optString("id"),score,Math::max);
        }
        List<String> choices=new ArrayList<>(scores.keySet());
        choices.sort((l,r)->Integer.compare(scores.get(r),scores.get(l)));
        return choices;
    }
    String fetch(Context c)throws Exception{
        if(ms<=0||artist.trim().isEmpty())return null;
        MainActivity.prepareEngine(c);
        boolean direct=code!=null&&code.matches("yt:[A-Za-z0-9_-]{11}");
        String alias=AudioRank.alias(title,artist,ms);
        Set<String> tried=new HashSet<>();
        Exception failure=null;
        for(int round=0;round<(direct?1:4)&&!stopped;round++){
            if(round==2&&alias==null)continue;
            List<String> ids;
            try{ids=direct?Collections.singletonList(code.substring(3)):sources(round==2?alias:title,artist,round);}
            catch(Exception error){failure=error;continue;}
            for(String id:ids){
                if(stopped||tried.size()>=3)break;
                if(!tried.add(id))continue;
                try{
                    String uri=load(c,id);
                    resolved="https://www.youtube.com/watch?v="+id;
                    c.getSharedPreferences("music_v2",0).edit().putString("audio:"+uri,resolved).apply();
                    return uri;
                }catch(Exception e){failure=e;}
            }
            if(tried.size()>=3)break;
        }
        if(failure!=null)throw failure;
        return null;
    }
    private String load(Context c,String id)throws Exception{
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