"""Second implementation: audit the exported CSVs, not the generator's internal tuples."""
import argparse
import csv
import itertools as it
from pathlib import Path
from tempfile import TemporaryDirectory

ROOT = Path(__file__).resolve().parents[1]


def read(file):
    with file.open(encoding="utf-8-sig", newline="") as stream:
        return list(csv.DictReader(stream))


def require(ok, msg):
    if not ok:
        raise ValueError(msg)


def decode(file, r):
    def flags(*keys):
        return [int(r[k] == "是") for k in keys]
    def numbers(*keys):
        return [int(r[k]) for k in keys]
    if file in ("filter3", "filter6"):
        raw = [int(r["major"] == "数学"), int(r["credits"]) - 2, *flags("availableOnly")]
        if file == "filter6":
            raw.extend(int(r[k] != "不限") for k in ("level", "instructor", "searchQuery"))
        require("".join(map(str, raw)) == r["bits"], "Filter encoding mismatch: " + r["id"])
        return raw
    if file == "password":
        return numbers("length") + flags("upper", "lower", "digit", "special")
    if file == "identity":
        return flags("sameSurname", "sameEmail")
    if file == "enrollment":
        return [int(r["entry"] == "门户")] + flags("full", "duplicate", "conflict")
    if file == "gpa":
        return numbers("creditA", "gradeA", "creditB", "gradeB")
    if file == "assignment":
        return [int(r["state"] != "未提交"), int(r["state"] == "已批改"),
                int(r["due"] == "已过期"), int(r["exam"] == "已考60分")]
    if file == "capacity":
        return numbers("capacity") + flags("full")
    if file == "weekly":
        return [int(r["day"]), int(r["time"] == "00:00"), int(r["minutes"])]
    if file == "report":
        return [int(r["capacityA"]), 2*int(r["countA"])//int(r["capacityA"]), int(r["countB"])//2]
    if file == "persistence":
        return numbers("students", "courses") + [int(r["charset"] == "中文")]
    raise ValueError(file)


def project(rows, strength):
    return {(cols, tuple(r[c] for c in cols)) for cols in it.combinations(range(len(rows[0])), strength)
            for r in rows}


def audit(base=ROOT):
    models = {r["model"]: r for r in read(base / "analysis/models.csv")}
    witnesses = read(base / "analysis/witnesses.csv")
    items, seen_models = {}, set()
    for path in sorted((base / "cases").glob("*.csv")):
        rows = read(path)
        for row in rows:
            key = row["id"]
            require(key not in items, f"Duplicate ID {key}")
            items[key] = row
        if path.stem == "scenarios":
            continue
        title = rows[0]["model"]
        require(title not in seen_models, title)
        seen_models.add(title)
        stat = models[title]
        factors = stat["factors"].split(" / ")
        cases = {r["id"]: tuple(decode(path.stem, r)) for r in rows}
        experiment = [r for r in rows if r["group"] != "两两抽样"]
        full = [cases[r["id"]] for r in experiment]
        selected = [r for r in rows if r["pairwise"] == "是" and r["group"] != "全量复核"]
        sample = [cases[r["id"]] for r in selected]
        require(len(full) == len(set(full)) == int(stat["valid"]), title + " full")
        require(len(sample) == len(set(sample)) == int(stat["selected"]), title + " selected")
        require(len(factors) == len(full[0]), title + " width")
        require(set(sample) <= set(full), title + " illegal sample")
        domain = list(it.product(*(sorted(set(column)) for column in zip(*full))))
        require(len(domain) == int(stat["raw"]), title + " raw")
        legal = [r for r in domain if path.stem != "assignment" or r[:2] != (0, 1)]
        require(set(legal) == set(full), title + " constrained domain")
        for r in selected:
            if r["group"] == "两两抽样":
                ref = items[r["reference"]]
                require(r["expected"] == ref["expected"] and r["bits"] == ref["bits"], r["id"])
        pairs = project(legal, 2)
        require(pairs == project(sample, 2), title + " uncovered pair")
        require(len(pairs) == int(stat["pairs"]) == int(stat["hit_pairs"]), title + " pair total")
        require(len(project(legal, 3)) == int(stat["triples"]), title + " triples")
        require(len(project(sample, 3)) == int(stat["hit_triples"]), title + " hit triples")
        claims = [r for r in witnesses if r["model"] == title]
        found = set()
        for claim in claims:
            cols = factors.index(claim["factor_a"]), factors.index(claim["factor_b"])
            vals = int(claim["value_a"]), int(claim["value_b"])
            expected = {r["id"] for r in selected if tuple(cases[r["id"]][i] for i in cols) == vals}
            require(expected and set(claim["witnesses"].split()) == expected, str(claim))
            found.add((cols, vals))
        require(found == pairs and len(found) == len(claims), title + " missing witness")
        if path.stem == "filter6":
            before = project(sample, 3)
            gains = {r["id"]: len(project([cases[r["id"]]], 3) - before)
                     for r in experiment if cases[r["id"]] not in sample}
            published = read(base / "analysis/filter6-gain.csv")
            require(gains == {r["id"]: int(r["new_triples"]) for r in published}, "Wrong gain table")
            # Alternative proof: complement columns to fix row one at 0. Check all 15 choose 6 sets.
            columns = [(0,) + v for v in it.product((0, 1), repeat=4) if any(v)]
            require(not any(all(len(set(zip(a, b))) == 4 for a, b in it.combinations(cols, 2))
                            for cols in it.combinations(columns, 6)), "5-row array exists")
    require(set(models) == seen_models == {r["model"] for r in witnesses}, "Incomplete models")
    print(f"Verified {len(items)} IDs, {len(models)} models, {len(witnesses)} pairs and witnesses")
    return items


def reproducible(base=ROOT):
    from generate import generate
    from course_filter_study import generate_extensions
    with TemporaryDirectory() as temp:
        test = Path(temp)
        generate(test)
        extended = base == ROOT or any((base/d/"extended").exists() for d in ("cases", "analysis"))
        if extended:
            generate_extensions(test)
        for folder in ("cases", "analysis"):
            a = {p.relative_to(base): p.read_text(encoding="utf-8-sig") for p in (base/folder).rglob("*.csv")}
            b = {p.relative_to(test): p.read_text(encoding="utf-8-sig") for p in (test/folder).rglob("*.csv")}
            require(a == b, f"{folder} exports do not match the generator")
    print("Fresh CSV exports match all tracked input and analysis files")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description="Check the pairing and inputs from an exported data directory")
    parser.add_argument("--source", type=Path, default=ROOT, help="Directory with cases/ and analysis/")
    inputs = parser.parse_args().source.resolve()
    audit(inputs)
    reproducible(inputs)
