package com.videodesk.android;

import com.google.mlkit.common.model.DownloadConditions;
import com.google.mlkit.nl.languageid.*;
import com.google.mlkit.nl.translate.*;
import java.util.*;
import java.util.function.*;

/** One on-device job at a time. Preserve source times, including repeated choruses. */
final class LineTranslator {
    private final android.os.Handler timer=new android.os.Handler(android.os.Looper.getMainLooper());
    private final Runnable expire=()->fail("Translation timed out. Check your connection and retry.");
    private void arm(long millis){timer.removeCallbacks(expire);timer.postDelayed(expire,millis);}
    private LanguageIdentifier detector;
    private Translator engine;
    private boolean cancelled;
    private final Map<String,String> memory=new HashMap<>();
    private final List<SongRules.Line> lines;
    private final String target;
    private final Consumer<String> progress,done;
    private final StringBuilder result=new StringBuilder();
    LineTranslator(List<SongRules.Line> lines,String target,Consumer<String> progress,Consumer<String> done){
        this.lines=lines;this.target=target;this.progress=progress;this.done=done;
    }
    void start(String source){
        arm(20000);
        if(!source.equals("auto")){prepare(source);return;}
        progress.accept("Identifying language…");
        detector=LanguageIdentification.getClient();
        StringBuilder sample=new StringBuilder();
        for(SongRules.Line row:lines){sample.append(row.text).append(' ');if(sample.length()>500)break;}
        detector.identifyLanguage(sample.toString()).addOnSuccessListener(this::prepare)
            .addOnFailureListener(e->fail("Choose the original language manually."));
    }
    private void prepare(String language){
        if(cancelled)return;
        String from=TranslateLanguage.fromLanguageTag(language);
        if(from==null){fail("Language unknown. Choose the original language manually.");return;}
        if(from.equals(target)){fail("Choose a different source or target language.");return;}
        progress.accept("Preparing language models…");
        engine=Translation.getClient(new TranslatorOptions.Builder().setSourceLanguage(from).setTargetLanguage(target).build());
        download(0);
    }
    private void download(int attempt){
        if(cancelled)return;
        arm(90000);
        engine.downloadModelIfNeeded(new DownloadConditions.Builder().build())
            .addOnSuccessListener(v->next(0))
             .addOnFailureListener(e->{
                if(cancelled)return;
                if(attempt==0){
                    progress.accept("Language download interrupted. Retrying…");
                    timer.postDelayed(()->download(1),2500);
                }else fail("Language model unavailable. Check your connection and storage.");
            });
    }
    private void append(SongRules.Line l,String text){
        if(l.ms>=0)result.append(String.format(Locale.ROOT,"[%02d:%02d.%03d]",l.ms/60000,l.ms/1000%60,l.ms%1000));
        result.append(text).append('\n');
    }
    private void next(int index){
        if(cancelled)return;
        while(index<lines.size()&&memory.containsKey(lines.get(index).text)){
            SongRules.Line l=lines.get(index++);append(l,memory.get(l.text));
        }
        if(index==lines.size()){close();done.accept(result.toString());return;}
        final int i=index;
        SongRules.Line l=lines.get(i);
        progress.accept("Translating line "+(i+1)+" of "+lines.size());
        arm(30000);
        engine.translate(l.text).addOnSuccessListener(v->{
            if(cancelled)return;
            String clean=v.replace('\n',' ').replace('\r',' ').trim();
            if(clean.isEmpty())clean=l.text;
            memory.put(l.text,clean);append(l,clean);next(i+1);
        }).addOnFailureListener(e->fail("Translation stopped. Please retry."));
    }
    private void fail(String message){if(!cancelled){close();progress.accept(message);done.accept("");}}
    void close(){
        if(cancelled)return;
        cancelled=true;timer.removeCallbacksAndMessages(null);
        if(detector!=null)detector.close();
        if(engine!=null)engine.close();
    }
}
