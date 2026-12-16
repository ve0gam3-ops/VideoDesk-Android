#!/usr/bin/env python3
"""One bounded, checksum-verified MTG-Jamendo archive pair. Research validation only."""
import argparse,csv,hashlib,itertools,json,math,pathlib,random,re,subprocess,tarfile,tempfile,time,sys
ROOT=pathlib.Path(__file__).resolve().parents[1]
DATASET_COMMIT="cafd8e20c265ed84f1e61f1c875327971f43a62f"
BASE="https://cdn.freesound.org/mtg-jamendo/autotagging_moodtheme"
SEED=784320
PART="01"
TARGET=1000
def run(*args,**kwargs):
    return subprocess.run([str(x) for x in args],check=True,timeout=kwargs.pop("timeout",180),**kwargs)
def sha(p):
    h=hashlib.sha256()
    with open(p,"rb") as f:
        for b in iter(lambda:f.read(1024*1024),b""):h.update(b)
    return h.hexdigest()
def checksums(p):
    return {name.strip():digest for digest,name in (line.strip().split(None,1) for line in p.read_text().splitlines() if line.strip())}
def save(report,out):
    out.write_text(json.dumps(report,indent=2,ensure_ascii=False,allow_nan=False),encoding="utf-8")
def get_archive(meta,work,kind):
    name=f"autotagging_moodtheme_{kind}-{PART}.tar"
    expected=checksums(meta/"data/download"/f"autotagging_moodtheme_{kind}_sha256_tars.txt")[name]
    target=work/name
    url=f"{BASE}/{kind}/{name}"
    # Retain partial bytes between bounded attempts. Never retry HTTP errors.
    import os
    cache=pathlib.Path(os.environ.get("VD_ARCHIVE_CACHE",str(work)))
    cache.mkdir(parents=True,exist_ok=True)
    target=cache/name
    cap=2200000000 if kind=="audio" else 950000000
    if target.exists() and sha(target)==expected:
        print(kind,"verified cached archive",flush=True)
    else:
        for attempt in range(3):
            before=target.stat().st_size if target.exists() else 0
            if before>=cap:raise ValueError("Archive exceeds size limit")
            cmd=["curl","--fail","--show-error","--silent","--location","--proto","=https","--proto-redir","=https","--connect-timeout","25","--max-time","900","--max-filesize",str(cap),"--speed-limit","16384","--speed-time","90"]
            if before:cmd+=["--continue-at","-"]
            proc=subprocess.run(cmd+[url,"-o",str(target)],timeout=925)
            after=target.stat().st_size if target.exists() else 0
            if after>cap:raise ValueError("Archive exceeds size limit")
            if proc.returncode==0:break
            if proc.returncode not in (18,28,56) or after<=before or attempt==2:
                raise IOError(f"Archive transfer stopped: curl {proc.returncode}; {after} bytes retained")
            print(kind,"resuming after transient transfer failure",after,flush=True)
            time.sleep(15)
    actual=sha(target)
    if actual!=expected:raise ValueError("Archive SHA256 mismatch")
    print(kind,"archive verified",target.stat().st_size,flush=True)
    return target,{"url":url,"bytes":target.stat().st_size,"sha256":actual,"expected_sha256":expected}
def member_map(tar):
    return {m.name.removeprefix("./"):m for m in tar.getmembers() if m.isfile() and m.size>0 and m.size<=50*1024*1024 and re.fullmatch(r"\d\d/\d+(?:\.low)?\.mp3",m.name.removeprefix("./"))}
def lowname(p):return p.removesuffix(".mp3")+".low.mp3"
def extract_checked(tar,member,path,expected):
    data=tar.extractfile(member)
    if data is None:raise IOError("Missing regular archive member")
    with data,open(path,"wb") as out:
        while True:
            chunk=data.read(1024*1024)
            if not chunk:break
            out.write(chunk)
    digest=sha(path)
    if digest!=expected:raise ValueError("Track checksum mismatch")
    return digest
def fingerprint(audio,raw,work):
    pcm=work/"decode.pcm"
    try:
        result=run("ffprobe","-v","error","-show_entries","format=duration","-of","json",audio,capture_output=True,text=True)
        duration=float(json.loads(result.stdout)["format"]["duration"])
        if not 30<=duration<=900:raise ValueError("Invalid duration")
        run("ffmpeg","-nostdin","-v","error","-xerror","-y","-protocol_whitelist","file,pipe","-i",audio,"-map","0:a:0","-vn","-ac","1","-ar","11025","-c:a","pcm_s16le","-f","s16le",pcm)
        size=pcm.stat().st_size
        decoded=size/22050
        if size%2 or abs(decoded-duration)>max(2,duration*.02):raise ValueError("Decode duration mismatch")
        run("ffmpeg","-nostdin","-v","error","-xerror","-y","-f","s16le","-ar","11025","-ac","1","-i",pcm,"-f","chromaprint","-algorithm","1","-fp_format","raw",raw)
        words=raw.stat().st_size//4
        if raw.stat().st_size%4 or not max(150,decoded*7.5-40)<=words<=decoded*8.5+40:raise ValueError("Fingerprint length inconsistent")
        return round(decoded*1000),words
    finally:pcm.unlink(missing_ok=True)
