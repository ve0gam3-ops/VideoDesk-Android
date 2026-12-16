package com.videodesk.android;

import java.io.*;
import java.net.URI;
import java.text.Normalizer;
import java.util.Locale;

/** Conservative source metadata checks. No inference of download rights or acoustic identity. */
public final class MusicSourcePolicy {
    private MusicSourcePolicy(){}
    public static String licenseUrl(String raw){
        try{
            URI u=new URI(raw==null?"":raw.trim());
            String host=u.getHost(),scheme=u.getScheme(),p=u.getRawPath();
            if(host==null||!("creativecommons.org".equalsIgnoreCase(host)||"www.creativecommons.org".equalsIgnoreCase(host))||!("https".equalsIgnoreCase(scheme)||"http".equalsIgnoreCase(scheme))||u.getUserInfo()!=null||u.getPort()!=-1||u.getRawQuery()!=null||u.getRawFragment()!=null||p==null)return "";
            if(!p.matches("/(?:licenses/(?:by|by-sa|by-nc|by-nc-sa|by-nd|by-nc-nd)/(?:1\\.0|2\\.0|2\\.5|3\\.0|4\\.0)|publicdomain/(?:zero|mark)/1\\.0)/?"))return "";
            return "https://creativecommons.org"+(p.endsWith("/")?p:p+"/");
        }catch(Exception e){return "";}
    }
    private static String key(String s){return Normalizer.normalize(s==null?"":s,Normalizer.Form.NFKC).toLowerCase(Locale.ROOT).replaceAll("[\\p{Cf}]","").replaceAll("[^\\p{L}\\p{M}\\p{N}]+"," ").trim();}
    public static String fileTitle(String name){
        if(name==null)return "";
        String t=name.substring(name.lastIndexOf('/')+1).replaceFirst("(?i)\\.(?:flac|wav)$","");
        return t.replaceFirst("^\\s*\\d{1,3}(?:\\s*[-._]\\s*|\\s+)","").trim();
    }
    public static int titleEvidence(String title,String fileTitle,String artist,String creator){
        String t=key(title),f=key(fileTitle),a=key(artist),c=key(creator);
        if(t.isEmpty()||!t.equals(f))return 0;
        if(a.isEmpty()||c.isEmpty())return 1;
        return a.equals(c)?2:0;
    }
    public static String describeFile(File file,String format){
        String label="flac".equalsIgnoreCase(format)?"FLAC":"PCM WAV";
        try(RandomAccessFile in=new RandomAccessFile(file,"r")){
            if("flac".equalsIgnoreCase(format)){
                if(in.length()<42||in.readInt()!=0x664c6143)return label+" • audio properties unavailable";
                int type=in.readUnsignedByte()&127;
                int length=(in.readUnsignedByte()<<16)|(in.readUnsignedByte()<<8)|in.readUnsignedByte();
                if(type!=0||length!=34)return label+" • audio properties unavailable";
                in.seek(18);long v=in.readLong();long rate=(v>>>44)&0xfffff;int channels=(int)((v>>>41)&7)+1;int bits=(int)((v>>>36)&31)+1;
                return properties(label,rate,bits,channels);
            }
            if(in.length()<12)return label+" • audio properties unavailable";
            int marker=in.readInt();in.skipBytes(4);if((marker!=0x52494646&&marker!=0x52463634)||in.readInt()!=0x57415645)return label+" • audio properties unavailable";
            long limit=Math.min(in.length(),16L*1024*1024);
            for(int count=0;count<256&&in.getFilePointer()+8<=limit;count++){
                int tag=in.readInt();long size=Integer.toUnsignedLong(Integer.reverseBytes(in.readInt()));long start=in.getFilePointer();
                if(size>in.length()-start||start+size<start)break;
                if(tag==0x666d7420&&size>=16){
                    int encoding=leShort(in),channels=leShort(in);long rate=Integer.toUnsignedLong(Integer.reverseBytes(in.readInt()));
                    in.skipBytes(6);int bits=leShort(in);
                    if(encoding==0xfffe&&size>=40){
                        int extension=leShort(in);int validBits=leShort(in);in.skipBytes(4);
                        byte[] subtype=new byte[16];in.readFully(subtype);
                        byte[] pcm={1,0,0,0,0,0,16,0,(byte)128,0,0,(byte)170,0,56,(byte)155,113};
                        byte[] ieee={3,0,0,0,0,0,16,0,(byte)128,0,0,(byte)170,0,56,(byte)155,113};
                        if(extension<22)return label+" • audio properties unavailable";
                        if(java.util.Arrays.equals(subtype,pcm))encoding=1;else if(java.util.Arrays.equals(subtype,ieee))encoding=3;else return label+" • audio properties unavailable";
                        if(validBits>0&&validBits<=bits)bits=validBits;
                    }
                    if(encoding!=1&&encoding!=3)return label+" • audio properties unavailable";
                    return properties(encoding==3?"Float PCM WAV":label,rate,bits,channels);
                }
                in.seek(start+size+(size&1));
            }
        }catch(Exception ignored){}
        return label+" • audio properties unavailable";
    }
    private static int leShort(RandomAccessFile in)throws IOException{return in.readUnsignedByte()|(in.readUnsignedByte()<<8);}
    private static String properties(String label,long rate,int bits,int channels){
        if(rate<1000||rate>768000||bits<4||bits>64||channels<1||channels>32)return label+" • audio properties unavailable";
        return label+" • "+bits+"-bit / "+String.format(Locale.ROOT,"%g",rate/1000.0).replaceFirst("0+$","").replaceFirst("\\.$","")+" kHz / "+channels+" ch (header)";
    }
}
