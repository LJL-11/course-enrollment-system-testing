/* Work with actual value tuples. A forbidden assignment never enters the denominator. */
const coverage = { mi: 1, a: 0, b: 1, used: new Set(), extra: "F30", groups: null, selected: "01" };
function interactions(vector, t) {
  const keys = [];
  for (let i = 0; i < vector.length; i++)
    for (let j = i + 1; j < vector.length; j++) {
      const pair = i + "=" + vector[i] + "|" + j + "=" + vector[j];
      if (t === 2) keys.push(pair);
      else for (let k = j + 1; k < vector.length; k++) keys.push(pair + "|" + k + "=" + vector[k]);
    }
  return keys;
}
function union(rows, t) {
  return new Set(rows.flatMap((r) => interactions(r.vector, t)));
}
function setCover(mi) {
  const c = coverage;
  c.mi = +mi;
  c.a = 0;
  c.b = 1;
  c.m = data.models[c.mi];
  c.rows = rowsOf(c.m);
  c.samples = samplesOf(c.m);
  c.sampleIds = c.samples.map((r) => r.id);
  c.pool = c.rows.filter((r) => r.pw !== "是");
  c.activeList = [...c.samples, ...c.pool];
  c.used = new Set(c.sampleIds);
  c.total2 = union(c.rows, 2);
  c.total3 = union(c.rows, 3);
  c.extra = c.mi === 1 ? "F30" : c.mi === 4 ? "EN02" : c.pool[0]?.id;
  if (c.total2.size !== +c.m.pairs || c.total3.size !== +c.m.triples) throw new Error("覆盖统计与原始模型不一致");
}
function coverageValues() {
  const c = coverage;
  c.active = c.activeList.filter((r) => c.used.has(r.id));
  c.full2 = union(c.active, 2);
  c.full3 = union(c.active, 3);
  const delta = (r, t) => interactions(r.vector, t).filter((x) => !(t === 2 ? c.full2 : c.full3).has(x)).length;
  c.gains = c.activeList
    .filter((r) => !c.used.has(r.id))
    .map((row) => ({ id: row.id, g2: delta(row, 2), g3: delta(row, 3) }))
    .sort((a, b) => b.g2 - a.g2 || b.g3 - a.g3 || a.id.localeCompare(b.id));
  if (!c.gains.some((x) => x.id === c.extra)) c.extra = c.gains[0]?.id;
}
function bar(title, value, total, col, other = "") {
  return `<div class="counter"><div><span>${title}</span><b class="numeric">${value} <small>/ ${total}</small></b><span class="numeric">${pct(value, total)}</span></div>
    <div class="track"><i style="width:${total ? (value / total) * 100 : 0}%;background:var(--${col})"></i></div>${other}</div>`;
}
function renderCover() {
  const c = coverage;
  if (!c.m) setCover(1);
  const m = c.m,
    names = columnNames[c.mi];
  coverageValues();
  const gain = c.gains.find((g) => g.id === c.extra);
  const lose = m.valid - c.active.length;
  const failed = c.active.filter((r) => r.status === "失败");
  const shown = [...c.used].filter((id) => !c.sampleIds.includes(id));
  const plan = filterPlan(c);
  const selected = plan && c.used.size === plan.samples.length + plan.steps.length &&
    [...plan.samples, ...plan.steps.map((s) => s.ref)].every((id) => c.used.has(id));
  const snapshot =
    plan
      ? selected
        ? `三元覆盖率从 ${pct(plan.before, plan.total)} 提升至 ${pct(plan.after, plan.total)}，新增 ${plan.after - plan.before} 种组合，仍有 ${plan.total - plan.after} 种未覆盖。`
        : `初始 ${plan.samples.length} 条样本的三元覆盖率为 ${pct(plan.before, plan.total)}。补充 ${plan.steps.length} 条高阶用例后可达 ${pct(plan.after, plan.total)}。`
      : c.mi === 4
        ? "5 条两两样本都通过，遗漏了 EN02。加入这条用例，核对学生菜单在时间冲突时的表现。"
        : c.mi === 6
          ? "批改必须先提交。去掉 4 种无效输入后，只统计余下 12 种输入能出现的取值对。"
          : `本模型有 ${m.raw} 种原始输入、${m.valid} 种有效输入。初始的 ${m.selected} 条样本覆盖 ${m.pairs} 个可行取值对。`;
  const rows = c.samples.concat(shown.map((id) => map[id]));
  $("#cover").innerHTML = `
    <div class="title-row"><div class="section-title"><h1>覆盖分析</h1>${select("coverageModel", "选择覆盖模型", modelOptions(), c.mi)}</div>
    <div class="utilities">${act("method", "", "抽样方法 " + icon("help"), "tool")}${act("export-set", "", icon("download") + "导出当前集合", "button", !c.active.length ? "disabled" : "")}</div></div>
    <div class="analysis-grid">
      <div class="coverage-main">
        <div class="part-title"><h2>样本与因素</h2>${act("restore-set", "", icon("reset", 16) + "恢复初始样本")}</div>
        <p class="desc">勾选样本，观察每种组合是否仍有对应的用例。</p>
        <div class="matrix-wrap">
        <table class="table matrix"><thead><tr><th>入选</th><th>编号</th>${names.map((n, i) => `<th class="${i === c.a || i === c.b ? "selected-col" : ""}">${n}</th>`).join("")}<th>原版</th></tr></thead>
          <tbody>${rows
            .map(
              (r) => `<tr class="${c.used.has(r.id) ? "" : "inactive"}">
          <td><input type="checkbox" class="chosen-row" value="${r.id}" aria-label="纳入 ${r.id}" ${c.used.has(r.id) ? "checked" : ""}></td>
          <td>${ref(r.id)}</td>
          ${r.vector.map((v, j) => `<td class="${j === c.a || j === c.b ? "selected-col" : ""}" title="${esc(displayValue(c.mi, j, v))}"><b class="digit tone-${m.levels[j].indexOf(v)}">${v}</b></td>`).join("")}<td>${status(r.status)}</td></tr>`,
            )
            .join("")}</tbody>
        </table></div>
        <div class="pair-bar"><h2>取值对见证</h2>
        <div class="controls">${select(
          "f1",
          "第一个因素",
          names.map((v, i) => [i, v]),
          c.a,
        )}<span>与</span>${select(
          "f2",
          "第二个因素",
          names.map((v, i) => [i, v]),
          c.b,
        )}</div></div>
        <div id="pairs" style="--pc:${m.levels[c.a].length * m.levels[c.b].length === 4 ? 4 : Math.min(3, m.levels[c.b].length)}">${witnessGrid()}</div>
        <p class="desc witness-desc">每个格子列出当前包含这个取值对的用例。点编号查看实际输入和执行对照。</p>
      </div>
      <div class="cover-side">
        <div class="part-title"><h2>当前集合</h2><span>选中 <b class="numeric">${c.active.length}</b> / ${m.valid} 条</span></div>
        ${bar("二元取值对", c.full2.size, c.total2.size, "sample")}
        ${c.total3.size ? bar("三元取值组合", c.full3.size, c.total3.size, "accent") : "<p class='desc'>只有两个因素，无三元组合。</p>"}
        <div class="partial-summary">${c.active.length ? `比全量少跑 <b>${lose}</b> 条，缩减 <b>${pct(lose, +m.valid)}</b>。原版失败 <b class="${failed.length ? "fail" : ""}">${failed.length}</b> 项。` : "当前集合为空。请勾选样本或恢复初始样本。"}</div>
        <p class="desc" role="status">${snapshot}</p>
        <div class="add-block">
          <div class="part-title"><h3>尝试补测</h3>${plan ? act("apply-study", "", selected ? "已载入高阶用例" : `载入 ${plan.steps.length} 条高阶用例`, "text-button", selected ? "disabled" : "") : ""}</div>${
            gain
              ? `<div class="controls">${select(
                  "gainChoice",
                  "选择补测输入",
                  c.gains.map((g) => [
                    g.id,
                    `${g.id}　+${g.g2} 对${c.total3.size ? "　+" + g.g3 + " 个三元" : ""}`,
                  ]),
                  c.extra,
                )}${act("extra", c.extra, icon("plus", 16) + "加入", "button primary", 'id="plus"')}</div>
          <p class="desc">${plan ? `高阶方案沿用初始样本，依次加入 ${plan.steps.map((s) => s.ref).join("、")}。` : "优先补齐二元取值，再按能新增的三元组合数排序。增量随当前集合变化。"}</p>`
              : "<p>全部有效组合已加入。</p>"
          }
        </div>
        ${c.active.length ? `<div class="actions-row">${act("inspect-active", "", "在用例库查看 " + c.active.length + " 条" + icon("arrow", 16))}${c.full3.size < c.total3.size ? act("missing", "", "查看三元缺口") : ""}</div>` : ""}
        ${plan ? act("study", "", "查看筛选分支覆盖 " + predicateRatio("supplement") + icon("arrow", 16)) : ""}
      </div>
    </div>
    <div class="counterexample">
      <div class="story"><h2>为什么两两覆盖仍会漏检？</h2>
        <p>选课入口、满员、重复和时间冲突共形成 16 种输入。5 条样本覆盖 24 个取值对，原版全部通过。逐一跑完 16 种输入，才发现学生菜单会放行冲突课。</p>
        <div class="actions-row">${act("experiment", "EN02", "切换选课入口 " + icon("arrow", 16), "button primary")}${bugRef("B08")}</div>
      </div>
      <div class="compare-time">
        <div class="timeline"><div><span>09:00</span><span>09:30</span><span>10:00</span><span>10:30</span></div>
        <div class="ranges"><span>已选课</span><span>冲突课</span></div></div>
        <div class="compare-entry"><p>${ref("EN02")} 学生菜单 <b class="fail">原版放行</b></p><p>${ref("EN10")} 门户 <b class="pass">原版拒绝</b></p></div>
      </div>
    </div>
    <div class="wide-section">
      <div class="part-title"><h2>全部 11 个模型</h2>${act("witness-file", "", icon("download", 16) + "导出 245 对见证")}</div>
      <div class="table-wrap"><table class="table models"><thead><tr><th>模型</th><th>原始</th><th>有效</th><th>两两样本</th><th>缩减率</th><th>二元覆盖</th><th>三元覆盖</th><th>样本失败</th></tr></thead><tbody>
        ${data.models
          .map(
            (
              v,
              i,
            ) => `<tr class="${i === c.mi ? "focusrow" : ""}"><td>${act("cover-model", i, simpleNames[i], "text-button")}</td>
        <td>${v.raw}</td><td>${v.valid}</td><td>${v.selected}</td><td>${pct(v.valid - v.selected, +v.valid)}</td>
        <td>${v.hit_pairs} / ${v.pairs}</td><td>${+v.triples ? v.hit_triples + " / " + v.triples : "不适用"}</td><td>${v.sampleFailed}</td></tr>`,
          )
          .join("")}
      </tbody></table></div>
      <p class="desc">表中数据按初始样本统计。198 条有效输入中选出 61 条，全部 245 个可行取值对得到覆盖。缩减率按每个模型的有效输入数计算。</p>
    </div>`;
}
function witnessGrid() {
  const c = coverage,
    mi = c.mi;
  return c.m.levels[c.a]
    .flatMap((x) =>
      c.m.levels[c.b].map((y) => {
        const hit = (r) => r.vector[c.a] === x && r.vector[c.b] === y;
        const rows = c.active.filter(hit),
          valid = c.rows.some(hit);
        const body = rows.length
          ? rows.map((r) => ref(r.id)).join("")
          : valid
            ? act("extra", c.activeList.find(hit).id, "缺失 · 加入", "text-button fail")
            : "约束排除";
        return `<div class="witness ${!valid ? "forbidden" : !rows.length ? "unseen" : ""}"><b>${x} <span>/</span> ${y}</b>
        <p>${displayValue(mi, c.a, x)} · ${displayValue(mi, c.b, y)}</p><div>${body}</div></div>`;
      }),
    )
    .join("");
}
on("to-cover", () => {
  setCover(lab.mi);
  go("cover");
});
on("cover-model", (i) => {
  setCover(i);
  renderCover();
  window.scrollTo(0, 0);
});
on("restore-set", () => {
  setCover(coverage.mi);
  renderCover();
});
on("extra", (id) => {
  const a = coverage.used;
  a.add(id);
  renderCover();
  toast("已将 " + id + " 纳入当前集合");
});
on("inspect-active", () => {
  if (coverage.used.size) scopeCases({ subset: [...coverage.used] });
});
on("experiment", (id) => {
  closeDetail();
  changeModel(modelIndex(map[id].model), id);
  go("lab");
});
on("method", () =>
  showDetail(
    "用例是怎样选出来的",
    `
    <h3>先列有效输入，再算需要覆盖的取值对</h3>
    <p>选任意两个因素，把允许同时出现的取值组合列出来。六个二值因素有 15 种列对，每对有 4 种取值，共 60 个。若“未提交且已批改”不可行，就从分母中移除这个取值对。</p>
    <h3>三因素用异或，六因素用平衡列</h3>
    <p>三因素时取前两列的四种取值，第三列取前两列异或。六因素时每列安排三个 0 和三个 1，首行固定为 Q01，并筛选能展示至少五种课程返回结果的方案。</p>
    <h3>六因素为什么至少需要六行</h3>
    <p>若五行可行，每列的 0、1 至少各出现两次。把含三个 1 的列翻转，每列就只剩两个 1，共有 10 种候选列。相同的两列无法覆盖 01 和 10。遍历从 10 列中取 6 列的 210 种选择，没有一组能全覆盖。更少的行可以重复补到五行，同样不成立。现有六行给出了可行解。</p>
    <h3>其他模型</h3><p>至多 16 个有效输入时，从最大单对取值数量给出的下界起逐级搜索。更大集合用确定性的贪心选择，密码模型另用平衡列。每轮都按可行取值核验覆盖，不假定所有结果都最小。</p>
    <p class="desc">补测区只在网页内重新计算覆盖，保留原有测试和样本文件。</p>`,
  ),
);
on("missing", () => {
  const c = coverage,
    names = columnNames[c.mi];
  const misses = [...c.total3].filter((k) => !c.full3.has(k));
  showDetail(
    `尚缺 ${misses.length} 个三元组合`,
    `<p class="desc">右侧是能补到该组合的一条全量记录。点击编号可查看输入。</p><div class="miss-list">${misses
      .map((key) => {
        const tuple = key.split("|").map((s) => s.split("=").map(Number));
        const row = c.rows.find((r) => tuple.every(([i, v]) => r.vector[i] === v));
        return `<div><span>${tuple.map(([i, v]) => names[i] + " " + displayValue(c.mi, i, v)).join(" · ")}</span>${ref(row.id)}</div>`;
      })
      .join("")}</div>`,
  );
});
on("export-set", () => downloadCases(coverage.active, "当前组合_" + simpleNames[coverage.mi]));
on("witness-file", () =>
  exportRows("两两覆盖取值对见证", [
    ["模型", "因素一", "取值一", "因素二", "取值二", "见证用例"],
    ...data.witnesses.map((r) => [r.model, r.factor_a, r.value_a, r.factor_b, r.value_b, r.witnesses]),
  ]),
);
$("#cover").addEventListener("change", (e) => {
  const t = e.target,
    c = coverage;
  if (t.id === "coverageModel") setCover(t.value);
  if (t.classList.contains("chosen-row")) {
    if (t.checked) c.used.add(t.value);
    else c.used.delete(t.value);
  }
  if (t.id === "f1") {
    c.a = +t.value;
    if (c.a === c.b) c.b = (c.a + 1) % c.m.levels.length;
  }
  if (t.id === "f2") {
    c.b = +t.value;
    if (c.a === c.b) c.a = (c.b + 1) % c.m.levels.length;
  }
  if (t.id === "gainChoice") c.extra = t.value;
  renderCover();
  const back = t.id ? document.getElementById(t.id) : document.querySelector('input[value="' + t.value + '"]');
  back?.focus({ preventScroll: true });
});
