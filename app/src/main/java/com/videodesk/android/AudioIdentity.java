package com.videodesk.android;

/** Compares full-length Chromaprint algorithm 1 raw fingerprints, not master identity or rights. */
public final class AudioIdentity {
    private AudioIdentity() {}
    public enum Verdict { SIMILAR_AUDIO, DIFFERENT_AUDIO, INCONCLUSIVE }
    public static final class Result {
        public final Verdict verdict;
        public final double bitError, coverage;
        public final int offset, comparedWords;
        public final double worstWindowError;
        Result(Verdict v,double e,double c,int o,int n){this(v,e,c,o,n,Double.NaN);}
        Result(Verdict v,double e,double c,int o,int n,double w){verdict=v;bitError=e;coverage=c;offset=o;comparedWords=n;worstWindowError=w;}
        public boolean autoDownloadAllowed(){return false;}
    }
    public static Result compare(int[] a,int[] b,long durationA,long durationB){
        if(a==null||b==null||a.length<150||b.length<150||a.length>100000||b.length>100000||durationA<=0||durationB<=0)
            return new Result(Verdict.INCONCLUSIVE,Double.NaN,0,0,0);
        if(durationA>7200000||durationB>7200000)return new Result(Verdict.INCONCLUSIVE,Double.NaN,0,0,0);
        if(Math.abs(durationA-durationB)>Math.max(3000,Math.min(durationA,durationB)*0.02))
            return new Result(Verdict.DIFFERENT_AUDIO,Double.NaN,0,0,0);
        if(distinct(a)<24||distinct(b)<24)return new Result(Verdict.INCONCLUSIVE,Double.NaN,0,0,0);
        double best=Double.POSITIVE_INFINITY,cov=0;int shift=0,count=0;
        for(int k=-24;k<=24;k++){
            int x=Math.max(0,-k),y=Math.max(0,k),n=Math.min(a.length-x,b.length-y);
            double c=(double)n/Math.max(a.length,b.length);
            if(n<150||c<0.85)continue;
            long bits=0;for(int i=0;i<n;i++)bits+=Integer.bitCount(a[x+i]^b[y+i]);
            double e=bits/(32.0*n);
            if(e<best){best=e;cov=c;shift=k;count=n;}
        }
        if(count==0)return new Result(Verdict.INCONCLUSIVE,Double.NaN,0,0,0);
        int x=Math.max(0,-shift), y=Math.max(0,shift);
        int[] prefix=new int[count+1];
        for(int i=0;i<count;i++)prefix[i+1]=prefix[i]+Integer.bitCount(a[x+i]^b[y+i]);
        double worst=0;
        int width=16;
        for(int i=0;i+width<=count;i++)worst=Math.max(worst,(prefix[i+width]-prefix[i])/(32.0*width));
        Verdict v=best>=0.22?Verdict.DIFFERENT_AUDIO:
            best<=0.08 && worst<=0.18 && cov>=0.95 ? Verdict.SIMILAR_AUDIO:Verdict.INCONCLUSIVE;
        return new Result(v,best,cov,shift,count,worst);
    }
    private static int distinct(int[] a){java.util.HashSet<Integer> s=new java.util.HashSet<>();for(int x:a){s.add(x);if(s.size()>=24)break;}return s.size();}
}
