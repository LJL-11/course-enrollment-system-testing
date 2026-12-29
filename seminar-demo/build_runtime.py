"""Assemble both compiled versions and a strictly local JUnit Platform launcher.

Run the evidence script in both trees before using this builder. No account files,
environment properties or local Maven paths are packaged as classroom material.
"""

from argparse import ArgumentParser
from csv import DictReader
from hashlib import sha256
import os
from pathlib import Path
from shutil import copy2
import subprocess
from tempfile import TemporaryDirectory
from xml.etree import ElementTree as ET
from zipfile import ZipFile, ZIP_DEFLATED

HERE = Path(__file__).resolve().parent
HUB = "00_组合测试查阅.html"


def require(value, message):
    if not value:
        raise ValueError(message)


def csv_rows(path):
    with path.open(encoding="utf-8-sig", newline="") as fp:
        return list(DictReader(fp))


def fingerprints(path, glob):
    return {
        str(f.relative_to(path)): sha256(f.read_bytes().replace(b"\r\n", b"\n")).hexdigest()
        for f in path.rglob(glob)
        if f.is_file()
    }


def dependencies(base):
    reports = base / "target/surefire-reports"
    xml = ET.parse(next(reports.glob("TEST-*.xml")))
    paths = xml.find("properties/property[@name='java.class.path']").get("value")
    # Only package libraries used by the tests and launcher. No Java agent or Maven plugins.
    names = (
        "apiguardian-api-",
        "junit-jupiter-api-",
        "junit-jupiter-engine-",
        "junit-jupiter-params-",
        "junit-platform-commons-",
        "junit-platform-engine-",
        "opentest4j-",
        "commons-csv-",
        "slf4j-api-",
    )
    jars = [Path(s) for s in paths.split(os.pathsep) if s.endswith(".jar") and Path(s).name.startswith(names)]
    engine = next(j for j in jars if j.name.startswith("junit-platform-engine-"))
    launcher = (
        engine.parents[2]
        / "junit-platform-launcher"
        / engine.parent.name
        / engine.name.replace("engine-", "launcher-")
    )
    require(
        launcher.is_file(),
        "Run mvn dependency:get -Dartifact=org.junit.platform:junit-platform-launcher:1.9.2",
    )
    require(len(jars) == len(names), "Unexpected JUnit classpath")
    return [*jars, launcher]


def archive(src, dest, main=False):
    files = sorted(src.rglob("*.class"))
    require(files, f"No classes found in {src}")
    with ZipFile(dest, "w", ZIP_DEFLATED) as jar:
        if main:
            jar.writestr(
                "META-INF/MANIFEST.MF", "Manifest-Version: 1.0\r\nMain-Class: classroom.Server\r\n\r\n"
            )
        for file in files:
            if main or "com/courseenrollment/" in file.relative_to(src).as_posix():
                jar.write(file, file.relative_to(src).as_posix())


