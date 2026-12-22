// Pages, components and navigation. No framework, no build step.
{
  const VERSION = '0.2.17';
  const REPO = 'https://github.com/nelloascioneweb/retrodex';
  // A link that doesn't exist yet is null: its button explains it instead of leading nowhere.
  const LINKS = {
    play: 'https://play.google.com/store/apps/details?id=io.github.nelloascioneweb.retrodex',
    apk: `${REPO}/releases/latest`,
    win: null, mac: null, discord: null,
    privacy: `${REPO}/blob/main/docs/privacy-policy.md`,
  };

  const $ = (q, root = document) => root.querySelector(q);
  const $$ = (q, root = document) => [...root.querySelectorAll(q)];
  const store = {
    get(k, d) { try { return JSON.parse(localStorage.getItem('retrodex.' + k)) ?? d; } catch { return d; } },
    set(k, v) { try { localStorage.setItem('retrodex.' + k, JSON.stringify(v)); } catch { /* private window */ } },
  };

  let lang = store.get('lang', null) ?? (LANGS.find((l) => (navigator.language || '').startsWith(l)) || 'en');
  if (!LANGS.includes(lang)) lang = 'en';
  let found = store.get('found', []).filter((n) => CREATURES.includes(n));
  const at = (list) => list[LANGS.indexOf(lang)];
  const t = (key, vars = {}) => Object.entries(vars).reduce((s, [k, v]) => s.replace(`{${k}}`, v), at(STRINGS[key]));

  function guessDevice() {
    const ua = navigator.userAgent;
    if (/iPhone|iPad|iPod/.test(ua) || (/Mac/.test(ua) && navigator.maxTouchPoints > 1)) return 'ios';
    if (/Android/.test(ua)) return 'play';
    return /Mac/.test(ua) ? 'mac' : 'win';
  }
  let device = guessDevice();
  const deviceName = () => ({ play: 'Android', apk: 'Android', ios: 'iPhone', win: 'Windows', mac: 'Mac' }[device]);

  /* ---------- pieces ---------- */

  const ICONS = {
    play: ['#160B3A', ['............', '.#..........', '.###........', '.#####......', '.#######....', '.#########..', '.#########..', '.#######....', '.#####......', '.###........', '.#..........', '............']],
    apk: ['#160B3A', ['..#......#..', '...#....#...', '..########..', '.##########.', '.##.####.##.', '.##########.', '............', '.##########.', '.##########.', '.##########.', '.##########.', '..########..']],
    ios: ['#160B3A', ['..########..', '..#......#..', '..#......#..', '..#......#..', '..#......#..', '..#......#..', '..#......#..', '..#......#..', '..#......#..', '..########..', '..###..###..', '..########..']],
    win: ['#160B3A', ['............', '.#####.####.', '.#####.####.', '.#####.####.', '.#####.####.', '............', '.#####.####.', '.#####.####.', '.#####.####.', '.#####.####.', '............', '............']],
    mac: ['#160B3A', ['............', '..########..', '..#......#..', '..#......#..', '..#......#..', '..#......#..', '..#......#..', '..########..', '............', '############', '.##########.', '............']],
  };
  const icon = (name) => {
    const [color, rows] = ICONS[name];
    return `<svg viewBox="0 0 12 12" class="icon" aria-hidden="true" shape-rendering="crispEdges" fill="${color}">${rows.flatMap((r, y) => [...r].map((c, x) => (c === '#' ? `<path d="M${x} ${y}h1v1h-1z"/>` : ''))).join('')}</svg>`;
  };
  const scene = (name, w, h) => `<canvas class="scene ${name}" data-scene="${name}" width="${w}" height="${h}" aria-hidden="true"></canvas>`;
  const critter = (name) => `<button class="critter" data-meet="${name}" aria-label="${at(CREATURE_HINT[name])}"><canvas data-sprite="${name}"></canvas></button>`;
  const outside = 'target="_blank" rel="noopener"';

  const platforms = () => ['play', 'apk', 'ios', 'win', 'mac'];
  const cap = (s) => s[0].toUpperCase() + s.slice(1);
  function card(p) {
    const mine = p === device;
    return `<li class="card ${mine ? 'mine' : ''}">
      <span class="tile">${icon(p)}</span>
      <div><h3>${t(p)}</h3>${mine ? `<span class="tag">${t('yours')}</span>` : ''}<p>${t(p + 'T')}</p></div>
      <button class="btn ${mine ? '' : 'quiet'}" data-get="${p}">${t('btn' + cap(p))}</button></li>`;
  }
  const cards = () => `<ul class="cards">${[...platforms()].sort((a, b) => (b === device) - (a === device)).map(card).join('')}</ul>`;
  const faq = (list) => list.map((q) => { const [a, b] = at(q); return `<details><summary>${a}</summary><p>${b}</p></details>`; }).join('');
  const day = (d) => new Date(d + 'T12:00:00').toLocaleDateString(lang, { day: 'numeric', month: 'long', year: 'numeric' });
  const notes = (n) => `<ul class="ticks">${at(n.items).map((i) => `<li>${i}</li>`).join('')}</ul>`;
  const steps = (p) => `<ol class="steps">${at(STRINGS['install' + cap(p)]).map((s) => `<li>${s}</li>`).join('')}</ol>`;
  const phone = (img, alt) => `<div class="phone"><img src="img/${img}-${lang}.webp" width="547" height="970" alt="${alt}"></div>`;

  /* ---------- pages ---------- */

  const FEATURES = [1, 2, 3, 4, 5];
  const PAGES = {
    home: () => `
      <section class="hero">
        <canvas id="world" tabindex="0" role="application" aria-label="${t('worldLabel')}"></canvas>
        <div class="intro"><div>
          <h1>${t('heroTitle')}</h1>
          <p>${t('heroText')}</p>
          <div class="row"><button class="btn big" data-get="${device}">${device === 'ios' ? t('btnIos') : t('getFor', { x: deviceName() })}</button><a class="btn quiet big" href="#scarica">${t('allVersions')}</a></div>
          <small>${t('heroNote')}</small>
        </div></div>
        <p class="hint">${matchMedia('(pointer: coarse)').matches ? t('worldHint') : t('worldHintKeys')}</p>
      </section>
      <section class="band night"><div class="wrap">
        <h2>${t('howTitle')}</h2>
        <ol class="how">${[['files', 1], ['machine', 2], ['play', 3]].map(([s, n]) => `<li>${scene(s, 120, 96)}<h3>${t('how' + n)}</h3><p>${t(`how${n}t`)}</p></li>`).join('')}</ol>
      </div></section>
      <section class="band mint"><div class="wrap duo">
        <div><h2>${t('cloudTitle')}</h2><p class="lead">${t('cloudText')}</p><ul class="plain">${[1, 2, 3].map((n) => `<li>${t('cloud' + n)}</li>`).join('')}</ul></div>
        ${scene('cloud', 290, 128)}
      </div></section>
      <section class="band night"><div class="wrap duo bag">
        <figure>${phone('library', t('screenAlt'))}<figcaption>${t('screenNote')}</figcaption></figure>
        <div><h2>${t('featTitle')}</h2><ul class="menu" role="list">${FEATURES.map((n) => `<li><h3>${t('feat' + n)}</h3><p>${t(`feat${n}t`)}</p></li>`).join('')}</ul></div>
      </div></section>
      <section class="band violet"><div class="wrap">
        <h2>${t('getTitle')}</h2><p class="lead">${t('getText', { v: VERSION })}</p>${cards()}<p class="fine">${t('noGames')}</p>
      </div></section>
      <section class="band pale"><div class="wrap duo top">
        <div><h2>${t('newsLast', { v: VERSION })}</h2>${notes(NEWS[0])}<a class="more" href="#novita">${t('newsAll')}</a></div>
        <div><h2>${t('faqTitle')}</h2>${faq(FAQ.slice(0, 4))}<a class="more" href="#aiuto">${t('faqAll')}</a></div>
      </div></section>`,

    scarica: () => `
      <section class="band violet first"><div class="wrap">
        <div class="head"><div><h1>${t('getTitle')}</h1><p class="lead">${t('getText', { v: VERSION })}</p></div>${critter('muschiotto')}</div>
        ${cards()}<p class="fine">${t('noGames')}</p>
      </div></section>
      <section class="band pale"><div class="wrap">
        <h2>${t('installTitle')}</h2>
        <div class="install">${platforms().map((p) => `<article><h3>${icon(p)}${t(p)}</h3>${steps(p)}</article>`).join('')}</div>
      </div></section>`,

    guida: () => `
      <section class="band night first"><div class="wrap">
        <h1>${t('guideTitle')}</h1><p class="lead">${t('guideText')}</p>
        <ol class="guide">
          <li><div><h2>${t('g1')}</h2><p>${t('g1t')}</p><button class="btn quiet" data-discord>${t('discordBtn')}</button></div></li>
          <li><div><h2>${t('g2')}</h2><p>${t('g2t')}</p><p class="warn">${t('g2w')}</p></div>${scene('files', 120, 96)}</li>
          <li><div><h2>${t('g3')}</h2><p>${t('g3t')}</p><p class="warn">${t('g3w')}</p></div>${phone('add', t('addAlt'))}</li>
          <li><div><h2>${t('g4')}</h2><p>${t('g4t')}</p></div>${pad()}</li>
          <li><div><h2>${t('g5')}</h2><p>${t('g5t')}</p></div>${scene('cloud', 290, 128)}</li>
        </ol>
        <div class="end">${critter('gocciolo')}<a class="btn big" href="#scarica">${t('navGet')}</a></div>
      </div></section>`,

    novita: () => `
      <section class="band night first"><div class="wrap narrow">
        <h1>${t('newsTitle')}</h1><p class="lead">${t('newsText')}</p>
        <ol class="log">${NEWS.map((n) => `<li><div><b>${n.v}</b>${n.soon ? `<span class="tag">${t('soon')}</span>` : `<time datetime="${n.d}">${day(n.d)}</time>`}</div>${notes(n)}</li>`).join('')}</ol>
        <a class="more" href="${REPO}/releases" ${outside}>${t('newsOld')}</a>
      </div></section>`,

    aiuto: () => `
      <section class="band pale first"><div class="wrap narrow">
        <h1>${t('helpTitle')}</h1>
        <input id="search" type="search" placeholder="${t('search')}" aria-label="${t('search')}" autocomplete="off">
        <div id="faq">${faq(FAQ)}</div><p id="none" hidden>${t('searchNone')}</p>
      </div></section>
      <section class="band violet"><div class="wrap duo top">
        <div><h2>${t('reportTitle')}</h2><p class="lead">${t('reportText')}</p></div>
        <div><h2>${t('discordTitle')}</h2><p class="lead">${t('discordText')}</p><button class="btn" data-discord>${t('discordBtn')}</button></div>
      </div></section>`,

    privacy: () => `
      <section class="band pale first"><div class="wrap narrow">
        <h1>${t('privTitle')}</h1><p class="lead">${t('privText')}</p>
        <dl class="facts">${[1, 2, 3, 4].map((n) => `<div><dt>${t('priv' + n)}</dt><dd>${t(`priv${n}t`)}</dd></div>`).join('')}</dl>
        <p>${t('privSite')}</p><a class="more" href="${LINKS.privacy}" ${outside}>${t('privFull')}</a>
      </div></section>`,

    crediti: () => `
      <section class="band night first"><div class="wrap narrow credits">
        <h1>${t('credTitle')}</h1>
        <dl>${[['cred1', 'niohammer'], ['cred2', 'itsDEEZ'], ['cred3', 'mkxp-z', 'Ancurio, Struma, warmwinter'], ['cred4', 'mGBA', 'melonDS DS'], ['cred5', 'FluidSynth', 'GeneralUser GS, S. Christian Collins'], ['cred6', 'SteamGridDB'], ['cred7', 'Claude']].map(([k, a, b]) => `<div><dt>${t(k)}</dt><dd>${a}${b ? `<small>${b}</small>` : ''}</dd></div>`).join('')}</dl>
        <p class="lead">${t('credEnd')}</p><a class="more" href="${REPO}" ${outside}>${t('credOpen')}</a>
      </div></section>`,

    persi: () => `
      <section class="band night first"><div class="wrap lostpage">
        <div class="lostart">${scene('lost', 300, 130)}${critter('glitcho')}</div>
        <h1>${t('lostTitle')}</h1><p class="lead">${t('lostText')}</p><a class="btn big" href="#home">${t('lostBtn')}</a>
      </div></section>`,
  };

  function pad() {
    return `<div class="pad"><div class="keys">
      <button class="dpad" data-pad="D" aria-label="${t('padD')}"><i></i></button>
      <div class="abx">${['X', 'A', 'B'].map((k) => `<button data-pad="${k}" class="k${k}">${k}</button>`).join('')}</div></div>
      <p class="say" aria-live="polite">${t('padStart')}</p></div>`;
  }

  const NAV = [['guida', 'navGuide'], ['novita', 'navNews'], ['aiuto', 'navHelp']];
  const langMenu = (id) => `<label class="lang"><span class="sr">${t('language')}</span><select id="${id}">${LANGS.map((l, i) => `<option value="${l}" ${l === lang ? 'selected' : ''}>${LANG_NAMES[i]}</option>`).join('')}</select></label>`;
  const header = () => `
    <a class="brand" href="#home"><img src="img/logo.png" width="40" height="40" alt="">Retrodex</a>
    <nav aria-label="${t('menu')}">${NAV.map(([p, k]) => `<a href="#${p}">${t(k)}</a>`).join('')}</nav>
    ${langMenu('lang')}
    <a class="btn get" href="#scarica">${t('navGet')}</a>
    <button class="btn quiet burger" id="burger" aria-expanded="false" aria-controls="drawer">${t('menu')}</button>
    <div id="drawer" hidden>${[['home', 'navHome'], ['scarica', 'navGet'], ...NAV].map(([p, k]) => `<a href="#${p}">${t(k)}</a>`).join('')}${langMenu('lang2')}</div>`;
  const footer = () => `
    ${scene('camp', 400, 90)}
    <div class="ground"><div class="wrap">
      <div class="cols">
        <div><a class="brand" href="#home"><img src="img/logo.png" width="48" height="48" alt="">Retrodex</a><p>${t('footText')}</p>
          <button class="btn quiet" id="dex">${t('dex')} <b>${found.length}/${CREATURES.length}</b></button></div>
        <div><h2>${t('footSite')}</h2>${[['scarica', 'navGet'], ...NAV].map(([p, k]) => `<a href="#${p}">${t(k)}</a>`).join('')}</div>
        <div><h2>${t('footProject')}</h2><button class="link" data-discord>Discord</button><a href="${REPO}" ${outside}>${t('footCode')}</a><a href="#crediti">${t('footCredits')}</a><a href="#privacy">${t('footPrivacy')}</a></div>
      </div>
      <p class="legal">${t('footLegal')}</p><p class="legal">${t('footMade')}</p>
    </div></div>`;

  /* ---------- windows ---------- */

  const box = $('#box');
  function open(html, cls = '') {
    box.className = cls;
    box.innerHTML = `${html}<button class="shut" data-shut aria-label="${t('close')}">×</button>`;
    paintSprites(box);
    if (!box.open) box.showModal();
  }
  const shut = () => box.open && box.close();
  box.addEventListener('click', (e) => { if (e.target === box) shut(); });

  function getWindow(p) {
    // iPhone and iPad are in a closed test: people ask to join on Discord.
    if (p === 'ios') return open(`<h2>${icon(p)}${t('dlTester')}</h2>${steps(p)}<button class="btn" data-discord>${t('discordBtn')}</button>`);
    const ready = LINKS[p], page = p === 'play';
    open(`<h2>${icon(p)}${t(page ? 'dlOpen' : 'dlTitle')}</h2>${steps(p)}
      ${ready ? `<a class="btn" href="${ready}" ${outside}>${t(page ? 'btn' + cap(p) : 'dlRetry')}</a>` : `<p class="warn">${t('dlSoon')}</p>`}`);
  }

  function dexWindow() {
    open(`<h2>${t('dex')} ${found.length}/${CREATURES.length}</h2><p>${t(found.length === CREATURES.length ? 'dexAll' : 'dexText')}</p>
      <ul class="dex">${CREATURES.map((n) => { const has = found.includes(n); return `<li class="${has ? '' : 'dark'}"><canvas data-sprite="${n}" ${has ? '' : 'data-shade="#160B3A"'}></canvas><b>${has ? cap(n) : '?'}</b><span>${at((has ? CREATURE_TEXT : CREATURE_HINT)[n])}</span></li>`; }).join('')}</ul>
      ${found.length ? `<button class="link" id="dexreset">${t('dexReset')}</button>` : ''}`, 'wide');
  }

  let meeting = false;
  function meet(name) {
    if (meeting || box.open) return;
    meeting = true;
    const isNew = !found.includes(name);
    if (isNew) { found = [...found, name]; store.set('found', found); $('#dex b').textContent = `${found.length}/${CREATURES.length}`; }
    const show = () => {
      wipe.className = ''; meeting = false;
      open(`<div class="stage"><canvas data-sprite="${name}" class="${isNew ? 'reveal' : ''}"></canvas></div>
        <div class="speech"><h2>${t(isNew ? 'meetNew' : 'meetOld', { x: cap(name) })}</h2><p>${at(CREATURE_TEXT[name])}</p></div>
        <div class="row"><button class="btn" data-shut>${t('meetGo')}</button><button class="btn quiet" id="seedex">${t('dexOpen')} ${found.length}/${CREATURES.length}</button></div>`, 'meet');
    };
    const wipe = $('#wipe');
    if (calm.matches) show(); else { wipe.className = 'go'; setTimeout(show, 760); }
  }

  /* ---------- drawing the page ---------- */

  function paintSprites(root) {
    $$('canvas[data-sprite]', root).forEach((c) => {
      const s = sprite(c.dataset.sprite, { shade: c.dataset.shade || '' });
      c.width = s.width; c.height = s.height; c.getContext('2d').drawImage(s, 0, 0);
    });
  }

  let undo = [], page = '';
  function render(toTop) {
    const wanted = location.hash.slice(1) || 'home';
    const next = Object.hasOwn(PAGES, wanted) ? wanted : 'persi';
    undo.forEach((f) => f()); undo = [];
    page = next;
    document.documentElement.lang = lang;
    $('#skip').textContent = t('skip');
    $('header').innerHTML = header(); $('main').innerHTML = PAGES[page](); $('footer').innerHTML = footer();
    $$(`header a[href="#${page}"]`).forEach((a) => a.setAttribute('aria-current', 'page'));
    paintSprites(document);
    $$('canvas[data-scene]').forEach((c) => undo.push(mountScene(c)));
    if ($('#world')) { const w = new World($('#world'), { onMeet: meet, onPlay: () => { $('.hint').hidden = true; } }); self.world = w; undo.push(() => w.destroy()); }
    if (toTop) scrollTo(0, 0);
  }

  document.addEventListener('click', (e) => {
    const on = (q) => e.target.closest(q);
    let el;
    if ((el = on('[data-get]'))) getWindow(el.dataset.get);
    else if (on('[data-discord]')) { if (LINKS.discord) location.href = LINKS.discord; else open(`<h2>${t('discordTitle')}</h2><p>${t('discordText')}</p><p class="warn">${t('discordSoon')}</p>`); }
    else if ((el = on('[data-meet]'))) meet(el.dataset.meet);
    else if ((el = on('[data-pad]'))) { $$('[data-pad]').forEach((b) => b.classList.toggle('on', b === el)); $('.say').textContent = t('pad' + el.dataset.pad); }
    else if (on('[data-shut]')) shut();
    else if (on('#dex') || on('#seedex')) dexWindow();
    else if (on('#dexreset')) { found = []; store.set('found', found); $('#dex b').textContent = `0/${CREATURES.length}`; dexWindow(); }
    const burger = $('#burger'), drawer = $('#drawer');
    if (on('#burger')) { drawer.hidden = !drawer.hidden; burger.setAttribute('aria-expanded', !drawer.hidden); } else if (!on('#drawer') || on('#drawer a')) { drawer.hidden = true; burger.setAttribute('aria-expanded', 'false'); }
  });
  document.addEventListener('keydown', (e) => { if (e.key === 'Escape' && !$('#drawer').hidden) { $('#drawer').hidden = true; $('#burger').setAttribute('aria-expanded', 'false'); $('#burger').focus(); } });
  document.addEventListener('change', (e) => {
    if (e.target.matches('#lang, #lang2')) { lang = e.target.value; store.set('lang', lang); render(); }
  });
  document.addEventListener('input', (e) => {
    if (e.target.id !== 'search') return;
    const plain = (s) => s.normalize('NFD').replace(/[\u0300-\u036f]/g, '').toLowerCase();
    const words = plain(e.target.value).split(/\s+/).filter(Boolean);
    let left = 0;
    $$('#faq details').forEach((d) => { const ok = words.every((w) => plain(d.textContent).includes(w)); d.hidden = !ok; left += ok; });
    $('#none').hidden = left > 0;
  });
  addEventListener('hashchange', () => { if (location.hash === '#main') return; shut(); render(true); });

  // The preview bar uses these; the real site doesn't load it.
  self.retrodex = { getDevice: () => device, setDevice(d) { device = d; render(); }, PAGES };
  render();
}
