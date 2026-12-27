// Keep playback alive: the page must not learn that it was hidden.
const doc = document.wrappedJSObject;
for (const [key, value] of [["hidden", false], ["visibilityState", "visible"]])
  Object.defineProperty(doc, key, { configurable: true, get: exportFunction(() => value, window) });
window.addEventListener("visibilitychange", e => e.stopImmediatePropagation(), true);

const RULES = {
  shorts: ['ytm-reel-shelf-renderer', 'ytm-shorts-lockup-view-model', 'ytm-pivot-bar-item-renderer:has(.pivot-shorts)',
    'ytm-rich-section-renderer:has(a[href^="/shorts"])', 'ytm-video-with-context-renderer:has(a[href^="/shorts"])'],
  comments: ['ytm-comments-entry-point-header-renderer', 'ytm-comment-section-renderer', 'ytm-item-section-renderer[section-identifier="comments-entry-point"]'],
  related: ['ytm-item-section-renderer[section-identifier="related-items"]'],
  home: ['html.yz-home ytm-browse ytm-rich-grid-renderer'],
  endcards: ['.ytp-ce-element', '.ytp-endscreen-content']
};
let prefs = {};
let ran = false;
const style = document.createElement("style");
async function load() {
  try { prefs = JSON.parse(await browser.runtime.sendMessage("prefs")); } catch (e) { return; }
  const list = Object.keys(RULES).filter(k => prefs[k]).flatMap(k => RULES[k])
    .concat((prefs.custom || "").split("\n").map(s => s.trim()).filter(Boolean));
  // One rule per selector, so a bad custom selector cannot break the rest.
  style.textContent = list.map(s => s + "{display:none!important}").join("\n");
  const dev = JSON.parse(prefs.dev || "[]").filter(x => x.enabled);
  style.textContent += "\n" + dev.map(x => x.css).join("\n");
  document.documentElement.appendChild(style);
  if (!ran) {
    ran = true;
    for (const x of dev) { try { eval(x.js); } catch (e) { console.error(x.name, e); } }
  }
}
load();
// Start in YouTube's dark theme to match the app, unless a theme was already chosen.
const pref = (document.cookie.match(/(?:^|; )PREF=([^;]*)/) || [])[1] || "";
if (location.hostname === "m.youtube.com" && !/(^|&)f6=/.test(pref)) {
  document.cookie = "PREF=" + (pref ? pref + "&" : "") + "f6=400; domain=.youtube.com; path=/; max-age=31536000; secure";
  if (/(^|&|=)f6=400/.test(document.cookie)) location.reload();
}
window.addEventListener("focus", load);
// Tell the app when YouTube opens a bottom sheet (the three-dot menu, settings, comments) so the floating dock can step aside.
let sheetOpen = false;
const SHEETS = ".ytContextualSheetLayoutHost, ytm-bottom-sheet-renderer, ytm-menu-popup-renderer, c3-dialog, .bottom-sheet-container, ytm-engagement-panel-section-list-renderer, ytm-comments-sheet-renderer, ytm-sheet-view-model";
setInterval(() => {
  let open = false;
  for (const el of document.querySelectorAll(SHEETS)) {
    const r = el.getBoundingClientRect();
    if (r.height > 60 && r.width > 120 && r.bottom > 0 && getComputedStyle(el).visibility !== "hidden") { open = true; break; }
  }
  if (open !== sheetOpen) { sheetOpen = open; browser.runtime.sendMessage({ sheet: open }).catch(() => {}); }
}, 250);
setInterval(() => {
  document.documentElement.classList.toggle("yz-home", location.pathname === "/");
  for (const el of document.querySelectorAll("ytm-mobile-topbar-renderer a, ytm-mobile-topbar-renderer button"))
    if (el.textContent.trim() === "Open App") el.style.display = "none";
  if (prefs.shorts && location.pathname.startsWith("/shorts")) location.replace("/");
}, 500);

