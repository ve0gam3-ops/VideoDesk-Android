package com.videodesk.android;
public class AudioRankTest {
    static int score(String n,String a,int sec){return AudioRank.score("ハロー","Sou",210000,n,a,sec);}
    public static void main(String[] args){
        int mv=score("Sou「ハロー」MV（TVアニメ「転生ゴブリンだけど質問ある？」オープニングテーマ）","Sou",225);
        if(mv<0||score("ハロー","Sou - Topic",210)<=mv)throw new AssertionError("studio vs MV");
        String[] alt={"TV Anime Creditless OP / Sou Hello","[VIETSUB + ENGSUB + LYRICS] ハロー by Sou","【Sou】「ハロー」(Short ver) を弾いてみました。","【爽快に】ハローディストピア 歌ってみた ver.Sou","OP full ver『ハロー』MAD/AMV","(offvocal) Sou / ハロー リアルカラオケ (Instrumental)","チョコレートミルク / あぷえら (Cover) ver.Sou"};
        for(String s:alt)if(score(s,"Sou",210)>=0)throw new AssertionError(s);
        if(score("ハロー","Sou",91)>=0||score("ハロー","Unrelated",210)>=0||score("ハロー","Sou",0)<0)throw new AssertionError();
        if(AudioRank.score("Hello","Sou",0,"Hello","Soul",210)>=0||AudioRank.score("Live Forever","Oasis",0,"Oasis - Live Forever","Oasis",0)<0)throw new AssertionError();
        System.out.println("PASS screenshot ranking, duration, missing duration, artist boundaries and title variants");
    }
}