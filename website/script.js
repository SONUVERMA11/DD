/* DD – Deep Downloader · landing page behaviour */
(() => {
  // Mobile nav
  const toggle = document.getElementById('navToggle');
  const links = document.getElementById('navLinks');
  if (toggle && links) {
    toggle.addEventListener('click', () => {
      const open = links.classList.toggle('open');
      toggle.setAttribute('aria-expanded', String(open));
    });
    links.querySelectorAll('a').forEach(a => a.addEventListener('click', () => links.classList.remove('open')));
  }

  // Copy buttons
  document.querySelectorAll('[data-copy]').forEach(btn => {
    btn.addEventListener('click', async () => {
      try {
        await navigator.clipboard.writeText(btn.dataset.copy.replace(/\\n|\n/g, '\n'));
        const old = btn.textContent; btn.textContent = 'Copied'; setTimeout(() => (btn.textContent = old), 1400);
      } catch { /* clipboard blocked: leave the button alone */ }
    });
  });

  // Latest release: point download buttons straight at the APK and show version + size.
  const fmt = b => (b > 1048576 ? (b / 1048576).toFixed(1) + ' MB' : Math.round(b / 1024) + ' KB');
  fetch('https://api.github.com/repos/SONUVERMA11/DD/releases/latest', { headers: { Accept: 'application/vnd.github+json' } })
    .then(r => (r.ok ? r.json() : null))
    .then(rel => {
      if (!rel) return;
      const tag = (rel.tag_name || '').replace(/^v/, '');
      if (tag) document.querySelectorAll('[data-version]').forEach(el => (el.textContent = tag));
      const apks = (rel.assets || []).filter(a => /\.apk$/i.test(a.name));
      const apk = apks.find(a => /release/i.test(a.name)) || apks[0];
      if (!apk) return;
      document.querySelectorAll('[data-download]').forEach(a => (a.href = apk.browser_download_url));
      document.querySelectorAll('[data-size]').forEach(el => (el.textContent = fmt(apk.size)));
    })
    .catch(() => { /* offline or rate-limited: buttons keep the releases page link */ });
})();
