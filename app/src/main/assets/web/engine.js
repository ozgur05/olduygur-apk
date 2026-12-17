/**
 * Desktop-parity Ancient Uyghur typing engine (JavaScript port of core::Normalizer & core::Composer).
 * Parses verbatim desktop layouts/old_uyghur.json and layouts/old_uyghur_qwerty.json (JSONC).
 */
window.AncientUyghurEngine = (() => {
  const CCC = {
    0x0300: 230, 0x0301: 230, 0x0302: 230, 0x0303: 230,
    0x0304: 230, 0x0306: 230, 0x0307: 230, 0x0308: 230,
    0x030A: 230, 0x030B: 230, 0x030C: 230, 0x0327: 202,
    0x0328: 202, 0x0323: 220, 0x0324: 220, 0x0325: 220,
    0x0331: 220, 0x0332: 220,
    0x10F82: 230, // COMBINING DOT ABOVE
    0x10F83: 220, // COMBINING DOT BELOW
    0x10F84: 230, // COMBINING TWO DOTS ABOVE
    0x10F85: 220  // COMBINING TWO DOTS BELOW
  };

  function combiningClass(cp) {
    return CCC[cp] || 0;
  }

  function canonicalOrder(cps) {
    const out = cps.slice();
    let i = 0;
    const n = out.length;
    while (i < n) {
      if (combiningClass(out[i]) === 0) { i++; continue; }
      let j = i;
      while (j < n && combiningClass(out[j]) !== 0) j++;
      for (let a = i; a < j; a++) {
        for (let b = i; b + 1 < j - (a - i); b++) {
          if (combiningClass(out[b]) > combiningClass(out[b + 1])) {
            const t = out[b];
            out[b] = out[b + 1];
            out[b + 1] = t;
          }
        }
      }
      i = j;
    }
    return out;
  }

  function toNFC(cps) {
    return canonicalOrder(cps);
  }

  function cpsToString(cps) {
    return cps.map((cp) => String.fromCodePoint(cp)).join('');
  }

  function stringToCps(str) {
    const out = [];
    for (const ch of str) out.push(ch.codePointAt(0));
    return out;
  }

  function utf16Length(cps) {
    return cps.reduce((sum, cp) => sum + (cp > 0xFFFF ? 2 : 1), 0);
  }

  function parseToken(token) {
    if (typeof token === 'number') return [token];
    if (Array.isArray(token)) {
      const out = [];
      for (const item of token) out.push(...parseToken(item));
      return out;
    }
    if (typeof token !== 'string') return [];
    const trimmed = token.trim();
    if (/^(U\+|0x)[0-9A-Fa-f]+$/.test(trimmed)) {
      return [parseInt(trimmed.slice(2), 16)];
    }
    return stringToCps(token);
  }

  function stripJsonc(src) {
    const text = src.charCodeAt(0) === 0xFEFF ? src.slice(1) : src;
    let out = '';
    let inStr = false;
    let esc = false;
    for (let i = 0; i < text.length; i++) {
      const c = text[i];
      if (inStr) {
        out += c;
        if (esc) esc = false;
        else if (c === '\\') esc = true;
        else if (c === '"') inStr = false;
      } else {
        if (c === '"') {
          inStr = true;
          out += c;
        } else if (c === '/' && text[i + 1] === '/') {
          i += 2;
          while (i < text.length && text[i] !== '\n' && text[i] !== '\r') i++;
          i--;
        } else if (c === '/' && text[i + 1] === '*') {
          i += 2;
          while (i + 1 < text.length && !(text[i] === '*' && text[i + 1] === '/')) i++;
          i++;
        } else {
          out += c;
        }
      }
    }
    return out;
  }

  function normalizeVk(raw) {
    const u = String(raw).trim().toUpperCase();
    const aliases = {
      SPACE: 'SPACE', BACK: 'BACK', BACKSPACE: 'BACK', ENTER: 'ENTER', TAB: 'TAB',
      ESCAPE: 'ESCAPE', SEMICOLON: 'OEM_1', SLASH: 'OEM_2', GRAVE: 'OEM_3',
      LBRACKET: 'OEM_4', BACKSLASH: 'OEM_5', RBRACKET: 'OEM_6', QUOTE: 'OEM_7',
      COMMA: 'OEM_COMMA', PERIOD: 'OEM_PERIOD', MINUS: 'OEM_MINUS', PLUS: 'OEM_PLUS'
    };
    return aliases[u] || u;
  }

  function parseAction(v) {
    if (v == null) return { kind: 'none' };
    if (typeof v === 'string' || typeof v === 'number' || Array.isArray(v)) {
      const output = parseToken(v);
      return output.length ? { kind: 'emit', output } : { kind: 'none' };
    }
    if (typeof v === 'object') {
      if (v.compose) return { kind: 'compose' };
      if (v.dead) return { kind: 'dead', deadKey: v.dead };
      if (v.emit) return { kind: 'emit', output: parseToken(v.emit) };
    }
    return { kind: 'none' };
  }

  class Layout {
    constructor(jsoncText) {
      const data = JSON.parse(stripJsonc(jsoncText));
      this.meta = data.meta || { id: 'old_uyghur', name: 'Old Uyghur' };
      this.normalize = data.behavior?.normalize !== false;
      this.keys = {};
      for (const [k, v] of Object.entries(data.keys || {})) {
        const vk = normalizeVk(k);
        const cased = vk.length === 1 && vk >= 'A' && vk <= 'Z';
        if (typeof v === 'string') {
          this.keys[vk] = { vk, cased, base: parseAction(v), shift: { kind: 'none' }, altgr: { kind: 'none' }, shift_altgr: { kind: 'none' } };
        } else {
          this.keys[vk] = {
            vk,
            cased,
            base: parseAction(v.base),
            shift: parseAction(v.shift),
            altgr: parseAction(v.altgr),
            shift_altgr: parseAction(v.shift_altgr)
          };
        }
      }
      this.deadKeys = {};
      for (const [name, dk] of Object.entries(data.dead_keys || {})) {
        const comp = {};
        for (const [kTok, outTok] of Object.entries(dk.compose || {})) {
          const kCps = parseToken(kTok);
          if (kCps.length) comp[kCps[0]] = parseToken(outTok);
        }
        this.deadKeys[name] = { name, standalone: parseToken(dk.standalone), compose: comp };
      }
      this.ligatures = (data.ligatures || [])
        .map((l) => ({ sequence: parseToken(l.sequence), result: parseToken(l.result) }))
        .sort((a, b) => b.sequence.length - a.sequence.length);

      this.composeExact = new Map();
      this.composePrefix = new Set();
      this.composeMaxLen = 0;
      for (const cs of (data.compose_sequences || [])) {
        const keys = parseToken(cs.keys);
        const output = parseToken(cs.output);
        if (!keys.length || !output.length) continue;
        this.composeExact.set(keys.join(','), output);
        for (let i = 1; i < keys.length; i++) {
          this.composePrefix.add(keys.slice(0, i).join(','));
        }
        if (keys.length > this.composeMaxLen) this.composeMaxLen = keys.length;
      }
    }

    resolve(vk, shift = false, altgr = false) {
      const def = this.keys[normalizeVk(vk)];
      if (!def) return null;
      const lvl = (shift && altgr) ? 'shift_altgr' : altgr ? 'altgr' : shift ? 'shift' : 'base';
      let action = def[lvl];
      if (action.kind === 'none') {
        if (lvl === 'shift_altgr') action = def.altgr;
        else if (lvl === 'shift' && def.cased) action = def.base;
      }
      return action.kind === 'none' ? null : action;
    }

    matchLigature(recent) {
      for (const lig of this.ligatures) {
        const s = lig.sequence;
        if (!s.length || recent.length < s.length) continue;
        let ok = true;
        const off = recent.length - s.length;
        for (let i = 0; i < s.length; i++) {
          if (recent[off + i] !== s[i]) { ok = false; break; }
        }
        if (ok) return lig;
      }
      return null;
    }

    composeLookup(buf) {
      if (!buf.length) return { match: this.composeExact.size ? 'prefix' : 'none' };
      if (buf.length > this.composeMaxLen) return { match: 'none' };
      const key = buf.join(',');
      if (this.composeExact.has(key)) return { match: 'exact', output: this.composeExact.get(key) };
      if (this.composePrefix.has(key)) return { match: 'prefix' };
      return { match: 'none' };
    }
  }

  class Composer {
    constructor(layout) {
      this.layout = layout;
      this.recent = [];
      this.pendingDead = '';
      this.composing = false;
      this.composeBuf = [];
    }

    setLayout(layout) {
      this.layout = layout;
      this.reset();
    }

    reset() {
      this.recent = [];
      this.pendingDead = '';
      this.composing = false;
      this.composeBuf = [];
    }

    resetContext() {
      this.recent = [];
    }

    cancelPending() {
      this.pendingDead = '';
      this.composing = false;
      this.composeBuf = [];
    }

    commitDirect(cps) {
      if (!cps.length) return { suppress: true, backspacesUtf16: 0, insertText: '' };
      if (this.composing) return this._handleCompose(cps);
      let produced = cps;
      if (this.pendingDead && this.layout) {
        const dk = this.layout.deadKeys[this.pendingDead];
        this.pendingDead = '';
        if (dk) {
          const composed = dk.compose[produced[0]];
          produced = composed ? [...composed, ...produced.slice(1)] : [...dk.standalone, ...produced];
        }
      }
      return this._commit(produced);
    }

    triggerDead(name) {
      let op = { suppress: true, backspacesUtf16: 0, insertText: '' };
      if (this.pendingDead && this.layout) {
        const prev = this.layout.deadKeys[this.pendingDead];
        if (prev?.standalone.length) op = this._commit(prev.standalone);
      }
      this.composing = false;
      this.composeBuf = [];
      this.pendingDead = name;
      return op;
    }

    triggerCompose() {
      let op = { suppress: true, backspacesUtf16: 0, insertText: '' };
      if (this.pendingDead && this.layout) {
        const prev = this.layout.deadKeys[this.pendingDead];
        if (prev?.standalone.length) op = this._commit(prev.standalone);
        this.pendingDead = '';
      }
      this.composing = true;
      this.composeBuf = [];
      return op;
    }

    process(vk, shift = false, altgr = false) {
      if (!this.layout) return { suppress: false, backspacesUtf16: 0, insertText: '' };
      const key = normalizeVk(vk);

      if (this.composing) {
        if (key === 'BACK') {
          if (this.composeBuf.length) this.composeBuf.pop();
          else this.composing = false;
          return { suppress: true, backspacesUtf16: 0, insertText: '' };
        }
        if (key === 'ESCAPE') {
          this.composing = false;
          this.composeBuf = [];
          return { suppress: true, backspacesUtf16: 0, insertText: '' };
        }
        const ca = this.layout.resolve(key, shift, altgr);
        if (ca && ca.kind === 'emit' && ca.output.length) {
          return this._handleCompose(ca.output);
        }
        this.composing = false;
        this.composeBuf = [];
      }

      if (key === 'BACK') {
        if (this.pendingDead) {
          this.pendingDead = '';
          return { suppress: true, backspacesUtf16: 0, insertText: '' };
        }
        if (this.recent.length) this.recent.pop();
        return { suppress: false, backspacesUtf16: 0, insertText: '' };
      }

      if (key === 'SPACE') {
        if (this.pendingDead && !altgr) {
          const dk = this.layout.deadKeys[this.pendingDead];
          this.pendingDead = '';
          return this._commit(dk?.standalone || []);
        }
        if (!this.layout.resolve(key, shift, altgr)) {
          this.recent = [];
          return { suppress: false, backspacesUtf16: 0, insertText: '' };
        }
      }

      const action = this.layout.resolve(key, shift, altgr);
      if (!action) {
        let op = { suppress: false, backspacesUtf16: 0, insertText: '' };
        if (this.pendingDead) {
          const dk = this.layout.deadKeys[this.pendingDead];
          this.pendingDead = '';
          if (dk?.standalone.length) op = { ...this._commit(dk.standalone), suppress: false };
        }
        this.recent = [];
        return op;
      }

      if (action.kind === 'compose') return this.triggerCompose();
      if (action.kind === 'dead') return this.triggerDead(action.deadKey);
      return this.commitDirect(action.output);
    }

    _handleCompose(cps) {
      this.composeBuf.push(...cps);
      const res = this.layout.composeLookup(this.composeBuf);
      if (res.match === 'exact') {
        this.composing = false;
        this.composeBuf = [];
        return this._commit(res.output);
      }
      if (res.match === 'prefix') {
        return { suppress: true, backspacesUtf16: 0, insertText: '' };
      }
      this.composing = false;
      this.composeBuf = [];
      return { suppress: true, backspacesUtf16: 0, insertText: '' };
    }

    _applyLigatures(cps) {
      let cur = cps;
      for (let g = 0; g < 8; g++) {
        const lig = this.layout.matchLigature(cur);
        if (!lig) break;
        if (lig.sequence.join(',') === lig.result.join(',')) break;
        cur = [...cur.slice(0, cur.length - lig.sequence.length), ...lig.result];
      }
      return cur;
    }

    _commit(produced) {
      const base = this.recent.slice();
      let processed = [...base, ...produced];
      if (this.layout.normalize) processed = toNFC(processed);
      processed = this._applyLigatures(processed);

      let p = 0;
      const lim = Math.min(base.length, processed.length);
      while (p < lim && base[p] === processed[p]) p++;

      const expectedDelete = base.slice(p);
      const insert = processed.slice(p);
      this.recent = processed.length > 16 ? processed.slice(processed.length - 16) : processed;

      return {
        suppress: true,
        backspacesUtf16: utf16Length(expectedDelete),
        expectedDeleteText: cpsToString(expectedDelete),
        insertText: cpsToString(insert),
        rawCommitText: cpsToString(this.layout.normalize ? toNFC(produced) : produced)
      };
    }
  }

  return { Layout, Composer, cpsToString, stringToCps };
})();