// ---- Wavy (squiggly) seek bar on Shorts, replacing YouTube's thin one. Drag or tap to jump anywhere in the video. ----
(() => {
  const ACCENT = "#FFB4AB", TRACK = "rgba(255,255,255,.35)";
  let box = null, cv = null, ctx = null, raf = 0, drag = null, amp = 0, phase = 0;
  const onShorts = () => location.pathname.startsWith("/shorts");
  function current() {
    // The short on screen is the playing video nearest the middle of the screen.
    let best = null, bestD = 1e9;
    for (const v of document.querySelectorAll("video")) {
      const r = v.getBoundingClientRect();
      if (r.width < 100 || r.bottom < 0 || r.top > innerHeight) continue;
      const d = Math.abs((r.top + r.bottom) / 2 - innerHeight / 2);
      if (d < bestD) { best = v; bestD = d; }
    }
    return best;
  }
  function make() {
    box = document.createElement("div");
    box.id = "yz-wave";
    box.style.cssText = "position:fixed;left:0;right:0;bottom:0;height:56px;padding:0 14px calc(env(safe-area-inset-bottom,0px) + 6px);box-sizing:border-box;z-index:2147483646;touch-action:none;user-select:none;-webkit-user-select:none";
    cv = document.createElement("canvas");
    cv.style.cssText = "width:100%;height:100%;display:block";
    box.appendChild(cv); document.documentElement.appendChild(box);
    ctx = cv.getContext("2d");
    const frac = (e) => { const r = cv.getBoundingClientRect(); return Math.min(1, Math.max(0, (e.clientX - r.left) / r.width)); };
    const stop = (e) => { e.stopPropagation(); };
    box.addEventListener("pointerdown", (e) => { stop(e); e.preventDefault(); box.setPointerCapture(e.pointerId); drag = frac(e); });
    box.addEventListener("pointermove", (e) => { if (drag !== null) { stop(e); drag = frac(e); } });
    const end = (e) => {
      if (drag === null) return; stop(e);
      const v = current(); if (v && isFinite(v.duration)) v.currentTime = drag * v.duration;
      drag = null;
    };
    box.addEventListener("pointerup", end); box.addEventListener("pointercancel", () => { drag = null; });
    for (const t of ["touchstart", "touchmove", "touchend"]) box.addEventListener(t, (e) => { e.stopPropagation(); e.preventDefault(); }, { passive: false });
    const style = document.createElement("style"); style.id = "yz-wave-css";
    style.textContent = '[class*="rogress"][class*="eel" i], [class*="eel" i][class*="rogress"], ytm-reel-player-progress-bar-renderer, .ytReelPlayerProgressBar { opacity:0!important; pointer-events:none!important; }';
    document.documentElement.appendChild(style);
  }
  function remove() { cancelAnimationFrame(raf); raf = 0; box?.remove(); document.getElementById("yz-wave-css")?.remove(); box = cv = ctx = null; }
  function frame() {
    raf = requestAnimationFrame(frame);
    if (!ctx) return;
    const dpr = devicePixelRatio || 1, w = cv.clientWidth, h = cv.clientHeight;
    if (cv.width !== Math.round(w * dpr) || cv.height !== Math.round(h * dpr)) { cv.width = Math.round(w * dpr); cv.height = Math.round(h * dpr); }
    ctx.setTransform(dpr, 0, 0, dpr, 0, 0); ctx.clearRect(0, 0, w, h);
    const v = current();
    const f = drag !== null ? drag : (v && isFinite(v.duration) && v.duration > 0 ? v.currentTime / v.duration : 0);
    const playing = v && !v.paused && !v.ended;
    amp += ((playing || drag !== null ? 1 : 0) - amp) * 0.12; phase += 0.09;
    const cy = h - 16, x = w * f, stroke = 4, a = 4.5 * amp, len = 26;
    ctx.lineCap = "round"; ctx.lineWidth = stroke;
    ctx.strokeStyle = TRACK; ctx.beginPath(); ctx.moveTo(x, cy); ctx.lineTo(w, cy); ctx.stroke();
    ctx.strokeStyle = ACCENT; ctx.beginPath(); ctx.moveTo(0, cy);
    for (let px = 0; px <= x; px += 3) ctx.lineTo(px, cy + a * Math.sin((px / len) * 2 * Math.PI - phase));
    ctx.stroke();
    ctx.fillStyle = ACCENT; ctx.beginPath(); ctx.arc(x, cy, drag !== null ? 9 : 7, 0, 2 * Math.PI); ctx.fill();
  }
  setInterval(() => {
    if (onShorts() && !box) { make(); raf = requestAnimationFrame(frame); }
    else if (!onShorts() && box) remove();
  }, 400);
})();