def licenses(meta):
    out={}
    for block in (meta/"audio_licenses.txt").read_text(encoding="utf-8").split("\n\n"):
        lines=block.strip().splitlines()
        if len(lines)<3:continue
        m=re.search(r"https?://creativecommons\.org/licenses/(by|by-sa)/([0-9.]+)/?",lines[2])
        if m:out[lines[0]]={"attribution":lines[1],"license":"https://creativecommons.org/licenses/"+m.group(1)+"/"+m.group(2)+"/"}
    return out
def finite(s):
    x=float(s)
    return x if math.isfinite(x) else None
def main(meta,out):
    report={"status":"started","dataset":"MTG-Jamendo","dataset_source":"https://github.com/MTG/mtg-jamendo-dataset","dataset_commit":DATASET_COMMIT,"dataset_metadata_license":"CC BY-NC-SA 4.0","part":PART,"target_comparisons":TARGET,"seed":SEED,"archives":{},"tracks":[],"errors":[],"pairs":[],"limitations":["Two dataset encodings are derived from the same recording, not independent masters.","Different dataset track IDs and artist credits are provisional negative labels, not manually verified commercial ground truth.","Pairs reuse tracks and are statistically correlated; no population precision guarantee.","Only CC BY/CC BY-SA tracks selected, no audio redistributed."]}
    save(report,out)
    try:
        commit=run("git","-C",meta,"rev-parse","HEAD",capture_output=True,text=True).stdout.strip()
        if commit!=DATASET_COMMIT:raise ValueError("Dataset metadata commit mismatch")
        license=licenses(meta)
        tags={}
        with open(meta/"data/raw_30s.tsv",encoding="utf-8") as f:
            next(f)
            for line in f:
                row=line.rstrip("\n").split("\t")
                if len(row)>=5:tags[row[3]]=(row[0],row[1],float(row[4]))
        metadata={}
        with open(meta/"data/raw.meta.tsv",encoding="utf-8",newline="") as f:
            for row in csv.DictReader(f,delimiter="\t"):metadata[row["TRACK_ID"]]=row
        with tempfile.TemporaryDirectory(prefix="vd-real-") as temp:
            work=pathlib.Path(temp)
            high,report["archives"]["high"]=get_archive(meta,work,"audio")
            save(report,out)
            low,report["archives"]["low"]=get_archive(meta,work,"audio-low")
            save(report,out)
            hs=checksums(meta/"data/download/autotagging_moodtheme_audio_sha256_tracks.txt")
            ls=checksums(meta/"data/download/autotagging_moodtheme_audio-low_sha256_tracks.txt")
            with tarfile.open(high,"r:*") as ht,tarfile.open(low,"r:*") as lt:
                hm,lm=member_map(ht),member_map(lt)
                eligible=[]
                for name in sorted(hm):
                    if name not in license or name not in tags or name not in hs or lowname(name) not in lm or lowname(name) not in ls:continue
                    tid,artist,duration=tags[name]
                    if tid in metadata and 75<=duration<=600:eligible.append(name)
                report["eligible_tracks"]=len(eligible)
                rng=random.Random(SEED);rng.shuffle(eligible)
                # Distinct artist selection before evaluating fingerprints.
                selected=[];artists=set()
                for name in eligible:
                    tid,artist,duration=tags[name]
                    if artist in artists:continue
                    artists.add(artist);selected.append(name)
                    if len(selected)>=300:break
                # Fill remaining slots with distinct recordings; never pair the same artist as a negative.
                picked=set(selected)
                selected.extend([n for n in eligible if n not in picked][:300-len(selected)])
                report["selected_tracks"]=len(selected)
                save(report,out)
                ready=[]
                for name in selected:
                    tid,artist,_=tags[name]
                    row={"track_id":tid,"artist_id":artist,"path":name,**license[name],"status":"error"}
                    try:
                        for label,tar,member,checksum in [("high",ht,hm[name],hs[name]),("low",lt,lm[lowname(name)],ls[lowname(name)])]:
                            audio=work/(tid+"-"+label+".mp3")
                            raw=work/(tid+"-"+label+".raw")
                            try:
                                row[label+"_sha256"]=extract_checked(tar,member,audio,checksum)
                                row[label+"_duration_ms"],row[label+"_words"]=fingerprint(audio,raw,work)
                            finally:audio.unlink(missing_ok=True)
                        row["status"]="completed";ready.append(row)
                    except Exception as e:row["error"]=str(e)[:300]
                    report["tracks"].append(row)
                    save(report,out)
                    print(tid,row["status"],flush=True)
                # Distinct track IDs, artists and titles; durations within comparator gate.
                candidates=[]
                for a,b in itertools.combinations(ready,2):
                    if a["artist_id"]==b["artist_id"]:continue
                    ta=metadata[a["track_id"]]["TRACK_NAME"].strip().casefold()
                    tb=metadata[b["track_id"]]["TRACK_NAME"].strip().casefold()
                    if not ta or not tb or ta==tb:continue
                    d=abs(a["high_duration_ms"]-b["high_duration_ms"])
                    if d<=max(3000,min(a["high_duration_ms"],b["high_duration_ms"])*.02):
                        candidates.append((a,b))
                rng.shuffle(candidates)
                candidates.sort(key=lambda pair:abs(pair[0]["high_duration_ms"]-pair[1]["high_duration_ms"]))
                disjoint=[];remaining=[];used=set()
                for a,b in candidates:
                    ids={a["track_id"],b["track_id"]}
                    if not used.intersection(ids):disjoint.append((a,b));used.update(ids)
                    else:remaining.append((a,b))
                report["disjoint_negative_pairs"]=len(disjoint)
                plan=[(a,a,"high","low",True,"dataset_cross_encoding") for a in ready]
                plan.extend((a,b,"high","high",False,"duration_matched_distinct_track") for a,b in (disjoint+remaining)[:max(0,TARGET-len(plan))])
                report["planned_actual"]=len(plan)
                classes=work/"classes";classes.mkdir()
                src=ROOT/"app/src/main/java/com/videodesk/android"
                run("javac","--release","8","-d",classes,src/"AudioIdentity.java",ROOT/"validation/AudioBatch.java")
                payload="".join("\t".join([str(work/(a["track_id"]+"-"+la+".raw")),str(work/(b["track_id"]+"-"+lb+".raw")),str(a[la+"_duration_ms"]),str(b[lb+"_duration_ms"])])+"\n" for a,b,la,lb,_,_ in plan)
                result=run("java","-cp",classes,"com.videodesk.android.AudioBatch",input=payload,text=True,capture_output=True,timeout=300)
                results=result.stdout.splitlines()
                if len(results)!=len(plan):raise ValueError("Comparator result count mismatch")
                for (a,b,la,lb,expected,category),line in zip(plan,results):
                    verdict,err,cov,words,worst,auto=line.split("\t")
                    report["pairs"].append({"a":a["track_id"],"b":b["track_id"],"category":category,"expected_similar":expected,"verdict":verdict,"bit_error":finite(err),"coverage":finite(cov),"compared_words":int(words),"worst_window_error":finite(worst),"auto_download":auto=="true"})
                pairs=report["pairs"];pos=[x for x in pairs if x["expected_similar"]];neg=[x for x in pairs if not x["expected_similar"]]
                tp=sum(x["verdict"]=="SIMILAR_AUDIO" for x in pos);fa=sum(x["verdict"]=="SIMILAR_AUDIO" for x in neg)
                report["summary"]={"distinct_artists":len({a["artist_id"] for a in ready}),"distinct_recordings":len(ready),"comparisons":len(pairs),"positive_cross_encoding":len(pos),"positive_detected":tp,"negative_duration_matched":len(neg),"negative_fingerprint_compared":sum(x["compared_words"]>0 for x in neg),"negative_rejected":sum(x["verdict"]=="DIFFERENT_AUDIO" for x in neg),"false_accepts":fa,"inconclusive":sum(x["verdict"]=="INCONCLUSIVE" for x in pairs),"observed_precision":tp/(tp+fa) if tp+fa else None,"positive_detection":tp/len(pos) if pos else None,"automatic_downloads":sum(x["auto_download"] for x in pairs)}
                report["status"]="completed" if len(pairs)==TARGET else "partial"
    except Exception as e:
        report["status"]="blocked_or_error";report["errors"].append(str(e)[:600])
    finally:
        save(report,out);print(json.dumps({"status":report["status"],"summary":report.get("summary"),"errors":report["errors"]},indent=2))
    return 0 if report["status"]=="completed" and tp==len(pos) and len(pos)>0 and report["summary"]["negative_fingerprint_compared"]==len(neg) and not report["summary"]["false_accepts"] and not report["summary"]["automatic_downloads"] else 2
if __name__=="__main__":
    p=argparse.ArgumentParser();p.add_argument("--metadata",type=pathlib.Path,required=True);p.add_argument("--out",type=pathlib.Path,required=True)
    a=p.parse_args();sys.exit(main(a.metadata,a.out))
