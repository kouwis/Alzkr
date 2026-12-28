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
reciters, chains = [], {}
for m in re.finditer(r'Reciter\("([^"]+)",\s*"([^"]+)",\s*"([^"]+)",\s*"([^"]+)"([^)]*)\)', src):
    rid, name, style, folder, rest = m.groups()
    reciters.append((rid, name, style, folder))
    alt = re.search(r'alt = "([^"]+)"', rest); qdc = re.search(r'qdc = "([^"]+)"', rest)
    chain = [("everyayah", f"https://everyayah.com/data/{folder}/{{n}}")]
    if "mirror = false" not in rest: chain.append(("mirror", f"https://mirrors.quranicaudio.com/everyayah/{folder}/{{n}}"))
    if qdc: chain.append(("quran.com", f"https://verses.quran.com/{qdc.group(1)}/{{n}}"))
    if alt: chain.append((f"alt {alt.group(1)}", f"https://everyayah.com/data/{alt.group(1)}/{{n}}"))
    chains[rid] = chain
# verses known to be missing in a voice everywhere (checked verse by verse, Dec 2026)
KNOWN_GAPS = {("mustafa_ismail", "074056.mp3"), ("hudhaify", "002167.mp3")}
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

bad_main = []
with cf.ThreadPoolExecutor(48) as ex:
    for rid, name, style, folder in reciters:
        line = [f"{rid:18s} {folder}"]
        mine = [n for n in names if (rid not in partial or int(n[:3]) in partial[rid]) and (rid, n) not in KNOWN_GAPS]
        for sname, pat in chains[rid]:
            res = list(ex.map(lambda n: (n, head(pat.format(n=n))), mine))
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
