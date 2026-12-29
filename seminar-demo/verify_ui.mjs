import { createRequire } from "node:module";
const { chromium } = createRequire(import.meta.url)("playwright");
import { pathToFileURL } from "node:url";
import path from "node:path";
import fs from "node:fs/promises";
import assert from "node:assert/strict";
import { spawn } from "node:child_process";
import { once } from "node:events";
import { createInterface } from "node:readline";
if (!process.argv[2]) throw new Error("Usage: node verify_ui.mjs <classroom folder>");
const O = path.resolve(process.argv[2]);
const hub = pathToFileURL(path.join(O, "00_组合测试查阅.html")).href;
const browser = await chromium.launch({
  executablePath: process.env.TEST_CHROME || undefined,
  headless: true,
  args: ["--disable-background-networking", "--disable-extensions", "--disable-sync", "--no-first-run"],
});
const context = await browser.newContext({
  viewport: { width: 1440, height: 900 },
  deviceScaleFactor: 1,
  locale: "zh-CN",
  reducedMotion: "reduce",
  acceptDownloads: true,
});
const page = await context.newPage(),
  err = [],
  network = [];
page.setDefaultTimeout(5000);
page.on("pageerror", (e) => {
  console.log("ERROR", e);
  err.push(e.message);
});
page.on("console", (x) => {
  if (x.type() === "error") err.push(x.text());
});
page.on("request", (r) => {
  if (!["file:", "data:", "blob:"].includes(new URL(r.url()).protocol) && !r.url().includes("127.0.0.1"))
    network.push(r.url());
});
const wait = (ms) => page.waitForTimeout(ms);
const click = async (s) => page.locator(s).first().click();
const nav = async (s) => click('#nav a[href="#' + s + '"]');
const end = async () => {
  await browser.close();
  assert.deepEqual(err, []);
  assert.deepEqual(network, []);
};
const settle = async () => {
  await page.evaluate(() => document.fonts.ready);
  await wait(130);
};
const open = async (h = hub) => {
  await page.goto(h);
  await settle();
};

