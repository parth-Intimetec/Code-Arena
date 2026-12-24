import { api, setUnauthorizedHandler } from "./api.js";
import { renderAuthShell } from "./auth-view.js";
import { openCatalogDrawer } from "./catalog-drawer.js";
import { renderLeftPane } from "./coach-panel.js";
import { openCommandPalette } from "./command-palette.js";
import { confirmDialog } from "./confirm-modal.js";
import * as editor from "./editor.js";
import { esc, icon } from "./icons.js";
import { renderInsightsView, renderLeaderboardView } from "./insights-view.js";
import { renderProblemsHome } from "./problems-home.js";
import { renderResultsPanel } from "./results-panel.js";
import {
  buildHash, clearRouteHash, isStudioAuthorized, pushRoute, readCurrentRoute, replaceRoute
} from "./router.js";
import {
  abortProblemRequests, clearDraft, loadDraft, loadSplitRatios, loadTheme, nextHistorySignal,
  nextPollSignal, nextProblemActionSignal, nextProblemSignal, nextViewSignal, resetSessionState,
  saveDraft, saveSplitX, saveSplitY, saveTheme, setPollTimer, state, stopPolling
} from "./store.js";
import { renderStudioView } from "./studio-view.js";

const POLL_DELAYS_MS = [350, 600, 1000, 1200];
const MAX_POLL_DURATION_MS = 60000;
const QUALITY_ADVISORY_NOTE =
  "Static code quality findings are advisory heuristics independent of functional test verdicts and do not prove algorithmic optimality.";

const TERMINAL = new Set([
  "ACCEPTED", "WRONG_ANSWER", "COMPILATION_ERROR",
  "RUNTIME_ERROR", "TIME_LIMIT_EXCEEDED", "MEMORY_LIMIT_EXCEEDED", "INTERNAL_ERROR"
]);

const authRoot = document.getElementById("auth-root");
const appRoot = document.getElementById("app-root");
const overlayRoot = document.getElementById("overlay-root");
const toastRoot = document.getElementById("toast-root");

let currentTheme = loadTheme();
let globalKeysBound = false;
let hashListenerBound = false;
let lastAppliedHash = "";
let historyFresh = false;

function toast(message, kind = "info") {
  const el = document.createElement("div");
  el.className = `toast ${kind}`;
  el.innerHTML = `${icon(kind === "error" ? "alert" : kind === "success" ? "check" : "sparkles", 14)}<span>${esc(message)}</span>`;
  toastRoot.appendChild(el);
  setTimeout(() => el.remove(), 4200);
}

function applyTheme(theme) {
  currentTheme = theme === "light" ? "light" : "dark";
  if (currentTheme === "light") document.documentElement.setAttribute("data-theme", "light");
  else document.documentElement.removeAttribute("data-theme");
  saveTheme(currentTheme);
  editor.setTheme(currentTheme);
}

function showAuthOnly() {
  overlayRoot.innerHTML = "";
  appRoot.innerHTML = "";
  appRoot.classList.add("hidden");
  authRoot.classList.remove("hidden");
  renderAuthShell(authRoot, {
    getTheme: () => currentTheme,
    onToggleTheme: () => applyTheme(currentTheme === "light" ? "dark" : "light"),
    onAuthenticated: async () => { await mountAuthenticatedApp(); }
  });
}

async function performLogout(notifyBackend = true) {
  if (notifyBackend) await api.logoutBestEffort();
  editor.clearAndDispose();
  resetSessionState();
  historyFresh = false;
  lastAppliedHash = "";
  clearRouteHash();
  showAuthOnly();
}

function syncUserRatingUi(rating) {
  const numericRating = rating ?? 1200;
  if (state.user) state.user.rating = numericRating;
  const eloEl = document.getElementById("topbarElo");
  if (eloEl) eloEl.textContent = String(numericRating);
  const metaEl = document.getElementById("userDropdownMeta");
  if (metaEl && state.user) metaEl.textContent = `${state.user.role} · ${numericRating} ELO`;
}

function mergeSolvedIds(submissions) {
  const next = new Set(state.solvedIds);
  (submissions || []).forEach((s) => {
    if (s.status === "ACCEPTED") next.add(s.problemId);
  });
  state.solvedIds = next;
}

