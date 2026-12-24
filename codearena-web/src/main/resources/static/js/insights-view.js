import { diffPill, esc, icon } from "./icons.js";
import { state } from "./store.js";

export function renderInsightsView(containerEl, onSelectProblem) {
  const prog = state.progress;
  const recs = state.recommendations;
  if (!prog) {
    containerEl.innerHTML = `<div class="page-container"><div class="skeleton"></div><div class="skeleton" style="width:70%"></div></div>`;
    return;
  }
  const db = prog.difficultyBreakdown || { easySolved: 0, mediumSolved: 0, hardSolved: 0 };
  const recCards = (recs?.recommendations || []).map((r) => {
    const links = (r.recommendedProblems || []).map((p) =>
      `<button type="button" class="rec-item" data-open-rec="${esc(p.problemId)}">
        <span>${esc(p.title)}</span>${diffPill(p.difficulty)}
      </button>`
    ).join("");
    return `<div class="card">
      <div class="row-between"><strong>${esc(r.topicName)}</strong>${diffPill(r.recommendedDifficulty)}</div>
      <p class="muted" style="margin:6px 0 8px">${esc(r.reason)}</p>
      ${links}
    </div>`;
  }).join("");

  const topicRows = (prog.topicPerformance || []).map((t) => {
    const pct = Math.round((t.acceptanceRate || 0) * 100);
    return `<tr>
      <td><strong>${esc(t.topicName)}</strong> <span class="muted mono">${esc(t.topicCode)}</span></td>
      <td class="mono tabular">${esc(t.solvedProblems)} / ${esc(t.attemptedProblems)}</td>
      <td style="width:200px"><div class="row-gap"><div class="mastery-bar" style="flex:1"><div class="mastery-fill" style="width:${pct}%"></div></div><span class="mono tabular" style="min-width:34px">${pct}%</span></div></td>
      <td class="mono tabular">${t.recentFailureStreak >= 2 ? `<span class="pill pill-hard">${esc(t.recentFailureStreak)}</span>` : esc(t.recentFailureStreak)}</td>
    </tr>`;
  }).join("");

  containerEl.innerHTML = `<div class="page-container">
    <div class="page-header">
      <div><h1>Insights &amp; Recommendations</h1><p>Deterministic <code class="mono">ELO_V1</code> rating metrics, topic mastery, and failure-streak focus areas.</p></div>
    </div>
    <div class="kpi-grid">
      <div class="kpi-card"><div class="kpi-label">ELO Rating</div><div class="kpi-val tabular" style="color:var(--brand-amber)">${esc(prog.currentRating)}</div><div class="kpi-sub tabular">Rank #${esc(prog.rank)}</div></div>
      <div class="kpi-card"><div class="kpi-label">Problems Solved</div><div class="kpi-val tabular">${esc(prog.totalSolved)}</div><div class="kpi-sub tabular">${esc(prog.totalAttempted)} attempted</div></div>
      <div class="kpi-card"><div class="kpi-label">Acceptance Rate</div><div class="kpi-val tabular">${Math.round((prog.acceptanceRate || 0) * 100)}%</div><div class="kpi-sub">All attempts</div></div>
      <div class="kpi-card"><div class="kpi-label">Difficulty Split</div><div class="kpi-val tabular" style="font-size:19px;margin-top:9px">${esc(db.easySolved)}E / ${esc(db.mediumSolved)}M / ${esc(db.hardSolved)}H</div><div class="kpi-sub">Unique first solves</div></div>
    </div>
    <h3 style="font-size:14px;margin:0 0 8px">Recommended Focus</h3>
    ${recs?.studyRoadmapSummary ? `<div class="advisory" style="margin-bottom:10px">${recs.roadmapSource === "AI" ? `<span class="pill pill-amber">${icon("sparkles", 11)} AI</span> ` : `<span class="pill pill-neutral">FALLBACK</span> `}${esc(recs.studyRoadmapSummary)}</div>` : ""}
    <div class="rec-grid">${recCards || `<div class="card muted">No repeated failure streaks detected. Keep progressing!</div>`}</div>
    <h3 style="font-size:14px;margin:22px 0 8px">Topic Mastery</h3>
    <div class="table-wrap"><table class="data-table">
      <thead><tr><th>Topic</th><th>Solved</th><th>Accuracy</th><th>Streak</th></tr></thead>
      <tbody>${topicRows || `<tr><td colspan="4" class="empty-box">Submit solutions to populate topic mastery.</td></tr>`}</tbody>
    </table></div>
  </div>`;

  containerEl.querySelectorAll("[data-open-rec]").forEach((btn) =>
    btn.addEventListener("click", () => onSelectProblem(Number(btn.dataset.openRec)))
  );
}

export function renderLeaderboardView(containerEl, onPage) {
  const data = state.leaderboard;
  if (!data) {
    containerEl.innerHTML = `<div class="page-container"><div class="skeleton"></div><div class="skeleton" style="width:65%"></div></div>`;
    return;
  }
  const rows = (data.items || []).map((entry) => {
    const isSelf = state.user && entry.userId === state.user.id;
    return `<tr class="${isSelf ? "self-row" : ""}">
      <td class="mono tabular"><strong>#${esc(entry.rank)}</strong></td>
      <td><strong>${esc(entry.username)}</strong>${isSelf ? ` <span class="pill pill-easy">You</span>` : ""}</td>
      <td class="mono tabular" style="color:var(--brand-amber)"><strong>${esc(entry.rating)}</strong></td>
      <td class="mono tabular">${esc(entry.problemsSolved)}</td>
    </tr>`;
  }).join("");

  containerEl.innerHTML = `<div class="page-container">
    <div class="page-header">
      <div><h1>Leaderboard</h1><p>Ranked by reproducible <code class="mono">ELO_V1</code> rating.</p></div>
    </div>
    <div class="table-wrap"><table class="data-table">
      <thead><tr><th>Rank</th><th>User</th><th>Rating</th><th>Solved</th></tr></thead>
      <tbody>${rows || `<tr><td colspan="4" class="empty-box">No ranked users yet.</td></tr>`}</tbody>
    </table></div>
    <div class="pagination-bar">
      <span class="tabular">Page ${(data.page || 0) + 1} / ${Math.max(1, data.totalPages || 1)}</span>
      <div class="row-gap">
        <button type="button" class="btn btn-xs" data-lpg="${Math.max(0, state.leaderboardPage - 1)}"${state.leaderboardPage <= 0 ? " disabled" : ""}>Prev</button>
        <button type="button" class="btn btn-xs" data-lpg="${state.leaderboardPage + 1}"${state.leaderboardPage + 1 >= data.totalPages ? " disabled" : ""}>Next</button>
      </div>
    </div>
  </div>`;

  containerEl.querySelectorAll("[data-lpg]").forEach((btn) =>
    btn.addEventListener("click", () => onPage(Number(btn.dataset.lpg)))
  );
}
