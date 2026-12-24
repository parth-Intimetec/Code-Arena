const MONACO_CDN = "https://cdn.jsdelivr.net/npm/monaco-editor@0.58.0/min/vs";

let hostEl = null;
let monacoEditor = null;
let decorations = [];
let fallbackTa = null;
let fallbackGutter = null;
let currentValue = "";
let currentTheme = "dark";
let onChangeFn = () => {};
let onSubmitFn = () => {};
let linkedHandle = null;
let mountSeq = 0;

export function stripBom(text) {
  if (!text) return "";
  return text.charCodeAt(0) === 0xfeff ? text.slice(1) : text;
}

function loadScript(src, timeoutMs = 4500) {
  return new Promise((resolve, reject) => {
    const timer = setTimeout(() => reject(new Error("script timeout")), timeoutMs);
    const el = document.createElement("script");
    el.src = src;
    el.async = true;
    el.onload = () => { clearTimeout(timer); resolve(); };
    el.onerror = () => { clearTimeout(timer); reject(new Error("script failed")); };
    document.head.appendChild(el);
  });
}

function updateGutter() {
  if (!fallbackTa || !fallbackGutter) return;
  const lines = Math.max(1, fallbackTa.value.split("\n").length);
  let text = "";
  for (let i = 1; i <= lines; i++) text += `${i}\n`;
  fallbackGutter.textContent = text;
}

function mountFallback() {
  if (!hostEl) return;
  hostEl.innerHTML = "";
  const wrap = document.createElement("div");
  wrap.className = "fallback-editor";

  const gutter = document.createElement("div");
  gutter.className = "editor-gutter";

  const ta = document.createElement("textarea");
  ta.id = "codeFallbackInput";
  ta.name = "sourceCode";
  ta.className = "code-fallback";
  ta.spellcheck = false;
  ta.setAttribute("autocapitalize", "off");
  ta.setAttribute("autocomplete", "off");
  ta.setAttribute("aria-label", "Java Solution Editor");
  ta.value = currentValue;

  ta.addEventListener("input", () => {
    currentValue = stripBom(ta.value);
    updateGutter();
    onChangeFn(currentValue);
  });
  ta.addEventListener("scroll", () => { gutter.scrollTop = ta.scrollTop; });
  ta.addEventListener("keydown", handleFallbackKey);

  wrap.append(gutter, ta);
  hostEl.appendChild(wrap);
  fallbackTa = ta;
  fallbackGutter = gutter;
  updateGutter();
}

function handleFallbackKey(e) {
  if ((e.ctrlKey || e.metaKey) && e.key === "Enter") {
    e.preventDefault();
    onSubmitFn();
    return;
  }
  if (e.key === "Tab" && fallbackTa) {
    e.preventDefault();
    const start = fallbackTa.selectionStart;
    const end = fallbackTa.selectionEnd;
    fallbackTa.value = `${fallbackTa.value.slice(0, start)}    ${fallbackTa.value.slice(end)}`;
    fallbackTa.selectionStart = fallbackTa.selectionEnd = start + 4;
    currentValue = fallbackTa.value;
    updateGutter();
    onChangeFn(currentValue);
  }
}

async function ensureMonacoLoaded() {
  if (window.monaco?.editor) return true;
  await loadScript(`${MONACO_CDN}/loader.js`);
  await new Promise((resolve, reject) => {
    const timer = setTimeout(() => reject(new Error("monaco timeout")), 5500);
    window.require.config({ paths: { vs: MONACO_CDN } });
    window.require(["vs/editor/editor.main"], () => {
      clearTimeout(timer);
      resolve();
    }, (err) => {
      clearTimeout(timer);
      reject(err);
    });
  });
  return Boolean(window.monaco?.editor);
}

export async function mountEditor(el, theme, callbacks) {
  const token = ++mountSeq;
  hostEl = el;
  currentTheme = theme === "light" ? "light" : "dark";
  onChangeFn = callbacks.onChange || (() => {});
  onSubmitFn = callbacks.onSubmit || (() => {});
  mountFallback();
  try {
    const ready = await ensureMonacoLoaded();
    if (!ready || token !== mountSeq || !hostEl) return;
    hostEl.innerHTML = "";
    fallbackTa = null;
    fallbackGutter = null;
    monacoEditor = window.monaco.editor.create(hostEl, {
      value: currentValue,
      language: "java",
      theme: currentTheme === "light" ? "vs" : "vs-dark",
      automaticLayout: true,
      minimap: { enabled: false },
      fontSize: 13,
      fontFamily: '"JetBrains Mono", "Cascadia Code", Consolas, monospace',
      fontLigatures: true,
      tabSize: 4,
      smoothScrolling: true,
      scrollBeyondLastLine: false,
      padding: { top: 12, bottom: 12 }
    });
    monacoEditor.onDidChangeModelContent(() => {
      currentValue = stripBom(monacoEditor.getValue());
      onChangeFn(currentValue);
    });
    monacoEditor.addCommand(
      window.monaco.KeyMod.CtrlCmd | window.monaco.KeyCode.Enter,
      () => onSubmitFn()
    );
  } catch (err) {
    console.debug("Using built-in fallback editor:", err?.message || "offline");
  }
}

