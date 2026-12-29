"""Offline consistency check for a classroom folder. Python 3.10+, no dependencies.

Reads the exported input tables, both classroom editions, the full JUnit and JaCoCo XML and the
published CSVs independently. Does not start Java, write results or import code
from the classroom folder. Run this file with the classroom directory as argument.
"""

from __future__ import annotations

import argparse
import csv
from collections import Counter, defaultdict
from itertools import combinations
import json
from pathlib import Path
import re
from xml.etree import ElementTree as ET

VERSIONS = ("原版", "修复版")
FOLDER = "07_执行证据"
BALANCE = "生成与执行核对.csv"
MAIN = "主分支"
STUDY = "课程筛选拓展"


def check(ok, msg):
    if not ok:
        raise ValueError(msg)


def rows(path):
    with path.open(encoding="utf-8-sig", newline="") as stream:
        return list(csv.DictReader(stream))


def unique(lines, key, what):
    lines = list(lines)
    out = {r[key]: r for r in lines}
    check(len(lines) == len(out) and "" not in out, f"Missing or duplicate {key}: {what}")
    return out


def inputs(folder):
    source = sorted(folder.glob("*.csv"))
    check(len(source) == 12, "Expected 12 case files")
    design = unique((r for file in source for r in rows(file)), "id", "case inputs")
    check(len(design) == 250, "Expected 250 input rows")
    check(
        {r["requirement"] for r in design.values()} == {f"R{i:02}" for i in range(1, 11)}, "Requirement set"
    )
    for r in design.values():
        if r["group"] != "两两抽样":
            continue
        ref = design[r["reference"]]
        check(
            ref["group"] == "全量复核" and ref["pairwise"] == "是", r["id"] + " missing full-set reference"
        )
        check(
            all(ref[k] == v for k, v in r.items() if k not in {"id", "group"}), r["id"] + " sample differs"
        )
    return design


def junit(folder, design, expected=365):
    data = folder / "csv"
    suite_rows = unique(rows(data / "suites.csv"), "suite", "suites")
    exports = unique(rows(data / "junit.csv"), "id", "JUnit")
    observed = unique(rows(data / "observations.csv"), "id", "observations")
    check(observed.keys() == design.keys(), "Observation IDs differ from input IDs")
    results, seen, matched = {}, set(), set()
    for path in sorted((folder / "public-xml").glob("TEST-*.xml")):
        node = ET.parse(path).getroot()
        suite = node.attrib["name"].rsplit(".", 1)[1]
        check(suite not in seen and suite in suite_rows, "Unknown/duplicate suite " + suite)
        check(not node.findall(".//property"), "Local environment property in " + path.name)
        seen.add(suite)
        summary = suite_rows[suite]
        calls = node.findall("testcase")
        failures = sum(x.find("failure") is not None for x in calls)
        for field, count in (("tests", len(calls)), ("failures", failures), ("errors", 0), ("skipped", 0)):
            col = "failed" if field == "failures" else field
            check(count == int(node.attrib[field]) == int(summary[col]), suite + " " + field)
        check(len(calls) - failures == int(summary["passed"]), suite + " passed")
        for t in calls:
            method = t.attrib["name"]
            check(t.attrib["classname"] == node.attrib["name"], suite + " class differs")
            check(t.find("error") is None and t.find("skipped") is None, suite + "." + method)
            marks = []
            for line in t.findtext("system-out", "").splitlines():
                marker = re.fullmatch(r"(?:CASE\[([A-Z0-9]+)\]|(02-[A-Z]\d+)) (.*)", line)
                if marker:
                    marks.append((marker[1] or marker[2], marker[3]))
            check(len(marks) <= 1, f"Multiple output IDs for {suite}.{method}")
            key, value = marks[0] if marks else (suite + "#" + method, "")
            check(key not in results and (suite, method) not in matched, "Duplicate invocation " + key)
            matched.add((suite, method))
            status = "通过" if t.find("failure") is None else "失败"
            check(key in exports, f"{suite}.{method} 的 XML 编号 {key} 未出现在 JUnit 明细中")
            r = exports[key]
            check(
                (r["suite"], r["method"], r["module"]) == (suite, method, summary["module"]),
                key + " source",
            )
            check((r["status"], r["observation"]) == (status, value), key + " JUnit XML/CSV")
            results[key] = (suite, method, status, value)
            if key in design:
                case, obs = design[key], observed[key]
                check(
                    all(case[c] == obs[c] for c in ("requirement", "model", "group", "expected")),
                    key + " design",
                )
                check(
                    (obs["actual"], obs["status"], obs["issue"]) == (value, status, r["issue"]),
                    key + " observation",
                )
                check((case["expected"] == value) == (status == "通过"), key + " assertion")
    check(len(seen) == len(suite_rows) == 12, "Expected 12 complete suites")
    check(len(results) == expected and results.keys() == exports.keys(), "JUnit inventory mismatch")
    check(design.keys() <= results.keys(), "A generated case has no JUnit invocation")
    return results, exports


