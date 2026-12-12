import os, re, math, json
HERE = os.path.dirname(os.path.abspath(__file__))
import sys
sys.path.insert(0, HERE)
import lib, content1, content2, content3
from lib import SECTIONS, THEMES, theme_css, theme_buttons

VERSION = "0.6.0"   # bump on every step, then run: python3 docs/manual-src/build.py
font = open(os.path.join(HERE, "vazirmatn.woff2.txt")).read()
base = open(os.path.join(HERE, "base.css"), encoding="utf-8").read()
tail = open(os.path.join(HERE, "tail.js"), encoding="utf-8").read()

# ---- patch base css: theme switcher (5 buttons) + brand logo ----
base = re.sub(r"\.theme\{.*?\}\n\.theme button\{.*?\}\n\.theme button\[aria-pressed=\"true\"\]\{.*?\}\n",
 '.theme{display:grid;grid-template-columns:repeat(auto-fit,minmax(104px,1fr));gap:4px;background:var(--surface-2);padding:4px;border-radius:14px;border:1px solid var(--line)}\n'
 '.theme button{display:flex;align-items:center;justify-content:center;gap:7px;font:inherit;font-size:13.5px;color:var(--dim);background:transparent;border:0;border-radius:10px;padding:8px 6px;cursor:pointer;min-height:44px}\n'
 '.theme button[aria-pressed="true"]{background:var(--surface);color:var(--text);font-weight:700;box-shadow:var(--shadow)}\n'
 '.sw{display:inline-block;flex:none;width:14px;height:14px;border-radius:50%;border:1px solid var(--line)}\n', base, flags=re.S)
base = re.sub(r"\.logo\{.*?\}\n", '.logo{width:42px;height:42px;border-radius:14px;flex:none;display:grid;place-items:center;overflow:hidden;'
 'background:linear-gradient(180deg,hsl(357,85%,52%) 0 33%,hsl(0,0%,100%) 33% 66%,hsl(145,100%,25%) 66%)}\n', base, count=1, flags=re.S)
base = base.replace(".logo svg{width:22px;height:22px}", ".logo svg{width:34px;height:34px}")
base = base.replace('.search kbd{position:absolute;inset-inline-end:10px;', '.search kbd{position:absolute;left:10px;inset-inline-end:auto;')
base += '\n.search input{padding-inline-start:14px;padding-inline-end:36px}\n'
assert ".sw{" in base and "hsl(357,85%,52%)" in base

# ---- 21-ray sun logo (same geometry as the app icon) ----
def sun_svg():
    cx = cy = 50; rd, rb, rt, half = 15, 18.5, 34, 6
    p = lambda r, d: (cx + r*math.cos(math.radians(d)), cy + r*math.sin(math.radians(d)))
    d = []
    for i in range(21):
        c = -90 + i*360/21
        t, a, b = p(rt, c), p(rb, c-half), p(rb, c+half)
        d.append(f"M{t[0]:.1f},{t[1]:.1f}L{a[0]:.1f},{a[1]:.1f}L{b[0]:.1f},{b[1]:.1f}Z")
    return (f'<svg viewBox="0 0 100 100" aria-hidden="true"><circle cx="50" cy="50" r="{rd}" fill="hsl(44,99%,53%)" stroke="hsl(38,90%,36%)" stroke-width="1.5"/>'
            f'<path d="{"".join(d)}" fill="hsl(44,99%,53%)" stroke="hsl(38,90%,36%)" stroke-width="1.2" stroke-linejoin="round"/></svg>')

IDS = [t["id"] for t in THEMES]
head_js = """(function () {
  'use strict';
  var KEY = 'kurdshare-manual-v1';
  var FA = '۰۱۲۳۴۵۶۷۸۹';
  function fa(n) { return String(n).replace(/\\d/g, function (d) { return FA.charAt(+d); }); }
  function load() { try { var o = JSON.parse(localStorage.getItem(KEY) || '{}'); return (o && typeof o === 'object') ? o : {}; } catch (e) { return {}; } }
  function save() { try { localStorage.setItem(KEY, JSON.stringify(state)); } catch (e) { /* storage may be blocked */ } }
  var state = load();
  if (!state.checks || typeof state.checks !== 'object') state.checks = {};

  /* ---------- themes (5) ---------- */
  var THEMES = %s;
  var root = document.documentElement;
  var mq = window.matchMedia ? window.matchMedia('(prefers-color-scheme: dark)') : null;
  var theme = THEMES.indexOf(state.theme) !== -1 ? state.theme : ((mq && mq.matches) ? 'dusk' : 'sun');
  var themeBtns = [].slice.call(document.querySelectorAll('[data-theme-btn]'));
  function applyTheme() {
    root.setAttribute('data-theme', theme);
    themeBtns.forEach(function (b) { b.setAttribute('aria-pressed', String(b.getAttribute('data-theme-btn') === theme)); });
  }
  function setTheme(t) { theme = t; state.theme = t; save(); applyTheme(); }
  themeBtns.forEach(function (b) { b.addEventListener('click', function () { setTheme(b.getAttribute('data-theme-btn')); }); });
  var quick = document.getElementById('themeQuick');
  if (quick) quick.addEventListener('click', function () { setTheme(THEMES[(THEMES.indexOf(theme) + 1) %% THEMES.length]); });
  applyTheme();

  """ % json.dumps(IDS)
