"""Check portable Java execution against both published runs. Uses only stdlib."""

from __future__ import annotations

from argparse import ArgumentParser
from concurrent.futures import ThreadPoolExecutor
from contextlib import contextmanager
import csv
import json
from pathlib import Path
import re
import subprocess
import sys
from tempfile import TemporaryDirectory
from urllib.request import Request, urlopen
from urllib.error import HTTPError

from build_runtime import csv_rows, index_public, require

SAMPLE = [
    "Q01",
    "F64",
    "EN02",
    "02-C01",
    "ID02",
    "AS10",
    "DPX6",
    "CL04",
    "MainTest#passwordNullThrowsNPE",
    "CourseManagementServiceTest#sortChecksKeysAndMembershipInBothDirections(String)[3]",
    "AuthenticationServiceTest#j3_emailUniquenessAcrossRolePairs(boolean, boolean, boolean)[3]",
]


@contextmanager
def launch(out):
    with TemporaryDirectory() as work:
        with (Path(work) / "stderr.txt").open("w+", encoding="utf-8") as log:
            p = subprocess.Popen(
                ["java", "-Dfile.encoding=UTF-8", "-jar", "runtime/seminar.jar", "--no-browser"],
                cwd=out,
                stdout=subprocess.PIPE,
                stderr=log,
                encoding="utf-8",
                creationflags=getattr(subprocess, "CREATE_NO_WINDOW", 0),
            )
            try:
                print(p.stdout.readline().strip())
                url = re.search(r"http://127\.0\.0\.1:\d+/", p.stdout.readline())
                require(url, "Unable to start the local Java runner")
                yield url.group()
            finally:
                if p.poll() is None:
                    p.terminate()
                p.wait(timeout=10)
                log.seek(0)
                if errors := log.read().strip():
                    print(errors[:1400], file=sys.stderr)


def check(out, full):
    pub = out / "07_执行证据"
    baseline, fixed = (
        {r["id"]: r for r in csv_rows(pub / edition / "csv/junit.csv")} for edition in ("原版", "修复版")
    )
    require(set(baseline) == set(fixed) and len(baseline) == 365, "Expected matching 365-test catalogues")
    with launch(out) as url:

        def fetch(path, data=None, headers=None):
            with urlopen(Request(url + path, data, headers or {}), timeout=75) as response:
                return response.read()

        require(json.loads(fetch("api/info"))["tests"] == len(baseline), "Server test count")
        require(b"<!doctype html>" in fetch("").lower(), "Missing entry page")
        for address, body, headers, expected in [
            ("runtime/public.txt", None, {}, 404),
            ("api/run", None, {}, 405),
            ("api/run", b"EN02", {}, 405),
            ("api/run", b"bad", {"X-Classroom-Run": "single"}, 400),
            ("api/run", b"EN02", {"X-Classroom-Run": "single", "Origin": "https://example.test"}, 403),
        ]:
            try:
                fetch(address, body, headers)
                raise ValueError("Route should be refused: " + address)
            except HTTPError as ex:
                require(ex.code == expected, address)

        def run(key):
            resp = json.loads(fetch("api/run", key.encode("utf8"), {"X-Classroom-Run": "single"}))
            require(resp["id"] == key, "ID mismatch")
            for label, record in [("baseline", baseline[key]), ("fixed", fixed[key])]:
                for field in ("status", "observation"):
                    require(resp[label][field] == record[field], f"Unexpected {key} / {label} / {field}")
            return [key, resp["baseline"]["status"], resp["fixed"]["status"], "是", resp["elapsed"]]

        rows = []
        with ThreadPoolExecutor(max_workers=2) as workers:
            for row in workers.map(run, baseline if full else SAMPLE):
                rows.append(row)
                if not full or len(rows) % 25 == 0:
                    print("Verified", len(rows), row[0], flush=True)
    if full:
        require(len(rows) == 365, "Missing independent reruns")
        with (pub / "现场重跑核验.csv").open("w", encoding="utf-8-sig", newline="") as fp:
            w = csv.writer(fp)
            w.writerow(
                ["测试编号", "原版现场", "修复版现场", "与两版快照判定及输出一致", "两次执行总耗时毫秒"]
            )
            w.writerows(rows)
        index_public(out)
    print(f"Verified {len(rows)} IDs in both editions. No differences.")


if __name__ == "__main__":
    ap = ArgumentParser()
    ap.add_argument("folder", type=Path)
    ap.add_argument("--all", action="store_true", help="Run all 365 tests independently and write the CSV")
    args = ap.parse_args()
    check(args.folder.resolve(), args.all)