function buildAppChrome() {
  const user = state.user;
  const canStudio = user.role === "PROBLEM_AUTHOR" || user.role === "ADMIN";
  const ratios = loadSplitRatios();
  return `<header class="topbar" id="topbar">
      <div class="topbar-left">
        <button type="button" class="brand-btn" id="brandHomeBtn" aria-label="CodeArena Home"><img src="/favicon.svg" alt="" width="22" height="22"><span class="brand-label">CodeArena</span></button>
        <button type="button" class="problem-switcher" id="problemSwitcherBtn" aria-label="Open Problem Catalog">${icon("list", 14)}<span class="truncate" id="switcherLabel">Problems</span></button>
      </div>
      <div class="topbar-center">
        <button type="button" class="cmd-trigger" id="cmdPaletteBtn" aria-label="Open command palette">
          <span class="row-gap">${icon("search", 13)}<span>Search or jump to...</span></span>
          <span class="kbd">Ctrl+K</span>
        </button>
      </div>
      <div class="topbar-right">
        <nav class="topnav" aria-label="Primary">
          <button type="button" class="nav-btn active" data-view="problems" aria-label="Problems">${icon("list", 14)}<span class="nav-label">Problems</span></button>
          <button type="button" class="nav-btn" data-view="workspace" aria-label="Workspace">${icon("code", 14)}<span class="nav-label">Workspace</span></button>
          <button type="button" class="nav-btn" data-view="insights" aria-label="Insights">${icon("chart", 14)}<span class="nav-label">Insights</span></button>
          <button type="button" class="nav-btn" data-view="leaderboard" aria-label="Leaderboard">${icon("trophy", 14)}<span class="nav-label">Leaderboard</span></button>
          ${canStudio ? `<button type="button" class="nav-btn" data-view="studio" aria-label="Studio">${icon("sliders", 14)}<span class="nav-label">Studio</span></button>` : ""}
        </nav>
        <span class="elo-pill tabular" title="ELO_V1 Rating"><span class="elo-label">ELO</span><strong id="topbarElo">${esc(user.rating ?? 1200)}</strong></span>
        <button type="button" class="icon-btn" id="appThemeBtn" aria-label="Toggle theme">${icon(currentTheme === "light" ? "moon" : "sun", 15)}</button>
        <div class="dropdown-anchor">
          <button type="button" class="user-trigger" id="userMenuBtn" aria-label="User menu" aria-haspopup="true" aria-expanded="false">${icon("user", 14)}<span class="nav-label">${esc(user.username)}</span></button>
          <div class="user-dropdown hidden" id="userDropdown">
            <div class="dropdown-meta"><strong>${esc(user.username)}</strong><span id="userDropdownMeta">${esc(user.role)} · ${esc(user.rating ?? 1200)} ELO</span></div>
            <button type="button" class="dropdown-item" id="ddInsightsBtn">${icon("chart", 14)}<span>Insights</span></button>
            <button type="button" class="dropdown-item danger" id="ddLogoutBtn">${icon("logout", 14)}<span>Sign Out</span></button>
          </div>
        </div>
      </div>
    </header>
    <main class="app-main">
      <div class="page-scroll" id="problemsContainer"></div>
      <div class="hidden" id="workspaceContainer" style="flex:1;min-height:0;display:flex;flex-direction:column">
        <div class="mobile-ws-tabs">
          <button type="button" class="m-tab active" data-mpane="problem">Problem</button>
          <button type="button" class="m-tab" data-mpane="code">Code</button>
          <button type="button" class="m-tab" data-mpane="output">Output</button>
        </div>
        <div class="workspace-shell" id="workspaceShell" style="--split-x:${esc(ratios.x)}">
          <aside class="pane-left" id="paneLeft" data-mobile="problem">
            <div class="pane-tabbar"><div class="tab-group">
              <button type="button" class="tab-btn active" data-ltab="problem">Problem</button>
              <button type="button" class="tab-btn" data-ltab="coach">Coach</button>
              <button type="button" class="tab-btn" data-ltab="hints">Hints</button>
              <button type="button" class="tab-btn" data-ltab="history">History</button>
            </div></div>
            <div class="pane-body" id="leftBody"></div>
          </aside>
          <div class="splitter-x" id="splitterX" role="separator" aria-orientation="vertical"></div>
          <section class="pane-right" id="paneRight" data-mobile="problem" style="--split-y:${esc(ratios.y)}">
            <div class="editor-section">
              <div class="editor-toolbar">
                <div class="toolbar-group">
                  <span class="lang-badge">Java 25</span>
                  <span class="linked-file hidden" id="linkedFileLabel"></span>
                </div>
                <div class="toolbar-group">
                  <input type="file" id="javaUploadInput" name="javaUploadInput" accept=".java" class="hidden">
                  <button type="button" class="btn btn-ghost btn-xs" id="uploadBtn" title="Upload .java">${icon("upload", 13)}<span class="nav-label">Upload</span></button>
                  <button type="button" class="btn btn-ghost btn-xs" id="linkBtn" title="Link local .java file">${icon("link", 13)}<span class="nav-label">Link</span></button>
                  <button type="button" class="btn btn-ghost btn-xs hidden" id="syncBtn" title="Sync linked file from disk">${icon("refresh", 13)}<span class="nav-label">Sync</span></button>
                  <button type="button" class="btn btn-ghost btn-xs" id="resetBtn" title="Reset starter code">${icon("rotate", 13)}<span class="nav-label">Reset</span></button>
                  <button type="button" class="btn btn-primary btn-xs" id="submitBtn" title="Submit (Ctrl+Enter)">${icon("play", 13)}<span>Submit</span></button>
                </div>
              </div>
              <div class="editor-host" id="editorHost"></div>
            </div>
            <div class="splitter-y" id="splitterY" role="separator" aria-orientation="horizontal"></div>
            <div class="results-section">
              <div class="pane-tabbar"><div class="tab-group">
                <button type="button" class="tab-btn active" data-rtab="verdict">Verdict &amp; Cases</button>
                <button type="button" class="tab-btn" data-rtab="quality">AST Quality</button>
                <button type="button" class="tab-btn" data-rtab="review">AI Review</button>
              </div></div>
              <div class="results-body" id="resultsBody"></div>
            </div>
          </section>
        </div>
      </div>
      <div class="page-scroll hidden" id="insightsContainer"></div>
      <div class="page-scroll hidden" id="leaderboardContainer"></div>
      <div class="page-scroll hidden" id="studioContainer"></div>
    </main>`;
}

async function mountAuthenticatedApp(existingMe = null) {
  const epoch = state.sessionEpoch;
  let me = existingMe;
  if (!me) {
    try {
      me = await api.getMe();
    } catch (err) {
      if (epoch === state.sessionEpoch) showAuthOnly();
      return;
    }
  }
  if (epoch !== state.sessionEpoch) return;
  state.user = me;
  authRoot.innerHTML = "";
  authRoot.classList.add("hidden");
  appRoot.innerHTML = buildAppChrome();
  appRoot.classList.remove("hidden");

  wireAppEvents();
  await editor.mountEditor(document.getElementById("editorHost"), currentTheme, {
    onChange: (code) => {
      if (state.user && state.activeProblem) saveDraft(state.user.id, state.activeProblem.id, code);
    },
    onSubmit: () => submitSolution()
  });

  drawLeft();
  drawResults();
  await bootstrapCatalogData(epoch);
}

