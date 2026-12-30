const TOKEN_KEY = "sentix_token";
let isRegisterMode = false;

const authView = document.getElementById("authView");
const appView = document.getElementById("appView");
const authError = document.getElementById("authError");
const toast = document.getElementById("toast");
let toastTimer;

function showToast(msg) {
  toast.textContent = msg;
  toast.classList.add("show");
  clearTimeout(toastTimer);
  toastTimer = setTimeout(() => toast.classList.remove("show"), 2600);
}

function escapeHtml(str) {
  return String(str ?? "")
    .replace(/&/g, "&amp;").replace(/</g, "&lt;").replace(/>/g, "&gt;")
    .replace(/"/g, "&quot;").replace(/'/g, "&#039;");
}

function getToken() { return localStorage.getItem(TOKEN_KEY); }

async function api(path, options = {}) {
  const headers = { ...(options.headers || {}) };
  const token = getToken();
  if (token) headers.Authorization = "Bearer " + token;
  if (!(options.body instanceof FormData) && options.body && !headers["Content-Type"]) {
    headers["Content-Type"] = "application/json";
  }
  const res = await fetch(path, { ...options, headers });
  if (res.status === 401 && path !== "/api/auth/login") {
    logout();
    throw new Error("Session expired. Please login again.");
  }
  const data = await res.json().catch(() => ({}));
  if (!res.ok) throw new Error(data.error || "Request failed.");
  return data;
}

// Auth tabs
document.getElementById("loginTab").addEventListener("click", () => setAuthMode(false));
document.getElementById("registerTab").addEventListener("click", () => setAuthMode(true));

function setAuthMode(register) {
  isRegisterMode = register;
  document.getElementById("loginTab").classList.toggle("active", !register);
  document.getElementById("registerTab").classList.toggle("active", register);
  document.getElementById("nameGroup").classList.toggle("hidden", !register);
  document.getElementById("authSubmit").textContent = register ? "Create Account" : "Login";
  authError.textContent = "";
}

document.getElementById("authForm").addEventListener("submit", async (e) => {
  e.preventDefault();
  authError.textContent = "";
  const name = document.getElementById("authName").value.trim();
  const email = document.getElementById("authEmail").value.trim();
  const password = document.getElementById("authPassword").value;

  try {
    const endpoint = isRegisterMode ? "/api/auth/register" : "/api/auth/login";
    const payload = isRegisterMode ? { name, email, password } : { email, password };
    const data = await api(endpoint, { method: "POST", body: JSON.stringify(payload) });
    localStorage.setItem(TOKEN_KEY, data.token);
    enterApp(data);
    showToast(isRegisterMode ? "Account created!" : "Welcome back, " + data.name + "!");
  } catch (err) {
    authError.textContent = err.message;
  }
});

function logout() {
  localStorage.removeItem(TOKEN_KEY);
  appView.classList.add("hidden");
  authView.classList.remove("hidden");
}
document.getElementById("logoutBtn").addEventListener("click", logout);

async function enterApp(user) {
  authView.classList.add("hidden");
  appView.classList.remove("hidden");
  document.getElementById("userLabel").textContent = user.name + " (" + user.email + ")";
  await Promise.all([loadStats(), loadHistory()]);
}

// Mode switch (Text vs File)
document.querySelectorAll(".mode-btn").forEach((btn) => {
  btn.addEventListener("click", () => {
    document.querySelectorAll(".mode-btn").forEach((b) => b.classList.toggle("active", b === btn));
    const isFile = btn.dataset.mode === "file";
    document.getElementById("textForm").classList.toggle("hidden", isFile);
    document.getElementById("fileForm").classList.toggle("hidden", !isFile);
  });
});

// Analyze Text
document.getElementById("textForm").addEventListener("submit", async (e) => {
  e.preventDefault();
  const title = document.getElementById("textTitle").value.trim();
  const text = document.getElementById("textInput").value.trim();
  try {
    const res = await api("/api/analysis/text", { method: "POST", body: JSON.stringify({ title, text }) });
    renderResult(res);
    showToast("Analysis saved!");
    await Promise.all([loadStats(), loadHistory()]);
  } catch (err) {
    showToast(err.message);
  }
});

// Analyze File
document.getElementById("fileForm").addEventListener("submit", async (e) => {
  e.preventDefault();
  const title = document.getElementById("fileTitle").value.trim();
  const fileInput = document.getElementById("fileInput");
  if (!fileInput.files.length) return showToast("Please pick a .txt or .csv file.");
  const formData = new FormData();
  if (title) formData.append("title", title);
  formData.append("file", fileInput.files[0]);

  try {
    const res = await api("/api/analysis/file", { method: "POST", body: formData });
    renderResult(res);
    fileInput.value = "";
    showToast("File analyzed & saved!");
    await Promise.all([loadStats(), loadHistory()]);
  } catch (err) {
    showToast(err.message);
  }
});

function renderResult(r) {
  document.getElementById("resultEmpty").classList.add("hidden");
  document.getElementById("resultBox").classList.remove("hidden");

  const badge = document.getElementById("resBadge");
  badge.textContent = r.sentimentLabel;
  badge.className = "badge " + r.sentimentLabel;
  document.getElementById("resScore").textContent = (r.score > 0 ? "+" : "") + r.score;
  document.getElementById("resMeta").textContent =
    `${r.title} • ${r.totalEntries} line(s) • ${r.totalWords} meaningful words • +${r.positiveCount} / -${r.negativeCount} hits`;

  document.getElementById("barPos").style.width = r.positivePercent + "%";
  document.getElementById("barNeu").style.width = r.neutralPercent + "%";
  document.getElementById("barNeg").style.width = r.negativePercent + "%";
  document.getElementById("pctPos").textContent = `Pos: ${r.positivePercent}%`;
  document.getElementById("pctNeu").textContent = `Neu: ${r.neutralPercent}%`;
  document.getElementById("pctNeg").textContent = `Neg: ${r.negativePercent}%`;

  const kwBox = document.getElementById("resKeywords");
  if (!r.topKeywords) {
    kwBox.innerHTML = `<span class="muted small">No dictionary keywords matched.</span>`;
  } else {
    kwBox.innerHTML = r.topKeywords.split(",")
      .map((item) => {
        const [word, count] = item.split(":");
        return `<span class="chip">${escapeHtml(word)} <strong>(${escapeHtml(count)})</strong></span>`;
      }).join("");
  }
}

async function loadStats() {
  const s = await api("/api/analysis/stats");
  document.getElementById("statTotal").textContent = s.total;
  document.getElementById("statPos").textContent = s.positive;
  document.getElementById("statNeg").textContent = s.negative;
  document.getElementById("statAvg").textContent = s.averageScore;
  document.getElementById("lexiconPill").textContent =
    `Dictionary: +${s.lexiconPositiveCount} / -${s.lexiconNegativeCount}`;
}

async function loadHistory() {
  const filter = document.getElementById("historyFilter").value;
  const rows = await api("/api/analysis/history?sentiment=" + encodeURIComponent(filter));
  const tbody = document.getElementById("historyBody");
  if (!rows.length) {
    tbody.innerHTML = `<tr><td colspan="7" class="muted">No records yet.</td></tr>`;
    return;
  }
  tbody.innerHTML = rows.map((r) => `
    <tr>
      <td>${escapeHtml(r.title)}</td>
      <td>${escapeHtml(r.sourceType)}</td>
      <td><span class="badge ${escapeHtml(r.sentimentLabel)}">${escapeHtml(r.sentimentLabel)}</span></td>
      <td>${r.score > 0 ? "+" : ""}${r.score}</td>
      <td>${r.totalWords}</td>
      <td class="preview-col" title="${escapeHtml(r.previewText)}">${escapeHtml(r.previewText)}</td>
      <td><button type="button" class="btn-danger" data-del="${r.id}">Delete</button></td>
    </tr>
  `).join("");

  tbody.querySelectorAll("[data-del]").forEach((btn) => {
    btn.addEventListener("click", async () => {
      try {
        await api("/api/analysis/" + btn.dataset.del, { method: "DELETE" });
        showToast("Record deleted.");
        await Promise.all([loadStats(), loadHistory()]);
      } catch (err) { showToast(err.message); }
    });
  });
}

document.getElementById("historyFilter").addEventListener("change", loadHistory);

// Export CSV
document.getElementById("exportBtn").addEventListener("click", async () => {
  try {
    const res = await fetch("/api/analysis/export", {
      headers: { Authorization: "Bearer " + getToken() }
    });
    if (!res.ok) throw new Error("Export failed.");
    const blob = await res.blob();
    const url = URL.createObjectURL(blob);
    const a = document.createElement("a");
    a.href = url;
    a.download = "sentix-history.csv";
    a.click();
    URL.revokeObjectURL(url);
  } catch (err) { showToast(err.message); }
});

// Live Dictionary Word Add
document.getElementById("lexiconForm").addEventListener("submit", async (e) => {
  e.preventDefault();
  const type = document.getElementById("lexType").value;
  const word = document.getElementById("lexWord").value.trim();
  try {
    const data = await api("/api/analysis/lexicon", {
      method: "POST",
      body: JSON.stringify({ type, word })
    });
    document.getElementById("lexWord").value = "";
    showToast(data.message);
    await loadStats();
  } catch (err) { showToast(err.message); }
});

// Auto-login on page refresh
(async function init() {
  if (!getToken()) return;
  try {
    const user = await api("/api/auth/me");
    await enterApp(user);
  } catch {
    logout();
  }
})();