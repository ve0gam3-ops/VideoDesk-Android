package com.videodesk.android;
import java.util.regex.*;
import java.io.IOException;

/** Only public title, musician, artwork and duration metadata. */
public final class SongPage {
    public final String title,artist,art;
    public final long duration;
    private SongPage(String t,String a,String image,long ms){
        title=t;artist=a;art=image;duration=ms;
    }
    private static String meta(String html,String key){
        Matcher m=Pattern.compile("<meta\\b[^>]{0,240}?property=[\"']"+Pattern.quote(key)+"[\"'][^>]{0,120}?content=\"([^\"]{1,2048})\"",Pattern.CASE_INSENSITIVE).matcher(html);
        return m.find()?m.group(1).trim():"";
    }
    public static SongPage read(String html,boolean gaana)throws IOException{
        String t=meta(html,"og:title"),a="",d=meta(html,"music:duration");
        if(gaana){
            Matcher m=Pattern.compile("\"byArtist\"\\s*:\\s*\\[?\\s*\\{[^}]{0,300}?\"name\"\\s*:\\s*\"([^\"\\\\]{1,240})\"").matcher(html);
            if(m.find())a=m.group(1);
            t=t.split("(?i) (?:MP3 Song Download:|Song\\||Song Download:|MP3 Song\\|)",2)[0];
        }else{
            int pos=t.lastIndexOf(" - Song by ");
            if(pos>0){a=t.substring(pos+11).split(" \\| ",2)[0];t=t.substring(0,pos);}
        }
        if(t.trim().isEmpty()||a.trim().isEmpty()||!d.matches("[1-9][0-9]{0,5}"))throw new IOException("No verified song metadata");
        return new SongPage(t.trim(),a.trim(),meta(html,"og:image"),Long.parseLong(d)*1000);
    }
}
