import { diffPill, esc, icon, renderMarkdown } from "./icons.js";
import { state } from "./store.js";

function sourceBadge(source) {
  return source === "AI"
    ? `<span class="pill pill-amber">${icon("sparkles", 11)} AI</span>`
    : `<span class="pill pill-neutral">FALLBACK</span>`;
}

function statusBadge(status) {
  const s = String(status || "").toUpperCase();
  const cls = s === "ACCEPTED" ? "pill-easy"
    : ["QUEUED", "COMPILING", "RUNNING"].includes(s) ? "pill-info"
      : ["WRONG_ANSWER", "TIME_LIMIT_EXCEEDED"].includes(s) ? "pill-medium" : "pill-hard";
  return `<span class="pill ${cls}">${esc(s)}</span>`;
}

function renderProblemTab(p) {
  if (!p) return `<div class="empty-box">Open the problem catalog to start coding.</div>`;
  const topics = (p.topics || []).map((t) => `<span class="chip chip-static">${esc(t.name)}</span>`).join("");
  const constraints = (p.constraints || []).map((c) => `<li>${esc(c)}</li>`).join("");
  const cases = (p.sampleTestCases || []).map((tc, i) => `<div class="case-sample">
    <div class="case-sample-head">
      <span>${esc(tc.visibility)} Example ${i + 1}</span>
      <button type="button" class="btn btn-ghost btn-xs" data-copy-sample="${esc(tc.input)}">${icon("copy", 12)} Copy</button>
    </div>
    <div class="muted" style="font-size:11px">Input</div>
    <pre class="io-box">${esc(tc.input)}</pre>
    <div class="muted" style="font-size:11px">Output</div>
    <pre class="io-box">${esc(tc.expectedOutput)}</pre>
  </div>`).join("");

  return `<h2 class="editorial-title"><span class="muted tabular">${esc(p.id)}.</span> ${esc(p.title)}</h2>
    <div class="meta-row">
      ${diffPill(p.difficulty)}
      <span class="pill pill-neutral tabular">${esc(p.difficultyRating)} Elo</span>
      <span class="pill pill-neutral tabular">${esc(p.timeLimitMs)} ms</span>
      <span class="pill pill-neutral tabular">${Math.round((p.memoryLimitKb || 0) / 1024)} MB</span>
    </div>
    <div class="meta-row">${topics}</div>
    <div class="md-content">${renderMarkdown(p.descriptionMd)}</div>
    <div class="md-content"><h4>Constraints</h4><ul>${constraints}</ul></div>
    <div class="md-content"><h4>Sample Test Cases</h4></div>
    ${cases || `<div class="muted">No public sample cases provided.</div>`}`;
}

function renderCoachTab(p) {
  if (!p) return `<div class="empty-box">Select a problem to chat with the Socratic AI Coach.</div>`;
  const thread = state.coachByProblem[p.id] || [];
  const levelPills = [1, 2, 3, 4].map((lv) =>
    `<button type="button" class="chip${state.coachLevel === lv ? " active" : ""}" data-coach-level="${lv}">L${lv}</button>`
  ).join("");
  const messages = thread.length
    ? thread.map((m) => {
        const questions = (m.guidingQuestions || []).map((q) =>
          `<button type="button" class="chip" data-ask-q="${esc(q)}">${esc(q)}</button>`
        ).join("");
        const concepts = (m.suggestedConcepts || []).map((c) => `<span class="pill pill-neutral">${esc(c)}</span>`).join("");
        return `<div class="coach-msg">
          <div class="coach-msg-head">${sourceBadge(m.source)}<span class="mono">Level ${esc(m.hintLevel)} · ${esc(m.mode)}</span></div>
          <div class="md-content">${renderMarkdown(m.guidanceMessage)}</div>
          ${questions ? `<div class="question-chips">${questions}</div>` : ""}
          ${concepts ? `<div class="row-gap" style="margin-top:8px">${concepts}</div>` : ""}
          ${m.advisoryNote ? `<div class="advisory">${esc(m.advisoryNote)}</div>` : ""}
        </div>`;
      }).join("")
    : `<div class="empty-box">Ask a question about your approach. Hint levels 1–3 guide your thinking without revealing full Java solutions.</div>`;

  return `<div class="row-between" style="margin-bottom:8px">
      <span class="muted"><strong>Guidance Level</strong></span>
      <div class="level-pills">${levelPills}</div>
    </div>
    <textarea id="coachInput" name="coachInput" aria-label="Coach message" rows="2" placeholder="Describe your idea or blocker... (Enter to send, Shift+Enter newline)"></textarea>
    <div class="row-between" style="margin-top:8px">
      <span class="muted" style="font-size:11px">Socratic Coach</span>
      <button type="button" class="btn btn-primary btn-xs" id="sendCoachBtn">${icon("sparkles", 13)} Ask Coach</button>
    </div>
    <div class="coach-thread">${messages}</div>`;
}