// ---- Zoom for vertical videos on Shorts: pinch to zoom, drag to pan when zoomed, plus a Fit / Fill / 2x button. ----
// Works while playing or paused. Zoom resets when the next Short comes up.
(() => {
  const onShorts = () => location.pathname.startsWith("/shorts");
  const MAX = 4;
  let z = { s: 1, x: 0, y: 0 }, vid = null, btn = null, tip = null, tipT = 0, pinch = null, pan = null, mode = 0;
  function current() {
    const vs = [...document.querySelectorAll("video")];
    return vs.find(v => { const r = v.getBoundingClientRect(); return r.width > 50 && r.bottom > 0 && r.top < innerHeight && r.right > 0 && r.left < innerWidth && v.readyState > 0; }) || vs[0] || null;
  }
  function apply() {
    if (!vid) return;
    if (z.s <= 1.001) { vid.style.removeProperty("scale"); vid.style.removeProperty("translate"); z.s = 1; z.x = z.y = 0; return; }
    vid.style.setProperty("scale", String(z.s), "important"); vid.style.setProperty("translate", z.x + "px " + z.y + "px", "important");
  }
  function clamp() {
    if (!vid) return;
    const mx = Math.max(0, (vid.offsetWidth * z.s - innerWidth) / 2) + 30, my = Math.max(0, (vid.offsetHeight * z.s - innerHeight) / 2) + 30;
    z.x = Math.min(mx, Math.max(-mx, z.x)); z.y = Math.min(my, Math.max(-my, z.y));
  }
  function showTip(t) {
    if (!tip || !tip.isConnected) { tip = document.createElement("div"); tip.id = "yz-ztip"; tip.style.cssText = "position:fixed;left:50%;bottom:16%;transform:translateX(-50%);z-index:2147483646;padding:6px 14px;border-radius:16px;background:rgba(0,0,0,.65);color:#fff;font:600 14px system-ui,sans-serif;pointer-events:none;transition:opacity .25s;opacity:0"; document.documentElement.appendChild(tip); }
    tip.textContent = t || ("Zoom " + z.s.toFixed(1) + "x"); tip.style.opacity = "1"; clearTimeout(tipT); tipT = setTimeout(() => { tip.style.opacity = "0"; }, 1100);
  }
  function reset() { if (vid) { vid.style.removeProperty("scale"); vid.style.removeProperty("translate"); } z = { s: 1, x: 0, y: 0 }; mode = 0; pinch = pan = null; }
  function ensureBtn() {
    if (btn && btn.isConnected) return;
    btn = document.createElement("button"); btn.id = "yz-zoom"; btn.setAttribute("aria-label", "Zoom video"); btn.textContent = "\u2922";
    btn.style.cssText = "position:fixed;left:12px;bottom:92px;width:42px;height:42px;border-radius:21px;border:0;background:rgba(0,0,0,.55);color:#fff;font:700 22px system-ui,sans-serif;z-index:2147483645;touch-action:manipulation;-webkit-tap-highlight-color:transparent";
    const stop = e => e.stopPropagation();
    btn.addEventListener("touchstart", stop, { passive: true }); btn.addEventListener("touchend", stop, { passive: true });
    btn.addEventListener("click", e => {
      e.stopPropagation(); e.preventDefault(); if (!vid) return;
      mode = (mode + 1) % 3;
      const w = vid.offsetWidth || 1, h = vid.offsetHeight || 1, fill = Math.max(innerWidth / w, innerHeight / h);
      z.s = mode === 0 ? 1 : mode === 1 ? Math.min(MAX, fill > 1.02 ? fill : 1.25) : 2.2; z.x = z.y = 0; clamp(); apply();
      showTip(["Fit", "Fill", "Zoom 2.2x"][mode]);
    });
    document.documentElement.appendChild(btn);
  }
  const dist = t => Math.hypot(t[0].clientX - t[1].clientX, t[0].clientY - t[1].clientY);
  const mid = t => [(t[0].clientX + t[1].clientX) / 2, (t[0].clientY + t[1].clientY) / 2];
  const ours = e => e.target && e.target.closest && e.target.closest("#yz-wave,#yz-zoom");
  function onStart(e) {
    if (!onShorts() || !vid || ours(e)) return;
    if (e.touches.length === 2) {
      const m = mid(e.touches), r = vid.getBoundingClientRect();
      const cx = r.left + r.width / 2, cy = r.top + r.height / 2;               // current centre of the picture
      pinch = { d: dist(e.touches), s0: z.s, lx: (m[0] - cx) / z.s, ly: (m[1] - cy) / z.s, ox: cx - z.x, oy: cy - z.y };  // point under the fingers stays put
      pan = null; e.preventDefault(); e.stopPropagation();
    } else if (e.touches.length === 1 && z.s > 1.02) pan = { sx: e.touches[0].clientX, sy: e.touches[0].clientY, x: z.x, y: z.y, moved: false };
  }
  function onMove(e) {
    if (pinch && e.touches.length >= 2) {
      const s = Math.min(MAX, Math.max(1, pinch.s0 * dist(e.touches) / pinch.d)), m = mid(e.touches);
      z.s = s; z.x = m[0] - pinch.ox - s * pinch.lx; z.y = m[1] - pinch.oy - s * pinch.ly; clamp(); apply(); showTip();
      e.preventDefault(); e.stopPropagation();
    } else if (pan && e.touches.length === 1) {
      const t = e.touches[0], dx = t.clientX - pan.sx, dy = t.clientY - pan.sy;
      if (!pan.moved && Math.hypot(dx, dy) < 8) return;
      pan.moved = true; z.x = pan.x + dx; z.y = pan.y + dy; clamp(); apply(); e.preventDefault(); e.stopPropagation();
    }
  }
  function onEnd(e) {
    if (pinch && e.touches.length < 2) { pinch = null; if (z.s < 1.03) { z.s = 1; apply(); mode = 0; } e.stopPropagation(); }
    if (pan && e.touches.length === 0) { const moved = pan.moved; pan = null; if (moved) e.stopPropagation(); }
  }
  const o = { capture: true, passive: false };
  document.addEventListener("touchstart", onStart, o); document.addEventListener("touchmove", onMove, o);
  document.addEventListener("touchend", onEnd, o); document.addEventListener("touchcancel", onEnd, o);
  setInterval(() => {
    if (!onShorts()) { if (btn) { btn.remove(); btn = null; } if (z.s !== 1 || vid) { reset(); vid = null; } return; }
    ensureBtn();
    const v = current();
    if (v !== vid) { reset(); vid = v; }
  }, 250);
})();