async function bootstrapCatalogData(epoch) {
  try {
    const [topics, problems, subs, prog, recs] = await Promise.all([
      api.getTopics(),
      api.getProblems({ page: 0, size: 50 }),
      api.getSubmissions(0, 40),
      api.getProgress().catch(() => null),
      api.getRecommendations().catch(() => null)
    ]);
    if (epoch !== state.sessionEpoch) return;
    state.topics = topics || [];
    state.problemsPage = problems || { items: [], page: 0, size: 50, totalElements: 0, totalPages: 1 };
    state.historyAll = subs?.items || [];
    historyFresh = true;
    state.solvedIds = new Set(state.historyAll.filter((s) => s.status === "ACCEPTED").map((s) => s.problemId));
    state.progress = prog;
    state.recommendations = recs;
    if (prog) syncUserRatingUi(prog.currentRating);
    const hadHash = Boolean(window.location.hash);
    const initialRoute = readCurrentRoute();
    if (!hadHash) replaceRoute(initialRoute);
    if (initialRoute.view === "problems") {
      lastAppliedHash = buildHash(initialRoute);
      activateView("problems");
      renderProblemsHome(document.getElementById("problemsContainer"), openProblem);
    } else {
      applyRoute(initialRoute);
    }
  } catch (err) {
    if (err?.name !== "AbortError" && epoch === state.sessionEpoch) toast(err.message, "error");
  }
}

function openProblem(problemId) {
  navigateToRoute({ view: "workspace", problemId, leftTab: "problem" });
}

function normalizeRoute(route) {
  const base = route && route.view ? route : { view: "problems", problemId: null, leftTab: "problem" };
  if (base.view === "studio" && !isStudioAuthorized(state.user?.role)) {
    return { view: "problems", problemId: null, leftTab: "problem" };
  }
  return base;
}

function navigateToRoute(route) {
  const target = normalizeRoute(route);
  pushRoute(target);
  applyRoute(target);
}

function applyRoute(route) {
  const target = normalizeRoute(route);
  if (route?.view === "studio" && target.view === "problems") {
    replaceRoute(target);
  }
  if (target.view === "workspace") {
    const resolvedId = target.problemId || state.activeProblem?.id || state.problemsPage?.items?.[0]?.id || null;
    if (!resolvedId) {
      const fallback = { view: "problems", problemId: null, leftTab: "problem" };
      lastAppliedHash = replaceRoute(fallback);
      activateView("problems");
      loadProblemsHome();
      return;
    }
    const canonical = { view: "workspace", problemId: resolvedId, leftTab: target.leftTab || "problem" };
    const canonicalHash = buildHash(canonical);
    if (window.location.hash !== canonicalHash) replaceRoute(canonical);
    lastAppliedHash = canonicalHash;
    if (state.activeProblem?.id === resolvedId) {
      activateView("workspace");
      activateLeftTab(canonical.leftTab);
    } else {
      loadProblem(resolvedId, canonical.leftTab);
    }
    return;
  }
  lastAppliedHash = buildHash(target);
  activateView(target.view);
  if (target.view === "problems") loadProblemsHome();
  else if (target.view === "insights") loadInsights();
  else if (target.view === "leaderboard") loadLeaderboard(state.leaderboardPage);
  else if (target.view === "studio") loadStudio();
}

function activateLeftTab(tab) {
  state.leftTab = tab;
  syncTabButtons("[data-ltab]", tab, "ltab");
  drawLeft();
  if (tab === "history" && state.activeProblem && !historyFresh) {
    refreshHistory();
  }
}

function selectLeftTab(tab) {
  if (!state.activeProblem) {
    activateLeftTab(tab);
    return;
  }
  const route = { view: "workspace", problemId: state.activeProblem.id, leftTab: tab };
  lastAppliedHash = pushRoute(route);
  activateLeftTab(tab);
}

async function refreshHistory() {
  const epoch = state.sessionEpoch;
  const signal = nextHistorySignal();
  state.historyLoading = true;
  if (state.leftTab === "history") drawLeft();
  try {
    const subs = await api.getSubmissions(0, 50, signal);
    if (signal.aborted || epoch !== state.sessionEpoch) return;
    state.historyAll = subs?.items || [];
    historyFresh = true;
    mergeSolvedIds(state.historyAll);
  } catch (err) {
    if (err?.name !== "AbortError" && epoch === state.sessionEpoch) toast(err.message, "error");
  } finally {
    if (!signal.aborted && epoch === state.sessionEpoch) {
      state.historyLoading = false;
      if (state.leftTab === "history") drawLeft();
    }
  }
}

