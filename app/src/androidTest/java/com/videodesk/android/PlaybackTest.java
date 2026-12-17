package com.videodesk.android;

import android.app.Instrumentation;
import android.content.*;
import android.net.Uri;
import android.os.Bundle;
import android.provider.MediaStore;
import android.view.*;
import android.widget.TextView;
import androidx.media3.common.*;
import androidx.media3.session.*;
import androidx.test.platform.app.InstrumentationRegistry;
import java.io.*;
import java.nio.*;
import java.util.concurrent.*;
import org.junit.Test;
import static org.junit.Assert.*;

public class PlaybackTest {
    final Instrumentation inst=InstrumentationRegistry.getInstrumentation();
    final Context ctx=inst.getTargetContext();
    MusicActivity activity;
    MediaController player;
    <T> T ui(Callable<T> fn)throws Exception {
        FutureTask<T> task=new FutureTask<>(fn);inst.runOnMainSync(task);return task.get();
    }
    TextView locate(View view,String name){
        if(view instanceof TextView&&name.contentEquals(((TextView)view).getText()))return (TextView)view;
        if(view instanceof ViewGroup){
            ViewGroup g=(ViewGroup)view;
            for(int i=0;i<g.getChildCount();i++){
                TextView v=locate(g.getChildAt(i),name);
                if(v!=null)return v;
            }
        }
        return null;
    }
    void capture(String name)throws Exception{
        Thread.sleep(450);
        ContentValues png=new ContentValues();
        png.put("_display_name",name+".png");png.put("mime_type","image/png");png.put("relative_path","Pictures/VDTests");
        Uri output=ctx.getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI,png);
        try(OutputStream stream=ctx.getContentResolver().openOutputStream(output)){
            inst.getUiAutomation().takeScreenshot().compress(android.graphics.Bitmap.CompressFormat.PNG,100,stream);
        }
    }
    void tap(String label)throws Exception{
        ui(()->{
            View v=locate(activity.getWindow().getDecorView(),label);
            assertNotNull("Missing "+label,v);
            while(!v.isClickable())v=(View)v.getParent();
            assertTrue(v.performClick());return true;
        });
    }
    void waitFor(Callable<Boolean> condition,String reason)throws Exception{
        for(int i=0;i<100;i++){if(ui(condition))return;Thread.sleep(100);}
        fail(reason);
    }
    @Test public void translateSample()throws Exception{
        CountDownLatch finished=new CountDownLatch(1);
        String[] result={""},status={""};
        LineTranslator job=ui(()->{
            LineTranslator t=new LineTranslator(SongRules.parse("[00:01.500]Good morning\n[00:05.000]Good morning"),"es",
                info->status[0]=info,raw->{result[0]=raw;finished.countDown();});
            t.start("en");return t;
        });
        try{
            boolean completed=finished.await(95,TimeUnit.SECONDS);
            System.out.println("Model check "+status[0]);
            org.junit.Assume.assumeTrue("Emulator language download unavailable: "+status[0],completed&&!result[0].isEmpty());
            java.util.List<SongRules.Line> lines=SongRules.parse(result[0]);
            assertEquals(2,lines.size());assertEquals(1500,lines.get(0).ms);assertEquals(5000,lines.get(1).ms);
            assertFalse("Good morning".equals(lines.get(0).text));
            assertEquals(lines.get(0).text,lines.get(1).text);
        }finally{ui(()->{job.close();return true;});}
    }
    @Test public void playsAndSeeksInBackground()throws Exception{
        ContentResolver resolver=ctx.getContentResolver();
        ContentValues values=new ContentValues();
        values.put(MediaStore.Audio.Media.DISPLAY_NAME,"StudioTest.wav");
        values.put(MediaStore.Audio.Media.MIME_TYPE,"audio/wav");
        Uri uri=resolver.insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,values);
        assertNotNull(uri);
        try{
            int len=16000*40;
            ByteBuffer b=ByteBuffer.allocate(44+len).order(ByteOrder.LITTLE_ENDIAN);
            b.putInt(0x46464952).putInt(36+len).putInt(0x45564157).putInt(0x20746d66).putInt(16)
             .putShort((short)1).putShort((short)1).putInt(8000).putInt(16000).putShort((short)2)
             .putShort((short)16).putInt(0x61746164).putInt(len);
            for(int i=0;i<len/2;i++)b.putShort((short)(400*Math.sin(i*Math.PI*440/8000)));
            try(OutputStream out=resolver.openOutputStream(uri)){out.write(b.array());}
            ctx.getSharedPreferences("vd_options",0).edit().putString("history","[{\"name\":\"StudioTest.wav\",\"uri\":\""+uri+"\"}]").commit();
            File lyric=new File(ctx.getFilesDir(),java.util.UUID.nameUUIDFromBytes(uri.toString().getBytes("UTF-8"))+".lrc");
            try(OutputStream out=new FileOutputStream(lyric)){out.write("[00:00]Intro\n[00:12]Verse".getBytes("UTF-8"));}
            activity=(MusicActivity)inst.startActivitySync(new Intent(ctx,MusicActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            com.google.common.util.concurrent.ListenableFuture<MediaController> f=ui(()->new MediaController.Builder(ctx,new SessionToken(ctx,new ComponentName(ctx,MusicService.class))).buildAsync());
            player=f.get(10,TimeUnit.SECONDS);
            Thread.sleep(1000);
            tap("⚙");tap("Extensions");capture("sources");tap("Spotify");waitFor(()->!ctx.getSharedPreferences("music_v2",0).getBoolean("paired",true),"Linked switch failed");
            tap("⌂");tap("⌕");
            assertNotNull(ui(()->locate(activity.getWindow().getDecorView(),"Saavn")));
            assertNotNull(ui(()->locate(activity.getWindow().getDecorView(),"Gaana")));
            assertNull(ui(()->locate(activity.getWindow().getDecorView(),"YouTube")));
            assertNull(ui(()->locate(activity.getWindow().getDecorView(),"Spotify link")));
            tap("⚙");tap("Extensions");tap("YouTube");tap("⌂");tap("⌕");
            assertNotNull(ui(()->locate(activity.getWindow().getDecorView(),"YouTube")));
            assertNotNull(ui(()->locate(activity.getWindow().getDecorView(),"Spotify link")));
            tap("⌂");tap("Library");tap("Play all  ·  1");
            waitFor(()->player.isPlaying()&&player.getCurrentPosition()>250,"Playback failed");
            assertEquals(40000,ui(()->player.getDuration()).longValue(),100);
            tap("♡");tap("♡ Favourites");
            assertNotNull(ui(()->locate(activity.getWindow().getDecorView(),"StudioTest.wav")));
            tap("Lyrics");tap("Verse");
            waitFor(()->player.getCurrentPosition()>=12000,"Lyric seek failed");
            tap("Ⅱ");
            waitFor(()->!player.isPlaying(),"Pause failed");
            tap("▶");
            waitFor(()->player.isPlaying(),"Resume failed");
            tap("⌂");tap("⌕");
            ui(()->{
                ctx.getSharedPreferences("vd_options",0).edit().putString("history","[{\"name\":\"Yorushika - Studio.wav\",\"uri\":\""+uri+"\"}]").commit();
                activity.recording("Studio","Yorushika",40000,"","");return true;
            });
            capture("results");tap("▶");
            waitFor(()->player.isPlaying()&&"Studio".contentEquals(player.getMediaMetadata().title)&&player.getCurrentPosition()<10000,"Search did not replace the previous track");
            capture("player");tap("♫");tap("Verse");
            waitFor(()->player.getCurrentPosition()>=12000,"Search lyric seek failed");
            tap("⌂");tap("←");
            long before=ui(()->player.getCurrentPosition());
            waitFor(()->player.isPlaying()&&player.getCurrentPosition()>before+1200,"Background playback failed");
            lyric.delete();
        }finally{
            ui(()->{if(player!=null){player.stop();player.clearMediaItems();player.release();}if(activity!=null)activity.finish();return true;});
            resolver.delete(uri,null,null);
        }
    }
}
