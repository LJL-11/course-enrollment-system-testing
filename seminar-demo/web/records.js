const unitPath = (edition, suite) =>
  data.extras.find(
    (p) =>
      p.startsWith("07_执行证据/" + edition + "/junit-html/com/courseenrollment/") &&
      p.endsWith("_" + suite + ".html"),
  );
function testLink(edition, r) {
  const p = unitPath(edition, r.suite);
  return p
    ? `<a class="external" href="${encodeURI(p)}#${encodeURIComponent(r.method)}" target="_blank" rel="noopener">${edition}断言 ${icon("diagonal", 16)}</a>`
    : "";
}
const runner = new Map();
const qDefault = () => ({
  text: "",
  status: "",
  type: "",
  owner: "",
  mi: "",
  subset: null,
  page: 1,
  order: "default",
  direction: 1,
});
let query = qDefault(),
  filtered = [],
  pageSize = 14;
const pool = all
  .slice()
  .sort(
    (a, b) =>
      a.module.localeCompare(b.module) ||
      Number(a.unit) - Number(b.unit) ||
      a.short.localeCompare(b.short, undefined, { numeric: true }),
  );
function scopeCases(params = {}) {
  closeDetail();
  query = { ...qDefault(), ...params };
  go("cases");
}
on("scope-cases", (v) => scopeCases({ mi: String(v) }));
on("member-cases", (v) => scopeCases({ owner: v }));
on("member-fails", (v) => scopeCases({ owner: v, status: "failed" }));
function renderCases() {
  $("#cases").innerHTML = `
    <div class="title-row"><div class="section-title"><h1>用例库</h1><span class="total-label">课堂对照 ${all.length} 项</span>${act("study", "", "筛选拓展 " + additions.size + " 项" + icon("arrow", 16))}</div>
    <div class="utilities">${act("case-help", "", icon("help") + "统计口径", "tool")}${act("export-query", "", icon("download") + "导出筛选结果", "button primary", 'id="exportQuery"')}</div></div>
    <div class="filter-row">
      <label class="searchbox">${icon("search")}<input type="search" id="search" value="${esc(query.text)}" aria-label="搜索用例" placeholder="编号、课程、方法或返回值" autocomplete="off"></label>
      ${select("owner", "按分工查找", [["", "全部成员"], ...data.members.map((m) => [m.n, m.name + " · " + m.n])], query.owner)}
      ${select("caseModel", "按组合模型查找", [["", "全部模型"], ...modelOptions()], query.mi)}
      ${select(
        "sourceKind",
        "按类型查找",
        [
          ["", "所有类型"],
          ["table", "表驱动 250"],
          ["pw", "两两样本 61"],
          ["valid", "有效输入 198"],
          ["scenario", "补充场景 42"],
          ["unit", "其他 JUnit 115"],
        ],
        query.type,
      )}
      ${select(
        "verdict",
        "按执行结果查找",
        [
          ["", "全部结果"],
          ["failed", "原版失败"],
          ["passed", "原版通过"],
          ["fixed", "修复后通过"],
        ],
        query.status,
      )}
      ${act("clear-cases", "", icon("reset", 16) + "重置", "text-button")}
    </div>
    <div class="part-title slim"><p id="resultCount" aria-live="polite"></p><div class="controls">${act("failed-only", "", "仅看 42 项失败", "text-button")}${query.subset ? act("clear-cases", "", "移除集合限制 " + icon("x", 15), "button") : ""}</div></div>
    <div id="extraMatches" class="actions-row" hidden></div>
    <div class="case-results"><table class="table" id="results">
      <thead><tr>${[
        ["short", "编号"],
        ["model", "场景和输入"],
        ["module", "执行模块"],
        ["status", "原版"],
        ["retest", "修复版"],
        ["bug", "问题"],
      ]
        .map(([k, v]) => `<th scope="col" data-col="${k}">${act("sort", k, v + icon("sort", 13), "sort")}</th>`)
        .join("")}</tr></thead>
      <tbody></tbody>
    </table><div id="emptyResults" hidden><h2>未找到匹配的用例</h2><p>试着换个编号，或减少筛选条件。</p>${act("clear-cases", "", "显示全部", "button")}</div></div>
    <div id="pages"></div>`;
  applyQuery();
}
function matchesKind(r) {
  switch (query.type) {
    case "table":
      return !r.unit;
    case "pw":
      return r.pw === "是" && r.group !== "全量复核";
    case "valid":
      return r.group === "全量复核" || r.group === "有效全组合";
    case "scenario":
      return r.group === "补充场景";
    case "unit":
      return r.unit;
    default:
      return true;
  }
}
function applyQuery() {
  const words = query.text.toLocaleLowerCase().trim().split(/\s+/).filter(Boolean);
  const subset = query.subset && new Set(query.subset);
  const extra = words.length && !subset && (!query.owner || query.owner === "03") && !query.status &&
    (!query.type || query.type === "table") ? matchingAdditions(words, query.mi) : [];
  $("#extraMatches").hidden = extra.length === 0;
  $("#extraMatches").innerHTML = extra.length ? "主分支新增用例　" + extra.map((r) => ref(r.id)).join(" ") : "";
  filtered = pool.filter((r) => {
    if (query.owner && r.module !== query.owner) return false;
    if (query.mi !== "" && r.model !== data.models[+query.mi].model) return false;
    if (subset && !subset.has(r.id)) return false;
    if (
      (query.status === "failed" && r.status !== "失败") ||
      (query.status === "passed" && r.status !== "通过") ||
      (query.status === "fixed" && r.retest !== "通过")
    )
      return false;
    if (!matchesKind(r)) return false;
    if (!words.length) return true;
    const s = [
      r.short,
      r.id,
      r.model,
      r.inputs,
      r.owner,
      r.ruleOwner,
      r.req,
      r.method,
      r.suite,
      r.setup,
      r.action,
      r.expected,
      r.actual,
      r.fixed,
      r.bug,
      r.group,
    ]
      .join(" ")
      .toLocaleLowerCase();
    return words.every((w) => s.includes(w));
  });
  if (query.order !== "default")
    filtered.sort(
      (a, b) =>
        query.direction * String(a[query.order]).localeCompare(String(b[query.order]), "zh", { numeric: true }),
    );
  $$("#results th").forEach((h) =>
    h.setAttribute(
      "aria-sort",
      h.dataset.col === query.order ? (query.direction === 1 ? "ascending" : "descending") : "none",
    ),
  );
  const pages = Math.max(1, Math.ceil(filtered.length / pageSize));
  query.page = Math.max(1, Math.min(pages, query.page));
  const i = (query.page - 1) * pageSize;
  $("#resultCount").innerHTML =
    `<b>${filtered.length}</b> 项课堂对照匹配　原版失败 <b class="${filtered.some((r) => r.status === "失败") ? "fail" : ""}">${filtered.filter((r) => r.status === "失败").length}</b> 项${subset ? "　限所选组合" : ""}`;
  $("#exportQuery").disabled = !filtered.length;
  $("#results").hidden = !filtered.length;
  $("#emptyResults").hidden = !!(filtered.length || extra.length);
  $("#results tbody").innerHTML = filtered
    .slice(i, i + pageSize)
    .map((r) => {
      const desc = r.unit && !r.setup ? r.method : r.vector?.length ? r.inputs : r.action;
      const sample = r.pw === "是" && r.group !== "全量复核";
      return `<tr data-id="${esc(r.short)}">
            <td>${ref(r.short, "key-link record-link")}${sample ? '<span class="tiny-tag">样本</span>' : ""}</td>
            <td><strong>${esc(r.model)}</strong><span title="${esc(desc)}">${esc(desc)}</span></td>
            <td>${r.owner}</td><td>${status(r.status)}</td><td>${status(r.retest)}</td>
            <td>${r.bug ? bugRef(r.bug) : '<span class="no-ref">—</span>'}${icon("right", 16)}</td></tr>`;
    })
    .join("");
  const list = Array.from({ length: pages }, (_, j) => j + 1).filter(
    (k) => k === 1 || k === pages || Math.abs(k - query.page) <= 1,
  );
  $("#pages").innerHTML = !filtered.length
    ? ""
    : `<span>第 ${i + 1}–${Math.min(i + pageSize, filtered.length)} 项，共 ${filtered.length} 项</span>
       <div class="controls">${act("page", query.page - 1, icon("left"), "square", `aria-label="上一页" ${query.page === 1 ? "disabled" : ""}`)}
       ${list.map((n, k) => (k && n - list[k - 1] > 1 ? "<span>…</span>" : "") + act("page", n, n, "square", `aria-label="第 ${n} 页" ${n === query.page ? 'aria-current="page"' : ""}`)).join("")}
       ${act("page", query.page + 1, icon("right"), "square", `aria-label="下一页" ${query.page === pages ? "disabled" : ""}`)}</div>`;
}
$("#cases").addEventListener("input", (e) => {
  if (e.target.id === "search") {
    query.text = e.target.value;
    query.page = 1;
    applyQuery();
  }
});
$("#cases").addEventListener("change", (e) => {
  const param = { verdict: "status", sourceKind: "type", caseModel: "mi", owner: "owner" }[e.target.id];
  if (param) {
    query[param] = e.target.value;
    query.page = 1;
    applyQuery();
  }
});
$("#cases").addEventListener("click", (e) => {
  const tr = e.target.closest("tr[data-id]");
  if (tr && !e.target.closest("button") && !getSelection()?.toString()) openRecord(tr.dataset.id);
});
on("sort", (k) => {
  query.direction = query.order === k ? -query.direction : 1;
  query.order = k;
  query.page = 1;
  applyQuery();
});
on("page", (i) => {
  query.page = +i;
  applyQuery();
  $("#results").scrollIntoView({ block: "start" });
  $("#results tbody button")?.focus({ preventScroll: true });
});
on("clear-cases", () => scopeCases());
on("failed-only", () => scopeCases({ status: "failed" }));
on("case-help", () =>
  showDetail(
    "主分支回归与课堂对照",
    `
    <h3>主分支 385 项全部通过</h3><p>保留课堂对照的 365 项，另加 6 条高阶用例和 14 条边界用例。原有 FL01–FL04 已计入课堂对照。${act("study", "", "查看筛选拓展")}</p>
    <h3>250 条表驱动记录</h3><p>11 个模型共 198 条有效输入。三因素 P01–P04 和六因素 Q01–Q06 分别重跑了 4 条、6 条样本，另有 42 条补充场景。每次执行有独立编号。</p>
    <h3>115 项其他 JUnit 测试</h3><p>包括原仓库的 16 项 MainTest、本地已有的 63 项认证测试以及新增的 36 项直接断言。没有业务编号的测试用 UT 编号定位，详情和导出保留测试类与方法名。</p>
    <h3>失败、问题与覆盖</h3><p>表驱动 35 项、已有认证 7 项失败，共 42 项。按原因归为 24 组，其中 5 组采用建模约定。两两样本数 61 已包含在执行记录内，不能再次累加。</p>`,
  ),
);
function downloadCases(rows, name) {
  if (!rows.length) return;
  exportRows(name, [
    [
      "查阅编号",
      "测试编号",
      "关联需求",
      "需求分工",
      "执行模块",
      "测试类分工",
      "场景",
      "类型",
      "样本记录",
      "准备",
      "输入",
      "操作",
      "预期或断言主题",
      "原版实测",
      "原版结论",
      "修复版实测",
      "复测结论",
      "问题",
      "测试类",
      "方法",
      "原版补充证据",
      "修复版补充证据",
    ],
    ...rows.map((r) => [
      r.short,
      r.id,
      r.req,
      r.ruleOwner || r.owner,
      members[r.module].cls,
      r.owner,
      r.model,
      r.group,
      r.pw === "是" && r.group !== "全量复核" ? "是" : "否",
      r.setup,
      r.inputs,
      r.action,
      r.expected,
      r.actual,
      r.status,
      r.fixed,
      r.retest,
      r.bug,
      r.suite,
      r.method,
      r.evidence,
      r.after,
    ]),
  ]);
}
on("export-query", () => downloadCases(filtered, "测试执行明细_" + filtered.length + "项"));
// Emphasize the count change returned by Java. textContent remains the verbatim observation.
function observationText(value) {
  const parts = /^(.*?)(人数\d+→\d+，本人记录\d+条)$/u.exec(value);
  if (!parts) return esc(value);
  return `<span class="response-text">${esc(parts[1])}</span><strong class="count-change">${esc(parts[2])}</strong>`;
}
function compareResult(r) {
  return `<div class="verdict-grid">
        <div><h3>${r.unit && !r.setup ? "断言主题" : "预期"}</h3><p>${observationText(r.expected)}</p></div>
        <div><h3>原版 ${status(r.status)}</h3><p>${observationText(r.actual)}</p>${r.evidence ? `<small>${esc(r.evidence)}</small>` : ""}</div>
        <div><h3>修复版 ${status(r.retest)}</h3><p>${observationText(r.fixed)}</p>${r.after ? `<small>${esc(r.after)}</small>` : ""}</div>
    </div>`;
}
function openRecord(id) {
  if (additions.has(id)) return openStudyRecord(id);
  const r = lookup[id] || indexOfId[id];
  if (!r) return toast("当前版本未收录这条记录");
  const key = r.short;
  const facts = Object.entries(r.factors || {});
  const label = r.unit && !r.setup ? r.suite : r.model;
  showDetail(
    `<code>${esc(key)}</code> ${esc(label)}`,
    `
       <p class="record-stamp">${r.req}${r.ruleOwner && r.ruleOwner !== r.owner ? "（需求关联" + r.ruleOwner + "）" : ""}　测试模块 ${r.module} · ${r.owner}　${r.group} ${r.bug ? "　关联 " + bugRef(r.bug) : ""}</p>
       ${r.setup ? `<p>${esc(r.setup)}。${esc(r.action)}。</p>` : ""}
       ${facts.length ? `<div class="facts">${facts.map(([k, v]) => `<span>${esc(k)} <b>${esc(v)}</b></span>`).join("")}</div>` : ""}
       ${compareResult(r)}
       <div class="case-actions">
         ${runControl(key)}
         ${r.vector?.length ? act("experiment", r.id, "带入实验 " + icon("arrow", 16), "button") : ""}
         ${act("single-download", key, icon("download", 16) + "导出")}
       </div>
       <div id="runOutput" aria-live="polite" data-key="${esc(key)}" hidden></div>
       <div class="data-source"><h3>原始证据</h3>
        <code>${esc(r.suite)}.${esc(r.method)}</code>
        <div class="actions-row">${testLink("原版", r)}${testLink("修复版", r)}${r.unit ? "" : `<span>${esc(r.file)}</span>`}</div>
       </div>`,
  );
  syncRunState();
}
on("case", openRecord);
function runControl(key) {
  return live
    ? act("run", key, icon("play") + (additions.has(key) ? "重跑主分支" : "现场重跑两版"), "button primary", 'id="runButton"')
    : act("info", "", icon("archive") + "离线记录 · 怎样重跑", "button");
}
on("single-download", (id) => downloadCases([lookup[id]], "测试记录_" + id));
function syncRunState() {
  const box = $("#runOutput");
  if (!box) return;
  const v = runner.get(box.dataset.key),
    r = lookup[box.dataset.key] || additions.get(box.dataset.key);
  if ($("#runButton")) $("#runButton").disabled = !!v?.pending;
  box.hidden = !v;
  if (!v) return;
  if (v.pending) {
    box.innerHTML = `<p class="busy"><span></span>正在隔离目录中运行${additions.has(r.id) ? "主分支" : "两个版本"}，请稍候…</p>`;
    return;
  }
  if (v.error) {
    box.innerHTML = `<p class="fail">${esc(v.error)}</p><p class="desc">上方保留原始快照。请检查启动窗口后重试。</p>`;
    return;
  }
  const lines = v.main ? [["主分支", v.main, r.status, r.actual]] : [
    ["原版", v.baseline, r.status, r.actual],
    ["修复版", v.fixed, r.retest, r.fixed],
  ];
  const same = lines.every(
    ([, o, status, actual]) =>
      o.status === status && (o.observation ? o.observation === actual : r.unit && !r.setup),
  );
  box.innerHTML = `<div class="run-heading" data-matches="${same}"><strong>本次运行</strong><small>${esc(v.when)} · ${v.elapsed} ms</small></div>
      ${lines.map(([label, o]) => `<p>${label} ${status(o.status)} <span>${observationText(o.observation || o.errorType || "断言通过")}</span></p>`).join("")}
      <b class="${same ? "pass" : "fail"}">${same ? "本次结果与存档一致" : "结果与存档不同，请复查环境和测试输入"}</b>`;
}
async function runRecord(id) {
  const r = lookup[id] || indexOfId[id] || additions.get(id);
  if (!live || !r) return;
  const key = r.short || r.id;
  if (runner.get(key)?.pending) return;
  runner.set(key, { pending: true });
  syncRunState();
  const abort = new AbortController(),
    timeout = setTimeout(() => abort.abort(), 70000);
  try {
    const resp = await fetch("/api/run", {
      method: "POST",
      headers: { "X-Classroom-Run": "single", "Content-Type": "text/plain;charset=UTF-8" },
      body: r.id,
      signal: abort.signal,
    });
    const result = await resp.json();
    if (!resp.ok || result.id !== r.id || (additions.has(id) ? !result.main : !result.baseline || !result.fixed))
      throw new Error(result.error || "没有收到对应的执行结果");
    result.when = new Date().toLocaleTimeString("zh-CN", { hour12: false });
    runner.set(key, result);
  } catch (e) {
    const err =
      e.name === "AbortError" ? "本机运行超时" : e instanceof TypeError ? "无法连接本机 Java 进程" : e.message;
    runner.set(key, { error: err });
  } finally {
    clearTimeout(timeout);
    syncRunState();
    if ($("#runOutput")?.dataset.key === key && dialog.open)
      $("#runOutput").scrollIntoView({ block: "nearest", behavior: reduced.matches ? "instant" : "smooth" });
  }
}
on("run", runRecord);
