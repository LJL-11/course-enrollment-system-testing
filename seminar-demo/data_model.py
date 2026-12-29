"""Load the two immutable snapshots, attach model inputs and validate the evidence joins."""

import csv
from collections import Counter
from xml.etree import ElementTree as ET
import json
import os
from pathlib import Path
from verify_evidence import MAIN, STUDY, check_study, inputs

HERE = Path(__file__).resolve().parent
B = Path(os.environ.get("SEMINAR_BASE", HERE.parent))
F = Path(os.environ.get("SEMINAR_FIX", B))
OUT = Path(os.environ.get("SEMINAR_OUT", HERE.parent / "target/classroom"))
REPO = "https://github.com/LJL-11/course-enrollment-system-testing"


def read(path):
    with path.open(encoding="utf-8-sig", newline="") as fp:
        return list(csv.DictReader(fp))


def vector(file, r):
    """Use the same factor levels as the published pair witnesses."""

    def yn(*keys):
        return [int(r[x] == "是") for x in keys]

    def nums(*keys):
        return [int(r[x]) for x in keys]

    if file.startswith("filter"):
        return list(map(int, r["bits"]))
    if file == "password":
        return nums("length") + yn("upper", "lower", "digit", "special")
    if file == "identity":
        return yn("sameSurname", "sameEmail")
    if file == "enrollment":
        return [int(r["entry"] == "门户")] + yn("full", "duplicate", "conflict")
    if file == "gpa":
        return nums("creditA", "gradeA", "creditB", "gradeB")
    if file == "assignment":
        return list(
            map(
                int,
                [r["state"] != "未提交", r["state"] == "已批改", r["due"] == "已过期", r["exam"] != "未考"],
            )
        )
    if file == "capacity":
        return nums("capacity") + yn("full")
    if file == "weekly":
        return [int(r["day"]), int(r["time"] == "00:00"), int(r["minutes"])]
    if file == "report":
        return [int(r["capacityA"]), 2 * int(r["countA"]) // int(r["capacityA"]), int(int(r["countB"]) == 2)]
    if file == "persistence":
        return nums("students", "courses") + [int(r["charset"] == "中文")]
    if file != "scenarios":
        raise ValueError(file)
    return []


def info(d, key):
    return {r["id"]: r for r in read(d / (key + ".csv"))}


A = B / "combinatorial-testing"
BASE = A / "results/baseline"
FIX = F / "combinatorial-testing/results/fixed"
if (OUT / "07_执行证据/原版/csv/junit.csv").is_file() and (
    OUT / "07_执行证据/修复版/csv/junit.csv"
).is_file():
    BASE = OUT / "07_执行证据/原版/csv"
    FIX = OUT / "07_执行证据/修复版/csv"
ISSUES = read(BASE / "issues.csv")
MODELS = read(A / "analysis/models.csv")
COV = [read(d / "coverage.csv") for d in (BASE, FIX)]
OBS = [info(d, "observations") for d in (BASE, FIX)]
SUITES = [read(d / "suites.csv") for d in (BASE, FIX)]
JUNIT = [info(d, "junit") for d in (BASE, FIX)]
PERF = (
    read(OUT / "07_执行证据/筛选耗时/summary.csv")
    if (OUT / "07_执行证据/筛选耗时/summary.csv").exists()
    else []
)
WIT = read(A / "analysis/witnesses.csv")
GAIN = read(A / "analysis/filter6-gain.csv")
ROSTER = [
    (
        "01",
        "付嘉一",
        "Main",
        "main",
        "组长、主讲和密码规则",
        "PW01–PW32、CL01–CL05",
        "密码规则、控制台路径和小组汇总口径",
        "合成输入须同时满足长度和四类字符要求。控制台对无效输入给出提示并能返回菜单。",
        "32 种规则组合中只有 PW32 全部满足。用一个长度刚好为 8 的反例解释“够长”为什么仍可能失败。",
    ),
    (
        "02",
        "邬昊文",
        "AuthenticationService",
        "authentication",
        "认证回归与汇报数据核对",
        "ID01–ID04、A01–A05",
        "认证用例、身份查重和项目数字来源",
        "注册保证用户名、邮箱、学号唯一。改密、更改资料和清理名单后，各查询口径一致。",
        "用 ID02 与 ID03 对照。原版把姓氏放到了邮箱字段，既可能误拒同姓，也可能接受已登记邮箱。",
    ),
    (
        "03",
        "隋咏轩",
        "CourseManagementService",
        "course-management",
        "课程筛选主案例执行",
        "P01–P04、E01–E08、Q01–Q06、F01–F64、FL01–FL04",
        "五门课目录、抽样与全量结果、接口截图",
        "专业和学分同时匹配。可用性、级别、教师和关键词按条件启用。所有启用项取交集。",
        "比较 Q01 与 Q06。再打开 F09 验证空结果，确认系统没有把满员的离散数学列入有余位结果。",
    ),
    (
        "04",
        "资丰瑞",
        "EnrollmentService",
        "enrollment",
        "满员、重复与时间冲突",
        "EN01–EN16、EL01–EL06",
        "两种入口的选课判定、名单和冲突对照",
        "满员、重复与上课时间重叠应拒绝。选课和退课同时更新名单、人数、课表和学分。",
        "EN02 与 EN10 只改变入口。5 条两两样本全过，补查 16 条全组合时发现学生菜单放行冲突选课。",
    ),
    (
        "05",
        "龚浩天",
        "StudentPortalService",
        "student-portal",
        "学分加权绩点",
        "GP01–GP16、GPX1–GPX6",
        "加权算式、系统输出、未评分与退课边界",
        "绩点按已评分课程的学分加权。已选学分计入全部在读课程。改分和退课后立即重算。",
        "先核算 GP05 的 (2×4+1×2)÷3，再看 GPX4。退去乙课后只剩甲课，绩点应为 4.0000。",
    ),
    (
        "06",
        "郑俊晖",
        "Student / Assignment / Exam",
        "student",
        "作业状态与课程进度",
        "AS01–AS12、ASX1–ASX3",
        "未提交、已提交、已批改状态表与分数边界",
        "未到期且未提交才进入待办。提交后按时间判迟交。已提交作业权重 1，已完成考试权重 2。",
        "AS10 的进度为 (80+2×60)÷3。模型把提交和评分分开，ASX2 说明只看零分不能判断是否批改。",
    ),
    (
        "07",
        "邬至涛",
        "ReportService",
        "report",
        "报表、单元测试与覆盖率",
        "RP01–RP12、RPX1–RPX3",
        "JUnit 汇总、JaCoCo 统计范围与截图",
        "报表按实际选课人次和课程占用率汇总。均值按每门课等权，学生报告要能查到已选课程。",
        "用 RP09 说明课程等权平均和总人数除以总容量的区别。展示原版 42 项失败和覆盖率共存的原因。",
    ),
    (
        "08",
        "周涛",
        "DataPersistenceService",
        "data-persistence",
        "组合用例生成与数据存取",
        "DP01–DP08、DPX1–DPX6",
        "生成器、约束、取值对见证、备份恢复",
        "保存与读取的学号和课程关系应一致。备份恢复要保留用户、课程和关系，读失败应保留原状态。",
        "核对六因素 60 对的见证编号。用 DPX6 说明失败提示和原数据未受影响是两个独立检查点。",
    ),
    (
        "09",
        "李亦航",
        "Course / CourseSchedule",
        "course",
        "课程容量与余量",
        "CP01–CP06、CPX1",
        "最后一席、已满和调低容量时的人数及提示",
        "余量等于容量减去已选人数。最后一席可选，满员不可再选，容量调整后余量不得为负。",
        "CP05 从 29 人到 30 人，CP06 在 30 人时拒绝新增。两次操作后的余量都为 0，但返回消息不同。",
    ),
    (
        "10",
        "邓镏坦",
        "StudySchedule",
        "study-schedule",
        "学习时长与日期边界",
        "WK01–WK20、WKX1–WKX3",
        "日期窗口、分钟总量及推荐时长",
        "按本地 D 日零点至 D+7 日零点的左闭右开区间，按开始时间归属，按课累计分钟，推荐每学分 2 小时。",
        "用 WK07 和 WK19 对照。前者是今天零点的 30 分钟，应计入。后者是第八天零点，应排除。",
    ),
]
MEMBERS = []
for n, name, cls, br, focus, ids, artifact, rule, hint in ROSTER:
    suites = [s for s in SUITES[0] if s["module"] == n]
    MEMBERS.append(
        dict(
            n=n,
            name=name,
            cls=cls,
            branch="test/" + br,
            focus=focus,
            ids=ids,
            artifact=artifact,
            rule=rule,
            hint=hint,
            tests=sum(int(s["tests"]) for s in suites),
            failed=sum(int(s["failed"]) for s in suites),
            classes=[s["suite"] for s in suites],
        )
    )
NAMES = {m["n"]: m["name"] for m in MEMBERS}
LABELS = dict(
    bits="编码",
    major="专业",
    credits="学分",
    availableOnly="只看有位",
    level="级别",
    instructor="教师含",
    searchQuery="关键词",
    reference="全量编号",
    length="长度",
    upper="大写",
    lower="小写",
    digit="数字",
    special="特殊字符",
    sample="合成样例",
    entry="入口",
    full="满员",
    duplicate="重复",
    conflict="冲突",
    start="目标课开始",
    state="作业",
    due="期限",
    exam="考试",
    creditA="甲学分",
    gradeA="甲成绩",
    creditB="乙学分",
    gradeB="乙成绩",
    calculation="手算",
    day="相对日期",
    time="开始",
    minutes="分钟",
    capacity="上限",
    before="初始人数",
    sameSurname="同姓",
    sameEmail="同邮箱",
    capacityA="甲容量",
    countA="甲人数",
    countB="乙人数",
    students="学生人数",
    courses="每人课程数",
    charset="标识",
)


def loadcases():
    rows = []
    for file in (
        "password",
        "identity",
        "filter3",
        "filter6",
        "enrollment",
        "gpa",
        "assignment",
        "report",
        "persistence",
        "capacity",
        "weekly",
        "scenarios",
    ):
        for case in read(A / "cases" / (file + ".csv")):
            key = case["id"]
            factors = {LABELS[k]: v for k, v in case.items() if k in LABELS}
            if "相对日期" in factors:
                day = int(factors["相对日期"])
                factors["相对日期"] = "D" if not day else f"D{day:+d}"
            for r in OBS:
                assert case["expected"] == r[key]["expected"]
            j = JUNIT[0][key]
            row = dict(
                id=key,
                req=case["requirement"],
                group=case["group"],
                model=case["model"],
                pw=case["pairwise"],
                setup=case["setup"],
                action=case["action"],
                expected=case["expected"],
                actual=OBS[0][key]["actual"],
                fixed=OBS[1][key]["actual"],
                status=OBS[0][key]["status"],
                retest=OBS[1][key]["status"],
                bug=OBS[0][key]["issue"],
                evidence=OBS[0][key]["evidence"],
                after=OBS[1][key]["evidence"],
                suite=j["suite"],
                method=j["method"],
                factors=factors,
                inputs="，".join(k + " " + v for k, v in factors.items()) or case["setup"],
                file=file + ".csv",
                owner=NAMES[j["module"]],
                ruleOwner=NAMES[case["requirement"][1:]],
            )
            row["vector"] = vector(file, case)
            rows.append(row)
    return sorted(rows, key=lambda r: r["req"])


CASES = loadcases()
BYID = {r["id"]: r for r in CASES}
AUTH = {
    "02-C01": ("已注册学生", "用正确旧密码修改后分别尝试旧、新口令", "允许修改，旧口令失效，新口令可登录"),
    "02-C04": ("已注册管理员", "用正确旧密码修改后分别尝试旧、新口令", "允许修改，旧口令失效，新口令可登录"),
    "02-D05": (
        "学生改名后另有管理员",
        "保留管理员并清理其余账户，查询总表和角色表",
        "管理员保留，两份学生名单均为空",
    ),
    "02-P01": ("已注册学生", "修改个人资料中的邮箱，查询两个邮箱", "旧邮箱释放，新邮箱占用"),
    "02-P03": ("修改个人邮箱后清理学生", "再用原邮箱注册新学生", "旧邮箱释放，可以重新注册"),
    "02-R12": ("新学生", "用 register 注册，查总表和学生表", "注册成功且两个名单都有该生"),
    "02-R13": ("新管理员", "用 register 注册，查总表和管理员表", "注册成功且两个名单都有该管理员"),
}


def extra(key):
    s, a, e = AUTH[key]
    return dict(
        id=key,
        model="认证原有断言",
        owner="邬昊文",
        req="R02",
        inputs=s,
        setup=s,
        action=a,
        expected=e,
        actual=JUNIT[0][key]["observation"],
        fixed=JUNIT[1][key]["observation"],
        status=JUNIT[0][key]["status"],
        retest=JUNIT[1][key]["status"],
        bug=JUNIT[0][key]["issue"],
        suite=JUNIT[0][key]["suite"],
        method=JUNIT[0][key]["method"],
        group="原有 JUnit",
        pw="不适用",
        evidence="原有断言直接读取测试日志",
        after="",
        factors={},
        file="AuthenticationServiceTest.java",
    )


EXTRA = [extra(k) for k in AUTH]
ALL = {**BYID, **{x["id"]: x for x in EXTRA}}
for m in MEMBERS:
    m["cases"] = sum(JUNIT[0][x["id"]]["module"] == m["n"] for x in CASES)
    m["related"] = [
        x["id"] for x in CASES if x["req"] == "R" + m["n"] and JUNIT[0][x["id"]]["module"] != m["n"]
    ]
    m["problems"] = sorted(
        {x["bug"] for x in ALL.values() if JUNIT[0][x["id"]]["module"] == m["n"] and x["bug"]}
    )
for m in MODELS:
    rows = [r for r in CASES if r["model"] == m["model"]]
    sample = [r for r in rows if r["pw"] == "是" and r["group"] != "全量复核"]
    m.update(
        executed=len(rows),
        failed=sum(r["status"] == "失败" for r in rows),
        sampleFailed=sum(r["status"] == "失败" for r in sample),
        ids=" ".join(r["id"] for r in sample),
    )
assert set(BYID) == set(OBS[0]) == set(OBS[1])
assert len(CASES) == 250 and sum(r["status"] == "失败" for r in CASES) == 35
assert len(JUNIT[0]) == len(JUNIT[1]) == 365 and set(JUNIT[0]) == set(JUNIT[1])
assert all(t["status"] == "通过" for t in JUNIT[1].values())
assert {k for k, r in JUNIT[0].items() if r["status"] == "失败"} == {
    k for issue in ISSUES for k in issue["tests"].split()
}
assert len(MEMBERS) == 10 and sum(m["tests"] for m in MEMBERS) == 365
for r in ISSUES:
    lead = ALL[r["tests"].split()[0]]
    r.update(
        rep=lead["id"],
        steps=lead["setup"] + "。" + lead["action"],
        expect=lead["expected"],
        observed=lead["actual"],
        retest=lead["fixed"],
    )
for k in JUNIT[0]:
    assert JUNIT[0][k]["method"] == JUNIT[1][k]["method"]


def mutation_info(root):
    """Read the current PIT run. Timeouts and survivors can change between machines."""
    directory = root / "07_执行证据/Main变异测试"
    if not (directory / "index.html").is_file():
        return None
    xml = directory / "mutations.xml"
    if not xml.is_file():
        return None
    events = ET.parse(xml).findall("mutation")
    if not events or any(n.findtext("mutatedClass") != "com.courseenrollment.Main" for n in events):
        raise ValueError("PIT evidence must come from the Main-only experiment")
    counts = Counter(x.get("status") for x in events)
    statuses = {"KILLED": "被测试杀死", "TIMED_OUT": "超时", "SURVIVED": "存活", "NO_COVERAGE": "未覆盖"}
    known = [f"{counts[s]} 个{label}" for s, label in statuses.items()]
    other = len(events) - sum(counts[s] for s in statuses)
    if other:
        known.append(f"{other} 个其他状态")
    detected = sum(x.get("detected") == "true" for x in events)
    if f"{detected}/{len(events)}" not in (directory / "index.html").read_text(encoding="utf-8"):
        raise ValueError("PIT HTML and XML disagree about the number of detections")
    explanations = {
        "Replaced double multiplication with division": "乘法改为除法。检查学号格式无法区分生成值是否退化。可固定随机输入，核对对应学号。",
        "changed conditional boundary": "比较符号的边界发生变化。应在可控时钟下复核恰好到达超时阈值的情形。",
    }
    survivors = []
    for x in events:
        if x.get("status") == "SURVIVED":
            desc = x.findtext("description") or ""
            survivors.append(
                {
                    "line": x.findtext("lineNumber"),
                    "method": x.findtext("mutatedMethod"),
                    "description": desc,
                    "note": explanations.get(desc, desc),
                }
            )
    return {
        "total": len(events),
        "detected": detected,
        "survivors": survivors,
        "summary": "这是仓库提供的可选实验。PIT 每次改动 Main 中一处代码，用 MainTest 检查测试能否发现变化。"
        + "变异体是代码版本，不计入 198 条有效输入、245 个取值对或 365 项 JUnit 测试。"
        + f"本轮共生成 {len(events)} 个变异体，其中"
        + "、".join(known)
        + f"。PIT 按检出标记统计，含超时在内共检出 {detected} 个。此结果只适用于本轮 Main 实验。",
    }


def load_study():
    evidence = OUT / "07_执行证据"
    source = F / "combinatorial-testing"
    if (evidence / MAIN / "csv/junit.csv").is_file():
        folder, study, supplement = evidence / MAIN / "csv", evidence / STUDY, None
    else:
        folder, study = source / "results/main", source / "results"
        supplement = source / "cases/extended/filter-supplement.csv"
    study_data = check_study(study, info(folder, "junit"), inputs(source / "cases"), supplement)
    study_data["suites"] = read(folder / "suites.csv")
    study_data["metrics"] = read(folder / "coverage.csv")[0]
    return study_data


def load():
    if not __debug__:
        raise RuntimeError("Do not skip the evidence checks with python -O")
    labels = json.loads((HERE / "unit_labels.json").read_text(encoding="utf-8"))
    tests = []
    for i, (key, row) in enumerate(JUNIT[0].items(), 1):
        title = labels.get(row["method"].split("(")[0])
        if key not in ALL:
            assert title, row
        tests.append(
            dict(
                **row,
                fixed=JUNIT[1][key]["status"],
                after=JUNIT[1][key]["observation"],
                label=title,
                short=key if "#" not in key else f"UT{i:03}",
            )
        )
    assert len(set(t["short"] for t in tests)) == 365
    for m in MODELS:
        names = m["factors"].split(" / ")
        samples = [BYID[k] for k in m["ids"].split()]
        assert len(samples) == int(m["selected"])
        all_rows = [row for row in CASES if row["model"] == m["model"] and row["group"] != "两两抽样"]
        assert len(set(tuple(x["vector"]) for x in all_rows)) == len(all_rows) == int(m["valid"])
        m["levels"] = [sorted({x["vector"][i] for x in all_rows}) for i in range(len(names))]
        for w in (v for v in WIT if v["model"] == m["model"]):
            a, b = (names.index(w[k]) for k in ("factor_a", "factor_b"))
            actual = [
                s["id"]
                for s in samples
                if s["vector"][a] == int(w["value_a"]) and s["vector"][b] == int(w["value_b"])
            ]
            assert sorted(actual) == sorted(w["witnesses"].split()) and actual, (m, w, actual)
    return dict(
        cases=CASES,
        study=load_study(),
        extra=EXTRA,
        models=MODELS,
        members=MEMBERS,
        issues=ISSUES,
        coverage=COV,
        units=SUITES,
        bench=PERF,
        pit=mutation_info(OUT),
        witnesses=WIT,
        gains=GAIN,
        repo=REPO,
        tests=tests,
    )
