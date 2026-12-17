package com.videodesk.android;

import android.app.PendingIntent;
import android.content.Intent;
import androidx.media3.common.*;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.session.*;

public final class MusicService extends MediaSessionService {
    private MediaSession session;
    static ExoPlayer.Builder playerBuilder(android.content.Context context){
        androidx.media3.datasource.DefaultHttpDataSource.Factory http=new androidx.media3.datasource.DefaultHttpDataSource.Factory()
            .setUserAgent("VideoDesk/2.1 (https://github.com/ve0gam3-ops/VideoDesk-Android)");
        androidx.media3.datasource.DefaultDataSource.Factory sources=new androidx.media3.datasource.DefaultDataSource.Factory(context,http);
        return new ExoPlayer.Builder(context).setMediaSourceFactory(new androidx.media3.exoplayer.source.DefaultMediaSourceFactory(sources));
    }
    @Override public void onCreate(){
        super.onCreate();
        ExoPlayer player=playerBuilder(this)
            .setHandleAudioBecomingNoisy(true)
            .setAudioAttributes(AudioAttributes.DEFAULT,true).build();
        PendingIntent open=PendingIntent.getActivity(this,81,
            new Intent(this,MusicActivity.class).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
        session=new MediaSession.Builder(this,player).setSessionActivity(open)
            .setCallback(new MediaSession.Callback(){
                @Override public MediaSession.ConnectionResult onConnect(MediaSession s,MediaSession.ControllerInfo c){
                    if(getPackageName().equals(c.getPackageName()))return MediaSession.Callback.super.onConnect(s,c);
                    if(!c.isTrusted())return MediaSession.ConnectionResult.reject();
                    Player.Commands allowed=MediaSession.ConnectionResult.DEFAULT_PLAYER_COMMANDS.buildUpon()
                        .remove(Player.COMMAND_SET_MEDIA_ITEM).remove(Player.COMMAND_CHANGE_MEDIA_ITEMS).build();
                    return new MediaSession.ConnectionResult.AcceptedResultBuilder(s).setAvailablePlayerCommands(allowed).build();
                }
            }).build();
    }
    @Override public MediaSession onGetSession(MediaSession.ControllerInfo controller){return session;}
    @Override public void onDestroy(){
        if(session!=null){session.getPlayer().release();session.release();session=null;}
        super.onDestroy();
    }
}
