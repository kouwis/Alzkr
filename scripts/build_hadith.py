#!/usr/bin/env python3
"""Bundles the hadiths of «موسوعة الأحاديث النبوية» (HadeethEnc.com) into app/src/main/assets/hadith/.

Every hadith in Arabic, with its explanation, benefits, word meanings and references, filed under
the encyclopedia's own categories: its tree, its titles and its order (nothing is classified here).

Terms (https://hadeethenc.com/ar/api-docs): the content stays unmodified, HadeethEnc.com is credited
as the source, and no inappropriate ads are shown beside it; storing it for offline use is allowed.

The answers are kept in .hadith-cache (cached by the build workflow), so the site is asked once;
delete the cache (or change the workflow's cache key) to take its latest content.

Output:
  index.json   {"cats": [{"id", "t", "p"}], "items": [{"id", "t", "a", "g", "c", "k"}]}
               cats: every category with its parent (0 for the main ones), in the site's order;
               items: every hadith (its short title, attribution, grade, own categories, and the
               detail file it is in), in the site's order.
  d/<k>.json   [{"id", "h", "i", "e", "b", "w", "r"}]: the full text, its introduction, the
               explanation, the benefits, the word meanings ([word, meaning]) and the references.
"""
import json
import os
import sys
import time
import urllib.error
import urllib.request
from concurrent.futures import ThreadPoolExecutor

API = "https://hadeethenc.com/api/v1/"
ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
CACHE = os.path.join(ROOT, ".hadith-cache")
OUT = os.path.join(ROOT, "app", "src", "main", "assets", "hadith")
PER_PAGE = 100
CHUNK = 100
WORKERS = 8
UA = "alzkr-build (+https://github.com/kouwis/Alzkr)"


def get(path, cache_name=None):
    """The JSON answer of the API at [path], from the cache when it has it. None for a 404."""
    cached = os.path.join(CACHE, cache_name) if cache_name else None
    if cached and os.path.exists(cached) and os.path.getsize(cached) > 0:
        with open(cached, encoding="utf-8") as f:
            return json.load(f)
    last = None
    for attempt in range(7):
        try:
            req = urllib.request.Request(API + path, headers={"User-Agent": UA, "Accept": "application/json"})
            with urllib.request.urlopen(req, timeout=60) as r:
                raw = r.read()
            data = json.loads(raw.decode("utf-8"))
            if cached:
                os.makedirs(os.path.dirname(cached), exist_ok=True)
                tmp = cached + ".part"
                with open(tmp, "w", encoding="utf-8") as f:
                    json.dump(data, f, ensure_ascii=False)
                os.replace(tmp, cached)
            return data
        except urllib.error.HTTPError as e:
            if e.code == 404:
                return None
            last = f"HTTP {e.code}"
        except Exception as e:  # noqa: BLE001
            last = repr(e)
        time.sleep(min(40, 2 ** attempt))
    raise RuntimeError(f"{path}: {last}")


def text(v):
    """A text field as the site gives it, only its line endings and outer spaces evened."""
    if v is None:
        return ""
    return str(v).replace("\r\n", "\n").replace("\r", "\n").strip()


