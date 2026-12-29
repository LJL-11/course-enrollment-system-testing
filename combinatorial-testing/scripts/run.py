"""Rebuild the evidence locally. Does not overwrite the versioned reference observations."""
import argparse
import os
from pathlib import Path
import shutil
import subprocess
import sys

from audit import ROOT, read, require, reproducible
from collect import collect, PROJECT, TARGET


def setup():
    env = os.environ.copy()
    for variable in ("JAVA_HOME", "MAVEN_HOME", "ANT_HOME"):
        if env.get(variable):
            env["PATH"] = str(Path(env[variable]) / "bin") + os.pathsep + env["PATH"]
    if not env.get("JAVA_HOME"):
        javac = shutil.which("javac", path=env["PATH"])
        if javac:
            env["JAVA_HOME"] = str(Path(javac).resolve().parents[1])
    require(shutil.which("javac", path=env["PATH"]), "JDK 17+ is required")
    maven = "mvn.cmd" if os.name == "nt" else "mvn"
    ant = "ant.bat" if os.name == "nt" else "ant"
    if not shutil.which(maven, path=env["PATH"]):
        # Reuse an existing Maven Wrapper distribution without installing anything.
        dists = Path.home() / ".m2/wrapper/dists"
        candidates = sorted(dists.glob("apache-maven-3.*/**/bin/" + maven))
        if candidates:
            env["PATH"] = str(candidates[-1].parent) + os.pathsep + env["PATH"]
    require(shutil.which(maven, path=env["PATH"]), "Install Maven 3.8+ and add it to PATH")
    for key in ("MAVEN_OPTS", "ANT_OPTS"):
        env[key] = env.get(key, "") + " -Dfile.encoding=UTF-8"
    return env, shutil.which(maven, path=env["PATH"]), shutil.which(ant, path=env["PATH"])


def verify_snapshot(edition, output):
    published = ROOT/"results"/edition
    if edition == "main":
        for file in ("junit.csv", "suites.csv"):
            require(read(published/file) == read(output/file), file+" differs from main inventory")
        print("All 385 JUnit IDs, observations and suite totals match main.")
        return
    if not (published/"observations.csv").is_file():
        return
    for file, columns in (
        ("observations.csv", ("id", "requirement", "model", "group", "expected", "actual", "status", "issue")),
        ("junit.csv", ("id", "module", "suite", "method", "status", "observation", "issue")),
        ("by-model.csv", ("model", "generated", "executed", "passed", "failed", "sample_executed", "sample_failed")),
    ):
        def selected(path):
            return sorted(tuple(row[c] for c in columns) for row in read(path/file))
        require(selected(published) == selected(output), file+" differs from reference evidence")
    print("All test IDs, verdicts and observed business outputs match the reference run.")


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("edition", choices=["baseline","fixed","main"], help="Expected assertion outcomes")
    parser.add_argument("--maven", action="store_true", help="Use Maven without Ant HTML conversion")
    parser.add_argument("--benchmark", action="store_true", help="Also run the separate timing experiment")
    args = parser.parse_args()
    reproducible()
    env, mvn, ant = setup()
    # Preserve the invocation indices of the two historical runs.
    group = "-Dcourse.filter.group=" + ("all" if args.edition == "main" else "classroom")
    if not args.maven and ant:
        cmd = [ant, group, "evidence"]
    else:
        print("Maven mode: JUnit XML and JaCoCo HTML. Ant HTML is available via ant evidence.")
        cmd = [mvn, "-B", "-ntp", "clean", "test", group, "-Dmaven.test.failure.ignore=true"]
    print("Running " + " ".join([Path(cmd[0]).name, *cmd[1:]]), flush=True)
    build = subprocess.run(cmd, cwd=PROJECT, env=env, stdout=subprocess.PIPE, stderr=subprocess.STDOUT)
    TARGET.mkdir(exist_ok=True)
    log = TARGET / "evidence-build.log"
    log.write_bytes(build.stdout)
    if build.returncode:
        print(build.stdout.decode("utf-8", errors="replace")[-3000:], file=sys.stderr)
        raise SystemExit(f"Build error. Check {log}")
    output = TARGET / "evidence" / args.edition
    collect(args.edition, output)
    verify_snapshot(args.edition, output)
    if args.edition == "fixed":
        subprocess.run([sys.executable, str(Path(__file__).with_name("restart.py"))], env=env, check=True)
    if args.benchmark:
        subprocess.run([sys.executable, str(Path(__file__).with_name("benchmark.py"))], env=env, check=True)
    if args.edition == "baseline":
        print("Baseline reproduced. 42 assertions failed. Use mvn clean test for a strict pass/fail exit.")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
