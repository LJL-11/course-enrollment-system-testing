"""Build a small, self-contained handoff for pairing design and filter execution."""

from pathlib import Path
from tempfile import TemporaryDirectory
from zipfile import ZIP_DEFLATED, ZipFile

KIT = "08_源码与复现/04_组合用例生成与验算.zip"

GUIDE = """组合生成与独立验算

输入生成只需要 Python 3.10 或更新版本，全部脚本使用标准库。先解压本包，进入 pairwise 目录。

在 Windows 双击 01_重新生成并验算.cmd，或在终端依次执行以下命令。

python combinatorial-testing/scripts/audit.py
python combinatorial-testing/scripts/generate.py --out target/generated
python combinatorial-testing/scripts/course_filter_study.py --root target/generated
python combinatorial-testing/scripts/audit.py --source target/generated

第一条核对随包附带的数据，第二条导出课堂对照输入，第三条补充高阶与边界用例，第四条验证全部导出。新文件位于 target/generated，不修改原始表。重复运行会刷新上次生成的 CSV。核对失败时保留终端的出错信息。

读取结果

1. 02_两两样本.csv 按模型列出 61 个初始样本。03_课程筛选执行对照.csv 包含三因素的 4 条样本与 8 条全量、六因素的 6 条样本与 64 条全量。P 与 E、Q 与 F 编号相互对应。两张表中的实测值来自配套工程同一批 JUnit 执行，重建输入不会执行 Java 或改写实测表。
2. 在 combinatorial-testing/cases 中查看原始用例。二进制编码应按文本读取，避免 Excel 自动去掉前导零。filter3.csv、filter6.csv 中每行都列出具体条件、预期课程及全量编号。代码按位解释专业、学分、只看余位、等级、教师和关键词。
3. 在 combinatorial-testing/analysis 中，models.csv 给出 11 个模型的规模。witnesses.csv 包含 245 个可行取值对及对应的样本。filter6-gain.csv 以固定的 6 条初始样本为基准，每条额外输入都单独计算，新增量不能直接相加。
4. 课堂对照有 198 种有效输入、10 条独立筛选样本和 42 个补充场景。250 条表驱动记录加 115 项直接断言，共 365 项。
5. 主分支在 cases/extended 下另有 6 条高阶用例和 14 条边界用例，合计 385 项。六因素按 F04、F30、F51、F61 的顺序依次新增 12、12、9、7 种三元组合。核对原始记录请看 course-filter-execution.csv 和 course-filter-coverage.csv。
6. 本包只负责生成和核对。重新运行 Java 测试，使用 01_原版测试工程.zip 和 02_修复验证工程.zip。可在主交付包的 00_组合测试查阅.html 选择“覆盖分析”试验增删样本。
"""

WINDOWS = r"""@echo off
setlocal
pushd "%~dp0" || exit /b 1
set "PYTHONUTF8=1"
set "RUNPY=python"
where py >nul 2>nul && set "RUNPY=py -3"
%RUNPY% -c "import sys; sys.exit(0 if sys.version_info >= (3,10) else 1)" || goto nopy
%RUNPY% combinatorial-testing\scripts\audit.py || goto failed
%RUNPY% combinatorial-testing\scripts\generate.py --out target\generated || goto failed
%RUNPY% combinatorial-testing\scripts\course_filter_study.py --root target\generated || goto failed
%RUNPY% combinatorial-testing\scripts\audit.py --source target\generated || goto failed
echo All checks passed. New case tables are in target\generated.
popd
if not "%~1"=="--no-pause" pause
exit /b 0
:nopy
echo This generator needs Python 3.10 or newer on PATH.
:failed
echo Could not regenerate or verify all case tables.
popd
if not "%~1"=="--no-pause" pause
exit /b 1
"""


def make_kit(data, base, out, csv_export):
    folder = base / "combinatorial-testing"
    inputs = {r["id"]: r for r in data["cases"]}
    sample_ids = [key for m in data["models"] for key in m["ids"].split()]
    filters = [r for r in inputs.values() if r["file"] in ("filter3.csv", "filter6.csv")]
    if len(set(sample_ids)) != len(sample_ids) or len(sample_ids) != 61 or len(filters) != 82:
        raise ValueError("Unexpected pairwise or filter snapshot")
    files = [folder / "scripts" / f for f in ("audit.py", "design.py", "generate.py", "scenarios.py")]
    files += [folder / "cases/README.md"]
    for name in ("cases", "analysis"):
        files.extend(sorted((folder / name).glob("*.csv")))
    if len(files) != 20:
        raise ValueError("Expected the four scripts, case index and 15 original data tables")
    files += [folder / "scripts/course_filter_study.py",
              folder / "cases/extended/filter-supplement.csv",
              folder / "analysis/extended/course-filter-pair-witnesses.csv"]
    files.extend(sorted((folder / "results").glob("course-filter-*")))
    destination = out / KIT
    destination.parent.mkdir(exist_ok=True)
    with TemporaryDirectory() as tmp:
        work = Path(tmp)
        (work / "00_先读我.txt").write_bytes(GUIDE.replace("\n", "\r\n").encode("utf-8-sig"))
        (work / "01_重新生成并验算.cmd").write_bytes(WINDOWS.replace("\n", "\r\n").encode("ascii"))
        header = [
            "编号",
            "需求",
            "模型",
            "阶段",
            "输入条件",
            "预期",
            "原版实测",
            "原版",
            "修复实测",
            "复测",
            "问题",
        ]
        fields = (
            "id",
            "req",
            "model",
            "group",
            "inputs",
            "expected",
            "actual",
            "status",
            "fixed",
            "retest",
            "bug",
        )

        def record(row):
            return [row[k] for k in fields]

        csv_export(work / "02_两两样本.csv", header, [record(inputs[i]) for i in sample_ids])
        csv_export(
            work / "03_课程筛选执行对照.csv",
            header + ["对应全量", "编码文本"],
            [record(r) + [r["factors"]["全量编号"], "编码 " + r["factors"]["编码"]] for r in filters],
        )
        with ZipFile(destination, "w", ZIP_DEFLATED) as z:
            for path in files:
                z.write(path, "pairwise/" + path.relative_to(base).as_posix())
            for path in sorted(work.iterdir()):
                z.write(path, "pairwise/" + path.name)
            z.write(base / "LICENSE", "pairwise/LICENSE")