async function loadProblem(problemId, targetTab = "problem") {
  const epoch = state.sessionEpoch;
  abortProblemRequests();
  const signal = nextProblemSignal();
  state.activeProblem = null;
  state.coachByProblem = {};
  state.hintsByProblem = {};
  state.gradingStage = null;
  state.activeResult = null;
  state.activeQuality = null;
  state.activeReview = null;
  state.reviewLoading = false;
  state.isSubmitting = false;
  state.historyLoading = false;
  state.selectedCaseIndex = 0;
  editor.clearQualityMarkers();
  const submitBtn = document.getElementById("submitBtn");
  if (submitBtn) submitBtn.disabled = false;
  activateView("workspace");
  drawResults();
  document.getElementById("leftBody").innerHTML = `<div class="skeleton"></div><div class="skeleton" style="width:70%"></div>`;
  try {
    const [detail, starter] = await Promise.all([api.getProblem(problemId, signal), api.getStarter(problemId, signal)]);
    if (signal.aborted || epoch !== state.sessionEpoch) return;
    state.activeProblem = detail;
    state.starterCode = starter.starterCode || "";
    document.getElementById("switcherLabel").textContent = `${detail.id}. ${detail.title}`;
    const draft = loadDraft(state.user.id, detail.id);
    editor.setValue(draft !== null ? draft : state.starterCode);
    activateLeftTab(targetTab);
    drawResults();
    setMobilePane("problem");
  } catch (err) {
    if (err?.name !== "AbortError" && epoch === state.sessionEpoch) toast(err.message, "error");
  }
}

function activateView(view) {
  state.view = view;
  document.querySelectorAll(".nav-btn").forEach((b) => b.classList.toggle("active", b.dataset.view === view));
  document.getElementById("problemsContainer").classList.toggle("hidden", view !== "problems");
  document.getElementById("workspaceContainer").classList.toggle("hidden", view !== "workspace");
  document.getElementById("insightsContainer").classList.toggle("hidden", view !== "insights");
  document.getElementById("leaderboardContainer").classList.toggle("hidden", view !== "leaderboard");
  document.getElementById("studioContainer").classList.toggle("hidden", view !== "studio");
}

function switchView(view) {
  navigateToRoute({ view, problemId: null, leftTab: "problem" });
}

async function loadProblemsHome() {
  const epoch = state.sessionEpoch;
  const signal = nextViewSignal();
  const el = document.getElementById("problemsContainer");
  renderProblemsHome(el, openProblem);
  try {
    const [topics, problems, subs, prog, recs] = await Promise.all([
      api.getTopics(signal),
      api.getProblems({ page: 0, size: 50 }, signal),
      api.getSubmissions(0, 50, signal),
      api.getProgress(signal).catch(() => null),
      api.getRecommendations(signal).catch(() => null)
    ]);
    if (signal.aborted || epoch !== state.sessionEpoch) return;
    state.topics = topics || [];
    state.problemsPage = problems || { items: [], page: 0, size: 50, totalElements: 0, totalPages: 1 };
    state.historyAll = subs?.items || [];
    historyFresh = true;
    mergeSolvedIds(state.historyAll);
    if (prog) {
      state.progress = prog;
      syncUserRatingUi(prog.currentRating);
    }
    if (recs) state.recommendations = recs;
    if (state.view === "problems") renderProblemsHome(el, openProblem);
  } catch (err) {
    if (err?.name !== "AbortError" && epoch === state.sessionEpoch) toast(err.message, "error");
  }
}

function syncTabButtons(selector, active, key) {
  document.querySelectorAll(selector).forEach((b) => b.classList.toggle("active", b.dataset[key] === active));
}

function setMobilePane(pane) {
  state.mobilePane = pane;
  document.querySelectorAll(".m-tab").forEach((b) => b.classList.toggle("active", b.dataset.mpane === pane));
  document.getElementById("paneLeft")?.setAttribute("data-mobile", pane);
  document.getElementById("paneRight")?.setAttribute("data-mobile", pane);
}

function drawLeft() {
  const el = document.getElementById("leftBody");
  if (!el) return;
  renderLeftPane(el, {
    onCopyText: (txt) => navigator.clipboard.writeText(txt).then(() => toast("Input copied.", "success")).catch(() => toast("Clipboard unavailable.", "warn")),
    onAskCoach: handleAskCoach,
    onRevealHint: handleRevealHint,
    onLoadSubmission: loadPastSubmission
  });
}

function drawResults() {
  const el = document.getElementById("resultsBody");
  if (!el) return;
  renderResultsPanel(el, {
    onJumpLine: (line) => { editor.revealLine(line); setMobilePane("code"); },
    onGenerateReview: handleGenerateReview
  });
}

async function handleAskCoach(message, btn) {
  const p = state.activeProblem;
  if (!p) return;
  const epoch = state.sessionEpoch;
  const signal = nextProblemActionSignal();
  btn.disabled = true;
  try {
    const res = await api.askCoach(p.id, state.coachLevel, message, signal);
    if (signal.aborted || epoch !== state.sessionEpoch || state.activeProblem?.id !== p.id) return;
    state.coachByProblem[p.id] = [res, ...(state.coachByProblem[p.id] || [])];
    drawLeft();
  } catch (err) {
    if (err?.name !== "AbortError" && epoch === state.sessionEpoch) { toast(err.message, "error"); btn.disabled = false; }
  }
}

async function handleRevealHint(summary, btn) {
  const p = state.activeProblem;
  if (!p) return;
  const epoch = state.sessionEpoch;
  const signal = nextProblemActionSignal();
  const current = (state.hintsByProblem[p.id] || []).reduce((m, h) => Math.max(m, h.hintLevel), 0);
  btn.disabled = true;
  try {
    const res = await api.requestNextHint(p.id, current, summary, signal);
    if (signal.aborted || epoch !== state.sessionEpoch || state.activeProblem?.id !== p.id) return;
    state.hintsByProblem[p.id] = [...(state.hintsByProblem[p.id] || []), res];
    drawLeft();
  } catch (err) {
    if (err?.name !== "AbortError" && epoch === state.sessionEpoch) { toast(err.message, "error"); btn.disabled = false; }
  }
}