def coverage(folder):
    report = ET.parse(folder / "jacoco-html/jacoco.xml").getroot()
    sessions = Counter(n.get("id") for n in report.findall("sessioninfo"))
    check(sessions == Counter(JUnit=1, Main=10, Probe=14), "JaCoCo sessions")
    objects = [report, *report.findall("package"), *report.findall("package/class")]
    exported = rows(folder / "csv/coverage.csv")
    index = {(r["scope"], r["name"]): r for r in exported}
    check(len(index) == len(exported) == len(objects), "JaCoCo object count")
    for obj in objects:
        name = obj.attrib["name"].replace("/", ".")
        check(
            obj is report or name == "com.courseenrollment" or name.startswith("com.courseenrollment."),
            name,
        )
        record = index.pop((obj.tag, name))
        counts = {c.attrib["type"].lower(): c.attrib for c in obj.findall("counter")}
        for metric in ("line", "instruction", "branch", "method", "class"):
            count = counts.get(metric, {})
            hit, miss = int(count.get("covered", 0)), int(count.get("missed", 0))
            check(
                hit == int(record[metric + "_covered"]) and hit + miss == int(record[metric + "_total"]),
                "JaCoCo " + name + " " + metric,
            )
    return len(objects)


def check_study(folder, catalog, design, extra_path=None):
    """Derive the progression from IDs and vectors, independent of the UI and generator."""
    execution = unique(rows(folder / "course-filter-execution.csv"), "id", "course filter runs")
    extra = rows(extra_path or folder / "filter-supplement.csv")
    new = unique(extra, "id", "extensions")
    expected = {f"SB{i:02}" for i in range(1, 15)} | {"SH301", "SH302", "SH601", "SH602", "SH603", "SH604"}
    check(new.keys() == expected and not new.keys() & design.keys(), "Missing or repeated extension IDs")
    check(len(catalog) == 385 and all(r["status"] == "通过" for r in catalog.values()), "Main regression")
    advanced = {i for i, r in catalog.items() if r["suite"] == "CourseManagementServiceTest"
                and r["method"].startswith("advancedFilters(")}
    check(len(advanced) == 106 and advanced == execution.keys(), "Advanced filter inventory")
    for key, row in execution.items():
        case = new[key] if key in new else design[key]
        for field in ("group", "bits", "major", "credits", "availableOnly", "level", "instructor",
                      "searchQuery", "reference", "action", "expected"):
            check(row[field] == case.get(field, ""), f"{key} {field} disagrees with input")
        check(row["actual"] == catalog[key]["observation"] == case["expected"]
              and row["result"] == "PASS", key + " filter verdict")
        if key.startswith("SH"):
            ref = design[case["reference"]]
            check(case["bits"] == ref["bits"] and case["expected"] == ref["expected"], key + " reference")
    progression = {}
    for size, start, final, refs in [(3, 4, 6, ["E02", "E08"]), (6, 110, 150, ["F04", "F30", "F51", "F61"])]:
        samples = [r for r in design.values() if r["model"] == f"课程筛选{size}因素" and r["group"] == "两两抽样"]
        def triples(r):
            return {(idx, tuple(r["bits"][j] for j in idx)) for idx in combinations(range(size), 3)}
        seen = set().union(*(triples(r) for r in samples))
        check(len(seen) == start, "Initial triple coverage")
        steps = []
        for i, ref in enumerate(refs, 1):
            entry = new[f"SH{size}{i:02}"]
            check(entry["reference"] == ref, ref + " selection order")
            delta = triples(entry) - seen
            seen |= delta
            steps.append(dict(id=entry["id"], ref=ref, gain=len(delta), hit=len(seen)))
        check(len(seen) == final, "Extended triple coverage")
        progression[str(size)] = dict(samples=[r["id"] for r in samples], before=start, after=final,
                                      total=len(list(combinations(range(size), 3))) * 8, steps=steps)
    groups = unique(rows(folder / "course-filter-coverage.csv"), "group", "isolated course groups")
    expected_groups = {"full3": (8, 12), "pair3": (4, 12), "full6": (64, 23), "pair6": (6, 23),
                       "supplement": (24, 28), "all": (115, 28)}
    check(groups.keys() == expected_groups.keys(), "Group inventory")
    for name, (count, hit) in expected_groups.items():
        item = groups[name]
        check([int(item[k]) for k in ("tests", "passed", "failed", "errors", "skipped",
                                      "predicate_branches_hit", "predicate_branches_total")] ==
              [count, count, 0, 0, 0, hit, 28], name + " execution / coverage")
        # The public package may include the six independent JaCoCo XML files.
        if (folder / "分组覆盖").is_dir():
            suite = ET.parse(folder / "分组覆盖" / (name + "-junit.xml")).getroot()
            check(not suite.findall(".//property") and not suite.get("hostname"), name + " machine properties")
            check(len(suite.findall("testcase")) == int(suite.get("tests")) == count
                  and all(int(suite.get(f)) == 0 for f in ("errors", "failures", "skipped"))
                  and not any(suite.findall(".//" + tag) for tag in ("failure", "error", "skipped")),
                  name + " independent JUnit results")
            report = ET.parse(folder / "分组覆盖" / (name + ".xml"))
            methods = [m for m in report.findall(".//class[@name='com/courseenrollment/service/CourseManagementService']/method")
                       if m.get("name").startswith("lambda$getCoursesWithAdvancedFilters")]
            check(len(methods) == 1, name + " missing predicate")
            for k in ("BRANCH", "INSTRUCTION"):
                counter = methods[0].find(f"counter[@type='{k}']")
                check(counter is not None, name + " missing " + k)
                n = int(counter.get("covered"))
                field = "predicate_" + ("branches" if k == "BRANCH" else "instructions")
                check(n == int(item[field + "_hit"]) and n + int(counter.get("missed")) == int(item[field + "_total"]),
                      name + " predicate " + k)
    return dict(tests=len(catalog), progress=progression, groups=groups,
                rows=[dict(execution[k], method=catalog[k]["method"], suite=catalog[k]["suite"],
                           status=catalog[k]["status"], setup=(new.get(k) or design[k])["setup"]) for k in
                      [*new, "FL01", "FL02", "FL03", "FL04"]])


