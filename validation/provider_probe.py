"""Non-blocking diagnostics for the public metadata services. Never log lyrics or response bodies."""
import concurrent.futures
import json, time
import urllib.request

def fetch(url):
    request = urllib.request.Request(url, headers={'User-Agent':'VideoDesk/2.0 (https://github.com/ve0gam3-ops/VideoDesk-Android)'})
    with urllib.request.urlopen(request, timeout=12) as response:
        if response.geturl() != url:
            raise ValueError('unexpected redirect')
        return response.read(2097153)

def probe(name):
    try:
        if name == 'Commons':
            for retry in range(3):
                data = json.loads(fetch('https://commons.wikimedia.org/w/api.php?action=query&format=json&formatversion=2&generator=search&gsrnamespace=6&gsrlimit=15&prop=imageinfo&iiprop=url%7Cmime&gsrsearch=Beethoven%20filetype%3Aaudio'))
                if 'busy' not in data.get('error',{}).get('code',''):break
                time.sleep(retry+1)
            rows = [p['imageinfo'][0]['url'].split('?')[0] for p in data['query']['pages'] if p.get('imageinfo')]
            hits = [u for u in rows if u.startswith('https://upload.wikimedia.org/wikipedia/commons/') and u.lower().endswith(('.ogg','.oga','.opus','.mp3','.flac','.wav','.m4a'))]
        elif name == 'Spotify':
            page = fetch('https://open.spotify.com/embed/track/6pv2nnWVOXg6Vn6fJyeifT')
            hits = [1] if b'__NEXT_DATA__' in page and b'Sou' in page else []
        elif name == 'LRCLIB':
            rows = json.loads(fetch('https://lrclib.net/api/search?track_name=SPECIALZ&artist_name=King%20Gnu'))
            hits = [r for r in rows if r['trackName'].lower()=='specialz' and r['artistName'].lower()=='king gnu' and abs(r['duration']-238)<=2 and r.get('syncedLyrics')]
        else:
            rows = json.loads(fetch('https://itunes.apple.com/search?media=music&entity=song&limit=12&country='+name+'&term=SPECIALZ%20King%20Gnu'))['results']
            hits = [r for r in rows if r['trackName'].lower()=='specialz' and r['artistName'].lower()=='king gnu' and r['trackViewUrl'].startswith('https://music.apple.com/')]
        print('Probe', name, 'relevant results',len(hits))
    except Exception as error:
        print('Probe',name,'unavailable',type(error).__name__,getattr(error,'code',''))

with concurrent.futures.ThreadPoolExecutor(max_workers=4) as pool:
    list(pool.map(probe,['Commons','IN','JP','Spotify','LRCLIB']))
