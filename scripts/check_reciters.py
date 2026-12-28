#!/usr/bin/env python3
"""
Checks every reciter in app/src/main/java/com/kouwis/alzkr/audio/Reciters.kt on both sources the app
uses: the first and last verse of every surah (and 001001, the basmala) must answer 200 with audio,
and a few files are decoded with ffprobe. Prints one line per reciter, and the folders everyayah.com
lists, so a wrong folder name can be put right. Exits 1 if any reciter fails on the first source.
"""
import re, sys, json, subprocess, urllib.request, concurrent.futures as cf

KT = "app/src/main/java/com/kouwis/alzkr/audio/Reciters.kt"
src = open(KT, encoding="utf-8").read()
reciters = re.findall(r'Reciter\("([^"]+)",\s*"([^"]+)",\s*"([^"]+)",\s*"([^"]+)"\)', src)
ayahs = [int(x) for x in re.search(r"intArrayOf\(([^)]*)\)", src).group(1).replace("\n", " ").split(",") if x.strip()]
assert len(ayahs) == 114 and sum(ayahs) == 6236, (len(ayahs), sum(ayahs))

SOURCES = [
    ("everyayah", "https://everyayah.com/data/{f}/{n}"),
    ("mirror", "https://mirrors.quranicaudio.com/everyayah/{f}/{n}"),
]
UA = {"User-Agent": "Alzkr (Android)"}

def head(url):
    for _ in range(3):
        try:
            req = urllib.request.Request(url.replace(" ", "%20"), headers={**UA, "Range": "bytes=0-3"})
            with urllib.request.urlopen(req, timeout=20) as r:
                b = r.read(4)
                ok = b[:3] == b"ID3" or (len(b) > 1 and b[0] == 0xFF and (b[1] & 0xE0) == 0xE0)
                return r.status, ok
        except urllib.error.HTTPError as e:
            if e.code in (403, 404, 410):
                return e.code, False
        except Exception:
            pass
    return 0, False

# reciters whose recordings are partial (Reciters.partial): only their surahs are checked
partial = {}
for rid, rng in re.findall(r'"(\w+)" to \((.*?)\)\.toSet\(\)', src):
    surahs = set()
    for a, b in re.findall(r'(\d+)\.\.(\d+)', rng):
        surahs |= set(range(int(a), int(b) + 1))
    partial[rid] = surahs

names = ["001001"] + [f"{s:03d}001" for s in range(1, 115)] + [f"{s:03d}{ayahs[s-1]:03d}" for s in range(1, 115)]
names = sorted(set(n + ".mp3" for n in names))

# --- why one reciter fails where another plays: the whole answer for verse 1, redirects included ---
import http.client, urllib.parse
def chain(url, depth=0):
    u = urllib.parse.urlsplit(url)
    conn = (http.client.HTTPSConnection if u.scheme == "https" else http.client.HTTPConnection)(u.netloc, timeout=20)
    conn.request("GET", u.path, headers=UA)
    r = conn.getresponse()
    body = r.read(2_000_000)
    hdr = {k: v for k, v in r.getheaders() if k.lower() in ("content-type", "content-length", "location", "server", "accept-ranges", "content-encoding", "transfer-encoding")}
    id3 = None
    if body[:3] == b"ID3":
        sz = body[6:10]; id3 = (sz[0] << 21) | (sz[1] << 14) | (sz[2] << 7) | sz[3]
    print(f"  {'  '*depth}{url} -> {r.status} {hdr} read={len(body)} first={body[:16].hex()} id3_size={id3}", flush=True)
    if r.status in (301, 302, 303, 307, 308) and depth < 4:
        chain(urllib.parse.urljoin(url, r.getheader("location")), depth + 1)
print("--- verse files in detail ---")
for rid, name, style, folder in reciters:
    if rid in ("shatri", "basit_murattal", "sudais", "alafasy"):
        for n in ("001001.mp3", "002255.mp3"):
            for sname, pat in SOURCES:
                try: chain(pat.format(f=folder, n=n).replace(" ", "%20"))
                except Exception as e: print("  error", e)

# --- every verse of every reciter on everyayah.com ---
every = [f"{s:03d}{a:03d}.mp3" for s in range(1, 115) for a in range(1, ayahs[s-1] + 1)]
print("--- every verse on everyayah.com ---", flush=True)
with cf.ThreadPoolExecutor(32) as ex:
    for rid, name, style, folder in reciters:
        res = list(ex.map(lambda n: (n, head(SOURCES[0][1].format(f=folder, n=n))), every))
        miss = [n for n, (st, ok) in res if not ok]
        surahs = sorted(set(int(n[:3]) for n in miss))
        print(f"{rid:18s} {len(every) - len(miss)}/{len(every)}" + (f"  missing in surahs {surahs[:40]}{'…' if len(surahs) > 40 else ''}" if miss else ""), flush=True)

bad_main = []
with cf.ThreadPoolExecutor(48) as ex:
    for rid, name, style, folder in reciters:
        line = [f"{rid:18s} {folder}"]
        mine = [n for n in names if rid not in partial or int(n[:3]) in partial[rid]]
        for sname, pat in SOURCES:
            res = list(ex.map(lambda n: (n, head(pat.format(f=folder, n=n))), mine))
            fails = [(n, st) for n, (st, ok) in res if not ok]
            line.append(f"{sname}: {len(mine) - len(fails)}/{len(mine)}" + (f" missing e.g. {fails[:4]}" if fails else ""))
            if sname == "everyayah" and fails:
                bad_main.append((rid, folder, fails))
        print(" | ".join(line), flush=True)

# a few files decoded: codec, sample rate, bit rate
print("\n--- decoding (ffprobe) ---")
for rid, name, style, folder in reciters:
    for n in ("001001.mp3", "002282.mp3", "114006.mp3"):
        url = SOURCES[0][1].format(f=folder, n=n).replace(" ", "%20")
        try:
            out = subprocess.run(["ffprobe", "-v", "error", "-show_entries", "stream=codec_name,sample_rate,channels,bit_rate",
                                  "-of", "json", url], capture_output=True, text=True, timeout=60)
            st = json.loads(out.stdout or "{}").get("streams", [{}])
            print(f"{rid:18s} {n}: {st[0] if st else 'NO AUDIO'} {out.stderr.strip()[:120]}", flush=True)
        except Exception as e:
            print(f"{rid:18s} {n}: ERROR {e}", flush=True)

# the folders everyayah.com lists (to put a wrong name right)
print("\n--- everyayah.com folders ---")
try:
    with urllib.request.urlopen(urllib.request.Request("https://everyayah.com/data/recitations.js", headers=UA), timeout=30) as r:
        js = r.read().decode("utf-8", "replace")
    for f in sorted(set(re.findall(r'"subfolder"\s*:\s*"([^"]+)"', js))):
        print(f)
except Exception as e:
    print("could not read the list:", e)

print("\nFAILED on everyayah.com:" if bad_main else "\nALL RECITERS OK on everyayah.com")
for rid, folder, fails in bad_main:
    print(f"  {rid} ({folder}): {len(fails)} missing, e.g. {fails[:6]}")
sys.exit(1 if bad_main else 0)
