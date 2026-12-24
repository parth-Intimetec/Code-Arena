import { esc, icon } from "./icons.js";
import { state } from "./store.js";

function renderPipeline(stage) {
  const order = ["SUBMITTING", "COMPILING", "RUNNING", "ANALYZING"];
  const labels = {
    SUBMITTING: "Submitting",
    COMPILING: "Compiling",
    RUNNING: "Running Tests",
    ANALYZING: "AST Analysis"
  };
  const idx = order.indexOf(stage);
  return `<div class="pipeline-steps" aria-live="polite">
    ${order.map((key, i) => {
      const cls = i < idx ? "done" : i === idx ? "active" : "";
      return `<span class="pipeline-step ${cls}">${i < idx ? icon("check", 12) : ""}${labels[key]}</span>${i < order.length - 1 ? `<span class="muted">${icon("chevronRight", 12)}</span>` : ""}`;
    }).join("")}
  </div>`;
}

function verdictClass(status) {
  if (status === "ACCEPTED") return "ok";
  if (status === "WRONG_ANSWER" || status === "TIME_LIMIT_EXCEEDED") return "warn";
  return "err";
}

function renderVerdictTab() {
  if (state.gradingStage) return renderPipeline(state.gradingStage);
  const res = state.activeResult;
  if (!res) {
    return `<div class="empty-box">Submit your <code class="mono">Solution.java</code> (or press <span class="kbd">Ctrl+Enter</span>) to run test cases and AST static analysis.</div>`;
  }
  const cases = res.testCaseResults || [];
  const selected = Math.min(state.selectedCaseIndex, Math.max(0, cases.length - 1));
  const compilerBlock = res.compilerOutput
    ? `<div class="muted" style="margin:6px 0 4px"><strong>Compiler / Stderr Output</strong></div><pre class="io-box">${esc(res.compilerOutput)}</pre>`
    : "";

  const pills = cases.map((tc, i) => {
    const locked = tc.input === null && tc.expectedOutput === null && tc.actualOutput === null;
    const label = locked ? `${tc.visibility === "EDGE" ? "Edge" : "Hidden"} ${i + 1}` : `Case ${i + 1}`;
    const dotColor = tc.verdict === "PASSED" ? "var(--easy)" : "var(--hard)";
    return `<button type="button" class="chip${i === selected ? " active" : ""}" data-case-idx="${i}">
      <span style="width:6px;height:6px;border-radius:50%;background:${dotColor}"></span>
      ${esc(label)} ${locked ? icon("lock", 11) : ""}
    </button>`;
  }).join("");

  let detailHtml = "";
  const tc = cases[selected];
  if (tc) {
    const locked = tc.input === null && tc.expectedOutput === null && tc.actualOutput === null;
    detailHtml = locked
      ? `<div class="redacted-shield">${icon("shield", 16)}<span><strong>[REDACTED]</strong> — ${esc(tc.visibility)} case inputs and expected outputs are protected for learners. Verdict: <strong>${esc(tc.verdict)}</strong> (${esc(tc.executionTimeMs)} ms · ${esc(tc.memoryUsedKb)} KB).</span></div>`
      : `<div class="case-detail-grid">
          <div><div class="muted" style="font-size:11px">Input</div><pre class="io-box">${esc(tc.input)}</pre></div>
          <div><div class="muted" style="font-size:11px">Expected</div><pre class="io-box">${esc(tc.expectedOutput)}</pre></div>
          <div><div class="muted" style="font-size:11px">Actual</div><pre class="io-box">${esc(tc.actualOutput)}</pre></div>
        </div>`;
  }

  return `<div class="verdict-row">
      <div class="row-gap">
        <span class="verdict-title ${verdictClass(res.status)}">${esc(res.status)}</span>
        <span class="pill pill-neutral tabular">${esc(res.passedTestCases)} / ${esc(res.totalTestCases)} passed</span>
      </div>
      <div class="muted mono tabular">${esc(res.executionTimeMs)} ms · ${esc(res.memoryUsedKb)} KB · #${esc(res.submissionId)}</div>
    </div>
    ${compilerBlock}
    ${cases.length ? `<div class="case-pills">${pills}</div>${detailHtml}` : ""}`;
}

