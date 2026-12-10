"""Word meanings for the mushaf page: «السراج في بيان غريب القرآن» (محمد الخضيري),
from the quranpedia.net dump tafsir-book-2013.json.gz (free to use inside apps).
Writes assets/data/meanings.json: {"s:a": [[word, meaning], ...]}.

usage: python3 -I build_meanings.py <tafsir-book-2013.json.gz> <out.json>"""
import gzip, json, re, sys, html

src, out = sys.argv[1], sys.argv[2]
d = json.load(gzip.open(src, 'rt', encoding='utf-8'))
res = {}
for a in d['ayahs']:
    txt = ' <br/> '.join(c['text'] for c in a['content'] if c.get('text'))
    items = []
    for it in re.split(r'<br\s*/?>', txt):
        it = html.unescape(re.sub(r'<[^>]+>', '', it)).strip()
        if not it or ':' not in it:
            continue
        w, m = it.split(':', 1)
        w, m = w.strip(), m.strip()
        if w and m:
            items.append([w, m])
    if items:
        res[f"{a['surah']}:{a['ayah']}"] = items
json.dump(res, open(out, 'w', encoding='utf-8'), ensure_ascii=False, separators=(',', ':'))
print(len(res), 'verses,', sum(len(v) for v in res.values()), 'words')
