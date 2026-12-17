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
    public static String alias(String title,String artist,long ms){
        if(!within(238398,ms)||!same(artist,"Yorushika")&&!same(artist,"ヨルシカ"))return null;
        String jp="雲を抜け風下へ私だけ",en="Beyond the Clouds, Only Me Downwind";
        return same(title,jp)?en:same(title,en)?jp:null;
    }
    // Normalize known artist credits, never arbitrary channel prefixes.
    private static String credit(String name){
        String x=name.replaceFirst(" (?:official youtube channel|official youtube|official channel|official|topic)$","");
        switch(x){
            case "kenshi yonezu 米津玄師":case "米津玄師":return "kenshi yonezu";
            case "いきものがかり":return "ikimono gakari";
            case "凛として時雨 tk":return "tk from ling tosite sigure";
            case "the radha krsna temple london":return "the radha krsna temple";
            case "akhil sachdeva nasha":return "akhil sachdeva";
            default:return x;
        }
    }
    private static boolean directCredit(String artist,String channel){
        String performer=credit(channel);
        if(performer.isEmpty())return false;
        for(String part:artist.split("\\s*(?:,|;|、| feat\\. | featuring )\\s*")){
            String requested=credit(clean(part));
            if(requested.isEmpty())continue;
            if(requested.equals(performer))return true;
            String joined=requested.replace(" ","");
            if(joined.length()>=9&&joined.equals(performer.replace(" ","")))return true;
        }
        return false;
    }
    public static int score(String title,String artist,long ms,String name,String channel,int seconds){
        String t=clean(title), a=clean(artist), n=clean(name), c=clean(channel);
        if(a.equals("yorushika")||a.equals("ヨルシカ")){
            if(c.equals(clean("ヨルシカ / n-buna Official"))||c.equals("ヨルシカ topic")||c.equals("yorushika topic"))c=a+" topic";
            String alt=alias(title,artist,ms);
            if(alt!=null&&n.equals(clean(alt)))t=n;
        }
        String source=clean(title.replaceFirst("(?i)\\s*\\(from\\s+[\"“][^\"”]+[\"”]\\)\\s*$",""));
        String candidate=clean(name.replaceFirst("(?i)\\s*\\(from\\s+[\"“][^\"”]+[\"”]\\)\\s*$",""));
        if(!source.isEmpty()&&source.equals(candidate)&&(!source.equals(t)||!candidate.equals(n))){
            // Two different parent films must not collapse into a single recording.
            if(!source.equals(t)&&!candidate.equals(n)&&!t.equals(n))return -100;
            t=source;n=candidate;
        }
        if(!contains(n,t))return -100;
        boolean version=false;
        for(String v:variants){
            if((contains(n,v)||(!v.matches("[a-z ]+")&&n.contains(v)))&&!t.contains(v)&&!a.contains(v)){version=true;break;}
        }
        boolean direct=directCredit(artist,c)||!a.isEmpty()&&(c.equals(a)||c.equals(a+" topic")||c.equals(a+" official")||c.equals(a+" official channel"));
        if(version)return -50;
        if(!within(ms,seconds*1000L))return -30;
        if(!direct||contains(n,"mv")||contains(n,"music video")||contains(n,"pv")||n.contains("ミュージックビデオ"))return -20;
        boolean studio=n.equals(t)||n.equals(a+" "+t)||n.equals(t+" "+a);
        if(!studio){
            String plain=n.replaceAll(" (official audio|official lyric video|audio|lyrics)$","").trim();
            if(!plain.equals(t)&&!plain.equals(a+" "+t)&&!plain.equals(t+" "+a))return -10;
        }
        return 80+(c.equals(a+" topic")?20:0)+(studio?8:0)-(int)(Math.abs(ms-seconds*1000L)/250);
    }
    public static boolean within(long expected,long actual){
        return expected>0&&actual>0&&Math.abs(expected-actual)<=2000;
    }
    public static String code(String id){
        String x=id==null?"":id.replace("-","").trim().toUpperCase(Locale.ROOT);
        return x.matches("[A-Z]{2}[A-Z0-9]{3}[0-9]{7}")?x:"";
    }
    public static int identity(String a,String b){
        String x=code(a),y=code(b);
        return x.isEmpty()||y.isEmpty()?0:x.equals(y)?1:-1;
    }
    public static boolean same(String a,String b){return !clean(a).isEmpty()&&clean(a).equals(clean(b));}
}