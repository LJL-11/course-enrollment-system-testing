const $ = (selector) => document.querySelector(selector);
const $$ = (selector) => [...document.querySelectorAll(selector)];
const data = JSON.parse($("#snapshots").textContent);
const esc = (text) =>
  String(text ?? "").replace(
    /[&<>"']/g,
    (x) => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" })[x],
  );
const num = (n) => n.toString().padStart(2, "0");
const pct = (a, b) =>
  b
    ? ((100 * a) / b).toFixed((100000 * a) % b === 0 && (10000 * a) % b !== 0 ? 3 : 2).replace(/\.?0+$/, "") + "%"
    : "—";
const reduced = matchMedia("(prefers-reduced-motion: reduce)");
const has = (path) => data.extras.includes(path) || data.links.includes(path);
const members = Object.fromEntries(data.members.map((r) => [r.n, r]));
const modelIndex = (name) => data.models.findIndex((m) => m.model === name);
const samplesOf = (m) => m.ids.split(" ").map((id) => map[id]);
const rowsOf = (m) => data.cases.filter((x) => x.model === m.model && x.group !== "两两抽样");
const problemMap = Object.fromEntries(data.issues.map((x) => [x.id, x]));
const records = [...data.cases, ...data.extra];
const map = Object.fromEntries(records.map((r) => [r.id, r]));
const all = data.tests.map((t) => {
  const r = map[t.id];
  if (r) return Object.assign(r, { short: t.short, module: t.module, unit: !r.vector });
  const suffix = t.method.match(/\[(\d+)]$/);
  const title = t.label + (suffix ? " · 第 " + suffix[1] + " 组" : "");
  const custom = t.suite === "MainTest" || t.suite === "AuthenticationServiceTest";
  return {
    id: t.id,
    short: t.short,
    module: t.module,
    req: "R" + t.module,
    model: title,
    owner: members[t.module].name,
    group: custom ? "原有 JUnit" : "补充 JUnit",
    unit: true,
    expected: t.label,
    action: title,
    inputs: t.method,
    factors: {},
    file: t.suite + ".java",
    actual: t.observation || "断言" + t.status,
    fixed: t.after || "断言" + t.fixed,
    status: t.status,
    retest: t.fixed,
    suite: t.suite,
    method: t.method,
    pw: "不适用",
    bug: t.issue,
  };
});
const lookup = Object.fromEntries(all.map((r) => [r.short, r]));
const indexOfId = Object.fromEntries(all.map((r) => [r.id, r]));
const paths = {
  zoom: "M7 10h6m-3-3v6M17 10a7 7 0 1 1-14 0 7 7 0 1 1 14 0Zm-2 5 6 6",
  shrinkView: "M7 10h6m4 0a7 7 0 1 1-14 0 7 7 0 1 1 14 0Zm-2 5 6 6",
  moon: "M20.9 13.6A9.2 9.2 0 0 1 10.4 3.1a9.1 9.1 0 1 0 10.5 10.5Z",
  sun: "M16.4 12a4.4 4.4 0 1 1-8.8 0 4.4 4.4 0 0 1 8.8 0ZM12 2v2m0 16v2M2 12h2m16 0h2M5 5l1.4 1.4m11.2 11.2L19 19M5 19l1.4-1.4M17.6 6.4 19 5",
  archive: "M4 9v11h16V9M3 4h18v5H3ZM10 13h4",
  help: "M9 9a3.1 3.1 0 1 1 5.2 2.3C13 12.4 12 12.5 12 14M12 17h.01M22 12a10 10 0 1 1-20 0 10 10 0 0 1 20 0Z",
  full: "M8 3H3v5M16 3h5v5M8 21H3v-5M16 21h5v-5",
  shrink: "M3 8h5V3M21 8h-5V3M3 16h5v5M21 16h-5v5",
  left: "m14.5 6-6 6 6 6",
  right: "m9 6 6 6-6 6",
  down: "m6 9 6 6 6-6",
  arrow: "M3 12h17m-6-6 6 6-6 6",
  diagonal: "M6 18 18 6M7 6h11v11",
  presentation: "M3 4h18v13H3zM12 17v4M9 21h6M10 8l5 2.5-5 2.5Z",
  play: "M7 4.5v15l12-7.5Z",
  reset: "M3 4v6h6M3 10a9 9 0 1 1 2.5 8",
  cube: "m12 2 9 5v10l-9 5-9-5V7ZM3 7l9 5 9-5M12 12v10",
  grid: "M3 3h7v7H3ZM14 3h7v7h-7ZM3 14h7v7H3ZM14 14h7v7h-7Z",
  check: "m4.5 12 5 5L20 6.5",
  x: "m6 6 12 12M6 18 18 6",
  ok: "M21.5 12a9.5 9.5 0 1 1-19 0 9.5 9.5 0 1 1 19 0ZM8 12l3 3 5-6",
  warning: "M12 8v5M12 17h.01M12 2 1.5 21h21Z",
  search: "M17.5 10a7.5 7.5 0 1 1-15 0 7.5 7.5 0 1 1 15 0ZM15.5 15.5 21 21",
  download: "M12 3v12m-5-5 5 5 5-5M4 16v5h16v-5",
  link: "M10 13a5 5 0 0 0 7 .1l3-3a4.8 4.8 0 0 0-7-7l-1.8 1.8M14 11a5 5 0 0 0-7-.1l-3 3a4.8 4.8 0 0 0 7 7l1.8-1.8",
  live: "M4.5 5.5a10 10 0 0 0 0 13M8.5 8.5a5 5 0 0 0 0 7M15.5 8.5a5 5 0 0 1 0 7M19.5 5.5a10 10 0 0 1 0 13M13 12a1 1 0 1 1-2 0 1 1 0 1 1 2 0Z",
  code: "m8 6-6 6 6 6m8-12 6 6-6 6M14 4l-4 16",
  computer: "M2.5 4.5h19V17h-19zM8 20h8M12 17v3M6 9l2 2-2 2M11 13h4",
  layers: "m12 2 10 5-10 5L2 7ZM2 12l10 5 10-5M2 17l10 5 10-5",
  graph:
    "m7 7 4.5 9m1-10L7 7m7-1 2 8m-3 2 3-2M7 7a2.3 2.3 0 1 1-4.6 0A2.3 2.3 0 1 1 7 7ZM17 4.5a2.3 2.3 0 1 1-4.6 0 2.3 2.3 0 1 1 4.6 0ZM14.5 18a2.5 2.5 0 1 1-5 0 2.5 2.5 0 1 1 5 0Zm7-4a2.3 2.3 0 1 1-4.6 0 2.3 2.3 0 1 1 4.6 0Z",
  curve: "M5 3v17h16M2 16q5-17 11-3t9-9",
  hash: "M5 8h16M3 16h16M10 3 7 21M17 3l-3 18",
  list: "M9 5h12M9 12h12M9 19h12M3 5h.5M3 12h.5M3 19h.5",
  info: "M12 11v6M12 7h.01M21.5 12a9.5 9.5 0 1 1-19 0 9.5 9.5 0 1 1 19 0Z",
  clock: "M12 6v6l3.5 2M21.5 12a9.5 9.5 0 1 1-19 0 9.5 9.5 0 1 1 19 0Z",
  file: "M5 3h9l5 5v13H5ZM13 3v6h6M9 13h6M9 17h6",
  plus: "M12 4v16M4 12h16",
  minus: "M4 12h16",
  sort: "M8 20V4L4 8m12-4v16l4-4",
  sliders: "M3 7h4m4 0h10M3 17h10m4 0h4M7 5h4v4H7ZM13 15h4v4h-4Z",
  print: "M6 8V3h12v5M6 17H3V9h18v8h-3M6 14h12v7H6ZM17 11h.01",
  turn: "M2 12c0-3 5-6 11-6 5 0 9 2 9 6s-5 6-10 6H5m4-4-4 4 4 4",
  copy: "M8 8h12v13H8zM4 15V3h11",
};
function icon(name, size = 18) {
  return `<svg aria-hidden="true" class="icon" width="${size}" height="${size}" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"><path d="${paths[name] || paths.info}"/></svg>`;
}
$$("[data-icon]").forEach((i) => (i.outerHTML = icon(i.dataset.icon)));
function act(action, value, body, cls = "text-button", attr = "") {
  return `<button type="button" class="${cls}" data-action="${action}" data-value="${esc(value)}" ${attr}>${body}</button>`;
}
function ref(id, cls = "key-link", body = esc(id)) {
  return act("case", id, body, cls);
}
function bugRef(id) {
  return act("bug", id, esc(id), "key-link fail");
}
function status(s) {
  const ok = s === "通过";
  return `<span class="status ${ok ? "pass" : "fail"}">${icon(ok ? "ok" : "x", 15)}${esc(s)}</span>`;
}
function link(file, label, cls = "external", ico = "diagonal") {
  if (!has(file)) return "";
  return `<a class="${cls}" target="_blank" rel="noopener" href="${esc(encodeURI(file))}">${esc(label)}${icon(ico, 15)}</a>`;
}
function opts(rows, value) {
  return rows
    .map(
      ([v, n]) => `<option value="${esc(v)}" ${String(value) === String(v) ? "selected" : ""}>${esc(n)}</option>`,
    )
    .join("");
}
function select(id, label, rows, value) {
  return `<label class="select"><select aria-label="${esc(label)}" id="${id}">${opts(rows, value)}</select>${icon("down", 15)}</label>`;
}
function toast(text) {
  const el = $("#notice");
  el.textContent = text;
  el.hidden = false;
  clearTimeout(toast.timer);
  toast.timer = setTimeout(() => (el.hidden = true), 3200);
}
function exportRows(name, rows) {
  const field = (value) => {
    // A CSV opened in a spreadsheet should never interpret a fixture as a formula.
    let s = String(value ?? "");
    if (/^[\s]*[=+\-@]/.test(s)) s = "'" + s;
    return '"' + s.replace(/"/g, '""') + '"';
  };
  const body = rows.map((r) => r.map(field).join(",")).join("\r\n");
  const uri = URL.createObjectURL(new Blob(["\ufeff" + body + "\r\n"], { type: "text/csv;charset=utf-8" }));
  const a = document.createElement("a");
  a.download = name + ".csv";
  a.href = uri;
  a.click();
  setTimeout(() => URL.revokeObjectURL(uri), 2000);
}
const actions = new Map();
function on(name, fn) {
  actions.set(name, fn);
}
document.addEventListener("click", (event) => {
  const b = event.target.closest("[data-action]");
  if (b && !b.disabled && actions.has(b.dataset.action)) {
    event.preventDefault();
    actions.get(b.dataset.action)(b.dataset.value, b, event);
  }
  if (!event.target.closest(".choose-model")) closeModels();
});
let live = null,
  page = "lab",
  tour = -1;
const dialog = $("#detail");
let trail = [];
function showDetail(title, html, push = true) {
  if (!dialog.open) trail = [];
  if (dialog.open && push)
    trail.push({
      title: $("#caption").innerHTML,
      html: $("#detailBody").innerHTML,
      y: $("#detailBody").scrollTop,
    });
  $("#goBack").hidden = !trail.length;
  $("#caption").innerHTML = title;
  $("#detailBody").innerHTML = html;
  $("#detailBody").scrollTop = 0;
  if (!dialog.open) dialog.showModal();
  document.body.classList.add("dialog-open");
  dialog.querySelector(".close").focus({ preventScroll: true });
}
function closeDetail() {
  if (dialog.open) dialog.close();
}
on("close", closeDetail);
on("back", () => {
  const last = trail.pop();
  if (!last) return closeDetail();
  showDetail(last.title, last.html, false);
  $("#detailBody").scrollTop = last.y;
  syncRunState();
});
dialog.addEventListener("close", () => {
  document.body.classList.remove("dialog-open");
  trail = [];
});
dialog.addEventListener("click", (e) => {
  if (e.target !== dialog) return;
  const r = dialog.getBoundingClientRect();
  if (e.clientX < r.left || e.clientX > r.right || e.clientY < r.top || e.clientY > r.bottom) closeDetail();
});
const columnNames = [
  ["专业", "学分", "余位"],
  ["专业", "学分", "余位", "级别", "教师", "关键词"],
  ["长度", "大写字母", "小写字母", "数字", "特殊字符"],
  ["同姓", "同邮箱"],
  ["入口", "满员", "重复", "冲突"],
  ["甲课学分", "甲课成绩", "乙课学分", "乙课成绩"],
  ["已提交", "已批改", "已过期", "已考试"],
  ["容量", "满员"],
  ["开始日期", "开始时间", "时长"],
  ["甲课容量", "甲课占用", "乙课满员"],
  ["学生人数", "每人选课", "标识"],
];
const defaultIds = ["P01", "Q01", "PW32", "ID02", "EN02", "GP05", "AS10", "CP05", "WK07", "RP09", "DP01"];
const simpleNames = [
  "课程筛选 · 三因素",
  "课程筛选 · 六因素",
  "密码规则",
  "注册查重",
  "选课冲突",
  "加权绩点",
  "作业进度",
  "课程容量",
  "学习计划",
  "统计报表",
  "选课数据存取",
];
const choices = [
  ["计算机", "数学"],
  ["2 学分", "3 学分"],
  ["不限", "仅有余位"],
  ["不限", "一级"],
  ["不限", "含“王”"],
  ["不限", "含“基础”"],
];
const catalog = [
  ["软件测试", "计算机", 3, 1, "王宁", 1, "基础知识与测试方法", "computer"],
  ["操作系统", "计算机", 3, 2, "陈林", 0, "进程与存储", "layers"],
  ["离散数学", "计算机", 2, 1, "王宁", 0, "命题逻辑与图论", "graph"],
  ["数学分析", "数学", 3, 2, "陈林", 0, "函数与极限", "curve"],
  ["数论基础", "数学", 2, 1, "李晨", 2, "整数与同余", "hash"],
];
function displayValue(mi, col, v) {
  v = +v;
  if (mi <= 1) return choices[col][v];
  if (mi === 2 && !col) return v + " 位";
  if (mi === 2 && col) return ["无", "有"][v];
  if (mi === 4 && !col) return ["学生菜单", "门户"][v];
  if (mi === 5) return v + (col % 2 ? " 分" : " 学分");
  if (mi === 7 && !col) return v + " 人";
  if (mi === 8) return [v === 0 ? "D" : v > 0 ? "D+" + v : "D−" + -v, v ? "00:00" : "12:00", v + " 分钟"][col];
  if (mi === 9 && col === 0) return v + " 人";
  if (mi === 9 && col === 1) return ["0%", "50%", "100%"][v];
  if (mi === 10) return [v + " 人", v + " 门", v ? "中文" : "ASCII"][col];
  return ["否", "是"][v];
}
function sameVector(a, b) {
  return a.length === b.length && a.every((v, i) => v === b[i]);
}
const cleanName = (i) => simpleNames[i];
function modelOptions() {
  return [1, 0, 4, 2, 3, 5, 6, 7, 8, 9, 10].map((i) => [i, cleanName(i)]);
}
function groupActs(mi) {
  const m = data.models[mi];
  return m.ids
    .split(" ")
    .map((k) => ref(k))
    .join("");
}
