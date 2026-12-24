import { api } from "./api.js";
import { esc, icon } from "./icons.js";

export function renderAuthShell(rootEl, options) {
  let mode = "login";
  let showPassword = false;

  function draw(errorMsg = "") {
    const isReg = mode === "register";
    rootEl.innerHTML = `<div class="auth-shell">
      <div class="auth-card">
        <div class="auth-brand">
          <div class="auth-brand-id">
            <img src="/favicon.svg" alt="CodeArena" width="28" height="28">
            <div>
              <h1>CodeArena</h1>
              <p>Java 25 Coding Studio</p>
            </div>
          </div>
          <button type="button" class="icon-btn" id="authThemeBtn" aria-label="Toggle theme">
            ${icon(options.getTheme() === "light" ? "moon" : "sun", 16)}
          </button>
        </div>

        <div class="segmented" role="tablist" aria-label="Authentication mode">
          <button type="button" class="seg-btn${!isReg ? " active" : ""}" data-auth-mode="login">Sign In</button>
          <button type="button" class="seg-btn${isReg ? " active" : ""}" data-auth-mode="register">Create Account</button>
        </div>

        <form class="form-stack" id="authForm" novalidate>
          ${isReg ? `
            <div class="field">
              <label for="authUsername">Username</label>
              <input id="authUsername" name="username" type="text" autocomplete="username" placeholder="e.g. java_builder" required>
            </div>
            <div class="field">
              <label for="authEmail">Email</label>
              <input id="authEmail" name="email" type="email" autocomplete="email" placeholder="you@example.com" required>
            </div>
          ` : `
            <div class="field">
              <label for="authIdentifier">Username or Email</label>
              <input id="authIdentifier" name="identifier" type="text" autocomplete="username" placeholder="admin or you@example.com" required>
            </div>
          `}
          <div class="field">
            <label for="authPassword">Password</label>
            <div class="input-wrap">
              <input id="authPassword" name="password" type="${showPassword ? "text" : "password"}" autocomplete="${isReg ? "new-password" : "current-password"}" placeholder="Minimum 8 characters" required>
              <button type="button" class="input-icon-btn" id="togglePwBtn" aria-label="Toggle password visibility">
                ${icon(showPassword ? "eyeOff" : "eye", 15)}
              </button>
            </div>
          </div>
          ${errorMsg ? `<div class="error-banner" role="alert">${icon("alert", 15)}<span>${esc(errorMsg)}</span></div>` : ""}
          <button type="submit" class="btn btn-primary btn-block" id="authSubmitBtn">${isReg ? "Create Account" : "Sign In"}</button>
        </form>
        <div class="auth-footer">Local-first Java 25 competitive coding studio.</div>
      </div>
    </div>`;

    rootEl.querySelector("#authThemeBtn").addEventListener("click", () => {
      options.onToggleTheme();
      draw(errorMsg);
    });
    rootEl.querySelectorAll("[data-auth-mode]").forEach((btn) =>
      btn.addEventListener("click", () => {
        mode = btn.dataset.authMode;
        draw("");
      })
    );
    rootEl.querySelector("#togglePwBtn").addEventListener("click", () => {
      const preserved = {
        u: rootEl.querySelector("#authUsername")?.value || "",
        e: rootEl.querySelector("#authEmail")?.value || "",
        i: rootEl.querySelector("#authIdentifier")?.value || "",
        p: rootEl.querySelector("#authPassword")?.value || ""
      };
      showPassword = !showPassword;
      draw(errorMsg);
      if (rootEl.querySelector("#authUsername")) rootEl.querySelector("#authUsername").value = preserved.u;
      if (rootEl.querySelector("#authEmail")) rootEl.querySelector("#authEmail").value = preserved.e;
      if (rootEl.querySelector("#authIdentifier")) rootEl.querySelector("#authIdentifier").value = preserved.i;
      rootEl.querySelector("#authPassword").value = preserved.p;
    });
    rootEl.querySelector("#authForm").addEventListener("submit", async (e) => {
      e.preventDefault();
      await submitAuth(isReg);
    });
  }

  async function submitAuth(isReg) {
    const pw = rootEl.querySelector("#authPassword").value;
    if (!pw || pw.length < 8) {
      draw("Password must be at least 8 characters.");
      return;
    }
    const btn = rootEl.querySelector("#authSubmitBtn");
    btn.disabled = true;
    btn.textContent = isReg ? "Creating..." : "Signing in...";
    try {
      if (isReg) {
        const username = rootEl.querySelector("#authUsername").value.trim();
        const email = rootEl.querySelector("#authEmail").value.trim();
        if (!username || !email) {
          draw("Username and email are required.");
          return;
        }
        await api.register(username, email, pw);
      } else {
        const identifier = rootEl.querySelector("#authIdentifier").value.trim();
        if (!identifier) {
          draw("Enter your username or email.");
          return;
        }
        await api.login(identifier, pw);
      }
      await options.onAuthenticated();
    } catch (err) {
      draw(err?.message || "Authentication failed.");
    }
  }

  draw("");
}
