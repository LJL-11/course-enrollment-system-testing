const lab = { mi: 1, row: map.Q01, view: scene.available ? "cube" : "grid" };
const labTips = [
  "P01–P04 覆盖三项条件的 12 种取值对。再逐条核对 E01–E08。",
  "课程名和简介都参与关键词匹配。点击课程，查看它在六项条件上的判断。",
  "7 位与 8 位分别代表长度下界两侧。样例中的 ~ 用来补位，不计入认可的特殊字符。",
  "先登记一名学生，再用另一个用户名注册。只改变姓氏和邮箱是否与第一人相同。",
  "已选课为周一 09:00–10:00。冲突课从 09:30 开始，不冲突课从 11:00 开始。切换入口可比较同一请求。",
  "本模型中两门课均已评分。点开记录可核对手算公式，另有补充用例考查未评分、改分和退课。",
  "已批改必须已提交。未提交时禁用批改，切回未提交会同步清除批改状态。",
  "未满时只留最后一个名额。观察加入前后的人数变化和提示语。",
  "D 是执行机器的本地当天。按开始时间归属，计算从 D 日零点到 D+7 日零点之前的学习分钟数。",
  "乙课容量为 2。两门课的选课率先分别计算，再按课程等权平均。",
  "使用隔离目录，按学生数和课程数写入选课关系，再逐项核对重新加载的学号与课程。",
];
function currentModel() {
  return data.models[lab.mi];
}
function coursesActive() {
  return lab.mi <= 1;
}
function activeSample() {
  return samplesOf(currentModel()).find((s) => sameVector(s.vector, lab.row.vector));
}
function changeModel(i, first = null) {
  lab.mi = +i;
  lab.row = map[first || defaultIds[lab.mi]];
  closeModels();
  const m = currentModel(),
    names = columnNames[lab.mi];
  $("#labHeading").textContent = coursesActive() ? "课程筛选" : simpleNames[lab.mi];
  $("#modelText").textContent = ["三因素", "六因素"][lab.mi] || names.length + " 因素";
  $("#modelList").innerHTML = modelOptions()
    .map(([i, name]) =>
      act(
        "model",
        i,
        `<span>${name}</span><small>${data.models[i].selected} / ${data.models[i].valid}</small>`,
        "model-option",
        `aria-pressed="${lab.mi === i}"`,
      ),
    )
    .join("");
  $("#switches").innerHTML = names
    .map((v, i) => {
      const levels = m.levels[i];
      return `<div class="switchline"><span>${v}</span><div class="seg" role="group" aria-label="${v}" style="--count:${levels.length}">${levels.map((value) => act("level", i + ":" + value, displayValue(lab.mi, i, value), "option", `data-at="${i}" data-val="${value}"`)).join("")}</div></div>`;
    })
    .join("");
  $("#switches").classList.toggle("few", names.length < 5);
  $("#samples").classList.toggle("many", +m.selected > 6);
  $("#samples").style.setProperty("--sampleCount", Math.min(+m.selected, 6));
  $("#samples").innerHTML = samplesOf(m)
    .map((r) => {
      const preview = r.vector.map((v, j) => `<i class="bit bit-${m.levels[j].indexOf(v)}"></i>`).join("");
      const hint = r.vector.map((v, j) => names[j] + " " + displayValue(lab.mi, j, v)).join("，");
      const out = coursesActive()
        ? r.actual === "无"
          ? "无匹配"
          : r.actual.split("、").length + " 门"
        : r.status;
      return act(
        "choose",
        r.id,
        `<span class="sample-id">${r.id}</span><span class="sample-bits" aria-hidden="true">${preview}</span><span class="sample-hit">${out}</span>`,
        "sample",
        `title="${esc(hint)}" aria-label="${r.id}" data-q="${r.id}"`,
      );
    })
    .join("");
  $("#summary").innerHTML =
    `<strong>${m.selected}</strong> / ${m.valid} 条<span class="dot-sep"></span>覆盖 ${m.hit_pairs} / ${m.pairs} 个取值对`;
  $("#resultLabel").textContent = coursesActive() ? "筛选结果" : "执行对照";
  $("#labNote").innerHTML =
    `<p>${icon("info", 16)}${esc(labTips[lab.mi])}</p>${act("scope-cases", lab.mi, "本模型记录 " + icon("arrow", 16), "text-button")}`;
  $("#views").hidden = !coursesActive() || !scene.available;
  $("#lab").classList.toggle("not-filter", !coursesActive());
  setupMap();
  renderLab();
  scene.reset();
}
function setupMap() {
  const m = currentModel(),
    rows = rowsOf(m);
  const cols = { 64: 8, 32: 8, 20: 5, 16: 4, 12: 4, 8: 4, 6: 3, 4: 2 }[rows.length] || 4;
  $("#flat").style.setProperty("--cols", cols);
  $("#flat").style.setProperty("--rows", Math.ceil(rows.length / cols));
  $("#flat").classList.toggle("dense", rows.length > 20);
  const names = columnNames[lab.mi];
  $("#flat").innerHTML = rows
    .map((r) => {
      const hint = r.vector.map((v, i) => names[i] + " " + displayValue(lab.mi, i, v)).join("，");
      const failed = r.status === "失败";
      return act(
        "choose",
        r.id,
        `<span>${r.id}</span>${failed ? "<i></i>" : ""}`,
        "cell" + (r.pw === "是" ? " sampled" : "") + (failed ? " abnormal" : ""),
        `title="${esc(hint)}" aria-label="${r.id}，${r.pw === "是" ? "两两样本，" : ""}原版${r.status}"`,
      );
    })
    .join("");
}
function choose(key) {
  const r = map[key];
  if (!r || !r.vector?.length) return;
  const mi = modelIndex(r.model);
  if (mi !== lab.mi) return changeModel(mi, key);
  lab.row = r;
  renderLab();
}
function toggleLevel(str) {
  const [i, v] = str.split(":").map(Number);
  const vector = lab.row.vector.slice();
  vector[i] = v;
  if (lab.mi === 6 && i === 0 && v === 0 && vector[1]) {
    vector[1] = 0;
    toast("已切换为未提交，批改状态同步清除");
  }
  const r = rowsOf(currentModel()).find((x) => sameVector(x.vector, vector));
  if (!r) return toast("该组合不满足约束，请先提交作业");
  choose(r.id);
}
function flagsFor(c, row = lab.row) {
  const v = row.vector;
  return [
    c[1] === choices[0][v[0]],
    c[2] === v[1] + 2,
    !v[2] || c[5] > 0,
    !v[3] || c[3] === 1,
    !v[4] || c[4].includes("王"),
    !v[5] || (c[0] + c[6]).includes("基础"),
  ].slice(0, v.length);
}
function resultText(value) {
  if (lab.mi !== 4) return esc(value);
  const at = value.indexOf("人数");
  if (at < 0) return esc(value);
  const msg = value.slice(0, at),
    action = msg.includes("Successfully")
      ? "允许选课"
      : msg.includes("Schedule conflict")
        ? "拒绝，时间冲突"
        : msg.includes("Already enrolled")
          ? "拒绝，重复选课"
          : "拒绝选课";
  return '<span title="' + esc(value) + '">' + action + " · " + esc(value.slice(at)) + "</span>";
}
function renderLab() {
  const m = currentModel(),
    r = lab.row,
    sample = activeSample(),
    v = r.vector;
  const active = r.factors["全量编号"] || r.id;
  $$("#switches .option").forEach((b) => {
    const i = +b.dataset.at,
      level = +b.dataset.val;
    b.setAttribute("aria-pressed", String(v[i] === level));
    b.disabled = lab.mi === 6 && i === 1 && !v[0] && level === 1;
    b.title = b.disabled ? "请先将已提交设为是" : "";
  });
  $$("#samples button").forEach((b) => b.setAttribute("aria-pressed", String(b.dataset.q === sample?.id)));
  $$("#flat button").forEach((b) => b.setAttribute("aria-pressed", String(b.dataset.value === active)));
  const cube = lab.view === "cube" && coursesActive() && scene.available;
  $("#cube").hidden = !cube;
  $("#flat").hidden = cube;
  $$("#views button").forEach((b) => b.setAttribute("aria-pressed", String(b.dataset.value === lab.view)));
  $("#rowId").innerHTML =
    `<strong>${active}</strong>${sample && sample.id !== active ? `<span>/</span><strong>${sample.id}</strong>` : ""}`;
  $("#conditionFoot").innerHTML = coursesActive()
    ? `<span>二进制编码</span><code id="bits">${v.map((bit) => `<b class="v${bit}">${bit}</b>`).join("")}</code>`
    : `<span>有效组合</span><b>${m.valid} / ${m.raw} 种</b>`;
  $("#legend").innerHTML =
    `<span><i class="active"></i>当前</span><span><i class="sampled"></i>两两样本</span><span><i></i>其余组合</span>${m.failed ? '<span><i class="bad"></i>原版失败</span>' : ""}${cube ? '<span class="drag-tip">' + icon("turn", 15) + "拖动旋转</span>" : ""}`;
  if (cube) {
    $("#cube").setAttribute(
      "aria-label",
      `组合方阵，当前 ${active}。左右键切换用例，上下键旋转，回车查看详情。可选平铺浏览全部格子。`,
    );
    scene.update();
  }
  if (coursesActive()) {
    const names = r.actual === "无" ? [] : r.actual.split("、");
    $("#outTitle").innerHTML = `<strong>${names.length}</strong> / 5 门命中`;
    $("#catalog").innerHTML = catalog
      .map((c, i) => {
        const yes = names.includes(c[0]),
          flags = flagsFor(c);
        const reason = ["专业不符", "学分不符", "已满员", "级别不符", "教师不符", "无关键词"][
          flags.indexOf(false)
        ];
        return act(
          "course",
          i,
          `<span class="book-icon">${icon(c[7], 22)}</span><span class="course-name"><b>${c[0]}</b><small>${c[1]} · ${c[2]} 学分 · 余 ${c[5]} 席</small></span><span class="course-status">${yes ? icon("check", 16) + "命中" : reason || "未返回"}</span>${icon("right", 14)}`,
          "course" + (yes ? " hit" : ""),
          `title="${c[4]}，${c[3]} 级，${c[6]}"`,
        );
      })
      .join("");
    $("#outFoot").innerHTML =
      `<span class="status ${r.status === "通过" ? "pass" : "fail"}">${icon(r.status === "通过" ? "ok" : "warning", 16)}${r.status === "通过" ? "实测与预期一致" : "与预期不符"}</span>${ref(r.id, "text-button", "记录 " + r.id + icon("right", 15))}`;
  } else {
    $("#outTitle").innerHTML = status(r.status);
    $("#catalog").innerHTML = `<div class="small-compare">
           <p class="data-caption">测试预期</p><p>${resultText(r.expected)}</p>
           <p class="data-caption">原版返回</p><p class="${r.status === "失败" ? "fail" : ""}">${resultText(r.actual)}</p>
           <p class="data-caption">修复版返回</p><p class="pass">${resultText(r.fixed)}</p></div>`;
    $("#outFoot").innerHTML =
      `<div>${r.bug ? "关联问题 " + bugRef(r.bug) : "修复版 " + status(r.retest)}</div>${ref(r.id, "text-button", "详情 " + r.id + icon("right", 15))}`;
  }
  $("#briefResult").textContent = coursesActive()
    ? "命中结果 · " + (r.actual === "无" ? "无匹配" : r.actual)
    : "原版" + r.status + " · " + r.id;
  $("#labRun span").textContent = (live ? "现场重跑 " : "执行对照 ") + r.id;
}
on("to-result", () =>
  $(".answers").scrollIntoView({ block: "start", behavior: reduced.matches ? "instant" : "smooth" }),
);
on("choose", choose);
on("level", toggleLevel);
on("model", (i) => {
  changeModel(+i);
  $("#modelChoose").focus();
});
on("view", (v) => {
  lab.view = v;
  renderLab();
});
on("reset", () => {
  choose(defaultIds[lab.mi]);
  scene.reset();
});
on("menu", () => {
  const p = $("#modelList");
  p.hidden = !p.hidden;
  $("#modelChoose").setAttribute("aria-expanded", String(!p.hidden));
  if (!p.hidden) p.querySelector('[aria-pressed="true"]')?.focus({ preventScroll: true });
});
function closeModels() {
  $("#modelList").hidden = true;
  $("#modelChoose").setAttribute("aria-expanded", "false");
}
on("course", (i) => {
  const c = catalog[+i],
    r = lab.row,
    flags = flagsFor(c);
  const actual = [c[1], c[2] + " 学分", c[5] + " 席", c[3] + " 级", c[4], c[0] + " · " + c[6]];
  const hit = r.actual.split("、").includes(c[0]);
  const attribute = (j) => {
    const text = esc(actual[j]);
    return j === 5 && r.vector[5] ? text.replaceAll("基础", "<mark>基础</mark>") : text;
  };
  showDetail(
    esc(c[0]) + "　" + (hit ? "命中" : "未命中"),
    `
        <p class="desc">${esc(c[6])}。教师${c[4]}，${c[3]} 级，容量 2 人。</p>
        <table class="table flag-table"><thead><tr><th>因素</th><th>要求</th><th>课程属性</th><th>判定</th></tr></thead>
        <tbody>${flags.map((v, j) => `<tr><td>${columnNames[lab.mi][j]}</td><td>${displayValue(lab.mi, j, r.vector[j])}</td><td>${attribute(j)}</td><td class="${v ? "pass" : "fail"}">${v ? "符合" : "排除"}</td></tr>`).join("")}</tbody></table>
        <p class="section-text">课程需满足所有启用的条件。列表按因素顺序显示第一项不符的原因。</p>
        <div class="actions-row">${ref(r.id, "button primary", "查看 " + r.id + " 的执行对照")}</div>`,
  );
});
on("cube-help", () => {
  const m = currentModel();
  const desc =
    lab.mi === 1
      ? "每个格子对应一条 F 记录。将六位二进制编码两两分组，分别作为三个方向的坐标。00、01、10、11 对应 0、1、2、3。三个方向各有 4 个位置，共 64 种输入。"
      : lab.mi === 0
        ? "三项条件分别对应三个方向，每个方向有 0 和 1 两个位置，共 8 种输入。"
        : "每格是一条满足约束的输入，按用例编号排列。点击格子，左侧输入和右侧输出会同步更新。";
  showDetail(
    "如何阅读组合图",
    `<p>${desc}</p>${coursesActive() ? "<p>拖动可旋转，按 Home 恢复视角。样本与当前格会透过前排显示。切至平铺可精确选中内部格子。</p>" : ""}<p>金色标出当前选择，银灰色标出其余样本。共有 ${m.selected} 条两两覆盖样本，它们都属于全量组合。红点表示该输入在原版执行时失败。</p>${act("flat-now", "", "切到平铺", "button primary")}`,
  );
});
on("flat-now", () => {
  closeDetail();
  lab.view = "grid";
  renderLab();
});
on("lab-run", () => {
  const id = lab.row.id;
  openRecord(id);
  if (live) runRecord(id);
});
