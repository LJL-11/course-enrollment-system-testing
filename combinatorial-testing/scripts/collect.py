"""Cross-check JUnit XML, individual observations and JaCoCo before publishing a run."""
import argparse
from collections import Counter, defaultdict
import csv
from pathlib import Path
import re
from xml.etree import ElementTree as ET

from audit import audit, read, require, ROOT
from generate import save
from issues import ISSUES

PROJECT = ROOT.parent
TARGET = PROJECT / "target"
TESTS = {
    "MainTest": "01", "MainWorkflowTest": "01",
    "AuthenticationServiceTest": "02", "IdentityWorkflowTest": "02",
    "CourseManagementServiceTest": "03", "EnrollmentServiceTest": "04",
    "StudentPortalServiceTest": "05", "StudentTest": "06", "ReportServiceTest": "07",
    "DataPersistenceServiceTest": "08", "CourseTest": "09", "StudyScheduleTest": "10",
}
FIELDS = ("INSTRUCTION", "BRANCH", "LINE", "METHOD", "CLASS")


def write(dest, name, rows):
    require(bool(rows), "Empty output " + name)
    save(dest / (name + ".csv"), list(rows[0]), rows)


def grab_xml(expected=365):
    records, suites, seen = [], [], set()
    for file in sorted((TARGET / "surefire-reports").glob("TEST-*.xml")):
        suite = ET.parse(file)
        root = suite.getroot()
        name = root.get("name").split(".")[-1]
        require(name not in seen and name in TESTS, f"Unexpected or duplicate test class {name}")
        seen.add(name)
        tests = suite.findall("testcase")
        passed = sum(not any(t.find(tag) is not None for tag in ("failure", "error", "skipped")) for t in tests)
        failed = sum(t.find("failure") is not None for t in tests)
        require(len(tests) == int(root.get("tests")) == passed + failed, "Errors/skips in " + name)
        require(failed == int(root.get("failures")) and int(root.get("errors")) == int(root.get("skipped")) == 0,
                "XML counters inconsistent in " + name)
        suites.append(dict(module=TESTS[name], suite=name, tests=len(tests), passed=passed,
                           failed=failed, errors=0, skipped=0))
        for test in tests:
            method = test.get("name")
            log = test.findtext("system-out", "")
            case = re.findall(r"(?m)^CASE\[([A-Z0-9]+)\] (.*)$", log)
            require(len(case) <= 1, f"Extra observations in {name}.{method}")
            auth = re.search(r"(?m)^(02-[A-Z]\d+) (.+)$", log)
            key = case[0][0] if case else auth.group(1) if auth else f"{name}#{method}"
            trace = case[0][1] if case else auth.group(2) if auth else ""
            failure = test.find("failure") is not None
            if failure and case:
                require(key in test.find("failure").get("message", ""), f"{key} failed outside the business assertion")
            records.append(dict(id=key, module=TESTS[name], suite=name, method=method,
                                status="失败" if failure else "通过", observation=trace))
    require(seen == set(TESTS), "Run all test classes. Missing " + str(set(TESTS)-seen))
    require(len(records) == len({t["id"] for t in records}), "Repeated JUnit ID")
    require(len(records) == expected, f"Expected {expected} invocations, got {len(records)}")
    return sorted(records, key=lambda r: r["id"]), sorted(suites, key=lambda r: (r["module"], r["suite"]))


def coverage():
    root = ET.parse(TARGET / "site/jacoco/jacoco.xml").getroot()
    sessions = Counter(s.get("id") for s in root.findall("sessioninfo"))
    require(sessions == Counter(JUnit=1, Main=10, Probe=14), f"Missing/reused JVM sessions: {sessions}")
    rows = []
    for node in (root, *sorted(root.findall("package"), key=lambda x:x.get("name")),
                 *sorted(root.findall("package/class"), key=lambda x:x.get("name"))):
        title = node.get("name").replace("/", ".")
        require(node is root or title.startswith("com.courseenrollment"), "Unexpected coverage scope")
        result = dict(scope=node.tag, name=title)
        for k in FIELDS:
            metric = node.find("counter[@type='" + k + "']")
            hit = int(metric.get("covered")) if metric is not None else 0
            total = (hit + int(metric.get("missed"))) if metric is not None else 0
            result[k.lower()+"_covered"] = hit
            result[k.lower()+"_total"] = total
        rows.append(result)
    for k in FIELDS:
        for attr in ("_covered", "_total"):
            key = k.lower()+attr
            require(rows[0][key] == sum(r[key] for r in rows if r["scope"] == "package"),
                    "Coverage counters disagree: " + key)
    return rows


