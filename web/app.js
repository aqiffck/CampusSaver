// CampusSaver Multi-Page Frontend Logic (Vanilla JS, integer cents math, zero-flash PJAX navigation)

const STORAGE_KEY = "campussaver_state_v1";
const PALETTE = ["#56a8e8", "#34a853", "#f4b400", "#f26b3a", "#8b7be8", "#38bdf8"];

const defaultState = {
  userId: null,
  studentName: "John",
  livingType: "hostel",
  hasScholarship: false,
  budgetCents: 100000, // RM 1,000.00
  displayCurrency: "MYR",
  rates: {
    MYR: 10000,
    USD: 2100,
    SGD: 2900
  },
  users: [
    { id: "U1", name: "John", role: "STUDENT" }
  ],
  templates: {
    hostel: { Food: 40, Transport: 10, Academic: 20, Savings: 15, Other: 15 },
    commuter: { Food: 30, Transport: 25, Academic: 20, Savings: 10, Other: 15 }
  },
  transactions: [],
  goalTargetCents: 30000, // RM 300.00
  goalSavedCents: 0,
  lastSplit: null
};

let state = loadState();
let pendingRoundUpCents = 0;
let latestSponsorReportText = "";
let isNavigating = false;

function loadState() {
  try {
    const raw = localStorage.getItem(STORAGE_KEY);
    if (raw) {
      return Object.assign({}, defaultState, JSON.parse(raw));
    }
  } catch (e) {
    // Ignore storage errors
  }
  return Object.assign({}, defaultState);
}

function saveState() {
  try {
    localStorage.setItem(STORAGE_KEY, JSON.stringify(state));
  } catch (e) {
    // Ignore storage errors
  }
}

function drawRoundedBox(ctx, x, y, w, h, r) {
  ctx.beginPath();
  ctx.moveTo(x + r, y);
  ctx.lineTo(x + w - r, y);
  ctx.quadraticCurveTo(x + w, y, x + w, y + r);
  ctx.lineTo(x + w, y + h - r);
  ctx.quadraticCurveTo(x + w, y + h, x + w - r, y + h);
  ctx.lineTo(x + r, y + h);
  ctx.quadraticCurveTo(x, y + h, x, y + h - r);
  ctx.lineTo(x, y + r);
  ctx.quadraticCurveTo(x, y, x + r, y);
  ctx.closePath();
}

function makePlaceholderImage(key) {
  const canvas = document.createElement("canvas");
  canvas.width = 96;
  canvas.height = 96;
  const ctx = canvas.getContext("2d");
  if (!ctx) return "";

  ctx.lineWidth = 3.5;
  ctx.lineCap = "round";
  ctx.lineJoin = "round";
  ctx.strokeStyle = "#18181b";

  if (key === "logo") {
    ctx.fillStyle = "#56a8e8";
    ctx.beginPath();
    ctx.arc(48, 48, 36, Math.PI * 0.5, Math.PI * 1.5);
    ctx.closePath();
    ctx.fill();
    ctx.stroke();

    ctx.fillStyle = "#f4b400";
    ctx.beginPath();
    ctx.moveTo(48, 48);
    ctx.arc(48, 48, 36, -Math.PI * 0.5, 0.28);
    ctx.closePath();
    ctx.fill();
    ctx.stroke();

    ctx.fillStyle = "#34a853";
    ctx.beginPath();
    ctx.moveTo(52, 52);
    ctx.arc(52, 52, 33, 0.28, Math.PI * 0.5);
    ctx.closePath();
    ctx.fill();
    ctx.stroke();
  } else if (key === "buddy-blue") {
    ctx.fillStyle = "#56a8e8";
    drawRoundedBox(ctx, 16, 20, 64, 58, 20);
    ctx.fill();
    ctx.stroke();

    ctx.fillStyle = "#18181b";
    ctx.beginPath();
    ctx.arc(36, 45, 4, 0, Math.PI * 2);
    ctx.arc(60, 45, 4, 0, Math.PI * 2);
    ctx.fill();

    ctx.beginPath();
    ctx.moveTo(39, 59);
    ctx.quadraticCurveTo(48, 66, 57, 59);
    ctx.stroke();
  } else if (key === "buddy-green") {
    ctx.fillStyle = "#34a853";
    ctx.beginPath();
    ctx.arc(48, 50, 32, 0, Math.PI * 2);
    ctx.fill();
    ctx.stroke();

    ctx.fillStyle = "#ffffff";
    ctx.beginPath();
    ctx.arc(37, 45, 4, 0, Math.PI * 2);
    ctx.arc(59, 45, 4, 0, Math.PI * 2);
    ctx.fill();

    ctx.strokeStyle = "#ffffff";
    ctx.beginPath();
    ctx.moveTo(40, 58);
    ctx.quadraticCurveTo(48, 65, 56, 58);
    ctx.stroke();
  } else if (key === "buddy-coral") {
    ctx.fillStyle = "#f26b3a";
    drawRoundedBox(ctx, 18, 18, 60, 62, 26);
    ctx.fill();
    ctx.stroke();

    ctx.fillStyle = "#18181b";
    ctx.beginPath();
    ctx.arc(37, 44, 4, 0, Math.PI * 2);
    ctx.arc(59, 44, 4, 0, Math.PI * 2);
    ctx.fill();

    ctx.fillStyle = "#faf8f4";
    ctx.beginPath();
    ctx.arc(48, 59, 5.5, 0, Math.PI * 2);
    ctx.fill();
    ctx.stroke();
  } else if (key === "empty") {
    ctx.fillStyle = "#fef7e0";
    drawRoundedBox(ctx, 16, 26, 64, 44, 12);
    ctx.fill();
    ctx.stroke();

    ctx.beginPath();
    ctx.moveTo(16, 40);
    ctx.lineTo(80, 40);
    ctx.stroke();

    ctx.fillStyle = "#f4b400";
    ctx.beginPath();
    ctx.arc(48, 54, 5.5, 0, Math.PI * 2);
    ctx.fill();
    ctx.stroke();
  } else if (key === "stamp") {
    ctx.fillStyle = "#eaf7ee";
    ctx.strokeStyle = "#34a853";
    ctx.setLineDash([7, 5]);
    ctx.beginPath();
    ctx.arc(48, 48, 38, 0, Math.PI * 2);
    ctx.fill();
    ctx.stroke();

    ctx.setLineDash([]);
    ctx.fillStyle = "#166534";
    ctx.font = "bold 11px sans-serif";
    ctx.textAlign = "center";
    ctx.fillText("VERIFIED", 48, 45);
    ctx.font = "bold 9px sans-serif";
    ctx.fillText("CAMPUSSAVER", 48, 59);
  }

  return canvas.toDataURL("image/png");
}

