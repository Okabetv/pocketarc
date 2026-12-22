// Only for the preview: jump to any screen and see the site as another device would.
{
  const bar = document.createElement('div');
  bar.id = 'preview';
  bar.innerHTML = `<b>Anteprima</b>
    <label>Schermata <select id="pvpage">${[['home', 'Inizio'], ['scarica', 'Scarica'], ['guida', 'Guida'], ['novita', 'Novità'], ['aiuto', 'Aiuto'], ['privacy', 'Privacy'], ['crediti', 'Crediti'], ['pagina-sbagliata', 'Pagina non trovata']].map(([v, n]) => `<option value="${v}">${n}</option>`).join('')}</select></label>
    <label>Come da <select id="pvdevice">${[['play', 'Android'], ['ios', 'iPhone'], ['win', 'Windows'], ['mac', 'Mac']].map(([v, n]) => `<option value="${v}">${n}</option>`).join('')}</select></label>`;
  document.body.prepend(bar);
  const pages = bar.querySelector('#pvpage'), dev = bar.querySelector('#pvdevice');
  const sync = () => { const h = location.hash.slice(1) || 'home'; pages.value = Object.hasOwn(retrodex.PAGES, h) ? h : 'pagina-sbagliata'; };
  dev.value = retrodex.getDevice();
  sync();
  pages.addEventListener('change', () => { location.hash = pages.value; });
  dev.addEventListener('change', () => retrodex.setDevice(dev.value));
  addEventListener('hashchange', sync);
}
