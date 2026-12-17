"""Real provider metadata only. No song audio downloads or stream authorizations."""
import csv,json,subprocess,time,concurrent.futures as cf,urllib.parse,urllib.request,unicodedata
import re
songs="""Vrikshavalli Hare Krishna|Jahnavi Harrison
Like a River|Jahnavi Harrison
Govindam Adi Purusham|Jahnavi Harrison
Hare Krishna|Krishna Das
Om Namah Shivaya|Krishna Das
Kun Faya Kun|A. R. Rahman
Tum Se Hi|Mohit Chauhan
Tujhe Kitna Chahne Lage|Arijit Singh
O Re Piya|Rahat Fateh Ali Khan
Pehli Nazar Mein|Atif Aslam
Zinda|Siddharth Mahadevan
Dil Diyan Gallan|Atif Aslam
Agar Tum Saath Ho|Alka Yagnik
Nadaan Parinde|A. R. Rahman
Kabira|Pritam
Numb|Linkin Park
In the End|Linkin Park
Photograph|Ed Sheeran
Rolling in the Deep|Adele
Adventure of a Lifetime|Coldplay
bad idea right?|Olivia Rodrigo
Espresso|Sabrina Carpenter
Save Your Tears|The Weeknd
Watermelon Sugar|Harry Styles
Stressed Out|Twenty One Pilots""".splitlines()
assert len(set(songs))==len(songs)==25
def norm(s):return ''.join(c for c in unicodedata.normalize('NFKC',s.casefold()) if c.isalnum())
def get(url):
    with urllib.request.urlopen(urllib.request.Request(url,headers={'User-Agent':'VideoDesk/2.1'}),timeout=10) as r:return json.load(r)
def catalogue(i):
    title,artist=songs[i].split('|');q=urllib.parse.quote(title+' '+artist)
    a='https://itunes.apple.com/search?media=music&entity=song&limit=12&country='+'IN'+'&term='+q
    def lookup(url,apple):
        try:
            for row in get(url)['results']:
                if apple:t,p,d=row['trackName'],row['artistName'],int(row['trackTimeMillis'])
                else:
                    info=row['more_info'];t=row['title'];p=', '.join(x['name'] for x in info['artistMap']['primary_artists']);d=int(info['duration'])*1000
                if norm(re.sub(r'(?i)\s*\(from\s+["“][^"”]+["”]\)\s*$', '',t))==norm(title):
                    if (norm(artist) in norm(p) or (norm(artist)=='yorushika' and p=='ヨルシカ')) and d>0:return d
            return 'no exact hit'
        except Exception as e:return 'error '+str(getattr(e,'code',type(e).__name__))
    duration=lookup(a,True)
    if not isinstance(duration,int):duration=lookup(a.replace('country=IN','country=US'),True)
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
    for i in range(len(songs)):
        print('Query',i+1,flush=True)
        jobs.append(pool.submit(match,catalogue(i)))
        time.sleep(3.2)
    with open('songs.csv','w',encoding='utf-8-sig') as f:
        w=csv.writer(f);w.writerow(['Song','Artist','Apple ms','Saavn ms','Reference ms','Metadata verdict','YouTube ID','Candidate seconds','Search request failures'])
        for j in jobs:
            row=j.result();w.writerow(row);print('SongResult',json.dumps(row,ensure_ascii=False))

