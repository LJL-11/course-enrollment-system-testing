let issueFilter = "all",
  issueOwner = "",
  currentBug = "B08",
  teamMember = "03";
const linked = (r) => r.tests.split(" ").map((k) => map[k]);
function issueBody(r) {
  const rows = linked(r);
  return `<div class="issue-body">
        <div class="issue-meta"><span class="priority ${r.level === "高" ? "high" : ""}">${r.level}优先级</span><span>${r.basis}</span><span class="pass">${icon("check", 16)}${rows.length} 项复测通过</span></div>
        <h3>${esc(r.title)}</h3>
        <code class="location">${esc(r.location)}</code>
        <div class="explain-pair"><div><h4>复现步骤</h4><p>${esc(r.steps)}。</p></div>
        <div><h4>原因</h4><p>${esc(r.diagnosis)}</p></div></div>
        <h4>代表用例　${ref(r.rep)}</h4>
        ${compareResult(map[r.rep])}
        <h4>修复与回归</h4><p>${esc(r.regression)}</p>
        ${r.basis === "建模约定" ? "<p class='assumption'>此项按本组模型约定判定，合稿时应写明假设，不能称为上游已确认的缺陷。</p>" : ""}
        <div class="issue-source"><div class="actions-row">${rows.map((row) => ref(row.id)).join("")}</div>${act("issue-cases", r.id, "查看关联记录 " + icon("arrow", 16))}</div>
    </div>`;
}
function renderBugs() {
  const selected = data.issues.filter((r) => {
    if (issueOwner && !linked(r).some((row) => row.module === issueOwner)) return false;
    if (issueFilter === "high") return r.level === "高";
    if (issueFilter === "medium") return r.level === "中";
    if (issueFilter === "model") return r.basis === "建模约定";
    if (issueFilter === "code") return r.basis !== "建模约定";
    return true;
  });
  if (!selected.some((x) => x.id === currentBug)) currentBug = selected[0]?.id;
  $("#bugs").innerHTML =
    `<div class="title-row"><div class="section-title"><h1>缺陷复测</h1><span class="total-label">42 项失败归为 24 组</span></div>
      <div class="utilities">${act("issue-notes", "", icon("info") + "判定依据", "tool")}${act("export-bugs", "", icon("download") + "导出问题清单", "button primary", selected.length ? "" : "disabled")}</div></div>
      <div class="filter-row compact">
      ${select(
        "basis",
        "问题分类",
        [
          ["all", "全部问题"],
          ["code", "实现与一致性 19"],
          ["model", "建模约定 5"],
          ["high", "高优先级 15"],
          ["medium", "中优先级 9"],
        ],
        issueFilter,
      )}
      ${select("issueOwner", "关联成员", [["", "全部成员"], ...data.members.map((m) => [m.n, m.name + " · " + m.n])], issueOwner)}
      <span>显示 ${selected.length} 组</span>${act("clear-issues", "", icon("reset", 16) + "重置")}
      </div>
      ${
        selected.length
          ? `<div class="issue-layout">
        <div class="issue-index" aria-label="问题列表">${selected.map((r) => act("select-issue", r.id, `<code>${r.id}</code><span>${esc(r.title)}</span><b class="${r.level === "高" ? "high" : ""}">${r.level}</b>`, "issue-item", `aria-pressed="${currentBug === r.id}"`)).join("")}</div>
        <div id="issueDetail"><div class="issue-title"><h2>${currentBug}</h2>${act("bug", currentBug, icon("full", 16) + "单独查看")}</div>${issueBody(problemMap[currentBug])}</div>
      </div>`
          : `<div class="no-data"><h2>没有匹配的问题</h2><p>可以查看关联模块的完整执行记录。</p>${act(issueOwner ? "member-cases" : "clear-issues", issueOwner, "查看记录", "button")}</div>`
      }`;
  requestAnimationFrame(() => {
    const b = $(".issue-item[aria-pressed=true]");
    if (b && b.parentElement.scrollHeight > b.parentElement.clientHeight)
      b.parentElement.scrollTop = b.offsetTop - b.parentElement.clientHeight * 0.4;
  });
}
on("bug", (id) => showDetail("问题 " + id, issueBody(problemMap[id])));
on("select-issue", (id, b) => {
  currentBug = id;
  $$(".issue-item").forEach((x) => x.setAttribute("aria-pressed", String(x === b)));
  $("#issueDetail").innerHTML =
    `<div class="issue-title"><h2>${currentBug}</h2>${act("bug", currentBug, icon("full", 16) + "单独查看")}</div>${issueBody(problemMap[id])}`;
  if (window.innerWidth < 850) $("#issueDetail").scrollIntoView({ block: "start" });
});
on("issue-cases", (id) => scopeCases({ subset: problemMap[id].tests.split(" ") }));
on("issue-notes", () =>
  showDetail(
    "如何理解问题清单",
    `<p>每条原版失败断言归入一个主要原因。24 组问题包括 19 组实现或一致性问题，以及 5 组需要说明前提的建模约定。编号 B01–B24 是本地归类。</p><p>高优先级涵盖登录、身份登记、选退课、名单和持久化等核心功能。其余按状态边界或模型约定列为中优先级。优先级是本次分析判断。</p><p>修复版沿用全部 365 条断言。复测结论只描述这组数据和观察到的行为，不能证明不存在其他缺陷。</p>`,
  ),
);
on("clear-issues", () => {
  issueFilter = "all";
  issueOwner = "";
  currentBug = "B08";
  renderBugs();
});
$("#bugs").addEventListener("change", (e) => {
  if (e.target.id === "basis") issueFilter = e.target.value;
  if (e.target.id === "issueOwner") issueOwner = e.target.value;
  renderBugs();
  $("#" + e.target.id)?.focus({ preventScroll: true });
});
on("export-bugs", () => {
  const rows = $$(".issue-item").map((el) => problemMap[el.dataset.value]);
  exportRows("问题与复测_" + rows.length + "组", [
    [
      "问题",
      "优先级",
      "判定依据",
      "标题",
      "用例",
      "定位",
      "代表用例",
      "步骤",
      "预期",
      "原版",
      "原因",
      "修复与回归",
      "修复版",
      "复测状态",
    ],
    ...rows.map((r) => [
      r.id,
      r.level,
      r.basis,
      r.title,
      r.tests,
      r.location,
      r.rep,
      r.steps,
      r.expect,
      r.observed,
      r.diagnosis,
      r.regression,
      r.retest,
      "关联断言通过",
    ]),
  ]);
});
function coverageTable(mode = "report") {
  // A repair can add an interface or remove a class. CSV row order is not a join key.
  const index = data.coverage.map(
    (edition) => new Map(edition.filter((r) => r.scope === mode).map((r) => [r.name, r])),
  );
  const names = [...new Set(index.flatMap((edition) => [...edition.keys()]))].sort();
  const rows = names.map((name) => index.map((edition) => edition.get(name)));
  const count = (r, k) =>
    `<b>${+r[k + "_total"] ? ((100 * r[k + "_covered"]) / r[k + "_total"]).toFixed(2) + "%" : "—"}</b> <small>${r[k + "_covered"]}/${r[k + "_total"]}</small>`;
  return `<div class="table-wrap" tabindex="0" role="region" aria-label="JaCoCo 覆盖率明细"><table class="table covtable"><thead><tr><th>${mode === "report" ? "版本" : "范围"}</th><th>行覆盖</th><th>分支覆盖</th><th>指令覆盖</th><th>方法覆盖</th><th>类覆盖</th></tr></thead><tbody>${rows.map((pair) => pair.map((r, i) => (!r ? "" : `<tr data-edition="${i}" data-object="${esc(r.name)}"><td>${mode === "report" ? "" : esc(r.name) + " · "}${i ? "修复版" : "原版"}</td>${["line", "branch", "instruction", "method", "class"].map((k) => "<td>" + count(r, k) + "</td>").join("")}</tr>`)).join("")).join("")}</tbody></table></div>`;
}
function renderMember() {
  const m = members[teamMember],
    cases = all.filter((r) => r.module === m.n);
  const title = m.n + "_" + m.name;
  const brief = data.extras.find((p) => p.startsWith("06_分工材料/" + title) && p.endsWith(".html"));
  $("#person").innerHTML =
    `<div class="person-title"><div><h2>${m.name}</h2><p>${esc(m.focus)}</p></div><span class="numeric">${m.tests} 项</span></div>
        <p><code>${esc(m.cls)}</code> · ${m.req || "R" + m.n}</p>
        <div class="personal-outcome">${bar("原版通过", m.tests - m.failed, m.tests, "metal")}${bar("修复版通过", m.tests, m.tests, "accent")}</div>
        <h3>规则与边界</h3><p>${esc(m.rule)}</p>
        <h3>建议核对</h3><p>${esc(m.hint)}</p>
        ${["03", "08"].includes(m.n) ? `<p>${m.n === "03" ? "隋咏轩负责执行与分析。主分支课程管理共 115 项，含新增 20 项。" : "周涛负责拓展用例生成。新增 20 项计入课程管理模块。"} ${act("study", "", "查看筛选拓展" + icon("arrow", 16))}</p>` : ""}
        <p class="related-list">${m.problems.length ? "关联问题　" + m.problems.map(bugRef).join(" ") : "当前范围内没有失败断言。"}</p>
        ${m.related.length ? `<p class="cross">另由 Main 执行　${m.related.map((id) => ref(id)).join(" ")}</p>` : ""}<div class="actions-row">${act("member-cases", m.n, "查看 " + m.tests + " 项记录", "button primary")}${act("role-export", m.n, icon("download", 16) + "成员明细", "button")}${brief ? link(brief, "模块材料") : ""}</div>`;
  $$(".person-button").forEach((b) => b.setAttribute("aria-pressed", String(b.dataset.value === m.n)));
}
function renderTeam() {
  const material = data.links
    .map((file) =>
      link(
        file,
        file
          .split("_")
          .slice(1)
          .join("_")
          .replace(/\.\w+$/, ""),
      ),
    )
    .join("");
  const pics = data.extras.filter((p) => p.startsWith("07_执行证据/截图/") && p.endsWith(".png"));
  const sources = data.extras.filter((p) => p.startsWith("08_源码与复现/") && /\.(zip|md|patch|txt)$/.test(p));
  $("#team").innerHTML = `
      <div class="title-row"><div class="section-title"><h1>分工与证据</h1><span class="total-label">课堂对照 365 项 · 主分支 ${study.tests} 项全通过</span></div>
      <div class="utilities">${link("10_分工与要求核验.html", "按分工验收", "button")}${act("reports", "", "原始报告 " + icon("down", 16), "button primary")}</div></div>
      <div class="team-grid">
          <div class="roster"><div class="roster-head"><span>分工</span><span>模块</span><span>执行</span><span>原版失败</span><span></span></div>
          ${data.members.map((m) => act("person", m.n, `<span>${m.name}</span><span>${esc(m.cls.split(" / ")[0])}</span><b>${m.tests}</b><b class="${m.failed ? "fail" : ""}">${m.failed}</b>${icon("right", 15)}`, "person-button")).join("")}</div>
          <div id="person"></div>
      </div>
      <p class="desc after-roster">分工来自课堂研讨分工表。数字按测试类归属统计，CL02–CL05 从 Main 入口执行，另标关联需求，不重复计数。个人贡献由组内据实确认。</p>
      <div class="wide-section" id="reports">
        <div class="part-title"><h2>执行报告</h2>${act("classcov", "", "查看各类覆盖率 " + icon("arrow", 16))}</div>
        <div class="report-list">${["原版", "修复版", "主分支"]
          .map((edition, i) => {
            const root = "07_执行证据/" + edition + "/";
            const s = i === 2 ? study.suites : data.units[i],
              passed = s.reduce((v, r) => v + Number(r.passed), 0),
              failed = s.reduce((v, r) => v + Number(r.failed), 0);
            return `<div class="report-line"><h3>${edition}<code>${["0e98747", "fd8d4b8", "main"][i]}</code></h3><span>通过 <b class="pass">${passed}</b>　失败 <b class="${failed ? "fail" : ""}">${failed}</b>　错误 0　跳过 0</span>
            <div class="actions-row">${link(root + "junit-html/index.html", "JUnit")}${link(root + "jacoco-html/index.html", "JaCoCo")}${link(root + "csv/junit.csv", "明细 CSV", "external", "download")}</div></div>`;
          })
          .join("")}</div>
        <p class="desc">主分支增加 6 条高阶和 14 条边界用例。${act("study", "", "查看筛选拓展" + icon("arrow", 16))}</p>
        <h3>课堂对照覆盖率</h3>${coverageTable()}
        <p class="desc">统计范围为 com.courseenrollment 及其子包。两版分支总数不同，修复版的分支覆盖率略低。行覆盖率反映执行范围，无法代替断言结果。</p>
        <div class="actions-row">${link("07_执行证据/现场重跑核验.csv", "365 项独立重跑记录")}${link("07_执行证据/修复版/连续重启验证.json", "9 轮启动与状态检查")}${data.bench.length ? act("benchmark", "", "筛选计时 " + icon("clock", 16)) : ""}${has("07_执行证据/Main变异测试/index.html") ? act("pit", "", "变异测试（可选） " + icon("code", 16)) : ""}</div>
      </div>
      <div class="wide-section"><h2>资料与复现</h2><div class="file-list">${material}${sources.map((p) => link(p, p.split("/").pop())).join("")}
      <a href="${data.repo}/tree/0e98747bf543965d30457f0d605f535f740e51a4" target="_blank" rel="noopener" class="external">GitHub 上游基线 ${icon("diagonal", 15)}</a></div>
      ${pics.length ? `<details><summary>查看 ${pics.length} 张演示与报告截图</summary><div class="file-list">${pics.map((p) => link(p, p.split("/").pop().replace(".png", ""))).join("")}</div></details>` : ""}</div>`;
  renderMember();
}
on("person", (n) => {
  teamMember = n;
  renderMember();
  if (window.innerWidth < 850) $("#person").scrollIntoView({ block: "start" });
});
on("reports", () =>
  $("#reports").scrollIntoView({ block: "start", behavior: reduced.matches ? "instant" : "smooth" }),
);
on("role-export", (n) =>
  downloadCases(
    all.filter((r) => r.module === n),
    n + "_" + members[n].name + "_执行明细",
  ),
);
on("classcov", () =>
  showDetail(
    "包与类的覆盖范围",
    `<p class="desc">按对象全名对照原版和修复版。只在其中一版存在的对象单独列出。分母为 0 时显示横线。各层级独立统计。</p><h3>包覆盖率</h3>${coverageTable("package")}<h3>类覆盖率</h3>${coverageTable("class")}`,
  ),
);
on("benchmark", () =>
  showDetail(
    "课程筛选耗时",
    `<p>分别对 Q01、Q06 和三个课程规模测量。每组预热 30 次，再记录 101 次。P50 为中位数，P95 为第 95 百分位。单位为毫秒。</p>
   <div class="table-wrap"><table class="table"><thead><tr><th>输入</th><th>目录</th><th>命中</th><th>P50</th><th>P95</th></tr></thead><tbody>
   ${data.bench.map((v) => `<tr><td>${ref(v.case_id)}</td><td>${v.courses}</td><td>${v.hits}</td><td>${v.p50_ms}</td><td>${v.p95_ms}</td></tr>`).join("")}</tbody></table></div>
   <p class="desc">原版在本机单线程筛选的独立计时，未测量网络、并发或端到端响应。计时次数不计入 JUnit 测试项数。</p>${link("07_执行证据/筛选耗时/raw.csv", "606 次原始测量")}`,
  ),
);
on("pit", () =>
  showDetail(
    "Main 变异测试（可选）",
    `<p>${esc(data.pit?.summary ?? "本轮只对 Main 和 MainTest 做变异测试。此项独立于组合覆盖统计，详见原始报告。")}</p>
    ${data.pit?.survivors.length ? "<h3>存活变异体</h3>" + data.pit.survivors.map((x) => `<h4>${esc(x.method)} · 第 ${esc(x.line)} 行</h4><p>${esc(x.note)}</p>`).join("") + "<p class='desc'>这些变异未被当前测试区分。建议的补充检查不计入本轮 365 项测试。</p>" : ""}
    ${link("07_执行证据/Main变异测试/index.html", "打开 PIT 原始报告")}`,
  ),
);
