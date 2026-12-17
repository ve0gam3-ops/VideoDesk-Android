package com.videodesk.android;

import java.net.URI;
import java.util.*;

/** Catalogue choice never claims a codec, a playback right or a confirmed audio match. */
final class Listening {
    static final String[] SERVICES={"Spotify","JioSaavn","Gaana"};
    static String service(String url){
        try{
            URI u=new URI(url);
            if(!"https".equals(u.getScheme())||u.getPort()!=-1||u.getRawUserInfo()!=null||u.getHost()==null)return "";
            switch(u.getHost().toLowerCase(Locale.ROOT)){
                case "open.spotify.com":return SERVICES[0];
                case "www.jiosaavn.com":case "jiosaavn.com":return SERVICES[1];
                case "gaana.com":case "www.gaana.com":return SERVICES[2];
            }
        }catch(Exception ignored){}
        return "";
    }
    static String direct(String url){
        String provider=service(url);
        if(provider.isEmpty())return "";
        String path=URI.create(url).getRawPath();
        if(path.contains("..")||path.toLowerCase(Locale.ROOT).matches(".*%(2e|2f|5c).*"))return "";
        if(provider.equals(SERVICES[0])&&path.matches("/(?:intl-[a-zA-Z-]+/)?track/[a-zA-Z0-9]{22}/?"))
            return "https://open.spotify.com/track/"+path.replaceAll("/$","").replaceFirst("^.*/","");
        if(provider.equals(SERVICES[1])&&path.matches("/song/[^/]+/[^/]+/?"))return "https://www.jiosaavn.com"+path;
        if(provider.equals(SERVICES[2])&&path.matches("/song/[^/]+/?"))return "https://gaana.com"+path;
        return "";
    }
    static String page(String link){
        String direct=direct(link);
        return direct.startsWith("https://open.spotify.com/track/")?direct.replace("/track/","/embed/track/"):link;
    }
    static String search(String name,String encoded){
        if(encoded.isEmpty()||encoded.equals(".")||encoded.equals(".."))throw new IllegalArgumentException();
        if(SERVICES[0].equals(name))return "https://open.spotify.com/search/"+encoded;
        if(SERVICES[1].equals(name))return "https://www.jiosaavn.com/search/song/"+encoded;
        if(SERVICES[2].equals(name))return "https://gaana.com/search/"+encoded;
        throw new IllegalArgumentException();
    }
    static List<String> order(String pinned,String direct,Set<String> excluded){
        LinkedHashSet<String> names=new LinkedHashSet<>();
        List<String> supported=Arrays.asList(SERVICES);
        if(supported.contains(pinned))names.add(pinned);
        if(supported.contains(direct))names.add(direct);
        names.addAll(supported);
        names.removeAll(excluded);
        return new ArrayList<>(names);
    }
    static int rank(String title,String artist,long ms,String other,String credit,long length){
        if(!AudioRank.same(title,other)||!AudioRank.same(artist,credit))return 0;
        if(ms<=0||length<=0)return 1;
        if(!AudioRank.within(ms,length))return 0;
        return 3000-(int)Math.abs(ms-length);
    }
}