function renderHintsTab(p) {
  if (!p) return `<div class="empty-box">Select a problem to view progressive hints.</div>`;
  const unlocked = state.hintsByProblem[p.id] || [];
  const maxUnlocked = unlocked.length ? Math.max(...unlocked.map((h) => h.hintLevel)) : 0;
  const steps = [1, 2, 3, 4].map((lv) => {
    const found = unlocked.find((h) => h.hintLevel === lv);
    return `<div class="step-card">
      <div class="step-num${found ? " done" : ""}">${found ? icon("check", 12) : lv}</div>
      <div class="step-body">
        <div class="row-between" style="margin-bottom:${found ? "6px" : "0"}">
          <strong style="font-size:12px">Hint ${lv}</strong>
          ${found ? sourceBadge(found.source) : `<span class="muted" style="font-size:11px">Locked</span>`}
        </div>
        ${found ? `<div class="md-content">${renderMarkdown(found.guidanceMessage)}</div>${found.advisoryNote ? `<div class="advisory">${esc(found.advisoryNote)}</div>` : ""}` : ""}
      </div>
    </div>`;
  }).join("");

  return `<div class="muted" style="margin-bottom:8px">Hints unlocked: <strong class="tabular">${maxUnlocked} / 4</strong>. Using hints before first solve applies Elo dampening.</div>
    <textarea id="hintSummary" name="hintSummary" aria-label="Attempt summary" rows="2" placeholder="Optional: what have you tried so far?"></textarea>
    <button type="button" class="btn btn-primary btn-xs" id="revealHintBtn" style="margin-top:8px"${maxUnlocked >= 4 ? " disabled" : ""}>
      ${icon("lightbulb", 13)} ${maxUnlocked >= 4 ? "All Hints Unlocked" : `Reveal Hint ${maxUnlocked + 1}`}
    </button>
    <div class="stepper">${steps}</div>`;
}

function renderHistoryTab(p) {
  const all = state.historyAll || [];
  const filtered = state.historyOnlyCurrent && p ? all.filter((s) => s.problemId === p.id) : all;
  const rows = state.historyLoading && filtered.length === 0
    ? `<tr><td colspan="4"><div class="skeleton"></div><div class="skeleton" style="width:70%"></div></td></tr>`
    : filtered.length
      ? filtered.map((s) => `<tr class="clickable" data-open-sub="${esc(s.submissionId)}">
          <td class="mono muted tabular">#${esc(s.submissionId)}</td>
          <td>${statusBadge(s.status)}</td>
          <td class="mono tabular">${esc(s.passedTestCases)}/${esc(s.totalTestCases)}</td>
          <td class="mono tabular">${esc(s.executionTimeMs)} ms</td>
        </tr>`).join("")
      : `<tr><td colspan="4" class="empty-box">No submissions recorded yet.</td></tr>`;

  return `<div class="row-between" style="margin-bottom:10px">
      <span class="muted">${state.historyOnlyCurrent && p ? `Showing Problem #${esc(p.id)}` : "Showing All Problems"}</span>
      <button type="button" class="chip${state.historyOnlyCurrent ? " active" : ""}" id="toggleHistoryFilterBtn">Current Problem Only</button>
    </div>
    <div class="table-wrap"><table class="data-table">
      <thead><tr><th>ID</th><th>Verdict</th><th>Passed</th><th>Time</th></tr></thead>
      <tbody>${rows}</tbody>
    </table></div>`;
}

export function renderLeftPane(containerEl, callbacks) {
  const p = state.activeProblem;
  const tab = state.leftTab;
  containerEl.innerHTML = tab === "problem" ? renderProblemTab(p)
    : tab === "coach" ? renderCoachTab(p)
      : tab === "hints" ? renderHintsTab(p)
        : renderHistoryTab(p);

  containerEl.querySelectorAll("[data-copy-sample]").forEach((btn) =>
    btn.addEventListener("click", () => callbacks.onCopyText(btn.dataset.copySample))
  );
  containerEl.querySelectorAll("[data-coach-level]").forEach((btn) =>
    btn.addEventListener("click", () => { state.coachLevel = Number(btn.dataset.coachLevel); renderLeftPane(containerEl, callbacks); })
  );
  containerEl.querySelectorAll("[data-ask-q]").forEach((btn) =>
    btn.addEventListener("click", () => {
      const input = containerEl.querySelector("#coachInput");
      if (input) { input.value = btn.dataset.askQ; input.focus(); }
    })
  );
  const coachInput = containerEl.querySelector("#coachInput");
  const sendBtn = containerEl.querySelector("#sendCoachBtn");
  if (sendBtn && coachInput) {
    sendBtn.addEventListener("click", () => callbacks.onAskCoach(coachInput.value.trim(), sendBtn));
    coachInput.addEventListener("keydown", (e) => {
      if (e.key === "Enter" && !e.shiftKey) { e.preventDefault(); callbacks.onAskCoach(coachInput.value.trim(), sendBtn); }
    });
  }
  const hintBtn = containerEl.querySelector("#revealHintBtn");
  if (hintBtn) {
    hintBtn.addEventListener("click", () => {
      const summary = containerEl.querySelector("#hintSummary")?.value.trim() || "";
      callbacks.onRevealHint(summary, hintBtn);
    });
  }
  const filterBtn = containerEl.querySelector("#toggleHistoryFilterBtn");
  if (filterBtn) {
    filterBtn.addEventListener("click", () => { state.historyOnlyCurrent = !state.historyOnlyCurrent; renderLeftPane(containerEl, callbacks); });
  }
  containerEl.querySelectorAll("[data-open-sub]").forEach((row) =>
    row.addEventListener("click", () => callbacks.onLoadSubmission(Number(row.dataset.openSub)))
  );
}
