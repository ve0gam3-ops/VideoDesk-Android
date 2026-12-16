package com.videodesk.android;

import java.text.Normalizer;
import java.util.*;
import java.util.regex.*;

/** Pure Java, no network or download authorization. Scores are evidence points, not probabilities. */
public final class RecordingMatcher {
    private RecordingMatcher() {}
    public enum Tier { ISRC_SUPPORTED, HIGH_METADATA, REVIEW, REJECT }
    public static final class Track {
        public final String title, artist, album, date, isrc;
        public final long durationMs;
        public Track(String title, String artist, long durationMs, String album, String date, String isrc) {
            this.title=title; this.artist=artist; this.durationMs=durationMs;
            this.album=album; this.date=date; this.isrc=isrc;
        }
    }
    public static final class Result {
        public final Tier tier;
        public final int evidencePoints, availablePoints;
        public final String reason;
        Result(Tier tier,int points,int available,String reason) {
            this.tier=tier; this.evidencePoints=points; this.availablePoints=available; this.reason=reason;
        }
        public boolean autoDownloadAllowed() { return false; }
    }
    private static String norm(String s) {
        return Normalizer.normalize(s==null?"":s,Normalizer.Form.NFKC)
                .toLowerCase(Locale.ROOT).replaceAll("[\\p{Cf}]", "")
                .replaceAll("[\\p{Z}\\s]+"," ").trim();
    }
    private static String words(String s) {
        return norm(s).replaceAll("[^\\p{L}\\p{M}\\p{N}]+"," ").trim();
    }
    private static String isrc(String s) {
        String t=norm(s).replaceAll("[- ]", "").toUpperCase(Locale.ROOT);
        return t.matches("[A-Z]{2}[A-Z0-9]{3}[0-9]{7}")?t:"";
    }
    private static Set<String> credits(String s) {
        Set<String> out=new HashSet<>();
        for(String p:norm(s).split("\\s*,\\s*|\\s+(?:feat\\.?|ft\\.?|with|&|and)\\s+|\\s*×\\s*")) {
            String v=words(p); if(!v.isEmpty())out.add(v);
        }
        return out;
    }
    private static String base(String s) {
        return words(norm(s).replaceFirst("\\s*\\((?:feat\\.?|ft\\.?|with|from\\b)[^)]*\\)\\s*$", "")
            .replaceFirst("\\s*\\|\\s*coke studio(?:\\s+.*)?$", "")
            .replaceFirst("\\s+[-–—]\\s+from\\b.*$", ""));
    }
    private static final Pattern SUFFIX=Pattern.compile("(?:\\s*\\([^)]*\\)|\\s*\\[[^]]*\\]|\\s+[-–—/]\\s+.+)$");
    private static Set<String> versions(String s) {
        String n=norm(s); Set<String> out=new HashSet<>();
        Matcher suffix=SUFFIX.matcher(n); String v=suffix.find()?suffix.group():"";
        String tags=v+" "+n.replaceAll("^[^(\\[]*", "")+" "+(n.matches(".*\\b(?:remaster(?:ed)?(?: \\d{4})?|\\d{4} remaster(?:ed)?|radio edit|sped up|slowed(?: down)?|acoustic version|instrumental version|live version|karaoke version)$")?n:"");
        String[][] rules={{"live","\\blive\\b|\\bao vivo\\b|ライブ"},{"remix","\\bremix\\b|\\bmix\\b|リミックス"},{"remaster","\\bremaster(?:ed)?\\b"},{"acoustic","\\bacoustic\\b"},{"instrumental","\\binstrumental\\b"},{"karaoke","\\bkaraoke\\b|カラオケ"},{"cover","\\bcover\\b"},{"edit","\\bradio edit\\b|\\bedit\\b"},{"sped","\\bsped[ -]up\\b"},{"slowed","\\bslowed\\b"},{"demo","\\bdemo\\b"},{"alternate","\\balternate\\b|\\banniversary version\\b|\\bre.recorded\\b|\\btaylor.s version\\b"},{"mono","\\bmono\\b"},{"stereo","\\bstereo\\b"},{"extended","\\bextended\\b"}};
        for(String[] r:rules)if(Pattern.compile(r[1]).matcher(tags).find())out.add(r[0]);
        if(out.contains("remaster")) { Matcher y=Pattern.compile("\\b(?:19|20)\\d{2}\\b").matcher(tags); while(y.find())out.add("year:"+y.group()); }
        return out;
    }
    public static Result compare(Track a,Track b) {
        String ta=words(a.title),tb=words(b.title),aa=norm(a.artist),ab=norm(b.artist);
        boolean titles=!ta.isEmpty()&&!tb.isEmpty(),artists=!aa.isEmpty()&&!ab.isEmpty();
        boolean titleExact=titles&&ta.equals(tb), titleNear=titles&&!base(a.title).isEmpty()&&base(a.title).equals(base(b.title));
        boolean artistExact=artists&&aa.equals(ab);
        Set<String> ac=credits(a.artist),bc=credits(b.artist),overlap=new HashSet<>(ac); overlap.retainAll(bc);
        boolean artistNear=!overlap.isEmpty();
        boolean durationKnown=a.durationMs>0&&b.durationMs>0;
        long delta=durationKnown?Math.abs(a.durationMs-b.durationMs):Long.MAX_VALUE;
        boolean durationClose=durationKnown&&delta<=3000;
        String ia=isrc(a.isrc),ib=isrc(b.isrc);
        boolean idsKnown=!ia.isEmpty()&&!ib.isEmpty(),idMatch=idsKnown&&ia.equals(ib);
        boolean versionOK=titles&&versions(a.title).equals(versions(b.title));
        boolean albums=!words(a.album).isEmpty()&&!words(b.album).isEmpty();
        boolean dates=norm(a.date).length()>=10&&norm(b.date).length()>=10;
        int avail=(idsKnown?35:0)+(artists?20:0)+(titles?25:0)+(durationKnown?15:0)+(albums?3:0)+(dates?2:0);
        int score=(idMatch?35:0)+(artistExact?20:artistNear?10:0)+(titleExact?15:titleNear?8:0)+(durationClose?15:0)+(versionOK?10:0)+(albums&&words(a.album).equals(words(b.album))?3:0)+(dates&&norm(a.date).substring(0,10).equals(norm(b.date).substring(0,10))?2:0);
        if(idsKnown&&!idMatch)return new Result(Tier.REJECT,score,avail,"conflicting ISRCs");
        if(titles&&!versionOK)return new Result(Tier.REJECT,score,avail,"recording version conflict");
        if(durationKnown&&delta>5000)return new Result(Tier.REJECT,score,avail,"duration differs by more than 5 seconds");
        if(titles&&!titleExact&&!titleNear)return new Result(idMatch?Tier.REVIEW:Tier.REJECT,score,avail,"title conflict or unverified translation");
        if(artists&&!artistExact&&!artistNear)return new Result(idMatch?Tier.REVIEW:Tier.REJECT,score,avail,"artist conflict");
        if(!titles||!artists||!durationKnown)return new Result(Tier.REVIEW,score,avail,"incomplete core metadata");
        if(albums && !words(a.album).equals(words(b.album)) && !versions(a.album).equals(versions(b.album)) && (!versions(a.album).isEmpty()||!versions(b.album).isEmpty()))
            return new Result(Tier.REVIEW,score,avail,"album edition conflict; track version needs review");
        if(idMatch&&titleExact&&artistExact&&durationClose)return new Result(Tier.ISRC_SUPPORTED,score,avail,"matching ISRC and core metadata; not fingerprint verification");
        if(titleExact&&artistExact&&durationClose)return new Result(Tier.HIGH_METADATA,score,avail,"title, full artist credit and duration agree; ISRC missing");
        return new Result(Tier.REVIEW,score,avail,"partial credits, title variation or marginal duration; manual review");
    }
}
