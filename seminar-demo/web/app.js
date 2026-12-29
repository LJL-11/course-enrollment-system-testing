const titles = { lab: "组合实验", cover: "覆盖分析", cases: "用例库", bugs: "缺陷复测", team: "分工与证据" };
function route() {
  const [section, sub] = location.hash.slice(1).split("/");
  if (section === "content") return;
  page = Object.hasOwn(titles, section) ? section : "lab";
  closeModels();
  closeDetail();
  $$(".page").forEach((el) => (el.hidden = el.id !== page));
  $$("#nav a").forEach((link) => {
    if (link.getAttribute("href") === "#" + page) link.setAttribute("aria-current", "page");
    else link.removeAttribute("aria-current");
  });
  document.title = titles[page] + " · 在线选课系统组合测试";
  scene.setVisible(page === "lab");
  if (page === "lab") {
    if (sub && map[sub]?.vector?.length) choose(sub);
    renderLab();
  }
  if (page === "cover") renderCover();
  if (page === "cases") {
    if (sub && lookup[sub]) query = { ...qDefault(), text: sub };
    if (sub === "study" || additions.has(sub)) renderStudy();
    else renderCases();
  }
  if (page === "bugs") {
    if (sub && problemMap[sub]) {
      currentBug = sub;
      issueFilter = "all";
      issueOwner = "";
    }
    renderBugs();
  }
  if (page === "team") {
    if (sub && members[sub]) teamMember = sub;
    renderTeam();
  }
  window.scrollTo({ top: 0, left: 0, behavior: "instant" });
  if (page === "cases" && sub && lookup[sub]) openRecord(sub);
  if (page === "cases" && additions.has(sub)) openStudyRecord(sub);
}
function go(section) {
  if (location.hash !== "#" + section) history.pushState(null, "", "#" + section);
  route();
}
window.addEventListener("hashchange", () => {
  endTour();
  route();
});
$$("#nav a,.brand").forEach((a) =>
  a.addEventListener("click", (e) => {
    if (e.ctrlKey || e.metaKey || e.altKey || e.shiftKey) return;
    e.preventDefault();
    endTour();
    go(a.hash.slice(1));
  }),
);
async function detectLive() {
  if (!["127.0.0.1", "localhost"].includes(location.hostname) || location.protocol !== "http:") return;
  try {
    const res = await fetch("/api/info", { cache: "no-store" });
    const info = await res.json();
    if (!res.ok || info.version !== 1 || info.tests !== all.length || info.mainTests !== study.tests) return;
    live = info;
    $("#mode").classList.add("connected");
    $("#mode").innerHTML = icon("live") + `<span id="modeLabel">Java 已连接</span>`;
    renderLab();
    if ($("#runOutput") && dialog.open) {
      const key = $("#runOutput").dataset.key;
      const flag = $('#detailBody [data-action="info"]');
      if (flag) flag.outerHTML = runControl(key);
    }
  } catch {
    /* Local execution is optional. The snapshot always stays usable. */
  }
}
on("info", () =>
  showDetail(
    live ? "本机 Java 已连接" : "正在查阅离线记录",
    live
      ? `<p>本机 Java ${esc(live.java)} 可重跑 ${live.mainTests} 个测试编号。课堂对照的 ${live.tests} 项分别执行原版和修复版，新增 ${additions.size} 项仅运行主分支。每次执行均使用独立的临时目录。</p>
    <p>页面中的初始数字来自已存档的报告。新执行的值在用例详情中单独显示。关闭启动窗口即可停止服务。</p>`
      : `<p>当前页面可离线切换条件、计算覆盖、检索记录、查看问题并导出明细。课程命中结果来自 Java 接口的执行快照。</p>
    <h3>需要现场执行时</h3><ol><li>将交付包完整解压，并确认电脑可使用 Java 17 或 21。</li>
    <li>Windows 双击同目录的 <code>00_现场运行.cmd</code>。macOS 或 Linux 运行 <code>sh 00_现场运行.sh</code>。</li>
    <li>在本机页面选择用例，点击“现场重跑两版”或“重跑主分支”。服务仅监听本机地址，关闭启动窗口即停止。</li></ol>
    <p class="desc">若只拷贝本页，实验与数据仍可用。打开外部报告需要保留相邻目录。</p>`,
  ),
);
// The choice belongs to this presentation. Reloading a scene link restores its intended colors.
function applyTheme(theme) {
  const ink = theme === "ink";
  const button = $("#theme");
  document.documentElement.dataset.theme = theme;
  const background = getComputedStyle(document.documentElement).getPropertyValue("--bg").trim();
  $('meta[name="theme-color"]').content = background;
  button.innerHTML = icon(ink ? "sun" : "moon");
  button.title = (ink ? "切换至暖白宣纸" : "切换至石墨黑金") + " (T)";
  button.setAttribute("aria-label", button.title);
  scene.recolor(theme);
}
function toggleTheme() {
  applyTheme(document.documentElement.dataset.theme === "ink" ? "paper" : "ink");
}
on("theme", toggleTheme);
applyTheme(document.documentElement.dataset.theme);

