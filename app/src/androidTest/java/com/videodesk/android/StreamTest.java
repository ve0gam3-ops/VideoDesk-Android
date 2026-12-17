package com.videodesk.android;
import android.app.Instrumentation;
import android.content.Context;
import android.content.ContentValues;
import android.net.Uri;
import android.provider.MediaStore;
import androidx.media3.common.MediaItem;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.test.platform.app.InstrumentationRegistry;
import java.io.*;
import java.util.concurrent.*;
import org.junit.Test;
import static org.junit.Assert.*;
public final class StreamTest {
    final Instrumentation inst=InstrumentationRegistry.getInstrumentation();
    final Context ctx=inst.getTargetContext();
    <T> T ui(Callable<T> fn)throws Exception {
        FutureTask<T> t=new FutureTask<>(fn);inst.runOnMainSync(t);return t.get();
    }
    private String describe(androidx.media3.common.PlaybackException error){
        for(Throwable t=error;t!=null;t=t.getCause()){
            if(t instanceof androidx.media3.datasource.HttpDataSource.InvalidResponseCodeException)
                return "HTTP "+((androidx.media3.datasource.HttpDataSource.InvalidResponseCodeException)t).responseCode;
        }
        return error.getErrorCodeName();
    }
    @Test public void checkOnlineStartup()throws Exception{
        ContentValues v=new ContentValues();v.put("_display_name","audio50.csv");v.put("mime_type","text/csv");
        Uri out=ctx.getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI,v);
        ExoPlayer p=ui(()->MusicService.playerBuilder(ctx).build());
        int count=0,played=0;
        try(BufferedReader in=new BufferedReader(new InputStreamReader(inst.getContext().getAssets().open("public50.txt")));
            PrintWriter writer=new PrintWriter(ctx.getContentResolver().openOutputStream(out))){
            writer.println("Commons media URL,Startup status,Elapsed ms");
            String line;
            while((line=in.readLine())!=null){
                String u=SongRules.commonsUrl(line);
                if(u.isEmpty())continue;
                count++;long start=android.os.SystemClock.elapsedRealtime();
                ui(()->{p.stop();p.clearMediaItems();p.setVolume(0);p.setMediaItem(MediaItem.fromUri(u));p.prepare();p.play();return true;});
                String status="timeout";
                for(int k=0;k<80;k++){
                    Thread.sleep(100);
                    String state=ui(()->p.getPlayerError()!=null?describe(p.getPlayerError()):p.isPlaying()&&p.getCurrentPosition()>=300?"started":"");
                    if(!state.isEmpty()){status=state;break;}
                }
                if("started".equals(status))played++;
                writer.println("\""+u.replace("\"","%22")+"\","+status+","+(android.os.SystemClock.elapsedRealtime()-start));writer.flush();
                if(status.equals("HTTP 429"))break;
                ui(()->{p.stop();p.clearMediaItems();return true;});
                if(count<50)Thread.sleep(8000);
            }
        }finally{ui(()->{p.release();return true;});}
        System.out.println("Playback sample "+played+" of "+count);
        assertTrue(count>0);
    }
}
