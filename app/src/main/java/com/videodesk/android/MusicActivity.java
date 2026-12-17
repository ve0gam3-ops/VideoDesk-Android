package com.videodesk.android;

import android.app.*;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.media.MediaMetadataRetriever;
import android.net.Uri;
import android.os.*;
import android.provider.OpenableColumns;
import android.view.*;
import android.widget.*;
import androidx.media3.common.*;
import androidx.media3.session.MediaController;
import androidx.media3.session.SessionToken;
import com.google.common.util.concurrent.ListenableFuture;
import org.json.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;

public final class MusicActivity extends Activity {
    private int ink=0xfff5f6ff,muted=0xffa9bdd9,accent=0xffffd583,panel=0xff172943,bg=0xff091322,blue=0xff235ddb;
    private final Handler main=new Handler(Looper.getMainLooper());
    private final ExecutorService io=Executors.newFixedThreadPool(4);
    private ListenableFuture<MediaController> future;
    private MediaController player;
    private SharedPreferences prefs;
    private LinearLayout body,tabs,verses,card;
    private ScrollView scroll;
    private TextView title,credit,time,source,offset;
    private Button play,heart;
    private ImageView cover;
    private LineTranslator translator;
    private boolean likedOnly;
    private final android.util.LruCache<String,Bitmap> covers=new android.util.LruCache<>(12);
    private SeekBar seek;
    private int page=-1,epoch,highlight=-1,shift;
    private boolean dragging;
    private String current="",pending="",query="",exportText="";
    private List<SongRules.Line> lines=Collections.emptyList();
    private final String[] sections={"Library","Search","Queue","Lyrics"};
    private final String[] providers={"Apple IN","Apple JP","Commons"};
    private int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    private LinearLayout box(boolean horizontal){
        LinearLayout v=new LinearLayout(this);
        v.setOrientation(horizontal?LinearLayout.HORIZONTAL:LinearLayout.VERTICAL);
        v.setGravity(horizontal?Gravity.CENTER_VERTICAL:Gravity.START);
        return v;
    }
    private GradientDrawable shade(int color){
        GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(16));return d;
    }
    private TextView text(String s,int size,int color){
        TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);
        t.setPadding(dp(6),dp(5),dp(6),dp(5));
        if(size>=17)t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }
    private Button button(String label,Runnable action){
        Button b=new Button(this);b.setAllCaps(false);b.setText(label);b.setTextSize(14);
        b.setMinimumWidth(0);b.setMinWidth(0);b.setMinimumHeight(dp(48));b.setMinHeight(dp(48));
        b.setTextColor(ink);b.setPadding(dp(7),dp(4),dp(7),dp(4));
        b.setBackground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(0x4487caff),shade(panel),null));
        b.setOnClickListener(v->action.run());return b;
    }
    private void flex(LinearLayout row,View v){
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,-2,1);p.setMargins(dp(2),dp(3),dp(2),dp(3));row.addView(v,p);
    }
    private void row(LinearLayout container,View... children){
        LinearLayout r=box(true);for(View v:children)flex(r,v);container.addView(r);
    }
    private void say(String s){Toast.makeText(this,s,Toast.LENGTH_LONG).show();}
    private void info(String name,String s){new AlertDialog.Builder(this).setTitle(name).setMessage(s).setPositiveButton("OK",null).show();}
    private void note(String s){body.addView(text(s,14,muted));}
    private boolean ready(){return player!=null&&player.isConnected();}
    private MediaItem item(){return ready()?player.getCurrentMediaItem():null;}
    private static String str(CharSequence v){return v==null?"":v.toString();}
    private static String origin(MediaItem m){Bundle b=m.mediaMetadata.extras;return b==null?"Unknown source":b.getString("source","Unknown source");}
    @Override public void onCreate(Bundle saved){
        super.onCreate(saved);
        prefs=getSharedPreferences("music_v2",MODE_PRIVATE);
        if(getSharedPreferences("vd_options",0).getBoolean("light",false)){
            ink=0xff14223b;muted=0xff435876;accent=0xff815209;panel=0xffe3edff;bg=0xfff7f9ff;
            getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        }
        if(saved!=null){pending=saved.getString("pending","");query=saved.getString("query","");}
        else query=str(getIntent().getStringExtra("spotify"));
        LinearLayout root=box(false);root.setBackgroundColor(bg);
        if(Build.VERSION.SDK_INT>=30)getWindow().setDecorFitsSystemWindows(false);
        root.setOnApplyWindowInsetsListener((v,w)->{
            if(Build.VERSION.SDK_INT>=30){
                android.graphics.Insets i=w.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.ime()|WindowInsets.Type.displayCutout());
                v.setPadding(dp(12)+i.left,i.top+dp(4),dp(12)+i.right,i.bottom+dp(4));
            }else v.setPadding(dp(12),dp(6),dp(12),dp(6));
            return w;
        });
        LinearLayout header=box(true);header.addView(button("‹  Back",this::finish));
        flex(header,text("Music",24,ink));header.addView(button("＋ Files",this::pick));root.addView(header);
        tabs=box(true);root.addView(tabs);
        for(int i=0;i<sections.length;i++){int k=i;flex(tabs,button(sections[i],()->show(k)));}
        scroll=new ScrollView(this);body=box(false);body.setPadding(0,dp(8),0,dp(16));scroll.addView(body);
        root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        card=box(false);card.setPadding(dp(10),dp(6),dp(10),dp(6));card.setBackground(shade(panel));
        card.setVisibility(View.GONE);root.addView(card);
        LinearLayout now=box(true);LinearLayout names=box(false);
        cover=new ImageView(this);cover.setScaleType(ImageView.ScaleType.CENTER_CROP);
        cover.setBackground(shade(bg));cover.setClipToOutline(true);
        cover.setOnClickListener(v->details());cover.setContentDescription("Playback details");
        now.addView(cover,new LinearLayout.LayoutParams(dp(48),dp(48)));
        heart=button("♡",this::toggleFavourite);heart.setTextSize(23);heart.setTextColor(accent);
        title=text("",18,ink);credit=text("",13,muted);
        for(TextView t:new TextView[]{title,credit}){t.setSingleLine();t.setEllipsize(android.text.TextUtils.TruncateAt.END);names.addView(t);}
        names.setOnClickListener(v->show(3));flex(now,names);
        now.addView(heart);source=button("Info",this::details);source.setTextColor(accent);now.addView(source);card.addView(now);
        LinearLayout bar=box(true);seek=new SeekBar(this);seek.setMax(10000);
        seek.setProgressTintList(android.content.res.ColorStateList.valueOf(0xff5895ff));
        seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onStartTrackingTouch(SeekBar s){dragging=true;}
            public void onProgressChanged(SeekBar s,int value,boolean user){
                if(user&&ready()&&player.getDuration()>0)time.setText(SongRules.clock(player.getDuration()*value/10000));
            }
            public void onStopTrackingTouch(SeekBar s){
                if(ready()&&player.getDuration()>0)player.seekTo(player.getDuration()*s.getProgress()/10000);
                dragging=false;
            }
        });
        flex(bar,seek);time=text("",12,muted);bar.addView(time);card.addView(bar);
        play=button("Play",()->{if(!ready())return;if(player.getPlayWhenReady()&&player.getPlaybackState()!=Player.STATE_ENDED)player.pause();
            else{if(player.getPlaybackState()==Player.STATE_ENDED)player.seekTo(0);player.prepare();player.play();}});
        play.setBackground(shade(blue));play.setTextColor(Color.WHITE);
        row(card,button("Previous",()->{if(ready())player.seekToPrevious();}),play,button("Next",()->{if(ready())player.seekToNextMediaItem();}));
        setContentView(root);root.requestApplyInsets();
        show(saved==null?(query.isEmpty()?0:1):saved.getInt("page",0));
        future=new MediaController.Builder(this,new SessionToken(this,new ComponentName(this,MusicService.class))).buildAsync();
        future.addListener(()->{
            if(isDestroyed()||isFinishing())return;
            try{
                player=future.get();
                player.addListener(new Player.Listener(){
                    @Override public void onEvents(Player p,Player.Events events){
                        refresh();
                        if(page==2&&events.contains(Player.EVENT_TIMELINE_CHANGED))show(2);
                    }
                    @Override public void onPlayerError(PlaybackException e){
                        say("Unable to play this recording. Check the connection or add the file again.");
                    }
                });
                refresh();if(page==2)show(2);
            }catch(Exception e){say("Player unavailable. Reopen Music to retry.");}
        },getMainExecutor());
    }
    private final Runnable ticker=new Runnable(){public void run(){refresh();main.postDelayed(this,350);}};
    @Override protected void onStart(){super.onStart();main.post(ticker);}
    @Override protected void onStop(){main.removeCallbacks(ticker);super.onStop();}
    @Override protected void onSaveInstanceState(Bundle b){super.onSaveInstanceState(b);b.putString("pending",pending);b.putString("query",query);b.putInt("page",page);}
    @Override protected void onDestroy(){cancelSelection();if(translator!=null)translator.close();epoch++;main.removeCallbacksAndMessages(null);io.shutdownNow();if(future!=null)MediaController.releaseFuture(future);super.onDestroy();}
    private void refresh(){
        MediaItem m=item();card.setVisibility(m==null?View.GONE:View.VISIBLE);
        String id=m==null?"":m.mediaId;
        if(!current.equals(id)){
            current=id;
            if(m!=null){
                bindCover(id);
                updateHeart();
            }
            if(page==3||page==2)show(page);
        }
        if(m==null)return;
        title.setText(m.mediaMetadata.title);String a=str(m.mediaMetadata.artist);
        credit.setText((a.isEmpty()?"":a+"  ·  ")+origin(m));
        long pos=player.getCurrentPosition(),duration=player.getDuration();
        if(!dragging){
            seek.setEnabled(duration>0&&player.isCurrentMediaItemSeekable());
            seek.setProgress(duration>0?(int)(pos*10000/duration):0);
            time.setText(SongRules.clock(pos)+" / "+SongRules.clock(duration));
        }
        play.setText(player.getPlaybackState()==Player.STATE_BUFFERING?"Loading…":player.getPlaybackState()==Player.STATE_ENDED?"Replay":player.getPlayWhenReady()?"Pause":"Play");
        if(page==3&&verses!=null)sync(pos);
    }
    private void bindCover(String id){
        Bitmap cached=covers.get(id);
        if(cached!=null){cover.setImageBitmap(cached);return;}
        cover.setImageResource(R.drawable.chibi_wink);
        if(!id.startsWith("content://")||io.isShutdown())return;
        io.execute(()->{
            try{
                Bitmap b=getContentResolver().loadThumbnail(Uri.parse(id),new android.util.Size(180,180),null);
                if(b!=null)main.post(()->{
                    if(!isDestroyed()){covers.put(id,b);if(current.equals(id))cover.setImageBitmap(b);}
                });
            }catch(Exception ignored){}
        });
    }
    private void updateHeart(){
        boolean liked=prefs.contains("liked:"+current);
        heart.setText(liked?"♥":"♡");
        heart.setContentDescription(liked?"Remove from favourites":"Add to favourites");
    }
    private void toggleFavourite(){
        MediaItem m=item();if(m==null)return;
        String key="liked:"+m.mediaId;
        if(prefs.contains(key))prefs.edit().remove(key).apply();
        else try{
            JSONObject info=new JSONObject().put("title",str(m.mediaMetadata.title)).put("artist",str(m.mediaMetadata.artist)).put("source",origin(m));
            prefs.edit().putString(key,info.toString()).apply();
        }catch(Exception e){return;}
        updateHeart();if(page==0)show(0);
    }
    private void details(){
        MediaItem m=item();if(m==null)return;
        String s=str(m.mediaMetadata.title)+"\n"+origin(m)+"\n"+SongRules.clock(player.getDuration());
        for(Tracks.Group g:player.getCurrentTracks().getGroups()){
            if(g.getType()!=C.TRACK_TYPE_AUDIO)continue;
            for(int i=0;i<g.length;i++)if(g.isTrackSelected(i)){
                Format f=g.getTrackFormat(i);
                if(f.sampleMimeType!=null)s+="\n"+f.sampleMimeType;
                if(f.bitrate>0)s+="  ·  "+f.bitrate/1000+" kbps";
                if(f.sampleRate>0)s+="\n"+f.sampleRate+" Hz";
                if(f.channelCount>0)s+="  ·  "+f.channelCount+" ch";
            }
        }
        if(m.mediaId.startsWith("https://"))s+="\n"+Uri.parse(m.mediaId).getHost();
        info("Playback details",s);
    }
    private void show(int index){
        cancelSelection();epoch++;page=index;body.removeAllViews();scroll.scrollTo(0,0);
        verses=null;highlight=-1;lines=Collections.emptyList();
        for(int i=0;i<sections.length;i++){
            Button t=(Button)tabs.getChildAt(i);
            t.setBackground(shade(i==page?blue:panel));t.setTextColor(i==page?Color.WHITE:ink);
        }
        switch(index){
            case 0:library();break;
            case 1:search();break;
            case 2:queue();break;
            case 3:lyrics();break;
        }
    }
    private void pick(){
        startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("audio/*")
            .addCategory(Intent.CATEGORY_OPENABLE).putExtra(Intent.EXTRA_ALLOW_MULTIPLE,true)
            .addFlags(Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION|Intent.FLAG_GRANT_READ_URI_PERMISSION),11);
    }
    private void addFile(Uri uri){
        if(uri==null||!"content".equals(uri.getScheme()))return;
        try{getContentResolver().takePersistableUriPermission(uri,Intent.FLAG_GRANT_READ_URI_PERMISSION);}
        catch(Exception ignored){say("Access may expire. Select this file again if needed.");}
        io.execute(()->{
            String name="",artist="";
            try(MediaMetadataRetriever tags=new MediaMetadataRetriever()){
                tags.setDataSource(this,uri);
                name=str(tags.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE));
                artist=str(tags.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST));
            }catch(Exception ignored){}
            if(name.isEmpty())try(android.database.Cursor c=getContentResolver().query(uri,new String[]{OpenableColumns.DISPLAY_NAME},null,null,null)){
                if(c!=null&&c.moveToFirst())name=str(c.getString(0));
            }catch(Exception ignored){}
            final String title=name.isEmpty()?"Audio file":name,credit=artist;
            main.post(()->{
                try{
                    JSONObject data=new JSONObject().put("title",title).put("artist",credit).put("added",System.currentTimeMillis());
                    prefs.edit().putString("file:"+uri,data.toString()).apply();
                    if(!isDestroyed()&&page==0)show(0);
                }catch(Exception ignored){}
            });
        });
    }
    private MediaItem song(String uri,String name,String artist,String source){
        Bundle extras=new Bundle();extras.putString("source",source);
        MediaMetadata data=new MediaMetadata.Builder().setTitle(name).setArtist(artist).setExtras(extras).build();
        return new MediaItem.Builder().setUri(uri).setMediaId(uri).setMediaMetadata(data).build();
    }
    private List<MediaItem> collection(){
        LinkedHashMap<String,MediaItem> tracks=new LinkedHashMap<>();
        Map<String,?> data=prefs.getAll();
        ArrayList<String> keys=new ArrayList<>();
        for(String key:data.keySet())if(key.startsWith("file:content://"))keys.add(key);
        Collections.sort(keys);
        for(String k:keys)try{
            JSONObject o=new JSONObject((String)data.get(k));String u=k.substring(5);
            tracks.put(u,song(u,o.getString("title"),o.optString("artist"),"My files"));
        }catch(Exception ignored){}
        try{
            JSONArray history=new JSONArray(getSharedPreferences("vd_options",0).getString("history","[]"));
            for(int i=0;i<history.length();i++){
                JSONObject o=history.optJSONObject(i);if(o==null)continue;
                String u=o.optString("uri"),n=o.optString("name");
                if(u.startsWith("content://")&&n.matches("(?i).+\\.(mp3|flac|opus|wav|ogg|m4a|aac|oga|webm|mka|aif|aiff)"))
                    tracks.putIfAbsent(u,song(u,n,"","Video Desk downloads"));
            }
        }catch(Exception ignored){}
        return new ArrayList<>(tracks.values());
    }
    private void start(List<MediaItem> songs,int at){
        if(!ready()){say("Player connecting. Try again shortly.");return;}
        player.setMediaItems(songs,at,0);player.prepare();player.play();
    }
    private void enqueue(MediaItem m){
        if(!ready())return;
        player.addMediaItem(m);say("Added to queue");
    }
    private void tile(String name,String by,Runnable click,String action,Runnable extra){
        LinearLayout r=box(true);r.setBackground(shade(panel));r.setPadding(dp(5),dp(6),dp(5),dp(6));
        LinearLayout desc=box(false);TextView n=text(name,16,ink);n.setMaxLines(3);n.setTypeface(Typeface.DEFAULT_BOLD);
        desc.addView(n);desc.addView(text(by,13,muted));flex(r,desc);
        desc.setOnClickListener(v->click.run());if(extra!=null)r.addView(button(action,extra));
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.bottomMargin=dp(7);body.addView(r,lp);
    }
    private void library(){
        List<MediaItem> songs=new ArrayList<>();
        LinearLayout heading=box(true);flex(heading,text(likedOnly?"Favourites":"On this device",20,ink));
        heading.addView(button(likedOnly?"All files":"♡ Favourites",()->{likedOnly=!likedOnly;show(0);}));
        body.addView(heading);
        if(likedOnly){
            for(Map.Entry<String,?> e:prefs.getAll().entrySet())if(e.getKey().startsWith("liked:")){
                String id=e.getKey().substring(6);
                if(id.startsWith("file:")){
                    String path=Uri.parse(id).getPath();
                    if(path==null||!path.startsWith(getCacheDir().getAbsolutePath()+"/track-")||path.contains("..")||!new File(path).isFile())continue;
                }else if(!id.startsWith("content://")&&!id.startsWith("https://upload.wikimedia.org/wikipedia/commons/"))continue;
                try{
                    JSONObject data=new JSONObject((String)e.getValue());
                    songs.add(song(id,data.getString("title"),data.optString("artist"),data.getString("source")));
                }catch(Exception ignored){}
            }
            songs.sort(Comparator.comparing(m->str(m.mediaMetadata.title),String.CASE_INSENSITIVE_ORDER));
            if(songs.isEmpty()){note("Tap the heart in the player to save a favourite. Online favourites still need a connection.");return;}
        }else songs.addAll(collection());
        if(songs.isEmpty()){
            note("Add audio files or play a recent Video Desk download. Your files stay in their original folders.");
            row(body,button("Add music",this::pick),button("Search online",()->show(1)));return;
        }
        row(body,button("Play all  ·  "+songs.size(),()->start(songs,0)),button("Shuffle",()->{
            ArrayList<MediaItem> copy=new ArrayList<>(songs);Collections.shuffle(copy);start(copy,0);
        }));
        for(MediaItem m:songs)trackTile(m);
    }
    private void trackTile(MediaItem m){
        String a=str(m.mediaMetadata.artist);
        tile(str(m.mediaMetadata.title),(a.isEmpty()?"":a+"  ·  ")+origin(m),()->start(Collections.singletonList(m),0),"•••",()->{
            boolean own=origin(m).equals("My files");
            boolean fav=page==0&&likedOnly;
            new AlertDialog.Builder(this).setTitle(m.mediaMetadata.title)
                .setItems(fav?new String[]{"Play","Add to queue","Remove from favourites"}:own?new String[]{"Play","Add to queue","Remove from My files"}:new String[]{"Play","Add to queue"},(d,i)->{
                    if(i==0)start(Collections.singletonList(m),0);
                    else if(i==1)enqueue(m);
                    else if(fav){prefs.edit().remove("liked:"+m.mediaId).apply();updateHeart();show(0);}
                    else{prefs.edit().remove("file:"+m.mediaId).apply();show(page);}
                }).show();
        });
    }
    private void queue(){
        if(!ready()||player.getMediaItemCount()==0){note("Your queue is empty. Choose music in Library or Search.");return;}
        row(body,button(player.getRepeatMode()==Player.REPEAT_MODE_OFF?"Repeat off":"Repeat all",()->{
            player.setRepeatMode(player.getRepeatMode()==Player.REPEAT_MODE_OFF?Player.REPEAT_MODE_ALL:Player.REPEAT_MODE_OFF);show(2);
        }),button("Stop & clear",()->{player.stop();player.clearMediaItems();show(2);}));
        for(int i=0;i<player.getMediaItemCount();i++){
            MediaItem m=player.getMediaItemAt(i);int k=i;
            tile((player.getCurrentMediaItemIndex()==i?"▶  ":"")+m.mediaMetadata.title,origin(m),
                ()->{player.seekTo(k,0);player.prepare();player.play();},"Remove",()->player.removeMediaItem(k));
        }
    }
    private EditText input(String hint,String value){
        EditText e=new EditText(this);e.setSingleLine();e.setHint(hint);e.setHintTextColor(muted);
        e.setTextColor(ink);e.setTextSize(16);e.setText(value);e.setBackground(shade(panel));
        e.setPadding(dp(12),dp(12),dp(12),dp(12));
        e.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(300)});return e;
    }
    private void listen(String term,String link,String choice){
        if(ready())player.pause();
        startActivity(new Intent(this,ListeningActivity.class).putExtra("term",term).putExtra("link",link).putExtra("choice",choice));
    }
    private NativeMusic selection;
    private AlertDialog progress;
    private void cancelSelection(){
        if(selection!=null)selection.cancel();
        selection=null;
        if(progress!=null)progress.dismiss();
        progress=null;
    }
    void recording(String name,String artist,long ms,String code,String link){
        Runnable playNow=()->resolve(new NativeMusic(name,artist,ms,code),false);
        tile(name,artist+"  ·  "+SongRules.clock(ms>0?ms:-1)+"  ·  Tap to play",playNow,"Play",playNow);
        row(body,button("More options",()->new AlertDialog.Builder(this).setTitle(name)
            .setItems(new String[]{"Open original listing","Spotify","JioSaavn","Gaana","Review audio & download","Preferred service"},(d,i)->{
                if(i==0)open(link);
                else if(i==4)match(name,artist,ms,code);
                else listen(name+" "+artist,link.startsWith("https://open.spotify.com/")&&i==1?link:"",i==5?"":Listening.SERVICES[i-1]);
            }).show()));
    }
    private void resolve(NativeMusic pick,boolean online){
        if(!ready()){say("Player connecting. Try again shortly.");return;}
        cancelSelection();selection=pick;
        List<MediaItem> files=collection();
        progress=new AlertDialog.Builder(this).setTitle(pick.title)
            .setMessage(online?"Finding and checking YouTube audio…":"Checking your music…")
            .setNegativeButton("Cancel",(d,i)->cancelSelection()).setOnCancelListener(d->cancelSelection()).show();
        io.execute(()->{
            String result=null;boolean failure=false;
            try{
                if(online)result=pick.fetch(getApplicationContext());
                else{
                    result=pick.local(getApplicationContext(),files);
                    if(result==null)result=pick.cached(getApplicationContext());
                }
            }catch(Exception e){failure=true;}
            String uri=result;boolean failed=failure;
            main.post(()->{
                if(selection!=pick||isDestroyed()||isFinishing())return;
                progress.dismiss();progress=null;selection=null;
                if(uri!=null){
                    MediaItem track=song(uri,pick.title,pick.artist,uri.startsWith("content:")?"On device":"YouTube · cached audio");
                    start(Collections.singletonList(track),0);
                    refresh();
                    if(prefs.getBoolean("autoLrc",false)&&!lyricFile(uri).exists())io.execute(()->{
                        try{
                            String raw=MusicSearch.lyrics(pick.title,pick.artist,pick.ms);
                            main.post(()->{if(!isDestroyed()&&uri.equals(current)&&!lyricFile(uri).exists()&&!raw.isEmpty())saveLyrics(uri,raw,"LRCLIB · automatic");});
                        }catch(Exception ignored){}
                    });
                }else if(!online){
                    CheckBox lyrics=new CheckBox(this);lyrics.setText("Find synced lyrics on LRCLIB automatically");
                    lyrics.setChecked(prefs.getBoolean("autoLrc",false));
                    new AlertDialog.Builder(this).setTitle("Play a matching recording?")
                        .setMessage("No matching file on this device. Search YouTube and cache audio for this song only if you have permission. Playback uses the matched audio.")
                        .setView(lyrics).setNegativeButton("Cancel",null)
                        .setPositiveButton("I have permission",(d,i)->{
                            prefs.edit().putBoolean("autoLrc",lyrics.isChecked()).apply();resolve(pick,true);
                        }).show();
                }else new AlertDialog.Builder(this).setTitle(failed?"Couldn’t load verified audio":"No close studio match")
                    .setMessage("Playback hasn’t changed. Review other versions or add your own file.")
                    .setNegativeButton("Close",null).setPositiveButton("Review versions",(d,i)->match(pick.title,pick.artist,pick.ms,pick.code)).show();
            });
        });
    }
    private void search(){
        EditText field=input("Song, artist or track link",query);body.addView(field);
        LinearLayout filters=box(true);body.addView(filters);
        for(String p:providers){
            CheckBox c=new CheckBox(this);c.setText(p);c.setTextSize(13);c.setTextColor(ink);c.setChecked(prefs.getBoolean(p,!p.endsWith("JP")));
            c.setButtonTintList(android.content.res.ColorStateList.valueOf(ink));
            c.setOnCheckedChangeListener((v,on)->prefs.edit().putBoolean(p,on).apply());flex(filters,c);
        }
        Button go=button("Search",()->{
            query=field.getText().toString().trim();
            if(query.length()<2){field.setError("Enter a song or artist");return;}
            getSystemService(android.view.inputmethod.InputMethodManager.class).hideSoftInputFromWindow(field.getWindowToken(),0);
            while(body.getChildCount()>3)body.removeViewAt(3);
            cancelSelection();int token=++epoch;
            if(query.equals("..")||query.equals(".")){field.setError("Enter a song title");return;}
            String link=Listening.direct(query);
            if(!link.isEmpty()&&!Listening.service(link).equals("Spotify")){
                row(body,button("Listen on "+Listening.service(link),()->listen("",link,Listening.service(link))));
                return;
            }
            if(!link.isEmpty()){
                field.setText(link);field.setSelection(0);
                TextView msg=text("Reading Spotify track…",15,muted);body.addView(msg);
                io.execute(()->{
                    try{
                        RecordingMatcher.Track ref=MainActivity.parseSpotifyEmbed(MusicSearch.get("https://open.spotify.com/embed/track/"+Uri.parse(link).getLastPathSegment()));
                        main.post(()->{if(token==epoch){
                            msg.setText("Spotify  ·  Track");
                            recording(ref.title,ref.artist,ref.durationMs,ref.isrc,link);
                            row(body,button("Other versions",()->results(ref.title+" "+ref.artist,token,ref)));
                        }});
                    }catch(Exception ex){main.post(()->{if(token==epoch){
                        msg.setText("Spotify metadata unavailable. Try manual matching.");
                        row(body,button("Open matching tools",()->{setResult(RESULT_OK,new Intent().putExtra("spotify",link));finish();}));
                    }});}
                });
            }else if(query.contains("://"))note("Use a full Spotify track, JioSaavn song or Gaana song URL.");
            else{results(query,token,null);row(body,button("Other services",()->listen(query,"","")));}
        });
        row(body,go);field.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH);
        field.setOnEditorActionListener((v,id,event)->{go.performClick();return true;});
        note("Enter a title or paste a Spotify, JioSaavn or Gaana song link. Tap a recording to play a matching file. Online matching is optional.");
        if(!query.isEmpty())field.setSelection(field.length());
    }
    private void match(String name,String artist,long duration,String code){
        if(getCallingActivity()==null){say("Open Music from Video Desk to use the downloader.");return;}
        setResult(RESULT_OK,new Intent().putExtra("title",name).putExtra("artist",artist).putExtra("duration",duration).putExtra("isrc",code));finish();
    }
    private void results(String term,int token,RecordingMatcher.Track ref){
        String q=term.toLowerCase(Locale.ROOT);
        int local=0;
        for(MediaItem m:collection()){
            String meta=(m.mediaMetadata.title+" "+m.mediaMetadata.artist).toLowerCase(Locale.ROOT);
            if(Arrays.stream(q.split("\\s+")).allMatch(meta::contains)){trackTile(m);local++;}
        }
        int requests=0;
        for(String p:providers)if(prefs.getBoolean(p,!p.endsWith("JP"))){
            requests++;TextView label=text(p+"  ·  Searching…",16,accent);body.addView(label);
            io.execute(()->{
                try{
                    List<MusicSearch.Hit> hits=MusicSearch.search(p,term);
                    main.post(()->{
                        if(epoch!=token)return;
                        label.setText(p+(hits.isEmpty()?"  ·  No results":"  ·  "+hits.size()+" found"));
                        if(hits.isEmpty())return;
                        body.addView(text(p.equals("Commons")?"Wikimedia Commons  ·  Audio":p+"  ·  Catalogue",17,ink));
                        if(ref!=null)hits.sort(Comparator.comparingInt((MusicSearch.Hit h)->Listening.rank(ref.title,ref.artist,ref.durationMs,h.title,h.artist,h.duration)).reversed());
                        for(MusicSearch.Hit h:hits){
                            if(!h.stream.isEmpty()){
                                MediaItem m=song(h.stream,h.title,"","Wikimedia Commons");
                                tile(h.title,"Commons  ·  Tap to play",()->start(Collections.singletonList(m),0),"•••",()->
                                    new AlertDialog.Builder(this).setItems(new String[]{"Add to queue","View source & licence"},(d,i)->{if(i==0)enqueue(m);else open(h.link);}).show());
                            }else{
                                recording(h.title,h.artist,h.duration,"",h.link);
                            }
                        }
                    });
                }catch(Exception e){main.post(()->{if(epoch==token)label.setText(p+"  ·  Unavailable. Retry later.");});}
            });
        }
        if(requests==0&&local==0)note("No matches on this device. Select an online service to search farther.");
    }
    private void open(String link){try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(link)));}catch(Exception e){say("Cannot open this link.");}}
    private File lyricFile(String id){return new File(getFilesDir(),UUID.nameUUIDFromBytes(id.getBytes(java.nio.charset.StandardCharsets.UTF_8))+".lrc");}
    private void translate(String id){
        if(translator!=null){say("Translation in progress");return;}
        String[] labels={"Detect automatically","English","Hindi","Japanese","Bengali","Spanish","French","German","Korean","Chinese","Tamil","Telugu","Marathi","Gujarati","Urdu","Russian"};
        String[] codes={"auto","en","hi","ja","bn","es","fr","de","ko","zh","ta","te","mr","gu","ur","ru"};
        LinearLayout form=box(false);
        Spinner from=new Spinner(this),to=new Spinner(this);
        from.setAdapter(new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,labels));
        to.setAdapter(new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,Arrays.copyOfRange(labels,1,labels.length)));
        to.setSelection(prefs.getInt("translationTarget",0));
        form.addView(text("Original",15,Color.WHITE));form.addView(from);
        form.addView(text("Translate into",15,Color.WHITE));form.addView(to);
        form.setBackgroundColor(0xff172943);form.setPadding(dp(16),dp(8),dp(16),dp(8));
        new AlertDialog.Builder(this).setTitle("Translate lyrics").setView(form)
            .setMessage("Translation runs on this device. First use downloads language models and may use mobile data. Machine translations can contain errors.")
            .setNegativeButton("Cancel",null).setPositiveButton("Translate",(d,k)->{
                if(!id.equals(current)||lines.isEmpty())return;
                int target=to.getSelectedItemPosition();
                prefs.edit().putInt("translationTarget",target).apply();
                AlertDialog status=new AlertDialog.Builder(this).setTitle("On-device translation").setMessage("Starting…")
                    .setNegativeButton("Cancel",(a,i)->{if(translator!=null)translator.close();translator=null;}).setCancelable(false).show();
                String label="Auto · "+labels[target+1];
                translator=new LineTranslator(lines,codes[target+1],status::setMessage,raw->{
                    translator=null;
                    if(raw.isEmpty()){status.getButton(-2).setText("Close");return;}
                    status.dismiss();
                    if(!current.equals(id)){say("Track changed. Translation discarded.");return;}
                    saveLyrics(id,raw,label);
                });
                translator.start(codes[from.getSelectedItemPosition()]);
            }).show();
    }
    private void lyrics(){
        MediaItem m=item();
        if(m==null){note("Play a recording to view its lyrics.");return;}
        String id=m.mediaId;
        row(body,button("Find lyrics",()->lookup(m)),button("Import LRC",()->{
            pending=id;startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"),12);
        }));
        String raw="";
        File file=lyricFile(id);
        if(file.exists())try{raw=MusicSearch.read(new FileInputStream(file),524288);}catch(Exception ignored){}
        lines=SongRules.parse(raw);
        if(lines.isEmpty()){note("Import a timed .lrc or plain text file. Find lyrics lets you check the song and artist before sending them to LRCLIB.");return;}
        String original=raw;
        List<SongRules.Line> translation=Collections.emptyList();
        File translated=lyricFile("translation:"+id);
        if(translated.exists())try{translation=SongRules.parse(MusicSearch.read(new FileInputStream(translated),524288));}catch(Exception ignored){}
        shift=prefs.getInt("shift:"+id,0);
        offset=text("",13,accent);offset.setGravity(Gravity.CENTER);
        if(lines.get(0).ms>=0){
            adjust(0);row(body,button("− 0.2 s",()->adjust(-200)),offset,button("+ 0.2 s",()->adjust(200)));
        }
        Button tools=button(prefs.getString("lyrics:"+id,"File")+"  ·  Timing & translation",()->
            new AlertDialog.Builder(this).setItems(new String[]{"Reset timing","Export original lyrics","Remove saved lyrics","Import translation (.lrc or .txt)","Remove translation"},(d,i)->{
                if(i==0)adjust(-shift);
                else if(i==1){exportText=original;startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT).setType("text/plain").putExtra(Intent.EXTRA_TITLE,lines.get(0).ms<0?"lyrics.txt":"lyrics.lrc"),13);}
                else if(i==3){
                    pending=id;startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"),14);
                }else if(i==4){translated.delete();show(3);}
                else if(file.delete()){translated.delete();prefs.edit().remove("lyrics:"+id).remove("shift:"+id).apply();show(3);}
            }).show());
        row(body,tools,button("Translate",()->translate(id)));
        String mode=prefs.getString("translation:"+id,"");
        if(!translation.isEmpty()&&mode.startsWith("Auto")){
            LinearLayout attribution=box(true);flex(attribution,text(mode,12,muted));
            ImageView logo=new ImageView(this);logo.setContentDescription("Powered by Google Translate");
            try(InputStream input=getAssets().open("translation.png")){logo.setImageBitmap(BitmapFactory.decodeStream(input));}catch(IOException ignored){}
            logo.setBackgroundColor(0xff172943);
            attribution.addView(logo,new LinearLayout.LayoutParams(dp(154),dp(28)));
            body.addView(attribution);
        }
        verses=box(false);body.addView(verses);
        int lineNumber=0;
        for(SongRules.Line l:lines){
            TextView t=text(l.text,19,l.ms<0?ink:muted);t.setPadding(dp(8),dp(10),dp(8),dp(10));
            if(l.ms>=0)t.setOnClickListener(v->{if(ready()&&id.equals(current))player.seekTo(Math.max(0,l.ms-shift));});
            String other=SongRules.translation(translation,lineNumber++,l.ms);
            if(!other.isEmpty()){
                android.text.SpannableString pair=new android.text.SpannableString(l.text+"\n"+other);
                pair.setSpan(new android.text.style.RelativeSizeSpan(.78f),l.text.length()+1,pair.length(),0);
                pair.setSpan(new android.text.style.StyleSpan(Typeface.NORMAL),l.text.length()+1,pair.length(),0);
                t.setText(pair);
            }
            t.setOnLongClickListener(v->{
                Intent process=new Intent(Intent.ACTION_PROCESS_TEXT).setType("text/plain")
                    .putExtra(Intent.EXTRA_PROCESS_TEXT,l.text).putExtra(Intent.EXTRA_PROCESS_TEXT_READONLY,true);
                try{startActivity(Intent.createChooser(process,"Translate or process this line"));}
                catch(Exception e){say("No compatible translation app installed.");}return true;
            });
            verses.addView(t);
        }
        verses.setPadding(0,0,0,dp(120));
    }
    private void adjust(int delta){
        shift=Math.max(-30000,Math.min(30000,shift+delta));
        offset.setText(String.format(Locale.ROOT,"%+.1f s",shift/1000f));
        if(delta!=0)prefs.edit().putInt("shift:"+current,shift).apply();
    }
    private void sync(long pos){
        if(verses.getHeight()==0)return;
        int next=SongRules.current(lines,pos+shift);
        if(next==highlight)return;
        if(highlight>=0)((TextView)verses.getChildAt(highlight)).setTextColor(muted);
        highlight=next;
        if(next>=0){
            TextView t=(TextView)verses.getChildAt(next);t.setTextColor(accent);
            scroll.smoothScrollTo(0,Math.max(0,verses.getTop()+t.getTop()-scroll.getHeight()/3));
        }
    }
    private void lookup(MediaItem m){
        LinearLayout form=box(false);form.setPadding(dp(15),dp(8),dp(15),dp(8));
        EditText name=input("Title",str(m.mediaMetadata.title).replaceFirst("(?i)\\.(m4a|mp3|ogg|opus|wav|flac|aac)$",""));
        EditText artist=input("Artist",str(m.mediaMetadata.artist));
        form.addView(name);form.addView(artist);
        int token=epoch;
        new AlertDialog.Builder(this).setTitle("Search LRCLIB").setView(form)
            .setMessage("Send this title and artist to LRCLIB. Only matching titles and artists within two seconds qualify.")
            .setNegativeButton("Cancel",null).setPositiveButton("Search",(d,i)->{
                if(!ready()||token!=epoch)return;
                String a=artist.getText().toString().trim(),t=name.getText().toString().trim();
                long ms=player.getDuration();
                if(a.isEmpty()||t.isEmpty()||ms<=0){say("Enter title and artist and wait for playback duration.");return;}
                say("Looking for matching lyrics…");
                io.execute(()->{
                    try{
                        String result=MusicSearch.lyrics(t,a,ms);
                        main.post(()->{if(token==epoch){
                            if(result.isEmpty())say("No close match. Try importing an LRC file.");
                            else saveLyrics(m.mediaId,result,"LRCLIB");
                        }});
                    }catch(Exception ex){main.post(()->{if(token==epoch)say("Lyrics service unavailable. Try again later.");});}
                });
            }).show();
    }
    private void saveLyrics(String id,String raw,String label){
        if(isDestroyed()||id.isEmpty()||!id.equals(current))return;
        if(raw.indexOf('\0')>=0||SongRules.parse(raw).isEmpty()){say("No readable lyrics found.");return;}
        boolean secondary="Translation".equals(label)||label.startsWith("Auto");
        File dest=lyricFile(secondary?"translation:"+id:id);
        Runnable save=()->{
            android.util.AtomicFile out=new android.util.AtomicFile(dest);FileOutputStream stream=null;
            try{
                stream=out.startWrite();stream.write(raw.getBytes("UTF-8"));out.finishWrite(stream);
                if(!secondary)lyricFile("translation:"+id).delete();
                if(secondary)prefs.edit().putString("translation:"+id,label).apply();
                if(!secondary)prefs.edit().putString("lyrics:"+id,label).remove("shift:"+id).apply();
                if(id.equals(current)&&(page==3||!label.equals("LRCLIB · automatic")))show(3);
            }catch(Exception e){out.failWrite(stream);say("Could not save lyrics.");}
        };
        if(dest.exists())new AlertDialog.Builder(this).setTitle(secondary?"Replace translation?":"Replace lyrics, translation and timing?")
            .setPositiveButton("Replace",(d,i)->save.run()).setNegativeButton("Cancel",null).show();
        else save.run();
    }
    @Override protected void onActivityResult(int r,int c,Intent data){
        super.onActivityResult(r,c,data);if(c!=RESULT_OK||data==null)return;
        Uri uri=data.getData();
        if(r==11){
            show(0);ClipData clip=data.getClipData();
            if(clip==null)addFile(uri);
            else for(int i=0;i<clip.getItemCount();i++)addFile(clip.getItemAt(i).getUri());
        }else if(uri!=null&&"content".equals(uri.getScheme())){
            String id=pending,copy=exportText;
            io.execute(()->{
                try{
                    if(r==12||r==14){
                        String raw=MusicSearch.read(getContentResolver().openInputStream(uri),524288);
                        main.post(()->saveLyrics(id,raw,r==14?"Translation":"Imported"));
                    }else if(r==13&&!copy.isEmpty()){
                        try(OutputStream out=getContentResolver().openOutputStream(uri,"wt")){out.write(copy.getBytes("UTF-8"));}
                        main.post(()->say("Lyrics exported"));
                    }
                }catch(Exception e){main.post(()->say("Unable to read or write lyrics. Use UTF-8 text under 512 KB."));}
            });
        }
    }
}
