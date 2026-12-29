"""Assemble an offline classroom folder from two separately verified source trees.

No commands are taken from the browser. Build assets stay outside both source trees.
"""

from argparse import ArgumentParser
import csv
from pathlib import Path
import os
from shutil import copy2, copytree, ignore_patterns
import subprocess
import sys
from tempfile import TemporaryDirectory
from xml.etree import ElementTree as ET

from build_runtime import compile_runtime, fingerprints, index_public, require, HERE
from verify_evidence import MAIN, STUDY
from build_site import render
from materials import build_materials


def check_xml(directory):
    paths = list(directory.glob("TEST-*.xml"))
    require(len(paths) == 12, "Need 12 published JUnit XML files")
    for path in paths:
        tree = ET.parse(path)
        require(not tree.findall(".//property"), "Local JVM properties must not be published")


def evidence(base, fixed, out):
    pub = out / "07_执行证据"
    for project, edition, label in ((base, "baseline", "原版"), (fixed, "fixed", "修复版")):
        target = project / "target"
        source = target / "ant-reports"
        destination = pub / label
        for name in ("junit-html", "jacoco-html"):
            require((source / name / "index.html").is_file(), f"Run Ant evidence for {edition} first")
        check_xml(source / "public-xml")
        for name in ("junit-html", "jacoco-html", "public-xml"):
            copytree(source / name, destination / name, dirs_exist_ok=True)
        current = target / "evidence" / edition
        require((current / "junit.csv").exists(), f"Missing evidence for {edition}. Run run.py {edition}")
        reference = project / "combinatorial-testing/results" / edition
        for name in ("junit.csv", "observations.csv"):

            def rows(p):
                with (p / name).open(encoding="utf-8-sig", newline="") as stream:
                    return sorted(
                        (r["id"], r["status"], r["issue"], r.get("actual", r.get("observation")))
                        for r in csv.DictReader(stream)
                    )

            require(rows(reference) == rows(current), f"{edition}/{name}: reference snapshot differs")
        (destination / "csv").mkdir(exist_ok=True)
        for file in current.glob("*.csv"):
            copy2(file, destination / "csv" / file.name)
        if edition == "fixed" and (target / "restart.json").exists():
            copy2(target / "restart.json", destination / "连续重启验证.json")
    for name in ("raw.csv", "summary.csv"):
        path = base / "target/performance" / name
        if path.exists():
            (pub / "筛选耗时").mkdir(exist_ok=True)
            copy2(path, pub / "筛选耗时" / name)
    pit = base / "target/ant-reports/pit-html"
    if (pit / "index.html").exists():
        copytree(pit, pub / "Main变异测试", dirs_exist_ok=True)
    (pub / "截图").mkdir(exist_ok=True)


def publish_regression(fixed, full, out):
    """Keep the default 385-test report separate from the matched classroom reports."""
    if full is None:
        # Ant/Maven clean the target folder. Never erase either 365-test run.
        with TemporaryDirectory(prefix="seminar-main-") as work:
            root = Path(work)
            for name in ("src", "combinatorial-testing"):
                copytree(fixed / name, root / name, ignore=ignore_patterns("*.pyc", "__pycache__"))
            for name in ("build.xml", "pom.xml"):
                copy2(fixed / name, root / name)
            subprocess.run([sys.executable, "combinatorial-testing/scripts/run.py", "main"],
                           cwd=root, check=True)
            publish_regression(fixed, root, out)
        return
    for name, pattern in (("src", "*.java"), ("combinatorial-testing/cases", "*.csv")):
        require(fingerprints(fixed / name, pattern) == fingerprints(full / name, pattern),
                "Full run must use the same fixed source and cases")
    pub = out / "07_执行证据"
    reports = full / "target/ant-reports"
    check_xml(reports / "public-xml")
    for name in ("junit-html", "jacoco-html", "public-xml"):
        copytree(reports / name, pub / MAIN / name)
    copytree(full / "target/evidence/main", pub / MAIN / "csv")
    study = pub / STUDY
    study.mkdir()
    source = fixed / "combinatorial-testing"
    for path in (source / "cases/extended/filter-supplement.csv",
                 source / "analysis/extended/course-filter-pair-witnesses.csv",
                 *(source / "results").glob("course-filter-*")):
        copy2(path, study / path.name)
    groups = full / "target/course-filter-runs"
    if groups.is_dir():
        destination = study / "分组覆盖"
        destination.mkdir()
        for label in ("full3", "pair3", "full6", "pair6", "supplement", "all"):
            report = ET.parse(groups / label / "jacoco.xml")
            for session in report.findall("sessioninfo"):
                session.set("id", label)
            report.write(destination / (label + ".xml"), encoding="utf-8", xml_declaration=True)
            junit = ET.parse(groups / label / "junit/TEST-junit-jupiter.xml")
            junit.getroot().attrib.pop("hostname", None)
            for properties in junit.findall("properties"):
                junit.getroot().remove(properties)
            junit.write(destination / (label + "-junit.xml"), encoding="utf-8", xml_declaration=True)


def assemble(base, fixed, out, full=None):
    for p in (base, fixed):
        require(
            p != out and p not in out.parents and out not in p.parents,
            "Give the output folder its own location outside both project trees",
        )
    require(base != fixed, "Supply the baseline and fixed projects separately")
    if out.exists() and any(out.iterdir()):
        raise ValueError("Use a new output directory to avoid mixing evidence from different builds.")
    out.mkdir(parents=True, exist_ok=True)
    os.environ.update(SEMINAR_BASE=str(base), SEMINAR_FIX=str(fixed), SEMINAR_OUT=str(out))
    evidence(base, fixed, out)
    publish_regression(fixed, full, out)
    from data_model import load

    snapshot = load()
    build_materials(snapshot, out)
    render(snapshot, out)
    runtime = out / "runtime"
    runtime.mkdir(exist_ok=True)
    compile_runtime(base, fixed, runtime)
    for name, dest in (("start.cmd", "00_现场运行.cmd"), ("start.sh", "00_现场运行.sh")):
        sep = "\r\n" if name.endswith("cmd") else "\n"
        (out / dest).write_bytes((HERE / name).read_text(encoding="utf-8").replace("\n", sep).encode("utf-8"))
    index_public(out)
    print("Open", out / "00_组合测试查阅.html")


if __name__ == "__main__":
    ap = ArgumentParser()
    ap.add_argument("--base", type=Path, default=HERE.parent)
    ap.add_argument("--fixed", type=Path, required=True)
    ap.add_argument("--out", type=Path, required=True)
    ap.add_argument("--full", type=Path, help="Separate main source tree built with run.py main")
    args = ap.parse_args()
    assemble(args.base.resolve(), args.fixed.resolve(), args.out.resolve(), args.full.resolve() if args.full else None)