function setupAssetFallbacks() {
  document.querySelectorAll("img[data-fallback]").forEach(img => {
    const key = img.getAttribute("data-fallback");
    img.addEventListener("error", () => {
      const fallbackUrl = makePlaceholderImage(key);
      if (fallbackUrl) {
        img.src = fallbackUrl;
      }
    }, { once: true });
  });
}

function toCents(amountStr) {
  const num = Number(amountStr);
  if (!Number.isFinite(num) || num <= 0) return -1;
  return Math.round(num * 100);
}

function toCentsAllowZero(amountStr) {
  const num = Number(amountStr);
  if (!Number.isFinite(num) || num < 0) return -1;
  return Math.round(num * 100);
}

function convertCents(cents, toCode) {
  const rate = state.rates[toCode] || 10000;
  return Math.round((cents * rate) / 10000);
}

function formatMoney(cents, currencyCode = "MYR") {
  const converted = convertCents(cents, currencyCode);
  const sign = converted < 0 ? "-" : "";
  const abs = Math.abs(converted);
  const whole = Math.floor(abs / 100);
  const minor = String(abs % 100).padStart(2, "0");
  return `${sign}${currencyCode} ${whole.toLocaleString()}.${minor}`;
}

function formatRunway(days) {
  return days >= 999 ? "plenty" : `${days} days`;
}

function roundUpToRinggit(cents) {
  const rem = cents % 100;
  return rem === 0 ? 0 : 100 - rem;
}

function projectedMonthEndCents(spentCents, daysPassed) {
  if (spentCents <= 0) return 0;
  if (daysPassed <= 0 || daysPassed >= 30) return spentCents;
  return Math.floor((spentCents * 30) / daysPassed);
}

function todayIsoDate() {
  return new Date().toISOString().slice(0, 10);
}