// Keep the same controls, selected sample and live run when enlarged for projection.
function setProjection(enabled) {
  document.body.classList.toggle("projecting", enabled);
  const title = enabled ? "退出放大" : "投影放大";
  $$(".project-toggle").forEach((b) => {
    b.title = title + " (P)";
    b.setAttribute("aria-label", title);
    b.setAttribute("aria-pressed", String(enabled));
    b.innerHTML = icon(enabled ? "shrinkView" : "zoom") + (b.classList.contains("square") ? "" : `<span>${title}</span>`);
  });
  if (dialog.open) $("#detailBody").scrollTop = 0;
  else if (page === "lab") window.scrollTo(0, 0);
}
on("project", () => setProjection(!document.body.classList.contains("projecting")));
function full() {
  const op = document.fullscreenElement
    ? document.exitFullscreen?.()
    : document.documentElement.requestFullscreen?.();
  if (!op) toast("此浏览器不支持页面全屏，可使用浏览器的全屏功能");
  else op.catch(() => toast("浏览器未允许全屏，请按 F11"));
}
on("full", full);
document.addEventListener("fullscreenchange", () => {
  const b = $("#fullscreen");
  b.innerHTML = icon(document.fullscreenElement ? "shrink" : "full");
  b.title = document.fullscreenElement ? "退出全屏 (F)" : "全屏 (F)";
  b.setAttribute("aria-label", b.title);
});
const tourSteps = [
  [
    "从 64 种输入中选 6 条",
    "Q01 只限制专业和学分，软件测试和操作系统都命中。",
    () => {
      changeModel(1, "Q01");
      go("lab");
    },
  ],
  [
    "逐项缩小结果",
    "Q06 要求余位、教师含王、关键词含基础。软件测试的简介满足关键词。",
    () => {
      changeModel(1, "Q06");
      go("lab");
    },
  ],
  [
    "验证空结果",
    "F09 只看有余位的计算机 2 学分课程。离散数学已满员，结果为空。",
    () => {
      changeModel(1, "F09");
      go("lab");
    },
  ],
  [
    "任意两列都有见证",
    "切换列对，查看四种取值组合。取消一条样本可以检查覆盖损失。",
    () => {
      setCover(1);
      go("cover");
    },
  ],
  [
    "补充四条高阶用例",
    "二元覆盖保持 60/60，三元覆盖从 110/160 提升至 150/160。点开筛选分支覆盖，可查看边界用例。",
    () => {
      setCover(1);
      useFilterPlan();
      go("cover");
    },
  ],
  [
    "找出漏检的冲突",
    "EN02 仍有空位、未重复但时间冲突。原版学生菜单错误地增加了人数。",
    () => {
      changeModel(4, "EN02");
      go("lab");
    },
  ],
  [
    "只切换入口",
    "EN10 从门户提交相同条件，原版便会拒绝。",
    () => {
      changeModel(4, "EN10");
      go("lab");
    },
  ],
  [
    "定位并复测",
    "B08 的统一冲突校验使原版错误的 EN02 正确拒绝选课。点击编号可以重跑。",
    () => {
      issueFilter = "all";
      issueOwner = "";
      currentBug = "B08";
      go("bugs");
    },
  ],
  [
    "核对小组证据",
    "课堂对照保留原版 42 项失败和修复版 365 项通过。主分支新增 20 项，385 项全部通过。",
    () => {
      go("team");
      $("#reports").scrollIntoView({ block: "start" });
    },
  ],
];
function startTour(i) {
  if (i >= tourSteps.length) {
    endTour();
    return toast("演示已结束");
  }
  tour = Math.max(0, i);
  const [title, desc, step] = tourSteps[tour];
  step();
  const bar = $("#tourbar");
  bar.innerHTML = `<div class="tour-inner frame"><span class="numeric">${num(tour + 1)} / ${num(tourSteps.length)}</span>
      <div><b>${title}</b><p>${desc}</p></div><div class="controls">
      ${act("prev-tour", "", icon("left"), "square", 'aria-label="上一步" ' + (tour === 0 ? "disabled" : ""))}
      ${act("next-tour", "", (tour === tourSteps.length - 1 ? "结束" : "下一步") + icon("right", 15), "button primary")}
      ${act("end-tour", "", icon("x"), "square", 'aria-label="结束演示"')}</div></div>`;
  bar.hidden = false;
  document.body.classList.add("tour-mode");
}
function endTour() {
  tour = -1;
  $("#tourbar").hidden = true;
  document.body.classList.remove("tour-mode");
}
on("tour", () => startTour(0));
on("prev-tour", () => startTour(tour - 1));
on("next-tour", () => startTour(tour + 1));
on("end-tour", endTour);
on("guide", () =>
  showDetail(
    "课堂演示与操作",
    `<p>从课程筛选出发，验证取值对，检查三因素缺口，再复现选课冲突并打开证据。</p>
  <div class="tour-steps">${tourSteps.map(([name], i) => act("tour-at", i, "<code>" + num(i + 1) + "</code>" + name + icon("right", 16), "step")).join("")}</div>
  <div class="shortcuts"><p><kbd>F</kbd> 全屏　<kbd>P</kbd> 投影放大　<kbd>T</kbd> 切换暖白与黑金　<kbd>H</kbd> 打开此页　<kbd>Esc</kbd> 退出演示或关闭详情</p>
  <p><kbd>←</kbd> <kbd>→</kbd> 切换样本或演示步骤　<kbd>1</kbd>–<kbd>6</kbd> 定位样本</p></div>`,
  ),
);
on("tour-at", (n) => {
  closeDetail();
  startTour(+n);
});
document.addEventListener("keydown", (e) => {
  if (e.altKey || e.ctrlKey || e.metaKey || e.isComposing) return;
  const typing = /INPUT|SELECT|TEXTAREA/.test(e.target.tagName) || e.target.isContentEditable;
  if (!typing && !e.repeat && e.key.toLowerCase() === "t") return toggleTheme();
  if (!typing && !e.repeat && e.key.toLowerCase() === "p" && (dialog.open || page === "lab")) {
    return actions.get("project")();
  }
  if (dialog.open) return;
  if (e.key === "Escape") {
    if (!$("#modelList").hidden) {
      closeModels();
      $("#modelChoose").focus();
      return;
    }
    if (tour >= 0) endTour();
    else if (page === "lab" && document.body.classList.contains("projecting")) setProjection(false);
    return;
  }
  if (typing) return;
  if (!$("#modelList").hidden && ["ArrowUp", "ArrowDown"].includes(e.key)) {
    e.preventDefault();
    const rows = $$(".model-option");
    const at = rows.indexOf(document.activeElement);
    rows[(at + (e.key === "ArrowUp" ? -1 : 1) + rows.length) % rows.length].focus();
    return;
  }
  if (e.key.toLowerCase() === "f" && !e.repeat) return full();
  if (e.key.toLowerCase() === "h") return actions.get("guide")();
  if (e.key === "ArrowRight" || e.key === "ArrowLeft") {
    const d = e.key === "ArrowRight" ? 1 : -1;
    if (tour >= 0) {
      e.preventDefault();
      startTour(tour + d);
      return;
    }
    if (page === "lab") {
      e.preventDefault();
      const list = samplesOf(currentModel()),
        i = list.indexOf(activeSample());
      choose(list[i < 0 ? 0 : (i + list.length + d) % list.length].id);
    }
  }
  if (page === "lab" && /^[1-9]$/.test(e.key)) {
    const r = samplesOf(currentModel())[+e.key - 1];
    if (r) choose(r.id);
  }
});
changeModel(1);
route();
if (new URLSearchParams(location.search).get("project") === "1") setProjection(true);
detectLive();
