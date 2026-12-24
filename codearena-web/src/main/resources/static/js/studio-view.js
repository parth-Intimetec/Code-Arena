import { esc } from "./icons.js";
import { state } from "./store.js";

let userSearchTimer = null;

function roleBadge(role) {
  const cls = role === "ADMIN" ? "pill-amber"
    : role === "PROBLEM_AUTHOR" ? "pill-info" : "pill-neutral";
  return `<span class="pill ${cls}">${esc(role)}</span>`;
}

function formatJoined(iso) {
  if (!iso) return "—";
  return String(iso).slice(0, 10);
}

function renderProblemFormFields(prefix, problem, topics) {
  const p = problem || {};
  const selectedCodes = new Set((p.topics || []).map((t) => t.code));
  const constraintsText = Array.isArray(p.constraints) ? p.constraints.join("\n") : "1 <= n <= 100000";
  const topicBoxes = (topics || []).map((t) =>
    `<label class="chip"><input type="checkbox" name="topicCodes" value="${esc(t.code)}"${selectedCodes.has(t.code) ? " checked" : ""}> ${esc(t.name)}</label>`
  ).join("");
  const diff = p.difficulty || "EASY";
  const pol = p.comparisonPolicy || "TRIMMED_LINES";
  return `<div class="field-grid">
      ${prefix === "create" ? `<div class="field"><label for="${prefix}Slug">Slug (kebab-case)</label><input id="${prefix}Slug" name="slug" type="text" required placeholder="queue-batch-router"></div>` : ""}
      <div class="field"><label for="${prefix}Title">Title</label><input id="${prefix}Title" name="title" type="text" required value="${esc(p.title || "")}" placeholder="Queue Batch Router"></div>
      <div class="field"><label for="${prefix}Diff">Difficulty</label><select id="${prefix}Diff" name="difficulty">
        <option${diff === "EASY" ? " selected" : ""}>EASY</option><option${diff === "MEDIUM" ? " selected" : ""}>MEDIUM</option><option${diff === "HARD" ? " selected" : ""}>HARD</option>
      </select></div>
      <div class="field"><label for="${prefix}Policy">Comparison</label><select id="${prefix}Policy" name="comparisonPolicy">
        <option${pol === "TRIMMED_LINES" ? " selected" : ""}>TRIMMED_LINES</option><option${pol === "EXACT" ? " selected" : ""}>EXACT</option><option${pol === "FLOAT_TOLERANCE" ? " selected" : ""}>FLOAT_TOLERANCE</option>
      </select></div>
      <div class="field"><label for="${prefix}Time">Time Limit (ms)</label><input id="${prefix}Time" name="timeLimitMs" type="number" value="${esc(p.timeLimitMs ?? 2000)}" min="200" max="10000"></div>
      <div class="field"><label for="${prefix}Mem">Memory Limit (KB)</label><input id="${prefix}Mem" name="memoryLimitKb" type="number" value="${esc(p.memoryLimitKb ?? 262144)}" min="65536" max="524288"></div>
    </div>
    <div class="field"><label for="${prefix}Desc">Description (Markdown)</label><textarea id="${prefix}Desc" name="descriptionMd" rows="4" required>${esc(p.descriptionMd || "")}</textarea></div>
    <div class="field"><label for="${prefix}Constraints">Constraints (one per line)</label><textarea id="${prefix}Constraints" name="constraints" rows="2" required>${esc(constraintsText)}</textarea></div>
    <div class="field"><label for="${prefix}Starter">Starter Code</label><textarea id="${prefix}Starter" name="starterCode" rows="4" class="mono" required>${esc(p.starterCode || "class Solution {\n    public int solve(int[] nums) {\n        return 0;\n    }\n}")}</textarea></div>
    <div class="field"><label for="${prefix}Driver">Hidden Driver Code (optional Main.java)</label><textarea id="${prefix}Driver" name="driverCode" rows="4" class="mono" placeholder="public class Main { public static void main(String[] args) { ... } }"></textarea></div>
    <div class="field"><span>Topics</span><div class="row-gap">${topicBoxes}</div></div>`;
}

