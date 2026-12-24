const VALID_VIEWS = new Set(["problems", "workspace", "insights", "leaderboard", "studio"]);
const VALID_LEFT_TABS = new Set(["problem", "coach", "hints", "history"]);
const DEFAULT_ROUTE = Object.freeze({ view: "problems", problemId: null, leftTab: "problem" });

export function isStudioAuthorized(role) {
  return role === "PROBLEM_AUTHOR" || role === "ADMIN";
}

export function parseHash(rawHash) {
  const cleaned = String(rawHash || "").replace(/^#\/?/, "").trim();
  if (!cleaned) return { ...DEFAULT_ROUTE };

  const parts = cleaned.split("/").filter(Boolean);
  const view = parts[0];
  if (!VALID_VIEWS.has(view)) return { ...DEFAULT_ROUTE };
  if (view !== "workspace") return { view, problemId: null, leftTab: "problem" };

  const parsedId = parts[1] && /^\d+$/.test(parts[1]) ? Number(parts[1]) : null;
  const problemId = parsedId && parsedId > 0 ? parsedId : null;
  const leftTab = parts[2] && VALID_LEFT_TABS.has(parts[2]) ? parts[2] : "problem";
  return { view: "workspace", problemId, leftTab };
}

export function buildHash(route) {
  if (!route || !VALID_VIEWS.has(route.view)) return "#/problems";
  if (route.view !== "workspace") return `#/${route.view}`;
  if (!route.problemId) return "#/workspace";
  const tab = VALID_LEFT_TABS.has(route.leftTab) ? route.leftTab : "problem";
  return tab === "problem" ? `#/workspace/${route.problemId}` : `#/workspace/${route.problemId}/${tab}`;
}

export function readCurrentRoute() {
  return parseHash(window.location.hash);
}

export function pushRoute(route) {
  const target = buildHash(route);
  if (window.location.hash !== target) {
    window.location.hash = target;
  }
  return target;
}

export function replaceRoute(route) {
  const target = buildHash(route);
  window.history.replaceState(null, "", target);
  return target;
}

export function clearRouteHash() {
  window.history.replaceState(null, "", "/");
}