function escapeHtml(str) {
  return String(str)
    .replace(/&/g, "&")
    .replace(/</g, "<")
    .replace(/>/g, ">")
    .replace(/"/g, "&quot;")
    .replace(/'/g, "'");
}

// ==================== API REGISTRATION & SYNC HELPERS ====================

async function registerUserOnServer(forceNew = false) {
  if (state.userId && !forceNew) return state.userId;

  const name = encodeURIComponent((state.studentName || "Student").trim() || "Student");
  const living = encodeURIComponent(state.livingType === "commuter" ? "commuter" : "hostel");
  const scholarship = Boolean(state.hasScholarship);
  const budget = state.budgetCents > 0 ? state.budgetCents : 100000;

  const url = `/api/register?name=${name}&living=${living}&scholarship=${scholarship}&budget=${budget}`;
  const res = await fetch(url);
  const data = await res.json();
  if (!res.ok) {
    throw new Error(data.error || `Registration failed (HTTP ${res.status})`);
  }
  if (data.userId) {
    state.userId = data.userId;
    saveState();
  }
  return state.userId;
}

// ==================== SEAMLESS PJAX NAVIGATION ====================

function ensurePjaxContainer() {
  let container = document.getElementById("pjax-container");
  if (container) return container;

  container = document.createElement("div");
  container.id = "pjax-container";

  const nodesToMove = [];
  Array.from(document.body.children).forEach(child => {
    if (!child.classList.contains("nav-shell") && child.tagName !== "SCRIPT") {
      nodesToMove.push(child);
    }
  });
  nodesToMove.forEach(node => container.appendChild(node));
  document.body.insertBefore(container, document.body.querySelector("script"));
  return container;
}

function moveNavIndicator(instant = false) {
  const navBar = document.querySelector(".nav-links");
  const activeLink = navBar ? navBar.querySelector(".nav-link.active") : null;
  if (!navBar || !activeLink) return;

  let glider = navBar.querySelector(".nav-indicator");
  if (!glider) {
    glider = document.createElement("span");
    glider.className = "nav-indicator";
    navBar.appendChild(glider);
    navBar.classList.add("has-glider");
  }

  if (instant) {
    glider.style.transition = "none";
  }
  glider.style.transform = `translateX(${activeLink.offsetLeft}px)`;
  glider.style.width = `${activeLink.offsetWidth}px`;
  if (instant) {
    void glider.offsetWidth;
    glider.style.transition = "";
  }
}

function syncActiveNavLink(targetPath) {
  const file = targetPath.split("/").pop() || "index.html";
  document.querySelectorAll(".nav-links .nav-link").forEach(link => {
    const linkFile = (link.getAttribute("href") || "").split("/").pop() || "index.html";
    if (linkFile === file) {
      link.classList.add("active");
    } else {
      link.classList.remove("active");
    }
  });
  moveNavIndicator(false);
}

function setupSeamlessNavigation() {
  ensurePjaxContainer();
  moveNavIndicator(true);

  window.addEventListener("resize", () => moveNavIndicator(true));

  document.addEventListener("click", (e) => {
    const link = e.target.closest("a[href]");
    if (!link) return;

    const href = link.getAttribute("href");
    if (
      !href ||
      link.hasAttribute("download") ||
      href.startsWith("#") ||
      href.startsWith("http") ||
      href.startsWith("blob:") ||
      href.startsWith("data:") ||
      link.target === "_blank"
    ) {
      return;
    }

    e.preventDefault();
    const targetUrl = new URL(href, window.location.href);
    if (targetUrl.pathname === window.location.pathname) {
      window.scrollTo({ top: 0, behavior: "smooth" });
      return;
    }

    navigateTo(targetUrl.pathname, true);
  });

  window.addEventListener("popstate", () => {
    navigateTo(window.location.pathname, false);
  });
}

async function navigateTo(pathname, pushHistory = true) {
  if (isNavigating) return;
  isNavigating = true;

  const container = ensurePjaxContainer();
  syncActiveNavLink(pathname);
  container.classList.add("is-exiting");

  try {
    const [res] = await Promise.all([
      fetch(pathname),
      new Promise(resolve => setTimeout(resolve, 150))
    ]);
    if (!res.ok) {
      window.location.href = pathname;
      return;
    }

    const html = await res.text();
    const doc = new DOMParser().parseFromString(html, "text/html");

    if (doc.title) document.title = doc.title;

    const currentStatus = document.getElementById("serverStatus");
    const currentNavRight = document.querySelector(".nav-right");
    const incomingNavRight = doc.querySelector(".nav-right");
    if (currentNavRight && incomingNavRight && currentStatus) {
      Array.from(currentNavRight.children).forEach(el => {
        if (el.id !== "serverStatus") el.remove();
      });
      Array.from(incomingNavRight.children).forEach(el => {
        if (el.id !== "serverStatus") {
          currentNavRight.insertBefore(el.cloneNode(true), currentStatus);
        }
      });
    }

    const fragment = document.createDocumentFragment();
    Array.from(doc.body.children).forEach(child => {
      if (!child.classList.contains("nav-shell") && child.tagName !== "SCRIPT") {
        fragment.appendChild(document.importNode(child, true));
      }
    });

    container.classList.remove("is-exiting");
    container.classList.add("is-entering");
    container.innerHTML = "";
    container.appendChild(fragment);
    window.scrollTo(0, 0);

    if (pushHistory) {
      history.pushState({}, "", pathname);
    }

    void container.offsetWidth;
    container.classList.remove("is-entering");

    await initCurrentPage();
  } catch (err) {
    window.location.href = pathname;
  } finally {
    isNavigating = false;
  }
}

async function checkServerStatus() {
  const pill = document.getElementById("serverStatus");
  if (!pill) return;
  try {
    const res = await fetch("/api/ping");
    if (res.ok) {
      pill.textContent = "\u25cf Server Online";
      pill.className = "status-chip status-online";
      return;
    }
  } catch (err) {
    // Offline fallback
  }
  pill.textContent = "Offline Preview";
  pill.className = "status-chip status-offline";
}

async function loadSavedRatesFromServer() {
  try {
    const res = await fetch("/api/rates/refresh?refresh=false");
    if (!res.ok) return null;
    const data = await res.json();
    if (Array.isArray(data.rates)) {
      const nextRates = { MYR: 10000 };
      data.rates.forEach(item => {
        if (item.code && typeof item.rate === "number") {
          nextRates[item.code.toUpperCase()] = Math.round(item.rate * 10000);
        }
      });
      state.rates = nextRates;
      saveState();
    }
    return data;
  } catch (err) {
    return null;
  }
}

// ==================== STUDENT PAGE ====================

async function setupStudentPage() {
  const budgetForm = document.getElementById("budgetForm");
  if (!budgetForm) return;

  await loadSavedRatesFromServer();

  const nameInput = document.getElementById("studentNameInput");
  const livingSelect = document.getElementById("livingTypeSelect");
  const budgetInput = document.getElementById("budgetAmountInput");
  const scholarCheck = document.getElementById("scholarshipCheck");

  nameInput.value = state.studentName;
  livingSelect.value = state.livingType;
  budgetInput.value = (state.budgetCents / 100).toFixed(2);
  scholarCheck.checked = state.hasScholarship;

  if (state.lastSplit) {
    renderBudgetCategories(state.lastSplit, state.budgetCents);
  }

  const loadingEl = document.getElementById("budgetLoading");
  const errorEl = document.getElementById("budgetError");
  const resultWrap = document.getElementById("budgetResultWrap");

  budgetForm.addEventListener("submit", async (e) => {
    e.preventDefault();
    const name = nameInput.value.trim() || "Student";
    const living = livingSelect.value;
    const scholarship = scholarCheck.checked;
    const budgetCents = toCents(budgetInput.value);

    if (budgetCents <= 0) {
      errorEl.textContent = "Please enter a valid positive budget amount.";
      errorEl.classList.remove("hidden");
      return;
    }

    const profileChanged =
      !state.userId ||
      state.studentName !== name ||
      state.livingType !== living ||
      state.hasScholarship !== scholarship ||
      state.budgetCents !== budgetCents;

    state.studentName = name;
    state.livingType = living;
    state.hasScholarship = scholarship;
    state.budgetCents = budgetCents;
    saveState();
    updateSummaryCards();

    errorEl.classList.add("hidden");
    resultWrap.classList.add("hidden");
    loadingEl.classList.remove("hidden");

    try {
      const uid = await registerUserOnServer(profileChanged);
      const url = uid
        ? `/api/budget?userId=${encodeURIComponent(uid)}&budget=${budgetCents}`
        : `/api/budget?living=${encodeURIComponent(living)}&budget=${budgetCents}&name=${encodeURIComponent(name)}&scholarship=${scholarship}`;

      let response = await fetch(url);
      if (response.status === 404 && uid) {
        const freshUid = await registerUserOnServer(true);
        response = await fetch(`/api/budget?userId=${encodeURIComponent(freshUid)}&budget=${budgetCents}`);
      }

      const data = await response.json();
      if (!response.ok) {
        throw new Error(data.error || `HTTP ${response.status}`);
      }
      if (!data.categories || !Array.isArray(data.categories)) {
        throw new Error("Unexpected response format");
      }
      state.lastSplit = data.categories;
      saveState();
      renderBudgetCategories(data.categories, budgetCents);
    } catch (err) {
      const tpl = (state.templates && state.templates[living]) || defaultState.templates[living];
      const fallback = Object.entries(tpl).map(([catName, percent]) => ({
        name: catName,
        percent: percent
      }));
      state.lastSplit = fallback;
      saveState();
      renderBudgetCategories(fallback, budgetCents);
      errorEl.textContent = err.message || "Showing saved template split.";
      errorEl.classList.remove("hidden");
    } finally {
      loadingEl.classList.add("hidden");
    }
  });

  setupExpenseForm();
  setupCurrencySwitcher();
  renderTransactions();
  updateSummaryCards();
  updateGoalBar();
}

function renderBudgetCategories(categories, budgetCents) {
  const tbody = document.getElementById("budgetTableBody");
  const chart = document.getElementById("cylinderChart");
  const legend = document.getElementById("budgetBars");
  const resultWrap = document.getElementById("budgetResultWrap");
  if (!tbody) return;

  tbody.innerHTML = "";
  chart.innerHTML = "";
  legend.innerHTML = "";

  const maxPct = Math.max(...categories.map(c => c.percent), 40);

  categories.forEach((cat, idx) => {
    const color = PALETTE[idx % PALETTE.length];
    const catCents = Math.floor((budgetCents * cat.percent) / 100);

    const col = document.createElement("div");
    col.className = "cyl-col";
    const h = Math.max(18, Math.round((cat.percent / maxPct) * 84));
    col.innerHTML = `
      <span class="cyl-pct">${cat.percent}%</span>
      <div class="cyl-body" style="height: ${h}px; background-color: ${color};" title="${escapeHtml(cat.name)}: ${cat.percent}%"></div>
    `;
    chart.appendChild(col);

    const pill = document.createElement("span");
    pill.className = "legend-pill";
    pill.innerHTML = `<i class="legend-dot" style="background:${color}"></i>${escapeHtml(cat.name)}`;
    legend.appendChild(pill);

    const tr = document.createElement("tr");
    tr.innerHTML = `
      <td><strong>${escapeHtml(cat.name)}</strong></td>
      <td>${cat.percent}%</td>
      <td class="right">${formatMoney(catCents, state.displayCurrency)}</td>
    `;
    tbody.appendChild(tr);
  });

  resultWrap.classList.remove("hidden");
}

function setupExpenseForm() {
  const form = document.getElementById("expenseForm");
  const roundUpBanner = document.getElementById("roundUpBanner");
  const roundUpText = document.getElementById("roundUpText");
  const applyRoundUpBtn = document.getElementById("applyRoundUpBtn");
  const searchInput = document.getElementById("txSearchInput");

  form.addEventListener("submit", async (e) => {
    e.preventDefault();
    const desc = document.getElementById("txDescInput").value.trim();
    const category = document.getElementById("txCategorySelect").value;
    const cents = toCents(document.getElementById("txAmountInput").value);
    const isAcademic = document.getElementById("txAcademicCheck").checked;

    if (!desc || cents <= 0) return;

    const date = todayIsoDate();
    let serverId = null;

    // Sync expense to backend WebServer API and capture returned ID (e.g. "T0001")
    try {
      const uid = await registerUserOnServer(false);
      if (uid) {
        const buildExpenseUrl = (userId) =>
          `/api/expense?userId=${encodeURIComponent(userId)}&amount=${cents}&desc=${encodeURIComponent(desc)}&category=${encodeURIComponent(category)}&academic=${isAcademic}&date=${encodeURIComponent(date)}`;

        let res = await fetch(buildExpenseUrl(uid));
        if (res.status === 404) {
          const freshUid = await registerUserOnServer(true);
          res = await fetch(buildExpenseUrl(freshUid));
        }
        if (res.ok) {
          const data = await res.json();
          if (data.id) {
            serverId = data.id;
          }
        }
      }
    } catch (err) {
      // Offline fallback: keep local transaction saved
    }

    const id = serverId || ("T" + (state.transactions.length + 1));
    state.transactions.push({ id, serverId, desc, category, cents, isAcademic, date });
    saveState();

    const roundUp = roundUpToRinggit(cents);
    if (roundUp > 0) {
      pendingRoundUpCents = roundUp;
      roundUpText.textContent = `Sweep +${formatMoney(roundUp, "MYR")} spare change into your savings jar?`;
      roundUpBanner.classList.remove("hidden");
    } else {
      roundUpBanner.classList.add("hidden");
    }

    form.reset();
    renderTransactions(searchInput ? searchInput.value : "");
    updateSummaryCards();
  });

  applyRoundUpBtn.addEventListener("click", () => {
    if (pendingRoundUpCents > 0) {
      state.goalSavedCents += pendingRoundUpCents;
      pendingRoundUpCents = 0;
      saveState();
      roundUpBanner.classList.add("hidden");
      updateGoalBar();
    }
  });

  if (searchInput) {
    searchInput.addEventListener("input", () => {
      renderTransactions(searchInput.value);
    });
  }
}

function renderTransactions(query = "") {
  const tbody = document.getElementById("txTableBody");
  if (!tbody) return;

  const q = query.trim().toLowerCase();
  const filtered = q
    ? state.transactions.filter(tx =>
        tx.id.toLowerCase().includes(q) ||
        tx.desc.toLowerCase().includes(q) ||
        tx.category.toLowerCase().includes(q)
      )
    : state.transactions;

  if (filtered.length === 0) {
    tbody.innerHTML = `
      <tr>
        <td colspan="5">
          <div class="empty-state-box">
            <img src="assets/empty-ledger.png" alt="Empty Ledger" class="empty-art" data-fallback="empty" />
            <div>${q ? "No matching transactions found." : "No expenses logged yet - add your first one above!"}</div>
          </div>
        </td>
      </tr>`;
    setupAssetFallbacks();
    return;
  }

  tbody.innerHTML = "";
  filtered.forEach(tx => {
    const tr = document.createElement("tr");
    tr.innerHTML = `
      <td><strong>${escapeHtml(tx.id)}</strong></td>
      <td>${escapeHtml(tx.desc)} ${tx.isAcademic ? "(Academic)" : ""}</td>
      <td>${escapeHtml(tx.category)}</td>
      <td class="right">${formatMoney(tx.cents, state.displayCurrency)}</td>
      <td class="right"><button type="button" class="btn-del" data-id="${escapeHtml(tx.id)}">\u2715</button></td>
    `;
    tbody.appendChild(tr);
  });

  tbody.querySelectorAll("button[data-id]").forEach(btn => {
    btn.addEventListener("click", async () => {
      const id = btn.getAttribute("data-id");
      const targetTx = state.transactions.find(t => t.id === id);
      if (!targetTx) return;

      btn.disabled = true;
      const serverTxId = targetTx.serverId || (/^T\d{4,}$/i.test(targetTx.id) ? targetTx.id : null);

      if (state.userId && serverTxId) {
        try {
          const delUrl = `/api/expense/delete?userId=${encodeURIComponent(state.userId)}&id=${encodeURIComponent(serverTxId)}`;
          const res = await fetch(delUrl);
          if (res.ok) {
            const data = await res.json();
            const cur = state.displayCurrency;
            if (typeof data.totalSpentCents === "number") {
              document.getElementById("statSpent").textContent = formatMoney(data.totalSpentCents, cur);
              document.getElementById("statRemaining").textContent = formatMoney(state.budgetCents - data.totalSpentCents, cur);
            }
            if (typeof data.runwayDays === "number") {
              document.getElementById("statRunway").textContent = formatRunway(data.runwayDays);
            }
          }
        } catch (err) {
          // Offline or pre-existing local expense: still remove locally
        }
      }

      state.transactions = state.transactions.filter(t => t.id !== id);
      saveState();
      const searchEl = document.getElementById("txSearchInput");
      renderTransactions(searchEl ? searchEl.value : "");
      await updateSummaryCards();
    });
  });
}

async function updateSummaryCards() {
  const budgetEl = document.getElementById("statBudget");
  if (!budgetEl) return;

  const totalSpent = state.transactions.reduce((sum, tx) => sum + tx.cents, 0);
  const remaining = state.budgetCents - totalSpent;
  const daysPassed = new Date().getDate() || 1;
  const cur = state.displayCurrency;

  let runwayDays = 999;
  if (remaining <= 0) {
    runwayDays = 0;
  } else if (totalSpent > 0) {
    runwayDays = Math.min(999, Math.floor((remaining * daysPassed) / totalSpent));
  }

  budgetEl.textContent = formatMoney(state.budgetCents, cur);
  document.getElementById("statSpent").textContent = formatMoney(totalSpent, cur);
  document.getElementById("statRemaining").textContent = formatMoney(remaining, cur);
  document.getElementById("statRunway").textContent = formatRunway(runwayDays);
  document.getElementById("predDayNum").textContent = String(daysPassed);

  await fetchTipsAndSurvival(totalSpent, daysPassed, runwayDays);
}

async function fetchTipsAndSurvival(totalSpent, daysPassed, fallbackRunway) {
  const cur = state.displayCurrency;
  const name = encodeURIComponent(state.studentName || "John");
  const living = encodeURIComponent(state.livingType || "hostel");
  const tipsErr = document.getElementById("tipsError");
  const tipEl = document.getElementById("aiTipText");

  if (totalSpent <= 0 && !state.userId) {
    if (tipEl) tipEl.textContent = "Log your first expense to unlock personalized AI spending tips and month-end pacing.";
    if (tipsErr) tipsErr.classList.add("hidden");
    const projEl = document.getElementById("statProjected");
    const paceEl = document.getElementById("statPaceStatus");
    const alertBox = document.getElementById("overspendAlert");
    if (projEl) projEl.textContent = formatMoney(0, cur);
    if (paceEl) paceEl.textContent = "On Track";
    if (alertBox) alertBox.classList.add("hidden");

    const runwayBadge = document.getElementById("runwayBadge");
    const runwayBox = document.getElementById("runwayBox");
    const runwayMsg = document.getElementById("runwayMessage");
    const survivalPanel = document.getElementById("survivalPanel");
    if (runwayBadge) {
      runwayBadge.textContent = "Pace Healthy";
      runwayBadge.className = "mini-pill pill-green";
    }
    if (runwayBox) runwayBox.className = "status-banner";
    if (runwayMsg) runwayMsg.textContent = "Runway is plenty (no spending recorded yet).";
    if (survivalPanel) survivalPanel.classList.add("hidden");
    const runwayImg = document.getElementById("runwayMascotImg");
    if (runwayImg) {
      runwayImg.src = "assets/mascot-budget.png";
    }
    return;
  }

  const fallbackTipsUrl = `/api/tips?name=${name}&living=${living}&budget=${state.budgetCents}&spent=${totalSpent}&day=${daysPassed}&currency=${encodeURIComponent(cur)}`;
  const tipsUrl = state.userId
    ? `/api/tips?userId=${encodeURIComponent(state.userId)}`
    : fallbackTipsUrl;

  let runwayDays = fallbackRunway;
  let lowRunway = runwayDays < 14;
  let projectedCents = projectedMonthEndCents(totalSpent, daysPassed);
  let overspending = state.budgetCents > 0 && projectedCents > state.budgetCents;

  try {
    let res = await fetch(tipsUrl);
    if (res.status === 404 && state.userId) {s
      state.userId = null;
      saveState();
      res = await fetch(fallbackTipsUrl);
    }
    const data = await res.json();
    if (!res.ok) throw new Error(data.error || "Unable to fetch spending tip.");

    runwayDays = typeof data.runwayDays === "number" ? data.runwayDays : fallbackRunway;
    lowRunway = Boolean(data.lowRunway);
    projectedCents = typeof data.projectedCents === "number" ? data.projectedCents : projectedCents;
    overspending = Boolean(data.overspending);

    const runwayEl = document.getElementById("statRunway");
    if (runwayEl) runwayEl.textContent = formatRunway(runwayDays);
    if (tipEl) tipEl.textContent = data.tip || "Keep logging daily expenses for personalized tips.";
    if (tipsErr) tipsErr.classList.add("hidden");
  } catch (err) {
    if (tipEl) tipEl.textContent = "Track small daily purchases - they add up fastest over 30 days.";
    if (tipsErr) {
      tipsErr.textContent = err.message;
      tipsErr.classList.remove("hidden");
    }
  }

  const projEl = document.getElementById("statProjected");
  const paceEl = document.getElementById("statPaceStatus");
  const alertBox = document.getElementById("overspendAlert");
  if (!projEl) return;

  projEl.textContent = formatMoney(projectedCents, cur);
  paceEl.textContent = overspending ? "Over Budget" : "On Track";
  if (overspending) {
    alertBox.classList.remove("hidden");
  } else {
    alertBox.classList.add("hidden");
  }

  const runwayBadge = document.getElementById("runwayBadge");
  const runwayBox = document.getElementById("runwayBox");
  const runwayMsg = document.getElementById("runwayMessage");
  const runwayImg = document.getElementById("runwayMascotImg");
  const survivalPanel = document.getElementById("survivalPanel");

  if (lowRunway) {
    runwayBadge.textContent = "Low Runway";
    runwayBadge.className = "mini-pill pill-coral";
    runwayBox.className = "status-banner banner-warn";
    runwayMsg.innerHTML = `<strong>Heads up (${formatRunway(runwayDays)} left):</strong> See your emergency survival plan below.`;
    if (runwayImg) {
      runwayImg.src = "assets/mascot-runway-low.png";
      runwayImg.setAttribute("data-fallback", "buddy-coral");
      setupAssetFallbacks();
    }

    try {
      const survUrl = state.userId
        ? `/api/survival?userId=${encodeURIComponent(state.userId)}`
        : `/api/survival?name=${name}&living=${living}&budget=${state.budgetCents}&spent=${totalSpent}&day=${daysPassed}`;
      const sRes = await fetch(survUrl);
      const sData = await sRes.json();
      if (sRes.ok && sData.lowRunway && sData.plan) {
        document.getElementById("survivalDaysText").textContent = String(sData.runwayDays);
                document.getElementById("survivalPlanText").textContent = sData.plan.replace(/\*\*/g, "");
        survivalPanel.classList.remove("hidden");
      } else {
        survivalPanel.classList.add("hidden");
      }
    } catch (e) {
      document.getElementById("survivalDaysText").textContent = String(runwayDays);
      document.getElementById("survivalPlanText").textContent = "Pause non-essential purchases and prioritize campus meals until your next allowance.";
      survivalPanel.classList.remove("hidden");
    }
  } else {
    runwayBadge.textContent = "Pace Healthy";
    runwayBadge.className = "mini-pill pill-green";
    runwayBox.className = "status-banner";
    runwayMsg.textContent = runwayDays >= 999
      ? "Runway is plenty (no spending recorded yet)."
      : `Your runway is ${formatRunway(runwayDays)}. Spending velocity is safe!`;
    if (runwayImg) {
      runwayImg.src = "assets/mascot-budget.png";
      runwayImg.setAttribute("data-fallback", "buddy-blue");
      setupAssetFallbacks();
    }
    if (survivalPanel) survivalPanel.classList.add("hidden");
  }
}

function updateGoalBar() {
  const goalText = document.getElementById("goalSavedText");
  if (!goalText) return;
  const cur = state.displayCurrency;
  goalText.textContent = `${formatMoney(state.goalSavedCents, cur)} / ${formatMoney(state.goalTargetCents, cur)}`;
  const pct = Math.min(100, Math.floor((state.goalSavedCents * 100) / state.goalTargetCents));
  document.getElementById("goalProgressBar").style.width = `${pct}%`;
}

function populateCurrencyOptions(selectEl) {
  if (!selectEl) return;
  const current = selectEl.value;
  selectEl.innerHTML = "";
  Object.keys(state.rates).forEach(code => {
    const opt = document.createElement("option");
    opt.value = code;
    opt.textContent = code;
    selectEl.appendChild(opt);
  });
  if (state.rates[current]) {
    selectEl.value = current;
  }
}

function setupCurrencySwitcher() {
  const select = document.getElementById("currencySelect");
  if (!select) return;

  populateCurrencyOptions(select);
  select.value = state.rates[state.displayCurrency] ? state.displayCurrency : "MYR";

  select.addEventListener("change", () => {
    state.displayCurrency = select.value;
    saveState();
    updateSummaryCards();
    const searchEl = document.getElementById("txSearchInput");
    renderTransactions(searchEl ? searchEl.value : "");
    updateGoalBar();
    if (state.lastSplit) renderBudgetCategories(state.lastSplit, state.budgetCents);
  });
}

// ==================== ADMIN PAGE ====================

async function setupAdminPage() {
  const tbody = document.getElementById("adminRatesBody");
  if (!tbody) return;

  if (!state.users) state.users = defaultState.users.slice();
  if (!state.templates) state.templates = JSON.parse(JSON.stringify(defaultState.templates));

  await loadSavedRatesFromServer();
  renderAdminView();

  const userForm = document.getElementById("userForm");
  userForm.addEventListener("submit", (e) => {
    e.preventDefault();
    const name = document.getElementById("newUserNameInput").value.trim();
    const role = document.getElementById("newUserRoleSelect").value;
    if (!name) return;
    const id = "U" + (state.users.length + 1);
    state.users.push({ id, name, role });
    saveState();
    userForm.reset();
    renderAdminView();
  });

  const livingSel = document.getElementById("tplLivingSelect");
  const tplMsg = document.getElementById("tplMsg");
  function loadTemplateFields() {
    const tpl = state.templates[livingSel.value] || defaultState.templates.hostel;
    document.getElementById("tplFood").value = tpl.Food;
    document.getElementById("tplTransport").value = tpl.Transport;
    document.getElementById("tplAcademic").value = tpl.Academic;
    document.getElementById("tplSavings").value = tpl.Savings;
    document.getElementById("tplOther").value = tpl.Other;
  }
  loadTemplateFields();
  livingSel.addEventListener("change", loadTemplateFields);

  document.getElementById("templateForm").addEventListener("submit", (e) => {
    e.preventDefault();
    const food = Number(document.getElementById("tplFood").value);
    const transport = Number(document.getElementById("tplTransport").value);
    const academic = Number(document.getElementById("tplAcademic").value);
    const savings = Number(document.getElementById("tplSavings").value);
    const other = Number(document.getElementById("tplOther").value);
    const total = food + transport + academic + savings + other;

    if (total !== 100 || [food, transport, academic, savings, other].some(n => !Number.isInteger(n) || n < 0)) {
      tplMsg.textContent = `Percentages currently sum to ${total}%. They must equal 100%.`;
      tplMsg.classList.remove("hidden");
      return;
    }

    state.templates[livingSel.value] = {
      Food: food,
      Transport: transport,
      Academic: academic,
      Savings: savings,
      Other: other
    };
    saveState();
    tplMsg.textContent = `Saved ${livingSel.value.toUpperCase()} split template (100%).`;
    tplMsg.classList.remove("hidden");
  });

  const refreshBtn = document.getElementById("refreshRatesBtn");
  const ratesLoading = document.getElementById("ratesLoading");
  const ratesStatusMsg = document.getElementById("ratesStatusMsg");

  refreshBtn.addEventListener("click", async () => {
    ratesStatusMsg.classList.add("hidden");
    ratesLoading.classList.remove("hidden");
    refreshBtn.disabled = true;

    try {
      const res = await fetch("/api/rates/refresh?refresh=true");
      const data = await res.json();
      if (!res.ok) throw new Error(data.error || "Rate refresh failed.");

      if (Array.isArray(data.rates)) {
        const nextRates = { MYR: 10000 };
        data.rates.forEach(item => {
          if (item.code && typeof item.rate === "number") {
            nextRates[item.code.toUpperCase()] = Math.round(item.rate * 10000);
          }
        });
        state.rates = nextRates;
        saveState();
      }
      ratesStatusMsg.textContent = data.message || (data.refreshed ? "Live rates updated." : "Using saved rates.");
      ratesStatusMsg.classList.remove("hidden");
      renderAdminView();
    } catch (err) {
      ratesStatusMsg.textContent = err.message || "Could not reach server; using saved rates.";
      ratesStatusMsg.classList.remove("hidden");
    } finally {
      ratesLoading.classList.add("hidden");
      refreshBtn.disabled = false;
    }
  });

  const convertForm = document.getElementById("convertForm");
  convertForm.addEventListener("submit", async (e) => {
    e.preventDefault();
    const amountCents = toCents(document.getElementById("convAmountInput").value);
    const from = document.getElementById("convFromSelect").value;
    const to = document.getElementById("convToSelect").value;
    const resultEl = document.getElementById("convertResultText");

    if (amountCents <= 0) {
      resultEl.textContent = "Enter a valid positive amount.";
      return;
    }

    try {
      const url = `/api/rates/refresh?refresh=false&amount=${amountCents}&from=${encodeURIComponent(from)}&to=${encodeURIComponent(to)}`;
      const res = await fetch(url);
      const data = await res.json();
      if (!res.ok) throw new Error(data.error || "Conversion failed.");

      if (data.converted) {
        const c = data.converted;
        resultEl.textContent = `${formatMoney(c.amountCents, c.from)} = ${formatMoney(c.resultCents, c.to)}`;
      }
    } catch (err) {
      resultEl.textContent = err.message;
    }
  });
}

function renderAdminView() {
  const usersBody = document.getElementById("adminUsersBody");
  if (usersBody) {
    usersBody.innerHTML = "";
    state.users.forEach((u, idx) => {
      const tr = document.createElement("tr");
      tr.innerHTML = `
        <td><strong>${escapeHtml(u.id)}</strong></td>
        <td>${escapeHtml(u.name)}</td>
        <td>${escapeHtml(u.role)}</td>
        <td class="right">${state.users.length > 1 ? `<button type="button" class="btn-del" data-uidx="${idx}">\u2715</button>` : ""}</td>
      `;
      usersBody.appendChild(tr);
    });
    usersBody.querySelectorAll("button[data-uidx]").forEach(btn => {
      btn.addEventListener("click", () => {
        state.users.splice(Number(btn.getAttribute("data-uidx")), 1);
        saveState();
        renderAdminView();
      });
    });
  }

  const tbody = document.getElementById("adminRatesBody");
  tbody.innerHTML = "";
  Object.entries(state.rates).forEach(([code, scaled]) => {
    const tr = document.createElement("tr");
    tr.innerHTML = `<td><strong>${code}</strong></td><td class="right">${(scaled / 10000).toFixed(4)}</td>`;
    tbody.appendChild(tr);
  });

  populateCurrencyOptions(document.getElementById("convFromSelect"));
  const toSel = document.getElementById("convToSelect");
  populateCurrencyOptions(toSel);
  if (toSel && toSel.value === "MYR" && state.rates.USD) toSel.value = "USD";

  const totalSpent = state.transactions.reduce((sum, tx) => sum + tx.cents, 0);
  document.getElementById("adminTotalUsers").textContent = String(state.users.length);
  document.getElementById("adminTotalTx").textContent = String(state.transactions.length);
  document.getElementById("adminTotalSpend").textContent = formatMoney(totalSpent, "MYR");
}

// ==================== SPONSOR PAGE ====================

async function setupSponsorPage() {
  const box = document.getElementById("sponsorReportBox");
  if (!box) return;

  const acadInput = document.getElementById("spAcademicInput");
  const persInput = document.getElementById("spPersonalInput");
  const form = document.getElementById("sponsorForm");
  const downloadBtn = document.getElementById("downloadReportBtn");

  const total = state.transactions.reduce((sum, tx) => sum + tx.cents, 0);
  const academic = state.transactions.filter(tx => tx.isAcademic).reduce((sum, tx) => sum + tx.cents, 0);
  const personal = total - academic;

  acadInput.value = (academic / 100).toFixed(2);
  persInput.value = (personal / 100).toFixed(2);

  await loadSponsorReport(academic, personal, true);

  form.addEventListener("submit", async (e) => {
    e.preventDefault();
    const ac = toCentsAllowZero(acadInput.value);
    const pe = toCentsAllowZero(persInput.value);
    const errEl = document.getElementById("sponsorError");
    if (ac < 0 || pe < 0) {
      errEl.textContent = "Please enter valid non-negative amounts.";
      errEl.classList.remove("hidden");
      return;
    }
    errEl.classList.add("hidden");
    await loadSponsorReport(ac, pe, false);
  });

  downloadBtn.addEventListener("click", () => {
    if (!latestSponsorReportText) return;
    const blob = new Blob([latestSponsorReportText], { type: "text/plain;charset=utf-8" });
    const url = URL.createObjectURL(blob);
    const a = document.createElement("a");
    a.href = url;
    a.download = `CampusSaver-Sponsor-Report-${new Date().toISOString().slice(0, 10)}.txt`;
    document.body.appendChild(a);
    a.click();
    document.body.removeChild(a);
    URL.revokeObjectURL(url);
  });
}

async function loadSponsorReport(academicCents, personalCents, useSavedUser = false) {
  const box = document.getElementById("sponsorReportBox");
  const errEl = document.getElementById("sponsorError");
  const name = encodeURIComponent(state.studentName || "John");
  const fallbackUrl = `/api/sponsor-report?name=${name}&budget=${state.budgetCents}&academic=${academicCents}&personal=${personalCents}`;
  const url = (useSavedUser && state.userId)
    ? `/api/sponsor-report?userId=${encodeURIComponent(state.userId)}`
    : fallbackUrl;

  try {
    let res = await fetch(url);
    if (res.status === 404 && useSavedUser && state.userId) {
      state.userId = null;
      saveState();
      res = await fetch(fallbackUrl);
    }
    const data = await res.json();
    if (!res.ok) throw new Error(data.error || `HTTP ${res.status}`);

    if (useSavedUser && typeof data.academicCents === "number" && typeof data.personalCents === "number") {
      const acadInput = document.getElementById("spAcademicInput");
      const persInput = document.getElementById("spPersonalInput");
      if (acadInput) acadInput.value = (data.academicCents / 100).toFixed(2);
      if (persInput) persInput.value = (data.personalCents / 100).toFixed(2);
    }

    const rawReport = data.report || "";
    latestSponsorReportText = rawReport.replace(/(Summary:\r?\n[^\r\n]+)\r?\n\1/, "$1");
    box.textContent = latestSponsorReportText;
    errEl.classList.add("hidden");
  } catch (err) {
    errEl.textContent = err.message || "Could not load report from server.";
    errEl.classList.remove("hidden");
  }
}

async function initCurrentPage() {
  setupAssetFallbacks();
  await setupStudentPage();
  await setupAdminPage();
  await setupSponsorPage();
}

setupSeamlessNavigation();
checkServerStatus();
initCurrentPage();