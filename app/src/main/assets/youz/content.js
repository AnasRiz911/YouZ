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
