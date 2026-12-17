package com.videodesk.android;

import android.net.Uri;
import org.json.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

final class MusicSearch {
    static String read(InputStream input,int limit)throws IOException{
        try(InputStream in=input;ByteArrayOutputStream out=new ByteArrayOutputStream()){
            if(in==null)throw new IOException();
            byte[] bytes=new byte[8192];
            for(int n;(n=in.read(bytes))!=-1;){
                if(out.size()+n>limit||Thread.currentThread().isInterrupted())throw new IOException();
                out.write(bytes,0,n);
            }
            return out.toString("UTF-8");
        }
    }
    static String get(String address)throws IOException{
        URL url=new URL(address);
        if(!"https".equals(url.getProtocol())||!Arrays.asList("itunes.apple.com","lrclib.net","commons.wikimedia.org","open.spotify.com").contains(url.getHost()))throw new IOException();
        HttpURLConnection c=(HttpURLConnection)url.openConnection();
        try{
            c.setInstanceFollowRedirects(false);c.setConnectTimeout(8000);c.setReadTimeout(12000);
            c.setRequestProperty("User-Agent","VideoDesk/2.0 (https://github.com/ve0gam3-ops/VideoDesk-Android)");
            if(c.getResponseCode()!=200)throw new IOException();
            return read(c.getInputStream(),2097152);
        }finally{c.disconnect();}
    }
    static final class Hit {
        String album="",art="";final String title,artist,source,link,stream;
        final long duration;
        Hit(String t,String a,String s,long ms,String page,String audio){
            title=t;artist=a;source=s;duration=ms;link=page;stream=audio;
        }
    }
    static List<Hit> search(String source,String q)throws Exception{
        List<Hit> hits=new ArrayList<>();
        if(source.equals("Commons")){
            String url="https://commons.wikimedia.org/w/api.php?action=query&format=json&formatversion=2&generator=search&gsrnamespace=6&gsrlimit=15&prop=imageinfo&iiprop=url%7Cmime&gsrsearch="+Uri.encode(q+" filetype:audio");
            JSONObject root=new JSONObject(get(url));
            for(int retry=1;retry<=2&&root.has("error");retry++){
                if(!root.getJSONObject("error").optString("code").contains("busy"))break;
                Thread.sleep(900L*retry);
                root=new JSONObject(get(url));
            }
            if(root.has("error"))throw new IOException();
            if(!root.has("query"))return hits;
            JSONArray pages=root.getJSONObject("query").getJSONArray("pages");
            for(int i=0;i<pages.length();i++){
                JSONObject page=pages.getJSONObject(i);
                if(!page.has("imageinfo"))continue;
                JSONObject info=page.getJSONArray("imageinfo").getJSONObject(0);
                String audio=SongRules.commonsUrl(info.getString("url"));
                if(audio.isEmpty())continue;
                hits.add(new Hit(page.getString("title").replaceFirst("^File:",""),"",source,0,
                    "https://commons.wikimedia.org/?curid="+page.getLong("pageid"),audio));
            }
        }else{
            String region=source.endsWith("JP")?"JP":"IN";
            JSONArray rows=new JSONObject(get("https://itunes.apple.com/search?media=music&entity=song&limit=12&country="+region+"&term="+Uri.encode(q))).getJSONArray("results");
            for(int i=0;i<rows.length();i++){
                JSONObject song=rows.getJSONObject(i);
                String page=song.optString("trackViewUrl");
                if(!page.startsWith("https://music.apple.com/"))continue;
                hits.add(new Hit(song.getString("trackName"),song.getString("artistName"),source,song.optLong("trackTimeMillis"),page,""));hits.get(hits.size()-1).album=song.optString("collectionName");hits.get(hits.size()-1).art=song.optString("artworkUrl100");
            }
        }
        return hits;
    }
    static String lyrics(String title,String artist,long ms)throws Exception{
        String url="https://lrclib.net/api/search?track_name="+Uri.encode(title)+"&artist_name="+Uri.encode(artist);
        JSONArray rows=new JSONArray(get(url));
        String best="";long distance=Long.MAX_VALUE;
        for(int i=0;i<rows.length();i++){
            JSONObject r=rows.getJSONObject(i);
            long actual=Math.round(1000*r.optDouble("duration",0));
            if(!SongRules.matches(title,artist,ms,r.optString("trackName"),r.optString("artistName"),actual))continue;
            String body=r.isNull("syncedLyrics")?"":r.optString("syncedLyrics");
            long score=Math.abs(actual-ms);
            if(body.trim().isEmpty()){body=r.isNull("plainLyrics")?"":r.optString("plainLyrics");score+=5000;}
            if(!body.trim().isEmpty()&&score<distance&&body.length()<=120000){
                best=body;distance=score;
            }
        }
        return best;
    }
}