async function loadPastSubmission(subId) {
  const epoch = state.sessionEpoch;
  const signal = nextPollSignal();
  try {
    const [result, quality] = await Promise.all([api.getSubmissionResult(subId, signal), api.getSubmissionQuality(subId, signal)]);
    if (signal.aborted || epoch !== state.sessionEpoch) return;
    state.gradingStage = null;
    state.activeResult = result;
    state.activeQuality = quality;
    state.activeReview = null;
    state.selectedCaseIndex = 0;
    editor.setQualityMarkers(quality?.analyzed ? quality.findings : []);
    state.rightTab = "verdict";
    syncTabButtons("[data-rtab]", state.rightTab, "rtab");
    drawResults();
    setMobilePane("output");
  } catch (err) {
    if (err?.name !== "AbortError" && epoch === state.sessionEpoch) toast(err.message, "error");
  }
}

async function submitSolution() {
  if (state.isSubmitting) return;
  if (!state.activeProblem) { toast("Select a problem first.", "warn"); return; }
  const code = editor.stripBom(editor.getValue());
  if (!code.trim()) { toast("Editor is empty.", "warn"); return; }
  const epoch = state.sessionEpoch;
  const problemId = state.activeProblem.id;
  const problemTitle = state.activeProblem.title;
  const btn = document.getElementById("submitBtn");
  state.isSubmitting = true;
  if (btn) btn.disabled = true;
  editor.clearQualityMarkers();
  state.gradingStage = "SUBMITTING";
  state.rightTab = "verdict";
  syncTabButtons("[data-rtab]", state.rightTab, "rtab");
  drawResults();
  setMobilePane("output");

  try {
    const ack = await api.submitCode(problemId, "Solution.java", code);
    if (epoch !== state.sessionEpoch) return;
    state.gradingStage = "COMPILING";
    drawResults();
    scheduleSubmissionPoll(new PollContext(ack.submissionId, problemId, problemTitle, epoch), 0, Date.now());
  } catch (err) {
    finishSubmittingState();
    state.gradingStage = null;
    drawResults();
    if (epoch === state.sessionEpoch) toast(err.message, "error");
  }
}

function PollContext(submissionId, problemId, problemTitle, epoch) {
  this.submissionId = submissionId;
  this.problemId = problemId;
  this.problemTitle = problemTitle;
  this.epoch = epoch;
}

function finishSubmittingState() {
  state.isSubmitting = false;
  const btn = document.getElementById("submitBtn");
  if (btn) btn.disabled = false;
}

function scheduleSubmissionPoll(ctx, attempt, startedAt) {
  const signal = nextPollSignal();
  const delayMs = POLL_DELAYS_MS[Math.min(attempt, POLL_DELAYS_MS.length - 1)];
  const timer = setTimeout(async () => {
    if (signal.aborted || ctx.epoch !== state.sessionEpoch) {
      stopPolling();
      return;
    }
    if (Date.now() - startedAt > MAX_POLL_DURATION_MS) {
      stopPolling();
      state.gradingStage = null;
      finishSubmittingState();
      drawResults();
      toast("Grading timed out. Check History tab.", "warn");
      return;
    }
    try {
      const result = await api.getSubmissionResult(ctx.submissionId, signal);
      if (signal.aborted || ctx.epoch !== state.sessionEpoch) return;
      if (!TERMINAL.has(result.status)) {
        state.gradingStage = result.status === "RUNNING" ? "RUNNING" : "COMPILING";
        drawResults();
        scheduleSubmissionPoll(ctx, attempt + 1, startedAt);
        return;
      }
      await finalizeSubmission(ctx, result, signal);
    } catch (err) {
      if (err?.name === "AbortError") return;
      stopPolling();
      state.gradingStage = null;
      finishSubmittingState();
      drawResults();
      if (ctx.epoch === state.sessionEpoch) toast(err.message, "error");
    }
  }, delayMs);
  setPollTimer(timer);
}

async function finalizeSubmission(ctx, result, signal) {
  const quality = result.status === "COMPILATION_ERROR"
    ? { submissionId: ctx.submissionId, analyzed: false, qualityScore: null, totalIssues: 0, advisoryNote: QUALITY_ADVISORY_NOTE, findings: [] }
    : await fetchQualityOrEmpty(ctx.submissionId, signal);
  if (signal.aborted || ctx.epoch !== state.sessionEpoch) return;
  stopPolling();
  state.gradingStage = null;
  state.activeResult = result;
  state.activeQuality = quality;
  state.activeReview = null;
  state.selectedCaseIndex = 0;
  if (state.activeProblem?.id === ctx.problemId) {
    editor.setQualityMarkers(quality?.analyzed ? quality.findings : []);
  }
  const wasAlreadySolved = state.solvedIds.has(ctx.problemId);
  prependSubmissionSummary(ctx, result);
  if (result.status === "ACCEPTED") state.solvedIds.add(ctx.problemId);
  state.leaderboard = null;
  state.recommendations = null;
  finishSubmittingState();
  drawResults();
  if (state.leftTab === "history") drawLeft();
  if (state.view === "problems") renderProblemsHome(document.getElementById("problemsContainer"), openProblem);
  toast(`Submission #${ctx.submissionId}: ${result.status}`, result.status === "ACCEPTED" ? "success" : "warn");
  if (result.status === "ACCEPTED" && !wasAlreadySolved) {
    refreshProfileRating(ctx.epoch);
  }
}

async function fetchQualityOrEmpty(submissionId, signal) {
  try {
    return await api.getSubmissionQuality(submissionId, signal);
  } catch (err) {
    if (err?.name === "AbortError") throw err;
    return null;
  }
}

