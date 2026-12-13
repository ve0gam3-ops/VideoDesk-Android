package com.videodesk.android;

import android.app.*;
import android.content.*;
import android.content.pm.*;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.*;
import android.provider.MediaStore;
import android.provider.Settings;
import android.view.*;
import android.widget.*;
import androidx.core.content.FileProvider;
import com.yausername.youtubedl_android.YoutubeDL;
import com.yausername.youtubedl_android.YoutubeDLRequest;
import com.yausername.ffmpeg.FFmpeg;
import kotlin.Unit;
import org.json.*;
import java.io.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.*;

public class MainActivity extends Activity {
    private final int BG=Color.rgb(18,17,23), PANEL=Color.rgb(32,30,39), BLUE=Color.rgb(23,77,150), GOLD=Color.rgb(214,179,106), IVORY=Color.rgb(245,233,210);
    private final String[] formats={"MP4 • up to 1080p","MP4 • up to 4K","MP4 • up to 1440p","MP4 • up to 720p","MP4 • up to 480p","MP4 • up to 360p","M4A • original","Opus • original","MP3 • 128 kbps","MP3 • 192 kbps","MP3 • 320 kbps"};
    private final int[] heights={1080,2160,1440,720,480,360};
    private final ExecutorService executor=Executors.newSingleThreadExecutor();
    private LinearLayout root; private EditText url; private Spinner format; private CheckBox authorized; private TextView status,details,stage; private ProgressBar download,conversion; private Button start,preview,updates,cancel;
    private volatile boolean busy=false, cancelled=false, ready=false, closed=false; private volatile String processId; private File pendingApk;
    private int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    private GradientDrawable bg(int c){GradientDrawable d=new GradientDrawable(); d.setColor(c); d.setCornerRadius(dp(12)); return d;}
    private TextView text(String s,int size,int c){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(c);return t;}
    private void add(View v){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.bottomMargin=dp(10);root.addView(v,p);}
    private Button button(String s,Runnable r){Button b=new Button(this);b.setText(s);b.setAllCaps(false);b.setTextColor(IVORY);b.setBackgroundTintList(ColorStateList.valueOf(BLUE));b.setOnClickListener(v->r.run());return b;}
    private ProgressBar bar(){ProgressBar b=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);b.setMax(100);b.setProgressTintList(ColorStateList.valueOf(BLUE));return b;}
    @Override public void onCreate(Bundle state){super.onCreate(state);getWindow().setStatusBarColor(BG);getWindow().setNavigationBarColor(BG);getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);scroll.setBackgroundColor(BG);root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setPadding(dp(20),dp(16),dp(20),dp(24));scroll.addView(root);
        scroll.setOnApplyWindowInsetsListener((v,insets)->{
            if(Build.VERSION.SDK_INT>=30){android.graphics.Insets i=insets.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout()|WindowInsets.Type.ime());v.setPadding(i.left,i.top,i.right,i.bottom);}
            else{v.setPadding(insets.getSystemWindowInsetLeft(),insets.getSystemWindowInsetTop(),insets.getSystemWindowInsetRight(),insets.getSystemWindowInsetBottom());}
            return insets;
        });
        setContentView(scroll);scroll.requestApplyInsets();
        LinearLayout header=new LinearLayout(this);header.setGravity(Gravity.CENTER_VERTICAL);ImageView mascot=new ImageView(this);mascot.setImageResource(R.drawable.mascot);mascot.setScaleType(ImageView.ScaleType.CENTER_CROP);mascot.setBackground(bg(PANEL));mascot.setClipToOutline(true);header.addView(mascot,new LinearLayout.LayoutParams(dp(76),dp(76)));LinearLayout words=new LinearLayout(this);words.setOrientation(1);words.setPadding(dp(14),0,0,0);TextView title=text("Video Desk",30,IVORY);title.setTypeface(null,Typeface.BOLD);words.addView(title);words.addView(text("ROYAL BLUE • ANDROID",12,GOLD));header.addView(words);add(header);
        add(text("Version "+BuildConfig.VERSION_NAME+" · yt-dlp 2026.12.06",13,GOLD));
        url=new EditText(this);url.setSingleLine(true);url.setTextColor(IVORY);url.setHintTextColor(0xff9b98a5);url.setHint("Paste authorized YouTube link");url.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_VARIATION_URI);url.setBackground(bg(PANEL));url.setPadding(dp(12),dp(13),dp(12),dp(13));add(url);
        LinearLayout row=new LinearLayout(this);Button paste=button("Paste",()->{ClipboardManager c=(ClipboardManager)getSystemService(CLIPBOARD_SERVICE);if(c.hasPrimaryClip())url.setText(c.getPrimaryClip().getItemAt(0).coerceToText(this));});preview=button("Video details",this::preview);row.addView(paste,new LinearLayout.LayoutParams(0,-2,1));row.addView(preview,new LinearLayout.LayoutParams(0,-2,1));add(row);
        details=text("Video details will appear here.",15,IVORY);details.setPadding(dp(12),dp(12),dp(12),dp(12));details.setBackground(bg(PANEL));add(details);
        add(text("Output format",14,GOLD));format=new Spinner(this);ArrayAdapter<String> adapter=new ArrayAdapter<>(this,android.R.layout.simple_spinner_item,formats);adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);format.setAdapter(adapter);format.setBackground(bg(PANEL));format.setPadding(dp(10),dp(8),dp(10),dp(8));add(format);
        add(text("Save to Downloads / Video Desk",13,IVORY));authorized=new CheckBox(this);authorized.setText("I have permission to download this media.");authorized.setTextColor(IVORY);add(authorized);start=button("Download",this::startDownload);add(start);cancel=button("Cancel active download",this::cancel);cancel.setEnabled(false);add(cancel);
        stage=text("Download progress",14,GOLD);add(stage);download=bar();add(download);add(text("Conversion / processing",14,GOLD));conversion=bar();add(conversion);status=text("Ready",13,IVORY);status.setTextIsSelectable(true);add(status);
        updates=button("Check for Updates",this::checkUpdates);add(updates);Switch auto=new Switch(this);auto.setText("Check for updates on launch");auto.setTextColor(IVORY);auto.setChecked(getPreferences(0).getBoolean("auto",true));auto.setOnCheckedChangeListener((b,v)->getPreferences(0).edit().putBoolean("auto",v).apply());add(auto);add(button("Close Video Desk",()->{cancel();finishAndRemoveTask();}));
        if(auto.isChecked()&&!BuildConfig.RELEASE_REPO.isEmpty()) checkUpdates();
    }
    private String validUrl(){if(!authorized.isChecked()){status.setText("Confirm permission first.");return null;}try{Uri u=Uri.parse(url.getText().toString().trim());String h=u.getHost();if(!"https".equals(u.getScheme())||h==null||!(h.equals("youtu.be")||h.equals("youtube.com")||h.endsWith(".youtube.com")))throw new Exception();return u.toString();}catch(Exception e){status.setText("Enter a valid HTTPS YouTube link.");return null;}}
    private void initEngine() throws Exception {if(!ready){YoutubeDL.getInstance().init(this);
        // Replace the old bundled engine using the checksum-verified asset in this signed APK.
        File engineDir=new File(getNoBackupFilesDir(),"youtubedl-android/yt-dlp");
        if(!engineDir.isDirectory()&&!engineDir.mkdirs())throw new IOException("Cannot create engine directory");
        File engine=new File(engineDir,"yt-dlp");
        File temp=new File(engineDir,"yt-dlp.new");
        try(InputStream in=getAssets().open("vd-yt-dlp");FileOutputStream out=new FileOutputStream(temp)){
            byte[] buf=new byte[65536];int n;while((n=in.read(buf))!=-1)out.write(buf,0,n);out.getFD().sync();
        }catch(Exception e){temp.delete();throw e;}
        try{android.system.Os.rename(temp.getAbsolutePath(),engine.getAbsolutePath());}catch(Exception e){temp.delete();throw e;}
        FFmpeg.getInstance().init(this);ready=true;}}
    private void ui(Runnable r){runOnUiThread(()->{if(!closed&&!isFinishing())r.run();});}
    private void busy(boolean b){busy=b;start.setEnabled(!b);preview.setEnabled(!b);updates.setEnabled(!b);cancel.setEnabled(b);}
    private void preview(){String link=validUrl();if(link==null||busy)return;busy(true);cancelled=false;status.setText("Fetching details…");executor.execute(()->{try{initEngine();if(cancelled)return;YoutubeDLRequest req=new YoutubeDLRequest(link);req.addOption("--no-playlist");req.addOption("--dump-single-json");req.addOption("--skip-download");processId=UUID.randomUUID().toString();String raw=YoutubeDL.getInstance().execute(req,processId,(p,e,l)->Unit.INSTANCE).getOut();JSONObject data=new JSONObject(raw.trim());ui(()->{if(!cancelled){details.setText(data.optString("title","Video")+"\n"+data.optString("uploader","")+" • "+data.optString("duration_string", ""));status.setText("Details loaded.");}});}catch(Exception e){ui(()->status.setText(cancelled?"Cancelled":message(e)));}finally{processId=null;ui(()->busy(false));}});}
    private String message(Exception e){String s=e.getMessage();return s==null?e.getClass().getSimpleName():s.substring(0,Math.min(1200,s.length()));}
    private void startDownload(){String link=validUrl();if(link==null||busy)return;int selected=format.getSelectedItemPosition();cancelled=false;busy(true);download.setProgress(0);conversion.setIndeterminate(false);conversion.setProgress(0);status.setText("Preparing engine…");executor.execute(()->{File dir=new File(getExternalFilesDir(null),"job-"+UUID.randomUUID());try{if(!dir.mkdirs())throw new IOException("Cannot create temporary folder");initEngine();if(cancelled)return;YoutubeDLRequest req=new YoutubeDLRequest(link);req.addOption("--no-playlist");req.addOption("--newline");req.addOption("--max-filesize","20G");req.addOption("--trim-filenames","150");req.addOption("-o",new File(dir,"%(title)s [%(id)s].%(ext)s").getAbsolutePath());
        if(selected<6){int h=heights[selected];req.addOption("-f","bestvideo[ext=mp4][height<="+h+"]+bestaudio[ext=m4a]/best[ext=mp4][height<="+h+"]");req.addOption("--merge-output-format","mp4");}else if(selected==6){req.addOption("-f","bestaudio[ext=m4a]");}else if(selected==7){req.addOption("-f","bestaudio[acodec=opus]");req.addOption("-x");req.addOption("--audio-format","opus");}else{req.addOption("-f","bestaudio");req.addOption("-x");req.addOption("--audio-format","mp3");req.addOption("--audio-quality",new String[]{"128K","192K","320K"}[selected-8]);}
        processId=UUID.randomUUID().toString();if(cancelled)return;YoutubeDL.getInstance().execute(req,processId,(p,eta,line)->{if(cancelled)return Unit.INSTANCE;ui(()->{if(line.contains("[Merger]")||line.contains("[ExtractAudio]")||line.contains("[VideoRemuxer]")){download.setProgress(100);conversion.setIndeterminate(true);stage.setText("Processing media");}else if(p>=0&&p<=100){download.setProgress(p.intValue());stage.setText("Download progress • current stream");}status.setText(line+(eta>=0?"\nETA: "+eta+"s":""));});return Unit.INSTANCE;});if(cancelled)return;
        File[] files=dir.listFiles(f->f.isFile()&&f.getName().matches("(?i).+\\.(mp4|m4a|mp3|opus)$"));if(files==null||files.length!=1)throw new IOException("Expected one completed media file; none or multiple found.");ui(()->{status.setText("Saving to Downloads…");conversion.setIndeterminate(true);});saveMedia(files[0]);ui(()->{download.setProgress(100);conversion.setIndeterminate(false);conversion.setProgress(100);status.setText("Saved in Downloads / Video Desk\n"+files[0].getName());});
        }catch(Exception e){ui(()->{conversion.setIndeterminate(false);status.setText(cancelled?"Cancelled":message(e));});}finally{processId=null;File[] leftovers=dir.listFiles();if(leftovers!=null)for(File f:leftovers)f.delete();dir.delete();ui(()->busy(false));}});}
    private void saveMedia(File file)throws Exception{String name=file.getName();String ext=name.substring(name.lastIndexOf('.')+1);ContentValues v=new ContentValues();v.put(MediaStore.Downloads.DISPLAY_NAME,name);v.put(MediaStore.Downloads.RELATIVE_PATH,Environment.DIRECTORY_DOWNLOADS+"/Video Desk");v.put(MediaStore.Downloads.MIME_TYPE,ext.equals("mp4")?"video/mp4":ext.equals("mp3")?"audio/mpeg":ext.equals("opus")?"audio/ogg":"audio/mp4");v.put(MediaStore.Downloads.IS_PENDING,1);Uri dest=getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI,v);if(dest==null)throw new IOException("Cannot create output");try(InputStream in=new FileInputStream(file);OutputStream out=getContentResolver().openOutputStream(dest)){if(out==null)throw new IOException("Cannot open output");byte[] buf=new byte[65536];int n;while((n=in.read(buf))!=-1){if(cancelled)throw new IOException("Cancelled");out.write(buf,0,n);}}catch(Exception e){getContentResolver().delete(dest,null,null);throw e;}v.clear();v.put(MediaStore.Downloads.IS_PENDING,0);getContentResolver().update(dest,v,null,null);}
    private void cancel(){cancelled=true;String id=processId;if(id!=null)new Thread(()->{try{YoutubeDL.getInstance().destroyProcessById(id);}catch(Exception ignored){}}).start();if(busy)status.setText("Cancelling…");}
    private static String readUtf8(InputStream in) throws IOException { ByteArrayOutputStream out=new ByteArrayOutputStream(); byte[] b=new byte[8192]; int n; while((n=in.read(b))!=-1){if(out.size()+n>2*1024*1024)throw new IOException("Release response too large");out.write(b,0,n);}return new String(out.toByteArray(),java.nio.charset.StandardCharsets.UTF_8); }
    private void checkUpdates(){if(busy)return;if(BuildConfig.RELEASE_REPO.isEmpty()){status.setText("Update repository has not been configured.");return;}busy(true);cancelled=false;status.setText("Checking for updates…");executor.execute(()->{try{URL u=new URL("https://api.github.com/repos/"+BuildConfig.RELEASE_REPO+"/releases/latest");URLConnection c=u.openConnection();c.setConnectTimeout(15000);c.setReadTimeout(15000);c.setRequestProperty("Accept","application/vnd.github+json");if(c instanceof HttpURLConnection&&((HttpURLConnection)c).getResponseCode()==404){ui(()->status.setText("No published app update yet."));return;}JSONObject j;try(InputStream in=c.getInputStream()){j=new JSONObject(readUtf8(in));}int code=Integer.parseInt(j.getString("tag_name").replaceFirst("^v",""));if(code<=BuildConfig.VERSION_CODE){ui(()->status.setText("You have the latest version."));return;}JSONArray assets=j.getJSONArray("assets");String link=null;for(int i=0;i<assets.length();i++){JSONObject a=assets.getJSONObject(i);if(a.getString("name").equals("VideoDesk.apk"))link=a.getString("browser_download_url");}if(link==null||!link.startsWith("https://github.com/"+BuildConfig.RELEASE_REPO+"/releases/download/"))throw new IOException("No trusted release APK found");String apkUrl=link;ui(()->{if(cancelled)return;status.setText("New version available");new AlertDialog.Builder(this).setTitle(j.optString("name","Video Desk update")).setMessage(j.optString("body","New version available")).setNegativeButton("Later",null).setPositiveButton("Download update",(d,w)->downloadUpdate(apkUrl,code)).show();});}catch(Exception e){ui(()->status.setText("Update check: "+message(e)));}finally{ui(()->busy(false));}});}
    private void downloadUpdate(String link,int expectedCode){if(busy)return;busy(true);cancelled=false;download.setProgress(0);status.setText("Downloading update…");executor.execute(()->{File dir=new File(getCacheDir(),"updates");dir.mkdirs();File apk=new File(dir,"VideoDesk.apk");try{URLConnection c=new URL(link).openConnection();c.setConnectTimeout(15000);c.setReadTimeout(30000);long total=c.getContentLengthLong();try(InputStream in=c.getInputStream();OutputStream out=new FileOutputStream(apk)){byte[] b=new byte[65536];int n;long count=0;while((n=in.read(b))!=-1){if(cancelled)throw new IOException("Cancelled");count+=n;if(count>500L*1024*1024)throw new IOException("Update exceeds limit");out.write(b,0,n);int p=total>0?(int)(100*count/total):0;ui(()->download.setProgress(p));}}
        PackageManager pm=getPackageManager();PackageInfo candidate=pm.getPackageArchiveInfo(apk.getPath(),PackageManager.GET_SIGNING_CERTIFICATES);PackageInfo current=pm.getPackageInfo(getPackageName(),PackageManager.GET_SIGNING_CERTIFICATES);if(candidate==null||!getPackageName().equals(candidate.packageName)||candidate.getLongVersionCode()!=expectedCode||candidate.getLongVersionCode()<=current.getLongVersionCode()||candidate.signingInfo==null||current.signingInfo==null||!new HashSet<>(Arrays.asList(candidate.signingInfo.getApkContentsSigners())).equals(new HashSet<>(Arrays.asList(current.signingInfo.getApkContentsSigners()))))throw new SecurityException("Update identity or signature mismatch");pendingApk=apk;ui(()->{download.setProgress(100);status.setText("Update verified. Approve installation in Android.");installUpdate();});}catch(Exception e){apk.delete();ui(()->status.setText(message(e)));}finally{ui(()->busy(false));}});}
    private void installUpdate(){if(pendingApk==null)return;if(!getPackageManager().canRequestPackageInstalls()){startActivityForResult(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,Uri.parse("package:"+getPackageName())),11);return;}Uri uri=FileProvider.getUriForFile(this,getPackageName()+".updates",pendingApk);startActivity(new Intent(Intent.ACTION_VIEW).setDataAndType(uri,"application/vnd.android.package-archive").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION));}
    @Override protected void onActivityResult(int r,int c,Intent d){super.onActivityResult(r,c,d);if(r==11&&getPackageManager().canRequestPackageInstalls())installUpdate();}
    @Override public void onBackPressed(){cancel();finishAndRemoveTask();}
    @Override protected void onDestroy(){closed=true;cancel();executor.shutdownNow();super.onDestroy();}
}
