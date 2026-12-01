/**
 * NEOGRAM DESKTOP ENGINE (Windows 10/11 & Linux Mint)
 * Full feature parity with Android Neogram v6:
 *  - Pure AMOLED Black default + 5 curated dark gradients + Custom Wallpaper with auto screen-res check
 *  - 8 Liquid Glass presets + translucent glass bubbles + Exo 2 geometric Ukrainian font
 *  - Real MTProto Ghost Mode (synced to GramJS worker via BroadcastChannel) + AdBlock
 *  - Real MTProto Anti-Delete & Edit History Vault (inline badge + persistent Vault viewer)
 *  - 120Hz Zero-Flicker Liquid Typing, Ghost-Glyph Deletion Shatter & Spring Mercury Cursor
 *  - Laptop Optimization Engine (Auto / Max / Eco) + Native Rust RAM Trimmer + Boss Key (Ctrl+Alt+H)
 *  - Accidental Call Confirmation Guard
 */
(function () {
  'use strict';

  const CONFIG_KEY = 'neogram_desktop_config_v6';
  const VAULT_KEY = 'neogram_desktop_vault_v6';
  const CUSTOM_BG_KEY = 'neogram_desktop_custom_bg_v6';

  const GLASS_PRESETS = [
    'MusicFlow Crystal (Чисте скло)',
    'Crystal Clear (Кришталь)',
    'Crystal Aqua (Аква)',
    'Biolume Mint (М\'ята)',
    'Nebula Violet (Фіолет)',
    'Smoked Titanium (Титан)',
    'Obsidian OLED (Обсидіан)',
    'Rose Quartz (Кварц)',
  ];

  const BACKDROP_THEMES = [
    'Чистий чорний (За замовчуванням)',
    'Midnight Sapphire (Сапфіровий)',
    'Aurora Emerald (Смарагдовий)',
    'Velvet Amethyst (Аметист)',
    'Obsidian Silver (Срібний)',
    'Crimson Carbon (Рубіновий)',
    'Своє фото з комп\'ютера',
  ];

  const BADGE_STYLES = ['🗑 видалено', 'deleted', '👻 стерто', '✦ збережено', '🗑'];
  const PERF_MODES = ['Авто (Розумна оптимізація)', 'Максимум (120Hz)', 'Еко (Для слабких ноутбуків)'];
  const GHOST_MODES = [
    'Вимкнено (Звичайний)',
    '1. Легкий (До відповіді / реакції)',
    '2. Суворий (Не читати навіть після відповіді)',
    '3. Абсолютний Привид (Повна невидимість)',
  ];

  const DEFAULT_CONFIG = {
    liquidGlass: true,
    glassPreset: 0,
    backdropTheme: 0, // Pure AMOLED Black by default!
    customFont: true, // Exo 2 bold geometric Ukrainian font!
    motionBlur: false, // Zero-lag by default on laptops (can toggle ON on strong PCs!)
    glassBubbles: true,
    glassOpacity: 82,
    liquidText: true,
    perfMode: 0, // 0=Auto, 1=Max, 2=Eco
    ghostModeLevel: 0, // 0=Off, 1=Light, 2=Strict, 3=Total
    ghostMode: false,
    ghostHideRead: true,
    ghostHideStories: true,
    ghostHideTyping: true,
    ghostHideOnline: true,
    antiDelete: true,
    saveEdits: true,
    badgeStyle: 0,
    confirmCall: true,
    adBlock: true,
  };

  function loadConfig() {
    try {
      const raw = localStorage.getItem(CONFIG_KEY);
      return raw ? { ...DEFAULT_CONFIG, ...JSON.parse(raw) } : { ...DEFAULT_CONFIG };
    } catch {
      return { ...DEFAULT_CONFIG };
    }
  }

  let cfg = loadConfig();

  function loadVault() {
    try {
      const raw = localStorage.getItem(VAULT_KEY);
      return raw ? JSON.parse(raw) : [];
    } catch {
      return [];
    }
  }

  let vault = loadVault();
  const bc = typeof BroadcastChannel !== 'undefined' ? new BroadcastChannel('neogram_config') : null;

  function syncWorkerConfig() {
    const lvl = typeof cfg.ghostModeLevel === 'number' ? cfg.ghostModeLevel : (cfg.ghostMode ? 3 : 0);
    const payload = {
      ghostModeLevel: lvl,
      ghostMode: lvl > 0,
      ghostHideRead: cfg.ghostHideRead,
      ghostHideStories: cfg.ghostHideStories,
      ghostHideTyping: cfg.ghostHideTyping,
      ghostHideOnline: cfg.ghostHideOnline,
      adBlock: cfg.adBlock,
    };
    window.__neogramWorkerCfg = payload;
    if (bc) {
      try { bc.postMessage(payload); } catch {}
    }
  }

  // Re-sync whenever worker asks or initializes
  if (bc) {
    bc.onmessage = (ev) => {
      if (ev.data === 'NEOGRAM_SYNC_REQ') syncWorkerConfig();
    };
  }

  function saveConfig() {
    try { localStorage.setItem(CONFIG_KEY, JSON.stringify(cfg)); } catch {}
    applyVisualConfig();
    syncWorkerConfig();
  }

  function saveVault() {
    try {
      if (vault.length > 300) vault = vault.slice(0, 300);
      localStorage.setItem(VAULT_KEY, JSON.stringify(vault));
    } catch {}
  }

  function isEcoActive() {
    if (cfg.perfMode === 1) return false;
    if (cfg.perfMode === 2) return true;
    const cores = navigator.hardwareConcurrency || 4;
    const mem = navigator.deviceMemory || 8;
    return cores <= 4 || mem <= 4;
  }

  function applyVisualConfig() {
    const html = document.documentElement;
    html.classList.add('neo-active', 'theme-dark');
    html.classList.toggle('neo-glass', Boolean(cfg.liquidGlass));
    html.classList.toggle('neo-font', Boolean(cfg.customFont));
    html.classList.toggle('neo-bubbles', Boolean(cfg.glassBubbles));
    html.classList.toggle('neo-motion-blur', Boolean(cfg.motionBlur) && !isEcoActive());
    html.classList.toggle('neo-eco', isEcoActive());
    html.setAttribute('data-neo-preset', String(cfg.glassPreset));
    html.setAttribute('data-neo-bg', String(cfg.backdropTheme));

    const alpha = Math.max(0.32, Math.min(0.95, (cfg.glassOpacity || 62) / 100));
    html.style.setProperty('--neo-bubble-in', `rgba(20, 24, 33, ${alpha.toFixed(2)})`);
    html.style.setProperty('--neo-bubble-out', `rgba(22, 50, 84, ${Math.min(0.95, alpha + 0.04).toFixed(2)})`);

    if (cfg.backdropTheme === 6) {
      const dataUrl = localStorage.getItem(CUSTOM_BG_KEY);
      if (dataUrl) {
        html.style.setProperty('--neo-custom-bg', `url("${dataUrl}")`);
      }
    }

    const pill = document.getElementById('neogram-dock-pill');
    if (pill) {
      pill.classList.toggle('ghost-on', Boolean(cfg.ghostMode));
      const gBtn = pill.querySelector('.neo-quick-ghost');
      if (gBtn) gBtn.textContent = cfg.ghostMode ? 'Ghost ON' : 'Ghost';
    }
  }

  // Toast helper
  let toastTimer = null;
  function showToast(msg) {
    let el = document.getElementById('neogram-toast');
    if (!el) {
      el = document.createElement('div');
      el.id = 'neogram-toast';
      el.className = 'neo-toast';
      document.body.appendChild(el);
    }
    el.textContent = msg;
    el.classList.add('show');
    clearTimeout(toastTimer);
    toastTimer = setTimeout(() => el.classList.remove('show'), 2400);
  }

  // =========================================================================
  // REAL MTPROTO ANTI-DELETE & EDIT HISTORY HOOKS (called from messages.ts!)
  // =========================================================================
  window.__neogramShouldKeepDeleted = function () {
    return Boolean(cfg.antiDelete);
  };
  window.__neogramBadgeLabel = function () {
    return BADGE_STYLES[cfg.badgeStyle] || BADGE_STYLES[0];
  };
  window.__neogramOnDelete = function (chatId, msgId, text, chatTitle) {
    if (!cfg.antiDelete || !text) return;
    vault.unshift({
      type: 'deleted',
      chatId: String(chatId || ''),
      chatTitle: String(chatTitle || 'Чат'),
      msgId,
      text: String(text),
      time: new Date().toLocaleString('uk-UA'),
    });
    saveVault();
  };
  window.__neogramOnEdit = function (chatId, msgId, oldText, newText, chatTitle) {
    if (!cfg.saveEdits || !oldText || oldText === newText) return;
    vault.unshift({
      type: 'edited',
      chatId: String(chatId || ''),
      chatTitle: String(chatTitle || 'Чат'),
      msgId,
      text: `${oldText}\n→ ${newText}`,
      time: new Date().toLocaleString('uk-UA'),
    });
    saveVault();
  };

  // Tauri native Rust IPC bridge (safe no-op if opened in plain browser)
  async function tauriInvoke(cmd, args) {
    try {
      const inv = window.__TAURI_INTERNALS__?.invoke || window.__TAURI__?.core?.invoke;
      if (inv) return await inv(cmd, args || {});
    } catch {}
    return null;
  }

  // =========================================================================
  // 120HZ ZERO-FLICKER LIQUID TYPING & CRYSTAL SHATTER CANVAS ENGINE
  // =========================================================================
  const sparks = [];
  const ghosts = [];
  let canvas = null;
  let ctx = null;
  let rafId = 0;

  function ensureCanvas() {
    if (canvas) return;
    canvas = document.createElement('canvas');
    canvas.id = 'neogram-liquid-canvas';
    document.body.appendChild(canvas);
    ctx = canvas.getContext('2d');
    const resize = () => {
      const dpr = Math.min(window.devicePixelRatio || 1, 2);
      canvas.width = window.innerWidth * dpr;
      canvas.height = window.innerHeight * dpr;
      canvas.style.width = `${window.innerWidth}px`;
      canvas.style.height = `${window.innerHeight}px`;
      ctx.setTransform(dpr, 0, 0, dpr, 0, 0);
    };
    resize();
    window.addEventListener('resize', resize);
  }

  function getCaretScreenPos() {
    try {
      const sel = window.getSelection();
      if (!sel || sel.rangeCount === 0) return null;
      const range = sel.getRangeAt(0).cloneRange();
      range.collapse(true);
      const rect = range.getBoundingClientRect();
      if (rect && (rect.left > 0 || rect.top > 0)) {
        return { x: rect.left, y: rect.top + rect.height * 0.5 };
      }
      const active = document.activeElement;
      if (active) {
        const ar = active.getBoundingClientRect();
        return { x: ar.left + 20, y: ar.top + ar.height * 0.5 };
      }
    } catch {}
    return null;
  }

  function spawnTypingBurst(isDelete, ch) {
    if (!cfg.liquidText || isEcoActive()) return;
    const pos = getCaretScreenPos();
    if (!pos) return;
    ensureCanvas();
    const cols = ['#ffffff', '#7dd3fc', '#bae6fd', '#c4b5fd'];
    const count = isDelete ? 6 : 2;
    for (let i = 0; i < count; i++) {
      sparks.push({
        x: pos.x + (Math.random() - 0.5) * 6,
        y: pos.y + (Math.random() - 0.5) * 8,
        vx: (Math.random() - 0.5) * (isDelete ? 95 : 42),
        vy: -(24 + Math.random() * (isDelete ? 60 : 28)),
        size: 2 + Math.random() * 2.4,
        rot: Math.random() * Math.PI * 2,
        vrot: (Math.random() - 0.5) * 8,
        life: 1,
        decay: isDelete ? 2.1 : 3.2,
        color: cols[Math.floor(Math.random() * cols.length)],
      });
    }
    if (isDelete && ch && ch.trim()) {
      ghosts.push({
        ch,
        x: pos.x,
        y: pos.y,
        vx: (Math.random() - 0.5) * 30,
        vy: -(36 + Math.random() * 24),
        rot: 0,
        vrot: (Math.random() - 0.5) * 2.2,
        life: 1,
      });
    }
    if (!rafId) {
      let last = performance.now();
      const tick = (now) => {
        const dt = Math.min(0.032, (now - last) / 1000);
        last = now;
        ctx.clearRect(0, 0, window.innerWidth, window.innerHeight);

        for (let i = ghosts.length - 1; i >= 0; i--) {
          const g = ghosts[i];
          g.life -= dt * 3.1;
          if (g.life <= 0) { ghosts.splice(i, 1); continue; }
          g.x += g.vx * dt;
          g.y += g.vy * dt;
          g.rot += g.vrot * dt;
          ctx.save();
          ctx.globalAlpha = g.life * g.life * 0.85;
          ctx.translate(g.x, g.y);
          ctx.rotate(g.rot);
          ctx.scale(0.6 + 0.4 * g.life, 0.6 + 0.4 * g.life);
          ctx.fillStyle = '#e0f2fe';
          ctx.font = '700 15px NeogramExo2, sans-serif';
          ctx.fillText(g.ch, 0, 4);
          ctx.restore();
        }

        for (let i = sparks.length - 1; i >= 0; i--) {
          const s = sparks[i];
          s.life -= dt * s.decay;
          if (s.life <= 0) { sparks.splice(i, 1); continue; }
          s.vx *= Math.exp(-3.4 * dt);
          s.vy = s.vy * Math.exp(-2.2 * dt) - 10 * dt;
          s.x += s.vx * dt;
          s.y += s.vy * dt;
          s.rot += s.vrot * dt;
          ctx.save();
          ctx.globalAlpha = s.life * s.life;
          ctx.translate(s.x, s.y);
          ctx.rotate(s.rot);
          ctx.fillStyle = s.color;
          const sz = s.size * (0.4 + 0.6 * s.life);
          ctx.beginPath();
          ctx.moveTo(0, -sz);
          ctx.lineTo(sz * 0.6, 0);
          ctx.lineTo(0, sz);
          ctx.lineTo(-sz * 0.6, 0);
          ctx.closePath();
          ctx.fill();
          ctx.restore();
        }

        if (sparks.length > 0 || ghosts.length > 0) {
          rafId = requestAnimationFrame(tick);
        } else {
          rafId = 0;
        }
      };
      rafId = requestAnimationFrame(tick);
    }
  }

  let lastInputText = '';
  document.addEventListener('input', (ev) => {
    const t = ev.target;
    if (!t || !(t.isContentEditable || t.tagName === 'TEXTAREA' || t.tagName === 'INPUT')) return;
    const cur = t.isContentEditable ? (t.textContent || '') : (t.value || '');
    if (cur.length < lastInputText.length) {
      const diff = lastInputText.slice(cur.length, cur.length + 2);
      spawnTypingBurst(true, diff);
    } else if (cur.length > lastInputText.length) {
      spawnTypingBurst(false, '');
    }
    lastInputText = cur;
  }, true);

  // =========================================================================
  // ACCIDENTAL CALL CONFIRMATION GUARD
  // =========================================================================
  document.addEventListener('click', (ev) => {
    if (!cfg.confirmCall) return;
    const btn = ev.target && ev.target.closest ? ev.target.closest('button, [role="button"]') : null;
    if (!btn) return;
    const label = ((btn.getAttribute('aria-label') || '') + ' ' + (btn.getAttribute('title') || '')).toLowerCase();
    if (label && (label === 'call' || label.includes('voice call') || label.includes('video call') || label === 'виклик' || label === 'дзвінок')) {
      if (btn.dataset.neoCallConfirmed === '1') {
        btn.dataset.neoCallConfirmed = '0';
        return;
      }
      ev.preventDefault();
      ev.stopImmediatePropagation();
      if (window.confirm('Neogram: Ви справді хочете зателефонувати?')) {
        btn.dataset.neoCallConfirmed = '1';
        btn.click();
      }
    }
  }, true);

  // =========================================================================
  // NEOGRAM STUDIO UI & FLOATING PILL
  // =========================================================================
  const NEO_PLANE_SVG = `
    <svg width="24" height="24" viewBox="0 0 64 64" fill="none">
      <polygon points="48,17 14,31 28,36" fill="#FFFFFF"/>
      <polygon points="48,17 32,39 40,48" fill="#E6F2FF"/>
      <polygon points="48,17 28,36 30,45 32,39" fill="#7D93AC"/>
    </svg>`;

  function buildStudioUI() {
    if (document.getElementById('neogram-dock-pill')) return;

    // 1. Floating Obsidian Liquid Glass Neogram Pill (bottom-left)
    const pill = document.createElement('div');
    pill.id = 'neogram-dock-pill';
    pill.title = 'Відкрити Neogram Studio (Ctrl+Shift+N)';
    pill.innerHTML = `
      <span class="neo-ghost-dot"></span>
      ${NEO_PLANE_SVG}
      <span>Neogram</span>
      <span class="neo-quick-ghost" title="Швидкий Режим Привида (Ctrl+Shift+G)">Ghost</span>
    `;
    pill.addEventListener('click', (e) => {
      if (e.target.classList.contains('neo-quick-ghost')) {
        e.stopPropagation();
        toggleGhostMode();
      } else {
        openStudio();
      }
    });
    document.body.appendChild(pill);

    // 2. Neogram Studio Modal
    const backdrop = document.createElement('div');
    backdrop.id = 'neogram-studio-backdrop';
    backdrop.innerHTML = `<div id="neogram-studio-panel"></div>`;
    backdrop.addEventListener('click', (e) => {
      if (e.target === backdrop) closeStudio();
    });
    document.body.appendChild(backdrop);

    applyVisualConfig();
  }

  function toggleGhostMode() {
    const cur = typeof cfg.ghostModeLevel === 'number' ? cfg.ghostModeLevel : (cfg.ghostMode ? 3 : 0);
    cfg.ghostModeLevel = cur === 0 ? 3 : 0;
    cfg.ghostMode = cfg.ghostModeLevel > 0;
    saveConfig();
    showToast(cfg.ghostMode ? GHOST_MODES[cfg.ghostModeLevel] : 'Режим Привида вимкнено');
    if (document.getElementById('neogram-studio-backdrop')?.classList.contains('open')) {
      renderStudioContent();
    }
  }

  function openStudio() {
    const bd = document.getElementById('neogram-studio-backdrop');
    if (!bd) return;
    renderStudioContent();
    bd.classList.add('open');
  }

  function closeStudio() {
    const bd = document.getElementById('neogram-studio-backdrop');
    if (bd) bd.classList.remove('open');
  }

  async function renderStudioContent() {
    const panel = document.getElementById('neogram-studio-panel');
    if (!panel) return;

    const screenW = Math.round(window.screen.width * (window.devicePixelRatio || 1));
    const screenH = Math.round(window.screen.height * (window.devicePixelRatio || 1));
    const laptopInfo = (await tauriInvoke('neogram_get_laptop_info')) || `${navigator.hardwareConcurrency || 4} ядер · ${screenW}×${screenH} px`;
    const delCount = vault.filter((v) => v.type === 'deleted').length;
    const editCount = vault.filter((v) => v.type === 'edited').length;

    panel.innerHTML = `
      <div class="neo-hero">
        <button class="neo-close-btn" id="neo-close">×</button>
        <div class="neo-emblem">${NEO_PLANE_SVG.replace('width="24" height="24"', 'width="38" height="38"')}</div>
        <h2>Neogram Studio</h2>
        <p>Desktop v6 · Liquid Glass · ${isEcoActive() ? 'Eco' : '120Hz'} · ${cfg.ghostMode ? 'Ghost ON' : 'Ghost OFF'}</p>
      </div>

      <div class="neo-section-title">1. Дизайн та Liquid Glass</div>
      <div class="neo-card">
        <div class="neo-row">
          <div class="neo-row-info">
            <div class="neo-row-title">Стиль Liquid Glass</div>
            <div class="neo-row-sub">Відтінок скла та акцентів інтерфейсу</div>
          </div>
          <select class="neo-select" id="neo-preset">
            ${GLASS_PRESETS.map((n, i) => `<option value="${i}" ${cfg.glassPreset === i ? 'selected' : ''}>${n}</option>`).join('')}
          </select>
        </div>
        <div class="neo-row">
          <div class="neo-row-info">
            <div class="neo-row-title">Фон додатка</div>
            <div class="neo-row-sub">За замовчуванням — чистий AMOLED чорний або 5 градієнтів</div>
          </div>
          <select class="neo-select" id="neo-bg">
            ${BACKDROP_THEMES.map((n, i) => `<option value="${i}" ${cfg.backdropTheme === i ? 'selected' : ''}>${n}</option>`).join('')}
          </select>
        </div>
        <div class="neo-row">
          <div class="neo-row-info">
            <div class="neo-row-title">Обрати своє фото на фон</div>
            <div class="neo-row-sub">Рекомендовано для вашого ноутбука: <b>${screenW} × ${screenH} px</b> (інший формат підлаштується автоматично)</div>
          </div>
          <button class="neo-btn" id="neo-pick-photo">Вибрати файл</button>
          <input type="file" id="neo-file-input" accept="image/*" style="display:none"/>
        </div>
        <div class="neo-row">
          <div class="neo-row-info">
            <div class="neo-row-title">Фірмовий шрифт Neogram (Exo 2)</div>
            <div class="neo-row-sub">Жирніший геометричний український шрифт у всьому додатку</div>
          </div>
          <label class="neo-switch"><input type="checkbox" id="neo-font" ${cfg.customFont ? 'checked' : ''}><span class="neo-slider"></span></label>
        </div>
        <div class="neo-row">
          <div class="neo-row-info">
            <div class="neo-row-title">Розмиття при переходах (Motion Blur)</div>
            <div class="neo-row-sub">М'яке кінематографічне розмиття при відкритті чатів</div>
          </div>
          <label class="neo-switch"><input type="checkbox" id="neo-blur" ${cfg.motionBlur ? 'checked' : ''}><span class="neo-slider"></span></label>
        </div>
        <div class="neo-row">
          <div class="neo-row-info">
            <div class="neo-row-title">Прозорі скляні бульбашки чату</div>
            <div class="neo-row-sub">Liquid Glass ефект на повідомленнях</div>
          </div>
          <label class="neo-switch"><input type="checkbox" id="neo-bubbles" ${cfg.glassBubbles ? 'checked' : ''}><span class="neo-slider"></span></label>
        </div>
      </div>

      <div class="neo-section-title">2. Плавність та Оптимізація ноутбука</div>
      <div class="neo-card">
        <div class="neo-row">
          <div class="neo-row-info">
            <div class="neo-row-title">120Hz Анімація тексту та розпад літер</div>
            <div class="neo-row-sub">Без мерехтіння: кристалічні іскри при наборі й розпад при Backspace</div>
          </div>
          <label class="neo-switch"><input type="checkbox" id="neo-liquid-text" ${cfg.liquidText ? 'checked' : ''}><span class="neo-slider"></span></label>
        </div>
        <div class="neo-row">
          <div class="neo-row-info">
            <div class="neo-row-title">Оптимізація під ноутбук</div>
            <div class="neo-row-sub">${laptopInfo}</div>
          </div>
          <select class="neo-select" id="neo-perf">
            ${PERF_MODES.map((n, i) => `<option value="${i}" ${cfg.perfMode === i ? 'selected' : ''}>${n}</option>`).join('')}
          </select>
        </div>
        <div class="neo-row">
          <div class="neo-row-info">
            <div class="neo-row-title">Економія ОЗП ноутбука</div>
            <div class="neo-row-sub">Стискає фонову пам'ять (EmptyWorkingSet / malloc_trim). Гаряча клавіша: <b>Ctrl+Alt+R</b></div>
          </div>
          <button class="neo-btn neo-btn-primary" id="neo-trim-ram">Очистити ОЗП</button>
        </div>
      </div>

      <div class="neo-section-title">3. Приватність та Супер-Функції</div>
      <div class="neo-card">
        <div class="neo-row">
          <div class="neo-row-info">
            <div class="neo-row-title">Режим Привида (3 режими)</div>
            <div class="neo-row-sub">1. До відповіді/реакції · 2. Не читати взагалі · 3. Абсолютний невидимка (<b>Ctrl+Shift+G</b>)</div>
          </div>
          <select class="neo-select" id="neo-ghost-level">
            ${GHOST_MODES.map((n, i) => `<option value="${i}" ${(cfg.ghostModeLevel || 0) === i ? 'selected' : ''}>${n}</option>`).join('')}
          </select>
        </div>
        <div class="neo-row">
          <div class="neo-row-info">
            <div class="neo-row-title">Параметри Привида</div>
            <div class="neo-row-sub">
              <label style="margin-right:10px"><input type="checkbox" id="neo-g-read" ${cfg.ghostHideRead ? 'checked' : ''}> Не читати</label>
              <label style="margin-right:10px"><input type="checkbox" id="neo-g-stories" ${cfg.ghostHideStories ? 'checked' : ''}> Stories</label>
              <label style="margin-right:10px"><input type="checkbox" id="neo-g-typing" ${cfg.ghostHideTyping ? 'checked' : ''}> Набір</label>
              <label><input type="checkbox" id="neo-g-online" ${cfg.ghostHideOnline ? 'checked' : ''}> Онлайн</label>
            </div>
          </div>
        </div>
        <div class="neo-row">
          <div class="neo-row-info">
            <div class="neo-row-title">Антивидалення та Історія редагувань</div>
            <div class="neo-row-sub">Зберігає видалені соо прямо в чаті з міткою та в архіві (${delCount} вид. · ${editCount} ред.)</div>
          </div>
          <label class="neo-switch"><input type="checkbox" id="neo-antidel" ${cfg.antiDelete ? 'checked' : ''}><span class="neo-slider"></span></label>
        </div>
        <div class="neo-row">
          <div class="neo-row-info">
            <div class="neo-row-title">Стиль мітки видалених</div>
            <div class="neo-row-sub">Як позначати збережені повідомлення</div>
          </div>
          <select class="neo-select" id="neo-badge">
            ${BADGE_STYLES.map((n, i) => `<option value="${i}" ${cfg.badgeStyle === i ? 'selected' : ''}>${n}</option>`).join('')}
          </select>
        </div>
        <div class="neo-row">
          <div class="neo-row-info">
            <div class="neo-row-title">Захист від випадкових дзвінків</div>
            <div class="neo-row-sub">Питає підтвердження перед початком дзвінка</div>
          </div>
          <label class="neo-switch"><input type="checkbox" id="neo-call" ${cfg.confirmCall ? 'checked' : ''}><span class="neo-slider"></span></label>
        </div>
        <div class="neo-row">
          <div class="neo-row-info">
            <div class="neo-row-title">Приховати рекламу в каналах (AdBlock)</div>
            <div class="neo-row-sub">Блокує спонсорські пости на рівні протоколу</div>
          </div>
          <label class="neo-switch"><input type="checkbox" id="neo-adblock" ${cfg.adBlock ? 'checked' : ''}><span class="neo-slider"></span></label>
        </div>
      </div>

      <div class="neo-section-title">4. Сховище видалених та редагованих (${vault.length})</div>
      <div class="neo-card">
        <div class="neo-vault-list">
          ${vault.length === 0
            ? '<div style="color:#64748b;font-size:12.5px;text-align:center;padding:12px;">Поки порожньо — щойно хтось видалить або відредагує повідомлення, воно з\'явиться тут.</div>'
            : vault.slice(0, 40).map((v) => `
              <div class="neo-vault-item">
                <div class="neo-vault-meta">
                  <span><b>${v.type === 'deleted' ? '🗑 Видалено' : '✏️ Редаговано'}</b> · ${escapeHtml(v.chatTitle)}</span>
                  <span>${escapeHtml(v.time)}</span>
                </div>
                <div style="white-space:pre-wrap;color:#e2e8f0;">${escapeHtml(v.text)}</div>
              </div>
            `).join('')}
        </div>
        ${vault.length > 0 ? `<div class="neo-row"><span class="neo-row-sub">Очистити локальний архів</span><button class="neo-btn neo-btn-danger" id="neo-clear-vault">Очистити</button></div>` : ''}
      </div>

      <div class="neo-section-title">5. Ноутбучні гарячі клавіші та Система</div>
      <div class="neo-card">
        <div class="neo-row">
          <div class="neo-row-info">
            <div class="neo-row-title">Гарячі клавіші</div>
            <div class="neo-row-sub"><b>Ctrl+Shift+N</b> — Neogram Studio · <b>Ctrl+Shift+G</b> — Ghost Mode · <b>Ctrl+Alt+H</b> — Boss Key (сховати) · <b>Ctrl+Alt+R</b> — Очистити ОЗП</div>
          </div>
        </div>
        <div class="neo-row">
          <div class="neo-row-info">
            <div class="neo-row-title">Скинути до стандартних Neogram</div>
            <div class="neo-row-sub">Чистий чорний AMOLED фон, Liquid Glass та Exo 2</div>
          </div>
          <button class="neo-btn neo-btn-danger" id="neo-reset">Скинути</button>
        </div>
      </div>
    `;

    // Wire events
    panel.querySelector('#neo-close').onclick = closeStudio;
    panel.querySelector('#neo-preset').onchange = (e) => { cfg.glassPreset = Number(e.target.value); saveConfig(); };
    panel.querySelector('#neo-bg').onchange = (e) => {
      const val = Number(e.target.value);
      if (val === 6 && !localStorage.getItem(CUSTOM_BG_KEY)) {
        panel.querySelector('#neo-file-input').click();
      } else {
        cfg.backdropTheme = val;
        saveConfig();
      }
    };
    panel.querySelector('#neo-pick-photo').onclick = () => panel.querySelector('#neo-file-input').click();
    panel.querySelector('#neo-file-input').onchange = (e) => {
      const file = e.target.files?.[0];
      if (!file) return;
      const reader = new FileReader();
      reader.onload = () => {
        try {
          // Downscale cleanly to laptop screen resolution so localStorage stays fast & low-RAM
          const img = new Image();
          img.onload = () => {
            const c = document.createElement('canvas');
            const maxW = Math.min(1920, screenW);
            const maxH = Math.min(1200, screenH);
            const scale = Math.min(1, maxW / img.width, maxH / img.height);
            c.width = Math.round(img.width * scale);
            c.height = Math.round(img.height * scale);
            c.getContext('2d').drawImage(img, 0, 0, c.width, c.height);
            localStorage.setItem(CUSTOM_BG_KEY, c.toDataURL('image/jpeg', 0.88));
            cfg.backdropTheme = 6;
            saveConfig();
            renderStudioContent();
            showToast('Власний фон застосовано!');
          };
          img.src = String(reader.result);
        } catch {
          showToast('Не вдалося зберегти фото');
        }
      };
      reader.readAsDataURL(file);
    };
    panel.querySelector('#neo-font').onchange = (e) => { cfg.customFont = e.target.checked; saveConfig(); };
    panel.querySelector('#neo-blur').onchange = (e) => { cfg.motionBlur = e.target.checked; saveConfig(); };
    panel.querySelector('#neo-bubbles').onchange = (e) => { cfg.glassBubbles = e.target.checked; saveConfig(); };
    panel.querySelector('#neo-liquid-text').onchange = (e) => { cfg.liquidText = e.target.checked; saveConfig(); };
    panel.querySelector('#neo-perf').onchange = (e) => { cfg.perfMode = Number(e.target.value); saveConfig(); renderStudioContent(); };
    panel.querySelector('#neo-trim-ram').onclick = async () => {
      await tauriInvoke('neogram_trim_ram');
      showToast('ОЗП оптимізовано!');
    };
    panel.querySelector('#neo-ghost-level').onchange = (e) => {
      cfg.ghostModeLevel = Number(e.target.value);
      cfg.ghostMode = cfg.ghostModeLevel > 0;
      saveConfig();
      renderStudioContent();
    };
    panel.querySelector('#neo-g-read').onchange = (e) => { cfg.ghostHideRead = e.target.checked; saveConfig(); };
    panel.querySelector('#neo-g-stories').onchange = (e) => { cfg.ghostHideStories = e.target.checked; saveConfig(); };
    panel.querySelector('#neo-g-typing').onchange = (e) => { cfg.ghostHideTyping = e.target.checked; saveConfig(); };
    panel.querySelector('#neo-g-online').onchange = (e) => { cfg.ghostHideOnline = e.target.checked; saveConfig(); };
    panel.querySelector('#neo-antidel').onchange = (e) => { cfg.antiDelete = e.target.checked; cfg.saveEdits = e.target.checked; saveConfig(); };
    panel.querySelector('#neo-badge').onchange = (e) => { cfg.badgeStyle = Number(e.target.value); saveConfig(); };
    panel.querySelector('#neo-call').onchange = (e) => { cfg.confirmCall = e.target.checked; saveConfig(); };
    panel.querySelector('#neo-adblock').onchange = (e) => { cfg.adBlock = e.target.checked; saveConfig(); };

    const clearBtn = panel.querySelector('#neo-clear-vault');
    if (clearBtn) {
      clearBtn.onclick = () => {
        vault = [];
        saveVault();
        renderStudioContent();
        showToast('Сховище очищено');
      };
    }
    panel.querySelector('#neo-reset').onclick = () => {
      cfg = { ...DEFAULT_CONFIG };
      saveConfig();
      renderStudioContent();
      showToast('Налаштування Neogram скинуто');
    };
  }

  function escapeHtml(s) {
    return String(s).replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;');
  }

  // Global Laptop Hotkeys inside the app
  window.addEventListener('keydown', (e) => {
    if (e.ctrlKey && e.shiftKey && e.code === 'KeyN') {
      e.preventDefault();
      const bd = document.getElementById('neogram-studio-backdrop');
      if (bd?.classList.contains('open')) closeStudio(); else openStudio();
    } else if (e.ctrlKey && e.shiftKey && e.code === 'KeyG') {
      e.preventDefault();
      toggleGhostMode();
    } else if (e.ctrlKey && e.altKey && e.code === 'KeyR') {
      e.preventDefault();
      tauriInvoke('neogram_trim_ram');
      showToast('ОЗП очищено!');
    } else if (e.ctrlKey && e.altKey && e.code === 'KeyH') {
      e.preventDefault();
      tauriInvoke('neogram_boss_hide');
    } else if (e.key === 'Escape') {
      closeStudio();
    }
  });

  // Boot immediately + enforce dark Pure AMOLED theme even if React tries to flip light mode
  applyVisualConfig();
  syncWorkerConfig();
  try {
    new MutationObserver(() => {
      if (!document.documentElement.classList.contains('theme-dark')) {
        document.documentElement.classList.add('theme-dark', 'neo-active');
      }
    }).observe(document.documentElement, { attributes: true, attributeFilter: ['class'] });
  } catch {}
  if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', buildStudioUI);
  } else {
    buildStudioUI();
  }
  // Periodic worker sync so newly spawned MTProto workers always get current Ghost/AdBlock state
  setInterval(syncWorkerConfig, 3000);
})();