function prependSubmissionSummary(ctx, result) {
  const summary = {
    submissionId: ctx.submissionId,
    problemId: ctx.problemId,
    problemTitle: ctx.problemTitle,
    status: result.status,
    passedTestCases: result.passedTestCases ?? 0,
    totalTestCases: result.totalTestCases ?? 0,
    executionTimeMs: result.executionTimeMs ?? 0,
    memoryUsedKb: result.memoryUsedKb ?? 0,
    createdAt: result.createdAt || new Date().toISOString(),
    completedAt: result.completedAt || new Date().toISOString()
  };
  const rest = (state.historyAll || []).filter((s) => s.submissionId !== ctx.submissionId);
  state.historyAll = [summary, ...rest];
  historyFresh = true;
}

async function refreshProfileRating(epoch) {
  try {
    const me = await api.getMe();
    if (epoch !== state.sessionEpoch || !me) return;
    state.user = me;
    syncUserRatingUi(me.rating);
    if (state.progress) state.progress.currentRating = me.rating;
  } catch (err) {
    console.debug("Rating refresh skipped:", err?.message || "network");
  }
}

async function handleGenerateReview(subId) {
  const epoch = state.sessionEpoch;
  const signal = nextProblemActionSignal();
  state.reviewLoading = true;
  drawResults();
  try {
    const rev = await api.requestAiReview(subId, signal);
    if (signal.aborted || epoch !== state.sessionEpoch) return;
    state.activeReview = rev;
  } catch (err) {
    if (err?.name !== "AbortError" && epoch === state.sessionEpoch) toast(err.message, "error");
  } finally {
    if (!signal.aborted && epoch === state.sessionEpoch) { state.reviewLoading = false; drawResults(); }
  }
}

async function loadInsights() {
  const epoch = state.sessionEpoch;
  const signal = nextViewSignal();
  const el = document.getElementById("insightsContainer");
  renderInsightsView(el, openProblem);
  try {
    const [prog, recs] = await Promise.all([api.getProgress(signal), api.getRecommendations(signal)]);
    if (signal.aborted || epoch !== state.sessionEpoch) return;
    state.progress = prog;
    state.recommendations = recs;
    syncUserRatingUi(prog.currentRating);
    renderInsightsView(el, openProblem);
  } catch (err) {
    if (err?.name !== "AbortError" && epoch === state.sessionEpoch) toast(err.message, "error");
  }
}

async function loadLeaderboard(page) {
  const epoch = state.sessionEpoch;
  const signal = nextViewSignal();
  state.leaderboardPage = page;
  const el = document.getElementById("leaderboardContainer");
  renderLeaderboardView(el, loadLeaderboard);
  try {
    const data = await api.getLeaderboard(page, 25, signal);
    if (signal.aborted || epoch !== state.sessionEpoch) return;
    state.leaderboard = data;
    renderLeaderboardView(el, loadLeaderboard);
  } catch (err) {
    if (err?.name !== "AbortError" && epoch === state.sessionEpoch) toast(err.message, "error");
  }
}

async function loadStudio() {
  const epoch = state.sessionEpoch;
  const signal = nextViewSignal();
  const el = document.getElementById("studioContainer");
  if (!isStudioAuthorized(state.user?.role)) return;
  if (state.user.role !== "ADMIN" && state.studioTab !== "author") state.studioTab = "author";
  try {
    if (state.studioTab === "users") {
      const f = state.studioData.userFilters || { search: "", role: "" };
      state.studioData.users = await api.getAdminUsers({ search: f.search, role: f.role, page: 0, size: 50 }, signal);
    }
    if (state.studioTab === "rules") state.studioData.rules = await api.getQualityRules(signal);
    if (state.studioTab === "ai") state.studioData.aiStatus = await api.getAiStatus(signal);
    if (state.studioTab === "audit") state.studioData.auditLogs = await api.getAuditLogs(0, 40, signal);
    if (signal.aborted || epoch !== state.sessionEpoch) return;
    renderStudioView(el, {
      onSwitchTab: (tab) => { state.studioTab = tab; loadStudio(); },
      onFilterUsers: (filters) => { state.studioData.userFilters = filters; loadStudio(); },
      onUpdateUserRole: handleUpdateUserRole,
      onCreateProblem: async (fd, form, btn) => {
        if (btn) btn.disabled = true;
        try {
          const driver = String(fd.get("driverCode") || "").trim();
          const created = await api.createProblem({
            slug: fd.get("slug"), title: fd.get("title"), difficulty: fd.get("difficulty"),
            difficultyRating: null, descriptionMd: fd.get("descriptionMd"),
            constraints: String(fd.get("constraints")).split(/\r?\n/).map((s) => s.trim()).filter(Boolean),
            starterCode: fd.get("starterCode"), driverCode: driver || null,
            timeLimitMs: Number(fd.get("timeLimitMs")),
            memoryLimitKb: Number(fd.get("memoryLimitKb")), comparisonPolicy: fd.get("comparisonPolicy"),
            topicCodes: fd.getAll("topicCodes")
          });
          toast(`Created problem #${created.id}.`, "success");
          form.reset();
          refreshCatalogAfterStudioMutation();
        } catch (err) { toast(err.message, "error"); }
        finally { if (btn) btn.disabled = false; }
      },
      onLoadProblemForEdit: async (id, btn) => {
        if (!id) { toast("Enter a valid Problem ID.", "warn"); return; }
        if (btn) btn.disabled = true;
        try {
          state.studioData.editingProblem = await api.getProblem(id);
          loadStudio();
        } catch (err) { toast(err.message, "error"); }
        finally { if (btn) btn.disabled = false; }
      },
      onCancelEditProblem: () => { state.studioData.editingProblem = null; loadStudio(); },
      onUpdateProblem: async (id, fd, btn) => {
        if (btn) btn.disabled = true;
        try {
          const driver = String(fd.get("driverCode") || "").trim();
          const updated = await api.updateProblem(id, {
            title: fd.get("title"), difficulty: fd.get("difficulty"),
            difficultyRating: null, descriptionMd: fd.get("descriptionMd"),
            constraints: String(fd.get("constraints")).split(/\r?\n/).map((s) => s.trim()).filter(Boolean),
            starterCode: fd.get("starterCode"), driverCode: driver || null,
            timeLimitMs: Number(fd.get("timeLimitMs")),
            memoryLimitKb: Number(fd.get("memoryLimitKb")), comparisonPolicy: fd.get("comparisonPolicy"),
            topicCodes: fd.getAll("topicCodes")
          });
          toast(`Updated problem #${updated.id}.`, "success");
          state.studioData.editingProblem = null;
          refreshCatalogAfterStudioMutation();
          loadStudio();
        } catch (err) { toast(err.message, "error"); }
        finally { if (btn) btn.disabled = false; }
      },
      onToggleProblemActive: async (id, active, btn) => {
        if (!id) return;
        if (btn) btn.disabled = true;
        try {
          if (active) await api.activateProblem(id); else await api.deactivateProblem(id);
          toast(`Problem #${id} ${active ? "reactivated" : "deactivated"}.`, "success");
          refreshCatalogAfterStudioMutation();
        } catch (err) { toast(err.message, "error"); }
        finally { if (btn) btn.disabled = false; }
      },
      onUpdateRule: async (code, payload) => {
        try { await api.updateQualityRule(code, payload); toast(`Updated ${code}.`, "success"); loadStudio(); }
        catch (err) { toast(err.message, "error"); }
      },
      onToggleAi: async (enabled) => {
        try { await api.updateAiStatus(enabled); toast("AI kill-switch updated.", "success"); loadStudio(); }
        catch (err) { toast(err.message, "error"); }
      }
    });
  } catch (err) {
    if (err?.name !== "AbortError" && epoch === state.sessionEpoch) toast(err.message, "error");
  }
}

