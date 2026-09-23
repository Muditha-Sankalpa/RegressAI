const state = {
  datasets: [],
  selectedId: null,
  selectedDetail: null,
};

const el = (id) => document.getElementById(id);

async function api(path, options) {
  const res = await fetch(path, options);
  if (!res.ok) {
    let message = res.statusText;
    try {
      const body = await res.json();
      message = body.error || JSON.stringify(body);
    } catch (_) {
      /* ignore parse failure, fall back to statusText */
    }
    throw new Error(message);
  }
  if (res.status === 204) return null;
  return res.json();
}

function fmt(n, digits = 3) {
  if (n === null || n === undefined || Number.isNaN(n)) return "&mdash;";
  const num = Number(n);
  if (Math.abs(num) > 0 && Math.abs(num) < Math.pow(10, -digits)) {
    return num.toExponential(2);
  }
  return num.toFixed(digits);
}

function sigBadge(p) {
  if (p === null || p === undefined) return "";
  const isSig = p < 0.05;
  return `<span class="sig-badge ${isSig ? "yes" : "no"}">${isSig ? "sig." : "n.s."}</span>`;
}

async function withLoading(button, label, task) {
  const original = button.innerHTML;
  button.disabled = true;
  button.innerHTML = `<span class="spinner"></span>${label}`;
  try {
    await task();
  } finally {
    button.disabled = false;
    button.innerHTML = original;
  }
}

// ---------- Datasets ----------

async function refreshDatasets() {
  state.datasets = await api("/api/datasets");
  renderDatasetList();
}

function renderDatasetList() {
  const container = el("datasetList");
  const empty = el("datasetEmpty");
  container.innerHTML = "";
  empty.hidden = state.datasets.length > 0;

  state.datasets.forEach((d) => {
    const div = document.createElement("div");
    div.className = "dataset-item" + (d.id === state.selectedId ? " active" : "");
    div.innerHTML = `<div class="name">#${d.id} &mdash; ${d.name}</div>
      <div class="meta">${d.rowCount} rows &middot; ${d.numericColumnNames.length} numeric cols</div>`;
    div.onclick = () => selectDataset(d.id);
    container.appendChild(div);
  });
}

async function selectDataset(id) {
  state.selectedId = id;
  state.selectedDetail = await api(`/api/datasets/${id}`);
  renderDatasetList();
  renderDatasetDetail();
  renderVariablePickers();
  el("resultsCard").hidden = true;
}

function renderDatasetDetail() {
  const detail = state.selectedDetail;
  const wrap = el("datasetDetail");
  const table = el("previewTable");
  if (!detail) {
    wrap.hidden = true;
    return;
  }
  wrap.hidden = false;
  const headers = detail.previewHeaders;
  let html = "<thead><tr>" + headers.map((h) => `<th>${h}</th>`).join("") + "</tr></thead><tbody>";
  detail.previewRows.forEach((row) => {
    html += "<tr>" + row.map((v) => `<td>${v}</td>`).join("") + "</tr>";
  });
  html += "</tbody>";
  table.innerHTML = html;
}

function renderVariablePickers() {
  const detail = state.selectedDetail;
  const responseSelect = el("responseSelect");
  const predictorList = el("predictorList");
  responseSelect.innerHTML = "";
  predictorList.innerHTML = "";
  if (!detail) return;

  detail.numericColumnNames.forEach((col) => {
    const opt = document.createElement("option");
    opt.value = col;
    opt.textContent = col;
    responseSelect.appendChild(opt);
  });

  detail.numericColumnNames.forEach((col) => {
    const label = document.createElement("label");
    label.innerHTML = `<input type="checkbox" value="${col}" /> ${col}`;
    predictorList.appendChild(label);
  });
}

function selectedPredictors() {
  return Array.from(document.querySelectorAll("#predictorList input:checked")).map((i) => i.value);
}

// ---------- Model fitting ----------

function anovaRowHtml(row) {
  return `<tr><td>${row.source}</td><td>${fmt(row.sumOfSquares, 2)}</td><td>${row.degreesOfFreedom}</td>
    <td>${row.meanSquare != null ? fmt(row.meanSquare, 2) : "&mdash;"}</td>
    <td>${row.fStatistic != null ? fmt(row.fStatistic, 2) : "&mdash;"}</td>
    <td>${row.pValue != null ? fmt(row.pValue, 4) : "&mdash;"}</td></tr>`;
}

