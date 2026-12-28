"""Run nine sequential Main processes in one temporary directory (fixed tree only)."""

from __future__ import annotations

import json
from pathlib import Path
import subprocess
from tempfile import TemporaryDirectory
from xml.etree import ElementTree

from audit import require
from run import setup

PROJECT = Path(__file__).resolve().parents[2]
TARGET = PROJECT / "target"
SIGNUP = "2\nYao\nLin\nnewuser\nnew@example.test\nTesting1!\n"
LOGIN = "1\nnewuser\nTesting1!\n"
VIEW = "1\n2\n5\n6\n3\n"
ACTIVE = (
    "Student Menu",
    "C1000: Math 101 (3 credits, 1/30 enrolled)",
    "Your Courses:\nC1000: Math 101",
    "09:00 - 10:00: Math 101",
)


def main():
    reports = sorted((TARGET / "surefire-reports").glob("TEST-*.xml"))
    require(reports, "Run Maven test or run.py fixed first")
    prop = ElementTree.parse(reports[0]).find(
        "properties/property[@name='java.class.path']"
    )
    require(
        prop is not None and prop.get("value"),
        "A local Surefire test classpath is required",
    )
    cp = prop.get("value")
    env, _, _ = setup()
    java = [
        "java",
        "-Dfile.encoding=UTF-8",
        "-Dstdout.encoding=UTF-8",
        "-Dstderr.encoding=UTF-8",
        "-Duser.language=en",
        "-Duser.country=US",
        "-cp",
        cp,
        "com.courseenrollment.Main",
    ]
    output = TARGET / "restart.json"
    history = []

    with TemporaryDirectory(prefix="course-restart-") as work:

        def check(action, inputs, expected):
            process = subprocess.run(
                java,
                cwd=work,
                env=env,
                input=inputs,
                timeout=25,
                capture_output=True,
                encoding="utf-8",
            )
            require(process.returncode == 0, "Nonzero exit: " + action)
            require(
                "Goodbye!" in process.stdout
                and "An error occurred" not in process.stdout
                and "Exception" not in process.stderr,
                "Abnormal exit: " + action,
            )
            missing = [item for item in expected if item not in process.stdout]
            require(not missing, f"{action} · missing output {missing}")
            history.append(
                {
                    "round": len(history) + 1,
                    "observation": action,
                    "matched": list(expected),
                    "status": "通过",
                }
            )

        check(
            "首次选课后，我的课程和周一课表同时包含 Math 101",
            SIGNUP + LOGIN + "3\nC1000\n2\n5\n6\n3\n",
            ["Successfully enrolled in course.", *ACTIVE[2:]],
        )
        for count in range(1, 4):
            check(
                f"连续第{count}次重启，原口令可登录、人数为 1、课表保留 Math 101",
                LOGIN + VIEW,
                ACTIVE,
            )
        check(
            "重启后成功退课并显示空名单",
            LOGIN + "4\nC1000\n2\n6\n3\n",
            ["Course dropped successfully.", "You are not enrolled"],
        )
        check(
            "退课后再次重启，人数归零，课表和名单为空",
            LOGIN + VIEW,
            [
                "C1000: Math 101 (3 credits, 0/30 enrolled)",
                "No courses enrolled",
                "You are not enrolled",
            ],
        )
        for i in range(3):
            # Built-in administrative fixture. The working directory is new and disposable.
            inputs = f"1\nadmin\nadmin123\n1\nExtra{i}\nExample\nSCI\n1\n3\n2\nLee\nn\n3\n4\n3\n"
            courses = [f"C{1003 + k}: Extra{k}" for k in range(i + 1)]
            check(
                f"第{i + 1}轮重启后增课，原课程与本次及之前新增的课程均保留",
                inputs,
                ["C1000: Math 101", *courses],
            )

    require(len(history) == 9, "Not all restart checks were executed")
    output.write_text(
        json.dumps(history, ensure_ascii=False, indent=2) + "\n", encoding="utf-8"
    )
    print("All 9 startup checks passed. Evidence: target/restart.json")


if __name__ == "__main__":
    main()