const listen = async (out = O) => {
  const proc = spawn("java", ["-Dfile.encoding=UTF-8", "-jar", "runtime/seminar.jar", "--no-browser"], {
    cwd: out,
    windowsHide: true,
    stdio: ["ignore", "pipe", "pipe"],
  });
  const lines = createInterface({ input: proc.stdout });
  proc.stderr.on("data", (b) => console.error(b.toString()));
  try {
    for await (const l of lines) {
      const match = l.match(/http:\/\/127\.0\.0\.1:\d+\//);
      if (match) return { server: proc, url: match[0] };
    }
  } catch (e) {
    proc.kill();
    throw e;
  }
  throw new Error("no URL");
};
async function checkPresentation() {
  // Open the same two links as the classroom guide. Changing the view cannot reset a sample.
  await page.setViewportSize({ width: 1280, height: 800 });
  await open(hub + "?project=1&theme=paper#lab/Q01");
  assert.equal(await page.locator("html").getAttribute("data-theme"), "paper");
  assert.equal(await page.locator("#lab .project-toggle").getAttribute("aria-pressed"), "true");
  assert.equal(await page.locator("#catalog .hit").count(), 2);
  await click('[data-q="Q06"]');
  const before = await page.locator("#cube").evaluate((c) => c.toDataURL());
  await page.keyboard.press("t");
  assert.equal(await page.locator("html").getAttribute("data-theme"), "ink");
  assert.ok(await page.locator("#cube").evaluate((c, old) => c.toDataURL() !== old, before));
  assert.equal(await page.locator("#catalog .hit b").innerText(), "软件测试");
  assert.match(await page.locator("#rowId").innerText(), /F28/);
  await click(".course.hit");
  assert.equal(await page.locator(".flag-table mark").innerText(), "基础");
  await page.keyboard.press("Escape");
  await page.keyboard.press("p");
  assert.ok(await page.locator(".site-header").isVisible());
  await click("#theme");
  assert.equal(await page.locator("html").getAttribute("data-theme"), "paper");
  await nav("cases");
  await page.locator("#search").focus();
  await page.keyboard.type("pt");
  assert.equal(await page.locator("#search").inputValue(), "pt");
  assert.equal(await page.locator("html").getAttribute("data-theme"), "paper");
  for (const [width, height] of [[320, 640], [390, 844], [768, 1024], [1280, 720], [1440, 900], [1920, 1080]]) {
    await page.setViewportSize({ width, height });
    await open(hub + "?project=1&theme=ink#lab/Q06");
    const layout = await page.evaluate(() => ({
      overflow: document.documentElement.scrollWidth - innerWidth,
      sampleBottom: document.getElementById("samples").getBoundingClientRect().bottom,
      current: document.querySelector("#samples [aria-pressed=true]")?.dataset.q,
    }));
    assert.equal(layout.current, "Q06");
    assert.ok(layout.overflow <= 1, "Overflow at " + width);
    if (width >= 880) assert.ok(layout.sampleBottom <= height + 1, "Samples outside screen at " + width);
  }
  await page.setViewportSize({ width: 1440, height: 900 });
}

let server = null;
try {
  await open();
  let audit = await page.evaluate(() => {
    let count = 0,
      idx = 0,
      links = 0,
      allPairs = 0,
      goals = 0,
      checks = 0;
    const errors = [];
    const check = (condition, msg) => {
      checks++;
      if (!condition) errors.push(msg);
    };
    const hit = (s) => $(s)?.click();
    check(all.length === 365 && pool.length === 365 && Object.keys(lookup).length === 365, "365 tests");
    // Capture the real text drawing operation to catch collisions with the ID and view controls.
    const canvas = $("#cube");
    const ctx = canvas.getContext("2d");
    const fillText = ctx.fillText;
    let badge;
    ctx.fillText = function (id, x, y, ...args) {
      badge = { id, x, y };
      return fillText.call(this, id, x, y, ...args);
    };
    for (let mi = 0; mi < data.models.length; mi++) {
      changeModel(mi);
      const m = currentModel();
      const rows = rowsOf(m);
      if (mi < 2) {
        hit('[data-action="view"][data-value="cube"]');
        for (const record of rows) {
          badge = null;
          choose(record.id);
          const top = canvas.getBoundingClientRect().top;
          check(
            badge?.id === record.id &&
              top + badge.y - 12 > $(".space-top").getBoundingClientRect().bottom &&
              top + badge.y + 12 < $("#legend").getBoundingClientRect().top,
            "cube ID overlaps other content " + record.id,
          );
        }
        if (mi === 1) ctx.fillText = fillText;
      }
      hit('[data-action="view"][data-value="grid"]');
      check($$("#flat button").length === +m.valid, mi + " grid count");
      check($$("#samples button").length === +m.selected, mi + " samples count");
      for (const r of rows) {
        hit('#flat [data-value="' + r.id + '"]');
        check(lab.row.id === r.id, r.id + " selection");
        check(
          $$("#switches [aria-pressed=true]")
            .map((b) => b.dataset.val)
            .join(" ") == r.vector.join(" "),
          r.id + " control levels",
        );
        if (mi <= 1) {
          const got =
            $$("#catalog .hit b")
              .map((el) => el.textContent)
              .join("、") || "无";
          check(got === r.actual && got === r.expected, r.id + " result " + got);
          const flags =
            catalog
              .filter((c) => flagsFor(c).every(Boolean))
              .map((c) => c[0])
              .join("、") || "无";
          check(flags === got, "wrong flags " + r.id + " " + flags);
          const bits = $("#bits").textContent;
          check(bits === r.factors["编码"], "bits " + r.id);
        } else {
          const shown = $$("#catalog .small-compare p:not(.data-caption)");
          for (const [i, source] of [r.expected, r.actual, r.fixed].entries()) {
            const value = shown[i].querySelector("span[title]")?.title ?? shown[i].textContent;
            check(value === source, r.id + " raw output " + i);
            if (mi === 4) {
              check(
                shown[i].textContent.includes(source.slice(source.indexOf("人数"))),
                r.id + " enrollment counts " + i,
              );
              check(
                shown[i].textContent.startsWith(source.startsWith("Successfully") ? "允许选课" : "拒绝"),
                r.id + " enrollment decision " + i,
              );
            }
          }
        }
        count++;
      }
      for (const row of rows) {
        if (mi === 6 && row.vector[0] === 0) {
          hit('[data-at="1"][data-val="0"]');
        }
        row.vector.forEach((v, i) => hit('[data-at="' + i + '"][data-val="' + v + '"]'));
        check(sameVector(lab.row.vector, row.vector), "via controls " + row.id);
      }
      for (const b of $$("#samples button")) {
        b.click();
        check(lab.row.id === b.dataset.q && b.getAttribute("aria-pressed") === "true", b.dataset.q);
      }
      setCover(mi);
      renderCover();
      check(coverage.full2.size === +m.pairs && coverage.full3.size === +m.hit_triples, "cover totals " + m.model);
      const names = m.factors.split(" / ");
      for (let a = 0; a < m.levels.length; a++)
        for (let b = 0; b < m.levels.length; b++)
          if (a !== b) {
            coverage.a = a;
            coverage.b = b;
            const temp = document.createElement("div");
            temp.innerHTML = witnessGrid();
            for (const el of temp.querySelectorAll(".witness")) {
              const [x, y] = el
                .querySelector("b")
                .textContent.split("/")
                .map((n) => n.trim());
              const csv = data.witnesses.find(
                (w) =>
                  w.model === m.model &&
                  names[a < b ? a : b] === w.factor_a &&
                  names[a < b ? b : a] === w.factor_b &&
                  w.value_a === (a < b ? x : y) &&
                  w.value_b === (a < b ? y : x),
              );
              const seen = [...el.querySelectorAll("button")].map((b) => b.dataset.value).sort();
              const expected = csv ? csv.witnesses.split(" ").sort() : [];
              check(
                expected.join(",") === seen.join(",") && !!csv !== el.classList.contains("forbidden"),
                mi + " witness " + a + b + x + y,
              );
              if (csv && a < b) allPairs++;
              idx++;
            }
          }
      coverage.used.clear();
      coverageValues();
      check(!coverage.full2.size && !coverage.full3.size && coverage.gains.length === rows.length, mi + " empty");
      for (const r of coverage.activeList) coverage.used.add(r.id);
      coverageValues();
      check(
        coverage.full2.size === +m.pairs && coverage.full3.size === +m.triples && coverage.gains.length === 0,
        mi + " full",
      );
      if (mi === 1) {
        setCover(mi);
        coverageValues();
        for (const g of data.gains) {
          const row = coverage.gains.find((r) => r.id === g.id);
          check(row && row.g3 === Number(g.new_triples), "triples " + g.id);
          goals++;
        }
      }
    }
    setCover(1);
    renderCover();
    check(coverage.extra === "F30", "default gain F30");
    hit("#plus");
    check(coverage.full2.size === 60 && coverage.full3.size === 122, "F30");
    changeModel(1);
    lab.view = "cube";
    renderLab();
    scene.reset();
    for (const r of all) {
      openRecord(r.short);
      const boxes = $$("#detail .verdict-grid>div p").map((p) => p.textContent);
      check(
        boxes.length === 3 && boxes[0] === r.expected && boxes[1] === r.actual && boxes[2] === r.fixed,
        "dialog " + r.short,
      );
      closeDetail();
      check(members[r.module].name === r.owner, "owner " + r.short);
      for (const v of ["原版", "修复版"]) {
        const p = unitPath(v, r.suite);
        check(!!p, "link " + r.suite);
        links++;
      }
    }
    for (const m of data.members) {
      const rows = all.filter((t) => t.module === m.n);
      check(
        rows.length === m.tests &&
          rows.filter((r) => r.status === "失败").length === m.failed &&
          rows.filter((r) => !r.unit).length === m.cases,
        "roster " + m.n,
      );
      check(
        m.problems.sort().join() === [...new Set(rows.map((r) => r.bug).filter(Boolean))].sort().join(),
        "problems " + m.n,
      );
    }
    for (const scope of ["report", "package", "class"]) {
      const host = document.createElement("div");
      host.innerHTML = coverageTable(scope);
      const rows = Array.from(host.querySelectorAll("tbody tr"));
      const expected = data.coverage.flatMap((all, version) =>
        all.filter((r) => r.scope === scope).map((r) => [version, r]),
      );
      check(rows.length === expected.length, "coverage rows " + scope);
      for (const [version, r] of expected) {
        const found = rows.filter((el) => el.dataset.edition === String(version) && el.dataset.object === r.name);
        check(found.length === 1, "coverage row " + version + " " + r.name);
        const totals = Array.from(found[0]?.querySelectorAll("small") ?? [], (cell) => cell.textContent);
        check(
          ["line", "branch", "instruction", "method", "class"].every(
            (k, n) => totals[n] === r[k + "_covered"] + "/" + r[k + "_total"],
          ),
          "coverage counts " + version + " " + r.name,
        );
      }
    }
    return { count, idx, allPairs, links, goals, checks, errors };
  });
  console.log(JSON.stringify(audit));
  assert.equal(audit.count, 198);
  assert.equal(audit.allPairs, 245);
  assert.deepEqual(audit.errors, []);
  await click('#samples [data-q="Q06"]');
  assert.equal(await page.locator("#catalog .hit b").textContent(), "软件测试");
  await click("#catalog .hit");
  assert.match(await page.locator("#detailBody").innerText(), /基础知识/);
  await page.keyboard.press("Escape");
  await click("#modelChoose");
  await click('.model-option[data-value="4"]');
  assert.equal(await page.locator("#rowId strong").textContent(), "EN02");
  await click('[data-at="0"][data-val="1"]');
  assert.equal(await page.locator("#rowId strong").textContent(), "EN10");
  await click('[data-action="to-cover"]');
  assert.equal(await page.locator("#coverageModel").inputValue(), "4");
  await page.locator("#coverageModel").selectOption("1");
  const coverCounts = () => page.evaluate(() => [coverage.used.size, coverage.full2.size, coverage.full3.size]);
  assert.deepEqual(await coverCounts(), [6, 60, 110]);
  await click('#cover [data-action="apply-study"]');
  assert.deepEqual(await coverCounts(), [10, 60, 150]);
  assert.deepEqual(await page.evaluate(() => [...coverage.used].slice(-4)), ["F04", "F30", "F51", "F61"]);
  await click('#cover [data-action="missing"]');
  assert.equal(await page.locator(".miss-list>div").count(), 10);
  await page.keyboard.press("Escape");
  await click('#cover [data-action="study"]');
  assert.match(await page.locator("#cases").innerText(), /385\/385/);
  assert.equal(await page.locator("#studyResults tbody tr").count(), 24);
  assert.deepEqual(await page.locator(".study-summary .counter span.numeric").allTextContents(),
    ["68.75%", "93.75%", "82.14%", "100%"]);
  await click('[data-action="group-results"]');
  assert.equal(await page.locator("#detailBody tbody tr").count(), 6);
  assert.match(await page.locator("#detailBody").innerText(), /28\/28/);
  await page.keyboard.press("Escape");
  const extDownload = page.waitForEvent("download");
  await click('#cases [data-action="export-study"]');
  const extCsv = await fs.readFile(await (await extDownload).path(), "utf8");
  assert.equal(extCsv.trim().split(/\r?\n/).length, 21);
  assert.ok(extCsv.includes("SH601") && extCsv.includes("SB14") && !extCsv.includes("FL01"));
  for (const id of await page.evaluate(() => [...additions.keys()])) {
    await click('#studyResults [data-value="' + id + '"]');
    assert.ok(await page.evaluate((key) => {
      const r = additions.get(key);
      const text = $("#detailBody").innerText;
      return text.includes(r.actual) && text.includes(r.method) && !$("#runButton");
    }, id), id);
    await page.keyboard.press("Escape");
  }
  await click('[data-action="demo-study"]');
  assert.deepEqual(await coverCounts(), [10, 60, 150]);
  await click('#cover [data-action="restore-set"]');
  assert.deepEqual(await coverCounts(), [6, 60, 110]);
  await page.locator("#coverageModel").selectOption("0");
  await click('#cover [data-action="apply-study"]');
  assert.deepEqual(await coverCounts(), [6, 12, 6]);
  await page.locator("#coverageModel").selectOption("1");
  await click("#plus");
  assert.equal(await page.evaluate(() => coverage.full3.size), 122);
  await click('[data-action="missing"]');
  assert.equal(await page.locator(".miss-list>div").count(), 38);
  await page.keyboard.press("Escape");
  await click('[data-action="inspect-active"]');
  assert.equal(await page.locator("#results tbody tr").count(), 7);
  await click('[data-action="clear-cases"]');
  assert.equal(await page.evaluate(() => filtered.length), 365);
  await page.locator("#search").fill("SB11");
  await click('#extraMatches [data-value="SB11"]');
  assert.match(await page.locator("#detailBody").innerText(), /软件测试、数论基础/);
  await page.keyboard.press("Escape");
  await page.locator("#search").fill("EN02");
  assert.equal(await page.locator("#results tbody tr").count(), 1);
  await click("#results .record-link");
  assert.match(await page.locator("#caption").innerText(), /EN02/);
  await click('#detail [data-action="bug"]');
  assert.match(await page.locator("#caption").innerText(), /B08/);
  await click("#goBack");
  assert.match(await page.locator("#caption").innerText(), /EN02/);
  await page.keyboard.press("Escape");
  await page.locator("#search").fill("");
  for (const [type, total] of [
    ["pw", 61],
    ["valid", 198],
    ["scenario", 42],
    ["unit", 115],
    ["table", 250],
    ["", 365],
  ]) {
    await page.locator("#sourceKind").selectOption(type);
    assert.equal(await page.evaluate(() => filtered.length), total);
  }
  await page.locator("#verdict").selectOption("failed");
  assert.equal(await page.evaluate(() => filtered.length), 42);
  const save = page.waitForEvent("download");
  await click("#exportQuery");
  const dl = await save;
  const body = await fs.readFile(await dl.path(), "utf8");
  assert.ok(body.includes("EN02") && body.includes("CL04") && !body.includes("Q01"));
  assert.equal(body.trim().split(/\r?\n/).length, 43);
  await nav("bugs");
  await page.locator("#basis").selectOption("model");
  assert.equal(await page.locator(".issue-item").count(), 5);
  await page.locator("#basis").selectOption("code");
  assert.equal(await page.locator(".issue-item").count(), 19);
  await nav("team");
  const reviewLink = page.locator('#team .utilities a');
  assert.equal(await reviewLink.innerText(), "按分工验收");
  const [reviewPage] = await Promise.all([page.waitForEvent("popup"), reviewLink.click()]);
  await reviewPage.waitForLoadState("domcontentloaded");
  assert.match(await reviewPage.title(), /分工与项目要求核验/);
  assert.equal(await reviewPage.locator("table").first().locator("tbody tr").count(), 10);
  const total = reviewPage.locator("table tbody tr").filter({ hasText: "表驱动总计" });
  assert.deepEqual(await total.locator("td").allTextContents(), ["表驱动总计", "—", "—", "—", "250", "250", "250"]);
  const finalStep = reviewPage.locator("table tbody tr").filter({ hasText: "SH604" });
  assert.deepEqual(await finalStep.locator("td").allTextContents(), ["SH604", "F61", "7", "150/160", "93.75%"]);
  assert.deepEqual(await page.locator("#team .report-line .pass").allTextContents(), ["323", "365", "385"]);
  await reviewPage.getByRole("link", { name: "测试计划", exact: true }).first().click();
  assert.match(await reviewPage.title(), /在线选课系统组合测试计划/);
  await reviewPage.close();
  const pitReport = path.join(O, "07_执行证据", "Main变异测试", "index.html");
  const pitAvailable = await fs.stat(pitReport).then(
    (s) => s.isFile(),
    (e) => {
      if (e.code === "ENOENT") return false;
      throw e;
    },
  );
  assert.equal(await page.locator('[data-action="pit"]').count(), Number(pitAvailable));
  if (pitAvailable) {
    await click('[data-action="pit"]');
    assert.match(await page.locator("#caption").innerText(), /可选/);
    const mutation = await page.evaluate(() => data.pit);
    if (mutation) {
      const notes = await page.locator("#detailBody").innerText();
      assert.ok(notes.includes("不计入 198 条有效输入"));
      assert.ok(notes.includes("共生成 " + mutation.total + " 个变异体"));
      assert.ok(notes.includes("共检出 " + mutation.detected + " 个"));
      assert.equal(await page.locator("#detailBody h4").count(), mutation.survivors.length);
    }
    await page.keyboard.press("Escape");
  }
  await click('[data-action="classcov"]');
  assert.equal(await page.locator("#detail .covtable tbody tr").count(), 49);
  await page.keyboard.press("Escape");
  await click('.person-button[data-value="01"]');
  assert.ok((await page.locator("#person").innerText()).includes("B06"));
  await click('#person [data-action="member-cases"]');
  assert.equal(await page.evaluate(() => filtered.length), 56);
  await nav("lab");
  await click('[data-action="tour"]');
  for (let i = 0; i < 9; i++) {
    assert.equal(await page.evaluate(() => tour), i);
    await page.keyboard.press("ArrowRight");
  }
  assert.ok(await page.locator("#tourbar").isHidden());
  await checkPresentation();
  const live = await listen();
  server = live.server;
  // Direct entry from the guide must load its icon offline and keep the local server's origin.
  await open(live.url + encodeURIComponent("01_启动与复现.html"));
  assert.match(await page.locator('link[rel="icon"]').getAttribute("href"), /^data:image\/svg\+xml,/);
  await click('a[href*="project=1"][href*="EN02"]');
  await page.locator("#runButton").waitFor();
  assert.equal(await page.locator("html").getAttribute("data-theme"), "ink");
  assert.equal(await page.locator("#detail .project-toggle").getAttribute("aria-pressed"), "true");
  await open(live.url);
  await page.locator("#mode.connected").waitFor();
  await click('[data-action="tour"]');
  await click('[data-action="end-tour"]');
  await click("#labRun");
  await page.locator("#runOutput b.pass").waitFor({ timeout: 30000 });
  console.log("Live Q01", await page.locator("#runOutput").innerText());
  await page.keyboard.press("Escape");
  await click("#modelChoose");
  await click('[data-action="model"][data-value="4"]');
  await click("#labRun");
  await page.locator("#runOutput b.pass").waitFor({ timeout: 30000 });
  console.log("Live EN02", await page.locator("#runOutput").innerText());
  const observed = await page.locator("#runOutput").textContent();
  await page.keyboard.press("p");
  await page.keyboard.press("t");
  const counts = await page.locator("#runOutput .count-change").allTextContents();
  assert.deepEqual(counts, ["人数1→2，本人记录1条", "人数1→1，本人记录0条"]);
  assert.equal(await page.locator("#runOutput").textContent(), observed);
  await click("#detail .project-toggle");
  assert.equal(await page.locator("#runOutput").textContent(), observed);
  await page.keyboard.press("Escape");
  await open(live.url + "#cases/02-C01");
  await click("#runButton");
  await page.locator("#runOutput b.pass").waitFor({ timeout: 30000 });
  console.log("Live 02-C01", await page.locator("#runOutput").innerText());
  await page.keyboard.press("Escape");
  for (const key of ["SH601", "SB09", "SB11", "SB14", "FL01"]) {
    await open(live.url + "#cases/" + key);
    await page.locator("#runButton").waitFor();
    assert.equal((await page.locator("#runButton").innerText()).trim(),
      key === "FL01" ? "现场重跑两版" : "重跑主分支");
    await click("#runButton");
    await page.locator("#runOutput b.pass").waitFor({ timeout: 30000 });
    assert.equal(await page.locator("#runOutput .status").count(), key === "FL01" ? 2 : 1);
    console.log("Live", key, await page.locator("#runOutput").innerText());
    await page.keyboard.press("Escape");
  }
  await open(hub + "?project=1&theme=ink#cases/EN02");
  assert.equal(await page.locator("html").getAttribute("data-theme"), "ink");
  assert.ok(await page.locator("#runButton").isHidden());
  assert.match(await page.locator("#caption").innerText(), /EN02/);
  console.log("Browser/UI checks complete");
} finally {
  if (server) {
    server.kill();
    await once(server, "exit");
  }
  await end();
}
