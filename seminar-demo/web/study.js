// All new records come from the main run. FL01–FL04 retain their original two-version selectors.
const study = data.study;
const additions = new Map(study.rows.filter((row) => !lookup[row.id]).map((row) => [row.id, row]));
const studyRoot = "07_执行证据/课程筛选拓展/";
const studySteps = new Map(Object.values(study.progress).flatMap((p) => p.steps.map((s) => [s.id, s])));
function filterPlan(c) {
  return Object.values(study.progress).find((p) => p.samples.join(" ") === c.sampleIds.join(" "));
}
function useFilterPlan() {
  const plan = filterPlan(coverage);
  coverage.used = new Set([...plan.samples, ...plan.steps.map((s) => s.ref)]);
}
on("apply-study", () => {
  useFilterPlan();
  renderCover();
  $("#cover .cover-side [data-action=study]").focus({ preventScroll: true });
});
function predicateRatio(name) {
  const g = study.groups[name];
  return g.predicate_branches_hit + "/" + g.predicate_branches_total;
}
function matchingAdditions(words, mi) {
  return [...additions.values()].filter((r) => {
    if (mi !== "" && !samplesOf(data.models[+mi]).some((v) => v.id === study.progress[r.bits.length]?.samples[0])) return false;
    const text = [r.id, r.group, r.action, r.reference, r.actual, r.method, r.searchQuery, r.instructor, r.major, "课程筛选"].join(" ").toLowerCase();
    return words.every((word) => text.includes(word));
  });
}
function studyConditions(r) {
  const labels = ["专业", "学分", "仅看有余位", "年级", "教师", "关键词"];
  return [r.major, r.credits, r.availableOnly, r.level, r.instructor, r.searchQuery]
    .map((value, i) => [labels[i], value]).filter(([, value]) => value && value !== "不限");
}
function studyDescription(r) {
  const step = studySteps.get(r.id);
  if (!step) return esc(r.action);
  const p = study.progress[r.bits.length];
  return `${ref(step.ref)}　新增 ${step.gain} 种三元组合，累计 ${step.hit}/${p.total}`;
}
function openStudyRecord(id) {
  const r = additions.get(id);
  const fields = studyConditions(r);
  showDetail(
    `<code>${esc(id)}</code> 课程筛选 · ${r.group}`,
    `<p class="record-stamp">R03　主分支新增测试 · ${esc(r.setup)}</p>
    <p>${studyDescription(r)}</p>
    ${fields.length ? `<div class="facts">${fields.map(([k, v]) => `<span>${k} <b>${esc(v)}</b></span>`).join("")}</div>` : ""}
    <h3>预期返回</h3><p>${esc(r.expected)}</p>
    <h3>主分支 ${status(r.status)}</h3><p>${esc(r.actual)}　${esc(r.detail)}</p>
    <div class="case-actions">${runControl(id)}${r.reference ? act("experiment", r.reference, "查看对应输入 " + icon("arrow", 16), "button") : ""}
       ${act("export-study", id, icon("download", 16) + "导出")}</div>
    <div id="runOutput" aria-live="polite" data-key="${id}" hidden></div>
    <div class="data-source"><h3>原始证据</h3><code>${esc(r.suite)}.${esc(r.method)}</code>
    <div class="actions-row">${testLink("主分支", r)}${link(studyRoot + "course-filter-execution.csv", "逐条实测")}</div></div>`,
  );
  syncRunState();
}
function renderStudy() {
  const p = study.progress[6];
  const group = study.groups.supplement;
  const types = [["六因素高阶", "SH6"], ["三因素高阶", "SH3"], ["边界与等价类", "SB"], ["原有场景", "FL"]];
  const rows = types.flatMap(([title, prefix]) => study.rows.filter((r) => r.id.startsWith(prefix)).map((r) =>
    `<tr><td>${ref(r.id)}</td><td>${title}</td><td>${studyDescription(r)}</td><td>${esc(r.detail)}</td><td>${status(r.status)}</td></tr>`));
  $("#cases").innerHTML = `
    <div class="title-row"><div class="section-title"><h1>课程筛选拓展</h1><span class="total-label">主分支 ${study.tests}/${study.tests} 通过</span></div>
      <div class="utilities">${act("clear-cases", "", icon("left", 16) + "课堂对照 " + all.length + " 项", "tool")}
      ${act("export-study", "", icon("download") + "导出新增 " + additions.size + " 项", "button primary")}</div>
    </div>
    <section class="wide-section study-summary">
      <div><h2>六因素三元覆盖</h2>
        ${bar("两两样本 6 条", p.before, p.total, "metal")}
        ${bar("增加 4 条高阶用例", p.after, p.total, "accent")}
        <p class="desc">新增 ${p.after - p.before} 种三元组合，提升 ${100 * (p.after - p.before) / p.total} 个百分点。二元覆盖保持 60/60。</p>
        ${act("demo-study", "", "在覆盖分析中复现" + icon("arrow", 16))}
      </div>
      <div><h2>高级筛选分支覆盖</h2>
        ${bar("六因素两两样本", +study.groups.pair6.predicate_branches_hit, +group.predicate_branches_total, "metal")}
        ${bar("含边界测试的补充组", +group.predicate_branches_hit, +group.predicate_branches_total, "accent")}
        <p class="desc">64 条全量输入命中 ${predicateRatio("full6")}。补充组覆盖了筛选判断的全部分支。</p>
        ${act("group-results", "", "查看六组独立实测" + icon("arrow", 16))}
      </div>
    </section>
    <section class="wide-section study-list">
      <div class="part-title"><h2>补充组 ${group.passed}/${group.tests} 通过</h2>
        <div class="actions-row">${link(studyRoot + "course-filter-analysis.md", "研讨分析原文")}${link(studyRoot + "course-filter-execution.csv", "逐条实测")}${link("07_执行证据/主分支/junit-html/index.html", "主分支 JUnit")}</div></div>
      <p class="desc">新增 6 条高阶用例和 14 条边界用例。FL01–FL04 已在 365 项对照中计数。点击编号可查看输入和实际返回的课程。</p>
      <div class="table-wrap"><table class="table" id="studyResults"><thead><tr><th>编号</th><th>类型</th><th>测试内容</th><th>命中</th><th>主分支</th></tr></thead>
      <tbody>${rows.join("")}</tbody></table></div>
    </section>`;
}
on("study", () => go("cases/study"));
on("demo-study", () => {
  setCover(1);
  useFilterPlan();
  go("cover");
});
on("group-results", () => {
  const labels = { pair3: "三因素两两", full3: "三因素全量", pair6: "六因素两两", full6: "六因素全量", supplement: "补充组", all: "课程管理测试类" };
  showDetail("六组独立实测",
    `<p>每组独立运行并单独采集 JaCoCo。组间有重复用例，不能把六行相加。分支数只统计高级筛选的条件判断。</p>
    <div class="table-wrap"><table class="table"><thead><tr><th>测试组</th><th>通过</th><th>筛选分支</th><th>覆盖率</th></tr></thead>
    <tbody>${Object.entries(labels).map(([id, label]) => {
      const g = study.groups[id];
      return `<tr><td>${link(studyRoot + "分组覆盖/" + id + ".xml", label) || label}</td><td>${g.passed}/${g.tests}</td><td>${predicateRatio(id)}</td><td>${pct(+g.predicate_branches_hit, +g.predicate_branches_total)}</td></tr>`;
    }).join("")}</tbody></table></div>
    <p>补充组包含 6 条高阶用例、14 条边界用例、4 条原有场景。课程管理测试类共 115 项，含 106 条高级筛选记录和 9 项其他测试。</p>
    <div class="actions-row">${link(studyRoot + "course-filter-coverage.csv", "分组覆盖 CSV")}${link(studyRoot + "现场重跑核验.csv", "新增 20 项重跑记录")}</div>`);
});
on("export-study", (id) => {
  const rows = id ? [additions.get(id)] : [...additions.values()];
  exportRows("课程筛选拓展_" + (id || "新增20项"), [
    ["编号", "组别", "对应输入", "编码", "专业", "学分", "仅看有余位", "年级", "教师", "关键词", "测试内容", "预期", "实际", "判定", "主分支方法"],
    ...rows.map((r) => [r.id, r.group, r.reference, r.bits, r.major, r.credits, r.availableOnly, r.level, r.instructor, r.searchQuery, r.action, r.expected, r.actual, r.status, r.method]),
  ]);
});
