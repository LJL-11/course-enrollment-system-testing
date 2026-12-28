"""Run after test-compile. Measurements are exported to target only."""
from collections import defaultdict
from math import ceil
from pathlib import Path
import csv
import os
import subprocess

from audit import read, require

ROOT = Path(__file__).resolve().parents[2]
OUT = ROOT / "target" / "performance"


def benchmark():
    classes = ROOT / "target/classes"
    require(classes.is_dir(), "Run mvn test-compile first")
    OUT.mkdir(parents=True, exist_ok=True)
    subprocess.run(["javac", "-encoding", "UTF-8", "-d", str(OUT), "-cp", str(classes),
                    str(Path(__file__).with_name("FilterBenchmark.java"))], check=True)
    raw = OUT / "raw.csv"
    with raw.open("wb") as dest:
        subprocess.run(["java", "-Xms256m", "-Xmx256m", "-Dfile.encoding=UTF-8",
                    "-Dstdout.encoding=UTF-8", "-Dstderr.encoding=UTF-8", "-cp",
                        str(classes)+os.pathsep+str(OUT), "FilterBenchmark"], stdout=dest, check=True)
    values = defaultdict(list)
    for r in read(raw):
        values[r["case_id"], int(r["courses"]), int(r["hits"])].append(int(r["elapsed_ns"]))
    require(len(values) == 6, "Missing benchmark scale")
    with (OUT/"summary.csv").open("w", encoding="utf-8", newline="") as dest:
        w = csv.writer(dest, lineterminator="\n")
        w.writerow(["case_id","courses","hits","warmup","runs","p50_ms","p95_ms"])
        for key, times in values.items():
            require(len(times) == 101 and min(times) > 0, str(key))
            times.sort()
            w.writerow([*key, 30, len(times),
                        *(f"{times[ceil(p*len(times))-1]/1e6:.4f}" for p in (.50, .95))])


if __name__ == "__main__":
    benchmark()
