import { esc, icon } from "./icons.js";

function focusableInside(container) {
  return [...container.querySelectorAll('button:not([disabled]), [href], input:not([disabled]), select:not([disabled]), textarea:not([disabled]), [tabindex]:not([tabindex="-1"])')];
}

function trapTabKey(e, container) {
  const items = focusableInside(container);
  if (!items.length) return;
  const first = items[0];
  const last = items[items.length - 1];
  if (e.shiftKey && document.activeElement === first) {
    e.preventDefault();
    last.focus();
  } else if (!e.shiftKey && document.activeElement === last) {
    e.preventDefault();
    first.focus();
  }
}

export function confirmDialog(options) {
  const overlayRoot = document.getElementById("overlay-root");
  const title = options.title || "Confirm Action";
  const message = options.message || "Are you sure you want to continue?";
  const confirmLabel = options.confirmLabel || "Confirm";
  const cancelLabel = options.cancelLabel || "Cancel";
  const danger = Boolean(options.danger);
  const previousFocus = document.activeElement;

  return new Promise((resolve) => {
    const previous = overlayRoot.innerHTML;
    let settled = false;

    const finish = (result) => {
      if (settled) return;
      settled = true;
      window.removeEventListener("keydown", onKeyDown, true);
      overlayRoot.innerHTML = previous;
      if (previousFocus && typeof previousFocus.focus === "function") previousFocus.focus();
      resolve(result);
    };

    const onKeyDown = (e) => {
      const card = overlayRoot.querySelector(".confirm-card");
      if (e.key === "Escape") { e.preventDefault(); e.stopPropagation(); finish(false); }
      else if (e.key === "Enter") { e.preventDefault(); e.stopPropagation(); finish(true); }
      else if (e.key === "Tab" && card) trapTabKey(e, card);
    };

    overlayRoot.innerHTML = `<div class="overlay-backdrop confirm-backdrop" id="confirmBackdrop">
      <div class="confirm-card" role="alertdialog" aria-modal="true" aria-labelledby="confirmTitle" aria-describedby="confirmDesc">
        <div class="drawer-head">
          <h2 id="confirmTitle">${esc(title)}</h2>
          <button type="button" class="icon-btn" id="confirmCloseBtn" aria-label="Close">${icon("x", 16)}</button>
        </div>
        <div class="confirm-body">
          <p id="confirmDesc">${esc(message)}</p>
        </div>
        <div class="confirm-actions">
          <button type="button" class="btn" id="confirmCancelBtn">${esc(cancelLabel)}</button>
          <button type="button" class="btn ${danger ? "btn-danger" : "btn-primary"}" id="confirmOkBtn">${esc(confirmLabel)}</button>
        </div>
      </div>
    </div>`;

    overlayRoot.querySelector("#confirmCloseBtn").addEventListener("click", () => finish(false));
    overlayRoot.querySelector("#confirmCancelBtn").addEventListener("click", () => finish(false));
    overlayRoot.querySelector("#confirmOkBtn").addEventListener("click", () => finish(true));
    overlayRoot.querySelector("#confirmBackdrop").addEventListener("click", (e) => {
      if (e.target.id === "confirmBackdrop") finish(false);
    });
    window.addEventListener("keydown", onKeyDown, true);
    overlayRoot.querySelector("#confirmOkBtn").focus();
  });
}
