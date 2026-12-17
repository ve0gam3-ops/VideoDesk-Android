package com.videodesk.android;
import java.nio.file.*;
public class MatchPolicyTest {
 public static void main(String[] args)throws Exception{
  int n=0;
  for(String line:Files.readAllLines(Paths.get(args[0]))){
   if(line.startsWith("limit"))continue;
   String[] c=line.split(",");
   MatchPolicy v=MatchPolicy.decide(Integer.parseInt(c[0]),Double.parseDouble(c[1]),Double.parseDouble(c[2]),Double.parseDouble(c[3]),Long.parseLong(c[4]),Long.parseLong(c[5]));
   if(Math.abs(v.score-Double.parseDouble(c[6]))>.001||v.accepted!=Boolean.parseBoolean(c[7])||!v.reason.equals(c[8]))throw new AssertionError(line+" got "+v.score+" "+v.reason);
   n++;
  }
  if(n!=476)throw new AssertionError(n);
  System.out.println("Matched "+n+" recorded scores, decisions and reasons");
 }
}
