/* ---------- فهرست کناری ---------- */
  var sections = [].slice.call(document.querySelectorAll('main section[data-title]'));
  var toc = document.getElementById('toc');
  var links = [];
  var lastGroup = null, groupEl = null;
  sections.forEach(function (sec, i) {
    var g = sec.getAttribute('data-group') || '';
    if (g !== lastGroup) {
      groupEl = document.createElement('div'); groupEl.className = 'grp'; groupEl.textContent = g;
      toc.appendChild(groupEl); lastGroup = g;
    }
    var a = document.createElement('a'); a.href = '#' + sec.id;
    var n = document.createElement('span'); n.className = 'n'; n.textContent = fa(i + 1);
    var t = document.createElement('span'); t.textContent = sec.getAttribute('data-title');
    a.appendChild(n); a.appendChild(t);
    a._key = (sec.getAttribute('data-title') + ' ' + (sec.getAttribute('data-k') || '')).toLowerCase();
    a._group = groupEl; a._sec = sec;
    toc.appendChild(a); links.push(a);
    var h2 = sec.querySelector('h2');
    if (h2) { var b = document.createElement('span'); b.className = 'n'; b.textContent = fa(i + 1); h2.insertBefore(b, h2.firstChild); }
  });

  var q = document.getElementById('q');
  function filter() {
    var v = (q.value || '').trim().toLowerCase();
    var shown = {};
    links.forEach(function (a) {
      var ok = !v || a._key.indexOf(v) !== -1;
      a.hidden = !ok;
      if (ok) shown[links.indexOf(a)] = true;
    });
    var groups = [].slice.call(toc.querySelectorAll('.grp'));
    groups.forEach(function (g) {
      var any = links.some(function (a) { return a._group === g && !a.hidden; });
      g.hidden = !any;
    });
  }
  q.addEventListener('input', filter);
  document.addEventListener('keydown', function (e) {
    var tag = (e.target && e.target.tagName) || '';
    if (e.key === '/' && tag !== 'INPUT' && tag !== 'TEXTAREA') { e.preventDefault(); openSidebar(); q.focus(); }
    if (e.key === 'Escape') closeSidebar();
  });

  /* ---------- باز و بسته شدن فهرست در موبایل ---------- */
  var sidebar = document.getElementById('sidebar');
  var scrim = document.getElementById('scrim');
  var menuBtn = document.getElementById('menuBtn');
  function isMobile() { return window.matchMedia && window.matchMedia('(max-width: 900px)').matches; }
  function openSidebar() { if (!isMobile()) return; sidebar.classList.add('open'); scrim.classList.add('open'); menuBtn.setAttribute('aria-expanded', 'true'); }
  function closeSidebar() { sidebar.classList.remove('open'); scrim.classList.remove('open'); if (menuBtn) menuBtn.setAttribute('aria-expanded', 'false'); }
  if (menuBtn) menuBtn.addEventListener('click', function () { sidebar.classList.contains('open') ? closeSidebar() : openSidebar(); });
  scrim.addEventListener('click', closeSidebar);
  toc.addEventListener('click', function (e) { if (e.target.closest && e.target.closest('a')) closeSidebar(); });

  /* ---------- هایلایت بخش جاری ---------- */
  function setCurrent(id) {
    links.forEach(function (a) {
      if (a.getAttribute('href') === '#' + id) a.setAttribute('aria-current', 'true'); else a.removeAttribute('aria-current');
    });
  }
  if ('IntersectionObserver' in window) {
    var io = new IntersectionObserver(function (entries) {
      entries.forEach(function (en) { if (en.isIntersecting) setCurrent(en.target.id); });
    }, { rootMargin: '-15% 0px -75% 0px', threshold: 0 });
    sections.forEach(function (s) { io.observe(s); });
  }
  if (sections.length) setCurrent(sections[0].id);

  /* ---------- بلوک‌های کد: رنگ کامنت، برچسب زبان، دکمه‌ی کپی ---------- */
  function colorize(code) {
    var lines = code.textContent.split('\n');
    code.textContent = '';
    lines.forEach(function (line, idx) {
      var m = /(^|\s)#.*$/.exec(line);
      if (m) {
        var start = m.index + (m[1] ? m[1].length : 0);
        code.appendChild(document.createTextNode(line.slice(0, start)));
        var sp = document.createElement('span'); sp.className = 'c'; sp.textContent = line.slice(start);
        code.appendChild(sp);
      } else {
        code.appendChild(document.createTextNode(line));
      }
      if (idx < lines.length - 1) code.appendChild(document.createTextNode('\n'));
    });
  }
  function copyText(text, done) {
    function fallback() {
      var ta = document.createElement('textarea'); ta.value = text; ta.setAttribute('readonly', '');
      ta.style.position = 'fixed'; ta.style.opacity = '0'; document.body.appendChild(ta); ta.select();
      var ok = false; try { ok = document.execCommand('copy'); } catch (e) { ok = false; }
      document.body.removeChild(ta); done(ok);
    }
    if (navigator.clipboard && navigator.clipboard.writeText) navigator.clipboard.writeText(text).then(function () { done(true); }, fallback);
    else fallback();
  }
  [].slice.call(document.querySelectorAll('.codewrap')).forEach(function (wrap) {
    var pre = wrap.querySelector('pre'); if (!pre) return;
    var code = pre.querySelector('code') || pre;
    var lang = pre.getAttribute('data-lang') || '';
    if (lang === 'bash' || lang === 'powershell') colorize(code);
    if (lang) { var l = document.createElement('span'); l.className = 'lang'; l.textContent = lang; wrap.appendChild(l); }
    var btn = document.createElement('button'); btn.type = 'button'; btn.className = 'copy'; btn.textContent = 'کپی';
    btn.setAttribute('aria-label', 'کپی کردن این بلوک کد');
    btn.addEventListener('click', function () {
      copyText(code.textContent, function (ok) {
        btn.textContent = ok ? 'کپی شد ✓' : 'کپی نشد';
        setTimeout(function () { btn.textContent = 'کپی'; }, 1600);
      });
    });
    wrap.appendChild(btn);
  });

  /* ---------- چک‌لیست‌ها ---------- */
  [].slice.call(document.querySelectorAll('.cl')).forEach(function (cl) {
    var id = cl.getAttribute('data-cl');
    var inputs = [].slice.call(cl.querySelectorAll('input[type="checkbox"]'));
    var bar = cl.querySelector('.bar i'), count = cl.querySelector('.cl-count'), reset = cl.querySelector('.reset');
    function refresh() {
      var done = inputs.filter(function (i) { return i.checked; }).length;
      if (bar) bar.style.width = (inputs.length ? Math.round(done * 100 / inputs.length) : 0) + '%';
      if (count) count.textContent = fa(done) + ' از ' + fa(inputs.length);
    }
    inputs.forEach(function (inp) {
      var k = id + ':' + inp.getAttribute('data-id');
      inp.checked = state.checks[k] === true;
      inp.addEventListener('change', function () { if (inp.checked) state.checks[k] = true; else delete state.checks[k]; save(); refresh(); });
    });
    if (reset) reset.addEventListener('click', function () {
      inputs.forEach(function (inp) { inp.checked = false; delete state.checks[id + ':' + inp.getAttribute('data-id')]; });
      save(); refresh();
    });
    refresh();
  });
})();
