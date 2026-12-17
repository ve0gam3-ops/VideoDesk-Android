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
    private Typeface face,script;
    private LinearLayout header,bar;
    private GradientDrawable glow;
    private final Map<String,List<MusicSearch.Hit>> searches=new LinkedHashMap<String,List<MusicSearch.Hit>>(16,.75f,true){
        protected boolean removeEldestEntry(Map.Entry<String,List<MusicSearch.Hit>> e){return size()>24;}
    };
    private synchronized List<MusicSearch.Hit> lookupCache(String key){
        List<MusicSearch.Hit> found=searches.get(key);
        return found==null?null:new ArrayList<>(found);
    }
    private synchronized void rememberResults(String key,List<MusicSearch.Hit> hits){
        if(!hits.isEmpty())searches.put(key,new ArrayList<>(hits));
    }
    private TextView heading;
    private Button[] nav=new Button[3];
    private ProgressBar progressLine;
    private Button bigPlay,bigHeart,badge;
    private ImageView art;
    private Runnable sleep;
    private int backTo=4;
    private String category="All";
    private final Map<String,String> pictures=new HashMap<>();


    private GradientDrawable border(int fill,int edge){
        GradientDrawable d=shade(fill);d.setCornerRadius(dp(32));d.setStroke(dp(1),edge);return d;
    }
    private Button action(String label,String glyph,Runnable run){
        Button b=button(glyph,run);b.setContentDescription(label);b.setTypeface(Typeface.DEFAULT);
        b.setTextSize(22);b.setBackgroundColor(Color.TRANSPARENT);b.setMinWidth(dp(44));return b;
    }
    private void screen(int index){
        if(index==6&&item()==null){show(0);return;}
        if(index==6&&page!=6&&page!=2&&page!=3)backTo=page;
        show(index);
    }
    @Override public void onBackPressed(){
        if(page==4)finish();
        else if(page==6)show(backTo);
        else if(page==2||page==3)screen(6);
        else if(page>=7)show(5);
        else show(4);
    }
    private void switchRow(String name,String key,boolean initial,Runnable refresh){
        LinearLayout r=box(true);r.setBackground(shade(panel));r.setPadding(dp(8),dp(10),dp(8),dp(10));
        if(page==7){
            TextView logo=text(name.substring(0,1),16,Color.WHITE);
            logo.setBackground(border(0xff000000|Color.HSVToColor(new float[]{Math.abs(name.hashCode()%360),.74f,.73f}),0));
            logo.setGravity(Gravity.CENTER);r.addView(logo,new LinearLayout.LayoutParams(dp(34),dp(34)));
            LinearLayout label=box(false);label.addView(text(name,17,ink));
            String kind=key.startsWith("web:")?"Open service search":name.equals("Spotify")?"Track links and service search":name.equals("YouTube")?"Search and matching":(name.equals("Commons")||name.equals("Audius"))?"Direct audio":name.equals("LRCLIB")?"Synced lyrics":name.equals("Gaana")||name.equals("Saavn")?"Search and service player":"Catalogue";
            label.addView(text(kind,12,muted));flex(r,label);
        }else flex(r,text(name,17,ink));Switch sw=new Switch(this);sw.setContentDescription(name);
        sw.setChecked(prefs.getBoolean(key,initial));
        sw.setTrackDrawable(border(accent,0));GradientDrawable knob=border(bg,0);knob.setSize(dp(24),dp(24));sw.setThumbDrawable(new android.graphics.drawable.InsetDrawable(knob,dp(3)));sw.setSwitchMinWidth(dp(54));sw.setSplitTrack(false);sw.setTrackTintList(new android.content.res.ColorStateList(new int[][]{{android.R.attr.state_checked},{}},new int[]{accent,0x554f5562}));
        sw.setThumbTintList(android.content.res.ColorStateList.valueOf(bg));sw.setMinHeight(dp(42));
        sw.setOnCheckedChangeListener((v,on)->{prefs.edit().putBoolean(key,on).apply();refresh.run();});
        r.addView(sw);r.setOnClickListener(v->sw.toggle());LinearLayout.LayoutParams params=new LinearLayout.LayoutParams(-1,-2);params.bottomMargin=dp(5);body.addView(r,params);
    }
    private void settings(){
        tile("Extensions","Choose music and lyrics sources",()->show(7),"›",()->show(7));
        tile("Playback Preferences","Queue, lyrics and equalizer",()->show(8),"›",()->show(8));
        tile("Download Preferences","Music cache and audio quality",()->show(9),"›",()->show(9));
        tile("My files","Add music from your device",this::pick,"＋",this::pick);
        note("Video Desk  ·  2.1.0");
    }
    private static final String[][] webSources={
        {"SoundCloud","https://soundcloud.com/search/sounds?q="},
        {"Bandcamp","https://bandcamp.com/search?item_type=t&q="},
        {"Genius","https://genius.com/search?q="},
        {"Last.fm","https://www.last.fm/search/tracks?q="},
        {"ListenBrainz","https://listenbrainz.org/search/?search_type=recording&search_term="},
        {"Amazon Music","https://music.amazon.in/search/"},
        {"Tidal","https://listen.tidal.com/search?q="},
        {"Qobuz","https://www.qobuz.com/search?q="}
    };
    private boolean repositories;
    private void soundbound(String link){
        Intent launch=new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setPackage("in.shabinder.soundbound");
        if(!link.isEmpty())launch=new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,link).setPackage("in.shabinder.soundbound");
        try{startActivity(launch);if(ready())player.pause();}
        catch(ActivityNotFoundException e){info("SoundBound unavailable","Install SoundBound separately to use its own provider repository.");}
    }
    private void sources(){
        Button repos=button("Repositories",()->{repositories=true;show(7);});
        Button extensions=button("Extensions",()->{repositories=false;show(7);});
        (repositories?repos:extensions).setTextColor(accent);
        Button active=repositories?repos:extensions;
        for(Button tab:new Button[]{repos,extensions}){
            tab.setBackgroundColor(Color.TRANSPARENT);tab.setTextColor(tab==active?ink:muted);
            tab.setTextSize(16);
        }
        row(body,repos,extensions);
        LinearLayout indicator=box(true);
        for(int i=0;i<2;i++){
            View line=new View(this);line.setBackgroundColor((i==0)==repositories?blue:Color.TRANSPARENT);
            LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,dp(3),1);p.setMargins(dp(20),0,dp(20),dp(12));indicator.addView(line,p);
        }
        body.addView(indicator);
        if(repositories){
            tile("Video Desk","Built-in sources",()->{repositories=false;show(7);},"›",()->{repositories=false;show(7);});
            tile("SoundBound","External app  ·  34 catalogue entries",()->soundbound(""),"Open",()->soundbound(""));
            note("The following entries belong to SoundBound 0.40.81 sources. Open SoundBound to manage them there.");
            for(String name:"Spotify|YouTube|Saavn|Gaana|Navidrome|Plex|SoundCloud|Deezer|Jellyfin|Slskd|Apple Music|Qobuz|Tidal|Amazon Music|Monochrome|Bandcamp|Audius|Jamendo|Netease Lyrics|Genius|ListenBrainz|Kuwo Lyrics|TTML Lyrics|Shazam|KuGou Lyrics|Odesli|Musixmatch|QQ Music Lyrics|Google Translate|Last.fm|AcoustID|Discord Presence|LRCLIB|PetitLyrics".split("[|]"))body.addView(text(name,16,muted));
            return;
        }
        
        switchRow("Spotify","paired",true,()->show(7));
        switchRow("YouTube","paired",true,()->show(7));

        for(String p:providers)if(!p.equals("YouTube"))switchRow(p,"enabled:"+p,true,()->{});
        switchRow("LRCLIB","lrclib",true,()->{});
        body.addView(text("Service searches",18,ink));
        note("These shortcuts open a provider page when tapped. No search text is sent to these services in the background.");
        for(String[] service:webSources)switchRow(service[0],"web:"+service[0],false,()->show(7));
        note("Spotify links and YouTube matching switch together. Saavn and Gaana use service players. Apple and Deezer provide catalogue results.");
    }
    private void preferences(){
        if(page==8){
            tile("Automatic translation",prefs.getBoolean("autoTranslate",false)?targetLabels[1+prefs.getInt("autoTarget",0)]:"Off",this::configureAutomatic,"›",this::configureAutomatic);
            switchRow("Find lyrics on LRCLIB","autoLrc",false,()->{});
            tile("Clear remembered permissions","Ask again before caching matched audio",()->{
                SharedPreferences.Editor e=prefs.edit();
                for(String k:prefs.getAll().keySet())if(k.startsWith("permission:"))e.remove(k);
                e.apply();say("Permissions cleared");
            },"",null);
            switchRow("Repeat queue","repeat",false,()->{if(ready())player.setRepeatMode(prefs.getBoolean("repeat",false)?Player.REPEAT_MODE_ALL:Player.REPEAT_MODE_OFF);});
            tile("Equalizer","System audio effects",this::equalizer,"›",this::equalizer);
            tile("Sleep timer",sleep==null?"Off":"Active while Music is open",this::timer,"›",this::timer);
        }else{
            switchRow("Cache on Wi-Fi only","wifi",false,()->{});
            switchRow("Prefer smaller audio files","small",false,()->{});
            note("Applies to new YouTube matches. Cached songs can be removed by Android. Save a copy from the player to keep it in Music.");
            row(body,button("Open downloader",this::finish));
        }
    }
    private void equalizer(){
        try{startActivity(new Intent(android.media.audiofx.AudioEffect.ACTION_DISPLAY_AUDIO_EFFECT_CONTROL_PANEL)
            .putExtra(android.media.audiofx.AudioEffect.EXTRA_PACKAGE_NAME,getPackageName())
            .putExtra(android.media.audiofx.AudioEffect.EXTRA_AUDIO_SESSION,0));}
        catch(Exception e){say("No system equalizer available.");}
    }
    private void timer(){
        new AlertDialog.Builder(this).setTitle("Sleep timer").setItems(new String[]{"Off","15 minutes","30 minutes","60 minutes"},(d,i)->{
            if(sleep!=null)main.removeCallbacks(sleep);sleep=null;
            if(i>0){sleep=()->{if(ready())player.pause();sleep=null;};main.postDelayed(sleep,new int[]{0,15,30,60}[i]*60000L);}
            if(page==8)show(8);
        }).show();
    }
    private void remember(MediaItem m){
        if(m==null)return;
        try{
            JSONArray next=new JSONArray().put(snapshot(m)),old=new JSONArray(prefs.getString("recent","[]"));
            for(int i=0;i<old.length()&&next.length()<30;i++)if(!old.getJSONObject(i).getString("id").equals(m.mediaId))next.put(old.get(i));
            prefs.edit().putString("recent",next.toString()).apply();
        }catch(Exception ignored){}
    }
    private JSONObject snapshot(MediaItem m)throws Exception{
        return new JSONObject().put("id",m.mediaId).put("title",str(m.mediaMetadata.title)).put("artist",str(m.mediaMetadata.artist)).put("source",origin(m));
    }
    private List<MediaItem> stored(String key){
        List<MediaItem> out=new ArrayList<>();
        try{
            JSONArray a=new JSONArray(prefs.getString(key,"[]"));
            for(int i=0;i<a.length();i++){
                JSONObject x=a.getJSONObject(i);String id=x.getString("id");
                if(id.startsWith("file:")&&!new File(Uri.parse(id).getPath()).exists())continue;
                out.add(song(id,x.getString("title"),x.optString("artist"),x.optString("source")));
            }
        }catch(Exception ignored){}
        return out;
    }
    private void playlist(MediaItem m){
        EditText field=input("Playlist name","");
        List<String> names=new ArrayList<>();
        for(String k:prefs.getAll().keySet())if(k.startsWith("mix:"))names.add(k.substring(4));
        new AlertDialog.Builder(this).setTitle("Add to playlist").setView(field)
            .setItems(names.toArray(new String[0]),(d,i)->addMix(m,names.get(i)))
            .setPositiveButton("Create",(d,i)->addMix(m,field.getText().toString().trim())).setNegativeButton("Cancel",null).show();
    }
    private void addMix(MediaItem m,String name){
        if(name.isEmpty()||m==null)return;
        try{
            String key="mix:"+name;
            JSONArray a=new JSONArray(prefs.getString(key,"[]"));
            for(int i=0;i<a.length();i++)if(a.getJSONObject(i).getString("id").equals(m.mediaId)){say("Already in "+name);return;}
            prefs.edit().putString(key,a.put(snapshot(m)).toString()).apply();say("Added to "+name);
        }catch(Exception e){say("Could not save playlist");}
    }
    private void home(){
        tile("Search music","Songs, artists or a track link",()->show(1),"⌕",()->show(1));
        List<MediaItem> recent=stored("recent"),all=collection();
        if(!recent.isEmpty()){
            body.addView(text("Recently Played",20,ink));
            for(MediaItem m:recent.subList(0,Math.min(4,recent.size())))trackTile(m);
        }
        if(!all.isEmpty()){
            body.addView(text("Made for you",20,ink));
            Set<String> artists=new HashSet<>();
            for(MediaItem m:recent)if(!str(m.mediaMetadata.artist).isEmpty())artists.add(str(m.mediaMetadata.artist));
            Collections.shuffle(all,new Random(System.currentTimeMillis()/86400000));
            all.sort(Comparator.comparingInt(m->artists.contains(str(m.mediaMetadata.artist))?0:1));
            tile("Daily mix",all.size()+" tracks from your library",()->start(all,0),"▶",()->start(all,0));
        }else row(body,button("＋ Add files",this::pick));row(body,button("Library",()->show(0)));
        mixes();
    }
    private void mixes(){
        boolean first=true;
        for(String k:new TreeSet<>(prefs.getAll().keySet()))if(k.startsWith("mix:")){
            if(first)body.addView(text("Playlists",20,ink));first=false;
            List<MediaItem> items=stored(k);
            tile(k.substring(4),items.size()+" tracks",()->{if(!items.isEmpty())start(items,0);else say("Files unavailable");},"•••",()->
                new AlertDialog.Builder(this).setTitle("Delete playlist?").setMessage("Your audio files will stay on this device.")
                    .setPositiveButton("Delete",(d,i)->{prefs.edit().remove(k).apply();show(page);}).setNegativeButton("Cancel",null).show());
        }
    }
    private void full(){
        MediaItem m=item();if(m==null){note("Choose a song to play.");return;}
        int side=Math.max(dp(114),Math.min(getResources().getDisplayMetrics().widthPixels*81/100,getResources().getDisplayMetrics().heightPixels-dp(490)));
        art=new ImageView(this);art.setScaleType(ImageView.ScaleType.CENTER_CROP);art.setBackground(shade(panel));art.setClipToOutline(true);
        art.setImageDrawable(cover.getDrawable());art.setOnClickListener(v->show(3));
        LinearLayout.LayoutParams square=new LinearLayout.LayoutParams(side,side);square.gravity=Gravity.CENTER_HORIZONTAL;body.addView(art,square);
        body.post(()->{
            if(page!=6||art==null||art.getParent()!=body||scroll.getHeight()<=0)return;
            int available=scroll.getHeight()-body.getPaddingTop()-body.getPaddingBottom()-dp(3);
            for(int i=0;i<body.getChildCount();i++){
                View row=body.getChildAt(i);
                if(row!=art)available-=row.getMeasuredHeight();
            }
            int size=Math.max(dp(112),Math.min(available,Math.round(scroll.getWidth()*.87f)));
            LinearLayout.LayoutParams frame=(LinearLayout.LayoutParams)art.getLayoutParams();
            frame.width=size;frame.height=size;art.setLayoutParams(frame);
        });
        LinearLayout actions=box(true);actions.setGravity(Gravity.CENTER);
        actions.addView(action("Add to playlist","☷⁺",()->playlist(m)));actions.addView(action("Sleep timer","☾",this::timer));
        actions.addView(action("Lyrics","♫",()->show(3)));actions.addView(action("Equalizer","▥",this::equalizer));body.addView(actions);
        View divider=new View(this){
            final Paint edge=new Paint(Paint.ANTI_ALIAS_FLAG);
            @Override protected void onDraw(Canvas c){
                edge.setColor(blue);edge.setStrokeWidth(dp(1));float l=getWidth()*.095f,r=getWidth()-l,y=dp(11);
                c.drawLine(l,y,r,y,edge);c.drawLine(l,y,l+dp(30),0,edge);c.drawLine(r,y,r-dp(30),0,edge);
            }
        };body.addView(divider,new LinearLayout.LayoutParams(-1,dp(25)));
        LinearLayout name=box(true);TextView nameText=text(str(m.mediaMetadata.title),23,ink);nameText.setSingleLine();nameText.setEllipsize(android.text.TextUtils.TruncateAt.END);flex(name,nameText);
        name.addView(action("Share","↗",()->startActivity(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,m.mediaMetadata.title+" · "+m.mediaMetadata.artist),"Share song"))));
        bigHeart=action("Favourite",heart.getText().toString(),this::toggleFavourite);name.addView(bigHeart);body.addView(name);
        LinearLayout artist=box(true);flex(artist,text(str(m.mediaMetadata.artist).isEmpty()?origin(m):str(m.mediaMetadata.artist),15,muted));
        badge=button("Audio",this::details);badge.setBackground(border(0xff101010,0xff333333));badge.setTextSize(12);badge.setMinHeight(dp(26));badge.setMinimumHeight(dp(26));artist.addView(badge);body.addView(artist);
        ((ViewGroup)bar.getParent()).removeView(bar);body.addView(bar);
        bigPlay=action("Play or pause","▶",()->play.performClick());bigPlay.setBackground(border(0,accent));bigPlay.setMinHeight(dp(66));bigPlay.setMinimumHeight(dp(66));
        row(body,action("Repeat","↻",()->{player.setRepeatMode((player.getRepeatMode()+1)%3);say(new String[]{"Repeat off","Repeat one","Repeat all"}[player.getRepeatMode()]);}),
            action("Previous","Ⅰ◀",()->player.seekToPrevious()),bigPlay,action("Next","▶Ⅰ",()->player.seekToNextMediaItem()),
            action("Shuffle","⤨",()->{player.setShuffleModeEnabled(!player.getShuffleModeEnabled());say(player.getShuffleModeEnabled()?"Shuffle on":"Shuffle off");}));
        LinearLayout foot=box(true);foot.setPadding(0,dp(8),0,0);
        Button queueButton=action("Queue","☷",()->show(2));queueButton.setBackground(border(0,blue));foot.addView(queueButton);Button lib=button("Go to library",()->show(0));lib.setBackground(border(0,blue));LinearLayout.LayoutParams center=new LinearLayout.LayoutParams(0,dp(44),1);
        center.setMargins(dp(24),0,dp(24),0);foot.addView(lib,center);
        Button saveButton=action("Download","↓",()->saveTrack(m));saveButton.setBackground(border(0,blue));foot.addView(saveButton);body.addView(foot);
    }
    private void saveTrack(MediaItem m){
        if(!m.mediaId.startsWith("file:")){
            if(m.mediaId.startsWith("content:"))say("Already on this device");
            else if(m.mediaId.startsWith("https://api.audius.co/"))say("Streaming only. Open the artist page for download options.");
            else if(m.mediaId.startsWith("https://upload.wikimedia.org/"))open(m.mediaId);
            return;
        }
        File f=new File(Uri.parse(m.mediaId).getPath());String title=str(m.mediaMetadata.title);
        io.execute(()->{
            ContentResolver cr=getContentResolver();Uri dest=null;
            try{
                byte[] bytes=new byte[12];try(FileInputStream s=new FileInputStream(f)){if(s.read(bytes)!=12)throw new IOException();}
                boolean mp4=bytes[4]=='f'&&bytes[5]=='t'&&bytes[6]=='y'&&bytes[7]=='p';
                ContentValues v=new ContentValues();v.put("_display_name",title.replaceAll("[/\\\\]","_")+(mp4?".m4a":".webm"));
                v.put("relative_path","Music/Video Desk");v.put("mime_type",mp4?"audio/mp4":"audio/webm");v.put("is_pending",1);
                dest=cr.insert(android.provider.MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,v);
                if(dest==null)throw new IOException();
                try(InputStream in=new FileInputStream(f);OutputStream out=cr.openOutputStream(dest)){byte[] b=new byte[65536];for(int n;(n=in.read(b))>0;)out.write(b,0,n);}
                v.clear();v.put("is_pending",0);cr.update(dest,v,null,null);
                prefs.edit().putString("file:"+dest,snapshot(m).put("source","My files").toString()).apply();
                main.post(()->say("Saved to Music / Video Desk"));
            }catch(Exception e){if(dest!=null)try{cr.delete(dest,null,null);}catch(Exception ignored){}main.post(()->say("Unable to save this recording"));}
        });
    }

    private int ink=0xfff5f6ff,muted=0xffbbbbcc,accent=0xff689cff,panel=0xff090e18,bg=0xff000000,blue=0xff4388ff;
    private final Handler main=new Handler(Looper.getMainLooper());
    private final ExecutorService io=Executors.newFixedThreadPool(4);
    private ListenableFuture<MediaController> future;
    private MediaController player;
    private SharedPreferences prefs;
    private LinearLayout body,tabs,verses,card;
    private ScrollView scroll;
    private TextView title,credit,time,elapsedTotal,offset;
    private Button play,heart;
    private ImageView cover;
    private LineTranslator translator;
    private boolean likedOnly;
    private final android.util.LruCache<String,Bitmap> covers=new android.util.LruCache<>(12);
    private SeekBar seek;
    private int page=-1,highlight=-1,shift;private volatile int epoch;
    private boolean dragging;
    private String current="",pending="",query="",exportText="";
    private List<SongRules.Line> lines=Collections.emptyList();
    private final String[] sections={"Library","Search","Queue","Lyrics","Music","Settings","Player","Sources","Playback","Download"};
    private final String[] providers={"YouTube","Saavn","Gaana","Deezer","Audius","Apple IN","Apple JP","Commons"};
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
        t.setTypeface(face);if(size>=18)t.getPaint().setFakeBoldText(true);
        return t;
    }
    private Button button(String label,Runnable action){
        Button b=new Button(this);b.setTypeface(face);b.setAllCaps(false);b.setText(label);b.setTextSize(14);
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
        try{face=new Typeface.Builder(getAssets(),"Montserrat.ttf").setFontVariationSettings("'wght' 500").setWeight(500).build();script=Typeface.createFromAsset(getAssets(),"Caveat.ttf");}
        catch(Exception e){face=Typeface.DEFAULT;script=Typeface.create("cursive",Typeface.NORMAL);}
        if(saved!=null){pending=saved.getString("pending","");query=saved.getString("query","");}
        else query=str(getIntent().getStringExtra("spotify"));
        LinearLayout root=box(false);glow=new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{0xff2158a4,0xff0f2546,Color.BLACK});
        glow.setGradientType(GradientDrawable.RADIAL_GRADIENT);glow.setGradientRadius(dp(344));glow.setGradientCenter(0,0);root.setBackground(glow);
        if(Build.VERSION.SDK_INT>=30)getWindow().setDecorFitsSystemWindows(false);
        root.setOnApplyWindowInsetsListener((v,w)->{
            if(Build.VERSION.SDK_INT>=30){
                android.graphics.Insets i=w.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.ime()|WindowInsets.Type.displayCutout());
                v.setPadding(dp(12)+i.left,i.top+dp(4),dp(12)+i.right,i.bottom+dp(4));
            }else v.setPadding(dp(12),dp(6),dp(12),dp(6));
            return w;
        });
        header=box(true);header.addView(action("Back","←",this::onBackPressed));
        heading=text("",42,ink);heading.setTypeface(script,Typeface.BOLD);flex(header,heading);
        header.addView(action("Search","⌕",()->show(1)));root.addView(header);
        tabs=box(true);
        nav[0]=action("Home","⌂",()->show(4));nav[1]=action("Now playing","♫",()->screen(6));nav[2]=action("Settings","⚙",()->show(5));
        for(Button n:nav){LinearLayout slot=box(true);slot.setGravity(Gravity.CENTER);slot.addView(n,new LinearLayout.LayoutParams(dp(60),dp(40)));flex(tabs,slot);}
        scroll=new ScrollView(this);body=box(false);body.setPadding(0,dp(8),0,dp(16));scroll.addView(body);
        root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        card=box(false);card.setPadding(dp(2),0,dp(2),0);card.setBackgroundColor(bg);
        card.setVisibility(View.GONE);root.addView(card);
        LinearLayout now=box(true);LinearLayout names=box(false);
        cover=new ImageView(this);cover.setScaleType(ImageView.ScaleType.CENTER_CROP);
        cover.setBackground(shade(bg));cover.setClipToOutline(true);
        cover.setOnClickListener(v->screen(6));cover.setContentDescription("Playback details");
        now.addView(cover,new LinearLayout.LayoutParams(dp(48),dp(48)));
        heart=button("♡",this::toggleFavourite);heart.setTextSize(23);heart.setTextColor(accent);
        title=text("",18,ink);credit=text("",13,muted);
        for(TextView t:new TextView[]{title,credit}){t.setSingleLine();t.setEllipsize(android.text.TextUtils.TruncateAt.END);names.addView(t);}
        names.setOnClickListener(v->screen(6));flex(now,names);
        heart.setBackgroundColor(0);now.addView(heart);card.addView(now);
        bar=box(false);seek=new SeekBar(this){
            final Paint line=new Paint(Paint.ANTI_ALIAS_FLAG);
            final Path wave=new Path();
            @Override protected synchronized void onDraw(Canvas c){
                float l=dp(16),r=getWidth()-l,mid=getHeight()/2f,x=l+(r-l)*getProgress()/getMax();
                line.setStyle(Paint.Style.STROKE);line.setStrokeCap(Paint.Cap.ROUND);line.setStrokeWidth(dp(4));line.setColor(0xff363636);
                c.drawLine(l,mid,r,mid,line);line.setColor(blue);wave.reset();wave.moveTo(l,mid);
                for(float i=l;i<=x;i+=2)wave.lineTo(i,mid+(float)Math.sin((i-l)/dp(5))*dp(2));
                c.drawPath(wave,line);line.setStyle(Paint.Style.FILL);c.drawCircle(x,mid,dp(10),line);
            }
        };seek.setMax(10000);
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
        bar.setPadding(dp(14),0,dp(14),0);bar.addView(seek,new LinearLayout.LayoutParams(-1,dp(42)));
        time=text("",12,muted);elapsedTotal=text("",12,muted);elapsedTotal.setGravity(Gravity.END);
        row(bar,time,elapsedTotal);card.addView(bar);
        play=button("Play",()->{if(!ready())return;if(player.getPlayWhenReady()&&player.getPlaybackState()!=Player.STATE_ENDED)player.pause();
            else{if(player.getPlaybackState()==Player.STATE_ENDED)player.seekTo(0);player.prepare();player.play();}});
        play.setTypeface(Typeface.DEFAULT);play.setTextSize(20);play.setBackgroundColor(0);play.setTextColor(Color.WHITE);
        now.addView(play);bar.setVisibility(View.GONE);
        progressLine=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);progressLine.setMax(10000);
        progressLine.setProgressTintList(android.content.res.ColorStateList.valueOf(blue));card.addView(progressLine,new LinearLayout.LayoutParams(-1,dp(3)));
        root.addView(tabs);
        setContentView(root);root.requestApplyInsets();
        show(saved==null?(query.isEmpty()?4:1):saved.getInt("page",0));
        future=new MediaController.Builder(this,new SessionToken(this,new ComponentName(this,MusicService.class))).buildAsync();
        future.addListener(()->{
            if(isDestroyed()||isFinishing())return;
            try{
                player=future.get();if(prefs.getBoolean("repeat",false))player.setRepeatMode(Player.REPEAT_MODE_ALL);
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
        MediaItem m=item();card.setVisibility(m==null||page==6?View.GONE:View.VISIBLE);
        String id=m==null?"":m.mediaId;
        if(!current.equals(id)){
            if(autoRunning&&translator!=null){translator.close();translator=null;autoRunning=false;}
            lastAuto="";current=id;
            if(m!=null){
                remember(m);bindCover(id);
                updateHeart();
            }
            if(page==3||page==2||page==6)show(page);
        }
        if(m==null)return;
        title.setText(m.mediaMetadata.title);String a=str(m.mediaMetadata.artist);
        credit.setText((a.isEmpty()?"":a+"  ·  ")+origin(m));
        long pos=player.getCurrentPosition(),duration=player.getDuration();
        if(!dragging){
            seek.setEnabled(duration>0&&player.isCurrentMediaItemSeekable());
            seek.setProgress(duration>0?(int)(pos*10000/duration):0);
            progressLine.setProgress(seek.getProgress());
            time.setText(SongRules.clock(pos));elapsedTotal.setText(SongRules.clock(duration));
        }
        play.setContentDescription(player.getPlaybackState()==Player.STATE_BUFFERING?"Loading…":player.getPlaybackState()==Player.STATE_ENDED?"Replay":player.getPlayWhenReady()?"Pause":"Play");
        play.setText(player.getPlayWhenReady()&&player.getPlaybackState()!=Player.STATE_ENDED?"Ⅱ":"▶");
        if(page==6&&bigPlay!=null){
            bigPlay.setText(player.isPlaying()?"Ⅱ":"▶");bigHeart.setText(heart.getText());art.setImageDrawable(cover.getDrawable());badge.setText("Info");
            for(Tracks.Group g:player.getCurrentTracks().getGroups())if(g.getType()==C.TRACK_TYPE_AUDIO)
                for(int i=0;i<g.length;i++)if(g.isTrackSelected(i)){
                    Format f=g.getTrackFormat(i);String mime=str(f.sampleMimeType).replace("audio/","").replace("mp4a-latm","aac").replace("mpeg","mp3");
                    badge.setText(mime.toUpperCase(Locale.ROOT)+(f.bitrate>0?" "+f.bitrate/1000:""));
                }
        }
        if(page==3&&verses!=null)sync(pos);
    }
    private void artwork(ImageView image,String url){
        image.setTag(url);int token=epoch;
        io.execute(()->{
            try{
                if(image!=cover&&epoch!=token)return;
                java.net.URL u=new java.net.URL(url);
                if(!u.getProtocol().equals("https")||(!u.getHost().endsWith(".mzstatic.com")&&!u.getHost().equals("i.ytimg.com")&&!u.getHost().endsWith(".gaanacdn.com")&&!u.getHost().equals("c.saavncdn.com")&&!u.getHost().endsWith(".dzcdn.net")))return;
                java.net.HttpURLConnection c=(java.net.HttpURLConnection)u.openConnection();
                c.setInstanceFollowRedirects(false);c.setConnectTimeout(4000);c.setReadTimeout(5000);
                try(InputStream in=c.getInputStream()){
                    Bitmap b=BitmapFactory.decodeStream(in);
                    main.post(()->{if(!isDestroyed()&&url.equals(image.getTag())&&b!=null)image.setImageBitmap(b);});
                }finally{c.disconnect();}
            }catch(Exception ignored){}
        });
    }
    private Bitmap sleeve;
    private Bitmap fallback(){
        if(sleeve!=null)return sleeve;
        sleeve=Bitmap.createBitmap(640,640,Bitmap.Config.ARGB_8888);Canvas c=new Canvas(sleeve);
        Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setShader(new LinearGradient(0,0,640,640,new int[]{0xff5e9fff,0xff163d92,0xff07112a},null,Shader.TileMode.CLAMP));
        c.drawPaint(p);p.setShader(new SweepGradient(320,320,new int[]{0xff060916,0xff263456,0xff090a17,0xff090c18,0xff2e4165,0xff070916,0xff060916},null));
        c.drawCircle(320,320,268,p);p.setShader(null);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1);p.setColor(0x38a1ccff);
        for(int i=113;i<267;i+=5)c.drawCircle(320,320,i,p);
        p.setStyle(Paint.Style.FILL);p.setColor(0xff73acff);c.drawCircle(320,320,99,p);
        p.setColor(0xff0a1432);c.drawCircle(320,320,15,p);return sleeve;
    }
    private void bindCover(String id){
        cover.setTag(null);
        String url=prefs.getString("art:"+id,"");
        if(!url.isEmpty()){cover.setImageBitmap(fallback());artwork(cover,url.replace("100x100bb","600x600bb"));return;}
        Bitmap cached=covers.get(id);
        if(cached!=null){cover.setImageBitmap(cached);return;}
        cover.setImageBitmap(fallback());
        if(!id.startsWith("content://")||io.isShutdown())return;
        io.execute(()->{
            try{
                Bitmap b=getContentResolver().loadThumbnail(Uri.parse(id),new android.util.Size(640,640),null);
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
        String s=str(m.mediaMetadata.title)+"\nAudio     "+origin(m)+"\nLength     "+SongRules.clock(player.getDuration());
        String ref=prefs.getString("listing:"+m.mediaId,"");
        if(!ref.isEmpty())s+="\nListing     "+ref;
        String audio=prefs.getString("audio:"+m.mediaId,"");
        if(audio.startsWith("https://www.youtube.com/watch?v="))s+="\nYouTube ID     "+Uri.parse(audio).getQueryParameter("v");
        for(Tracks.Group g:player.getCurrentTracks().getGroups()){
            if(g.getType()!=C.TRACK_TYPE_AUDIO)continue;
            for(int i=0;i<g.length;i++)if(g.isTrackSelected(i)){
                Format f=g.getTrackFormat(i);
                if(f.sampleMimeType!=null)s+="\nCodec     "+f.sampleMimeType.replace("audio/","").replace("mp4a-latm","aac").replace("mpeg","mp3").toUpperCase(Locale.ROOT);
                if(f.bitrate>0)s+="\nBitrate     "+f.bitrate/1000+" kbps";
                if(f.sampleRate>0)s+="\nSample rate     "+(f.sampleRate/1000.0)+" kHz";
                if(f.channelCount>0)s+="\nChannels     "+(f.channelCount==2?"Stereo":f.channelCount==1?"Mono":f.channelCount+" ch");
            }
        }
        if(m.mediaId.startsWith("https://"))s+="\n"+Uri.parse(m.mediaId).getHost();
        Dialog sheet=new Dialog(this,android.R.style.Theme_Material_NoActionBar);
        LinearLayout wrap=box(false);wrap.setBackground(border(bg,blue));wrap.setPadding(dp(20),dp(18),dp(20),dp(28));
        LinearLayout top=box(true);top.addView(action("Back to music","←",sheet::dismiss));flex(top,text("Stream details",21,ink));wrap.addView(top);wrap.addView(text(s,16,ink));
        sheet.setContentView(wrap);Window w=sheet.getWindow();w.setBackgroundDrawableResource(android.R.color.transparent);w.setGravity(Gravity.BOTTOM);w.setLayout(-1,-2);sheet.setCanceledOnTouchOutside(true);sheet.show();
    }
    private void show(int index){
        cancelSelection();epoch++;page=index;body.removeAllViews();scroll.scrollTo(0,0);
        verses=null;highlight=-1;lines=Collections.emptyList();
        bar.setVisibility(index==6?View.VISIBLE:View.GONE);progressLine.setVisibility(index==6?View.GONE:View.VISIBLE);
        glow.setGradientCenter(index==1?1f:0f,0);heading.setText(sections[index]);header.setVisibility(index==6?View.GONE:View.VISIBLE);
        header.getChildAt(2).setVisibility(index==1?View.GONE:View.VISIBLE);
        card.setVisibility(item()==null||index==6?View.GONE:View.VISIBLE);
        if(bar.getParent()!=card){if(bar.getParent()!=null)((ViewGroup)bar.getParent()).removeView(bar);card.addView(bar);}
        int active=index==5||index>=7?2:index==6||index==2||index==3?1:0;
        for(int i=0;i<3;i++){nav[i].setBackground(border(i==active?accent:0,0));nav[i].setTextColor(i==active?bg:ink);}
        switch(index){
            case 4:home();break;
            case 5:settings();break;
            case 6:full();break;
            case 7:sources();break;
            case 8:case 9:preferences();break;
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
        LinearLayout desc=box(false);TextView n=text(name,16,ink);n.setMaxLines(3);n.setTypeface(face);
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
                }else if(!id.startsWith("content://")&&!id.startsWith("https://api.audius.co/v1/tracks/")&&!id.startsWith("https://upload.wikimedia.org/wikipedia/commons/"))continue;
                try{
                    JSONObject data=new JSONObject((String)e.getValue());
                    songs.add(song(id,data.getString("title"),data.optString("artist"),data.getString("source")));
                }catch(Exception ignored){}
            }
            songs.sort(Comparator.comparing(m->str(m.mediaMetadata.title),String.CASE_INSENSITIVE_ORDER));
        if(songs.isEmpty()){note("Tap the heart in the player to save a favourite. Online favourites still need a connection.");return;}
        }else songs.addAll(collection());
        mixes();row(body,button("＋ Files",this::pick),button("Queue",()->show(2)),button("Lyrics",()->show(3)));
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
        tile(str(m.mediaMetadata.title),(a.isEmpty()?"":a+"  ·  ")+origin(m),()->{start(Collections.singletonList(m),0);refresh();screen(6);},"•••",()->{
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
    private void songPage(String link,boolean autoplay){
        int request=++epoch;
        String source=Listening.service(link);
        TextView msg=text("Reading "+source+"…",15,muted);
        if(!autoplay)body.addView(msg);else say("Checking "+source+" track…");
        io.execute(()->{
            try{
                SongPage pageData=SongPage.read(MusicSearch.get(link),source.equals("Gaana"));
                String name=MusicSearch.plain(pageData.title),credit=MusicSearch.plain(pageData.artist);
                main.post(()->{
                    if(request!=epoch||isDestroyed())return;
                    pictures.put(name+"|"+credit,pageData.art);
                    if(autoplay)resolve(new NativeMusic(name,credit,pageData.duration,"").from(link),false);
                    else{
                        msg.setText(source+"  ·  Track");
                        recording(name,credit,pageData.duration,"",link);
                        row(body,button("Open "+source,()->listen("",link,source)),button("SoundBound ↗",()->soundbound(link)));
                    }
                });
            }catch(Exception e){main.post(()->{
                if(request!=epoch||isDestroyed())return;
                if(autoplay)new AlertDialog.Builder(this).setTitle("Track details unavailable").setMessage("Could not verify the artist and length.").setPositiveButton("Open "+source,(d,i)->listen("",link,source)).setNegativeButton("Close",null).show();
                else{msg.setText("Track details unavailable");row(body,button("Open "+source,()->listen("",link,source)));}
            });}
        });
    }
    void recording(String name,String artist,long ms,String code,String link){
        if(link.startsWith("https://gaana.com/")&&ms==0){
            tile(name,"Gaana  ·  Match audio",()->songPage(link,true),"↗",()->listen("",link,"Gaana"));return;
        }
        Runnable playNow=()->resolve(new NativeMusic(name,artist,ms,link.startsWith("https://www.youtube.com/watch?v=")?"yt:"+Uri.parse(link).getQueryParameter("v"):code).from(link),false);
        tile(name,artist+"  ·  "+SongRules.clock(ms>0?ms:-1),playNow,"▶",playNow);
        View result=body.getChildAt(body.getChildCount()-1);
        if(link.startsWith("https://www.jiosaavn.com/")){
            ((LinearLayout)result).addView(action("Play in JioSaavn","↗",()->listen("",link,"JioSaavn")));
        }
        String picture=pictures.get(name+"|"+artist);
        if(picture!=null&&!picture.isEmpty()){
            ImageView thumb=new ImageView(this);thumb.setScaleType(ImageView.ScaleType.CENTER_CROP);
            ((LinearLayout)result).addView(thumb,0,new LinearLayout.LayoutParams(dp(52),dp(52)));
            artwork(thumb,picture);
        }
        ((LinearLayout)result).addView(action("More options","⋮",()->new AlertDialog.Builder(this).setTitle(name)
            .setItems(new String[]{"Open original listing","Spotify","JioSaavn","Gaana","Review audio & download","Preferred service","Send to SoundBound","Choose or forget library recording"},(d,i)->{
                if(i==7)chooseFile(new NativeMusic(name,artist,ms,link.startsWith("https://www.youtube.com/watch?v=")?"yt:"+Uri.parse(link).getQueryParameter("v"):code).from(link));else if(i==6)soundbound(link);else if(i==0)open(link);
                else if(i==4)match(name,artist,ms,code);
                else listen(name+" "+artist,link.startsWith("https://open.spotify.com/")&&i==1?link:"",i==5?"":Listening.SERVICES[i-1]);
            }).show()));
    }
    private void chooseFile(NativeMusic pick){
        List<MediaItem> library=collection();
        List<String> names=new ArrayList<>();
        for(MediaItem m:library)names.add(str(m.mediaMetadata.title)+"  ·  "+origin(m));
        names.add("Forget saved choice");
        int request=epoch;
        new AlertDialog.Builder(this).setTitle("Choose a matching file").setItems(names.toArray(new String[0]),(d,i)->{
            if(i==library.size()){prefs.edit().remove(pick.refKey()).apply();say("Saved choice cleared");return;}
            String id=library.get(i).mediaId;
            io.execute(()->{
                long ms=NativeMusic.length(getApplicationContext(),id);
                main.post(()->{
                    if(request!=epoch||isDestroyed())return;
                    if(!AudioRank.within(pick.ms,ms)){say("Duration does not match within two seconds.");return;}
                    prefs.edit().putString(pick.refKey(),id).apply();resolve(pick,false);
                });
            });
        }).show();
    }
    private void resolve(NativeMusic pick,boolean online){
        if(!ready()){say("Player connecting. Try again shortly.");return;}
        if(online&&prefs.getBoolean("wifi",false)){
            android.net.ConnectivityManager cm=getSystemService(android.net.ConnectivityManager.class);
            android.net.NetworkCapabilities net=cm.getNetworkCapabilities(cm.getActiveNetwork());
            if(net==null||!net.hasTransport(android.net.NetworkCapabilities.TRANSPORT_WIFI)){say("Connect to Wi-Fi and try again.");return;}
        }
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
                    String chosen=prefs.getString(pick.refKey(),"");
                    for(MediaItem f:files)if(f.mediaId.equals(chosen)&&AudioRank.within(pick.ms,NativeMusic.length(getApplicationContext(),chosen))){result=chosen;break;}
                    if(result==null&&prefs.getBoolean("Local",true)&&(pick.code==null||!pick.code.startsWith("yt:")))result=pick.local(getApplicationContext(),files);
                    if(result==null&&prefs.getBoolean("paired",true)&&prefs.getBoolean("YouTube",true))result=pick.cached(getApplicationContext());
                }
            }catch(Exception e){failure=true;}
            String uri=result;boolean failed=failure;
            main.post(()->{
                if(selection!=pick||isDestroyed()||isFinishing())return;
                progress.dismiss();progress=null;selection=null;
                if(uri!=null){
                    String image=pictures.get(pick.title+"|"+pick.artist);
                    if(image!=null&&!image.isEmpty())prefs.edit().putString("art:"+uri,image).apply();
                    String provider=Listening.service(pick.reference);
                    if(provider.isEmpty()&&!pick.reference.isEmpty())provider=Uri.parse(pick.reference).getHost();
                    prefs.edit().putString("listing:"+uri,provider).apply();
                    MediaItem track=song(uri,pick.title,pick.artist,uri.startsWith("content:")?"On device":"YouTube · cached audio");
                    start(Collections.singletonList(track),0);
                    refresh();screen(6);
                    if(prefs.getBoolean("lrclib",true)&&prefs.getBoolean("autoLrc",false)&&!lyricFile(uri).exists())io.execute(()->{
                        try{
                            String raw=MusicSearch.lyrics(pick.title,pick.artist,pick.ms);
                            main.post(()->{if(!isDestroyed()&&uri.equals(current)&&!lyricFile(uri).exists()&&!raw.isEmpty())saveLyrics(uri,raw,"LRCLIB · automatic");});
                        }catch(Exception ignored){}
                    });
                }else if(!online&&(!prefs.getBoolean("paired",true)||!prefs.getBoolean("YouTube",true))){say("No local match. Enable YouTube in Sources to match online.");}
                else if(!online&&prefs.getBoolean("permission:"+pick.refKey(),false)){resolve(pick,true);}
                else if(!online){
                    LinearLayout consent=box(false);
                    CheckBox remember=new CheckBox(this);remember.setText("Remember permission for this recording");
                    CheckBox lyrics=new CheckBox(this);lyrics.setText("Find synced lyrics on LRCLIB automatically");
                    lyrics.setChecked(prefs.getBoolean("autoLrc",false));
                    consent.addView(remember);consent.addView(lyrics);
                    new AlertDialog.Builder(this).setTitle("Play a matching recording?")
                        .setMessage("No matching file on this device. Search YouTube and cache audio for this song only if you have permission. Playback uses the matched audio.")
                        .setView(consent).setNegativeButton("Cancel",null)
                        .setPositiveButton("I have permission",(d,i)->{
                            prefs.edit().putBoolean("permission:"+pick.refKey(),remember.isChecked()).putBoolean("autoLrc",lyrics.isChecked()).apply();resolve(pick,true);
                        }).show();
                }else new AlertDialog.Builder(this).setTitle(failed?"Couldn’t load verified audio":"No close studio match")
                    .setMessage("Playback hasn’t changed. Review other versions or add your own file.")
                    .setNeutralButton("Choose file",(d,i)->chooseFile(pick)).setNegativeButton("Close",null).setPositiveButton("Review versions",(d,i)->match(pick.title,pick.artist,pick.ms,pick.code)).show();
            });
        });
    }
    private void search(){
        EditText field=input("Song, artist or track link",query);body.addView(field);
        field.setTypeface(face);field.setTextColor(ink);field.setHint("Song or track link");field.setBackgroundColor(0);
        LinearLayout filters=box(true),categories=box(true);
        for(LinearLayout line:new LinearLayout[]{filters,categories}){
            HorizontalScrollView strip=new HorizontalScrollView(this);strip.setHorizontalScrollBarEnabled(false);strip.addView(line);body.addView(strip);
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
                String route=Listening.service(link).equals("JioSaavn")?"Saavn":"Gaana";if(!prefs.getBoolean("enabled:"+route,true)||!prefs.getBoolean(route,true)){note("Source disabled in Settings");return;}
                field.setText(link);field.setSelection(0);songPage(link,false);
                return;
            }
            if(!link.isEmpty()&&(!prefs.getBoolean("paired",true)||!prefs.getBoolean("Spotify link",true))){note("Enable Spotify in Sources and select Spotify link.");return;}
            if(!link.isEmpty()){
                field.setText(link);field.setSelection(0);
                TextView msg=text("Reading Spotify track…",15,muted);body.addView(msg);
                io.execute(()->{
                    try{
                        RecordingMatcher.Track ref=MainActivity.parseSpotifyEmbed(MusicSearch.get("https://open.spotify.com/embed/track/"+Uri.parse(link).getLastPathSegment()));
                        main.post(()->{if(token==epoch){
                            msg.setText("Spotify  ·  Track");
                            if(prefs.getBoolean("enabled:Apple JP",true)&&prefs.getBoolean("Apple JP",true))io.execute(()->{
                                try{for(MusicSearch.Hit h:MusicSearch.search("Apple JP",ref.title+" "+ref.artist))if(AudioRank.same(ref.title,h.title)&&AudioRank.within(ref.durationMs,h.duration)){
                                    main.post(()->pictures.put(ref.title+"|"+ref.artist,h.art));break;
                                }}catch(Exception ignored){}
                            });
                            recording(ref.title,ref.artist,ref.durationMs,ref.isrc,link);
                            row(body,button("Other versions",()->results(ref.title+" "+ref.artist,token,ref)),button("SoundBound ↗",()->soundbound(link)));
                        }});
                    }catch(Exception ex){main.post(()->{if(token==epoch){
                        msg.setText("Spotify metadata unavailable. Try manual matching.");
                        row(body,button("Open matching tools",()->{setResult(RESULT_OK,new Intent().putExtra("spotify",link));finish();}));
                    }});}
                });
            }else if(query.contains("://"))note("Use a full Spotify track, JioSaavn song or Gaana song URL.");
            else if(category.equals("Playlists")){
                for(String k:prefs.getAll().keySet())if(k.startsWith("mix:")&&k.substring(4).toLowerCase(Locale.ROOT).contains(query.toLowerCase(Locale.ROOT))){
                    List<MediaItem> list=stored(k);if(!list.isEmpty())tile(k.substring(4),"Playlist",()->start(list,0),"▶",()->start(list,0));
                }
                if(body.getChildCount()==3)note("No matching saved playlists");
            }else results(query,token,null);
        });
        body.removeView(field);LinearLayout top=box(true);top.setBackground(shade(0x55060f20));
        go.setText("⌕");go.setContentDescription("Search");go.setTypeface(Typeface.DEFAULT);go.setTextSize(25);go.setTextColor(accent);go.setBackgroundColor(0);go.setMinWidth(dp(44));top.addView(go);flex(top,field);top.addView(action("Clear","×",()->{field.setText("");query="";epoch++;while(body.getChildCount()>3)body.removeViewAt(3);}));top.addView(action("Voice search","🎙",()->{
            Intent v=new Intent(android.speech.RecognizerIntent.ACTION_RECOGNIZE_SPEECH).putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE_MODEL,android.speech.RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
            try{startActivityForResult(v,89);}catch(ActivityNotFoundException e){say("No speech recognizer installed");}
        }));body.addView(top,0);
        List<String> availableSources=new ArrayList<>(Arrays.asList("Local","Spotify link","YouTube","Saavn","Gaana","Deezer","Audius","Apple IN","Apple JP","Commons"));
        for(String[] service:webSources)if(prefs.getBoolean("web:"+service[0],false))availableSources.add(service[0]);
        for(String p:availableSources)if((!p.equals("YouTube")&&!p.equals("Spotify link")||prefs.getBoolean("paired",true))&&prefs.getBoolean("enabled:"+p,true)){
            Button chip=button(p.equals("Spotify link")?"Spotify":p,()->{});chip.setTag(p);chip.setSelected(prefs.getBoolean(p,true));paintChip(chip);
            chip.setOnClickListener(v->{chip.setSelected(!chip.isSelected());paintChip(chip);prefs.edit().putBoolean(p,chip.isSelected()).apply();if(field.length()>1)go.performClick();});
            chip.setOnLongClickListener(v->{
                boolean single=prefs.getString("solo","").equals(p);
                SharedPreferences.Editor edit=prefs.edit().putString("solo",single?"":p);
                for(int i=0;i<filters.getChildCount();i++){
                    Button source=(Button)filters.getChildAt(i);String key=(String)source.getTag();
                    boolean enabled=single||source==chip;source.setSelected(enabled);paintChip(source);edit.putBoolean(key,enabled);
                }
                edit.apply();if(field.length()>1)go.performClick();return true;
            });
            filters.addView(chip);
        }
        for(String p:new String[]{"All","Songs","Playlists","Artists","Albums"}){
            Button b=button(p,()->{});b.setSelected(category.equals(p));paintChip(b);
            b.setOnClickListener(v->{category=p;for(int i=0;i<categories.getChildCount();i++){Button x=(Button)categories.getChildAt(i);x.setSelected(x==b);paintChip(x);}if(field.length()>1)go.performClick();});categories.addView(b);
        }
        field.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH);
        field.setOnEditorActionListener((v,id,event)->{go.performClick();return true;});
        if(!query.isEmpty())go.performClick();
        else note("Hold a source to search it alone. Hold it again to select all.");
    }
    private void paintChip(Button b){
        b.setTextColor(b.isSelected()?bg:ink);b.setBackground(border(b.isSelected()?accent:0,b.isSelected()?accent:0xff333742));
        b.setPadding(dp(16),0,dp(16),0);b.setMinHeight(dp(34));b.setMinimumHeight(dp(34));
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-2,dp(36));lp.setMargins(dp(3),dp(7),dp(3),dp(7));b.setLayoutParams(lp);
    }
    private void match(String name,String artist,long duration,String code){
        if(getCallingActivity()==null){say("Open Music from Video Desk to use the downloader.");return;}
        setResult(RESULT_OK,new Intent().putExtra("title",name).putExtra("artist",artist).putExtra("duration",duration).putExtra("isrc",code));finish();
    }
    private void place(int position,int previous){
        if(position<=0||position>=previous)return;
        List<View> group=new ArrayList<>();
        while(body.getChildCount()>previous){group.add(body.getChildAt(previous));body.removeViewAt(previous);}
        for(View child:group)body.addView(child,position++);
    }
    private void results(String term,int token,RecordingMatcher.Track ref){
        String q=term.toLowerCase(Locale.ROOT);
        int local=0;
        if(prefs.getBoolean("Local",true)&&!category.equals("Albums")&&!category.equals("Artists"))for(MediaItem m:collection()){
            String meta=(m.mediaMetadata.title+" "+m.mediaMetadata.artist).toLowerCase(Locale.ROOT);
            if(Arrays.stream(q.split("\\s+")).allMatch(meta::contains)){trackTile(m);local++;}
        }
        int requests=0;
        for(String p:providers)if((!(p.equals("Gaana")||p.equals("Audius"))||category.equals("All")||category.equals("Songs"))&&(!p.equals("YouTube")||prefs.getBoolean("paired",true)&&!category.equals("Albums"))&&prefs.getBoolean("enabled:"+p,true)&&prefs.getBoolean(p,true)&&(!p.equals("Commons")||category.equals("All")||category.equals("Songs"))){
            requests++;TextView label=text(p+"  ·  Searching…",16,accent);body.addView(label);
            io.execute(()->{
                try{
                    if(epoch!=token)return;
                    String cacheKey=p+"\n"+term;
                    List<MusicSearch.Hit> rows=lookupCache(cacheKey);
                    if(rows==null){
                        rows=p.equals("YouTube")?NativeMusic.search(getApplicationContext(),term):MusicSearch.search(p,term);
                        rememberResults(cacheKey,rows);
                    }
                    List<MusicSearch.Hit> hits=rows;
                    main.post(()->{
                        if(epoch!=token)return;
                        label.setText(p+(hits.isEmpty()?"  ·  No results":"  ·  "+hits.size()));
                        if(hits.isEmpty())return;
                        int position=body.indexOfChild(label)+1,previous=body.getChildCount();
                        if(ref!=null)hits.sort(Comparator.comparingInt((MusicSearch.Hit h)->MatchPolicy.rank(ref.title,ref.artist,ref.durationMs,h.title,h.artist,h.duration,15)).reversed());
                        if(category.equals("Albums")||category.equals("Artists")){
                            Map<String,List<MusicSearch.Hit>> groups=new LinkedHashMap<>();
                            for(MusicSearch.Hit h:hits)groups.computeIfAbsent(category.equals("Albums")?h.album:h.artist,k->new ArrayList<>()).add(h);
                            groups.forEach((key,list)->{if(!key.isEmpty())tile(key,list.size()+" matching songs",()->{
                                epoch++;while(body.getChildCount()>3)body.removeViewAt(3);body.addView(text(key,18,ink));for(MusicSearch.Hit h:list)recording(h.title,h.artist,h.duration,"",h.link);
                            }, "›",null);});place(position,previous);return;
                        }
                        for(MusicSearch.Hit h:hits){
                            if(!h.stream.isEmpty()){
                                MediaItem m=song(h.stream,h.title,h.artist,p.equals("Commons")?"Wikimedia Commons":p);
                                tile(h.title,(h.artist.isEmpty()?p:h.artist+"  ·  "+p)+"  ·  Tap to play",()->{start(Collections.singletonList(m),0);refresh();screen(6);},"•••",()->
                                    new AlertDialog.Builder(this).setItems(new String[]{"Add to queue","View source & licence"},(d,i)->{if(i==0)enqueue(m);else open(h.link);}).show());
                            }else{
                                pictures.put(h.title+"|"+h.artist,h.art);recording(h.title,h.artist,h.duration,"",h.link);
                            }
                        }
                        place(position,previous);
                    });
                }catch(Exception e){main.post(()->{if(epoch==token)label.setText(p+"  ·  Unavailable. Retry later.");});}
            });
        }
        LinearLayout links=box(true);
        if(prefs.getBoolean("paired",true)&&prefs.getBoolean("Spotify link",true))
            links.addView(button("Spotify ↗",()->listen(term,"","Spotify")));
        for(String[] service:webSources)if(prefs.getBoolean("web:"+service[0],false)&&prefs.getBoolean(service[0],true))
            links.addView(button(service[0]+" ↗",()->open(service[1]+Uri.encode(term))));
        if(links.getChildCount()>0){
            HorizontalScrollView strip=new HorizontalScrollView(this);strip.addView(links);body.addView(strip);requests++;
        }
        if(requests==0&&local==0)note("No matches on this device. Select an online service to search farther.");
    }
    private void open(String link){try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(link)));}catch(Exception e){say("Cannot open this link.");}}
    private File lyricFile(String id){return new File(getFilesDir(),UUID.nameUUIDFromBytes(id.getBytes(java.nio.charset.StandardCharsets.UTF_8))+".lrc");}
    private static final String[] targetLabels={"Detect automatically","English","Hindi","Japanese","Bengali","Spanish","French","German","Korean","Chinese","Tamil","Telugu","Marathi","Gujarati","Urdu","Russian"};
    private static final String[] targetCodes={"auto","en","hi","ja","bn","es","fr","de","ko","zh","ta","te","mr","gu","ur","ru"};
    private String lastAuto="";
    private boolean autoRunning;
    private void configureAutomatic(){
        new AlertDialog.Builder(this).setTitle("Translate lyrics when opened")
          .setMessage("The first use downloads language models. Existing translations are kept. Select a target language.")
          .setSingleChoiceItems(Arrays.copyOfRange(targetLabels,1,targetLabels.length),prefs.getInt("autoTarget",0),(dialog,which)->{
              prefs.edit().putInt("autoTarget",which).putBoolean("autoTranslate",true).apply();
              lastAuto="";dialog.dismiss();show(8);
          }).setNegativeButton("Turn off",(d,w)->{
              prefs.edit().putBoolean("autoTranslate",false).apply();
              if(autoRunning&&translator!=null){translator.close();translator=null;autoRunning=false;}
              show(8);
          }).show();
    }
    private void automatic(String id,String raw){
        if(translator!=null||lastAuto.equals(id)||!prefs.getBoolean("autoTranslate",false))return;
        lastAuto=id;autoRunning=true;
        int target=prefs.getInt("autoTarget",0)+1;
        TextView message=text("Preparing translation…",14,muted);body.addView(message);
        translator=new LineTranslator(lines,targetCodes[target],message::setText,value->{
            autoRunning=false;translator=null;
            if(!value.isEmpty()&&id.equals(current)&&!lyricFile("translation:"+id).exists()){
                try{
                    if(raw.equals(MusicSearch.read(new FileInputStream(lyricFile(id)),524288)))
                        saveLyrics(id,value,"Auto · "+targetLabels[target]);
                }catch(IOException ignored){}
            }
        });
        translator.start("auto");
    }
    private void translate(String id){
        if(translator!=null){say("Translation in progress");return;}
        String[] labels=targetLabels,codes=targetCodes;
        LinearLayout form=box(false);
        Spinner from=new Spinner(this),to=new Spinner(this);
        from.setAdapter(new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,labels));
        to.setAdapter(new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,Arrays.copyOfRange(labels,1,labels.length)));
        to.setSelection(prefs.getInt("translationTarget",0));
        form.addView(text("Original",15,Color.WHITE));form.addView(from);
        form.addView(text("Translate into",15,Color.WHITE));form.addView(to);
        form.setBackgroundColor(0xff090e18);form.setPadding(dp(16),dp(8),dp(16),dp(8));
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
                    if(raw.isEmpty()){
                        status.getButton(-2).setText("Retry");
                        status.setCancelable(true);
                        status.getButton(-2).setOnClickListener(view->{status.dismiss();if(current.equals(id)&&page==3)translate(id);});
                        return;
                    }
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
        if(!translated.exists())automatic(id,raw);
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
            logo.setBackgroundColor(0xff090e18);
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
    private void lookup(MediaItem m){if(!prefs.getBoolean("lrclib",true)){say("Enable LRCLIB in Sources");return;}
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
                if(!secondary){if(autoRunning&&translator!=null){translator.close();translator=null;autoRunning=false;}lastAuto="";lyricFile("translation:"+id).delete();}
                if(secondary)prefs.edit().putString("translation:"+id,label).apply();
                if(!secondary)prefs.edit().putString("lyrics:"+id,label).remove("shift:"+id).apply();
                if(id.equals(current)&&(page==3||!label.startsWith("Auto")&&!label.equals("LRCLIB · automatic")))show(3);
            }catch(Exception e){out.failWrite(stream);say("Could not save lyrics.");}
        };
        if(dest.exists())new AlertDialog.Builder(this).setTitle(secondary?"Replace translation?":"Replace lyrics, translation and timing?")
            .setPositiveButton("Replace",(d,i)->save.run()).setNegativeButton("Cancel",null).show();
        else save.run();
    }
    @Override protected void onActivityResult(int r,int c,Intent data){
        super.onActivityResult(r,c,data);if(c!=RESULT_OK||data==null)return;
        if(r==89){
            ArrayList<String> phrases=data.getStringArrayListExtra(android.speech.RecognizerIntent.EXTRA_RESULTS);
            if(phrases!=null&&!phrases.isEmpty()){query=phrases.get(0);show(1);}
            return;
        }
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
