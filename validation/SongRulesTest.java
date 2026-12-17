package com.videodesk.android;
import java.util.*;
public class SongRulesTest {
    static void check(boolean ok){if(!ok)throw new AssertionError();}
    public static void main(String[] args){
        List<SongRules.Line> l=SongRules.parse("\ufeff[ar:Test]\n[offset:+100]\n[00:02.12][00:04.123]ハロー\n[00:01.5]first");
        check(l.size()==3&&l.get(0).ms==1400&&l.get(1).ms==2020&&l.get(2).ms==4023);
        check(SongRules.current(l,1399)==-1&&SongRules.current(l,1400)==0&&SongRules.current(l,5000)==2);
        check(SongRules.current(l,2030)==1);
        check(SongRules.current(SongRules.parse("plain\ntext"),999)==-1);
        check(SongRules.parse("[offset:-500]\n[00:02]line").get(0).ms==2500);
        check(SongRules.parse("[ti:title]").isEmpty());
        check(SongRules.translation(l,0,2000).equals("ハロー"));
        check(SongRules.translation(l,0,3000).isEmpty());
        check(SongRules.translation(SongRules.parse("First\nSecond"),1,2000).equals("Second"));
        String wav="https://upload.wikimedia.org/wikipedia/commons/4/41/Overt%C3%BCre.ogg";
        check(SongRules.commonsUrl(wav+"?utm_source=commons").equals(wav));
        check(SongRules.commonsUrl(wav+".html?name=.wav").isEmpty());
        check(SongRules.commonsUrl("https://example.org/test.ogg").isEmpty());
        check(SongRules.clock(210000).equals("3:30"));
        for(int i=180;i<=240;i++)check(SongRules.matches("ハロー","Sou",210000,"ハロー","Sou",1000L*i)==(Math.abs(i-210)<=2));
        check(!SongRules.matches("SPECIALZ","King Gnu",238000,"SPECIALZ","Cover",238000));
        check(!SongRules.matches("Hello","Sou",210000,"Hello (Live)","Sou",210000));
        check(!SongRules.matches("Hello","Sou",0,"Hello","Sou",210000));
        String sp="https://open.spotify.com/track/6pv2nnWVOXg6Vn6fJyeifT";
        check(Listening.direct(sp+"?si=abc").equals(sp));
        check(Listening.page(sp).contains("/embed/track/"));
        check(Listening.direct("https://gaana.com/song/specialz").endsWith("/specialz"));
        check(Listening.direct("https://www.jiosaavn.com/song/specialz/123").endsWith("/123"));
        check(Listening.direct("https://gaana.com@evil.test/song/specialz").isEmpty());
        check(Listening.direct("https://gaana.com/song/%2e%2E").isEmpty());
        check(Listening.direct("https://gaana.com.fake/song/x").isEmpty());
        check(Listening.order("Gaana","Spotify",Collections.emptySet()).get(0).equals("Gaana"));
        check(Listening.order("Gaana","Spotify",Collections.singleton("Gaana")).get(0).equals("Spotify"));
        check(Listening.rank("ハロー","Sou",210000,"ハロー","Sou",225000)==0);
        check(Listening.rank("ハロー","Sou",210000,"ハロー","Sou",210000)>Listening.rank("ハロー","Sou",210000,"ハロー","Sou",212000));
        System.out.println("PASS timed and plain lyrics, offsets, seek, duration boundary, artist and version conflicts");
    }
}
