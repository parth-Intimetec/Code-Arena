import { diffPill, esc, icon } from "./icons.js";
import { state } from "./store.js";

function matchesFilters(problem, filters) {
  if (filters.difficulty && problem.difficulty !== filters.difficulty) return false;
  if (filters.topic && !(problem.topics || []).some((t) => t.code === filters.topic)) return false;
  const solved = state.solvedIds.has(problem.id);
  if (filters.status === "SOLVED" && !solved) return false;
  if (filters.status === "UNSOLVED" && solved) return false;
  if (filters.q) {
    const q = filters.q.toLowerCase();
    if (!problem.title.toLowerCase().includes(q) && !problem.slug.toLowerCase().includes(q)) return false;
  }
  return true;
}

export function renderProblemsHome(containerEl, onSelectProblem) {
  const f = state.catalogFilters;
  const allItems = state.problemsPage?.items || [];
  const filtered = allItems.filter((p) => matchesFilters(p, f));
  const hasFilter = Boolean(f.q || f.difficulty || f.topic || f.status);
  const solvedCount = allItems.filter((p) => state.solvedIds.has(p.id)).length;
  const rating = state.user?.rating ?? 1200;
  const rankText = state.progress?.rank ? `#${state.progress.rank}` : "—";

  const topicOpts = (state.topics || [])
    .map((t) => `<option value="${esc(t.code)}"${f.topic === t.code ? " selected" : ""}>${esc(t.name)}</option>`)
    .join("");

  const recCards = (state.recommendations?.recommendations || []).slice(0, 3).map((rec) => {
    const pick = rec.recommendedProblems?.[0];
    if (!pick) return "";
    return `<button type="button" class="rec-home-card" data-open-home="${esc(pick.problemId)}">
      <div class="row-between" style="width:100%">
        <span class="muted" style="font-size:11px">${esc(rec.topicName)}</span>
        ${diffPill(pick.difficulty)}
      </div>
      <strong>${esc(pick.title)}</strong>
    </button>`;
  }).filter(Boolean).join("");

  const rows = filtered.length
    ? filtered.map((p) => {
        const solved = state.solvedIds.has(p.id);
        const topicTags = (p.topics || []).map((t) => `<span class="chip chip-static">${esc(t.name)}</span>`).join(" ");
        return `<tr class="clickable" data-open-home="${esc(p.id)}">
          <td style="width:44px;text-align:center">${solved ? `<span style="color:var(--easy)" title="Solved">${icon("check", 15)}</span>` : `<span class="muted">—</span>`}</td>
          <td class="mono muted tabular" style="width:52px">#${esc(p.id)}</td>
          <td><strong>${esc(p.title)}</strong><div class="muted mono" style="font-size:11px">${esc(p.slug)}</div></td>
          <td>${diffPill(p.difficulty)}</td>
          <td class="mono tabular col-mobile-hide">${esc(p.difficultyRating)}</td>
          <td class="col-mobile-hide"><div class="row-gap">${topicTags}</div></td>
        </tr>`;
      }).join("")
    : `<tr><td colspan="6" class="empty-box">No problems match your active filters.</td></tr>`;

  containerEl.innerHTML = `<div class="page-container">
    <div class="page-header">
      <div>
        <h1>Problems</h1>
        <p>LeetCode-style Java 25 interview patterns with hidden driver harnesses, AST quality analysis, and Socratic AI guidance.</p>
      </div>
    </div>

    <div class="kpi-grid">
      <div class="kpi-card"><div class="kpi-label">Catalog</div><div class="kpi-val tabular">${esc(allItems.length)}</div><div class="kpi-sub">Active problems</div></div>
      <div class="kpi-card"><div class="kpi-label">Solved</div><div class="kpi-val tabular" style="color:var(--easy)">${esc(solvedCount)}</div><div class="kpi-sub tabular">of ${esc(allItems.length)} problems</div></div>
      <div class="kpi-card"><div class="kpi-label">ELO Rating</div><div class="kpi-val tabular" style="color:var(--brand-amber)">${esc(rating)}</div><div class="kpi-sub">ELO_V1 formula</div></div>
      <div class="kpi-card"><div class="kpi-label">Rank</div><div class="kpi-val tabular">${esc(rankText)}</div><div class="kpi-sub">Local leaderboard</div></div>
    </div>

    ${recCards ? `<div class="rec-home-strip">${recCards}</div>` : ""}

    <div class="filter-toolbar">
      <div class="input-wrap" style="flex:1;min-width:200px">
        <input type="text" id="homeSearch" name="homeSearch" placeholder="Search title or slug..." value="${esc(f.q)}" aria-label="Search problems">
      </div>
      <select id="homeDifficulty" name="homeDifficulty" aria-label="Filter by difficulty">
        <option value=""${!f.difficulty ? " selected" : ""}>All Difficulties</option>
        <option value="EASY"${f.difficulty === "EASY" ? " selected" : ""}>Easy</option>
        <option value="MEDIUM"${f.difficulty === "MEDIUM" ? " selected" : ""}>Medium</option>
        <option value="HARD"${f.difficulty === "HARD" ? " selected" : ""}>Hard</option>
      </select>
      <select id="homeTopic" name="homeTopic" aria-label="Filter by topic">
        <option value=""${!f.topic ? " selected" : ""}>All Topics</option>
        ${topicOpts}
      </select>
      <select id="homeStatus" name="homeStatus" aria-label="Filter by status">
        <option value=""${!f.status ? " selected" : ""}>All Statuses</option>
        <option value="SOLVED"${f.status === "SOLVED" ? " selected" : ""}>Solved</option>
        <option value="UNSOLVED"${f.status === "UNSOLVED" ? " selected" : ""}>Unsolved</option>
      </select>
      ${hasFilter ? `<button type="button" class="btn btn-ghost btn-xs" id="homeResetFiltersBtn">Reset</button>` : ""}
    </div>

    <div class="table-wrap"><table class="data-table">
      <thead><tr><th>Status</th><th>ID</th><th>Problem</th><th>Difficulty</th><th class="col-mobile-hide">Rating</th><th class="col-mobile-hide">Topics</th></tr></thead>
      <tbody>${rows}</tbody>
    </table></div>
    <div class="pagination-bar"><span class="tabular">Showing ${filtered.length} of ${allItems.length} problems</span></div>
  </div>`;

  const search = containerEl.querySelector("#homeSearch");
  search.addEventListener("input", () => {
    state.catalogFilters.q = search.value;
    const pos = search.selectionStart;
    renderProblemsHome(containerEl, onSelectProblem);
    const ref = containerEl.querySelector("#homeSearch");
    if (ref) { ref.focus(); ref.setSelectionRange(pos, pos); }
  });
  containerEl.querySelector("#homeDifficulty").addEventListener("change", (e) => {
    state.catalogFilters.difficulty = e.target.value;
    renderProblemsHome(containerEl, onSelectProblem);
  });
  containerEl.querySelector("#homeTopic").addEventListener("change", (e) => {
    state.catalogFilters.topic = e.target.value;
    renderProblemsHome(containerEl, onSelectProblem);
  });
  containerEl.querySelector("#homeStatus").addEventListener("change", (e) => {
    state.catalogFilters.status = e.target.value;
    renderProblemsHome(containerEl, onSelectProblem);
  });
  const resetBtn = containerEl.querySelector("#homeResetFiltersBtn");
  if (resetBtn) {
    resetBtn.addEventListener("click", () => {
      state.catalogFilters.q = "";
      state.catalogFilters.difficulty = "";
      state.catalogFilters.topic = "";
      state.catalogFilters.status = "";
      renderProblemsHome(containerEl, onSelectProblem);
    });
  }
  containerEl.querySelectorAll("[data-open-home]").forEach((el) =>
    el.addEventListener("click", () => onSelectProblem(Number(el.dataset.openHome)))
  );
}
