import { diffPill, esc, icon } from "./icons.js";
import { state } from "./store.js";

function buildItems(actions) {
  const canStudio = state.user?.role === "PROBLEM_AUTHOR" || state.user?.role === "ADMIN";
  const base = [
    { group: "Navigate", label: "Go to Problems Home", icon: "list", run: () => actions.switchView("problems") },
    { group: "Navigate", label: "Go to Workspace", icon: "code", run: () => actions.switchView("workspace") },
    { group: "Navigate", label: "Go to Insights & Recommendations", icon: "chart", run: () => actions.switchView("insights") },
    { group: "Navigate", label: "Go to Leaderboard", icon: "trophy", run: () => actions.switchView("leaderboard") }
  ];
  if (canStudio) {
    base.push({ group: "Navigate", label: "Go to Author / Admin Studio", icon: "sliders", run: () => actions.switchView("studio") });
  }
  base.push(
    { group: "Action", label: "Open Problem Catalog Drawer", icon: "list", run: actions.openCatalog },
    { group: "Action", label: "Toggle Obsidian / Light Theme", icon: "sun", run: actions.toggleTheme },
    { group: "Action", label: "Reset Editor to Starter Code", icon: "rotate", run: actions.resetStarter },
    { group: "Action", label: "Sign Out", icon: "logout", run: actions.logout }
  );
  const probs = (state.problemsPage?.items || []).map((p) => ({
    group: "Problems",
    label: `${p.id}. ${p.title}`,
    sub: p.slug,
    badge: diffPill(p.difficulty),
    icon: "chevronRight",
    run: () => actions.selectProblem(p.id)
  }));
  return [...base, ...probs];
}

export function openCommandPalette(overlayEl, actions) {
  const allItems = buildItems(actions);
  const previousFocus = document.activeElement;
  let query = "";
  let selectedIdx = 0;

  const close = () => {
    window.removeEventListener("keydown", handleKey);
    overlayEl.innerHTML = "";
    if (previousFocus && typeof previousFocus.focus === "function") previousFocus.focus();
  };

  function filtered() {
    const q = query.trim().toLowerCase();
    if (!q) return allItems;
    return allItems.filter((it) =>
      it.label.toLowerCase().includes(q) || (it.sub && it.sub.toLowerCase().includes(q)) || it.group.toLowerCase().includes(q)
    );
  }

  function render() {
    const items = filtered();
    if (selectedIdx >= items.length) selectedIdx = Math.max(0, items.length - 1);
    const listHtml = items.length
      ? items.map((it, idx) => `<button type="button" class="palette-item${idx === selectedIdx ? " selected" : ""}" data-pidx="${idx}">
          <span class="row-gap">${icon(it.icon, 14)}<span>${esc(it.label)}</span></span>
          <span class="row-gap">${it.badge || `<span class="muted" style="font-size:11px">${esc(it.group)}</span>`}</span>
        </button>`).join("")
      : `<div class="empty-box">No matching commands or problems.</div>`;

    overlayEl.innerHTML = `<div class="overlay-backdrop palette-backdrop" id="paletteBackdrop">
      <div class="palette-card" role="dialog" aria-modal="true" aria-label="Command Palette">
        <div class="palette-input-row">
          ${icon("search", 16)}
          <input type="text" id="paletteInput" name="paletteInput" placeholder="Search problems, views, or actions..." value="${esc(query)}">
          <span class="kbd">ESC</span>
        </div>
        <div class="palette-list">${listHtml}</div>
      </div>
    </div>`;

    overlayEl.querySelector("#paletteBackdrop").addEventListener("click", (e) => {
      if (e.target.id === "paletteBackdrop") close();
    });
    const input = overlayEl.querySelector("#paletteInput");
    input.focus();
    input.setSelectionRange(query.length, query.length);
    input.addEventListener("input", () => { query = input.value; selectedIdx = 0; render(); });
    overlayEl.querySelectorAll("[data-pidx]").forEach((btn) =>
      btn.addEventListener("click", () => {
        const picked = filtered()[Number(btn.dataset.pidx)];
        close();
        if (picked) picked.run();
      })
    );
  }

  function handleKey(e) {
    const items = filtered();
    if (e.key === "Escape") { e.preventDefault(); close(); }
    else if (e.key === "ArrowDown") { e.preventDefault(); selectedIdx = (selectedIdx + 1) % Math.max(1, items.length); render(); }
    else if (e.key === "ArrowUp") { e.preventDefault(); selectedIdx = (selectedIdx - 1 + Math.max(1, items.length)) % Math.max(1, items.length); render(); }
    else if (e.key === "Tab") {
      const card = overlayEl.querySelector(".palette-card");
      if (!card) return;
      const focusable = [...card.querySelectorAll("input, button:not([disabled])")];
      if (!focusable.length) return;
      const first = focusable[0];
      const last = focusable[focusable.length - 1];
      if (e.shiftKey && document.activeElement === first) { e.preventDefault(); last.focus(); }
      else if (!e.shiftKey && document.activeElement === last) { e.preventDefault(); first.focus(); }
    }
    else if (e.key === "Enter" && items[selectedIdx]) {
      e.preventDefault();
      const picked = items[selectedIdx];
      close();
      picked.run();
    }
  }

  window.addEventListener("keydown", handleKey);
  render();
}
