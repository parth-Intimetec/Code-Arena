const THEME_KEY = "codearena:theme";
const SPLIT_X_KEY = "codearena:splitX";
const SPLIT_Y_KEY = "codearena:splitY";

function emptyState() {
  return {
    sessionEpoch: 0,
    user: null,
    view: "problems",
    mobilePane: "problem",
    leftTab: "problem",
    rightTab: "verdict",
    studioTab: "author",
    topics: [],
    problemsPage: { items: [], page: 0, size: 50, totalElements: 0, totalPages: 1 },
    catalogFilters: { q: "", topic: "", difficulty: "", status: "", page: 0, size: 50 },
    solvedIds: new Set(),
    activeProblem: null,
    starterCode: "",
    coachByProblem: {},
    coachLevel: 1,
    hintsByProblem: {},
    historyAll: [],
    historyLoading: false,
    historyOnlyCurrent: true,
    activeSubmissionId: null,
    isSubmitting: false,
    gradingStage: null,
    activeResult: null,
    selectedCaseIndex: 0,
    activeQuality: null,
    activeReview: null,
    reviewLoading: false,
    progress: null,
    recommendations: null,
    leaderboard: null,
    leaderboardPage: 0,
    studioData: {
      users: null,
      userFilters: { search: "", role: "" },
      editingProblem: null,
      rules: [],
      aiStatus: null,
      auditLogs: null
    },
    linkedFileName: null
  };
}

export const state = emptyState();

let problemController = null;
let viewController = null;
let pollController = null;
let historyController = null;
let problemActionController = null;
let pollTimer = null;

function abortController(ctrl) {
  if (ctrl) ctrl.abort();
}

export function nextProblemSignal() {
  abortController(problemController);
  problemController = new AbortController();
  return problemController.signal;
}

export function nextViewSignal() {
  abortController(viewController);
  viewController = new AbortController();
  return viewController.signal;
}

export function nextHistorySignal() {
  abortController(historyController);
  historyController = new AbortController();
  return historyController.signal;
}

export function nextProblemActionSignal() {
  abortController(problemActionController);
  problemActionController = new AbortController();
  return problemActionController.signal;
}

export function abortProblemRequests() {
  stopPolling();
  abortController(problemController);
  abortController(historyController);
  abortController(problemActionController);
  problemController = null;
  historyController = null;
  problemActionController = null;
}

export function nextPollSignal() {
  stopPolling();
  pollController = new AbortController();
  return pollController.signal;
}

export function setPollTimer(timerId) {
  pollTimer = timerId;
}

export function stopPolling() {
  if (pollTimer !== null) {
    clearTimeout(pollTimer);
    pollTimer = null;
  }
  abortController(pollController);
  pollController = null;
}

export function resetSessionState() {
  const nextEpoch = state.sessionEpoch + 1;
  abortProblemRequests();
  abortController(viewController);
  viewController = null;
  Object.assign(state, emptyState());
  state.sessionEpoch = nextEpoch;
}

export function draftKey(userId, problemId) {
  return `codearena:draft:${userId}:${problemId}`;
}

export function saveDraft(userId, problemId, code) {
  if (!userId || !problemId) return;
  try {
    localStorage.setItem(draftKey(userId, problemId), code);
  } catch (err) {
    console.debug("Draft save skipped:", err?.name || "storage");
  }
}

export function loadDraft(userId, problemId) {
  if (!userId || !problemId) return null;
  try {
    return localStorage.getItem(draftKey(userId, problemId));
  } catch (err) {
    console.debug("Draft load skipped:", err?.name || "storage");
    return null;
  }
}

export function clearDraft(userId, problemId) {
  if (!userId || !problemId) return;
  try {
    localStorage.removeItem(draftKey(userId, problemId));
  } catch (err) {
    console.debug("Draft clear skipped:", err?.name || "storage");
  }
}

export function loadTheme() {
  try {
    return localStorage.getItem(THEME_KEY) === "light" ? "light" : "dark";
  } catch (err) {
    console.debug("Theme read skipped:", err?.name || "storage");
    return "dark";
  }
}

export function saveTheme(theme) {
  try {
    localStorage.setItem(THEME_KEY, theme === "light" ? "light" : "dark");
  } catch (err) {
    console.debug("Theme save skipped:", err?.name || "storage");
  }
}

export function loadSplitRatios() {
  try {
    return {
      x: localStorage.getItem(SPLIT_X_KEY) || "42%",
      y: localStorage.getItem(SPLIT_Y_KEY) || "60%"
    };
  } catch (err) {
    console.debug("Split ratio read skipped:", err?.name || "storage");
    return { x: "42%", y: "60%" };
  }
}

export function saveSplitX(pct) {
  try {
    localStorage.setItem(SPLIT_X_KEY, pct);
  } catch (err) {
    console.debug("Split X save skipped:", err?.name || "storage");
  }
}

export function saveSplitY(pct) {
  try {
    localStorage.setItem(SPLIT_Y_KEY, pct);
  } catch (err) {
    console.debug("Split Y save skipped:", err?.name || "storage");
  }
}
