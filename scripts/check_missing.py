#!/usr/bin/env python3
"""Which verses each incomplete reciter lacks, and whether his other folders on everyayah.com have them."""
import re, urllib.request, concurrent.futures as cf
exec(open("scripts/check_reciters.py").read().split("names = [")[0])  # reciters, ayahs, head, SOURCES
every = [(s, a) for s in range(1, 115) for a in range(1, ayahs[s-1] + 1)]
others = {
    "hudhaify": ["Hudhaify_64kbps", "Hudhaify_32kbps"],
    "mustafa_ismail": [],
}
with cf.ThreadPoolExecutor(32) as ex:
    for rid, name, style, folder in reciters:
        if rid not in others: continue
        res = list(ex.map(lambda v: (v, head(SOURCES[0][1].format(f=folder, n=f"{v[0]:03d}{v[1]:03d}.mp3"))), every))
        miss = [v for v, (st, ok) in res if not ok]
        print(f"{rid}: missing {len(miss)}", flush=True)
        full = [s for s in range(1, 115) if not any(m[0] == s for m in miss)]
        part = sorted(set(m[0] for m in miss) & set(range(1, 115)))
        print(f"  surahs complete: {full}")
        print(f"  surahs with gaps: {[(s, sum(1 for m in miss if m[0]==s), ayahs[s-1]) for s in part]}")
        if len(miss) <= 60: print(f"  missing verses: {miss}")
        for alt in others[rid]:
            got = list(ex.map(lambda v: (v, head(SOURCES[0][1].format(f=alt, n=f"{v[0]:03d}{v[1]:03d}.mp3"))), miss[:60]))
            print(f"  {alt} has: {[v for v, (st, ok) in got if ok]}", flush=True)
