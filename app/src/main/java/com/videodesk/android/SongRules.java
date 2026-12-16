package com.videodesk.android;

import java.util.*;
import java.util.regex.*;

final class SongRules {
    static final class Line {
        final long ms;
        final String text;
        Line(long time, String value) { ms=time; text=value; }
    }
    private static final Pattern TIME=Pattern.compile("\\[(\\d{1,3}):([0-5]\\d)(?:[.:](\\d{1,3}))?\\]");
    private static final Pattern OFFSET=Pattern.compile("(?im)^\\s*\\[offset:([+-]?\\d{1,6})\\]");
    static List<Line> parse(String raw) {
        ArrayList<Line> lines=new ArrayList<>();
        ArrayList<Line> plain=new ArrayList<>();
        Matcher off=OFFSET.matcher(raw);
        long delta=off.find()?Long.parseLong(off.group(1)):0;
        for(String row:raw.replace("\ufeff","").split("\\r?\\n")){
            if(lines.size()>=2000||plain.size()>=2000)break;
            if(row.length()>2048)continue;
            Matcher m=TIME.matcher(row);
            String value=m.replaceAll("").replaceAll("<\\d{1,3}:\\d{2}\\.\\d{1,3}>","").trim();
            if(value.isEmpty()||value.matches("(?i)\\[[a-z]+:.*\\]"))continue;
            m.reset();
            boolean timed=false;
            while(m.find()&&lines.size()<2000){
                long ms=(Long.parseLong(m.group(1))*60+Integer.parseInt(m.group(2)))*1000;
                if(m.group(3)!=null)ms+=Integer.parseInt((m.group(3)+"000").substring(0,3));
                lines.add(new Line(Math.max(0,ms-delta),value));
                timed=true;
            }
            if(!timed)plain.add(new Line(-1,value));
        }
        if(lines.isEmpty())return plain;
        lines.sort(Comparator.comparingLong(l->l.ms));
        return lines;
    }
    static int current(List<Line> lines,long ms){
        int lo=0,hi=lines.size();
        if(hi==0||lines.get(0).ms<0)return -1;
        while(lo<hi){
            int mid=(lo+hi)>>>1;
            if(lines.get(mid).ms<=ms)lo=mid+1;
            else hi=mid;
        }
        return lo-1;
    }
    static String translation(List<Line> lines,int index,long ms){
        if(lines.isEmpty())return "";
        if(lines.get(0).ms<0||ms<0)return index>=0&&index<lines.size()?lines.get(index).text:"";
        int i=current(lines,ms);
        if(i+1<lines.size()&&(i<0||lines.get(i+1).ms-ms<ms-lines.get(i).ms))i++;
        return i>=0&&Math.abs(lines.get(i).ms-ms)<=500?lines.get(i).text:"";
    }
    static boolean matches(String t,String a,long ms,String name,String artist,long actual){
        return AudioRank.same(t,name)&&AudioRank.same(a,artist)&&AudioRank.within(ms,actual);
    }
    static String commonsUrl(String value){
        if(value==null||!value.startsWith("https://upload.wikimedia.org/wikipedia/commons/"))return "";
        String audio=value.split("[?#]",2)[0];
        if(audio.contains("/../")||audio.contains("\\")||audio.toLowerCase(Locale.ROOT).contains("%2e"))return "";
        return audio.toLowerCase(Locale.ROOT).matches(".*\\.(ogg|oga|opus|mp3|flac|wav|m4a)")?audio:"";
    }
    static String clock(long ms){
        if(ms<0)return "–:––";
        return String.format(Locale.ROOT,"%d:%02d",ms/60000,ms/1000%60);
    }
}
