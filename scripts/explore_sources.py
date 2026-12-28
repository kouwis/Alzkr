#!/usr/bin/env python3
"""quran.com's verse-by-verse recitations: which reciters, where their files are, and whether they answer."""
import json, urllib.request
UA = {"User-Agent": "Alzkr (Android)"}
def get(u):
    with urllib.request.urlopen(urllib.request.Request(u, headers=UA), timeout=30) as r:
        return r.status, dict(r.headers), r.read()
st, h, b = get("https://api.quran.com/api/v4/resources/recitations?language=en")
recs = json.loads(b)["recitations"]
for r in recs:
    try:
        st, h, b = get(f"https://api.quran.com/api/v4/recitations/{r['id']}/by_ayah/1:2")
        files = json.loads(b).get("audio_files", [])
        url = files[0]["url"] if files else None
    except Exception as e:
        url = f"ERR {e}"
    full = url if (url and url.startswith("http")) else (f"https://verses.quran.com/{url}" if url else None)
    res = ""
    if full and not str(url).startswith("ERR"):
        try:
            req = urllib.request.Request(full, headers={**UA, "Range": "bytes=0-15"})
            with urllib.request.urlopen(req, timeout=20) as rr:
                res = f"{rr.status} {rr.headers.get('Server')} {rr.headers.get('Content-Type')} {rr.read(16).hex()}"
        except Exception as e:
            res = f"ERR {e}"
    print(f"{r['id']:3d} | {r.get('reciter_name')} | {r.get('style')} | {url} | {res}", flush=True)
# the same verse on everyayah for al-Shatri, with every header the CDN sends
for u in ["https://everyayah.com/data/Abu_Bakr_Ash-Shaatree_128kbps/001002.mp3", "https://mirrors.quranicaudio.com/everyayah/Abu_Bakr_Ash-Shaatree_128kbps/001002.mp3",
          "https://everyayah.com/data/Abdul_Basit_Murattal_192kbps/001002.mp3"]:
    try:
        st, h, b = get(u)
        print(u, st, {k: v for k, v in h.items() if k.lower().startswith(("cdn", "server", "content", "cache", "age", "x-"))}, len(b), b[:8].hex())
    except Exception as e:
        print(u, "ERR", e)