export function setValue(code) {
  currentValue = stripBom(code || "");
  if (monacoEditor) {
    if (monacoEditor.getValue() !== currentValue) monacoEditor.setValue(currentValue);
    return;
  }
  if (fallbackTa) {
    fallbackTa.value = currentValue;
    updateGutter();
  }
}

export function getValue() {
  if (monacoEditor) return stripBom(monacoEditor.getValue());
  if (fallbackTa) return stripBom(fallbackTa.value);
  return currentValue;
}

export function setTheme(theme) {
  currentTheme = theme === "light" ? "light" : "dark";
  if (monacoEditor && window.monaco?.editor) {
    window.monaco.editor.setTheme(currentTheme === "light" ? "vs" : "vs-dark");
  }
}

export function setQualityMarkers(findings) {
  if (!monacoEditor || !window.monaco?.editor) return;
  const model = monacoEditor.getModel();
  if (!model) return;
  const maxLine = model.getLineCount();
  const markers = (findings || []).map((f) => {
    const line = Math.min(maxLine, Math.max(1, Number(f.lineNumber) || 1));
    const sev = f.severity === "HIGH"
      ? window.monaco.MarkerSeverity.Error
      : f.severity === "MEDIUM"
        ? window.monaco.MarkerSeverity.Warning
        : window.monaco.MarkerSeverity.Info;
    return {
      startLineNumber: line,
      endLineNumber: line,
      startColumn: 1,
      endColumn: model.getLineMaxColumn(line),
      severity: sev,
      message: `[${f.ruleCode}] ${f.message} — ${f.suggestion}`
    };
  });
  window.monaco.editor.setModelMarkers(model, "codearena-ast", markers);
}

export function clearQualityMarkers() {
  if (!monacoEditor || !window.monaco?.editor) return;
  const model = monacoEditor.getModel();
  if (model) window.monaco.editor.setModelMarkers(model, "codearena-ast", []);
}

export function revealLine(lineNumber) {
  const line = Math.max(1, Number(lineNumber) || 1);
  if (monacoEditor && window.monaco?.Range) {
    monacoEditor.revealLineInCenter(line);
    monacoEditor.setPosition({ lineNumber: line, column: 1 });
    monacoEditor.focus();
    decorations = monacoEditor.deltaDecorations(decorations, [{
      range: new window.monaco.Range(line, 1, line, 1),
      options: { isWholeLine: true, className: "ast-line-highlight" }
    }]);
    setTimeout(() => {
      if (monacoEditor) decorations = monacoEditor.deltaDecorations(decorations, []);
    }, 2400);
    return;
  }
  if (fallbackTa) {
    const lines = fallbackTa.value.split("\n");
    let offset = 0;
    for (let i = 0; i < Math.min(line - 1, lines.length); i++) offset += lines[i].length + 1;
    fallbackTa.focus();
    fallbackTa.setSelectionRange(offset, offset + (lines[line - 1] || "").length);
  }
}

export function clearAndDispose() {
  mountSeq += 1;
  currentValue = "";
  linkedHandle = null;
  if (monacoEditor) {
    clearQualityMarkers();
    monacoEditor.setValue("");
    monacoEditor.dispose();
    monacoEditor = null;
  }
  decorations = [];
  if (fallbackTa) fallbackTa.value = "";
  fallbackTa = null;
  fallbackGutter = null;
  if (hostEl) hostEl.innerHTML = "";
  hostEl = null;
  document.querySelectorAll(".monaco-aria-container").forEach((node) => node.remove());
}

export function supportsFileLink() {
  return typeof window.showOpenFilePicker === "function";
}

export async function linkLocalFile() {
  if (!supportsFileLink()) return null;
  const [handle] = await window.showOpenFilePicker({
    multiple: false,
    types: [{ description: "Java source files", accept: { "text/x-java-source": [".java"], "text/plain": [".java"] } }]
  });
  linkedHandle = handle;
  const file = await handle.getFile();
  return { name: file.name, content: stripBom(await file.text()) };
}

export async function syncLinkedFile() {
  if (!linkedHandle) return null;
  const file = await linkedHandle.getFile();
  return { name: file.name, content: stripBom(await file.text()) };
}
