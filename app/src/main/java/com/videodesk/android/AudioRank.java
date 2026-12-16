package com.videodesk.android;

import java.text.Normalizer;
import java.util.Locale;

public final class AudioRank {
    private static String clean(String s){
        return Normalizer.normalize(s,Normalizer.Form.NFKC).toLowerCase(Locale.ROOT)
          .replaceAll("[^\\p{L}\\p{N}\\p{M}]+"," ").trim();
    }
    private static boolean contains(String line,String words){
        return !words.isEmpty() && (" "+line+" ").contains(" "+words+" ");
    }
    private static final String[] variants={"cover","karaoke","instrumental","off vocal","offvocal","short","shorts","tv size","tv version","creditless","remix","sped up","slowed","nightcore","acoustic","live","reaction","tutorial","piano","amv","mad","vietsub","engsub","カラオケ","弾いてみた","弾いてみました","歌ってみた","カバー"};
    public static int score(String title,String artist,long ms,String name,String channel,int seconds){
        String t=clean(title), a=clean(artist), n=clean(name), c=clean(channel);
        if(!contains(n,t))return -100;
        boolean version=false;
        for(String v:variants){
            if((contains(n,v)||(!v.matches("[a-z ]+")&&n.contains(v)))&&!t.contains(v)&&!a.contains(v)){version=true;break;}
        }
        boolean direct=!a.isEmpty()&&(c.equals(a)||c.equals(a+" topic")||c.equals(a+" official")||c.equals(a+" official channel"));
        boolean credited=direct||contains(n,a)||contains(c,a);
        long delta=ms>0&&seconds>0?Math.abs(ms-1000L*seconds):-1;
        boolean video=contains(n,"mv")||contains(n,"music video");
        int score=direct?70:credited?48:a.isEmpty()?30:10;
        if(n.equals(t)||n.equals(a+" "+t)||n.equals(t+" "+a))score+=12;
        if(delta>=0){
            if(delta<=3000)score+=32;
            else if(delta<=8000)score+=8;
            else if(delta>Math.max(20000,ms/8))version=true;
            else score-=10;
        }
        if(video)score-=4;
        if(version)return -50;
        if(!a.isEmpty()&&!credited)return -10;
        return score;
    }
}