function showResults(title) {
  el("resultsTitle").textContent = title;
  el("resultsCard").hidden = false;
}

function renderRegressionResult(result) {
  showResults("Model results");
  const names = ["(Intercept)", ...result.predictorNames];
  let coefRows = "";
  for (let j = 0; j < result.coefficients.length; j++) {
    const p = result.pValues[j];
    coefRows += `<tr><td>${names[j]}</td><td>${fmt(result.coefficients[j])}</td>
      <td>${fmt(result.standardErrors[j])}</td><td>${fmt(result.tStats[j], 2)}</td>
      <td>${fmt(p, 4)}${sigBadge(p)}</td></tr>`;
  }

  const flagged = result.diagnostics.filter((d) => d.outlier || d.highLeverage || d.influential);
  let flagChips = "";
  flagged.slice(0, 24).forEach((d) => {
    const tags = [
      d.outlier ? "outlier" : null,
      d.highLeverage ? "high leverage" : null,
      d.influential ? "influential" : null,
    ].filter(Boolean).join(" &middot; ");
    flagChips += `<div class="flag-chip"><span class="idx">Row ${d.index}</span>
      <span class="tags">${tags}</span>
      <span class="tags">t=${fmt(d.studentizedResidual, 2)}, D=${fmt(d.cooksDistance, 3)}</span></div>`;
  });

  el("modelResult").innerHTML = `
    <div class="stat-tiles">
      <div class="stat-tile"><div class="label">R&sup2;</div><div class="value">${fmt(result.rSquared * 100, 1)}%</div></div>
      <div class="stat-tile"><div class="label">Adj. R&sup2;</div><div class="value">${fmt(result.adjustedRSquared * 100, 1)}%</div></div>
      <div class="stat-tile"><div class="label">Observations</div><div class="value small">${result.n}</div></div>
      <div class="stat-tile"><div class="label">F-statistic</div><div class="value small">${fmt(result.anova.regression.fStatistic, 2)}</div></div>
    </div>

    <div class="section-label">Coefficients</div>
    <table class="result-table">
      <thead><tr><th>Term</th><th>Coef.</th><th>SE</th><th>t</th><th>p</th></tr></thead>
      <tbody>${coefRows}</tbody>
    </table>

    <div class="section-label">ANOVA</div>
    <table class="result-table">
      <thead><tr><th>Source</th><th>SS</th><th>df</th><th>MS</th><th>F</th><th>p</th></tr></thead>
      <tbody>${anovaRowHtml(result.anova.regression)}${anovaRowHtml(result.anova.residual)}${anovaRowHtml(result.anova.total)}</tbody>
    </table>

    <div class="section-label">Flagged observations ${flagged.length ? `(${flagged.length})` : ""}</div>
    ${flagged.length
      ? `<div class="flag-chips">${flagChips}</div>`
      : `<p class="hint" style="margin-top:0;">No outliers, high-leverage, or influential points flagged.</p>`}
  `;
}

function stepHtml(s) {
  const actionClass = s.action.toLowerCase();
  const modelText = s.variablesInModel.length ? s.variablesInModel.join(", ") : "(intercept only)";
  const verb = s.action === "ENTER" ? "entered" : s.action === "REMOVE" ? "removed" : "stopped on";
  return `
    <div class="step ${actionClass}">
      <div class="badge">${s.stepNumber}</div>
      <div>
        <div class="headline">
          <span class="action-word ${actionClass}">${s.action}</span>
          <span>${s.variableChanged} ${verb}</span>
        </div>
        <div class="model-line">Model: ${modelText}</div>
        <div class="stat-line">
          <span>ESS <b>${fmt(s.ess, 2)}</b></span>
          <span>Resid. df <b>${s.residualDf}</b></span>
          <span>Partial F <b>${fmt(s.partialF, 2)}</b></span>
          <span>p <b>${fmt(s.pValue, 4)}</b></span>
        </div>
      </div>
    </div>`;
}

function renderSelectionSteps(steps, title) {
  showResults(title);
  el("modelResult").innerHTML = `<div class="stepper">${steps.map(stepHtml).join("")}</div>`;
}