async function handleUpdateUserRole(targetUser, nextRole) {
  if (!targetUser || nextRole === targetUser.role) {
    toast("Role is unchanged.", "info");
    return;
  }
  const confirmed = await confirmDialog({
    title: "Change User Role",
    message: `Change role for ${targetUser.username} from ${targetUser.role} to ${nextRole}?`,
    confirmLabel: "Update Role"
  });
  if (!confirmed) return;
  const epoch = state.sessionEpoch;
  try {
    const updated = await api.updateUserRole(targetUser.id, nextRole);
    if (epoch !== state.sessionEpoch) return;
    if (state.studioData.users?.items) {
      state.studioData.users.items = state.studioData.users.items.map((u) =>
        u.id === targetUser.id ? { ...u, role: updated.role } : u
      );
    }
    state.studioData.auditLogs = null;
    toast(`Updated ${targetUser.username} to ${updated.role}.`, "success");
    loadStudio();
  } catch (err) {
    if (epoch === state.sessionEpoch) toast(err.message, "error");
  }
}

function wireSplitters() {
  const shell = document.getElementById("workspaceShell");
  const paneR = document.getElementById("paneRight");
  const sx = document.getElementById("splitterX");
  const sy = document.getElementById("splitterY");
  let mode = null;
  sx.addEventListener("mousedown", () => { mode = "x"; sx.classList.add("splitter-dragging"); });
  sy.addEventListener("mousedown", () => { mode = "y"; sy.classList.add("splitter-dragging"); });
  window.addEventListener("mouseup", () => { mode = null; sx.classList.remove("splitter-dragging"); sy.classList.remove("splitter-dragging"); });
  window.addEventListener("mousemove", (e) => {
    if (mode === "x") {
      const r = shell.getBoundingClientRect();
      const pct = `${Math.min(68, Math.max(24, ((e.clientX - r.left) / r.width) * 100)).toFixed(1)}%`;
      shell.style.setProperty("--split-x", pct);
      saveSplitX(pct);
    } else if (mode === "y") {
      const r = paneR.getBoundingClientRect();
      const pct = `${Math.min(82, Math.max(28, ((e.clientY - r.top) / r.height) * 100)).toFixed(1)}%`;
      paneR.style.setProperty("--split-y", pct);
      saveSplitY(pct);
    }
  });
}

