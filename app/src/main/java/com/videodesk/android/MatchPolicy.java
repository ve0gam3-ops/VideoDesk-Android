package com.videodesk.android;

import java.util.*;
import java.text.Normalizer;

public final class MatchPolicy {
    public final double score;
    public final String reason;
    public final boolean accepted;
    private MatchPolicy(double s,String r){
        score=s;reason=r;
        accepted=r.startsWith("STRICT_TITLE")||r.equals("LOOSE_TITLE_AND_DURATION");
    }
    public static MatchPolicy decide(int window,double artist,double title,double strict,long a,long b){
        boolean known=a>0&&b>0;
        long d=known?Math.abs(a-b):Long.MAX_VALUE;
        if(known&&d>window)return new MatchPolicy(0,"DURATION_MISMATCH");
        double duration=!known?.5:d<=1?1:d<=2?.90:d<=5?.70:d<=8?.50:d<=12?.30:.15;
        return new MatchPolicy(45*title+35*artist+20*duration,
            artist<.92?"ARTIST_MISMATCH":strict>=.88?(d<=2?"STRICT_TITLE_AND_DURATION":"STRICT_TITLE"):
            d<=2&&title>=.78?"LOOSE_TITLE_AND_DURATION":"TITLE_MISMATCH");
    }
    private static String clean(String s){
        return Normalizer.normalize(s==null?"":s,Normalizer.Form.NFKC).toLowerCase(Locale.ROOT)
            .replaceAll("[^\\p{L}\\p{N}\\p{M}]+"," ").trim();
    }
    private static String sort(String s){
        String[] a=s.split(" ");Arrays.sort(a);return String.join(" ",a);
    }
    private static double sim(String a,String b){
        if(a.isEmpty()||b.isEmpty())return 0;
        if(a.equals(b))return 1;
        if(a.length()>256||b.length()>256)return 0;
        int[] row=new int[b.length()+1];
        for(int i=1;i<=a.length();i++){
            int prev=0;
            for(int k=1;k<row.length;k++){
                int saved=row[k];
                row[k]=a.charAt(i-1)==b.charAt(k-1)?prev+1:Math.max(saved,row[k-1]);
                prev=saved;
            }
        }
        return 2.0*row[b.length()]/(a.length()+b.length());
    }
    public static int rank(String t,String a,long ms,String other,String credit,long dur,int window){
        String x=clean(t),y=clean(other),p=clean(a),q=clean(credit).replaceFirst(" (topic|official channel|official)$","");
        if(x.isEmpty()||y.isEmpty()||p.isEmpty()||q.isEmpty())return 0;
        if(!x.replaceAll("\\D","").equals(y.replaceAll("\\D","")))return 0;
        for(String tag:new String[]{"live","acoustic","karaoke","cover","instrumental","remix","demo","sped up","slowed","feat","ft","remaster","カラオケ","歌ってみた"})
            if((" "+x+" ").contains(" "+tag+" ")!=(" "+y+" ").contains(" "+tag+" "))return 0;
        if(y.startsWith(q+" ")&&!x.startsWith(q+" "))y=y.substring(q.length()+1);
        double strict=sim(x,y),broad=Math.max(strict,sim(sort(x),sort(y)));
        if(ms>0&&dur>0&&Math.abs(ms-dur)<=2000){
            Set<String> left=new TreeSet<>(Arrays.asList(x.split(" "))),right=new TreeSet<>(Arrays.asList(y.split(" ")));
            if(left.containsAll(right)||right.containsAll(left))broad=1;
        }
        MatchPolicy r=decide(window,sim(sort(p),sort(q)),broad,strict,Math.round(ms/1000d),Math.round(dur/1000d));
        return !r.accepted?0:(int)Math.round(r.score*1000)+(strict==1?5:0)+(ms>0&&dur>0?10:0);
    }
}
