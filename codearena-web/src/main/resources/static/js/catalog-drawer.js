import { diffPill, esc, icon } from "./icons.js";
import { state } from "./store.js";

export function openCatalogDrawer(overlayEl, callbacks) {
  function draw() {
    const f = state.catalogFilters;
    const allItems = state.problemsPage?.items || [];
    const hasFilter = Boolean(f.q || f.difficulty || f.topic || f.status);
    const filtered = allItems.filter((p) => {
      if (f.difficulty && p.difficulty !== f.difficulty) return false;
      if (f.topic && !(p.topics || []).some((t) => t.code === f.topic)) return false;
      const solved = state.solvedIds.has(p.id);
      if (f.status === "SOLVED" && !solved) return false;
      if (f.status === "UNSOLVED" && solved) return false;
      if (f.q) {
        const q = f.q.toLowerCase();
        if (!p.title.toLowerCase().includes(q) && !p.slug.toLowerCase().includes(q)) return false;
      }
      return true;
    });

    const topicOpts = (state.topics || [])
      .map((t) => `<option value="${esc(t.code)}"${f.topic === t.code ? " selected" : ""}>${esc(t.name)}</option>`)
      .join("");

    const rows = filtered.length
      ? filtered.map((p) => {
          const active = state.activeProblem?.id === p.id;
          const solved = state.solvedIds.has(p.id);
          return `<button type="button" class="catalog-row${active ? " active" : ""}" data-pick-problem="${esc(p.id)}">
            <div style="min-width:0">
              <div class="catalog-row-title">
                ${solved ? `<span style="color:var(--easy)">${icon("check", 14)}</span>` : `<span class="muted mono tabular" style="min-width:26px">#${esc(p.id)}</span>`}
                <span style="overflow:hidden;text-overflow:ellipsis;white-space:nowrap">${esc(p.title)}</span>
              </div>
              <div class="muted" style="font-size:11px;margin-left:30px">${(p.topics || []).map((t) => esc(t.name)).join(" · ")}</div>
            </div>
            ${diffPill(p.difficulty)}
          </button>`;
        }).join("")
      : `<div class="empty-box">No problems match your filters.</div>`;

    overlayEl.innerHTML = `<div class="overlay-backdrop" id="drawerBackdrop">
      <div class="drawer-panel" role="dialog" aria-modal="true" aria-label="Problem Catalog">
        <div class="drawer-head">
          <h2>Problems <span class="muted tabular">(${filtered.length}/${allItems.length})</span></h2>
          <button type="button" class="icon-btn" id="closeDrawerBtn" aria-label="Close drawer">${icon("x", 16)}</button>
        </div>
        <div class="drawer-filters">
          <div class="input-wrap">
            <input type="text" id="drawerSearchInput" name="drawerSearch" placeholder="Search problems..." value="${esc(f.q)}" aria-label="Search problems">
          </div>
          <div class="drawer-select-grid">
            <select id="drawerDifficulty" name="drawerDifficulty" aria-label="Filter by difficulty">
              <option value=""${!f.difficulty ? " selected" : ""}>All Difficulties</option>
              <option value="EASY"${f.difficulty === "EASY" ? " selected" : ""}>Easy</option>
              <option value="MEDIUM"${f.difficulty === "MEDIUM" ? " selected" : ""}>Medium</option>
              <option value="HARD"${f.difficulty === "HARD" ? " selected" : ""}>Hard</option>
            </select>
            <select id="drawerTopic" name="drawerTopic" aria-label="Filter by topic">
              <option value=""${!f.topic ? " selected" : ""}>All Topics</option>
              ${topicOpts}
            </select>
            <select id="drawerStatus" name="drawerStatus" aria-label="Filter by status">
              <option value=""${!f.status ? " selected" : ""}>All Statuses</option>
              <option value="SOLVED"${f.status === "SOLVED" ? " selected" : ""}>Solved</option>
              <option value="UNSOLVED"${f.status === "UNSOLVED" ? " selected" : ""}>Unsolved</option>
            </select>
          </div>
          ${hasFilter ? `<div><button type="button" class="btn btn-ghost btn-xs" id="drawerResetBtn">Reset Filters</button></div>` : ""}
        </div>
        <div class="drawer-list">${rows}</div>
      </div>
    </div>`;

    const close = () => { overlayEl.innerHTML = ""; };
    overlayEl.querySelector("#closeDrawerBtn").addEventListener("click", close);
    overlayEl.querySelector("#drawerBackdrop").addEventListener("click", (e) => {
      if (e.target.id === "drawerBackdrop") close();
    });
    const search = overlayEl.querySelector("#drawerSearchInput");
    search.addEventListener("input", () => {
      state.catalogFilters.q = search.value;
      const pos = search.selectionStart;
      draw();
      const ref = overlayEl.querySelector("#drawerSearchInput");
      if (ref) { ref.focus(); ref.setSelectionRange(pos, pos); }
    });
    overlayEl.querySelector("#drawerDifficulty").addEventListener("change", (e) => { state.catalogFilters.difficulty = e.target.value; draw(); });
    overlayEl.querySelector("#drawerTopic").addEventListener("change", (e) => { state.catalogFilters.topic = e.target.value; draw(); });
    overlayEl.querySelector("#drawerStatus").addEventListener("change", (e) => { state.catalogFilters.status = e.target.value; draw(); });
    const resetBtn = overlayEl.querySelector("#drawerResetBtn");
    if (resetBtn) {
      resetBtn.addEventListener("click", () => {
        state.catalogFilters.q = "";
        state.catalogFilters.difficulty = "";
        state.catalogFilters.topic = "";
        state.catalogFilters.status = "";
        draw();
      });
    }
    overlayEl.querySelectorAll("[data-pick-problem]").forEach((b) =>
      b.addEventListener("click", () => {
        const id = Number(b.dataset.pickProblem);
        close();
        callbacks.onSelectProblem(id);
      })
    );
  }

  draw();
}