function renderAuthorTab() {
  const editing = state.studioData.editingProblem;
  const editCard = editing
    ? `<form id="editProblemForm" class="form-stack" style="padding:12px 0 0">
        <div class="muted">Editing Problem #${esc(editing.id)} (${esc(editing.slug)}). Leave Hidden Driver Code blank to preserve existing driver.</div>
        ${renderProblemFormFields("edit", editing, state.topics)}
        <div class="row-gap">
          <button type="submit" class="btn btn-primary" id="saveProblemEditBtn">Save Changes</button>
          <button type="button" class="btn" id="cancelProblemEditBtn">Cancel</button>
        </div>
      </form>`
    : "";
  return `<div class="card" style="margin-bottom:14px">
    <h3 style="margin:0 0 12px;font-size:14px">Create Problem</h3>
    <form id="createProblemForm" class="form-stack" style="padding:0">
      ${renderProblemFormFields("create", null, state.topics)}
      <div><button type="submit" class="btn btn-primary" id="createProblemSubmitBtn">Create Problem</button></div>
    </form>
  </div>
  <div class="card" style="margin-bottom:14px">
    <h3 style="margin:0 0 10px;font-size:14px">Edit Existing Problem</h3>
    <div class="row-gap">
      <input id="editProblemLookupId" name="editProblemLookupId" aria-label="Problem ID to edit" type="number" min="1" placeholder="Problem ID" value="${esc(editing?.id || "")}" style="width:140px">
      <button type="button" class="btn btn-xs" id="loadProblemEditBtn">Load Problem</button>
    </div>
    ${editCard}
  </div>
  <div class="card">
    <h3 style="margin:0 0 10px;font-size:14px">Problem Visibility</h3>
    <div class="row-gap">
      <input id="studioProblemId" name="studioProblemId" aria-label="Problem ID for visibility toggle" type="number" placeholder="Problem ID" style="width:140px">
      <button type="button" class="btn btn-xs" id="studioDeactivateBtn">Deactivate</button>
      <button type="button" class="btn btn-primary btn-xs" id="studioActivateBtn">Reactivate</button>
    </div>
  </div>`;
}

function renderUsersTab() {
  const filters = state.studioData.userFilters || { search: "", role: "" };
  const users = state.studioData.users?.items || [];
  const rows = users.length
    ? users.map((u) => {
        const isSelf = Boolean(state.user && u.id === state.user.id);
        const roleOpts = ["LEARNER", "PROBLEM_AUTHOR", "ADMIN"]
          .map((r) => `<option value="${r}"${u.role === r ? " selected" : ""}>${r}</option>`)
          .join("");
        return `<tr>
          <td><strong>${esc(u.username)}</strong>${isSelf ? ` <span class="pill pill-easy">You</span>` : ""}<div class="muted">${esc(u.email)}</div></td>
          <td class="mono tabular">${esc(u.eloRating)}</td>
          <td class="mono muted tabular">${esc(formatJoined(u.createdAt))}</td>
          <td>${roleBadge(u.role)}</td>
          <td><div class="inline-role-action">
            <select data-role-select="${esc(u.id)}" aria-label="Role for ${esc(u.username)}"${isSelf ? " disabled" : ""}>${roleOpts}</select>
            <button type="button" class="btn btn-xs btn-primary" data-update-role="${esc(u.id)}"${isSelf ? " disabled" : ""}>Update</button>
          </div></td>
        </tr>`;
      }).join("")
    : `<tr><td colspan="5" class="empty-box">No users match your filter.</td></tr>`;

  return `<div class="filter-toolbar">
      <div class="input-wrap" style="flex:1;min-width:200px">
        <input type="text" id="adminUserSearch" name="adminUserSearch" placeholder="Search username or email..." value="${esc(filters.search)}" aria-label="Search users">
      </div>
      <select id="adminUserRoleFilter" name="adminUserRoleFilter" aria-label="Filter by role">
        <option value=""${!filters.role ? " selected" : ""}>All Roles</option>
        <option value="LEARNER"${filters.role === "LEARNER" ? " selected" : ""}>LEARNER</option>
        <option value="PROBLEM_AUTHOR"${filters.role === "PROBLEM_AUTHOR" ? " selected" : ""}>PROBLEM_AUTHOR</option>
        <option value="ADMIN"${filters.role === "ADMIN" ? " selected" : ""}>ADMIN</option>
      </select>
    </div>
    <div class="table-wrap"><table class="data-table">
      <thead><tr><th>User</th><th>Elo</th><th>Joined</th><th>Role</th><th>Action</th></tr></thead>
      <tbody>${rows}</tbody>
    </table></div>`;
}