async function fitModel() {
  el("modelError").hidden = true;
  const response = el("responseSelect").value;
  const predictors = selectedPredictors();
  if (!state.selectedId || !response || predictors.length === 0) {
    showModelError("Pick a dataset, a response column, and at least one predictor.");
    return;
  }
  await withLoading(el("fitBtn"), "Fitting...", async () => {
    try {
      const result = await api(`/api/datasets/${state.selectedId}/models`, {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ response, predictors }),
      });
      renderRegressionResult(result);
    } catch (e) {
      showModelError(e.message);
    }
  });
}

async function runSelection(kind) {
  el("modelError").hidden = true;
  const response = el("responseSelect").value;
  if (!state.selectedId || !response) {
    showModelError("Pick a dataset and a response column first.");
    return;
  }
  const candidates = state.selectedDetail.numericColumnNames.filter((c) => c !== response);
  const alpha = parseFloat(el("alphaInput").value) || 0.05;
  const endpoint = kind === "forward" ? "forward-selection" : "backward-elimination";
  const button = kind === "forward" ? el("forwardBtn") : el("backwardBtn");

  await withLoading(button, "Running...", async () => {
    try {
      const steps = await api(`/api/datasets/${state.selectedId}/models/${endpoint}`, {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ response, candidates, alpha }),
      });
      renderSelectionSteps(steps, kind === "forward" ? "Forward selection trace" : "Backward elimination trace");
    } catch (e) {
      showModelError(e.message);
    }
  });
}

function showModelError(msg) {
  const box = el("modelError");
  box.textContent = msg;
  box.hidden = false;
}

// ---------- Upload ----------

async function uploadCsv() {
  const fileInput = el("csvFile");
  const nameInput = el("datasetName");
  el("uploadError").hidden = true;
  if (!fileInput.files.length) {
    el("uploadError").textContent = "Choose a CSV file first.";
    el("uploadError").hidden = false;
    return;
  }
  const form = new FormData();
  form.append("file", fileInput.files[0]);
  if (nameInput.value) form.append("name", nameInput.value);

  await withLoading(el("uploadBtn"), "Uploading...", async () => {
    try {
      const summary = await api("/api/datasets", { method: "POST", body: form });
      await refreshDatasets();
      await selectDataset(summary.id);
      fileInput.value = "";
      nameInput.value = "";
    } catch (e) {
      el("uploadError").textContent = e.message;
      el("uploadError").hidden = false;
    }
  });
}

// ---------- Chat ----------

function appendChatMessage(role, text) {
  const log = el("chatLog");
  const emptyNote = log.querySelector(".chat-empty");
  if (emptyNote) emptyNote.remove();

  const row = document.createElement("div");
  row.className = `msg-row ${role}`;
  row.innerHTML = `<div class="avatar ${role}">${role === "user" ? "U" : "R"}</div><div class="msg">${text}</div>`;
  log.appendChild(row);
  log.scrollTop = log.scrollHeight;
  return row.querySelector(".msg");
}

async function sendChat() {
  const input = el("chatInput");
  const message = input.value.trim();
  if (!message) return;
  el("chatError").hidden = true;
  appendChatMessage("user", escapeHtml(message));
  input.value = "";
  const pending = appendChatMessage("assistant", "Thinking...");
  pending.classList.add("pending");

  const sendBtn = el("chatSendBtn");
  sendBtn.disabled = true;
  try {
    const res = await api("/api/agent/chat", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ message }),
    });
    pending.textContent = res.reply;
    pending.classList.remove("pending");
  } catch (e) {
    pending.closest(".msg-row").remove();
    el("chatError").textContent = e.message;
    el("chatError").hidden = false;
  } finally {
    sendBtn.disabled = false;
  }
}

function escapeHtml(s) {
  const div = document.createElement("div");
  div.textContent = s;
  return div.innerHTML;
}

// ---------- Wiring ----------

el("uploadBtn").addEventListener("click", uploadCsv);
el("fitBtn").addEventListener("click", fitModel);
el("forwardBtn").addEventListener("click", () => runSelection("forward"));
el("backwardBtn").addEventListener("click", () => runSelection("backward"));
el("chatSendBtn").addEventListener("click", sendChat);
el("chatInput").addEventListener("keydown", (e) => {
  if (e.key === "Enter") sendChat();
});

refreshDatasets().catch((e) => console.error("Failed to load datasets", e));
