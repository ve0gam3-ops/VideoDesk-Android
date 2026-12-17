import json,time,urllib.request,urllib.parse,re,os
tracks={}
for q in ['Beethoven','Mozart','Bach','Chopin','Vivaldi','Schubert','Tchaikovsky','Handel','Debussy','Brahms']:
    url="https://commons.wikimedia.org/w/api.php?action=query&format=json&formatversion=2&generator=search&gsrnamespace=6&gsrlimit=15&prop=imageinfo&iiprop=url%7Cmime&gsrsearch="+urllib.parse.quote(q+" filetype:audio")
    try:
        with urllib.request.urlopen(urllib.request.Request(url,headers={'User-Agent':'VideoDesk/2.1 (https://github.com/ve0gam3-ops/VideoDesk-Android)'}),timeout=14) as r:pages=json.load(r)['query']['pages']
        for p in pages:
            link=p['imageinfo'][0]['url'].split('?')[0]
            if re.fullmatch(r'https://upload\.wikimedia\.org/wikipedia/commons/[0-9a-f]/[0-9a-f]{2}/[^/]+\.(?:ogg|oga|mp3|flac|wav|opus)',link,re.I):
                tracks[link]=p['title']
            if len(tracks)==50:break
    except Exception as e:print(q,type(e).__name__)
    if len(tracks)==50:break
    time.sleep(1)
print('Eligible files',len(tracks))
os.makedirs('app/src/androidTest/assets',exist_ok=True)
with open('app/src/androidTest/assets/public50.txt','w') as f:
    for key in tracks:f.write(key+'\n')

