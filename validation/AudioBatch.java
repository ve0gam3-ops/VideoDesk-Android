package com.videodesk.android;
import java.io.*;
import java.nio.*;
import java.nio.file.*;
import java.util.*;
/** Batch adapter for the production comparator, not a second implementation. */
public final class AudioBatch {
    public static void main(String[] args)throws Exception{
        Map<String,int[]> cache=new HashMap<>();
        try(BufferedReader in=new BufferedReader(new InputStreamReader(System.in))){
            String line;while((line=in.readLine())!=null){
                String[] p=line.split("\t");if(p.length!=4)throw new IOException("Invalid case");
                for(int i:new int[]{0,1})if(!cache.containsKey(p[i])){
                    byte[] raw=Files.readAllBytes(Paths.get(p[i]));if(raw.length<600||raw.length>400000||raw.length%4!=0)throw new IOException("Invalid fingerprint");
                    int[] a=new int[raw.length/4];ByteBuffer.wrap(raw).order(ByteOrder.LITTLE_ENDIAN).asIntBuffer().get(a);cache.put(p[i],a);
                }
                AudioIdentity.Result r=AudioIdentity.compare(cache.get(p[0]),cache.get(p[1]),Long.parseLong(p[2]),Long.parseLong(p[3]));
                System.out.println(r.verdict+"\t"+r.bitError+"\t"+r.coverage+"\t"+r.comparedWords+"\t"+r.worstWindowError+"\t"+r.autoDownloadAllowed());
            }
        }
    }
}
