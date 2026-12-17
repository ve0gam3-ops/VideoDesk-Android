package com.videodesk.android;
public class AudioRankTest {
    static int score(String n,String a,int sec){return AudioRank.score("ハロー","Sou",210000,n,a,sec);}
    public static void main(String[] args){
        if(AudioRank.score("SPECIALZ","King Gnu",238000,"SPECIALZ","King Gnu official YouTube channel",239)<0||AudioRank.score("SPECIALZ","King Gnu",238000,"SPECIALZ (Live)","King Gnu official YouTube channel",239)>=0)throw new AssertionError("channel or variant");
        if(AudioRank.score("Song","Artist, Singer",201000,"Song (From \"Film\")","Singer - Topic",201)<0||AudioRank.score("Song","Artist",201000,"Song","Artist Fan Club",201)>=0)throw new AssertionError("credits");
        int mv=score("Sou「ハロー」MV（TVアニメ「転生ゴブリンだけど質問ある？」オープニングテーマ）","Sou",225);
        if(mv>=0||score("ハロー","Sou - Topic",210)<0)throw new AssertionError("studio vs MV");
        String[] alt={"TV Anime Creditless OP / Sou Hello","[VIETSUB + ENGSUB + LYRICS] ハロー by Sou","【Sou】「ハロー」(Short ver) を弾いてみました。","【爽快に】ハローディストピア 歌ってみた ver.Sou","OP full ver『ハロー』MAD/AMV","(offvocal) Sou / ハロー リアルカラオケ (Instrumental)","チョコレートミルク / あぷえら (Cover) ver.Sou"};
        for(String s:alt)if(score(s,"Sou",210)>=0)throw new AssertionError(s);
        if(score("ハロー","Sou",91)>=0||score("ハロー","Unrelated",210)>=0||score("ハロー","Sou",0)>=0)throw new AssertionError();
        if(AudioRank.score("Hello","Sou",0,"Hello","Soul",210)>=0||AudioRank.score("Live Forever","Oasis",210000,"Oasis - Live Forever","Oasis",210)<0)throw new AssertionError();
        for(int i=180;i<=240;i++)if((score("ハロー","Sou - Topic",i)>=0)!=(Math.abs(i-210)<=2))throw new AssertionError(i);
        if(score("Sou ハロー MV","Sou",210)>=0||score("ハロー","Sou - Topic",210)<=score("ハロー","Sou",210))throw new AssertionError();
        if(AudioRank.within(210001,208000)||AudioRank.within(0,210000)||AudioRank.score("ハロー","Sou",0,"ハロー","Sou",210)>=0)throw new AssertionError();
        if(AudioRank.identity("JP-ABC-26-12345","JPABC2612345")!=1||AudioRank.identity("JPABC2612345","JPABC2612346")!=-1||AudioRank.identity("","JPABC2612346")!=0)throw new AssertionError();
        System.out.println("PASS 3:30 strict +/-2s, reject 3:45, Topic priority, unknown duration, ISRC conflicts");
        System.out.println("PASS screenshot ranking, duration, missing duration, artist boundaries and title variants");
    }
}