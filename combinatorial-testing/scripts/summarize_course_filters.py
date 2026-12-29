import csv
import itertools
import json
import pathlib

root = pathlib.Path(__file__).resolve().parents[2]
case = root / "combinatorial-testing/cases"
obs = root / "target/observations"
out = root / "combinatorial-testing/results"
out.mkdir(exist_ok=True)


def read(p):
    with p.open(encoding="utf-8-sig", newline="") as f:
        return list(csv.DictReader(f))


rows = []
summaries = []
for model in ("filter3", "filter6", "filter-supplement", "scenarios"):
    folder = case / "extended" if model == "filter-supplement" else case
    source = read(folder / (model + ".csv"))
    if model == "scenarios":
        source = [r for r in source if r["id"].startswith("FL")]
    for r in source:
        p = obs / (r["id"] + ".csv")
        if not p.exists():
            raise RuntimeError("Missing observation " + r["id"])
        with p.open(encoding="utf-8", newline="") as f:
            (actual,) = list(csv.reader(f))
        if actual[0] != r["id"]:
            raise RuntimeError("Wrong observation ID: " + r["id"])
        rows.append(
            {
                "id": r["id"],
                "model": model,
                "group": r.get("group", "补充探针"),
                "bits": r.get("bits", ""),
                "major": r.get("major", ""),
                "credits": r.get("credits", ""),
                "availableOnly": r.get("availableOnly", ""),
                "level": r.get("level", ""),
                "instructor": r.get("instructor", ""),
                "searchQuery": r.get("searchQuery", ""),
                "expected": r["expected"],
                "actual": actual[1],
                "result": "PASS" if r["expected"] == actual[1] else "FAIL",
                "detail": actual[2],
                "reference": r.get("reference", ""),
                "action": r.get("action", ""),
            }
        )
    if model not in ("filter3", "filter6"):
        continue
    full = [r for r in source if r["group"] == "全量复核"]
    pair = [r for r in source if r["group"] == "两两抽样"]

    def interactions(rs, k):
        return {
            tuple((i, r["bits"][i]) for i in indices)
            for r in rs
            for indices in itertools.combinations(range(len(r["bits"])), k)
        }

    assert interactions(full, 2) == interactions(pair, 2)
    for title, group in [("全组合", full), ("Pairwise", pair)]:
        ids = {r["id"] for r in group}
        subset = [r for r in rows if r["id"] in ids]
        summaries.append(
            dict(
                model=model,
                group=title,
                total=len(group),
                passed=sum(r["result"] == "PASS" for r in subset),
                failed=sum(r["result"] == "FAIL" for r in subset),
                pair_coverage=len(interactions(group, 2)),
                pair_total=len(interactions(full, 2)),
                triple_coverage=len(interactions(group, 3)),
                triple_total=len(interactions(full, 3)),
                empty_hits=sum(r["actual"] == "无" for r in subset),
            )
        )


def write(p, data):
    with p.open("w", encoding="utf-8-sig", newline="") as f:
        w = csv.DictWriter(f, fieldnames=list(data[0]), lineterminator="\n")
        w.writeheader()
        w.writerows(data)


write(out / "course-filter-execution.csv", rows)
write(out / "course-filter-summary.csv", summaries)
print(json.dumps(summaries, ensure_ascii=False, indent=2))
