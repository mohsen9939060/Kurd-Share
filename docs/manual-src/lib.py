import html, re

# ---------- 5 themes (3 light, 1 dark, 1 custom). All colors HSL. ----------
# keys: bg bg2 surface surface2 line text dim faint accent onaccent ok warn bad info code
THEMES = [
 dict(id="sun", name="خورشید", dark=False, bg="42,60%,96%", bg2="40,45%,93%", surface="0,0%,100%", surface2="40,40%,95%",
      line="38,25%,84%", text="30,40%,12%", dim="30,18%,32%", faint="30,14%,38%", accent="34,96%,33%", onaccent="0,0%,100%",
      ok="160,80%,24%", warn="30,90%,30%", bad="352,74%,42%", info="210,80%,36%", code="40,35%,94%"),
 dict(id="sky", name="آسمان", dark=False, bg="206,70%,97%", bg2="210,50%,94%", surface="0,0%,100%", surface2="210,45%,96%",
      line="212,30%,86%", text="215,45%,13%", dim="215,18%,33%", faint="215,14%,40%", accent="208,85%,36%", onaccent="0,0%,100%",
      ok="166,84%,25%", warn="34,92%,30%", bad="352,74%,42%", info="224,70%,42%", code="212,40%,95%"),
 dict(id="mint", name="نعنا", dark=False, bg="150,35%,96%", bg2="152,28%,93%", surface="0,0%,100%", surface2="150,28%,95%",
      line="150,18%,85%", text="165,40%,11%", dim="165,16%,31%", faint="165,12%,36%", accent="162,85%,24%", onaccent="0,0%,100%",
      ok="146,70%,26%", warn="34,92%,30%", bad="352,74%,42%", info="205,80%,34%", code="150,25%,94%"),
 dict(id="dusk", name="شب آرام", dark=True, bg="220,8%,13%", bg2="220,8%,11%", surface="220,8%,17%", surface2="220,8%,21%",
      line="220,8%,28%", text="220,10%,90%", dim="220,8%,70%", faint="220,8%,66%", accent="40,80%,62%", onaccent="30,40%,10%",
      ok="155,45%,58%", warn="42,80%,64%", bad="355,70%,72%", info="205,65%,70%", code="220,8%,10%"),
 dict(id="flag", name="پرچم", dark=False, bg="48,50%,96%", bg2="44,40%,93%", surface="0,0%,100%", surface2="46,40%,95%",
      line="40,20%,84%", text="150,35%,12%", dim="150,14%,31%", faint="150,12%,36%", accent="357,75%,42%", onaccent="0,0%,100%",
      ok="145,100%,22%", warn="34,92%,30%", bad="357,75%,42%", info="210,70%,36%", code="46,30%,94%"),
]

def hsl(v, a=None):
    return f"hsla({v},{a})".replace(",%", "%") if a is not None else f"hsl({v})"

def hsla(v, a):
    h, s, l = v.split(",")
    return f"hsla({h},{s},{l},{a})"

def theme_css():
    out = ["/* ===== Colors: ALL HSL. To restyle the manual, edit only these theme blocks. ===== */"]
    for t in THEMES:
        sel = f':root[data-theme="{t["id"]}"]'
        if t["id"] == "sun":
            sel = ':root,\n' + sel
        shadow_c = "0,0%,0%" if t["dark"] else "230,40%,20%"
        a1, a2 = (".4", ".35") if t["dark"] else (".06", ".06")
        out.append(f"""{sel}{{
  color-scheme:{'dark' if t['dark'] else 'light'};
  --bg:{hsl(t['bg'])}; --bg-soft:{hsl(t['bg2'])}; --surface:{hsl(t['surface'])}; --surface-2:{hsl(t['surface2'])};
  --line:{hsl(t['line'])}; --text:{hsl(t['text'])}; --dim:{hsl(t['dim'])}; --faint:{hsl(t['faint'])};
  --accent:{hsl(t['accent'])}; --accent-soft:{hsla(t['accent'], '.13')}; --on-accent:{hsl(t['onaccent'])};
  --ok:{hsl(t['ok'])}; --ok-soft:{hsla(t['ok'], '.11')};
  --warn:{hsl(t['warn'])}; --warn-soft:{hsla(t['warn'], '.13')};
  --bad:{hsl(t['bad'])}; --bad-soft:{hsla(t['bad'], '.10')};
  --info:{hsl(t['info'])}; --info-soft:{hsla(t['info'], '.10')};
  --code-bg:{hsl(t['code'])}; --code-text:{hsl(t['text'])}; --code-comment:{hsl(t['faint'])};
  --shadow:0 1px 2px {hsla(shadow_c, a1)},0 8px 24px {hsla(shadow_c, a2)};
}}""")
    return "\n".join(out)

def theme_buttons():
    b = []
    for t in THEMES:
        b.append(f'<button type="button" data-theme-btn="{t["id"]}"><i class="sw" style="background:{hsl(t["accent"])}"></i>{t["name"]}</button>')
    return "\n    ".join(b)

# ---------- HTML helpers ----------
def esc(s): return html.escape(s, quote=False)

def code(lang, text):
    return f'<div class="codewrap"><pre class="code" data-lang="{lang}"><code>{esc(text.strip(chr(10)))}</code></pre></div>'

def callout(kind, body):
    ic = {"note": "i", "ok": "✓", "warn": "!", "bad": "✕"}[kind]
    return f'<div class="callout {kind}"><span class="ic">{ic}</span><div><p>{body}</p></div></div>'

def steps(items):
    lis = "".join(f"<li><b>{t}</b>{b}</li>" for t, b in items)
    return f'<ol class="steps">{lis}</ol>'

def table(head, rows):
    h = "".join(f"<th>{c}</th>" for c in head)
    r = "".join("<tr>" + "".join(f"<td>{c}</td>" for c in row) + "</tr>" for row in rows)
    return f'<div class="tw"><table><tr>{h}</tr>{r}</table></div>'

def checklist(cid, title, items):
    rows = "".join(f'<label class="chk"><input type="checkbox" data-id="{i}"><span>{t}</span></label>' for i, t in enumerate(items))
    return (f'<div class="cl" data-cl="{cid}"><div class="cl-head"><b>{title}</b><div class="bar"><i></i></div>'
            f'<span class="cl-count"></span><button type="button" class="reset">پاک‌کردن تیک‌ها</button></div>{rows}</div>')

def section(sid, title, group, keys, lead, body, h2=None):
    return (f'<section id="{sid}" data-title="{title}" data-group="{group}" data-k="{keys}">\n'
            f'<h2>{h2 or title}</h2>\n<p class="lead">{lead}</p>\n{body}\n</section>\n')

SECTIONS = []
