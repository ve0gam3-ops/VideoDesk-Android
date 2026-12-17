package com.videodesk.android;
import java.io.*;
public class Probe{
 public static void main(String[] args)throws Exception{
  BufferedReader r=new BufferedReader(new InputStreamReader(System.in,"UTF-8"));
  for(String l;(l=r.readLine())!=null;){
   String[] f=l.split("\\t",-1);
   System.out.println(AudioRank.score(args[0],args[1],Long.parseLong(args[2]),f[0],f[1],(int)Double.parseDouble(f[2])));
  }
 }
}