def check_timings(folder):
    """Match the published nearest-rank percentiles to the original nanosecond samples."""
    samples = defaultdict(dict)
    for row in rows(folder / "raw.csv"):
        key = (row["case_id"], int(row["courses"]), int(row["hits"]))
        run = int(row["run"])
        check(run not in samples[key], f"Duplicate timing for {key} run {run}")
        samples[key][run] = int(row["elapsed_ns"])
    expected = {(name, n, n * ratio // 5) for n in (100, 1000, 10000)
                for name, ratio in (("Q01", 2), ("Q06", 1))}
    check(samples.keys() == expected, "Unexpected timing scale or course count")
    for row in rows(folder / "summary.csv"):
        key = (row["case_id"], int(row["courses"]), int(row["hits"]))
        check(key in expected and row["runs"] == "101" and row["warmup"] == "30", "Timing summary")
        expected.remove(key)
        group = samples[key]
        check(group.keys() == set(range(1, 102)) and min(group.values()) > 0, f"Timing runs for {key}")
        times = sorted(group.values())
        for field, rank in (("p50_ms", 51), ("p95_ms", 96)):
            check(row[field] == f"{times[rank - 1] / 1_000_000:.4f}", f"{field} differs for {key}")
    check(not expected, "Incomplete timing summary")


def verify(out, case_dir=None):
    evidence = out / FOLDER
    if (evidence / "筛选耗时").is_dir():
        check_timings(evidence / "筛选耗时")
    design = inputs(case_dir or out / "runtime/cases")
    versions = [junit(evidence / v, design) for v in VERSIONS]
    objects = sum(coverage(evidence / v) for v in VERSIONS)
    check(objects == 51, "Unexpected objects in the two coverage reports")
    (original, first), (fixed, second) = versions
    study = evidence / STUDY
    extensions = unique(rows(study / "filter-supplement.csv"), "id", "extension cases")
    source = (case_dir or out / "runtime/cases") / "extended/filter-supplement.csv"
    check(rows(source) == list(extensions.values()), "Runtime extension inputs differ")
    full, inventory = junit(evidence / MAIN, {**design, **extensions}, 385)
    coverage(evidence / MAIN)
    check(full.keys() == fixed.keys() | extensions.keys(), "Full regression and classroom IDs disagree")
    for key in fixed:
        check(fixed[key][0] == full[key][0] and fixed[key][2:] == full[key][2:], key + " main/classroom output")
    check_study(study, inventory, design)
    check(original.keys() == fixed.keys(), "JUnit editions differ")
    for key in original:
        check(original[key][:2] == fixed[key][:2], key + " changed test")
        check(first[key]["issue"] == second[key]["issue"], key + " changed issue")
        check(fixed[key][2] == "通过", key + " regression")
    failures = {k for k, v in original.items() if v[2] == "失败"}
    issues, other = (unique(rows(evidence / v / "csv/issues.csv"), "id", v) for v in VERSIONS)
    check(issues == other and len(issues) == 24, "Issue ledger")
    check(sum(v["basis"] == "建模约定" for v in issues.values()) == 5, "Issue categories")
    links = [(k, issue) for issue, r in issues.items() for k in r["tests"].split()]
    check(len(links) == len(dict(links)) == len(failures) == 42, "Failure grouping")
    check(set(dict(links)) == failures, "Incomplete issue assignment")
    check(dict(links) == {k: r["issue"] for k, r in first.items() if r["issue"]}, "Issue references")

    groups = defaultdict(set)
    for k, r in design.items():
        groups[r["model"]].add(k)
    by_model = [unique(rows(evidence / v / "csv/by-model.csv"), "model", v) for v in VERSIONS]
    check(all(x.keys() == groups.keys() for x in by_model), "Model inventory")
    overview = []
    for name, ids in groups.items():
        full = {k for k in ids if design[k]["group"] in {"有效全组合", "全量复核"}}
        extra = {k for k in ids if design[k]["group"] == "补充场景"}
        separate = {k for k in ids if design[k]["group"] == "两两抽样"}
        check(ids == full | extra | separate, name + " unclassified input")
        sample = {k for k in ids if design[k]["group"] != "全量复核" and design[k]["pairwise"] == "是"}
        if separate:
            marked = {k for k in full if design[k]["pairwise"] == "是"}
            check(
                marked == {design[k]["reference"] for k in separate} and len(marked) == len(separate),
                name + " sample references",
            )
        row = {
            "模型或场景": name,
            "有效全量": len(full),
            "两两样本": len(sample),
            "另跑样本": len(separate),
            "补充场景": len(extra),
            "生成条数": len(ids),
        }
        for version, (xml, _), summary in zip(VERSIONS, versions, by_model):
            runs = ids.intersection(xml)
            fails = {k for k in runs if xml[k][2] == "失败"}
            counts = dict(
                generated=len(ids),
                executed=len(runs),
                passed=len(runs - fails),
                failed=len(fails),
                sample_executed=len(runs & sample),
                sample_failed=len(fails & sample),
            )
            check(
                all(int(summary[name][field]) == value for field, value in counts.items()),
                version + name + " totals",
            )
            row[version + "执行"] = len(runs)
            row[version + "失败"] = len(fails)
            row[version + "样本失败"] = len(sample & fails)
        overview.append(row)
    totals = [sum(row[k] for row in overview) for k in list(overview[0])[1:]]
    check(totals == [198, 61, 10, 42, 250, 250, 35, 5, 250, 0, 0], "Generated/executed counts")
    check(sum(row["有效全量"] > 0 for row in overview) == 11, "11 models required")
    rerun = evidence / "现场重跑核验.csv"
    if rerun.exists():
        live = unique(rows(rerun), "测试编号", "runtime checks")
        check(live.keys() == original.keys(), "Missing isolated run")
        for k, r in live.items():
            check((r["原版现场"], r["修复版现场"]) == (original[k][2], fixed[k][2]), k + " runtime verdict")
            check(r["与两版快照判定及输出一致"] == "是", k + " isolated output")
    main_rerun = study / "现场重跑核验.csv"
    if main_rerun.exists():
        live = unique(rows(main_rerun), "测试编号", "extended runtime checks")
        check(live.keys() == extensions.keys(), "Missing main-only isolated run")
        for k, r in live.items():
            check(r["主分支现场"] == inventory[k]["status"] and r["实际输出"] == inventory[k]["observation"]
                  and r["与主分支快照判定及输出一致"] == "是", k + " isolated main output")
    restart = evidence / "修复版/连续重启验证.json"
    if restart.exists():
        checks = json.loads(restart.read_text(encoding="utf-8"))
        check(
            [v["round"] for v in checks] == list(range(1, 10))
            and all(v["status"] == "通过" and v["matched"] for v in checks),
            "Incomplete restart evidence",
        )
    return overview


if __name__ == "__main__":
    p = argparse.ArgumentParser(
        description="Check packaged evidence offline. No Java execution or network calls."
    )
    p.add_argument("folder", type=Path, nargs="?", default=Path(__file__).resolve().parents[1])
    folder = p.parse_args().folder.resolve()
    try:
        current = verify(folder)
        published = rows(folder / FOLDER / BALANCE)
        check(
            [{k: str(v) for k, v in r.items()} for r in current] == published,
            "生成与执行核对表和 XML 记录不一致",
        )
    except (ValueError, OSError, KeyError, csv.Error, ET.ParseError) as exc:
        p.exit(1, f"核验未通过。{exc}\n")
    print("输入与执行一致。11 个组合模型，61 条两两样本，共生成 250 条用例，每版执行 250 条。")
    print("两版各运行 365 项测试。原版 42 项失败对应 24 组问题，修复版无失败。")
    print("主分支 385 项全部通过，含 6 条高阶和 14 条边界用例。六因素三元覆盖 110/160 至 150/160，补充组筛选分支 28/28。")
    print("36 份 JUnit XML 和 3 份 JaCoCo 报告均与明细相符。")
    if (folder / FOLDER / "筛选耗时").is_dir():
        print("6 组本机计时的 P50、P95 均与 606 条纳秒原始记录相符。")