function renderQualityTab() {
  const q = state.activeQuality;
  if (!q) return `<div class="empty-box">Submit a solution to inspect JavaParser AST static quality findings.</div>`;
  if (!q.analyzed) {
    return `<div class="advisory">Static AST analysis skipped for this submission (e.g., compilation/syntax error). ${esc(q.advisoryNote || "")}</div>`;
  }
  const score = Number(q.qualityScore ?? 0);
  const strokeColor = score >= 85 ? "var(--easy)" : score >= 60 ? "var(--medium)" : "var(--hard)";
  const dash = `${Math.round((score / 100) * 138.2)} 138.2`;
  const rows = (q.findings || []).map((f) => {
    const sevCls = f.severity === "HIGH" ? "pill-hard" : f.severity === "MEDIUM" ? "pill-medium" : "pill-info";
    return `<tr class="finding-row" data-jump-line="${esc(f.lineNumber)}">
      <td class="mono tabular">L${esc(f.lineNumber)}</td>
      <td><span class="pill ${sevCls}">${esc(f.severity)}</span></td>
      <td class="mono">${esc(f.ruleCode)}</td>
      <td><div>${esc(f.message)}</div><div class="muted">${esc(f.suggestion)}</div></td>
    </tr>`;
  }).join("");

  return `<div class="score-layout">
      <svg class="score-svg" viewBox="0 0 56 56" aria-label="AST quality score ${esc(score)} out of 100">
        <circle cx="28" cy="28" r="22" fill="none" stroke="var(--bg-surface)" stroke-width="5"/>
        <circle cx="28" cy="28" r="22" fill="none" stroke="${strokeColor}" stroke-width="5" stroke-dasharray="${dash}" stroke-linecap="round" transform="rotate(-90 28 28)"/>
        <text x="28" y="32" text-anchor="middle" fill="var(--ink-primary)" font-size="13" font-weight="700" font-family="var(--font-mono)">${esc(score)}</text>
      </svg>
      <div>
        <div style="font-weight:600">AST Quality Score: <span class="tabular">${esc(score)} / 100</span></div>
        <div class="muted">${esc(q.totalIssues)} issue(s). Inline markers are synced to the editor; click a row to jump to that line.</div>
      </div>
    </div>
    ${rows ? `<div class="table-wrap"><table class="data-table"><thead><tr><th>Line</th><th>Severity</th><th>Rule</th><th>Finding &amp; Fix</th></tr></thead><tbody>${rows}</tbody></table></div>` : `<div class="empty-box" style="padding:14px">Clean code — zero AST quality issues detected.</div>`}
    ${q.advisoryNote ? `<div class="advisory">${esc(q.advisoryNote)}</div>` : ""}`;
}

function renderReviewTab() {
  const subId = state.activeResult?.submissionId;
  if (!subId) return `<div class="empty-box">Submit a solution first to generate an AI code review.</div>`;
  const btn = `<button type="button" class="btn btn-primary btn-xs" id="analyzeSubBtn"${state.reviewLoading ? " disabled" : ""}>${icon("sparkles", 13)} ${state.reviewLoading ? "Analyzing..." : "Analyze Submission"}</button>`;
  const rev = state.activeReview;
  if (!rev) {
    return `<div class="empty-box"><div style="margin-bottom:10px">Generate an executive summary, Big-O complexity check, and refactoring notes for #${esc(subId)}.</div>${btn}</div>`;
  }
  const badge = rev.source === "AI" ? `<span class="pill pill-amber">${icon("sparkles", 11)} AI</span>` : `<span class="pill pill-neutral">FALLBACK</span>`;
  const tips = (rev.improvementSuggestions || []).map((t) => `<div class="case-sample" style="margin-top:6px">${esc(t)}</div>`).join("");
  return `<div class="row-between" style="margin-bottom:8px">
      <div class="row-gap">${badge}<span class="pill pill-info mono">${esc(rev.complexityAssessment)}</span></div>
      ${btn}
    </div>
    <p style="margin:0 0 8px">${esc(rev.summary)}</p>
    ${tips}
    ${rev.advisoryNote ? `<div class="advisory">${esc(rev.advisoryNote)}</div>` : ""}`;
}

export function renderResultsPanel(containerEl, callbacks) {
  containerEl.innerHTML = state.rightTab === "verdict" ? renderVerdictTab()
    : state.rightTab === "quality" ? renderQualityTab()
      : renderReviewTab();

  containerEl.querySelectorAll("[data-case-idx]").forEach((btn) =>
    btn.addEventListener("click", () => { state.selectedCaseIndex = Number(btn.dataset.caseIdx); renderResultsPanel(containerEl, callbacks); })
  );
  containerEl.querySelectorAll("[data-jump-line]").forEach((row) =>
    row.addEventListener("click", () => callbacks.onJumpLine(Number(row.dataset.jumpLine)))
  );
  const analyzeBtn = containerEl.querySelector("#analyzeSubBtn");
  if (analyzeBtn) {
    analyzeBtn.addEventListener("click", () => callbacks.onGenerateReview(state.activeResult.submissionId));
  }
}