js = head_js + tail

prepaint = ("(function(){try{var s=JSON.parse(localStorage.getItem('kurdshare-manual-v1')||'{}');var t=s&&s.theme;var L=%s;"
            "var d=window.matchMedia&&window.matchMedia('(prefers-color-scheme: dark)').matches;"
            "document.documentElement.setAttribute('data-theme',L.indexOf(t)!==-1?t:(d?'dusk':'sun'));}catch(e){}})();") % json.dumps(IDS)

body = "".join(SECTIONS)
page = f"""<!DOCTYPE html>
<html lang="fa" dir="rtl">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1, viewport-fit=cover">
<meta http-equiv="Content-Security-Policy" content="default-src 'none'; style-src 'unsafe-inline'; script-src 'unsafe-inline'; font-src data:; img-src data:; base-uri 'none'; form-action 'none'">
<title>راهنمای Kurd-Share — ساخت، تست و نگهداری</title>
<style>
@font-face{{font-family:"Vazirmatn";font-weight:100 900;font-style:normal;font-display:swap;src:url(data:font/woff2;base64,{font}) format("woff2")}}

{theme_css()}

{base}</style>
<script>{prepaint}</script>
</head>
<body>
<a class="skip" href="#main">پرش به محتوا</a>

<header class="topbar">
  <button id="menuBtn" type="button" aria-label="باز کردن فهرست" aria-controls="sidebar" aria-expanded="false">☰</button>
  <b>راهنمای Kurd-Share</b>
  <button id="themeQuick" type="button" aria-label="تغییر تم">◐</button>
</header>
<div id="scrim" class="scrim"></div>

<div class="layout">
<aside id="sidebar" class="sidebar" aria-label="فهرست راهنما">
  <div class="brand">
    <div class="logo" aria-hidden="true">{sun_svg()}</div>
    <div><b>Kurd-Share</b><small>راهنمای ساخت و نگهداری</small></div>
  </div>
  <div class="search">
    <input id="q" type="search" placeholder="جستجو در فهرست…" aria-label="جستجو در فهرست" autocomplete="off">
    <kbd aria-hidden="true">/</kbd>
  </div>
  <nav id="toc" class="toc" aria-label="بخش‌ها"></nav>
  <div class="theme" role="group" aria-label="تم">
    {theme_buttons()}
  </div>
  <div class="sfoot">نسخه‌ی پروژه {VERSION} · مستندات به‌روز با کد</div>
</aside>

<main id="main"><div class="page">
<div class="hero">
  <h1>راهنمای Kurd-Share</h1>
  <p>همه‌چیز برای ساختن APK با GitHub Actions، نصب، تست، پیدا کردن علت مشکل و نگهداری پروژه؛ در یک صفحه و بدون اینترنت.</p>
  <div class="badges">
    <span class="badge">Android 7.0 به بالا</span>
    <span class="badge">Kotlin + Jetpack Compose</span>
    <span class="badge">ساخت با GitHub Actions</span>
    <span class="badge">فارسی · کوردی · English</span>
    <span class="badge">۵ تم</span>
  </div>
  <a class="cta" href="#whatsnew">چه چیزی جدید است</a>
  <a class="cta" style="background:var(--surface-2);color:var(--text);border:1px solid var(--line);margin-inline-start:10px" href="#troubleshoot">مشکل دارم؟</a>
</div>

{body}</div></main>
</div>
<script>
{js}
</script>
</body>
</html>
"""
open(os.path.join(HERE, "..", "Manual.html"), "w", encoding="utf-8").write(page)
print("size KB:", len(page.encode())//1024)
