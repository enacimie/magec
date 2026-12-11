import re, html, json, sys

def clean(s):
    s = re.sub(r'<[^>]+>', '', s)
    s = html.unescape(s)
    return re.sub(r'\s+', ' ', s).strip()

def short(d, n=110):
    d = d.split('.')[0].strip() if len(d) > n else d
    return (d[:n].rstrip() + ('…' if len(d) > n else '')) if d else ''

def parse(path, cat):
    h = open(path, encoding='utf-8').read()
    # cut footer
    h = h.split('<h3')[0] if False else h
    out = []
    parts = re.split(r'(?=<h2 id=")', h)
    for p in parts:
        m = re.match(r'<h2 id="([^"]+)"', p)
        if not m: continue
        name = m.group(1)
        if name.lower() in ('mit app inventor',): continue
        # description = paragraphs before first h3
        body = re.split(r'<h3', p, 1)
        desc_ps = re.findall(r'<p>(.*?)</p>', body[0], re.S)
        desc = ' '.join(clean(x) for x in desc_ps if clean(x))
        entry = {'cat': cat, 'name': name, 'desc': desc, 'props': [], 'events': [], 'methods': []}
        for sec in re.finditer(r'<h3[^>]*>(Properties|Events|Methods)</h3>(.*?)(?=<h3|<h2|\Z)', p, re.S):
            kind = sec.group(1).lower()
            chunk = sec.group(2)
            key = {'properties': 'props', 'events': 'events', 'methods': 'methods'}[kind]
            for dt, dd in re.findall(r'<dt[^>]*>(.*?)</dt>\s*<dd>(.*?)</dd>', chunk, re.S):
                sig = clean(dt)
                d = clean(dd)
                entry[key].append([sig, short(d)])
        out.append(entry)
    return out

pages = {
    'User Interface': 'comp_userinterface.html',
    'Layout': 'comp_layout.html',
    'Media': 'comp_media.html',
    'Animation': 'comp_animation.html',
    'Maps': 'comp_maps.html',
    'Charts': 'comp_charts.html',
    'Data Science': 'comp_datascience.html',
    'Sensors': 'comp_sensors.html',
    'Social': 'comp_social.html',
    'Storage': 'comp_storage.html',
    'Connectivity': 'comp_connectivity.html',
    'Experimental': 'comp_experimental.html',
}
all_e = []
for cat, path in pages.items():
    all_e.extend(parse(path, cat))
json.dump(all_e, open('extracted.json', 'w'), indent=1)
print(len(all_e), 'components')
for e in all_e:
    print(f"{e['cat']} :: {e['name']} :: P{len(e['props'])} E{len(e['events'])} M{len(e['methods'])}")
