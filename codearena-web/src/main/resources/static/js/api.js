let onUnauthorized = () => {};
let refreshPromise = null;

export class ApiError extends Error {
  constructor(status, message, errorCode) {
    super(message);
    this.name = "ApiError";
    this.status = status;
    this.errorCode = errorCode || "";
  }
}

export function setUnauthorizedHandler(fn) {
  onUnauthorized = fn;
}

function parseError(status, text) {
  if (!text) return new ApiError(status, `Request failed (HTTP ${status}).`);
  try {
    const body = JSON.parse(text);
    const msg = body.detail || body.message || body.title || `HTTP ${status}`;
    return new ApiError(status, msg, body.errorCode);
  } catch (err) {
    console.debug("Non-JSON error response:", err?.name || "parse");
    return new ApiError(status, text.slice(0, 220));
  }
}

function refreshTokensOnce() {
  if (refreshPromise) return refreshPromise;
  refreshPromise = fetch("/api/auth/refresh", {
    method: "POST",
    credentials: "same-origin",
    headers: { Accept: "application/json" }
  })
    .then((res) => res.ok)
    .catch((err) => {
      console.debug("Cookie session refresh failed:", err?.message || "network");
      return false;
    })
    .finally(() => {
      refreshPromise = null;
    });
  return refreshPromise;
}

async function request(path, options = {}, isRetry = false) {
  const headers = Object.assign({ Accept: "application/json" }, options.headers || {});
  if (options.body) headers["Content-Type"] = "application/json";

  let response;
  try {
    response = await fetch(path, {
      method: options.method || "GET",
      credentials: "same-origin",
      headers,
      signal: options.signal,
      body: options.body ? JSON.stringify(options.body) : undefined
    });
  } catch (err) {
    if (err?.name === "AbortError") throw err;
    throw new ApiError(0, "Backend is unreachable. Verify the server is running.");
  }

  if (response.status === 401 && !options.skipAuth && !isRetry) {
    const refreshed = await refreshTokensOnce();
    if (refreshed) return request(path, options, true);
    if (!options.suppressUnauthorized) onUnauthorized();
    throw new ApiError(401, "Your session expired. Please sign in again.");
  }

  if (response.status === 204) return null;
  const text = await response.text();
  if (!response.ok) {
    if (response.status === 401 && !options.skipAuth && !options.suppressUnauthorized) {
      onUnauthorized();
    }
    throw parseError(response.status, text);
  }
  return text ? JSON.parse(text) : null;
}

function queryString(params) {
  const sp = new URLSearchParams();
  Object.entries(params || {}).forEach(([k, v]) => {
    if (v !== undefined && v !== null && String(v).trim() !== "") sp.set(k, String(v).trim());
  });
  const encoded = sp.toString();
  return encoded ? `?${encoded}` : "";
}

export const api = {
  login: (identifier, password) =>
    request("/api/auth/login", {
      method: "POST",
      body: { identifier, password },
      skipAuth: true
    }),
  register: (username, email, password) =>
    request("/api/auth/register", {
      method: "POST",
      body: { username, email, password },
      skipAuth: true
    }),
  async logoutBestEffort() {
    try {
      await fetch("/api/auth/logout", {
        method: "POST",
        credentials: "same-origin",
        headers: { Accept: "application/json" }
      });
    } catch (err) {
      console.debug("Logout API skipped:", err?.message || "network");
    }
  },
  getMe: (signal) => request("/api/users/me", { signal }),
  getMeSilent: () => request("/api/users/me", { suppressUnauthorized: true }),
  getTopics: (signal) => request("/api/topics", { signal }),
  getProblems: (params, signal) => request(`/api/problems${queryString(params)}`, { signal }),
  getProblem: (id, signal) => request(`/api/problems/${encodeURIComponent(id)}`, { signal }),
  getStarter: (id, signal) => request(`/api/problems/${encodeURIComponent(id)}/starter`, { signal }),
  submitCode: (problemId, fileName, sourceCode) =>
    request("/api/submissions", {
      method: "POST",
      body: { problemId, language: "JAVA", fileName, sourceCode }
    }),
  getSubmissions: (page = 0, size = 40, signal) =>
    request(`/api/submissions${queryString({ page, size })}`, { signal }),
  getSubmissionResult: (id, signal) =>
    request(`/api/submissions/${encodeURIComponent(id)}/result`, { signal }),
  getSubmissionQuality: (id, signal) =>
    request(`/api/submissions/${encodeURIComponent(id)}/quality`, { signal }),
  askCoach: (problemId, hintLevel, userMessage, signal) =>
    request(`/api/problems/${encodeURIComponent(problemId)}/coach`, {
      method: "POST",
      signal,
      body: { mode: "GUIDED", hintLevel, userMessage: userMessage || "" }
    }),
  requestNextHint: (problemId, currentHintLevel, userAttemptSummary, signal) =>
    request(`/api/problems/${encodeURIComponent(problemId)}/hints`, {
      method: "POST",
      signal,
      body: { currentHintLevel, userAttemptSummary: userAttemptSummary || "" }
    }),
  requestAiReview: (submissionId, signal) =>
    request(`/api/submissions/${encodeURIComponent(submissionId)}/ai-review`, {
      method: "POST",
      signal
    }),
  getProgress: (signal) => request("/api/users/me/progress", { signal }),
  getRecommendations: (signal) => request("/api/users/me/recommendations", { signal }),
  getLeaderboard: (page = 0, size = 25, signal) =>
    request(`/api/leaderboard${queryString({ page, size })}`, { signal }),
  createProblem: (payload) => request("/api/author/problems", { method: "POST", body: payload }),
  updateProblem: (id, payload) =>
    request(`/api/author/problems/${encodeURIComponent(id)}`, { method: "PUT", body: payload }),
  deactivateProblem: (id) =>
    request(`/api/author/problems/${encodeURIComponent(id)}/deactivate`, { method: "PATCH" }),
  activateProblem: (id) =>
    request(`/api/author/problems/${encodeURIComponent(id)}/activate`, { method: "PATCH" }),
  getQualityRules: (signal) => request("/api/admin/quality-rules", { signal }),
  updateQualityRule: (ruleCode, payload) =>
    request(`/api/admin/quality-rules/${encodeURIComponent(ruleCode)}`, {
      method: "PATCH",
      body: payload
    }),
  getAiStatus: (signal) => request("/api/admin/ai/status", { signal }),
  updateAiStatus: (enabled) =>
    request("/api/admin/ai/status", { method: "PATCH", body: { enabled } }),
  getAuditLogs: (page = 0, size = 40, signal) =>
    request(`/api/admin/audit-logs${queryString({ page, size })}`, { signal }),
  getAdminUsers: (params, signal) =>
    request(`/api/admin/users${queryString(params)}`, { signal }),
  updateUserRole: (userId, role) =>
    request(`/api/admin/users/${encodeURIComponent(userId)}/role`, {
      method: "PATCH",
      body: { role }
    })
};