function wireFileTools() {
  const input = document.getElementById("javaUploadInput");
  const host = document.getElementById("editorHost");
  document.getElementById("uploadBtn").addEventListener("click", () => input.click());
  input.addEventListener("change", async () => {
    const file = input.files[0];
    if (!file) return;
    editor.setValue(await file.text());
    if (state.user && state.activeProblem) saveDraft(state.user.id, state.activeProblem.id, editor.getValue());
    toast(`Loaded ${file.name}`, "success");
    input.value = "";
  });
  host.addEventListener("dragover", (e) => { e.preventDefault(); host.classList.add("drag-over"); });
  host.addEventListener("dragleave", () => host.classList.remove("drag-over"));
  host.addEventListener("drop", async (e) => {
    e.preventDefault();
    host.classList.remove("drag-over");
    const file = e.dataTransfer.files[0];
    if (!file?.name.endsWith(".java")) { toast("Drop a .java file.", "warn"); return; }
    editor.setValue(await file.text());
    if (state.user && state.activeProblem) saveDraft(state.user.id, state.activeProblem.id, editor.getValue());
    toast(`Loaded ${file.name}`, "success");
  });
  const linkBtn = document.getElementById("linkBtn");
  const syncBtn = document.getElementById("syncBtn");
  if (!editor.supportsFileLink()) { linkBtn.disabled = true; linkBtn.title = "Requires Chrome on localhost"; }
  linkBtn.addEventListener("click", async () => {
    try {
      const linked = await editor.linkLocalFile();
      if (!linked) return;
      editor.setValue(linked.content);
      if (state.user && state.activeProblem) saveDraft(state.user.id, state.activeProblem.id, linked.content);
      const lbl = document.getElementById("linkedFileLabel");
      lbl.textContent = linked.name;
      lbl.classList.remove("hidden");
      syncBtn.classList.remove("hidden");
      toast(`Linked ${linked.name}`, "success");
    } catch (err) { if (err?.name !== "AbortError") toast("Could not link file.", "warn"); }
  });
  syncBtn.addEventListener("click", async () => {
    try {
      const synced = await editor.syncLinkedFile();
      if (!synced) return;
      editor.setValue(synced.content);
      if (state.user && state.activeProblem) saveDraft(state.user.id, state.activeProblem.id, synced.content);
      toast(`Synced ${synced.name}`, "success");
    } catch (err) { toast(`Sync failed: ${err?.message || "disk error"}`, "error"); }
  });
}

function openPalette() {
  openCommandPalette(overlayRoot, {
    switchView,
    selectProblem: openProblem,
    openCatalog: () => openCatalogDrawer(overlayRoot, { onSelectProblem: openProblem }),
    toggleTheme: () => applyTheme(currentTheme === "light" ? "dark" : "light"),
    resetStarter: doResetStarter,
    logout: () => performLogout(true)
  });
}

async function refreshCatalogAfterStudioMutation() {
  const epoch = state.sessionEpoch;
  try {
    const problems = await api.getProblems({ page: 0, size: 50 });
    if (epoch !== state.sessionEpoch) return;
    state.problemsPage = problems || { items: [], page: 0, size: 50, totalElements: 0, totalPages: 1 };
    if (state.view === "problems") renderProblemsHome(document.getElementById("problemsContainer"), openProblem);
  } catch (err) {
    if (epoch === state.sessionEpoch) toast(err.message, "error");
  }
}

async function doResetStarter() {
  if (!state.activeProblem) return;
  const confirmed = await confirmDialog({
    title: "Reset Editor",
    message: "Replace your current code with the problem starter template?",
    confirmLabel: "Reset Code",
    danger: true
  });
  if (!confirmed) return;
  clearDraft(state.user.id, state.activeProblem.id);
  editor.setValue(state.starterCode);
}

function wireAppEvents() {
  document.getElementById("brandHomeBtn").addEventListener("click", () => switchView("problems"));
  document.getElementById("problemSwitcherBtn").addEventListener("click", () => openCatalogDrawer(overlayRoot, { onSelectProblem: openProblem }));
  document.getElementById("cmdPaletteBtn").addEventListener("click", openPalette);
  document.getElementById("appThemeBtn").addEventListener("click", () => {
    applyTheme(currentTheme === "light" ? "dark" : "light");
    document.getElementById("appThemeBtn").innerHTML = icon(currentTheme === "light" ? "moon" : "sun", 15);
  });
  document.querySelectorAll(".nav-btn").forEach((b) => b.addEventListener("click", () => switchView(b.dataset.view)));
  document.querySelectorAll("[data-ltab]").forEach((b) => b.addEventListener("click", () => selectLeftTab(b.dataset.ltab)));
  document.querySelectorAll("[data-rtab]").forEach((b) => b.addEventListener("click", () => {
    state.rightTab = b.dataset.rtab; syncTabButtons("[data-rtab]", state.rightTab, "rtab"); drawResults();
  }));
  document.querySelectorAll(".m-tab").forEach((b) => b.addEventListener("click", () => setMobilePane(b.dataset.mpane)));
  const dd = document.getElementById("userDropdown");
  const menuBtn = document.getElementById("userMenuBtn");
  menuBtn.addEventListener("click", () => {
    const open = dd.classList.toggle("hidden");
    menuBtn.setAttribute("aria-expanded", String(!open));
  });
  document.getElementById("ddInsightsBtn").addEventListener("click", () => { dd.classList.add("hidden"); switchView("insights"); });
  document.getElementById("ddLogoutBtn").addEventListener("click", () => performLogout(true));
  document.getElementById("submitBtn").addEventListener("click", submitSolution);
  document.getElementById("resetBtn").addEventListener("click", doResetStarter);
  wireSplitters();
  wireFileTools();
  if (!hashListenerBound) {
    hashListenerBound = true;
    window.addEventListener("hashchange", () => {
      if (!state.user || window.location.hash === lastAppliedHash) return;
      applyRoute(readCurrentRoute());
    });
  }
  if (!globalKeysBound) {
    globalKeysBound = true;
    window.addEventListener("keydown", (e) => {
      if (!state.user) return;
      if ((e.ctrlKey || e.metaKey) && e.key.toLowerCase() === "k") { e.preventDefault(); openPalette(); }
      else if ((e.ctrlKey || e.metaKey) && e.key === "Enter" && state.view === "workspace") { e.preventDefault(); submitSolution(); }
    });
  }
}

async function boot() {
  applyTheme(currentTheme);
  setUnauthorizedHandler(() => {
    if (state.user) performLogout(false);
    else showAuthOnly();
  });
  try {
    const me = await api.getMeSilent();
    await mountAuthenticatedApp(me);
  } catch (err) {
    showAuthOnly();
  }
}

boot();
