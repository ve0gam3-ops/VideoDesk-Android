package com.videodesk.android;

/** Streams decoded mono 11025 Hz signed 16-bit PCM to Chromaprint algorithm 1. */
public final class NativeFingerprint implements AutoCloseable {
    private static final boolean AVAILABLE;
    static {boolean ok;try{System.loadLibrary("vd_chromaprint");ok=true;}catch(LinkageError|SecurityException e){ok=false;}AVAILABLE=ok;}
    private long handle;
    private long samples;
    private boolean finished;
    public static boolean available(){return AVAILABLE;}
    public NativeFingerprint(){if(!AVAILABLE)throw new IllegalStateException("Native Chromaprint unavailable");handle=nStart();if(handle==0)throw new IllegalStateException("Could not initialize Chromaprint");}
    public synchronized void feed(short[] pcm,int length){
        if(handle==0||finished||pcm==null||length<1||length>pcm.length||length>32768||samples+length>11025L*7200L)throw new IllegalArgumentException("Invalid PCM input or fingerprint state");
        if(!nFeed(handle,pcm,length))throw new IllegalStateException("Chromaprint PCM feed failed");samples+=length;
    }
    public synchronized int[] finish(){
        if(handle==0||finished)throw new IllegalStateException("Fingerprint already closed or finalized");finished=true;
        int[] fp=nFinish(handle);if(fp==null||fp.length<150||fp.length>100000)throw new IllegalStateException("Insufficient fingerprint data");return fp;
    }
    @Override public synchronized void close(){if(handle!=0){nFree(handle);handle=0;}}
    private static native long nStart();
    private static native boolean nFeed(long ctx,short[] pcm,int length);
    private static native int[] nFinish(long ctx);
    private static native void nFree(long ctx);
}