def main():
    cats_raw = get("categories/list/?language=ar", "categories.json")
    if not cats_raw:
        sys.exit("no categories")
    cats = []
    known = set()
    for c in cats_raw:
        cid = int(c["id"])
        cats.append({"id": cid, "t": text(c["title"]), "p": int(c["parent_id"]) if c.get("parent_id") else 0})
        known.add(cid)
    roots = [c for c in cats if c["p"] == 0]
    print(f"{len(cats)} categories, {len(roots)} main", flush=True)

    # every hadith: the main categories' lists hold their sub-categories' hadiths too
    order, seen = [], set()
    for r in roots:
        page = 1
        while True:
            d = get(f"hadeeths/list/?language=ar&category_id={r['id']}&page={page}&per_page={PER_PAGE}",
                    f"list/{r['id']}-{page}.json")
            if not d:
                break
            for h in d.get("data") or []:
                hid = int(h["id"])
                if hid not in seen:
                    seen.add(hid)
                    order.append(hid)
            last = int((d.get("meta") or {}).get("last_page") or 1)
            if page >= last:
                break
            page += 1
        print(f"  {r['t']}: {len(order)} so far", flush=True)

    def one(hid):
        try:
            return get(f"hadeeths/one/?id={hid}&language=ar", f"one/{hid}.json")
        except Exception as e:  # noqa: BLE001
            print(f"  failed {hid}: {e}", flush=True)
            return None

    with ThreadPoolExecutor(WORKERS) as ex:
        details = list(ex.map(one, order))
    missing = [hid for hid, d in zip(order, details) if not d]
    print(f"{len(order)} hadiths, {len(missing)} not fetched", flush=True)
    if not order or len(missing) > len(order) * 0.02:
        sys.exit("too many hadiths could not be fetched")

    items, chunks = [], []
    for hid, d in zip(order, details):
        if not d:
            continue
        own = []
        for c in d.get("categories") or []:
            try:
                ci = int(c)
            except (TypeError, ValueError):
                continue
            if ci in known and ci not in own:
                own.append(ci)
        k = len(items) // CHUNK
        if k == len(chunks):
            chunks.append([])
        items.append({"id": hid, "t": text(d.get("title")), "a": text(d.get("attribution")),
                      "g": text(d.get("grade")), "c": own, "k": k})
        words = []
        for w in d.get("words_meanings") or []:
            if isinstance(w, dict) and text(w.get("word")):
                words.append([text(w.get("word")), text(w.get("meaning"))])
        chunks[k].append({
            "id": hid,
            "h": text(d.get("hadeeth")),
            "i": text(d.get("hadeeth_intro")),
            "e": text(d.get("explanation")),
            "b": [text(x) for x in (d.get("hints") or []) if text(x)],
            "w": words,
            "r": text(d.get("reference")),
        })

    unfiled = sum(1 for it in items if not it["c"])
    os.makedirs(os.path.join(OUT, "d"), exist_ok=True)
    with open(os.path.join(OUT, "index.json"), "w", encoding="utf-8") as f:
        json.dump({"cats": cats, "items": items}, f, ensure_ascii=False, separators=(",", ":"))
    for k, ch in enumerate(chunks):
        with open(os.path.join(OUT, "d", f"{k}.json"), "w", encoding="utf-8") as f:
            json.dump(ch, f, ensure_ascii=False, separators=(",", ":"))
    size = sum(os.path.getsize(os.path.join(dp, fn)) for dp, _, fns in os.walk(OUT) for fn in fns)
    print(f"wrote {len(items)} hadiths ({unfiled} without a known category) in {len(chunks)} files, {size / 1e6:.1f} MB", flush=True)
    summary(cats, items, chunks)


def summary(cats, items, chunks):
    """What the build log shows of the content: grades, attributions, the tree's top, one hadith."""
    from collections import Counter
    print("grades:", Counter(it["g"] for it in items).most_common(12), flush=True)
    print("attributions:", Counter(it["a"] for it in items).most_common(12), flush=True)
    kids = {}
    for c in cats:
        kids.setdefault(c["p"], []).append(c)
    def depth(cid, d=0):
        return max([depth(k["id"], d + 1) for k in kids.get(cid, [])], default=d)
    print("tree depth:", depth(0), flush=True)
    for r in kids.get(0, []):
        print(" ", r["id"], r["t"], "→", " | ".join(f'{k["id"]} {k["t"]}' for k in kids.get(r["id"], [])), flush=True)
    d0 = chunks[0][0]
    print("sample:", json.dumps({"item": items[0], "h": d0["h"][:300], "i": d0["i"][:200], "e_len": len(d0["e"]),
                                 "b": len(d0["b"]), "w": d0["w"][:2], "r": d0["r"][:200]}, ensure_ascii=False), flush=True)
    lens = sorted(len(it["t"]) for it in items)
    print("title lengths: median", lens[len(lens) // 2], "max", lens[-1], flush=True)


if __name__ == "__main__":
    main()