def compile_runtime(base, fixed, runtime):
    cases = Path("combinatorial-testing/cases")
    require(
        fingerprints(base / cases, "*.csv") == fingerprints(fixed / cases, "*.csv"),
        "The two input tables differ",
    )
    require(
        fingerprints(base / "src/test", "*.java") == fingerprints(fixed / "src/test", "*.java"),
        "Run the same test sources against both builds",
    )
    indices = []
    for source, edition in [(base, "baseline"), (fixed, "fixed")]:
        rows = csv_rows(source / "target/evidence" / edition / "junit.csv")
        indices.append([(row["id"], row["suite"], row["method"]) for row in rows])
        archive(source / "target/classes", runtime / (edition + ".jar"))
    require(
        indices[0] == indices[1] and len(set(indices[0])) == len(indices[0]) == 365,
        "The two test catalogues do not match",
    )
    index = "".join("\t".join(row) + "\n" for row in indices[0])
    (runtime / "tests.tsv").write_text(index, encoding="utf-8")
    # A parameterized test's invocation index depends on the selected group.
    # Keep the 365 original selectors (including FL01–04) in classroom order.
    full = csv_rows(runtime.parent / "07_执行证据/主分支/csv/junit.csv")
    selectors = {row["id"]: (row["id"], row["suite"], row["method"]) for row in full}
    supplement = base / cases / "extended/filter-supplement.csv"
    new_ids = [row["id"] for row in csv_rows(supplement)]
    shared = {row[0] for row in indices[0]}
    require(
        len(shared) == 365 and len(full) == len(selectors) == 385 and len(new_ids) == 20
        and set(new_ids) == selectors.keys() - shared,
        "Expected 365 comparison tests plus 20 distinct main-only tests",
    )
    extra = "".join("\t".join(selectors[key]) + "\n" for key in new_ids)
    (runtime / "extended.tsv").write_text(extra, encoding="utf-8")
    archive(base / "target/test-classes", runtime / "tests.jar")
    (runtime / "cases/extended").mkdir(parents=True, exist_ok=True)
    copy2(supplement, runtime / "cases/extended" / supplement.name)
    for file in sorted((base / cases).glob("*.csv")):
        copy2(file, runtime / "cases" / file.name)

    jars = dependencies(base)
    libs = runtime / "lib"
    libs.mkdir(exist_ok=True)
    for jar in jars:
        copy2(jar, libs / jar.name)
    require(
        {j.name for j in jars} == {j.name for j in libs.glob("*.jar")},
        "Build into a new directory to avoid mixing library versions",
    )
    with TemporaryDirectory() as temp:
        subprocess.run(
            [
                "javac",
                "--release",
                "17",
                "-encoding",
                "UTF-8",
                "-cp",
                os.pathsep.join(map(str, jars)),
                "-d",
                temp,
                *map(str, sorted((HERE / "java").glob("*.java"))),
            ],
            check=True,
        )
        archive(Path(temp), runtime / "seminar.jar", main=True)
    copy2(HERE / "THIRD-PARTY.md", runtime / "THIRD-PARTY.md")
    copy2(base / "LICENSE", runtime / "LICENSE")
    with ZipFile(next(j for j in jars if j.name.startswith("commons-csv-"))) as jar:
        (runtime / "Apache-2.0.txt").write_bytes(jar.read("META-INF/LICENSE.txt"))


def index_public(out):
    # Serve a closed set of project materials, never a browsable directory or compiled classes.
    extensions = {
        ".html",
        ".htm",
        ".txt",
        ".xml",
        ".md",
        ".csv",
        ".json",
        ".css",
        ".js",
        ".gif",
        ".png",
        ".jpg",
        ".jpeg",
        ".svg",
        ".xlsx",
        ".pdf",
        ".zip",
        ".patch",
    }
    files = []
    for p in out.rglob("*"):
        rel = p.relative_to(out)
        if rel.parts[0] not in ("06_分工材料", "07_执行证据", "08_源码与复现") and (
            len(rel.parts) > 1 or not rel.name[:2].isdigit()
        ):
            continue
        if p.is_file() and p.suffix.lower() in extensions and not p.is_symlink():
            files.append(rel.as_posix())
    require(HUB in files, "Build the offline HTML before indexing the public files.")
    (out / "runtime/public.txt").write_text("\n".join(sorted(files)) + "\n", encoding="utf-8")
    print("Classroom materials indexed:", len(files))


def main():
    ap = ArgumentParser()
    ap.add_argument("--base", type=Path, default=HERE.parent)
    ap.add_argument("--fixed", type=Path)
    ap.add_argument("--out", type=Path, required=True)
    ap.add_argument("--index-only", action="store_true")
    args = ap.parse_args()
    out = args.out.resolve()
    runtime = out / "runtime"
    runtime.mkdir(exist_ok=True, parents=True)
    if not args.index_only:
        require(args.fixed, "Supply --fixed <fixed source tree>")
        compile_runtime(args.base.resolve(), args.fixed.resolve(), runtime)
        for name, dest in (("start.cmd", "00_现场运行.cmd"), ("start.sh", "00_现场运行.sh")):
            text = (HERE / name).read_text(encoding="utf-8")
            (out / dest).write_bytes(text.replace("\n", "\r\n" if name.endswith("cmd") else "\n").encode())
        print("JUnit 5 launcher and both versions prepared.")
    index_public(out)


if __name__ == "__main__":
    main()