function renderRulesTab() {
  const rows = (state.studioData.rules || []).map((r) => `<tr>
    <td class="mono"><strong>${esc(r.ruleCode)}</strong><div class="muted">${esc(r.description)}</div></td>
    <td><span class="pill pill-neutral">${esc(r.defaultSeverity)}</span></td>
    <td><input type="number" min="0" max="50" value="${esc(r.penaltyPoints)}" data-penalty="${esc(r.ruleCode)}" aria-label="Penalty for ${esc(r.ruleCode)}" style="width:68px"></td>
    <td><span class="pill ${r.enabled ? "pill-easy" : "pill-hard"}">${r.enabled ? "ENABLED" : "DISABLED"}</span></td>
    <td><button type="button" class="btn btn-xs" data-toggle-rule="${esc(r.ruleCode)}" data-enabled="${r.enabled}" data-sev="${esc(r.defaultSeverity)}" data-cfg="${esc(r.configJson)}">${r.enabled ? "Disable" : "Enable"}</button></td>
  </tr>`).join("");
  return `<div class="table-wrap"><table class="data-table">
    <thead><tr><th>Rule</th><th>Severity</th><th>Penalty</th><th>State</th><th>Action</th></tr></thead>
    <tbody>${rows || `<tr><td colspan="5" class="empty-box">No rules loaded.</td></tr>`}</tbody>
  </table></div>`;
}

function renderAiTab() {
  const st = state.studioData.aiStatus || { provider: "NONE", enabled: false, circuitBreakerState: "UNKNOWN" };
  return `<div class="card">
    <h3 style="margin:0 0 10px;font-size:14px">AI Coach Kill-Switch</h3>
    <div class="row-gap" style="margin-bottom:14px">
      <span class="pill pill-amber">Provider: ${esc(st.provider)}</span>
      <span class="pill pill-info">Breaker: ${esc(st.circuitBreakerState)}</span>
      <span class="pill ${st.enabled ? "pill-easy" : "pill-hard"}">${st.enabled ? "LIVE" : "DISABLED"}</span>
    </div>
    <button type="button" class="btn ${st.enabled ? "btn-danger" : "btn-primary"}" id="aiKillBtn" data-next="${!st.enabled}">
      ${st.enabled ? "Disable AI Coach (Fallback Only)" : "Enable AI Coach"}
    </button>
  </div>`;
}

function renderAuditTab() {
  const logs = state.studioData.auditLogs?.items || [];
  const rows = logs.map((a) => `<tr data-audit-row>
    <td class="mono muted tabular">${esc(a.createdAt)}</td>
    <td class="mono">${esc(a.action)}</td>
    <td>${esc(a.actorRole)} #${esc(a.actorUserId ?? "-")}</td>
    <td class="mono">${esc(a.resourceType)}:${esc(a.resourceId)}</td>
    <td class="mono muted">${esc(a.metadataJson)}</td>
  </tr>`).join("");
  return `<div class="field" style="max-width:300px;margin-bottom:10px">
      <input type="text" id="auditSearch" name="auditSearch" aria-label="Filter audit entries" placeholder="Filter audit entries...">
    </div>
    <div class="table-wrap"><table class="data-table">
      <thead><tr><th>Time</th><th>Action</th><th>Actor</th><th>Resource</th><th>Metadata</th></tr></thead>
      <tbody>${rows || `<tr><td colspan="5" class="empty-box">No audit entries found.</td></tr>`}</tbody>
    </table></div>`;
}

export function renderStudioView(containerEl, callbacks) {
  const isAdmin = state.user?.role === "ADMIN";
  const tab = isAdmin ? state.studioTab : "author";
  const tabs = `<div class="studio-tabs">
    <button type="button" class="btn btn-xs ${tab === "author" ? "btn-primary" : ""}" data-stab="author">Author Problems</button>
    ${isAdmin ? `
      <button type="button" class="btn btn-xs ${tab === "users" ? "btn-primary" : ""}" data-stab="users">Users &amp; Roles</button>
      <button type="button" class="btn btn-xs ${tab === "rules" ? "btn-primary" : ""}" data-stab="rules">AST Quality Rules</button>
      <button type="button" class="btn btn-xs ${tab === "ai" ? "btn-primary" : ""}" data-stab="ai">AI Control</button>
      <button type="button" class="btn btn-xs ${tab === "audit" ? "btn-primary" : ""}" data-stab="audit">Audit Logs</button>
    ` : ""}
  </div>`;
  const body = tab === "author" ? renderAuthorTab()
    : tab === "users" ? renderUsersTab()
      : tab === "rules" ? renderRulesTab()
        : tab === "ai" ? renderAiTab()
          : renderAuditTab();

  containerEl.innerHTML = `<div class="page-container">
    <div class="page-header"><div><h1>Author &amp; Admin Studio</h1><p>Role-guarded catalog authoring, user roles, AST rule tuning, AI kill-switch, and audit trail.</p></div></div>
    ${tabs}${body}
  </div>`;

  wireStudioEvents(containerEl, callbacks);
}

