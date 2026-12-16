package com.videodesk.android;
import java.util.Random;

/** Deterministic policy tests; not independent commercial audio accuracy. */
public final class MatchingSmoke {
    private static int checks;
    private static void check(boolean ok,String name){checks++;if(!ok)throw new AssertionError(name);}
    private static RecordingMatcher.Track t(String title,String artist,long ms,String album,String isrc){return new RecordingMatcher.Track(title,artist,ms,album,"",isrc);}
    private static void match(RecordingMatcher.Track a,RecordingMatcher.Track b,RecordingMatcher.Tier tier,String name){
        RecordingMatcher.Result r=RecordingMatcher.compare(a,b);
        check(r.tier==tier,name+": "+r.tier);check(!r.autoDownloadAllowed(),name+" rights gate");
    }
    public static void main(String[] args){
        RecordingMatcher.Track a=t("Orbit","Asha Rao",180000,"","");
        RecordingMatcher.Tier H=RecordingMatcher.Tier.HIGH_METADATA,R=RecordingMatcher.Tier.REVIEW,X=RecordingMatcher.Tier.REJECT,I=RecordingMatcher.Tier.ISRC_SUPPORTED;
        match(a,t("ORBIT","ASHA RAO",182999,"",""),H,"normalization");
        match(a,t("Orbit","Asha Rao",184000,"",""),R,"marginal duration");
        match(a,t("Orbit","Asha Rao",190000,"",""),X,"duration mismatch");
        match(a,t("Orbit","",180000,"",""),R,"missing artist");
        match(a,t("Orbit","Asha Rao",0,"",""),R,"missing duration");
        match(a,t("Orbit","Other Artist",180000,"",""),X,"cover artist");
        for(String version:new String[]{"Live","Remix","Instrumental","Karaoke","Cover","Acoustic","Demo","Radio Edit","Sped Up","Slowed","2020 Remaster","Remix) (feat. Dev Singh"})
            match(a,t("Orbit ("+version+")","Asha Rao",180000,"",""),X,"version "+version);
        match(t("हरे कृष्ण","कलाकार",180000,"",""),t("हरे कृष्ण","कलाकार",180000,"",""),H,"Hindi");
        match(t("ハロー","Sou",209761,"",""),t("ハロー","Sou",209761,"",""),H,"Japanese");
        match(t("Café","Asha Rao",180000,"",""),t("Cafe\u0301","Asha Rao",180000,"",""),H,"Unicode");
        match(t("Orbit","Asha Rao",180000,"Album - 2009 Remaster",""),t("Orbit","Asha Rao",180000,"Album - 2020 Remaster",""),R,"edition");
        match(t("Orbit","Asha Rao",180000,"","USABC2600001"),t("Orbit","Asha Rao",180000,"","US-ABC-26-00001"),I,"same ISRC");
        match(t("Orbit","Asha Rao",180000,"","USABC2600001"),t("Orbit","Asha Rao",180000,"","USABC2600002"),X,"conflicting ISRC");
        Random rng=new Random(9127);int[] x=new int[1440],y=new int[x.length];for(int i=0;i<x.length;i++){x[i]=rng.nextInt();y[i]=rng.nextInt();}
        AudioIdentity.Result same=AudioIdentity.compare(x,x.clone(),180000,180000);
        check(same.verdict==AudioIdentity.Verdict.SIMILAR_AUDIO,"identical fingerprints");check(!same.autoDownloadAllowed(),"no audio rights inference");
        check(AudioIdentity.compare(x,y,180000,180000).verdict==AudioIdentity.Verdict.DIFFERENT_AUDIO,"same duration distinct fingerprint");
        int[] edited=x.clone();for(int i=600;i<640;i++)edited[i]=~edited[i];
        check(AudioIdentity.compare(x,edited,180000,180000).verdict==AudioIdentity.Verdict.INCONCLUSIVE,"segment substitution");
        check(AudioIdentity.compare(new int[1440],new int[1440],180000,180000).verdict==AudioIdentity.Verdict.INCONCLUSIVE,"silence");
        check(AudioIdentity.compare(x,x,180000,200000).verdict==AudioIdentity.Verdict.DIFFERENT_AUDIO,"duration gate");
        System.out.println("PASS: "+checks+" deterministic assertions; no commercial accuracy claim");
    }
}
