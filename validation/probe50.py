"""Real provider metadata only. No song audio downloads or stream authorizations."""
import csv,json,subprocess,time,concurrent.futures as cf,urllib.parse,urllib.request,unicodedata
songs="""SPECIALZ|King Gnu
ハロー|Sou
雲を抜け風下へ私だけ|Yorushika
TACTIC|DAOKO
ANIME|MKnight
Silhouette|KANA-BOON
IRIS OUT|Kenshi Yonezu
Idol|YOASOBI
Gurenge|LiSA
KICK BACK|Kenshi Yonezu
Blue Bird|Ikimono Gakari
Lemon|Kenshi Yonezu
Bling-Bang-Bang-Born|Creepy Nuts
unravel|TK from Ling tosite sigure
Kaikai Kitan|Eve
Govinda|The Radha Krsna Temple
Mayapur Dawn|Jahnavi Harrison
Hare Krishna Mantra|The Radha Krsna Temple
Bhaja Govindam|M. S. Subbulakshmi
Hanuman Chalisa|Hariharan
Tum Hi Ho|Arijit Singh
Kesariya|Arijit Singh
Channa Mereya|Arijit Singh
Apna Bana Le|Arijit Singh
Kal Ho Naa Ho|Sonu Nigam
Why This Kolaveri Di|Dhanush
Jai Ho|A. R. Rahman
Tujh Mein Rab Dikhta Hai|Roop Kumar Rathod
Pehla Nasha|Udit Narayan
Tera Ban Jaunga|Akhil Sachdeva
Jashn-E-Bahaaraa|Javed Ali
Ilahi|Arijit Singh
Lover|Diljit Dosanjh
Pasoori|Ali Sethi
Raataan Lambiyan|Jubin Nautiyal
Blinding Lights|The Weeknd
Shape of You|Ed Sheeran
Yellow|Coldplay
Believer|Imagine Dragons
Hello|Adele
Perfect|Ed Sheeran
Bad Guy|Billie Eilish
Anti-Hero|Taylor Swift
As It Was|Harry Styles
Flowers|Miley Cyrus
Bohemian Rhapsody|Queen
Billie Jean|Michael Jackson
Take On Me|a-ha
Counting Stars|OneRepublic
Viva La Vida|Coldplay""".splitlines()
assert len(set(songs))==len(songs)==50
def norm(s):return ''.join(c for c in unicodedata.normalize('NFKC',s.casefold()) if c.isalnum())
def get(url):
    with urllib.request.urlopen(urllib.request.Request(url,headers={'User-Agent':'VideoDesk/2.1'}),timeout=10) as r:return json.load(r)
def catalogue(i):
    title,artist=songs[i].split('|');q=urllib.parse.quote(title+' '+artist)
    a='https://itunes.apple.com/search?media=music&entity=song&limit=12&country='+('JP' if i<15 else 'IN')+'&term='+q
    def lookup(url,apple):
        try:
            for row in get(url)['results']:
                if apple:t,p,d=row['trackName'],row['artistName'],int(row['trackTimeMillis'])
                else:
                    info=row['more_info'];t=row['title'];p=', '.join(x['name'] for x in info['artistMap']['primary_artists']);d=int(info['duration'])*1000
                if norm(t)==norm(title) or norm(t).startswith(norm(title)) and t[len(title):].strip().startswith('('):
                    if (norm(artist) in norm(p) or (norm(artist)=='yorushika' and p=='ヨルシカ')) and d>0:return d
            return 'no exact hit'
        except Exception as e:return 'error '+str(getattr(e,'code',type(e).__name__))
    duration=lookup(a,True)
    if i<15 and not isinstance(duration,int):duration=lookup(a.replace('country=JP','country=IN'),True)
    return (title,artist,duration,lookup('https://www.jiosaavn.com/api.php?__call=search.getResults&q='+q+'&_format=json&_marker=0&api_version=4&ctx=web6dot0',False))
def match(ref):
    title,artist,a,b=ref
    ms=a if isinstance(a,int) else b
    if not isinstance(ms,int):return [*ref,'','no reference','','','']
    cmd=['python3','app/src/main/assets/vd-yt-dlp','--flat-playlist','--skip-download','--dump-single-json','--socket-timeout','10','--retries','1']
    queries=['ytsearch20:"'+title+'" "'+artist+'" "Provided to YouTube"','ytsearch20:"'+title+'" "Provided to YouTube"','ytsearch12:'+title+' '+artist]
    candidates=[];errors=0
    for q in queries:
        try:
            raw=subprocess.run(cmd+[q],capture_output=True,timeout=35,check=True)
            rows=json.loads(raw.stdout)['entries']
            rows=[r for r in rows if r and not r.get('is_live') and r.get('id') and r.get('duration')]
            lines='\n'.join('\t'.join(str(r.get(k,'')).replace('\n',' ').replace('\t',' ') for k in ['title','channel','duration']) for r in rows)
            result=subprocess.run(['java','-cp','/tmp/ranks','com.videodesk.android.Probe',title,artist,str(ms)],input=lines,text=True,capture_output=True,check=True)
            scores=[int(x) for x in result.stdout.splitlines()]
            assert len(scores)==len(rows)
            candidates.extend((s,r['id'],r['duration']) for s,r in zip(scores,rows) if s>0)
            with open('candidates.jsonl','a') as trace:
                trace.write(json.dumps([title,artist,ms,queries.index(q),[[r['id'],r['title'],r.get('channel'),r['duration'],score] for r,score in zip(rows,scores)]])+'\n')
        except (subprocess.SubprocessError,KeyError,ValueError) as e:errors+=1
    best=max(candidates,default=(0,'',''))
    return [*ref,ms,'candidate' if candidates else ('error' if errors else 'no match'),best[1],best[2],errors]
with cf.ThreadPoolExecutor(max_workers=3) as pool:
    jobs=[]
    for i in range(50):
        print('Query',i+1,flush=True)
        jobs.append(pool.submit(match,catalogue(i)))
        time.sleep(3.2)
    with open('songs.csv','w',encoding='utf-8-sig') as f:
        w=csv.writer(f);w.writerow(['Song','Artist','Apple ms','Saavn ms','Reference ms','Metadata verdict','YouTube ID','Candidate seconds','Search request failures'])
        for j in jobs:
            row=j.result();w.writerow(row);print('SongResult',json.dumps(row,ensure_ascii=False))