function wireStudioEvents(containerEl, callbacks) {
  containerEl.querySelectorAll("[data-stab]").forEach((btn) =>
    btn.addEventListener("click", () => callbacks.onSwitchTab(btn.dataset.stab))
  );
  const form = containerEl.querySelector("#createProblemForm");
  if (form) form.addEventListener("submit", (e) => {
    e.preventDefault();
    const btn = containerEl.querySelector("#createProblemSubmitBtn");
    callbacks.onCreateProblem(new FormData(form), form, btn);
  });
  const loadBtn = containerEl.querySelector("#loadProblemEditBtn");
  if (loadBtn) loadBtn.addEventListener("click", () => callbacks.onLoadProblemForEdit(Number(containerEl.querySelector("#editProblemLookupId").value), loadBtn));
  const editForm = containerEl.querySelector("#editProblemForm");
  if (editForm) editForm.addEventListener("submit", (e) => {
    e.preventDefault();
    const btn = containerEl.querySelector("#saveProblemEditBtn");
    callbacks.onUpdateProblem(state.studioData.editingProblem.id, new FormData(editForm), btn);
  });
  const cancelEditBtn = containerEl.querySelector("#cancelProblemEditBtn");
  if (cancelEditBtn) cancelEditBtn.addEventListener("click", () => callbacks.onCancelEditProblem());
  const deact = containerEl.querySelector("#studioDeactivateBtn");
  if (deact) deact.addEventListener("click", () => callbacks.onToggleProblemActive(Number(containerEl.querySelector("#studioProblemId").value), false, deact));
  const act = containerEl.querySelector("#studioActivateBtn");
  if (act) act.addEventListener("click", () => callbacks.onToggleProblemActive(Number(containerEl.querySelector("#studioProblemId").value), true, act));
  wireUserRoleEvents(containerEl, callbacks);
  containerEl.querySelectorAll("[data-toggle-rule]").forEach((btn) =>
    btn.addEventListener("click", () => {
      const code = btn.dataset.toggleRule;
      const pen = Number(containerEl.querySelector(`[data-penalty="${code}"]`).value);
      callbacks.onUpdateRule(code, {
        defaultSeverity: btn.dataset.sev,
        penaltyPoints: pen,
        enabled: btn.dataset.enabled !== "true",
        configJson: btn.dataset.cfg
      });
    })
  );
  const aiBtn = containerEl.querySelector("#aiKillBtn");
  if (aiBtn) aiBtn.addEventListener("click", () => callbacks.onToggleAi(aiBtn.dataset.next === "true"));
  const auditSearch = containerEl.querySelector("#auditSearch");
  if (auditSearch) {
    auditSearch.addEventListener("input", () => {
      const q = auditSearch.value.trim().toLowerCase();
      containerEl.querySelectorAll("[data-audit-row]").forEach((row) => {
        row.classList.toggle("hidden", Boolean(q) && !row.textContent.toLowerCase().includes(q));
      });
    });
  }
}

function wireUserRoleEvents(containerEl, callbacks) {
  const search = containerEl.querySelector("#adminUserSearch");
  if (search) {
    search.addEventListener("input", () => {
      clearTimeout(userSearchTimer);
      userSearchTimer = setTimeout(() => {
        callbacks.onFilterUsers({ search: search.value, role: state.studioData.userFilters?.role || "" });
      }, 250);
    });
  }
  const roleFilter = containerEl.querySelector("#adminUserRoleFilter");
  if (roleFilter) {
    roleFilter.addEventListener("change", () => {
      callbacks.onFilterUsers({ search: state.studioData.userFilters?.search || "", role: roleFilter.value });
    });
  }
  containerEl.querySelectorAll("[data-update-role]").forEach((btn) =>
    btn.addEventListener("click", () => {
      const id = Number(btn.dataset.updateRole);
      const user = (state.studioData.users?.items || []).find((u) => u.id === id);
      const selectEl = containerEl.querySelector(`[data-role-select="${id}"]`);
      if (user && selectEl) callbacks.onUpdateUserRole(user, selectEl.value);
    })
  );
}