def trace_issues():
    refs = {}
    ledger = []
    for id_, level, basis, title, cases, method, cause, fix in ISSUES:
        for key in cases.split():
            require(key not in refs, "Two primary diagnoses assigned to " + key)
            refs[key] = id_
        ledger.append(dict(id=id_, level=level, basis=basis, title=title, tests=cases, location=method,
                           diagnosis=cause, regression=fix))
    return refs, ledger


def collect(edition, out):
    items = audit()
    if edition == "main":
        extensions = read(ROOT/"cases/extended/filter-supplement.csv")
        require(len(extensions) == 20, "Expected 20 new course filter cases")
        for row in extensions:
            require(row["id"] not in items, "Duplicate filter ID " + row["id"])
            items[row["id"]] = row
    records, suites = grab_xml(385 if edition == "main" else 365)
    lookup = {t["id"]: t for t in records}
    if edition == "main":
        # FL01–FL04 move after the SH/SB rows in the unfiltered JUnit template.
        # Compare business IDs, never the invocation number alone.
        common = {r["id"]: r for r in read(ROOT/"results/fixed/junit.csv")}
        require(len(common) == 365 and set(lookup) == set(common) | {r["id"] for r in extensions},
                "Main inventory is not the 365 classroom tests plus the 20 filter cases")
        for key, row in common.items():
            require(all(lookup[key][k] == row[k] for k in ("suite", "module", "status", "observation")),
                    "Full regression differs from classroom output for " + key)
    refs, ledger = trace_issues()
    actual_failures = {t["id"] for t in records if t["status"] == "失败"}
    required_failures = set(refs) if edition == "baseline" else set()
    require(actual_failures == required_failures,
            f"Unexpected failures {actual_failures-required_failures}. No longer failing: {required_failures-actual_failures}")
    require(set(refs) <= set(lookup), "Missing linked issue tests")
    files = {p.stem: p for p in (TARGET/"observations").glob("*.csv")}
    require(set(files) == set(items), f"Missing or stale observations: {set(files)^set(items)}")
    results = []
    # Count design rows and actual JUnit calls from different sources. A declared
    # sample must have its own run ID even when it repeats a full-set input.
    stats = defaultdict(Counter)
    for case in items.values():
        stats[case["model"]]["generated"] += 1
    observed = {r["id"] for r in records if r["id"] in items}
    require(observed == set(items), f"JUnit missing case IDs: {set(items) - observed}")
    for event in records:
        if event["id"] in observed:
            stats[items[event["id"]]["model"]]["executed"] += 1
    for key, case in items.items():
        with files[key].open(encoding="utf-8", newline="") as fp:
            [(case_id, value, detail)] = list(csv.reader(fp))
        require(case_id == key and lookup[key]["observation"] == value, key + " XML/CSV mismatch")
        success = value == case["expected"]
        require(success == (lookup[key]["status"] == "通过"), key + " verdict mismatch")
        model = case["model"]
        results.append(dict(id=key, requirement=case["requirement"], model=model, group=case["group"],
                            expected=case["expected"], actual=value, status=lookup[key]["status"],
                            issue=refs.get(key, ""), evidence=detail))
        counter = stats[model]
        counter["passed"] += int(success)
        counter["failed"] += int(not success)
        if case["group"] != "全量复核" and case["pairwise"] == "是":
            counter["sample_executed"] += 1
            counter["sample_failed"] += int(not success)
    for title, c in stats.items():
        require(c["generated"] == c["executed"] == c["passed"] + c["failed"], title + " run count")
    for t in records:
        t["issue"] = refs.get(t["id"], "")
    for m in read(ROOT/"analysis/models.csv"):
        c = stats[m["model"]]
        require(c["sample_executed"] == int(m["selected"]), m["model"]+" sample count")
    metrics = coverage()
    summary = [dict(model=name, **{k:c[k] for k in
               ("generated","executed","passed","failed","sample_executed","sample_failed")})
               for name,c in stats.items()]
    for file, data in (("observations", results), ("junit", records), ("suites", suites),
                       ("coverage", metrics), ("by-model", summary), ("issues", ledger)):
        write(out, file, data)
    success = len(records) - len(actual_failures)
    print(f"{edition}: JUnit {success}/{len(records)} passed, {len(actual_failures)} failed, 0 errors, 0 skipped")
    print(f"Observed cases (subset of JUnit): {len(results)}, {sum(c['failed'] for c in stats.values())} failed")
    print(f"Line coverage {metrics[0]['line_covered']}/{metrics[0]['line_total']}; "
          f"branch coverage {metrics[0]['branch_covered']}/{metrics[0]['branch_total']}")
    print("Exported to " + str(out))


if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("edition", choices=["baseline", "fixed", "main"])
    parser.add_argument("--out", type=Path)
    args = parser.parse_args()
    collect(args.edition, args.out or TARGET/"evidence"/args.edition)
