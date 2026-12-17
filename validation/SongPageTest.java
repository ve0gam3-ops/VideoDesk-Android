package com.videodesk.android;
import java.nio.file.*;
public class SongPageTest{
 public static void main(String[] args)throws Exception{
  String gaana="<meta property=\"og:title\" content=\"SPECIALZ Song|King Gnu|SPECIALZ| Listen\"><meta property=\"music:duration\" content=\"238\">\"byArtist\":[{\"@type\":\"Person\",\"name\":\"King Gnu\"}]";
  String saavn="<meta property=\"og:title\" content=\"SPECIALZ (Piano Version) - Song by Capybara Piano | JioSaavn\"><meta property=\"music:duration\" content=\"145\">";
  if(args.length==2){gaana=Files.readString(Paths.get(args[0]));saavn=Files.readString(Paths.get(args[1]));}
  SongPage g=SongPage.read(gaana,true),s=SongPage.read(saavn,false);
  if(!g.artist.equals("King Gnu")||!g.title.equals("SPECIALZ")||g.duration!=238000)throw new AssertionError(g.title+" "+g.artist+" "+g.duration);
  if(!s.artist.equals("Capybara Piano")||!s.title.contains("Piano Version")||s.duration!=145000)throw new AssertionError(s.title+" "+s.artist+" "+s.duration);
  try{SongPage.read("",false);throw new AssertionError();}catch(java.io.IOException expected){}
  System.out.println("PASS Gaana SPECIALZ 238s and Saavn piano version 145s, missing fields rejected");
 }
}
