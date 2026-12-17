(() => {
  const { Layout, Composer, cpsToString } = window.AncientUyghurEngine;

  const SAMPLE_TEXT =
    '\uD803\uDF70\uD803\uDF73\uD803\uDF76\uD803\uDF72\uD803\uDF84\uD803\uDF73\uD803\uDF7E ' +
    '\uD803\uDF7C\uD803\uDF76\uD803\uDF80\uD803\uDF76\uD803\uDF77 \uD803\uDF86 ' +
    '\uD803\uDF72\uD803\uDF84\uD803\uDF73\uD803\uDF7D\uD803\uDF73 ' +
    '\uD803\uDF77\uD803\uDF81\uD803\uDF70\uD803\uDF79\uD803\uDF81\uD803\uDF7C\uD803\uDF81 \uD803\uDF89';

  const QUICK_MARKS = [
    { display: '\u25CC\uD803\uDF82', cps: [0x10F82], label: 'Dot above' },
    { display: '\u25CC\uD803\uDF83', cps: [0x10F83], label: 'Dot below' },
    { display: '\u25CC\uD803\uDF84', cps: [0x10F84], label: 'Two dots above' },
    { display: '\u25CC\uD803\uDF85', cps: [0x10F85], label: 'Two dots below' },
    { display: '\uD803\uDF86', cps: [0x10F86], label: 'Bar' },
    { display: '\uD803\uDF87', cps: [0x10F87], label: 'Two bars' },
    { display: '\uD803\uDF89', cps: [0x10F89], label: 'Four dots' }
  ];

  const LETTER_ALTS = {
    0x10F70: [{ g: '\uD803\uDF70\uD803\uDF84', s: '2↑', cps: [0x10F70, 0x10F84] }, { g: '\uD803\uDF70\uD803\uDF82', s: '1↑', cps: [0x10F70, 0x10F82] }],
    0x10F72: [{ g: '\uD803\uDF72\uD803\uDF84', s: 'q 2↑', cps: [0x10F72, 0x10F84] }, { g: '\uD803\uDF72\uD803\uDF82', s: '1↑', cps: [0x10F72, 0x10F82] }, { g: '\uD803\uDF72\uD803\uDF83', s: '1↓', cps: [0x10F72, 0x10F83] }],
    0x10F77: [{ g: '\uD803\uDF77\uD803\uDF81', s: 'K+L', cps: [0x10F77, 0x10F81] }, { g: '\uD803\uDF77\uD803\uDF73', s: 'K+O', cps: [0x10F77, 0x10F73] }],
    0x10F79: [{ g: '\uD802\uDEF2', s: 'Man.', cps: [0x10AF2] }, { g: '\uD803\uDF79\uD803\uDF81', s: 'M+L', cps: [0x10F79, 0x10F81] }],
    0x10F7A: [{ g: 'ZWNJ', s: '200C', cps: [0x200C], ui: true }, { g: '\uD803\uDF7A\uD803\uDF82', s: 'n 1↑', cps: [0x10F7A, 0x10F82] }],
    0x10F7B: [{ g: '\uD803\uDF7F', s: 'Shin', cps: [0x10F7F] }, { g: '\uD803\uDF7B\uD803\uDF85', s: '2↓', cps: [0x10F7B, 0x10F85] }],
    0x10F7C: [{ g: '\uD803\uDF7C\uD803\uDF81', s: 'P+L', cps: [0x10F7C, 0x10F81] }, { g: '\uD803\uDF7C\uD803\uDF73', s: 'P+O', cps: [0x10F7C, 0x10F73] }],
    0x10F80: [{ g: 'ـ', s: 'Tatweel', cps: [0x0640] }],
    0x10F89: [{ g: 'ZWJ', s: '200D', cps: [0x200D], ui: true }, { g: '\uD803\uDF88', s: '2 Dots', cps: [0x10F88] }]
  };

  const state = {
    layouts: {},
    activeLayoutId: 'old_uyghur',
    composer: null,
    layer: 'alpha',
    shift: false,
    altgr: false,
    verticalMode: false,
    undoStack: [''],
    redoStack: []
  };

  const editor = document.getElementById('editor');
  const manuscriptPreview = document.getElementById('manuscript-preview');
  const keyboardDock = document.getElementById('keyboard-dock');
  const altPopup = document.getElementById('alt-popup');
  const layoutSelect = document.getElementById('layout-select');
  const fontSelect = document.getElementById('font-select');
  const modeToggle = document.getElementById('mode-toggle');
  const themeToggle = document.getElementById('theme-toggle');
  const charCount = document.getElementById('char-count');
  const pendingBadge = document.getElementById('pending-badge');
  const toastEl = document.getElementById('toast');

  function showToast(msg) {
    toastEl.textContent = msg;
    toastEl.classList.add('show');
    clearTimeout(showToast._t);
    showToast._t = setTimeout(() => toastEl.classList.remove('show'), 1600);
  }

  function pushUndoSnapshot() {
    const val = editor.value;
    if (state.undoStack[state.undoStack.length - 1] !== val) {
      state.undoStack.push(val);
      if (state.undoStack.length > 100) state.undoStack.shift();
      state.redoStack = [];
    }
    updateMeta();
  }

  function updateMeta() {
    const text = editor.value;
    const cpCount = Array.from(text).length;
    charCount.textContent = `${cpCount} chars`;
    renderManuscriptPreview();
    if (state.composer?.composing) {
      pendingBadge.textContent = `Compose: ${cpsToString(state.composer.composeBuf) || '…'}`;
      pendingBadge.classList.add('active');
    } else if (state.composer?.pendingDead) {
      pendingBadge.textContent = `Dead: ${state.composer.pendingDead === 'dots_above' ? '2 Dots ↑' : '2 Dots ↓'}`;
      pendingBadge.classList.add('active');
    } else {
      pendingBadge.classList.remove('active');
    }
  }

  function renderManuscriptPreview() {
    if (!state.verticalMode) {
      manuscriptPreview.classList.remove('visible');
      editor.style.display = 'block';
      return;
    }
    editor.style.display = 'none';
    manuscriptPreview.classList.add('visible');
    const lines = (editor.value || SAMPLE_TEXT).split('\n');
    manuscriptPreview.innerHTML = '';
    lines.forEach((line) => {
      const col = document.createElement('div');
      col.className = 'manuscript-col';
      const span = document.createElement('div');
      span.className = 'manuscript-line uyghur-text';
      span.textContent = line || ' ';
      col.appendChild(span);
      manuscriptPreview.appendChild(col);
    });
  }

  function applyEmitOp(op) {
    if (!op || (!op.backspacesUtf16 && !op.insertText)) {
      updateMeta();
      return;
    }
    const start = editor.selectionStart ?? editor.value.length;
    const end = editor.selectionEnd ?? editor.value.length;
    let before = editor.value.slice(0, start);
    const after = editor.value.slice(end);
    let insert = op.insertText || '';

    if (op.backspacesUtf16 > 0) {
      if (before.endsWith(op.expectedDeleteText)) {
        before = before.slice(0, before.length - op.backspacesUtf16);
      } else {
        state.composer.resetContext();
        insert = op.rawCommitText || insert;
      }
    }

    editor.value = before + insert + after;
    const newPos = before.length + insert.length;
    editor.setSelectionRange(newPos, newPos);
    pushUndoSnapshot();
  }

  function doBackspace() {
    const op = state.composer.process('BACK');
    if (op.suppress) {
      updateMeta();
      return;
    }
    const start = editor.selectionStart ?? editor.value.length;
    const end = editor.selectionEnd ?? editor.value.length;
    if (start !== end) {
      editor.value = editor.value.slice(0, start) + editor.value.slice(end);
      editor.setSelectionRange(start, start);
    } else if (start > 0) {
      const before = editor.value.slice(0, start);
      const lastCodeUnit = before.charCodeAt(before.length - 1);
      const delLen = (lastCodeUnit >= 0xDC00 && lastCodeUnit <= 0xDFFF && before.length >= 2) ? 2 : 1;
      editor.value = before.slice(0, before.length - delLen) + editor.value.slice(end);
      editor.setSelectionRange(start - delLen, start - delLen);
    }
    pushUndoSnapshot();
  }

  function closeAlts() {
    altPopup.classList.remove('open');
    altPopup.innerHTML = '';
  }

  function openAlts(alts) {
    altPopup.innerHTML = '';
    alts.forEach((a) => {
      const btn = document.createElement('button');
      btn.type = 'button';
      btn.className = 'alt-item';
      btn.innerHTML = `<span class="alt-glyph ${a.ui ? '' : 'uyghur-text'}">${a.g}</span><span class="alt-sub">${a.s}</span>`;
      btn.addEventListener('click', (e) => {
        e.stopPropagation();
        closeAlts();
        applyEmitOp(state.composer.commitDirect(a.cps));
      });
      altPopup.appendChild(btn);
    });
    altPopup.classList.add('open');
  }

  function formatKeyLabel(cps, fallback) {
    if (!cps || !cps.length) return fallback;
    if (cps.length === 1) {
      if (cps[0] === 0x200D) return 'ZWJ';
      if (cps[0] === 0x200C) return 'ZWNJ';
      if (cps[0] === 0x00A0) return 'NBSP';
      if (cps[0] === 0x0640) return 'ـ';
    }
    return cpsToString(cps);
  }

  function makeKeyButton({ label, hint, cls = '', flex = 1, alts = [], onTap }) {
    const btn = document.createElement('button');
    btn.type = 'button';
    btn.className = `key-btn ${cls}`;
    btn.style.flex = String(flex);
    btn.textContent = label;

    if (hint) {
      const h = document.createElement('span');
      h.className = 'key-hint';
      h.textContent = hint;
      btn.appendChild(h);
    }
    if (alts.length) {
      const d = document.createElement('span');
      d.className = 'key-dot';
      btn.appendChild(d);
    }

    let longTimer = null;
    let didLong = false;

    btn.addEventListener('pointerdown', (e) => {
      e.preventDefault();
      didLong = false;
      if (alts.length) {
        longTimer = setTimeout(() => {
          didLong = true;
          openAlts(alts);
        }, 420);
      }
    });

    const clearTimer = () => {
      if (longTimer) { clearTimeout(longTimer); longTimer = null; }
    };

    btn.addEventListener('pointerup', () => {
      clearTimer();
      if (!didLong) {
        closeAlts();
        onTap();
      }
    });
    btn.addEventListener('pointerleave', clearTimer);
    btn.addEventListener('pointercancel', clearTimer);

    return btn;
  }

  function renderKeyboard() {
    const layout = state.layouts[state.activeLayoutId];
    if (!layout) return;
    const container = document.getElementById('kb-rows');
    container.innerHTML = '';

    // Quick combining strip
    const strip = document.createElement('div');
    strip.className = 'quick-strip';
    QUICK_MARKS.forEach((m) => {
      const b = document.createElement('button');
      b.type = 'button';
      b.className = 'quick-chip uyghur-text';
      b.title = m.label;
      b.textContent = m.display;
      b.addEventListener('click', () => applyEmitOp(state.composer.commitDirect(m.cps)));
      strip.appendChild(b);
    });
    container.appendChild(strip);

    if (state.layer === 'alpha') {
      const rowDefs = [
        { vks: ['Q','W','E','R','T','Y','U','I','O','P'], inset: false },
        { vks: ['A','S','D','F','G','H','J','K','L'], inset: true },
        { vks: ['Z','X','C','V','B','N','M'], inset: false, withSideControls: true }
      ];

      rowDefs.forEach((rd) => {
        const rowEl = document.createElement('div');
        rowEl.className = `kb-row ${rd.inset ? 'row-inset' : ''}`;

        if (rd.withSideControls) {
          rowEl.appendChild(makeKeyButton({
            label: state.shift ? 'SHF' : '⇧',
            cls: state.shift ? 'accent' : 'special',
            flex: 1.45,
            onTap: () => { state.shift = !state.shift; renderKeyboard(); }
          }));
        }

        rd.vks.forEach((vk) => {
          const act = layout.resolve(vk, state.shift, state.altgr) || layout.resolve(vk, false, false);
          const cps = act?.kind === 'emit' ? act.output : [];
          const primaryCp = cps[0];
          const label = formatKeyLabel(cps, vk);
          const isControl = primaryCp === 0x200C || primaryCp === 0x200D || primaryCp === 0x00A0;
          const alts = LETTER_ALTS[primaryCp] || [];
          rowEl.appendChild(makeKeyButton({
            label,
            hint: vk,
            cls: isControl ? 'special' : 'uyghur-text',
            alts,
            onTap: () => {
              const op = state.composer.process(vk, state.shift, state.altgr);
              state.shift = false;
              state.altgr = false;
              applyEmitOp(op);
              renderKeyboard();
            }
          }));
        });

        if (rd.withSideControls) {
          rowEl.appendChild(makeKeyButton({
            label: '⌫',
            cls: 'special',
            flex: 1.45,
            onTap: doBackspace
          }));
        }

        container.appendChild(rowEl);
      });

      const bottom = document.createElement('div');
      bottom.className = 'kb-row';
      bottom.appendChild(makeKeyButton({
        label: '?123',
        cls: 'special',
        flex: 1.35,
        onTap: () => { state.layer = 'symbols'; renderKeyboard(); }
      }));
      bottom.appendChild(makeKeyButton({
        label: 'AltGr',
        cls: state.altgr ? 'accent' : 'special',
        flex: 1.2,
        onTap: () => { state.altgr = !state.altgr; renderKeyboard(); }
      }));
      bottom.appendChild(makeKeyButton({
        label: state.altgr ? 'NBSP' : (state.activeLayoutId === 'old_uyghur_qwerty' ? 'Qocho · QWERTY' : 'Qocho · Phonetic'),
        cls: 'special',
        flex: 3.6,
        alts: [{ g: 'NBSP', s: 'U+00A0', cps: [0x00A0], ui: true }, { g: 'ـ', s: 'Tatweel', cps: [0x0640] }],
        onTap: () => {
          const op = state.composer.process('SPACE', state.shift, state.altgr);
          state.shift = false;
          state.altgr = false;
          if (op.suppress) applyEmitOp(op);
          else applyEmitOp({ backspacesUtf16: 0, insertText: ' ' });
          renderKeyboard();
        }
      }));
      bottom.appendChild(makeKeyButton({
        label: '\uD803\uDF86',
        cls: 'uyghur-text',
        flex: 1.0,
        alts: [
          { g: '\uD803\uDF86', s: 'Bar', cps: [0x10F86] },
          { g: '\uD803\uDF87', s: '2 Bars', cps: [0x10F87] },
          { g: '\uD803\uDF88', s: '2 Dots', cps: [0x10F88] },
          { g: '\uD803\uDF89', s: '4 Dots', cps: [0x10F89] },
          { g: '\uD802\uDEF2', s: 'Man.', cps: [0x10AF2] }
        ],
        onTap: () => applyEmitOp(state.composer.commitDirect([0x10F86]))
      }));
      bottom.appendChild(makeKeyButton({
        label: '↵',
        cls: 'accent',
        flex: 1.45,
        onTap: () => {
          state.composer.resetContext();
          applyEmitOp({ backspacesUtf16: 0, insertText: '\n' });
        }
      }));
      container.appendChild(bottom);
    } else {
      // Symbols, Numerals, Ligatures, Shaping & Dead Keys Panel
      const row1 = document.createElement('div');
      row1.className = 'kb-row';
      '1234567890'.split('').forEach((d) => {
        row1.appendChild(makeKeyButton({
          label: d,
          cls: 'special',
          onTap: () => applyEmitOp(state.composer.commitDirect([d.codePointAt(0)]))
        }));
      });
      container.appendChild(row1);

      const row2 = document.createElement('div');
      row2.className = 'kb-row';
      [
        { l: 'ZWJ', cps: [0x200D], ui: true },
        { l: 'ZWNJ', cps: [0x200C], ui: true },
        { l: 'ـ', cps: [0x0640] },
        { l: 'NBSP', cps: [0x00A0], ui: true },
        { l: '\u25CC', cps: [0x25CC] },
        { l: '\uD802\uDEF2', cps: [0x10AF2] },
        { l: '\uD803\uDF77\uD803\uDF81', cps: [0x10F77, 0x10F81] },
        { l: '\uD803\uDF79\uD803\uDF81', cps: [0x10F79, 0x10F81] },
        { l: '\uD803\uDF7C\uD803\uDF81', cps: [0x10F7C, 0x10F81] }
      ].forEach((item) => {
        row2.appendChild(makeKeyButton({
          label: item.l,
          cls: item.ui ? 'special' : 'uyghur-text',
          onTap: () => applyEmitOp(state.composer.commitDirect(item.cps))
        }));
      });
      container.appendChild(row2);

      const row3 = document.createElement('div');
      row3.className = 'kb-row';
      row3.appendChild(makeKeyButton({
        label: 'ABC',
        cls: 'special',
        flex: 1.4,
        onTap: () => { state.layer = 'alpha'; renderKeyboard(); }
      }));
      row3.appendChild(makeKeyButton({
        label: 'Dead ↑',
        cls: 'special',
        flex: 1.2,
        onTap: () => { applyEmitOp(state.composer.triggerDead('dots_above')); state.layer = 'alpha'; renderKeyboard(); }
      }));
      row3.appendChild(makeKeyButton({
        label: 'Dead ↓',
        cls: 'special',
        flex: 1.2,
        onTap: () => { applyEmitOp(state.composer.triggerDead('dots_below')); state.layer = 'alpha'; renderKeyboard(); }
      }));
      row3.appendChild(makeKeyButton({
        label: 'Cmp',
        cls: 'special',
        flex: 1.1,
        onTap: () => { applyEmitOp(state.composer.triggerCompose()); state.layer = 'alpha'; renderKeyboard(); }
      }));
      row3.appendChild(makeKeyButton({
        label: 'Space',
        cls: 'special',
        flex: 2.2,
        onTap: () => applyEmitOp({ backspacesUtf16: 0, insertText: ' ' })
      }));
      row3.appendChild(makeKeyButton({
        label: '⌫',
        cls: 'special',
        flex: 1.2,
        onTap: doBackspace
      }));
      row3.appendChild(makeKeyButton({
        label: '↵',
        cls: 'accent',
        flex: 1.2,
        onTap: () => applyEmitOp({ backspacesUtf16: 0, insertText: '\n' })
      }));
      container.appendChild(row3);
    }
  }

  // Toolbar buttons
  document.getElementById('btn-copy').addEventListener('click', async () => {
    const txt = editor.value;
    if (!txt) { showToast('Nothing to copy'); return; }
    try {
      if (window.AndroidBridge && window.AndroidBridge.copyToClipboard) {
        window.AndroidBridge.copyToClipboard(txt);
      } else if (navigator.clipboard) {
        await navigator.clipboard.writeText(txt);
      } else {
        editor.select();
        document.execCommand('copy');
      }
      showToast('Copied Ancient Uyghur text');
    } catch {
      editor.select();
      document.execCommand('copy');
      showToast('Copied');
    }
  });

  document.getElementById('btn-select-all').addEventListener('click', () => {
    if (state.verticalMode) {
      state.verticalMode = false;
      modeToggle.classList.remove('active');
      modeToggle.textContent = 'Vertical';
      renderManuscriptPreview();
    }
    editor.focus();
    editor.setSelectionRange(0, editor.value.length);
  });

  document.getElementById('btn-undo').addEventListener('click', () => {
    if (state.undoStack.length <= 1) return;
    const cur = state.undoStack.pop();
    state.redoStack.push(cur);
    editor.value = state.undoStack[state.undoStack.length - 1];
    state.composer.resetContext();
    updateMeta();
  });

  document.getElementById('btn-redo').addEventListener('click', () => {
    if (!state.redoStack.length) return;
    const next = state.redoStack.pop();
    state.undoStack.push(next);
    editor.value = next;
    state.composer.resetContext();
    updateMeta();
  });

  document.getElementById('btn-sample').addEventListener('click', () => {
    editor.value = SAMPLE_TEXT;
    state.composer.resetContext();
    pushUndoSnapshot();
  });

  document.getElementById('btn-clear').addEventListener('click', () => {
    editor.value = '';
    state.composer.reset();
    pushUndoSnapshot();
  });

  layoutSelect.addEventListener('change', () => {
    state.activeLayoutId = layoutSelect.value;
    state.composer.setLayout(state.layouts[state.activeLayoutId]);
    renderKeyboard();
    updateMeta();
  });

  fontSelect.addEventListener('change', () => {
    const val = fontSelect.value === 'noto'
      ? "'NotoSerifOldUyghur', 'QochoOldUyghur', serif"
      : "'QochoOldUyghur', 'NotoSerifOldUyghur', serif";
    document.documentElement.style.setProperty('--uyghur-font', val);
  });

  modeToggle.addEventListener('click', () => {
    state.verticalMode = !state.verticalMode;
    modeToggle.classList.toggle('active', state.verticalMode);
    modeToggle.textContent = state.verticalMode ? 'Horizontal' : 'Vertical';
    renderManuscriptPreview();
  });

  themeToggle.addEventListener('click', () => {
    const dark = document.documentElement.getAttribute('data-theme') !== 'dark';
    document.documentElement.setAttribute('data-theme', dark ? 'dark' : 'light');
    themeToggle.textContent = dark ? 'Light' : 'Dark';
  });

  pendingBadge.addEventListener('click', () => {
    state.composer.cancelPending();
    updateMeta();
  });

  document.addEventListener('click', (e) => {
    if (!altPopup.contains(e.target)) closeAlts();
  });

  editor.addEventListener('input', () => {
    pushUndoSnapshot();
  });

  async function init() {
    if (window.matchMedia && window.matchMedia('(prefers-color-scheme: dark)').matches) {
      document.documentElement.setAttribute('data-theme', 'dark');
      themeToggle.textContent = 'Light';
    }

    const [phoneticRes, qwertyRes] = await Promise.all([
      fetch('../layouts/old_uyghur.json').then((r) => r.text()),
      fetch('../layouts/old_uyghur_qwerty.json').then((r) => r.text())
    ]);
    state.layouts.old_uyghur = new Layout(phoneticRes);
    state.layouts.old_uyghur_qwerty = new Layout(qwertyRes);
    state.composer = new Composer(state.layouts.old_uyghur);

    editor.value = SAMPLE_TEXT;
    state.undoStack = [SAMPLE_TEXT];
    renderKeyboard();
    updateMeta();

    if ('serviceWorker' in navigator && location.protocol.startsWith('http')) {
      navigator.serviceWorker.register('./sw.js').catch(() => {});
    }
  }

  init().catch((err) => {
    charCount.textContent = 'Init error: ' + err.message;
  });
})();
